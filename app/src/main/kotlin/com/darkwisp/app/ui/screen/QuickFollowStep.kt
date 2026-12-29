package com.darkwisp.app.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkwisp.app.R
import com.darkwisp.app.nostr.Nip19
import com.darkwisp.app.nostr.hexToByteArray
import com.darkwisp.app.ui.component.ProfilePicture
import com.darkwisp.app.viewmodel.FeedViewModel
import com.darkwisp.app.viewmodel.QuickFollow
import com.darkwisp.app.viewmodel.QuickProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@Composable
internal fun QuickFollowStep(
    feedViewModel: FeedViewModel,
    owner: String?,
    suggestions: List<QuickProfile>?,
    onContinue: () -> Unit
) {
    val follows by feedViewModel.contactRepo.followList.collectAsState()
    val blocked by feedViewModel.muteRepo.blockedPubkeys.collectAsState()
    val switching by feedViewModel.accountSwitching.collectAsState()
    val profiles = remember(suggestions, follows, blocked, switching) {
        val excluded = follows.mapTo(mutableSetOf()) { it.pubkey } + blocked
        suggestions.orEmpty().filter { !switching && it.pubkey != owner && it.pubkey !in excluded }.take(8)
    }
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<QuickProfile?>(null) }
    var work by remember { mutableStateOf<Job?>(null) }
    var feedback by remember { mutableIntStateOf(0) }
    var leaving by remember { mutableStateOf(false) }
    val advance = {
        leaving = true
        work?.cancel()
        pending = null
        onContinue()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 82.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (profiles.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                items(profiles, key = { it.pubkey }) { profile ->
                    Column(Modifier.width(96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ProfilePicture(
                            url = profile.picture, size = 76,
                            modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = profile.name },
                            onLongPress = {
                                if (work == null && !leaving) pending = profile
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(profile.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        Text(stringResource(R.string.onboarding_quick_follow), fontSize = 28.sp,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        if (work != null || suggestions == null) {
            CircularProgressIndicator(Modifier.size(32.dp))
        } else {
            Text(stringResource(if (profiles.isEmpty()) R.string.quick_follow_empty else R.string.quick_follow_hint),
                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (feedback != 0) {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(feedback), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(32.dp))
        Button(onClick = advance, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.btn_continue)) }
        TextButton(onClick = advance) { Text(stringResource(R.string.btn_skip)) }
    }

    val selected = pending
    if (selected != null && owner != null && selected in profiles && !leaving) {
        val npub = remember(selected.pubkey) { Nip19.npubEncode(selected.pubkey.hexToByteArray()) }
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(selected.name) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.quick_follow_public))
                    Spacer(Modifier.height(12.dp))
                    Text(npub, style = MaterialTheme.typography.bodySmall)
                }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text(stringResource(R.string.btn_cancel)) }
            },
            confirmButton = {
                Button(onClick = {
                    if (pending == selected && work == null && !leaving) {
                        pending = null
                        feedback = 0
                        work = scope.launch(start = CoroutineStart.LAZY) {
                            val ok = try {
                                withTimeoutOrNull(45_000) { QuickFollow.confirm(feedViewModel, owner, selected.pubkey) } == true
                            } catch (cancel: CancellationException) {
                                throw cancel
                            } catch (_: Exception) {
                                false
                            }
                            feedback = if (ok) R.string.onboarding_followed else R.string.quick_follow_unconfirmed
                            work = null
                        }
                        work?.start()
                    }
                }) { Text(stringResource(R.string.btn_follow)) }
            }
        )
    }
}
