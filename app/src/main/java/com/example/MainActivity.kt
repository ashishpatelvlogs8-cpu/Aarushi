package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.firebase.configureAppCheck
import com.example.ui.ArushiApp
import com.example.widget.WidgetIntentContract

data class WidgetLaunchRequest(
    val action: String,
    val requestId: Long = System.nanoTime(),
)

class MainActivity : ComponentActivity() {
    private var pendingWidgetRequest by mutableStateOf<WidgetLaunchRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        extractWidgetAction(intent)
        enableEdgeToEdge()
        setContent {
            ArushiApp(
                widgetLaunchRequest = pendingWidgetRequest,
                onConsumeWidgetRequest = { pendingWidgetRequest = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractWidgetAction(intent)
    }

    private fun extractWidgetAction(intent: Intent?) {
        val action = intent?.getStringExtra(WidgetIntentContract.EXTRA_WIDGET_ACTION)
            ?: intent?.action
        if (action == WidgetIntentContract.ACTION_VOICE_ACTIVATE ||
            action == WidgetIntentContract.ACTION_WAKE_TOGGLE
        ) {
            pendingWidgetRequest = WidgetLaunchRequest(action = action)
        }
    }
}
