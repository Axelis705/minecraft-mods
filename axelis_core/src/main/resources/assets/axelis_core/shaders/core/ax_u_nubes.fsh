#version 150

#moj_import <axelis_core:ax_u_antes.glsl>
#moj_import <axelis_core:ax_cielo.glsl>

in vec2 uv;
out vec4 fragColor;

void main() {
    float ruido = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    fragColor = nubes(normalize(desdePantalla(uv, 0.9)), ruido, 44, true);
}
