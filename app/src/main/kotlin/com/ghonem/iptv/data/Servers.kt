package com.ghonem.iptv.data

data class ServerConfig(val id: String, val label: String, val baseUrl: String)

/**
 * ============================================================
 *  المكان الوحيد اللي بيتعدل فيه السيرفرات.
 *
 *  عشان تضيف سيرفر جديد: ضيف سطر واحد زي اللي تحت بالظبط،
 *  وبس. التطبيق هيوريه للمستخدم باسم "سيرفر ٣" وهكذا.
 *
 *  تنبيه: أي دومين جديد لازم يتضاف كمان في
 *  app/src/main/res/xml/network_security_config.xml
 *
 *  الترتيب هنا هو ترتيب ظهور السيرفرات عند المستخدم.
 * ============================================================
 */
object Servers {

    val list: List<ServerConfig> = listOf(
        ServerConfig(id = "s1", label = "سيرفر ١", baseUrl = "http://un-cf.space:2095"),
        ServerConfig(id = "s2", label = "سيرفر ٢", baseUrl = "http://wx-sm.co:2095")
    )

    fun byIndex(index: Int): ServerConfig = list.getOrElse(index) { list.first() }

    fun indexOfId(id: String): Int = list.indexOfFirst { it.id == id }.coerceAtLeast(0)
}
