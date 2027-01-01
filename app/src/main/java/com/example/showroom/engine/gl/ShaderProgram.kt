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
    var uBrakePos0 = -1
    var uBrakePos1 = -1
    var uBrakePos2 = -1
    var uBrakePos3 = -1
    var uBrakeFwd0 = -1
    var uBrakeFwd1 = -1
    var uBrakeFwd2 = -1
    var uBrakeFwd3 = -1
    var uNitroActive = -1
    var uHeadlightStrength = -1
    var uVfxMode = -1
    var uVfxParams = -1
    var uVfxColor = -1
    var uVfxColor2 = -1
    var uVfxTex = -1
    var uSkyPass = -1
    var uSunDir = -1
    var uWeatherParams = -1
    var uHorizonColor = -1
    var uZenithColor = -1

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
        uBrakePos0 = GLES20.glGetUniformLocation(program, "uBrakePos0")
        uBrakePos1 = GLES20.glGetUniformLocation(program, "uBrakePos1")
        uBrakePos2 = GLES20.glGetUniformLocation(program, "uBrakePos2")
        uBrakePos3 = GLES20.glGetUniformLocation(program, "uBrakePos3")
        uBrakeFwd0 = GLES20.glGetUniformLocation(program, "uBrakeFwd0")
        uBrakeFwd1 = GLES20.glGetUniformLocation(program, "uBrakeFwd1")
        uBrakeFwd2 = GLES20.glGetUniformLocation(program, "uBrakeFwd2")
        uBrakeFwd3 = GLES20.glGetUniformLocation(program, "uBrakeFwd3")
        uNitroActive = GLES20.glGetUniformLocation(program, "uNitroActive")
        uHeadlightStrength = GLES20.glGetUniformLocation(program, "uHeadlightStrength")
        uVfxMode = GLES20.glGetUniformLocation(program, "uVfxMode")
        uVfxParams = GLES20.glGetUniformLocation(program, "uVfxParams")
        uVfxColor = GLES20.glGetUniformLocation(program, "uVfxColor")
        uVfxColor2 = GLES20.glGetUniformLocation(program, "uVfxColor2")
        uVfxTex = GLES20.glGetUniformLocation(program, "uVfxTex")
        uSkyPass = GLES20.glGetUniformLocation(program, "uSkyPass")
        uSunDir = GLES20.glGetUniformLocation(program, "uSunDir")
        uWeatherParams = GLES20.glGetUniformLocation(program, "uWeatherParams")
        uHorizonColor = GLES20.glGetUniformLocation(program, "uHorizonColor")
        uZenithColor = GLES20.glGetUniformLocation(program, "uZenithColor")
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
            .replace("texture(", "texture2D(")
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
            uniform vec4 uBrakePos0;       // xyz=worldPos, w=brake light intensity (0..1)
            uniform vec4 uBrakePos1;
            uniform vec4 uBrakePos2;
            uniform vec4 uBrakePos3;
            uniform vec2 uBrakeFwd0;       // normalized XZ forward vector
            uniform vec2 uBrakeFwd1;
            uniform vec2 uBrakeFwd2;
            uniform vec2 uBrakeFwd3;
            uniform float uNitroActive;    // 1.0 when player Nitro is active
            uniform float uHeadlightStrength; // 1.0 on night/dusk tracks or inside tunnels
            uniform float uVfxMode;        // 0=scene, 1..10=procedural volumetric VFX pass
            uniform vec4 uVfxParams;       // x=age01, y=seed, z=intensity, w=extra
            uniform vec4 uVfxColor;        // primary RGB + alpha
            uniform vec4 uVfxColor2;       // secondary RGB + alpha
            uniform sampler2D uVfxTex;     // Mode 11: exact textured neon power-up badge
            uniform float uSkyPass;        // 1.0 for procedural sky dome (sun, moon, stars, clouds)
            uniform vec3 uSunDir;          // normalized world direction to sun/moon
            uniform vec4 uWeatherParams;   // x=rainIntensity, y=isNight, z=cloudCoverage, w=wetness
            uniform vec3 uHorizonColor;
            uniform vec3 uZenithColor;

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
                vec3 p3 = fract(vec3(p.xyx) * 0.1031);
                p3 += dot(p3, p3.yzx + 33.33);
                return fract((p3.x + p3.y) * p3.z);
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

            // Fast inline integer-power helpers (4x faster than pow() on mobile GPUs)
            float pow2(float x) { return x * x; }
            float pow3(float x) { return x * x * x; }
            float pow4(float x) { float x2 = x * x; return x2 * x2; }
            float pow5(float x) { float x2 = x * x; return x2 * x2 * x; }
            float pow8(float x) { float x2 = x * x; float x4 = x2 * x2; return x4 * x4; }
            float pow16(float x) { float x2 = x * x; float x4 = x2 * x2; float x8 = x4 * x4; return x8 * x8; }

            vec3 F_Schlick(float cosTheta, vec3 F0) {
                float om = clamp(1.0 - cosTheta, 0.0, 1.0);
                return F0 + (1.0 - F0) * pow5(om);
            }

            vec3 F_SchlickRough(float cosTheta, vec3 F0, float rough) {
                float om = clamp(1.0 - cosTheta, 0.0, 1.0);
                return F0 + (max(vec3(1.0 - rough), F0) - F0) * pow5(om);
            }

            // --- High-contrast sky, horizon, sun/moon & studio environment reflection ---
            vec3 sampleSkyAndLightsEnv(vec3 R, float rough, float roadMode) {
                vec3 Rn = normalize(R);
                float ry = Rn.y;
                float horizonMask = smoothstep(0.28, -0.02, abs(ry - 0.02));
                float isNight = uWeatherParams.y;
                float rainAmt = uWeatherParams.x;

                vec3 zenithCol = uZenithColor;
                vec3 horizonCol = uHorizonColor;
                if (dot(zenithCol, zenithCol) < 0.0001) {
                    zenithCol = mix(uFillColor.rgb * 0.56, vec3(0.11, 0.22, 0.42), 0.58);
                }
                if (dot(horizonCol, horizonCol) < 0.0001) {
                    horizonCol = mix(uRimColor.rgb * 1.18, uKeyColor.rgb * 1.02, 0.50);
                }
                vec3 lowerSkyCol = mix(vec3(0.10, 0.13, 0.20), horizonCol * 0.55, 0.48);
                vec3 groundCol = mix(vec3(0.036, 0.044, 0.062), zenithCol * 0.28, isNight);

                vec3 sky = mix(groundCol, lowerSkyCol, smoothstep(-0.22, -0.02, ry));
                sky = mix(sky, horizonCol, smoothstep(-0.04, 0.06, ry));
                sky = mix(sky, zenithCol, smoothstep(0.05, 0.48, ry));

                // Drifting cloud reflection silhouette band across car bodywork & wet asphalt
                if (ry > 0.02) {
                    vec2 envUv = Rn.xz / (ry + 0.22) * 1.15 + vec2(uTime * 0.018, uTime * 0.009);
                    float cN = valueNoise2D(envUv);
                    float cMask = smoothstep(0.46 - uWeatherParams.z * 0.18, 0.82, cN) * smoothstep(0.02, 0.14, ry);
                    vec3 cCol = mix(
                        mix(vec3(0.95, 0.96, 1.0), uKeyColor.rgb, 0.32),
                        mix(vec3(0.18, 0.28, 0.48), uRimColor.rgb * 0.65, 0.30),
                        max(isNight, rainAmt * 0.70)
                    );
                    sky = mix(sky, cCol, cMask * (0.50 - rough * 0.24));
                }

                // True sun/moon specular lobe synced with the visible celestial disc in the sky!
                vec3 sDir = dot(uSunDir, uSunDir) > 0.001 ? normalize(uSunDir) : normalize(vec3(0.38, 0.26, 0.89));
                float sunDot = max(dot(Rn, sDir), 0.0);
                float sunTight = mix(190.0, 22.0, rough);
                float sunCore = pow(max(sunDot, 0.0001), sunTight) * (1.75 - rough * 0.92);
                float sunWide = (pow8(sunDot) * sunDot) * 0.40 * (1.0 - rainAmt * 0.55);
                vec3 sunTint = isNight > 0.5
                    ? mix(vec3(0.68, 0.86, 1.0), uKeyColor.rgb, 0.35)
                    : mix(uRimColor.rgb, vec3(1.0, 0.97, 0.88), 0.52);
                sky += sunTint * (sunCore + sunWide) * (0.68 + 0.62 * horizonMask) * (1.0 - rainAmt * 0.42);

                // Overhead studio LED ribbons (only when NOT rendering a race road reflection)
                float stripLeft = smoothstep(0.90, 0.992, 1.0 - abs(Rn.x + 0.38)) * smoothstep(0.12, 0.64, ry);
                float stripRight = smoothstep(0.90, 0.992, 1.0 - abs(Rn.x - 0.38)) * smoothstep(0.12, 0.64, ry);
                float stripCross = smoothstep(0.91, 0.99, 1.0 - abs(Rn.z)) * smoothstep(0.30, 0.76, ry);
                float studioMask = clamp((stripLeft + stripRight) * 0.85 + stripCross * 0.44, 0.0, 1.0);
                float stripBlur = mix(1.0, 0.18, rough);
                float outdoorAtten = 1.0 - smoothstep(0.05, 0.35, length(uHorizonColor));
                sky = mix(sky, mix(uKeyColor.rgb, vec3(1.0), 0.64) * 1.48, studioMask * stripBlur * (1.0 - roadMode) * max(outdoorAtten, 0.28));

                return sky;
            }

            // --- Procedural Sky Dome: Sun + Corona, Moon + Stars, Neon Horizon & Drifting Clouds ---
            vec3 evalProceduralSky(vec3 dir) {
                vec3 d = normalize(dir);
                float dy = d.y;
                float rainAmt = clamp(uWeatherParams.x, 0.0, 1.0);
                float isNight = clamp(uWeatherParams.y, 0.0, 1.0);
                float coverage = clamp(uWeatherParams.z, 0.0, 1.0);
                vec3 sDir = dot(uSunDir, uSunDir) > 0.001 ? normalize(uSunDir) : normalize(vec3(0.38, 0.26, 0.89));

                // Smooth analytic Rayleigh-style atmospheric gradient (zero triangle-ring seams!)
                float hFactor = smoothstep(-0.08, 0.58, max(dy, -0.08));
                vec3 midSky = mix(uHorizonColor, uZenithColor, 0.42);
                vec3 baseSky = mix(uHorizonColor, midSky, smoothstep(-0.02, 0.22, max(dy, -0.02)));
                baseSky = mix(baseSky, uZenithColor, smoothstep(0.16, 0.78, max(dy, 0.0)));

                // Below-horizon soft atmospheric haze so dips/bridges never expose a harsh seam
                vec3 groundHaze = mix(uHorizonColor * 0.72, uZenithColor * 0.45, smoothstep(-0.02, -0.35, dy));
                vec3 col = mix(groundHaze, baseSky, smoothstep(-0.09, 0.02, dy));

                // Sun / Moon alignment
                float cosS = max(dot(d, sDir), 0.0);
                float horizonGlow = exp(-abs(dy) * 7.5);
                float cosS16 = pow16(cosS);
                float cosS32 = cosS16 * cosS16;

                if (isNight < 0.5) {
                    // Warm Mie forward-scattering glow sweeping across the sky around the sun
                    float mieBroad = pow4(cosS) * 0.42 * (1.0 - rainAmt * 0.72);
                    float mieTight = (cosS16 * pow8(cosS) * pow4(cosS)) * 0.68 * (1.0 - rainAmt * 0.78);
                    vec3 sunTint = mix(vec3(1.0, 0.96, 0.84), uKeyColor.rgb, 0.35);
                    col += sunTint * (mieBroad + mieTight) * smoothstep(-0.08, 0.05, dy);

                    // Crisp glowing sun disc + bright corona ring right above the horizon
                    float sunDisc = smoothstep(0.9968, 0.9986, cosS) * (1.0 - rainAmt * 0.88);
                    float sunHalo = (pow4(cosS32) * cosS32) * 1.15 * (1.0 - rainAmt * 0.82);
                    col += mix(uRimColor.rgb, vec3(1.0, 0.98, 0.90), 0.55) * sunHalo * smoothstep(-0.04, 0.04, dy);
                    col += vec3(1.35, 1.24, 1.02) * sunDisc * smoothstep(-0.02, 0.02, dy);

                    // Extra cheerful golden horizon shimmer
                    col += mix(uHorizonColor, uKeyColor.rgb, 0.50) * horizonGlow * (0.18 + 0.22 * pow2(cosS)) * (1.0 - rainAmt * 0.70);
                } else {
                    // Twinkling starfield across upper night dome (fast cell hash)
                    if (dy > 0.03) {
                        vec2 starUv = d.xz / (dy + 0.14) * 28.0;
                        vec2 cell = floor(starUv);
                        vec2 f = fract(starUv) - 0.5;
                        float h = hash21(cell);
                        if (h > 0.945) {
                            vec2 off = (hash22(cell + 13.7) - 0.5) * 0.62;
                            float dist2 = dot(f - off, f - off);
                            float twinkle = 0.68 + 0.32 * sin(uTime * (2.2 + h * 5.0) + h * 57.0);
                            float star = exp(-dist2 * 95.0) * twinkle * smoothstep(0.03, 0.22, dy) * (1.0 - rainAmt * 0.68);
                            vec3 starTint = mix(vec3(0.80, 0.90, 1.0), vec3(1.0, 0.92, 0.78), fract(h * 19.3));
                            col += starTint * star * 1.35;
                        }
                    }

                    // Exciting city neon horizon glow band (cyan / electric blue / warm amber pulse)
                    float azim = atan(d.x, d.z);
                    float cityWave = 0.5 + 0.5 * sin(azim * 3.0 + 0.8) * cos(azim * 2.0 - 0.4);
                    vec3 neonBand = mix(vec3(0.04, 0.52, 0.92), vec3(0.95, 0.36, 0.22), cityWave * 0.55);
                    col += neonBand * horizonGlow * 0.38;

                    // Luminous moon disc + soft lunar shading + silver atmospheric halo
                    float moonDisc = smoothstep(0.9974, 0.9986, cosS);
                    float moonHalo = (cosS32 * pow8(cosS) * pow2(cosS)) * 0.48 + (pow4(cosS32) * cosS32) * 0.85;
                    float crater = 0.86 + 0.14 * valueNoise2D(d.xy * 65.0 + vec2(3.1, 7.2));
                    col += vec3(0.55, 0.80, 1.0) * moonHalo * smoothstep(-0.04, 0.04, dy) * (1.0 - rainAmt * 0.45);
                    col += vec3(0.95, 0.98, 1.05) * crater * moonDisc * 1.25 * smoothstep(-0.02, 0.02, dy);
                }

                // Drifting 2-octave rotated domain-warped cloud deck (zero grid-patch artifacts!)
                if (dy > 0.015) {
                    float projScale = 1.65 / (dy + 0.26);
                    mat2 cloudRot = mat2(0.80, -0.60, 0.60, 0.80);
                    vec2 cloudUv = d.xz * projScale + vec2(uTime * 0.022, uTime * 0.010);
                    float c1 = valueNoise2D(cloudUv);
                    vec2 cloudUv2 = cloudRot * (cloudUv * 2.15 + vec2(c1 * 0.55, -c1 * 0.42)) + vec2(-uTime * 0.012, 4.7);
                    float c2 = valueNoise2D(cloudUv2);
                    float cloudShape = c1 * 0.64 + c2 * 0.36;
                    float threshold = mix(0.68, 0.32, coverage);
                    float cloudAlpha = smoothstep(threshold, threshold + 0.28, cloudShape);

                    // Fade smoothly near horizon so clouds merge seamlessly with aerial haze
                    cloudAlpha *= smoothstep(0.015, 0.16, dy);
                    float lightRim = smoothstep(0.35, 0.82, c2) * 0.45 + 0.55;
                    float sunEdge = pow3(cosS);

                    vec3 cloudBase;
                    vec3 cloudLit;
                    if (isNight < 0.5) {
                        vec3 stormUnder = vec3(0.24, 0.30, 0.36);
                        vec3 brightUnder = mix(uHorizonColor, vec3(0.86, 0.91, 0.98), 0.52);
                        cloudBase = mix(brightUnder, stormUnder, rainAmt * 0.85);
                        cloudLit = mix(vec3(1.0, 0.98, 0.94), uKeyColor.rgb * 1.08, 0.38);
                        cloudLit = mix(cloudLit, vec3(0.66, 0.74, 0.78), rainAmt * 0.75);
                        cloudLit += uRimColor.rgb * sunEdge * 0.42 * (1.0 - rainAmt * 0.65);
                    } else {
                        cloudBase = vec3(0.05, 0.09, 0.18);
                        cloudLit = mix(vec3(0.18, 0.36, 0.64), vec3(0.85, 0.42, 0.32), horizonGlow * 0.55);
                        cloudLit += vec3(0.35, 0.65, 0.95) * sunEdge * 0.30;
                    }

                    vec3 finalCloud = mix(cloudBase, cloudLit, lightRim * (0.45 + 0.55 * hFactor));
                    // Subtle backlit cloud glow when passing in front of the sun/moon
                    float backlit = smoothstep(0.95, 0.998, cosS) * (1.0 - rainAmt * 0.65);
                    finalCloud += mix(uKeyColor.rgb, vec3(1.0), 0.4) * backlit * 0.35;
                    col = mix(col, finalCloud, cloudAlpha * mix(0.76, 0.90, rainAmt));
                }

                // Gentle horizon fog blend on far sky edge for seamless terrain transition
                col = mix(uFogColor, col, smoothstep(-0.08, 0.08, dy));
                // Subtle soft compression so sun corona never harshly clips
                return col / (col + vec3(1.15)) * 1.92;
            }

            // --- Subtle, realistic twin-taillight illumination projected onto asphalt when braking ---
            vec3 evalBrakeSpillForCar(
                vec3 fragPos,
                vec3 N,
                vec3 V,
                float roadRough,
                vec4 carData,
                vec2 carFwd
            ) {
                float strength = carData.w;
                if (strength <= 0.01) return vec3(0.0);
                float dy = abs(fragPos.y - carData.y);
                if (dy > 2.6) return vec3(0.0);
                vec2 rel = fragPos.xz - carData.xz;
                float alongRear = -dot(rel, carFwd);
                if (alongRear < 0.7 || alongRear > 6.8) return vec3(0.0);
                vec2 right = vec2(-carFwd.y, carFwd.x);
                float lat = dot(rel, right);
                if (abs(lat) > 3.4) return vec3(0.0);

                vec3 carBase = carData.xyz;
                vec2 lampPosXZ_L = carBase.xz - carFwd * 2.15 - right * 0.60;
                vec2 lampPosXZ_R = carBase.xz - carFwd * 2.15 + right * 0.60;
                vec3 pL = vec3(lampPosXZ_L.x, carBase.y + 0.66, lampPosXZ_L.y);
                vec3 pR = vec3(lampPosXZ_R.x, carBase.y + 0.66, lampPosXZ_R.y);

                vec3 vL = pL - fragPos;
                vec3 vR = pR - fragPos;
                float dL2 = dot(vL, vL) + 0.75;
                float dR2 = dot(vR, vR) + 0.75;
                vec3 lDirL = normalize(vL);
                vec3 lDirR = normalize(vR);

                float rearCone = smoothstep(0.65, 1.85, alongRear) * (1.0 - smoothstep(3.2, 6.8, alongRear));
                float attL = (1.0 / dL2) * rearCone;
                float attR = (1.0 / dR2) * rearCone;
                float ndlL = max(dot(N, lDirL), 0.0);
                float ndlR = max(dot(N, lDirR), 0.0);

                vec3 hL = normalize(lDirL + V);
                vec3 hR = normalize(lDirR + V);
                float shininess = mix(38.0, 12.0, roadRough);
                float specL = pow(max(dot(N, hL), 0.0001), shininess) * (1.0 - roadRough * 0.72);
                float specR = pow(max(dot(N, hR), 0.0001), shininess) * (1.0 - roadRough * 0.72);

                vec3 ruby = vec3(0.95, 0.06, 0.07);
                vec3 hotCoral = vec3(1.0, 0.20, 0.12);
                float diffSum = attL * ndlL + attR * ndlR;
                float specSum = attL * specL + attR * specR;
                return (ruby * diffSum * 0.28 + hotCoral * specSum * 0.42) * strength;
            }

            // --- Dual warm-halogen to crisp-xenon headlight cones (natural balanced automotive throw) ---
            vec3 evalHeadlightBeamForCar(
                vec3 fragPos,
                vec3 N,
                float surfRough,
                vec4 carData,
                vec2 carFwd,
                float globalStrength
            ) {
                if (globalStrength <= 0.05 || carData.y < -500.0) return vec3(0.0);
                float fwdLen = length(carFwd);
                if (fwdLen < 0.05) return vec3(0.0);
                vec2 f = carFwd / fwdLen;
                vec2 rel = fragPos.xz - carData.xz;
                float alongFwd = dot(rel, f);
                if (alongFwd < 1.2 || alongFwd > 52.0) return vec3(0.0);
                float maxDy = min(2.4 + alongFwd * 0.26, 5.8);
                float dy = abs(fragPos.y - (carData.y + 0.50));
                if (dy > maxDy) return vec3(0.0);

                vec2 right = vec2(-f.y, f.x);
                float lat = dot(rel, right);
                float spread = 0.62 + alongFwd * 0.145;
                if (abs(lat) > spread * 2.0 + 1.4) return vec3(0.0);

                float latL = lat + 0.64;
                float latR = lat - 0.64;
                float beamW = 0.48 + alongFwd * 0.125;
                float coneL = exp(-(latL * latL) / (beamW * beamW));
                float coneR = exp(-(latR * latR) / (beamW * beamW));
                float dualCone = min(coneL + coneR * 0.94, 1.15);

                float nearFade = smoothstep(1.2, 4.2, alongFwd);
                float farFade = 1.0 - smoothstep(20.0, 52.0, alongFwd);
                float distFall = 1.0 / (1.0 + alongFwd * 0.064 + alongFwd * alongFwd * 0.0020);
                float elevFade = 1.0 - smoothstep(maxDy * 0.56, maxDy, dy);
                float horizAlign = smoothstep(0.12, 0.45, fwdLen);
                float beam = dualCone * nearFade * farFade * distFall * elevFade * horizAlign * globalStrength;
                if (beam <= 0.003) return vec3(0.0);

                vec3 lampOrigin = vec3(carData.x + f.x * 1.9, carData.y + 0.58, carData.z + f.y * 1.9);
                vec3 toLamp = normalize(lampOrigin - fragPos);
                float facing = max(dot(N, toLamp), 0.0);
                float roadBounce = 0.50 + 0.50 * max(N.y, 0.0);
                float wrap = max(facing * 0.78 + 0.12, roadBounce * 0.72);

                float sheenBoost = mix(1.18, 0.90, surfRough);
                vec3 xenon = mix(vec3(1.0, 0.93, 0.78), vec3(0.94, 0.97, 1.0), smoothstep(3.0, 18.0, alongFwd) * 0.35);
                return xenon * (beam * wrap * sheenBoost * 0.94);
            }

            // --- Procedural FBM & SDF helpers for AAA volumetric Blur VFX ---
            float fbm3(vec2 p) {
                float v = 0.0;
                float a = 0.5;
                mat2 rot = mat2(0.80, -0.60, 0.60, 0.80);
                for (int i = 0; i < 3; i++) {
                    v += a * valueNoise2D(p);
                    p = rot * p * 2.07 + vec2(17.1, 31.7);
                    a *= 0.5;
                }
                return v;
            }

            float sdRoundedBox(vec2 p, vec2 b, float r) {
                vec2 q = abs(p) - b + vec2(r);
                return length(max(q, vec2(0.0))) + min(max(q.x, q.y), 0.0) - r;
            }

            vec4 evalVolumetricVfx(vec2 uv) {
                float mode = uVfxMode;
                float age = clamp(uVfxParams.x, 0.0, 1.0);
                float seed = uVfxParams.y;
                float intensity = uVfxParams.z;
                float extra = uVfxParams.w;
                float r = length(uv);
                float ang = atan(uv.y, uv.x + 0.00001);

                // Mode 1: Volumetric Drift Tire Smoke / Crash Smoke Puff
                if (mode < 1.5) {
                    if (r >= 1.0) discard;
                    float spin = seed * 6.2831 + age * 1.45 * (mod(seed * 7.0, 2.0) > 1.0 ? 1.0 : -1.0);
                    float cs = cos(spin);
                    float sn = sin(spin);
                    vec2 ruv = vec2(uv.x * cs - uv.y * sn, uv.x * sn + uv.y * cs);
                    float n = fbm3(ruv * 2.45 + vec2(seed * 9.3, -age * 1.6));
                    float radial = max(1.0 - r * r, 0.0);
                    float edge = radial * radial * smoothstep(0.98, 0.30, r + (n - 0.5) * 0.42);
                    float density = clamp(edge * (0.62 + n * 0.68), 0.0, 1.0);
                    // Sunlit golden-hour rim at top-right, cooler underside shadow
                    float light = clamp(0.45 + uv.y * 0.38 + uv.x * 0.22 + (n - 0.5) * 0.42, 0.0, 1.0);
                    vec3 col = mix(uVfxColor2.rgb, uVfxColor.rgb, light);
                    float a = density * uVfxColor.a * intensity;
                    if (a < 0.006) discard;
                    return vec4(col, a);
                }

                // Mode 2: Blur Solar Mine (matches image_d3678894.png: dark smoky core + blazing turbulent orange-white ring + flares)
                if (mode < 2.5) {
                    if (r >= 1.0) discard;
                    float t = uTime * 3.8 + seed * 11.0;
                    float turb1 = fbm3(vec2(cos(ang) * 2.2 + t * 0.35, sin(ang) * 2.2 - t * 0.42));
                    float turb2 = fbm3(uv * 4.5 + vec2(-t * 0.65, t * 0.48));
                    float ringCenter = 0.40 + (turb1 - 0.5) * 0.09 + sin(t * 2.8) * 0.02;
                    float ringDist = abs(r - ringCenter);
                    float plasmaRing = exp(-(ringDist * ringDist) * 140.0);
                    float wideCorona = exp(-(ringDist * ringDist) * 24.0);
                    float flareAng = abs(sin(ang * 5.0 + t * 1.4 + turb2 * 3.2));
                    float rays = pow(max(1.0 - flareAng, 0.0001), 5.0) * smoothstep(0.95, 0.34, r) * smoothstep(0.18, 0.42, r);
                    float outerGlow = exp(-max(r - 0.35, 0.0) * 4.8) * (1.0 - smoothstep(0.75, 1.0, r));
                    // Embers sparkling out from the blazing ring
                    float emberN = valueNoise2D(uv * 11.5 - normalize(uv + vec2(0.0001)) * (uTime * 4.5) + vec2(seed * 5.0));
                    float embers = smoothstep(0.76, 0.94, emberN) * smoothstep(0.32, 0.50, r) * (1.0 - smoothstep(0.60, 0.98, r));

                    if (extra < 0.5) {
                        // Alpha-blended dark volatile smoky core (drawn FIRST)
                        float coreMask = smoothstep(0.41 + (turb2 - 0.5) * 0.08, 0.14, r);
                        float smokeSwirl = 0.35 + 0.65 * turb2;
                        vec3 darkCore = mix(vec3(0.06, 0.02, 0.01), vec3(0.32, 0.06, 0.01), smokeSwirl * smoothstep(0.0, 0.36, r));
                        float aCore = coreMask * (0.90 + 0.08 * turb1);
                        if (aCore < 0.01) discard;
                        return vec4(darkCore, aCore);
                    } else {
                        // Additive incandescent solar plasma corona (drawn SECOND)
                        float pulse = 0.90 + 0.16 * sin(uTime * 16.0 + seed * 5.0);
                        vec3 hotWhite = vec3(1.0, 0.97, 0.86);
                        vec3 solarOrange = vec3(1.0, 0.42, 0.06);
                        vec3 crimsonEdge = vec3(0.95, 0.16, 0.03);
                        vec3 col = crimsonEdge * (outerGlow * 0.65 + wideCorona * 0.48)
                            + solarOrange * (wideCorona * 1.15 + rays * 0.95 + embers * 1.8)
                            + hotWhite * (plasmaRing * 1.55 + embers * 0.75);
                        float alpha = clamp((plasmaRing * 1.1 + wideCorona * 0.75 + outerGlow * 0.45 + rays * 0.55 + embers) * pulse * intensity, 0.0, 1.0);
                        if (alpha < 0.008) discard;
                        return vec4(col * intensity * pulse, alpha);
                    }
                }

                // Mode 3: Blur Energy Bolt / Descarga (dark radioactive core + blazing plasma + whipping arcs + Mach ripple)
                if (mode < 3.5) {
                    if (r >= 1.0) discard;
                    float t = uTime * 7.5 + seed * 13.0;
                    float n1 = fbm3(uv * 3.8 + vec2(t * 0.4, -t * 0.5));
                    float n2 = fbm3(vec2(ang * 2.5 - t * 0.6, r * 4.5 - t * 0.9));
                    if (extra < 0.5) {
                        // Dense dark violet-black singularity core
                        float core = smoothstep(0.30 + (n1 - 0.5) * 0.09, 0.10, r);
                        vec3 col = mix(vec3(0.03, 0.005, 0.08), vec3(0.28, 0.04, 0.24), smoothstep(0.08, 0.28, r) * n1);
                        if (core < 0.01) discard;
                        return vec4(col, core * 0.96);
                    } else if (extra < 1.5) {
                        // Blazing radioactive solar-magenta energy shell + lightning tendrils
                        float rimD = abs(r - (0.28 + (n1 - 0.5) * 0.08));
                        float rim = exp(-(rimD * rimD) * 105.0);
                        float halo = exp(-max(r - 0.20, 0.0) * 4.2) * (1.0 - smoothstep(0.72, 1.0, r));
                        float whip = pow(max(1.0 - abs(n2 - 0.5) * 3.6, 0.0001), 3.0) * smoothstep(0.92, 0.22, r) * smoothstep(0.14, 0.28, r);
                        vec3 col = uVfxColor.rgb * (halo * 0.95 + whip * 1.45)
                            + uVfxColor2.rgb * (rim * 1.65 + whip * 0.55)
                            + vec3(1.0, 0.98, 0.92) * (rim * 0.72);
                        float a = clamp((rim + halo * 0.62 + whip * 0.8) * intensity, 0.0, 1.0);
                        if (a < 0.008) discard;
                        return vec4(col * intensity, a);
                    } else {
                        // Supersonic Mach shockwave ring perpendicular to travel direction
                        float ringD = abs(r - 0.72);
                        float mach = exp(-(ringD * ringD) * 85.0);
                        float shimmer = 0.65 + 0.35 * sin(ang * 10.0 + uTime * 18.0 + n1 * 4.0);
                        float fade = (1.0 - age) * (1.0 - smoothstep(0.88, 1.0, r));
                        vec3 col = mix(uVfxColor.rgb, vec3(1.0, 0.96, 0.88), mach * 0.65) * mach * shimmer * fade;
                        float a = clamp(mach * shimmer * fade * intensity, 0.0, 1.0);
                        if (a < 0.008) discard;
                        return vec4(col * intensity, a);
                    }
                }

                // Mode 4: Blur Shellshock Wave (compact intense violet-magenta EM blast ring + arcs)
                if (mode < 4.5) {
                    if (r >= 1.0) discard;
                    float fade = (1.0 - age) * (1.0 - age * 0.55);
                    float t = uTime * 9.0 + seed * 7.0;
                    float n = fbm3(vec2(ang * 3.0 + t * 0.5, r * 5.0 - t));
                    float mainD = abs(r - (0.76 + (n - 0.5) * 0.08));
                    float outerRing = exp(-(mainD * mainD) * 95.0);
                    float innerD = abs(r - 0.52);
                    float innerWave = exp(-(innerD * innerD) * 42.0) * 0.55;
                    float arc = pow(max(1.0 - abs(n - 0.5) * 4.2, 0.0001), 3.0) * smoothstep(0.96, 0.55, r) * smoothstep(0.28, 0.52, r);
                    float wash = smoothstep(0.84, 0.35, r) * 0.22;
                    vec3 col = uVfxColor.rgb * (outerRing * 1.15 + innerWave + wash)
                        + uVfxColor2.rgb * (outerRing * 0.85 + arc * 1.65);
                    float a = clamp((outerRing + innerWave * 0.7 + arc * 0.8 + wash) * fade * intensity, 0.0, 1.0);
                    if (a < 0.008) discard;
                    return vec4(col * intensity, a);
                }

                // Mode 5: Blur Repair / Refresh Aura (soft translucent mint-cyan wisps & sparkling motes)
                if (mode < 5.5) {
                    if (r >= 1.0) discard;
                    float fade = sin(clamp(age, 0.0, 1.0) * 3.14159);
                    float t = uTime * 2.6 + seed * 9.0;
                    float n = fbm3(vec2(uv.x * 3.2 + seed, uv.y * 2.4 - t * 0.9));
                    float swirl = sin(uv.y * 6.0 - t * 3.0 + uv.x * 3.5 + n * 3.0) * 0.5 + 0.5;
                    float wisp = pow(max(swirl, 0.0001), 3.2) * n * smoothstep(0.98, 0.22, r);
                    float moteN = valueNoise2D(uv * 10.5 - vec2(0.0, t * 2.4) + vec2(seed * 7.0));
                    float motes = smoothstep(0.82, 0.96, moteN) * smoothstep(0.95, 0.18, r);
                    float softAura = exp(-r * r * 3.2) * 0.34;
                    vec3 col = mix(uVfxColor.rgb, uVfxColor2.rgb, smoothstep(-0.6, 0.6, uv.y)) * (wisp * 1.2 + softAura)
                        + vec3(0.92, 1.0, 0.98) * (motes * 1.9);
                    float a = clamp((wisp * 0.75 + softAura + motes) * fade * intensity, 0.0, 1.0);
                    if (a < 0.008) discard;
                    return vec4(col * intensity, a);
                }

                // Mode 6: Turbulent Volumetric Explosion / Fireball / Energy Blast
                if (mode < 6.5) {
                    if (r >= 1.0) discard;
                    float n = fbm3(uv * 3.0 + vec2(seed * 8.1, -age * 2.8));
                    float n2 = fbm3(uv * 6.2 - vec2(age * 1.9, seed * 4.3));
                    float warpR = r + (n - 0.5) * 0.36;
                    float mask = smoothstep(0.96, 0.30, warpR);
                    float cool = clamp(age * 1.15 + r * 0.55 - (1.0 - n2) * 0.32, 0.0, 1.0);
                    vec3 whiteHot = vec3(1.0, 0.97, 0.88);
                    vec3 midCol = mix(whiteHot, uVfxColor.rgb, smoothstep(0.0, 0.38, cool));
                    vec3 col = mix(midCol, uVfxColor2.rgb, smoothstep(0.32, 0.85, cool));
                    float alpha = mask * (1.0 - smoothstep(0.58, 1.0, age)) * uVfxColor.a * intensity;
                    if (alpha < 0.008) discard;
                    return vec4(col * (1.25 - cool * 0.45), clamp(alpha, 0.0, 1.0));
                }

                // Mode 7: Machine Gun Feathered Plasma Tracer Streak
                if (mode < 7.5) {
                    float dx = uv.x * 1.05;
                    // Head near uv.y = +0.75, feathered vapor tail extending to uv.y = -0.98
                    float headGlow = exp(-(dx * dx * 26.0 + (uv.y - 0.72) * (uv.y - 0.72) * 32.0));
                    float tailMask = smoothstep(-0.98, 0.72, uv.y) * smoothstep(0.98, 0.68, uv.y);
                    float streak = exp(-dx * dx * mix(42.0, 18.0, clamp((uv.y + 1.0) * 0.5, 0.0, 1.0))) * tailMask;
                    vec3 col = uVfxColor.rgb * streak * 1.45 + vec3(1.0, 0.98, 0.88) * (headGlow * 2.2 + streak * 0.65);
                    float a = clamp((headGlow + streak) * intensity, 0.0, 1.0);
                    if (a < 0.01) discard;
                    return vec4(col * intensity, a);
                }

                // Mode 8: Ground Quad — Organic Iridescent Oil Slick (extra < 0.5) OR Soft Neon Light Spill (extra >= 0.5)
                if (mode < 8.5) {
                    if (extra < 0.5) {
                        // Organic domain-warped glossy petroleum slick with vivid thin-film rainbow sheen
                        float n1 = fbm3(uv * 2.1 + vec2(seed * 5.7, seed * 2.3));
                        float n2 = fbm3(uv * 4.2 - vec2(seed * 3.1, -seed * 4.9));
                        float blob = r + (n1 - 0.5) * 0.38 + (n2 - 0.5) * 0.14;
                        float mask = smoothstep(0.90, 0.58, blob);
                        if (mask < 0.01) discard;
                        // Strong iridescent thin-film petroleum sheen + crisp wet specular glint
                        vec3 Vg = normalize(uCameraPos - vWorldPos);
                        float film = n2 * 7.8 + dot(Vg, vec3(0.0, 1.0, 0.0)) * 6.5 + uv.x * 3.4 - uv.y * 2.2;
                        vec3 rainbow = vec3(
                            0.5 + 0.5 * sin(film),
                            0.5 + 0.5 * sin(film + 2.094),
                            0.5 + 0.5 * sin(film + 4.188)
                        );
                        float ndvOil = max(Vg.y, 0.02);
                        float fres = pow(max(1.0 - ndvOil, 0.0001), 1.8);
                        float wetRim = smoothstep(0.88, 0.62, blob) * (1.0 - smoothstep(0.56, 0.34, blob));
                        // Glossy sky/sun reflection pool right on the thick oil surface
                        vec3 H_oil = normalize(normalize(vec3(0.42, 0.65, 0.62)) + Vg);
                        float specGlint = pow(max(H_oil.y, 0.0001), 28.0) * 0.85;
                        vec3 tarCore = vec3(0.010, 0.012, 0.016);
                        vec3 sheenCol = rainbow * (0.48 + 0.42 * wetRim) + vec3(0.18, 0.24, 0.32) * (0.35 + specGlint);
                        vec3 oilCol = mix(tarCore, sheenCol, clamp(fres * 0.78 + n2 * 0.34 + wetRim * 0.45, 0.0, 0.92)) + vec3(specGlint * 0.36);
                        float alpha = mask * (0.86 + 0.14 * smoothstep(0.58, 0.16, blob)) * intensity;
                        return vec4(oilCol, clamp(alpha, 0.0, 0.96));
                    } else {
                        // Soft Gaussian neon light reflection pool on asphalt beneath pickups/mines/bolts
                        float pool = exp(-r * r * 3.8) * (1.0 - smoothstep(0.82, 1.0, r));
                        float pulse = 0.90 + 0.10 * sin(uTime * 5.0 + seed * 6.0);
                        float a = pool * uVfxColor.a * intensity * pulse;
                        if (a < 0.006) discard;
                        return vec4(uVfxColor.rgb * (1.25 * intensity * pulse), clamp(a, 0.0, 1.0));
                    }
                }

                // Mode 9: High-intensity Neon Holographic Pickup Badge
                if (mode < 9.5) {
                    float pulse = 0.92 + 0.08 * sin(uTime * 5.2 + seed * 5.0);
                    float d = sdRoundedBox(uv, vec2(0.56, 0.56), 0.14);
                    float fill = smoothstep(0.03, -0.06, d) * 0.18;
                    float rim = exp(-(d * d) * 185.0) * 1.65;
                    float innerRim = exp(-((d + 0.055) * (d + 0.055)) * 260.0) * 0.52;
                    float innerGlow = smoothstep(0.02, -0.32, d) * 0.16;
                    float bloom = exp(-max(d, 0.0) * 3.8) * smoothstep(0.58, 0.0, d) * 0.88;
                    float scan = 0.95 + 0.05 * sin(uv.y * 24.0 - uTime * 8.0);
                    vec3 hotCol = mix(uVfxColor.rgb, vec3(1.0), clamp(rim * 0.42, 0.0, 0.72));
                    vec3 col = hotCol * (fill + rim + innerRim + innerGlow + bloom) * scan * pulse;
                    float a = clamp((fill + rim * 0.96 + innerRim * 0.7 + innerGlow + bloom * 0.82) * intensity, 0.0, 1.0);
                    if (a < 0.008) discard;
                    return vec4(col * intensity, a);
                }

                // Mode 10: Glowing Soft Diamond Target-Lock Reticle (zero chunky wireframe rings!)
                if (mode < 10.5) {
                    vec2 pRot = vec2((uv.x + uv.y) * 0.7071, (uv.y - uv.x) * 0.7071);
                    float dBox = sdRoundedBox(pRot, vec2(0.50, 0.50), 0.06);
                    float cornerMask = smoothstep(0.18, 0.34, max(abs(pRot.x), abs(pRot.y)));
                    float bracket = exp(-(dBox * dBox) * 280.0) * cornerMask;
                    float haloD = exp(-(dBox * dBox) * 28.0) * 0.32;
                    float dotC = exp(-r * r * 140.0) * 0.95;
                    float pulseL = 0.85 + 0.15 * sin(uTime * 14.0);
                    vec3 colL = mix(uVfxColor.rgb, vec3(1.0, 0.98, 0.86), bracket * 0.5 + dotC * 0.6) * (bracket + haloD + dotC) * pulseL;
                    float aL = clamp((bracket + haloD + dotC) * intensity, 0.0, 1.0);
                    if (aL < 0.008) discard;
                    return vec4(colL * intensity, aL);
                }

                // Mode 11: Exact textured neon Power-Up badge straight from the reference sheet
                vec2 texUv = vec2(uv.x * 0.5 + 0.5, 0.5 - uv.y * 0.5);
                vec4 tex = texture(uVfxTex, clamp(texUv, 0.0, 1.0));
                float aT = clamp(tex.a * intensity, 0.0, 1.0);
                if (aT < 0.01) discard;
                return vec4(tex.rgb * (1.28 * intensity), aT);
            }

            void main() {
                // ------------------------------------------------------------------
                // 1. Projected car-silhouette contact shadow pass (uniform branch)
                // ------------------------------------------------------------------
                if (uShadowPass > 0.5) {
                    fragColor = vec4(0.008, 0.010, 0.016, vColor.a * 0.78);
                    return;
                }
                // Baked unlit translucent ground shadows for trees, grandstands, garages, gantries & signs
                if (vMaterial.z < -0.5) {
                    float fogArgS = length(uCameraPos - vWorldPos) * uFogDensity;
                    float fogS = clamp(exp(-(fogArgS * fogArgS)), 0.0, 1.0);
                    fragColor = vec4(0.010, 0.014, 0.022, vColor.a * 0.74 * fogS);
                    return;
                }

                // ------------------------------------------------------------------
                // 1b. Procedural Volumetric Blur VFX Pass (zero primitive shapes!)
                // ------------------------------------------------------------------
                if (uVfxMode > 0.5) {
                    vec4 vfx = evalVolumetricVfx(vTrackUV);
                    float fogArgV = length(uCameraPos - vWorldPos) * (uFogDensity * 0.42);
                    float fogV = clamp(exp(-(fogArgV * fogArgV)), 0.0, 1.0);
                    float distFade = mix(0.35, 1.0, fogV);
                    fragColor = vec4(vfx.rgb * distFade, vfx.a * distFade);
                    return;
                }

                // ------------------------------------------------------------------
                // 1c. Procedural Sky Dome (zero PBR cost, sun/moon/stars/clouds!)
                // ------------------------------------------------------------------
                if (uSkyPass > 0.5) {
                    vec3 skyDir = normalize(vWorldPos - uCameraPos);
                    fragColor = vec4(evalProceduralSky(skyDir), 1.0);
                    return;
                }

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
                // 2. Realistic Multi-Scale Asphalt with Rubberized Racing Line & Wet Fresnel
                // ------------------------------------------------------------------
                if (uRoadPass > 0.5) {
                    vec2 uv = vTrackUV;
                    float roadWet = clamp(clearCoat * 1.18, 0.0, 1.0);
                    float distFadeDetail = 1.0 - smoothstep(32.0, 125.0, distToCam);
                    float distFadeMicro = 1.0 - smoothstep(14.0, 52.0, distToCam);

                    // Broad tonal tarmac variation + irregular asphalt repair patches + distance-gated grit
                    float macroPatch = valueNoise2D(vec2(uv.x * 0.065, uv.y * 0.024) + vec2(2.4, -1.7));
                    float medGrain = distFadeDetail > 0.02
                        ? valueNoise2D(vec2(uv.x * 0.95, uv.y * 0.48) + vec2(9.1, 4.3))
                        : 0.5;
                    float patchNoise = distFadeDetail > 0.04
                        ? valueNoise2D(vec2(uv.x * 0.16, uv.y * 0.055) + vec2(-6.3, 12.1))
                        : 0.5;
                    float repairPatch = smoothstep(0.68, 0.72, patchNoise) * distFadeDetail;
                    float aggregateTone = (macroPatch - 0.5) * 0.036 + (medGrain - 0.5) * 0.028 * distFadeDetail - repairPatch * 0.026;

                    // Dual tire-track rubberized racing line + weathered outer shoulders
                    float txL = (uv.x + 2.95) * 0.42;
                    float txR = (uv.x - 2.95) * 0.42;
                    float tireGroove = clamp(exp(-txL * txL) + exp(-txR * txR), 0.0, 1.0);
                    float edgeShade = smoothstep(5.4, 11.4, abs(uv.x));
                    float grooveTone = -tireGroove * 0.042 + edgeShade * 0.024;

                    // Subtle expansion joints every ~18m for convincing speed parallax
                    float slabPhase = fract(uv.y * 0.055);
                    float slabJoint = (1.0 - smoothstep(0.0, 0.040, min(slabPhase, 1.0 - slabPhase))) * -0.018;

                    // Only sample puddle noise when track is actually damp/wet!
                    float puddleMask = 0.0;
                    if (roadWet > 0.02 && distToCam < 140.0) {
                        float puddleNoise = valueNoise2D(vec2(uv.x * 0.14, uv.y * 0.062) + vec2(5.2, -3.4));
                        puddleMask = smoothstep(0.46, 0.78, puddleNoise + tireGroove * 0.16) * roadWet;
                    }

                    // Lightweight analytic micro-bump normal perturbation when close to camera (2 taps, zero texture!)
                    vec3 N = Ngeom;
                    if (distFadeMicro > 0.05 && puddleMask < 0.75) {
                        float nxG = valueNoise2D(vec2(uv.x * 1.95 + 0.14, uv.y * 1.05) + vec2(9.1, 4.3));
                        float nzG = valueNoise2D(vec2(uv.x * 1.95, uv.y * 1.05 + 0.14) + vec2(9.1, 4.3));
                        float bumpStrength = 0.095 * distFadeMicro * (1.0 - puddleMask * 0.85);
                        N = normalize(N + vec3((nxG - medGrain) * bumpStrength, 0.0, (nzG - medGrain) * bumpStrength));
                    }

                    // Clean rich asphalt base (darkens authentically where rubberized, patched or damp)
                    vec3 asphaltBase = max(baseColor * vec3(1.04, 1.06, 1.12), vec3(0.088, 0.096, 0.116));
                    asphaltBase *= (1.0 - roadWet * 0.24 - puddleMask * 0.16);
                    vec3 asphaltCol = clamp(
                        asphaltBase + vec3(aggregateTone + grooveTone + slabJoint * distFadeDetail),
                        vec3(0.032, 0.036, 0.048),
                        vec3(0.32, 0.34, 0.38)
                    );

                    // Physically grounded roughness: matte aggregate, smooth repair tar, satin rubber line & glossy puddles
                    float dryRough = clamp(
                        0.76 - tireGroove * 0.28 - repairPatch * 0.12 + (medGrain - 0.5) * 0.12 * distFadeDetail,
                        0.26, 0.90
                    );
                    float roadRough = mix(dryRough, mix(0.26, 0.10, puddleMask), roadWet);

                    float rainAmt = uWeatherParams.x;
                    vec3 Lsun = dot(uSunDir, uSunDir) > 0.001 ? normalize(uSunDir) : normalize(vec3(0.42, 0.52, 0.74));
                    vec3 LkeyRoad = normalize(vec3(Lsun.x, max(Lsun.y, 0.32), Lsun.z));
                    float NdotV = max(dot(N, V), 0.001);
                    float NdotLsun = max(dot(N, LkeyRoad), 0.0);
                    float NdotLlow = max(dot(N, Lsun), 0.0);

                    // Animated raindrop ripple rings on wet puddles close to the camera
                    if (rainAmt > 0.06 && puddleMask > 0.08 && distToCam < 44.0) {
                        vec2 rpUv = vWorldPos.xz * 1.45;
                        vec2 rpCell = floor(rpUv);
                        vec2 rpF = fract(rpUv) - 0.5;
                        float hR = hash21(rpCell);
                        float phase = fract(uTime * 1.9 + hR * 7.3);
                        float dR = length(rpF - (hash22(rpCell + 3.7) - 0.5) * 0.48);
                        float ring = exp(-pow2(dR - phase * 0.44) * 320.0) * (1.0 - phase);
                        float ripFade = (1.0 - smoothstep(14.0, 44.0, distToCam)) * rainAmt * puddleMask;
                        vec2 dirR = normalize(rpF + vec2(0.0001));
                        N = normalize(N + vec3(dirR.x * ring * 0.24 * ripFade, 0.0, dirR.y * ring * 0.24 * ripFade));
                    }

                    float hemiR = N.y * 0.5 + 0.5;
                    vec3 ambientRoad = mix(vec3(0.115, 0.130, 0.168), uFillColor.rgb * 0.40 + uKeyColor.rgb * 0.30, hemiR);
                    vec3 diffuse = asphaltCol * (ambientRoad * 0.98 + uKeyColor.rgb * uKeyColor.a * NdotLsun * 0.78);

                    vec3 specSun = vec3(0.0);
                    vec3 specLow = vec3(0.0);
                    vec3 fresnelBounce = vec3(0.0);
                    if (distToCam < 135.0) {
                        vec3 F0 = vec3(mix(0.048, 0.078, puddleMask));
                        vec3 Hsun = normalize(LkeyRoad + V);
                        vec3 Hlow = normalize(Lsun + V);
                        float Dsun = D_GGX(max(dot(N, Hsun), 0.0), roadRough);
                        float Gsun = G_SmithSchlick(NdotV, NdotLsun, roadRough);
                        vec3 Fsun = F_Schlick(max(dot(Hsun, V), 0.0), F0);
                        specSun = (Dsun * Gsun * Fsun) / max(4.0 * NdotV * NdotLsun, 0.001) * NdotLsun;

                        // Vivid sun/moon reflection streak stretching directly toward the horizon sun!
                        float stretch = max(dot(N, Hlow), 0.0001);
                        float lowSheen = pow(stretch, mix(42.0, 12.0, roadRough)) * (1.0 - roadRough * 0.54);
                        specLow = mix(uRimColor.rgb, uKeyColor.rgb, 0.65) * lowSheen * (0.38 + 0.68 * NdotLlow) * (1.0 + roadWet * 0.75);

                        // Grounded Fresnel sky/cloud/sun reflection on asphalt, racing groove & rain puddles
                        if (distToCam < 112.0 || roadWet > 0.08) {
                            vec3 R = reflect(-V, N);
                            vec3 Fenv = F_SchlickRough(NdotV, F0, roadRough);
                            vec3 envRoad = sampleSkyAndLightsEnv(R, roadRough, 1.0);
                            float omR = clamp(1.0 - NdotV, 0.0, 1.0);
                            float grazingLift = 0.34 + 0.88 * pow2(omR);
                            fresnelBounce = envRoad * Fenv * (0.85 + tireGroove * 0.68 + puddleMask * 1.48) * (1.0 - roadRough * 0.50) * grazingLift;
                        }
                    }

                    vec3 brakeSpill = vec3(0.0);
                    if (distToCam < 58.0) {
                        if (uBrakePos0.w > 0.01) brakeSpill += evalBrakeSpillForCar(vWorldPos, N, V, roadRough, uBrakePos0, uBrakeFwd0);
                        if (uBrakePos1.w > 0.01) brakeSpill += evalBrakeSpillForCar(vWorldPos, N, V, roadRough, uBrakePos1, uBrakeFwd1);
                        if (uBrakePos2.w > 0.01) brakeSpill += evalBrakeSpillForCar(vWorldPos, N, V, roadRough, uBrakePos2, uBrakeFwd2);
                        if (uBrakePos3.w > 0.01) brakeSpill += evalBrakeSpillForCar(vWorldPos, N, V, roadRough, uBrakePos3, uBrakeFwd3);
                    }

                    vec3 headlightBeam = vec3(0.0);
                    if (uHeadlightStrength > 0.05 && distToCam < 72.0) {
                        headlightBeam =
                            evalHeadlightBeamForCar(vWorldPos, N, roadRough, uBrakePos0, uBrakeFwd0, uHeadlightStrength) +
                            evalHeadlightBeamForCar(vWorldPos, N, roadRough, uBrakePos1, uBrakeFwd1, uHeadlightStrength * 0.68);
                    }

                    // Subtle electric cyan aerodynamic road shimmer behind player car during Nitro
                    vec3 nitroRoadWash = vec3(0.0);
                    if (uNitroActive > 0.05) {
                        vec2 relN = vWorldPos.xz - uCarPos.xz;
                        float behindN = -dot(relN, uCarForward);
                        vec2 rightN = vec2(-uCarForward.y, uCarForward.x);
                        float latN = dot(relN, rightN);
                        if (behindN > 1.2 && behindN < 11.5 && abs(latN) < 3.6) {
                            float alongFade = smoothstep(1.2, 2.5, behindN) * (1.0 - smoothstep(4.0, 11.5, behindN));
                            float latFade = exp(-(latN * latN) * 0.55);
                            float wave = 0.85 + 0.15 * sin(vTrackUV.y * 1.6 - uTime * 34.0);
                            vec3 nDir = normalize(vec3(-uCarForward.x * 0.3, 0.35, -uCarForward.y * 0.3));
                            float nSpec = pow(max(dot(N, normalize(nDir + V)), 0.0001), mix(36.0, 10.0, roadRough));
                            nitroRoadWash = vec3(0.12, 0.78, 1.0) * (alongFade * latFade * wave) * (0.16 + nSpec * 0.42) * uNitroActive;
                        }
                    }

                    vec3 lit = diffuse
                        + uKeyColor.rgb * uKeyColor.a * specSun * 0.68
                        + specLow * 0.60
                        + fresnelBounce * 0.68
                        + brakeSpill
                        + headlightBeam
                        + nitroRoadWash;

                    lit = lit / (lit + vec3(0.68)) * 1.44;
                    float fogArgR = distToCam * uFogDensity;
                    float fogR = clamp(exp(-(fogArgR * fogArgR)), 0.0, 1.0);
                    fragColor = vec4(mix(uFogColor, lit, fogR), 1.0);
                    return;
                }

                // ------------------------------------------------------------------
                // 3. Emissive path (sculpted LED headlights/taillights, brake optics, energy VFX)
                // ------------------------------------------------------------------
                if (emissive > 0.01) {
                    float pulse = 1.0 + 0.05 * sin(uTime * 2.6) + 0.36 * uRevIntensity;
                    float boost = emissive > 1.05 ? (emissive * 1.32) : emissive;
                    vec3 emCol = baseColor * (boost * pulse);

                    // Real sculpted taillight / brake-light LED optics (strictly on the rear fascia mesh!)
                    float rearMask = smoothstep(-0.85, -1.65, vLocalPos.z);
                    float isTailRed = step(0.5, uCarBodyPass)
                        * rearMask
                        * smoothstep(0.45, 0.72, baseColor.r)
                        * (1.0 - smoothstep(0.32, 0.52, max(baseColor.g, baseColor.b)));
                    if (isTailRed > 0.05) {
                        float brake = clamp(uBrakeIntensity, 0.0, 1.0);
                        float nvTail = max(dot(Ngeom, V), 0.0);
                        float viewAlign = nvTail * sqrt(max(nvTail, 0.0001));
                        // Bright vivid scarlet-ruby LED running lamps when cruising (never look dark/unlit!)
                        vec3 runningCore = mix(vec3(1.0, 0.16, 0.12), vec3(1.0, 0.42, 0.28), viewAlign * 0.42);
                        // Intense coral-white laser diode flare when actively braking
                        vec3 brakingCore = mix(vec3(1.0, 0.34, 0.22), vec3(1.0, 0.80, 0.64), 0.30 + 0.58 * viewAlign);
                        vec3 tailOptical = mix(runningCore, brakingCore, brake);
                        float ledGain = 1.65 + brake * (1.85 + 1.05 * viewAlign);
                        emCol = mix(emCol, tailOptical * ledGain, isTailRed);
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

                // Light rig (tracks real horizon sun/moon on outdoor races; classic rig inside showroom)
                vec3 rawSun = dot(uSunDir, uSunDir) > 0.001 ? normalize(uSunDir) : vec3(0.46, 0.72, 0.52);
                vec3 Lkey = normalize(vec3(rawSun.x, max(rawSun.y, 0.34), rawSun.z));
                vec3 Lfill = normalize(vec3(-rawSun.x * 0.9, 0.48, -rawSun.z * 0.35 + 0.25));
                vec3 Lrim = normalize(vec3(-rawSun.x * 0.4, 0.26, -rawSun.z));

                // ------------------------------------------------------------------
                // 4. Clean matte vulcanized rubber & tires (sharp treads, zero noise blotches)
                // ------------------------------------------------------------------
                if (roughness > 0.94 && metallic < 0.02 && clearCoat < 0.02) {
                    vec3 ln = normalize(vLocalNormal);
                    float rad = length(vLocalPos.yz);
                    float ang = atan(vLocalPos.y, vLocalPos.z);

                    float fwLocal = 0.0;
                    #ifdef DERIVATIVES_SUPPORTED
                    fwLocal = max(max(fwidth(vLocalPos.x), fwidth(vLocalPos.y)), fwidth(vLocalPos.z));
                    #endif
                    float fRub = aaFade(fwLocal * 38.0, 0.16, 0.72);
                    vec3 rubberCol = baseColor;

                    if (rad > 0.25 && rad < 0.42) {
                        if (abs(ln.x) < 0.58) {
                            float xNorm = vLocalPos.x / 0.132;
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
                    vec3 ambM = mix(vec3(0.085, 0.092, 0.108), uKeyColor.rgb * 0.40 + uFillColor.rgb * 0.34, hemiM) * uAmbientStrength;
                    vec3 diffM = ambM
                        + uKeyColor.rgb * uKeyColor.a * diffKeyR * 0.68
                        + uFillColor.rgb * uFillColor.a * diffFillR * 0.42
                        + uRimColor.rgb * uRimColor.a * diffRimR * 0.20;
                    vec3 finalRubber = clamp(rubberCol, vec3(0.018), vec3(0.28)) * diffM;
                    finalRubber = finalRubber / (finalRubber + vec3(0.85)) * 1.28;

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

                // Smooth hemisphere ambient bounce lifted gently so shadowed recesses stay legible
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(vec3(0.085, 0.095, 0.125), uKeyColor.rgb * 0.50 + uFillColor.rgb * 0.46, hemi) * uAmbientStrength;
                vec3 diffuseFactor = ambient
                    + uKeyColor.rgb * uKeyColor.a * diffKey * 0.88
                    + uFillColor.rgb * uFillColor.a * diffFill * 0.52
                    + uRimColor.rgb * uRimColor.a * diffRim * 0.44;

                // Dynamic car headlight bounce onto close guardrails, tunnels & rivals (fast: player + 1 rival, dark/wet only)
                vec3 dynamicCarLight = vec3(0.0);
                if (uReflectionPass < 0.5 && uHeadlightStrength > 0.05 && distToCam < 62.0) {
                    dynamicCarLight =
                        evalHeadlightBeamForCar(vWorldPos, N, effRough, uBrakePos0, uBrakeFwd0, uHeadlightStrength * 0.72) +
                        evalHeadlightBeamForCar(vWorldPos, N, effRough, uBrakePos1, uBrakeFwd1, uHeadlightStrength * 0.50);
                }

                // Fast path for matte dielectrics with rich lightweight procedural terrain texture (grass/dirt/gravel/rock)
                vec3 color;
                if (metallic < 0.05 && clearCoat < 0.02 && effRough > 0.78) {
                    vec3 matAlbedo = effAlbedo;
                    if (effRough > 0.855 && effRough < 0.935) {
                        vec2 wp = vWorldPos.xz;
                        float tMacro = valueNoise2D(wp * 0.075 + vec2(3.2, 8.7));
                        float tFade = 1.0 - smoothstep(26.0, 120.0, distToCam);
                        float tMid = tFade > 0.04 ? valueNoise2D(wp * 0.52 + vec2(-4.1, 6.3)) : 0.5;
                        float tFine = tFade > 0.16 ? hash21(floor(wp * 3.8) + vec2(1.9, 5.4)) : 0.5;
                        float bladeVar = (tMacro - 0.5) * 0.24 + (tMid - 0.5) * 0.20 * tFade + (tFine - 0.5) * 0.10 * tFade;
                        // Subtle sunlit warm/dry vs shaded cool/lush shift makes grass & dirt look genuinely natural
                        float dryPatch = smoothstep(0.56, 0.88, tMacro);
                        float isGrassLike = smoothstep(0.02, 0.10, effAlbedo.g - max(effAlbedo.r * 0.92, effAlbedo.b));
                        vec3 earthTint = vec3(effAlbedo.r * 1.22 + 0.05, effAlbedo.g * 1.06 + 0.02, effAlbedo.b * 0.82);
                        vec3 soilBlend = mix(effAlbedo, earthTint, dryPatch * 0.42 * isGrassLike);
                        // Gravel / dirt pebbles get slightly crisper tonal grit
                        float pebbleVar = mix(1.0, 1.38, 1.0 - isGrassLike);
                        matAlbedo = clamp(soilBlend * (1.0 + bladeVar * pebbleVar), vec3(0.015), vec3(0.95));
                    }
                    color = matAlbedo * (diffuseFactor + dynamicCarLight * 0.55);
                } else {
                    // Cook-Torrance GGX specular with metallic-tinted Schlick Fresnel
                    vec3 F0 = mix(vec3(0.04), effAlbedo, metallic);
                    vec3 Hkey = normalize(Lkey + V);
                    float NdotLkey = max(dot(N, Lkey), 0.001);
                    float Dk = D_GGX(max(dot(N, Hkey), 0.0), effRough);
                    float Gk = G_SmithSchlick(NdotV, NdotLkey, effRough);
                    vec3 Fk = F_Schlick(max(dot(Hkey, V), 0.0), F0);
                    vec3 specKey = (Dk * Gk * Fk) / max(4.0 * NdotV * NdotLkey, 0.001) * diffKey;

                    vec3 specular = uKeyColor.rgb * uKeyColor.a * specKey;
                    if ((effRough <= 0.56 || metallic >= 0.08) && (uCarBodyPass > 0.5 || distToCam < 55.0)) {
                        vec3 Hfill = normalize(Lfill + V);
                        vec3 Hrim = normalize(Lrim + V);
                        float NdotLfill = max(dot(N, Lfill), 0.001);
                        float NdotLrim = max(dot(N, Lrim), 0.001);

                        float Df = D_GGX(max(dot(N, Hfill), 0.0), effRough);
                        float Gf = G_SmithSchlick(NdotV, NdotLfill, effRough);
                        vec3 Ff = F_Schlick(max(dot(Hfill, V), 0.0), F0);
                        vec3 specFill = (Df * Gf * Ff) / max(4.0 * NdotV * NdotLfill, 0.001) * diffFill * 0.55;

                        float Dr = D_GGX(max(dot(N, Hrim), 0.0), effRough);
                        float Gr = G_SmithSchlick(NdotV, NdotLrim, effRough);
                        vec3 Fr = F_Schlick(max(dot(Hrim, V), 0.0), F0);
                        vec3 specRim = (Dr * Gr * Fr) / max(4.0 * NdotV * NdotLrim, 0.001) * diffRim * 0.85;

                        specular += uFillColor.rgb * uFillColor.a * specFill
                            + uRimColor.rgb * uRimColor.a * specRim;
                    }

                    // Clean Fresnel studio/sky environment reflection (shared env lookup on clearcoat saves 50% ALU!)
                    vec3 envMetal = vec3(0.0);
                    vec3 clearCoatTerm = vec3(0.0);
                    if (uReflectionPass < 0.5) {
                        bool needEnvBase = (metallic > 0.04 || effRough < 0.62) && (uCarBodyPass > 0.5 || distToCam < 75.0);
                        bool needCoat = clearCoat > 0.02;
                        if (needEnvBase || needCoat) {
                            vec3 R = reflect(-V, N);
                            vec3 envSample = sampleSkyAndLightsEnv(R, needCoat ? 0.06 : effRough, 0.0);
                            if (needEnvBase) {
                                vec3 FenvBase = F_SchlickRough(NdotV, F0, effRough);
                                envMetal = envSample * FenvBase * (0.20 + 0.80 * metallic) * (1.0 - effRough * 0.65);
                            }
                            if (needCoat) {
                                float omC = clamp(1.0 - NdotV, 0.0, 1.0);
                                float Fcoat = 0.06 + 0.94 * pow4(omC);
                                vec3 Hcoat = normalize(Lkey + V);
                                float ndh = max(dot(N, Hcoat), 0.0001);
                                float sunGlint = (pow4(pow16(ndh)) * pow4(ndh)) * diffKey * 1.75;
                                float sunBloom = pow16(ndh) * diffKey * 0.28;
                                clearCoatTerm = envSample * (clearCoat * (0.32 + 1.38 * Fcoat))
                                    + uKeyColor.rgb * uKeyColor.a * (sunGlint + sunBloom) * clearCoat;
                            }
                        }
                    } else if (clearCoat > 0.02 || metallic > 0.35) {
                        vec3 R = reflect(-V, N);
                        vec3 envFast = sampleSkyAndLightsEnv(R, max(effRough, 0.12), 0.0);
                        envMetal = envFast * (0.18 + 0.45 * metallic + 0.30 * clearCoat);
                    }

                    // Sharp grazing sunset/studio rim accent weighted by smoothness & clearcoat
                    float omRim = clamp(1.0 - NdotV, 0.0, 1.0);
                    float rimMask = pow3(omRim);
                    vec3 rimEdge = uRimColor.rgb * uRimColor.a * rimMask * (0.06 + 0.48 * (1.0 - effRough) + 0.65 * clearCoat);

                    // Metallic conductors conserve energy by absorbing diffuse into tinted reflection
                    color = effAlbedo * (diffuseFactor + dynamicCarLight * 0.42) * (1.0 - metallic * 0.56)
                        + specular
                        + envMetal
                        + clearCoatTerm
                        + rimEdge
                        + dynamicCarLight * (0.12 + 0.28 * (1.0 - effRough) + 0.16 * metallic);
                }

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
