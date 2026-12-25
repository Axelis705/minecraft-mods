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
uniform float EnSombra;
uniform float ConGolpe;

in float distancia;
in vec4 tinte;
in vec4 golpe;
in vec2 uv;
in vec2 luz;
in vec3 rel;
in vec3 normal;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, uv);
    if (tex.a < max(Corte, EnSombra * 0.35)) {
        discard;
    }
    if (EnSombra > 0.5) {
        // a qué distancia queda, repartido en rojo, verde y azul
        vec3 l = fract(gl_FragCoord.z * vec3(1.0, 255.0, 65025.0));
        fragColor = vec4(l - vec3(l.yz / 255.0, 0.0), 1.0);
        return;
    }
    vec4 c = tex * tinte * ColorModulator;
    c.rgb = mix(c.rgb, mix(golpe.rgb, c.rgb, golpe.a), ConGolpe);
    vec3 n = normalize(normal);
    float niebla = clamp((distancia - FogStart) / max(FogEnd - FogStart, 0.001), 0.0, 1.0);
    niebla = niebla * niebla * (3.0 - 2.0 * niebla) * FogColor.a;
    if (Modo > 1.5) {
        fragColor = vec4(criaturaUltra(c.rgb, n, luz, rel, niebla, FogColor.rgb), c.a);
        return;
    }
    // un volumen suave: lo de arriba recibe más cielo que lo de abajo
    float cielo = 0.82 + 0.18 * n.y;
    float sol;
    c.rgb = hombro(c.rgb * cielo * iluminar(rel, n, luz, 0.25, sol));
    fragColor = vec4(mix(c.rgb, FogColor.rgb, niebla), c.a);
}
