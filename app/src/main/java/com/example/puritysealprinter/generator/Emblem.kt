package com.example.puritysealprinter.generator

/**
 * The emblems of the seal font, and where each one belongs.
 *
 * The first ten come from the "extra" row of the Caliban Angelus atlas, which
 * is a Dark Angels set. [meaning] says what each stands for; WATCHER and
 * FIRE_SUPPORT are the likeliest reading of their shape, not a documented one.
 */
enum class Emblem(
    val id: String,
    val title: String,
    val meaning: String,
    glyph: Int,
    /** Height at the head of a seal, in text heights. */
    val lines: Float,
) {
    CRUX("crux", "Crux Terminatus", "Honour badge of Terminator armour", 0xE000, 2.6f),
    DEATHWING("deathwing", "Broken winged sword", "Deathwing, the veteran First Company", 0xE001, 3.4f),
    KEY("key", "Key", "Things locked away; Dark Angels secrets", 0xE002, 3.2f),
    SKULL("skull", "Skull", "Badge of a Chaplain", 0xE003, 2.6f),
    SWORD("sword", "Sword", "Arms, and the mark of a veteran", 0xE004, 3.2f),
    WATCHER("watcher", "Hooded figure", "Probably a Watcher in the Dark: silent guardian", 0xE005, 2.6f),
    FIRE_SUPPORT("fire", "Burst", "Probably the fire support squad marking", 0xE006, 2.2f),
    CHAPTER("chapter", "Winged sword", "Chapter badge of the Dark Angels", 0xE007, 2.8f),
    AQUILA("aquila", "Imperial Aquila", "The Imperium itself; also worn by Captains", 0xE008, 2.6f),
    BATTLELINE("battleline", "Two-headed arrow", "Battleline squad marking", 0xE009, 1.5f),

    // Not in the atlas; drawn for this app.
    HELIX("helix", "Prime helix", "Badge of an Apothecary", 0xE00A, 3.0f),
    LAUREL("laurel", "Laurel wreath", "Honour for valour; the standard bearer", 0xE00B, 2.8f),
    COG("cog", "Cogwheel", "The Machine Cult", 0xE00C, 2.8f);

    val glyph: String = glyph.toChar().toString()

    companion object {
        const val AUTO = "auto"
        const val NONE = "none"

        fun byId(id: String): Emblem? = entries.firstOrNull { it.id == id.lowercase() }

        /** What stands at the head of a seal of this category. */
        fun forCategory(category: Category): Emblem = when (category) {
            Category.ANTI_CHAOS, Category.EXORCISM, Category.MARTYRDOM -> SKULL
            Category.ANTI_TYRANID -> FIRE_SUPPORT
            Category.WARDING, Category.ARMOUR -> CRUX
            Category.WEAPON -> SWORD
            Category.OATH_SILENCE -> WATCHER
            Category.BATTLE_VOW -> LAUREL
            Category.MEDICAL -> HELIX
            Category.MECHANICUS -> COG
            Category.CHAPTER -> CHAPTER
            Category.FORBIDDEN -> KEY
            // Authority, xenos and faith all speak for the Imperium. The Inquisition, the
            // Deathwatch and the Sororitas have badges of their own that the atlas lacks.
            else -> AQUILA
        }

        private val chaplain = listOf("Chaplain", "Capellanus")
        private val apothecary = listOf("Apothecar", "Medic", "Chirurg", "Hospital")
        private val machineCult = listOf(
            "Magos", "Enginseer", "Tech-Priest", "Techmarine", "Logis", "Sacerdos Martis", "Lexmechanicus",
        )
        private val captain = listOf("Captain", "Capitaneus")

        /** The badge the signer would wear, or null when the atlas has none for the office. */
        fun forSigner(signature: List<String>, category: Category): Emblem? {
            fun any(words: List<String>) = signature.any { line -> words.any { it in line } }
            return when {
                any(chaplain) -> SKULL
                any(apothecary) -> HELIX
                any(machineCult) -> COG
                any(captain) -> AQUILA
                category != Category.CHAPTER -> null
                any(listOf("Veteranus")) -> DEATHWING
                any(listOf("Brother", "Frater")) -> BATTLELINE
                else -> null
            }
        }
    }
}
