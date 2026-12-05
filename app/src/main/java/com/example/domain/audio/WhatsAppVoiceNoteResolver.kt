package com.example.domain.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolve localmente os arquivos de nota de voz (.opus) baixados pelo WhatsApp
 * no armazenamento do aparelho, sem depender de servidores externos ou Evolution API.
 */
class WhatsAppVoiceNoteResolver(
    private val voiceNotesDirs: List<File> = DEFAULT_VOICE_NOTES_DIRS,
    private val pollIntervalMs: Long = DEFAULT_POLL_INTERVAL_MS,
    private val backwardToleranceMs: Long = DEFAULT_BACKWARD_TOLERANCE_MS,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    // Mapa em memória de caminhos já processados -> timestamp de processamento
    private val processedFiles = ConcurrentHashMap<String, Long>()

    /**
     * Verifica se o aplicativo tem permissão para acessar os arquivos de áudio do WhatsApp.
     * No Android 11+ (API 30+), exige acesso a todos os arquivos (Environment.isExternalStorageManager()).
     */
    fun hasAllFilesPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Procura recursivamente o arquivo .opus mais recente modificado próximo a [sinceEpochMs],
     * fazendo polling a cada 2 segundos até [timeoutMs] e confirmando que o download terminou
     * quando duas leituras seguidas retornam o mesmo tamanho (> 0 bytes).
     */
    suspend fun findLatestVoiceNote(
        sinceEpochMs: Long,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): File? = withContext(Dispatchers.IO) {
        val startTime = clock()
        val deadline = startTime + timeoutMs.coerceAtLeast(0L)
        val minModifiedMs = sinceEpochMs - backwardToleranceMs
        val lastObservedSizes = mutableMapOf<String, Long>()

        pruneExpiredProcessedFiles(startTime)

        while (true) {
            val candidates = scanRecentOpusFiles(minModifiedMs)

            for (candidate in candidates) {
                val path = normalizedPath(candidate)
                val currentSize = runCatching { candidate.length() }.getOrDefault(0L)
                if (currentSize <= 0L) continue

                val previousSize = lastObservedSizes[path]
                if (previousSize != null && currentSize == previousSize) {
                    val now = clock()
                    if (processedFiles.putIfAbsent(path, now) == null) {
                        safeLogD(
                            "Nota de voz localizada e estabilizada: ${candidate.name} ($currentSize bytes)"
                        )
                        return@withContext candidate
                    }
                } else {
                    lastObservedSizes[path] = currentSize
                }
            }

            val remaining = deadline - clock()
            if (remaining <= 0L) {
                safeLogD("Nenhum arquivo .opus encontrado no prazo de ${timeoutMs}ms.")
                return@withContext null
            }

            delay(minOf(pollIntervalMs, remaining))
        }
        @Suppress("UNREACHABLE_CODE")
        null
    }

    fun isAlreadyProcessed(file: File): Boolean {
        return processedFiles.containsKey(normalizedPath(file))
    }

    fun clearProcessedCache() {
        processedFiles.clear()
    }

    private fun scanRecentOpusFiles(minModifiedMs: Long): List<File> {
        data class RankedFile(val file: File, val modifiedAt: Long, val dirPriority: Int)

        val collected = mutableListOf<RankedFile>()

        voiceNotesDirs.forEachIndexed { dirIndex, rootDir ->
            try {
                if (!rootDir.exists() || !rootDir.isDirectory) return@forEachIndexed

                rootDir.walkTopDown()
                    .onFail { file, err ->
                        safeLogW("Falha ao ler diretório ${file.absolutePath}: ${err.message}")
                    }
                    .filter { it.isFile && it.extension.equals("opus", ignoreCase = true) }
                    .forEach { file ->
                        val path = normalizedPath(file)
                        if (processedFiles.containsKey(path)) return@forEach

                        val modified = runCatching { file.lastModified() }.getOrDefault(0L)
                        if (modified >= minModifiedMs) {
                            collected.add(
                                RankedFile(
                                    file = file,
                                    modifiedAt = modified,
                                    dirPriority = dirIndex
                                )
                            )
                        }
                    }
            } catch (e: SecurityException) {
                safeLogW("Sem permissão para acessar ${rootDir.absolutePath}: ${e.message}")
            } catch (e: Exception) {
                safeLogW("Erro ao varrer ${rootDir.absolutePath}: ${e.message}")
            }
        }

        // Ordena do mais recente para o mais antigo; em caso de empate, respeita a ordem das pastas
        return collected
            .sortedWith(
                compareByDescending<RankedFile> { it.modifiedAt }
                    .thenBy { it.dirPriority }
            )
            .map { it.file }
    }

    private fun pruneExpiredProcessedFiles(nowMs: Long) {
        val cutoff = nowMs - PROCESSED_RETENTION_MS
        val iterator = processedFiles.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.value < cutoff) {
                iterator.remove()
            }
        }
    }

    private fun normalizedPath(file: File): String {
        return runCatching { file.canonicalPath }.getOrElse { file.absolutePath }
    }

    private fun safeLogD(message: String) {
        try {
            Log.d(TAG, message)
        } catch (_: Throwable) {
        }
    }

    private fun safeLogW(message: String) {
        try {
            Log.w(TAG, message)
        } catch (_: Throwable) {
        }
    }

    companion object {
        private const val TAG = "WhatsAppVoiceResolver"
        const val DEFAULT_TIMEOUT_MS = 20_000L
        const val DEFAULT_POLL_INTERVAL_MS = 2_000L
        const val DEFAULT_BACKWARD_TOLERANCE_MS = 30_000L
        private const val PROCESSED_RETENTION_MS = 24L * 60L * 60L * 1000L

        val DEFAULT_VOICE_NOTES_DIRS: List<File> = listOf(
            File("/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes/"),
            File("/storage/emulated/0/Android/media/com.whatsapp.w4b/WhatsApp/Media/WhatsApp Voice Notes/"),
            File("/storage/emulated/0/WhatsApp/Media/WhatsApp Voice Notes/")
        )
    }
}
