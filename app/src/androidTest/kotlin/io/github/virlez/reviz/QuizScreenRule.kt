package io.github.virlez.reviz

import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.rules.TestRule

class QuizScreenRule private constructor(private val compose: ComposeTestRule) : TestRule by compose {
    constructor() : this(createEmptyComposeRule())

    fun select(answer: Int) {
        compose.onNodeWithTag("quiz-answer-$answer").performScrollTo().performClick()
    }

    fun assertSelected(answer: Int) {
        compose.onNodeWithTag("quiz-answer-$answer").assertIsOn()
    }
}
