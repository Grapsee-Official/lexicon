package com.lexicon.ui.screens

import com.lexicon.R

internal data class DiscoveryEntry(val id: String, val title: String, val sub: String, val art: Int, val body: String, val source: String = "")

internal object ExploreCatalog {
    val tools = listOf(
        DiscoveryEntry("tools0", "Languages", "Translate & listen", R.drawable.explore_o0, "Good morning|Buongiorno|সুপ্রভাত|Buenos días|Bonjour"),
        DiscoveryEntry("tools1", "Word Builder", "Find hidden roots", R.drawable.explore_o1, "un · help · ful|un- means “not”. Help is the root. Add -ful to form helpful, then un- to reverse its meaning."),
        DiscoveryEntry("tools2", "Phrases & Idioms", "Daily expressions", R.drawable.explore_o2, "Cross that bridge when we come to it|Deal with a problem when it actually arises.|“What if the pass is closed?” “We’ll cross that bridge when we come to it.”"),
        DiscoveryEntry("tools3", "Flashcards", "Practise & review", R.drawable.explore_o3, "Recall the words from the trail."),
        DiscoveryEntry("tools4", "Reading Library", "Browse stories", R.drawable.explore_o4, "Choose a story to read."),
        DiscoveryEntry("tools5", "Writing Studio", "Keep a journal", R.drawable.explore_o5, "Imagine the other side of the bridge. What is the first thing you hear?"),
        DiscoveryEntry("tools6", "Word trails", "Learn in context", R.drawable.explore_o6, "Pick a path through the valley."),
        DiscoveryEntry("tools7", "Study plan", "Pick a daily goal", R.drawable.explore_o7, "Choose the number of words you want to practise each day."),
        DiscoveryEntry("tools8", "History", "Revisit discoveries", R.drawable.explore_o8, "Your recent visits appear here.")
    )
    val stories = listOf(
        DiscoveryEntry("stories0", "Hearth Tales", "Village folklore", R.drawable.explore_s0, "Each autumn, a chimney in the empty house began to smoke. One year Mara knocked. A sleepy voice inside called, “Leave the cold at the door.”\n\nShe hung her coat on a peg. When she left, the first snow of winter was still melting in its pockets."),
        DiscoveryEntry("stories1", "Market Square", "Words of trade", R.drawable.explore_s1, "The old spice merchant sold everything by weight, even secrets. Tavi placed a whisper on the scale. The brass pan sank to the counter.\n\n“Keep that one,” the merchant said, pushing it back. “It would cost you a friend.”"),
        DiscoveryEntry("stories2", "Tower Lore", "Old magic", R.drawable.explore_s2, "The librarian kept a ladder for reaching books that had yet to be written. Once, a child pulled down a slim blue volume. Every page was blank except the last.\n\nIt read, “Thank you for giving me a beginning.”"),
        DiscoveryEntry("stories3", "The White Hart", "Forest legends", R.drawable.explore_s3, "A white deer walked ahead of us until the path returned. Where its hooves had touched the moss, small yellow flowers opened. Years later I followed their descendants home."),
        DiscoveryEntry("stories4", "Salt & Sail", "Coastal stories", R.drawable.explore_s4, "The lighthouse keeper lit two lamps. The first was tall enough to guide ships home. The second stood in a little window at mouse height, for the captain of a walnut shell."),
        DiscoveryEntry("stories5", "Winter Pass", "Mountain tales", R.drawable.explore_s5, "The snow muffled even the chapel bell. We found the village by the smell of bread, and the baker by the line of boots drying outside her door."),
        DiscoveryEntry("stories6", "The Last Gate", "Forgotten ruins", R.drawable.explore_s6, "Nothing remained of the city but an arch in a meadow. Passing under it, I heard a hundred shutters open and someone sweep the street."),
        DiscoveryEntry("stories7", "Hidden Waters", "Cave mysteries", R.drawable.explore_s7, "We put out our lanterns. The cave made a sky of its own, a thousand glowworms bright enough to read the map by."),
        DiscoveryEntry("stories8", "Lantern Lane", "Evening tales", R.drawable.explore_s8, "When the last lantern drifted past, the ferryman saw his own handwriting on its side. A wish from a boy he had forgotten he was. He untied the boat.")
    )
    val curios = listOf(
        DiscoveryEntry("curios0", "The Mirror Book", "Literature", R.drawable.explore_c0, "What fits inside one word? In Through the Looking-Glass, Alice uses a mirror to read a poem. Later she learns that “slithy” folds together “lithe” and “slimy”.\n\nTry it in Bengali. Sukumar Ray brings হাঁস and সজারু together to make হাঁসজারু.", "https://www.gutenberg.org/files/12/12-h/12-h.htm"),
        DiscoveryEntry("curios1", "A World in Cork", "Natural history", R.drawable.explore_c1, "Under his microscope, Robert Hooke saw that a thin slice of cork looked like a honeycomb. In Micrographia he described the tiny compartments as cells. One word can name a small room and a unit of life.", "https://www.gutenberg.org/cache/epub/15491/pg15491-images.html"),
        DiscoveryEntry("curios2", "The Paper Sky", "Astronomy", R.drawable.explore_c2, "In 1540 Petrus Apianus used rotating paper parts called volvelles to illustrate the heavens. His book let readers move a model of the sky with a fingertip. It followed the old Earth-centred view.", "https://wwws.loc.gov/exhibits/exploring-the-early-americas/interactives/heavens-and-earth/heavens/artifact11-heaven.html"),
        DiscoveryEntry("curios3", "A Floral Letter", "Botany", R.drawable.explore_c3, "In Kate Greenaway’s Language of Flowers, rosemary stands for remembrance and a pansy for thoughts. Imagine sending both to a friend you haven’t seen in years.", "https://www.gutenberg.org/files/31591/31591-h/31591-h.htm"),
        DiscoveryEntry("curios4", "The Hidden City", "Book arts", R.drawable.explore_c4, "A book from 1815 at Yale hides a painted city on the edges of its pages. Fan the pages a little and the buildings appear. Close it and the gilding hides them again.", "https://onlineexhibits.library.yale.edu/s/materialfragility/page/movableartifacts"),
        DiscoveryEntry("curios5", "The Cunning Fox", "Manuscripts", R.drawable.explore_c5, "In the margins of a Book of Hours, a fox preaches to a flock of birds. Later he runs off with one of his listeners. The illustrations in the margins tell a story all their own.", "https://www.bl.uk/stories/blogs/posts/ludicrous-figures-in-the-margin")
    )
    val words = listOf(
        DiscoveryEntry("words0", "Wayfarer", "noun", R.drawable.explore_o0, "A person who travels on foot."),
        DiscoveryEntry("words1", "Verdant", "adjective", R.drawable.explore_o1, "Green with grass or other growing plants."),
        DiscoveryEntry("words2", "Missive", "noun", R.drawable.explore_o2, "A written message, especially a letter."),
        DiscoveryEntry("words3", "Folio", "noun", R.drawable.explore_o3, "A single leaf of a manuscript, with two sides."),
        DiscoveryEntry("words4", "Lore", "noun", R.drawable.explore_o4, "Knowledge or stories passed down within a community."),
        DiscoveryEntry("words5", "Quill", "noun", R.drawable.explore_o5, "A writing pen made from a large feather."),
        DiscoveryEntry("words6", "Glimpse", "noun", R.drawable.explore_o6, "A brief or partial view."),
        DiscoveryEntry("words7", "Solstice", "noun", R.drawable.explore_o7, "Either of the two times each year when daylight is longest or shortest."),
        DiscoveryEntry("words8", "Twilight", "noun", R.drawable.explore_o8, "The soft light just before sunrise or after sunset.")
    )
    val trails = listOf(
        DiscoveryEntry("trails0", "Beyond the Old Bridge", "5 words · 1 short tale", R.drawable.explore_bridge, "A wayfarer crossed the verdant valley carrying a sealed missive. Beneath the old bridge she caught a glimpse of the city in the water. In the reflection, it was already twilight.\n\nShe opened the letter. “I’ll meet you on the other side of the day.”"),
        DiscoveryEntry("trails1", "Where the forest sings", "3 words · 1 short tale", R.drawable.explore_s3, "Village lore said that a child who lost a song could find it in the verdant woods. Nell went looking for the lullaby her father used to whistle.\n\nAt the edge of a clearing she caught a glimpse of a wren. It sang the first three notes, then waited. To her surprise, she knew the rest."),
        DiscoveryEntry("trails2", "A light on the coast", "3 words · 1 short tale", R.drawable.explore_s4, "At twilight, the lighthouse keeper caught a glimpse of a tiny sail among the rocks. A paper boat had come in on the tide.\n\nInside was a missive in his daughter’s careful hand. “Your light reaches my window now.” Across the bay, a little lamp blinked twice.")
    )
    val readings = listOf(
        DiscoveryEntry("readings0", "A Pocket of Winter", "Hearth Tales", R.drawable.explore_s0, "Each autumn, a chimney in the empty house began to smoke. One year Mara knocked. A sleepy voice inside called, “Leave the cold at the door.”\n\nShe hung her coat on a peg. When she left, the first snow of winter was still melting in its pockets."),
        DiscoveryEntry("readings1", "The Weight of a Secret", "Market Square", R.drawable.explore_s1, "The old spice merchant sold everything by weight, even secrets. Tavi placed a whisper on the scale. The brass pan sank to the counter.\n\n“Keep that one,” the merchant said, pushing it back. “It would cost you a friend.”"),
        DiscoveryEntry("readings2", "The Unwritten Book", "Tower Lore", R.drawable.explore_s2, "The librarian kept a ladder for reaching books that had yet to be written. Once, a child pulled down a slim blue volume. Every page was blank except the last.\n\nIt read, “Thank you for giving me a beginning.”"),
        DiscoveryEntry("readings3", "The Path of Flowers", "The White Hart", R.drawable.explore_s3, "A white deer walked ahead of us until the path returned. Where its hooves had touched the moss, small yellow flowers opened. Years later I followed their descendants home."),
        DiscoveryEntry("readings4", "Two Lamps", "Salt & Sail", R.drawable.explore_s4, "The lighthouse keeper lit two lamps. The first was tall enough to guide ships home. The second stood in a little window at mouse height, for the captain of a walnut shell."),
        DiscoveryEntry("readings5", "Finding the Village", "Winter Pass", R.drawable.explore_s5, "The snow muffled even the chapel bell. We found the village by the smell of bread, and the baker by the line of boots drying outside her door."),
        DiscoveryEntry("readings6", "The Empty Arch", "The Last Gate", R.drawable.explore_s6, "Nothing remained of the city but an arch in a meadow. Passing under it, I heard a hundred shutters open and someone sweep the street."),
        DiscoveryEntry("readings7", "A Sky Below", "Hidden Waters", R.drawable.explore_s7, "We put out our lanterns. The cave made a sky of its own, a thousand glowworms bright enough to read the map by."),
        DiscoveryEntry("readings8", "The Ferryman’s Wish", "Lantern Lane", R.drawable.explore_s8, "When the last lantern drifted past, the ferryman saw his own handwriting on its side. A wish from a boy he had forgotten he was. He untied the boat.")
    )
    val companion = listOf(
        DiscoveryEntry("companion0", "The Orchard Bell", "Hearth Tales", R.drawable.explore_s0, "At harvest, we tied a bell to the last apple. All winter it hung silent.\n\nOne April morning we heard it ring. Under the tree, a small boy was planting the seeds he had kept in his pocket through the long frost."),
        DiscoveryEntry("companion1", "A Measure of Rain", "Market Square", R.drawable.explore_s1, "For three copper coins the umbrella maker sold me a pocket of rain. “For a dry day,” she said.\n\nI carried it across the desert. When I finally opened it, I heard the roof of my childhood home."),
        DiscoveryEntry("companion2", "The Spare Moon", "Tower Lore", R.drawable.explore_s2, "The apprentice found a small moon in the bottom drawer. He held it up to the window.\n\nA hundred windows opened in the sleeping town. Somewhere in the tower, his master sighed and turned the calendar back a day."),
        DiscoveryEntry("companion3", "A Borrowed Coat", "The White Hart", R.drawable.explore_s3, "A fox left a red coat on the stump each spring. One cold morning I tried it on.\n\nFor the first time I could hear the roots speaking beneath the path. Each was asking the next to pass a little water down."),
        DiscoveryEntry("companion4", "The Smallest Harbour", "Salt & Sail", R.drawable.explore_s4, "The sailor brought a shell to his mother. She set it beside her bed and listened every night.\n\nOne evening the sea fell silent. She went downstairs and put a second plate on the table. A key turned in the lock."),
        DiscoveryEntry("companion5", "Bread for the Pass", "Winter Pass", R.drawable.explore_s5, "The baker made a little mountain out of dough for every traveller. She marked the safe path in poppy seeds.\n\nAt the summit we broke ours in two. A stranger coming the other way showed us his half of the road."),
        DiscoveryEntry("companion6", "The Door in the Grass", "The Last Gate", R.drawable.explore_s6, "There was a brass handle in the grass. I lifted it and found a staircase full of afternoon light.\n\nDownstairs an old woman was folding the summer into blankets. She gave me one for the road."),
        DiscoveryEntry("companion7", "A Cup of Stars", "Hidden Waters", R.drawable.explore_s7, "We caught the cave water in a tin cup. Each drop rang a different note.\n\nMy sister played our mother’s song on the rim. Far below, another cup finished the tune."),
        DiscoveryEntry("companion8", "A Window Left Alight", "Lantern Lane", R.drawable.explore_s8, "Every night the lamplighter left one window dark. It belonged to the woman who drew maps of the stars.\n\nOne evening she invited him up. From her window his lamps made a second constellation on the river.")
    )
    val expressions = listOf(
        DiscoveryEntry("expressions0", "Cross that bridge when we come to it", "Journey", R.drawable.explore_bridge, "Deal with a problem only when it arises.|“What if the pass is closed?” “We’ll cross that bridge when we come to it.”"),
        DiscoveryEntry("expressions1", "Turn over a new leaf", "Everyday", R.drawable.explore_journal, "Make a fresh start.|In spring, the old thief turned over a new leaf and opened a bakery."),
        DiscoveryEntry("expressions2", "A breath of fresh air", "Nature", R.drawable.explore_s3, "A welcome change.|Her simple songs were a breath of fresh air at court."),
        DiscoveryEntry("expressions3", "Once in a blue moon", "Nature", R.drawable.explore_s2, "Very rarely.|A ship calls at our island once in a blue moon."),
        DiscoveryEntry("expressions4", "Break the ice", "Everyday", R.drawable.explore_market, "Help strangers feel at ease.|The innkeeper told a story to break the ice."),
        DiscoveryEntry("expressions5", "Off the beaten track", "Journey", R.drawable.explore_valley, "Far from the usual route.|We found a quiet orchard off the beaten track.")
    )
    val roots = listOf(
        DiscoveryEntry("roots0", "unhelpful", "Root · help", R.drawable.explore_o1, "Giving no useful help."),
        DiscoveryEntry("roots1", "reusable", "Root · use", R.drawable.explore_o1, "Able to be used again."),
        DiscoveryEntry("roots2", "unkindness", "Root · kind", R.drawable.explore_o1, "A lack of kindness."),
        DiscoveryEntry("roots3", "careless", "Root · care", R.drawable.explore_o1, "Giving too little attention."),
        DiscoveryEntry("roots4", "hopeful", "Root · hope", R.drawable.explore_o1, "Feeling that something good may happen.")
    )
    val locales = listOf(
        DiscoveryEntry("locales0", "English", "English", R.drawable.explore_market, "Good morning"),
        DiscoveryEntry("locales1", "Italian", "Italiano", R.drawable.explore_market, "Buongiorno"),
        DiscoveryEntry("locales2", "Bengali", "বাংলা", R.drawable.explore_market, "সুপ্রভাত"),
        DiscoveryEntry("locales3", "Spanish", "Español", R.drawable.explore_market, "Buenos días"),
        DiscoveryEntry("locales4", "French", "Français", R.drawable.explore_market, "Bonjour")
    )
    val editions = listOf(
        DiscoveryEntry("editions0", "The Lantern Atlas", "3 illustrated tales", R.drawable.explore_lanterns, "Follow three lamps from a village window to the far side of the sea."),
        DiscoveryEntry("editions1", "Letters from the Valley", "3 writing prompts", R.drawable.explore_journal, "Write three letters from the road, with a painted view to begin each one."),
        DiscoveryEntry("editions2", "The Traveller’s Pocketbook", "3 language lessons", R.drawable.explore_market, "Buy a train ticket, find your platform and change trains in Italian, Spanish and French.")
    )
    val bonus = listOf(
        DiscoveryEntry("bonus0", "The Wick", "The Lantern Atlas", R.drawable.explore_lanterns, "An old man came into the shop with a lantern that would not light. The girl behind the counter trimmed the wick, struck a match and watched the flame lean sharply west.\n\n“It’s not broken,” she said. “It’s homesick.”"),
        DiscoveryEntry("bonus1", "The Crossing", "The Lantern Atlas", R.drawable.explore_s8, "He took the lantern on the ferry. Halfway across, the wind caught his hat. A dozen small lights rose from the water to show him where it fell.\n\nThe boatman tipped his cap to each of them by name."),
        DiscoveryEntry("bonus2", "One Last Window", "The Lantern Atlas", R.drawable.explore_s4, "At the harbour he found his old house. A child had left a space between two flowerpots on the sill.\n\nHe set the lantern there. For the first time in fifty years the flame stood straight.")
    )
    val featured = DiscoveryEntry("featured", "The Star Keeper", "Short story · Fantasy", R.drawable.explore_keeper, "At dusk, the youngest apprentice climbed the narrow stairs to wind the stars. Every night, one brass turn for each point of light.\n\nA small star above the orchard had stopped moving. She fetched the ladder, a pair of gloves and her smallest key. Only when she put her ear to the glass did she hear it singing.\n\nFar below, a child was learning the same tune on a flute. The star was waiting for him to catch up.\n\nShe put away the key. For the first time in three hundred years, the sky ran a little late.")
    val shop = DiscoveryEntry("shop", "The Lantern Shop", "Illustrated editions", R.drawable.explore_lanterns, "Browse illustrated editions.")
    val trailWords = listOf(
        listOf(0, 1, 2, 6, 8),
        listOf(1, 4, 6),
        listOf(2, 6, 8)
    )
    val examples = listOf(
        listOf("A wayfarer stopped at the inn to ask the way to the sea.", "traveller · wanderer", "way + fare + -er"),
        listOf("The hillside turned verdant after a week of rain.", "green · lush", "verdant hills"),
        listOf("She tucked the missive beneath the garden gate.", "letter · message", "send a missive"),
        listOf("The missing folio was tucked inside the back cover.", "leaf · sheet", "a manuscript folio"),
        listOf("Local lore tells of a bell beneath the lake.", "tradition · folklore", "village lore"),
        listOf("He dipped his quill into a pot of violet ink.", "feather · pen", "a goose quill"),
        listOf("I caught a glimpse of a deer between the trees.", "peek · glance", "catch a glimpse"),
        listOf("We watched the sun rise on the summer solstice.", "midsummer · midwinter", "winter solstice"),
        listOf("The first lanterns flickered in the twilight.", "dusk · half-light", "at twilight")
    )
    val languages = listOf(
        listOf("English", "English", "en-GB", "Good morning", "Thank you", "Where is the market?", "A cup of tea, please.", "See you tomorrow."),
        listOf("Italian", "Italiano", "it-IT", "Buongiorno", "Grazie", "Dov’è il mercato?", "Una tazza di tè, per favore.", "A domani."),
        listOf("Bengali", "বাংলা", "bn-BD", "সুপ্রভাত", "ধন্যবাদ", "বাজার কোথায়?", "এক কাপ চা দেবেন, দয়া করে।", "কাল দেখা হবে।"),
        listOf("Spanish", "Español", "es-ES", "Buenos días", "Gracias", "¿Dónde está el mercado?", "Una taza de té, por favor.", "Hasta mañana."),
        listOf("French", "Français", "fr-FR", "Bonjour", "Merci", "Où est le marché ?", "Une tasse de thé, s’il vous plaît.", "À demain.")
    )
    val builds = listOf(
        listOf("unhelpful", "un-", "help", "-ful", "not", "give assistance", "providing", "Giving no useful help.", "helpful", "helper", "helpless"),
        listOf("reusable", "re-", "use", "-able", "again", "put to work", "capable of being", "Able to be used again.", "reuse", "usable", "user"),
        listOf("unkindness", "un-", "kind", "-ness", "not", "caring", "a state or quality", "A lack of kindness.", "kindly", "kindness", "unkind"),
        listOf("careless", "", "care", "-less", "", "attention", "without", "Giving too little attention.", "careful", "caring", "carefully"),
        listOf("hopeful", "", "hope", "-ful", "", "a wish or expectation", "full of", "Feeling that something good may happen.", "hopeless", "hopefully", "hopefulness")
    )
    val prompts = listOf(
        "Imagine the other side of the bridge. What is the first thing you hear?",
        "Write home about a stranger who helped you in the valley.",
        "Describe the last light you see before the village goes to sleep.",
        "A letter arrives from your future self. What does it ask you to remember?"
    )
    // Keys are also used for saved discoveries. New shelves can be added without renumbering old ones.
    val walks = listOf(
        DiscoveryEntry("walk-bridge", "Beyond the Old Bridge", "The river road", R.drawable.explore_bridge,
            "A letter promises a meeting on the other side of the day. Which road would you take?"),
        DiscoveryEntry("walk-forest", "Where the forest sings", "The woodland path", R.drawable.explore_s3,
            "A wren knows three notes of a missing song. Follow it into the woods or listen from the orchard."),
        DiscoveryEntry("walk-coast", "A light on the coast", "The coastal path", R.drawable.explore_s4,
            "Two lamps blink across the bay. Walk out with the tide or climb to the keeper’s window.")
    )
    val detours = listOf(
        DiscoveryEntry("ferry", "Take the last ferry", "The river road", R.drawable.explore_s8,
            "The ferryman held out his cap. Inside lay three buttons, a hazelnut and a blue glass bead.\n\n“Anything you can spare,” he said.\n\nShe tore yesterday’s date from the top of her letter. He folded it into a ticket. Across the river the clock struck six, for the second time that evening."),
        DiscoveryEntry("arch", "Pass through the arch", "The river road", R.drawable.explore_s6,
            "There was no wall, just an arch and a brass knocker. She knocked. On the far side of the valley a dog began to bark.\n\nA woman with her mother’s laugh opened the air like a door. “You got my letter,” she said. “Come in before the light changes.”"),
        DiscoveryEntry("orchard", "Wait in the orchard", "The woodland path", R.drawable.explore_s0,
            "Nell sat very still. The oldest apple tree gave a low creak. The gate answered a fifth higher. A loose tile on the washhouse clicked twice.\n\nShe had always thought her father made up the tune. Now she heard the whole yard singing it."),
        DiscoveryEntry("cave", "Follow the wren", "The woodland path", R.drawable.explore_s7,
            "The wren flew into a crack in the limestone. Nell put an ear to the cool rock. Water dripped in the dark. Each drop sounded a different note.\n\nOn the way home she stopped at every puddle, just in case."),
        DiscoveryEntry("tideline", "Walk the tideline", "The coastal path", R.drawable.explore_s4,
            "At low tide the keeper found a fleet of little paper boats drawn up beside a crab pot. Every sail bore the same word in a different hand.\n\n“Home,” he read aloud. His daughter had taught the whole class how to send a letter without a stamp."),
        DiscoveryEntry("stairs", "Climb the tower", "The coastal path", R.drawable.explore_s2,
            "On the hundredth stair he put down the oil can. Someone had pencilled a tiny ship on the wall. On the next stair the ship was further out to sea.\n\nHe ran all the way to the top to see if it had reached the other side.")
    )
    val phraseNames = listOf("Greeting", "Thanks", "Directions", "Ordering tea", "Farewell")
    val phrases = languages.flatMapIndexed { lang, row ->
        phraseNames.mapIndexed { n, use ->
            DiscoveryEntry("phrase-$lang-$n", row[n + 3], row[0] + " · " + use,
                R.drawable.explore_market, languages[0][n + 3])
        }
    }
    val decks = listOf(
        DiscoveryEntry("deck-road", "Words for the road", "Complete deck", R.drawable.explore_valley, "All the words on the road."),
        DiscoveryEntry("deck-saved", "Saved words", "Your bookmarks", R.drawable.explore_library, "Practise words you’ve kept."),
        DiscoveryEntry("deck-learning", "Still learning", "Review again", R.drawable.explore_workshop, "Words you marked for another try."),
        DiscoveryEntry("deck-due", "Due for review", "Spaced practice", R.drawable.explore_journal, "Cards ready for another look.")
    )
    val places = listOf(
        DiscoveryEntry("notebook", "Field notes", "Your writing", R.drawable.explore_journal, "Drafts, notes and writing prompts"),
        DiscoveryEntry("progress", "Trail progress", "Your journey", R.drawable.explore_valley, "Review, reading and language results"),
        DiscoveryEntry("owned", "My editions", "Lantern Shop", R.drawable.explore_lanterns, "Editions in your library"),
        DiscoveryEntry("sources", "Original sources", "From the archives", R.drawable.explore_library, "Books, manuscripts and collections behind the curiosities"),
        DiscoveryEntry("phrasebook", "Phrasebook", "At the market", R.drawable.explore_market, "Browse everyday phrases in five languages")
    )
    val sourceTitles = listOf("Through the Looking-Glass", "Micrographia", "Astronomicum Caesareum",
        "Language of Flowers", "Fore-edge painting", "Animals in the margins")
    val sourceLibraries = listOf("Project Gutenberg", "Project Gutenberg", "Library of Congress",
        "Project Gutenberg", "Yale University Library", "British Library")
    val reading = listOf(featured) + trails + detours + readings + companion + curios + bonus
    val entries = (tools + stories + words + expressions + roots + locales + editions + shop +
        reading + walks + phrases + decks + places).associateBy { it.id }
}
