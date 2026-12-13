package com.example.stretchy

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.stretchy.database.AppDatabase
import com.example.stretchy.database.data.ActivityType
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.design.components.StretchingTheme
import com.example.stretchy.features.createtraining.domain.BreakManagementUseCase
import com.example.stretchy.features.createtraining.ui.CreateOrEditTrainingViewModel
import com.example.stretchy.features.createtraining.ui.composable.NewTrainingEditScreen
import com.example.stretchy.features.createtraining.ui.data.AutomaticBreakPreferences
import com.example.stretchy.features.domain.usecases.CreateTrainingDomainUseCase
import com.example.stretchy.features.domain.usecases.EditTrainingDomainUseCase
import com.example.stretchy.features.domain.usecases.FetchTrainingDomainUseCase
import com.example.stretchy.repository.Activity
import com.example.stretchy.repository.RepositoryImpl
import com.example.stretchy.repository.TrainingWithActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExerciseDeletionTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun deletingAnExerciseRefreshesSavedRoutineAndDraft() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = RepositoryImpl(database)
            val trainingId = runBlocking {
                repository.addTrainingWithActivities(
                    TrainingWithActivity(
                        name = "Saved routine",
                        trainingType = TrainingType.STRETCH,
                        finished = true,
                        activities = listOf(
                            Activity("Repeated", 0, 31, ActivityType.STRETCH),
                            Activity("", 1, 11, ActivityType.BREAK),
                            Activity("Repeated", 2, 42, ActivityType.STRETCH),
                            Activity("", 3, 23, ActivityType.BREAK),
                            Activity("Last exercise", 4, 53, ActivityType.STRETCH),
                            Activity("", 5, 37, ActivityType.BREAK)
                        )
                    )
                )
                repository.getTrainingsWithActivities().single().id
            }
            compose.setContent {
                val navigation = rememberNavController()
                StretchingTheme {
                    NavHost(navigation, startDestination = "routines") {
                        composable("routines") {
                            TextButton(onClick = { navigation.navigate("editor") }) { Text("Open routine") }
                        }
                        composable("editor") {
                            val editor = viewModel<CreateOrEditTrainingViewModel> {
                                CreateOrEditTrainingViewModel(
                                    BreakManagementUseCase(repository), FetchTrainingDomainUseCase(repository),
                                    CreateTrainingDomainUseCase(repository), EditTrainingDomainUseCase(repository),
                                    AutomaticBreakPreferences(context), SavedStateHandle(mapOf("id" to trainingId.toString()))
                                )
                            }
                            NewTrainingEditScreen(navigation, editor)
                        }
                    }
                }
            }

            openRoutineWithSummary("3 exercises")
            requestDeletion("42s")
            compose.onNodeWithText("Cancel").performClick()
            compose.onAllNodes(hasText("Repeated")).assertCountEquals(2)

            requestDeletion("42s")
            compose.onNodeWithText("Delete").performClick()
            compose.onNodeWithText("2 exercises", substring = true).assertIsDisplayed()
            compose.onAllNodes(hasText("Repeated")).assertCountEquals(1)
            compose.onNodeWithText("42s").assertDoesNotExist()
            compose.onNodeWithText("23s").assertDoesNotExist()
            compose.onNodeWithText("11s").assertIsDisplayed()
            compose.onNodeWithText("37s").assertIsDisplayed()
            compose.onNodeWithText("3", useUnmergedTree = true).assertDoesNotExist()
            compose.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
            compose.onNode(hasContentDescription("Timed break") and hasText("11s")).performClick()
            compose.onNodeWithText("15s").performClick()
            compose.onNode(hasContentDescription("Timed break") and hasText("37s")).performClick()
            compose.onNodeWithContentDescription("No break").performClick()
            compose.onNodeWithText("Save").performClick()

            openRoutineWithSummary("2 exercises")
            assertTrue(runBlocking { repository.getTrainingWithActivitiesById(trainingId).finished })
            compose.onNodeWithText("42s").assertDoesNotExist()
            compose.onNode(hasContentDescription("Timed break") and hasText("15s")).assertIsDisplayed()
            compose.onNodeWithContentDescription("No break").assertIsDisplayed()
            compose.onNodeWithText("37s").assertDoesNotExist()
            requestDeletion("53s")
            compose.onNodeWithText("Delete").performClick()
            compose.onNodeWithText("1 exercises", substring = true).assertIsDisplayed()
            compose.onNodeWithText("Save").performClick()
            compose.onNodeWithText("Add at least two exercises to save this stretching routine.").assertIsDisplayed()
            compose.onNodeWithContentDescription("Back").performClick()

            openRoutineWithSummary("1 exercises")
            assertFalse(runBlocking { repository.getTrainingWithActivitiesById(trainingId).finished })
            compose.onNodeWithText("Last exercise").assertDoesNotExist()
            compose.onNodeWithText("37s").assertDoesNotExist()
            compose.onNodeWithText("15s").assertIsDisplayed()
        } finally {
            database.close()
        }
    }

    private fun openRoutineWithSummary(summary: String) {
        waitForText("Open routine")
        compose.onNodeWithText("Open routine").performClick()
        waitForText(summary, substring = true)
    }

    private fun waitForText(text: String, substring: Boolean = false) {
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun requestDeletion(exerciseTime: String) {
        compose.onNodeWithText(exerciseTime).performTouchInput { swipeLeft() }
        compose.onNodeWithText("Delete Exercise").assertIsDisplayed()
    }
}
