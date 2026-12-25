#version 150

// Lo que va a resplandecer: lo que da luz (el terreno lo deja escrito en la transparencia) y lo muy claro.
uniform sampler2D DiffuseSampler;
uniform sampler2D Fondo;
uniform vec2 InSize;
uniform float Umbral;
uniform float DeBloques;
in vec2 uv;
out vec4 fragColor;

vec3 toma(vec2 s) {
    vec4 c = texture(DiffuseSampler, s);
    float cielo = step(1.0, texture(Fondo, s).r);
    float propio = (1.0 - clamp(c.a, 0.0, 1.0)) * (1.0 - cielo * (DeBloques > 1.5 ? 0.0 : 1.0)) * min(DeBloques, 1.0);
    float claro = dot(c.rgb, vec3(0.45, 0.45, 0.10)) * 0.75 + max(c.r, c.g) * 0.25;
    float extra = max(claro - Umbral, 0.0) / max(1.0 - Umbral, 0.05) * mix(0.35, 0.25, cielo);
    return c.rgb * clamp(propio * 2.2 + extra, 0.0, 1.0);
}

void main() {
    vec2 p = 1.0 / InSize;
    fragColor = vec4((toma(uv + p * vec2(-1.0, -1.0)) + toma(uv + p * vec2(1.0, -1.0)) + toma(uv + p * vec2(-1.0, 1.0))
            + toma(uv + p * vec2(1.0, 1.0))) * 0.25, 1.0);
}
