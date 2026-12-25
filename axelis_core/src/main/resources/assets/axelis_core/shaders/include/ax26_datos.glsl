#ifndef AX26_DATOS_GLSL
#define AX26_DATOS_GLSL

// (26.x) Los números de este cuadro para todos los shaders propios (los escribe Mundo26.java, en este mismo orden).
layout(std140) uniform AxLuz {
    mat4 SombraMat;       // del mundo visto desde la cámara al mapa de sombras (x, y de -1 a 1; z de 0 a 1)
    mat4 InvMat;          // de la pantalla al mundo
    mat4 MiraMat;         // del mundo a la pantalla
    vec4 AxSol;           // hacia dónde está el sol; w: qué tan fuerte es
    vec4 AxSolColor;      // w: 0 patata, 1 media, 2 ultra
    vec4 AxAmbiente;      // w: cuánto del mapa mide un bloque
    vec4 AxBloque;        // w: un punto del mapa de sombras
    vec4 AxCamara;        // w: segundos
    vec4 AxCielo;         // w: lluvia
    vec4 AxSolBrillo;     // w: cuánto se ve la luz en el aire
    vec4 AxSolPantalla;   // x, y, si se ve; w: rayos
    vec4 AxNeblina;       // w: cuánta
    vec4 AxVarios;        // rincones, qué tan lejos se ve, cuánto es de día, cuánto se hunde el cielo
    vec4 AxMas;           // cámara bajo el agua, olas y viento, umbral del resplandor, exposición
    vec4 AxFinal;         // resplandor, saturación, contraste, viñeta
    vec4 AxSombras;
    vec4 AxLuces;
    mat4 PasadaMat;       // del mundo de ahora a la pantalla del cuadro anterior
    mat4 PasadaInv;
    vec4 AxSolReal;       // el sol de verdad, también de noche; w: 0 mundo normal, 1 Nether, 2 End, 3 otro
    vec4 AxMundo;         // dónde está la cámara; w: si hay nubes
    vec4 AxTinte;         // el azul de esta zona; w: si el aire lo pinta el Core
    vec4 AxOtros;         // fase de la luna, cuánto cielo ve la cámara, cuántas muestras (1 = todas)
};

#define SolDir AxSol.xyz
#define SombraFuerza AxSol.w
#define SolColor AxSolColor.rgb
#define Modo AxSolColor.w
#define AmbColor AxAmbiente.rgb
#define Escala AxAmbiente.w
#define BloqueColor AxBloque.rgb
#define Pixel AxBloque.w
#define Camara AxCamara.xyz
#define Tiempo AxCamara.w
#define CieloColor AxCielo.rgb
#define Lluvia AxCielo.w
#define EnAgua AxMas.x
#define Ondas AxMas.y
#define SolReal AxSolReal.xyz
#define Dim AxSolReal.w
#define Mundo AxMundo.xyz
#define Nubes AxMundo.w
#define TinteCielo AxTinte.rgb
#define AireFuerza AxTinte.w
#define Fase AxOtros.x
#define Ojo AxOtros.y
#define Pasos AxOtros.z
#define SolBrillo AxSolBrillo.rgb
#define SolPantalla AxSolPantalla.xyz
#define RayosFuerza AxSolPantalla.w
#define Neblina AxNeblina.w
#define NeblinaColor AxNeblina.rgb
#define OclusionFuerza AxVarios.x
#define Lejos AxVarios.y

bool esCielo(float z) {
    return z <= 0.0;
}

/* La distancia que guarda la pantalla, en la medida de la cámara (depende de la tarjeta de video). En 26.x 1 es cerca y 0 es el cielo. */
float aCamara(float z) {
#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    return z;
#else
    return z * 2.0 - 1.0;
#endif
}

float aGuardada(float z) {
#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    return z;
#else
    return z * 0.5 + 0.5;
#endif
}

vec3 desdePantalla(vec2 s, float z) {
    vec4 p = InvMat * vec4(s * 2.0 - 1.0, aCamara(max(z, 0.000002)), 1.0);
    return p.xyz / p.w;
}

/* Hacia dónde mira ese punto de la pantalla. Es la diferencia entre dos puntos del mismo rayo: así no cuenta el vaivén de la cabeza al
   caminar (viene dentro de InvMat y mueve el ojo unos centímetros; al cielo, que está infinitamente lejos, no lo debe mover). */
vec3 miradaDe(vec2 s) {
    vec4 a = InvMat * vec4(s * 2.0 - 1.0, aCamara(0.0001), 1.0), b = InvMat * vec4(s * 2.0 - 1.0, aCamara(0.5), 1.0);
    return normalize(a.xyz * b.w - b.xyz * a.w);
}

/* El mapa de sombras tiene más detalle cerca del jugador. */
float encoge(vec2 p) {
    return length(p) * 0.88 + 0.12;
}

bool tapadoPor(float z, vec4 c) {
    return z > aGuardada(c.z / c.w);
}

vec3 desdePasada(vec2 s, float z) {
    vec4 p = PasadaInv * vec4(s * 2.0 - 1.0, aCamara(max(z, 0.000002)), 1.0);
    return p.xyz / p.w;
}

float ruidoFino(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}

#endif
