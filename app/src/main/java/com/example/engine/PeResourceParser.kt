package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class PeVersionInfo(
    val productName: String? = null,
    val fileDescription: String? = null,
    val companyName: String? = null,
    val fileVersion: String? = null,
    val originalFilename: String? = null,
    val internalName: String? = null,
    val comments: String? = null
)

data class PeDialogControl(
    val controlType: String, // BUTTON, EDIT, STATIC, LISTBOX, COMBOBOX, SCROLLBAR
    val text: String,
    val controlId: Int
)

data class PeDialogInfo(
    val title: String,
    val controlTexts: List<String>,
    val controls: List<PeDialogControl> = emptyList()
)

data class EmbeddedImageAsset(
    val label: String,
    val bitmap: Bitmap
)

data class EmbeddedAudioAsset(
    val label: String,
    val format: String, // "WAV", "MP3"
    val bytes: ByteArray
)

data class PeResourceBundle(
    val iconBitmap: Bitmap? = null,
    val versionInfo: PeVersionInfo = PeVersionInfo(),
    val menuItems: List<String> = emptyList(),
    val dialogs: List<PeDialogInfo> = emptyList(),
    val stringTable: List<String> = emptyList(),
    val embeddedImages: List<EmbeddedImageAsset> = emptyList(),
    val embeddedAudio: List<EmbeddedAudioAsset> = emptyList(),
    val manifestDescription: String? = null,
    val isDotNet: Boolean = false,
    val detectedFramework: String? = null,
    val hasOverlayData: Boolean = false,
    val overlaySizeBytes: Int = 0
)

object PeResourceParser {

    private const val RT_BITMAP = 2
    private const val RT_ICON = 3
    private const val RT_MENU = 4
    private const val RT_DIALOG = 5
    private const val RT_STRING = 6
    private const val RT_RCDATA = 10
    private const val RT_VERSION = 16
    private const val RT_MANIFEST = 24

    fun parseResources(bytes: ByteArray): PeResourceBundle {
        if (bytes.size < 64) return PeResourceBundle()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if ((buf.getShort(0).toInt() and 0xFFFF) != 0x5A4D) return PeResourceBundle()

        val peOffset = buf.getInt(0x3C)
        if (peOffset < 0 || peOffset + 24 > bytes.size || buf.getInt(peOffset) != 0x00004550) {
            return PeResourceBundle()
        }

        val coff = peOffset + 4
        val machine = buf.getShort(coff).toInt() and 0xFFFF
        val numSections = buf.getShort(coff + 2).toInt() and 0xFFFF
        val sizeOfOpt = buf.getShort(coff + 16).toInt() and 0xFFFF
        val opt = coff + 20
        if (opt + 2 > bytes.size) return PeResourceBundle()

        val magic = buf.getShort(opt).toInt() and 0xFFFF
        val is64 = (magic == 0x020B || machine == 0x8664)

        val numDataDirs = if (is64 && opt + 112 <= bytes.size) {
            buf.getInt(opt + 108).coerceIn(0, 16)
        } else if (!is64 && opt + 96 <= bytes.size) {
            buf.getInt(opt + 92).coerceIn(0, 16)
        } else 0

        val clrDirOffset = opt + (if (is64) 224 else 208)
        val isDotNet = numDataDirs > 14 && clrDirOffset + 8 <= bytes.size &&
            (buf.getInt(clrDirOffset) != 0 && buf.getInt(clrDirOffset + 4) != 0)

        data class SecMap(val name: String, val va: Long, val vsize: Long, val rawPtr: Long, val rawSize: Long)
        val sections = mutableListOf<SecMap>()
        val secTable = opt + sizeOfOpt
        var maxSectionFileEnd = 0L
        for (i in 0 until numSections.coerceAtMost(64)) {
            val off = secTable + i * 40
            if (off + 40 > bytes.size) break
            val secName = bytes.copyOfRange(off, off + 8)
                .takeWhile { it != 0.toByte() }.toByteArray().toString(Charsets.US_ASCII)
            val vsize = buf.getInt(off + 8).toLong() and 0xFFFFFFFFL
            val va = buf.getInt(off + 12).toLong() and 0xFFFFFFFFL
            val rsize = buf.getInt(off + 16).toLong() and 0xFFFFFFFFL
            val rptr = buf.getInt(off + 20).toLong() and 0xFFFFFFFFL
            sections.add(SecMap(secName, va, maxOf(vsize, rsize), rptr, rsize))
            if (rptr + rsize > maxSectionFileEnd) {
                maxSectionFileEnd = rptr + rsize
            }
        }

        val overlaySize = if (maxSectionFileEnd > 0 && bytes.size > maxSectionFileEnd) {
            (bytes.size - maxSectionFileEnd).toInt()
        } else 0
        val hasOverlay = overlaySize > 256

        fun rvaToFileOffset(rva: Long): Int? {
            for (s in sections) {
                if (rva >= s.va && rva < s.va + s.vsize) {
                    val fileOff = s.rawPtr + (rva - s.va)
                    if (fileOff >= 0 && fileOff < bytes.size) return fileOff.toInt()
                }
            }
            return null
        }

        val detectedFramework = detectFrameworkOrPacker(bytes, sections.map { it.name }, isDotNet, hasOverlay)

        var bestIcon: Bitmap? = null
        var bestIconArea = 0
        var versionInfo = PeVersionInfo()
        val menuItems = mutableListOf<String>()
        val dialogs = mutableListOf<PeDialogInfo>()
        val stringTable = LinkedHashSet<String>()
        val embeddedImages = mutableListOf<EmbeddedImageAsset>()
        val embeddedAudio = mutableListOf<EmbeddedAudioAsset>()
        var manifestDesc: String? = null

        val resDirEntryOffset = opt + (if (is64) 128 else 112)
        val rsrcRva = if (numDataDirs > 2 && resDirEntryOffset + 8 <= bytes.size) {
            buf.getInt(resDirEntryOffset).toLong() and 0xFFFFFFFFL
        } else 0L

        val rsrcRootFileOffset = if (rsrcRva != 0L) rvaToFileOffset(rsrcRva) else null

        if (rsrcRootFileOffset != null) {
            fun readDirEntries(dirFileOffset: Int): List<Pair<Int, Int>> {
                if (dirFileOffset < 0 || dirFileOffset + 16 > bytes.size) return emptyList()
                val numNamed = buf.getShort(dirFileOffset + 12).toInt() and 0xFFFF
                val numIds = buf.getShort(dirFileOffset + 14).toInt() and 0xFFFF
                val total = (numNamed + numIds).coerceAtMost(256)
                val entries = mutableListOf<Pair<Int, Int>>()
                for (i in 0 until total) {
                    val entryOff = dirFileOffset + 16 + i * 8
                    if (entryOff + 8 > bytes.size) break
                    val nameOrId = buf.getInt(entryOff)
                    val offsetToData = buf.getInt(entryOff + 4)
                    entries.add(nameOrId to offsetToData)
                }
                return entries
            }

            fun readResName(nameOrId: Int): String? {
                if ((nameOrId and Int.MIN_VALUE) == 0) return "#$nameOrId"
                val rel = nameOrId and 0x7FFFFFFF
                val off = rsrcRootFileOffset + rel
                if (off < 0 || off + 2 > bytes.size) return null
                val len = (buf.getShort(off).toInt() and 0xFFFF).coerceAtMost(64)
                if (off + 2 + len * 2 > bytes.size) return null
                return String(bytes, off + 2, len * 2, Charsets.UTF_16LE)
            }

            fun collectNamedDataBlobs(nodeOffsetFromRoot: Int, labelHint: String, depth: Int = 0): List<Pair<String, ByteArray>> {
                if (depth > 4) return emptyList()
                val fileOff = rsrcRootFileOffset + (nodeOffsetFromRoot and 0x7FFFFFFF)
                if ((nodeOffsetFromRoot and Int.MIN_VALUE) == 0) {
                    if (fileOff < 0 || fileOff + 16 > bytes.size) return emptyList()
                    val dataRva = buf.getInt(fileOff).toLong() and 0xFFFFFFFFL
                    val size = buf.getInt(fileOff + 4).coerceIn(0, 12 * 1024 * 1024)
                    val dataOff = rvaToFileOffset(dataRva) ?: return emptyList()
                    if (dataOff + size > bytes.size || size == 0) return emptyList()
                    return listOf(labelHint to bytes.copyOfRange(dataOff, dataOff + size))
                }
                val result = mutableListOf<Pair<String, ByteArray>>()
                for ((childId, childOff) in readDirEntries(fileOff)) {
                    val nextLabel = readResName(childId) ?: labelHint
                    result.addAll(collectNamedDataBlobs(childOff, nextLabel, depth + 1))
                    if (result.size >= 40) break
                }
                return result
            }

            for ((typeId, typeOffset) in readDirEntries(rsrcRootFileOffset)) {
                val typeName = readResName(typeId)
                val blobs = collectNamedDataBlobs(typeOffset, typeName ?: "RES")
                if ((typeId and Int.MIN_VALUE) != 0) {
                    // Custom named resource type (e.g., "IMAGE", "PNG", "WAVE", "MP3", "HTML", "WALLPAPER")
                    for ((label, blob) in blobs) {
                        scanBlobForMedia(label, blob, embeddedImages, embeddedAudio)
                    }
                    continue
                }

                when (typeId) {
                    RT_BITMAP -> {
                        for ((label, blob) in blobs) {
                            decodeRtBitmap(blob)?.let { bmp ->
                                if (bmp.width >= 24 && bmp.height >= 24 && embeddedImages.size < 12) {
                                    embeddedImages.add(EmbeddedImageAsset("Bitmap $label", bmp))
                                }
                            }
                        }
                    }
                    RT_ICON -> {
                        for ((_, blob) in blobs) {
                            val bmp = decodeIconBlob(blob)
                            if (bmp != null) {
                                val area = bmp.width * bmp.height
                                if (area >= bestIconArea) {
                                    bestIconArea = area
                                    bestIcon = bmp
                                }
                            }
                        }
                    }
                    RT_MENU -> {
                        blobs.forEach { (_, blob) -> menuItems.addAll(extractUtf16Strings(blob)) }
                    }
                    RT_DIALOG -> {
                        blobs.forEach { (_, blob) ->
                            val parsed = parseDialogTemplate(blob)
                            if (parsed != null) {
                                dialogs.add(parsed)
                            } else {
                                val strs = extractUtf16Strings(blob)
                                if (strs.isNotEmpty()) {
                                    dialogs.add(
                                        PeDialogInfo(
                                            title = strs.first(),
                                            controlTexts = strs.drop(1).distinct().take(16)
                                        )
                                    )
                                }
                            }
                        }
                    }
                    RT_STRING -> {
                        blobs.forEach { (_, blob) ->
                            stringTable.addAll(parseStringTableBlock(blob))
                        }
                    }
                    RT_RCDATA -> {
                        for ((label, blob) in blobs) {
                            scanBlobForMedia("RCDATA $label", blob, embeddedImages, embeddedAudio)
                        }
                    }
                    RT_VERSION -> {
                        blobs.firstOrNull()?.let { (_, blob) -> versionInfo = parseVersionInfo(blob) }
                    }
                    RT_MANIFEST -> {
                        blobs.firstOrNull()?.let { (_, blob) ->
                            val xml = blob.toString(Charsets.UTF_8)
                            val match = Regex("<description>([^<]+)</description>").find(xml)
                            manifestDesc = match?.groupValues?.getOrNull(1)?.trim()
                        }
                    }
                }
            }
        }

        // Also scan PE overlay (if any) or trailing section data for embedded PNG/JPEG/WAV/MP3 assets
        if (hasOverlay && maxSectionFileEnd > 0 && maxSectionFileEnd < bytes.size) {
            val overlayLen = (bytes.size - maxSectionFileEnd.toInt()).coerceAtMost(16 * 1024 * 1024)
            val overlayStart = maxSectionFileEnd.toInt()
            scanByteRangeForCarvedMedia(bytes, overlayStart, overlayStart + overlayLen, embeddedImages, embeddedAudio)
        } else if (embeddedImages.isEmpty() && bytes.size > 4096) {
            // Light scan of .rsrc/.rdata for embedded PNG/JPEG if not already extracted via RT_BITMAP/RT_RCDATA
            scanByteRangeForCarvedMedia(bytes, 0, bytes.size.coerceAtMost(16 * 1024 * 1024), embeddedImages, embeddedAudio)
        }

        if (isDotNet) {
            stringTable.addAll(extractDotNetUserStrings(bytes))
        }

        return PeResourceBundle(
            iconBitmap = bestIcon,
            versionInfo = versionInfo,
            menuItems = menuItems.distinct().take(12),
            dialogs = dialogs.take(8),
            stringTable = stringTable.take(80),
            embeddedImages = embeddedImages.take(12),
            embeddedAudio = embeddedAudio.take(6),
            manifestDescription = manifestDesc,
            isDotNet = isDotNet,
            detectedFramework = detectedFramework,
            hasOverlayData = hasOverlay,
            overlaySizeBytes = overlaySize
        )
    }

    private fun detectFrameworkOrPacker(
        bytes: ByteArray,
        sectionNames: List<String>,
        isDotNet: Boolean,
        hasOverlay: Boolean
    ): String? {
        if (sectionNames.any { it.startsWith("UPX", ignoreCase = true) }) return "UPX Siqilgan (Packed)"
        if (sectionNames.any { it.contains(".aspack", ignoreCase = true) }) return "ASPack Siqilgan"

        val sample = bytes.copyOfRange(0, bytes.size.coerceAtMost(2 * 1024 * 1024)).toString(Charsets.ISO_8859_1)
        val tail = if (bytes.size > 512 * 1024) {
            bytes.copyOfRange((bytes.size - 512 * 1024).coerceAtLeast(0), bytes.size).toString(Charsets.ISO_8859_1)
        } else ""

        return when {
            isDotNet -> ".NET / CLR Ilova"
            sample.contains("Inno Setup", ignoreCase = true) || tail.contains("Inno Setup", ignoreCase = true) -> "Inno Setup O'rnatuvchi"
            sample.contains("NullsoftInst", ignoreCase = true) || sample.contains("NSIS Error", ignoreCase = true) -> "NSIS O'rnatuvchi"
            sample.contains("7z\u00BC\u00AF'\u001C") || tail.contains(";!@Install@!") -> "7-Zip SFX Arxiv"
            sample.contains("PyInstaller", ignoreCase = true) || tail.contains("MEI\u000C\u000B\u000A\u000B\u000E") -> "PyInstaller (Python)"
            sample.contains("AutoIt", ignoreCase = true) || sample.contains("AU3!", ignoreCase = true) -> "AutoIt Skript"
            sample.contains("Qt5Core", ignoreCase = true) || sample.contains("Qt6Core", ignoreCase = true) -> "Qt Grafik Ilova"
            sample.contains("Borland", ignoreCase = true) || sample.contains("TForm", ignoreCase = false) -> "Delphi / VCL Ilova"
            sample.contains("MFC", ignoreCase = false) || sample.contains("AfxWnd", ignoreCase = false) -> "Microsoft MFC C++"
            hasOverlay -> "Win32 + Qo'shimcha Overlay ma'lumot"
            else -> null
        }
    }

    private fun decodeRtBitmap(blob: ByteArray): Bitmap? {
        if (blob.size < 40) return null
        return try {
            val b = ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN)
            val headerSize = b.getInt(0)
            if (headerSize < 40) return null
            val bitCount = b.getShort(14).toInt() and 0xFFFF
            val colorsUsed = b.getInt(32)
            val paletteEntries = when {
                colorsUsed > 0 -> colorsUsed
                bitCount in listOf(1, 4, 8) -> 1 shl bitCount
                else -> 0
            }
            val pixelOffset = 14 + headerSize + paletteEntries * 4
            val bmpFile = ByteArray(14 + blob.size)
            val hdr = ByteBuffer.wrap(bmpFile).order(ByteOrder.LITTLE_ENDIAN)
            bmpFile[0] = 'B'.code.toByte()
            bmpFile[1] = 'M'.code.toByte()
            hdr.putInt(2, bmpFile.size)
            hdr.putInt(10, pixelOffset)
            System.arraycopy(blob, 0, bmpFile, 14, blob.size)
            BitmapFactory.decodeByteArray(bmpFile, 0, bmpFile.size)
        } catch (_: Throwable) {
            null
        }
    }

    private fun scanBlobForMedia(
        label: String,
        blob: ByteArray,
        images: MutableList<EmbeddedImageAsset>,
        audio: MutableList<EmbeddedAudioAsset>
    ) {
        if (blob.size < 32) return
        // Direct PNG / JPEG / GIF / BMP match
        val isPng = blob[0] == 0x89.toByte() && blob[1] == 0x50.toByte() && blob[2] == 0x4E.toByte() && blob[3] == 0x47.toByte()
        val isJpg = blob[0] == 0xFF.toByte() && blob[1] == 0xD8.toByte() && blob[2] == 0xFF.toByte()
        val isGif = blob[0] == 'G'.code.toByte() && blob[1] == 'I'.code.toByte() && blob[2] == 'F'.code.toByte()
        val isBmp = blob[0] == 'B'.code.toByte() && blob[1] == 'M'.code.toByte()

        if ((isPng || isJpg || isGif || isBmp) && images.size < 12) {
            try {
                val bmp = BitmapFactory.decodeByteArray(blob, 0, blob.size)
                if (bmp != null && bmp.width >= 24 && bmp.height >= 24) {
                    images.add(EmbeddedImageAsset(label, bmp))
                    return
                }
            } catch (_: Throwable) {
            }
        }

        // Direct WAV
        if (blob.size > 44 && blob[0] == 'R'.code.toByte() && blob[1] == 'I'.code.toByte() &&
            blob[2] == 'F'.code.toByte() && blob[3] == 'F'.code.toByte() &&
            blob[8] == 'W'.code.toByte() && blob[9] == 'A'.code.toByte() &&
            blob[10] == 'V'.code.toByte() && blob[11] == 'E'.code.toByte()
        ) {
            if (audio.size < 6) audio.add(EmbeddedAudioAsset(label, "WAV", blob))
            return
        }

        // Direct MP3 (ID3 tag)
        if (blob.size > 128 && blob[0] == 'I'.code.toByte() && blob[1] == 'D'.code.toByte() && blob[2] == '3'.code.toByte()) {
            if (audio.size < 6) audio.add(EmbeddedAudioAsset(label, "MP3", blob))
            return
        }
    }

    private fun scanByteRangeForCarvedMedia(
        bytes: ByteArray,
        start: Int,
        end: Int,
        images: MutableList<EmbeddedImageAsset>,
        audio: MutableList<EmbeddedAudioAsset>
    ) {
        var i = start.coerceAtLeast(0)
        val limit = end.coerceAtMost(bytes.size - 16)
        while (i < limit && (images.size < 10 || audio.size < 4)) {
            // PNG signature: 89 50 4E 47 0D 0A 1A 0A
            if (images.size < 10 &&
                bytes[i] == 0x89.toByte() && bytes[i + 1] == 0x50.toByte() &&
                bytes[i + 2] == 0x4E.toByte() && bytes[i + 3] == 0x47.toByte() &&
                bytes[i + 4] == 0x0D.toByte() && bytes[i + 5] == 0x0A.toByte() &&
                bytes[i + 6] == 0x1A.toByte() && bytes[i + 7] == 0x0A.toByte()
            ) {
                val iendPos = findPngEnd(bytes, i + 8, (i + 4 * 1024 * 1024).coerceAtMost(bytes.size))
                if (iendPos > i + 32) {
                    try {
                        val bmp = BitmapFactory.decodeByteArray(bytes, i, iendPos - i)
                        if (bmp != null && bmp.width >= 48 && bmp.height >= 48) {
                            images.add(EmbeddedImageAsset("PNG #${images.size + 1} (${bmp.width}x${bmp.height})", bmp))
                        }
                    } catch (_: Throwable) {
                    }
                    i = iendPos
                    continue
                }
            }

            // WAV signature: RIFF .... WAVE
            if (audio.size < 4 && i + 44 < bytes.size &&
                bytes[i] == 'R'.code.toByte() && bytes[i + 1] == 'I'.code.toByte() &&
                bytes[i + 2] == 'F'.code.toByte() && bytes[i + 3] == 'F'.code.toByte() &&
                bytes[i + 8] == 'W'.code.toByte() && bytes[i + 9] == 'A'.code.toByte() &&
                bytes[i + 10] == 'V'.code.toByte() && bytes[i + 11] == 'E'.code.toByte()
            ) {
                val riffSize = ByteBuffer.wrap(bytes, i + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
                val totalWav = riffSize + 8
                if (totalWav in 1024..(8 * 1024 * 1024) && i + totalWav <= bytes.size) {
                    audio.add(EmbeddedAudioAsset("Audio #${audio.size + 1}.wav", "WAV", bytes.copyOfRange(i, i + totalWav)))
                    i += totalWav
                    continue
                }
            }
            i++
        }
    }

    private fun findPngEnd(bytes: ByteArray, start: Int, maxEnd: Int): Int {
        // Look for IEND (49 45 4E 44 AE 42 60 82)
        for (j in start until (maxEnd - 8)) {
            if (bytes[j] == 0x49.toByte() && bytes[j + 1] == 0x45.toByte() &&
                bytes[j + 2] == 0x4E.toByte() && bytes[j + 3] == 0x44.toByte() &&
                bytes[j + 4] == 0xAE.toByte() && bytes[j + 5] == 0x42.toByte() &&
                bytes[j + 6] == 0x60.toByte() && bytes[j + 7] == 0x82.toByte()
            ) {
                return j + 8
            }
        }
        return -1
    }

    private fun decodeIconBlob(blob: ByteArray): Bitmap? {
        if (blob.size < 16) return null
        // Check PNG magic: 89 50 4E 47
        if (blob[0] == 0x89.toByte() && blob[1] == 0x50.toByte() &&
            blob[2] == 0x4E.toByte() && blob[3] == 0x47.toByte()
        ) {
            return try {
                BitmapFactory.decodeByteArray(blob, 0, blob.size)
            } catch (_: Throwable) {
                null
            }
        }

        // Check DIB BITMAPINFOHEADER (biSize == 40)
        return try {
            val b = ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN)
            val biSize = b.getInt(0)
            if (biSize != 40 || blob.size <= 40) return null
            val width = b.getInt(4)
            val totalHeight = b.getInt(8)
            val height = kotlin.math.abs(totalHeight) / 2
            val bitCount = b.getShort(14).toInt() and 0xFFFF
            val clrUsed = b.getInt(32)
            if (width !in 16..256 || height !in 16..256) return null

            val paletteCount = when {
                bitCount <= 8 -> if (clrUsed > 0) clrUsed.coerceAtMost(256) else (1 shl bitCount)
                else -> 0
            }
            val paletteOffset = 40
            val xorOffset = paletteOffset + paletteCount * 4
            val xorRowStride = (((width * bitCount) + 31) / 32) * 4
            val xorSize = xorRowStride * height
            val andOffset = xorOffset + xorSize
            val andRowStride = ((width + 31) / 32) * 4
            val hasAndMask = andOffset + andRowStride * height <= blob.size

            if (xorOffset + xorSize > blob.size) return null

            val palette = IntArray(paletteCount) { idx ->
                val p = paletteOffset + idx * 4
                val blue = blob[p].toInt() and 0xFF
                val green = blob[p + 1].toInt() and 0xFF
                val red = blob[p + 2].toInt() and 0xFF
                (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
            }

            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val srcRow = height - 1 - y
                val xorRowBase = xorOffset + srcRow * xorRowStride
                val andRowBase = andOffset + srcRow * andRowStride
                for (x in 0 until width) {
                    val isTransparent = if (hasAndMask) {
                        val maskByte = blob[andRowBase + (x ushr 3)].toInt() and 0xFF
                        ((maskByte ushr (7 - (x and 7))) and 1) == 1
                    } else false

                    val argb = when (bitCount) {
                        32 -> {
                            val idx = xorRowBase + x * 4
                            val blue = blob[idx].toInt() and 0xFF
                            val green = blob[idx + 1].toInt() and 0xFF
                            val red = blob[idx + 2].toInt() and 0xFF
                            val alpha = blob[idx + 3].toInt() and 0xFF
                            (alpha shl 24) or (red shl 16) or (green shl 8) or blue
                        }
                        24 -> {
                            val idx = xorRowBase + x * 3
                            val blue = blob[idx].toInt() and 0xFF
                            val green = blob[idx + 1].toInt() and 0xFF
                            val red = blob[idx + 2].toInt() and 0xFF
                            val alpha = if (isTransparent) 0 else 0xFF
                            (alpha shl 24) or (red shl 16) or (green shl 8) or blue
                        }
                        8 -> {
                            val colorIdx = blob[xorRowBase + x].toInt() and 0xFF
                            val rgb = if (colorIdx < palette.size) palette[colorIdx] else 0xFF000000.toInt()
                            if (isTransparent) (rgb and 0x00FFFFFF) else rgb
                        }
                        4 -> {
                            val byteVal = blob[xorRowBase + (x ushr 1)].toInt() and 0xFF
                            val colorIdx = if ((x and 1) == 0) (byteVal ushr 4) else (byteVal and 0x0F)
                            val rgb = if (colorIdx < palette.size) palette[colorIdx] else 0xFF000000.toInt()
                            if (isTransparent) (rgb and 0x00FFFFFF) else rgb
                        }
                        1 -> {
                            val byteVal = blob[xorRowBase + (x ushr 3)].toInt() and 0xFF
                            val bit = (byteVal ushr (7 - (x and 7))) and 1
                            val rgb = if (bit < palette.size) palette[bit] else if (bit == 1) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
                            if (isTransparent) (rgb and 0x00FFFFFF) else rgb
                        }
                        else -> 0
                    }
                    pixels[y * width + x] = argb
                }
            }
            Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseDialogTemplate(blob: ByteArray): PeDialogInfo? {
        if (blob.size < 20) return null
        return try {
            val b = ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN)
            val sig = b.getShort(2).toInt() and 0xFFFF
            val isExtended = (b.getShort(0).toInt() and 0xFFFF) == 1 && sig == 0xFFFF
            var pos: Int
            val itemCount: Int
            val style: Int

            if (isExtended) {
                if (blob.size < 26) return null
                style = b.getInt(12)
                itemCount = b.getShort(16).toInt() and 0xFFFF
                pos = 26
            } else {
                style = b.getInt(0)
                itemCount = b.getShort(8).toInt() and 0xFFFF
                pos = 18
            }

            fun readSzOrOrd(): String {
                if (pos + 2 > blob.size) return ""
                val first = b.getShort(pos).toInt() and 0xFFFF
                if (first == 0x0000) {
                    pos += 2
                    return ""
                }
                if (first == 0xFFFF) {
                    pos += 4
                    return ""
                }
                val start = pos
                while (pos + 2 <= blob.size) {
                    val ch = b.getShort(pos).toInt() and 0xFFFF
                    pos += 2
                    if (ch == 0) break
                }
                val len = (pos - 2 - start).coerceAtLeast(0)
                return String(blob, start, len, Charsets.UTF_16LE).trim()
            }

            readSzOrOrd() // menu
            readSzOrOrd() // window class
            val title = readSzOrOrd()
            // DS_SETFONT = 0x40
            if ((style and 0x40) != 0 && pos + 2 <= blob.size) {
                pos += 2 // pointSize
                if (isExtended && pos + 4 <= blob.size) pos += 4 // weight + italic/charset
                readSzOrOrd() // typeface
            }

            val controls = mutableListOf<PeDialogControl>()
            val texts = mutableListOf<String>()

            for (i in 0 until itemCount.coerceAtMost(48)) {
                pos = (pos + 3) and -4 // DWORD align
                if (pos + (if (isExtended) 24 else 18) > blob.size) break
                val itemId: Int
                if (isExtended) {
                    itemId = b.getInt(pos + 20)
                    pos += 24
                } else {
                    itemId = b.getShort(pos + 16).toInt() and 0xFFFF
                    pos += 18
                }

                // Class (ordinal or UTF16 string)
                val className = if (pos + 4 <= blob.size && (b.getShort(pos).toInt() and 0xFFFF) == 0xFFFF) {
                    val atom = b.getShort(pos + 2).toInt() and 0xFFFF
                    pos += 4
                    when (atom) {
                        0x0080 -> "BUTTON"
                        0x0081 -> "EDIT"
                        0x0082 -> "STATIC"
                        0x0083 -> "LISTBOX"
                        0x0084 -> "SCROLLBAR"
                        0x0085 -> "COMBOBOX"
                        else -> "CONTROL"
                    }
                } else {
                    val c = readSzOrOrd().uppercase()
                    when {
                        c.contains("BUTTON") -> "BUTTON"
                        c.contains("EDIT") -> "EDIT"
                        c.contains("COMBO") -> "COMBOBOX"
                        c.contains("LIST") -> "LISTBOX"
                        else -> "STATIC"
                    }
                }

                val itemText = if (pos + 4 <= blob.size && (b.getShort(pos).toInt() and 0xFFFF) == 0xFFFF) {
                    pos += 4
                    ""
                } else {
                    readSzOrOrd()
                }

                // Extra count
                if (pos + 2 <= blob.size) {
                    val extraBytes = b.getShort(pos).toInt() and 0xFFFF
                    pos += 2 + extraBytes
                }

                if (itemText.isNotBlank() || className == "EDIT") {
                    controls.add(PeDialogControl(className, itemText, itemId))
                    if (itemText.isNotBlank()) texts.add(itemText)
                }
            }

            if (title.isBlank() && controls.isEmpty()) return null
            PeDialogInfo(
                title = title.ifBlank { "Dialog oynasi" },
                controlTexts = texts.distinct().take(16),
                controls = controls
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseStringTableBlock(blob: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val b = ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 0
        for (i in 0 until 16) {
            if (pos + 2 > blob.size) break
            val lenChars = b.getShort(pos).toInt() and 0xFFFF
            pos += 2
            val byteLen = lenChars * 2
            if (lenChars > 0 && pos + byteLen <= blob.size) {
                val str = String(blob, pos, byteLen, Charsets.UTF_16LE).trim()
                if (str.length >= 2 && str.any { it.isLetterOrDigit() }) {
                    result.add(str)
                }
                pos += byteLen
            }
        }
        return result
    }

    private fun parseVersionInfo(blob: ByteArray): PeVersionInfo {
        val structuralKeys = setOf(
            "ProductName", "FileDescription", "CompanyName", "FileVersion",
            "OriginalFilename", "InternalName", "LegalCopyright", "Comments",
            "StringFileInfo", "VarFileInfo", "Translation", "ProductVersion",
            "VS_VERSION_INFO"
        )
        val strings = extractUtf16Strings(blob)
        fun findAfter(key: String): String? {
            val idx = strings.indexOfFirst { it.equals(key, ignoreCase = true) }
            if (idx >= 0 && idx + 1 < strings.size) {
                val candidate = strings[idx + 1]
                if (candidate !in structuralKeys && !candidate.matches(Regex("[0-9A-Fa-f]{8}"))) {
                    return candidate
                }
            }
            return null
        }
        return PeVersionInfo(
            productName = findAfter("ProductName"),
            fileDescription = findAfter("FileDescription"),
            companyName = findAfter("CompanyName"),
            fileVersion = findAfter("FileVersion"),
            originalFilename = findAfter("OriginalFilename"),
            internalName = findAfter("InternalName"),
            comments = findAfter("Comments")
        )
    }

    private fun extractDotNetUserStrings(bytes: ByteArray): List<String> {
        // Scan trailing half of .NET PE for length-prefixed UTF-16LE user strings in #US stream
        val out = LinkedHashSet<String>()
        val scanLimit = bytes.size.coerceAtMost(4 * 1024 * 1024)
        val sb = StringBuilder()
        var i = 0
        while (i + 1 < scanLimit && out.size < 40) {
            val ch = ((bytes[i + 1].toInt() and 0xFF) shl 8) or (bytes[i].toInt() and 0xFF)
            if (ch in 32..126 || ch in 0x0400..0x04FF) {
                sb.append(ch.toChar())
            } else {
                if (sb.length in 4..80) {
                    val s = sb.toString().trim()
                    if (s.any { it.isLetter() } && !s.startsWith("System.") && !s.contains("mscorlib")) {
                        out.add(s)
                    }
                }
                sb.clear()
            }
            i += 2
        }
        return out.toList()
    }

    private fun extractUtf16Strings(blob: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var i = 0
        while (i + 1 < blob.size) {
            val ch = ((blob[i + 1].toInt() and 0xFF) shl 8) or (blob[i].toInt() and 0xFF)
            if (ch in 32..126 || ch in 0x0400..0x04FF) {
                sb.append(ch.toChar())
            } else {
                if (sb.length >= 2) {
                    result.add(sb.toString().trim())
                }
                sb.clear()
            }
            i += 2
        }
        if (sb.length >= 2) {
            result.add(sb.toString().trim())
        }
        return result.filter { it.isNotBlank() && it != "VS_VERSION_INFO" }
    }
}
