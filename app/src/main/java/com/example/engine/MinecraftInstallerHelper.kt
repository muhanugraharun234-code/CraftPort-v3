package com.example.engine

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

sealed interface InstallLaunchResult {
    data object LaunchedInMinecraft : InstallLaunchResult
    data object OpenedChooser : InstallLaunchResult
    data class Error(val message: String) : InstallLaunchResult
}

object MinecraftInstallerHelper {

    fun launchAddonInMinecraft(context: Context, file: File): InstallLaunchResult {
        if (!file.exists()) {
            return InstallLaunchResult.Error("File paket tidak ditemukan di penyimpanan lokal.")
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        // Try targeting Minecraft Bedrock directly first
        val minecraftIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/octet-stream")
            setPackage("com.mojang.minecraftpe")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(minecraftIntent)
            InstallLaunchResult.LaunchedInMinecraft
        } catch (_: ActivityNotFoundException) {
            // Fallback to system chooser so user can open with Minecraft or a file manager
            val chooserIntent = Intent.createChooser(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/octet-stream")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
                "Pasang ke Minecraft Bedrock"
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(chooserIntent)
                InstallLaunchResult.OpenedChooser
            } catch (e: Exception) {
                InstallLaunchResult.Error("Minecraft Bedrock tidak terpasang. Gunakan tombol Ekspor/Bagikan untuk menyimpan file.")
            }
        } catch (e: Exception) {
            InstallLaunchResult.Error(e.localizedMessage ?: "Gagal membuka Minecraft Bedrock.")
        }
    }

    fun sharePackageFile(context: Context, file: File, mimeType: String = "application/octet-stream") {
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Bagikan ${file.name}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
