package com.darkwisp.app.ui.component

import com.darkwisp.app.repo.LiveStream
import com.darkwisp.app.repo.StoryAuthorGroup

internal data class TimelineEntry(
    val key: String,
    val timestamp: Long,
    val group: StoryAuthorGroup? = null,
    val stream: LiveStream? = null
)

/** Newest publication first. No priority for the active account, unread state or chat activity. */
internal fun homeTimeline(groups: List<StoryAuthorGroup>, streams: List<LiveStream>): List<TimelineEntry> {
    val stories = groups.map { TimelineEntry(it.pubkey, it.latestCreatedAt, group = it) }
    val live = streams.map { TimelineEntry(it.aTagValue, it.activity.createdAt, stream = it) }
    return (stories + live).sortedWith(compareByDescending<TimelineEntry> { it.timestamp }.thenBy { it.key })
}
