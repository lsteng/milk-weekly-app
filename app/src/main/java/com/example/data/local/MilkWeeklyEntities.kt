package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "children")
data class ChildEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "redemptions")
data class RedemptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val childId: Long,
    val childNameSnapshot: String,
    val weekStartDate: String, // yyyy-MM-dd (週一)
    val redeemedDate: String,  // yyyy-MM-dd
    val channelId: String,
    val productId: String,
    val productNameSnapshot: String,
    val createdAt: Long = System.currentTimeMillis(),
)
