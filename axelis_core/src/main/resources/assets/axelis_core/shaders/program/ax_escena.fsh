#version 150

// Junta todo lo que depende de la distancia: rincones, neblina con el color del sol y rayos de luz.
uniform sampler2D DiffuseSampler;
uniform sampler2D Fondo;
uniform sampler2D Oclusion;
uniform sampler2D Rayos;
uniform mat4 InvMat;
uniform vec3 SolDir;
uniform vec3 SolBrillo;
uniform vec3 NeblinaColor;
uniform float Neblina;
uniform float RayosFuerza;
uniform float OclusionFuerza;
uniform float Lejos;
uniform float DeDia;
in vec2 uv;
out vec4 fragColor;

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
        c.rgb *= mix(vec3(1.0), vec3(0.80, 0.93, 1.10), DeDia * smoothstep(-0.05, 0.5, mira.y));
        c.rgb += SolBrillo * (pow(haciaSol, 9.0) * 0.16 + pow(haciaSol, 90.0) * 0.22) * smoothstep(-0.12, 0.05, mira.y);
        c.a = 1.0;
    } else {
        float propio = 1.0 - clamp(c.a, 0.0, 1.0);
        float o = mix(1.0, texture(Oclusion, uv).r, OclusionFuerza * (1.0 - propio));
        // los rincones se van a un tono azulado, no a gris
        c.rgb *= mix(vec3(0.62, 0.66, 0.78) * o, vec3(1.0), o);
        float n = (1.0 - exp(-max(lejos - 12.0, 0.0) / Lejos * 1.6)) * Neblina;
        c.rgb = mix(c.rgb, aire, clamp(n, 0.0, 0.85));
    }
    c.rgb += SolBrillo * texture(Rayos, uv).r * RayosFuerza;
    fragColor = c;
}
