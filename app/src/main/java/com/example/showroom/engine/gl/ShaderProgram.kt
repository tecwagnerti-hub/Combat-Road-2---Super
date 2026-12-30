package com.example.showroom.engine.gl

import android.opengl.GLES20
import android.util.Log

/**
 * High-contrast GLES 2.0/3.0 showroom shader featuring:
 *  - Metallic clear-coat dual-lobe specular lighting (GRID 2 car paint look!)
 *  - Overhead fluorescent light-bar streak highlights across curved/faceted hoods & roofs
 *  - Key + Fill + Dramatic Back-Rim lights
 *  - Hemisphere ambient bounce
 *  - Per-vertex emissive channel (LED headlights, taillights, turntable ring, garage strips)
 *  - Exponential depth fog & planar floor reflection fade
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
        val vert = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val frag = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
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

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            uniform mat3 uNormalMatrix;

            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec4 aColor;
            attribute vec4 aMaterial; // x=metallic, y=roughness, z=emissive, w=clearCoat

            varying vec3 vLocalPos;
            varying vec3 vLocalNormal;
            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec4 vColor;
            varying vec4 vMaterial;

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
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;

            uniform vec3 uCameraPos;
            uniform vec4 uKeyColor;     // rgb + intensity
            uniform vec4 uFillColor;    // rgb + intensity
            uniform vec4 uRimColor;     // rgb + intensity
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uAmbientStrength;
            uniform float uReflectionPass; // 1.0 when rendering mirrored car under floor
            uniform float uShadowPass;     // 1.0 for pure dark projected silhouette shadow
            uniform float uRoadPass;       // 1.0 for matte textured asphalt with speed motion blur
            uniform float uSpeedNorm;      // 0..1+ normalized car speed for directional road streaks
            uniform vec2 uCarForward;      // normalized XZ car heading direction
            uniform float uTime;
            uniform float uRevIntensity;

            varying vec3 vLocalPos;
            varying vec3 vLocalNormal;
            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec4 vColor;
            varying vec4 vMaterial;

            float hash21(vec2 p) {
                p = fract(p * vec2(123.34, 456.21));
                p += dot(p, p + 45.32);
                return fract(p.x * p.y);
            }

            void main() {
                // Pure unlit soft directional car-silhouette shadow pass (zero specular, zero glare!)
                if (uShadowPass > 0.5) {
                    gl_FragColor = vec4(0.012, 0.015, 0.022, vColor.a * 0.54);
                    return;
                }

                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                // Ensure consistent shading on double-sided thin blades
                if (dot(N, V) < 0.0) {
                    N = -N;
                }

                float metallic = vMaterial.x;
                float roughness = clamp(vMaterial.y, 0.05, 1.0);
                float emissive = vMaterial.z;
                float clearCoat = vMaterial.w;

                vec3 baseColor = vColor.rgb;

                // Crisp matte procedural asphalt aggregate texture with high-speed directional motion blur
                if (uRoadPass > 0.5) {
                    float distR = length(uCameraPos - vWorldPos);
                    vec3 asphaltCol = baseColor;
                    if (distR < 420.0) {
                        vec2 wp = vWorldPos.xz;
                        float blurAmt = smoothstep(0.20, 0.90, uSpeedNorm);
                        vec2 fwd = uCarForward;
                        vec2 rgt = vec2(-fwd.y, fwd.x);
                        float along = dot(wp, fwd);
                        float across = dot(wp, rgt);

                        float gFine = hash21(floor(wp * 14.0));
                        float gMed = hash21(floor(wp * 3.8));
                        float gPatch = sin(wp.x * 0.14) * cos(wp.y * 0.14) * 0.5 + 0.5;
                        float baseGrain = (gFine - 0.5) * 0.11 + (gMed - 0.5) * 0.07 + (gPatch - 0.5) * 0.04;

                        // Anisotropic longitudinal streak blur stretched along travel direction
                        float stretch = mix(10.0, 0.85, blurAmt);
                        float gStreak = hash21(floor(vec2(across * 9.5, along * stretch)));
                        float streakGrain = (gStreak - 0.5) * (0.16 + 0.11 * blurAmt);
                        float grain = mix(baseGrain, streakGrain, blurAmt * 0.85);

                        float rushBand = (sin(along * 0.55) * 0.5) * 0.036 * blurAmt * (1.0 - smoothstep(110.0, 340.0, distR));
                        float grainMask = 1.0 - smoothstep(180.0, 420.0, distR);
                        asphaltCol = clamp(baseColor + vec3(grain * 0.78 * grainMask + rushBand), 0.04, 0.36);
                    }

                    vec3 Lsun = normalize(vec3(0.46, 0.80, 0.39));
                    float ndl = max(dot(N, Lsun), 0.0);
                    float hemiR = N.y * 0.5 + 0.5;
                    vec3 lit = asphaltCol * (mix(vec3(0.16, 0.18, 0.22), uKeyColor.rgb * 0.62, hemiR) * 0.65 + uKeyColor.rgb * uKeyColor.a * ndl * 0.72);
                    lit = lit / (lit + vec3(0.85)) * 1.32;

                    float fogR = clamp(exp(-pow(distR * uFogDensity, 2.0)), 0.0, 1.0);
                    gl_FragColor = vec4(mix(uFogColor, lit, fogR), 1.0);
                    return;
                }

                // Subtle emissive-only path (LED light bars, headlights, taillights, sky dome, nitro flames)
                if (emissive > 0.01) {
                    float pulse = 1.0 + 0.06 * sin(uTime * 2.2) + 0.35 * uRevIntensity;
                    vec3 emCol = baseColor * (emissive * pulse);
                    float distE = length(uCameraPos - vWorldPos);
                    float fogE = clamp(exp(-pow(distE * (uFogDensity * 0.68), 2.0)), 0.0, 1.0);
                    vec3 finalEm = mix(uFogColor, emCol, fogE);
                    if (uReflectionPass > 0.5) {
                        float fade = clamp(1.0 + vWorldPos.y * 0.65, 0.0, 0.72);
                        gl_FragColor = vec4(finalEm * 0.85, vColor.a * fade);
                    } else {
                        gl_FragColor = vec4(finalEm, vColor.a);
                    }
                    return;
                }

                // Overhead key light, cool studio fill, and dramatic rear rim
                vec3 Lkey = normalize(vec3(0.46, 0.80, 0.39));
                vec3 Lfill = normalize(vec3(-0.78, 0.48, 0.32));
                vec3 Lrim = normalize(vec3(-0.22, 0.42, -0.88));

                float diffKey = max(dot(N, Lkey), 0.0);
                float diffFill = max(dot(N, Lfill), 0.0);
                float diffRim = max(dot(N, Lrim), 0.0);

                // Dedicated pure matte vulcanized rubber path with procedural tread & sidewall texture!
                // Runs in local object coordinates (vLocalPos) so tread rotates cleanly with the spinning wheel.
                if (roughness > 0.94 && metallic < 0.02 && clearCoat < 0.02) {
                    vec3 ln = normalize(vLocalNormal);
                    float rad = length(vLocalPos.yz);
                    float ang = atan(vLocalPos.y, vLocalPos.z);

                    // Fine vulcanized rubber micro-grain (breaks up flat shading completely)
                    float micro = (hash21(floor(vec2(ang * 90.0, vLocalPos.x * 260.0 + rad * 180.0))) - 0.5) * 0.032;
                    vec3 rubberCol = baseColor;

                    if (rad > 0.25 && rad < 0.42) {
                        if (abs(ln.x) < 0.58) {
                            // Sleek semi-slick racing tire tread: subtle shallow rain channels (no aggressive pickup lugs!)
                            float xNorm = vLocalPos.x / 0.165;
                            float groove = smoothstep(0.036, 0.010, abs(abs(xNorm) - 0.36))
                                         + smoothstep(0.030, 0.008, abs(xNorm));
                            float chevPhase = fract((ang * 3.0 - abs(xNorm) * 0.65) * 3.183098);
                            float sipe = smoothstep(0.07, 0.015, abs(chevPhase - 0.5)) * smoothstep(0.14, 0.30, abs(xNorm));
                            float treadCut = clamp(groove * 0.85 + sipe * 0.32, 0.0, 1.0);
                            rubberCol = mix(baseColor * 1.12 + vec3(micro), baseColor * 0.58, treadCut);
                        } else {
                            // Sidewall: subtle concentric molded satin ribs
                            float ring = sin(rad * 185.0) * 0.5 + 0.5;
                            float radialTick = smoothstep(0.75, 0.96, sin(ang * 40.0)) * smoothstep(0.28, 0.33, rad);
                            rubberCol = baseColor * (0.95 + ring * 0.06 + radialTick * 0.04) + vec3(micro * 0.65);
                        }
                    } else {
                        // Other pure matte rubber trims (exhaust interiors, seals, underbody)
                        rubberCol = baseColor + vec3(micro * 0.45);
                    }

                    // Pure diffuse matte lighting — ZERO specular highlight, ZERO clear-coat, ZERO rim glare!
                    float hemiM = N.y * 0.5 + 0.5;
                    vec3 ambM = mix(vec3(0.06, 0.065, 0.075), uKeyColor.rgb * 0.38 + uFillColor.rgb * 0.32, hemiM) * uAmbientStrength;
                    vec3 diffM = ambM
                        + uKeyColor.rgb * uKeyColor.a * diffKey * 0.68
                        + uFillColor.rgb * uFillColor.a * diffFill * 0.40
                        + uRimColor.rgb * uRimColor.a * diffRim * 0.14;
                    vec3 finalRubber = clamp(rubberCol, vec3(0.015), vec3(0.28)) * diffM;
                    finalRubber = finalRubber / (finalRubber + vec3(0.85)) * 1.28;

                    float distM = length(uCameraPos - vWorldPos);
                    float fogM = clamp(exp(-pow(distM * uFogDensity, 2.0)), 0.0, 1.0);
                    vec3 rgbM = mix(uFogColor, finalRubber, fogM);
                    if (uReflectionPass > 0.5) {
                        float fadeM = clamp(1.0 + vWorldPos.y * 0.88, 0.0, 0.58);
                        gl_FragColor = vec4(rgbM * 0.72, vColor.a * fadeM);
                    } else {
                        gl_FragColor = vec4(rgbM, vColor.a);
                    }
                    return;
                }

                // Hemisphere ambient bounce (bright overhead studio vs dark asphalt floor)
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(vec3(0.06, 0.07, 0.09), uKeyColor.rgb * 0.42 + uFillColor.rgb * 0.38, hemi) * uAmbientStrength;

                vec3 diffuseFactor = ambient
                    + uKeyColor.rgb * uKeyColor.a * diffKey * 0.78
                    + uFillColor.rgb * uFillColor.a * diffFill * 0.48
                    + uRimColor.rgb * uRimColor.a * diffRim * 0.32;

                // Dual specular lobes properly attenuated by roughness (matte plastics never shine like vinyl!)
                float smoothFactor = 1.0 - roughness;
                float specEnergy = smoothFactor * smoothFactor * 0.88 + metallic * 0.25 + clearCoat * 0.18;
                float shininess = mix(115.0, 12.0, roughness);
                vec3 Hkey = normalize(Lkey + V);
                vec3 Hfill = normalize(Lfill + V);
                vec3 Hrim = normalize(Lrim + V);

                float specKey = pow(max(dot(N, Hkey), 0.0), shininess);
                float specFill = pow(max(dot(N, Hfill), 0.0), shininess * 0.65);
                float specRim = pow(max(dot(N, Hrim), 0.0), mix(64.0, 12.0, roughness));

                vec3 specTint = mix(vec3(1.0), baseColor, metallic * 0.78);
                vec3 specular = specTint * specEnergy * (
                    uKeyColor.rgb * specKey * (0.45 + 0.75 * metallic) +
                    uFillColor.rgb * specFill * (0.28 + 0.45 * metallic) +
                    uRimColor.rgb * specRim * (0.48 + 0.65 * metallic)
                );

                // Fresnel & synthetic overhead fluorescent tube strip reflection for automotive paint
                float ndotv = clamp(dot(N, V), 0.0, 1.0);
                float fresnel = pow(1.0 - ndotv, 3.2);
                vec3 R = reflect(-V, N);

                // Two overhead linear garage light strips mirrored along Z + horizon softbox line
                float stripLeft = smoothstep(0.92, 0.992, 1.0 - abs(R.x + 0.38)) * smoothstep(0.15, 0.65, R.y);
                float stripRight = smoothstep(0.92, 0.992, 1.0 - abs(R.x - 0.38)) * smoothstep(0.15, 0.65, R.y);
                float stripCross = smoothstep(0.93, 0.99, 1.0 - abs(R.z)) * smoothstep(0.35, 0.78, R.y);
                float horizonBand = smoothstep(0.06, 0.0, abs(R.y - 0.08)) * 0.62;
                float studioEnv = (stripLeft + stripRight) * 0.90 + stripCross * 0.48 + horizonBand;
                vec3 lowerBounce = uFogColor * 0.55;
                vec3 upperSky = mix(uFogColor * 1.45, uKeyColor.rgb * 0.75 + vec3(0.32, 0.36, 0.42), 0.55);
                vec3 envBase = mix(lowerBounce, upperSky, smoothstep(-0.12, 0.14, R.y));
                vec3 envReflect = mix(envBase, vec3(0.94, 0.97, 1.0), clamp(studioEnv, 0.0, 1.0));

                // Subtle dual-tone metallic clear-coat Fresnel highlight
                vec3 clearCoatTerm = envReflect * (clearCoat * (0.20 + 0.74 * fresnel));
                vec3 rimEdge = uRimColor.rgb * uRimColor.a * fresnel * (0.04 + 0.28 * smoothFactor + 0.56 * clearCoat);

                // Metallic surfaces absorb more diffuse light into tinted reflection
                vec3 color = baseColor * diffuseFactor * (1.0 - metallic * 0.46)
                    + specular
                    + clearCoatTerm
                    + rimEdge;

                // Subtle soft ACES-like tone compression so highlights never look clipped
                color = color / (color + vec3(0.75)) * 1.48;

                // Ground distance fog (dense inside garage, atmospheric wide horizon on circuit)
                float dist = length(uCameraPos - vWorldPos);
                float fogFactor = clamp(exp(-pow(dist * uFogDensity, 2.0)), 0.0, 1.0);
                vec3 finalRgb = mix(uFogColor, color, fogFactor);

                if (uReflectionPass > 0.5) {
                    float depthFade = clamp(1.0 + vWorldPos.y * 0.88, 0.0, 0.58);
                    gl_FragColor = vec4(finalRgb * 0.78, vColor.a * depthFade);
                } else {
                    gl_FragColor = vec4(finalRgb, vColor.a);
                }
            }
        """
    }
}
