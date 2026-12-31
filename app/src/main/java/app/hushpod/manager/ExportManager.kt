package app.hushpod.manager

import android.content.Context
import android.text.format.DateFormat
import app.hushpod.api.db.AppDatabase
import app.hushpod.backup.portable
import app.hushpod.api.opml.model.OpmlBody
import app.hushpod.api.opml.model.OpmlFile
import app.hushpod.api.opml.model.OpmlHead
import app.hushpod.scanner.StationPortabilityManager
import java.io.File
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

class ExportManager(
    val db: AppDatabase
) {
    suspend fun exportAsOpml(
        context: Context
    ): Pair<File, Int> {
        val subscriptions = db.podcastSubscriptions().allSortedByLastUpdate()
        val podcasts = subscriptions.map { it.podcast }.filter { it.portable() }.map { it.copy(link = "") }
        val stations = db.stations().getActiveStationsSync()

        val outlines = StationPortabilityManager.buildOpmlOutlinesWithStations(
            podcasts = podcasts,
            stations = stations,
            excludePrivateFeeds = true
        )

        val dateCreated = ZonedDateTime.now().format(
            DateTimeFormatter.ofPattern("d MMM yy HH:mm:ss Z", Locale.US)
        )

        val opmlFile = OpmlFile(
            version = "2.0",
            head = OpmlHead(
                title = "Yada Yada Subscriptions & Stations",
                dateCreated = dateCreated
            ),
            body = OpmlBody(
                outlines = outlines
            )
        )

        val file = getExportFile(context, "opml")
        file.writeText(opmlFile.toString())
        return file to (subscriptions.size - podcasts.size)
    }

    companion object {
        fun getExportDirectory(context: Context): File {
            return File(context.cacheDir, "export")
        }

        fun getExportFile(context: Context, extension: String): File {
            val exportDir = getExportDirectory(context)
            exportDir.deleteRecursively()
            exportDir.mkdirs()

            val timestamp = DateFormat.format("yyyy-MM-dd_HHmm", Date()).toString()
            return File(exportDir, "Export_$timestamp.$extension")
        }
    }
}