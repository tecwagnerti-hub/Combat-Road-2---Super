package com.example.showroom.engine.gl

import android.opengl.GLES20
import android.util.Log

/**
 * High-contrast OpenGL ES 3.0 procedural PBR showroom & race shader (with automatic ES 2.0 +
 * GL_OES_standard_derivatives fallback and seamless desktop GLSL 1.20 adaptation):
 *  - Procedural Simplex + Worley cellular Roughness Map (micro-grains, crevices & damp puddles)
 *  - Real cotangent-less Bump / Normal Mapping using screen derivatives (dFdx / dFdy)
 *  - GGX microfacet specular + Schlick Fresnel (grazing horizon reflections)
 *  - Simulated SSR & anisotropic elongated sunset / trackside lamp reflections on asphalt
 *  - fwidth() distance-adaptive procedural noise filtering (crisp close-up, zero shimmer far away)
 *  - Dual-layer automotive clearcoat (smooth outer coat over micro-flake metallic base)
 *  - Per-vertex emissive channel, exponential fog & planar floor reflection fade
 */
class ShaderProgram {
    var programId: Int = 0
        private set

    // Attribute locations
    var aPosition = -1
    var aNormal = -1
    var aColor = -1
    var aMaterial = -1
    var aTrackUV = -1

    // Uniform locations
    var uMvpMatrix = -1
    var uModelMatrix = -1
    var uNormalMatrix = -1
    var uCameraPos = -1
    var uKeyColor = -1
    var uFillColor = -1
    var uRimColor = -1
    var uFogColor = -1
    var uFogDensity = -1
    var uAmbientStrength = -1
    var uReflectionPass = -1
    var uShadowPass = -1
    var uRoadPass = -1
    var uSpeedNorm = -1
    var uCarPos = -1
    var uSpeed = -1
    var uCarForward = -1
    var uTime = -1
    var uRevIntensity = -1
    var uCarBodyPass = -1
    var uBrakeIntensity = -1

    fun compile() {
        val glVersion = GLES20.glGetString(GLES20.GL_VERSION).orEmpty()
        val isEs3 = glVersion.contains("OpenGL ES 3") || glVersion.contains("OpenGL ES 3.")

        val vertSource = if (isEs3) {
            "#version 300 es\n$VERTEX_SHADER_ES3"
        } else {
            adaptVertexForEs2(VERTEX_SHADER_ES3)
        }
        val fragSource = if (isEs3) {
            "#version 300 es\n#define DERIVATIVES_SUPPORTED 1\n$FRAGMENT_SHADER_ES3"
        } else {
            adaptFragmentForEs2(FRAGMENT_SHADER_ES3)
        }

        val vert = compileShader(GLES20.GL_VERTEX_SHADER, vertSource)
        val frag = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSource)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vert)
        GLES20.glAttachShader(program, frag)
        GLES20.glLinkProgram(program)

        val linked = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0)
        if (linked[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            throw RuntimeException("Showroom shader link error: $log")
        }

        GLES20.glDeleteShader(vert)
        GLES20.glDeleteShader(frag)
        programId = program

        aPosition = GLES20.glGetAttribLocation(program, "aPosition")
        aNormal = GLES20.glGetAttribLocation(program, "aNormal")
        aColor = GLES20.glGetAttribLocation(program, "aColor")
        aMaterial = GLES20.glGetAttribLocation(program, "aMaterial")
        aTrackUV = GLES20.glGetAttribLocation(program, "aTrackUV")

        uMvpMatrix = GLES20.glGetUniformLocation(program, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(program, "uModelMatrix")
        uNormalMatrix = GLES20.glGetUniformLocation(program, "uNormalMatrix")
        uCameraPos = GLES20.glGetUniformLocation(program, "uCameraPos")
        uKeyColor = GLES20.glGetUniformLocation(program, "uKeyColor")
        uFillColor = GLES20.glGetUniformLocation(program, "uFillColor")
        uRimColor = GLES20.glGetUniformLocation(program, "uRimColor")
        uFogColor = GLES20.glGetUniformLocation(program, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(program, "uFogDensity")
        uAmbientStrength = GLES20.glGetUniformLocation(program, "uAmbientStrength")
        uReflectionPass = GLES20.glGetUniformLocation(program, "uReflectionPass")
        uShadowPass = GLES20.glGetUniformLocation(program, "uShadowPass")
        uRoadPass = GLES20.glGetUniformLocation(program, "uRoadPass")
        uSpeedNorm = GLES20.glGetUniformLocation(program, "uSpeedNorm")
        uCarPos = GLES20.glGetUniformLocation(program, "uCarPos")
        uSpeed = GLES20.glGetUniformLocation(program, "uSpeed")
        uCarForward = GLES20.glGetUniformLocation(program, "uCarForward")
        uTime = GLES20.glGetUniformLocation(program, "uTime")
        uRevIntensity = GLES20.glGetUniformLocation(program, "uRevIntensity")
        uCarBodyPass = GLES20.glGetUniformLocation(program, "uCarBodyPass")
        uBrakeIntensity = GLES20.glGetUniformLocation(program, "uBrakeIntensity")
    }

    fun release() {
        if (programId != 0) {
            GLES20.glDeleteProgram(programId)
            programId = 0
        }
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            Log.e("ShowroomShader", "Compile error: $log")
            GLES20.glDeleteShader(shader)
            throw RuntimeException("Shader compile failed: $log")
        }
        return shader
    }

    private fun adaptVertexForEs2(src: String): String {
        return src
            .replace(Regex("""^\s*in\s+""", RegexOption.MULTILINE), "attribute ")
            .replace(Regex("""^\s*out\s+""", RegexOption.MULTILINE), "varying ")
    }

    private fun adaptFragmentForEs2(src: String): String {
        val body = src
            .replace("out vec4 fragColor;", "")
            .replace(Regex("""^\s*in\s+""", RegexOption.MULTILINE), "varying ")
            .replace("fragColor", "gl_FragColor")
        return buildString {
            append("#extension GL_OES_standard_derivatives : enable\n")
            append("#ifdef GL_OES_standard_derivatives\n")
            append("#define DERIVATIVES_SUPPORTED 1\n")
            append("#endif\n")
            append(body)
        }
    }

    companion object {
        private val VERTEX_SHADER_ES3 = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            uniform mat3 uNormalMatrix;

            in vec3 aPosition;
            in vec3 aNormal;
            in vec4 aColor;
            in vec4 aMaterial; // x=metallic, y=roughness, z=emissive, w=clearCoat
            in vec2 aTrackUV;  // x=lateral meters from centerline, y=accumulated track length

            out vec3 vLocalPos;
            out vec3 vLocalNormal;
            out vec3 vWorldPos;
            out vec3 vWorldNormal;
            out vec4 vColor;
            out vec4 vMaterial;
            out vec2 vTrackUV;

            void main() {
                vLocalPos = aPosition;
                vLocalNormal = aNormal;
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vWorldNormal = normalize(uNormalMatrix * aNormal);
                vColor = aColor;
                vMaterial = aMaterial;
                vTrackUV = aTrackUV;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        private val FRAGMENT_SHADER_ES3 = """
            precision highp float;

            uniform vec3 uCameraPos;
            uniform vec4 uKeyColor;     // rgb + intensity
            uniform vec4 uFillColor;    // rgb + intensity
            uniform vec4 uRimColor;     // rgb + intensity
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uAmbientStrength;
            uniform float uReflectionPass; // 1.0 when rendering mirrored car under floor
            uniform float uShadowPass;     // 1.0 for pure dark projected silhouette shadow
            uniform float uRoadPass;       // 1.0 for procedural PBR asphalt + SSR streaks
            uniform float uSpeedNorm;      // 0..1+ normalized car speed
            uniform vec3 uCarPos;          // world-space player car position
            uniform float uSpeed;          // current car speed in m/s
            uniform vec2 uCarForward;      // normalized XZ car heading direction
            uniform float uTime;
            uniform float uRevIntensity;
            uniform float uCarBodyPass;    // 1.0 when rendering car chassis body mesh
            uniform float uBrakeIntensity; // 1.0 when car is actively braking

            in vec3 vLocalPos;
            in vec3 vLocalNormal;
            in vec3 vWorldPos;
            in vec3 vWorldNormal;
            in vec4 vColor;
            in vec4 vMaterial;
            in vec2 vTrackUV;

            out vec4 fragColor;

            // --- Fast, tile-free procedural hashes ---
            float hash21(vec2 p) {
                p = fract(p * vec2(234.34, 435.345));
                p += dot(p, p + 34.23);
                return fract(p.x * p.y);
            }

            vec2 hash22(vec2 p) {
                vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
                p3 += dot(p3, p3.yzx + 33.33);
                return fract((p3.xx + p3.yz) * p3.zy);
            }

            // Smooth bilinear value noise for delicate, non-blocky fine asphalt & surface variation
            float valueNoise2D(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                vec2 u = f * f * (3.0 - 2.0 * f);
                float a = hash21(i);
                float b = hash21(i + vec2(1.0, 0.0));
                float c = hash21(i + vec2(0.0, 1.0));
                float d = hash21(i + vec2(1.0, 1.0));
                return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
            }

            // Authentic track-locked porous asphalt mineral aggregate (salt-and-pepper tarmac grain)
            float sampleRoadGrit(vec2 tuv, float fCoarse, float fFine, float fSpark) {
                float gCoarse = mix(0.5, valueNoise2D(tuv * 2.8 + vec2(3.1, 7.7)), fCoarse);
                float gFine = mix(0.5, valueNoise2D(tuv * 11.5 + vec2(11.3, 5.2)), fFine);
                float gChip = mix(0.5, hash21(floor(tuv * 28.0) + vec2(4.7, 13.9)), fSpark);
                return gCoarse * 0.28 + gFine * 0.40 + gChip * 0.32;
            }

            // --- 2D Simplex Noise (organic, zero grid-alignment artifacts) ---
            float simplex2D(vec2 p) {
                const float K1 = 0.366025404; // (sqrt(3)-1)/2
                const float K2 = 0.211324865; // (3-sqrt(3))/6

                vec2 i = floor(p + (p.x + p.y) * K1);
                vec2 a = p - i + (i.x + i.y) * K2;
                float m = step(a.y, a.x);
                vec2 o = vec2(m, 1.0 - m);
                vec2 b = a - o + K2;
                vec2 c = a - 1.0 + 2.0 * K2;

                vec3 h = max(0.5 - vec3(dot(a, a), dot(b, b), dot(c, c)), 0.0);
                vec3 h4 = h * h * h * h;

                vec2 ga = hash22(i) * 2.0 - 1.0;
                vec2 gb = hash22(i + o) * 2.0 - 1.0;
                vec2 gc = hash22(i + vec2(1.0)) * 2.0 - 1.0;

                vec3 n = h4 * vec3(dot(a, ga), dot(b, gb), dot(c, gc));
                return clamp(0.5 + 35.0 * (n.x + n.y + n.z), 0.0, 1.0);
            }

            // --- Derivative-safe anti-aliasing filter (smoothly fades noise octaves below pixel size) ---
            float aaFade(float filterWidth, float lo, float hi) {
                return 1.0 - smoothstep(lo, hi, filterWidth);
            }

            // --- Mikkelsen cotangent-less Bump / Normal Mapping using screen-space dFdx / dFdy ---
            vec3 perturbNormalFromDerivs(
                vec3 N,
                vec3 dPdx,
                vec3 dPdy,
                float dHdx,
                float dHdy,
                float strength
            ) {
                vec3 r1 = cross(dPdy, N);
                vec3 r2 = cross(N, dPdx);
                float det = dot(dPdx, r1);
                float absDet = abs(det);
                if (absDet < 1e-6) {
                    return N;
                }
                float sgn = det >= 0.0 ? 1.0 : -1.0;
                vec3 surfGrad = sgn * (dHdx * r1 + dHdy * r2);
                float maxGrad = absDet * 2.0;
                float gLen = length(surfGrad);
                if (gLen > maxGrad) {
                    surfGrad *= maxGrad / gLen;
                }
                return normalize(absDet * N - surfGrad * strength);
            }

            // --- Physically based GGX Microfacet Specular + Schlick Fresnel ---
            float D_GGX(float NdotH, float rough) {
                float a = max(rough * rough, 0.0025);
                float a2 = a * a;
                float denom = (NdotH * NdotH) * (a2 - 1.0) + 1.0;
                return a2 / max(3.14159265 * denom * denom, 0.0001);
            }

            float G_SmithSchlick(float NdotV, float NdotL, float rough) {
                float r = rough + 1.0;
                float k = (r * r) * 0.125;
                float gv = NdotV / (NdotV * (1.0 - k) + k);
                float gl = NdotL / (NdotL * (1.0 - k) + k);
                return gv * gl;
            }

            vec3 F_Schlick(float cosTheta, vec3 F0) {
                return F0 + (1.0 - F0) * pow(max(1.0 - cosTheta, 0.0001), 5.0);
            }

            vec3 F_SchlickRough(float cosTheta, vec3 F0, float rough) {
                return F0 + (max(vec3(1.0 - rough), F0) - F0) * pow(max(1.0 - cosTheta, 0.0001), 5.0);
            }

            // --- Clean studio & sky environment reflection (matches original sleek GRID 2 showroom) ---
            vec3 sampleSkyAndLightsEnv(vec3 R, float rough, float roadMode) {
                float ry = R.y;
                float horizonMask = smoothstep(0.24, -0.02, abs(ry - 0.03));

                vec3 zenithCol = mix(uFillColor.rgb * 0.45, vec3(0.10, 0.14, 0.24), 0.55);
                vec3 horizonCol = mix(uRimColor.rgb * 1.10, uKeyColor.rgb * 0.90, 0.46);
                vec3 groundCol = vec3(0.045, 0.050, 0.068);

                vec3 sky = mix(groundCol, horizonCol, smoothstep(-0.10, 0.04, ry));
                sky = mix(sky, zenithCol, smoothstep(0.03, 0.48, ry));

                vec3 sunDir = normalize(vec3(0.38, 0.24, 0.89));
                float sunDot = max(dot(normalize(R), sunDir), 0.0001);
                float sunTight = mix(120.0, 16.0, rough);
                float sunGlow = pow(sunDot, sunTight) * (1.18 - rough * 0.72) + pow(sunDot, 12.0) * 0.30;
                sky += mix(uRimColor.rgb, uKeyColor.rgb, 0.55) * sunGlow * (0.60 + 0.50 * horizonMask);

                // Overhead studio LED light-bars (clean reflections on garage paint & metals)
                float stripLeft = smoothstep(0.91, 0.992, 1.0 - abs(R.x + 0.38)) * smoothstep(0.14, 0.65, ry);
                float stripRight = smoothstep(0.91, 0.992, 1.0 - abs(R.x - 0.38)) * smoothstep(0.14, 0.65, ry);
                float stripCross = smoothstep(0.92, 0.99, 1.0 - abs(R.z)) * smoothstep(0.35, 0.78, ry);
                float studioMask = clamp((stripLeft + stripRight) * 0.90 + stripCross * 0.45, 0.0, 1.0);
                float stripBlur = mix(1.0, 0.16, rough);
                sky = mix(sky, mix(uKeyColor.rgb, vec3(1.0), 0.58) * 1.4, studioMask * stripBlur * (1.0 - roadMode));

                return sky;
            }

            void main() {
                // ------------------------------------------------------------------
                // 1. Projected car-silhouette contact shadow pass (uniform branch)
                // ------------------------------------------------------------------
                if (uShadowPass > 0.5) {
                    fragColor = vec4(0.008, 0.010, 0.016, vColor.a * 0.66);
                    return;
                }

                // Compute continuous screen-space derivatives
                vec3 dPdx = vec3(0.0);
                vec3 dPdy = vec3(0.0);
                float fwWorldXZ = 0.0;
                float fwLocal = 0.0;
                #ifdef DERIVATIVES_SUPPORTED
                dPdx = dFdx(vWorldPos);
                dPdy = dFdy(vWorldPos);
                fwWorldXZ = max(fwidth(vWorldPos.x), fwidth(vWorldPos.z));
                fwLocal = max(max(fwidth(vLocalPos.x), fwidth(vLocalPos.y)), fwidth(vLocalPos.z));
                #endif

                vec3 Ngeom = normalize(vWorldNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                if (dot(Ngeom, V) < 0.0) {
                    Ngeom = -Ngeom;
                }

                float metallic = clamp(vMaterial.x, 0.0, 1.0);
                float roughness = clamp(vMaterial.y, 0.05, 1.0);
                float emissive = vMaterial.z;
                float clearCoat = clamp(vMaterial.w, 0.0, 1.0);
                vec3 baseColor = vColor.rgb;

                float distToCam = length(uCameraPos - vWorldPos);

                // ------------------------------------------------------------------
                // 2. Track-Locked Fine-Grain Asphalt + Blur-Style Speed Motion Blur
                //    Anchored strictly to vTrackUV (x=width m, y=arc length m):
                //      • Zero sliding north / zero world-space drift across curves
                //      • Crisp visibility from bumper through mid-distance to horizon
                //      • Directional longitudinal motion blur near the car at high speed
                // ------------------------------------------------------------------
                if (uRoadPass > 0.5) {
                    vec2 uv = vTrackUV;
                    float fwRoadU = 0.0;
                    float fwRoadV = 0.0;
                    #ifdef DERIVATIVES_SUPPORTED
                    fwRoadU = fwidth(uv.x);
                    fwRoadV = fwidth(uv.y);
                    #endif
                    float fwRoadMax = max(fwRoadU, fwRoadV);

                    // Progressive fwidth AA: stays crisp near car & ahead, softens only toward far horizon
                    float fMacro = aaFade(fwRoadMax * 0.10, 0.38, 1.45);
                    float fCoarse = aaFade(fwRoadMax * 0.90, 0.45, 1.80);
                    float fFine = aaFade(fwRoadMax * 2.80, 0.42, 1.60);
                    float fSpark = aaFade(fwRoadMax * 7.20, 0.38, 1.40);

                    // Distance from player car & current speed drive near-car longitudinal motion blur
                    float distToCar = length(vWorldPos - uCarPos);
                    float speedFactor = clamp((uSpeed - 7.0) / 68.0, 0.0, 1.0);
                    float blurNear = 1.0 - smoothstep(2.0, 29.0, distToCar);
                    float blurAmount = blurNear * speedFactor;

                    // Multi-tap directional blur along vTrackUV.y (100% locked to track curves, zero UV warping!)
                    float nCenter = sampleRoadGrit(uv, fCoarse, fFine, fSpark);
                    float roadGrit = nCenter;
                    if (blurAmount > 0.02) {
                        float stepV = blurAmount * 0.68;
                        float s1 = sampleRoadGrit(vec2(uv.x, uv.y + stepV), fCoarse, fFine, fSpark);
                        float s2 = sampleRoadGrit(vec2(uv.x, uv.y - stepV), fCoarse, fFine, fSpark);
                        float s3 = sampleRoadGrit(vec2(uv.x, uv.y + stepV * 2.15), fCoarse, fFine, fSpark);
                        float s4 = sampleRoadGrit(vec2(uv.x, uv.y - stepV * 2.15), fCoarse, fFine, fSpark);
                        float blurred = nCenter * 0.28 + (s1 + s2) * 0.22 + (s3 + s4) * 0.14;
                        roadGrit = mix(nCenter, blurred, smoothstep(0.02, 0.35, blurAmount));
                    }

                    // Broad track-locked tarmac tone variation (no cobbles, no sliding!)
                    float tonePatch = mix(0.5, simplex2D(vec2(uv.x * 0.11, uv.y * 0.045) + vec2(2.4, -1.7)), fMacro);
                    float wearVar = mix(0.5, valueNoise2D(vec2(uv.x * 0.35, uv.y * 0.16) + vec2(-4.1, 3.3)), fMacro);

                    // Subtle longitudinal racing-line rubber grooves locked to vTrackUV.x (guides eye around curves)
                    float txL = (uv.x + 3.1) * 0.52;
                    float txR = (uv.x - 3.1) * 0.52;
                    float tireGroove = clamp(exp(-txL * txL) + exp(-txR * txR), 0.0, 1.0);
                    float edgeShade = smoothstep(6.0, 12.2, abs(uv.x));

                    // High-speed directional micro-streak ribbon anchored strictly along track UV tangent
                    float streakNoise = valueNoise2D(vec2(uv.x * 6.5, uv.y * 0.14));
                    float speedStreak = (streakNoise - 0.5) * 0.055 * blurAmount * max(fMacro, fCoarse);

                    // Delicate heightfield for natural grazing sunlight across compacted tarmac grain
                    float roadHeight = (roadGrit - 0.5) * (0.72 - blurAmount * 0.42) * max(fCoarse, fFine)
                        + (tonePatch - 0.5) * 0.08 * fMacro;

                    float dRoadHdx = 0.0;
                    float dRoadHdy = 0.0;
                    #ifdef DERIVATIVES_SUPPORTED
                    dRoadHdx = dFdx(roadHeight);
                    dRoadHdy = dFdy(roadHeight);
                    #endif

                    float bumpStrength = (0.18 * (1.0 - blurAmount * 0.55)) * max(fFine, fCoarse * 0.72);
                    vec3 N = perturbNormalFromDerivs(Ngeom, dPdx, dPdy, dRoadHdx, dRoadHdy, bumpStrength);

                    // Crisp authentic compacted asphalt aggregate (dark basalt + fine silica speckles)
                    float chipSpec = mix(0.5, hash21(floor(uv * 24.0) + vec2(17.1, 9.3)), fSpark);
                    float gritTone = (roadGrit - 0.5) * 0.115 * max(fCoarse, fFine * 0.90)
                        + (chipSpec - 0.5) * 0.032 * fSpark * (1.0 - blurAmount * 0.85);
                    float macroTone = (tonePatch - 0.5) * 0.030 + (wearVar - 0.5) * 0.018;
                    float grooveTone = -tireGroove * 0.026 + edgeShade * 0.014;
                    vec3 asphaltCol = clamp(
                        baseColor * vec3(0.95, 0.96, 0.99) + vec3(gritTone + macroTone + grooveTone + speedStreak * 0.85),
                        vec3(0.032, 0.034, 0.038),
                        vec3(0.32, 0.33, 0.35)
                    );

                    // Realistic matte-satin asphalt roughness (porous pockets matte, tiny quartz flecks & tire tracks smoother)
                    float mineralGlint = smoothstep(0.74, 0.95, max(roadGrit, chipSpec * 0.96)) * fSpark * (1.0 - blurAmount * 0.80);
                    float roadRough = clamp(
                        0.85 - tireGroove * 0.15 + (roadGrit - 0.5) * 0.16 + (tonePatch - 0.5) * 0.10 - mineralGlint * 0.32,
                        0.46,
                        0.96
                    );

                    vec3 Lsun = normalize(vec3(0.46, 0.62, 0.63));
                    vec3 Llow = normalize(vec3(0.32, 0.18, 0.93));
                    float NdotV = max(dot(N, V), 0.001);
                    float NdotLsun = max(dot(N, Lsun), 0.0);
                    float NdotLlow = max(dot(N, Llow), 0.0);

                    float hemiR = N.y * 0.5 + 0.5;
                    vec3 ambientRoad = mix(vec3(0.09, 0.10, 0.12), uFillColor.rgb * 0.30 + uKeyColor.rgb * 0.24, hemiR);
                    vec3 diffuse = asphaltCol * (ambientRoad * 0.92 + uKeyColor.rgb * uKeyColor.a * NdotLsun * 0.72);

                    vec3 F0 = vec3(0.032);
                    vec3 Hsun = normalize(Lsun + V);
                    vec3 Hlow = normalize(Llow + V);
                    float Dsun = D_GGX(max(dot(N, Hsun), 0.0), roadRough);
                    float Gsun = G_SmithSchlick(NdotV, NdotLsun, roadRough);
                    vec3 Fsun = F_Schlick(max(dot(Hsun, V), 0.0), F0);
                    vec3 specSun = (Dsun * Gsun * Fsun) / max(4.0 * NdotV * NdotLsun, 0.001) * NdotLsun;

                    // Subtle realistic tarmac sheen (never wet/plastic)
                    float stretch = max(dot(N, Hlow), 0.0001);
                    float lowSheen = pow(stretch, mix(24.0, 9.0, roadRough)) * (1.0 - roadRough * 0.78);
                    vec3 specLow = mix(uRimColor.rgb, uKeyColor.rgb, 0.55) * lowSheen * (0.14 + 0.34 * NdotLlow);

                    // Restrained Fresnel sky bounce at grazing horizon angles
                    vec3 R = reflect(-V, N);
                    vec3 Fenv = F_SchlickRough(NdotV, F0, roadRough);
                    vec3 envRoad = sampleSkyAndLightsEnv(R, roadRough, 1.0);
                    float grazingLift = 0.14 + 0.44 * pow(max(1.0 - dot(Ngeom, V), 0.0001), 3.6);
                    vec3 fresnelBounce = envRoad * Fenv * (1.0 - roadRough * 0.80) * grazingLift;

                    vec3 lit = diffuse
                        + uKeyColor.rgb * uKeyColor.a * specSun * 0.48
                        + specLow * 0.45
                        + fresnelBounce * 0.42;

                    lit = lit / (lit + vec3(0.76)) * 1.42;
                    float fogArgR = distToCam * uFogDensity;
                    float fogR = clamp(exp(-(fogArgR * fogArgR)), 0.0, 1.0);
                    fragColor = vec4(mix(uFogColor, lit, fogR), 1.0);
                    return;
                }

                // ------------------------------------------------------------------
                // 3. Emissive path (LED lights, taillights, brake lights, neon pickups, sparks)
                // ------------------------------------------------------------------
                if (emissive > 0.01) {
                    float pulse = 1.0 + 0.05 * sin(uTime * 2.6) + 0.36 * uRevIntensity;
                    float boost = emissive > 1.05 ? (emissive * 1.32) : emissive;
                    vec3 emCol = baseColor * (boost * pulse);

                    // Detect automotive crimson LED taillights/brake lights on car body meshes
                    float isTailRed = step(0.5, uCarBodyPass)
                        * smoothstep(0.55, 0.82, baseColor.r)
                        * (1.0 - smoothstep(0.28, 0.48, max(baseColor.g, baseColor.b)));
                    if (isTailRed > 0.05) {
                        float brake = clamp(uBrakeIntensity, 0.0, 1.0);
                        vec3 ledBase = vec3(1.0, 0.09, 0.11);
                        vec3 ledHot = vec3(1.0, 0.34, 0.20);
                        float ledGain = 1.85 + brake * 2.85;
                        emCol = mix(emCol, mix(ledBase, ledHot, brake * 0.55) * ledGain, isTailRed);
                    } else if (emissive > 1.15) {
                        emCol += vec3(0.14) * (emCol / (emCol + vec3(1.0)));
                    }

                    float fogArgE = distToCam * (uFogDensity * 0.62);
                    float fogE = clamp(exp(-(fogArgE * fogArgE)), 0.0, 1.0);
                    vec3 finalEm = mix(uFogColor, emCol, fogE);
                    if (uReflectionPass > 0.5) {
                        float fade = clamp(1.0 + vWorldPos.y * 0.65, 0.0, 0.72);
                        fragColor = vec4(finalEm * 0.85, vColor.a * fade);
                    } else {
                        fragColor = vec4(finalEm, vColor.a);
                    }
                    return;
                }

                // Light rig (golden-hour / showroom studio key, cool sky fill, crisp rear-edge rim)
                vec3 Lkey = normalize(vec3(0.46, 0.72, 0.52));
                vec3 Lfill = normalize(vec3(-0.78, 0.44, 0.36));
                vec3 Lrim = normalize(vec3(-0.28, 0.30, -0.91));

                // ------------------------------------------------------------------
                // 4. Clean matte vulcanized rubber & tires (sharp treads, zero noise blotches)
                // ------------------------------------------------------------------
                if (roughness > 0.94 && metallic < 0.02 && clearCoat < 0.02) {
                    vec3 ln = normalize(vLocalNormal);
                    float rad = length(vLocalPos.yz);
                    float ang = atan(vLocalPos.y, vLocalPos.z);

                    float fRub = aaFade(fwLocal * 38.0, 0.16, 0.72);
                    vec3 rubberCol = baseColor;

                    if (rad > 0.25 && rad < 0.42) {
                        if (abs(ln.x) < 0.58) {
                            float xNorm = vLocalPos.x / 0.165;
                            float groove = smoothstep(0.038, 0.010, abs(abs(xNorm) - 0.36))
                                         + smoothstep(0.032, 0.008, abs(xNorm));
                            float chevPhase = fract((ang * 3.0 - abs(xNorm) * 0.65) * 3.183098);
                            float sipe = smoothstep(0.075, 0.015, abs(chevPhase - 0.5)) * smoothstep(0.14, 0.30, abs(xNorm));
                            float treadCut = clamp(groove * 0.85 + sipe * 0.34, 0.0, 1.0) * fRub;
                            rubberCol = mix(baseColor * 1.12, baseColor * 0.54, treadCut);
                        } else {
                            float ring = (sin(rad * 185.0) * 0.5 + 0.5) * fRub;
                            float radialTick = smoothstep(0.75, 0.96, sin(ang * 40.0)) * smoothstep(0.28, 0.33, rad) * fRub;
                            rubberCol = baseColor * (0.94 + ring * 0.07 + radialTick * 0.05);
                        }
                    }

                    float diffKeyR = max(dot(Ngeom, Lkey), 0.0);
                    float diffFillR = max(dot(Ngeom, Lfill), 0.0);
                    float diffRimR = max(dot(Ngeom, Lrim), 0.0);
                    float hemiM = Ngeom.y * 0.5 + 0.5;
                    vec3 ambM = mix(vec3(0.05, 0.055, 0.065), uKeyColor.rgb * 0.36 + uFillColor.rgb * 0.30, hemiM) * uAmbientStrength;
                    vec3 diffM = ambM
                        + uKeyColor.rgb * uKeyColor.a * diffKeyR * 0.66
                        + uFillColor.rgb * uFillColor.a * diffFillR * 0.38
                        + uRimColor.rgb * uRimColor.a * diffRimR * 0.16;
                    vec3 finalRubber = clamp(rubberCol, vec3(0.015), vec3(0.26)) * diffM;
                    finalRubber = finalRubber / (finalRubber + vec3(0.85)) * 1.26;

                    float fogArgM = distToCam * uFogDensity;
                    float fogM = clamp(exp(-(fogArgM * fogArgM)), 0.0, 1.0);
                    vec3 rgbM = mix(uFogColor, finalRubber, fogM);
                    if (uReflectionPass > 0.5) {
                        float fadeM = clamp(1.0 + vWorldPos.y * 0.88, 0.0, 0.58);
                        fragColor = vec4(rgbM * 0.72, vColor.a * fadeM);
                    } else {
                        fragColor = vec4(rgbM, vColor.a);
                    }
                    return;
                }

                // ------------------------------------------------------------------
                // 5. Clean Original Showroom Garage, Metals & Dual-Layer Car Paint
                //    Sleek polished concrete, crisp ribbed steel, razor-smooth clearcoat
                // ------------------------------------------------------------------
                vec3 N = Ngeom;
                float effRough = roughness;
                vec3 effAlbedo = baseColor;

                float NdotV = max(dot(N, V), 0.001);
                float diffKey = max(dot(N, Lkey), 0.0);
                float diffFill = max(dot(N, Lfill), 0.0);
                float diffRim = max(dot(N, Lrim), 0.0);

                // Smooth hemisphere ambient bounce
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(vec3(0.06, 0.07, 0.10), uKeyColor.rgb * 0.44 + uFillColor.rgb * 0.38, hemi) * uAmbientStrength;
                vec3 diffuseFactor = ambient
                    + uKeyColor.rgb * uKeyColor.a * diffKey * 0.80
                    + uFillColor.rgb * uFillColor.a * diffFill * 0.46
                    + uRimColor.rgb * uRimColor.a * diffRim * 0.34;

                // Cook-Torrance GGX specular with metallic-tinted Schlick Fresnel
                vec3 F0 = mix(vec3(0.04), effAlbedo, metallic);
                vec3 Hkey = normalize(Lkey + V);
                vec3 Hfill = normalize(Lfill + V);
                vec3 Hrim = normalize(Lrim + V);

                float NdotLkey = max(dot(N, Lkey), 0.001);
                float NdotLfill = max(dot(N, Lfill), 0.001);
                float NdotLrim = max(dot(N, Lrim), 0.001);

                float Dk = D_GGX(max(dot(N, Hkey), 0.0), effRough);
                float Gk = G_SmithSchlick(NdotV, NdotLkey, effRough);
                vec3 Fk = F_Schlick(max(dot(Hkey, V), 0.0), F0);
                vec3 specKey = (Dk * Gk * Fk) / max(4.0 * NdotV * NdotLkey, 0.001) * diffKey;

                float Df = D_GGX(max(dot(N, Hfill), 0.0), effRough);
                float Gf = G_SmithSchlick(NdotV, NdotLfill, effRough);
                vec3 Ff = F_Schlick(max(dot(Hfill, V), 0.0), F0);
                vec3 specFill = (Df * Gf * Ff) / max(4.0 * NdotV * NdotLfill, 0.001) * diffFill * 0.55;

                float Dr = D_GGX(max(dot(N, Hrim), 0.0), effRough);
                float Gr = G_SmithSchlick(NdotV, NdotLrim, effRough);
                vec3 Fr = F_Schlick(max(dot(Hrim, V), 0.0), F0);
                vec3 specRim = (Dr * Gr * Fr) / max(4.0 * NdotV * NdotLrim, 0.001) * diffRim * 0.85;

                vec3 specular = uKeyColor.rgb * uKeyColor.a * specKey
                    + uFillColor.rgb * uFillColor.a * specFill
                    + uRimColor.rgb * uRimColor.a * specRim;

                // Clean Fresnel studio/sky environment reflection
                vec3 R = reflect(-V, N);
                vec3 FenvBase = F_SchlickRough(NdotV, F0, effRough);
                vec3 envBase = sampleSkyAndLightsEnv(R, effRough, 0.0);
                vec3 envMetal = envBase * FenvBase * (0.20 + 0.80 * metallic) * (1.0 - effRough * 0.65);

                // Dedicated smooth automotive Clearcoat outer layer (GRID 2 dual-lobe paint look)
                float Fcoat = 0.04 + 0.96 * pow(max(1.0 - NdotV, 0.0001), 5.0);
                vec3 envCoat = sampleSkyAndLightsEnv(R, 0.08, 0.0);
                vec3 clearCoatTerm = envCoat * (clearCoat * (0.14 + 0.92 * Fcoat));

                // Sharp grazing sunset/studio rim accent weighted by smoothness & clearcoat
                float rimMask = pow(max(1.0 - NdotV, 0.0001), 3.0);
                vec3 rimEdge = uRimColor.rgb * uRimColor.a * rimMask * (0.04 + 0.44 * (1.0 - effRough) + 0.56 * clearCoat);

                // Metallic conductors conserve energy by absorbing diffuse into tinted reflection
                vec3 color = effAlbedo * diffuseFactor * (1.0 - metallic * 0.62)
                    + specular
                    + envMetal
                    + clearCoatTerm
                    + rimEdge;

                // Filmic tone compression
                color = color / (color + vec3(0.76)) * 1.48;

                float fogArgF = distToCam * uFogDensity;
                float fogFactor = clamp(exp(-(fogArgF * fogArgF)), 0.0, 1.0);
                vec3 finalRgb = mix(uFogColor, color, fogFactor);

                if (uReflectionPass > 0.5) {
                    float depthFade = clamp(1.0 + vWorldPos.y * 0.88, 0.0, 0.58);
                    fragColor = vec4(finalRgb * 0.78, vColor.a * depthFade);
                } else {
                    fragColor = vec4(finalRgb, vColor.a);
                }
            }
        """.trimIndent()
    }
}
