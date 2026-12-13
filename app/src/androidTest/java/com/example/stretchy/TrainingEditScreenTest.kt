package com.example.stretchy

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.stretchy.design.components.StretchingTheme
import com.example.stretchy.design.components.TrainingEditScreen
import com.example.stretchy.ui.screen.ExerciseWidgetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrainingEditScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun cupReturnsWhenSwitchingToExerciseTimeOnEitherRow() {
        showEditor()

        tapFirstCup()
        assertFirstBreakOpen()
        compose.onNodeWithText("31s").performTouchInput { click() }
        assertBreakClosed()
        slider().assertIsDisplayed()

        tapFirstCup()
        compose.onNodeWithText("42s").performTouchInput { click() }
        assertBreakClosed()
        slider().assertIsDisplayed()
    }

    @Test
    fun outsideTapClosesPanelAndOtherCupOpensItsOwnPanel() {
        showEditor()

        tapFirstCup()
        compose.onRoot().performTouchInput { click(Offset(4f, center.y)) }
        assertBreakClosed()

        tapFirstCup()
        compose.onNodeWithText("Second exercise").performTouchInput { click() }
        assertBreakClosed()

        tapFirstCup()
        compose.onNodeWithContentDescription("Break, resume manually").performTouchInput { click() }
        compose.onNodeWithText("Edit Break").assertIsDisplayed()
        firstCup().assertIsDisplayed()
        compose.onNodeWithContentDescription("Break, resume manually").assertDoesNotExist()
    }

    @Test
    fun tappingBlankSpaceBelowShortListClosesEitherPanel() {
        showEditor()
        tapFirstCup()
        tapBelowList()
        assertBreakClosed()

        compose.onNodeWithText("31s").performTouchInput { click() }
        slider().assertIsDisplayed()
        tapBelowList()
        slider().assertDoesNotExist()
        firstCup().assertIsDisplayed()
    }

    @Test
    fun presetsAndNoBreakShareOneRowAndSelectionStyle() {
        showEditor()
        tapFirstCup()
        assertFirstBreakOpen()
        val presets = listOf("5s", "10s", "15s", "30s", "60s").map { compose.onNodeWithText(it) }
        val noBreak = compose.onNodeWithContentDescription("No break")
        val options = presets + noBreak
        val centers = options.map {
            it.assertIsDisplayed().assertIsNotSelected().fetchSemanticsNode().boundsInRoot.center
        }
        assertTrue(centers.zipWithNext().all { (left, right) -> left.x < right.x && left.y == right.y })
        val chipIntervals = centers.zipWithNext { left, right -> right.x - left.x }
        assertTrue(chipIntervals.max() - chipIntervals.min() <= 1f)

        val selectedPreset = compose.onNodeWithText("15s")
        selectedPreset.performClick()
        selectedPreset.assertIsSelected()
        val preset = selectedPreset.captureToImage().toPixelMap()
        val blue = preset[preset.width / 2, preset.height / 8]
        assertTrue(blue.blue > blue.red && blue.blue > blue.green)

        noBreak.performClick()
        selectedPreset.assertIsNotSelected()
        noBreak.assertIsSelected()
        val cup = noBreak.captureToImage().toPixelMap()
        val cupBlue = cup[cup.width / 2, cup.height / 8]
        val channelTolerance = 1.01f / 255f
        assertEquals(blue.red, cupBlue.red, channelTolerance)
        assertEquals(blue.green, cupBlue.green, channelTolerance)
        assertEquals(blue.blue, cupBlue.blue, channelTolerance)
        assertFirstBreakOpen()

        for (seconds in listOf(37f, 1f)) {
            slider().performSemanticsAction(SemanticsActions.SetProgress) { it(seconds) }
            assertEquals(seconds, slider().fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current)
            options.forEach { it.assertIsNotSelected() }
        }

        slider().performTouchInput { click(Offset(width * 0.75f, center.y)) }
        val adjustedTime = slider().fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current.toInt()
        assertTrue(adjustedTime > 37)
        assertFirstBreakOpen()
        tapBelowList()
        compose.onNode(hasContentDescription("Timed break") and hasText("${adjustedTime}s")).assertIsDisplayed()
    }

    @Test
    fun narrowEditorScrollsPresetsAndKeepsNoBreakVisible() {
        showEditor(narrow = true)
        tapFirstCup()
        val noBreak = compose.onNodeWithContentDescription("No break")
        val cupCenter = noBreak.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.center
        compose.onNodeWithText("5s").performTouchInput { click() }.assertIsSelected()
        compose.onNodeWithText("10s").performTouchInput { click() }.assertIsSelected()
        compose.onNodeWithText("15s").performTouchInput { click() }.assertIsSelected()
        compose.onNodeWithText("60s").assertIsNotDisplayed()
        val presetCenter = compose.onNodeWithText("10s").fetchSemanticsNode().boundsInRoot.center
        compose.onRoot().performTouchInput { swipe(presetCenter, Offset(4f, presetCenter.y)) }
        compose.onNodeWithText("30s").performTouchInput { click() }.assertIsSelected()
        compose.onNodeWithText("60s").performTouchInput { click() }.assertIsSelected()
        assertEquals(cupCenter, noBreak.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.center)
        noBreak.performTouchInput { click() }.assertIsSelected()
    }

    @Test
    fun scrollingOutsideTheCardKeepsTheBreakOpen() {
        showEditor(additionalRows = 10)
        tapFirstCup()
        compose.onRoot().performTouchInput {
            swipeUp(startY = center.y + 120f, endY = center.y)
        }
        assertFirstBreakOpen()
    }

    private fun showEditor(additionalRows: Int = 0, narrow: Boolean = false) {
        compose.setContent {
            var exercises by remember {
                mutableStateOf(
                    listOf(
                        ExerciseWidgetState(id = 1, title = "First exercise", selectedTimeSeconds = 31, breakTimeSeconds = 23),
                        ExerciseWidgetState(id = 2, title = "Second exercise", selectedTimeSeconds = 42, breakTimeSeconds = 0)
                    ) + List(additionalRows) { ExerciseWidgetState(id = it + 3, title = "Exercise ${it + 3}") }
                )
            }
            StretchingTheme {
                TrainingEditScreen(
                    modifier = if (narrow) Modifier.width(280.dp) else Modifier,
                    exercises = exercises,
                    onExerciseStateChange = { key, updated ->
                        exercises = exercises.map { if (it.rowKey == key) updated else it }
                    }
                )
            }
        }
    }

    private fun firstCup() = compose.onNode(hasContentDescription("Timed break") and hasText("23s"))

    private fun slider() = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))

    private fun tapFirstCup() = firstCup().performTouchInput { click() }

    private fun tapBelowList() {
        compose.onRoot().performTouchInput { click(Offset(center.x, height * 0.85f)) }
    }

    private fun assertFirstBreakOpen() {
        compose.onNodeWithText("Edit Break").assertIsDisplayed()
        firstCup().assertDoesNotExist()
        compose.onNodeWithContentDescription("Break, resume manually").assertIsDisplayed()
    }

    private fun assertBreakClosed() {
        compose.onNodeWithText("Edit Break").assertDoesNotExist()
        firstCup().assertIsDisplayed()
    }
}
