#version 150

// Lo que un golpe le deja al piso: r = qué tan hondo, g = qué tan caliente. tinte: r = qué es (0 redondo, 0.5 raya, 1 borrar), g = azar, b = fuerza.
in vec2 uv;
in vec4 tinte;
out vec4 fragColor;

const float TAU = 6.2831853;
float azar(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
float ruido(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(azar(i), azar(i + vec2(1, 0)), f.x), mix(azar(i + vec2(0, 1)), azar(i + vec2(1, 1)), f.x), f.y);
}

void main() {
    float s = floor(tinte.g * 255.0 + 0.5) * 7.31, h = 0.0, c = 0.0;
    if (tinte.r > 0.75) {
        fragColor = vec4(tinte.g, tinte.b, 0.0, 0.0);
        return;
    }
    if (tinte.r < 0.25) {
        // un cráter: la taza, rota en escalones, y grietas que salen de ella
        float r = length(uv), a = atan(uv.y, uv.x);
        vec2 v = vec2(cos(a), sin(a));
        float bo = 0.56 + 0.24 * (ruido(v * 2.3 + s) - 0.5) + 0.12 * (ruido(v * 6.1 + s) - 0.5);
        h = pow(smoothstep(bo, bo * 0.12, r), 0.8) * 0.9 + 0.10 * step(r, bo);
        c = smoothstep(bo * 1.25, bo * 0.3, r);
        float n = 8.0 + floor(fract(s * 0.37) * 5.0), k = a / TAU * n + (ruido(vec2(r * 6.0, s)) - 0.5) * 0.95 + (ruido(vec2(r * 19.0, s + 9.0)) - 0.5) * 0.25, id = mod(floor(k), n);
        float x = abs(fract(k) - 0.5) / n * TAU * r, la = 0.66 + 0.34 * azar(vec2(id, s));
        float w = 0.050 * smoothstep(la, 0.35, r);
        float g = smoothstep(w, w * 0.35, x) * step(r, la) * step(0.2, r);
        h = max(h, g * 0.62);
        c = max(c, g * 0.95);
    } else {
        // una raya: uv.x en bloques a lo largo, uv.y de -1 a 1 a lo ancho
        float u = uv.x, L = tinte.a * 64.0, pu = smoothstep(0.0, 1.6, u) * smoothstep(0.0, 2.4, L - u);
        float o = (ruido(vec2(u * 0.55, s)) - 0.5) * 0.34 + (ruido(vec2(u * 1.9, s + 3.0)) - 0.5) * 0.16;
        float w = (0.23 + 0.20 * ruido(vec2(u * 1.3, s + 7.0))) * pu, x = abs(uv.y - o);
        h = smoothstep(w, w * 0.30, x);
        c = smoothstep(w * 1.9, w * 0.3, x);
        for (int i = 0; i < 2; i++) {
            float la = i == 0 ? 1.0 : -1.0, q = u / 2.3 + float(i) * 0.5, id = floor(q), z = (uv.y - o) * la;
            float lg = 0.35 + 0.6 * azar(vec2(id, s + float(i) * 5.0)), xx = abs((fract(q) - 0.15) * 2.3 - z * (0.9 + azar(vec2(id, s))) - (ruido(vec2(z * 7.0, id + s)) - 0.5) * 0.35);
            float g = smoothstep(0.10, 0.03, xx / (1.0 + z)) * step(0.0, z) * smoothstep(lg, lg * 0.5, z) * pu;
            h = max(h, g * 0.35);
            c = max(c, g * 0.5);
        }
    }
    fragColor = vec4(h * tinte.b, c * tinte.b, 0.0, 1.0);
}
