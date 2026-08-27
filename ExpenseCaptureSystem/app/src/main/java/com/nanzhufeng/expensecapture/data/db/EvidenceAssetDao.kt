package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

data class EvidenceAssetStatusCount(
    val status: EvidenceAssetStatus,
    val count: Long
)

@Dao
interface EvidenceAssetDao {
    @Query("SELECT * FROM evidence_assets WHERE sha256 = :sha256 LIMIT 1")
    suspend fun findByHash(sha256: String): EvidenceAssetEntity?

    @Query("SELECT * FROM evidence_assets WHERE assetId = :assetId LIMIT 1")
    suspend fun findById(assetId: String): EvidenceAssetEntity?

    @Query("SELECT * FROM evidence_assets ORDER BY createdAt, assetId")
    suspend fun listAll(): List<EvidenceAssetEntity>

    /** 只聚合 Room 元数据；原图实际大小由当前 active generation 按需读取。 */
    @Query("SELECT status, COUNT(*) AS count FROM evidence_assets GROUP BY status")
    suspend fun statusCounts(): List<EvidenceAssetStatusCount>

    @Query(
        "SELECT * FROM evidence_assets AS asset " +
            "WHERE asset.status = 'AVAILABLE' " +
            "AND EXISTS (SELECT 1 FROM screenshot_evidence AS evidence WHERE evidence.assetId = asset.assetId) " +
            "AND NOT EXISTS (" +
            "SELECT 1 FROM screenshot_evidence AS evidence " +
            "WHERE evidence.assetId = asset.assetId " +
            "AND (evidence.decision IS NULL OR evidence.decision NOT IN ('IMPORTED', 'DUPLICATE'))" +
            ") " +
            "ORDER BY asset.createdAt, asset.assetId"
    )
    suspend fun listClearableAvailableAssets(): List<EvidenceAssetEntity>

    /** 清理前重新执行与候选列表一致的资格查询，防止旧候选误删新待核对证据。 */
    @Query(
        "SELECT * FROM evidence_assets AS asset " +
            "WHERE asset.assetId IN (:assetIds) " +
            "AND asset.status = 'AVAILABLE' " +
            "AND EXISTS (SELECT 1 FROM screenshot_evidence AS evidence WHERE evidence.assetId = asset.assetId) " +
            "AND NOT EXISTS (" +
            "SELECT 1 FROM screenshot_evidence AS evidence " +
            "WHERE evidence.assetId = asset.assetId " +
            "AND (evidence.decision IS NULL OR evidence.decision NOT IN ('IMPORTED', 'DUPLICATE'))" +
            ") " +
            "ORDER BY asset.createdAt, asset.assetId"
    )
    suspend fun listClearableAvailableAssetsByIds(assetIds: List<String>): List<EvidenceAssetEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(asset: EvidenceAssetEntity): Long

    @Update
    suspend fun update(asset: EvidenceAssetEntity)

    @Query(
        "DELETE FROM evidence_assets WHERE assetId = :assetId " +
            "AND NOT EXISTS (SELECT 1 FROM screenshot_evidence WHERE screenshot_evidence.assetId = :assetId)"
    )
    suspend fun deleteIfUnreferenced(assetId: String): Int

    @Query("DELETE FROM evidence_assets")
    suspend fun deleteAll(): Int
}
