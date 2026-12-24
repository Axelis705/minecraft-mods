#version 330
#extension GL_ARB_separate_shader_objects : require

// Rayos de sol: desde cada punto se camina hacia el sol y se cuenta cuánto cielo libre hay por el camino.
#include <axelis_core:ax26_datos.glsl>

uniform sampler2D Fondo;

layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 fragColor;

void main() {
    if (AxSolPantalla.z <= 0.0) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    vec2 paso = (AxSolPantalla.xy - uv) / 28.0 * 0.92;
    float ruido = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec2 s = uv + paso * ruido;
    float libre = 0.0, peso = 1.0, suma = 0.0;
    for (int i = 0; i < 28; i++) {
        vec2 q = clamp(s, 0.001, 0.999);
        libre += step(textureLod(Fondo, q, 0.0).r, 0.0) * peso;
        suma += peso;
        peso *= 0.965;
        s += paso;
    }
    float cerca = exp(-length((AxSolPantalla.xy - uv) * vec2(1.6, 1.0)) * 2.4);
    float r = libre / suma * cerca * AxSolPantalla.z;
    fragColor = vec4(r, r, r, 1.0);
}
