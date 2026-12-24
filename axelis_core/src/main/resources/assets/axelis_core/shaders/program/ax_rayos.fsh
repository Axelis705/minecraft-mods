#version 150

// Rayos de sol: desde cada punto se camina hacia el sol y se cuenta cuánto cielo libre hay por el camino.
uniform sampler2D DiffuseSampler;
uniform sampler2D Fondo;
uniform vec3 SolPantalla;
in vec2 uv;
out vec4 fragColor;

void main() {
    if (SolPantalla.z <= 0.0) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    vec2 paso = (SolPantalla.xy - uv) / 28.0 * 0.92;
    float ruido = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec2 s = uv + paso * ruido;
    float libre = 0.0, peso = 1.0, suma = 0.0;
    for (int i = 0; i < 28; i++) {
        vec2 q = clamp(s, 0.001, 0.999);
        libre += step(1.0, texture(Fondo, q).r) * peso;
        suma += peso;
        peso *= 0.965;
        s += paso;
    }
    float cerca = 1.0 - smoothstep(0.0, 1.1, length((SolPantalla.xy - uv) * vec2(1.6, 1.0)));
    float r = libre / suma * cerca * cerca * SolPantalla.z;
    fragColor = vec4(r, r, r, 1.0);
}
