#version 330
#extension GL_ARB_separate_shader_objects : require

// (26.x) Criaturas, cofres y objetos con la misma luz que el terreno. Con OBJETO, los datos vienen en el orden de los objetos.
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
#if defined(OBJETO) || !defined(NO_OVERLAY)
layout(location = 3) in ivec2 UV1;
uniform sampler2D Sampler1;
#endif
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

layout(location = 0) out float distEsfera;
layout(location = 1) out float distCilindro;
layout(location = 2) out vec4 tinte;
layout(location = 3) out vec4 golpe;
layout(location = 4) out vec2 uv;
layout(location = 5) out vec2 luz;
layout(location = 6) out vec3 rel;
layout(location = 7) out vec3 normal;
#ifdef GLINT
layout(location = 8) out vec2 uvBrillo;
#endif

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    distEsfera = fog_spherical_distance(Position);
    distCilindro = fog_cylindrical_distance(Position);
    tinte = Color;
#if defined(OBJETO) || !defined(NO_OVERLAY)
    golpe = texelFetch(Sampler1, UV1, 0);
#else
    golpe = vec4(1.0);
#endif
    uv = UV0;
#ifdef APPLY_TEXTURE_MATRIX
    uv = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;
#endif
#ifdef GLINT
    uvBrillo = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;
#endif
    luz = clamp(vec2(UV2) / 256.0, vec2(0.0), vec2(15.0 / 16.0));
    rel = Position;
    normal = Normal;
}
