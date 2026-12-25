#version 150

// Un cuadro que tapa toda la pantalla, para los pasos de la calidad ultra.
in vec3 Position;
out vec2 uv;

void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    uv = Position.xy * 0.5 + 0.5;
}
