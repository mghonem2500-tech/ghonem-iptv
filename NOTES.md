# Handover notes — Ghonem IPTV

Written 2026-12-16 by the build agent that shipped 1.0.27, for whoever continues.

## What this is

Android IPTV player for Mohamed Ghonem. Kotlin, Jetpack Compose, Media3/ExoPlayer, single module,
minSdk 23, Arabic RTL dark UI, forced landscape playback. Empty player by design: no content is
bundled and nothing is sold inside it. Login is username + password against an Xtream panel.
The panel addresses live in `app/src/main/kotlin/com/ghonem/iptv/data/Servers.kt` only.

Public repo: https://github.com/mghonem2500-tech/ghonem-iptv (source + releases).

## Version rule

`versionCode = major*10000 + minor*100 + patch`, so 1.0.28 is 10028. `versionName` matches the tag
(`v1.0.28`). The in-app updater parses the release tag the same way and compares against
`BuildConfig.VERSION_CODE`. Set both in `app/build.gradle.kts` and in `update.json`.

## Build

The source tree is `/workspace/ghonem-iptv`. It is NOT a git checkout; publishing copies it into a
clone (below).

```bash
export JAVA_HOME=$HOME/tools/jdk-17.0.21.1+2
export ANDROID_HOME=$HOME/android-sdk
export PATH=$JAVA_HOME/bin:$PATH
$HOME/tools/gradle-8.14.3/bin/gradle -p /workspace/ghonem-iptv :app:assembleDebug --console=plain --no-daemon
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. A Kotlin recompile can take longer than a
100–120 second tool call; just run Gradle again rather than changing flags.

Verify before publishing:

```bash
BT=$HOME/android-sdk/build-tools/37.0.0
$BT/aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk | head -3   # versionCode/Name
$BT/zipalign -c -p 4 app/build/outputs/apk/debug/app-debug.apk
$BT/apksigner verify --print-certs app/build/outputs/apk/debug/app-debug.apk
sha256sum app/build/outputs/apk/debug/app-debug.apk
```

The debug variant is the shipping packaging here: it is what installs on his phone. Its signing
certificate SHA-256 is `555fe858fbe491e0a7c8f1fa9780865b049c674c73cf6f3943f1ab5c7d95180b`.

## Signing — open item

There is no release keystore in this environment. `app/build.gradle.kts` only creates a `release`
signing config when `keystore.properties` exists (`hasReleaseKey`), so every build so far is
debug-signed. A real release key still needs to be generated and stored in the vault; do not put it
or its password in the repo or in any chat message.

## Publishing a release

1. Bump `versionCode`/`versionName` in `app/build.gradle.kts`, and `update.json`
   (`versionCode`, `versionName`, `apkUrl` for the new tag, `sha256`, Arabic `notes`).
2. Get the GitHub token into a file (never echo it):

   ```bash
   tools vault write-file --key password --name "GitHub token - Ghonem apps" \
     --return-channel app_chat --json
   # writes /home/sandbox/.vault/github-token-ghonem-apps-<id>/password
   ```

3. Clone, copy sources, commit, push, create the release, upload the asset, then delete every other
   release — the repo must hold only the newest build. A Python script with `urllib` is the reliable
   route (the token stays in a header, never in a URL on the command line):

   - clone `https://x-access-token:<TOKEN>@github.com/mghonem2500-tech/ghonem-iptv.git`
   - copy `app/src`, `app/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts`,
     `gradle.properties`, `README.md`, `NOTES.md`, `update.json`
   - `POST /repos/:repo/releases` with `tag_name`, `name`, `target_commitish: main`, `body`
   - `POST https://uploads.github.com/repos/:repo/releases/:id/assets?name=GhonemIPTV-X.Y.Z.apk`
     with `Content-Type: application/vnd.android.package-archive`
   - `DELETE /repos/:repo/releases/:id` for every other release
4. Verify: `curl -sIL https://github.com/mghonem2500-tech/ghonem-iptv/releases/latest` returns the
   new tag, and the downloaded asset's sha256 matches the built APK.
5. `rm -rf` the vault scratch directory afterwards.

Standing rule from the user: delete the previous release and its asset in the same run as the new
one, and confirm the new link resolves afterwards.

## What is in 1.0.28

- Two servers only (`سيرفر ١` = `http://un-cf.space:2095`, `سيرفر ٢` = `http://wx-sm.co:2095`).
  No host, port, path or URL is shown anywhere in the UI: error text, retry states, the profile
  sheet and the player all print neutral wording. `AppState.friendly()` is the single place that
  rewrites an exception message so it cannot leak an address.
- Server buttons with a switching state (`جاري التحويل`), and the last server per account is kept.
- Readable Arabic expiry (`d MMMM yyyy`, `باقي N يوم · ينتهي …`, red `منتهي`).
- Round profile button → profile sheet: username, status, expiry, current server (neutral label),
  app version, live connection indicator (timed request every 5 s while the sheet is open; under
  150 ms green, under 400 ms amber, slower or failed red, milliseconds shown), connection type
  (واي فاي / بيانات) from `ConnectivityManager`.
- Multi-account: saved accounts list with the active one marked, switching with the same switching
  treatment, add (validated like login), delete with confirm, last account restored on launch,
  server remembered per account.
- Player: automatic retry of the same link twice with `بيحاول تاني…`, then a plain failure message;
  picture in picture (16:9, controls hidden while small, API 26+); live channel list overlay
  (`قنوات`) that zaps within the same category.
- Films and series grids: sort bar (الافتراضي / أبجدي / الأعلى تقييمًا).
- Search is scoped to the tab it was opened from, shows `بتبحث في: …`, and recent searches are
  tagged per scope.
- Film and series detail screens show the category the panel reports (`category_id` from
  `get_vod_info` / `get_series_info`) as tappable chips; ids are resolved to names through the
  catalogue when the panel sends only ids; nothing is shown when the panel sends nothing.

## Open items

1. **Render harness is broken.** `ScreenRenderTest` renders composables to PNGs under
   `app/build/screenshots/` with Robolectric. It worked up to 1.0.26; since then the
   `:app:testDebugUnitTest` task never finishes inside a 120-second call. What was tried: pinning
   `@Config(sdk = [34])`, adding `app/src/test/resources/robolectric.properties` (`sdk=34`),
   `robolectric.offline=true` with `robolectric.dependency.dir` pointing at the cached
   `android-all-instrumented-14-robolectric-10818077-i7` jar (Maven Central is unreachable from
   this sandbox), raising the test heap to 1536 MB, and guarding the one infinite animation behind
   `LocalInspectionMode`. None of it made the task complete. Background runs are killed when the
   call returns. Next ideas: run the renderer as a plain JUnit `main` outside Gradle so it can use
   a whole call, or move rendering to a machine that can reach Maven Central.
2. **Nothing visual has been verified since 1.0.26.** The profile sheet, server buttons, live
   channel overlay, sort bars, scoped search and category chips have never been photographed.
3. Items the user dropped: offline download of a film, and a watch-history screen. متابعة المشاهدة
   on the home feed stays as it is and is not a history screen.
4. Deferred: release keystore, TV tier, EPG / catch-up.
5. The subscription password was visible in a chat screenshot and should be changed by the user.

## Ground rules that are still in force

- Never decompile or copy another app's code or resources; never repackage or redistribute an APK.
- Never put the keystore, its password or the GitHub token in the repo or in a chat message.
- Do not describe the app as secure or encrypted.
- Every published release deletes the previous one in the same run.
