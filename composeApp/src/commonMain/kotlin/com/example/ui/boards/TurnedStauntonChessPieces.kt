package com.example.ui.boards

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.engine.ChessPieceType

/**
 * Draws a sculpted Turned Staunton Wood chess piece (Boxwood for White, Smoked Espresso for Black)
 * matching the warm lamp-lit parlour wood palette used across Checkers, Backgammon, Reversi, and
 * Four in a Row.
 *
 * All vector geometry is authored in a normalized 100×100 coordinate space and scaled cleanly to
 * [cellSize] so every piece renders razor-sharp on Android and WebAssembly.
 */
internal fun DrawScope.drawTurnedStauntonPiece(
    type: ChessPieceType,
    isWhite: Boolean,
    center: Offset,
    cellSize: Float
) {
    if (cellSize <= 2f) return
    val scale = (cellSize * 0.90f) / 100f
    val left = center.x - 50f * scale
    val top = center.y - 50f * scale
    val silhouette = buildStauntonSilhouette(type)

    withTransform({
        translate(left = left, top = top)
        scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
    }) {
        // 1. Grounded oval base shadow on the board square
        drawOval(
            color = Color.Black.copy(alpha = 0.36f),
            topLeft = Offset(21f, 82.5f),
            size = Size(62f, 15f)
        )

        // 2. Sculpted wood body with directional lamp-lit gradient
        val bodyBrush = if (isWhite) {
            Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFFF9EB),
                    0.32f to Color(0xFFF0DFBF),
                    0.74f to Color(0xFFCFAF7D),
                    1.00f to Color(0xFF9E7D4E)
                ),
                start = Offset(22f, 16f),
                end = Offset(78f, 86f)
            )
        } else {
            Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF8C7664),
                    0.28f to Color(0xFF554438),
                    0.70f to Color(0xFF2B211B),
                    1.00f to Color(0xFF120D0A)
                ),
                start = Offset(22f, 16f),
                end = Offset(78f, 86f)
            )
        }
        drawPath(path = silhouette, brush = bodyBrush)

        // 3. Warm oil-lamp specular highlight along left shoulder (clipped inside piece)
        clipPath(silhouette) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        if (isWhite) Color.White.copy(alpha = 0.58f) else Color(0xFFFFECD2).copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    start = Offset(20f, 20f),
                    end = Offset(52f, 24f)
                ),
                topLeft = Offset(15f, 8f),
                size = Size(42f, 84f)
            )
        }

        // 4. Crisp carved outline
        val outlineColor = if (isWhite) Color(0xFF52381E) else Color(0xFF080504)
        drawPath(
            path = silhouette,
            color = outlineColor,
            style = Stroke(width = 3.0f, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )

        // 5. Queen coronet tip pearls
        if (type == ChessPieceType.QUEEN) {
            val pearlFill = if (isWhite) Color(0xFFF7EAD0) else Color(0xFF6A5647)
            val tips = arrayOf(
                Offset(20f, 25f),
                Offset(37f, 19f),
                Offset(50f, 16f),
                Offset(63f, 19f),
                Offset(80f, 25f)
            )
            for (tip in tips) {
                drawCircle(color = pearlFill, radius = 3.6f, center = tip)
                drawCircle(
                    color = outlineColor,
                    radius = 3.6f,
                    center = tip,
                    style = Stroke(width = 2.4f)
                )
            }
        }

        // 6. Lathe-turned collar bands and carved internal details
        val detailColor = if (isWhite) Color(0xC75C3E20) else Color(0x8FF6E0C2)
        drawStauntonInternalDetail(type = type, color = detailColor)
    }
}

private fun buildStauntonSilhouette(type: ChessPieceType): Path = Path().apply {
    when (type) {
        ChessPieceType.PAWN -> {
            moveTo(25f, 89f)
            lineTo(75f, 89f)
            quadraticTo(75f, 81f, 69f, 78f)
            quadraticTo(63f, 75f, 61f, 69f)
            quadraticTo(58f, 59f, 57f, 50f)
            quadraticTo(64f, 49f, 64f, 45f)
            quadraticTo(64f, 41f, 57f, 41f)
            arcTo(
                rect = Rect(36.5f, 16.5f, 63.5f, 43.5f),
                startAngleDegrees = 54f,
                sweepAngleDegrees = -288f,
                forceMoveTo = false
            )
            quadraticTo(36f, 41f, 36f, 45f)
            quadraticTo(36f, 49f, 43f, 50f)
            quadraticTo(42f, 59f, 39f, 69f)
            quadraticTo(37f, 75f, 31f, 78f)
            quadraticTo(25f, 81f, 25f, 89f)
            close()
        }

        ChessPieceType.ROOK -> {
            moveTo(21f, 89f)
            lineTo(79f, 89f)
            quadraticTo(79f, 81f, 73f, 78f)
            lineTo(68f, 73f)
            lineTo(65f, 42f)
            lineTo(73f, 35f)
            lineTo(73f, 19f)
            lineTo(63f, 19f)
            lineTo(63f, 27f)
            lineTo(55f, 27f)
            lineTo(55f, 19f)
            lineTo(45f, 19f)
            lineTo(45f, 27f)
            lineTo(37f, 27f)
            lineTo(37f, 19f)
            lineTo(27f, 19f)
            lineTo(27f, 35f)
            lineTo(35f, 42f)
            lineTo(32f, 73f)
            lineTo(27f, 78f)
            quadraticTo(21f, 81f, 21f, 89f)
            close()
        }

        ChessPieceType.BISHOP -> {
            moveTo(22f, 89f)
            lineTo(78f, 89f)
            quadraticTo(78f, 81f, 71f, 78f)
            quadraticTo(63f, 74f, 60f, 62f)
            lineTo(64f, 57f)
            quadraticTo(64f, 52f, 58f, 52f)
            cubicTo(69f, 44f, 67f, 29f, 54f, 20f)
            arcTo(
                rect = Rect(44.8f, 9.3f, 55.2f, 19.7f),
                startAngleDegrees = 45f,
                sweepAngleDegrees = -270f,
                forceMoveTo = false
            )
            cubicTo(33f, 29f, 31f, 44f, 42f, 52f)
            quadraticTo(36f, 52f, 36f, 57f)
            lineTo(40f, 62f)
            quadraticTo(37f, 74f, 29f, 78f)
            quadraticTo(22f, 81f, 22f, 89f)
            close()
        }

        ChessPieceType.KNIGHT -> {
            moveTo(21f, 89f)
            lineTo(79f, 89f)
            quadraticTo(79f, 80f, 72f, 76f)
            cubicTo(74f, 57f, 76f, 37f, 66f, 23f)
            cubicTo(61f, 16f, 52f, 13f, 45f, 14f)
            lineTo(39f, 10f)
            lineTo(38f, 19f)
            cubicTo(32f, 23f, 26f, 31f, 21f, 40f)
            cubicTo(18f, 45f, 20f, 51f, 25f, 52f)
            quadraticTo(30f, 52f, 34f, 47f)
            cubicTo(39f, 44f, 44f, 44f, 46f, 47f)
            cubicTo(43f, 56f, 32f, 64f, 28f, 76f)
            quadraticTo(21f, 80f, 21f, 89f)
            close()
        }

        ChessPieceType.QUEEN -> {
            moveTo(19f, 89f)
            lineTo(81f, 89f)
            quadraticTo(81f, 80f, 73f, 77f)
            quadraticTo(65f, 72f, 63f, 57f)
            lineTo(68f, 52f)
            lineTo(80f, 26f)
            lineTo(64f, 41f)
            lineTo(63f, 20f)
            lineTo(54f, 38f)
            lineTo(50f, 17f)
            lineTo(46f, 38f)
            lineTo(37f, 20f)
            lineTo(36f, 41f)
            lineTo(20f, 26f)
            lineTo(32f, 52f)
            lineTo(37f, 57f)
            quadraticTo(35f, 72f, 27f, 77f)
            quadraticTo(19f, 80f, 19f, 89f)
            close()
        }

        ChessPieceType.KING -> {
            moveTo(19f, 89f)
            lineTo(81f, 89f)
            quadraticTo(81f, 80f, 73f, 77f)
            quadraticTo(65f, 72f, 63f, 57f)
            lineTo(71f, 49f)
            cubicTo(78f, 39f, 73f, 26f, 61f, 27f)
            quadraticTo(56f, 28f, 53.5f, 31f)
            lineTo(53.5f, 21f)
            lineTo(60f, 21f)
            lineTo(60f, 14.5f)
            lineTo(53.5f, 14.5f)
            lineTo(53.5f, 8.5f)
            lineTo(46.5f, 8.5f)
            lineTo(46.5f, 14.5f)
            lineTo(40f, 14.5f)
            lineTo(40f, 21f)
            lineTo(46.5f, 21f)
            lineTo(46.5f, 31f)
            quadraticTo(44f, 28f, 39f, 27f)
            cubicTo(27f, 26f, 22f, 39f, 29f, 49f)
            lineTo(37f, 57f)
            quadraticTo(35f, 72f, 27f, 77f)
            quadraticTo(19f, 80f, 19f, 89f)
            close()
        }
    }
}

private fun DrawScope.drawStauntonInternalDetail(
    type: ChessPieceType,
    color: Color
) {
    val lw = 2.1f
    val stroke = Stroke(width = lw, cap = StrokeCap.Round, join = StrokeJoin.Round)

    when (type) {
        ChessPieceType.PAWN -> {
            drawLine(color, Offset(28f, 82f), Offset(72f, 82f), strokeWidth = lw, cap = StrokeCap.Round)
            drawLine(color, Offset(39f, 45.5f), Offset(61f, 45.5f), strokeWidth = lw, cap = StrokeCap.Round)
        }

        ChessPieceType.ROOK -> {
            drawLine(color, Offset(25f, 82f), Offset(75f, 82f), strokeWidth = lw, cap = StrokeCap.Round)
            drawLine(color, Offset(33f, 73f), Offset(67f, 73f), strokeWidth = lw, cap = StrokeCap.Round)
            drawLine(color, Offset(34f, 42f), Offset(66f, 42f), strokeWidth = lw, cap = StrokeCap.Round)
            drawLine(color, Offset(29f, 35f), Offset(71f, 35f), strokeWidth = lw, cap = StrokeCap.Round)
        }

        ChessPieceType.BISHOP -> {
            drawLine(color, Offset(26f, 82f), Offset(74f, 82f), strokeWidth = lw, cap = StrokeCap.Round)
            drawLine(color, Offset(38f, 56f), Offset(62f, 56f), strokeWidth = lw, cap = StrokeCap.Round)
            // Classic diagonal mitre cleft
            drawLine(color, Offset(56f, 26f), Offset(44f, 39f), strokeWidth = 2.6f, cap = StrokeCap.Round)
        }

        ChessPieceType.KNIGHT -> {
            drawLine(color, Offset(25f, 82f), Offset(75f, 82f), strokeWidth = lw, cap = StrokeCap.Round)
            drawCircle(color = color, radius = 2.2f, center = Offset(36.5f, 29.5f))
            drawCircle(color = color, radius = 1.5f, center = Offset(24.5f, 45.5f))
            val mane = Path().apply {
                moveTo(52f, 19f)
                cubicTo(64f, 29f, 68f, 46f, 65f, 68f)
            }
            drawPath(path = mane, color = color, style = stroke)
        }

        ChessPieceType.QUEEN -> {
            drawLine(color, Offset(23f, 82f), Offset(77f, 82f), strokeWidth = lw, cap = StrokeCap.Round)
            drawLine(color, Offset(33f, 55f), Offset(67f, 55f), strokeWidth = lw, cap = StrokeCap.Round)
            val arc = Path().apply {
                moveTo(32f, 49f)
                quadraticTo(50f, 44f, 68f, 49f)
            }
            drawPath(path = arc, color = color, style = stroke)
        }

        ChessPieceType.KING -> {
            drawLine(color, Offset(23f, 82f), Offset(77f, 82f), strokeWidth = lw, cap = StrokeCap.Round)
            drawLine(color, Offset(34f, 55f), Offset(66f, 55f), strokeWidth = lw, cap = StrokeCap.Round)
            drawLine(color, Offset(50f, 31f), Offset(50f, 50f), strokeWidth = lw, cap = StrokeCap.Round)
            val crownBand = Path().apply {
                moveTo(30f, 47f)
                quadraticTo(50f, 41f, 70f, 47f)
            }
            drawPath(path = crownBand, color = color, style = stroke)
        }
    }
}
