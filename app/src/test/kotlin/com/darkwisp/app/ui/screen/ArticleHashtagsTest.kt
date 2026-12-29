package com.darkwisp.app.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Test

class ArticleHashtagsTest {
    private fun tags(text: String) = articleHashtagTokens.findAll(text).mapNotNull { it.groups[1]?.value }.toList()
    @Test fun unicodeAndPunctuation() {
        assertEquals(listOf("arte", "città", "日本語", "nostr_art"), tags("#arte, #città #日本語 #nostr_art"))
    }
    @Test fun urlFragmentsAndEmbeddedHashAreNotSearches() {
        assertEquals(listOf("arte"), tags("https://example.com/a#anchor HTTPS://example.org/#section foo#bar #arte"))
    }
}
