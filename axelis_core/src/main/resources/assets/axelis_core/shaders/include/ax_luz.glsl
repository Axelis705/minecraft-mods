// La luz de los shaders propios del Core: sol (con su sombra), cielo y bloques que alumbran, cada uno con su color.
uniform sampler2D Sampler2;
uniform sampler2DShadow MapaSombra;
uniform mat4 SombraMat;
uniform vec3 SolDir;
uniform vec3 SolColor;
uniform vec3 AmbColor;
uniform vec3 BloqueColor;
uniform float SombraFuerza;
uniform float Pixel;

// El mapa de sombras tiene más detalle cerca del jugador (la misma cuenta que en ax_sombra.vsh).
float encoge(vec2 p) {
    return length(p) * 0.88 + 0.12;
}

/* 1 = le da el sol, 0 = está en la sombra. */
float solVisible(vec3 rel, vec3 n, float cielo) {
    // donde casi no llega el cielo (cuevas, casas) no puede dar el sol aunque el mapa no lo sepa
    float abierto = smoothstep(0.45, 0.85, cielo);
    if (abierto <= 0.0) {
        return 0.0;
    }
    vec2 plano = (SombraMat * vec4(rel, 1.0)).xy;
    float f = encoge(plano);
    vec3 q = (SombraMat * vec4(rel + n * (0.05 + 0.3 * f), 1.0)).xyz;
    float d = length(q.xy);
    if (d > 0.98) {
        return abierto;
    }
    q.xy /= encoge(q.xy);
    q = q * 0.5 + 0.5;
    q.z -= 0.0004;
    float s = 0.0;
    for (int i = -1; i <= 1; i++) {
        for (int j = -1; j <= 1; j++) {
            s += texture(MapaSombra, vec3(q.xy + vec2(i, j) * Pixel * 1.2, q.z));
        }
    }
    s /= 9.0;
    return mix(s, 1.0, smoothstep(0.8, 0.98, d)) * abierto;
}

/* Lo que Minecraft oscurece cada cara según hacia dónde mira (para quitarlo donde da el sol). */
float caraDeMinecraft(vec3 n) {
    vec3 a = abs(n);
    return a.y > 0.7 ? (n.y > 0.0 ? 1.0 : 0.5) : (a.z > a.x ? 0.8 : 0.6);
}

/* La luz que le llega a un punto: "blando" es para plantas y hojas, que dejan pasar la luz. */
vec3 iluminar(vec3 rel, vec3 n, vec2 luz, float blando, out float sol) {
    vec3 total = texture(Sampler2, luz).rgb;
    vec3 bloque = texture(Sampler2, vec2(luz.x, 0.5 / 16.0)).rgb;
    vec3 cielo = max(total - bloque, vec3(0.0));
    float cara = max(dot(n, SolDir), 0.0);
    cara = mix(pow(cara, 0.7), 0.75, blando);
    sol = SombraFuerza <= 0.0 || cara <= 0.0 ? 0.0 : solVisible(rel, n, luz.y) * SombraFuerza;
    vec3 delCielo = cielo * (AmbColor + SolColor * cara * sol);
    // cerca de una antorcha la luz es cálida; lejos se queda como está
    vec3 deBloques = bloque * mix(vec3(1.0), BloqueColor, smoothstep(0.15, 0.75, luz.x));
    return delCielo + deBloques;
}

vec3 hombro(vec3 c) {
    // lo muy brillante se comprime en vez de cortarse
    return mix(c, 0.8 + 0.2 * (1.0 - exp(-(c - 0.8) / 0.2)), step(0.8, c));
}
