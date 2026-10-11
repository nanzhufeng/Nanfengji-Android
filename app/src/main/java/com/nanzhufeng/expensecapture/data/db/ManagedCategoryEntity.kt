package com.nanzhufeng.expensecapture.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.nanzhufeng.expensecapture.domain.model.L1Category

@Entity(
    tableName = "managed_categories",
    indices = [
        Index("parentKey"),
        Index("l1Category")
    ]
)
data class ManagedCategoryEntity(
    @PrimaryKey val key: String,
    val level: Int,
    val parentKey: String,
    val l1Category: L1Category,
    val name: String,
    val sortOrder: Int,
    val enabled: Boolean = true,
    val builtIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        fun l1Key(l1: L1Category): String = "l1:${l1.name}"

        fun defaultL2Key(l1: L1Category, index: Int): String = "l2:${l1.name}:default:$index"

        fun customL2Key(l1: L1Category, timestamp: Long): String = "l2:${l1.name}:custom:$timestamp:${java.util.UUID.randomUUID()}"
    }
}
