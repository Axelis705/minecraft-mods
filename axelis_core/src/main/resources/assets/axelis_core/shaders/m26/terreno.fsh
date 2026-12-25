#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:texture_sampling.glsl>
#include <minecraft:terrainglobals.glsl>
#include <axelis_core:ax26_luz.glsl>

uniform sampler2D Ruido;
uniform sampler2D Escena;
uniform sampler2D Fondo;
uniform sampler2D Sampler0;
#include <axelis_core:ax_cielo.glsl>
#include <axelis_core:ax_ultra.glsl>

layout(location = 0) in float distEsfera;
layout(location = 1) in float distCilindro;
layout(location = 2) in vec4 tinte;
layout(location = 3) in vec2 uv;
layout(location = 4) in vec2 luz;
layout(location = 5) in vec3 rel;
layout(location = 6) flat in vec2 clase;
layout(location = 7) in float visible;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 tex = UseRgss == 1 ? sampleRGSS(Sampler0, uv, 1.0 / TextureSize) : sampleNearest(Sampler0, uv, 1.0 / TextureSize);
#ifdef ALPHA_CUTOUT
    if (tex.a * tinte.a < ALPHA_CUTOUT) {
        discard;
    }
#endif
    int que = int(clase.x + 0.5);
    if (que == 2 || que == 5) {
        // una planta son dos hojas cruzadas: la que queda de canto solo se vería como una raya punteada
        vec3 g = cross(dFdx(rel), dFdy(rel));
        if (abs(dot(normalize(rel), g)) < (0.045 + 0.065 * fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))))) * length(g)) {
            discard;
        }
    }
    vec3 n = caraDe(rel);
    float blando = que == 1 || que == 2 || que == 5 ? 1.0 : 0.0;
    float cara = que == 2 || que == 5 ? 1.0 : caraDeMinecraft(n);
    float niebla = total_fog_value(distEsfera, distCilindro, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd) * FogColor.a;
    if (Modo > 1.5) {
        vec4 u = terrenoUltra(tex, tinte.rgb, n, uv, luz, rel, clase, blando, cara, niebla, FogColor.rgb);
        fragColor = vec4(mix(FogColor.rgb, u.rgb, visible), mix(1.0, u.a, visible));
        return;
    }
    vec3 base = tex.rgb * tinte.rgb / mix(1.0, cara, 0.55);
    float sol;
    vec3 color = base * iluminar(rel, n, luz, blando, sol);
    color = hombro(color);
    float brillo = 0.0;
    if (que == 7 && Modo > 0.5) {
        // desde media la lava corre, con costras y venas
        vec4 l = lava(rel + Mundo, n, tex.rgb);
        color = l.rgb;
        brillo = l.a;
    } else if (que == 4 || que == 7) {
        // la parte clara de lo que da luz (la llama, la lava, el cristal) brilla por sí sola
        float claro = max(tex.r, max(tex.g, tex.b));
        brillo = smoothstep(0.45, 0.85, claro) * clamp(clase.y / 15.0, 0.0, 1.0);
        color = mix(color, min(tex.rgb * 1.12, vec3(1.0)), brillo);
    }
    // en la transparencia va escrito cuánto brilla (1 = nada): lo lee el resplandor
    fragColor = vec4(mix(FogColor.rgb, mix(color, FogColor.rgb, niebla), visible), 1.0 - brillo * 0.9 * (1.0 - niebla) * visible);
}
