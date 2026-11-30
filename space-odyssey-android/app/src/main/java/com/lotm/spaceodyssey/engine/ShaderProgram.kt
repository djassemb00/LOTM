package com.lotm.spaceodyssey.engine

import android.opengl.GLES30
import android.util.Log

class ShaderProgram(vertexSrc: String, fragmentSrc: String, private val name: String) {

    var programId: Int = 0
        private set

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

                // Multi-scale crisp colored stars
                vec3 s1 = starLayer(dir, 55.0, 0.955);
                vec3 s2 = starLayer(dir + vec3(0.37), 115.0, 0.968);
                vec3 s3 = starLayer(dir - vec3(0.71), 195.0, 0.978);
                vec3 starCol = s1 * 1.45 + s2 * 0.95 + s3 * 0.65;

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
            uniform vec3 uAmbientColor;
            uniform vec3 uTintColor;
            uniform float uEmissive;
            uniform float uFlash;
            uniform float uSpecular;

            void main() {
                vec4 texCol = (uHasTexture != 0) ? texture(uBaseColorTex, vTexCoord) : vec4(1.0);
                if (texCol.a * uBaseColorFactor.a < 0.08) discard;

                vec3 N = normalize(vNormal);
                if (!gl_FrontFacing) N = -N;
                vec3 L = normalize(uSunDir);
                vec3 V = normalize(-vRelPos);
                vec3 H = normalize(L + V);

                float diff = max(dot(N, L), 0.0);
                float backFill = max(dot(N, -L), 0.0) * 0.22;
                float spec = pow(max(dot(N, H), 0.0), 36.0) * uSpecular;
                float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0) * 0.30;

                vec3 base = vColor * texCol.rgb * uBaseColorFactor.rgb * uTintColor;
                vec3 lit = base * (uAmbientColor + uSunColor * diff + vec3(0.20, 0.28, 0.42) * backFill);
                lit += uSunColor * spec;
                lit += vec3(0.25, 0.72, 1.0) * rim * 0.45;
                lit += base * uEmissive + uEmissiveColor;
                lit = mix(lit, vec3(1.0, 0.95, 0.85), clamp(uFlash, 0.0, 1.0));

                fragColor = vec4(lit, 1.0);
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
            uniform int uTidallyLocked;
            uniform int uPolarAurora;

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
                vec3 p = normalize(vLocalPos) + vec3(uSeed * 0.13);

                vec3 surface = uColorA;
                vec3 emissive = vec3(0.0);
                float specPower = 0.12;

                if (uPlanetType == 0) {
                    // Terran: Oceans + Continents + Snow + Clouds
                    float h = fbm(p * 3.4);
                    float detail = fbm(p * 8.5);
                    if (h < 0.48) {
                        surface = mix(uColorA * 0.65, uColorA, smoothstep(0.25, 0.48, h));
                        specPower = 0.55;
                    } else {
                        surface = mix(uColorB * 0.75, uColorB, smoothstep(0.48, 0.72, h));
                        surface = mix(surface, vec3(0.55, 0.52, 0.46), smoothstep(0.68, 0.85, detail));
                    }
                    float pole = smoothstep(0.72, 0.92, abs(vLocalPos.y) + h * 0.12);
                    surface = mix(surface, vec3(0.92, 0.96, 1.0), pole);
                    float clouds = smoothstep(0.52, 0.78, fbm(p * 4.2 + vec3(uTime * 0.02, 0.0, uTime * 0.015)));
                    surface = mix(surface, vec3(0.95, 0.97, 1.0), clouds * 0.62);
                } else if (uPlanetType == 1) {
                    // Gas Giant: Turbulent Bands + Great Storm Vortex
                    float warp = fbm(p * 3.5) * 0.45;
                    float band = sin((vLocalPos.y * 12.0 + warp * 8.0) + uSeed) * 0.5 + 0.5;
                    float swirl = fbm(vec3(p.x * 6.0, p.y * 14.0, p.z * 6.0));
                    surface = mix(uColorA, uColorB, clamp(band * 0.75 + swirl * 0.35, 0.0, 1.0));
                    float spotD = length(vLocalPos - normalize(vec3(0.75, -0.25, 0.6)));
                    float greatStorm = 1.0 - smoothstep(0.08, 0.24, spotD);
                    surface = mix(surface, vec3(0.96, 0.42, 0.22), greatStorm * 0.68);
                    specPower = 0.18;
                } else if (uPlanetType == 2) {
                    // Volcanic: Dark Crust + Glowing Lava Veins
                    float crust = fbm(p * 4.5);
                    float crack = abs(fbm(p * 7.0) - 0.5);
                    surface = mix(uColorA, vec3(0.14, 0.11, 0.12), smoothstep(0.25, 0.75, crust));
                    float lava = 1.0 - smoothstep(0.01, 0.09, crack);
                    emissive = uColorB * (lava * 2.2);
                    specPower = 0.15;
                } else if (uPlanetType == 3) {
                    // Ice World: Glaciers & Crystalline Fissures
                    float ice = fbm(p * 5.0);
                    float ridge = 1.0 - abs(fbm(p * 9.0) - 0.5) * 2.0;
                    surface = mix(uColorA, uColorB, smoothstep(0.3, 0.75, ice));
                    surface += vec3(0.35, 0.75, 0.95) * pow(clamp(ridge, 0.0, 1.0), 4.0) * 0.45;
                    specPower = 0.65;
                } else if (uPlanetType == 4) {
                    // Ancient Desert / Dyson Ruin Planet
                    float dunes = fbm(p * 5.5);
                    surface = mix(uColorA, uColorB, smoothstep(0.28, 0.78, dunes));
                    float grid = step(0.94, abs(sin(vLocalPos.x * 32.0))) + step(0.94, abs(sin(vLocalPos.z * 32.0)));
                    emissive = uAtmoColor * clamp(grid, 0.0, 1.0) * 0.65;
                    specPower = 0.25;
                } else if (uPlanetType == 6) {
                    // Ocean World: Deep Pelagic Seas + Bioluminescent Reefs + Cyclones
                    float wave = fbm(p * 7.2 + vec3(uTime * 0.03, 0.0, -uTime * 0.02));
                    surface = mix(uColorA, uColorB, smoothstep(0.32, 0.76, wave));
                    float reef = smoothstep(0.68, 0.84, fbm(p * 11.0));
                    emissive += vec3(0.08, 0.85, 0.92) * reef * 0.42;
                    float clouds = smoothstep(0.56, 0.80, fbm(p * 4.8 + vec3(uTime * 0.025)));
                    surface = mix(surface, vec3(0.94, 0.97, 1.0), clouds * 0.55);
                    specPower = 0.82;
                } else if (uPlanetType == 7) {
                    // Desert World: Wind-Carved Sand Dunes & Arid Canyons
                    float duneRipples = sin(p.x * 26.0 + fbm(p * 5.0) * 8.0) * 0.5 + 0.5;
                    float basin = fbm(p * 3.8);
                    surface = mix(uColorA, uColorB, clamp(basin * 0.7 + duneRipples * 0.3, 0.0, 1.0));
                    specPower = 0.10;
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
                    // Rogue Planet: Dark Frozen Methane Crust + Subtle Geothermal Vents
                    float crust = fbm(p * 5.2);
                    float vent = smoothstep(0.76, 0.88, fbm(p * 12.0));
                    surface = mix(uColorA, uColorB, crust);
                    emissive += vec3(0.95, 0.35, 0.14) * vent * 0.35;
                    specPower = 0.30;
                } else if (uPlanetType == 10) {
                    // Shattered Planet: Fractured Tectonic Shell + Blazing Magma Chasms
                    float crack1 = abs(fbm(p * 4.2) - 0.5);
                    float crack2 = abs(fbm(p * 8.5 + vec3(2.3)) - 0.5);
                    float rift = 1.0 - smoothstep(0.015, 0.11, min(crack1, crack2));
                    surface = mix(uColorA, vec3(0.18, 0.14, 0.18), fbm(p * 6.0));
                    emissive += uColorB * (rift * 2.6);
                    specPower = 0.22;
                } else {
                    // Cratered Lunar / Rocky Moon Surface
                    float regolith = fbm(p * 5.5);
                    float c1 = smoothstep(0.58, 0.72, noise3(p * 9.0));
                    float c2 = smoothstep(0.65, 0.78, noise3(p * 18.0));
                    surface = mix(uColorA, uColorB, regolith);
                    surface *= (1.0 - c1 * 0.28 - c2 * 0.18);
                    specPower = 0.08;
                }

                float ndotl = dot(N, L);
                if (uTidallyLocked != 0) {
                    // Subsolar blistered magma ocean vs deep glacial nightside!
                    float hotZone = smoothstep(0.15, 0.65, ndotl);
                    float coldZone = smoothstep(0.05, -0.35, ndotl);
                    emissive += vec3(1.0, 0.36, 0.08) * hotZone * 1.15;
                    surface = mix(surface, vec3(0.72, 0.88, 1.0), coldZone * 0.65);
                }

                float diff = smoothstep(-0.12, 0.85, ndotl);
                vec3 H = normalize(L + V);
                float spec = pow(max(dot(N, H), 0.0), 28.0) * specPower * max(ndotl, 0.0);

                // Night-side city lights for Terran worlds
                if (uPlanetType == 0 && ndotl < 0.05) {
                    float nightMask = smoothstep(0.05, -0.25, ndotl);
                    float land = smoothstep(0.50, 0.58, fbm(p * 3.4));
                    float city = step(0.84, hash31(floor(p * 42.0)));
                    emissive += vec3(1.0, 0.78, 0.35) * (nightMask * land * city * 0.9);
                }

                // Dynamic Polar Auroral Ovals (Terran, Ocean & Gas Giant worlds)
                if (uPolarAurora != 0) {
                    float lat = abs(vLocalPos.y);
                    float oval = exp(-pow((lat - 0.78) * 9.0, 2.0));
                    float lonAngle = atan(vLocalPos.z, vLocalPos.x);
                    float curtain = 0.5 + 0.5 * sin(lonAngle * 7.0 + uTime * 2.2 + fbm(p * 4.0) * 6.0);
                    vec3 auroraCol = mix(vec3(0.12, 1.0, 0.52), vec3(0.45, 0.65, 1.0), curtain);
                    emissive += auroraCol * oval * curtain * 0.58;
                }

                // Atmosphere Fresnel rim glow
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.2);
                float atmoSun = smoothstep(-0.35, 0.6, ndotl);
                vec3 atmosphere = uAtmoColor * fresnel * (0.20 + 0.90 * atmoSun);

                vec3 ambient = surface * vec3(0.07, 0.09, 0.14);
                vec3 color = ambient + surface * uSunColor * diff + uSunColor * spec + emissive + atmosphere;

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
                    // Black Hole (2) / Active Quasar (8) Event Horizon + Relativistic Doppler Photon Ring
                    float photonRing = smoothstep(0.60, 0.96, limb);
                    float doppler = 0.72 + 0.38 * N.x;
                    float swirl = noise3(vLocalPos * 10.0 + vec3(uTime * 1.4, uTime * 0.5, -uTime * 1.1));
                    float boost = (uStarMode == 8) ? 2.1 : 1.3;
                    vec3 core = (uStarMode == 8) ? vec3(0.10, 0.16, 0.36) * (0.4 + swirl * 0.5) : vec3(0.01, 0.005, 0.02);
                    vec3 col = mix(core, uEdgeColor * (boost + swirl) * doppler, photonRing * photonRing);
                    fragColor = vec4(col, 1.0);
                    return;
                }

                float plasma = noise3(vLocalPos * 6.5 + vec3(uTime * 0.25, -uTime * 0.18, uTime * 0.12));
                float fine = noise3(vLocalPos * 14.0 - vec3(uTime * 0.4));
                float flare = plasma * 0.65 + fine * 0.35;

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
                    // Planetary Ring Bands (with optional Cassini Division Gap!)
                    float r = length(vLocalPos.xz);
                    float band = 0.5 + 0.5 * sin(r * 45.0) * cos(r * 19.0);
                    float edgeFade = smoothstep(0.45, 0.55, r) * (1.0 - smoothstep(0.92, 1.0, r));
                    float gapMask = (uRingGap != 0) ? (1.0 - smoothstep(0.715, 0.728, r) * (1.0 - smoothstep(0.768, 0.782, r))) : 1.0;
                    vec3 col = mix(uFxColor.rgb * 0.6, uFxColor.rgb * 1.2, band);
                    fragColor = vec4(col, edgeFade * gapMask * uFxColor.a * (0.45 + 0.55 * band));
                } else if (uFxMode == 3) {
                    // Relativistic Swirling Black Hole / Quasar Accretion Disk (with Doppler Beaming!)
                    float r = length(vLocalPos.xz);
                    float ang = atan(vLocalPos.z, vLocalPos.x);
                    float swirl = 0.5 + 0.5 * sin(ang * 5.0 + r * 28.0 - uTime * 4.5);
                    float doppler = 0.75 + 0.35 * sin(ang);
                    float edgeFade = smoothstep(0.40, 0.52, r) * (1.0 - smoothstep(0.85, 1.0, r));
                    vec3 innerHot = vec3(1.0, 0.94, 0.75);
                    vec3 col = mix(uFxColor.rgb, innerHot, (1.0 - smoothstep(0.42, 0.80, r)) * 0.8 + swirl * 0.25);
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
                    // Stellar Dyson Megastructure Energy-Collector Lattice
                    float latGrid = step(0.84, abs(sin(vLocalPos.y * 28.0 + uTime * 0.4)));
                    float lonGrid = step(0.86, abs(sin(atan(vLocalPos.z, vLocalPos.x) * 16.0 - uTime * 0.25)));
                    float lattice = clamp(latGrid + lonGrid, 0.0, 1.0);
                    if (lattice < 0.1) discard;
                    fragColor = vec4(uFxColor.rgb * (1.1 + 0.3 * sin(uTime * 3.0)), uFxColor.a * 0.85);
                } else if (uFxMode == 6) {
                    // Expanding Solar Flare / CME Wavefront
                    float r = length(vLocalPos.xz);
                    float shock = smoothstep(0.44, 0.65, r) * (1.0 - smoothstep(0.82, 1.0, r));
                    fragColor = vec4(uFxColor.rgb * 1.6, shock * uFxColor.a);
                } else {
                    // Solid / Additive Glow (Lasers, Beams, Thrusters, Particles)
                    fragColor = vec4(vColor * uFxColor.rgb, uFxColor.a);
                }
            }
        """.trimIndent()
    }
}
