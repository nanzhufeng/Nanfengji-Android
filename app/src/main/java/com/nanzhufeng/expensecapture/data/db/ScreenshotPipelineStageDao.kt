package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface ScreenshotPipelineStageDao {
    @Insert
    suspend fun insert(record: ScreenshotPipelineStageEntity): Long

    @Query(
        "SELECT * FROM screenshot_pipeline_stage " +
            "WHERE mediaStoreId = :mediaStoreId ORDER BY id"
    )
    suspend fun listForMediaStoreId(mediaStoreId: Long): List<ScreenshotPipelineStageEntity>

    @Query(
        """
        SELECT DISTINCT discovered.mediaStoreId
        FROM screenshot_pipeline_stage AS discovered
        WHERE discovered.stage = 'DISCOVERED'
          AND discovered.wallClockMillis <= :deadlineMillis
          AND NOT EXISTS (
              SELECT 1
              FROM screenshot_pipeline_stage AS terminal
              WHERE terminal.mediaStoreId = discovered.mediaStoreId
                AND terminal.stage = 'TERMINAL'
                AND terminal.wallClockMillis >= discovered.wallClockMillis
          )
        ORDER BY discovered.wallClockMillis
        LIMIT :limit
        """
    )
    suspend fun listMediaStoreIdsMissingTerminal(
        deadlineMillis: Long,
        limit: Int
    ): List<Long>

    @Query(
        """
        SELECT DISTINCT terminal.mediaStoreId
        FROM screenshot_pipeline_stage AS terminal
        WHERE terminal.stage = 'TERMINAL'
          AND terminal.reasonCode = 'PREFLIGHT_SILENT_IRRELEVANT'
          AND terminal.wallClockMillis >= :sinceMillis
          AND EXISTS (
              SELECT 1 FROM screenshot_pipeline_stage AS source
              WHERE source.mediaStoreId = terminal.mediaStoreId
                AND source.stage = 'SOURCE_ADMISSION'
                AND source.reasonCode = 'SOURCE_ALLOWED'
                AND source.wallClockMillis <= terminal.wallClockMillis
          )
          AND NOT EXISTS (
              SELECT 1 FROM screenshot_pipeline_stage AS model
              WHERE model.mediaStoreId = terminal.mediaStoreId
                AND model.stage = 'MODEL_IMAGE'
          )
        ORDER BY terminal.wallClockMillis DESC
        LIMIT :limit
        """
    )
    suspend fun listPreviouslySilencedMediaStoreIds(sinceMillis: Long, limit: Int): List<Long>
}
