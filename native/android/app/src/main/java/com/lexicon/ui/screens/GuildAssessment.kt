package com.lexicon.ui.screens

/**
 * Never change the contents of a published edition. A save records the edition,
 * choices and marks. Each question can only depend on marks that preceded it.
 */
internal object GuildAssessment {
    const val CURRENT = 2

    private val vocabulary = listOf(
        Dispatch("v2-tale", "Vocabulary", "“Take this loaf,” said the fox. “It will sustain you until you reach the inn.”",
            "What does the fox expect the bread to do?", "Keep you going", "Show you the way", "Pay the innkeeper",
            "To sustain someone is to give them enough to carry on."),
        Dispatch("v2-map", "Vocabulary", "The surveyor drew a dotted line at the ford. In summer, carts crossed the river there.",
            "What does a ford mark?", "Shallow water", "A toll bridge", "A mooring for boats",
            "A ford is a shallow place where you can cross a river on foot or by vehicle."),
        Dispatch("v2-script", "Vocabulary", "A later clerk struck out the old toll. The original price is still visible beneath a stroke of red ink.",
            "What did the clerk do?", "Crossed out a charge", "Raised a price", "Copied a receipt",
            "To strike out words is to draw a line through them.")
    )
    private val reading = listOf(
        Dispatch("v2-loaf", "Reading", "The fox packed bread at dawn. By noon the traveller had eaten half. The rest went to a hungry crow.",
            "Who ate the second half?", "The crow", "The traveller", "The fox", "The rest refers to the other half of the loaf."),
        Dispatch("v2-crow", "Reading", "“I never went inside,” the crow said. “From the sill I counted three cups, one still steaming.”",
            "What does the crow know for certain?", "There were three cups", "Three guests drank tea", "The inn was empty",
            "The cups were visible from the window. The number of guests is still a guess."),
        Dispatch("v2-route", "Reading", "In summer use the ford. After heavy rain, take the high bridge. It rained hard last night.",
            "Which route should the carter take?", "The high bridge", "The ford", "The riverbank",
            "Last night’s rain makes the second instruction apply."),
        Dispatch("v2-diversion", "Reading", "The ford lies west of the mill. A flood closed it. The only other crossing is a mile east of the mill.",
            "You are at the mill. Where can you cross?", "A mile to the east", "West of the mill", "At the mill",
            "It refers to the ford. The eastern crossing is still open."),
        Dispatch("v2-receipt", "Reading", "A red line crosses out ‘six pence’. Below it the clerk has written ‘four pence, paid in full’.",
            "How much does the rider still owe?", "Nothing", "Two pence", "Four pence",
            "Paid in full means the rider has settled the whole charge."),
        Dispatch("v2-ink", "Reading", "The rain blurred every entry on the page. The correction, in the same ink, has sharp edges.",
            "When was the correction most likely made?", "After the page dried", "Before the rain", "During the downpour",
            "A wet page would have blurred the new writing too.")
    )
    private val comprehension = listOf(
        Dispatch("v2-copy", "Comprehension", "Copy the address exactly. Leave a gap for each missing word. The last word is missing.",
            "How should your copy end?", "With a gap", "With a guess", "With your name",
            "A gap shows the next reader where the address is incomplete."),
        Dispatch("v2-margin", "Comprehension", "“Copy the letter as it stands,” Nell says. “Any corrections belong in the margin.” You spot a misspelt name.",
            "How should you record the name?", "Keep it and add a side note", "Replace it in the text", "Leave it out",
            "As it stands preserves the original spelling. The margin is the space beside it."),
        Dispatch("v2-trail", "Comprehension", "Follow the white stones until the oak. From the oak follow the red ribbons. You have reached the oak.",
            "Which marks should you look for now?", "Red ribbons", "White stones", "Oak leaves",
            "Until marks the point where the first instruction ends."),
        Dispatch("v2-beacon", "Comprehension", "“Unless you see two lamps, stay on the ridge.” A lamp shines on the bank. Its reflection flickers below.",
            "What should you do?", "Wait on the ridge", "Walk to the bank", "Light a second lamp",
            "Unless makes two separate lamps a condition for leaving. One reflection does not count."),
        Dispatch("v2-message", "Comprehension", "Oren asks you to tell Nell, “The boat leaves after noon.”",
            "Which message keeps his meaning?", "It sails later than noon", "It sails at noon", "It sails before noon",
            "After means later than the stated time."),
        Dispatch("v2-promise", "Comprehension", "The rider says, “I might reach the quay by dusk.” Nell wants to know whether to promise a delivery tonight.",
            "Which account preserves the rider’s meaning?", "Arrival is possible by dusk", "Arrival is certain by dusk", "Arrival is impossible by dusk",
            "Might leaves room for doubt. A promise would change what the rider said.")
    )

    private fun translation(language: Int, extended: Boolean): Dispatch {
        val message = if (extended) listOf("The ferry won’t run until dawn.", "ভোরের আগে খেয়া ছাড়বে না।",
            "Il traghetto non partirà prima dell’alba.", "Le bac ne partira pas avant l’aube.", "El ferry no saldrá antes del amanecer.")
        else listOf("The crossing is shut.", "পারাপার বন্ধ।", "Il passaggio è chiuso.", "Le passage est fermé.", "El paso está cerrado.")
        val prompt = if (language == 0) "How would you put that in plain English?" else "What would you tell an English-speaking rider?"
        return if (extended) Dispatch("v2-dawn-$language", "Translation", message[language], prompt,
            "Dawn is the earliest departure", "Leave before dawn", "The last boat leaves at dusk",
            "The note rules out any crossing before first light. It gives no exact departure time.")
        else Dispatch("v2-shut-$language", "Translation", message[language], prompt,
            "You can’t cross here", "The crossing is free", "Cross here now", "The way across is closed.")
    }

    fun questions(record: GuildRecord): List<Dispatch> = with(record) {
        if (examVersion == 1) return AlderRoad.trials(language)
        listOf(
            vocabulary[interest],
            reading[interest * 2 + if (trials.getOrNull(0) == '1') 1 else 0],
            comprehension[role * 2 + if (trials.getOrNull(1) == '1') 1 else 0],
            translation(language, trials.getOrNull(2) == '1')
        )
    }
}
