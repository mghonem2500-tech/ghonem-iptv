package com.ghonem.iptv.data

/**
 * Every sentence the app is allowed to show when something fails.
 *
 * The rule from the owner: no path, no status code, no user agent, no per-attempt list,
 * no exception text. One plain sentence that says which kind of failure it is, and the
 * technical reason goes to logcat instead.
 *
 * Three outcomes matter in Egypt, where an ISP can block a panel while the phone still
 * looks online, so "no internet" and "cannot reach the server" must not read the same.
 */
object Messages {

    /** The server answered and rejected the username or password (401/403 included). */
    const val CREDENTIALS = "بيانات الدخول غير صحيحة"

    /** The phone itself reports no network at all. */
    const val NO_NETWORK = "النت مش متصل"

    /** No answer, timeout, unknown host, refused or reset connection, TLS failure, or anything else. */
    const val CANNOT_REACH =
        "مش قادر يوصل للسيرفر. لو النت شغال، ممكن الرابط محجوب من الشبكة — جرّب سيرفر تاني أو استخدم VPN"

    /** A list, a film or a series could not be fetched after a working login. */
    const val LOAD_FAILED = "مش قادر أحمّل البيانات من السيرفر دلوقتي. جرّب تاني."

    /** Playback gave up. */
    const val PLAY_FAILED = "مش قادر يشغّل القناة دي دلوقتي. جرّب تاني."
}
