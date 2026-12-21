package ua.kinoteka.app.data.model

data class TasteDiagnosticsSnapshot(
    val lastRecommendationPrompt: String? = null,
    val lastRecommendationTimestamp: Long? = null,
    val lastTasteVerdictTitle: String? = null,
    val lastTasteVerdictText: String? = null,
    val lastTasteVerdictTimestamp: Long? = null
)
