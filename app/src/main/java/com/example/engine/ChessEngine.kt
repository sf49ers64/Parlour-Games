package com.example.engine

import com.example.model.Difficulty
import com.example.model.MatchOutcome
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class ChessColor { WHITE, BLACK }

enum class ChessPieceType(val materialValue: Int, val symbolWhite: String, val symbolBlack: String) {
    PAWN(100, "♙", "♟"),
    KNIGHT(320, "♘", "♞"),
    BISHOP(330, "♗", "♝"),
    ROOK(500, "♖", "♜"),
    QUEEN(900, "♕", "♛"),
    KING(20000, "♔", "♚")
}

data class ChessPiece(
    val color: ChessColor,
    val type: ChessPieceType
)

data class CastlingRights(
    val whiteKingSide: Boolean = true,
    val whiteQueenSide: Boolean = true,
    val blackKingSide: Boolean = true,
    val blackQueenSide: Boolean = true
)

data class ChessMove(
    val from: GridPos,
    val to: GridPos,
    val promotion: ChessPieceType? = null,
    val isEnPassant: Boolean = false,
    val isCastleKingSide: Boolean = false,
    val isCastleQueenSide: Boolean = false,
    val capturedType: ChessPieceType? = null
)

data class ChessState(
    val board: List<List<ChessPiece?>>,
    val turn: ChessColor = ChessColor.WHITE,
    val selected: GridPos? = null,
    val castling: CastlingRights = CastlingRights(),
    val enPassantTarget: GridPos? = null,
    val lastMove: ChessMove? = null,
    val hintMove: ChessMove? = null,
    val capturedByWhite: List<ChessPieceType> = emptyList(),
    val capturedByBlack: List<ChessPieceType> = emptyList(),
    val inCheckColor: ChessColor? = null,
    val pendingPromotion: Pair<GridPos, GridPos>? = null,
    val outcome: MatchOutcome = MatchOutcome.ONGOING,
    val statusNote: String = "White opens the royal game",
    /** Plies since the last capture or pawn move (fifty-move rule = 100 plies). */
    val halfmoveClock: Int = 0,
    /** Position keys seen so far, for threefold repetition. */
    val positionHistory: List<String> = emptyList()
)

data class ChessStepResult(
    val state: ChessState,
    val captured: Boolean = false,
    val gaveCheck: Boolean = false,
    val castled: Boolean = false,
    val promoted: Boolean = false
)

object ChessEngine {

    fun initialState(): ChessState {
        val backRank = listOf(
            ChessPieceType.ROOK, ChessPieceType.KNIGHT, ChessPieceType.BISHOP, ChessPieceType.QUEEN,
            ChessPieceType.KING, ChessPieceType.BISHOP, ChessPieceType.KNIGHT, ChessPieceType.ROOK
        )
        val board = List(8) { r ->
            List(8) { c ->
                when (r) {
                    0 -> ChessPiece(ChessColor.BLACK, backRank[c])
                    1 -> ChessPiece(ChessColor.BLACK, ChessPieceType.PAWN)
                    6 -> ChessPiece(ChessColor.WHITE, ChessPieceType.PAWN)
                    7 -> ChessPiece(ChessColor.WHITE, backRank[c])
                    else -> null
                }
            }
        }
        val start = ChessState(board = board)
        return start.copy(positionHistory = listOf(positionKey(start)))
    }

    /** Board + side to move + castling + en passant square: what counts as "the same position". */
    private fun positionKey(state: ChessState): String {
        val sb = StringBuilder(80)
        for (row in state.board) for (p in row) {
            sb.append(if (p == null) '.' else if (p.color == ChessColor.WHITE) p.type.symbolWhite else p.type.symbolBlack)
        }
        sb.append(if (state.turn == ChessColor.WHITE) 'w' else 'b')
        val c = state.castling
        sb.append(if (c.whiteKingSide) 'K' else '-').append(if (c.whiteQueenSide) 'Q' else '-')
            .append(if (c.blackKingSide) 'k' else '-').append(if (c.blackQueenSide) 'q' else '-')
        state.enPassantTarget?.let { sb.append(it.row).append(it.col) }
        return sb.toString()
    }

    fun legalMoves(state: ChessState): List<ChessMove> {
        if (state.outcome != MatchOutcome.ONGOING) return emptyList()
        val pseudo = mutableListOf<ChessMove>()
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val p = state.board[r][c]
                if (p != null && p.color == state.turn) {
                    pseudo.addAll(pseudoMovesFor(state, GridPos(r, c), p))
                }
            }
        }
        return pseudo.filter { move ->
            val afterBoard = applyMoveToBoardOnly(state.board, move, state.turn)
            !isKingAttacked(afterBoard, state.turn)
        }
    }

    fun legalMovesFrom(state: ChessState, from: GridPos): List<ChessMove> {
        val p = state.board[from.row][from.col] ?: return emptyList()
        if (p.color != state.turn || state.outcome != MatchOutcome.ONGOING) return emptyList()
        return pseudoMovesFor(state, from, p).filter { move ->
            val afterBoard = applyMoveToBoardOnly(state.board, move, state.turn)
            !isKingAttacked(afterBoard, state.turn)
        }
    }

    private fun pseudoMovesFor(state: ChessState, pos: GridPos, piece: ChessPiece): List<ChessMove> {
        val moves = mutableListOf<ChessMove>()
        val b = state.board
        val opp = if (piece.color == ChessColor.WHITE) ChessColor.BLACK else ChessColor.WHITE

        when (piece.type) {
            ChessPieceType.PAWN -> {
                val dir = if (piece.color == ChessColor.WHITE) -1 else 1
                val startRow = if (piece.color == ChessColor.WHITE) 6 else 1
                val promoRow = if (piece.color == ChessColor.WHITE) 0 else 7
                val oneR = pos.row + dir
                if (oneR in 0..7 && b[oneR][pos.col] == null) {
                    addPawnMove(moves, pos, GridPos(oneR, pos.col), promoRow, null)
                    val twoR = pos.row + dir * 2
                    if (pos.row == startRow && b[twoR][pos.col] == null) {
                        moves.add(ChessMove(pos, GridPos(twoR, pos.col)))
                    }
                }
                for (dc in listOf(-1, 1)) {
                    val nc = pos.col + dc
                    if (oneR in 0..7 && nc in 0..7) {
                        val target = b[oneR][nc]
                        if (target != null && target.color == opp) {
                            addPawnMove(moves, pos, GridPos(oneR, nc), promoRow, target.type)
                        } else if (state.enPassantTarget == GridPos(oneR, nc)) {
                            moves.add(
                                ChessMove(
                                    from = pos,
                                    to = GridPos(oneR, nc),
                                    isEnPassant = true,
                                    capturedType = ChessPieceType.PAWN
                                )
                            )
                        }
                    }
                }
            }
            ChessPieceType.KNIGHT -> {
                val deltas = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
                for ((dr, dc) in deltas) {
                    val nr = pos.row + dr
                    val nc = pos.col + dc
                    if (nr in 0..7 && nc in 0..7) {
                        val t = b[nr][nc]
                        if (t == null || t.color == opp) {
                            moves.add(ChessMove(pos, GridPos(nr, nc), capturedType = t?.type))
                        }
                    }
                }
            }
            ChessPieceType.BISHOP -> addSlidingMoves(moves, b, pos, opp, listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1))
            ChessPieceType.ROOK -> addSlidingMoves(moves, b, pos, opp, listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1))
            ChessPieceType.QUEEN -> addSlidingMoves(
                moves, b, pos, opp,
                listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1)
            )
            ChessPieceType.KING -> {
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val nr = pos.row + dr
                        val nc = pos.col + dc
                        if (nr in 0..7 && nc in 0..7) {
                            val t = b[nr][nc]
                            if (t == null || t.color == opp) {
                                moves.add(ChessMove(pos, GridPos(nr, nc), capturedType = t?.type))
                            }
                        }
                    }
                }
                // Castling
                val homeRow = if (piece.color == ChessColor.WHITE) 7 else 0
                if (pos == GridPos(homeRow, 4) && !isSquareAttacked(b, GridPos(homeRow, 4), opp)) {
                    val canKing = if (piece.color == ChessColor.WHITE) state.castling.whiteKingSide else state.castling.blackKingSide
                    val canQueen = if (piece.color == ChessColor.WHITE) state.castling.whiteQueenSide else state.castling.blackQueenSide
                    if (canKing &&
                        b[homeRow][5] == null && b[homeRow][6] == null &&
                        b[homeRow][7] == ChessPiece(piece.color, ChessPieceType.ROOK) &&
                        !isSquareAttacked(b, GridPos(homeRow, 5), opp) &&
                        !isSquareAttacked(b, GridPos(homeRow, 6), opp)
                    ) {
                        moves.add(ChessMove(pos, GridPos(homeRow, 6), isCastleKingSide = true))
                    }
                    if (canQueen &&
                        b[homeRow][1] == null && b[homeRow][2] == null && b[homeRow][3] == null &&
                        b[homeRow][0] == ChessPiece(piece.color, ChessPieceType.ROOK) &&
                        !isSquareAttacked(b, GridPos(homeRow, 3), opp) &&
                        !isSquareAttacked(b, GridPos(homeRow, 2), opp)
                    ) {
                        moves.add(ChessMove(pos, GridPos(homeRow, 2), isCastleQueenSide = true))
                    }
                }
            }
        }
        return moves
    }

    private fun addPawnMove(
        moves: MutableList<ChessMove>,
        from: GridPos,
        to: GridPos,
        promoRow: Int,
        captured: ChessPieceType?
    ) {
        if (to.row == promoRow) {
            for (promo in listOf(ChessPieceType.QUEEN, ChessPieceType.ROOK, ChessPieceType.BISHOP, ChessPieceType.KNIGHT)) {
                moves.add(ChessMove(from, to, promotion = promo, capturedType = captured))
            }
        } else {
            moves.add(ChessMove(from, to, capturedType = captured))
        }
    }

    private fun addSlidingMoves(
        moves: MutableList<ChessMove>,
        board: List<List<ChessPiece?>>,
        pos: GridPos,
        opp: ChessColor,
        dirs: List<Pair<Int, Int>>
    ) {
        for ((dr, dc) in dirs) {
            var r = pos.row + dr
            var c = pos.col + dc
            while (r in 0..7 && c in 0..7) {
                val target = board[r][c]
                if (target == null) {
                    moves.add(ChessMove(pos, GridPos(r, c)))
                } else {
                    if (target.color == opp) {
                        moves.add(ChessMove(pos, GridPos(r, c), capturedType = target.type))
                    }
                    break
                }
                r += dr
                c += dc
            }
        }
    }

    private fun applyMoveToBoardOnly(
        board: List<List<ChessPiece?>>,
        move: ChessMove,
        turn: ChessColor
    ): List<List<ChessPiece?>> {
        val next = board.map { it.toMutableList() }
        val moving = next[move.from.row][move.from.col] ?: return next
        next[move.from.row][move.from.col] = null

        if (move.isEnPassant) {
            val capturedRow = if (turn == ChessColor.WHITE) move.to.row + 1 else move.to.row - 1
            next[capturedRow][move.to.col] = null
        }

        val finalPiece = if (move.promotion != null) moving.copy(type = move.promotion) else moving
        next[move.to.row][move.to.col] = finalPiece

        if (move.isCastleKingSide) {
            val row = move.from.row
            next[row][5] = next[row][7]
            next[row][7] = null
        } else if (move.isCastleQueenSide) {
            val row = move.from.row
            next[row][3] = next[row][0]
            next[row][0] = null
        }
        return next
    }

    fun applyMove(state: ChessState, move: ChessMove): ChessStepResult {
        val moving = state.board[move.from.row][move.from.col] ?: return ChessStepResult(state)
        val nextBoard = applyMoveToBoardOnly(state.board, move, state.turn)

        val nextCastling = state.castling.copy(
            whiteKingSide = state.castling.whiteKingSide &&
                move.from != GridPos(7, 4) && move.from != GridPos(7, 7) && move.to != GridPos(7, 7),
            whiteQueenSide = state.castling.whiteQueenSide &&
                move.from != GridPos(7, 4) && move.from != GridPos(7, 0) && move.to != GridPos(7, 0),
            blackKingSide = state.castling.blackKingSide &&
                move.from != GridPos(0, 4) && move.from != GridPos(0, 7) && move.to != GridPos(0, 7),
            blackQueenSide = state.castling.blackQueenSide &&
                move.from != GridPos(0, 4) && move.from != GridPos(0, 0) && move.to != GridPos(0, 0)
        )

        val nextEnPassant = if (moving.type == ChessPieceType.PAWN && abs(move.to.row - move.from.row) == 2) {
            GridPos((move.from.row + move.to.row) / 2, move.from.col)
        } else null

        val capByWhite = if (state.turn == ChessColor.WHITE && move.capturedType != null) {
            state.capturedByWhite + move.capturedType
        } else state.capturedByWhite

        val capByBlack = if (state.turn == ChessColor.BLACK && move.capturedType != null) {
            state.capturedByBlack + move.capturedType
        } else state.capturedByBlack

        val nextTurn = if (state.turn == ChessColor.WHITE) ChessColor.BLACK else ChessColor.WHITE
        val oppInCheck = isKingAttacked(nextBoard, nextTurn)

        val candidate = state.copy(
            board = nextBoard,
            turn = nextTurn,
            selected = null,
            castling = nextCastling,
            enPassantTarget = nextEnPassant,
            lastMove = move,
            hintMove = null,
            capturedByWhite = capByWhite,
            capturedByBlack = capByBlack,
            inCheckColor = if (oppInCheck) nextTurn else null,
            pendingPromotion = null
        )

        val resetsClock = moving.type == ChessPieceType.PAWN || move.capturedType != null
        val nextClock = if (resetsClock) 0 else state.halfmoveClock + 1
        val key = positionKey(candidate)
        // A capture or pawn move makes earlier positions unrepeatable, so the history can restart.
        val nextHistory = if (resetsClock) listOf(key) else state.positionHistory + key
        val repetitions = nextHistory.count { it == key }

        val oppMoves = legalMoves(candidate)
        val outcome = when {
            oppMoves.isEmpty() && oppInCheck -> {
                if (state.turn == ChessColor.WHITE) MatchOutcome.PLAYER_ONE_WIN else MatchOutcome.PLAYER_TWO_WIN
            }
            oppMoves.isEmpty() && !oppInCheck -> MatchOutcome.DRAW
            isInsufficientMaterial(nextBoard) -> MatchOutcome.DRAW
            repetitions >= 3 -> MatchOutcome.DRAW
            nextClock >= 100 -> MatchOutcome.DRAW
            else -> MatchOutcome.ONGOING
        }

        val note = when (outcome) {
            MatchOutcome.PLAYER_ONE_WIN -> "Checkmate! White wins the royal match!"
            MatchOutcome.PLAYER_TWO_WIN -> "Checkmate! Black claims the crown!"
            MatchOutcome.DRAW -> when {
                oppMoves.isEmpty() -> "Stalemate — Drawn match!"
                isInsufficientMaterial(nextBoard) -> "Draw by insufficient material!"
                repetitions >= 3 -> "Draw by threefold repetition!"
                else -> "Draw by the fifty-move rule!"
            }
            MatchOutcome.ONGOING -> when {
                oppInCheck -> "Check! Protect the ${if (nextTurn == ChessColor.WHITE) "White" else "Black"} King"
                move.isCastleKingSide || move.isCastleQueenSide -> "Castled safely!"
                move.promotion != null -> "Pawn promoted to ${move.promotion.name.lowercase().replaceFirstChar { it.uppercase() }}!"
                move.capturedType != null -> "Captured ${move.capturedType.name.lowercase().replaceFirstChar { it.uppercase() }}"
                else -> if (nextTurn == ChessColor.WHITE) "White to move" else "Black to move"
            }
        }

        return ChessStepResult(
            state = candidate.copy(
                outcome = outcome,
                statusNote = note,
                halfmoveClock = nextClock,
                positionHistory = nextHistory
            ),
            captured = move.capturedType != null,
            gaveCheck = oppInCheck,
            castled = move.isCastleKingSide || move.isCastleQueenSide,
            promoted = move.promotion != null
        )
    }

    private fun isKingAttacked(board: List<List<ChessPiece?>>, kingColor: ChessColor): Boolean {
        var kingPos: GridPos? = null
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val p = board[r][c]
                if (p != null && p.color == kingColor && p.type == ChessPieceType.KING) {
                    kingPos = GridPos(r, c)
                    break
                }
            }
        }
        val kp = kingPos ?: return true
        val attacker = if (kingColor == ChessColor.WHITE) ChessColor.BLACK else ChessColor.WHITE
        return isSquareAttacked(board, kp, attacker)
    }

    private fun isSquareAttacked(
        board: List<List<ChessPiece?>>,
        sq: GridPos,
        byColor: ChessColor
    ): Boolean {
        // Pawn attacks
        val pawnSourceRow = if (byColor == ChessColor.WHITE) sq.row + 1 else sq.row - 1
        if (pawnSourceRow in 0..7) {
            for (dc in listOf(-1, 1)) {
                val c = sq.col + dc
                if (c in 0..7) {
                    val p = board[pawnSourceRow][c]
                    if (p != null && p.color == byColor && p.type == ChessPieceType.PAWN) return true
                }
            }
        }
        // Knight attacks
        val knightDeltas = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
        for ((dr, dc) in knightDeltas) {
            val r = sq.row + dr
            val c = sq.col + dc
            if (r in 0..7 && c in 0..7) {
                val p = board[r][c]
                if (p != null && p.color == byColor && p.type == ChessPieceType.KNIGHT) return true
            }
        }
        // King attacks
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val r = sq.row + dr
                val c = sq.col + dc
                if (r in 0..7 && c in 0..7) {
                    val p = board[r][c]
                    if (p != null && p.color == byColor && p.type == ChessPieceType.KING) return true
                }
            }
        }
        // Diagonal sliders (Bishop / Queen)
        for ((dr, dc) in listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)) {
            var r = sq.row + dr
            var c = sq.col + dc
            while (r in 0..7 && c in 0..7) {
                val p = board[r][c]
                if (p != null) {
                    if (p.color == byColor && (p.type == ChessPieceType.BISHOP || p.type == ChessPieceType.QUEEN)) return true
                    break
                }
                r += dr
                c += dc
            }
        }
        // Orthogonal sliders (Rook / Queen)
        for ((dr, dc) in listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)) {
            var r = sq.row + dr
            var c = sq.col + dc
            while (r in 0..7 && c in 0..7) {
                val p = board[r][c]
                if (p != null) {
                    if (p.color == byColor && (p.type == ChessPieceType.ROOK || p.type == ChessPieceType.QUEEN)) return true
                    break
                }
                r += dr
                c += dc
            }
        }
        return false
    }

    private fun isInsufficientMaterial(board: List<List<ChessPiece?>>): Boolean {
        val nonKings = mutableListOf<ChessPieceType>()
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val p = board[r][c]
                if (p != null && p.type != ChessPieceType.KING) {
                    nonKings.add(p.type)
                }
            }
        }
        return nonKings.isEmpty() ||
            (nonKings.size == 1 && (nonKings[0] == ChessPieceType.BISHOP || nonKings[0] == ChessPieceType.KNIGHT))
    }

    /** Pieces other than the king that [color] still has on the board. */
    fun nonKingPieces(state: ChessState, color: ChessColor): List<ChessPieceType> =
        state.board.flatten().filterNotNull()
            .filter { it.color == color && it.type != ChessPieceType.KING }
            .map { it.type }

    /** A draw may be offered once either side is down to a bare king. */
    fun canOfferDraw(state: ChessState): Boolean =
        state.outcome == MatchOutcome.ONGOING &&
            (nonKingPieces(state, ChessColor.WHITE).isEmpty() || nonKingPieces(state, ChessColor.BLACK).isEmpty())

    /**
     * Whether a computer rival playing [rivalColor] agrees to a draw. A rival with only its king
     * always agrees. Otherwise it depends on how easily it could still win: Novice takes the draw,
     * Club takes it unless it has a queen or rook to mate with, Master plays on.
     */
    fun rivalAcceptsDraw(state: ChessState, rivalColor: ChessColor, difficulty: Difficulty): Boolean {
        val mine = nonKingPieces(state, rivalColor)
        if (mine.isEmpty()) return true
        return when (difficulty) {
            Difficulty.NOVICE -> true
            Difficulty.CLUB -> mine.none { it == ChessPieceType.QUEEN || it == ChessPieceType.ROOK }
            Difficulty.MASTER -> false
        }
    }

    /** Ends the game as an agreed draw. */
    fun agreeDraw(state: ChessState): ChessState = state.copy(
        outcome = MatchOutcome.DRAW,
        statusNote = "Draw agreed — the kings shake hands",
        selected = null,
        hintMove = null,
        pendingPromotion = null
    )

    fun chooseBestMove(state: ChessState, difficulty: Difficulty): ChessMove? {
        val moves = legalMoves(state)
        if (moves.isEmpty()) return null
        if (moves.size == 1) return moves.first()

        if (difficulty == Difficulty.NOVICE && Random.nextFloat() < 0.35f) {
            val captures = moves.filter { it.capturedType != null }
            return if (captures.isNotEmpty() && Random.nextBoolean()) captures.random() else moves.random()
        }

        val depth = when (difficulty) {
            Difficulty.NOVICE -> 1
            Difficulty.CLUB -> 2
            Difficulty.MASTER -> 3
        }

        // Order captures and promotions first for faster alpha-beta pruning
        val ordered = moves.sortedByDescending { moveOrderScore(it) }
        val maximizing = state.turn == ChessColor.BLACK
        var bestScore = if (maximizing) Int.MIN_VALUE else Int.MAX_VALUE
        val bestMoves = mutableListOf<ChessMove>()

        for (move in ordered) {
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

    private fun moveOrderScore(move: ChessMove): Int {
        var score = 0
        if (move.capturedType != null) score += move.capturedType.materialValue * 2
        if (move.promotion != null) score += move.promotion.materialValue
        if (move.isCastleKingSide || move.isCastleQueenSide) score += 60
        return score
    }

    private fun minimax(state: ChessState, depth: Int, alphaInit: Int, betaInit: Int): Int {
        if (state.outcome == MatchOutcome.PLAYER_TWO_WIN) return 50000 + depth * 100
        if (state.outcome == MatchOutcome.PLAYER_ONE_WIN) return -50000 - depth * 100
        // A draw is worth 0, so a side that is ahead won't steer into stalemate or repetition.
        if (state.outcome == MatchOutcome.DRAW) return 0
        if (depth <= 0) return evaluate(state)

        val moves = legalMoves(state).sortedByDescending { moveOrderScore(it) }
        if (moves.isEmpty()) return evaluate(state)

        var alpha = alphaInit
        var beta = betaInit
        val maximizing = state.turn == ChessColor.BLACK

        if (maximizing) {
            var best = Int.MIN_VALUE / 2
            for (move in moves) {
                val next = applyMove(state, move).state
                best = max(best, minimax(next, depth - 1, alpha, beta))
                alpha = max(alpha, best)
                if (beta <= alpha) break
            }
            return best
        } else {
            var best = Int.MAX_VALUE / 2
            for (move in moves) {
                val next = applyMove(state, move).state
                best = min(best, minimax(next, depth - 1, alpha, beta))
                beta = min(beta, best)
                if (beta <= alpha) break
            }
            return best
        }
    }

    private fun evaluate(state: ChessState): Int {
        var score = 0
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val p = state.board[r][c] ?: continue
                val tableRow = if (p.color == ChessColor.BLACK) r else 7 - r
                val posBonus = pieceSquareBonus(p.type, tableRow, c)
                val value = p.type.materialValue + posBonus
                score += if (p.color == ChessColor.BLACK) value else -value
            }
        }
        return score
    }

    private fun pieceSquareBonus(type: ChessPieceType, r: Int, c: Int): Int {
        val centerDist = abs(3.5 - r) + abs(3.5 - c)
        return when (type) {
            ChessPieceType.PAWN -> (r * 8) + if (c in 2..5 && r in 2..5) 14 else 0
            ChessPieceType.KNIGHT -> ((4.5 - centerDist) * 14).toInt()
            ChessPieceType.BISHOP -> ((4.0 - centerDist) * 10).toInt()
            ChessPieceType.ROOK -> if (r == 6) 24 else if (c in 3..4) 8 else 0
            ChessPieceType.QUEEN -> ((3.5 - centerDist) * 6).toInt()
            ChessPieceType.KING -> if (r == 0 && (c <= 2 || c >= 6)) 28 else (-centerDist * 4).toInt()
        }
    }
}
