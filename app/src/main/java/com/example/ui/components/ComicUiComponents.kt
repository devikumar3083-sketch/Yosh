package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.ComicStyle
import com.example.ui.theme.HalftoneCobalt
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.PressVermilion
import com.example.ui.theme.SunlitMustard

@Composable
fun HalftonePaperBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    val dotColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.045f)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                val spacing = 22.dp.toPx()
                val radius = 1.6.dp.toPx()
                var y = spacing / 2f
                var row = 0
                while (y < size.height) {
                    val xOffset = if (row % 2 == 1) spacing / 2f else 0f
                    var x = xOffset + spacing / 2f
                    while (x < size.width) {
                        drawCircle(
                            color = dotColor,
                            radius = radius,
                            center = Offset(x, y)
                        )
                        x += spacing
                    }
                    y += spacing
                    row++
                }
            }
    ) {
        content()
    }
}

@Composable
fun ComicInkCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    shadowOffset: Dp = 3.dp,
    cornerRadius: Dp = 12.dp,
    borderWidth: Dp = 2.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val shadowColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
    Box(
        modifier = modifier
            .drawBehind {
                val off = shadowOffset.toPx()
                val r = cornerRadius.toPx()
                drawRoundRect(
                    color = shadowColor,
                    topLeft = Offset(off, off),
                    size = size,
                    cornerRadius = CornerRadius(r, r)
                )
            }
            .clip(shape)
            .background(containerColor)
            .border(BorderStroke(borderWidth, borderColor), shape)
    ) {
        Column(content = content)
    }
}

@Composable
fun InkBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f))
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            maxLines = 1
        )
    }
}

@Composable
fun StyleSwatchRow(
    style: ComicStyle,
    modifier: Modifier = Modifier
) {
    val colors = when (style) {
        ComicStyle.CLASSIC_INK -> listOf(PressVermilion, HalftoneCobalt, SunlitMustard)
        ComicStyle.MANGA -> listOf(Color(0xFF1A1A1A), Color(0xFF7D7D7D), Color(0xFFF0F0F0))
        ComicStyle.WATERCOLOR -> listOf(Color(0xFFCE7D6D), Color(0xFF6B9EB2), Color(0xFFE7C87D))
        ComicStyle.CYBER_NOIR -> listOf(Color(0xFF0F172A), Color(0xFF00E5FF), Color(0xFFFF2D95))
        ComicStyle.RETRO_POP -> listOf(Color(0xFFFF6B57), Color(0xFF2AA198), Color(0xFFF9C80E))
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        colors.forEach { swatch ->
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .border(1.dp, ObsidianInk.copy(alpha = 0.7f), CircleShape)
            )
        }
    }
}

@Composable
fun ComicShimmerBox(
    label: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "panel_shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    val base = MaterialTheme.colorScheme.surfaceContainer
    val highlight = MaterialTheme.colorScheme.surfaceContainerLowest
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(shift - 350f, shift - 350f),
        end = Offset(shift, shift)
    )
    Box(
        modifier = modifier.background(brush),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 3.dp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
