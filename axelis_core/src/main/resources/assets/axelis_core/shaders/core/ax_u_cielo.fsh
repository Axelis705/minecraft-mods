#version 150

#moj_import <axelis_core:ax_u_antes.glsl>
uniform sampler2D Nubarron;
#moj_import <axelis_core:ax_cielo.glsl>
#moj_import <axelis_core:ax_u_cielo.glsl>

in vec2 uv;
out vec4 fragColor;

void main() {
    fragColor = cieloUltra(normalize(desdePantalla(uv, 0.9)), uv);
}
