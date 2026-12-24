#version 150

// Difumina la oclusión sin cruzar los bordes de las cosas.
uniform sampler2D DiffuseSampler;
uniform vec2 InSize;
uniform vec2 Lado;
in vec2 uv;
out vec4 fragColor;

void main() {
    vec4 c = texture(DiffuseSampler, uv);
    float s = c.r, w = 1.0;
    for (int i = -3; i <= 3; i++) {
        if (i == 0) {
            continue;
        }
        vec4 o = texture(DiffuseSampler, uv + Lado * float(i) / InSize);
        float k = exp(-abs(o.g - c.g) * 90.0) * (1.0 - abs(float(i)) * 0.18);
        s += o.r * k;
        w += k;
    }
    fragColor = vec4(s / w, c.g, 0.0, 1.0);
}
