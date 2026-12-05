package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ModPortingAiService
import com.example.data.ForgePreferences
import com.example.data.ForgeRepository
import com.example.data.ForgeUserSettings
import com.example.data.local.BedrockForgeDatabase
import com.example.data.local.PortedModEntity
import com.example.engine.BedrockAddonPackager
import com.example.engine.JarModAnalyzer
import com.example.model.JarAnalysisResult
import com.example.model.ModPortingAiResult
import com.example.model.PackagedAddonResult
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.FileInputStream

private const val TAG = "ModPorterViewModel"

sealed interface PortingUiState {
    data object Idle : PortingUiState
    data class InspectingJar(val fileName: String) : PortingUiState
    data class JarAnalyzed(val analysis: JarAnalysisResult) : PortingUiState
    data class AiConverting(
        val analysis: JarAnalysisResult,
        val progressLabel: String
    ) : PortingUiState
    data class Ready(
        val analysis: JarAnalysisResult,
        val aiResult: ModPortingAiResult,
        val packagedAddon: PackagedAddonResult
    ) : PortingUiState
    data class Error(
        val message: String,
        val lastAnalysis: JarAnalysisResult? = null
    ) : PortingUiState
}

data class AssistantChatMessage(
    val isUser: Boolean,
    val text: String
)

class ModPorterViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val preferences = ForgePreferences(appContext)
    private val repository: ForgeRepository by lazy {
        val db = BedrockForgeDatabase.getInstance(appContext)
        ForgeRepository(db.portedModDao(), db.customSkinDao())
    }

    val userSettings: StateFlow<ForgeUserSettings> = preferences.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ForgeUserSettings()
    )

    private val _uiState = MutableStateFlow<PortingUiState>(PortingUiState.Idle)
    val uiState: StateFlow<PortingUiState> = _uiState.asStateFlow()

    private val _assistantMessages = MutableStateFlow<List<AssistantChatMessage>>(emptyList())
    val assistantMessages: StateFlow<List<AssistantChatMessage>> = _assistantMessages.asStateFlow()

    private val _isAssistantLoading = MutableStateFlow(false)
    val isAssistantLoading: StateFlow<Boolean> = _isAssistantLoading.asStateFlow()

    private val _assistantError = MutableStateFlow<String?>(null)
    val assistantError: StateFlow<String?> = _assistantError.asStateFlow()

    private val chatHistory = mutableListOf<Content>()

    fun setTargetBedrockVersion(version: String) {
        viewModelScope.launch { preferences.setTargetBedrockVersion(version) }
    }

    fun setIncludeScriptApi(enabled: Boolean) {
        viewModelScope.launch { preferences.setIncludeScriptApi(enabled) }
    }

    fun inspectJarUri(uri: Uri) {
        viewModelScope.launch {
            val (fileName, fileSize) = queryUriMeta(uri)
            if (!fileName.endsWith(".jar", ignoreCase = true) && !fileName.endsWith(".zip", ignoreCase = true)) {
                _uiState.value = PortingUiState.Error(
                    "File '$fileName' bukan arsip mod .jar Minecraft Java yang valid."
                )
                return@launch
            }
            _uiState.value = PortingUiState.InspectingJar(fileName)
            try {
                val inputStream = appContext.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Tidak dapat membuka file .jar yang dipilih.")
                val analysis = inputStream.use {
                    JarModAnalyzer.analyzeJarStream(it, fileName, fileSize)
                }
                _assistantMessages.value = emptyList()
                chatHistory.clear()
                _uiState.value = PortingUiState.JarAnalyzed(analysis)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to inspect jar URI", e)
                _uiState.value = PortingUiState.Error(
                    e.localizedMessage ?: "Gagal membaca struktur arsip .jar."
                )
            }
        }
    }

    fun loadAndInspectSampleJar() {
        viewModelScope.launch {
            _uiState.value = PortingUiState.InspectingJar("emerald_forge_tech-1.4.2.jar")
            try {
                val sampleFile = JarModAnalyzer.createSampleJavaModJar(appContext.cacheDir)
                val analysis = FileInputStream(sampleFile).use {
                    JarModAnalyzer.analyzeJarStream(it, sampleFile.name, sampleFile.length())
                }
                _assistantMessages.value = emptyList()
                chatHistory.clear()
                _uiState.value = PortingUiState.JarAnalyzed(analysis)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate sample jar", e)
                _uiState.value = PortingUiState.Error(
                    e.localizedMessage ?: "Gagal membuat sampel mod .jar."
                )
            }
        }
    }

    fun runAiPorting(analysis: JarAnalysisResult) {
        viewModelScope.launch {
            val settings = userSettings.value
            _uiState.value = PortingUiState.AiConverting(
                analysis = analysis,
                progressLabel = "Mengirim struktur blok, item, dan entitas ke Gemini AI..."
            )
            try {
                val aiResult = ModPortingAiService.portJarModWithSchema(
                    analysis = analysis,
                    targetBedrockVersion = settings.targetBedrockVersion,
                    includeScriptApi = settings.includeScriptApi,
                    onProgressText = { label ->
                        _uiState.value = PortingUiState.AiConverting(analysis, label)
                    }
                )
                _uiState.value = PortingUiState.AiConverting(
                    analysis = analysis,
                    progressLabel = "Mengemas Behavior Pack & Resource Pack (.mcaddon)..."
                )
                val packaged = BedrockAddonPackager.packageMcAddon(
                    context = appContext,
                    analysis = analysis,
                    aiResult = aiResult
                )

                repository.savePortedMod(
                    PortedModEntity(
                        modId = analysis.modId,
                        modName = analysis.modName,
                        modVersion = analysis.modVersion,
                        modLoader = analysis.modLoader.label,
                        jarFileName = analysis.jarFileName,
                        targetBedrockVersion = aiResult.targetBedrockVersion,
                        compatibilityScore = aiResult.compatibilityScore,
                        summary = aiResult.portingSummary,
                        blocksCount = aiResult.detectedBlocks.size,
                        itemsCount = aiResult.detectedItems.size,
                        entitiesCount = aiResult.detectedEntities.size,
                        mcaddonPath = packaged.absolutePath,
                        scriptApiPreview = aiResult.scriptApiMainJs,
                        blockJsonPreview = aiResult.detectedBlocks.firstOrNull()?.bedrockBlockJson.orEmpty(),
                        itemJsonPreview = aiResult.detectedItems.firstOrNull()?.bedrockItemJson.orEmpty(),
                        entityJsonPreview = aiResult.detectedEntities.firstOrNull()?.bedrockEntityBehaviorJson.orEmpty()
                    )
                )

                _uiState.value = PortingUiState.Ready(
                    analysis = analysis,
                    aiResult = aiResult,
                    packagedAddon = packaged
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI porting timed out", e)
                _uiState.value = PortingUiState.Error(
                    message = "Proses AI porting melebihi batas waktu. Coba ulangi konversi.",
                    lastAnalysis = analysis
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI porting failed", e)
                _uiState.value = PortingUiState.Error(
                    message = e.localizedMessage ?: "Gagal menjalankan Gemini AI porting.",
                    lastAnalysis = analysis
                )
            }
        }
    }

    fun sendAssistantMessage(userText: String) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _isAssistantLoading.value) return

        val ready = _uiState.value as? PortingUiState.Ready ?: return
        val modSummary = buildString {
            appendLine("Mod: ${ready.analysis.modName} (${ready.analysis.modId}) v${ready.analysis.modVersion}")
            appendLine("Loader: ${ready.analysis.modLoader.label} -> Bedrock ${ready.aiResult.targetBedrockVersion}")
            appendLine("Blok: ${ready.aiResult.detectedBlocks.joinToString { it.identifier }}")
            appendLine("Item: ${ready.aiResult.detectedItems.joinToString { it.identifier }}")
            appendLine("Entitas: ${ready.aiResult.detectedEntities.joinToString { it.identifier }}")
        }

        _assistantMessages.value = _assistantMessages.value + AssistantChatMessage(isUser = true, text = trimmed)
        _assistantError.value = null
        _isAssistantLoading.value = true

        viewModelScope.launch {
            try {
                ModPortingAiService.askAssistantStream(
                    history = chatHistory.toList(),
                    userMessage = trimmed,
                    modContextSummary = modSummary
                ).collect { reply ->
                    chatHistory.add(content("user") { text(trimmed) })
                    chatHistory.add(content("model") { text(reply) })
                    _assistantMessages.value = _assistantMessages.value + AssistantChatMessage(
                        isUser = false,
                        text = reply
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Assistant timed out", e)
                _assistantError.value = "Asisten AI kehabisan waktu respons. Coba kirim ulang."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant chat failed", e)
                _assistantError.value = e.localizedMessage ?: "Gagal menghubungi Asisten AI."
            } finally {
                _isAssistantLoading.value = false
            }
        }
    }

    fun resetToIdle() {
        _uiState.value = PortingUiState.Idle
        _assistantMessages.value = emptyList()
        chatHistory.clear()
    }

    private fun queryUriMeta(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast("/") ?: "mod.jar"
        var size = 0L
        appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }
}
