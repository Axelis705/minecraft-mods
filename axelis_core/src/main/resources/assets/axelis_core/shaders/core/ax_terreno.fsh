#version 150

#moj_import <axelis_core:ax_luz.glsl>
#moj_import <axelis_core:ax_ultra_antes.glsl>
#moj_import <axelis_core:ax_cielo.glsl>
uniform sampler2D Sampler0;
#moj_import <axelis_core:ax_ultra.glsl>

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float Corte;
uniform float Planta;

in float distancia;
in vec4 tinte;
in vec2 uv;
in vec2 luz;
in vec3 rel;
in vec3 normal;
flat in vec2 clase;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, uv) * ColorModulator;
    if (tex.a < Corte) {
        discard;
    }
    int que = int(clase.x + 0.5);
    if (que == 2 || que == 5) {
        // una planta son dos hojas cruzadas: la que queda de canto solo se vería como una raya punteada
        vec3 g = cross(dFdx(rel), dFdy(rel));
        if (abs(dot(normalize(rel), g)) < (0.045 + 0.065 * fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))))) * length(g)) {
            discard;
        }
    }
    vec3 n = normalize(normal);
    float blando = que == 1 || que == 2 || que == 5 ? 1.0 : Planta * 0.3;
    float cara = que == 2 || que == 5 ? 1.0 : caraDeMinecraft(n);
    float niebla = clamp((distancia - FogStart) / max(FogEnd - FogStart, 0.001), 0.0, 1.0);
    niebla = niebla * niebla * (3.0 - 2.0 * niebla) * FogColor.a;
    if (Modo > 1.5) {
        fragColor = terrenoUltra(tex, tinte.rgb, n, uv, luz, rel, clase, blando, cara, niebla, FogColor.rgb);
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
    fragColor = vec4(mix(color, FogColor.rgb, niebla), 1.0 - brillo * 0.9 * (1.0 - niebla));
}
