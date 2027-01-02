#version 150

// La pantalla verde: todo lo que queda fuera de la arena se cambia por otra época. Lo de adentro se queda, pero con la luz de ese lugar.
uniform sampler2D Escena;
uniform sampler2D Profundo;
uniform sampler2D Mapa;   // los destrozos del piso (64 x 64 bloques): r = hondo, g = caliente
uniform mat4 Inversa;
uniform vec4 Camara;    // la cámara respecto al centro de la arena; w = radio de la arena
uniform vec4 Epoca;     // x = la de ahora, y = la de antes, z = qué tanto ya cambió (0..1), w = reloj (se para con el tiempo)
uniform vec4 Sol;       // hacia dónde está el sol; w = qué tan oscuro está el mundo de verdad (0..1)
uniform float Borde;    // qué tanto brilla la orilla del cambio
uniform vec4 Hacia;     // hacia dónde está el jefe (de ahí sale el cambio); w = relámpago

in vec2 uv;
out vec4 fragColor;

const float PI = 3.14159265;
float azar(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
float ruido(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(azar(i), azar(i + vec2(1, 0)), f.x), mix(azar(i + vec2(0, 1)), azar(i + vec2(1, 1)), f.x), f.y);
}
/** Ruido que da la vuelta cada {@code n} celdas a lo ancho. */
float vuelta(vec2 p, float n) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = mod(i.x, n), b = mod(i.x + 1.0, n);
    return mix(mix(azar(vec2(a, i.y)), azar(vec2(b, i.y)), f.x), mix(azar(vec2(a, i.y + 1.0)), azar(vec2(b, i.y + 1.0)), f.x), f.y);
}
float nubes(vec2 p) {
    float s = 0.0, a = 0.5;
    for (int i = 0; i < 5; i++) { s += a * ruido(p); p = mat2(1.6, 1.2, -1.2, 1.6) * p; a *= 0.5; }
    return s;
}
/** Nubes y de qué lado les da la luz ({@code hacia} = un pasito hacia el sol): para la luz bastan las formas grandes. */
vec2 nubesConLuz(vec2 p, vec2 hacia) {
    float s = 0.0, a = 0.5, l = 0.0;
    mat2 g = mat2(1.6, 1.2, -1.2, 1.6);
    for (int i = 0; i < 5; i++) {
        float r = ruido(p);
        s += a * r;
        if (i < 3) l += a * (r - ruido(p + hacia));
        p = g * p; hacia = g * hacia; a *= 0.5;
    }
    return vec2(s, l);
}

// ------------------------------------------------------------------ 1: el pasado. Atardecer sobre un mar de nubes
vec3 tarde(vec3 d) {
    float s = max(0.0, dot(d, Sol.xyz)), y = d.y;
    vec3 c = mix(vec3(1.00, 0.60, 0.30), vec3(0.93, 0.44, 0.36), smoothstep(0.0, 0.16, y));
    c = mix(c, vec3(0.50, 0.30, 0.50), smoothstep(0.10, 0.42, y));
    c = mix(c, vec3(0.13, 0.15, 0.38), smoothstep(0.34, 0.95, y));
    c += vec3(1.0, 0.62, 0.22) * (pow(s, 5.0) * 0.42 + pow(s, 40.0) * 0.55);
    return c;
}
vec3 pasado(vec3 d, float t) {
    vec3 c = tarde(d);
    float s = max(0.0, dot(d, Sol.xyz));
    // el sol es una carátula
    vec3 l = normalize(cross(Sol.xyz, vec3(0, 1, 0))), a = cross(l, Sol.xyz);
    vec2 q = vec2(dot(d, l), dot(d, a)) / 0.115;
    float r = length(q);
    if (dot(d, Sol.xyz) > 0.0) {
        c = mix(c, vec3(1.0, 0.93, 0.72) * 1.25, smoothstep(1.0, 0.96, r));
        float an = atan(q.x, q.y), h = abs(fract(an / (PI / 6.0) + 0.5) - 0.5) * PI / 6.0 * r;
        float marca = smoothstep(0.035, 0.015, h) * step(0.70, r) * step(r, 0.90) + smoothstep(0.03, 0.01, abs(r - 0.95));
        for (int i = 0; i < 2; i++) {
            float g = i == 0 ? t * 0.35 : t * 0.35 / 12.0 + 2.1;
            vec2 m = vec2(sin(g), cos(g));
            float k = dot(q, m);
            marca += smoothstep(0.045, 0.02, abs(q.x * m.y - q.y * m.x)) * step(-0.08, k) * step(k, i == 0 ? 0.66 : 0.44);
        }
        c = mix(c, vec3(0.93, 0.50, 0.16), clamp(marca, 0.0, 1.0) * 0.85);
    }
    // rayos que se abren desde el sol
    float ab = atan(q.x, q.y);
    if (s > 0.55) c += vec3(1.0, 0.66, 0.30) * pow(s, 9.0) * smoothstep(0.35, 0.9, ruido(vec2(ab * 7.0, t * 0.08)) * 0.6 + ruido(vec2(ab * 17.0 + 4.0, t * 0.05)) * 0.5) * 0.42;
    // nubes altas, encendidas por debajo
    if (d.y > 0.015) {
        vec2 p = d.xz / (d.y + 0.11);
        vec2 nl = nubesConLuz(p * 1.25 + vec2(t * 0.012, 0), Sol.xz * 0.16);
        float n = nl.x;
        float k = smoothstep(0.50, 0.74, n) * smoothstep(0.015, 0.12, d.y);
        vec3 nu = mix(vec3(0.42, 0.24, 0.40), vec3(1.0, 0.66, 0.42), clamp(0.5 + nl.y * 4.5 + s * 0.45, 0.0, 1.0));
        c = mix(c, nu + vec3(1.0, 0.6, 0.25) * pow(s, 8.0) * 0.6, k * 0.85);
        c += vec3(0.9, 0.9, 1.0) * step(0.9975, azar(floor(d.xz / (d.y + 0.4) * 210.0))) * smoothstep(0.45, 0.9, d.y) * 0.5;
    }
    // el mar de nubes de abajo
    float alto = Camara.y + 24.0;
    if (d.y < -0.002) {
        float l2 = alto / -d.y;
        vec2 p = (Camara.xz + d.xz * l2) * 0.017;
        float lejos = exp(-l2 * 0.0026);
        vec2 nl = nubesConLuz(p + vec2(t * 0.02, t * 0.008), -Sol.xz * 0.30);
        float n = nl.x, luz = clamp(0.48 + nl.y * 2.9, 0.0, 1.0);
        vec3 mar = mix(vec3(0.36, 0.22, 0.42), vec3(1.0, 0.72, 0.50), luz) * (0.62 + 0.62 * n);
        mar += vec3(1.0, 0.62, 0.28) * pow(max(0.0, dot(normalize(vec3(d.x, -d.y, d.z)), Sol.xyz)), 7.0) * 0.5 * luz;
        c = mix(tarde(normalize(vec3(d.x, 0.004, d.z))), mar, lejos);
    }
    return c;
}

// ------------------------------------------------------------------ 2: el futuro. Una ciudad sin fin, de noche
vec3 futuro(vec3 d, float t) {
    float y = d.y;
    vec3 c = mix(vec3(0.42, 0.12, 0.46), vec3(0.11, 0.07, 0.30), smoothstep(0.0, 0.24, abs(y)));
    c = mix(c, vec3(0.018, 0.020, 0.075), smoothstep(0.18, 0.75, y));
    c += vec3(0.10, 0.48, 0.72) * exp(-abs(y) * 13.0) * 0.55;
    if (y > 0.0) {
        float an = atan(d.x, d.z);
        // auroras de datos
        float ola = 0.34 + 0.10 * sin(an * 3.0 + t * 0.10) + 0.06 * sin(an * 7.0 - t * 0.17);
        float cor = exp(-pow((y - ola) * 7.0, 2.0)) * (0.35 + 0.65 * vuelta(vec2((an / PI + 1.0) * 70.0, floor(t * 3.0) * 0.13), 140.0)) * (0.5 + 0.5 * sin(an * 2.0 + 1.0 + t * 0.05));
        c += mix(vec3(0.05, 0.75, 0.85), vec3(0.85, 0.10, 0.75), smoothstep(0.22, 0.50, y)) * cor * 0.55;
        vec2 e = d.xz / (y + 0.35) * 130.0;
        float es = azar(floor(e));
        c += vec3(0.75, 0.88, 1.0) * step(0.9955, es) * smoothstep(0.45, 0.1, length(fract(e) - 0.5)) * (0.5 + 0.5 * sin(t * 2.0 + es * 900.0)) * smoothstep(0.1, 0.5, y);
        // una luna partida
        vec3 lu = normalize(vec3(-Sol.x, 0.62, -Sol.z));
        vec3 l = normalize(cross(lu, vec3(0, 1, 0))), a = cross(l, lu);
        vec2 q = vec2(dot(d, l), dot(d, a)) / 0.17;
        if (dot(d, lu) > 0.0) {
            float corte = q.x * 0.8 + q.y * 0.5 - 0.22 - 0.10 * (ruido(q * 5.0) - 0.5);
            vec2 p = corte > 0.0 ? q - vec2(0.16, 0.10) : q;
            float r = length(p), b = corte > 0.0 ? step(0.10, corte) : step(corte, 0.0);
            float mo = smoothstep(1.0, 0.97, r) * b;
            vec3 su = vec3(0.62, 0.72, 0.95) * (0.45 + 0.75 * nubes(p * 3.4)) * (0.55 + 0.45 * (p.x * 0.6 + 0.6));
            c = mix(c, su, mo);
            c += vec3(0.3, 0.45, 0.9) * exp(-max(0.0, length(q) - 1.0) * 3.2) * 0.22 * (1.0 - mo);
            c += vec3(0.4, 0.9, 1.0) * exp(-abs(corte - 0.05) * 26.0) * smoothstep(1.1, 0.5, length(q)) * 0.5;
        }
    } else {
        // las calles, muy abajo: manzanas, avenidas con tráfico y neblina
        float alto = Camara.y + 92.0, l = alto / max(0.0015, -y);
        vec2 p = (Camara.xz + d.xz * l) / 15.0, i = floor(p), f = fract(p);
        float ca = max(smoothstep(0.40, 0.49, abs(f.x - 0.5)), smoothstep(0.40, 0.49, abs(f.y - 0.5)));
        float ve = step(0.62, azar(floor(p * 9.0))) * step(0.3, azar(i));
        float tx = smoothstep(0.70, 0.95, ruido(vec2(p.y * 7.0 + t * 1.8 * (mod(i.x, 2.0) * 2.0 - 1.0), i.x * 3.1))) * smoothstep(0.43, 0.47, abs(f.x - 0.5));
        float tz = smoothstep(0.70, 0.95, ruido(vec2(p.x * 7.0 - t * 1.6 * (mod(i.y, 2.0) * 2.0 - 1.0), i.y * 5.3))) * smoothstep(0.43, 0.47, abs(f.y - 0.5));
        vec3 s = vec3(0.020, 0.022, 0.060) + mix(vec3(0.18, 0.60, 0.95), vec3(0.95, 0.35, 0.75), azar(i + 7.0)) * ve * 0.34 * (1.0 - ca);
        s += vec3(0.10, 0.28, 0.50) * ca * 0.5 + vec3(1.0, 0.62, 0.30) * tx * 1.1 + vec3(0.35, 0.85, 1.0) * tz * 1.1;
        float ne = exp(-l * 0.0052) * (0.55 + 0.45 * smoothstep(0.35, 0.65, nubes(p * 0.22 + t * 0.02)));
        c = mix(mix(vec3(0.42, 0.12, 0.46), vec3(0.16, 0.12, 0.36), 0.35) + vec3(0.05, 0.24, 0.36) * exp(y * 13.0), s, ne);
    }
    return c;
}

// ------------------------------------------------------------------ 3: la caída. El pozo entre las épocas
vec3 caida(vec3 d, float t) {
    float an = atan(d.x, d.z) / PI * 0.5 + 0.5;                       // 0..1, da la vuelta
    float ho = length(d.xz), v = d.y / max(0.05, ho);                  // altura en la pared del pozo
    float pa = smoothstep(0.10, 0.45, ho);
    float sube = t * 2.6;
    vec3 c = mix(vec3(0.050, 0.030, 0.115), vec3(0.115, 0.055, 0.19), vuelta(vec2(an * 10.0 + v * 0.5, v * 1.6 - sube * 0.35), 10.0));
    // remolino de nubes que suben
    float n = vuelta(vec2(an * 14.0 + v * 1.1, v * 2.2 - sube * 0.55), 14.0) * 0.55 + vuelta(vec2(an * 30.0 - v * 1.6, v * 4.5 - sube * 0.9), 30.0) * 0.30 + vuelta(vec2(an * 70.0, v * 8.0 - sube * 1.5), 70.0) * 0.15;
    c += mix(vec3(0.46, 0.18, 0.62), vec3(1.0, 0.52, 0.22), smoothstep(0.3, -0.9, v)) * pow(smoothstep(0.42, 0.85, n), 1.5) * 0.85 * pa;
    // rayas de velocidad
    for (int i = 0; i < 3; i++) {
        float q = 90.0 + float(i) * 70.0, k = floor(an * q), r = azar(vec2(k, float(i) * 17.0));
        float x = abs(fract(an * q) - 0.5), y = fract(v * (0.20 + 0.16 * r) - t * (0.9 + 1.5 * r) + r * 7.0);
        c += mix(vec3(0.55, 0.72, 1.0), vec3(1.0, 0.76, 0.40), step(0.55, fract(r * 13.0))) * step(0.70, r) * smoothstep(0.30, 0.0, x) * smoothstep(0.72, 1.0, y) * smoothstep(1.0, 0.985, y) * 0.95 * pa;
    }
    // abajo, el ojo de luz hacia el que se cae; arriba, lo que va quedando
    float ba = max(0.0, -d.y);
    float es = 0.5 + 0.5 * sin(an * PI * 2.0 * 5.0 + log(max(0.02, ho)) * 7.0 + t * 2.4);
    c += vec3(1.0, 0.60, 0.24) * (pow(ba, 5.0) * 0.75 + pow(ba, 40.0) * 1.6) * (0.65 + 0.35 * es * smoothstep(0.04, 0.3, ho));
    c = mix(c, vec3(0.02, 0.018, 0.06), smoothstep(0.55, 0.98, d.y) * 0.85);
    c += vec3(0.75, 0.82, 1.0) * pow(max(0.0, d.y), 90.0) * 0.8;
    // relámpagos
    c += vec3(0.62, 0.66, 1.0) * Hacia.w * (0.20 + 0.9 * smoothstep(0.45, 0.8, n));
    return c;
}

vec3 cielo(float e, vec3 d, float t) { return e < 1.5 ? pasado(d, t) : e < 2.5 ? futuro(d, t) : caida(d, t); }

/** La luz de cada época sobre la arena de verdad. */
vec3 luz(float e, vec3 c, vec3 n, vec3 w, float t) {
    float g = mix(1.0, 2.5, Sol.w), l = dot(c, vec3(0.3, 0.55, 0.15));
    if (e < 0.5) return c;
    vec3 gr = mix(vec3(l), c, 0.72);
    if (e < 1.5) return gr * (vec3(0.78, 0.62, 0.74) * (0.75 + 0.25 * n.y) * g + vec3(1.0, 0.62, 0.30) * max(0.0, dot(n, Sol.xyz)) * 1.9 * g) + c * 0.12;
    if (e < 2.5) return gr * (vec3(0.40, 0.44, 0.86) * (0.8 + 0.2 * n.y) * g + vec3(0.95, 0.20, 0.75) * max(0.0, dot(n, normalize(vec3(Sol.x, 0.15, Sol.z)))) * 1.0 * g + vec3(0.10, 0.75, 0.95) * max(0.0, dot(n, normalize(vec3(-Sol.x, 0.2, -Sol.z)))) * 1.1 * g) + c * 0.22;
    return gr * (vec3(0.52, 0.42, 0.78) * (0.85 + 0.15 * n.y) * g + vec3(1.0, 0.55, 0.20) * max(0.0, -n.y + 0.15) * 1.2 * g + vec3(0.7, 0.75, 1.0) * Hacia.w * 1.6) + c * 0.20;
}

// ------------------------------------------------------------------ la arena, vestida de cada época
const vec3 ORO = vec3(1.0, 0.66, 0.26);

/** Del centro hacia el sol: ¿le llega la luz entre las columnas y los arcos? (pilares a 24 bloques, uno por hora) */
float entreArcos(vec2 q, vec3 s, out float e, out float y) {
    vec2 u = normalize(s.xz);
    float b = dot(q, u), k = -b + sqrt(max(0.0, b * b - dot(q, q) + 576.0));
    vec2 x = q + u * k;
    y = k * s.y / max(0.05, length(s.xz));
    e = (fract(atan(x.x, -x.y) / (PI / 6.0) + 0.5) - 0.5) * 12.4;
    float bl = 0.06 + k * 0.022, ab = 4.2 * sqrt(max(0.0, 1.0 - pow(max(0.0, y - 4.2) / 7.7, 1.7)));
    return smoothstep(ab + bl, ab - bl, 6.2 - abs(e));
}

vec2 mapa(vec2 q) { return texture(Mapa, q / 64.0 + 0.5).rg; }

/** Baja por un hoyo (o no): devuelve qué tan hondo toca, y mueve {@code q} hasta ahí. */
float hoyo(inout vec2 q, vec3 d, out vec3 n) {
    const float H = 0.62;
    n = vec3(0, 1, 0);
    if (mapa(q).r < 0.05) return 0.0;
    vec2 v = d.xz / max(0.14, -d.y);
    float h = 0.0, m = mapa(q).r * H;
    for (int i = 0; i < 12; i++) {
        h += H / 12.0;
        m = mapa(q + v * h).r * H;
        if (m <= h) break;
    }
    h = min(h, H);
    q += v * h;
    float e = 1.0 / 16.0;
    vec2 g = vec2(mapa(q + vec2(e, 0)).r - mapa(q - vec2(e, 0)).r, mapa(q + vec2(0, e)).r - mapa(q - vec2(0, e)).r) * H / (2.0 * e);
    n = normalize(vec3(g.x, 1.0, g.y));
    return h;
}

/** Losas de formas distintas: x = cuánto falta para la orilla, y = azar de la losa. */
vec2 losas(vec2 p) {
    vec2 i = floor(p), f = fract(p), c = vec2(0), o = vec2(0);
    float m = 9.0;
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
        vec2 g = vec2(x, y), a = vec2(azar(i + g), azar(i + g + 41.0)) * 0.8 + 0.1, r = g + a - f;
        float l = dot(r, r);
        if (l < m) { m = l; o = r; c = g; }
    }
    float b = 9.0;
    for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) {
        vec2 g = c + vec2(x, y), r = g + vec2(azar(i + g), azar(i + g + 41.0)) * 0.8 + 0.1 - f, k = r - o;
        if (dot(k, k) > 0.0001) b = min(b, dot(0.5 * (o + r), normalize(k)));
    }
    return vec2(b, azar(i + c + 7.0));
}

/** Lo encendido, con su costra: no un charco parejo de luz. */
float costra(vec2 q, float cal, float t) {
    vec2 p = q * 1.7 + vec2(ruido(q * 2.0 + t * 0.15), ruido(q * 2.0 + 9.0 - t * 0.12));
    float a = 1.0 - abs(ruido(p * 1.6) * 2.0 - 1.0), b = 1.0 - abs(ruido(p * 4.1 + 3.0) * 2.0 - 1.0);
    return cal * (0.10 + 1.15 * pow(a, 5.0) + 0.55 * pow(b, 7.0) + 0.55 * smoothstep(0.55, 1.0, cal) * ruido(p * 0.8 + t * 0.3));
}

float raya(float x, float a, float aa) { return smoothstep(a + aa, a - aa, abs(x)); }

vec3 pisoPasado(vec2 q, vec3 n, vec3 d, float h, float cal, float aa, float t) {
    float r = length(q), an = atan(q.x, -q.y), f = (fract(an / (PI / 6.0) + 0.5) - 0.5) * 2.0, oro = 0.0, br = 0.34;
    vec2 pi = floor(q * 16.0) / 16.0;
    float ve = nubes(pi * 0.55), lo;
    vec3 crema = mix(vec3(0.80, 0.69, 0.56), vec3(0.96, 0.88, 0.76), ve), rosa = mix(vec3(0.46, 0.22, 0.20), vec3(0.66, 0.36, 0.30), ve), azul = mix(vec3(0.07, 0.11, 0.24), vec3(0.16, 0.24, 0.42), ve);
    vec3 a;
    float ju = 0.0;
    if (r < 13.0) {
        // anillos de losas, dos colores
        float k = floor((r - 2.6) / 2.6), m = k < 0.0 ? 12.0 : 12.0 * (1.0 + floor(k * 0.5 + 0.5)), x = an / (2.0 * PI) * m + k * 0.5;
        lo = azar(vec2(floor(x + m), k));
        a = k < 0.0 ? azul : mod(floor(x + m) + k, 2.0) < 0.5 ? crema : mix(crema, rosa, 0.82);
        ju = max(raya((fract(x) - 0.5 - 0.5 * sign(fract(x) - 0.5)) * 2.0 * PI * r / m, 0.035, aa), raya((fract((r - 2.6) / 2.6 + 0.5) - 0.5) * 2.6, 0.035, aa)) * step(0.0, k);
        oro = k < 0.0 ? max(raya(r - 2.45, 0.10, aa), step(r, 2.2) * smoothstep(0.1, -0.1, abs(f) - (1.0 - r / 2.1))) : 0.0;
    } else if (r < 21.5) {
        // los rayos de las doce horas
        float pu = 1.0 - (r - 13.0) / 8.5, bo = (abs(f) - pu) * r * PI / 12.0;
        lo = azar(vec2(floor(an / (PI / 6.0) + 0.5), 3.0));
        a = bo < 0.0 ? azul : crema;
        float x = an / (2.0 * PI) * 48.0;
        ju = bo < 0.0 ? 0.0 : max(raya((fract(x + 0.5) - 0.5) * 2.0 * PI * r / 48.0, 0.03, aa), raya((fract((r - 13.0) / 2.125 + 0.5) - 0.5) * 2.125, 0.03, aa));
        oro = max(raya(bo, 0.09, aa), raya(f * r * PI / 12.0, 0.05, aa) * step(bo, 0.0));
    } else {
        float x = an / (2.0 * PI) * 72.0;
        lo = azar(vec2(floor(x), floor(r / 2.2)));
        a = mix(crema, rosa, 0.25);
        ju = max(raya((fract(x + 0.5) - 0.5) * 2.0 * PI * r / 72.0, 0.03, aa), raya(r - 23.7, 0.03, aa));
    }
    oro = max(oro, max(raya(r - 13.0, 0.16, aa), max(raya(r - 21.5, 0.20, aa), raya(r - 26.1, 0.25, aa))));
    oro *= step(h, 0.01);
    a *= 0.86 + 0.24 * lo;
    a = mix(a, a * 0.35, ju * (1.0 - oro));
    a = mix(a, vec3(0.80, 0.50, 0.17) * (0.75 + 0.5 * ve), oro);
    if (h > 0.01) {                                                     // por dentro: mampostería y tierra vieja
        // en la orilla, las losas rotas y manchadas; más abajo, la mampostería
        a = mix(a * (0.45 + 0.35 * azar(floor(q * 16.0))), mix(vec3(0.50, 0.37, 0.28), vec3(0.20, 0.13, 0.12), h * 1.5) * (0.7 + 0.6 * azar(floor(q * 16.0))), smoothstep(0.10, 0.26, h));
        br = 0.0;
    }
    float e, y, so = entreArcos(q, Sol.xyz, e, y);
    vec3 c = a * (vec3(0.50, 0.38, 0.52) + vec3(1.45, 0.86, 0.42) * so * (0.40 + 1.9 * max(0.0, dot(n, Sol.xyz))));
    // pulido: se refleja el atardecer, y el sol entre los arcos
    vec3 R = reflect(d, normalize(n + vec3(lo - 0.5, 0.0, fract(lo * 7.0) - 0.5) * 0.030));
    R.y = abs(R.y);
    float fr = br * (0.10 + 0.90 * pow(1.0 - abs(d.y), 4.0)) * (1.0 + oro * 1.5), ee, yy, pa = entreArcos(q, R, ee, yy);
    vec3 re = mix(vec3(0.34, 0.23, 0.24), tarde(R), yy < 15.0 ? pa : 1.0);
    c = mix(c, re, clamp(fr, 0.0, 0.75)) + re * oro * 0.25;
    c += ORO * pow(max(0.0, dot(R, Sol.xyz)), 220.0) * 1.6 * so;
    c += vec3(1.0, 0.50, 0.14) * costra(q, cal, t) * (0.9 + 1.0 * smoothstep(0.0, 0.5, h));
    return c;
}

vec3 pisoFuturo(vec2 q, vec3 n, vec3 d, float h, float cal, float aa, float t) {
    float r = length(q), an = atan(q.x, -q.y), f = (fract(an / (PI / 6.0) + 0.5) - 0.5) * r * PI / 6.0;
    // panales de vidrio
    vec2 k = q / 2.2, s = vec2(1.0, 1.7320508), a = mod(k, s) - s * 0.5, b = mod(k - s * 0.5, s) - s * 0.5, g = dot(a, a) < dot(b, b) ? a : b, id = k - g;
    float bo = (0.5 - max(abs(g.x), dot(abs(g), vec2(0.5, 0.8660254)))) * 2.2, lo = azar(floor(id * 7.0 + 0.5));
    vec3 C = vec3(0.10, 0.80, 1.0), M = vec3(1.0, 0.16, 0.72);
    vec3 c = mix(vec3(0.012, 0.014, 0.036), vec3(0.030, 0.034, 0.080), lo);
    float on = smoothstep(0.80, 1.0, sin(t * 0.7 + lo * 40.0)) * step(0.45, lo);
    c += mix(C, M, step(0.80, lo)) * on * 0.16 * smoothstep(0.0, 0.5, bo);
    float li = raya(bo, 0.028, aa);
    float ola = exp(-pow(fract(r / 26.0 - t * 0.16) * 9.0 - 4.5, 2.0) * 1.4);
    vec3 neo = C * li * (0.16 + 1.1 * ola);
    neo += C * (raya(r - 13.0, 0.09, aa) + raya(r - 2.6, 0.07, aa)) * 1.5 + M * raya(r - 21.5, 0.13, aa) * 1.7 + C * raya(r - 26.0, 0.16, aa) * 1.5;
    float ra = raya(f, 0.06, aa) * step(13.0, r) * step(r, 21.5);
    neo += mix(C, vec3(1.0), 0.3) * ra * (0.25 + 2.6 * smoothstep(0.86, 1.0, fract(r * 0.07 - t * 0.55 + azar(vec2(floor(an / (PI / 6.0) + 0.5), 2.0)))));
    float ti = abs(fract(an / (2.0 * PI) * 60.0 + 0.5) - 0.5) / 60.0 * 2.0 * PI * r;
    neo += C * raya(ti, 0.045, aa) * step(20.0, r) * step(r, 21.2) * 0.9;
    neo *= step(h, 0.01);
    // halo de cada línea gruesa
    neo += C * (exp(-abs(r - 13.0) * 2.4) + exp(-abs(r - 26.0) * 2.0)) * 0.10 + M * exp(-abs(r - 21.5) * 1.7) * 0.16;
    vec3 R = reflect(d, normalize(n + vec3(lo - 0.5, 0.0, fract(lo * 7.0) - 0.5) * 0.022));
    R.y = abs(R.y);
    float fr = 0.10 + 0.78 * pow(1.0 - abs(d.y), 3.0), e, y;
    vec3 re = futuro(R, t);
    entreArcos(q, R, e, y);
    if (y < 21.0) {                                                     // las antenas, de cabeza en el piso
        float w = abs(e), gr = 0.10 + 0.012 * y;
        re = mix(re, vec3(0.02, 0.02, 0.05), smoothstep(1.75, 1.6, w) * step(y, 13.5));
        re += (M * exp(-pow(w / (0.28 + gr), 2.0)) * step(1.6, y) * 1.3 + C * exp(-pow((w - 1.0) / (0.10 + gr), 2.0)) * 1.2) * smoothstep(12.0, 10.5, y);
    }
    if (h > 0.01) {
        c = mix(c * 0.6, mix(vec3(0.05, 0.06, 0.11), vec3(0.010, 0.010, 0.022), h * 1.5) * (0.6 + 0.8 * azar(floor(q * 16.0))), smoothstep(0.06, 0.20, h));
        // los cables y las capas cortadas
        neo += mix(C, M, step(0.5, fract(h * 5.0))) * smoothstep(0.35, 0.0, abs(fract(h * 9.0) - 0.5)) * 0.45 * (1.0 - n.y * 0.7);
        fr *= 0.15;
    }
    c = mix(c, re, clamp(fr, 0.0, 0.85)) + neo;
    c += mix(C, M, smoothstep(0.30, 0.95, cal)) * costra(q, cal, t) * (1.0 + 1.0 * smoothstep(0.0, 0.5, h));
    return c;
}

/** Lo que falta del piso en la caída (1 = ya no hay). */
float falta(vec2 q, out vec2 l) {
    l = losas(q * 0.42);
    float r = length(q);
    return max(smoothstep(0.0, 0.02, (r - 23.3) * 0.34 - l.y), step(0.955, l.y) * step(4.0, r));
}

vec3 pisoCaida(vec2 q, vec3 n, vec3 d, float h, float cal, float aa, float t) {
    vec2 l, l2;
    float no = falta(q, l), r = length(q);
    vec2 v = d.xz / max(0.14, -d.y);
    vec3 fue = vec3(1.0, 0.50, 0.15);
    if (no > 0.5 || h > 0.50) {
        // el hueco: se ve el canto de la losa de enfrente y, más allá, el pozo
        for (int i = 1; i <= 4; i++) {
            float y = float(i) * 0.28;
            if (falta(q + v * y, l2) < 0.5 && h < 0.5) return mix(vec3(0.13, 0.10, 0.15), fue * 0.9, pow(y / 1.12, 2.0) * 0.55) * (0.55 + 0.7 * ruido((q + v * y) * 6.0));
        }
        return caida(d, t);
    }
    float ve = nubes(floor(q * 16.0) / 16.0 * 0.8);
    vec3 a = mix(vec3(0.085, 0.072, 0.115), vec3(0.24, 0.205, 0.27), ve) * (0.72 + 0.55 * l.y);
    float an = atan(q.x, -q.y), vivo = step(0.35, ruido(q * 0.55 + 20.0));
    // restos del reloj que fue
    float oro = max(raya(r - 13.0, 0.16, aa), raya(r - 21.5, 0.20, aa)) * vivo * step(0.06, l.x);
    a = mix(a, vec3(0.42, 0.25, 0.10) * (0.6 + 0.8 * ve), oro);
    vec3 nn = normalize(n + vec3(l.y - 0.5, 0.0, fract(l.y * 9.0) - 0.5) * 0.35);
    if (h > 0.01) a = mix(vec3(0.16, 0.12, 0.14), vec3(0.05, 0.035, 0.05), h * 1.7) * (0.6 + 0.8 * azar(floor(q * 16.0)));
    vec3 c = a * (vec3(0.95, 0.78, 1.15) + vec3(0.9, 0.95, 1.3) * Hacia.w * 1.8 + vec3(1.0, 0.72, 0.42) * max(0.0, dot(nn, normalize(vec3(Sol.x, 0.5, Sol.z)))) * 0.9);
    // entre losa y losa se asoma la luz de abajo, y late hacia afuera
    float la = 0.55 + 0.45 * sin(r * 0.55 - t * 2.6), x = l.x / 0.42;
    c *= 0.25 + 0.75 * smoothstep(0.02, 0.16, x);
    c += fue * (exp(-x * 20.0) * (1.1 + 1.3 * la) + exp(-x * 4.5) * 0.16 * (0.4 + la)) * (h > 0.01 ? 0.4 : 1.0);
    c += vec3(1.0, 0.56, 0.20) * cal * (0.5 + 2.0 * smoothstep(0.0, 0.5, h));
    return c;
}

/** Paredes, brazos y la panza de la arena. */
vec3 muro(float e, vec3 w, vec3 n, vec3 d, float t) {
    vec2 q = abs(n.y) > 0.5 ? w.xz : vec2(abs(n.x) > 0.5 ? w.z : w.x, w.y), i = vec2(floor(q.x * 0.8 + 0.5 * mod(floor(q.y * 1.6), 2.0)), floor(q.y * 1.6));
    vec2 f = abs(fract(vec2(q.x * 0.8 + 0.5 * mod(i.y, 2.0), q.y * 1.6)) - 0.5);
    float lo = azar(i + floor(w.y * 0.1)), ju = max(smoothstep(0.455, 0.475, f.x), smoothstep(0.42, 0.45, f.y)), ve = nubes(floor(q * 16.0) / 16.0 * 0.9), so = max(0.0, dot(n, Sol.xyz));
    if (e < 1.5) {
        vec3 a = mix(vec3(0.62, 0.50, 0.40), vec3(0.92, 0.82, 0.68), ve) * (0.80 + 0.30 * lo) * (1.0 - 0.55 * ju);
        return a * (mix(vec3(0.50, 0.33, 0.44), vec3(0.62, 0.56, 0.78), n.y * 0.5 + 0.5) + vec3(1.35, 0.82, 0.42) * so);
    }
    if (e < 2.5) {
        vec3 a = mix(vec3(0.06, 0.065, 0.11), vec3(0.17, 0.18, 0.27), ve) * (0.8 + 0.3 * lo) * (1.0 - 0.6 * ju);
        float li = smoothstep(0.06, 0.03, abs(fract(w.y * 0.5) - 0.5)) * smoothstep(0.7, 1.0, sin(w.y * 0.9 - t * 2.0 + lo));
        return a * (vec3(0.75, 0.55, 1.0) + vec3(0.9, 0.3, 0.8) * so) + vec3(0.10, 0.75, 1.0) * (li * 1.2 + ju * 0.05);
    }
    vec3 a = mix(vec3(0.09, 0.075, 0.12), vec3(0.28, 0.24, 0.31), ve) * (0.75 + 0.4 * lo) * (1.0 - 0.6 * ju);
    return a * (mix(vec3(1.25, 0.66, 0.34), vec3(0.62, 0.55, 0.92), n.y * 0.5 + 0.5) + vec3(0.9, 0.95, 1.3) * Hacia.w) + vec3(1.0, 0.45, 0.12) * ju * smoothstep(0.55, 0.9, ruido(q * 0.7 + 5.0)) * (0.8 + 0.4 * sin(t * 2.0 + lo * 9.0));
}

/** Un punto de la arena en la época {@code e} ({@code c} = como es de verdad). */
vec3 vestida(float e, vec3 c, vec3 n, vec3 w, vec3 d, float t, float lejos) {
    if (e < 0.5) return c;
    bool arriba = n.y > 0.5 && abs(w.y) < 0.6;
    if (!arriba) {
        // los faroles y sus cadenas se quedan como son (sus caras no llegan a la orilla del bloque); lo de piedra, no
        float l = dot(c, vec3(0.3, 0.55, 0.15)), k = abs(n.y) > 0.5 ? w.y : abs(n.x) > 0.5 ? w.x + 0.5 : w.z + 0.5;
        bool farol = w.y > 2.0 && abs(k - floor(k + 0.5)) > 0.03 + lejos * 0.0006;
        return farol ? max(luz(e, c, n, w, t), c * step(0.5, l) * 1.3) : muro(e, w, n, d, t);
    }
    vec3 m;
    vec2 q = w.xz;
    float h = hoyo(q, d, m), cal = mapa(q).g, aa = clamp(lejos * 0.0016 / max(0.10, -d.y), 0.012, 0.5);
    cal *= cal;
    c = e < 1.5 ? pisoPasado(q, m, d, h, cal, aa, t) : e < 2.5 ? pisoFuturo(q, m, d, h, cal, aa, t) : pisoCaida(q, m, d, h, cal, aa, t);
    // al pie de cada columna, su sombra
    float an = atan(q.x, -q.y), a0 = floor(an / (PI / 6.0) + 0.5) * PI / 6.0;
    return c * (0.45 + 0.55 * smoothstep(1.2, 3.4, length(q - vec2(sin(a0), -cos(a0)) * 24.0)));
}

void main() {
    float z = texture(Profundo, uv).r;
    vec4 p4 = Inversa * vec4(vec3(uv, z) * 2.0 - 1.0, 1.0);
    vec3 p = p4.xyz / p4.w, w = p + Camara.xyz;
    vec4 l4 = Inversa * vec4(uv * 2.0 - 1.0, 1.0, 1.0);
    vec3 d = normalize(l4.xyz / l4.w);
    bool fuera = z > 0.999999 || length(w.xz) > Camara.w || w.y < -14.0;
    float t = Epoca.w;
    // el cambio sale de donde está él y se abre como papel que se quema
    // (cuando ya terminó no se calcula nada de esto: es casi toda la pelea)
    float e = Epoca.x, fi = 0.0;
    if (Epoca.z < 1.0) {
        float an = acos(clamp(dot(d, Hacia.xyz), -1.0, 1.0)) / PI;
        vec2 q = d.xz / (1.0 + abs(d.y)) * 3.0;
        float de = Epoca.z * 1.30 - an - (nubes(q * 2.0 + d.y * 3.0) - 0.5) * 0.26;
        e = de > 0.0 ? Epoca.x : Epoca.y;
        fi = Epoca.z <= 0.0 ? 0.0 : exp(-abs(de) * 26.0) + 0.35 * exp(-abs(de) * 7.0);
    }
    vec3 c = texture(Escena, uv).rgb;
    gl_FragDepth = z;
    if (fuera) {
        if (e > 0.5) {
            c = cielo(e, d, t);
            c += (azar(uv * 913.0 + t) - 0.5) / 128.0;                 // sin escalones en los degradados
            gl_FragDepth = 1.0;
        } else if (fi < 0.01) {
            discard;
        }
        c += vec3(1.0, 0.70, 0.30) * fi * Borde;
    } else {
        vec3 n = normalize(cross(dFdx(p), dFdy(p)));
        if (dot(n, p) > 0.0) n = -n;
        // en los bordes entre bloques la derivada se equivoca: se queda con el eje más cercano
        vec3 an3 = abs(n);
        n = an3.y > an3.x && an3.y > an3.z ? vec3(0, sign(n.y), 0) : an3.x > an3.z ? vec3(sign(n.x), 0, 0) : vec3(0, 0, sign(n.z));
        float dp = Epoca.z >= 1.0 ? 1.0 : smoothstep(0.0, 3.0, Epoca.z * 46.0 - length(w.xz));
        if (Epoca.x < 0.5 && dp >= 1.0) discard;
        float le = length(p);
        c = dp >= 1.0 ? vestida(Epoca.x, c, n, w, d, t, le) : dp <= 0.0 ? vestida(Epoca.y, c, n, w, d, t, le) : mix(vestida(Epoca.y, c, n, w, d, t, le), vestida(Epoca.x, c, n, w, d, t, le), dp);
        if (dp > 0.0 && dp < 1.0) c += vec3(1.0, 0.72, 0.32) * sin(dp * PI) * 1.5;       // por donde va pasando el cambio, arde
    }
    fragColor = vec4(c, 1.0);
}
