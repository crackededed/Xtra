package com.github.andreyasadchy.xtra.util

import com.github.andreyasadchy.xtra.model.ui.ReleaseInfo
import com.github.andreyasadchy.xtra.model.ui.UpdateInfo
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object UpdateUtils {

    const val DEFAULT_RELEASE_API_URL = "https://api.github.com/repos/tzii/ThystTV/releases/latest"
    const val DEFAULT_RELEASES_API_URL = "https://api.github.com/repos/tzii/ThystTV/releases"
    private const val LEGACY_XTRA_RELEASE_API_URL = "https://api.github.com/repos/crackededed/xtra/releases/tags/latest"

    fun resolveReleaseApiUrl(preferredUrl: String?): String {
        return preferredUrl
            ?.takeIf { it.isNotBlank() && it != LEGACY_XTRA_RELEASE_API_URL }
            ?: DEFAULT_RELEASE_API_URL
    }

    fun resolveReleasesApiUrl(preferredUrl: String?): String {
        val latestUrl = resolveReleaseApiUrl(preferredUrl)
        return when {
            latestUrl.endsWith("/releases/latest", ignoreCase = true) -> latestUrl.removeSuffix("/latest")
            "/releases/tags/" in latestUrl -> latestUrl.substringBefore("/releases/tags/") + "/releases"
            latestUrl == DEFAULT_RELEASE_API_URL -> DEFAULT_RELEASES_API_URL
            else -> DEFAULT_RELEASES_API_URL
        }
    }

    fun getReleaseInfo(release: JsonObject): ReleaseInfo? {
        val tagName = release["tag_name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val downloadUrl = release["assets"]?.jsonArray
            ?.firstNotNullOfOrNull { asset ->
                val obj = asset.jsonObject
                val isApk = obj["content_type"]?.jsonPrimitive?.contentOrNull == "application/vnd.android.package-archive" ||
                        obj["name"]?.jsonPrimitive?.contentOrNull?.endsWith(".apk", ignoreCase = true) == true
                if (isApk) obj["browser_download_url"]?.jsonPrimitive?.contentOrNull else null
            }
            ?.takeIf { it.isNotBlank() }

        return ReleaseInfo(
            versionName = normalizeVersionName(tagName),
            tagName = tagName,
            title = release["name"]?.jsonPrimitive?.contentOrNull,
            publishedAt = release["published_at"]?.jsonPrimitive?.contentOrNull,
            releaseNotes = release["body"]?.jsonPrimitive?.contentOrNull,
            releaseUrl = release["html_url"]?.jsonPrimitive?.contentOrNull,
            downloadUrl = downloadUrl
        )
    }

    fun getReleaseInfos(releases: List<JsonObject>): List<ReleaseInfo> {
        return releases.mapNotNull(::getReleaseInfo)
    }

    fun getAvailableUpdate(release: JsonObject, installedVersion: String): UpdateInfo? {
        return getReleaseInfo(release)
            ?.takeIf { isVersionNewer(it.tagName, installedVersion) }
            ?.toUpdateInfo()
    }

    fun isVersionNewer(candidateVersion: String, installedVersion: String): Boolean {
        val candidate = versionSegments(candidateVersion)
        val installed = versionSegments(installedVersion)
        val length = maxOf(candidate.size, installed.size)
        for (index in 0 until length) {
            val candidatePart = candidate.getOrElse(index) { 0 }
            val installedPart = installed.getOrElse(index) { 0 }
            if (candidatePart != installedPart) {
                return candidatePart > installedPart
            }
        }
        return false
    }

    fun downloadProgressPercent(bytesRead: Long, totalBytes: Long?): Int? {
        val total = totalBytes?.takeIf { it > 0L } ?: return null
        return ((bytesRead.coerceAtLeast(0L).toDouble() / total) * 100)
            .toInt()
            .coerceIn(0, 100)
    }

    private fun normalizeVersionName(version: String): String {
        return version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
    }

    private fun versionSegments(version: String): List<Int> {
        return normalizeVersionName(version)
            .split(".")
            .map { segment ->
                segment.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
            }
    }
}
