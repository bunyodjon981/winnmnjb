package com.example.ui.windows

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.WinBlue
import com.example.ui.theme.WinCyan
import com.example.ui.theme.WinMicaCard
import com.example.ui.theme.WinTextPrimary
import com.example.ui.theme.WinTextSecondary

@Composable
fun CalculatorWindowContent() {
    var display by remember { mutableStateOf("0") }
    var expressionText by remember { mutableStateOf("") }
    var firstOperand by remember { mutableStateOf<Double?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var resetOnNextDigit by remember { mutableStateOf(false) }

    fun formatNum(value: Double): String {
        return if (value % 1.0 == 0.0 && value in -1e12..1e12) {
            value.toLong().toString()
        } else {
            String.format("%.6f", value).trimEnd('0').trimEnd('.')
        }
    }

    fun calculate(a: Double, b: Double, op: String): Double = when (op) {
        "+" -> a + b
        "-" -> a - b
        "×" -> a * b
        "÷" -> if (b == 0.0) Double.NaN else a / b
        else -> b
    }

    fun onKey(key: String) {
        when (key) {
            "C" -> {
                display = "0"
                expressionText = ""
                firstOperand = null
                pendingOp = null
                resetOnNextDigit = false
            }
            "⌫" -> {
                display = if (display.length > 1) display.dropLast(1) else "0"
            }
            "+", "-", "×", "÷" -> {
                val cur = display.toDoubleOrNull() ?: 0.0
                if (firstOperand != null && pendingOp != null && !resetOnNextDigit) {
                    val res = calculate(firstOperand!!, cur, pendingOp!!)
                    firstOperand = res
                    display = if (res.isNaN()) "Xato" else formatNum(res)
                } else {
                    firstOperand = cur
                }
                pendingOp = key
                expressionText = "${formatNum(firstOperand ?: 0.0)} $key"
                resetOnNextDigit = true
            }
            "=" -> {
                val cur = display.toDoubleOrNull() ?: 0.0
                if (firstOperand != null && pendingOp != null) {
                    val res = calculate(firstOperand!!, cur, pendingOp!!)
                    expressionText = "${formatNum(firstOperand!!)} $pendingOp ${formatNum(cur)} ="
                    display = if (res.isNaN()) "0 ga bo'lib bo'lmaydi" else formatNum(res)
                    firstOperand = null
                    pendingOp = null
                    resetOnNextDigit = true
                }
            }
            "." -> {
                if (resetOnNextDigit) {
                    display = "0."
                    resetOnNextDigit = false
                } else if (!display.contains(".")) {
                    display += "."
                }
            }
            "±" -> {
                val v = display.toDoubleOrNull() ?: 0.0
                display = formatNum(-v)
            }
            else -> {
                if (resetOnNextDigit || display == "0" || display == "Xato") {
                    display = key
                    resetOnNextDigit = false
                } else if (display.length < 14) {
                    display += key
                }
            }
        }
    }

    val rows = listOf(
        listOf("C", "⌫", "±", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "=")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C1423))
            .padding(10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = expressionText,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = WinTextSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = display,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = WinTextPrimary,
                textAlign = TextAlign.End,
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    row.forEach { key ->
                        val weight = if (key == "0") 2f else 1f
                        val bgColor = when (key) {
                            "=" -> WinBlue
                            "÷", "×", "-", "+" -> Color(0xFF1F3352)
                            "C", "⌫", "±" -> Color(0xFF182236)
                            else -> WinMicaCard
                        }
                        val txtColor = if (key in listOf("÷", "×", "-", "+")) WinCyan else Color.White
                        Surface(
                            modifier = Modifier
                                .weight(weight)
                                .fillMaxHeight()
                                .clickable { onKey(key) },
                            shape = RoundedCornerShape(8.dp),
                            color = bgColor
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = txtColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
