package com.example.puritysealprinter.generator

/** A purity seal category. RANDOM resolves to one of the others when generating. */
enum class Category(val letter: Char, val title: String, val purpose: String) {
    GENERAL('A', "General Imperial Purity", "Loyalty, faith, purity and duty"),
    INQUISITION('B', "Inquisition Seal", "Directives of the Holy Ordos"),
    ANTI_CHAOS('C', "Anti-Chaos", "Against the Ruinous Powers"),
    ANTI_XENOS('D', "Anti-Xenos", "Against the alien"),
    ANTI_TYRANID('E', "Anti-Genestealer / Tyranid", "Against infestation and infiltration"),
    EXORCISM('F', "Anti-Daemon / Exorcism", "Banishment and consecration"),
    WARDING('G', "Protection / Warding", "Wards for armour, gear and bearers"),
    WEAPON('H', "Weapon Consecration", "For weapons and munitions"),
    ARMOUR('I', "Armour & Vehicle", "Sanctification of machines of war"),
    OATH_DUTY('J', "Oath of Duty", "A personal oath of service"),
    OATH_SILENCE('K', "Oath of Silence", "Secrecy and sealed knowledge"),
    BATTLE_VOW('L', "Battlefield Vow", "Courage in combat"),
    MARTYRDOM('M', "Martyrdom / Sacrifice", "Devotion unto death"),
    MEDICAL('N', "Medical / Preservation", "For medicae and their tools"),
    MECHANICUS('O', "Mechanicus / Machine Spirit", "Rites of the Omnissiah"),
    DEATHWATCH('P', "Deathwatch", "The long vigil against the xenos"),
    SORORITAS('Q', "Sororitas / Ecclesiarchy", "Fervent devotion"),
    CHAPTER('R', "Space Marine Oaths", "Vows of the battle-brother"),
    FORBIDDEN('S', "Warning / Forbidden", "Restricted and dangerous things"),
    RANDOM('T', "Random Imperial Document", "Anything the scribes see fit");

    companion object {
        val concrete: List<Category> get() = entries.filter { it != RANDOM }
        fun byName(name: String?): Category = entries.firstOrNull { it.name == name } ?: GENERAL
    }
}

enum class TextFormat(val title: String) {
    PURE("Pure text"),
    HEADER("With header"),
    DESIGNATION("With Imperial designation"),
    INVOCATION("With concluding invocation"),
    SIGNATURE("With signature / authority"),
    MULTI("Multi-paragraph"),
    RANDOM("Random Imperial document");

    companion object {
        fun byName(name: String?): TextFormat = entries.firstOrNull { it.name == name } ?: HEADER
    }
}

enum class LengthPreset(val title: String, val chars: Int) {
    SHORT("Short", 160),
    MEDIUM("Medium", 340),
    LONG("Long", 700),
    EXTRA_LONG("Extra Long", 1400),
    CUSTOM("Custom", 0);

    companion object {
        fun byName(name: String?): LengthPreset = entries.firstOrNull { it.name == name } ?: MEDIUM
    }
}

enum class Role { HEADER, DESIGNATION, INVOCATION, DECLARATION, WARDING, VOW, SIGNATURE }

val Role.title: String
    get() = when (this) {
        Role.HEADER -> "Header"
        Role.DESIGNATION -> "Designation"
        Role.INVOCATION -> "Invocation"
        Role.DECLARATION -> "Declaration"
        Role.WARDING -> "Warding"
        Role.VOW -> "Closing vow"
        Role.SIGNATURE -> "Signature"
    }

/**
 * Everything needed to reproduce a document. The same request against the same
 * phrase library always yields the same text.
 */
data class GenerationRequest(
    val category: Category,
    val format: TextFormat,
    val targetChars: Int,
    val seed: Long,
    /** Sections rerolled since the first composition, oldest first. */
    val rerolls: List<Role> = emptyList(),
    val sealNumber: Boolean = true,
    val language: String = "en",
    /** [Emblem.AUTO], [Emblem.NONE] or an [Emblem.id]. */
    val emblem: String = Emblem.NONE,
)

data class SealSection(val role: Role, val paragraphs: List<List<String>>) {
    val sentences: List<String> get() = paragraphs.flatten()
}

data class SealDocument(
    val request: GenerationRequest,
    /** The category actually used; never RANDOM. */
    val category: Category,
    val format: TextFormat,
    val sections: List<SealSection>,
) {
    fun section(role: Role): SealSection? = sections.firstOrNull { it.role == role }

    /** The editable text form. See [Markup] for the line prefixes. */
    fun toMarkup(): String {
        val blocks = ArrayList<String>()
        val auto = request.emblem == Emblem.AUTO
        val head = if (auto) Emblem.forCategory(category).takeIf { format != TextFormat.PURE } else Emblem.byId(request.emblem)
        head?.let { blocks += Markup.EMBLEM + it.id }
        for (section in sections) {
            when (section.role) {
                Role.HEADER -> blocks += section.sentences.joinToString("\n") { Markup.HEADING + it }
                Role.DESIGNATION, Role.SIGNATURE -> {
                    val lines = section.sentences.joinToString("\n") { Markup.CENTER + it }
                    val badge = if (auto && section.role == Role.SIGNATURE) {
                        Emblem.forSigner(section.sentences, category)?.takeIf { it != head }
                    } else null
                    blocks += if (badge == null) lines else Markup.SMALL_EMBLEM + badge.id + "\n" + lines
                }
                else -> {
                    if (section.role == Role.VOW && blocks.isNotEmpty()) blocks += Markup.DIVIDER
                    section.paragraphs.forEach { blocks += it.joinToString(" ") }
                }
            }
        }
        return blocks.joinToString("\n\n")
    }

    fun characterCount(): Int = Markup.plainText(toMarkup()).length
}
