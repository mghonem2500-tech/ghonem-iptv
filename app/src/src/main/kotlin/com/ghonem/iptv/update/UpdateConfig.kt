package com.ghonem.iptv.update

/**
 * مكان ملف التحديث. بيتقرأ من الريبو العام على جيت هاب.
 * بيتغير مرة واحدة لما الريبو يتعمل.
 */
object UpdateConfig {
    const val MANIFEST_URL: String = "https://github.com/mghonem2500-tech/ghonem-iptv/releases/latest/download/update.json"
    const val RELEASES_PAGE: String = "https://github.com/mghonem2500-tech/ghonem-iptv/releases/latest"
}
