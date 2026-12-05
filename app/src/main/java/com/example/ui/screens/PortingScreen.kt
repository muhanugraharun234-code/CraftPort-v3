package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.engine.InstallLaunchResult
import com.example.engine.MinecraftInstallerHelper
import com.example.model.JarAnalysisResult
import com.example.model.ModPortingAiResult
import com.example.model.PackagedAddonResult
import com.example.ui.components.FloatingVoxelParticlesBackground
import com.example.ui.components.VoxelCraftingForgeProgress
import com.example.ui.theme.DiamondSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RedstoneTertiary
import com.example.ui.viewmodel.AssistantChatMessage
import com.example.ui.viewmodel.ModPorterViewModel
import com.example.ui.viewmodel.PortingUiState
import java.io.File

@Composable
fun PortingScreen(
    viewModel: ModPorterViewModel,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val assistantMessages by viewModel.assistantMessages.collectAsStateWithLifecycle()
    val isAssistantLoading by viewModel.isAssistantLoading.collectAsStateWithLifecycle()
    val assistantError by viewModel.assistantError.collectAsStateWithLifecycle()

    var showSchemaDialog by remember { mutableStateOf(false) }

    val jarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.inspectJarUri(uri)
        }
    }

    var pendingExportFile by remember { mutableStateOf<File?>(null) }
    val saveDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destUri: Uri? ->
        val src = pendingExportFile
        if (destUri != null && src != null && src.exists()) {
            runCatching {
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    src.inputStream().use { inp -> inp.copyTo(out) }
                }
            }.onSuccess {
                onShowSnackbar("Berhasil menyimpan ${src.name}")
            }.onFailure {
                onShowSnackbar("Gagal menyimpan file: ${it.localizedMessage}")
            }
        }
        pendingExportFile = null
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ForgeHeroHeader(
                    onPickJar = {
                        jarPickerLauncher.launch(
                            arrayOf(
                                "application/java-archive",
                                "application/x-jar",
                                "application/zip",
                                "*/*"
                            )
                        )
                    },
                    onSampleJar = { viewModel.loadAndInspectSampleJar() },
                    onOpenSchema = { showSchemaDialog = true }
                )
            }

            item {
                PortingConfigCard(
                    targetVersion = settings.targetBedrockVersion,
                    includeScriptApi = settings.includeScriptApi,
                    onSelectVersion = viewModel::setTargetBedrockVersion,
                    onToggleScriptApi = viewModel::setIncludeScriptApi
                )
            }

            item {
                when (val state = uiState) {
                    is PortingUiState.Idle -> {
                        EmptyPortingGuideCard()
                    }
                    is PortingUiState.InspectingJar -> {
                        VoxelCraftingForgeProgress(
                            statusTitle = "Memindai Arsip Java .JAR",
                            statusSubtitle = "Mengekstrak blockstates, item, entitas, dan tekstur dari ${state.fileName}..."
                        )
                    }
                    is PortingUiState.JarAnalyzed -> {
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + slideInVertically { it / 4 }
                        ) {
                            JarAnalysisCard(
                                analysis = state.analysis,
                                onConvertWithAi = { viewModel.runAiPorting(state.analysis) },
                                onReset = viewModel::resetToIdle
                            )
                        }
                    }
                    is PortingUiState.AiConverting -> {
                        VoxelCraftingForgeProgress(
                            statusTitle = "Gemini AI Menempa Addon Bedrock",
                            statusSubtitle = state.progressLabel
                        )
                    }
                    is PortingUiState.Ready -> {
                        PortingResultSection(
                            analysis = state.analysis,
                            aiResult = state.aiResult,
                            packaged = state.packagedAddon,
                            assistantMessages = assistantMessages,
                            isAssistantLoading = isAssistantLoading,
                            assistantError = assistantError,
                            onSendAssistant = viewModel::sendAssistantMessage,
                            onInstallMinecraft = {
                                val file = File(state.packagedAddon.absolutePath)
                                when (val res = MinecraftInstallerHelper.launchAddonInMinecraft(context, file)) {
                                    is InstallLaunchResult.LaunchedInMinecraft ->
                                        onShowSnackbar("Membuka Minecraft Bedrock untuk mengimpor ${file.name}...")
                                    is InstallLaunchResult.OpenedChooser ->
                                        onShowSnackbar("Pilih Minecraft Bedrock dari daftar aplikasi.")
                                    is InstallLaunchResult.Error ->
                                        onShowSnackbar(res.message)
                                }
                            },
                            onSaveFile = {
                                pendingExportFile = File(state.packagedAddon.absolutePath)
                                saveDocLauncher.launch(state.packagedAddon.fileName)
                            },
                            onShareFile = {
                                MinecraftInstallerHelper.sharePackageFile(
                                    context,
                                    File(state.packagedAddon.absolutePath)
                                )
                            },
                            onCopyCode = { label, text ->
                                copyToClipboard(context, label, text)
                                onShowSnackbar("$label disalin ke clipboard.")
                            },
                            onReset = viewModel::resetToIdle
                        )
                    }
                    is PortingUiState.Error -> {
                        ErrorPortingCard(
                            message = state.message,
                            canRetry = state.lastAnalysis != null,
                            onRetry = {
                                state.lastAnalysis?.let { viewModel.runAiPorting(it) }
                            },
                            onReset = viewModel::resetToIdle
                        )
                    }
                }
            }
        }
    }

    if (showSchemaDialog) {
        AiSchemaBlueprintDialog(onDismiss = { showSchemaDialog = false })
    }
}

@Composable
private fun ForgeHeroHeader(
    onPickJar: () -> Unit,
    onSampleJar: () -> Unit,
    onOpenSchema: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(215.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_forge_hero),
                contentDescription = "Ilustrasi bengkel tempa BedrockForge",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color(0xFF0B0F14).copy(alpha = 0.92f)
                            )
                        )
                    )
            )
            FloatingVoxelParticlesBackground(modifier = Modifier.fillMaxSize())

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Java .JAR → Bedrock .MCADDON",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    AssistChip(
                        onClick = onOpenSchema,
                        label = { Text(stringResource(R.string.action_schema_blueprint)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.AccountTree,
                                contentDescription = "Lihat Skema AI",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("open_ai_schema_button")
                    )
                }

                Column {
                    Text(
                        text = "BedrockForge AI Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Deteksi blok, item, dan entitas mod Java lalu tempa menjadi Behavior & Resource Pack Bedrock siap pasang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD0DCE8)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onPickJar,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_jar_button")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_pick_jar))
                        }
                        OutlinedButton(
                            onClick = onSampleJar,
                            modifier = Modifier.testTag("sample_jar_button"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Icon(Icons.Default.Extension, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sample .JAR")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortingConfigCard(
    targetVersion: String,
    includeScriptApi: Boolean,
    onSelectVersion: (String) -> Unit,
    onToggleScriptApi: (Boolean) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Konfigurasi Target Bedrock",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("1.21.50", "1.21.40", "1.20.80").forEach { ver ->
                    FilterChip(
                        selected = targetVersion == ver,
                        onClick = { onSelectVersion(ver) },
                        label = { Text("Bedrock $ver") },
                        modifier = Modifier.testTag("version_chip_$ver")
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hasilkan Skrip @minecraft/server",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Konversi logika event Java ke Behavior Pack scripts/main.js",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = includeScriptApi,
                    onCheckedChange = onToggleScriptApi,
                    modifier = Modifier.testTag("script_api_switch")
                )
            }
        }
    }
}

@Composable
private fun EmptyPortingGuideCard() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Alur Porting Otomatis",
                style = MaterialTheme.typography.titleMedium
            )
            StepLine("1", "Pilih mod .jar (Forge, NeoForge, Fabric, Quilt) atau klik Sample .JAR.")
            StepLine("2", "Pemindai ZIP lokal mendeteksi blok, item, entitas, resep, dan tekstur PNG.")
            StepLine("3", "Skema Gemini AI memetakan aset Java ke JSON Bedrock + @minecraft/server.")
            StepLine("4", "Paket .mcaddon dibuat otomatis dan bisa langsung dipasang ke Minecraft.")
        }
    }
}

@Composable
private fun StepLine(num: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = num,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun JarAnalysisCard(
    analysis: JarAnalysisResult,
    onConvertWithAi: () -> Unit,
    onReset: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = analysis.modLoader.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = analysis.modName,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "ID: ${analysis.modId} • v${analysis.modVersion} • ${analysis.totalZipEntries} entri ZIP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onReset) {
                    Icon(Icons.Default.Refresh, contentDescription = "Pilih ulang file")
                }
            }

            Text(
                text = analysis.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssetStatPill(
                    icon = Icons.Default.ViewInAr,
                    label = "Blok",
                    count = analysis.detectedBlocks.size,
                    tint = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                AssetStatPill(
                    icon = Icons.Default.Inventory2,
                    label = "Item",
                    count = analysis.detectedItems.size,
                    tint = DiamondSecondary,
                    modifier = Modifier.weight(1f)
                )
                AssetStatPill(
                    icon = Icons.Default.Pets,
                    label = "Entitas",
                    count = analysis.detectedEntities.size,
                    tint = GoldAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            if (analysis.extractedTextures.isNotEmpty()) {
                Text(
                    text = "${analysis.extractedTextures.size} tekstur PNG diekstrak dari arsip .jar untuk Resource Pack.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Button(
                onClick = onConvertWithAi,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("convert_with_ai_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_convert_ai))
            }
        }
    }
}

@Composable
private fun AssetStatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    count: Int,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PortingResultSection(
    analysis: JarAnalysisResult,
    aiResult: ModPortingAiResult,
    packaged: PackagedAddonResult,
    assistantMessages: List<AssistantChatMessage>,
    isAssistantLoading: Boolean,
    assistantError: String?,
    onSendAssistant: (String) -> Unit,
    onInstallMinecraft: () -> Unit,
    onSaveFile: () -> Unit,
    onShareFile: () -> Unit,
    onCopyCode: (String, String) -> Unit,
    onReset: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "Blok (${aiResult.detectedBlocks.size})",
        "Item (${aiResult.detectedItems.size})",
        "Entitas (${aiResult.detectedEntities.size})",
        "Script API",
        "Asisten AI"
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Install & Summary Card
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "${analysis.modName} Siap!",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${packaged.fileName} (${packaged.packagedFilesCount} file) • Target ${aiResult.targetBedrockVersion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${aiResult.compatibilityScore}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Text(
                    text = aiResult.portingSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (aiResult.portingWarnings.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = GoldAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Catatan Kompatibilitas",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GoldAccent
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            aiResult.portingWarnings.forEach { warn ->
                                Text(
                                    text = "• $warn",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onInstallMinecraft,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("install_addon_button")
                ) {
                    Icon(Icons.Default.Extension, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_install_minecraft))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSaveFile,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan")
                    }
                    OutlinedButton(
                        onClick = onShareFile,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan")
                    }
                    OutlinedButton(onClick = onReset) {
                        Icon(Icons.Default.Refresh, contentDescription = "Konversi mod lain", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Code & AI Assistant Tabs
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 0.dp
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                if (aiResult.detectedBlocks.isEmpty()) {
                    EmptyTabHint("Tidak ada blok khusus yang terdeteksi di arsip .jar ini.")
                } else {
                    aiResult.detectedBlocks.forEach { block ->
                        CodePreviewCard(
                            title = block.displayName,
                            subtitle = "${block.identifier} • Destroy: ${block.destroyTime}s • Light: ${block.lightEmission}",
                            badge = block.compatibilityLevel,
                            notes = block.notes,
                            code = block.bedrockBlockJson,
                            onCopy = { onCopyCode(block.displayName, block.bedrockBlockJson) }
                        )
                    }
                }
            }
            1 -> {
                if (aiResult.detectedItems.isEmpty()) {
                    EmptyTabHint("Tidak ada item khusus yang terdeteksi di arsip .jar ini.")
                } else {
                    aiResult.detectedItems.forEach { item ->
                        CodePreviewCard(
                            title = item.displayName,
                            subtitle = "${item.identifier} • Stack: ${item.maxStackSize} • Stat: ${item.attackDamageOrNutrition}",
                            badge = item.compatibilityLevel,
                            notes = item.notes,
                            code = item.bedrockItemJson,
                            onCopy = { onCopyCode(item.displayName, item.bedrockItemJson) }
                        )
                    }
                }
            }
            2 -> {
                if (aiResult.detectedEntities.isEmpty()) {
                    EmptyTabHint("Tidak ada entitas khusus yang terdeteksi di arsip .jar ini.")
                } else {
                    aiResult.detectedEntities.forEach { entity ->
                        CodePreviewCard(
                            title = entity.displayName,
                            subtitle = "${entity.identifier} • HP: ${entity.health} • Speed: ${entity.movementSpeed}",
                            badge = entity.compatibilityLevel,
                            notes = "${entity.notes}\nSpawn: ${entity.spawnRuleNote}",
                            code = entity.bedrockEntityBehaviorJson,
                            onCopy = { onCopyCode(entity.displayName, entity.bedrockEntityBehaviorJson) }
                        )
                    }
                }
            }
            3 -> {
                CodePreviewCard(
                    title = "behavior_pack/scripts/main.js",
                    subtitle = "@minecraft/server ES Module Script",
                    badge = "SCRIPT API",
                    notes = "Manifest Behavior Pack sudah otomatis menautkan dependency @minecraft/server 1.14.0.",
                    code = aiResult.scriptApiMainJs.ifBlank { "// Tidak ada script API aktif" },
                    onCopy = { onCopyCode("scripts/main.js", aiResult.scriptApiMainJs) }
                )
            }
            4 -> {
                AiPortingAssistantPanel(
                    messages = assistantMessages,
                    isLoading = isAssistantLoading,
                    error = assistantError,
                    onSend = onSendAssistant
                )
            }
        }
    }
}

@Composable
private fun CodePreviewCard(
    title: String,
    subtitle: String,
    badge: String,
    notes: String,
    code: String,
    onCopy: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    IconButton(onClick = onCopy) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Salin kode", modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (notes.isNotBlank()) {
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF090C10))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = code,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9CE5C0)
                )
            }
        }
    }
}

@Composable
private fun AiPortingAssistantPanel(
    messages: List<AssistantChatMessage>,
    isLoading: Boolean,
    error: String?,
    onSend: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Asisten AI BedrockForge",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "Minta Gemini AI memodifikasi JSON blok/item atau menambahkan logika @minecraft/server baru.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Tambahkan efek partikel saat item dipakai",
                    "Buat blok memancarkan cahaya level 15",
                    "Jelaskan cara pasang di Minecraft HP"
                ).forEach { suggestion ->
                    AssistChip(
                        onClick = { onSend(suggestion) },
                        label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            messages.forEach { msg ->
                Surface(
                    color = if (msg.isUser) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg.text,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (isLoading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Gemini AI sedang menyusun jawaban...", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (error != null) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = RedstoneTertiary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Tanya atau minta ubah skrip...") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("assistant_input"),
                    singleLine = true
                )
                IconButton(
                    onClick = {
                        if (input.isNotBlank()) {
                            onSend(input)
                            input = ""
                        }
                    },
                    enabled = !isLoading && input.isNotBlank(),
                    modifier = Modifier.testTag("assistant_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim pesan ke AI")
                }
            }
        }
    }
}

@Composable
private fun EmptyTabHint(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        )
    }
}

@Composable
private fun ErrorPortingCard(
    message: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onReset: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Proses Porting Terhenti",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canRetry) {
                    Button(onClick = onRetry) {
                        Text("Coba Lagi")
                    }
                }
                OutlinedButton(onClick = onReset) {
                    Text("Pilih File Lain")
                }
            }
        }
    }
}

@Composable
private fun AiSchemaBlueprintDialog(onDismiss: () -> Unit) {
    val schemaOverview = remember {
        """
        {
          "targetBedrockVersion": "1.21.50",
          "compatibilityScore": "0..100",
          "portingSummary": "Strategi loader Forge/Fabric -> Bedrock",
          "detectedBlocks": [
            {
              "identifier": "modid:block_id",
              "destroyTime": 2.5,
              "lightEmission": 0..15,
              "bedrockBlockJson": "format_version 1.21.50 minecraft:block"
            }
          ],
          "detectedItems": [
            {
              "identifier": "modid:item_id",
              "maxStackSize": 1..64,
              "attackDamageOrNutrition": 6,
              "bedrockItemJson": "format_version 1.21.50 minecraft:item"
            }
          ],
          "detectedEntities": [
            {
              "identifier": "modid:entity_id",
              "health": 40,
              "movementSpeed": 0.28,
              "bedrockEntityBehaviorJson": "format_version 1.21.50 minecraft:entity"
            }
          ],
          "scriptApiMainJs": "@minecraft/server (1.14.0) event hooks",
          "portingWarnings": ["Mixin / bytecode caveats"]
        }
        """.trimIndent()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Code, contentDescription = null) },
        title = { Text("Skema Sistem AI BedrockForge") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Arsitektur Gemini AI Logic menggunakan Schema.obj terstruktur untuk memetakan aset Java (.jar) menjadi JSON Bedrock & Script API Behavior Pack:",
                    style = MaterialTheme.typography.bodySmall
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF090C10))
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = schemaOverview,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPrimary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
