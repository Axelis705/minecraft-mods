// (Hasta 1.21.1) Lo que leen los pasos de pantalla de la calidad ultra.
uniform sampler2D Ruido;
uniform sampler2D Fondo;
uniform sampler2D Entrada;
uniform mat4 InvMat;
uniform vec3 SolReal;
uniform vec3 SolDir;
uniform vec3 SolColor;
uniform vec3 SolBrillo;
uniform vec3 Mundo;
uniform vec3 TinteCielo;
uniform vec3 NeblinaColor;
uniform float SombraFuerza;
uniform float Dim;
uniform float Nubes;
uniform float AireFuerza;
uniform float Ojo;
uniform float Lluvia;
uniform float Tiempo;
uniform float EnAgua;
uniform float Fase;
uniform float Pasos;      // cuántas muestras: 1 = todas (ver Ajuste.java)

vec3 desdePantalla(vec2 s, float z) {
    vec4 p = InvMat * vec4(vec3(s, z) * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

/* Hacia dónde mira ese punto de la pantalla. Es la diferencia entre dos puntos del mismo rayo: así no cuenta el vaivén de la cabeza al
   caminar (viene dentro de InvMat y mueve el ojo unos centímetros; al cielo, que está infinitamente lejos, no lo debe mover). */
vec3 miradaDe(vec2 s) {
    vec4 a = InvMat * vec4(s * 2.0 - 1.0, 1.0, 1.0), b = InvMat * vec4(s * 2.0 - 1.0, 0.0, 1.0);
    return normalize(a.xyz * b.w - b.xyz * a.w);
}

bool esCielo(float z) {
    return z >= 1.0;
}
