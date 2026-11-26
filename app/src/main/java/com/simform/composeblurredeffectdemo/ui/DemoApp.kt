package com.simform.composeblurredeffectdemo.ui

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.simform.composeblurredeffectdemo.ui.demos.EdgeFadeFeedScreen
import com.simform.composeblurredeffectdemo.ui.demos.FocusStudioScreen
import com.simform.composeblurredeffectdemo.ui.demos.FoggedGlassScreen
import com.simform.composeblurredeffectdemo.ui.demos.LiquidLensScreen

enum class Demo(val tab: String, val title: String, val api: String) {
    Feed("Feed", "Edge-Fade Feed", "verticalGradient(stops) · scroll-reactive"),
    Focus("Focus", "Focus Studio", "linearGradient tilt-shift · radialGradient spotlight"),
    Fog("Fog", "Fogged Glass", "BlurRadiusSpec.shader + wipeable AGSL mask"),
    Lens("Lens", "Liquid Lens", "AGSL RenderEffect + createRenderEffect()"),
}

@Composable
fun DemoApp() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        DemoShell()
    } else {
        UnsupportedScreen()
    }
}

@RequiresApi(33)
@Composable
private fun DemoShell() {
    var current by rememberSaveable { mutableStateOf(Demo.Feed) }
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val contentPadding = PaddingValues(
        top = safe.calculateTopPadding() + 84.dp,
        bottom = safe.calculateBottomPadding() + 72.dp,
    )

    Box(Modifier.fillMaxSize().background(Color(0xFF07080D))) {
        Crossfade(current, label = "demo") { demo ->
            when (demo) {
                Demo.Feed -> EdgeFadeFeedScreen(contentPadding)
                Demo.Focus -> FocusStudioScreen(contentPadding)
                Demo.Fog -> FoggedGlassScreen(contentPadding)
                Demo.Lens -> LiquidLensScreen(contentPadding)
            }
        }
        DemoHeader(current, Modifier.align(Alignment.TopStart))
        DemoTabs(
            current = current,
            onSelect = { current = it },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun DemoHeader(demo: Demo, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp)
    ) {
        Text(
            "COMPOSE 1.13 · ${demo.ordinal + 1}/${Demo.entries.size}",
            style = MaterialTheme.typography.labelSmall,
            letterSpacing = 2.sp,
            color = MaterialTheme.colorScheme.primary,
        )
        AnimatedContent(demo, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "header") { d ->
            Column {
                Text(d.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                Text(d.api, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = Color.White.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun DemoTabs(current: Demo, onSelect: (Demo) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(CircleShape)
            .background(Color(0xF0151722))
            .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Demo.entries.forEach { d ->
            val selected = d == current
            val bg by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, label = "tab")
            Text(
                d.tab,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.Black else Color.White.copy(alpha = 0.75f),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(bg)
                    .clickable { onSelect(d) }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun UnsupportedScreen() {
    Box(Modifier.fillMaxSize().background(Color(0xFF07080D)).padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            "Progressive blur and AGSL RuntimeShaders need Android 13 (API 33) or newer.\n\n" +
                "On older versions, Modifier.blur(BlurRadiusSpec) leaves content unblurred.",
            color = Color.White,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
