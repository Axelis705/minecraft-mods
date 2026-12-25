#version 330
#extension GL_ARB_separate_shader_objects : require

// Lo que va a resplandecer: lo que da luz (el terreno lo deja escrito en la transparencia) y lo muy claro.
#include <axelis_core:ax26_datos.glsl>

uniform sampler2D Entrada;
uniform sampler2D Fondo;

layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 fragColor;

vec3 toma(vec2 s) {
    vec4 c = texture(Entrada, s);
    float cielo = step(textureLod(Fondo, s, 0.0).r, 0.0);
    float propio = (1.0 - clamp(c.a, 0.0, 1.0)) * (1.0 - cielo * (Modo > 1.5 && Lluvia < 0.05 ? 0.0 : 1.0));
    float claro = dot(c.rgb, vec3(0.45, 0.45, 0.10)) * 0.75 + max(c.r, c.g) * 0.25;
    float extra = max(claro - AxMas.z, 0.0) / max(1.0 - AxMas.z, 0.05) * mix(0.35, 0.25, cielo);
    return c.rgb * clamp(propio * 2.2 + extra, 0.0, 1.0);
}

void main() {
    vec2 p = 1.0 / vec2(textureSize(Entrada, 0));
    fragColor = vec4((toma(uv + p * vec2(-1.0, -1.0)) + toma(uv + p * vec2(1.0, -1.0)) + toma(uv + p * vec2(-1.0, 1.0))
            + toma(uv + p * vec2(1.0, 1.0))) * 0.25, 1.0);
}
