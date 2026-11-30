package com.example.ui.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.model.DesktopWindow
import com.example.model.WinAppType
import com.example.ui.theme.WinBorderSubtle
import com.example.ui.theme.WinCrimson
import com.example.ui.theme.WinCyan
import com.example.ui.theme.WinTextPrimary
import com.example.ui.theme.WinTextSecondary
import com.example.ui.theme.WinWindowBody
import com.example.ui.theme.WinWindowHeader
import kotlin.math.roundToInt

fun WinAppType.iconVector(): ImageVector = when (this) {
    WinAppType.EXPLORER -> Icons.Filled.Folder
    WinAppType.EXE_HOST -> Icons.Filled.Window
    WinAppType.EDGE_BROWSER -> Icons.Filled.Language
    WinAppType.CMD -> Icons.Filled.Terminal
    WinAppType.NOTEPAD -> Icons.Filled.Description
    WinAppType.CALCULATOR -> Icons.Filled.Calculate
    WinAppType.PAINT -> Icons.Filled.Brush
    WinAppType.TASK_MANAGER -> Icons.Filled.Speed
    WinAppType.SETTINGS -> Icons.Filled.Settings
    WinAppType.PHOTO_VIEWER -> Icons.Filled.Image
    WinAppType.ANDROID_APPS -> Icons.Filled.Apps
}

@Composable
fun DesktopWindowFrame(
    window: DesktopWindow,
    isActive: Boolean,
    areaWidthDp: Float,
    areaHeightDp: Float,
    onFocus: () -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    onMove: (dxDp: Float, dyDp: Float) -> Unit,
    onResize: (dwDp: Float, dhDp: Float) -> Unit,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current

    val effectiveX = if (window.isMaximized) 0f else window.xDp
    val effectiveY = if (window.isMaximized) 0f else window.yDp
    val effectiveW = if (window.isMaximized) areaWidthDp else window.widthDp.coerceAtMost(areaWidthDp)
    val effectiveH = if (window.isMaximized) areaHeightDp else window.heightDp.coerceAtMost(areaHeightDp)

    val borderColor = if (isActive) WinCyan.copy(alpha = 0.65f) else WinBorderSubtle

    Surface(
        modifier = Modifier
            .offset {
                with(density) {
                    IntOffset(effectiveX.dp.roundToPx(), effectiveY.dp.roundToPx())
                }
            }
            .size(width = effectiveW.dp, height = effectiveH.dp)
            .zIndex(window.zIndex.toFloat())
            .pointerInput(window.id) {
                detectTapGestures(onPress = { onFocus() })
            },
        shape = RoundedCornerShape(if (window.isMaximized) 0.dp else 10.dp),
        color = WinWindowBody,
        shadowElevation = if (isActive) 16.dp else 6.dp,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Draggable Title Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .background(if (isActive) WinWindowHeader else Color(0xFF121A2A))
                        .pointerInput(window.id, window.isMaximized) {
                            detectDragGestures(
                                onDragStart = { onFocus() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    if (!window.isMaximized) {
                                        val dx = with(density) { dragAmount.x.toDp().value }
                                        val dy = with(density) { dragAmount.y.toDp().value }
                                        onMove(dx, dy)
                                    }
                                }
                            )
                        }
                        .padding(start = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = window.appType.iconVector(),
                        contentDescription = window.title,
                        tint = if (isActive) WinCyan else WinTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = window.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isActive) WinTextPrimary else WinTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    // Window control buttons (Minimize, Maximize, Close)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        WindowCaptionButton(
                            icon = Icons.Filled.Minimize,
                            contentDescription = "Kichraytirish",
                            tint = WinTextSecondary,
                            onClick = onMinimize
                        )
                        WindowCaptionButton(
                            icon = if (window.isMaximized) Icons.Filled.FilterNone else Icons.Filled.CropSquare,
                            contentDescription = "Kattalashtirish",
                            tint = WinTextSecondary,
                            onClick = onToggleMaximize
                        )
                        WindowCaptionButton(
                            icon = Icons.Filled.Close,
                            contentDescription = "Yopish",
                            tint = WinCrimson,
                            testTag = "close_window_${window.appType.name.lowercase()}",
                            onClick = onClose
                        )
                    }
                }

                HorizontalDivider(color = WinBorderSubtle.copy(alpha = 0.7f), thickness = 1.dp)

                // Window Body Content
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    content()
                }
            }

            // Bottom-Right Resize Grip (only when not maximized)
            if (!window.isMaximized) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(22.dp)
                        .pointerInput(window.id) {
                            detectDragGestures(
                                onDragStart = { onFocus() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val dw = with(density) { dragAmount.x.toDp().value }
                                    val dh = with(density) { dragAmount.y.toDp().value }
                                    onResize(dw, dh)
                                }
                            )
                        },
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Box(
                        modifier = Modifier
                            .padding(4.dp)
                            .size(8.dp)
                            .background(
                                WinCyan.copy(alpha = if (isActive) 0.6f else 0.25f),
                                RoundedCornerShape(2.dp)
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun WindowCaptionButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 34.dp, height = 30.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
    }
}
