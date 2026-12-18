package com.example.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.learn.GlossaryCatalog
import com.example.domain.learn.LearnLessonsExtended
import com.example.domain.learn.Lesson
import com.example.domain.learn.LessonCategory
import com.example.domain.learn.QuizQuestion
import com.example.ui.MainUiState
import com.example.ui.components.HairlineDivider
import com.example.ui.theme.GeistFontFamily
import com.example.ui.theme.TracerTextStyles
import com.example.ui.theme.TracerThemeTokens
import java.time.LocalDate
import java.util.Locale

private enum class LearnFilter(val label: String) {
    ALL("All"),
    RISK_GUIDES("Risk Guides"),
    ARTICLES("Articles"),
    BOOKMARKED("Saved"),
}

enum class QuizTrack(val label: String, val category: LessonCategory?) {
    ALL("All Topics", null),
    RISK("Risk Management", LessonCategory.RISK),
    PSYCHOLOGY("Psychology", LessonCategory.PSYCHOLOGY),
    FOUNDATIONS("Foundations", LessonCategory.FOUNDATIONS),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnCompanionScreen(
    state: MainUiState,
    onOpenLesson: (String) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onOpenGlossary: () -> Unit,
    onStartQuizChallenge: (QuizTrack) -> Unit,
    onOpenCalculators: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TracerThemeTokens.colors
    val allLessons = remember { LearnLessonsExtended.allLessons }
    var search by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(LearnFilter.ALL) }
    var selectedCategory by remember { mutableStateOf<LessonCategory?>(null) }
    var selectedQuizTrack by remember { mutableStateOf(QuizTrack.RISK) }

    val completedCount = remember(state.lessonProgress, allLessons) {
        allLessons.count { state.lessonProgress[it.id]?.status == "COMPLETED" }
    }
    val bookmarkedCount = remember(state.lessonProgress) {
        state.lessonProgress.values.count { it.bookmarked }
    }
    val avgQuizPct = remember(state.lessonProgress) {
        val scores = state.lessonProgress.values.mapNotNull { it.quizScore }
        if (scores.isEmpty()) null else ((scores.sum().toDouble() / (scores.size * 3.0)) * 100.0).toInt()
    }
    val todaysConcept = remember(allLessons) {
        allLessons[LocalDate.now().dayOfYear % allLessons.size]
    }
    val inProgressLesson = remember(state.lessonProgress, allLessons) {
        val id = state.lessonProgress.values.firstOrNull { it.status == "IN_PROGRESS" }?.lessonId
        if (id != null) allLessons.firstOrNull { it.id == id } else null
    }
    val riskLessons = remember(allLessons) {
        allLessons.filter { it.category == LessonCategory.RISK }
    }

    val filteredLessons = remember(allLessons, search, activeFilter, selectedCategory, state.lessonProgress) {
        allLessons.filter { l ->
            val filterOk = when (activeFilter) {
                LearnFilter.ALL -> selectedCategory == null || l.category == selectedCategory
                LearnFilter.RISK_GUIDES -> l.category == LessonCategory.RISK
                LearnFilter.ARTICLES -> selectedCategory == null || l.category == selectedCategory
                LearnFilter.BOOKMARKED -> state.lessonProgress[l.id]?.bookmarked == true
            }
            val q = search.trim()
            val qOk = q.isEmpty() ||
                l.title.contains(q, ignoreCase = true) ||
                l.summary.contains(q, ignoreCase = true) ||
                l.body.contains(q, ignoreCase = true)
            filterOk && qOk
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Learn",
                        fontFamily = GeistFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 24.sp,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "Articles, risk guides & skill quizzes",
                        fontSize = 13.sp,
                        color = colors.textSecondary,
                    )
                }
                OutlinedButton(
                    onClick = onOpenGlossary,
                    modifier = Modifier.height(48.dp).testTag("learn_open_glossary_button"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Glossary (${GlossaryCatalog.terms.size})", fontSize = 12.sp)
                }
            }
        }

        // Mastery Progress Card
        item {
            val fraction = if (allLessons.isEmpty()) 0f else (completedCount.toFloat() / allLessons.size.toFloat()).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("CURRICULUM PROGRESS", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    Text("$completedCount / ${allLessons.size} completed", style = TracerTextStyles.mono13, color = colors.accent)
                }
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                    color = colors.accent,
                    trackColor = colors.hairline,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Saved: $bookmarkedCount", style = TracerTextStyles.mono11, color = colors.textSecondary)
                    Text(
                        text = if (avgQuizPct != null) "Quiz avg: $avgQuizPct%" else "Quiz avg: --",
                        style = TracerTextStyles.mono11,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search articles, risk guides, concepts") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search articles") },
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().testTag("learn_search_input"),
            )
        }

        // Filter Chips
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LearnFilter.entries.forEach { f ->
                    val tag = when (f) {
                        LearnFilter.RISK_GUIDES -> "learn_filter_risk"
                        LearnFilter.BOOKMARKED -> "learn_filter_saved"
                        LearnFilter.ARTICLES -> "learn_filter_articles"
                        LearnFilter.ALL -> "learn_filter_all"
                    }
                    FilterChip(
                        selected = activeFilter == f,
                        onClick = {
                            activeFilter = f
                            if (f != LearnFilter.ALL && f != LearnFilter.ARTICLES) {
                                selectedCategory = null
                            }
                        },
                        label = { Text(f.label) },
                        modifier = Modifier.testTag(tag),
                    )
                }
            }
        }

        // Interactive Quiz Challenge Card
        if (search.isBlank() && activeFilter != LearnFilter.BOOKMARKED) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.raisedSurface)
                        .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Quiz, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("INTERACTIVE SKILL QUIZ", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.accent)
                    }
                    Text(
                        text = "Test position sizing, risk-of-ruin math, and trading discipline with instant explanations.",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = colors.textPrimary,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuizTrack.entries.forEach { track ->
                            FilterChip(
                                selected = selectedQuizTrack == track,
                                onClick = { selectedQuizTrack = track },
                                label = { Text(track.label, fontSize = 12.sp) },
                            )
                        }
                    }
                    Button(
                        onClick = { onStartQuizChallenge(selectedQuizTrack) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("learn_start_quiz_button"),
                    ) {
                        Text("Start 5-question quiz (${selectedQuizTrack.label})", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
            }
        }

        // Featured Risk Management Guides Banner when browsing All or Risk Guides
        if (search.isBlank() && (activeFilter == LearnFilter.ALL || activeFilter == LearnFilter.RISK_GUIDES)) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("RISK MANAGEMENT GUIDES", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    }
                    TextButton(
                        onClick = onOpenCalculators,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Outlined.Calculate, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Calculators", fontSize = 12.sp, color = colors.accent)
                    }
                }
            }

            if (activeFilter == LearnFilter.ALL && selectedCategory == null) {
                items(riskLessons.take(3), key = { "risk_feat_${it.id}" }) { lesson ->
                    LessonArticleCard(
                        lesson = lesson,
                        status = state.lessonProgress[lesson.id]?.status,
                        bookmarked = state.lessonProgress[lesson.id]?.bookmarked ?: false,
                        onOpen = { onOpenLesson(lesson.id) },
                        onToggleBookmark = { onToggleBookmark(lesson.id) },
                    )
                }
            }
        }

        // Continue Reading + Today's Concept
        if (search.isBlank() && activeFilter == LearnFilter.ALL && selectedCategory == null) {
            if (inProgressLesson != null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.accent, RoundedCornerShape(10.dp))
                            .clickable { onOpenLesson(inProgressLesson.id) }
                            .padding(14.dp),
                    ) {
                        Text("CONTINUE READING", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.accent, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(inProgressLesson.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        Text("${inProgressLesson.category.title}  •  ${inProgressLesson.readMinutes} min read", fontSize = 12.sp, color = colors.textSecondary)
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                        .clickable { onOpenLesson(todaysConcept.id) }
                        .padding(14.dp),
                ) {
                    Text("TODAY'S CONCEPT", fontSize = 11.sp, letterSpacing = 0.8.sp, color = colors.accent, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(todaysConcept.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(todaysConcept.summary, fontSize = 13.sp, color = colors.textSecondary)
                }
            }

            item {
                Text("TOPICS (${LessonCategory.entries.size})", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
            }

            items(LessonCategory.entries, key = { "cat_${it.id}" }) { cat ->
                val catLessons = allLessons.filter { it.category == cat }
                val completed = catLessons.count { state.lessonProgress[it.id]?.status == "COMPLETED" }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                        .clickable { selectedCategory = cat }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cat.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.textPrimary)
                        Text(cat.description, fontSize = 12.sp, color = colors.textSecondary)
                    }
                    Text("$completed/${catLessons.size}", style = TracerTextStyles.mono13, color = colors.accent)
                }
            }
        } else {
            if (selectedCategory != null) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { selectedCategory = null }, modifier = Modifier.height(48.dp)) {
                            Text("All topics", color = colors.accent)
                        }
                        Text(" / ${selectedCategory!!.title}", fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    }
                }
            }

            if (filteredLessons.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (activeFilter == LearnFilter.BOOKMARKED) "No saved articles yet. Tap the bookmark icon on any guide." else "No articles match your search.",
                            fontSize = 14.sp,
                            color = colors.textSecondary,
                        )
                    }
                }
            } else {
                items(filteredLessons, key = { it.id }) { lesson ->
                    LessonArticleCard(
                        lesson = lesson,
                        status = state.lessonProgress[lesson.id]?.status,
                        bookmarked = state.lessonProgress[lesson.id]?.bookmarked ?: false,
                        onOpen = { onOpenLesson(lesson.id) },
                        onToggleBookmark = { onToggleBookmark(lesson.id) },
                    )
                }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}

@Composable
private fun LessonArticleCard(
    lesson: Lesson,
    status: String?,
    bookmarked: Boolean,
    onOpen: () -> Unit,
    onToggleBookmark: () -> Unit,
) {
    val colors = TracerThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onOpen)
            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = lesson.category.title.uppercase(),
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp,
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${lesson.readMinutes} min  •  ${lesson.quiz.size}Q quiz",
                    style = TracerTextStyles.mono11,
                    color = colors.textSecondary,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(lesson.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.textPrimary)
            Spacer(Modifier.height(2.dp))
            Text(lesson.summary, fontSize = 12.sp, color = colors.textSecondary, maxLines = 2)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (status == "COMPLETED") {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Completed",
                    tint = colors.profit,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onToggleBookmark) {
                Icon(
                    imageVector = if (bookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (bookmarked) "Remove bookmark" else "Bookmark article",
                    tint = if (bookmarked) colors.accent else colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private data class QuizDeckItem(
    val lesson: Lesson,
    val question: QuizQuestion,
)

@Composable
fun InteractiveQuizChallengeScreen(
    track: QuizTrack,
    hapticsEnabled: Boolean,
    onOpenLesson: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val colors = TracerThemeTokens.colors
    val view = LocalView.current
    var seed by remember { mutableIntStateOf(0) }

    val deck = remember(track, seed) {
        val pool = LearnLessonsExtended.allLessons
            .filter { track.category == null || it.category == track.category }
            .flatMap { lesson -> lesson.quiz.map { q -> QuizDeckItem(lesson, q) } }
        val offset = if (pool.isEmpty()) 0 else (seed * 3) % pool.size
        val rotated = if (pool.isEmpty()) emptyList() else pool.drop(offset) + pool.take(offset)
        rotated.take(5)
    }

    var currentIdx by remember(deck) { mutableIntStateOf(0) }
    var selectedOpt by remember(deck, currentIdx) { mutableStateOf<Int?>(null) }
    var correctCount by remember(deck) { mutableIntStateOf(0) }
    var finished by remember(deck) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("quiz_back_button")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Text(
                text = "SKILL QUIZ  •  ${track.label.uppercase()}",
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
            )
            Text(
                text = if (finished || deck.isEmpty()) "Done" else "${currentIdx + 1}/${deck.size}",
                style = TracerTextStyles.mono13,
                color = colors.accent,
            )
        }

        if (deck.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No quiz questions available for this topic.", color = colors.textSecondary)
            }
            return@Column
        }

        val progress = if (finished) 1f else (currentIdx + 1).toFloat() / deck.size.toFloat()
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
            color = colors.accent,
            trackColor = colors.hairline,
        )
        Spacer(Modifier.height(20.dp))

        if (finished) {
            val accuracy = ((correctCount.toDouble() / deck.size.toDouble()) * 100.0).toInt()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Quiz complete", fontFamily = GeistFontFamily, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                Text(
                    text = "$correctCount / ${deck.size} ($accuracy%)",
                    style = TracerTextStyles.mono40,
                    color = if (accuracy >= 60) colors.profit else colors.warning,
                )
                Text(
                    text = when {
                        accuracy >= 80 -> "Strong command of ${track.label.lowercase()} principles. Apply these checks consistently in your pre-trade routine."
                        accuracy >= 60 -> "Solid baseline. Revisit any missed guide below to tighten edge and risk math."
                        else -> "Review the Risk Management and Foundations guides before risking capital on live setups."
                    },
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = colors.textSecondary,
                )
                HairlineDivider()
                Text("ARTICLES COVERED IN THIS QUIZ", fontSize = 11.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                deck.map { it.lesson }.distinctBy { it.id }.forEach { l ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.hairline, RoundedCornerShape(8.dp))
                            .clickable { onOpenLesson(l.id) }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(l.title, fontSize = 14.sp, color = colors.textPrimary, modifier = Modifier.weight(1f))
                        Text("Read", fontSize = 12.sp, color = colors.accent)
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        seed++
                        currentIdx = 0
                        correctCount = 0
                        finished = false
                    },
                    modifier = Modifier.weight(1f).height(50.dp),
                ) {
                    Text("New questions")
                }
                Button(
                    onClick = onBack,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("quiz_finish_button"),
                ) {
                    Text("Done", fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            val item = deck[currentIdx]
            val q = item.question

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "${item.lesson.category.title}  •  ${item.lesson.title}",
                    fontSize = 12.sp,
                    color = colors.accent,
                )
                Text(
                    text = q.prompt,
                    fontFamily = GeistFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp,
                    lineHeight = 27.sp,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(4.dp))

                q.options.forEachIndexed { optIdx, optText ->
                    val answered = selectedOpt != null
                    val isPicked = selectedOpt == optIdx
                    val isCorrect = optIdx == q.correctIndex
                    val borderColor = when {
                        answered && isCorrect -> colors.profit
                        answered && isPicked && !isCorrect -> colors.loss
                        isPicked -> colors.accent
                        else -> colors.hairline
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface)
                            .border(1.5.dp, borderColor, RoundedCornerShape(10.dp))
                            .clickable(enabled = !answered) {
                                selectedOpt = optIdx
                                if (optIdx == q.correctIndex) {
                                    correctCount++
                                    if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                } else {
                                    if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag("quiz_option_$optIdx"),
                    ) {
                        Text(optText, fontSize = 15.sp, color = colors.textPrimary)
                    }
                }

                if (selectedOpt != null) {
                    val isRight = selectedOpt == q.correctIndex
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.raisedSurface)
                            .border(1.dp, if (isRight) colors.profit else colors.loss, RoundedCornerShape(10.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (isRight) "CORRECT" else "REVIEW NOTE",
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isRight) colors.profit else colors.loss,
                        )
                        Text(q.explanation, fontSize = 14.sp, lineHeight = 20.sp, color = colors.textPrimary)
                        TextButton(
                            onClick = { onOpenLesson(item.lesson.id) },
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Open full article: ${item.lesson.title}", fontSize = 12.sp, color = colors.accent)
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (currentIdx < deck.lastIndex) {
                        currentIdx++
                        selectedOpt = null
                    } else {
                        finished = true
                    }
                },
                enabled = selectedOpt != null,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("quiz_next_button"),
            ) {
                Text(
                    text = if (currentIdx < deck.lastIndex) "Next question" else "See results",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
