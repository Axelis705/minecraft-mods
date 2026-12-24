#version 330
#extension GL_ARB_separate_shader_objects : require

#include <axelis_core:ax26_datos.glsl>

uniform sampler2D Entrada;

layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 p = 1.0 / vec2(textureSize(Entrada, 0));
    vec3 c = texture(Entrada, uv).rgb * 4.0;
    c += texture(Entrada, uv + p * vec2(-1.0, -1.0)).rgb + texture(Entrada, uv + p * vec2(1.0, -1.0)).rgb;
    c += texture(Entrada, uv + p * vec2(-1.0, 1.0)).rgb + texture(Entrada, uv + p * vec2(1.0, 1.0)).rgb;
    fragColor = vec4(c / 8.0, 1.0);
}
