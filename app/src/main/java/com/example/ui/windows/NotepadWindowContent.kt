package com.example.ui.windows

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.VirtualDiskManager
import com.example.model.DesktopWindow
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.WinBlue
import com.example.ui.theme.WinBorderSubtle
import com.example.ui.theme.WinCyan
import com.example.ui.theme.WinTextPrimary
import com.example.ui.theme.WinTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun NotepadWindowContent(
    window: DesktopWindow,
    viewModel: com.example.viewmodel.WinDeskViewModel
) {
    var activePath by remember(window.id) {
        mutableStateOf(
            window.targetFilePath
                ?: "${VirtualDiskManager.DOCUMENTS_WIN_PATH}\\qayd_${System.currentTimeMillis() % 10000}.txt"
        )
    }
    var textContent by remember(window.id) { mutableStateOf("") }

    LaunchedEffect(window.id) {
        val loaded = withContext(Dispatchers.IO) {
            when {
                window.targetFilePath != null -> viewModel.diskManager.readText(window.targetFilePath)
                window.targetUriString != null -> viewModel.phoneStorage.readTextFromUri(Uri.parse(window.targetUriString))
                else -> ""
            }
        }
        textContent = loaded
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0D1422))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF141E30))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = activePath,
                style = MaterialTheme.typography.labelSmall,
                color = WinTextSecondary,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    viewModel.diskManager.writeText(activePath, textContent)
                    viewModel.refreshDiskStats()
                    viewModel.updateWindowTitle(window.id, "${activePath.substringAfterLast('\\')} — Bloknot")
                    viewModel.showToast("Saqlandi: $activePath")
                },
                colors = ButtonDefaults.buttonColors(containerColor = WinBlue),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Icon(Icons.Filled.Save, contentDescription = "Saqlash", modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Saqlash", style = MaterialTheme.typography.labelMedium)
            }
        }
        HorizontalDivider(color = WinBorderSubtle)
        BasicTextField(
            value = textContent,
            onValueChange = { textContent = it },
            textStyle = TextStyle(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = WinTextPrimary
            ),
            cursorBrush = SolidColor(WinCyan),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(12.dp)
        )
        HorizontalDivider(color = WinBorderSubtle)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF101828))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("UTF-8 • Windows (CRLF)", style = MaterialTheme.typography.labelSmall, color = WinTextSecondary)
            Text("${textContent.length} belgi", style = MaterialTheme.typography.labelSmall, color = WinTextSecondary)
        }
    }
}
