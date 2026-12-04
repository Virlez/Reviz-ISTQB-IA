package io.github.virlez.reviz

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.util.Locale

internal fun clockText(seconds: Long): String = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)

@Composable
internal fun ExamSetup(
    rules: ExamRules, session: QuizSession?, busy: Boolean, resume: () -> Unit,
    questionBankSize: Int?, start: (Int) -> Unit
) {
    var extended by rememberSaveable { mutableStateOf(false) }
    val minutes = if (extended) rules.extendedMinutes else rules.minutes
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (session != null) {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (session.finished) "Dernier résultat" else "Session en cours", style = MaterialTheme.typography.titleMedium)
                    if (!session.finished) Text("Question ${session.position + 1} sur ${session.entries.size}")
                    TextButton(onClick = resume, enabled = !busy) {
                        Text(if (session.finished) "Voir le corrigé" else "Reprendre")
                    }
                }
            }
        }
        Text("Conditions de la simulation", style = MaterialTheme.typography.headlineSmall)
        Text("Le corrigé s’affiche à la remise de l’examen.")
        if (questionBankSize != null) {
            Text("Tirage de ${rules.count} questions parmi $questionBankSize selon les quotas par objectif.")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Questions" to rules.count.toString(), "Durée" to "$minutes min", "Seuil" to "${rules.passing}/${rules.total}").forEach { (label, value) ->
                ElevatedCard(Modifier.weight(1f)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().toggleable(extended, role = Role.Checkbox) { extended = it }
            .heightIn(min = 48.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = extended, onCheckedChange = null)
            Text("Temps majoré de 25 % (${rules.extendedMinutes} min)", Modifier.padding(start = 12.dp))
        }
        Text("Tu peux sauter une question et y revenir. Le chronomètre continue quand tu quittes l’écran.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = { start(minutes) }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text("Démarrer l’examen")
        }
    }
}

@Composable
internal fun ExamCommands(session: QuizSession, bank: QuizBank, busy: Boolean, move: (Int) -> Unit, requestSubmit: () -> Unit) {
    var mapOpen by rememberSaveable { mutableStateOf(false) }
    val count = session.score(bank).answered
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { move(session.position - 1) }, enabled = !busy && session.position > 0,
                modifier = Modifier.weight(1f)) { Text("Précédente") }
            OutlinedButton(onClick = { move(session.position + 1) }, enabled = !busy && session.position < session.entries.lastIndex,
                modifier = Modifier.weight(1f)) { Text("Suivante") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { mapOpen = true }, enabled = !busy, modifier = Modifier.weight(1f)) {
                Text("Questions · $count/${session.entries.size}")
            }
            TextButton(onClick = requestSubmit, enabled = !busy, modifier = Modifier.weight(1f)) { Text("Rendre l’examen") }
        }
    }
    if (mapOpen) {
        AlertDialog(onDismissRequest = { mapOpen = false }, title = { Text("Aller à une question") },
            text = {
                Column(Modifier.heightIn(max = 375.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    session.entries.withIndex().chunked(5).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            row.forEach { (position, entry) ->
                                val answered = session.responses[entry.id]?.size == bank.byId.getValue(entry.id).correct.size
                                val label = "${position + 1}${if (answered) " ✓" else ""}"
                                FilledTonalButton(onClick = { mapOpen = false; move(position) },
                                    modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp),
                                    colors = if (position == session.position) ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) else ButtonDefaults.filledTonalButtonColors()) { Text(label) }
                            }
                        }
                    }
                }
            }, confirmButton = { TextButton(onClick = { mapOpen = false }) { Text("Fermer") } })
    }
}
