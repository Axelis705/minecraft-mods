#version 150

// Una huella en el mapa de destrozos: las esquinas ya vienen en medidas del mapa (-1 a 1).
in vec3 Position;
in vec2 UV0;
in vec4 Color;
out vec2 uv;
out vec4 tinte;

void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    uv = UV0;
    tinte = Color;
}
