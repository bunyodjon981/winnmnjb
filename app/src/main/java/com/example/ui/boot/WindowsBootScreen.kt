package com.example.ui.boot

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.model.WinArch
import com.example.ui.theme.WinBlue
import com.example.ui.theme.WinCyan
import com.example.ui.theme.WinTextPrimary
import com.example.ui.theme.WinTextSecondary
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WindowsBootScreen(arch: WinArch) {
    var revealed by remember { mutableStateOf(false) }
    var stageStep by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        revealed = true
        delay(650L)
        stageStep = 1
        delay(750L)
        stageStep = 2
    }

    val logoAlpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "logoAlpha"
    )
    val logoScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.72f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "logoScale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "bootSpinner")
    val spinnerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle"
    )

    val statusText = when (stageStep) {
        0 -> "Windows ${arch.titleUz} yadrosi ishga tushmoqda..."
        1 -> "128 GB Mahalliy Disk (C:) va PE .EXE tizimi ulanmoqda..."
        else -> "Ko'p oynali ish stoli tayyorlanmoqda..."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0A1D3B), Color(0xFF030712), Color.Black)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            // Luminous 4-pane Windows Logo drawn via Canvas
            Canvas(
                modifier = Modifier.size((96 * logoScale).dp)
            ) {
                val gap = size.width * 0.08f
                val paneSize = (size.width - gap) / 2f
                val radius = CornerRadius(paneSize * 0.14f, paneSize * 0.14f)

                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF38BDF8).copy(alpha = logoAlpha), WinBlue.copy(alpha = logoAlpha))
                    ),
                    topLeft = Offset(0f, 0f),
                    size = Size(paneSize, paneSize),
                    cornerRadius = radius
                )
                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF60A5FA).copy(alpha = logoAlpha), Color(0xFF2563EB).copy(alpha = logoAlpha))
                    ),
                    topLeft = Offset(paneSize + gap, 0f),
                    size = Size(paneSize, paneSize),
                    cornerRadius = radius
                )
                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF0EA5E9).copy(alpha = logoAlpha), Color(0xFF0284C7).copy(alpha = logoAlpha))
                    ),
                    topLeft = Offset(0f, paneSize + gap),
                    size = Size(paneSize, paneSize),
                    cornerRadius = radius
                )
                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF22D3EE).copy(alpha = logoAlpha), Color(0xFF0078D4).copy(alpha = logoAlpha))
                    ),
                    topLeft = Offset(paneSize + gap, paneSize + gap),
                    size = Size(paneSize, paneSize),
                    cornerRadius = radius
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "WinDesk",
                    style = MaterialTheme.typography.headlineMedium,
                    color = WinTextPrimary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = WinBlue.copy(alpha = 0.28f)
                ) {
                    Text(
                        text = arch.titleUz,
                        style = MaterialTheme.typography.labelMedium,
                        color = WinCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Orbiting Windows boot spinner dots
            Canvas(modifier = Modifier.size(44.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val orbitRadius = size.minDimension * 0.38f
                rotate(spinnerAngle, pivot = center) {
                    for (i in 0 until 6) {
                        val angleRad = Math.toRadians((i * 42).toDouble())
                        val x = center.x + (orbitRadius * cos(angleRad)).toFloat()
                        val y = center.y + (orbitRadius * sin(angleRad)).toFloat()
                        val dotAlpha = 1f - (i * 0.14f)
                        val dotRadius = (3.4f - i * 0.3f).dp.toPx()
                        drawCircle(
                            color = WinCyan.copy(alpha = dotAlpha.coerceIn(0.15f, 1f)),
                            radius = dotRadius,
                            center = Offset(x, y)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = WinTextSecondary
            )
        }
    }
}
