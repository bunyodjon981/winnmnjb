package com.example.ui.windows

import android.media.MediaPlayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.EmbeddedAudioAsset
import com.example.engine.ExeAppCategory
import com.example.engine.ExeExecutionResult
import com.example.engine.PeDialogInfo
import com.example.model.DesktopWindow
import com.example.model.WinAppType
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.WinAmber
import com.example.ui.theme.WinBlue
import com.example.ui.theme.WinBorderSubtle
import com.example.ui.theme.WinCyan
import com.example.ui.theme.WinEmerald
import com.example.ui.theme.WinMicaCard
import com.example.ui.theme.WinSlateSurface
import com.example.ui.theme.WinTextPrimary
import com.example.ui.theme.WinTextSecondary
import com.example.viewmodel.WinDeskUiState
import com.example.viewmodel.WinDeskViewModel
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExeHostWindowContent(
    window: DesktopWindow,
    uiState: WinDeskUiState,
    viewModel: WinDeskViewModel
) {
    val context = LocalContext.current
    val key = window.targetFilePath ?: window.targetUriString ?: window.id
    val execResult = uiState.exeExecutionCache[key]

    var selectedTab by remember(key) { mutableIntStateOf(0) } // 0 = App, 1 = Resources, 2 = API & Analysis
    var dismissedAlerts by remember(key) { mutableStateOf(emptySet<Int>()) }
    var openMenu by remember { mutableStateOf<String?>(null) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var actionFeedback by remember(key) { mutableStateOf<String?>(null) }
    val editFieldValues = remember(key) { mutableStateMapOf<String, String>() }

    var playingAudioIndex by remember(key) { mutableStateOf<Int?>(null) }
    val mediaPlayerHolder = remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(key) {
        onDispose {
            try {
                mediaPlayerHolder.value?.stop()
                mediaPlayerHolder.value?.release()
            } catch (_: Exception) {
            }
            mediaPlayerHolder.value = null
        }
    }

    fun toggleAudio(index: Int, asset: EmbeddedAudioAsset) {
        try {
            mediaPlayerHolder.value?.stop()
            mediaPlayerHolder.value?.release()
            mediaPlayerHolder.value = null
        } catch (_: Exception) {
        }
        if (playingAudioIndex == index) {
            playingAudioIndex = null
            return
        }
        try {
            val ext = if (asset.format.equals("MP3", ignoreCase = true)) "mp3" else "wav"
            val tmpFile = File(context.cacheDir, "exe_audio_${index}.$ext")
            tmpFile.writeBytes(asset.bytes)
            val mp = MediaPlayer().apply {
                setDataSource(tmpFile.absolutePath)
                setOnCompletionListener { playingAudioIndex = null }
                prepare()
                start()
            }
            mediaPlayerHolder.value = mp
            playingAudioIndex = index
        } catch (e: Exception) {
            playingAudioIndex = null
            actionFeedback = "Audioni ijro etib bo'lmadi: ${e.message ?: "Noma'lum xato"}"
        }
    }

    if (execResult == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E1626)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = WinCyan, modifier = Modifier.size(32.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text("PE fayl o'qilmoqda va tahlil qilinmoqda...", style = MaterialTheme.typography.bodyMedium, color = WinTextSecondary)
            }
        }
        return
    }

    val ver = execResult.resources.versionInfo
    val appTitle = ver.productName?.takeIf { it.isNotBlank() }
        ?: ver.fileDescription?.takeIf { it.isNotBlank() }
        ?: execResult.resources.dialogs.firstOrNull()?.title?.takeIf { it.isNotBlank() }
        ?: execResult.fileName.substringBeforeLast('.')

    val iconImageBitmap = remember(execResult.resources.iconBitmap) {
        execResult.resources.iconBitmap?.asImageBitmap()
    }

    val renderAsConsoleOnly = execResult.isConsoleSubsystem &&
        execResult.consoleOutput.isNotEmpty() &&
        execResult.guiAlerts.isEmpty() &&
        execResult.guiControls.isEmpty() &&
        execResult.resources.dialogs.isEmpty() &&
        execResult.resources.embeddedImages.isEmpty()

    val resCount = execResult.resources.embeddedImages.size +
        execResult.resources.embeddedAudio.size +
        execResult.resources.dialogs.size +
        execResult.resources.stringTable.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1525))
    ) {
        // Classic Windows Application Menu Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF151F34))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val menuHeaders = if (execResult.resources.menuItems.isNotEmpty()) {
                execResult.resources.menuItems.take(3) + listOf("Yordam")
            } else {
                listOf("Fayl", "Ko'rinish", "Yordam")
            }

            menuHeaders.forEach { menuName ->
                Box {
                    Text(
                        text = menuName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = WinTextPrimary,
                        modifier = Modifier
                            .clickable { openMenu = menuName }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                    DropdownMenu(
                        expanded = openMenu == menuName,
                        onDismissRequest = { openMenu = null },
                        containerColor = WinSlateSurface
                    ) {
                        DropdownMenuItem(
                            text = { Text("Qayta o'qish / Ishga tushirish", color = WinTextPrimary) },
                            onClick = {
                                openMenu = null
                                dismissedAlerts = emptySet()
                                viewModel.openExecutable(
                                    winPath = window.targetFilePath,
                                    uriString = window.targetUriString
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Resurslar va Media ($resCount)", color = WinTextPrimary) },
                            onClick = {
                                openMenu = null
                                selectedTab = 1
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("API & PE Tahlil", color = WinTextPrimary) },
                            onClick = {
                                openMenu = null
                                selectedTab = 2
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Dastur haqida", color = WinTextPrimary) },
                            onClick = {
                                openMenu = null
                                showAboutDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Chiqish", color = WinTextSecondary) },
                            onClick = {
                                openMenu = null
                                viewModel.closeWindow(window.id)
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                execResult.resources.detectedFramework?.let { fw ->
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = WinAmber.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = fw.substringBefore(' '),
                            style = MaterialTheme.typography.labelSmall,
                            color = WinAmber,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = WinBlue.copy(alpha = 0.28f)
                ) {
                    Text(
                        text = if (execResult.is64Bit) "64-bit (x64)" else "32-bit (x86)",
                        style = MaterialTheme.typography.labelSmall,
                        color = WinCyan,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Sub-navigation Tabs inside EXE window
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF111A2C))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExeTabChip(
                label = "Ilova oynasi",
                selected = selectedTab == 0,
                testTag = "exe_tab_app",
                onClick = { selectedTab = 0 }
            )
            ExeTabChip(
                label = "Resurslar ($resCount)",
                selected = selectedTab == 1,
                testTag = "exe_tab_resources",
                onClick = { selectedTab = 1 }
            )
            ExeTabChip(
                label = "API & Tahlil (${execResult.peAnalysis.detectedDlls.size})",
                selected = selectedTab == 2,
                testTag = "exe_tab_analysis",
                onClick = { selectedTab = 2 }
            )
        }

        HorizontalDivider(color = WinBorderSubtle)

        // Body Content
        when (selectedTab) {
            0 -> {
                if (renderAsConsoleOnly) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color(0xFF060A12))
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        execResult.consoleOutput.forEach { line ->
                            Text(
                                text = line,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                color = Color(0xFFD1FAE5)
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. App Identity + Genuine Detected Category Card
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = WinMicaCard,
                            border = BorderStroke(1.dp, WinBorderSubtle)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF0A1120),
                                        border = BorderStroke(1.dp, WinBorderSubtle),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (iconImageBitmap != null) {
                                                Image(
                                                    bitmap = iconImageBitmap,
                                                    contentDescription = appTitle,
                                                    modifier = Modifier.size(36.dp)
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = categoryIcon(execResult.appProfile.category),
                                                    contentDescription = appTitle,
                                                    tint = WinCyan,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = appTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = WinTextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val subText = listOfNotNull(
                                            ver.companyName?.takeIf { it.isNotBlank() },
                                            ver.fileVersion?.takeIf { it.isNotBlank() }?.let { "v$it" },
                                            execResult.fileName
                                        ).joinToString(" • ")
                                        Text(
                                            text = subText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WinTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = WinBlue.copy(alpha = 0.25f),
                                            border = BorderStroke(1.dp, WinCyan.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = "Aniqlangan tur: ${execResult.appProfile.category.titleUz}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = WinCyan,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    RefreshIconBtn(
                                        onClick = {
                                            dismissedAlerts = emptySet()
                                            actionFeedback = "Dastur oynasi yangilandi."
                                        }
                                    )
                                }

                                Text(
                                    text = execResult.appProfile.summaryUz,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WinTextPrimary
                                )

                                if (execResult.appProfile.evidenceSignals.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        execResult.appProfile.evidenceSignals.forEach { sig ->
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color(0xFF0C1426),
                                                border = BorderStroke(1.dp, WinBorderSubtle)
                                            ) {
                                                Text(
                                                    text = sig,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = WinTextSecondary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 2. Live Emulated Win32 GUI Windows / MessageBoxes
                        val activeAlerts = execResult.guiAlerts.mapIndexed { idx, a -> idx to a }
                            .filter { it.first !in dismissedAlerts }

                        activeAlerts.forEach { (idx, alert) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF17233A),
                                border = BorderStroke(1.dp, WinCyan.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (alert.isWindow) Icons.Filled.Window else Icons.Filled.Info,
                                            contentDescription = null,
                                            tint = WinCyan,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = alert.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = WinTextPrimary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = alert.message,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = WinTextPrimary
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Button(
                                            onClick = {
                                                dismissedAlerts = dismissedAlerts + idx
                                                actionFeedback = "\"${alert.title}\" tasdiqlandi (OK)."
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = WinBlue),
                                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Text("OK")
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Dynamic Emulated Win32 Child Controls
                        if (execResult.guiControls.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = WinMicaCard.copy(alpha = 0.75f),
                                border = BorderStroke(1.dp, WinBorderSubtle)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    execResult.guiControls.forEachIndexed { idx, ctrl ->
                                        when (ctrl.className) {
                                            "BUTTON" -> {
                                                Button(
                                                    onClick = { actionFeedback = "\"${ctrl.text}\" tugmasi bosildi." },
                                                    colors = ButtonDefaults.buttonColors(containerColor = WinBlue)
                                                ) {
                                                    Text(ctrl.text)
                                                }
                                            }
                                            "EDIT" -> {
                                                val k = "ctrl_$idx"
                                                OutlinedTextField(
                                                    value = editFieldValues[k] ?: ctrl.text,
                                                    onValueChange = { editFieldValues[k] = it },
                                                    singleLine = true,
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = WinCyan,
                                                        unfocusedBorderColor = WinBorderSubtle,
                                                        focusedTextColor = WinTextPrimary,
                                                        unfocusedTextColor = WinTextPrimary
                                                    ),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            else -> {
                                                Text(
                                                    text = ctrl.text,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = WinTextPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Reconstructed Binary RT_DIALOG Windows & Controls
                        execResult.resources.dialogs.forEachIndexed { dIdx, dlg ->
                            ReconstructedDialogCard(
                                dialog = dlg,
                                dialogIndex = dIdx,
                                editValues = editFieldValues,
                                onAction = { msg -> actionFeedback = msg },
                                onCloseWindow = { viewModel.closeWindow(window.id) }
                            )
                        }

                        // 5. Embedded Visuals / Wallpapers (e.g. RT_BITMAP / embedded PNG/JPG inside the .EXE)
                        if (execResult.resources.embeddedImages.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF151F33),
                                border = BorderStroke(1.dp, WinBorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = ".EXE ichidan topilgan rasmlar / fonlar (${execResult.resources.embeddedImages.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = WinCyan,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        execResult.resources.embeddedImages.forEach { asset ->
                                            val imgBmp = remember(asset.bitmap) { asset.bitmap.asImageBitmap() }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = Color(0xFF0A1120),
                                                border = BorderStroke(1.dp, WinBorderSubtle),
                                                modifier = Modifier.width(190.dp)
                                            ) {
                                                Column(modifier = Modifier.padding(8.dp)) {
                                                    Image(
                                                        bitmap = imgBmp,
                                                        contentDescription = asset.label,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(100.dp)
                                                            .clip(RoundedCornerShape(6.dp))
                                                    )
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = asset.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = WinTextSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Button(
                                                        onClick = { viewModel.applyExtractedWallpaper(asset.bitmap) },
                                                        colors = ButtonDefaults.buttonColors(containerColor = WinBlue),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(30.dp)
                                                    ) {
                                                        Text("Fon sifatida o'rnatish", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 6. Embedded Playable Audio (WAV / MP3 inside .EXE)
                        if (execResult.resources.embeddedAudio.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF151F33),
                                border = BorderStroke(1.dp, WinBorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = ".EXE ichidagi audio fayllar (${execResult.resources.embeddedAudio.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = WinCyan,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    execResult.resources.embeddedAudio.forEachIndexed { idx, audio ->
                                        val isPlaying = playingAudioIndex == idx
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFF0C1426), RoundedCornerShape(8.dp))
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = WinCyan, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(audio.label, style = MaterialTheme.typography.bodyMedium, color = WinTextPrimary)
                                                Text("${audio.format} • ${audio.bytes.size / 1024} KB", style = MaterialTheme.typography.labelSmall, color = WinTextSecondary)
                                            }
                                            Button(
                                                onClick = { toggleAudio(idx, audio) },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (isPlaying) Color(0xFFB91C1C) else WinBlue
                                                ),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(if (isPlaying) "To'xtatish" else "Ijro etish", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 7. Honest Runtime Explanation & Helpful Native Companion Actions (never masquerading as the .exe itself!)
                        if (execResult.appProfile.runtimeNotesUz != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = WinAmber.copy(alpha = 0.09f),
                                border = BorderStroke(1.dp, WinAmber.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Warning, contentDescription = null, tint = WinAmber, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Bajarish holati (${execResult.executedInstructionCount} buyruq)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = WinAmber,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(
                                        text = execResult.appProfile.runtimeNotesUz,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = WinTextPrimary
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState())
                                    ) {
                                        OutlinedButton(
                                            onClick = { selectedTab = 2 },
                                            border = BorderStroke(1.dp, WinCyan.copy(alpha = 0.5f)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            modifier = Modifier.height(32.dp)
                                        ) {
                                            Text("API va DLL larni ko'rish", style = MaterialTheme.typography.labelSmall, color = WinCyan)
                                        }
                                        when (execResult.appProfile.category) {
                                            ExeAppCategory.LIVE_WALLPAPER -> {
                                                OutlinedButton(
                                                    onClick = { viewModel.openApp(WinAppType.SETTINGS) },
                                                    border = BorderStroke(1.dp, WinBorderSubtle),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text("WinDesk Fon Sozlamalari", style = MaterialTheme.typography.labelSmall, color = WinTextPrimary)
                                                }
                                            }
                                            ExeAppCategory.CALCULATOR -> {
                                                OutlinedButton(
                                                    onClick = { viewModel.openApp(WinAppType.CALCULATOR) },
                                                    border = BorderStroke(1.dp, WinBorderSubtle),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text("WinDesk Kalkulyatorini ochish", style = MaterialTheme.typography.labelSmall, color = WinTextPrimary)
                                                }
                                            }
                                            ExeAppCategory.GRAPHICS_EDITOR -> {
                                                OutlinedButton(
                                                    onClick = { viewModel.openApp(WinAppType.PAINT) },
                                                    border = BorderStroke(1.dp, WinBorderSubtle),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text("WinDesk Paint ochish", style = MaterialTheme.typography.labelSmall, color = WinTextPrimary)
                                                }
                                            }
                                            else -> {}
                                        }
                                    }
                                }
                            }
                        }

                        // Preview top extracted UI strings if no dialogs/images were shown
                        if (execResult.resources.dialogs.isEmpty() &&
                            execResult.guiAlerts.isEmpty() &&
                            execResult.resources.stringTable.isNotEmpty()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF141D30),
                                border = BorderStroke(1.dp, WinBorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Ilovadan o'qilgan interfeys matnlari",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = WinCyan
                                    )
                                    execResult.resources.stringTable.take(8).forEach { s ->
                                        Text("• $s", style = MaterialTheme.typography.bodySmall, color = WinTextPrimary)
                                    }
                                }
                            }
                        }

                        if (actionFeedback != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = WinEmerald.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, WinEmerald.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = actionFeedback.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WinEmerald,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            1 -> {
                // Resources & Media Tab
                ExeResourcesTab(
                    execResult = execResult,
                    playingAudioIndex = playingAudioIndex,
                    onToggleAudio = { idx, audio -> toggleAudio(idx, audio) },
                    onSetWallpaper = { bmp -> viewModel.applyExtractedWallpaper(bmp) },
                    modifier = Modifier.weight(1f)
                )
            }

            else -> {
                // API, PE Structure & CPU Telemetry Tab
                ExeApiAnalysisTab(
                    execResult = execResult,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Windows Application Status Bar
        HorizontalDivider(color = WinBorderSubtle)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A101D))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${execResult.runtimeStatus} • ${execResult.appProfile.category.titleUz}",
                style = MaterialTheme.typography.labelSmall,
                color = WinTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (execResult.is64Bit) "PE32+ x64" else "PE32 x86",
                style = MaterialTheme.typography.labelSmall,
                color = WinCyan
            )
        }
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = WinSlateSurface,
            title = { Text(appTitle, color = WinTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Fayl: ${execResult.fileName}", color = WinTextSecondary)
                    Text("Tur: ${execResult.appProfile.category.titleUz}", color = WinCyan)
                    Text("Arxitektura: ${execResult.peAnalysis.peFormat}", color = WinTextSecondary)
                    Text("Tizim: ${execResult.peAnalysis.subsystemName}", color = WinTextSecondary)
                    ver.companyName?.let { Text("Ishlab chiqaruvchi: $it", color = WinTextSecondary) }
                    ver.fileVersion?.let { Text("Versiya: $it", color = WinTextSecondary) }
                    execResult.resources.detectedFramework?.let { Text("Platforma: $it", color = WinTextSecondary) }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("Yopish", color = WinCyan)
                }
            }
        )
    }
}

@Composable
private fun ExeTabChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = if (selected) WinBlue.copy(alpha = 0.34f) else Color(0xFF172238),
        border = BorderStroke(1.dp, if (selected) WinCyan.copy(alpha = 0.65f) else WinBorderSubtle),
        modifier = Modifier
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) WinCyan else WinTextSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ReconstructedDialogCard(
    dialog: PeDialogInfo,
    dialogIndex: Int,
    editValues: MutableMap<String, String>,
    onAction: (String) -> Unit,
    onCloseWindow: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF151F33),
        border = BorderStroke(1.dp, WinBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Window, contentDescription = null, tint = WinCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = dialog.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = WinCyan
                )
            }
            HorizontalDivider(color = WinBorderSubtle.copy(alpha = 0.5f))

            if (dialog.controls.isNotEmpty()) {
                val buttons = mutableListOf<String>()
                dialog.controls.forEachIndexed { cIdx, ctrl ->
                    val clean = ctrl.text.replace("&", "").trim()
                    when (ctrl.controlType) {
                        "BUTTON" -> if (clean.isNotBlank()) buttons.add(clean)
                        "EDIT" -> {
                            val k = "dlg_${dialogIndex}_$cIdx"
                            OutlinedTextField(
                                value = editValues[k] ?: clean,
                                onValueChange = { editValues[k] = it },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = WinCyan,
                                    unfocusedBorderColor = WinBorderSubtle,
                                    focusedTextColor = WinTextPrimary,
                                    unfocusedTextColor = WinTextPrimary
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        else -> if (clean.isNotBlank()) {
                            Text(text = clean, style = MaterialTheme.typography.bodyMedium, color = WinTextPrimary)
                        }
                    }
                }
                if (buttons.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        buttons.take(6).forEach { btnLabel ->
                            OutlinedButton(
                                onClick = {
                                    if (btnLabel.equals("Cancel", true) || btnLabel.equals("Close", true)) {
                                        onCloseWindow()
                                    } else {
                                        onAction("\"$btnLabel\" tugmasi bosildi.")
                                    }
                                },
                                border = BorderStroke(1.dp, WinCyan.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text(btnLabel, style = MaterialTheme.typography.labelMedium, color = WinTextPrimary)
                            }
                        }
                    }
                }
            } else {
                dialog.controlTexts.forEach { txt ->
                    Text(txt.replace("&", ""), style = MaterialTheme.typography.bodyMedium, color = WinTextPrimary)
                }
            }
        }
    }
}

@Composable
private fun ExeResourcesTab(
    execResult: ExeExecutionResult,
    playingAudioIndex: Int?,
    onToggleAudio: (Int, EmbeddedAudioAsset) -> Unit,
    onSetWallpaper: (android.graphics.Bitmap) -> Unit,
    modifier: Modifier = Modifier
) {
    val res = execResult.resources
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (res.embeddedImages.isEmpty() && res.embeddedAudio.isEmpty() && res.stringTable.isEmpty() && res.dialogs.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = WinMicaCard,
                border = BorderStroke(1.dp, WinBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ochiq media yoki dialog resurslari topilmadi", style = MaterialTheme.typography.titleSmall, color = WinTextPrimary)
                    Text(
                        if (res.hasOverlayData) "Faylda ${res.overlaySizeBytes / 1024} KB siqilgan overlay ma'lumoti bor (ehtimol arxiv yoki o'rnatuvchi ichida qadoqlangan)."
                        else "Ushbu .EXE faylning resurslari tashqi fayllardan yuklanishi yoki siqilgan bo'lishi mumkin.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WinTextSecondary
                    )
                }
            }
        }

        if (res.embeddedImages.isNotEmpty()) {
            Text("Rasmlar / Bitmap resurslari (${res.embeddedImages.size})", style = MaterialTheme.typography.titleSmall, color = WinCyan)
            res.embeddedImages.forEach { asset ->
                val bmp = remember(asset.bitmap) { asset.bitmap.asImageBitmap() }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF151F33),
                    border = BorderStroke(1.dp, WinBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            bitmap = bmp,
                            contentDescription = asset.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp, 54.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(asset.label, style = MaterialTheme.typography.bodyMedium, color = WinTextPrimary)
                            Text("${asset.bitmap.width} x ${asset.bitmap.height} px", style = MaterialTheme.typography.labelSmall, color = WinTextSecondary)
                        }
                        Button(
                            onClick = { onSetWallpaper(asset.bitmap) },
                            colors = ButtonDefaults.buttonColors(containerColor = WinBlue),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Fon qilish", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        if (res.embeddedAudio.isNotEmpty()) {
            Text("Audio resurslari (${res.embeddedAudio.size})", style = MaterialTheme.typography.titleSmall, color = WinCyan)
            res.embeddedAudio.forEachIndexed { idx, audio ->
                val isPlaying = playingAudioIndex == idx
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF151F33), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = WinCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${audio.label} (${audio.format}, ${audio.bytes.size / 1024} KB)", color = WinTextPrimary, modifier = Modifier.weight(1f))
                    Button(
                        onClick = { onToggleAudio(idx, audio) },
                        colors = ButtonDefaults.buttonColors(containerColor = if (isPlaying) Color(0xFFB91C1C) else WinBlue),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(if (isPlaying) "Stop" else "Play", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        if (res.stringTable.isNotEmpty()) {
            Text("RT_STRING / UI Matnlar (${res.stringTable.size})", style = MaterialTheme.typography.titleSmall, color = WinCyan)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF121B2E),
                border = BorderStroke(1.dp, WinBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    res.stringTable.forEach { s ->
                        Text("• $s", style = MaterialTheme.typography.bodySmall, color = WinTextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExeApiAnalysisTab(
    execResult: ExeExecutionResult,
    modifier: Modifier = Modifier
) {
    val pe = execResult.peAnalysis
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = WinMicaCard,
            border = BorderStroke(1.dp, WinBorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("PE Sarlavha va Emulyator Holati", style = MaterialTheme.typography.titleSmall, color = WinCyan)
                Text("Format: ${pe.peFormat} • ${pe.machineName}", style = MaterialTheme.typography.bodySmall, color = WinTextPrimary)
                Text("Quyi tizim: ${pe.subsystemName}", style = MaterialTheme.typography.bodySmall, color = WinTextPrimary)
                Text("Kirish nuqtasi (Entry RVA): ${pe.entryPointRva} • Bazasi: ${pe.imageBase}", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFamily, color = WinTextSecondary)
                Text("Bajarilgan x86/x64 buyruqlar: ${execResult.executedInstructionCount} • Holat: ${execResult.stoppedReason}", style = MaterialTheme.typography.bodySmall, color = WinTextSecondary)
                execResult.unhandledOpcodeHex?.let {
                    Text("To'xtagan buyruq kodi: $it", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFamily, color = WinAmber)
                }
            }
        }

        if (pe.detectedDlls.isNotEmpty() || execResult.importedApis.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF141D30),
                border = BorderStroke(1.dp, WinBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Import qilingan Windows DLL va API lar", style = MaterialTheme.typography.titleSmall, color = WinCyan)
                    Text("DLL: ${pe.detectedDlls.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = WinTextPrimary)
                    if (execResult.importedApis.isNotEmpty()) {
                        HorizontalDivider(color = WinBorderSubtle.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 4.dp))
                        execResult.importedApis.take(32).forEach { api ->
                            Text(api, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, color = WinTextSecondary)
                        }
                    }
                }
            }
        }

        if (pe.sections.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF141D30),
                border = BorderStroke(1.dp, WinBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("PE Bo'limlari (${pe.sections.size})", style = MaterialTheme.typography.titleSmall, color = WinCyan)
                    pe.sections.forEach { sec ->
                        Text(
                            "${sec.name.padEnd(10)} RVA=0x${sec.virtualAddress.toString(16).uppercase()}  Hajm=${sec.rawSize} B  [${sec.flagsText}]",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = WinTextSecondary
                        )
                    }
                }
            }
        }
    }
}

private fun categoryIcon(category: ExeAppCategory): ImageVector = when (category) {
    ExeAppCategory.LIVE_WALLPAPER -> Icons.Filled.Wallpaper
    ExeAppCategory.AUDIO_PLAYER -> Icons.Filled.MusicNote
    ExeAppCategory.VIDEO_PLAYER -> Icons.Filled.Videocam
    ExeAppCategory.CALCULATOR -> Icons.Filled.Calculate
    ExeAppCategory.INSTALLER -> Icons.Filled.Download
    ExeAppCategory.GRAPHICS_EDITOR -> Icons.Filled.Palette
    ExeAppCategory.GAME_OR_3D -> Icons.Filled.SportsEsports
    ExeAppCategory.NETWORK_OR_BROWSER -> Icons.Filled.Public
    ExeAppCategory.DOTNET_APP -> Icons.Filled.Code
    ExeAppCategory.CONSOLE_TOOL -> Icons.Filled.Terminal
    ExeAppCategory.WINDOWS_UTILITY -> Icons.Filled.Apps
}

@Composable
private fun RefreshIconBtn(onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF121C2E),
        border = BorderStroke(1.dp, WinBorderSubtle),
        modifier = Modifier
            .size(34.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "Yangilash",
                tint = WinCyan,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}
