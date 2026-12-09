package com.medreminder.app.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.medreminder.app.App
import com.medreminder.app.BuildConfig
import com.medreminder.app.MainActivity
import com.medreminder.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/** One GitHub release that carries an APK. */
data class Release(val version: String, val notes: String, val apkUrl: String, val apkSize: Long, val pageUrl: String)

class UpdateException(val reason: Reason, cause: Throwable? = null) : Exception(reason.name, cause) {
    enum class Reason { Network, NoApk, WrongPackage, WrongSignature, NotNewer }
}

/**
 * Updates from the project's own GitHub releases. The only network traffic in the app: one anonymous
 * request for the latest release, and the APK download when the user asks for it. Nothing about the user
 * or their medicines is sent. A downloaded APK is installed only if it is this app, signed with the same
 * key, and newer; Android's installer then asks the user to confirm.
 */
object Updater {
    const val REPO = "enjeyisback/takewell"
    private const val API = "https://api.github.com/repos/$REPO/releases/latest"
    private val ALLOWED_HOSTS = setOf("github.com", "api.github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com")

    /** Latest published release with an APK asset, or null when there is none yet. */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        var conn = open(API).apply { setRequestProperty("Accept", "application/vnd.github+json") }
        try {
            // A renamed repository answers with a redirect to its new address; follow a few (https, GitHub hosts only).
            repeat(3) {
                if (conn.responseCode !in 300..399) return@repeat
                val next = conn.getHeaderField("Location") ?: return@repeat
                conn.disconnect(); conn = open(next).apply { setRequestProperty("Accept", "application/vnd.github+json") }
            }
            when (conn.responseCode) {
                404 -> return@withContext null
                200 -> Unit
                else -> throw UpdateException(UpdateException.Reason.Network)
            }
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val assets = json.optJSONArray("assets")
            val apk = (0 until (assets?.length() ?: 0)).map { assets!!.getJSONObject(it) }
                .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) } ?: return@withContext null
            Release(
                version = json.optString("tag_name").removePrefix("v").removePrefix("V"),
                notes = readableNotes(json.optString("body")),
                apkUrl = apk.getString("browser_download_url"),
                apkSize = apk.optLong("size"),
                pageUrl = json.optString("html_url"),
            )
        } catch (e: UpdateException) { throw e } catch (e: Exception) { throw UpdateException(UpdateException.Reason.Network, e) } finally { conn.disconnect() }
    }

    /**
     * The release page text, made readable in the app: only the part before "### Install" (install
     * steps and the SHA-256 / signing-key lines are for the website), headings dropped, **bold** and
     * `code` marks removed, "- " bullets shown as "• ".
     */
    fun readableNotes(body: String): String {
        val lines = body.replace("\r\n", "\n").lines()
        val end = lines.indexOfFirst { it.trim().lowercase().let { l -> l.startsWith("### install") || l.startsWith("### verify") } }
        return (if (end >= 0) lines.take(end) else lines)
            .filterNot { it.trimStart().startsWith("#") }
            .map { l ->
                val t = l.replace("**", "").replace("`", "")
                if (t.trimStart().startsWith("- ")) "• " + t.trimStart().removePrefix("- ") else t
            }
            .joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()
    }

    /** "0.10.0" > "0.9.2"; missing parts count as 0; anything after '-' (pre-release) is ignored. */
    fun isNewer(candidate: String, current: String = BuildConfig.VERSION_NAME): Boolean {
        fun parts(v: String) = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(candidate); val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Downloads the APK into cache/updates and checks it before returning it. */
    suspend fun download(context: Context, release: Release, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
        val file = File(dir, "takewell-${release.version}.apk")
        try {
            var url = release.apkUrl
            var conn = open(url)
            // GitHub answers with a redirect to its asset host; follow a few, https and known hosts only.
            repeat(5) {
                if (conn.responseCode !in 300..399) return@repeat
                url = conn.getHeaderField("Location") ?: throw UpdateException(UpdateException.Reason.Network)
                conn.disconnect(); conn = open(url)
            }
            if (conn.responseCode != 200) throw UpdateException(UpdateException.Reason.Network)
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
            conn.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024); var done = 0L
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        out.write(buf, 0, n); done += n
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            conn.disconnect()
        } catch (e: UpdateException) { throw e } catch (e: IOException) { throw UpdateException(UpdateException.Reason.Network, e) }
        verify(context, file)
        file
    }

    /** Same package, same signing key, higher version code. Anything else is deleted, never offered to install. */
    private fun verify(context: Context, file: File) {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val apk = pm.getPackageArchiveInfo(file.path, flags)
        fun fail(r: UpdateException.Reason): Nothing { file.delete(); throw UpdateException(r) }
        if (apk == null || apk.packageName != context.packageName) fail(UpdateException.Reason.WrongPackage)
        val mine = pm.getPackageInfo(context.packageName, flags)
        if (certs(apk) != certs(mine) || certs(mine).isEmpty()) fail(UpdateException.Reason.WrongSignature)
        val newCode = if (Build.VERSION.SDK_INT >= 28) apk.longVersionCode else @Suppress("DEPRECATION") apk.versionCode.toLong()
        val myCode = if (Build.VERSION.SDK_INT >= 28) mine.longVersionCode else @Suppress("DEPRECATION") mine.versionCode.toLong()
        if (newCode <= myCode) fail(UpdateException.Reason.NotNewer)
    }

    private fun certs(p: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= 28) p.signingInfo?.let { if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory }
                   else @Suppress("DEPRECATION") p.signatures
        return sigs.orEmpty().map { it.toCharsString() }.toSet()
    }

    /** Can this app open the installer? On Android 8+ the user allows it once per app. */
    fun canInstall(context: Context) = Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Hands the verified APK to Android's installer, which shows its own "Update" confirmation. */
    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun open(url: String): HttpURLConnection {
        val u = URL(url)
        if (u.protocol != "https" || u.host !in ALLOWED_HOSTS) throw UpdateException(UpdateException.Reason.Network)
        return (u.openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 15_000; readTimeout = 30_000
            setRequestProperty("User-Agent", "Takewell-Android/${BuildConfig.VERSION_NAME}")
        }
    }
}

/** Once a day, on any network: if automatic checks are on and a newer release exists, post one notification for it. */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = (applicationContext as App).container.settings
        val s = settings.current()
        if (!s.autoUpdate) return Result.success()
        val rel = runCatching { Updater.latest() }.getOrElse { return Result.retry() } ?: return Result.success()
        if (Updater.isNewer(rel.version) && rel.version != s.notifiedVersion) {
            notify(applicationContext, rel.version)
            settings.setNotifiedVersion(rel.version)
        }
        return Result.success()
    }

    companion object {
        const val CHANNEL = "updates"
        const val EXTRA_OPEN_UPDATES = "open_updates"

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "update-check", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<UpdateWorker>(24, TimeUnit.HOURS, 4, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build(),
            )
        }

        fun notify(context: Context, version: String) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.channel_updates), NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(context, 30,
                Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN_UPDATES, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_reminder)
                .setContentTitle(context.getString(R.string.update_available_title, version))
                .setContentText(context.getString(R.string.update_available_body))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            runCatching { nm.notify(30, n) }
        }
    }
}
