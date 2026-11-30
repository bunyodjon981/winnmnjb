package com.example.ui.windows

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.VirtualDiskManager
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.WinBorderSubtle
import com.example.ui.theme.WinCyan
import com.example.ui.theme.WinEmerald
import com.example.ui.theme.WinTextSecondary

@Composable
fun CmdWindowContent(
    uiState: com.example.viewmodel.WinDeskUiState,
    viewModel: com.example.viewmodel.WinDeskViewModel
) {
    var currentDir by remember { mutableStateOf(VirtualDiskManager.USER_HOME_WIN_PATH) }
    var commandInput by remember { mutableStateOf("") }
    val outputLines = remember {
        mutableStateListOf(
            "Microsoft Windows [WinDesk ${uiState.prefs.arch.titleUz}]",
            "(c) WinDesk Virtual Muhiti. Barcha buyruqlar uchun 'help' yozing.",
            ""
        )
    }
    val listState = rememberLazyListState()

    LaunchedEffect(outputLines.size) {
        if (outputLines.isNotEmpty()) {
            listState.animateScrollToItem(outputLines.lastIndex)
        }
    }

    fun executeCmd(rawCmd: String) {
        val trimmed = rawCmd.trim()
        if (trimmed.isEmpty()) return
        outputLines.add("$currentDir> $trimmed")
        val parts = trimmed.split(Regex("\\s+"), limit = 2)
        val cmd = parts[0].lowercase()
        val arg = parts.getOrNull(1)?.trim().orEmpty()

        when (cmd) {
            "cls", "clear" -> outputLines.clear()
            "help" -> {
                outputLines.addAll(
                    listOf(
                        "Mavjud buyruqlar:",
                        "  dir [yo'l]     - Papka tarkibini ko'rsatish",
                        "  cd <papka>     - Papkaga o'tish (masalan: cd Documents, cd ..)",
                        "  mkdir <nom>    - Yangi papka yaratish",
                        "  type <fayl>    - Matn faylini o'qish",
                        "  echo <matn>    - Ekranga matn chiqarish",
                        "  del <fayl>     - Faylni chiqindiga o'tkazish",
                        "  ver            - Windows versiyasini ko'rish",
                        "  systeminfo     - 128 GB disk va tizim ma'lumoti",
                        "  whoami         - Joriy foydalanuvchi",
                        "  calc / notepad / mspaint / taskmgr / control",
                        "  <fayl.exe>     - .EXE faylini tekshirish va ochish",
                        "  cls            - Ekranni tozalash"
                    )
                )
            }
            "ver" -> outputLines.add("WinDesk ${uiState.prefs.arch.osBadge} [128 GB SSD]")
            "whoami" -> outputLines.add("windesk\\foydalanuvchi")
            "systeminfo" -> {
                val t = uiState.telemetry
                outputLines.addAll(
                    listOf(
                        "Xost nomi:        WINDESK-PC",
                        "OT nomi:          ${uiState.prefs.arch.osBadge}",
                        "Arxitektura:      ${uiState.prefs.arch.bits}-bit (${uiState.prefs.arch.code})",
                        "Disk (C:):        128.0 GB (${uiState.diskStats.formatGb(uiState.diskStats.freeBytes)} bo'sh)",
                        "Operativ xotira:  ${t?.usedRamMb ?: 0} MB / ${t?.totalRamMb ?: 0} MB",
                        "Protsessor:       ${t?.cpuCores ?: 8} yadro (${t?.nativeAbis ?: "arm64"})",
                        "Qurilma:          ${t?.deviceModel ?: "Android"}"
                    )
                )
            }
            "dir", "ls" -> {
                val target = if (arg.isEmpty()) currentDir else resolveWinPath(currentDir, arg)
                val entries = viewModel.diskManager.listDirectory(target)
                outputLines.add(" Papka: $target")
                if (entries.isEmpty()) {
                    outputLines.add("   (bo'sh)")
                } else {
                    entries.forEach { e ->
                        val typeCol = if (e.isDirectory) "<DIR>    " else "${e.sizeBytes} B".padEnd(9)
                        outputLines.add("  $typeCol ${e.name}")
                    }
                }
            }
            "cd" -> {
                if (arg.isEmpty()) {
                    outputLines.add(currentDir)
                } else if (arg == "..") {
                    currentDir = viewModel.diskManager.getParentWinPath(currentDir)
                } else {
                    val target = resolveWinPath(currentDir, arg)
                    val f = viewModel.diskManager.toRealFile(target)
                    if (f.exists() && f.isDirectory) {
                        currentDir = viewModel.diskManager.toWinPath(f)
                    } else {
                        outputLines.add("Tizim ko'rsatilgan yo'lni topa olmadi: $target")
                    }
                }
            }
            "mkdir", "md" -> {
                if (arg.isNotEmpty() && viewModel.diskManager.createFolder(currentDir, arg)) {
                    viewModel.refreshDiskStats()
                    outputLines.add("Papka yaratildi: $arg")
                } else {
                    outputLines.add("Papka yaratib bo'lmadi.")
                }
            }
            "type", "cat" -> {
                val target = resolveWinPath(currentDir, arg)
                val f = viewModel.diskManager.toRealFile(target)
                if (f.exists() && f.isFile) {
                    viewModel.diskManager.readText(target).lines().forEach { outputLines.add(it) }
                } else {
                    outputLines.add("Fayl topilmadi: $arg")
                }
            }
            "echo" -> {
                if (!arg.equals("off", ignoreCase = true)) {
                    outputLines.add(arg)
                }
            }
            "del", "rm" -> {
                val target = resolveWinPath(currentDir, arg)
                if (viewModel.diskManager.deleteEntry(target)) {
                    viewModel.refreshDiskStats()
                    outputLines.add("O'chirildi: $arg")
                } else {
                    outputLines.add("Fayl topilmadi: $arg")
                }
            }
            "calc", "calc.exe" -> {
                viewModel.launchBuiltInByExeName("calc.exe")
                outputLines.add("calc.exe ishga tushirildi.")
            }
            "notepad", "notepad.exe" -> {
                if (arg.isNotEmpty()) {
                    val target = resolveWinPath(currentDir, arg)
                    viewModel.openApp(com.example.model.WinAppType.NOTEPAD, targetFilePath = target)
                } else {
                    viewModel.launchBuiltInByExeName("notepad.exe")
                }
                outputLines.add("notepad.exe ishga tushirildi.")
            }
            "mspaint", "mspaint.exe", "paint" -> {
                viewModel.launchBuiltInByExeName("mspaint.exe")
                outputLines.add("mspaint.exe ishga tushirildi.")
            }
            "taskmgr", "taskmgr.exe" -> {
                viewModel.launchBuiltInByExeName("taskmgr.exe")
                outputLines.add("taskmgr.exe ishga tushirildi.")
            }
            "control", "control.exe" -> {
                viewModel.launchBuiltInByExeName("control.exe")
                outputLines.add("control.exe ishga tushirildi.")
            }
            "msedge", "msedge.exe", "edge" -> {
                viewModel.launchBuiltInByExeName("msedge.exe")
                outputLines.add("msedge.exe ishga tushirildi.")
            }
            else -> {
                val candidate = resolveWinPath(currentDir, trimmed)
                val file = viewModel.diskManager.toRealFile(candidate)
                val sysCandidate = viewModel.diskManager.toRealFile("${VirtualDiskManager.SYSTEM32_WIN_PATH}\\$trimmed")
                when {
                    file.exists() && file.extension.equals("exe", true) -> {
                        viewModel.openExecutable(winPath = viewModel.diskManager.toWinPath(file))
                        outputLines.add("${file.name} PE o'quvchida ochildi.")
                    }
                    sysCandidate.exists() && sysCandidate.extension.equals("exe", true) -> {
                        viewModel.openExecutable(winPath = viewModel.diskManager.toWinPath(sysCandidate))
                        outputLines.add("${sysCandidate.name} PE o'quvchida ochildi.")
                    }
                    file.exists() && file.extension.equals("bat", true) -> {
                        file.readLines().forEach { line ->
                            if (!line.trim().startsWith("@echo", ignoreCase = true)) {
                                executeCmd(line)
                            }
                        }
                    }
                    else -> outputLines.add("'$cmd' ichki yoki tashqi buyruq sifatida tanilmadi.")
                }
            }
        }
        outputLines.add("")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05080F))
    ) {
        // Quick Commands Bar
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0C1220))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(listOf("help", "dir", "systeminfo", "ver", "cd ..", "calc", "cls")) { quick ->
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFF1A253A),
                    modifier = Modifier.clickable { executeCmd(quick) }
                ) {
                    Text(
                        text = quick,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = WinCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(outputLines) { line ->
                Text(
                    text = line,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = if (line.startsWith(currentDir)) WinCyan else Color(0xFFD1FAE5)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0F1A))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$currentDir>",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = WinEmerald
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (commandInput.isEmpty()) {
                    Text(
                        "Buyruq kiriting...",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = WinTextSecondary
                    )
                }
                BasicTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = Color.White
                    ),
                    cursorBrush = SolidColor(WinCyan),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            executeCmd(commandInput)
                            commandInput = ""
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = Color(0xFF1E3A5F),
                modifier = Modifier.clickable {
                    executeCmd(commandInput)
                    commandInput = ""
                }
            ) {
                Text(
                    "Enter",
                    style = MaterialTheme.typography.labelSmall,
                    color = WinCyan,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

private fun resolveWinPath(currentDir: String, input: String): String {
    if (input.startsWith("C:\\", ignoreCase = true) || input.startsWith("C:", ignoreCase = true)) {
        return input
    }
    val base = currentDir.trimEnd('\\')
    return "$base\\${input.trimStart('\\')}"
}
