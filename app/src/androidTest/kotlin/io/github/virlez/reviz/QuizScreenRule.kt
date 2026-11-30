package io.github.virlez.reviz

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import org.junit.rules.TestRule

@OptIn(ExperimentalTestApi::class)
class QuizScreenRule private constructor(private val compose: ComposeTestRule) : TestRule by compose {
    constructor() : this(createEmptyComposeRule())

    fun select(answer: Int) {
        compose.onNodeWithTag("quiz-answer-$answer").performScrollTo().performClick()
    }

    fun assertSelected(answer: Int) {
        compose.onNodeWithTag("quiz-answer-$answer").assertIsOn()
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
}
