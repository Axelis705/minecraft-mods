#version 150

// Los rincones reciben menos luz: se mira cuánto tapan las cosas de alrededor. (r = luz que queda, g = distancia para difuminar)
uniform sampler2D DiffuseSampler;
uniform sampler2D Fondo;
uniform mat4 InvMat;
uniform vec2 OutSize;
uniform float Fuerza;
in vec2 uv;
out vec4 fragColor;

vec3 lugar(vec2 s) {
    vec4 p = InvMat * vec4(vec3(s, texture(Fondo, s).r) * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

void main() {
    float z = texture(Fondo, uv).r;
    if (z >= 1.0) {
        fragColor = vec4(1.0);
        return;
    }
    vec3 p = lugar(uv);
    float lejos = length(p);
    vec2 px = 1.0 / OutSize;
    // la cara a la que pertenece: se toma el vecino más parecido de cada lado
    vec3 der = lugar(uv + vec2(px.x, 0.0)) - p, izq = p - lugar(uv - vec2(px.x, 0.0));
    vec3 arr = lugar(uv + vec2(0.0, px.y)) - p, aba = p - lugar(uv - vec2(0.0, px.y));
    vec3 n = normalize(cross(dot(der, der) < dot(izq, izq) ? der : izq, dot(arr, arr) < dot(aba, aba) ? arr : aba));
    if (dot(n, p) > 0.0) {
        n = -n;
    }
    float ruido = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float radio = 0.9;
    float enPantalla = clamp(radio / lejos * 0.75, 4.0 * px.y, 0.16);
    float tapa = 0.0;
    const int N = 12;
    for (int i = 0; i < N; i++) {
        float a = (float(i) + ruido) * 2.3999632;
        float r = sqrt((float(i) + 0.5) / float(N)) * enPantalla;
        vec2 s = uv + vec2(cos(a) * OutSize.y / OutSize.x, sin(a)) * r;
        vec3 v = lugar(s) - p;
        float d2 = dot(v, v);
        tapa += max(dot(v, n) - 0.015 * lejos * 0.2 - 0.02, 0.0) / (d2 + 0.03) * smoothstep(radio * radio * 2.2, 0.0, d2);
    }
    float queda = clamp(1.0 - tapa * 2.1 / float(N) * Fuerza, 0.0, 1.0);
    queda = mix(queda, 1.0, smoothstep(40.0, 90.0, lejos));
    fragColor = vec4(queda, clamp(lejos / 100.0, 0.0, 1.0), 0.0, 1.0);
}
