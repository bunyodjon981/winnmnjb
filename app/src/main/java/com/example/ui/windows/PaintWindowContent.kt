package com.example.ui.windows

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.engine.VirtualDiskManager
import com.example.ui.theme.WinBlue
import com.example.ui.theme.WinBorderSubtle
import com.example.ui.theme.WinCrimson
import com.example.ui.theme.WinCyan
import java.io.ByteArrayOutputStream

private data class DrawStroke(
    val points: List<Offset>,
    val color: Color,
    val widthPx: Float
)

@Composable
fun PaintWindowContent(viewModel: com.example.viewmodel.WinDeskViewModel) {
    val strokes = remember { mutableStateListOf<DrawStroke>() }
    var currentPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var selectedColor by remember { mutableStateOf(Color(0xFF0078D4)) }
    var brushWidth by remember { mutableFloatStateOf(8f) }
    var canvasSize by remember { mutableStateOf(IntSize(600, 400)) }

    val palette = listOf(
        Color(0xFF0F172A),
        Color(0xFF0078D4),
        Color(0xFF10B981),
        Color(0xFFF59E0B),
        Color(0xFFEF4444),
        Color(0xFFA855F7),
        Color.White
    )

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF141E30))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            palette.forEach { color ->
                Surface(
                    shape = CircleShape,
                    color = color,
                    border = BorderStroke(
                        width = if (selectedColor == color) 2.5.dp else 1.dp,
                        color = if (selectedColor == color) WinCyan else WinBorderSubtle
                    ),
                    modifier = Modifier
                        .size(22.dp)
                        .clickable { selectedColor = color }
                ) {}
            }
            Spacer(modifier = Modifier.weight(1f))
            listOf(5f to "S", 10f to "M", 18f to "L").forEach { (sizeVal, label) ->
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (brushWidth == sizeVal) WinBlue else Color(0xFF1E293B),
                    modifier = Modifier.clickable { brushWidth = sizeVal }
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            IconButton(
                onClick = { strokes.clear() },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = "Tozalash", tint = WinCrimson, modifier = Modifier.size(18.dp))
            }
            Button(
                onClick = {
                    val w = canvasSize.width.coerceAtLeast(200)
                    val h = canvasSize.height.coerceAtLeast(150)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val c = AndroidCanvas(bmp)
                    c.drawColor(android.graphics.Color.WHITE)
                    val paint = AndroidPaint().apply {
                        isAntiAlias = true
                        style = AndroidPaint.Style.STROKE
                        strokeCap = AndroidPaint.Cap.ROUND
                        strokeJoin = AndroidPaint.Join.ROUND
                    }
                    strokes.forEach { s ->
                        if (s.points.size >= 2) {
                            paint.color = s.color.toArgb()
                            paint.strokeWidth = s.widthPx
                            val p = AndroidPath()
                            p.moveTo(s.points[0].x, s.points[0].y)
                            for (i in 1 until s.points.size) {
                                p.lineTo(s.points[i].x, s.points[i].y)
                            }
                            c.drawPath(p, paint)
                        }
                    }
                    val out = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                    val fileName = "rasm_${System.currentTimeMillis() % 10000}.png"
                    viewModel.diskManager.writeBytesFile(VirtualDiskManager.PICTURES_WIN_PATH, fileName, out.toByteArray())
                    viewModel.refreshDiskStats()
                    viewModel.showToast("Rasm C:\\Users\\Foydalanuvchi\\Pictures\\$fileName ga saqlandi")
                },
                colors = ButtonDefaults.buttonColors(containerColor = WinBlue),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Icon(Icons.Filled.Save, contentDescription = "Saqlash", modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("PNG Saqlash", style = MaterialTheme.typography.labelMedium)
            }
        }
        HorizontalDivider(color = WinBorderSubtle)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
                .background(Color.White, RoundedCornerShape(6.dp))
                .onSizeChanged { canvasSize = it }
                .pointerInput(selectedColor, brushWidth) {
                    detectDragGestures(
                        onDragStart = { start ->
                            currentPoints = listOf(start)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            currentPoints = currentPoints + change.position
                        },
                        onDragEnd = {
                            if (currentPoints.isNotEmpty()) {
                                strokes.add(DrawStroke(currentPoints, selectedColor, brushWidth))
                                currentPoints = emptyList()
                            }
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                fun renderStroke(pts: List<Offset>, col: Color, width: Float) {
                    if (pts.size < 2) return
                    val path = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        for (i in 1 until pts.size) {
                            lineTo(pts[i].x, pts[i].y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = col,
                        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                strokes.forEach { s -> renderStroke(s.points, s.color, s.widthPx) }
                renderStroke(currentPoints, selectedColor, brushWidth)
            }
        }
    }
}
