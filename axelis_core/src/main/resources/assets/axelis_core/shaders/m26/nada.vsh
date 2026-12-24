#version 330
#extension GL_ARB_separate_shader_objects : require

// (26.x) Para lo que no debe verse en un paso (nombres, brillos y fuego en el mapa de sombras; la manchita bajo las criaturas).
void main() {
    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
}
