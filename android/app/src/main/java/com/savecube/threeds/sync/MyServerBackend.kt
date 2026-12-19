package com.savecube.threeds.sync

import com.savecube.threeds.model.CloudBackendType
import com.savecube.threeds.model.CloudConfig
import com.savecube.threeds.model.CloudHealthInfo
import com.savecube.threeds.model.DeviceRecord
import com.savecube.threeds.model.LocalSaveInfo
import com.savecube.threeds.model.RemoteSaveMeta
import com.savecube.threeds.model.SaveVersionInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class MyServerBackend(
    private val config: CloudConfig,
    private val client: OkHttpClient = defaultHttpClient()
) : CloudBackend {

    override val backendType: CloudBackendType = CloudBackendType.MY_SERVER

    private val baseUrl: String get() = config.serverUrl.trim().trimEnd('/')

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun Request.Builder.withAuth(): Request.Builder =
        header("Authorization", "Bearer ${config.serverToken.trim()}")
            .header("X-Device-Id", enc(config.deviceId))
            .header("X-Device-Name", enc(config.deviceName))

    override suspend fun testConnection(): CloudHealthInfo = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) {
            return@withContext CloudHealthInfo(false, backendType, "未配置服务器 · 点此设置")
        }
        val t0 = System.currentTimeMillis()
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/api/health")
                .withAuth()
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val latency = System.currentTimeMillis() - t0
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext CloudHealthInfo(false, backendType, "HTTP ${resp.code}", latency)
                }
                val json = JSONObject(body)
                val authed = json.optBoolean("authenticated", false)
                if (!authed) {
                    return@withContext CloudHealthInfo(false, backendType, "访问令牌 (Token) 校验失败", latency)
                }
                val hostLabel = runCatching { java.net.URI(baseUrl).host }
                    .getOrNull()?.takeIf { it.isNotBlank() } ?: "自建云"
                CloudHealthInfo(
                    connected = true,
                    backend = backendType,
                    message = "已连接 · $hostLabel",
                    latencyMs = latency,
                    remoteSaveCount = json.optInt("save_count", 0),
                    usedBytes = json.optLong("used_bytes", 0L),
                    freeBytes = json.optLong("disk_free_bytes", 0L)
                )
            }
        }.getOrElse { e ->
            CloudHealthInfo(false, backendType, "连接失败: ${e.message?.take(48) ?: "网络错误"}")
        }
    }

    override suspend fun fetchManifest(): ManifestResult = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/manifest")
            .withAuth()
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("服务器返回 HTTP ${resp.code}: $body")
            val root = JSONObject(body)
            val arr = root.optJSONArray("saves")
            val saves = mutableListOf<RemoteSaveMeta>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    saves.add(
                        RemoteSaveMeta(
                            saveKey = o.getString("save_key"),
                            consoleId = o.optString("console_id", "RETRO"),
                            gameName = o.optString("game_name", o.getString("save_key")),
                            relPath = o.optString("rel_path", o.getString("save_key")),
                            fileName = o.optString("file_name", ""),
                            isBundle = o.optBoolean("is_bundle", false),
                            sha256 = o.optString("sha256", ""),
                            sizeBytes = o.optLong("size_bytes", 0L),
                            mtimeMs = o.optLong("mtime_ms", 0L),
                            updatedAtMs = o.optLong("updated_at_ms", 0L),
                            deviceId = o.optString("device_id", ""),
                            deviceName = o.optString("device_name", ""),
                            version = o.optInt("version", 1),
                            hasCover = o.optBoolean("has_cover", false)
                        )
                    )
                }
            }
            val devArr = root.optJSONArray("devices")
            val devices = mutableListOf<DeviceRecord>()
            if (devArr != null) {
                for (i in 0 until devArr.length()) {
                    val d = devArr.getJSONObject(i)
                    devices.add(
                        DeviceRecord(
                            deviceId = d.optString("device_id", ""),
                            deviceName = d.optString("device_name", ""),
                            lastSeenMs = d.optLong("last_seen_ms", 0L),
                            syncCount = d.optInt("sync_count", 0)
                        )
                    )
                }
            }
            ManifestResult(saves, devices)
        }
    }

    override suspend fun uploadSave(
        local: LocalSaveInfo,
        payloadFile: File,
        payloadSha256: String
    ): RemoteSaveMeta = withContext(Dispatchers.IO) {
        val encodedKey = enc(local.saveKey)
        val req = Request.Builder()
            .url("$baseUrl/api/saves/$encodedKey")
            .withAuth()
            .header("X-Console-Id", enc(local.consoleType.id))
            .header("X-Game-Name", enc(local.gameName))
            .header("X-Rel-Path", enc(local.relPath))
            .header("X-File-Name", enc(local.fileName))
            .header("X-Is-Bundle", if (local.isBundle) "1" else "0")
            .header("X-File-Mtime", local.mtimeMs.toString())
            .header("X-Sha256", payloadSha256)
            .put(payloadFile.asRequestBody("application/octet-stream".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("上传失败 HTTP ${resp.code}: $body")
            val o = JSONObject(body)
            RemoteSaveMeta(
                saveKey = local.saveKey,
                consoleId = local.consoleType.id,
                gameName = local.gameName,
                relPath = local.relPath,
                fileName = local.fileName,
                isBundle = local.isBundle,
                sha256 = o.optString("sha256", payloadSha256),
                sizeBytes = o.optLong("size_bytes", payloadFile.length()),
                mtimeMs = o.optLong("mtime_ms", local.mtimeMs),
                updatedAtMs = o.optLong("updated_at_ms", System.currentTimeMillis()),
                deviceId = config.deviceId,
                deviceName = config.deviceName,
                version = o.optInt("version", 1)
            )
        }
    }

    override suspend fun downloadSave(saveKey: String, destFile: File, version: Int?): RemoteSaveMeta? =
        withContext(Dispatchers.IO) {
            val encodedKey = enc(saveKey)
            val url = if (version != null) {
                "$baseUrl/api/saves/$encodedKey?version=$version"
            } else {
                "$baseUrl/api/saves/$encodedKey"
            }
            val req = Request.Builder().url(url).withAuth().get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("下载失败 HTTP ${resp.code}")
                destFile.parentFile?.mkdirs()
                val body = resp.body ?: throw IllegalStateException("空响应")
                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output, 65536)
                    }
                }
                val sha = resp.header("X-Sha256").orEmpty()
                val mtime = resp.header("X-File-Mtime")?.toLongOrNull() ?: System.currentTimeMillis()
                val ver = resp.header("X-Version")?.toIntOrNull() ?: 1
                RemoteSaveMeta(
                    saveKey = saveKey,
                    consoleId = saveKey.substringBefore('/', "RETRO"),
                    gameName = saveKey.substringAfterLast('/'),
                    relPath = saveKey,
                    fileName = saveKey.substringAfterLast('/'),
                    isBundle = false,
                    sha256 = sha,
                    sizeBytes = destFile.length(),
                    mtimeMs = mtime,
                    updatedAtMs = System.currentTimeMillis(),
                    deviceId = "",
                    deviceName = "",
                    version = ver
                )
            }
        }

    override suspend fun deleteSave(saveKey: String): Boolean = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/saves/${enc(saveKey)}")
            .withAuth()
            .delete()
            .build()
        client.newCall(req).execute().use { it.isSuccessful }
    }

    override suspend fun listVersions(saveKey: String): List<SaveVersionInfo> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/saves/${enc(saveKey)}/versions")
            .withAuth()
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext emptyList()
            val root = JSONObject(resp.body?.string().orEmpty())
            val arr = root.optJSONArray("versions") ?: return@withContext emptyList()
            (0 until arr.length()).map { idx ->
                val v = arr.getJSONObject(idx)
                SaveVersionInfo(
                    version = v.optInt("version", 1),
                    sha256 = v.optString("sha256", ""),
                    sizeBytes = v.optLong("size_bytes", 0L),
                    mtimeMs = v.optLong("mtime_ms", 0L),
                    uploadedAtMs = v.optLong("uploaded_at_ms", 0L),
                    deviceId = v.optString("device_id", ""),
                    deviceName = v.optString("device_name", "")
                )
            }
        }
    }

    override suspend fun restoreVersion(saveKey: String, version: Int): Boolean = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$baseUrl/api/saves/${enc(saveKey)}/restore/$version")
            .withAuth()
            .post("".toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(req).execute().use { it.isSuccessful }
    }

    override suspend fun uploadCover(saveKey: String, jpegFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/api/covers/${enc(saveKey)}")
                .withAuth()
                .put(jpegFile.asRequestBody("image/jpeg".toMediaType()))
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    override suspend fun downloadCover(saveKey: String, destFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/api/covers/${enc(saveKey)}")
                .withAuth()
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext false
                destFile.parentFile?.mkdirs()
                val tmp = File(destFile.parentFile, "${destFile.name}.tmp")
                resp.body?.byteStream()?.use { inp ->
                    FileOutputStream(tmp).use { out -> inp.copyTo(out, 32768) }
                }
                if (tmp.length() > 0L) {
                    tmp.renameTo(destFile)
                    true
                } else {
                    tmp.delete()
                    false
                }
            }
        }.getOrDefault(false)
    }

    override fun cancelAllRequests() {
        client.dispatcher.cancelAll()
    }

    companion object {
        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .build()
    }
}
