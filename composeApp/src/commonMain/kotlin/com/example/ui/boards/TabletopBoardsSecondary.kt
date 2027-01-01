package com.example.ui.boards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.engine.*
import com.example.ui.theme.*

@Composable
fun ChessBoardView(
    state: ChessState,
    showCoordinates: Boolean,
    onSquareTap: (GridPos) -> Unit,
    onSelectPromotion: (ChessPieceType) -> Unit,
    onDismissPromotion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    val textMeasurer = rememberTextMeasurer()
    val monoFont = JetBrainsMonoFont
    val legalTargets = remember(state.selected, state) {
        state.selected?.let { sel ->
            ChessEngine.legalMovesFrom(state, sel).map { it.to }.toSet()
        } ?: emptySet()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(tableFinish.frameInner, tableFinish.frameOuter)))
            .border(2.5.dp, tableFinish.brassTrim.copy(alpha = 0.78f), RoundedCornerShape(18.dp))
            .padding(10.dp)
            .testTag("chess_board")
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
                        onSquareTap(GridPos(row, col))
                    }
                }
        ) {
            val cell = size.width / 8f
            val files = "abcdefgh"

            for (r in 0 until 8) {
                for (c in 0 until 8) {
                    val pos = GridPos(r, c)
                    val isLight = (r + c) % 2 == 0
                    var sqColor = if (isLight) MapleSquare else WalnutSquare
                    if (state.lastMove?.from == pos || state.lastMove?.to == pos) {
                        sqColor = if (isLight) Color(0xFFE7CA7A) else Color(0xFFA87B3A)
                    }

                    drawRect(
                        color = sqColor,
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell, cell)
                    )

                    if (state.selected == pos) {
                        drawRect(
                            color = BrassGoldBright.copy(alpha = 0.50f),
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell, cell)
                        )
                    }

                    val piece = state.board[r][c]
                    // Check alert glow under King
                    if (piece != null && piece.type == ChessPieceType.KING && piece.color == state.inCheckColor) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(CheckAlertRed.copy(alpha = 0.9f), CheckAlertRed.copy(alpha = 0f)),
                                center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                                radius = cell * 0.55f
                            ),
                            radius = cell * 0.55f,
                            center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell)
                        )
                    }

                    // Hint highlight
                    if (state.hintMove?.from == pos || state.hintMove?.to == pos) {
                        drawRect(
                            color = HintGlow,
                            topLeft = Offset(c * cell + 2.5f, r * cell + 2.5f),
                            size = Size(cell - 5f, cell - 5f),
                            style = Stroke(width = 4.5f)
                        )
                    }

                    // Legal target indicator
                    if (pos in legalTargets) {
                        val center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell)
                        if (piece == null) {
                            drawCircle(
                                color = Color(0xFF1F6A47).copy(alpha = 0.72f),
                                radius = cell * 0.16f,
                                center = center
                            )
                        } else {
                            drawCircle(
                                color = Color(0xFF1F6A47).copy(alpha = 0.85f),
                                radius = cell * 0.44f,
                                center = center,
                                style = Stroke(width = 5f)
                            )
                        }
                    }

                    // Sculpted Turned Staunton Wood chess piece (Boxwood / Smoked Espresso)
                    if (piece != null) {
                        val center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell)
                        drawTurnedStauntonPiece(
                            type = piece.type,
                            isWhite = piece.color == ChessColor.WHITE,
                            center = center,
                            cellSize = cell
                        )
                    }

                    if (showCoordinates) {
                        val coordColor = if (isLight) WalnutSquare.copy(alpha = 0.85f) else MapleSquare.copy(alpha = 0.85f)
                        if (c == 0) {
                            drawCenteredLabel(
                                textMeasurer = textMeasurer,
                                text = (8 - r).toString(),
                                center = Offset(8f, r * cell + 9f),
                                color = coordColor,
                                fontSizeSp = 8.5f,
                                fontFamily = monoFont
                            )
                        }
                        if (r == 7) {
                            drawCenteredLabel(
                                textMeasurer = textMeasurer,
                                text = files[c].toString(),
                                center = Offset((c + 1) * cell - 8f, size.height - 8f),
                                color = coordColor,
                                fontSizeSp = 8.5f,
                                fontFamily = monoFont
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.pendingPromotion != null) {
        val promotingWhite = state.turn == ChessColor.WHITE
        AlertDialog(
            onDismissRequest = onDismissPromotion,
            title = { Text("Promote Pawn", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Choose a royal piece for your promoted pawn:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf(
                            ChessPieceType.QUEEN to "Queen",
                            ChessPieceType.ROOK to "Rook",
                            ChessPieceType.BISHOP to "Bishop",
                            ChessPieceType.KNIGHT to "Knight"
                        ).forEach { (type, label) ->
                            Surface(
                                modifier = Modifier
                                    .clickable { onSelectPromotion(type) }
                                    .testTag("promote_${type.name.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, BrassGold)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Canvas(modifier = Modifier.size(42.dp)) {
                                        drawTurnedStauntonPiece(
                                            type = type,
                                            isWhite = promotingWhite,
                                            center = Offset(size.width / 2f, size.height / 2f),
                                            cellSize = size.minDimension * 1.06f
                                        )
                                    }
                                    Text(label, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissPromotion) { Text("Cancel") }
            }
        )
    }
}
