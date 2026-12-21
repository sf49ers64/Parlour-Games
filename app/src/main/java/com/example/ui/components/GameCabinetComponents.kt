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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.TextStyle
import com.example.R
import com.example.model.BoardGameType
import com.example.model.Difficulty
import com.example.model.PlayMode
import com.example.model.RivalId
import com.example.model.SessionTally
import com.example.ui.theme.*

@Composable
fun ParlorHeroBanner(
    totalTally: SessionTally,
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
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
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

                Text(
                    text = stringResource(R.string.in_app_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = WarmIvory
                )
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
            }
        }
    }
}

@Composable
fun MiniGameEmblemCanvas(
    game: BoardGameType,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        val left = (w - s) / 2f
        val top = (h - s) / 2f

        when (game) {
            BoardGameType.CHECKERS -> {
                val cell = drawFramedWoodBoard(left, top, s)
                val r = cell * 0.40f
                fun man(row: Int, col: Int, red: Boolean, king: Boolean = false) {
                    val c = Offset(left + s * 0.04f + cell * (col + 0.5f), top + s * 0.04f + cell * (row + 0.5f))
                    if (red) drawShadedDisc(c, r, PieceCrimson, PieceCrimsonDark, Color(0xFFEC7A7A))
                    else drawShadedDisc(c, r, PieceObsidian, PieceObsidianEdge, PieceObsidianSheen)
                    if (king) {
                        drawCircle(BrassGoldBright, r * 0.42f, c)
                        drawCircle(PieceCrimsonDark, r * 0.18f, c)
                    }
                }
                listOf(0 to 1, 0 to 3, 0 to 7, 1 to 2, 1 to 6, 2 to 1, 2 to 5, 3 to 4)
                    .forEach { (rr, cc) -> man(rr, cc, red = false) }
                man(4, 1, red = false, king = true)
                listOf(7 to 0, 7 to 2, 7 to 6, 6 to 3, 6 to 5, 6 to 7, 5 to 0, 5 to 4, 4 to 7)
                    .forEach { (rr, cc) -> man(rr, cc, red = true) }
                man(3, 2, red = true, king = true)
            }
            BoardGameType.CHESS -> {
                // Same framed walnut-and-maple board as the Checkers picture, mid-game position.
                val cell = drawFramedWoodBoard(left, top, s)
                fun piece(glyph: String, white: Boolean, row: Int, col: Int) {
                    val center = Offset(left + s * 0.04f + cell * (col + 0.5f), top + s * 0.04f + cell * (row + 0.5f))
                    val fontSize = (cell * 1.02f / density).sp
                    fun draw(color: Color, boost: Float, dx: Float, dy: Float) {
                        val layout = textMeasurer.measure(glyph, TextStyle(color = color, fontSize = fontSize * boost))
                        drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f + dx, center.y - layout.size.height / 2f + dy))
                    }
                    draw(Color.Black.copy(alpha = 0.45f), 1f, 1f, 1.6f)
                    if (white) draw(Color(0xFF3A2414), 1.08f, 0f, 0f)
                    draw(if (white) PieceIvory else Color(0xFF1A1614), 1f, 0f, 0f)
                }
                val K = "\u265A"; val Q = "\u265B"; val R = "\u265C"; val B = "\u265D"; val N = "\u265E"; val P = "\u265F"
                // Black
                piece(R, false, 0, 0); piece(Q, false, 0, 3); piece(R, false, 0, 5); piece(K, false, 0, 6)
                piece(P, false, 1, 0); piece(P, false, 1, 1); piece(P, false, 1, 5); piece(P, false, 1, 6); piece(P, false, 1, 7)
                piece(N, false, 2, 2); piece(P, false, 2, 3); piece(B, false, 3, 2); piece(P, false, 3, 4)
                // White
                piece(P, true, 4, 4); piece(B, true, 4, 2); piece(N, true, 5, 5); piece(P, true, 5, 3)
                piece(P, true, 6, 0); piece(P, true, 6, 1); piece(P, true, 6, 5); piece(P, true, 6, 6); piece(P, true, 6, 7)
                piece(R, true, 7, 0); piece(Q, true, 7, 3); piece(R, true, 7, 5); piece(K, true, 7, 6)
            }
            BoardGameType.REVERSI -> {
                val frame = s * 0.04f
                drawRoundRect(WoodFrameInner, Offset(left, top), Size(s, s), CornerRadius(8f, 8f))
                drawRoundRect(BrassGold.copy(alpha = 0.7f), Offset(left, top), Size(s, s), CornerRadius(8f, 8f), style = Stroke(1.5f))
                val bx = left + frame
                val by = top + frame
                val bs = s - frame * 2
                val cell = bs / 8f
                drawRect(Color(0xFF174E35), Offset(bx, by), Size(bs, bs))
                drawRect(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(bx + bs * 0.35f, by + bs * 0.3f), radius = bs * 0.8f
                    ),
                    topLeft = Offset(bx, by), size = Size(bs, bs)
                )
                for (i in 1..7) {
                    drawLine(Color.Black.copy(alpha = 0.35f), Offset(bx + i * cell, by), Offset(bx + i * cell, by + bs), 1f)
                    drawLine(Color.Black.copy(alpha = 0.35f), Offset(bx, by + i * cell), Offset(bx + bs, by + i * cell), 1f)
                }
                for ((sr, sc) in listOf(2 to 2, 2 to 6, 6 to 2, 6 to 6)) {
                    drawCircle(Color.Black.copy(alpha = 0.5f), cell * 0.09f, Offset(bx + sc * cell, by + sr * cell))
                }
                val r = cell * 0.40f
                fun disc(row: Int, col: Int, white: Boolean) {
                    val c = Offset(bx + cell * (col + 0.5f), by + cell * (row + 0.5f))
                    if (white) drawShadedDisc(c, r, PieceIvory, PieceIvoryShade, Color.White)
                    else drawShadedDisc(c, r, PieceObsidian, PieceObsidianEdge, PieceObsidianSheen)
                }
                val whites = listOf(2 to 3, 2 to 4, 3 to 3, 3 to 5, 4 to 2, 4 to 4, 5 to 4, 4 to 5, 1 to 4)
                val blacks = listOf(2 to 2, 3 to 2, 3 to 4, 4 to 3, 5 to 3, 5 to 5, 2 to 5, 6 to 4, 3 to 6)
                whites.forEach { (rr, cc) -> disc(rr, cc, true) }
                blacks.forEach { (rr, cc) -> disc(rr, cc, false) }
            }
            BoardGameType.FOUR_IN_A_ROW -> {
                val cols = 7
                val rows = 6
                // Fit the 7x6 frame (plus its feet) inside the picture area
                val frameH = minOf(h * 0.86f, w * 0.92f * rows / cols)
                val frameW = frameH * cols / rows
                val fx = (w - frameW) / 2f
                val fy = (h - frameH) / 2f - h * 0.04f
                // Feet
                drawRoundRect(Color(0xFF173B5C), Offset(fx - frameW * 0.04f, fy + frameH - 2f), Size(frameW * 0.12f, s * 0.08f), CornerRadius(4f, 4f))
                drawRoundRect(Color(0xFF173B5C), Offset(fx + frameW * 0.92f, fy + frameH - 2f), Size(frameW * 0.12f, s * 0.08f), CornerRadius(4f, 4f))
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF2B6399), Color(0xFF1F4D78))),
                    topLeft = Offset(fx, fy), size = Size(frameW, frameH), cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(Color.White.copy(alpha = 0.18f), Offset(fx, fy), Size(frameW, frameH), CornerRadius(10f, 10f), style = Stroke(1.5f))
                val cw = frameW / cols
                val ch = frameH / rows
                val rad = minOf(cw, ch) * 0.38f
                // Column heights and discs (bottom row first): R = red, G = gold
                val stacks = listOf("R", "GR", "RGG", "GRRG", "RG", "G", "")
                for (c in 0 until cols) {
                    val stack = stacks[c]
                    for (r in 0 until rows) {
                        val fromBottom = rows - 1 - r
                        val center = Offset(fx + (c + 0.5f) * cw, fy + (r + 0.5f) * ch)
                        when (stack.getOrNull(fromBottom)) {
                            'R' -> drawShadedDisc(center, rad, PieceCrimson, PieceCrimsonDark, Color(0xFFEC7A7A))
                            'G' -> drawShadedDisc(center, rad, PieceGold, Color(0xFF9A7414), Color(0xFFFFE9A3))
                            else -> {
                                drawCircle(ParlorEspresso.copy(alpha = 0.82f), rad, center)
                                drawCircle(Color.Black.copy(alpha = 0.35f), rad, center, style = Stroke(1.2f))
                            }
                        }
                    }
                }
            }
            BoardGameType.BACKGAMMON -> {
                val bw = w * 0.94f
                val bh = minOf(h * 0.96f, bw * 0.66f)
                val bx = (w - bw) / 2f
                val by = (h - bh) / 2f
                drawRoundRect(WoodFrameInner, Offset(bx, by), Size(bw, bh), CornerRadius(8f, 8f))
                drawRoundRect(BrassGold.copy(alpha = 0.6f), Offset(bx, by), Size(bw, bh), CornerRadius(8f, 8f), style = Stroke(1.5f))
                val pad = bh * 0.05f
                val innerW = bw - pad * 2
                val innerH = bh - pad * 2
                val barW = innerW * 0.07f
                val halfW = (innerW - barW) / 2f
                val ptW = halfW / 6f
                val triH = innerH * 0.42f
                val felt = Color(0xFF194B34)
                drawRect(felt, Offset(bx + pad, by + pad), Size(halfW, innerH))
                drawRect(felt, Offset(bx + pad + halfW + barW, by + pad), Size(halfW, innerH))
                // Bar with hinges
                drawRect(Color(0xFF5A3A20), Offset(bx + pad + halfW, by + pad), Size(barW, innerH))
                drawRect(BrassGold, Offset(bx + pad + halfW + barW * 0.2f, by + pad + innerH * 0.18f), Size(barW * 0.6f, 2f))
                drawRect(BrassGold, Offset(bx + pad + halfW + barW * 0.2f, by + pad + innerH * 0.80f), Size(barW * 0.6f, 2f))

                // Point index 0..23 drawn like the real board: 12..23 across the top left-to-right,
                // 11..0 across the bottom left-to-right.
                fun pointX(i: Int): Float {
                    val slot = if (i >= 12) i - 12 else 11 - i
                    val half = if (slot < 6) 0 else 1
                    return bx + pad + half * (halfW + barW) + (slot % 6) * ptW
                }
                for (i in 0 until 24) {
                    val x0 = pointX(i)
                    val isTop = i >= 12
                    val color = if (i % 2 == 0) Color(0xFF8C2D30) else Color(0xFFD8BE94)
                    val tri = Path().apply {
                        if (isTop) {
                            moveTo(x0, by + pad); lineTo(x0 + ptW, by + pad); lineTo(x0 + ptW / 2f, by + pad + triH)
                        } else {
                            moveTo(x0, by + pad + innerH); lineTo(x0 + ptW, by + pad + innerH); lineTo(x0 + ptW / 2f, by + pad + innerH - triH)
                        }
                        close()
                    }
                    drawPath(tri, color)
                }
                // Opening position: Ivory 2 on 23, 5 on 12, 3 on 7, 5 on 5; Obsidian mirrored.
                // Size the checkers so a stack of four always stays inside its own half of the
                // board: top and bottom stacks on facing points never meet in the middle.
                val maxShown = 4
                val step = 1.9f
                val r = minOf(ptW * 0.44f, (innerH * 0.46f) / (2f + step * (maxShown - 1)))
                fun stack(point: Int, count: Int, white: Boolean) {
                    val isTop = point >= 12
                    val cx = pointX(point) + ptW / 2f
                    for (k in 0 until minOf(count, maxShown)) {
                        val cy = if (isTop) by + pad + r + k * r * step else by + pad + innerH - r - k * r * step
                        if (white) drawShadedDisc(Offset(cx, cy), r, PieceIvory, PieceIvoryShade, Color.White)
                        else drawShadedDisc(Offset(cx, cy), r, PieceObsidian, PieceObsidianEdge, PieceObsidianSheen)
                    }
                }
                stack(23, 2, true); stack(11, 5, true); stack(7, 3, true); stack(5, 5, true)
                stack(0, 2, false); stack(12, 5, false); stack(16, 3, false); stack(18, 5, false)
                // A pair of dice resting on the right-hand felt
                val ds = ptW * 1.15f
                val dy = by + pad + innerH / 2f - ds / 2f
                drawPipDie(Offset(bx + pad + halfW + barW + ptW * 1.4f, dy), ds, 5, PieceIvory, PieceObsidian)
                drawPipDie(Offset(bx + pad + halfW + barW + ptW * 3.0f, dy + ds * 0.12f), ds, 3, PieceIvory, PieceObsidian)
            }
            BoardGameType.YAHTZEE -> {
                // Felt dice tray and score pad side by side, with a gap so they never overlap.
                val trayRatio = 1.0f
                val padRatio = 0.42f
                val gapRatio = 0.07f
                val unit = minOf(s, w * 0.94f / (trayRatio + gapRatio + padRatio))
                val trayW = unit * trayRatio
                val trayH = unit * 0.78f
                val padW = unit * padRatio
                val padH = unit * 0.80f
                val groupW = trayW + unit * gapRatio + padW
                val trayX = (w - groupW) / 2f
                val trayY = (h - trayH) / 2f
                val padX = trayX + trayW + unit * gapRatio
                val padY = (h - padH) / 2f

                // Score pad
                drawRect(Color.Black.copy(alpha = 0.3f), Offset(padX + 3f, padY + 4f), Size(padW, padH))
                drawRect(Color(0xFFF4EBD3), Offset(padX, padY), Size(padW, padH))
                drawRect(PieceCrimsonDark, Offset(padX, padY), Size(padW, padH * 0.12f))
                for (i in 1..9) {
                    val ly = padY + padH * 0.12f + i * padH * 0.085f
                    drawLine(Color(0xFF9DB3C9), Offset(padX + padW * 0.08f, ly), Offset(padX + padW * 0.92f, ly), 1f)
                }
                drawLine(Color(0xFFC98A8A), Offset(padX + padW * 0.62f, padY + padH * 0.12f), Offset(padX + padW * 0.62f, padY + padH), 1f)

                // Dice tray
                drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(trayX + 3f, trayY + 5f), Size(trayW, trayH), CornerRadius(14f, 14f))
                drawRoundRect(WoodFrameInner, Offset(trayX, trayY), Size(trayW, trayH), CornerRadius(14f, 14f))
                drawRoundRect(Color(0xFF194B34), Offset(trayX + 5f, trayY + 5f), Size(trayW - 10f, trayH - 10f), CornerRadius(10f, 10f))
                drawRoundRect(BrassGold.copy(alpha = 0.6f), Offset(trayX, trayY), Size(trayW, trayH), CornerRadius(14f, 14f), style = Stroke(1.5f))

                val ds = trayW * 0.22f
                // A full house: three 5s and two 3s, slightly tumbled, all kept inside the tray
                listOf(
                    Triple(0.10f, 0.14f, 5) to -8f, Triple(0.39f, 0.10f, 5) to 6f, Triple(0.67f, 0.16f, 5) to -4f,
                    Triple(0.22f, 0.52f, 3) to 10f, Triple(0.53f, 0.50f, 3) to -6f
                ).forEach { (spec, angle) ->
                    val (fx, fy, value) = spec
                    val tl = Offset(trayX + trayW * fx, trayY + trayH * fy)
                    rotate(angle, pivot = Offset(tl.x + ds / 2f, tl.y + ds / 2f)) {
                        drawPipDie(tl, ds, value, PieceIvory, if (value == 5) PieceCrimson else PieceObsidian)
                    }
                }
            }
        }
    }
}

/** Framed 8x8 walnut-and-maple board for the Checkers and Chess pictures; returns the cell size. */
private fun DrawScope.drawFramedWoodBoard(left: Float, top: Float, s: Float): Float {
    val frame = s * 0.04f
    drawRoundRect(WoodFrameInner, Offset(left, top), Size(s, s), CornerRadius(6f, 6f))
    drawRoundRect(BrassGold.copy(alpha = 0.7f), Offset(left, top), Size(s, s), CornerRadius(6f, 6f), style = Stroke(1.5f))
    val bs = s - frame * 2
    val cell = bs / 8f
    for (r in 0..7) for (c in 0..7) {
        drawRect(
            color = if ((r + c) % 2 == 0) MapleSquare else WalnutSquare,
            topLeft = Offset(left + frame + c * cell, top + frame + r * cell),
            size = Size(cell, cell)
        )
    }
    return cell
}

/** A playing piece with a drop shadow, rim and soft highlight, like the pieces on the real boards. */
private fun DrawScope.drawShadedDisc(center: Offset, radius: Float, main: Color, edge: Color, sheen: Color) {
    drawCircle(Color.Black.copy(alpha = 0.38f), radius * 1.02f, Offset(center.x, center.y + radius * 0.16f))
    drawCircle(edge, radius, center)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(sheen, main, edge),
            center = Offset(center.x - radius * 0.3f, center.y - radius * 0.3f),
            radius = radius * 1.4f
        ),
        radius = radius * 0.86f,
        center = center
    )
}

/** A die face with pips, used in the Backgammon and Yahtzee pictures. */
private fun DrawScope.drawPipDie(topLeft: Offset, size: Float, value: Int, face: Color, pip: Color) {
    val corner = CornerRadius(size * 0.18f, size * 0.18f)
    drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(topLeft.x + size * 0.06f, topLeft.y + size * 0.09f), Size(size, size), corner)
    drawRoundRect(face, topLeft, Size(size, size), corner)
    drawRoundRect(Color(0xFFBFAE8C), topLeft, Size(size, size), corner, style = Stroke(1f))
    val spots = when (value) {
        1 -> listOf(0.5f to 0.5f)
        2 -> listOf(0.27f to 0.27f, 0.73f to 0.73f)
        3 -> listOf(0.27f to 0.27f, 0.5f to 0.5f, 0.73f to 0.73f)
        4 -> listOf(0.27f to 0.27f, 0.73f to 0.27f, 0.27f to 0.73f, 0.73f to 0.73f)
        5 -> listOf(0.27f to 0.27f, 0.73f to 0.27f, 0.5f to 0.5f, 0.27f to 0.73f, 0.73f to 0.73f)
        else -> listOf(0.27f to 0.25f, 0.73f to 0.25f, 0.27f to 0.5f, 0.73f to 0.5f, 0.27f to 0.75f, 0.73f to 0.75f)
    }
    spots.forEach { (px, py) -> drawCircle(pip, size * 0.095f, Offset(topLeft.x + size * px, topLeft.y + size * py)) }
}
