package com.coleccionista.mapa;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Amuebla un cuarto del hotel con reglas que no se pueden romper:
 * <ul>
 * <li>nada frente a la puerta (la casilla de adentro, sus vecinas y la siguiente hacia adentro quedan libres);</li>
 * <li>los muebles de piso, contra una pared y mirando al cuarto; las camas con la cabecera en la pared y los pies adentro (las dos
 * mitades); los muebles altos con su mitad de abajo y la de arriba;</li>
 * <li>lo que va encima (una lámpara, una tetera), solo encima de un mueble que lo sostiene;</li>
 * <li>lo de pared, en una casilla con pared firme atrás; lo del techo, en el techo.</li>
 * </ul>
 * Si algo no cabe, no se pone (mejor un cuarto con menos muebles que uno roto).
 */
final class Amueblar {
    private static final String C = "coleccionista:";
    private final Plano p;
    private final HotelPisos.Cuarto c;
    private final int y0;
    private final Random r;
    private final Set<Long> libreSiempre = new HashSet<>();
    /** Las casillas de piso (x, z) junto a una pared, con hacia dónde está la pared. */
    private final List<int[]> orillas = new ArrayList<>();
    /** Los muebles donde se puede poner algo encima (x, z). */
    private final List<int[]> soportes = new ArrayList<>();

    Amueblar(Plano p, HotelPisos.Cuarto c, int y0, Random r) {
        this.p = p;
        this.c = c;
        this.y0 = y0;
        this.r = r;
        int[] in = c.adentro();
        int dx = in[0] - c.px, dz = in[1] - c.pz;
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                libreSiempre.add(Plano.key(in[0] + a, 0, in[1] + b));
            }
        }
        libreSiempre.add(Plano.key(in[0] + dx, 0, in[1] + dz));
        libreSiempre.add(Plano.key(in[0] + dx * 2, 0, in[1] + dz * 2));
        for (int x = c.x0; x <= c.x1; x++) {
            for (int z = c.z0; z <= c.z1; z++) {
                for (int i = 0; i < 4; i++) {
                    if (HotelPisos.pared(p, x + HotelPisos.DIR[i][0], y0 + 1, z + HotelPisos.DIR[i][1])
                            && HotelPisos.pared(p, x + HotelPisos.DIR[i][0], y0 + 2, z + HotelPisos.DIR[i][1])) {
                        orillas.add(new int[] {x, z, i});
                    }
                }
            }
        }
        java.util.Collections.shuffle(orillas, r);
    }

    private boolean libre(int x, int z) {
        return c.dentro(x, z) && !libreSiempre.contains(Plano.key(x, 0, z)) && "air".equals(p.get(x, y0 + 1, z));
    }

    private void poner(int x, int y, int z, String s) {
        p.set(x, y, z, s);
        HotelPisos.muebles++;
    }

    // ------------------------------------------------------------------ las piezas

    /** Una cama: cabecera contra la pared, los pies hacia adentro. */
    boolean cama(String id) {
        for (int[] o : orillas) {
            int x = o[0], z = o[1], d = o[2];
            int fx = x - HotelPisos.DIR[d][0], fz = z - HotelPisos.DIR[d][1];
            if (libre(x, z) && libre(fx, fz) && "air".equals(p.get(x, y0 + 2, z)) && "air".equals(p.get(fx, y0 + 2, fz))) {
                String f = HotelPisos.NOMBRE[d];
                poner(fx, y0 + 1, fz, C + id + "[facing=" + f + ",part=foot]");
                poner(x, y0 + 1, z, C + id + "[facing=" + f + ",part=head]");
                return true;
            }
        }
        return false;
    }

    /** Un mueble de piso contra la pared, mirando al cuarto. {@code soporte}: si se le puede poner algo encima. */
    boolean piso(String id, boolean soporte) {
        for (int[] o : orillas) {
            if (libre(o[0], o[1]) && "air".equals(p.get(o[0], y0 + 2, o[1]))) {
                poner(o[0], y0 + 1, o[1], C + id + "[facing=" + HotelPisos.NOMBRE[HotelPisos.opuesto(o[2])] + "]");
                if (soporte) {
                    soportes.add(new int[] {o[0], o[1], o[2]});
                }
                return true;
            }
        }
        return false;
    }

    /** Un bloque entero contra la pared (un archivero, un estante), de {@code alto} bloques. */
    boolean bloque(String id, int alto) {
        for (int[] o : orillas) {
            boolean ok = libre(o[0], o[1]);
            for (int y = 1; y <= alto && ok; y++) {
                ok = "air".equals(p.get(o[0], y0 + y, o[1]));
            }
            if (ok) {
                for (int y = 1; y <= alto; y++) {
                    poner(o[0], y0 + y, o[1], C + id);
                }
                return true;
            }
        }
        return false;
    }

    /** Un mueble alto (dos bloques) contra la pared. */
    boolean alto(String id) {
        for (int[] o : orillas) {
            if (libre(o[0], o[1]) && "air".equals(p.get(o[0], y0 + 2, o[1])) && "air".equals(p.get(o[0], y0 + 3, o[1]))) {
                String f = HotelPisos.NOMBRE[HotelPisos.opuesto(o[2])];
                poner(o[0], y0 + 1, o[1], C + id + "[facing=" + f + ",half=lower]");
                poner(o[0], y0 + 2, o[1], C + id + "[facing=" + f + ",half=upper]");
                return true;
            }
        }
        return false;
    }

    /** Algo encima de un mueble que lo sostiene (una lámpara en el buró, una tetera en la mesa). */
    boolean encima(String id) {
        for (int[] s : soportes) {
            if ("air".equals(p.get(s[0], y0 + 2, s[1]))) {
                poner(s[0], y0 + 2, s[1], C + id + "[facing=" + HotelPisos.NOMBRE[HotelPisos.opuesto(s[2])] + "]");
                return true;
            }
        }
        return false;
    }

    /** Algo colgado en la pared, a la altura {@code dy} (1 a 3 sobre el piso), en una casilla libre a esa altura. */
    boolean pared(String id, int dy) {
        for (int[] o : orillas) {
            int x = o[0], z = o[1], d = o[2];
            if (!HotelPisos.pared(p, x + HotelPisos.DIR[d][0], y0 + dy, z + HotelPisos.DIR[d][1]) || !"air".equals(p.get(x, y0 + dy, z))
                    || libreSiempre.contains(Plano.key(x, 0, z)) && dy == 1) {
                continue;
            }
            // (si abajo hay un mueble alto, su mitad de arriba ya ocupa esa casilla: lo revisa el "air")
            poner(x, y0 + dy, z, C + id + "[facing=" + HotelPisos.NOMBRE[HotelPisos.opuesto(d)] + "]");
            return true;
        }
        return false;
    }

    /** Una mancha o papeles en el piso (no estorban), en cualquier casilla libre. */
    boolean suelo(String id) {
        for (int i = 0; i < 20; i++) {
            int x = c.x0 + r.nextInt(c.x1 - c.x0 + 1), z = c.z0 + r.nextInt(c.z1 - c.z0 + 1);
            if (libre(x, z)) {
                poner(x, y0 + 1, z, C + id + "[facing=" + HotelPisos.NOMBRE[r.nextInt(4)] + "]");
                return true;
            }
        }
        return false;
    }

    /** La lámpara del techo, al centro. */
    void techo(String id, boolean falla) {
        int x = (c.x0 + c.x1) / 2, z = (c.z0 + c.z1) / 2;
        if ("air".equals(p.get(x, y0 + 4, z))) {
            poner(x, y0 + 4, z, C + id + "[facing=north,encendida=true,falla=" + falla + "]");
        }
    }

    /** Una telaraña en una esquina de arriba. */
    void telarana() {
        int[][] esq = {{c.x0, c.z0}, {c.x1, c.z0}, {c.x0, c.z1}, {c.x1, c.z1}};
        int[] e = esq[r.nextInt(4)];
        if ("air".equals(p.get(e[0], y0 + 4, e[1]))) {
            poner(e[0], y0 + 4, e[1], C + "telarana");
        }
    }

    // ------------------------------------------------------------------ cada tipo de cuarto

    void todo() {
        boolean falla = r.nextInt(6) == 0;
        String lampara = switch (c.tipo) {
            case "quemado" -> "farol";
            case "bano", "lavanderia", "cocina", "enfermeria", "bodega", "oficina", "archivo", "spa" -> "lampara_tubo";
            default -> "plafon";
        };
        techo(lampara, falla);
        switch (c.tipo) {
            case "habitacion" -> {
                cama("cama_antigua");
                // (la lámpara en el buró, de un bloque completo: encima del cajón de 9 px se veía flotando)
                piso("cajon", false);
                if (piso("buro", true)) {
                    encima("lampara_mesa");
                }
                alto("ropero");
                piso("silla", false);
                piso("maleta", false);
                pared(retrato(), 2);
                pared("espejo", 2);
                suelo("mancha");
            }
            case "suite" -> {
                cama("cama_antigua");
                cama("cama_antigua");
                // (la lámpara en el buró, de un bloque completo: encima del cajón de 9 px se veía flotando)
                piso("cajon", false);
                if (piso("buro", true)) {
                    encima("lampara_mesa");
                }
                alto("sillon");
                alto("planta");
                alto("reloj_pie");
                pared(retrato(), 2);
                pared(retrato(), 2);
            }
            case "bano" -> {
                piso("tina", false);
                piso("retrete", false);
                pared("lavabo", 1);
                pared("espejo", 2);
                suelo("mancha");
            }
            case "spa" -> {
                piso("tina", false);
                piso("tina", false);
                alto("planta");
                // (un mueble de toallas que se abre: en todos los pisos debe haber dónde buscar comida)
                piso("buro", false);
                pared("lavabo", 1);
                pared("espejo", 2);
            }
            case "oficina" -> {
                if (piso("mesa", true)) {
                    encima("lampara_mesa");
                }
                piso("silla", false);
                bloque("archivero", 2);
                bloque("estante_archivo", 2);
                pared("reloj", 3);
                piso("caja_carton", false);
                suelo("papeles");
                suelo("papeles");
            }
            case "archivo" -> {
                bloque("estante_archivo", 2);
                bloque("estante_archivo", 2);
                bloque("archivero", 2);
                bloque("archivero", 2);
                suelo("papeles");
                suelo("papeles");
            }
            case "maletas" -> {
                piso("maleta", false);
                piso("maleta", false);
                piso("maleta", false);
                alto("ropero");
                piso("barril", false);
                suelo("mancha");
            }
            case "bodega" -> {
                piso("barril", false);
                piso("barril", false);
                piso("maleta", false);
                piso("cajon", false);
                if (piso("caja_madera", true)) {
                    encima("botella");
                }
                bloque("estante_archivo", 2);
                suelo("papeles");
            }
            case "lavanderia" -> {
                piso("maquina_coser", false);
                piso("barril", false);
                piso("barril", false);
                if (piso("mesa", true)) {
                    encima("botella");
                }
                suelo("charco");
            }
            case "cocina" -> {
                if (piso("mesa", true)) {
                    encima("tetera");
                }
                piso("silla", false);
                piso("silla", false);
                piso("barril", false);
                piso("cajon", false);
                if (piso("caja_madera", true)) {
                    encima("botella");
                }
                suelo("mancha");
            }
            case "comedor" -> {
                if (piso("mesa", true)) {
                    encima("tetera");
                }
                piso("mesa", false);
                piso("silla", false);
                piso("silla", false);
                piso("silla", false);
                alto("candelabro");
                pared(retrato(), 2);
            }
            case "salon" -> {
                alto("piano_pared");
                alto("sillon");
                alto("sillon");
                alto("candelabro");
                piso("mesa", false);
                piso("buro", false);
                pared(retrato(), 2);
            }
            case "quemado" -> {
                cama("cama_antigua");
                piso("brasas", false);
                piso("brasas", false);
                alto("maniqui");
                suelo("mancha");
                suelo("papeles");
            }
            case "inundado" -> {
                suelo("charco");
                suelo("charco");
                piso("barril", false);
                piso("maleta", false);
                cama("cama_antigua");
            }
            case "biblioteca" -> {
                bloque("estante_archivo", 3);
                bloque("estante_archivo", 3);
                bloque("estante_archivo", 3);
                if (piso("mesa", true)) {
                    encima("lampara_mesa");
                }
                piso("silla", false);
                piso("globo", false);
                alto("telescopio");
                piso("caja_carton", false);
            }
            case "enfermeria" -> {
                piso("camilla", false);
                piso("camilla", false);
                piso("silla_ruedas", false);
                piso("cajon", false);
                if (piso("mesa", true)) {
                    encima("botella");
                }
                pared("lavabo", 1);
            }
            case "juguetes" -> {
                piso("caballito", false);
                piso("cuna", false);
                alto("soldadito");
                piso("caja_juguete", false);
                piso("muneca", false);
                piso("tambor", false);
                suelo("trompo");
            }
            default -> {
            }
        }
        if (r.nextInt(3) == 0) {
            telarana();
        }
    }

    private String retrato() {
        return new String[] {"retrato_dama", "retrato_caballero", "retrato_nina"}[r.nextInt(3)];
    }
}
