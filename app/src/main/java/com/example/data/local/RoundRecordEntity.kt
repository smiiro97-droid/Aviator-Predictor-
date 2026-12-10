package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "round_records")
data class RoundRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val multiplier: Double,
    val predictedTarget: Double? = null,
    val riskProfile: String,
    val hitPrediction: Boolean? = null,
    val source: String, // "SIMULATED" or "MANUAL"
    val timestampMillis: Long = System.currentTimeMillis()
)
