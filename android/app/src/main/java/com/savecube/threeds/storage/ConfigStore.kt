package com.savecube.threeds.storage

import android.content.Context
import android.os.Build
import com.savecube.threeds.model.CloudBackendType
import com.savecube.threeds.model.CloudConfig
import com.savecube.threeds.model.CustomScanPath
import com.savecube.threeds.model.LayoutMode
import com.savecube.threeds.model.SyncBaseline
import com.savecube.threeds.model.ThreeDsThemeId
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class ConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences("savecube_3ds_prefs", Context.MODE_PRIVATE)

    fun loadConfig(): CloudConfig {
        var deviceId = prefs.getString("device_id", null)
        if (deviceId.isNullOrBlank()) {
            deviceId = "dev_" + UUID.randomUUID().toString().replace("-", "").take(12)
            prefs.edit().putString("device_id", deviceId).apply()
        }
        val defaultDeviceName = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android Handheld"
        return CloudConfig(
            activeBackend = CloudBackendType.fromId(prefs.getString("active_backend", CloudBackendType.MY_SERVER.id) ?: CloudBackendType.MY_SERVER.id),
            serverUrl = prefs.getString("server_url", "") ?: "",
            serverToken = prefs.getString("server_token", "") ?: "",
            webDavUrl = prefs.getString("webdav_url", "") ?: "",
            webDavUser = prefs.getString("webdav_user", "") ?: "",
            webDavPassword = prefs.getString("webdav_password", "") ?: "",
            webDavBasePath = prefs.getString("webdav_base_path", "/SaveCube3DS") ?: "/SaveCube3DS",
            oneDriveClientId = prefs.getString("onedrive_client_id", "") ?: "",
            oneDriveAccessToken = prefs.getString("onedrive_access_token", "") ?: "",
            oneDriveRefreshToken = prefs.getString("onedrive_refresh_token", "") ?: "",
            oneDriveExpiresAtMs = prefs.getLong("onedrive_expires_at", 0L),
            oneDriveBasePath = prefs.getString("onedrive_base_path", "/SaveCube3DS") ?: "/SaveCube3DS",
            oneDriveAccountEmail = prefs.getString("onedrive_email", "") ?: "",
            deviceId = deviceId,
            deviceName = prefs.getString("device_name", defaultDeviceName) ?: defaultDeviceName,
            autoBackupBeforeOverwrite = prefs.getBoolean("auto_backup", true),
            skipOversizedOverMb = prefs.getInt("skip_oversized_mb", 80),
            syncOnlyPlayed = prefs.getBoolean("sync_only_played", true),
            showPrepackagedSaves = prefs.getBoolean("show_prepackaged", false)
        )
    }

    fun saveConfig(cfg: CloudConfig) {
        prefs.edit()
            .putString("active_backend", cfg.activeBackend.id)
            .putString("server_url", cfg.serverUrl.trim().trimEnd('/'))
            .putString("server_token", cfg.serverToken.trim())
            .putString("webdav_url", cfg.webDavUrl.trim().trimEnd('/'))
            .putString("webdav_user", cfg.webDavUser.trim())
            .putString("webdav_password", cfg.webDavPassword)
            .putString("webdav_base_path", cfg.webDavBasePath.trim().ifEmpty { "/SaveCube3DS" })
            .putString("onedrive_client_id", cfg.oneDriveClientId.trim())
            .putString("onedrive_access_token", cfg.oneDriveAccessToken)
            .putString("onedrive_refresh_token", cfg.oneDriveRefreshToken)
            .putLong("onedrive_expires_at", cfg.oneDriveExpiresAtMs)
            .putString("onedrive_base_path", cfg.oneDriveBasePath.trim().ifEmpty { "/SaveCube3DS" })
            .putString("onedrive_email", cfg.oneDriveAccountEmail)
            .putString("device_id", cfg.deviceId)
            .putString("device_name", cfg.deviceName.trim().ifEmpty { "Android Handheld" })
            .putBoolean("auto_backup", cfg.autoBackupBeforeOverwrite)
            .putInt("skip_oversized_mb", cfg.skipOversizedOverMb)
            .putBoolean("sync_only_played", cfg.syncOnlyPlayed)
            .putBoolean("show_prepackaged", cfg.showPrepackagedSaves)
            .apply()
    }

    fun loadPlayedOverrides(): Map<String, Boolean> {
        val raw = prefs.getString("played_overrides", null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, Boolean>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optBoolean(k, true)
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun setPlayedOverride(saveKey: String, isPlayed: Boolean) {
        val cur = loadPlayedOverrides().toMutableMap()
        cur[saveKey] = isPlayed
        val obj = JSONObject()
        cur.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("played_overrides", obj.toString()).apply()
    }

    fun loadTheme(): ThreeDsThemeId =
        ThreeDsThemeId.fromId(prefs.getString("theme_id", ThreeDsThemeId.ANIMAL_BREEZE.id) ?: ThreeDsThemeId.ANIMAL_BREEZE.id)

    fun saveTheme(theme: ThreeDsThemeId) {
        prefs.edit().putString("theme_id", theme.id).apply()
    }

    fun loadLayoutMode(): LayoutMode =
        LayoutMode.fromId(prefs.getString("layout_mode", LayoutMode.AUTO.id) ?: LayoutMode.AUTO.id)

    fun saveLayoutMode(mode: LayoutMode) {
        prefs.edit().putString("layout_mode", mode.id).apply()
    }

    fun loadGridDensity(): Int = prefs.getInt("grid_density", 2).coerceIn(1, 4)

    fun saveGridDensity(density: Int) {
        prefs.edit().putInt("grid_density", density.coerceIn(1, 4)).apply()
    }

    fun loadCustomPaths(): List<CustomScanPath> {
        val raw = prefs.getString("custom_scan_paths", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                CustomScanPath(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    consoleId = obj.optString("consoleId", "CUSTOM"),
                    label = obj.optString("label", "自定义"),
                    path = obj.optString("path", ""),
                    isDirectoryPerGame = obj.optBoolean("isDirectoryPerGame", false)
                )
            }.filter { it.path.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun saveCustomPaths(paths: List<CustomScanPath>) {
        val arr = JSONArray()
        paths.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("consoleId", p.consoleId)
                    .put("label", p.label)
                    .put("path", p.path)
                    .put("isDirectoryPerGame", p.isDirectoryPerGame)
            )
        }
        prefs.edit().putString("custom_scan_paths", arr.toString()).apply()
    }

    fun loadBaselines(backend: CloudBackendType): Map<String, SyncBaseline> {
        val raw = prefs.getString("baselines_${backend.id}", null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, SyncBaseline>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val item = obj.getJSONObject(k)
                map[k] = SyncBaseline(
                    saveKey = k,
                    lastSha256 = item.optString("sha", ""),
                    lastLocalMtimeMs = item.optLong("lm", 0L),
                    lastRemoteMtimeMs = item.optLong("rm", 0L),
                    lastSyncedAtMs = item.optLong("at", 0L)
                )
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun saveBaseline(backend: CloudBackendType, baseline: SyncBaseline) {
        val current = loadBaselines(backend).toMutableMap()
        current[baseline.saveKey] = baseline
        val obj = JSONObject()
        current.forEach { (k, v) ->
            obj.put(
                k,
                JSONObject()
                    .put("sha", v.lastSha256)
                    .put("lm", v.lastLocalMtimeMs)
                    .put("rm", v.lastRemoteMtimeMs)
                    .put("at", v.lastSyncedAtMs)
            )
        }
        prefs.edit().putString("baselines_${backend.id}", obj.toString()).apply()
    }

    fun clearBaselines(backend: CloudBackendType) {
        prefs.edit().remove("baselines_${backend.id}").apply()
    }
}
