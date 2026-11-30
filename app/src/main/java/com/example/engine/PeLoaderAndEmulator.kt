package com.example.engine

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Calendar

data class Win32GuiAlert(
    val title: String,
    val message: String,
    val isWindow: Boolean = false
)

data class Win32Control(
    val className: String,
    val text: String,
    val controlId: Int
)

enum class ExeAppCategory(val titleUz: String) {
    LIVE_WALLPAPER("Jonli fon / Ekran bezagi"),
    AUDIO_PLAYER("Musiqa / Audio pleyer"),
    VIDEO_PLAYER("Video / Media pleyer"),
    CALCULATOR("Kalkulyator / Hisob-kitob"),
    INSTALLER("O'rnatuvchi (Installer / SFX)"),
    GRAPHICS_EDITOR("Grafik / Rasm dasturi"),
    GAME_OR_3D("O'yin / 3D DirectX ilova"),
    NETWORK_OR_BROWSER("Tarmoq / Veb ilova"),
    DOTNET_APP(".NET Windows ilova"),
    CONSOLE_TOOL("Konsol / Terminal vositasi"),
    WINDOWS_UTILITY("Windows GUI ilova")
}

data class ExeAppProfile(
    val category: ExeAppCategory,
    val summaryUz: String,
    val evidenceSignals: List<String>,
    val runtimeNotesUz: String?
)

data class ExeExecutionResult(
    val fileName: String,
    val is64Bit: Boolean,
    val isValidExecutable: Boolean,
    val isConsoleSubsystem: Boolean,
    val peAnalysis: PeAnalysisResult,
    val resources: PeResourceBundle,
    val appProfile: ExeAppProfile,
    val consoleOutput: List<String>,
    val guiAlerts: List<Win32GuiAlert>,
    val guiControls: List<Win32Control>,
    val importedApis: List<String>,
    val executedInstructionCount: Int,
    val exitCode: Int?,
    val stoppedReason: String, // COMPLETED, CLR_MANAGED, UNSUPPORTED_OPCODE, INSTRUCTION_LIMIT, INVALID_PE
    val unhandledOpcodeHex: String?,
    val runtimeStatus: String
)

private class VirtualMemorySpace {
    private val pages = HashMap<Long, ByteArray>()

    fun writeBytes(addr: Long, data: ByteArray, offset: Int = 0, length: Int = data.size) {
        for (i in 0 until length) {
            if (offset + i >= data.size) break
            writeU8(addr + i, data[offset + i].toInt() and 0xFF)
        }
    }

    fun writeU8(addr: Long, value: Int) {
        val pageAddr = addr and -4096L
        val pageOffset = (addr and 4095L).toInt()
        val page = pages.getOrPut(pageAddr) { ByteArray(4096) }
        page[pageOffset] = (value and 0xFF).toByte()
    }

    fun writeU16(addr: Long, value: Int) {
        writeU8(addr, value and 0xFF)
        writeU8(addr + 1, (value ushr 8) and 0xFF)
    }

    fun writeU32(addr: Long, value: Int) {
        writeU8(addr, value and 0xFF)
        writeU8(addr + 1, (value ushr 8) and 0xFF)
        writeU8(addr + 2, (value ushr 16) and 0xFF)
        writeU8(addr + 3, (value ushr 24) and 0xFF)
    }

    fun writeU64(addr: Long, value: Long) {
        writeU32(addr, (value and 0xFFFFFFFFL).toInt())
        writeU32(addr + 4, ((value ushr 32) and 0xFFFFFFFFL).toInt())
    }

    fun readU8(addr: Long): Int {
        val page = pages[addr and -4096L] ?: return 0
        return page[(addr and 4095L).toInt()].toInt() and 0xFF
    }

    fun readS8(addr: Long): Int = readU8(addr).toByte().toInt()

    fun readU16(addr: Long): Int = readU8(addr) or (readU8(addr + 1) shl 8)

    fun readS16(addr: Long): Int = readU16(addr).toShort().toInt()

    fun readU32(addr: Long): Int {
        return readU8(addr) or
            (readU8(addr + 1) shl 8) or
            (readU8(addr + 2) shl 16) or
            (readU8(addr + 3) shl 24)
    }

    fun readU64(addr: Long): Long {
        val lo = readU32(addr).toLong() and 0xFFFFFFFFL
        val hi = readU32(addr + 4).toLong() and 0xFFFFFFFFL
        return lo or (hi shl 32)
    }

    fun readAscii(addr: Long, maxLen: Int = 512): String {
        if (addr == 0L) return ""
        val out = ByteArrayOutputStream()
        for (i in 0 until maxLen) {
            val b = readU8(addr + i)
            if (b == 0) break
            out.write(b)
        }
        return out.toByteArray().toString(Charsets.UTF_8)
    }

    fun readUtf16Le(addr: Long, maxChars: Int = 256): String {
        if (addr == 0L) return ""
        val out = ByteArrayOutputStream()
        for (i in 0 until maxChars) {
            val lo = readU8(addr + i * 2)
            val hi = readU8(addr + i * 2 + 1)
            if (lo == 0 && hi == 0) break
            out.write(lo)
            out.write(hi)
        }
        return out.toByteArray().toString(Charsets.UTF_16LE)
    }

    fun writeAscii(addr: Long, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        writeBytes(addr, bytes)
        writeU8(addr + bytes.size, 0)
    }

    fun writeUtf16Le(addr: Long, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_16LE)
        writeBytes(addr, bytes)
        writeU16(addr + bytes.size, 0)
    }
}

object Win32ExeRunner {

    private const val THUNK_BASE = 0x7FFE0000L
    private const val STACK_TOP = 0x001F8000L
    private const val RETURN_SENTINEL = 0x7FFF0000L
    private const val HEAP_BASE = 0x00800000L
    private const val TEB_BASE = 0x7FFDF000L
    private const val PEB_BASE = 0x7FFDE000L

    fun runExecutable(fileName: String, bytes: ByteArray): ExeExecutionResult {
        val peAnalysis = PeParser.parse(fileName, bytes, bytes.size.toLong())
        val resources = PeResourceParser.parseResources(bytes)

        if (!peAnalysis.isValidPe || bytes.size < 64) {
            val invalidProfile = ExeAppProfile(
                category = ExeAppCategory.WINDOWS_UTILITY,
                summaryUz = peAnalysis.errorReason ?: "Bu fayl haqiqiy Windows PE (.EXE) formatida emas.",
                evidenceSignals = emptyList(),
                runtimeNotesUz = peAnalysis.errorReason
            )
            return ExeExecutionResult(
                fileName = fileName,
                is64Bit = false,
                isValidExecutable = false,
                isConsoleSubsystem = false,
                peAnalysis = peAnalysis,
                resources = resources,
                appProfile = invalidProfile,
                consoleOutput = emptyList(),
                guiAlerts = emptyList(),
                guiControls = emptyList(),
                importedApis = emptyList(),
                executedInstructionCount = 0,
                exitCode = -1,
                stoppedReason = "INVALID_PE",
                unhandledOpcodeHex = null,
                runtimeStatus = peAnalysis.errorReason ?: "Yaroqsiz PE fayl"
            )
        }

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val peOffset = buf.getInt(0x3C)
        val coff = peOffset + 4
        val machine = buf.getShort(coff).toInt() and 0xFFFF
        val numSections = buf.getShort(coff + 2).toInt() and 0xFFFF
        val sizeOfOpt = buf.getShort(coff + 16).toInt() and 0xFFFF
        val opt = coff + 20

        val magic = if (opt + 2 <= bytes.size) buf.getShort(opt).toInt() and 0xFFFF else 0x10B
        val is64 = (magic == 0x020B || machine == 0x8664)
        val entryRva = if (opt + 20 <= bytes.size) buf.getInt(opt + 16).toLong() and 0xFFFFFFFFL else 0x1000L
        val imageBase = if (is64 && opt + 32 <= bytes.size) {
            buf.getLong(opt + 24)
        } else if (opt + 32 <= bytes.size) {
            buf.getInt(opt + 28).toLong() and 0xFFFFFFFFL
        } else {
            if (is64) 0x140000000L else 0x00400000L
        }

        val subsystem = if (opt + 70 <= bytes.size) buf.getShort(opt + 68).toInt() and 0xFFFF else 2
        val isConsoleSubsystem = subsystem == 3
        val sizeOfHeaders = if (opt + 64 <= bytes.size) buf.getInt(opt + 60).coerceIn(0, bytes.size) else 512
        val importDirOffset = opt + (if (is64) 120 else 104)
        val importRva = if (importDirOffset + 8 <= bytes.size) buf.getInt(importDirOffset).toLong() and 0xFFFFFFFFL else 0L

        val mem = VirtualMemorySpace()
        // Populate basic TEB & PEB so MSVC/MinGW CRT FS:[0]/FS:[0x18]/FS:[0x30] and GS:[0x30]/GS:[0x60] reads work
        mem.writeU32(TEB_BASE, -1) // SEH chain end
        mem.writeU32(TEB_BASE + 0x18, TEB_BASE.toInt())
        mem.writeU32(TEB_BASE + 0x30, PEB_BASE.toInt())
        mem.writeU64(TEB_BASE + 0x30, TEB_BASE)
        mem.writeU64(TEB_BASE + 0x60, PEB_BASE)
        mem.writeU64(PEB_BASE + 0x10, imageBase)

        mem.writeBytes(imageBase, bytes, 0, sizeOfHeaders)

        val secTable = opt + sizeOfOpt
        for (i in 0 until numSections.coerceAtMost(64)) {
            val off = secTable + i * 40
            if (off + 40 > bytes.size) break
            val virtAddr = buf.getInt(off + 12).toLong() and 0xFFFFFFFFL
            val rawSize = buf.getInt(off + 16).coerceAtLeast(0)
            val rawPtr = buf.getInt(off + 20).coerceAtLeast(0)
            if (rawPtr < bytes.size && rawSize > 0) {
                val copyLen = rawSize.coerceAtMost(bytes.size - rawPtr)
                mem.writeBytes(imageBase + virtAddr, bytes, rawPtr, copyLen)
            }
        }

        val thunkToApi = HashMap<Long, String>()
        val importedApis = mutableListOf<String>()
        val importedDlls = LinkedHashSet<String>()
        if (importRva != 0L) {
            var descAddr = imageBase + importRva
            var apiIdx = 1
            for (d in 0 until 96) {
                val origFirstThunk = mem.readU32(descAddr).toLong() and 0xFFFFFFFFL
                val nameRva = mem.readU32(descAddr + 12).toLong() and 0xFFFFFFFFL
                val firstThunk = mem.readU32(descAddr + 16).toLong() and 0xFFFFFFFFL
                if (origFirstThunk == 0L && nameRva == 0L && firstThunk == 0L) break

                val dllName = mem.readAscii(imageBase + nameRva)
                if (dllName.isNotBlank()) importedDlls.add(dllName)
                val lookupBase = imageBase + (if (origFirstThunk != 0L) origFirstThunk else firstThunk)
                val iatBase = imageBase + firstThunk
                val step = if (is64) 8L else 4L

                for (t in 0 until 512) {
                    val entryVal = if (is64) mem.readU64(lookupBase + t * step) else (mem.readU32(lookupBase + t * step).toLong() and 0xFFFFFFFFL)
                    if (entryVal == 0L) break
                    val isOrdinal = if (is64) (entryVal and Long.MIN_VALUE) != 0L else (entryVal and 0x80000000L) != 0L
                    val fnName = if (isOrdinal) {
                        "#${entryVal and 0xFFFFL}"
                    } else {
                        val hintNameAddr = imageBase + (entryVal and 0x7FFFFFFFL)
                        mem.readAscii(hintNameAddr + 2)
                    }
                    val fullApi = "$dllName!$fnName"
                    val thunkAddr = THUNK_BASE + (apiIdx * 4L)
                    thunkToApi[thunkAddr] = fullApi
                    importedApis.add(fullApi)
                    if (is64) {
                        mem.writeU64(iatBase + t * 8L, thunkAddr)
                    } else {
                        mem.writeU32(iatBase + t * 4L, thunkAddr.toInt())
                    }
                    apiIdx++
                }
                descAddr += 20L
            }
        }

        val stoppedReason: String
        val unhandledOpcodeHex: String?
        val executedCount: Int
        val exitCode: Int?
        val consoleLines: List<String>
        val guiAlerts: List<Win32GuiAlert>
        val guiControls: List<Win32Control>
        val runtimeStatus: String

        if (resources.isDotNet) {
            stoppedReason = "CLR_MANAGED"
            unhandledOpcodeHex = null
            executedCount = 0
            exitCode = null
            consoleLines = emptyList()
            guiAlerts = emptyList()
            guiControls = emptyList()
            runtimeStatus = ".NET CLR tahlil qilindi"
        } else {
            val emu = X86CpuEmulator(mem, is64, thunkToApi, fileName, imageBase)
            emu.run(entryIp = imageBase + entryRva, maxInstructions = 200_000)
            stoppedReason = emu.stoppedReason
            unhandledOpcodeHex = emu.unhandledOpcodeHex
            executedCount = emu.executedCount
            exitCode = emu.exitCode
            consoleLines = emu.consoleLines
            guiAlerts = emu.guiAlerts
            guiControls = emu.guiControls
            runtimeStatus = emu.statusMessage
        }

        val mergedDlls = (importedDlls + peAnalysis.detectedDlls).distinct()
        val appProfile = classifyExeApp(
            fileName = fileName,
            is64Bit = is64,
            isConsole = isConsoleSubsystem,
            peAnalysis = peAnalysis,
            resources = resources,
            importedDlls = mergedDlls,
            importedApis = importedApis,
            stoppedReason = stoppedReason,
            unhandledOpcodeHex = unhandledOpcodeHex,
            executedInstructions = executedCount,
            hasEmulatedGui = guiAlerts.isNotEmpty() || guiControls.isNotEmpty()
        )

        return ExeExecutionResult(
            fileName = fileName,
            is64Bit = is64,
            isValidExecutable = true,
            isConsoleSubsystem = isConsoleSubsystem,
            peAnalysis = peAnalysis.copy(detectedDlls = mergedDlls),
            resources = resources,
            appProfile = appProfile,
            consoleOutput = consoleLines,
            guiAlerts = guiAlerts,
            guiControls = guiControls,
            importedApis = importedApis,
            executedInstructionCount = executedCount,
            exitCode = exitCode,
            stoppedReason = stoppedReason,
            unhandledOpcodeHex = unhandledOpcodeHex,
            runtimeStatus = runtimeStatus
        )
    }

    private fun classifyExeApp(
        fileName: String,
        is64Bit: Boolean,
        isConsole: Boolean,
        peAnalysis: PeAnalysisResult,
        resources: PeResourceBundle,
        importedDlls: List<String>,
        importedApis: List<String>,
        stoppedReason: String,
        unhandledOpcodeHex: String?,
        executedInstructions: Int,
        hasEmulatedGui: Boolean
    ): ExeAppProfile {
        val ver = resources.versionInfo
        val allText = buildString {
            append(fileName).append(' ')
            append(ver.productName.orEmpty()).append(' ')
            append(ver.fileDescription.orEmpty()).append(' ')
            append(ver.originalFilename.orEmpty()).append(' ')
            append(ver.comments.orEmpty()).append(' ')
            append(resources.manifestDescription.orEmpty()).append(' ')
            append(resources.stringTable.joinToString(" ")).append(' ')
            append(resources.dialogs.joinToString(" ") { it.title + " " + it.controlTexts.joinToString(" ") }).append(' ')
            append(peAnalysis.extractedStrings.take(80).joinToString(" "))
        }.lowercase()

        val dllSet = importedDlls.map { it.lowercase() }
        val apiJoined = importedApis.joinToString(" ").lowercase()

        val hasAudioApi = dllSet.any { it.contains("winmm") || it.contains("dsound") || it.contains("bass") || it.contains("fmod") || it.contains("openal") } ||
            apiJoined.contains("mcisend") || apiJoined.contains("waveout") || apiJoined.contains("playsound") || resources.embeddedAudio.isNotEmpty()
        val hasVideoApi = dllSet.any { it.contains("wmvcore") || it.contains("mfplat") || it.contains("avicap") || it.contains("msvfw32") || it.contains("quartz") || it.contains("libvlc") }
        val has3dApi = dllSet.any { it.contains("d3d") || it.contains("opengl") || it.contains("dxgi") || it.contains("xinput") || it.contains("sdl") }
        val hasNetApi = dllSet.any { it.contains("wininet") || it.contains("winhttp") || it.contains("ws2_32") || it.contains("urlmon") }
        val hasWallpaperSignal = allText.contains("jonlifon") || allText.contains("jonli fon") ||
            allText.contains("wallpaper") || allText.contains("dreamscene") || allText.contains("screensaver") ||
            allText.contains("workerw") || allText.contains("progman") || apiJoined.contains("systemparametersinfo") ||
            fileName.endsWith(".scr", ignoreCase = true)
        val hasInstallerSignal = resources.detectedFramework?.contains("O'rnatuvchi", ignoreCase = true) == true ||
            resources.detectedFramework?.contains("SFX", ignoreCase = true) == true ||
            allText.contains("setup") || allText.contains("installer") || allText.contains("wizard")
        val hasCalcSignal = allText.contains("calc") || allText.contains("kalkulyator") ||
            (allText.contains("sqrt") && allText.contains("memory"))
        val hasAudioKeyword = allText.contains("music") || allText.contains("musiqa") || allText.contains("mp3") ||
            allText.contains("audio") || allText.contains("player") || allText.contains("pleyer")
        val hasVideoKeyword = allText.contains("video") || allText.contains("movie") || allText.contains("vlc") || allText.contains("mp4")

        val category = when {
            hasWallpaperSignal -> ExeAppCategory.LIVE_WALLPAPER
            hasInstallerSignal -> ExeAppCategory.INSTALLER
            hasCalcSignal -> ExeAppCategory.CALCULATOR
            hasAudioApi || hasAudioKeyword -> ExeAppCategory.AUDIO_PLAYER
            hasVideoApi || hasVideoKeyword -> ExeAppCategory.VIDEO_PLAYER
            has3dApi -> ExeAppCategory.GAME_OR_3D
            resources.embeddedImages.size >= 2 || dllSet.any { it.contains("gdiplus") || it.contains("d2d1") } -> ExeAppCategory.GRAPHICS_EDITOR
            hasNetApi -> ExeAppCategory.NETWORK_OR_BROWSER
            resources.isDotNet -> ExeAppCategory.DOTNET_APP
            isConsole -> ExeAppCategory.CONSOLE_TOOL
            else -> ExeAppCategory.WINDOWS_UTILITY
        }

        val evidence = buildList {
            add(if (is64Bit) "64-bit (PE32+)" else "32-bit (PE32)")
            resources.detectedFramework?.let { add(it) }
            if (dllSet.isNotEmpty()) {
                add("DLL: ${importedDlls.take(4).joinToString(", ")}")
            }
            if (resources.dialogs.isNotEmpty()) add("${resources.dialogs.size} ta Dialog")
            if (resources.embeddedImages.isNotEmpty()) add("${resources.embeddedImages.size} ta Rasm/Fon")
            if (resources.embeddedAudio.isNotEmpty()) add("${resources.embeddedAudio.size} ta Audio")
            if (resources.stringTable.isNotEmpty()) add("${resources.stringTable.size} ta UI matn")
        }

        val displayName = ver.productName?.takeIf { it.isNotBlank() }
            ?: ver.fileDescription?.takeIf { it.isNotBlank() }
            ?: fileName.substringBeforeLast('.')

        val summaryUz = buildString {
            append("$displayName — ${category.titleUz.lowercase()}. ")
            if (importedDlls.isNotEmpty()) {
                append("Fayl ${importedDlls.take(4).joinToString(", ")} kutubxonalaridan foydalanadi")
                if (importedApis.isNotEmpty()) append(" (${importedApis.size} ta Win32 API)")
                append(". ")
            }
            when {
                resources.embeddedImages.isNotEmpty() || resources.embeddedAudio.isNotEmpty() ->
                    append("Ichidan ${resources.embeddedImages.size} ta rasm va ${resources.embeddedAudio.size} ta audio resurs o'qib olindi.")
                resources.dialogs.isNotEmpty() ->
                    append("Ichidan ${resources.dialogs.size} ta haqiqiy Windows dialog oynasi topildi.")
                resources.stringTable.isNotEmpty() ->
                    append("Resurs jadvalidan ${resources.stringTable.size} ta ilova matni ajratib olindi.")
                else ->
                    append("PE bo'limlari (${peAnalysis.sections.joinToString(", ") { it.name }}) va eksport/import tuzilmasi o'qildi.")
            }
        }

        val runtimeNotes = when {
            hasEmulatedGui -> null
            stoppedReason == "CLR_MANAGED" ->
                "Bu .NET (C#/VB.NET) ilovasi bo'lib, kodi MSIL baytkod shaklida saqlangan; WinDesk uning .NET resurslari va interfeys ma'lumotlarini o'qidi."
            stoppedReason == "UNSUPPORTED_OPCODE" ->
                "Protsessor emulyatori $executedInstructions ta buyruqni bajargandan so'ng tashqi Win32/FPU/SSE buyrug'ida ($unhandledOpcodeHex) to'xtadi. Haqiqiy Windows tizim kutubxonalari (DWM/COM/DirectX) Androidda mavjud bo'lmagani uchun ilovaning PE resurslari, dialoglari va mediani ko'rish mumkin."
            stoppedReason == "INSTRUCTION_LIMIT" ->
                "Dastur $executedInstructions ta x86/x64 buyruq davomida xabar siklida ishladi."
            else -> null
        }

        return ExeAppProfile(
            category = category,
            summaryUz = summaryUz,
            evidenceSignals = evidence,
            runtimeNotesUz = runtimeNotes
        )
    }

    private class X86CpuEmulator(
        private val mem: VirtualMemorySpace,
        private val is64: Boolean,
        private val thunkToApi: Map<Long, String>,
        private val exeName: String,
        private val imageBase: Long
    ) {
        val regs = LongArray(16)
        var rip: Long = 0L
        var zf = false
        var cf = false
        var sf = false
        var of = false
        var heapCursor = HEAP_BASE
        var executedCount = 0
        var exitCode: Int? = null
        var terminated = false
        var stoppedReason = "COMPLETED"
        var unhandledOpcodeHex: String? = null
        var statusMessage = "Tayyor"

        private var getMessageCallCount = 0

        val consoleLines = mutableListOf<String>()
        val guiAlerts = mutableListOf<Win32GuiAlert>()
        val guiControls = mutableListOf<Win32Control>()
        private val consoleLineBuffer = StringBuilder()

        fun run(entryIp: Long, maxInstructions: Int) {
            rip = entryIp
            regs[4] = STACK_TOP
            push(RETURN_SENTINEL)

            while (!terminated && executedCount < maxInstructions) {
                if (rip == RETURN_SENTINEL) {
                    terminated = true
                    stoppedReason = "COMPLETED"
                    if (exitCode == null) exitCode = (regs[0] and 0xFFFFFFFFL).toInt()
                    statusMessage = "Tayyor"
                    break
                }
                if (rip >= THUNK_BASE && rip < THUNK_BASE + 0x10000L) {
                    val api = thunkToApi[rip]
                    if (api != null) {
                        handleWin32Api(api)
                        if (!terminated) {
                            rip = pop()
                        }
                        continue
                    } else {
                        stoppedReason = "COMPLETED"
                        break
                    }
                }
                stepInstruction()
                executedCount++
            }
            if (consoleLineBuffer.isNotEmpty()) {
                consoleLines.add(consoleLineBuffer.toString())
                consoleLineBuffer.clear()
            }
            if (!terminated && executedCount >= maxInstructions) {
                stoppedReason = "INSTRUCTION_LIMIT"
                statusMessage = "Chegara ($maxInstructions buyruq)"
            }
        }

        private fun mask(v: Long, size64: Boolean): Long = if (size64) v else (v and 0xFFFFFFFFL)

        private fun push(v: Long) {
            val step = if (is64) 8L else 4L
            regs[4] -= step
            if (is64) mem.writeU64(regs[4], v) else mem.writeU32(regs[4], v.toInt())
        }

        private fun pop(): Long {
            val v = if (is64) mem.readU64(regs[4]) else (mem.readU32(regs[4]).toLong() and 0xFFFFFFFFL)
            regs[4] += if (is64) 8L else 4L
            return v
        }

        private fun fetchU8(): Int = mem.readU8(rip++)
        private fun fetchS8(): Int = fetchU8().toByte().toInt()
        private fun fetchU16(): Int {
            val v = mem.readU16(rip)
            rip += 2
            return v
        }
        private fun fetchU32(): Int {
            val v = mem.readU32(rip)
            rip += 4
            return v
        }
        private fun fetchU64(): Long {
            val v = mem.readU64(rip)
            rip += 8
            return v
        }

        private data class ModRmResult(val reg: Int, val rmIsReg: Boolean, val rmReg: Int, val memAddr: Long)

        private fun decodeModRm(rexR: Int, rexX: Int, rexB: Int, segBase: Long = 0L): ModRmResult {
            val modrm = fetchU8()
            val mod = (modrm ushr 6) and 3
            val reg = ((modrm ushr 3) and 7) or (rexR shl 3)
            val rmLow = modrm and 7
            val rm = rmLow or (rexB shl 3)

            if (mod == 3) {
                return ModRmResult(reg, true, rm, 0L)
            }

            var addr: Long
            if (rmLow == 4) {
                val sib = fetchU8()
                val scale = 1L shl ((sib ushr 6) and 3)
                val index = ((sib ushr 3) and 7) or (rexX shl 3)
                val baseLow = sib and 7
                val base = baseLow or (rexB shl 3)
                addr = if (baseLow == 5 && mod == 0) {
                    fetchU32().toLong()
                } else {
                    regs[base]
                }
                if (index != 4) {
                    addr += regs[index] * scale
                }
            } else if (mod == 0 && rmLow == 5) {
                val disp = fetchU32().toLong()
                addr = if (is64) rip + disp else (disp and 0xFFFFFFFFL)
            } else {
                addr = regs[rm]
            }

            if (mod == 1) addr += fetchS8().toLong()
            else if (mod == 2) addr += fetchU32().toLong()

            return ModRmResult(reg, false, rm, addr + segBase)
        }

        private fun readRm(m: ModRmResult, op64: Boolean): Long {
            return if (m.rmIsReg) mask(regs[m.rmReg], op64)
            else if (op64) mem.readU64(m.memAddr)
            else (mem.readU32(m.memAddr).toLong() and 0xFFFFFFFFL)
        }

        private fun readRm8(m: ModRmResult): Int {
            return if (m.rmIsReg) (regs[m.rmReg] and 0xFFL).toInt() else mem.readU8(m.memAddr)
        }

        private fun readRm16(m: ModRmResult): Int {
            return if (m.rmIsReg) (regs[m.rmReg] and 0xFFFFL).toInt() else mem.readU16(m.memAddr)
        }

        private fun writeRm(m: ModRmResult, v: Long, op64: Boolean) {
            if (m.rmIsReg) regs[m.rmReg] = mask(v, op64)
            else if (op64) mem.writeU64(m.memAddr, v)
            else mem.writeU32(m.memAddr, v.toInt())
        }

        private fun writeRm8(m: ModRmResult, v: Int) {
            val b = v and 0xFF
            if (m.rmIsReg) regs[m.rmReg] = (regs[m.rmReg] and -256L) or b.toLong()
            else mem.writeU8(m.memAddr, b)
        }

        private fun updateFlagsSub(a: Long, b: Long, res: Long, op64: Boolean) {
            val masked = mask(res, op64)
            zf = masked == 0L
            sf = if (op64) res < 0L else (res.toInt() < 0)
            cf = if (op64) a.toULong() < b.toULong() else (a and 0xFFFFFFFFL) < (b and 0xFFFFFFFFL)
            of = ((a xor b) and (a xor res)) < 0L
        }

        private fun updateFlagsSub8(a: Int, b: Int, res: Int) {
            val m = res and 0xFF
            zf = m == 0
            sf = (m and 0x80) != 0
            cf = (a and 0xFF) < (b and 0xFF)
            of = (((a xor b) and (a xor res)) and 0x80) != 0
        }

        private fun updateFlagsLogic(res: Long, op64: Boolean) {
            val masked = mask(res, op64)
            zf = masked == 0L
            sf = if (op64) res < 0L else (res.toInt() < 0)
            cf = false
            of = false
        }

        private fun updateFlagsLogic8(res: Int) {
            val m = res and 0xFF
            zf = m == 0
            sf = (m and 0x80) != 0
            cf = false
            of = false
        }

        private fun stepInstruction() {
            var rexW = false
            var rexR = 0
            var rexX = 0
            var rexB = 0
            var repPrefix = false
            var operand16 = false
            var segBase = 0L

            var opcode = fetchU8()
            while (opcode in listOf(0x66, 0x67, 0xF0, 0xF2, 0xF3, 0x2E, 0x3E, 0x26, 0x36, 0x64, 0x65)) {
                when (opcode) {
                    0x66 -> operand16 = true
                    0xF2, 0xF3 -> repPrefix = true
                    0x64 -> segBase = TEB_BASE
                    0x65 -> segBase = if (is64) TEB_BASE else 0L
                }
                opcode = fetchU8()
            }

            if (is64 && opcode in 0x40..0x4F) {
                rexW = (opcode and 0x08) != 0
                rexR = if ((opcode and 0x04) != 0) 1 else 0
                rexX = if ((opcode and 0x02) != 0) 1 else 0
                rexB = if ((opcode and 0x01) != 0) 1 else 0
                opcode = fetchU8()
            }
            val op64 = is64 && rexW

            when (opcode) {
                0x90 -> {} // NOP
                in 0x91..0x97 -> { // XCHG EAX/RAX, reg
                    val r = (opcode - 0x90) or (rexB shl 3)
                    val tmp = regs[0]
                    regs[0] = mask(regs[r], op64)
                    regs[r] = mask(tmp, op64)
                }
                0x98 -> { // CWDE / CDQE
                    regs[0] = if (op64) regs[0].toInt().toLong() else (regs[0].toShort().toInt().toLong() and 0xFFFFFFFFL)
                }
                0x99 -> { // CDQ / CQO
                    if (op64) regs[2] = if (regs[0] < 0L) -1L else 0L
                    else regs[2] = if (regs[0].toInt() < 0) 0xFFFFFFFFL else 0L
                }
                0x9C -> push(0x202L) // PUSHF
                0x9D -> pop() // POPF
                0xCC -> {
                    terminated = true
                    stoppedReason = "COMPLETED"
                    statusMessage = "Tayyor"
                }
                0xC3 -> rip = pop()
                0xC2 -> {
                    val imm = fetchU16()
                    val ret = pop()
                    regs[4] += imm.toLong()
                    rip = ret
                }
                0xC9 -> { // LEAVE
                    regs[4] = regs[5]
                    regs[5] = pop()
                }
                0x60 -> { // PUSHAD (32-bit)
                    if (!is64) {
                        val esp = regs[4]
                        push(regs[0]); push(regs[1]); push(regs[2]); push(regs[3])
                        push(esp); push(regs[5]); push(regs[6]); push(regs[7])
                    }
                }
                0x61 -> { // POPAD (32-bit)
                    if (!is64) {
                        regs[7] = pop(); regs[6] = pop(); regs[5] = pop(); pop()
                        regs[3] = pop(); regs[2] = pop(); regs[1] = pop(); regs[0] = pop()
                    }
                }
                in 0x50..0x57 -> push(regs[(opcode - 0x50) or (rexB shl 3)])
                in 0x58..0x5F -> regs[(opcode - 0x58) or (rexB shl 3)] = pop()
                0x68 -> push(fetchU32().toLong())
                0x6A -> push(fetchS8().toLong())
                in 0xB0..0xB7 -> {
                    val r = (opcode - 0xB0) or (rexB shl 3)
                    regs[r] = (regs[r] and -256L) or (fetchU8().toLong() and 0xFFL)
                }
                in 0xB8..0xBF -> {
                    val r = (opcode - 0xB8) or (rexB shl 3)
                    regs[r] = if (op64) fetchU64() else if (operand16) (regs[r] and -65536L) or (fetchU16().toLong() and 0xFFFFL) else (fetchU32().toLong() and 0xFFFFFFFFL)
                }
                0x86 -> { // XCHG r/m8, r8
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    val a = readRm8(m)
                    val b = (regs[m.reg] and 0xFFL).toInt()
                    writeRm8(m, b)
                    regs[m.reg] = (regs[m.reg] and -256L) or a.toLong()
                }
                0x87 -> { // XCHG r/m, r
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    val a = readRm(m, op64)
                    val b = mask(regs[m.reg], op64)
                    writeRm(m, b, op64)
                    regs[m.reg] = a
                }
                0x88 -> {
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    writeRm8(m, regs[m.reg].toInt())
                }
                0x89 -> {
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    if (operand16 && !m.rmIsReg) mem.writeU16(m.memAddr, regs[m.reg].toInt())
                    else writeRm(m, regs[m.reg], op64)
                }
                0x8A -> {
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    regs[m.reg] = (regs[m.reg] and -256L) or readRm8(m).toLong()
                }
                0x8B -> {
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    regs[m.reg] = if (operand16) (regs[m.reg] and -65536L) or readRm16(m).toLong() else readRm(m, op64)
                }
                0xC6 -> {
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    writeRm8(m, fetchU8())
                }
                0xC7 -> {
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    if (operand16 && !m.rmIsReg) mem.writeU16(m.memAddr, fetchU16())
                    else writeRm(m, fetchU32().toLong(), op64)
                }
                0x8D -> {
                    val m = decodeModRm(rexR, rexX, rexB, 0L)
                    regs[m.reg] = mask(m.memAddr, is64)
                }
                0xA0 -> {
                    val addr = (if (is64) fetchU64() else (fetchU32().toLong() and 0xFFFFFFFFL)) + segBase
                    regs[0] = (regs[0] and -256L) or mem.readU8(addr).toLong()
                }
                0xA1 -> {
                    val addr = (if (is64) fetchU64() else (fetchU32().toLong() and 0xFFFFFFFFL)) + segBase
                    regs[0] = if (op64) mem.readU64(addr) else (mem.readU32(addr).toLong() and 0xFFFFFFFFL)
                }
                0xA2 -> {
                    val addr = (if (is64) fetchU64() else (fetchU32().toLong() and 0xFFFFFFFFL)) + segBase
                    mem.writeU8(addr, regs[0].toInt())
                }
                0xA3 -> {
                    val addr = (if (is64) fetchU64() else (fetchU32().toLong() and 0xFFFFFFFFL)) + segBase
                    if (op64) mem.writeU64(addr, regs[0]) else mem.writeU32(addr, regs[0].toInt())
                }
                // 8-bit ALU
                0x00 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val r = readRm8(m) + regs[m.reg].toInt(); writeRm8(m, r); updateFlagsLogic8(r) }
                0x02 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val r = (regs[m.reg] and 0xFFL).toInt() + readRm8(m); regs[m.reg] = (regs[m.reg] and -256L) or (r and 0xFF).toLong(); updateFlagsLogic8(r) }
                0x04 -> { val r = (regs[0] and 0xFFL).toInt() + fetchU8(); regs[0] = (regs[0] and -256L) or (r and 0xFF).toLong(); updateFlagsLogic8(r) }
                0x08 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val r = readRm8(m) or regs[m.reg].toInt(); writeRm8(m, r); updateFlagsLogic8(r) }
                0x0A -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val r = (regs[m.reg] and 0xFFL).toInt() or readRm8(m); regs[m.reg] = (regs[m.reg] and -256L) or (r and 0xFF).toLong(); updateFlagsLogic8(r) }
                0x0C -> { val r = (regs[0] and 0xFFL).toInt() or fetchU8(); regs[0] = (regs[0] and -256L) or (r and 0xFF).toLong(); updateFlagsLogic8(r) }
                0x20 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val r = readRm8(m) and regs[m.reg].toInt(); writeRm8(m, r); updateFlagsLogic8(r) }
                0x22 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val r = (regs[m.reg] and 0xFFL).toInt() and readRm8(m); regs[m.reg] = (regs[m.reg] and -256L) or (r and 0xFF).toLong(); updateFlagsLogic8(r) }
                0x24 -> { val r = (regs[0] and 0xFFL).toInt() and fetchU8(); regs[0] = (regs[0] and -256L) or (r and 0xFF).toLong(); updateFlagsLogic8(r) }
                0x28 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val a = readRm8(m); val b = (regs[m.reg] and 0xFFL).toInt(); val r = a - b; writeRm8(m, r); updateFlagsSub8(a, b, r) }
                0x2A -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val a = (regs[m.reg] and 0xFFL).toInt(); val b = readRm8(m); val r = a - b; regs[m.reg] = (regs[m.reg] and -256L) or (r and 0xFF).toLong(); updateFlagsSub8(a, b, r) }
                0x2C -> { val a = (regs[0] and 0xFFL).toInt(); val b = fetchU8(); val r = a - b; regs[0] = (regs[0] and -256L) or (r and 0xFF).toLong(); updateFlagsSub8(a, b, r) }
                0x30 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val r = readRm8(m) xor regs[m.reg].toInt(); writeRm8(m, r); updateFlagsLogic8(r) }
                0x32 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val r = (regs[m.reg] and 0xFFL).toInt() xor readRm8(m); regs[m.reg] = (regs[m.reg] and -256L) or (r and 0xFF).toLong(); updateFlagsLogic8(r) }
                0x34 -> { val r = (regs[0] and 0xFFL).toInt() xor fetchU8(); regs[0] = (regs[0] and -256L) or (r and 0xFF).toLong(); updateFlagsLogic8(r) }
                0x38 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val a = readRm8(m); val b = (regs[m.reg] and 0xFFL).toInt(); updateFlagsSub8(a, b, a - b) }
                0x3A -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val a = (regs[m.reg] and 0xFFL).toInt(); val b = readRm8(m); updateFlagsSub8(a, b, a - b) }
                0x3C -> { val a = (regs[0] and 0xFFL).toInt(); val b = fetchU8(); updateFlagsSub8(a, b, a - b) }
                0x84 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); updateFlagsLogic8(readRm8(m) and regs[m.reg].toInt()) }
                0xA8 -> updateFlagsLogic8((regs[0] and 0xFFL).toInt() and fetchU8())
                // 32/64-bit ALU & EAX/RAX imm
                0x01 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val res = readRm(m, op64) + mask(regs[m.reg], op64); writeRm(m, res, op64); updateFlagsLogic(res, op64) }
                0x03 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val res = mask(regs[m.reg], op64) + readRm(m, op64); regs[m.reg] = mask(res, op64); updateFlagsLogic(res, op64) }
                0x05 -> { val res = mask(regs[0], op64) + fetchU32().toLong(); regs[0] = mask(res, op64); updateFlagsLogic(res, op64) }
                0x09 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val res = readRm(m, op64) or mask(regs[m.reg], op64); writeRm(m, res, op64); updateFlagsLogic(res, op64) }
                0x0B -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val res = mask(regs[m.reg], op64) or readRm(m, op64); regs[m.reg] = mask(res, op64); updateFlagsLogic(res, op64) }
                0x0D -> { val res = mask(regs[0], op64) or (fetchU32().toLong() and 0xFFFFFFFFL); regs[0] = mask(res, op64); updateFlagsLogic(res, op64) }
                0x21 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val res = readRm(m, op64) and mask(regs[m.reg], op64); writeRm(m, res, op64); updateFlagsLogic(res, op64) }
                0x23 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val res = mask(regs[m.reg], op64) and readRm(m, op64); regs[m.reg] = mask(res, op64); updateFlagsLogic(res, op64) }
                0x25 -> { val res = mask(regs[0], op64) and (fetchU32().toLong() and 0xFFFFFFFFL); regs[0] = mask(res, op64); updateFlagsLogic(res, op64) }
                0x29 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val a = readRm(m, op64); val b = mask(regs[m.reg], op64); val res = a - b; writeRm(m, res, op64); updateFlagsSub(a, b, res, op64) }
                0x2B -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val a = mask(regs[m.reg], op64); val b = readRm(m, op64); val res = a - b; regs[m.reg] = mask(res, op64); updateFlagsSub(a, b, res, op64) }
                0x2D -> { val a = mask(regs[0], op64); val b = fetchU32().toLong(); val res = a - b; regs[0] = mask(res, op64); updateFlagsSub(a, b, res, op64) }
                0x31 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val res = readRm(m, op64) xor mask(regs[m.reg], op64); writeRm(m, res, op64); updateFlagsLogic(res, op64) }
                0x33 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val res = mask(regs[m.reg], op64) xor readRm(m, op64); regs[m.reg] = mask(res, op64); updateFlagsLogic(res, op64) }
                0x35 -> { val res = mask(regs[0], op64) xor (fetchU32().toLong() and 0xFFFFFFFFL); regs[0] = mask(res, op64); updateFlagsLogic(res, op64) }
                0x39 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val a = readRm(m, op64); val b = mask(regs[m.reg], op64); updateFlagsSub(a, b, a - b, op64) }
                0x3B -> { val m = decodeModRm(rexR, rexX, rexB, segBase); val a = mask(regs[m.reg], op64); val b = readRm(m, op64); updateFlagsSub(a, b, a - b, op64) }
                0x3D -> { val a = mask(regs[0], op64); val b = fetchU32().toLong(); updateFlagsSub(a, b, a - b, op64) }
                0x85 -> { val m = decodeModRm(rexR, rexX, rexB, segBase); updateFlagsLogic(readRm(m, op64) and mask(regs[m.reg], op64), op64) }
                0xA9 -> updateFlagsLogic(mask(regs[0], op64) and (fetchU32().toLong() and 0xFFFFFFFFL), op64)
                0x80, 0x82 -> {
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    val imm = fetchU8()
                    val a = readRm8(m)
                    when (m.reg and 7) {
                        0 -> { val r = a + imm; writeRm8(m, r); updateFlagsLogic8(r) }
                        1 -> { val r = a or imm; writeRm8(m, r); updateFlagsLogic8(r) }
                        4 -> { val r = a and imm; writeRm8(m, r); updateFlagsLogic8(r) }
                        5 -> { val r = a - imm; writeRm8(m, r); updateFlagsSub8(a, imm, r) }
                        6 -> { val r = a xor imm; writeRm8(m, r); updateFlagsLogic8(r) }
                        7 -> updateFlagsSub8(a, imm, a - imm)
                    }
                }
                0x81, 0x83 -> {
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    val imm = if (opcode == 0x83) fetchS8().toLong() else fetchU32().toLong()
                    val a = readRm(m, op64)
                    when (m.reg and 7) {
                        0 -> { val res = a + imm; writeRm(m, res, op64); updateFlagsLogic(res, op64) }
                        1 -> { val res = a or imm; writeRm(m, res, op64); updateFlagsLogic(res, op64) }
                        4 -> { val res = a and imm; writeRm(m, res, op64); updateFlagsLogic(res, op64) }
                        5 -> { val res = a - imm; writeRm(m, res, op64); updateFlagsSub(a, imm, res, op64) }
                        6 -> { val res = a xor imm; writeRm(m, res, op64); updateFlagsLogic(res, op64) }
                        7 -> updateFlagsSub(a, imm, a - imm, op64)
                    }
                }
                0x69, 0x6B -> { // IMUL r, r/m, imm
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    val imm = if (opcode == 0x6B) fetchS8().toLong() else fetchU32().toLong()
                    val res = readRm(m, op64) * imm
                    regs[m.reg] = mask(res, op64)
                    updateFlagsLogic(res, op64)
                }
                0xC0 -> { // Shift r/m8, imm8
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    val cnt = fetchU8() and 7
                    val a = readRm8(m)
                    val r = when (m.reg and 7) {
                        4 -> a shl cnt
                        5 -> a ushr cnt
                        7 -> a.toByte().toInt() shr cnt
                        else -> a
                    }
                    writeRm8(m, r); updateFlagsLogic8(r)
                }
                0xC1, 0xD0, 0xD1, 0xD2, 0xD3 -> {
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    val isByte = (opcode == 0xD0 || opcode == 0xD2)
                    val cnt = when (opcode) {
                        0xC1 -> fetchU8() and 31
                        0xD0, 0xD1 -> 1
                        else -> (regs[1] and 31L).toInt()
                    }
                    if (isByte) {
                        val a = readRm8(m)
                        val r = when (m.reg and 7) {
                            4 -> a shl cnt
                            5 -> a ushr cnt
                            7 -> a.toByte().toInt() shr cnt
                            else -> a
                        }
                        writeRm8(m, r); updateFlagsLogic8(r)
                    } else {
                        val a = readRm(m, op64)
                        val res = when (m.reg and 7) {
                            4 -> a shl cnt
                            5 -> a ushr cnt
                            7 -> a shr cnt
                            else -> a
                        }
                        writeRm(m, res, op64); updateFlagsLogic(res, op64)
                    }
                }
                0xF6 -> {
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    val a = readRm8(m)
                    when (m.reg and 7) {
                        0, 1 -> updateFlagsLogic8(a and fetchU8())
                        2 -> writeRm8(m, a.inv())
                        3 -> { val r = -a; writeRm8(m, r); updateFlagsSub8(0, a, r) }
                        4 -> { val p = (regs[0].toInt() and 0xFF) * a; regs[0] = (regs[0] and -65536L) or (p and 0xFFFF).toLong() }
                        5 -> { val p = regs[0].toByte().toInt() * a.toByte().toInt(); regs[0] = (regs[0] and -65536L) or (p and 0xFFFF).toLong() }
                        else -> {}
                    }
                }
                0xF7 -> {
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    val a = readRm(m, op64)
                    when (m.reg and 7) {
                        0, 1 -> updateFlagsLogic(a and (fetchU32().toLong() and 0xFFFFFFFFL), op64)
                        2 -> writeRm(m, a.inv(), op64)
                        3 -> { val r = -a; writeRm(m, r, op64); updateFlagsSub(0L, a, r, op64) }
                        4, 5 -> {
                            val prod = if (op64) regs[0] * a else regs[0].toInt().toLong() * a.toInt().toLong()
                            regs[0] = mask(prod, op64)
                            regs[2] = if (op64) (prod shr 63) else ((prod shr 32) and 0xFFFFFFFFL)
                        }
                        6, 7 -> {
                            if (a != 0L) {
                                val dividend = if (op64) regs[0] else regs[0].toInt().toLong()
                                val div = if (op64) a else a.toInt().toLong()
                                regs[0] = mask(dividend / div, op64)
                                regs[2] = mask(dividend % div, op64)
                            }
                        }
                    }
                }
                0xAA -> { // STOSB
                    val count = if (repPrefix) regs[1].coerceIn(0, 65536) else 1L
                    for (i in 0 until count.toInt()) {
                        mem.writeU8(regs[7], regs[0].toInt())
                        regs[7]++
                    }
                    if (repPrefix) regs[1] = 0L
                }
                0xAB -> { // STOSD / STOSQ
                    val count = if (repPrefix) regs[1].coerceIn(0, 65536) else 1L
                    val step = if (op64) 8L else 4L
                    for (i in 0 until count.toInt()) {
                        if (op64) mem.writeU64(regs[7], regs[0]) else mem.writeU32(regs[7], regs[0].toInt())
                        regs[7] += step
                    }
                    if (repPrefix) regs[1] = 0L
                }
                0xA4 -> { // MOVSB
                    val count = if (repPrefix) regs[1].coerceIn(0, 65536) else 1L
                    for (i in 0 until count.toInt()) {
                        mem.writeU8(regs[7], mem.readU8(regs[6]))
                        regs[6]++; regs[7]++
                    }
                    if (repPrefix) regs[1] = 0L
                }
                0xA5 -> { // MOVSD / MOVSQ
                    val count = if (repPrefix) regs[1].coerceIn(0, 65536) else 1L
                    val step = if (op64) 8L else 4L
                    for (i in 0 until count.toInt()) {
                        if (op64) mem.writeU64(regs[7], mem.readU64(regs[6])) else mem.writeU32(regs[7], mem.readU32(regs[6]))
                        regs[6] += step; regs[7] += step
                    }
                    if (repPrefix) regs[1] = 0L
                }
                0xE0, 0xE1, 0xE2 -> {
                    val disp = fetchS8().toLong()
                    regs[1] = mask(regs[1] - 1, is64)
                    val take = when (opcode) {
                        0xE2 -> regs[1] != 0L
                        0xE1 -> regs[1] != 0L && zf
                        else -> regs[1] != 0L && !zf
                    }
                    if (take) rip += disp
                }
                0xE8 -> {
                    val disp = fetchU32().toLong()
                    push(rip)
                    rip += disp
                }
                0xE9 -> rip += fetchU32().toLong()
                0xEB -> rip += fetchS8().toLong()
                in 0x70..0x7F -> {
                    val disp = fetchS8().toLong()
                    if (evalCondition(opcode and 0xF)) rip += disp
                }
                0x0F -> {
                    val op2 = fetchU8()
                    when (op2) {
                        in 0x80..0x8F -> {
                            val disp = fetchU32().toLong()
                            if (evalCondition(op2 and 0xF)) rip += disp
                        }
                        in 0x90..0x9F -> {
                            val m = decodeModRm(rexR, rexX, rexB, segBase)
                            writeRm8(m, if (evalCondition(op2 and 0xF)) 1 else 0)
                        }
                        in 0x40..0x4F -> {
                            val m = decodeModRm(rexR, rexX, rexB, segBase)
                            val v = readRm(m, op64)
                            if (evalCondition(op2 and 0xF)) regs[m.reg] = v
                        }
                        0xAF -> { // IMUL r, r/m
                            val m = decodeModRm(rexR, rexX, rexB, segBase)
                            val res = mask(regs[m.reg], op64) * readRm(m, op64)
                            regs[m.reg] = mask(res, op64)
                        }
                        0xB6 -> { // MOVZX r, r/m8
                            val m = decodeModRm(rexR, rexX, rexB, segBase)
                            regs[m.reg] = readRm8(m).toLong() and 0xFFL
                        }
                        0xB7 -> { // MOVZX r, r/m16
                            val m = decodeModRm(rexR, rexX, rexB, segBase)
                            regs[m.reg] = readRm16(m).toLong() and 0xFFFFL
                        }
                        0xBE -> { // MOVSX r, r/m8
                            val m = decodeModRm(rexR, rexX, rexB, segBase)
                            regs[m.reg] = mask(readRm8(m).toByte().toLong(), op64)
                        }
                        0xBF -> { // MOVSX r, r/m16
                            val m = decodeModRm(rexR, rexX, rexB, segBase)
                            regs[m.reg] = mask(readRm16(m).toShort().toLong(), op64)
                        }
                        0x1F, 0x0B -> {} // multi-byte NOP / ignore
                        else -> {
                            terminated = true
                            stoppedReason = "UNSUPPORTED_OPCODE"
                            unhandledOpcodeHex = "0x0F ${op2.toString(16).uppercase().padStart(2, '0')}"
                            statusMessage = "Tashqi buyruqda to'xtadi ($unhandledOpcodeHex)"
                        }
                    }
                }
                0xFF -> {
                    val m = decodeModRm(rexR, rexX, rexB, segBase)
                    when (m.reg and 7) {
                        0 -> { val res = readRm(m, op64) + 1; writeRm(m, res, op64); updateFlagsLogic(res, op64) }
                        1 -> { val res = readRm(m, op64) - 1; writeRm(m, res, op64); updateFlagsLogic(res, op64) }
                        2 -> { push(rip); rip = readRm(m, is64) }
                        4 -> rip = readRm(m, is64)
                        6 -> push(readRm(m, is64))
                    }
                }
                in 0x40..0x47 -> if (!is64) { val r = opcode - 0x40; val res = mask(regs[r] + 1, false); regs[r] = res; updateFlagsLogic(res, false) }
                in 0x48..0x4F -> if (!is64) { val r = opcode - 0x48; val res = mask(regs[r] - 1, false); regs[r] = res; updateFlagsLogic(res, false) }
                else -> {
                    terminated = true
                    stoppedReason = "UNSUPPORTED_OPCODE"
                    unhandledOpcodeHex = "0x${opcode.toString(16).uppercase().padStart(2, '0')}"
                    statusMessage = "Tashqi buyruqda to'xtadi ($unhandledOpcodeHex)"
                }
            }
        }

        private fun evalCondition(cc: Int): Boolean = when (cc) {
            0x0 -> of
            0x1 -> !of
            0x2 -> cf
            0x3 -> !cf
            0x4 -> zf
            0x5 -> !zf
            0x6 -> cf || zf
            0x7 -> !cf && !zf
            0x8 -> sf
            0x9 -> !sf
            0xC -> sf != of
            0xD -> sf == of
            0xE -> zf || (sf != of)
            0xF -> !zf && (sf == of)
            else -> false
        }

        private fun getArg(index: Int): Long {
            return if (is64) {
                when (index) {
                    0 -> regs[1]
                    1 -> regs[2]
                    2 -> regs[8]
                    3 -> regs[9]
                    else -> mem.readU64(regs[4] + 8L + index * 8L)
                }
            } else {
                mem.readU32(regs[4] + 4L + index * 4L).toLong() and 0xFFFFFFFFL
            }
        }

        private fun cleanStdcallArgs(count: Int) {
            if (!is64 && count > 0) {
                val ret = pop()
                regs[4] += count * 4L
                push(ret)
            }
        }

        private fun allocHeap(size: Long, zeroInit: Boolean = false): Long {
            val sz = size.coerceIn(64L, 2 * 1024 * 1024L)
            val ptr = heapCursor
            heapCursor += ((sz + 15L) and -16L)
            if (zeroInit) {
                // VirtualMemorySpace defaults unread bytes to 0
            }
            return ptr
        }

        private fun handleWin32Api(fullApi: String) {
            val fn = fullApi.substringAfter('!')
            when (fn) {
                "GetStdHandle" -> {
                    regs[0] = 0x1001L
                    cleanStdcallArgs(1)
                }
                "AllocConsole" -> regs[0] = 1L
                "WriteConsoleA", "WriteFile" -> {
                    val bufPtr = getArg(1)
                    val len = getArg(2).toInt().coerceIn(0, 4096)
                    val bytes = ByteArray(len) { mem.readU8(bufPtr + it).toByte() }
                    appendConsoleText(bytes.toString(Charsets.UTF_8))
                    val writtenPtr = getArg(3)
                    if (writtenPtr != 0L) mem.writeU32(writtenPtr, len)
                    regs[0] = 1L
                    cleanStdcallArgs(5)
                }
                "WriteConsoleW" -> {
                    val bufPtr = getArg(1)
                    val chars = getArg(2).toInt().coerceIn(0, 2048)
                    val bytes = ByteArray(chars * 2) { mem.readU8(bufPtr + it).toByte() }
                    appendConsoleText(bytes.toString(Charsets.UTF_16LE))
                    regs[0] = 1L
                    cleanStdcallArgs(5)
                }
                "puts" -> {
                    appendConsoleText(mem.readAscii(getArg(0)) + "\n")
                    regs[0] = 0L
                }
                "printf" -> {
                    appendConsoleText(mem.readAscii(getArg(0)))
                    regs[0] = 1L
                }
                "MessageBoxA" -> {
                    val text = mem.readAscii(getArg(1))
                    val caption = mem.readAscii(getArg(2)).ifBlank { exeName }
                    guiAlerts.add(Win32GuiAlert(title = caption, message = text, isWindow = false))
                    regs[0] = 1L
                    cleanStdcallArgs(4)
                }
                "MessageBoxW" -> {
                    val text = mem.readUtf16Le(getArg(1))
                    val caption = mem.readUtf16Le(getArg(2)).ifBlank { exeName }
                    guiAlerts.add(Win32GuiAlert(title = caption, message = text, isWindow = false))
                    regs[0] = 1L
                    cleanStdcallArgs(4)
                }
                "CreateWindowExA" -> {
                    val className = mem.readAscii(getArg(1)).uppercase()
                    val text = mem.readAscii(getArg(2)).ifBlank { exeName }
                    val parent = getArg(8)
                    if (parent != 0L || className in listOf("BUTTON", "EDIT", "STATIC", "LISTBOX")) {
                        guiControls.add(Win32Control(className = className.ifBlank { "STATIC" }, text = text, controlId = guiControls.size + 100))
                    } else {
                        guiAlerts.add(Win32GuiAlert(title = text, message = text, isWindow = true))
                    }
                    regs[0] = 0x00020100L + guiControls.size
                    cleanStdcallArgs(12)
                }
                "CreateWindowExW" -> {
                    val className = mem.readUtf16Le(getArg(1)).uppercase()
                    val text = mem.readUtf16Le(getArg(2)).ifBlank { exeName }
                    val parent = getArg(8)
                    if (parent != 0L || className in listOf("BUTTON", "EDIT", "STATIC", "LISTBOX")) {
                        guiControls.add(Win32Control(className = className.ifBlank { "STATIC" }, text = text, controlId = guiControls.size + 100))
                    } else {
                        guiAlerts.add(Win32GuiAlert(title = text, message = text, isWindow = true))
                    }
                    regs[0] = 0x00020100L + guiControls.size
                    cleanStdcallArgs(12)
                }
                "RegisterClassA", "RegisterClassW", "RegisterClassExA", "RegisterClassExW" -> {
                    regs[0] = 0xC001L
                    cleanStdcallArgs(1)
                }
                "LoadIconA", "LoadIconW", "LoadCursorA", "LoadCursorW" -> {
                    regs[0] = 0x10010L
                    cleanStdcallArgs(2)
                }
                "GetStockObject" -> {
                    regs[0] = 1L
                    cleanStdcallArgs(1)
                }
                "ShowWindow" -> { regs[0] = 1L; cleanStdcallArgs(2) }
                "UpdateWindow", "DefWindowProcA", "DefWindowProcW" -> {
                    regs[0] = 0L
                    cleanStdcallArgs(if (fn == "UpdateWindow") 1 else 4)
                }
                "GetMessageA", "GetMessageW" -> {
                    getMessageCallCount++
                    regs[0] = 0L // exit message loop cleanly after creating windows
                    cleanStdcallArgs(4)
                }
                "PeekMessageA", "PeekMessageW" -> { regs[0] = 0L; cleanStdcallArgs(5) }
                "TranslateMessage", "DispatchMessageA", "DispatchMessageW" -> { regs[0] = 0L; cleanStdcallArgs(1) }
                "PostQuitMessage" -> {
                    exitCode = getArg(0).toInt()
                    terminated = true
                    stoppedReason = "COMPLETED"
                    cleanStdcallArgs(1)
                }
                "GetComputerNameA" -> {
                    val bufPtr = getArg(0)
                    mem.writeAscii(bufPtr, "WINDESK-PC")
                    val sizePtr = getArg(1)
                    if (sizePtr != 0L) mem.writeU32(sizePtr, 10)
                    regs[0] = 1L
                    cleanStdcallArgs(2)
                }
                "GetUserNameA" -> {
                    mem.writeAscii(getArg(0), "Foydalanuvchi")
                    regs[0] = 1L
                    cleanStdcallArgs(2)
                }
                "GetCommandLineA" -> {
                    val p = allocHeap(256)
                    mem.writeAscii(p, "C:\\Program Files\\$exeName")
                    regs[0] = p
                }
                "GetCommandLineW" -> {
                    val p = allocHeap(512)
                    mem.writeUtf16Le(p, "C:\\Program Files\\$exeName")
                    regs[0] = p
                }
                "GetStartupInfoA", "GetStartupInfoW" -> {
                    val ptr = getArg(0)
                    if (ptr != 0L) mem.writeU32(ptr, 68)
                    cleanStdcallArgs(1)
                }
                "GetModuleFileNameA" -> {
                    val bufPtr = getArg(1)
                    val path = "C:\\Program Files\\$exeName"
                    if (bufPtr != 0L) mem.writeAscii(bufPtr, path)
                    regs[0] = path.length.toLong()
                    cleanStdcallArgs(3)
                }
                "GetModuleFileNameW" -> {
                    val bufPtr = getArg(1)
                    val path = "C:\\Program Files\\$exeName"
                    if (bufPtr != 0L) mem.writeUtf16Le(bufPtr, path)
                    regs[0] = path.length.toLong()
                    cleanStdcallArgs(3)
                }
                "GetEnvironmentStringsA", "GetEnvironmentStringsW" -> {
                    regs[0] = allocHeap(64)
                }
                "FreeEnvironmentStringsA", "FreeEnvironmentStringsW" -> {
                    regs[0] = 1L
                    cleanStdcallArgs(1)
                }
                "GetACP" -> regs[0] = 65001L
                "GetCPInfo" -> { regs[0] = 1L; cleanStdcallArgs(2) }
                "GetSystemTime", "GetLocalTime" -> {
                    val stPtr = getArg(0)
                    val cal = Calendar.getInstance()
                    if (stPtr != 0L) {
                        mem.writeU16(stPtr, cal.get(Calendar.YEAR))
                        mem.writeU16(stPtr + 2, cal.get(Calendar.MONTH) + 1)
                        mem.writeU16(stPtr + 6, cal.get(Calendar.DAY_OF_MONTH))
                    }
                    cleanStdcallArgs(1)
                }
                "GetSystemTimeAsFileTime", "QueryPerformanceCounter" -> {
                    val p = getArg(0)
                    if (p != 0L) mem.writeU64(p, System.currentTimeMillis() * 10000L)
                    regs[0] = 1L
                    cleanStdcallArgs(1)
                }
                "GetTickCount", "GetTickCount64" -> regs[0] = System.currentTimeMillis() and 0xFFFFFFFFL
                "GetVersion" -> regs[0] = 0x000A0000L
                "GetCurrentThreadId" -> regs[0] = 1001L
                "GetCurrentProcessId" -> regs[0] = 2001L
                "GetCurrentProcess" -> regs[0] = -1L
                "GetLastError" -> regs[0] = 0L
                "SetLastError" -> cleanStdcallArgs(1)
                "IsDebuggerPresent" -> regs[0] = 0L
                "IsProcessorFeaturePresent" -> { regs[0] = 0L; cleanStdcallArgs(1) }
                "EncodePointer", "DecodePointer" -> { regs[0] = getArg(0); cleanStdcallArgs(1) }
                "SetUnhandledExceptionFilter" -> { regs[0] = 0L; cleanStdcallArgs(1) }
                "InitializeCriticalSection", "DeleteCriticalSection", "EnterCriticalSection", "LeaveCriticalSection" -> cleanStdcallArgs(1)
                "InitializeCriticalSectionAndSpinCount", "InitializeCriticalSectionEx" -> {
                    regs[0] = 1L
                    cleanStdcallArgs(if (fn.endsWith("Ex")) 3 else 2)
                }
                "TlsAlloc" -> regs[0] = 1L
                "TlsGetValue" -> { regs[0] = 0L; cleanStdcallArgs(1) }
                "TlsSetValue" -> { regs[0] = 1L; cleanStdcallArgs(2) }
                "TlsFree" -> { regs[0] = 1L; cleanStdcallArgs(1) }
                "GetModuleHandleA", "GetModuleHandleW" -> {
                    regs[0] = imageBase
                    cleanStdcallArgs(1)
                }
                "GetProcAddress" -> { regs[0] = 0L; cleanStdcallArgs(2) }
                "LoadLibraryA", "LoadLibraryW" -> { regs[0] = 0x70000000L; cleanStdcallArgs(1) }
                "VirtualAlloc", "HeapAlloc", "HeapReAlloc", "LocalAlloc", "GlobalAlloc", "malloc", "calloc" -> {
                    val size = when (fn) {
                        "VirtualAlloc" -> getArg(1)
                        "HeapAlloc", "HeapReAlloc" -> getArg(2)
                        "LocalAlloc", "GlobalAlloc" -> getArg(1)
                        else -> getArg(0)
                    }
                    regs[0] = allocHeap(size)
                    when (fn) {
                        "VirtualAlloc" -> cleanStdcallArgs(4)
                        "HeapAlloc", "HeapReAlloc" -> cleanStdcallArgs(3)
                        "LocalAlloc", "GlobalAlloc" -> cleanStdcallArgs(2)
                    }
                }
                "HeapCreate" -> { regs[0] = 0x00010000L; cleanStdcallArgs(3) }
                "HeapFree" -> { regs[0] = 1L; cleanStdcallArgs(3) }
                "LocalFree", "GlobalFree" -> { regs[0] = 0L; cleanStdcallArgs(1) }
                "GetProcessHeap" -> regs[0] = 0x00010000L
                "CoInitialize", "CoInitializeEx" -> {
                    regs[0] = 0L
                    cleanStdcallArgs(if (fn == "CoInitialize") 1 else 2)
                }
                "CoUninitialize" -> {}
                "Sleep" -> cleanStdcallArgs(1)
                "ExitProcess", "exit", "_exit", "TerminateProcess" -> {
                    exitCode = getArg(0).toInt()
                    terminated = true
                    stoppedReason = "COMPLETED"
                    statusMessage = "Tayyor"
                }
                else -> regs[0] = 0L
            }
        }

        private fun appendConsoleText(text: String) {
            text.forEach { ch ->
                if (ch == '\n') {
                    consoleLines.add(consoleLineBuffer.toString().trimEnd('\r'))
                    consoleLineBuffer.clear()
                } else if (ch != '\r') {
                    consoleLineBuffer.append(ch)
                }
            }
        }
    }
}
