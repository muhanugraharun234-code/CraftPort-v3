package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ForgeRepository
import com.example.data.local.BedrockForgeDatabase
import com.example.data.local.CustomSkinEntity
import com.example.data.local.PortedModEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CreeperDeleteTarget {
    val displayTitle: String

    data class SingleMod(val mod: PortedModEntity) : CreeperDeleteTarget {
        override val displayTitle: String get() = mod.modName
    }

    data class SingleSkin(val skin: CustomSkinEntity) : CreeperDeleteTarget {
        override val displayTitle: String get() = skin.skinName
    }

    data class AllMods(val mods: List<PortedModEntity>) : CreeperDeleteTarget {
        override val displayTitle: String get() = "Semua Riwayat Mod (${mods.size})"
    }

    data class AllSkins(val skins: List<CustomSkinEntity>) : CreeperDeleteTarget {
        override val displayTitle: String get() = "Semua Skin Kustom (${skins.size})"
    }
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ForgeRepository by lazy {
        val db = BedrockForgeDatabase.getInstance(application.applicationContext)
        ForgeRepository(db.portedModDao(), db.customSkinDao())
    }

    val portedMods: StateFlow<List<PortedModEntity>> = repository.portedMods.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val customSkins: StateFlow<List<CustomSkinEntity>> = repository.customSkins.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _activeExplosionTarget = MutableStateFlow<CreeperDeleteTarget?>(null)
    val activeExplosionTarget: StateFlow<CreeperDeleteTarget?> = _activeExplosionTarget.asStateFlow()

    fun triggerCreeperDelete(target: CreeperDeleteTarget) {
        _activeExplosionTarget.value = target
    }

    fun cancelCreeperDelete() {
        _activeExplosionTarget.value = null
    }

    fun executeExplosionDeletion() {
        val target = _activeExplosionTarget.value ?: return
        viewModelScope.launch {
            when (target) {
                is CreeperDeleteTarget.SingleMod -> repository.deletePortedMod(target.mod)
                is CreeperDeleteTarget.SingleSkin -> repository.deleteCustomSkin(target.skin)
                is CreeperDeleteTarget.AllMods -> repository.clearAllMods(target.mods)
                is CreeperDeleteTarget.AllSkins -> repository.clearAllSkins(target.skins)
            }
        }
    }

    fun finishExplosionAnimation() {
        _activeExplosionTarget.value = null
    }
}
