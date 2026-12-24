#version 330
#extension GL_ARB_separate_shader_objects : require

// Difumina la oclusión sin cruzar los bordes de las cosas.
#ifdef LADO_X
#define LADO vec2(1.0, 0.0)
#else
#define LADO vec2(0.0, 1.0)
#endif

uniform sampler2D Entrada;

layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 fragColor;

void main() {
    vec4 c = texture(Entrada, uv);
    float s = c.r, w = 1.0;
    for (int i = -3; i <= 3; i++) {
        if (i == 0) {
            continue;
        }
        vec4 o = texture(Entrada, uv + LADO * float(i) / vec2(textureSize(Entrada, 0)));
        float k = exp(-abs(o.g - c.g) * 90.0) * (1.0 - abs(float(i)) * 0.18);
        s += o.r * k;
        w += k;
    }
    fragColor = vec4(s / w, c.g, 0.0, 1.0);
}
