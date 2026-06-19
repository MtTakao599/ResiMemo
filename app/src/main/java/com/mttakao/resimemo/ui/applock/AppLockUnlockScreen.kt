package com.mttakao.resimemo.ui.applock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.domain.security.PinValidator
import com.mttakao.resimemo.ui.components.ResiMemoScaffold

@Composable
fun AppLockUnlockScreen(
    onUnlock: (String) -> Boolean
) {
    var pin by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    ResiMemoScaffold(
        title = "ロック解除",
        onNavigateUp = null
    ) { paddingModifier ->
        Column(
            modifier = paddingModifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text(
                text = "レシメモ",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "PINを入力してください",
                style = MaterialTheme.typography.titleMedium
            )
            PinDotsDisplay(enteredLength = pin.length)
            errorMessage?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            PinKeypad(
                onDigit = { digit ->
                    appendPinDigit(pin, digit)?.let { pin = it }
                    errorMessage = null
                },
                onDelete = {
                    pin = deletePinDigit(pin)
                    errorMessage = null
                },
                onConfirm = {
                    if (!PinValidator.isComplete(pin)) {
                        errorMessage = PinValidator.validateForSubmit(pin) ?: "PINを入力してください"
                        return@PinKeypad
                    }
                    if (onUnlock(pin)) {
                        pin = ""
                        errorMessage = null
                    } else {
                        errorMessage = "PINが違います"
                        pin = ""
                    }
                },
                confirmEnabled = pin.isNotEmpty()
            )
        }
    }
}
