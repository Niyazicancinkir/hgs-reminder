package com.hgs.kalkan.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PassageDao {
    @Insert
    suspend fun insert(passage: TollPassage): Long

    @Update
    suspend fun update(passage: TollPassage)

    @Query("SELECT * FROM passages WHERE id = :id")
    suspend fun getById(id: Long): TollPassage?

    @Query("SELECT * FROM passages WHERE status = 'PENDING' ORDER BY timestamp DESC LIMIT 1")
    suspend fun latestPending(): TollPassage?

    @Query("SELECT * FROM passages WHERE status = 'PENDING'")
    suspend fun getPending(): List<TollPassage>

    @Query("SELECT * FROM passages ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<TollPassage>>

    @Query("DELETE FROM passages")
    suspend fun deleteAll()
}

@Dao
interface BoothDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(booths: List<TollBooth>)

    @Query("SELECT * FROM booths")
    suspend fun getAll(): List<TollBooth>

    @Query("SELECT * FROM booths")
    fun observeAll(): Flow<List<TollBooth>>

    @Query("SELECT COUNT(*) FROM booths")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM booths")
    suspend fun count(): Int

    @Query("DELETE FROM booths")
    suspend fun deleteAll()
}
