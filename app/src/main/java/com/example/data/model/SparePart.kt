package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "spare_parts")
data class SparePart(
    @PrimaryKey
    val id: String,
    val name: String,
    val modelNumber: String = "",
    val unit: String,
    val quantity: Int,
    val location: String,
    val photoPath: String = "",
    val qrCodePath: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class UsedSparePartEntry(
    val name: String,
    val quantityUsed: Int,
    val unit: String = "ตัว",
    val modelNumber: String = "",
    val photoPath: String = ""
)

data class SparePartWithdrawalRecord(
    val id: String,
    val partId: String = "",
    val partName: String,
    val modelNumber: String = "",
    val quantityUsed: Int,
    val unit: String = "ตัว",
    val remainingQty: Int = -1,
    val operator: String = "",
    val machineName: String = "",
    val unitName: String = "",
    val remarks: String = "",
    val date: String = "",
    val time: String = "",
    val sourceType: String = "WITHDRAW", // "WITHDRAW" or "REPORT"
    val referenceId: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)
