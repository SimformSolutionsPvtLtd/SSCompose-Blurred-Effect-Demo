package com.simform.composeblurredeffectdemo.ui.components

import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.simform.composeblurredeffectdemo.shader.AgslShaders
import kotlin.math.max
import kotlin.random.Random

/** Full-bleed animated aurora painted by an AGSL [RuntimeShader] through a [ShaderBrush]. */
@RequiresApi(33)
@Composable
fun AuroraBackground(time: State<Float>, modifier: Modifier = Modifier) {
    val shader = remember { RuntimeShader(AgslShaders.AURORA) }
    val brush = remember(shader) { ShaderBrush(shader) }
    Spacer(
        modifier.drawBehind {
            shader.setFloatUniform("resolution", size.width, size.height)
            shader.setFloatUniform("time", time.value)
            drawRect(brush)
        }
    )
}

// region City scene ---------------------------------------------------------------------------

private class SceneRect(val l: Float, val t: Float, val r: Float, val b: Float, val color: Color)

private class CityModel(
    val buildings: List<SceneRect>,
    val windows: List<SceneRect>,
    val stars: List<Offset>,
)

private const val GROUND = 0.8f

private val WindowColors = listOf(
    Color(0xFFFFD27A), Color(0xFFFFB45C), Color(0xFF7FE7FF), Color(0xFFFF7AC8), Color(0xFFFFF1C9),
)

/** Deterministic skyline in normalized 0..1 coordinates, tuned for portrait screens. */
private fun buildCity(seed: Int = 7): CityModel {
    val rnd = Random(seed)
    val buildings = mutableListOf<SceneRect>()
    val windows = mutableListOf<SceneRect>()
    data class Layer(val color: Color, val minH: Float, val maxH: Float, val count: Int, val glow: Float)
    val layers = listOf(
        Layer(Color(0xFF2B2452), 0.20f, 0.44f, 16, 0.45f),
        Layer(Color(0xFF1B1738), 0.15f, 0.34f, 12, 0.7f),
        Layer(Color(0xFF0F0D20), 0.10f, 0.25f, 9, 1f),
    )
    layers.forEachIndexed { li, layer ->
        var x = -0.03f + rnd.nextFloat() * 0.03f
        while (x < 1.02f) {
            val w = (1.1f / layer.count) * (0.7f + rnd.nextFloat() * 0.6f)
            val h = layer.minH + rnd.nextFloat() * (layer.maxH - layer.minH)
            val top = GROUND - h
            buildings += SceneRect(x, top, x + w, GROUND, layer.color)
            val cols = max(2, (w * 40).toInt())
            val rows = max(3, (h * 80).toInt())
            val cw = w / cols
            val rh = h / rows
            for (c in 0 until cols) for (r in 1 until rows) {
                if (rnd.nextFloat() < 0.42f - li * 0.04f) {
                    val color = WindowColors[rnd.nextInt(WindowColors.size)]
                    windows += SceneRect(
                        x + c * cw + cw * 0.25f, top + r * rh + rh * 0.25f,
                        x + c * cw + cw * 0.75f, top + r * rh + rh * 0.75f,
                        color.copy(alpha = layer.glow * (0.6f + rnd.nextFloat() * 0.4f)),
                    )
                }
            }
            x += w + rnd.nextFloat() * 0.012f
        }
    }
    val stars = List(90) { Offset(rnd.nextFloat(), rnd.nextFloat() * 0.45f) }
    return CityModel(buildings, windows, stars)
}

/**
 * A detail-heavy procedural night city: thousands of lit windows, neon signage and a road.
 * High-frequency detail makes every blur radius change easy to see.
 */
@Composable
fun CityScene(modifier: Modifier = Modifier) {
    val city = remember { buildCity() }
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFF080B26),
                0.42f to Color(0xFF34195A),
                0.66f to Color(0xFFB13F6C),
                GROUND to Color(0xFFF59C5A),
                endY = h,
            )
        )
        city.stars.forEach { drawCircle(Color.White.copy(alpha = 0.7f), 1.2.dp.toPx(), Offset(it.x * w, it.y * h)) }

        val sun = Offset(w * 0.68f, h * 0.6f)
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFFFFE3A3), Color(0xFFFF8A5B).copy(alpha = 0.5f), Color.Transparent),
                center = sun, radius = w * 0.42f,
            ),
            radius = w * 0.42f, center = sun,
        )
        drawCircle(Color(0xFFFFE9BD), w * 0.1f, sun)

        city.buildings.forEach {
            drawRect(it.color, Offset(it.l * w, it.t * h), Size((it.r - it.l) * w, (it.b - it.t) * h))
        }
        city.windows.forEach {
            drawRect(it.color, Offset(it.l * w, it.t * h), Size((it.r - it.l) * w, (it.b - it.t) * h))
        }

        drawRect(Color(0xFF07060F), Offset(0f, GROUND * h), Size(w, (1 - GROUND) * h))
        val streakRnd = Random(3)
        repeat(26) {
            val y = h * (GROUND + 0.03f + streakRnd.nextFloat() * 0.16f)
            val x = streakRnd.nextFloat() * w
            val len = w * (0.08f + streakRnd.nextFloat() * 0.25f)
            val c = if (it % 3 == 0) Color(0xFFFF4D5E) else Color(0xFFFFF4D6)
            drawLine(c.copy(alpha = 0.75f), Offset(x, y), Offset(x + len, y), strokeWidth = 2.dp.toPx())
        }

        fun neon(text: String, color: Color, x: Float, y: Float, sizeSp: Int) = drawText(
            textMeasurer = textMeasurer,
            text = text,
            topLeft = Offset(x * w, y * h),
            style = TextStyle(
                color = color, fontSize = sizeSp.sp, fontWeight = FontWeight.Black,
                shadow = Shadow(color, blurRadius = 28f),
            ),
        )
        neon("HOTEL ATLAS", Color(0xFFFF5FA2), 0.06f, 0.6f, 20)
        neon("24H RAMEN", Color(0xFF5FF2FF), 0.52f, 0.68f, 18)
        neon("OPEN", Color(0xFFB6FF5F), 0.32f, 0.73f, 26)
    }
}

// endregion
