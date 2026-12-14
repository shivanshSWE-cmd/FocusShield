package com.shivansh.focusshield

import com.shivansh.focusshield.domain.AssessmentItemResponse
import com.shivansh.focusshield.domain.CognitiveDomain
import com.shivansh.focusshield.domain.CognitiveGenerator
import com.shivansh.focusshield.domain.PsychometricScorer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CognitiveGeneratorTest {

    @Test
    fun progressiveMatrix_generatesUniqueNonRepeatingOptions() {
        val p1 = CognitiveGenerator.generateProgressiveMatrix(seed = 1001L, difficultyTier = 2)
        val p2 = CognitiveGenerator.generateProgressiveMatrix(seed = 2002L, difficultyTier = 4)

        assertEquals(9, p1.cells.size)
        assertNull(p1.cells[8])
        assertEquals(6, p1.options.size)
        assertEquals(6, p1.options.toSet().size)
        assertTrue(p1.correctOptionIndex in 0..5)
        assertTrue(p1.appliedRules.size >= 2)
        assertTrue(p2.appliedRules.size >= 3)
        assertNotEquals(p1.cells, p2.cells)
    }

    @Test
    fun dualNBack_calibratesAndTracksMatches() {
        val session = CognitiveGenerator.generateDualNBack(seed = 555L, nBackLevel = 2)
        assertEquals(2, session.nBackLevel)
        assertTrue(session.stimuli.size >= 14)

        session.stimuli.forEachIndexed { idx, stim ->
            if (idx >= 2) {
                val prev = session.stimuli[idx - 2]
                assertEquals(stim.gridPosition == prev.gridPosition, stim.isPositionMatch)
                assertEquals(stim.letter == prev.letter, stim.isLetterMatch)
            }
        }

        assertEquals(3, CognitiveGenerator.calibrateNBackLevel(2, 0.85f))
        assertEquals(2, CognitiveGenerator.calibrateNBackLevel(3, 0.40f))
        assertEquals(2, CognitiveGenerator.calibrateNBackLevel(2, 0.30f))
        assertEquals(3, CognitiveGenerator.calibrateNBackLevel(3, 0.65f))
    }

    @Test
    fun reverseOperationSpan_reversesTokensAndIncludesKeypadPool() {
        val span = CognitiveGenerator.generateReverseOperationSpan(seed = 777L, difficultyTier = 3)
        assertTrue(span.rounds.size in 4..7)
        assertEquals(span.rounds.map { it.memoryToken }.reversed(), span.expectedReverseTokens)
        assertTrue(span.keypadTokens.containsAll(span.expectedReverseTokens))
    }

    @Test
    fun spatialPolyomino_generatesTrueRotationAndDistinctChiralDistractors() {
        val puzzle = CognitiveGenerator.generatePolyominoRotation(seed = 9001L, difficultyTier = 3)
        assertEquals(4, puzzle.options.size)
        assertTrue(puzzle.correctOptionIndex in 0..3)
        assertEquals(4, puzzle.options.toSet().size)

        val expected = CognitiveGenerator.rotatePolyomino(puzzle.promptBlocks, puzzle.rotationSteps90)
        assertEquals(expected, puzzle.options[puzzle.correctOptionIndex])
    }

    @Test
    fun psychometricScorer_boundsIqAndDomainMetrics() {
        val responses = (0 until 35).map { idx ->
            AssessmentItemResponse(
                domain = if (idx % 2 == 0) CognitiveDomain.MATRIX_REASONING else CognitiveDomain.SPATIAL_ROTATION,
                difficultyTier = ((idx / 7) + 1).coerceIn(1, 5),
                isCorrect = idx < 28,
                reactionLatencyMs = 8_500L
            )
        }
        val result = PsychometricScorer.scoreAssessment(
            responses = responses,
            totalDurationSec = 920,
            rollingNBackLevel = 3,
            rollingSpanAccuracy = 0.85f
        )

        assertTrue(result.estimatedIq in 85..145)
        assertTrue(result.stanine in 1..9)
        assertTrue(result.percentile in 16f..99.9f)
        assertTrue(result.patternScore in 0..100)
        assertTrue(result.spatialScore in 0..100)
        assertEquals(28, result.correctCount)
        assertEquals(35, result.totalItems)
    }
}
