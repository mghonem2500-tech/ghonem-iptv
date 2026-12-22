package com.ghonem.iptv.data

/** What the loading screen shows for one section of the catalogue. */
enum class SectionState { IDLE, LOADING, DONE, FAILED }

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
    val url: String? = null,
    // Unix seconds the panel says the title was added. The home rails show the newest six, so
    // this is what orders them; 0 means the panel did not say.
    val added: Long = 0
)

data class SeriesItem(
    val id: Int,
    val name: String,
    val cover: String?,
    val rating: String?,
    val categoryId: String?,
    val added: Long = 0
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

/** One saved login, so several subscriptions can live in the app at once. */
/** How a saved login looks from the expiry the panel last reported. */
enum class AccountState { WORKING, EXPIRED, UNKNOWN }

data class SavedAccount(
    val user: String,
    val pass: String,
    val serverIndex: Int,
    /** What the panel said the subscription expires on, last time this account was used. */
    val expires: String? = null
)

data class PlayRequest(
    val url: String,
    val title: String,
    val subtitle: String,
    val kind: String,
    val key: String,
    val icon: String?,
    val id: String,
    val ext: String,
    // Only for episodes: which series, season and number this is, so the player can
    // offer the next one without asking the network again.
    val seriesId: Int? = null,
    val season: Int? = null,
    val number: Int? = null
)

/** Extra metadata for one film or series, from get_vod_info / get_series_info. */
data class TitleDetails(
    val plot: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    val released: String? = null,
    val duration: String? = null,
    val rating: String? = null,
    val backdrop: String? = null,
    val poster: String? = null
)
