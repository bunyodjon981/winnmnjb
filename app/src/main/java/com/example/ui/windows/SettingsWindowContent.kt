package com.example.ui.windows

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.WinArch
import com.example.ui.theme.WinBlue
import com.example.ui.theme.WinBorderSubtle
import com.example.ui.theme.WinCrimson
import com.example.ui.theme.WinCyan
import com.example.ui.theme.WinEmerald
import com.example.ui.theme.WinMicaCard
import com.example.ui.theme.WinTextPrimary
import com.example.ui.theme.WinTextSecondary

@Composable
fun SettingsWindowContent(
    uiState: com.example.viewmodel.WinDeskUiState,
    viewModel: com.example.viewmodel.WinDeskViewModel
) {
    val telemetry = uiState.telemetry

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C1322))
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Tizim va Arxitektura", style = MaterialTheme.typography.titleMedium, color = WinCyan)

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = WinMicaCard,
            border = BorderStroke(1.dp, WinBorderSubtle)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Joriy muhit: ${uiState.prefs.arch.osBadge}", style = MaterialTheme.typography.titleMedium, color = WinTextPrimary)
                Text("Virtual Disk (C:): 128.0 GB (${uiState.diskStats.formatGb(uiState.diskStats.freeBytes)} bo'sh)", style = MaterialTheme.typography.bodyMedium, color = WinTextSecondary)
                if (telemetry != null) {
                    Text("Qurilma: ${telemetry.deviceModel} • ${telemetry.androidVersion}", style = MaterialTheme.typography.bodyMedium, color = WinTextSecondary)
                    Text("CPU ABI: ${telemetry.nativeAbis}", style = MaterialTheme.typography.labelSmall, color = WinEmerald)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val is32 = uiState.prefs.arch == WinArch.X86
                    OutlinedButton(
                        onClick = { if (!is32) viewModel.switchArchitectureAndReboot(WinArch.X86) },
                        border = BorderStroke(1.dp, if (is32) WinCyan else WinBorderSubtle)
                    ) {
                        Text(if (is32) "32-bit (Faol)" else "32-bitga o'tish", color = if (is32) WinCyan else WinTextPrimary)
                    }
                    OutlinedButton(
                        onClick = { if (is32) viewModel.switchArchitectureAndReboot(WinArch.X64) },
                        border = BorderStroke(1.dp, if (!is32) WinCyan else WinBorderSubtle)
                    ) {
                        Text(if (!is32) "64-bit (Faol)" else "64-bitga o'tish", color = if (!is32) WinCyan else WinTextPrimary)
                    }
                }
            }
        }

        Text("Ish stoli foni (Wallpaper)", style = MaterialTheme.typography.titleMedium, color = WinCyan)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("bloom" to "Moviy Shisha (Bloom)", "aurora" to "Tungi Aurora").forEach { (id, title) ->
                val active = uiState.prefs.wallpaperId == id
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { viewModel.setWallpaper(id) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) WinBlue.copy(alpha = 0.28f) else WinMicaCard,
                    border = BorderStroke(if (active) 2.dp else 1.dp, if (active) WinCyan else WinBorderSubtle)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = WinTextPrimary)
                        Text(if (active) "Tanlangan" else "Qo'llash", style = MaterialTheme.typography.labelSmall, color = WinCyan)
                    }
                }
            }
        }

        Text("Diskni boshqarish", style = MaterialTheme.typography.titleMedium, color = WinCyan)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    viewModel.diskManager.resetDisk()
                    viewModel.refreshDiskStats()
                    viewModel.showToast("128 GB C:\\ diski boshlang'ich holatiga qaytarildi")
                },
                colors = ButtonDefaults.buttonColors(containerColor = WinCrimson)
            ) {
                Text("128 GB Diskni tozalash", color = Color.White)
            }
            if (uiState.prefs.mountedTreeUri != null) {
                OutlinedButton(onClick = { viewModel.setMountedTreeUri(null) }) {
                    Text("D:\\ telefon papkasini uzish", color = WinTextSecondary)
                }
            }
        }
    }
}
