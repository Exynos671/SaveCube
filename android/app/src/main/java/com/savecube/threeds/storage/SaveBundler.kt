package com.savecube.threeds.storage

import android.os.Environment
import com.savecube.threeds.model.LocalBackupInfo
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object SaveBundler {
    private val HEX = "0123456789abcdef".toCharArray()

    fun sha256File(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(65536)
        FileInputStream(file).use { fis ->
            while (true) {
                val n = fis.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return toHex(md.digest())
    }

    /**
     * Checks if a save file is empty or completely blank (all 0x00 or all 0xFF in the first 4KB + tail).
     */
    fun isBlankOrEmptyFile(file: File): Boolean {
        val len = file.length()
        if (len <= 0L) return true
        return runCatching {
            val sampleLen = len.coerceAtMost(4096L).toInt()
            val buf = ByteArray(sampleLen)
            FileInputStream(file).use { fis ->
                val read = fis.read(buf)
                if (read <= 0) return true
                val first = buf[0]
                if (first != 0.toByte() && first != 0xFF.toByte()) return false
                for (i in 1 until read) {
                    if (buf[i] != first) return false
                }
                true
            }
        }.getOrDefault(false)
    }

    fun sha256Directory(dir: File): Triple<String, Long, Int> {
        val files = collectFilesSorted(dir)
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(65536)
        var totalSize = 0L
        val basePath = dir.absolutePath.trimEnd('/') + "/"
        for (f in files) {
            val rel = f.absolutePath.removePrefix(basePath).replace('\\', '/')
            md.update(rel.toByteArray(Charsets.UTF_8))
            md.update(0)
            totalSize += f.length()
            FileInputStream(f).use { fis ->
                while (true) {
                    val n = fis.read(buf)
                    if (n <= 0) break
                    md.update(buf, 0, n)
                }
            }
            md.update(0)
        }
        return Triple(toHex(md.digest()), totalSize, files.size)
    }

    fun collectFilesSorted(dir: File): List<File> {
        val out = mutableListOf<File>()
        fun walk(cur: File) {
            val children = cur.listFiles()?.sortedBy { it.name } ?: return
            for (c in children) {
                if (c.isDirectory) {
                    walk(c)
                } else if (c.isFile && c.name != ".nomedia") {
                    out.add(c)
                }
            }
        }
        walk(dir)
        return out
    }

    fun zipDirectoryToTemp(sourceDir: File, cacheDir: File): Pair<File, String> {
        val outFile = File(cacheDir, "bundle_${System.nanoTime()}.zip")
        val files = collectFilesSorted(sourceDir)
        val basePath = sourceDir.absolutePath.trimEnd('/') + "/"
        ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
            val buf = ByteArray(65536)
            for (f in files) {
                val rel = f.absolutePath.removePrefix(basePath).replace('\\', '/')
                val entry = ZipEntry(rel)
                entry.time = f.lastModified()
                zos.putNextEntry(entry)
                BufferedInputStream(FileInputStream(f)).use { bis ->
                    while (true) {
                        val n = bis.read(buf)
                        if (n <= 0) break
                        zos.write(buf, 0, n)
                    }
                }
                zos.closeEntry()
            }
        }
        return outFile to sha256File(outFile)
    }

    fun unzipBundleIntoDirectory(zipFile: File, targetDir: File) {
        val parent = targetDir.parentFile ?: throw IllegalStateException("Invalid target dir")
        parent.mkdirs()
        val stageDir = File(parent, ".stage_${targetDir.name}_${System.currentTimeMillis()}")
        stageDir.mkdirs()
        try {
            val canonicalStage = stageDir.canonicalPath + File.separator
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                val buf = ByteArray(65536)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val dest = File(stageDir, entry.name)
                    val canonicalDest = dest.canonicalPath
                    if (!canonicalDest.startsWith(canonicalStage)) {
                        throw SecurityException("Zip traversal blocked: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        dest.mkdirs()
                    } else {
                        dest.parentFile?.mkdirs()
                        BufferedOutputStream(FileOutputStream(dest)).use { bos ->
                            while (true) {
                                val n = zis.read(buf)
                                if (n <= 0) break
                                bos.write(buf, 0, n)
                            }
                        }
                        if (entry.time > 0) {
                            dest.setLastModified(entry.time)
                        }
                    }
                    zis.closeEntry()
                }
            }
            if (targetDir.exists()) {
                targetDir.deleteRecursively()
            }
            if (!stageDir.renameTo(targetDir)) {
                stageDir.copyRecursively(targetDir, overwrite = true)
                stageDir.deleteRecursively()
            }
        } catch (e: Exception) {
            stageDir.deleteRecursively()
            throw e
        }
    }

    fun safeBackupPrefix(gameName: String): String =
        gameName.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(48)

    fun createSafetyBackup(target: File, consoleId: String, gameName: String): File? {
        if (!target.exists()) return null
        return runCatching {
            val root = File(Environment.getExternalStorageDirectory(), "SaveCubeBackups/$consoleId")
            root.mkdirs()
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safeName = safeBackupPrefix(gameName)
            if (target.isDirectory) {
                File(root, "${safeName}_$stamp").also {
                    target.copyRecursively(it, overwrite = true)
                }
            } else {
                val ext = target.extension.takeIf { it.isNotEmpty() }?.let { ".$it" } ?: ""
                File(root, "${safeName}_$stamp$ext").also {
                    target.copyTo(it, overwrite = true)
                }
            }
        }.getOrNull()
    }

    fun listSafetyBackups(consoleId: String, gameName: String): List<LocalBackupInfo> {
        val root = File(Environment.getExternalStorageDirectory(), "SaveCubeBackups/$consoleId")
        if (!root.isDirectory) return emptyList()
        val prefix = safeBackupPrefix(gameName) + "_"
        return root.listFiles()
            ?.filter { it.name.startsWith(prefix) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { f ->
                val size = if (f.isDirectory) collectFilesSorted(f).sumOf { it.length() } else f.length()
                LocalBackupInfo(
                    filePath = f.absolutePath,
                    displayName = f.name.removePrefix(prefix),
                    createdAtMs = f.lastModified(),
                    sizeBytes = size,
                    isDirectory = f.isDirectory
                )
            }
            .orEmpty()
    }

    fun restoreSafetyBackup(backupPath: String, targetPath: String, isBundle: Boolean) {
        val src = File(backupPath)
        val dst = File(targetPath)
        if (!src.exists()) throw IllegalStateException("本地备份文件不存在")
        if (isBundle || src.isDirectory) {
            if (dst.exists()) dst.deleteRecursively()
            dst.mkdirs()
            src.copyRecursively(dst, overwrite = true)
        } else {
            dst.parentFile?.mkdirs()
            src.copyTo(dst, overwrite = true)
            dst.setLastModified(System.currentTimeMillis())
        }
    }

    private fun toHex(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX[v ushr 4]
            out[i * 2 + 1] = HEX[v and 0x0F]
        }
        return String(out)
    }
}
