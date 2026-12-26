package com.darkwisp.app.viewmodel

import com.darkwisp.app.repo.InterfacePreferences.TranslationEngine
import com.darkwisp.app.repo.TranslationState
import com.darkwisp.app.repo.TranslationStatus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class DraftTranslationTest {
    private val draft = DraftSource("author", "Cielo", privateReply = false)
    private val result = TranslationState(TranslationStatus.DONE, "Sky")

    @Test fun cloudIsExplicitAndPrivateDraftsNeverLeave() = runBlocking {
        val translator = DraftTranslation(this, 0)
        val cloud = draft.copy(engine = TranslationEngine.DEEPL)
        translator.update(cloud, false) { error("No consent") }
        yield()
        translator.update(cloud.copy(privateReply = true), true) { error("Private") }
        yield()
        translator.update(draft.copy(text = "bunker:example"), true) { error("Sensitive") }
        yield()
        assertNull(translator.preview.value)
    }

    @Test fun choiceIsBoundToTextLanguageAndAuthor() = runBlocking {
        val translator = DraftTranslation(this, 0)
        translator.update(draft, false) { result }
        yield()
        assertEquals("Cielo", translator.publicationText(draft))
        translator.selectTranslation(true)
        assertEquals("Sky", translator.publicationText(draft))
        assertNull(translator.publicationText(draft.copy(text = "Mare")))
        assertNull(translator.publicationText(draft.copy(target = "de")))
        assertNull(translator.publicationText(draft.copy(author = "other")))
        translator.edit("The sky")
        assertEquals("Cielo", translator.publicationText(draft))
        translator.selectTranslation(true)
        assertEquals("The sky", translator.publicationText(draft))
        translator.stop()
        assertNull(translator.preview.value)
    }

    @Test fun lateResultCannotReplaceNewerText() = runBlocking {
        val translator = DraftTranslation(this, 0)
        translator.update(draft, false) {
            translator.update(draft.copy(text = "Mare"), false) { TranslationState(TranslationStatus.DONE, "Sea") }
            result
        }
        yield()
        yield()
        assertEquals("Sea", translator.preview.value?.text)
    }
}
