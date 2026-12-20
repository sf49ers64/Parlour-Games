package com.example.engine

import com.example.model.Difficulty
import com.example.model.MatchOutcome
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class DropDisc { CRIMSON, GOLD }

data class FourInARowState(
    val board: List<List<DropDisc?>>, // 6 rows x 7 cols (row 0 = top)
    val turn: DropDisc = DropDisc.CRIMSON,
    val lastMove: GridPos? = null,
    val moveCounter: Int = 0,
    val winningCells: Set<GridPos> = emptySet(),
    val hintColumn: Int? = null,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val statusNote: String = "Tap any column to drop your crimson disc"
)

object FourInARowEngine {
    /**
     * How long a dropped disc takes to fall to [row] (0 = top). Shared by the board animation and
     * the rival's pacing, so the rival never replies while your disc is still falling.
     */
    fun dropMillis(row: Int): Int = (480 + row * 100).coerceIn(520, 1000)
    const val ROWS = 6
    const val COLS = 7

    fun initialState(): FourInARowState {
        return FourInARowState(
            board = List(ROWS) { List(COLS) { null } }
        )
    }

    fun legalColumns(state: FourInARowState): List<Int> {
        if (state.outcome != MatchOutcome.ONGOING) return emptyList()
        return (0 until COLS).filter { state.board[0][it] == null }
    }

    fun dropInColumn(state: FourInARowState, col: Int): FourInARowState {
        if (state.outcome != MatchOutcome.ONGOING || col !in 0 until COLS) return state
        val targetRow = (ROWS - 1 downTo 0).firstOrNull { state.board[it][col] == null } ?: return state
        val nextBoard = state.board.map { it.toMutableList() }
        nextBoard[targetRow][col] = state.turn

        val winLine = findWinningLine(nextBoard, targetRow, col, state.turn)
        val isFull = (0 until COLS).all { nextBoard[0][it] != null }
        val outcome = when {
            winLine.isNotEmpty() -> if (state.turn == DropDisc.CRIMSON) MatchOutcome.PLAYER_ONE_WIN else MatchOutcome.PLAYER_TWO_WIN
            isFull -> MatchOutcome.DRAW
            else -> MatchOutcome.ONGOING
        }

        val nextTurn = if (state.turn == DropDisc.CRIMSON) DropDisc.GOLD else DropDisc.CRIMSON
        val note = when (outcome) {
            MatchOutcome.PLAYER_ONE_WIN -> "Four in a row for Crimson!"
            MatchOutcome.PLAYER_TWO_WIN -> "Four in a row for Burnished Gold!"
            MatchOutcome.DRAW -> "All 42 slots filled — it's a draw!"
            MatchOutcome.ONGOING -> if (nextTurn == DropDisc.CRIMSON) "Crimson to drop" else "Gold to drop"
        }

        return state.copy(
            board = nextBoard,
            turn = nextTurn,
            lastMove = GridPos(targetRow, col),
            moveCounter = state.moveCounter + 1,
            winningCells = winLine,
            hintColumn = null,
            outcome = outcome,
            statusNote = note
        )
    }

    private fun findWinningLine(
        board: List<List<DropDisc?>>,
        row: Int,
        col: Int,
        disc: DropDisc
    ): Set<GridPos> {
        val dirs = listOf(0 to 1, 1 to 0, 1 to 1, 1 to -1)
        for ((dr, dc) in dirs) {
            val cells = mutableListOf(GridPos(row, col))
            var r = row + dr
            var c = col + dc
            while (r in 0 until ROWS && c in 0 until COLS && board[r][c] == disc) {
                cells.add(GridPos(r, c))
                r += dr
                c += dc
            }
            r = row - dr
            c = col - dc
            while (r in 0 until ROWS && c in 0 until COLS && board[r][c] == disc) {
                cells.add(GridPos(r, c))
                r -= dr
                c -= dc
            }
            if (cells.size >= 4) return cells.toSet()
        }
        return emptySet()
    }

    fun chooseBestColumn(state: FourInARowState, difficulty: Difficulty): Int? {
        val cols = legalColumns(state)
        if (cols.isEmpty()) return null
        if (cols.size == 1) return cols.first()

        // Immediate winning drop check
        for (c in cols) {
            val next = dropInColumn(state, c)
            if (next.outcome != MatchOutcome.ONGOING && next.outcome != MatchOutcome.DRAW) {
                return c
            }
        }

        if (difficulty == Difficulty.NOVICE && Random.nextFloat() < 0.3f) {
            return cols.random()
        }

        val depth = when (difficulty) {
            Difficulty.NOVICE -> 2
            Difficulty.CLUB -> 4
            Difficulty.MASTER -> 5
        }

        val orderedCols = cols.sortedBy { kotlin.math.abs(it - 3) }
        val maximizing = state.turn == DropDisc.GOLD
        var bestScore = if (maximizing) Int.MIN_VALUE else Int.MAX_VALUE
        var bestCol = orderedCols.first()

        for (col in orderedCols) {
            val next = dropInColumn(state, col)
            val score = minimax(next, depth - 1, Int.MIN_VALUE / 2, Int.MAX_VALUE / 2)
            if (maximizing) {
                if (score > bestScore) {
                    bestScore = score
                    bestCol = col
                }
            } else {
                if (score < bestScore) {
                    bestScore = score
                    bestCol = col
                }
            }
        }
        return bestCol
    }

    private fun minimax(state: FourInARowState, depth: Int, alphaInit: Int, betaInit: Int): Int {
        if (state.outcome == MatchOutcome.PLAYER_TWO_WIN) return 10000 + depth * 50
        if (state.outcome == MatchOutcome.PLAYER_ONE_WIN) return -10000 - depth * 50
        if (state.outcome == MatchOutcome.DRAW) return 0
        if (depth <= 0) return evaluate(state)

        val cols = legalColumns(state).sortedBy { kotlin.math.abs(it - 3) }
        var alpha = alphaInit
        var beta = betaInit
        val maximizing = state.turn == DropDisc.GOLD

        if (maximizing) {
            var best = Int.MIN_VALUE / 2
            for (c in cols) {
                best = max(best, minimax(dropInColumn(state, c), depth - 1, alpha, beta))
                alpha = max(alpha, best)
                if (beta <= alpha) break
            }
            return best
        } else {
            var best = Int.MAX_VALUE / 2
            for (c in cols) {
                best = min(best, minimax(dropInColumn(state, c), depth - 1, alpha, beta))
                beta = min(beta, best)
                if (beta <= alpha) break
            }
            return best
        }
    }

    private fun evaluate(state: FourInARowState): Int {
        var score = 0
        // Center column control
        for (r in 0 until ROWS) {
            when (state.board[r][3]) {
                DropDisc.GOLD -> score += 6
                DropDisc.CRIMSON -> score -= 6
                null -> Unit
            }
        }

        // Score all 4-cell windows
        fun scoreWindow(a: DropDisc?, b: DropDisc?, c: DropDisc?, d: DropDisc?): Int {
            var gold = 0
            var crimson = 0
            var empty = 0
            for (cell in listOf(a, b, c, d)) {
                when (cell) {
                    DropDisc.GOLD -> gold++
                    DropDisc.CRIMSON -> crimson++
                    null -> empty++
                }
            }
            return when {
                gold == 4 -> 500
                gold == 3 && empty == 1 -> 18
                gold == 2 && empty == 2 -> 4
                crimson == 4 -> -500
                crimson == 3 && empty == 1 -> -22
                crimson == 2 && empty == 2 -> -4
                else -> 0
            }
        }

        for (r in 0 until ROWS) {
            for (c in 0 until COLS - 3) {
                score += scoreWindow(state.board[r][c], state.board[r][c + 1], state.board[r][c + 2], state.board[r][c + 3])
            }
        }
        for (r in 0 until ROWS - 3) {
            for (c in 0 until COLS) {
                score += scoreWindow(state.board[r][c], state.board[r + 1][c], state.board[r + 2][c], state.board[r + 3][c])
            }
        }
        for (r in 0 until ROWS - 3) {
            for (c in 0 until COLS - 3) {
                score += scoreWindow(state.board[r][c], state.board[r + 1][c + 1], state.board[r + 2][c + 2], state.board[r + 3][c + 3])
            }
        }
        for (r in 3 until ROWS) {
            for (c in 0 until COLS - 3) {
                score += scoreWindow(state.board[r][c], state.board[r - 1][c + 1], state.board[r - 2][c + 2], state.board[r - 3][c + 3])
            }
        }
        return score
    }
}
