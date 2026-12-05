package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ForgeRepository
import com.example.data.local.BedrockForgeDatabase
import com.example.data.local.CustomSkinEntity
import com.example.engine.BedrockAddonPackager
import com.example.engine.SkinEditorEngine
import com.example.engine.SkinPreset
import com.example.model.MinecraftSkinModel
import com.example.model.SkinBodyPart
import com.example.model.SkinFace
import com.example.model.SkinTool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val TAG = "SkinStudioViewModel"

data class SkinStudioUiState(
    val skinName: String = "Emerald Knight",
    val bitmap: Bitmap = SkinEditorEngine.createPresetBitmap(SkinPreset.EMERALD_KNIGHT),
    val selectedModel: MinecraftSkinModel = MinecraftSkinModel.CLASSIC_STEVE,
    val selectedPart: SkinBodyPart = SkinBodyPart.HEAD,
    val selectedFace: SkinFace = SkinFace.FRONT,
    val isOverlayLayer: Boolean = false,
    val showOverlayInPreview: Boolean = true,
    val selectedTool: SkinTool = SkinTool.PENCIL,
    val selectedColor: Int = 0xFF2EE59D.toInt(),
    val mirrorPaint: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val statusMessage: String? = null,
    val lastSavedMcpackFile: File? = null
)

class SkinStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository: ForgeRepository by lazy {
        val db = BedrockForgeDatabase.getInstance(appContext)
        ForgeRepository(db.portedModDao(), db.customSkinDao())
    }

    private val _uiState = MutableStateFlow(SkinStudioUiState())
    val uiState: StateFlow<SkinStudioUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<Bitmap>()
    private val redoStack = ArrayDeque<Bitmap>()
    private var strokeSnapshotCaptured = false

    fun updateSkinName(name: String) {
        _uiState.value = _uiState.value.copy(skinName = name)
    }

    fun selectModel(model: MinecraftSkinModel) {
        _uiState.value = _uiState.value.copy(selectedModel = model)
    }

    fun selectBodyPart(part: SkinBodyPart) {
        _uiState.value = _uiState.value.copy(selectedPart = part)
    }

    fun selectFace(face: SkinFace) {
        _uiState.value = _uiState.value.copy(selectedFace = face)
    }

    fun toggleOverlayLayer(isOverlay: Boolean) {
        _uiState.value = _uiState.value.copy(isOverlayLayer = isOverlay)
    }

    fun toggleShowOverlayPreview(show: Boolean) {
        _uiState.value = _uiState.value.copy(showOverlayInPreview = show)
    }

    fun selectTool(tool: SkinTool) {
        _uiState.value = _uiState.value.copy(selectedTool = tool)
    }

    fun selectColor(argb: Int) {
        _uiState.value = _uiState.value.copy(selectedColor = argb)
    }

    fun toggleMirrorPaint() {
        _uiState.value = _uiState.value.copy(mirrorPaint = !_uiState.value.mirrorPaint)
    }

    fun beginStroke() {
        strokeSnapshotCaptured = false
    }

    fun applyToolAt(localX: Int, localY: Int) {
        val state = _uiState.value
        val region = SkinEditorEngine.getUvRegion(
            part = state.selectedPart,
            face = state.selectedFace,
            isOverlay = state.isOverlayLayer,
            model = state.selectedModel
        )
        if (localX !in 0 until region.width || localY !in 0 until region.height) return

        val px = region.x + localX
        val py = region.y + localY

        if (state.selectedTool == SkinTool.EYEDROPPER) {
            val picked = state.bitmap.getPixel(px, py)
            if (Color.alpha(picked) > 0) {
                _uiState.value = state.copy(
                    selectedColor = picked,
                    selectedTool = SkinTool.PENCIL,
                    statusMessage = "Warna diambil dari kanvas."
                )
            }
            return
        }

        if (!strokeSnapshotCaptured) {
            pushUndoSnapshot(state.bitmap)
            strokeSnapshotCaptured = true
        }

        val updated = when (state.selectedTool) {
            SkinTool.FILL -> {
                SkinEditorEngine.floodFillRegion(
                    bitmap = state.bitmap,
                    region = region,
                    localX = localX,
                    localY = localY,
                    newColor = state.selectedColor
                )
            }
            SkinTool.PENCIL, SkinTool.ERASER -> {
                val targetColor = if (state.selectedTool == SkinTool.ERASER) {
                    Color.TRANSPARENT
                } else {
                    state.selectedColor
                }
                val copy = state.bitmap.copy(Bitmap.Config.ARGB_8888, true)
                copy.setPixel(px, py, targetColor)
                if (state.mirrorPaint) {
                    val mirrorLocalX = region.width - 1 - localX
                    copy.setPixel(region.x + mirrorLocalX, py, targetColor)
                }
                copy
            }
            SkinTool.EYEDROPPER -> state.bitmap
        }

        _uiState.value = _uiState.value.copy(
            bitmap = updated,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            statusMessage = null
        )
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _uiState.value.bitmap
        redoStack.addLast(current.copy(Bitmap.Config.ARGB_8888, true))
        val prev = undoStack.removeLast()
        _uiState.value = _uiState.value.copy(
            bitmap = prev,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty()
        )
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _uiState.value.bitmap
        undoStack.addLast(current.copy(Bitmap.Config.ARGB_8888, true))
        val next = redoStack.removeLast()
        _uiState.value = _uiState.value.copy(
            bitmap = next,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty()
        )
    }

    fun loadPreset(preset: SkinPreset) {
        pushUndoSnapshot(_uiState.value.bitmap)
        _uiState.value = _uiState.value.copy(
            skinName = preset.title,
            bitmap = SkinEditorEngine.createPresetBitmap(preset),
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            statusMessage = "Preset ${preset.title} dimuat."
        )
    }

    fun importSkinUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val normalized = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        val decoded = BitmapFactory.decodeStream(stream)
                            ?: throw IllegalStateException("Gambar skin tidak valid.")
                        SkinEditorEngine.normalizeImportedSkin(decoded)
                    } ?: throw IllegalStateException("Gagal membaca gambar yang dipilih.")
                }
                pushUndoSnapshot(_uiState.value.bitmap)
                _uiState.value = _uiState.value.copy(
                    bitmap = normalized,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    statusMessage = "Skin PNG berhasil diimpor (64x64 Bedrock)."
                )
            } catch (e: Exception) {
                Log.e(TAG, "Import skin failed", e)
                _uiState.value = _uiState.value.copy(
                    statusMessage = e.localizedMessage ?: "Gagal mengimpor skin PNG."
                )
            }
        }
    }

    fun loadSavedSkinFile(skin: CustomSkinEntity) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    BitmapFactory.decodeFile(skin.pngFilePath)?.let {
                        SkinEditorEngine.normalizeImportedSkin(it)
                    }
                }.getOrNull()
            }
            if (loaded != null) {
                pushUndoSnapshot(_uiState.value.bitmap)
                val model = runCatching { MinecraftSkinModel.valueOf(skin.modelType) }
                    .getOrDefault(MinecraftSkinModel.CLASSIC_STEVE)
                _uiState.value = _uiState.value.copy(
                    skinName = skin.skinName,
                    bitmap = loaded,
                    selectedModel = model,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    statusMessage = "Skin '${skin.skinName}' siap diedit."
                )
            }
        }
    }

    fun saveAndPackageSkin(onPackReady: ((File) -> Unit)? = null) {
        viewModelScope.launch {
            val state = _uiState.value
            val cleanName = state.skinName.trim().ifBlank { "Custom Bedrock Skin" }
            try {
                val pngBytes = withContext(Dispatchers.IO) {
                    SkinEditorEngine.bitmapToPngBytes(state.bitmap)
                }
                val pngFile = withContext(Dispatchers.IO) {
                    val skinsDir = File(appContext.filesDir, "skins").apply { mkdirs() }
                    val file = File(skinsDir, "skin_${System.currentTimeMillis()}.png")
                    FileOutputStream(file).use { it.write(pngBytes) }
                    file
                }
                val mcpackFile = BedrockAddonPackager.packageSkinMcPack(
                    context = appContext,
                    skinName = cleanName,
                    skinModel = state.selectedModel,
                    skinPngBytes = pngBytes
                )

                repository.saveCustomSkin(
                    CustomSkinEntity(
                        skinName = cleanName,
                        modelType = state.selectedModel.name,
                        pngFilePath = pngFile.absolutePath,
                        mcpackPath = mcpackFile.absolutePath
                    )
                )

                _uiState.value = _uiState.value.copy(
                    lastSavedMcpackFile = mcpackFile,
                    statusMessage = "Skin '$cleanName' tersimpan & paket .mcpack siap dipasang!"
                )
                onPackReady?.invoke(mcpackFile)
            } catch (e: Exception) {
                Log.e(TAG, "Failed saving skin", e)
                _uiState.value = _uiState.value.copy(
                    statusMessage = e.localizedMessage ?: "Gagal menyimpan skin."
                )
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }

    private fun pushUndoSnapshot(bitmap: Bitmap) {
        if (undoStack.size >= 25) {
            undoStack.removeFirst()
        }
        undoStack.addLast(bitmap.copy(Bitmap.Config.ARGB_8888, true))
        redoStack.clear()
    }
}
