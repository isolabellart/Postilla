package com.darkwisp.app.util

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/** Public certificate identity only; no key material or network access. */
internal object SigningCertificateIdentity {
    private const val HEX = "0123456789abcdef"

    internal fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return buildString(64) {
            for (byte in digest) {
                val value = byte.toInt() and 0xff
                append(HEX[value ushr 4])
                append(HEX[value and 0x0f])
            }
        }
    }

    /** Empty result means indeterminate; never substitute an expected certificate. */
    internal fun fingerprints(certificates: List<ByteArray>): List<String> {
        if (certificates.isEmpty() || certificates.any { it.isEmpty() }) return emptyList()
        return certificates.map(::sha256).distinct().sorted()
    }

    /** Read current signers, not the signing history, off the UI thread. */
    @Suppress("DEPRECATION")
    suspend fun readCurrent(context: Context): List<String> = withContext(Dispatchers.IO) {
        try {
            val manager = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                manager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                    .signingInfo?.apkContentsSigners
            } else {
                manager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
            }
            fingerprints(signatures.orEmpty().map { it.toByteArray() })
        } catch (_: PackageManager.NameNotFoundException) {
            emptyList()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: IllegalStateException) {
            emptyList()
        }
    }
}
