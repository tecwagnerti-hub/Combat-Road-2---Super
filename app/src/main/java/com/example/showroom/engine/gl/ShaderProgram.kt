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

            float valueNoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                vec2 u = f * f * (3.0 - 2.0 * f);
                float a = hash21(i);
                float b = hash21(i + vec2(1.0, 0.0));
                float c = hash21(i + vec2(0.0, 1.0));
                float d = hash21(i + vec2(1.0, 1.0));
                return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
            }

            void main() {
                // Pure unlit soft directional car-silhouette shadow pass (rich ground-hugging AO!)
                if (uShadowPass > 0.5) {
                    gl_FragColor = vec4(0.008, 0.010, 0.016, vColor.a * 0.66);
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

                // Smooth Blur / GRID 2 procedural asphalt: zero checkerboard blocks, fine micro-grain,
                // subtle rubber tire-wear sheen, and golden-orange sunset Blinn-Phong + Fresnel reflections!
                if (uRoadPass > 0.5) {
                    float distR = length(uCameraPos - vWorldPos);
                    vec2 wp = vWorldPos.xz;
                    float nearMask = 1.0 - smoothstep(45.0, 190.0, distR);
                    float midMask = 1.0 - smoothstep(95.0, 290.0, distR);

                    // Multi-frequency smooth bilinear noise (zero pixel squares!)
                    float nFine = valueNoise(wp * 4.4) * nearMask + 0.5 * (1.0 - nearMask);
                    float nMid = valueNoise(wp * 0.95) * midMask + 0.5 * (1.0 - midMask);

                    // Smooth dual-axis world-locked tire-wear variation (looks natural on straights & turns)
                    float wearZ = valueNoise(vec2(wp.x * 0.42, wp.y * 0.065));
                    float wearX = valueNoise(vec2(wp.x * 0.065, wp.y * 0.42));
                    float tireWear = smoothstep(0.32, 0.72, mix(wearZ, wearX, 0.5)) * midMask;

                    // Base matte charcoal asphalt with silky micro-aggregate & faint darker rubber tracks
                    vec3 asphaltCol = baseColor * 0.92;
                    asphaltCol += vec3((nFine - 0.5) * 0.036 * nearMask + (nMid - 0.5) * 0.028 * midMask);
                    asphaltCol = mix(asphaltCol, asphaltCol * 0.76, tireWear * 0.45);
                    asphaltCol = clamp(asphaltCol, vec3(0.035), vec3(0.28));

                    // Warm golden sunset lighting + subtle cool sky hemisphere fill
                    vec3 Lsun = normalize(vec3(0.46, 0.62, 0.63));
                    vec3 Llow = normalize(vec3(0.32, 0.22, 0.92));
                    float ndl = max(dot(N, Lsun), 0.0);
                    float hemiR = N.y * 0.5 + 0.5;
                    vec3 ambientRoad = mix(vec3(0.11, 0.13, 0.17), uFillColor.rgb * 0.34 + uKeyColor.rgb * 0.28, hemiR);
                    vec3 lit = asphaltCol * (ambientRoad * 0.78 + uKeyColor.rgb * uKeyColor.a * ndl * 0.58);

                    // Blinn-Phong + Schlick Fresnel golden sunset sheen along the road surface
                    float ndotvR = clamp(dot(N, V), 0.0, 1.0);
                    float fresnelR = pow(1.0 - ndotvR, 3.6);
                    vec3 Hlow = normalize(Llow + V);
                    vec3 Hsun = normalize(Lsun + V);
                    float glossMod = mix(0.65, 1.45, tireWear) * (0.85 + (nFine - 0.5) * 0.25);
                    float specBroad = pow(max(dot(N, Hlow), 0.0), 22.0) * 0.34 * glossMod;
                    float specCrisp = pow(max(dot(N, Hsun), 0.0), 58.0) * 0.24 * glossMod;
                    vec3 sunsetSheen = mix(uRimColor.rgb, uKeyColor.rgb, 0.48) * (specBroad + specCrisp);
                    vec3 horizonFresnel = mix(uFillColor.rgb * 0.28, uKeyColor.rgb * 0.42, 0.58) * fresnelR * (0.28 + tireWear * 0.24);
                    // Subtle warm glow reflecting right in front of the headlights/view grazing plane
                    float roadGlaze = smoothstep(0.0, 0.75, 1.0 - ndotvR) * (0.06 + 0.12 * tireWear);
                    lit += sunsetSheen + horizonFresnel + uRimColor.rgb * roadGlaze * 0.32;

                    // Soft shoulder tone-mapping for rich dark contrast without washed-out gray
                    lit = lit / (lit + vec3(0.76)) * 1.38;

                    float fogR = clamp(exp(-pow(distR * uFogDensity, 2.0)), 0.0, 1.0);
                    gl_FragColor = vec4(mix(uFogColor, lit, fogR), 1.0);
                    return;
                }

                // Emissive path with soft luminous bloom shoulder (sky dome stays crisp; taillights & pickups pop!)
                if (emissive > 0.01) {
                    float pulse = 1.0 + 0.05 * sin(uTime * 2.6) + 0.36 * uRevIntensity;
                    float boost = emissive > 1.05 ? (emissive * 1.28) : emissive;
                    vec3 emCol = baseColor * (boost * pulse);
                    // Soft bright-core bloom lift for high-intensity neon, brake lamps & sparks
                    if (emissive > 1.15) {
                        emCol += vec3(0.14) * (emCol / (emCol + vec3(1.0)));
                    }
                    float distE = length(uCameraPos - vWorldPos);
                    float fogE = clamp(exp(-pow(distE * (uFogDensity * 0.62), 2.0)), 0.0, 1.0);
                    vec3 finalEm = mix(uFogColor, emCol, fogE);
                    if (uReflectionPass > 0.5) {
                        float fade = clamp(1.0 + vWorldPos.y * 0.65, 0.0, 0.72);
                        gl_FragColor = vec4(finalEm * 0.85, vColor.a * fade);
                    } else {
                        gl_FragColor = vec4(finalEm, vColor.a);
                    }
                    return;
                }

                // Golden-hour key light, cool atmospheric fill, and crisp low sunset rear-edge rim
                vec3 Lkey = normalize(vec3(0.46, 0.72, 0.52));
                vec3 Lfill = normalize(vec3(-0.78, 0.44, 0.36));
                vec3 Lrim = normalize(vec3(-0.28, 0.30, -0.91));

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
                    vec3 ambM = mix(vec3(0.05, 0.055, 0.065), uKeyColor.rgb * 0.36 + uFillColor.rgb * 0.30, hemiM) * uAmbientStrength;
                    vec3 diffM = ambM
                        + uKeyColor.rgb * uKeyColor.a * diffKey * 0.66
                        + uFillColor.rgb * uFillColor.a * diffFill * 0.38
                        + uRimColor.rgb * uRimColor.a * diffRim * 0.16;
                    vec3 finalRubber = clamp(rubberCol, vec3(0.015), vec3(0.26)) * diffM;
                    finalRubber = finalRubber / (finalRubber + vec3(0.85)) * 1.26;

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

                // Hemisphere ambient bounce (warm golden upper sky vs cool dark road bounce)
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(vec3(0.06, 0.07, 0.10), uKeyColor.rgb * 0.44 + uFillColor.rgb * 0.38, hemi) * uAmbientStrength;

                vec3 diffuseFactor = ambient
                    + uKeyColor.rgb * uKeyColor.a * diffKey * 0.80
                    + uFillColor.rgb * uFillColor.a * diffFill * 0.46
                    + uRimColor.rgb * uRimColor.a * diffRim * 0.38;

                // Dual specular lobes properly attenuated by roughness
                float smoothFactor = 1.0 - roughness;
                float specEnergy = smoothFactor * smoothFactor * 0.96 + metallic * 0.30 + clearCoat * 0.24;
                float shininess = mix(128.0, 12.0, roughness);
                vec3 Hkey = normalize(Lkey + V);
                vec3 Hfill = normalize(Lfill + V);
                vec3 Hrim = normalize(Lrim + V);

                float specKey = pow(max(dot(N, Hkey), 0.0), shininess);
                float specFill = pow(max(dot(N, Hfill), 0.0), shininess * 0.65);
                float specRim = pow(max(dot(N, Hrim), 0.0), mix(56.0, 12.0, roughness));

                vec3 specTint = mix(vec3(1.0), baseColor, metallic * 0.74);
                vec3 specular = specTint * specEnergy * (
                    uKeyColor.rgb * specKey * (0.52 + 0.80 * metallic) +
                    uFillColor.rgb * specFill * (0.30 + 0.48 * metallic) +
                    uRimColor.rgb * specRim * (0.64 + 0.72 * metallic)
                );

                // Fresnel & synthetic sunset sky + overhead reflection ribbons for clearcoat paint
                float ndotv = clamp(dot(N, V), 0.0, 1.0);
                float fresnel = pow(1.0 - ndotv, 2.8);
                vec3 R = reflect(-V, N);

                float stripLeft = smoothstep(0.92, 0.992, 1.0 - abs(R.x + 0.38)) * smoothstep(0.15, 0.65, R.y);
                float stripRight = smoothstep(0.92, 0.992, 1.0 - abs(R.x - 0.38)) * smoothstep(0.15, 0.65, R.y);
                float stripCross = smoothstep(0.93, 0.99, 1.0 - abs(R.z)) * smoothstep(0.35, 0.78, R.y);
                float horizonBand = smoothstep(0.10, 0.0, abs(R.y - 0.06)) * 0.85;
                float studioEnv = (stripLeft + stripRight) * 0.88 + stripCross * 0.44 + horizonBand;
                vec3 lowerBounce = vec3(0.08, 0.09, 0.12);
                vec3 upperSky = mix(uRimColor.rgb * 1.15, uKeyColor.rgb * 0.82 + vec3(0.28, 0.34, 0.42), 0.48);
                vec3 envBase = mix(lowerBounce, upperSky, smoothstep(-0.14, 0.16, R.y));
                vec3 envReflect = mix(envBase, mix(uKeyColor.rgb, vec3(1.0), 0.55), clamp(studioEnv, 0.0, 1.0));

                // Rich golden-hour clearcoat Fresnel & crisp glowing orange-amber rim light along car edges!
                vec3 clearCoatTerm = envReflect * (clearCoat * (0.24 + 0.82 * fresnel));
                vec3 rimEdge = uRimColor.rgb * uRimColor.a * fresnel * (0.08 + 0.42 * smoothFactor + 0.68 * clearCoat);

                // Metallic surfaces absorb more diffuse light into tinted reflection
                vec3 color = baseColor * diffuseFactor * (1.0 - metallic * 0.48)
                    + specular
                    + clearCoatTerm
                    + rimEdge;

                // Soft ACES-like tone compression so highlights look cinematic and never flatly clipped
                color = color / (color + vec3(0.72)) * 1.50;

                // Atmospheric sunset horizon fog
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
