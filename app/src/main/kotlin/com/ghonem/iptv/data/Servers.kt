package com.ghonem.iptv.data

data class ServerConfig(val id: String, val label: String, val baseUrl: String)

/**
 * ============================================================
 *  المكان الوحيد اللي بيتعدل فيه السيرفرات.
 *
 *  عشان تضيف رابط جديد: ضيف سطر واحد زي اللي تحت بالظبط،
 *  وبس. التطبيق هيوريك السيرفر الجديد لوحده باسم "رابط ٣"
 *  وهكذا، من غير أي تعديل تاني في الكود.
 *
 *  الترتيب هنا هو ترتيب ظهور الروابط عند المستخدم.
 * ============================================================
 */
object Servers {

    val list: List<ServerConfig> = listOf(
        ServerConfig(id = "s1", label = "رابط ١", baseUrl = "http://g6.un-cf.space:2095"),
        ServerConfig(id = "s2", label = "رابط ٢", baseUrl = "http://wx-sm.co:2095"),
        ServerConfig(id = "s3", label = "رابط ٣", baseUrl = "http://un-cf.space:2095")
    )

    fun byIndex(index: Int): ServerConfig = list.getOrElse(index) { list.first() }

    fun indexOfId(id: String): Int = list.indexOfFirst { it.id == id }.coerceAtLeast(0)
}
