#version 330
#extension GL_ARB_separate_shader_objects : require

// (26.x) El acabado de los shaders propios: resplandor y color del estilo (la misma cuenta que program/ax_final.fsh).
uniform sampler2D InSampler;
uniform sampler2D BrilloSampler;

layout(std140) uniform FinalConfig {
    vec3 Sombras;
    float BrilloFuerza;
    vec3 Luces;
    float Exposicion;
    float Saturacion;
    float Contraste;
    float Vineta;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec4 todo = texture(InSampler, texCoord);
    vec3 c = todo.rgb;
    vec3 b = texture(BrilloSampler, texCoord).rgb * BrilloFuerza;
    c = (c + b * (1.0 - c * 0.55)) * Exposicion;
    c = mix(c, 0.82 + 0.18 * (1.0 - exp(-(c - 0.82) / 0.18)), step(0.82, c));
    float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(vec3(l), c, Saturacion);
    c *= mix(Sombras, Luces, smoothstep(0.05, 0.75, l));
    // (el contraste nunca apaga del todo un color: si no, lo rojo del Nether se queda en puro rojo y pierde el dibujo)
    c = max((c - 0.42) * Contraste + 0.42, c * 0.62);
    float rojo = smoothstep(0.34, 0.12, c.g / max(c.r, 0.001)) * smoothstep(0.38, 0.14, c.b / max(c.r, 0.001)) * smoothstep(0.10, 0.45, c.r);
    c = mix(c, vec3(c.r * 0.88, c.g + c.r * 0.075, c.b + c.r * 0.065), rojo);
    vec2 q = texCoord - 0.5;
    c *= 1.0 - Vineta * smoothstep(0.25, 0.85, length(q * vec2(1.1, 1.0)));
    fragColor = vec4(clamp(c, 0.0, 1.0), todo.a);
}
