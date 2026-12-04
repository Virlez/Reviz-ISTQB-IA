package io.github.virlez.reviz

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

@Composable
internal fun ChapterStudyGuide(guide: StudyGuide) {
    var openedSection by rememberSaveable { mutableIntStateOf(-1) }
    Text("Fiches détaillées", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    Text("Ouvre un thème pour lire l’explication, l’exemple et les repères du syllabus.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    guide.sections.forEachIndexed { index, section ->
        key(section.title, index) {
            val expanded = openedSection == index
            ElevatedCard(Modifier.fillMaxWidth()) {
                GuideToggle(section.title, expanded, tag = "guide-section-$index") {
                    openedSection = if (expanded) -1 else index
                }
                if (expanded) Column(
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    section.paragraphs.forEachIndexed { paragraphIndex, paragraph ->
                        Text(paragraph, Modifier.testTag("guide-paragraph-$paragraphIndex"))
                    }
                    Text("À retenir", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    section.points.forEach { point -> Text("• $point") }
                    section.diagram?.let { StudyGuideDiagram(it) }
                    GuideCallout("En pratique", section.example)
                    GuideCallout("Piège fréquent", section.pitfall)
                    Text("Syllabus : " + section.refs.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    Text("Se tester sans le quiz", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    Text("Essaie de répondre avant d’afficher le corrigé.", style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    guide.recall.forEachIndexed { index, card ->
        key(card.ref, card.question) { RecallQuestion(card, index) }
    }
}

@Composable
private fun GuideToggle(title: String, expanded: Boolean, tag: String, toggle: () -> Unit) {
    TextButton(onClick = toggle, modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .testTag(tag)
        .semantics { stateDescription = if (expanded) "Dépliée" else "Repliée" },
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text(if (expanded) "▴" else "▾", Modifier.padding(start = 12.dp).clearAndSetSemantics { })
    }
}

@Composable
private fun GuideCallout(title: String, detail: String) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun RecallQuestion(card: RecallCard, index: Int) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(card.question, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { visible = !visible }, modifier = Modifier.testTag("guide-recall-toggle-$index")
                .semantics { stateDescription = if (visible) "Réponse affichée" else "Réponse masquée" }) {
                Text(if (visible) "Masquer la réponse" else "Afficher la réponse")
            }
            if (visible) {
                Text(card.answer, Modifier.testTag("guide-recall-answer-$index"))
                Text("Syllabus : " + card.ref, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Text-first diagrams: the chart information and its reading order are accessible without the arrows or colors. */
@Composable
internal fun StudyGuideDiagram(diagram: GuideDiagram) {
    val ordered = diagram.kind == GuideDiagramKind.Flow || diagram.kind == GuideDiagramKind.Cycle
    OutlinedCard(Modifier.fillMaxWidth().testTag("guide-diagram")) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(diagram.kind.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(diagram.title, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("guide-diagram-title").semantics { heading() })
            diagram.nodes.forEachIndexed { index, node ->
                if (index > 0 && ordered) {
                    Text("↓", Modifier.align(Alignment.CenterHorizontally).clearAndSetSemantics { },
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
                }
                val prefix = when (diagram.kind) {
                    GuideDiagramKind.Flow, GuideDiagramKind.Cycle -> "Étape ${index + 1} · "
                    GuideDiagramKind.Layers -> "Niveau ${index + 1} · "
                    GuideDiagramKind.Compare -> ""
                }
                Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small) {
                    Column(Modifier.padding(10.dp).semantics(mergeDescendants = true) { },
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(prefix + node.label, style = MaterialTheme.typography.titleSmall)
                        Text(node.detail, Modifier.testTag("guide-diagram-detail-$index"), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (diagram.kind == GuideDiagramKind.Cycle) {
                Text("Puis retour à l’étape 1.", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary)
            }
            Text(diagram.caption, Modifier.testTag("guide-diagram-caption"), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
