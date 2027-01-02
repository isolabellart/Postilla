package com.darkwisp.app.repo

import com.darkwisp.app.nostr.Nip37
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class LocalDraftPolicyTest {
    private val draft = Nip37.Draft("draft", 1, "offline text", listOf(listOf("p", "peer")), 42, "b")
    @Test fun pendingEntrySurvivesSerializationForRestart() {
        val entry = LocalDraftRepository.Entry(draft, pending = true)
        assertEquals(entry, Json.decodeFromString<LocalDraftRepository.Entry>(Json.encodeToString(entry)))
    }
    @Test fun pendingEditAndDeletionWinAgainstRemoteEcho() {
        val remote = LocalDraftRepository.Entry(draft.copy(wrapperEventId = "a"), false, wrapperTime = 100)
        assertFalse(LocalDraftRepository.accepts(LocalDraftRepository.Entry(draft, true), remote))
        assertFalse(LocalDraftRepository.accepts(LocalDraftRepository.Entry(draft, false, deleted = true), remote))
        assertTrue(LocalDraftRepository.accepts(null, remote))
    }
    @Test fun confirmedRevisionsUseNip01TieBreakAndTime() {
        val old = LocalDraftRepository.Entry(draft, false, wrapperTime = 50)
        assertTrue(LocalDraftRepository.accepts(old, old.copy(draft = draft.copy(wrapperEventId = "a"))))
        assertFalse(LocalDraftRepository.accepts(old, old.copy(draft = draft.copy(wrapperEventId = "c"))))
        assertFalse(LocalDraftRepository.accepts(old, old.copy(wrapperTime = 49)))
    }
}
