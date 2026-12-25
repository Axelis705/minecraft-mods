#version 330
#extension GL_ARB_separate_shader_objects : require

#include <axelis_core:ax26_datos.glsl>

uniform sampler2D Ruido;
uniform sampler2D Fondo;
uniform sampler2D MapaSombra;
#include <axelis_core:ax_cielo.glsl>

float sombraEn(vec3 rel) {
    vec3 q = (SombraMat * vec4(rel, 1.0)).xyz;
    if (length(q.xy) > 0.98) {
        return 1.0;
    }
    return step(q.z - 0.0008, textureLod(MapaSombra, q.xy / encoge(q.xy) * 0.5 + 0.5, 0.0).r);
}

#include <axelis_core:ax_u_aire.glsl>

layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 fragColor;

void main() {
    float z = textureLod(Fondo, uv, 0.0).r;
    fragColor = aireUltra(desdePantalla(uv, z), esCielo(z), ruidoFino(gl_FragCoord.xy), AxNeblina.rgb);
}
