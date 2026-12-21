package com.example.engine

import com.example.model.Difficulty
import com.example.model.MatchOutcome
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class CheckersOwner { RED, BLACK }

data class CheckerPiece(
    val owner: CheckersOwner,
    val isKing: Boolean = false
)

data class GridPos(val row: Int, val col: Int)

data class CheckersMove(
    val from: GridPos,
    val to: GridPos,
    val captured: GridPos? = null
)

data class CheckersState(
    val board: List<List<CheckerPiece?>>,
    val turn: CheckersOwner = CheckersOwner.RED,
    val selected: GridPos? = null,
    val chainPiece: GridPos? = null,
    val lastMove: CheckersMove? = null,
    val moveCounter: Int = 0,
    val hintMove: CheckersMove? = null,
    val redCaptured: Int = 0,
    val blackCaptured: Int = 0,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val statusNote: String = "Crimson moves first",
    /** Turns since the last capture or uncrowned-piece move (draw at QUIET_DRAW_PLIES). */
    val quietPlies: Int = 0,
    /**
     * Standard rules: if a jump is available you must take it. When false, jumps are optional
     * (a jump already in progress must still be finished).
     */
    val forcedJumps: Boolean = true
) {
    val redCount: Int get() = board.sumOf { row -> row.count { it?.owner == CheckersOwner.RED } }
    val blackCount: Int get() = board.sumOf { row -> row.count { it?.owner == CheckersOwner.BLACK } }
}

data class CheckersStepResult(
    val state: CheckersState,
    val captured: Boolean = false,
    val crowned: Boolean = false,
    val chainContinues: Boolean = false
)

object CheckersEngine {
    /** 40 moves per side with only kings shuffling and no captures = draw. */
    const val QUIET_DRAW_PLIES = 80

    fun initialState(forcedJumps: Boolean = true): CheckersState {
        val grid = MutableList(8) { row ->
            MutableList<CheckerPiece?>(8) { col ->
                if ((row + col) % 2 == 1) {
                    when {
                        row in 0..2 -> CheckerPiece(CheckersOwner.BLACK)
                        row in 5..7 -> CheckerPiece(CheckersOwner.RED)
                        else -> null
                    }
                } else null
            }
        }
        return CheckersState(board = grid, forcedJumps = forcedJumps)
    }

    fun legalMoves(state: CheckersState): List<CheckersMove> {
        if (state.outcome != MatchOutcome.ONGOING) return emptyList()
        if (state.chainPiece != null) {
            return capturesForPiece(state.board, state.chainPiece, state.turn)
        }
        val captures = mutableListOf<CheckersMove>()
        val regulars = mutableListOf<CheckersMove>()
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val p = state.board[r][c]
                if (p != null && p.owner == state.turn) {
                    val pos = GridPos(r, c)
                    captures.addAll(capturesForPiece(state.board, pos, state.turn))
                    regulars.addAll(slidesForPiece(state.board, pos, p))
                }
            }
        }
        return if (state.forcedJumps) captures.ifEmpty { regulars } else captures + regulars
    }

    private fun moveDirections(piece: CheckerPiece): List<Pair<Int, Int>> = when {
        piece.isKing -> listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
        piece.owner == CheckersOwner.RED -> listOf(-1 to -1, -1 to 1)
        else -> listOf(1 to -1, 1 to 1)
    }

    private fun slidesForPiece(
        board: List<List<CheckerPiece?>>,
        pos: GridPos,
        piece: CheckerPiece
    ): List<CheckersMove> {
        val result = mutableListOf<CheckersMove>()
        for ((dr, dc) in moveDirections(piece)) {
            val nr = pos.row + dr
            val nc = pos.col + dc
            if (nr in 0..7 && nc in 0..7 && board[nr][nc] == null) {
                result.add(CheckersMove(pos, GridPos(nr, nc)))
            }
        }
        return result
    }

    private fun capturesForPiece(
        board: List<List<CheckerPiece?>>,
        pos: GridPos,
        owner: CheckersOwner
    ): List<CheckersMove> {
        val piece = board[pos.row][pos.col] ?: return emptyList()
        if (piece.owner != owner) return emptyList()
        val result = mutableListOf<CheckersMove>()
        for ((dr, dc) in moveDirections(piece)) {
            val midR = pos.row + dr
            val midC = pos.col + dc
            val endR = pos.row + dr * 2
            val endC = pos.col + dc * 2
            if (endR in 0..7 && endC in 0..7) {
                val mid = board[midR][midC]
                if (mid != null && mid.owner != owner && board[endR][endC] == null) {
                    result.add(CheckersMove(pos, GridPos(endR, endC), GridPos(midR, midC)))
                }
            }
        }
        return result
    }

    fun applyMove(state: CheckersState, move: CheckersMove): CheckersStepResult {
        val piece = state.board[move.from.row][move.from.col] ?: return CheckersStepResult(state)
        val nextBoard = state.board.map { it.toMutableList() }
        nextBoard[move.from.row][move.from.col] = null
        val didCapture = move.captured != null
        if (move.captured != null) {
            nextBoard[move.captured.row][move.captured.col] = null
        }

        val becameKing = !piece.isKing && (
            (piece.owner == CheckersOwner.RED && move.to.row == 0) ||
                (piece.owner == CheckersOwner.BLACK && move.to.row == 7)
            )
        val placedPiece = piece.copy(isKing = piece.isKing || becameKing)
        nextBoard[move.to.row][move.to.col] = placedPiece

        val redCap = state.redCaptured + if (didCapture && state.turn == CheckersOwner.RED) 1 else 0
        val blackCap = state.blackCaptured + if (didCapture && state.turn == CheckersOwner.BLACK) 1 else 0

        // Standard American checkers: crowning ends a multi-jump chain; otherwise check further jumps.
        val followUpCaptures = if (didCapture && !becameKing) {
            capturesForPiece(nextBoard, move.to, state.turn)
        } else emptyList()

        if (followUpCaptures.isNotEmpty()) {
            val nextState = state.copy(
                board = nextBoard,
                selected = move.to,
                chainPiece = move.to,
                lastMove = move,
                moveCounter = state.moveCounter + 1,
                hintMove = null,
                redCaptured = redCap,
                blackCaptured = blackCap,
                statusNote = "Double jump available! Keep leaping.",
                quietPlies = 0
            )
            return CheckersStepResult(nextState, captured = true, crowned = false, chainContinues = true)
        }

        val nextTurn = if (state.turn == CheckersOwner.RED) CheckersOwner.BLACK else CheckersOwner.RED
        val candidate = state.copy(
            board = nextBoard,
            turn = nextTurn,
            selected = null,
            chainPiece = null,
            lastMove = move,
            moveCounter = state.moveCounter + 1,
            hintMove = null,
            redCaptured = redCap,
            blackCaptured = blackCap
        )

        val progress = didCapture || !piece.isKing
        val nextQuiet = if (progress) 0 else state.quietPlies + 1

        val nextLegal = legalMoves(candidate)
        val outcome = when {
            candidate.blackCount == 0 || (nextTurn == CheckersOwner.BLACK && nextLegal.isEmpty()) ->
                MatchOutcome.PLAYER_ONE_WIN
            candidate.redCount == 0 || (nextTurn == CheckersOwner.RED && nextLegal.isEmpty()) ->
                MatchOutcome.PLAYER_TWO_WIN
            nextQuiet >= QUIET_DRAW_PLIES -> MatchOutcome.DRAW
            else -> MatchOutcome.ONGOING
        }

        val note = when (outcome) {
            MatchOutcome.PLAYER_ONE_WIN -> "Crimson claims the board!"
            MatchOutcome.PLAYER_TWO_WIN -> "Obsidian wins the match!"
            MatchOutcome.DRAW -> "Draw — 40 moves each without a capture or advance"
            else -> when {
                becameKing -> "Crowned a King!"
                didCapture -> "Clean capture!"
                nextLegal.any { it.captured != null } -> "Jump required!"
                else -> if (nextTurn == CheckersOwner.RED) "Crimson to move" else "Obsidian to move"
            }
        }

        return CheckersStepResult(
            state = candidate.copy(outcome = outcome, statusNote = note, quietPlies = nextQuiet),
            captured = didCapture,
            crowned = becameKing,
            chainContinues = false
        )
    }

    fun chooseBestMove(state: CheckersState, difficulty: Difficulty): CheckersMove? {
        val moves = legalMoves(state)
        if (moves.isEmpty()) return null
        if (moves.size == 1) return moves.first()

        if (difficulty == Difficulty.NOVICE && Random.nextFloat() < 0.35f) {
            return moves.random()
        }

        val depth = when (difficulty) {
            Difficulty.NOVICE -> 2
            Difficulty.CLUB -> 4
            Difficulty.MASTER -> 5
        }
        val maximizing = state.turn == CheckersOwner.BLACK
        var bestScore = if (maximizing) Int.MIN_VALUE else Int.MAX_VALUE
        val bestMoves = mutableListOf<CheckersMove>()

        for (move in moves) {
            val next = applyMove(state, move).state
            val score = minimax(next, depth - 1, Int.MIN_VALUE / 2, Int.MAX_VALUE / 2)
            if (maximizing) {
                if (score > bestScore) {
                    bestScore = score
                    bestMoves.clear()
                    bestMoves.add(move)
                } else if (score == bestScore) {
                    bestMoves.add(move)
                }
            } else {
                if (score < bestScore) {
                    bestScore = score
                    bestMoves.clear()
                    bestMoves.add(move)
                } else if (score == bestScore) {
                    bestMoves.add(move)
                }
            }
        }
        return bestMoves.random()
    }

    private fun minimax(state: CheckersState, depth: Int, alphaInit: Int, betaInit: Int): Int {
        if (depth <= 0 || state.outcome != MatchOutcome.ONGOING) {
            return evaluate(state)
        }
        val moves = legalMoves(state)
        if (moves.isEmpty()) return evaluate(state)

        var alpha = alphaInit
        var beta = betaInit
        val maximizing = state.turn == CheckersOwner.BLACK

        if (maximizing) {
            var best = Int.MIN_VALUE / 2
            for (move in moves) {
                val res = applyMove(state, move)
                val nextDepth = if (res.chainContinues) depth else depth - 1
                best = max(best, minimax(res.state, nextDepth, alpha, beta))
                alpha = max(alpha, best)
                if (beta <= alpha) break
            }
            return best
        } else {
            var best = Int.MAX_VALUE / 2
            for (move in moves) {
                val res = applyMove(state, move)
                val nextDepth = if (res.chainContinues) depth else depth - 1
                best = min(best, minimax(res.state, nextDepth, alpha, beta))
                beta = min(beta, best)
                if (beta <= alpha) break
            }
            return best
        }
    }

    private fun evaluate(state: CheckersState): Int {
        if (state.outcome == MatchOutcome.PLAYER_TWO_WIN) return 10000
        if (state.outcome == MatchOutcome.PLAYER_ONE_WIN) return -10000
        if (state.outcome == MatchOutcome.DRAW) return 0
        var score = 0
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val p = state.board[r][c] ?: continue
                val base = if (p.isKing) 175 else 100
                val centerBonus = if (r in 2..5 && c in 2..5) 12 else 0
                val edgeSafety = if (c == 0 || c == 7) 6 else 0
                val advance = if (!p.isKing) {
                    if (p.owner == CheckersOwner.BLACK) r * 4 else (7 - r) * 4
                } else 0
                val value = base + centerBonus + edgeSafety + advance
                score += if (p.owner == CheckersOwner.BLACK) value else -value
            }
        }
        return score
    }
}
