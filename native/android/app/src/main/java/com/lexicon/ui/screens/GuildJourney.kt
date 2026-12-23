package com.lexicon.ui.screens

import com.lexicon.world.Journey
import com.lexicon.world.Travellers

import com.lexicon.data.ValleyGlossary
import com.lexicon.data.WordEntry

/** Stable IDs are stored in the journal. Order only determines the next stop. */

internal data class Dispatch(
    val id: String, val title: String, val passage: String, val prompt: String,
    val answer: String, val other: String, val third: String, val discovery: String,
    val fieldWord: WordEntry? = null,
) {
    val options get() = listOf(answer, other, third).shuffled(kotlin.random.Random(id.hashCode()))
}

internal data class Province(
    val name: String, val place: String, val keeper: String, val history: String,
    val decision: String, val publicChoice: String, val privateChoice: String,
    val publicResult: String, val privateResult: String,
)

internal object AlderRoad {
    const val saga = "The Chronicles of the Forgotten Kingdom"
    val ranks = listOf("New Traveller", "Novice", "Apprentice", "Pathfinder", "Seasoned Traveller",
        "Veteran Adventurer", "Elite Adventurer", "Master Adventurer", "Legendary Adventurer")
    const val letters = "HGFEDCBAS"
    val thresholds = listOf(0, 20, 40, 80, 120, 170, 220, 270, 300)
    val languages = listOf("English", "Bengali", "Italian", "French", "Spanish")
    val interests = listOf("Folk tales", "Maps", "Lost scripts")
    val roles = listOf("Scribe", "Scout", "Interpreter")
    val cloaks = listOf("Pine", "Madder", "Indigo")
    val gear = listOf("Satchel", "Sun hat", "Glass staff")
    val provinces = listOf(
        Province("The Forgotten Manuscript", "Alderwick", "Nell, the registrar",
            "For a hundred years the post riders have brought back letters addressed to a blank stretch of valley.",
            "Who gets the first copy of the list?", "Post it in the square", "Send it to the families",
            "A crowd traces the old road in chalk. A baker marks a turn missing from your map.",
            "A folded reply arrives from a child in the woods. Inside is a drawing of a ferry."),
        Province("Beyond the Northern Woods", "Thorn Ferry", "Oren, the ferryman",
            "The boats here have two bells. One calls the living. The other once called a town erased from the rolls.",
            "The second bell is still tied shut.", "Ring it across the river", "Carry it wrapped in wool",
            "An answering bell sounds from the library roof. Oren has heard it only once before.",
            "The wool catches a smear of blue pigment. It matches the library’s old binding cloth."),
        Province("The Silent Library", "Reed Abbey", "Iva, the binder",
            "A flood left the books too fragile to turn. The binders learnt to read the impressions on the next sheet.",
            "The last surviving witness left a confession.", "Read it to the binders", "Seal it for her daughter",
            "The binders sign their own names under hers. They will testify at the pass.",
            "Her daughter writes back with a sketch of the mountain refuge where her mother slept."),
        Province("Across the Ancient Mountains", "Salt Pass", "Tavi, the surveyor",
            "Workers carved a tunnel beneath the snow line. Later maps show a wall where the entrance used to be.",
            "What mark will you leave at the tunnel?", "Carve a public waymark", "Give Tavi a pocket map",
            "Salt traders follow the mark. Their lamps show a whole street cut into the cliff.",
            "Tavi guides you down a hidden stair. A stone lintel bears the same bird as Nell’s letter."),
        Province("The Kingdom Without a Name", "The Lower Court", "Eda, the gardener",
            "Orchards grow in the old council chamber. Each tree was planted by a household that chose to stay.",
            "How will the orchard be recorded?", "Publish a count without names", "Keep a book of initials",
            "The council recognises six missing households and restores their right to the orchards.",
            "Each household takes a key to the register. Nobody can open it alone."),
        Province("The Last Chronicle", "Alderwick Hall", "Nell, the registrar",
            "The ink has dried on thirty years of returned letters. There is room in the ledger for one final address.",
            "Where should the restored chronicle live?", "In the public reading room", "With the valley’s families",
            "A schoolchild opens the first copy at the word ‘home’. By dusk there is a queue at the desk.",
            "Six families carry the book home in turns. In the margin they write the names they choose to share.")
    )

    // Edition one is frozen for licences and applications saved before Preview 19.
    val assessment = listOf(
        Dispatch("a1","Vocabulary","The ink is faint, but the date is still legible.","What can you do with the date?","Read it","Erase it","Change it","Legible means clear enough to read."),
        Dispatch("a2","Reading","Nell left before the bell. Oren waited for it, then took the ferry.","Who left first?","Nell","Oren","They left together","Before fixes the order of the two departures."),
        Dispatch("a3","Comprehension","Only sealed letters may cross. Your envelope has no wax.","What must happen first?","Seal the envelope","Board the ferry","Open the letter","Only marks a condition for passage."),
    )
    fun trials(language: Int): List<Dispatch> {
        val bridge = listOf("ponte", "সেতু", "ponte", "pont", "puente")[language]
        return assessment + Dispatch("a4","Translation","The guide points to a span of stone over the stream and says “$bridge”.",
            "Which word belongs on your English map?","Bridge","Forest","Tower","A bridge connects the two banks.")
    }
    val solo = listOf(
        Dispatch("s1","The baker’s blue door","The recipe says, ‘Fold in the petals sparingly.’ An entire basket sits beside the bowl.","How much lavender goes in?","A pinch","Half the basket","Every flower","The baker slips a lavender biscuit into your satchel. Sparingly means in small amounts.",
            ValleyGlossary.sparingly),
        Dispatch("s2","A boat for two","‘I can take either the goat or your trunk,’ says Oren. ‘You may come along in either case.’","Which group can cross together?","You and the goat","Both loads and you","Both loads alone","The goat leans over the rail to nibble your sleeve. Either offered a choice of one load.",
            ValleyGlossary.either),
        Dispatch("s3","The borrowed tune","A child whistles a refrain. Each verse is different, but the same four notes return after every one.","What is the refrain?","The returning notes","The first verse","The silence before it","The child teaches you the four notes. A refrain is the part that returns.",
            ValleyGlossary.refrain)
    )
    // Taking a letter to a household gives access to evidence the public route never sees.
    // The dispatch keeps its place in the ledger, even when the witness and puzzle change.
    val privateRoutes = listOf(
        Dispatch("m06","The child’s sketch","A child has drawn a ferry between two willows. Under the drawing she writes, ‘Face downstream. The landing is on your left.’ The river flows south.","On which bank do you wait?","East","West","North","A small boot print fills with water. Oren pulls up at the eastern landing.",
            ValleyGlossary.downstream),
        Dispatch("m11","The blue thread","Iva sets out three rolls marked ‘indigo linen’, ‘undyed wool’ and ‘ochre silk’. The stain on your wool is deep blue. Ochre is yellow earth.","Which cloth left the stain?","Indigo linen","Undyed wool","Ochre silk","Inside the indigo roll is a strip of decree. Iva recognises the mirror writing on it.",
            ValleyGlossary.ochre),
        Dispatch("m16","Smoke on the sketch","A dotted trail climbs from the refuge. Beside it Iva has drawn a chimney and written ‘Occupied only in winter’. It is midsummer.","What would surprise you here?","Smoke from the chimney","An empty bed","A cold hearth","Someone has lit a fire. Tavi is drying a map above it. A split cairn is circled in charcoal.",
            ValleyGlossary.occupied),
        Dispatch("m21","The narrow stair","The lintel bears a heron and the words ‘Petitioners descend in single file.’ Six worn seats face a raised bench. Pear branches grow between them.","Who once came down these steps?","People bringing requests","The royal cavalry","Only the judges","Eda brings you a pear. The court used to hear petitions here. Six names remain on a bench.",
            ValleyGlossary.petitioner),
        Dispatch("m26","Six keys","The families send six keys. ‘No fewer than six must turn together,’ the lid reads. The rider is waiting. One key is still in Eda’s pocket.","Can you open the box yet?","No, all six are needed","Yes, five will do","Yes, one is enough","Eda turns the last key herself. The rider takes the letters and leaves you the register.",
            ValleyGlossary.together)
    ).associateBy { it.id }

    val chapters = listOf(
        Dispatch("m01","A letter with no town","Nell unfolds a letter. Where the town should be, a knife has scraped away the top layer. The rest of the page is intact.","What happened to the address?","It was deliberately removed","Rain dissolved the page","There was never any writing","A curl of parchment is still caught in the fold. Someone scraped only the town’s name.",
            ValleyGlossary.intact),
        Dispatch("m02","The old hand","A second hand has written ‘retain all undelivered post’ beneath the seal.","What did the clerk order?","Keep the letters","Destroy the letters","Return them at once","Nell opens a drawer packed with thirty years of mail. Retain means keep.",
            ValleyGlossary.retain),
        Dispatch("m03","Watermark","Held to a lamp, the paper shows a heron beneath the writing. The same mark is woven into every sheet in the drawer.","What identifies the paper mill?","The heron","The handwriting","The address","Nell knows the heron. Her grandmother worked at the mill by Thorn Ferry.",
            ValleyGlossary.watermark),
        Dispatch("m04","The mill account","A ledger reads ‘six reams dispatched, two returned’. A ream is a bundle of paper.","How many bundles stayed away?","Four","Six","Two","Four bundles went north. The recipient signed with a drawing of a bell.",
            ValleyGlossary.ream),
        Dispatch("m05","Names in the margin","Six surnames run down the edge of a tax roll. Beside each, the clerk wrote ‘exempt’.","What were the households spared?","Paying the tax","Receiving letters","Using the road","The six families paid nothing the year the town vanished. Their names survive only in the margin.",
            ValleyGlossary.exempt),
        Dispatch("m06","The fork","A board at the fork reads ‘Ford impassable after rain’. It rained all night. A footbridge stands upstream.","Which crossing is safe according to the sign?","The footbridge","The ford","Both crossings","Beyond the footbridge, wet hoofprints lead to the ferryman’s shelter.",
            ValleyGlossary.ford),
        Dispatch("m07","Oren’s toll","‘I waive the fare for anyone carrying post,’ says Oren. You show him Nell’s bundle.","What do you owe?","Nothing","A double fare","A letter","Oren pushes the coins back. To waive a fee is to give up the right to collect it.",
            ValleyGlossary.waive),
        Dispatch("m08","Against the current","The river runs south. The boatman says the paper mill stood upstream.","Where was the mill?","North","South","On the sea","Behind a northern bend you find the wheel. A blue strip of cloth hangs from a spoke.",
            ValleyGlossary.upstream),
        Dispatch("m09","A missing subject","‘The riders warned the binders. They then rode home.’ The next line mentions saddles drying in the riders’ yard.","Who most likely rode home?","The riders","The binders","The millers","The riders knew the binders were in danger. Nobody recorded what the warning said.",
            ValleyGlossary.saddle),
        Dispatch("m10","Two bells","A brass label reads ‘One for passengers, the other for the abbey.’ Oren points to the second bell.","Who would answer it?","The abbey binders","Passengers on shore","The tax collector","Under the leather strap are three letters stamped into the metal. IVA.",
            ValleyGlossary.abbey),
        Dispatch("m11","The binding room","‘Mind the spine,’ says Iva, touching the narrow edge that holds the pages together.","What should you support?","The bound edge","The loose bookmark","The desk","Inside the spine lies a strip cut from a royal decree.",
            ValleyGlossary.spine),
        Dispatch("m12","A line in reverse","The sheet reads ‘ETAG’ in a mirror hand. Iva holds up a silver tray.","What word appears in the reflection?","GATE","GETA","TEAG","The gate was barred on the same morning as the last delivery.",
            ValleyGlossary.reflection),
        Dispatch("m13","The witness","‘I copied the order under duress,’ the binder wrote. A guard had threatened to take her daughter.","Did she copy it willingly?","No, she was forced","Yes, for a reward","She never copied it","The handwriting belongs to Iva’s mother. Iva pulls up a stool and asks you to read on.",
            ValleyGlossary.duress),
        Dispatch("m14","Another language","The glossary gives ‘porta’ as gate and ‘chiusa’ as closed. A guard has written ‘porta chiusa’.","Translate the report.","Gate closed","Gate open","Road closed","A closed gate kept the census riders outside. The people inside had time to hide.",
            ValleyGlossary.glossary),
        Dispatch("m15","The final line","‘Strike the town from the rolls, lest the levy find the children.’ Here levy means a force recruiting soldiers.","Why remove the name?","To protect the children","To recruit more soldiers","To halt the flood","The binder erased a kingdom on paper so its children could stay home.",
            ValleyGlossary.levy),
        Dispatch("m16","The winter path","Tavi calls the lower trail treacherous. Thin snow covers a sheet of ice.","How does Tavi judge that trail?","Dangerous","Short","Sheltered","The high trail takes longer. A line of salt stones guides the way.",
            ValleyGlossary.treacherous),
        Dispatch("m17","A cairn split in two","A cairn is a pile of stones marking a route. The map says ‘turn east at the divided cairn’.","Where do you turn?","At two heaps of stone","At a fallen tree","At the salt mine","East of the stones a slit in the rock admits a ribbon of warm air.",
            ValleyGlossary.cairn),
        Dispatch("m18","Smoke without fire","‘Unless the air moves, the lamp goes out.’ Your flame stays alight deep inside the tunnel.","What follows from Tavi’s rule?","Air is moving","The lamp is broken","The tunnel has no exit","A draught carries the smell of apples. There must be another opening.",
            ValleyGlossary.draught),
        Dispatch("m19","The mason’s mark","The inscription uses ‘sub’ for under and ‘via’ for road. A small arrow beneath ‘sub via’ points down.","Where is the latch?","Under the road","Above the arch","Across the river","A latch beneath the paving releases a stair. Its steps have been swept clean.",
            ValleyGlossary.inscription),
        Dispatch("m20","The view below","‘The valley lay concealed by the ridge until we reached the saddle.’ A saddle is a low point between peaks.","When could the riders see the valley?","At the low point","Before the ridge","Only after sunset","Smoke rises from six chimneys. The place the map calls empty is inhabited.",
            ValleyGlossary.saddlePass),
        Dispatch("m21","An orchard court","Eda says, ‘Our court bears fruit now.’ She is picking pears between rows of empty judges’ seats.","What was this orchard once?","A place for hearings","A ferry landing","A schoolroom","Under the roots is a stone bench with six names cut into its back.",
            ValleyGlossary.hearing),
        Dispatch("m22","The old charter","‘Each hearth shall have a voice.’ Eda explains that hearth meant a household in the old charter.","Who could speak?","Every household","Only the queen","Only the eldest judge","The six families governed together. The crown on the seal marked a place, not a person.",
            ValleyGlossary.hearth),
        Dispatch("m23","A promise kept","‘The keeper may withhold a name until its bearer consents.’ One family has yet to reply.","What must the keeper do?","Wait for permission","Publish all names","Erase the charter","Eda hands you five signed slips and one blank sheet. The sixth family is still deciding.",
            ValleyGlossary.withhold),
        Dispatch("m24","A name in two halves","In the orchard dialect ‘Aven’ means river and ‘mere’ means shelter. The seal reads ‘Avenmere’.","How would Eda translate the name?","River shelter","Mountain gate","Silent orchard","You have found the kingdom’s name. Eda asks what a mapmaker might do with it.",
            ValleyGlossary.dialect),
        Dispatch("m25","The sixth reply","‘You may tell them where we lived, provided our names stay here.’ The sixth family returns its slip unsigned.","What may you share?","The place alone","All six names","Only the surname","Eda pours six cups. You agree to leave the family names in the valley.",
            ValleyGlossary.provided),
        Dispatch("m26","The return post","A rider offers to deliver the letters on your behalf. You hand over the bundle, keeping only the register.","Who now carries the mail?","The rider","You","Nell","The first letter reaches its house thirty years late. A reply comes back the next morning.",
            ValleyGlossary.behalf),
        Dispatch("m27","Two accounts","The crown claimed the valley was deserted. A household book lists six births there that same winter.","How do the records relate?","They contradict each other","They agree","They concern different winters","A birth register is enough to challenge the royal account without naming the children.",
            ValleyGlossary.contradict),
        Dispatch("m28","The correction","Nell suggests an amendment to the register. She keeps the original page and pins a correction beside it.","What is an amendment here?","A change to the record","A new tax","An order to close the gate","Two accounts now lie side by side. Future readers will see what was changed.",
            ValleyGlossary.amendment),
        Dispatch("m29","The safe copy","‘Redact the names before copying the page.’ A pot of opaque ink sits beside the register.","What should remain visible?","The account without names","Only the names","The entire original","The copy identifies the valley and protects its households. Nell lets the ink dry.",
            ValleyGlossary.redact),
        Dispatch("m30","A place for the letters","A blank on the map, six exempt households, a threatened binder and a valley full of children. Nell opens the ledger.","Which ending fits the evidence?","The people hid their home from the levy","The river destroyed every house","The kingdom was invented by a rider","Nell dips her pen. For the first time in thirty years, a letter leaves Alderwick addressed to Avenmere.",
            ValleyGlossary.levy)
    )
}

internal data class GuildRecord(
    val seen: Boolean = false, val name: String = "", val language: Int = 0,
    val interest: Int = 0, val role: Int = 0, val cloth: Int = 0, val gear: Int = 0,
    val trials: String = "", val member: Boolean = false,
    val completed: Set<String> = emptySet(), val decisions: String = "",
    val notes: Map<String, String> = emptyMap(),
    val journey: Journey = Journey(),
    val portrait: String = Travellers.DEFAULT,
    val examVersion: Int = GuildAssessment.CURRENT,
) {
    val day get() = AlderRoad.chapters.takeWhile { it.id in completed }.size
    val registrationPending get() = !member && trials.isNotEmpty()
    val needsInvitation get() = !seen && !registrationPending
    val score get() = trials.count { it == '1' }
    val points get() = if (member) day * 10 + (score / 2) * 20 else 0
    val rank get() = AlderRoad.thresholds.indexOfLast { points >= it }
    val badge get() = "Rank ${AlderRoad.letters[rank]} · ${AlderRoad.ranks[rank]}"
    val pending get() = day == (decisions.length + 1) * 5
    val finished get() = decisions.length == AlderRoad.provinces.size
    // A region opens only after the previous region's decision, even on dispatch five.
    val region get() = decisions.length.coerceAtMost(AlderRoad.provinces.lastIndex)
    val nextThreshold get() = AlderRoad.thresholds.getOrNull(rank + 1)
    val rankFraction get() = nextThreshold?.let {
        val floor = AlderRoad.thresholds[rank]
        (points - floor).toFloat() / (it - floor)
    } ?: 1f

    val affiliation get() = when {
        !member -> "Free Traveller"
        journey.rescue.pilot -> "Pilots’ Guild"
        else -> "Heron Hall"
    }

    fun transfer(): GuildRecord {
        val rescue = journey.rescue
        if (!member || !rescue.finished || journey.crew.order.isNotEmpty()) return this
        if (!journey.at(if (rescue.pilot) "master" else "captain")) return this
        return copy(journey = journey.copy(rescue = rescue.copy(pilot = !rescue.pilot)))
    }

    fun valid(): Boolean {
        if (!member && (journey.rescue.pilot || journey.crew != com.lexicon.world.Crew())) return false
        if (examVersion !in 1..GuildAssessment.CURRENT || portrait !in Travellers || !journey.valid() || language !in AlderRoad.languages.indices || role !in AlderRoad.roles.indices ||
            interest !in AlderRoad.interests.indices || gear !in AlderRoad.gear.indices ||
            cloth !in AlderRoad.cloaks.indices || name.length > 28) return false
        if (trials.any { it !in "01" } || trials.length > 4 || trials.isNotEmpty() && name.isBlank()) return false
        if (member && (!seen || trials.length != 4) || !member && day > 0) return false
        if (decisions.any { it !in "01" } || decisions.length > AlderRoad.provinces.size ||
            day - decisions.length * 5 !in 0..5) return false
        val allowed = (AlderRoad.solo + AlderRoad.chapters.take(day)).map { it.id }.toSet()
        return allowed.containsAll(completed) && notes.all { (id, text) ->
            id in completed && text.isNotBlank() && text.length <= NOTE_LIMIT
        }
    }

    fun annotate(id: String, value: String): GuildRecord {
        if (id !in completed || value.length > NOTE_LIMIT) return this
        return copy(notes = if (value.isBlank()) notes - id else notes + (id to value.trim()))
    }

    fun entries(query: String, filter: JournalFilter) = journal.filter { entry ->
        val solo = entry in AlderRoad.solo
        val visible = when (filter) {
            JournalFilter.ALL -> true
            JournalFilter.SOLO -> solo
            JournalFilter.GUILD -> !solo
            JournalFilter.NOTES -> entry.id in notes
        }
        visible && listOf(entry.title, entry.passage, entry.prompt, entry.answer, entry.discovery,
            entry.fieldWord?.word.orEmpty(), entry.fieldWord?.definitions?.firstOrNull().orEmpty(),
            notes[entry.id].orEmpty(), entry.regionIndex?.let { AlderRoad.provinces[it].place }.orEmpty())
            .any { it.contains(query.trim(), ignoreCase = true) }
    }

    fun dispatch(index: Int): Dispatch {
        val standard = AlderRoad.chapters[index]
        val branch = decisions.getOrNull(index / 5 - 1)
        return if (branch == '0') AlderRoad.privateRoutes[standard.id] ?: standard else standard
    }
    val next get() = if (member && !pending && day < AlderRoad.chapters.size) dispatch(day) else null
    val journal get() = completed.toList().asReversed().mapNotNull { id ->
        val i = AlderRoad.chapters.indexOfFirst { it.id == id }
        if (i >= 0) dispatch(i) else AlderRoad.solo.find { it.id == id }
    }
    val assessment get() = GuildAssessment.questions(this)

    fun preferences(language: Int = this.language, interest: Int = this.interest, role: Int = this.role): GuildRecord {
        if (member || language !in AlderRoad.languages.indices || interest !in AlderRoad.interests.indices ||
            role !in AlderRoad.roles.indices) return this
        if (this.language == language && this.interest == interest && this.role == role) return this
        return copy(language = language, interest = interest, role = role, trials = "", examVersion = GuildAssessment.CURRENT)
    }

    fun trial(answer: String): GuildRecord {
        val test = assessment.getOrNull(trials.length) ?: return this
        if (member || name.isBlank() || answer !in test.options) return this
        return copy(seen = true, trials = trials + if (answer == test.answer) "1" else "0")
    }
    fun join() = if (!member && name.isNotBlank() && trials.length == 4)
        copy(seen = true, member = true) else this
    fun solve(mission: Dispatch, answer: String): GuildRecord {
        if (mission != next && mission !in AlderRoad.solo || answer != mission.answer) return this
        return copy(seen = true, completed = completed + mission.id)
    }
    fun choose(public: Boolean) = if (member && pending)
        copy(decisions = decisions + if (public) "1" else "0") else this
    fun consequence(index: Int): String = AlderRoad.provinces[index].let {
        if (decisions[index] == '1') it.publicResult else it.privateResult
    }
}

internal const val NOTE_LIMIT = 1200
internal enum class JournalFilter(val label: String) {
    ALL("All"), GUILD("Guild"), SOLO("Solo"), NOTES("With notes")
}

internal val Dispatch.regionIndex: Int?
    get() = AlderRoad.chapters.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.div(5)
