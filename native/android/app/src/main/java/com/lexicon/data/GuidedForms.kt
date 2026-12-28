package com.lexicon.data

/** Only attested combinations appear in the guided picker. The editor accepts other spellings. */
internal data class Formation(val base: String, val meaning: String)

internal data class Form(
    val family: Formation,
    val prefix: String,
    val suffix: String,
    val type: String,
    val definition: String,
    val word: String = prefix + family.base + suffix,
) {
    val parts = listOf(prefix.takeIf { it.isNotEmpty() }?.plus("-") ?: "—", family.base,
        suffix.takeIf { it.isNotEmpty() }?.let { "-$it" } ?: "—")
}

internal val guidedForms = buildList {
    fun family(base: String, meaning: String, type: String, addForms: Formation.() -> Unit) {
        val family = Formation(base, meaning)
        add(Form(family, "", "", type, meaning.replaceFirstChar { it.uppercase() } + "."))
        family.addForms()
    }

    family("help", "give assistance", "verb") {
        add(Form(this, "un", "ful", "adjective", "Giving no useful help."))
        add(Form(this, "", "ful", "adjective", "Providing help."))
        add(Form(this, "", "er", "noun", "Someone who helps."))
        add(Form(this, "", "less", "adjective", "Unable to help oneself."))
    }
    family("care", "give attention", "verb") {
        add(Form(this, "", "ful", "adjective", "Taking care to avoid mistakes."))
        add(Form(this, "", "er", "noun", "Someone who cares for another.", "carer"))
        add(Form(this, "", "less", "adjective", "Not paying enough attention."))
    }
    family("hope", "expect something good", "verb") {
        add(Form(this, "", "ful", "adjective", "Feeling that something good may happen."))
        add(Form(this, "", "less", "adjective", "Without hope."))
    }
    family("use", "put to work", "verb") {
        add(Form(this, "re", "", "verb", "Use something again."))
        add(Form(this, "", "er", "noun", "Someone who uses something.", "user"))
        add(Form(this, "", "able", "adjective", "Suitable for use.", "usable"))
        add(Form(this, "re", "able", "adjective", "Able to be used again.", "reusable"))
    }
    family("kind", "caring towards others", "adjective") {
        add(Form(this, "un", "", "adjective", "Inconsiderate or hurtful."))
        add(Form(this, "", "ness", "noun", "The quality of being kind."))
        add(Form(this, "un", "ness", "noun", "A lack of kindness."))
        add(Form(this, "", "ly", "adverb", "In a gentle or caring manner."))
    }
    family("ephemeral", "lasting for a very short time", "adjective") {
        add(Form(this, "", "ly", "adverb", "For a brief time."))
        add(Form(this, "", "ity", "noun", "The quality of being short-lived."))
    }
    family("read", "understand written words", "verb") {
        add(Form(this, "", "er", "noun", "Someone who reads."))
        add(Form(this, "re", "", "verb", "Read something again."))
        add(Form(this, "", "able", "adjective", "Easy or enjoyable to read."))
        add(Form(this, "un", "able", "adjective", "Impossible or very difficult to read."))
    }
    family("light", "brightness that makes things visible", "noun") {
        add(Form(this, "", "less", "adjective", "Without light."))
        add(Form(this, "", "en", "verb", "Make or become brighter."))
    }
    family("quiet", "making little noise", "adjective") {
        add(Form(this, "", "ly", "adverb", "With little noise."))
        add(Form(this, "", "ness", "noun", "A state of calm or silence."))
    }
    family("wonder", "a feeling of amazement", "noun") {
        add(Form(this, "", "ful", "adjective", "Inspiring delight or admiration."))
        add(Form(this, "", "ment", "noun", "A feeling of astonishment."))
    }
}
