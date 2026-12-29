package com.darkwisp.app.viewmodel

import com.darkwisp.app.repo.InterfacePreferences.TranslationEngine
import com.darkwisp.app.repo.TranslationState
import com.darkwisp.app.repo.TranslationStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

internal data class DraftSource(
    val author: String,
    val text: String,
    val privateReply: Boolean,
    val target: String = "en",
    val engine: TranslationEngine = TranslationEngine.MOZILLA
)

internal data class DraftPreview(
    val source: DraftSource,
    val status: TranslationStatus,
    val text: String = "",
    val selected: Boolean = false
)

/** One session per composer. No draft, translation or cloud consent is stored on disk. */
internal class DraftTranslation(
    private val scope: CoroutineScope,
    private val debounceMs: Long = 550
) {
    private var generation = 0L
    private var request: Job? = null
    private val state = MutableStateFlow<DraftPreview?>(null)
    val preview: StateFlow<DraftPreview?> = state

    // All UI mutations are serialized on the viewModelScope dispatcher.
    fun stop() {
        generation++
        request?.cancel()
        request = null
        state.value = null
    }

    fun update(
        draft: DraftSource,
        cloudConsent: Boolean,
        translate: suspend (DraftSource) -> TranslationState
    ) {
        stop()
        if (draft.author.isBlank() || draft.text.isBlank() || sensitive.containsMatchIn(draft.text)) return
        if (draft.engine == TranslationEngine.DEEPL && (!cloudConsent || draft.privateReply)) return
        val revision = generation
        state.value = DraftPreview(draft, TranslationStatus.TRANSLATING)
        request = scope.launch {
            delay(debounceMs)
            if (revision != generation) return@launch
            val result = translate(draft)
            if (revision != generation) return@launch
            val safe = result.status == TranslationStatus.DONE && result.translatedText.isNotBlank() &&
                !sensitive.containsMatchIn(result.translatedText)
            state.value = when {
                safe -> DraftPreview(draft, TranslationStatus.DONE, result.translatedText)
                result.status == TranslationStatus.SAME_LANGUAGE -> DraftPreview(draft, result.status)
                else -> DraftPreview(draft, TranslationStatus.ERROR)
            }
        }
    }

    fun edit(value: String) {
        val current = state.value ?: return
        if (current.status == TranslationStatus.DONE && !sensitive.containsMatchIn(value))
            state.value = current.copy(text = value, selected = false)
    }

    fun selectTranslation(selected: Boolean) {
        val current = state.value ?: return
        if (!selected || (current.status == TranslationStatus.DONE && current.text.isNotBlank()))
            state.value = current.copy(selected = selected)
    }

    /** Never silently substitute the source if a previously selected translation is stale. */
    fun publicationText(current: DraftSource): String? {
        val candidate = state.value
        if (candidate?.selected != true) return current.text
        return candidate.text.takeIf { current == candidate.source && it.isNotBlank() }
    }

    private companion object {
        val sensitive = Regex("""(?i)(nsec1|ncryptsec1|nostr\+walletconnect:|nostrwalletconnect:|bunker:|nostrconnect:)""")
    }
}
