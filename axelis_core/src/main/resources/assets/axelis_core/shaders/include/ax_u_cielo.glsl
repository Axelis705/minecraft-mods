// (Ultra) El cielo completo, detrás de todo. a: 1 = no resplandece. Necesita antes ax_cielo.glsl, Nubarron (las nubes a medio tamaño) y Fase.

vec4 cieloUltra(vec3 d, vec2 s) {
    if (Dim > 0.5 && Dim < 1.5) {
        return vec4(aireDe(d, NeblinaColor), 1.0);
    }
    if (Dim > 1.5) {
        vec3 c = cieloEnd(d, true);
        float claro = max(c.r, max(c.g, c.b));
        float mu = dot(d, SolDir);
        return vec4(min(c, vec3(1.0)), 1.0 - 0.30 * smoothstep(0.7, 1.4, claro) * smoothstep(0.9, 0.97, mu));
    }
    vec2 px = 1.0 / vec2(textureSize(Nubarron, 0));
    vec4 n = textureLod(Nubarron, s, 0.0) * 0.28;
    for (int i = 0; i < 4; i++) {
        vec2 o = vec2(i < 2 ? -0.75 : 0.75, (i & 1) == 0 ? -0.75 : 0.75);
        n += textureLod(Nubarron, s + o * px, 0.0) * 0.18;
    }
    vec3 a = astros(d, Fase);
    vec3 c = (aireNormal(d) + a) * n.a + n.rgb;
    c = mix(c, 0.80 + 0.20 * (1.0 - exp(-(c - 0.80) / 0.20)), step(0.80, c));
    float disco = smoothstep(1.2, 2.4, max(a.r, a.g)) * n.a;
    return vec4(c, 1.0 - 0.50 * disco);
}
