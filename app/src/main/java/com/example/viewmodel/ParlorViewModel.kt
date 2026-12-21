package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ParlorMusicScene
import com.example.audio.ParlorMusicTrack
import com.example.audio.ParlorSfx
import com.example.audio.ParlorSoundEngine
import com.example.data.ParlorPreferencesRepository
import com.example.data.ParlorSettings
import com.example.engine.*
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ParlorTab { PARLOR, RIVALS, RULEBOOK, TABLE }

sealed interface ActiveBoardState {
    val gameType: BoardGameType
    val outcome: MatchOutcome
    val statusNote: String

    data class Checkers(val data: CheckersState) : ActiveBoardState {
        override val gameType = BoardGameType.CHECKERS
        override val outcome = data.outcome
        override val statusNote = data.statusNote
    }

    data class Reversi(val data: ReversiState) : ActiveBoardState {
        override val gameType = BoardGameType.REVERSI
        override val outcome = data.outcome
        override val statusNote = data.statusNote
    }

    data class FourInARow(val data: FourInARowState) : ActiveBoardState {
        override val gameType = BoardGameType.FOUR_IN_A_ROW
        override val outcome = data.outcome
        override val statusNote = data.statusNote
    }

    data class Backgammon(val data: BackgammonState) : ActiveBoardState {
        override val gameType = BoardGameType.BACKGAMMON
        override val outcome = data.outcome
        override val statusNote = data.statusNote
    }

    data class Yahtzee(val data: YahtzeeState) : ActiveBoardState {
        override val gameType = BoardGameType.YAHTZEE
        override val outcome = data.outcome
        override val statusNote = data.statusNote
    }

    data class Chess(val data: ChessState) : ActiveBoardState {
        override val gameType = BoardGameType.CHESS
        override val outcome = data.outcome
        override val statusNote = data.statusNote
    }
}

data class ParlorUiState(
    val settings: ParlorSettings = ParlorSettings(),
    val selectedTab: ParlorTab = ParlorTab.PARLOR,
    val selectedRulebookGame: BoardGameType = BoardGameType.CHECKERS,
    val activeBoard: ActiveBoardState? = null,
    val undoStack: List<ActiveBoardState> = emptyList(),
    val isRivalThinking: Boolean = false,
    val isComputingHint: Boolean = false,
    val rivalBanter: String = "",
    val showRulebookSheet: Boolean = false,
    val showQuickSetupSheet: Boolean = false,
    val sessionTallies: Map<BoardGameType, SessionTally> = emptyMap(),
    val matchRecorded: Boolean = false,
    /** Pass & Play chess: the side to move has offered a draw and the other player must answer. */
    val pendingDrawOffer: Boolean = false
) {
    val totalTally: SessionTally
        get() = sessionTallies.values.fold(SessionTally()) { acc, t ->
            SessionTally(acc.wins + t.wins, acc.draws + t.draws, acc.losses + t.losses)
        }
}

class ParlorViewModel(application: Application) : AndroidViewModel(application) {
    private val preferencesRepository = ParlorPreferencesRepository(application.applicationContext)
    private val soundEngine = ParlorSoundEngine(application.applicationContext)

    private val _uiState = MutableStateFlow(ParlorUiState())
    val uiState: StateFlow<ParlorUiState> = _uiState.asStateFlow()

    private var aiJob: Job? = null
    private var hintJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesRepository.settingsFlow.collect { settings ->
                _uiState.update { state ->
                    // The forced-jump rule applies straight away to a Checkers game in progress.
                    val board = state.activeBoard
                    val updatedBoard = if (board is ActiveBoardState.Checkers &&
                        board.data.forcedJumps != settings.checkersForcedJumps
                    ) {
                        ActiveBoardState.Checkers(board.data.copy(forcedJumps = settings.checkersForcedJumps))
                    } else board
                    state.copy(settings = settings, activeBoard = updatedBoard)
                }
                soundEngine.updateSettings(
                    sfxEnabled = settings.sfxEnabled,
                    musicEnabled = settings.musicEnabled,
                    track = settings.musicTrack,
                    volume = settings.musicVolume
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.release()
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        soundEngine.onForegroundChanged(inForeground)
    }

    fun selectTab(tab: ParlorTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectRulebookGame(game: BoardGameType) {
        _uiState.update { it.copy(selectedRulebookGame = game) }
    }

    fun setDarkParlorMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDarkParlorMode(enabled) }
    }

    fun setTableFinish(finishId: String) {
        viewModelScope.launch { preferencesRepository.setTableFinish(finishId) }
    }

    fun setSelectedRival(rival: RivalId) {
        viewModelScope.launch { preferencesRepository.setSelectedRival(rival) }
    }


    fun setPlayMode(mode: PlayMode) {
        viewModelScope.launch { preferencesRepository.setPlayMode(mode) }
    }

    /** Switches mode and restarts, using the new mode right away instead of waiting for DataStore. */
    fun changePlayModeAndRestart(mode: PlayMode) {
        _uiState.update { it.copy(settings = it.settings.copy(playMode = mode)) }
        viewModelScope.launch { preferencesRepository.setPlayMode(mode) }
        restartActiveGame()
    }

    fun setCheckersForcedJumps(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setCheckersForcedJumps(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticsEnabled(enabled) }
    }

    fun setSfxEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSfxEnabled(enabled)
            if (enabled) soundEngine.playSfx(ParlorSfx.WOOD_PLACE)
        }
    }

    fun setMusicEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setMusicEnabled(enabled) }
    }

    fun setMusicTrack(track: ParlorMusicTrack) {
        viewModelScope.launch { preferencesRepository.setMusicTrack(track) }
    }

    fun setMusicVolume(volume: Float) {
        viewModelScope.launch { preferencesRepository.setMusicVolume(volume) }
    }

    /** Live volume while dragging: updates the player and UI only, no disk write per frame. */
    fun previewMusicVolume(volume: Float) {
        _uiState.update { it.copy(settings = it.settings.copy(musicVolume = volume)) }
        val s = _uiState.value.settings
        soundEngine.updateSettings(
            sfxEnabled = s.sfxEnabled,
            musicEnabled = s.musicEnabled,
            track = s.musicTrack,
            volume = volume
        )
    }

    /** Saves the volume once the slider is released. */
    fun commitMusicVolume() {
        setMusicVolume(_uiState.value.settings.musicVolume)
    }

    fun toggleAllAudioQuick() {
        val current = _uiState.value.settings
        val anyOn = current.musicEnabled || current.sfxEnabled
        viewModelScope.launch {
            preferencesRepository.setMusicEnabled(!anyOn)
            preferencesRepository.setSfxEnabled(!anyOn)
        }
    }

    fun setShowCoordinates(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowCoordinates(enabled) }
    }

    fun setShowBanter(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowBanter(enabled) }
    }

    fun toggleRulebookSheet(show: Boolean) {
        _uiState.update { it.copy(showRulebookSheet = show) }
    }

    fun toggleQuickSetupSheet(show: Boolean) {
        _uiState.update { it.copy(showQuickSetupSheet = show) }
    }

    fun startGame(game: BoardGameType) {
        aiJob?.cancel()
        hintJob?.cancel()
        val initial = createInitialBoard(game)
        val rival = _uiState.value.settings.selectedRivalId
        val banter = if (_uiState.value.settings.playMode == PlayMode.VS_RIVAL) {
            rival.greetings.random()
        } else {
            "Pass the device between Player 1 and Player 2!"
        }
        soundEngine.playSfx(ParlorSfx.WOOD_PLACE)
        soundEngine.setMusicScene(ParlorMusicScene.GAMEPLAY, forceNewRandom = true)
        _uiState.update {
            it.copy(
                activeBoard = initial,
                undoStack = emptyList(),
                isRivalThinking = false,
                isComputingHint = false,
                rivalBanter = banter,
                showRulebookSheet = false,
                showQuickSetupSheet = false,
                matchRecorded = false,
                pendingDrawOffer = false
            )
        }
    }

    fun restartActiveGame() {
        val current = _uiState.value.activeBoard ?: return
        startGame(current.gameType)
    }

    fun exitToParlor() {
        aiJob?.cancel()
        hintJob?.cancel()
        soundEngine.setMusicScene(ParlorMusicScene.MENU)
        _uiState.update {
            it.copy(
                activeBoard = null,
                undoStack = emptyList(),
                isRivalThinking = false,
                isComputingHint = false,
                showRulebookSheet = false,
                showQuickSetupSheet = false,
                pendingDrawOffer = false
            )
        }
    }

    fun undoMove() {
        val state = _uiState.value
        if (state.undoStack.isEmpty()) return
        aiJob?.cancel()
        hintJob?.cancel()

        val previous = state.undoStack.last()
        val remaining = state.undoStack.dropLast(1)
        soundEngine.playSfx(ParlorSfx.UNDO_TAP)
        _uiState.update {
            it.copy(
                activeBoard = clearHint(previous),
                undoStack = remaining,
                isRivalThinking = false,
                isComputingHint = false,
                rivalBanter = if (it.settings.playMode == PlayMode.VS_RIVAL) {
                    "Taking that one back? Very well—let's see your new plan!"
                } else {
                    "Move undone."
                }
            )
        }
    }

    fun requestHint() {
        val state = _uiState.value
        val active = state.activeBoard ?: return
        if (active.outcome != MatchOutcome.ONGOING || state.isRivalThinking || state.isComputingHint) return

        hintJob?.cancel()
        _uiState.update { it.copy(isComputingHint = true) }

        hintJob = viewModelScope.launch {
            val hintedBoard: ActiveBoardState = withContext(Dispatchers.Default) {
                when (active) {
                    is ActiveBoardState.Checkers -> {
                        val move = CheckersEngine.chooseBestMove(active.data, Difficulty.CLUB)
                        ActiveBoardState.Checkers(active.data.copy(hintMove = move, selected = move?.from ?: active.data.selected))
                    }
                    is ActiveBoardState.Reversi -> {
                        val pos = ReversiEngine.chooseBestMove(active.data, Difficulty.CLUB)
                        ActiveBoardState.Reversi(active.data.copy(hintPos = pos))
                    }
                    is ActiveBoardState.FourInARow -> {
                        val col = FourInARowEngine.chooseBestColumn(active.data, Difficulty.CLUB)
                        ActiveBoardState.FourInARow(active.data.copy(hintColumn = col))
                    }
                    is ActiveBoardState.Backgammon -> {
                        if (active.data.needsRoll) {
                            ActiveBoardState.Backgammon(
                                active.data.copy(statusNote = "Roll the dice first to see a suggested move!")
                            )
                        } else {
                            val move = BackgammonEngine.chooseBestMove(active.data, Difficulty.MASTER)
                            ActiveBoardState.Backgammon(
                                active.data.copy(
                                    hintMove = move,
                                    selectedFrom = move?.fromPoint ?: active.data.selectedFrom
                                )
                            )
                        }
                    }
                    is ActiveBoardState.Yahtzee -> {
                        val hint = YahtzeeEngine.computeHint(active.data, Difficulty.MASTER)
                        ActiveBoardState.Yahtzee(active.data.copy(hint = hint))
                    }
                    is ActiveBoardState.Chess -> {
                        val move = ChessEngine.chooseBestMove(active.data, Difficulty.CLUB)
                        ActiveBoardState.Chess(active.data.copy(hintMove = move, selected = move?.from ?: active.data.selected))
                    }
                }
            }
            // If anything changed on the board while the hint was computing (a move, a selection,
            // undo), drop the stale hint instead of overwriting the newer board.
            if (_uiState.value.activeBoard !== active) {
                _uiState.update { it.copy(isComputingHint = false) }
                return@launch
            }
            val rival = _uiState.value.settings.selectedRivalId
            soundEngine.playSfx(ParlorSfx.HINT_CHIME)
            _uiState.update {
                if (it.activeBoard !== active) return@update it.copy(isComputingHint = false)
                it.copy(
                    activeBoard = hintedBoard,
                    isComputingHint = false,
                    rivalBanter = if (it.settings.playMode == PlayMode.VS_RIVAL) {
                        rival.hintQuips.random()
                    } else {
                        "Suggested move highlighted in brass gold."
                    }
                )
            }
        }
    }

    // --- CHECKERS INTERACTION ---
    fun onCheckersCellTap(pos: GridPos) {
        val ui = _uiState.value
        val active = ui.activeBoard as? ActiveBoardState.Checkers ?: return
        val data = active.data
        if (ui.isRivalThinking || data.outcome != MatchOutcome.ONGOING) return
        if (ui.settings.playMode == PlayMode.VS_RIVAL && data.turn == CheckersOwner.BLACK) return

        val legal = CheckersEngine.legalMoves(data)
        val matchingMove = data.selected?.let { sel ->
            legal.firstOrNull { it.from == sel && it.to == pos }
        }

        if (matchingMove != null) {
            val snapshot = if (data.chainPiece == null) active else null
            val res = CheckersEngine.applyMove(data, matchingMove)
            val sfx = when {
                res.crowned -> ParlorSfx.CROWN_OR_BONUS
                res.captured -> ParlorSfx.CAPTURE
                else -> ParlorSfx.WOOD_PLACE
            }
            playMoveOrOutcomeSfx(sfx, res.state.outcome)
            val banter = buildPlayerBanter(res.captured || res.crowned, res.state.outcome)
            commitHumanState(ActiveBoardState.Checkers(res.state), snapshot, banter)
            maybeScheduleRivalTurn()
            return
        }

        // Otherwise select a movable piece belonging to current turn
        val piece = data.board[pos.row][pos.col]
        if (piece != null && piece.owner == data.turn && data.chainPiece == null) {
            val canMove = legal.any { it.from == pos }
            if (canMove) {
                _uiState.update {
                    it.copy(activeBoard = ActiveBoardState.Checkers(data.copy(selected = pos, hintMove = null)))
                }
            } else if (data.forcedJumps && legal.any { it.captured != null }) {
                _uiState.update {
                    it.copy(
                        activeBoard = ActiveBoardState.Checkers(
                            data.copy(statusNote = "Jump is mandatory — select a piece that can leap!")
                        )
                    )
                }
            }
        }
    }

    // --- REVERSI INTERACTION ---
    fun onReversiCellTap(pos: GridPos) {
        val ui = _uiState.value
        val active = ui.activeBoard as? ActiveBoardState.Reversi ?: return
        val data = active.data
        if (ui.isRivalThinking || data.outcome != MatchOutcome.ONGOING) return
        if (ui.settings.playMode == PlayMode.VS_RIVAL && data.turn == ReversiDisc.LIGHT) return

        val legal = ReversiEngine.legalMoves(data)
        if (legal.none { it.pos == pos }) return

        val res = ReversiEngine.applyMove(data, pos)
        val sfx = if (res.tookCorner) ParlorSfx.CROWN_OR_BONUS else ParlorSfx.DISC_FLIP
        playMoveOrOutcomeSfx(sfx, res.state.outcome)
        val banter = buildPlayerBanter(res.tookCorner || res.flippedCount >= 3, res.state.outcome)
        commitHumanState(ActiveBoardState.Reversi(res.state), active, banter)
        maybeScheduleRivalTurn()
    }

    // --- FOUR IN A ROW INTERACTION ---
    fun onFourInARowColumnTap(col: Int) {
        val ui = _uiState.value
        val active = ui.activeBoard as? ActiveBoardState.FourInARow ?: return
        val data = active.data
        if (ui.isRivalThinking || data.outcome != MatchOutcome.ONGOING) return
        if (ui.settings.playMode == PlayMode.VS_RIVAL && data.turn == DropDisc.GOLD) return
        if (col !in FourInARowEngine.legalColumns(data)) return

        val next = FourInARowEngine.dropInColumn(data, col)
        playMoveOrOutcomeSfx(ParlorSfx.DISC_DROP, next.outcome)
        val banter = buildPlayerBanter(false, next.outcome)
        commitHumanState(ActiveBoardState.FourInARow(next), active, banter)
        maybeScheduleRivalTurn()
    }

    // --- BACKGAMMON INTERACTION ---
    fun onBackgammonRoll() {
        val ui = _uiState.value
        val active = ui.activeBoard as? ActiveBoardState.Backgammon ?: return
        val data = active.data
        if (ui.isRivalThinking || data.outcome != MatchOutcome.ONGOING) return
        if (ui.settings.playMode == PlayMode.VS_RIVAL && data.turn == BackgammonColor.CRIMSON) return
        if (!data.needsRoll) return

        val next = BackgammonEngine.rollDice(data)
        val isDoubles = next.rolledDice.size == 2 && next.rolledDice[0] == next.rolledDice[1]
        soundEngine.playSfx(if (isDoubles) ParlorSfx.CROWN_OR_BONUS else ParlorSfx.DICE_ROLL)
        hintJob?.cancel()
        // Once dice are rolled they're committed: undo can rearrange moves within this turn,
        // but never reach back to before the roll (that would allow free re-rolls).
        _uiState.update {
            it.copy(
                activeBoard = ActiveBoardState.Backgammon(next),
                undoStack = emptyList(),
                isComputingHint = false
            )
        }
        // If rolled with no legal moves, turn auto-passed to rival
        if (next.turn != data.turn) {
            maybeScheduleRivalTurn()
        }
    }

    fun onBackgammonTargetTap(targetIndex: Int) {
        val ui = _uiState.value
        val active = ui.activeBoard as? ActiveBoardState.Backgammon ?: return
        val data = active.data
        if (ui.isRivalThinking || data.outcome != MatchOutcome.ONGOING) return
        if (ui.settings.playMode == PlayMode.VS_RIVAL && data.turn == BackgammonColor.CRIMSON) return
        if (data.needsRoll) return

        val legal = BackgammonEngine.legalMoves(data)
        val selected = data.selectedFrom
        if (selected != null) {
            val matching = legal.filter { it.fromPoint == selected && it.toPoint == targetIndex }
            if (matching.isNotEmpty()) {
                val chosen = matching.minByOrNull { it.dieUsed } ?: matching.first()
                val res = BackgammonEngine.applyMove(data, chosen)
                val sfx = when {
                    res.borneOff -> ParlorSfx.CROWN_OR_BONUS
                    res.hitBlot -> ParlorSfx.CAPTURE
                    else -> ParlorSfx.WOOD_PLACE
                }
                playMoveOrOutcomeSfx(sfx, res.state.outcome)
                val banter = buildPlayerBanter(res.hitBlot || res.borneOff, res.state.outcome)
                commitHumanState(
                    ActiveBoardState.Backgammon(res.state),
                    active,
                    banter,
                    clearUndo = res.turnEnded
                )
                maybeScheduleRivalTurn()
                return
            }
        }

        // Otherwise select/deselect a playable source point (or bar)
        val isSource = legal.any { it.fromPoint == targetIndex }
        if (isSource) {
            val nextSel = if (selected == targetIndex && targetIndex != BackgammonEngine.BAR_INDEX) null else targetIndex
            _uiState.update {
                it.copy(
                    activeBoard = ActiveBoardState.Backgammon(
                        data.copy(selectedFrom = nextSel, hintMove = null)
                    )
                )
            }
        } else if (selected != null && selected != BackgammonEngine.BAR_INDEX) {
            _uiState.update {
                it.copy(activeBoard = ActiveBoardState.Backgammon(data.copy(selectedFrom = null)))
            }
        }
    }

    // --- YAHTZEE INTERACTION ---
    fun onYahtzeeRoll() {
        val ui = _uiState.value
        val active = ui.activeBoard as? ActiveBoardState.Yahtzee ?: return
        val data = active.data
        if (ui.isRivalThinking || data.outcome != MatchOutcome.ONGOING) return
        if (ui.settings.playMode == PlayMode.VS_RIVAL && data.turn == YahtzeePlayer.TWO) return
        if (data.rollsUsed >= 3) return

        val next = YahtzeeEngine.rollDice(data)
        soundEngine.playSfx(if (YahtzeeEngine.isYahtzee(next.dice)) ParlorSfx.CROWN_OR_BONUS else ParlorSfx.DICE_ROLL)
        _uiState.update {
            it.copy(
                activeBoard = ActiveBoardState.Yahtzee(next),
                rivalBanter = if (YahtzeeEngine.isYahtzee(next.dice) && it.settings.playMode == PlayMode.VS_RIVAL) {
                    it.settings.selectedRivalId.playerGoodMoveQuips.random()
                } else it.rivalBanter
            )
        }
    }

    fun onYahtzeeToggleHold(index: Int) {
        val ui = _uiState.value
        val active = ui.activeBoard as? ActiveBoardState.Yahtzee ?: return
        val data = active.data
        if (ui.isRivalThinking || data.outcome != MatchOutcome.ONGOING) return
        if (ui.settings.playMode == PlayMode.VS_RIVAL && data.turn == YahtzeePlayer.TWO) return
        if (data.rollsUsed == 0 || data.rollsUsed >= 3) return

        soundEngine.playSfx(ParlorSfx.WOOD_PLACE)
        _uiState.update {
            it.copy(activeBoard = ActiveBoardState.Yahtzee(YahtzeeEngine.toggleHold(data, index)))
        }
    }

    fun onYahtzeeSelectCategory(category: YahtzeeCategory) {
        val ui = _uiState.value
        val active = ui.activeBoard as? ActiveBoardState.Yahtzee ?: return
        val data = active.data
        if (ui.isRivalThinking || data.outcome != MatchOutcome.ONGOING) return
        if (ui.settings.playMode == PlayMode.VS_RIVAL && data.turn == YahtzeePlayer.TWO) return
        if (data.rollsUsed == 0 || category in data.activeCard.scores) return

        val res = YahtzeeEngine.selectCategory(data, category)
        val sfx = if (res.bigScore) ParlorSfx.CROWN_OR_BONUS else ParlorSfx.WOOD_PLACE
        playMoveOrOutcomeSfx(sfx, res.state.outcome)
        val banter = buildPlayerBanter(res.bigScore, res.state.outcome)
        commitHumanState(ActiveBoardState.Yahtzee(res.state), active, banter)
        maybeScheduleRivalTurn()
    }

    // --- CHESS INTERACTION ---
    fun onChessSquareTap(pos: GridPos) {
        val ui = _uiState.value
        val active = ui.activeBoard as? ActiveBoardState.Chess ?: return
        val data = active.data
        if (ui.isRivalThinking || data.outcome != MatchOutcome.ONGOING) return
        if (data.pendingPromotion != null) return
        if (ui.settings.playMode == PlayMode.VS_RIVAL && data.turn == ChessColor.BLACK) return

        val selected = data.selected
        if (selected != null) {
            val movesFromSelected = ChessEngine.legalMovesFrom(data, selected)
            val matching = movesFromSelected.filter { it.to == pos }
            if (matching.isNotEmpty()) {
                if (matching.any { it.promotion != null }) {
                    _uiState.update {
                        it.copy(
                            activeBoard = ActiveBoardState.Chess(
                                data.copy(pendingPromotion = selected to pos)
                            )
                        )
                    }
                    return
                }
                val res = ChessEngine.applyMove(data, matching.first())
                val sfx = when {
                    res.gaveCheck || res.castled -> ParlorSfx.CROWN_OR_BONUS
                    res.captured -> ParlorSfx.CAPTURE
                    else -> ParlorSfx.WOOD_PLACE
                }
                playMoveOrOutcomeSfx(sfx, res.state.outcome)
                val banter = buildPlayerBanter(res.captured || res.gaveCheck || res.castled, res.state.outcome)
                commitHumanState(ActiveBoardState.Chess(res.state), active, banter)
                maybeScheduleRivalTurn()
                return
            }
        }

        val tappedPiece = data.board[pos.row][pos.col]
        if (tappedPiece != null && tappedPiece.color == data.turn) {
            val nextSel = if (selected == pos) null else pos
            _uiState.update {
                it.copy(activeBoard = ActiveBoardState.Chess(data.copy(selected = nextSel, hintMove = null)))
            }
        } else if (selected != null) {
            _uiState.update {
                it.copy(activeBoard = ActiveBoardState.Chess(data.copy(selected = null)))
            }
        }
    }

    /** "Offer Draw" in Chess, available once either side is down to a bare king. */
    fun offerChessDraw() {
        val state = _uiState.value
        val active = state.activeBoard as? ActiveBoardState.Chess ?: return
        val data = active.data
        if (!ChessEngine.canOfferDraw(data) || state.isRivalThinking) return

        if (state.settings.playMode == PlayMode.PASS_AND_PLAY) {
            _uiState.update { it.copy(pendingDrawOffer = true) }
            return
        }

        val rival = state.settings.selectedRivalId
        if (ChessEngine.rivalAcceptsDraw(data, ChessColor.BLACK, state.settings.difficulty)) {
            soundEngine.playSfx(ParlorSfx.CROWN_OR_BONUS)
            commitHumanState(
                ActiveBoardState.Chess(ChessEngine.agreeDraw(data)),
                undoSnapshot = null,
                banter = "A fair truce. Well played — let us call it a draw."
            )
        } else {
            _uiState.update {
                it.copy(
                    activeBoard = ActiveBoardState.Chess(
                        data.copy(statusNote = "${rival.displayName} declines the draw — play on!")
                    ),
                    rivalBanter = "A draw? Not while I can still find checkmate."
                )
            }
        }
    }

    /** Pass & Play: the other player's answer to a draw offer. */
    fun answerChessDraw(accept: Boolean) {
        val active = _uiState.value.activeBoard as? ActiveBoardState.Chess
        _uiState.update { it.copy(pendingDrawOffer = false) }
        if (active == null) return
        if (accept) {
            soundEngine.playSfx(ParlorSfx.CROWN_OR_BONUS)
            commitHumanState(ActiveBoardState.Chess(ChessEngine.agreeDraw(active.data)), undoSnapshot = null, banter = null)
        } else {
            _uiState.update {
                it.copy(activeBoard = ActiveBoardState.Chess(active.data.copy(statusNote = "Draw declined — play on!")))
            }
        }
    }

    fun onChessPromotionSelected(pieceType: ChessPieceType) {
        val ui = _uiState.value
        val active = ui.activeBoard as? ActiveBoardState.Chess ?: return
        val data = active.data
        val pending = data.pendingPromotion ?: return
        val move = ChessEngine.legalMovesFrom(data, pending.first)
            .firstOrNull { it.to == pending.second && it.promotion == pieceType } ?: return
        val res = ChessEngine.applyMove(data, move)
        playMoveOrOutcomeSfx(ParlorSfx.CROWN_OR_BONUS, res.state.outcome)
        val banter = buildPlayerBanter(true, res.state.outcome)
        commitHumanState(ActiveBoardState.Chess(res.state), active, banter)
        maybeScheduleRivalTurn()
    }

    fun dismissChessPromotion() {
        val active = _uiState.value.activeBoard as? ActiveBoardState.Chess ?: return
        _uiState.update {
            it.copy(activeBoard = ActiveBoardState.Chess(active.data.copy(pendingPromotion = null)))
        }
    }

    private fun commitHumanState(
        nextBoard: ActiveBoardState,
        undoSnapshot: ActiveBoardState?,
        banter: String?,
        clearUndo: Boolean = false
    ) {
        hintJob?.cancel()
        _uiState.update { state ->
            val updatedUndo = when {
                clearUndo -> emptyList()
                undoSnapshot != null -> (state.undoStack + clearHint(undoSnapshot)).takeLast(30)
                else -> state.undoStack
            }

            val (tallies, recorded) = maybeRecordOutcome(state, nextBoard)
            state.copy(
                activeBoard = nextBoard,
                undoStack = updatedUndo,
                isComputingHint = false,
                rivalBanter = banter ?: state.rivalBanter,
                sessionTallies = tallies,
                matchRecorded = recorded
            )
        }
    }

    private fun maybeScheduleRivalTurn() {
        val state = _uiState.value
        if (state.settings.playMode != PlayMode.VS_RIVAL) return
        val active = state.activeBoard ?: return
        if (active.outcome != MatchOutcome.ONGOING) return
        if (!isRivalTurn(active)) return

        aiJob?.cancel()
        val rival = state.settings.selectedRivalId
        val difficulty = state.settings.difficulty

        _uiState.update {
            it.copy(
                isRivalThinking = true,
                rivalBanter = rival.thinkingQuips.random()
            )
        }

        aiJob = viewModelScope.launch {
            val initialActive = _uiState.value.activeBoard ?: return@launch
            if (initialActive is ActiveBoardState.Yahtzee) {
                runYahtzeeRivalTurn(rival, difficulty)
                return@launch
            }
            if (initialActive is ActiveBoardState.Backgammon) {
                runBackgammonRivalTurn(rival, difficulty)
                return@launch
            }

            // In Four in a Row, wait for the player's disc to finish falling before replying.
            val pause = (initialActive as? ActiveBoardState.FourInARow)?.data?.lastMove
                ?.let { FourInARowEngine.dropMillis(it.row) + 250L }
                ?: 460L
            delay(maxOf(460L, pause))
            val currentActive = _uiState.value.activeBoard ?: return@launch
            if (currentActive.outcome != MatchOutcome.ONGOING || !isRivalTurn(currentActive)) {
                _uiState.update { it.copy(isRivalThinking = false) }
                return@launch
            }

            val (nextBoard, notableMove, moveSfx) = withContext(Dispatchers.Default) {
                executeAiStep(currentActive, difficulty)
            }

            playMoveOrOutcomeSfx(moveSfx, nextBoard.outcome)

            val banter = when (nextBoard.outcome) {
                MatchOutcome.PLAYER_TWO_WIN -> rival.rivalWinQuips.random()
                MatchOutcome.PLAYER_ONE_WIN -> rival.playerWinQuips.random()
                MatchOutcome.DRAW -> rival.drawQuips.random()
                MatchOutcome.ONGOING -> if (notableMove) rival.rivalGoodMoveQuips.random() else rival.rivalGoodMoveQuips.random()
            }

            _uiState.update { s ->
                val (tallies, recorded) = maybeRecordOutcome(s, nextBoard)
                s.copy(
                    activeBoard = nextBoard,
                    isRivalThinking = false,
                    rivalBanter = banter,
                    sessionTallies = tallies,
                    matchRecorded = recorded
                )
            }

            // Handle chained turns (Checkers multi-jump, Reversi forced pass)
            if (nextBoard.outcome == MatchOutcome.ONGOING && isRivalTurn(nextBoard)) {
                maybeScheduleRivalTurn()
            }
        }
    }

    private suspend fun runBackgammonRivalTurn(rival: RivalId, difficulty: Difficulty) {
        var current = (_uiState.value.activeBoard as? ActiveBoardState.Backgammon)?.data ?: return
        if (current.outcome != MatchOutcome.ONGOING || current.turn != BackgammonColor.CRIMSON) {
            _uiState.update { it.copy(isRivalThinking = false) }
            return
        }

        delay(440L)
        if (current.needsRoll) {
            current = BackgammonEngine.rollDice(current)
            val isDoubles = current.rolledDice.size == 2 && current.rolledDice[0] == current.rolledDice[1]
            soundEngine.playSfx(if (isDoubles) ParlorSfx.CROWN_OR_BONUS else ParlorSfx.DICE_ROLL)
            _uiState.update {
                it.copy(activeBoard = ActiveBoardState.Backgammon(current))
            }
            delay(640L)
        }

        var notable = false
        while (current.outcome == MatchOutcome.ONGOING &&
            current.turn == BackgammonColor.CRIMSON &&
            current.remainingDice.isNotEmpty()
        ) {
            val move = withContext(Dispatchers.Default) {
                BackgammonEngine.chooseBestMove(current, difficulty)
            } ?: break
            val res = BackgammonEngine.applyMove(current, move)
            current = res.state
            if (res.hitBlot || res.borneOff) notable = true
            val sfx = when {
                res.borneOff -> ParlorSfx.CROWN_OR_BONUS
                res.hitBlot -> ParlorSfx.CAPTURE
                else -> ParlorSfx.WOOD_PLACE
            }
            playMoveOrOutcomeSfx(sfx, current.outcome)
            _uiState.update {
                it.copy(activeBoard = ActiveBoardState.Backgammon(current))
            }
            if (!res.turnEnded && current.outcome == MatchOutcome.ONGOING) {
                delay(520L)
            }
        }

        val finalBoard = ActiveBoardState.Backgammon(current)
        val banter = when (finalBoard.outcome) {
            MatchOutcome.PLAYER_TWO_WIN -> rival.rivalWinQuips.random()
            MatchOutcome.PLAYER_ONE_WIN -> rival.playerWinQuips.random()
            MatchOutcome.DRAW -> rival.drawQuips.random()
            MatchOutcome.ONGOING -> if (notable) rival.rivalGoodMoveQuips.random() else rival.rivalGoodMoveQuips.random()
        }

        _uiState.update { s ->
            val (tallies, recorded) = maybeRecordOutcome(s, finalBoard)
            s.copy(
                activeBoard = finalBoard,
                isRivalThinking = false,
                rivalBanter = banter,
                sessionTallies = tallies,
                matchRecorded = recorded
            )
        }
    }

    private suspend fun runYahtzeeRivalTurn(rival: RivalId, difficulty: Difficulty) {
        var current = (_uiState.value.activeBoard as? ActiveBoardState.Yahtzee)?.data ?: return
        if (current.outcome != MatchOutcome.ONGOING || current.turn != YahtzeePlayer.TWO) {
            _uiState.update { it.copy(isRivalThinking = false) }
            return
        }

        // Up to 3 visible dice rolls with hold selection
        for (rollNum in 1..3) {
            delay(if (rollNum == 1) 420L else 540L)
            current = YahtzeeEngine.rollDice(current)
            soundEngine.playSfx(if (YahtzeeEngine.isYahtzee(current.dice)) ParlorSfx.CROWN_OR_BONUS else ParlorSfx.DICE_ROLL)
            _uiState.update {
                it.copy(
                    activeBoard = ActiveBoardState.Yahtzee(
                        current.copy(statusNote = "${rival.displayName} rolls (${rollNum}/3)...")
                    )
                )
            }
            if (rollNum < 3) {
                val holdSet = withContext(Dispatchers.Default) {
                    YahtzeeEngine.chooseHoldIndices(current.dice, current.p2Card, difficulty)
                }
                if (holdSet.size == 5) break
                delay(680L)
                current = YahtzeeEngine.applyHoldMask(current, holdSet)
                _uiState.update { it.copy(activeBoard = ActiveBoardState.Yahtzee(current)) }
            }
        }

        delay(720L)
        val chosenCategory = withContext(Dispatchers.Default) {
            YahtzeeEngine.chooseBestCategory(current.dice, current.p2Card, difficulty)
        }
        val res = YahtzeeEngine.selectCategory(current, chosenCategory)
        val nextBoard = ActiveBoardState.Yahtzee(res.state)
        val sfx = if (res.bigScore) ParlorSfx.CROWN_OR_BONUS else ParlorSfx.WOOD_PLACE
        playMoveOrOutcomeSfx(sfx, nextBoard.outcome)

        val banter = when (nextBoard.outcome) {
            MatchOutcome.PLAYER_TWO_WIN -> rival.rivalWinQuips.random()
            MatchOutcome.PLAYER_ONE_WIN -> rival.playerWinQuips.random()
            MatchOutcome.DRAW -> rival.drawQuips.random()
            MatchOutcome.ONGOING -> rival.rivalGoodMoveQuips.random()
        }

        _uiState.update { s ->
            val (tallies, recorded) = maybeRecordOutcome(s, nextBoard)
            s.copy(
                activeBoard = nextBoard,
                isRivalThinking = false,
                rivalBanter = banter,
                sessionTallies = tallies,
                matchRecorded = recorded
            )
        }
    }

    private fun playMoveOrOutcomeSfx(moveSfx: ParlorSfx, outcome: MatchOutcome) {
        when (outcome) {
            MatchOutcome.ONGOING -> soundEngine.playSfx(moveSfx)
            MatchOutcome.PLAYER_ONE_WIN -> soundEngine.playSfx(ParlorSfx.VICTORY_FANFARE)
            MatchOutcome.PLAYER_TWO_WIN -> {
                if (_uiState.value.settings.playMode == PlayMode.PASS_AND_PLAY) {
                    soundEngine.playSfx(ParlorSfx.VICTORY_FANFARE)
                } else {
                    soundEngine.playSfx(ParlorSfx.DEFEAT_CADENCE)
                }
            }
            MatchOutcome.DRAW -> soundEngine.playSfx(ParlorSfx.DRAW_CADENCE)
        }
    }

    private fun executeAiStep(
        active: ActiveBoardState,
        difficulty: Difficulty
    ): Triple<ActiveBoardState, Boolean, ParlorSfx> = when (active) {
        is ActiveBoardState.Checkers -> {
            val move = CheckersEngine.chooseBestMove(active.data, difficulty)
            if (move == null) Triple(active, false, ParlorSfx.WOOD_PLACE)
            else {
                val res = CheckersEngine.applyMove(active.data, move)
                val sfx = when {
                    res.crowned -> ParlorSfx.CROWN_OR_BONUS
                    res.captured -> ParlorSfx.CAPTURE
                    else -> ParlorSfx.WOOD_PLACE
                }
                Triple(ActiveBoardState.Checkers(res.state), res.captured || res.crowned, sfx)
            }
        }
        is ActiveBoardState.Reversi -> {
            val pos = ReversiEngine.chooseBestMove(active.data, difficulty)
            if (pos == null) Triple(active, false, ParlorSfx.DISC_FLIP)
            else {
                val res = ReversiEngine.applyMove(active.data, pos)
                val sfx = if (res.tookCorner) ParlorSfx.CROWN_OR_BONUS else ParlorSfx.DISC_FLIP
                Triple(ActiveBoardState.Reversi(res.state), res.tookCorner || res.flippedCount >= 3, sfx)
            }
        }
        is ActiveBoardState.FourInARow -> {
            val col = FourInARowEngine.chooseBestColumn(active.data, difficulty)
            if (col == null) Triple(active, false, ParlorSfx.DISC_DROP)
            else Triple(ActiveBoardState.FourInARow(FourInARowEngine.dropInColumn(active.data, col)), false, ParlorSfx.DISC_DROP)
        }
        is ActiveBoardState.Backgammon -> Triple(active, false, ParlorSfx.WOOD_PLACE)
        is ActiveBoardState.Yahtzee -> Triple(active, false, ParlorSfx.DICE_ROLL)
        is ActiveBoardState.Chess -> {
            val move = ChessEngine.chooseBestMove(active.data, difficulty)
            if (move == null) Triple(active, false, ParlorSfx.WOOD_PLACE)
            else {
                val res = ChessEngine.applyMove(active.data, move)
                val sfx = when {
                    res.gaveCheck || res.castled || res.promoted -> ParlorSfx.CROWN_OR_BONUS
                    res.captured -> ParlorSfx.CAPTURE
                    else -> ParlorSfx.WOOD_PLACE
                }
                Triple(ActiveBoardState.Chess(res.state), res.captured || res.gaveCheck || res.castled, sfx)
            }
        }
    }

    private fun isRivalTurn(active: ActiveBoardState): Boolean = when (active) {
        is ActiveBoardState.Checkers -> active.data.turn == CheckersOwner.BLACK
        is ActiveBoardState.Reversi -> active.data.turn == ReversiDisc.LIGHT
        is ActiveBoardState.FourInARow -> active.data.turn == DropDisc.GOLD
        is ActiveBoardState.Backgammon -> active.data.turn == BackgammonColor.CRIMSON
        is ActiveBoardState.Yahtzee -> active.data.turn == YahtzeePlayer.TWO
        is ActiveBoardState.Chess -> active.data.turn == ChessColor.BLACK
    }

    private fun buildPlayerBanter(notable: Boolean, outcome: MatchOutcome): String? {
        val state = _uiState.value
        if (state.settings.playMode != PlayMode.VS_RIVAL) {
            return when (outcome) {
                MatchOutcome.PLAYER_ONE_WIN -> "Player 1 claims victory!"
                MatchOutcome.PLAYER_TWO_WIN -> "Player 2 claims victory!"
                MatchOutcome.DRAW -> "Honors even — it's a draw!"
                MatchOutcome.ONGOING -> null
            }
        }
        val rival = state.settings.selectedRivalId
        return when (outcome) {
            MatchOutcome.PLAYER_ONE_WIN -> rival.playerWinQuips.random()
            MatchOutcome.PLAYER_TWO_WIN -> rival.rivalWinQuips.random()
            MatchOutcome.DRAW -> rival.drawQuips.random()
            MatchOutcome.ONGOING -> if (notable) rival.playerGoodMoveQuips.random() else null
        }
    }

    private fun maybeRecordOutcome(
        state: ParlorUiState,
        nextBoard: ActiveBoardState
    ): Pair<Map<BoardGameType, SessionTally>, Boolean> {
        if (state.matchRecorded || nextBoard.outcome == MatchOutcome.ONGOING) {
            return state.sessionTallies to state.matchRecorded
        }
        // The tally is your record against rivals; in Pass & Play there's no "you" vs "them".
        if (state.settings.playMode == PlayMode.PASS_AND_PLAY) {
            return state.sessionTallies to true
        }
        val prev = state.sessionTallies[nextBoard.gameType] ?: SessionTally()
        val updated = when (nextBoard.outcome) {
            MatchOutcome.PLAYER_ONE_WIN -> prev.copy(wins = prev.wins + 1)
            MatchOutcome.PLAYER_TWO_WIN -> prev.copy(losses = prev.losses + 1)
            MatchOutcome.DRAW -> prev.copy(draws = prev.draws + 1)
            MatchOutcome.ONGOING -> prev
        }
        return (state.sessionTallies + (nextBoard.gameType to updated)) to true
    }

    private fun clearHint(board: ActiveBoardState): ActiveBoardState = when (board) {
        is ActiveBoardState.Checkers -> ActiveBoardState.Checkers(board.data.copy(hintMove = null, selected = null))
        is ActiveBoardState.Reversi -> ActiveBoardState.Reversi(board.data.copy(hintPos = null))
        is ActiveBoardState.FourInARow -> ActiveBoardState.FourInARow(board.data.copy(hintColumn = null))
        is ActiveBoardState.Backgammon -> ActiveBoardState.Backgammon(board.data.copy(hintMove = null))
        is ActiveBoardState.Yahtzee -> ActiveBoardState.Yahtzee(board.data.copy(hint = null))
        is ActiveBoardState.Chess -> ActiveBoardState.Chess(board.data.copy(hintMove = null, selected = null, pendingPromotion = null))
    }

    private fun createInitialBoard(game: BoardGameType): ActiveBoardState = when (game) {
        BoardGameType.CHECKERS -> ActiveBoardState.Checkers(
            CheckersEngine.initialState(forcedJumps = _uiState.value.settings.checkersForcedJumps)
        )
        BoardGameType.REVERSI -> ActiveBoardState.Reversi(ReversiEngine.initialState())
        BoardGameType.FOUR_IN_A_ROW -> ActiveBoardState.FourInARow(FourInARowEngine.initialState())
        BoardGameType.BACKGAMMON -> ActiveBoardState.Backgammon(BackgammonEngine.initialState())
        BoardGameType.YAHTZEE -> ActiveBoardState.Yahtzee(YahtzeeEngine.initialState())
        BoardGameType.CHESS -> ActiveBoardState.Chess(ChessEngine.initialState())
    }
}
