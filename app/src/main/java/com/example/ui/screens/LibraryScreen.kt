package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CustomSkinEntity
import com.example.data.local.PortedModEntity
import com.example.engine.InstallLaunchResult
import com.example.engine.MinecraftInstallerHelper
import com.example.ui.theme.CreeperGreen
import com.example.ui.theme.DiamondSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RedstoneTertiary
import com.example.ui.viewmodel.CreeperDeleteTarget
import com.example.ui.viewmodel.LibraryViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onEditSkinInStudio: (CustomSkinEntity) -> Unit,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val portedMods by viewModel.portedMods.collectAsStateWithLifecycle()
    val customSkins by viewModel.customSkins.collectAsStateWithLifecycle()

    var selectedCategory by remember { mutableIntStateOf(0) }
    var inspectMod by remember { mutableStateOf<PortedModEntity?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Riwayat & Pemasang Mod",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Pasang addon atau hapus riwayat dengan ledakan Creeper.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedCategory == 0,
                            onClick = { selectedCategory = 0 },
                            label = { Text("Mod (${portedMods.size})") },
                            modifier = Modifier.testTag("filter_mods_chip")
                        )
                        FilterChip(
                            selected = selectedCategory == 1,
                            onClick = { selectedCategory = 1 },
                            label = { Text("Skin (${customSkins.size})") },
                            modifier = Modifier.testTag("filter_skins_chip")
                        )
                    }

                    val hasItems = if (selectedCategory == 0) portedMods.isNotEmpty() else customSkins.isNotEmpty()
                    if (hasItems) {
                        TextButton(
                            onClick = {
                                if (selectedCategory == 0) {
                                    viewModel.triggerCreeperDelete(CreeperDeleteTarget.AllMods(portedMods))
                                } else {
                                    viewModel.triggerCreeperDelete(CreeperDeleteTarget.AllSkins(customSkins))
                                }
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = RedstoneTertiary),
                            modifier = Modifier.testTag("clear_all_history_button")
                        ) {
                            Icon(
                                Icons.Default.DeleteForever,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ledakkan Semua")
                        }
                    }
                }
            }

            if (selectedCategory == 0) {
                if (portedMods.isEmpty()) {
                    item {
                        EmptyLibraryCard(
                            icon = Icons.Default.Extension,
                            title = "Belum Ada Riwayat Porting",
                            subtitle = "Konversi file .jar Java di tab Porting Mod agar paket .mcaddon tersimpan di sini."
                        )
                    }
                } else {
                    items(portedMods, key = { it.id }) { mod ->
                        PortedModHistoryCard(
                            mod = mod,
                            onInstall = {
                                val file = File(mod.mcaddonPath)
                                when (val res = MinecraftInstallerHelper.launchAddonInMinecraft(context, file)) {
                                    is InstallLaunchResult.LaunchedInMinecraft ->
                                        onShowSnackbar("Membuka Minecraft Bedrock...")
                                    is InstallLaunchResult.OpenedChooser ->
                                        onShowSnackbar("Pilih Minecraft Bedrock dari daftar aplikasi.")
                                    is InstallLaunchResult.Error ->
                                        onShowSnackbar(res.message)
                                }
                            },
                            onShare = {
                                MinecraftInstallerHelper.sharePackageFile(context, File(mod.mcaddonPath))
                            },
                            onInspect = { inspectMod = mod },
                            onCreeperDelete = {
                                viewModel.triggerCreeperDelete(CreeperDeleteTarget.SingleMod(mod))
                            }
                        )
                    }
                }
            } else {
                if (customSkins.isEmpty()) {
                    item {
                        EmptyLibraryCard(
                            icon = Icons.Default.Face,
                            title = "Belum Ada Skin Tersimpan",
                            subtitle = "Buat atau impor skin di tab Skin Studio lalu simpan untuk memasangnya."
                        )
                    }
                } else {
                    items(customSkins, key = { it.id }) { skin ->
                        CustomSkinHistoryCard(
                            skin = skin,
                            onInstall = {
                                val file = File(skin.mcpackPath)
                                when (val res = MinecraftInstallerHelper.launchAddonInMinecraft(context, file)) {
                                    is InstallLaunchResult.LaunchedInMinecraft ->
                                        onShowSnackbar("Memasang Skin Pack ke Minecraft...")
                                    is InstallLaunchResult.OpenedChooser ->
                                        onShowSnackbar("Pilih Minecraft Bedrock untuk impor skin.")
                                    is InstallLaunchResult.Error ->
                                        onShowSnackbar(res.message)
                                }
                            },
                            onEdit = { onEditSkinInStudio(skin) },
                            onCreeperDelete = {
                                viewModel.triggerCreeperDelete(CreeperDeleteTarget.SingleSkin(skin))
                            }
                        )
                    }
                }
            }
        }
    }

    inspectMod?.let { mod ->
        ModCodeInspectorDialog(mod = mod, onDismiss = { inspectMod = null })
    }
}

@Composable
private fun PortedModHistoryCard(
    mod: PortedModEntity,
    onInstall: () -> Unit,
    onShare: () -> Unit,
    onInspect: () -> Unit,
    onCreeperDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "${mod.compatibilityScore}% Kompatibel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = mod.modLoader,
                            style = MaterialTheme.typography.labelSmall,
                            color = DiamondSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(mod.modName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${mod.jarFileName} • Bedrock ${mod.targetBedrockVersion} • ${formatDate(mod.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onCreeperDelete,
                    modifier = Modifier.testTag("creeper_delete_mod_${mod.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = "Hapus dengan ledakan Creeper",
                        tint = CreeperGreen
                    )
                }
            }

            Text(
                text = "${mod.blocksCount} Blok • ${mod.itemsCount} Item • ${mod.entitiesCount} Entitas",
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onInstall,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Extension, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pasang")
                }
                OutlinedButton(onClick = onInspect) {
                    Icon(Icons.Default.Code, contentDescription = "Lihat kode", modifier = Modifier.size(16.dp))
                }
                OutlinedButton(onClick = onShare) {
                    Icon(Icons.Default.Share, contentDescription = "Bagikan", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun CustomSkinHistoryCard(
    skin: CustomSkinEntity,
    onInstall: () -> Unit,
    onEdit: () -> Unit,
    onCreeperDelete: () -> Unit
) {
    val avatarBitmap = remember(skin.pngFilePath) {
        runCatching { BitmapFactory.decodeFile(skin.pngFilePath) }.getOrNull()
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Crisp pixel head preview
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (avatarBitmap != null) {
                    val img = remember(avatarBitmap) { avatarBitmap.asImageBitmap() }
                    Canvas(modifier = Modifier.size(44.dp)) {
                        drawImage(
                            image = img,
                            srcOffset = IntOffset(8, 8),
                            srcSize = IntSize(8, 8),
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                            filterQuality = FilterQuality.None
                        )
                    }
                } else {
                    Icon(Icons.Default.Face, contentDescription = null)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(skin.skinName, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${if (skin.modelType.contains("SLIM")) "Slim (Alex)" else "Classic (Steve)"} • ${formatDate(skin.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onInstall,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Pasang", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onEdit,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            IconButton(
                onClick = onCreeperDelete,
                modifier = Modifier.testTag("creeper_delete_skin_${skin.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = "Hapus skin dengan ledakan Creeper",
                    tint = CreeperGreen
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ModCodeInspectorDialog(
    mod: PortedModEntity,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Preview Output: ${mod.modName}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (mod.blockJsonPreview.isNotBlank()) {
                    CodeSnippetBox("Sample Block JSON", mod.blockJsonPreview)
                }
                if (mod.itemJsonPreview.isNotBlank()) {
                    CodeSnippetBox("Sample Item JSON", mod.itemJsonPreview)
                }
                if (mod.entityJsonPreview.isNotBlank()) {
                    CodeSnippetBox("Sample Entity JSON", mod.entityJsonPreview)
                }
                if (mod.scriptApiPreview.isNotBlank()) {
                    CodeSnippetBox("scripts/main.js", mod.scriptApiPreview)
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

@Composable
private fun CodeSnippetBox(label: String, code: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = EmeraldPrimary)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF090C10))
                .horizontalScroll(rememberScrollState())
                .padding(10.dp)
        ) {
            Text(
                text = code,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFCCE5D8)
            )
        }
    }
}

private fun formatDate(millis: Long): String {
    return SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date(millis))
}
