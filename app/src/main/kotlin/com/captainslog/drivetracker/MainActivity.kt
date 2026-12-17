package com.captainslog.drivetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.captainslog.drivetracker.ui.CaptainsLogRoot
import com.captainslog.drivetracker.ui.DriveTrackerViewModel
import com.captainslog.drivetracker.ui.theme.CaptainsLogTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        val appContainer = (application as CaptainsLogApp).container

        setContent {
            CaptainsLogTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val vm: DriveTrackerViewModel = viewModel(
                        factory = DriveTrackerViewModel.factory(appContainer),
                    )
                    CaptainsLogRoot(viewModel = vm)
                }
            }
        }
    }
}
