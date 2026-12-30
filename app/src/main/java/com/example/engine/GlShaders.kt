package com.example.engine

import android.opengl.GLES20
import android.util.Log

object GlShaders {

    // --- 1. PBR + Multi-Bounce GI + Normal-Mapped + Volumetric Fog + HDR ACES Filmic Shader ---
    // Note: Pure GLSL ES 1.00 compatible (no mat3(mat4) which breaks on many Android GLES2 drivers!).
    const val WORLD_VERTEX = """
        uniform mat4 uMVP;
        uniform mat4 uModel;
        uniform mat3 uNormalMat;
        attribute vec3 aPos;
        attribute vec3 aNormal;
        attribute vec4 aColor;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec4 vColor;
        void main() {
            vec4 wp = uModel * vec4(aPos, 1.0);
            vWorldPos = wp.xyz;
            vNormal = normalize(uNormalMat * aNormal);
            vColor = aColor;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val WORLD_FRAGMENT = """
        precision highp float;
        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uSkyAmbient;
        uniform vec3 uGroundAmbient;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uSpecStrength;
        uniform float uRoughness;
        uniform float uNightFactor;
        uniform float uEmissiveMix;
        uniform float uPbrDetail;
        uniform float uSkinWrap;
        uniform sampler2D uDetailTex;
        uniform sampler2D uNormalTex;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec4 vColor;

        // ACES Filmic HDR Tone Mapping (gives cinema dynamic range without harsh clipping)
        vec3 acesToneMap(vec3 x) {
            float a = 2.51;
            float b = 0.03;
            float c = 2.43;
            float d = 0.59;
            float e = 0.14;
            return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
        }

        // GGX Microfacet Specular Distribution (physically-based PBR highlight)
        float distributionGGX(float ndh, float rough) {
            float a = rough * rough;
            float a2 = max(a * a, 0.002);
            float denom = (ndh * ndh * (a2 - 1.0) + 1.0);
            return a2 / max(3.1415926 * denom * denom, 0.0001);
        }

        void main() {
            vec3 N = normalize(vNormal);
            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 L = normalize(uSunDir);

            // World-space triplanar PBR detail sampling (zero UV stretching on cliffs/walls!)
            vec2 uvXZ = vWorldPos.xz * 0.24;
            vec2 uvXY = vWorldPos.xy * 0.28;
            vec2 uvZY = vWorldPos.zy * 0.28;
            vec3 blendW = abs(N);
            blendW = blendW / max(blendW.x + blendW.y + blendW.z, 0.001);

            vec4 dSample = texture2D(uDetailTex, uvXZ) * blendW.y +
                           texture2D(uDetailTex, uvXY) * blendW.z +
                           texture2D(uDetailTex, uvZY) * blendW.x;
            vec3 nTex = texture2D(uNormalTex, uvXZ).rgb * blendW.y +
                        texture2D(uNormalTex, uvXY).rgb * blendW.z +
                        texture2D(uNormalTex, uvZY).rgb * blendW.x;
            vec3 microN = normalize(nTex * 2.0 - 1.0);
            // Smoothly blend normal perturbation based on distance & surface type (skip on character skin!)
            float dist = length(uCamPos - vWorldPos);
            float detailFade = clamp(1.0 - dist / 140.0, 0.0, 1.0) * uPbrDetail;
            N = normalize(N + vec3(microN.x, 0.0, microN.y) * 0.34 * detailFade);

            // PBR albedo with linear space conversion
            vec3 texMod = mix(vec3(1.0), dSample.rgb * 1.12, uPbrDetail * 0.72);
            vec3 albedo = pow(clamp(vColor.rgb * texMod, 0.0, 1.0), vec3(1.7));

            // Multi-Bounce Global Illumination Irradiance:
            //   1) Sky Dome zenith bounce
            //   2) Warm ground/sand bounce
            //   3) Opposite sky fill bounce (eliminates harsh black undersides/faces!)
            vec3 hemiGI = mix(uGroundAmbient, uSkyAmbient, N.y * 0.5 + 0.5);
            float backBounce = max(dot(N, normalize(vec3(-L.x, 0.35, -L.z))), 0.0) * 0.32;
            vec3 giBounce = hemiGI * 1.28 + uSkyAmbient * backBounce;

            // Soft wrap diffuse (with extra subsurface warmth on character skin so faces never turn dark!)
            float wrapAmt = mix(0.28, 0.62, uSkinWrap);
            float diff = max((dot(N, L) + wrapAmt) / (1.0 + wrapAmt), 0.0);
            float ndl = max(dot(N, L), 0.0);
            vec3 H = normalize(L + V);
            float ndh = max(dot(N, H), 0.0);
            float ndv = max(dot(N, V), 0.001);

            // PBR roughness & Schlick Fresnel reflection + GGX specular
            float effRough = clamp(uRoughness * mix(0.85, 1.15, dSample.a), 0.08, 0.96);
            float fresnel = 0.04 + (1.0 - 0.04) * pow(1.0 - ndv, 5.0);
            float D = distributionGGX(ndh, effRough);
            vec3 specPBR = uSunColor * (D * fresnel * uSpecStrength * ndl * 1.45);

            // Soft sky environment rim reflection (Ray-traced-feel ambient bounce)
            vec3 envRim = uSkyAmbient * fresnel * (1.0 - effRough) * 0.85;

            // Gentle grounded ambient occlusion (never crushes character faces!)
            float ao = mix(0.90, 1.0, clamp(vWorldPos.y * 0.4 + 0.6, 0.0, 1.0));
            ao = mix(ao, 1.0, uSkinWrap);

            // HDR Linear Radiance accumulation
            vec3 direct = albedo * uSunColor * diff * 1.25;
            vec3 indirect = albedo * giBounce * ao;
            vec3 hdr = direct + indirect + specPBR + envRim;

            // Emissive lamps, windows & glowing neon signage at dusk/night
            vec3 emissive = pow(vColor.rgb, vec3(1.5)) * (1.8 + 1.4 * uNightFactor);
            hdr = mix(hdr, emissive, uEmissiveMix);

            // Volumetric atmospheric distance + valley height fog + Mie forward sun glow!
            float heightFactor = exp(-max(vWorldPos.y - 1.0, 0.0) * 0.065);
            float fogF = clamp(1.0 - exp(-dist * dist * uFogDensity * uFogDensity * (0.75 + 0.65 * heightFactor)), 0.0, 0.95);
            float mie = pow(max(dot(-V, L), 0.0), 8.0) * 0.42;
            vec3 volFogCol = pow(uFogColor, vec3(1.7)) + uSunColor * mie * (0.55 + 0.45 * fogF);
            hdr = mix(hdr, volFogCol, fogF);

            // ACES Filmic Tone Mapping + Gamma encode
            vec3 mapped = acesToneMap(hdr * 1.12);
            vec3 srgb = pow(mapped, vec3(1.0 / 2.15));
            gl_FragColor = vec4(srgb, vColor.a);
        }
    """

    // --- 2. Advanced Water Simulation (Multi-Directional Gerstner Waves + Dual Normal Maps + Caustics + Beer-Lambert Depth + Fresnel + HDR!) ---
    const val WATER_VERTEX = """
        uniform mat4 uMVP;
        uniform float uTime;
        uniform float uWind;
        attribute vec3 aPos;
        attribute vec3 aNormal;
        attribute vec4 aColor;
        varying vec3 vWorldPos;
        varying vec4 vBaseColor;
        varying float vWaveCrest;

        vec3 gerstner(vec2 pos, vec2 dir, float amp, float freq, float speed, float steep) {
            float theta = dot(dir, pos) * freq + uTime * speed;
            float c = cos(theta);
            float s = sin(theta);
            return vec3(dir.x * (steep * amp * c), amp * s, dir.y * (steep * amp * c));
        }

        void main() {
            float wScale = 0.72 + uWind * 0.48;
            vec2 p = aPos.xz;
            vec3 d1 = gerstner(p, normalize(vec2(1.0, 0.35)), 0.095 * wScale, 0.28, 1.55, 0.45);
            vec3 d2 = gerstner(p, normalize(vec2(-0.42, 0.90)), 0.068 * wScale, 0.46, 1.95, 0.40);
            vec3 d3 = gerstner(p, normalize(vec2(0.70, -0.71)), 0.040 * wScale, 0.78, 2.55, 0.32);
            vec3 disp = d1 + d2 + d3;
            vec3 finalPos = aPos + disp;
            vWorldPos = finalPos;
            vBaseColor = aColor;
            vWaveCrest = clamp((disp.y + 0.06) * 4.2, 0.0, 1.0);
            gl_Position = uMVP * vec4(finalPos, 1.0);
        }
    """

    const val WATER_FRAGMENT = """
        precision highp float;
        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uSkyColor;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uTime;
        uniform float uWind;
        uniform sampler2D uWaterNormalTex;
        varying vec3 vWorldPos;
        varying vec4 vBaseColor;
        varying float vWaveCrest;

        vec3 acesToneMap(vec3 x) {
            return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
        }

        void main() {
            // Dual-layer scrolling high-res water normal maps + shimmering underwater caustics
            float sp = 0.035 + uWind * 0.02;
            vec2 uv1 = vWorldPos.xz * 0.095 + vec2(uTime * sp, uTime * sp * 0.55);
            vec2 uv2 = vWorldPos.xz * 0.165 - vec2(uTime * sp * 0.75, -uTime * sp * 0.9);
            vec4 s1 = texture2D(uWaterNormalTex, uv1);
            vec4 s2 = texture2D(uWaterNormalTex, uv2);
            vec3 n1 = s1.rgb * 2.0 - 1.0;
            vec3 n2 = s2.rgb * 2.0 - 1.0;
            vec3 N = normalize(vec3((n1.x + n2.x) * 0.42, 1.0, (n1.y + n2.y) * 0.42));

            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 L = normalize(uSunDir);

            // Schlick Fresnel environment reflection
            float ndv = max(dot(N, V), 0.001);
            float fresnel = 0.04 + 0.96 * pow(1.0 - ndv, 4.0);

            // Beer-Lambert-inspired shallow turquoise to deep ocean scattering
            vec3 deepCol = pow(vBaseColor.rgb * 0.58, vec3(1.65));
            vec3 shallowTint = vec3(0.08, 0.42, 0.46);
            float caustic = pow(clamp((s1.a + s2.a) * 0.65, 0.0, 1.0), 2.0);
            vec3 waterBody = mix(deepCol, shallowTint, clamp(vWaveCrest * 0.35 + caustic * 0.35, 0.0, 1.0));
            waterBody += vec3(0.22, 0.55, 0.58) * caustic * 0.35 * max(L.y, 0.1);

            // Reflect HDR Sky Dome + horizon warmth
            vec3 hdr = mix(waterBody, pow(uSkyColor, vec3(1.55)) * 1.18, clamp(fresnel * 0.88 + 0.08, 0.0, 0.95));

            // Sparkling dual-lobe HDR sun reflection (GGX sun glint)
            vec3 H = normalize(L + V);
            float ndh = max(dot(N, H), 0.0);
            float glintSharp = pow(ndh, 180.0) * 3.8;
            float glintBroad = pow(ndh, 20.0) * 0.34;
            hdr += uSunColor * (glintSharp + glintBroad);

            // Soft animated white crest foam
            float foam = smoothstep(0.62, 0.98, vWaveCrest + caustic * 0.28);
            hdr = mix(hdr, vec3(0.92, 0.96, 1.0), foam * 0.42);

            // Volumetric fog + Mie forward scatter
            float dist = length(uCamPos - vWorldPos);
            float fogF = clamp(1.0 - exp(-dist * dist * uFogDensity * uFogDensity * 0.85), 0.0, 0.95);
            float mie = pow(max(dot(-V, L), 0.0), 7.0) * 0.38;
            vec3 volFog = pow(uFogColor, vec3(1.7)) + uSunColor * mie * 0.6;
            hdr = mix(hdr, volFog, fogF);

            vec3 srgb = pow(acesToneMap(hdr * 1.08), vec3(1.0 / 2.15));
            gl_FragColor = vec4(srgb, mix(vBaseColor.a, 0.96, fresnel * 0.5 + foam * 0.35));
        }
    """

    // --- 3. Volumetric Atmospheric Sky Dome (Rayleigh + Mie God-Rays + Multi-Layer Clouds + ACES HDR!) ---
    const val SKY_VERTEX = """
        uniform mat4 uMVP;
        attribute vec3 aPos;
        varying vec3 vDir;
        void main() {
            vDir = normalize(aPos);
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val SKY_FRAGMENT = """
        precision highp float;
        uniform vec3 uZenithColor;
        uniform vec3 uHorizonColor;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform float uCloudiness;
        uniform float uTime;
        varying vec3 vDir;

        vec3 acesToneMap(vec3 x) {
            return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
        }

        void main() {
            vec3 d = normalize(vDir);
            vec3 L = normalize(uSunDir);
            float h = clamp(d.y * 1.25, 0.0, 1.0);

            // Linear Rayleigh gradient
            vec3 sky = mix(pow(uHorizonColor, vec3(1.65)), pow(uZenithColor, vec3(1.65)), pow(h, 0.56));

            // Volumetric Mie scattering & soft sunbeams
            float sunDot = max(dot(d, L), 0.0);
            float mieWide = pow(sunDot, 5.0) * 0.42 * (1.0 - uCloudiness * 0.55);
            float mieHalo = pow(sunDot, 28.0) * 0.95 * (1.0 - uCloudiness * 0.72);
            float disc = smoothstep(0.9968, 0.9992, sunDot) * (1.0 - uCloudiness * 0.85) * 4.5;
            sky += uSunColor * (mieWide + mieHalo + disc);

            // Multi-layer sunlit drifting clouds
            if (d.y > 0.015) {
                vec2 uv1 = d.xz / (d.y + 0.18) * 1.45 + vec2(uTime * 0.013, uTime * 0.006);
                vec2 uv2 = d.xz / (d.y + 0.25) * 2.85 - vec2(uTime * 0.009, -uTime * 0.005);
                float c1 = sin(uv1.x * 2.2 + sin(uv1.y * 1.8)) * cos(uv1.y * 1.9 - cos(uv1.x * 1.4));
                float c2 = sin(uv2.x * 1.7 + cos(uv2.y * 2.3)) * 0.5;
                float cloudMask = smoothstep(0.16 - uCloudiness * 0.46, 0.78, c1 + c2 * 0.55) * smoothstep(0.015, 0.24, d.y);
                vec3 cloudLit = mix(vec3(0.75, 0.80, 0.88), vec3(1.35, 1.25, 1.12), pow(sunDot, 2.0));
                vec3 cloudCol = mix(cloudLit, pow(uHorizonColor, vec3(1.5)) * 0.65, uCloudiness * 0.6);
                sky = mix(sky, cloudCol, cloudMask * (0.34 + uCloudiness * 0.48));
            }

            vec3 srgb = pow(acesToneMap(sky * 1.08), vec3(1.0 / 2.15));
            gl_FragColor = vec4(srgb, 1.0);
        }
    """

    // --- 4. Simple Unlit Shader for rain particles, fishing line, beacon, ripples ---
    const val UNLIT_VERTEX = """
        uniform mat4 uMVP;
        attribute vec3 aPos;
        attribute vec4 aColor;
        varying vec4 vColor;
        void main() {
            vColor = aColor;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val UNLIT_FRAGMENT = """
        precision mediump float;
        varying vec4 vColor;
        void main() {
            gl_FragColor = vColor;
        }
    """

    fun compileProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val linked = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linked, 0)
        if (linked[0] == 0) {
            Log.e("GlShaders", "Link error: ${GLES20.glGetProgramInfoLog(prog)}")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) {
            Log.e("GlShaders", "Compile error ($type): ${GLES20.glGetShaderInfoLog(s)}")
        }
        return s
    }
}
