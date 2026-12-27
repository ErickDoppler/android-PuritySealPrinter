package com.example.puritysealprinter

import com.example.puritysealprinter.generator.Category
import com.example.puritysealprinter.generator.Emblem
import com.example.puritysealprinter.generator.GenerationRequest
import com.example.puritysealprinter.generator.Languages
import com.example.puritysealprinter.generator.LengthPreset
import com.example.puritysealprinter.generator.Markup
import com.example.puritysealprinter.generator.Role
import com.example.puritysealprinter.generator.SealDocument
import com.example.puritysealprinter.generator.TextFormat
import com.example.puritysealprinter.generator.TextGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GeneratorTest {
    private val generator = TextGenerator()

    private fun request(
        category: Category,
        format: TextFormat = TextFormat.HEADER,
        chars: Int = 340,
        seed: Long = 1,
        language: String = "en",
    ) = GenerationRequest(category, format, chars, seed, language = language)

    private val languages = Languages.available.map { it.code }

    private val bodyRoles = setOf(Role.INVOCATION, Role.DECLARATION, Role.WARDING, Role.VOW)

    private fun body(document: SealDocument) =
        document.sections.filter { it.role in bodyRoles }.flatMap { it.sentences }

    @Test
    fun everyCategoryFormatAndLengthComposesWellFormedDocuments() {
        for (language in languages) for (category in Category.entries) for (format in TextFormat.entries) {
            for (length in LengthPreset.entries.filter { it != LengthPreset.CUSTOM }) {
                for (seed in 1L..12L) {
                    val document = generator.generate(request(category, format, length.chars, seed, language))
                    val where = "$language $category $format $length seed $seed"
                    val sentences = body(document)
                    assertTrue("$where is empty", sentences.isNotEmpty())
                    assertEquals("$where repeats a sentence", sentences.size, sentences.toSet().size)
                    for (sentence in sentences) {
                        assertTrue("$where: unfilled slot in $sentence", '{' !in sentence)
                        assertTrue("$where: unfinished: $sentence", sentence.last() in ".!?")
                        assertTrue("$where: lower-case start: $sentence", !sentence.first().isLowerCase())
                    }
                    assertTrue("$where has no declaration", document.section(Role.DECLARATION) != null)
                    assertNotEquals("$where kept RANDOM", Category.RANDOM, document.category)
                }
            }
        }
    }

    @Test
    fun theSameRequestAlwaysWritesTheSameText() {
        for (category in Category.entries) {
            val r = request(category, TextFormat.RANDOM, 700, 4242)
            assertEquals(generator.generate(r).toMarkup(), TextGenerator().generate(r).toMarkup())
        }
    }

    @Test
    fun differentSeedsWriteDifferentText() {
        val texts = (1L..50L).map { generator.generate(request(Category.INQUISITION, seed = it)).toMarkup() }
        assertEquals(50, texts.toSet().size)
    }

    @Test
    fun lengthFollowsTheRequest() {
        for (language in languages) for (category in Category.concrete) for (seed in 1L..10L) {
            for (chars in listOf(340, 700, 1400, 2500)) {
                val actual = generator.generate(request(category, TextFormat.HEADER, chars, seed, language)).characterCount()
                assertTrue("$language $category $chars seed $seed gave $actual", actual in (chars * 80 / 100)..(chars * 118 / 100))
            }
            val short = generator.generate(request(category, TextFormat.PURE, 160, seed, language)).characterCount()
            assertTrue("$language $category short seed $seed gave $short", short in 60..215)
        }
    }

    @Test
    fun veryLongRequestsStayWithoutRepetition() {
        for (language in languages) for (category in Category.concrete) {
            val document = generator.generate(request(category, TextFormat.MULTI, 6000, 9, language))
            val sentences = body(document)
            assertEquals(sentences.size, sentences.toSet().size)
            assertTrue("$category only reached ${document.characterCount()}", document.characterCount() >= 2500)
        }
    }

    @Test
    fun formatsControlTheOuterParts() {
        fun roles(format: TextFormat) =
            generator.generate(request(Category.GENERAL, format)).sections.map { it.role }
        assertTrue(Role.HEADER !in roles(TextFormat.PURE))
        assertTrue(Role.VOW !in roles(TextFormat.PURE))
        assertTrue(Role.HEADER in roles(TextFormat.HEADER))
        assertTrue(Role.DESIGNATION in roles(TextFormat.DESIGNATION))
        assertTrue(Role.SIGNATURE in roles(TextFormat.SIGNATURE))
        assertEquals(Role.VOW, roles(TextFormat.INVOCATION).last())
    }

    @Test
    fun rerollingOneSectionLeavesTheOthersAlone() {
        for (language in languages) for (category in Category.concrete) {
            val original = generator.generate(request(category, TextFormat.SIGNATURE, 700, 5, language))
            for (role in original.sections.map { it.role }) {
                val changed = generator.regenerate(original, role)
                assertNotEquals("$category $role did not change", original.section(role), changed.section(role))
                assertEquals(
                    original.sections.filter { it.role != role },
                    changed.sections.filter { it.role != role },
                )
                // And the reroll is part of the recipe.
                assertEquals(changed.toMarkup(), generator.generate(changed.request).toMarkup())
                val sentences = body(changed)
                assertEquals(sentences.size, sentences.toSet().size)
            }
        }
    }

    @Test
    fun wornWordsAreRationed() {
        for (language in languages) for (category in Category.concrete) for (seed in 1L..10L) {
            val sentences = body(generator.generate(request(category, TextFormat.HEADER, 1400, seed, language)))
            for (word in Languages.get(language).rationedWords) {
                val using = sentences.count { word in it.lowercase() }
                assertTrue("$language $category seed $seed uses $word in $using of ${sentences.size}", using <= sentences.size / 2)
            }
        }
    }

    @Test
    fun markupParsesAndStripsItsPrefixes() {
        val blocks = Markup.parse("# Title\n= Centre\n\n\n\nBody\n---\n")
        assertEquals(
            listOf(
                Markup.Kind.HEADING, Markup.Kind.CENTER, Markup.Kind.BLANK, Markup.Kind.BODY, Markup.Kind.DIVIDER,
            ),
            blocks.map { it.kind },
        )
        assertEquals("Title\nCentre\n\nBody", Markup.plainText("# Title\n= Centre\n\nBody\n---"))
    }

    @Test
    fun everySealCarriesTheEmblemOfItsCategoryAndSigner() {
        for (language in languages) for (category in Category.concrete) for (seed in 1L..20L) {
            val document = generator.generate(
                request(category, TextFormat.SIGNATURE, 340, seed, language).copy(emblem = Emblem.AUTO),
            )
            val blocks = Markup.parse(document.toMarkup())
            val head = Emblem.forCategory(category)
            assertEquals(Markup.Block(Markup.Kind.EMBLEM, head.id), blocks.first())
            val signature = document.section(Role.SIGNATURE)!!.sentences
            val badge = blocks.firstOrNull { it.kind == Markup.Kind.SMALL_EMBLEM }?.text
            if (signature.any { "Chaplain" in it || "Capellanus" in it }) {
                assertEquals(if (head == Emblem.SKULL) null else "skull", badge)
            }
            assertEquals(document.copy(request = document.request.copy(emblem = Emblem.NONE)).characterCount(),
                document.characterCount())
        }
        assertEquals(Markup.Kind.BODY, Markup.parse("@ nobody in particular").single().kind)
    }

    /** Not an assertion: writes documents to build/samples.txt for a human to read. */
    @Test
    fun writeSamples() {
        val text = buildString {
            for (language in languages) for (category in Category.concrete) {
                appendLine("==================== $language ${category.title}")
                appendLine(generator.generate(request(category, TextFormat.SIGNATURE, 420, 7, language)).toMarkup())
            }
            appendLine("==================== long")
            appendLine(generator.generate(request(Category.INQUISITION, TextFormat.MULTI, 1400, 11)).toMarkup())
        }
        File("build/samples.txt").writeText(text)
    }
}
