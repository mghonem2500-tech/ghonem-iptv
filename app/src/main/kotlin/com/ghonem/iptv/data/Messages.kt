package com.ghonem.iptv.data

import android.content.Context
import com.ghonem.iptv.R

/**
 * Every sentence the app is allowed to show when something fails, and the renewal copy.
 * All of it lives in resources now (values/ Arabic, values-en/ English); this object is only
 * the door the rest of the code goes through, so the rule stays in one place: one plain
 * sentence, no path, no status code, no exception text.
 */
object Messages {

    fun credentials(context: Context): String = context.getString(R.string.msg_credentials)
    fun noNetwork(context: Context): String = context.getString(R.string.msg_no_network)
    fun cannotReach(context: Context): String = context.getString(R.string.msg_cannot_reach)
    fun loadFailed(context: Context): String = context.getString(R.string.msg_load_failed)
    fun playFailed(context: Context): String = context.getString(R.string.msg_play_failed)

    fun renewTitle(context: Context): String = context.getString(R.string.renew_title)
    fun expiredTitle(context: Context): String = context.getString(R.string.expired_title)
    fun renewOk(context: Context): String = context.getString(R.string.renew_ok)
    fun renewWhatsApp(context: Context): String = context.getString(R.string.renew_whatsapp)
    fun renewHint(context: Context): String = context.getString(R.string.renew_hint)
    fun whatsappMissing(context: Context): String = context.getString(R.string.whatsapp_missing)
    fun renewalText(context: Context): String = context.getString(R.string.renew_whatsapp_text)

    /** How many days are left, in words. Days only: no dates, no ids, no addresses. */
    fun daysLine(context: Context, daysLeft: Int): String = when {
        daysLeft <= 0 -> context.getString(R.string.days_today)
        daysLeft == 1 -> context.getString(R.string.days_one)
        daysLeft == 2 -> context.getString(R.string.days_two)
        else -> context.getString(R.string.days_many, daysLeft)
    }

    /** The provider's renewal number, in the international form WhatsApp expects. */
    const val RENEW_PHONE = "201020054085"
}
