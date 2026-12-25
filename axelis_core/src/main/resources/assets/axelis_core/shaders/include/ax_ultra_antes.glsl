// (Hasta 1.21.1) Los números que usan los shaders de la calidad ultra. Va después de ax_luz.glsl.
#define DIBUJOS_PEGADOS
uniform sampler2D Ruido;
uniform sampler2D Escena;
uniform sampler2D Fondo;
uniform mat4 PasadaMat;
uniform mat4 PasadaInv;
uniform vec3 SolReal;
uniform vec3 Mundo;
uniform vec3 TinteCielo;
uniform float Dim;
uniform float Nubes;
uniform float AireFuerza;
uniform float Ojo;
uniform float EnAgua;
uniform float Lluvia;
uniform float Tiempo;
uniform vec3 Camara;

vec3 desdePasada(vec2 s, float z) {
    vec4 p = PasadaInv * vec4(vec3(s, z) * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

bool esCielo(float z) {
    return z >= 1.0;
}

bool tapadoPor(float z, vec4 c) {
    return z < c.z / c.w * 0.5 + 0.5;
}
