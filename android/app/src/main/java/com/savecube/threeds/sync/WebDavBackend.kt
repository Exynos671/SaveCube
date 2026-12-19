package com.savecube.threeds.sync

import com.savecube.threeds.model.CloudBackendType
import com.savecube.threeds.model.CloudConfig
import com.savecube.threeds.model.CloudHealthInfo
import com.savecube.threeds.model.DeviceRecord
import com.savecube.threeds.model.LocalSaveInfo
import com.savecube.threeds.model.RemoteSaveMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder

/**
 * Standard RFC 4918 WebDAV Cloud Backend.
 * Stores save payloads under <basePath>/files/<console>/<encodedKey> and keeps
 * an atomic JSON index at <basePath>/_savecube_manifest.json for fast sync diffing.
 */
class WebDavBackend(
    private val config: CloudConfig,
    private val client: OkHttpClient = MyServerBackend.defaultHttpClient()
) : CloudBackend {

    override val backendType: CloudBackendType = CloudBackendType.WEBDAV

    private val authHeader: String?
        get() = if (config.webDavUser.isNotBlank()) {
            Credentials.basic(config.webDavUser, config.webDavPassword)
        } else null

    private fun joinUrl(vararg parts: String): String {
        val base = config.webDavUrl.trim().trimEnd('/')
        val suffix = parts
            .flatMap { it.split('/') }
            .filter { it.isNotBlank() }
            .joinToString("/") { seg ->
                URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
            }
        return if (suffix.isEmpty()) base else "$base/$suffix"
    }

    private fun Request.Builder.withDavAuth(): Request.Builder = apply {
        authHeader?.let { header("Authorization", it) }
    }

    private fun ensureDirs(vararg pathParts: String) {
        val segments = pathParts.flatMap { it.split('/') }.filter { it.isNotBlank() }
        var acc = ""
        for (seg in segments) {
            acc = if (acc.isEmpty()) seg else "$acc/$seg"
            val req = Request.Builder()
                .url(joinUrl(acc) + "/")
                .withDavAuth()
                .method("MKCOL", null)
                .build()
            runCatching { client.newCall(req).execute().close() }
        }
    }

    private fun manifestUrl(): String = joinUrl(config.webDavBasePath, "_savecube_manifest.json")

    private fun remoteBlobUrl(saveKey: String): String {
        val console = saveKey.substringBefore('/', "RETRO")
        val safeName = saveKey.replace('/', '_')
        return joinUrl(config.webDavBasePath, "files", console, safeName)
    }

    private fun remoteCoverUrl(saveKey: String): String {
        val safeName = saveKey.replace('/', '_') + ".jpg"
        return joinUrl(config.webDavBasePath, "covers", safeName)
    }

    override suspend fun testConnection(): CloudHealthInfo = withContext(Dispatchers.IO) {
        if (config.webDavUrl.isBlank()) {
            return@withContext CloudHealthInfo(false, backendType, "未配置 WebDAV 地址")
        }
        val t0 = System.currentTimeMillis()
        runCatching {
            val propBody = """<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:prop><d:resourcetype/></d:prop></d:propfind>"""
            val req = Request.Builder()
                .url(config.webDavUrl.trim().trimEnd('/') + "/")
                .withDavAuth()
                .header("Depth", "0")
                .method("PROPFIND", propBody.toRequestBody("application/xml; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val latency = System.currentTimeMillis() - t0
                if (resp.code in 200..299 || resp.code == 207) {
                    ensureDirs(config.webDavBasePath, "files")
                    val manifest = runCatching { fetchManifestInternal() }.getOrNull()
                    CloudHealthInfo(
                        connected = true,
                        backend = backendType,
                        message = "WebDAV 已连接",
                        latencyMs = latency,
                        remoteSaveCount = manifest?.saves?.size ?: 0,
                        usedBytes = manifest?.saves?.sumOf { it.sizeBytes } ?: 0L
                    )
                } else {
                    CloudHealthInfo(false, backendType, "WebDAV 鉴权或路径错误 (HTTP ${resp.code})", latency)
                }
            }
        }.getOrElse { e ->
            CloudHealthInfo(false, backendType, "WebDAV 连接失败: ${e.message?.take(48)}")
        }
    }

    private fun fetchManifestInternal(): ManifestResult {
        val req = Request.Builder().url(manifestUrl()).withDavAuth().get().build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return ManifestResult(emptyList(), emptyList())
            if (!resp.isSuccessful) throw IllegalStateException("WebDAV 读取索引失败 HTTP ${resp.code}")
            return parseManifestJson(resp.body?.string().orEmpty())
        }
    }

    private fun saveManifestInternal(saves: List<RemoteSaveMeta>, devices: List<DeviceRecord>) {
        ensureDirs(config.webDavBasePath)
        val payload = encodeManifestJson(saves, devices)
        val req = Request.Builder()
            .url(manifestUrl())
            .withDavAuth()
            .put(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("WebDAV 更新索引失败 HTTP ${resp.code}")
        }
    }

    override suspend fun fetchManifest(): ManifestResult = withContext(Dispatchers.IO) {
        fetchManifestInternal()
    }

    override suspend fun uploadSave(
        local: LocalSaveInfo,
        payloadFile: File,
        payloadSha256: String
    ): RemoteSaveMeta = withContext(Dispatchers.IO) {
        val console = local.saveKey.substringBefore('/', "RETRO")
        ensureDirs(config.webDavBasePath, "files", console)
        val putReq = Request.Builder()
            .url(remoteBlobUrl(local.saveKey))
            .withDavAuth()
            .put(payloadFile.asRequestBody("application/octet-stream".toMediaType()))
            .build()
        client.newCall(putReq).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("WebDAV 上传失败 HTTP ${resp.code}")
        }

        val current = runCatching { fetchManifestInternal() }.getOrDefault(ManifestResult(emptyList(), emptyList()))
        val prev = current.saves.firstOrNull { it.saveKey == local.saveKey }
        val meta = RemoteSaveMeta(
            saveKey = local.saveKey,
            consoleId = local.consoleType.id,
            gameName = local.gameName,
            relPath = local.relPath,
            fileName = local.fileName,
            isBundle = local.isBundle,
            sha256 = payloadSha256,
            sizeBytes = payloadFile.length(),
            mtimeMs = local.mtimeMs,
            updatedAtMs = System.currentTimeMillis(),
            deviceId = config.deviceId,
            deviceName = config.deviceName,
            version = (prev?.version ?: 0) + 1,
            hasCover = local.iconFilePath != null || (prev?.hasCover == true)
        )
        val updatedSaves = current.saves.filterNot { it.saveKey == local.saveKey } + meta
        val updatedDevices = upsertDevice(current.devices, config.deviceId, config.deviceName)
        saveManifestInternal(updatedSaves, updatedDevices)
        meta
    }

    override suspend fun downloadSave(saveKey: String, destFile: File, version: Int?): RemoteSaveMeta? =
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url(remoteBlobUrl(saveKey)).withDavAuth().get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("WebDAV 下载失败 HTTP ${resp.code}")
                destFile.parentFile?.mkdirs()
                resp.body?.byteStream()?.use { inp ->
                    FileOutputStream(destFile).use { out -> inp.copyTo(out, 65536) }
                }
            }
            val manifest = runCatching { fetchManifestInternal() }.getOrNull()
            manifest?.saves?.firstOrNull { it.saveKey == saveKey }
        }

    override suspend fun deleteSave(saveKey: String): Boolean = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(remoteBlobUrl(saveKey)).withDavAuth().delete().build()
        val ok = client.newCall(req).execute().use { it.isSuccessful || it.code == 404 }
        if (ok) {
            val current = runCatching { fetchManifestInternal() }.getOrDefault(ManifestResult(emptyList(), emptyList()))
            saveManifestInternal(current.saves.filterNot { it.saveKey == saveKey }, current.devices)
        }
        ok
    }

    override suspend fun uploadCover(saveKey: String, jpegFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            ensureDirs(config.webDavBasePath, "covers")
            val req = Request.Builder()
                .url(remoteCoverUrl(saveKey))
                .withDavAuth()
                .put(jpegFile.asRequestBody("image/jpeg".toMediaType()))
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    override suspend fun downloadCover(saveKey: String, destFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(remoteCoverUrl(saveKey)).withDavAuth().get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext false
                destFile.parentFile?.mkdirs()
                resp.body?.byteStream()?.use { inp ->
                    FileOutputStream(destFile).use { out -> inp.copyTo(out, 32768) }
                }
                destFile.length() > 0L
            }
        }.getOrDefault(false)
    }

    override fun cancelAllRequests() {
        client.dispatcher.cancelAll()
    }

    companion object {
        fun parseManifestJson(raw: String): ManifestResult {
            if (raw.isBlank()) return ManifestResult(emptyList(), emptyList())
            val root = JSONObject(raw)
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
            val dArr = root.optJSONArray("devices")
            val devices = mutableListOf<DeviceRecord>()
            if (dArr != null) {
                for (i in 0 until dArr.length()) {
                    val d = dArr.getJSONObject(i)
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
            return ManifestResult(saves, devices)
        }

        fun encodeManifestJson(saves: List<RemoteSaveMeta>, devices: List<DeviceRecord>): String {
            val sArr = JSONArray()
            saves.forEach { s ->
                sArr.put(
                    JSONObject()
                        .put("save_key", s.saveKey)
                        .put("console_id", s.consoleId)
                        .put("game_name", s.gameName)
                        .put("rel_path", s.relPath)
                        .put("file_name", s.fileName)
                        .put("is_bundle", s.isBundle)
                        .put("sha256", s.sha256)
                        .put("size_bytes", s.sizeBytes)
                        .put("mtime_ms", s.mtimeMs)
                        .put("updated_at_ms", s.updatedAtMs)
                        .put("device_id", s.deviceId)
                        .put("device_name", s.deviceName)
                        .put("version", s.version)
                        .put("has_cover", s.hasCover)
                )
            }
            val dArr = JSONArray()
            devices.forEach { d ->
                dArr.put(
                    JSONObject()
                        .put("device_id", d.deviceId)
                        .put("device_name", d.deviceName)
                        .put("last_seen_ms", d.lastSeenMs)
                        .put("sync_count", d.syncCount)
                )
            }
            return JSONObject().put("saves", sArr).put("devices", dArr).toString(2)
        }

        fun upsertDevice(list: List<DeviceRecord>, deviceId: String, deviceName: String): List<DeviceRecord> {
            val prev = list.firstOrNull { it.deviceId == deviceId }
            val updated = DeviceRecord(
                deviceId = deviceId,
                deviceName = deviceName,
                lastSeenMs = System.currentTimeMillis(),
                syncCount = (prev?.syncCount ?: 0) + 1
            )
            return list.filterNot { it.deviceId == deviceId } + updated
        }
    }
}
