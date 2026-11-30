package com.example.engine

import com.example.model.WinArch
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PeSectionInfo(
    val name: String,
    val virtualSize: Long,
    val virtualAddress: Long,
    val rawSize: Long,
    val rawPointer: Long,
    val flagsText: String
)

data class PeAnalysisResult(
    val fileName: String,
    val totalBytes: Long,
    val isValidPe: Boolean,
    val hasDosMzHeader: Boolean,
    val errorReason: String? = null,
    val peFormat: String = "Noma'lum",
    val bitness: Int = 0,
    val machineName: String = "Noma'lum",
    val subsystemName: String = "Noma'lum",
    val compileTimestamp: String = "-",
    val entryPointRva: String = "0x00000000",
    val imageBase: String = "0x00000000",
    val sizeOfImage: Long = 0L,
    val characteristics: List<String> = emptyList(),
    val sections: List<PeSectionInfo> = emptyList(),
    val detectedDlls: List<String> = emptyList(),
    val extractedStrings: List<String> = emptyList(),
    val hexPreview: String = ""
) {
    fun isCompatibleWith(arch: WinArch): Boolean {
        if (!isValidPe) return false
        return when (arch) {
            WinArch.X86 -> bitness == 32
            WinArch.X64 -> bitness == 32 || bitness == 64
        }
    }
}

object PeParser {

    fun parse(fileName: String, bytes: ByteArray, totalSize: Long = bytes.size.toLong()): PeAnalysisResult {
        val hexDump = buildHexDump(bytes, maxBytes = 512)
        if (bytes.size < 64) {
            return PeAnalysisResult(
                fileName = fileName,
                totalBytes = totalSize,
                isValidPe = false,
                hasDosMzHeader = false,
                errorReason = "Fayl hajmi PE sarlavhasi uchun juda kichik (< 64 bayt).",
                hexPreview = hexDump
            )
        }

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val mz = buf.getShort(0).toInt() and 0xFFFF
        val hasMz = mz == 0x5A4D
        if (!hasMz) {
            return PeAnalysisResult(
                fileName = fileName,
                totalBytes = totalSize,
                isValidPe = false,
                hasDosMzHeader = false,
                errorReason = "DOS 'MZ' (0x5A4D) imzosi topilmadi. Bu haqiqiy Windows PE .EXE fayli emas.",
                extractedStrings = extractReadableStrings(bytes),
                hexPreview = hexDump
            )
        }

        val peOffset = buf.getInt(0x3C)
        if (peOffset < 0 || peOffset + 24 > bytes.size) {
            return PeAnalysisResult(
                fileName = fileName,
                totalBytes = totalSize,
                isValidPe = false,
                hasDosMzHeader = true,
                errorReason = "e_lfanew PE manzili ($peOffset) fayl chegarasidan tashqarida.",
                extractedStrings = extractReadableStrings(bytes),
                hexPreview = hexDump
            )
        }

        val peSig = buf.getInt(peOffset)
        if (peSig != 0x00004550) { // "PE\0\0"
            return PeAnalysisResult(
                fileName = fileName,
                totalBytes = totalSize,
                isValidPe = false,
                hasDosMzHeader = true,
                errorReason = "PE\\0\\0 imzosi topilmadi (topilgan: 0x${peSig.toUInt().toString(16)}).",
                extractedStrings = extractReadableStrings(bytes),
                hexPreview = hexDump
            )
        }

        val coffOffset = peOffset + 4
        val machine = buf.getShort(coffOffset).toInt() and 0xFFFF
        val numSections = buf.getShort(coffOffset + 2).toInt() and 0xFFFF
        val timestampSec = buf.getInt(coffOffset + 4).toLong() and 0xFFFFFFFFL
        val sizeOfOptionalHeader = buf.getShort(coffOffset + 16).toInt() and 0xFFFF
        val characteristicsVal = buf.getShort(coffOffset + 18).toInt() and 0xFFFF

        val machineName = when (machine) {
            0x014C -> "Intel 386 (x86 32-bit)"
            0x8664 -> "AMD64 / Intel 64 (x64 64-bit)"
            0xAA64 -> "ARM64 (AArch64 64-bit)"
            0x01C4 -> "ARM Thumb-2 (32-bit)"
            else -> "0x${machine.toString(16).uppercase()}"
        }

        val charFlags = buildList {
            if ((characteristicsVal and 0x0002) != 0) add("EXECUTABLE_IMAGE")
            if ((characteristicsVal and 0x0020) != 0) add("LARGE_ADDRESS_AWARE")
            if ((characteristicsVal and 0x0100) != 0) add("32BIT_MACHINE")
            if ((characteristicsVal and 0x2000) != 0) add("DLL")
            if ((characteristicsVal and 0x1000) != 0) add("SYSTEM")
        }

        val optOffset = coffOffset + 20
        var peFormat = "PE32"
        var bitness = if (machine == 0x8664 || machine == 0xAA64) 64 else 32
        var entryPoint = 0L
        var imageBase = 0L
        var sizeOfImage = 0L
        var subsystemVal = 0

        if (sizeOfOptionalHeader >= 96 && optOffset + 96 <= bytes.size) {
            val magic = buf.getShort(optOffset).toInt() and 0xFFFF
            if (magic == 0x020B) {
                peFormat = "PE32+ (64-bit)"
                bitness = 64
                entryPoint = buf.getInt(optOffset + 16).toLong() and 0xFFFFFFFFL
                imageBase = if (optOffset + 32 <= bytes.size) buf.getLong(optOffset + 24) else 0L
                sizeOfImage = buf.getInt(optOffset + 56).toLong() and 0xFFFFFFFFL
                subsystemVal = buf.getShort(optOffset + 68).toInt() and 0xFFFF
            } else {
                peFormat = "PE32 (32-bit)"
                bitness = 32
                entryPoint = buf.getInt(optOffset + 16).toLong() and 0xFFFFFFFFL
                imageBase = buf.getInt(optOffset + 28).toLong() and 0xFFFFFFFFL
                sizeOfImage = buf.getInt(optOffset + 56).toLong() and 0xFFFFFFFFL
                subsystemVal = buf.getShort(optOffset + 68).toInt() and 0xFFFF
            }
        }

        val subsystemName = when (subsystemVal) {
            1 -> "Native (Driver / Kernel)"
            2 -> "Windows GUI (Grafik oyna)"
            3 -> "Windows CUI (Konsol / Terminal)"
            9 -> "Windows CE GUI"
            10 -> "EFI Application"
            else -> "Subsystem #$subsystemVal"
        }

        val sectionTableStart = optOffset + sizeOfOptionalHeader
        val sections = mutableListOf<PeSectionInfo>()
        for (i in 0 until numSections.coerceAtMost(64)) {
            val secOffset = sectionTableStart + i * 40
            if (secOffset + 40 > bytes.size) break
            val rawName = bytes.copyOfRange(secOffset, secOffset + 8)
            val name = rawName.takeWhile { it != 0.toByte() }.toByteArray().toString(Charsets.US_ASCII)
            val virtSize = buf.getInt(secOffset + 8).toLong() and 0xFFFFFFFFL
            val virtAddr = buf.getInt(secOffset + 12).toLong() and 0xFFFFFFFFL
            val rawSize = buf.getInt(secOffset + 16).toLong() and 0xFFFFFFFFL
            val rawPtr = buf.getInt(secOffset + 20).toLong() and 0xFFFFFFFFL
            val secChars = buf.getInt(secOffset + 36).toLong() and 0xFFFFFFFFL

            val perms = buildString {
                if ((secChars and 0x40000000L) != 0L) append("R")
                if ((secChars and 0x80000000L) != 0L) append("W")
                if ((secChars and 0x20000000L) != 0L) append("X")
                if ((secChars and 0x00000020L) != 0L) append(" [CODE]")
                if ((secChars and 0x00000040L) != 0L) append(" [IDATA]")
            }.ifBlank { "-" }

            sections.add(
                PeSectionInfo(
                    name = name.ifBlank { ".sec$i" },
                    virtualSize = virtSize,
                    virtualAddress = virtAddr,
                    rawSize = rawSize,
                    rawPointer = rawPtr,
                    flagsText = perms
                )
            )
        }

        val strings = extractReadableStrings(bytes)
        val dlls = strings.filter { s ->
            s.endsWith(".dll", ignoreCase = true) || s.endsWith(".sys", ignoreCase = true)
        }.distinct().take(32)

        val dateFormatted = if (timestampSec > 0) {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timestampSec * 1000L))
        } else {
            "Ko'rsatilmagan"
        }

        return PeAnalysisResult(
            fileName = fileName,
            totalBytes = totalSize,
            isValidPe = true,
            hasDosMzHeader = true,
            peFormat = peFormat,
            bitness = bitness,
            machineName = machineName,
            subsystemName = subsystemName,
            compileTimestamp = dateFormatted,
            entryPointRva = "0x${entryPoint.toString(16).uppercase().padStart(8, '0')}",
            imageBase = "0x${imageBase.toULong().toString(16).uppercase()}",
            sizeOfImage = sizeOfImage,
            characteristics = charFlags,
            sections = sections,
            detectedDlls = dlls,
            extractedStrings = strings.take(120),
            hexPreview = hexDump
        )
    }

    private fun extractReadableStrings(bytes: ByteArray): List<String> {
        val result = LinkedHashSet<String>()
        val sb = StringBuilder()
        val scanLimit = bytes.size.coerceAtMost(512 * 1024)
        for (i in 0 until scanLimit) {
            val c = bytes[i].toInt() and 0xFF
            if (c in 32..126) {
                sb.append(c.toChar())
            } else {
                if (sb.length >= 4) {
                    result.add(sb.toString())
                    if (result.size >= 160) break
                }
                sb.clear()
            }
        }
        if (sb.length >= 4 && result.size < 160) {
            result.add(sb.toString())
        }
        return result.toList()
    }

    private fun buildHexDump(bytes: ByteArray, maxBytes: Int): String {
        val limit = bytes.size.coerceAtMost(maxBytes)
        val sb = StringBuilder()
        var offset = 0
        while (offset < limit) {
            sb.append(offset.toString(16).uppercase().padStart(6, '0')).append("  ")
            val ascii = StringBuilder()
            for (j in 0 until 16) {
                if (offset + j < limit) {
                    val b = bytes[offset + j].toInt() and 0xFF
                    sb.append(b.toString(16).uppercase().padStart(2, '0')).append(' ')
                    ascii.append(if (b in 32..126) b.toChar() else '.')
                } else {
                    sb.append("   ")
                }
                if (j == 7) sb.append(' ')
            }
            sb.append(" |").append(ascii).append("|\n")
            offset += 16
        }
        return sb.toString()
    }
}

/**
 * Builds genuine, standard-compliant Windows MZ/PE32 (32-bit) and MZ/PE32+ (64-bit)
 * executable files for the C:\ virtual drive so PeParser inspects real binary structures.
 */
object PeBinaryBuilder {
    fun buildSampleExecutable(
        is64Bit: Boolean,
        isConsole: Boolean,
        internalDescription: String,
        dllImports: List<String> = listOf("KERNEL32.dll", "USER32.dll", "ADVAPI32.dll")
    ): ByteArray {
        val peOffset = 0x80
        val optHeaderSize = if (is64Bit) 0xF0 else 0xE0
        val numSections = 2
        val sectionTableOffset = peOffset + 4 + 20 + optHeaderSize
        val headersEnd = ((sectionTableOffset + numSections * 40 + 511) / 512) * 512

        val textRaw = ByteArray(512).apply {
            // x86/x64 RET stub + marker
            this[0] = 0x48.toByte()
            this[1] = 0x83.toByte()
            this[2] = 0xEC.toByte()
            this[3] = 0x28.toByte()
            this[4] = 0x33.toByte()
            this[5] = 0xC0.toByte()
            this[6] = 0x48.toByte()
            this[7] = 0x83.toByte()
            this[8] = 0xC4.toByte()
            this[9] = 0x28.toByte()
            this[10] = 0xC3.toByte()
        }

        val rdataOut = ByteArrayOutputStream()
        rdataOut.write("$internalDescription\u0000".toByteArray(Charsets.US_ASCII))
        rdataOut.write("WinDesk Portable Executable Subsystem\u0000".toByteArray(Charsets.US_ASCII))
        dllImports.forEach { dll ->
            rdataOut.write("$dll\u0000".toByteArray(Charsets.US_ASCII))
        }
        val rdataRawBytes = rdataOut.toByteArray()
        val rdataPaddedSize = ((rdataRawBytes.size + 511) / 512) * 512
        val rdataRaw = ByteArray(rdataPaddedSize)
        System.arraycopy(rdataRawBytes, 0, rdataRaw, 0, rdataRawBytes.size)

        val totalSize = headersEnd + textRaw.size + rdataRaw.size
        val fileBytes = ByteArray(totalSize)
        val buf = ByteBuffer.wrap(fileBytes).order(ByteOrder.LITTLE_ENDIAN)

        // DOS Header
        buf.putShort(0, 0x5A4D.toShort()) // "MZ"
        val dosMsg = "This program cannot be run in DOS mode.\r\n$".toByteArray(Charsets.US_ASCII)
        System.arraycopy(dosMsg, 0, fileBytes, 0x4E, dosMsg.size.coerceAtMost(0x80 - 0x4E))
        buf.putInt(0x3C, peOffset)

        // PE Signature
        buf.putInt(peOffset, 0x00004550) // "PE\0\0"

        // COFF Header
        val coff = peOffset + 4
        buf.putShort(coff, (if (is64Bit) 0x8664 else 0x014C).toShort())
        buf.putShort(coff + 2, numSections.toShort())
        buf.putInt(coff + 4, (System.currentTimeMillis() / 1000L).toInt())
        buf.putShort(coff + 16, optHeaderSize.toShort())
        buf.putShort(coff + 18, (if (is64Bit) 0x0022 else 0x0102).toShort())

        // Optional Header
        val opt = coff + 20
        buf.putShort(opt, (if (is64Bit) 0x020B else 0x010B).toShort())
        buf.putInt(opt + 16, 0x1000) // EntryPoint RVA
        if (is64Bit) {
            buf.putLong(opt + 24, 0x140000000L)
        } else {
            buf.putInt(opt + 28, 0x00400000)
        }
        buf.putInt(opt + 32, 0x1000) // SectionAlignment
        buf.putInt(opt + 36, 0x0200) // FileAlignment
        buf.putInt(opt + 56, 0x3000) // SizeOfImage
        buf.putInt(opt + 60, headersEnd)
        buf.putShort(opt + 68, (if (isConsole) 3 else 2).toShort())

        // Section 1: .text
        writeSectionHeader(
            buf = buf,
            offset = sectionTableOffset,
            name = ".text",
            virtualSize = textRaw.size,
            virtualAddress = 0x1000,
            rawSize = textRaw.size,
            rawPointer = headersEnd,
            characteristics = 0x60000020
        )

        // Section 2: .rdata
        writeSectionHeader(
            buf = buf,
            offset = sectionTableOffset + 40,
            name = ".rdata",
            virtualSize = rdataRawBytes.size,
            virtualAddress = 0x2000,
            rawSize = rdataRaw.size,
            rawPointer = headersEnd + textRaw.size,
            characteristics = 0x40000040
        )

        System.arraycopy(textRaw, 0, fileBytes, headersEnd, textRaw.size)
        System.arraycopy(rdataRaw, 0, fileBytes, headersEnd + textRaw.size, rdataRaw.size)
        return fileBytes
    }

    fun buildRunnableDemoExecutable(
        is64Bit: Boolean,
        windowTitle: String,
        windowBody: String,
        consoleGreeting: String
    ): ByteArray {
        val peOffset = 0x80
        val optHeaderSize = if (is64Bit) 0xF0 else 0xE0
        val numSections = 2
        val sectionTableOffset = peOffset + 4 + 20 + optHeaderSize
        val headersEnd = ((sectionTableOffset + numSections * 40 + 511) / 512) * 512
        val imageBase = if (is64Bit) 0x140000000L else 0x00400000L

        val rdataRaw = ByteArray(1024)
        val rdataBuf = ByteBuffer.wrap(rdataRaw).order(ByteOrder.LITTLE_ENDIAN)

        // RVA offsets inside .rdata (base RVA = 0x2000)
        val rvaBase = 0x2000
        val iatK32Off = 0x40
        val iatU32Off = 0x68
        val hintOff = 0x80
        val dllNameOff = 0xD0
        val consoleStrOff = 0x100
        val titleStrOff = 0x180
        val bodyStrOff = 0x1C0

        fun writeAsciiAt(off: Int, s: String): Int {
            val b = s.toByteArray(Charsets.UTF_8)
            val maxCopy = b.size.coerceAtMost(rdataRaw.size - off - 1)
            System.arraycopy(b, 0, rdataRaw, off, maxCopy)
            rdataRaw[off + maxCopy] = 0
            return maxCopy
        }

        // Write Hint/Names
        val hGetStd = hintOff
        writeAsciiAt(hGetStd + 2, "GetStdHandle")
        val hWriteConsole = hintOff + 18
        writeAsciiAt(hWriteConsole + 2, "WriteConsoleA")
        val hExitProc = hintOff + 36
        writeAsciiAt(hExitProc + 2, "ExitProcess")
        val hMsgBox = hintOff + 52
        writeAsciiAt(hMsgBox + 2, "MessageBoxA")

        // Write DLL names
        val k32NameRva = rvaBase + dllNameOff
        writeAsciiAt(dllNameOff, "KERNEL32.dll")
        val u32NameRva = rvaBase + dllNameOff + 16
        writeAsciiAt(dllNameOff + 16, "USER32.dll")

        // Write Import Descriptors
        // Descriptor 0: KERNEL32.dll
        rdataBuf.putInt(0x00, rvaBase + iatK32Off)
        rdataBuf.putInt(0x0C, k32NameRva)
        rdataBuf.putInt(0x10, rvaBase + iatK32Off)
        // Descriptor 1: USER32.dll
        rdataBuf.putInt(0x14, rvaBase + iatU32Off)
        rdataBuf.putInt(0x20, u32NameRva)
        rdataBuf.putInt(0x24, rvaBase + iatU32Off)

        // Write Lookup / IAT thunks
        val entryStep = if (is64Bit) 8 else 4
        if (is64Bit) {
            rdataBuf.putLong(iatK32Off, (rvaBase + hGetStd).toLong())
            rdataBuf.putLong(iatK32Off + 8, (rvaBase + hWriteConsole).toLong())
            rdataBuf.putLong(iatK32Off + 16, (rvaBase + hExitProc).toLong())
            rdataBuf.putLong(iatU32Off, (rvaBase + hMsgBox).toLong())
        } else {
            rdataBuf.putInt(iatK32Off, rvaBase + hGetStd)
            rdataBuf.putInt(iatK32Off + 4, rvaBase + hWriteConsole)
            rdataBuf.putInt(iatK32Off + 8, rvaBase + hExitProc)
            rdataBuf.putInt(iatU32Off, rvaBase + hMsgBox)
        }

        // Write program strings
        val consoleLen = writeAsciiAt(consoleStrOff, consoleGreeting + "\n")
        writeAsciiAt(titleStrOff, windowTitle)
        writeAsciiAt(bodyStrOff, windowBody)

        // Build .text machine code (base RVA = 0x1000)
        val textRaw = ByteArray(512)
        val code = ByteArrayOutputStream()

        fun emitInt32(v: Int) {
            code.write(v and 0xFF)
            code.write((v ushr 8) and 0xFF)
            code.write((v ushr 16) and 0xFF)
            code.write((v ushr 24) and 0xFF)
        }

        if (is64Bit) {
            // sub rsp, 0x38
            code.write(byteArrayOf(0x48, 0x83.toByte(), 0xEC.toByte(), 0x38))
            // mov ecx, -11 (STD_OUTPUT_HANDLE)
            code.write(0xB9)
            emitInt32(-11)
            // call [rip + disp32] -> GetStdHandle (RVA 0x2040)
            code.write(byteArrayOf(0xFF.toByte(), 0x15))
            emitInt32((rvaBase + iatK32Off) - (0x1000 + code.size() + 4))
            // mov rcx, rax
            code.write(byteArrayOf(0x48, 0x89.toByte(), 0xC1.toByte()))
            // lea rdx, [rip + disp32] -> consoleStr
            code.write(byteArrayOf(0x48, 0x8D.toByte(), 0x15))
            emitInt32((rvaBase + consoleStrOff) - (0x1000 + code.size() + 4))
            // mov r8d, consoleLen
            code.write(byteArrayOf(0x41, 0xB8.toByte()))
            emitInt32(consoleLen)
            // mov r9d, 0
            code.write(byteArrayOf(0x41, 0xB9.toByte()))
            emitInt32(0)
            // call [rip + disp32] -> WriteConsoleA (RVA 0x2048)
            code.write(byteArrayOf(0xFF.toByte(), 0x15))
            emitInt32((rvaBase + iatK32Off + entryStep) - (0x1000 + code.size() + 4))
            // xor ecx, ecx (hWnd = NULL)
            code.write(byteArrayOf(0x31, 0xC9.toByte()))
            // lea rdx, [rip + disp32] -> bodyStr
            code.write(byteArrayOf(0x48, 0x8D.toByte(), 0x15))
            emitInt32((rvaBase + bodyStrOff) - (0x1000 + code.size() + 4))
            // lea r8, [rip + disp32] -> titleStr
            code.write(byteArrayOf(0x4C, 0x8D.toByte(), 0x05))
            emitInt32((rvaBase + titleStrOff) - (0x1000 + code.size() + 4))
            // mov r9d, 0
            code.write(byteArrayOf(0x41, 0xB9.toByte()))
            emitInt32(0)
            // call [rip + disp32] -> MessageBoxA (RVA 0x2068)
            code.write(byteArrayOf(0xFF.toByte(), 0x15))
            emitInt32((rvaBase + iatU32Off) - (0x1000 + code.size() + 4))
            // xor ecx, ecx
            code.write(byteArrayOf(0x31, 0xC9.toByte()))
            // call [rip + disp32] -> ExitProcess (RVA 0x2050)
            code.write(byteArrayOf(0xFF.toByte(), 0x15))
            emitInt32((rvaBase + iatK32Off + entryStep * 2) - (0x1000 + code.size() + 4))
            // add rsp, 0x38; ret
            code.write(byteArrayOf(0x48, 0x83.toByte(), 0xC4.toByte(), 0x38, 0xC3.toByte()))
        } else {
            val vaBase = imageBase.toInt()
            // push -11; call [GetStdHandle]
            code.write(byteArrayOf(0x6A, 0xF5.toByte()))
            code.write(byteArrayOf(0xFF.toByte(), 0x15))
            emitInt32(vaBase + rvaBase + iatK32Off)
            // push 0; push 0; push len; push consoleStr; push eax; call [WriteConsoleA]
            code.write(byteArrayOf(0x6A, 0x00, 0x6A, 0x00))
            code.write(0x68); emitInt32(consoleLen)
            code.write(0x68); emitInt32(vaBase + rvaBase + consoleStrOff)
            code.write(0x50)
            code.write(byteArrayOf(0xFF.toByte(), 0x15))
            emitInt32(vaBase + rvaBase + iatK32Off + entryStep)
            // push 0; push titleStr; push bodyStr; push 0; call [MessageBoxA]
            code.write(byteArrayOf(0x6A, 0x00))
            code.write(0x68); emitInt32(vaBase + rvaBase + titleStrOff)
            code.write(0x68); emitInt32(vaBase + rvaBase + bodyStrOff)
            code.write(byteArrayOf(0x6A, 0x00))
            code.write(byteArrayOf(0xFF.toByte(), 0x15))
            emitInt32(vaBase + rvaBase + iatU32Off)
            // push 0; call [ExitProcess]; ret
            code.write(byteArrayOf(0x6A, 0x00))
            code.write(byteArrayOf(0xFF.toByte(), 0x15))
            emitInt32(vaBase + rvaBase + iatK32Off + entryStep * 2)
            code.write(0xC3)
        }

        val codeBytes = code.toByteArray()
        System.arraycopy(codeBytes, 0, textRaw, 0, codeBytes.size.coerceAtMost(textRaw.size))

        val totalSize = headersEnd + textRaw.size + rdataRaw.size
        val fileBytes = ByteArray(totalSize)
        val buf = ByteBuffer.wrap(fileBytes).order(ByteOrder.LITTLE_ENDIAN)

        buf.putShort(0, 0x5A4D.toShort())
        buf.putInt(0x3C, peOffset)
        buf.putInt(peOffset, 0x00004550)

        val coff = peOffset + 4
        buf.putShort(coff, (if (is64Bit) 0x8664 else 0x014C).toShort())
        buf.putShort(coff + 2, numSections.toShort())
        buf.putInt(coff + 4, (System.currentTimeMillis() / 1000L).toInt())
        buf.putShort(coff + 16, optHeaderSize.toShort())
        buf.putShort(coff + 18, (if (is64Bit) 0x0022 else 0x0102).toShort())

        val opt = coff + 20
        buf.putShort(opt, (if (is64Bit) 0x020B else 0x010B).toShort())
        buf.putInt(opt + 16, 0x1000)
        if (is64Bit) {
            buf.putLong(opt + 24, imageBase)
        } else {
            buf.putInt(opt + 28, imageBase.toInt())
        }
        buf.putInt(opt + 32, 0x1000)
        buf.putInt(opt + 36, 0x0200)
        buf.putInt(opt + 56, 0x4000)
        buf.putInt(opt + 60, headersEnd)
        buf.putShort(opt + 68, 2) // Windows GUI

        // DataDirectory[1]: Import Table RVA & Size
        val importDirOff = opt + (if (is64Bit) 120 else 104)
        buf.putInt(importDirOff, rvaBase)
        buf.putInt(importDirOff + 4, 60)

        writeSectionHeader(buf, sectionTableOffset, ".text", codeBytes.size, 0x1000, textRaw.size, headersEnd, 0x60000020)
        writeSectionHeader(buf, sectionTableOffset + 40, ".rdata", rdataRaw.size, 0x2000, rdataRaw.size, headersEnd + textRaw.size, 0x40000040)

        System.arraycopy(textRaw, 0, fileBytes, headersEnd, textRaw.size)
        System.arraycopy(rdataRaw, 0, fileBytes, headersEnd + textRaw.size, rdataRaw.size)
        return fileBytes
    }

    private fun writeSectionHeader(
        buf: ByteBuffer,
        offset: Int,
        name: String,
        virtualSize: Int,
        virtualAddress: Int,
        rawSize: Int,
        rawPointer: Int,
        characteristics: Int
    ) {
        val nameBytes = name.toByteArray(Charsets.US_ASCII)
        for (i in 0 until nameBytes.size.coerceAtMost(8)) {
            buf.put(offset + i, nameBytes[i])
        }
        buf.putInt(offset + 8, virtualSize)
        buf.putInt(offset + 12, virtualAddress)
        buf.putInt(offset + 16, rawSize)
        buf.putInt(offset + 20, rawPointer)
        buf.putInt(offset + 36, characteristics)
    }
}
