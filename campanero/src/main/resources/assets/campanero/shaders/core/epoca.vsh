#version 150

// Los edificios y las ruinas de cada época: una pieza entera, puesta en su lugar.
in vec3 Position;
in vec2 UV0;
in vec3 Normal;
in vec4 Hueso;
in vec4 Peso;

uniform mat4 ProjMat;
uniform mat4 Pieza;

out vec2 uv;
out vec3 nor;
out vec3 ver;
out vec3 sitio;

void main() {
    vec4 q = Pieza * vec4(Position, 1.0);
    gl_Position = ProjMat * q;
    nor = mat3(Pieza) * Normal;
    ver = q.xyz;
    uv = UV0;
    sitio = vec3(Position.x, 1.5 - Position.y, Position.z);
}
