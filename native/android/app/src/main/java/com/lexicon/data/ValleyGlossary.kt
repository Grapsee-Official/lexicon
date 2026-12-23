package com.lexicon.data

import com.lexicon.data.PartOfSpeech.*

/** Original examples keep the offline dictionary free of expedition spoilers.
 * Keep separate IDs for different senses so a saved word retains its context.
 */
internal object ValleyGlossary {
    private fun entry(key: String, word: String, pos: PartOfSpeech, ipa: String, meaning: String, example: String) =
        WordEntry(
            id = "valley-$key", word = word, phonetic = "/$ipa/", partOfSpeech = pos,
            definitions = listOf(meaning), examples = listOf(example), language = "English",
            etymology = "", synonyms = emptyList(), antonyms = emptyList(),
        )

    val sparingly = entry("sparingly", "sparingly", ADVERB, "ˈspeərɪŋli",
        "In very small amounts, as with a strong flavour.",
        "Use the rosewater sparingly or it will overwhelm the honey.")
    val either = entry("either", "either", PRONOUN, "ˈaɪðə",
        "One or the other of two alternatives.",
        "Either of these paths leads to the ferry.")
    val refrain = entry("refrain", "refrain", NOUN, "rɪˈfreɪn",
        "The part of a song that comes back after each verse.",
        "Even the youngest children knew the refrain.")
    val downstream = entry("downstream", "downstream", ADVERB, "ˌdaʊnˈstriːm",
        "In the direction the river flows.",
        "The little boat drifted downstream.")
    val ochre = entry("ochre", "ochre", NOUN, "ˈəʊkə",
        "An earthy yellow pigment.",
        "The painter mixed ochre with a little oil.")
    val occupied = entry("occupied", "occupied", ADJECTIVE, "ˈɒkjʊpaɪd",
        "In use by someone.",
        "By dusk every bed in the inn was occupied.")
    val petitioner = entry("petitioner", "petitioner", NOUN, "pəˈtɪʃənə",
        "Someone who makes a formal request.",
        "The petitioner asked the council to repair the bridge.")
    val together = entry("together", "together", ADVERB, "təˈɡeðə",
        "At the same time.",
        "The bells rang together at noon.")
    val intact = entry("intact", "intact", ADJECTIVE, "ɪnˈtækt",
        "Still whole and undamaged.",
        "The letter was damp, but the seal was intact.")
    val retain = entry("retain", "retain", VERB, "rɪˈteɪn",
        "To keep something in your possession.",
        "Please retain your ticket until the end of the journey.")
    val watermark = entry("watermark", "watermark", NOUN, "ˈwɔːtəmɑːk",
        "A design visible when paper is held up to the light.",
        "A tiny fox appeared in the watermark.")
    val ream = entry("ream", "ream", NOUN, "riːm",
        "A bundle of sheets of paper.",
        "The printer ordered a ream of paper.")
    val exempt = entry("exempt", "exempt", ADJECTIVE, "ɪɡˈzempt",
        "Free from an obligation that usually applies.",
        "Children are exempt from the ferry toll.")
    val ford = entry("ford", "ford", NOUN, "fɔːd",
        "A shallow place where people can cross a river.",
        "The cart crossed the stream at the ford.")
    val waive = entry("waive", "waive", VERB, "weɪv",
        "To give up a right, such as the right to collect a fare.",
        "The keeper agreed to waive the fee.")
    val upstream = entry("upstream", "upstream", ADVERB, "ˌʌpˈstriːm",
        "Towards the source of a river.",
        "Trout swam upstream past the old mill.")
    val saddle = entry("saddle", "saddle", NOUN, "ˈsædəl",
        "A seat fastened to the back of a riding animal.",
        "Nell lifted the saddle from the pony’s back.")
    val abbey = entry("abbey", "abbey", NOUN, "ˈæbi",
        "A religious community or the buildings where it lives.",
        "The bells of the abbey rang at dawn.")
    val spine = entry("spine", "spine", NOUN, "spaɪn",
        "The bound edge of a book.",
        "The title on the spine had faded.")
    val reflection = entry("reflection", "reflection", NOUN, "rɪˈflekʃən",
        "An image that appears in a mirror or polished surface.",
        "A ripple broke the tower’s reflection.")
    val duress = entry("duress", "duress", NOUN, "djʊˈres",
        "Pressure from a threat that forces someone to act.",
        "The witness signed the letter under duress.")
    val glossary = entry("glossary", "glossary", NOUN, "ˈɡlɒsəri",
        "A list that explains unfamiliar words in a text.",
        "A short glossary explains the boatmen’s terms.")
    val levy = entry("levy", "levy", NOUN, "ˈlevi",
        "The compulsory recruitment of people for military service.",
        "The levy took two people from each village.")
    val treacherous = entry("treacherous", "treacherous", ADJECTIVE, "ˈtretʃərəs",
        "Dangerous in a way that is easy to miss.",
        "A thin layer of ice made the steps treacherous.")
    val cairn = entry("cairn", "cairn", NOUN, "keən",
        "A heap of stones, often used to mark a route.",
        "A cairn marked the summit.")
    val draught = entry("draught", "draught", NOUN, "drɑːft",
        "A current of air, often through a small opening.",
        "A draught blew out the candle.")
    val inscription = entry("inscription", "inscription", NOUN, "ɪnˈskrɪpʃən",
        "Words cut into a surface such as stone.",
        "Moss covered the inscription above the gate.")
    val saddlePass = entry("saddlePass", "saddle", NOUN, "ˈsædəl",
        "A low ridge between two higher peaks.",
        "We pitched our tent in the saddle between the peaks.")
    val hearing = entry("hearing", "hearing", NOUN, "ˈhɪərɪŋ",
        "A meeting where a court listens to evidence or requests.",
        "The judge set a date for the hearing.")
    val hearth = entry("hearth", "hearth", NOUN, "hɑːθ",
        "A fireplace, sometimes used to represent a home or household.",
        "A kettle hung over the hearth.")
    val withhold = entry("withhold", "withhold", VERB, "wɪðˈhəʊld",
        "To keep something back.",
        "The editor chose to withhold the witness’s name.")
    val dialect = entry("dialect", "dialect", NOUN, "ˈdaɪəlekt",
        "A form of a language used by a particular community.",
        "Her grandfather taught her the local dialect.")
    val provided = entry("provided", "provided", CONJUNCTION, "prəˈvaɪdɪd",
        "On the condition that something is true.",
        "We can cross the pass provided the weather holds.")
    val behalf = entry("behalf", "behalf", NOUN, "bɪˈhɑːf",
        "On someone’s behalf means as their representative.",
        "I signed on behalf of my family.")
    val contradict = entry("contradict", "contradict", VERB, "ˌkɒntrəˈdɪkt",
        "To make a claim that cannot be true alongside another.",
        "The two accounts contradict each other.")
    val amendment = entry("amendment", "amendment", NOUN, "əˈmendmənt",
        "A change made to an existing document.",
        "We proposed an amendment to the charter.")
    val redact = entry("redact", "redact", VERB, "rɪˈdækt",
        "To hide sensitive parts of a document before sharing it.",
        "Please redact the addresses before you publish the report.")

    val entries = listOf(
        sparingly, either, refrain, downstream, ochre, occupied,
        petitioner, together, intact, retain, watermark, ream,
        exempt, ford, waive, upstream, saddle, abbey,
        spine, reflection, duress, glossary, levy, treacherous,
        cairn, draught, inscription, saddlePass, hearing, hearth,
        withhold, dialect, provided, behalf, contradict, amendment,
        redact,
    )
}
