package com.tuan.tingting.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.tuan.tingting.parser.NotificationEventType

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val bankCode: String,
    val bankName: String,
    val packageName: String,
    val amountVnd: Long,
    val note: String?,
    val rawText: String,
    val spokenText: String,
    val timestampMillis: Long,
    val isTest: Boolean = false,
    val eventType: String = NotificationEventType.INCOMING.code
)
