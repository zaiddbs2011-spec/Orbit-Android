package dev.orbit.study

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import dev.orbit.study.data.*
import dev.orbit.study.timer.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w393dp-h852dp-xxhdpi")
class UiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun see(text:String) {
        compose.waitUntil(15000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }
    private fun tab(title:String) = compose.onNodeWithContentDescription(title).performClick()

    @Test fun launchNavigateAndEdit() {
        see("Start focus")
        tab("Tasks")
        see("Planner")
        compose.onNodeWithText("Subjects").performClick()
        compose.onNodeWithText("+  New subject").performClick()
        compose.onNode(hasSetTextAction() and (hasText("Subject name") or hasText("History"))).performTextInput("History")
        compose.onNodeWithText("Save subject").performScrollTo().performClick()
        see("History")
        compose.onNodeWithText("Edit").performClick()
        compose.onNode(hasSetTextAction() and (hasText("Subject name") or hasText("History"))).performTextReplacement("Geography")
        compose.onNodeWithText("Save subject").performScrollTo().performClick()
        see("Geography")
        tab("Insights")
        see("Your first data point")
        tab("Achievements")
        see("First Step")
        tab("Settings")
        see("Daily target")
        tab("Focus")
        see("Start focus")
    }
}
