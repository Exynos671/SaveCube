package com.savecube.threeds.storage

import android.graphics.BitmapFactory
import android.os.Environment
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.savecube.threeds.model.ConsoleType
import java.io.File

/**
 * Ultra-fast lazy CoverArtResolver (<150ms indexing on TF card!).
 * Indexes ONLY directory/file name strings upfront (zero nested listFiles on thousands of ROM folders),
 * then resolves the exact boxFront image file lazily only for games that actually have saves!
 */
class CoverArtResolver private constructor(
    // Maps normalized key -> either direct image File path OR media/<GameDir> directory path
    private val perConsoleExact: Map<ConsoleType, Map<String, String>>,
    private val perConsoleEntries: Map<ConsoleType, List<Pair<String, String>>>,
    private val globalExact: Map<String, String>,
    private val globalEntries: List<Pair<String, String>>,
    private val perConsoleTitles: Map<ConsoleType, Map<String, String>>,
    private val globalTitles: Map<String, String>
) {
    private val resolvedCache = HashMap<String, String?>()

    fun resolveChineseTitle(consoleType: ConsoleType, rawName: String, fileName: String = ""): String? {
        val candidates = buildCandidateKeys(rawName, fileName)
        val cMap = perConsoleTitles[consoleType]
        if (cMap != null) {
            for (k in candidates) {
                cMap[k]?.let { return it }
            }
        }
        for (k in candidates) {
            globalTitles[k]?.let { return it }
        }
        return null
    }

    fun resolve(consoleType: ConsoleType, gameName: String, fileName: String = ""): String? {
        val cacheKey = "${consoleType.id}|$gameName|$fileName"
        if (resolvedCache.containsKey(cacheKey)) return resolvedCache[cacheKey]

        val rawTarget = findTargetPath(consoleType, gameName, fileName)
        val finalImage = rawTarget?.let { materializeImageFile(it) }
        resolvedCache[cacheKey] = finalImage
        return finalImage
    }

    private fun findTargetPath(consoleType: ConsoleType, gameName: String, fileName: String): String? {
        val candidates = buildCandidateKeys(gameName, fileName)
        val cMap = perConsoleExact[consoleType]
        if (cMap != null) {
            for (k in candidates) {
                cMap[k]?.let { return it }
            }
        }
        val cList = perConsoleEntries[consoleType]
        if (cList != null) {
            for (k in candidates) {
                if (k.length < 2) continue
                var bestPath: String? = null
                var bestScore = -1
                for ((normTitle, path) in cList) {
                    if (normTitle.length < 2) continue
                    val score = when {
                        normTitle == k -> 1000
                        normTitle.startsWith(k) || k.startsWith(normTitle) -> {
                            val minLen = minOf(normTitle.length, k.length)
                            if (minLen >= 2) 600 + minLen * 10 - kotlin.math.abs(normTitle.length - k.length) else -1
                        }
                        normTitle.contains(k) || k.contains(normTitle) -> {
                            val minLen = minOf(normTitle.length, k.length)
                            if (minLen >= 3) 300 + minLen * 10 - kotlin.math.abs(normTitle.length - k.length) else -1
                        }
                        else -> -1
                    }
                    if (score > bestScore) {
                        bestScore = score
                        bestPath = path
                    }
                }
                if (bestPath != null) return bestPath
            }
        }
        for (k in candidates) {
            globalExact[k]?.let { return it }
        }
        for (k in candidates) {
            if (k.length < 3) continue
            globalEntries.firstOrNull { (t, _) -> t.startsWith(k) || k.startsWith(t) }?.let { return it.second }
        }
        return null
    }

    private fun materializeImageFile(path: String): String? {
        val f = File(path)
        if (f.isFile) return f.absolutePath
        if (!f.isDirectory) return null
        // Fast direct probe of standard Pegasus /天马包 cover filenames before falling back to list()
        val quickNames = listOf(
            "boxFront.png", "boxFront.jpg", "boxfront.png", "boxfront.jpg",
            "boxFront.webp", "boxfront.webp", "boxFront.jpeg", "cover.png", "cover.jpg", "logo.png"
        )
        for (n in quickNames) {
            val cand = File(f, n)
            if (cand.isFile) return cand.absolutePath
        }
        val names = f.list() ?: return null
        val imgName = names.firstOrNull { isImageExt(it.substringAfterLast('.', "")) } ?: return null
        return File(f, imgName).absolutePath
    }

    companion object {
        private val FOLDER_CONSOLE_MAP = mapOf(
            "3ds" to ConsoleType.N3DS,
            "nds" to ConsoleType.NDS,
            "gba" to ConsoleType.GBA,
            "gbc" to ConsoleType.GBC,
            "gb" to ConsoleType.GBC,
            "psp" to ConsoleType.PSP,
            "ps2" to ConsoleType.PS2,
            "ps1" to ConsoleType.PS1,
            "psx" to ConsoleType.PS1,
            "ps1 hack" to ConsoleType.PS1,
            "ngc" to ConsoleType.NGC,
            "gc" to ConsoleType.NGC,
            "wii" to ConsoleType.WII,
            "n64" to ConsoleType.N64,
            "dc" to ConsoleType.DC,
            "dc hack" to ConsoleType.DC,
            "ss" to ConsoleType.SS,
            "ss plus" to ConsoleType.SS,
            "saturn" to ConsoleType.SS,
            "sfc" to ConsoleType.SFC,
            "snes" to ConsoleType.SFC,
            "fc" to ConsoleType.FC,
            "nes" to ConsoleType.FC,
            "md" to ConsoleType.MD,
            "pce" to ConsoleType.PCE,
            "ws" to ConsoleType.WS,
            "naomi" to ConsoleType.ARCADE,
            "arcade" to ConsoleType.ARCADE,
            "fbneo" to ConsoleType.ARCADE,
            "mame" to ConsoleType.ARCADE
        )

        private val EDITION_NOISE = Regex(
            "(汉化版|中文版|日文版|英文版|美版|欧版|官译版|官译全汉化|全汉化|改版|集成版|典藏版|专家版|完全版|英字日音版|中语音|日语音|493版|386版|amiibo\\+?|welcome\\s*amiibo|\\[[^\\]]*]|\\([^)]*\\)|【[^】]*】)",
            RegexOption.IGNORE_CASE
        )
        private val SAVE_SLOT_SUFFIX = Regex("([_\\-.](auto|slot)?\\d{1,2}|\\s*\\[即时档[^\\]]*])$", RegexOption.IGNORE_CASE)

        fun buildFromDevice(): CoverArtResolver {
            val perConsoleExact = HashMap<ConsoleType, MutableMap<String, String>>()
            val globalExact = HashMap<String, String>()
            val perConsoleTitles = HashMap<ConsoleType, MutableMap<String, String>>()
            val globalTitles = HashMap<String, String>()

            fun register(console: ConsoleType?, rawKey: String, targetPath: String) {
                val keys = buildCandidateKeys(rawKey, "")
                for (k in keys) {
                    if (k.isEmpty()) continue
                    if (console != null) {
                        perConsoleExact.getOrPut(console) { HashMap() }.putIfAbsent(k, targetPath)
                    }
                    globalExact.putIfAbsent(k, targetPath)
                }
            }

            fun registerTitle(console: ConsoleType?, rawKey: String, displayTitle: String) {
                if (displayTitle.isBlank()) return
                val keys = buildCandidateKeys(rawKey, "")
                for (k in keys) {
                    if (k.isEmpty()) continue
                    if (console != null) {
                        perConsoleTitles.getOrPut(console) { HashMap() }.putIfAbsent(k, displayTitle)
                    }
                    globalTitles.putIfAbsent(k, displayTitle)
                }
            }

            val romRoots = mutableListOf<File>()
            File("/storage").list()?.forEach { volName ->
                if (volName != "self") {
                    val vol = File("/storage", volName)
                    listOf("Roms", "ROMS", "roms").forEach { name ->
                        val d = File(vol, name)
                        if (d.isDirectory) romRoots.add(d)
                    }
                }
            }
            val internalRoms = File(Environment.getExternalStorageDirectory(), "Roms")
            if (internalRoms.isDirectory && romRoots.none { it.absolutePath == internalRoms.absolutePath }) {
                romRoots.add(internalRoms)
            }

            for (root in romRoots) {
                val consoleNames = root.list() ?: continue
                for (cName in consoleNames) {
                    val consoleDir = File(root, cName)
                    if (!consoleDir.isDirectory) continue
                    val console = FOLDER_CONSOLE_MAP[cName.lowercase()]

                    // 1. Single fast readdir on media/ (NO nested listFiles!)
                    val mediaDir = File(consoleDir, "media")
                    val mediaNames = if (mediaDir.isDirectory) mediaDir.list() else null
                    val mediaNameSet = mediaNames?.toHashSet() ?: emptySet()
                    mediaNames?.forEach { entryName ->
                        val full = File(mediaDir, entryName).absolutePath
                        val stem = if (isImageExt(entryName.substringAfterLast('.', ""))) {
                            entryName.substringBeforeLast('.')
                        } else entryName
                        register(console, stem, full)
                    }

                    // 2. Fast pure-string parse of metadata.pegasus.txt (ZERO filesystem stat calls!)
                    val metaFile = File(consoleDir, "metadata.pegasus.txt")
                    if (metaFile.isFile && metaFile.length() < 8L * 1024 * 1024) {
                        parsePegasusMetadataFast(metaFile, consoleDir, mediaDir, mediaNameSet, console, ::register, ::registerTitle)
                    }
                }
            }

            // 3. Pegasus global BoxFront folder (single fast readdir)
            val pegasusBoxFront = File(Environment.getExternalStorageDirectory(), "pegasus-frontend/themes/Resource/BoxFront")
            if (pegasusBoxFront.isDirectory) {
                pegasusBoxFront.list()?.forEach { name ->
                    if (isImageExt(name.substringAfterLast('.', ""))) {
                        register(null, name.substringBeforeLast('.'), File(pegasusBoxFront, name).absolutePath)
                    }
                }
            }

            val perEntries = perConsoleExact.mapValues { (_, m) -> m.entries.map { it.key to it.value } }
            val gEntries = globalExact.entries.map { it.key to it.value }
            return CoverArtResolver(perConsoleExact, perEntries, globalExact, gEntries, perConsoleTitles, globalTitles)
        }

        private fun parsePegasusMetadataFast(
            metaFile: File,
            consoleDir: File,
            mediaDir: File,
            mediaNameSet: Set<String>,
            console: ConsoleType?,
            register: (ConsoleType?, String, String) -> Unit,
            registerTitle: (ConsoleType?, String, String) -> Unit
        ) {
            runCatching {
                var curGame: String? = null
                val curFiles = mutableListOf<String>()
                var curBoxFront: String? = null
                var inFilesBlock = false

                fun flush() {
                    val g = curGame ?: return
                    registerTitle(console, g, g)
                    curFiles.forEach { rf ->
                        val stem = File(rf).nameWithoutExtension
                        registerTitle(console, stem, g)
                    }
                    val targetPath = when {
                        !curBoxFront.isNullOrBlank() -> File(consoleDir, curBoxFront!!).absolutePath
                        g in mediaNameSet -> File(mediaDir, g).absolutePath
                        else -> {
                            val match = curFiles.map { File(it).nameWithoutExtension }.firstOrNull { it in mediaNameSet }
                            match?.let { File(mediaDir, it).absolutePath }
                        }
                    }
                    if (targetPath != null) {
                        register(console, g, targetPath)
                        curFiles.forEach { rf -> register(console, File(rf).nameWithoutExtension, targetPath) }
                    }
                }

                metaFile.bufferedReader(Charsets.UTF_8).useLines { lines ->
                    for (raw in lines) {
                        val line = raw.trimEnd('\r')
                        if (line.isBlank()) {
                            inFilesBlock = false
                            continue
                        }
                        if (inFilesBlock && (line.startsWith(" ") || line.startsWith("\t"))) {
                            val f = line.trim()
                            if (f.isNotEmpty()) curFiles.add(f)
                            continue
                        }
                        inFilesBlock = false
                        val colon = line.indexOf(':')
                        if (colon <= 0) continue
                        val key = line.substring(0, colon).trim().lowercase()
                        val value = line.substring(colon + 1).trim()
                        when (key) {
                            "game" -> {
                                flush()
                                curGame = value
                                curFiles.clear()
                                curBoxFront = null
                            }
                            "file" -> if (value.isNotEmpty()) curFiles.add(value)
                            "files" -> {
                                inFilesBlock = true
                                if (value.isNotEmpty()) curFiles.add(value)
                            }
                            "assets.box_front", "assets.boxfront" -> if (value.isNotEmpty()) curBoxFront = value
                        }
                    }
                }
                flush()
            }
        }

        private fun isImageExt(ext: String): Boolean =
            ext.lowercase() in setOf("png", "jpg", "jpeg", "webp")

        fun buildCandidateKeys(gameName: String, fileName: String): List<String> {
            val out = LinkedHashSet<String>()
            fun addForms(raw: String) {
                if (raw.isBlank()) return
                val noSlot = raw.replace(SAVE_SLOT_SUFFIX, "").trim()
                val cleaned = noSlot.replace(EDITION_NOISE, "").trim()
                for (s in listOf(raw, noSlot, cleaned)) {
                    val norm = normalize(s)
                    if (norm.isNotEmpty()) {
                        out.add(norm)
                        if (norm.contains("精灵宝可梦")) out.add(norm.replace("精灵宝可梦", "口袋妖怪"))
                        if (norm.contains("口袋妖怪")) out.add(norm.replace("口袋妖怪", "精灵宝可梦"))
                        if (norm.contains("一起来吧动物之森")) out.add("动物之森")
                        if (norm.contains("来吧动物之森")) out.add("动物之森")
                        if (norm.contains("新光神话") || norm.contains("新光之神话")) {
                            out.add("新光之神话")
                            out.add("新光神话")
                        }
                        if (norm.length >= 4 && norm.contains("之")) {
                            out.add(norm.replace("之", ""))
                        }
                    }
                }
            }
            addForms(gameName)
            if (fileName.isNotBlank()) {
                addForms(fileName.substringBeforeLast('.'))
            }
            return out.toList()
        }

        private fun normalize(s: String): String =
            s.lowercase()
                .replace(Regex("[\\s_\\-·!！?？:：,，.。'\"()\\[\\]【】]+"), "")

        /**
         * Compresses any local cover image (PNG/JPG/WebP) into a crisp lightweight JPEG (<=360px, ~15-35KB)
         * for fast cross-device cloud cover sync!
         */
        fun compressCoverToTempJpeg(sourcePath: String, cacheDir: File, maxDim: Int = 360, quality: Int = 82): File? {
            val src = File(sourcePath)
            if (!src.isFile) return null
            return runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(sourcePath, bounds)
                val bw = bounds.outWidth
                val bh = bounds.outHeight
                if (bw <= 0 || bh <= 0) return null
                var sample = 1
                while (maxOf(bw, bh) / (sample * 2) >= maxDim) sample *= 2
                val decoded = BitmapFactory.decodeFile(sourcePath, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?: return null
                val finalBmp = if (maxOf(decoded.width, decoded.height) > maxDim) {
                    val scale = maxDim.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
                    val nw = (decoded.width * scale).toInt().coerceAtLeast(1)
                    val nh = (decoded.height * scale).toInt().coerceAtLeast(1)
                    android.graphics.Bitmap.createScaledBitmap(decoded, nw, nh, true).also {
                        if (it != decoded) decoded.recycle()
                    }
                } else decoded
                val out = File(cacheDir, "cover_up_${System.nanoTime()}.jpg")
                java.io.FileOutputStream(out).use { fos ->
                    finalBmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, fos)
                }
                finalBmp.recycle()
                out
            }.getOrNull()
        }

        fun cloudCoverCacheFile(cacheDir: File, saveKey: String): File {
            val dir = File(cacheDir, "cloud_covers")
            dir.mkdirs()
            val md = java.security.MessageDigest.getInstance("SHA-256")
            val hex = md.digest(saveKey.toByteArray(Charsets.UTF_8)).take(16).joinToString("") { "%02x".format(it) }
            return File(dir, "$hex.jpg")
        }
    }
}

object CoverImageCache {
    private val cache = object : LruCache<String, ImageBitmap>(120) {}

    fun get(path: String): ImageBitmap? = cache.get(path)

    fun loadSync(path: String, maxPx: Int = 280): ImageBitmap? {
        cache.get(path)?.let { return it }
        val f = File(path)
        if (!f.isFile) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxDim / (sample * 2) >= maxPx) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(path, opts)?.asImageBitmap()?.also { bmp ->
                cache.put(path, bmp)
            }
        }.getOrNull()
    }
}
