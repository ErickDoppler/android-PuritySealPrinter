package com.example.puritysealprinter.generator

/**
 * The one text representation shared by the generator, the editor, the library,
 * the preview and the printer:
 *
 *  `# ` at the start of a line  heading: centred and bold
 *  `= ` at the start of a line  centred line
 *  `---` on its own             ornamental divider
 *  `@ skull`                    an emblem, by its [Emblem.id]; `@@ skull` is a small one
 *  a blank line                 paragraph break
 */
object Markup {
    const val HEADING = "# "
    const val CENTER = "= "
    const val DIVIDER = "---"
    const val EMBLEM = "@ "
    const val SMALL_EMBLEM = "@@ "

    enum class Kind { HEADING, CENTER, BODY, DIVIDER, BLANK, EMBLEM, SMALL_EMBLEM }

    data class Block(val kind: Kind, val text: String = "")

    fun parse(markup: String): List<Block> {
        val out = ArrayList<Block>()
        for (raw in markup.replace("\r", "").split("\n")) {
            val line = raw.trim()
            when {
                line.isEmpty() -> if (out.isNotEmpty() && out.last().kind != Kind.BLANK) out += Block(Kind.BLANK)
                emblemIn(line) != null -> out += Block(
                    if (line.startsWith("@@")) Kind.SMALL_EMBLEM else Kind.EMBLEM, emblemIn(line)!!.id,
                )
                line == DIVIDER -> out += Block(Kind.DIVIDER)
                line.startsWith("#") -> line.drop(1).trim().takeIf { it.isNotEmpty() }
                    ?.let { out += Block(Kind.HEADING, it) }
                line.startsWith("=") -> line.drop(1).trim().takeIf { it.isNotEmpty() }
                    ?.let { out += Block(Kind.CENTER, it) }
                else -> out += Block(Kind.BODY, line)
            }
        }
        while (out.isNotEmpty() && out.last().kind == Kind.BLANK) out.removeAt(out.lastIndex)
        return out
    }

    /** Null for ordinary text that merely starts with an at sign. */
    private fun emblemIn(line: String): Emblem? =
        if (line.startsWith("@")) Emblem.byId(line.trimStart('@').trim()) else null

    /** The words only, for the clipboard and for character counts. */
    fun plainText(markup: String): String = parse(markup)
        .joinToString("\n") {
            when (it.kind) {
                Kind.DIVIDER, Kind.BLANK, Kind.EMBLEM, Kind.SMALL_EMBLEM -> ""
                else -> it.text
            }
        }
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()

    fun isEmpty(markup: String): Boolean = plainText(markup).isBlank()

    /** A short label for lists: the first heading, else the first words. */
    fun title(markup: String): String {
        val blocks = parse(markup)
        val first = blocks.firstOrNull { it.kind == Kind.HEADING }
            ?: blocks.firstOrNull { it.kind == Kind.BODY || it.kind == Kind.CENTER }
        val text = first?.text ?: return "Untitled seal"
        return if (text.length <= 48) text else text.take(45).substringBeforeLast(' ') + "..."
    }
}
