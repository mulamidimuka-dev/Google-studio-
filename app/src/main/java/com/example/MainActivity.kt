package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.BgsAppRoot
import com.example.ui.theme.BgsCommandCoreTheme
import com.example.viewmodel.BgsViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: BgsViewModel by viewModels {
        BgsViewModel.Factory((application as BgsApplication).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            BgsCommandCoreTheme {
                BgsAppRoot(viewModel = viewModel)
            }
        }
    }
}
