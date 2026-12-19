package com.savecube.threeds.sync

import com.savecube.threeds.model.CloudBackendType
import com.savecube.threeds.model.CloudConfig
import com.savecube.threeds.model.CloudHealthInfo
import com.savecube.threeds.model.LocalSaveInfo
import com.savecube.threeds.model.OneDriveDeviceCodeInfo
import com.savecube.threeds.model.RemoteSaveMeta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLEncoder

/**
 * Microsoft OneDrive Graph API Backend.
 * Supports:
 * - OAuth 2.0 Device Code Flow (ideal for handhelds without needing custom redirect servers!)
 * - Automatic Refresh Token renewal
 * - Small file PUT (<4MB) AND Upload Session chunked upload (>=4MB)
 * - JSON Manifest index under <basePath>/_savecube_manifest.json
 */
class OneDriveBackend(
    private var config: CloudConfig,
    private val onConfigUpdated: (CloudConfig) -> Unit,
    private val client: OkHttpClient = MyServerBackend.defaultHttpClient()
) : CloudBackend {

    override val backendType: CloudBackendType = CloudBackendType.ONEDRIVE

    private fun basePathClean(): String =
        config.oneDriveBasePath.trim().trim('/').ifEmpty { "SaveCube3DS" }

    private fun encodePath(relPath: String): String =
        relPath.split('/').filter { it.isNotBlank() }
            .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    private fun graphItemUrl(relPath: String, suffix: String): String {
        val full = "${basePathClean()}/${relPath.trimStart('/')}"
        return "https://graph.microsoft.com/v1.0/me/drive/root:/${encodePath(full)}:$suffix"
    }

    private fun ensureValidToken(): String {
        val now = System.currentTimeMillis()
        if (config.oneDriveAccessToken.isNotBlank() &&
            (config.oneDriveExpiresAtMs == 0L || now < config.oneDriveExpiresAtMs - 60_000L)
        ) {
            return config.oneDriveAccessToken
        }
        if (config.oneDriveRefreshToken.isNotBlank() && config.oneDriveClientId.isNotBlank()) {
            val form = FormBody.Builder()
                .add("client_id", config.oneDriveClientId)
                .add("grant_type", "refresh_token")
                .add("refresh_token", config.oneDriveRefreshToken)
                .add("scope", SCOPES)
                .build()
            val req = Request.Builder()
                .url("https://login.microsoftonline.com/common/oauth2/v2.0/token")
                .post(form)
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("OneDrive 令牌刷新失败，请重新登录")
                }
                val j = JSONObject(body)
                val access = j.getString("access_token")
                val refresh = j.optString("refresh_token", config.oneDriveRefreshToken)
                val expiresIn = j.optLong("expires_in", 3600L)
                config = config.copy(
                    oneDriveAccessToken = access,
                    oneDriveRefreshToken = refresh,
                    oneDriveExpiresAtMs = System.currentTimeMillis() + expiresIn * 1000L
                )
                onConfigUpdated(config)
                return access
            }
        }
        throw IllegalStateException("尚未连接 OneDrive 账号，请在云端设置中完成授权")
    }

    override suspend fun testConnection(): CloudHealthInfo = withContext(Dispatchers.IO) {
        if (config.oneDriveAccessToken.isBlank() && config.oneDriveRefreshToken.isBlank()) {
            return@withContext CloudHealthInfo(false, backendType, "未授权 OneDrive，请点击登录")
        }
        val t0 = System.currentTimeMillis()
        runCatching {
            val token = ensureValidToken()
            val req = Request.Builder()
                .url("https://graph.microsoft.com/v1.0/me/drive")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val latency = System.currentTimeMillis() - t0
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext CloudHealthInfo(false, backendType, "OneDrive 连接失败 HTTP ${resp.code}", latency)
                }
                val j = JSONObject(body)
                val quota = j.optJSONObject("quota")
                val owner = j.optJSONObject("owner")?.optJSONObject("user")?.optString("displayName").orEmpty()
                val manifest = runCatching { fetchManifestInternal(token) }.getOrNull()
                CloudHealthInfo(
                    connected = true,
                    backend = backendType,
                    message = if (owner.isNotBlank()) "OneDrive ($owner)" else "OneDrive 已连接",
                    latencyMs = latency,
                    remoteSaveCount = manifest?.saves?.size ?: 0,
                    usedBytes = quota?.optLong("used", 0L) ?: 0L,
                    freeBytes = quota?.optLong("remaining", 0L) ?: 0L
                )
            }
        }.getOrElse { e ->
            CloudHealthInfo(false, backendType, e.message?.take(48) ?: "OneDrive 连接错误")
        }
    }

    private fun fetchManifestInternal(token: String): ManifestResult {
        val req = Request.Builder()
            .url(graphItemUrl("_savecube_manifest.json", "/content"))
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return ManifestResult(emptyList(), emptyList())
            if (!resp.isSuccessful) throw IllegalStateException("OneDrive 读取索引失败 HTTP ${resp.code}")
            return WebDavBackend.parseManifestJson(resp.body?.string().orEmpty())
        }
    }

    private fun saveManifestInternal(token: String, saves: List<RemoteSaveMeta>, devices: List<com.savecube.threeds.model.DeviceRecord>) {
        val json = WebDavBackend.encodeManifestJson(saves, devices)
        val req = Request.Builder()
            .url(graphItemUrl("_savecube_manifest.json", "/content"))
            .header("Authorization", "Bearer $token")
            .put(json.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("OneDrive 更新索引失败 HTTP ${resp.code}")
        }
    }

    private fun blobRelPath(saveKey: String): String {
        val console = saveKey.substringBefore('/', "RETRO")
        val safeName = saveKey.replace('/', '_')
        return "files/$console/$safeName"
    }

    private fun coverRelPath(saveKey: String): String {
        val safeName = saveKey.replace('/', '_') + ".jpg"
        return "covers/$safeName"
    }

    override suspend fun fetchManifest(): ManifestResult = withContext(Dispatchers.IO) {
        val token = ensureValidToken()
        fetchManifestInternal(token)
    }

    override suspend fun uploadSave(
        local: LocalSaveInfo,
        payloadFile: File,
        payloadSha256: String
    ): RemoteSaveMeta = withContext(Dispatchers.IO) {
        val token = ensureValidToken()
        val rel = blobRelPath(local.saveKey)
        if (payloadFile.length() < 4L * 1024 * 1024) {
            val req = Request.Builder()
                .url(graphItemUrl(rel, "/content"))
                .header("Authorization", "Bearer $token")
                .put(payloadFile.asRequestBody("application/octet-stream".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("OneDrive 上传失败 HTTP ${resp.code}")
            }
        } else {
            uploadLargeFileSession(token, rel, payloadFile)
        }

        val current = runCatching { fetchManifestInternal(token) }.getOrDefault(ManifestResult(emptyList(), emptyList()))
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
        val updatedDevices = WebDavBackend.upsertDevice(current.devices, config.deviceId, config.deviceName)
        saveManifestInternal(token, updatedSaves, updatedDevices)
        meta
    }

    private fun uploadLargeFileSession(token: String, rel: String, file: File) {
        val createBody = JSONObject()
            .put("item", JSONObject().put("@microsoft.graph.conflictBehavior", "replace"))
            .toString()
        val createReq = Request.Builder()
            .url(graphItemUrl(rel, "/createUploadSession"))
            .header("Authorization", "Bearer $token")
            .post(createBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        val uploadUrl = client.newCall(createReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("OneDrive 分片会话失败 HTTP ${resp.code}")
            JSONObject(body).getString("uploadUrl")
        }

        val total = file.length()
        val chunkSize = 3_276_800 // 3.125 MiB (multiple of 320 KiB as required by Graph)
        val buf = ByteArray(chunkSize)
        FileInputStream(file).use { fis ->
            var offset = 0L
            while (offset < total) {
                val read = fis.read(buf)
                if (read <= 0) break
                val end = offset + read - 1
                val chunkReq = Request.Builder()
                    .url(uploadUrl)
                    .header("Content-Range", "bytes $offset-$end/$total")
                    .put(buf.copyOf(read).toRequestBody("application/octet-stream".toMediaType()))
                    .build()
                client.newCall(chunkReq).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 202) {
                        throw IllegalStateException("OneDrive 分片上传失败 HTTP ${resp.code}")
                    }
                }
                offset += read
            }
        }
    }

    override suspend fun downloadSave(saveKey: String, destFile: File, version: Int?): RemoteSaveMeta? =
        withContext(Dispatchers.IO) {
            val token = ensureValidToken()
            val req = Request.Builder()
                .url(graphItemUrl(blobRelPath(saveKey), "/content"))
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("OneDrive 下载失败 HTTP ${resp.code}")
                destFile.parentFile?.mkdirs()
                resp.body?.byteStream()?.use { inp ->
                    FileOutputStream(destFile).use { out -> inp.copyTo(out, 65536) }
                }
            }
            val manifest = runCatching { fetchManifestInternal(token) }.getOrNull()
            manifest?.saves?.firstOrNull { it.saveKey == saveKey }
        }

    override suspend fun deleteSave(saveKey: String): Boolean = withContext(Dispatchers.IO) {
        val token = ensureValidToken()
        val req = Request.Builder()
            .url(graphItemUrl(blobRelPath(saveKey), ""))
            .header("Authorization", "Bearer $token")
            .delete()
            .build()
        val ok = client.newCall(req).execute().use { it.isSuccessful || it.code == 404 }
        if (ok) {
            val current = runCatching { fetchManifestInternal(token) }.getOrDefault(ManifestResult(emptyList(), emptyList()))
            saveManifestInternal(token, current.saves.filterNot { it.saveKey == saveKey }, current.devices)
        }
        ok
    }

    override suspend fun uploadCover(saveKey: String, jpegFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val token = ensureValidToken()
            val req = Request.Builder()
                .url(graphItemUrl(coverRelPath(saveKey), "/content"))
                .header("Authorization", "Bearer $token")
                .put(jpegFile.asRequestBody("image/jpeg".toMediaType()))
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    override suspend fun downloadCover(saveKey: String, destFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val token = ensureValidToken()
            val req = Request.Builder()
                .url(graphItemUrl(coverRelPath(saveKey), "/content"))
                .header("Authorization", "Bearer $token")
                .get()
                .build()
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
        const val SCOPES = "Files.ReadWrite offline_access User.Read"

        suspend fun requestDeviceCode(
            clientId: String,
            client: OkHttpClient = MyServerBackend.defaultHttpClient()
        ): OneDriveDeviceCodeInfo = withContext(Dispatchers.IO) {
            val form = FormBody.Builder()
                .add("client_id", clientId.trim())
                .add("scope", SCOPES)
                .build()
            val req = Request.Builder()
                .url("https://login.microsoftonline.com/common/oauth2/v2.0/devicecode")
                .post(form)
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = runCatching { JSONObject(body).optString("error_description", body) }.getOrDefault(body)
                    throw IllegalStateException("获取设备登录码失败: $err")
                }
                val j = JSONObject(body)
                OneDriveDeviceCodeInfo(
                    deviceCode = j.getString("device_code"),
                    userCode = j.getString("user_code"),
                    verificationUri = j.optString("verification_uri", "https://microsoft.com/devicelogin"),
                    expiresInSec = j.optInt("expires_in", 900),
                    intervalSec = j.optInt("interval", 5),
                    message = j.optString("message", "")
                )
            }
        }

        suspend fun pollDeviceCodeToken(
            clientId: String,
            deviceCode: String,
            client: OkHttpClient = MyServerBackend.defaultHttpClient()
        ): Triple<String, String, Long>? = withContext(Dispatchers.IO) {
            val form = FormBody.Builder()
                .add("client_id", clientId.trim())
                .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                .add("device_code", deviceCode)
                .build()
            val req = Request.Builder()
                .url("https://login.microsoftonline.com/common/oauth2/v2.0/token")
                .post(form)
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val j = JSONObject(body)
                if (resp.isSuccessful) {
                    val access = j.getString("access_token")
                    val refresh = j.optString("refresh_token", "")
                    val expiresAt = System.currentTimeMillis() + j.optLong("expires_in", 3600L) * 1000L
                    return@withContext Triple(access, refresh, expiresAt)
                }
                val err = j.optString("error", "")
                if (err == "authorization_pending" || err == "slow_down") {
                    return@withContext null
                }
                throw IllegalStateException(j.optString("error_description", "授权失败: $err"))
            }
        }
    }
}
