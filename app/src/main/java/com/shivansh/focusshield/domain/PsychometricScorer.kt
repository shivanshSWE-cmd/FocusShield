package com.shivansh.focusshield.domain

import com.shivansh.focusshield.data.local.CognitiveAttemptEntity
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class AssessmentItemResponse(
    val domain: CognitiveDomain,
    val difficultyTier: Int,
    val isCorrect: Boolean,
    val reactionLatencyMs: Long
)

data class PsychometricResult(
    val estimatedIq: Int,
    val thetaScore: Float,
    val percentile: Float,
    val stanine: Int,
    val tScore: Int,
    val patternScore: Int,
    val memoryScore: Int,
    val spatialScore: Int,
    val speedScore: Int,
    val correctCount: Int,
    val totalItems: Int,
    val durationSec: Int,
    val recommendations: List<String>
)

object PsychometricScorer {

    const val CLINICAL_DISCLAIMER =
        "Psychometric Notice: Unsupervised app tests estimate fluid reasoning and working memory and do not replace clinical WAIS or Stanford-Binet administration."

    private fun tierWeight(tier: Int): Float = when (tier.coerceIn(1, 5)) {
        1 -> 1.00f
        2 -> 1.35f
        3 -> 1.70f
        4 -> 2.10f
        else -> 2.50f
    }

    /**
     * Computes daily Cognitive Sharpness Index (0-100) from rolling attempts in Room DB.
     */
    fun computeReadinessIndex(recentAttempts: List<CognitiveAttemptEntity>): Int {
        if (recentAttempts.isEmpty()) return 50
        val accuracy = recentAttempts.count { it.isCorrect }.toFloat() / recentAttempts.size.toFloat()
        val avgLatencySec = (recentAttempts.map { it.reactionLatencyMs }.average() / 1000.0)
            .coerceIn(1.5, 45.0)
        val speedFactor = (1.0 - ((avgLatencySec - 3.0) / 42.0)).coerceIn(0.15, 1.0).toFloat()
        val raw = (accuracy * 78f) + (speedFactor * 22f)
        return raw.roundToInt().coerceIn(0, 100)
    }

    /**
     * Item-Response Theta scoring mapped to normalized fluid-reasoning distribution
     * (mean = 100, SD = 15, bounded 85..145).
     */
    fun scoreAssessment(
        responses: List<AssessmentItemResponse>,
        totalDurationSec: Int,
        rollingNBackLevel: Int = 2,
        rollingSpanAccuracy: Float? = null
    ): PsychometricResult {
        if (responses.isEmpty()) {
            return PsychometricResult(
                estimatedIq = 100,
                thetaScore = 0f,
                percentile = 50f,
                stanine = 5,
                tScore = 50,
                patternScore = 50,
                memoryScore = 50,
                spatialScore = 50,
                speedScore = 50,
                correctCount = 0,
                totalItems = 0,
                durationSec = totalDurationSec,
                recommendations = listOf("Complete the 35-item assessment to calibrate your sub-domain profile.")
            )
        }

        val maxPossibleWeight = responses.sumOf { tierWeight(it.difficultyTier).toDouble() }.toFloat().coerceAtLeast(1f)
        var earnedWeight = 0f
        var speedCreditSum = 0f

        responses.forEach { r ->
            val w = tierWeight(r.difficultyTier)
            if (r.isCorrect) {
                earnedWeight += w
                // Rapid accurate response (<18s) yields subtle latency precision bonus
                val sec = (r.reactionLatencyMs / 1000f).coerceIn(1f, 60f)
                val paceBonus = ((24f - sec) / 24f).coerceIn(0f, 1f) * 0.12f
                speedCreditSum += w * paceBonus
            }
        }

        val weightedRatio = ((earnedWeight + speedCreditSum * 0.35f) / maxPossibleWeight).coerceIn(0f, 1.05f)
        // Map weighted performance ratio onto Theta in [-1.0, +3.0]
        val theta = (-1.0f + weightedRatio * 3.85f).coerceIn(-1.0f, 3.0f)

        val estimatedIq = (100f + theta * 15f).roundToInt().coerceIn(85, 145)
        val z = (estimatedIq - 100f) / 15f
        val percentile = (normalCdf(z.toDouble()) * 100.0).toFloat().coerceIn(16f, 99.9f)
        val tScore = (50f + z * 10f).roundToInt().coerceIn(30, 80)
        val stanine = ((5f + 2f * z).roundToInt()).coerceIn(1, 9)

        val matrixResponses = responses.filter { it.domain == CognitiveDomain.MATRIX_REASONING }
        val spatialResponses = responses.filter { it.domain == CognitiveDomain.SPATIAL_ROTATION }

        val patternScore = computeDomainScore(matrixResponses, defaultScore = 55)
        val spatialScore = computeDomainScore(spatialResponses, defaultScore = 55)
        val memoryScore = (
            ((rollingNBackLevel - 1) * 18) +
                ((rollingSpanAccuracy ?: 0.65f) * 35f).roundToInt()
            ).coerceIn(35, 98)

        val correctLatencies = responses.filter { it.isCorrect }.map { it.reactionLatencyMs }
        val speedScore = if (correctLatencies.isEmpty()) {
            40
        } else {
            val avgSec = correctLatencies.average() / 1000.0
            (100.0 - ((avgSec - 4.0) * 2.2)).roundToInt().coerceIn(30, 99)
        }

        val recs = buildRecommendations(patternScore, memoryScore, spatialScore, speedScore)

        return PsychometricResult(
            estimatedIq = estimatedIq,
            thetaScore = theta,
            percentile = percentile,
            stanine = stanine,
            tScore = tScore,
            patternScore = patternScore,
            memoryScore = memoryScore,
            spatialScore = spatialScore,
            speedScore = speedScore,
            correctCount = responses.count { it.isCorrect },
            totalItems = responses.size,
            durationSec = totalDurationSec,
            recommendations = recs
        )
    }

    private fun computeDomainScore(items: List<AssessmentItemResponse>, defaultScore: Int): Int {
        if (items.isEmpty()) return defaultScore
        val maxW = items.sumOf { tierWeight(it.difficultyTier).toDouble() }.toFloat().coerceAtLeast(1f)
        val gotW = items.filter { it.isCorrect }.sumOf { tierWeight(it.difficultyTier).toDouble() }.toFloat()
        return ((gotW / maxW) * 100f).roundToInt().coerceIn(25, 99)
    }

    private fun buildRecommendations(
        pattern: Int,
        memory: Int,
        spatial: Int,
        speed: Int
    ): List<String> {
        val tips = mutableListOf<String>()
        if (memory < 65) {
            tips.add("Train Dual N-Back daily until reaching N=3+ with >=80% accuracy to expand active working memory.")
        }
        if (spatial < 65) {
            tips.add("Use Spatial Polyomino rotation gates before social sessions to sharpen mental rotation speed.")
        }
        if (pattern < 70) {
            tips.add("Focus on multi-rule Progressive Matrices (XOR + Rotation combinations) to boost fluid abstraction.")
        }
        if (speed < 60) {
            tips.add("Practice timed Reverse Operation Span sets to cut verification latency under cognitive load.")
        }
        if (tips.isEmpty()) {
            tips.add("Strong balanced profile across fluid reasoning, spatial rotation, and working memory. Keep protecting deep focus blocks.")
        }
        return tips
    }

    fun normalPdf(z: Double): Double =
        (1.0 / sqrt(2.0 * Math.PI)) * exp(-0.5 * z * z)

    /**
     * Abramowitz & Stegun approximation for standard normal CDF (accuracy < 7.5e-8).
     */
    fun normalCdf(z: Double): Double {
        val sign = if (z < 0.0) -1.0 else 1.0
        val x = abs(z) / sqrt(2.0)
        val t = 1.0 / (1.0 + 0.3275911 * x)
        val poly = ((((1.061405429 * t - 1.453152027) * t + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t
        val erfApprox = 1.0 - poly * exp(-x * x)
        return 0.5 * (1.0 + sign * erfApprox)
    }

    fun formatPercentOrdinal(pct: Float): String {
        val rounded = pct.roundToInt()
        val suffix = if (rounded % 100 in 11..13) "th" else when (rounded % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
        return String.format("%.1f%s", pct, suffix)
    }
}
