package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.TownScreen
import com.example.ui.theme.ModernTownshipTheme
import com.example.viewmodel.TownViewModel

class MainActivity : ComponentActivity() {
    private val townViewModel: TownViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ModernTownshipTheme {
                TownScreen(viewModel = townViewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        townViewModel.onLifecycleResume()
    }

    override fun onPause() {
        townViewModel.onLifecyclePause()
        super.onPause()
    }
}
