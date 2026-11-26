package com.simform.composeblurredeffectdemo.ui.demos

import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.isCrossWindowBlurEnabled
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.simform.composeblurredeffectdemo.shader.AgslShaders
import com.simform.composeblurredeffectdemo.shader.rememberShaderTime
import com.simform.composeblurredeffectdemo.ui.components.AuroraBackground
import com.simform.composeblurredeffectdemo.ui.components.ControlPanel
import com.simform.composeblurredeffectdemo.ui.components.LabeledSlider
import kotlin.random.Random

/**
 * Demo 1: scroll-reactive edge blur, plus the Compose 1.13 window and border additions.
 *
 *  - A 4-stop `BlurRadiusSpec.verticalGradient` keeps the middle of the list sharp and melts content
 *    into the header and the controls. The top stop only grows once you've scrolled away from the
 *    top; the bottom stop relaxes when you reach the end.
 *  - A "Featured" row uses `BlurRadiusSpec.horizontalGradient` so its left and right edges soften
 *    only while there is more to scroll in that direction.
 *  - Tapping a card opens a `Dialog` that uses the new `DialogProperties` blur options, with a
 *    fallback when `WindowInfo.isCrossWindowBlurEnabled` is false, and an animated AGSL
 *    `Modifier.border`.
 *
 * Scroll state is read inside the `blur { }` blocks, so scrolling only re-runs the layer and never
 * recomposes.
 */
@RequiresApi(33)
@Composable
fun EdgeFadeFeedScreen(contentPadding: PaddingValues) {
    val time = rememberShaderTime()
    val listState = rememberLazyListState()
    var edgeBlur by remember { mutableFloatStateOf(26f) }
    var fadeDepth by remember { mutableFloatStateOf(0.2f) }
    var opened by remember { mutableStateOf<FeedItem?>(null) }
    val bottomEdge by animateFloatAsState(if (listState.canScrollForward) 1f else 0f, label = "bottomEdge")

    Box(Modifier.fillMaxSize()) {
        AuroraBackground(time, Modifier.fillMaxSize())

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .blur {
                    val topEdge = if (listState.firstVisibleItemIndex > 0) 1f
                    else (listState.firstVisibleItemScrollOffset / 240f).coerceIn(0f, 1f)
                    blurRadiusSpec = BlurRadiusSpec.verticalGradient(
                        listOf(
                            BlurStop(fraction = 0f, radius = (edgeBlur * topEdge).dp),
                            BlurStop(fraction = fadeDepth, radius = 0.dp),
                            BlurStop(fraction = 1f - fadeDepth, radius = 0.dp),
                            BlurStop(fraction = 1f, radius = (edgeBlur * bottomEdge).dp),
                        )
                    )
                },
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 170.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { FeaturedRow(edgeBlur, onOpen = { opened = it }) }
            itemsIndexed(FeedItems) { index, item -> FeedCard(index, item, onClick = { opened = item }) }
        }

        ControlPanel(Modifier.align(Alignment.BottomCenter).padding(bottom = contentPadding.calculateBottomPadding())) {
            LabeledSlider("Edge blur", edgeBlur, { edgeBlur = it }, 0f..48f, "${edgeBlur.toInt()}dp")
            LabeledSlider("Fade depth", fadeDepth, { fadeDepth = it }, 0.06f..0.4f, "${(fadeDepth * 100).toInt()}%")
        }

        opened?.let { item -> FrameDialog(item, time, onDismiss = { opened = null }) }
    }
}

/** Horizontal carousel whose edges blur only while there is more to scroll that way. */
@RequiresApi(33)
@Composable
private fun FeaturedRow(edgeBlur: Float, onOpen: (FeedItem) -> Unit) {
    val rowState = rememberLazyListState()
    val startEdge by animateFloatAsState(if (rowState.canScrollBackward) 1f else 0f, label = "startEdge")
    val endEdge by animateFloatAsState(if (rowState.canScrollForward) 1f else 0f, label = "endEdge")

    Column {
        Text(
            "Featured",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        LazyRow(
            state = rowState,
            modifier = Modifier
                .fillMaxWidth()
                .blur {
                    blurRadiusSpec = BlurRadiusSpec.horizontalGradient(
                        listOf(
                            BlurStop(fraction = 0f, radius = (edgeBlur * 0.6f * startEdge).dp),
                            BlurStop(fraction = 0.15f, radius = 0.dp),
                            BlurStop(fraction = 0.85f, radius = 0.dp),
                            BlurStop(fraction = 1f, radius = (edgeBlur * 0.6f * endEdge).dp),
                        )
                    )
                },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(FeedItems.take(8)) { index, item -> FeaturedTile(index, item, onClick = { onOpen(item) }) }
        }
    }
}

@Composable
private fun FeaturedTile(index: Int, item: FeedItem, onClick: () -> Unit) {
    Column(
        Modifier
            .width(132.dp)
            .clip(TileShape)
            .background(Color(0xF0121420))
            .clickable(onClick = onClick)
    ) {
        Bokeh(index + 100, item.colors, Modifier.fillMaxWidth().height(84.dp))
        Text(
            item.title,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

/**
 * Dialog that blurs the window behind it using the Compose 1.13 `DialogProperties` blur options.
 * Cross-window blur can be off (unsupported GPU, battery saver), so the scrim and card get more
 * opaque in that case to keep the text readable.
 */
@RequiresApi(33)
@Composable
private fun FrameDialog(item: FeedItem, time: State<Float>, onDismiss: () -> Unit) {
    val blurEnabled = LocalWindowInfo.current.isCrossWindowBlurEnabled
    val glow = remember { RuntimeShader(AgslShaders.GLOW_BORDER) }
    val glowBrush = remember(glow) { ShaderBrush(glow) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            blurBehindRadius = 16.dp,
            backgroundBlurRadius = 32.dp,
            scrimAlpha = if (blurEnabled) 0.25f else 0.6f,
            windowShape = DialogShape,
        ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                // Reading time here redraws the border every frame without recomposing.
                .drawWithContent {
                    glow.setFloatUniform("resolution", size.width, size.height)
                    glow.setFloatUniform("time", time.value)
                    drawContent()
                }
                .border(2.dp, glowBrush, DialogShape)
                .clip(DialogShape)
                .background(Color(0xFF121420).copy(alpha = if (blurEnabled) 0.55f else 0.94f))
                .padding(20.dp)
        ) {
            Bokeh(FeedItems.indexOf(item), item.colors, Modifier.fillMaxWidth().height(150.dp).clip(TileShape))
            Spacer(Modifier.height(14.dp))
            Text(item.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(item.meta, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f))
            Spacer(Modifier.height(12.dp))
            Text(
                if (blurEnabled) {
                    "Behind this card: blurBehindRadius 16dp and backgroundBlurRadius 32dp. The border is an AGSL RuntimeShader."
                } else {
                    "Window blur is turned off on this device right now (battery saver or GPU support), so a darker scrim is used instead."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.8f),
            )
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Close") }
        }
    }
}

private class FeedItem(val title: String, val meta: String, val colors: List<Color>)

private val Palettes = listOf(
    listOf(Color(0xFFFF6B6B), Color(0xFFFFD93D)),
    listOf(Color(0xFF4D96FF), Color(0xFF6BCB77)),
    listOf(Color(0xFFB66DFF), Color(0xFFFF6FB5)),
    listOf(Color(0xFF00C9A7), Color(0xFF845EC2)),
    listOf(Color(0xFFFF9671), Color(0xFFFFC75F)),
    listOf(Color(0xFF2C73D2), Color(0xFF0081CF)),
)

private val Titles = listOf(
    "Kyoto, after the rain", "Neon tide", "Salt flats at noon", "Glasshouse",
    "Midnight laundromat", "Paper lanterns", "Coastline, 6:04am", "Velvet hour",
    "Concrete garden", "Signal & noise", "Tram 12", "The long exposure",
)

private val FeedItems = List(24) { i ->
    FeedItem(
        title = Titles[i % Titles.size],
        meta = "Frame ${i + 1} · ${listOf("24mm", "35mm", "50mm", "85mm")[i % 4]} · f/${listOf("1.4", "2", "2.8", "4")[i % 4]}",
        colors = Palettes[i % Palettes.size],
    )
}

private val CardShape = RoundedCornerShape(22.dp)
private val TileShape = RoundedCornerShape(16.dp)
private val DialogShape = RoundedCornerShape(28.dp)

@Composable
private fun FeedCard(index: Int, item: FeedItem, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Color(0xF0121420))
            .border(1.dp, Color.White.copy(alpha = 0.07f), CardShape)
            .clickable(onClick = onClick)
    ) {
        Bokeh(index, item.colors, Modifier.fillMaxWidth().height(170.dp))
        Column(Modifier.padding(16.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(item.meta, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f))
        }
    }
}

/** Gradient with deterministic "bokeh" circles, so blur is clearly visible. */
@Composable
private fun Bokeh(seed: Int, colors: List<Color>, modifier: Modifier) {
    Canvas(modifier.background(Brush.linearGradient(colors))) {
        val rnd = Random(seed)
        repeat(14) {
            drawCircle(
                color = Color.White.copy(alpha = 0.12f + rnd.nextFloat() * 0.3f),
                radius = size.minDimension * (0.03f + rnd.nextFloat() * 0.12f),
                center = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height),
            )
        }
    }
}
