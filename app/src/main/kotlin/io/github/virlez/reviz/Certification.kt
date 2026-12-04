package io.github.virlez.reviz

internal enum class Certification(
    val storageKey: String,
    val label: String,
    val version: String,
    val homeTitle: String,
    val databaseName: String,
    val databaseVersion: Int,
    val seedFile: String,
    val guideFile: String
) {
    Ai("ct-ai", "CT-AI", "2.0", "Révise l’ISTQB® Test d’IA.", "reviz.db", 8, "study-content.json", "study-guide-ai-v2.json"),
    GenAi("ct-genai", "CT-GenAI", "1.1", "Révise l’ISTQB® Tester avec l’IA générative.", "reviz-ct-genai.db", 9, "study-content-genai.json", "study-guide-genai-v1-1.json");

    val title get() = "$label v$version"

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.storageKey == key } ?: Ai
    }
}
