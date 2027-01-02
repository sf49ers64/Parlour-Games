package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.*
import com.example.model.*
import com.example.platform.PlatformBackHandler
import com.example.resources.Res
import com.example.resources.cd_back_button
import com.example.resources.cd_rules_button
import com.example.ui.boards.*
import com.example.ui.theme.*
import com.example.viewmodel.ActiveBoardState
import com.example.viewmodel.ParlorUiState
import com.example.viewmodel.ParlorViewModel
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveGameTableScreen(
    uiState: ParlorUiState,
    activeBoard: ActiveBoardState,
    viewModel: ParlorViewModel,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    val haptic = LocalHapticFeedback.current
    val settings = uiState.settings

    fun triggerTapHaptic() {
        if (settings.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    var showExitConfirm by rememberSaveable { mutableStateOf(false) }
    fun requestExit() {
        if (activeBoard.outcome == MatchOutcome.ONGOING) {
            showExitConfirm = true
        } else {
            viewModel.exitToParlor()
        }
    }

    PlatformBackHandler {
        requestExit()
    }

    val canUndo = uiState.undoStack.isNotEmpty() && !uiState.isRivalThinking
    val canHint = activeBoard.outcome == MatchOutcome.ONGOING && !uiState.isRivalThinking && !uiState.isComputingHint

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = activeBoard.gameType.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = WarmIvory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { requestExit() },
                        modifier = Modifier.testTag("game_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(Res.string.cd_back_button),
                            tint = WarmIvory
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            triggerTapHaptic()
                            viewModel.undoMove()
                        },
                        enabled = canUndo,
                        modifier = Modifier.testTag("action_undo_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Undo move",
                            tint = if (canUndo) WarmIvory else WarmSand.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = {
                            triggerTapHaptic()
                            viewModel.requestHint()
                        },
                        enabled = canHint,
                        modifier = Modifier.testTag("action_hint_button")
                    ) {
                        if (uiState.isComputingHint) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = BrassGoldBright
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Lightbulb,
                                contentDescription = "Move hint",
                                tint = if (canHint) BrassGoldBright else WarmSand.copy(alpha = 0.35f)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            triggerTapHaptic()
                            viewModel.restartActiveGame()
                        },
                        modifier = Modifier.testTag("action_restart_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "New game",
                            tint = WarmIvory
                        )
                    }
                    IconButton(
                        onClick = { viewModel.toggleRulebookSheet(true) },
                        modifier = Modifier.testTag("game_rules_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = stringResource(Res.string.cd_rules_button),
                            tint = BrassGoldBright
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ParlorEspresso.copy(alpha = 0.88f)
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(tableFinish.feltTop, tableFinish.feltBottom, ParlorEspresso)
                    )
                )
                .padding(innerPadding)
        ) {
            val isYahtzee = activeBoard is ActiveBoardState.Yahtzee
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = if (isYahtzee) 6.dp else 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isYahtzee) 7.dp else 10.dp)
            ) {
                if (settings.showBanter) {
                    RivalBanterPlaque(
                        rival = settings.selectedRivalId,
                        playMode = settings.playMode,
                        banter = uiState.rivalBanter,
                        isThinking = uiState.isRivalThinking,
                        onOpenMatchSetup = { viewModel.toggleQuickSetupSheet(true) }
                    )
                } else {
                    // The banter plaque normally opens match setup; keep setup reachable without it.
                    TextButton(
                        onClick = { viewModel.toggleQuickSetupSheet(true) },
                        modifier = Modifier.testTag("game_setup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = BrassGoldBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Match setup", color = WarmIvory)
                    }
                }

                ScoreAndTurnPlaque(
                    activeBoard = activeBoard,
                    playMode = settings.playMode,
                    rival = settings.selectedRivalId
                )

                // Interactive Board
                when (activeBoard) {
                    is ActiveBoardState.Checkers -> CheckersBoardView(
                        state = activeBoard.data,
                        onCellTap = { pos ->
                            triggerTapHaptic()
                            viewModel.onCheckersCellTap(pos)
                        }
                    )
                    is ActiveBoardState.Reversi -> ReversiBoardView(
                        state = activeBoard.data,
                        showCoordinates = settings.showCoordinates,
                        onCellTap = { pos ->
                            triggerTapHaptic()
                            viewModel.onReversiCellTap(pos)
                        }
                    )
                    is ActiveBoardState.FourInARow -> FourInARowBoardView(
                        state = activeBoard.data,
                        onColumnTap = { col ->
                            triggerTapHaptic()
                            viewModel.onFourInARowColumnTap(col)
                        }
                    )
                    is ActiveBoardState.Backgammon -> BackgammonBoardView(
                        state = activeBoard.data,
                        playMode = settings.playMode,
                        rival = settings.selectedRivalId,
                        isRivalThinking = uiState.isRivalThinking,
                        onRollDice = {
                            triggerTapHaptic()
                            viewModel.onBackgammonRoll()
                        },
                        onTargetTap = { target ->
                            triggerTapHaptic()
                            viewModel.onBackgammonTargetTap(target)
                        }
                    )
                    is ActiveBoardState.Yahtzee -> YahtzeeTableView(
                        state = activeBoard.data,
                        playMode = settings.playMode,
                        rival = settings.selectedRivalId,
                        isRivalThinking = uiState.isRivalThinking,
                        onRoll = {
                            triggerTapHaptic()
                            viewModel.onYahtzeeRoll()
                        },
                        onToggleHold = { idx ->
                            triggerTapHaptic()
                            viewModel.onYahtzeeToggleHold(idx)
                        },
                        onSelectCategory = { cat ->
                            triggerTapHaptic()
                            viewModel.onYahtzeeSelectCategory(cat)
                        },
                        outcomeBanner = {
                            MatchOutcomeCard(
                                outcome = activeBoard.outcome,
                                playMode = settings.playMode,
                                rival = settings.selectedRivalId,
                                onRematch = { viewModel.restartActiveGame() },
                                onExit = { viewModel.exitToParlor() }
                            )
                        }
                    )
                    is ActiveBoardState.Chess -> ChessBoardView(
                        state = activeBoard.data,
                        showCoordinates = settings.showCoordinates,
                        onSquareTap = { pos ->
                            triggerTapHaptic()
                            viewModel.onChessSquareTap(pos)
                        },
                        onSelectPromotion = { type ->
                            triggerTapHaptic()
                            viewModel.onChessPromotionSelected(type)
                        },
                        onDismissPromotion = { viewModel.dismissChessPromotion() }
                    )
                }

                // Status ribbon
                Surface(
                    color = ParlorEspresso.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, tableFinish.brassTrim.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = activeBoard.statusNote,
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmIvory,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }

                // Chess: draw offer, only once either side is down to a bare king
                val chessData = (activeBoard as? ActiveBoardState.Chess)?.data
                if (chessData != null && ChessEngine.canOfferDraw(chessData)) {
                    val humanCanOffer = settings.playMode == PlayMode.PASS_AND_PLAY ||
                        (chessData.turn == ChessColor.WHITE && !uiState.isRivalThinking)
                    OutlinedButton(
                        onClick = {
                            triggerTapHaptic()
                            viewModel.offerChessDraw()
                        },
                        enabled = humanCanOffer,
                        border = BorderStroke(1.dp, BrassGold),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrassGoldBright),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("offer_draw_button")
                    ) {
                        Icon(Icons.Rounded.Handshake, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Offer Draw")
                    }
                }

                // Match Outcome Celebratory Card (Yacht Dice overlays this directly over its dice tray)
                AnimatedVisibility(
                    visible = activeBoard.outcome != MatchOutcome.ONGOING && !isYahtzee,
                    enter = fadeIn() + slideInVertically { it / 2 }
                ) {
                    MatchOutcomeCard(
                        outcome = activeBoard.outcome,
                        playMode = settings.playMode,
                        rival = settings.selectedRivalId,
                        onRematch = { viewModel.restartActiveGame() },
                        onExit = { viewModel.exitToParlor() }
                    )
                }

                Spacer(Modifier.height(if (isYahtzee) 2.dp else 8.dp))
            }
        }
    }

    if (uiState.showRulebookSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.toggleRulebookSheet(false) },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding()
            ) {
                RulebookContentCard(book = ParlorRulebooks.forGame(activeBoard.gameType))
            }
        }
    }

    if (uiState.pendingDrawOffer) {
        val offerer = (activeBoard as? ActiveBoardState.Chess)?.data?.turn
        val offererName = if (offerer == ChessColor.WHITE) "White" else "Black"
        val answererName = if (offerer == ChessColor.WHITE) "Black" else "White"
        AlertDialog(
            onDismissRequest = { viewModel.answerChessDraw(false) },
            title = { Text("$offererName offers a draw") },
            text = { Text("$answererName, pass the device back with your answer. Accept the draw?") },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.answerChessDraw(true) },
                    modifier = Modifier.testTag("accept_draw_button")
                ) { Text("Accept") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.answerChessDraw(false) }) { Text("Play on") }
            }
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Leave this game?") },
            text = { Text("The game in progress will be lost.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitConfirm = false
                        viewModel.exitToParlor()
                    },
                    modifier = Modifier.testTag("confirm_exit_button")
                ) { Text("Leave") }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) { Text("Keep playing") }
            }
        )
    }

    if (uiState.showQuickSetupSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.toggleQuickSetupSheet(false) },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            QuickMatchSetupSheet(
                uiState = uiState,
                onSelectMode = { viewModel.changePlayModeAndRestart(it) },
                onSelectRival = { viewModel.setSelectedRival(it) },
                onToggleMusic = { viewModel.setMusicEnabled(it) },
                onToggleSfx = { viewModel.setSfxEnabled(it) },
                onClose = { viewModel.toggleQuickSetupSheet(false) }
            )
        }
    }
}

@Composable
private fun RivalBanterPlaque(
    rival: RivalId,
    playMode: PlayMode,
    banter: String,
    isThinking: Boolean,
    onOpenMatchSetup: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 540.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenMatchSetup)
            .testTag("game_setup_button"),
        color = ParlorMahogany.copy(alpha = 0.9f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (playMode == PlayMode.VS_RIVAL) {
                    Image(
                        painter = painterResource(rival.portraitRes),
                        contentDescription = rival.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .border(2.dp, if (isThinking) LegalMoveGlow else BrassGold, CircleShape)
                    )
                } else {
                    Surface(
                        color = BrassGoldContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, tint = BrassGoldBright)
                        }
                    }
                }
                if (isThinking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(52.dp),
                        strokeWidth = 2.dp,
                        color = BrassGoldBright
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (playMode == PlayMode.VS_RIVAL) rival.displayName else "Tabletop Pass & Play",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrassGoldBright
                )
                Text(
                    text = if (banter.isNotBlank()) "“$banter”" else "Your move across the baize.",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = WarmIvory,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = "Match settings",
                tint = WarmSand.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ScoreAndTurnPlaque(
    activeBoard: ActiveBoardState,
    playMode: PlayMode,
    rival: RivalId
) {
    val p1Name = if (playMode == PlayMode.VS_RIVAL) "You" else "Player 1"
    val p2Name = if (playMode == PlayMode.VS_RIVAL) rival.displayName.substringBefore(" ") else "Player 2"

    val (p1Label, p1Color, p1Active, p2Label, p2Color, p2Active) = when (activeBoard) {
        is ActiveBoardState.Checkers -> {
            val d = activeBoard.data
            SixTuple(
                "$p1Name · ${d.redCount}", PieceCrimson, d.turn == CheckersOwner.RED,
                "$p2Name · ${d.blackCount}", PieceObsidianHighlight, d.turn == CheckersOwner.BLACK
            )
        }
        is ActiveBoardState.Reversi -> {
            val d = activeBoard.data
            SixTuple(
                "$p1Name · ${d.darkCount}", PieceObsidianHighlight, d.turn == ReversiDisc.DARK,
                "$p2Name · ${d.lightCount}", PieceIvory, d.turn == ReversiDisc.LIGHT
            )
        }
        is ActiveBoardState.FourInARow -> {
            val d = activeBoard.data
            SixTuple(
                "$p1Name (Red)", PieceCrimson, d.turn == DropDisc.CRIMSON,
                "$p2Name (Gold)", PieceGold, d.turn == DropDisc.GOLD
            )
        }
        is ActiveBoardState.Backgammon -> {
            val d = activeBoard.data
            SixTuple(
                "$p1Name · Off ${d.whiteBorneOff}/15", PieceIvory, d.turn == BackgammonColor.WHITE,
                "$p2Name · Off ${d.crimsonBorneOff}/15", PieceObsidian, d.turn == BackgammonColor.CRIMSON
            )
        }
        is ActiveBoardState.Yahtzee -> {
            val d = activeBoard.data
            SixTuple(
                "$p1Name · ${d.p1Card.grandTotal} pts", BrassGoldBright, d.turn == YahtzeePlayer.ONE,
                "$p2Name · ${d.p2Card.grandTotal} pts", PieceIvory, d.turn == YahtzeePlayer.TWO
            )
        }
        is ActiveBoardState.Chess -> {
            val d = activeBoard.data
            val wMat = d.capturedByWhite.sumOf { it.materialValue / 100 }
            val bMat = d.capturedByBlack.sumOf { it.materialValue / 100 }
            val wSuffix = if (wMat > bMat) " +${wMat - bMat}" else ""
            val bSuffix = if (bMat > wMat) " +${bMat - wMat}" else ""
            SixTuple(
                "$p1Name (White)$wSuffix", PieceIvory, d.turn == ChessColor.WHITE,
                "$p2Name (Black)$bSuffix", PieceObsidianHighlight, d.turn == ChessColor.BLACK
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TurnChip(p1Label, p1Color, p1Active && activeBoard.outcome == MatchOutcome.ONGOING, Modifier.weight(1f))
        TurnChip(p2Label, p2Color, p2Active && activeBoard.outcome == MatchOutcome.ONGOING, Modifier.weight(1f))
    }
}

private data class SixTuple<A, B, C, D, E, F>(
    val a: A, val b: B, val c: C, val d: D, val e: E, val f: F
)

@Composable
private fun TurnChip(
    label: String,
    dotColor: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = if (isActive) BrassGoldContainer.copy(alpha = 0.92f) else ParlorEspresso.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isActive) 1.8.dp else 1.dp,
            color = if (isActive) BrassGoldBright else WarmIvory.copy(alpha = 0.18f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(1.dp, WarmIvory.copy(alpha = 0.7f), CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isActive) BrassGoldBright else WarmSand,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MatchOutcomeCard(
    outcome: MatchOutcome,
    playMode: PlayMode,
    rival: RivalId,
    onRematch: () -> Unit,
    onExit: () -> Unit
) {
    val (headline, sub) = when (outcome) {
        MatchOutcome.PLAYER_ONE_WIN -> {
            if (playMode == PlayMode.VS_RIVAL) "Parlour Victory!" to "You defeated ${rival.displayName}!"
            else "Player 1 Wins!" to "A splendid tabletop victory."
        }
        MatchOutcome.PLAYER_TWO_WIN -> {
            if (playMode == PlayMode.VS_RIVAL) "${rival.displayName} Wins" to "Ready to demand a swift rematch?"
            else "Player 2 Wins!" to "Well played across the board."
        }
        MatchOutcome.DRAW -> "Drawn Match" to "Perfectly balanced skill on both sides."
        MatchOutcome.ONGOING -> "" to ""
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .testTag("match_outcome_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ParlorMahogany),
        border = BorderStroke(2.dp, BrassGoldBright)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = BrassGoldBright)
                Text(headline, style = MaterialTheme.typography.headlineSmall, color = WarmIvory)
            }
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = WarmSand)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("outcome_parlor_button")
                ) {
                    Text("Parlour Hall", color = WarmIvory)
                }
                Button(
                    onClick = onRematch,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("outcome_rematch_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso)
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Play Again")
                }
            }
        }
    }
}



@Composable
private fun QuickMatchSetupSheet(
    uiState: ParlorUiState,
    onSelectMode: (PlayMode) -> Unit,
    onSelectRival: (RivalId) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val settings = uiState.settings
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Match Setup", style = MaterialTheme.typography.headlineSmall)

        Text("Parlour Audio", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.musicEnabled,
                onClick = { onToggleMusic(!settings.musicEnabled) },
                modifier = Modifier.weight(1f),
                label = { Text("Music") },
                leadingIcon = {
                    Icon(
                        imageVector = if (settings.musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
            FilterChip(
                selected = settings.sfxEnabled,
                onClick = { onToggleSfx(!settings.sfxEnabled) },
                modifier = Modifier.weight(1f),
                label = { Text("Sound FX") },
                leadingIcon = {
                    Icon(
                        imageVector = if (settings.sfxEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }

        Text("Play Mode (starts fresh match)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlayMode.entries.forEach { mode ->
                PlayModeTile(
                    mode = mode,
                    selected = settings.playMode == mode,
                    onClick = { onSelectMode(mode) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (settings.playMode == PlayMode.VS_RIVAL) {
            Text("Opponent Across the Table", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RivalId.entries.forEach { rival ->
                    RivalLevelChip(
                        rival = rival,
                        selected = settings.selectedRivalId == rival,
                        onClick = { onSelectRival(rival) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Button(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Back to Table")
        }
        Spacer(Modifier.height(6.dp))
    }
}
