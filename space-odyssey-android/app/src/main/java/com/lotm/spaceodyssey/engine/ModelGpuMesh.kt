package com.lotm.spaceodyssey.engine

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLUtils
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * OpenGL ES 3.0 GPU mesh & embedded texture uploader for parsed glTF 2.0 (.glb) 3D models.
 */
class ModelGpuMesh(parsed: GlbParser.ParsedGlbModel) {

    private class SubMeshGpu(
        val vaoId: Int,
        val vboId: Int,
        val eboId: Int,
        val indexCount: Int,
        val baseColor: FloatArray,
        val emissiveColor: FloatArray,
        val metallic: Float,
        val roughness: Float,
        val doubleSided: Boolean,
        val textureId: Int
    )

    private val textureIds: IntArray
    private val subMeshes: List<SubMeshGpu>

    init {
        textureIds = IntArray(parsed.images.size) { idx ->
            uploadTexture(parsed.images[idx])
        }

        val list = ArrayList<SubMeshGpu>(parsed.primitives.size)
        for (prim in parsed.primitives) {
            val vaos = IntArray(1)
            val bufs = IntArray(2)
            GLES30.glGenVertexArrays(1, vaos, 0)
            GLES30.glGenBuffers(2, bufs, 0)

            val vb = ByteBuffer.allocateDirect(prim.vertices.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .put(prim.vertices)
            vb.position(0)

            val ib = ByteBuffer.allocateDirect(prim.indices.size * 4)
                .order(ByteOrder.nativeOrder())
                .asIntBuffer()
                .put(prim.indices)
            ib.position(0)

            GLES30.glBindVertexArray(vaos[0])
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bufs[0])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, prim.vertices.size * 4, vb, GLES30.GL_STATIC_DRAW)

            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, bufs[1])
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, prim.indices.size * 4, ib, GLES30.GL_STATIC_DRAW)

            val strideBytes = 11 * 4
            // aPos (location = 0)
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, strideBytes, 0)
            // aNormal (location = 1)
            GLES30.glEnableVertexAttribArray(1)
            GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, strideBytes, 3 * 4)
            // aColor (location = 2)
            GLES30.glEnableVertexAttribArray(2)
            GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, strideBytes, 6 * 4)
            // aTexCoord (location = 3)
            GLES30.glEnableVertexAttribArray(3)
            GLES30.glVertexAttribPointer(3, 2, GLES30.GL_FLOAT, false, strideBytes, 9 * 4)

            GLES30.glBindVertexArray(0)

            val texId = if (prim.imageIndex in textureIds.indices) textureIds[prim.imageIndex] else 0
            list.add(
                SubMeshGpu(
                    vaoId = vaos[0],
                    vboId = bufs[0],
                    eboId = bufs[1],
                    indexCount = prim.indices.size,
                    baseColor = prim.baseColor,
                    emissiveColor = prim.emissiveColor,
                    metallic = prim.metallic,
                    roughness = prim.roughness,
                    doubleSided = prim.doubleSided,
                    textureId = texId
                )
            )
        }
        subMeshes = list
    }

    private fun uploadTexture(imgBytes: ByteArray): Int {
        if (imgBytes.isEmpty()) return 0
        val bmp = BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size) ?: return 0
        val tex = IntArray(1)
        GLES30.glGenTextures(1, tex, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        bmp.recycle()
        return tex[0]
    }

    fun draw(shader: ShaderProgram, baseSpecular: Float = 0.45f) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        shader.setInt("uBaseColorTex", 0)

        var cullEnabled = true
        for (sm in subMeshes) {
            if (sm.doubleSided == cullEnabled) {
                if (sm.doubleSided) {
                    GLES30.glDisable(GLES30.GL_CULL_FACE)
                    cullEnabled = false
                } else {
                    GLES30.glEnable(GLES30.GL_CULL_FACE)
                    cullEnabled = true
                }
            }

            if (sm.textureId != 0) {
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sm.textureId)
                shader.setInt("uHasTexture", 1)
            } else {
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
                shader.setInt("uHasTexture", 0)
            }

            shader.setVec4("uBaseColorFactor", sm.baseColor[0], sm.baseColor[1], sm.baseColor[2], sm.baseColor[3])
            shader.setVec3("uEmissiveColor", sm.emissiveColor[0], sm.emissiveColor[1], sm.emissiveColor[2])
            val spec = (baseSpecular * (1.15f - sm.roughness * 0.45f) + sm.metallic * 0.35f).coerceIn(0.12f, 1.2f)
            shader.setFloat("uSpecular", spec)

            GLES30.glBindVertexArray(sm.vaoId)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, sm.indexCount, GLES30.GL_UNSIGNED_INT, 0)
            GLES30.glBindVertexArray(0)
            // (#216, #218) Real submission accounting; see RenderStats.
            RenderStats.recordDraw(sm.indexCount / 3)
        }

        if (!cullEnabled) {
            GLES30.glEnable(GLES30.GL_CULL_FACE)
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    }

    fun dispose() {
        for (sm in subMeshes) {
            if (sm.vaoId != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(sm.vaoId), 0)
            GLES30.glDeleteBuffers(2, intArrayOf(sm.vboId, sm.eboId), 0)
        }
        val validTex = textureIds.filter { it != 0 }.toIntArray()
        if (validTex.isNotEmpty()) {
            GLES30.glDeleteTextures(validTex.size, validTex, 0)
        }
    }

    companion object {
        private const val TAG = "ModelGpuMesh"

        /** (#265, #266) Bilingual failures, surfaced in the diagnostics panel. */
        val failures: MutableList<GlbFailure> = mutableListOf()
        var loadedCount: Int = 0
            private set

        private fun recordFailure(path: String, ar: String, en: String) {
            if (failures.size < 64) failures.add(GlbFailure(path, ar, en))
        }

        /** (#268) Releases every live model and reports how many were freed. */
        fun disposeAll(models: Iterable<ModelGpuMesh?>): Int {
            var freed = 0
            for (m in models) {
                if (m != null) {
                    m.release()
                    freed += 1
                }
            }
            return freed
        }

        fun loadFromAssets(
            assets: AssetManager?,
            assetPath: String,
            targetHalfExtent: Float,
            rotateY180: Boolean = false,
            rotateXNeg90: Boolean = false
        ): ModelGpuMesh? {
            if (assets == null) return null
            return try {
                val bytes = assets.open(assetPath).use { it.readBytes() }
                // (#266) Validate the container before handing it to the parser, so a
                // truncated or non-glTF asset is reported as such instead of surfacing as
                // an obscure index-out-of-bounds deep inside the parser.
                val headerProblem = GlbDiagnostics.validate(bytes)
                if (headerProblem != null) {
                    recordFailure(assetPath, headerProblem.arabic, headerProblem.english)
                    return null
                }
                val parsed = GlbParser.parseGlb(
                    bytes,
                    targetHalfExtent = targetHalfExtent,
                    rotateY180 = rotateY180,
                    rotateXNeg90 = rotateXNeg90
                )
                loadedCount += 1
                ModelGpuMesh(parsed)
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to load GLB '$assetPath': ${t.message}")
                // (#265) The failure is recorded with a user-facing bilingual message so
                // the diagnostics panel can show which asset is missing and why.
                recordFailure(assetPath, "ملف نموذج تالف", "corrupt model file")
                null
            }
        }
    }

    /**
     * (#180) Frees every sub-mesh buffer and texture. The glTF loader allocates a VAO,
     * two buffers and up to two textures per sub-mesh, so a rebuild that skipped this
     * leaked tens of megabytes per context loss.
     */
    fun release() {
        for (sub in subMeshes) {
            GLES30.glDeleteVertexArrays(1, intArrayOf(sub.vaoId), 0)
            GLES30.glDeleteBuffers(1, intArrayOf(sub.vboId), 0)
            GLES30.glDeleteBuffers(1, intArrayOf(sub.eboId), 0)
        }
        for (tex in textureIds) {
            if (tex != 0) GLES30.glDeleteTextures(1, intArrayOf(tex), 0)
        }
    }
}

/** (#265) One model-loading failure, in both languages. */
data class GlbFailure(val path: String, val messageAr: String, val messageEn: String)

/**
 * §3 (265, #266) — Cheap structural validation of a binary glTF container.
 *
 * The magic, version, declared length and first chunk header are checked before the
 * parser allocates anything. A 0-byte file, a JSON file renamed to `.glb`, or a
 * truncated download is now identified as exactly that.
 */
object GlbDiagnostics {

    data class Problem(val arabic: String, val english: String)

    fun validate(bytes: ByteArray): Problem? {
        if (bytes.size < 20) {
            return Problem("ملف أصغر من ترويسة GLB", "file is smaller than a GLB header")
        }
        val magic = String(bytes, 0, 4, Charsets.US_ASCII)
        if (magic != "glTF") {
            return Problem("ليس ملف glTF (البصمة '$magic')", "not a glTF file (magic '$magic')")
        }
        val version = readIntLe(bytes, 4)
        if (version != 2) {
            return Problem("إصدار glTF غير مدعوم ($version)", "unsupported glTF version ($version)")
        }
        val declared = readIntLe(bytes, 8)
        if (declared <= 0 || declared > bytes.size) {
            return Problem(
                "الطول المعلن ($declared) يتجاوز حجم الملف (${bytes.size})",
                "declared length ($declared) exceeds the file size (${bytes.size})"
            )
        }
        val chunkType = readIntLe(bytes, 16)
        // 0x4E4F534A == "JSON"
        if (chunkType != 0x4E4F534A) {
            return Problem("أول مقطع ليس JSON", "first chunk is not JSON")
        }
        return null
    }

    private fun readIntLe(b: ByteArray, offset: Int): Int =
        (b[offset].toInt() and 0xFF) or
            ((b[offset + 1].toInt() and 0xFF) shl 8) or
            ((b[offset + 2].toInt() and 0xFF) shl 16) or
            ((b[offset + 3].toInt() and 0xFF) shl 24)
}
