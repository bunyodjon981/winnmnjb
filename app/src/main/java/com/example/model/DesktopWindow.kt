package com.example.model

enum class WinAppType(val defaultTitle: String) {
    EXPLORER("Fayl menejeri"),
    EXE_HOST("Windows Dasturi"),
    EDGE_BROWSER("Microsoft Edge"),
    CMD("Buyruqlar satri (cmd.exe)"),
    NOTEPAD("Bloknot (notepad.exe)"),
    CALCULATOR("Kalkulyator (calc.exe)"),
    PAINT("Paint (mspaint.exe)"),
    TASK_MANAGER("Vazifa menejeri"),
    SETTINGS("Tizim sozlamalari"),
    PHOTO_VIEWER("Rasmlar ko'ruvchi"),
    ANDROID_APPS("Telefon ilovalari")
}

data class DesktopWindow(
    val id: String,
    val appType: WinAppType,
    val title: String,
    val xDp: Float,
    val yDp: Float,
    val widthDp: Float,
    val heightDp: Float,
    val isMinimized: Boolean = false,
    val isMaximized: Boolean = false,
    val zIndex: Int = 1,
    val initialPath: String? = null,
    val targetFilePath: String? = null,
    val targetUriString: String? = null
)

data class DesktopShortcut(
    val id: String,
    val title: String,
    val subtitle: String,
    val appType: WinAppType,
    val initialPath: String? = null,
    val targetFilePath: String? = null
)

enum class BootStage {
    LOADING,
    FIRST_TIME_SETUP,
    BOOT_ANIMATION,
    DESKTOP
}
