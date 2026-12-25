#version 330
#extension GL_ARB_separate_shader_objects : require

#include <axelis_core:ax26_datos.glsl>

uniform sampler2D Ruido;
#include <axelis_core:ax_cielo.glsl>

layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 fragColor;

void main() {
    fragColor = nubes(normalize(desdePantalla(uv, 0.1)), ruidoFino(gl_FragCoord.xy), 44, true);
}
