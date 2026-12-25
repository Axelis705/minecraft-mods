// Sombra de rincón (oclusión ambiental) de un modelo de cajas: para cada píxel de la textura lanza rayos y mira cuánto cielo le tapan
// las piezas de al lado. Lo usa escultor.py; se compila solo:  gcc -O3 -march=native -ffast-math -fopenmp -shared -fPIC sombra.c -o ...
#include <math.h>
#include <stdlib.h>
#include <string.h>

typedef struct { float c[3], r[9], h[3]; } Caja;

static float hal(int i, int b) { float f = 1, r = 0; while (i > 0) { f /= b; r += f * (i % b); i /= b; } return r; }

static int dentro(const Caja *b, const float *p, float mas) {
    float d[3] = {p[0] - b->c[0], p[1] - b->c[1], p[2] - b->c[2]};
    for (int k = 0; k < 3; k++) {
        float q = d[0] * b->r[k] + d[1] * b->r[3 + k] + d[2] * b->r[6 + k];
        if (fabsf(q) > b->h[k] + mas) return 0;
    }
    return 1;
}

static float choca(const Caja *b, const float *o, const float *v, float lejos) {
    float d[3] = {o[0] - b->c[0], o[1] - b->c[1], o[2] - b->c[2]}, t0 = 0, t1 = lejos;
    for (int k = 0; k < 3; k++) {
        float p = d[0] * b->r[k] + d[1] * b->r[3 + k] + d[2] * b->r[6 + k];
        float q = v[0] * b->r[k] + v[1] * b->r[3 + k] + v[2] * b->r[6 + k];
        if (fabsf(q) < 1e-6f) { if (fabsf(p) > b->h[k]) return -1; continue; }
        float a = (-b->h[k] - p) / q, c = (b->h[k] - p) / q;
        if (a > c) { float z = a; a = c; c = z; }
        if (a > t0) t0 = a;
        if (c < t1) t1 = c;
        if (t0 > t1) return -1;
    }
    return t0;
}

void sombra(int nb, const Caja *cajas, const int *hueso, int nt, const float *pos, const float *nor, const int *de, int rayos, float lejos, float *ao, unsigned char *tapado) {
    #pragma omp parallel for schedule(dynamic, 512)
    for (int i = 0; i < nt; i++) {
        const float *p = pos + i * 3, *n = nor + i * 3;
        int cerca[512], m = 0;
        for (int b = 0; b < nb && m < 512; b++) {
            const float *c = cajas[b].c, *h = cajas[b].h;
            float dx = p[0] - c[0], dy = p[1] - c[1], dz = p[2] - c[2], r = sqrtf(h[0] * h[0] + h[1] * h[1] + h[2] * h[2]) + lejos;
            if (dx * dx + dy * dy + dz * dz < r * r) cerca[m++] = b;
        }
        float o[3] = {p[0] + n[0] * 0.03f, p[1] + n[1] * 0.03f, p[2] + n[2] * 0.03f};
        tapado[i] = 0;
        for (int k = 0; k < m; k++) if (cerca[k] != de[i] && dentro(&cajas[cerca[k]], o, 0)) tapado[i] |= hueso[cerca[k]] == hueso[de[i]] ? 1 : 2;
        if (tapado[i]) { ao[i] = 0; continue; }
        float t[3] = {fabsf(n[0]) < 0.9f ? 1.f : 0.f, fabsf(n[0]) < 0.9f ? 0.f : 1.f, 0}, u[3], w[3];
        u[0] = t[1] * n[2] - t[2] * n[1]; u[1] = t[2] * n[0] - t[0] * n[2]; u[2] = t[0] * n[1] - t[1] * n[0];
        float l = 1 / sqrtf(u[0] * u[0] + u[1] * u[1] + u[2] * u[2]);
        for (int k = 0; k < 3; k++) u[k] *= l;
        w[0] = n[1] * u[2] - n[2] * u[1]; w[1] = n[2] * u[0] - n[0] * u[2]; w[2] = n[0] * u[1] - n[1] * u[0];
        float s = 0;
        for (int k = 0; k < rayos; k++) {
            float a = 6.2831853f * hal(k + 1, 2), q = hal(k + 1, 3), z = sqrtf(1 - q), r = sqrtf(q);
            float v[3];
            for (int j = 0; j < 3; j++) v[j] = u[j] * r * cosf(a) + w[j] * r * sinf(a) + n[j] * z;
            float mejor = lejos;
            for (int j = 0; j < m; j++) {
                if (cerca[j] == de[i]) continue;
                float d = choca(&cajas[cerca[j]], o, v, mejor);
                if (d >= 0 && d < mejor) mejor = d;
            }
            s += mejor / lejos;
        }
        ao[i] = s / rayos;
    }
}
