package com.shibill.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RawEventDao {

    @Insert
    suspend fun insert(event: RawEventEntity): Long

    /** 捕获诊断页：按时间倒序读取最近的原始事件记录 */
    @Query("SELECT * FROM raw_events ORDER BY created_at DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<RawEventEntity>>

    @Query("DELETE FROM raw_events WHERE created_at < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long): Int

    @Query("SELECT COUNT(*) FROM raw_events")
    suspend fun count(): Int

    @Query("DELETE FROM raw_events")
    suspend fun clear()
}
