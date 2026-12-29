package com.darkwisp.app.ui.component

import com.darkwisp.app.nostr.Nip53
import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.repo.LiveStream
import com.darkwisp.app.repo.StoryAuthorGroup
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeTimelineTest {
    @Test fun publicationTimeWinsOverTypeAndReadState() {
        val mine = StoryAuthorGroup("me", emptyList(), true, 20)
        val recent = StoryAuthorGroup("other", emptyList(), false, 40)
        val activity = requireNotNull(Nip53.parseLiveActivity(NostrEvent(
            "id", "host", 30, 30311, listOf(listOf("d", "show"), listOf("status", "live")), "", ""
        )))
        val stream = LiveStream(activity, "30311:host:show", lastChatAt = 50)
        val timeline = homeTimeline(listOf(mine, recent), listOf(stream))
        assertEquals(listOf("other", "30311:host:show", "me"), timeline.map { it.key })
    }
}
