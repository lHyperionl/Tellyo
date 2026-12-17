package com.tellyo.app.core.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.tellyo.app.core.update.UpdateVerificationException.Reason
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

/** Android performs the final signature check again when installing. */
class AndroidUpdateDownloader(
    private val context: Context,
    client: OkHttpClient,
) : UpdateDownloader {
    private val downloader = ApkDownloader(client, File(context.cacheDir, "updates"))
    private val downloadMutex = Mutex()

    override suspend fun download(update: AppUpdate, onProgress: (Float) -> Unit): File =
        downloadMutex.withLock {
            withContext(Dispatchers.IO) {
                // Keep only the current attempt; installed updates need no cache.
                File(context.cacheDir, "updates").listFiles()?.forEach { it.delete() }
                val apk = downloader.download(update, onProgress)
                try {
                    verifyApk(apk, update)
                    apk
                } catch (error: Exception) {
                    apk.delete()
                    when (error) {
                        is CancellationException, is UpdateVerificationException -> throw error
                        is PackageManager.NameNotFoundException ->
                            throw UpdateVerificationException(Reason.CERTIFICATE_UNAVAILABLE, error)
                        else -> throw UpdateVerificationException(Reason.PACKAGE, error)
                    }
                }
            }
        }

    private fun verifyApk(apk: File, update: AppUpdate) {
        val manager = context.packageManager
        val candidate = manager.getPackageArchiveInfo(apk.absolutePath, signerFlags())
            ?: throw UpdateVerificationException(Reason.PACKAGE)
        if (candidate.packageName != context.packageName ||
            PackageInfoCompat.getLongVersionCode(candidate) != update.versionCode.toLong()) {
            throw UpdateVerificationException(Reason.PACKAGE)
        }
        // Never trust the manifest as proof of the downloaded APK's identity.
        val installedSigners = context.installedSigners()
        val candidateSigners = candidate.currentSigners()
        if (installedSigners.isEmpty() || candidateSigners.isEmpty()) {
            throw UpdateVerificationException(Reason.CERTIFICATE_UNAVAILABLE)
        }
        if (installedSigners != candidateSigners) {
            throw UpdateVerificationException(Reason.SIGNER_MISMATCH)
        }
    }
}

@Suppress("DEPRECATION")
private fun signerFlags() = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
    else PackageManager.GET_SIGNATURES

@Suppress("DEPRECATION")
private fun PackageInfo.currentSigners(): Set<Signature> =
    (if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures).orEmpty().toSet()

private fun Context.installedSigners() = packageManager.getPackageInfo(packageName, signerFlags()).currentSigners()

internal fun Context.installedSignerSha256(): String? {
    val certificate = installedSigners().singleOrNull() ?: return null
    return MessageDigest.getInstance("SHA-256").digest(certificate.toByteArray())
        .joinToString("") { "%02x".format(it) }
}
