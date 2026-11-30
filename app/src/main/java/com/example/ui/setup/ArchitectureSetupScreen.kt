package com.example.ui.setup

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.WinArch
import com.example.ui.theme.WinBlue
import com.example.ui.theme.WinBorderSubtle
import com.example.ui.theme.WinCyan
import com.example.ui.theme.WinEmerald
import com.example.ui.theme.WinMicaCard
import com.example.ui.theme.WinNavyDeep
import com.example.ui.theme.WinTextPrimary
import com.example.ui.theme.WinTextSecondary

@Composable
fun ArchitectureSetupScreen(
    onBootSelected: (WinArch) -> Unit
) {
    var selectedArch by remember { mutableStateOf(WinArch.X64) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0F2749), WinNavyDeep, Color(0xFF040812))
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 540.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = WinBlue.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, WinCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Window,
                            contentDescription = "WinDesk",
                            tint = WinCyan,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = stringResource(R.string.setup_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = WinTextPrimary
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.setup_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = WinTextSecondary
                )

                Spacer(modifier = Modifier.height(28.dp))

                ArchChoiceCard(
                    title = stringResource(R.string.arch_32_title),
                    badge = "x86 • PE32",
                    description = stringResource(R.string.arch_32_desc),
                    specs = listOf(
                        "32-bit .EXE dasturlarni ishga tushirish",
                        "128 GB (C:) virtual disk + Telefon fayllari",
                        "90° avtomatik yonlama (Landscape) ish stoli"
                    ),
                    icon = Icons.Filled.Speed,
                    selected = selectedArch == WinArch.X86,
                    testTag = "arch_card_32",
                    onClick = { selectedArch = WinArch.X86 }
                )

                Spacer(modifier = Modifier.height(16.dp))

                ArchChoiceCard(
                    title = stringResource(R.string.arch_64_title),
                    badge = "x64 • PE32+ (Tavsiya etiladi)",
                    description = stringResource(R.string.arch_64_desc),
                    specs = listOf(
                        "64-bit va 32-bit .EXE fayllarni o'qish va ochish",
                        "Ko'p oynali papkalar va 128 GB (C:) SSD",
                        "90° avtomatik yonlama (Landscape) ish stoli"
                    ),
                    icon = Icons.Filled.Memory,
                    selected = selectedArch == WinArch.X64,
                    testTag = "arch_card_64",
                    onClick = { selectedArch = WinArch.X64 }
                )

                Spacer(modifier = Modifier.height(24.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WinMicaCard.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, WinBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storage,
                            contentDescription = "Disk",
                            tint = WinCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Keyingi kirishlarda tizim sizdan so'ramasdan to'g'ridan-to'g'ri ${selectedArch.titleUz} rejimida ochiladi.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = WinTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = { onBootSelected(selectedArch) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("boot_windows_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WinBlue,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "${stringResource(R.string.btn_boot_windows)} (${selectedArch.code.uppercase()})",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 16.sp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null
                    )
                }
            }
        }
    }
}

@Composable
private fun ArchChoiceCard(
    title: String,
    badge: String,
    description: String,
    specs: List<String>,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) WinCyan else WinBorderSubtle,
        label = "borderColor"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) Color(0xFF152946) else WinMicaCard.copy(alpha = 0.78f),
        label = "bgColor"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.01f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cardScale"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) WinBlue.copy(alpha = 0.35f) else Color(0xFF23324D),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = if (selected) WinCyan else WinTextSecondary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = WinTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) WinCyan else WinTextSecondary
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Tanlangan",
                        tint = WinEmerald,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyLarge,
                color = WinTextSecondary
            )

            Spacer(modifier = Modifier.height(10.dp))
            specs.forEach { spec ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(
                                color = if (selected) WinCyan else WinTextSecondary,
                                shape = RoundedCornerShape(50)
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = spec,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WinTextPrimary.copy(alpha = 0.9f)
                    )
                }
            }
        }
    }
}
