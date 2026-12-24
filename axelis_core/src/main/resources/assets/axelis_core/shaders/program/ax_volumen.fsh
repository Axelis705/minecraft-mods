#version 150

// (Ultra) La luz que se ve en el aire: desde el ojo se camina hacia cada punto preguntando si ahí da el sol. Entre los árboles o por
// una ventana quedan los rayos. (r = cuánta luz, g = distancia, para difuminar sin cruzar bordes)
uniform sampler2D DiffuseSampler;
uniform sampler2D Fondo;
uniform sampler2DShadow MapaSombra;
uniform mat4 InvMat;
uniform mat4 SombraMat;
uniform vec3 SolDir;
in vec2 uv;
out vec4 fragColor;

void main() {
    vec4 p = InvMat * vec4(vec3(uv, texture(Fondo, uv).r) * 2.0 - 1.0, 1.0);
    vec3 v = p.xyz / p.w;
    float lejos = length(v);
    vec3 mira = v / max(lejos, 0.001);
    float hasta = min(lejos, 72.0);
    const int N = 24;
    float ruido = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float suma = 0.0, antes = 0.0;
    for (int i = 0; i < N; i++) {
        // más pasos cerca que lejos
        float k = (float(i) + ruido) / float(N);
        float d = hasta * k * k;
        float largo = hasta * (float(i) + 1.0) * (float(i) + 1.0) / float(N * N) - antes;
        antes += largo;
        vec3 q = (SombraMat * vec4(mira * d, 1.0)).xyz;
        float r = length(q.xy);
        float s = 1.0;
        if (r < 0.98) {
            q.xy /= r * 0.88 + 0.12;
            q = q * 0.5 + 0.5;
            s = texture(MapaSombra, vec3(q.xy, q.z - 0.0008));
        }
        suma += s * largo;
    }
    float haciaSol = max(dot(mira, SolDir), 0.0);
    // se nota mirando hacia el sol; de espaldas casi nada (si no, todo se ve lavado)
    float fase = 0.03 + 0.55 * pow(haciaSol, 3.0) + 0.42 * pow(haciaSol, 14.0);
    // cuánto aire iluminado hay en el camino; contra el cielo abierto cuenta menos: ahí no hay sombras con qué comparar
    float luz = (1.0 - exp(-suma * 0.026)) * fase * (texture(Fondo, uv).r >= 1.0 ? 0.35 : 1.0);
    fragColor = vec4(clamp(luz, 0.0, 1.0), clamp(lejos / 100.0, 0.0, 1.0), 0.0, 1.0);
}
