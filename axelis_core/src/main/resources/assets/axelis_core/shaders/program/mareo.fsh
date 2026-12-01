#version 150

// Axelis Core: mareo (ver doble, borroso y ondulado). Fuerza de 0 a 1; Time va de 0 a 1 cada segundo.
uniform sampler2D DiffuseSampler;

in vec2 texCoord;
in vec2 oneTexel;

uniform vec2 InSize;
uniform float Time;
uniform float Fuerza;

out vec4 fragColor;

const float TAU = 6.2831853;

void main() {
    float f = Fuerza;
    vec2 uv = texCoord;
    // ondas suaves
    uv.x += sin(uv.y * 7.0 + Time * TAU) * 0.004 * f;
    uv.y += sin(uv.x * 5.0 + Time * TAU * 2.0) * 0.003 * f;
    // ver doble: una copia corrida que va y viene
    vec2 d = vec2(sin(Time * TAU) * 0.010 + 0.007, cos(Time * TAU) * 0.006) * f;
    vec4 a = texture(DiffuseSampler, uv);
    vec4 b = texture(DiffuseSampler, uv + d);
    // borroso: promedio de vecinos
    float r = 1.0 + 3.0 * f;
    vec4 blur = (texture(DiffuseSampler, uv + oneTexel * vec2(2.0, 0.0) * r)
               + texture(DiffuseSampler, uv - oneTexel * vec2(2.0, 0.0) * r)
               + texture(DiffuseSampler, uv + oneTexel * vec2(0.0, 2.0) * r)
               + texture(DiffuseSampler, uv - oneTexel * vec2(0.0, 2.0) * r)) * 0.25;
    vec4 col = mix(a, blur, 0.35 * f);
    col = mix(col, b, 0.38 * f);
    // un poco más cálido
    col.rgb = mix(col.rgb, col.rgb * vec3(1.06, 0.98, 0.92), f);
    fragColor = vec4(col.rgb, 1.0);
}
