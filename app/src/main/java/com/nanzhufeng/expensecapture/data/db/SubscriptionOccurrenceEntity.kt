package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "subscription_occurrences",
    indices = [
        Index(value = ["planId", "periodKey"], unique = true),
        Index(value = ["expenseId"])
    ]
)
data class SubscriptionOccurrenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val periodKey: String,
    val scheduledAt: Long,
    val expenseId: Long,
    val createdAt: Long = System.currentTimeMillis()
)
