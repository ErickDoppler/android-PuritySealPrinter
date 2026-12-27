package com.example.puritysealprinter.generator

/**
 * The words of one category. Every sentence in one lexicon has to be able to
 * stand beside every other one: that is what keeps a document from
 * contradicting itself.
 *
 * The slot lists feed the sentence templates and each entry must be
 * grammatical wherever its slot appears:
 *  - [foes]     singular noun phrase ("the heretic")
 *  - [vices]    uncountable noun ("doubt")
 *  - [virtues]  uncountable noun ("vigilance")
 *  - [charges]  singular, the thing or person sealed ("this armour")
 *  - [duties]   singular noun without an article ("vigil")
 */
data class Lexicon(
    val code: String,
    val headers: List<String>,
    val offices: List<String>,
    val invocations: List<String>,
    val declarations: List<String>,
    val wardings: List<String>,
    val vows: List<String>,
    val signers: List<String>,
    val foes: List<String>,
    val vices: List<String>,
    val virtues: List<String>,
    val charges: List<String>,
    val duties: List<String>,
)

/** One language: a lexicon per category plus the grammar that is shared. */
interface LanguagePack {
    val code: String
    val title: String
    fun lexicon(category: Category): Lexicon
    val declarationTemplates: List<String>
    val wardingTemplates: List<String>
    val vowTemplates: List<String>

    /** Designation lines under a header; [office] is from the category. */
    fun designation(office: String, code: String, sealNumber: Boolean, random: kotlin.random.Random): List<String>

    /** The closing authority lines. */
    fun signature(signer: String, random: kotlin.random.Random): List<String>

    /** Words that wear thin quickly; the generator rations them. */
    val rationedWords: List<String>
}

object Languages {
    private val packs: Map<String, LanguagePack> = listOf(HighGothicPack, EnglishPack, MixedPack).associateBy { it.code }
    fun get(code: String): LanguagePack = packs[code] ?: EnglishPack
    val available: List<LanguagePack> get() = packs.values.toList()
}
