#version 150

// El tiempo se detiene: una esfera crece desde la campana y todo lo que toca pierde el color, menos el oro y el fuego.
uniform sampler2D Escena;
uniform sampler2D Profundo;
uniform mat4 Inversa;
uniform vec3 Centro;
uniform float Radio;
uniform float Fuerza;

in vec2 uv;
out vec4 fragColor;

/** Qué tan lejos de la campana está lo que se ve ahí (el cielo cuenta como si estuviera a 150 bloques). */
float lejos(vec2 q) {
    float z = texture(Profundo, q).r;
    vec4 p = Inversa * vec4(vec3(q, z) * 2.0 - 1.0, 1.0);
    vec3 w = p.xyz / p.w;
    return z > 0.99999 ? 150.0 : min(150.0, distance(w, Centro));
}

void main() {
    float d = lejos(uv);
    float orilla = exp(-abs(d - Radio) * 0.55);
    vec2 tira = (uv - 0.5) * orilla * 0.035 * Fuerza;
    vec3 c = vec3(texture(Escena, uv - tira).r, texture(Escena, uv - tira * 1.35).g, texture(Escena, uv - tira * 1.7).b);
    float dentro = smoothstep(Radio, Radio - 2.5, d) * Fuerza;
    float l = dot(c, vec3(0.30, 0.56, 0.14));
    // lo cálido y brillante conserva su color: solo se ve el oro en un mundo de plata
    float calor = smoothstep(0.10, 0.34, c.r - c.b) * smoothstep(0.35, 0.75, c.r);
    calor = max(calor, smoothstep(0.80, 0.97, l));
    vec3 plata = mix(vec3(0.05, 0.07, 0.13), vec3(0.80, 0.88, 1.0), pow(l, 0.92));
    vec3 o = mix(plata, c * vec3(1.12, 1.02, 0.9), calor);
    float v = length(uv - 0.5);
    o *= 1.0 - 0.55 * smoothstep(0.35, 0.85, v);
    o = mix(c, o, dentro);
    o += (vec3(1.0, 0.78, 0.42) * exp(-abs(d - Radio) * 2.2) * 1.1 + vec3(0.5, 0.66, 1.0) * orilla * 0.28) * step(0.01, Fuerza) * smoothstep(170.0, 110.0, Radio);
    fragColor = vec4(o, 1.0);
}
