package io.github.virlez.reviz

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertTrue
import org.junit.rules.TestRule

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class QuizScreenRule private constructor(private val compose: ComposeTestRule) : TestRule by compose {
    // Le dispatcher non confiné de Compose 1.8 peut relancer une frame depuis un thread IO.
    // Mettre la reprise en file laisse le scheduler de l’horloge de test appliquer la frame sur le thread UI.
    constructor() : this(createEmptyComposeRule(effectContext = StandardTestDispatcher()))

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

    fun scrollTagClick(tag: String) {
        compose.waitUntilAtLeastOneExists(hasTestTag(tag), timeoutMillis = 25_000)
        compose.onNodeWithTag(tag, useUnmergedTree = true)
            .assertHasClickAction().performScrollTo().performClick()
    }

    fun assertTouchTarget(tag: String) {
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).assertHasClickAction()
        val bounds = node.getUnclippedBoundsInRoot()
        assertTrue("$tag: cible plus étroite que 48 dp", bounds.right - bounds.left >= 48.dp)
        assertTrue("$tag: cible plus basse que 48 dp", bounds.bottom - bounds.top >= 48.dp)
    }

    fun assertTagReadable(tag: String, viewport: Int) {
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true)
        node.performScrollTo().assertIsDisplayed()
        val bounds = node.getUnclippedBoundsInRoot()
        assertTrue("$tag: déborde horizontalement", bounds.left >= 0.dp && bounds.right <= viewport.dp)
        assertTextFits(node, tag)
    }

    fun assertTagHidden(tag: String) {
        compose.onNodeWithTag(tag, useUnmergedTree = true).assertDoesNotExist()
    }

    fun assertCompactNavigation() {
        val labels = mapOf("home" to "Accueil", "cards" to "Fiches", "quiz" to "Quiz", "exam" to "Examen")
        var previousRight = 0.dp
        for ((key, label) in labels) {
            assertTouchTarget("nav-item-$key")
            val item = compose.onNodeWithTag("nav-item-$key", useUnmergedTree = true).getUnclippedBoundsInRoot()
            val icon = compose.onNodeWithTag("nav-icon-$key", useUnmergedTree = true).assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            val text = compose.onNodeWithText(label, useUnmergedTree = true).assertIsDisplayed()
            val textBounds = text.getUnclippedBoundsInRoot()
            assertEquals("$key: largeur de pictogramme", 24.dp, icon.right - icon.left)
            assertEquals("$key: hauteur de pictogramme", 24.dp, icon.bottom - icon.top)
            assertTrue("$key: chevauche le précédent", item.left >= previousRight - 1.dp)
            assertTrue("$key: icône en dehors de la cible", icon.left >= item.left && icon.right <= item.right &&
                icon.top >= item.top && icon.bottom <= item.bottom)
            assertTrue("$key: libellé coupé ou en dehors de la cible",
                textBounds.left >= item.left && textBounds.right <= item.right &&
                    textBounds.top >= icon.bottom && textBounds.bottom <= item.bottom)
            assertTextFits(text, label)
            previousRight = item.right
        }
    }

    private fun assertTextFits(node: androidx.compose.ui.test.SemanticsNodeInteraction, label: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            assertTrue("$label: le texte doit exposer sa mise en page", it(layouts))
        }
        assertTrue("$label : aucun résultat de mesure", layouts.isNotEmpty())
        for (layout in layouts) {
            assertTrue("$label : texte tronqué, boîte ${layout.size}, " +
                "${layout.lineCount} ligne(s), largeur=${layout.didOverflowWidth}, hauteur=${layout.didOverflowHeight}",
                !layout.hasVisualOverflow)
        }
    }

    fun assertClock() {
        val tag = hasTestTag("exam-clock")
        compose.waitUntilAtLeastOneExists(tag, timeoutMillis = 25_000)
        val clock = compose.onNode(tag).fetchSemanticsNode().config[SemanticsProperties.Text].single().text
        assertTrue("Chronomètre inattendu $clock", clock.matches(Regex("75:00|7[0-4]:[0-5][0-9]")))
    }
}
