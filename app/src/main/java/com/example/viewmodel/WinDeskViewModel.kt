package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PreferencesRepository
import com.example.data.WinDeskPrefs
import com.example.engine.DiskStorageStats
import com.example.engine.ExeExecutionResult
import com.example.engine.InstalledAndroidApp
import com.example.engine.PeAnalysisResult
import com.example.engine.PeParser
import com.example.engine.PhoneAppsManager
import com.example.engine.PhoneStorageManager
import com.example.engine.SystemTelemetry
import com.example.engine.SystemTelemetryManager
import com.example.engine.VirtualDiskManager
import com.example.engine.Win32ExeRunner
import com.example.model.BootStage
import com.example.model.DesktopShortcut
import com.example.model.DesktopWindow
import com.example.model.WinAppType
import com.example.model.WinArch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class ArchMismatchDialogState(
    val fileName: String,
    val analysis: PeAnalysisResult,
    val winPath: String?,
    val uriString: String?
)

data class WinDeskUiState(
    val bootStage: BootStage = BootStage.LOADING,
    val prefs: WinDeskPrefs = WinDeskPrefs(),
    val windows: List<DesktopWindow> = emptyList(),
    val activeWindowId: String? = null,
    val isStartMenuOpen: Boolean = false,
    val isQuickSettingsOpen: Boolean = false,
    val selectedShortcutId: String? = null,
    val startSearchQuery: String = "",
    val clipboardWinPath: String? = null,
    val diskStats: DiskStorageStats = DiskStorageStats(
        totalCapacityBytes = VirtualDiskManager.TOTAL_128_GB_BYTES,
        usedBytes = 18_000_000_000L,
        freeBytes = VirtualDiskManager.TOTAL_128_GB_BYTES - 18_000_000_000L
    ),
    val telemetry: SystemTelemetry? = null,
    val installedAndroidApps: List<InstalledAndroidApp> = emptyList(),
    val exeExecutionCache: Map<String, ExeExecutionResult> = emptyMap(),
    val archMismatchDialog: ArchMismatchDialogState? = null,
    val toastMessage: String? = null,
    val diskRevision: Int = 0
)

class WinDeskViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application)
    val diskManager = VirtualDiskManager(application)
    val phoneStorage = PhoneStorageManager(application)
    val phoneApps = PhoneAppsManager(application)
    private val telemetryManager = SystemTelemetryManager(application)

    private val _uiState = MutableStateFlow(WinDeskUiState())
    val uiState: StateFlow<WinDeskUiState> = _uiState.asStateFlow()

    private var nextZIndex = 10
    private var cascadeOffsetIndex = 0

    val desktopShortcuts: List<DesktopShortcut> = listOf(
        DesktopShortcut(
            id = "sc_this_pc",
            title = "Bu kompyuter",
            subtitle = "128 GB (C:)",
            appType = WinAppType.EXPLORER,
            initialPath = VirtualDiskManager.ROOT_WIN_PATH
        ),
        DesktopShortcut(
            id = "sc_docs",
            title = "Hujjatlar",
            subtitle = "Papka",
            appType = WinAppType.EXPLORER,
            initialPath = VirtualDiskManager.DOCUMENTS_WIN_PATH
        ),
        DesktopShortcut(
            id = "sc_programs",
            title = "Dasturlar (.EXE)",
            subtitle = "Program Files",
            appType = WinAppType.EXPLORER,
            initialPath = "C:\\Program Files\\WinDeskTools"
        ),
        DesktopShortcut(
            id = "sc_phone",
            title = "Telefon fayllari",
            subtitle = "Disk (D:)",
            appType = WinAppType.EXPLORER,
            initialPath = "PHONE_STORAGE"
        ),
        DesktopShortcut(
            id = "sc_recycle",
            title = "Chiqindi qutisi",
            subtitle = "Recycle Bin",
            appType = WinAppType.EXPLORER,
            initialPath = VirtualDiskManager.RECYCLE_WIN_PATH
        ),
        DesktopShortcut(
            id = "sc_edge",
            title = "Microsoft Edge",
            subtitle = "msedge.exe",
            appType = WinAppType.EDGE_BROWSER
        ),
        DesktopShortcut(
            id = "sc_cmd",
            title = "Buyruqlar satri",
            subtitle = "cmd.exe",
            appType = WinAppType.CMD
        ),
        DesktopShortcut(
            id = "sc_notepad",
            title = "Bloknot",
            subtitle = "notepad.exe",
            appType = WinAppType.NOTEPAD,
            targetFilePath = "${VirtualDiskManager.DOCUMENTS_WIN_PATH}\\Xush_kelibsiz.txt"
        ),
        DesktopShortcut(
            id = "sc_calc",
            title = "Kalkulyator",
            subtitle = "calc.exe",
            appType = WinAppType.CALCULATOR
        ),
        DesktopShortcut(
            id = "sc_paint",
            title = "Paint",
            subtitle = "mspaint.exe",
            appType = WinAppType.PAINT
        ),
        DesktopShortcut(
            id = "sc_taskmgr",
            title = "Vazifa menejeri",
            subtitle = "taskmgr.exe",
            appType = WinAppType.TASK_MANAGER
        ),
        DesktopShortcut(
            id = "sc_settings",
            title = "Sozlamalar",
            subtitle = "control.exe",
            appType = WinAppType.SETTINGS
        ),
        DesktopShortcut(
            id = "sc_android_apps",
            title = "Telefon ilovalari",
            subtitle = "Android APK",
            appType = WinAppType.ANDROID_APPS
        )
    )

    init {
        initializeSystem()
    }

    private fun initializeSystem() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                diskManager.ensureInitialized()
            }
            val initialPrefs = prefsRepo.prefsFlow.first()
            val stats = withContext(Dispatchers.IO) { diskManager.getStorageStats() }
            val telemetry = telemetryManager.snapshot()

            _uiState.update {
                it.copy(
                    prefs = initialPrefs,
                    diskStats = stats,
                    telemetry = telemetry,
                    bootStage = if (initialPrefs.isSetupDone) BootStage.BOOT_ANIMATION else BootStage.FIRST_TIME_SETUP
                )
            }

            if (initialPrefs.isSetupDone) {
                runBootSequence()
            }

            launch {
                prefsRepo.prefsFlow.collect { updatedPrefs ->
                    _uiState.update { it.copy(prefs = updatedPrefs) }
                }
            }

            launch(Dispatchers.IO) {
                val apps = phoneApps.loadInstalledApps()
                _uiState.update { it.copy(installedAndroidApps = apps) }
            }

            launch {
                while (true) {
                    delay(5000L)
                    _uiState.update { it.copy(telemetry = telemetryManager.snapshot()) }
                }
            }
        }
    }

    fun selectInitialArchitectureAndBoot(arch: WinArch) {
        viewModelScope.launch {
            prefsRepo.completeInitialSetup(arch)
            _uiState.update {
                it.copy(
                    prefs = it.prefs.copy(isSetupDone = true, arch = arch),
                    bootStage = BootStage.BOOT_ANIMATION
                )
            }
            runBootSequence()
        }
    }

    fun switchArchitectureAndReboot(arch: WinArch) {
        viewModelScope.launch {
            prefsRepo.setArchitecture(arch)
            _uiState.update {
                it.copy(
                    windows = emptyList(),
                    activeWindowId = null,
                    isStartMenuOpen = false,
                    isQuickSettingsOpen = false,
                    archMismatchDialog = null,
                    prefs = it.prefs.copy(arch = arch),
                    bootStage = BootStage.BOOT_ANIMATION
                )
            }
            runBootSequence()
        }
    }

    fun restartWindows() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    windows = emptyList(),
                    activeWindowId = null,
                    isStartMenuOpen = false,
                    isQuickSettingsOpen = false,
                    bootStage = BootStage.BOOT_ANIMATION
                )
            }
            runBootSequence()
        }
    }

    private suspend fun runBootSequence() {
        delay(2200L)
        _uiState.update { state ->
            state.copy(bootStage = BootStage.DESKTOP)
        }
        if (_uiState.value.windows.isEmpty()) {
            openApp(
                appType = WinAppType.EXPLORER,
                title = "Bu kompyuter — Mahalliy disk (C: 128 GB)",
                initialPath = VirtualDiskManager.ROOT_WIN_PATH
            )
        }
    }

    fun refreshDiskStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val stats = diskManager.getStorageStats()
            _uiState.update { it.copy(diskStats = stats, diskRevision = it.diskRevision + 1) }
        }
    }

    fun copyPathToClipboard(winPath: String) {
        _uiState.update { it.copy(clipboardWinPath = winPath) }
        showToast("Nusxa olindi: ${winPath.substringAfterLast('\\')}")
    }

    fun pasteFromClipboard(destDirWinPath: String) {
        val srcPath = _uiState.value.clipboardWinPath ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val srcFile = diskManager.toRealFile(srcPath)
            val destDir = diskManager.toRealFile(destDirWinPath)
            if (srcFile.exists() && destDir.isDirectory) {
                var target = java.io.File(destDir, srcFile.name)
                if (target.exists()) {
                    target = java.io.File(destDir, "nusxa_${srcFile.name}")
                }
                srcFile.copyRecursively(target, overwrite = true)
                refreshDiskStats()
                showToast("Joylashtirildi: ${target.name}")
            }
        }
    }

    fun setWallpaper(id: String) {
        viewModelScope.launch { prefsRepo.setWallpaper(id) }
    }

    fun applyExtractedWallpaper(bitmap: android.graphics.Bitmap) {
        viewModelScope.launch(Dispatchers.IO) {
            diskManager.saveCustomWallpaper(bitmap)
            prefsRepo.setWallpaper("custom_exe")
            _uiState.update { it.copy(diskRevision = it.diskRevision + 1) }
            showToast("Rasm WinDesk ish stoli foniga o'rnatildi!")
        }
    }

    fun setMountedTreeUri(uriString: String?) {
        viewModelScope.launch {
            prefsRepo.setMountedTreeUri(uriString)
            showToast(if (uriString != null) "Telefon papkasi D:\\ diskiga ulandi" else "Telefon papkasi uzildi")
        }
    }

    fun toggleStartMenu() {
        _uiState.update {
            it.copy(
                isStartMenuOpen = !it.isStartMenuOpen,
                isQuickSettingsOpen = false,
                startSearchQuery = ""
            )
        }
    }

    fun toggleQuickSettings() {
        _uiState.update {
            it.copy(
                isQuickSettingsOpen = !it.isQuickSettingsOpen,
                isStartMenuOpen = false
            )
        }
    }

    fun closeAllPopups() {
        _uiState.update {
            it.copy(
                isStartMenuOpen = false,
                isQuickSettingsOpen = false,
                selectedShortcutId = null
            )
        }
    }

    fun selectShortcut(id: String?) {
        _uiState.update { it.copy(selectedShortcutId = id, isStartMenuOpen = false, isQuickSettingsOpen = false) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(startSearchQuery = query) }
    }

    fun openApp(
        appType: WinAppType,
        title: String? = null,
        initialPath: String? = null,
        targetFilePath: String? = null,
        targetUriString: String? = null
    ) {
        _uiState.update { state ->
            if (appType == WinAppType.TASK_MANAGER || appType == WinAppType.SETTINGS || appType == WinAppType.ANDROID_APPS) {
                val existing = state.windows.firstOrNull { it.appType == appType }
                if (existing != null) {
                    val newZ = ++nextZIndex
                    val updated = state.windows.map {
                        if (it.id == existing.id) it.copy(isMinimized = false, zIndex = newZ) else it
                    }
                    return@update state.copy(
                        windows = updated,
                        activeWindowId = existing.id,
                        isStartMenuOpen = false,
                        isQuickSettingsOpen = false
                    )
                }
            }

            val id = UUID.randomUUID().toString()
            val newZ = ++nextZIndex
            val offset = (cascadeOffsetIndex % 5) * 24f
            cascadeOffsetIndex++

            val defaultSize = when (appType) {
                WinAppType.CALCULATOR -> 300f to 350f
                WinAppType.CMD -> 500f to 320f
                WinAppType.NOTEPAD -> 470f to 320f
                WinAppType.PAINT -> 520f to 340f
                WinAppType.EXPLORER -> 560f to 345f
                WinAppType.EXE_HOST -> 530f to 355f
                WinAppType.EDGE_BROWSER -> 580f to 355f
                WinAppType.TASK_MANAGER -> 500f to 330f
                WinAppType.SETTINGS -> 520f to 340f
                WinAppType.PHOTO_VIEWER -> 460f to 320f
                WinAppType.ANDROID_APPS -> 510f to 335f
            }

            val newWindow = DesktopWindow(
                id = id,
                appType = appType,
                title = title ?: appType.defaultTitle,
                xDp = 96f + offset,
                yDp = 16f + (offset * 0.55f),
                widthDp = defaultSize.first,
                heightDp = defaultSize.second,
                isMinimized = false,
                isMaximized = false,
                zIndex = newZ,
                initialPath = initialPath,
                targetFilePath = targetFilePath,
                targetUriString = targetUriString
            )

            state.copy(
                windows = state.windows + newWindow,
                activeWindowId = id,
                isStartMenuOpen = false,
                isQuickSettingsOpen = false
            )
        }
    }

    fun focusWindow(windowId: String) {
        _uiState.update { state ->
            val newZ = ++nextZIndex
            state.copy(
                windows = state.windows.map {
                    if (it.id == windowId) it.copy(isMinimized = false, zIndex = newZ) else it
                },
                activeWindowId = windowId,
                isStartMenuOpen = false,
                isQuickSettingsOpen = false
            )
        }
    }

    fun toggleMinimizeFromTaskbar(windowId: String) {
        _uiState.update { state ->
            val target = state.windows.firstOrNull { it.id == windowId } ?: return@update state
            if (!target.isMinimized && state.activeWindowId == windowId) {
                val nextActive = state.windows
                    .filter { it.id != windowId && !it.isMinimized }
                    .maxByOrNull { it.zIndex }?.id
                state.copy(
                    windows = state.windows.map {
                        if (it.id == windowId) it.copy(isMinimized = true) else it
                    },
                    activeWindowId = nextActive
                )
            } else {
                val newZ = ++nextZIndex
                state.copy(
                    windows = state.windows.map {
                        if (it.id == windowId) it.copy(isMinimized = false, zIndex = newZ) else it
                    },
                    activeWindowId = windowId
                )
            }
        }
    }

    fun minimizeWindow(windowId: String) {
        _uiState.update { state ->
            val nextActive = state.windows
                .filter { it.id != windowId && !it.isMinimized }
                .maxByOrNull { it.zIndex }?.id
            state.copy(
                windows = state.windows.map {
                    if (it.id == windowId) it.copy(isMinimized = true) else it
                },
                activeWindowId = nextActive
            )
        }
    }

    fun toggleMaximizeWindow(windowId: String) {
        _uiState.update { state ->
            val newZ = ++nextZIndex
            state.copy(
                windows = state.windows.map {
                    if (it.id == windowId) it.copy(isMaximized = !it.isMaximized, zIndex = newZ) else it
                },
                activeWindowId = windowId
            )
        }
    }

    fun closeWindow(windowId: String) {
        _uiState.update { state ->
            val remaining = state.windows.filterNot { it.id == windowId }
            val nextActive = remaining.filter { !it.isMinimized }.maxByOrNull { it.zIndex }?.id
            state.copy(
                windows = remaining,
                activeWindowId = nextActive
            )
        }
    }

    fun moveWindow(windowId: String, dxDp: Float, dyDp: Float, areaWidthDp: Float, areaHeightDp: Float) {
        _uiState.update { state ->
            state.copy(
                windows = state.windows.map { w ->
                    if (w.id == windowId && !w.isMaximized) {
                        val maxX = (areaWidthDp - 120f).coerceAtLeast(0f)
                        val maxY = (areaHeightDp - 44f).coerceAtLeast(0f)
                        w.copy(
                            xDp = (w.xDp + dxDp).coerceIn(-w.widthDp + 120f, maxX),
                            yDp = (w.yDp + dyDp).coerceIn(0f, maxY)
                        )
                    } else w
                }
            )
        }
    }

    fun resizeWindow(windowId: String, dwDp: Float, dhDp: Float, areaWidthDp: Float, areaHeightDp: Float) {
        _uiState.update { state ->
            state.copy(
                windows = state.windows.map { w ->
                    if (w.id == windowId && !w.isMaximized) {
                        val maxW = (areaWidthDp - w.xDp).coerceAtLeast(260f)
                        val maxH = (areaHeightDp - w.yDp).coerceAtLeast(180f)
                        w.copy(
                            widthDp = (w.widthDp + dwDp).coerceIn(260f, maxW),
                            heightDp = (w.heightDp + dhDp).coerceIn(180f, maxH)
                        )
                    } else w
                }
            )
        }
    }

    fun toggleShowDesktop() {
        _uiState.update { state ->
            val anyVisible = state.windows.any { !it.isMinimized }
            state.copy(
                windows = state.windows.map { it.copy(isMinimized = anyVisible) },
                activeWindowId = if (anyVisible) null else state.windows.maxByOrNull { it.zIndex }?.id,
                isStartMenuOpen = false,
                isQuickSettingsOpen = false
            )
        }
    }

    fun updateWindowTitle(windowId: String, newTitle: String) {
        _uiState.update { state ->
            state.copy(
                windows = state.windows.map { if (it.id == windowId) it.copy(title = newTitle) else it }
            )
        }
    }

    /**
     * Runs any 32-bit (PE32) or 64-bit (PE32+) .EXE directly as a Windows GUI/Console application.
     * Built-in Windows system executables launch their native desktop app windows,
     * while external or custom .EXE binaries run directly in Win32ExeRunner with full resource extraction.
     */
    fun openExecutable(winPath: String? = null, uriString: String? = null) {
        viewModelScope.launch {
            val (fileName, bytes) = withContext(Dispatchers.IO) {
                if (winPath != null) {
                    val realFile = diskManager.toRealFile(winPath)
                    realFile.name to diskManager.readBytes(winPath)
                } else if (uriString != null) {
                    val uri = Uri.parse(uriString)
                    phoneStorage.readBytesFromUri(uri)
                } else {
                    "unknown.exe" to ByteArray(0)
                }
            }

            // If it's a core built-in Windows system executable, launch its full app window directly
            if (launchBuiltInByExeName(fileName)) {
                return@launch
            }

            // Otherwise, load resources + run PE32/PE32+ binary in Win32ExeRunner as a Windows GUI app
            val cacheKey = winPath ?: uriString ?: fileName
            openApp(
                appType = WinAppType.EXE_HOST,
                title = fileName.substringBeforeLast('.'),
                targetFilePath = winPath,
                targetUriString = uriString
            )

            val execResult = withContext(Dispatchers.Default) {
                Win32ExeRunner.runExecutable(fileName, bytes)
            }
            val displayTitle = execResult.resources.versionInfo.productName?.takeIf { it.isNotBlank() }
                ?: execResult.guiAlerts.firstOrNull()?.title?.takeIf { it.isNotBlank() }
                ?: fileName.substringBeforeLast('.')
            _uiState.update { state ->
                val updatedWindows = state.windows.map { w ->
                    if (w.appType == WinAppType.EXE_HOST && (w.targetFilePath == winPath && w.targetUriString == uriString)) {
                        w.copy(title = displayTitle)
                    } else w
                }
                state.copy(
                    windows = updatedWindows,
                    exeExecutionCache = state.exeExecutionCache + (cacheKey to execResult)
                )
            }
        }
    }

    fun launchBuiltInByExeName(exeName: String): Boolean {
        when (exeName.lowercase()) {
            "notepad.exe" -> openApp(WinAppType.NOTEPAD)
            "calc.exe" -> openApp(WinAppType.CALCULATOR)
            "cmd.exe" -> openApp(WinAppType.CMD)
            "mspaint.exe" -> openApp(WinAppType.PAINT)
            "taskmgr.exe" -> openApp(WinAppType.TASK_MANAGER)
            "control.exe" -> openApp(WinAppType.SETTINGS)
            "msedge.exe" -> openApp(WinAppType.EDGE_BROWSER)
            "explorer.exe" -> openApp(WinAppType.EXPLORER, initialPath = VirtualDiskManager.ROOT_WIN_PATH)
            else -> return false
        }
        return true
    }

    fun dismissArchMismatchDialog() {
        _uiState.update { it.copy(archMismatchDialog = null) }
    }

    fun importPhoneFileToDownloadsAndOpen(uri: Uri) {
        viewModelScope.launch {
            val entry = withContext(Dispatchers.IO) {
                diskManager.importUriToDownloads(uri)
            }
            if (entry == null) {
                showToast("Faylni o'qib bo'lmadi")
                return@launch
            }
            refreshDiskStats()
            when (entry.extension) {
                "exe" -> openExecutable(winPath = entry.winPath)
                "txt", "bat", "ini", "log", "json", "md", "xml" -> openApp(
                    WinAppType.NOTEPAD,
                    title = "${entry.name} — Bloknot",
                    targetFilePath = entry.winPath
                )
                "png", "jpg", "jpeg", "webp" -> openApp(
                    WinAppType.PHOTO_VIEWER,
                    title = "${entry.name} — Rasmlar",
                    targetFilePath = entry.winPath
                )
                else -> showToast("${entry.name} -> C:\\Users\\Foydalanuvchi\\Downloads ga yuklandi")
            }
        }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
        viewModelScope.launch {
            delay(3200L)
            _uiState.update { if (it.toastMessage == message) it.copy(toastMessage = null) else it }
        }
    }

    fun launchAndroidApp(packageName: String) {
        val ok = phoneApps.launchApp(packageName)
        if (!ok) showToast("Ilovani ochib bo'lmadi")
    }
}
