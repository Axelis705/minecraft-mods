#version 330
#extension GL_ARB_separate_shader_objects : require

// Sube un nivel difuminando, y le suma lo que ya había en ese nivel.
#include <axelis_core:ax26_datos.glsl>

uniform sampler2D Entrada;
uniform sampler2D Grande;

layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 p = 0.75 / vec2(textureSize(Entrada, 0));
    vec3 c = texture(Entrada, uv + p * vec2(-2.0, 0.0)).rgb + texture(Entrada, uv + p * vec2(2.0, 0.0)).rgb;
    c += texture(Entrada, uv + p * vec2(0.0, -2.0)).rgb + texture(Entrada, uv + p * vec2(0.0, 2.0)).rgb;
    c += 2.0 * (texture(Entrada, uv + p * vec2(-1.0, 1.0)).rgb + texture(Entrada, uv + p * vec2(1.0, 1.0)).rgb);
    c += 2.0 * (texture(Entrada, uv + p * vec2(-1.0, -1.0)).rgb + texture(Entrada, uv + p * vec2(1.0, -1.0)).rgb);
    vec3 r = texture(Grande, uv).rgb * (1.0 - MEZCLA * 0.45) + c / 12.0 * MEZCLA * 1.25;
    // donde hay mucha luz junta (un lago de lava) se llena sin perder su color: si no, acaba en blanco
    float m = max(r.r, max(r.g, r.b));
    r *= m > 0.7 ? (0.7 + 0.3 * (1.0 - exp(-(m - 0.7) / 0.3))) / m : 1.0;
    fragColor = vec4(r, 1.0);
}
