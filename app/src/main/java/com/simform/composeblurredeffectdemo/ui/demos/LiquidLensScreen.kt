package com.simform.composeblurredeffectdemo.ui.demos

import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.simform.composeblurredeffectdemo.shader.AgslShaders
import com.simform.composeblurredeffectdemo.shader.rememberShaderTime
import com.simform.composeblurredeffectdemo.ui.components.AuroraBackground
import com.simform.composeblurredeffectdemo.ui.components.ControlPanel
import com.simform.composeblurredeffectdemo.ui.components.LabeledSlider
import kotlinx.coroutines.launch
import android.graphics.RenderEffect as PlatformRenderEffect

/**
 * Demo 4: a draggable liquid-glass lens.
 *
 * A custom AGSL RenderEffect (refraction, chromatic dispersion and specular highlights) is
 * *chained* with a radial progressive blur. The blur comes from the low-level
 * `BlurRadiusSpec.createRenderEffect(size, density)` and is centered on the lens, which gives a
 * shallow depth of field: sharp through the glass, soft everywhere else.
 */
@RequiresApi(33)
@Composable
fun LiquidLensScreen(contentPadding: PaddingValues) {
    val time = rememberShaderTime()
    val lensShader = remember { RuntimeShader(AgslShaders.LIQUID_LENS) }
    val center = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var radius by remember { mutableFloatStateOf(96f) }
    var magnify by remember { mutableFloatStateOf(0.35f) }
    var dispersion by remember { mutableFloatStateOf(0.05f) }
    var depthOfField by remember { mutableStateOf(true) }
    var dofBlur by remember { mutableFloatStateOf(16f) }
    var pressed by remember { mutableStateOf(false) }
    val squish by animateFloatAsState(
        if (pressed) 1.12f else 1f,
        spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMediumLow),
        label = "squish",
    )
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged {
                    if (center.value == Offset.Zero) {
                        scope.launch { center.snapTo(Offset(it.width / 2f, it.height * 0.4f)) }
                    }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        pressed = true
                        scope.launch { center.animateTo(down.position, spring(0.6f, Spring.StiffnessLow)) }
                        drag(down.id) {
                            scope.launch { center.animateTo(it.position, spring(0.75f, Spring.StiffnessMedium)) }
                            it.consume()
                        }
                        pressed = false
                    }
                }
                .graphicsLayer {
                    val c = center.value
                    val rPx = radius.dp.toPx() * squish
                    lensShader.setFloatUniform("center", c.x, c.y)
                    lensShader.setFloatUniform("radius", rPx)
                    lensShader.setFloatUniform("magnify", magnify)
                    lensShader.setFloatUniform("dispersion", dispersion)
                    lensShader.setFloatUniform("time", time.value)
                    val lens = PlatformRenderEffect.createRuntimeShaderEffect(lensShader, "content")

                    val effect = if (depthOfField) {
                        // Sharp inside the lens, ramping to dofBlur at 3× the lens radius.
                        val dof = BlurRadiusSpec.radialGradient(
                            stops = listOf(BlurStop(0f, 0.dp), BlurStop(1f / 3f, 0.dp), BlurStop(1f, dofBlur.dp)),
                            center = DpOffset(c.x.toDp(), c.y.toDp()),
                            fallOffRadius = (rPx * 3f).toDp(),
                        ).createRenderEffect(size = size, density = this, edgeTreatment = TileMode.Clamp)
                        // createChainEffect(outer, inner): blur first, then refract the result.
                        PlatformRenderEffect.createChainEffect(lens, dof.asAndroidRenderEffect())
                    } else {
                        lens
                    }
                    renderEffect = effect.asComposeRenderEffect()
                }
        ) {
            LensBackdrop(time)
        }

        ControlPanel(Modifier.align(Alignment.BottomCenter).padding(bottom = contentPadding.calculateBottomPadding())) {
            LabeledSlider("Lens radius", radius, { radius = it }, 56f..150f, "${radius.toInt()}dp")
            LabeledSlider("Magnify", magnify, { magnify = it }, 0f..0.6f, "×${"%.2f".format(1f / (1f - magnify))}")
            LabeledSlider("Dispersion", dispersion, { dispersion = it }, 0f..0.15f, "%.3f".format(dispersion))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    LabeledSlider("Depth of field", dofBlur, { dofBlur = it }, 0f..32f, "${dofBlur.toInt()}dp")
                }
                Switch(checked = depthOfField, onCheckedChange = { depthOfField = it }, modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
}

/** Grid + typography over the aurora: straight lines and text make refraction obvious. */
@RequiresApi(33)
@Composable
private fun LensBackdrop(time: State<Float>) {
    Box(Modifier.fillMaxSize()) {
        AuroraBackground(time, Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            val step = 28.dp.toPx()
            val line = Color.White.copy(alpha = 0.08f)
            var x = 0f
            while (x < size.width) { drawLine(line, Offset(x, 0f), Offset(x, size.height)); x += step }
            var y = 0f
            while (y < size.height) { drawLine(line, Offset(0f, y), Offset(size.width, y)); y += step }
        }
        Column(
            Modifier.padding(horizontal = 24.dp).padding(top = 150.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("LIQUID", fontSize = 76.sp, fontWeight = FontWeight.Black, color = Color.White, lineHeight = 76.sp)
            Text("GLASS", fontSize = 76.sp, fontWeight = FontWeight.Black, color = Color(0xFF7CF3D6), lineHeight = 76.sp)
            Text(
                "uniform shader content;\nhalf4 main(float2 coord) {\n  // refract · disperse · shine\n}",
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.75f),
            )
            Text(
                "Drag the lens around. The world outside it falls out of focus: an AGSL RenderEffect chained with a Compose 1.13 radial progressive blur.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.85f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(0xFFFF5F6D, 0xFFFFC371, 0xFF7CF3D6, 0xFF5F9CFF, 0xFFB79CFF).forEach {
                    Text("●", fontSize = 34.sp, color = Color(it))
                }
            }
        }
    }
}
