package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BoardGameType
import com.example.model.Difficulty
import com.example.model.PlayMode
import com.example.model.RivalId
import com.example.model.SessionTally
import com.example.ui.theme.*

@Composable
fun ParlorHeroBanner(
    selectedRival: RivalId,
    difficulty: Difficulty,
    playMode: PlayMode,
    totalTally: SessionTally,
    onQuickPlayChess: () -> Unit,
    onChangeRival: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("parlor_hero_banner"),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.2.dp, tableFinish.brassTrim.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_parlor_hero_1797222826661),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Rich atmospheric vignette for crisp typography contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xAA140E0B),
                                Color(0x66140E0B),
                                Color(0xEB150F0C)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = tableFinish.feltBottom.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, tableFinish.brassTrim.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = BrassGoldBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "6-IN-1 CLASSIC EDITION",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmIvory,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (totalTally.played > 0) {
                        Surface(
                            color = Color(0xCC241914),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "W ${totalTally.wins} · D ${totalTally.draws} · L ${totalTally.losses}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrassGoldBright,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.in_app_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = WarmIvory
                        )
                        Text(
                            text = if (playMode == PlayMode.VS_RIVAL) {
                                "Table set against ${selectedRival.displayName} (${difficulty.label})"
                            } else {
                                "Local Pass & Play table ready for two players"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = WarmSand
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onQuickPlayChess,
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("hero_quick_play_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrassGold,
                                contentColor = ParlorEspresso
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Play ${selectedRival.signatureGame.title}", style = MaterialTheme.typography.labelLarge)
                        }

                        Surface(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onChangeRival)
                                .testTag("hero_change_rival_chip"),
                            color = Color(0xCC241914),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, WarmIvory.copy(alpha = 0.28f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    painter = painterResource(selectedRival.portraitRes),
                                    contentDescription = stringResource(R.string.cd_rival_portrait),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, BrassGold, CircleShape)
                                )
                                Text(
                                    text = "Rivals",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WarmIvory
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GameCabinetCard(
    game: BoardGameType,
    tally: SessionTally?,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .testTag("game_card_${game.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(tableFinish.feltTop, tableFinish.feltBottom)
                        )
                    )
                    .border(
                        1.5.dp,
                        tableFinish.brassTrim.copy(alpha = 0.55f),
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                MiniGameEmblemCanvas(
                    game = game,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                )

                if (tally != null && tally.wins > 0) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        color = ParlorEspresso.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "${tally.wins}W",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrassGoldBright,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = game.category.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = game.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = game.boardDescriptor,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play ${game.title}",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MiniGameEmblemCanvas(
    game: BoardGameType,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        val left = (w - s) / 2f
        val top = (h - s) / 2f

        when (game) {
            BoardGameType.CHECKERS -> {
                val cell = s / 4f
                for (r in 0..3) {
                    for (c in 0..3) {
                        drawRect(
                            color = if ((r + c) % 2 == 0) MapleSquare else WalnutSquare,
                            topLeft = Offset(left + c * cell, top + r * cell),
                            size = Size(cell, cell)
                        )
                    }
                }
                drawCircle(PieceObsidian, cell * 0.36f, Offset(left + cell * 1.5f, top + cell * 0.5f))
                drawCircle(PieceCrimson, cell * 0.36f, Offset(left + cell * 2.5f, top + cell * 2.5f))
                drawCircle(BrassGoldBright, cell * 0.14f, Offset(left + cell * 2.5f, top + cell * 2.5f))
                drawCircle(PieceCrimson, cell * 0.36f, Offset(left + cell * 0.5f, top + cell * 3.5f))
            }
            BoardGameType.REVERSI -> {
                val cell = s / 4f
                drawRoundRect(
                    color = Color(0xFF174E35),
                    topLeft = Offset(left, top),
                    size = Size(s, s),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                for (i in 1..3) {
                    drawLine(BrassGold.copy(alpha = 0.45f), Offset(left + i * cell, top), Offset(left + i * cell, top + s), 1.5f)
                    drawLine(BrassGold.copy(alpha = 0.45f), Offset(left, top + i * cell), Offset(left + s, top + i * cell), 1.5f)
                }
                drawCircle(PieceIvory, cell * 0.35f, Offset(left + cell * 1.5f, top + cell * 1.5f))
                drawCircle(PieceObsidian, cell * 0.35f, Offset(left + cell * 2.5f, top + cell * 1.5f))
                drawCircle(PieceObsidian, cell * 0.35f, Offset(left + cell * 1.5f, top + cell * 2.5f))
                drawCircle(PieceIvory, cell * 0.35f, Offset(left + cell * 2.5f, top + cell * 2.5f))
            }
            BoardGameType.FOUR_IN_A_ROW -> {
                val frameW = s * 1.25f
                val frameH = s * 0.92f
                val fx = (w - frameW) / 2f
                val fy = (h - frameH) / 2f
                drawRoundRect(
                    color = Color(0xFF1F4D78),
                    topLeft = Offset(fx, fy),
                    size = Size(frameW, frameH),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                val cols = 5
                val rows = 4
                val cw = frameW / cols
                val ch = frameH / rows
                val rad = minOf(cw, ch) * 0.34f
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val color = when {
                            r == 3 && c in 0..3 -> PieceCrimson
                            r == 2 && c in 1..2 -> PieceGold
                            r == 3 && c == 4 -> PieceGold
                            else -> ParlorEspresso.copy(alpha = 0.72f)
                        }
                        drawCircle(color, rad, Offset(fx + (c + 0.5f) * cw, fy + (r + 0.5f) * ch))
                    }
                }
            }
            BoardGameType.BACKGAMMON -> {
                val bw = w * 0.90f
                val bh = s * 0.86f
                val bx = (w - bw) / 2f
                val by = (h - bh) / 2f
                drawRoundRect(
                    color = WoodFrameInner,
                    topLeft = Offset(bx, by),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = BrassGold.copy(alpha = 0.6f),
                    topLeft = Offset(bx, by),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(2f)
                )
                val pad = 5f
                val innerW = bw - pad * 2
                val innerH = bh - pad * 2
                val barW = innerW * 0.08f
                val halfW = (innerW - barW) / 2f
                val ptW = halfW / 3f
                val triH = innerH * 0.44f

                // Felt halves
                drawRect(Color(0xFF194B34), Offset(bx + pad, by + pad), Size(halfW, innerH))
                drawRect(Color(0xFF194B34), Offset(bx + pad + halfW + barW, by + pad), Size(halfW, innerH))

                // 6 top & 6 bottom stylized points
                for (side in 0..1) {
                    val startX = bx + pad + if (side == 0) 0f else halfW + barW
                    for (i in 0..2) {
                        val x0 = startX + i * ptW
                        val topColor = if ((i + side) % 2 == 0) Color(0xFFD8BE94) else Color(0xFF8C2D30)
                        val botColor = if ((i + side) % 2 == 0) Color(0xFF8C2D30) else Color(0xFFD8BE94)
                        val topTri = Path().apply {
                            moveTo(x0, by + pad)
                            lineTo(x0 + ptW, by + pad)
                            lineTo(x0 + ptW * 0.5f, by + pad + triH)
                            close()
                        }
                        val botTri = Path().apply {
                            moveTo(x0, by + pad + innerH)
                            lineTo(x0 + ptW, by + pad + innerH)
                            lineTo(x0 + ptW * 0.5f, by + pad + innerH - triH)
                            close()
                        }
                        drawPath(topTri, topColor)
                        drawPath(botTri, botColor)
                    }
                }

                // Miniature checkers
                val r = ptW * 0.34f
                drawCircle(PieceIvory, r, Offset(bx + pad + ptW * 0.5f, by + pad + r + 2f))
                drawCircle(PieceIvory, r, Offset(bx + pad + ptW * 0.5f, by + pad + r * 2.8f + 2f))
                drawCircle(PieceCrimson, r, Offset(bx + pad + halfW + barW + ptW * 2.5f, by + pad + innerH - r - 2f))
                drawCircle(PieceCrimson, r, Offset(bx + pad + halfW + barW + ptW * 2.5f, by + pad + innerH - r * 2.8f - 2f))
                drawCircle(PieceIvory, r, Offset(bx + pad + halfW + barW + ptW * 0.5f, by + pad + innerH - r - 2f))
            }
            BoardGameType.YAHTZEE -> {
                val dieSize = s * 0.56f
                val d1Left = w / 2f - dieSize * 0.88f
                val d1Top = h / 2f - dieSize * 0.62f
                val d2Left = w / 2f - dieSize * 0.12f
                val d2Top = h / 2f - dieSize * 0.32f
                val r = dieSize * 0.095f

                // Left die showing 5
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.32f),
                    topLeft = Offset(d1Left + 3f, d1Top + 4f),
                    size = Size(dieSize, dieSize),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = PieceIvory,
                    topLeft = Offset(d1Left, d1Top),
                    size = Size(dieSize, dieSize),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.50f to 0.50f, 0.28f to 0.72f, 0.72f to 0.72f).forEach { (px, py) ->
                    drawCircle(PieceObsidian, r, Offset(d1Left + dieSize * px, d1Top + dieSize * py))
                }

                // Right die showing 6 (with brass rim)
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.36f),
                    topLeft = Offset(d2Left + 3f, d2Top + 4f),
                    size = Size(dieSize, dieSize),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = Color(0xFFFFF5D8),
                    topLeft = Offset(d2Left, d2Top),
                    size = Size(dieSize, dieSize),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = BrassGold,
                    topLeft = Offset(d2Left, d2Top),
                    size = Size(dieSize, dieSize),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(2f)
                )
                listOf(
                    0.28f to 0.26f, 0.72f to 0.26f,
                    0.28f to 0.50f, 0.72f to 0.50f,
                    0.28f to 0.74f, 0.72f to 0.74f
                ).forEach { (px, py) ->
                    drawCircle(PieceCrimson, r, Offset(d2Left + dieSize * px, d2Top + dieSize * py))
                }
            }
            BoardGameType.CHESS -> {
                val cell = s / 4f
                for (r in 0..3) {
                    for (c in 0..3) {
                        drawRect(
                            color = if ((r + c) % 2 == 0) MapleSquare else WalnutSquare,
                            topLeft = Offset(left + c * cell, top + r * cell),
                            size = Size(cell, cell)
                        )
                    }
                }
                // Stylized golden chess crown emblem
                val cx = w / 2f
                val cy = h / 2f
                val crown = Path().apply {
                    moveTo(cx - s * 0.26f, cy + s * 0.18f)
                    lineTo(cx - s * 0.30f, cy - s * 0.14f)
                    lineTo(cx - s * 0.10f, cy + s * 0.02f)
                    lineTo(cx, cy - s * 0.22f)
                    lineTo(cx + s * 0.10f, cy + s * 0.02f)
                    lineTo(cx + s * 0.30f, cy - s * 0.14f)
                    lineTo(cx + s * 0.26f, cy + s * 0.18f)
                    close()
                }
                drawPath(crown, color = ParlorEspresso.copy(alpha = 0.55f))
                drawPath(crown, color = BrassGoldBright)
                drawRoundRect(
                    color = BrassGold,
                    topLeft = Offset(cx - s * 0.28f, cy + s * 0.20f),
                    size = Size(s * 0.56f, s * 0.09f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
    }
}
