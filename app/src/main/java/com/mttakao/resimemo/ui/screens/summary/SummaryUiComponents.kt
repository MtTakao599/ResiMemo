package com.mttakao.resimemo.ui.screens.summary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.ui.components.AmountText
import com.mttakao.resimemo.util.CurrencyUtils

@Composable
fun SummarySectionTitle(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier.padding(bottom = 4.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MonthlySummaryColors.sectionTitle()
    )
}

@Composable
fun SummarySecondarySectionTitle(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier.padding(top = 4.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MonthlySummaryColors.cardSubtitle()
    )
}

@Composable
fun SummaryCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MonthlySummaryColors.cardBackground()
        ),
        border = BorderStroke(1.dp, MonthlySummaryColors.cardBorder()),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun SummaryCardTitle(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MonthlySummaryColors.cardTitle()
    )
}

@Composable
fun SummaryCaptionText(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MonthlySummaryColors.caption()
    )
}

@Composable
fun SummaryBodyLabel(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium
) {
    Text(
        text = text,
        modifier = modifier,
        style = style,
        color = MonthlySummaryColors.bodyLabel()
    )
}

@Composable
fun SummaryAmountText(
    amount: Int,
    modifier: Modifier = Modifier,
    emphasis: SummaryAmountEmphasis = SummaryAmountEmphasis.Primary,
    style: TextStyle = MaterialTheme.typography.bodyMedium
) {
    val color = when (emphasis) {
        SummaryAmountEmphasis.Income -> MonthlySummaryColors.incomeAmount()
        SummaryAmountEmphasis.Expense -> MonthlySummaryColors.expenseAmount()
        SummaryAmountEmphasis.BalancePositive -> MonthlySummaryColors.balancePositive()
        SummaryAmountEmphasis.BalanceNegative -> MonthlySummaryColors.balanceNegative()
        SummaryAmountEmphasis.Adjustment -> MonthlySummaryColors.adjustmentAmount()
        SummaryAmountEmphasis.Hero -> MonthlySummaryColors.primaryAmount()
        SummaryAmountEmphasis.Primary -> MonthlySummaryColors.primaryAmount()
        SummaryAmountEmphasis.Secondary -> MonthlySummaryColors.secondaryAmount()
    }
    val weightedStyle = when (emphasis) {
        SummaryAmountEmphasis.Hero -> style.copy(fontWeight = FontWeight.Bold)
        SummaryAmountEmphasis.Primary,
        SummaryAmountEmphasis.Income,
        SummaryAmountEmphasis.Expense -> style.copy(fontWeight = FontWeight.SemiBold)
        SummaryAmountEmphasis.BalancePositive,
        SummaryAmountEmphasis.BalanceNegative -> style.copy(fontWeight = FontWeight.Bold)
        SummaryAmountEmphasis.Secondary,
        SummaryAmountEmphasis.Adjustment -> style
    }
    AmountText(
        amount = amount,
        modifier = modifier,
        style = weightedStyle,
        color = color
    )
}

@Composable
fun SummaryMetricRow(
    label: String,
    amount: Int,
    modifier: Modifier = Modifier,
    emphasis: SummaryAmountEmphasis = SummaryAmountEmphasis.Primary,
    amountStyle: TextStyle = MaterialTheme.typography.bodyMedium
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SummaryBodyLabel(text = label)
        SummaryAmountText(amount = amount, emphasis = emphasis, style = amountStyle)
    }
}

@Composable
fun SummaryLabelValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SummaryBodyLabel(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MonthlySummaryColors.bodyLabel()
        )
    }
}

@Composable
fun SummaryCardDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        color = MonthlySummaryColors.divider()
    )
}

@Composable
fun SummaryEmptyMessage(
    text: String = "データがありません",
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MonthlySummaryColors.caption()
    )
}

@Composable
fun SummaryBalanceRow(
    balance: Int,
    modifier: Modifier = Modifier
) {
    val emphasis = if (balance >= 0) {
        SummaryAmountEmphasis.BalancePositive
    } else {
        SummaryAmountEmphasis.BalanceNegative
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "収支",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MonthlySummaryColors.bodyLabel()
        )
        Text(
            text = CurrencyUtils.formatSignedYen(balance),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = when (emphasis) {
                SummaryAmountEmphasis.BalancePositive -> MonthlySummaryColors.balancePositive()
                else -> MonthlySummaryColors.balanceNegative()
            }
        )
    }
}

@Composable
fun SummaryExportCard(
    isExporting: Boolean,
    onExportReceiptsCsv: () -> Unit,
    onExportItemsCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit,
    modifier: Modifier = Modifier
) {
    SummaryCard(modifier = modifier) {
        SummarySectionTitle(text = "出力")
        Text(
            text = "Excel出力は集計・確認用です。データ移行にはバックアップ・復元を使用してください。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onExportExcel,
                enabled = !isExporting,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("集計Excel出力", color = MonthlySummaryColors.exportButtonContent())
            }
            OutlinedButton(
                onClick = onExportReceiptsCsv,
                enabled = !isExporting,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("CSV出力", color = MonthlySummaryColors.exportButtonContent())
            }
            OutlinedButton(
                onClick = onExportItemsCsv,
                enabled = !isExporting,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("明細CSV出力", color = MonthlySummaryColors.exportButtonContent())
            }
            OutlinedButton(
                onClick = onExportPdf,
                enabled = !isExporting,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("PDF出力", color = MonthlySummaryColors.exportButtonContent())
            }
        }
    }
}

@Composable
fun formatAmountYen(amount: Int): String = CurrencyUtils.formatYen(amount)
