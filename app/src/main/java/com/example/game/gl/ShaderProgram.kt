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
        const val SHADOW_VERTEX_SHADER = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
uniform mat4 uLightMVP;
void main() {
    gl_Position = uLightMVP * vec4(aPos, 1.0);
}
"""

        const val SHADOW_FRAGMENT_SHADER = """#version 300 es
precision mediump float;
void main() { }
"""

        const val PBR_VERTEX_SHADER = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;

uniform mat4 uMVP;
uniform mat4 uModel;
uniform mat4 uLightVP;
uniform mat3 uNormalMat;
uniform vec2 uUvScale;

out vec3 vWorldPos;
out vec3 vWorldNormal;
out vec2 vUv;
out vec4 vShadowPos;

void main() {
    vec4 wp = uModel * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vWorldNormal = normalize(uNormalMat * aNormal);
    vUv = aUv * uUvScale;
    vShadowPos = uLightVP * wp;
    gl_Position = uMVP * vec4(aPos, 1.0);
}
"""

        const val PBR_FRAGMENT_SHADER = """#version 300 es
precision highp float;

in vec3 vWorldPos;
in vec3 vWorldNormal;
in vec2 vUv;
in vec4 vShadowPos;

uniform sampler2D uTex;
uniform sampler2D uShadowMap;
uniform int uUseTex;
uniform int uShadowEnabled;
uniform float uBumpStrength;
uniform vec4 uBaseColor;
uniform float uMetallic;
uniform float uRoughness;
uniform float uEmissive;
uniform vec3 uEmissiveColor;
uniform vec3 uCamPos;

uniform vec3 uLightDir;
uniform vec3 uLightColor;
uniform vec3 uFillDir;
uniform vec3 uFillColor;

uniform vec3 uPointPos;
uniform vec3 uPointColor;
uniform float uPointIntensity;

uniform vec3 uFogColor;
uniform float uFogDensity;
uniform float uIsViewModel;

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

float calcShadow(vec4 sp, vec3 N, vec3 L) {
    if (uShadowEnabled == 0) return 1.0;
    vec3 proj = sp.xyz / max(sp.w, 0.0001);
    proj = proj * 0.5 + 0.5;
    if (proj.x < 0.01 || proj.x > 0.99 || proj.y < 0.01 || proj.y > 0.99 || proj.z > 1.0) return 1.0;
    float bias = max(0.0032 * (1.0 - max(dot(N, L), 0.0)), 0.0010);
    float texel = 1.0 / 1024.0;
    float sh = 0.0;
    // 5-tap PCF soft shadow kernel
    sh += (proj.z - bias > texture(uShadowMap, proj.xy).r) ? 0.0 : 1.0;
    sh += (proj.z - bias > texture(uShadowMap, proj.xy + vec2(texel, texel)).r) ? 0.0 : 1.0;
    sh += (proj.z - bias > texture(uShadowMap, proj.xy + vec2(-texel, texel)).r) ? 0.0 : 1.0;
    sh += (proj.z - bias > texture(uShadowMap, proj.xy + vec2(texel, -texel)).r) ? 0.0 : 1.0;
    sh += (proj.z - bias > texture(uShadowMap, proj.xy + vec2(-texel, -texel)).r) ? 0.0 : 1.0;
    return sh * 0.2;
}

void main() {
    vec4 texCol = (uUseTex == 1) ? texture(uTex, vUv) : vec4(1.0);
    // Decode sRGB procedural textures into linear space so ACES + gamma encode never washes out the scene
    vec3 texLin = (uUseTex == 1) ? pow(max(texCol.rgb, vec3(0.0)), vec3(2.2)) : vec3(1.0);
    vec3 albedo = uBaseColor.rgb * texLin;
    float alpha = uBaseColor.a * texCol.a;

    vec3 N = normalize(vWorldNormal);
    float rough = uRoughness;
    if (uUseTex == 1) {
        float lum = dot(texCol.rgb, vec3(0.299, 0.587, 0.114));
        rough = clamp(uRoughness + (0.5 - lum) * 0.28, 0.08, 0.95);
        // Smooth, noise-free Mikkelsen surface-gradient bump (never normalizes tiny 2x2 quad noise!)
        if (uBumpStrength > 0.001) {
            float dHdx = dFdx(lum);
            float dHdy = dFdy(lum);
            vec3 dPdx = dFdx(vWorldPos);
            vec3 dPdy = dFdy(vWorldPos);
            vec3 r1 = cross(dPdy, N);
            vec3 r2 = cross(N, dPdx);
            float fDet = dot(dPdx, r1);
            if (abs(fDet) > 1e-10) {
                float distFade = (uIsViewModel < 0.5) ? (1.0 / (1.0 + length(uCamPos - vWorldPos) * 0.18)) : 1.0;
                vec3 surfGrad = sign(fDet) * (dHdx * r1 + dHdy * r2) / max(abs(fDet), 1e-6);
                float bScale = (uIsViewModel > 0.5) ? 0.0044 : 0.015;
                vec3 bOff = surfGrad * (uBumpStrength * bScale * distFade);
                float bLen = length(bOff);
                if (bLen > 0.28) bOff *= (0.28 / bLen);
                N = normalize(N - bOff);
            }
        }
    }

    vec3 V = normalize(uCamPos - vWorldPos);
    vec3 F0 = mix(vec3(0.04), albedo, uMetallic);

    // High-contrast industrial daylight skylight ambient + grounded corner AO
    float upFactor = N.y * 0.5 + 0.5;
    vec3 hemi = mix(vec3(0.048, 0.052, 0.060), vec3(0.24, 0.26, 0.30), upFactor);
    float ao = 1.0;
    if (uIsViewModel < 0.5 && vWorldPos.y < 0.85) {
        float edgeWall = min(22.0 - abs(vWorldPos.x), min(abs(vWorldPos.z + 46.0), abs(18.0 - vWorldPos.z)));
        ao = clamp(0.46 + edgeWall * 0.28, 0.46, 1.0);
    }
    vec3 ambient = hemi * albedo * ao * (1.0 - uMetallic * 0.52);

    // Overhead skylight specular environment reflection
    vec3 R = reflect(-V, N);
    float envSpec = pow(clamp(R.y * 0.5 + 0.5, 0.0, 1.0), mix(16.0, 2.4, rough));
    float fres = pow(clamp(1.0 - max(dot(N, V), 0.0), 0.0, 1.0), 4.0);
    vec3 envColor = mix(vec3(0.025, 0.030, 0.038), vec3(0.52, 0.56, 0.62), envSpec);
    ambient += envColor * mix(fres * 0.16, 0.56, uMetallic) * (1.0 - rough * 0.78);

    vec3 L = uLightDir;
    float NdotSun = dot(N, L);
    float shadow = (uIsViewModel < 0.5 && NdotSun > 0.0) ? calcShadow(vShadowPos, N, L) : 1.0;
    shadow = mix(0.22, 1.0, shadow);

    vec3 color = ambient;
    if (NdotSun > 0.0) {
        color += evalDirLight(N, V, L, uLightColor, albedo, F0, uMetallic, rough) * shadow;
    }
    color += evalDirLight(N, V, uFillDir, uFillColor, albedo, F0, uMetallic, rough);

    // Dynamic muzzle flash / explosion point light
    if (uPointIntensity > 0.001) {
        vec3 toP = uPointPos - vWorldPos;
        float distSq = dot(toP, toP);
        float atten = uPointIntensity / (1.0 + distSq * 0.24);
        if (atten > 0.003) {
            color += evalDirLight(N, V, normalize(toP), uPointColor * atten, albedo, F0, uMetallic, rough);
        }
    }

    // Subtle metallic edge rim sheen
    float rim = pow(clamp(1.0 - max(dot(N, V), 0.0), 0.0, 1.0), 3.6);
    color += vec3(0.36, 0.40, 0.46) * rim * (0.05 + uMetallic * 0.44);

    color += uEmissiveColor * uEmissive;

    if (uIsViewModel < 0.5) {
        float dist = length(uCamPos - vWorldPos);
        float fogAmt = 1.0 - exp(-uFogDensity * uFogDensity * dist * dist);
        color = mix(color, uFogColor, clamp(fogAmt, 0.0, 0.52));
    }

    // ACES filmic tone mapping + sRGB encode
    color = (color * (2.51 * color + 0.03)) / (color * (2.43 * color + 0.59) + 0.14);
    color = pow(clamp(color, 0.0, 1.0), vec3(1.0 / 2.2));
    fragColor = vec4(color, alpha);
}
"""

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
