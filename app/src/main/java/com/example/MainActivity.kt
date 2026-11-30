package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.BootStage
import com.example.ui.boot.WindowsBootScreen
import com.example.ui.desktop.DesktopScreen
import com.example.ui.setup.ArchitectureSetupScreen
import com.example.ui.theme.WinCyan
import com.example.ui.theme.WinDeskTheme
import com.example.ui.theme.WinNavyDeep
import com.example.viewmodel.WinDeskViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WinDeskTheme {
                val vm: WinDeskViewModel = viewModel()
                val uiState by vm.uiState.collectAsStateWithLifecycle()

                // Automatically rotate 90 degrees into landscape when Windows boots or runs,
                // and keep system bars clean & immersive for the desktop monitor feel.
                LaunchedEffect(uiState.bootStage) {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    when (uiState.bootStage) {
                        BootStage.LOADING, BootStage.FIRST_TIME_SETUP -> {
                            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            controller.show(WindowInsetsCompat.Type.systemBars())
                        }
                        BootStage.BOOT_ANIMATION, BootStage.DESKTOP -> {
                            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            controller.systemBarsBehavior =
                                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                            controller.hide(WindowInsetsCompat.Type.systemBars())
                        }
                    }
                }

                // Back button handling inside the Windows Desktop
                BackHandler(enabled = uiState.bootStage == BootStage.DESKTOP) {
                    when {
                        uiState.isStartMenuOpen || uiState.isQuickSettingsOpen -> {
                            vm.closeAllPopups()
                        }
                        uiState.activeWindowId != null -> {
                            vm.minimizeWindow(uiState.activeWindowId!!)
                        }
                        else -> {
                            exitToNormalPhone()
                        }
                    }
                }

                Crossfade(targetState = uiState.bootStage, label = "bootStageCrossfade") { stage ->
                    when (stage) {
                        BootStage.LOADING -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(WinNavyDeep),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = WinCyan)
                            }
                        }
                        BootStage.FIRST_TIME_SETUP -> {
                            ArchitectureSetupScreen(
                                onBootSelected = { arch ->
                                    vm.selectInitialArchitectureAndBoot(arch)
                                }
                            )
                        }
                        BootStage.BOOT_ANIMATION -> {
                            WindowsBootScreen(arch = uiState.prefs.arch)
                        }
                        BootStage.DESKTOP -> {
                            DesktopScreen(
                                uiState = uiState,
                                viewModel = vm,
                                onExitToAndroid = { exitToNormalPhone() }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun exitToNormalPhone() {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.show(WindowInsetsCompat.Type.systemBars())
        finishAndRemoveTask()
    }

    override fun onDestroy() {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        super.onDestroy()
    }
}
