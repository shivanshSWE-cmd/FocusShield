package com.shivansh.focusshield.domain

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.shivansh.focusshield.data.local.IqReportEntity
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ExportedPdfResult(
    val shareUri: Uri,
    val displayLocation: String
)

/**
 * Generates an official-style single-page A4 Psychometric Assessment Report
 * using native android.graphics.pdf.PdfDocument (zero third-party dependencies).
 */
object PdfReportExporter {

    private const val PAGE_W = 595
    private const val PAGE_H = 842

    fun exportAndSave(context: Context, report: IqReportEntity): ExportedPdfResult {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val bgPaint = Paint().apply { color = Color.rgb(250, 249, 246) }
        c.drawRect(0f, 0f, PAGE_W.toFloat(), PAGE_H.toFloat(), bgPaint)

        val inkDark = Color.rgb(17, 19, 21)
        val inkMuted = Color.rgb(92, 99, 108)
        val sageAccent = Color.rgb(79, 128, 62)
        val amberAccent = Color.rgb(180, 122, 62)
        val borderStroke = Color.rgb(214, 216, 219)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sageAccent
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bigStatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sageAccent
            textSize = 38f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderStroke
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }

        // Top Header Band
        val headerBand = Paint().apply { color = inkDark }
        c.drawRect(0f, 0f, PAGE_W.toFloat(), 86f, headerBand)
        val headerTitle = Paint(titlePaint).apply { color = Color.rgb(236, 232, 225); textSize = 19f }
        val headerSub = Paint(subtitlePaint).apply { color = Color.rgb(127, 176, 105); textSize = 10f }
        c.drawText("FOCUSSHIELD COGNITIVE ASSESSMENT REPORT", 36f, 38f, headerTitle)
        val dateStr = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(report.createdAtEpochMillis))
        val assessmentId = "FS-${report.id.coerceAtLeast(1L).toString().padStart(4, '0')}-${report.createdAtEpochMillis % 10000}"
        c.drawText(
            "ID: $assessmentId  •  DATE: $dateStr  •  DURATION: ${report.durationSec / 60}m ${report.durationSec % 60}s",
            36f,
            60f,
            headerSub
        )

        // Candidate Meta Strip
        val candRect = RectF(36f, 104f, PAGE_W - 36f, 148f)
        c.drawRoundRect(candRect, 8f, 8f, cardFillPaint)
        c.drawRoundRect(candRect, 8f, 8f, cardBorderPaint)
        c.drawText("Candidate: ${report.candidateName.ifBlank { "FocusShield Scholar" }}", 52f, 124f, bodyPaint)
        c.drawText(
            "Protocol: ${if (report.isMensaSelfReport) "Mensa Verified Entry" else "35-Item Adaptive Fluid Reasoning"}  •  Accuracy: ${report.correctCount}/${report.totalItems}  •  Theta (θ): ${String.format(Locale.US, "%+.2f", report.thetaScore)}",
            52f,
            139f,
            mutedPaint
        )

        // Primary Summary Cards (Estimated IQ, Percentile, Stanine & T-Score)
        val iqRect = RectF(36f, 164f, 250f, 266f)
        c.drawRoundRect(iqRect, 10f, 10f, cardFillPaint)
        c.drawRoundRect(iqRect, 10f, 10f, cardBorderPaint)
        c.drawText("ESTIMATED FLUID IQ", 52f, 186f, subtitlePaint)
        c.drawText("${report.estimatedIq}", 52f, 232f, bigStatPaint)
        c.drawText("Normalized Index (μ=100, σ=15)", 52f, 252f, mutedPaint)

        val statsRect = RectF(264f, 164f, PAGE_W - 36f, 266f)
        c.drawRoundRect(statsRect, 10f, 10f, cardFillPaint)
        c.drawRoundRect(statsRect, 10f, 10f, cardBorderPaint)
        c.drawText("NORMATIVE STANDING", 280f, 186f, subtitlePaint)
        val medMono = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        c.drawText(PsychometricScorer.formatPercentOrdinal(report.percentile), 280f, 222f, medMono)
        c.drawText("Percentile Rank", 280f, 240f, mutedPaint)

        c.drawText("${report.stanine}/9", 410f, 222f, medMono)
        c.drawText("Stanine", 410f, 240f, mutedPaint)

        c.drawText("T=${report.tScore}", 485f, 222f, medMono)
        c.drawText("T-Score", 485f, 240f, mutedPaint)

        // Vector Bell-Curve Distribution Chart
        val bellRect = RectF(36f, 282f, PAGE_W - 36f, 470f)
        c.drawRoundRect(bellRect, 10f, 10f, cardFillPaint)
        c.drawRoundRect(bellRect, 10f, 10f, cardBorderPaint)
        c.drawText("NORMAL DISTRIBUTION BELL CURVE (IQ 55 – 145)", 52f, 304f, subtitlePaint)

        val chartLeft = 62f
        val chartRight = PAGE_W - 62f
        val chartBaseY = 428f
        val chartHeight = 96f
        val bellPath = Path()
        val steps = 80
        for (i in 0..steps) {
            val z = -3.0 + (6.0 * i / steps)
            val px = chartLeft + ((i.toFloat() / steps) * (chartRight - chartLeft))
            val py = chartBaseY - ((PsychometricScorer.normalPdf(z) / 0.40) * chartHeight).toFloat()
            if (i == 0) bellPath.moveTo(px, py) else bellPath.lineTo(px, py)
        }
        val curvePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sageAccent
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
        }
        val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderStroke
            strokeWidth = 1.2f
        }
        c.drawLine(chartLeft, chartBaseY, chartRight, chartBaseY, axisPaint)
        c.drawPath(bellPath, curvePaint)

        // Pinpoint user IQ marker on bell curve
        val userZ = ((report.estimatedIq - 100f) / 15f).coerceIn(-3f, 3f)
        val userX = chartLeft + (((userZ + 3f) / 6f) * (chartRight - chartLeft))
        val userY = chartBaseY - ((PsychometricScorer.normalPdf(userZ.toDouble()) / 0.40) * chartHeight).toFloat()
        val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = amberAccent
            strokeWidth = 2f
        }
        c.drawLine(userX, chartBaseY, userX, userY, markerPaint)
        c.drawCircle(userX, userY, 5f, markerPaint)
        val markerLabel = Paint(subtitlePaint).apply { color = amberAccent; textSize = 10f }
        c.drawText("YOU (${report.estimatedIq})", (userX - 24f).coerceIn(chartLeft, chartRight - 64f), (userY - 10f).coerceAtLeast(318f), markerLabel)

        listOf(70, 85, 100, 115, 130, 145).forEach { iqTick ->
            val zTick = (iqTick - 100f) / 15f
            val tx = chartLeft + (((zTick + 3f) / 6f) * (chartRight - chartLeft))
            c.drawText("$iqTick", tx - 10f, 446f, mutedPaint)
        }

        // 4-Bar Cognitive Sub-Domain Breakdown
        val subRect = RectF(36f, 486f, PAGE_W - 36f, 678f)
        c.drawRoundRect(subRect, 10f, 10f, cardFillPaint)
        c.drawRoundRect(subRect, 10f, 10f, cardBorderPaint)
        c.drawText("COGNITIVE SUB-DOMAIN BREAKDOWN (0 – 100 INDEX)", 52f, 508f, subtitlePaint)

        val bars = listOf(
            "Pattern Recognition (Matrix)" to report.patternScore,
            "Working Memory (Dual N-Back & Span)" to report.memoryScore,
            "Spatial Rotation (Polyomino)" to report.spatialScore,
            "Processing Speed" to report.speedScore
        )
        val barTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(236, 238, 240) }
        val barFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sageAccent }
        bars.forEachIndexed { idx, (label, score) ->
            val top = 526f + idx * 36f
            c.drawText(label, 52f, top + 11f, bodyPaint)
            c.drawText("$score / 100", PAGE_W - 96f, top + 11f, subtitlePaint)
            val track = RectF(52f, top + 16f, PAGE_W - 52f, top + 25f)
            c.drawRoundRect(track, 4f, 4f, barTrackPaint)
            val fillRight = 52f + ((PAGE_W - 104f) * (score.coerceIn(0, 100) / 100f))
            val fill = RectF(52f, top + 16f, fillRight, top + 25f)
            c.drawRoundRect(fill, 4f, 4f, barFillPaint)
        }

        // Recommendations & Clinical Disclaimer Footer
        val recRect = RectF(36f, 694f, PAGE_W - 36f, 804f)
        c.drawRoundRect(recRect, 10f, 10f, cardFillPaint)
        c.drawRoundRect(recRect, 10f, 10f, cardBorderPaint)
        c.drawText("TRAINING RECOMMENDATIONS & NOTICE", 52f, 716f, subtitlePaint)
        val recs = listOf(
            "• Train Dual N-Back daily at >=80% accuracy to promote past Level ${((report.memoryScore / 20) + 1).coerceAtLeast(2)}.",
            "• Use Procedural Cognitive Gates before short-form apps to reinforce System-2 control."
        )
        c.drawText(recs[0], 52f, 736f, bodyPaint)
        c.drawText(recs[1], 52f, 753f, bodyPaint)
        c.drawText("Disclaimer: Unsupervised app tests estimate fluid reasoning and do not replace clinical", 52f, 777f, mutedPaint)
        c.drawText("WAIS or Stanford-Binet psychological administration.", 52f, 790f, mutedPaint)

        doc.finishPage(page)

        // 1. Save into app-private filesDir/reports/ for reliable FileProvider sharing
        val reportsDir = File(context.filesDir, "reports").apply { mkdirs() }
        val fileName = "FocusShield-IQ-Report-$assessmentId.pdf"
        val privateFile = File(reportsDir, fileName)
        FileOutputStream(privateFile).use { doc.writeTo(it) }

        // 2. Also export publicly to Downloads/ via MediaStore (minSdk = 29 guaranteed)
        var publicLocation = privateFile.absolutePath
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/FocusShield")
            }
            val resolver = context.contentResolver
            val downloadUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (downloadUri != null) {
                resolver.openOutputStream(downloadUri)?.use { out ->
                    privateFile.inputStream().use { input -> input.copyTo(out) }
                }
                publicLocation = "Downloads/FocusShield/$fileName"
            }
        }

        doc.close()
        val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", privateFile)
        return ExportedPdfResult(shareUri = shareUri, displayLocation = publicLocation)
    }

    fun buildShareIntent(uri: Uri): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
}
