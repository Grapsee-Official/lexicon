package com.lexicon.data

/** Original short definitions for the offline subject index. Each ID stays stable across sorting. */
internal object SubjectIndex {
    private val additions = mutableListOf<WordEntry>()
    private fun noun(word: String, ipa: String, meaning: String, example: String): String {
        val id = "subject-$word"
        additions += WordEntry(id, word, "/$ipa/", PartOfSpeech.NOUN, listOf(meaning), "",
            emptyList(), emptyList(), listOf(example), "English")
        return id
    }

    val ids = mapOf(
        "vocabulary" to listOf("serendipity", "eloquence", "ephemeral", "limerence", "ethereal", "solitude"),
        "geography" to listOf(
            noun("archipelago", "ˌɑːkɪˈpeləɡəʊ", "A group or chain of islands.", "A small ferry connects the islands of the archipelago."),
            noun("estuary", "ˈestʃuəri", "The tidal mouth of a river where fresh water meets the sea.", "At low tide, curlews gathered along the estuary."),
            noun("peninsula", "pəˈnɪnsjələ", "Land surrounded by water on most sides and joined to a larger landmass.", "We cycled to the lighthouse at the tip of the peninsula."),
            noun("longitude", "ˈlɒŋɡɪtjuːd", "Angular distance east or west of the prime meridian.", "The navigator used the ship’s clock to calculate longitude."),
            noun("latitude", "ˈlætɪtjuːd", "Angular distance north or south of the equator.", "At this latitude the summer nights are very short."),
            noun("watershed", "ˈwɔːtəʃed", "A ridge or boundary separating two drainage basins.", "Rain falling beyond the watershed feeds a different river."),
        ),
        "literature" to listOf(
            noun("metaphor", "ˈmetəfə", "A figure of speech that describes one thing as another.", "The poet uses a locked door as a metaphor for grief."),
            noun("allegory", "ˈælɪɡəri", "A story whose people and events also represent ideas.", "The tale of the rival gardeners is an allegory of war."),
            noun("sonnet", "ˈsɒnɪt", "A poem of fourteen lines, usually following a set pattern of rhythm and rhyme.", "She wrote a sonnet about the first frost."),
            noun("prologue", "ˈprəʊlɒɡ", "An opening section that introduces a play or story.", "The prologue describes the night the ship vanished."),
            noun("elegy", "ˈelədʒi", "A reflective poem, often written to mourn someone who has died.", "His elegy recalls his sister’s laugh."),
            noun("alliteration", "əˌlɪtəˈreɪʃən", "Repetition of the same initial consonant sound in nearby words.", "The phrase ‘wild winter winds’ uses alliteration."),
        ),
        "science" to listOf(
            noun("photosynthesis", "ˌfəʊtəʊˈsɪnθəsɪs", "The process by which plants and some other organisms use light energy to make sugars from carbon dioxide and water.", "The pondweed released oxygen during photosynthesis."),
            noun("osmosis", "ɒzˈməʊsɪs", "Movement of solvent through a selective membrane towards a region of lower solvent potential.", "Water enters the root hairs by osmosis."),
            noun("gravity", "ˈɡrævəti", "The attraction between objects that have mass.", "Gravity keeps the Moon in orbit around Earth."),
            noun("molecule", "ˈmɒlɪkjuːl", "A group of atoms bonded together as a distinct unit.", "A water molecule contains two hydrogen atoms and one oxygen atom."),
            noun("entropy", "ˈentrəpi", "A measure of how many microscopic arrangements can give rise to the same observable state.", "As the gas spread into the empty chamber, its entropy increased."),
            noun("ecosystem", "ˈiːkəʊsɪstəm", "A community of organisms interacting with each other and their physical surroundings.", "A fallen oak supports a small ecosystem."),
        ),
        "history" to listOf(
            noun("civilization", "ˌsɪvəlaɪˈzeɪʃən", "A society considered through its institutions, culture and ways of life.", "The seals offer clues about the Indus Valley civilization."),
            noun("chronicle", "ˈkrɒnɪkəl", "A record of events in the order they happened.", "The abbey chronicle mentions a flood that winter."),
            noun("dynasty", "ˈdɪnəsti", "A succession of rulers from the same family.", "The dynasty ruled for three generations."),
            noun("renaissance", "rɪˈneɪsəns", "A revival of artistic or intellectual activity.", "The arrival of the press sparked a literary renaissance."),
            noun("archaeology", "ˌɑːkiˈɒlədʒi", "The study of past human lives through material remains.", "Her interest in archaeology began with a shard of pottery."),
            noun("antiquity", "ænˈtɪkwəti", "The distant past, especially the age of ancient Greece and Rome.", "The harbour has been in use since antiquity."),
        ),
        "mythology" to listOf(
            noun("myth", "mɪθ", "A traditional story about the origins or beliefs of a community.", "The myth tells how the stars found their places."),
            noun("oracle", "ˈɒrəkəl", "A person or shrine through which a deity was believed to give advice.", "The travellers consulted an oracle before setting sail."),
            noun("phoenix", "ˈfiːnɪks", "A mythical bird reborn from its own ashes.", "A golden phoenix rose from the painted flames."),
            noun("labyrinth", "ˈlæbərɪnθ", "An intricate network of paths or passages.", "A thread guided him out of the labyrinth."),
            noun("titan", "ˈtaɪtən", "A being of immense power, named after the Titans of Greek myth.", "The sculptor carved a titan carrying a great stone."),
            noun("legend", "ˈledʒənd", "A traditional account often rooted in a particular person or place.", "Local legend says a bell lies beneath the lake."),
        ),
        "philosophy" to listOf(
            noun("ethics", "ˈeθɪks", "The study of right and wrong conduct.", "The class debated the ethics of keeping a secret."),
            noun("epistemology", "ɪˌpɪstəˈmɒlədʒi", "The study of knowledge and how we justify what we believe.", "Her essay on epistemology asks whether memory can be trusted."),
            noun("ontology", "ɒnˈtɒlədʒi", "The study of what exists and what it means to exist.", "The status of numbers is a question of ontology."),
            noun("stoicism", "ˈstəʊɪsɪzəm", "The ability to endure hardship without outward complaint.", "He bore the long delay with stoicism."),
            noun("virtue", "ˈvɜːtʃuː", "A quality regarded as morally good.", "She considered patience a virtue."),
            noun("reason", "ˈriːzən", "The ability to think logically and draw conclusions.", "They appealed to reason to settle the dispute."),
        ),
        "art_architecture" to listOf(
            noun("fresco", "ˈfreskəʊ", "A painting made on freshly laid wet plaster.", "A faded fresco covers the chapel ceiling."),
            noun("perspective", "pəˈspektɪv", "A way of representing depth and distance on a flat surface.", "The narrowing road gives the drawing perspective."),
            noun("arch", "ɑːtʃ", "A curved structure spanning an opening and supporting weight above it.", "We passed beneath a stone arch."),
            noun("colonnade", "ˌkɒləˈneɪd", "A row of columns supporting a roof or beam.", "The colonnade shaded the courtyard."),
            noun("mosaic", "məʊˈzeɪɪk", "A picture or pattern made from small pieces of stone, glass or tile.", "A mosaic of swallows decorated the floor."),
            noun("facade", "fəˈsɑːd", "The outward face of a building, especially its front.", "Ivy covered the brick facade."),
        ),
        "nature" to listOf(
            "petrichor",
            noun("meadow", "ˈmedəʊ", "A field of grass, often grown for hay.", "Buttercups dotted the meadow."),
            noun("hedgerow", "ˈhedʒrəʊ", "A line of shrubs and trees forming a boundary.", "A wren darted into the hedgerow."),
            noun("canopy", "ˈkænəpi", "The overhead layer formed by the branches and leaves of trees.", "Sunlight filtered through the canopy."),
            noun("flora", "ˈflɔːrə", "The plants of a particular place or time.", "The botanist recorded the island’s coastal flora."),
            noun("fauna", "ˈfɔːnə", "The animals of a particular place or time.", "The guide describes the fauna of the marsh."),
        ),
        "culture_traditions" to listOf(
            noun("heritage", "ˈherɪtɪdʒ", "Traditions, places and objects inherited from earlier generations.", "Boatbuilding is part of the town’s heritage."),
            noun("folklore", "ˈfəʊklɔː", "The stories and beliefs passed down within a community.", "Foxes appear often in local folklore."),
            noun("ritual", "ˈrɪtʃuəl", "A sequence of actions performed in an established order.", "Lighting the first candle was a winter ritual."),
            noun("custom", "ˈkʌstəm", "A practice widely followed in a community.", "It was the custom to welcome visitors with tea."),
            noun("festival", "ˈfestɪvəl", "A time of organised celebration.", "The harvest festival filled the square with music."),
            noun("tradition", "trəˈdɪʃən", "A belief or practice handed down through generations.", "Each spring the family renewed its tradition of planting a tree."),
        ),
    )
    val entries = additions.toList()
    fun words(category: String): List<WordEntry> = ids[category].orEmpty().map { id ->
        LexiconData.dictionary.first { it.id == id }
    }
}
