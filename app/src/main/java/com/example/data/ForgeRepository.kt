package com.example.data

import com.example.data.local.CustomSkinDao
import com.example.data.local.CustomSkinEntity
import com.example.data.local.PortedModDao
import com.example.data.local.PortedModEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class ForgeRepository(
    private val portedModDao: PortedModDao,
    private val customSkinDao: CustomSkinDao
) {
    val portedMods: Flow<List<PortedModEntity>> = portedModDao.observeAll()
    val customSkins: Flow<List<CustomSkinEntity>> = customSkinDao.observeAll()

    suspend fun savePortedMod(entity: PortedModEntity): Long = portedModDao.insert(entity)

    suspend fun deletePortedMod(entity: PortedModEntity) {
        portedModDao.deleteById(entity.id)
        withContext(Dispatchers.IO) {
            runCatching { File(entity.mcaddonPath).delete() }
        }
    }

    suspend fun clearAllMods(mods: List<PortedModEntity>) {
        portedModDao.clearAll()
        withContext(Dispatchers.IO) {
            mods.forEach { runCatching { File(it.mcaddonPath).delete() } }
        }
    }

    suspend fun saveCustomSkin(entity: CustomSkinEntity): Long = customSkinDao.insert(entity)

    suspend fun deleteCustomSkin(entity: CustomSkinEntity) {
        customSkinDao.deleteById(entity.id)
        withContext(Dispatchers.IO) {
            runCatching { File(entity.pngFilePath).delete() }
            runCatching { File(entity.mcpackPath).delete() }
        }
    }

    suspend fun clearAllSkins(skins: List<CustomSkinEntity>) {
        customSkinDao.clearAll()
        withContext(Dispatchers.IO) {
            skins.forEach {
                runCatching { File(it.pngFilePath).delete() }
                runCatching { File(it.mcpackPath).delete() }
            }
        }
    }
}
