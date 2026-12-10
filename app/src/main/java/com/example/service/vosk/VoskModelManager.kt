package com.example.service.vosk

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

data class VoskModelInfo(
    val id: String,
    val languageName: String,
    val languageCode: String,
    val localeTag: String,
    val modelName: String,
    val downloadUrl: String,
    val sizeMb: Int,
    val flagEmoji: String,
    val isDefault: Boolean = false
)

sealed class ModelDownloadState {
    object NotDownloaded : ModelDownloadState()
    data class Downloading(val progressPercent: Int) : ModelDownloadState()
    object Installed : ModelDownloadState()
    data class Error(val message: String) : ModelDownloadState()
}

class VoskModelManager(private val context: Context) {

    val availableModels = listOf(
        VoskModelInfo(
            id = "en-us",
            languageName = "English (US)",
            languageCode = "en",
            localeTag = "en-US",
            modelName = "vosk-model-small-en-us-0.15",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip",
            sizeMb = 40,
            flagEmoji = "🇺🇸",
            isDefault = true
        ),
        VoskModelInfo(
            id = "es",
            languageName = "Spanish",
            languageCode = "es",
            localeTag = "es-ES",
            modelName = "vosk-model-small-es-0.42",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-es-0.42.zip",
            sizeMb = 39,
            flagEmoji = "🇪🇸"
        ),
        VoskModelInfo(
            id = "fr",
            languageName = "French",
            languageCode = "fr",
            localeTag = "fr-FR",
            modelName = "vosk-model-small-fr-0.22",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-fr-0.22.zip",
            sizeMb = 41,
            flagEmoji = "🇫🇷"
        ),
        VoskModelInfo(
            id = "de",
            languageName = "German",
            languageCode = "de",
            localeTag = "de-DE",
            modelName = "vosk-model-small-de-0.15",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-de-0.15.zip",
            sizeMb = 45,
            flagEmoji = "🇩🇪"
        ),
        VoskModelInfo(
            id = "hi",
            languageName = "Hindi",
            languageCode = "hi",
            localeTag = "hi-IN",
            modelName = "vosk-model-small-hi-0.22",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-hi-0.22.zip",
            sizeMb = 42,
            flagEmoji = "🇮🇳"
        ),
        VoskModelInfo(
            id = "cn",
            languageName = "Chinese",
            languageCode = "zh",
            localeTag = "zh-CN",
            modelName = "vosk-model-small-cn-0.22",
            downloadUrl = "https://alphacephei.com/vosk/models/vosk-model-small-cn-0.22.zip",
            sizeMb = 42,
            flagEmoji = "🇨🇳"
        )
    )

    private val _downloadStates = MutableStateFlow<Map<String, ModelDownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, ModelDownloadState>> = _downloadStates.asStateFlow()

    init {
        cleanupInvalidModels()
        refreshInstalledStates()
    }

    fun getModelInfo(modelId: String): VoskModelInfo? = availableModels.find { it.id == modelId }

    fun refreshInstalledStates() {
        val states = mutableMapOf<String, ModelDownloadState>()
        for (model in availableModels) {
            states[model.id] = if (isModelInstalled(model.id)) {
                ModelDownloadState.Installed
            } else {
                ModelDownloadState.NotDownloaded
            }
        }
        _downloadStates.value = states
    }

    fun getModelDir(modelId: String): File {
        val baseDir = File(context.filesDir, "vosk_models")
        if (!baseDir.exists()) baseDir.mkdirs()
        return File(baseDir, modelId)
    }

    /**
     * Checks that a directory contains real, required Kaldi/Vosk acoustic model files
     * so native libvosk is never invoked on an empty or corrupted folder.
     */
    fun isValidVoskModelDir(dir: File): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        val acousticModel = File(dir, "am/final.mdl")
        val hasConfig = File(dir, "conf/mfcc.conf").exists() || File(dir, "conf/model.conf").exists()
        return acousticModel.exists() && acousticModel.length() > 0L && hasConfig
    }

    /**
     * Resolves the actual Vosk model root directory (either directly in modelDir or inside
     * a single nested archive folder such as vosk-model-small-en-us-0.15/).
     */
    fun resolveModelRootDir(modelId: String): File? {
        val modelDir = getModelDir(modelId)
        if (!modelDir.exists() || !modelDir.isDirectory) return null
        if (isValidVoskModelDir(modelDir)) return modelDir
        val nestedDir = modelDir.listFiles()?.firstOrNull { it.isDirectory && isValidVoskModelDir(it) }
        return nestedDir
    }

    fun isModelInstalled(modelId: String): Boolean = resolveModelRootDir(modelId) != null

    private fun cleanupInvalidModels() {
        for (model in availableModels) {
            val dir = getModelDir(model.id)
            if (dir.exists() && resolveModelRootDir(model.id) == null) {
                // Remove stale/incomplete placeholder directories from earlier versions
                try {
                    dir.deleteRecursively()
                } catch (e: Exception) {
                    Log.w(TAG, "Could not clean invalid model dir for ${model.id}: ${e.message}")
                }
            }
        }
    }

    suspend fun downloadAndInstallModel(
        modelId: String,
        onProgress: (Int) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {
        val modelInfo = availableModels.find { it.id == modelId } ?: return@withContext false
        val targetDir = getModelDir(modelId)
        val zipFile = File(context.cacheDir, "${modelInfo.modelName}.zip")

        updateState(modelId, ModelDownloadState.Downloading(0))

        var connection: HttpURLConnection? = null
        try {
            val url = URL(modelInfo.downloadUrl)
            connection = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15000
                readTimeout = 30000
                connect()
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                updateState(
                    modelId,
                    ModelDownloadState.Error("Server returned HTTP ${connection.responseCode}")
                )
                return@withContext false
            }

            val fileLength = connection.contentLengthLong
            connection.inputStream.use { input ->
                FileOutputStream(zipFile).use { output ->
                    val data = ByteArray(8192)
                    var total = 0L
                    var count: Int
                    var lastReported = -1
                    while (input.read(data).also { count = it } != -1) {
                        total += count
                        output.write(data, 0, count)
                        if (fileLength > 0) {
                            val percent = ((total * 100) / fileLength).toInt().coerceIn(0, 99)
                            if (percent != lastReported) {
                                lastReported = percent
                                onProgress(percent)
                                updateState(modelId, ModelDownloadState.Downloading(percent))
                            }
                        }
                    }
                }
            }

            // Extract zip safely
            if (targetDir.exists()) targetDir.deleteRecursively()
            targetDir.mkdirs()

            unzipFileSafely(zipFile, targetDir)
            zipFile.delete()

            if (isModelInstalled(modelId)) {
                onProgress(100)
                updateState(modelId, ModelDownloadState.Installed)
                true
            } else {
                targetDir.deleteRecursively()
                updateState(modelId, ModelDownloadState.Error("Downloaded archive was incomplete"))
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to download Vosk model $modelId: ${e.message}", e)
            zipFile.delete()
            if (targetDir.exists() && !isModelInstalled(modelId)) {
                targetDir.deleteRecursively()
            }
            updateState(
                modelId,
                ModelDownloadState.Error(e.localizedMessage ?: "Network unavailable. Connect to download.")
            )
            false
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun deleteModel(modelId: String) = withContext(Dispatchers.IO) {
        val targetDir = getModelDir(modelId)
        if (targetDir.exists()) {
            targetDir.deleteRecursively()
        }
        updateState(modelId, ModelDownloadState.NotDownloaded)
    }

    private fun updateState(modelId: String, state: ModelDownloadState) {
        val current = _downloadStates.value.toMutableMap()
        current[modelId] = state
        _downloadStates.value = current
    }

    private fun unzipFileSafely(zipFile: File, targetDirectory: File) {
        val targetCanonicalPath = targetDirectory.canonicalPath + File.separator
        ZipInputStream(zipFile.inputStream()).use { zis ->
            var zipEntry: ZipEntry? = zis.nextEntry
            val buffer = ByteArray(8192)
            while (zipEntry != null) {
                val newFile = File(targetDirectory, zipEntry.name)
                val canonicalPath = newFile.canonicalPath
                if (!canonicalPath.startsWith(targetCanonicalPath) && canonicalPath != targetDirectory.canonicalPath) {
                    throw IOException("Blocked unsafe zip entry path: ${zipEntry.name}")
                }
                if (zipEntry.isDirectory) {
                    newFile.mkdirs()
                } else {
                    newFile.parentFile?.mkdirs()
                    FileOutputStream(newFile).use { fos ->
                        var len: Int
                        while (zis.read(buffer).also { len = it } > 0) {
                            fos.write(buffer, 0, len)
                        }
                    }
                }
                zis.closeEntry()
                zipEntry = zis.nextEntry
            }
        }
    }

    companion object {
        private const val TAG = "VoskModelManager"
    }
}
