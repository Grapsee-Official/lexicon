package com.lexicon

import com.lexicon.ui.screens.RecallRecord
import com.lexicon.ui.screens.reviewBatch
import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewBatchTest {
    @Test fun unseenWordsThenEarliestDue() {
        val ids = listOf("a", "b", "c", "d")
        assertEquals(listOf("a", "b"), reviewBatch(ids, emptyMap(), 2))
        val records = mapOf("a" to RecallRecord(1, 1, 3, 300, 0),
            "b" to RecallRecord(1, 0, 0, 10, 0))
        assertEquals(listOf("c", "d"), reviewBatch(ids, records, 2))
        assertEquals(listOf("c", "d", "b", "a"), reviewBatch(ids, records, 4))
    }
}
