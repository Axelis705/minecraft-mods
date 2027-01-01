#version 150

// La pantalla verde: todo lo que queda fuera de la arena se cambia por otra época. Lo de adentro se queda, pero con la luz de ese lugar.
uniform sampler2D Escena;
uniform sampler2D Profundo;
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
        c = dp >= 1.0 ? luz(Epoca.x, c, n, w, t) : mix(luz(Epoca.y, c, n, w, t), luz(Epoca.x, c, n, w, t), dp);
    }
    fragColor = vec4(c, 1.0);
}
