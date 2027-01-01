#version 150

// Toda la magia de El Campanero sale de aquí: cada efecto es un "modo" dibujado con matemáticas (sin texturas).
uniform vec4 ColorModulator;
uniform float Modo;
uniform float Tiempo;
uniform vec4 A;
uniform vec4 B;

in vec2 uv;
in vec4 tinte;

out vec4 fragColor;

#define PI 3.14159265
#define TAU 6.2831853

float azar(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float ruido(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(azar(i), azar(i + vec2(1, 0)), f.x), mix(azar(i + vec2(0, 1)), azar(i + vec2(1, 1)), f.x), f.y);
}
float nubes(vec2 p) { return ruido(p) * 0.55 + ruido(p * 2.1 + 7.3) * 0.3 + ruido(p * 4.3 + 3.1) * 0.15; }
mat2 giro(float a) { float c = cos(a), s = sin(a); return mat2(c, s, -s, c); }
/** Un trazo de ancho w a distancia d, con su resplandor. */
float trazo(float d, float w) { float s = min(fwidth(d), w * 1.2 + 0.004) + 1e-5; return 1.0 - smoothstep(w, w + s * 1.5, abs(d)); }
float halo(float d, float w) { return exp(-abs(d) / w); }
float seg(vec2 p, vec2 a, vec2 b) { vec2 q = p - a, e = b - a; return length(q - e * clamp(dot(q, e) / dot(e, e), 0.0, 1.0)); }

// los números romanos de la carátula: 0 nada, 1 = I, 2 = V, 3 = X
const int NUM[48] = int[48](3, 1, 1, 0, 1, 0, 0, 0, 1, 1, 0, 0, 1, 1, 1, 0, 1, 1, 1, 1, 2, 0, 0, 0, 2, 1, 0, 0, 2, 1, 1, 0, 2, 1, 1, 1, 1, 3, 0, 0, 3, 0, 0, 0, 3, 1, 0, 0);

float romano(vec2 p, int h) {
    float ancho = 0.0;
    for (int i = 0; i < 4; i++) { int c = NUM[h * 4 + i]; ancho += c == 0 ? 0.0 : c == 1 ? 0.55 : 1.0; }
    float x = -ancho * 0.5, d = 9.0;
    for (int i = 0; i < 4; i++) {
        int c = NUM[h * 4 + i];
        if (c == 0) break;
        float w = c == 1 ? 0.55 : 1.0, m = x + w * 0.5;
        if (c == 1) d = min(d, seg(p, vec2(m, -0.9), vec2(m, 0.9)));
        if (c == 2) d = min(d, min(seg(p, vec2(m - 0.38, 0.9), vec2(m, -0.9)), seg(p, vec2(m + 0.38, 0.9), vec2(m, -0.9))));
        if (c == 3) d = min(d, min(seg(p, vec2(m - 0.38, 0.9), vec2(m + 0.38, -0.9)), seg(p, vec2(m + 0.38, 0.9), vec2(m - 0.38, -0.9))));
        x += w;
    }
    return d;
}

vec3 ORO = vec3(1.0, 0.66, 0.22);
vec3 BLANCO = vec3(1.0, 0.95, 0.82);
vec3 AZUL = vec3(0.34, 0.52, 1.0);

/** La carátula: A.x = horas encendidas, A.y = qué tanto ya se dibujó (0..1), A.z = furia, A.w = fogonazo de la última hora. */
vec4 caratula() {
    float r = length(uv);
    if (r > 1.08) discard;
    float ang = atan(uv.x, uv.y);                       // 0 arriba, crece como las manecillas
    float v = fract(ang / TAU + 1.0);
    float sale = smoothstep(0.0, 0.12, A.y * 1.15 - v * step(0.5, r) - (0.5 - r) * step(r, 0.5) * 0.9);
    vec3 c = vec3(0);
    float l = trazo(r - 0.985, 0.006) + trazo(r - 0.90, 0.0035) + trazo(r - 0.66, 0.004) + 0.7 * trazo(r - 0.635, 0.002);
    float m = (fract(v * 60.0 + 0.5) - 0.5) / 60.0 * TAU * r;
    l += trazo(m, 0.0035) * step(0.915, r) * step(r, 0.97);
    c += ORO * l * 0.95 + ORO * (halo(r - 0.985, 0.03) + 0.6 * halo(r - 0.65, 0.03)) * 0.35;
    // los doce números: apagados, y de oro encendido los que ya sonaron
    float s = floor(v * 12.0 + 0.5);
    int h = int(mod(s, 12.0));
    float al = ang - s / 12.0 * TAU;
    vec2 q = vec2(sin(al) * r, cos(al) * r - 0.78) / vec2(0.055, 0.075);
    if (B.x > 0.5) q = -q;                                // la del cielo: derechos para quien los ve desde abajo
    float d = romano(q, h);
    float num = h == 0 ? 12.0 : float(h);
    float on = step(num, A.x + 0.01);
    float ultima = on * step(A.x - 0.99, num) * A.w;
    float g = trazo(d, 0.13);
    c += mix(ORO * 0.28, BLANCO * 1.5, on) * g + on * ORO * exp(-max(d, 0.0) * 1.7) * (0.75 + 2.4 * ultima);
    // el encaje de adentro: dos estrellas de doce puntas que giran al revés una de la otra
    for (int i = 0; i < 2; i++) {
        vec2 p = giro(Tiempo * (i == 0 ? 0.10 : -0.16) * (1.0 + A.z)) * uv / (i == 0 ? 0.62 : 0.40);
        float a = atan(p.x, p.y), R = length(p), k = TAU / 12.0, e = 9.0;
        for (int j = 0; j < 2; j++) {
            float f = mod(a + (float(j)) * k * 0.5, k) - k * 0.5;
            e = min(e, abs(R * cos(f) * cos(k * (i == 0 ? 2.0 : 1.5)) + R * abs(sin(f)) * sin(k * (i == 0 ? 2.0 : 1.5)) - cos(k * (i == 0 ? 2.0 : 1.5))));
        }
        c += mix(ORO, AZUL, 0.55) * (trazo(e, 0.008) * 0.55 + halo(e, 0.05) * 0.10) * step(R, 1.0);
        c += ORO * trazo(R - 1.0, 0.006) * 0.6;
    }
    c += ORO * trazo(r - 0.17 - 0.012 * sin(ang * 12.0 - Tiempo * 1.5), 0.005) + ORO * exp(-r * 9.0) * 0.7;
    float corre = exp(-fract(v - Tiempo * 0.07) * 7.0);
    c *= 0.72 + 0.9 * corre * step(0.6, r) + 0.5 * A.z;
    c += ORO * halo(A.y - v, 0.02) * step(0.6, r) * step(r, 1.0) * (1.0 - A.y) * 3.0;
    float tapa = (0.40 * smoothstep(1.02, 0.96, r) + 0.2 * l) * sale;
    return vec4(c * sale, tapa);
}

/** Onda de choque en el piso: A.x = radio (0..1), A.y = grueso, A.z = fuerza. */
vec4 onda() {
    float r = length(uv), ang = atan(uv.y, uv.x);
    float d = r - A.x + (nubes(vec2(ang * 5.0, Tiempo * 1.5)) - 0.5) * A.y * 0.35;
    float w = A.y;
    vec3 c = BLANCO * trazo(d, w * 0.10) * 1.6 + ORO * halo(d, w * 0.35) * 1.3;
    float cola = smoothstep(-w * 7.0, 0.0, d) * step(d, 0.0);
    float rayas = pow(ruido(vec2(ang * 60.0, 3.0)), 3.0) * 1.6 + 0.25;
    c += mix(AZUL, ORO, cola) * cola * cola * rayas * 0.75;
    c += ORO * trazo(r - A.x + w * 2.2, w * 0.05) * 0.8 + AZUL * trazo(r - A.x + w * 3.8, w * 0.04) * 0.7;
    if (r > 1.0) discard;
    c *= A.z * smoothstep(1.0, 0.93, r);
    return vec4(c, clamp(max(c.r, c.b) * 0.35, 0.0, 0.5));
}

/** Una manecilla de luz acostada. uv.x = 0..1 a lo largo, uv.y = -1..1; A.x = largo / medio ancho, A.y = fuerza, A.z = 1 la de las horas. */
vec4 manecilla() {
    vec2 p = vec2(uv.x * A.x, uv.y);
    float L = A.x, x = uv.x;
    float w = 0.17 * (1.0 - x * 0.55);
    w = mix(w, 0.34 * (1.0 - smoothstep(0.80, 1.0, x)), smoothstep(0.77, 0.80, x));
    float d = max(abs(p.y) - w, max(-p.x, p.x - L));
    vec2 o = p - vec2(L * 0.70, 0.0);
    float aro = abs(length(o) - 0.46) - 0.10;
    d = max(d, 0.40 - length(o));
    d = min(d, aro);
    if (A.z > 0.5) d = min(d, abs(length(p - vec2(L * 0.84, 0.0)) - 0.30) - 0.09);
    float s = fwidth(d);
    float dentro = 1.0 - smoothstep(0.0, s * 1.5, d);
    float flujo = nubes(vec2(p.x * 0.9 - Tiempo * 7.0, p.y * 3.0));
    vec3 base = mix(ORO, A.z > 0.5 ? vec3(0.62, 0.72, 1.0) : ORO, 0.75);
    vec3 c = mix(base, BLANCO, 0.45 + 0.55 * flujo) * dentro * 1.35;
    c += base * exp(-max(d, 0.0) * 4.2) * 0.85 + BLANCO * trazo(d, 0.03) * 0.9;
    c += base * pow(flujo, 4.0) * exp(-abs(p.y) * 2.2) * 1.5;
    float f = A.y * smoothstep(0.0, 0.03, x) * smoothstep(1.0, 0.985, abs(uv.y));
    return vec4(c * f, clamp(dentro * 0.75 + 0.25 * exp(-max(d, 0.0) * 3.0), 0.0, 1.0) * f);
}

/** La pared de luz que levanta una manecilla al barrer (para verla venir con los ojos al ras del piso). uv.y = 0 abajo. */
vec4 cortina() {
    float y = uv.y, x = uv.x;
    float n = nubes(vec2(x * A.x * 1.6 - Tiempo * 1.2, y * 1.6 - Tiempo * 2.6));
    float lla = smoothstep(0.0, 0.5, n * (1.25 - y) - y * 0.42);
    vec3 base = A.z > 0.5 ? vec3(0.45, 0.58, 1.0) : ORO;
    vec3 c = base * lla * 0.95 + BLANCO * exp(-y * 16.0) * 1.2 + base * exp(-y * 4.0) * 0.55;
    float raya = pow(ruido(vec2(x * A.x * 9.0, Tiempo * 1.4)), 5.0) * exp(-y * 2.0) * 2.4;
    c += BLANCO * raya;
    float f = A.y * smoothstep(0.0, 0.05, x) * smoothstep(1.0, 0.94, x) * smoothstep(1.0, 0.7, y);
    return vec4(c * f, clamp(lla * 0.35 + exp(-y * 9.0) * 0.4, 0.0, 0.7) * f);
}

/** El relojito que corre al revés bajo tus pies: A.x = 0..1 lo que falta para que te regrese. */
vec4 marca() {
    float r = length(uv), ang = atan(uv.x, uv.y), v = fract(ang / TAU + 1.0);
    if (r > 1.0) discard;
    float queda = step(v, 1.0 - A.x);
    vec3 col = mix(AZUL, vec3(1.0, 0.25, 0.18), smoothstep(0.55, 1.0, A.x));
    vec3 c = col * (trazo(r - 0.93, 0.02) + 0.6 * trazo(r - 0.80, 0.008)) + col * halo(r - 0.93, 0.07) * 0.6;
    c += col * queda * smoothstep(0.78, 0.2, r) * 0.35;
    float m = (fract(v * 12.0 + 0.5) - 0.5) / 12.0 * TAU * r;
    c += BLANCO * trazo(m, 0.014) * step(0.83, r) * step(r, 0.90);
    vec2 a = giro(Tiempo * (5.0 + 16.0 * A.x)) * uv, b = giro(Tiempo * (0.9 + 2.5 * A.x)) * uv;
    c += BLANCO * (1.0 - smoothstep(0.018, 0.04, seg(a, vec2(0), vec2(0, 0.72)))) * 1.3 + BLANCO * (1.0 - smoothstep(0.03, 0.05, seg(b, vec2(0), vec2(0, 0.45))));
    c += col * exp(-abs(r - (1.0 - fract(Tiempo * 1.6)) * 0.93) * 26.0) * 0.6;
    return vec4(c * A.y, (0.38 * smoothstep(1.0, 0.9, r)) * A.y);
}

/** El filo de un tajo: uv.x = 0..1 por donde pasa, uv.y = 0 (mano) .. 1 (punta). A.x = por dónde va, A.y = fuerza. */
vec4 tajo() {
    float cola = A.x - uv.x;
    if (cola < 0.0) discard;
    float y = uv.y;
    float vida = exp(-cola * (2.6 + 3.0 * A.z));
    float fibra = ruido(vec2(y * 26.0, uv.x * 3.0)) * 0.6 + ruido(vec2(y * 70.0, uv.x * 5.0)) * 0.4;
    float forma = smoothstep(0.05, 0.55, y) * smoothstep(1.0, 0.97, y);
    float filo = exp(-abs(y - 0.955) * 42.0);
    vec3 c = mix(vec3(0.75, 0.26, 0.05), ORO, vida) * forma * pow(fibra, 1.0 + cola * 6.0) * 1.5 * vida;
    c += BLANCO * filo * vida * 2.0 + BLANCO * exp(-cola * 34.0) * forma * 1.6;
    c += AZUL * forma * exp(-abs(y - 0.5) * 7.0) * vida * 0.22;
    return vec4(c * A.y, clamp(vida * forma * 0.45, 0.0, 0.6) * A.y);
}

/** Fogonazo que mira a la cámara: A.x = fuerza, A.y = giro. */
vec4 destello() {
    float r = length(uv);
    if (r > 1.0) discard;
    vec2 p = giro(A.y) * uv;
    float a = atan(p.y, p.x);
    float c0 = exp(-r * 11.0) * 2.2 + exp(-r * 3.6) * 0.5;
    float rayos = pow(abs(cos(a * 2.0)), 60.0) * exp(-r * 3.0) + pow(ruido(vec2(a * 9.0, Tiempo * 0.7)), 4.0) * exp(-r * 3.4) * 1.5;
    float linea = exp(-abs(uv.y) * 70.0) * exp(-abs(uv.x) * 2.6);
    vec3 c = BLANCO * c0 + mix(ORO, tinte.rgb, 0.5) * (rayos * 1.5 + exp(-r * 2.4) * 0.28) + BLANCO * linea * 1.2;
    c += ORO * exp(-abs(r - 0.52) * 50.0) * 0.18;
    float f = A.x * smoothstep(1.0, 0.6, r);
    return vec4(c * f, clamp(c0 * 0.5, 0.0, 0.8) * min(1.0, f));
}

/** Columna de luz con hilos que se trenzan: uv.x = -1..1, uv.y = 0..1. A.x = alto / medio ancho, A.y = fuerza, A.z = grueso del centro. */
vec4 columna() {
    float x = uv.x, y = uv.y, z = y * A.x;
    float nucleo = 1.0 - smoothstep(A.z * 0.6, A.z, abs(x) + 0.05 * (nubes(vec2(z * 1.5 - Tiempo * 9.0, 1.0)) - 0.5));
    vec3 c = BLANCO * nucleo * 2.0 + ORO * exp(-abs(x) * 3.4 / max(A.z * 2.2, 0.15)) * 0.9;
    for (int i = 0; i < 6; i++) {
        float f = float(i) / 6.0 * TAU, a = z * 0.9 + f - Tiempo * 5.0;
        float s = sin(a) * (A.z * 1.35 + 0.12 * sin(z * 0.7 + Tiempo * 3.0 + f));
        float k = exp(-abs(x - s) * 30.0) * (0.55 + 0.45 * cos(a));
        c += mix(ORO, i % 2 == 0 ? AZUL : BLANCO, 0.5) * k * 1.5;
    }
    c += BLANCO * pow(ruido(vec2(x * 22.0, z * 0.35 + Tiempo * 5.0)), 6.0) * exp(-abs(x) * 2.5) * 2.0;
    float f = A.y * smoothstep(1.0, 0.55, abs(x)) * smoothstep(1.0, 0.75, y);
    return vec4(c * f, clamp(nucleo * 0.9 + 0.2 * exp(-abs(x) * 4.0), 0.0, 1.0) * f);
}

/** Una manecilla suspendida en el aire, de punta hacia abajo: uv.x = -1..1, uv.y = 0 (punta) .. 1. A.x = alto / medio ancho. */
vec4 lanza() {
    float y = uv.y, x = uv.x;
    float w = y < 0.34 ? y / 0.34 * 0.34 : mix(0.34, 0.12, smoothstep(0.34, 0.42, y));
    w *= step(y, 0.97);
    float d = (abs(x) - w);
    vec2 o = vec2(x, (y - 0.60) * A.x);
    d = min(d, abs(length(o) - 0.55) - 0.13);
    d = max(d, 0.40 - length(o));
    d = min(d, max(abs(o.x) - 0.1, abs(o.y) - 0.1));
    float dentro = 1.0 - smoothstep(0.0, fwidth(d) * 1.5 + 0.01, d);
    float brillo = 0.5 + 0.5 * sin(y * 9.0 - Tiempo * 4.0 + A.w * 6.0);
    vec3 c = mix(ORO, BLANCO, 0.25 + 0.6 * brillo) * dentro * 1.3 + ORO * exp(-max(d, 0.0) * 6.0) * 0.55;
    c += vec3(1.0, 0.3, 0.1) * A.z * (dentro + exp(-max(d, 0.0) * 4.0)) * 0.9;
    float f = A.y * smoothstep(1.0, 0.8, abs(x));
    return vec4(c * f, dentro * 0.85 * f);
}

/** Grieta encendida en el piso: uv.x = 0..1 a lo largo, uv.y = -1..1; A.x = hasta dónde llegó, A.y = fuerza, A.z = largo / medio ancho. */
vec4 grieta() {
    float x = uv.x * A.z;
    float q = (ruido(vec2(x * 1.7, B.x)) - 0.5) * 0.8 + (ruido(vec2(x * 5.0, B.x + 4.0)) - 0.5) * 0.35;
    float d = abs(uv.y - q * 0.7);
    float w = 0.13 * (1.0 - uv.x * 0.7) * (0.6 + 0.8 * ruido(vec2(x * 3.0, B.x + 9.0)));
    float rama = abs(uv.y - q * 0.7 - (fract(x * 0.35 + B.x) - 0.1) * (ruido(vec2(floor(x * 0.35 + B.x), 2.0)) > 0.5 ? 1.0 : -1.0) * 0.9);
    float va = step(uv.x, A.x);
    float dd = min(d - w, rama + 0.02 - w * 0.25);
    vec3 c = BLANCO * (1.0 - smoothstep(-0.02, 0.04, dd)) * 1.5 + ORO * exp(-max(dd, 0.0) * 9.0) * 0.9 + vec3(1.0, 0.3, 0.05) * exp(-max(dd, 0.0) * 3.5) * 0.45;
    c += BLANCO * exp(-abs(uv.x - A.x) * A.z * 1.2) * exp(-d * 4.0) * step(A.x, 0.99) * 1.6;
    float f = A.y * va * smoothstep(1.0, 0.6, abs(uv.y));
    return vec4(c * f, clamp((1.0 - smoothstep(0.0, 0.2, dd)) * 0.7, 0.0, 1.0) * f);
}

/** Chispa suave. */
vec4 mota() {
    float r = length(uv);
    if (r > 1.0) discard;
    float k = exp(-r * 6.0) * 1.7 + exp(-r * 2.6) * 0.28 + exp(-abs(uv.x) * 16.0) * exp(-abs(uv.y) * 4.0) * 0.5;
    k *= smoothstep(1.0, 0.7, r) * tinte.a;
    return vec4(mix(tinte.rgb, BLANCO, clamp(k - 0.6, 0.0, 1.0)) * k, clamp(k * 0.25, 0.0, 0.5));
}

/** El carril por donde va a pasar algo enorme: uv.x = 0..1 a lo largo, uv.y = -1..1; A.x = largo / medio ancho, A.y = fuerza, A.z = 0..1 qué tan cerca está. */
vec4 carril() {
    float x = uv.x * A.x, y = uv.y;
    vec3 col = mix(ORO, vec3(1.0, 0.26, 0.10), A.z);
    float bor = trazo(abs(y) - 0.90, 0.035) + 0.5 * trazo(abs(y) - 0.78, 0.012) + halo(abs(y) - 0.90, 0.12) * 0.45;
    float fl = abs(fract((x - abs(y) * 0.9) * 0.28 - Tiempo * (0.8 + 2.2 * A.z)) - 0.5);
    float flecha = (1.0 - smoothstep(0.05, 0.10, fl)) * smoothstep(0.74, 0.60, abs(y));
    vec3 c = col * bor * 1.2 + mix(col, BLANCO, 0.35) * flecha * (0.45 + 0.9 * A.z);
    c += col * (0.10 + 0.22 * A.z) * smoothstep(0.9, 0.0, abs(y));
    float f = A.y * smoothstep(0.0, 0.04, uv.x) * smoothstep(1.0, 0.96, uv.x);
    return vec4(c * f, (0.20 + 0.25 * bor) * f);
}

/** La sombra de la Gran Campana: A.x = 0..1 lo que falta, A.y = fuerza, A.z = 1 ya cayó. */
vec4 diana() {
    float r = length(uv), ang = atan(uv.x, uv.y), v = fract(ang / TAU + 1.0);
    if (r > 1.0) discard;
    vec3 col = mix(ORO, vec3(1.0, 0.24, 0.08), A.x * (1.0 - A.z));
    float m = (fract(v * 24.0 + Tiempo * 0.15) - 0.5) / 24.0 * TAU * r;
    vec3 c = col * (trazo(r - 0.94, 0.012) + trazo(r - 0.84, 0.006) + halo(r - 0.94, 0.05) * 0.7);
    c += col * trazo(m, 0.012) * step(0.85, r) * step(r, 0.93);
    float cae = mix(1.0, 0.0, A.x * A.x);
    c += BLANCO * trazo(r - cae * 0.84, 0.012) * (1.0 - A.z) * 1.4 + col * halo(r - cae * 0.84, 0.06) * (1.0 - A.z);
    float s = floor(v * 12.0 + 0.5);
    float al = ang - s / 12.0 * TAU;
    vec2 q = vec2(sin(al) * r, cos(al) * r - 0.70) / vec2(0.055, 0.075);
    c += col * trazo(romano(q, int(mod(s, 12.0))), 0.13) * 0.9;
    for (int i = 0; i < 3; i++) {
        float a = mod(ang + Tiempo * 0.25 + float(i) * 0.35, TAU / 3.0) - TAU / 6.0;
        c += mix(col, AZUL, 0.3) * trazo(r * cos(a) - 0.29, 0.005) * step(r, 0.6) * 0.8;
    }
    float oscuro = smoothstep(0.98, 0.3, r) * (0.30 + 0.45 * A.x) * (1.0 - 0.7 * A.z);
    return vec4(c * A.y, clamp(oscuro, 0.0, 0.8) * A.y);
}

/** Una hora del piso: uv.x = -1..1 a lo ancho, uv.y = 0..1 del centro a la orilla; A.x = aviso 0..1, A.y = estallido, A.z = fuerza del aviso. */
vec4 sector() {
    float y = uv.y, x = uv.x, w = y * 4.66;                    // medio ancho del pedazo, en unidades parecidas a su largo
    float orilla = min((1.0 - abs(x)) * w * 0.5, 0.985 * 4.66 - w) ;
    vec3 col = mix(ORO, vec3(1.0, 0.22, 0.06), A.x);
    float llena = step(y, A.x);
    vec3 c = col * (exp(-max(orilla, 0.0) * 9.0) * 0.9 + trazo(orilla - 0.10, 0.035) * 1.3) * A.z;
    c += col * llena * (0.20 + 0.16 * sin(y * 60.0 - Tiempo * 12.0)) * A.z + BLANCO * exp(-abs(y - A.x) * 60.0) * 1.2 * A.z;
    float n = nubes(vec2(x * 3.0 + y * 7.0, y * 9.0 - Tiempo * 3.0));
    c += (BLANCO * 0.55 + ORO * 0.85) * A.y * smoothstep(0.0, 0.4, n + A.y * 0.7 - 0.35) * smoothstep(0.0, 0.25, orilla);
    float gr = abs(ruido(vec2(x * 4.0, y * 16.0)) - 0.5);
    c += vec3(1.0, 0.42, 0.08) * exp(-gr * 26.0) * min(1.0, A.y * 2.2) * 1.3;
    float f = smoothstep(0.03, 0.10, y);
    return vec4(c * f, clamp((0.24 * A.z + 0.25 * llena * A.z + A.y * 0.6) * f, 0.0, 0.85));
}

/** El cielo responde a la campana: ondas que se abren en la bóveda. A.x = 0..1 su vida, A.y = fuerza, A.z = semilla, A.w = 0 campanada, 1 despierta, 2 muere. */
vec4 ola() {
    float r = length(uv), ang = atan(uv.y, uv.x);
    if (r > 1.0) discard;
    vec3 c = vec3(0);
    float frente = pow(A.x, 0.72) * 1.35;
    for (int i = 0; i < 6; i++) {
        float ri = frente - float(i) * (0.070 + 0.02 * A.x);
        if (ri <= 0.0) continue;
        float d = r - ri + (nubes(vec2(ang * 3.0 + float(i), ri * 4.0 + A.z)) - 0.5) * 0.045;
        vec3 k = mix(mix(BLANCO, ORO, min(1.0, float(i) * 0.5)), AZUL, smoothstep(1.0, 5.0, float(i)) * (A.w > 1.5 ? 0.2 : 0.9));
        c += k * (exp(-abs(d) * 120.0) * 1.5 + exp(-abs(d) * 26.0) * 0.40) * (1.0 - float(i) * 0.13);
    }
    // detrás del frente queda un velo que ondula, como aurora
    float atras = smoothstep(0.0, 0.5, frente - r) * step(r, frente);
    float velo = pow(nubes(vec2(ang * 6.0 + sin(r * 9.0 - Tiempo) * 0.6, r * 5.0 - Tiempo * 0.5 + A.z)), 2.6);
    c += mix(AZUL, ORO, A.w > 0.5 ? 0.75 : nubes(uv * 3.0 + A.z)) * velo * atras * 0.85;
    float rayos = pow(ruido(vec2(ang * 38.0, A.z)), 5.0);
    c += mix(ORO, BLANCO, 0.5) * rayos * exp(-abs(r - frente * 0.8) * 5.0) * 0.9;
    vec2 g = floor(uv * 90.0);
    float es = step(0.985, azar(g + A.z)) * exp(-length(fract(uv * 90.0) - 0.5) * 9.0);
    c += BLANCO * es * 2.4 * smoothstep(0.12, 0.0, abs(r - frente + 0.06));
    float f = A.y * (1.0 - A.x) * (1.0 - A.x * 0.4) * smoothstep(1.0, 0.72, r) * smoothstep(0.0, 0.06, A.x);
    return vec4(c * f, 0.0);
}

/** Cráter encendido: grietas que salen de un golpe. A.x = hasta dónde llegó, A.y = fuerza, A.z = semilla. */
vec4 crater() {
    float r = length(uv), ang = atan(uv.y, uv.x);
    if (r > 1.0) discard;
    float e = 9.0;
    for (int i = 0; i < 9; i++) {
        float a0 = (float(i) + azar(vec2(float(i), A.z)) * 0.7) / 9.0 * TAU, l = 0.55 + 0.45 * azar(vec2(A.z, float(i) + 3.0));
        float da = mod(ang - a0 + PI, TAU) - PI + (ruido(vec2(r * 9.0, float(i) + A.z)) - 0.5) * 0.55;
        float w = 0.030 * (1.0 - r / l) + 0.004;
        if (r < l) e = min(e, abs(da) * r - w);
    }
    e = min(e, abs(r - 0.20 - 0.05 * ruido(vec2(ang * 3.0, A.z))) - 0.008);
    float va = smoothstep(A.x + 0.05, A.x, r);
    vec3 c = BLANCO * (1.0 - smoothstep(-0.004, 0.010, e)) * 1.5 + ORO * exp(-max(e, 0.0) * 46.0) + vec3(1.0, 0.3, 0.05) * exp(-max(e, 0.0) * 14.0) * 0.5;
    c += ORO * exp(-r * 5.0) * 0.7;
    float f = A.y * va * smoothstep(1.0, 0.8, r);
    return vec4(c * f, clamp((1.0 - smoothstep(0.0, 0.03, e)) * 0.7 + 0.30 * exp(-r * 4.0), 0.0, 1.0) * f);
}

/** El hilo que une una campana de cristal con él. uv.x = 0..1 de la campana a él, uv.y = -1..1. A.x = largo, A.y = fuerza. */
vec4 hilo() {
    float x = uv.x * A.x, y = uv.y + (ruido(vec2(x * 1.4 - Tiempo * 5.0, 2.0)) - 0.5) * 0.9 * sin(uv.x * PI);
    float a = exp(-abs(y) * 16.0), b = exp(-abs(y) * 3.6);
    float pulso = pow(0.5 + 0.5 * sin(x * 1.1 - Tiempo * 11.0), 6.0);
    vec3 c = mix(vec3(0.65, 0.88, 1.0), ORO, smoothstep(0.3, 1.0, uv.x));
    c = c * (b * (0.45 + 1.1 * pulso) + a * 0.8) + BLANCO * a * (0.7 + pulso);
    return vec4(c * A.y, 0.12 * b * A.y);
}

/** La orilla del reloj. uv en bloques; A.x = fuerza, A.y = dónde está el jugador a lo largo, A.z = a qué altura. */
vec4 barrera() {
    float d = length(vec2(uv.x - A.y, (uv.y - A.z) * 1.15)), f = A.x * exp(-d * d * 0.045);
    vec2 q = uv * 0.62;
    vec2 h = vec2(1.0, 1.7320508), a = mod(q, h) - h * 0.5, b = mod(q - h * 0.5, h) - h * 0.5, g = dot(a, a) < dot(b, b) ? a : b;
    float bo = 0.5 - max(abs(g.x), dot(abs(g), normalize(h)));             // panal
    vec2 id = q - g;
    float pr = 0.5 + 0.5 * sin(azar(id) * 40.0 + Tiempo * 2.4);
    vec3 c = ORO * (exp(-bo * 26.0) * 1.1 + 0.10 + 0.28 * pr * pr);
    float an = atan(g.x, g.y), m = smoothstep(0.03, 0.01, abs(length(g) - 0.26)) + smoothstep(0.03, 0.01, abs(dot(g, vec2(cos(Tiempo + pr * 6.0), -sin(Tiempo + pr * 6.0))))) * step(length(g), 0.22);
    c += BLANCO * m * 0.30 * pr;
    c += ORO * exp(-abs(d - fract(Tiempo * 0.7) * 7.0) * 2.4) * 0.5 + BLANCO * exp(-uv.y * 5.0) * 0.8;
    f *= smoothstep(7.0, 4.5, uv.y);
    return vec4(c * f, 0.16 * f);
}

void main() {
    int m = int(Modo + 0.5);
    vec4 c = m == 0 ? caratula() : m == 1 ? onda() : m == 2 ? manecilla() : m == 3 ? cortina() : m == 4 ? marca() : m == 5 ? tajo()
           : m == 6 ? destello() : m == 7 ? columna() : m == 8 ? lanza() : m == 9 ? grieta() : m == 10 ? mota() : m == 11 ? carril() : m == 12 ? diana()
           : m == 13 ? sector() : m == 14 ? ola() : m == 15 ? crater() : m == 16 ? hilo() : barrera();
    if (m != 6 && m != 10) c *= vec4(tinte.rgb, 1.0) * tinte.a;
    fragColor = c * ColorModulator;
}
