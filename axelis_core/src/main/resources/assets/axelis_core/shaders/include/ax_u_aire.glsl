// (Ultra) El aire: rayos de sol entre los árboles, neblina de la mañana, humo y ceniza en el Nether, bruma en el vacío del End y la luz que
// baja por el agua. Se camina desde el ojo hasta cada punto. rgb: la luz que se suma; a: cuánto se sigue viendo de lo de atrás.
// Necesita antes ax_cielo.glsl, sombraEn, SolBrillo y EnAgua.

float ondaDeLuz(vec2 p, float t) {
    vec2 q = p + 0.55 * vec2(sin(p.y * 1.3 + t * 0.9), sin(p.x * 1.1 - t * 0.75));
    float a = 1.0 - abs(sin(q.x * 1.55 + 0.8 * sin(q.y * 1.25 + t * 0.6)));
    float b = 1.0 - abs(sin((q.y * 0.86 - q.x * 0.5) * 1.75 + 0.8 * sin(q.x * 1.4 - t * 0.7)));
    return pow(a, 5.0) + pow(b, 5.0);
}

vec4 aireUltra(vec3 v, bool cielo, float ruido, vec3 niebla) {
    float lejos = length(v);
    vec3 mira = v / max(lejos, 0.001);
    bool agua = EnAgua > 0.5, nether = Dim > 0.5 && Dim < 1.5, end = Dim > 1.5 && Dim < 2.5;
    float hasta = min(lejos, agua ? 48.0 : nether ? 90.0 : 130.0);
    float dia = diaDe(SolReal.y), nar = naranjaDe(SolReal.y);
    float mu = max(dot(mira, SolDir), 0.0);
    // se nota mirando hacia el sol; de espaldas casi nada (si no, todo se ve lavado)
    float fase = 0.035 + 0.62 * pow(mu, 3.0) + 0.55 * pow(mu, 14.0);
    vec3 delAire = aireDe(normalize(vec3(mira.x, nether ? mira.y : max(mira.y, 0.02), mira.z)), niebla);
    vec3 suma = vec3(0.0);
    float pasa = 1.0, rayo = 0.0, antes = 0.0;
    int N = int(32.0 * Pasos + 0.5);
    for (int i = 0; i < N; i++) {
        // más pasos cerca que lejos
        float k = (float(i) + ruido) / float(N), d = hasta * k * k;
        float largo = hasta * (float(i) + 1.0) * (float(i) + 1.0) / float(N * N) - antes;
        antes += largo;
        vec3 p = mira * d, w = p + Mundo;
        float s = nether || SombraFuerza <= 0.0 ? 0.0 : sombraEn(p), denso;
        vec3 c;
        if (agua) {
            denso = 0.030;
            vec2 q = w.xz - SolDir.xz / max(SolDir.y, 0.2) * w.y;
            c = vec3(0.012, 0.085, 0.115) * (0.25 + 0.75 * Ojo) * (0.4 + dia) + vec3(0.10, 0.42, 0.46) * SolColor * s * SombraFuerza * ondaDeLuz(q * 0.55, Tiempo) * (0.22 + fase);
        } else if (nether) {
            // humo que sube despacio, encendido por la lava
            float h = ruido3(w * 0.055 + vec3(Tiempo * 0.10, -Tiempo * 0.22, Tiempo * 0.05)) * 0.65 + ruido3(w * 0.14 + vec3(0.0, -Tiempo * 0.40, 0.0)) * 0.35;
            denso = 0.0012 + 0.024 * smoothstep(0.46, 0.80, h) * smoothstep(4.0, 22.0, d);
            c = delAire * 1.25 + vec3(0.80, 0.24, 0.04) * exp(-max(w.y - 31.0, 0.0) / 9.0) * 0.40;
        } else if (end) {
            // el vacío tiene bruma, y sube en jirones hasta la orilla de las islas
            float h = ruido3(w * 0.030 + vec3(Tiempo * 0.06, 0.0, Tiempo * 0.04)) * 0.7 + ruido3(w * 0.085 - Tiempo * 0.05) * 0.3;
            denso = 0.0012 + 0.030 * exp(-max(w.y - 40.0, 0.0) / 11.0) * smoothstep(0.35, 0.80, h);
            c = vec3(0.26, 0.12, 0.42) + SolColor * s * (0.12 + fase);
        } else {
            float bajo = exp(-max(w.y - 63.0, 0.0) / 9.0);
            float h = ruido3(w * 0.045 + vec3(Tiempo * 0.12, 0.0, Tiempo * 0.05));
            denso = (0.0006 + (0.013 * nar + 0.006 * (1.0 - dia)) * bajo * smoothstep(0.25, 0.85, h) * step(-20.0, w.y) + 0.0016 * Lluvia) * Ojo;
            c = delAire * 0.92 + SolColor * s * SombraFuerza * fase * 0.9;
        }
        float tapa = 1.0 - exp(-denso * largo);
        suma += c * tapa * pasa;
        pasa *= 1.0 - tapa;
        rayo += s * largo;
    }
    if (!agua && !nether) {
        // contra el cielo abierto cuenta menos: ahí no hay sombras con qué comparar
        suma += SolBrillo * (1.0 - exp(-rayo * 0.024)) * fase * (cielo ? 0.25 : 0.85) * SombraFuerza;
    }
    return vec4(min(suma, vec3(1.0)), pasa);
}
