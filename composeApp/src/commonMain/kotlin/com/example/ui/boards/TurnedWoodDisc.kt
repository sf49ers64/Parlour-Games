package com.example.ui.boards

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

internal data class TurnedWoodPalette(
    val edgeLight: Color,
    val edgeMid: Color,
    val edgeDark: Color,
    val faceLight: Color,
    val faceMid: Color,
    val faceDark: Color,
    val grooveDark: Color,
    val grooveLight: Color,
    val rimArc: Color,
    val grooveDarkStrokeRatio: Float = 0.048f,
    val grooveLightStrokeRatio: Float = 0.028f
)

internal object TurnedWoodPalettes {
    /** Warm satin turned boxwood (Backgammon white checkers & Reversi light stones). */
    val Boxwood = TurnedWoodPalette(
        edgeLight = Color(0xFFFAF0D9),
        edgeMid = Color(0xFFD9C39A),
        edgeDark = Color(0xFF8D734C),
        faceLight = Color(0xFFFDF5E2),
        faceMid = Color(0xFFE4D0AA),
        faceDark = Color(0xFFAD9269),
        grooveDark = Color(0x5C6E5532),
        grooveLight = Color(0x8FFFFFFF),
        rimArc = Color(0x9EFFFFFF)
    )

    /** Deep roasted smoked-espresso timber (Checkers black, Backgammon black, Reversi dark). */
    val SmokedEspresso = TurnedWoodPalette(
        edgeLight = Color(0xFF8C7664),
        edgeMid = Color(0xFF3B2F27),
        edgeDark = Color(0xFF120D0A),
        faceLight = Color(0xFF725E4F),
        faceMid = Color(0xFF362B23),
        faceDark = Color(0xFF16110D),
        grooveDark = Color(0xD10A0604),
        grooveLight = Color(0x6BF6E0C2),
        rimArc = Color(0x6BFFEED2),
        grooveDarkStrokeRatio = 0.058f,
        grooveLightStrokeRatio = 0.034f
    )

    /** Hand-turned crimson cherrywood (Checkers red & 4-in-a-Row crimson). */
    val Crimson = TurnedWoodPalette(
        edgeLight = Color(0xFFE86E65),
        edgeMid = Color(0xFFB52725),
        edgeDark = Color(0xFF520D0C),
        faceLight = Color(0xFFDF554E),
        faceMid = Color(0xFFA92222),
        faceDark = Color(0xFF5D1010),
        grooveDark = Color(0x70300505),
        grooveLight = Color(0x57FFD2C6),
        rimArc = Color(0x66FFDED4)
    )

    /** Turned honey-gold maple (4-in-a-Row gold). */
    val HoneyGold = TurnedWoodPalette(
        edgeLight = Color(0xFFFFEAA6),
        edgeMid = Color(0xFFD9A438),
        edgeDark = Color(0xFF7C5310),
        faceLight = Color(0xFFFCE293),
        faceMid = Color(0xFFCE982F),
        faceDark = Color(0xFF845913),
        grooveDark = Color(0x61482A04),
        grooveLight = Color(0x8AFFFACE),
        rimArc = Color(0x94FFFCE4)
    )
}

/**
 * Draws an heirloom lathe-turned wooden playing disc with directional oil-lamp bevel shading,
 * triple carved concentric grooves, optional stacked King lip + embossed gilded crown,
 * and optional recessed rack-slot shadow for 4 in a Row.
 */
internal fun DrawScope.drawTurnedWoodDisc(
    center: Offset,
    radius: Float,
    palette: TurnedWoodPalette,
    alpha: Float = 1f,
    drawShadow: Boolean = true,
    isKing: Boolean = false,
    inSlot: Boolean = false
) {
    if (radius <= 0.5f || alpha <= 0.01f) return

    // 1. Soft grounded radial shadow on the board surface
    if (drawShadow) {
        val shCenter = Offset(center.x + radius * 0.04f, center.y + radius * 0.15f)
        val shRadius = radius * 1.14f
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.Black.copy(alpha = 0.48f * alpha),
                    0.75f to Color.Black.copy(alpha = 0.24f * alpha),
                    1.0f to Color.Transparent
                ),
                center = shCenter,
                radius = shRadius
            ),
            radius = shRadius,
            center = shCenter
        )
    }

    // 2. Stacked double-disc peek for crowned Checkers Kings
    val lift = if (isKing) radius * 0.10f else 0f
    if (isKing) {
        drawCircle(
            color = palette.edgeDark.copy(alpha = palette.edgeDark.alpha * alpha),
            radius = radius,
            center = Offset(center.x, center.y + lift)
        )
        val peekR = radius * 0.96f
        val peekCy = center.y + lift * 0.65f
        drawArc(
            color = palette.grooveLight.copy(alpha = palette.grooveLight.alpha * alpha),
            startAngle = 22f,
            sweepAngle = 136f,
            useCenter = false,
            topLeft = Offset(center.x - peekR, peekCy - peekR),
            size = Size(peekR * 2f, peekR * 2f),
            style = Stroke(width = (radius * 0.036f).coerceAtLeast(0.9f), cap = StrokeCap.Round)
        )
    }

    val topCenter = Offset(center.x, center.y - lift * 0.55f)

    // 3. Turned 3D outer bevel edge
    drawCircle(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to palette.edgeLight.copy(alpha = palette.edgeLight.alpha * alpha),
                0.48f to palette.edgeMid.copy(alpha = palette.edgeMid.alpha * alpha),
                1.0f to palette.edgeDark.copy(alpha = palette.edgeDark.alpha * alpha)
            ),
            start = Offset(topCenter.x - radius, topCenter.y - radius),
            end = Offset(topCenter.x + radius, topCenter.y + radius)
        ),
        radius = radius,
        center = topCenter
    )

    // 4. Warm lamp-lit top face
    val faceRadius = radius * 0.89f
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to palette.faceLight.copy(alpha = palette.faceLight.alpha * alpha),
                0.58f to palette.faceMid.copy(alpha = palette.faceMid.alpha * alpha),
                1.0f to palette.faceDark.copy(alpha = palette.faceDark.alpha * alpha)
            ),
            center = Offset(topCenter.x - radius * 0.25f, topCenter.y - radius * 0.26f),
            radius = radius * 1.18f
        ),
        radius = faceRadius,
        center = topCenter
    )

    // 5. Triple concentric lathe-turned grooves (carved trough + warm lower-right ridge catchlight)
    val darkStroke = (radius * palette.grooveDarkStrokeRatio).coerceAtLeast(1.1f)
    val lightStroke = (radius * palette.grooveLightStrokeRatio).coerceAtLeast(0.8f)
    val grooveColor = palette.grooveDark.copy(alpha = palette.grooveDark.alpha * alpha)
    val ridgeColor = palette.grooveLight.copy(alpha = palette.grooveLight.alpha * alpha)

    val rings = floatArrayOf(0.76f, 0.57f, 0.37f)
    for (frac in rings) {
        val gr = radius * frac
        drawCircle(
            color = grooveColor,
            radius = gr,
            center = topCenter,
            style = Stroke(width = darkStroke)
        )
        val rr = radius * (frac - 0.034f)
        drawArc(
            color = ridgeColor,
            startAngle = 8f,
            sweepAngle = 162f,
            useCenter = false,
            topLeft = Offset(topCenter.x - rr, topCenter.y - rr),
            size = Size(rr * 2f, rr * 2f),
            style = Stroke(width = lightStroke, cap = StrokeCap.Round)
        )
    }

    // 6. Subtle top-left bevel catchlight arc
    drawArc(
        color = palette.rimArc.copy(alpha = palette.rimArc.alpha * alpha),
        startAngle = 194f,
        sweepAngle = 98f,
        useCenter = false,
        topLeft = Offset(topCenter.x - faceRadius, topCenter.y - faceRadius),
        size = Size(faceRadius * 2f, faceRadius * 2f),
        style = Stroke(width = (radius * 0.038f).coerceAtLeast(1.0f), cap = StrokeCap.Round)
    )

    // 7. Embossed antique-gold crown for Checkers Kings
    if (isKing) {
        drawEmbossedKingCrown(center = topCenter, radius = radius * 0.86f, alpha = alpha)
    }

    // 8. Recessed rack-hole overhang shadow for 4-in-a-Row tokens
    if (inSlot) {
        val slotCenter = Offset(center.x, center.y + radius * 0.08f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.74f to Color.Black.copy(alpha = 0.12f * alpha),
                    1.0f to Color.Black.copy(alpha = 0.46f * alpha)
                ),
                center = slotCenter,
                radius = radius * 1.04f
            ),
            radius = radius,
            center = center
        )
    }
}

private fun DrawScope.drawEmbossedKingCrown(
    center: Offset,
    radius: Float,
    alpha: Float
) {
    val cw = radius * 0.66f
    val ch = radius * 0.45f

    fun crownPath(offsetY: Float): Path = Path().apply {
        val cy = center.y + offsetY
        moveTo(center.x - cw * 0.52f, cy + ch * 0.44f)
        lineTo(center.x - cw * 0.63f, cy - ch * 0.32f)
        lineTo(center.x - cw * 0.22f, cy + ch * 0.04f)
        lineTo(center.x, cy - ch * 0.52f)
        lineTo(center.x + cw * 0.22f, cy + ch * 0.04f)
        lineTo(center.x + cw * 0.63f, cy - ch * 0.32f)
        lineTo(center.x + cw * 0.52f, cy + ch * 0.44f)
        close()
    }

    // Embossed drop shadow
    drawPath(
        path = crownPath(radius * 0.055f),
        color = Color.Black.copy(alpha = 0.50f * alpha)
    )

    // Shaded gilded brass crown body
    val mainPath = crownPath(0f)
    drawPath(
        path = mainPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFFFFF1B8).copy(alpha = alpha),
                0.45f to Color(0xFFE9BC58).copy(alpha = alpha),
                1.0f to Color(0xFF9E6F1A).copy(alpha = alpha)
            ),
            start = Offset(center.x - cw * 0.5f, center.y - ch * 0.6f),
            end = Offset(center.x + cw * 0.5f, center.y + ch * 0.5f)
        )
    )
    drawPath(
        path = mainPath,
        color = Color(0xFF5B3D0B).copy(alpha = alpha),
        style = Stroke(width = (radius * 0.045f).coerceAtLeast(1.0f))
    )

    // Subtle crown band highlight
    drawLine(
        color = Color(0xFFFFF8D7).copy(alpha = 0.65f * alpha),
        start = Offset(center.x - cw * 0.48f, center.y + ch * 0.28f),
        end = Offset(center.x + cw * 0.48f, center.y + ch * 0.28f),
        strokeWidth = (radius * 0.04f).coerceAtLeast(0.9f),
        cap = StrokeCap.Round
    )

    // Tiny crown pearls at tips
    val pearlR = (radius * 0.062f).coerceAtLeast(1.2f)
    val tips = arrayOf(
        Offset(center.x - cw * 0.63f, center.y - ch * 0.35f),
        Offset(center.x, center.y - ch * 0.55f),
        Offset(center.x + cw * 0.63f, center.y - ch * 0.35f)
    )
    for (tip in tips) {
        drawCircle(
            color = Color(0xFFFFF5CC).copy(alpha = alpha),
            radius = pearlR,
            center = tip
        )
        drawCircle(
            color = Color(0xFF7A5410).copy(alpha = alpha),
            radius = pearlR,
            center = tip,
            style = Stroke(width = (radius * 0.025f).coerceAtLeast(0.7f))
        )
    }
}
