package com.savecube.threeds.sync

import com.savecube.threeds.model.CloudBackendType
import com.savecube.threeds.model.CloudHealthInfo
import com.savecube.threeds.model.DeviceRecord
import com.savecube.threeds.model.LocalSaveInfo
import com.savecube.threeds.model.RemoteSaveMeta
import com.savecube.threeds.model.SaveVersionInfo
import java.io.File

data class ManifestResult(
    val saves: List<RemoteSaveMeta>,
    val devices: List<DeviceRecord>
)

interface CloudBackend {
    val backendType: CloudBackendType
    suspend fun testConnection(): CloudHealthInfo
    suspend fun fetchManifest(): ManifestResult
    suspend fun uploadSave(local: LocalSaveInfo, payloadFile: File, payloadSha256: String): RemoteSaveMeta
    suspend fun downloadSave(saveKey: String, destFile: File, version: Int? = null): RemoteSaveMeta?
    suspend fun deleteSave(saveKey: String): Boolean
    suspend fun listVersions(saveKey: String): List<SaveVersionInfo> = emptyList()
    suspend fun restoreVersion(saveKey: String, version: Int): Boolean = false
    suspend fun uploadCover(saveKey: String, jpegFile: File): Boolean = false
    suspend fun downloadCover(saveKey: String, destFile: File): Boolean = false
    fun cancelAllRequests() {}
}
