# Handover notes — Ghonem IPTV

Started 2026-12-16 by the agent that shipped 1.0.27 and 1.0.28; rewritten for 1.0.29 by the
successor agent.

## What this is

Android IPTV player for Mohamed Ghonem. Kotlin, Jetpack Compose, Media3/ExoPlayer, single module,
minSdk 23, Arabic RTL dark UI, forced landscape playback. Empty player by design: no content is
bundled and nothing is sold inside it. Login is username + password against an Xtream panel.
The panel addresses live in `app/src/main/kotlin/com/ghonem/iptv/data/Servers.kt` only.

Public repo: https://github.com/mghonem2500-tech/ghonem-iptv (source + releases).

## Version rule

`versionCode = major*10000 + minor*100 + patch`, so 1.0.38 is 10038. `versionName` matches the tag
(`v1.0.29`). The in-app updater parses the release tag the same way and compares against
`BuildConfig.VERSION_CODE`. Set both in `app/build.gradle.kts` and in `update.json`.

## Where things live

- Source: `/workspace/ghonem-iptv`, a real git checkout of the repo (it used to be a plain copy
  that publishing re-copied; that copy is gone). Commit and push from here.
- Toolchain, which has to be reinstalled by hand after a sandbox replacement:
  `$HOME/tools/jdk-17.0.21.1+2`, `$HOME/tools/gradle-8.14.3`, `$HOME/android-sdk`
  (cmdline-tools, `platform-tools`, `platforms;android-37.0`, `build-tools;37.0.0`).
- Signing key: `/workspace/keys/release.jks`, password in `/workspace/keys/pass.txt` (mode 600).
  Never in the repo, never in a chat message. Back it up outside this sandbox: if it is lost, every
  installed copy has to be uninstalled before the next build will install.

## Toolchain setup, from scratch

```bash
mkdir -p $HOME/tools $HOME/android-sdk && cd $HOME/tools
curl -sL -o jdk17.tgz "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"
curl -sL -o gradle.zip "https://services.gradle.org/distributions/gradle-8.14.3-bin.zip"
curl -sL -o cmdline.zip "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
tar xzf jdk17.tgz && unzip -q gradle.zip && unzip -q cmdline.zip
mv cmdline-tools $HOME/android-sdk/cmdline-tools/latest   # must end up as cmdline-tools/latest/bin
export JAVA_HOME=$HOME/tools/jdk-17.0.21.1+2
yes | $HOME/android-sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root=$HOME/android-sdk --licenses
$HOME/android-sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root=$HOME/android-sdk \
  "platform-tools" "platforms;android-37.0" "build-tools;37.0.0"
# AGP 8.13 asks for platform hash "android-37" but sdkmanager installs "android-37.0":
ln -sfn android-37.0 $HOME/android-sdk/platforms/android-37
```

The newer `commandlinetools-linux-13114758_latest.zip` unpacks without
`lib/sdkmanager-classpath.jar` and its `sdkmanager` dies with ClassNotFoundException. Use 11076708.

## Build

```bash
export JAVA_HOME=$HOME/tools/jdk-17.0.21.1+2
export ANDROID_HOME=$HOME/android-sdk
export PATH=$JAVA_HOME/bin:$PATH
export IPTV_KS_PASS="$(cat /workspace/keys/pass.txt)"
$HOME/tools/gradle-8.14.3/bin/gradle -p /workspace/ghonem-iptv :app:assembleDebug \
  --console=plain --no-daemon
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. A cold build takes several 110-second calls: the
sandbox caps a call near two minutes and kills background jobs, so just run Gradle again. Incremental
runs finish in about 40 s. One CPU and 2 GB of RAM, so the heap is pinned low in `gradle.properties`;
do not raise it.

Verify before publishing:

```bash
BT=$HOME/android-sdk/build-tools/37.0.0
$BT/aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk | head -2   # versionCode/Name
$BT/zipalign -c -p 4 app/build/outputs/apk/debug/app-debug.apk
$BT/apksigner verify --print-certs app/build/outputs/apk/debug/app-debug.apk
sha256sum app/build/outputs/apk/debug/app-debug.apk
```

The debug variant is what ships and what installs on his phone: debuggable, no minification. Since
1.0.29 it is signed with the stable key above, certificate SHA-256
`11d7a5fcea7517a39a29d329393a7a39685fe58601b993617262d0c9c7ad8f04`, so every later build installs
over the previous one. Builds up to 1.0.28 were signed with a debug key generated on the old machine
(`555fe858…5180b`) that no longer exists, which is why 1.0.29 needed one uninstall-then-install on
the phone. If `IPTV_KS_PASS` is missing, the build silently falls back to a throwaway debug key and
you get an APK that cannot install over the last one, so check the certificate before publishing.

## Publishing a release

1. Bump `versionCode`/`versionName` in `app/build.gradle.kts`, and `update.json`
   (`versionCode`, `versionName`, `apkUrl` for the new tag, `sha256`, Arabic `notes`).
2. Get the GitHub token into a file (never echo it):

   ```bash
   tools vault write-file --key password --name "GitHub token - Ghonem apps" \
     --return-channel app_chat --json
   # writes /home/sandbox/.vault/github-token-ghonem-apps-<id>/password
   ```

3. Commit and push the source, then create the release, upload the asset, and delete every other
   release and its git tag, so the repo holds only the newest build. A Python script with `urllib`
   is the reliable route (the token stays in a header, never in a URL):

   - `POST /repos/mghonem2500-tech/ghonem-iptv/releases` with `tag_name`, `name`,
     `target_commitish: main`, `body`
   - `POST https://uploads.github.com/repos/mghonem2500-tech/ghonem-iptv/releases/:id/assets?name=GhonemIPTV-X.Y.Z.apk`
     with `Content-Type: application/vnd.android.package-archive`
   - `DELETE /repos/:repo/releases/:id` for every other release, then
     `DELETE /repos/:repo/git/refs/tags/<tag>` for every other tag (deleting a release leaves its
     tag behind)
4. Verify: `curl -sIL https://github.com/mghonem2500-tech/ghonem-iptv/releases/latest` returns the
   new tag, and the downloaded asset's sha256 matches the built APK.
5. `rm -rf` the vault scratch directory afterwards. The checkout at `/workspace/ghonem-iptv` is
   cloned with the plain public URL and holds no token; push with the token inline instead so it
   never lands in `.git/config`: `git push https://x-access-token:<TOKEN>@github.com/mghonem2500-tech/ghonem-iptv.git main`.

Standing rule from the user: delete the previous release and its asset in the same run as the new
one, and confirm the new link resolves afterwards.

## Servers and the address rule

`Servers.kt` holds two servers, shown to the user as `سيرفر ١` and `سيرفر ٢`:

- `سيرفر ١` → `http://un-cf.space:2095`
- `سيرفر ٢` → `http://wx-sm.co:2095`

**No host, port, path or URL may appear anywhere in the interface, including error messages**,
because he hands this app to other people. Three places enforce that:

- `data/Neutral.kt` strips schemes, hosts, IPs, ports and paths out of any text. It is the safety
  net; run anything that came from an exception or a link through it.
- `AppState.friendly()` is the only way an exception message reaches the screen, and it runs the
  text through `Neutral`.
- `PlayerScreen.describeFailure()` shows only the failure kind and the HTTP code, never the URL.

**A new server needs three edits**, not one: a line in `Servers.kt`, a `<domain>` line in
`app/src/main/res/xml/network_security_config.xml`, and a check that nothing new prints the domain.
The security config also sets `base-config cleartextTrafficPermitted="true"`, so the domain list
there documents what ships rather than restricting anything.

## What is in 1.0.44

- Settings as a grid of square tiles (`GridCells.Adaptive(140.dp)`), one section per screen,
  Back returns to the grid: المشغل / الترجمة والصوت / الحساب / اللغات / عام / الرقابة الأبوية.
- Player: aspect, buffer, TS/M3U8, hardware/software decoder (a `MediaCodecSelector` that
  filters hardware codecs when software is chosen, with fallback), autoplay next episode,
  resume where you stopped, external player (lists the players actually installed and launches
  the stream there; if the app is gone it falls back to the built-in player).
- Subtitles and audio: on/off, language, size and colour (applied to `PlayerView.subtitleView`
  and `trackSelectionParameters`), preferred audio language.
- Languages: Arabic/English, applied to the whole app through `AppLanguage.wrap` in
  MainActivity.attachBaseContext; every user-facing string is a resource in both languages.
- Account: user, status, expiry, server switching, renew on WhatsApp, logout.
- General: clear cache, About with the version.
- Parental control: a 4-digit PIN and a per-category lock; a locked category asks for the PIN
  when it is opened (CategoryGrid), and unlocking lasts for the session.
- The manifest declares `<queries>` for `ACTION_VIEW` with `video/*`. Without it, Android 11+
  hides other apps and the external-player list comes back empty: the switch would look broken.
- Not shipped: the 12/24 clock, because nothing in the app shows a time of day yet, and a row
  that changes nothing would be worse than no row.

## Work in progress for 1.0.44 (NOT published)

1.0.44 is held on purpose: it ships as one complete settings release. The tree is at
`versionCode 10044` and contains, uncommitted-to-release:

- The two 1.0.43 follow-ups, both done and seen in a render: the header subtitle is on its own
  line and reads «أفلام · مسلسلات · قنوات وأكثر» in full, and the hero no longer depends on
  poster art (`heroPicks` takes the first items whether or not they have art, and the card
  falls back to a violet gradient when the title has no image).
- Store + AppState preferences, done: `aspect` (0 fit / 1 fill / 2 zoom, persisted when the
  player's aspect button is pressed and used when the player starts), `streamFormat`
  (ts/m3u8, honoured by `streamAlternatives`), `bufferLevel` (three windows, applied through
  `DefaultLoadControl` in PlayerScreen).
- Strings extraction, done so far (all of it builds): HomeScreen, Components, LoginScreen,
  NotificationsScreen, ProfileSheet, BrowseTabs (except eight glue fragments such as " · ح" and
  "الموسم "), and Messages, which is now `Messages.xxx(context)` reading from resources.
  `values/strings.xml` holds Arabic and `values-en/strings.xml` English for every id added.
- PlayerScreen and the BrowseTabs fragments are converted too (helpers take a Context;
  `TrackDialog` gets its own `LocalContext`).
- Every UI file is converted EXCEPT ui/SettingsScreen.kt (37 literals), which is being rebuilt
  as the tile grid, so write it with `stringResource` from the start. `rg -o '"[^"]*[\u0600-\u06FF][^"]*"'
  app/src/main/kotlin/com/ghonem/iptv/ui/` should return only that file plus comments.
- The language switch works end to end at the plumbing level: `Store.language()` ("ar"/"en"),
  `AppLanguage.wrap(context)` in MainActivity.attachBaseContext applies it to the whole app, and
  the settings screen only has to set it and call `recreate()`. Every UI string is a resource now
  (except SettingsScreen, which is being rewritten), so the switch actually changes the language.
- NOT done yet: the subtitle and audio-language preferences. The patch that adds
  `subtitleOn/size/color/language` and `audioLanguage` to Store, AppState and
  `PlayerView.subtitleView` + `trackSelectionParameters` was lost in this run and has to be
  written again. Nothing in the tree refers to them.
- Settings rows for the player group are already in `ui/SettingsScreen.kt`.

Still to do for the one 1.0.44, in this order:
1. Extract every user-facing Arabic literal into `strings.xml` with ar and en, and switch the
   UI to `stringResource`. This is the long pole; do it first.
2. Rebuild `SettingsScreen` as a grid of square tiles (المشغل / الترجمة والصوت / الحساب /
   اللغات / عام / الرقابة الأبوية), each opening its own screen, Back returns to the grid,
   every tile `tvClickable`.
3. Fill the remaining sections: language switch, internal/external player listing installed
   players, hardware/software decoder, next episode, resume, parental PIN with locked
   categories, 12/24 clock.
4. Nothing greyed out, nothing "coming soon": anything unfinished is left out and reported.
5. Both the settings tiles and the poster rails must be responsive to the screen width: as many
   squares/cards per row as fit, the rest wrapping to the next row. Use
   `LazyVerticalGrid(columns = GridCells.Adaptive(minSize))` (and `GridCells.Adaptive` for
   rails, or a FlowRow), never a fixed width that overflows or leaves a half row. A phone shows
   fewer per row, a TV more. Check it at 411dp and at 960dp wide.

## What is in 1.0.43

Purple design, notifications, and a settings screen with only working rows.

- Palette: `Palette.Gold*` became `Palette.Violet*` (#8B5CF6 / #A855F7 / deep #6D28D9) and the
  background went near-black (#07060C). Every accent in the app follows it, including the
  focus ring, the pills, the hero border and the renewal card.
- Header: logo, "GhonemTv", «أفلام - مسلسلات - قنوات وأكثر», then avatar, search, bell (with a
  red dot from `AppState.hasUnreadNotices()`) and a settings gear, all `RoundButton`.
- `CategoryTiles` in HomeScreen: المفضلة، قنوات، مسلسلات، أفلام. No «برامج» tile on purpose.
- Hero: violet pill «حصرياً على GhonemTv», a «▶ مشاهدة الآن» button, the pager dots that were
  already there. Section headers keep the accent bar and now read «عرض الكل ‹».
- Bottom bar floats: rounded, inset, with the active tab on a violet glow.
- Notifications (`ui/NotificationsScreen.kt`): the update, the subscription, and any notices
  from `data/Notices.kt`. `Notices.FEED_URL` is the constant to point at the owner's site; an
  empty or broken feed returns an empty list and never affects the built-in notices.
- Settings (`ui/SettingsScreen.kt`): account details, status, expiry, current server with
  switching, renew on WhatsApp, clear cache, About with the version, and logout. Nothing else
  is listed: the language switch, player options, subtitles and parental control are 1.0.44.

## What is in 1.0.42

**Speed.** The catalogue is written to `filesDir/catalogue/<server>_<user>.json` after every
successful load (`AppState.saveCatalogueCache`) and read back at launch
(`hydrateFromCache`). `restore()` draws it immediately, opens the home screen with no waiting,
and refreshes behind it through `login(..., showBoot = false)`. `loadCatalogue` now runs the
three sections as three independent jobs that publish as each one finishes, and `Root` leaves
the loading screen as soon as any section can fill the home screen.

**Android TV.** Manifest: `LEANBACK_LAUNCHER` category, `android.software.leanback`
required=false, `android.hardware.touchscreen` required=false, and `android:banner` pointing at
`drawable-nodpi/tv_banner.png` (320x180). Every tap target in the app is now
`Modifier.tvClickable` (`ui/Tv.kt`): focusable, scrolls itself into view with
`BringIntoViewRequester`, and draws `tvFocusVisual` while focused — a 3dp gold border, a gold
glow and a 1.05 lift. `LocalTv` comes from `MainActivity` and adds 24dp of overscan padding on a
television. Home requests focus on the active tab 250 ms after composition, and the renewal
card's «حسنا» still takes focus first.

## What is in 1.0.41

- The renewal reminder closed by tap but stayed on screen: `renewalDismissed` was a plain
  `@Volatile` flag, so nothing recomposed when it flipped. It is `mutableStateOf` now, and both
  buttons call it, so «حسنا» and «كلّمنا على واتساب» each close the card.
- Reminder wording: «اشتراكك قرب ينتهي» with «باقي كذا يوم على الانتهاء» and the expiry as a
  plain Arabic date (`AppState.expiryDateText`), or «الاشتراك انتهى» plus the date once it has.
- No login screen on launch: `AppState.booting` is set by `restore()` and `login()`, and
  `ui/LoadingScreen.kt` shows instead of the login screen while the first catalogue arrives.
- The loading screen draws three sections (أفلام / مسلسلات / بث مباشر) from
  `SectionState` (IDLE / LOADING / DONE / FAILED), each set by `loadCatalogue` as its calls
  return. `Root` holds it until all three settle, with a 15 s ceiling so a dead section cannot
  hold the app, then enters the home screen already populated.
- App name is GhonemTv everywhere it is shown; `applicationId` is unchanged, so this installs
  over the previous build.
- Launcher icon is the owner's logo: every mipmap density, the round icon, and the adaptive
  foreground (108dp canvas, art inside the 66dp safe zone) over `ic_launcher_background`.

## What is in 1.0.40

Two things, both in the same build.

**The offline crash.** With the network off, opening the app closed it. The cause was in
`AppState.loadCatalogue`: six `async` calls run in parallel, and when all six failed (no DNS at
all, so every host lookup died) only the first `await()` was inside the try/catch. The other
failures had no awaiter, reached the thread's default handler, and MIUI showed "التطبيق توقف".
What changed:

- `AppState.guarded { }` wraps every call and returns `Result<T>` instead of throwing, so no
  child coroutine can fail. Each result is applied on its own: whatever arrived still shows,
  and the first failure becomes one sentence.
- `AppState` now has a `CoroutineExceptionHandler` on its scope. Anything that still escapes
  becomes a message and clears the busy flags instead of closing the process.
- `GhonemApp.onCreate` installs a default uncaught handler that logs under `GhonemIPTV` before
  the system dialog, for anything outside coroutines.
- `restore()` opens the app on the saved login when there is no network at all
  (`openOffline`), instead of trying a login that cannot work. `Store.saveSessionShape` keeps
  whether the last working session was M3U and which api path it used, so the offline screen
  reopens the right shape.
- A single `ConnectivityManager` callback per process (`registerNetworkWatcher`) calls
  `onNetworkBack()`, which reloads the catalogue by itself when a network appears again.
- `login()` answers with `Messages.NO_NETWORK` immediately when the phone is offline.

Tests: `OfflineLaunchTest` (Robolectric) covers the launch with no network, the login fast
fail, all six calls failing at once with no exception reaching the thread handler, and the
automatic reload when a network comes back. `Connectivity.override` exists only for those
tests.

**The renewal reminder.** `ui/ExpiryDialog.kt` draws a light, centered card over the app when
`AppState.daysLeft()` is 7 or less, and again with different wording when the subscription has
already ended. `حسنا` requests focus as it appears, so the centre key on a TV remote or a phone
closes it. It shows at most once per launch (`AppState.renewalDismissed`, process-level), never
blocks anything (no session or a failed licence check means no dialog), and the WhatsApp button
tries `whatsapp://` then `wa.me`, then a plain sentence if neither opens. The reminder carries
no dates, ids or addresses: `Messages.renewalLine` is days only.

## What is in 1.0.38

- **The release build is now the shipped build.** `:app:assembleRelease`, signed with the stable
  key (`hasStableKey` -> the `stable` signing config), same applicationId `com.ghonem.iptv`, same
  key as every build since 1.0.29, so it installs over the debug builds with no uninstall.
  Size: 11,034,393 bytes against 14,725,538 for the debug APK, about 25% smaller.
  `isMinifyEnabled = false` on purpose: R8 shrinking cannot be tested here, and a bad shrink would
  break the app in a way a build cannot show. Lint's release gate is off
  (`checkReleaseBuilds = false`) because it only slowed the build.
- Image caching: `GhonemApp` (Application, registered in the manifest) implements Coil's
  `ImageLoaderFactory` with one loader for the whole app: memory cache at 20% of app memory, a
  200 MB disk cache under `cacheDir/posters`, and **`respectCacheHeaders(false)`**. That last flag
  is the real fix: IPTV panels commonly send no-cache headers on posters, so Coil was refetching
  them on every scroll. Posters are now fetched once.

## What is in 1.0.37

- Next episode: `PlayRequest` now carries `seriesId`, `season` and `number` (Models.kt), set when an
  episode is opened from `SeriesDetailScreen` (BrowseTabs.kt). `AppState` keeps the last episode list
  per series in `episodeCache` with `episodeCacheVersion` as a change counter, and `nextEpisode()`
  answers with the following episode **in the same season** or null at the end of it.
- `PlayerScreen` shows a "الحلقة الجاية" action in the control bar whenever a next episode exists,
  and when playback ends it starts an eight-second countdown (`NEXT_EPISODE_SECONDS`) with a card
  offering "شغّلها دلوقتي" and "إلغاء". At the end of a season it says
  "خلصت آخر حلقة في الموسم ده" instead of jumping anywhere. The switch goes through the same
  `onSwitch` path as the channel list, so `Root` rebuilds the player for the new URL.
- Rotating hero: `HomeFeed` builds a `heroPicks` list of up to five films plus up to three series and
  advances `heroIndex` every `HERO_ROTATE_MS` (7 s), with a dot row under the title. A series hero
  opens the series tab, since a series has no single stream to play.

## What is in 1.0.36 - the DNS toggle is gone

1.0.35 still froze on his phone, with the ANR over the home screen rather than the profile sheet.
The second cause, and the reason removing the switch alone would not have been enough:

**The stored flag re-armed the tunnel by itself.** `MainActivity.onStart` read `Store.fastDns()`,
which was left `true` from his 1.0.34 session, and started the service on every launch from a
background thread, with no interaction at all. So the app built a VPN tunnel at startup behind the
home screen, and that is what hung. Two versions shipped a startup path that turned itself on.

What 1.0.36 does:

- `ProfileSheet.FastDnsRow` is deleted, with its switch, its consent launcher and its explanatory
  line. The profile sheet has no DNS control at all.
- `AppState` lost `fastDns`, `fastDnsNote`, `fastDnsBusy`, `setFastDns()`,
  `consumeFastDnsFailure()` and `beginFastDnsStart()`. Nothing observes a DNS flag on any thread.
- `MainActivity.onStart` no longer touches the tunnel. `onCreate` clears the stored flag once
  (`Store.saveFastDns(false)`) so no leftover state can revive it.
- The `<service>` declaration is removed from `AndroidManifest.xml`. The class stays in the tree at
  `dns/FastDnsVpnService.kt` but no component can start it: an undeclared VpnService cannot be
  started at all, by us or by anything else. `MainActivity.onStop` still calls `stop()` defensively.
- Kept from 1.0.35: the calendar-day expiry count, and the bounded 6-second connection measurement
  (`AppState.measureConnection()`, which also refuses to start a second measurement while one runs).

To bring DNS back: a real device to test against, re-add the `<service>` block with
`android.permission.BIND_VPN_SERVICE` and the `android.net.VpnService` intent filter, then re-wire a
switch. Do not ship it without watching a query go through the tunnel on a phone.

## What is in 1.0.35

1.0.34 froze on a real phone: the system showed an ANR over the profile sheet with the DNS switch on
and the connection row stuck on "بجس الاتصال...". What was wrong and what changed:

- `onStartCommand` no longer does any work. It flips an `AtomicBoolean` and starts one worker thread;
  `establish()`, the foreground notification, the resolver self-test, the packet loop, the forwarding
  and the reply write all run on that thread. `establish()` on the service's main thread was the
  freeze, because a VpnService shares the app's main thread.
- Before the tunnel is trusted, `resolvesAnything()` sends one real query to each resolver from a
  protected socket. If neither answers, the service tears itself down and hands DNS back to the
  system instead of pointing the phone at a resolver it cannot reach.
- The packet loop counts consecutive dropped queries and gives up after eight, so a tunnel that
  establishes but stops answering cannot hold the phone's DNS hostage.
- `AppState.measureConnection()` is bounded with `withTimeoutOrNull(6000)`, refuses to run while a
  tunnel start is in flight (`fastDnsBusy`), and refuses to start a second measurement while one is
  running. The row can no longer sit on "بجس الاتصال..." forever.
- The DNS switch is disabled for five seconds after a tap (`AppState.beginFastDnsStart()`), so a
  double tap cannot start two tunnels, and a failed start still turns it back off through
  `consumeFastDnsFailure()`.
- `MainActivity.onStart` does its consent lookup and re-arm on a background thread, not in the
  activity lifecycle callback.
- Expiry day count now compares calendar days at local midnight (`AppState.expiryText()` and its
  `midnight()` helper), so a subscription ending tomorrow reads "باقي يوم واحد" instead of
  "باقي 0 يوم". Same rounding for the date and the count, with Arabic wording for 0, 1, 2, 3-10
  and more.

## What is in 1.0.34

- The account line under the server buttons is gone from the home header. Nothing about the
  subscription sits there any more; it lives in the profile sheet. The "already up to date" answer
  from the manual update button moved to a toast in `Root.runUpdateCheck()`.
- DNS سريع, a DNS-only VPN (`dns/FastDnsVpnService.kt`):
  - `Builder` with one local address, `addDnsServer(1.1.1.1, 1.0.0.1)` and routes only to those two
    addresses, so ordinary traffic never enters the tunnel.
  - One worker thread reads IPv4/UDP packets, forwards each query from a `protect()`ed socket, and
    writes the answer back with a rebuilt IP/UDP header and checksum. Non-UDP packets are dropped.
  - Off by default, stored in `Store.fastDns()`. Consent comes from `VpnService.prepare` through
    `rememberLauncherForActivityResult` in `ProfileSheet.FastDnsRow`; refusing leaves the switch off
    with one plain line.
  - Bound to the app's lifetime: `MainActivity.onStop` stops it unless a PiP window is up, and
    `onStart` re-arms it when consent is already on file.
  - If the tunnel cannot be established (usually another VPN holding the only tunnel), the service
    records the failure and the switch turns itself back off with one line, instead of showing on
    while doing nothing.
  - One line under the switch says it helps only when the block is on the name, not on the address
    or on traffic inspection. No resolver address, port or protocol detail appears on screen.

## What is in 1.0.33

- Live channel list inside the player: `PlayerScreen` takes `onSwitch`, the "قنوات" `BarAction` opens
  a side panel of the current channel's own category (`state.live` filtered by `categoryId`), the
  playing channel is marked "شغال", and picking another one calls `onSwitch` with a fresh
  `PlayRequest`. `Root` wraps the player in `key(playing.url)` so a switch rebuilds the player
  instead of trying to reuse the old media.

## What is in 1.0.32

- Picture in picture from the player (`PlayerScreen.kt`, the "صورة في صورة" `BarAction`):
  `Activity.enterPictureInPictureMode` with a 16:9 ratio, API 26+ and only when the device reports
  the feature; the activity is marked `android:supportsPictureInPicture="true"`.
- Grid sorting (`BrowseTabs.kt`, `SortBar` + `orderBy`): الافتراضي / أبجدي / الأعلى تقييمًا on the
  films grid in `VodTab` and the series grid in `SeriesTab`.
- Scoped search (`SearchTab(state, onPlay, scope)`): `HomeScreen` passes the tab it was opened from,
  the screen prints `بتبحث في: …`, only that tab's list is searched, and recents are stored per
  scope through `Store.recentSearches(scope)` / `addRecentSearch(term, scope)`.
- Category chip on the film detail (`MovieDetailScreen`, the `category` pill under the header) and
  on the series detail (`SeriesDetailScreen`, resolved from `state.seriesCats` by `categoryId`),
  both tappable back to that category's grid.

## What is in 1.0.31

- Every failure sentence comes from `data/Messages.kt` and nowhere else. A failed login shows one
  line, never a trace:
  - the panel rejected the username or password (`CredentialException`) ->
    `بيانات الدخول غير صحيحة. راجع اسم المستخدم وكلمة المرور وجرّب تاني.`
  - the panel never answered, answered 404 on every path, or the network failed
    (`XtreamException`, `IOException`) -> `السيرفر مش متاح دلوقتي. جرّب تاني أو غيّر السيرفر.`
  - anything unexpected -> `بيانات الدخول غير صحيحة، أو السيرفر مش متاح دلوقتي. جرّب تاني أو غيّر السيرفر.`
- The technical reason still exists, but only in logcat under the tag `GhonemIPTV`: server id,
  exception class, path list, status codes, user agent. `AppState.friendly()` logs it for login,
  switching and adding an account; `AppState.loadFailure()` for catalogue, film and series loads;
  `PlayerScreen.describeFailure()` for playback.
- No path, status code, user agent or per-attempt list reaches the screen anywhere any more. The
  player failure overlay lost its HTTP code too and now reads
  `مش قادر يشغّل القناة دي دلوقتي. جرّب تاني.`
- `XtreamException` carries `serverSide`, which is how the code tells "wrong password" from
  "server is wrong" without putting either on screen.

- Profile screen (`ui/ProfileSheet.kt`, `ProfileSheet`): username, panel status, expiry as an
  Arabic date with the days left (`AppState.expiryText()`), current server label, app version,
  saved accounts, and logout behind a confirm dialog.
- Connection indicator (`ProfileSheet.ConnectionBlock`): colour dot and milliseconds from
  `AppState.measureConnection()` -> `XtreamApi.ping()`, green under 150 ms, gold under 400,
  red when nothing came back, plus the connection type from `Connectivity.type()`.
- Multi-account: `data/SavedAccount`, `Store.accounts()` / `Store.saveAccounts()`,
  `AppState.accounts`, `switchToAccount()`, `deleteAccount()`, `rememberAccount()`. Each saved
  account keeps its own server index, and the last one still opens on launch through `restore()`.

## What is in 1.0.30

- The server is chosen on the login screen. The line under the button reads
  `السيرفر: سيرفر ١` with a gold `تغيير` beside it; tapping it opens a small dialog listing the
  two servers with a check on the current one. The pick is saved and the login authenticates
  against that server only.
- **No silent fallback any more.** Before this, `login()` tried the chosen server and then every
  other one in turn. Now it tries exactly what the chooser shows, so a failure names that server
  instead of quietly signing in somewhere else. `AppState.chooseServer()` does the picking and
  `Store.saveServerIndex()` persists it.
- The update check is not tied to a session: `Root` runs it on launch (so on the login screen),
  and again through a `snapshotFlow` on `state.loggedIn` the moment a session ends, so a logout
  lands on the login screen with the prompt already checked. It runs in a coroutine, so it never
  blocks the login screen, and a failure or no network still shows nothing.

## What is in 1.0.29

- Two servers only, labelled `سيرفر ١` and `سيرفر ٢`; the `g6.un-cf.space` host is gone from the
  code and from the security config.
- No address, port or path anywhere on screen: the panel path line in the account status is gone,
  the "connected to the M3U list on get.php" wording no longer names the path, the credential and
  "no path answered" errors no longer carry the URL, and the player failure overlay no longer
  prints the stream link.
- Stable signing key, so updates install over the previous build.

## What is in 1.0.28

- Two server buttons with a switching state (`جاري التحويل`), and the last server kept per install.

## Correction to earlier notes

The 1.0.28 section used to list a profile sheet with a live connection indicator, picture in
picture, a live channel overlay, grid sorting, scoped search labels, category chips and a
multi-account screen. None of that exists in this source tree: no profile composable, no
`ConnectivityManager`, no `PictureInPicture`, no sort bar, no accounts list in `Store`. If a future
agent needs any of it, it has to be built. The notes were wrong, not the code.

## Open items

1. **Render harness is broken.** `ScreenRenderTest` renders composables to PNGs under
   `app/build/screenshots/` with Robolectric. It worked up to 1.0.26; since then the
   `:app:testDebugUnitTest` task never finishes inside a 110-second call. What was tried: pinning
   `@Config(sdk = [34])`, `robolectric.properties` (`sdk=34`), `robolectric.offline=true` with
   `robolectric.dependency.dir` pointing at a cached `android-all-instrumented` jar, a 1536 MB test
   heap, and guarding the one infinite animation behind `LocalInspectionMode`. None of it made the
   task complete. Maven Central was unreachable from the old sandbox and is reachable now, so
   dropping the offline system properties may be the missing piece. Next ideas: run the renderer as
   a plain JUnit `main` outside Gradle so it can use a whole call, or render on another machine.
2. **Nothing visual has been verified since 1.0.26.** The profile sheet, server buttons, live
   channel overlay, sort bars, scoped search, category chips and the 1.0.29 text changes have never
   been photographed. 1.0.29 was checked by reading the code and by grepping the built dex for the
   strings that reach the screen, not by looking at pixels.
3. Items the user dropped: offline download of a film, and a watch-history screen. متابعة المشاهدة
   on the home feed stays as it is and is not a history screen.
4. Deferred: TV tier, EPG / catch-up.
5. The subscription password was visible in a chat screenshot and should be changed by the user.
6. The stable keystore needs a backup outside this sandbox.

## Ground rules that are still in force

- Never decompile or copy another app's code or resources; never repackage or redistribute an APK.
- Never put the keystore, its password or the GitHub token in the repo or in a chat message.
- Do not describe the app as secure or encrypted.
- Every published release deletes the previous one, and its tag, in the same run.

## 1.0.52
- Landscape rhythm: the section header no longer clears the status bar a second time (home already does that once for the whole column), so the dead band under the header is gone; in landscape the top bar drops its tagline and the header gets tighter padding, and section content starts right under the title.
- Landscape density: Grid.minPoster / Grid.minCategory take the height too and shrink cards on a wide, short screen, so a phone held sideways packs more per row instead of showing the same grid with air around it.
- The bottom bar shows labels only on a screen with room for them (width >= 700dp and height >= 520dp), so a phone in landscape gets the compact bar instead of a bar that eats half the screen.
- Category tiles are one tight centred row: fixed 8dp gap, capped at 1150dp (the bar's maximum width), so spare width goes to the margins.
- Server switch: AppState.switching / switchError drive a centred card (ServerSwitchOverlay) with a spinner and «جاري تبديل السيرفر»; it clears when the new server answers, and on failure the reason appears in the same place with a dismiss button.
- NOT in this build (next): per-category home rails (last six by added time), and the wifi-quality connection indicator with background checks.

## 1.0.53
- Server switch card can no longer stick: the connect runs under a hard 20s ceiling (SWITCH_TIMEOUT_MS + withTimeoutOrNull) and a finally block clears busy/switching on success, failure, timeout and cancellation. A timeout gets its own message (server_switch_timeout) instead of "cannot reach".
- Bar icons sized per screen: TV with labels unchanged (84dp plate / 70dp art), phone portrait 54/42 (was 66/54), phone landscape 44/34 (was 52/42).
- Home rails show the newest six by the panel's own `added` timestamp (VodItem.added / SeriesItem.added, parsed in XtreamApi), newest id as tie-break. Show all still opens the full section.
- Still to come in 1.0.54: lazy per-section catalogue loading with a skeleton rail, and the wifi-quality connection indicator with background checks.

## 1.0.54
- ROOT CAUSE of the stuck switch card: login() (the startup connect) set `switching = true` and nothing on the login path ever cleared it, so the card appeared on launch and stayed. `switching` is now set only in switchServer(), and login clears it.
- The card also self-expires after 25s, has a visible X close, and tapping the dimmed area dismisses it (AppState.cancelSwitch).
- Lazy per-section catalogue: home fetches vod+series (loadHome), the live list loads when مباشر opens (ensureLive/ensureVod/ensureSeries called from the tabs), per-section load depth so one finishing cannot clear the flag for another.
- Skeleton rail while a section is still loading.
- Connection indicator: code-drawn wifi glyph, colour and lit arcs from the measured latency (3 strong <150ms, 2 medium <400ms, 1 weak, none no reply), checked automatically while the profile sheet is open (60s interval) and on open; renamed to «فحص الاتصال».

## 1.0.55
- Clean rebuild of 1.0.54 after Android rejected the 1.0.54 file with "package appears invalid". The published 1.0.54 bytes were verified here and were structurally identical to 1.0.53 (same 391 entries, same v1+v2+v3 signature, same cert, zipalign ok, unzip -t ok, manifest readable, versionCode 10054) - the only manifest difference was versionCode/Name - so the rejection could not be reproduced from the file. 1.0.55 is built from a wiped app/build/outputs/apk with the same code plus a fresh package step.
- Verification run on the built file and on the served file: unzip -t, aapt2 badging, apkanalyzer manifest, apksigner verify (v1+v2+v3), zipalign -c 4.
- No emulator or system image exists in this environment, so no actual install was performed here.

## 1.0.56
- Built against stable Android 16 (compileSdk 36, targetSdk 36) instead of the preview platform 37. SDK platform 36 and build-tools 36.0.0 were installed for this. Note: 37 was already in use at 1.0.51, which installed on his phone, so this is insurance against a preview-SDK install rule, not a proven cause.
- Package analysis of 1.0.53 (installed) vs 1.0.55 (rejected): identical 391 entries and 9 dex files, no new res files, manifest differs only in versionCode/versionName, same AGP 8.13.2, same signing cert 11d7a5fc... across 1.0.38-1.0.55. Only the Kotlin code and three string resources changed. No installer-visible difference found.
- Verified on the built file: unzip -t, aapt2 badging (36/36), apksigner v1+v2+v3, zipalign -c 4, cert digest.

## Build rules (do not change without a reason)
- compileSdk and targetSdk stay on the latest STABLE platform: 36 (Android 16). Never a preview platform. 1.0.54 and 1.0.55 were built against the preview platform 37 and his phone rejected both at install with "package appears invalid"; 1.0.56, identical apart from compileSdk/targetSdk 36, installed first time. The preview platform was the cause even though the package structure, signature and manifest were otherwise identical to builds that installed.
- Debug variant only (assembleDebug), signed with /workspace/keys/release.jks through IPTV_KS_PASS.

## 1.0.57
- Connection indicator moved to the top of the Settings screen (it was only inside the account sheet) and rewritten: a plain verdict word (قوي/متوسط/ضعيف) in green/amber/red, the code-drawn wifi glyph with 3/2/1 arcs lit to match, the ms value and connection type as the detail line, and neutral states «لم يتم الفحص» / «لا يوجد اتصال» / «جارٍ الفحص» so it is never blank. Palette.Amber added. Renders in V58ConnectionShotsTest (six states in one image).
- build-tools 36.0.0 and SDK platform 36 installed locally for the stable build.

## 1.0.58
- Server pills moved into the top bar row, beside the profile avatar (ServerPills composable, compact Pill). Under 390dp width they keep a compact row of their own so nothing is clipped on small phones; the row also shrinks the avatar and the round buttons there.
- The four category tiles are gone from home (CategoryTiles kept in the file and the drawables kept in res, unused). Rails start at the top of the feed.
- Connection row: the "not checked" state now reads «لسه ما اتحملش فحص» instead of the old no-reply sentence.
- Renders: V59ShotsTest (360dp phone, 1920x1080 TV).

## 1.0.59
- Pills stay in the control row at every width: a `dense` Pill (10sp label, 4dp horizontal padding) is used under 390dp, the avatar and round buttons drop to 34dp there, and the tagline line is dropped on a narrow phone. Verified at 360dp: gear, bell, search, avatar, both pills and the logo all in one row, nothing clipped.
- The narrow fallback row from 1.0.58 is gone.

## 1.0.60
- Server pills removed from the top bar. The profile sheet now has one switch row (ServerSwitchRow + SwitchTrack): shows the active server, one tap flips to the other, same switchServer call so the «جاري تبديل السيرفر» card is unchanged.
- Tagline line removed; logo 44dp (38dp on narrow).
- All 78 colloquial Arabic strings rewritten into Modern Standard Arabic across errors, empty states, player, login, settings, dialogs and buttons. English file unchanged (meanings already matched).

## 1.0.61
- Server switch bug: the catalogue now carries an epoch (loadEpoch). Every section job remembers the epoch it started with and refuses to publish results if it has moved on, so a slow answer from the previous server can never land on the new server's screen. switchServer and login call invalidateCatalogue(), which bumps the epoch, cancels in-flight section jobs, clears every list and category, sets all three sections to IDLE and deletes the cached catalogue file, then loads home against the new server.
- The old code emptied the lists but left the sections LOADING when a load was in flight, so loadCatalogue's per-section guard skipped the new fetch entirely - that is why nothing appeared until the app was restarted.
- Home rails show the skeleton for an IDLE section as well as a LOADING one.
- SwitchInvalidationTest covers the invalidation.

## 1.0.62
- Update check bug: Updater.check trusted GitHub's /releases/latest, which follows creation date. Restoring older releases made v1.0.52 "latest" while v1.0.61 was the newest, so codeFromTag(10052) <= installed 10060 and the notice never appeared. check() now reads the whole release list, the repo update.json manifest on main, and /releases/latest, and picks the highest version code above the installed one (pickNewest). Drafts, pre-releases and releases with no APK are ignored. UpdaterChoiceTest covers the rule.
- NOTE: the fix only helps from 1.0.62 onwards; a phone on 1.0.60 or 1.0.61 still has the old check and needs 1.0.62 installed once by hand.

## Release policy (Dec 18, latest instruction)
- Keep exactly one release: /tmp/pub_keep.py prunes after every publish (KEEP_RELEASES = 1), highest version code kept. Every older rule about keeping releases is superseded by the user's own instruction; releases 1.0.38-1.0.61 were deleted on that instruction.
- The updater must never assume an older release exists, and it must work with a single release in the list: it compares the newest published versionCode against the installed one (Updater.check / pickNewest), covered by UpdaterChoiceTest including the one-release case.

## 1.0.63
- Login screen: a secondary WhatsApp line under the login button («للاستفسار عن الاشتراك عبر واتساب»), opening a chat with Messages.RENEW_PHONE (201020054085) and a prefilled MSA message. openWhatsApp() in ExpiryDialog.kt now returns whether it could open (whatsapp:// then wa.me); if neither works the screen shows a dialog with the number and a copy button.
- Render: V63LoginShotsTest (v63-login.png).

## 1.0.64
- Film detail hero: the poster + title Row now has fillMaxWidth. Without it the weighted title column was measured against an unbounded width, so the poster was pushed past the right edge of the screen and the title ran under it. Verified with a 1080x1920 Arabic render.
- Store listing shots: V64StoreShotsTest renders login, home, live and film detail at 1080x1920 in ar-EG.

## 1.0.65
- Release build (not debug) signed with the same stable keystore as 1.0.64: certificate SHA-256 11d7a5fcea7517a39a29d329393a7a39685fe58601b993617262d0c9c7ad8f04 on both, so it installs over 1.0.64 with no uninstall.
- Log redaction: Redact.kt strips everything below the host from any URL in an exception message before it reaches logcat, used by the login/switch, load and playback failure logs.
- Film detail hero fix carried over from 1.0.64.

## 1.0.66
- TV guide, off by default, live channels only: Epg.kt fetches the panel's XMLTV (/xmltv.php) and parses channel id, title, description and start/stop. The live channel list gains a guide entry and shows what is on now per channel; the guide screen shows today/tomorrow, the current programme with a progress bar, and what follows. A provider with no guide gets one plain sentence, never an empty grid.
- Parental lock, off by default: a 4-digit PIN stored as a salted SHA-256 (Pin.kt, per-install salt), locking whole categories and individual channels; a locked channel shows a padlock and asks for the PIN. Recovery without a reinstall: the subscription password clears the PIN and every lock.
- Both switches live in Settings; the home screen is untouched.

## 1.0.67
- Weak connection mode (session only, never persisted): WeakNet.kt decides from a rolling window (rebuffer ratio AND buffer starvation together, with confirmation and recovery windows) so a slow second or a channel that takes a moment to start never triggers it. The offer is an inline row at the top of the live channels screen with an enable button and a close control; it disappears when the connection recovers and stays dismissed once closed. Mode effects: longer pre-buffer, no background guide refresh until the guide is opened, automatic failover between the two servers on a failed load, and a manual switch in Settings.
- Epg.kt: a programme whose start time cannot be parsed is no longer admitted at epoch 0 (caught by EpgParserTest).
- Tests added: EpgParserTest (6), PinTest (6).

## 1.0.68
- Player watermark: the artwork the user sent (res/drawable-nodpi/watermark.jpg), 56dp at 35% opacity, bottom-start, drawn before the gesture layer and the controls so every control paints over it, with no pointer input of its own. Visible only while playing and only on the player screen.
- User-Agent: UserAgents.APP = "GhonemTv/" + BuildConfig.VERSION_NAME, tried first; the panel-whitelisted okhttp/3.8.0 value stays in ALL as the fallback. NOTE: the okhttp/3.8.0 string is a header constant, not the library version - the app resolves okhttp 4.12.1.

## 1.0.69
- Only the watermark: 1.0.68's User-Agent branding is reverted in full, so every request the app makes to a provider carries exactly what it carried before, streams included. The app still ships okhttp 4.12.1; the "okhttp/3.8.0" header string is unchanged and intentional.

## 1.0.70
- Player exit: onDispose now stops the player, clears its media items, releases it and evicts the app's OkHttp keep-alive pool (AppState.releaseStreamConnections), so no socket of the session survives the close. Every exit path (the ✕, the back gesture, the system back) ends in the same onClose, so all of them run this.

## 1.0.71
- Low-memory pass: Coil memory cache 20% -> 12% of app memory, disk cache 200MB -> 64MB; the parsed guide is trimmed to a 48-hour window after parsing (a full XMLTV can be tens of thousands of programmes). Player release and connection eviction from 1.0.70 are in this build too.
- APK 13,362,755 bytes. Composition: dex 26.6MB across classes.dex/classes3.dex/classes4.dex (compressed to most of the archive), res 2.9MB, no native libs.

## 1.0.72
- Expiry notice: a small card (max 320dp, 74% width) on the dark palette with a gold-to-violet hairline border and a soft violet glow, the app logo as its badge, gold title, 12sp body, and the two actions side by side («حسنا» and «تواصل معنا عبر واتساب»).

## 1.0.73
- One film, one connection: the resume position is passed to setMediaItem(item, startAt) instead of a seekTo after prepare, because a seek on a progressive stream closes the first HTTP request and opens a second one - which a panel counts as a second connection. Any candidate switch now stops and clears the previous media item first.
- App exit closes the stream: a lifecycle observer on the player screen stops the player and evicts the socket pool on ON_STOP, so leaving the app ends the session even before composition is disposed; ON_START re-prepares if the player is idle.

## 1.0.74
- No idle sockets: the API OkHttp client and Coil's image client both use ConnectionPool(0, 1s), so a finished request closes its socket instead of being kept alive for five minutes. A panel that counts every open socket from the line was seeing the film's API socket plus the stream socket as two connections for one film. The player also evicts idle sockets right before it prepares the stream.

## 1.0.75
- Seek path: the media data source sends "Connection: close" on every request, so the request that a seek replaces is closed by the server instead of sitting in HttpURLConnection's keep-alive cache while the seek's Range request opens. Live playback is unaffected (it is one long request).

## 1.0.76
- Keep screen on: FLAG_KEEP_SCREEN_ON is set on the activity window while the player reports isPlaying, and cleared when playback stops or the player screen is disposed. The view-level keepScreenOn stays as a second line. Previously only the PlayerView carried the flag, and a re-attached view drops it, so the screen timed out mid-playback.

## Standing rule (18 Dec 2026)
- v1.0.76 is permanent. Its tag, its release and its APK asset are never deleted, replaced or
  re-uploaded: it is the base download link given to people who do not have the app. Releases are
  never pruned again; every new version goes to a new tag beside it. The publish routine no longer
  deletes anything. Changing anything about that release needs the user's word first.

## 1.0.77 - D-pad navigation

He wrote this batch himself on branch release/1.0.77 (commit 37bf3d9). Reviewed, kept, and
extended here.

What his commit does: requests keyboard input mode when the device reports TV or leanback;
focus starts on the home bottom bar instead of after a 250ms delay; the login fields take
focus and D-pad up/down moves between them while the on-screen keyboard is suppressed on a
remote; the player's play button and channel list take focus, the root traps focus, and Back
closes the channel list before it closes the player; tvClickable now declares canFocus.

What was added on top: the window is made focusable in touch mode on a TV/leanback device, so
a box that reports touch mode still delivers arrow keys to Compose; the three player focus
requests and the login focus request are wrapped so a request for a target that is not
composed yet cannot crash the screen.

Known and reported: every card in the app already goes through tvClickable, so cards were
already focus targets with a violet focus ring and bring-into-view; whether his box now moves
between them is unverified without the device.

## 1.0.78 - the focus ring over the artwork

The ring was drawn by a `border` on the card node, so the poster, which is drawn after it,
covered it. `tvFocusVisual` now draws the ring and its halo inside one `drawWithContent`, after
the content. The 1.05 lift went with the graphics layer that was suppressing the ring; a ring
that shows beats a lift that hides it.

Proof: FocusRenderTest's walk, frame focus-4-left, shows the film card 210 in the Films rail
with the ring on top of its artwork. RingProbeTest renders a card with an opaque child and the
ring forced on, so a regression shows up without a remote.

## 1.0.83 - landscape phone by default, with a portrait switch

`MainActivity` sets the requested orientation from `state.portrait` and the `tv` flag inside a
`LaunchedEffect(state.portrait, tv)`, so flipping the switch re-applies it without a restart:
`SCREEN_ORIENTATION_SENSOR_LANDSCAPE` unless the switch is on, and nothing at all on a TV. The
flag lives in `Store.portraitMode()` / `AppState.portrait` (pref key `portrait_mode`, default
false). `SettingsScreen` shows one row, `set_portrait`, inside the behaviour card, guarded by
`if (!LocalTv.current)`.

`ChannelCardGrid` columns are now `maxWidth >= 1600.dp -> 4`, `>= 840.dp -> 3`, else 2, so a
landscape phone (~870dp) gets three.

Renders: V83ShotsTest, `v83-channels-land.png` (three columns) and `v83-settings-behaviour.png`
(the portrait row, off). Not verified on the device: that the phone honours the lock through the
player, which sets its own orientation, and how the switch reads at arm's length.

## 1.0.84 - the login screen on a landscape phone

A landscape phone pushed the form off the bottom: the logo, name and hint filled the height and the
password field was cut by the edge. `LoginScreen.kt` is now a `BoxWithConstraints` with the screen
split into two blocks, `branding` (logo, update card, "GhonemTv", hint) and `form` (both fields, the
password toggle, the button, the WhatsApp line, the error, the server row). When it is not a TV and
`maxWidth > maxHeight`, the two sit in a `Row` of two equal columns inside a `verticalScroll`
Column, so a very short landscape screen can still scroll to everything. Every other case draws the
same single centred column with the same 420dp cap and the same spacers, so portrait and TV are
byte-for-byte the old layout. The WhatsApp number dialog moved to screen level so it is not declared
once per branch.

Renders: V84ShotsTest, `v84-login-land.png`, `v84-login-land-update.png` (tallest branding case),
`v84-login-portrait.png`, `v84-login-tv.png`. Not verified on the device: scrolling on a real short
screen, and how the keyboard covers the form when a field is focused in landscape.

## 1.0.85 - the top of the film and series screens

His screenshot: the top of the film screen spent its height on three blocks and a gap (the app bar,
the title row, the category row) before the backdrop started, and on a landscape phone the play
button sat below the fold. Now:

- `AppState.detailOpen` is set by `MovieDetailScreen` and `SeriesDetailScreen` through a
  `DisposableEffect` (cleared on dispose), and `HomeScreen` skips its `TopBar` while it is true.
- Both screens draw one `ScreenHeader` with `topInset = false` (home already clears the status bar
  for the whole column) and `compact = landscape`, with the category chip in its `trailing` slot.
  The separate category row is gone.
- The film hero is 170dp in landscape instead of 190, which keeps the play row above the bottom bar.
- `HeroFallback` takes `showText = false` on both detail screens: it used to draw the title and
  rating under the overlay that already draws them, so the hero showed two overlapping titles
  whenever the panel gave no artwork.

Renders: V85ShotsTest, `v85-movie-detail-land.png`, `v85-movie-detail-portrait.png`,
`v85-series-detail-land.png`, and `v85-home-with-bar.png` / `v85-home-no-bar.png` proving the app
bar disappears when `detailOpen` is set. Not verified on the device: how it looks with real
artwork, and the series screen's episode list (the render harness cannot run LaunchedEffect, so it
shows its loading state).

### 1.0.85 rebuilt in place - series top, episode strip, one load per open

- `SeriesDetailScreen` cover is 110dp in landscape and 160dp in portrait (was 180/230).
- `PlayerScreen` draws an episode strip above its control bar when the film being played is an
  episode and the series' list is known: a `LazyRow` of "S1 E3" chips, the current one filled, a tap
  on another switches playback through the existing `playEpisode`. Backed by the new
  `AppState.cachedEpisodes(seriesId)`.
- `login()` now calls `loadCatalogue()` (all three sections) instead of `loadHome()`, so the lists
  are fetched once per app open, and it only calls `invalidateCatalogue()` when the account changed
  - a same-account launch keeps what is on screen and refreshes behind it instead of wiping the
  lists and the disk cache. `loadCatalogue` no longer sets a section to LOADING when that section
  already has content, so no spinner covers a list that is already there. Section entry still goes
  through `ensureSection`, which only fetches when the section is IDLE or failed empty.

### 1.0.85 second rebuild - the artwork itself comes down

`MovieDetailScreen`: hero 104dp landscape / 140dp portrait (was 170/260), with a 60x88 poster
beside the title instead of a 92x138 one. `SeriesDetailScreen`: cover 96dp landscape / 120dp
portrait (was 110/160). The banner keeps the gradient and the monogram fallback, the title, the
rating and the category chip; everything below it starts that much higher.

### 1.0.85 third rebuild - banner height follows the screen

`MovieDetailScreen`: `heroHeight = (min(screenWidthDp, screenHeightDp) * 0.20f).dp.coerceIn(76, 200)`,
poster 0.68 x 0.82 of it. `SeriesDetailScreen`: 0.17f, clamped 64..180. A landscape phone gets 82dp,
a portrait phone 82dp, a 720dp-tall TV 144dp.

## 1.0.86 - series favourites

`FavouriteButton` in BrowseTabs.kt is the labelled control: outlined star plus the add label, filled
star plus the in-list label. The series screen draws it directly under the header, outside the
season and episode lists, so it is there whatever state the screen is in; the entry is
`FavEntry("series:<id>", "series", name, category, cover, id, "")` through the existing
`toggleFavourite`, which writes `favList` and the store, so it survives a restart and is per account.

`FavouritesTab` now opens a series instead of trying to play it: an entry with kind "series" builds a
`SeriesItem` from the stored fields and pushes `SeriesDetailScreen`, the same screen the series tab
opens. Films still go straight to `playFromFav`.

### 1.0.86 rebuilt - saved users on the login screen

`SavedAccount` gained `expires`, written from `connected.auth?.expires` on every successful login and
kept in the accounts JSON. `AppState.accountState()` turns it into WORKING / EXPIRED / UNKNOWN by
parsing "yyyy-MM-dd HH:mm:ss" (or epoch seconds) and comparing with now. `switchToAccount` no longer
refuses when the typed username already matches, so picking the same name on the login screen signs
in. LoginScreen draws a pill above the fields ("تبديل الحساب" plus the count) and a dialog listing
each saved login with its server label and state, the active one marked, a two-tap remove, and "إضافة
حساب" which closes the list and clears the fields. No host, port or address appears anywhere in it.
