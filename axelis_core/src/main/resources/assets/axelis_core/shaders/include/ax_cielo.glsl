// (Ultra) El cielo de los shaders propios: aire, sol, luna, estrellas, nubes con volumen y el cielo del End. Es el mismo en todas las
// versiones del juego: quien lo use tiene que tener antes Ruido, SolReal, Mundo, Tiempo, Lluvia, TinteCielo, Dim y Nubes.
//   Dim: 0 mundo normal, 1 Nether, 2 End, 3 otro (ese se queda con su cielo).
//   Mundo: dónde está la cámara de verdad (x, y, z).

/* Ruido con volumen: la textura trae dos rebanadas seguidas, así basta con leerla una vez. */
float ruido3(vec3 x) {
    vec3 i = floor(x), f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    vec2 u = i.xz + vec2(37.0, 239.0) * i.y + f.xz;
    vec2 r = textureLod(Ruido, (u + 0.5) / 256.0, 0.0).yx;
    return mix(r.x, r.y, f.y);
}

float ruido2(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return textureLod(Ruido, (i + f + 0.5) / 256.0, 0.0).y;
}

/* Lo mismo, pero sin que lo suavice la tarjeta: ella solo distingue 256 lugares entre punto y punto, y lo que se mueve muy despacio
   (la forma de las nubes, su sombra) avanzaba a brincos, uno por segundo. */
float ruidoLento(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    ivec2 a = ivec2(mod(i, 256.0)), b = (a + 1) & 255;
    float x0 = mix(texelFetch(Ruido, a, 0).y, texelFetch(Ruido, ivec2(b.x, a.y), 0).y, f.x);
    float x1 = mix(texelFetch(Ruido, ivec2(a.x, b.y), 0).y, texelFetch(Ruido, b, 0).y, f.x);
    return mix(x0, x1, f.y);
}

float capas2(vec2 p) {
    return ruido2(p) * 0.5 + ruido2(p * 2.03 + 17.0) * 0.25 + ruido2(p * 4.1 + 5.0) * 0.125 + ruido2(p * 8.3 + 11.0) * 0.0625;
}

float capas3(vec3 p) {
    return ruido3(p) * 0.5 + ruido3(p * 2.03 + 17.0) * 0.27 + ruido3(p * 4.1 + 5.0) * 0.14 + ruido3(p * 8.3 + 11.0) * 0.07;
}

float azar1(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

// ---------------------------------------------------------------- el aire del mundo normal

/* Cuánto es de día, y cuánto es la hora naranja. */
float diaDe(float y) {
    return smoothstep(-0.12, 0.24, y);
}

float naranjaDe(float y) {
    return exp(-pow((y - 0.03) / 0.17, 2.0));
}

/* El color del aire hacia un lado, sin sol ni nubes: de este color se pone también lo que está lejos. */
vec3 aireNormal(vec3 d) {
    float dia = diaDe(SolReal.y), nar = naranjaDe(SolReal.y) * (1.0 - Lluvia);
    float h = max(d.y, 0.0);
    float haciaSol = dot(normalize(d.xz + vec2(0.0001)), normalize(SolReal.xz + vec2(0.0001))) * 0.5 + 0.5;
    vec3 alto = mix(vec3(0.012, 0.022, 0.062), vec3(0.115, 0.315, 0.76) * TinteCielo, dia);
    vec3 bajo = mix(vec3(0.045, 0.075, 0.155), vec3(0.60, 0.785, 0.94), dia);
    // al salir y al ponerse: naranja del lado del sol, rosa y morado del otro
    alto = mix(alto, vec3(0.13, 0.17, 0.42), nar * 0.75);
    bajo = mix(bajo, mix(vec3(0.55, 0.36, 0.56), vec3(1.0, 0.43, 0.09), smoothstep(0.15, 0.95, haciaSol)), nar * 0.96);
    vec3 medio = mix(mix(alto, bajo, 0.42), mix(vec3(0.38, 0.30, 0.60), vec3(0.96, 0.44, 0.30), smoothstep(0.2, 1.0, haciaSol)), nar * 0.78);
    vec3 c = mix(bajo, medio, smoothstep(0.0, 0.22, h));
    c = mix(c, alto, smoothstep(0.10, 0.85, h));
    // debajo del horizonte, el mismo aire un poco más oscuro
    c *= 1.0 - 0.18 * smoothstep(0.0, -0.4, d.y);
    vec3 gris = mix(vec3(0.030, 0.036, 0.050), mix(vec3(0.42, 0.47, 0.53), vec3(0.25, 0.29, 0.35), smoothstep(0.0, 0.6, h)), dia);
    return mix(c, gris, Lluvia * 0.92);
}

// ---------------------------------------------------------------- las nubes

const float NUBE_ABAJO = 215.0;
const float NUBE_ALTO = 120.0;

float cubierto() {
    return mix(0.50, 0.86, Lluvia);
}

/* Cuánta nube hay en un punto del mundo: 0 nada. */
float nubeEn(vec3 p, bool fino) {
    float h = (p.y - NUBE_ABAJO) / NUBE_ALTO;
    if (h <= 0.0 || h >= 1.0) {
        return 0.0;
    }
    vec3 q = p + vec3(Tiempo * 2.2, 0.0, Tiempo * 0.7);
    float donde = ruidoLento(q.xz * 0.0021) * 0.62 + ruidoLento(q.xz * 0.0063 + 40.0) * 0.38;
    // planas por abajo, redondas por arriba
    float forma = smoothstep(0.0, 0.10, h) * (1.0 - smoothstep(0.25, 1.0, h + (0.5 - donde) * 0.7));
    float base = smoothstep(1.0 - cubierto(), 1.0 - cubierto() + 0.42, donde) * forma;
    if (base <= 0.02) {
        return 0.0;
    }
    float r = ruido3(q * 0.021) * 0.55 + ruido3(q * 0.052 + vec3(0.0, Tiempo * 0.03, 0.0)) * 0.28;
    if (fino) {
        r += ruido3(q * 0.125) * 0.12 + ruido3(q * 0.29) * 0.06;
    } else {
        r += 0.09;
    }
    return clamp((base - r * 0.92 + 0.10) * 2.6, 0.0, 1.0);
}

/* La sombra que dejan las nubes en el piso (1 = no hay). */
float sombraDeNube(vec3 mundo) {
    if (Nubes < 0.5 || SolDir.y < 0.05) {
        return 1.0;
    }
    vec2 q = mundo.xz + SolDir.xz / SolDir.y * (NUBE_ABAJO + 25.0 - mundo.y) + vec2(Tiempo * 2.2, Tiempo * 0.7);
    float donde = ruidoLento(q * 0.0021) * 0.62 + ruidoLento(q * 0.0063 + 40.0) * 0.38;
    float base = smoothstep(1.0 - cubierto() + 0.14, 1.0 - cubierto() + 0.48, donde + (ruido2(q * 0.03) - 0.5) * 0.12);
    return 1.0 - 0.62 * base * smoothstep(0.05, 0.2, SolDir.y);
}

/* Camina por dentro de las nubes hacia un lado. rgb: su luz; a: cuánto cielo se sigue viendo detrás. */
vec4 nubes(vec3 d, float salto, int pasos, bool fino) {
    if (Nubes < 0.5) {
        return vec4(0.0, 0.0, 0.0, 1.0);
    }
    // justo hacia el horizonte la mirada casi no sube ni baja: se cuida la división, pero ahí también hay nubes (y más si se está dentro)
    float y0 = Mundo.y, dy = abs(d.y) < 0.0004 ? (d.y < 0.0 ? -0.0004 : 0.0004) : d.y;
    float a = (NUBE_ABAJO - y0) / dy, b = (NUBE_ABAJO + NUBE_ALTO - y0) / dy;
    float desde = max(min(a, b), 0.0), hasta = max(a, b);
    if (hasta <= 0.0 || desde > 3600.0) {
        return vec4(0.0, 0.0, 0.0, 1.0);
    }
    // de lado se atraviesa mucha más nube: se llega más lejos, con pasos que crecen
    float largo = min(hasta - desde, 1700.0), crece = smoothstep(420.0, 1300.0, largo);
    float dia = diaDe(SolReal.y), nar = naranjaDe(SolReal.y);
    vec3 luz = SolReal.y > -0.04 ? SolReal : -SolReal;
    float mu = dot(d, luz);
    // de frente al sol la orilla se enciende
    float fase = 0.55 + 0.50 * pow(max(mu, 0.0), 6.0) + 1.1 * pow(max(mu, 0.0), 40.0);
    vec3 sol = mix(vec3(0.16, 0.21, 0.36), mix(vec3(1.30, 1.22, 1.10), vec3(1.75, 0.66, 0.24), nar), dia) * (1.0 - 0.72 * Lluvia);
    vec3 cielo = mix(mix(vec3(0.035, 0.05, 0.10), vec3(0.50, 0.62, 0.80), dia), vec3(0.42, 0.32, 0.46), nar * 0.75) * (1.0 - 0.45 * Lluvia);
    vec3 suma = vec3(0.0);
    float pasa = 1.0, lejos = 0.0, peso = 0.0;
    // donde no hay nada se camina a zancadas; al tocar una nube se regresa un paso y se sigue despacio (así no salen puntitos)
    float corto = max(6.0, largo / float(pasos) * 0.52), zancada = 0.0, t = desde + corto * (fino ? 1.7 : 1.0) * salto;
    bool dentro = false;
    int vacios = 0, tope = fino ? pasos * 2 : pasos;
    for (int i = 0; i < tope; i++) {
        float paso;
        if (fino) {
            t += zancada;
            if (t > desde + largo) {
                break;
            }
            paso = corto * (1.0 + t * 0.0011);
        } else {
            float k0 = (float(i) + salto) / float(pasos);
            t = desde + largo * mix(k0, k0 * k0, crece);
            paso = largo / float(pasos) * mix(1.0, 2.0 * k0, crece);
        }
        vec3 p = Mundo + d * t;
        float n = nubeEn(p, fino);
        if (fino) {
            if (n > 0.01) {
                vacios = 0;
                if (!dentro) {
                    dentro = true;
                    t = max(desde, t - zancada + paso * salto);
                    zancada = 0.0;
                    continue;
                }
            } else if (dentro && ++vacios > 2) {
                dentro = false;
            }
            zancada = dentro ? paso : paso * 1.7;
        }
        if (n > 0.01) {
            // cuánta nube hay entre este punto y el sol
            float tapa = 0.0, l = 9.0;
            for (int k = 0; k < (fino ? 5 : 2); k++) {
                tapa += nubeEn(p + luz * l, false) * l;
                l *= 1.9;
            }
            float h = clamp((p.y - NUBE_ABAJO) / NUBE_ALTO, 0.0, 1.0);
            float directa = (exp(-tapa * 0.055) * 0.8 + exp(-tapa * 0.013) * 0.32) * (1.0 - 0.45 * exp(-n * 5.0));
            vec3 c = sol * directa * fase + cielo * (0.50 + 0.55 * h);
            float queda = exp(-n * paso * 0.075);
            suma += c * pasa * (1.0 - queda);
            lejos += t * pasa * (1.0 - queda);
            peso += pasa * (1.0 - queda);
            pasa *= queda;
            if (pasa < 0.02) {
                break;
            }
        }
    }
    // las lejanas se van perdiendo en el aire
    float d1 = peso > 0.0 ? lejos / peso : 0.0;
    float borra = 1.0 - exp(-max(d1 - 350.0, 0.0) * 0.00085);
    suma = mix(suma, aireNormal(d) * (1.0 - pasa), borra);
    float orilla = 1.0 - smoothstep(1700.0, 3500.0, desde);
    return vec4(suma * orilla, mix(1.0, pasa, orilla));
}

// ---------------------------------------------------------------- lo que hay en el cielo

/* Las estrellas: puntitos que titilan. */
vec3 estrellas(vec3 d, float cuantas, float fino) {
    vec3 p = d * fino;
    vec3 i = floor(p), f = fract(p) - 0.5;
    float a = azar1(i);
    if (a < 1.0 - cuantas) {
        return vec3(0.0);
    }
    vec3 lugar = (vec3(azar1(i + 7.0), azar1(i + 13.0), azar1(i + 29.0)) - 0.5) * 0.6;
    float r = length(f - lugar), brillo = azar1(i + 3.0);
    float luz = smoothstep(0.16 + 0.10 * brillo, 0.0, r) * (0.35 + 0.95 * brillo * brillo);
    luz *= 0.75 + 0.25 * sin(Tiempo * (1.5 + 3.0 * brillo) + a * 900.0);
    return mix(vec3(0.65, 0.78, 1.0), vec3(1.0, 0.86, 0.66), azar1(i + 41.0)) * luz;
}

/* El sol redondo con su corona, la luna con sus cráteres, las estrellas y la vía láctea. */
vec3 astros(vec3 d, float fase) {
    float dia = diaDe(SolReal.y), nar = naranjaDe(SolReal.y);
    vec3 c = vec3(0.0);
    float mu = dot(d, SolReal);
    float arriba = smoothstep(-0.03, 0.01, d.y);
    vec3 tono = mix(vec3(1.0, 0.95, 0.84), vec3(1.0, 0.60, 0.26), nar);
    c += tono * (smoothstep(0.99805, 0.99845, mu) * 2.6 + pow(max(mu, 0.0), 700.0) * 0.8 + pow(max(mu, 0.0), 60.0) * 0.16 + pow(max(mu, 0.0), 7.0) * 0.10 * (0.6 + nar))
            * arriba * smoothstep(-0.12, -0.02, SolReal.y);
    float noche = 1.0 - dia;
    if (noche > 0.01) {
        // el cielo gira con la hora
        vec3 g = vec3(d.x * SolReal.y - d.y * SolReal.x, d.x * SolReal.x + d.y * SolReal.y, d.z);
        float via = exp(-pow(dot(g, normalize(vec3(0.35, 0.25, 0.9))) * 3.4, 2.0));
        float polvo = capas3(g * 5.0) * 1.15;
        vec3 cielo = estrellas(g, 0.055 + 0.05 * via, 95.0) + estrellas(g, 0.06 + 0.16 * via, 190.0) * 0.6;
        cielo += via * (mix(vec3(0.10, 0.12, 0.26), vec3(0.34, 0.22, 0.34), smoothstep(0.35, 0.75, polvo)) * smoothstep(0.22, 0.85, polvo)) * 0.55;
        c += cielo * noche * smoothstep(-0.02, 0.25, d.y);
        // la luna
        vec3 l = -SolReal;
        float ml = dot(d, l);
        if (ml > 0.0) {
            vec3 u = normalize(cross(l, vec3(0.0, 0.0, 1.0))), v = cross(u, l);
            vec2 q = vec2(dot(d, u), dot(d, v)) / 0.052;
            float r = length(q);
            if (r < 1.0) {
                vec3 n = vec3(q, sqrt(1.0 - r * r));
                float a = fase * 6.2831853;
                float luz = smoothstep(-0.12, 0.25, dot(n, vec3(sin(a), 0.0, cos(a))));
                float mancha = 0.72 + 0.42 * ruido3(n * 2.6 + 3.0) - 0.20 * smoothstep(0.55, 0.8, ruido3(n * 6.0 + 9.0));
                float orilla = smoothstep(1.0, 0.93, r);
                c = mix(c, vec3(0.90, 0.94, 1.0) * (mancha * luz * 1.25 + 0.035), orilla * arriba);
            }
            c += vec3(0.40, 0.52, 0.80) * (pow(ml, 260.0) * 0.30 + pow(ml, 26.0) * 0.10) * arriba * noche * (0.35 + 0.65 * abs(1.0 - 2.0 * fase));
        }
    }
    return c * (1.0 - Lluvia);
}

// ---------------------------------------------------------------- el End

/* El cielo del End: una nebulosa que se mueve despacio y una estrella tapada, con su anillo de luz. De ahí sale la luz de las islas. */
vec3 cieloEnd(vec3 d, bool todo) {
    float t = Tiempo * 0.006;
    vec3 w = d * 1.7 + vec3(t, 0.0, -t);
    float giro = capas3(w * 1.3 + 4.0);
    float n = capas3(w * 2.1 + giro * 1.9), m = capas3(w * 3.3 - giro * 1.4 + 20.0);
    float franja = exp(-pow((d.y * 0.86 + d.x * 0.32 - 0.16 + (giro - 0.5) * 0.5) * 2.1, 2.0));
    vec3 c = mix(vec3(0.030, 0.016, 0.058), vec3(0.072, 0.030, 0.118), smoothstep(-0.3, 0.5, d.y));
    c += franja * (vec3(0.42, 0.13, 0.62) * smoothstep(0.38, 0.80, n) + vec3(0.10, 0.30, 0.56) * smoothstep(0.42, 0.82, m) * 0.75);
    c += franja * vec3(0.95, 0.42, 0.68) * pow(smoothstep(0.45, 0.85, n * 0.55 + m * 0.5), 3.0) * 0.55;
    // polvo oscuro por delante
    c *= 1.0 - 0.62 * franja * smoothstep(0.46, 0.66, capas3(w * 4.2 + 31.0));
    float mu = dot(d, SolDir);
    if (todo) {
        c += estrellas(d, 0.075, 95.0) * 1.1 + estrellas(d, 0.12, 180.0) * 0.6;
        if (mu > 0.6) {
            vec3 u = normalize(cross(SolDir, vec3(0.0, 1.0, 0.0))), v = cross(u, SolDir);
            vec2 q = vec2(dot(d, u), dot(d, v)) / 0.092;
            q = mat2(0.94, 0.34, -0.34, 0.94) * q;
            float r = length(q);
            // el disco, visto de lado, y la luz que se dobla por encima
            vec2 e = vec2(q.x, q.y * 4.6);
            float re = length(e), ang = atan(e.y, e.x);
            float vetas = 0.20 + 1.10 * capas2(vec2(ang * 2.2 + Tiempo * 0.10 - re * 1.6, re * 3.4));
            float disco = smoothstep(1.25, 1.55, re) * smoothstep(3.5, 1.7, re) * vetas;
            float aro = exp(-pow((r - 1.22) * 7.5, 2.0)) * 0.92 + exp(-pow((r - 1.36) * 3.2, 2.0)) * 0.22;
            vec3 caliente = mix(vec3(0.70, 0.34, 1.0), vec3(1.0, 0.90, 0.98), smoothstep(2.7, 1.3, re));
            float delante = step(q.y, 0.0);
            c *= smoothstep(0.98, 1.06, r);
            c += vec3(1.0, 0.86, 1.0) * aro;
            c = mix(c, c + caliente * disco * 1.15, max(delante, smoothstep(0.98, 1.06, r)));
        }
    }
    c += vec3(0.58, 0.34, 0.92) * (pow(max(mu, 0.0), 18.0) * 0.24 + pow(max(mu, 0.0), 3.0) * 0.09);
    return c;
}

/* De qué color se pone lo lejano hacia ese lado. */
vec3 aireDe(vec3 d, vec3 niebla) {
    if (EnAgua > 0.5) {
        // bajo el agua: verde azulado, más claro hacia la superficie
        return mix(vec3(0.008, 0.075, 0.115), vec3(0.030, 0.270, 0.330), smoothstep(-0.6, 0.9, d.y)) * (0.25 + 0.75 * diaDe(SolReal.y)) * (0.35 + 0.65 * Ojo);
    }
    if (Dim > 0.5 && Dim < 1.5) {
        // el Nether: el color de cada zona, menos chillón, y abajo el resplandor del mar de lava
        float gris = dot(niebla, vec3(0.4, 0.4, 0.2));
        vec3 c = mix(vec3(gris), niebla, 0.72) * (0.85 + 0.35 * smoothstep(-0.2, 0.7, d.y));
        return mix(niebla, c + vec3(0.52, 0.15, 0.025) * exp(-max(Mundo.y - 31.0, 0.0) / 30.0) * smoothstep(0.18, -0.35, d.y), AireFuerza);
    }
    if (Dim < 0.5) {
        return mix(niebla, aireNormal(d), AireFuerza);
    }
    if (Dim > 1.5 && Dim < 2.5) {
        vec3 c = mix(vec3(0.075, 0.040, 0.130), vec3(0.17, 0.085, 0.27), exp(-abs(d.y + 0.05) * 5.0));
        return mix(niebla, c + vec3(0.40, 0.22, 0.62) * pow(max(dot(d, SolDir), 0.0), 4.0) * 0.30, AireFuerza);
    }
    return niebla;
}
