package com.example.ui.windows

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.model.DesktopWindow
import com.example.ui.theme.WinTextSecondary

@Composable
fun PhotoViewerWindowContent(
    window: DesktopWindow,
    viewModel: com.example.viewmodel.WinDeskViewModel
) {
    val model: Any? = when {
        window.targetFilePath != null -> viewModel.diskManager.toRealFile(window.targetFilePath)
        window.targetUriString != null -> Uri.parse(window.targetUriString)
        else -> null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070B14))
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (model == null) {
            Text("Rasm topilmadi", style = MaterialTheme.typography.bodyMedium, color = WinTextSecondary)
        } else {
            Image(
                painter = rememberAsyncImagePainter(model = model),
                contentDescription = window.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
