package com.lexicon.ui.screens

import com.lexicon.world.description

/** Only reference events already in the traveller’s own journal. */
internal fun GuildRecord.encounter(): String {
    val visitor = name.ifBlank { "traveller" }
    val j = journey
    return when {
        j.stop == "desks" && finished ->
            "Nell opens a fresh ledger. “I’ve left the first line for you, $visitor. How should we begin the next book?”"
        j.stop == "desks" && decisions.firstOrNull() == '1' ->
            "“Look, $visitor.” Nell turns the map towards you. “The baker saw your list in the square. That missing turn was behind his ovens.”"
        j.stop == "desks" && decisions.firstOrNull() == '0' ->
            "Nell slips a folded drawing across the desk. “One of the families sent this for you, $visitor. See the little ferry in the corner?”"
        j.stop == "desks" && member -> when (role) {
            0 -> "Nell makes room beside her inkstand. “Sit here, $visitor. You’ll see the old lettering better in this light.”"
            1 -> "Nell taps the mud on your boots with her ruler. “Found a shorter way back, $visitor? Mark it on my map.”"
            else -> "Nell leans closer. “How would you say ‘safe passage’ in ${AlderRoad.languages[language]}, $visitor? A rider asked me this morning.”"
        }
        j.stop == "desks" && trials.isNotEmpty() ->
            "Nell finds the ribbon in her ledger. “I kept your place, $visitor. Shall we carry on?”"
        j.at("dispatch") && j.ending.isEmpty() && j.objective != null -> when (j.objective?.where) {
            "mill" -> "“I’ve a letter for the keeper, $visitor. Nobody’s heard the bell since the flood. Ask Mara at the mill what woke her this morning.”"
            "quay" -> "“Two peals, you say?” Iris turns the envelope over. “Oren logs every crossing. Catch him down at the quay.”"
            "steps" -> "“A quarter to six.” Iris writes the time on the seal. “Take the ferry and check the tide marks on the steps.”"
            "haven" -> "“At ebb tide you can walk straight out to the reed beds. Look there before the water comes back.”"
            else -> j.description(visitor)
        }
        j.stop == "master" && j.signalled && j.ending == "village" ->
            "Fen sets a broken wheel spoke on the table. “The driver asked me to thank you, $visitor. We heard your bell in time.”"
        j.stop == "master" && j.signalled && j.ending == "pilot" ->
            "Fen brushes wool from his cuff. “Two whistles and the whole flock came home. Oren owes you breakfast, $visitor.”"
        j.stop == "master" && member && rank >= 6 ->
            "Fen slides his chair aside. “Take the head of the table, $visitor. The new riders want to hear about your crossing.”"
        j.stop == "hearth" && "s1" in completed ->
            "The baker waves you over. “Just a pinch, like you showed me.” A tray of lavender biscuits cools beside the hearth."
        j.stop == "quay" && "s2" in completed && j.ending.isEmpty() ->
            "Oren tucks a coil of rope out of reach. “Your little friend’s been chewing through the moorings again.” The goat noses your sleeve."
        else -> j.description(visitor)
    }
}
