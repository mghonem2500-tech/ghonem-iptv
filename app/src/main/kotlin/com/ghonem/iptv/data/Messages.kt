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

    // ---- Renewal reminder. Days only: no dates, no ids, no addresses. ----

    const val RENEW_TITLE = "اشتراكك قرّب يخلص"
    const val EXPIRED_TITLE = "اشتراكك خلص"
    const val RENEW_OK = "حسنا"
    const val RENEW_WHATSAPP = "كلّمنا على واتساب"
    const val WHATSAPP_MISSING = "مفيش واتساب على الجهاز ده"

    /** The provider's renewal number, in the international form WhatsApp expects. */
    const val RENEW_PHONE = "201020054085"

    /** What the WhatsApp button offers to send. One plain sentence, in his voice. */
    const val RENEW_WHATSAPP_TEXT = "السلام عليكم، عايز أجدّد اشتراك مشغل IPTV."

    /** One sentence for the reminder, from the number of days the licence check returned. */
    fun renewalLine(daysLeft: Int): String = when {
        daysLeft < 0 -> "الاشتراك انتهى. عايز تجدد؟ كلّمنا على واتساب."
        daysLeft == 0 -> "الاشتراك بينتهي النهاردة. عايز تجدد؟ كلّمنا على واتساب."
        daysLeft == 1 -> "باقي يوم واحد على آخر الاشتراك. عايز تجدد؟ كلّمنا على واتساب."
        daysLeft == 2 -> "باقي يومين على آخر الاشتراك. عايز تجدد؟ كلّمنا على واتساب."
        else -> "باقي " + daysLeft + " أيام على آخر الاشتراك. عايز تجدد؟ كلّمنا على واتساب."
    }
}
