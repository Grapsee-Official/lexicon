package com.lexicon.world

import kotlin.math.hypot

// Survey coordinates are also the drawing coordinates. The floor survey
// also covers open ground between landmarks. Doors require a crossing action.
internal data class Point(val x: Float, val y: Float) {
    constructor(x: Int, y: Int) : this(x.toFloat(), y.toFloat())
    fun distance(to: Point) = hypot(x - to.x, y - to.y)
    fun towards(to: Point, fraction: Float) =
        Point(x + (to.x - x) * fraction, y + (to.y - y) * fraction)
}

internal data class Stop(val id: String, val name: String, val at: Point, val exit: String? = null)
internal data class Pathway(val from: String, val to: String, val points: List<Point>) {
    val length = points.zipWithNext { a, b -> a.distance(b) }.sum()
    fun position(distance: Float): Point {
        var left = distance.coerceAtLeast(0f)
        for (i in 1..points.lastIndex) {
            val span = points[i - 1].distance(points[i])
            if (left < span) return points[i - 1].towards(points[i], left / span)
            left -= span
        }
        return points.last()
    }
    fun reversed() = Pathway(to, from, points.reversed())
}

internal class District(val name: String, vararg locations: Stop, paths: District.() -> Unit) {
    val stops = locations.associateBy { it.id }
    private val links = mutableListOf<Pathway>()
    val roads: List<Pathway> get() = links
    fun link(from: String, to: String, vararg bends: Int) {
        require(bends.size % 2 == 0)
        links += Pathway(from, to, listOf(stops.getValue(from).at) +
            bends.toList().chunked(2).map { Point(it[0], it[1]) } + stops.getValue(to).at)
    }
    init {
        require(stops.size == locations.size)
        paths()
    }
    private val adjacent = (roads + roads.map { it.reversed() }).groupBy { it.from }

    // All edges have positive length. Compute a shortest walk, without ever
    // letting a tap on a distant building cut a corner through the river.
    fun walk(start: String, end: String): List<Pathway> {
        if (start !in stops || end !in stops || start == end) return emptyList()
        val distance = mutableMapOf(start to 0f)
        val previous = mutableMapOf<String, Pathway>()
        val open = stops.keys.toMutableSet()
        while (open.isNotEmpty()) {
            val here = open.minBy { distance[it] ?: Float.POSITIVE_INFINITY }
            val cost = distance[here] ?: break
            if (here == end) break
            open.remove(here)
            for (edge in adjacent[here].orEmpty()) {
                val next = cost + edge.length
                if (next < (distance[edge.to] ?: Float.POSITIVE_INFINITY)) {
                    distance[edge.to] = next
                    previous[edge.to] = edge
                }
            }
        }
        if (end !in previous) return emptyList()
        return generateSequence(previous[end]) { previous[it.from] }.toList().asReversed()
    }
}

internal object Alderwick {
    const val WIDTH = 800
    const val HEIGHT = 960
    private fun stop(id: String, name: String, x: Int, y: Int, exit: String? = null) =
        Stop(id, name, Point(x, y), exit)

    val valley = District("Alderwick",
        stop("road", "South road", 318, 856),
        stop("orchard", "Orchard", 126, 699),
        stop("bridge", "Stone bridge", 393, 572),
        stop("mill", "Windmill", 148, 378),
        stop("hall", "Guild hall", 489, 273, "entry"),
        stop("quay", "East quay", 673, 478, "jetty"),
        stop("smith", "Forge", 642, 791)
    ) {
        link("road", "orchard", 247, 836, 188, 795, 153, 738)
        link("orchard", "bridge", 201, 711, 307, 680, 388, 640)
        link("road", "bridge", 350, 790, 405, 747, 418, 710, 389, 642)
        link("road", "smith", 418, 870, 508, 837, 574, 787)
        link("bridge", "mill", 377, 494, 350, 445, 238, 427)
        link("bridge", "hall", 392, 494, 412, 433, 487, 354)
        link("hall", "quay", 529, 350, 601, 383, 642, 421)
    }

    val house = District("Heron Hall",
        stop("entry", "Courtyard", 393, 857, "hall"),
        stop("desks", "Nell’s desk", 178, 660),
        stop("dispatch", "Dispatches", 613, 660),
        stop("hearth", "Refectory", 164, 409),
        stop("stairs", "Gallery", 400, 448),
        stop("master", "Guildmaster", 400, 231),
        stop("arms", "Armoury", 635, 410)
    ) {
        link("entry", "desks", 392, 742, 234, 741)
        link("entry", "dispatch", 392, 742, 557, 741)
        link("desks", "stairs", 309, 645, 347, 506)
        link("dispatch", "stairs", 498, 649, 461, 509)
        link("stairs", "master", 400, 336)
        link("stairs", "arms", 546, 450)
        link("stairs", "hearth", 277, 448)
    }

    val ferry = District("Thorn Ferry",
        stop("jetty", "Return ferry", 176, 818, "quay"),
        stop("inn", "Boat house", 544, 740, "slip"),
        stop("steps", "Tide steps", 381, 607),
        stop("bell", "Bell tower", 198, 363),
        stop("cairn", "Watch cairn", 635, 317),
        stop("haven", "Reed beds", 658, 525)
    ) {
        link("jetty", "inn", 265, 818, 350, 755, 447, 737)
        link("inn", "steps", 467, 699, 404, 664)
        link("steps", "bell", 333, 547, 260, 499, 214, 443)
        link("steps", "haven", 469, 569, 559, 588)
        link("haven", "cairn", 623, 461, 642, 392)
        link("bell", "cairn", 287, 359, 383, 316, 489, 349, 565, 348)
    }
    val pilots = District("Pilots’ Guild",
        stop("slip", "Landing", 400, 858, "inn"),
        stop("roll", "Crew desk", 165, 649),
        stop("stores", "Rope loft", 635, 646),
        stop("chart", "Chart table", 400, 461),
        stop("captain", "Captain", 165, 264),
        stop("beacon", "Light room", 635, 264)
    ) {
        link("slip", "roll", 400, 757, 165, 757)
        link("slip", "stores", 400, 757, 635, 757)
        link("roll", "chart", 285, 649, 337, 512)
        link("stores", "chart", 515, 646, 463, 512)
        link("chart", "captain", 295, 438, 270, 264)
        link("chart", "beacon", 505, 438, 530, 264)
    }
    val districts = listOf(valley, house, ferry, pilots)
    val places = districts.flatMap { it.stops.values }.associateBy { it.id }
    fun district(id: String) = districts.single { id in it.stops }
}

// A journey is advanced by arriving at a connected endpoint, never by a UI
// request to overwrite position. Every completed leg is a resumable checkpoint.
internal data class Journey(
    val stop: String = "road",
    val finds: String = "",
    val ending: String = "",
    val weapon: String = "Cane",
    val signalled: Boolean = false,
    val rescue: Rescue = Rescue(),
    val crew: Crew = Crew(),
    val roam: Point? = null,
) {
    val area get() = Alderwick.district(stop)
    val here get() = Alderwick.places.getValue(stop)
    val feet get() = roam ?: here.at
    val nearest get() = if (roam == null) here else area.stops.values.minBy { it.at.distance(roam) }
    val location get() = if (roam == null) here.name else "Near ${nearest.name}"
    fun at(id: String) = roam == null && stop == id
    fun walkTo(point: Point): Journey {
        area.ground.route(feet, point) ?: return this
        val place = area.stops.values.firstOrNull { it.at == point }
        return if (place == null) copy(roam = point) else copy(stop = place.id, roam = null)
    }

    val objective get() = errands.getOrNull(finds.length)
    val task get() = objective?.takeIf { at(it.where) }
    val reward get() = when (ending) {
        "village" -> "Copper bell"
        "pilot" -> "Pilot’s whistle"
        else -> null
    }
    val watch get() = when (ending) {
        "village" -> villageWatch
        "pilot" -> pilotWatch
        else -> null
    }
    val watchHere get() = watch?.takeIf { !signalled && at(it.where) }
    fun signal(choice: String) = if (watchHere?.answer == choice) copy(signalled = true) else this

    val kit get() = equipment + crew.owned.sorted()
    fun valid() = rescue.valid() && crew.valid(rescue.pilot) && (rescue.finished || crew == Crew()) && (!signalled || reward != null) && stop in Alderwick.places && (roam == null || (roam in area.ground && area.stops.values.none { it.at == roam })) && weapon in kit &&
        seals.startsWith(finds) &&
        (ending.isEmpty() || (objective == null && ending in listOf("village", "pilot")))
    fun arrive(id: String) = if (roam == null && area.roads.any {
        (it.from == stop && it.to == id) || (it.to == stop && it.from == id)
    }) copy(stop = id) else this
    fun cross() = here.exit?.takeIf { roam == null }?.let { copy(stop = it) } ?: this
    fun answer(choice: String) = task?.takeIf { choice == it.solution }?.let {
        copy(finds = finds + it.seal)
    } ?: this
    fun decide(choice: String) = if (at("dispatch") && objective == null && ending.isEmpty() &&
        choice in listOf("village", "pilot")) copy(ending = choice) else this
    fun equip(item: String) = if (roam == null && stop in listOf("smith", "arms", "stores") && item in kit)
        copy(weapon = item) else this
    companion object {
        private val seals by lazy { errands.joinToString("") { it.seal } }
        val equipment = listOf("Cane", "Yew bow", "Sabre", "Pike", "Wood axe", "War hammer", "Buckler", "Glaive")
    }
}

internal data class Watch(val where: String, val title: String, val message: String,
    val answer: String, val other: String, val hint: String, val result: String)

private val villageWatch = Watch("mill", "The first watch",
    "Mara hands you the copper bell. A boy runs up from the bridge, breathless. “A cart lost a wheel in the shallows. The ferry is about to leave!”",
    "Ring once", "Ring twice", "One stroke warns the pilot. Two mean the channel is clear.",
    "One note carries across the fields. The ferry stays tied up until the axle is clear. Mara writes your name at the top of the village watch.")
private val pilotWatch = Watch("quay", "An answer in the mist",
    "A double whistle carries over the fog. Oren checks the channel. “The snag has floated free. Tell them it’s safe to come in.”",
    "Whistle twice", "Whistle once", "The pilots use the tower’s code. Recall the two peals at low water.",
    "Two whistles. A bow noses out of the mist, then six wet sheep and a very relieved shepherd. Oren lets you tie the painter.")

internal data class Errand(val seal: String, val where: String, val title: String,
    val clue: String, val question: String, val solution: String, val wrong: String, val hint: String)

internal val errands = listOf(
    Errand("M", "mill", "A mill without wind",
        "“The sails were still when I heard it,” says Mara. “Two peals, then the sound of oars. I wrote down the hour.”",
        "What did Mara hear twice?", "A bell ringing", "A sail turning", "A peal is a loud ringing sound."),
    Errand("Q", "quay", "The boatman’s log",
        "Oren lays a wet book on the bollard. “The bell rang a quarter before six. My watch stopped ten minutes later.”",
        "When did the bell ring?", "5:45", "5:55", "A quarter of an hour is fifteen minutes. Start at six and count back."),
    Errand("T", "steps", "A mark on the stone",
        "Two lines are cut into the stair. The higher reads ‘Flood’. The lower reads ‘Ebb’. A wet footprint lies just below the lower line.",
        "Which way was the water moving?", "Out to sea", "Up the steps", "An ebb is the retreat of the tide."),
    Errand("R", "haven", "The hollow stem",
        "A child has left a reed pipe in a basket. Its tag reads, “For the pilot, lest the fog return.”",
        "Why leave a pipe?", "In case fog comes back", "To bring back the fog", "Lest introduces something the writer hopes to avoid."),
    Errand("B", "bell", "The missing rope",
        "There is no rope in the tower. In the bronze you find two fresh dents and a note. “I struck it twice with my oar to guide the last boat home.”",
        "What made the sound?", "A boatman’s oar", "The wind in the reeds", "Look for what struck the bronze."),
    Errand("L", "dispatch", "A signal of our own",
        "Iris brings out the old register. “A single stroke means danger. A pair means the channel is clear. Which did our pilot hear?”",
        "What signal did the two peals send?", "Safe passage", "Keep away", "A pair means two.")
)

// A destination on a different sheet is reached by taking the marked exit.
// The route never silently takes a ferry or enters a building.
internal fun Journey.routeTo(goal: String): String {
    val dest = Alderwick.district(goal)
    if (dest == area) return goal
    val queue = ArrayDeque<Pair<District, String?>>()
    val seen = mutableSetOf(area)
    queue.add(area to null)
    while (queue.isNotEmpty()) {
        val (district, first) = queue.removeFirst()
        for (door in district.stops.values) {
            val neighbour = Alderwick.district(door.exit ?: continue)
            if (!seen.add(neighbour)) continue
            val via = first ?: door.id
            if (neighbour == dest) return via
            queue.add(neighbour to via)
        }
    }
    error("No crossing to ${dest.name}")
}

internal val Journey.guide: String? get() {
    val goal = crew.destination ?: rescue.leg.destination ?: objective?.where ?: if (ending.isEmpty()) "dispatch"
        else watch?.takeUnless { signalled }?.where ?: return null
    return routeTo(goal)
}

internal fun Journey.description(traveller: String) = when (stop) {
    "road" -> if (signalled) "Below the notice about the bells, someone has pinned a thank-you note addressed to $traveller."
        else if (reward != null) "Someone has crossed out the old notice. The first watch is about to begin."
        else "A note flutters on the gate. Two bells sounded at low water. Mara at the windmill heard them first."
    "orchard" -> "Each pear tree bears a brass tag. The oldest, planted by the ferry crew, is bent towards the river."
    "bridge" -> "There’s a notch in the parapet for an oar. From here you can see both banks of the river."
    "mill" -> if (ending == "village" && signalled) villageWatch.result
        else if (ending == "village") "Mara rings the little bell at the mill. Across the water a second bell answers."
        else "Mara is patching a sail with scraps of flour sack. She points downstream to Oren’s landing."
    "hall" -> "A brass heron hangs above the door. Nell keeps the register on the left. Iris takes dispatches on the right."
    "quay" -> if (ending == "pilot" && signalled) pilotWatch.result
        else if (ending == "pilot") "Oren whistles twice. The answering call comes back through the mist."
        else "Oren holds the boat against the steps. The crossing to Thorn Ferry takes one turn of the glass."
    "smith", "arms" -> "Ansel lays out the rack. “Take what suits your hand. I’ll keep the rest here.”"
    "entry" -> "The smell of bread drifts down the gallery. Beyond the counters a carpet leads upstairs."
    "desks" -> "Nell turns the ledger round. “Here you are, $traveller. Shall we look at your papers?”"
    "dispatch" -> when (ending) {
        "village" -> "Iris has sent the signal book to every house. At dusk, the village takes the first watch."
        "pilot" -> "The pilots keep the code. Iris has put your name beside theirs on the night watch."
        else -> "Iris sorts ferry logs by the colour of the wax. “Bring me the tower keeper’s account.”"
    }
    "hearth" -> "A bench is free by the oven. Someone has carved a line of tiny boats into the oak."
    "stairs" -> "The upper treads are worn smooth. A light is still burning in the guildmaster’s study."
    "master" -> if (reward == null) "“Find out who rang that bell,” says Master Fen. “The tower lost its rope in the spring flood.”"
        else "Fen recognises the $reward. “You got the last boat home, $traveller. We owe you a quiet crossing.”"
    "jetty" -> "The ferryman loops the painter round a post. The tide steps lie beyond the boat house."
    "inn" -> "Above the nets, a painted anchor points to the Pilots’ Guild. A crew list hangs just inside."
    "slip" -> if (rescue.finished) "Tess has left a pot of tea on the landing. The crew have saved you a mug."
        else "The landing rises on oak piles. At the crew desk, Linn checks each boat against the roll."
    "roll" -> if (rescue.finished) "Linn taps the last line of the register. “Everyone accounted for, $traveller.”"
        else "Linn marks the last homecoming in blue ink. One line on her page is still dry."
    "chart" -> "A brass divider holds down a chart of the shoals. Someone has traced a narrow ridge in blue."
    "stores" -> "Fresh coils of hemp hang above the tide line. A pair of shears lies open on a chest."
    "captain" -> when {
        rescue.pilot -> "Eda makes room at the wheel. “Your watch, $traveller. Keep the bow to the light.”"
        rescue.finished -> "“Choose a watch with us whenever you like, $traveller.” Eda offers you the ship’s articles."
        else -> "Captain Eda keeps her log by the window. “Ask Linn who’s still out. We leave no one on the shoal.”"
    }
    "beacon" -> "Beyond the blue glass, the dark line of the ridge curves towards the cairn."
    "steps" -> "As the river ebbs a second stair appears, green with weed."
    "bell" -> "Two small dents shine like pennies on the rim of the bronze bell."
    "cairn" -> if (rescue.finished && rescue.route == "light") rescue.outcome else "A crooked pennant marks the shoal. Beneath a loose stone lies a child’s sketch of a reed whistle."
    "haven" -> if (rescue.finished && rescue.route == "boat") rescue.outcome else "Wind combs the reed beds. Cut stems whistle in the shallows."
    else -> error("Missing place description for $stop")
}
