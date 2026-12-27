package com.example.puritysealprinter.generator

import kotlin.random.Random

/**
 * Composes a seal from a category's lexicon.
 *
 * A document is header, designation, invocation, declarations, wardings, vow
 * and signature, in that order, with the format deciding which of the outer
 * parts appear. The body is filled with whole sentences up to the requested
 * length, so nothing is ever cut off, and no sentence appears twice.
 *
 * Everything is derived from the request, so a request reproduces its text.
 */
class TextGenerator(private val packFor: (String) -> LanguagePack = Languages::get) {

    fun generate(request: GenerationRequest): SealDocument {
        var document = compose(request.copy(rerolls = emptyList()))
        for (role in request.rerolls) document = regenerate(document, role)
        return document
    }

    /** Replaces one section and leaves every other word of the document alone. */
    fun regenerate(document: SealDocument, role: Role): SealDocument {
        val old = document.section(role) ?: return document
        val request = document.request.copy(rerolls = document.request.rerolls + role)
        val count = request.rerolls.count { it == role }
        val random = Random(mix(request.seed, 7_919L * count + role.ordinal + 101 + 131L * document.category.ordinal))
        val pack = packFor(request.language)
        val lexicon = pack.lexicon(document.category)
        val others = document.sections.filter { it.role != role }.flatMap { it.sentences }

        val replacement: SealSection? = when (role) {
            Role.HEADER -> pick(lexicon.headers.filter { it !in old.sentences }, random)
                ?.let { single(role, it) }

            Role.DESIGNATION -> SealSection(
                role,
                listOf(
                    pack.designation(
                        lexicon.offices.random(random), lexicon.code, request.sealNumber, random,
                    ),
                ),
            )

            Role.SIGNATURE -> {
                var lines = old.sentences
                var tries = 0
                while (lines == old.sentences && tries++ < 8) {
                    lines = pack.signature(lexicon.signers.random(random), random)
                }
                SealSection(role, listOf(lines))
            }

            else -> {
                val pool = Pool(pack, lexicon, document.request, random, charge = chargeOf(document, lexicon))
                pool.reserve(others + old.sentences)
                val budget = old.sentences.sumOf { it.length + 1 }
                val fresh = ArrayList<String>()
                var used = 0
                val target = if (role == Role.VOW) old.sentences.size else Int.MAX_VALUE
                while (fresh.size < target) {
                    val room = if (fresh.isEmpty()) Int.MAX_VALUE else budget + budget / 10 - used
                    val next = pool.next(role, room, preferredLength = budget - used) ?: break
                    fresh += next
                    used += next.length + 1
                    if (used >= budget - budget / 10) break
                }
                if (fresh.isEmpty()) null else SealSection(role, paragraphs(role, fresh, document.format))
            }
        }

        if (replacement == null) return document.copy(request = request)
        return document.copy(
            request = request,
            sections = document.sections.map { if (it.role == role) replacement else it },
        )
    }

    private fun compose(request: GenerationRequest): SealDocument {
        val pack = packFor(request.language)
        val category = if (request.category == Category.RANDOM) {
            Category.concrete.random(Random(mix(request.seed, 1)))
        } else request.category
        val lexicon = pack.lexicon(category)
        val setup = Random(mix(request.seed, 1_009L + category.ordinal))

        val format = if (request.format == TextFormat.RANDOM) {
            listOf(
                TextFormat.HEADER, TextFormat.DESIGNATION, TextFormat.INVOCATION,
                TextFormat.SIGNATURE, TextFormat.MULTI,
            ).random(setup)
        } else request.format

        val random = request.format == TextFormat.RANDOM
        val withHeader = format != TextFormat.PURE && format != TextFormat.INVOCATION
        val withDesignation = format == TextFormat.DESIGNATION || (random && setup.nextInt(3) == 0)
        val withSignature = format == TextFormat.SIGNATURE || (random && setup.nextInt(3) == 0)
        val withVow = format != TextFormat.PURE

        val header = if (withHeader) lexicon.headers.random(setup) else null
        val designation = if (withDesignation) {
            pack.designation(lexicon.offices.random(setup), lexicon.code, request.sealNumber, setup)
        } else null
        val signature = if (withSignature) pack.signature(lexicon.signers.random(setup), setup) else null

        val target = request.targetChars.coerceIn(MIN_CHARS, MAX_CHARS)
        var length = (header?.length ?: 0) +
            (designation?.sumOf { it.length + 1 } ?: 0) +
            (signature?.sumOf { it.length + 1 } ?: 0)

        val body = Random(mix(request.seed, 2_003L + category.ordinal))
        val charge = lexicon.charges.random(body)
        val pool = Pool(pack, lexicon, request.copy(targetChars = target), body, charge)

        val invocation = ArrayList<String>()
        val declarations = ArrayList<String>()
        val wardings = ArrayList<String>()
        val vow = ArrayList<String>()
        val ceiling = target + target / 12

        fun add(into: MutableList<String>, role: Role, required: Boolean = false): Boolean {
            val room = if (required) Int.MAX_VALUE else ceiling - length
            // Mixed sentence lengths read better; only the last few are chosen to fit.
            val wanted = when {
                target < 260 -> 45
                target - length < 90 -> (target - length).coerceAtLeast(20)
                else -> 40 + body.nextInt(36)
            }
            val sentence = pool.next(role, room, wanted) ?: return false
            into += sentence
            length += sentence.length + 1
            return true
        }

        // The vow and one declaration are what make it a seal at all.
        if (withVow) add(vow, Role.VOW, required = true)
        add(declarations, Role.DECLARATION, required = true)
        add(wardings, Role.WARDING)
        add(invocation, Role.INVOCATION)

        // A long document earns a longer invocation and a fuller close.
        if (target >= 900) add(invocation, Role.INVOCATION)
        if (target >= 1100 && withVow) add(vow, Role.VOW)

        var declarationTurn = true
        var misses = 0
        while (length < target - target / 14 && misses < 2) {
            val ok = if (declarationTurn) add(declarations, Role.DECLARATION) else add(wardings, Role.WARDING)
            misses = if (ok) 0 else misses + 1
            // Two declarations for each warding keeps the tone a statement, not a curse.
            declarationTurn = if (declarationTurn) declarations.size % 2 == 1 else true
        }

        val sections = ArrayList<SealSection>()
        header?.let { sections += single(Role.HEADER, it) }
        designation?.let { sections += SealSection(Role.DESIGNATION, listOf(it)) }
        for ((role, list) in listOf(
            Role.INVOCATION to invocation,
            Role.DECLARATION to declarations,
            Role.WARDING to wardings,
            Role.VOW to vow,
        )) {
            if (list.isNotEmpty()) sections += SealSection(role, paragraphs(role, list, format))
        }
        signature?.let { sections += SealSection(Role.SIGNATURE, listOf(it)) }

        return SealDocument(request, category, format, sections)
    }

    private fun chargeOf(document: SealDocument, lexicon: Lexicon): String {
        val text = document.sections.flatMap { it.sentences }.joinToString(" ").lowercase()
        return lexicon.charges.firstOrNull { it in text } ?: lexicon.charges.first()
    }

    private fun paragraphs(role: Role, sentences: List<String>, format: TextFormat): List<List<String>> {
        val size = when {
            role == Role.VOW -> 4
            format == TextFormat.MULTI -> 3
            else -> 6
        }
        return sentences.chunked(size)
    }

    private fun single(role: Role, line: String) = SealSection(role, listOf(listOf(line)))

    private fun pick(list: List<String>, random: Random): String? =
        if (list.isEmpty()) null else list.random(random)

    /** Draws unused sentences for one document. */
    private class Pool(
        private val pack: LanguagePack,
        private val lexicon: Lexicon,
        private val request: GenerationRequest,
        private val random: Random,
        private val charge: String,
    ) {
        private val used = HashSet<String>()
        private val templateUse = HashMap<String, Int>()
        private val rationed = HashMap<String, Int>()
        private var drawn = 0

        /** Long documents may return to a sentence shape; short ones never do. */
        private val templateLimit = 1 + request.targetChars / 1500

        fun reserve(sentences: List<String>) = sentences.forEach { note(it) }

        private fun note(sentence: String) {
            used += sentence
            drawn++
            val lower = sentence.lowercase()
            for (word in pack.rationedWords) if (word in lower) rationed[word] = (rationed[word] ?: 0) + 1
        }

        private fun worn(sentence: String): Boolean {
            val lower = sentence.lowercase()
            val allowance = 1 + drawn / 5
            return pack.rationedWords.any { it in lower && (rationed[it] ?: 0) >= allowance }
        }

        private data class Candidate(val text: String, val template: String?)

        fun next(role: Role, room: Int, preferredLength: Int): String? {
            val written = when (role) {
                Role.INVOCATION -> lexicon.invocations
                Role.DECLARATION -> lexicon.declarations
                Role.WARDING -> lexicon.wardings
                Role.VOW -> lexicon.vows
                else -> return null
            }.filter { it !in used && it.length < room }.map { Candidate(it, null) }

            val templates = when (role) {
                Role.DECLARATION -> pack.declarationTemplates
                Role.WARDING -> pack.wardingTemplates
                Role.VOW -> pack.vowTemplates
                else -> emptyList()
            }
            val built = templates
                .filter { (templateUse[it] ?: 0) < templateLimit }
                .map { Candidate(fill(it), it) }
                .filter { it.text !in used && it.text.length < room }

            // The hand-written lines carry the category's voice, so they lead.
            var source = when {
                written.isEmpty() -> built
                built.isEmpty() -> written
                role == Role.VOW -> if (random.nextInt(8) == 0) built else written
                random.nextInt(4) == 0 -> built
                else -> written
            }
            if (source.isEmpty()) return null
            val fresh = source.filter { !worn(it.text) }
            if (fresh.isNotEmpty()) {
                source = fresh
            } else {
                val other = (if (source === written) built else written).filter { !worn(it.text) }
                if (other.isNotEmpty()) source = other
            }

            // Of a few random candidates, take the one nearest the wanted length.
            val choice = List(3) { source.random(random) }
                .minBy { kotlin.math.abs(it.text.length - preferredLength) }
            note(choice.text)
            choice.template?.let { templateUse[it] = (templateUse[it] ?: 0) + 1 }
            return choice.text
        }

        private fun fill(template: String): String {
            val vice = lexicon.vices.random(random)
            val vice2 = lexicon.vices.filter { it != vice }.random(random)
            val virtue = lexicon.virtues.random(random)
            val virtue2 = lexicon.virtues.filter { it != virtue }.random(random)
            return template
                .replace("{foe}", lexicon.foes.random(random))
                .replace("{vice2}", vice2)
                .replace("{vice}", vice)
                .replace("{virtue2}", virtue2)
                .replace("{virtue}", virtue)
                .replace("{Virtue}", virtue.capitalised())
                .replace("{charge}", charge)
                .replace("{duty}", lexicon.duties.random(random))
                .capitalised()
        }

        private fun String.capitalised(): String = replaceFirstChar { it.uppercaseChar() }
    }

    companion object {
        const val MIN_CHARS = 40
        const val MAX_CHARS = 6000

        /** splitmix64, so neighbouring seeds do not produce neighbouring documents. */
        private fun mix(seed: Long, salt: Long): Long {
            var z = seed + salt * -0x61c8864680b583ebL
            z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
            z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
            return z xor (z ushr 31)
        }
    }
}
