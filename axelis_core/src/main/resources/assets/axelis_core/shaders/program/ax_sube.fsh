#version 150

// Sube un nivel difuminando, y le suma lo que ya había en ese nivel.
uniform sampler2D DiffuseSampler;
uniform sampler2D Grande;
uniform vec2 InSize;
uniform float Mezcla;
in vec2 uv;
out vec4 fragColor;

void main() {
    vec2 p = 0.75 / InSize;
    vec3 c = texture(DiffuseSampler, uv + p * vec2(-2.0, 0.0)).rgb + texture(DiffuseSampler, uv + p * vec2(2.0, 0.0)).rgb;
    c += texture(DiffuseSampler, uv + p * vec2(0.0, -2.0)).rgb + texture(DiffuseSampler, uv + p * vec2(0.0, 2.0)).rgb;
    c += 2.0 * (texture(DiffuseSampler, uv + p * vec2(-1.0, 1.0)).rgb + texture(DiffuseSampler, uv + p * vec2(1.0, 1.0)).rgb);
    c += 2.0 * (texture(DiffuseSampler, uv + p * vec2(-1.0, -1.0)).rgb + texture(DiffuseSampler, uv + p * vec2(1.0, -1.0)).rgb);
    fragColor = vec4(texture(Grande, uv).rgb * (1.0 - Mezcla * 0.45) + c / 12.0 * Mezcla * 1.25, 1.0);
}
