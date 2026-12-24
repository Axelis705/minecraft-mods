#version 150

// Terreno con luz del sol: lo mismo que el terreno de Minecraft, pero la luz se calcula por pixel (ver ax_terreno.fsh).
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
uniform int FogShape;
uniform sampler2D Mascara;
uniform vec3 Camara;
uniform float Tiempo;
uniform float Lluvia;
uniform float Ondas;

out float distancia;
out vec4 tinte;
out vec2 uv;
out vec2 luz;
out vec3 rel;
out vec3 normal;
flat out vec2 clase;

float ola(vec2 p, float t) {
    return sin(p.x * 0.9 + t * 1.6) * 0.5 + sin(p.y * 1.3 - t * 1.25 + p.x * 0.4) * 0.35 + sin((p.x + p.y) * 2.1 + t * 2.3) * 0.15;
}

void main() {
    vec3 pos = Position + ChunkOffset;
    // qué es: 1 hojas, 2 planta (o su mitad de abajo), 3 agua, 4 da luz, 5 mitad de arriba de una planta alta
    vec4 m = textureLod(Mascara, UV0, 0.0) * 255.0;
    int que = int(m.r + 0.5);
    vec3 mundo = pos + Camara;
    if (Ondas > 0.0 && (que == 1 || que == 2 || que == 5)) {
        float arriba = 1.0;
        if (que == 2) {
            // de la raíz a la punta: 0 abajo, 1 arriba (la textura del dibujo va de arriba abajo)
            float filas = max(m.a, 1.0);
            float celda = fract(UV0.y * float(textureSize(Mascara, 0).y));
            arriba = clamp(1.0 - (m.b + celda) / filas, 0.0, 1.0);
        }
        float fuerza = (que == 1 ? 0.035 : 0.085) * (1.0 + Lluvia * 1.2) * Ondas * arriba * smoothstep(0.2, 0.7, float(UV2.y) / 240.0);
        float t = Tiempo * (1.0 + Lluvia * 0.6);
        vec2 v = vec2(sin(mundo.x * 0.35 + mundo.z * 0.21 + mundo.y * 0.3 + t * 1.7) + 0.6 * sin(mundo.z * 1.3 + t * 3.1),
                sin(mundo.z * 0.31 - mundo.x * 0.17 + mundo.y * 0.25 + t * 1.45) + 0.6 * sin(mundo.x * 1.1 - t * 2.7));
        pos.xz += v * fuerza;
    } else if (que == 3 && Ondas > 0.0) {
        float alto = fract(Position.y + 0.0005);
        if (alto > 0.05 && alto < 0.97) {
            pos.y += ola(mundo.xz, Tiempo) * 0.045 * Ondas - 0.02;
        }
    }
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
    distancia = FogShape == 0 ? length((ModelViewMat * vec4(pos, 1.0)).xyz) : max(length(pos.xz), abs(pos.y));
    tinte = Color;
    uv = UV0;
    luz = clamp(vec2(UV2) / 256.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0));
    rel = pos;
    normal = Normal;
    clase = vec2(m.r, m.g);
}
