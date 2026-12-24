#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D GrandeSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 GrandeSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 p = 0.75 / InSize;
    vec3 c = texture(InSampler, texCoord + p * vec2(-2.0, 0.0)).rgb + texture(InSampler, texCoord + p * vec2(2.0, 0.0)).rgb;
    c += texture(InSampler, texCoord + p * vec2(0.0, -2.0)).rgb + texture(InSampler, texCoord + p * vec2(0.0, 2.0)).rgb;
    c += 2.0 * (texture(InSampler, texCoord + p * vec2(-1.0, 1.0)).rgb + texture(InSampler, texCoord + p * vec2(1.0, 1.0)).rgb);
    c += 2.0 * (texture(InSampler, texCoord + p * vec2(-1.0, -1.0)).rgb + texture(InSampler, texCoord + p * vec2(1.0, -1.0)).rgb);
    vec3 r = texture(GrandeSampler, texCoord).rgb * 0.66 + c / 12.0 * 0.94;
    // donde hay mucha luz junta (un lago de lava) se llena sin perder su color: si no, acaba en blanco
    float m = max(r.r, max(r.g, r.b));
    r *= m > 0.7 ? (0.7 + 0.3 * (1.0 - exp(-(m - 0.7) / 0.3))) / m : 1.0;
    fragColor = vec4(r, 1.0);
}
