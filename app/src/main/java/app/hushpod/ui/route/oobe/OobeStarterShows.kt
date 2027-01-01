package app.hushpod.ui.route.oobe

import android.os.Parcelable
import app.hushpod.api.model.PodcastPreviewModel
import kotlinx.coroutines.CancellationException
import kotlinx.parcelize.Parcelize

/** Search provides a feed URL. Chart entries need one lookup, only if selected. */
@Parcelize
internal data class SetupShow(
    val id: String,
    val title: String,
    val author: String,
    val feedUrl: String?,
    val artwork: String = "",
    val country: String = "",
) : Parcelable

internal fun PodcastPreviewModel.setupShow(country: String): SetupShow? {
    val id = appleId ?: return null
    if (!fetchUrl.startsWith("https://") && fetchUrl != "itunes-lookup:$id") return null
    return SetupShow(id, title, author, fetchUrl.takeIf { it.startsWith("https://") }, imageUrl, country)
}

internal fun List<SetupShow>.toggle(show: SetupShow): List<SetupShow> =
    if (any { it.id == show.id }) filterNot { it.id == show.id } else this + show

internal suspend fun addSelectedShows(
    selected: List<SetupShow>,
    lookup: suspend (String, String) -> String,
    subscribe: suspend (String) -> Unit,
): List<SetupShow> {
    val failed = mutableListOf<SetupShow>()
    for (show in selected) {
        try {
            val url = show.feedUrl ?: lookup(show.id, show.country)
            require(url.startsWith("https://"))
            subscribe(url)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed.add(show)
        }
    }
    return failed
}

internal val starterShows =
    listOf(
        SetupShow("121493675", "NPR News Now", "NPR", "https://feeds.npr.org/500005/podcast.xml"),
        SetupShow("1482575855", "Short Wave", "NPR", "https://feeds.npr.org/510351/podcast.xml"),
        SetupShow("523121474", "TED Radio Hour", "NPR", "https://feeds.npr.org/510298/podcast.xml"),
        SetupShow("394775318", "99% Invisible", "Roman Mars", "https://feeds.simplecast.com/BqbsxVfO"),
        SetupShow("290783428", "Planet Money", "NPR", "https://feeds.npr.org/510289/podcast.xml"),
    )
