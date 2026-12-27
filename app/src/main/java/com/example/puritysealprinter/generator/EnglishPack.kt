package com.example.puritysealprinter.generator

import kotlin.random.Random

/**
 * The English phrase library: original writing in the manner of the setting,
 * apart from a handful of short, widely known mottoes.
 */
object EnglishPack : LanguagePack {
    override val code = "en"
    override val title = "English"

    override val rationedWords = listOf("emperor", "pur", "holy", "faith")

    override val declarationTemplates = listOf(
        "Let {virtue} be the measure of {charge}.",
        "Where {vice} takes root, {virtue} shall tear it out.",
        "Let it be recorded that {charge} is held to the law of {virtue}.",
        "By {virtue} is {charge} known, and by {virtue} is it judged.",
        "No measure of {vice} shall be suffered within {charge}.",
        "Let {virtue} burn where the light of lesser things has failed.",
        "{Virtue} is demanded, and {virtue} shall be given.",
        "Let none who look upon this seal doubt the {virtue2} of {charge}.",
        "What {virtue} has bound, {vice} shall not unmake.",
        "Let {charge} be weighed, and let no want of {virtue} be found.",
        "In the hour of trial, let {virtue} answer before {vice} may speak.",
        "Let {virtue} and {virtue2} stand as twin sentinels over {charge}.",
    )

    override val wardingTemplates = listOf(
        "Let {foe} find no purchase upon {charge}.",
        "Against {foe}, let {virtue} stand as a wall.",
        "Let every door be barred against {vice}.",
        "The hand of {foe} shall wither before it touches {charge}.",
        "Neither {vice} nor {vice2} shall take hold here.",
        "To {foe} is granted neither pity nor passage.",
        "When {vice} whispers, let {charge} give no answer.",
        "Let the name of {foe} be struck from every roll.",
        "Should {foe} draw near, let ruin be the only greeting.",
        "Cast out {vice}, and let it find no road of return.",
        "Though {foe} come by night, {virtue} keeps the watch.",
        "Let {vice} perish where it is found.",
    )

    override val vowTemplates = listOf(
        "Unto the last breath, the {duty} endures.",
        "So is the {duty} sworn, and so shall it be kept.",
        "Until death releases it, the {duty} stands.",
        "Let the {duty} be finished, or let none return to report it.",
    )

    private val sectors = listOf(
        "Veraxis", "Haldron Reach", "Morvane", "Ostia Tertius", "Calyx Minor", "Dravon Gate",
        "Seraphine Deep", "Vhalmar", "Ixion Verge", "Brannoch", "Thessaly Null", "Corvane",
        "Aurigan Drift", "Kestral Secundus",
    )

    private val bastions = listOf(
        "the Bastion of Saint Ilvara", "the Reliquary of Ash", "the Ninth Scriptorium",
        "the Citadel Mordaunt", "the Chapel of the Iron Vigil", "the Vaults of Quiet Ledgers",
        "the Sanctum of the Seventh Bell", "the Tithe-Hall of Korrun",
    )

    private val names = listOf(
        "Alaric Vhol", "Severina Kast", "Octavian Drume", "Ysolde Marrek", "Cassian Thorne",
        "Hadria Voss", "Lucan Ferrox", "Mirelle Ostrane", "Corvin Hale", "Theodora Quill",
        "Matthias Gorran", "Isaura Penhallow",
    )

    private val sisterNames = listOf(
        "Severina Kast", "Ysolde Marrek", "Hadria Voss", "Mirelle Ostrane", "Theodora Quill",
        "Isaura Penhallow",
    )

    private val brotherNames = listOf("Kaidan", "Varro", "Tauron", "Malach", "Severan", "Orsino")

    override fun designation(office: String, code: String, sealNumber: Boolean, random: Random): List<String> {
        val lines = ArrayList<String>()
        lines += office
        lines += when (random.nextInt(3)) {
            0 -> "Sector ${sectors.random(random)}"
            1 -> "Sanctioned at ${bastions.random(random)}"
            else -> "Entered ${three(random)}.${three(random)}.M41"
        }
        if (sealNumber) {
            val letters = "IVXKMR"
            val suffix = "${letters[random.nextInt(letters.length)]}${letters[random.nextInt(letters.length)]}"
            lines += "Seal $code-${1000 + random.nextInt(9000)}/$suffix"
        }
        return lines
    }

    private fun three(random: Random): String = (1 + random.nextInt(999)).toString().padStart(3, '0')

    override fun signature(signer: String, random: Random): List<String> = when {
        signer.startsWith("Battle-Brother") || signer.startsWith("Brother-") ->
            listOf("Sworn by", "$signer ${brotherNames.random(random)}")
        signer.startsWith("Sister") || signer == "Canoness" ->
            listOf("Sealed by the hand of", "$signer ${sisterNames.random(random)}")
        else -> listOf("Sealed by the hand of", "$signer ${names.random(random)}")
    }

    override fun lexicon(category: Category): Lexicon = when (category) {
        Category.GENERAL, Category.RANDOM -> general
        Category.INQUISITION -> inquisition
        Category.ANTI_CHAOS -> antiChaos
        Category.ANTI_XENOS -> antiXenos
        Category.ANTI_TYRANID -> antiTyranid
        Category.EXORCISM -> exorcism
        Category.WARDING -> warding
        Category.WEAPON -> weapon
        Category.ARMOUR -> armour
        Category.OATH_DUTY -> oathDuty
        Category.OATH_SILENCE -> oathSilence
        Category.BATTLE_VOW -> battleVow
        Category.MARTYRDOM -> martyrdom
        Category.MEDICAL -> medical
        Category.MECHANICUS -> mechanicus
        Category.DEATHWATCH -> deathwatch
        Category.SORORITAS -> sororitas
        Category.CHAPTER -> chapter
        Category.FORBIDDEN -> forbidden
    }

    private val general = Lexicon(
        code = "IMP",
        headers = listOf(
            "Seal of Imperial Purity", "In the Name of the God-Emperor", "By the Grace of the Golden Throne",
            "A Testament of Loyal Service", "Let This Be Witnessed",
        ),
        offices = listOf("Departmentum Ministorum", "Office of Sanctified Records", "Scriptorium of the Faithful"),
        invocations = listOf(
            "God-Emperor, look upon this work and find it worthy.",
            "Hear us, Master of Mankind, who watches from the Golden Throne.",
            "Let this seal be a witness to the purity of its bearer.",
            "In the light of Terra is this oath set down.",
            "Blessed is the servant who asks for no reward.",
            "Let the faithful mark these words and hold them.",
        ),
        declarations = listOf(
            "The bearer serves the Imperium of Man and no other master.",
            "Duty comes before desire, and obedience before comfort.",
            "A loyal heart is the first armour of mankind.",
            "What is done in service is never done in vain.",
            "The bearer has been examined and is not found wanting.",
            "Order is the gift of the Throne, and we are its keepers.",
            "Let every labour be an act of devotion.",
            "Those who obey in small things shall not falter in great ones.",
            "The Imperium endures because its servants endure.",
            "This person and all their wargear stand consecrated.",
            "A mind without purpose wanders; this mind has its purpose.",
            "Thought begets doubt; duty banishes it.",
            "There is no rank too humble to serve.",
            "Lawful authority is honoured and lawful command is kept.",
        ),
        wardings = listOf(
            "No heresy shall pass unchallenged.",
            "No corruption shall remain unpurged.",
            "Doubt shall find no lodging in this heart.",
            "The faithless shall not prevail against the steadfast.",
            "Let treachery be named aloud and answered without delay.",
            "Whoever breaks this seal in malice shall answer for it.",
            "Sloth is the sister of ruin; let it be driven out.",
            "The enemy within is watched as closely as the enemy without.",
        ),
        vows = listOf(
            "In the name of the Emperor, let the faithful stand vigilant.",
            "The Emperor protects.",
            "Thus it is sworn, and thus it shall be.",
            "For Terra and the Throne, now and until the end.",
            "Ave Imperator.",
        ),
        signers = listOf("Confessor", "Adept-Scrivener", "Preacher", "Prefect"),
        foes = listOf("the heretic", "the traitor", "the apostate", "the deceiver"),
        vices = listOf("doubt", "treachery", "idleness", "falsehood", "corruption"),
        virtues = listOf("loyalty", "duty", "devotion", "obedience", "diligence"),
        charges = listOf("the bearer of this seal", "this loyal servant"),
        duties = listOf("service", "duty", "vigil"),
    )

    private val inquisition = Lexicon(
        code = "INQ",
        headers = listOf(
            "By the Authority of the Holy Inquisition", "Sealed by Order of the Holy Ordos",
            "Inquisitorial Directive", "Under the Rosette, Without Appeal", "Writ of Sanctioned Inquiry",
        ),
        offices = listOf(
            "Ordo Hereticus, Conclave Extraordinary", "Ordo Malleus, Closed Session",
            "Ordo Xenos, Watch Tribunal", "Office of the Lord Inquisitor",
        ),
        invocations = listOf(
            "Attend. This directive admits no delay and no debate.",
            "Know that the Holy Ordos have turned their eye upon this matter.",
            "By powers delegated from the Golden Throne it is commanded.",
            "Read, obey, and ask nothing.",
            "Let it be known that judgment has already begun.",
        ),
        declarations = listOf(
            "The bearer acts with the full authority of the Inquisition.",
            "All doors shall open and all records shall be surrendered on demand.",
            "Every soul within this jurisdiction is subject to examination.",
            "An investigation of heresy is opened and shall not close without a verdict.",
            "Innocence is not presumed; it is established.",
            "Obstruction of the bearer is itself a confession.",
            "No rank, title or lineage confers exemption.",
            "Witnesses shall be taken into custody until their purpose is served.",
            "The contents of this inquiry are sealed under pain of death.",
            "Forbidden influence, once found, is to be excised at the root.",
            "Planetary authorities shall render every assistance required.",
            "Silence before the bearer's questions will be weighed as guilt.",
        ),
        wardings = listOf(
            "Whosoever conceals corruption shall share its sentence.",
            "The guilty shall be purified by judgment, and judgment is final.",
            "Where one heretic is found, ten shall be sought.",
            "Mercy is not among the powers granted by this writ.",
            "Let the tainted be burned and their works with them.",
            "No plea shall stay the sentence once pronounced.",
            "Extermination is sanctioned should purification fail.",
            "To remove this seal is to stand accused.",
        ),
        vows = listOf(
            "Innocence proves nothing. Vigilance proves all.",
            "So ordered. So it shall be executed.",
            "The Emperor's justice does not sleep.",
            "Let none say they were not warned.",
            "By the Rosette it is done.",
        ),
        signers = listOf("Inquisitor", "Lord Inquisitor", "Interrogator", "Legate Investigator"),
        foes = listOf("the heretic", "the conspirator", "the apostate", "the hidden cultist"),
        vices = listOf("heresy", "sedition", "deceit", "corruption", "complicity"),
        virtues = listOf("vigilance", "scrutiny", "obedience", "resolve", "discretion"),
        charges = listOf("the bearer of this writ", "the agent here named"),
        duties = listOf("inquiry", "vigil", "hunt"),
    )

    private val antiChaos = Lexicon(
        code = "ABJ",
        headers = listOf(
            "Ward Against the Ruinous Powers", "Abjuration of Chaos", "Let the Warp Be Denied",
            "Litany of Rejection", "Against the Darkness Beyond",
        ),
        offices = listOf("Ecclesiarchal Order of Abjuration", "Chaplaincy of the Unbroken Light", "Conclave of Warding"),
        invocations = listOf(
            "Emperor, whose light the darkness cannot drink, stand with us.",
            "We name the Ruinous Powers only to deny them.",
            "Hear this rejection and let it be as iron.",
            "By the unfailing light of the Throne we turn our faces from the dark.",
            "Let the soul be shuttered against the tides of the Warp.",
        ),
        declarations = listOf(
            "The false gods are offered nothing and shall receive nothing.",
            "No bargain will be struck, no gift accepted, no whisper heeded.",
            "This soul is spoken for and belongs to the Throne alone.",
            "Change that is offered by the Warp is only ruin wearing a mask.",
            "Flesh may be wounded, but the will shall not be bent.",
            "The eight-fold lie finds no believer here.",
            "Let fire cleanse what argument cannot.",
            "Strength taken from the dark is a chain, and we refuse it.",
            "The mind is a fortress and its gates are shut.",
            "Glory promised by daemons is ash in the mouth.",
        ),
        wardings = listOf(
            "Begone, rot and rage, lust and lies.",
            "No mark of Chaos shall be borne upon this flesh.",
            "Every heretical sign shall be broken where it stands.",
            "The corrupted shall be given the mercy of the flame.",
            "Let daemonic voices break upon this seal like surf on rock.",
            "What the Warp has touched shall not touch us.",
            "Traitors to mankind shall find only the muzzle and the blade.",
            "The sacred light shall scour every shadow from this place.",
        ),
        vows = listOf(
            "I deny thee. I deny thee. I deny thee.",
            "Let the darkness rage; it shall not enter.",
            "The Emperor's light endures, and so do we.",
            "Death before damnation.",
            "Chaos shall break, and the Throne shall stand.",
        ),
        signers = listOf("Chaplain", "Confessor", "Exorcist", "Preacher"),
        foes = listOf("the daemon", "the traitor", "the cultist", "the tempter"),
        vices = listOf("corruption", "heresy", "temptation", "madness", "despair"),
        virtues = listOf("faith", "resolve", "discipline", "righteous hatred", "constancy"),
        charges = listOf("the soul that bears this seal", "this faithful bearer"),
        duties = listOf("denial", "vigil", "war"),
    )

    private val antiXenos = Lexicon(
        code = "XEN",
        headers = listOf(
            "Declaration of Human Primacy", "Suffer Not the Alien", "Decree Against the Xenos",
            "For Mankind Alone", "Writ of the Unyielding Species",
        ),
        offices = listOf("Departmento Munitorum, Frontier Command", "Ordo Xenos, Advisory Board", "Sector Defence Synod"),
        invocations = listOf(
            "Master of Mankind, the stars are thine and thy children's.",
            "Let every loyal human hear and take heart.",
            "Upon the soil of humanity this decree is raised.",
            "By right of blood and conquest the galaxy is claimed.",
        ),
        declarations = listOf(
            "Humanity shall hold what humanity has won.",
            "The alien is not to be bargained with, trusted or pitied.",
            "Xenos artifice is a poisoned gift and shall be destroyed.",
            "Our blood is our inheritance and our duty is its defence.",
            "No world of the Imperium shall be surrendered to inhuman hands.",
            "The soldier of mankind stands where the line is drawn.",
            "Strange tongues and strange creeds shall find no students here.",
            "What was built by human labour shall be kept by human arms.",
            "Every generation is a rampart for the next.",
        ),
        wardings = listOf(
            "Suffer not the alien to live.",
            "Let xenos machines be broken and their pieces burned.",
            "Those who trade with the alien have forfeited their humanity.",
            "No inhuman shadow shall fall upon our hearths.",
            "The invader shall be met at the threshold and there destroyed.",
            "Curiosity toward the alien is the first step to treason.",
            "Their false peace shall be answered with open war.",
        ),
        vows = listOf(
            "Mankind endures. The alien perishes.",
            "Not one step back before the inhuman.",
            "For the species, for the Throne.",
            "Hold the line until the line is all that remains.",
        ),
        signers = listOf("Commissar", "Lord Commissar", "Castellan", "Prefect"),
        foes = listOf("the alien", "the xenos raider", "the inhuman invader"),
        vices = listOf("alien influence", "weakness", "fraternisation", "complacency"),
        virtues = listOf("vigilance", "discipline", "courage", "steadfastness"),
        charges = listOf("this defender of mankind", "the bearer of this seal"),
        duties = listOf("defence", "watch", "war"),
    )

    private val antiTyranid = Lexicon(
        code = "BIO",
        headers = listOf(
            "Ordinance of Biological Purgation", "Against the Devouring Swarm", "Quarantine by Holy Decree",
            "Let No Brood Remain", "Warrant Against Infestation",
        ),
        offices = listOf("Ordo Xenos, Office of Contagion", "Magos Biologis Attendant", "Planetary Purity Commission"),
        invocations = listOf(
            "Emperor, keep our blood our own.",
            "Let the lamps be lit and every deep place searched.",
            "Hear this, for the enemy may already stand among us.",
            "By fire and by census shall the taint be found.",
        ),
        declarations = listOf(
            "Every bloodline shall be traced and every birth recorded.",
            "The tunnels beneath shall be swept with flame.",
            "No sealed chamber is above suspicion.",
            "Trust the gene-test before the friendly face.",
            "The infested ground shall be burned to bare rock.",
            "A single spore is an army not yet grown.",
            "The loyal shall submit to inspection without complaint.",
            "Hidden congregations shall be uncovered and dispersed by fire.",
            "What the swarm would consume we shall first deny it.",
        ),
        wardings = listOf(
            "No alien seed shall take root in human flesh.",
            "The hidden brood shall be dragged into the light and ended.",
            "Let the infiltrator be betrayed by their own blood.",
            "The swarm shall find only poisoned earth and bolted gates.",
            "Contagion ends where this seal is set.",
            "Those who kneel to the star-children shall kneel to the headsman.",
            "Burn the nest, burn the nursery, burn the thing that calls them.",
        ),
        vows = listOf(
            "Cleanse, burn, and keep watch thereafter.",
            "The swarm shall starve.",
            "Our flesh remains our own.",
            "Vigilance until the last brood is ash.",
        ),
        signers = listOf("Magos Biologis", "Inquisitor", "Medicae-Prefect", "Commissar"),
        foes = listOf("the infiltrator", "the hybrid", "the brood-thing", "the devourer"),
        vices = listOf("infestation", "contagion", "concealment", "negligence"),
        virtues = listOf("vigilance", "thoroughness", "resolve", "cleanliness"),
        charges = listOf("this sealed place", "this inspected ground"),
        duties = listOf("purge", "watch", "quarantine"),
    )

    private val exorcism = Lexicon(
        code = "EXO",
        headers = listOf(
            "Rite of Banishment", "Seal of Exorcism", "Consecration Against the Unclean",
            "By Bell, Book and Flame", "Here the Daemon Is Bound",
        ),
        offices = listOf("Order of Exorcists, Ecclesiarchal Warrant", "Ordo Malleus, Sealing Chamber", "Chantry of Silver Ink"),
        invocations = listOf(
            "Unclean spirit, hear thy sentence.",
            "In the name which daemons cannot speak, we begin.",
            "Holy Emperor, lend thy wrath to these written words.",
            "Let the bell toll and the censer burn.",
            "Ink of silver, wax of red, words that bind the restless dead.",
        ),
        declarations = listOf(
            "This object is consecrated and closed to every unclean tenant.",
            "Whatever dwells here without leave is commanded to depart.",
            "The doors of flesh are locked and no daemon holds the key.",
            "Each syllable of this rite is a nail driven into the threshold.",
            "What was defiled is washed, anointed and reclaimed.",
            "The manifestation is named, bound and denied.",
            "No voice shall speak through a borrowed mouth.",
            "The wax is set and the passage is shut.",
            "Sacred oils have touched this vessel; let nothing foul remain.",
        ),
        wardings = listOf(
            "Out, shade of the Warp, and return no more.",
            "I cast thee into the void from which thou crawled.",
            "Thou shalt not possess, thou shalt not speak, thou shalt not rise.",
            "Burn at the touch of this seal and flee.",
            "The bound thing shall sleep until the stars go out.",
            "By ninefold blessing is thy claim struck down.",
            "Should this wax crack, let the alarm be rung and the chamber burned.",
        ),
        vows = listOf(
            "Begone. It is finished.",
            "Sealed in His name, and sealed it remains.",
            "The daemon is cast out; the watch continues.",
            "So bound, never to be loosed.",
        ),
        signers = listOf("Exorcist", "Chaplain", "Confessor", "Inquisitor"),
        foes = listOf("the daemon", "the unclean spirit", "the possessor", "the nameless shade"),
        vices = listOf("possession", "defilement", "corruption", "unreason"),
        virtues = listOf("faith", "sanctity", "resolve", "holy wrath"),
        charges = listOf("this sealed vessel", "this consecrated object"),
        duties = listOf("binding", "banishment", "vigil"),
    )

    private val warding = Lexicon(
        code = "AEG",
        headers = listOf(
            "Seal of Protection", "Litany of Warding", "Under the Aegis of the Throne",
            "A Shield in His Name", "Blessing of Safe Return",
        ),
        offices = listOf("Chaplaincy Militant", "Shrine of the Guardian Saint", "Office of Blessed Armaments"),
        invocations = listOf(
            "Emperor, spread thy hand above this servant.",
            "Guardian of Mankind, keep watch where mortal eyes cannot.",
            "Let this blessing go wherever the bearer goes.",
            "Saints and ancestors, stand close.",
            "Into the keeping of the Throne is this soul given.",
        ),
        declarations = listOf(
            "The faithful are not forsaken in the hour of peril.",
            "May the blade turn aside and the shot fly wide.",
            "Armour is blessed, straps are sound and courage holds.",
            "Guidance is given to the step and steadiness to the hand.",
            "The bearer walks into shadow and carries light within.",
            "What is consecrated to service is kept for service.",
            "Let weariness pass over and leave the will intact.",
            "The road is perilous, but it is not walked alone.",
            "May those who wait at home see this servant return.",
        ),
        wardings = listOf(
            "Let harm find another road.",
            "No poison, plague or curse shall cling to this bearer.",
            "The fire of the enemy shall break upon this ward.",
            "Fear shall knock and find the gate held.",
            "The eye of the enemy shall slide past and see nothing.",
            "Corruption shall be turned away at the skin.",
            "Until the task is done, let no wound be mortal.",
        ),
        vows = listOf(
            "The Emperor protects.",
            "Go forth warded and return with honour.",
            "His hand above, His light within.",
            "So are the faithful kept.",
        ),
        signers = listOf("Chaplain", "Preacher", "Confessor", "Sister Hospitaller"),
        foes = listOf("the enemy", "the assassin", "the unseen hunter"),
        vices = listOf("fear", "misfortune", "corruption", "despair"),
        virtues = listOf("courage", "faith", "watchfulness", "fortitude"),
        charges = listOf("this warded bearer", "the one who carries this seal"),
        duties = listOf("watch", "protection", "journey"),
    )

    private val weapon = Lexicon(
        code = "ARM",
        headers = listOf(
            "Consecration of Arms", "Blessed Be the Weapon", "Rite of the Righteous Armament",
            "Instrument of His Judgment", "Sanctified for War",
        ),
        offices = listOf("Munitorum Chapel of Arms", "Armoury Reliquary", "Ordnance Benediction Office"),
        invocations = listOf(
            "Emperor, bless this weapon and the hand that bears it.",
            "Hear the armourer's prayer over oiled steel.",
            "Let the spirit of this arm wake and know its purpose.",
            "In the chapel of war this instrument is named.",
        ),
        declarations = listOf(
            "This weapon is an extension of the Emperor's judgment.",
            "It shall be kept clean, loaded and reverently handled.",
            "Every round is a verdict and every verdict is earned.",
            "The bearer swears never to abandon it to the enemy.",
            "Its edge is keen because its purpose is just.",
            "No shot shall be wasted on the unworthy whim.",
            "May the action never foul and the charge never fail.",
            "It has served before and it shall serve again.",
            "Care of the weapon is care of the soul that wields it.",
        ),
        wardings = listOf(
            "Let it strike the heretic and spare the faithful.",
            "In traitor hands may it jam and in loyal hands may it sing.",
            "Rust shall not claim it, nor sorcery bend its aim.",
            "Where it speaks, let the enemy fall silent.",
            "The unclean shall not lay a finger upon its grip.",
            "Armour of the foe shall part before it like wet cloth.",
            "May its wrath be certain and its recoil gentle.",
        ),
        vows = listOf(
            "Aim true. Strike once. Give thanks.",
            "Loaded in His name.",
            "By this arm is His justice done.",
            "Never dishonoured, never surrendered.",
        ),
        signers = listOf("Armourer", "Enginseer", "Chaplain", "Master-at-Arms"),
        foes = listOf("the enemy", "the heretic", "the thief of arms", "the despoiler"),
        vices = listOf("rust", "misuse", "neglect", "hesitation"),
        virtues = listOf("accuracy", "discipline", "righteous fury", "diligence"),
        charges = listOf("this blessed weapon", "this consecrated arm"),
        duties = listOf("service", "war", "judgment"),
    )

    private val armour = Lexicon(
        code = "PLT",
        headers = listOf(
            "Sanctification of the War-Machine", "Benediction of Plate and Track",
            "Seal of the Sacred Chassis", "Blessing Upon Adamant", "Consecrated Armour",
        ),
        offices = listOf("Forge Chapel of the Motor Pool", "Techmarine's Reclusium", "Manufactorum Rite Office"),
        invocations = listOf(
            "Machine Spirit, slumberer within the iron, attend us.",
            "Omnissiah, breathe upon these plates.",
            "With sacred oil and measured word we begin.",
            "Honoured engine, receive this seal.",
        ),
        declarations = listOf(
            "Every plate, rivet and seal of this machine is venerated.",
            "Its servos shall answer swiftly and its joints shall not bind.",
            "The engine is anointed and the sacred fluids are renewed.",
            "Scars it bears are honours, and honours shall be kept bright.",
            "Its crew and wearer owe it patience, care and respect.",
            "The machine performs the function for which it was wrought.",
            "Old is this frame, and its wisdom is not to be slighted.",
            "What the forge has made whole, the rite keeps whole.",
            "May the auspex see far and the systems report no falsehood.",
        ),
        wardings = listOf(
            "Let enemy fire glance from blessed adamant.",
            "No breach shall open in this sacred hull or plate.",
            "Scrap-code and sorcery shall find the ports sealed.",
            "Profane hands shall not pry at its hallowed housings.",
            "Flame shall not reach its heart.",
            "The mine shall sleep beneath its tread and the lance pass by.",
            "Rust, grit and neglect are named as enemies.",
        ),
        vows = listOf(
            "Awaken, endure, prevail.",
            "The Spirit is willing and the iron is strong.",
            "Praise the Omnissiah.",
            "Forged for His war, kept for His war.",
        ),
        signers = listOf("Techmarine", "Enginseer", "Tech-Priest", "Magos"),
        foes = listOf("the enemy", "the saboteur", "the despoiler", "the heretek"),
        vices = listOf("corrosion", "malfunction", "scrap-code", "neglect"),
        virtues = listOf("endurance", "devotion", "careful upkeep", "steadfastness"),
        charges = listOf("this sacred machine", "this blessed frame"),
        duties = listOf("service", "function", "watch"),
    )

    private val oathDuty = Lexicon(
        code = "OTH",
        headers = listOf(
            "Oath of Duty", "Sworn Before the Throne", "The Servant's Vow",
            "Testament of Obedience", "Words Given and Not Withdrawn",
        ),
        offices = listOf("Muster Hall of the Regiment", "Court of Sworn Service", "Registry of Oaths"),
        invocations = listOf(
            "I stand before the Throne and speak without reserve.",
            "Hear my oath, and hold me to it.",
            "With open eyes and steady voice I swear.",
            "Let these witnesses remember what I now say.",
        ),
        declarations = listOf(
            "I will serve when service is bitter and when it is unseen.",
            "My comfort is nothing beside my duty.",
            "I will obey lawful command without murmur.",
            "I will not forsake those who stand beside me.",
            "My honour is the only coin I carry.",
            "I will endure what must be endured.",
            "I ask neither praise nor remembrance.",
            "Where I am posted, there I remain until relieved.",
            "What I have promised I will perform.",
            "My life was given to me so that it might be spent well.",
        ),
        wardings = listOf(
            "May my tongue wither before it speaks a false oath.",
            "Cowardice shall not master me.",
            "I will not trade my loyalty for my safety.",
            "If I fail, let my failure be named without softening.",
            "Temptation may come; it will find me at my post.",
            "Death before dishonour.",
        ),
        vows = listOf(
            "Only in death does duty end.",
            "This I swear.",
            "My word is given and will not be taken back.",
            "I serve. I endure. I obey.",
        ),
        signers = listOf("Sergeant", "Lieutenant", "Trooper", "Adept"),
        foes = listOf("the oathbreaker", "the coward", "the enemy"),
        vices = listOf("weakness", "cowardice", "self-regard", "doubt"),
        virtues = listOf("honour", "loyalty", "endurance", "obedience"),
        charges = listOf("the one who swears this oath", "this sworn servant"),
        duties = listOf("oath", "duty", "service"),
    )

    private val oathSilence = Lexicon(
        code = "SIL",
        headers = listOf(
            "Seal of Silence", "Classified by Imperial Warrant", "What Is Sealed Stays Sealed",
            "Oath of the Closed Mouth", "Restricted Testimony",
        ),
        offices = listOf("Officio of Sealed Archives", "Ordo Sepulturum of Records", "Censorium Secretum"),
        invocations = listOf(
            "Lock the door and dim the lamps.",
            "What follows is heard once and never repeated.",
            "Before the silent Throne I close my lips.",
            "Let this wax be the seal upon my tongue.",
        ),
        declarations = listOf(
            "I have seen what must not be named, and I will not name it.",
            "No record shall be copied and no memory shall be shared.",
            "Questions from the uncleared receive no answer.",
            "The secret is not mine; I merely keep it.",
            "Neither wine nor pain shall loosen what is bound.",
            "I carry this knowledge to the grave and no further.",
            "Ignorance in others is a mercy I am charged to preserve.",
            "Authority may ask; only rightful authority shall be told.",
            "My silence is a service no one will ever thank.",
        ),
        wardings = listOf(
            "The loose tongue shall be cut before it dooms a world.",
            "Spies shall find a wall and no window.",
            "Let the curious be turned back at the threshold.",
            "Whoever pries at this seal invites the Censor's blade.",
            "Forgetfulness is permitted; disclosure is not.",
            "Rumour shall die where it reaches me.",
        ),
        vows = listOf(
            "I was never here. This was never said.",
            "Silence unto death.",
            "Sealed lips, loyal heart.",
            "Let the secret perish with its keeper.",
        ),
        signers = listOf("Censor", "Archivist", "Interrogator", "Confessor"),
        foes = listOf("the spy", "the informer", "the eavesdropper"),
        vices = listOf("curiosity", "gossip", "carelessness", "indiscretion"),
        virtues = listOf("silence", "discretion", "loyalty", "restraint"),
        charges = listOf("the keeper of this seal", "this sworn confidant"),
        duties = listOf("silence", "trust", "custody"),
    )

    private val battleVow = Lexicon(
        code = "BEL",
        headers = listOf(
            "Battlefield Vow", "Sworn in the Hour of War", "The Vow Before the Charge",
            "No Ground Given", "Litany of the Front",
        ),
        offices = listOf("Regimental Chaplaincy", "Field Command, Forward Trench", "Commissariat of the Line"),
        invocations = listOf(
            "Emperor, the horns have sounded. Watch us now.",
            "Raise the standard and hear the oath.",
            "Before the whistle blows, we speak.",
            "Under smoke and shellfire this is sworn.",
        ),
        declarations = listOf(
            "We do not count the enemy; we count our rounds.",
            "Where the banner stands, we stand.",
            "Victory is owed to faith and paid for in courage.",
            "Fear is a passenger we will not carry.",
            "The wounded shall be borne and the fallen shall be named.",
            "We advance because there is nothing behind us worth the shame.",
            "Each of us holds the life of the next.",
            "Let the foe learn what a mortal can endure.",
            "The trench is our chapel and the volley is our hymn.",
        ),
        wardings = listOf(
            "No retreat. No surrender. No forgetting.",
            "The enemy shall break before we do.",
            "Let terror turn upon those who brought it.",
            "Their ranks shall fail like rotten timber.",
            "Panic shall be met with discipline and the foe with steel.",
            "Not one trench shall be yielded unbought.",
        ),
        vows = listOf(
            "Forward, in the Emperor's name!",
            "We hold or we are buried here.",
            "Victory or a worthy death.",
            "Stand fast and give fire.",
        ),
        signers = listOf("Commissar", "Captain", "Sergeant", "Chaplain"),
        foes = listOf("the enemy", "the invader", "the oath-foe"),
        vices = listOf("fear", "panic", "hesitation", "despair"),
        virtues = listOf("courage", "discipline", "fury", "endurance"),
        charges = listOf("this soldier of the Throne", "the bearer of this vow"),
        duties = listOf("stand", "fight", "war"),
    )

    private val martyrdom = Lexicon(
        code = "MAR",
        headers = listOf(
            "Testament of Sacrifice", "The Martyr's Seal", "Given Wholly to the Throne",
            "In Memory and in Promise", "Blessed Are the Spent",
        ),
        offices = listOf("Reliquary of the Fallen", "Chantry of Remembrance", "Ecclesiarchal Registry of Martyrs"),
        invocations = listOf(
            "Emperor, receive what is offered without condition.",
            "Light the candles; a life is being pledged.",
            "Saints who bled before us, make room.",
            "Let the bells be slow and the voices steady.",
        ),
        declarations = listOf(
            "I give my life so that mankind may keep its own.",
            "Suffering borne in service is not suffering wasted.",
            "My sins are many and service is their answer.",
            "Where my body falls, let another take up the charge.",
            "I go without grief, for I go with purpose.",
            "The price is asked and I will not haggle.",
            "My name may be forgotten; the deed will remain.",
            "Redemption is found at the end of duty.",
            "A single faithful death may hold a gate for a thousand lives.",
        ),
        wardings = listOf(
            "Pain shall not turn me from the path.",
            "The enemy may take my life but never my devotion.",
            "Despair shall not have the last word over me.",
            "I will not buy more days with betrayal.",
            "Let fear depart from the hour of my ending.",
            "No torment shall unmake what I have vowed.",
        ),
        vows = listOf(
            "A life spent for the Throne is a life fulfilled.",
            "I am ready.",
            "Loyal beyond the grave.",
            "Remember the deed and carry on the work.",
        ),
        signers = listOf("Confessor", "Sister", "Chaplain", "Preacher"),
        foes = listOf("the tormentor", "the enemy", "the tempter"),
        vices = listOf("despair", "regret", "fear", "self-pity"),
        virtues = listOf("devotion", "sacrifice", "faith", "constancy"),
        charges = listOf("the one who offers this life", "this devoted servant"),
        duties = listOf("sacrifice", "penance", "devotion"),
    )

    private val medical = Lexicon(
        code = "MED",
        headers = listOf(
            "Seal of the Medicae", "Blessing of Preservation", "Sanctified for Healing",
            "Rite of the Clean Instrument", "In Service of Life and Throne",
        ),
        offices = listOf("Order Hospitaller, Dispensary", "Apothecarion Records", "Field Medicae Station"),
        invocations = listOf(
            "Emperor, guide the hand that mends.",
            "Let these instruments be clean and this labour blessed.",
            "Saint of the sickbed, look upon this work.",
            "Over linen, steel and tincture we pray.",
        ),
        declarations = listOf(
            "Every life preserved may serve the Imperium another day.",
            "Instruments are scoured, vials are sealed and dressings are clean.",
            "The healer's work is measured in soldiers returned to duty.",
            "These supplies are consecrated to the care of the faithful.",
            "Steady be the hand and clear be the eye of the chirurgeon.",
            "Let fever break, let bleeding cease, let breath return.",
            "Nothing here shall be squandered, for another will need it.",
            "Where life can be kept, it shall be kept.",
            "Where it cannot, let the passing be gentle and honoured.",
        ),
        wardings = listOf(
            "Let no infection enter by this door.",
            "Rot and pestilence shall find the wound closed against them.",
            "Spoiled draughts and false remedies shall be cast out.",
            "Contagion is denied this vessel and all within it.",
            "The unclean shall not handle these sacred tools unwashed.",
            "Let plague pass by this place.",
        ),
        vows = listOf(
            "Mend, restore, return to duty.",
            "By His mercy and our labour.",
            "Life in His service.",
            "Clean hands, loyal heart.",
        ),
        signers = listOf("Apothecary", "Medicae", "Sister Hospitaller", "Chirurgeon"),
        foes = listOf("the plague", "the fever", "the creeping rot"),
        vices = listOf("infection", "contagion", "carelessness", "waste"),
        virtues = listOf("care", "cleanliness", "patience", "diligence"),
        charges = listOf("this medicae kit", "this consecrated store"),
        duties = listOf("healing", "care", "service"),
    )

    private val mechanicus = Lexicon(
        code = "OMN",
        headers = listOf(
            "Binharic Rite of Function", "Litany of Awakening", "By the Grace of the Omnissiah",
            "Canticle of Maintenance", "Sacred Protocol of the Forge",
        ),
        offices = listOf("Forge Temple, Noospheric Annex", "Adeptus Mechanicus, Rite Archive", "Shrine of the Motive Force"),
        invocations = listOf(
            "Omnissiah, source of all knowing, incline thy sensors.",
            "Spirit of the Machine, we petition thee.",
            "Zero and one, the twin tongues of truth, attend this rite.",
            "Apply the first unguent. Speak the first code.",
            "From the Motive Force all function flows.",
        ),
        declarations = listOf(
            "Step one: the casing is cleansed with sanctified solvent.",
            "The sacred switch is depressed in the prescribed order.",
            "Each component is venerated according to its pattern.",
            "Maintenance is prayer, and prayer is maintenance.",
            "The flesh errs, but the blessed mechanism keeps its count.",
            "Let current flow and let the indicator burn green.",
            "The ancient schematic is obeyed without improvement.",
            "We supplicate for operation without error or delay.",
            "Incense is burned, bearings are greased, the litany is logged.",
            "Knowledge is preserved; innovation is not attempted.",
        ),
        wardings = listOf(
            "Scrap-code, be purged from every circuit.",
            "The heretek shall not tamper with what is sanctified.",
            "Abominable thought shall find no home in this cogitator.",
            "Corruption of the machine is rejected at every port.",
            "Unsanctioned modification is anathema.",
            "May no spirit of malfunction take residence herein.",
        ),
        vows = listOf(
            "Function is devotion. Praise the Omnissiah.",
            "The rite is complete. Awaken.",
            "Logged, sealed, obeyed.",
            "From weakness of flesh, deliver us.",
        ),
        signers = listOf("Tech-Priest", "Enginseer", "Magos", "Logis"),
        foes = listOf("the heretek", "the saboteur", "the unlicensed tinkerer"),
        vices = listOf("scrap-code", "malfunction", "innovation", "corrosion"),
        virtues = listOf("logic", "precision", "devotion", "correct procedure"),
        charges = listOf("this venerated mechanism", "this sanctified device"),
        duties = listOf("function", "maintenance", "rite"),
    )

    private val deathwatch = Lexicon(
        code = "VIG",
        headers = listOf(
            "The Long Vigil", "Oath of the Black Watch", "Seal of the Deathwatch",
            "Against the Alien, Unsleeping", "Warden's Writ of the Watch",
        ),
        offices = listOf("Watch Fortress, Chamber of Vigil", "Ordo Xenos Compact", "Kill-Team Muster Roll"),
        invocations = listOf(
            "Brothers of the Watch, stand and attend.",
            "In black we gather, from many halls, with one purpose.",
            "Emperor, sharpen our sight against the things between the stars.",
            "The vigil-flame is lit and the names of the fallen are read.",
        ),
        declarations = listOf(
            "We study the alien only to end it the better.",
            "Old chapter colours yield to the black of common purpose.",
            "Where the threat is named, the Watch arrives first.",
            "Few are sent because few are sufficient.",
            "No compromise is permitted and none is sought.",
            "Our deeds are unsung and our victories unwritten.",
            "The silver pauldron is a promise made to all mankind.",
            "We are the sentry that does not ask to be relieved.",
        ),
        wardings = listOf(
            "The alien shall be found in its lair and slain there.",
            "No xenos artefact shall tempt the hand of the Watch.",
            "Their swarms, their fleets and their lies shall all be broken.",
            "What stirs in the dark places shall be silenced before it wakes.",
            "Let the inhuman fear the sight of black armour.",
            "Not one of them shall carry home word of what they found.",
        ),
        vows = listOf(
            "The vigil does not end.",
            "Suffer not the alien. Keep the Watch.",
            "We are the shield against the outer dark.",
            "In silence we guard, in fire we answer.",
        ),
        signers = listOf("Battle-Brother", "Watch Captain", "Watch Sergeant"),
        foes = listOf("the alien", "the xenos warlord", "the inhuman stalker"),
        vices = listOf("complacency", "alien guile", "hesitation", "pride"),
        virtues = listOf("vigilance", "brotherhood", "discipline", "sacrifice"),
        charges = listOf("this warrior of the Watch", "the bearer of the black"),
        duties = listOf("vigil", "hunt", "watch"),
    )

    private val sororitas = Lexicon(
        code = "ECC",
        headers = listOf(
            "Canticle of the Sacred Flame", "Sister's Seal of Devotion", "By Decree of the Ecclesiarchy",
            "Hymn of Holy Judgment", "Kindled and Unquenched",
        ),
        offices = listOf("Convent Sanctorum, Chapel of Embers", "Order Militant, Preceptory", "Cathedra of the Faithful"),
        invocations = listOf(
            "Most Holy Emperor, my heart is an altar and thou art its flame.",
            "Sing, sisters, though the roof should burn.",
            "From the lightning and the tempest, deliver us.",
            "Upon my knees I ask for strength, and rising I receive it.",
        ),
        declarations = listOf(
            "Faith is my armour and devotion is my blade.",
            "I am the handmaiden of His judgment.",
            "Fire purifies what mercy cannot reach.",
            "My every breath is a verse of His praise.",
            "Pain is offered up and returned as strength.",
            "I walk the narrow road and look neither left nor right.",
            "The martyred saints are my sisters still.",
            "Where the weak despair, I will kindle hope with flame.",
            "My will was given to Him and it has made me free.",
        ),
        wardings = listOf(
            "The witch, the mutant and the heretic shall feel the flame.",
            "No sorcery shall prevail against a faithful heart.",
            "Let the unrepentant be ash upon the wind.",
            "Blasphemy shall be silenced by hymn and bolt.",
            "Darkness shall flee the light of my devotion.",
            "Sin that hides from the eye shall not hide from the fire.",
        ),
        vows = listOf(
            "Burn bright, sisters. He is watching.",
            "In His flame am I made whole.",
            "Faith eternal, fire unquenched.",
            "Ave Imperator. Amen.",
        ),
        signers = listOf("Canoness", "Sister Superior", "Sister", "Confessor"),
        foes = listOf("the witch", "the blasphemer", "the heretic", "the unclean"),
        vices = listOf("blasphemy", "weakness", "temptation", "impiety"),
        virtues = listOf("faith", "devotion", "zeal", "humility"),
        charges = listOf("this devoted daughter of the Throne", "the bearer of this flame"),
        duties = listOf("devotion", "crusade", "vigil"),
    )

    private val chapter = Lexicon(
        code = "AST",
        headers = listOf(
            "Oath of the Battle-Brother", "Sworn Upon the Chapter Banner", "Oath of Moment",
            "Vow of the Angels of Death", "By the Legacy of the Primarchs",
        ),
        offices = listOf("Chapter Reclusiam", "Hall of Ancestors", "Company Chapel"),
        invocations = listOf(
            "Brothers, bear witness to my oath.",
            "Before the banner of our forebears I kneel.",
            "Primarch and Emperor, judge the words I speak.",
            "In the shadow of the honoured dead I swear.",
        ),
        declarations = listOf(
            "I was remade to stand where mortals cannot.",
            "My brothers' lives are in my keeping as mine is in theirs.",
            "The Chapter is my house and its honour is my own.",
            "I shall know no fear, only purpose.",
            "The gene-seed I carry is a trust from ten thousand years.",
            "I will guard the weak, though they flinch from my shadow.",
            "Our deeds are written beside those of the first of our line.",
            "No mission is complete while a brother is left behind.",
            "Ceramite may fail; the oath will not.",
        ),
        wardings = listOf(
            "The traitor legions shall find our hatred undimmed.",
            "No stain shall darken the banner while I draw breath.",
            "The enemies of man shall meet the wrath of the Chapter.",
            "Pride shall be curbed before it breeds ruin.",
            "Those who betray the brotherhood shall be hunted to the last.",
            "No foe shall boast of seeing my back.",
        ),
        vows = listOf(
            "For the Chapter and the Emperor!",
            "We march for honour, and we are His.",
            "Brotherhood unto death.",
            "This oath I carry into fire.",
        ),
        signers = listOf("Battle-Brother", "Brother-Sergeant", "Brother-Captain", "Chaplain"),
        foes = listOf("the traitor", "the xenos", "the oath-foe"),
        vices = listOf("pride", "dishonour", "doubt", "wrathful folly"),
        virtues = listOf("honour", "brotherhood", "courage", "discipline"),
        charges = listOf("this battle-brother", "the bearer of this oath"),
        duties = listOf("oath", "war", "service"),
    )

    private val forbidden = Lexicon(
        code = "VTO",
        headers = listOf(
            "Warning: Do Not Break This Seal", "Forbidden by Imperial Law", "Restricted Under Pain of Death",
            "Hazard of Moral Contagion", "Interdicted Material",
        ),
        offices = listOf("Censorium Interdictus", "Ordo Hereticus, Evidence Vault", "Office of Sanctioned Destruction"),
        invocations = listOf(
            "Stop. Read this before your hand goes further.",
            "Be warned, you who have come this far.",
            "This notice is binding upon all who see it.",
            "Turn back, unless you carry written sanction.",
        ),
        declarations = listOf(
            "Access is restricted to those named by warrant.",
            "The contents are a danger to mind, body and soul.",
            "Handling without sanction is a capital offence.",
            "Any person exposed shall report for purification at once.",
            "The knowledge within has ruined wiser readers than you.",
            "This item awaits sanctioned destruction.",
            "No copy, sketch or summary shall be made.",
            "Custodians shall wear blessed gloves and work in pairs.",
            "An unbroken seal is the only proof of innocence.",
        ),
        wardings = listOf(
            "Break this wax and you will be judged by what you release.",
            "Contamination spreads by sight, by touch and by idle talk.",
            "The disobedient shall be cleansed together with what they found.",
            "Do not read aloud any word written inside.",
            "Should it speak to you, burn it and then report yourself.",
            "Theft of this item shall be punished unto the third generation.",
        ),
        vows = listOf(
            "Ignorance is your protection. Keep it.",
            "You have been warned.",
            "Leave it sealed. Leave it be.",
            "By order, and without exception.",
        ),
        signers = listOf("Censor", "Inquisitor", "Archivist", "Prefect"),
        foes = listOf("the trespasser", "the thief", "the curious fool"),
        vices = listOf("curiosity", "contamination", "disobedience", "greed"),
        virtues = listOf("caution", "obedience", "restraint", "vigilance"),
        charges = listOf("this interdicted item", "this sealed evidence"),
        duties = listOf("custody", "interdiction", "watch"),
    )
}
