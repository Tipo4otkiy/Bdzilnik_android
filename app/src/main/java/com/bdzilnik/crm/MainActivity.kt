package com.bdzilnik.crm

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bdzilnik.crm.ui.BdzilnikRoot
import com.bdzilnik.crm.ui.theme.BdzilnikTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Шапка завжди зелена, тому значки статус-бару — світлі.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val container = (application as BdzilnikApp).container
        setContent {
            val dark by container.settings.darkTheme.collectAsStateWithLifecycle(initialValue = true)
            BdzilnikTheme(dark = dark) {
                BdzilnikRoot(container)
            }
        }
    }
}
