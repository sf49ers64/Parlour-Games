package com.example.ui.boards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.*
import com.example.model.MatchOutcome
import com.example.model.PlayMode
import com.example.model.RivalId
import com.example.ui.theme.*
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.random.Random

@Composable
fun BackgammonBoardView(
    state: BackgammonState,
    playMode: PlayMode,
    rival: RivalId,
    isRivalThinking: Boolean,
    onRollDice: () -> Unit,
    onTargetTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    val textMeasurer = rememberTextMeasurer()
    val monoFont = JetBrainsMonoFont

    // Dice tumble animation on each new roll
    var isRollingDice by remember { mutableStateOf(false) }
    var lastAnimatedRoll by remember { mutableIntStateOf(state.rollCounter) }
    val displayedDice = remember {
        mutableStateListOf(
            state.rolledDice.getOrElse(0) { 6 },
            state.rolledDice.getOrElse(1) { 4 }
        )
    }
    val dieRotZ = remember { List(2) { Animatable(0f) } }
    val dieRotX = remember { List(2) { Animatable(0f) } }
    val dieHopY = remember { List(2) { Animatable(0f) } }

    LaunchedEffect(state.rollCounter, state.rolledDice) {
        if (state.rollCounter == 0) {
            lastAnimatedRoll = 0
            isRollingDice = false
            displayedDice[0] = 6
            displayedDice[1] = 4
            for (i in 0..1) {
                dieRotZ[i].snapTo(0f)
                dieRotX[i].snapTo(0f)
                dieHopY[i].snapTo(0f)
            }
            return@LaunchedEffect
        }

        if (state.rollCounter > lastAnimatedRoll && state.rolledDice.size >= 2) {
            lastAnimatedRoll = state.rollCounter
            isRollingDice = true
            val targets = state.rolledDice
            val jobs = (0..1).map { idx ->
                async {
                    val spinDir = if (Random.nextBoolean()) 1f else -1f
                    val fullTurns = if (Random.nextBoolean()) 360f else 540f
                    val tiltX = (Random.nextInt(18, 32) * if (Random.nextBoolean()) 1 else -1).toFloat()
                    val durationMs = 340 + idx * 45

                    dieRotZ[idx].snapTo(0f)
                    dieRotX[idx].snapTo(0f)
                    dieHopY[idx].snapTo(0f)

                    val faceJob = launch {
                        var elapsed = 0L
                        var step = 50L
                        while (elapsed < durationMs - 60) {
                            var next = Random.nextInt(1, 7)
                            if (next == displayedDice[idx]) next = (next % 6) + 1
                            displayedDice[idx] = next
                            delay(step)
                            elapsed += step
                            step = (step + 12L).coerceAtMost(95L)
                        }
                        displayedDice[idx] = targets[idx]
                    }
                    val spinJob = launch {
                        dieRotZ[idx].animateTo(
                            spinDir * fullTurns,
                            tween(durationMs, easing = FastOutSlowInEasing)
                        )
                        dieRotZ[idx].snapTo(0f)
                    }
                    val tiltJob = launch {
                        dieRotX[idx].animateTo(tiltX, tween(durationMs / 2, easing = FastOutSlowInEasing))
                        dieRotX[idx].animateTo(
                            0f,
                            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                        )
                    }
                    val hopJob = launch {
                        dieHopY[idx].animateTo(-12f, tween(durationMs / 3, easing = FastOutSlowInEasing))
                        dieHopY[idx].animateTo(
                            0f,
                            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                        )
                    }

                    faceJob.join()
                    spinJob.join()
                    tiltJob.join()
                    hopJob.join()
                    displayedDice[idx] = targets[idx]
                }
            }
            jobs.awaitAll()
            isRollingDice = false
        } else if (state.rolledDice.size >= 2) {
            displayedDice[0] = state.rolledDice[0]
            displayedDice[1] = state.rolledDice[1]
        }
    }

    val legalMoves = remember(state) { BackgammonEngine.legalMoves(state) }
    val legalSources = remember(legalMoves) { legalMoves.map { it.fromPoint }.toSet() }
    val selectedTargets = remember(state.selectedFrom, legalMoves) {
        state.selectedFrom?.let { src ->
            legalMoves.filter { it.fromPoint == src }.associateBy { it.toPoint }
        } ?: emptyMap()
    }
    val canBearOffSelected = BackgammonEngine.BEAR_OFF_INDEX in selectedTargets

    val isHumanTurn = state.outcome == MatchOutcome.ONGOING &&
        !isRivalThinking &&
        !isRollingDice &&
        (playMode == PlayMode.PASS_AND_PLAY || state.turn == BackgammonColor.WHITE)

    val canRoll = isHumanTurn && state.needsRoll

    // Determine whether each displayed die still has unused moves
    val dieUsedFlags = remember(state.rolledDice, state.remainingDice, isRollingDice) {
        if (isRollingDice || state.rolledDice.size < 2) {
            listOf(false, false)
        } else if (state.rolledDice[0] == state.rolledDice[1]) {
            val rem = state.remainingDice.size
            listOf(rem == 0, rem <= 1)
        } else {
            val remList = state.remainingDice.toMutableList()
            val d0Avail = remList.remove(state.rolledDice[0])
            val d1Avail = remList.remove(state.rolledDice[1])
            listOf(!d0Avail, !d1Avail)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 540.dp)
            .testTag("backgammon_table"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Dice & Action Control Strip
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ParlorMahogany.copy(alpha = 0.92f),
            border = BorderStroke(1.2.dp, tableFinish.brassTrim.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Two tumbling ivory dice
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (idx in 0..1) {
                        val isUsed = state.rolledDice.isNotEmpty() && dieUsedFlags[idx]
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .graphicsLayer {
                                    rotationZ = dieRotZ[idx].value
                                    rotationX = dieRotX[idx].value
                                    translationY = dieHopY[idx].value * density
                                    cameraDistance = 12f * density
                                }
                                .clip(RoundedCornerShape(9.dp))
                                .border(
                                    width = if (!isUsed && state.remainingDice.isNotEmpty()) 1.8.dp else 1.dp,
                                    color = if (!isUsed && state.remainingDice.isNotEmpty()) BrassGoldBright else Color(0xFF4A3624),
                                    shape = RoundedCornerShape(9.dp)
                                )
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawIvoryDie(
                                    value = displayedDice[idx],
                                    isDimmed = state.rolledDice.isEmpty() || isUsed
                                )
                            }
                        }
                    }
                }

                // Remaining dice / Roll button / Bear Off shortcut
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    when {
                        canRoll -> {
                            Button(
                                onClick = onRollDice,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .testTag("backgammon_roll_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrassGold,
                                    contentColor = ParlorEspresso
                                )
                            ) {
                                Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Roll Dice", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                        canBearOffSelected && isHumanTurn -> {
                            Button(
                                onClick = { onTargetTap(BackgammonEngine.BEAR_OFF_INDEX) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .testTag("backgammon_bear_off_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LegalMoveGlow,
                                    contentColor = ParlorEspresso
                                )
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Bear Off Checker", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                        else -> {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = when {
                                        isRollingDice -> "Rolling..."
                                        isRivalThinking -> "${rival.displayName} is moving..."
                                        state.outcome != MatchOutcome.ONGOING -> "Match Complete"
                                        state.remainingDice.isNotEmpty() -> "Moves Left: ${state.remainingDice.joinToString(" · ")}"
                                        else -> "Ready to Roll"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = BrassGoldBright,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Pips: ${state.pipCount(BackgammonColor.WHITE)} vs ${state.pipCount(BackgammonColor.CRIMSON)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmSand
                                )
                            }
                        }
                    }
                }
            }
        }

        // Mahogany & Felt 24-Point Backgammon Case
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.18f)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(tableFinish.frameInner, tableFinish.frameOuter)))
                .border(2.5.dp, tableFinish.brassTrim.copy(alpha = 0.82f), RoundedCornerShape(20.dp))
                .padding(9.dp)
                .testTag("backgammon_board")
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .pointerInput(state, isHumanTurn) {
                        detectTapGestures { offset ->
                            if (!isHumanTurn || state.needsRoll) return@detectTapGestures
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val barW = w * 0.088f
                            val trayW = w * 0.088f
                            val playW = w - barW - trayW
                            val pointW = playW / 12f
                            val barLeft = pointW * 6f
                            val barRight = barLeft + barW
                            val trayLeft = w - trayW

                            val tappedIndex = when {
                                offset.x >= trayLeft -> BackgammonEngine.BEAR_OFF_INDEX
                                offset.x in barLeft..barRight -> BackgammonEngine.BAR_INDEX
                                else -> {
                                    val col = if (offset.x < barLeft) {
                                        (offset.x / pointW).toInt().coerceIn(0, 5)
                                    } else {
                                        6 + ((offset.x - barRight) / pointW).toInt().coerceIn(0, 5)
                                    }
                                    val isTop = offset.y < h * 0.5f
                                    if (isTop) 12 + col else 11 - col
                                }
                            }
                            onTargetTap(tappedIndex)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val barW = w * 0.088f
                val trayW = w * 0.088f
                val playW = w - barW - trayW
                val pointW = playW / 12f
                val barLeft = pointW * 6f
                val barRight = barLeft + barW
                val trayLeft = w - trayW
                val triH = h * 0.42f

                // 1. Felt interior background
                drawRect(
                    brush = Brush.verticalGradient(listOf(tableFinish.feltTop, tableFinish.feltBottom)),
                    topLeft = Offset.Zero,
                    size = Size(trayLeft, h)
                )

                // Subtle center horizontal felt seam
                drawLine(
                    color = tableFinish.brassTrim.copy(alpha = 0.22f),
                    start = Offset(0f, h * 0.5f),
                    end = Offset(trayLeft, h * 0.5f),
                    strokeWidth = 1.4f
                )

                // 2. Central mahogany bar with brass hinges
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(tableFinish.frameOuter, tableFinish.frameInner, tableFinish.frameOuter),
                        startX = barLeft,
                        endX = barRight
                    ),
                    topLeft = Offset(barLeft, 0f),
                    size = Size(barW, h)
                )
                drawLine(
                    color = tableFinish.brassTrim.copy(alpha = 0.65f),
                    start = Offset(barLeft, 0f),
                    end = Offset(barLeft, h),
                    strokeWidth = 2f
                )
                drawLine(
                    color = tableFinish.brassTrim.copy(alpha = 0.65f),
                    start = Offset(barRight, 0f),
                    end = Offset(barRight, h),
                    strokeWidth = 2f
                )
                // Decorative brass hinges
                for (hingeY in listOf(h * 0.14f, h * 0.86f)) {
                    drawRoundRect(
                        color = BrassGold.copy(alpha = 0.72f),
                        topLeft = Offset(barLeft + barW * 0.22f, hingeY - 5f),
                        size = Size(barW * 0.56f, 10f),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                }

                // Highlight bar if it's selected or a mandatory source
                val barIsSelected = state.selectedFrom == BackgammonEngine.BAR_INDEX
                val barIsSource = BackgammonEngine.BAR_INDEX in legalSources
                val barIsHint = state.hintMove?.fromPoint == BackgammonEngine.BAR_INDEX
                if (barIsSelected || barIsHint || barIsSource) {
                    drawRect(
                        color = when {
                            barIsHint -> HintGlow.copy(alpha = 0.35f)
                            barIsSelected -> BrassGoldBright.copy(alpha = 0.34f)
                            else -> LegalMoveGlow.copy(alpha = 0.18f)
                        },
                        topLeft = Offset(barLeft + 2f, 2f),
                        size = Size(barW - 4f, h - 4f),
                        style = Stroke(width = 3.5f)
                    )
                }

                // 3. Right-hand recessed Bear-Off Tray
                drawRect(
                    color = ParlorEspresso.copy(alpha = 0.92f),
                    topLeft = Offset(trayLeft, 0f),
                    size = Size(trayW, h)
                )
                drawLine(
                    color = tableFinish.brassTrim.copy(alpha = 0.7f),
                    start = Offset(trayLeft, 0f),
                    end = Offset(trayLeft, h),
                    strokeWidth = 2.2f
                )
                drawLine(
                    color = tableFinish.brassTrim.copy(alpha = 0.45f),
                    start = Offset(trayLeft, h * 0.5f),
                    end = Offset(w, h * 0.5f),
                    strokeWidth = 1.6f
                )

                val trayHint = state.hintMove?.toPoint == BackgammonEngine.BEAR_OFF_INDEX
                if (canBearOffSelected || trayHint) {
                    val isWhiteTurn = state.turn == BackgammonColor.WHITE
                    val trayTop = if (isWhiteTurn) h * 0.5f + 3f else 3f
                    drawRoundRect(
                        color = (if (trayHint) HintGlow else LegalMoveGlow).copy(alpha = 0.28f),
                        topLeft = Offset(trayLeft + 3f, trayTop),
                        size = Size(trayW - 6f, h * 0.5f - 6f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = if (trayHint) HintGlow else LegalMoveGlow,
                        topLeft = Offset(trayLeft + 3f, trayTop),
                        size = Size(trayW - 6f, h * 0.5f - 6f),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = Stroke(width = 3f)
                    )
                    drawCenteredLabel(
                        textMeasurer = textMeasurer,
                        text = "OFF",
                        center = Offset(trayLeft + trayW * 0.5f, if (isWhiteTurn) h * 0.75f else h * 0.25f),
                        color = WarmIvory,
                        fontSizeSp = 9f,
                        fontFamily = monoFont
                    )
                }

                // Draw borne-off stacked slices in tray (Obsidian top half, Ivory bottom half)
                drawBorneOffRack(
                    count = state.crimsonBorneOff,
                    isWhite = false,
                    left = trayLeft + 4f,
                    top = 6f,
                    width = trayW - 8f,
                    height = h * 0.5f - 12f,
                    fromTop = true
                )
                drawBorneOffRack(
                    count = state.whiteBorneOff,
                    isWhite = true,
                    left = trayLeft + 4f,
                    top = h * 0.5f + 6f,
                    width = trayW - 8f,
                    height = h * 0.5f - 12f,
                    fromTop = false
                )

                // 4. Draw all 24 triangles & checkers
                val checkerRadius = (pointW * 0.43f).coerceAtMost(h * 0.044f)

                for (pt in 0..23) {
                    val isTop = pt >= 12
                    val col = if (isTop) pt - 12 else 11 - pt
                    val xLeft = if (col < 6) col * pointW else barRight + (col - 6) * pointW
                    val xCenter = xLeft + pointW * 0.5f
                    val baseY = if (isTop) 0f else h
                    val tipY = if (isTop) triH else h - triH

                    val isLightTri = pt % 2 == 1
                    val triColor = if (isLightTri) Color(0xFFD8BE94) else Color(0xFF7A282B)

                    val triPath = Path().apply {
                        moveTo(xLeft + 1.2f, baseY)
                        lineTo(xLeft + pointW - 1.2f, baseY)
                        lineTo(xCenter, tipY)
                        close()
                    }
                    drawPath(triPath, color = triColor)
                    drawPath(triPath, color = Color.Black.copy(alpha = 0.24f), style = Stroke(width = 1.2f))

                    // Point selection / hint / lastMove / legal target highlights
                    val isSelected = state.selectedFrom == pt
                    val targetMove = selectedTargets[pt]
                    val isHintSrc = state.hintMove?.fromPoint == pt
                    val isHintDst = state.hintMove?.toPoint == pt
                    val isLastDst = state.lastMove?.toPoint == pt

                    if (isSelected || isHintSrc || isHintDst) {
                        val glowColor = if (isHintSrc || isHintDst) HintGlow else BrassGoldBright
                        drawPath(triPath, color = glowColor.copy(alpha = 0.34f))
                        drawPath(triPath, color = glowColor, style = Stroke(width = 3.2f))
                    } else if (isLastDst) {
                        drawPath(triPath, color = BrassGoldBright.copy(alpha = 0.20f))
                    } else if (state.selectedFrom == null && pt in legalSources && isHumanTurn) {
                        // Subtle brass pip showing playable checker points
                        val dotY = if (isTop) 7f else h - 7f
                        drawCircle(
                            color = BrassGoldBright.copy(alpha = 0.78f),
                            radius = 3.4f,
                            center = Offset(xCenter, dotY)
                        )
                    }

                    // Draw stacked checkers on this point
                    val rawCount = state.points[pt]
                    val count = abs(rawCount)
                    val isWhiteStack = rawCount > 0
                    val visibleCount = count.coerceAtMost(5)
                    val stepY = checkerRadius * 1.82f

                    for (i in 0 until visibleCount) {
                        val cy = if (isTop) {
                            checkerRadius + 4f + i * stepY
                        } else {
                            h - checkerRadius - 4f - i * stepY
                        }
                        val isTopmost = i == visibleCount - 1
                        drawBackgammonChecker(
                            center = Offset(xCenter, cy),
                            radius = checkerRadius,
                            isWhite = isWhiteStack,
                            isHighlighted = isTopmost && (isSelected || isHintSrc)
                        )
                        if (isTopmost && count > 5) {
                            drawCenteredLabel(
                                textMeasurer = textMeasurer,
                                text = count.toString(),
                                center = Offset(xCenter, cy),
                                color = if (isWhiteStack) ParlorEspresso else WarmIvory,
                                fontSizeSp = 9.5f,
                                fontFamily = monoFont
                            )
                        }
                    }

                    // Draw legal target landing beacon
                    if (targetMove != null) {
                        val beaconIdx = visibleCount.coerceAtMost(4)
                        val beaconY = if (isTop) {
                            (checkerRadius + 4f + beaconIdx * stepY).coerceAtMost(triH)
                        } else {
                            (h - checkerRadius - 4f - beaconIdx * stepY).coerceAtLeast(h - triH)
                        }
                        val beaconColor = if (targetMove.isHit) Color(0xFFFF6B6B) else LegalMoveGlow
                        drawCircle(
                            color = beaconColor.copy(alpha = 0.34f),
                            radius = checkerRadius * 0.92f,
                            center = Offset(xCenter, beaconY)
                        )
                        drawCircle(
                            color = beaconColor,
                            radius = checkerRadius * 0.92f,
                            center = Offset(xCenter, beaconY),
                            style = Stroke(width = 3f)
                        )
                        drawCenteredLabel(
                            textMeasurer = textMeasurer,
                            text = targetMove.dieUsed.toString(),
                            center = Offset(xCenter, beaconY),
                            color = WarmIvory,
                            fontSizeSp = 9.5f,
                            fontFamily = monoFont
                        )
                    }
                }

                // 5. Draw captured checkers resting on the central bar
                val barCenterX = barLeft + barW * 0.5f
                if (state.whiteBar > 0) {
                    val shown = state.whiteBar.coerceAtMost(3)
                    for (i in 0 until shown) {
                        val cy = h * 0.36f - i * checkerRadius * 1.45f
                        drawBackgammonChecker(
                            center = Offset(barCenterX, cy),
                            radius = checkerRadius * 0.92f,
                            isWhite = true,
                            isHighlighted = state.turn == BackgammonColor.WHITE && i == shown - 1
                        )
                        if (i == shown - 1 && state.whiteBar > 1) {
                            drawCenteredLabel(
                                textMeasurer = textMeasurer,
                                text = state.whiteBar.toString(),
                                center = Offset(barCenterX, cy),
                                color = ParlorEspresso,
                                fontSizeSp = 9.5f,
                                fontFamily = monoFont
                            )
                        }
                    }
                }
                if (state.crimsonBar > 0) {
                    val shown = state.crimsonBar.coerceAtMost(3)
                    for (i in 0 until shown) {
                        val cy = h * 0.64f + i * checkerRadius * 1.45f
                        drawBackgammonChecker(
                            center = Offset(barCenterX, cy),
                            radius = checkerRadius * 0.92f,
                            isWhite = false,
                            isHighlighted = state.turn == BackgammonColor.CRIMSON && i == shown - 1
                        )
                        if (i == shown - 1 && state.crimsonBar > 1) {
                            drawCenteredLabel(
                                textMeasurer = textMeasurer,
                                text = state.crimsonBar.toString(),
                                center = Offset(barCenterX, cy),
                                color = WarmIvory,
                                fontSizeSp = 9.5f,
                                fontFamily = monoFont
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawBackgammonChecker(
    center: Offset,
    radius: Float,
    isWhite: Boolean,
    isHighlighted: Boolean
) {
    val mainColor = if (isWhite) PieceIvory else PieceObsidian
    val darkEdge = if (isWhite) PieceIvoryShade else PieceObsidianEdge
    val sheen = if (isWhite) Color.White else PieceObsidianSheen

    drawCircle(
        color = Color.Black.copy(alpha = 0.38f),
        radius = radius * 1.03f,
        center = Offset(center.x, center.y + radius * 0.14f)
    )
    if (isHighlighted) {
        drawCircle(
            color = BrassGoldBright,
            radius = radius * 1.15f,
            center = center,
            style = Stroke(width = 3.2f)
        )
    }
    drawCircle(color = darkEdge, radius = radius, center = center)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(sheen, mainColor, darkEdge),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
            radius = radius * 1.35f
        ),
        radius = radius * 0.88f,
        center = center
    )
    drawCircle(
        color = (if (isWhite) Color(0xFF9C896C) else Color.White).copy(alpha = 0.24f),
        radius = radius * 0.62f,
        center = center,
        style = Stroke(width = 1.6f)
    )
}

private fun DrawScope.drawBorneOffRack(
    count: Int,
    isWhite: Boolean,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    fromTop: Boolean
) {
    if (count <= 0) return
    val slotH = (height / 16f).coerceAtLeast(3.5f)
    val chipH = (slotH * 0.78f).coerceAtLeast(2.5f)
    val mainColor = if (isWhite) PieceIvory else PieceObsidian
    val rimColor = if (isWhite) PieceIvoryShade else PieceObsidianHighlight

    for (i in 0 until count.coerceAtMost(15)) {
        val y = if (fromTop) {
            top + i * slotH
        } else {
            top + height - (i + 1) * slotH
        }
        drawRoundRect(
            color = mainColor,
            topLeft = Offset(left, y),
            size = Size(width, chipH),
            cornerRadius = CornerRadius(2.5f, 2.5f)
        )
        drawRoundRect(
            color = rimColor,
            topLeft = Offset(left, y),
            size = Size(width, chipH),
            cornerRadius = CornerRadius(2.5f, 2.5f),
            style = Stroke(width = 0.8f)
        )
    }
}
