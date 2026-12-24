#version 150

uniform sampler2D Sampler0;
in vec2 uv;
out vec4 fragColor;

void main() {
    if (textureLod(Sampler0, uv, 0.0).a < 0.1) {
        discard;
    }
    fragColor = vec4(1.0);
}
