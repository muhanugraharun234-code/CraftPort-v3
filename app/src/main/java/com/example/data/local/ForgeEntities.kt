package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ported_mods")
data class PortedModEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modId: String,
    val modName: String,
    val modVersion: String,
    val modLoader: String,
    val jarFileName: String,
    val targetBedrockVersion: String,
    val compatibilityScore: Int,
    val summary: String,
    val blocksCount: Int,
    val itemsCount: Int,
    val entitiesCount: Int,
    val mcaddonPath: String,
    val scriptApiPreview: String,
    val blockJsonPreview: String,
    val itemJsonPreview: String,
    val entityJsonPreview: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_skins")
data class CustomSkinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val skinName: String,
    val modelType: String,
    val pngFilePath: String,
    val mcpackPath: String,
    val createdAt: Long = System.currentTimeMillis()
)
