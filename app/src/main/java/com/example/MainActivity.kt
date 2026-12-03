package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.api.configureAppCheck
import com.example.ui.TravelAppScreen
import com.example.ui.TravelViewModel
import com.example.ui.theme.VoyageTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure Firebase App Check with launch intent before any UI, ViewModel, or AI calls
    configureAppCheck(this, intent)

    enableEdgeToEdge()
    setContent {
      VoyageTheme {
        val viewModel: TravelViewModel = viewModel()
        TravelAppScreen(viewModel = viewModel)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    configureAppCheck(this, intent)
  }
}
