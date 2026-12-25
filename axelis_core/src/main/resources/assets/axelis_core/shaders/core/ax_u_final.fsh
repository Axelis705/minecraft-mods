#version 150

uniform sampler2D Entrada;
uniform sampler2D Brillo;
uniform sampler2D Rayos;
uniform vec3 SolPantalla;
uniform vec3 SolBrillo;
uniform float Tiempo;
uniform float Dim;
uniform float BrilloFuerza;
uniform float Exposicion;
uniform float Saturacion;
uniform float Contraste;
uniform vec3 Sombras;
uniform vec3 Luces;
uniform float Vineta;
#moj_import <axelis_core:ax_u_final.glsl>

in vec2 uv;
out vec4 fragColor;

void main() {
    fragColor = vec4(finalUltra(uv, BrilloFuerza, Exposicion, Saturacion, Contraste, Sombras, Luces, Vineta), 1.0);
}
