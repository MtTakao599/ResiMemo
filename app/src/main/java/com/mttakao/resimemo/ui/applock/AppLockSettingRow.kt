package com.mttakao.resimemo.ui.applock

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.ui.components.InfoCard

@Composable
fun AppLockSettingRow(
    isEnabled: Boolean,
    onClick: () -> Unit
) {
    InfoCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "アプリロック",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "アプリ起動時にPINで保護します",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (isEnabled) "オン" else "オフ",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}
