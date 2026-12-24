#version 150

// Junta todo lo que depende de la distancia: rincones, neblina con el color del sol y rayos de luz.
uniform sampler2D DiffuseSampler;
uniform sampler2D Fondo;
uniform sampler2D Oclusion;
uniform sampler2D Rayos;
uniform sampler2D Volumen;
uniform float VolumenFuerza;
uniform mat4 InvMat;
uniform vec3 SolDir;
uniform vec3 SolBrillo;
uniform vec3 NeblinaColor;
uniform float Neblina;
uniform float RayosFuerza;
uniform float OclusionFuerza;
uniform float Lejos;
uniform float DeDia;
uniform float CieloHondo;
uniform float BajoAgua;
in vec2 uv;
out vec4 fragColor;

/* Suma luz sin cortar en blanco: lo que ya es claro sube menos. */
vec3 encender(vec3 c, vec3 luz) {
    return 1.0 - (1.0 - min(c, 1.0)) * exp(-luz * 1.15);
}

void main() {
    vec4 c = texture(DiffuseSampler, uv);
    float z = texture(Fondo, uv).r;
    vec4 p = InvMat * vec4(vec3(uv, z) * 2.0 - 1.0, 1.0);
    vec3 v = p.xyz / p.w;
    float lejos = length(v);
    vec3 mira = v / max(lejos, 0.001);
    bool cielo = z >= 1.0;
    float haciaSol = max(dot(mira, SolDir), 0.0);
    vec3 aire = NeblinaColor + SolBrillo * (pow(haciaSol, 5.0) * 0.45 + pow(haciaSol, 40.0) * 0.3);
    if (cielo) {
        // el cielo alrededor del sol se enciende
        c.rgb *= mix(vec3(1.0), vec3(0.74, 0.88, 1.14), DeDia * CieloHondo * smoothstep(-0.05, 0.5, mira.y));
        c.rgb = encender(c.rgb, SolBrillo * (pow(haciaSol, 9.0) * 0.16 + pow(haciaSol, 90.0) * 0.26) * smoothstep(-0.12, 0.05, mira.y));
        c.a = 1.0;
    } else {
        float propio = 1.0 - clamp(c.a, 0.0, 1.0);
        float o = mix(1.0, texture(Oclusion, uv).r, OclusionFuerza * (1.0 - propio));
        // los rincones se van a un tono azulado, no a gris
        c.rgb *= mix(vec3(0.62, 0.66, 0.78) * o, vec3(1.0), o);
        float n = (1.0 - exp(-max(lejos - 12.0, 0.0) / Lejos * 1.6)) * Neblina;
        c.rgb = mix(c.rgb, aire, clamp(n, 0.0, 0.85));
    }
    c.rgb = encender(c.rgb, SolBrillo * (texture(Rayos, uv).r * RayosFuerza + texture(Volumen, uv).r * VolumenFuerza));
    if (BajoAgua > 0.5) {
        // debajo del agua: verde azulado en vez de azul oscuro, y más claro mientras más cerca
        float luz = dot(c.rgb, vec3(0.25, 0.55, 0.2));
        c.rgb = mix(c.rgb, vec3(luz) * vec3(0.55, 1.25, 1.35), 0.35) + vec3(0.0, 0.055, 0.075) * exp(-lejos * 0.02);
    }
    fragColor = c;
}
