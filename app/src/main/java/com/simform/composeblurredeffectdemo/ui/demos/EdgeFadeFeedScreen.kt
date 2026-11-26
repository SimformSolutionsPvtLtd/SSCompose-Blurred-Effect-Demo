package com.simform.composeblurredeffectdemo.ui.demos

import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.simform.composeblurredeffectdemo.shader.rememberShaderTime
import com.simform.composeblurredeffectdemo.ui.components.AuroraBackground
import com.simform.composeblurredeffectdemo.ui.components.ControlPanel
import com.simform.composeblurredeffectdemo.ui.components.LabeledSlider
import kotlin.random.Random

/**
 * Demo 1: scroll-reactive edge blur.
 *
 * A 4-stop `BlurRadiusSpec.verticalGradient` keeps the middle of the list sharp and melts content
 * into the header and the controls. The top stop only grows once you've scrolled away from the
 * top; the bottom stop relaxes when you reach the end. Scroll state is read inside the `blur { }`
 * block, so scrolling only re-runs the layer and never recomposes.
 */
@RequiresApi(33)
@Composable
fun EdgeFadeFeedScreen(contentPadding: PaddingValues) {
    val time = rememberShaderTime()
    val listState = rememberLazyListState()
    var edgeBlur by remember { mutableFloatStateOf(26f) }
    var fadeDepth by remember { mutableFloatStateOf(0.2f) }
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
            itemsIndexed(FeedItems) { index, item -> FeedCard(index, item) }
        }

        ControlPanel(Modifier.align(Alignment.BottomCenter).padding(bottom = contentPadding.calculateBottomPadding())) {
            LabeledSlider("Edge blur", edgeBlur, { edgeBlur = it }, 0f..48f, "${edgeBlur.toInt()}dp")
            LabeledSlider("Fade depth", fadeDepth, { fadeDepth = it }, 0.06f..0.4f, "${(fadeDepth * 100).toInt()}%")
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

@Composable
private fun FeedCard(index: Int, item: FeedItem) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Color(0xF0121420))
            .border(1.dp, Color.White.copy(alpha = 0.07f), CardShape)
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(170.dp)
                .background(Brush.linearGradient(item.colors))
        ) {
            // Deterministic "bokeh" per card so blur is clearly visible.
            val rnd = Random(index)
            repeat(14) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.12f + rnd.nextFloat() * 0.3f),
                    radius = size.minDimension * (0.03f + rnd.nextFloat() * 0.12f),
                    center = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height),
                )
            }
        }
        Column(Modifier.padding(16.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(item.meta, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f))
        }
    }
}
