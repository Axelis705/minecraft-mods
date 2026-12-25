#version 150

#moj_import <axelis_core:ax_u_antes.glsl>
uniform sampler2D Oclusion;
uniform sampler2D Rayos;
uniform sampler2D Volumen;
uniform float Neblina;
uniform float RayosFuerza;
uniform float OclusionFuerza;
uniform float Lejos;
#moj_import <axelis_core:ax_cielo.glsl>

float sombraEn(vec3 rel) {
    return 1.0;
}

#moj_import <axelis_core:ax_u_aire.glsl>
#moj_import <axelis_core:ax_u_escena.glsl>

in vec2 uv;
out vec4 fragColor;

void main() {
    fragColor = escenaUltra(uv, NeblinaColor);
}
