package io.github.virlez.reviz

import org.json.JSONArray
import org.json.JSONObject

internal data class StudyGuide(val sections: List<GuideSection>, val recall: List<RecallCard>) {
    fun searchableText(): List<String> = sections.flatMap { section ->
        listOf(section.title, section.example, section.pitfall) + section.paragraphs + section.points + section.refs +
            section.diagram?.searchableText().orEmpty()
    } + recall.flatMap { listOf(it.question, it.answer, it.ref) }
}

internal data class GuideSection(
    val title: String,
    val paragraphs: List<String>,
    val points: List<String>,
    val example: String,
    val pitfall: String,
    val refs: List<String>,
    val diagram: GuideDiagram?
)

internal data class RecallCard(val question: String, val answer: String, val ref: String)

internal enum class GuideDiagramKind(val key: String, val label: String) {
    Flow("flow", "Étapes"), Compare("compare", "Comparatif"), Cycle("cycle", "Cycle"), Layers("layers", "Niveaux");

    companion object {
        fun fromKey(key: String) = entries.singleOrNull { it.key == key }
            ?: throw IllegalArgumentException("Type de schéma inconnu : $key")
    }
}

internal data class GuideDiagram(
    val title: String, val kind: GuideDiagramKind, val nodes: List<GuideNode>, val caption: String
) {
    fun searchableText() = listOf(title, kind.label, caption) + nodes.flatMap { listOf(it.label, it.detail) }
}

internal data class GuideNode(val label: String, val detail: String)

internal fun parseStudyGuides(content: JSONObject): Map<Int, StudyGuide> {
    val result = mutableMapOf<Int, StudyGuide>()
    for (chapter in content.getJSONArray("chapters").objects()) {
        val id = chapter.getInt("id")
        require(id > 0 && id !in result) { "Chapitre de guide absent ou en double : $id" }
        val sections = chapter.getJSONArray("sections").objects().map { section ->
            val diagram = section.optJSONObject("diagram")?.let { diagram ->
                GuideDiagram(diagram.text("title"), GuideDiagramKind.fromKey(diagram.text("kind")),
                    diagram.getJSONArray("nodes").objects().map { GuideNode(it.text("label"), it.text("detail")) },
                    diagram.text("caption"))
                    .also { require(it.nodes.size >= 2) { "Schéma sans relation entre au moins deux éléments" } }
            }
            GuideSection(section.text("title"), section.texts("paragraphs"), section.texts("points"),
                section.text("example"), section.text("pitfall"), section.texts("refs"), diagram)
        }
        val recall = chapter.getJSONArray("recall").objects().map {
            RecallCard(it.text("question"), it.text("answer"), it.text("ref"))
        }
        require(sections.isNotEmpty() && recall.isNotEmpty()) { "Guide incomplet pour le chapitre $id" }
        result[id] = StudyGuide(sections, recall)
    }
    return result
}

private fun JSONArray.objects() = List(length()) { getJSONObject(it) }

private fun JSONObject.text(key: String) = getString(key).also {
    require(it.isNotBlank()) { "Texte de révision vide : $key" }
}

private fun JSONObject.texts(key: String): List<String> = getJSONArray(key).let { array ->
    List(array.length()) { array.getString(it) }.also { values ->
        require(values.isNotEmpty() && values.all { it.isNotBlank() }) { "Liste de révision vide : $key" }
    }
}
