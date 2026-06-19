package com.mttakao.resimemo.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AmountColorsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lightTheme_amountColors_areDistinctAndReadable() {
        var income = Color.Unspecified
        var expense = Color.Unspecified
        var positive = Color.Unspecified
        var negative = Color.Unspecified
        var secondary = Color.Unspecified

        composeRule.setContent {
            ResiMemoTheme(darkTheme = false) {
                income = AmountColors.incomeAmountColor()
                expense = AmountColors.expenseAmountColor()
                positive = AmountColors.balancePositiveColor()
                negative = AmountColors.balanceNegativeColor()
                secondary = AmountColors.secondaryAmountColor()
            }
        }

        assertTrue(income.green > income.red)
        assertTrue(expense.red <= expense.green)
        assertTrue(positive.green > positive.blue)
        assertTrue(negative.red > negative.green)
        assertNotEquals(income, expense)
        assertNotEquals(positive, negative)
        assertTrue(secondary.alpha > 0f)
    }

    @Test
    fun darkTheme_amountColors_areDistinctAndReadable() {
        var income = Color.Unspecified
        var expense = Color.Unspecified
        var positive = Color.Unspecified
        var negative = Color.Unspecified

        composeRule.setContent {
            ResiMemoTheme(darkTheme = true) {
                income = AmountColors.incomeAmountColor()
                expense = AmountColors.expenseAmountColor()
                positive = AmountColors.balancePositiveColor()
                negative = AmountColors.balanceNegativeColor()
            }
        }

        assertTrue(income.green > 0.5f)
        assertTrue(expense.red > 0.5f)
        assertTrue(positive.green > positive.red)
        assertTrue(negative.red > negative.green)
        assertNotEquals(income, expense)
    }

    @Test
    fun isDarkTheme_trueWhenDarkSchemeApplied() {
        var darkFlag = false
        composeRule.setContent {
            ResiMemoTheme(darkTheme = true) {
                darkFlag = AmountColors.isDarkTheme()
            }
        }
        assertTrue(darkFlag)
    }

    @Test
    fun isDarkTheme_falseWhenLightSchemeApplied() {
        var darkFlag = true
        composeRule.setContent {
            ResiMemoTheme(darkTheme = false) {
                darkFlag = AmountColors.isDarkTheme()
            }
        }
        assertEquals(false, darkFlag)
    }
}
