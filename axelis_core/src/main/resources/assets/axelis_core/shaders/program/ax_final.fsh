#version 150

// El acabado: resplandor, color de cada estilo y un poco de viñeta. Va después de dibujar la mano y antes de la interfaz.
uniform sampler2D DiffuseSampler;
uniform sampler2D Brillo;
uniform sampler2D Fondo;
uniform float BrilloFuerza;
uniform float Exposicion;
uniform float Saturacion;
uniform float Contraste;
uniform vec3 Sombras;
uniform vec3 Luces;
uniform float Vineta;
uniform float Tiempo;
in vec2 uv;
out vec4 fragColor;

void main() {
    vec3 c = texture(DiffuseSampler, uv).rgb;
    // la mano se dibuja después del mundo (con la profundidad recién borrada): el resplandor de atrás no puede taparla
    float mano = 1.0 - step(1.0, textureLod(Fondo, uv, 0.0).r);
    vec3 b = texture(Brillo, uv).rgb * BrilloFuerza * mix(1.0, 0.10, mano);
    c += b * (1.0 - c * 0.55);
    // (en el Nether y el End se abre el ojo, pero solo para lo oscuro: la lava no se quema)
    c *= mix(Exposicion, min(Exposicion, 1.02), smoothstep(0.2, 0.75, max(c.r, max(c.g, c.b))));
    // lo que pasa de blanco se suaviza
    c = mix(c, 0.82 + 0.18 * (1.0 - exp(-(c - 0.82) / 0.18)), step(0.82, c));
    float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(vec3(l), c, Saturacion);
    c *= mix(Sombras, Luces, smoothstep(0.05, 0.75, l));
    // (el contraste nunca apaga del todo un color: si no, lo rojo del Nether se queda en puro rojo y pierde el dibujo)
    c = max((c - 0.42) * Contraste + 0.42, c * 0.62);
    float rojo = smoothstep(0.34, 0.12, c.g / max(c.r, 0.001)) * smoothstep(0.38, 0.14, c.b / max(c.r, 0.001)) * smoothstep(0.10, 0.45, c.r);
    c = mix(c, vec3(c.r * 0.88, c.g + c.r * 0.075, c.b + c.r * 0.065), rojo);
    vec2 q = uv - 0.5;
    c *= 1.0 - Vineta * smoothstep(0.25, 0.85, length(q * vec2(1.1, 1.0)));
    // un grano invisible para que el cielo no salga a rayas
    c += (fract(sin(dot(gl_FragCoord.xy + fract(Tiempo) * 7.0, vec2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0;
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
