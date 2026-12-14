package com.shivansh.focusshield.domain

import kotlin.math.abs
import kotlin.random.Random

enum class CognitiveDomain(val label: String) {
    MATRIX_REASONING("Progressive Matrix"),
    DUAL_N_BACK("Dual N-Back"),
    REVERSE_OP_SPAN("Reverse Op Span"),
    SPATIAL_ROTATION("Spatial Polyomino")
}

enum class MatrixFillStyle {
    SOLID,
    HOLLOW,
    HATCHED,
    SPLIT_HALF
}

enum class MatrixRuleType(val title: String) {
    ROTATION("Angular Rotation"),
    PROGRESSION("Element Progression"),
    BOOLEAN_XOR("Boolean XOR"),
    FILL_ALTERNATION("Fill Alternation")
}

data class MatrixCell(
    val polygonSides: Int,
    val rotationDeg: Float,
    val dotCount: Int,
    val cornerMask: Int,
    val fillStyle: MatrixFillStyle
)

data class ProgressiveMatrixPuzzle(
    val seed: Long,
    val difficultyTier: Int,
    val cells: List<MatrixCell?>, // 9 items; index 8 is null (missing bottom-right)
    val options: List<MatrixCell>, // 6 items labeled A..F
    val correctOptionIndex: Int,
    val appliedRules: List<MatrixRuleType>
)

data class NBackStimulus(
    val stepIndex: Int,
    val gridPosition: Int, // 0..8
    val letter: Char,
    val isPositionMatch: Boolean,
    val isLetterMatch: Boolean
)

data class DualNBackSession(
    val seed: Long,
    val nBackLevel: Int,
    val stimuli: List<NBackStimulus>,
    val stepDurationMs: Long = 2500L
)

data class OperationSpanRound(
    val index: Int,
    val equationText: String,
    val isEquationTrue: Boolean,
    val memoryToken: String
)

data class ReverseOperationSpanPuzzle(
    val seed: Long,
    val difficultyTier: Int,
    val rounds: List<OperationSpanRound>,
    val expectedReverseTokens: List<String>,
    val keypadTokens: List<String>
)

data class BlockCoord(
    val x: Int,
    val y: Int,
    val zHeight: Int = 1
)

data class PolyominoRotationPuzzle(
    val seed: Long,
    val difficultyTier: Int,
    val promptBlocks: List<BlockCoord>,
    val rotationSteps90: Int, // 1=90°, 2=180°, 3=270°
    val options: List<List<BlockCoord>>, // 4 options: 1 true rotation + 3 chirality-inverted distractors
    val correctOptionIndex: Int
)

/**
 * Deterministic-seed Procedural Brain Exercise Engine.
 * Never relies on hardcoded puzzle banks: generates infinite non-repeating
 * fluid-reasoning, working-memory, executive-control, and spatial puzzles.
 */
object CognitiveGenerator {

    private val CONSONANT_POOL = listOf('C', 'F', 'H', 'K', 'L', 'M', 'N', 'P', 'Q', 'R', 'S', 'T', 'V', 'X')
    private val SPAN_TOKEN_POOL = listOf("A", "B", "C", "D", "F", "H", "K", "M", "P", "R", "T", "3", "4", "6", "7", "8", "9")

    fun nextSeed(skillRating: Int = 100): Long =
        System.nanoTime() xor (skillRating.toLong() * 0x9E3779B97F4A7C15uL.toLong())

    // -------------------------------------------------------------------------
    // Gate 1: Procedural Progressive Matrix (3x3 grid + 6 options A..F)
    // -------------------------------------------------------------------------
    fun generateProgressiveMatrix(
        seed: Long = nextSeed(),
        difficultyTier: Int = 2
    ): ProgressiveMatrixPuzzle {
        val rng = Random(seed)
        val tier = difficultyTier.coerceIn(1, 5)

        // Pick 2 (or 3 on tier >= 4) independent transformation rules
        val allRules = MatrixRuleType.entries.shuffled(rng)
        val activeRules = if (tier >= 4) allRules.take(3) else allRules.take(2)

        val baseSides = listOf(3, 4, 5, 6)[rng.nextInt(4)]
        val baseAngle = listOf(0f, 45f, 90f, 180f)[rng.nextInt(4)]
        val rotStep = listOf(45f, 90f, -90f)[rng.nextInt(3)]
        val baseDot = rng.nextInt(0, 2)
        val baseFillOffset = rng.nextInt(4)
        val fills = MatrixFillStyle.entries

        // Generate column 0 & column 1 corner masks for XOR rule cleanly per row
        val rowMasks = List(3) { r ->
            val m0 = if (MatrixRuleType.BOOLEAN_XOR in activeRules) rng.nextInt(1, 16) else (1 shl (r % 4))
            val m1 = if (MatrixRuleType.BOOLEAN_XOR in activeRules) rng.nextInt(1, 16) else (1 shl ((r + 1) % 4))
            val m2 = if (MatrixRuleType.BOOLEAN_XOR in activeRules) (m0 xor m1) else (1 shl ((r + 2) % 4))
            Triple(m0, m1, m2)
        }

        val fullGrid = MutableList(9) { idx ->
            val row = idx / 3
            val col = idx % 3

            val angle = if (MatrixRuleType.ROTATION in activeRules) {
                normalizeAngle(baseAngle + rotStep * (col + row * (if (tier >= 3) 1 else 0)))
            } else {
                baseAngle
            }

            val sides = if (MatrixRuleType.PROGRESSION in activeRules) {
                val offset = (col + row) % 4
                3 + ((baseSides - 3 + offset) % 4)
            } else {
                baseSides
            }

            val dots = if (MatrixRuleType.PROGRESSION in activeRules) {
                ((baseDot + col + (if (tier >= 2) row else 0)) % 4) + 1
            } else {
                2
            }

            val mask = if (MatrixRuleType.BOOLEAN_XOR in activeRules) {
                when (col) {
                    0 -> rowMasks[row].first
                    1 -> rowMasks[row].second
                    else -> rowMasks[row].third
                }
            } else {
                0 // unused corner mask unless XOR active
            }

            val fill = if (MatrixRuleType.FILL_ALTERNATION in activeRules) {
                fills[(baseFillOffset + row + col) % fills.size]
            } else {
                fills[baseFillOffset]
            }

            MatrixCell(
                polygonSides = sides,
                rotationDeg = angle,
                dotCount = dots,
                cornerMask = mask,
                fillStyle = fill
            )
        }

        val answer = fullGrid[8]
        val distractors = linkedSetOf<MatrixCell>()

        // Generate 5 plausible distractors violating exactly one active rule per distractor
        var safety = 0
        while (distractors.size < 5 && safety < 60) {
            val ruleToBreak = activeRules[safety % activeRules.size]
            safety++
            val candidate = when (ruleToBreak) {
                MatrixRuleType.ROTATION -> answer.copy(
                    rotationDeg = normalizeAngle(answer.rotationDeg + listOf(45f, 90f, 180f, -45f)[rng.nextInt(4)])
                )
                MatrixRuleType.PROGRESSION -> if (rng.nextBoolean()) {
                    answer.copy(polygonSides = 3 + ((answer.polygonSides - 3 + rng.nextInt(1, 4)) % 4))
                } else {
                    answer.copy(dotCount = ((answer.dotCount % 4) + 1))
                }
                MatrixRuleType.BOOLEAN_XOR -> {
                    val bitToFlip = 1 shl rng.nextInt(4)
                    answer.copy(cornerMask = answer.cornerMask xor bitToFlip)
                }
                MatrixRuleType.FILL_ALTERNATION -> {
                    val altFill = fills.filter { it != answer.fillStyle }.random(rng)
                    answer.copy(fillStyle = altFill)
                }
            }
            if (candidate != answer) {
                distractors.add(candidate)
            }
        }
        // Guarantee exactly 5 unique distractors if rule space overlapped
        while (distractors.size < 5) {
            val candidate = MatrixCell(
                polygonSides = 3 + rng.nextInt(4),
                rotationDeg = listOf(0f, 45f, 90f, 135f, 180f, 270f).random(rng),
                dotCount = rng.nextInt(1, 5),
                cornerMask = if (MatrixRuleType.BOOLEAN_XOR in activeRules) rng.nextInt(1, 16) else 0,
                fillStyle = fills.random(rng)
            )
            if (candidate != answer) distractors.add(candidate)
        }

        val allOptions = (distractors.take(5) + answer).shuffled(rng)
        val correctIdx = allOptions.indexOf(answer)
        val visibleCells = fullGrid.mapIndexed { idx, cell -> if (idx == 8) null else cell }

        return ProgressiveMatrixPuzzle(
            seed = seed,
            difficultyTier = tier,
            cells = visibleCells,
            options = allOptions,
            correctOptionIndex = correctIdx,
            appliedRules = activeRules
        )
    }

    // -------------------------------------------------------------------------
    // Gate 2: Adaptive Dual N-Back Working Memory Sequence
    // -------------------------------------------------------------------------
    fun generateDualNBack(
        seed: Long = nextSeed(),
        nBackLevel: Int = 2,
        totalSteps: Int = 12 + nBackLevel.coerceIn(2, 6)
    ): DualNBackSession {
        val rng = Random(seed)
        val n = nBackLevel.coerceIn(2, 6)
        val stimuli = mutableListOf<NBackStimulus>()
        val letterSlice = CONSONANT_POOL.shuffled(rng).take(7)

        for (i in 0 until totalSteps) {
            val canMatch = i >= n
            val wantPosMatch = canMatch && rng.nextFloat() < 0.30f
            val wantLetMatch = canMatch && rng.nextFloat() < 0.30f

            val pos = if (wantPosMatch) {
                stimuli[i - n].gridPosition
            } else {
                val avoid = if (canMatch) stimuli[i - n].gridPosition else -1
                (0..8).filter { it != avoid }.random(rng)
            }

            val letter = if (wantLetMatch) {
                stimuli[i - n].letter
            } else {
                val avoid = if (canMatch) stimuli[i - n].letter else null
                letterSlice.filter { it != avoid }.random(rng)
            }

            stimuli.add(
                NBackStimulus(
                    stepIndex = i,
                    gridPosition = pos,
                    letter = letter,
                    isPositionMatch = canMatch && pos == stimuli[i - n].gridPosition,
                    isLetterMatch = canMatch && letter == stimuli[i - n].letter
                )
            )
        }

        return DualNBackSession(
            seed = seed,
            nBackLevel = n,
            stimuli = stimuli
        )
    }

    fun calibrateNBackLevel(currentLevel: Int, accuracy: Float): Int = when {
        accuracy >= 0.80f -> (currentLevel + 1).coerceAtMost(6)
        accuracy < 0.50f -> maxOf(2, currentLevel - 1)
        else -> currentLevel.coerceIn(2, 6)
    }

    // -------------------------------------------------------------------------
    // Gate 3: Reverse Operation Span (Executive Control)
    // -------------------------------------------------------------------------
    fun generateReverseOperationSpan(
        seed: Long = nextSeed(),
        difficultyTier: Int = 2
    ): ReverseOperationSpanPuzzle {
        val rng = Random(seed)
        val tier = difficultyTier.coerceIn(1, 5)
        val roundCount = (3 + tier).coerceIn(4, 7)
        val tokens = SPAN_TOKEN_POOL.shuffled(rng).take(roundCount + 4)

        val rounds = (0 until roundCount).map { idx ->
            val makeTrue = rng.nextBoolean()
            val divisor = rng.nextInt(2, 7)
            val quotient = rng.nextInt(2, 10)
            val a = divisor * quotient
            val c = rng.nextInt(2, 12 + tier * 2)
            val usePlus = rng.nextBoolean()
            val exactResult = if (usePlus) quotient + c else (quotient * 2 - c)
            val shownResult = if (makeTrue) {
                exactResult
            } else {
                exactResult + listOf(-3, -2, -1, 1, 2, 3).random(rng)
            }
            val eq = if (usePlus) {
                "($a ÷ $divisor) + $c = $shownResult"
            } else {
                "($a ÷ $divisor × 2) - $c = $shownResult"
            }
            OperationSpanRound(
                index = idx,
                equationText = eq,
                isEquationTrue = shownResult == exactResult,
                memoryToken = tokens[idx]
            )
        }

        val expectedReverse = rounds.map { it.memoryToken }.reversed()
        val keypad = tokens.take(roundCount + 3).shuffled(rng)

        return ReverseOperationSpanPuzzle(
            seed = seed,
            difficultyTier = tier,
            rounds = rounds,
            expectedReverseTokens = expectedReverse,
            keypadTokens = keypad
        )
    }

    // -------------------------------------------------------------------------
    // Gate 4: Mental Polyomino Rotation (Spatial Reasoning)
    // -------------------------------------------------------------------------
    fun generatePolyominoRotation(
        seed: Long = nextSeed(),
        difficultyTier: Int = 2
    ): PolyominoRotationPuzzle {
        val rng = Random(seed)
        val tier = difficultyTier.coerceIn(1, 5)
        val blockCount = (5 + tier.coerceAtMost(3)).coerceIn(6, 8)

        var base: List<BlockCoord> = emptyList()
        for (attempt in 0 until 25) {
            val candidate = growChiralPolyomino(rng, blockCount, allowZ = tier >= 3)
            if (isAsymmetricUnderMirror(candidate)) {
                base = candidate
                break
            }
        }
        if (base.isEmpty()) {
            // Guaranteed chiral L-hook fallback adjusted with seed variance
            base = normalizePolyomino(
                listOf(
                    BlockCoord(0, 0), BlockCoord(1, 0), BlockCoord(2, 0),
                    BlockCoord(0, 1), BlockCoord(0, 2), BlockCoord(2, -1)
                )
            )
        }

        val rotSteps = rng.nextInt(1, 4) // 90°, 180°, or 270°
        val trueRotated = rotatePolyomino(base, rotSteps)

        val distractors = mutableListOf<List<BlockCoord>>()
        val candidatePool = listOf(
            rotatePolyomino(mirrorPolyominoX(base), rng.nextInt(4)),
            rotatePolyomino(mirrorPolyominoY(base), rng.nextInt(4)),
            mutateOneBlockAndNormalize(rotatePolyomino(mirrorPolyominoX(base), (rotSteps + 1) % 4), rng),
            mutateOneBlockAndNormalize(trueRotated, rng),
            mutateOneBlockAndNormalize(rotatePolyomino(base, (rotSteps + 2) % 4), rng)
        )

        for (cand in candidatePool) {
            if (!isRotationallyEquivalent2D(cand, base) &&
                distractors.none { it == cand }
            ) {
                distractors.add(cand)
            }
            if (distractors.size == 3) break
        }

        while (distractors.size < 3) {
            val mutated = mutateOneBlockAndNormalize(trueRotated, rng)
            if (mutated != trueRotated && distractors.none { it == mutated }) {
                distractors.add(mutated)
            }
        }

        val allOptions = (distractors.take(3) + listOf(trueRotated)).shuffled(rng)
        val correctIndex = allOptions.indexOf(trueRotated)

        return PolyominoRotationPuzzle(
            seed = seed,
            difficultyTier = tier,
            promptBlocks = base,
            rotationSteps90 = rotSteps,
            options = allOptions,
            correctOptionIndex = correctIndex
        )
    }

    private fun growChiralPolyomino(rng: Random, targetCount: Int, allowZ: Boolean): List<BlockCoord> {
        val cells = linkedSetOf(BlockCoord(0, 0, 1))
        val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        var guard = 0
        while (cells.size < targetCount && guard < 100) {
            guard++
            val anchor = cells.elementAt(rng.nextInt(cells.size))
            val (dx, dy) = dirs[rng.nextInt(dirs.size)]
            val nx = anchor.x + dx
            val ny = anchor.y + dy
            if (cells.none { it.x == nx && it.y == ny }) {
                val z = if (allowZ && rng.nextFloat() < 0.28f) 2 else 1
                cells.add(BlockCoord(nx, ny, z))
            }
        }
        return normalizePolyomino(cells.toList())
    }

    private fun isAsymmetricUnderMirror(shape: List<BlockCoord>): Boolean {
        val mirrored = mirrorPolyominoX(shape)
        return !isRotationallyEquivalent2D(shape, mirrored)
    }

    private fun isRotationallyEquivalent2D(a: List<BlockCoord>, b: List<BlockCoord>): Boolean {
        val normB = normalizePolyomino(b).toSet()
        for (k in 0..3) {
            if (rotatePolyomino(a, k).toSet() == normB) return true
        }
        return false
    }

    fun rotatePolyomino(blocks: List<BlockCoord>, steps90: Int): List<BlockCoord> {
        var cur = blocks
        repeat(((steps90 % 4) + 4) % 4) {
            cur = cur.map { BlockCoord(-it.y, it.x, it.zHeight) }
        }
        return normalizePolyomino(cur)
    }

    private fun mirrorPolyominoX(blocks: List<BlockCoord>): List<BlockCoord> =
        normalizePolyomino(blocks.map { BlockCoord(-it.x, it.y, it.zHeight) })

    private fun mirrorPolyominoY(blocks: List<BlockCoord>): List<BlockCoord> =
        normalizePolyomino(blocks.map { BlockCoord(it.x, -it.y, it.zHeight) })

    private fun mutateOneBlockAndNormalize(blocks: List<BlockCoord>, rng: Random): List<BlockCoord> {
        if (blocks.isEmpty()) return blocks
        val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        val withoutLast = blocks.dropLast(1).toMutableList()
        val existingSet = withoutLast.map { it.x to it.y }.toSet()
        val candidates = mutableListOf<BlockCoord>()
        for (b in withoutLast) {
            for ((dx, dy) in dirs) {
                val p = (b.x + dx) to (b.y + dy)
                if (p !in existingSet && p != (blocks.last().x to blocks.last().y)) {
                    candidates.add(BlockCoord(p.first, p.second, 1))
                }
            }
        }
        val added = candidates.randomOrNull(rng) ?: BlockCoord(blocks.maxOf { it.x } + 1, 0, 1)
        withoutLast.add(added)
        return normalizePolyomino(withoutLast)
    }

    private fun normalizePolyomino(blocks: List<BlockCoord>): List<BlockCoord> {
        if (blocks.isEmpty()) return emptyList()
        val minX = blocks.minOf { it.x }
        val minY = blocks.minOf { it.y }
        return blocks
            .map { BlockCoord(it.x - minX, it.y - minY, it.zHeight) }
            .sortedWith(compareBy<BlockCoord> { it.x }.thenBy { it.y }.thenBy { it.zHeight })
    }

    private fun normalizeAngle(deg: Float): Float {
        val modded = deg % 360f
        return if (modded < 0f) modded + 360f else abs(modded)
    }
}
