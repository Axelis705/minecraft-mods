#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <axelis_core:ax26_luz.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in float distEsfera;
layout(location = 1) in float distCilindro;
layout(location = 2) in vec4 tinte;
layout(location = 3) in vec2 uv;
layout(location = 4) in vec2 luz;
layout(location = 5) in vec3 rel;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 c = texture(Sampler0, uv) * tinte * ColorModulator;
#ifdef ALPHA_CUTOUT
    if (c.a < ALPHA_CUTOUT) {
        discard;
    }
#endif
    vec3 n = caraDe(rel);
    float sol;
    c.rgb = hombro(c.rgb / mix(1.0, caraDeMinecraft(n), 0.55) * iluminar(rel, n, luz, 0.0, sol));
    float niebla = total_fog_value(distEsfera, distCilindro, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
    fragColor = vec4(mix(c.rgb, FogColor.rgb, niebla), c.a);
}
