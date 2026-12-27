package com.example.puritysealprinter.generator

import kotlin.random.Random

/**
 * High Gothic, which on the page is Latin.
 *
 * Latin nouns change with their place in the sentence, so every slot is a
 * nominative singular and every template uses it as one, with no participle or
 * adjective that would have to agree with its gender. Words that need another
 * case belong in the written lines.
 */
object HighGothicPack : LanguagePack {
    override val code = "la"
    override val title = "High Gothic"

    override val rationedWords = listOf("imperator", "pur", "fide", "sanct")

    override val declarationTemplates = listOf(
        "Maneat {virtue}, pereat {vice}.",
        "Ubi {vice} crescit, ibi {virtue} resistat.",
        "{Virtue} vincit, {vice} cadit.",
        "{Virtue} ducat, {virtue2} custodiat.",
        "Sit {virtue} murus noster.",
        "Semper vigilet {virtue}, numquam redeat {vice}.",
        "Quod {virtue} iungit, {vice} non solvet.",
        "{charge} Imperatori servit et semper serviet.",
        "Stet {charge} dum stat Imperium.",
        "Ante mortem {virtue}, post mortem gloria.",
        "Numquam tacebit {virtue}, numquam dormiet {virtue2}.",
        "Cum omnia cadunt, {virtue} manet.",
        "Hoc signum testatur: hic regnat {virtue}.",
        "Primum {virtue}, deinde {virtue2}, denique victoria.",
        "Sciant omnes: {charge} sub hoc signo stat.",
        "Per saecula duret {virtue}, per saecula duret Imperium.",
    )

    override val wardingTemplates = listOf(
        "Absit {vice}, absit {foe}.",
        "Cadat {foe}, stet {charge}.",
        "Nec {vice} nec {vice2} hic manebit.",
        "Fugiat {foe} ante hoc signum.",
        "Taceat {vice}, loquatur {virtue}.",
        "Si {foe} venit, ignis respondeat.",
        "Pereat {foe}, pereat et nomen eius.",
        "Non transibit {foe}.",
        "Ubi {foe} stat, ibi ruina erit.",
        "Discedat {vice} neque umquam redeat.",
        "Quo {foe} fugit, eo {virtue} sequetur.",
        "Haec porta clausa est; discedat {foe}.",
        "Tremat {foe}, nam {virtue} vigilat.",
        "Ne {vice} quidem hoc signum franget.",
    )

    override val vowTemplates = listOf(
        "Usque ad ultimum spiritum {duty} durat.",
        "Finis nondum venit; {duty} manet.",
        "Sic incipit {duty}, sic {duty} finietur.",
        "Dum spiro, {duty} manet.",
    )

    private val sectors = listOf(
        "Veraxis", "Morvane", "Ostia Tertia", "Calyx Minor", "Vhalmar", "Ixion", "Thessalia Nulla",
        "Corvane", "Kestral Secundus", "Dravonis", "Haldron Ultima",
    )

    /** Ablatives, after "Datum in". */
    private val places = listOf(
        "Bastione Sanctae Ilvarae", "Reliquiario Cinerum", "Scriptorio Nono", "Arce Mordaunt",
        "Sacello Ferreae Vigiliae", "Sanctuario Septimae Campanae", "Aula Decumarum",
    )

    private val menNames = listOf(
        "Alaricus Vhol", "Octavianus Drume", "Cassianus Thorne", "Lucanus Ferrox", "Corvinus Hale",
        "Matthias Gorran",
    )
    private val womenNames = listOf(
        "Severina Kast", "Isolda Marrek", "Hadria Voss", "Mirella Ostrane", "Theodora Quill",
        "Isaura Penhallow",
    )
    private val brotherNames = listOf("Kaidan", "Varro", "Tauron", "Malachus", "Severanus", "Orsinus")

    /** Titles the setting gives to anyone, whatever the grammar says. */
    private val sharedTitles = setOf("Inquisitor", "Interrogator", "Magos", "Testis", "Miles", "Scriba")

    override fun designation(office: String, code: String, sealNumber: Boolean, random: Random): List<String> {
        val lines = ArrayList<String>()
        lines += office
        lines += when (random.nextInt(3)) {
            0 -> "Sector ${sectors.random(random)}"
            1 -> "Datum in ${places.random(random)}"
            else -> "Inscriptum ${three(random)}.${three(random)}.M41"
        }
        if (sealNumber) {
            val letters = "IVXKMR"
            val suffix = "${letters[random.nextInt(letters.length)]}${letters[random.nextInt(letters.length)]}"
            lines += "Sigillum $code-${1000 + random.nextInt(9000)}/$suffix"
        }
        return lines
    }

    private fun three(random: Random): String = (1 + random.nextInt(999)).toString().padStart(3, '0')

    /** "Signavit" and "Iuravit" take the name as their subject, so it stays nominative. */
    override fun signature(signer: String, random: Random): List<String> = when {
        signer.startsWith("Frater") -> listOf("Iuravit", "$signer ${brotherNames.random(random)}")
        signer.startsWith("Soror") || signer == "Canonissa" ->
            listOf("Signavit", "$signer ${womenNames.random(random)}")
        signer in sharedTitles -> listOf("Signavit", "$signer ${(menNames + womenNames).random(random)}")
        else -> listOf("Signavit", "$signer ${menNames.random(random)}")
    }

    private val lexicons: Map<Category, Lexicon> by lazy {
        mapOf(
            Category.GENERAL to general, Category.INQUISITION to inquisition, Category.ANTI_CHAOS to antiChaos,
            Category.ANTI_XENOS to antiXenos, Category.ANTI_TYRANID to antiTyranid, Category.EXORCISM to exorcism,
            Category.WARDING to warding, Category.WEAPON to weapon, Category.ARMOUR to armour,
            Category.OATH_DUTY to oathDuty, Category.OATH_SILENCE to oathSilence, Category.BATTLE_VOW to battleVow,
            Category.MARTYRDOM to martyrdom, Category.MEDICAL to medical, Category.MECHANICUS to mechanicus,
            Category.DEATHWATCH to deathwatch, Category.SORORITAS to sororitas, Category.CHAPTER to chapter,
            Category.FORBIDDEN to forbidden,
            // Seal numbers keep the same prefixes in every language.
        ).mapValues { (category, lexicon) -> lexicon.copy(code = EnglishPack.lexicon(category).code) }
    }

    override fun lexicon(category: Category): Lexicon = lexicons[category] ?: lexicons.getValue(Category.GENERAL)

    private fun words(
        headers: List<String>, offices: List<String>, invocations: List<String>, declarations: List<String>,
        wardings: List<String>, vows: List<String>, signers: List<String>, foes: List<String>,
        vices: List<String>, virtues: List<String>, charges: List<String>, duties: List<String>,
    ) = Lexicon(
        "", headers, offices, invocations, declarations, wardings, vows, signers, foes, vices, virtues, charges, duties,
    )

    private val general = words(
        headers = listOf(
            "Sigillum Puritatis", "In Nomine Imperatoris", "Gratia Throni Aurei", "Testimonium Fidei",
            "Ave Imperator",
        ),
        offices = listOf("Officium Ministorum", "Tabularium Sacrum", "Scriptorium Fidelium"),
        invocations = listOf(
            "In nomine Imperatoris, audi haec verba.",
            "Imperator aeterne, respice servum tuum.",
            "Coram Throno Aureo haec scribuntur.",
            "Ex tenebris ad lucem tuam clamamus.",
        ),
        declarations = listOf(
            "Imperator protegit.",
            "Fides scutum meum est.",
            "Qui hoc signum portat, probatus est.",
            "Unum Imperium, una veritas, unus dominus.",
            "Officium meum gravius est quam mors.",
            "Labor fidelis Imperium sustinet.",
            "Mens pura omne malum repellit.",
            "Nihil timeo, nam lux eius me ducit.",
            "Quod Throno debetur, Throno datur.",
        ),
        wardings = listOf(
            "Procul este, profani.",
            "Nulla macula hanc ceram tangat.",
            "Mendacium ante hoc signum tacet.",
            "Dubium haereticis portam aperit; claudatur porta.",
            "Qui a fide discedit, a luce discedit.",
            "Corruptio hic nullum locum inveniet.",
        ),
        vows = listOf(
            "Imperator vult.", "Ad maiorem Imperatoris gloriam.", "Nunc et semper, usque ad finem.",
            "Vivo ut serviam.",
        ),
        signers = listOf("Confessor", "Praefectus", "Scriba", "Custos"),
        foes = listOf("haereticus", "proditor", "infidelis"),
        vices = listOf("dubium", "superbia", "ignavia", "corruptio"),
        virtues = listOf("fides", "constantia", "humilitas", "puritas"),
        charges = listOf("hic servus", "portator huius signi"),
        duties = listOf("servitium", "officium", "labor"),
    )

    private val inquisition = words(
        headers = listOf(
            "Sigillum Inquisitionis", "Auctoritate Sacrae Inquisitionis", "Mandatum Ordinis",
            "Iudicium Sine Provocatione", "Quaestio Aperta",
        ),
        offices = listOf("Ordo Hereticus", "Ordo Malleus", "Ordo Xenos"),
        invocations = listOf(
            "Inquisitio loquitur; audi et pare.",
            "In nomine Sacrae Inquisitionis haec mandantur.",
            "Nemo hoc signum sine metu legat.",
            "Quod occultum est, nobis patebit.",
        ),
        declarations = listOf(
            "Innocentia nihil probat.",
            "Nemo innocens est; culpa sola quaeritur.",
            "Potestas nostra fines non habet.",
            "Quaerimus, invenimus, delemus.",
            "Veritas igne probatur.",
            "Qui haereticum celat, haereticus est.",
            "Silentium quoque confessio est.",
            "Haec res sub oculis nostris manet.",
            "Oboedientia non rogatur sed exigitur.",
        ),
        wardings = listOf(
            "Maleficos non patieris vivere.",
            "Haeresis radicitus evellenda est.",
            "Qui signum frangit, iudicium vocat.",
            "Nulla latebra haereticum teget.",
            "Cinis erit qui resistit.",
            "Misericordia hic non habitat.",
        ),
        vows = listOf(
            "Fiat iudicium.", "Sententia dicta est.", "Igne et gladio veritas servatur.", "Nulla venia dabitur.",
        ),
        signers = listOf("Inquisitor", "Interrogator", "Legatus", "Quaesitor"),
        foes = listOf("haereticus", "maleficus", "proditor", "falsus propheta"),
        vices = listOf("haeresis", "mendacium", "dissimulatio", "curiositas"),
        virtues = listOf("vigilantia", "severitas", "veritas", "oboedientia"),
        charges = listOf("hoc mandatum", "haec res signata"),
        duties = listOf("quaestio", "inquisitio", "custodia"),
    )

    private val antiChaos = words(
        headers = listOf(
            "Adversus Chaos", "Contra Potestates Ruinae", "Anathema", "Lux Contra Tenebras", "Sigillum Repudii",
        ),
        offices = listOf("Ordo Malleus", "Officium Purgationis", "Cohors Exorcistarum"),
        invocations = listOf(
            "Audite, tenebrae, et recedite.",
            "Quattuor sunt hostes, unus est Imperator.",
            "Contra ruinam aeternam hoc signum ponitur.",
            "Lux Throni, dele umbras.",
        ),
        declarations = listOf(
            "Nullum pactum cum tenebris feriam.",
            "Dii falsi nihil dant nisi ruinam.",
            "Astra obscurantur, sed Thronus lucet.",
            "Anima mea venalis non est.",
            "Qui cum Chao loquitur, iam periit.",
            "Melior est mors quam servitus in tenebris.",
            "Carnem frangere possunt, fidem non possunt.",
            "Promissa eorum cinis sunt.",
            "Ubi lux aurea fulget, Chaos evanescit.",
        ),
        wardings = listOf(
            "Nomina eorum deleantur.",
            "Nec sanguis nec morbus nec mendacium nec libido hic regnabit.",
            "Signa eorum igni tradantur.",
            "Retro, ruina.",
            "Porta inferni clausa maneat.",
            "Vox eorum in vacuo pereat.",
        ),
        vows = listOf(
            "Tenebras nego, lucem teneo.", "Stabo dum tenebrae cadant.", "Ruinae numquam serviam.", "Anathema sit.",
        ),
        signers = listOf("Exorcista", "Confessor", "Inquisitor", "Capellanus"),
        foes = listOf("cultor ruinae", "apostata", "proditor"),
        vices = listOf("corruptio", "desperatio", "libido", "ira caeca"),
        virtues = listOf("fides", "constantia", "puritas", "abstinentia"),
        charges = listOf("haec anima", "portator huius signi"),
        duties = listOf("bellum", "vigilia", "purgatio"),
    )

    private val antiXenos = words(
        headers = listOf(
            "Adversus Xenos", "Mors Alienis", "Stellae Hominum Sunt", "Interdictum Contra Alienos",
            "Sigillum Odii Sacri",
        ),
        offices = listOf("Ordo Xenos", "Officium Exterminii", "Classis Limitum"),
        invocations = listOf(
            "Stellae hominibus datae sunt.",
            "Ante alienum stamus et non cedimus.",
            "Audi, genus humanum: hostis prope est.",
            "Ex vacuo hostis venit, ex fide victoria.",
        ),
        declarations = listOf(
            "Galaxia hominum est.",
            "Alienum odisse officium est.",
            "Nulla pax cum alienis diu manet.",
            "Alienus ridet dum gladium acuit.",
            "Sanguis humanus fines nostros signavit.",
            "Artes alienorum venenum sunt.",
            "Una stirps, unum regnum, unus dominus.",
            "Quod alienus tetigit, igne purgetur.",
            "Homo stat ubi alienus cadit.",
        ),
        wardings = listOf(
            "Alienum vivere non sines.",
            "Nullus xenos hanc terram teneat.",
            "Dona alienorum ne tetigeris.",
            "Verba alieni mendacia sunt.",
            "Ova hostium comburantur, nidi deleantur.",
            "Nulla venia alieno, nulla mora.",
        ),
        vows = listOf(
            "Alienus pereat, homo maneat.", "Ne unus quidem supersit.", "Stellas nostras recuperabimus.",
            "Odium nostrum murus noster est.",
        ),
        signers = listOf("Inquisitor", "Praefectus", "Legatus", "Commissarius"),
        foes = listOf("alienus", "xenos", "praedo stellarum"),
        vices = listOf("falsa misericordia", "tolerantia", "curiositas", "ignavia"),
        virtues = listOf("odium sacrum", "vigilantia", "fortitudo", "disciplina"),
        charges = listOf("hic miles", "hoc vexillum"),
        duties = listOf("venatio", "bellum", "vigilia"),
    )

    private val antiTyranid = words(
        headers = listOf(
            "Adversus Examen", "Contra Magnum Devoratorem", "Sigillum Contra Infestationem", "Sanguis Purus",
            "Cave Stirpem Occultam",
        ),
        offices = listOf("Officium Biologicum", "Ordo Xenos", "Cohors Purgationis"),
        invocations = listOf(
            "Examen venit, sed nos manemus.",
            "Audi strepitum sub terra et arma cape.",
            "Umbra in vacuo crescit.",
            "Quaere hostem in vultu amici.",
        ),
        declarations = listOf(
            "Fames eorum infinita est, ignis noster quoque.",
            "Hostis vultum fratris gerit.",
            "Sanguis probatus est et purus inventus.",
            "Nulla stirps aliena in hoc corpore latet.",
            "Numerus eorum magnus est, fides nostra maior.",
            "Quod devorant, contra nos mittunt.",
            "Cloacae, cuniculi, cryptae: omnia purgentur.",
            "Falsa est familia quae alienum colit.",
            "Qui quattuor bracchia habet, frater non est.",
        ),
        wardings = listOf(
            "Unguis hanc portam non franget.",
            "Nidus inventus statim comburatur.",
            "Osculum occultum hunc sanguinem non tanget.",
            "Mens examinis hic nihil audiet.",
            "Nullus infectus transeat.",
            "Ova frange, reginam neca.",
        ),
        vows = listOf(
            "Non devorabimur.", "Flamma respondebit.", "Usque ad ultimum ignem resistemus.",
            "Examen frangetur, homo manebit.",
        ),
        signers = listOf("Magos", "Inquisitor", "Medicus", "Praefectus"),
        foes = listOf("hostis occultus", "devorator", "hybrida"),
        vices = listOf("infestatio", "fames", "contagio", "socordia"),
        virtues = listOf("vigilantia", "puritas", "flamma", "disciplina"),
        charges = listOf("hic sanguis", "haec statio"),
        duties = listOf("purgatio", "vigilia", "inspectio"),
    )

    private val exorcism = words(
        headers = listOf(
            "Ritus Exorcismi", "Vade Retro", "Sigillum Contra Daemones", "Consecratio Loci", "Daemon Expellatur",
        ),
        offices = listOf("Ordo Malleus", "Camera Exorcistarum", "Librarium Clausum"),
        invocations = listOf(
            "Exorcizo te, spiritus immunde.",
            "In nomine Imperatoris te adiuro.",
            "Per salem et ignem hic locus mundatur.",
            "Audi nomen tuum et time.",
        ),
        declarations = listOf(
            "Hoc vas daemoni clausum est.",
            "Nomen verum scriptum est, nomen verum te ligat.",
            "Locus hic sacer est et sacer manebit.",
            "Flamma mundat quod umbra tetigit.",
            "Anima haec Imperatoris est, non tua.",
            "Catenae tuae e verbis factae sunt.",
            "Ter sonat campana, ter cadit umbra.",
            "Cera sigillum tenet, sigillum daemonem.",
            "Unde venisti, eo redibis.",
        ),
        wardings = listOf(
            "Vade retro, daemon.",
            "Non intrabis per somnium, per speculum, per sanguinem.",
            "Os tuum clausum sit.",
            "Nulla vox ex inani hic audiatur.",
            "Circulus integer maneat.",
            "Redi in tenebras et ibi mane.",
        ),
        vows = listOf(
            "Lux intrat, umbra exit.", "Sic ligatus maneas.", "Expulsus es; noli redire.", "Fiat, fiat, fiat.",
        ),
        signers = listOf("Exorcista", "Librarius", "Confessor", "Capellanus"),
        foes = listOf("daemon", "spiritus immundus", "umbra loquens"),
        vices = listOf("tentatio", "pavor", "corruptio", "falsum somnium"),
        virtues = listOf("fides", "lux", "constantia", "oratio"),
        charges = listOf("hic locus", "hoc vas"),
        duties = listOf("vigilia", "exorcismus", "custodia"),
    )

    private val warding = words(
        headers = listOf(
            "Sigillum Protectionis", "Imperator Protegit", "Scutum Fidei", "Tutela Perpetua", "Murus Contra Noctem",
        ),
        offices = listOf("Officium Tutelae", "Sacellum Custodum", "Scriptorium Sigillorum"),
        invocations = listOf(
            "Custos hominum, custodi hunc portatorem.",
            "Thronus Aureus lucem suam super nos extendat.",
            "Imperator, esto scutum meum.",
            "Sub hoc signo sine metu ambulo.",
        ),
        declarations = listOf(
            "Qui hoc signum gerit, solus non ambulat.",
            "Cera parva est, potestas magna.",
            "Glandes hostium aberrabunt.",
            "Ferrum hostium frangetur.",
            "Lux custodit quod oculus non videt.",
            "Per noctem, per ignem, per ruinam incolumis eam.",
            "Scutum frangi potest, fides non potest.",
            "Hoc signum noctes et dies vigilat.",
            "Quod signatum est, servatum est.",
        ),
        wardings = listOf(
            "Averte malum, averte mortem.",
            "Nec telum nec venenum huic noceat.",
            "Malus oculus hinc avertatur.",
            "Fatum adversum alibi cadat.",
            "Nulla umbra hoc limen transeat.",
            "Hostis frustra quaerat.",
        ),
        vows = listOf(
            "Custodi, serva, protege.", "Dum signum manet, periculum abest.", "Imperator custodit.",
            "Sub manu eius maneo.",
        ),
        signers = listOf("Custos", "Capellanus", "Confessor", "Scriba"),
        foes = listOf("hostis", "percussor", "malus spiritus"),
        vices = listOf("periculum", "pavor", "venenum", "fatum malum"),
        virtues = listOf("fides", "tutela", "vigilantia", "lux"),
        charges = listOf("hic portator", "haec armatura"),
        duties = listOf("custodia", "vigilia", "tutela"),
    )

    private val weapon = words(
        headers = listOf(
            "Benedictio Armorum", "Consecratio Teli", "Telum Irae", "Ignis Imperatoris", "Sanctus Sit Hic Ictus",
        ),
        offices = listOf("Officium Munitorum", "Armamentarium Sacrum", "Officina Benedicta"),
        invocations = listOf(
            "Telum sanctum, audi vocem domini tui.",
            "Benedic, Imperator, hoc ferrum.",
            "In manu fideli nullum telum silet.",
            "Ante proelium hoc telum benedicitur.",
        ),
        declarations = listOf(
            "Unus ictus, una mors.",
            "Glans benedicta viam suam novit.",
            "Ferrum purum non haesitat.",
            "Ira Imperatoris ex hoc ore loquitur.",
            "Telum bonum amicus militis est.",
            "Acies acuta, mens acutior.",
            "Nulla glans frustra mittatur.",
            "Oleum, oratio, ignis: sic telum vivit.",
            "Quod hoc telum signat, mors colligit.",
        ),
        wardings = listOf(
            "Robigo hoc ferrum non edat.",
            "Ne umquam in manu deficiat.",
            "Nulla manus haeretica hoc telum tollat.",
            "Ne impediatur machina, ne erret ictus.",
            "Hostis sonum huius teli timeat.",
            "Qui telum suum neglegit, se ipsum prodit.",
        ),
        vows = listOf(
            "Ferrum loquatur.", "Ora et iaculare.", "Ignis et ira.", "Mors hostibus Imperatoris.",
        ),
        signers = listOf("Magister Armorum", "Capellanus", "Sacerdos Martis", "Praefectus"),
        foes = listOf("hostis", "haereticus", "alienus"),
        vices = listOf("robigo", "error", "neglegentia", "haesitatio"),
        virtues = listOf("ira iusta", "disciplina", "patientia", "cura"),
        charges = listOf("hoc telum", "hoc ferrum"),
        duties = listOf("proelium", "militia", "bellum"),
    )

    private val armour = words(
        headers = listOf(
            "Benedictio Machinae Bellicae", "Murus Ferreus", "Consecratio Armaturae", "Sigillum Ferri",
            "Ferrum Imperatoris",
        ),
        offices = listOf("Officium Munitorum", "Officina Curruum", "Templum Machinarum"),
        invocations = listOf(
            "Spiritus machinae, expergiscere.",
            "Ferrum vetus, audi preces nostras.",
            "Benedic, Imperator, hos muros ferreos.",
            "Surgat motor, procedat ferrum.",
        ),
        declarations = listOf(
            "Ferrum hoc multa proelia vidit.",
            "Ferrum extra, fides intra.",
            "Cicatrices huius ferri honorem narrant.",
            "Unguentum sacrum iuncturas tegit.",
            "Moles nostra hostes terret.",
            "Qui intus pugnat, sub tutela pugnat.",
            "Vox motoris hymnus est.",
            "Nihil ante ferrum promotum stat.",
            "Quod malleus fecit, hostis non franget.",
        ),
        wardings = listOf(
            "Nullus ictus hunc murum penetret.",
            "Flamma foris maneat.",
            "Nec lutum nec glacies iter impediat.",
            "Ne deficiat motor in hora belli.",
            "Robigo et ruina procul sint.",
            "Fulmen hostium in ferro moriatur.",
        ),
        vows = listOf(
            "Procede et contere.", "Ferrum non cedit.", "Stat murus, stat miles.", "Per ferrum ad victoriam.",
        ),
        signers = listOf("Sacerdos Martis", "Praefectus", "Magister Curruum", "Magos"),
        foes = listOf("hostis", "haereticus", "alienus"),
        vices = listOf("robigo", "fractura", "neglegentia", "ruina"),
        virtues = listOf("firmitas", "cura", "vis", "patientia"),
        charges = listOf("hic currus", "haec armatura"),
        duties = listOf("militia", "expeditio", "bellum"),
    )

    private val oathDuty = words(
        headers = listOf(
            "Iusiurandum Officii", "Votum Servitii", "Iuro et Servio", "Officium Ante Omnia", "Testimonium Iurantis",
        ),
        offices = listOf("Adeptus Administratum", "Officium Votorum", "Tabularium Militare"),
        invocations = listOf(
            "Coram Imperatore et testibus iuro.",
            "Audite iusiurandum meum.",
            "Manu super aquilam posita loquor.",
            "Libens et sciens haec verba dico.",
        ),
        declarations = listOf(
            "Officium meum non eligo, sed amplector.",
            "Vita mea instrumentum Imperii est.",
            "Ubi iubeor, ibi sto.",
            "Nec praemium nec laudem peto.",
            "Mandata accepta perficiam.",
            "Labor meus testis meus erit.",
            "Dormiam cum opus perfectum erit.",
            "Quod mihi creditum est, incolume reddam.",
            "Nomen meum parvum est, officium magnum.",
        ),
        wardings = listOf(
            "Fuga mihi non licet.",
            "Qui stationem deserit, animam deserit.",
            "Nulla excusatio audietur.",
            "Fatigatio me non vincet.",
            "Blanditiae hostium surdas aures invenient.",
            "Nullum pretium fidem meam emet.",
        ),
        vows = listOf(
            "Iuravi; non revocabo.", "Servio usque ad finem.", "Sola morte solvor.", "Ita iuro, ita vivam.",
        ),
        signers = listOf("Miles", "Praefectus", "Legatus", "Scriba"),
        foes = listOf("desertor", "proditor", "corruptor"),
        vices = listOf("ignavia", "desidia", "fatigatio", "ambitio"),
        virtues = listOf("oboedientia", "constantia", "diligentia", "patientia"),
        charges = listOf("hoc iusiurandum", "hic miles"),
        duties = listOf("officium", "servitium", "statio"),
    )

    private val oathSilence = words(
        headers = listOf(
            "Iusiurandum Silentii", "Tace et Serva", "Secretum Signatum", "Os Clausum", "Verbum Vetitum",
        ),
        offices = listOf("Officium Secretorum", "Tabularium Clausum", "Ordo Silentii"),
        invocations = listOf(
            "Audi semel, deinde tace.",
            "Haec verba ultima de hac re dico.",
            "Coram testibus mutis iuro.",
            "Silentium, esto custos meus.",
        ),
        declarations = listOf(
            "Quod vidi, non vidi.",
            "Lingua mea catenam fert.",
            "Secretum mecum sepelietur.",
            "Nec amico nec confessori dicam.",
            "Scripta comburentur, memoria claudetur.",
            "Qui scit, tacet.",
            "Silentium gladius sine sono est.",
            "Scientia haec onus est, non donum.",
            "Roganti nihil respondebo.",
        ),
        wardings = listOf(
            "Ne quaesieris quod hic latet.",
            "Qui signum frangit, linguam perdet.",
            "Nullus dolor hoc verbum extrahet.",
            "Somnia quoque mea taceant.",
            "Auris curiosa surda fiat.",
            "Rumor in hac porta moriatur.",
        ),
        vows = listOf(
            "Silentium usque ad sepulcrum.", "Dixi, et nihil amplius dicam.", "Mors loquatur, ego non loquar.",
            "Clausum est, clausum manebit.",
        ),
        signers = listOf("Custos", "Archivista", "Scriba", "Testis"),
        foes = listOf("delator", "explorator", "proditor"),
        vices = listOf("curiositas", "garrulitas", "rumor", "vanitas"),
        virtues = listOf("silentium", "prudentia", "fides", "discretio"),
        charges = listOf("hoc secretum", "haec tabula"),
        duties = listOf("silentium", "custodia", "vigilia"),
    )

    private val battleVow = words(
        headers = listOf(
            "Votum Proelii", "Ad Arma", "Ante Aciem", "Iusiurandum Belli", "Gloria Aut Mors",
        ),
        offices = listOf("Astra Militarum", "Officium Belli", "Sacellum Castrense"),
        invocations = listOf(
            "Imperator, respice aciem nostram.",
            "Tubae sonant; audi votum meum.",
            "Ante proelium, sub vexillo, iuro.",
            "Hodie manus nostras rege.",
        ),
        declarations = listOf(
            "Stabo ubi alii fugiunt.",
            "Hodie nemo solus pugnat.",
            "Vulnera mea in pectore erunt, non in tergo.",
            "Timor adest, sed non imperat.",
            "Ne unum quidem passum retro dabo.",
            "Victoria fortibus datur.",
            "Vexillum manebit dum unus spirat.",
            "Ira mea disciplinam audit.",
            "Hostes multi sunt, sed nos stamus.",
        ),
        wardings = listOf(
            "Hostis terga nostra non videbit.",
            "Nulla trepidatio ordinem solvat.",
            "Cadat hostis antequam ad murum veniat.",
            "Clamor hostium in gutture haereat.",
            "Nulla deditio, nulla fuga.",
            "Formido ad castra hostium redeat.",
        ),
        vows = listOf(
            "Vincere aut mori.", "In proelium, sine metu.", "Pro Imperatore, pro Terra.", "Cum scuto aut in scuto.",
        ),
        signers = listOf("Miles", "Centurio", "Commissarius", "Praefectus"),
        foes = listOf("hostis", "haereticus", "alienus"),
        vices = listOf("timor", "ignavia", "trepidatio", "desperatio"),
        virtues = listOf("fortitudo", "disciplina", "audacia", "ira iusta"),
        charges = listOf("hic miles", "haec acies"),
        duties = listOf("proelium", "militia", "impetus"),
    )

    private val martyrdom = words(
        headers = listOf(
            "Votum Martyris", "Sanguis Pro Imperatore", "Ultimum Sacrificium", "Memoria Martyrum", "Mors Sancta",
        ),
        offices = listOf("Officium Martyrum", "Sacellum Memoriae", "Adeptus Ministorum"),
        invocations = listOf(
            "Martyres, accipite me inter vos.",
            "Imperator, sanguinem meum accipe.",
            "Coram sepulcris loquor.",
            "Hora mea in manu tua est.",
        ),
        declarations = listOf(
            "Sanguis martyrum semen Imperii est.",
            "Mori possum, vinci non possum.",
            "Vita brevis, gloria aeterna.",
            "Ubi ego cado, alius surget.",
            "Nomen meum lapis teneat, animam meam Thronus.",
            "Dolor transit, sacrificium manet.",
            "Unus pro multis cadit, multi pro uno orant.",
            "Candela mea ardet ut alii videant.",
            "Nihil mihi servo, omnia do.",
        ),
        wardings = listOf(
            "Mors stimulum suum hic perdat.",
            "Nemo de sepulcro meo rideat.",
            "Hostis victoria sua careat.",
            "Nulla mors sine pretio erit.",
            "Oblivio ossa nostra non teget.",
            "Timor mortis me non conturbat.",
        ),
        vows = listOf(
            "Morior ut Imperium vivat.", "In manus tuas, Imperator.", "Dulce est pro Throno mori.",
            "Accipe quod restat.",
        ),
        signers = listOf("Confessor", "Capellanus", "Sacerdos", "Testis"),
        foes = listOf("hostis", "persecutor", "proditor"),
        vices = listOf("timor", "oblivio", "desperatio", "amor vitae"),
        virtues = listOf("devotio", "fortitudo", "spes", "caritas"),
        charges = listOf("hic martyr", "haec memoria"),
        duties = listOf("sacrificium", "servitium", "memoria"),
    )

    private val medical = words(
        headers = listOf(
            "Sigillum Medici", "Ad Vitam Servandam", "Benedictio Medicinae", "Caro Servata", "Manus Sanans",
        ),
        offices = listOf("Officium Medicae", "Valetudinarium Sacrum", "Ordo Hospitalis"),
        invocations = listOf(
            "Imperator, manus medici rege.",
            "Vita fragilis est; hoc signum eam custodiat.",
            "Purga manus, purga mentem, incipe.",
            "Audi gemitum vulneratorum.",
        ),
        declarations = listOf(
            "Instrumenta haec munda sunt et signata.",
            "Caro sanatur, officium redit.",
            "Omnis vita servata miles redditus est.",
            "Sanguis Imperio debetur, non terrae.",
            "Medicus non dormit dum aeger spirat.",
            "Acus, filum, oratio: haec sufficiunt.",
            "Quod sanari potest, sanabitur.",
            "Dolor magister est, non dominus.",
            "Vulnus clausum hosti gaudium aufert.",
        ),
        wardings = listOf(
            "Putredo hanc carnem non tangat.",
            "Febris exeat, vigor intret.",
            "Nulla pestis hoc vas aperiat.",
            "Venenum in hoc sanguine pereat.",
            "Mors ante ianuam exspectet.",
            "Manus immunda hoc signum ne frangat.",
        ),
        vows = listOf(
            "Sana et mitte ad bellum.", "Primum vivat, deinde pugnet.", "Vita servetur.", "Vigila, cura, serva.",
        ),
        signers = listOf("Medicus", "Chirurgus", "Soror Hospitalis", "Apothecarius"),
        foes = listOf("morbus", "pestis occulta", "mors praematura"),
        vices = listOf("putredo", "febris", "contagio", "neglegentia"),
        virtues = listOf("cura", "munditia", "patientia", "misericordia"),
        charges = listOf("hoc instrumentum", "haec caro"),
        duties = listOf("cura", "medicina", "custodia"),
    )

    private val mechanicus = words(
        headers = listOf(
            "Gloria Omnissiae", "Sigillum Machinae", "Spiritus Machinae", "Ritus Activationis", "Deus Machina",
        ),
        offices = listOf("Adeptus Mechanicus", "Templum Martis", "Collegia Titanica"),
        invocations = listOf(
            "Omnissia, motorem illumina.",
            "Spiritus machinae, accipe oleum et preces.",
            "Ave, Deus Machina.",
            "Per numerum et ferrum te invoco.",
        ),
        declarations = listOf(
            "Caro debilis est, ferrum manet.",
            "Scientia potestas est; custodi eam.",
            "Numerus non mentitur.",
            "Omnis rota hymnum cantat.",
            "Intellectus via ad Omnissiam est.",
            "Machina immortalis est.",
            "Primum unguentum, deinde preces, denique motus.",
            "Ratio sacra in circulis fluit.",
            "Quod fractum est, reficietur.",
        ),
        wardings = listOf(
            "Nullus error in hanc rationem intret.",
            "Machina cogitans abominatio est.",
            "Manus indocta hoc ne tangat.",
            "Scintilla mala exstinguatur.",
            "Robigo peccatum est; purga eam.",
            "Alienae artes hic non valent.",
        ),
        vows = listOf(
            "Omnissia vult.", "Laudetur Deus Machina.", "Sic ritus perfectus est.", "Rota volvitur, gloria manet.",
        ),
        signers = listOf("Magos", "Sacerdos Martis", "Logista", "Lexmechanicus"),
        foes = listOf("technohaereticus", "indoctus", "machina haeretica"),
        vices = listOf("robigo", "error", "caro debilis", "ignorantia"),
        virtues = listOf("ratio", "scientia", "diligentia", "logica"),
        charges = listOf("haec machina", "hic cogitator"),
        duties = listOf("ritus", "cura", "calculus"),
    )

    private val deathwatch = words(
        headers = listOf(
            "Vigilia Mortis", "Longa Vigilia", "Iusiurandum Vigiliae", "Alienus Moriatur", "Sigillum Vigilum",
        ),
        offices = listOf("Ordo Xenos", "Arx Vigiliae", "Camera Militaris"),
        invocations = listOf(
            "Vigilia incipit; testes este.",
            "Ex multis Capitulis una vigilia.",
            "In armatura nigra iuro.",
            "Ante stellas alienas oculi nostri aperti sunt.",
        ),
        declarations = listOf(
            "Capitulum meum in umero gero, vigiliam in corde.",
            "Noctem longam libens custodio.",
            "Hostem novi, ergo hostem vinco.",
            "Pauci sumus, sed satis sumus.",
            "Ubi alienus latet, ibi venimus.",
            "Color niger dolorem et officium significat.",
            "Fratres mei ex omni stirpe veniunt.",
            "Gratias non exspectamus.",
            "Arma nostra in mortem alienorum facta sunt.",
        ),
        wardings = listOf(
            "Alienus somnum nostrum non inveniet.",
            "Nullus nidus lateat.",
            "Oculus vigilans numquam claudatur.",
            "Praeda non effugiet.",
            "Qui vigiles contemnit, vigiles inveniet.",
            "Secreta alienorum nobiscum pereant.",
        ),
        vows = listOf(
            "Vigilia numquam finitur.", "Dum alienus vivit, vigilamus.", "Per vigiliam ad gloriam.",
            "Nox longa, gladius longior.",
        ),
        signers = listOf("Frater", "Frater Vigil", "Frater Capellanus", "Frater Librarius"),
        foes = listOf("alienus", "xenos", "hostis antiquus"),
        vices = listOf("socordia", "superbia", "misericordia", "somnus"),
        virtues = listOf("vigilantia", "fraternitas", "patientia", "odium sacrum"),
        charges = listOf("hic vigil", "haec statio"),
        duties = listOf("vigilia", "venatio", "custodia"),
    )

    private val sororitas = words(
        headers = listOf(
            "Hymnus Fidei", "Ignis Purgans", "Litania Sororum", "Per Flammam ad Lucem", "Gloria Throno Aureo",
        ),
        offices = listOf("Adepta Sororitas", "Ecclesiarchia", "Conventus Sanctae Ilvarae"),
        invocations = listOf(
            "Domine Imperator, accende corda nostra.",
            "Sorores, levate voces.",
            "Sancta martyr, ora pro nobis.",
            "Ex flammis ad te cantamus.",
        ),
        declarations = listOf(
            "Fides nostra flamma est.",
            "Genua Throno flectimus, hosti numquam.",
            "Rosa et ferrum, oratio et ignis.",
            "Cantus noster tela hostium superat.",
            "Nulla armatura fortior est quam fides.",
            "Cor ardens non consumitur.",
            "Martyres ante nos ambulaverunt; sequimur.",
            "Dolor noster oblatio est.",
            "Lacrimae siccantur, gladius manet.",
        ),
        wardings = listOf(
            "Blasphemus vocem perdat.",
            "Ignis sanctus maculam consumat.",
            "Hoc templum nullus profanus intret.",
            "Idola frangantur.",
            "Maleficus in flammis confiteatur.",
            "Nulla umbra altare tangat.",
        ),
        vows = listOf(
            "Per flammam purgamur.", "Fides aeterna, ignis aeternus.", "Imperator, tibi canimus.",
            "Ignis descendat.",
        ),
        signers = listOf("Soror", "Soror Superior", "Canonissa", "Confessor"),
        foes = listOf("blasphemus", "haereticus", "maleficus"),
        vices = listOf("blasphemia", "dubium", "tepor", "vanitas"),
        virtues = listOf("fides", "devotio", "castitas", "ira sancta"),
        charges = listOf("haec soror", "hoc altare"),
        duties = listOf("oratio", "vigilia", "hymnus"),
    )

    private val chapter = words(
        headers = listOf(
            "Iusiurandum Fratris", "Sub Vexillo Capituli", "Votum Proelii", "Angeli Mortis", "Hereditas Primarchae",
        ),
        offices = listOf("Sacellum Capituli", "Aula Maiorum", "Prima Cohors"),
        invocations = listOf(
            "Fratres, testes este.",
            "Ante vexillum maiorum genua flecto.",
            "Primarcha, audi filium tuum.",
            "In umbra mortuorum honoratorum iuro.",
        ),
        declarations = listOf(
            "Metum non novi.",
            "Fratres mei vita mea sunt.",
            "Capitulum domus mea est.",
            "Semen sacrum per decem milia annorum custoditum est.",
            "Infirmos tegam, superbos frangam.",
            "Honor noster ferro scriptus est.",
            "Nullus frater relinquetur.",
            "Ceramitum frangi potest, iusiurandum non potest.",
            "Angelus mortis sum, servus hominum.",
        ),
        wardings = listOf(
            "Legiones proditorum odium nostrum sentient.",
            "Nulla macula vexillum obscuret.",
            "Superbia cadat antequam ruinam pariat.",
            "Nemo tergum meum videbit.",
            "Proditor usque ad finem stellarum petetur.",
            "Hostis hominum iram Capituli timeat.",
        ),
        vows = listOf(
            "Pro Capitulo, pro Imperatore.", "Fratres usque ad mortem.", "Honor aut mors.",
            "Hoc votum in ignem fero.",
        ),
        signers = listOf("Frater", "Frater Veteranus", "Frater Capitaneus", "Frater Capellanus"),
        foes = listOf("proditor", "alienus", "periurus"),
        vices = listOf("superbia", "dedecus", "dubium", "ira caeca"),
        virtues = listOf("honor", "fraternitas", "virtus", "disciplina"),
        charges = listOf("hic frater", "portator huius voti"),
        duties = listOf("iusiurandum", "militia", "servitium"),
    )

    private val forbidden = words(
        headers = listOf(
            "Cave", "Ne Aperias", "Res Interdicta", "Sub Poena Mortis", "Periculum Animae",
        ),
        offices = listOf("Officium Interdicti", "Ordo Hereticus, Armarium Clausum", "Officium Deletionis"),
        invocations = listOf(
            "Siste, et lege antequam tangas.",
            "Cave, tu qui huc venisti.",
            "Omnes qui hoc vident, hoc mandato tenentur.",
            "Recede, nisi mandatum scriptum habes.",
        ),
        declarations = listOf(
            "Accessus solis nominatis patet.",
            "Quae intus sunt, mentem et corpus laedunt.",
            "Tactus sine venia morte punitur.",
            "Sapientiores te haec scientia perdidit.",
            "Haec res deletionem exspectat.",
            "Nullum exemplar fiat, nulla imago, nullum verbum.",
            "Custodes bini ambulent.",
            "Signum integrum sola innocentiae probatio est.",
            "Qui haec vidit, statim se tradat.",
        ),
        wardings = listOf(
            "Si ceram frangis, iudicium invenies.",
            "Contagio visu, tactu, sermone serpit.",
            "Noli clara voce legere.",
            "Si loquitur, combure et fuge.",
            "Fur una cum furto ardebit.",
            "Nulla curiositas hic impune manet.",
        ),
        vows = listOf(
            "Ignorantia tutela tua est.", "Admonitio data est.", "Clausum relinque.", "Ex mandato, sine exceptione.",
        ),
        signers = listOf("Censor", "Inquisitor", "Archivista", "Praefectus"),
        foes = listOf("fur", "curiosus", "violator sigilli"),
        vices = listOf("curiositas", "contagio", "inoboedientia", "avaritia"),
        virtues = listOf("prudentia", "oboedientia", "abstinentia", "vigilantia"),
        charges = listOf("haec res interdicta", "hoc testimonium"),
        duties = listOf("custodia", "interdictum", "vigilia"),
    )
}

/** High Gothic for the header, the opening and the closing vow; English for what lies between. */
object MixedPack : LanguagePack by EnglishPack {
    override val code = "la-en"
    override val title = "High Gothic and English"
    override val rationedWords = (EnglishPack.rationedWords + HighGothicPack.rationedWords).distinct()

    /** The vow is always a written Gothic line. */
    override val vowTemplates = emptyList<String>()

    override fun lexicon(category: Category): Lexicon {
        val gothic = HighGothicPack.lexicon(category)
        return EnglishPack.lexicon(category)
            .copy(headers = gothic.headers, invocations = gothic.invocations, vows = gothic.vows)
    }
}
