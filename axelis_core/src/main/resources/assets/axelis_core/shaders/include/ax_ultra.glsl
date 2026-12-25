// (Ultra) Lo que tienen en común los bloques, el agua y las criaturas en la calidad ultra. Es el mismo en todas las versiones del juego.
// Necesita antes ax_cielo.glsl y, de cada versión: solVisible, tapaA, mapaDeLuz, desdePasada, esCielo, tapadoPor, PasadaMat, Escena y Fondo.

float ruidoDePunto() {
    return fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
}

/* Cuánto calor sube del mar de lava del Nether a cierta altura. */
float calorEn(float y) {
    return exp(-max(y - 31.0, 0.0) / 24.0);
}

/* La luz que le llega a un punto. n: con relieve; plana: la de la cara. */
vec3 luzUltra(vec3 rel, vec3 n, vec3 plana, vec2 luz, float blando, vec3 niebla, out float sol) {
    vec3 total, bloque, nada;
    mapaDeLuz(luz, total, bloque, nada);
    vec3 cielo = max(total - bloque, vec3(0.0)), cerca = max(bloque - nada, vec3(0.0));
    bool end = Dim > 1.5 && Dim < 2.5;
    float cara = dot(plana, SolDir) > 0.0 || blando > 0.2 ? max(dot(n, SolDir), 0.0) : 0.0;
    cara = mix(pow(cara, 0.8), 0.75, blando);
    sol = 0.0;
    if (SombraFuerza > 0.0 && cara > 0.0) {
        sol = solVisible(rel, plana, end ? 1.0 : luz.y) * SombraFuerza;
        if (Dim < 0.5) {
            sol *= sombraDeNube(rel + Mundo);
        }
        if (blando > 0.9 && (luz.y > 0.5 || end)) {
            // el sol atraviesa las hojas: lo que está poco tapado también se enciende
            sol = max(sol, exp(-tapaA * 0.55) * 0.96 * SombraFuerza);
        }
    }
    vec3 c;
    if (end) {
        // la estrella tapada alumbra las islas; lo demás lo pone la nebulosa
        c = AmbColor * (0.74 + 0.26 * n.y) + SolColor * cara * sol + nada * 0.30;
    } else if (Dim > 0.5 && Dim < 1.5) {
        // el mar de lava alumbra desde abajo; arriba queda el color del aire de cada zona
        // y una luz fría y suave de arriba le da volumen a todo lo rojo
        float calor = calorEn(rel.y + Mundo.y);
        float forma = 0.62 + 0.42 * n.y + 0.20 * abs(n.z) + 0.05 * abs(n.x);
        c = nada * (vec3(0.90, 1.0, 1.16) * forma + vec3(1.0, 0.34, 0.06) * calor * (0.55 - 0.55 * n.y) * 2.6);
    } else {
        // lo que mira hacia abajo recibe la luz que rebota del piso
        vec3 rebote = SolColor * vec3(0.95, 1.0, 0.72) * SombraFuerza * 0.17 * (0.5 - 0.5 * n.y);
        c = cielo * (AmbColor * (1.0 - 0.22 * SombraFuerza) * (0.84 + 0.18 * n.y) + rebote + SolColor * 1.36 * cara * sol) + nada;
        // debajo de los árboles rebota luz por todos lados: la sombra es oscura, pero no negra
        c += AmbColor * vec3(0.92, 1.0, 0.94) * 0.105 * smoothstep(0.12, 0.75, luz.y) * (1.0 - smoothstep(0.75, 1.0, luz.y) * 0.6) * diaDe(SolReal.y) * (0.75 + 0.25 * n.y);
    }
    // cerca de una antorcha la luz es cálida y más fuerte; lejos se apaga antes
    return c + cerca * mix(vec3(0.92), BloqueColor * 1.10, smoothstep(0.10, 0.80, luz.x));
}

// ---------------------------------------------------------------- relieve

float altoDe(ivec2 t) {
    vec4 c = texelFetch(Sampler0, clamp(t, ivec2(0), textureSize(Sampler0, 0) - 1), 0);
    return dot(c.rgb, vec3(0.35, 0.50, 0.15)) * c.a;
}

/* Cada pixel del dibujo se levanta según qué tan claro es, con el borde redondeado. */
vec3 relieve(vec3 n, vec3 rel, vec2 donde, float cuanto) {
    vec2 px = donde * vec2(textureSize(Sampler0, 0));
    vec2 ax = dFdx(px), ay = dFdy(px);
    vec3 px3 = dFdx(rel), py3 = dFdy(rel);
    float fino = max(length(ax), length(ay));
    cuanto *= 1.0 - smoothstep(0.35, 1.3, fino);
    float det = ax.x * ay.y - ay.x * ax.y;
    if (cuanto <= 0.01 || abs(det) < 1e-9) {
        return n;
    }
    vec3 T = normalize((px3 * ay.y - py3 * ax.y) * sign(det)), B = normalize((py3 * ax.x - px3 * ay.x) * sign(det));
    ivec2 t = ivec2(floor(px));
    vec2 f = fract(px) - 0.5;
    ivec2 lado = ivec2(f.x < 0.0 ? -1 : 1, f.y < 0.0 ? -1 : 1);
    ivec2 a = t + ivec2(lado.x, 0), b = t + ivec2(0, lado.y);
#ifdef DIBUJOS_PEGADOS
    // aquí los dibujos van pegados unos a otros: el vecino tiene que ser del mismo
    ivec2 base = (t / 16) * 16;
    a = clamp(a, base, base + 15);
    b = clamp(b, base, base + 15);
#endif
    float h = altoDe(t);
    vec2 orilla = smoothstep(vec2(0.10), vec2(0.48), abs(f));
    vec2 g = vec2(altoDe(a) - h, altoDe(b) - h) * vec2(lado) * orilla;
    return normalize(n - (T * g.x + B * g.y) * cuanto);
}

// ---------------------------------------------------------------- reflejos

/* Busca un reflejo en el cuadro anterior. rgb: lo que se refleja; a: qué tan seguro es. */
vec4 reflejoPasado(vec3 rel, vec3 r) {
    float paso = 0.22;
    vec3 p = rel + r * paso * (0.3 + ruidoDePunto());
    for (int i = 0; i < 34; i++) {
        p += r * paso;
        paso *= 1.13;
        vec4 c = PasadaMat * vec4(p, 1.0);
        if (c.w <= 0.0) {
            break;
        }
        vec2 s = c.xy / c.w * 0.5 + 0.5;
        if (s.x < 0.0 || s.x > 1.0 || s.y < 0.0 || s.y > 1.0) {
            break;
        }
        float z = textureLod(Fondo, s, 0.0).r;
        if (!esCielo(z) && tapadoPor(z, c)) {
            float hueco = length(p) - length(desdePasada(s, z));
            if (hueco > paso * 2.4 + 0.3) {
                continue;
            }
            vec2 o = smoothstep(vec2(0.0), vec2(0.10), s) * smoothstep(vec2(0.0), vec2(0.10), 1.0 - s);
            return vec4(textureLod(Escena, s, 0.0).rgb, o.x * o.y);
        }
    }
    return vec4(0.0);
}

/* Lo que se ve hacia un lado cuando no hay nada que reflejar. */
vec3 alrededor(vec3 r, vec3 niebla, float abierto, vec3 dentro) {
    if (Dim > 1.5 && Dim < 2.5) {
        return cieloEnd(r, false);
    }
    if (Dim > 0.5 && Dim < 1.5) {
        return niebla * 1.3 + vec3(0.90, 0.28, 0.04) * calorEn(Mundo.y) * smoothstep(0.25, -0.5, r.y);
    }
    return mix(dentro, Dim < 0.5 ? aireDe(r, niebla) : niebla, abierto);
}

// ---------------------------------------------------------------- lava

/* La que cae: chorros espesos que bajan, unos más rápido que otros, con costras alargadas que se abren y grietas que arden. */
vec4 lavaQueCae(vec2 p, vec3 tex) {
    p = (floor(p * 16.0) + 0.5) / 16.0;
    float ladeo = (ruido2(vec2(p.x * 1.3, p.y * 0.22 + Tiempo * 0.25)) - 0.5) * 0.9;
    float x = p.x + ladeo, baja = p.y + Tiempo * 1.15;
    // los chorros: anchos distintos, y cada uno lleva su propio dibujo
    float hilo = ruido2(vec2(x * 3.7, baja * 0.20)) * 0.58 + ruido2(vec2(x * 8.9 + 7.0, baja * 0.42 + Tiempo * 0.35)) * 0.42;
    float costra = ruido2(vec2(x * 2.9 + 21.0, baja * 0.85)) * 0.55 + ruido2(vec2(x * 7.3 + 3.0, baja * 2.1)) * 0.45;
    float grieta = 1.0 - abs(ruido2(vec2(x * 4.2 + 50.0, baja * 0.95 + costra)) * 2.0 - 1.0);
    float k = clamp(smoothstep(0.32, 0.72, hilo) * 0.78 - smoothstep(0.46, 0.72, costra) * 0.66 + pow(grieta, 7.0) * 0.50 + 0.17
            + (max(tex.r, tex.g) - 0.7) * 0.25, 0.13, 1.0);
    vec3 c = mix(vec3(0.24, 0.035, 0.010), vec3(0.93, 0.25, 0.025), smoothstep(0.05, 0.45, k));
    c = mix(c, vec3(1.0, 0.70, 0.20), smoothstep(0.45, 0.95, k));
    return vec4(c, 0.03 + 0.24 * k);
}

/* La lava corre, con costras oscuras y venas que arden. a: cuánto brilla. */
vec4 lava(vec3 mundo, vec3 n, vec3 tex) {
    vec3 a = abs(n);
    if (a.y <= 0.5) {
        return lavaQueCae(vec2(a.x > a.z ? mundo.z : mundo.x, mundo.y), tex);
    }
    vec2 p = mundo.xz;
    // se queda en los pixeles de Minecraft
    p = (floor(p * 16.0) + 0.5) / 16.0;
    float t = Tiempo * 0.05;
    vec2 q = p * 0.30 + vec2(capas2(p * 0.17 + t), capas2(p * 0.17 - t + 9.0)) * 2.1;
    float v = capas2(q + vec2(t, -t * 0.7)) / 0.94;
    float vena = 1.0 - abs(capas2(q * 1.7 - t * 1.4) / 0.94 * 2.0 - 1.0);
    float k = clamp(smoothstep(0.36, 0.78, v) * 0.72 + pow(vena, 6.0) * 0.55 + (max(tex.r, tex.g) - 0.7) * 0.25, 0.0, 1.0);
    vec3 c = mix(vec3(0.24, 0.035, 0.010), vec3(0.93, 0.25, 0.025), smoothstep(0.05, 0.45, k));
    c = mix(c, vec3(1.0, 0.70, 0.20), smoothstep(0.45, 0.95, k));
    return vec4(c, 0.06 + 0.40 * k);
}

// ---------------------------------------------------------------- los bloques

/* Un punto del terreno, ya con su luz. a: 1 = no brilla (lo lee el resplandor). clase: ver Mascara.java. */
vec4 terrenoUltra(vec4 tex, vec3 tinte, vec3 n, vec2 donde, vec2 luz, vec3 rel, vec2 clase, float blando, float cara, float niebla, vec3 nieblaColor) {
    int que = int(clase.x + 0.5);
    vec3 mira = normalize(rel), mundo = rel + Mundo;
    float brillo = 0.0;
    vec3 color;
    if (que == 7) {
        vec4 l = lava(mundo, n, tex.rgb);
        color = l.rgb;
        brillo = l.a;
    } else {
        vec3 base = tex.rgb * tinte / mix(1.0, cara, 0.55);
        // qué tan pulido es: lo dice la máscara; con la lluvia todo lo que mira hacia arriba se moja
        float pulido = que == 6 ? clase.y / 255.0 : 0.0, metal = step(0.80, pulido);
        vec3 nr = blando > 0.5 ? n : relieve(n, rel, donde, que == 6 ? 0.8 : 1.5);
        float mojado = Dim < 0.5 && blando < 0.5 && luz.y > 0.90 ? Lluvia * smoothstep(0.2, 0.9, n.y) : 0.0, charco = 0.0;
        if (mojado > 0.01) {
            float m = capas2(mundo.xz * 0.21) / 0.94;
            charco = smoothstep(0.50, 0.62, m) * mojado;
            // gotas que abren anillos en los charcos
            vec2 cel = floor(mundo.xz * 1.6), fr = fract(mundo.xz * 1.6) - 0.5;
            float az = azar1(vec3(cel, 3.0)), edad = fract(Tiempo * 0.9 + az), rr = length(fr - (vec2(az, fract(az * 17.0)) - 0.5) * 0.5);
            float anillo = sin((rr - edad * 0.5) * 42.0) * exp(-abs(rr - edad * 0.5) * 22.0) * (1.0 - edad);
            nr = normalize(mix(nr, normalize(vec3(fr.x, 0.0, fr.y) * anillo * 1.1 + vec3(0.0, 1.0, 0.0)), charco));
            base *= 1.0 - 0.34 * mojado - 0.14 * charco;
        }
        float sol;
        color = base * luzUltra(rel, nr, n, luz, blando, nieblaColor, sol);
        if (blando > 0.9) {
            // hojas y plantas a contraluz: el sol las atraviesa
            color += base * SolColor * vec3(1.0, 1.08, 0.50) * pow(max(dot(mira, SolDir), 0.0), 2.5) * sol * 1.7;
        } else {
            float g = max(max(pulido, mojado * 0.42), charco * 0.97);
            vec3 r = reflect(mira, nr);
            float roce = 1.0 - clamp(dot(-mira, nr), 0.0, 1.0);
            // el brillo del sol en la superficie: ancho y suave en lo áspero, un punto en lo pulido
            vec3 h = normalize(SolDir - mira);
            float duro = mix(14.0, 420.0, g * g);
            color += SolColor * mix(vec3(1.0), base * 1.6, metal) * pow(max(dot(nr, h), 0.0), duro) * sol * mix(0.10, 1.6, g) * (0.35 + 0.65 * pow(roce, 2.0));
            if (g > 0.05) {
                float f0 = mix(0.045 + 0.05 * pulido, 0.62, metal), f = (f0 + (1.0 - f0) * pow(roce, 5.0)) * g;
                if (f > 0.012) {
                    float abierto = smoothstep(0.55, 0.95, luz.y);
                    vec3 env = alrededor(r, nieblaColor, abierto, color * 0.55);
                    if (g > 0.30 && rel.x * rel.x + rel.z * rel.z < 90.0 * 90.0) {
                        vec4 e = reflejoPasado(rel + n * 0.03, r);
                        env = mix(env, e.rgb, e.a);
                    }
                    color = mix(color, env * mix(vec3(1.0), base * 1.7, metal), clamp(f, 0.0, 0.92));
                }
            }
        }
        color = hombro(color);
        if (que == 4) {
            // la parte clara de lo que da luz (la llama, el cristal) brilla por sí sola
            float claro = max(tex.r, max(tex.g, tex.b));
            brillo = smoothstep(0.45, 0.85, claro) * clamp(clase.y / 15.0, 0.0, 1.0);
            color = mix(color, tex.rgb * mix(0.98, 1.10, 1.0 - diaDe(SolReal.y)), brillo);
            brillo *= Dim < 0.5 ? mix(0.75, 0.40, diaDe(SolReal.y) * Ojo) : 0.75;
        }
    }
    if (niebla > 0.004) {
        vec3 lejos = aireDe(mira, nieblaColor);
        if (Dim > 1.5 && Dim < 2.5 && niebla > 0.45) {
            lejos = mix(lejos, cieloEnd(mira, false), AireFuerza * smoothstep(0.45, 1.0, niebla));
        }
        color = mix(color, lejos, niebla);
    }
    return vec4(color, 1.0 - brillo * 0.9 * (1.0 - niebla));
}

/* Criaturas y objetos. */
vec3 criaturaUltra(vec3 c, vec3 n, vec2 luz, vec3 rel, float niebla, vec3 nieblaColor) {
    float sol;
    vec3 mira = normalize(rel);
    vec3 color = c * luzUltra(rel, n, n, luz, 0.21, nieblaColor, sol);
    // una orilla de luz cuando el sol queda detrás
    float roce = 1.0 - clamp(dot(-mira, n), 0.0, 1.0);
    color += (c * 0.6 + 0.12) * SolColor * pow(roce, 3.0) * pow(max(dot(mira, SolDir), 0.0), 2.0) * sol * 1.1;
    color = hombro(color);
    return niebla > 0.004 ? mix(color, Dim > 1.5 && Dim < 2.5 ? mix(nieblaColor, cieloEnd(mira, false), AireFuerza) : aireDe(mira, nieblaColor), niebla) : color;
}

/* Vidrios de color, hielo, miel... : dejan ver lo de atrás y reflejan lo de enfrente. */
vec4 vidrioUltra(vec4 c, vec3 n, vec2 luz, vec3 rel, float cara, float niebla, vec3 nieblaColor) {
    float sol;
    vec3 mira = normalize(rel);
    vec3 color = c.rgb / mix(1.0, cara, 0.55) * luzUltra(rel, n, n, luz, 0.0, nieblaColor, sol);
    vec3 r = reflect(mira, n);
    float f = 0.04 + 0.96 * pow(1.0 - clamp(dot(-mira, n), 0.0, 1.0), 5.0);
    vec3 env = alrededor(r, nieblaColor, smoothstep(0.55, 0.95, luz.y), color);
    vec4 e = reflejoPasado(rel + n * 0.03, r);
    env = mix(env, e.rgb, e.a);
    env += SolColor * pow(max(dot(r, SolDir), 0.0), 350.0) * sol * 2.0;
    color = hombro(mix(color, env, f));
    return vec4(mix(color, aireDe(mira, nieblaColor), niebla), mix(c.a, 1.0, f * 0.85));
}
