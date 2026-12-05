package com.example

import com.example.engine.JarModAnalyzer
import com.example.engine.SkinEditorEngine
import com.example.model.MinecraftSkinModel
import com.example.model.ModLoaderType
import com.example.model.SkinBodyPart
import com.example.model.SkinFace
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExampleUnitTest {

    @Test
    fun `jar analyzer detects fabric metadata blocks items entities and textures`() = runTest {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun add(path: String, bytes: ByteArray) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(bytes)
                zos.closeEntry()
            }
            add(
                "fabric.mod.json",
                """{"id":"void_forge","name":"Void Forge","version":"2.1.0","authors":["Dev"]}"""
                    .toByteArray()
            )
            add("assets/void_forge/blockstates/void_altar.json", """{"variants":{}}""".toByteArray())
            add("assets/void_forge/models/item/void_blade.json", """{"parent":"item/handheld"}""".toByteArray())
            add("com/voidforge/entity/VoidWraithEntity.class", byteArrayOf(1, 2, 3, 4))
            add("assets/void_forge/textures/block/void_altar.png", byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
        }

        val bytes = baos.toByteArray()
        val analysis = JarModAnalyzer.analyzeJarStream(
            inputStream = ByteArrayInputStream(bytes),
            fileName = "void_forge-2.1.0.jar",
            fileSizeBytes = bytes.size.toLong()
        )

        assertEquals("void_forge", analysis.modId)
        assertEquals("Void Forge", analysis.modName)
        assertEquals(ModLoaderType.FABRIC, analysis.modLoader)
        assertEquals(1, analysis.detectedBlocks.size)
        assertEquals("void_altar", analysis.detectedBlocks.first().id)
        assertEquals(1, analysis.detectedItems.size)
        assertEquals("void_blade", analysis.detectedItems.first().id)
        assertEquals(1, analysis.detectedEntities.size)
        assertEquals("void_wraith", analysis.detectedEntities.first().id)
        assertTrue(analysis.extractedTextures.containsKey("assets/void_forge/textures/block/void_altar.png"))
    }

    @Test
    fun `skin uv regions map classic slim and overlay coordinates accurately`() {
        val headFront = SkinEditorEngine.getUvRegion(
            SkinBodyPart.HEAD,
            SkinFace.FRONT,
            isOverlay = false,
            model = MinecraftSkinModel.CLASSIC_STEVE
        )
        assertEquals(8, headFront.x)
        assertEquals(8, headFront.y)
        assertEquals(8, headFront.width)

        val headHat = SkinEditorEngine.getUvRegion(
            SkinBodyPart.HEAD,
            SkinFace.FRONT,
            isOverlay = true,
            model = MinecraftSkinModel.CLASSIC_STEVE
        )
        assertEquals(40, headHat.x)
        assertEquals(8, headHat.y)

        val slimArm = SkinEditorEngine.getUvRegion(
            SkinBodyPart.RIGHT_ARM,
            SkinFace.FRONT,
            isOverlay = false,
            model = MinecraftSkinModel.SLIM_ALEX
        )
        assertEquals(3, slimArm.width)
    }
}
