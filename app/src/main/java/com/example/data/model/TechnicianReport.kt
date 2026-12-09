package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "technician_reports")
data class TechnicianReport(
    @PrimaryKey
    val reportId: String,
    val reportDate: String,
    val reportTime: String,
    val jobType: String,
    val operator: String,
    val machineName: String,
    val unit: String,
    val status: String,
    val problem: String,
    val rootCause: String,
    val actionTaken: String,
    val startTime: String,
    val endTime: String,
    val totalDurationMins: Int,
    val breakdownMins: Int,
    val spareParts: String,
    val remarks: String = "-",
    val photosBeforeJson: String = "[]",
    val photosAfterJson: String = "[]",
    val reportJpgUrl: String = "",
    val createdTimestamp: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
