package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.InstallLaunchResult
import com.example.engine.MinecraftInstallerHelper
import com.example.engine.SkinEditorEngine
import com.example.engine.SkinPreset
import com.example.engine.SkinUvRegion
import com.example.model.MinecraftSkinModel
import com.example.model.SkinBodyPart
import com.example.model.SkinFace
import com.example.model.SkinTool
import com.example.ui.components.MinecraftSkin2DPreview
import com.example.ui.viewmodel.SkinStudioViewModel
import java.io.ByteArrayOutputStream

private val SKIN_PALETTE = listOf(
    0xFF2EE59D.toInt(),
    0xFF3CB043.toInt(),
    0xFF40C4FF.toInt(),
    0xFF2962FF.toInt(),
    0xFF9C4DFF.toInt(),
    0xFFFF6B4A.toInt(),
    0xFFFFD54F.toInt(),
    0xFFE5B89B.toInt(),
    0xFFC6865C.toInt(),
    0xFF5D4037.toInt(),
    0xFF1E293B.toInt(),
    0xFF0F172A.toInt(),
    0xFFFFFFFF.toInt(),
    0xFF94A3B8.toInt()
)

@Composable
fun SkinStudioScreen(
    viewModel: SkinStudioViewModel,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            onShowSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importSkinUri(uri)
        }
    }

    val exportPngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { destUri: Uri? ->
        if (destUri != null) {
            runCatching {
                val baos = ByteArrayOutputStream()
                state.bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    out.write(baos.toByteArray())
                }
            }.onSuccess {
                onShowSnackbar("Skin PNG 64x64 berhasil diekspor!")
            }.onFailure {
                onShowSnackbar("Gagal ekspor PNG: ${it.localizedMessage}")
            }
        }
    }

    val activeRegion = SkinEditorEngine.getUvRegion(
        part = state.selectedPart,
        face = state.selectedFace,
        isOverlay = state.isOverlayLayer,
        model = state.selectedModel
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header & Skin Name + Model
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Studio Kustomisasi Skin",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Row {
                                IconButton(
                                    onClick = viewModel::undo,
                                    enabled = state.canUndo,
                                    modifier = Modifier.testTag("skin_undo_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                                }
                                IconButton(
                                    onClick = viewModel::redo,
                                    enabled = state.canRedo,
                                    modifier = Modifier.testTag("skin_redo_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                                }
                            }
                        }

                        OutlinedTextField(
                            value = state.skinName,
                            onValueChange = viewModel::updateSkinName,
                            label = { Text("Nama Skin") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("skin_name_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MinecraftSkinModel.entries.forEach { model ->
                                FilterChip(
                                    selected = state.selectedModel == model,
                                    onClick = { viewModel.selectModel(model) },
                                    label = { Text(model.label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_skin_png_button")
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Impor PNG")
                            }
                            OutlinedButton(
                                onClick = {
                                    val safe = state.skinName.lowercase().replace(Regex("[^a-z0-9_]"), "_").ifBlank { "skin" }
                                    exportPngLauncher.launch("${safe}_64x64.png")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ekspor PNG")
                            }
                        }
                    }
                }
            }

            // Preset Templates Row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Template Skin Siap Pakai",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SkinPreset.entries.forEach { preset ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { viewModel.loadPreset(preset) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(preset.accentHex))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(preset.title, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Live 2D Front & Back Preview
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Pratinjau Karakter 64x64", style = MaterialTheme.typography.titleSmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Overlay", style = MaterialTheme.typography.bodySmall)
                                Spacer(modifier = Modifier.width(6.dp))
                                Switch(
                                    checked = state.showOverlayInPreview,
                                    onCheckedChange = viewModel::toggleShowOverlayPreview
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        MinecraftSkin2DPreview(
                            bitmap = state.bitmap,
                            model = state.selectedModel,
                            showOverlay = state.showOverlayInPreview
                        )
                    }
                }
            }

            // UV Body Part + Face + Layer Selector & Pixel Canvas
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Editor Piksel (${state.selectedPart.label} • ${state.selectedFace.label})",
                                style = MaterialTheme.typography.titleSmall
                            )
                            FilterChip(
                                selected = state.isOverlayLayer,
                                onClick = { viewModel.toggleOverlayLayer(!state.isOverlayLayer) },
                                label = { Text(if (state.isOverlayLayer) "Layer: Jaket/Topi" else "Layer: Dasar") },
                                leadingIcon = {
                                    Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }

                        // Body Part Selector
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SkinBodyPart.entries.forEach { part ->
                                FilterChip(
                                    selected = state.selectedPart == part,
                                    onClick = { viewModel.selectBodyPart(part) },
                                    label = { Text(part.label) }
                                )
                            }
                        }

                        // Face Selector
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SkinFace.entries.forEach { face ->
                                FilterChip(
                                    selected = state.selectedFace == face,
                                    onClick = { viewModel.selectFace(face) },
                                    label = { Text(face.label) }
                                )
                            }
                        }

                        // Pixel Grid Canvas
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            SkinPixelRegionCanvas(
                                bitmap = state.bitmap,
                                region = activeRegion,
                                onBeginStroke = viewModel::beginStroke,
                                onPaintCell = viewModel::applyToolAt
                            )
                        }

                        // Tools Row
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SkinTool.entries.forEach { tool ->
                                val icon = when (tool) {
                                    SkinTool.PENCIL -> Icons.Default.Brush
                                    SkinTool.ERASER -> Icons.Default.AutoFixHigh
                                    SkinTool.FILL -> Icons.Default.FormatColorFill
                                    SkinTool.EYEDROPPER -> Icons.Default.Colorize
                                }
                                FilterChip(
                                    selected = state.selectedTool == tool,
                                    onClick = { viewModel.selectTool(tool) },
                                    label = { Text(tool.label) },
                                    leadingIcon = {
                                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                )
                            }
                            FilterChip(
                                selected = state.mirrorPaint,
                                onClick = viewModel::toggleMirrorPaint,
                                label = { Text("Simetri") },
                                leadingIcon = {
                                    Icon(Icons.Default.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }

                        // Color Palette
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SKIN_PALETTE.forEach { colorInt ->
                                val selected = state.selectedColor == colorInt
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(colorInt))
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            viewModel.selectColor(colorInt)
                                            if (state.selectedTool == SkinTool.ERASER) {
                                                viewModel.selectTool(SkinTool.PENCIL)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = "Warna terpilih",
                                            tint = if (colorInt == 0xFFFFFFFF.toInt()) Color.Black else Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Save & Install Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.saveAndPackageSkin() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_skin_button")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Simpan Skin")
                            }
                            Button(
                                onClick = {
                                    viewModel.saveAndPackageSkin { mcpackFile ->
                                        when (val res = MinecraftInstallerHelper.launchAddonInMinecraft(context, mcpackFile)) {
                                            is InstallLaunchResult.LaunchedInMinecraft ->
                                                onShowSnackbar("Membuka Minecraft Bedrock untuk memasang Skin Pack...")
                                            is InstallLaunchResult.OpenedChooser ->
                                                onShowSnackbar("Pilih Minecraft Bedrock untuk impor .mcpack.")
                                            is InstallLaunchResult.Error ->
                                                onShowSnackbar(res.message)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("install_skin_pack_button")
                            ) {
                                Icon(Icons.Default.Face, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pasang .MCPACK")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkinPixelRegionCanvas(
    bitmap: Bitmap,
    region: SkinUvRegion,
    onBeginStroke: () -> Unit,
    onPaintCell: (Int, Int) -> Unit
) {
    val ratio = region.width.toFloat() / region.height.toFloat().coerceAtLeast(1f)
    Box(
        modifier = Modifier
            .widthIn(max = 260.dp)
            .fillMaxWidth(0.78f)
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(10.dp))
            .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .pointerInput(region) {
                detectTapGestures { offset ->
                    val cellW = size.width / region.width.toFloat()
                    val cellH = size.height / region.height.toFloat()
                    val lx = (offset.x / cellW).toInt().coerceIn(0, region.width - 1)
                    val ly = (offset.y / cellH).toInt().coerceIn(0, region.height - 1)
                    onBeginStroke()
                    onPaintCell(lx, ly)
                }
            }
            .pointerInput(region) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val cellW = size.width / region.width.toFloat()
                        val cellH = size.height / region.height.toFloat()
                        val lx = (offset.x / cellW).toInt().coerceIn(0, region.width - 1)
                        val ly = (offset.y / cellH).toInt().coerceIn(0, region.height - 1)
                        onBeginStroke()
                        onPaintCell(lx, ly)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val cellW = size.width / region.width.toFloat()
                        val cellH = size.height / region.height.toFloat()
                        val lx = (change.position.x / cellW).toInt().coerceIn(0, region.width - 1)
                        val ly = (change.position.y / cellH).toInt().coerceIn(0, region.height - 1)
                        onPaintCell(lx, ly)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellW = size.width / region.width.toFloat()
            val cellH = size.height / region.height.toFloat()

            for (row in 0 until region.height) {
                for (col in 0 until region.width) {
                    val left = col * cellW
                    val top = row * cellH
                    // Checkerboard background for transparent pixels
                    val bgShade = if ((row + col) % 2 == 0) Color(0xFF1A222D) else Color(0xFF232D3B)
                    drawRect(bgShade, Offset(left, top), Size(cellW + 0.5f, cellH + 0.5f))

                    val px = (region.x + col).coerceIn(0, SkinEditorEngine.SKIN_SIZE - 1)
                    val py = (region.y + row).coerceIn(0, SkinEditorEngine.SKIN_SIZE - 1)
                    val pixelColor = bitmap.getPixel(px, py)
                    if (android.graphics.Color.alpha(pixelColor) > 0) {
                        drawRect(
                            color = Color(pixelColor),
                            topLeft = Offset(left, top),
                            size = Size(cellW + 0.5f, cellH + 0.5f)
                        )
                    }
                }
            }

            // Crisp grid lines
            val gridColor = Color.White.copy(alpha = 0.14f)
            for (c in 1 until region.width) {
                val x = c * cellW
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            }
            for (r in 1 until region.height) {
                val y = r * cellH
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
        }
    }
}
