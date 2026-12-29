package com.darkwisp.app.ui.screen

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle

// Same Unicode tag grammar as public note content; URL fragments stay part of URLs.
internal val articleHashtagTokens = Regex("""(?:https?|wss?)://\S+|(?<![\p{L}\p{M}0-9_])#([\p{L}0-9_][\p{L}\p{M}0-9_-]*)""", RegexOption.IGNORE_CASE)

internal fun AnnotatedString.Builder.appendArticleHashtags(
    text: String, linkColor: Color, onClick: ((String) -> Unit)?
) {
    if (onClick == null) { append(text); return }
    var cursor = 0
    articleHashtagTokens.findAll(text).forEach { match ->
        append(text.substring(cursor, match.range.first))
        val tag = match.groups[1]?.value
        if (tag == null) append(match.value)
        else withLink(LinkAnnotation.Clickable("hashtag:$tag") { onClick(tag) }) {
            withStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)) { append(match.value) }
        }
        cursor = match.range.last + 1
    }
    append(text.substring(cursor))
}
