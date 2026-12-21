package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChildDao {
    @Query("SELECT * FROM children ORDER BY createdAt ASC")
    fun observeAllChildren(): Flow<List<ChildEntity>>

    @Query("SELECT * FROM children ORDER BY createdAt ASC")
    suspend fun getAllChildrenOnce(): List<ChildEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChild(child: ChildEntity): Long

    @Update
    suspend fun updateChild(child: ChildEntity)

    @Delete
    suspend fun deleteChild(child: ChildEntity)
}

@Dao
interface RedemptionDao {
    @Query("SELECT * FROM redemptions ORDER BY redeemedDate DESC, createdAt DESC")
    fun observeAllRedemptions(): Flow<List<RedemptionEntity>>

    @Query("SELECT * FROM redemptions WHERE weekStartDate = :weekStartDate ORDER BY createdAt ASC")
    fun observeRedemptionsForWeek(weekStartDate: String): Flow<List<RedemptionEntity>>

    @Query("SELECT * FROM redemptions WHERE weekStartDate = :weekStartDate")
    suspend fun getRedemptionsForWeekOnce(weekStartDate: String): List<RedemptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRedemption(redemption: RedemptionEntity): Long

    @Query("DELETE FROM redemptions WHERE id = :id")
    suspend fun deleteRedemptionById(id: Long)

    @Query("UPDATE redemptions SET childNameSnapshot = :newName WHERE childId = :childId")
    suspend fun updateChildNameSnapshot(childId: Long, newName: String)
}
