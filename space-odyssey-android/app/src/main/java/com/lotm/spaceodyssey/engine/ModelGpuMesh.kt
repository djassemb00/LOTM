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
                val parsed = GlbParser.parseGlb(
                    bytes,
                    targetHalfExtent = targetHalfExtent,
                    rotateY180 = rotateY180,
                    rotateXNeg90 = rotateXNeg90
                )
                ModelGpuMesh(parsed)
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to load GLB '$assetPath': ${t.message}")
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
