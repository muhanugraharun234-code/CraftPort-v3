package com.example.model

enum class ModLoaderType(val label: String) {
    FORGE("Minecraft Forge"),
    NEOFORGE("NeoForge"),
    FABRIC("Fabric"),
    QUILT("Quilt"),
    UNKNOWN("Java Mod (.jar)")
}

enum class CompatibilityLevel(val label: String) {
    FULL("Kompatibel Penuh"),
    PARTIAL("Adaptasi Script API"),
    EXPERIMENTAL("Eksperimental")
}

data class JarDetectedAsset(
    val id: String,
    val displayName: String,
    val sourcePath: String,
    val rawSnippet: String = "",
    val texturePath: String? = null
)

data class JarAnalysisResult(
    val modId: String,
    val modName: String,
    val modVersion: String,
    val modLoader: ModLoaderType,
    val authors: String,
    val description: String,
    val jarFileName: String,
    val jarSizeBytes: Long,
    val totalZipEntries: Int,
    val detectedBlocks: List<JarDetectedAsset>,
    val detectedItems: List<JarDetectedAsset>,
    val detectedEntities: List<JarDetectedAsset>,
    val detectedRecipes: List<String>,
    val javaClassHints: List<String>,
    val langEntriesSnippet: String,
    val extractedTextures: Map<String, ByteArray>
)

data class PortedBlockSpec(
    val identifier: String,
    val displayName: String,
    val javaSourceHint: String,
    val materialCategory: String,
    val destroyTime: Double,
    val lightEmission: Int,
    val compatibilityLevel: String,
    val bedrockBlockJson: String,
    val notes: String
)

data class PortedItemSpec(
    val identifier: String,
    val displayName: String,
    val javaSourceHint: String,
    val category: String,
    val maxStackSize: Int,
    val attackDamageOrNutrition: Int,
    val compatibilityLevel: String,
    val bedrockItemJson: String,
    val notes: String
)

data class PortedEntitySpec(
    val identifier: String,
    val displayName: String,
    val javaSourceHint: String,
    val health: Int,
    val movementSpeed: Double,
    val spawnRuleNote: String,
    val compatibilityLevel: String,
    val bedrockEntityBehaviorJson: String,
    val notes: String
)

data class ModPortingAiResult(
    val targetBedrockVersion: String,
    val compatibilityScore: Int,
    val portingSummary: String,
    val detectedBlocks: List<PortedBlockSpec>,
    val detectedItems: List<PortedItemSpec>,
    val detectedEntities: List<PortedEntitySpec>,
    val scriptApiMainJs: String,
    val portingWarnings: List<String>
)

data class PackagedAddonResult(
    val fileName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val behaviorPackManifestJson: String,
    val resourcePackManifestJson: String,
    val packagedFilesCount: Int
)

enum class MinecraftSkinModel(val label: String, val geometryName: String) {
    CLASSIC_STEVE("Classic (4px Arms)", "geometry.humanoid.custom"),
    SLIM_ALEX("Slim (3px Arms)", "geometry.humanoid.customSlim")
}

enum class SkinBodyPart(val label: String) {
    HEAD("Kepala"),
    TORSO("Badan"),
    RIGHT_ARM("Tangan Kanan"),
    LEFT_ARM("Tangan Kiri"),
    RIGHT_LEG("Kaki Kanan"),
    LEFT_LEG("Kaki Kiri")
}

enum class SkinFace(val label: String) {
    FRONT("Depan"),
    BACK("Belakang"),
    TOP("Atas"),
    BOTTOM("Bawah"),
    LEFT("Kiri"),
    RIGHT("Kanan")
}

enum class SkinTool(val label: String) {
    PENCIL("Pensil"),
    ERASER("Hapus"),
    FILL("Cat Isi"),
    EYEDROPPER("Ambil Warna")
}
