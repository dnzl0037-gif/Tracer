package com.example.domain.learn

enum class LessonCategory(val id: String, val title: String, val description: String) {
    FOUNDATIONS("foundations", "Foundations", "Markets, quotes, orders, and trading costs"),
    RISK("risk", "Risk Management", "Position sizing, R-multiples, drawdown, and limits"),
    PSYCHOLOGY("psychology", "Psychology", "Discipline, streaks, and decision hygiene"),
    ANALYSIS("analysis", "Analysis Basics", "Structure, price action, and indicator concepts"),
    JOURNALING("journaling", "Journaling", "Honest review, sample size, and process"),
    CRYPTO("crypto", "Crypto", "Spot, perpetuals, funding, and custody concepts"),
    STOCKS("stocks", "Stocks and Indices", "Equities, ETFs, gaps, and corporate actions"),
    PROP_FIRMS("prop_firms", "Prop Firm Basics", "Evaluation rules and drawdown mechanics"),
}

enum class DiagramType {
    NONE,
    BID_ASK_SPREAD,
    POSITION_SIZE_FORMULA,
    DRAWDOWN_RECOVERY,
    BREAKEVEN_CURVE,
    EQUITY_STREAKS,
    SUPPORT_RESISTANCE,
    LEVERAGE_MARGIN,
}

data class QuizQuestion(
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

data class Lesson(
    val id: String,
    val category: LessonCategory,
    val title: String,
    val readMinutes: Int,
    val version: String,
    val lastReviewedDate: String,
    val summary: String,
    val body: String,
    val workedExample: String,
    val commonMistake: String,
    val diagramType: DiagramType = DiagramType.NONE,
    val quiz: List<QuizQuestion>,
    val sources: List<String>,
)

data class GlossaryTerm(
    val term: String,
    val category: String,
    val definition: String,
    val formula: String? = null,
    val relatedTerms: List<String> = emptyList(),
)

data class ContextualExplainer(
    val key: String,
    val title: String,
    val definition: String,
    val formula: String,
    val workedExample: String,
    val whatItDoesNotTellYou: String,
    val lessonId: String,
)

data class ReflectionPrompt(
    val id: String,
    val question: String,
    val focusArea: String,
)
