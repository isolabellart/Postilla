package com.darkwisp.app.ui.component

import androidx.compose.animation.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.darkwisp.app.R
import com.darkwisp.app.repo.EventRepository

/** Same action bar, details and profile drill-down as PostCard. No network subscriptions here. */
@Composable
internal fun ArticleInteractions(
    id: String,
    repo: EventRepository,
    openProfile: (String) -> Unit,
    actions: @Composable RowScope.() -> Unit
) {
    var expanded by remember(id) { mutableStateOf(false) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            actions()
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(if (expanded) R.string.cd_collapse else R.string.cd_expand),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp).clickable { expanded = !expanded }
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            val version by remember(repo, id) { repo.engagementVersion(id) }.collectAsState(initial = 0)
            val reactions = remember(id, version) { repo.getReactionDetails(id) }
            val zaps = remember(id, version) { repo.getZapDetails(id) }
            val reposts = remember(id, version) { repo.getReposterPubkeys(id) }
            val authors = remember(id, version) { repo.articleReplyAuthors(id) }
            Column {
                ReactionDetailsSection(
                    reactionDetails = reactions, zapDetails = zaps, repostDetails = reposts,
                    resolveProfile = { repo.getProfileData(it) }, onProfileClick = openProfile,
                    reactionEmojiUrls = repo.getReactionEmojiUrls(id), eventRepo = repo
                )
                if (authors.isNotEmpty()) {
                    StackedAvatarRow(pubkeys = authors, resolveProfile = { repo.getProfileData(it) },
                        onProfileClick = openProfile, showAll = true, eventRepo = repo)
                }
            }
        }
    }
}
