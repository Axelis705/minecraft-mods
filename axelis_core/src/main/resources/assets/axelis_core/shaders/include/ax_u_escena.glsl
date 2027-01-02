// (Ultra) Junta el mundo con todo lo que depende de la distancia. Necesita antes ax_cielo.glsl, ax_u_aire.glsl, desdePantalla, esCielo y los
// números de siempre (Entrada, Fondo, Oclusion, Rayos, Volumen, Neblina, RayosFuerza, OclusionFuerza, Lejos).

/* Suma luz sin cortar en blanco: lo que ya es claro sube menos. */
vec3 encender(vec3 c, vec3 luz) {
    return 1.0 - (1.0 - min(c, 1.0)) * exp(-luz * 1.15);
}

/* El aire se calculó a la mitad del tamaño: se agranda sin cruzar los bordes de las cosas. */
vec4 aireGrande(vec2 s, float lejos) {
    vec2 px = 1.0 / vec2(textureSize(Volumen, 0));
    vec4 suma = vec4(0.0);
    float peso = 0.0;
    for (int y = -1; y <= 2; y++) {
        for (int x = -1; x <= 2; x++) {
            vec2 q = s + (vec2(float(x), float(y)) - 0.5) * px;
            float d = length(desdePantalla(q, textureLod(Fondo, q, 0.0).r));
            float w = exp(-abs(min(d, 400.0) - min(lejos, 400.0)) / (0.6 + lejos * 0.05)) + 0.0005;
            suma += textureLod(Volumen, q, 0.0) * w;
            peso += w;
        }
    }
    return suma / peso;
}

vec4 escenaUltra(vec2 s, vec3 niebla) {
    float z = textureLod(Fondo, s, 0.0).r;
    vec3 v = desdePantalla(s, z);
    float lejos = length(v);
    vec2 t = s;
    bool agua = EnAgua > 0.5;
    if ((Dim > 0.5 && Dim < 1.5) || agua) {
        // el calor (o el agua) tuerce un poco lo que está lejos
        float cuanto = agua ? 0.0022 : 0.0019 * smoothstep(6.0, 40.0, lejos) * (0.35 + 0.65 * exp(-max(Mundo.y + v.y - 31.0, 0.0) / 22.0));
        t += (vec2(ruido3(vec3(s * vec2(26.0, 15.0) + 3.0, Tiempo * 1.9)), ruido3(vec3(s * vec2(24.0, 14.0) - vec2(0.0, Tiempo * 1.6), Tiempo * 1.3 + 50.0))) - 0.5) * cuanto * 2.0;
        float z2 = textureLod(Fondo, t, 0.0).r;
        float l2 = length(desdePantalla(t, z2));
        if (l2 < lejos * 0.8) {
            t = s;                          // no se trae lo que está delante
        } else {
            z = z2;
        }
    }
    vec4 c = textureLod(Entrada, t, 0.0);
    vec3 mira = v / max(lejos, 0.001);
    if (!esCielo(z)) {
        float propio = 1.0 - clamp(c.a, 0.0, 1.0);
        float o = mix(1.0, texture(Oclusion, t).r, OclusionFuerza * (1.0 - propio) * smoothstep(0.6, 2.2, lejos));   // (muy de cerca, la mancha se veía enorme)
        // los rincones se van a un tono frío (cálido en el Nether), no a gris
        vec3 hondo = Dim > 0.5 && Dim < 1.5 ? vec3(0.62, 0.52, 0.56) : vec3(0.60, 0.65, 0.80);
        c.rgb *= mix(hondo * o, vec3(1.0), o);
        if (agua) {
            c.rgb *= 1.0 + ondaDeLuz((v + Mundo).xz * 0.95 + (v.y + Mundo.y) * vec2(0.4, 0.3), Tiempo) * 0.55 * Ojo * diaDe(SolReal.y) * exp(-lejos * 0.05);
            c.rgb *= exp(-lejos * vec3(0.060, 0.014, 0.010));
        } else if (Dim < 0.5) {
            float n = (1.0 - exp(-max(lejos - 20.0, 0.0) / Lejos * 1.35)) * Neblina * (0.15 + 0.85 * Ojo);
            c.rgb = mix(c.rgb, aireDe(mira, niebla), clamp(n, 0.0, 0.8));
        }
    }
    vec4 a = aireGrande(s, lejos);
    c.rgb = encender(c.rgb * a.a, a.rgb);
    c.rgb = encender(c.rgb, SolBrillo * texture(Rayos, s).r * RayosFuerza);
    return c;
}
