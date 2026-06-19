package com.mttakao.resimemo.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.domain.receipt.ReceiptTotalCheckPattern
import com.mttakao.resimemo.domain.receipt.ReceiptTotalCheckResult
import com.mttakao.resimemo.util.CurrencyUtils

@Composable
fun ReceiptTotalCheckCard(
    result: ReceiptTotalCheckResult,
    title: String = "合計チェック",
    modifier: Modifier = Modifier
) {
    InfoCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)

            if (result.pattern != ReceiptTotalCheckPattern.NO_ITEMS) {
                LabelValueRow(
                    label = "明細合計",
                    value = CurrencyUtils.formatYen(result.itemSum)
                )
                if (result.taxAmount != null) {
                    LabelValueRow(
                        label = result.taxLabel,
                        value = CurrencyUtils.formatYen(result.taxAmount)
                    )
                }
                LabelValueRow(
                    label = "税込合計",
                    value = result.totalAmount?.let(CurrencyUtils::formatYen) ?: "—"
                )
            }

            if (result.pattern == ReceiptTotalCheckPattern.MISMATCH && result.difference != null) {
                LabelValueRow(
                    label = "差額",
                    value = CurrencyUtils.formatYen(result.difference)
                )
            }

            if (result.hasMissingItemAmounts) {
                Text(
                    text = "金額未入力の明細があります（${result.missingItemAmountCount}件）",
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            ReceiptTotalCheckStatusRow(result = result)
        }
    }
}

@Composable
fun ReceiptTotalCheckStatusRow(result: ReceiptTotalCheckResult) {
    val isOk = result.isOk
    val tint = if (isOk) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.error
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (isOk) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = tint
        )
        Text(
            text = result.message,
            color = tint,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
fun ReceiptTotalCheckSummary(
    result: ReceiptTotalCheckResult,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (result.pattern != ReceiptTotalCheckPattern.NO_ITEMS) {
            SummaryRow("明細合計", CurrencyUtils.formatYen(result.itemSum))
            result.taxAmount?.let { tax ->
                SummaryRow(result.taxLabel, CurrencyUtils.formatYen(tax))
            }
            result.totalAmount?.let { total ->
                SummaryRow("税込合計", CurrencyUtils.formatYen(total))
            }
            if (result.pattern == ReceiptTotalCheckPattern.MISMATCH && result.difference != null) {
                SummaryRow("差額", CurrencyUtils.formatYen(result.difference))
            }
        }
        ReceiptTotalCheckStatusRow(result = result)
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}
