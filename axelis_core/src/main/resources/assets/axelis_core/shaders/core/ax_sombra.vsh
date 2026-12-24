#version 150

// El mundo visto desde el sol: solo importa a qué distancia queda cada cosa.
in vec3 Position;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;

out vec2 uv;

void main() {
    vec4 p = ProjMat * ModelViewMat * vec4(Position + ChunkOffset, 1.0);
    p.xy /= length(p.xy) * 0.88 + 0.12;
    gl_Position = p;
    uv = UV0;
}
