#version 330
#extension GL_ARB_separate_shader_objects : require

// (26.x) Lo que va a resplandecer: lo más claro de la pantalla.
uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform BrilloConfig {
    float Umbral;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

vec3 toma(vec2 s) {
    vec3 c = texture(InSampler, s).rgb;
    // (el azul del cielo cuenta poco: si no, de día resplandece entero)
    float claro = dot(c, vec3(0.45, 0.45, 0.10)) * 0.75 + max(c.r, c.g) * 0.25;
    return c * clamp((claro - Umbral) / max(1.0 - Umbral, 0.05), 0.0, 1.0);
}

void main() {
    vec2 p = 1.0 / InSize;
    fragColor = vec4((toma(texCoord + p * vec2(-1.0, -1.0)) + toma(texCoord + p * vec2(1.0, -1.0)) + toma(texCoord + p * vec2(-1.0, 1.0))
            + toma(texCoord + p * vec2(1.0, 1.0))) * 0.25, 1.0);
}
