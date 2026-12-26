package com.example.ui.boards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.*
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Composable
fun CheckersBoardView(
    state: CheckersState,
    onCellTap: (GridPos) -> Unit,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    val legalMoves = remember(state) { CheckersEngine.legalMoves(state) }
    val selectedTargets = remember(state.selected, legalMoves) {
        state.selected?.let { sel -> legalMoves.filter { it.from == sel }.map { it.to }.toSet() } ?: emptySet()
    }
    val mandatorySources = remember(legalMoves) {
        // Only ring the pieces that must jump when jumps are compulsory.
        if (state.forcedJumps && legalMoves.any { it.captured != null }) legalMoves.map { it.from }.toSet()
        else emptySet()
    }

    // Animate piece slides and high-arc jumps over captured pieces
    val moveAnim = remember { Animatable(1f) }
    var lastAnimatedCounter by remember { mutableIntStateOf(state.moveCounter) }
    var activeAnimMove by remember { mutableStateOf<CheckersMove?>(null) }

    LaunchedEffect(state.moveCounter) {
        if (state.moveCounter > lastAnimatedCounter && state.lastMove != null) {
            lastAnimatedCounter = state.moveCounter
            val move = state.lastMove
            activeAnimMove = move
            moveAnim.snapTo(0f)
            val durationMs = if (move.captured != null) 420 else 210
            moveAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
            )
            activeAnimMove = null
        } else {
            lastAnimatedCounter = state.moveCounter
            activeAnimMove = null
            moveAnim.snapTo(1f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(tableFinish.frameInner, tableFinish.frameOuter)))
            .border(2.5.dp, tableFinish.brassTrim.copy(alpha = 0.75f), RoundedCornerShape(18.dp))
            .padding(10.dp)
            .testTag("checkers_board")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
                .pointerInput(state) {
                    detectTapGestures { offset ->
                        val cell = size.width / 8f
                        val col = (offset.x / cell).toInt().coerceIn(0, 7)
                        val row = (offset.y / cell).toInt().coerceIn(0, 7)
                        onCellTap(GridPos(row, col))
                    }
                }
        ) {
            val cell = size.width / 8f
            val animP = moveAnim.value
            val animatingMove = if (animP < 1f) activeAnimMove else null

            // 1. Draw board squares, highlights, and stationary checkers
            for (r in 0 until 8) {
                for (c in 0 until 8) {
                    val pos = GridPos(r, c)
                    val isDark = (r + c) % 2 == 1
                    var sqColor = if (isDark) WalnutSquare else MapleSquare
                    if (state.lastMove?.from == pos || state.lastMove?.to == pos) {
                        sqColor = if (isDark) Color(0xFF9E7037) else MapleSquare
                    }
                    drawRect(
                        color = sqColor,
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell, cell)
                    )

                    if (state.selected == pos) {
                        drawRect(
                            color = BrassGoldBright.copy(alpha = 0.42f),
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell, cell)
                        )
                    }

                    if (state.hintMove?.from == pos || state.hintMove?.to == pos) {
                        drawRect(
                            color = HintGlow.copy(alpha = 0.45f),
                            topLeft = Offset(c * cell + 2f, r * cell + 2f),
                            size = Size(cell - 4f, cell - 4f),
                            style = Stroke(width = 5f)
                        )
                    }

                    if (pos in selectedTargets) {
                        drawCircle(
                            color = LegalMoveGlow.copy(alpha = 0.85f),
                            radius = cell * 0.19f,
                            center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell)
                        )
                    }

                    // Skip the destination piece while it is still mid-flight
                    if (animatingMove != null && animatingMove.to == pos) continue

                    val piece = state.board[r][c]
                    if (piece != null) {
                        drawCheckerDisc(
                            center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                            radius = cell * 0.39f,
                            piece = piece,
                            isSelected = state.selected == pos,
                            isMandatory = pos in mandatorySources && state.selected == null
                        )
                    }
                }
            }

            // 2. Draw jump/slide animation on top so jumping pieces visibly leap OVER opponent pieces
            if (animatingMove != null) {
                val movedPiece = state.board[animatingMove.to.row][animatingMove.to.col]
                if (movedPiece != null) {
                    val isJump = animatingMove.captured != null

                    // Show the captured opponent checker underneath, fading out as the jumper clears it
                    animatingMove.captured?.let { capPos ->
                        val capFade = if (animP < 0.52f) {
                            1f
                        } else {
                            (1f - (animP - 0.52f) / 0.48f).coerceIn(0f, 1f)
                        }
                        if (capFade > 0.02f) {
                            val capOwner = if (movedPiece.owner == CheckersOwner.RED) {
                                CheckersOwner.BLACK
                            } else {
                                CheckersOwner.RED
                            }
                            val capCenter = Offset((capPos.col + 0.5f) * cell, (capPos.row + 0.5f) * cell)
                            drawCheckerDisc(
                                center = capCenter,
                                radius = cell * 0.39f * (0.68f + 0.32f * capFade),
                                piece = CheckerPiece(owner = capOwner, isKing = false),
                                isSelected = false,
                                isMandatory = false,
                                alpha = capFade
                            )
                        }
                    }

                    // Compute interpolated ground position and parabolic jump arc
                    val fromX = (animatingMove.from.col + 0.5f) * cell
                    val fromY = (animatingMove.from.row + 0.5f) * cell
                    val toX = (animatingMove.to.col + 0.5f) * cell
                    val toY = (animatingMove.to.row + 0.5f) * cell

                    val groundX = fromX + (toX - fromX) * animP
                    val groundY = fromY + (toY - fromY) * animP
                    val arc = sin(animP * PI.toFloat()).coerceAtLeast(0f)

                    val liftY = if (isJump) arc * cell * 0.82f else arc * cell * 0.14f
                    val scaleBoost = if (isJump) 1f + arc * 0.25f else 1f + arc * 0.05f
                    val baseRadius = cell * 0.39f

                    // Cast ground shadow along the board surface to accentuate height over the jumped piece
                    drawCircle(
                        color = Color.Black.copy(alpha = (0.38f - arc * 0.16f).coerceIn(0.14f, 0.40f)),
                        radius = baseRadius * (1.02f + arc * 0.08f),
                        center = Offset(groundX + arc * cell * 0.08f, groundY + baseRadius * 0.16f + arc * cell * 0.10f)
                    )

                    drawCheckerDisc(
                        center = Offset(groundX, groundY - liftY),
                        radius = baseRadius * scaleBoost,
                        piece = movedPiece,
                        isSelected = false,
                        isMandatory = false,
                        drawShadow = false
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawCheckerDisc(
    center: Offset,
    radius: Float,
    piece: CheckerPiece,
    isSelected: Boolean,
    isMandatory: Boolean,
    alpha: Float = 1f,
    drawShadow: Boolean = true
) {
    val mainColor = (if (piece.owner == CheckersOwner.RED) PieceCrimson else PieceObsidian).copy(alpha = alpha)
    val darkEdge = (if (piece.owner == CheckersOwner.RED) PieceCrimsonDark else Color(0xFF0E0C0B)).copy(alpha = alpha)
    val sheen = (if (piece.owner == CheckersOwner.RED) Color(0xFFE97070) else PieceObsidianHighlight).copy(alpha = alpha)

    if (drawShadow) {
        drawCircle(
            color = Color.Black.copy(alpha = 0.4f * alpha),
            radius = radius * 1.02f,
            center = Offset(center.x, center.y + radius * 0.14f)
        )
    }

    if (isSelected || isMandatory) {
        drawCircle(
            color = (if (isSelected) BrassGoldBright else LegalMoveGlow).copy(alpha = alpha),
            radius = radius * 1.12f,
            center = center,
            style = Stroke(width = 4.5f)
        )
    }

    // Outer rim
    drawCircle(color = darkEdge, radius = radius, center = center)
    // Top face
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(sheen, mainColor, darkEdge),
            center = Offset(center.x - radius * 0.28f, center.y - radius * 0.28f),
            radius = radius * 1.3f
        ),
        radius = radius * 0.90f,
        center = center
    )
    // Turned wood ridges
    drawCircle(
        color = Color.White.copy(alpha = 0.18f * alpha),
        radius = radius * 0.68f,
        center = center,
        style = Stroke(width = 2.2f)
    )

    if (piece.isKing) {
        val cw = radius * 0.62f
        val ch = radius * 0.44f
        val path = Path().apply {
            moveTo(center.x - cw * 0.55f, center.y + ch * 0.45f)
            lineTo(center.x - cw * 0.65f, center.y - ch * 0.35f)
            lineTo(center.x - cw * 0.20f, center.y + ch * 0.05f)
            lineTo(center.x, center.y - ch * 0.55f)
            lineTo(center.x + cw * 0.20f, center.y + ch * 0.05f)
            lineTo(center.x + cw * 0.65f, center.y - ch * 0.35f)
            lineTo(center.x + cw * 0.55f, center.y + ch * 0.45f)
            close()
        }
        drawPath(path, color = BrassGoldBright.copy(alpha = alpha))
        drawPath(path, color = BrassGoldDeep.copy(alpha = alpha), style = Stroke(width = 1.6f))
    }
}

@Composable
fun ReversiBoardView(
    state: ReversiState,
    showCoordinates: Boolean,
    onCellTap: (GridPos) -> Unit,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    val textMeasurer = rememberTextMeasurer()
    val monoFont = JetBrainsMonoFont
    val legalMap = remember(state) {
        ReversiEngine.legalMoves(state).associate { it.pos to it.flipped.size }
    }

    // Animate newly placed disc + staggered 3D horizontal flipping of reversed discs
    val flipAnim = remember { Animatable(1f) }
    var lastAnimatedCounter by remember { mutableIntStateOf(state.moveCounter) }

    LaunchedEffect(state.moveCounter) {
        if (state.moveCounter > lastAnimatedCounter && state.lastMove != null) {
            lastAnimatedCounter = state.moveCounter
            flipAnim.snapTo(0f)
            val maxDist = state.lastFlipped.maxOfOrNull {
                max(abs(it.row - state.lastMove.row), abs(it.col - state.lastMove.col))
            } ?: 1
            val durationMs = (420 + maxDist * 55).coerceIn(460, 740)
            flipAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            )
        } else {
            lastAnimatedCounter = state.moveCounter
            flipAnim.snapTo(1f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(tableFinish.frameInner, tableFinish.frameOuter)))
            .border(2.5.dp, tableFinish.brassTrim.copy(alpha = 0.75f), RoundedCornerShape(18.dp))
            .padding(10.dp)
            .testTag("reversi_board")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
                .pointerInput(state) {
                    detectTapGestures { offset ->
                        val cell = size.width / 8f
                        val col = (offset.x / cell).toInt().coerceIn(0, 7)
                        val row = (offset.y / cell).toInt().coerceIn(0, 7)
                        onCellTap(GridPos(row, col))
                    }
                }
        ) {
            val cell = size.width / 8f
            val animT = flipAnim.value
            val isAnimating = animT < 1f && state.lastMove != null

            for (r in 0 until 8) {
                for (c in 0 until 8) {
                    val pos = GridPos(r, c)
                    val bg = if ((r + c) % 2 == 0) tableFinish.reversiCellLight else tableFinish.reversiCellDark
                    drawRect(
                        color = bg,
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell, cell)
                    )
                    drawRect(
                        color = tableFinish.brassTrim.copy(alpha = 0.24f),
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell, cell),
                        style = Stroke(width = 1.2f)
                    )

                    if (state.lastMove == pos) {
                        drawRect(
                            color = BrassGoldBright.copy(alpha = 0.25f),
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell, cell)
                        )
                    }

                    if (state.hintPos == pos) {
                        drawRect(
                            color = HintGlow.copy(alpha = 0.75f),
                            topLeft = Offset(c * cell + 3f, r * cell + 3f),
                            size = Size(cell - 6f, cell - 6f),
                            style = Stroke(width = 5f)
                        )
                    }

                    val center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell)
                    val disc = state.board[r][c]
                    if (disc != null) {
                        val radius = cell * 0.39f
                        when {
                            isAnimating && pos == state.lastMove -> {
                                val popP = (animT / 0.28f).coerceIn(0f, 1f)
                                val eased = 1f - (1f - popP) * (1f - popP)
                                val popScale = 0.52f + 0.48f * eased
                                drawReversiDisc(
                                    center = center,
                                    radius = radius * popScale,
                                    isDark = disc == ReversiDisc.DARK,
                                    highlightRing = false
                                )
                            }
                            isAnimating && pos in state.lastFlipped -> {
                                val origin = state.lastMove!!
                                val dist = max(abs(r - origin.row), abs(c - origin.col))
                                val stagger = ((dist - 1) * 0.09f).coerceAtMost(0.42f)
                                val localP = ((animT - stagger) / 0.52f).coerceIn(0f, 1f)

                                val showOldFace = localP < 0.5f
                                val displayIsDark = if (showOldFace) disc != ReversiDisc.DARK else disc == ReversiDisc.DARK
                                val squeezeX = abs(cos(localP * PI.toFloat())).coerceAtLeast(0.07f)
                                val lift = sin(localP * PI.toFloat()).coerceAtLeast(0f)
                                val scaleY = 1f + lift * 0.14f
                                val flipCenter = Offset(center.x, center.y - lift * cell * 0.16f)

                                // Ground shadow squeezes as disc turns edge-on
                                scale(scaleX = squeezeX, scaleY = 1f, pivot = center) {
                                    drawCircle(
                                        color = Color.Black.copy(alpha = 0.34f - lift * 0.10f),
                                        radius = radius,
                                        center = Offset(center.x, center.y + radius * 0.15f + lift * cell * 0.08f)
                                    )
                                }

                                // 3D horizontal flip with visible edge thickness flash at midpoint
                                scale(scaleX = squeezeX, scaleY = scaleY, pivot = flipCenter) {
                                    drawReversiDisc(
                                        center = flipCenter,
                                        radius = radius,
                                        isDark = displayIsDark,
                                        highlightRing = localP > 0.72f,
                                        drawShadow = false
                                    )
                                }

                                // Brief gleaming brass rim when nearly edge-on
                                if (localP in 0.36f..0.64f) {
                                    val edgeIntensity = 1f - abs(localP - 0.5f) / 0.14f
                                    drawLine(
                                        color = BrassGoldBright.copy(alpha = 0.85f * edgeIntensity),
                                        start = Offset(flipCenter.x, flipCenter.y - radius * scaleY * 0.92f),
                                        end = Offset(flipCenter.x, flipCenter.y + radius * scaleY * 0.92f),
                                        strokeWidth = 4.5f
                                    )
                                }
                            }
                            else -> {
                                drawReversiDisc(
                                    center = center,
                                    radius = radius,
                                    isDark = disc == ReversiDisc.DARK,
                                    highlightRing = pos in state.lastFlipped
                                )
                            }
                        }
                    } else {
                        val flips = legalMap[pos]
                        if (flips != null) {
                            val markerColor = if (state.turn == ReversiDisc.DARK) Color(0xFF141210) else WarmIvory
                            drawCircle(
                                color = markerColor.copy(alpha = 0.32f),
                                radius = cell * 0.28f,
                                center = center
                            )
                            drawCircle(
                                color = LegalMoveGlow.copy(alpha = 0.85f),
                                radius = cell * 0.28f,
                                center = center,
                                style = Stroke(width = 2.4f)
                            )
                            drawCenteredLabel(
                                textMeasurer = textMeasurer,
                                text = "+$flips",
                                center = center,
                                color = WarmIvory,
                                fontSizeSp = 10f,
                                fontFamily = monoFont
                            )
                        }
                    }
                }
            }

            if (showCoordinates) {
                val files = "ABCDEFGH"
                for (i in 0 until 8) {
                    drawCenteredLabel(
                        textMeasurer = textMeasurer,
                        text = files[i].toString(),
                        center = Offset((i + 0.86f) * cell, size.height - 9f),
                        color = WarmIvory.copy(alpha = 0.55f),
                        fontSizeSp = 8.5f,
                        fontFamily = monoFont
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawReversiDisc(
    center: Offset,
    radius: Float,
    isDark: Boolean,
    highlightRing: Boolean,
    drawShadow: Boolean = true
) {
    if (drawShadow) {
        drawCircle(
            color = Color.Black.copy(alpha = 0.38f),
            radius = radius,
            center = Offset(center.x, center.y + radius * 0.13f)
        )
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = if (isDark) listOf(PieceObsidianHighlight, PieceObsidian, Color(0xFF0A0908))
            else listOf(Color.White, PieceIvory, PieceIvoryShade),
            center = Offset(center.x - radius * 0.3f, center.y - radius * 0.3f),
            radius = radius * 1.4f
        ),
        radius = radius,
        center = center
    )
    if (highlightRing) {
        drawCircle(
            color = BrassGoldBright.copy(alpha = 0.7f),
            radius = radius * 0.96f,
            center = center,
            style = Stroke(width = 3f)
        )
    }
}

@Composable
fun FourInARowBoardView(
    state: FourInARowState,
    onColumnTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    val legalCols = remember(state) { FourInARowEngine.legalColumns(state).toSet() }

    // Animate falling piece down its column with gravity acceleration and soft landing bounce
    val dropAnim = remember { Animatable(1f) }
    var lastAnimatedCounter by remember { mutableIntStateOf(state.moveCounter) }
    var activeDropPos by remember { mutableStateOf<GridPos?>(null) }

    LaunchedEffect(state.moveCounter) {
        if (state.moveCounter > lastAnimatedCounter && state.lastMove != null) {
            lastAnimatedCounter = state.moveCounter
            val pos = state.lastMove
            activeDropPos = pos
            dropAnim.snapTo(0f)
            val durationMs = FourInARowEngine.dropMillis(pos.row)
            dropAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            )
            activeDropPos = null
        } else {
            lastAnimatedCounter = state.moveCounter
            activeDropPos = null
            dropAnim.snapTo(1f)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .testTag("four_in_a_row_board"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Column drop selectors strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            for (col in 0 until FourInARowEngine.COLS) {
                val isLegal = col in legalCols
                val isHint = state.hintColumn == col
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when {
                                isHint -> HintGlow.copy(alpha = 0.32f)
                                isLegal -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f)
                                else -> Color.Transparent
                            }
                        )
                        .clickable(enabled = isLegal && activeDropPos == null && state.moveCounter <= lastAnimatedCounter) { onColumnTap(col) }
                        .testTag("drop_col_$col"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isHint) "★" else if (isLegal) "▼" else "·",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = ParlorSymbolsFont,
                        color = when {
                            isHint -> HintGlow
                            isLegal && state.turn == DropDisc.CRIMSON -> PieceCrimson
                            isLegal -> PieceGold
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                        }
                    )
                }
            }
        }

        // Upright wooden/parlor frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(7f / 6f)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(tableFinish.connectFrame, tableFinish.connectFrameDark)
                    )
                )
                .border(3.dp, tableFinish.brassTrim.copy(alpha = 0.8f), RoundedCornerShape(20.dp))
                .padding(10.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(state) {
                        detectTapGestures { offset ->
                            // Let the falling disc land before accepting the next drop.
                            if (activeDropPos != null || state.moveCounter > lastAnimatedCounter) return@detectTapGestures
                            val col = (offset.x / (size.width / 7f)).toInt().coerceIn(0, 6)
                            onColumnTap(col)
                        }
                    }
            ) {
                val cellW = size.width / FourInARowEngine.COLS
                val cellH = size.height / FourInARowEngine.ROWS
                val radius = minOf(cellW, cellH) * 0.40f
                // A disc that was just dropped but whose fall animation hasn't started yet (the
                // effect below runs after this frame is drawn) is treated as at the top of its
                // fall. Without this, it flashes in its final slot for one frame first.
                val pendingDrop = state.lastMove?.takeIf { state.moveCounter > lastAnimatedCounter }
                val animT = if (pendingDrop != null) 0f else dropAnim.value
                val fallingPos = pendingDrop ?: if (animT < 1f) activeDropPos else null

                // Highlight hint column
                state.hintColumn?.let { hc ->
                    drawRoundRect(
                        color = HintGlow.copy(alpha = 0.18f),
                        topLeft = Offset(hc * cellW + 2f, 0f),
                        size = Size(cellW - 4f, size.height),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }

                // 1. Draw recessed slots and stationary discs
                for (r in 0 until FourInARowEngine.ROWS) {
                    for (c in 0 until FourInARowEngine.COLS) {
                        val center = Offset((c + 0.5f) * cellW, (r + 0.5f) * cellH)
                        val pos = GridPos(r, c)
                        val disc = state.board[r][c]
                        val isCurrentlyFalling = fallingPos == pos

                        // Recessed slot rim
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.42f),
                            radius = radius * 1.05f,
                            center = center
                        )

                        if (disc == null || isCurrentlyFalling) {
                            drawCircle(
                                color = ParlorEspresso.copy(alpha = 0.86f),
                                radius = radius * 0.94f,
                                center = Offset(center.x, center.y + 1.5f)
                            )
                        } else {
                            drawConnectDisc(
                                center = center,
                                radius = radius * 0.96f,
                                isCrimson = disc == DropDisc.CRIMSON
                            )
                        }
                    }
                }

                // 2. Draw falling disc passing through the circular openings of its column
                if (fallingPos != null) {
                    val fallingDisc = state.board[fallingPos.row][fallingPos.col]
                    if (fallingDisc != null) {
                        val colX = (fallingPos.col + 0.5f) * cellW
                        val startY = -0.60f * cellH
                        val endY = (fallingPos.row + 0.5f) * cellH

                        val currentY = when {
                            animT < 0.72f -> {
                                val u = animT / 0.72f
                                startY + (endY - startY) * (u * u)
                            }
                            animT < 0.88f -> {
                                val u = (animT - 0.72f) / 0.16f
                                val bounceHeight = cellH * (0.24f + fallingPos.row * 0.025f)
                                endY - sin(u * PI.toFloat()) * bounceHeight
                            }
                            else -> {
                                val u = (animT - 0.88f) / 0.12f
                                val microBounce = cellH * 0.07f
                                endY - sin(u * PI.toFloat()) * microBounce
                            }
                        }

                        // Clip to the circular windows in this column so the token visibly falls inside the rack
                        val holesPath = Path().apply {
                            for (r in 0..fallingPos.row) {
                                val cy = (r + 0.5f) * cellH
                                addOval(
                                    Rect(
                                        left = colX - radius * 0.97f,
                                        top = cy - radius * 0.97f,
                                        right = colX + radius * 0.97f,
                                        bottom = cy + radius * 0.97f
                                    )
                                )
                            }
                        }
                        clipPath(holesPath) {
                            drawConnectDisc(
                                center = Offset(colX, currentY),
                                radius = radius * 0.96f,
                                isCrimson = fallingDisc == DropDisc.CRIMSON
                            )
                        }
                    }
                }

                // 3. Draw winning and settled last-move highlight rings
                for (r in 0 until FourInARowEngine.ROWS) {
                    for (c in 0 until FourInARowEngine.COLS) {
                        val pos = GridPos(r, c)
                        if (fallingPos == pos) continue
                        val center = Offset((c + 0.5f) * cellW, (r + 0.5f) * cellH)
                        if (pos in state.winningCells) {
                            drawCircle(
                                color = Color.White,
                                radius = radius * 1.06f,
                                center = center,
                                style = Stroke(width = 5f)
                            )
                        } else if (state.lastMove == pos) {
                            drawCircle(
                                color = BrassGoldBright.copy(alpha = 0.85f),
                                radius = radius * 1.04f,
                                center = center,
                                style = Stroke(width = 3f)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawConnectDisc(
    center: Offset,
    radius: Float,
    isCrimson: Boolean
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = if (isCrimson) listOf(Color(0xFFF07171), PieceCrimson, PieceCrimsonDark)
            else listOf(Color(0xFFFFE699), PieceGold, PieceGoldDark),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
            radius = radius * 1.35f
        ),
        radius = radius,
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.22f),
        radius = radius * 0.70f,
        center = center,
        style = Stroke(width = 2f)
    )
}

internal fun DrawScope.drawCenteredLabel(
    textMeasurer: TextMeasurer,
    text: String,
    center: Offset,
    color: Color,
    fontSizeSp: Float,
    weight: FontWeight = FontWeight.Bold,
    fontFamily: FontFamily = FontFamily.Monospace
) {
    val result = textMeasurer.measure(
        text = text,
        style = TextStyle(
            color = color,
            fontSize = fontSizeSp.sp,
            fontWeight = weight,
            fontFamily = fontFamily
        )
    )
    drawText(
        textLayoutResult = result,
        topLeft = Offset(
            x = center.x - result.size.width / 2f,
            y = center.y - result.size.height / 2f
        )
    )
}
