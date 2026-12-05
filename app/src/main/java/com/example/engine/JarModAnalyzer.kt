package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.model.JarAnalysisResult
import com.example.model.JarDetectedAsset
import com.example.model.ModLoaderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object JarModAnalyzer {

    private const val MAX_TEXT_READ_BYTES = 16 * 1024
    private const val MAX_TEXTURE_BYTES = 512 * 1024
    private const val MAX_TEXTURES_TOTAL = 40

    suspend fun analyzeJarStream(
        inputStream: InputStream,
        fileName: String,
        fileSizeBytes: Long
    ): JarAnalysisResult = withContext(Dispatchers.IO) {
        var modId = fileName.substringBeforeLast(".").lowercase()
            .replace(Regex("[^a-z0-9_]"), "_")
            .take(24)
            .ifBlank { "custom_mod" }
        var modName = fileName.substringBeforeLast(".")
        var modVersion = "1.0.0"
        var modLoader = ModLoaderType.UNKNOWN
        var authors = "Modder"
        var description = "Minecraft Java mod archive analyzed by BedrockForge."

        var totalEntries = 0
        val blockAssets = linkedMapOf<String, JarDetectedAsset>()
        val itemAssets = linkedMapOf<String, JarDetectedAsset>()
        val entityAssets = linkedMapOf<String, JarDetectedAsset>()
        val recipes = mutableListOf<String>()
        val javaClassHints = mutableListOf<String>()
        val langMap = linkedMapOf<String, String>()
        val extractedTextures = linkedMapOf<String, ByteArray>()

        ZipInputStream(inputStream.buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                totalEntries++
                val name = entry.name
                if (!entry.isDirectory) {
                    when {
                        name == "fabric.mod.json" -> {
                            modLoader = ModLoaderType.FABRIC
                            val text = readTextBounded(zip)
                            runCatching {
                                val json = Json.parseToJsonElement(text).jsonObject
                                modId = json["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: modId
                                modName = json["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: modName
                                modVersion = json["version"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: modVersion
                                description = json["description"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: description
                                val authArray = json["authors"]?.jsonArray
                                if (!authArray.isNullOrEmpty()) {
                                    authors = authArray.mapNotNull { elem ->
                                        when (elem) {
                                            is JsonObject -> elem["name"]?.jsonPrimitive?.contentOrNull
                                            else -> elem.jsonPrimitive.contentOrNull
                                        }
                                    }.joinToString(", ").ifBlank { authors }
                                }
                            }
                        }

                        name == "quilt.mod.json" -> {
                            modLoader = ModLoaderType.QUILT
                            val text = readTextBounded(zip)
                            runCatching {
                                val root = Json.parseToJsonElement(text).jsonObject
                                val loaderObj = root["quilt_loader"]?.jsonObject
                                if (loaderObj != null) {
                                    modId = loaderObj["id"]?.jsonPrimitive?.contentOrNull ?: modId
                                    modVersion = loaderObj["version"]?.jsonPrimitive?.contentOrNull ?: modVersion
                                    val meta = loaderObj["metadata"]?.jsonObject
                                    if (meta != null) {
                                        modName = meta["name"]?.jsonPrimitive?.contentOrNull ?: modName
                                        description = meta["description"]?.jsonPrimitive?.contentOrNull ?: description
                                    }
                                }
                            }
                        }

                        name == "META-INF/neoforge.mods.toml" || name == "META-INF/mods.toml" -> {
                            modLoader = if (name.contains("neoforge")) {
                                ModLoaderType.NEOFORGE
                            } else {
                                ModLoaderType.FORGE
                            }
                            val toml = readTextBounded(zip)
                            extractTomlValue(toml, "modId")?.let { modId = it }
                            extractTomlValue(toml, "displayName")?.let { modName = it }
                            extractTomlValue(toml, "version")?.let {
                                if (!it.contains("\${")) modVersion = it
                            }
                            extractTomlValue(toml, "authors")?.let { authors = it }
                            extractTomlValue(toml, "description")?.let { description = it }
                        }

                        name.matches(Regex("assets/[^/]+/lang/(en_us|id_id)\\.json")) -> {
                            val text = readTextBounded(zip)
                            runCatching {
                                val obj = Json.parseToJsonElement(text).jsonObject
                                for ((key, value) in obj) {
                                    if (langMap.size >= 80) break
                                    langMap[key] = value.jsonPrimitive.contentOrNull.orEmpty()
                                }
                            }
                        }

                        name.matches(Regex("assets/[^/]+/blockstates/[^/]+\\.json")) -> {
                            val id = name.substringAfterLast("/").substringBeforeLast(".json")
                            val snippet = readTextBounded(zip, 1024)
                            blockAssets[id] = JarDetectedAsset(
                                id = id,
                                displayName = prettifyId(id),
                                sourcePath = name,
                                rawSnippet = snippet
                            )
                        }

                        name.matches(Regex("assets/[^/]+/models/block/[^/]+\\.json")) -> {
                            val id = name.substringAfterLast("/").substringBeforeLast(".json")
                            if (!blockAssets.containsKey(id)) {
                                val snippet = readTextBounded(zip, 1024)
                                blockAssets[id] = JarDetectedAsset(
                                    id = id,
                                    displayName = prettifyId(id),
                                    sourcePath = name,
                                    rawSnippet = snippet
                                )
                            }
                        }

                        name.matches(Regex("assets/[^/]+/models/item/[^/]+\\.json")) -> {
                            val id = name.substringAfterLast("/").substringBeforeLast(".json")
                            val snippet = readTextBounded(zip, 1024)
                            if (!blockAssets.containsKey(id)) {
                                itemAssets[id] = JarDetectedAsset(
                                    id = id,
                                    displayName = prettifyId(id),
                                    sourcePath = name,
                                    rawSnippet = snippet
                                )
                            }
                        }

                        name.matches(Regex("assets/[^/]+/textures/(block|blocks|item|items|entity)/.+\\.png")) -> {
                            val bytes = readBytesBounded(zip, MAX_TEXTURE_BYTES)
                            if (bytes.isNotEmpty() && extractedTextures.size < MAX_TEXTURES_TOTAL) {
                                extractedTextures[name] = bytes
                            }
                            val baseId = name.substringAfterLast("/").substringBeforeLast(".png")
                            when {
                                name.contains("/textures/entity/") -> {
                                    if (!entityAssets.containsKey(baseId)) {
                                        entityAssets[baseId] = JarDetectedAsset(
                                            id = baseId,
                                            displayName = prettifyId(baseId),
                                            sourcePath = name,
                                            texturePath = name
                                        )
                                    }
                                }
                                name.contains("/textures/block") -> {
                                    val existing = blockAssets[baseId]
                                    if (existing != null) {
                                        blockAssets[baseId] = existing.copy(texturePath = name)
                                    } else {
                                        blockAssets[baseId] = JarDetectedAsset(
                                            id = baseId,
                                            displayName = prettifyId(baseId),
                                            sourcePath = name,
                                            texturePath = name
                                        )
                                    }
                                }
                                name.contains("/textures/item") -> {
                                    val existing = itemAssets[baseId]
                                    if (existing != null) {
                                        itemAssets[baseId] = existing.copy(texturePath = name)
                                    } else {
                                        itemAssets[baseId] = JarDetectedAsset(
                                            id = baseId,
                                            displayName = prettifyId(baseId),
                                            sourcePath = name,
                                            texturePath = name
                                        )
                                    }
                                }
                            }
                        }

                        name.matches(Regex("data/[^/]+/(recipe|recipes)/.+\\.json")) -> {
                            if (recipes.size < 25) {
                                recipes.add(name.substringAfterLast("/").substringBeforeLast(".json"))
                            }
                        }

                        name.endsWith(".class") -> {
                            val simpleName = name.substringAfterLast("/").substringBeforeLast(".class")
                            val lowerPath = name.lowercase()
                            if (
                                !simpleName.contains("$") &&
                                (lowerPath.contains("/entity/") ||
                                    simpleName.endsWith("Entity") ||
                                    simpleName.endsWith("Mob") ||
                                    simpleName.endsWith("Block") ||
                                    simpleName.endsWith("Item"))
                            ) {
                                if (javaClassHints.size < 40) {
                                    javaClassHints.add(name.removeSuffix(".class").replace("/", "."))
                                }
                                if ((lowerPath.contains("/entity/") || simpleName.endsWith("Entity") || simpleName.endsWith("Mob")) &&
                                    !simpleName.contains("Renderer") &&
                                    !simpleName.contains("Model")
                                ) {
                                    val entityId = toSnakeCase(simpleName.removeSuffix("Entity").removeSuffix("Mob"))
                                    if (entityId.isNotBlank() && !entityAssets.containsKey(entityId)) {
                                        entityAssets[entityId] = JarDetectedAsset(
                                            id = entityId,
                                            displayName = prettifyId(entityId),
                                            sourcePath = name,
                                            rawSnippet = "Java class: ${name.replace("/", ".")}"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        // Apply localized display names from langMap if present
        val resolvedBlocks = blockAssets.values.map { asset ->
            val localized = langMap["block.$modId.${asset.id}"] ?: asset.displayName
            asset.copy(displayName = localized)
        }
        val resolvedItems = itemAssets.values.map { asset ->
            val localized = langMap["item.$modId.${asset.id}"] ?: asset.displayName
            asset.copy(displayName = localized)
        }
        val resolvedEntities = entityAssets.values.map { asset ->
            val localized = langMap["entity.$modId.${asset.id}"] ?: asset.displayName
            asset.copy(displayName = localized)
        }

        val langSnippet = langMap.entries.take(25).joinToString("\n") { "${it.key}=${it.value}" }

        JarAnalysisResult(
            modId = modId.lowercase().replace(Regex("[^a-z0-9_]"), "_"),
            modName = modName,
            modVersion = modVersion,
            modLoader = modLoader,
            authors = authors,
            description = description,
            jarFileName = fileName,
            jarSizeBytes = fileSizeBytes,
            totalZipEntries = totalEntries,
            detectedBlocks = resolvedBlocks,
            detectedItems = resolvedItems,
            detectedEntities = resolvedEntities,
            detectedRecipes = recipes,
            javaClassHints = javaClassHints,
            langEntriesSnippet = langSnippet,
            extractedTextures = extractedTextures
        )
    }

    suspend fun createSampleJavaModJar(cacheDir: File): File = withContext(Dispatchers.IO) {
        val sampleFile = File(cacheDir, "emerald_forge_tech-1.4.2.jar")
        ZipOutputStream(FileOutputStream(sampleFile)).use { zos ->
            fun putText(path: String, text: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(text.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            fun putPng(path: String, primary: Int, accent: Int) {
                val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.drawColor(primary)
                val paint = Paint().apply { color = accent }
                canvas.drawRect(3f, 3f, 13f, 13f, paint)
                paint.color = Color.WHITE
                canvas.drawRect(5f, 5f, 8f, 8f, paint)
                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
                bmp.recycle()
                zos.putNextEntry(ZipEntry(path))
                zos.write(baos.toByteArray())
                zos.closeEntry()
            }

            putText(
                "fabric.mod.json",
                """
                {
                  "schemaVersion": 1,
                  "id": "emerald_tech",
                  "version": "1.4.2",
                  "name": "Emerald Tech Forge",
                  "description": "Adds glowing energy blocks, plasma blades, and crystal guardian mobs.",
                  "authors": ["BedrockForge Lab"]
                }
                """.trimIndent()
            )

            putText(
                "assets/emerald_tech/lang/en_us.json",
                """
                {
                  "block.emerald_tech.aether_core_block": "Aether Core Block",
                  "block.emerald_tech.charged_obsidian": "Charged Obsidian",
                  "item.emerald_tech.plasma_saber": "Plasma Emerald Saber",
                  "item.emerald_tech.quantum_berry": "Quantum Energy Berry",
                  "entity.emerald_tech.crystal_sentinel": "Crystal Sentinel"
                }
                """.trimIndent()
            )

            putText(
                "assets/emerald_tech/blockstates/aether_core_block.json",
                """{"variants":{"":{"model":"emerald_tech:block/aether_core_block"}}}"""
            )
            putText(
                "assets/emerald_tech/blockstates/charged_obsidian.json",
                """{"variants":{"":{"model":"emerald_tech:block/charged_obsidian"}}}"""
            )
            putText(
                "assets/emerald_tech/models/item/plasma_saber.json",
                """{"parent":"minecraft:item/handheld","textures":{"layer0":"emerald_tech:item/plasma_saber"}}"""
            )
            putText(
                "assets/emerald_tech/models/item/quantum_berry.json",
                """{"parent":"minecraft:item/generated","textures":{"layer0":"emerald_tech:item/quantum_berry"}}"""
            )
            putText(
                "data/emerald_tech/recipes/plasma_saber.json",
                """{"type":"minecraft:crafting_shaped","pattern":[" E "," E "," S "],"result":{"item":"emerald_tech:plasma_saber"}}"""
            )
            putText(
                "com/emeraldtech/entity/CrystalSentinelEntity.class",
                "JAVA_MOD_ENTITY_STUB_CRYSTAL_SENTINEL"
            )
            putText(
                "com/emeraldtech/block/AetherCoreBlock.class",
                "JAVA_MOD_BLOCK_STUB_AETHER_CORE"
            )
            putText(
                "com/emeraldtech/item/PlasmaSaberItem.class",
                "JAVA_MOD_ITEM_STUB_PLASMA_SABER"
            )

            putPng("assets/emerald_tech/textures/block/aether_core_block.png", 0xFF0A3D2E.toInt(), 0xFF2EE59D.toInt())
            putPng("assets/emerald_tech/textures/block/charged_obsidian.png", 0xFF1A122B.toInt(), 0xFF9C4DFF.toInt())
            putPng("assets/emerald_tech/textures/item/plasma_saber.png", 0xFF002B36.toInt(), 0xFF00E5FF.toInt())
            putPng("assets/emerald_tech/textures/item/quantum_berry.png", 0xFF2D1138.toInt(), 0xFFFF6B4A.toInt())
            putPng("assets/emerald_tech/textures/entity/crystal_sentinel.png", 0xFF12303A.toInt(), 0xFF64FFDA.toInt())
        }
        sampleFile
    }

    private fun readTextBounded(zip: ZipInputStream, maxBytes: Int = MAX_TEXT_READ_BYTES): String {
        val bytes = readBytesBounded(zip, maxBytes)
        return bytes.toString(Charsets.UTF_8)
    }

    private fun readBytesBounded(zip: ZipInputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(2048)
        var total = 0
        while (total < maxBytes) {
            val read = zip.read(buf, 0, minOf(buf.size, maxBytes - total))
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun extractTomlValue(toml: String, key: String): String? {
        val regex = Regex("""(?m)^\s*${Regex.escape(key)}\s*=\s*["']([^"']+)["']""")
        return regex.find(toml)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun prettifyId(id: String): String =
        id.split("_", "-")
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
            .ifBlank { id }

    private fun toSnakeCase(name: String): String =
        name.replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").lowercase()
}
