package com.example.data.repository

import com.example.data.local.ChildDao
import com.example.data.local.ChildEntity
import com.example.data.local.RedemptionDao
import com.example.data.local.RedemptionEntity
import kotlinx.coroutines.flow.Flow

class MilkWeeklyRepository(
    private val childDao: ChildDao,
    private val redemptionDao: RedemptionDao,
) {
    val children: Flow<List<ChildEntity>> = childDao.observeAllChildren()
    val allRedemptions: Flow<List<RedemptionEntity>> = redemptionDao.observeAllRedemptions()

    fun observeRedemptionsForWeek(weekStartDate: String): Flow<List<RedemptionEntity>> =
        redemptionDao.observeRedemptionsForWeek(weekStartDate)

    suspend fun addChild(name: String, note: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        childDao.insertChild(ChildEntity(name = trimmed, note = note.trim()))
    }

    suspend fun updateChild(child: ChildEntity, newName: String, newNote: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        childDao.updateChild(child.copy(name = trimmed, note = newNote.trim()))
        if (child.name != trimmed) {
            redemptionDao.updateChildNameSnapshot(child.id, trimmed)
        }
    }

    suspend fun deleteChild(child: ChildEntity) {
        childDao.deleteChild(child)
    }

    suspend fun addRedemption(
        child: ChildEntity,
        weekStartDate: String,
        redeemedDate: String,
        channelId: String,
        productId: String,
        productNameSnapshot: String,
    ) {
        redemptionDao.insertRedemption(
            RedemptionEntity(
                childId = child.id,
                childNameSnapshot = child.name,
                weekStartDate = weekStartDate,
                redeemedDate = redeemedDate,
                channelId = channelId,
                productId = productId,
                productNameSnapshot = productNameSnapshot,
            ),
        )
    }

    suspend fun deleteRedemption(redemptionId: Long) {
        redemptionDao.deleteRedemptionById(redemptionId)
    }
}
