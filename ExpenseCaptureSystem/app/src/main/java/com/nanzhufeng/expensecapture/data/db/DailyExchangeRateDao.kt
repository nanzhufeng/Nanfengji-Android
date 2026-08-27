package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface DailyExchangeRateDao {
    @Query(
        "SELECT * FROM daily_exchange_rates " +
            "WHERE currencyCode = :currencyCode AND requestedEpochDay = :requestedEpochDay LIMIT 1"
    )
    suspend fun find(currencyCode: String, requestedEpochDay: Long): DailyExchangeRateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rate: DailyExchangeRateEntity)

    @Query("DELETE FROM daily_exchange_rates WHERE requestedEpochDay < :minimumEpochDay")
    suspend fun deleteRequestedBefore(minimumEpochDay: Long): Int
}
