package com.darkwisp.app

import android.content.Context
import android.os.Build
import com.darkwisp.app.nostr.ClientMessage
import com.darkwisp.app.nostr.Nip17
import com.darkwisp.app.relay.RelayPool
import com.darkwisp.app.repo.KeyRepository
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.darkwisp.app.nostr.NostrSigner
import com.darkwisp.app.repo.DmRelayLookup
import com.darkwisp.app.repo.DmRepository
import com.darkwisp.app.repo.RelayListRepository
import kotlinx.coroutines.withTimeoutOrNull

object CrashHandler {

    // Decoded from the Postilla account owner's npub; crash reports are sent back to this account.
    const val CRASH_REPORT_RECIPIENT_PUBKEY = "f4db5270bd991b17bea1e6d035f45dee392919c29474bbac10342d223c74e0d0"
    private const val CRASH_LOG_FILE = "crash_log.txt"

    private var defaultHandler: Thread.UncaughtExceptionHandler? = null

    fun install(context: Context) {
        defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            SafeStartupGuard.recordFatalCrash(context)
            writeCrashLog(context, throwable)
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun writeCrashLog(context: Context, throwable: Throwable) {
        try {
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val version = try {
                val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                "${pInfo.versionName} (${pInfo.longVersionCode})"
            } catch (_: Exception) {
                "unknown"
            }

            val log = buildString {
                appendLine("Postilla Crash Report")
                appendLine("=================")
                appendLine("Time: $timestamp")
                appendLine("Version: $version")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                appendLine("Android: ${Build.VERSION.SDK_INT}")
                appendLine()
                appendLine("Stack trace:")
                // Exceptions may contain user data or complete request URLs. Preserve frames only.
                generateSequence(throwable) { it.cause }.take(8).forEach { error ->
                    appendLine(error.javaClass.name)
                    // Only fixed categories; never append exception text or event/URL data.
                    safeCrashCategory(error)?.let { appendLine("Category: $it") }
                    error.stackTrace.take(60).forEach { frame -> appendLine("    at $frame") }
                }
            }

            File(context.filesDir, CRASH_LOG_FILE).writeText(log)
        } catch (_: Exception) {
            // Best-effort — don't crash the crash handler
        }
    }

    private fun safeCrashCategory(error: Throwable): String? {
        if (error !is IllegalArgumentException) return null
        val message = error.message.orEmpty()
        return when {
            message.startsWith("Can't represent a width of") ||
                message.startsWith("Can't represent a height of") ||
                message.startsWith("Can't represent width of") -> "layout_constraints_range"
            message.startsWith("maxWidth must be") ||
                message.startsWith("maxHeight must be") ||
                message.startsWith("minWidth must be") ||
                message.startsWith("minHeight must be") -> "layout_constraints_invalid"
            message.startsWith("aspectRatio") || message.startsWith("aspect ratio") -> "layout_aspect_ratio"
            message == "Addressable event requires a d-tag" ||
                message == "Invalid event kind" -> "nostr_address_encoding"
            else -> null
        }
    }

    fun hasCrashLog(context: Context): Boolean =
        File(context.filesDir, CRASH_LOG_FILE).exists()

    fun getCrashLog(context: Context): String =
        File(context.filesDir, CRASH_LOG_FILE).readText()

    private val sending = java.util.concurrent.atomic.AtomicBoolean()

    // Run on IO. Retrying a report preserves its rumor id (also after process death).
    suspend fun sendCrashDm(
        context: Context,
        keyRepo: KeyRepository,
        signer: NostrSigner?,
        relayPool: RelayPool,
        dmRepo: DmRepository,
        directory: RelayListRepository,
        crashLog: String
    ): Boolean {
        if (signer == null || !sending.compareAndSet(false, true)) return false
        val report = File(context.filesDir, CRASH_LOG_FILE)
        val peer = CRASH_REPORT_RECIPIENT_PUBKEY
        val owner = signer.pubkeyHex
        try {
            if (owner.isBlank() || owner != keyRepo.getPubkeyHex() || report.readText() != crashLog) return false
            val created = report.lastModified() / 1000L
            if (created <= 0L) return false
            val confirmed = withTimeoutOrNull(90_000L) {
                val inbox = DmRelayLookup.fetch(peer, relayPool, dmRepo, forceRefresh = true,
                    relayListRepo = directory)
                fun current() = owner == keyRepo.getPubkeyHex() && directory.getDmRelays(peer) == inbox
                if (inbox.isEmpty() || !current()) return@withTimeoutOrNull false
                val wrap = Nip17.createGiftWrapRemote(signer, peer, crashLog, createdAt = created)
                val message = ClientMessage.event(wrap)
                if (!current()) return@withTimeoutOrNull false
                relayPool.publishToInboxWithAuth(wrap.id, inbox, 25_000L, ::current) { url ->
                    relayPool.sendToRelayOrEphemeral(url, message, skipBadCheck = true, write = true)
                }.confirmed
            } == true
            if (confirmed && report.exists() && report.readText() == crashLog) report.delete()
            return confirmed
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (_: Exception) {
            return false
        } finally {
            sending.set(false)
        }
    }
}
