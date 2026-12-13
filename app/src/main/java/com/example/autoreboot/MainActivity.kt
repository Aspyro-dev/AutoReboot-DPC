package com.example.autoreboot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.autoreboot.ui.theme.AutoRebootTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by monitor.state.collectAsStateWithLifecycle()
            AutoRebootTheme {
                AutoRebootScreen(state, monitor::update)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        monitor.refresh()
    }
}
