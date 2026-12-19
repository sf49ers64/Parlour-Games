package com.example.ui.boards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import kotlin.random.Random

@Composable
fun YahtzeeTableView(
    state: YahtzeeState,
    playMode: PlayMode,
    rival: RivalId,
    isRivalThinking: Boolean,
    onRoll: () -> Unit,
    onToggleHold: (Int) -> Unit,
    onSelectCategory: (YahtzeeCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    var isRollingDice by remember { mutableStateOf(false) }
    var lastAnimatedRoll by remember { mutableIntStateOf(state.rollCounter) }
    val displayedFaces = remember { mutableStateListOf(*state.dice.toTypedArray()) }
    val dieRotZ = remember { List(5) { Animatable(0f) } }
    val dieRotX = remember { List(5) { Animatable(0f) } }
    val dieRotY = remember { List(5) { Animatable(0f) } }
    val dieHopY = remember { List(5) { Animatable(0f) } }

    LaunchedEffect(state.rollCounter, state.dice) {
        if (state.rollCounter == 0) {
            lastAnimatedRoll = 0
            isRollingDice = false
            for (i in 0 until 5) {
                displayedFaces[i] = state.dice[i]
                dieRotZ[i].snapTo(0f)
                dieRotX[i].snapTo(0f)
                dieRotY[i].snapTo(0f)
                dieHopY[i].snapTo(0f)
            }
            return@LaunchedEffect
        }

        if (state.rollCounter > lastAnimatedRoll && state.rollsUsed > 0) {
            lastAnimatedRoll = state.rollCounter
            isRollingDice = true
            val targetDice = state.dice
            val rollingIndices = (0 until 5).filter { idx ->
                state.rollsUsed == 1 || !state.held[idx]
            }

            if (rollingIndices.isNotEmpty()) {
                val jobs = rollingIndices.map { idx ->
                    async {
                        val spinDir = if (Random.nextBoolean()) 1f else -1f
                        val fullTurns = if (Random.nextBoolean()) 360f else 720f
                        val tiltX = (Random.nextInt(18, 34) * if (Random.nextBoolean()) 1 else -1).toFloat()
                        val tiltY = (Random.nextInt(18, 34) * if (Random.nextBoolean()) 1 else -1).toFloat()
                        val durationMs = 360 + idx * 36 + Random.nextInt(0, 65)

                        dieRotZ[idx].snapTo(0f)
                        dieRotX[idx].snapTo(0f)
                        dieRotY[idx].snapTo(0f)
                        dieHopY[idx].snapTo(0f)

                        // Rapidly flip through random faces while spinning, decelerating before settling
                        val faceFlipJob = launch {
                            var elapsed = 0L
                            var stepDelay = 52L
                            while (elapsed < durationMs - 65) {
                                val current = displayedFaces[idx]
                                var nextFace = Random.nextInt(1, 7)
                                if (nextFace == current) nextFace = (nextFace % 6) + 1
                                displayedFaces[idx] = nextFace
                                delay(stepDelay)
                                elapsed += stepDelay
                                stepDelay = (stepDelay + 12L).coerceAtMost(105L)
                            }
                            displayedFaces[idx] = targetDice[idx]
                        }

                        // Coordinated 3D tumble + toss hop + spring settle
                        val spinJob = launch {
                            dieRotZ[idx].animateTo(
                                targetValue = spinDir * fullTurns,
                                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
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
                        val yawJob = launch {
                            dieRotY[idx].animateTo(tiltY, tween(durationMs / 2, easing = FastOutSlowInEasing))
                            dieRotY[idx].animateTo(
                                0f,
                                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                            )
                        }
                        val hopJob = launch {
                            val hopHeight = -(14f + Random.nextInt(0, 10))
                            dieHopY[idx].animateTo(hopHeight, tween(durationMs / 3, easing = FastOutSlowInEasing))
                            dieHopY[idx].animateTo(
                                0f,
                                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
                            )
                        }

                        faceFlipJob.join()
                        spinJob.join()
                        tiltJob.join()
                        yawJob.join()
                        hopJob.join()
                        displayedFaces[idx] = targetDice[idx]
                    }
                }
                jobs.awaitAll()
            }

            for (i in 0 until 5) {
                displayedFaces[i] = targetDice[i]
            }
            isRollingDice = false
        } else {
            for (i in 0 until 5) {
                displayedFaces[i] = state.dice[i]
            }
        }
    }

    val isHumanTurn = state.outcome == MatchOutcome.ONGOING &&
        !isRivalThinking &&
        !isRollingDice &&
        (playMode == PlayMode.PASS_AND_PLAY || state.turn == YahtzeePlayer.ONE)
    val canRoll = isHumanTurn && state.rollsUsed < 3
    val canHold = isHumanTurn && state.rollsUsed in 1..2
    val canScore = isHumanTurn && state.rollsUsed > 0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 540.dp)
            .testTag("yahtzee_table"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Mahogany & Felt Dice Rolling Tray
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            border = BorderStroke(2.5.dp, tableFinish.brassTrim.copy(alpha = 0.8f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(tableFinish.frameInner, tableFinish.frameOuter)))
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(Brush.verticalGradient(listOf(tableFinish.feltTop, tableFinish.feltBottom)))
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Round & rolls remaining header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ROUND ${state.roundNumber} / 13",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrassGoldBright,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Rolls:",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmSand
                        )
                        for (pip in 1..3) {
                            val remaining = pip <= state.rollsLeft
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (remaining) BrassGoldBright else ParlorEspresso.copy(alpha = 0.65f))
                                    .border(1.dp, BrassGold.copy(alpha = 0.6f), CircleShape)
                            )
                        }
                    }
                }

                // Five Tactile Ivory Dice
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (idx in 0 until 5) {
                        val value = displayedFaces[idx]
                        val isHeld = state.held[idx] && state.rollsUsed > 0
                        val isHintHold = !isRollingDice && state.hint?.holdIndices?.contains(idx) == true && state.hint.shouldRollAgain
                        val scale by animateFloatAsState(
                            targetValue = if (isHeld) 0.93f else 1f,
                            animationSpec = spring(stiffness = 400f),
                            label = "die_scale_$idx"
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .scale(scale)
                                .clickable(enabled = canHold) { onToggleHold(idx) }
                                .testTag("yahtzee_die_$idx"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .graphicsLayer {
                                        rotationZ = dieRotZ[idx].value
                                        rotationX = dieRotX[idx].value
                                        rotationY = dieRotY[idx].value
                                        translationY = dieHopY[idx].value * density
                                        cameraDistance = 12f * density
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = when {
                                            isHeld -> 2.4.dp
                                            isHintHold -> 2.2.dp
                                            else -> 1.dp
                                        },
                                        color = when {
                                            isHeld -> BrassGoldBright
                                            isHintHold -> HintGlow
                                            else -> Color(0xFF4A3624)
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    )
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawIvoryDie(
                                        value = value,
                                        isDimmed = state.rollsUsed == 0,
                                        isHeld = isHeld
                                    )
                                }
                            }

                            Surface(
                                color = when {
                                    isHeld -> BrassGold
                                    isHintHold -> HintGlow.copy(alpha = 0.25f)
                                    else -> Color.Transparent
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.height(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    if (isHeld) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Held die",
                                            tint = ParlorEspresso,
                                            modifier = Modifier.size(10.dp)
                                        )
                                        Text(
                                            text = "HOLD",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ParlorEspresso
                                        )
                                    } else if (isHintHold) {
                                        Text(
                                            text = "KEEP",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = HintGlow
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Roll Dice Primary Brass Button
                val highlightRollHint = state.hint?.shouldRollAgain == true
                Button(
                    onClick = onRoll,
                    enabled = canRoll,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("yahtzee_roll_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (highlightRollHint) HintGlow else BrassGold,
                        contentColor = ParlorEspresso,
                        disabledContainerColor = ParlorEspresso.copy(alpha = 0.55f),
                        disabledContentColor = WarmSand.copy(alpha = 0.5f)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Casino,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            isRollingDice -> "Rolling..."
                            isRivalThinking -> "${rival.displayName} is rolling..."
                            state.outcome != MatchOutcome.ONGOING -> "Match Complete"
                            state.rollsUsed == 0 -> "Roll Dice (3 Left)"
                            state.rollsLeft > 0 -> "Roll Unheld Dice (${state.rollsLeft} Left)"
                            else -> "Choose a Scorecard Row Below"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Vintage Two-Column Parlor Scorecard
        YahtzeeScorecardPanel(
            state = state,
            p1Header = if (playMode == PlayMode.VS_RIVAL) "YOU" else "P1",
            p2Header = if (playMode == PlayMode.VS_RIVAL) rival.displayName.substringBefore(" ").uppercase() else "P2",
            canScore = canScore,
            onSelectCategory = onSelectCategory
        )
    }
}

@Composable
private fun YahtzeeScorecardPanel(
    state: YahtzeeState,
    p1Header: String,
    p2Header: String,
    canScore: Boolean,
    onSelectCategory: (YahtzeeCategory) -> Unit
) {
    val upperCategories = YahtzeeCategory.entries.filter { it.isUpper }
    val lowerCategories = YahtzeeCategory.entries.filter { !it.isUpper }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ParlorMahogany.copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, BrassGold.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Scorecard Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PARLOUR SCORECARD",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrassGoldBright,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1.7f)
                )
                Text(
                    text = p1Header,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.turn == YahtzeePlayer.ONE) BrassGoldBright else WarmSand,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.65f)
                )
                Text(
                    text = p2Header,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.turn == YahtzeePlayer.TWO) BrassGoldBright else WarmSand,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = BrassGold.copy(alpha = 0.35f))

            // Upper Section Rows
            upperCategories.forEach { cat ->
                ScorecardCategoryRow(
                    category = cat,
                    state = state,
                    canScore = canScore,
                    onSelect = { onSelectCategory(cat) }
                )
            }

            // Upper Bonus Summary Row
            SummaryScoreRow(
                label = "Upper Bonus (63+)",
                p1Text = "${state.p1Card.upperSubtotal}/63" + if (state.p1Card.upperBonus > 0) " +35" else "",
                p2Text = "${state.p2Card.upperSubtotal}/63" + if (state.p2Card.upperBonus > 0) " +35" else "",
                accent = EmeraldBaizeLight
            )

            HorizontalDivider(
                color = BrassGold.copy(alpha = 0.35f),
                modifier = Modifier.padding(vertical = 4.dp)
            )

            // Lower Section Rows
            lowerCategories.forEach { cat ->
                ScorecardCategoryRow(
                    category = cat,
                    state = state,
                    canScore = canScore,
                    onSelect = { onSelectCategory(cat) }
                )
            }

            if (state.p1Card.yahtzeeBonuses > 0 || state.p2Card.yahtzeeBonuses > 0) {
                SummaryScoreRow(
                    label = "Yahtzee Bonus (+100)",
                    p1Text = "+${state.p1Card.yahtzeeBonuses * 100}",
                    p2Text = "+${state.p2Card.yahtzeeBonuses * 100}",
                    accent = HintGlow
                )
            }

            HorizontalDivider(
                color = BrassGold.copy(alpha = 0.55f),
                modifier = Modifier.padding(vertical = 4.dp)
            )

            // Grand Total Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GRAND TOTAL",
                    style = MaterialTheme.typography.titleSmall,
                    color = BrassGoldBright,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1.7f)
                )
                Text(
                    text = state.p1Card.grandTotal.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.65f)
                )
                Text(
                    text = state.p2Card.grandTotal.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.65f)
                )
            }
        }
    }
}

@Composable
private fun ScorecardCategoryRow(
    category: YahtzeeCategory,
    state: YahtzeeState,
    canScore: Boolean,
    onSelect: () -> Unit
) {
    val activeCard = state.activeCard
    val isAvailableForActive = canScore && category !in activeCard.scores
    val previewScore = if (isAvailableForActive) YahtzeeEngine.scoreForCategory(state.dice, category, state.activeCard) else null
    val isHinted = state.hint?.recommendedCategory == category && state.hint.shouldRollAgain.not()
    val isLastScored = state.lastScoredCategory == category

    val p1Val = state.p1Card.scores[category]
    val p2Val = state.p2Card.scores[category]

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    isHinted -> HintGlow.copy(alpha = 0.24f)
                    isAvailableForActive && (previewScore ?: 0) > 0 -> EmeraldBaizeDeep.copy(alpha = 0.55f)
                    isLastScored -> BrassGoldContainer.copy(alpha = 0.35f)
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (isHinted) 1.5.dp else 0.dp,
                color = if (isHinted) HintGlow else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(enabled = isAvailableForActive, onClick = onSelect)
            .padding(horizontal = 8.dp, vertical = 7.dp)
            .testTag("yahtzee_cat_${category.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1.7f)) {
            Text(
                text = category.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isAvailableForActive) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isAvailableForActive) WarmIvory else WarmSand.copy(alpha = 0.78f)
            )
        }

        // Player 1 Cell
        ScoreCellText(
            fixedScore = p1Val,
            previewScore = if (state.turn == YahtzeePlayer.ONE) previewScore else null,
            modifier = Modifier.weight(0.65f)
        )

        // Player 2 / Rival Cell
        ScoreCellText(
            fixedScore = p2Val,
            previewScore = if (state.turn == YahtzeePlayer.TWO) previewScore else null,
            modifier = Modifier.weight(0.65f)
        )
    }
}

@Composable
private fun ScoreCellText(
    fixedScore: Int?,
    previewScore: Int?,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when {
            fixedScore != null -> {
                Text(
                    text = fixedScore.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = WarmIvory
                )
            }
            previewScore != null -> {
                Surface(
                    color = if (previewScore > 0) LegalMoveGlow.copy(alpha = 0.24f) else CrimsonContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (previewScore > 0) LegalMoveGlow else CrimsonVelvet.copy(alpha = 0.65f)
                    )
                ) {
                    Text(
                        text = if (previewScore > 0) "+$previewScore" else "0",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (previewScore > 0) LegalMoveGlow else Color(0xFFFFB4AB),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            else -> {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmSand.copy(alpha = 0.35f)
                )
            }
        }
    }
}

@Composable
private fun SummaryScoreRow(
    label: String,
    p1Text: String,
    p2Text: String,
    accent: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1.7f)
        )
        Text(
            text = p1Text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(0.65f)
        )
        Text(
            text = p2Text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(0.65f)
        )
    }
}

internal fun DrawScope.drawIvoryDie(
    value: Int,
    isDimmed: Boolean = false,
    isHeld: Boolean = false
) {
    val w = size.width
    val h = size.height
    val corner = w * 0.20f

    // Warm ivory die body with subtle bevel gradient
    val topColor = when {
        isDimmed -> Color(0xFFD2C4AD)
        isHeld -> Color(0xFFFFF6DC)
        else -> Color(0xFFFFFBF0)
    }
    val bottomColor = when {
        isDimmed -> Color(0xFFB3A287)
        isHeld -> Color(0xFFE7CE92)
        else -> PieceIvoryShade
    }

    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(topColor, bottomColor),
            start = Offset.Zero,
            end = Offset(w, h)
        ),
        topLeft = Offset.Zero,
        size = Size(w, h),
        cornerRadius = CornerRadius(corner, corner)
    )

    drawRoundRect(
        color = Color.White.copy(alpha = 0.45f),
        topLeft = Offset(2f, 2f),
        size = Size(w - 4f, h - 4f),
        cornerRadius = CornerRadius(corner - 2f, corner - 2f),
        style = Stroke(width = 1.6f)
    )

    val pipColor = if (value == 1) PieceCrimson else PieceObsidian
    val pipAlpha = if (isDimmed) 0.45f else 1f
    val r = w * 0.095f
    val c1 = w * 0.27f
    val c2 = w * 0.50f
    val c3 = w * 0.73f

    val coords: List<Pair<Float, Float>> = when (value) {
        1 -> listOf(c2 to c2)
        2 -> listOf(c1 to c1, c3 to c3)
        3 -> listOf(c1 to c1, c2 to c2, c3 to c3)
        4 -> listOf(c1 to c1, c3 to c1, c1 to c3, c3 to c3)
        5 -> listOf(c1 to c1, c3 to c1, c2 to c2, c1 to c3, c3 to c3)
        else -> listOf(c1 to c1, c3 to c1, c1 to c2, c3 to c2, c1 to c3, c3 to c3)
    }

    coords.forEach { (px, py) ->
        val radius = if (value == 1) r * 1.28f else r
        drawCircle(
            color = pipColor.copy(alpha = pipAlpha),
            radius = radius,
            center = Offset(px, py)
        )
    }
}
