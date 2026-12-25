// (Ultra) El acabado: bordes suaves, resplandor, destello del sol en el lente y color de película.
// Necesita antes: Entrada, Brillo, Rayos, SolPantalla, SolBrillo, Tiempo, Dim, Ojo y los números del color.

/* 1 donde está la mano: antes de dibujarla Minecraft borra la profundidad, así que solo ahí hay algo. */
float esMano(vec2 s) {
    return esCielo(textureLod(Fondo, s, 0.0).r) ? 0.0 : 1.0;
}

vec3 toma(vec2 s) {
    return textureLod(Entrada, s, 0.0).rgb;
}

float claroDe(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

/* Quita los dientes de sierra: donde hay un borde fuerte mezcla a lo largo de él. */
vec3 sinDientes(vec2 s, vec2 px) {
    vec3 m = toma(s);
    float lm = claroDe(m), a = claroDe(toma(s + px * vec2(-1.0, -1.0))), b = claroDe(toma(s + px * vec2(1.0, -1.0)));
    float c = claroDe(toma(s + px * vec2(-1.0, 1.0))), d = claroDe(toma(s + px * vec2(1.0, 1.0)));
    float menos = min(lm, min(min(a, b), min(c, d))), mas = max(lm, max(max(a, b), max(c, d)));
    if (mas - menos < max(0.06, mas * 0.17)) {
        return m;
    }
    vec2 dir = vec2(-((a + b) - (c + d)), (a + c) - (b + d));
    float baja = max((a + b + c + d) * 0.03125, 0.0078125);
    dir = clamp(dir / (min(abs(dir.x), abs(dir.y)) + baja), vec2(-8.0), vec2(8.0)) * px;
    vec3 r1 = 0.5 * (toma(s + dir * (1.0 / 3.0 - 0.5)) + toma(s + dir * (2.0 / 3.0 - 0.5)));
    vec3 r2 = r1 * 0.5 + 0.25 * (toma(s - dir * 0.5) + toma(s + dir * 0.5));
    float l2 = claroDe(r2);
    return l2 < menos || l2 > mas ? r1 : r2;
}

/* La curva de película: negros con cuerpo y blancos que no se queman. */
vec3 pelicula(vec3 x) {
    return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
}

vec3 finalUltra(vec2 s, float brilloFuerza, float exposicion, float saturacion, float contraste, vec3 sombras, vec3 luces, float vineta) {
    vec2 px = 1.0 / vec2(textureSize(Entrada, 0));
    vec3 c = sinDientes(s, px);
    // la mano se dibuja después del mundo: el resplandor es de lo que queda detrás y no puede taparla
    float mano = esMano(s);
    vec3 b = texture(Brillo, s).rgb * mix(1.0, 0.10, mano);
    c += b * brilloFuerza * (1.0 - c * 0.45);
    // el destello del lente cuando el sol se ve de frente
    float ve = SolPantalla.z > 0.0 && Dim < 0.5 ? SolPantalla.z * smoothstep(0.15, 0.7, texture(Rayos, clamp(SolPantalla.xy, 0.0, 1.0)).r)
            * smoothstep(0.0, 0.08, min(min(SolPantalla.x, 1.0 - SolPantalla.x), min(SolPantalla.y, 1.0 - SolPantalla.y)))
            * smoothstep(0.72, 0.95, claroDe(toma(clamp(SolPantalla.xy, 0.0, 1.0)))) : 0.0;
    if (ve > 0.001) {
        vec2 largo = vec2(px.y / px.x, 1.0), eje = 0.5 - SolPantalla.xy;
        vec3 l = vec3(0.0);
        for (int i = 0; i < 5; i++) {
            float k = 0.55 + float(i) * 0.42, r = 0.020 + 0.018 * fract(float(i) * 1.7 + 0.3) * 2.0;
            float d = length((s - (SolPantalla.xy + eje * k * 1.25)) * largo);
            vec3 t = 0.5 + 0.5 * cos(6.2831 * (float(i) * 0.21 + vec3(0.0, 0.33, 0.67)));
            l += t * (smoothstep(r, r * 0.86, d) * 0.045 + smoothstep(r * 2.2, 0.0, d) * 0.020);
        }
        vec2 q = (s - SolPantalla.xy) * largo;
        l += SolBrillo * exp(-abs(q.y) * 95.0) * exp(-abs(q.x) * 3.4) * 0.10;
        c += l * SolBrillo * ve;
    }
    // el ojo se abre en lo oscuro, sin quemar lo que da luz
    float alto = max(c.r, max(c.g, c.b));
    c *= mix(exposicion, min(exposicion, 1.04), smoothstep(0.2, 0.75, alto));
    // la curva va sobre el canal más alto, para que la lava siga naranja y el oro amarillo en vez de volverse blancos
    alto = max(max(c.r, max(c.g, c.b)), 0.0001);
    vec3 fiel = c / alto * pelicula(vec3(alto * 0.80)).r;
    c = mix(c, mix(fiel, pelicula(c * 0.80), 0.30), 0.70);
    float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(vec3(l), c, saturacion);
    c *= mix(sombras, luces, smoothstep(0.05, 0.75, l));
    // (el contraste nunca apaga del todo un color: si no, lo rojo del Nether se queda en puro rojo y pierde el dibujo)
    c = max((c - 0.40) * contraste + 0.40, c * 0.62);
    float rojo = smoothstep(0.34, 0.12, c.g / max(c.r, 0.001)) * smoothstep(0.38, 0.14, c.b / max(c.r, 0.001)) * smoothstep(0.10, 0.45, c.r);
    c = mix(c, vec3(c.r * 0.88, c.g + c.r * 0.075, c.b + c.r * 0.065), rojo);
    vec2 q = s - 0.5;
    c *= 1.0 - vineta * smoothstep(0.25, 0.85, length(q * vec2(1.1, 1.0)));
    // un grano invisible para que el cielo no salga a rayas
    c += (fract(sin(dot(gl_FragCoord.xy + fract(Tiempo) * 7.0, vec2(12.9898, 78.233))) * 43758.5453) - 0.5) * 1.6 / 255.0;
    return clamp(c, 0.0, 1.0);
}
