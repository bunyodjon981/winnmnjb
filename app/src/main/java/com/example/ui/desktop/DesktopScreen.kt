package com.example.ui.desktop

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DesktopShortcut
import com.example.model.DesktopWindow
import com.example.model.WinAppType
import com.example.model.WinArch
import com.example.ui.theme.WinAmber
import com.example.ui.theme.WinBlue
import com.example.ui.theme.WinBorderSubtle
import com.example.ui.theme.WinCrimson
import com.example.ui.theme.WinCyan
import com.example.ui.theme.WinEmerald
import com.example.ui.theme.WinMicaCard
import com.example.ui.theme.WinSlateSurface
import com.example.ui.theme.WinTaskbarBg
import com.example.ui.theme.WinTextPrimary
import com.example.ui.theme.WinTextSecondary
import com.example.ui.windows.AndroidAppsWindowContent
import com.example.ui.windows.CalculatorWindowContent
import com.example.ui.windows.CmdWindowContent
import com.example.ui.windows.EdgeBrowserWindowContent
import com.example.ui.windows.ExeHostWindowContent
import com.example.ui.windows.ExplorerWindowContent
import com.example.ui.windows.NotepadWindowContent
import com.example.ui.windows.PaintWindowContent
import com.example.ui.windows.PhotoViewerWindowContent
import com.example.ui.windows.SettingsWindowContent
import com.example.ui.windows.TaskManagerWindowContent
import com.example.viewmodel.WinDeskUiState
import com.example.viewmodel.WinDeskViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DesktopScreen(
    uiState: WinDeskUiState,
    viewModel: WinDeskViewModel,
    onExitToAndroid: () -> Unit
) {
    val context = LocalContext.current

    // SAF launcher to pick any real .exe or file from phone storage
    val pickPhoneFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importPhoneFileToDownloadsAndOpen(uri)
        }
    }

    // SAF launcher to mount a real phone folder as D:\Telefon
    val mountPhoneFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            viewModel.setMountedTreeUri(treeUri.toString())
        }
    }

    var currentTimeText by remember { mutableStateOf("12:00") }
    var currentDateText by remember { mutableStateOf("30.11.2026") }

    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
        while (true) {
            val now = Date()
            currentTimeText = timeFmt.format(now)
            currentDateText = dateFmt.format(now)
            delay(10_000L)
        }
    }

    val customWallpaperBitmap = remember(uiState.prefs.wallpaperId, uiState.diskRevision) {
        if (uiState.prefs.wallpaperId == "custom_exe") {
            val file = viewModel.diskManager.getCustomWallpaperFile()
            if (file.exists()) {
                android.graphics.BitmapFactory.decodeFile(file.absolutePath)
            } else null
        } else null
    }

    val wallpaperRes = if (uiState.prefs.wallpaperId == "aurora") {
        R.drawable.img_wallpaper_aurora
    } else {
        R.drawable.img_wallpaper_bloom
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Desktop Wallpaper
        if (customWallpaperBitmap != null) {
            Image(
                bitmap = customWallpaperBitmap.asImageBitmap(),
                contentDescription = "Ish stoli foni",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(id = wallpaperRes),
                contentDescription = "Ish stoli foni",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle atmospheric readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.16f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.28f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.union(WindowInsets.navigationBars))
        ) {
            // Main Desktop Workspace (Icons + Multi-Windows + Start Menu)
            var showDesktopContextMenu by remember { mutableStateOf(false) }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                showDesktopContextMenu = false
                                viewModel.closeAllPopups()
                            },
                            onLongPress = {
                                viewModel.closeAllPopups()
                                showDesktopContextMenu = true
                            }
                        )
                    }
            ) {
                val areaWidthDp = maxWidth.value
                val areaHeightDp = maxHeight.value

                // Desktop Icons Columns on the left
                DesktopShortcutsGrid(
                    shortcuts = viewModel.desktopShortcuts,
                    selectedId = uiState.selectedShortcutId,
                    onSelectAndOpen = { shortcut ->
                        showDesktopContextMenu = false
                        viewModel.selectShortcut(shortcut.id)
                        viewModel.openApp(
                            appType = shortcut.appType,
                            title = shortcut.title,
                            initialPath = shortcut.initialPath,
                            targetFilePath = shortcut.targetFilePath
                        )
                    }
                )

                // Multi-Window Stack (sorted by zIndex)
                uiState.windows
                    .filter { !it.isMinimized }
                    .sortedBy { it.zIndex }
                    .forEach { win ->
                        DesktopWindowFrame(
                            window = win,
                            isActive = win.id == uiState.activeWindowId,
                            areaWidthDp = areaWidthDp,
                            areaHeightDp = areaHeightDp,
                            onFocus = { viewModel.focusWindow(win.id) },
                            onMinimize = { viewModel.minimizeWindow(win.id) },
                            onToggleMaximize = { viewModel.toggleMaximizeWindow(win.id) },
                            onClose = { viewModel.closeWindow(win.id) },
                            onMove = { dx, dy -> viewModel.moveWindow(win.id, dx, dy, areaWidthDp, areaHeightDp) },
                            onResize = { dw, dh -> viewModel.resizeWindow(win.id, dw, dh, areaWidthDp, areaHeightDp) }
                        ) {
                            WindowContentRouter(
                                window = win,
                                uiState = uiState,
                                viewModel = viewModel,
                                onRequestPickPhoneFile = { pickPhoneFileLauncher.launch(arrayOf("*/*")) },
                                onRequestMountPhoneFolder = { mountPhoneFolderLauncher.launch(null) }
                            )
                        }
                    }

                // Start Menu Overlay
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, bottom = 8.dp)
                ) {
                    DesktopAnimatedOverlay(
                        visible = uiState.isStartMenuOpen,
                        slideFromBottom = true
                    ) {
                        StartMenuPanel(
                            uiState = uiState,
                            shortcuts = viewModel.desktopShortcuts,
                            onSearchChange = viewModel::updateSearchQuery,
                            onOpenShortcut = { sc ->
                                viewModel.openApp(
                                    appType = sc.appType,
                                    title = sc.title,
                                    initialPath = sc.initialPath,
                                    targetFilePath = sc.targetFilePath
                                )
                            },
                            onPickPhoneExe = {
                                viewModel.closeAllPopups()
                                pickPhoneFileLauncher.launch(arrayOf("*/*"))
                            },
                            onLaunchAndroidApp = { pkg ->
                                viewModel.closeAllPopups()
                                viewModel.launchAndroidApp(pkg)
                            },
                            onRestart = { viewModel.restartWindows() },
                            onExitToAndroid = onExitToAndroid
                        )
                    }
                }

                // Quick Settings / System Tray Flyout
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 8.dp)
                ) {
                    DesktopAnimatedOverlay(
                        visible = uiState.isQuickSettingsOpen,
                        slideFromBottom = true
                    ) {
                        QuickSettingsFlyout(
                            uiState = uiState,
                            onOpenSettings = {
                                viewModel.openApp(WinAppType.SETTINGS)
                            },
                            onOpenTaskMgr = {
                                viewModel.openApp(WinAppType.TASK_MANAGER)
                            },
                            onExitToAndroid = onExitToAndroid
                        )
                    }
                }

                // Toast Notification Banner
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                ) {
                    DesktopAnimatedOverlay(
                        visible = uiState.toastMessage != null,
                        slideFromBottom = false
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = WinMicaCard.copy(alpha = 0.95f),
                            border = BorderStroke(1.dp, WinCyan.copy(alpha = 0.5f)),
                            shadowElevation = 8.dp
                        ) {
                            Text(
                                text = uiState.toastMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = WinTextPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                // Desktop Long-Press Context Menu
                if (showDesktopContextMenu) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(230.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = WinSlateSurface.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, WinBorderSubtle),
                        shadowElevation = 16.dp
                    ) {
                        Column(modifier = Modifier.padding(6.dp)) {
                            listOf(
                                "Yangi papka (Hujjatlar)" to {
                                    viewModel.diskManager.createFolder(
                                        com.example.engine.VirtualDiskManager.DOCUMENTS_WIN_PATH,
                                        "Papka_${System.currentTimeMillis() % 1000}"
                                    )
                                    viewModel.refreshDiskStats()
                                    viewModel.showToast("Yangi papka yaratildi")
                                },
                                "Yangi Bloknot hujjati" to {
                                    viewModel.openApp(WinAppType.NOTEPAD)
                                },
                                "Telefondan .EXE ochish" to {
                                    pickPhoneFileLauncher.launch(arrayOf("*/*"))
                                },
                                "Ekranni yangilash" to {
                                    viewModel.refreshDiskStats()
                                    viewModel.showToast("Ish stoli yangilandi")
                                },
                                "Shaxsiylashtirish" to {
                                    viewModel.openApp(WinAppType.SETTINGS)
                                }
                            ).forEach { (label, action) ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            showDesktopContextMenu = false
                                            action()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(label, style = MaterialTheme.typography.bodyMedium, color = WinTextPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Windows Taskbar
            WindowsTaskbar(
                uiState = uiState,
                currentTimeText = currentTimeText,
                currentDateText = currentDateText,
                onToggleStart = viewModel::toggleStartMenu,
                onOpenSearch = {
                    viewModel.openApp(
                        WinAppType.EXPLORER,
                        title = "Bu kompyuter — 128 GB (C:)",
                        initialPath = com.example.engine.VirtualDiskManager.ROOT_WIN_PATH
                    )
                },
                onWindowTabClick = viewModel::toggleMinimizeFromTaskbar,
                onToggleQuickSettings = viewModel::toggleQuickSettings,
                onShowDesktop = viewModel::toggleShowDesktop
            )
        }

        // Architecture Compatibility Warning Dialog (32-bit vs 64-bit .EXE)
        uiState.archMismatchDialog?.let { dlg ->
            AlertDialog(
                onDismissRequest = viewModel::dismissArchMismatchDialog,
                containerColor = WinSlateSurface,
                titleContentColor = WinTextPrimary,
                textContentColor = WinTextSecondary,
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = WinAmber
                    )
                },
                title = {
                    Text(text = "Arxitektura mos kelmadi (${dlg.analysis.bitness}-bit)")
                },
                text = {
                    Text(
                        text = "\"${dlg.fileName}\" dasturi ${dlg.analysis.bitness}-bit (${dlg.analysis.peFormat}) tizimini talab qiladi. Siz hozir ${uiState.prefs.arch.titleUz} rejimidasiz.\n\nUni ishga tushirish uchun 64-bit rejimga o'tib qayta yuklang."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { viewModel.switchArchitectureAndReboot(WinArch.X64) },
                        colors = ButtonDefaults.buttonColors(containerColor = WinBlue)
                    ) {
                        Text("64-bitga o'tish")
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissArchMismatchDialog) {
                        Text("Yopish", color = WinTextSecondary)
                    }
                }
            )
        }
    }
}

@Composable
private fun DesktopShortcutsGrid(
    shortcuts: List<DesktopShortcut>,
    selectedId: String?,
    onSelectAndOpen: (DesktopShortcut) -> Unit
) {
    // Arrange icons into clean vertical columns on the left of the desktop
    val rowsPerColumn = 4
    val columns = shortcuts.chunked(rowsPerColumn)

    Row(
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        columns.forEach { colItems ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                colItems.forEach { sc ->
                    val isSelected = sc.id == selectedId
                    val iconTint = when (sc.id) {
                        "sc_this_pc" -> WinCyan
                        "sc_docs" -> WinAmber
                        "sc_programs" -> Color(0xFFA78BFA)
                        "sc_phone" -> WinEmerald
                        "sc_recycle" -> Color(0xFF94A3B8)
                        "sc_edge" -> WinCyan
                        "sc_cmd" -> Color(0xFF34D399)
                        "sc_paint" -> Color(0xFFF472B6)
                        else -> Color(0xFF60A5FA)
                    }
                    Surface(
                        modifier = Modifier
                            .width(78.dp)
                            .testTag("desktop_icon_${sc.id}")
                            .clickable { onSelectAndOpen(sc) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) WinBlue.copy(alpha = 0.32f) else Color.Transparent,
                        border = if (isSelected) BorderStroke(1.dp, WinCyan.copy(alpha = 0.55f)) else null
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Black.copy(alpha = 0.38f),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (sc.id == "sc_recycle") Icons.Filled.Delete else sc.appType.iconVector(),
                                        contentDescription = sc.title,
                                        tint = iconTint,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = sc.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WindowContentRouter(
    window: DesktopWindow,
    uiState: WinDeskUiState,
    viewModel: WinDeskViewModel,
    onRequestPickPhoneFile: () -> Unit,
    onRequestMountPhoneFolder: () -> Unit
) {
    when (window.appType) {
        WinAppType.EXPLORER -> ExplorerWindowContent(
            window = window,
            uiState = uiState,
            viewModel = viewModel,
            onRequestPickPhoneFile = onRequestPickPhoneFile,
            onRequestMountPhoneFolder = onRequestMountPhoneFolder
        )
        WinAppType.EXE_HOST -> ExeHostWindowContent(
            window = window,
            uiState = uiState,
            viewModel = viewModel
        )
        WinAppType.EDGE_BROWSER -> EdgeBrowserWindowContent()
        WinAppType.CMD -> CmdWindowContent(
            uiState = uiState,
            viewModel = viewModel
        )
        WinAppType.NOTEPAD -> NotepadWindowContent(
            window = window,
            viewModel = viewModel
        )
        WinAppType.CALCULATOR -> CalculatorWindowContent()
        WinAppType.PAINT -> PaintWindowContent(viewModel = viewModel)
        WinAppType.TASK_MANAGER -> TaskManagerWindowContent(
            uiState = uiState,
            viewModel = viewModel
        )
        WinAppType.SETTINGS -> SettingsWindowContent(
            uiState = uiState,
            viewModel = viewModel
        )
        WinAppType.PHOTO_VIEWER -> PhotoViewerWindowContent(
            window = window,
            viewModel = viewModel
        )
        WinAppType.ANDROID_APPS -> AndroidAppsWindowContent(
            apps = uiState.installedAndroidApps,
            onLaunchApp = viewModel::launchAndroidApp
        )
    }
}

@Composable
private fun StartMenuPanel(
    uiState: WinDeskUiState,
    shortcuts: List<DesktopShortcut>,
    onSearchChange: (String) -> Unit,
    onOpenShortcut: (DesktopShortcut) -> Unit,
    onPickPhoneExe: () -> Unit,
    onLaunchAndroidApp: (String) -> Unit,
    onRestart: () -> Unit,
    onExitToAndroid: () -> Unit
) {
    val query = uiState.startSearchQuery.trim()
    val filteredShortcuts = remember(query, shortcuts) {
        if (query.isEmpty()) shortcuts else shortcuts.filter {
            it.title.contains(query, ignoreCase = true) || it.subtitle.contains(query, ignoreCase = true)
        }
    }
    val filteredAndroid = remember(query, uiState.installedAndroidApps) {
        val base = uiState.installedAndroidApps
        if (query.isEmpty()) base.take(8) else base.filter {
            it.label.contains(query, ignoreCase = true)
        }.take(8)
    }

    Surface(
        modifier = Modifier
            .width(460.dp)
            .height(335.dp)
            .testTag("start_menu_panel"),
        shape = RoundedCornerShape(14.dp),
        color = WinSlateSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, WinBorderSubtle),
        shadowElevation = 20.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search Bar
            OutlinedTextField(
                value = uiState.startSearchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                placeholder = {
                    Text(
                        "Ilovalar, .EXE va telefon dasturlarini qidiring...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WinTextSecondary
                    )
                },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = WinCyan, modifier = Modifier.size(18.dp))
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = WinCyan,
                    unfocusedBorderColor = WinBorderSubtle,
                    focusedTextColor = WinTextPrimary,
                    unfocusedTextColor = WinTextPrimary,
                    focusedContainerColor = Color(0xFF0B1220),
                    unfocusedContainerColor = Color(0xFF0B1220)
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Pinned Windows Apps
                Column(modifier = Modifier.weight(1.25f)) {
                    Text(
                        text = "Windows Dasturlari",
                        style = MaterialTheme.typography.labelMedium,
                        color = WinTextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filteredShortcuts) { sc ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = WinMicaCard.copy(alpha = 0.7f),
                                modifier = Modifier.clickable { onOpenShortcut(sc) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = sc.appType.iconVector(),
                                        contentDescription = sc.title,
                                        tint = WinCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = sc.title,
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                        color = WinTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onPickPhoneExe,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, WinCyan.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = WinCyan, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Telefondan .EXE ochish", style = MaterialTheme.typography.labelMedium, color = WinCyan)
                    }
                }

                // Right Column: Installed Android Apps
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Telefon Ilovalari (${uiState.installedAndroidApps.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = WinTextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        filteredAndroid.take(5).forEach { app ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF141E30),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onLaunchAndroidApp(app.packageName) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhoneAndroid,
                                        contentDescription = app.label,
                                        tint = WinEmerald,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = WinTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = WinBorderSubtle)

            // Start Menu Footer: User Profile + Arch + Restart + Exit to Android
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0C1424))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = WinBlue,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("F", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Foydalanuvchi", style = MaterialTheme.typography.titleMedium, color = WinTextPrimary)
                    Text(
                        "${uiState.prefs.arch.titleUz} • 128 GB SSD",
                        style = MaterialTheme.typography.labelSmall,
                        color = WinCyan
                    )
                }
                TextButton(
                    onClick = onRestart,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Qayta yuklash", tint = WinTextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Qayta yuklash", style = MaterialTheme.typography.labelMedium, color = WinTextSecondary)
                }
                TextButton(
                    onClick = onExitToAndroid,
                    modifier = Modifier.testTag("exit_to_android_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = "Chiqish", tint = WinCrimson, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Chiqish", style = MaterialTheme.typography.labelMedium, color = WinCrimson)
                }
            }
        }
    }
}

@Composable
private fun QuickSettingsFlyout(
    uiState: WinDeskUiState,
    onOpenSettings: () -> Unit,
    onOpenTaskMgr: () -> Unit,
    onExitToAndroid: () -> Unit
) {
    val telemetry = uiState.telemetry
    Surface(
        modifier = Modifier.width(270.dp),
        shape = RoundedCornerShape(14.dp),
        color = WinSlateSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, WinBorderSubtle),
        shadowElevation = 18.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = uiState.prefs.arch.osBadge,
                style = MaterialTheme.typography.titleMedium,
                color = WinCyan
            )
            HorizontalDivider(color = WinBorderSubtle)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Storage, contentDescription = null, tint = WinCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Disk (C:) — ${uiState.diskStats.formatGb(uiState.diskStats.freeBytes)} bo'sh / 128 GB",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WinTextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { uiState.diskStats.usedRatio },
                        color = WinCyan,
                        trackColor = Color(0xFF23324D),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
            if (telemetry != null) {
                Text(
                    "RAM: ${telemetry.usedRamMb} MB / ${telemetry.totalRamMb} MB • CPU: ${telemetry.cpuCores} yadro",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WinTextSecondary
                )
                Text(
                    "Batareya: ${telemetry.batteryPercent}% ${if (telemetry.isCharging) "(Quvvatlanmoqda)" else ""}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WinTextSecondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenTaskMgr,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(6.dp)
                ) {
                    Text("Vazifa", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(6.dp)
                ) {
                    Text("Sozlama", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onExitToAndroid,
                    colors = ButtonDefaults.buttonColors(containerColor = WinCrimson),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(6.dp)
                ) {
                    Text("Chiqish", style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun WindowsTaskbar(
    uiState: WinDeskUiState,
    currentTimeText: String,
    currentDateText: String,
    onToggleStart: () -> Unit,
    onOpenSearch: () -> Unit,
    onWindowTabClick: (String) -> Unit,
    onToggleQuickSettings: () -> Unit,
    onShowDesktop: () -> Unit
) {
    val telemetry = uiState.telemetry
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
        color = WinTaskbarBg,
        border = BorderStroke(0.5.dp, WinBorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Start Button
            Surface(
                modifier = Modifier
                    .size(38.dp)
                    .testTag("start_button")
                    .clickable(onClick = onToggleStart),
                shape = RoundedCornerShape(8.dp),
                color = if (uiState.isStartMenuOpen) WinBlue.copy(alpha = 0.45f) else Color.Transparent
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Window,
                        contentDescription = "Start",
                        tint = WinCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Taskbar Search Pill
            Surface(
                modifier = Modifier
                    .height(32.dp)
                    .clickable(onClick = onOpenSearch),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1A253A),
                border = BorderStroke(1.dp, WinBorderSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Search, contentDescription = "Qidirish", tint = WinTextSecondary, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Qidirish", style = MaterialTheme.typography.bodyMedium, color = WinTextSecondary)
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Running Windows Taskbar Tabs
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(uiState.windows, key = { it.id }) { win ->
                    val isActive = win.id == uiState.activeWindowId && !win.isMinimized
                    Surface(
                        modifier = Modifier
                            .height(34.dp)
                            .width(134.dp)
                            .clickable { onWindowTabClick(win.id) },
                        shape = RoundedCornerShape(7.dp),
                        color = if (isActive) Color(0xFF233452) else Color(0xFF131D30),
                        border = BorderStroke(1.dp, if (isActive) WinCyan.copy(alpha = 0.55f) else WinBorderSubtle)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = win.appType.iconVector(),
                                    contentDescription = win.title,
                                    tint = if (isActive) WinCyan else WinTextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = win.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isActive) WinTextPrimary else WinTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isActive) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .width(42.dp)
                                        .height(2.5.dp)
                                        .background(WinCyan, RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // System Tray
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 4.dp)
                    .clickable(onClick = onToggleQuickSettings),
                shape = RoundedCornerShape(8.dp),
                color = if (uiState.isQuickSettingsOpen) Color(0xFF233452) else Color.Transparent
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = WinBlue.copy(alpha = 0.35f)
                    ) {
                        Text(
                            text = uiState.prefs.arch.code.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = WinCyan,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                    Icon(
                        imageVector = if (telemetry?.isNetworkConnected == true) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                        contentDescription = "Tarmoq",
                        tint = if (telemetry?.isNetworkConnected == true) WinTextPrimary else WinTextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (telemetry?.isCharging == true) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                            contentDescription = "Batareya",
                            tint = if ((telemetry?.batteryPercent ?: 100) < 20) WinAmber else WinEmerald,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${telemetry?.batteryPercent ?: 100}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = WinTextPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(currentTimeText, style = MaterialTheme.typography.labelMedium, color = WinTextPrimary)
                        Text(currentDateText, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = WinTextSecondary)
                    }
                }
            }

            // Show Desktop Sliver
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .fillMaxHeight()
                    .padding(start = 4.dp)
                    .background(WinBorderSubtle.copy(alpha = 0.5f))
                    .clickable(onClick = onShowDesktop)
            )
        }
    }
}

@Composable
private fun DesktopAnimatedOverlay(
    visible: Boolean,
    slideFromBottom: Boolean,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = if (slideFromBottom) fadeIn() + slideInVertically { it / 4 } else fadeIn(),
        exit = if (slideFromBottom) fadeOut() + slideOutVertically { it / 4 } else fadeOut()
    ) {
        content()
    }
}

