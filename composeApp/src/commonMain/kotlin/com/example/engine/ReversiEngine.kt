package com.example.engine

import com.example.model.Difficulty
import com.example.model.MatchOutcome
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class ReversiDisc { DARK, LIGHT }

data class ReversiMove(
    val pos: GridPos,
    val flipped: List<GridPos>
)

data class ReversiState(
    val board: List<List<ReversiDisc?>>,
    val turn: ReversiDisc = ReversiDisc.DARK,
    val lastMove: GridPos? = null,
    val lastFlipped: Set<GridPos> = emptySet(),
    val moveCounter: Int = 0,
    val hintPos: GridPos? = null,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val statusNote: String = "Obsidian opens on the emerald baize"
) {
    val darkCount: Int get() = board.sumOf { row -> row.count { it == ReversiDisc.DARK } }
    val lightCount: Int get() = board.sumOf { row -> row.count { it == ReversiDisc.LIGHT } }
}

data class ReversiStepResult(
    val state: ReversiState,
    val flippedCount: Int,
    val opponentPassed: Boolean,
    val tookCorner: Boolean
)

object ReversiEngine {
    private val directions = listOf(
        -1 to -1, -1 to 0, -1 to 1,
        0 to -1,           0 to 1,
        1 to -1,  1 to 0,  1 to 1
    )

    private val weights = arrayOf(
        intArrayOf(120, -25, 20, 8, 8, 20, -25, 120),
        intArrayOf(-25, -45, -5, -5, -5, -5, -45, -25),
        intArrayOf(20, -5, 15, 3, 3, 15, -5, 20),
        intArrayOf(8, -5, 3, 3, 3, 3, -5, 8),
        intArrayOf(8, -5, 3, 3, 3, 3, -5, 8),
        intArrayOf(20, -5, 15, 3, 3, 15, -5, 20),
        intArrayOf(-25, -45, -5, -5, -5, -5, -45, -25),
        intArrayOf(120, -25, 20, 8, 8, 20, -25, 120)
    )

    fun initialState(): ReversiState {
        val board = MutableList(8) { MutableList<ReversiDisc?>(8) { null } }
        board[3][3] = ReversiDisc.LIGHT
        board[3][4] = ReversiDisc.DARK
        board[4][3] = ReversiDisc.DARK
        board[4][4] = ReversiDisc.LIGHT
        return ReversiState(board = board)
    }

    fun legalMoves(state: ReversiState, disc: ReversiDisc = state.turn): List<ReversiMove> {
        if (state.outcome != MatchOutcome.ONGOING) return emptyList()
        val result = mutableListOf<ReversiMove>()
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                if (state.board[r][c] != null) continue
                val flipped = computeFlips(state.board, r, c, disc)
                if (flipped.isNotEmpty()) {
                    result.add(ReversiMove(GridPos(r, c), flipped))
                }
            }
        }
        return result
    }

    private fun computeFlips(
        board: List<List<ReversiDisc?>>,
        row: Int,
        col: Int,
        disc: ReversiDisc
    ): List<GridPos> {
        val opp = if (disc == ReversiDisc.DARK) ReversiDisc.LIGHT else ReversiDisc.DARK
        val allFlips = mutableListOf<GridPos>()
        for ((dr, dc) in directions) {
            val line = mutableListOf<GridPos>()
            var r = row + dr
            var c = col + dc
            while (r in 0..7 && c in 0..7 && board[r][c] == opp) {
                line.add(GridPos(r, c))
                r += dr
                c += dc
            }
            if (line.isNotEmpty() && r in 0..7 && c in 0..7 && board[r][c] == disc) {
                allFlips.addAll(line)
            }
        }
        return allFlips
    }

    fun applyMove(state: ReversiState, pos: GridPos): ReversiStepResult {
        val flips = computeFlips(state.board, pos.row, pos.col, state.turn)
        if (state.board[pos.row][pos.col] != null || flips.isEmpty()) {
            return ReversiStepResult(state, 0, false, false)
        }
        val nextBoard = state.board.map { it.toMutableList() }
        nextBoard[pos.row][pos.col] = state.turn
        for (f in flips) {
            nextBoard[f.row][f.col] = state.turn
        }

        val other = if (state.turn == ReversiDisc.DARK) ReversiDisc.LIGHT else ReversiDisc.DARK
        val tempOther = state.copy(board = nextBoard, turn = other, outcome = MatchOutcome.ONGOING)
        val otherMoves = legalMoves(tempOther, other)
        val sameMoves = if (otherMoves.isEmpty()) legalMoves(tempOther.copy(turn = state.turn), state.turn) else emptyList()

        val tookCorner = (pos.row == 0 || pos.row == 7) && (pos.col == 0 || pos.col == 7)

        val (nextTurn, passed, outcome) = when {
            otherMoves.isNotEmpty() -> Triple(other, false, MatchOutcome.ONGOING)
            sameMoves.isNotEmpty() -> Triple(state.turn, true, MatchOutcome.ONGOING)
            else -> {
                val dark = nextBoard.sumOf { r -> r.count { it == ReversiDisc.DARK } }
                val light = nextBoard.sumOf { r -> r.count { it == ReversiDisc.LIGHT } }
                val result = when {
                    dark > light -> MatchOutcome.PLAYER_ONE_WIN
                    light > dark -> MatchOutcome.PLAYER_TWO_WIN
                    else -> MatchOutcome.DRAW
                }
                Triple(other, false, result)
            }
        }

        val note = when (outcome) {
            MatchOutcome.PLAYER_ONE_WIN -> "Obsidian dominates the baize!"
            MatchOutcome.PLAYER_TWO_WIN -> "Ivory sweeps the board!"
            MatchOutcome.DRAW -> "Dead even — a classic tie!"
            MatchOutcome.ONGOING -> when {
                passed -> "${if (other == ReversiDisc.DARK) "Obsidian" else "Ivory"} has no legal moves and passes!"
                tookCorner -> "Corner seized! +${flips.size} flipped"
                else -> "Flipped ${flips.size} ${if (flips.size == 1) "disc" else "discs"}"
            }
        }

        return ReversiStepResult(
            state = state.copy(
                board = nextBoard,
                turn = nextTurn,
                lastMove = pos,
                lastFlipped = flips.toSet(),
                moveCounter = state.moveCounter + 1,
                hintPos = null,
                outcome = outcome,
                statusNote = note
            ),
            flippedCount = flips.size,
            opponentPassed = passed,
            tookCorner = tookCorner
        )
    }

    fun chooseBestMove(state: ReversiState, difficulty: Difficulty): GridPos? {
        val moves = legalMoves(state)
        if (moves.isEmpty()) return null
        if (moves.size == 1) return moves.first().pos

        if (difficulty == Difficulty.NOVICE && Random.nextFloat() < 0.35f) {
            return moves.random().pos
        }

        val depth = when (difficulty) {
            Difficulty.NOVICE -> 1
            Difficulty.CLUB -> 3
            Difficulty.MASTER -> 4
        }
        val maximizing = state.turn == ReversiDisc.LIGHT
        var bestScore = if (maximizing) Int.MIN_VALUE else Int.MAX_VALUE
        val bestMoves = mutableListOf<GridPos>()

        for (m in moves) {
            val next = applyMove(state, m.pos).state
            val score = minimax(next, depth - 1, Int.MIN_VALUE / 2, Int.MAX_VALUE / 2)
            if (maximizing) {
                if (score > bestScore) {
                    bestScore = score
                    bestMoves.clear()
                    bestMoves.add(m.pos)
                } else if (score == bestScore) {
                    bestMoves.add(m.pos)
                }
            } else {
                if (score < bestScore) {
                    bestScore = score
                    bestMoves.clear()
                    bestMoves.add(m.pos)
                } else if (score == bestScore) {
                    bestMoves.add(m.pos)
                }
            }
        }
        return bestMoves.random()
    }

    private fun minimax(state: ReversiState, depth: Int, alphaInit: Int, betaInit: Int): Int {
        if (depth <= 0 || state.outcome != MatchOutcome.ONGOING) {
            return evaluate(state)
        }
        val moves = legalMoves(state)
        if (moves.isEmpty()) return evaluate(state)

        var alpha = alphaInit
        var beta = betaInit
        val maximizing = state.turn == ReversiDisc.LIGHT

        if (maximizing) {
            var best = Int.MIN_VALUE / 2
            for (m in moves) {
                val next = applyMove(state, m.pos).state
                best = max(best, minimax(next, depth - 1, alpha, beta))
                alpha = max(alpha, best)
                if (beta <= alpha) break
            }
            return best
        } else {
            var best = Int.MAX_VALUE / 2
            for (m in moves) {
                val next = applyMove(state, m.pos).state
                best = min(best, minimax(next, depth - 1, alpha, beta))
                beta = min(beta, best)
                if (beta <= alpha) break
            }
            return best
        }
    }

    private fun evaluate(state: ReversiState): Int {
        if (state.outcome == MatchOutcome.PLAYER_TWO_WIN) return 10000
        if (state.outcome == MatchOutcome.PLAYER_ONE_WIN) return -10000
        if (state.outcome == MatchOutcome.DRAW) return 0

        val totalPieces = state.darkCount + state.lightCount
        var positional = 0
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                when (state.board[r][c]) {
                    ReversiDisc.LIGHT -> positional += weights[r][c]
                    ReversiDisc.DARK -> positional -= weights[r][c]
                    null -> Unit
                }
            }
        }
        val discDiff = state.lightCount - state.darkCount
        val mobility = legalMoves(state, ReversiDisc.LIGHT).size - legalMoves(state, ReversiDisc.DARK).size
        return if (totalPieces > 52) {
            positional + discDiff * 18 + mobility * 6
        } else {
            positional + discDiff * 2 + mobility * 10
        }
    }
}
