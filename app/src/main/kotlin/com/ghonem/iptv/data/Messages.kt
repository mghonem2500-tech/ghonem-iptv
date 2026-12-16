package com.ghonem.iptv.data

/**
 * Every sentence the app is allowed to show when something fails.
 *
 * The rule from the owner: no path, no status code, no user agent, no per-attempt list,
 * no exception text. One plain sentence, and the technical reason goes to logcat instead.
 */
object Messages {

    /** Wrong password, or the server is down. Used when the two cannot be told apart. */
    const val LOGIN_UNKNOWN =
        "بيانات الدخول غير صحيحة، أو السيرفر مش متاح دلوقتي. جرّب تاني أو غيّر السيرفر."

    /** The panel answered and said the username or password is wrong. */
    const val LOGIN_CREDENTIALS =
        "بيانات الدخول غير صحيحة. راجع اسم المستخدم وكلمة المرور وجرّب تاني."

    /** The panel never answered: every path failed, or the network did. */
    const val LOGIN_SERVER =
        "السيرفر مش متاح دلوقتي. جرّب تاني أو غيّر السيرفر."

    /** A list, a film or a series could not be fetched after a working login. */
    const val LOAD_FAILED =
        "مش قادر أحمّل البيانات من السيرفر دلوقتي. جرّب تاني."

    /** Playback gave up. */
    const val PLAY_FAILED =
        "مش قادر يشغّل القناة دي دلوقتي. جرّب تاني."
}
