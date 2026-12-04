package io.github.virlez.reviz

internal enum class Certification(
    val storageKey: String,
    val label: String,
    val version: String,
    val homeTitle: String,
    val databaseName: String,
    val databaseVersion: Int,
    val seedFile: String
) {
    Ai("ct-ai", "CT-AI", "2.0", "Révise l’ISTQB® Test d’IA.", "reviz.db", 7, "study-content.json"),
    GenAi("ct-genai", "CT-GenAI", "1.1", "Révise l’ISTQB® Tester avec l’IA générative.", "reviz-ct-genai.db", 8, "study-content-genai.json");

    val title get() = "$label v$version"

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.storageKey == key } ?: Ai
    }
}
