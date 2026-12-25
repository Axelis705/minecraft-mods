#version 330
#extension GL_ARB_separate_shader_objects : require

#include <axelis_core:ax26_datos.glsl>

uniform sampler2D Entrada;
uniform sampler2D Brillo;
uniform sampler2D Rayos;
uniform sampler2D Fondo;
#include <axelis_core:ax_u_final.glsl>

layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 fragColor;

void main() {
    fragColor = vec4(finalUltra(uv, AxFinal.x, AxMas.w, AxFinal.y, AxFinal.z, AxSombras.rgb, AxLuces.rgb, AxFinal.w), 1.0);
}
