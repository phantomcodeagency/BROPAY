package com.brootp.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.brootp.app.ui.BroOtpViewModel
import com.brootp.app.ui.screens.BroOtpRootScreen
import com.brootp.app.ui.theme.BroOtpTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            BroOtpTheme {
                val vm: BroOtpViewModel = viewModel()
                BroOtpRootScreen(viewModel = vm)
            }
        }
    }
}
