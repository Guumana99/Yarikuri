package com.studioguu.nenkanyarikuri.ui

import android.app.Application
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.MonthPeriod
import com.studioguu.nenkanyarikuri.domain.MonthRule
import com.studioguu.nenkanyarikuri.ui.common.MonthStepper
import com.studioguu.nenkanyarikuri.ui.common.Stepper
import com.studioguu.nenkanyarikuri.ui.common.canMove
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The years the screens move across end at 2000 and 2100; the arrows there are dimmed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp")
class YearLimitTest {
    @get:Rule
    val compose = createComposeRule()

    private val period = MonthPeriod(MonthRule())

    @Test
    fun monthsMoveAcrossTheEdgesOfTheYearsOnlyWithinTheRange() {
        assertTrue(BudgetMonth(2000, 2).canMove(-1))
        assertFalse(BudgetMonth(2000, 1).canMove(-1))
        assertTrue(BudgetMonth(2000, 1).canMove(1))
        assertTrue(BudgetMonth(2100, 11).canMove(1))
        assertFalse(BudgetMonth(2100, 12).canMove(1))
        assertTrue(BudgetMonth(2100, 12).canMove(-1))
    }

    @Test
    fun theMonthArrowsAreDimmedAtTheFirstAndLastMonth() {
        compose.setContent { YarikuriTheme { MonthStepper(period, BudgetMonth(2000, 1), {}, {}) } }
        compose.onNodeWithContentDescription("前の月").assertIsNotEnabled()
        compose.onNodeWithContentDescription("次の月").assertIsEnabled()
    }

    @Test
    fun theMonthArrowsAreDimmedAtTheLastMonth() {
        compose.setContent { YarikuriTheme { MonthStepper(period, BudgetMonth(2100, 12), {}, {}) } }
        compose.onNodeWithContentDescription("次の月").assertIsNotEnabled()
        compose.onNodeWithContentDescription("前の月").assertIsEnabled()
    }

    @Test
    fun theYearArrowsFollowWhatTheyAreTold() {
        compose.setContent {
            YarikuriTheme {
                Stepper("2100年", null, "前の年", "次の年", {}, {}, canPrevious = true, canNext = false)
            }
        }
        compose.onNodeWithContentDescription("次の年").assertIsNotEnabled()
        compose.onNodeWithContentDescription("前の年").assertIsEnabled()
    }
}
