#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 p = 1.0 / InSize;
    vec3 c = texture(InSampler, texCoord).rgb * 4.0;
    c += texture(InSampler, texCoord + p * vec2(-1.0, -1.0)).rgb + texture(InSampler, texCoord + p * vec2(1.0, -1.0)).rgb;
    c += texture(InSampler, texCoord + p * vec2(-1.0, 1.0)).rgb + texture(InSampler, texCoord + p * vec2(1.0, 1.0)).rgb;
    fragColor = vec4(c / 8.0, 1.0);
}
