package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

data class ReleaseManifest(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val releaseNotes: String = "",
    val officialStoreUrl: String = "",
    val releaseDate: String = "",
    val fileSizeBytes: Long = 0L,
    val sha256Checksum: String = "",
    val minSupportedVersionCode: Int = 1
) {
    fun formattedFileSize(): String {
        if (fileSizeBytes <= 0L) return ""
        val mb = fileSizeBytes / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb)
    }
}

sealed interface UpdateCheckResult {
    data class UpToDate(val currentVersionName: String, val currentVersionCode: Int) : UpdateCheckResult
    data class UpdateAvailable(
        val currentVersionName: String,
        val latestVersionName: String,
        val latestVersionCode: Int,
        val releaseNotes: String,
        val officialStoreUrl: String,
        val releaseDate: String = "",
        val fileSizeLabel: String = "",
        val sha256Checksum: String = "",
        val requiresUpdate: Boolean = false
    ) : UpdateCheckResult
    data class Unavailable(val reason: String, val currentVersionName: String, val currentVersionCode: Int) : UpdateCheckResult
}

/**
 * Honest, policy-compliant HTTPS Release & Update Center checker.
 * - Reads live BuildConfig.VERSION_NAME and BuildConfig.VERSION_CODE (never fabricated versions).
 * - Never shows fake "Update Available" banners when no manifest endpoint is hosted.
 * - Strictly HTTPS-only release links; never downloads or dynamically loads executable code at runtime.
 * - Includes SHA-256 integrity verification helper for release package verification.
 */
object UpdateChecker {

    /**
     * Optional official HTTPS release-manifest endpoint (JSON matching release-manifest.json).
     * Leave blank until a verified HTTPS manifest endpoint is hosted by DevSamp.
     */
    const val OFFICIAL_RELEASE_MANIFEST_URL: String = ""

    fun parseManifestJson(rawJson: String): ReleaseManifest {
        val obj = JSONObject(rawJson)
        val url = obj.optString("officialDownloadUrl", "").ifBlank {
            obj.optString("officialStoreUrl", "")
        }
        return ReleaseManifest(
            latestVersionCode = obj.getInt("latestVersionCode"),
            latestVersionName = obj.getString("latestVersionName"),
            releaseNotes = obj.optString("releaseNotes", ""),
            officialStoreUrl = url,
            releaseDate = obj.optString("releaseDate", ""),
            fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
            sha256Checksum = obj.optString("sha256Checksum", "").trim().lowercase(Locale.US),
            minSupportedVersionCode = obj.optInt("minSupportedVersionCode", 1)
        )
    }

    fun computeSha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format(Locale.US, "%02x", b))
        }
        return sb.toString()
    }

    fun verifySha256(bytes: ByteArray, expectedHex: String): Boolean {
        val normalized = expectedHex.trim().lowercase(Locale.US)
        if (normalized.length != 64 || !normalized.all { it in '0'..'9' || it in 'a'..'f' }) {
            return false
        }
        return computeSha256Hex(bytes) == normalized
    }

    fun compareVersions(
        currentVersionCode: Int,
        currentVersionName: String,
        manifest: ReleaseManifest
    ): UpdateCheckResult {
        return if (manifest.latestVersionCode > currentVersionCode) {
            val safeUrl = manifest.officialStoreUrl.takeIf { it.startsWith("https://") } ?: ""
            UpdateCheckResult.UpdateAvailable(
                currentVersionName = currentVersionName,
                latestVersionName = manifest.latestVersionName,
                latestVersionCode = manifest.latestVersionCode,
                releaseNotes = manifest.releaseNotes.ifBlank { "Bug fixes and performance improvements." },
                officialStoreUrl = safeUrl,
                releaseDate = manifest.releaseDate,
                fileSizeLabel = manifest.formattedFileSize(),
                sha256Checksum = manifest.sha256Checksum,
                requiresUpdate = currentVersionCode < manifest.minSupportedVersionCode
            )
        } else {
            UpdateCheckResult.UpToDate(currentVersionName, currentVersionCode)
        }
    }

    suspend fun checkForUpdates(
        isOnline: Boolean,
        manifestUrl: String = OFFICIAL_RELEASE_MANIFEST_URL,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult {
        if (!isOnline) {
            return UpdateCheckResult.Unavailable(
                reason = "You are offline. Reconnect to the internet to check for official updates.",
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode
            )
        }
        if (manifestUrl.isBlank() || !manifestUrl.startsWith("https://")) {
            return UpdateCheckResult.UpToDate(
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode
            )
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(manifestUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5_000
                    readTimeout = 5_000
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    if (conn.responseCode !in 200..299) {
                        return@withContext UpdateCheckResult.Unavailable(
                            reason = "Update service returned HTTP ${conn.responseCode}. Please try again later.",
                            currentVersionName = currentVersionName,
                            currentVersionCode = currentVersionCode
                        )
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val manifest = parseManifestJson(body)
                    compareVersions(currentVersionCode, currentVersionName, manifest)
                } finally {
                    conn.disconnect()
                }
            }.getOrElse {
                UpdateCheckResult.Unavailable(
                    reason = "Could not reach official update channel right now.",
                    currentVersionName = currentVersionName,
                    currentVersionCode = currentVersionCode
                )
            }
        }
    }
}
