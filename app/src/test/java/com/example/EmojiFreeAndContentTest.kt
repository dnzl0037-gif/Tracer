package com.example

import com.example.core.AppConfig
import com.example.domain.SampleDataGenerator
import com.example.domain.learn.ExplainersAndPrompts
import com.example.domain.learn.GlossaryCatalog
import com.example.domain.learn.LearnLessonsExtended
import com.example.domain.legal.LegalDocuments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EmojiFreeAndContentTest {

    @Test
    fun `no emojis exist anywhere in Kotlin or XML source files`() {
        val candidateRoots = listOf(File("src/main"), File("app/src/main"))
        val mainDir = candidateRoots.firstOrNull { it.exists() }
            ?: error("Could not locate src/main directory from ${File(".").absolutePath}")

        val files = mainDir.walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }.toList()
        assertTrue("Expected source files under src/main", files.isNotEmpty())

        val violations = mutableListOf<String>()
        for (file in files) {
            val content = file.readText()
            var i = 0
            while (i < content.length) {
                val cp = content.codePointAt(i)
                if (isEmojiCodePoint(cp)) {
                    violations.add("${file.path}: U+${cp.toString(16).uppercase()}")
                }
                i += Character.charCount(cp)
            }
        }
        assertTrue("Found disallowed emoji characters: $violations", violations.isEmpty())
    }

    private fun isEmojiCodePoint(cp: Int): Boolean {
        return cp in 0x1F300..0x1FAFF ||
            cp in 0x2600..0x27BF ||
            cp == 0xFE0F ||
            cp == 0x200D
    }

    @Test
    fun `educational catalogs meet minimum counts and zero-emoji constraint`() {
        assertTrue(LearnLessonsExtended.allLessons.size >= 30)
        assertTrue(GlossaryCatalog.terms.size >= 150)
        assertEquals(60, ExplainersAndPrompts.reflectionPrompts.size)
        assertTrue(ExplainersAndPrompts.explainers.size >= 16)
    }

    @Test
    fun `legal placeholders are preserved cleanly`() {
        assertEquals("{COMPANY_NAME}", AppConfig.COMPANY_NAME)
        assertEquals("{COMPANY_ADDRESS}", AppConfig.COMPANY_ADDRESS)
        assertEquals("{SUPPORT_EMAIL}", AppConfig.SUPPORT_EMAIL)
        assertEquals("{GOVERNING_LAW_JURISDICTION}", AppConfig.GOVERNING_LAW_JURISDICTION)
        assertEquals("{REVIEWER_NAME}", AppConfig.REVIEWER_NAME)
        assertTrue(LegalDocuments.termsOfService.body.contains("{COMPANY_NAME}"))
        assertTrue(LegalDocuments.privacyPolicy.body.contains("{SUPPORT_EMAIL}"))
    }

    @Test
    fun `sample data generator builds 60 realistic demo trades`() {
        val (trades, legs) = SampleDataGenerator.generateSampleTrades("acc_default")
        assertEquals(60, trades.size)
        assertTrue(trades.all { it.demo })
        assertEquals(2, trades.count { it.closedAtMs == null })
        assertTrue(legs.size >= 60)
    }
}
