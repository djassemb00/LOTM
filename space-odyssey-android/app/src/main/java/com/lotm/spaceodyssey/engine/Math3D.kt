package com.lotm.spaceodyssey.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {

    operator fun plus(o: Vec3): Vec3 = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3): Vec3 = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float): Vec3 = Vec3(x * s, y * s, z * s)
    operator fun div(s: Float): Vec3 = Vec3(x / s, y / s, z / s)
    operator fun unaryMinus(): Vec3 = Vec3(-x, -y, -z)

    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z

    fun cross(o: Vec3): Vec3 = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )

    fun lengthSq(): Float = x * x + y * y + z * z
    fun length(): Float = sqrt(lengthSq())

    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else FORWARD
    }

    fun distanceTo(o: Vec3): Float = (this - o).length()
    fun distanceSqTo(o: Vec3): Float = (this - o).lengthSq()

    fun lerp(target: Vec3, t: Float): Vec3 {
        val k = t.coerceIn(0f, 1f)
        return Vec3(
            x + (target.x - x) * k,
            y + (target.y - y) * k,
            z + (target.z - z) * k
        )
    }

    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
        val ONE = Vec3(1f, 1f, 1f)
        val RIGHT = Vec3(1f, 0f, 0f)
        val UP = Vec3(0f, 1f, 0f)
        val FORWARD = Vec3(0f, 0f, -1f)
    }
}

data class Quat(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val w: Float = 1f
) {
    operator fun times(o: Quat): Quat = Quat(
        w * o.x + x * o.w + y * o.z - z * o.y,
        w * o.y - x * o.z + y * o.w + z * o.x,
        w * o.z + x * o.y - y * o.x + z * o.w,
        w * o.w - x * o.x - y * o.y - z * o.z
    )

    fun normalized(): Quat {
        val len = sqrt(x * x + y * y + z * z + w * w)
        return if (len > 1e-6f) Quat(x / len, y / len, z / len, w / len) else IDENTITY
    }

    fun conjugate(): Quat = Quat(-x, -y, -z, w)

    fun rotate(v: Vec3): Vec3 {
        val qx = x
        val qy = y
        val qz = z
        val qw = w
        val tx = 2f * (qy * v.z - qz * v.y)
        val ty = 2f * (qz * v.x - qx * v.z)
        val tz = 2f * (qx * v.y - qy * v.x)
        return Vec3(
            v.x + qw * tx + (qy * tz - qz * ty),
            v.y + qw * ty + (qz * tx - qx * tz),
            v.z + qw * tz + (qx * ty - qy * tx)
        )
    }

    fun forward(): Vec3 = rotate(Vec3.FORWARD).normalized()
    fun up(): Vec3 = rotate(Vec3.UP).normalized()
    fun right(): Vec3 = rotate(Vec3.RIGHT).normalized()

    fun slerp(target: Quat, t: Float): Quat {
        val k = t.coerceIn(0f, 1f)
        var dot = x * target.x + y * target.y + z * target.z + w * target.w
        var tx = target.x
        var ty = target.y
        var tz = target.z
        var tw = target.w
        if (dot < 0f) {
            dot = -dot
            tx = -tx
            ty = -ty
            tz = -tz
            tw = -tw
        }
        if (dot > 0.9995f) {
            return Quat(
                x + (tx - x) * k,
                y + (ty - y) * k,
                z + (tz - z) * k,
                w + (tw - w) * k
            ).normalized()
        }
        val theta0 = acos(dot.coerceIn(-1f, 1f))
        val theta = theta0 * k
        val sinTheta = sin(theta)
        val sinTheta0 = sin(theta0)
        val s0 = cos(theta) - dot * sinTheta / sinTheta0
        val s1 = sinTheta / sinTheta0
        return Quat(
            s0 * x + s1 * tx,
            s0 * y + s1 * ty,
            s0 * z + s1 * tz,
            s0 * w + s1 * tw
        ).normalized()
    }

    fun toMatrix4(out: FloatArray = FloatArray(16)): FloatArray {
        val xx = x * x
        val yy = y * y
        val zz = z * z
        val xy = x * y
        val xz = x * z
        val yz = y * z
        val wx = w * x
        val wy = w * y
        val wz = w * z

        out[0] = 1f - 2f * (yy + zz)
        out[1] = 2f * (xy + wz)
        out[2] = 2f * (xz - wy)
        out[3] = 0f

        out[4] = 2f * (xy - wz)
        out[5] = 1f - 2f * (xx + zz)
        out[6] = 2f * (yz + wx)
        out[7] = 0f

        out[8] = 2f * (xz + wy)
        out[9] = 2f * (yz - wx)
        out[10] = 1f - 2f * (xx + yy)
        out[11] = 0f

        out[12] = 0f
        out[13] = 0f
        out[14] = 0f
        out[15] = 1f
        return out
    }

    companion object {
        val IDENTITY = Quat(0f, 0f, 0f, 1f)

        fun fromAxisAngle(axis: Vec3, angleRad: Float): Quat {
            val n = axis.normalized()
            val half = angleRad * 0.5f
            val s = sin(half)
            return Quat(n.x * s, n.y * s, n.z * s, cos(half)).normalized()
        }

        fun lookRotation(forwardDir: Vec3, upHint: Vec3 = Vec3.UP): Quat {
            val f = forwardDir.normalized()
            var r = f.cross(upHint)
            if (r.lengthSq() < 1e-6f) {
                r = f.cross(Vec3.RIGHT)
            }
            r = r.normalized()
            val u = r.cross(f).normalized()
            // Basis columns: right = r, up = u, back = -f (since forward is -Z)
            val m00 = r.x; val m01 = u.x; val m02 = -f.x
            val m10 = r.y; val m11 = u.y; val m12 = -f.y
            val m20 = r.z; val m21 = u.z; val m22 = -f.z

            val trace = m00 + m11 + m22
            return if (trace > 0f) {
                val s = sqrt(trace + 1f) * 2f
                Quat(
                    (m21 - m12) / s,
                    (m02 - m20) / s,
                    (m10 - m01) / s,
                    0.25f * s
                ).normalized()
            } else if (m00 > m11 && m00 > m22) {
                val s = sqrt(1f + m00 - m11 - m22) * 2f
                Quat(
                    0.25f * s,
                    (m01 + m10) / s,
                    (m02 + m20) / s,
                    (m21 - m12) / s
                ).normalized()
            } else if (m11 > m22) {
                val s = sqrt(1f + m11 - m00 - m22) * 2f
                Quat(
                    (m01 + m10) / s,
                    0.25f * s,
                    (m12 + m21) / s,
                    (m02 - m20) / s
                ).normalized()
            } else {
                val s = sqrt(1f + m22 - m00 - m11) * 2f
                Quat(
                    (m02 + m20) / s,
                    (m12 + m21) / s,
                    0.25f * s,
                    (m10 - m01) / s
                ).normalized()
            }
        }
    }
}

data class ScreenProjection(
    val x: Float,
    val y: Float,
    val inFront: Boolean,
    val onScreen: Boolean
)

object Mat4 {

    fun identity(out: FloatArray = FloatArray(16)): FloatArray {
        for (i in 0 until 16) out[i] = 0f
        out[0] = 1f
        out[5] = 1f
        out[10] = 1f
        out[15] = 1f
        return out
    }

    fun perspective(
        fovYDeg: Float,
        aspect: Float,
        near: Float,
        far: Float,
        out: FloatArray = FloatArray(16)
    ): FloatArray {
        val f = 1f / tan(fovYDeg * (PI.toFloat() / 180f) * 0.5f)
        for (i in 0 until 16) out[i] = 0f
        out[0] = f / aspect.coerceAtLeast(0.01f)
        out[5] = f
        out[10] = (far + near) / (near - far)
        out[11] = -1f
        out[14] = (2f * far * near) / (near - far)
        return out
    }

    fun lookAt(
        eye: Vec3,
        target: Vec3,
        up: Vec3,
        out: FloatArray = FloatArray(16)
    ): FloatArray {
        val f = (target - eye).normalized()
        var s = f.cross(up)
        if (s.lengthSq() < 1e-6f) {
            s = f.cross(Vec3.RIGHT)
        }
        s = s.normalized()
        val u = s.cross(f).normalized()

        out[0] = s.x;  out[4] = s.y;  out[8]  = s.z;  out[12] = -s.dot(eye)
        out[1] = u.x;  out[5] = u.y;  out[9]  = u.z;  out[13] = -u.dot(eye)
        out[2] = -f.x; out[6] = -f.y; out[10] = -f.z; out[14] = f.dot(eye)
        out[3] = 0f;   out[7] = 0f;   out[11] = 0f;   out[15] = 1f
        return out
    }

    fun composeTRS(
        translation: Vec3,
        rotation: Quat,
        scale: Vec3,
        out: FloatArray = FloatArray(16)
    ): FloatArray {
        rotation.toMatrix4(out)
        out[0] *= scale.x; out[1] *= scale.x; out[2] *= scale.x
        out[4] *= scale.y; out[5] *= scale.y; out[6] *= scale.y
        out[8] *= scale.z; out[9] *= scale.z; out[10] *= scale.z
        out[12] = translation.x
        out[13] = translation.y
        out[14] = translation.z
        out[15] = 1f
        return out
    }

    fun multiply(a: FloatArray, b: FloatArray, out: FloatArray = FloatArray(16)): FloatArray {
        for (col in 0 until 4) {
            val c4 = col * 4
            val b0 = b[c4]
            val b1 = b[c4 + 1]
            val b2 = b[c4 + 2]
            val b3 = b[c4 + 3]
            out[c4]     = a[0] * b0 + a[4] * b1 + a[8]  * b2 + a[12] * b3
            out[c4 + 1] = a[1] * b0 + a[5] * b1 + a[9]  * b2 + a[13] * b3
            out[c4 + 2] = a[2] * b0 + a[6] * b1 + a[10] * b2 + a[14] * b3
            out[c4 + 3] = a[3] * b0 + a[7] * b1 + a[11] * b2 + a[15] * b3
        }
        return out
    }

    fun projectRelative(
        relativeWorldPos: Vec3,
        viewRotationOnly: FloatArray,
        projMatrix: FloatArray,
        viewportW: Float,
        viewportH: Float
    ): ScreenProjection {
        val x = relativeWorldPos.x
        val y = relativeWorldPos.y
        val z = relativeWorldPos.z

        // View transform (camera at origin in relative space)
        val vx = viewRotationOnly[0] * x + viewRotationOnly[4] * y + viewRotationOnly[8] * z + viewRotationOnly[12]
        val vy = viewRotationOnly[1] * x + viewRotationOnly[5] * y + viewRotationOnly[9] * z + viewRotationOnly[13]
        val vz = viewRotationOnly[2] * x + viewRotationOnly[6] * y + viewRotationOnly[10] * z + viewRotationOnly[14]
        val vw = viewRotationOnly[3] * x + viewRotationOnly[7] * y + viewRotationOnly[11] * z + viewRotationOnly[15]

        val cx = projMatrix[0] * vx + projMatrix[4] * vy + projMatrix[8] * vz + projMatrix[12] * vw
        val cy = projMatrix[1] * vx + projMatrix[5] * vy + projMatrix[9] * vz + projMatrix[13] * vw
        val cw = projMatrix[3] * vx + projMatrix[7] * vy + projMatrix[11] * vz + projMatrix[15] * vw

        val inFront = cw > 0.05f
        val safeW = if (abs(cw) < 0.001f) 0.001f else abs(cw)
        var ndcX = cx / safeW
        var ndcY = cy / safeW
        if (!inFront) {
            ndcX = -ndcX
            ndcY = -ndcY
        }

        val sx = (ndcX * 0.5f + 0.5f) * viewportW
        val sy = (1f - (ndcY * 0.5f + 0.5f)) * viewportH
        val onScreen = inFront && sx in 0f..viewportW && sy in 0f..viewportH

        return ScreenProjection(sx, sy, inFront, onScreen)
    }
}

object Noise3D {
    fun hash(ix: Int, iy: Int, iz: Int, seed: Int): Float {
        var n = ix * 374761393 + iy * 668265263 + iz * 2147483647 + seed * 1274126177
        n = (n xor (n shr 13)) * 1274126177
        n = n xor (n shr 16)
        return ((n and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat())
    }

    fun smoothValueNoise(x: Float, y: Float, z: Float, seed: Int): Float {
        val ix = kotlin.math.floor(x).toInt()
        val iy = kotlin.math.floor(y).toInt()
        val iz = kotlin.math.floor(z).toInt()
        val fx = x - ix
        val fy = y - iy
        val fz = z - iz
        val ux = fx * fx * (3f - 2f * fx)
        val uy = fy * fy * (3f - 2f * fy)
        val uz = fz * fz * (3f - 2f * fz)

        val c000 = hash(ix, iy, iz, seed)
        val c100 = hash(ix + 1, iy, iz, seed)
        val c010 = hash(ix, iy + 1, iz, seed)
        val c110 = hash(ix + 1, iy + 1, iz, seed)
        val c001 = hash(ix, iy, iz + 1, seed)
        val c101 = hash(ix + 1, iy, iz + 1, seed)
        val c011 = hash(ix, iy + 1, iz + 1, seed)
        val c111 = hash(ix + 1, iy + 1, iz + 1, seed)

        val x00 = c000 + (c100 - c000) * ux
        val x10 = c010 + (c110 - c010) * ux
        val x01 = c001 + (c101 - c001) * ux
        val x11 = c011 + (c111 - c011) * ux
        val y0 = x00 + (x10 - x00) * uy
        val y1 = x01 + (x11 - x01) * uy
        return y0 + (y1 - y0) * uz
    }

    fun fbm(x: Float, y: Float, z: Float, seed: Int, octaves: Int = 3): Float {
        var total = 0f
        var amp = 0.5f
        var freq = 1f
        var norm = 0f
        for (i in 0 until octaves) {
            total += smoothValueNoise(x * freq, y * freq, z * freq, seed + i * 31) * amp
            norm += amp
            amp *= 0.5f
            freq *= 2.05f
        }
        return if (norm > 0f) total / norm else 0f
    }
}
