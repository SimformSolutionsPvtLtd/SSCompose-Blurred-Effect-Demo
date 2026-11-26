package com.simform.composeblurredeffectdemo.ui.demos

import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.simform.composeblurredeffectdemo.ui.components.CityScene
import com.simform.composeblurredeffectdemo.ui.components.ControlPanel
import com.simform.composeblurredeffectdemo.ui.components.LabeledSlider
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private enum class FocusMode(val label: String) { TiltShift("Tilt-shift"), Spotlight("Spotlight") }

/**
 * Demo 2: a camera-style focus tool built on the gradient specs.
 *
 *  - Tilt-shift: an angled 4-stop `BlurRadiusSpec.linearGradient` with a sharp band you drag
 *    anywhere on screen (your finger is projected onto the gradient line).
 *  - Spotlight: a `BlurRadiusSpec.radialGradient` whose center chases your finger on a spring.
 */
@RequiresApi(33)
@Composable
fun FocusStudioScreen(contentPadding: PaddingValues) {
    var mode by remember { mutableStateOf(FocusMode.TiltShift) }
    var maxBlur by remember { mutableFloatStateOf(22f) }
    var angle by remember { mutableFloatStateOf(-12f) }
    var bandHalf by remember { mutableFloatStateOf(0.1f) }
    var focus by remember { mutableFloatStateOf(0.45f) }
    var falloff by remember { mutableFloatStateOf(240f) }
    var widthPx by remember { mutableFloatStateOf(0f) }
    var heightPx by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val spot = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val guideAlpha by animateFloatAsState(if (dragging) 0.9f else 0.3f, label = "guides")
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged {
                    widthPx = it.width.toFloat()
                    heightPx = it.height.toFloat()
                    if (spot.value == Offset.Zero) scope.launch { spot.snapTo(Offset(widthPx / 2f, heightPx * 0.62f)) }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        fun handle(p: Offset) = when (mode) {
                            FocusMode.TiltShift -> focus = gradientLine(widthPx, heightPx, angle).fractionOf(p)
                            FocusMode.Spotlight -> {
                                scope.launch { spot.animateTo(p, spring(0.65f, Spring.StiffnessMediumLow)) }
                                Unit
                            }
                        }
                        val down = awaitFirstDown()
                        dragging = true
                        handle(down.position)
                        drag(down.id) {
                            handle(it.position)
                            it.consume()
                        }
                        dragging = false
                    }
                }
                .blur {
                    edgeTreatment = BlurredEdgeTreatment.Rectangle
                    blurRadiusSpec = when (mode) {
                        FocusMode.TiltShift -> {
                            // Geometry is in Dp: BlurScope.size is the layer size in Dp.
                            val line = gradientLine(size.width.value, size.height.value, angle)
                            val a = (focus - bandHalf).coerceIn(0f, 1f)
                            val b = (focus + bandHalf).coerceIn(0f, 1f)
                            BlurRadiusSpec.linearGradient(
                                start = DpOffset(line.sx.dp, line.sy.dp),
                                end = DpOffset(line.ex.dp, line.ey.dp),
                                stops = listOf(
                                    BlurStop(0f, maxBlur.dp),
                                    BlurStop(a, 0.dp),
                                    BlurStop(b, 0.dp),
                                    BlurStop(1f, maxBlur.dp),
                                ),
                            )
                        }

                        FocusMode.Spotlight -> BlurRadiusSpec.radialGradient(
                            stops = listOf(BlurStop(0f, 0.dp), BlurStop(0.35f, 0.dp), BlurStop(1f, maxBlur.dp)),
                            center = DpOffset(spot.value.x.toDp(), spot.value.y.toDp()),
                            fallOffRadius = falloff.dp,
                        )
                    }
                }
        ) {
            CityScene(Modifier.fillMaxSize())
        }

        // Focus guides drawn on top, unblurred.
        Canvas(Modifier.fillMaxSize()) {
            val color = Color.White.copy(alpha = guideAlpha)
            val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
            when (mode) {
                FocusMode.TiltShift -> {
                    val line = gradientLine(size.width, size.height, angle)
                    val perp = line.perpendicular()
                    val reach = hypot(size.width, size.height)
                    listOf(focus - bandHalf, focus + bandHalf).forEach { f ->
                        val p = line.pointAt(f.coerceIn(0f, 1f))
                        drawLine(color, p - perp * reach, p + perp * reach, 1.5.dp.toPx(), pathEffect = dash)
                    }
                }

                FocusMode.Spotlight -> {
                    drawCircle(color, falloff.dp.toPx() * 0.35f, spot.value, style = Stroke(1.5.dp.toPx(), pathEffect = dash))
                    drawCircle(color.copy(alpha = color.alpha * 0.4f), falloff.dp.toPx(), spot.value, style = Stroke(1.dp.toPx(), pathEffect = dash))
                }
            }
        }

        ControlPanel(Modifier.align(Alignment.BottomCenter).padding(bottom = contentPadding.calculateBottomPadding())) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusMode.entries.forEach { m ->
                    FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.label) })
                }
            }
            LabeledSlider("Max blur", maxBlur, { maxBlur = it }, 0f..40f, "${maxBlur.toInt()}dp")
            when (mode) {
                FocusMode.TiltShift -> {
                    LabeledSlider("Angle", angle, { angle = it }, -75f..75f, "${angle.toInt()}°")
                    LabeledSlider("Focus band", bandHalf, { bandHalf = it }, 0.02f..0.3f, "${(bandHalf * 200).toInt()}%")
                }

                FocusMode.Spotlight ->
                    LabeledSlider("Falloff", falloff, { falloff = it }, 80f..420f, "${falloff.toInt()}dp")
            }
        }
    }
}

/** A gradient line through the layer center at [angleDeg] (0° = toward top) that spans it exactly. */
private class GradientLine(val sx: Float, val sy: Float, val ex: Float, val ey: Float) {
    fun pointAt(f: Float) = Offset(sx + (ex - sx) * f, sy + (ey - sy) * f)

    fun fractionOf(p: Offset): Float {
        val vx = ex - sx
        val vy = ey - sy
        val len2 = vx * vx + vy * vy
        if (len2 == 0f) return 0.5f
        return (((p.x - sx) * vx + (p.y - sy) * vy) / len2).coerceIn(0f, 1f)
    }

    fun perpendicular(): Offset {
        val vx = ex - sx
        val vy = ey - sy
        val len = hypot(vx, vy).takeIf { it > 0f } ?: 1f
        return Offset(-vy / len, vx / len)
    }
}

private fun gradientLine(w: Float, h: Float, angleDeg: Float): GradientLine {
    val rad = Math.toRadians(angleDeg.toDouble())
    val dx = sin(rad).toFloat()
    val dy = -cos(rad).toFloat()
    val half = (abs(w * dx) + abs(h * dy)) / 2f
    val cx = w / 2f
    val cy = h / 2f
    return GradientLine(cx - dx * half, cy - dy * half, cx + dx * half, cy + dy * half)
}
