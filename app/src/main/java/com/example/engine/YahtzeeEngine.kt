package com.example.engine

import com.example.model.Difficulty
import com.example.model.MatchOutcome
import kotlin.random.Random

enum class YahtzeeCategory(
    val label: String,
    val shortHint: String,
    val isUpper: Boolean
) {
    ONES("Ones", "Sum of 1s", true),
    TWOS("Twos", "Sum of 2s", true),
    THREES("Threes", "Sum of 3s", true),
    FOURS("Fours", "Sum of 4s", true),
    FIVES("Fives", "Sum of 5s", true),
    SIXES("Sixes", "Sum of 6s", true),
    THREE_OF_A_KIND("3 of a Kind", "Sum all dice", false),
    FOUR_OF_A_KIND("4 of a Kind", "Sum all dice", false),
    FULL_HOUSE("Full House", "25 pts", false),
    SMALL_STRAIGHT("Sm. Straight", "30 pts", false),
    LARGE_STRAIGHT("Lg. Straight", "40 pts", false),
    YAHTZEE("Yahtzee", "50 pts", false),
    CHANCE("Chance", "Sum all dice", false)
}

enum class YahtzeePlayer { ONE, TWO }

data class YahtzeeScorecard(
    val scores: Map<YahtzeeCategory, Int> = emptyMap(),
    val yahtzeeBonuses: Int = 0
) {
    val upperSubtotal: Int
        get() = YahtzeeCategory.entries.filter { it.isUpper }.sumOf { scores[it] ?: 0 }

    val upperBonus: Int
        get() = if (upperSubtotal >= 63) 35 else 0

    val lowerSubtotal: Int
        get() = YahtzeeCategory.entries.filter { !it.isUpper }.sumOf { scores[it] ?: 0 } + (yahtzeeBonuses * 100)

    val grandTotal: Int
        get() = upperSubtotal + upperBonus + lowerSubtotal

    val isComplete: Boolean
        get() = scores.size == YahtzeeCategory.entries.size
}

data class YahtzeeHint(
    val holdIndices: Set<Int> = emptySet(),
    val recommendedCategory: YahtzeeCategory? = null,
    val shouldRollAgain: Boolean = false
)

data class YahtzeeState(
    val dice: List<Int> = listOf(1, 2, 3, 4, 5),
    val held: List<Boolean> = List(5) { false },
    val rollsUsed: Int = 0, // 0 = hasn't rolled yet this turn; 1..3 = rolled
    val rollCounter: Int = 0, // increments each roll for subtle visual refresh
    val turn: YahtzeePlayer = YahtzeePlayer.ONE,
    val roundNumber: Int = 1, // 1..13
    val p1Card: YahtzeeScorecard = YahtzeeScorecard(),
    val p2Card: YahtzeeScorecard = YahtzeeScorecard(),
    val lastScoredCategory: YahtzeeCategory? = null,
    val lastScoredPlayer: YahtzeePlayer? = null,
    val hint: YahtzeeHint? = null,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val statusNote: String = "Shake the cup and roll all five dice!"
) {
    val rollsLeft: Int get() = (3 - rollsUsed).coerceAtLeast(0)
    val activeCard: YahtzeeScorecard get() = if (turn == YahtzeePlayer.ONE) p1Card else p2Card
}

data class YahtzeeScoreResult(
    val state: YahtzeeState,
    val pointsScored: Int,
    val earnedYahtzeeBonus: Boolean,
    val bigScore: Boolean
)

object YahtzeeEngine {

    fun initialState(): YahtzeeState = YahtzeeState()

    fun isYahtzee(dice: List<Int>): Boolean = dice.size == 5 && dice.distinct().size == 1

    /**
     * Score including the official Joker rule: a Yahtzee rolled after the Yahtzee box is filled,
     * when its matching upper box is also filled, scores Full House, Small and Large Straight at
     * full value.
     */
    fun scoreForCategory(dice: List<Int>, category: YahtzeeCategory, card: YahtzeeScorecard): Int {
        val base = scoreForCategory(dice, category)
        if (!isJoker(dice, card)) return base
        return when (category) {
            YahtzeeCategory.FULL_HOUSE -> 25
            YahtzeeCategory.SMALL_STRAIGHT -> 30
            YahtzeeCategory.LARGE_STRAIGHT -> 40
            else -> base
        }
    }

    fun isJoker(dice: List<Int>, card: YahtzeeScorecard): Boolean {
        if (!isYahtzee(dice) || YahtzeeCategory.YAHTZEE !in card.scores) return false
        return upperCategoryForFace(dice.first()) in card.scores
    }

    fun scoreForCategory(dice: List<Int>, category: YahtzeeCategory): Int {
        val counts = IntArray(7)
        var sum = 0
        for (d in dice) {
            if (d in 1..6) {
                counts[d]++
                sum += d
            }
        }
        val maxOfAKind = counts.maxOrNull() ?: 0
        val distinctSorted = dice.distinct().sorted()

        return when (category) {
            YahtzeeCategory.ONES -> counts[1] * 1
            YahtzeeCategory.TWOS -> counts[2] * 2
            YahtzeeCategory.THREES -> counts[3] * 3
            YahtzeeCategory.FOURS -> counts[4] * 4
            YahtzeeCategory.FIVES -> counts[5] * 5
            YahtzeeCategory.SIXES -> counts[6] * 6
            YahtzeeCategory.THREE_OF_A_KIND -> if (maxOfAKind >= 3) sum else 0
            YahtzeeCategory.FOUR_OF_A_KIND -> if (maxOfAKind >= 4) sum else 0
            YahtzeeCategory.FULL_HOUSE -> {
                val has3 = counts.any { it == 3 }
                val has2 = counts.any { it == 2 }
                if ((has3 && has2) || maxOfAKind == 5) 25 else 0
            }
            YahtzeeCategory.SMALL_STRAIGHT -> {
                val set = distinctSorted.toSet()
                val ok = set.containsAll(listOf(1, 2, 3, 4)) ||
                    set.containsAll(listOf(2, 3, 4, 5)) ||
                    set.containsAll(listOf(3, 4, 5, 6))
                if (ok) 30 else 0
            }
            YahtzeeCategory.LARGE_STRAIGHT -> {
                val ok = distinctSorted == listOf(1, 2, 3, 4, 5) ||
                    distinctSorted == listOf(2, 3, 4, 5, 6)
                if (ok) 40 else 0
            }
            YahtzeeCategory.YAHTZEE -> if (maxOfAKind == 5) 50 else 0
            YahtzeeCategory.CHANCE -> sum
        }
    }

    fun rollDice(state: YahtzeeState, rng: Random = Random.Default): YahtzeeState {
        if (state.outcome != MatchOutcome.ONGOING || state.rollsUsed >= 3) return state
        val effectiveHeld = if (state.rollsUsed == 0) List(5) { false } else state.held
        val nextDice = List(5) { idx ->
            if (effectiveHeld[idx]) state.dice[idx] else rng.nextInt(1, 7)
        }
        val nextRollsUsed = state.rollsUsed + 1
        val left = 3 - nextRollsUsed
        val note = when {
            isYahtzee(nextDice) -> "YAHTZEE! Five of a kind!"
            left == 0 -> "Final roll — choose a category to score"
            else -> "Tap dice to hold, or pick a score ($left ${if (left == 1) "roll" else "rolls"} left)"
        }
        return state.copy(
            dice = nextDice,
            held = effectiveHeld,
            rollsUsed = nextRollsUsed,
            rollCounter = state.rollCounter + 1,
            hint = null,
            statusNote = note
        )
    }

    fun toggleHold(state: YahtzeeState, index: Int): YahtzeeState {
        if (state.outcome != MatchOutcome.ONGOING) return state
        if (state.rollsUsed == 0 || state.rollsUsed >= 3 || index !in 0..4) return state
        val nextHeld = state.held.toMutableList()
        nextHeld[index] = !nextHeld[index]
        return state.copy(held = nextHeld, hint = null)
    }

    fun applyHoldMask(state: YahtzeeState, holdIndices: Set<Int>): YahtzeeState {
        if (state.outcome != MatchOutcome.ONGOING || state.rollsUsed == 0 || state.rollsUsed >= 3) return state
        return state.copy(
            held = List(5) { it in holdIndices },
            hint = null
        )
    }

    fun selectCategory(state: YahtzeeState, category: YahtzeeCategory): YahtzeeScoreResult {
        if (state.outcome != MatchOutcome.ONGOING || state.rollsUsed == 0) {
            return YahtzeeScoreResult(state, 0, false, false)
        }
        val card = state.activeCard
        if (category in card.scores) {
            return YahtzeeScoreResult(state, 0, false, false)
        }

        val points = scoreForCategory(state.dice, category, card)
        val bonusYahtzee = isYahtzee(state.dice) && (card.scores[YahtzeeCategory.YAHTZEE] ?: 0) == 50
        val updatedCard = card.copy(
            scores = card.scores + (category to points),
            yahtzeeBonuses = card.yahtzeeBonuses + if (bonusYahtzee) 1 else 0
        )

        val nextP1 = if (state.turn == YahtzeePlayer.ONE) updatedCard else state.p1Card
        val nextP2 = if (state.turn == YahtzeePlayer.TWO) updatedCard else state.p2Card

        val finished = nextP1.isComplete && nextP2.isComplete
        val nextTurn = if (state.turn == YahtzeePlayer.ONE) YahtzeePlayer.TWO else YahtzeePlayer.ONE
        val nextRound = if (nextTurn == YahtzeePlayer.ONE && !finished) (state.roundNumber + 1).coerceAtMost(13) else state.roundNumber

        val outcome = if (finished) {
            when {
                nextP1.grandTotal > nextP2.grandTotal -> MatchOutcome.PLAYER_ONE_WIN
                nextP2.grandTotal > nextP1.grandTotal -> MatchOutcome.PLAYER_TWO_WIN
                else -> MatchOutcome.DRAW
            }
        } else MatchOutcome.ONGOING

        val bigScore = bonusYahtzee ||
            category == YahtzeeCategory.YAHTZEE && points > 0 ||
            category == YahtzeeCategory.LARGE_STRAIGHT && points > 0 ||
            category == YahtzeeCategory.FULL_HOUSE && points > 0 ||
            points >= 24

        val note = when (outcome) {
            MatchOutcome.PLAYER_ONE_WIN -> "Final score: ${nextP1.grandTotal} to ${nextP2.grandTotal}!"
            MatchOutcome.PLAYER_TWO_WIN -> "Rival finishes ahead: ${nextP2.grandTotal} to ${nextP1.grandTotal}!"
            MatchOutcome.DRAW -> "Incredible tie at ${nextP1.grandTotal} points!"
            MatchOutcome.ONGOING -> {
                val bonusTxt = if (bonusYahtzee) " (+100 Yahtzee Bonus!)" else ""
                "Scored $points in ${category.label}$bonusTxt"
            }
        }

        val nextState = state.copy(
            held = List(5) { false },
            rollsUsed = 0,
            turn = nextTurn,
            roundNumber = nextRound,
            p1Card = nextP1,
            p2Card = nextP2,
            lastScoredCategory = category,
            lastScoredPlayer = state.turn,
            hint = null,
            outcome = outcome,
            statusNote = note
        )
        return YahtzeeScoreResult(nextState, points, bonusYahtzee, bigScore)
    }

    /**
     * Evaluates whether to roll again (with recommended hold indices) or score immediately.
     */
    fun computeHint(state: YahtzeeState, difficulty: Difficulty = Difficulty.MASTER): YahtzeeHint {
        if (state.rollsUsed == 0) {
            return YahtzeeHint(shouldRollAgain = true)
        }
        val card = state.activeCard
        val open = YahtzeeCategory.entries.filter { it !in card.scores }
        if (open.isEmpty()) return YahtzeeHint()

        val bestCat = chooseBestCategory(state.dice, card, difficulty)
        val bestPts = scoreForCategory(state.dice, bestCat, card)

        // Stop early if already holding a high-value combo or on final roll
        val stopNow = state.rollsUsed >= 3 ||
            (isYahtzee(state.dice) && (YahtzeeCategory.YAHTZEE in open || (card.scores[YahtzeeCategory.YAHTZEE] ?: 0) == 50)) ||
            (bestCat == YahtzeeCategory.LARGE_STRAIGHT && bestPts == 40) ||
            (bestCat == YahtzeeCategory.FULL_HOUSE && bestPts == 25 && YahtzeeCategory.YAHTZEE !in open)

        if (stopNow) {
            return YahtzeeHint(recommendedCategory = bestCat, shouldRollAgain = false)
        }

        val holdSet = chooseHoldIndices(state.dice, card, difficulty)
        return if (holdSet.size == 5) {
            YahtzeeHint(holdIndices = holdSet, recommendedCategory = bestCat, shouldRollAgain = false)
        } else {
            YahtzeeHint(holdIndices = holdSet, recommendedCategory = bestCat, shouldRollAgain = true)
        }
    }

    fun chooseHoldIndices(
        dice: List<Int>,
        card: YahtzeeScorecard,
        difficulty: Difficulty
    ): Set<Int> {
        val counts = IntArray(7)
        dice.forEach { if (it in 1..6) counts[it]++ }

        // If Yahtzee already rolled, hold all 5
        if (isYahtzee(dice)) return setOf(0, 1, 2, 3, 4)

        val open = YahtzeeCategory.entries.filter { it !in card.scores }.toSet()

        // Large straight already rolled & open
        if (YahtzeeCategory.LARGE_STRAIGHT in open && scoreForCategory(dice, YahtzeeCategory.LARGE_STRAIGHT) == 40) {
            return setOf(0, 1, 2, 3, 4)
        }

        // Full house already rolled & open (keep if Yahtzee closed or novice)
        if (YahtzeeCategory.FULL_HOUSE in open && scoreForCategory(dice, YahtzeeCategory.FULL_HOUSE) == 25) {
            val tripleFace = (6 downTo 1).firstOrNull { counts[it] == 3 } ?: 0
            if (difficulty != Difficulty.MASTER || YahtzeeCategory.YAHTZEE !in open || tripleFace <= 3) {
                return setOf(0, 1, 2, 3, 4)
            }
        }

        // Check for 4-card straight chasing Large Straight
        if (YahtzeeCategory.LARGE_STRAIGHT in open || YahtzeeCategory.SMALL_STRAIGHT in open) {
            val straightRuns = listOf(listOf(2, 3, 4, 5), listOf(1, 2, 3, 4), listOf(3, 4, 5, 6))
            for (run in straightRuns) {
                if (run.all { counts[it] >= 1 }) {
                    // Hold one of each number in the 4-straight!
                    val held = mutableSetOf<Int>()
                    val seen = mutableSetOf<Int>()
                    dice.forEachIndexed { idx, v ->
                        if (v in run && seen.add(v)) held.add(idx)
                    }
                    if (held.size == 4) return held
                }
            }
        }

        // Otherwise hold the most frequent face (breaking ties in favor of higher face value & open Upper slot)
        var bestFace = 6
        var bestPriority = -1
        for (face in 1..6) {
            if (counts[face] == 0) continue
            val upperCat = upperCategoryForFace(face)
            val upperOpenBonus = if (upperCat in open) 4 else 0
            val priority = counts[face] * 20 + face * 2 + upperOpenBonus
            if (priority > bestPriority) {
                bestPriority = priority
                bestFace = face
            }
        }

        val held = mutableSetOf<Int>()
        dice.forEachIndexed { idx, v ->
            if (v == bestFace) held.add(idx)
        }

        // If we have 2 pairs and Full House is open, hold both pairs!
        val pairs = (1..6).filter { counts[it] == 2 }
        if (pairs.size == 2 && YahtzeeCategory.FULL_HOUSE in open) {
            held.clear()
            dice.forEachIndexed { idx, v ->
                if (v in pairs) held.add(idx)
            }
        }

        // Novice occasionally drops a held die for a more relaxed feel
        if (difficulty == Difficulty.NOVICE && held.size >= 2 && Random.nextFloat() < 0.25f) {
            held.remove(held.first())
        }
        return held
    }

    fun chooseBestCategory(
        dice: List<Int>,
        card: YahtzeeScorecard,
        difficulty: Difficulty
    ): YahtzeeCategory {
        val open = YahtzeeCategory.entries.filter { it !in card.scores }
        if (open.size == 1) return open.first()

        if (difficulty == Difficulty.NOVICE && Random.nextFloat() < 0.28f) {
            val nonZero = open.filter { scoreForCategory(dice, it, card) > 0 }
            if (nonZero.isNotEmpty()) return nonZero.random()
        }

        return open.maxBy { cat ->
            val pts = scoreForCategory(dice, cat, card)
            var utility = pts.toDouble()

            when (cat) {
                YahtzeeCategory.YAHTZEE -> {
                    utility += if (pts == 50) 80.0 else -18.0
                }
                YahtzeeCategory.LARGE_STRAIGHT -> {
                    utility += if (pts == 40) 35.0 else -12.0
                }
                YahtzeeCategory.SMALL_STRAIGHT -> {
                    utility += if (pts == 30) 22.0 else -8.0
                }
                YahtzeeCategory.FULL_HOUSE -> {
                    utility += if (pts == 25) 18.0 else -9.0
                }
                YahtzeeCategory.FOUR_OF_A_KIND -> {
                    utility += if (pts > 0) 8.0 else -10.0
                }
                YahtzeeCategory.THREE_OF_A_KIND -> {
                    utility += if (pts >= 18) 5.0 else -7.0
                }
                YahtzeeCategory.CHANCE -> {
                    // Save Chance as a safety net unless score is strong (>= 22)
                    utility += if (pts >= 22) 2.0 else -10.0
                }
                else -> {
                    // Upper section: reward hitting 3-of-a-kind par toward the 63-point (+35) bonus
                    val face = faceForUpperCategory(cat)
                    val par = face * 3
                    if (pts >= par) utility += 14.0
                    else if (pts == 0) utility += (7 - face) * 1.6 // prefer scratching Ones/Twos over Sixes
                }
            }
            utility
        }
    }

    private fun upperCategoryForFace(face: Int): YahtzeeCategory = when (face) {
        1 -> YahtzeeCategory.ONES
        2 -> YahtzeeCategory.TWOS
        3 -> YahtzeeCategory.THREES
        4 -> YahtzeeCategory.FOURS
        5 -> YahtzeeCategory.FIVES
        else -> YahtzeeCategory.SIXES
    }

    private fun faceForUpperCategory(cat: YahtzeeCategory): Int = when (cat) {
        YahtzeeCategory.ONES -> 1
        YahtzeeCategory.TWOS -> 2
        YahtzeeCategory.THREES -> 3
        YahtzeeCategory.FOURS -> 4
        YahtzeeCategory.FIVES -> 5
        else -> 6
    }
}
