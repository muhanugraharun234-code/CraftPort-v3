package com.example.ai

import android.util.Log
import com.example.model.JarAnalysisResult
import com.example.model.ModPortingAiResult
import com.example.model.PortedBlockSpec
import com.example.model.PortedEntitySpec
import com.example.model.PortedItemSpec
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ModPortingAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

object ModPortingAiService {

    /**
     * Structured JSON Schema (Schema.obj) for Minecraft Java -> Bedrock mod porting.
     * Detects blocks, items, and entities from .jar analysis and outputs valid Bedrock JSON + Behavior Pack JS scripts.
     */
    val modPortingSchema: Schema = Schema.obj(
        properties = mapOf(
            "targetBedrockVersion" to Schema.string(
                description = "Target Minecraft Bedrock format version, e.g. 1.21.50"
            ),
            "compatibilityScore" to Schema.integer(
                description = "Overall Java-to-Bedrock porting feasibility score from 0 to 100"
            ),
            "portingSummary" to Schema.string(
                description = "Concise Indonesian summary of the porting strategy, loader mapping, and Behavior/Resource pack architecture"
            ),
            "detectedBlocks" to Schema.array(
                description = "Blocks detected in the Java .jar converted to Minecraft Bedrock block JSON",
                items = Schema.obj(
                    properties = mapOf(
                        "identifier" to Schema.string(description = "Namespaced Bedrock block ID, e.g. modid:block_name"),
                        "displayName" to Schema.string(description = "Human-readable block name"),
                        "javaSourceHint" to Schema.string(description = "Detected Java asset/class path"),
                        "materialCategory" to Schema.string(description = "Bedrock creative menu category, e.g. construction, nature, items"),
                        "destroyTime" to Schema.double(description = "Block destroy time in seconds"),
                        "lightEmission" to Schema.integer(description = "Light level 0 to 15"),
                        "compatibilityLevel" to Schema.string(description = "One of: FULL, PARTIAL, EXPERIMENTAL"),
                        "bedrockBlockJson" to Schema.string(description = "Valid minified or formatted JSON string for behavior_pack/blocks/<id>.json using format_version 1.21.50"),
                        "notes" to Schema.string(description = "Indonesian porting note for this block")
                    )
                )
            ),
            "detectedItems" to Schema.array(
                description = "Items detected in the Java .jar converted to Minecraft Bedrock item JSON",
                items = Schema.obj(
                    properties = mapOf(
                        "identifier" to Schema.string(description = "Namespaced Bedrock item ID, e.g. modid:item_name"),
                        "displayName" to Schema.string(description = "Human-readable item name"),
                        "javaSourceHint" to Schema.string(description = "Detected Java asset/class path"),
                        "category" to Schema.string(description = "Bedrock item category: equipment, items, nature, construction"),
                        "maxStackSize" to Schema.integer(description = "Max stack size 1..64"),
                        "attackDamageOrNutrition" to Schema.integer(description = "Attack damage for weapons/tools or nutrition value for food, else 0"),
                        "compatibilityLevel" to Schema.string(description = "One of: FULL, PARTIAL, EXPERIMENTAL"),
                        "bedrockItemJson" to Schema.string(description = "Valid JSON string for behavior_pack/items/<id>.json using format_version 1.21.50"),
                        "notes" to Schema.string(description = "Indonesian porting note for this item")
                    )
                )
            ),
            "detectedEntities" to Schema.array(
                description = "Entities/mobs detected in the Java .jar converted to Minecraft Bedrock entity behavior JSON",
                items = Schema.obj(
                    properties = mapOf(
                        "identifier" to Schema.string(description = "Namespaced Bedrock entity ID, e.g. modid:entity_name"),
                        "displayName" to Schema.string(description = "Human-readable entity name"),
                        "javaSourceHint" to Schema.string(description = "Detected Java class or texture path"),
                        "health" to Schema.integer(description = "Entity max health"),
                        "movementSpeed" to Schema.double(description = "Entity movement speed, e.g. 0.25"),
                        "spawnRuleNote" to Schema.string(description = "Suggested biome or spawn condition"),
                        "compatibilityLevel" to Schema.string(description = "One of: FULL, PARTIAL, EXPERIMENTAL"),
                        "bedrockEntityBehaviorJson" to Schema.string(description = "Valid JSON string for behavior_pack/entities/<id>.json using format_version 1.21.50"),
                        "notes" to Schema.string(description = "Indonesian porting note for this entity")
                    )
                )
            ),
            "scriptApiMainJs" to Schema.string(
                description = "Complete Minecraft Bedrock Script API (@minecraft/server) JavaScript code for behavior_pack/scripts/main.js implementing custom block, item, and entity behaviors"
            ),
            "portingWarnings" to Schema.array(
                description = "List of Java-specific mechanics or compatibility warnings in Indonesian",
                items = Schema.string()
            )
        )
    )

    private val portingSystemInstruction = content {
        text(
            """
            Anda adalah Arsitek AI Porting Mod Minecraft Java (.jar Forge/NeoForge/Fabric/Quilt) ke Minecraft Bedrock Edition (Behavior Pack + Resource Pack + Script API @minecraft/server 1.14.0, format_version 1.21.50).
            Tugas Anda:
            1. Analisis seluruh blok, item, entitas, resep, dan petunjuk kelas Java yang diekstrak dari arsip .jar.
            2. Konversikan setiap blok menjadi JSON valid minecraft:block (format_version "1.21.50") dengan komponen seperti minecraft:destructible_by_mining, minecraft:light_emission, minecraft:friction, dan minecraft:material_instances.
            3. Konversikan setiap item menjadi JSON valid minecraft:item (format_version "1.21.50") dengan minecraft:icon, minecraft:max_stack_size, dan minecraft:damage / minecraft:food bila sesuai.
            4. Konversikan setiap entitas menjadi JSON valid minecraft:entity behavior (format_version "1.21.50") dengan minecraft:health, minecraft:movement, minecraft:physics, dan AI behavior dasar.
            5. Buat skrip behavior_pack/scripts/main.js berbasis @minecraft/server (import { world, system } from "@minecraft/server") untuk meniru event interaktif Java (misal itemUse, entityHitEntity, atau playerBreakBlock).
            6. Jika .jar memiliki sedikit aset, hasilkan minimal entri yang akurat sesuai yang terdeteksi dan jangan mengarang aset fiktif yang tidak ada. Jelaskan catatan dalam Bahasa Indonesia yang jelas.
            """.trimIndent()
        )
    }

    private fun portingConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = modPortingSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPortingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = portingConfig(ThinkingLevel.LOW),
            systemInstruction = portingSystemInstruction
        )
    }

    private val fallbackPortingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = portingConfig(ThinkingLevel.MINIMAL),
            systemInstruction = portingSystemInstruction
        )
    }

    private val assistantSystemInstruction = content {
        text(
            """
            Kamu adalah Asisten AI BedrockForge yang ahli mengonversi mod Minecraft Java (.jar) ke Minecraft Bedrock (.mcaddon, JSON 1.21.50, dan Script API @minecraft/server).
            Jawab dengan ringkas, akurat, dan praktis dalam Bahasa Indonesia. Sertakan potongan kode JSON atau JavaScript @minecraft/server yang siap pakai jika pengguna meminta modifikasi atau perbaikan.
            """.trimIndent()
        )
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = chatConfig(ThinkingLevel.LOW),
            systemInstruction = assistantSystemInstruction
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = chatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = assistantSystemInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun portJarModWithSchema(
        analysis: JarAnalysisResult,
        targetBedrockVersion: String,
        includeScriptApi: Boolean,
        onProgressText: (String) -> Unit = {}
    ): ModPortingAiResult {
        val prompt = buildPortingPrompt(analysis, targetBedrockVersion, includeScriptApi)

        val jsonString = runWithFallback(primaryPortingModel, fallbackPortingModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgressText("Menyusun skema Bedrock (${buffer.length} karakter)...")
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Model AI mengembalikan respons JSON kosong.")
        }

        return parsePortingResultJson(jsonString, analysis.modId)
    }

    fun askAssistantStream(
        history: List<Content>,
        userMessage: String,
        modContextSummary: String
    ): Flow<String> = flow {
        val fullPrompt = if (history.isEmpty() && modContextSummary.isNotBlank()) {
            "Konteks mod saat ini:\n$modContextSummary\n\nPertanyaan pengguna:\n$userMessage"
        } else {
            userMessage
        }

        val reply = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                }
            }
            accumulated.toString()
        }
        if (reply.isBlank()) {
            throw IllegalStateException("Asisten AI tidak mengembalikan jawaban.")
        }
        emit(reply)
    }

    private fun buildPortingPrompt(
        analysis: JarAnalysisResult,
        targetBedrockVersion: String,
        includeScriptApi: Boolean
    ): String {
        val blocksList = if (analysis.detectedBlocks.isEmpty()) {
            "- Tidak ada blok terdeteksi di asset JSON"
        } else {
            analysis.detectedBlocks.take(15).joinToString("\n") {
                "- id=${analysis.modId}:${it.id} | name=${it.displayName} | path=${it.sourcePath} | snippet=${it.rawSnippet.take(180)}"
            }
        }

        val itemsList = if (analysis.detectedItems.isEmpty()) {
            "- Tidak ada item terdeteksi di asset JSON"
        } else {
            analysis.detectedItems.take(15).joinToString("\n") {
                "- id=${analysis.modId}:${it.id} | name=${it.displayName} | path=${it.sourcePath} | snippet=${it.rawSnippet.take(180)}"
            }
        }

        val entitiesList = if (analysis.detectedEntities.isEmpty()) {
            "- Tidak ada entitas terdeteksi di asset/class"
        } else {
            analysis.detectedEntities.take(12).joinToString("\n") {
                "- id=${analysis.modId}:${it.id} | name=${it.displayName} | path=${it.sourcePath} | hint=${it.rawSnippet.take(160)}"
            }
        }

        val classesHint = analysis.javaClassHints.take(20).joinToString(", ").ifBlank { "Tidak tersedia" }
        val recipesHint = analysis.detectedRecipes.take(15).joinToString(", ").ifBlank { "Tidak tersedia" }

        return """
            Analisis dan konversikan mod Minecraft Java berikut ke format Minecraft Bedrock $targetBedrockVersion:

            [INFO MOD JAVA]
            Mod ID: ${analysis.modId}
            Nama Mod: ${analysis.modName}
            Versi: ${analysis.modVersion}
            Loader: ${analysis.modLoader.label}
            Author: ${analysis.authors}
            Deskripsi: ${analysis.description}
            File JAR: ${analysis.jarFileName} (${analysis.totalZipEntries} entri ZIP)
            Sertakan Behavior Pack Script API (@minecraft/server): $includeScriptApi

            [BLOK TERDETEKSI (${analysis.detectedBlocks.size})]
            $blocksList

            [ITEM TERDETEKSI (${analysis.detectedItems.size})]
            $itemsList

            [ENTITAS TERDETEKSI (${analysis.detectedEntities.size})]
            $entitiesList

            [PETUNJUK KELAS JAVA]
            $classesHint

            [RESEP TERDETEKSI]
            $recipesHint

            [LANG SNIPPET]
            ${analysis.langEntriesSnippet.ifBlank { "Tidak tersedia" }}

            Pastikan setiap JSON di field bedrockBlockJson, bedrockItemJson, dan bedrockEntityBehaviorJson adalah JSON valid Minecraft Bedrock $targetBedrockVersion, dan scriptApiMainJs menggunakan sintaks ES module @minecraft/server yang bersih.
        """.trimIndent()
    }

    private fun parsePortingResultJson(rawJson: String, modId: String): ModPortingAiResult {
        val root = JSONObject(rawJson)
        val targetVersion = root.optString("targetBedrockVersion", "1.21.50")
        val score = root.optInt("compatibilityScore", 80).coerceIn(0, 100)
        val summary = root.optString("portingSummary", "")
        val scriptJs = root.optString("scriptApiMainJs", "")

        val blocksArr = root.optJSONArray("detectedBlocks")
        val blocks = buildList {
            if (blocksArr != null) {
                for (i in 0 until blocksArr.length()) {
                    val obj = blocksArr.getJSONObject(i)
                    val id = obj.optString("identifier", "$modId:block_$i")
                    add(
                        PortedBlockSpec(
                            identifier = id,
                            displayName = obj.optString("displayName", id),
                            javaSourceHint = obj.optString("javaSourceHint", ""),
                            materialCategory = obj.optString("materialCategory", "construction"),
                            destroyTime = obj.optDouble("destroyTime", 2.0),
                            lightEmission = obj.optInt("lightEmission", 0).coerceIn(0, 15),
                            compatibilityLevel = obj.optString("compatibilityLevel", "FULL"),
                            bedrockBlockJson = formatJsonPretty(obj.optString("bedrockBlockJson", "{}")),
                            notes = obj.optString("notes", "")
                        )
                    )
                }
            }
        }

        val itemsArr = root.optJSONArray("detectedItems")
        val items = buildList {
            if (itemsArr != null) {
                for (i in 0 until itemsArr.length()) {
                    val obj = itemsArr.getJSONObject(i)
                    val id = obj.optString("identifier", "$modId:item_$i")
                    add(
                        PortedItemSpec(
                            identifier = id,
                            displayName = obj.optString("displayName", id),
                            javaSourceHint = obj.optString("javaSourceHint", ""),
                            category = obj.optString("category", "items"),
                            maxStackSize = obj.optInt("maxStackSize", 64).coerceIn(1, 64),
                            attackDamageOrNutrition = obj.optInt("attackDamageOrNutrition", 0),
                            compatibilityLevel = obj.optString("compatibilityLevel", "FULL"),
                            bedrockItemJson = formatJsonPretty(obj.optString("bedrockItemJson", "{}")),
                            notes = obj.optString("notes", "")
                        )
                    )
                }
            }
        }

        val entitiesArr = root.optJSONArray("detectedEntities")
        val entities = buildList {
            if (entitiesArr != null) {
                for (i in 0 until entitiesArr.length()) {
                    val obj = entitiesArr.getJSONObject(i)
                    val id = obj.optString("identifier", "$modId:entity_$i")
                    add(
                        PortedEntitySpec(
                            identifier = id,
                            displayName = obj.optString("displayName", id),
                            javaSourceHint = obj.optString("javaSourceHint", ""),
                            health = obj.optInt("health", 20).coerceAtLeast(1),
                            movementSpeed = obj.optDouble("movementSpeed", 0.25),
                            spawnRuleNote = obj.optString("spawnRuleNote", ""),
                            compatibilityLevel = obj.optString("compatibilityLevel", "PARTIAL"),
                            bedrockEntityBehaviorJson = formatJsonPretty(
                                obj.optString("bedrockEntityBehaviorJson", "{}")
                            ),
                            notes = obj.optString("notes", "")
                        )
                    )
                }
            }
        }

        val warningsArr = root.optJSONArray("portingWarnings")
        val warnings = buildList {
            if (warningsArr != null) {
                for (i in 0 until warningsArr.length()) {
                    val item = warningsArr.optString(i)
                    if (item.isNotBlank()) add(item)
                }
            }
        }

        return ModPortingAiResult(
            targetBedrockVersion = targetVersion,
            compatibilityScore = score,
            portingSummary = summary,
            detectedBlocks = blocks,
            detectedItems = items,
            detectedEntities = entities,
            scriptApiMainJs = scriptJs,
            portingWarnings = warnings
        )
    }

    private fun formatJsonPretty(raw: String): String {
        return try {
            JSONObject(raw).toString(2)
        } catch (_: Exception) {
            raw
        }
    }
}
