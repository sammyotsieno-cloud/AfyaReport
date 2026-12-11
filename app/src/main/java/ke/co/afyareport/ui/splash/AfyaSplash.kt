package ke.co.afyareport.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ke.co.afyareport.ui.theme.HandStyle
import kotlinx.coroutines.delay

/**
 * A register page fills with ruled lines, a heartbeat draws itself across it and turns into a tick,
 * then the AFYAREPORT stamp lands. Tap anywhere to skip. Calls [onDone] once.
 */
@Composable
fun AfyaSplash(onDone: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val draw = remember { Animatable(0f) }
    val stamp = remember { Animatable(0f) }
    var finished by remember { mutableStateOf(false) }
    fun finish() {
        if (!finished) {
            finished = true
            onDone()
        }
    }
    LaunchedEffect(Unit) {
        draw.animateTo(1f, tween(1400, easing = LinearEasing))
        stamp.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 260f))
        delay(450)
        finish()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(scheme.background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val left = w * 0.06f
            val right = w * 0.94f
            val top = h * 0.07f
            val bottom = h * 0.93f
            drawRoundRect(scheme.surfaceContainerLowest, Offset(left, top), Size(right - left, bottom - top), CornerRadius(18f))
            drawRoundRect(scheme.outline, Offset(left, top), Size(right - left, bottom - top), CornerRadius(18f), style = Stroke(2f))
            val lines = 16
            val gap = (bottom - top - 40f) / lines
            for (i in 1..lines) {
                val a = ((draw.value * 2.2f) - i * 0.07f).coerceIn(0f, 1f)
                val y = top + 20f + i * gap
                drawLine(scheme.outlineVariant.copy(alpha = a), Offset(left + w * 0.1f, y), Offset(right - 24f, y), 1.5f)
            }
            drawLine(scheme.primary.copy(alpha = 0.45f), Offset(left + w * 0.095f, top), Offset(left + w * 0.095f, bottom), 2f)
            for (k in 1..3) drawCircle(scheme.outline.copy(alpha = 0.55f), 11f, Offset(left + w * 0.04f, top + (bottom - top) * k / 4f))

            val x0 = left + w * 0.12f
            val x1 = right - w * 0.04f
            val mid = h * 0.45f
            val amp = h * 0.075f
            fun px(t: Float) = x0 + (x1 - x0) * t
            val path = Path().apply {
                moveTo(x0, mid)
                lineTo(px(0.14f), mid)
                quadraticBezierTo(px(0.17f), mid - amp * 0.4f, px(0.20f), mid)
                lineTo(px(0.25f), mid)
                lineTo(px(0.28f), mid + amp * 0.3f)
                lineTo(px(0.32f), mid - amp * 1.7f)
                lineTo(px(0.36f), mid + amp * 0.6f)
                lineTo(px(0.39f), mid)
                quadraticBezierTo(px(0.45f), mid - amp * 0.7f, px(0.51f), mid)
                lineTo(px(0.60f), mid)
                lineTo(px(0.70f), mid + amp * 0.7f)
                lineTo(px(0.92f), mid - amp * 1.5f)
            }
            val measure = PathMeasure()
            measure.setPath(path, false)
            val part = Path()
            measure.getSegment(0f, measure.length * draw.value, part, true)
            drawPath(part, scheme.primary, style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            if (draw.value < 1f) drawCircle(scheme.primary, 11f, measure.getPosition(measure.length * draw.value))
        }
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier
                    .graphicsLayer {
                        val s = 0.55f + 0.45f * stamp.value
                        scaleX = s
                        scaleY = s
                        alpha = stamp.value.coerceIn(0f, 1f)
                        rotationZ = -7f
                    }
                    .border(3.dp, scheme.primary, RoundedCornerShape(6.dp))
                    .padding(horizontal = 22.dp, vertical = 10.dp)
            ) {
                Text(
                    "AFYAREPORT",
                    style = MaterialTheme.typography.headlineMedium,
                    color = scheme.primary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Every visit counted.",
                style = HandStyle.copy(fontSize = 24.sp),
                color = scheme.secondary,
                modifier = Modifier.alpha(stamp.value.coerceIn(0f, 1f))
            )
        }
    }
}
