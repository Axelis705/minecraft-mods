#version 150

uniform sampler2D Sampler0;
in vec2 uv;
out vec4 fragColor;

void main() {
    if (textureLod(Sampler0, uv, 0.0).a < 0.1) {
        discard;
    }
    // a qué distancia queda, repartido en rojo, verde y azul
    vec3 l = fract(gl_FragCoord.z * vec3(1.0, 255.0, 65025.0));
    fragColor = vec4(l - vec3(l.yz / 255.0, 0.0), 1.0);
}
