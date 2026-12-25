#version 330
#extension GL_ARB_separate_shader_objects : require

#include <axelis_core:ax26_datos.glsl>

uniform sampler2D Ruido;
uniform sampler2D Fondo;
uniform sampler2D Entrada;
uniform sampler2D Oclusion;
uniform sampler2D Rayos;
uniform sampler2D Volumen;
#include <axelis_core:ax_cielo.glsl>

float sombraEn(vec3 rel) {
    return 1.0;
}

#include <axelis_core:ax_u_aire.glsl>
#include <axelis_core:ax_u_escena.glsl>

layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 fragColor;

void main() {
    fragColor = escenaUltra(uv, AxNeblina.rgb);
}
