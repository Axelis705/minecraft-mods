#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:texture_sampling.glsl>
#include <minecraft:terrainglobals.glsl>
#include <axelis_core:ax26_luz.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in float distEsfera;
layout(location = 1) in float distCilindro;
layout(location = 2) in vec4 tinte;
layout(location = 3) in vec2 uv;
layout(location = 4) in vec2 luz;
layout(location = 5) in vec3 rel;
layout(location = 6) flat in vec2 clase;
layout(location = 7) in float visible;

layout(location = 0) out vec4 fragColor;

float azar(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float mancha(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(azar(i), azar(i + vec2(1.0, 0.0)), f.x), mix(azar(i + vec2(0.0, 1.0)), azar(i + vec2(1.0, 1.0)), f.x), f.y);
}

void main() {
    vec4 tex = UseRgss == 1 ? sampleRGSS(Sampler0, uv, 1.0 / TextureSize) : sampleNearest(Sampler0, uv, 1.0 / TextureSize);
#ifdef ALPHA_CUTOUT
    if (tex.a * tinte.a < ALPHA_CUTOUT) {
        discard;
    }
#endif
    int que = int(clase.x + 0.5);
    vec3 n = caraDe(rel);
    float blando = que == 1 || que == 2 || que == 5 ? 1.0 : 0.0;
    float cara = que == 2 || que == 5 ? 1.0 : caraDeMinecraft(n);
    vec3 base = tex.rgb * tinte.rgb / mix(1.0, cara, 0.55);
    float sol;
    vec3 color = base * iluminar(rel, n, luz, blando, sol);
    if (Modo > 1.5) {
        vec3 mira = normalize(rel);
        if (blando > 0.9) {
            // hojas y plantas a contraluz: el sol las atraviesa
            color += base * SolColor * vec3(1.0, 1.05, 0.55) * pow(max(dot(mira, SolDir), 0.0), 2.5) * sol * 1.5;
        } else if (Lluvia > 0.01 && n.y > 0.9 && luz.y > 0.9) {
            // con la lluvia el piso se moja, y en algunos lados se hacen charcos que reflejan el cielo
            vec2 p = rel.xz + Camara.xz;
            float charco = smoothstep(0.52, 0.66, mancha(p * 0.55) * 0.65 + mancha(p * 1.7 + 9.0) * 0.35) * Lluvia;
            float roce = pow(1.0 - max(-mira.y, 0.0), 4.0);
            float onda = 0.85 + 0.15 * sin(length(fract(p + 0.5 * sin(Tiempo * 0.1)) - 0.5) * 34.0 - Tiempo * 9.0);
            color *= 1.0 - 0.22 * Lluvia - 0.16 * charco;
            color = mix(color, FogColor.rgb * onda, clamp((0.10 + 0.75 * roce) * charco, 0.0, 0.85));
        }
    }
    color = hombro(color);
    float brillo = 0.0;
    if (que == 4) {
        // la parte clara de lo que da luz (la llama, la lava, el cristal) brilla por sí sola
        float claro = max(tex.r, max(tex.g, tex.b));
        brillo = smoothstep(0.45, 0.85, claro) * clamp(clase.y / 15.0, 0.0, 1.0);
        color = mix(color, min(tex.rgb * 1.12, vec3(1.0)), brillo);
    }
    float niebla = total_fog_value(distEsfera, distCilindro, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
    // en la transparencia va escrito cuánto brilla (1 = nada): lo lee el resplandor
    fragColor = vec4(mix(FogColor.rgb, mix(color, FogColor.rgb, niebla), visible), 1.0 - brillo * 0.9 * (1.0 - niebla) * visible);
}
