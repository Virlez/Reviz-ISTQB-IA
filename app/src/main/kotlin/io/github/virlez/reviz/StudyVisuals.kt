package io.github.virlez.reviz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.util.Locale

internal enum class ConfusionCell(val label: String, val count: Int) {
    VP("Vrais positifs", 18), FP("Faux positifs", 12), FN("Faux négatifs", 4), VN("Vrais négatifs", 66)
}

internal enum class MatrixMetric(val label: String, val formula: String, val numerator: Set<ConfusionCell>,
    val otherTerms: Set<ConfusionCell>, val factor: Int = 1) {
    Accuracy("Exactitude", "(VP + VN) ÷ total", setOf(ConfusionCell.VP, ConfusionCell.VN), setOf(ConfusionCell.FP, ConfusionCell.FN)),
    Precision("Précision", "VP ÷ (VP + FP)", setOf(ConfusionCell.VP), setOf(ConfusionCell.FP)),
    Recall("Rappel", "VP ÷ (VP + FN)", setOf(ConfusionCell.VP), setOf(ConfusionCell.FN)),
    F1("Score F1", "2 × VP ÷ (2 × VP + FP + FN)", setOf(ConfusionCell.VP), setOf(ConfusionCell.FP, ConfusionCell.FN), factor = 2);

    private val top get() = factor * numerator.sumOf { it.count }
    private val bottom get() = top + otherTerms.sumOf { it.count }
    val ratio get() = top.toDouble() / bottom
    val percentage get() = NumberFormat.getPercentInstance(Locale.FRANCE).apply { maximumFractionDigits = 1 }.format(ratio)
    val example get(): String = when (this) {
        Accuracy -> "(${ConfusionCell.VP.count} + ${ConfusionCell.VN.count}) ÷ $bottom"
        Precision, Recall -> "$top ÷ ($top + ${otherTerms.single().count})"
        F1 -> "2 × ${ConfusionCell.VP.count} ÷ (2 × ${ConfusionCell.VP.count} + ${ConfusionCell.FP.count} + ${ConfusionCell.FN.count})"
    } + (if (top * 1000 % bottom == 0) " = " else " ≈ ") + percentage
}

@Composable
internal fun StudyVisual(kind: String) {
    when (kind) {
        "ai-types" -> AiTypes()
        "dataset-roles" -> VisualPanel("Quel jeu pour quelle décision ?") {
            VisualStep("Entraînement", "Apprendre les paramètres")
            Text("↓", color = MaterialTheme.colorScheme.primary)
            VisualStep("Validation", "Choisir les hyperparamètres et le seuil")
            Text("↓", color = MaterialTheme.colorScheme.primary)
            VisualStep("Test indépendant", "Mesurer la performance finale")
        }
        "confusion-matrix" -> ConfusionMatrix()
        "deployment-modes" -> VisualPanel("Quel modèle répond au trafic réel ?") {
            Traffic("Mode fantôme", 0f, "Le candidat calcule en parallèle. Ses réponses ne sont pas servies.")
            Traffic("Déploiement canari", .05f, "Le candidat répond à 5 % du trafic dans cet exemple.")
        }
    }
}

@Composable
private fun AiTypes() = VisualPanel("Types d’IA") {
    Text("Par capacité", style = MaterialTheme.typography.titleSmall)
    VisualStep("IA étroite (restreinte)", "Tâches spécialisées") {
        HorizontalDivider(Modifier.padding(vertical = 6.dp))
        Text("IA de pointe (Frontier AI)", style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary)
        Text("Sous-ensemble avancé de l’IA étroite.", style = MaterialTheme.typography.bodyMedium)
    }
    VisualStep("IA générale", "Polyvalence comparable à celle de l’humain")
    VisualStep("Super-IA", "Capacités supérieures à celles de l’humain, hypothétiques")
    Text("Par famille de techniques", style = MaterialTheme.typography.titleSmall)
    Surface(color = Color(0xFF28343F), shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Intelligence artificielle", style = MaterialTheme.typography.titleSmall)
            Text("Comprend aussi des systèmes à base de règles")
            Surface(color = Color(0xFF244139), shape = MaterialTheme.shapes.medium) {
                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Machine learning", style = MaterialTheme.typography.titleSmall)
                    Text("Apprend à partir de données")
                    VisualStep("Deep learning", "Utilise des réseaux neuronaux profonds")
                }
            }
        }
    }
    Text("L’IA générative crée du contenu et s’appuie souvent sur le deep learning.")
}

@Composable
private fun ConfusionMatrix() = VisualPanel("Matrice de confusion") {
    var metric by rememberSaveable { mutableStateOf(MatrixMetric.Precision) }
    Text("Exemple sur 100 dossiers. Les lignes indiquent la prédiction, les colonnes la réalité.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Spacer(Modifier.weight(1f))
        Text("Réel positif", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        Text("Réel négatif", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
    }
    for ((row, cells) in listOf("Prédit positif" to listOf(ConfusionCell.VP, ConfusionCell.FP),
        "Prédit négatif" to listOf(ConfusionCell.FN, ConfusionCell.VN))) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(row, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            for (cell in cells) {
                val (color, role) = when (cell) {
                    in metric.numerator -> Color(0xFF285144) to "Numérateur"
                    in metric.otherTerms -> Color(0xFF513726) to "Dénominateur"
                    else -> MaterialTheme.colorScheme.surfaceVariant to ""
                }
                Surface(Modifier.weight(1f), color = color, shape = MaterialTheme.shapes.small) {
                    Column(Modifier.padding(8.dp)) {
                        Text("${cell.count} ${cell.name}", style = MaterialTheme.typography.titleSmall)
                        Text(cell.label, style = MaterialTheme.typography.labelSmall)
                        if (role.isNotEmpty()) Text(role, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
    MatrixMetric.entries.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { item ->
                FilterChip(selected = metric == item, onClick = { metric = item },
                    label = { Text("${item.label} · ${item.percentage}") }, modifier = Modifier.weight(1f))
            }
        }
    }
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(metric.formula, style = MaterialTheme.typography.titleSmall)
        Text(metric.example, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Traffic(title: String, candidate: Float, explanation: String) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(8.dp))) {
        Spacer(Modifier.weight(1 - candidate).fillMaxHeight().background(Color(0xFF65B6A5)))
        if (candidate > 0) Spacer(Modifier.weight(candidate).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
    }
    Text(if (candidate == 0f) "Modèle actif · 100 %" else "Modèle actif · 95 %  •  Candidat · 5 %",
        style = MaterialTheme.typography.labelMedium)
    Text(explanation)
}

@Composable
private fun VisualStep(title: String, explanation: String, content: @Composable ColumnScope.() -> Unit = {}) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(explanation, style = MaterialTheme.typography.bodyMedium)
            content()
        }
    }
}

@Composable
private fun VisualPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.background, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}
