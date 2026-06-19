package com.mttakao.resimemo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * 家計簿画面共通の金額色。
 * ダークテーマでは暗い緑を避け、背景上で読めるコントラストを確保する。
 */
object AmountColors {

    @Composable
    fun expenseAmountColor(): Color =
        if (isDarkTheme()) {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.98f)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
        }

    @Composable
    fun incomeAmountColor(): Color =
        if (isDarkTheme()) Color(0xFF7AE5BE) else LightIncomeAmount

    @Composable
    fun balancePositiveColor(): Color =
        if (isDarkTheme()) Color(0xFF8BF0A0) else LightBalancePositive

    @Composable
    fun balanceNegativeColor(): Color =
        if (isDarkTheme()) Color(0xFFFF8A80) else LightBalanceNegative

    @Composable
    fun adjustmentAmountColor(): Color =
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.92f)

    /** 明細件数などの補助テキスト */
    @Composable
    fun secondaryAmountColor(): Color =
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f)

    @Composable
    fun accentAmountColor(): Color =
        if (isDarkTheme()) MaterialTheme.colorScheme.primary else GreenPrimary

    @Composable
    fun isDarkTheme(): Boolean =
        MaterialTheme.colorScheme.background.luminance() < 0.5f
}
