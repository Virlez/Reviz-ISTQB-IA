package io.github.virlez.reviz

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val settings by lazy { getSharedPreferences("reviz_preferences", MODE_PRIVATE) }
    private var certification by mutableStateOf(Certification.Ai)
    private var refresh by mutableIntStateOf(0)
    private var requestedChapter by mutableIntStateOf(0)
    private val session = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        requestedChapter = data?.getIntExtra(QuizActivity.CHAPTER, 0) ?: 0
        data?.getStringExtra(QuizActivity.RETRY_IDS)?.let { launchSession(retry = it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        certification = Certification.fromKey(settings.getString("certification", null))
        setContent {
            MaterialTheme(colorScheme = quizColors) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val selected = certification
                    key(selected) {
                        val store = remember { QuizStore(this, selected) }
                        LibraryScreen(store, selected, ::selectCertification, refresh, requestedChapter, { requestedChapter = 0 },
                            openQuiz = { launchSession(chapter = it) }, openExam = { launchSession(exam = true) },
                            openSyllabus = ::openSyllabus)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh++
    }

    private fun selectCertification(selected: Certification) {
        requestedChapter = 0
        certification = selected
        settings.edit().putString("certification", selected.storageKey).apply()
    }

    private fun launchSession(chapter: Int = 0, exam: Boolean = false, retry: String? = null) {
        session.launch(Intent(this, QuizActivity::class.java).apply {
            putExtra(QuizActivity.CERTIFICATION, certification.storageKey)
            putExtra(QuizActivity.CHAPTER, chapter)
            putExtra(QuizActivity.EXAM, exam)
            putExtra(QuizActivity.RETRY_IDS, retry)
        })
    }

    private fun openSyllabus(url: String) {
        val intent = syllabusIntent(url) ?: return
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.link_unavailable, Toast.LENGTH_SHORT).show()
        }
    }
}

internal fun chapterSyllabusUrl(certification: Certification, officialUrl: String, pages: String): String {
    val pdf = if (certification == Certification.Ai) {
        "https://cftl.fr/wp-content/uploads/2026/06/ISTQB-_CT-AI_Syllabus_v2.0-FR.pdf"
    } else officialUrl
    val page = pages.substringBefore('–').toIntOrNull()?.takeIf { it > 0 }
    return if (page == null) pdf else "$pdf#page=$page"
}

internal fun syllabusIntent(url: String): Intent? {
    val uri = Uri.parse(url)
    return if (uri.scheme == "https" && !uri.host.isNullOrBlank()) Intent(Intent.ACTION_VIEW, uri) else null
}

private enum class LibraryPage { Home, Chapters, Chapter, Progress }

@Composable
private fun LibraryScreen(
    store: QuizStore,
    certification: Certification,
    selectCertification: (Certification) -> Unit,
    refresh: Int,
    requestedChapter: Int,
    clearRequest: () -> Unit,
    openQuiz: (Int) -> Unit,
    openExam: () -> Unit,
    openSyllabus: (String) -> Unit
) {
    var page by rememberSaveable { mutableStateOf(LibraryPage.Home) }
    var chapterId by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var shelf by remember { mutableStateOf<StudyShelf?>(null) }
    var failed by remember { mutableStateOf(false) }
    var readWriteFailed by remember { mutableStateOf(false) }
    var readWriting by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refresh, revision) {
        withContext(Dispatchers.Main.immediate) {
            val result = withContext(Dispatchers.IO) { runCatching { store.shelf() } }
            result.getOrNull()?.let { shelf = it }
            failed = result.isFailure
        }
    }
    val activeExam = shelf?.exam?.takeUnless { it.finished }
    LaunchedEffect(activeExam?.deadline, refresh) {
        activeExam?.deadline?.let { deadline ->
            delay((deadline - System.currentTimeMillis()).coerceAtLeast(0))
            revision++
        }
    }
    LaunchedEffect(requestedChapter) {
        if (requestedChapter != 0) {
            chapterId = requestedChapter
            page = LibraryPage.Chapter
            clearRequest()
        }
    }

    fun openChapter(id: Int) {
        chapterId = id
        page = LibraryPage.Chapter
    }

    fun back() {
        page = if (page == LibraryPage.Chapter) LibraryPage.Chapters else LibraryPage.Home
    }

    BackHandler(enabled = page != LibraryPage.Home, onBack = ::back)
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        val content = shelf
        if (content == null) {
            Column(Modifier.widthIn(max = 700.dp).fillMaxSize()) {
                CertificationSelector(certification, selectCertification)
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    if (failed) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Le contenu de révision n’a pas pu être chargé.")
                        Button(onClick = { revision++ }) { Text("Réessayer") }
                    } else CircularProgressIndicator()
                }
            }
        } else Column(Modifier.widthIn(max = 700.dp).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (page != LibraryPage.Home) TextButton(onClick = ::back) { Text("‹ Retour") }
                Text("Réviz.", Modifier.weight(1f).padding(start = 6.dp), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                TextButton(onClick = { page = LibraryPage.Progress }, enabled = page != LibraryPage.Progress) {
                    Text("Ma progression")
                }
            }
            CertificationSelector(certification, selectCertification)
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            if (failed || readWriteFailed) Text(
                if (readWriteFailed) "La lecture n’a pas pu être enregistrée." else "La progression n’a pas pu être rechargée.",
                Modifier.padding(horizontal = 20.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.error
            )
            Box(Modifier.weight(1f)) {
                key(page, chapterId) {
                    when (page) {
                        LibraryPage.Home -> HomeScreen(content, certification, { page = LibraryPage.Chapters }, ::openChapter,
                            { openQuiz(0) }, openExam, openSyllabus)
                        LibraryPage.Chapters -> ChaptersScreen(content, query, { query = it }, ::openChapter)
                        LibraryPage.Chapter -> {
                            val chapter = content.bank.chapters.firstOrNull { it.id == chapterId }
                            if (chapter == null) Text("Cette fiche est indisponible.", Modifier.padding(20.dp))
                            else ChapterScreen(chapter, certification, chapter.id in content.read, readWriting,
                                mark = {
                                    if (!readWriting) {
                                        readWriting = true
                                        scope.launch(Dispatchers.Main.immediate) {
                                            readWriteFailed = !withContext(Dispatchers.IO) { store.setRead(chapter.id, chapter.id !in content.read) }
                                            readWriting = false
                                            revision++
                                        }
                                    }
                                },
                                quiz = { openQuiz(chapter.id) }, official = {
                                    openSyllabus(chapterSyllabusUrl(certification, content.officialUrl, chapter.pages))
                                }
                            )
                        }
                        LibraryPage.Progress -> ProgressScreen(content)
                    }
                }
            }
            RevizNavigation(
                page = page,
                showHome = { page = LibraryPage.Home },
                showChapters = { page = LibraryPage.Chapters },
                openQuiz = { openQuiz(0) },
                openExam = openExam
            )
        }
    }
}

@Composable
private fun CertificationSelector(certification: Certification, select: (Certification) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (option in Certification.entries) {
            FilterChip(selected = certification == option, onClick = {
                if (certification != option) select(option)
            }, label = { Text(option.title) })
        }
    }
}

private data class RevizTab(
    val key: String, val label: String, @DrawableRes val icon: Int, val selected: Boolean, val open: () -> Unit
)

@Composable
private fun RevizNavigation(
    page: LibraryPage, showHome: () -> Unit, showChapters: () -> Unit, openQuiz: () -> Unit, openExam: () -> Unit
) {
    val tabs = listOf(
        RevizTab("home", "Accueil", R.drawable.nav_home, page == LibraryPage.Home, showHome),
        RevizTab("cards", "Fiches", R.drawable.nav_cards, page == LibraryPage.Chapters || page == LibraryPage.Chapter, showChapters),
        RevizTab("quiz", "Quiz", R.drawable.nav_quiz, false, openQuiz),
        RevizTab("exam", "Examen", R.drawable.nav_exam, false, openExam)
    )
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup()) {
            for (tab in tabs) {
                val colors = MaterialTheme.colorScheme
                Column(
                    Modifier.weight(1f).fillMaxHeight().heightIn(min = 64.dp)
                        .testTag("nav-item-${tab.key}")
                        .selectable(selected = tab.selected, role = Role.Tab, onClick = tab.open)
                        .padding(horizontal = 4.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.Top)
                ) {
                    Surface(
                        Modifier.widthIn(max = 52.dp).fillMaxWidth().height(32.dp),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = if (tab.selected) colors.secondaryContainer else Color.Transparent
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(painterResource(tab.icon), contentDescription = null,
                                modifier = Modifier.size(24.dp).testTag("nav-icon-${tab.key}"),
                                tint = if (tab.selected) colors.onSecondaryContainer else colors.onSurfaceVariant)
                        }
                    }
                    Text(
                        tab.label,
                        Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (tab.selected) colors.onSurface else colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        softWrap = true
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    shelf: StudyShelf, certification: Certification, showChapters: () -> Unit, showChapter: (Int) -> Unit,
    quiz: () -> Unit, exam: () -> Unit, official: (String) -> Unit
) = LibraryColumn {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Image(painterResource(R.drawable.study_orb), null, Modifier.fillMaxWidth().height(120.dp), contentScale = ContentScale.Crop)
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Certification ${certification.title}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            Title(certification.homeTitle)
            Text("Retrouve l’essentiel du syllabus et entraîne-toi avec des questions type examen.")
            val next = shelf.bank.chapters.firstOrNull { it.id !in shelf.read }
            Button(onClick = { if (next == null) showChapters() else showChapter(next.id) }) {
                Text(when {
                    shelf.read.isEmpty() -> "Commencer à réviser"
                    next == null -> "Revoir les fiches"
                    else -> "Reprendre les fiches"
                })
            }
        }
    }
    val count = shelf.bank.chapters.sumOf { it.cards.size }
    ModeCard("Fiches de révision", "${shelf.bank.chapters.size} chapitres détaillés et $count fiches express", open = showChapters)
    ModeCard("Quiz d’entraînement", "${shelf.bank.questions.size} questions avec corrigés", open = quiz)
    val rules = requireNotNull(shelf.bank.exam)
    ModeCard("Examen blanc", "${rules.count} questions · ${rules.minutes} min · Seuil ${rules.passing}/${rules.total}", open = exam)
    if (certification == Certification.GenAi) {
        LibraryCard {
            Text("Ressources officielles", style = MaterialTheme.typography.titleLarge)
            Text("Réviz. est un support indépendant. Les quiz intégrés sont originaux.")
            TextButton(onClick = { official(shelf.officialUrl) }) { Text("Syllabus officiel v1.1 (FR)") }
            TextButton(onClick = { official("https://istqb.org/?download_id=6309&sdm_process_download=1") }) {
                Text("Sujet A officiel (EN)")
            }
            TextButton(onClick = { official("https://istqb.org/?download_id=6301&sdm_process_download=1") }) {
                Text("Corrigé A officiel (EN)")
            }
            Text("Sujet d’entraînement distinct de l’ASTQB et AT*SQA", style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { official("https://astqb.org/assets/documents/ASTQB-GenAI_Sample-Questions.pdf") }) {
                Text("Sujet ASTQB/AT*SQA (EN)")
            }
            TextButton(onClick = { official("https://astqb.org/assets/documents/ASTQB-GenAI_Sample-Answers.pdf") }) {
                Text("Corrigé ASTQB/AT*SQA (EN)")
            }
        }
    } else {
        TextButton(onClick = { official(shelf.officialUrl) }) { Text("Ressources officielles ISTQB®") }
    }
}

@Composable
private fun ChaptersScreen(shelf: StudyShelf, query: String, search: (String) -> Unit, open: (Int) -> Unit) = LibraryColumn {
    Title("Fiches de révision")
    Text("${shelf.read.size} / ${shelf.bank.chapters.size} chapitres lus · ${shelf.bank.chapters.sumOf { it.cards.size }} fiches express")
    OutlinedTextField(value = query, onValueChange = search, label = { Text("Rechercher dans les fiches") },
        modifier = Modifier.fillMaxWidth(), singleLine = true,
        trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { search("") }) { Text("Effacer") } })
    val matches = remember(shelf, query) { shelf.findChapters(query) }
    if (matches.isEmpty()) Text("Aucune fiche ne correspond à cette recherche.")
    matches.forEach { chapter ->
        ModeCard(chapter.title, "Chapitre ${chapter.id}${if (chapter.id in shelf.read) " · Lu" else ""}\n${chapter.description}",
            modifier = Modifier.testTag("study-chapter-${chapter.id}")) {
            open(chapter.id)
        }
    }
}

@Composable
private fun ChapterScreen(chapter: QuizChapter, certification: Certification, read: Boolean, readWriting: Boolean,
    mark: () -> Unit, quiz: () -> Unit, official: () -> Unit) = LibraryColumn {
    Text("Chapitre ${chapter.id} · Syllabus v${certification.version}", color = MaterialTheme.colorScheme.primary)
    Title(chapter.title)
    Text(chapter.introduction)
    chapter.guide?.let { ChapterStudyGuide(it) }
    Text("Fiches express", style = MaterialTheme.typography.titleLarge)
    chapter.cards.forEachIndexed { index, card -> key(card.section, card.title) { ExpressCard(card, index == 0) } }
    Text("Synthèse du chapitre", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    for (topic in chapter.topics) {
        LibraryCard {
            Text("§ ${topic.section}", color = MaterialTheme.colorScheme.primary)
            Text(topic.title, style = MaterialTheme.typography.titleMedium)
            topic.paragraphs.forEach { Text(it) }
        }
    }
    LibraryCard {
        Text("À retenir", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text(chapter.takeaway)
    }
    FilledTonalButton(onClick = mark, enabled = !readWriting, modifier = Modifier.fillMaxWidth()) {
        Text(if (read) "Chapitre lu" else "Marquer comme lu")
    }
    Button(onClick = quiz, modifier = Modifier.fillMaxWidth()) { Text("Réviser ce chapitre") }
    TextButton(onClick = official) {
        val pages = chapter.pages.takeIf { it.isNotBlank() }?.let { " · Pages $it" }.orEmpty()
        Text("Syllabus officiel ${certification.label}$pages")
    }
}

@Composable
private fun ExpressCard(card: StudyCard, initiallyOpen: Boolean) {
    var expanded by rememberSaveable { mutableStateOf(initiallyOpen) }
    ElevatedCard(Modifier.fillMaxWidth()) {
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("§ ${card.section}")
                Text(card.title, style = MaterialTheme.typography.titleMedium)
            }
            Text(if (expanded) "▴" else "▾", Modifier.clearAndSetSemantics {})
        }
        if (expanded) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("L’essentiel", style = MaterialTheme.typography.titleSmall)
            card.points.forEach { Text("•  $it") }
            StudyVisual(card.visual)
            Text("En pratique", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(card.example)
            if (card.pitfall.isNotBlank()) {
                Text("Piège fréquent", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                Text(card.pitfall)
            }
        }
    }
}

@Composable
private fun ProgressScreen(shelf: StudyShelf) = LibraryColumn {
    Title("Ma progression")
    val answered = shelf.answers.size
    val accuracy = if (answered == 0) "—" else "${(shelf.answers.count { it.value } * 100 + answered / 2) / answered} %"
    LibraryCard {
        Text("Ton parcours", style = MaterialTheme.typography.titleLarge)
        MetricRow("Fiches lues", "${shelf.read.size}/${shelf.bank.chapters.size}")
        MetricRow("Questions répondues", "$answered/${shelf.bank.questions.size}")
        MetricRow("Dernières réponses justes", accuracy)
    }
    Text("Historique", style = MaterialTheme.typography.titleLarge)
    if (shelf.history.isEmpty()) Text("Tes résultats s’afficheront après ton premier quiz ou examen blanc.")
    val dates = remember { DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.FRANCE) }
    for (item in shelf.history) {
        LibraryCard {
            MetricRow(item.mode.title, "${item.points}/${item.total} ${if (item.total == 1) "point" else "points"}")
            Text(dates.format(Date(item.date)), style = MaterialTheme.typography.labelMedium)
        }
    }
    Text("Ta progression est sauvegardée sur cet appareil.", color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Text(value, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ModeCard(title: String, subtitle: String, modifier: Modifier = Modifier, open: () -> Unit) {
    ElevatedCard(onClick = open, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LibraryCard(content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun LibraryColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp), content = content)
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() }, fontWeight = FontWeight.Bold)
}
