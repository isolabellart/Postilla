package com.darkwisp.app.ui.component

import com.darkwisp.app.viewmodel.FeedContentFilter

/** Local-only classification using the same metadata and parser as note rendering.
 * Unknown remote media isn't fetched or guessed just to match a filter. */
internal fun matchesMediaFilter(kind: Int, content: String, tags: List<List<String>>, filter: FeedContentFilter): Boolean {
    if (filter !in setOf(FeedContentFilter.PHOTOS_ONLY, FeedContentFilter.VIDEOS_ONLY,
            FeedContentFilter.AUDIO_ONLY, FeedContentFilter.LINKS_ONLY)) return true
    if (filter == FeedContentFilter.PHOTOS_ONLY && kind == 20) return true
    if (filter == FeedContentFilter.VIDEOS_ONLY && kind in setOf(21, 22, 34235, 34236)) return true
    return parseContent(content, imetaMap = parseImetaTags(tags)).any { segment ->
        when (filter) {
            FeedContentFilter.PHOTOS_ONLY -> segment is ContentSegment.ImageSegment
            FeedContentFilter.VIDEOS_ONLY -> segment is ContentSegment.VideoSegment
            FeedContentFilter.AUDIO_ONLY -> segment is ContentSegment.AudioSegment
            FeedContentFilter.LINKS_ONLY -> segment is ContentSegment.LinkSegment || segment is ContentSegment.InlineLinkSegment
            else -> false
        }
    }
}
