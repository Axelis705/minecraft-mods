#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#ifdef GLINT
#include <minecraft:globals.glsl>
#endif
#include <axelis_core:ax26_luz.glsl>

uniform sampler2D Ruido;
uniform sampler2D Escena;
uniform sampler2D Fondo;
uniform sampler2D Sampler0;
#include <axelis_core:ax_cielo.glsl>
#include <axelis_core:ax_ultra.glsl>
#ifdef GLINT
uniform sampler2D GlintSampler;
#endif

layout(location = 0) in float distEsfera;
layout(location = 1) in float distCilindro;
layout(location = 2) in vec4 tinte;
layout(location = 3) in vec4 golpe;
layout(location = 4) in vec2 uv;
layout(location = 5) in vec2 luz;
layout(location = 6) in vec3 rel;
layout(location = 7) in vec3 normal;
#ifdef GLINT
layout(location = 8) in vec2 uvBrillo;
#endif

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, uv);
#ifdef ALPHA_CUTOUT
    if (tex.a < ALPHA_CUTOUT) {
        discard;
    }
#endif
    vec4 c = tex * tinte * ColorModulator;
    c.rgb = mix(golpe.rgb, c.rgb, golpe.a);
    vec3 n = normalize(normal);
#ifndef NO_CARDINAL_LIGHTING
    // un volumen suave: lo de arriba recibe más cielo que lo de abajo
    float cielo = 0.82 + 0.18 * n.y;
#else
    float cielo = 1.0;
#endif
    float niebla = total_fog_value(distEsfera, distCilindro, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
    float sol;
    if (Modo > 1.5) {
        c.rgb = criaturaUltra(c.rgb, n, luz, rel, 0.0, FogColor.rgb);
    } else {
        c.rgb = c.rgb * cielo * iluminar(rel, n, luz, 0.25, sol);
    }
#ifdef GLINT
    c.a = max(c.a, GlintAlpha);
    vec4 brillo = GlintAlpha * texture(GlintSampler, uvBrillo);
    c.rgb += brillo.rgb * brillo.rgb;
#endif
    c.rgb = hombro(c.rgb);
    vec3 lejos = FogColor.rgb;
    if (Modo > 1.5 && niebla > 0.004) {
        vec3 mira = normalize(rel);
        lejos = Dim > 1.5 && Dim < 2.5 ? mix(lejos, cieloEnd(mira, false), AireFuerza) : aireDe(mira, lejos);
    }
    fragColor = vec4(mix(c.rgb, lejos, niebla), c.a);
}
