#version 150

#moj_import <axelis_core:ax_luz.glsl>
#moj_import <axelis_core:ax_ultra_antes.glsl>
#moj_import <axelis_core:ax_cielo.glsl>
uniform sampler2D Sampler0;
#moj_import <axelis_core:ax_ultra.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat4 InvMat;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float Ondas;
uniform vec2 Pantalla;
uniform vec3 CieloColor;
uniform vec3 AguaTinte;
uniform float Reflejos;

in float distancia;
in vec4 tinte;
in vec2 uv;
in vec2 luz;
in vec3 rel;
in vec3 normal;
flat in vec2 clase;

out vec4 fragColor;

/* huella: cuántos bloques abarca un pixel. Las olas más chicas que eso se apagan: si no, a lo lejos salen rayas. */
vec2 cuesta(vec2 p, float t, float huella) {
    // la inclinación de varias olitas sumadas, cada una hacia un lado
    vec2 g = vec2(0.0);
    float a = 0.55, f = 0.9, giro = 0.6;
    for (int i = 0; i < 6; i++) {
        vec2 d = vec2(cos(giro), sin(giro));
        float w = dot(p, d) * f + t * (0.9 + 0.35 * float(i));
        g += d * cos(w + 0.6 * sin(dot(p, d.yx) * f * 0.7)) * a * f * 0.055 * (1.0 - smoothstep(0.5, 1.9, f * huella));
        a *= 0.72;
        f *= 1.62;
        giro += 2.4;
    }
    return g;
}

vec3 desdePantalla(vec2 s, float z) {
    vec4 p = InvMat * vec4(vec3(s, z) * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

/* Los destellos que hace el sol en el fondo al pasar por las olas. */
float destellos(vec2 p, float t) {
    vec2 q = p + 0.55 * vec2(sin(p.y * 1.3 + t * 0.9), sin(p.x * 1.1 - t * 0.75));
    float a = 1.0 - abs(sin(q.x * 1.55 + 0.8 * sin(q.y * 1.25 + t * 0.6)));
    float b = 1.0 - abs(sin((q.y * 0.86 - q.x * 0.5) * 1.75 + 0.8 * sin(q.x * 1.4 - t * 0.7)));
    float c = 1.0 - abs(sin((q.y * 0.86 + q.x * 0.5) * 1.75 + 0.8 * sin(q.x * 0.9 + t * 0.5)));
    return pow(a, 7.0) + pow(b, 7.0) + pow(c, 7.0);
}

/* (Ultra) Olitas chicas de más, para que el reflejo no sea un espejo. */
vec2 olitas(vec2 p, float t, float huella) {
    vec2 e = vec2(0.06, 0.0), g = vec2(0.0);
    vec2 a = p * 1.35 + vec2(t * 0.55, t * 0.32), b = p * 3.1 - vec2(t * 0.62, -t * 0.40);
    g += vec2(ruido2(a + e.xy) - ruido2(a - e.xy), ruido2(a + e.yx) - ruido2(a - e.yx)) * 0.30 * (1.0 - smoothstep(0.10, 0.45, huella));
    g += vec2(ruido2(b + e.xy) - ruido2(b - e.xy), ruido2(b + e.yx) - ruido2(b - e.yx)) * 0.16 * (1.0 - smoothstep(0.05, 0.22, huella));
    return g;
}

/* (Ultra) Lo que refleja el agua cuando no hay nada enfrente: el cielo con sus nubes, la nebulosa del End o el aire del Nether. */
vec3 cieloReflejado(vec3 r) {
    if (Dim < 0.5) {
        vec4 n = nubes(normalize(vec3(r.x, max(r.y, 0.02), r.z)), ruidoDePunto(), 12, false);
        return mix(FogColor.rgb, aireNormal(r) * n.a + n.rgb, AireFuerza);
    }
    return alrededor(r, FogColor.rgb, 1.0, FogColor.rgb);
}

vec3 cieloEn(vec3 r) {
    if (Modo > 1.5) {
        return cieloReflejado(r);
    }
    float h = clamp(r.y, 0.0, 1.0);
    return mix(FogColor.rgb, CieloColor, pow(h, 0.55));
}

void main() {
    vec4 tex = texture(Sampler0, uv) * ColorModulator;
    int que = int(clase.x + 0.5);
    vec3 n = normalize(normal);
    float sol;
    float niebla = clamp((distancia - FogStart) / max(FogEnd - FogStart, 0.001), 0.0, 1.0);
    niebla = niebla * niebla * (3.0 - 2.0 * niebla) * FogColor.a;
    if (que != 3) {
        if (Modo > 1.5) {
            fragColor = vidrioUltra(tex * tinte, n, luz, rel, caraDeMinecraft(n), niebla, FogColor.rgb);
            return;
        }
        // vidrio de color, hielo, miel...
        vec3 color = hombro(tex.rgb * tinte.rgb / mix(1.0, caraDeMinecraft(n), 0.55) * iluminar(rel, n, luz, 0.0, sol));
        fragColor = vec4(mix(color, FogColor.rgb, niebla), tex.a * tinte.a);
        return;
    }
    vec2 aqui = gl_FragCoord.xy / Pantalla;
    vec3 mira = normalize(rel), aire = Modo > 1.5 ? aireDe(mira, FogColor.rgb) : FogColor.rgb;
    vec3 on = n;
    float huella = max(length(dFdx(rel.xz)), length(dFdy(rel.xz)));
    if (abs(n.y) > 0.5) {
        vec2 g = cuesta(rel.xz + Camara.xz, Tiempo, huella) * Ondas * (1.0 + Lluvia * 0.8) / (1.0 + distancia * 0.035);
        if (Modo > 1.5) {
            g = g * 1.15 + olitas(rel.xz + Mundo.xz, Tiempo, huella) * Ondas * (1.0 + Lluvia) / (1.0 + distancia * 0.035);
        }
        on = normalize(vec3(-g.x, 1.0, -g.y)) * sign(n.y);
    }
    vec3 claridad = Modo > 1.5 ? luzUltra(rel, vec3(0.0, 1.0, 0.0), vec3(0.0, 1.0, 0.0), luz, 0.0, FogColor.rgb, sol) : iluminar(rel, vec3(0.0, 1.0, 0.0), luz, 0.0, sol);
    if (Modo < 0.5) {
        // patata: transparente como la de siempre, con el cielo y el sol reflejados
        float r0 = clamp(1.0 - max(dot(-mira, on), 0.0), 0.0, 1.0);
        float f0 = 0.04 + 0.96 * pow(r0, 5.0);
        vec3 rf = reflect(mira, on);
        rf.y = abs(rf.y);
        float g0 = dot(tinte.rgb, vec3(0.3, 0.5, 0.2));
        vec3 fondo = mix(vec3(g0), tinte.rgb, 0.6) * claridad * vec3(0.55, 0.92, 0.98);
        vec3 c0 = mix(fondo, mix(fondo, cieloEn(rf), smoothstep(0.3, 0.9, luz.y)), f0 * (1.0 - EnAgua));
        c0 += SolColor * pow(max(dot(rf, SolDir), 0.0), 320.0) * 2.0 * sol * (1.0 - EnAgua);
        fragColor = vec4(mix(hombro(c0), aire, niebla), mix(0.62, 0.95, f0));
        return;
    }
    // el fondo, visto a través del agua y un poco torcido por las olas
    vec2 torcido = aqui + on.xz * 0.045 / (1.0 + distancia * 0.05) * step(0.5, abs(n.y));
    float zf = texture(Fondo, torcido).r;
    if (zf < gl_FragCoord.z) {
        torcido = aqui;
        zf = texture(Fondo, aqui).r;
    }
    vec3 atras = texture(Escena, torcido).rgb;
    vec3 abajo = desdePantalla(torcido, zf);
    float grueso = length(abajo - rel);
    if (Modo > 1.5 && EnAgua < 0.5 && zf < 1.0) {
        atras += atras * SolColor * destellos((abajo + Camara).xz * 0.9 + (abajo.y + Camara.y) * vec2(0.63, 0.41), Tiempo) * sol * exp(-grueso * 0.16) * smoothstep(0.05, 0.6, grueso) * 1.5;
    }
    vec3 tono = tinte.rgb * AguaTinte;
    if (EnAgua > 0.5) {
        // desde abajo: la superficie se ve clara y torcida
        fragColor = vec4(mix(mix(atras, (Modo > 1.5 ? vec3(0.10, 0.42, 0.50) : tono) * claridad, 0.35), aire, niebla), 1.0);
        return;
    }
    vec3 pasa = exp(-grueso * vec3(0.30, 0.115, 0.095));
    float gris = dot(tono, vec3(0.3, 0.5, 0.2));
    vec3 cuerpo = mix(vec3(gris), tono, 0.55) * claridad * vec3(0.30, 0.66, 0.70);
    vec3 dentro = atras * mix(vec3(1.0), mix(vec3(gris), tono, 0.5) * 1.7, clamp(grueso * 0.35, 0.0, 0.6)) * pasa + cuerpo * (1.0 - pasa);
    // el reflejo: primero lo que hay en la pantalla; si no se encuentra, el cielo
    float roce = clamp(1.0 - max(dot(-mira, on), 0.0), 0.0, 1.0);
    float fresnel = 0.03 + 0.97 * pow(roce, 5.0);
    vec3 r = reflect(mira, on);
    r.y = abs(r.y);
    float abierto = Dim > 0.5 && Modo > 1.5 ? 1.0 : smoothstep(0.3, 0.9, luz.y);
    vec3 reflejo = mix(cuerpo * 0.5, cieloEn(r), abierto);
    if (Reflejos > 0.5) {
        bool fino = Reflejos > 1.5;
        float paso = (fino ? 0.18 : 0.35) * (1.0 + distancia * 0.02);
        vec3 p = rel;
        float ruido = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
        p += r * paso * ruido;
        for (int i = 0; i < 56; i++) {
            if (!fino && i >= 26) {
                break;
            }
            p += r * paso;
            paso *= fino ? 1.09 : 1.17;
            vec4 c = ProjMat * ModelViewMat * vec4(p, 1.0);
            if (c.w <= 0.0) {
                break;
            }
            vec3 s = c.xyz / c.w * 0.5 + 0.5;
            if (s.x < 0.0 || s.x > 1.0 || s.y < 0.0 || s.y > 1.0) {
                break;
            }
            float z = texture(Fondo, s.xy).r;
            if (z < s.z && z < 1.0) {
                float hueco = length(p) - length(desdePantalla(s.xy, z));
                if (hueco < paso * 2.2) {
                    if (fino) {
                        // se afina el punto exacto donde toca
                        vec3 a = p - r * paso, b = p;
                        for (int k = 0; k < 5; k++) {
                            vec3 m = (a + b) * 0.5;
                            vec4 cm = ProjMat * ModelViewMat * vec4(m, 1.0);
                            vec3 sm = cm.xyz / cm.w * 0.5 + 0.5;
                            if (texture(Fondo, sm.xy).r < sm.z) {
                                b = m;
                                s = sm;
                            } else {
                                a = m;
                            }
                        }
                    }
                    vec2 borde = smoothstep(vec2(0.0), vec2(0.12), s.xy) * smoothstep(vec2(0.0), vec2(0.12), 1.0 - s.xy);
                    reflejo = mix(reflejo, texture(Escena, s.xy).rgb, borde.x * borde.y);
                }
                break;
            }
        }
    }
    vec3 color = mix(dentro, reflejo, fresnel);
    // el camino de luz del sol sobre el agua
    // (a lo lejos las olas ya no se dibujan una por una: el reflejo del sol se abre lo que ellas lo abrirían)
    float liso = smoothstep(0.05, 0.6, huella), derecho = max(dot(r, SolDir), 0.0);
    float destello = pow(derecho, mix(520.0, 90.0, liso)) * mix(2.4, 0.9, liso) + pow(derecho, 60.0) * 0.18;
    vec3 chispa = SolColor * destello * sol;
    // la orilla, un poco de espuma muy suave
    float orilla = (1.0 - smoothstep(0.0, 0.28, grueso)) * step(0.5, n.y);
    color = mix(color, claridad * vec3(0.92, 0.97, 1.0), orilla * 0.28);
    color = hombro(color + chispa);
    float brillo = clamp(max(chispa.r, max(chispa.g, chispa.b)) * 0.7, 0.0, 0.8);
    fragColor = vec4(mix(color, aire, niebla), 1.0 - brillo * 0.0);
}
