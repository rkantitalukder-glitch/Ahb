package com.example.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.example.model.CookieBucket
import com.example.model.CookieEntry
import com.example.network.InstagramApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CookieVaultRepository(private val context: Context) {

    private val vaultDir = File(context.filesDir, "ojantha_vault").apply { mkdirs() }
    private val backupDir = File(vaultDir, "backups").apply { mkdirs() }
    private val mutex = Mutex()

    private val _entries = MutableStateFlow<List<CookieEntry>>(emptyList())
    val entries: StateFlow<List<CookieEntry>> = _entries.asStateFlow()

    private val metaCache = mutableMapOf<String, Pair<String?, String?>>() // cookie -> (username, note)

    init {
        reloadAllSync()
    }

    private fun fileFor(bucket: CookieBucket): File = File(vaultDir, bucket.fileName)

    private fun reloadAllSync() {
        val loaded = mutableListOf<CookieEntry>()
        CookieBucket.entries.forEach { bucket ->
            val f = fileFor(bucket)
            if (f.exists()) {
                f.readLines(Charsets.UTF_8)
                    .map { it.trim() }
                    .filter { it.contains("sessionid=") }
                    .forEach { raw ->
                        val cleaned = cleanCookieLine(raw)
                        val sid = InstagramApiClient.extractSessionId(cleaned)
                        val uid = InstagramApiClient.extractUserId(sid)
                        val meta = metaCache[cleaned]
                        loaded.add(
                            CookieEntry(
                                id = "${bucket.name}_${cleaned.hashCode()}",
                                rawCookie = cleaned,
                                userId = uid,
                                username = meta?.first,
                                bucket = bucket,
                                note = meta?.second
                            )
                        )
                    }
            }
        }
        _entries.value = loaded
    }

    fun cleanCookieLine(rawLine: String): String {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) return ""
        return when {
            trimmed.contains("datr=") -> trimmed.substring(trimmed.indexOf("datr="))
            trimmed.contains("sessionid=") -> trimmed.substring(trimmed.indexOf("sessionid="))
            else -> trimmed
        }
    }

    fun getQueueCookies(): List<CookieEntry> =
        _entries.value.filter { it.bucket == CookieBucket.QUEUE }

    suspend fun importFromText(rawText: String, targetBucket: CookieBucket = CookieBucket.QUEUE): Int =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val incoming = rawText.lineSequence()
                    .map { cleanCookieLine(it) }
                    .filter { it.contains("sessionid=") }
                    .distinct()
                    .toList()
                if (incoming.isEmpty()) return@withLock 0

                val targetFile = fileFor(targetBucket)
                val existing = if (targetFile.exists()) {
                    targetFile.readLines(Charsets.UTF_8).map { cleanCookieLine(it) }.toMutableSet()
                } else {
                    mutableSetOf()
                }

                var added = 0
                val toAppend = mutableListOf<String>()
                for (cookie in incoming) {
                    if (existing.add(cookie)) {
                        toAppend.add(cookie)
                        added++
                    }
                }
                if (toAppend.isNotEmpty()) {
                    targetFile.appendText(toAppend.joinToString("\n") + "\n", Charsets.UTF_8)
                    reloadAllSync()
                }
                added
            }
        }

    suspend fun importFromUri(contentResolver: ContentResolver, uri: Uri): Int =
        withContext(Dispatchers.IO) {
            val content = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: return@withContext 0
            importFromText(content, CookieBucket.QUEUE)
        }

    suspend fun exportBucketToUri(
        contentResolver: ContentResolver,
        uri: Uri,
        bucket: CookieBucket
    ): Int = withContext(Dispatchers.IO) {
        val items = _entries.value.filter { it.bucket == bucket }
        contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
            items.forEach { entry ->
                writer.write(entry.rawCookie)
                writer.newLine()
            }
        }
        items.size
    }

    suspend fun backupQueue(): String? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val queueFile = fileFor(CookieBucket.QUEUE)
            if (!queueFile.exists() || queueFile.length() == 0L) return@withLock null
            val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val backup = File(backupDir, "cookies_backup_$ts.txt")
            queueFile.copyTo(backup, overwrite = true)
            backup.name
        }
    }

    suspend fun moveCookie(
        rawCookie: String,
        fromBucket: CookieBucket,
        toBucket: CookieBucket,
        username: String? = null,
        note: String? = null
    ) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val clean = cleanCookieLine(rawCookie)
            if (username != null || note != null) {
                val prev = metaCache[clean]
                metaCache[clean] = Pair(username ?: prev?.first, note ?: prev?.second)
            }

            if (fromBucket != toBucket) {
                val srcFile = fileFor(fromBucket)
                if (srcFile.exists()) {
                    val remaining = srcFile.readLines(Charsets.UTF_8)
                        .map { cleanCookieLine(it) }
                        .filter { it.isNotEmpty() && it != clean }
                    srcFile.writeText(
                        if (remaining.isEmpty()) "" else remaining.joinToString("\n") + "\n",
                        Charsets.UTF_8
                    )
                }

                val dstFile = fileFor(toBucket)
                val existingDst = if (dstFile.exists()) {
                    dstFile.readLines(Charsets.UTF_8).map { cleanCookieLine(it) }.toSet()
                } else emptySet()
                if (!existingDst.contains(clean)) {
                    dstFile.appendText(clean + "\n", Charsets.UTF_8)
                }
            }
            reloadAllSync()
        }
    }

    fun countValidCookiesInText(rawText: String): Int {
        if (rawText.isBlank()) return 0
        return rawText.lineSequence()
            .map { cleanCookieLine(it) }
            .filter { it.contains("sessionid=") }
            .distinct()
            .count()
    }

    suspend fun recordLiveCookie(rawCookie: String, username: String?) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val clean = cleanCookieLine(rawCookie)
                metaCache[clean] = Pair(username, "Live ✔")

                val liveFile = fileFor(CookieBucket.LIVE)
                val existingLive = if (liveFile.exists()) {
                    liveFile.readLines(Charsets.UTF_8).map { cleanCookieLine(it) }.toSet()
                } else emptySet()
                if (!existingLive.contains(clean)) {
                    liveFile.appendText(clean + "\n", Charsets.UTF_8)
                }
                reloadAllSync()
            }
        }

    suspend fun updateCookieMeta(rawCookie: String, username: String?, note: String?) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val clean = cleanCookieLine(rawCookie)
                val prev = metaCache[clean]
                metaCache[clean] = Pair(username ?: prev?.first, note ?: prev?.second)
                reloadAllSync()
            }
        }

    suspend fun promoteLiveToQueue(): Int = withContext(Dispatchers.IO) {
        mutex.withLock {
            val liveFile = fileFor(CookieBucket.LIVE)
            if (!liveFile.exists()) return@withLock 0
            val liveLines = liveFile.readLines(Charsets.UTF_8)
                .map { cleanCookieLine(it) }
                .filter { it.contains("sessionid=") }
                .distinct()
            if (liveLines.isEmpty()) return@withLock 0

            val queueFile = fileFor(CookieBucket.QUEUE)
            val existing = if (queueFile.exists()) {
                queueFile.readLines(Charsets.UTF_8).map { cleanCookieLine(it) }.toMutableSet()
            } else mutableSetOf()

            var moved = 0
            val toAdd = mutableListOf<String>()
            liveLines.forEach {
                if (existing.add(it)) {
                    toAdd.add(it)
                    moved++
                }
            }
            if (toAdd.isNotEmpty()) {
                queueFile.appendText(toAdd.joinToString("\n") + "\n", Charsets.UTF_8)
            }
            liveFile.writeText("", Charsets.UTF_8)
            reloadAllSync()
            moved
        }
    }

    suspend fun deleteEntry(entry: CookieEntry) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val f = fileFor(entry.bucket)
            if (f.exists()) {
                val remaining = f.readLines(Charsets.UTF_8)
                    .map { cleanCookieLine(it) }
                    .filter { it.isNotEmpty() && it != entry.rawCookie }
                f.writeText(
                    if (remaining.isEmpty()) "" else remaining.joinToString("\n") + "\n",
                    Charsets.UTF_8
                )
            }
            reloadAllSync()
        }
    }

    suspend fun clearBucket(bucket: CookieBucket) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val f = fileFor(bucket)
            if (f.exists()) f.writeText("", Charsets.UTF_8)
            reloadAllSync()
        }
    }
}
