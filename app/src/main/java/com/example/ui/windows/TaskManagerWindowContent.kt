package com.example.ui.windows

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.WinAmber
import com.example.ui.theme.WinBorderSubtle
import com.example.ui.theme.WinCrimson
import com.example.ui.theme.WinCyan
import com.example.ui.theme.WinEmerald
import com.example.ui.theme.WinMicaCard
import com.example.ui.theme.WinTextPrimary
import com.example.ui.theme.WinTextSecondary

@Composable
fun TaskManagerWindowContent(
    uiState: com.example.viewmodel.WinDeskUiState,
    viewModel: com.example.viewmodel.WinDeskViewModel
) {
    val telemetry = uiState.telemetry
    val ramRatio = if (telemetry != null && telemetry.totalRamMb > 0) {
        (telemetry.usedRamMb.toFloat() / telemetry.totalRamMb.toFloat()).coerceIn(0f, 1f)
    } else 0.35f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C1322))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                color = WinMicaCard,
                border = BorderStroke(1.dp, WinBorderSubtle)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("Operativ xotira (RAM)", style = MaterialTheme.typography.labelMedium, color = WinCyan)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "${telemetry?.usedRamMb ?: 0} MB / ${telemetry?.totalRamMb ?: 0} MB",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WinTextPrimary
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { ramRatio },
                        color = WinEmerald,
                        trackColor = Color(0xFF09101C),
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                    )
                }
            }

            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                color = WinMicaCard,
                border = BorderStroke(1.dp, WinBorderSubtle)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("Disk (C: 128 GB)", style = MaterialTheme.typography.labelMedium, color = WinAmber)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "${uiState.diskStats.formatGb(uiState.diskStats.usedBytes)} band / 128.0 GB",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WinTextPrimary
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { uiState.diskStats.usedRatio },
                        color = WinCyan,
                        trackColor = Color(0xFF09101C),
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }

        Text(
            text = "Faol jarayonlar (${uiState.windows.size}) • ${uiState.prefs.arch.titleUz}",
            style = MaterialTheme.typography.titleMedium,
            color = WinTextPrimary
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            items(uiState.windows, key = { it.id }) { win ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = WinMicaCard.copy(alpha = 0.7f),
                    border = BorderStroke(0.5.dp, WinBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(win.title, style = MaterialTheme.typography.bodyMedium, color = WinTextPrimary)
                            Text(
                                "${win.appType.name} • ${uiState.prefs.arch.code} • ${if (win.isMinimized) "Yig'ilgan" else "Faol"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = WinTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.closeWindow(win.id) },
                            border = BorderStroke(1.dp, WinCrimson.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = WinCrimson),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("Yopish", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
