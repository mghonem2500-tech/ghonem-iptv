package com.ghonem.iptv.data

data class Category(val id: String, val name: String)

data class LiveChannel(
    val id: Int,
    val name: String,
    val icon: String?,
    val categoryId: String?,
    val epgId: String?,
    val url: String? = null
)

data class VodItem(
    val id: Int,
    val name: String,
    val icon: String?,
    val rating: String?,
    val ext: String,
    val categoryId: String?,
    val url: String? = null
)

data class SeriesItem(
    val id: Int,
    val name: String,
    val cover: String?,
    val rating: String?,
    val categoryId: String?
)

data class Episode(
    val id: String,
    val title: String,
    val season: Int,
    val number: Int,
    val ext: String,
    val icon: String?
)

data class AuthResult(val status: String?, val expires: String?)

data class PlayRequest(
    val url: String,
    val title: String,
    val subtitle: String,
    val kind: String,
    val key: String,
    val icon: String?,
    val id: String,
    val ext: String
)
