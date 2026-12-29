package com.darkwisp.app.viewmodel

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.darkwisp.app.nostr.ClientMessage
import com.darkwisp.app.nostr.Filter
import com.darkwisp.app.nostr.LocalSigner
import com.darkwisp.app.nostr.Noffer
import com.darkwisp.app.nostr.NostrEvent
import com.darkwisp.app.nostr.NostrSigner
import com.darkwisp.app.relay.RelayPool
import com.darkwisp.app.repo.BlossomRepository
import com.darkwisp.app.repo.EventRepository
import com.darkwisp.app.nostr.toHex
import com.darkwisp.app.repo.KeyRepository
import com.darkwisp.app.ui.util.GifToMp4Converter
import com.darkwisp.app.ui.util.MediaCompressor
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.darkwisp.app.nostr.catalogUrl
import com.darkwisp.app.nostr.supportsCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

class ProfileViewModel(app: Application) : AndroidViewModel(app) {
    private val keyRepo = KeyRepository(app)
    private val blossomRepo = BlossomRepository(app, keyRepo.getPubkeyHex())

    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name

    private val _catalog = MutableStateFlow("")
    val catalog: StateFlow<String> = _catalog
    private var catalogEdited = false
    private var editingAccount: String? = null
    private var repository: EventRepository? = null
    fun updateCatalog(url: String) {
        catalogEdited = true
        _catalog.value = url
    }

    private val _about = MutableStateFlow("")
    val about: StateFlow<String> = _about

    private val _picture = MutableStateFlow("")
    val picture: StateFlow<String> = _picture

    private val _nip05 = MutableStateFlow("")
    val nip05: StateFlow<String> = _nip05

    private val _banner = MutableStateFlow("")
    val banner: StateFlow<String> = _banner

    private val _lud16 = MutableStateFlow("")
    val lud16: StateFlow<String> = _lud16

    private val _clinkOffer = MutableStateFlow("")
    val clinkOffer: StateFlow<String> = _clinkOffer

    private val _publishing = MutableStateFlow(false)
    val publishing: StateFlow<Boolean> = _publishing

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    fun updateName(value: String) { _name.value = value }
    fun updateAbout(value: String) { _about.value = value }
    fun updatePicture(value: String) { _picture.value = value }
    fun updateNip05(value: String) { _nip05.value = value }
    fun updateBanner(value: String) { _banner.value = value }
    fun updateLud16(value: String) { _lud16.value = value }
    fun updateClinkOffer(value: String) { _clinkOffer.value = value }

    private val _uploading = MutableStateFlow<String?>(null)
    val uploading: StateFlow<String?> = _uploading

    private var refreshJob: Job? = null

    fun uploadImage(contentResolver: ContentResolver, uri: Uri, target: ImageTarget, signer: NostrSigner? = null) {
        viewModelScope.launch {
            try {
                _uploading.value = when (target) {
                    ImageTarget.PICTURE -> "Uploading avatar..."
                    ImageTarget.BANNER -> "Uploading banner..."
                }
                val raw = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw Exception("Cannot read file")
                val srcMime = contentResolver.getType(uri) ?: "application/octet-stream"
                val (bytes, mime, ext) = when {
                    srcMime == "image/gif" -> GifToMp4Converter.convert(raw, getApplication())
                    srcMime.startsWith("image/") -> MediaCompressor.compressForProfile(raw, srcMime).asTriple()
                    else -> Triple(raw, srcMime, MimeTypeMap.getSingleton().getExtensionFromMimeType(srcMime) ?: "bin")
                }
                val url = blossomRepo.uploadMedia(bytes, mime, ext, signer)
                when (target) {
                    ImageTarget.PICTURE -> _picture.value = url
                    ImageTarget.BANNER -> _banner.value = url
                }
                _uploading.value = null
            } catch (e: Exception) {
                _error.value = "Upload failed: ${e.message}"
                _uploading.value = null
            }
        }
    }

    enum class ImageTarget { PICTURE, BANNER }

    fun loadCurrentProfile(eventRepo: EventRepository, relayPool: RelayPool? = null) {
        val pubkeyHex = keyRepo.getPubkeyHex() ?: return

        refreshJob?.cancel()
        editingAccount = pubkeyHex
        repository = eventRepo
        catalogEdited = false
        _error.value = null
        // Load from cache immediately
        val profile = eventRepo.getProfileData(pubkeyHex)
        _catalog.value = (profile?.bancarella ?: profile?.website).orEmpty()
        if (profile != null) {
            _name.value = profile.displayName?.ifBlank { null } ?: profile.name ?: ""
            _about.value = profile.about ?: ""
            _picture.value = profile.picture ?: ""
            _nip05.value = profile.nip05 ?: ""
            _banner.value = profile.banner ?: ""
            _lud16.value = profile.lud16 ?: ""
            _clinkOffer.value = profile.clinkOffer ?: ""
        } else {
            _name.value = ""
            _about.value = ""
            _picture.value = ""
            _nip05.value = ""
            _banner.value = ""
            _lud16.value = ""
            _clinkOffer.value = ""
        }

        // Request fresh profile from relays
        if (relayPool == null) return
        val subId = "editprofile"
        relayPool.closeOnAllRelays(subId)
        val filter = Filter(kinds = listOf(0), authors = listOf(pubkeyHex), limit = 1)
        relayPool.sendToAll(ClientMessage.req(subId, filter))

        refreshJob = viewModelScope.launch {
            relayPool.relayEvents.collect { (event, _, subscriptionId) ->
                if (subscriptionId != subId) return@collect
                if (event.kind == 0 && event.pubkey == pubkeyHex) {
                    eventRepo.addEvent(event)
                    val updated = eventRepo.getProfileData(pubkeyHex) ?: return@collect
                    if (_publishing.value || editingAccount != pubkeyHex) return@collect
                    _name.value = updated.displayName?.ifBlank { null } ?: updated.name ?: ""
                    if (!catalogEdited) _catalog.value = (updated.bancarella ?: updated.website).orEmpty()
                    _about.value = updated.about ?: ""
                    _picture.value = updated.picture ?: ""
                    _nip05.value = updated.nip05 ?: ""
                    _banner.value = updated.banner ?: ""
                    _lud16.value = updated.lud16 ?: ""
                    _clinkOffer.value = updated.clinkOffer ?: ""
                }
            }
        }
    }

    suspend fun publishProfile(relayPool: RelayPool, signer: NostrSigner? = null): Boolean {
        val link = catalogUrl(_catalog.value)
        if (_publishing.value || (_catalog.value.isNotBlank() && link == null)) return false
        val repo = repository ?: return false
        val owner = editingAccount ?: return false
        val failure = getApplication<Application>().getString(com.darkwisp.app.R.string.profile_save_error)
        _publishing.value = true
        _error.value = null
        var sent = false
        return try {
            val s = signer ?: keyRepo.getKeypair()?.let { LocalSigner(it.privkey, it.pubkey) } ?: return false
            if (s.pubkeyHex != owner || keyRepo.getPubkeyHex() != owner) return false
            val previous = repo.getProfileData(owner)
            val changed = catalogEdited
            val store = changed && link != null && (link == previous?.bancarella || supportsCatalog(link))
            val original = withContext(Dispatchers.IO) {
                repo.getCachedEventsByAuthorAndKinds(owner, setOf(0), 4)
                    .firstOrNull { it.created_at == previous?.updatedAt }
                    ?.let { Json.parseToJsonElement(it.content) as? JsonObject }
            }
            // Never overwrite unknown kind-0 extensions with a partial profile.
            if (previous != null && original == null) return false
            if (editingAccount != owner || link != catalogUrl(_catalog.value) ||
                repo.getProfileData(owner)?.updatedAt != previous?.updatedAt) return false
            val content = buildJsonObject {
                val rename = _name.value != (previous?.displayName?.ifBlank { null } ?: previous?.name.orEmpty())
                val offerChanged = _clinkOffer.value != previous?.clinkOffer.orEmpty()
                original?.forEach { (key, value) ->
                    val managed = when (key) {
                        "display_name", "name" -> rename
                        "clink_offer", "noffer", "offer" -> offerChanged
                        "about", "picture", "nip05", "banner", "lud16" -> true
                        "bancarella", "website" -> changed
                        else -> false
                    }
                    if (!managed) put(key, value)
                }
                if (changed && link != null) put(if (store) "bancarella" else "website", JsonPrimitive(link))
                if (rename && _name.value.isNotBlank()) {
                    put("display_name", JsonPrimitive(_name.value))
                    put("name", JsonPrimitive(_name.value))
                }
                if (_about.value.isNotBlank()) put("about", JsonPrimitive(_about.value))
                if (_picture.value.isNotBlank()) put("picture", JsonPrimitive(_picture.value))
                if (_nip05.value.isNotBlank()) put("nip05", JsonPrimitive(_nip05.value))
                if (_banner.value.isNotBlank()) put("banner", JsonPrimitive(_banner.value))
                if (_lud16.value.isNotBlank()) put("lud16", JsonPrimitive(_lud16.value))
                if (offerChanged && _clinkOffer.value.isNotBlank()) {
                    put("clink_offer", JsonPrimitive(Noffer.stripNostrPrefix(_clinkOffer.value)))
                }
            }.toString()

            check(editingAccount == owner && keyRepo.getPubkeyHex() == owner)
            val created = com.darkwisp.app.nostr.Nip01EventOrder.nextCreatedAt(
                System.currentTimeMillis() / 1000, previous?.updatedAt)
            val event = s.signEvent(kind = 0, content = content, createdAt = created)
            check(event.pubkey == owner && event.kind == 0 && event.created_at == created && event.content == content &&
                editingAccount == owner && keyRepo.getPubkeyHex() == owner)
            check(withContext(Dispatchers.Default) { event.verifySignature() })
            check(editingAccount == owner && keyRepo.getPubkeyHex() == owner)
            check(repo.getProfileData(owner)?.updatedAt == previous?.updatedAt)
            relayPool.sendToWriteRelays(ClientMessage.event(event))
            repo.addEvent(event)
            sent = true
            true
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        } finally {
            if (!sent && editingAccount == owner) _error.value = failure
            _publishing.value = false
        }
    }
}
