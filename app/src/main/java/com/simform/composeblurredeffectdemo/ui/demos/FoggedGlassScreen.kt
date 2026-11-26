package com.simform.composeblurredeffectdemo.ui.demos

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.simform.composeblurredeffectdemo.shader.AgslShaders
import com.simform.composeblurredeffectdemo.shader.rememberShaderTime
import com.simform.composeblurredeffectdemo.ui.components.CityScene
import com.simform.composeblurredeffectdemo.ui.components.ControlPanel
import com.simform.composeblurredeffectdemo.ui.components.LabeledSlider
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Demo 3: a fogged-up window you can wipe with your finger, and it slowly fogs over again.
 *
 * The blur radius map comes from `BlurRadiusSpec.shader(maxRadius) { RuntimeShader }`. The AGSL
 * shader combines three things:
 *  1. a low-res bitmap mask you paint with your finger (passed as a child `uniform shader`),
 *  2. animated value noise so the condensation looks uneven,
 *  3. procedural drips that cut clear streaks.
 * The same AGSL source, with a pale tint, also paints the frost highlight on top.
 */
@RequiresApi(33)
@Composable
fun FoggedGlassScreen(contentPadding: PaddingValues) {
    val time = rememberShaderTime()
    var layerSize by remember { mutableStateOf(IntSize.Zero) }
    val fog = remember(layerSize) { if (layerSize == IntSize.Zero) null else FogMask(layerSize) }
    var maskVersion by remember { mutableIntStateOf(0) }
    var maxBlur by remember { mutableFloatStateOf(24f) }
    var regrow by remember { mutableFloatStateOf(0.4f) }
    var brush by remember { mutableFloatStateOf(36f) }
    var wiped by remember { mutableStateOf(false) }
    val hintAlpha by animateFloatAsState(if (wiped) 0f else 1f, label = "hint")

    // Two instances of the same AGSL: uniforms are snapshotted per effect/draw, so the mask and
    // the frost tint need separate shader objects.
    val maskShader = remember { RuntimeShader(AgslShaders.FOG_MASK) }
    val frostShader = remember { RuntimeShader(AgslShaders.FOG_MASK) }
    val frostBrush = remember(frostShader) { ShaderBrush(frostShader) }

    fun RuntimeShader.bind(f: FogMask, w: Float, h: Float, tint: FloatArray): RuntimeShader = apply {
        setInputShader("fog", f.shader)
        setFloatUniform("maskScale", f.scaleX, f.scaleY)
        setFloatUniform("resolution", w, h)
        setFloatUniform("time", time.value)
        setFloatUniform("tint", tint)
    }

    // Hoisted per the API guidance; the shader block re-runs on every layer resolve.
    val blurSpec = remember(fog, maxBlur) {
        fog?.let { f ->
            BlurRadiusSpec.shader(maxRadius = maxBlur.dp) { sizePx ->
                maskShader.bind(f, sizePx.width, sizePx.height, MaskTint)
            }
        }
    }

    // Regrow the fog and tick the mask version once per frame.
    LaunchedEffect(fog) {
        val f = fog ?: return@LaunchedEffect
        var frame = 0
        while (true) {
            withFrameNanos { }
            if (++frame % 2 == 0) {
                val amount = (regrow * 4f).roundToInt()
                if (amount > 0) f.regrow(amount)
            }
            maskVersion++
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged { layerSize = it }
                .pointerInput(fog) {
                    val f = fog ?: return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        wiped = true
                        var last = down.position
                        f.wipe(last, last, brush.dp.toPx())
                        drag(down.id) {
                            f.wipe(last, it.position, brush.dp.toPx())
                            last = it.position
                            it.consume()
                        }
                    }
                }
                .blur {
                    // Reading these states makes the blur layer re-resolve every frame.
                    maskVersion
                    time.value
                    blurSpec?.let { blurRadiusSpec = it }
                }
        ) {
            CityScene(Modifier.fillMaxSize())
        }

        // Frost highlight: same AGSL, premultiplied pale tint, drawn unblurred on top.
        Spacer(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    maskVersion
                    val f = fog ?: return@drawBehind
                    frostShader.bind(f, size.width, size.height, FrostTint)
                    drawRect(frostBrush)
                }
        )

        Text(
            "Drag to wipe the glass",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier.align(Alignment.Center).alpha(hintAlpha),
        )

        ControlPanel(Modifier.align(Alignment.BottomCenter).padding(bottom = contentPadding.calculateBottomPadding())) {
            LabeledSlider("Fog blur", maxBlur, { maxBlur = it }, 4f..40f, "${maxBlur.toInt()}dp")
            LabeledSlider("Re-fog speed", regrow, { regrow = it }, 0f..1f, "${(regrow * 100).toInt()}%")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    LabeledSlider("Finger size", brush, { brush = it }, 16f..80f, "${brush.toInt()}dp")
                }
                FilledTonalButton(onClick = { fog?.refill() }, modifier = Modifier.padding(start = 12.dp)) {
                    Text("Breathe")
                }
            }
        }
    }
}

private val MaskTint = floatArrayOf(0f, 0f, 0f, 1f)
private val FrostTint = floatArrayOf(0.13f, 0.14f, 0.16f, 0.16f)

/** Low-res alpha mask: 255 = fully fogged, 0 = wiped clear. */
@RequiresApi(33)
private class FogMask(layer: IntSize, scale: Float = 1f / 6f) {
    val bitmap: Bitmap = Bitmap.createBitmap(
        max(1, (layer.width * scale).roundToInt()),
        max(1, (layer.height * scale).roundToInt()),
        Bitmap.Config.ARGB_8888,
    ).apply { eraseColor(android.graphics.Color.BLACK) }

    val scaleX = bitmap.width / layer.width.toFloat()
    val scaleY = bitmap.height / layer.height.toFloat()

    val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        filterMode = BitmapShader.FILTER_MODE_LINEAR
    }

    private val canvas = Canvas(bitmap)
    private val wipePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = android.graphics.Color.BLACK
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }
    private val regrowPaint = Paint().apply { color = android.graphics.Color.BLACK }

    fun wipe(from: Offset, to: Offset, brushPx: Float) {
        val width = brushPx * scaleX
        if (width != wipePaint.strokeWidth) {
            wipePaint.strokeWidth = width
            wipePaint.maskFilter = BlurMaskFilter(max(0.5f, width * 0.35f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawLine(from.x * scaleX, from.y * scaleY, to.x * scaleX, to.y * scaleY, wipePaint)
    }

    /** SRC_OVER a faint black fill so alpha creeps back toward fully fogged. */
    fun regrow(alpha: Int) {
        regrowPaint.alpha = alpha
        canvas.drawPaint(regrowPaint)
    }

    fun refill() = bitmap.eraseColor(android.graphics.Color.BLACK)
}
