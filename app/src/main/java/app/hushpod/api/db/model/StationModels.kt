package app.hushpod.api.db.model

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.ForeignKey.Companion.CASCADE
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.util.UUID

enum class PodcastShowTypeOverride(val dbValue: String, val label: String) {
    AUTO("AUTO", "Automatic"),
    NEWS("NEWS", "Latest episode only"),
    SERIAL("SERIAL", "In order from the start"),
    EPISODIC("EPISODIC", "Any order");

    companion object {
        fun fromDb(raw: String?): PodcastShowTypeOverride =
            entries.firstOrNull { it.dbValue.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
    }
}

// Schema compatibility for existing v24 libraries. No DAO reads or writes these legacy records.
@Entity(
    tableName = "station",
    indices = [
        Index(value = ["sort_order"]),
        Index(value = ["source_folder_id"])
    ]
)
data class StationModel(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "icon_id")
    val iconId: String = "Coffee",
    @ColumnInfo(name = "accent_color")
    val accentColor: String = "#D0BCFF",
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "scope")
    val scope: String = "SELECTED_SHOWS",
    @ColumnInfo(name = "mode")
    val mode: String = "MY_ORDER",
    @ColumnInfo(name = "duration_filter")
    val durationFilter: String = "ANY",
    @ColumnInfo(name = "recency_filter")
    val recencyFilter: String = "ANYTIME",
    @ColumnInfo(name = "day_start_hour", defaultValue = "0")
    val dayStartHour: Int = 0,
    @ColumnInfo(name = "downloaded_only", defaultValue = "0")
    val downloadedOnly: Boolean = false,
    @ColumnInfo(name = "keep_offline_count")
    val keepOfflineCount: Int? = 5,
    @ColumnInfo(name = "fallback")
    val fallback: String = "KEEP_PLAYING",
    @ColumnInfo(name = "rollover_station_id")
    val rolloverStationId: String? = null,
    @ColumnInfo(name = "filter_level")
    val filterLevel: String? = null,
    @ColumnInfo(name = "filter_explicit")
    val filterExplicit: Boolean? = null,
    @ColumnInfo(name = "filter_religious")
    val filterReligious: Boolean? = null,
    @ColumnInfo(name = "ad_policy")
    val adPolicy: String? = null,
    @ColumnInfo(name = "speed")
    val speed: Float? = null,
    @ColumnInfo(name = "hold_until_clean", defaultValue = "0")
    val holdUntilClean: Boolean = false,
    @ColumnInfo(name = "source_folder_id")
    val sourceFolderId: String? = null,
    @ColumnInfo(name = "resume_episode_id")
    val resumeEpisodeId: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long? = null
)

@Entity(
    tableName = "station_show",
    primaryKeys = ["station_id", "origin"],
    foreignKeys = [
        ForeignKey(
            entity = StationModel::class,
            parentColumns = ["id"],
            childColumns = ["station_id"],
            onDelete = CASCADE
        )
    ],
    indices = [
        Index(value = ["station_id"]),
        Index(value = ["origin"])
    ]
)
data class StationShowModel(
    @ColumnInfo(name = "station_id")
    val stationId: String,
    @ColumnInfo(name = "origin")
    val origin: String,
    @ColumnInfo(name = "priority_rank")
    val priorityRank: Int,
    @ColumnInfo(name = "ordering_override", defaultValue = "AUTO")
    val orderingOverride: String = "AUTO",
    @ColumnInfo(name = "serialized_pacing", defaultValue = "ONE_PER_CYCLE")
    val serializedPacing: String = "ONE_PER_CYCLE"
)

@Entity(
    tableName = "station_dismissal",
    primaryKeys = ["station_id", "episode_id"],
    foreignKeys = [
        ForeignKey(
            entity = StationModel::class,
            parentColumns = ["id"],
            childColumns = ["station_id"],
            onDelete = CASCADE
        )
    ],
    indices = [
        Index(value = ["station_id"]),
        Index(value = ["episode_id"])
    ]
)
data class StationDismissalModel(
    @ColumnInfo(name = "station_id")
    val stationId: String,
    @ColumnInfo(name = "episode_id")
    val episodeId: String,
    @ColumnInfo(name = "dismissed_at")
    val dismissedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "expires_daily", defaultValue = "0")
    val expiresDaily: Boolean = false
)

@Entity(
    tableName = "station_detour",
    foreignKeys = [
        ForeignKey(
            entity = StationModel::class,
            parentColumns = ["id"],
            childColumns = ["station_id"],
            onDelete = CASCADE
        )
    ],
    indices = [
        Index(value = ["station_id"]),
        Index(value = ["episode_id"])
    ]
)
data class StationDetourModel(
    @PrimaryKey
    @ColumnInfo(name = "detour_id")
    val detourId: String = UUID.randomUUID().toString(),
    @ColumnInfo(name = "station_id")
    val stationId: String,
    @ColumnInfo(name = "episode_id")
    val episodeId: String,
    @ColumnInfo(name = "position_order")
    val positionOrder: Int,
    @ColumnInfo(name = "added_at")
    val addedAt: Long = System.currentTimeMillis()
)
