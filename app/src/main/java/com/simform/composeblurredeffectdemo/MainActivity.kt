package com.simform.composeblurredeffectdemo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.simform.composeblurredeffectdemo.ui.DemoApp
import com.simform.composeblurredeffectdemo.ui.theme.ComposeBlurredEffectDemoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // The showcase is designed for a dark, fixed palette.
            ComposeBlurredEffectDemoTheme(darkTheme = true, dynamicColor = false) {
                DemoApp()
            }
        }
    }
}
