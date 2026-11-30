package com.lotm.spaceodyssey.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Pure-Kotlin glTF 2.0 Binary (.glb) parser with zero Android dependencies,
 * runnable both on Android devices (via AssetManager) and in JVM unit tests.
 */
object GlbParser {

    class ParsedPrimitive(
        val vertices: FloatArray, // stride 11: [x, y, z, nx, ny, nz, r, g, b, u, v]
        val indices: IntArray,
        val baseColor: FloatArray, // [r, g, b, a]
        val emissiveColor: FloatArray, // [r, g, b]
        val metallic: Float,
        val roughness: Float,
        val doubleSided: Boolean,
        val imageIndex: Int
    ) {
        val triangleCount: Int get() = indices.size / 3
    }

    class ParsedGlbModel(
        val primitives: List<ParsedPrimitive>,
        val images: List<ByteArray>,
        val boundsMin: Vec3,
        val boundsMax: Vec3,
        val totalTriangles: Int,
        val totalVertices: Int
    )

    private class RawPrimBuffer(
        val positions: FloatArray,
        val normals: FloatArray,
        val uvs: FloatArray,
        val colors: FloatArray?,
        val indices: IntArray,
        val baseColor: FloatArray,
        val emissiveColor: FloatArray,
        val metallic: Float,
        val roughness: Float,
        val doubleSided: Boolean,
        val imageIndex: Int
    )

    fun parseGlb(
        glbBytes: ByteArray,
        targetHalfExtent: Float = 1.0f,
        rotateY180: Boolean = false,
        rotateXNeg90: Boolean = false,
        recenter: Boolean = true
    ): ParsedGlbModel {
        require(glbBytes.size >= 20) { "GLB file too small (${glbBytes.size} bytes)" }
        val buf = ByteBuffer.wrap(glbBytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.getInt(0)
        val version = buf.getInt(4)
        require(magic == 0x46546C67) { "Invalid GLB magic: 0x${magic.toUInt().toString(16)}" }
        require(version == 2) { "Unsupported glTF version: $version" }

        var offset = 12
        var jsonText: String? = null
        var binBytes = ByteArray(0)

        while (offset + 8 <= glbBytes.size) {
            val chunkLen = buf.getInt(offset)
            val chunkType = buf.getInt(offset + 4)
            val chunkStart = offset + 8
            val chunkEnd = (chunkStart + chunkLen).coerceAtMost(glbBytes.size)
            if (chunkType == 0x4E4F534A) { // JSON
                jsonText = glbBytes.copyOfRange(chunkStart, chunkEnd).decodeToString()
            } else if (chunkType == 0x004E4942) { // BIN
                binBytes = glbBytes.copyOfRange(chunkStart, chunkEnd)
            }
            offset = chunkStart + chunkLen
        }

        val root = MiniJson.parse(requireNotNull(jsonText) { "Missing GLB JSON chunk" }) as Map<*, *>
        val bufferViews = (root["bufferViews"] as? List<*>) ?: emptyList<Any>()
        val accessors = (root["accessors"] as? List<*>) ?: emptyList<Any>()
        val materials = (root["materials"] as? List<*>) ?: emptyList<Any>()
        val textures = (root["textures"] as? List<*>) ?: emptyList<Any>()
        val imagesJson = (root["images"] as? List<*>) ?: emptyList<Any>()
        val meshes = (root["meshes"] as? List<*>) ?: emptyList<Any>()
        val nodes = (root["nodes"] as? List<*>) ?: emptyList<Any>()

        val binBuf = ByteBuffer.wrap(binBytes).order(ByteOrder.LITTLE_ENDIAN)

        // Extract embedded PNG/JPEG image payloads
        val extractedImages = ArrayList<ByteArray>(imagesJson.size)
        for (imObj in imagesJson) {
            val im = imObj as? Map<*, *> ?: continue
            val bvIdx = (im["bufferView"] as? Number)?.toInt()
            if (bvIdx != null && bvIdx in bufferViews.indices) {
                val bv = bufferViews[bvIdx] as Map<*, *>
                val bvOff = (bv["byteOffset"] as? Number)?.toInt() ?: 0
                val bvLen = (bv["byteLength"] as? Number)?.toInt() ?: 0
                val end = (bvOff + bvLen).coerceAtMost(binBytes.size)
                extractedImages.add(if (bvOff in 0..end) binBytes.copyOfRange(bvOff, end) else ByteArray(0))
            } else {
                extractedImages.add(ByteArray(0))
            }
        }

        // Compute parent relationships to traverse full scene hierarchy
        val hasParent = BooleanArray(nodes.size)
        for (nObj in nodes) {
            val n = nObj as? Map<*, *> ?: continue
            val children = (n["children"] as? List<*>) ?: continue
            for (c in children) {
                val ci = (c as? Number)?.toInt() ?: continue
                if (ci in hasParent.indices) hasParent[ci] = true
            }
        }

        val rawPrims = ArrayList<RawPrimBuffer>()

        fun processNode(nodeIdx: Int, parentMat: FloatArray) {
            if (nodeIdx !in nodes.indices) return
            val node = nodes[nodeIdx] as? Map<*, *> ?: return
            val localMat = nodeMatrix(node)
            val worldMat = mulMat4(parentMat, localMat)
            val normalMat3 = normalMatrix3(worldMat)

            val meshIdx = (node["mesh"] as? Number)?.toInt()
            if (meshIdx != null && meshIdx in meshes.indices) {
                val mesh = meshes[meshIdx] as Map<*, *>
                val prims = (mesh["primitives"] as? List<*>) ?: emptyList<Any>()
                for (pObj in prims) {
                    val prim = pObj as? Map<*, *> ?: continue
                    val mode = (prim["mode"] as? Number)?.toInt() ?: 4
                    if (mode != 4) continue // GL_TRIANGLES only

                    val attrs = prim["attributes"] as? Map<*, *> ?: continue
                    val posAccIdx = (attrs["POSITION"] as? Number)?.toInt() ?: continue
                    val rawPos = readFloatVec(accessors, bufferViews, binBuf, posAccIdx, 3)
                    val vertCount = rawPos.size / 3
                    if (vertCount == 0) continue

                    val worldPos = FloatArray(vertCount * 3)
                    for (i in 0 until vertCount) {
                        val vx = rawPos[i * 3]
                        val vy = rawPos[i * 3 + 1]
                        val vz = rawPos[i * 3 + 2]
                        worldPos[i * 3] = worldMat[0] * vx + worldMat[4] * vy + worldMat[8] * vz + worldMat[12]
                        worldPos[i * 3 + 1] = worldMat[1] * vx + worldMat[5] * vy + worldMat[9] * vz + worldMat[13]
                        worldPos[i * 3 + 2] = worldMat[2] * vx + worldMat[6] * vy + worldMat[10] * vz + worldMat[14]
                    }

                    val normAccIdx = (attrs["NORMAL"] as? Number)?.toInt()
                    val worldNorm = FloatArray(vertCount * 3)
                    if (normAccIdx != null) {
                        val rawNorm = readFloatVec(accessors, bufferViews, binBuf, normAccIdx, 3)
                        for (i in 0 until vertCount) {
                            val nx = rawNorm[i * 3]
                            val ny = rawNorm[i * 3 + 1]
                            val nz = rawNorm[i * 3 + 2]
                            var tx = normalMat3[0] * nx + normalMat3[3] * ny + normalMat3[6] * nz
                            var ty = normalMat3[1] * nx + normalMat3[4] * ny + normalMat3[7] * nz
                            var tz = normalMat3[2] * nx + normalMat3[5] * ny + normalMat3[8] * nz
                            val len = sqrt(tx * tx + ty * ty + tz * tz)
                            if (len > 1e-6f) {
                                tx /= len; ty /= len; tz /= len
                            } else {
                                tx = 0f; ty = 1f; tz = 0f
                            }
                            worldNorm[i * 3] = tx
                            worldNorm[i * 3 + 1] = ty
                            worldNorm[i * 3 + 2] = tz
                        }
                    } else {
                        for (i in 0 until vertCount) {
                            worldNorm[i * 3 + 1] = 1f
                        }
                    }

                    val uvAccIdx = (attrs["TEXCOORD_0"] as? Number)?.toInt()
                    val uvs = if (uvAccIdx != null) {
                        readFloatVec(accessors, bufferViews, binBuf, uvAccIdx, 2)
                    } else {
                        FloatArray(vertCount * 2)
                    }

                    val colAccIdx = (attrs["COLOR_0"] as? Number)?.toInt()
                    val colors = if (colAccIdx != null) {
                        readColorVec3(accessors, bufferViews, binBuf, colAccIdx, vertCount)
                    } else null

                    val idxAccIdx = (prim["indices"] as? Number)?.toInt()
                    val indices = if (idxAccIdx != null) {
                        readIndices(accessors, bufferViews, binBuf, idxAccIdx)
                    } else {
                        IntArray(vertCount) { it }
                    }
                    if (indices.size < 3) continue

                    // Material + texture lookup
                    val matIdx = (prim["material"] as? Number)?.toInt()
                    val mat = if (matIdx != null && matIdx in materials.indices) {
                        materials[matIdx] as? Map<*, *>
                    } else null
                    val pbr = mat?.get("pbrMetallicRoughness") as? Map<*, *>

                    val bcfList = pbr?.get("baseColorFactor") as? List<*>
                    val baseColor = floatArrayOf(
                        (bcfList?.getOrNull(0) as? Number)?.toFloat() ?: 1f,
                        (bcfList?.getOrNull(1) as? Number)?.toFloat() ?: 1f,
                        (bcfList?.getOrNull(2) as? Number)?.toFloat() ?: 1f,
                        (bcfList?.getOrNull(3) as? Number)?.toFloat() ?: 1f
                    )
                    // Skip fully transparent helper geometry (e.g. Maya alpha=0 shroud)
                    if (baseColor[3] < 0.05f) continue

                    val emList = mat?.get("emissiveFactor") as? List<*>
                    val emissive = floatArrayOf(
                        (emList?.getOrNull(0) as? Number)?.toFloat() ?: 0f,
                        (emList?.getOrNull(1) as? Number)?.toFloat() ?: 0f,
                        (emList?.getOrNull(2) as? Number)?.toFloat() ?: 0f
                    )
                    val metallic = (pbr?.get("metallicFactor") as? Number)?.toFloat() ?: 0.2f
                    val roughness = (pbr?.get("roughnessFactor") as? Number)?.toFloat() ?: 0.6f
                    val doubleSided = (mat?.get("doubleSided") as? Boolean) ?: false

                    val bctMap = pbr?.get("baseColorTexture") as? Map<*, *>
                    val texIdx = (bctMap?.get("index") as? Number)?.toInt()
                    var imgIdx = -1
                    if (texIdx != null && texIdx in textures.indices && uvAccIdx != null) {
                        val tex = textures[texIdx] as? Map<*, *>
                        val src = (tex?.get("source") as? Number)?.toInt()
                        if (src != null && src in extractedImages.indices && extractedImages[src].isNotEmpty()) {
                            imgIdx = src
                        }
                    }

                    // Untextured PBR baseColorFactor is linear in glTF 2.0 -> lift to sRGB for display
                    if (imgIdx < 0) {
                        baseColor[0] = linearToSrgb(baseColor[0])
                        baseColor[1] = linearToSrgb(baseColor[1])
                        baseColor[2] = linearToSrgb(baseColor[2])
                    }

                    rawPrims.add(
                        RawPrimBuffer(
                            positions = worldPos,
                            normals = worldNorm,
                            uvs = uvs,
                            colors = colors,
                            indices = indices,
                            baseColor = baseColor,
                            emissiveColor = emissive,
                            metallic = metallic,
                            roughness = roughness,
                            doubleSided = doubleSided,
                            imageIndex = imgIdx
                        )
                    )
                }
            }

            val children = (node["children"] as? List<*>) ?: emptyList<Any>()
            for (c in children) {
                val ci = (c as? Number)?.toInt() ?: continue
                processNode(ci, worldMat)
            }
        }

        val identity = floatArrayOf(
            1f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f,
            0f, 0f, 1f, 0f,
            0f, 0f, 0f, 1f
        )
        for (i in nodes.indices) {
            if (!hasParent[i]) {
                processNode(i, identity)
            }
        }

        // Compute assembled bounds
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY

        for (rp in rawPrims) {
            var i = 0
            while (i < rp.positions.size) {
                val x = rp.positions[i]
                val y = rp.positions[i + 1]
                val z = rp.positions[i + 2]
                if (x < minX) minX = x; if (x > maxX) maxX = x
                if (y < minY) minY = y; if (y > maxY) maxY = y
                if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
                i += 3
            }
        }
        if (rawPrims.isEmpty()) {
            minX = 0f; minY = 0f; minZ = 0f; maxX = 0f; maxY = 0f; maxZ = 0f
        }

        val cx = if (recenter) (minX + maxX) * 0.5f else 0f
        val cy = if (recenter) (minY + maxY) * 0.5f else 0f
        val cz = if (recenter) (minZ + maxZ) * 0.5f else 0f
        val halfSpan = max(max((maxX - minX) * 0.5f, (maxY - minY) * 0.5f), (maxZ - minZ) * 0.5f).coerceAtLeast(1e-5f)
        val normScale = if (targetHalfExtent > 0f) targetHalfExtent / halfSpan else 1f

        val finalPrims = ArrayList<ParsedPrimitive>(rawPrims.size)
        var totalTris = 0
        var totalVerts = 0
        var outMinX = Float.POSITIVE_INFINITY
        var outMinY = Float.POSITIVE_INFINITY
        var outMinZ = Float.POSITIVE_INFINITY
        var outMaxX = Float.NEGATIVE_INFINITY
        var outMaxY = Float.NEGATIVE_INFINITY
        var outMaxZ = Float.NEGATIVE_INFINITY

        for (rp in rawPrims) {
            val vCount = rp.positions.size / 3
            val interleaved = FloatArray(vCount * 11)
            for (i in 0 until vCount) {
                var px = (rp.positions[i * 3] - cx) * normScale
                var py = (rp.positions[i * 3 + 1] - cy) * normScale
                var pz = (rp.positions[i * 3 + 2] - cz) * normScale
                var nx = rp.normals[i * 3]
                var ny = rp.normals[i * 3 + 1]
                var nz = rp.normals[i * 3 + 2]

                if (rotateXNeg90) {
                    val ty = py; val tz = pz
                    py = tz; pz = -ty
                    val tny = ny; val tnz = nz
                    ny = tnz; nz = -tny
                }
                if (rotateY180) {
                    px = -px; pz = -pz
                    nx = -nx; nz = -nz
                }

                if (px < outMinX) outMinX = px; if (px > outMaxX) outMaxX = px
                if (py < outMinY) outMinY = py; if (py > outMaxY) outMaxY = py
                if (pz < outMinZ) outMinZ = pz; if (pz > outMaxZ) outMaxZ = pz

                val out = i * 11
                interleaved[out] = px
                interleaved[out + 1] = py
                interleaved[out + 2] = pz
                interleaved[out + 3] = nx
                interleaved[out + 4] = ny
                interleaved[out + 5] = nz
                if (rp.colors != null) {
                    interleaved[out + 6] = rp.colors[i * 3]
                    interleaved[out + 7] = rp.colors[i * 3 + 1]
                    interleaved[out + 8] = rp.colors[i * 3 + 2]
                } else {
                    interleaved[out + 6] = 1f
                    interleaved[out + 7] = 1f
                    interleaved[out + 8] = 1f
                }
                interleaved[out + 9] = rp.uvs[i * 2]
                interleaved[out + 10] = rp.uvs[i * 2 + 1]
            }
            totalTris += rp.indices.size / 3
            totalVerts += vCount
            finalPrims.add(
                ParsedPrimitive(
                    vertices = interleaved,
                    indices = rp.indices,
                    baseColor = rp.baseColor,
                    emissiveColor = rp.emissiveColor,
                    metallic = rp.metallic,
                    roughness = rp.roughness,
                    doubleSided = rp.doubleSided,
                    imageIndex = rp.imageIndex
                )
            )
        }

        val bMin = if (rawPrims.isEmpty()) Vec3.ZERO else Vec3(outMinX, outMinY, outMinZ)
        val bMax = if (rawPrims.isEmpty()) Vec3.ZERO else Vec3(outMaxX, outMaxY, outMaxZ)

        return ParsedGlbModel(
            primitives = finalPrims,
            images = extractedImages,
            boundsMin = bMin,
            boundsMax = bMax,
            totalTriangles = totalTris,
            totalVertices = totalVerts
        )
    }

    private fun linearToSrgb(c: Float): Float {
        val clamped = c.coerceIn(0f, 1f)
        return if (clamped <= 0.0031308f) clamped * 12.92f else (1.055f * clamped.pow(1f / 2.4f) - 0.055f)
    }

    private fun readFloatVec(
        accessors: List<*>,
        bufferViews: List<*>,
        binBuf: ByteBuffer,
        accIdx: Int,
        numComps: Int
    ): FloatArray {
        val acc = accessors[accIdx] as Map<*, *>
        val bvIdx = (acc["bufferView"] as? Number)?.toInt() ?: return FloatArray(0)
        val bv = bufferViews[bvIdx] as Map<*, *>
        val baseOff = ((bv["byteOffset"] as? Number)?.toInt() ?: 0) + ((acc["byteOffset"] as? Number)?.toInt() ?: 0)
        val count = (acc["count"] as? Number)?.toInt() ?: 0
        val compType = (acc["componentType"] as? Number)?.toInt() ?: 5126
        val compSize = when (compType) {
            5120, 5121 -> 1
            5122, 5123 -> 2
            else -> 4
        }
        val stride = max((bv["byteStride"] as? Number)?.toInt() ?: 0, compSize * numComps)
        val normalized = (acc["normalized"] as? Boolean) ?: false

        val out = FloatArray(count * numComps)
        for (i in 0 until count) {
            val row = baseOff + i * stride
            for (c in 0 until numComps) {
                val p = row + c * compSize
                out[i * numComps + c] = when (compType) {
                    5126 -> binBuf.getFloat(p)
                    5121 -> {
                        val v = (binBuf.get(p).toInt() and 0xFF).toFloat()
                        if (normalized) v / 255f else v
                    }
                    5123 -> {
                        val v = (binBuf.getShort(p).toInt() and 0xFFFF).toFloat()
                        if (normalized) v / 65535f else v
                    }
                    5122 -> {
                        val v = binBuf.getShort(p).toFloat()
                        if (normalized) max(v / 32767f, -1f) else v
                    }
                    5120 -> {
                        val v = binBuf.get(p).toFloat()
                        if (normalized) max(v / 127f, -1f) else v
                    }
                    else -> 0f
                }
            }
        }
        return out
    }

    private fun readColorVec3(
        accessors: List<*>,
        bufferViews: List<*>,
        binBuf: ByteBuffer,
        accIdx: Int,
        vertCount: Int
    ): FloatArray {
        val acc = accessors[accIdx] as Map<*, *>
        val type = acc["type"] as? String ?: "VEC3"
        val comps = if (type == "VEC4") 4 else 3
        val raw = readFloatVec(accessors, bufferViews, binBuf, accIdx, comps)
        if (comps == 3) return raw
        val out = FloatArray(vertCount * 3)
        for (i in 0 until min(vertCount, raw.size / 4)) {
            out[i * 3] = raw[i * 4]
            out[i * 3 + 1] = raw[i * 4 + 1]
            out[i * 3 + 2] = raw[i * 4 + 2]
        }
        return out
    }

    private fun readIndices(
        accessors: List<*>,
        bufferViews: List<*>,
        binBuf: ByteBuffer,
        accIdx: Int
    ): IntArray {
        val acc = accessors[accIdx] as Map<*, *>
        val bvIdx = (acc["bufferView"] as? Number)?.toInt() ?: return IntArray(0)
        val bv = bufferViews[bvIdx] as Map<*, *>
        val baseOff = ((bv["byteOffset"] as? Number)?.toInt() ?: 0) + ((acc["byteOffset"] as? Number)?.toInt() ?: 0)
        val count = (acc["count"] as? Number)?.toInt() ?: 0
        val compType = (acc["componentType"] as? Number)?.toInt() ?: 5123
        val compSize = when (compType) {
            5121 -> 1
            5123 -> 2
            else -> 4
        }
        val stride = max((bv["byteStride"] as? Number)?.toInt() ?: 0, compSize)
        val out = IntArray(count)
        for (i in 0 until count) {
            val p = baseOff + i * stride
            out[i] = when (compType) {
                5121 -> binBuf.get(p).toInt() and 0xFF
                5123 -> binBuf.getShort(p).toInt() and 0xFFFF
                5125 -> binBuf.getInt(p)
                else -> 0
            }
        }
        return out
    }

    private fun nodeMatrix(node: Map<*, *>): FloatArray {
        val matList = node["matrix"] as? List<*>
        if (matList != null && matList.size == 16) {
            return FloatArray(16) { i -> (matList[i] as Number).toFloat() }
        }
        val t = node["translation"] as? List<*>
        val r = node["rotation"] as? List<*>
        val s = node["scale"] as? List<*>
        val tx = (t?.getOrNull(0) as? Number)?.toFloat() ?: 0f
        val ty = (t?.getOrNull(1) as? Number)?.toFloat() ?: 0f
        val tz = (t?.getOrNull(2) as? Number)?.toFloat() ?: 0f
        val qx = (r?.getOrNull(0) as? Number)?.toFloat() ?: 0f
        val qy = (r?.getOrNull(1) as? Number)?.toFloat() ?: 0f
        val qz = (r?.getOrNull(2) as? Number)?.toFloat() ?: 0f
        val qw = (r?.getOrNull(3) as? Number)?.toFloat() ?: 1f
        val sx = (s?.getOrNull(0) as? Number)?.toFloat() ?: 1f
        val sy = (s?.getOrNull(1) as? Number)?.toFloat() ?: 1f
        val sz = (s?.getOrNull(2) as? Number)?.toFloat() ?: 1f

        val xx = qx * qx; val yy = qy * qy; val zz = qz * qz
        val xy = qx * qy; val xz = qx * qz; val yz = qy * qz
        val wx = qw * qx; val wy = qw * qy; val wz = qw * qz

        // Column-major T * R * S
        return floatArrayOf(
            (1f - 2f * (yy + zz)) * sx, (2f * (xy + wz)) * sx, (2f * (xz - wy)) * sx, 0f,
            (2f * (xy - wz)) * sy, (1f - 2f * (xx + zz)) * sy, (2f * (yz + wx)) * sy, 0f,
            (2f * (xz + wy)) * sz, (2f * (yz - wx)) * sz, (1f - 2f * (xx + yy)) * sz, 0f,
            tx, ty, tz, 1f
        )
    }

    private fun mulMat4(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(16)
        for (col in 0 until 4) {
            for (row in 0 until 4) {
                out[col * 4 + row] =
                    a[0 * 4 + row] * b[col * 4 + 0] +
                    a[1 * 4 + row] * b[col * 4 + 1] +
                    a[2 * 4 + row] * b[col * 4 + 2] +
                    a[3 * 4 + row] * b[col * 4 + 3]
            }
        }
        return out
    }

    private fun normalMatrix3(m: FloatArray): FloatArray {
        // Inverse-transpose of upper-left 3x3 column-major matrix
        val a00 = m[0]; val a10 = m[1]; val a20 = m[2]
        val a01 = m[4]; val a11 = m[5]; val a21 = m[6]
        val a02 = m[8]; val a12 = m[9]; val a22 = m[10]

        val c00 = a11 * a22 - a12 * a21
        val c10 = -(a01 * a22 - a02 * a21)
        val c20 = a01 * a12 - a02 * a11
        val c01 = -(a10 * a22 - a12 * a20)
        val c11 = a00 * a22 - a02 * a20
        val c21 = -(a00 * a12 - a02 * a10)
        val c02 = a10 * a21 - a11 * a20
        val c12 = -(a00 * a21 - a01 * a20)
        val c22 = a00 * a11 - a01 * a10

        val det = a00 * c00 + a01 * c01 + a02 * c02
        if (kotlin.math.abs(det) < 1e-12f) {
            return floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
        }
        val invDet = 1f / det
        // Cofactor matrix IS transpose of adjugate, so column-major cofactor = inverse-transpose!
        return floatArrayOf(
            c00 * invDet, c10 * invDet, c20 * invDet,
            c01 * invDet, c11 * invDet, c21 * invDet,
            c02 * invDet, c12 * invDet, c22 * invDet
        )
    }

    /** Lightweight RFC-8259 JSON parser so GLB parsing needs zero Android org.json stubs. */
    private object MiniJson {
        fun parse(src: String): Any? {
            val state = Parser(src)
            val res = state.readValue()
            return res
        }

        private class Parser(private val s: String) {
            var pos = 0

            fun skipWs() {
                while (pos < s.length && s[pos].isWhitespace()) pos++
            }

            fun readValue(): Any? {
                skipWs()
                if (pos >= s.length) return null
                return when (val ch = s[pos]) {
                    '{' -> readObject()
                    '[' -> readArray()
                    '"' -> readString()
                    't' -> { pos += 4; true }
                    'f' -> { pos += 5; false }
                    'n' -> { pos += 4; null }
                    '-', in '0'..'9' -> readNumber()
                    else -> error("Unexpected JSON char '$ch' at $pos")
                }
            }

            fun readObject(): Map<String, Any?> {
                pos++ // '{'
                val map = HashMap<String, Any?>()
                skipWs()
                if (pos < s.length && s[pos] == '}') { pos++; return map }
                while (pos < s.length) {
                    skipWs()
                    val key = readString()
                    skipWs()
                    if (pos < s.length && s[pos] == ':') pos++
                    val valObj = readValue()
                    map[key] = valObj
                    skipWs()
                    if (pos < s.length && s[pos] == ',') {
                        pos++
                    } else {
                        if (pos < s.length && s[pos] == '}') pos++
                        break
                    }
                }
                return map
            }

            fun readArray(): List<Any?> {
                pos++ // '['
                val list = ArrayList<Any?>()
                skipWs()
                if (pos < s.length && s[pos] == ']') { pos++; return list }
                while (pos < s.length) {
                    list.add(readValue())
                    skipWs()
                    if (pos < s.length && s[pos] == ',') {
                        pos++
                    } else {
                        if (pos < s.length && s[pos] == ']') pos++
                        break
                    }
                }
                return list
            }

            fun readString(): String {
                pos++ // '"'
                val sb = StringBuilder()
                while (pos < s.length) {
                    val c = s[pos++]
                    if (c == '"') return sb.toString()
                    if (c == '\\' && pos < s.length) {
                        when (val esc = s[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 <= s.length) {
                                    sb.append(s.substring(pos, pos + 4).toInt(16).toChar())
                                    pos += 4
                                }
                            }
                            else -> sb.append(esc)
                        }
                    } else {
                        sb.append(c)
                    }
                }
                return sb.toString()
            }

            fun readNumber(): Number {
                val start = pos
                var isFloat = false
                if (s[pos] == '-') pos++
                while (pos < s.length && s[pos] in '0'..'9') pos++
                if (pos < s.length && s[pos] == '.') {
                    isFloat = true; pos++
                    while (pos < s.length && s[pos] in '0'..'9') pos++
                }
                if (pos < s.length && (s[pos] == 'e' || s[pos] == 'E')) {
                    isFloat = true; pos++
                    if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) pos++
                    while (pos < s.length && s[pos] in '0'..'9') pos++
                }
                val token = s.substring(start, pos)
                return if (isFloat) {
                    token.toDouble()
                } else {
                    val l = token.toLong()
                    if (l in Int.MIN_VALUE..Int.MAX_VALUE) l.toInt() else l
                }
            }
        }
    }
}
