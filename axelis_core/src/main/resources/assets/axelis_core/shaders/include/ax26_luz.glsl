#ifndef AX26_LUZ_GLSL
#define AX26_LUZ_GLSL

// (26.x) La luz de los shaders propios: la misma cuenta que ax_luz.glsl, sin los atajos de las tarjetas viejas.
#include <axelis_core:ax26_datos.glsl>

uniform sampler2D Sampler2;
uniform sampler2D MapaSombra;

/* (Ultra) A cuántos bloques está lo que tapa el sol: 0 = nada. */
float tapaA = 0.0;

/* 1 = le da el sol, 0 = está en la sombra. */
float solVisible(vec3 rel, vec3 n, float cielo) {
    // donde casi no llega el cielo (cuevas, casas) no puede dar el sol aunque el mapa no lo sepa
    float abierto = smoothstep(0.45, 0.85, cielo);
    if (abierto <= 0.0) {
        return 0.0;
    }
    if (Modo < 0.5) {
        // sin mapa: donde no llega todo el cielo (bajo un árbol, un techo) se toma como sombra
        return smoothstep(0.79, 0.925, cielo);
    }
    float f = encoge((SombraMat * vec4(rel, 1.0)).xy);
    vec3 q = (SombraMat * vec4(rel + n * (0.05 + 0.3 * f), 1.0)).xyz;
    float d = length(q.xy);
    if (d > 0.98) {
        return abierto;
    }
    float cerca = encoge(q.xy);
    q.xy = q.xy / cerca * 0.5 + 0.5;
    q.z -= 0.0004;
    float s = 0.0;
    if (Modo > 1.5) {
        // la sombra es nítida junto a lo que la hace y se va borrando mientras más lejos cae
        float giro = ruidoFino(gl_FragCoord.xy) * 6.2831853;
        float bloque = Escala / cerca, tapa = 0.0, n = 0.0;
        for (int i = 0; i < 10; i++) {
            float a = float(i) * 2.3999632 + giro;
            float z = textureLod(MapaSombra, q.xy + vec2(cos(a), sin(a)) * sqrt((float(i) + 0.5) / 10.0) * bloque * 1.1, 0.0).r;
            if (z < q.z) {
                tapa += z;
                n += 1.0;
            }
        }
        if (n < 0.5) {
            return abierto;
        }
        tapaA = (q.z - tapa / n) * 320.0;
        // más ancho que esto no se difumina: si aquí todo tapa, es sombra completa y no hay que seguir buscando
        // (pegado a lo que tapa no se sabe: ahí se cuenta de verdad; si no, salían puntitos negros al pie de los escalones)
        if (n > 9.5 && tapaA > 1.5) {
            return smoothstep(0.8, 0.98, d) * abierto;
        }
        float ancho = max(clamp(tapaA * 0.055, 0.03, 0.9) * bloque, Pixel * 1.3);
        for (int i = 0; i < 24; i++) {
            float a = float(i) * 2.3999632 + giro;
            s += step(q.z, textureLod(MapaSombra, q.xy + vec2(cos(a), sin(a)) * sqrt((float(i) + 0.5) / 24.0) * ancho, 0.0).r);
        }
        return mix(s / 24.0, 1.0, smoothstep(0.8, 0.98, d)) * abierto;
    }
    // media: un cuadro de 4 x 4 puntos, pesando los de la orilla según qué tan cerca quedan
    vec2 p = q.xy / Pixel - 0.5;
    ivec2 base = ivec2(floor(p)) - 1;
    vec2 k = fract(p);
    ivec2 tope = textureSize(MapaSombra, 0) - 1;
    for (int j = 0; j < 4; j++) {
        float wy = j == 0 ? 1.0 - k.y : j == 3 ? k.y : 1.0;
        for (int i = 0; i < 4; i++) {
            float wx = i == 0 ? 1.0 - k.x : i == 3 ? k.x : 1.0;
            s += step(q.z, texelFetch(MapaSombra, clamp(base + ivec2(i, j), ivec2(0), tope), 0).r) * wx * wy;
        }
    }
    return mix(s / 9.0, 1.0, smoothstep(0.8, 0.98, d)) * abierto;
}

/* Hacia dónde mira la cara que se está dibujando (el terreno de 26.x ya no lo trae escrito). */
vec3 caraDe(vec3 rel) {
    vec3 n = normalize(cross(dFdx(rel), dFdy(rel)));
    if (dot(n, rel) > 0.0) {
        n = -n;
    }
    vec3 a = abs(n);
    return a.x > 0.985 || a.y > 0.985 || a.z > 0.985 ? sign(n) * step(0.9, a) : n;
}

/* Lo que Minecraft oscurece cada cara según hacia dónde mira (para quitarlo donde da el sol). */
float caraDeMinecraft(vec3 n) {
    vec3 a = abs(n);
    return a.y > 0.7 ? (n.y > 0.0 ? 1.0 : 0.5) : (a.z > a.x ? 0.8 : 0.6);
}

/* La luz de Minecraft por partes: toda, la de los bloques que alumbran y la que queda donde no hay nada. */
void mapaDeLuz(vec2 luz, out vec3 total, out vec3 bloque, out vec3 nada) {
    total = texture(Sampler2, luz + 0.5 / 16.0).rgb;
    bloque = texture(Sampler2, vec2(luz.x + 0.5 / 16.0, 0.5 / 16.0)).rgb;
    nada = texture(Sampler2, vec2(0.5 / 16.0)).rgb;
}

/* La luz que le llega a un punto: "blando" es para plantas y hojas, que dejan pasar la luz. */
vec3 iluminar(vec3 rel, vec3 n, vec2 luz, float blando, out float sol) {
    vec3 total = texture(Sampler2, luz + 0.5 / 16.0).rgb;
    vec3 bloque = texture(Sampler2, vec2(luz.x + 0.5 / 16.0, 0.5 / 16.0)).rgb;
    vec3 cielo = max(total - bloque, vec3(0.0));
    float cara = max(dot(n, SolDir), 0.0);
    cara = mix(pow(cara, 0.7), 0.75, blando);
    sol = SombraFuerza <= 0.0 || cara <= 0.0 ? 0.0 : solVisible(rel, n, luz.y) * SombraFuerza;
    if (Modo > 1.5 && blando > 0.9 && SombraFuerza > 0.0 && luz.y > 0.5) {
        // el sol atraviesa las hojas: lo que está poco tapado también se enciende
        sol = max(sol, exp(-tapaA * 0.55) * 0.96 * SombraFuerza);
    }
    vec3 delCielo = cielo * (AmbColor + SolColor * cara * sol);
    // cerca de una antorcha la luz es cálida; lejos se queda como está
    vec3 deBloques = bloque * mix(vec3(1.0), BloqueColor, smoothstep(0.15, 0.75, luz.x));
    return delCielo + deBloques;
}

vec3 hombro(vec3 c) {
    // lo muy brillante se comprime en vez de cortarse
    return mix(c, 0.8 + 0.2 * (1.0 - exp(-(c - 0.8) / 0.2)), step(0.8, c));
}

#endif
