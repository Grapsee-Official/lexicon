package com.lexicon.data

import org.junit.Assert.*
import org.junit.Test

class SubjectIndexTest {
    @Test fun eachSubjectHasSixDistinctOfflineEntries() {
        assertEquals(LexiconData.categories.map { it.id }.toSet(), SubjectIndex.ids.keys)
        val entries = SubjectIndex.ids.keys.flatMap { subject ->
            SubjectIndex.words(subject).also { assertEquals(6, it.size) }
        }
        assertEquals(60, entries.distinctBy { it.id }.size)
        entries.forEach { entry ->
            assertTrue(entry.definitions.first().isNotBlank() && entry.examples.first().isNotBlank())
            assertTrue(entry.phonetic.isNotBlank())
            assertTrue(LexiconData.searchWords(entry.word, 200).any { it.id == entry.id })
        }
    }
}
