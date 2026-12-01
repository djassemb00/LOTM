package com.lotm.spaceodyssey.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * CPU-side interleaved mesh geometry:
 * stride = 9 floats per vertex -> [x, y, z, nx, ny, nz, r, g, b]
 */
class MeshData(
    val vertices: FloatArray,
    val indices: IntArray
) {
    val vertexCount: Int get() = vertices.size / FLOATS_PER_VERTEX
    val indexCount: Int get() = indices.size

    companion object {
        const val FLOATS_PER_VERTEX = 9
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}

class GpuMesh(data: MeshData) {

    private var vaoId: Int = 0
    private var vboId: Int = 0
    private var eboId: Int = 0
    private val indexCount: Int = data.indexCount

    init {
        val vaos = IntArray(1)
        val buffers = IntArray(2)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(2, buffers, 0)

        vaoId = vaos[0]
        vboId = buffers[0]
        eboId = buffers[1]

        val vb = ByteBuffer.allocateDirect(data.vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(data.vertices)
        vb.position(0)

        val ib = ByteBuffer.allocateDirect(data.indices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asIntBuffer()
            .put(data.indices)
        ib.position(0)

        GLES30.glBindVertexArray(vaoId)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER,
            data.vertices.size * 4,
            vb,
            GLES30.GL_STATIC_DRAW
        )

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, eboId)
        GLES30.glBufferData(
            GLES30.GL_ELEMENT_ARRAY_BUFFER,
            data.indices.size * 4,
            ib,
            GLES30.GL_STATIC_DRAW
        )

        // Position (location = 0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, MeshData.STRIDE_BYTES, 0)

        // Normal (location = 1)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, MeshData.STRIDE_BYTES, 3 * 4)

        // Color (location = 2)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, MeshData.STRIDE_BYTES, 6 * 4)

        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        if (vaoId == 0 || indexCount == 0) return
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindVertexArray(0)
        // (#216, #218) Count what the GPU was actually asked to draw, here at the
        // submission site, instead of inferring it from an LOD table afterwards.
        RenderStats.recordDraw(indexCount / 3)
    }

    fun dispose() {
        if (vaoId != 0) {
            GLES30.glDeleteVertexArrays(1, intArrayOf(vaoId), 0)
            vaoId = 0
        }
        val toDelete = intArrayOf(vboId, eboId)
        if (vboId != 0 || eboId != 0) {
            GLES30.glDeleteBuffers(2, toDelete, 0)
            vboId = 0
            eboId = 0
        }
    }

    /** (#180) Frees the VAO/VBO/EBO owned by this mesh. */
    fun release() {
        if (vaoId != 0) {
            GLES30.glDeleteVertexArrays(1, intArrayOf(vaoId), 0)
            vaoId = 0
        }
        if (vboId != 0 || eboId != 0) {
            GLES30.glDeleteBuffers(1, intArrayOf(vboId), 0)
            GLES30.glDeleteBuffers(1, intArrayOf(eboId), 0)
            vboId = 0
            eboId = 0
        }
    }
}
