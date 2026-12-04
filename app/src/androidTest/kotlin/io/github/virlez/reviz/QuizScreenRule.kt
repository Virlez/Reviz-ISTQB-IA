package io.github.virlez.reviz

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Assert.assertTrue
import org.junit.rules.TestRule

@OptIn(ExperimentalTestApi::class)
class QuizScreenRule private constructor(private val compose: ComposeTestRule) : TestRule by compose {
    constructor() : this(createEmptyComposeRule())

    fun select(answer: Int) {
        compose.onNodeWithTag("quiz-answer-$answer").performScrollTo().performClick()
    }

    fun awaitSelected(answer: Int) {
        val tag = hasTestTag("quiz-answer-$answer")
        val chosen = tag and (isOn() or isSelected())
        compose.waitUntilAtLeastOneExists(chosen, timeoutMillis = 25_000)
        compose.onNode(chosen).assertExists()
    }

    fun expect(text: String) {
        val node = hasText(text)
        compose.waitUntilAtLeastOneExists(node, timeoutMillis = 25_000)
        compose.onNode(node).assertIsDisplayed()
    }

    fun click(text: String) {
        val button = hasText(text) and hasClickAction() and isEnabled()
        compose.waitUntilAtLeastOneExists(button, timeoutMillis = 25_000)
        compose.onNode(button).performClick()
    }

    @JvmOverloads
    fun scrollAndClick(text: String, substring: Boolean = false) {
        val button = hasText(text, substring = substring) and hasClickAction() and isEnabled()
        compose.waitUntilAtLeastOneExists(button, timeoutMillis = 25_000)
        compose.onNode(button).performScrollTo().performClick()
    }

    fun scrollAndExpect(text: String, substring: Boolean) {
        val node = hasText(text, substring = substring)
        compose.waitUntilAtLeastOneExists(node, timeoutMillis = 25_000)
        compose.onNode(node).performScrollTo().assertIsDisplayed()
    }

    fun replaceSearch(text: String) {
        val field = hasSetTextAction()
        compose.waitUntilAtLeastOneExists(field, timeoutMillis = 25_000)
        compose.onNode(field).performTextReplacement(text)
    }

    fun assertClock() {
        val tag = hasTestTag("exam-clock")
        compose.waitUntilAtLeastOneExists(tag, timeoutMillis = 25_000)
        val clock = compose.onNode(tag).fetchSemanticsNode().config[SemanticsProperties.Text].single().text
        assertTrue("Chronomètre inattendu $clock", clock.matches(Regex("75:00|7[0-4]:[0-5][0-9]")))
    }
}
