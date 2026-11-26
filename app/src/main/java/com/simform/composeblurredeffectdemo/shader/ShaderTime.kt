package com.simform.composeblurredeffectdemo.shader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameNanos

/**
 * Seconds elapsed since first composition, ticking once per frame.
 *
 * Read `.value` only inside draw / graphics-layer / blur blocks so a tick invalidates just that
 * phase and never recomposes.
 */
@Composable
fun rememberShaderTime(): State<Float> = produceState(0f) {
    val start = withFrameNanos { it }
    while (true) {
        withFrameNanos { now -> value = (now - start) / 1_000_000_000f }
    }
}
