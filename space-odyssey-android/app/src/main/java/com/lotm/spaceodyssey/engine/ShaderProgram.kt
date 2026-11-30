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
                vec3 dir = normalize(vDir);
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

                // Galactic core faint golden bloom
                float coreDir = max(dot(dir, normalize(vec3(0.1, 0.02, -1.0))), 0.0);
                bg += vec3(0.95, 0.76, 0.48) * pow(coreDir, 6.0) * band * 0.14;

                // Subtle solar scatter glow
                float sunAlign = max(dot(dir, normalize(uSunDir)), 0.0);
                bg += vec3(1.0, 0.85, 0.65) * pow(sunAlign, 20.0) * 0.30;

                // Multi-scale crisp colored stars
                vec3 s1 = starLayer(dir, 55.0, 0.955);
                vec3 s2 = starLayer(dir + vec3(0.37), 115.0, 0.968);
                vec3 s3 = starLayer(dir - vec3(0.71), 195.0, 0.978);
                vec3 starCol = s1 * 1.45 + s2 * 0.95 + s3 * 0.65;

                // Supercruise / Hyperdrive radial tunnel glow
                float fwdAlign = abs(dot(dir, normalize(uShipForward)));
                float tunnelRing = smoothstep(0.92, 0.30, fwdAlign);
                bg += mix(uNebulaB, vec3(0.35, 0.92, 1.0), 0.55) * (uWarpFactor * (0.14 + tunnelRing * 0.25));
                fragColor = vec4(bg + starCol, 1.0);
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
                    // Gas Giant: Turbulent Bands + Storm Spots
                    float warp = fbm(p * 3.5) * 0.45;
                    float band = sin((vLocalPos.y * 12.0 + warp * 8.0) + uSeed) * 0.5 + 0.5;
                    float swirl = fbm(vec3(p.x * 6.0, p.y * 14.0, p.z * 6.0));
                    surface = mix(uColorA, uColorB, clamp(band * 0.75 + swirl * 0.35, 0.0, 1.0));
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

                if (uStarMode == 2) {
                    // Black Hole Event Horizon + Photon Sphere Ring
                    float photonRing = smoothstep(0.66, 0.96, limb);
                    float swirl = noise3(vLocalPos * 10.0 + vec3(uTime * 1.4, uTime * 0.5, -uTime * 1.1));
                    vec3 col = mix(vec3(0.01, 0.005, 0.02), uEdgeColor * (1.2 + swirl), photonRing * photonRing);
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
                }
                vec3 col = mix(uCoreColor * 1.45, uEdgeColor, clamp(flare * 0.65 + limb * 0.7, 0.0, 1.0));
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

            void main() {
                vec3 N = normalize(vNormal);
                vec3 V = normalize(-vRelPos);

                if (uFxMode == 1) {
                    // Fresnel Energy Shield / Atmosphere Halo
                    float fresnel = pow(1.0 - abs(dot(N, V)), 2.4);
                    float pulse = 0.78 + 0.22 * sin(vLocalPos.y * 16.0 - uTime * 7.0);
                    float alpha = clamp(fresnel * pulse * uFxColor.a, 0.0, 0.92);
                    fragColor = vec4(uFxColor.rgb * 1.3, alpha);
                } else if (uFxMode == 2) {
                    // Planetary Ring Bands
                    float r = length(vLocalPos.xz);
                    float band = 0.5 + 0.5 * sin(r * 45.0) * cos(r * 19.0);
                    float edgeFade = smoothstep(0.55, 0.65, r) * (1.0 - smoothstep(0.92, 1.0, r));
                    vec3 col = mix(uFxColor.rgb * 0.6, uFxColor.rgb * 1.2, band);
                    fragColor = vec4(col, edgeFade * uFxColor.a * (0.45 + 0.55 * band));
                } else if (uFxMode == 3) {
                    // Relativistic Swirling Black Hole Accretion Disk
                    float r = length(vLocalPos.xz);
                    float ang = atan(vLocalPos.z, vLocalPos.x);
                    float swirl = 0.5 + 0.5 * sin(ang * 5.0 + r * 28.0 - uTime * 4.5);
                    float edgeFade = smoothstep(0.40, 0.52, r) * (1.0 - smoothstep(0.85, 1.0, r));
                    vec3 innerHot = vec3(1.0, 0.94, 0.75);
                    vec3 col = mix(uFxColor.rgb, innerHot, (1.0 - smoothstep(0.42, 0.80, r)) * 0.8 + swirl * 0.25);
                    fragColor = vec4(col * (1.1 + swirl * 0.5), edgeFade * uFxColor.a);
                } else {
                    // Solid / Additive Glow (Lasers, Beams, Thrusters, Particles)
                    fragColor = vec4(vColor * uFxColor.rgb, uFxColor.a);
                }
            }
        """.trimIndent()
    }
}
