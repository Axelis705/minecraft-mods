#version 330
#extension GL_ARB_separate_shader_objects : require

// (26.x) Terreno con luz del sol: la luz se calcula por pixel en terreno.fsh y agua.fsh. Aquí se mueven las hojas, las plantas y las olas.
#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:terrainglobals.glsl>
#ifndef MULTIDRAW_TERRAIN
    #include <minecraft:chunksection.glsl>
#endif
#include <axelis_core:ax26_datos.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV2;
#ifdef MULTIDRAW_TERRAIN
layout(location = 4) in ivec3 ChunkPosition;
layout(location = 5) in float ChunkVisibility;
#endif

uniform sampler2D Mascara;

layout(location = 0) out float distEsfera;
layout(location = 1) out float distCilindro;
layout(location = 2) out vec4 tinte;
layout(location = 3) out vec2 uv;
layout(location = 4) out vec2 luz;
layout(location = 5) out vec3 rel;
layout(location = 6) flat out vec2 clase;
layout(location = 7) out float visible;

float ola(vec2 p, float t) {
    return sin(p.x * 0.9 + t * 1.6) * 0.5 + sin(p.y * 1.3 - t * 1.25 + p.x * 0.4) * 0.35 + sin((p.x + p.y) * 2.1 + t * 2.3) * 0.15;
}

void main() {
    vec3 pos = Position + (ChunkPosition - CameraBlockPos) + CameraOffset;
    // qué es: 1 hojas, 2 planta (o su mitad de abajo), 3 agua, 4 da luz, 5 mitad de arriba de una planta alta
    vec4 m = textureLod(Mascara, UV0, 0.0) * 255.0;
    int que = int(m.r + 0.5);
    vec3 mundo = pos + Camara;
    if (Ondas > 0.0 && (que == 1 || que == 2 || que == 5)) {
        float arriba = 1.0;
        if (que == 2) {
            arriba = m.b / 255.0;           // de la raíz a la punta: 0 abajo, 1 arriba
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
    distEsfera = fog_spherical_distance(pos);
    distCilindro = fog_cylindrical_distance(pos);
    tinte = Color;
    uv = UV0;
    luz = clamp(vec2(UV2) / 256.0, vec2(0.0), vec2(15.0 / 16.0));
    rel = pos;
    clase = m.rg;
    visible = mix(1.0, ChunkVisibility, clamp((length(pos) - 16.0) / 16.0, 0.0, 1.0));
}
