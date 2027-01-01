#version 150

// La escultura de Blender con sus huesos: cada punto sigue hasta a cuatro (por eso la tela y los codos se doblan suaves).
in vec3 Position;
in vec2 UV0;
in vec3 Normal;
in vec4 Hueso;
in vec4 Peso;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 Huesos[228];       // tres renglones por hueso

out vec2 uv;
out vec3 nor;
out vec3 ver;
out vec3 sitio;

void main() {
    vec4 a = vec4(0.0), b = vec4(0.0), c = vec4(0.0);
    for (int i = 0; i < 4; i++) {
        int h = int(Hueso[i] + 0.5) * 3;
        a += Huesos[h] * Peso[i];
        b += Huesos[h + 1] * Peso[i];
        c += Huesos[h + 2] * Peso[i];
    }
    vec4 p = vec4(Position, 1.0);
    vec4 q = ModelViewMat * vec4(dot(a, p), dot(b, p), dot(c, p), 1.0);
    gl_Position = ProjMat * q;
    nor = mat3(ModelViewMat) * vec3(dot(a.xyz, Normal), dot(b.xyz, Normal), dot(c.xyz, Normal));
    ver = q.xyz;
    uv = UV0;
    sitio = Position;
}
