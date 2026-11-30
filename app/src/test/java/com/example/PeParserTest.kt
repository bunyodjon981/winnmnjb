package com.example

import com.example.engine.ExeAppCategory
import com.example.engine.PeBinaryBuilder
import com.example.engine.PeParser
import com.example.engine.Win32ExeRunner
import com.example.model.WinArch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeParserTest {

    @Test
    fun parsesAndExecutes64BitPeExecutableWithWin32Apis() {
        val exeBytes = PeBinaryBuilder.buildRunnableDemoExecutable(
            is64Bit = true,
            windowTitle = "Salom x64",
            windowBody = "64-bit dastur ishladi",
            consoleGreeting = "Console salom x64"
        )
        val result = PeParser.parse("Salom_WinDesk_x64.exe", exeBytes)
        assertTrue(result.isValidPe)
        assertEquals(64, result.bitness)
        assertTrue(result.isCompatibleWith(WinArch.X64))
        assertFalse(result.isCompatibleWith(WinArch.X86))

        val exec = Win32ExeRunner.runExecutable("Salom_WinDesk_x64.exe", exeBytes)
        assertTrue(exec.isValidExecutable)
        assertTrue(exec.is64Bit)
        assertFalse(exec.isConsoleSubsystem)
        assertEquals("COMPLETED", exec.stoppedReason)
        assertEquals(0, exec.exitCode)
        assertEquals(listOf("Console salom x64"), exec.consoleOutput)
        assertEquals(1, exec.guiAlerts.size)
        assertEquals("Salom x64", exec.guiAlerts[0].title)
        assertEquals("64-bit dastur ishladi", exec.guiAlerts[0].message)
    }

    @Test
    fun parsesAndExecutes32BitPeExecutableWithWin32Apis() {
        val exeBytes = PeBinaryBuilder.buildRunnableDemoExecutable(
            is64Bit = false,
            windowTitle = "Salom x86",
            windowBody = "32-bit dastur ishladi",
            consoleGreeting = "Console salom x86"
        )
        val result = PeParser.parse("Hisob_x86.exe", exeBytes)
        assertTrue(result.isValidPe)
        assertEquals(32, result.bitness)
        assertTrue(result.isCompatibleWith(WinArch.X86))
        assertTrue(result.isCompatibleWith(WinArch.X64))

        val exec = Win32ExeRunner.runExecutable("Hisob_x86.exe", exeBytes)
        assertTrue(exec.isValidExecutable)
        assertFalse(exec.is64Bit)
        assertFalse(exec.isConsoleSubsystem)
        assertEquals("COMPLETED", exec.stoppedReason)
        assertEquals(0, exec.exitCode)
        assertEquals(listOf("Console salom x86"), exec.consoleOutput)
        assertEquals(1, exec.guiAlerts.size)
        assertEquals("Salom x86", exec.guiAlerts[0].title)
        assertEquals("32-bit dastur ishladi", exec.guiAlerts[0].message)
    }

    @Test
    fun classifiesExternal32BitWallpaperAndAudioExecutablesAccurately() {
        val wallpaperExe = PeBinaryBuilder.buildSampleExecutable(
            is64Bit = false,
            isConsole = false,
            internalDescription = "JonliFon Win7 DreamScene Wallpaper Engine",
            dllImports = listOf("KERNEL32.dll", "USER32.dll", "GDI32.dll", "DWMAPI.dll")
        )
        val wallpaperRun = Win32ExeRunner.runExecutable("JonliFon_Win7_32bit.exe", wallpaperExe)
        assertTrue(wallpaperRun.isValidExecutable)
        assertFalse(wallpaperRun.is64Bit)
        assertEquals(ExeAppCategory.LIVE_WALLPAPER, wallpaperRun.appProfile.category)
        assertTrue(wallpaperRun.peAnalysis.detectedDlls.contains("USER32.dll"))

        val musicExe = PeBinaryBuilder.buildSampleExecutable(
            is64Bit = false,
            isConsole = false,
            internalDescription = "WinAudio MP3 Music Player",
            dllImports = listOf("KERNEL32.dll", "USER32.dll", "WINMM.dll", "BASS.dll")
        )
        val musicRun = Win32ExeRunner.runExecutable("MusiqaPleyer.exe", musicExe)
        assertEquals(ExeAppCategory.AUDIO_PLAYER, musicRun.appProfile.category)
    }
}
