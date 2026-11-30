package io.github.virlez.reviz

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

class QuizActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        val store = QuizStore(this)
        val chapter = intent.getIntExtra(CHAPTER, 0)
        val resume = intent.getBooleanExtra(SHOW_SESSION, false)
        val retryIds = intent.getStringExtra(RETRY_IDS)?.let {
            runCatching { JSONArray(it) }.getOrNull()?.let { ids -> List(ids.length()) { ids.optInt(it) } }
        }.orEmpty()
        setContent {
            MaterialTheme(colorScheme = quizColors) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    var loaded by remember { mutableStateOf<Pair<QuizBank, QuizSession?>?>(null) }
                    var loadFailed by remember { mutableStateOf(false) }
                    LaunchedEffect(store) {
                        val result = withContext(Dispatchers.IO) { runCatching { store.load() } }
                        loaded = result.getOrNull()
                        loadFailed = result.isFailure
                    }
                    val data = loaded
                    if (data != null) {
                        QuizScreen(
                            store, data.first, data.second, chapter, resume, retryIds,
                            onClose = { finish() },
                            onChapter = { id ->
                                setResult(RESULT_OK, Intent().putExtra(CHAPTER, id))
                                finish()
                            }
                        )
                    } else {
                        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
                            if (loadFailed) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Le quiz n’a pas pu être chargé.")
                                TextButton(onClick = { finish() }) { Text("Retour") }
                            } else CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }

    companion object {
        internal const val CHAPTER = "chapter"
        internal const val SHOW_SESSION = "showSession"
        internal const val RETRY_IDS = "retryIds"
    }
}

private val quizColors = darkColorScheme(
    background = Color(0xFF101116), surface = Color(0xFF1B1D26),
    surfaceVariant = Color(0xFF252833), onSurface = Color(0xFFF5F4FA),
    onSurfaceVariant = Color(0xFFC7C6D2), outline = Color(0xFF777986),
    primary = Color(0xFFFFA171), onPrimary = Color(0xFF321508),
    primaryContainer = Color(0xFF482A21), onPrimaryContainer = Color(0xFFFFDBC7),
    error = Color(0xFFFFB4AB)
)

private enum class QuizPage { Setup, Question, Result }

@Composable
private fun QuizScreen(
    store: QuizStore,
    bank: QuizBank,
    existing: QuizSession?,
    initialChapter: Int,
    showSession: Boolean,
    retryIds: List<Int>,
    onClose: () -> Unit,
    onChapter: (Int) -> Unit
) {
    var session by remember { mutableStateOf(existing) }
    var page by rememberSaveable {
        mutableStateOf(when {
            !showSession || existing == null -> QuizPage.Setup
            existing.finished -> QuizPage.Result
            else -> QuizPage.Question
        })
    }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    var replacement by remember { mutableStateOf<QuizSession?>(null) }
    var retryPending by rememberSaveable { mutableStateOf(retryIds.isNotEmpty()) }

    fun persist(next: QuizSession, target: QuizPage = page, checkedAnswer: Int? = null) {
        if (busy) return
        busy = true
        scope.launch {
            val saved = withContext(Dispatchers.IO) { store.save(bank, next, checkedAnswer) }
            saveFailed = !saved
            busy = false
            if (saved) {
                session = next
                page = target
            }
        }
    }

    fun start(next: QuizSession) {
        if (session?.finished == false) replacement = next else persist(next, QuizPage.Question)
    }

    fun back() {
        if (!busy) {
            if (page == QuizPage.Setup) onClose() else page = QuizPage.Setup
        }
    }

    LaunchedEffect(Unit) {
        if (retryPending) {
            retryPending = false
            val missed = retryIds.distinct().mapNotNull(bank.byId::get)
            if (missed.isNotEmpty()) start(QuizSession.create(missed.shuffled()))
        }
    }
    BackHandler(enabled = busy || page != QuizPage.Setup, onBack = ::back)

    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = ::back, enabled = !busy) { Text("‹ Retour") }
                Text(
                    "Quiz corrigé", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp).semantics { heading() }
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            if (saveFailed) {
                Text("La sauvegarde a échoué. Réessaie l’action.", color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            }
            val current = session
            when {
                page == QuizPage.Setup || current == null ->
                    QuizSetup(bank, initialChapter, current, busy, ::start) {
                        page = if (current?.finished == true) QuizPage.Result else QuizPage.Question
                    }
                page == QuizPage.Result -> QuizResult(current, bank, busy, onChapter,
                    onRestart = { page = QuizPage.Setup },
                    onRetry = { start(QuizSession.create(current.missed(bank).shuffled())) }
                )
                else -> {
                    val question = bank.byId.getValue(current.entry.id)
                    key(current.position, question.id) {
                        QuizQuestionScreen(
                            current, question, busy, onChapter,
                            onAnswer = { persist(current.toggle(question, it)) },
                            onCheck = { persist(current.check(question), checkedAnswer = question.id) },
                            onNext = {
                                val next = current.advance()
                                persist(next, if (next.finished) QuizPage.Result else QuizPage.Question)
                            }
                        )
                    }
                }
            }
        }
    }
    replacement?.let { next ->
        AlertDialog(
            onDismissRequest = { replacement = null },
            title = { Text("Remplacer le quiz en cours ?") },
            text = { Text("Les réponses de cette session seront effacées.") },
            confirmButton = {
                TextButton(onClick = { persist(next, QuizPage.Question); replacement = null }) { Text("Remplacer") }
            },
            dismissButton = { TextButton(onClick = { replacement = null }) { Text("Annuler") } }
        )
    }
}

private val seriesOptions = listOf(
    "" to "Toutes les questions",
    "istqb-a" to "Jeu A ISTQB",
    "astqb-v2" to "Jeu ASTQB",
    "gasq-en" to "Simulation GASQ"
)
private val pointOptions = listOf(0 to "Mélanger les barèmes", 1 to "1 point", 2 to "2 points", 3 to "3 points")

@Composable
private fun QuizSetup(
    bank: QuizBank,
    initialChapter: Int,
    session: QuizSession?,
    busy: Boolean,
    onStart: (QuizSession) -> Unit,
    onResume: () -> Unit
) {
    var chapter by rememberSaveable { mutableIntStateOf(initialChapter.takeIf { id -> bank.chapters.any { it.id == id } } ?: 0) }
    var series by rememberSaveable { mutableStateOf("") }
    var points by rememberSaveable { mutableIntStateOf(0) }
    var count by rememberSaveable { mutableIntStateOf(10) }
    val seriesPool = remember(bank, series) { bank.filter(series = series) }
    val chapters = listOf(0 to "Tous les chapitres") + bank.chapters.filter { chapter ->
        seriesPool.any { it.chapter == chapter.id }
    }.map { it.id to "${it.id}. ${it.title}" }
    val activeChapter = chapter.takeIf { id -> chapters.any { it.first == id } } ?: 0
    val pointPool = remember(bank, series, activeChapter) { bank.filter(activeChapter, series) }
    val pointChoices = pointOptions.filter { (point) -> point == 0 || pointPool.any { it.points == point } }
    val activePoints = points.takeIf { value -> pointChoices.any { it.first == value } } ?: 0
    val pool = remember(bank, series, activeChapter, activePoints) { bank.filter(activeChapter, series, activePoints) }
    val counts = quizCounts(pool.size)
    val activeCount = if (count in counts) count else counts.minByOrNull { kotlin.math.abs(it - count) } ?: 0

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (session != null) {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (session.finished) "Dernier quiz" else "Session en cours", style = MaterialTheme.typography.titleMedium)
                    if (!session.finished) Text("Question ${session.position + 1} sur ${session.entries.size}")
                    TextButton(onClick = onResume, enabled = !busy) {
                        Text(if (session.finished) "Voir le dernier bilan" else "Reprendre")
                    }
                }
            }
        }
        Text("Composer un quiz", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        QuizFilter("Série", series, seriesOptions) { value ->
            series = value
            if (bank.filter(chapter, value).isEmpty()) chapter = 0
            if (bank.filter(chapter, value, points).isEmpty()) points = 0
        }
        QuizFilter("Chapitre", activeChapter, chapters) { value ->
            chapter = value
            if (bank.filter(value, series, points).isEmpty()) points = 0
        }
        QuizFilter("Barème", activePoints, pointChoices) { points = it }
        QuizFilter("Nombre de questions", activeCount, counts.map {
            it to if (it == 1) "1 question" else if (it == pool.size) "$it questions · toutes" else "$it questions"
        }) { count = it }
        Button(
            onClick = { onStart(QuizSession.draw(pool, activeCount)) },
            enabled = activeCount > 0 && !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) { Text("Démarrer le quiz") }
    }
}

@Composable
private fun <T> QuizFilter(label: String, value: T, items: List<Pair<T, String>>, select: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(
                onClick = { expanded = true }, enabled = items.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(items.firstOrNull { it.first == value }?.second ?: "Aucune question",
                    modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("▾", Modifier.clearAndSetSemantics {})
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                items.forEach { (id, name) ->
                    DropdownMenuItem(text = { Text(name) }, onClick = { expanded = false; select(id) })
                }
            }
        }
    }
}

@Composable
private fun QuizQuestionScreen(
    session: QuizSession,
    question: QuizQuestion,
    busy: Boolean,
    onChapter: (Int) -> Unit,
    onAnswer: (Int) -> Unit,
    onCheck: () -> Unit,
    onNext: () -> Unit
) {
    val selected = session.responses[question.id].orEmpty()
    val checked = question.id in session.checked
    val right = selected == question.correct
    val required = question.correct.size
    val scroll = rememberScrollState()
    LaunchedEffect(checked, scroll.maxValue) {
        if (checked && scroll.maxValue in 1 until Int.MAX_VALUE) scroll.animateScrollTo(scroll.maxValue)
    }
    var calculatorOpen by rememberSaveable { mutableStateOf(false) }
    var calculator by rememberSaveable(stateSaver = CalculatorState.Saver) { mutableStateOf(CalculatorState()) }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Question ${session.position + 1} sur ${session.entries.size}", style = MaterialTheme.typography.labelLarge)
            Text("${question.level} · ${question.points} ${pointWord(question.points)}",
                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
        LinearProgressIndicator(progress = { session.checked.size.toFloat() / session.entries.size }, modifier = Modifier.fillMaxWidth())
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(question.prompt, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            if (question.calculator) {
                OutlinedButton(onClick = { calculatorOpen = true }) { Text("Calculatrice") }
            }
            Text("Sélectionne ${listOf("", "une réponse", "deux réponses", "trois réponses")[required]}.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            session.entry.order.forEachIndexed { position, answer ->
                val isSelected = answer in selected
                val color = when {
                    checked && answer in question.correct -> Color(0xFF264037)
                    checked && isSelected -> Color(0xFF532A2C)
                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                Surface(color = color, shape = MaterialTheme.shapes.medium) {
                    val enabled = !busy && !checked && (required == 1 || isSelected || selected.size < required)
                    val choice = if (required == 1) Modifier.selectable(isSelected, enabled, Role.RadioButton) { onAnswer(answer) }
                    else Modifier.toggleable(isSelected, enabled, Role.Checkbox) { onAnswer(answer) }
                    Row(Modifier.fillMaxWidth().testTag("quiz-answer-$answer").then(choice)
                        .heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (required == 1) RadioButton(selected = isSelected, onClick = null)
                        else Checkbox(checked = isSelected, onCheckedChange = null)
                        Text("${"ABCDEF"[position]}. ${question.choices[answer]}", Modifier.padding(start = 10.dp).weight(1f))
                        if (checked && (answer in question.correct || isSelected)) {
                            Text(if (answer in question.correct) "✓" else "✕", Modifier.padding(start = 4.dp))
                        }
                    }
                }
            }
            if (checked) {
                ElevatedCard(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${if (right) "Bonne réponse" else "Réponse incorrecte"} · " +
                            "${if (right) question.points else 0}/${question.points} ${pointWord(question.points)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (right) Color(0xFF9EE5B9) else MaterialTheme.colorScheme.error)
                        Text(question.explanation)
                        TextButton(onClick = { onChapter(question.chapter) }, enabled = !busy) { Text("Revoir la fiche · § ${question.objective}") }
                    }
                }
            }
        }
        Button(
            onClick = if (checked) onNext else onCheck,
            enabled = !busy && (checked || selected.size == required),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).heightIn(min = 52.dp)
        ) {
            Text(if (!checked) "Valider la réponse" else if (session.position == session.entries.lastIndex) "Voir le bilan" else "Question suivante")
        }
    }
    if (calculatorOpen) QuizCalculatorDialog(calculator, { calculator = it }, { calculatorOpen = false })
}

@Composable
private fun QuizResult(
    session: QuizSession,
    bank: QuizBank,
    busy: Boolean,
    onChapter: (Int) -> Unit,
    onRestart: () -> Unit,
    onRetry: () -> Unit
) {
    val score = remember(session, bank) { session.score(bank) }
    val missed = remember(session, bank) { session.missed(bank).map { it.id }.toSet() }
    var onlyMistakes by rememberSaveable { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Ton bilan", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text("${score.points}/${score.total} ${pointWord(score.total)}", style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("${score.correct} ${if (score.correct == 1) "bonne réponse" else "bonnes réponses"} sur ${session.entries.size}")
                    if (missed.isNotEmpty()) Button(onClick = onRetry, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text("Revoir mes erreurs")
                    }
                    OutlinedButton(onClick = onRestart, modifier = Modifier.fillMaxWidth()) { Text("Composer un autre quiz") }
                }
            }
        }
        item {
            Text("Corrigé détaillé", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            if (missed.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = onlyMistakes, onCheckedChange = { onlyMistakes = it })
                Text("Afficher uniquement les erreurs")
            }
        }
        items(session.entries.filter { !onlyMistakes || it.id in missed }, key = { it.id }) { entry ->
            val question = bank.byId.getValue(entry.id)
            var expanded by rememberSaveable { mutableStateOf(false) }
            ElevatedCard(Modifier.fillMaxWidth()) {
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                    Text("${if (entry.id in missed) "✕" else "✓"}  ${question.prompt}",
                        modifier = Modifier.weight(1f), maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis)
                    Text(if (expanded) "▴" else "▾")
                }
                if (expanded) {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val selected = session.responses[entry.id].orEmpty()
                        Text("Ta réponse · " + entry.order.filter { it in selected }.joinToString(" • ") { question.choices[it] }.ifEmpty { "Aucune" })
                        Text("Réponse attendue · " + entry.order.filter { it in question.correct }.joinToString(" • ") { question.choices[it] })
                        Text(question.explanation)
                        TextButton(onClick = { onChapter(question.chapter) }) { Text("Revoir la fiche · § ${question.objective}") }
                    }
                }
            }
        }
    }
}

private fun pointWord(points: Int) = if (points == 1) "point" else "points"
