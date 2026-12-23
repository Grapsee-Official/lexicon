package com.lexicon.world

/** The next leg is derived from completed work. The route becomes permanent at the lamp. */
internal enum class TideLeg(val destination: String?) {
    UNREAD(null), LOG("roll"), LINE("stores"), SOUNDINGS("chart"), LENS("beacon"),
    RIDGE("cairn"), SKIFF("haven"), LAND("slip"), REPORT("captain"), HOME(null)
}

internal data class Rescue(
    val leg: TideLeg = TideLeg.UNREAD,
    val route: String = "",
    val pilot: Boolean = false,
) {
    val task get() = dispatches[leg]
    val active get() = leg.destination != null
    val finished get() = leg == TideLeg.HOME
    val standing get() = when (leg) {
        TideLeg.UNREAD -> "Visitor"
        TideLeg.REPORT -> "Rescuer"
        TideLeg.HOME -> if (pilot) "Sworn pilot" else "Friend of the ferry"
        else -> "On watch"
    }
    val keepsake get() = if (!finished) null else if (route == "light") "Blue lens" else "Ash oar"
    val outcome get() = if (route == "light")
        "Tess walked the exposed ridge by your blue light. She’s hung a second lamp there for the next traveller."
        else "You pulled Tess into the skiff. She’s tied a red ribbon to the last deep post so no other crew will ground there."

    fun valid() = (!pilot || finished) && when (leg) {
        TideLeg.RIDGE -> route == "light"
        TideLeg.SKIFF -> route == "boat"
        TideLeg.LAND, TideLeg.REPORT, TideLeg.HOME -> route == "light" || route == "boat"
        else -> route.isEmpty()
    }

    private companion object {
        val dispatches = mapOf(
            TideLeg.LOG to Errand("1","roll","An empty berth",
                "Linn opens the crew book. “Tess lit the outer lamp at dusk. The next line says ‘overdue’. She always signs herself back in.”",
                "What do we know about Tess?", "She should have returned by now", "She has signed off for the night",
                "Overdue means later than expected. Look at the empty line."),
            TideLeg.LINE to Errand("2","stores","The red coil",
                "A strand of red wool marks a new coil. The note reads, “Keep the frayed line for tying up sacks. The sound one goes aboard.”",
                "Which line do you take?", "The intact coil", "The one with loose fibres",
                "Here, sound describes the condition of the rope."),
            TideLeg.SOUNDINGS to Errand("3","chart","Between two marks",
                "“I can see the cairn to my north and reeds to my south.” Linn pins Tess’s message beside a sketch of the channel.",
                "Where is she stranded?", "South of the cairn", "North of the cairn",
                "Imagine you’re looking north at the stones. Which side are you standing on?"),
            TideLeg.RIDGE to Errand("4","cairn","The blue signal",
                "Tess lifts a mirror. Her reply flashes through the rain. “Hold the light steady until I’m abreast of the post.”",
                "When can you lower the lamp?", "When she draws level with the post", "When she first sees the post",
                "Abreast means side by side."),
            TideLeg.SKIFF to Errand("4","haven","The last deep post",
                "The skiff noses into the reeds. Tess calls, “Keep the tall post to port! There’s barely a hand of water beyond it.”",
                "Facing the bow, where should the post be?", "On your left", "On your right",
                "The left side of a boat is port when you face forward."),
            TideLeg.LAND to Errand("5","slip","Count them home",
                "Linn calls across the landing. “Three went out with me. Tess makes one more. Count me in when you write it down.”",
                "How many names go in the return book?", "Five", "Four",
                "Include Linn, the three who went with her and Tess."),
            TideLeg.REPORT to Errand("6","captain","The captain’s log",
                "Captain Eda offers you the pen. “We know the lamp went out. We found Tess well. Nobody saw what put out the light.”",
                "Which entry sticks to the evidence?", "The lamp was dark when we arrived", "The wind blew out the lamp",
                "The crew saw the darkness. They can only guess at the cause.")
        )
    }
}

internal fun Journey.beginRescue() = if (at("roll") && rescue.leg == TideLeg.UNREAD)
    copy(rescue = Rescue(TideLeg.LOG)) else this

internal fun Journey.chooseRoute(route: String): Journey {
    if (!at("beacon") || rescue.leg != TideLeg.LENS) return this
    return when (route) {
        "light" -> copy(rescue = Rescue(TideLeg.RIDGE, route))
        "boat" -> copy(rescue = Rescue(TideLeg.SKIFF, route))
        else -> this
    }
}

internal fun Journey.rescueAnswer(answer: String): Journey {
    val task = rescue.task ?: return this
    if (!at(task.where) || answer != task.solution) return this
    val next = when (rescue.leg) {
        TideLeg.LOG -> TideLeg.LINE
        TideLeg.LINE -> TideLeg.SOUNDINGS
        TideLeg.SOUNDINGS -> TideLeg.LENS
        TideLeg.RIDGE, TideLeg.SKIFF -> TideLeg.LAND
        TideLeg.LAND -> TideLeg.REPORT
        TideLeg.REPORT -> TideLeg.HOME
        else -> return this
    }
    return copy(rescue = rescue.copy(leg = next))
}

internal data class Freight(val id: String, val task: Errand, val fare: Int)

internal val cargoes = listOf(
    Freight("flour", Errand("F","mill","The baker’s consignment",
        "Mara fills two sacks. The manifest says ‘flour, less the weight of the sacking’.",
        "Which figure belongs on the receipt?", "The net weight", "The gross weight",
        "Net weight leaves out the packaging."), 4),
    Freight("pears", Errand("P","orchard","Pear season",
        "The cook orders two dozen pears for the ship. Six have split in transit. The grower offers to make up the shortfall.",
        "How many more should she send?", "Six", "Eighteen",
        "A shortfall is the amount still needed."), 3),
    Freight("hinges", Errand("H","smith","A crate for the lock",
        "Ansel holds out two parcels. “The lock keeper needs hinges for the floodgate. His order says ‘a spare pair besides the two fitted’.”",
        "How many loose hinges should you collect?", "Two", "Four",
        "The fitted hinges are already on the gate."), 5)
)

internal val crewOutfit = mapOf("Boat hook" to 5, "Signal flag" to 7)

internal data class Crew(
    val order: String = "",
    val collected: Boolean = false,
    val delivered: Set<String> = emptySet(),
    val owned: Set<String> = emptySet(),
) {
    val contract get() = cargoes.find { it.id == order }
    val destination get() = if (collected) "roll" else contract?.task?.where
    val coins get() = cargoes.filter { it.id in delivered }.sumOf { it.fare } -
        owned.sumOf { crewOutfit.getValue(it) }
    fun valid(pilot: Boolean) = (if (order.isEmpty()) !collected else
        pilot && contract != null && order !in delivered) &&
        delivered.all { id -> cargoes.any { it.id == id } } && owned.all { it in crewOutfit } && coins >= 0
}

internal fun Journey.takeFreight(id: String): Journey {
    if (!rescue.pilot || !at("roll") || crew.order.isNotEmpty() ||
        id in crew.delivered || cargoes.none { it.id == id }) return this
    return copy(crew = crew.copy(order = id))
}

internal fun Journey.collectFreight(answer: String): Journey {
    val task = crew.contract?.task ?: return this
    if (!at(task.where) || answer != task.solution || crew.collected) return this
    return copy(crew = crew.copy(collected = true))
}

internal fun Journey.deliverFreight(): Journey {
    if (!at("roll") || !crew.collected || !rescue.pilot) return this
    return copy(crew = Crew(delivered = crew.delivered + crew.order, owned = crew.owned))
}

internal fun Journey.buyGear(item: String): Journey {
    val price = crewOutfit[item] ?: return this
    if (!at("stores") || crew.coins < price || item in crew.owned) return this
    return copy(crew = crew.copy(owned = crew.owned + item), weapon = item)
}
