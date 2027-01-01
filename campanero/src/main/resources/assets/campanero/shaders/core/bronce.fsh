#version 150

// Bronce, oro y tela: la pintura horneada en Blender, más lo que solo se puede hacer en vivo (reflejos del metal, contraluz y brasas).
uniform sampler2D Sampler0;
uniform sampler2D Brillo;
uniform sampler2D Sampler2;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform vec4 Luz;       // x, y = luz de bloque y de cielo (0..15); z = golpe (0..1); w = cuánto ya se deshizo (0..1)
uniform vec4 Fuego;     // rgb = tinte del brillo; w = fuerza
uniform vec4 Arriba;    // hacia dónde está el cielo, visto desde la cámara; w = reloj
uniform vec4 Sol;       // la luz de la época: hacia dónde (vista de cámara) y qué tan fuerte
uniform vec4 SolC;      // su color; w = cuánta hay por todos lados
uniform vec4 Farol;     // la luz de su campana: xyz = dónde (vista de cámara), w = alcance

in vec2 uv;
in vec3 nor;
in vec3 ver;
in vec3 sitio;

out vec4 fragColor;

float azar(vec3 p) { p = fract(p * 0.3183099 + 0.1); p *= 17.0; return fract(p.x * p.y * p.z * (p.x + p.y + p.z)); }
float ruido(vec3 x) {
    vec3 i = floor(x), f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(azar(i), azar(i + vec3(1, 0, 0)), f.x), mix(azar(i + vec3(0, 1, 0)), azar(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(azar(i + vec3(0, 0, 1)), azar(i + vec3(1, 0, 1)), f.x), mix(azar(i + vec3(0, 1, 1)), azar(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

void main() {
    vec3 base = texture(Sampler0, uv).rgb;
    vec3 br = texture(Brillo, uv).rgb;
    vec3 n = normalize(nor), v = normalize(-ver);
    if (!gl_FrontFacing) n = -n;
    float orilla = 0.0;
    if (Luz.w > 0.0) {
        float q = ruido(sitio * 5.0) * 0.6 + ruido(sitio * 13.0) * 0.4;
        if (q < Luz.w * 1.08) discard;
        orilla = smoothstep(0.10, 0.0, q - Luz.w * 1.08);
    }
    vec3 luz = texture(Sampler2, (vec2(Luz.x, Luz.y) + 0.5) / 16.0).rgb;
    float l0 = max(0.0, dot(Light0_Direction, n)), l1 = max(0.0, dot(Light1_Direction, n));
    float lam = min(1.0, (l0 + l1) * 0.62 + 0.42);
    vec3 c = base * lam * luz;
    // qué tan metálico es: el bronce y el oro tiran a rojo-amarillo; la tela y la piedra no
    float m = smoothstep(0.08, 0.30, base.r - base.b) * smoothstep(0.10, 0.32, base.r) * (1.0 - smoothstep(0.55, 0.95, base.r - base.g));
    vec3 r = reflect(-v, n);
    float s = dot(r, Arriba.xyz), fr = pow(1.0 - max(0.0, dot(n, v)), 3.0);
    float fuerte = max(max(luz.r, luz.g), luz.b);
    vec3 cielo = mix(vec3(0.05, 0.05, 0.10), vec3(0.50, 0.60, 0.95), smoothstep(-0.1, 0.9, s)) + vec3(1.0, 0.70, 0.34) * exp(-pow((s - 0.12) * 4.5, 2.0)) * 0.95;
    c += cielo * base * m * (0.55 + 1.5 * fr) * (0.35 + 0.65 * fuerte);
    c += vec3(1.0, 0.86, 0.58) * m * pow(max(0.0, dot(r, Light0_Direction)), 22.0) * 0.55 * fuerte;
    // contraluz frío (separa la silueta de la noche)
    c += vec3(0.34, 0.44, 0.85) * fr * (0.14 + 0.30 * smoothstep(0.0, 0.8, dot(n, Arriba.xyz))) * (1.0 - 0.5 * m);
    if (Sol.w > 0.0) {
        // el sol de la época: le da de lleno por un lado y le dibuja la orilla a contraluz
        c += base * SolC.rgb * (max(0.0, dot(n, Sol.xyz)) * 1.15 * Sol.w + SolC.w * (0.75 + 0.25 * dot(n, Arriba.xyz)));
        c += SolC.rgb * m * pow(max(0.0, dot(r, Sol.xyz)), 14.0) * 0.8 * Sol.w;
        c += SolC.rgb * pow(1.0 - max(0.0, dot(n, v)), 2.2) * (0.16 + 0.95 * pow(max(0.0, dot(-v, Sol.xyz)), 1.5)) * Sol.w * 0.8;
    }
    if (Farol.w > 0.0) {
        vec3 d = Farol.xyz - ver;
        float k = max(0.0, dot(n, normalize(d)) * 0.7 + 0.3) * Farol.w / (1.0 + dot(d, d) * 0.55);
        c += (base * 1.5 + m * 0.10) * vec3(1.0, 0.62, 0.24) * k;
    }
    float late = 0.88 + 0.12 * sin(Arriba.w * 2.3 + sitio.y * 3.0);
    c += br * Fuego.rgb * Fuego.w * late * 1.25;
    c = mix(c, c * 0.5 + vec3(1.0, 0.80, 0.46) * (0.25 + 0.75 * fr + 0.25 * lam), Luz.z);
    c += vec3(1.0, 0.62, 0.20) * orilla * 1.8;
    float dist = length(ver);
    if (FogEnd > FogStart && dist > FogStart) c = mix(c, FogColor.rgb, smoothstep(FogStart, FogEnd, dist) * FogColor.a);
    fragColor = vec4(c, 1.0);
}
