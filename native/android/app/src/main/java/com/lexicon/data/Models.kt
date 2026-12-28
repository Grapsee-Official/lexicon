package com.lexicon.data

enum class PartOfSpeech {
    NOUN, VERB, ADJECTIVE, ADVERB, PRONOUN, PREPOSITION, CONJUNCTION, INTERJECTION, OTHER;

    fun label(): String = name.lowercase()
}

data class WordTranslation(
    val language: String,
    val code: String,
    val translated: String,
    val transliteration: String = "",
    val sense: String = "",
    val sourceLanguage: String = "",
) {
    val identity: String get() = listOf(code, sourceLanguage, translated, transliteration, sense).joinToString("\u001f")
}

data class WordEntry(
    val id: String,
    val word: String,
    val phonetic: String,
    val partOfSpeech: PartOfSpeech,
    val definitions: List<String>,
    val etymology: String,
    val synonyms: List<String>,
    val antonyms: List<String>,
    val examples: List<String>,
    val language: String,
    val illustration: String? = null,
    val originPeriod: String = "",
    val frequency: String = "",
    val level: String = "",
    val relatedWords: List<String> = emptyList(),
    val didYouKnow: String = "",
    val sourcePartOfSpeech: String? = null,
) {
    val partOfSpeechLabel: String get() = if (partOfSpeech == PartOfSpeech.OTHER) sourcePartOfSpeech?.ifBlank { null } ?: "Other" else partOfSpeech.label()
}

data class Category(
    val id: String,
    val title: String,
    val subtitle: String,
    val illustration: String,
)

data class ExploreTopic(
    val id: String,
    val title: String,
    val subtitle: String,
    val illustration: String,
)

data class Article(
    val id: String,
    val title: String,
    val excerpt: String,
    val readMinutes: Int,
    val thumbnail: String,
    val bookmarked: Boolean = false,
)

data class TrendingTag(
    val label: String,
    val wordId: String,
)

data class AlphabetSection(
    val letter: String,
    val entries: List<WordEntry>,
)

enum class NoteCategory(val label: String) {
    PERSONAL("Personal"),
    WORD_NOTE("Word Note"),
    STUDY("Study"),
    IDEA("Idea"),
}

/** An extracted reading-text attachment; the original file is never modified or retained. */
data class NoteAttachment(val id: String, val name: String, val text: String, val sourceDescription: String) {
    fun valid(): Boolean = id.matches(Regex("[A-Za-z0-9-]{1,100}")) &&
        name.isNotBlank() && name.length <= 240 && text.isNotBlank() && text.length <= 16384 &&
        sourceDescription.length <= 300 && '\u0000' !in text
}
data class NoteItem(
    val id: String,
    val category: NoteCategory,
    val title: String,
    val body: String,
    val dateLabel: String,
    val bookmarked: Boolean = false,
    val illustration: String? = null,
    val linkedWordIds: List<String> = emptyList(),
    val updatedAt: Long? = null,
    val attachments: List<NoteAttachment> = emptyList(),
)

/** Cross-platform note-only backup, independent of local database identifiers. */
data class PortableNoteRecord(
    val category: NoteCategory,
    val title: String,
    val body: String,
    val linkedWordIds: List<String> = emptyList(),
    val bookmarked: Boolean = false,
    val attachments: List<NoteAttachment> = emptyList(),
) {
    fun normalized() = copy(title = title.trim(), linkedWordIds = linkedWordIds.distinct().sorted())
    companion object {
        fun from(note: NoteItem) = PortableNoteRecord(note.category, note.title, note.body, note.linkedWordIds, note.bookmarked, note.attachments).normalized()
    }
}

data class StudyListItem(
    val id: String,
    val title: String,
    val totalWords: Int,
    val completedWords: Int,
    val thumbnail: String,
    val wordIds: List<String>,
) {
    val percentComplete: Int
        get() = if (totalWords <= 0) 0 else ((completedWords * 100f) / totalWords).toInt().coerceIn(0, 100)
}

enum class TemplateCategory(val label: String) {
    LEARNING("Learning"),
    WRITING("Writing"),
    EXAM("Exam"),
    DAILY_LIFE("Daily Life"),
}

data class VocabTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: TemplateCategory,
    val illustration: String,
    val starred: Boolean = true,
    val sampleWords: List<String> = emptyList(),
)

/** Portable vocabulary references. Order is significant in a study list. */
data class PortableStudyList(val title: String, val wordIds: List<String>)
data class PortableTemplate(
    val title: String, val subtitle: String, val category: TemplateCategory,
    val starred: Boolean, val sampleWords: List<String>,
)
data class PortableVocabulary(
    val savedWordIds: List<String>,
    val favoriteWordIds: List<String>,
    val studyLists: List<PortableStudyList>,
    val templates: List<PortableTemplate>,
) {
    fun isEmpty() = savedWordIds.isEmpty() && favoriteWordIds.isEmpty() && studyLists.isEmpty() && templates.isEmpty()
}

data class VocabularyRestoreResult(val saved: Int, val favorites: Int, val lists: Int, val templates: Int)

data class IdiomPhrase(
    val id: String,
    val phrase: String,
    val meaning: String,
    val example: String,
    val kind: String, // "Idiom" or "Phrase"
    val code: String = "en",
) {
    val language get() = if (code == "it") "Italian" else "English"

    fun matches(query: String): Boolean {
        val term = query.trim()
        return phrase.contains(term, true) || meaning.contains(term, true) || example.contains(term, true)
    }
}

data class MorphemeRoot(
    val root: String,
    val meaning: String,
    val origin: String,
    val derivatives: List<String>,
)

/**
 * Full navigation destinations covering all 10 UI concepts + Home & Settings.
 * Pages 3, 9, and 10 share a unified WordEntry architecture with progressive expansion!
 */
enum class ScreenRoute {
    HOME,                   // Original Cotswolds Scholarly Home
    DICTIONARY_HOME,        // Page 1: Dictionary Home (Solitude WOTD, Explore Words, Kipling quote, Random & Word Builder)
    WORD_OF_THE_DAY,        // Page 2: Dedicated Word of the Day screen
    WORD_DETAIL,            // Page 3: Full Word Profile (Serendipity + 4 metadata cards + Did You Know?)
    COLLECTIONS,            // Page 4: Collections Hub (Favorites, Bookmarks, My Notes, Study List)
    MY_NOTES,               // Page 5: My Notes (2x2 grid + search/filters + Quick Templates)
    STUDY_LISTS,            // Page 6: Study Lists (stats, Today's Study 6/10 ring, list progress)
    QUICK_TEMPLATES,        // Page 7: Quick Templates (2x2 illustrated templates + Create Your Own)
    SEARCH_DISCOVERY,       // Page 8: Search & Discovery (tabs, Recent Searches, 4 Search Filters)
    SEARCH_RESULTS,         // Page 9: Search Results / Dictionary Search inline card + matched entries
    EXPANDED_EXPLORATION,   // Page 10: Dictionary Lookup Hub + Expanded 36-Language Word Exploration
    CATEGORY_DIRECTORY,
    CATEGORY_DETAIL,
    EXPLORE,                // Curated gateway (replaces More as a primary destination)
    MORE,                   // Personal hub, accessible from the sidebar
}


enum class ChildKind { WORD_SECTION, WORD_PASSAGE, NOTE, NOTE_EDITOR, STUDY_LIST, PRACTICE, TEMPLATE, TEMPLATE_DRAFT, HISTORY, TRANSLATION_STUDIO, CONVERSATION, SETTINGS, ONBOARDING, READING_LIBRARY, WRITING_STUDIO, DRAFT_EDITOR, TRANSLATION, LANGUAGES, LANGUAGE, COLLECTION, IDIOM, IDIOM_PASSAGE, NEW_NOTE, NEW_STUDY_LIST, NEW_TEMPLATE, WORD_ACTIONS, ADD_TO_STUDY, EDIT_STUDY_LIST, EDIT_TEMPLATE, SOURCES, PROFILE, EXPLORE }
data class ChildPage(val kind: ChildKind, val key: String = "", val index: Int = 0, val sourceCode: String? = null, val inputTruncated: Boolean = false, val shareKind: String? = null, val targetCode: String? = null, val manuscriptId: String? = null, val manuscriptLeaf: Int? = null, val conversationSpeaker: Int? = null, val conversationCount: Int? = null, val attachmentId: String? = null)

fun WordEntry.sectionItems(section: String): List<String> = when (section) {
    "Meanings" -> definitions
    "Synonyms" -> synonyms
    "Antonyms" -> antonyms
    "Etymology" -> listOfNotNull(etymology.takeIf { it.isNotBlank() })
    "Usage Examples" -> examples
    "Related Words" -> relatedWords
    else -> emptyList()
}.filter { it.isNotBlank() }

fun TemplateCategory.noteCategory(): NoteCategory = when (this) {
    TemplateCategory.LEARNING, TemplateCategory.EXAM -> NoteCategory.STUDY
    TemplateCategory.WRITING -> NoteCategory.WORD_NOTE
    TemplateCategory.DAILY_LIFE -> NoteCategory.PERSONAL
}

/** Reading controls survive a drill-down; they are not temporary view-local state. */
data class BrowseState(
    val collectionQuery: String = "",
    val collectionShowAll: Boolean = false,
    val notesQuery: String = "",
    val notesCategory: String = "All",
    val notesShowAll: Boolean = false,
    val studyQuery: String = "",
    val studyFilter: String = "All lists",
    val studyShowAll: Boolean = false,
    val templateQuery: String = "",
    val templateFilter: String = "All",
    val templateShowAll: Boolean = false,
    val dictionaryDraft: String = "",
)

// Appending never changes the learned prefix or counts a duplicate twice.
fun StudyListItem.appendingWord(id: String): StudyListItem {
    if (id.isBlank() || id in wordIds) return this
    val next = wordIds + id
    return copy(wordIds = next, totalWords = next.size, completedWords = completedWords.coerceIn(0, wordIds.size))
}

/** Removing a learned word reduces the learned prefix by exactly one. */
fun StudyListItem.removingWord(id: String): StudyListItem {
    val first = wordIds.indexOf(id)
    if (first < 0) return this
    val learned = completedWords.coerceIn(0, wordIds.size)
    val remaining = wordIds.filterNot { it == id }
    val removedLearned = wordIds.take(learned).count { it == id }
    return copy(wordIds = remaining, totalWords = remaining.size,
        completedWords = (learned - removedLearned).coerceIn(0, remaining.size))
}


/** Translation Studio resolves actual dictionary entries; it never guesses a sentence translation. */
data class StudioLanguage(val code: String, val name: String)
data class StudioPair(val source: String, val target: String) {
    val encoded: String get() = "$source|$target"
    companion object {
        fun decode(value: String): StudioPair? {
            val pieces = value.split('|')
            return if (pieces.size == 2 && pieces.all { it.matches(Regex("[a-z]{2,8}(-[a-z0-9]{2,8})*")) } &&
                pieces[0] != pieces[1]) StudioPair(pieces[0], pieces[1]) else null
        }
    }
}
data class StudioMatch(val entry: WordEntry, val translation: WordTranslation)
data class StudioLookup(val sources: List<String>, val matches: List<StudioMatch>)

fun studioLanguageName(value: String): String = value.substringBefore(" (").trim()

fun studioLanguageCode(value: String, languages: List<StudioLanguage>): String? {
    val name = studioLanguageName(value)
    return languages.firstOrNull { it.name.equals(name, true) || it.code.equals(name, true) }?.code
}

/** Preserve ambiguous source languages and senses. Never silently choose a homonym. */
fun studioLookup(entries: List<WordEntry>, source: String, target: String, languages: List<StudioLanguage>,
                 translations: (WordEntry) -> List<WordTranslation>): StudioLookup {
    val selected = entries.filter { source.isEmpty() || studioLanguageCode(it.language, languages) == source }
    val sources = selected.map { studioLanguageName(it.language) }.distinct().sorted()
    val matches = selected.flatMap { entry ->
        val sourceCode = studioLanguageCode(entry.language, languages)
        translations(entry).filter { match ->
            match.translated.isNotBlank() && match.code != sourceCode &&
                (target.isEmpty() || match.code == target)
            // ETL's legacy sourceLanguage field records the original TARGET variant
            // (e.g. nb/nn/cmn), not the source entry language. Do not filter it.
        }.map { StudioMatch(entry, it) }
    }.distinctBy { it.entry.id to it.translation.identity }
    return StudioLookup(sources, matches)
}

fun rememberStudioPair(recent: List<StudioPair>, pair: StudioPair): List<StudioPair> =
    (listOf(pair) + recent.filterNot { it == pair }).take(6)


/** Save both languages, the actual spelling, and recorded metadata; never infer register. */
fun bilingualNoteBody(entry: WordEntry, translation: WordTranslation): String =
    buildList {
        add(studioLanguageName(entry.language) + ": " + entry.word)
        add(translation.language + ": " + translation.translated)
        if (translation.transliteration.isNotBlank()) add("Transliteration: " + translation.transliteration)
        if (translation.sense.isNotBlank()) add("Recorded sense: " + translation.sense)
    }.joinToString("\n")

fun translationAlternatives(current: WordTranslation, records: List<WordTranslation>): List<WordTranslation> =
    records.filter { it.code == current.code && it.identity != current.identity && it.translated.isNotBlank() }
        .distinctBy { it.identity }


data class TranslationSenseGroup(val sense: String, val records: List<WordTranslation>)

/** An absent sense stays absent. Do not assign a source gloss to a different equivalent. */
fun translationSenseGroups(current: WordTranslation, records: List<WordTranslation>): List<TranslationSenseGroup> =
    (listOf(current) + translationAlternatives(current, records))
        .filter { it.translated.isNotBlank() }
        .groupBy { it.sense.trim() }
        .map { (sense, rows) -> TranslationSenseGroup(sense, rows) }

fun translationMatchesQuery(record: WordTranslation, query: String): Boolean {
    val needle = query.trim()
    return needle.isEmpty() || listOf(record.translated, record.transliteration, record.sense, record.sourceLanguage)
        .any { it.contains(needle, ignoreCase = true) }
}


data class ConversationTurn(
    val speaker: Int, val sourceLanguage: String, val original: String,
    val targetLanguage: String, val translated: String, val sense: String,
    val wordId: String, val translationId: String,
    val machineTranslated: Boolean = false,
)
data class ConversationSession(
    val first: String = "en", val second: String = "fr", val speaker: Int = 0,
    val draft: String = "", val autoAdvance: Boolean = true, val autoLookup: Boolean = false,
    val turns: List<ConversationTurn> = emptyList(),
) {
    val source: String get() = if (speaker == 0) first else second
    val target: String get() = if (speaker == 0) second else first
}
const val CONVERSATION_TURN_LIMIT = 100

fun acceptConversationTurn(session: ConversationSession, candidate: StudioMatch,
                           languages: List<StudioLanguage>): ConversationSession? {
    if (session.first == session.second || session.speaker !in 0..1 || session.draft.isBlank() ||
        session.turns.size >= CONVERSATION_TURN_LIMIT || candidate.translation.translated.isBlank() ||
        studioLanguageCode(candidate.entry.language, languages) != session.source ||
        candidate.translation.code != session.target) return null
    val turn = ConversationTurn(session.speaker, studioLanguageName(candidate.entry.language),
        session.draft.trim(), candidate.translation.language, candidate.translation.translated,
        candidate.translation.sense, candidate.entry.id, candidate.translation.identity)
    return session.copy(draft = "", turns = session.turns + turn,
        speaker = if (session.autoAdvance) 1 - session.speaker else session.speaker)
}

/** Append an explicitly reviewed machine translation only to the original conversation turn. */
fun acceptDeviceConversationTurn(session: ConversationSession, source: String, target: String,
    original: String, translated: String, speaker: Int, count: Int, languages: List<StudioLanguage>): ConversationSession? {
    if (session.speaker != speaker || session.turns.size != count || count >= CONVERSATION_TURN_LIMIT ||
        session.source != source || session.target != target || source == target ||
        session.draft.trim() != original || original.isBlank() || original.length > 4096 ||
        translated.isBlank() || translated.length > 16384) return null
    val from = languages.firstOrNull { it.code == source }?.name ?: return null
    val to = languages.firstOrNull { it.code == target }?.name ?: return null
    val turn = ConversationTurn(speaker,from,original,to,translated,"","","",machineTranslated = true)
    return session.copy(draft = "",turns = session.turns + turn,speaker = if (session.autoAdvance) 1-speaker else speaker)
}

fun conversationNote(turns: List<ConversationTurn>): String = turns.joinToString("\n\n") {
    val header = "Correspondent " + (it.speaker + 1)
    listOf(header, it.sourceLanguage + ": " + it.original, it.targetLanguage + ": " + it.translated,
        if (it.sense.isBlank()) "" else "Recorded sense: " + it.sense,
        if (it.machineTranslated) "Machine translation · review before use" else "").filter { line -> line.isNotBlank() }.joinToString("\n")
}


data class ScanLine(val text: String, val confidence: Float?)
data class ScanDraft(val id: String, val source: String, val lines: List<ScanLine>, val truncated: Boolean) {
    val text: String get() = lines.joinToString("\n") { it.text }
}
const val SCAN_TEXT_LIMIT = 8192
const val SCAN_LINE_LIMIT = 150

fun prepareScanDraft(id: String, source: String, lines: List<ScanLine>): ScanDraft {
    var remaining = SCAN_TEXT_LIMIT
    var truncated = false
    val output = mutableListOf<ScanLine>()
    for (line in lines) {
        if (line.text.isBlank()) continue
        val budget = remaining - if (output.isEmpty()) 0 else 1
        if (output.size >= SCAN_LINE_LIMIT || budget <= 0) { truncated = true; break }
        var cut = line.text.take(budget)
        if (cut.isNotEmpty() && cut.last().isHighSurrogate()) cut = cut.dropLast(1)
        if (cut.length < line.text.length) truncated = true
        if (cut.isEmpty()) break
        output.add(ScanLine(cut, line.confidence?.takeIf { it.isFinite() && it in 0f..1f }))
        remaining = budget - cut.length
        if (truncated) break
    }
    return ScanDraft(id, source, output, truncated)
}


/** Do not split a surrogate pair when applying the OCR editor's UTF-16 budget. */
fun boundedScanText(text: String): String {
    val cut = text.take(SCAN_TEXT_LIMIT)
    return if (cut.lastOrNull()?.isHighSurrogate() == true) cut.dropLast(1) else cut
}

fun scanReviewLabel(confidence: Float?): String = when {
    confidence == null -> "Confidence unavailable"
    confidence < 0.65f -> "Review suggested"
    else -> "Recognized line"
}


const val MANUSCRIPT_BYTE_LIMIT = 262144
/** Reading sections preserve every paragraph and whitespace; they are not physical page counts. */
fun manuscriptSections(input: String): List<String> {
    if (input.isBlank()) return emptyList()
    val result = mutableListOf<String>()
    var start = 0
    while (start < input.length) {
        var end = minOf(start + 1800, input.length)
        if (end < input.length) {
            if (input[end - 1].isHighSurrogate()) end--
            val paragraph = input.lastIndexOf('\n', end - 1)
            if (paragraph >= start + 900) end = paragraph + 1
            else {
                val space = input.lastIndexOf(' ', end - 1)
                if (space >= start + 900) end = space + 1
            }
        }
        result.add(input.substring(start, end))
        start = end
    }
    return result
}

data class TranslationManuscript(
    val id: String, val name: String, val byteCount: Int, val sections: List<String>,
    val source: String = "", val target: String = "", val position: Int = 0,
    val bookmarks: Set<Int> = emptySet(), val notes: Map<Int, String> = emptyMap(),
    val translatedSections: Map<Int, String> = emptyMap(), val largeType: Boolean = false,
    val spacious: Boolean = true, val displayMode: String = "Original",
    val sourceDescription: String = "",
    val machineTranslatedLeaves: Set<Int> = emptySet(),
) {
    val text: String get() = sections.joinToString("")
}
