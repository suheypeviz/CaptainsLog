package com.captainslog.drivetracker

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.captainslog.drivetracker.ui.CaptainsLogRoot
import com.captainslog.drivetracker.ui.DriveTrackerViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        applySystemBars(isDark = true)
        val appContainer = (application as CaptainsLogApp).container

        setContent {
            val vm: DriveTrackerViewModel = viewModel(
                factory = DriveTrackerViewModel.factory(appContainer),
            )
            CaptainsLogRoot(
                viewModel = vm,
                onSystemBarDarkChanged = { isDark -> applySystemBars(isDark) },
            )
        }
    }

    private fun applySystemBars(isDark: Boolean) {
        if (isDark) {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            )
        } else {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(Color.WHITE, Color.LTGRAY),
                navigationBarStyle = SystemBarStyle.light(Color.WHITE, Color.LTGRAY),
            )
        }
    }
}
