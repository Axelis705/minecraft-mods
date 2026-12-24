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
    vec3 r = texture(Grande, uv).rgb * (1.0 - Mezcla * 0.45) + c / 12.0 * Mezcla * 1.25;
    // donde hay mucha luz junta (un lago de lava) se llena sin perder su color: si no, acaba en blanco
    float m = max(r.r, max(r.g, r.b));
    r *= m > 0.7 ? (0.7 + 0.3 * (1.0 - exp(-(m - 0.7) / 0.3))) / m : 1.0;
    fragColor = vec4(r, 1.0);
}
