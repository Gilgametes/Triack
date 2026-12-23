package com.triack.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.triack.app.data.local.entity.MediaEntity
import com.triack.app.data.local.entity.TrackingLogEntity
import com.triack.app.data.local.entity.TrackingStatusEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackingDao {

    @Upsert
    suspend fun upsertMedia(media: MediaEntity)

    @Upsert
    suspend fun upsertMediaList(items: List<MediaEntity>)

    @Upsert
    suspend fun upsertTrackingStatus(status: TrackingStatusEntity)

    @Upsert
    suspend fun upsertTrackingStatusList(statuses: List<TrackingStatusEntity>)

    @Insert
    suspend fun insertLog(log: TrackingLogEntity): Long

    @Insert
    suspend fun insertLogs(logs: List<TrackingLogEntity>): List<Long>

    @Query("DELETE FROM media WHERE id = :mediaId")
    suspend fun deleteMediaById(mediaId: String): Int

    @Query("DELETE FROM tracking_logs WHERE media_id = :mediaId AND unit_number = :unitNumber")
    suspend fun deleteLogsForUnit(mediaId: String, unitNumber: Int): Int

    @Query("DELETE FROM tracking_logs WHERE media_id = :mediaId AND unit_number > :maxUnit")
    suspend fun deleteLogsAboveUnit(mediaId: String, maxUnit: Int): Int

    @Query("DELETE FROM tracking_logs WHERE id = :logId")
    suspend fun deleteLogById(logId: Long)

    @Query("DELETE FROM tracking_logs WHERE id IN (:logIds)")
    suspend fun deleteLogsByIds(logIds: List<Long>)

    @Query("SELECT * FROM media WHERE id = :mediaId LIMIT 1")
    suspend fun getMediaById(mediaId: String): MediaEntity?

    @Query("SELECT * FROM tracking_status WHERE media_id = :mediaId LIMIT 1")
    suspend fun getTrackingStatusByMediaId(mediaId: String): TrackingStatusEntity?

    @Query("SELECT * FROM tracking_logs WHERE media_id = :mediaId ORDER BY logged_at_epoch_millis ASC, id ASC")
    suspend fun getLogsForMediaOnce(mediaId: String): List<TrackingLogEntity>

    @Query("SELECT * FROM media")
    suspend fun getAllMediaOnce(): List<MediaEntity>

    @Query("SELECT * FROM tracking_status")
    suspend fun getAllStatusesOnce(): List<TrackingStatusEntity>

    @Query("SELECT * FROM tracking_logs ORDER BY logged_at_epoch_millis ASC, id ASC")
    suspend fun getAllLogsOnce(): List<TrackingLogEntity>

    @Transaction
    @Query("SELECT * FROM media WHERE id = :mediaId LIMIT 1")
    fun observeMediaWithTracking(mediaId: String): Flow<MediaWithTracking?>

    @Query(
        """
        SELECT * FROM tracking_logs
        WHERE media_id = :mediaId
        ORDER BY logged_at_epoch_millis DESC, id DESC
        LIMIT :limit
        """,
    )
    fun observeLogsForMedia(mediaId: String, limit: Int = 50): Flow<List<TrackingLogEntity>>

    @Query(
        """
        SELECT unit_number FROM tracking_logs
        WHERE media_id = :mediaId
        ORDER BY unit_number ASC
        """,
    )
    fun observeLoggedUnitsForMedia(mediaId: String): Flow<List<Int>>

    @Transaction
    @Query(
        """
        SELECT m.* FROM media m
        INNER JOIN tracking_status ts ON m.id = ts.media_id
        ORDER BY ts.is_pinned DESC, ts.last_interacted_at_epoch_millis DESC
        """,
    )
    fun observeTrackedLibrary(): Flow<List<MediaWithTracking>>

    @Query("SELECT COUNT(*) FROM media")
    suspend fun getMediaCount(): Int

    @Query(
        """
        WITH distinct_days AS (
            SELECT DISTINCT date(logged_at_epoch_millis / 1000, 'unixepoch', 'localtime') AS active_date
            FROM tracking_logs
        ),
        ranked_days AS (
            SELECT
                active_date,
                CAST(strftime('%s', active_date) / 86400 AS INTEGER) AS day_index,
                ROW_NUMBER() OVER (ORDER BY active_date DESC) AS row_num
            FROM distinct_days
        ),
        islands AS (
            SELECT
                active_date,
                (day_index + row_num) AS island_group
            FROM ranked_days
        ),
        latest_island AS (
            SELECT
                COUNT(*) AS streak_length,
                MAX(active_date) AS newest_active_date
            FROM islands
            WHERE island_group = (
                SELECT island_group
                FROM islands
                ORDER BY active_date DESC
                LIMIT 1
            )
        )
        SELECT COALESCE(
            (
                SELECT CASE
                    WHEN newest_active_date IN (
                        date('now', 'localtime'),
                        date('now', 'localtime', '-1 day')
                    ) THEN streak_length
                    ELSE 0
                END
                FROM latest_island
            ),
            0
        )
        """,
    )
    fun observeCurrentStreakDays(): Flow<Int>

    @Query(
        """
        WITH RECURSIVE date_series(day_date) AS (
            SELECT date('now', 'localtime', '-' || :daysBack || ' days')
            UNION ALL
            SELECT date(day_date, '+1 day')
            FROM date_series
            WHERE day_date < date('now', 'localtime')
        ),
        daily_agg AS (
            SELECT
                date(logged_at_epoch_millis / 1000, 'unixepoch', 'localtime') AS log_date,
                COALESCE(SUM(units_delta), 0) AS total_units,
                COUNT(*) AS log_count,
                COALESCE(SUM(runtime_minutes_snapshot), 0) AS total_minutes
            FROM tracking_logs
            WHERE logged_at_epoch_millis >= (CAST(strftime('%s', 'now') AS INTEGER) - ((:daysBack + 2) * 86400)) * 1000
            GROUP BY log_date
        )
        SELECT
            ds.day_date AS dateString,
            COALESCE(da.total_units, 0) AS totalUnits,
            COALESCE(da.log_count, 0) AS logCount,
            COALESCE(da.total_minutes, 0) AS totalMinutes
        FROM date_series ds
        LEFT JOIN daily_agg da ON ds.day_date = da.log_date
        ORDER BY ds.day_date ASC
        """,
    )
    fun observeActivityHeatmap(daysBack: Int = 89): Flow<List<DailyActivityRow>>

    @Query(
        """
        SELECT
            COALESCE((SELECT SUM(runtime_minutes_snapshot) FROM tracking_logs), 0) AS totalMinutes,
            COALESCE((SELECT SUM(units_delta) FROM tracking_logs), 0) AS totalUnitsLogged,
            COALESCE((SELECT COUNT(*) FROM tracking_status WHERE state = 'COMPLETED' OR rewatch_count > 0), 0) AS completedTitles
        """,
    )
    fun observeTotalConsumptionSummary(): Flow<HoursSummaryRow>

    @Query(
        """
        WITH RECURSIVE split_genres(media_id, remainder, genre) AS (
            SELECT
                id,
                genres || '|',
                ''
            FROM media
            WHERE genres IS NOT NULL AND genres != ''
            UNION ALL
            SELECT
                media_id,
                substr(remainder, instr(remainder, '|') + 1),
                trim(substr(remainder, 1, instr(remainder, '|') - 1))
            FROM split_genres
            WHERE remainder != ''
        ),
        media_genre_pairs AS (
            SELECT DISTINCT media_id, genre
            FROM split_genres
            WHERE genre != ''
        ),
        media_logs AS (
            SELECT
                media_id,
                COALESCE(SUM(units_delta), 0) AS logged_units,
                COALESCE(SUM(runtime_minutes_snapshot), 0) AS total_minutes
            FROM tracking_logs
            GROUP BY media_id
        )
        SELECT
            mgp.genre AS genre,
            COUNT(DISTINCT mgp.media_id) AS mediaCount,
            COALESCE(SUM(ml.logged_units), 0) AS loggedUnits,
            COALESCE(SUM(ml.total_minutes), 0) AS totalMinutes
        FROM media_genre_pairs mgp
        INNER JOIN tracking_status ts ON ts.media_id = mgp.media_id
        LEFT JOIN media_logs ml ON ml.media_id = mgp.media_id
        GROUP BY mgp.genre
        ORDER BY totalMinutes DESC, loggedUnits DESC, mediaCount DESC, genre ASC
        """,
    )
    fun observeGenreDistribution(): Flow<List<GenreStatRow>>
}
