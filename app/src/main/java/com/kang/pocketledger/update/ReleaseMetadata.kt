package com.kang.pocketledger.update

import org.json.JSONObject

internal data class ReleaseAsset(val version: String, val downloadUrl: String, val sha256: String, val size: Long)

internal object ReleaseMetadata {
    const val REPO = "Chinalelle/PocketLedger"
    const val API = "https://api.github.com/repos/$REPO/releases/latest"
    const val PAGE = "https://github.com/$REPO/releases/latest"
    const val MANIFEST = "$PAGE/download/update.json"
    const val MAX_APK_BYTES = 50L * 1024 * 1024

    private fun parts(version: String): List<Int>? {
        if (!version.matches(Regex("[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}"))) return null
        return version.split('.').map { it.toInt() }
    }

    fun isNewer(candidate: String, installed: String): Boolean {
        val a = parts(candidate) ?: return false
        val b = parts(installed) ?: return false
        return (0..2).firstOrNull { a[it] != b[it] }?.let { a[it] > b[it] } ?: false
    }

    /** Latest stable release only, strictly bound to the official repository and APK filename. */
    fun parse(json: String, installed: String): ReleaseAsset? {
        val obj = JSONObject(json)
        if (obj.optBoolean("draft") || obj.optBoolean("prerelease")) return null
        val tag = obj.optString("tag_name")
        if (!tag.startsWith("v")) return null
        val version = tag.removePrefix("v")
        if (!isNewer(version, installed)) return null
        val assets = obj.optJSONArray("assets") ?: error("新版暂未提供安装包")
        val name = "PocketLedger-v$version.apk"
        val expectedUrl = "https://github.com/$REPO/releases/download/$tag/$name"
        val matches = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
            .filter { it.optString("name") == name && it.optString("state") == "uploaded" }
        val asset = matches.singleOrNull() ?: error("新版安装包未就绪")
        require(asset.optString("browser_download_url") == expectedUrl) { "下载地址校验失败" }
        val digest = asset.optString("digest").removePrefix("sha256:").lowercase()
        require(digest.matches(Regex("[0-9a-f]{64}"))) { "安装包缺少 SHA-256 校验信息" }
        val size = asset.optLong("size")
        require(size in 1..MAX_APK_BYTES) { "安装包大小无效" }
        return ReleaseAsset(version, expectedUrl, digest, size)
    }
}
