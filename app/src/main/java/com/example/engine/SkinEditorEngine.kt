package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import com.example.model.MinecraftSkinModel
import com.example.model.SkinBodyPart
import com.example.model.SkinFace
import java.io.ByteArrayOutputStream

data class SkinUvRegion(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
)

enum class SkinPreset(
    val title: String,
    val subtitle: String,
    val accentHex: Int
) {
    EMERALD_KNIGHT("Emerald Knight", "Armor obsidian & visor zamrud", 0xFF2EE59D.toInt()),
    CYBER_CREEPER("Cyber Creeper", "Hoodie neon & wajah creeper klasik", 0xFF4CAF50.toInt()),
    NETHER_FORGEMASTER("Forge Master", "Jubah tempa & kacamata redstone", 0xFFFF6B4A.toInt()),
    DIAMOND_STRIKER("Diamond Striker", "Jaket cyan & sepatu tempur", 0xFF40C4FF.toInt())
}

object SkinEditorEngine {

    const val SKIN_SIZE = 64

    fun getUvRegion(
        part: SkinBodyPart,
        face: SkinFace,
        isOverlay: Boolean,
        model: MinecraftSkinModel
    ): SkinUvRegion {
        val armW = if (model == MinecraftSkinModel.SLIM_ALEX) 3 else 4
        val base = when (part) {
            SkinBodyPart.HEAD -> when (face) {
                SkinFace.TOP -> SkinUvRegion(8, 0, 8, 8)
                SkinFace.BOTTOM -> SkinUvRegion(16, 0, 8, 8)
                SkinFace.RIGHT -> SkinUvRegion(0, 8, 8, 8)
                SkinFace.FRONT -> SkinUvRegion(8, 8, 8, 8)
                SkinFace.LEFT -> SkinUvRegion(16, 8, 8, 8)
                SkinFace.BACK -> SkinUvRegion(24, 8, 8, 8)
            }
            SkinBodyPart.TORSO -> when (face) {
                SkinFace.TOP -> SkinUvRegion(20, 16, 8, 4)
                SkinFace.BOTTOM -> SkinUvRegion(28, 16, 8, 4)
                SkinFace.RIGHT -> SkinUvRegion(16, 20, 4, 12)
                SkinFace.FRONT -> SkinUvRegion(20, 20, 8, 12)
                SkinFace.LEFT -> SkinUvRegion(28, 20, 4, 12)
                SkinFace.BACK -> SkinUvRegion(32, 20, 8, 12)
            }
            SkinBodyPart.RIGHT_ARM -> when (face) {
                SkinFace.TOP -> SkinUvRegion(44, 16, armW, 4)
                SkinFace.BOTTOM -> SkinUvRegion(44 + armW, 16, armW, 4)
                SkinFace.RIGHT -> SkinUvRegion(40, 20, 4, 12)
                SkinFace.FRONT -> SkinUvRegion(44, 20, armW, 12)
                SkinFace.LEFT -> SkinUvRegion(44 + armW, 20, 4, 12)
                SkinFace.BACK -> SkinUvRegion(48 + armW, 20, armW, 12)
            }
            SkinBodyPart.LEFT_ARM -> when (face) {
                SkinFace.TOP -> SkinUvRegion(36, 48, armW, 4)
                SkinFace.BOTTOM -> SkinUvRegion(36 + armW, 48, armW, 4)
                SkinFace.RIGHT -> SkinUvRegion(32, 52, 4, 12)
                SkinFace.FRONT -> SkinUvRegion(36, 52, armW, 12)
                SkinFace.LEFT -> SkinUvRegion(36 + armW, 52, 4, 12)
                SkinFace.BACK -> SkinUvRegion(40 + armW, 52, armW, 12)
            }
            SkinBodyPart.RIGHT_LEG -> when (face) {
                SkinFace.TOP -> SkinUvRegion(4, 16, 4, 4)
                SkinFace.BOTTOM -> SkinUvRegion(8, 16, 4, 4)
                SkinFace.RIGHT -> SkinUvRegion(0, 20, 4, 12)
                SkinFace.FRONT -> SkinUvRegion(4, 20, 4, 12)
                SkinFace.LEFT -> SkinUvRegion(8, 20, 4, 12)
                SkinFace.BACK -> SkinUvRegion(12, 20, 4, 12)
            }
            SkinBodyPart.LEFT_LEG -> when (face) {
                SkinFace.TOP -> SkinUvRegion(20, 48, 4, 4)
                SkinFace.BOTTOM -> SkinUvRegion(24, 48, 4, 4)
                SkinFace.RIGHT -> SkinUvRegion(16, 52, 4, 12)
                SkinFace.FRONT -> SkinUvRegion(20, 52, 4, 12)
                SkinFace.LEFT -> SkinUvRegion(24, 52, 4, 12)
                SkinFace.BACK -> SkinUvRegion(28, 52, 4, 12)
            }
        }

        if (!isOverlay) return base
        return when (part) {
            SkinBodyPart.HEAD -> base.copy(x = base.x + 32)
            SkinBodyPart.TORSO -> base.copy(y = base.y + 16)
            SkinBodyPart.RIGHT_ARM -> base.copy(y = base.y + 16)
            SkinBodyPart.RIGHT_LEG -> base.copy(y = base.y + 16)
            SkinBodyPart.LEFT_ARM -> base.copy(x = base.x + 16)
            SkinBodyPart.LEFT_LEG -> base.copy(x = base.x - 16)
        }
    }

    fun createPresetBitmap(preset: SkinPreset): Bitmap {
        val bmp = Bitmap.createBitmap(SKIN_SIZE, SKIN_SIZE, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.TRANSPARENT)

        val skinTone = 0xFFE5B89B.toInt()
        val hairColor = when (preset) {
            SkinPreset.EMERALD_KNIGHT -> 0xFF1A242B.toInt()
            SkinPreset.CYBER_CREEPER -> 0xFF2E7D32.toInt()
            SkinPreset.NETHER_FORGEMASTER -> 0xFF3E2723.toInt()
            SkinPreset.DIAMOND_STRIKER -> 0xFF212B38.toInt()
        }
        val primaryArmor = when (preset) {
            SkinPreset.EMERALD_KNIGHT -> 0xFF1E293B.toInt()
            SkinPreset.CYBER_CREEPER -> 0xFF18221D.toInt()
            SkinPreset.NETHER_FORGEMASTER -> 0xFF4A251D.toInt()
            SkinPreset.DIAMOND_STRIKER -> 0xFF153243.toInt()
        }
        val accent = preset.accentHex
        val pantsColor = 0xFF161C24.toInt()
        val bootColor = 0xFF0E1319.toInt()
        val eyeWhite = Color.WHITE

        // Fill Head all faces
        for (face in SkinFace.entries) {
            val r = getUvRegion(SkinBodyPart.HEAD, face, false, MinecraftSkinModel.CLASSIC_STEVE)
            val fill = if (face == SkinFace.FRONT) skinTone else hairColor
            fillRegion(bmp, r, fill)
        }
        // Hair fringe & eyes on Head Front (8, 8, 8x8)
        for (dx in 0 until 8) {
            bmp.setPixel(8 + dx, 8, hairColor)
            bmp.setPixel(8 + dx, 9, hairColor)
        }
        if (preset == SkinPreset.CYBER_CREEPER) {
            // Classic Creeper face pixels on head front
            fillRegion(bmp, SkinUvRegion(8, 8, 8, 8), 0xFF3CB043.toInt())
            fillRegion(bmp, SkinUvRegion(9, 10, 2, 2), 0xFF111810.toInt())
            fillRegion(bmp, SkinUvRegion(13, 10, 2, 2), 0xFF111810.toInt())
            fillRegion(bmp, SkinUvRegion(11, 12, 2, 2), 0xFF111810.toInt())
            fillRegion(bmp, SkinUvRegion(10, 13, 1, 2), 0xFF111810.toInt())
            fillRegion(bmp, SkinUvRegion(13, 13, 1, 2), 0xFF111810.toInt())
        } else {
            // Sharp eyes + visor accent
            bmp.setPixel(9, 11, eyeWhite)
            bmp.setPixel(10, 11, accent)
            bmp.setPixel(13, 11, accent)
            bmp.setPixel(14, 11, eyeWhite)
            bmp.setPixel(11, 14, 0xFF9C6B53.toInt())
            bmp.setPixel(12, 14, 0xFF9C6B53.toInt())
            // Visor / headband on overlay
            for (dx in 0 until 8) {
                bmp.setPixel(40 + dx, 9, accent)
            }
        }

        // Torso
        for (face in SkinFace.entries) {
            val r = getUvRegion(SkinBodyPart.TORSO, face, false, MinecraftSkinModel.CLASSIC_STEVE)
            fillRegion(bmp, r, primaryArmor)
        }
        // Glowing core stripe on Torso front & back
        fillRegion(bmp, SkinUvRegion(23, 22, 2, 6), accent)
        fillRegion(bmp, SkinUvRegion(20, 29, 8, 1), accent)
        fillRegion(bmp, SkinUvRegion(35, 22, 2, 6), accent)

        // Arms
        listOf(SkinBodyPart.RIGHT_ARM, SkinBodyPart.LEFT_ARM).forEach { arm ->
            for (face in SkinFace.entries) {
                val r = getUvRegion(arm, face, false, MinecraftSkinModel.CLASSIC_STEVE)
                fillRegion(bmp, r, primaryArmor)
                if (face != SkinFace.TOP && face != SkinFace.BOTTOM) {
                    // Glove/hand at bottom 3px
                    fillRegion(bmp, SkinUvRegion(r.x, r.y + r.height - 3, r.width, 3), skinTone)
                    // Accent cuff
                    fillRegion(bmp, SkinUvRegion(r.x, r.y + r.height - 4, r.width, 1), accent)
                }
            }
        }

        // Legs
        listOf(SkinBodyPart.RIGHT_LEG, SkinBodyPart.LEFT_LEG).forEach { leg ->
            for (face in SkinFace.entries) {
                val r = getUvRegion(leg, face, false, MinecraftSkinModel.CLASSIC_STEVE)
                fillRegion(bmp, r, pantsColor)
                if (face != SkinFace.TOP && face != SkinFace.BOTTOM) {
                    fillRegion(bmp, SkinUvRegion(r.x, r.y + r.height - 3, r.width, 3), bootColor)
                    fillRegion(bmp, SkinUvRegion(r.x, r.y + r.height - 4, r.width, 1), accent)
                }
            }
        }

        return bmp
    }

    fun normalizeImportedSkin(source: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(SKIN_SIZE, SKIN_SIZE, Bitmap.Config.ARGB_8888)
        result.eraseColor(Color.TRANSPARENT)
        if (source.width == 64 && source.height == 64) {
            val pixels = IntArray(64 * 64)
            source.getPixels(pixels, 0, 64, 0, 0, 64, 64)
            result.setPixels(pixels, 0, 64, 0, 0, 64, 64)
        } else if (source.width == 64 && source.height == 32) {
            val pixels = IntArray(64 * 32)
            source.getPixels(pixels, 0, 64, 0, 0, 64, 32)
            result.setPixels(pixels, 0, 64, 0, 0, 64, 32)
            // Mirror right arm/leg to left arm/leg slots for 64x64 Bedrock compatibility
            copyRect(result, 0, 16, 16, 48, 16, 16)
            copyRect(result, 40, 16, 32, 48, 16, 16)
        } else {
            val scaled = Bitmap.createScaledBitmap(source, SKIN_SIZE, SKIN_SIZE, false)
            val pixels = IntArray(64 * 64)
            scaled.getPixels(pixels, 0, 64, 0, 0, 64, 64)
            result.setPixels(pixels, 0, 64, 0, 0, 64, 64)
            if (scaled != source) scaled.recycle()
        }
        return result
    }

    fun floodFillRegion(
        bitmap: Bitmap,
        region: SkinUvRegion,
        localX: Int,
        localY: Int,
        newColor: Int
    ): Bitmap {
        val copy = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val startX = region.x + localX
        val startY = region.y + localY
        if (startX !in region.x until (region.x + region.width) ||
            startY !in region.y until (region.y + region.height)
        ) return copy

        val targetColor = copy.getPixel(startX, startY)
        if (targetColor == newColor) return copy

        val queue = ArrayDeque<Pair<Int, Int>>()
        queue.add(localX to localY)
        val visited = HashSet<Int>()

        while (queue.isNotEmpty()) {
            val (cx, cy) = queue.removeFirst()
            val key = cy * region.width + cx
            if (!visited.add(key)) continue
            if (cx !in 0 until region.width || cy !in 0 until region.height) continue
            val px = region.x + cx
            val py = region.y + cy
            if (copy.getPixel(px, py) != targetColor) continue
            copy.setPixel(px, py, newColor)
            queue.add((cx + 1) to cy)
            queue.add((cx - 1) to cy)
            queue.add(cx to (cy + 1))
            queue.add(cx to (cy - 1))
        }
        return copy
    }

    fun bitmapToPngBytes(bitmap: Bitmap): ByteArray {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
        return baos.toByteArray()
    }

    private fun fillRegion(bitmap: Bitmap, region: SkinUvRegion, color: Int) {
        for (py in region.y until (region.y + region.height).coerceAtMost(SKIN_SIZE)) {
            for (px in region.x until (region.x + region.width).coerceAtMost(SKIN_SIZE)) {
                bitmap.setPixel(px, py, color)
            }
        }
    }

    private fun copyRect(bmp: Bitmap, srcX: Int, srcY: Int, dstX: Int, dstY: Int, w: Int, h: Int) {
        for (y in 0 until h) {
            for (x in 0 until w) {
                bmp.setPixel(dstX + x, dstY + y, bmp.getPixel(srcX + x, srcY + y))
            }
        }
    }
}
