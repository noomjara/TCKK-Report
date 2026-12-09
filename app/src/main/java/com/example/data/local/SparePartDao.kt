package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.SparePart
import kotlinx.coroutines.flow.Flow

@Dao
interface SparePartDao {
    @Query("SELECT * FROM spare_parts ORDER BY CASE WHEN quantity < 2 THEN 0 ELSE 1 END, quantity ASC, id ASC")
    fun getAllSpareParts(): Flow<List<SparePart>>

    @Query("SELECT * FROM spare_parts ORDER BY CASE WHEN quantity < 2 THEN 0 ELSE 1 END, quantity ASC, id ASC")
    suspend fun getAllSparePartsOnce(): List<SparePart>

    @Query("SELECT * FROM spare_parts WHERE id = :id LIMIT 1")
    suspend fun getSparePartById(id: String): SparePart?

    @Query("SELECT * FROM spare_parts WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun getSparePartByName(name: String): SparePart?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(part: SparePart)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(parts: List<SparePart>)

    @Query("DELETE FROM spare_parts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM spare_parts")
    suspend fun getCount(): Int
}
