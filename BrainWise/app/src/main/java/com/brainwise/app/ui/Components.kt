package com.brainwise.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun BWCard(
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column(Modifier.padding(20.dp), content = content)
    }
}

@Composable
fun ShimmerBox(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "shimmer")
    val a by t.animateFloat(
        initialValue = 0.2f, targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "alpha",
    )
    Box(modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.outline.copy(alpha = a)))
}

/** Two pulsing hemispheres inside a progress ring; the colour and ring show how close you are to your limit. */
@Composable
fun BrainView(progress: Float, color: Color, track: Color, size: Dp = 180.dp) {
    val t = rememberInfiniteTransition(label = "brain")
    val pulse by t.animateFloat(
        initialValue = 1f, targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(800), label = "progress")
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 10.dp.toPx()
        val inset = stroke / 2
        val arcSize = Size(w - stroke, h - stroke)
        drawArc(track, -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        drawArc(color, -90f, 360f * p, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        scale(pulse, Offset(w / 2, h / 2)) {
            val bw = w * 0.27f
            val bh = h * 0.36f
            drawOval(color, Offset(w / 2 - bw, h / 2 - bh / 2), Size(bw, bh))
            drawOval(color.copy(alpha = 0.7f), Offset(w / 2, h / 2 - bh / 2), Size(bw, bh))
            drawLine(Color.White.copy(alpha = 0.7f), Offset(w / 2, h / 2 - bh / 2 + 8f), Offset(w / 2, h / 2 + bh / 2 - 8f), 3.dp.toPx(), StrokeCap.Round)
            drawArc(Color.White.copy(alpha = 0.45f), 200f, 140f, false, Offset(w / 2 - bw * 0.8f, h / 2 - bh * 0.3f), Size(bw * 0.6f, bh * 0.5f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            drawArc(Color.White.copy(alpha = 0.45f), 200f, 140f, false, Offset(w / 2 + bw * 0.2f, h / 2 - bh * 0.3f), Size(bw * 0.6f, bh * 0.5f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}
