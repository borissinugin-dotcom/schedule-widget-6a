package com.schedule6a.widget.sync

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.schedule6a.widget.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val tagName: String,
    val apkUrl: String,
    val releaseNotes: String
)

object AppUpdateChecker {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun checkLatestRelease(): Result<AppReleaseInfo?> = runCatching {
        val req = Request.Builder()
            .url("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "ScheduleWidget6A/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return@runCatching null
            if (!resp.isSuccessful) error("GitHub API (${resp.code})")
            val obj = JSONObject(resp.body?.string().orEmpty())
            val tag = obj.optString("tag_name", "").trim()
            if (tag.isBlank() || !isNewerVersion(tag, BuildConfig.VERSION_NAME)) {
                return@runCatching null
            }
            val expectedAsset = if (BuildConfig.IS_DEVELOPER) {
                "schedule-6a-developer.apk"
            } else {
                "schedule-6a-public.apk"
            }
            val assets = obj.optJSONArray("assets") ?: return@runCatching null
            var downloadUrl = ""
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                if (asset.optString("name") == expectedAsset) {
                    downloadUrl = asset.optString("browser_download_url", "")
                    break
                }
            }
            if (downloadUrl.isBlank()) return@runCatching null
            AppReleaseInfo(
                tagName = tag,
                apkUrl = downloadUrl,
                releaseNotes = obj.optString("body", "").trim()
            )
        }
    }

    fun downloadAndPromptInstall(context: Context, release: AppReleaseInfo): Result<Unit> = runCatching {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkFile = File(updatesDir, "update-${release.tagName}.apk")

        val req = Request.Builder()
            .url(release.apkUrl)
            .header("User-Agent", "ScheduleWidget6A/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Ошибка скачивания (${resp.code})")
            val bytes = resp.body?.bytes() ?: error("Пустой APK")
            apkFile.writeBytes(bytes)
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
    }

    internal fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = parseSemver(remoteTag)
        val localParts = parseSemver(currentVersion)
        for (i in 0 until 3) {
            if (remoteParts[i] != localParts[i]) {
                return remoteParts[i] > localParts[i]
            }
        }
        return false
    }

    private fun parseSemver(raw: String): IntArray {
        val cleaned = raw.trim().removePrefix("v").substringBefore("-")
        val parts = cleaned.split(".")
        return IntArray(3) { idx ->
            parts.getOrNull(idx)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
        }
    }
}
