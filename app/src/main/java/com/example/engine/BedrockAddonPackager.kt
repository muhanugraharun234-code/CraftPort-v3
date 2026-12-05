package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.example.model.JarAnalysisResult
import com.example.model.MinecraftSkinModel
import com.example.model.ModPortingAiResult
import com.example.model.PackagedAddonResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object BedrockAddonPackager {

    suspend fun packageMcAddon(
        context: Context,
        analysis: JarAnalysisResult,
        aiResult: ModPortingAiResult
    ): PackagedAddonResult = withContext(Dispatchers.IO) {
        val packsDir = File(context.filesDir, "packs").apply { mkdirs() }
        val safeModId = analysis.modId.ifBlank { "ported_mod" }
        val outputFile = File(packsDir, "${safeModId}_bedrock.mcaddon")

        val bpHeaderUuid = UUID.randomUUID().toString()
        val bpDataModuleUuid = UUID.randomUUID().toString()
        val bpScriptModuleUuid = UUID.randomUUID().toString()
        val rpHeaderUuid = UUID.randomUUID().toString()
        val rpModuleUuid = UUID.randomUUID().toString()

        val hasScript = aiResult.scriptApiMainJs.isNotBlank()

        val bpManifest = buildBehaviorManifest(
            modName = analysis.modName,
            description = analysis.description,
            headerUuid = bpHeaderUuid,
            dataModuleUuid = bpDataModuleUuid,
            scriptModuleUuid = bpScriptModuleUuid,
            rpHeaderUuid = rpHeaderUuid,
            includeScript = hasScript
        )

        val rpManifest = buildResourceManifest(
            modName = analysis.modName,
            description = analysis.description,
            headerUuid = rpHeaderUuid,
            moduleUuid = rpModuleUuid
        )

        val iconBytes = generatePackIconPng()
        var packagedCount = 0

        ZipOutputStream(FileOutputStream(outputFile)).use { zos ->
            fun writeTextEntry(path: String, content: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
                packagedCount++
            }

            fun writeBytesEntry(path: String, bytes: ByteArray) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(bytes)
                zos.closeEntry()
                packagedCount++
            }

            // Behavior Pack root
            writeTextEntry("behavior_pack/manifest.json", bpManifest)
            writeBytesEntry("behavior_pack/pack_icon.png", iconBytes)

            val bpLangBuilder = StringBuilder()
            bpLangBuilder.appendLine("pack.name=${analysis.modName} BP")
            bpLangBuilder.appendLine("pack.description=Ported from Java (${analysis.modLoader.label}) via BedrockForge AI")

            aiResult.detectedBlocks.forEach { block ->
                val shortId = block.identifier.substringAfter(":")
                writeTextEntry("behavior_pack/blocks/$shortId.json", block.bedrockBlockJson)
                bpLangBuilder.appendLine("tile.${block.identifier}.name=${block.displayName}")
            }

            aiResult.detectedItems.forEach { item ->
                val shortId = item.identifier.substringAfter(":")
                writeTextEntry("behavior_pack/items/$shortId.json", item.bedrockItemJson)
                bpLangBuilder.appendLine("item.${item.identifier}.name=${item.displayName}")
            }

            aiResult.detectedEntities.forEach { entity ->
                val shortId = entity.identifier.substringAfter(":")
                writeTextEntry("behavior_pack/entities/$shortId.json", entity.bedrockEntityBehaviorJson)
                bpLangBuilder.appendLine("entity.${entity.identifier}.name=${entity.displayName}")
            }

            if (hasScript) {
                writeTextEntry("behavior_pack/scripts/main.js", aiResult.scriptApiMainJs)
            }
            writeTextEntry("behavior_pack/texts/en_US.lang", bpLangBuilder.toString())

            // Resource Pack root
            writeTextEntry("resource_pack/manifest.json", rpManifest)
            writeBytesEntry("resource_pack/pack_icon.png", iconBytes)
            writeTextEntry(
                "resource_pack/texts/en_US.lang",
                "pack.name=${analysis.modName} RP\npack.description=Textures & assets ported from ${analysis.jarFileName}\n"
            )

            // Texture mappings & PNGs
            val terrainTextures = JSONObject()
            val itemTextures = JSONObject()

            aiResult.detectedBlocks.forEach { block ->
                val shortId = block.identifier.substringAfter(":")
                val matchedPng = findMatchingTexture(analysis.extractedTextures, shortId)
                    ?: generateFallbackTexturePng(0xFF2EE59D.toInt())
                val texRelPath = "textures/blocks/$shortId"
                writeBytesEntry("resource_pack/$texRelPath.png", matchedPng)
                terrainTextures.put(
                    shortId,
                    JSONObject().put("textures", texRelPath)
                )
            }

            aiResult.detectedItems.forEach { item ->
                val shortId = item.identifier.substringAfter(":")
                val matchedPng = findMatchingTexture(analysis.extractedTextures, shortId)
                    ?: generateFallbackTexturePng(0xFF40C4FF.toInt())
                val texRelPath = "textures/items/$shortId"
                writeBytesEntry("resource_pack/$texRelPath.png", matchedPng)
                itemTextures.put(
                    shortId,
                    JSONObject().put("textures", texRelPath)
                )
            }

            aiResult.detectedEntities.forEach { entity ->
                val shortId = entity.identifier.substringAfter(":")
                val matchedPng = findMatchingTexture(analysis.extractedTextures, shortId)
                if (matchedPng != null) {
                    writeBytesEntry("resource_pack/textures/entity/$shortId.png", matchedPng)
                }
            }

            val terrainRoot = JSONObject()
                .put("resource_pack_name", safeModId)
                .put("texture_name", "atlas.terrain")
                .put("padding", 8)
                .put("num_mip_levels", 4)
                .put("texture_data", terrainTextures)

            val itemRoot = JSONObject()
                .put("resource_pack_name", safeModId)
                .put("texture_name", "atlas.items")
                .put("texture_data", itemTextures)

            writeTextEntry("resource_pack/textures/terrain_texture.json", terrainRoot.toString(2))
            writeTextEntry("resource_pack/textures/item_texture.json", itemRoot.toString(2))
        }

        PackagedAddonResult(
            fileName = outputFile.name,
            absolutePath = outputFile.absolutePath,
            sizeBytes = outputFile.length(),
            behaviorPackManifestJson = bpManifest,
            resourcePackManifestJson = rpManifest,
            packagedFilesCount = packagedCount
        )
    }

    suspend fun packageSkinMcPack(
        context: Context,
        skinName: String,
        skinModel: MinecraftSkinModel,
        skinPngBytes: ByteArray
    ): File = withContext(Dispatchers.IO) {
        val packsDir = File(context.filesDir, "packs").apply { mkdirs() }
        val safeId = skinName.lowercase().replace(Regex("[^a-z0-9_]"), "_").ifBlank { "custom_skin" }
        val outFile = File(packsDir, "${safeId}_skinpack.mcpack")

        val headerUuid = UUID.randomUUID().toString()
        val moduleUuid = UUID.randomUUID().toString()

        val manifest = JSONObject()
            .put("format_version", 2)
            .put(
                "header",
                JSONObject()
                    .put("name", "$skinName Skin Pack")
                    .put("uuid", headerUuid)
                    .put("version", JSONArray(listOf(1, 0, 0)))
            )
            .put(
                "modules",
                JSONArray().put(
                    JSONObject()
                        .put("type", "skin_pack")
                        .put("uuid", moduleUuid)
                        .put("version", JSONArray(listOf(1, 0, 0)))
                )
            )
            .toString(2)

        val skinsJson = JSONObject()
            .put("serialize_name", safeId)
            .put("localization_name", safeId)
            .put(
                "skins",
                JSONArray().put(
                    JSONObject()
                        .put("localization_name", safeId)
                        .put("geometry", skinModel.geometryName)
                        .put("texture", "skin.png")
                        .put("type", "free")
                )
            )
            .toString(2)

        val langContent = "skinpack.$safeId=$skinName Pack\nskin.$safeId.$safeId=$skinName\n"

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun writeEntry(name: String, data: ByteArray) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(data)
                zos.closeEntry()
            }
            writeEntry("manifest.json", manifest.toByteArray(Charsets.UTF_8))
            writeEntry("skins.json", skinsJson.toByteArray(Charsets.UTF_8))
            writeEntry("texts/en_US.lang", langContent.toByteArray(Charsets.UTF_8))
            writeEntry("skin.png", skinPngBytes)
        }

        outFile
    }

    private fun buildBehaviorManifest(
        modName: String,
        description: String,
        headerUuid: String,
        dataModuleUuid: String,
        scriptModuleUuid: String,
        rpHeaderUuid: String,
        includeScript: Boolean
    ): String {
        val modules = JSONArray().put(
            JSONObject()
                .put("type", "data")
                .put("uuid", dataModuleUuid)
                .put("version", JSONArray(listOf(1, 0, 0)))
        )
        if (includeScript) {
            modules.put(
                JSONObject()
                    .put("type", "script")
                    .put("language", "javascript")
                    .put("uuid", scriptModuleUuid)
                    .put("version", JSONArray(listOf(1, 0, 0)))
                    .put("entry", "scripts/main.js")
            )
        }

        val dependencies = JSONArray().put(
            JSONObject()
                .put("uuid", rpHeaderUuid)
                .put("version", JSONArray(listOf(1, 0, 0)))
        )
        if (includeScript) {
            dependencies.put(
                JSONObject()
                    .put("module_name", "@minecraft/server")
                    .put("version", "1.14.0")
            )
        }

        return JSONObject()
            .put("format_version", 2)
            .put(
                "header",
                JSONObject()
                    .put("name", "$modName (BP)")
                    .put("description", description.take(180))
                    .put("uuid", headerUuid)
                    .put("version", JSONArray(listOf(1, 0, 0)))
                    .put("min_engine_version", JSONArray(listOf(1, 21, 50)))
            )
            .put("modules", modules)
            .put("dependencies", dependencies)
            .toString(2)
    }

    private fun buildResourceManifest(
        modName: String,
        description: String,
        headerUuid: String,
        moduleUuid: String
    ): String {
        return JSONObject()
            .put("format_version", 2)
            .put(
                "header",
                JSONObject()
                    .put("name", "$modName (RP)")
                    .put("description", description.take(180))
                    .put("uuid", headerUuid)
                    .put("version", JSONArray(listOf(1, 0, 0)))
                    .put("min_engine_version", JSONArray(listOf(1, 21, 50)))
            )
            .put(
                "modules",
                JSONArray().put(
                    JSONObject()
                        .put("type", "resources")
                        .put("uuid", moduleUuid)
                        .put("version", JSONArray(listOf(1, 0, 0)))
                )
            )
            .toString(2)
    }

    private fun findMatchingTexture(
        textures: Map<String, ByteArray>,
        shortId: String
    ): ByteArray? {
        return textures.entries.firstOrNull { (path, _) ->
            path.substringAfterLast("/").substringBeforeLast(".png").equals(shortId, ignoreCase = true)
        }?.value
    }

    private fun generateFallbackTexturePng(colorInt: Int): ByteArray {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(colorInt)
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
        bmp.recycle()
        return baos.toByteArray()
    }

    private fun generatePackIconPng(): ByteArray {
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFF111820.toInt())
        val paint = Paint().apply {
            color = 0xFF2EE59D.toInt()
            isAntiAlias = false
        }
        canvas.drawRect(24f, 24f, 104f, 104f, paint)
        paint.color = 0xFF0E1117.toInt()
        canvas.drawRect(38f, 38f, 90f, 90f, paint)
        paint.color = 0xFF40C4FF.toInt()
        canvas.drawRect(50f, 50f, 78f, 78f, paint)
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
        bmp.recycle()
        return baos.toByteArray()
    }
}
