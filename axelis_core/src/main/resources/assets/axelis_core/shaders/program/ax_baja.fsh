#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 InSize;
in vec2 uv;
out vec4 fragColor;

void main() {
    vec2 p = 1.0 / InSize;
    vec3 c = texture(DiffuseSampler, uv).rgb * 4.0;
    c += texture(DiffuseSampler, uv + p * vec2(-1.0, -1.0)).rgb + texture(DiffuseSampler, uv + p * vec2(1.0, -1.0)).rgb;
    c += texture(DiffuseSampler, uv + p * vec2(-1.0, 1.0)).rgb + texture(DiffuseSampler, uv + p * vec2(1.0, 1.0)).rgb;
    fragColor = vec4(c / 8.0, 1.0);
}
