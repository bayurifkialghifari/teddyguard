package com.karuhundeveloper.teddyguard.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.karuhundeveloper.teddyguard.ui.theme.TeddyTheme
import androidx.compose.foundation.Canvas

/**
 * The TeddyGuard mark: a shield with bear ears, eyes and a muzzle.
 */
@Composable
fun TeddyMark(
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = TeddyTheme.palette

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        if (active) {
            val center = Offset(width * 0.5f, height * 0.46f)
            val radius = width * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        // Ears sit behind the shield.
        drawCircle(palette.accent, radius = width * 0.105f, center = Offset(width * 0.30f, height * 0.205f))
        drawCircle(palette.accent, radius = width * 0.105f, center = Offset(width * 0.70f, height * 0.205f))

        val shield = Path().apply {
            moveTo(width * 0.16f, height * 0.20f)
            lineTo(width * 0.84f, height * 0.20f)
            lineTo(width * 0.84f, height * 0.55f)
            cubicTo(
                width * 0.84f, height * 0.74f,
                width * 0.69f, height * 0.87f,
                width * 0.50f, height * 0.94f,
            )
            cubicTo(
                width * 0.31f, height * 0.87f,
                width * 0.16f, height * 0.74f,
                width * 0.16f, height * 0.55f,
            )
            close()
        }
        drawPath(shield, palette.accent)

        drawOval(
            color = Color(0xFFFFF3E4),
            topLeft = Offset(width * 0.36f, height * 0.50f),
            size = Size(width * 0.28f, height * 0.22f),
        )

        val ink = Color(0xFF2A1A12)
        drawCircle(ink, radius = width * 0.030f, center = Offset(width * 0.40f, height * 0.425f))
        drawCircle(ink, radius = width * 0.030f, center = Offset(width * 0.60f, height * 0.425f))
        drawCircle(ink, radius = width * 0.040f, center = Offset(width * 0.50f, height * 0.535f))

        val smile = Path().apply {
            moveTo(width * 0.45f, height * 0.59f)
            quadraticTo(width * 0.50f, height * 0.65f, width * 0.55f, height * 0.59f)
        }
        drawPath(
            path = smile,
            color = palette.accent,
            style = Stroke(width = width * 0.018f, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun TeddyToggle(
    checked: Boolean,
    enabled: Boolean,
    starting: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = TeddyTheme.palette
    val interactionSource = MutableInteractionSource()
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        label = "toggleScale",
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) palette.accent else palette.trackOff,
        animationSpec = tween(200),
        label = "trackColor",
    )
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 112.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "knobOffset",
    )

    Box(
        modifier = modifier
            .width(208.dp)
            .size(width = 208.dp, height = 96.dp)
            .scale(scale)
            .clip(RoundedCornerShape(48.dp))
            .background(trackColor)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange,
            )
            .padding(8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = knobOffset)
                .size(80.dp)
                .shadow(if (checked) 8.dp else 4.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            if (starting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = palette.accent,
                )
            }
        }
    }
}
