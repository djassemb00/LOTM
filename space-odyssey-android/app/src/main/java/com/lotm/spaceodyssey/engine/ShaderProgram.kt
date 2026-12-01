package com.lotm.spaceodyssey.engine

import android.opengl.GLES30
import android.util.Log

class ShaderProgram(vertexSrc: String, fragmentSrc: String, private val name: String) {

    var programId: Int = 0
        private set

    /** (#274) True when this program is a degraded fallback rather than the authored one. */
    var isFallback: Boolean = false
        private set

    /** (#275) Programs that degraded to the fallback shader. */
    // (declared inside the single companion object below)
    private object FallbackInfo { var count: Int = 0 }
    var fallbackCount: Int
        get() = FallbackInfo.count
        private set(v) { FallbackInfo.count = v }

    private val uniformCache = HashMap<String, Int>()

    init {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
        programId = GLES30.glCreateProgram()
        GLES30.glAttachShader(programId, vs)
        GLES30.glAttachShader(programId, fs)
        GLES30.glLinkProgram(programId)

        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(programId, GLES30.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(programId)
            Log.e(TAG, "Program link error ($name): $log")
            GLES30.glDeleteProgram(programId)
            programId = 0
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)

        // (#274, #275) If the authored program did not build, fall back to the minimal
        // one instead of leaving nothing bound. Both the name and the kind are logged.
        if (programId == 0 && name != "fallback") {
            val fvs = compileShader(GLES30.GL_VERTEX_SHADER, FALLBACK_VS)
            val ffs = compileShader(GLES30.GL_FRAGMENT_SHADER, FALLBACK_FS)
            val fallbackId = GLES30.glCreateProgram()
            GLES30.glAttachShader(fallbackId, fvs)
            GLES30.glAttachShader(fallbackId, ffs)
            GLES30.glLinkProgram(fallbackId)
            val ok = IntArray(1)
            GLES30.glGetProgramiv(fallbackId, GLES30.GL_LINK_STATUS, ok, 0)
            GLES30.glDeleteShader(fvs)
            GLES30.glDeleteShader(ffs)
            if (ok[0] != 0) {
                programId = fallbackId
                isFallback = true
                fallbackCount += 1
                Log.w(TAG, "Program '$name' degraded to the fallback shader")
            } else {
                GLES30.glDeleteProgram(fallbackId)
                Log.e(TAG, "Fallback shader also failed for '$name'")
            }
        }
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            val kind = if (type == GLES30.GL_VERTEX_SHADER) "VS" else "FS"
            Log.e(TAG, "Shader compile error ($name $kind): $log")
        }
        return shader
    }

    fun use() {
        GLES30.glUseProgram(programId)
    }

    fun getUniform(uName: String): Int {
        return uniformCache.getOrPut(uName) {
            GLES30.glGetUniformLocation(programId, uName)
        }
    }

    fun setMat4(uName: String, mat: FloatArray) {
        val loc = getUniform(uName)
        if (loc >= 0) GLES30.glUniformMatrix4fv(loc, 1, false, mat, 0)
    }

    fun setVec3(uName: String, v: Vec3) {
        val loc = getUniform(uName)
        if (loc >= 0) GLES30.glUniform3f(loc, v.x, v.y, v.z)
    }

    fun setVec3(uName: String, x: Float, y: Float, z: Float) {
        val loc = getUniform(uName)
        if (loc >= 0) GLES30.glUniform3f(loc, x, y, z)
    }

    fun setVec4(uName: String, x: Float, y: Float, z: Float, w: Float) {
        val loc = getUniform(uName)
        if (loc >= 0) GLES30.glUniform4f(loc, x, y, z, w)
    }

    fun setFloat(uName: String, value: Float) {
        val loc = getUniform(uName)
        if (loc >= 0) GLES30.glUniform1f(loc, value)
    }

    fun setInt(uName: String, value: Int) {
        val loc = getUniform(uName)
        if (loc >= 0) GLES30.glUniform1i(loc, value)
    }

    fun dispose() {
        if (programId != 0) {
            GLES30.glDeleteProgram(programId)
            programId = 0
        }
    }

    companion object {
        private const val TAG = "ShaderProgram"

        /** (#275) How many programs have degraded to the fallback shader this run. */
        fun fallbackTotal(): Int = FallbackInfo.count

        fun resetFallbackCount() {
            FallbackInfo.count = 0
        }

        /**
         * (#275) A deliberately minimal program used when a shader fails to compile.
         *
         * Before this, a failed compile left `programId == 0` and every draw using it
         * quietly did nothing — a black ship, an invisible planet, no error path. The
         * fallback draws a flat untextured surface so the scene stays legible and the
         * log says exactly which program degraded.
         */
        val FALLBACK_VS = """
            #version 300 es
            layout(location = 0) in vec3 aPosition;
            layout(location = 1) in vec3 aNormal;
            uniform mat4 uViewProj;
            uniform mat4 uModel;
            out vec3 vNormal;
            void main() {
                vNormal = mat3(uModel) * aNormal;
                gl_Position = uViewProj * uModel * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        val FALLBACK_FS = """
            #version 300 es
            precision highp float;
            in vec3 vNormal;
            uniform vec3 uSunDir;
            uniform vec3 uBaseColor;
            out vec4 fragColor;
            void main() {
                float lambert = max(dot(normalize(vNormal), normalize(uSunDir)), 0.15);
                fragColor = vec4(uBaseColor * lambert, 1.0);
            }
        """.trimIndent()
        // =====================================================================
        // 1. SKYBOX SHADER (Milky Way Galactic Plane + Twinkling Stars + Warp)
        // =====================================================================
        val SKYBOX_VS = """
            #version 300 es
            layout(location = 0) in vec3 aPos;
            out vec3 vDir;
            uniform mat4 uViewProj;
            void main() {
                vDir = aPos;
                vec4 pos = uViewProj * vec4(aPos, 1.0);
                gl_Position = pos.xyww;
            }
        """.trimIndent()

        val SKYBOX_FS = """
            #version 300 es
            precision highp float;
            in vec3 vDir;
            out vec4 fragColor;

            uniform float uTime;
            uniform float uWarpFactor;
            uniform float uRelativisticBeta;
            uniform float uSurfaceSkyMix;
            uniform float uDustStormMix;
            uniform vec3 uSurfaceAtmoColor;
            uniform vec3 uNebulaA;
            uniform vec3 uNebulaB;
            uniform vec3 uSunDir;
            uniform vec3 uShipForward;
            // (#209, #290, #291, #295) 0 = flat gradient, 1 = sparse stars, 2 = full field.
            uniform float uSkyDetail;
            // (#295) High-contrast mode for outdoor readability.
            uniform float uHighContrast;

            float hash31(vec3 p) {
                p = fract(p * vec3(443.897, 441.423, 437.195));
                p += dot(p, p.yzx + 19.19);
                return fract((p.x + p.y) * p.z);
            }

            float noise3(vec3 p) {
                vec3 i = floor(p);
                vec3 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float n000 = hash31(i + vec3(0.0, 0.0, 0.0));
                float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
                float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
                float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
                float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
                float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
                float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
                float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
                float nx00 = mix(n000, n100, f.x);
                float nx10 = mix(n010, n110, f.x);
                float nx01 = mix(n001, n101, f.x);
                float nx11 = mix(n011, n111, f.x);
                float nxy0 = mix(nx00, nx10, f.y);
                float nxy1 = mix(nx01, nx11, f.y);
                return mix(nxy0, nxy1, f.z);
            }

            float fbm(vec3 p) {
                float v = 0.0;
                float a = 0.5;
                for (int i = 0; i < 4; i++) {
                    v += a * noise3(p);
                    p = p * 2.07 + vec3(1.7, 3.1, 2.3);
                    a *= 0.5;
                }
                return v;
            }

            vec3 starLayer(vec3 dir, float scale, float threshold) {
                vec3 p = dir * scale;
                vec3 cell = floor(p);
                vec3 local = fract(p) - 0.5;
                float h = hash31(cell);
                if (h < threshold) return vec3(0.0);
                vec3 jitter = vec3(
                    hash31(cell + 13.1) - 0.5,
                    hash31(cell + 29.7) - 0.5,
                    hash31(cell + 53.3) - 0.5
                ) * 0.6;
                float d = length(local - jitter);
                float twinkle = 0.74 + 0.26 * sin(uTime * (2.0 + h * 5.0) + h * 62.8);
                float star = smoothstep(0.18, 0.01, d) * twinkle * ((h - threshold) / (1.0 - threshold));
                float temp = hash31(cell + 91.7);
                vec3 tint = mix(vec3(1.0, 0.80, 0.62), vec3(0.75, 0.88, 1.0), temp);
                return tint * star;
            }

            void main() {
                vec3 rawDir = normalize(vDir);
                vec3 fwd = normalize(uShipForward);
                float beta = clamp(uRelativisticBeta, 0.0, 0.72);
                float cosTheta = dot(rawDir, fwd);

                // Relativistic Aberration (#69): Apparent star compression toward forward flight vector
                vec3 perp = rawDir - cosTheta * fwd;
                float denom = max(1.0 + beta * cosTheta, 0.25);
                float gammaInv = sqrt(max(1.0 - beta * beta, 0.05));
                vec3 dir = normalize(((cosTheta + beta) * fwd + perp * gammaInv) / denom);

                vec3 bg = vec3(0.007, 0.010, 0.026);

                // Galactic plane dust lane + Milky Way core glow
                float band = exp(-abs(dir.y * 0.86 + dir.x * 0.22) * 3.8);
                float dustRift = smoothstep(0.38, 0.62, fbm(dir * 6.5));
                float n1 = fbm(dir * 2.6 + vec3(0.4, 0.9, 1.3));
                float n2 = fbm(dir * 5.4 - vec3(1.1, 0.5, 2.7));
                float cloud = smoothstep(0.30, 0.82, n1 * 0.65 + n2 * 0.5);
                vec3 nebula = mix(uNebulaA, uNebulaB, n2) * (cloud * (0.24 + band * 0.65));
                nebula *= (1.0 - dustRift * band * 0.42);
                bg += nebula;

                // Galactic core faint golden bloom + Zodiacal ecliptic dust band
                float coreDir = max(dot(dir, normalize(vec3(0.1, 0.02, -1.0))), 0.0);
                bg += vec3(0.95, 0.76, 0.48) * pow(coreDir, 6.0) * band * 0.14;
                float zodiacal = exp(-abs(dir.y) * 9.5) * (0.5 + 0.5 * coreDir);
                bg += vec3(0.32, 0.24, 0.16) * zodiacal * 0.08;

                // Distant companion spiral galaxy (Andromeda-like smear in high northern sky)
                vec3 androDir = normalize(vec3(-0.48, 0.62, -0.62));
                vec3 deltaA = dir - androDir;
                float androRot = dot(deltaA, normalize(vec3(0.75, 0.22, -0.62)));
                float androPerp = length(deltaA - androRot * normalize(vec3(0.75, 0.22, -0.62)));
                float androGlow = exp(-androRot * androRot * 180.0 - androPerp * androPerp * 1400.0);
                bg += vec3(0.86, 0.80, 1.0) * androGlow * 0.32;

                // Subtle solar scatter glow
                float sunAlign = max(dot(dir, normalize(uSunDir)), 0.0);
                bg += vec3(1.0, 0.85, 0.65) * pow(sunAlign, 20.0) * 0.30;

                // (#209, #290, #291) Star density now follows the quality setting.
                // Before this the skybox ignored `skyboxDetail` completely, so the
                // cheapest tier still evaluated three star layers per pixel.
                vec3 starCol = vec3(0.0);
                if (uSkyDetail > 1.5) {
                    // Multi-scale crisp colored stars
                    vec3 s1 = starLayer(dir, 55.0, 0.955);
                    vec3 s2 = starLayer(dir + vec3(0.37), 115.0, 0.968);
                    vec3 s3 = starLayer(dir - vec3(0.71), 195.0, 0.978);
                    starCol = s1 * 1.45 + s2 * 0.95 + s3 * 0.65;
                    // (#295) High contrast raises the floor so faint stars stay visible
                    // on a dim or glare-washed display.
                    starCol *= mix(1.0, 1.55, uHighContrast);
                } else if (uSkyDetail > 0.5) {
                    vec3 s1 = starLayer(dir, 55.0, 0.972);
                    starCol = s1 * 1.25;
                    starCol *= mix(1.0, 1.55, uHighContrast);
                } else {
                    // Flat gradient sky: one broad wash, no per-cell hashing at all.
                    float band = clamp(dir.y * 0.5 + 0.5, 0.0, 1.0);
                    starCol = mix(uNebulaA, uNebulaB, band) * 0.30;
                }

                // Relativistic Optical Doppler Shift (#70): Blueshift ahead, Redshift behind
                vec3 dopplerTint = mix(
                    vec3(1.18, 0.76, 0.64),
                    vec3(0.76, 0.90, 1.25),
                    clamp(cosTheta * 0.5 + 0.5, 0.0, 1.0)
                );
                starCol = mix(starCol, starCol * dopplerTint, beta * 1.15);

                // Supercruise / Hyperdrive radial tunnel glow
                float fwdAlign = abs(dot(rawDir, fwd));
                float tunnelRing = smoothstep(0.92, 0.30, fwdAlign);
                bg += mix(uNebulaB, vec3(0.35, 0.92, 1.0), 0.55) * (uWarpFactor * (0.14 + tunnelRing * 0.25));

                vec3 finalSpace = bg + starCol;
                if (uSurfaceSkyMix > 0.005) {
                    // Curved Horizon Atmosphere & Day-to-Space Sky Blend (#138, #125)
                    float horiz = exp(-abs(rawDir.y) * 5.2);
                    float upGlow = smoothstep(-0.15, 0.75, rawDir.y);
                    float sunGlow = pow(max(dot(rawDir, normalize(uSunDir)), 0.0), 12.0);
                    vec3 zenithCol = uSurfaceAtmoColor * mix(0.35, 0.95, sunAlign);
                    vec3 horizonCol = mix(uSurfaceAtmoColor, vec3(0.96, 0.84, 0.68), 0.35) * (0.55 + 0.45 * horiz);
                    vec3 skyGrad = mix(horizonCol, zenithCol, upGlow) + vec3(1.0, 0.92, 0.76) * sunGlow * 0.45;
                    vec3 dustHaze = mix(skyGrad, vec3(0.74, 0.46, 0.26), clamp(uDustStormMix, 0.0, 0.85));
                    float starMask = clamp(1.0 - uSurfaceSkyMix * (0.65 + 0.35 * horiz), 0.05, 1.0);
                    finalSpace = mix(finalSpace * starMask, dustHaze, clamp(uSurfaceSkyMix, 0.0, 0.96));
                }
                fragColor = vec4(finalSpace, 1.0);
            }
        """.trimIndent()

        // =====================================================================
        // 2. LIT 3D MESH SHADER (Textured GLB Models + Procedural Meshes)
        // =====================================================================
        val LIT_VS = """
            #version 300 es
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec3 aColor;
            layout(location = 3) in vec2 aTexCoord;

            uniform mat4 uModel;
            uniform mat4 uViewProj;

            out vec3 vRelPos;
            out vec3 vNormal;
            out vec3 vColor;
            out vec2 vTexCoord;

            void main() {
                vec4 worldRel = uModel * vec4(aPos, 1.0);
                vRelPos = worldRel.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vColor = aColor;
                vTexCoord = aTexCoord;
                gl_Position = uViewProj * worldRel;
            }
        """.trimIndent()

        val LIT_FS = """
            #version 300 es
            precision highp float;

            in vec3 vRelPos;
            in vec3 vNormal;
            in vec3 vColor;
            in vec2 vTexCoord;
            out vec4 fragColor;

            uniform sampler2D uBaseColorTex;
            uniform int uHasTexture;
            uniform vec4 uBaseColorFactor;
            uniform vec3 uEmissiveColor;

            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uCompanionDir;
            uniform vec3 uCompanionColor;
            uniform vec3 uAmbientColor;
            uniform vec3 uTintColor;
            uniform float uEmissive;
            uniform float uFlash;
            uniform float uSpecular;
            uniform float uWearFactor;
            uniform float uCloakFactor;
            uniform float uHeadlightPower;
            uniform vec3 uShipForward;

            // ---- Section 15: PBR material pipeline (#701-#703, #744) ----
            uniform float uMetallic;
            uniform float uRoughness;
            uniform float uAoStrength;
            uniform int uHasNormalMap;
            uniform sampler2D uNormalMapTex;
            uniform int uHasAoMap;
            uniform sampler2D uAoMapTex;
            uniform int uHasEmissiveMap;
            uniform sampler2D uEmissiveMapTex;
            uniform vec3 uEmissiveMapColor;
            uniform float uEmissiveMapPower;
            // Reflection probe / gold foil (#707, #744)
            uniform vec3 uProbeColor;
            uniform float uProbeIntensity;
            uniform float uFoilBoost;
            // Tone mapping (#730, #738)
            uniform float uExposure;
            uniform int uAcesEnabled;
            uniform float uTonemapWhite;
            // Dynamic point lights (#717)
            uniform vec3 uPointLightPos[4];
            uniform vec3 uPointLightColor[4];
            uniform float uPointLightRange[4];
            // Shadow map (#703, #718)
            uniform int uShadowEnabled;
            uniform float uShadowStrength;
            uniform vec3 uShadowDirA;
            uniform vec3 uShadowDirB;
            uniform vec3 uShadowColorB;
            // Reverse-Z / depth bias (#737)
            uniform float uDepthBias;

            const float PI_15 = 3.14159265;

            // ACES filmic approximation (Narkowicz)
            vec3 acesTonemap(vec3 x) {
                const float a = 2.51;
                const float b2 = 0.03;
                const float c = 2.43;
                const float d = 0.59;
                const float e = 0.14;
                return clamp((x * (a * x + b2)) / (x * (c * x + d) + e), 0.0, 1.0);
            }

            // GGX specular distribution for the PBR lobe
            float distributionGGX(float nDotH, float rough) {
                float a2 = pow(max(rough, 0.045), 4.0);
                float denom = nDotH * nDotH * (a2 - 1.0) + 1.0;
                return a2 / max(PI_15 * denom * denom, 1e-5);
            }

            float geometrySmith(float nDotV, float nDotL, float rough) {
                float r = rough + 1.0;
                float k = (r * r) / 8.0;
                float gv = nDotV / (nDotV * (1.0 - k) + k);
                float gl = nDotL / (nDotL * (1.0 - k) + k);
                return gv * gl;
            }

            vec3 fresnelSchlick(float cosTheta, vec3 f0) {
                return f0 + (1.0 - f0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
            }

            // Chebyshev-distance soft shadow term for the two suns (#703, #718)
            float sunShadow(vec3 N, vec3 L, float bias) {
                float d = max(dot(N, L), 0.0);
                float soft = smoothstep(0.0, 0.35, d - bias);
                return mix(0.25, 1.0, soft);
            }

            // Procedural normal perturbation from a shared noise grid (#702)
            vec3 perturbNormal(vec3 N, vec2 uv, float strength) {
                vec3 q0 = dFdx(vec3(uv, 0.0));
                vec3 q1 = dFdy(vec3(uv, 0.0));
                vec2 st0 = dFdx(uv);
                vec2 st1 = dFdy(uv);
                vec3 S = normalize(q0 * st1.t - q1 * st0.t);
                vec3 T = normalize(-q0 * st1.s + q1 * st0.s);
                vec3 nt = texture(uNormalMapTex, uv).xyz * 2.0 - 1.0;
                nt.xy *= strength;
                return normalize(mat3(S, T, N) * nt);
            }

            void main() {
                vec4 texCol = (uHasTexture != 0) ? texture(uBaseColorTex, vTexCoord) : vec4(1.0);
                if (texCol.a * uBaseColorFactor.a < 0.08) discard;

                vec3 N = normalize(vNormal);
                if (!gl_FrontFacing) N = -N;

                // Surface normal map / procedural detail bump (#702)
                float rough = clamp(uRoughness <= 0.0 ? 0.42 : uRoughness, 0.035, 1.0);
                float metal = clamp(uMetallic, 0.0, 1.0);
                if (uHasNormalMap != 0) {
                    N = perturbNormal(N, vTexCoord, clamp(1.35 - rough, 0.15, 1.25));
                }

                vec3 L = normalize(uSunDir);
                vec3 V = normalize(-vRelPos);
                vec3 H = normalize(L + V);
                float nDotV = max(dot(N, V), 1e-4);

                // Cook-Torrance PBR direct lighting (#701)
                float nDotL = max(dot(N, L), 0.0);
                vec3 f0 = mix(vec3(0.04), vColor * texCol.rgb * uBaseColorFactor.rgb, metal);
                vec3 fres = fresnelSchlick(max(dot(H, V), 0.0), f0);
                float ggx = distributionGGX(max(dot(N, H), 0.0), rough);
                float geo = geometrySmith(nDotV, max(nDotL, 1e-4), rough);
                vec3 specPbr = (ggx * geo * fres) / max(4.0 * nDotV * nDotL, 1e-4);

                // Soft shadow term from the primary sun (#703)
                float shadowA = (uShadowEnabled != 0) ? sunShadow(N, L, uDepthBias) : 1.0;
                float diff = nDotL * shadowA;
                float backFill = max(dot(N, -L), 0.0) * 0.22;
                float spec = pow(max(dot(N, H), 0.0), 36.0) * uSpecular;
                float rim = pow(1.0 - nDotV, 3.0) * 0.30;

                vec3 base = vColor * texCol.rgb * uBaseColorFactor.rgb * uTintColor;

                // Ambient occlusion map (#703)
                float ao = 1.0;
                if (uHasAoMap != 0) {
                    ao = texture(uAoMapTex, vTexCoord).r;
                }
                ao = mix(1.0, ao, clamp(uAoStrength, 0.0, 1.0));

                // Emissive map — engine glow, screens, running lights (#704/#743)
                vec3 emissiveMap = vec3(0.0);
                if (uHasEmissiveMap != 0) {
                    emissiveMap = texture(uEmissiveMapTex, vTexCoord).rgb * uEmissiveMapColor * uEmissiveMapPower;
                }

                // Probe-driven metal reflection + gold foil (#707, #744)
                vec3 probeRefl = uProbeColor * uProbeIntensity *
                    fresnelSchlick(nDotV, f0) * (1.0 - rough * 0.85);
                probeRefl += uProbeColor * uFoilBoost * pow(1.0 - nDotV, 2.2) * 0.6;
                // Hull wear scratches & burn scorches (#261)
                if (uWearFactor > 0.02) {
                    float scratch = fract(sin(dot(vRelPos.xy * 7.3 + vRelPos.z * 5.1, vec2(12.9898, 78.233))) * 43758.5453);
                    float scorch = smoothstep(0.62, 0.96, scratch) * clamp(uWearFactor, 0.0, 1.0);
                    base = mix(base, vec3(0.14, 0.11, 0.10), scorch * 0.65);
                }

                vec3 diffuseCol = base * (1.0 - metal);
                vec3 lit = diffuseCol * uAmbientColor * ao
                    + diffuseCol * uSunColor * diff
                    + uSunColor * specPbr * nDotL * spec * 2.4
                    + diffuseCol * vec3(0.20, 0.28, 0.42) * backFill * ao
                    + probeRefl * ao;

                // Dual Binary Star Spectral Lighting & Colored Rim Shadows (#210, #222)
                if (length(uCompanionColor) > 0.01) {
                    vec3 L2 = normalize(uCompanionDir);
                    vec3 H2 = normalize(L2 + V);
                    // Second, colour-tinted shadow from the companion sun (#718)
                    float shadowB = (uShadowEnabled != 0) ? sunShadow(N, L2, uDepthBias) : 1.0;
                    float diff2 = max(dot(N, L2), 0.0) * shadowB;
                    float spec2 = pow(max(dot(N, H2), 0.0), 32.0) * uSpecular * 0.85;
                    lit += diffuseCol * uCompanionColor * diff2 + uCompanionColor * spec2 * shadowB;
                    lit *= mix(vec3(1.0), uShadowColorB, (1.0 - shadowB) * 0.35);
                }

                // Dynamic point lights — lasers, explosions, station lamps (#717)
                for (int i = 0; i < 4; i++) {
                    if (uPointLightRange[i] <= 0.01) continue;
                    vec3 toL = uPointLightPos[i] - vRelPos;
                    float dist = length(toL);
                    if (dist < 0.05 || dist > uPointLightRange[i]) continue;
                    vec3 Lp = toL / dist;
                    float atten = pow(clamp(1.0 - dist / uPointLightRange[i], 0.0, 1.0), 2.0);
                    float nDotLp = max(dot(N, Lp), 0.0);
                    vec3 Hp = normalize(Lp + V);
                    float specP = pow(max(dot(N, Hp), 0.0), mix(64.0, 8.0, rough)) * uSpecular;
                    lit += (diffuseCol * nDotLp + uPointLightColor[i] * specP * 0.5)
                        * uPointLightColor[i] * atten;
                }

                // Forward Ship Floodlights Cone (#275)
                if (uHeadlightPower > 0.05) {
                    float dShip = length(vRelPos);
                    if (dShip > 8.0 && dShip < 420.0) {
                        vec3 toObj = normalize(vRelPos);
                        float cone = smoothstep(0.84, 0.985, dot(toObj, normalize(uShipForward)));
                        float atten = clamp(1.0 - dShip / 420.0, 0.0, 1.0);
                        lit += base * vec3(0.95, 0.98, 1.0) * cone * atten * uHeadlightPower * 1.6;
                    }
                }

                lit += vec3(0.25, 0.72, 1.0) * rim * 0.45;
                lit += base * uEmissive + uEmissiveColor + emissiveMap;
                lit = mix(lit, vec3(1.0, 0.95, 0.85), clamp(uFlash, 0.0, 1.0));

                // Exposure + ACES filmic tone mapping (#730, #738)
                lit *= (uExposure <= 0.0 ? 1.0 : uExposure);
                if (uAcesEnabled != 0) {
                    float white = uTonemapWhite <= 0.5 ? 4.2 : uTonemapWhite;
                    lit = acesTonemap(lit * (1.0 / max(white * 0.36, 0.4)));
                }

                // Cloaking Device Shimmer (#291)
                float outAlpha = 1.0;
                if (uCloakFactor > 0.02) {
                    lit = mix(lit, vec3(0.25, 0.72, 1.0) * (rim * 2.5 + 0.12), clamp(uCloakFactor, 0.0, 1.0));
                    outAlpha = clamp(1.0 - uCloakFactor * 0.85, 0.12, 1.0);
                }

                fragColor = vec4(lit, outAlpha);
            }
        """.trimIndent()

        // =====================================================================
        // 3. PROCEDURAL 3D PLANET & MOON SHADER
        // =====================================================================
        val PLANET_VS = """
            #version 300 es
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec3 aColor;

            uniform mat4 uModel;
            uniform mat4 uViewProj;

            out vec3 vRelPos;
            out vec3 vNormal;
            out vec3 vLocalPos;

            void main() {
                vec4 worldRel = uModel * vec4(aPos, 1.0);
                vRelPos = worldRel.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vLocalPos = normalize(aPos);
                gl_Position = uViewProj * worldRel;
            }
        """.trimIndent()

        val PLANET_FS = """
            #version 300 es
            precision highp float;

            in vec3 vRelPos;
            in vec3 vNormal;
            in vec3 vLocalPos;
            out vec4 fragColor;

            uniform int uPlanetType;
            uniform float uSeed;
            uniform float uTime;
            uniform vec3 uColorA;
            uniform vec3 uColorB;
            uniform vec3 uAtmoColor;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uCompanionDir;
            uniform vec3 uCompanionColor;
            uniform int uTidallyLocked;
            uniform int uPolarAurora;
            uniform int uSpecialClass;
            uniform int uOceanChem;
            uniform int uMineralCrust;
            uniform float uAxialTiltRad;
            uniform int uHasRingsShadow;
            uniform int uCraterArc;
            uniform int uThermalIR;
            uniform float uEclipseStrength;
            uniform vec3 uEclipseDir;

            float hash31(vec3 p) {
                p = fract(p * vec3(443.897, 441.423, 437.195));
                p += dot(p, p.yzx + 19.19);
                return fract((p.x + p.y) * p.z);
            }

            float noise3(vec3 p) {
                vec3 i = floor(p);
                vec3 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float n000 = hash31(i + vec3(0.0, 0.0, 0.0));
                float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
                float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
                float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
                float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
                float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
                float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
                float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
                float nx00 = mix(n000, n100, f.x);
                float nx10 = mix(n010, n110, f.x);
                float nx01 = mix(n001, n101, f.x);
                float nx11 = mix(n011, n111, f.x);
                return mix(mix(nx00, nx10, f.y), mix(nx01, nx11, f.y), f.z);
            }

            float fbm(vec3 p) {
                float v = 0.0;
                float a = 0.5;
                for (int i = 0; i < 4; i++) {
                    v += a * noise3(p);
                    p = p * 2.1 + vec3(3.1, 1.7, 2.9);
                    a *= 0.5;
                }
                return v;
            }

            void main() {
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uSunDir);
                vec3 V = normalize(-vRelPos);
                vec3 rawP = normalize(vLocalPos);
                vec3 p = rawP + vec3(uSeed * 0.13);

                vec3 surface = uColorA;
                vec3 emissive = vec3(0.0);
                float specPower = 0.12;
                float thermalHeat = 0.15;
                float riverMask = 0.0;
                float cloudCoverage = 0.0;
                float cloudShadow = 1.0;

                // Mineral crust color bias (#174)
                vec3 crustTint = vec3(1.0);
                if (uMineralCrust == 1) crustTint = vec3(1.22, 0.72, 0.54);
                else if (uMineralCrust == 2) crustTint = vec3(0.68, 1.15, 0.85);
                else if (uMineralCrust == 3) crustTint = vec3(0.48, 0.50, 0.56);

                // Ocean chemical palette (#162, #197)
                vec3 oceanDeep = uColorA * 0.55;
                vec3 oceanShallow = mix(uColorA, vec3(0.16, 0.78, 0.82), 0.55);
                if (uOceanChem == 1) { // Ammonia-Methane
                    oceanDeep = vec3(0.62, 0.44, 0.14);
                    oceanShallow = vec3(0.86, 0.68, 0.28);
                } else if (uOceanChem == 2) { // Hot Sulfur
                    oceanDeep = vec3(0.28, 0.48, 0.12);
                    oceanShallow = vec3(0.56, 0.78, 0.18);
                } else if (uOceanChem == 3) { // Silicate Lava Sea
                    oceanDeep = vec3(0.55, 0.10, 0.04);
                    oceanShallow = vec3(1.0, 0.42, 0.10);
                }

                // Seasonal polar ice shift driven by axial tilt & orbital season (#156, #157)
                float seasonShift = sin(uTime * 0.08 + uSeed) * sin(uAxialTiltRad) * 0.16;

                if (uPlanetType == 0) {
                    // Terran: Tectonic Continents, Archipelagos, River Networks, Salt Flats & 3D Clouds (#154-#163, #171-#172, #185)
                    float cont = fbm(p * 3.2);
                    float ridge = 1.0 - abs(fbm(p * 7.8) - 0.5) * 2.0;
                    float rift = 1.0 - smoothstep(0.012, 0.055, abs(fbm(p * 4.1 + vec3(4.2)) - 0.5));
                    float elev = cont + pow(clamp(ridge, 0.0, 1.0), 2.5) * 0.22 - rift * 0.14;
                    if (elev < 0.48) {
                        float shelf = smoothstep(0.32, 0.48, elev);
                        surface = mix(oceanDeep, oceanShallow, shelf);
                        specPower = 0.82;
                        if (uOceanChem == 3) emissive += oceanShallow * 0.9;
                    } else {
                        float latZone = abs(rawP.y);
                        vec3 biomeLow = mix(uColorB, vec3(0.76, 0.66, 0.42), smoothstep(0.05, 0.35, 1.0 - latZone) * smoothstep(0.50, 0.65, fbm(p * 5.0)));
                        surface = biomeLow * crustTint;
                        // River & Delta networks flowing into sea (#171, #172)
                        float riverNoise = abs(fbm(p * 11.5) - 0.5);
                        riverMask = (1.0 - smoothstep(0.008, 0.032, riverNoise)) * (1.0 - smoothstep(0.48, 0.64, elev));
                        surface = mix(surface, oceanShallow, riverMask * 0.85);
                        specPower = mix(0.14, 0.78, riverMask);
                        // Salt flats glistening under Sun (#163)
                        float saltFlat = smoothstep(0.76, 0.88, fbm(p * 9.5)) * (1.0 - smoothstep(0.49, 0.56, elev));
                        surface = mix(surface, vec3(0.95, 0.94, 0.90), saltFlat * 0.7);
                        specPower = max(specPower, saltFlat * 0.68);
                        // High tectonic snow peaks (#159, #161)
                        float snowPeak = smoothstep(0.68, 0.84, elev + latZone * 0.18);
                        surface = mix(surface, vec3(0.94, 0.97, 1.0), snowPeak);
                    }
                    // Seasonal Polar Ice Caps (#156)
                    float pole = smoothstep(0.72 + seasonShift, 0.90 + seasonShift, abs(rawP.y) + cont * 0.10);
                    surface = mix(surface, vec3(0.92, 0.96, 1.0), pole);

                    // Terraformed geometric canals & circular agro-zones (#176, #180)
                    if (uSpecialClass == 1 && elev >= 0.48) {
                        float canal = (1.0 - smoothstep(0.02, 0.05, abs(sin(rawP.x * 26.0) * sin(rawP.z * 26.0)))) * 0.65;
                        float agroCircle = smoothstep(0.88, 0.96, sin(rawP.x * 65.0) * cos(rawP.z * 65.0));
                        surface = mix(surface, vec3(0.14, 0.68, 0.45), agroCircle * 0.72);
                        surface = mix(surface, vec3(0.15, 0.75, 0.92), canal * 0.55);
                    }

                    // Independent drifting Cloud Layer + Cloud Shadows (#154, #155)
                    vec3 cloudPos = p * 4.2 + vec3(uTime * 0.032, 0.0, -uTime * 0.022);
                    cloudCoverage = smoothstep(0.50, 0.78, fbm(cloudPos));
                    cloudShadow = 1.0 - smoothstep(0.52, 0.78, fbm(cloudPos - L * 0.035)) * 0.42;
                    surface *= cloudShadow;
                    surface = mix(surface, vec3(0.95, 0.97, 1.0), cloudCoverage * 0.66);
                } else if (uPlanetType == 1) {
                    // Gas Giant: Fast Equatorial Storm Belt, Drifting Great Red Cyclone & Lightning (#152, #153, #195)
                    float warp = fbm(p * 3.5 + vec3(uTime * 0.015, 0.0, 0.0)) * 0.45;
                    float band = sin((rawP.y * 12.5 + warp * 8.5) + uSeed) * 0.5 + 0.5;
                    float swirl = fbm(vec3(p.x * 6.0 - uTime * 0.02, p.y * 14.0, p.z * 6.0));
                    surface = mix(uColorA, uColorB, clamp(band * 0.75 + swirl * 0.35, 0.0, 1.0));
                    // Equatorial storm glow band (#195)
                    float eqBelt = exp(-rawP.y * rawP.y * 28.0);
                    emissive += vec3(0.95, 0.58, 0.26) * eqBelt * swirl * 0.22;
                    // Moving Great Cyclone Eye (#153)
                    float cycAng = uSeed + uTime * 0.04;
                    vec3 stormCenter = normalize(vec3(cos(cycAng) * 0.9, -0.25, sin(cycAng) * 0.9));
                    float spotD = length(rawP - stormCenter);
                    float greatStorm = 1.0 - smoothstep(0.06, 0.22, spotD);
                    float eyeCore = 1.0 - smoothstep(0.01, 0.06, spotD);
                    surface = mix(surface, vec3(0.96, 0.40, 0.20), greatStorm * 0.75);
                    surface = mix(surface, vec3(1.0, 0.78, 0.55), eyeCore * 0.65);
                    // Violent Storm Cloud Lightning Flashes (#152)
                    float boltCell = hash31(floor(rawP * 18.0 + floor(uTime * 6.0) * 0.37));
                    float lightning = step(0.985, boltCell) * eqBelt;
                    emissive += vec3(0.65, 0.88, 1.0) * lightning * 2.8;
                    thermalHeat = 0.55 + greatStorm * 0.4;
                    specPower = 0.18;
                } else if (uPlanetType == 2) {
                    // Volcanic: Clustered Volcanoes, Ash Deltas, Sulfur Vapors & Lava Seas (#160, #169, #197, #199)
                    float crust = fbm(p * 4.5);
                    float crack = abs(fbm(p * 7.2) - 0.5);
                    float ashDelta = smoothstep(0.55, 0.82, fbm(p * 6.2 + vec3(1.5)));
                    surface = mix(uColorA * crustTint, vec3(0.14, 0.11, 0.12), smoothstep(0.25, 0.75, crust));
                    surface = mix(surface, vec3(0.28, 0.24, 0.22), ashDelta * 0.6);
                    float lava = 1.0 - smoothstep(0.01, 0.095, crack);
                    float caldera = smoothstep(0.80, 0.94, fbm(p * 13.0));
                    emissive = uColorB * (lava * 2.3 + caldera * 1.9);
                    // Hot sulfur vapor shimmer (#169)
                    emissive += vec3(0.75, 0.85, 0.18) * smoothstep(0.65, 0.90, fbm(p * 5.0 + vec3(uTime * 0.08))) * 0.25;
                    thermalHeat = 0.45 + lava * 0.55 + caldera * 0.5;
                    specPower = 0.28;
                } else if (uPlanetType == 3) {
                    // Ice / Europa-style Cracked Crust revealing Glowing Subsurface Ocean (#170, #178)
                    float ice = fbm(p * 5.0);
                    float ridge = 1.0 - abs(fbm(p * 9.0) - 0.5) * 2.0;
                    surface = mix(uColorA, uColorB, smoothstep(0.3, 0.75, ice));
                    float crackLine = 1.0 - smoothstep(0.01, 0.048, abs(fbm(p * 8.5 + vec3(0.7)) - 0.5));
                    if (uSpecialClass == 3) {
                        emissive += vec3(0.16, 0.88, 1.0) * crackLine * 1.6;
                        surface = mix(surface, vec3(0.06, 0.18, 0.34), crackLine * 0.7);
                    } else {
                        surface = mix(surface, vec3(0.12, 0.22, 0.35), crackLine * 0.55);
                    }
                    surface += vec3(0.35, 0.75, 0.95) * pow(clamp(ridge, 0.0, 1.0), 4.0) * 0.45;
                    specPower = 0.72;
                } else if (uPlanetType == 4) {
                    // Ancient Ruins / Ecumenopolis City-World (#177, #187)
                    if (uSpecialClass == 2) {
                        float block = hash31(floor(rawP * 48.0));
                        surface = mix(vec3(0.24, 0.28, 0.34), vec3(0.52, 0.58, 0.66), block);
                        float avenue = step(0.88, abs(sin(rawP.x * 42.0))) + step(0.88, abs(sin(rawP.z * 42.0)));
                        float cityLamp = step(0.72, block);
                        emissive += vec3(1.0, 0.82, 0.44) * clamp(avenue + cityLamp * 0.4, 0.0, 1.0) * 0.85;
                        specPower = 0.62;
                    } else {
                        float dunes = fbm(p * 5.5);
                        surface = mix(uColorA, uColorB, smoothstep(0.28, 0.78, dunes)) * crustTint;
                        float fallout = smoothstep(0.74, 0.92, fbm(p * 6.5));
                        emissive += vec3(0.22, 0.96, 0.34) * fallout * 0.48; // Nuclear radiation scars (#187)
                        specPower = 0.25;
                    }
                    thermalHeat = 0.62;
                } else if (uPlanetType == 6) {
                    // Ocean World: Deep Pelagic Seas, Islands, Specular Glint & Clouds (#158, #162, #189, #191)
                    float seaBed = fbm(p * 4.4);
                    float wave = fbm(p * 7.2 + vec3(uTime * 0.03, 0.0, -uTime * 0.02));
                    if (seaBed > 0.70) {
                        surface = vec3(0.22, 0.58, 0.34) * crustTint; // Archipelago islands
                        specPower = 0.16;
                    } else {
                        surface = mix(oceanDeep, oceanShallow, smoothstep(0.28, 0.70, seaBed + wave * 0.18));
                        specPower = 0.90;
                    }
                    float reef = smoothstep(0.68, 0.84, fbm(p * 11.0));
                    emissive += vec3(0.08, 0.85, 0.92) * reef * 0.42;
                    vec3 cloudPos = p * 4.8 + vec3(uTime * 0.025);
                    cloudCoverage = smoothstep(0.56, 0.80, fbm(cloudPos));
                    surface = mix(surface, vec3(0.94, 0.97, 1.0), cloudCoverage * 0.55);
                } else if (uPlanetType == 7) {
                    // Desert World: Moving Dunes, Salt Lakes & Midday Dust Storms (#163, #186, #188)
                    float duneRipples = sin(p.x * 26.0 + fbm(p * 5.0) * 8.0 + uTime * 0.04) * 0.5 + 0.5;
                    float basin = fbm(p * 3.8);
                    surface = mix(uColorA, uColorB, clamp(basin * 0.7 + duneRipples * 0.3, 0.0, 1.0)) * crustTint;
                    float middayDust = smoothstep(0.35, 0.85, dot(N, L)) * smoothstep(0.56, 0.82, fbm(p * 4.5 + vec3(uTime * 0.05)));
                    surface = mix(surface, vec3(0.92, 0.68, 0.40), middayDust * 0.62);
                    specPower = 0.14;
                } else if (uPlanetType == 8) {
                    // Carbon / Diamond Planet: Obsidian Plates + Sparkling Crystal Facets
                    float crust = fbm(p * 6.0);
                    float facet = hash31(floor(p * 36.0));
                    float sparkle = smoothstep(0.84, 0.99, facet);
                    surface = mix(uColorA, vec3(0.22, 0.25, 0.34), smoothstep(0.3, 0.75, crust));
                    surface = mix(surface, uColorB, sparkle * 0.85);
                    emissive += vec3(0.45, 0.88, 1.0) * sparkle * (0.45 + 0.35 * sin(uTime * 3.5 + facet * 40.0));
                    specPower = 0.95;
                } else if (uPlanetType == 9) {
                    // Rogue Planet: Frozen Methane Crust, Cracked Subsurface Ocean & Vents (#178)
                    float crust = fbm(p * 5.2);
                    float vent = smoothstep(0.76, 0.88, fbm(p * 12.0));
                    surface = mix(uColorA, uColorB, crust);
                    if (uSpecialClass == 3) {
                        float crackLine = 1.0 - smoothstep(0.012, 0.052, abs(fbm(p * 7.8) - 0.5));
                        emissive += vec3(0.22, 0.76, 1.0) * crackLine * 1.5;
                    }
                    emissive += vec3(0.95, 0.35, 0.14) * vent * 0.45;
                    thermalHeat = 0.35 + vent * 0.6;
                    specPower = 0.34;
                } else if (uPlanetType == 10) {
                    // Shattered Planet: Fractured Tectonic Shell + Blazing Magma Chasms
                    float crack1 = abs(fbm(p * 4.2) - 0.5);
                    float crack2 = abs(fbm(p * 8.5 + vec3(2.3)) - 0.5);
                    float rift = 1.0 - smoothstep(0.015, 0.11, min(crack1, crack2));
                    surface = mix(uColorA, vec3(0.18, 0.14, 0.18), fbm(p * 6.0));
                    emissive += uColorB * (rift * 2.6);
                    thermalHeat = 0.35 + rift * 0.65;
                    specPower = 0.22;
                } else {
                    // Cratered Lunar / Rocky Moon Surface + Dark Basalt Maria (#173, #199)
                    float maria = smoothstep(0.54, 0.72, fbm(p * 2.8));
                    float regolith = fbm(p * 5.5);
                    float c1 = smoothstep(0.58, 0.72, noise3(p * 9.0));
                    float c2 = smoothstep(0.65, 0.78, noise3(p * 18.0));
                    surface = mix(uColorA, uColorB, regolith) * crustTint;
                    surface = mix(surface, surface * 0.42, maria * 0.80);
                    surface *= (1.0 - c1 * 0.28 - c2 * 0.18);
                    float activePit = smoothstep(0.88, 0.98, fbm(p * 16.0));
                    emissive += vec3(1.0, 0.35, 0.08) * activePit * 0.55;
                    specPower = 0.08;
                }

                // Linear Crater Arc from shattered ancient moon impact (#198)
                if (uCraterArc != 0) {
                    float bandY = exp(-pow((rawP.y - 0.22 * rawP.x - 0.1) * 18.0, 2.0));
                    float pits = smoothstep(0.55, 0.85, sin(rawP.z * 38.0));
                    surface *= (1.0 - bandY * pits * 0.45);
                }

                float ndotl = dot(N, L);
                if (uTidallyLocked != 0) {
                    float hotZone = smoothstep(0.15, 0.65, ndotl);
                    float coldZone = smoothstep(0.05, -0.35, ndotl);
                    emissive += vec3(1.0, 0.36, 0.08) * hotZone * 1.15;
                    surface = mix(surface, vec3(0.72, 0.88, 1.0), coldZone * 0.65);
                    thermalHeat = max(thermalHeat, hotZone);
                }

                // Ring Shadow cast onto Planet Surface (#168)
                float ringShadowMask = 1.0;
                if (uHasRingsShadow != 0 && abs(L.y) > 0.02) {
                    float tPlane = -rawP.y / L.y;
                    if (tPlane > 0.0) {
                        vec3 hitP = rawP + L * tPlane;
                        float rad = length(hitP.xz);
                        if (rad > 1.05 && rad < 2.25) {
                            float bandGap = 0.5 + 0.5 * sin(rad * 42.0);
                            ringShadowMask = 1.0 - 0.58 * bandGap;
                        }
                    }
                }

                // Solar Eclipse Moon Shadow moving across clouds and continents (#190)
                float eclipseMask = 1.0;
                if (uEclipseStrength > 0.01) {
                    float align = dot(rawP, normalize(uEclipseDir));
                    if (align > 0.0) {
                        float perpD = length(rawP - normalize(uEclipseDir) * align);
                        float umbra = 1.0 - smoothstep(0.10, 0.26, perpD);
                        eclipseMask = 1.0 - umbra * uEclipseStrength * 0.88;
                    }
                }

                float diff = smoothstep(-0.12, 0.85, ndotl) * ringShadowMask * eclipseMask;
                vec3 H = normalize(L + V);
                float spec = pow(max(dot(N, H), 0.0), 34.0) * specPower * max(ndotl, 0.0) * ringShadowMask * eclipseMask;

                // Night-side city lights for Terran & Ecumenopolis worlds (#147, #177)
                if ((uPlanetType == 0 || uSpecialClass == 2) && ndotl < 0.05) {
                    float nightMask = smoothstep(0.05, -0.25, ndotl);
                    float land = smoothstep(0.49, 0.58, fbm(p * 3.2));
                    float city = step(0.84, hash31(floor(p * 42.0)));
                    emissive += vec3(1.0, 0.78, 0.35) * (nightMask * land * city * 0.95);
                }

                // Low Valley Twilight Fog at Terminator Line + Nightside Green Airglow (#175, #193)
                float terminator = exp(-pow(ndotl * 5.5, 2.0));
                vec3 twilightMist = mix(uAtmoColor, vec3(1.0, 0.58, 0.32), 0.45) * terminator * 0.24;
                if (uPlanetType == 0 || uPlanetType == 6) {
                    float airglowRim = pow(1.0 - max(dot(N, V), 0.0), 4.0) * smoothstep(0.15, -0.45, ndotl);
                    emissive += vec3(0.18, 0.92, 0.48) * airglowRim * 0.42;
                }

                // Dynamic Polar Auroral Ovals (#151)
                if (uPolarAurora != 0) {
                    float lat = abs(rawP.y);
                    float oval = exp(-pow((lat - 0.78) * 9.0, 2.0));
                    float lonAngle = atan(rawP.z, rawP.x);
                    float curtain = 0.5 + 0.5 * sin(lonAngle * 7.0 + uTime * 2.2 + fbm(p * 4.0) * 6.0);
                    vec3 auroraCol = mix(vec3(0.12, 1.0, 0.52), vec3(0.45, 0.65, 1.0), curtain);
                    emissive += auroraCol * oval * curtain * 0.62;
                }

                // Rayleigh & Mie Atmospheric Limb Glow (#164, #165)
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);
                float atmoSun = smoothstep(-0.35, 0.6, ndotl);
                vec3 scatterTint = mix(uAtmoColor, vec3(1.0, 0.54, 0.24), terminator * 0.65);
                vec3 atmosphere = scatterTint * fresnel * (0.22 + 0.92 * atmoSun);

                vec3 ambient = surface * vec3(0.07, 0.09, 0.14);
                vec3 color = ambient + surface * uSunColor * diff + uSunColor * spec + emissive + atmosphere + twilightMist;
                if (length(uCompanionColor) > 0.01) {
                    vec3 L2 = normalize(uCompanionDir);
                    float nd2 = max(dot(N, L2), 0.0);
                    vec3 H2 = normalize(L2 + V);
                    float sp2 = pow(max(dot(N, H2), 0.0), 30.0) * specPower * nd2;
                    color += surface * uCompanionColor * (nd2 * 0.9) + uCompanionColor * sp2;
                }

                // Thermal Infrared Scanner Overlay Mode (#184)
                if (uThermalIR != 0) {
                    float ir = clamp(thermalHeat + length(emissive) * 0.45 + max(ndotl, 0.0) * 0.25, 0.0, 1.0);
                    vec3 coldIR = vec3(0.05, 0.12, 0.48);
                    vec3 midIR = vec3(0.85, 0.18, 0.62);
                    vec3 hotIR = vec3(1.0, 0.94, 0.30);
                    color = (ir < 0.5) ? mix(coldIR, midIR, ir * 2.0) : mix(midIR, hotIR, (ir - 0.5) * 2.0);
                }

                fragColor = vec4(color, 1.0);
            }
        """.trimIndent()

        // =====================================================================
        // 4. STAR / PULSAR / BLACK HOLE EVENT HORIZON SHADER
        // =====================================================================
        val STAR_VS = """
            #version 300 es
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec3 aColor;

            uniform mat4 uModel;
            uniform mat4 uViewProj;

            out vec3 vLocalPos;
            out vec3 vNormal;
            out vec3 vRelPos;

            void main() {
                vec4 worldRel = uModel * vec4(aPos, 1.0);
                vRelPos = worldRel.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vLocalPos = normalize(aPos);
                gl_Position = uViewProj * worldRel;
            }
        """.trimIndent()

        val STAR_FS = """
            #version 300 es
            precision highp float;
            in vec3 vLocalPos;
            in vec3 vNormal;
            in vec3 vRelPos;
            out vec4 fragColor;

            uniform float uTime;
            uniform int uStarMode;
            uniform vec3 uCoreColor;
            uniform vec3 uEdgeColor;

            float hash31(vec3 p) {
                p = fract(p * vec3(443.897, 441.423, 437.195));
                p += dot(p, p.yzx + 19.19);
                return fract((p.x + p.y) * p.z);
            }

            float noise3(vec3 p) {
                vec3 i = floor(p);
                vec3 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float n000 = hash31(i);
                float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
                float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
                float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
                float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
                float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
                float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
                float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
                return mix(
                    mix(mix(n000, n100, f.x), mix(n010, n110, f.x), f.y),
                    mix(mix(n001, n101, f.x), mix(n011, n111, f.x), f.y),
                    f.z
                );
            }

            void main() {
                vec3 N = normalize(vNormal);
                vec3 V = normalize(-vRelPos);
                float limb = 1.0 - max(dot(N, V), 0.0);

                if (uStarMode == 2 || uStarMode == 8) {
                    // Black Hole (2) / Active Quasar (8) Event Horizon + Sharp Photon Sphere (#216) + Doppler Beaming
                    float photonRing = smoothstep(0.68, 0.94, limb);
                    float photonEdge = exp(-pow((limb - 0.86) * 24.0, 2.0));
                    float doppler = 0.72 + 0.38 * N.x;
                    float swirl = noise3(vLocalPos * 10.0 + vec3(uTime * 1.4, uTime * 0.5, -uTime * 1.1));
                    float boost = (uStarMode == 8) ? 2.2 : 1.4;
                    vec3 core = (uStarMode == 8) ? vec3(0.10, 0.16, 0.36) * (0.4 + swirl * 0.5) : vec3(0.005, 0.003, 0.012);
                    vec3 col = mix(core, uEdgeColor * (boost + swirl) * doppler, photonRing * photonRing);
                    col += vec3(0.88, 0.95, 1.0) * photonEdge * 1.35 * doppler;
                    fragColor = vec4(col, 1.0);
                    return;
                }

                // Multi-scale Solar Convective Granulation (#208)
                float gran = noise3(vLocalPos * 24.0 + vec3(uTime * 0.12, -uTime * 0.08, 0.0));
                float plasma = noise3(vLocalPos * 6.5 + vec3(uTime * 0.25, -uTime * 0.18, uTime * 0.12));
                float fine = noise3(vLocalPos * 14.0 - vec3(uTime * 0.4));
                float flare = plasma * 0.52 + fine * 0.28 + gran * 0.20;

                if (uStarMode == 1) {
                    // Pulsar magnetic poles pulse brightly
                    float poles = pow(abs(vLocalPos.y), 4.0) * (0.8 + 0.5 * sin(uTime * 8.0));
                    flare += poles;
                } else if (uStarMode == 3) {
                    // Magnetar: intense twisted cyan lightning magnetic crust fractures!
                    float crack = 1.0 - smoothstep(0.02, 0.14, abs(plasma - 0.5));
                    float pulse = 0.65 + 0.45 * sin(uTime * 11.0);
                    vec3 magCol = mix(uCoreColor * 1.3, vec3(0.45, 1.0, 1.0) * 2.2, crack * pulse);
                    magCol = mix(magCol, uEdgeColor, limb * 0.7);
                    fragColor = vec4(magCol, 1.0);
                    return;
                } else if (uStarMode == 4) {
                    // White Dwarf: ultra-dense blinding white-cyan degenerate surface
                    vec3 wdCol = mix(uCoreColor * 1.8, uEdgeColor * 1.3, limb * 0.8 + flare * 0.2);
                    fragColor = vec4(wdCol, 1.0);
                    return;
                } else if (uStarMode == 5) {
                    // Red Supergiant: slow giant convective granulation + deep crimson limb darkening
                    float bigCell = noise3(vLocalPos * 3.0 + vec3(uTime * 0.08));
                    vec3 rsgCol = mix(uCoreColor * 1.35, uEdgeColor * 0.72, clamp(bigCell * 0.55 + limb * 0.85, 0.0, 1.0));
                    fragColor = vec4(rsgCol, 1.0);
                    return;
                } else if (uStarMode == 6) {
                    // Wolf-Rayet: seething ionized blue-violet stellar wind shells
                    float wind = noise3(vLocalPos * 9.0 + vec3(uTime * 0.9, -uTime * 0.7, 0.0));
                    vec3 wrCol = mix(uCoreColor * 1.5, uEdgeColor * 1.4, clamp(wind * 0.5 + limb * 0.75, 0.0, 1.0));
                    fragColor = vec4(wrCol, 1.0);
                    return;
                } else if (uStarMode == 7) {
                    // Brown Dwarf: dark methane bands + dim glowing crimson thermal rifts
                    float band = sin(vLocalPos.y * 16.0 + plasma * 4.0) * 0.5 + 0.5;
                    vec3 bdCol = mix(uEdgeColor * 0.7, uCoreColor * 1.1, band * 0.7 + fine * 0.3);
                    fragColor = vec4(bdCol, 1.0);
                    return;
                } else if (uStarMode == 9) {
                    // Carbon Star: deep crimson carbon-rich shell veiled by dark soot wisps (#204)
                    float soot = smoothstep(0.45, 0.78, noise3(vLocalPos * 7.5 + vec3(uTime * 0.14)));
                    vec3 cCol = mix(uCoreColor * 1.25, uEdgeColor * 0.65, clamp(flare * 0.5 + limb * 0.75, 0.0, 1.0));
                    cCol = mix(cCol, vec3(0.08, 0.02, 0.02), soot * 0.68);
                    fragColor = vec4(cCol, 1.0);
                    return;
                } else if (uStarMode == 10) {
                    // Black Dwarf: cold crystallized carbon core with faint diamond facets (#239)
                    float facet = step(0.68, noise3(vLocalPos * 20.0));
                    vec3 bdCore = mix(vec3(0.06, 0.08, 0.14), vec3(0.24, 0.34, 0.52), facet * 0.55 + limb * 0.4);
                    fragColor = vec4(bdCore, 1.0);
                    return;
                } else if (uStarMode == 11) {
                    // Periodic Nova Threat: unstable crimson-violet fractures & pulsing shock core (#206, #226)
                    float rupture = 1.0 - smoothstep(0.03, 0.16, abs(plasma - 0.52));
                    float nPulse = 0.6 + 0.5 * sin(uTime * 5.2);
                    vec3 nCol = mix(uCoreColor * 1.3, vec3(0.95, 0.55, 1.0) * 2.0, rupture * nPulse);
                    nCol = mix(nCol, uEdgeColor, limb * 0.65);
                    fragColor = vec4(nCol, 1.0);
                    return;
                }

                // Sunspots on normal main-sequence stars
                float sunspot = smoothstep(0.76, 0.88, noise3(vLocalPos * 10.0 + vec3(uTime * 0.03)));
                vec3 col = mix(uCoreColor * 1.45, uEdgeColor, clamp(flare * 0.65 + limb * 0.7, 0.0, 1.0));
                col *= (1.0 - sunspot * 0.32);
                fragColor = vec4(col, 1.0);
            }
        """.trimIndent()

        // =====================================================================
        // 5. FX / SHIELD / RING / ACCRETION DISK / BEAM / PARTICLE SHADER
        // =====================================================================
        val FX_VS = """
            #version 300 es
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec3 aColor;

            uniform mat4 uModel;
            uniform mat4 uViewProj;

            out vec3 vRelPos;
            out vec3 vNormal;
            out vec3 vLocalPos;
            out vec3 vColor;

            void main() {
                vec4 worldRel = uModel * vec4(aPos, 1.0);
                vRelPos = worldRel.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vLocalPos = aPos;
                vColor = aColor;
                gl_Position = uViewProj * worldRel;
            }
        """.trimIndent()

        val FX_FS = """
            #version 300 es
            precision highp float;

            in vec3 vRelPos;
            in vec3 vNormal;
            in vec3 vLocalPos;
            in vec3 vColor;
            out vec4 fragColor;

            uniform int uFxMode;
            uniform vec4 uFxColor;
            uniform float uTime;
            uniform int uRingGap;
            uniform vec3 uRingSunDir;

            void main() {
                vec3 N = normalize(vNormal);
                vec3 V = normalize(-vRelPos);

                if (uFxMode == 1) {
                    // Fresnel Energy Shield / Corona / Nebula Halo
                    float fresnel = pow(1.0 - abs(dot(N, V)), 2.4);
                    float pulse = 0.78 + 0.22 * sin(vLocalPos.y * 16.0 - uTime * 7.0);
                    float alpha = clamp(fresnel * pulse * uFxColor.a, 0.0, 0.92);
                    fragColor = vec4(uFxColor.rgb * 1.3, alpha);
                } else if (uFxMode == 2) {
                    // Planetary Ring Bands: Ice (Inner White), Rocky (Mid Tan), Dust (Outer Dark) + Sharp Planet Shadow (#166, #167)
                    float r = length(vLocalPos.xz);
                    float band = 0.5 + 0.5 * sin(r * 45.0) * cos(r * 19.0);
                    float edgeFade = smoothstep(0.45, 0.55, r) * (1.0 - smoothstep(0.92, 1.0, r));
                    float gapMask = (uRingGap != 0) ? (1.0 - smoothstep(0.715, 0.728, r) * (1.0 - smoothstep(0.768, 0.782, r))) : 1.0;

                    vec3 iceTint = vec3(0.94, 0.96, 1.0);
                    vec3 rockTint = uFxColor.rgb;
                    vec3 dustTint = uFxColor.rgb * vec3(0.46, 0.38, 0.32);
                    vec3 compCol = (r < 0.68) ? mix(iceTint, rockTint, smoothstep(0.50, 0.68, r)) : mix(rockTint, dustTint, smoothstep(0.72, 0.96, r));
                    vec3 col = mix(compCol * 0.65, compCol * 1.25, band);

                    // Sharp cylindrical shadow cast by the host planet onto the far side of its rings (#167)
                    float sunLen = length(uRingSunDir);
                    if (sunLen > 0.1) {
                        vec3 sDir = uRingSunDir / sunLen;
                        float behindPlanet = dot(vLocalPos, sDir);
                        if (behindPlanet < 0.0) {
                            float perpDist = length(vLocalPos - sDir * behindPlanet);
                            float shadowMask = smoothstep(0.425, 0.455, perpDist);
                            col *= mix(0.06, 1.0, shadowMask);
                        }
                    }
                    fragColor = vec4(col, edgeFade * gapMask * uFxColor.a * (0.45 + 0.55 * band));
                } else if (uFxMode == 3) {
                    // Multi-Ring Black Hole / Quasar Accretion Disk: Blue-Hot Inner -> Gold -> Deep Orange Outer (#214)
                    float r = length(vLocalPos.xz);
                    float ang = atan(vLocalPos.z, vLocalPos.x);
                    float swirl = 0.5 + 0.5 * sin(ang * 5.0 + r * 30.0 - uTime * 4.8);
                    float subRings = 0.65 + 0.35 * sin(r * 62.0 - uTime * 1.5);
                    float doppler = 0.72 + 0.40 * sin(ang);
                    float edgeFade = smoothstep(0.38, 0.49, r) * (1.0 - smoothstep(0.84, 1.0, r));
                    vec3 innerBlue = vec3(0.48, 0.85, 1.0) * 1.6;
                    vec3 midGold = vec3(1.0, 0.92, 0.62);
                    vec3 outerOrange = uFxColor.rgb * 0.95;
                    vec3 radialCol = (r < 0.62) ? mix(innerBlue, midGold, smoothstep(0.42, 0.62, r)) : mix(midGold, outerOrange, smoothstep(0.62, 0.92, r));
                    vec3 col = mix(radialCol, midGold, swirl * 0.25) * subRings;
                    fragColor = vec4(col * (1.1 + swirl * 0.5) * doppler, edgeFade * uFxColor.a);
                } else if (uFxMode == 4) {
                    // Natural Einstein-Rosen Wormhole Gravitational Vortex
                    float r = length(vLocalPos.xz);
                    float ang = atan(vLocalPos.z, vLocalPos.x);
                    float spiral = 0.5 + 0.5 * sin(ang * 6.0 - r * 30.0 + uTime * 7.0);
                    float fresnel = pow(1.0 - abs(dot(N, V)), 1.6);
                    vec3 col = mix(uFxColor.rgb, vec3(0.85, 0.96, 1.0), spiral * 0.65 + fresnel * 0.5);
                    fragColor = vec4(col * 1.5, clamp((0.35 + spiral * 0.65) * uFxColor.a, 0.0, 0.95));
                } else if (uFxMode == 5) {
                    // Stellar Megastructures & Solar Prominences via uRingGap (#207, #218, #219, #220)
                    float lat = vLocalPos.y;
                    float lon = atan(vLocalPos.z, vLocalPos.x);
                    if (uRingGap == 1) {
                        // Dyson Swarm: hundreds of orbiting collector plates (#218)
                        float swarmCell = step(0.88, sin(lat * 36.0 + uTime * 1.1) * cos(lon * 24.0 - uTime * 0.7));
                        if (swarmCell < 0.1) discard;
                        fragColor = vec4(uFxColor.rgb * 1.35, uFxColor.a * 0.88);
                    } else if (uRingGap == 2) {
                        // Starlifting Megastructure: polar siphon rings & plasma beams (#220)
                        float ringBand = step(0.82, abs(sin(lat * 18.0)));
                        float beam = step(0.90, abs(sin(lon * 8.0 + uTime * 0.5)));
                        if (ringBand + beam < 0.1) discard;
                        fragColor = vec4(mix(uFxColor.rgb, vec3(0.45, 0.88, 1.0), beam), uFxColor.a * 0.90);
                    } else if (uRingGap == 3) {
                        // 3D Magnetic Solar Prominences & Coronal Loops (#207)
                        float arch = smoothstep(0.65, 0.95, abs(sin(lon * 4.0 + uTime * 0.6) * cos(lat * 7.0 - uTime * 0.4)));
                        if (arch < 0.1) discard;
                        fragColor = vec4(uFxColor.rgb * (1.2 + 0.4 * sin(uTime * 4.0)), arch * uFxColor.a * 0.85);
                    } else {
                        // Dyson Sphere Lattice with star-entry portal apertures (#219)
                        float latGrid = step(0.84, abs(sin(lat * 28.0 + uTime * 0.4)));
                        float lonGrid = step(0.86, abs(sin(lon * 16.0 - uTime * 0.25)));
                        float portalGate = smoothstep(0.24, 0.30, length(vLocalPos.xy));
                        float lattice = clamp((latGrid + lonGrid) * portalGate, 0.0, 1.0);
                        if (lattice < 0.1) discard;
                        fragColor = vec4(uFxColor.rgb * (1.1 + 0.3 * sin(uTime * 3.0)), uFxColor.a * 0.85);
                    }
                } else if (uFxMode == 6) {
                    if (uRingGap == 1) {
                        // Einstein Gravitational Lensing Ring behind Black Hole / Quasar (#215, #249)
                        float fres = exp(-pow((abs(dot(N, V)) - 0.18) * 14.0, 2.0));
                        float warpAng = atan(vLocalPos.y, vLocalPos.x);
                        float starArc = 0.6 + 0.4 * sin(warpAng * 9.0 + uTime * 0.8);
                        fragColor = vec4(uFxColor.rgb * 1.45 * starArc, clamp(fres * uFxColor.a, 0.0, 0.90));
                    } else {
                        // Expanding Solar Flare / Nova / GRB Wavefront (#206, #234)
                        float r = length(vLocalPos.xz);
                        float shock = smoothstep(0.44, 0.65, r) * (1.0 - smoothstep(0.82, 1.0, r));
                        fragColor = vec4(uFxColor.rgb * 1.6, shock * uFxColor.a);
                    }
                } else if (uFxMode == 7) {
                    // Expanding Shockwave Ring with ionised leading edge (#713)
                    float r = length(vLocalPos.xz);
                    float ring = smoothstep(0.55, 0.78, r) * (1.0 - smoothstep(0.86, 1.0, r));
                    float lead = exp(-pow((r - 0.80) * 22.0, 2.0));
                    float ripple = 0.55 + 0.45 * sin(r * 42.0 - uTime * 14.0);
                    vec3 col = mix(uFxColor.rgb, vec3(1.0, 0.96, 0.86), lead * 0.7);
                    fragColor = vec4(col * (0.9 + lead * 1.6), clamp((ring * ripple + lead) * uFxColor.a, 0.0, 1.0));
                } else if (uFxMode == 8) {
                    // Hexagonal Shield Ripple — Borg-style honeycomb impact (#714)
                    vec2 hp = vLocalPos.xy * 7.5;
                    vec2 hg = vec2(hp.x + hp.y * 0.5774, hp.y * 1.1547);
                    vec2 cell = floor(hg);
                    vec2 f = fract(hg) - 0.5;
                    float hexEdge = smoothstep(0.34, 0.48, max(abs(f.x), abs(f.y) * 0.87 + abs(f.x) * 0.5));
                    float hexHash = fract(sin(dot(cell, vec2(37.1, 91.7))) * 43758.5);
                    float pulse = 0.4 + 0.6 * sin(uTime * 22.0 + hexHash * 6.28);
                    float fres = pow(1.0 - abs(dot(N, V)), 1.4);
                    float alpha = clamp((hexEdge * 0.8 + fres * 0.9) * pulse * uFxColor.a, 0.0, 0.95);
                    fragColor = vec4(uFxColor.rgb * (1.1 + pulse * 0.7), alpha);
                } else if (uFxMode == 9) {
                    // Procedural Lightning Arc — flickering plasma channel (#735)
                    float lon = atan(vLocalPos.z, vLocalPos.x);
                    float lat = vLocalPos.y;
                    float jag = sin(lon * 12.0 + uTime * 24.0) * 0.5 + sin(lat * 22.0 - uTime * 17.0) * 0.5;
                    float core = smoothstep(0.55, 0.95, abs(jag)) * (0.6 + 0.4 * sin(uTime * 60.0));
                    float glow = pow(max(core, 0.0), 1.6);
                    if (glow < 0.03) discard;
                    fragColor = vec4(mix(uFxColor.rgb, vec3(1.0), glow * 0.8) * (1.2 + glow * 2.0), glow * uFxColor.a);
                } else if (uFxMode == 10) {
                    // Holographic Scan Grid sweeping across the surface (#742)
                    float gx = abs(fract(vLocalPos.x * 5.0) - 0.5);
                    float gz = abs(fract(vLocalPos.z * 5.0) - 0.5);
                    float grid = smoothstep(0.46, 0.5, max(gx, gz));
                    float sweep = fract(vLocalPos.y - uTime * 0.35);
                    float band = exp(-pow((sweep - 0.5) * 9.0, 2.0));
                    float alpha = clamp((grid * 0.6 + band * 0.5) * uFxColor.a, 0.0, 0.85);
                    if (alpha < 0.02) discard;
                    fragColor = vec4(uFxColor.rgb * (1.1 + band * 1.2), alpha);
                } else if (uFxMode == 11) {
                    // Heat Haze refraction — rising wavy distortion of the backdrop (#711)
                    float wave = sin(vRelPos.y * 26.0 - uTime * 9.0) * cos(vRelPos.x * 18.0 + uTime * 6.0);
                    float alpha = clamp(0.06 + abs(wave) * 0.16 * uFxColor.a, 0.0, 0.4);
                    vec3 shimmer = mix(uFxColor.rgb, vec3(1.0, 0.85, 0.6), abs(wave) * 0.6);
                    fragColor = vec4(shimmer, alpha);
                } else if (uFxMode == 12) {
                    // Hyperspace Tunnel — concentric rushing light rings (#722, #750)
                    float t = length(vLocalPos.xy);
                    float ringId = fract(t * 2.6 - uTime * 2.4);
                    float rings = exp(-pow((ringId - 0.5) * 9.0, 2.0));
                    float spokes = 0.5 + 0.5 * sin(atan(vLocalPos.y, vLocalPos.x) * 12.0 + uTime * 3.0);
                    float core = smoothstep(1.0, 0.15, t);
                    vec3 col = mix(uFxColor.rgb * 1.5, vec3(0.9, 0.95, 1.4), rings * 0.8);
                    fragColor = vec4(col * (1.0 + rings), clamp((rings * 0.9 + core * 0.35) * uFxColor.a, 0.0, 1.0) * (0.7 + spokes * 0.3));
                } else if (uFxMode == 13) {
                    // Cracked canopy glass with refraction/dispersion (#747)
                    vec2 p2 = vLocalPos.xy * 3.2;
                    float d = length(p2);
                    float ang = atan(p2.y, p2.x);
                    float lines = abs(sin(ang * 7.0 + d * 24.0 + sin(ang * 3.0) * 1.6));
                    float crackCore = smoothstep(0.86, 1.0, lines) * (1.0 - smoothstep(0.55, 1.0, d));
                    vec3 disp = vec3(crackCore * 1.4, crackCore, crackCore * 0.6);
                    float frost = smoothstep(0.35, 0.95, 0.5 + 0.5 * sin(p2.x * 40.0) * cos(p2.y * 37.0));
                    float alpha = clamp((crackCore * 0.55 + frost * 0.10) * uFxColor.a, 0.0, 0.7);
                    if (alpha < 0.015) discard;
                    fragColor = vec4(mix(vec3(0.85, 0.93, 1.0), disp, 0.8), alpha);
                } else {
                    // Solid / Additive Glow (Lasers, Beams, Thrusters, Particles)
                    fragColor = vec4(vColor * uFxColor.rgb, uFxColor.a);
                }
            }
        """.trimIndent()
    }

    /**
     * (#180) Frees the GL program. Called when the EGL context is recreated so a rebuild
     * does not leak a program object per resume.
     */
    fun release() {
        if (programId != 0) {
            GLES30.glDeleteProgram(programId)
            programId = 0
        }
    }
}
