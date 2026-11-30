package com.example.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.text.DecimalFormat

data class VirtualFileEntry(
    val name: String,
    val winPath: String,
    val realFile: File,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String
)

data class DiskStorageStats(
    val totalCapacityBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long
) {
    val usedRatio: Float
        get() = (usedBytes.toDouble() / totalCapacityBytes.toDouble()).toFloat().coerceIn(0f, 1f)

    fun formatGb(bytes: Long): String {
        val gb = bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        return "${DecimalFormat("0.0").format(gb)} GB"
    }
}

class VirtualDiskManager(private val context: Context) {

    companion object {
        const val TOTAL_128_GB_BYTES: Long = 128L * 1024L * 1024L * 1024L
        private const val SYSTEM_OS_FOOTPRINT_BYTES: Long = 17_825_792_000L // ~16.6 GB OS image
        const val ROOT_WIN_PATH = "C:\\"
        const val USER_HOME_WIN_PATH = "C:\\Users\\Foydalanuvchi"
        const val DESKTOP_WIN_PATH = "C:\\Users\\Foydalanuvchi\\Desktop"
        const val DOCUMENTS_WIN_PATH = "C:\\Users\\Foydalanuvchi\\Documents"
        const val DOWNLOADS_WIN_PATH = "C:\\Users\\Foydalanuvchi\\Downloads"
        const val PICTURES_WIN_PATH = "C:\\Users\\Foydalanuvchi\\Pictures"
        const val SYSTEM32_WIN_PATH = "C:\\Windows\\System32"
        const val RECYCLE_WIN_PATH = "C:\\RecycleBin"
    }

    private val rootDir: File = File(context.filesDir, "WinDisk_C")

    fun ensureInitialized() {
        if (!rootDir.exists()) {
            rootDir.mkdirs()
        }
        val requiredDirs = listOf(
            "Windows/System32",
            "Program Files/WinDeskTools",
            "Program Files (x86)/LegacyApps",
            "Users/Foydalanuvchi/Desktop",
            "Users/Foydalanuvchi/Documents",
            "Users/Foydalanuvchi/Downloads",
            "Users/Foydalanuvchi/Pictures",
            "RecycleBin"
        )
        requiredDirs.forEach { rel ->
            File(rootDir, rel).mkdirs()
        }

        seedFileIfMissing("Windows/System32/notepad.exe") {
            PeBinaryBuilder.buildSampleExecutable(
                is64Bit = true,
                isConsole = false,
                internalDescription = "Bloknot (Windows Notepad) 64-bit",
                dllImports = listOf("KERNEL32.dll", "USER32.dll", "COMDLG32.dll")
            )
        }
        seedFileIfMissing("Windows/System32/calc.exe") {
            PeBinaryBuilder.buildSampleExecutable(
                is64Bit = false,
                isConsole = false,
                internalDescription = "Windows Kalkulyator (x86 32-bit)",
                dllImports = listOf("KERNEL32.dll", "USER32.dll", "GDI32.dll")
            )
        }
        seedFileIfMissing("Windows/System32/cmd.exe") {
            PeBinaryBuilder.buildSampleExecutable(
                is64Bit = true,
                isConsole = true,
                internalDescription = "Windows Buyruqlar Satri (CMD.EXE)",
                dllImports = listOf("KERNEL32.dll", "ADVAPI32.dll", "SHELL32.dll")
            )
        }
        seedFileIfMissing("Windows/System32/mspaint.exe") {
            PeBinaryBuilder.buildSampleExecutable(
                is64Bit = false,
                isConsole = false,
                internalDescription = "Microsoft Paint Grafik Muharriri",
                dllImports = listOf("KERNEL32.dll", "USER32.dll", "GDIPLUS.dll")
            )
        }
        seedFileIfMissing("Windows/System32/taskmgr.exe") {
            PeBinaryBuilder.buildSampleExecutable(
                is64Bit = true,
                isConsole = false,
                internalDescription = "Windows Vazifa Menejeri (Task Manager)",
                dllImports = listOf("KERNEL32.dll", "NTDLL.dll", "PSAPI.dll")
            )
        }
        seedFileIfMissing("Windows/System32/control.exe") {
            PeBinaryBuilder.buildSampleExecutable(
                is64Bit = false,
                isConsole = false,
                internalDescription = "Boshqaruv Paneli (Control Panel)",
                dllImports = listOf("KERNEL32.dll", "USER32.dll", "SHELL32.dll")
            )
        }
        seedFileIfMissing("Windows/System32/msedge.exe") {
            PeBinaryBuilder.buildSampleExecutable(
                is64Bit = true,
                isConsole = false,
                internalDescription = "Microsoft Edge Web Brauzeri",
                dllImports = listOf("KERNEL32.dll", "USER32.dll", "WININET.dll")
            )
        }
        seedFileIfMissing("Program Files/WinDeskTools/Salom_WinDesk_x64.exe") {
            PeBinaryBuilder.buildRunnableDemoExecutable(
                is64Bit = true,
                windowTitle = "Salom WinDesk (64-bit .EXE)",
                windowBody = "Ushbu haqiqiy 64-bit (x64) .EXE dasturi WinDesk CPU emulyatori orqali ishga tushirildi!",
                consoleGreeting = "Salom! Men 64-bit x64 mashina kodida bajarilayotgan haqiqiy .EXE dasturiman."
            )
        }
        seedFileIfMissing("Program Files/WinDeskTools/Kompyuter_Malumot_x64.exe") {
            PeBinaryBuilder.buildRunnableDemoExecutable(
                is64Bit = true,
                windowTitle = "Tizim Pasporti (x64)",
                windowBody = "Kompyuter: WINDESK-PC | Disk (C:): 128 GB SSD | Muhit: 64-bit x64 PE32+",
                consoleGreeting = "WINDESK-PC: 128 GB SSD va x64 Win32 API quyi tizimi faol."
            )
        }
        seedFileIfMissing("Program Files (x86)/LegacyApps/Hisob_x86.exe") {
            PeBinaryBuilder.buildRunnableDemoExecutable(
                is64Bit = false,
                windowTitle = "Klassik Dastur (32-bit x86)",
                windowBody = "Ushbu 32-bit (x86) .EXE dastur ham 32-bit, ham 64-bit Windows muhitida ishlaydi!",
                consoleGreeting = "x86 32-bit PE32 dastur muvaffaqiyatli yuklandi."
            )
        }

        val welcomeFile = File(rootDir, "Users/Foydalanuvchi/Documents/Xush_kelibsiz.txt")
        if (!welcomeFile.exists()) {
            welcomeFile.writeText(
                """
                WinDesk 128 GB Virtual Kompyuter Tizimiga xush kelibsiz!
                ========================================================
                - Mahalliy Disk (C:): 128.0 GB sig'im
                - Arxitektura: 32-bit (x86) va 64-bit (x64) qo'llab-quvvatlash
                - Ko'p oynali rejim: Papkalar va ilovalarni bir vaqtda oching, suring va o'lchamini o'zgartiring.
                - .EXE o'quvchi: C:\Windows\System32 yoki telefoningiz xotirasidagi haqiqiy .EXE fayllarni oching!
                - Telefon fayllari: Fayl menejerida "Telefon xotirasi (D:\)" bo'limidan telefoningizdagi papkalarni ulang.
                """.trimIndent()
            )
        }

        val batFile = File(rootDir, "Users/Foydalanuvchi/Documents/tizim_tekshiruv.bat")
        if (!batFile.exists()) {
            batFile.writeText(
                """
                @echo off
                echo WinDesk 128 GB Tizim Tekshiruvi boshlandi...
                ver
                systeminfo
                dir C:\Windows\System32
                echo Barcha tizim komponentlari tayyor!
                """.trimIndent()
            )
        }
    }

    private fun seedFileIfMissing(relativePath: String, contentBuilder: () -> ByteArray) {
        val file = File(rootDir, relativePath)
        if (!file.exists()) {
            file.parentFile?.mkdirs()
            file.writeBytes(contentBuilder())
        }
    }

    fun resetDisk() {
        rootDir.deleteRecursively()
        ensureInitialized()
    }

    fun getStorageStats(): DiskStorageStats {
        ensureInitialized()
        val actualUserBytes = computeDirSize(rootDir)
        val used = (SYSTEM_OS_FOOTPRINT_BYTES + actualUserBytes).coerceAtMost(TOTAL_128_GB_BYTES)
        val free = (TOTAL_128_GB_BYTES - used).coerceAtLeast(0L)
        return DiskStorageStats(
            totalCapacityBytes = TOTAL_128_GB_BYTES,
            usedBytes = used,
            freeBytes = free
        )
    }

    private fun computeDirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { computeDirSize(it) } ?: 0L
    }

    fun toRealFile(winPath: String): File {
        val normalized = winPath
            .replace("C:\\", "")
            .replace("C:", "")
            .replace("\\", "/")
            .trim('/')
        val target = if (normalized.isEmpty()) rootDir else File(rootDir, normalized)
        // Guard against directory traversal
        val canonicalRoot = rootDir.canonicalPath
        val canonicalTarget = target.canonicalPath
        return if (canonicalTarget.startsWith(canonicalRoot)) target else rootDir
    }

    fun toWinPath(file: File): String {
        val canonicalRoot = rootDir.canonicalPath
        val canonicalFile = file.canonicalPath
        if (canonicalFile == canonicalRoot) return ROOT_WIN_PATH
        val rel = canonicalFile.removePrefix(canonicalRoot).trimStart(File.separatorChar)
        return "C:\\" + rel.replace(File.separatorChar, '\\')
    }

    fun listDirectory(winPath: String): List<VirtualFileEntry> {
        ensureInitialized()
        val dir = toRealFile(winPath)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.map { f ->
                VirtualFileEntry(
                    name = f.name,
                    winPath = toWinPath(f),
                    realFile = f,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isDirectory) 0L else f.length(),
                    lastModified = f.lastModified(),
                    extension = if (f.isDirectory) "" else f.extension.lowercase()
                )
            }
            ?.sortedWith(compareByDescending<VirtualFileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
            ?: emptyList()
    }

    fun getParentWinPath(winPath: String): String {
        val trimmed = winPath.trimEnd('\\')
        if (trimmed == "C:" || trimmed.isEmpty()) return ROOT_WIN_PATH
        val idx = trimmed.lastIndexOf('\\')
        return if (idx <= 2) ROOT_WIN_PATH else trimmed.substring(0, idx)
    }

    fun createFolder(parentWinPath: String, folderName: String): Boolean {
        val cleanName = folderName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        if (cleanName.isEmpty()) return false
        val target = File(toRealFile(parentWinPath), cleanName)
        return if (!target.exists()) target.mkdirs() else false
    }

    fun createFile(parentWinPath: String, fileName: String, content: String = ""): VirtualFileEntry? {
        val cleanName = fileName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        if (cleanName.isEmpty()) return null
        val target = File(toRealFile(parentWinPath), cleanName)
        target.parentFile?.mkdirs()
        target.writeText(content)
        return VirtualFileEntry(
            name = target.name,
            winPath = toWinPath(target),
            realFile = target,
            isDirectory = false,
            sizeBytes = target.length(),
            lastModified = target.lastModified(),
            extension = target.extension.lowercase()
        )
    }

    fun writeBytesFile(parentWinPath: String, fileName: String, bytes: ByteArray): VirtualFileEntry? {
        val cleanName = fileName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        if (cleanName.isEmpty()) return null
        val target = File(toRealFile(parentWinPath), cleanName)
        target.parentFile?.mkdirs()
        target.writeBytes(bytes)
        return VirtualFileEntry(
            name = target.name,
            winPath = toWinPath(target),
            realFile = target,
            isDirectory = false,
            sizeBytes = target.length(),
            lastModified = target.lastModified(),
            extension = target.extension.lowercase()
        )
    }

    fun readText(winPath: String): String {
        val f = toRealFile(winPath)
        return if (f.exists() && f.isFile) f.readText() else ""
    }

    fun writeText(winPath: String, content: String) {
        val f = toRealFile(winPath)
        f.parentFile?.mkdirs()
        f.writeText(content)
    }

    fun readBytes(winPath: String, maxBytes: Int = 48 * 1024 * 1024): ByteArray {
        val f = toRealFile(winPath)
        if (!f.exists() || !f.isFile) return ByteArray(0)
        return f.inputStream().use { input ->
            val len = f.length().coerceAtMost(maxBytes.toLong()).toInt()
            val buf = ByteArray(len)
            var readTotal = 0
            while (readTotal < len) {
                val r = input.read(buf, readTotal, len - readTotal)
                if (r <= 0) break
                readTotal += r
            }
            if (readTotal == len) buf else buf.copyOf(readTotal)
        }
    }

    fun getCustomWallpaperFile(): File = File(toRealFile(PICTURES_WIN_PATH), "windesk_custom_wallpaper.png")

    fun saveCustomWallpaper(bitmap: android.graphics.Bitmap): File {
        val file = getCustomWallpaperFile()
        file.parentFile?.mkdirs()
        file.outputStream().use { out ->
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, out)
        }
        return file
    }

    fun deleteEntry(winPath: String): Boolean {
        val f = toRealFile(winPath)
        if (!f.exists()) return false
        val recycleDir = toRealFile(RECYCLE_WIN_PATH)
        return if (f.canonicalPath.startsWith(recycleDir.canonicalPath)) {
            f.deleteRecursively()
        } else {
            val dest = File(recycleDir, "${System.currentTimeMillis()}_${f.name}")
            f.renameTo(dest) || f.copyRecursively(dest, overwrite = true).also { if (it) f.deleteRecursively() }
        }
    }

    fun emptyRecycleBin() {
        val recycleDir = toRealFile(RECYCLE_WIN_PATH)
        recycleDir.listFiles()?.forEach { it.deleteRecursively() }
    }

    fun renameEntry(winPath: String, newName: String): Boolean {
        val cleanName = newName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        if (cleanName.isEmpty()) return false
        val f = toRealFile(winPath)
        if (!f.exists()) return false
        val target = File(f.parentFile, cleanName)
        return if (!target.exists()) f.renameTo(target) else false
    }

    fun importUriToDownloads(uri: Uri): VirtualFileEntry? {
        val displayName = resolveDisplayName(uri) ?: "imported_${System.currentTimeMillis()}.bin"
        val destDir = toRealFile(DOWNLOADS_WIN_PATH)
        destDir.mkdirs()
        val destFile = File(destDir, displayName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return null

        return VirtualFileEntry(
            name = destFile.name,
            winPath = toWinPath(destFile),
            realFile = destFile,
            isDirectory = false,
            sizeBytes = destFile.length(),
            lastModified = destFile.lastModified(),
            extension = destFile.extension.lowercase()
        )
    }

    fun resolveDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return c.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
