#version 150

#moj_import <axelis_core:ax_luz.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float Corte;
uniform float Planta;
uniform float Lluvia;
uniform vec3 Camara;
uniform float Tiempo;

in float distancia;
in vec4 tinte;
in vec2 uv;
in vec2 luz;
in vec3 rel;
in vec3 normal;
flat in vec2 clase;

out vec4 fragColor;

float azar(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float mancha(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(azar(i), azar(i + vec2(1.0, 0.0)), f.x), mix(azar(i + vec2(0.0, 1.0)), azar(i + vec2(1.0, 1.0)), f.x), f.y);
}

void main() {
    vec4 tex = texture(Sampler0, uv) * ColorModulator;
    if (tex.a < Corte) {
        discard;
    }
    int que = int(clase.x + 0.5);
    vec3 n = normalize(normal);
    float blando = que == 1 || que == 2 || que == 5 ? 1.0 : Planta * 0.3;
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
    float niebla = clamp((distancia - FogStart) / max(FogEnd - FogStart, 0.001), 0.0, 1.0);
    niebla = niebla * niebla * (3.0 - 2.0 * niebla) * FogColor.a;
    // en la transparencia va escrito cuánto brilla (1 = nada): lo lee el resplandor
    fragColor = vec4(mix(color, FogColor.rgb, niebla), 1.0 - brillo * 0.9 * (1.0 - niebla));
}
