package com.mttakao.resimemo.ui.screens.summary

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.mttakao.resimemo.ui.theme.AmountColors

/**
 * 月別集計画面専用の意味的カラー。
 * ダークテーマでも読みやすいコントラストを確保する。
 */
object MonthlySummaryColors {

    @Composable
    fun sectionTitle(): Color = MaterialTheme.colorScheme.onSurface

    @Composable
    fun cardTitle(): Color = MaterialTheme.colorScheme.onSurface

    @Composable
    fun cardSubtitle(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)

    @Composable
    fun bodyLabel(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.94f)

    @Composable
    fun caption(): Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.92f)

    @Composable
    fun chartAxisLabel(): Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.95f)

    @Composable
    fun cardBackground(): Color = MaterialTheme.colorScheme.surface

    @Composable
    fun cardBorder(): Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)

    /** 支出・店舗金額などのメイン金額（アクセント用途） */
    @Composable
    fun primaryAmount(): Color = AmountColors.accentAmountColor()

    @Composable
    fun secondaryAmount(): Color = AmountColors.secondaryAmountColor()

    @Composable
    fun incomeAmount(): Color = AmountColors.incomeAmountColor()

    @Composable
    fun expenseAmount(): Color = AmountColors.expenseAmountColor()

    @Composable
    fun balancePositive(): Color = AmountColors.balancePositiveColor()

    @Composable
    fun balanceNegative(): Color = AmountColors.balanceNegativeColor()

    @Composable
    fun adjustmentAmount(): Color = AmountColors.adjustmentAmountColor()

    @Composable
    fun interactiveIcon(): Color = MaterialTheme.colorScheme.primary

    @Composable
    fun divider(): Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    @Composable
    fun barTrack(): Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)

    @Composable
    fun barFill(): Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)

    @Composable
    fun barFillHighlight(): Color = MaterialTheme.colorScheme.primary

    @Composable
    fun rowHighlight(): Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)

    @Composable
    fun exportButtonContent(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.96f)
}

enum class SummaryAmountEmphasis {
    Hero,
    Primary,
    Secondary,
    Income,
    Expense,
    BalancePositive,
    BalanceNegative,
    Adjustment
}
