package com.example

import com.example.engine.*
import com.example.model.Difficulty
import com.example.model.MatchOutcome
import org.junit.Assert.*
import org.junit.Test

class BoardGameEnginesTest {

    @Test
    fun checkersOpeningAndAiMoveAreValid() {
        val state = CheckersEngine.initialState()
        assertEquals(12, state.redCount)
        assertEquals(12, state.blackCount)
        val moves = CheckersEngine.legalMoves(state)
        assertEquals(7, moves.size)

        val afterRed = CheckersEngine.applyMove(state, moves.first()).state
        assertEquals(CheckersOwner.BLACK, afterRed.turn)

        val aiMove = CheckersEngine.chooseBestMove(afterRed, Difficulty.CLUB)
        assertNotNull(aiMove)
        val afterBlack = CheckersEngine.applyMove(afterRed, aiMove!!).state
        assertEquals(CheckersOwner.RED, afterBlack.turn)
    }

    @Test
    fun reversiOpeningFlipsAndAiMove() {
        val state = ReversiEngine.initialState()
        assertEquals(2, state.darkCount)
        assertEquals(2, state.lightCount)
        val moves = ReversiEngine.legalMoves(state)
        assertEquals(4, moves.size)

        val step = ReversiEngine.applyMove(state, moves.first().pos)
        assertEquals(1, step.flippedCount)
        assertEquals(4, step.state.darkCount)
        assertEquals(1, step.state.lightCount)

        val aiPos = ReversiEngine.chooseBestMove(step.state, Difficulty.CLUB)
        assertNotNull(aiPos)
    }

    @Test
    fun fourInARowDetectsWinAndBlocksThreat() {
        var state = FourInARowEngine.initialState()
        // Crimson stacks 3 in column 0, Gold plays columns 1, 2
        state = FourInARowEngine.dropInColumn(state, 0) // Crimson
        state = FourInARowEngine.dropInColumn(state, 1) // Gold
        state = FourInARowEngine.dropInColumn(state, 0) // Crimson
        state = FourInARowEngine.dropInColumn(state, 2) // Gold
        state = FourInARowEngine.dropInColumn(state, 0) // Crimson (3 in a row vertically!)

        val aiBlock = FourInARowEngine.chooseBestColumn(state, Difficulty.CLUB)
        assertEquals(0, aiBlock)

        // If Gold doesn't block and Crimson drops 4th, Crimson wins
        state = FourInARowEngine.dropInColumn(state, 3) // Gold
        state = FourInARowEngine.dropInColumn(state, 0) // Crimson wins
        assertEquals(MatchOutcome.PLAYER_ONE_WIN, state.outcome)
        assertEquals(4, state.winningCells.size)
    }

    @Test
    fun backgammonRollMoveHitAndBearOff() {
        val initial = BackgammonEngine.initialState()
        assertEquals(15, initial.points.filter { it > 0 }.sum())
        assertEquals(15, initial.points.filter { it < 0 }.sumOf { -it })
        assertTrue(initial.needsRoll)

        val rolled = BackgammonEngine.rollDice(initial)
        assertFalse(rolled.needsRoll)
        assertEquals(2, rolled.rolledDice.size)
        val moves = BackgammonEngine.legalMoves(rolled)
        assertTrue(moves.isNotEmpty())
        val aiPick = BackgammonEngine.chooseBestMove(rolled, Difficulty.CLUB)
        assertNotNull(aiPick)

        // Test hitting an opponent blot and mandatory bar re-entry
        val hitPts = MutableList(24) { 0 }
        hitPts[10] = 1   // White checker
        hitPts[7] = -1   // Crimson blot 3 away
        val hitState = BackgammonState(
            points = hitPts,
            turn = BackgammonColor.WHITE,
            rolledDice = listOf(3, 2),
            remainingDice = listOf(3, 2),
            rollCounter = 1
        )
        val hitMove = BackgammonEngine.legalMoves(hitState).first { it.fromPoint == 10 && it.toPoint == 7 }
        assertTrue(hitMove.isHit)
        val afterHit = BackgammonEngine.applyMove(hitState, hitMove)
        assertTrue(afterHit.hitBlot)
        assertEquals(1, afterHit.state.crimsonBar)

        // Test Crimson mandatory bar re-entry
        val barState = BackgammonState(
            points = MutableList(24) { 0 },
            crimsonBar = 1,
            turn = BackgammonColor.CRIMSON,
            rolledDice = listOf(4, 2),
            remainingDice = listOf(4, 2),
            rollCounter = 2
        )
        val barMoves = BackgammonEngine.legalMoves(barState)
        assertTrue(barMoves.all { it.fromPoint == BackgammonEngine.BAR_INDEX })

        // Test bearing off for victory
        val offPts = MutableList(24) { 0 }
        offPts[2] = 1 // Last White checker on point 3 (index 2)
        val bearOffState = BackgammonState(
            points = offPts,
            whiteBorneOff = 14,
            turn = BackgammonColor.WHITE,
            rolledDice = listOf(5, 3),
            remainingDice = listOf(5, 3),
            rollCounter = 3
        )
        val bearOffMove = BackgammonEngine.legalMoves(bearOffState)
            .first { it.toPoint == BackgammonEngine.BEAR_OFF_INDEX }
        val won = BackgammonEngine.applyMove(bearOffState, bearOffMove)
        assertTrue(won.borneOff)
        assertEquals(15, won.state.whiteBorneOff)
        assertEquals(MatchOutcome.PLAYER_ONE_WIN, won.state.outcome)
    }

    @Test
    fun yahtzeeScoringBonusesAndAiDecision() {
        assertEquals(50, YahtzeeEngine.scoreForCategory(listOf(6, 6, 6, 6, 6), YahtzeeCategory.YAHTZEE))
        assertEquals(40, YahtzeeEngine.scoreForCategory(listOf(2, 3, 4, 5, 6), YahtzeeCategory.LARGE_STRAIGHT))
        assertEquals(30, YahtzeeEngine.scoreForCategory(listOf(1, 2, 3, 4, 6), YahtzeeCategory.SMALL_STRAIGHT))
        assertEquals(25, YahtzeeEngine.scoreForCategory(listOf(3, 3, 5, 5, 5), YahtzeeCategory.FULL_HOUSE))

        // Upper bonus threshold (63+ -> +35)
        val upperFull = YahtzeeScorecard(
            scores = mapOf(
                YahtzeeCategory.ONES to 3,
                YahtzeeCategory.TWOS to 6,
                YahtzeeCategory.THREES to 9,
                YahtzeeCategory.FOURS to 12,
                YahtzeeCategory.FIVES to 15,
                YahtzeeCategory.SIXES to 18
            )
        )
        assertEquals(63, upperFull.upperSubtotal)
        assertEquals(35, upperFull.upperBonus)

        // Roll -> Hold -> Score flow + AI pick
        var state = YahtzeeEngine.initialState()
        state = YahtzeeEngine.rollDice(state)
        assertEquals(1, state.rollsUsed)
        state = YahtzeeEngine.toggleHold(state, 0)
        assertTrue(state.held[0])
        val chosen = YahtzeeEngine.chooseBestCategory(state.dice, state.p1Card, Difficulty.CLUB)
        val scored = YahtzeeEngine.selectCategory(state, chosen)
        assertEquals(YahtzeePlayer.TWO, scored.state.turn)
        assertEquals(0, scored.state.rollsUsed)
        assertTrue(chosen in scored.state.p1Card.scores)
    }

    @Test
    fun chessScholarsMateAndAiMove() {
        var state = ChessEngine.initialState()
        assertEquals(20, ChessEngine.legalMoves(state).size)

        fun play(fr: Int, fc: Int, tr: Int, tc: Int) {
            val move = ChessEngine.legalMovesFrom(state, GridPos(fr, fc))
                .first { it.to == GridPos(tr, tc) }
            state = ChessEngine.applyMove(state, move).state
        }

        // 1. e4 e5 2. Qh5 Nc6 3. Bc4 Nf6 4. Qxf7#
        play(6, 4, 4, 4) // e4
        play(1, 4, 3, 4) // e5
        play(7, 3, 3, 7) // Qh5
        play(0, 1, 2, 2) // Nc6
        play(7, 5, 4, 2) // Bc4
        play(0, 6, 2, 5) // Nf6
        play(3, 7, 1, 5) // Qxf7#

        assertEquals(MatchOutcome.PLAYER_ONE_WIN, state.outcome)
        assertEquals(ChessColor.BLACK, state.inCheckColor)

        val openingAfterE4 = ChessEngine.applyMove(
            ChessEngine.initialState(),
            ChessEngine.legalMovesFrom(ChessEngine.initialState(), GridPos(6, 4)).first { it.to == GridPos(4, 4) }
        ).state
        val aiReply = ChessEngine.chooseBestMove(openingAfterE4, Difficulty.CLUB)
        assertNotNull(aiReply)
    }

    @Test
    fun backgammonMustUseBothDiceWhenPossible() {
        // Ivory on 12, 14, 18 vs. Crimson blocks on 8, 9, 11, 20; roll 3-6.
        // 18->12 with the 6 would leave the 3 unplayable, but 18->15 then 12->6 uses both.
        val pts = MutableList(24) { 0 }
        pts[12] = 1; pts[14] = 1; pts[18] = 1
        pts[8] = -2; pts[9] = -2; pts[11] = -2; pts[20] = -2
        val state = BackgammonState(
            points = pts, whiteBorneOff = 12, crimsonBorneOff = 7,
            rolledDice = listOf(3, 6), remainingDice = listOf(3, 6)
        )
        val legal = BackgammonEngine.legalMoves(state)
        assertFalse(legal.any { it.fromPoint == 18 && it.toPoint == 12 })
        assertTrue(legal.any { it.fromPoint == 18 && it.toPoint == 15 })
        // Every allowed first move leaves the other die playable.
        legal.forEach { assertFalse(BackgammonEngine.applyMove(state, it).turnEnded) }
    }

    @Test
    fun backgammonMustPlayLargerDieWhenOnlyOneFits() {
        // Single Ivory checker on 10; roll 2-5. 10->8 and 10->5 are open, but whichever die
        // goes first, the second lands on a block. Only one die can be used, so it must be the 5.
        val pts = MutableList(24) { 0 }
        pts[10] = 1
        pts[3] = -2 // blocks 8->3 and 5->3
        val state = BackgammonState(
            points = pts, whiteBorneOff = 14, crimsonBorneOff = 13,
            rolledDice = listOf(2, 5), remainingDice = listOf(2, 5)
        )
        val legal = BackgammonEngine.legalMoves(state)
        assertTrue(legal.isNotEmpty())
        assertTrue(legal.all { it.dieUsed == 5 })
    }

    @Test
    fun chessThreefoldRepetitionIsADraw() {
        var state = ChessEngine.initialState()
        fun play(fr: Int, fc: Int, tr: Int, tc: Int) {
            val move = ChessEngine.legalMovesFrom(state, GridPos(fr, fc)).first { it.to == GridPos(tr, tc) }
            state = ChessEngine.applyMove(state, move).state
        }
        repeat(2) {
            play(7, 6, 5, 5); play(0, 6, 2, 5) // Nf3 Nf6
            play(5, 5, 7, 6); play(2, 5, 0, 6) // Ng1 Ng8
        }
        assertEquals(MatchOutcome.DRAW, state.outcome)
        assertTrue(state.statusNote.contains("repetition"))
    }

    @Test
    fun chessFiftyMoveRuleIsADraw() {
        val board = List(8) { MutableList<ChessPiece?>(8) { null } }
        board[7][1] = ChessPiece(ChessColor.WHITE, ChessPieceType.KING)
        board[7][7] = ChessPiece(ChessColor.WHITE, ChessPieceType.ROOK)
        board[0][6] = ChessPiece(ChessColor.BLACK, ChessPieceType.KING)
        board[0][0] = ChessPiece(ChessColor.BLACK, ChessPieceType.ROOK)
        val state = ChessState(board = board, castling = CastlingRights(false, false, false, false), halfmoveClock = 99)
        val quiet = ChessEngine.legalMoves(state).first { it.capturedType == null }
        assertEquals(MatchOutcome.DRAW, ChessEngine.applyMove(state, quiet).state.outcome)
    }

    @Test
    fun checkersKingShufflingEventuallyDraws() {
        val board = List(8) { MutableList<CheckerPiece?>(8) { null } }
        board[7][0] = CheckerPiece(CheckersOwner.RED, isKing = true)
        board[0][7] = CheckerPiece(CheckersOwner.BLACK, isKing = true)
        var state = CheckersState(board = board)
        var plies = 0
        // Both kings step back and forth in their own corners; nothing is ever captured.
        val redHops = listOf(GridPos(7, 0) to GridPos(6, 1), GridPos(6, 1) to GridPos(7, 0))
        val blackHops = listOf(GridPos(0, 7) to GridPos(1, 6), GridPos(1, 6) to GridPos(0, 7))
        while (state.outcome == MatchOutcome.ONGOING && plies < 500) {
            val hop = (if (state.turn == CheckersOwner.RED) redHops else blackHops)[(plies / 2) % 2]
            state = CheckersEngine.applyMove(state, CheckersMove(hop.first, hop.second)).state
            plies++
        }
        assertEquals(MatchOutcome.DRAW, state.outcome)
        assertEquals(CheckersEngine.QUIET_DRAW_PLIES, plies)
    }

    @Test
    fun yahtzeeJokerScoresStraightsAndFullHouse() {
        val card = YahtzeeScorecard(scores = mapOf(YahtzeeCategory.YAHTZEE to 50, YahtzeeCategory.FOURS to 12))
        val dice = listOf(4, 4, 4, 4, 4)
        assertEquals(40, YahtzeeEngine.scoreForCategory(dice, YahtzeeCategory.LARGE_STRAIGHT, card))
        assertEquals(30, YahtzeeEngine.scoreForCategory(dice, YahtzeeCategory.SMALL_STRAIGHT, card))
        assertEquals(25, YahtzeeEngine.scoreForCategory(dice, YahtzeeCategory.FULL_HOUSE, card))
        // Matching upper box still open: no Joker.
        val openUpper = YahtzeeScorecard(scores = mapOf(YahtzeeCategory.YAHTZEE to 50))
        assertEquals(0, YahtzeeEngine.scoreForCategory(dice, YahtzeeCategory.LARGE_STRAIGHT, openUpper))
    }

    @Test
    fun chessStalemateEndsTheGameAsADraw() {
        // White: Kf7, Qg5. Black: Kh8. Qg5-g6 leaves Black not in check with no legal moves.
        val board = List(8) { MutableList<ChessPiece?>(8) { null } }
        board[1][5] = ChessPiece(ChessColor.WHITE, ChessPieceType.KING)
        board[3][6] = ChessPiece(ChessColor.WHITE, ChessPieceType.QUEEN)
        board[0][7] = ChessPiece(ChessColor.BLACK, ChessPieceType.KING)
        val state = ChessState(board = board, castling = CastlingRights(false, false, false, false))
        val move = ChessEngine.legalMovesFrom(state, GridPos(3, 6)).first { it.to == GridPos(2, 6) }
        val after = ChessEngine.applyMove(state, move).state
        assertEquals(MatchOutcome.DRAW, after.outcome)
        assertTrue(after.statusNote.contains("Stalemate"))
    }

    @Test
    fun chessDrawOfferOnlyWithABareKing() {
        assertFalse(ChessEngine.canOfferDraw(ChessEngine.initialState()))
        val board = List(8) { MutableList<ChessPiece?>(8) { null } }
        board[7][4] = ChessPiece(ChessColor.WHITE, ChessPieceType.KING)
        board[6][0] = ChessPiece(ChessColor.WHITE, ChessPieceType.PAWN)
        board[0][4] = ChessPiece(ChessColor.BLACK, ChessPieceType.KING)
        board[0][0] = ChessPiece(ChessColor.BLACK, ChessPieceType.ROOK)
        val bothArmed = ChessState(board = board, castling = CastlingRights(false, false, false, false))
        assertFalse(ChessEngine.canOfferDraw(bothArmed))

        val whiteBare = bothArmed.copy(board = bothArmed.board.map { it.toMutableList() }.also { it[6][0] = null })
        assertTrue(ChessEngine.canOfferDraw(whiteBare))
        // Black still has a rook: Novice agrees, Club and Master play on.
        assertTrue(ChessEngine.rivalAcceptsDraw(whiteBare, ChessColor.BLACK, Difficulty.NOVICE))
        assertFalse(ChessEngine.rivalAcceptsDraw(whiteBare, ChessColor.BLACK, Difficulty.CLUB))
        assertFalse(ChessEngine.rivalAcceptsDraw(whiteBare, ChessColor.BLACK, Difficulty.MASTER))
        // A rival with only its king always agrees.
        val blackBare = bothArmed.copy(board = bothArmed.board.map { it.toMutableList() }.also { it[0][0] = null })
        assertTrue(ChessEngine.rivalAcceptsDraw(blackBare, ChessColor.BLACK, Difficulty.MASTER))
        assertEquals(MatchOutcome.DRAW, ChessEngine.agreeDraw(blackBare).outcome)
    }

    @Test
    fun checkersJumpsCanBeOptional() {
        // Red man on (5,2) can jump the Black man on (4,3); Red also has a quiet move elsewhere.
        val board = List(8) { MutableList<CheckerPiece?>(8) { null } }
        board[5][2] = CheckerPiece(CheckersOwner.RED)
        board[5][6] = CheckerPiece(CheckersOwner.RED)
        board[4][3] = CheckerPiece(CheckersOwner.BLACK)
        board[0][1] = CheckerPiece(CheckersOwner.BLACK)
        val forced = CheckersState(board = board)
        assertTrue(CheckersEngine.legalMoves(forced).all { it.captured != null })

        val optional = forced.copy(forcedJumps = false)
        val moves = CheckersEngine.legalMoves(optional)
        assertTrue(moves.any { it.captured != null })
        assertTrue(moves.any { it.captured == null && it.from == GridPos(5, 6) })
        assertTrue(moves.any { it.captured == null && it.from == GridPos(5, 2) })
        assertNotNull(CheckersEngine.chooseBestMove(optional, Difficulty.MASTER))
    }
}
