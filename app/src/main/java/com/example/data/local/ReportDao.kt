package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.TechnicianReport
import kotlinx.coroutines.flow.Flow

@Dao
interface ReportDao {
    @Query("SELECT * FROM technician_reports ORDER BY reportDate DESC, reportTime DESC")
    fun getAllReports(): Flow<List<TechnicianReport>>

    @Query("SELECT * FROM technician_reports WHERE reportId = :id LIMIT 1")
    suspend fun getReportById(id: String): TechnicianReport?

    @Query("SELECT * FROM technician_reports WHERE reportId = :id LIMIT 1")
    fun getReportByIdFlow(id: String): Flow<TechnicianReport?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(report: TechnicianReport)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reports: List<TechnicianReport>)

    @Delete
    suspend fun delete(report: TechnicianReport)

    @Query("DELETE FROM technician_reports WHERE reportId = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM technician_reports")
    suspend fun getCount(): Int
}
