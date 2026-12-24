#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Sampler0;

layout(location = 0) in vec2 uv;

void main() {
    ivec2 t = textureSize(Sampler0, 0);
    if (texelFetch(Sampler0, clamp(ivec2(uv * vec2(t)), ivec2(0), t - 1), 0).a < 0.35) {
        discard;
    }
}
