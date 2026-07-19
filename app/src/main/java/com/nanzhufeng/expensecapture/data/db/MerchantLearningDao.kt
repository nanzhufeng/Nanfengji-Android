package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface MerchantLearningDao {
    @Query("SELECT * FROM merchant_profiles ORDER BY normalizedMerchant")
    suspend fun listProfiles(): List<MerchantProfileEntity>

    @Query("SELECT * FROM merchant_category_weights ORDER BY normalizedMerchant, l1Category")
    suspend fun listWeights(): List<MerchantCategoryWeightEntity>

    @Query("SELECT COUNT(*) FROM merchant_profiles")
    suspend fun profileCount(): Int

    @Query("SELECT COUNT(*) FROM merchant_category_weights")
    suspend fun weightCount(): Int

    @Query("DELETE FROM merchant_profiles")
    suspend fun deleteProfiles(): Int

    @Query("DELETE FROM merchant_category_weights")
    suspend fun deleteWeights(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: MerchantProfileEntity)

    @Query("SELECT * FROM merchant_profiles WHERE normalizedMerchant = :normalizedMerchant LIMIT 1")
    suspend fun profileForMerchant(normalizedMerchant: String): MerchantProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeights(weights: List<MerchantCategoryWeightEntity>)

    @Query("SELECT * FROM merchant_category_weights WHERE normalizedMerchant = :normalizedMerchant")
    suspend fun weightsForMerchant(normalizedMerchant: String): List<MerchantCategoryWeightEntity>
}
