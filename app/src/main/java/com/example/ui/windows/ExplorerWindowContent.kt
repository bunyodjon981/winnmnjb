package com.example.ui.windows

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.PhoneSafEntry
import com.example.engine.VirtualDiskManager
import com.example.engine.VirtualFileEntry
import com.example.model.DesktopWindow
import com.example.model.WinAppType
import com.example.ui.theme.WinAmber
import com.example.ui.theme.WinBlue
import com.example.ui.theme.WinBorderSubtle
import com.example.ui.theme.WinCrimson
import com.example.ui.theme.WinCyan
import com.example.ui.theme.WinEmerald
import com.example.ui.theme.WinMicaCard
import com.example.ui.theme.WinSlateSurface
import com.example.ui.theme.WinTextPrimary
import com.example.ui.theme.WinTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MODE_THIS_PC = "THIS_PC"
private const val MODE_PHONE_STORAGE = "PHONE_STORAGE"

@Composable
fun ExplorerWindowContent(
    window: DesktopWindow,
    uiState: com.example.viewmodel.WinDeskUiState,
    viewModel: com.example.viewmodel.WinDeskViewModel,
    onRequestPickPhoneFile: () -> Unit,
    onRequestMountPhoneFolder: () -> Unit
) {
    val startMode = when (window.initialPath) {
        null, VirtualDiskManager.ROOT_WIN_PATH -> MODE_THIS_PC
        MODE_PHONE_STORAGE -> MODE_PHONE_STORAGE
        else -> window.initialPath
    }

    var currentLocation by remember(window.id) { mutableStateOf(startMode) }
    val historyStack = remember(window.id) { mutableStateListOf<String>() }
    var virtualEntries by remember { mutableStateOf<List<VirtualFileEntry>>(emptyList()) }
    var phoneEntries by remember { mutableStateOf<List<PhoneSafEntry>>(emptyList()) }
    val phoneDocStack = remember { mutableStateListOf<String>() }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var renameTargetPath by remember { mutableStateOf<String?>(null) }
    var inputText by remember { mutableStateOf("") }

    fun navigateTo(dest: String) {
        if (dest != currentLocation) {
            historyStack.add(currentLocation)
            currentLocation = dest
            if (dest != MODE_PHONE_STORAGE) phoneDocStack.clear()
        }
    }

    LaunchedEffect(currentLocation, uiState.diskRevision, uiState.prefs.mountedTreeUri, phoneDocStack.size) {
        withContext(Dispatchers.IO) {
            when (currentLocation) {
                MODE_THIS_PC -> {
                    virtualEntries = emptyList()
                }
                MODE_PHONE_STORAGE -> {
                    val uriStr = uiState.prefs.mountedTreeUri
                    if (uriStr != null) {
                        val docId = phoneDocStack.lastOrNull()
                        phoneEntries = viewModel.phoneStorage.listTreeChildren(Uri.parse(uriStr), docId)
                    } else {
                        phoneEntries = emptyList()
                    }
                }
                else -> {
                    virtualEntries = viewModel.diskManager.listDirectory(currentLocation)
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Explorer Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF131D30))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = {
                    if (currentLocation == MODE_PHONE_STORAGE && phoneDocStack.isNotEmpty()) {
                        phoneDocStack.removeAt(phoneDocStack.lastIndex)
                    } else if (historyStack.isNotEmpty()) {
                        currentLocation = historyStack.removeAt(historyStack.lastIndex)
                    }
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga", tint = WinTextPrimary, modifier = Modifier.size(16.dp))
            }
            IconButton(
                onClick = {
                    when (currentLocation) {
                        MODE_THIS_PC -> {}
                        MODE_PHONE_STORAGE -> {
                            if (phoneDocStack.isNotEmpty()) {
                                phoneDocStack.removeAt(phoneDocStack.lastIndex)
                            } else {
                                navigateTo(MODE_THIS_PC)
                            }
                        }
                        VirtualDiskManager.ROOT_WIN_PATH -> navigateTo(MODE_THIS_PC)
                        else -> navigateTo(viewModel.diskManager.getParentWinPath(currentLocation))
                    }
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = "Yuqoriga", tint = WinTextPrimary, modifier = Modifier.size(16.dp))
            }
            IconButton(
                onClick = { viewModel.refreshDiskStats() },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = "Yangilash", tint = WinTextSecondary, modifier = Modifier.size(16.dp))
            }

            // Address Bar
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp),
                shape = RoundedCornerShape(6.dp),
                color = Color(0xFF0A111E),
                border = BorderStroke(1.dp, WinBorderSubtle)
            ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.padding(horizontal = 10.dp)
                ) {
                    val pathDisplay = when (currentLocation) {
                        MODE_THIS_PC -> "Bu kompyuter (128 GB)"
                        MODE_PHONE_STORAGE -> "D:\\Telefon xotirasi" + if (phoneDocStack.isNotEmpty()) "\\..." else ""
                        else -> currentLocation
                    }
                    Text(
                        text = pathDisplay,
                        style = MaterialTheme.typography.labelSmall,
                        color = WinTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Action buttons
            if (currentLocation != MODE_THIS_PC && currentLocation != MODE_PHONE_STORAGE) {
                IconButton(
                    onClick = {
                        inputText = "Yangi papka"
                        showNewFolderDialog = true
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = "Yangi papka", tint = WinAmber, modifier = Modifier.size(17.dp))
                }
                IconButton(
                    onClick = {
                        inputText = "hujjat.txt"
                        showNewFileDialog = true
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Filled.NoteAdd, contentDescription = "Yangi fayl", tint = WinCyan, modifier = Modifier.size(17.dp))
                }
                if (uiState.clipboardWinPath != null) {
                    IconButton(
                        onClick = { viewModel.pasteFromClipboard(currentLocation) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = "Joylashtirish", tint = WinEmerald, modifier = Modifier.size(16.dp))
                    }
                }
                IconButton(
                    onClick = {
                        viewModel.openApp(
                            appType = WinAppType.EXPLORER,
                            title = currentLocation.substringAfterLast('\\').ifEmpty { "Disk (C:)" },
                            initialPath = currentLocation
                        )
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = "Yangi oynada ochish", tint = WinEmerald, modifier = Modifier.size(16.dp))
                }
            }

            if (currentLocation == VirtualDiskManager.RECYCLE_WIN_PATH) {
                IconButton(
                    onClick = {
                        viewModel.diskManager.emptyRecycleBin()
                        viewModel.refreshDiskStats()
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Tozalash", tint = WinCrimson, modifier = Modifier.size(17.dp))
                }
            }
        }

        HorizontalDivider(color = WinBorderSubtle)

        Row(modifier = Modifier.fillMaxSize()) {
            // Left Navigation Sidebar
            Column(
                modifier = Modifier
                    .width(142.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF0C1423))
                    .verticalScroll(rememberScrollState())
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SidebarNavItem("Bu kompyuter", Icons.Filled.Computer, WinCyan, currentLocation == MODE_THIS_PC) {
                    navigateTo(MODE_THIS_PC)
                }
                SidebarNavItem("Disk (C:)", Icons.Filled.Storage, WinCyan, currentLocation == VirtualDiskManager.ROOT_WIN_PATH) {
                    navigateTo(VirtualDiskManager.ROOT_WIN_PATH)
                }
                SidebarNavItem("Telefon (D:)", Icons.Filled.PhoneAndroid, WinEmerald, currentLocation == MODE_PHONE_STORAGE) {
                    navigateTo(MODE_PHONE_STORAGE)
                }
                HorizontalDivider(color = WinBorderSubtle.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 4.dp))
                SidebarNavItem("Ish stoli", Icons.Filled.Folder, WinAmber, currentLocation == VirtualDiskManager.DESKTOP_WIN_PATH) {
                    navigateTo(VirtualDiskManager.DESKTOP_WIN_PATH)
                }
                SidebarNavItem("Hujjatlar", Icons.Filled.Description, WinCyan, currentLocation == VirtualDiskManager.DOCUMENTS_WIN_PATH) {
                    navigateTo(VirtualDiskManager.DOCUMENTS_WIN_PATH)
                }
                SidebarNavItem("Yuklanmalar", Icons.Filled.Download, WinEmerald, currentLocation == VirtualDiskManager.DOWNLOADS_WIN_PATH) {
                    navigateTo(VirtualDiskManager.DOWNLOADS_WIN_PATH)
                }
                SidebarNavItem("Rasmlar", Icons.Filled.Image, Color(0xFFF472B6), currentLocation == VirtualDiskManager.PICTURES_WIN_PATH) {
                    navigateTo(VirtualDiskManager.PICTURES_WIN_PATH)
                }
                SidebarNavItem("Dasturlar", Icons.Filled.Memory, Color(0xFFA78BFA), currentLocation == "C:\\Program Files\\WinDeskTools") {
                    navigateTo("C:\\Program Files\\WinDeskTools")
                }
                SidebarNavItem("System32", Icons.Filled.Memory, WinCyan, currentLocation == VirtualDiskManager.SYSTEM32_WIN_PATH) {
                    navigateTo(VirtualDiskManager.SYSTEM32_WIN_PATH)
                }
                SidebarNavItem("Chiqindi", Icons.Filled.Delete, WinTextSecondary, currentLocation == VirtualDiskManager.RECYCLE_WIN_PATH) {
                    navigateTo(VirtualDiskManager.RECYCLE_WIN_PATH)
                }
            }

            // Right Content Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color(0xFF0E1626))
                    .padding(10.dp)
            ) {
                when (currentLocation) {
                    MODE_THIS_PC -> {
                        ThisPcOverview(
                            uiState = uiState,
                            onOpenCDrive = { navigateTo(VirtualDiskManager.ROOT_WIN_PATH) },
                            onOpenPhoneDrive = { navigateTo(MODE_PHONE_STORAGE) },
                            onOpenSystem32 = { navigateTo(VirtualDiskManager.SYSTEM32_WIN_PATH) },
                            onPickPhoneExe = onRequestPickPhoneFile
                        )
                    }
                    MODE_PHONE_STORAGE -> {
                        PhoneStorageBrowser(
                            mountedTreeUri = uiState.prefs.mountedTreeUri,
                            entries = phoneEntries,
                            onMountFolder = onRequestMountPhoneFolder,
                            onPickSingleFile = onRequestPickPhoneFile,
                            onOpenEntry = { entry ->
                                if (entry.isDirectory) {
                                    phoneDocStack.add(entry.documentId)
                                } else {
                                    when (entry.extension) {
                                        "exe", "dll", "sys" -> viewModel.openExecutable(uriString = entry.uri.toString())
                                        "txt", "bat", "ini", "log", "json", "md", "xml" -> viewModel.openApp(
                                            WinAppType.NOTEPAD,
                                            title = "${entry.name} — Bloknot",
                                            targetUriString = entry.uri.toString()
                                        )
                                        "png", "jpg", "jpeg", "webp" -> viewModel.openApp(
                                            WinAppType.PHOTO_VIEWER,
                                            title = "${entry.name} — Rasmlar",
                                            targetUriString = entry.uri.toString()
                                        )
                                        else -> viewModel.importPhoneFileToDownloadsAndOpen(entry.uri)
                                    }
                                }
                            }
                        )
                    }
                    else -> {
                        if (virtualEntries.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Ushbu papka bo'sh", style = MaterialTheme.typography.bodyMedium, color = WinTextSecondary)
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(virtualEntries, key = { it.winPath }) { entry ->
                                    VirtualFileRow(
                                        entry = entry,
                                        onOpen = {
                                            if (entry.isDirectory) {
                                                navigateTo(entry.winPath)
                                            } else {
                                                when (entry.extension) {
                                                    "exe", "dll", "sys" -> viewModel.openExecutable(winPath = entry.winPath)
                                                    "txt", "bat", "ini", "log", "json", "md", "xml" -> viewModel.openApp(
                                                        WinAppType.NOTEPAD,
                                                        title = "${entry.name} — Bloknot",
                                                        targetFilePath = entry.winPath
                                                    )
                                                    "png", "jpg", "jpeg", "webp" -> viewModel.openApp(
                                                        WinAppType.PHOTO_VIEWER,
                                                        title = "${entry.name} — Rasmlar",
                                                        targetFilePath = entry.winPath
                                                    )
                                                    else -> viewModel.openExecutable(winPath = entry.winPath)
                                                }
                                            }
                                        },
                                        onOpenNewWindow = if (entry.isDirectory) {
                                            {
                                                viewModel.openApp(
                                                    appType = WinAppType.EXPLORER,
                                                    title = entry.name,
                                                    initialPath = entry.winPath
                                                )
                                            }
                                        } else null,
                                        onCopy = {
                                            viewModel.copyPathToClipboard(entry.winPath)
                                        },
                                        onRename = {
                                            inputText = entry.name
                                            renameTargetPath = entry.winPath
                                        },
                                        onDelete = {
                                            viewModel.diskManager.deleteEntry(entry.winPath)
                                            viewModel.refreshDiskStats()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = WinSlateSurface,
            title = { Text("Yangi papka yaratish", color = WinTextPrimary) },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    singleLine = true,
                    label = { Text("Papka nomi") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.diskManager.createFolder(currentLocation, inputText)
                    viewModel.refreshDiskStats()
                    showNewFolderDialog = false
                }) {
                    Text("Yaratish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Bekor qilish") }
            }
        )
    }

    renameTargetPath?.let { targetPath ->
        AlertDialog(
            onDismissRequest = { renameTargetPath = null },
            containerColor = WinSlateSurface,
            title = { Text("Nomini o'zgartirish", color = WinTextPrimary) },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    singleLine = true,
                    label = { Text("Yangi nom") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.diskManager.renameEntry(targetPath, inputText)
                    viewModel.refreshDiskStats()
                    renameTargetPath = null
                }) {
                    Text("Saqlash")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTargetPath = null }) { Text("Bekor qilish") }
            }
        )
    }

    if (showNewFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            containerColor = WinSlateSurface,
            title = { Text("Yangi matn fayli yaratish", color = WinTextPrimary) },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    singleLine = true,
                    label = { Text("Fayl nomi (.txt yoki .bat)") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    val created = viewModel.diskManager.createFile(currentLocation, inputText, "")
                    viewModel.refreshDiskStats()
                    showNewFileDialog = false
                    if (created != null) {
                        viewModel.openApp(
                            WinAppType.NOTEPAD,
                            title = "${created.name} — Bloknot",
                            targetFilePath = created.winPath
                        )
                    }
                }) {
                    Text("Yaratish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Bekor qilish") }
            }
        )
    }
}

@Composable
private fun SidebarNavItem(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (selected) WinBlue.copy(alpha = 0.35f) else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) WinTextPrimary else WinTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ThisPcOverview(
    uiState: com.example.viewmodel.WinDeskUiState,
    onOpenCDrive: () -> Unit,
    onOpenPhoneDrive: () -> Unit,
    onOpenSystem32: () -> Unit,
    onPickPhoneExe: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Qurilmalar va disklar",
            style = MaterialTheme.typography.titleMedium,
            color = WinTextPrimary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Local Disk C: (128 GB)
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenCDrive),
                shape = RoundedCornerShape(10.dp),
                color = WinMicaCard,
                border = BorderStroke(1.dp, WinBorderSubtle)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Storage, contentDescription = null, tint = WinCyan, modifier = Modifier.size(26.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Mahalliy disk (C:)", style = MaterialTheme.typography.titleMedium, color = WinTextPrimary)
                            Text("128 GB Virtual NVMe SSD", style = MaterialTheme.typography.labelSmall, color = WinTextSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { uiState.diskStats.usedRatio },
                        color = WinCyan,
                        trackColor = Color(0xFF0A111E),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${uiState.diskStats.formatGb(uiState.diskStats.freeBytes)} bo'sh / 128.0 GB",
                        style = MaterialTheme.typography.labelMedium,
                        color = WinTextSecondary
                    )
                }
            }

            // Phone Storage Drive D:
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenPhoneDrive),
                shape = RoundedCornerShape(10.dp),
                color = WinMicaCard,
                border = BorderStroke(1.dp, WinBorderSubtle)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = WinEmerald, modifier = Modifier.size(26.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Telefon xotirasi (D:)", style = MaterialTheme.typography.titleMedium, color = WinTextPrimary)
                            Text(
                                if (uiState.prefs.mountedTreeUri != null) "Ulangan (Haqiqiy fayllar)" else "Ulash uchun bosing",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.prefs.mountedTreeUri != null) WinEmerald else WinAmber
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Telefoningizdagi papkalar va .EXE fayllarni to'g'ridan-to'g'ri Windows ichida oching.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WinTextSecondary
                    )
                }
            }
        }

        Text(
            text = "Tezkor amallar",
            style = MaterialTheme.typography.titleMedium,
            color = WinTextPrimary
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onOpenSystem32,
                colors = ButtonDefaults.buttonColors(containerColor = WinBlue),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Filled.Memory, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("System32 (.EXE)", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onPickPhoneExe,
                border = BorderStroke(1.dp, WinCyan),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = WinCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Telefondan .EXE ishga tushirish", style = MaterialTheme.typography.labelMedium, color = WinCyan)
            }
        }
    }
}

@Composable
private fun PhoneStorageBrowser(
    mountedTreeUri: String?,
    entries: List<PhoneSafEntry>,
    onMountFolder: () -> Unit,
    onPickSingleFile: () -> Unit,
    onOpenEntry: (PhoneSafEntry) -> Unit
) {
    if (mountedTreeUri == null) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = WinEmerald, modifier = Modifier.size(40.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                "Telefon xotirasini D:\\ diskiga ulang",
                style = MaterialTheme.typography.titleMedium,
                color = WinTextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Telefoningizdagi yuklanmalar, hujjatlar yoki .EXE fayllarni ko'rish uchun papka tanlang.",
                style = MaterialTheme.typography.bodyMedium,
                color = WinTextSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onMountFolder,
                    colors = ButtonDefaults.buttonColors(containerColor = WinBlue)
                ) {
                    Text("Telefon papkasini ulash")
                }
                OutlinedButton(onClick = onPickSingleFile) {
                    Text("Bitta fayl / .EXE ochish", color = WinCyan)
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Haqiqiy telefon fayllari (${entries.size})", style = MaterialTheme.typography.labelMedium, color = WinEmerald)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = onMountFolder, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text("Papkani almashtirish", style = MaterialTheme.typography.labelMedium, color = WinCyan)
                    }
                    TextButton(onClick = onPickSingleFile, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text(".EXE ochish", style = MaterialTheme.typography.labelMedium, color = WinCyan)
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            if (entries.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Ushbu telefon papkasi bo'sh", style = MaterialTheme.typography.bodyMedium, color = WinTextSecondary)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(entries, key = { it.documentId }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = WinMicaCard.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenEntry(entry) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val icon = when {
                                    entry.isDirectory -> Icons.Filled.Folder
                                    entry.extension == "exe" -> Icons.Filled.Memory
                                    entry.extension in listOf("png", "jpg", "jpeg", "webp") -> Icons.Filled.Image
                                    else -> Icons.Filled.Description
                                }
                                val tint = when {
                                    entry.isDirectory -> WinAmber
                                    entry.extension == "exe" -> Color(0xFFA78BFA)
                                    else -> WinCyan
                                }
                                Icon(icon, contentDescription = entry.name, tint = tint, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WinTextPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!entry.isDirectory) {
                                    Text(
                                        text = formatFileSize(entry.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WinTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VirtualFileRow(
    entry: VirtualFileEntry,
    onOpen: () -> Unit,
    onOpenNewWindow: (() -> Unit)?,
    onCopy: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = WinMicaCard.copy(alpha = 0.65f),
        border = BorderStroke(0.5.dp, WinBorderSubtle.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val (icon, tint) = when {
                entry.isDirectory -> Icons.Filled.Folder to WinAmber
                entry.extension == "exe" || entry.extension == "dll" -> Icons.Filled.Memory to Color(0xFFA78BFA)
                entry.extension in listOf("png", "jpg", "jpeg", "webp") -> Icons.Filled.Image to Color(0xFFF472B6)
                else -> Icons.Filled.Description to WinCyan
            }
            Icon(icon, contentDescription = entry.name, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WinTextPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (entry.isDirectory) "Papka" else "${entry.extension.uppercase()} • ${formatFileSize(entry.sizeBytes)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = WinTextSecondary
                )
            }
            if (onOpenNewWindow != null) {
                IconButton(onClick = onOpenNewWindow, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = "Yangi oynada ochish", tint = WinEmerald, modifier = Modifier.size(15.dp))
                }
            }
            IconButton(onClick = onCopy, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Nusxa olish", tint = WinTextSecondary, modifier = Modifier.size(14.dp))
            }
            IconButton(onClick = onRename, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Filled.Edit, contentDescription = "Nomini o'zgartirish", tint = WinTextSecondary, modifier = Modifier.size(14.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Filled.Delete, contentDescription = "O'chirish", tint = WinTextSecondary, modifier = Modifier.size(15.dp))
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${String.format("%.1f", kb)} KB"
    val mb = kb / 1024.0
    return "${String.format("%.1f", mb)} MB"
}
