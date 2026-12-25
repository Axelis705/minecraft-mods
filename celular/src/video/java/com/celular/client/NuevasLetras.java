package com.celular.client;

import com.axeliscore.video.client.Actor;
import com.axeliscore.video.client.Camarografo;
import com.axeliscore.video.client.Gestos;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Protagonista;
import com.celular.PhoneUse;
import net.minecraft.world.phys.Vec3;

import static com.celular.client.Nuevas.*;

/** Las tomas de las letras: N-01 (el árbol, el gancho), N-02 (agua), N-03 (lava), N-04 (suelo), N-05 (neón) y N-12 (el final). */
final class NuevasLetras {
    private NuevasLetras() {
    }

    /** El sitio de la toma que se está grabando: x, z, hacia dónde (se llena al preparar). */
    static final double[] AQUI = new double[3];

    /** Una cámara que va de un punto a otro, puestos respecto al sitio (enfrente, a la izquierda, arriba del suelo). */
    static Grabadora.Camara rel(double[] o0, double[] o1, double[] m0, double[] m1, float dura) {
        return s -> Grabadora.mover(al(AQUI, o0[0], o0[1], o0[2]), al(AQUI, o1[0], o1[1], o1[2]), al(AQUI, m0[0], m0[1], m0[2]),
                al(AQUI, m1[0], m1[1], m1[2]), dura).en(s);
    }

    static double[] p(double ad, double la, double alto) {
        return new double[]{ad, la, alto};
    }

    /** Prepara el sitio: lo copia a {@link #AQUI} y pone a P1 ahí (en tercera persona se ve). */
    static void aqui(double[] s) {
        t.add("aqui", 600, () -> {
            System.arraycopy(s, 0, AQUI, 0, 3);
            Protagonista.get().ponerEn(al(AQUI, 0, 0, 0), (float) AQUI[2]).exacto().mirarAdelante();
        });
    }

    /** Empieza la letra (sale del lugar que haya enfrente de la cámara). */
    static void letras(int lugar, double juntas, String lrc) {
        LetrasMundo.reset();
        LetrasMundo.forzar = lugar;
        LetrasMundo.juntas = juntas;
        cancion(lrc);
    }

    /** Luz invisible (como la de una película) en esos puntos del sitio: enfrente y a la izquierda. */
    static void luces(double[][] q) {
        for (double[] c : q) {
            Vec3 p = al(AQUI, c[0], c[1], 1);
            t.cmd("setblock " + (int) Math.floor(p.x) + " " + (y + 1) + " " + (int) Math.floor(p.z) + " minecraft:light[level=9]");
        }
    }

    /** Quita hojas, troncos y pasto alto en una caja del sitio (para que la cámara no quede adentro de un árbol). */
    static void despejar(double ad0, double ad1, double la, int alto) {
        t.add("despejar", 800, () -> {
            Vec3 a = al(AQUI, ad0, -la, 0), b = al(AQUI, ad1, la, 0);
            String caja = (int) Math.floor(Math.min(a.x, b.x)) + " " + y + " " + (int) Math.floor(Math.min(a.z, b.z)) + " " + (int) Math.floor(Math.max(a.x, b.x)) + " "
                    + (y + alto) + " " + (int) Math.floor(Math.max(a.z, b.z));
            for (String q : new String[]{"#minecraft:leaves", "#minecraft:logs", "minecraft:tall_grass", "minecraft:grass"}) {
                t.cmd("fill " + caja + " minecraft:air replace " + q);
            }
        });
    }

    static void todas() {
        n01();
        n02();
        n03();
        n04();
        n05();
        n12();
    }

    // ---------------------------------------------------------------- N-01 · el gancho: le da play y el árbol de enfrente se abre

    static final String[] SUBE = {"Sube", "la", "música"}, NO_PARES = {"no", "pares", "hoy"};

    static void n01() {
        if (!quiere("N-01")) {
            return;
        }
        // un árbol de frente en la arboleda de cerezos (a unos 9 bloques)
        double[] arbol = {501, -242, 270};
        t.add("buscar arbol", 6000, () -> mc().getSingleplayerServer().execute(() -> {
            double[] q = Lugares.arbol(501, -242, 24);
            System.arraycopy(q, 0, arbol, 0, 3);
            t.log("N-01 arbol " + q[0] + " " + q[1] + " " + q[2]);
        }));
        ab("N-01", "ABC", k -> {
            limpio(12300);
            ir(arbol, k == 2 ? -4 : 0);
            t.add("podar", 1500, () -> mc().getSingleplayerServer().execute(() -> poda(9)));
            aqui(arbol);
            despejar(-5, -1, 2.5, 4);
            t.add("celular", 1500, () -> {
                if (k == 2) {
                    ClientHooks.open(new PhoneScreen(0, "music"));
                } else {
                    AutoTest.myScreen(PhoneUse.HOME);
                    Protagonista.get().mirar(al(AQUI, 0.5, 0, 1.0));
                }
            });
        }, (k, n) -> {
            String lrc = dos(0.3, SUBE, NO_PARES);
            if (k == 2) {
                // C: primera persona; se ve la app de música, le da play, baja el celular y el árbol se abre
                return pantalla(n, 8).en(0F, () -> {
                    Raton.espera(0.55);
                    Raton.toca(Raton.cel(0.4, 158), 0.35);
                    Raton.haz(() -> letras(LetrasMundo.TERRENO, 0, dos(0.45, SUBE, NO_PARES)));
                    Raton.espera(0.12);
                    Raton.haz(() -> {
                        ClientHooks.open(null);
                        respira(AQUI[2], -4);
                    });
                });
            }
            Grabadora.Camara cam = k == 0
                    ? rel(p(-2.9, -0.6, 2.45), p(-2.5, -0.55, 2.4), p(9, 0.3, 2.1), p(9, 0.3, 2.2), 8F)
                    : rel(p(-2.6, 0.35, 1.25), p(-2.3, 0.3, 1.3), p(9, -0.2, 2.9), p(9, -0.2, 3.0), 8F);
            return libre(n, 8, cam, true).fov(46F)
                    .en((float) S, () -> {
                        AutoTest.myScreen(PhoneUse.MUSIC);
                        sonido(CLIC, al(AQUI, 0.3, 0, 1.2), 0.6F, 1.1F);
                    })
                    .en((float) S + 0.1F, () -> letras(LetrasMundo.TERRENO, 0, lrc))
                    .en((float) S + 0.5F, () -> Protagonista.get().mirar(al(AQUI, 9, 0, 2.6)));
        });
    }

    // ---------------------------------------------------------------- N-02 · del lago sale escurriendo "Déjate / llevar"

    static void n02() {
        double[] agua = Escenas.Donde.AGUA;
        ab("N-02", "AB", k -> {
            limpio(23800);
            ir(agua, 2);
            aqui(agua);
        }, (k, n) -> {
            String lrc = dos(0, new String[]{"Déjate"}, new String[]{"llevar"});
            if (k == 0) {
                return primera(n, 7).en(0F, () -> respira(AQUI[2], 2)).en((float) S, () -> letras(LetrasMundo.TERRENO, 0.3, lrc));
            }
            // B: desde el mismo lugar, viendo más a la izquierda y un poco más abajo, con la cámara más cerrada
            return primera(n, 7).fov(40F).en(0F, () -> respira(AQUI[2] - 28, 7)).en((float) S, () -> letras(LetrasMundo.TERRENO, 0.2, lrc));
        });
    }

    // ---------------------------------------------------------------- N-03 · en una cueva oscura, de la lava sale "Siente / el calor"

    static void bloque(double[] s, int ad, int la, int alto, String b) {
        double a = Math.toRadians(s[2]);
        int px = (int) Math.floor(s[0] + 0.5 - Math.sin(a) * ad - Math.cos(a) * la), pz = (int) Math.floor(s[1] + 0.5 + Math.cos(a) * ad - Math.sin(a) * la);
        t.cmd("setblock " + px + " " + (y + alto) + " " + pz + " minecraft:" + b);
    }

    /** Una poza de lava (como la de la toma C-19) dentro de una cueva cerrada: oscura, solo la alumbra la lava. */
    static void cueva(double[] s) {
        for (int ad = -3; ad <= 24; ad++) {
            for (int la = -14; la <= 14; la++) {
                boolean pared = ad == -3 || ad == 24 || Math.abs(la) == 14;
                int techo = 7 + (int) Math.round(1.2 * Math.sin(ad * 0.7) + Math.cos(la * 0.9));
                for (int alto = -1; alto <= 9; alto++) {
                    String b;
                    if (pared || alto >= techo) {
                        b = (ad * 3 + la + alto) % 5 == 0 ? "tuff" : (ad + la * 2 + alto) % 3 == 0 ? "cobbled_deepslate" : "deepslate";
                    } else if (alto >= 1) {
                        b = "air";
                    } else {
                        continue;
                    }
                    bloque(s, ad, la, alto, b);
                }
                if (!pared && (ad * 7 + la * 5) % 11 == 0) {
                    bloque(s, ad, la, techo - 1, "pointed_dripstone[vertical_direction=down]");
                }
            }
        }
        for (int ad = 3; ad <= 21; ad++) {
            for (int la = -11; la <= 11; la++) {
                double r = Math.hypot((ad - 12) / 7.5, la / 9.0) + 0.09 * Math.sin(ad * 1.7) + 0.08 * Math.sin(la * 1.3 + 1);
                if (r > 1.16) {
                    continue;
                }
                bloque(s, ad, la, 0, r > 1.06 && (ad * 7 + la * 3) % 4 == 0 && ad > 9 ? "blackstone_slab" : "air");
                bloque(s, ad, la, -2, "blackstone");
                bloque(s, ad, la, -1, r < 1 ? "lava" : (ad * 5 + la) % 3 == 0 ? "magma_block" : (ad + la * 3) % 2 == 0 ? "blackstone" : "basalt");
            }
        }
    }

    static void n03() {
        double[] lava = Escenas.Donde.LAVA;
        if (!quiere("N-03")) {
            return;
        }
        limpio(18000);
        ir(lava, 4);
        t.add("cueva", 9000, () -> cueva(lava));
        ab("N-03", "AB", k -> {
            limpio(18000);
            ir(lava, 4);
            aqui(lava);
            if (k == 1) {
                esconder(lava);
            }
        }, (k, n) -> {
            String lrc = dos(0, new String[]{"Siente"}, new String[]{"el", "calor"});
            if (k == 0) {
                return primera(n, 7).en(0F, () -> respira(AQUI[2], 4)).en((float) S, () -> letras(LetrasMundo.TERRENO, 0.3, lrc));
            }
            return libre(n, 7, rel(p(0.5, -3.0, 1.6), p(1.0, -2.6, 1.5), p(12, 0.5, 0.2), p(12, 0.5, 0.4), 7F), false).fov(46F)
                    .en((float) S, () -> letras(LetrasMundo.TERRENO, 0, lrc));
        });
    }

    // ---------------------------------------------------------------- N-04 · el suelo se agrieta: "Un paso / más" (cámara baja)

    static void n04() {
        double[] claro = Escenas.Donde.CLARO;
        ab("N-04", "AB", k -> {
            limpio(6000);
            ir(claro, 2);
            t.add("podar", 1500, () -> mc().getSingleplayerServer().execute(() -> poda(14)));
            aqui(claro);
            if (k == 0) {
                esconder(claro);
            }
        }, (k, n) -> {
            String lrc = dos(0, new String[]{"Un", "paso"}, new String[]{"más"});
            if (k == 0) {
                // A: cámara a ras del pasto, avanzando despacio
                return libre(n, 7, rel(p(-1.2, 0, 0.35), p(-0.4, 0, 0.38), p(8, 0, 0.7), p(8, 0, 0.8), 7F), false).fov(46F)
                        .en((float) S, () -> letras(LetrasMundo.TERRENO, 0, lrc));
            }
            // B: a la altura de los pies de P1, que da un paso al frente
            return libre(n, 7, rel(p(-2.4, -0.5, 1.9), p(-2.0, -0.45, 1.85), p(5, 0, 0.2), p(5, 0, 0.3), 7F), true).fov(46F)
                    .en((float) S, () -> letras(LetrasMundo.TERRENO, 0, lrc))
                    .en((float) S + 1.1F, () -> Protagonista.get().caminar(al(AQUI, 1.6, 0, 0)));
        });
    }

    // ---------------------------------------------------------------- N-05 · bosque de noche, letras de neón "Brilla / conmigo"

    static void n05() {
        double[] paseo = Escenas.Donde.PASEO;
        ab("N-05", "AB", k -> {
            limpio(13800);
            ir(paseo, 0);
            t.add("podar", 1500, () -> mc().getSingleplayerServer().execute(() -> poda(12)));
            aqui(paseo);
            despejar(9.5, 14, 1.5, 4);
            t.add("neon", 300, () -> {
                Prefs.lyricsNeon = true;
                luces(new double[][]{{2, 1.6}, {5, -1.6}, {8, 1.6}, {11, -1.4}});
                t.cmd("item replace entity @a hotbar.1 with minecraft:air");
                mc().player.getInventory().selected = 1;
            });
        }, (k, n) -> {
            String lrc = dos(0.6, new String[]{"Brilla"}, new String[]{"conmigo"});
            // A: detrás de él (camina hacia las letras); B: de frente, con las letras brillando detrás
            Grabadora.Camara cam = k == 0
                    ? Camarografo.detras(yo()).angulo(12).distancia(3.4F).altura(1.9F).mira(1.4F).adelante(3F).suave(1.4F).rumboFijo()
                    : rel(p(12.5, 0.8, 1.7), p(12.0, 0.8, 1.7), p(5, 0, 1.3), p(8, 0, 1.4), 10F);
            return libre(n, 10, cam, true).fov(48F)
                    .en(0.4F, () -> Protagonista.get().caminar(al(AQUI, 9, 0, 0)))
                    .en((float) S, () -> letras(LetrasMundo.TERRENO, 0.15, lrc))
                    .en(5.5F, () -> Protagonista.get().mirar(al(AQUI, 6, 2.5, 2.2)))
                    .en(7.5F, () -> Protagonista.get().mirarAdelante());
        });
    }

    // ---------------------------------------------------------------- N-12 · el final: bailan junto a la bocina, neón "Canta / con nosotros"

    static void n12() {
        double[] claro = Escenas.Donde.CLARO;
        ab("N-12", "AB", k -> {
            limpio(13600);
            ir(claro, 0);
            t.add("podar", 1500, () -> mc().getSingleplayerServer().execute(() -> poda(12)));
            aqui(claro);
            t.add("bocina y amigos", 1500, () -> {
                Prefs.lyricsNeon = true;
                luces(new double[][]{{1.5, 0}, {1.2, 2.5}, {1.2, -2.5}});
                t.cmd("item replace entity @a hotbar.1 with minecraft:air");
                mc().player.getInventory().selected = 1;
                Vec3 b = al(AQUI, 0.6, 2.7, 0);
                t.cmd("setblock " + (int) Math.floor(b.x) + " " + y + " " + (int) Math.floor(b.z) + " celular:speaker[on=true]");
                sinGente();
                gente("P2", "Odette", al(AQUI, 0, 1.35, 0), (float) AQUI[2], net.minecraft.world.item.ItemStack.EMPTY);
                gente("P3", "Rafa", al(AQUI, 0, -1.35, 0), (float) AQUI[2], net.minecraft.world.item.ItemStack.EMPTY);
            });
        }, (k, n) -> {
            String lrc = dos(0.5, new String[]{"Canta"}, new String[]{"con", "nosotros"});
            Grabadora.Camara cam = k == 0
                    ? rel(p(3.2, 0, 1.5), p(7.6, 0, 2.5), p(-2, 0, 2.0), p(-2, 0, 2.8), 10F)
                    : rel(p(2.6, 1.8, 0.7), p(6.4, 2.6, 1.6), p(-2, -0.3, 2.4), p(-2, -0.3, 3.0), 10F);
            Grabadora.Toma tm = libre(n, 10, cam, true)
                    // la letra sale de lo más alto que se ve detrás de ellos (el cerro, los árboles)
                    .en((float) S, () -> letras(LetrasMundo.CERRO, 0, lrc));
            for (double s0 : new double[]{0.6, 3.4, 6.2}) {
                tm.en((float) s0, () -> Protagonista.get().gesto(Gestos.BAILAR));
                tm.en((float) s0 + 0.3F, () -> {
                    if (!GENTE.isEmpty()) {
                        GENTE.get(0).gesto(Gestos.BAILAR);
                    }
                });
                tm.en((float) s0 + 0.15F, () -> {
                    if (GENTE.size() > 1) {
                        GENTE.get(1).gesto(Gestos.BAILAR);
                    }
                });
            }
            return tm;
        });
    }

    static Actor ninguno() {
        return null;
    }
}
