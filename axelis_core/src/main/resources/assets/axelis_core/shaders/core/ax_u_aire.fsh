#version 150

#moj_import <axelis_core:ax_u_antes.glsl>
uniform sampler2DShadow MapaSombra;
uniform mat4 SombraMat;
#moj_import <axelis_core:ax_cielo.glsl>

float sombraEn(vec3 rel) {
    vec3 q = (SombraMat * vec4(rel, 1.0)).xyz;
    float r = length(q.xy);
    if (r > 0.98) {
        return 1.0;
    }
    q.xy /= r * 0.88 + 0.12;
    q = q * 0.5 + 0.5;
    return texture(MapaSombra, vec3(q.xy, q.z - 0.0008));
}

#moj_import <axelis_core:ax_u_aire.glsl>

in vec2 uv;
out vec4 fragColor;

void main() {
    float z = texture(Fondo, uv).r;
    float ruido = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    fragColor = aireUltra(desdePantalla(uv, z), esCielo(z), ruido, NeblinaColor);
}
