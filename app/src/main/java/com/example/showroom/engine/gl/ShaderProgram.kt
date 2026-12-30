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
    var uCarForward = -1
    var uTime = -1
    var uRevIntensity = -1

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
        uCarForward = GLES20.glGetUniformLocation(program, "uCarForward")
        uTime = GLES20.glGetUniformLocation(program, "uTime")
        uRevIntensity = GLES20.glGetUniformLocation(program, "uRevIntensity")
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

            out vec3 vLocalPos;
            out vec3 vLocalNormal;
            out vec3 vWorldPos;
            out vec3 vWorldNormal;
            out vec4 vColor;
            out vec4 vMaterial;

            void main() {
                vLocalPos = aPosition;
                vLocalNormal = aNormal;
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vWorldNormal = normalize(uNormalMatrix * aNormal);
                vColor = aColor;
                vMaterial = aMaterial;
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
            uniform vec2 uCarForward;      // normalized XZ car heading direction
            uniform float uTime;
            uniform float uRevIntensity;

            in vec3 vLocalPos;
            in vec3 vLocalNormal;
            in vec3 vWorldPos;
            in vec3 vWorldNormal;
            in vec4 vColor;
            in vec4 vMaterial;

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

            // --- 2D Worley / Cellular Noise: x = F1 (grain dome), y = F2 - F1 (crevice edge), z = cell id ---
            vec3 worley2D(vec2 p) {
                vec2 n = floor(p);
                vec2 f = fract(p);

                float f1 = 8.0;
                float f2 = 8.0;
                float cellId = 0.0;

                for (int y = -1; y <= 1; y++) {
                    for (int x = -1; x <= 1; x++) {
                        vec2 g = vec2(float(x), float(y));
                        vec2 rnd = hash22(n + g);
                        vec2 o = 0.14 + 0.72 * rnd;
                        vec2 r = g + o - f;
                        float d = dot(r, r);
                        if (d < f1) {
                            f2 = f1;
                            f1 = d;
                            cellId = rnd.x;
                        } else if (d < f2) {
                            f2 = d;
                        }
                    }
                }
                float d1 = sqrt(f1);
                float d2 = sqrt(f2);
                return vec3(d1, d2 - d1, cellId);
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
                // Clamp extreme grazing derivatives to prevent sparkle spikes
                float maxGrad = absDet * 3.5;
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

            // --- Simulated environment / sky / sunset corridor reflection for SSR & clearcoat ---
            vec3 sampleSkyAndLightsEnv(vec3 R, vec3 worldPos, float rough, float roadMode) {
                float ry = R.y;
                float horizonMask = smoothstep(0.24, -0.02, abs(ry - 0.03));

                vec3 zenithCol = mix(uFillColor.rgb * 0.45, vec3(0.10, 0.14, 0.24), 0.55);
                vec3 horizonCol = mix(uRimColor.rgb * 1.15, uKeyColor.rgb * 0.90, 0.46);
                vec3 groundCol = vec3(0.045, 0.050, 0.068);

                vec3 sky = mix(groundCol, horizonCol, smoothstep(-0.10, 0.04, ry));
                sky = mix(sky, zenithCol, smoothstep(0.03, 0.48, ry));

                // Glowing sunset solar disc & anisotropic horizon corridor
                vec3 sunDir = normalize(vec3(0.38, 0.24, 0.89));
                vec3 keyDir = normalize(vec3(0.46, 0.72, 0.52));
                float sunDot = max(dot(normalize(R), sunDir), 0.0001);
                float sunTight = mix(120.0, 14.0, rough);
                float sunGlow = pow(sunDot, sunTight) * (1.25 - rough * 0.72) + pow(sunDot, 12.0) * 0.36;
                sky += mix(uRimColor.rgb, uKeyColor.rgb, 0.55) * sunGlow * (0.65 + 0.55 * horizonMask);

                // Overhead studio LED light-bars (reflected crisply in garage paint & glossy metals)
                float stripLeft = smoothstep(0.91, 0.992, 1.0 - abs(R.x + 0.38)) * smoothstep(0.14, 0.65, ry);
                float stripRight = smoothstep(0.91, 0.992, 1.0 - abs(R.x - 0.38)) * smoothstep(0.14, 0.65, ry);
                float stripCross = smoothstep(0.92, 0.99, 1.0 - abs(R.z)) * smoothstep(0.35, 0.78, ry);
                float studioMask = clamp((stripLeft + stripRight) * 0.90 + stripCross * 0.45, 0.0, 1.0);
                float stripBlur = mix(1.0, 0.16, rough);
                sky = mix(sky, mix(uKeyColor.rgb, vec3(1.0), 0.58) * 1.4, studioMask * stripBlur * (1.0 - roadMode * 0.85));

                // Extra elongated trackside lamp reflections along asphalt corridor (simulated SSR streaks!)
                if (roadMode > 0.5) {
                    vec3 keyReflect = normalize(keyDir);
                    float keyDot = max(dot(R, keyReflect), 0.0001);
                    sky += uKeyColor.rgb * pow(keyDot, mix(64.0, 8.0, rough)) * (0.95 - rough * 0.55);

                    // Periodic overhead/trackside light pools projected onto wet/polished lane streaks
                    float lampWaveZ = pow(max(0.5 + 0.5 * sin(worldPos.z * 0.18 + R.z * 2.4), 0.0001), mix(18.0, 3.0, rough));
                    float lampWaveX = pow(max(0.5 + 0.5 * sin(worldPos.x * 0.18 + R.x * 2.4), 0.0001), mix(18.0, 3.0, rough));
                    float lampStreak = max(lampWaveZ, lampWaveX) * horizonMask * (1.0 - rough * 0.78);
                    sky += mix(uRimColor.rgb, vec3(1.0, 0.82, 0.58), 0.45) * lampStreak * 0.55;
                }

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

                // Compute continuous screen-space derivatives via dFdx/dFdy/fwidth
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

                vec2 wp = vWorldPos.xz;
                float distToCam = length(uCameraPos - vWorldPos);

                // ------------------------------------------------------------------
                // 2. Procedural PBR Asphalt (uniform uRoadPass branch: derivative-safe & fast!)
                //    Roughness Map (Simplex + Worley) + dFdx/dFdy Bump + Fresnel + SSR + fwidth AA
                // ------------------------------------------------------------------
                if (uRoadPass > 0.5) {
                    float fMacro = aaFade(fwWorldXZ * 0.11, 0.18, 0.85);
                    float fMid = aaFade(fwWorldXZ * 0.72, 0.14, 0.68);
                    float fGravel = aaFade(fwWorldXZ * 5.2, 0.14, 0.62);
                    float fMicro = aaFade(fwWorldXZ * 13.5, 0.12, 0.56);

                    // Large-scale Simplex drift (damp patches, asphalt age, uneven tar)
                    float sMacro = mix(0.5, simplex2D(wp * 0.11 + vec2(3.7, -1.9)), fMacro);
                    float sMid = mix(0.5, simplex2D(wp * 0.72 + vec2(-5.2, 4.1)), fMid);
                    // Dual-scale Worley cellular crushed aggregate (stones + matte dark crevices!)
                    vec3 wGravel = mix(vec3(0.42, 0.25, 0.5), worley2D(wp * 5.2), fGravel);
                    vec3 wMicro = mix(vec3(0.42, 0.25, 0.5), worley2D(wp * 13.5 + vec2(11.3, 7.1)), fMicro);

                    float asphaltStoneDome = clamp(1.0 - wGravel.x * 1.15, 0.0, 1.0);
                    float asphaltCrevice = 1.0 - smoothstep(0.03, 0.20, wGravel.y);
                    float asphaltMicroDome = clamp(1.0 - wMicro.x * 1.10, 0.0, 1.0);
                    float roadHeight = asphaltStoneDome * 0.58 * fGravel
                        + asphaltMicroDome * 0.26 * fMicro
                        + (sMid - 0.5) * 0.34 * fMid
                        - asphaltCrevice * 0.40 * fGravel;

                    float dRoadHdx = 0.0;
                    float dRoadHdy = 0.0;
                    #ifdef DERIVATIVES_SUPPORTED
                    dRoadHdx = dFdx(roadHeight);
                    dRoadHdy = dFdy(roadHeight);
                    #endif

                    // Tire-wear tracks + damp micro-puddles driven by Simplex noise (zero uniform shine!)
                    float wearZ = simplex2D(vec2(wp.x * 0.36, wp.y * 0.055));
                    float wearX = simplex2D(vec2(wp.x * 0.055, wp.y * 0.36));
                    float tireWear = smoothstep(0.38, 0.76, mix(wearZ, wearX, 0.5)) * fMacro;

                    float dampRaw = sMacro * 0.68 + sMid * 0.32;
                    float puddleFade = aaFade(fwWorldXZ * 0.14, 0.25, 1.0);
                    float puddleMask = smoothstep(0.64, 0.80, dampRaw) * puddleFade;
                    float dampApron = smoothstep(0.50, 0.68, dampRaw) * puddleFade;

                    // Procedural Roughness Map: crevices stay dead matte (~0.94), stone peaks polish (~0.46),
                    // worn rubber lanes & damp puddles drop sharply (~0.09..0.28) to catch razor-sharp SSR!
                    float stoneSpecularSpot = smoothstep(0.58, 0.90, wGravel.z) * asphaltStoneDome * fGravel;
                    float baseRoadRough = 0.86
                        - stoneSpecularSpot * 0.34
                        - tireWear * 0.24
                        - dampApron * 0.22
                        + asphaltCrevice * 0.14 * fGravel
                        + (sMid - 0.5) * 0.14;
                    float roadRough = clamp(mix(baseRoadRough, 0.09, puddleMask * 0.88), 0.07, 0.98);

                    // Real Bump / Normal Mapping (dFdx / dFdy); puddles fill crevices & level the normal flat!
                    float bumpStrength = (1.0 - puddleMask * 0.82) * (0.42 + 0.58 * fGravel) * 0.62;
                    vec3 N = perturbNormalFromDerivs(Ngeom, dPdx, dPdy, dRoadHdx, dRoadHdy, bumpStrength);

                    // Rich porous albedo: bright aggregate facets, dark mortar cracks, darker wet asphalt!
                    float grainTone = (asphaltStoneDome - 0.45) * 0.048 * fGravel
                        + (asphaltMicroDome - 0.45) * 0.022 * fMicro
                        + (sMid - 0.5) * 0.032 * fMid;
                    float aggregateSpark = smoothstep(0.68, 0.96, wGravel.z) * 0.028 * fGravel;
                    vec3 asphaltCol = baseColor * 0.92 + vec3(grainTone + aggregateSpark);
                    asphaltCol *= (1.0 - asphaltCrevice * 0.34 * fGravel);
                    asphaltCol = mix(asphaltCol, asphaltCol * 0.72, tireWear * 0.52);
                    asphaltCol = mix(asphaltCol, asphaltCol * 0.46, dampApron * 0.48 + puddleMask * 0.42);
                    asphaltCol = clamp(asphaltCol, vec3(0.018), vec3(0.28));

                    vec3 Lsun = normalize(vec3(0.46, 0.62, 0.63));
                    vec3 Llow = normalize(vec3(0.32, 0.18, 0.93));
                    float NdotV = max(dot(N, V), 0.001);
                    float NdotLsun = max(dot(N, Lsun), 0.0);
                    float NdotLlow = max(dot(N, Llow), 0.0);

                    float hemiR = N.y * 0.5 + 0.5;
                    vec3 ambientRoad = mix(vec3(0.08, 0.10, 0.14), uFillColor.rgb * 0.32 + uKeyColor.rgb * 0.28, hemiR);
                    float roadAO = 1.0 - asphaltCrevice * 0.42 * fGravel;
                    vec3 diffuse = asphaltCol * (ambientRoad * 0.80 * roadAO + uKeyColor.rgb * uKeyColor.a * NdotLsun * 0.68);

                    vec3 F0 = vec3(mix(0.035, 0.062, max(dampApron, puddleMask)));
                    vec3 Hsun = normalize(Lsun + V);
                    vec3 Hlow = normalize(Llow + V);
                    float Dsun = D_GGX(max(dot(N, Hsun), 0.0), roadRough);
                    float Gsun = G_SmithSchlick(NdotV, NdotLsun, roadRough);
                    vec3 Fsun = F_Schlick(max(dot(Hsun, V), 0.0), F0);
                    vec3 specSun = (Dsun * Gsun * Fsun) / max(4.0 * NdotV * NdotLsun, 0.001) * NdotLsun;

                    // Anisotropic elongated low-angle sunset reflection stretched toward camera
                    float stretch = max(dot(N, Hlow), 0.0001);
                    float anisoPow = mix(52.0, 7.0, roadRough);
                    float anisoSpec = pow(stretch, anisoPow) * (1.0 - roadRough * 0.82) * (0.28 + 0.72 * max(tireWear, puddleMask));
                    vec3 specLow = mix(uRimColor.rgb, uKeyColor.rgb, 0.48) * anisoSpec * (0.35 + 0.75 * NdotLlow);

                    // Schlick Fresnel + simulated SSR sky & elongated trackside lamp streaks
                    vec3 R = reflect(-V, N);
                    R = normalize(mix(R, reflect(-V, Ngeom), puddleMask * 0.55));
                    vec3 Fenv = F_SchlickRough(NdotV, F0, roadRough);
                    vec3 ssrEnv = sampleSkyAndLightsEnv(R, vWorldPos, roadRough, 1.0);
                    float ssrStrength = (1.0 - roadRough * 0.86) * (0.28 + 0.72 * max(puddleMask, max(dampApron * 0.65, tireWear * 0.45)));
                    float grazingLift = 0.25 + 1.15 * pow(max(1.0 - dot(Ngeom, V), 0.0001), 3.2);
                    vec3 ssrContrib = ssrEnv * Fenv * ssrStrength * grazingLift;

                    vec3 lit = diffuse
                        + uKeyColor.rgb * uKeyColor.a * specSun * 0.72
                        + specLow
                        + ssrContrib;

                    lit += uRimColor.rgb * (uSpeedNorm * 0.06) * puddleMask * pow(max(1.0 - NdotV, 0.0001), 3.0);
                    lit = lit / (lit + vec3(0.74)) * 1.42;

                    float fogR = clamp(exp(-pow(distToCam * uFogDensity, 2.0)), 0.0, 1.0);
                    fragColor = vec4(mix(uFogColor, lit, fogR), 1.0);
                    return;
                }

                // General surface procedural grain (must execute BEFORE divergent emissive/rubber returns!)
                float fSurf = aaFade(fwWorldXZ * 3.8, 0.16, 0.72);
                float fFlake = aaFade(fwLocal * 36.0, 0.14, 0.62);
                float sSurf = mix(0.5, simplex2D(vWorldPos.xz * 2.1 + vWorldPos.y * 2.3), fSurf);
                vec3 wSurf = mix(vec3(0.42, 0.25, 0.5), worley2D(vWorldPos.xz * 3.8 + vWorldPos.y * 3.1), fSurf);
                float flakeNoise = mix(0.5, worley2D(vLocalPos.xz * 34.0 + vLocalPos.y * 29.0).z, fFlake);
                float surfHeight = (1.0 - wSurf.x) * 0.48 * fSurf + (sSurf - 0.5) * 0.45 * fSurf;
                float dSurfHdx = 0.0;
                float dSurfHdy = 0.0;
                #ifdef DERIVATIVES_SUPPORTED
                dSurfHdx = dFdx(surfHeight);
                dSurfHdy = dFdy(surfHeight);
                #endif

                // ------------------------------------------------------------------
                // 3. Emissive path (LED lights, taillights, neon pickups, sparks)
                // ------------------------------------------------------------------
                if (emissive > 0.01) {
                    float pulse = 1.0 + 0.05 * sin(uTime * 2.6) + 0.36 * uRevIntensity;
                    float boost = emissive > 1.05 ? (emissive * 1.28) : emissive;
                    vec3 emCol = baseColor * (boost * pulse);
                    if (emissive > 1.15) {
                        emCol += vec3(0.14) * (emCol / (emCol + vec3(1.0)));
                    }
                    float fogE = clamp(exp(-pow(distToCam * (uFogDensity * 0.62), 2.0)), 0.0, 1.0);
                    vec3 finalEm = mix(uFogColor, emCol, fogE);
                    if (uReflectionPass > 0.5) {
                        float fade = clamp(1.0 + vWorldPos.y * 0.65, 0.0, 0.72);
                        fragColor = vec4(finalEm * 0.85, vColor.a * fade);
                    } else {
                        fragColor = vec4(finalEm, vColor.a);
                    }
                    return;
                }

                // Light rig (golden-hour key, cool sky fill, crisp rear-edge rim)
                vec3 Lkey = normalize(vec3(0.46, 0.72, 0.52));
                vec3 Lfill = normalize(vec3(-0.78, 0.44, 0.36));
                vec3 Lrim = normalize(vec3(-0.28, 0.30, -0.91));

                // ------------------------------------------------------------------
                // 4. Pure matte vulcanized rubber & tires (with fwidth AA + derivative bump!)
                // ------------------------------------------------------------------
                if (roughness > 0.94 && metallic < 0.02 && clearCoat < 0.02) {
                    vec3 ln = normalize(vLocalNormal);
                    float rad = length(vLocalPos.yz);
                    float ang = atan(vLocalPos.y, vLocalPos.z);

                    float fRub = aaFade(fwLocal * 38.0, 0.16, 0.72);
                    float micro = (simplex2D(vec2(ang * 14.0, vLocalPos.x * 46.0 + rad * 26.0)) - 0.5) * 0.036 * fRub;
                    float rubRough = clamp(0.88 + (sSurf - 0.5) * 0.16, 0.76, 0.98);
                    vec3 rubberCol = baseColor;
                    float treadBump = 0.0;

                    if (rad > 0.25 && rad < 0.42) {
                        if (abs(ln.x) < 0.58) {
                            float xNorm = vLocalPos.x / 0.165;
                            float groove = smoothstep(0.038, 0.010, abs(abs(xNorm) - 0.36))
                                         + smoothstep(0.032, 0.008, abs(xNorm));
                            float chevPhase = fract((ang * 3.0 - abs(xNorm) * 0.65) * 3.183098);
                            float sipe = smoothstep(0.075, 0.015, abs(chevPhase - 0.5)) * smoothstep(0.14, 0.30, abs(xNorm));
                            float treadCut = clamp(groove * 0.85 + sipe * 0.34, 0.0, 1.0) * fRub;
                            rubberCol = mix(baseColor * 1.12 + vec3(micro), baseColor * 0.54, treadCut);
                            treadBump = -treadCut * 0.65;
                        } else {
                            float ring = (sin(rad * 185.0) * 0.5 + 0.5) * fRub;
                            float radialTick = smoothstep(0.75, 0.96, sin(ang * 40.0)) * smoothstep(0.28, 0.33, rad) * fRub;
                            rubberCol = baseColor * (0.94 + ring * 0.07 + radialTick * 0.05) + vec3(micro * 0.7);
                            treadBump = ring * 0.25 + radialTick * 0.18;
                        }
                    } else {
                        rubberCol = baseColor + vec3(micro * 0.5);
                    }

                    // Perturb rubber normal slightly using precomputed world surface gradient + subtle micro grain
                    vec3 Nrub = perturbNormalFromDerivs(Ngeom, dPdx, dPdy, dSurfHdx * 0.55, dSurfHdy * 0.55, 0.24 * fRub);
                    float diffKeyR = max(dot(Nrub, Lkey), 0.0);
                    float diffFillR = max(dot(Nrub, Lfill), 0.0);
                    float diffRimR = max(dot(Nrub, Lrim), 0.0);
                    float hemiM = Nrub.y * 0.5 + 0.5;
                    vec3 ambM = mix(vec3(0.05, 0.055, 0.065), uKeyColor.rgb * 0.36 + uFillColor.rgb * 0.30, hemiM) * uAmbientStrength;
                    vec3 diffM = ambM
                        + uKeyColor.rgb * uKeyColor.a * diffKeyR * 0.66
                        + uFillColor.rgb * uFillColor.a * diffFillR * 0.38
                        + uRimColor.rgb * uRimColor.a * diffRimR * 0.16;
                    vec3 finalRubber = clamp(rubberCol, vec3(0.015), vec3(0.26)) * diffM * (0.92 + treadBump * 0.08);
                    // Faint satin sheen only on high edges at grazing angle (looks like real rubber, not chalk)
                    float rubFres = pow(max(1.0 - max(dot(Nrub, V), 0.0), 0.0001), 4.2) * (1.0 - rubRough);
                    finalRubber += vec3(0.08) * rubFres;
                    finalRubber = finalRubber / (finalRubber + vec3(0.85)) * 1.26;

                    float fogM = clamp(exp(-pow(distToCam * uFogDensity, 2.0)), 0.0, 1.0);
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
                // 5. Procedural PBR Metals, Car Clearcoat Paint, Garage Concrete & Props
                // ------------------------------------------------------------------
                // Non-uniform procedural roughness map: breaks flat plastic uniformity everywhere!
                float isCarPaint = smoothstep(0.45, 0.85, clearCoat);
                float isMetal = smoothstep(0.25, 0.65, metallic);
                // Concrete / matte walls / barriers get strong porous Simplex + Worley variation
                float matteGrittyVar = ((sSurf - 0.5) * 0.24 + (1.0 - smoothstep(0.04, 0.22, wSurf.y)) * 0.16) * (1.0 - isCarPaint * 0.82);
                // Bare metals get subtle brushed/oxidized micro-roughness breakup
                float metalMicroVar = (sSurf - 0.5) * 0.12 * isMetal + (flakeNoise - 0.5) * 0.08 * isMetal * fFlake;
                float effRough = clamp(roughness + matteGrittyVar + metalMicroVar, 0.055, 0.98);

                // Real dFdx/dFdy Bump / Normal Mapping:
                //  - Strong tactile grain on concrete/garage walls/barriers
                //  - Fine machined micro-grain on bare metals
                //  - Wax-smooth outer clearcoat normal on car paint (dual-layer automotive PBR!)
                float bumpAmt = mix(0.46, 0.14, isMetal);
                bumpAmt = mix(bumpAmt, 0.02, isCarPaint); // Outer clearcoat stays razor smooth
                vec3 Nbase = perturbNormalFromDerivs(Ngeom, dPdx, dPdy, dSurfHdx, dSurfHdy, bumpAmt * fSurf);
                vec3 Ncoat = Ngeom;

                // Subtle albedo micro-variation & crevice AO on porous materials (garage floor, concrete, plastics)
                float surfaceCrevice = (1.0 - smoothstep(0.04, 0.22, wSurf.y)) * fSurf * (1.0 - isCarPaint) * (1.0 - isMetal * 0.65);
                vec3 effAlbedo = baseColor * (1.0 + (sSurf - 0.5) * 0.08 * (1.0 - isCarPaint) * fSurf);
                effAlbedo *= (1.0 - surfaceCrevice * 0.20);
                // Micro-flake sparkle inside metallic car paint base coat
                float flakeSparkle = smoothstep(0.76, 0.98, flakeNoise) * fFlake * metallic * isCarPaint;
                effAlbedo = mix(effAlbedo, effAlbedo * 1.24 + vec3(0.03), flakeSparkle * 0.35);

                float NdotV = max(dot(Nbase, V), 0.001);
                float NdotVcoat = max(dot(Ncoat, V), 0.001);

                float diffKey = max(dot(Nbase, Lkey), 0.0);
                float diffFill = max(dot(Nbase, Lfill), 0.0);
                float diffRim = max(dot(Nbase, Lrim), 0.0);

                // Hemisphere ambient bounce + subtle procedural crevice AO
                float hemi = Nbase.y * 0.5 + 0.5;
                float ao = 1.0 - surfaceCrevice * 0.35;
                vec3 ambient = mix(vec3(0.06, 0.07, 0.10), uKeyColor.rgb * 0.44 + uFillColor.rgb * 0.38, hemi) * uAmbientStrength * ao;
                vec3 diffuseFactor = ambient
                    + uKeyColor.rgb * uKeyColor.a * diffKey * 0.80
                    + uFillColor.rgb * uFillColor.a * diffFill * 0.46
                    + uRimColor.rgb * uRimColor.a * diffRim * 0.34;

                // Cook-Torrance GGX specular with metallic-tinted Schlick Fresnel
                vec3 F0 = mix(vec3(0.04), effAlbedo, metallic);
                vec3 Hkey = normalize(Lkey + V);
                vec3 Hfill = normalize(Lfill + V);
                vec3 Hrim = normalize(Lrim + V);

                float NdotLkey = max(dot(Nbase, Lkey), 0.001);
                float NdotLfill = max(dot(Nbase, Lfill), 0.001);
                float NdotLrim = max(dot(Nbase, Lrim), 0.001);

                float Dk = D_GGX(max(dot(Nbase, Hkey), 0.0), effRough);
                float Gk = G_SmithSchlick(NdotV, NdotLkey, effRough);
                vec3 Fk = F_Schlick(max(dot(Hkey, V), 0.0), F0);
                vec3 specKey = (Dk * Gk * Fk) / max(4.0 * NdotV * NdotLkey, 0.001) * diffKey;

                float Df = D_GGX(max(dot(Nbase, Hfill), 0.0), effRough);
                float Gf = G_SmithSchlick(NdotV, NdotLfill, effRough);
                vec3 Ff = F_Schlick(max(dot(Hfill, V), 0.0), F0);
                vec3 specFill = (Df * Gf * Ff) / max(4.0 * NdotV * NdotLfill, 0.001) * diffFill * 0.55;

                float Dr = D_GGX(max(dot(Nbase, Hrim), 0.0), effRough);
                float Gr = G_SmithSchlick(NdotV, NdotLrim, effRough);
                vec3 Fr = F_Schlick(max(dot(Hrim, V), 0.0), F0);
                vec3 specRim = (Dr * Gr * Fr) / max(4.0 * NdotV * NdotLrim, 0.001) * diffRim * 0.85;

                vec3 specular = uKeyColor.rgb * uKeyColor.a * specKey
                    + uFillColor.rgb * uFillColor.a * specFill
                    + uRimColor.rgb * uRimColor.a * specRim;

                // Image-based Fresnel environment reflection (modulated by procedural roughness!)
                vec3 Rbase = reflect(-V, Nbase);
                vec3 FenvBase = F_SchlickRough(NdotV, F0, effRough);
                vec3 envBase = sampleSkyAndLightsEnv(Rbase, vWorldPos, effRough, 0.0);
                vec3 envMetal = envBase * FenvBase * (0.20 + 0.80 * metallic) * (1.0 - effRough * 0.65);

                // Dedicated smooth automotive Clearcoat outer layer (GRID 2 dual-lobe paint look!)
                vec3 Rcoat = reflect(-V, Ncoat);
                float Fcoat = 0.04 + 0.96 * pow(max(1.0 - NdotVcoat, 0.0001), 5.0);
                vec3 envCoat = sampleSkyAndLightsEnv(Rcoat, vWorldPos, 0.08, 0.0);
                vec3 clearCoatTerm = envCoat * (clearCoat * (0.14 + 0.92 * Fcoat));

                // Sharp grazing sunset/studio rim accent weighted by smoothness & clearcoat
                float rimMask = pow(max(1.0 - NdotVcoat, 0.0001), 3.0);
                vec3 rimEdge = uRimColor.rgb * uRimColor.a * rimMask * (0.04 + 0.44 * (1.0 - effRough) + 0.56 * clearCoat);

                // Metallic conductors conserve energy by absorbing diffuse into tinted reflection
                vec3 color = effAlbedo * diffuseFactor * (1.0 - metallic * 0.62)
                    + specular
                    + envMetal
                    + clearCoatTerm
                    + rimEdge;

                // Filmic tone compression
                color = color / (color + vec3(0.76)) * 1.48;

                float fogFactor = clamp(exp(-pow(distToCam * uFogDensity, 2.0)), 0.0, 1.0);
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
