#version 330
#extension GL_ARB_separate_shader_objects : require

// (26.x) Los bloques que se dibujan sueltos (arena que cae, lo que lleva un enderman...).
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV2;

layout(location = 0) out float distEsfera;
layout(location = 1) out float distCilindro;
layout(location = 2) out vec4 tinte;
layout(location = 3) out vec2 uv;
layout(location = 4) out vec2 luz;
layout(location = 5) out vec3 rel;

void main() {
    vec3 pos = Position + ModelOffset;
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
    distEsfera = fog_spherical_distance(pos);
    distCilindro = fog_cylindrical_distance(pos);
    tinte = Color;
    uv = UV0;
    luz = clamp(vec2(UV2) / 256.0, vec2(0.0), vec2(15.0 / 16.0));
    rel = pos;
}
