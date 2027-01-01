#version 150

uniform sampler2D Sampler0;
uniform sampler2D Brillo;
uniform vec4 Sol;       // en la vista de la cámara; w = época
uniform vec4 Arriba;    // en la vista de la cámara; w = reloj
uniform vec4 Corte;     // de qué altura a qué altura se ve (en medidas de la pieza); z = qué tan roto va el corte; w = cuánto arde la orilla
uniform vec4 Ajuste;    // x = fuerza del brillo, y = cuánto se está deshaciendo, z = neblina, w = azar de la pieza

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
    float orilla = 0.0;
    if (Corte.z > 0.0) {
        float k = (ruido(sitio * 2.1 + Ajuste.w) * 0.65 + ruido(sitio * 5.3 + Ajuste.w) * 0.35 - 0.5) * Corte.z;
        float a = sitio.y + k - Corte.x, b = Corte.y - sitio.y - k;
        if (min(a, b) < 0.0) discard;
        orilla = smoothstep(0.16, 0.0, min(a, b)) * Corte.w;
    }
    if (Ajuste.y > 0.0) {
        float q = ruido(sitio * 2.6 + Ajuste.w) * 0.6 + ruido(sitio * 7.0) * 0.4 - Ajuste.y * 1.08;
        if (q < 0.0) discard;
        orilla = max(orilla, smoothstep(0.10, 0.0, q));
    }
    vec3 base = texture(Sampler0, uv).rgb, br = texture(Brillo, uv).rgb;
    vec3 n = normalize(nor), v = normalize(ver);
    bool dentro = !gl_FrontFacing;
    if (dot(n, v) > 0.0) n = -n;
    float ar = dot(n, Arriba.xyz) * 0.5 + 0.5, so = max(0.0, dot(n, Sol.xyz)), fr = pow(1.0 - max(0.0, -dot(n, v)), 3.0);
    float lejos = length(ver), hacia = max(0.0, dot(v, Sol.xyz)), alto = dot(v, Arriba.xyz);
    vec3 c, nie;
    float den;
    if (Sol.w < 1.5) {
        c = base * (mix(vec3(0.50, 0.33, 0.44), vec3(0.62, 0.56, 0.78), ar) + vec3(1.35, 0.82, 0.42) * so);
        c += vec3(1.0, 0.62, 0.28) * fr * (0.12 + 0.75 * pow(hacia, 3.0));
        nie = mix(vec3(0.90, 0.50, 0.40), vec3(1.0, 0.68, 0.36), pow(hacia, 2.0));
        den = 1.0 - exp(-lejos * 0.0048 * Ajuste.z * mix(1.25, 0.65, smoothstep(-0.25, 0.35, alto)));
    } else if (Sol.w < 2.5) {
        c = base * (mix(vec3(0.55, 0.20, 0.62), vec3(0.20, 0.24, 0.52), ar) * 0.9 + vec3(0.55, 0.65, 1.0) * so * 0.55);
        c += vec3(0.25, 0.55, 1.0) * fr * 0.34;
        nie = mix(vec3(0.34, 0.11, 0.42), vec3(0.10, 0.09, 0.30), smoothstep(-0.05, 0.45, alto)) + vec3(0.03, 0.14, 0.20) * exp(-abs(alto) * 7.0);
        den = 1.0 - exp(-lejos * 0.0062 * Ajuste.z);
    } else {
        c = base * (mix(vec3(1.05, 0.58, 0.28), vec3(0.46, 0.40, 0.72), ar) * 0.95 + vec3(0.7, 0.72, 1.0) * so * 0.35);
        c += mix(vec3(1.0, 0.55, 0.2), vec3(0.5, 0.5, 1.0), ar) * fr * 0.42;
        nie = mix(vec3(0.30, 0.13, 0.22), vec3(0.07, 0.05, 0.15), smoothstep(-0.8, 0.6, alto));
        den = 1.0 - exp(-lejos * 0.0085 * Ajuste.z);
    }
    if (dentro) c *= 0.42;
    c = mix(c, nie, den);
    // lo que brilla atraviesa la neblina
    float late = 0.9 + 0.1 * sin(Arriba.w * 2.0 + Ajuste.w * 7.0 + sitio.y * 0.6);
    if (Sol.w > 1.5 && Sol.w < 2.5) late *= 0.86 + 0.5 * smoothstep(0.97, 1.0, sin(sitio.y * 0.55 - Arriba.w * 1.7 + Ajuste.w));
    c += br * Ajuste.x * late * (1.0 - den * 0.55) * (dentro ? 0.3 : 1.0);
    c += vec3(1.0, 0.62, 0.22) * orilla * 2.0;
    fragColor = vec4(c, 1.0);
}
