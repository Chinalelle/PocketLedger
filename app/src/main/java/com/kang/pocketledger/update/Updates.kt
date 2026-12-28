package com.kang.pocketledger.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

internal sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data object Current : UpdateStatus
    data class Available(val release: ReleaseAsset) : UpdateStatus
    data class Downloading(val release: ReleaseAsset) : UpdateStatus
    data class Ready(val release: ReleaseAsset, val file: File) : UpdateStatus
    data class Failed(val message: String) : UpdateStatus
}

internal object Updates {
    private const val PREFS = "updates_v1"
    private const val MAX_JSON = 1024 * 1024
    var status by mutableStateOf<UpdateStatus>(UpdateStatus.Idle)
        private set
    var showDialog by mutableStateOf(false)
        private set
    var autoCheck by mutableStateOf(true)
        private set

    fun attach(context: Context) { autoCheck = prefs(context).getBoolean("auto", true) }
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun selectAuto(context: Context, enabled: Boolean) {
        autoCheck = enabled
        prefs(context).edit().putBoolean("auto", enabled).apply()
    }
    @Suppress("DEPRECATION")
    fun version(context: Context): String = context.packageManager.getPackageInfo(context.packageName,0).versionName ?: "0.0.0"
    fun open() { showDialog = true }
    fun dismiss() { showDialog = false }

    suspend fun check(context: Context, manual: Boolean = false) {
        if (status is UpdateStatus.Checking || status is UpdateStatus.Downloading) return
        val now = System.currentTimeMillis()
        val previous = prefs(context).getLong("last_attempt",0)
        if (!manual && (!autoCheck || (now >= previous && now - previous < 24L*60*60*1000))) return
        prefs(context).edit().putLong("last_attempt",now).apply()
        downloadError = null
        status = UpdateStatus.Checking
        try {
            val release = withContext(Dispatchers.IO) {
                // The small static release manifest avoids the anonymous REST API rate limit.
                // REST remains a fallback for a release without the manifest.
                try {
                    fetchRelease(context, ReleaseMetadata.MANIFEST, false)
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { fetchRelease(context, ReleaseMetadata.API, true) }
            }
            status = if (release == null) UpdateStatus.Current else UpdateStatus.Available(release)
            if (release != null || manual) showDialog = true
        } catch (e: CancellationException) {
            status = UpdateStatus.Idle
            throw e
        } catch (e: Exception) {
            status = UpdateStatus.Failed("检查更新失败，请检查 GitHub 网络连接后重试。")
            if (manual) showDialog = true
        }
    }

    private suspend fun fetchRelease(context: Context, url: String, api: Boolean): ReleaseAsset? =
        connect(url, api) { c ->
            val json = c.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buffer); if (n < 0) break
                    require(out.size() + n <= MAX_JSON) { "版本信息过大" }
                    out.write(buffer, 0, n)
                }
                out.toString(Charsets.UTF_8.name())
            }
            ReleaseMetadata.parse(json, version(context))
        }

    suspend fun download(context: Context, release: ReleaseAsset) {
        if (status is UpdateStatus.Downloading) return
        downloadError = null
        status = UpdateStatus.Downloading(release)
        try {
            val file = withContext(Dispatchers.IO) { downloadVerified(context, release) }
            status = UpdateStatus.Ready(release,file)
            showDialog = true
        } catch (e: CancellationException) {
            status = UpdateStatus.Available(release)
            throw e
        } catch (e: Exception) {
            status = UpdateStatus.Available(release)
            // No automatic installation on any error.
            downloadError = "下载或安全校验失败，请重试；不会安装未经验证的文件。"
        }
    }

    var downloadError by mutableStateOf<String?>(null)
        private set

    private suspend fun downloadVerified(context: Context, release: ReleaseAsset): File {
        val dir = File(context.cacheDir,"verified_updates").apply { mkdirs() }
        val pending = File(dir,"download-pending.apk")
        val target = File(dir,"PocketLedger-v${release.version}.apk")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            connect(release.downloadUrl, false) { c ->
                c.inputStream.use { input ->
                    pending.outputStream().use { out ->
                        val buffer = ByteArray(32768)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer); if (n < 0) break
                            total += n
                            require(total <= release.size && total <= ReleaseMetadata.MAX_APK_BYTES) { "文件过大" }
                            digest.update(buffer,0,n); out.write(buffer,0,n)
                        }
                    }
                }
            }
            require(total == release.size && hex(digest.digest()) == release.sha256) { "SHA-256 校验失败" }
            verifyPackage(context,pending,release)
            if (target.exists()) target.delete()
            require(pending.renameTo(target)) { "保留安装包失败" }
            dir.listFiles()?.filter { it != target && it.name.endsWith(".apk") }?.forEach { it.delete() }
            return target
        } finally { pending.delete() }
    }

    @Suppress("DEPRECATION")
    private fun verifyPackage(context: Context,file: File,release: ReleaseAsset) {
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val installed = pm.getPackageInfo(context.packageName,flags)
        val archive = requireNotNull(pm.getPackageArchiveInfo(file.absolutePath,flags)) { "无法识别安装包" }
        require(archive.packageName == context.packageName && archive.versionName == release.version &&
            archive.longVersionCode > installed.longVersionCode) { "包名或版本不匹配" }
        fun certs(info: android.content.pm.PackageInfo) = requireNotNull(info.signingInfo).apkContentsSigners
            .map { hex(MessageDigest.getInstance("SHA-256").digest(it.toByteArray())) }.toSet()
        require(certs(installed).isNotEmpty() && certs(installed)==certs(archive)) { "签名与当前应用不同" }
    }

    fun install(context: Context, ready: UpdateStatus.Ready) {
        try {
            if (!context.packageManager.canRequestPackageInstalls()) {
                context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                downloadError = "请允许本应用安装更新，返回后再点「安装更新」。"
                return
            }
            val uri = FileProvider.getUriForFile(context,"${context.packageName}.updates",ready.file)
            context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (e: Exception) { downloadError = "无法打开系统安装器，可在 GitHub Releases 手动下载。" }
    }

    fun releases(context: Context) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(ReleaseMetadata.PAGE))) }
    }

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it.toInt() and 255) }

    /** No cookies/auth; bounded, HTTPS only, and every redirect checked. */
    private suspend fun <T> connect(initial: String, api: Boolean, block: suspend (HttpsURLConnection)->T): T {
        var url = URL(initial)
        repeat(6) {
            val host = url.host.lowercase()
            val allowed = if (api) host=="api.github.com" else host=="github.com" ||
                host=="release-assets.githubusercontent.com" || host=="objects.githubusercontent.com"
            require(allowed && url.protocol=="https" && (url.port==-1 || url.port==443) && url.userInfo==null)
            val c = url.openConnection() as HttpsURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout=10000
            c.readTimeout=15000
            c.setRequestProperty("User-Agent","PocketLedger-Update")
            if (api) c.setRequestProperty("Accept","application/vnd.github+json")
            try {
                val code=c.responseCode
                if (code in 300..399) {
                    val next=requireNotNull(c.getHeaderField("Location"))
                    url=URL(url,next)
                } else {
                    require(code==200) { "HTTP $code" }
                    return block(c)
                }
            } finally { c.disconnect() }
        }
        error("重定向过多")
    }
}
