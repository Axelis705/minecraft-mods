#version 330
#extension GL_ARB_separate_shader_objects : require

// (26.x) El mundo visto desde el sol: solo importa a qué distancia queda cada cosa.
#ifdef TERRENO
#include <minecraft:globals.glsl>
#ifndef MULTIDRAW_TERRAIN
    #include <minecraft:chunksection.glsl>
#endif
#endif
#ifdef BLOQUE
#include <minecraft:dynamictransforms.glsl>
#endif
#include <axelis_core:ax26_datos.glsl>

layout(location = 0) in vec3 Position;
layout(location = 2) in vec2 UV0;
#if defined(TERRENO) && defined(MULTIDRAW_TERRAIN)
layout(location = 4) in ivec3 ChunkPosition;
#endif

layout(location = 0) out vec2 uv;

void main() {
#ifdef TERRENO
    vec3 pos = Position + (ChunkPosition - CameraBlockPos) + CameraOffset;
#elif defined(BLOQUE)
    vec3 pos = Position + ModelOffset;
#else
    vec3 pos = Position;
#endif
    vec3 p = (SombraMat * vec4(pos, 1.0)).xyz;
    gl_Position = vec4(p.xy / encoge(p.xy), aCamara(p.z), 1.0);
    uv = UV0;
}
