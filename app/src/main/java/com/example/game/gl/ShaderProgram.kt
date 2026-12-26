package com.example.game.gl

import android.opengl.GLES30
import android.util.Log

class ShaderProgram(vertexSrc: String, fragmentSrc: String) {
    val programId: Int

    init {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
        programId = GLES30.glCreateProgram()
        GLES30.glAttachShader(programId, vs)
        GLES30.glAttachShader(programId, fs)
        GLES30.glLinkProgram(programId)

        val status = IntArray(1)
        GLES30.glGetProgramiv(programId, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(programId)
            Log.e("ShaderProgram", "Link failed: $log")
            GLES30.glDeleteProgram(programId)
            throw RuntimeException("Shader link error: $log")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
    }

    fun use() {
        GLES30.glUseProgram(programId)
    }

    fun uniform(name: String): Int = GLES30.glGetUniformLocation(programId, name)

    fun release() {
        GLES30.glDeleteProgram(programId)
    }

    private fun compileShader(type: Int, src: String): Int {
        val id = GLES30.glCreateShader(type)
        GLES30.glShaderSource(id, src)
        GLES30.glCompileShader(id)
        val status = IntArray(1)
        GLES30.glGetShaderiv(id, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(id)
            Log.e("ShaderProgram", "Compile failed ($type): $log")
            GLES30.glDeleteShader(id)
            throw RuntimeException("Shader compile error: $log")
        }
        return id
    }

    companion object {
        // Cook-Torrance / GGX inspired PBR-lite shader for realistic brushed steel, wet concrete & tactical lighting
        const val PBR_VERTEX_SHADER = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;

uniform mat4 uMVP;
uniform mat4 uModel;
uniform mat3 uNormalMat;
uniform vec2 uUvScale;

out vec3 vWorldPos;
out vec3 vWorldNormal;
out vec2 vUv;

void main() {
    vec4 wp = uModel * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vWorldNormal = normalize(uNormalMat * aNormal);
    vUv = aUv * uUvScale;
    gl_Position = uMVP * vec4(aPos, 1.0);
}
"""

        const val PBR_FRAGMENT_SHADER = """#version 300 es
precision highp float;

in vec3 vWorldPos;
in vec3 vWorldNormal;
in vec2 vUv;

uniform sampler2D uTex;
uniform int uUseTex;
uniform vec4 uBaseColor;      // RGB + alpha
uniform float uMetallic;      // 0..1
uniform float uRoughness;     // 0.08..1.0
uniform float uEmissive;      // 0..3.0
uniform vec3 uEmissiveColor;
uniform vec3 uCamPos;

// Key overhead light (warm halogen) + fill light (cool steel)
uniform vec3 uLightDir;
uniform vec3 uLightColor;
uniform vec3 uFillDir;
uniform vec3 uFillColor;

// Dynamic muzzle flash / explosion point light
uniform vec3 uPointPos;
uniform vec3 uPointColor;
uniform float uPointIntensity;

// Atmospheric fog (bunker depth)
uniform vec3 uFogColor;
uniform float uFogDensity;
uniform float uIsViewModel;   // 1.0 skips world fog for razor-sharp M4A1 weapon

out vec4 fragColor;

float distributionGGX(float NdotH, float rough) {
    float a = rough * rough;
    float a2 = a * a;
    float d = (NdotH * NdotH) * (a2 - 1.0) + 1.0;
    return a2 / max(3.14159265 * d * d, 0.0005);
}

vec3 fresnelSchlick(float cosTheta, vec3 F0) {
    return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
}

vec3 evalDirLight(vec3 N, vec3 V, vec3 L, vec3 lightCol, vec3 albedo, vec3 F0, float metal, float rough) {
    vec3 H = normalize(V + L);
    float NdotL = max(dot(N, L), 0.0);
    if (NdotL <= 0.0) return vec3(0.0);
    float NdotV = max(dot(N, V), 0.001);
    float NdotH = max(dot(N, H), 0.0);
    float VdotH = max(dot(V, H), 0.0);

    float D = distributionGGX(NdotH, rough);
    vec3 F = fresnelSchlick(VdotH, F0);
    float k = (rough + 1.0);
    k = (k * k) * 0.125;
    float G = (NdotV / (NdotV * (1.0 - k) + k)) * (NdotL / (NdotL * (1.0 - k) + k));

    vec3 spec = (D * F * G) / max(4.0 * NdotV * NdotL, 0.001);
    vec3 kD = (1.0 - F) * (1.0 - metal);
    return (kD * albedo / 3.14159265 + spec) * lightCol * NdotL;
}

void main() {
    vec4 texCol = (uUseTex == 1) ? texture(uTex, vUv) : vec4(1.0);
    vec3 albedo = uBaseColor.rgb * texCol.rgb;
    float alpha = uBaseColor.a * texCol.a;

    // Subtle texture-driven roughness variation for wet concrete / brushed gunmetal realism
    float rough = uRoughness;
    if (uUseTex == 1) {
        float lum = dot(texCol.rgb, vec3(0.299, 0.587, 0.114));
        rough = clamp(uRoughness + (0.5 - lum) * 0.24, 0.08, 0.96);
    }

    vec3 N = normalize(vWorldNormal);
    vec3 V = normalize(uCamPos - vWorldPos);
    vec3 F0 = mix(vec3(0.04), albedo, uMetallic);

    // Hemisphere ambient irradiance (cool bunker ceiling vs dark concrete bounce)
    float upFactor = N.y * 0.5 + 0.5;
    vec3 hemi = mix(vec3(0.09, 0.10, 0.12), vec3(0.26, 0.30, 0.36), upFactor);
    vec3 ambient = hemi * albedo * (1.0 - uMetallic * 0.42);
    // Subtle metallic environment reflection sheen for gunmetal & chrome parts
    vec3 R = reflect(-V, N);
    float envSpec = pow(clamp(R.y * 0.5 + 0.5, 0.0, 1.0), mix(14.0, 2.0, rough));
    ambient += mix(vec3(0.02), vec3(0.35, 0.42, 0.52), uMetallic) * envSpec * (1.0 - rough * 0.72);

    // Main + fill lights
    vec3 color = ambient;
    color += evalDirLight(N, V, normalize(uLightDir), uLightColor, albedo, F0, uMetallic, rough);
    color += evalDirLight(N, V, normalize(uFillDir), uFillColor, albedo, F0, uMetallic, rough);

    // Dynamic point light (muzzle flash / drum explosion illuminating gun rails & bunker walls!)
    if (uPointIntensity > 0.001) {
        vec3 toP = uPointPos - vWorldPos;
        float distSq = dot(toP, toP);
        float atten = uPointIntensity / (1.0 + distSq * 0.28);
        if (atten > 0.003) {
            vec3 L = normalize(toP);
            color += evalDirLight(N, V, L, uPointColor * atten, albedo, F0, uMetallic, rough);
        }
    }

    // Subtle cinematic rim lighting (spy movie silhouette edge glow)
    float rim = pow(clamp(1.0 - max(dot(N, V), 0.0), 0.0, 1.0), 3.4);
    color += vec3(0.24, 0.31, 0.40) * rim * (0.35 + uMetallic * 0.55);

    // Emissive accents (head-visor, exit sign, holographic dots, laser emitters)
    color += uEmissiveColor * uEmissive;

    // Distance atmospheric fog in bunker world
    if (uIsViewModel < 0.5) {
        float dist = length(uCamPos - vWorldPos);
        float fogAmt = 1.0 - exp(-uFogDensity * uFogDensity * dist * dist);
        color = mix(color, uFogColor, clamp(fogAmt, 0.0, 0.92));
    }

    // ACES-inspired filmic tone mapping + subtle gamma
    color = (color * (2.51 * color + 0.03)) / (color * (2.43 * color + 0.59) + 0.14);
    color = pow(clamp(color, 0.0, 1.0), vec3(1.0 / 2.2));

    fragColor = vec4(color, alpha);
}
"""

        // Unlit / additive VFX shader for muzzle flashes, tracers, sparks, smoke, holo reticle & laser beam
        const val UNLIT_VERTEX_SHADER = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;

uniform mat4 uMVP;

out vec2 vUv;

void main() {
    vUv = aUv;
    gl_Position = uMVP * vec4(aPos, 1.0);
}
"""

        const val UNLIT_FRAGMENT_SHADER = """#version 300 es
precision highp float;

in vec2 vUv;

uniform sampler2D uTex;
uniform int uUseTex;
uniform vec4 uColor;

out vec4 fragColor;

void main() {
    vec4 t = (uUseTex == 1) ? texture(uTex, vUv) : vec4(1.0);
    fragColor = t * uColor;
}
"""
    }
}
