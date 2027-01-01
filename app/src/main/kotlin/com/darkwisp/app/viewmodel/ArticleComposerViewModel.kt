package com.darkwisp.app.viewmodel

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.darkwisp.app.R
import com.darkwisp.app.nostr.Blossom
import com.darkwisp.app.nostr.ClientMessage
import com.darkwisp.app.nostr.Nip09
import com.darkwisp.app.nostr.Nip23
import com.darkwisp.app.nostr.Nip37
import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.nostr.NostrSigner
import com.darkwisp.app.repo.BlossomRepository
import com.darkwisp.app.repo.EventRepository
import com.darkwisp.app.repo.KeyRepository
import com.darkwisp.app.relay.RelayPool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import java.io.File
import kotlinx.coroutines.CancellationException

class ArticleComposerViewModel(app: Application) : AndroidViewModel(app) {
    private val keyRepo = KeyRepository(app)
    private val blossomRepository = BlossomRepository(app, keyRepo.getPubkeyHex())

    private val _title = MutableStateFlow("")
    val title: StateFlow<String> = _title
    private val _summary = MutableStateFlow("")
    val summary: StateFlow<String> = _summary
    private val _coverImage = MutableStateFlow("")
    val coverImage: StateFlow<String> = _coverImage
    private val _body = MutableStateFlow("")
    val body: StateFlow<String> = _body
    private val _hashtags = MutableStateFlow("")
    val hashtags: StateFlow<String> = _hashtags
    private val _publishing = MutableStateFlow(false)
    val publishing: StateFlow<Boolean> = _publishing
    private val _uploadingCover = MutableStateFlow(false)
    val uploadingCover: StateFlow<Boolean> = _uploadingCover
    private val _uploadingVideo = MutableStateFlow(false)
    val uploadingVideo: StateFlow<Boolean> = _uploadingVideo
    private val _articleMediaTags = MutableStateFlow<List<List<String>>>(emptyList())
    val articleMediaTags: StateFlow<List<List<String>>> = _articleMediaTags
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error
    private val _preview = MutableStateFlow(false)
    val preview: StateFlow<Boolean> = _preview
    private val _published = MutableStateFlow(false)
    val published: StateFlow<Boolean> = _published

    private var editSource: NostrEvent? = null
    private var editSession = 0L
    private var articleDTag = UUID.randomUUID().toString()
    private var articlePublishedAt = System.currentTimeMillis() / 1000
    private var currentDraftId: String? = null
    private var dirty = false

    companion object { private const val MAX_ARTICLE_VIDEO_BYTES = 256L * 1024L * 1024L }

    fun startNew() {
        editSession++
        _uploadingCover.value = false
        editSource = null
        _title.value = ""
        _summary.value = ""
        _coverImage.value = ""
        _body.value = ""
        _hashtags.value = ""
        _error.value = null
        _preview.value = false
        _publishing.value = false
        _uploadingCover.value = false
        _uploadingVideo.value = false
        _articleMediaTags.value = emptyList()
        _published.value = false
        articleDTag = UUID.randomUUID().toString()
        articlePublishedAt = System.currentTimeMillis() / 1000
        currentDraftId = null
        dirty = false
    }

    fun loadDraft(draft: Nip37.Draft) {
        if (draft.kind != Nip23.KIND_LONG_FORM) return
        editSession++
        _uploadingCover.value = false
        editSource = null
        currentDraftId = draft.dTag
        _articleMediaTags.value = draft.tags.filter { it.firstOrNull() == "imeta" }
        articleDTag = draft.tags.firstOrNull { it.size >= 2 && it[0] == "d" }?.get(1)
            ?: UUID.randomUUID().toString()
        _title.value = draft.tags.firstOrNull { it.size >= 2 && it[0] == "title" }?.get(1).orEmpty()
        _summary.value = draft.tags.firstOrNull { it.size >= 2 && it[0] == "summary" }?.get(1).orEmpty()
        _coverImage.value = draft.tags.firstOrNull { it.size >= 2 && it[0] == "image" }?.get(1).orEmpty()
        _hashtags.value = draft.tags.filter { it.size >= 2 && it[0] == "t" }.joinToString(", ") { it[1] }
        articlePublishedAt = draft.tags.firstOrNull { it.size >= 2 && it[0] == "published_at" }?.get(1)
            ?.toLongOrNull() ?: draft.createdAt
        _body.value = draft.content
        _error.value = null
        _preview.value = false
        _published.value = false
        dirty = true
    }

    fun loadExisting(event: NostrEvent) {
        require(event.kind == Nip23.KIND_LONG_FORM) { "Only NIP-23 articles can be edited here" }
        editSession++
        _uploadingCover.value = false
        editSource = event
        articleDTag = Nip23.dTag(event)
        _articleMediaTags.value = event.tags.filter { it.firstOrNull() == "imeta" }
        articlePublishedAt = event.tags.firstOrNull { it.size >= 2 && it[0] == "published_at" }?.get(1)
            ?.toLongOrNull() ?: event.created_at
        _title.value = Nip23.title(event)
        _summary.value = Nip23.summary(event)
        _coverImage.value = Nip23.image(event)
        _hashtags.value = Nip23.hashtags(event).joinToString(", ")
        _body.value = event.content
        currentDraftId = null
        _error.value = null
        _preview.value = false
        _published.value = false
        dirty = true
    }

    fun updateTitle(value: String) { _title.value = value; dirty = true }
    fun updateSummary(value: String) { _summary.value = value; dirty = true }
    fun updateBody(value: String) { _body.value = value; dirty = true }
    fun updateHashtags(value: String) { _hashtags.value = value; dirty = true }
    fun togglePreview() { _preview.value = !_preview.value }

    fun removeCover() {
        _coverImage.value = ""
        dirty = true
    }

    fun uploadCover(uri: Uri, resolver: ContentResolver, signer: NostrSigner?, inlineUrl: String? = null) {
        if (_uploadingCover.value || _publishing.value || signer == null) return
        val session = editSession
        val initialBody = _body.value
        viewModelScope.launch {
            _uploadingCover.value = true
            _error.value = null
            try {
                val mimeType = withContext(Dispatchers.IO) { resolver.getType(uri) }
                    ?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
                val bytes = withContext(Dispatchers.IO) {
                    resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Unable to read selected image")
                }
                require(bytes.isNotEmpty()) { "Selected image is empty" }
                val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                    ?.takeIf(String::isNotBlank) ?: "jpg"
                val uploaded = blossomRepository.uploadMedia(bytes, mimeType, extension, signer)
                require(uploaded.isNotBlank())
                if (session != editSession || signer.pubkeyHex != keyRepo.getPubkeyHex()) return@launch
                if (inlineUrl == null) _coverImage.value = uploaded
                else {
                    check(_body.value == initialBody)
                    _body.value = requireNotNull(replaceArticleImage(initialBody, inlineUrl, uploaded))
                }
                dirty = true
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (e: Exception) {
                if (session == editSession) _error.value = getApplication<Application>().getString(R.string.marketplace_upload_failed, getApplication<Application>().getString(R.string.article_cover))
            } finally {
                if (session == editSession) _uploadingCover.value = false
            }
        }
    }

    /**
     * Stream a selected video to a temporary file and upload it without loading
     * the whole asset into memory. Its NIP-92 metadata is retained with the NIP-23 article.
     */
    fun uploadInlineVideo(uri: Uri, resolver: ContentResolver, signer: NostrSigner?) {
        if (_uploadingVideo.value) return
        if (signer == null) {
            _error.value = getApplication<Application>().getString(R.string.article_not_signed_in)
            return
        }
        viewModelScope.launch {
            _uploadingVideo.value = true
            _error.value = null
            var tempFile: File? = null
            var displayName: String? = null
            try {
                val mimeType = resolver.getType(uri)
                    ?.takeIf { it.startsWith("video/") }
                    ?: "video/mp4"
                val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                    ?.takeIf(String::isNotBlank) ?: "mp4"
                val size = withContext(Dispatchers.IO) {
                    displayName = resolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (cursor.moveToFirst() && nameIndex >= 0) cursor.getString(nameIndex) else null
                    }
                    tempFile = File.createTempFile(
                        "postilla-article-video-",
                        ".$extension",
                        getApplication<Application>().cacheDir
                    )
                    val input = resolver.openInputStream(uri)
                        ?: throw IllegalStateException("Unable to read selected video")
                    var total = 0L
                    input.buffered().use { source ->
                        tempFile!!.outputStream().buffered().use { destination ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val count = source.read(buffer)
                                if (count < 0) break
                                total += count
                                if (total > MAX_ARTICLE_VIDEO_BYTES) throw ArticleVideoTooLargeException()
                                destination.write(buffer, 0, count)
                            }
                        }
                    }
                    if (total == 0L) throw IllegalStateException("Selected video is empty")
                    total
                }
                val uploadedUrl = blossomRepository.uploadMediaFile(tempFile!!, mimeType, signer, displayName)
                val hash = Blossom.extractSha256FromUrl(uploadedUrl)
                val imetaTag = buildList {
                    add("imeta")
                    add("url $uploadedUrl")
                    add("m $mimeType")
                    if (hash != null) add("x $hash")
                    add("size $size")
                }
                _articleMediaTags.value = _articleMediaTags.value
                    .filterNot { tag -> tag.any { it == "url $uploadedUrl" } } + listOf(imetaTag)
                val separator = if (_body.value.isBlank()) "" else "\n\n"
                updateBody(_body.value.trimEnd() + separator + uploadedUrl + "\n")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: ArticleVideoTooLargeException) {
                _error.value = getApplication<Application>().getString(R.string.article_video_too_large)
            } catch (error: Exception) {
                _error.value = error.localizedMessage
                    ?: getApplication<Application>().getString(R.string.article_video_upload_failed)
            } finally {
                tempFile?.delete()
                _uploadingVideo.value = false
            }
        }
    }

    private class ArticleVideoTooLargeException : Exception()

    private fun cleanHashtags(): List<String> =
        _hashtags.value.split(',', '\n', ' ', '#').map { it.trim() }.filter { it.isNotBlank() }

    private fun draftTags(includeClientTag: Boolean): List<List<String>> = buildList {
        add(listOf("d", articleDTag))
        if (_title.value.isNotBlank()) add(listOf("title", _title.value.trim()))
        if (_summary.value.isNotBlank()) add(listOf("summary", _summary.value.trim()))
        if (_coverImage.value.isNotBlank()) add(listOf("image", _coverImage.value.trim()))
        add(listOf("published_at", articlePublishedAt.toString()))
        cleanHashtags().map { it.lowercase() }.distinct().forEach { add(listOf("t", it)) }
        if (includeClientTag) add(listOf("client", "Postilla"))
        addAll(_articleMediaTags.value)
    }

    private fun articleTags(includeClientTag: Boolean): List<List<String>> =
        Nip23.buildArticleTags(
            dTag = articleDTag,
            existing = editSource != null || currentDraftId != null,
            title = _title.value,
            summary = _summary.value,
            image = _coverImage.value,
            publishedAt = articlePublishedAt,
            hashtags = cleanHashtags(),
            includeClientTag = includeClientTag
        ) + _articleMediaTags.value

    fun saveDraft(relayPool: RelayPool, signer: NostrSigner?, includeClientTag: Boolean = true) {
        if (signer == null || _published.value || !dirty) return
        if (_title.value.isBlank() && _body.value.isBlank() && _summary.value.isBlank()) return
        val draftId = currentDraftId ?: UUID.randomUUID().toString().also { currentDraftId = it }
        val tags = draftTags(includeClientTag)
        val bodyText = _body.value
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val innerJson = Nip37.serializeDraftContent(
                    pubkeyHex = signer.pubkeyHex,
                    innerKind = Nip23.KIND_LONG_FORM,
                    content = bodyText,
                    tags = tags
                )
                val encrypted = signer.nip44Encrypt(innerJson, signer.pubkeyHex)
                val wrapper = signer.signEvent(
                    kind = Nip37.KIND_DRAFT,
                    content = encrypted,
                    tags = Nip37.buildDraftTags(draftId, Nip23.KIND_LONG_FORM)
                )
                val targets = relayPool.getWriteRelayUrls().toSet()
                if (targets.isNotEmpty()) {
                    val outcome = relayPool.publishWithConfirmation(wrapper.id, showProgress = false, targets = targets) {
                        relayPool.sendToWriteRelays(ClientMessage.event(wrapper))
                    }
                    // Do not mark an unconfirmed write clean, or discard subsequent edits.
                    if (outcome.confirmed && _body.value == bodyText && draftTags(includeClientTag) == tags &&
                        currentDraftId == draftId) dirty = false
                }
            } catch (_: Exception) {
                // Keep the article in the editor; a later save attempt can retry.
            }
        }
    }

    fun publish(
        relayPool: RelayPool,
        signer: NostrSigner?,
        eventRepository: EventRepository,
        includeClientTag: Boolean = true,
        onPublished: (NostrEvent) -> Unit
    ) {
        if (_publishing.value || _uploadingCover.value) return
        val previous = editSource
        if (signer == null || (previous != null && previous.pubkey != signer.pubkeyHex)) {
            _error.value = getApplication<Application>().getString(R.string.article_not_signed_in)
            return
        }
        if (_title.value.isBlank()) {
            _error.value = getApplication<Application>().getString(R.string.article_title_required)
            return
        }
        if (_body.value.isBlank()) {
            _error.value = getApplication<Application>().getString(R.string.article_body_required)
            return
        }

        _publishing.value = true
        _error.value = null
        val tags = articleTags(includeClientTag)
        val articleBody = _body.value
        viewModelScope.launch {
            try {
                val event = signer.signEvent(
                    kind = Nip23.KIND_LONG_FORM,
                    content = articleBody,
                    createdAt = com.darkwisp.app.nostr.Nip01EventOrder.nextCreatedAt(
                        System.currentTimeMillis() / 1000, previous?.created_at),
                    tags = tags
                )
                val send = { relayPool.sendToWriteRelays(ClientMessage.event(event)) }
                var outcome = relayPool.publishWithConfirmation(event.id, send = send)
                if (outcome.sentCount == 0 && relayPool.ensureWriteRelaysConnected() > 0) {
                    outcome = relayPool.publishWithConfirmation(event.id, send = send)
                }
                if (!outcome.confirmed && relayPool.cycleWriteRelays() > 0) {
                    outcome = relayPool.publishWithConfirmation(event.id, send = send)
                }
                if (!outcome.confirmed) {
                    _error.value = getApplication<Application>().getString(R.string.article_publish_unconfirmed)
                    _publishing.value = false
                    return@launch
                }
                eventRepository.addEvent(event)
                deleteSavedDraft(relayPool, signer)
                _published.value = true
                _publishing.value = false
                dirty = false
                onPublished(event)
            } catch (e: Exception) {
                _error.value = e.localizedMessage ?: e.message ?: "Article publication failed"
                _publishing.value = false
            }
        }
    }

    private suspend fun deleteSavedDraft(relayPool: RelayPool, signer: NostrSigner) {
        val dTag = currentDraftId ?: return
        currentDraftId = null
        try {
            val deletion = signer.signEvent(
                kind = Nip09.KIND_DELETION,
                content = "",
                tags = Nip09.buildAddressableDeletionTags(Nip37.KIND_DRAFT, signer.pubkeyHex, dTag)
            )
            relayPool.sendToWriteRelays(ClientMessage.event(deletion))
            val encrypted = signer.nip44Encrypt("", signer.pubkeyHex)
            val replacement = signer.signEvent(
                kind = Nip37.KIND_DRAFT,
                content = encrypted,
                tags = Nip37.buildDraftTags(dTag, Nip23.KIND_LONG_FORM)
            )
            relayPool.sendToWriteRelays(ClientMessage.event(replacement))
        } catch (_: Exception) {
            // Deletion is best effort after the article has been confirmed.
        }
    }
}

/** Replace just a single standalone image. Ambiguous duplicates stay editable as Markdown. */
internal fun replaceArticleImage(body: String, previous: String, uploaded: String): String? {
    if (previous.isBlank() || uploaded.isBlank()) return null
    val start = body.indexOf(previous)
    if (start < 0 || start != body.lastIndexOf(previous)) return null
    val line = body.substring(0, start).substringAfterLast('\n').trimStart()
    if (line.isNotEmpty() && !(line.startsWith("![") && line.endsWith("]("))) return null
    return body.replaceRange(start, start + previous.length, uploaded)
}
