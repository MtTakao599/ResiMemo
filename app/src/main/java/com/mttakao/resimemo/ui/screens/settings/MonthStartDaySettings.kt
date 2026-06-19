package com.mttakao.resimemo.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.domain.calendar.MonthlyPeriodCalculator
import com.mttakao.resimemo.ui.components.InfoCard

@Composable
fun MonthStartDaySettingRow(
    monthStartDay: Int,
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
                text = "月の開始日",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = formatMonthStartDayLabel(monthStartDay),
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "月別集計・CSV/PDF/Excel・固定費の対象期間に使います",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun MonthStartDayPickerDialog(
    selectedDay: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    val options = (MonthlyPeriodCalculator.MIN_MONTH_START_DAY..MonthlyPeriodCalculator.MAX_MONTH_START_DAY).toList()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("月の開始日を選択") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(options) { day ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(day) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = day == selectedDay,
                            onClick = { onSelect(day) }
                        )
                        Text(
                            text = formatMonthStartDayLabel(day),
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル")
            }
        }
    )
}

fun formatMonthStartDayLabel(day: Int): String = "毎月 ${day}日"
