#version 150

// Criaturas, objetos en el suelo, cofres... con la misma luz que el terreno. También sirve para dibujarlas en el mapa de sombras.
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler1;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat4 VistaInv;
uniform int FogShape;
uniform float EnSombra;

out float distancia;
out vec4 tinte;
out vec4 golpe;
out vec2 uv;
out vec2 luz;
out vec3 rel;
out vec3 normal;

void main() {
    vec4 v = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * v;
    if (EnSombra > 0.5) {
        gl_Position.xy /= length(gl_Position.xy) * 0.88 + 0.12;
    }
    rel = (VistaInv * v).xyz;
    normal = mat3(VistaInv) * mat3(ModelViewMat) * Normal;
    distancia = FogShape == 0 ? length(rel) : max(length(rel.xz), abs(rel.y));
    tinte = Color;
    golpe = texelFetch(Sampler1, UV1, 0);
    uv = UV0;
    luz = clamp(vec2(UV2) / 256.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0));
}
