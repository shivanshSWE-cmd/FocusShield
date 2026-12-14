package com.shivansh.focusshield.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "iq_reports")
data class IqReportEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val candidateName: String,
    val estimatedIq: Int,
    val thetaScore: Float,
    val percentile: Float,
    val stanine: Int,
    val tScore: Int,
    val patternScore: Int,
    val memoryScore: Int,
    val spatialScore: Int,
    val speedScore: Int,
    val durationSec: Int,
    val correctCount: Int,
    val totalItems: Int,
    val isMensaSelfReport: Boolean = false,
    val pdfFilePath: String = "",
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)
