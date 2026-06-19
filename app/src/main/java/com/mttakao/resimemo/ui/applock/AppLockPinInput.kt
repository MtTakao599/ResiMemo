package com.mttakao.resimemo.ui.applock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun PinDotsDisplay(
    enteredLength: Int,
    maxLength: Int = 6,
    modifier: Modifier = Modifier
) {
    Text(
        text = buildString {
            repeat(enteredLength.coerceAtMost(maxLength)) { append('●') }
            repeat((maxLength - enteredLength).coerceAtLeast(0)) { append('○') }
        },
        modifier = modifier.fillMaxWidth(),
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center
    )
}

@Composable
fun PinKeypad(
    onDigit: (Int) -> Unit,
    onDelete: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PinKeypadRow(digits = listOf(1, 2, 3), onDigit = onDigit)
        PinKeypadRow(digits = listOf(4, 5, 6), onDigit = onDigit)
        PinKeypadRow(digits = listOf(7, 8, 9), onDigit = onDigit)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier.weight(1f)
            ) {
                Text("消す")
            }
            OutlinedButton(
                onClick = { onDigit(0) },
                modifier = Modifier.weight(1f)
            ) {
                Text("0")
            }
            Button(
                onClick = onConfirm,
                enabled = confirmEnabled,
                modifier = Modifier.weight(1f)
            ) {
                Text("OK")
            }
        }
    }
}

@Composable
private fun PinKeypadRow(
    digits: List<Int>,
    onDigit: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        digits.forEach { digit ->
            OutlinedButton(
                onClick = { onDigit(digit) },
                modifier = Modifier.weight(1f)
            ) {
                Text(digit.toString())
            }
        }
    }
}

fun appendPinDigit(current: String, digit: Int): String? {
    if (digit !in 0..9) return null
    val next = current + digit
    return if (next.length <= 6) next else null
}

fun deletePinDigit(current: String): String =
    if (current.isEmpty()) "" else current.dropLast(1)
