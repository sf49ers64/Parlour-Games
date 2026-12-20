package com.example.engine

import com.example.model.Difficulty
import com.example.model.MatchOutcome
import kotlin.math.abs
import kotlin.random.Random

enum class BackgammonColor { WHITE, CRIMSON }

/**
 * Represents a single die move in Backgammon.
 * fromPoint: 0..23 for board points, or BAR_INDEX (-1) for entering from the bar.
 * toPoint: 0..23 for board points, or BEAR_OFF_INDEX (24) for bearing off.
 */
data class BackgammonMove(
    val fromPoint: Int,
    val toPoint: Int,
    val dieUsed: Int,
    val isHit: Boolean = false
)

data class BackgammonState(
    // Positive values = WHITE checkers count, negative values = CRIMSON checkers count
    // WHITE moves 23 -> 0 (home board 0..5); CRIMSON moves 0 -> 23 (home board 18..23)
    val points: List<Int>,
    val whiteBar: Int = 0,
    val crimsonBar: Int = 0,
    val whiteBorneOff: Int = 0,
    val crimsonBorneOff: Int = 0,
    val turn: BackgammonColor = BackgammonColor.WHITE,
    val rolledDice: List<Int> = emptyList(),    // The 2 physical dice values rolled this turn
    val remainingDice: List<Int> = emptyList(), // Remaining die moves (2 entries, or 4 on doubles)
    val rollCounter: Int = 0,
    val selectedFrom: Int? = null,              // 0..23 or BAR_INDEX (-1)
    val lastMove: BackgammonMove? = null,
    val hintMove: BackgammonMove? = null,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val statusNote: String = "Roll the dice to begin the match"
) {
    val needsRoll: Boolean get() = outcome == MatchOutcome.ONGOING && remainingDice.isEmpty()

    fun pipCount(color: BackgammonColor): Int {
        var pips = 0
        if (color == BackgammonColor.WHITE) {
            pips += whiteBar * 25
            for (i in 0..23) {
                if (points[i] > 0) pips += points[i] * (i + 1)
            }
        } else {
            pips += crimsonBar * 25
            for (i in 0..23) {
                if (points[i] < 0) pips += (-points[i]) * (24 - i)
            }
        }
        return pips
    }
}

data class BackgammonStepResult(
    val state: BackgammonState,
    val hitBlot: Boolean = false,
    val borneOff: Boolean = false,
    val turnEnded: Boolean = false
)

object BackgammonEngine {
    const val BAR_INDEX = -1
    const val BEAR_OFF_INDEX = 24

    fun initialState(): BackgammonState {
        val pts = MutableList(24) { 0 }
        // Standard Backgammon setup:
        // WHITE (+): moves 23 -> 0 (2 on 23, 5 on 12, 3 on 7, 5 on 5)
        pts[23] = 2
        pts[12] = 5
        pts[7] = 3
        pts[5] = 5
        // CRIMSON (-): moves 0 -> 23 (2 on 0, 5 on 11, 3 on 16, 5 on 18)
        pts[0] = -2
        pts[11] = -5
        pts[16] = -3
        pts[18] = -5
        return BackgammonState(points = pts)
    }

    fun rollDice(state: BackgammonState, rng: Random = Random.Default): BackgammonState {
        if (state.outcome != MatchOutcome.ONGOING || state.remainingDice.isNotEmpty()) return state
        val d1 = rng.nextInt(1, 7)
        val d2 = rng.nextInt(1, 7)
        val rem = if (d1 == d2) listOf(d1, d1, d1, d1) else listOf(d1, d2)
        val rolled = state.copy(
            rolledDice = listOf(d1, d2),
            remainingDice = rem,
            rollCounter = state.rollCounter + 1,
            selectedFrom = null,
            hintMove = null
        )

        val legal = legalMoves(rolled)
        if (legal.isEmpty()) {
            val nextTurn = opponent(state.turn)
            val who = if (state.turn == BackgammonColor.WHITE) "Ivory" else "Obsidian"
            return rolled.copy(
                remainingDice = emptyList(),
                turn = nextTurn,
                statusNote = "$who rolled $d1-$d2 with no legal moves — turn passes!"
            )
        }

        val hasBar = barCount(rolled, state.turn) > 0
        val doubleNote = if (d1 == d2) "Doubles ($d1-$d1)! Four moves!" else "Rolled $d1 & $d2"
        val autoSel = if (hasBar) BAR_INDEX else null
        return rolled.copy(
            selectedFrom = autoSel,
            statusNote = if (hasBar) "$doubleNote — re-enter from the bar" else "$doubleNote — select a checker"
        )
    }

    /**
     * Legal moves under the full rules: a player must use as many dice as possible, and if only
     * one of two different dice can be played, the larger one must be played when possible.
     */
    fun legalMoves(state: BackgammonState): List<BackgammonMove> {
        val raw = rawMoves(state)
        if (raw.size <= 1 && state.remainingDice.size <= 1) return raw
        if (raw.isEmpty()) return raw

        val target = state.remainingDice.size
        val memo = HashMap<String, Int>()
        val scored = raw.map { m -> m to (1 + maxDiceUsable(applyCore(state, m), target - 1, memo)) }
        val best = scored.maxOf { it.second }
        var kept = scored.filter { it.second == best }.map { it.first }

        // Only one die playable out of two different values: the larger must be used if possible.
        if (best == 1 && state.remainingDice.size == 2 && state.remainingDice[0] != state.remainingDice[1]) {
            val larger = state.remainingDice.max()
            val withLarger = kept.filter { it.dieUsed == larger }
            if (withLarger.isNotEmpty()) kept = withLarger
        }
        return kept
    }

    /** Most dice that can still be played from this position (early-exits once [cap] is reached). */
    private fun maxDiceUsable(state: BackgammonState, cap: Int, memo: HashMap<String, Int>): Int {
        if (cap <= 0 || state.remainingDice.isEmpty() || state.outcome != MatchOutcome.ONGOING) return 0
        val key = "${state.points}|${state.whiteBar}|${state.crimsonBar}|${state.whiteBorneOff}|" +
            "${state.crimsonBorneOff}|${state.remainingDice.sorted()}"
        memo[key]?.let { return it }
        var best = 0
        for (m in rawMoves(state)) {
            val used = 1 + maxDiceUsable(applyCore(state, m), cap - 1, memo)
            if (used > best) best = used
            if (best >= cap) break
        }
        memo[key] = best
        return best
    }

    /** Applies only the checker movement and die consumption (no turn handling or notes). */
    private fun applyCore(state: BackgammonState, move: BackgammonMove): BackgammonState {
        val pts = state.points.toMutableList()
        var wBar = state.whiteBar
        var cBar = state.crimsonBar
        var wOff = state.whiteBorneOff
        var cOff = state.crimsonBorneOff
        val white = state.turn == BackgammonColor.WHITE
        if (move.fromPoint == BAR_INDEX) {
            if (white) wBar-- else cBar--
        } else {
            pts[move.fromPoint] += if (white) -1 else 1
        }
        if (move.toPoint == BEAR_OFF_INDEX) {
            if (white) wOff++ else cOff++
        } else {
            if (isOpponentBlot(pts, move.toPoint, state.turn)) {
                pts[move.toPoint] = 0
                if (white) cBar++ else wBar++
            }
            pts[move.toPoint] += if (white) 1 else -1
        }
        val rem = state.remainingDice.toMutableList()
        rem.remove(move.dieUsed)
        val done = wOff >= 15 || cOff >= 15
        return state.copy(
            points = pts, whiteBar = wBar, crimsonBar = cBar,
            whiteBorneOff = wOff, crimsonBorneOff = cOff,
            remainingDice = if (done) emptyList() else rem,
            outcome = when {
                wOff >= 15 -> MatchOutcome.PLAYER_ONE_WIN
                cOff >= 15 -> MatchOutcome.PLAYER_TWO_WIN
                else -> MatchOutcome.ONGOING
            }
        )
    }

    /** Every single-die move, ignoring the use-as-many-dice-as-possible rule. */
    private fun rawMoves(state: BackgammonState): List<BackgammonMove> {
        if (state.outcome != MatchOutcome.ONGOING || state.remainingDice.isEmpty()) return emptyList()
        val distinctDice = state.remainingDice.distinct()
        val result = mutableListOf<BackgammonMove>()

        val myBar = barCount(state, state.turn)
        if (myBar > 0) {
            for (die in distinctDice) {
                val target = if (state.turn == BackgammonColor.WHITE) 24 - die else die - 1
                if (canLandOn(state.points, target, state.turn)) {
                    result.add(
                        BackgammonMove(
                            fromPoint = BAR_INDEX,
                            toPoint = target,
                            dieUsed = die,
                            isHit = isOpponentBlot(state.points, target, state.turn)
                        )
                    )
                }
            }
            return result
        }

        val canBearOff = allInHomeBoard(state, state.turn)
        for (die in distinctDice) {
            for (pt in 0..23) {
                if (!hasOwnChecker(state.points, pt, state.turn)) continue
                val target = if (state.turn == BackgammonColor.WHITE) pt - die else pt + die
                if (target in 0..23) {
                    if (canLandOn(state.points, target, state.turn)) {
                        result.add(
                            BackgammonMove(
                                fromPoint = pt,
                                toPoint = target,
                                dieUsed = die,
                                isHit = isOpponentBlot(state.points, target, state.turn)
                            )
                        )
                    }
                } else if (canBearOff) {
                    val exact = (state.turn == BackgammonColor.WHITE && target == -1) ||
                        (state.turn == BackgammonColor.CRIMSON && target == 24)
                    val highest = isFurthestHomeChecker(state.points, pt, state.turn)
                    if (exact || highest) {
                        result.add(
                            BackgammonMove(
                                fromPoint = pt,
                                toPoint = BEAR_OFF_INDEX,
                                dieUsed = die,
                                isHit = false
                            )
                        )
                    }
                }
            }
        }
        return result
    }

    fun applyMove(state: BackgammonState, move: BackgammonMove): BackgammonStepResult {
        if (state.outcome != MatchOutcome.ONGOING) return BackgammonStepResult(state)
        if (move.dieUsed !in state.remainingDice) return BackgammonStepResult(state)

        val nextPts = state.points.toMutableList()
        var wBar = state.whiteBar
        var cBar = state.crimsonBar
        var wOff = state.whiteBorneOff
        var cOff = state.crimsonBorneOff

        // Remove checker from source
        if (move.fromPoint == BAR_INDEX) {
            if (state.turn == BackgammonColor.WHITE) wBar = (wBar - 1).coerceAtLeast(0)
            else cBar = (cBar - 1).coerceAtLeast(0)
        } else {
            nextPts[move.fromPoint] += if (state.turn == BackgammonColor.WHITE) -1 else 1
        }

        // Place checker on destination or bear off
        var didHit = false
        var didBearOff = false
        if (move.toPoint == BEAR_OFF_INDEX) {
            didBearOff = true
            if (state.turn == BackgammonColor.WHITE) wOff++ else cOff++
        } else {
            if (isOpponentBlot(nextPts, move.toPoint, state.turn)) {
                didHit = true
                nextPts[move.toPoint] = 0
                if (state.turn == BackgammonColor.WHITE) cBar++ else wBar++
            }
            nextPts[move.toPoint] += if (state.turn == BackgammonColor.WHITE) 1 else -1
        }

        // Consume one matching die
        val nextRem = state.remainingDice.toMutableList()
        val dieIdx = nextRem.indexOf(move.dieUsed)
        if (dieIdx >= 0) nextRem.removeAt(dieIdx)

        val outcome = when {
            wOff >= 15 -> MatchOutcome.PLAYER_ONE_WIN
            cOff >= 15 -> MatchOutcome.PLAYER_TWO_WIN
            else -> MatchOutcome.ONGOING
        }

        val candidate = state.copy(
            points = nextPts,
            whiteBar = wBar,
            crimsonBar = cBar,
            whiteBorneOff = wOff,
            crimsonBorneOff = cOff,
            remainingDice = if (outcome != MatchOutcome.ONGOING) emptyList() else nextRem,
            selectedFrom = null,
            lastMove = move,
            hintMove = null,
            outcome = outcome
        )

        if (outcome != MatchOutcome.ONGOING) {
            val winNote = if (outcome == MatchOutcome.PLAYER_ONE_WIN) {
                "Ivory bears off all 15 checkers and wins!"
            } else {
                "Obsidian bears off all 15 checkers and wins!"
            }
            return BackgammonStepResult(
                state = candidate.copy(statusNote = winNote),
                hitBlot = didHit,
                borneOff = didBearOff,
                turnEnded = true
            )
        }

        // Check if turn continues or passes
        // Any raw move here is enough: legalMoves() always keeps at least one when raw moves exist.
        val moreMoves = if (candidate.remainingDice.isNotEmpty()) rawMoves(candidate) else emptyList()
        if (candidate.remainingDice.isEmpty() || moreMoves.isEmpty()) {
            val nextTurn = opponent(state.turn)
            val blockedSuffix = if (candidate.remainingDice.isNotEmpty()) " (no legal moves left)" else ""
            val nextLabel = if (nextTurn == BackgammonColor.WHITE) "Ivory" else "Obsidian"
            val note = when {
                didHit -> "Blot hit!$blockedSuffix — $nextLabel to roll"
                didBearOff -> "Checker borne off!$blockedSuffix — $nextLabel to roll"
                else -> "$nextLabel to roll the dice$blockedSuffix"
            }
            return BackgammonStepResult(
                state = candidate.copy(
                    turn = nextTurn,
                    remainingDice = emptyList(),
                    statusNote = note
                ),
                hitBlot = didHit,
                borneOff = didBearOff,
                turnEnded = true
            )
        }

        val stillBar = barCount(candidate, state.turn) > 0
        val note = when {
            stillBar -> "Re-enter remaining bar checker (${candidate.remainingDice.joinToString(", ")})"
            didHit -> "Hit! Opponent sent to the bar (${candidate.remainingDice.joinToString(", ")} left)"
            didBearOff -> "Borne off! (${candidate.remainingDice.joinToString(", ")} left)"
            else -> "Dice left: ${candidate.remainingDice.joinToString(", ")}"
        }
        return BackgammonStepResult(
            state = candidate.copy(
                selectedFrom = if (stillBar) BAR_INDEX else null,
                statusNote = note
            ),
            hitBlot = didHit,
            borneOff = didBearOff,
            turnEnded = false
        )
    }

    fun chooseBestMove(state: BackgammonState, difficulty: Difficulty): BackgammonMove? {
        val legal = legalMoves(state)
        if (legal.isEmpty()) return null
        if (legal.size == 1) return legal.first()

        if (difficulty == Difficulty.NOVICE && Random.nextFloat() < 0.32f) {
            return legal.random()
        }

        // Evaluate each legal move (plus 1-step lookahead for remaining die on Club/Master!)
        val turnColor = state.turn
        val lookahead = difficulty != Difficulty.NOVICE
        var bestScore = Double.NEGATIVE_INFINITY
        val bestMoves = mutableListOf<BackgammonMove>()

        for (move in legal) {
            val res = applyMove(state, move)
            val score = if (lookahead && !res.turnEnded && res.state.outcome == MatchOutcome.ONGOING) {
                val followUps = legalMoves(res.state)
                if (followUps.isEmpty()) evaluatePosition(res.state, turnColor)
                else followUps.maxOf { fm ->
                    evaluatePosition(applyMove(res.state, fm).state, turnColor)
                }
            } else {
                evaluatePosition(res.state, turnColor)
            }

            if (score > bestScore + 0.001) {
                bestScore = score
                bestMoves.clear()
                bestMoves.add(move)
            } else if (abs(score - bestScore) <= 0.001) {
                bestMoves.add(move)
            }
        }
        return bestMoves.random()
    }

    private fun evaluatePosition(state: BackgammonState, me: BackgammonColor): Double {
        if (state.outcome == MatchOutcome.PLAYER_ONE_WIN) return if (me == BackgammonColor.WHITE) 10000.0 else -10000.0
        if (state.outcome == MatchOutcome.PLAYER_TWO_WIN) return if (me == BackgammonColor.CRIMSON) 10000.0 else -10000.0

        val opp = opponent(me)
        val myOff = if (me == BackgammonColor.WHITE) state.whiteBorneOff else state.crimsonBorneOff
        val oppBar = barCount(state, opp)
        val myBar = barCount(state, me)
        val pipAdvantage = (state.pipCount(opp) - state.pipCount(me)).toDouble()

        var score = pipAdvantage * 1.15 + myOff * 28.0 + oppBar * 34.0 - myBar * 42.0

        var consecutiveMade = 0
        for (pt in 0..23) {
            val count = checkerCount(state.points, pt, me)
            if (count >= 2) {
                consecutiveMade++
                val isHome = if (me == BackgammonColor.WHITE) pt in 0..5 else pt in 18..23
                score += if (isHome) 14.0 else 8.0
                if (consecutiveMade >= 3) score += 6.0 // Prime bonus
                if (count > 5) score -= (count - 5) * 2.5 // Avoid over-stacking candlesticks
            } else {
                consecutiveMade = 0
                if (count == 1) {
                    // Blot penalty if opponent still has checkers that can reach it
                    val exposed = hasOpponentAhead(state, pt, me)
                    if (exposed) {
                        val homeDanger = if (me == BackgammonColor.WHITE) (24 - pt) * 0.45 else (pt + 1) * 0.45
                        score -= (14.0 + homeDanger)
                    } else {
                        score -= 1.5
                    }
                }
            }
        }
        return score
    }

    private fun hasOpponentAhead(state: BackgammonState, pt: Int, me: BackgammonColor): Boolean {
        val opp = opponent(me)
        if (barCount(state, opp) > 0) return true
        return if (me == BackgammonColor.WHITE) {
            // Crimson moves upward (0 -> 23), so Crimson checkers at indices < pt can hit WHITE at pt
            (0 until pt).any { state.points[it] < 0 }
        } else {
            // White moves downward (23 -> 0), so White checkers at indices > pt can hit CRIMSON at pt
            ((pt + 1)..23).any { state.points[it] > 0 }
        }
    }

    private fun allInHomeBoard(state: BackgammonState, color: BackgammonColor): Boolean {
        if (barCount(state, color) > 0) return false
        return if (color == BackgammonColor.WHITE) {
            (6..23).none { state.points[it] > 0 }
        } else {
            (0..17).none { state.points[it] < 0 }
        }
    }

    private fun isFurthestHomeChecker(points: List<Int>, pt: Int, color: BackgammonColor): Boolean {
        return if (color == BackgammonColor.WHITE) {
            // White home is 0..5; furthest from off is highest index
            ((pt + 1)..5).none { points[it] > 0 }
        } else {
            // Crimson home is 18..23; furthest from off is lowest index
            (18 until pt).none { points[it] < 0 }
        }
    }

    private fun canLandOn(points: List<Int>, pt: Int, color: BackgammonColor): Boolean {
        if (pt !in 0..23) return false
        return if (color == BackgammonColor.WHITE) points[pt] >= -1 else points[pt] <= 1
    }

    private fun isOpponentBlot(points: List<Int>, pt: Int, color: BackgammonColor): Boolean {
        if (pt !in 0..23) return false
        return if (color == BackgammonColor.WHITE) points[pt] == -1 else points[pt] == 1
    }

    private fun hasOwnChecker(points: List<Int>, pt: Int, color: BackgammonColor): Boolean {
        return if (color == BackgammonColor.WHITE) points[pt] > 0 else points[pt] < 0
    }

    private fun checkerCount(points: List<Int>, pt: Int, color: BackgammonColor): Int {
        return if (color == BackgammonColor.WHITE) points[pt].coerceAtLeast(0) else (-points[pt]).coerceAtLeast(0)
    }

    private fun barCount(state: BackgammonState, color: BackgammonColor): Int {
        return if (color == BackgammonColor.WHITE) state.whiteBar else state.crimsonBar
    }

    private fun opponent(color: BackgammonColor): BackgammonColor {
        return if (color == BackgammonColor.WHITE) BackgammonColor.CRIMSON else BackgammonColor.WHITE
    }
}
