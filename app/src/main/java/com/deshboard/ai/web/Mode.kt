package com.deshboard.ai.web

/** Low / Medium / Max. Same model for all three; they change how much it reads, thinks and writes. */
enum class Mode(
    val label: String,
    val hint: String,
    val historyChars: Int,
    val historyTurns: Int,
    val perTurnChars: Int,
    val searchChars: Int,
    val attachChars: Int,
    val images: Int,
    val maxOutput: Int?,
    val thinking: Boolean,
    val prompt: String
) {
    LOW("Low", "Sabse tez, chhota jawab", 1400, 6, 500, 2000, 3500, 2, 768, false,
        " Keep the answer very short: the direct answer in 1-4 lines unless the user asks for code or a list."),
    MEDIUM("Medium", "Normal jawab", 3000, 12, 900, 3000, 7000, 3, null, false, ""),
    MAX("Max", "Soch kar detail me jawab, dheema", 5000, 16, 1400, 4200, 9000, 4, null, true,
        " Think carefully and give a complete, well-structured answer with the important details.");

    companion object {
        fun of(name: String?): Mode = entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MEDIUM
    }
}
