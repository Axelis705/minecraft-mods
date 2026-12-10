//#if MC < 1.20.5
package com.divinepacts.client;

import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Camarografo;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Pieles;
import com.divinepacts.DivinePacts;
import net.minecraft.world.phys.Vec3;

/**
 * Para ver los poderes como se ven JUGANDO (no en una foto): el flujo "Grabar tomas" con el escenario {@code divine_pacts_video}
 * graba cada poder dos veces en el juego de verdad, en primera persona (lo que ve quien lo usa) y desde atrás (lo que ven los
 * demás). Con {@code fps=20} sale un cuadro por tick: se revisa cuadro a cuadro que el golpe, el modelo y el efecto coincidan.
 * Las tomas se llaman {@code <dios>_1} (primera persona) y {@code <dios>_3} (tercera).
 */
final class VideoPoderes {
    private VideoPoderes() {
    }

    static void registrar() {
        ClientTest.scenario(DivinePacts.MODID + "_video", VideoPoderes::escenario);
    }

    /** Un poder: cuánto dura la toma, a qué distancia va la cámara de atrás y los enemigos que se ponen (x, z; "q" = quieto). */
    private record Poder(String dios, float seg, float lejos, float alto, String... husks) {
        /** Cuántos bloques por delante del origen empieza (solo Aevum: su pasado queda en el origen). */
        double adelante() {
            return dios.equals("aevum") ? 9 : 0;
        }
    }

    private static final Poder[] PODERES = {
        new Poder("poseidon", 4.6F, 7F, 4F, "-3 6", "2.5 8", "0.5 11", "-4.5 13", "4 15"),
        new Poder("thor", 4.6F, 9F, 4.5F, "0.5 10.5 q", "3 11", "-2 12", "7 9"),
        new Poder("anubis", 5.2F, 8F, 4F, "0.5 9.5 q", "2.5 10.5", "-6 9"),
        new Poder("quetzalcoatl", 6.5F, 8F, 3.5F, "3 2.5", "-3 3", "0.5 4.5", "7 6"),
        new Poder("lithara", 4.2F, 8F, 5F, "0.5 6", "4.5 4", "-5 5", "-2 8", "3 8.5", "8 10.5"),
        new Poder("zeus", 6.4F, 10F, 5F, "0.5 7", "4 9", "-4 6", "-2 12", "6 13"),
        new Poder("hades", 3.0F, 5F, 2.6F),
        new Poder("odin", 4.8F, 9F, 3.5F, "3 6", "-4 9"),
        new Poder("ra", 4.3F, 8F, 4.5F, "0.5 6", "0.5 10", "1.5 14", "-1 8"),
        new Poder("nivara", 4.6F, 9F, 5F, "3 3", "-3 2", "0.5 5", "5 -2", "8 6"),
        new Poder("atenea", 4.8F, 9F, 5F, "2 2", "-2 3", "0.5 4", "4 -1", "7 6"),
        new Poder("ares", 5.0F, 9F, 5F, "2 2", "-3 3", "0.5 6", "5 5"),
        new Poder("hermes", 2.4F, 7F, 3.5F, "0.5 4", "0.5 7", "1.5 9"),
        new Poder("loki", 3.2F, 8F, 4F, "0.5 9 q"),
        new Poder("hela", 3.0F, 9F, 5.5F, "3 0.5", "0.5 4", "-3 0.5", "0.5 -3", "2.5 2.5"),
        new Poder("morvek", 4.6F, 9F, 5F, "0.5 5", "3.5 6.5", "-3 4", "1.5 8.5", "8 9"),
        new Poder("zumbra", 5.0F, 9F, 4.5F, "0.5 9 q", "2.5 10", "-1.5 10.5", "7 6"),
        new Poder("oor", 3.6F, 8F, 4F, "0.5 10 q", "1.9 10.6", "-6 9"),
        new Poder("resonna", 3.8F, 10F, 5.5F, "3 3", "-3 2", "0.5 5", "5 -2", "9 7"),
        new Poder("aevum", 3.6F, 9F, 5F, "2.5 2", "-2.5 1.5", "0.5 -3", "3 11"),
        new Poder("ferrox", 3.4F, 8F, 4F, "0.5 14 q", "4 12"),
        new Poder("mirelle", 5.0F, 8F, 4F, "2.5 7", "-2.5 8", "0.5 10"),
        new Poder("sangrel", 3.8F, 8F, 4.5F, "0.5 6 q", "2 6.6", "-5 6"),
        new Poder("nulo", 2.8F, 8F, 4F, "1.8 30.5", "-1.5 31", "0.5 33"),
        new Poder("ignar", 4.2F, 10F, 5.5F, "3 3", "-3 2", "0.5 5", "4.5 -2", "8 6"),
    };

    private static void escenario(ClientTest.Script t) {
        t.add("preparar", 2500, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("clear @a");
            t.cmd("time set 6000");
            t.cmd("weather clear");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule sendCommandFeedback false");
            t.cmd("gamerule mobGriefing false");
            t.cmd("kill @e[type=!player]");
            t.cmd("tp @a 0.5 -60 0.5 0 0");
        });
        t.add("despejar", 1000, () -> t.cmd("fill -30 -60 -12 30 -50 34 minecraft:air"));
        t.add("hud", 1200, () -> {
            t.hud(false);
            Pieles.ponerJugador(System.getProperty("axcore.piel", "Axelis705"));
        });
        for (Poder p : PODERES) {
            for (int vista : new int[] {1, 3}) {
                String nombre = p.dios() + "_" + vista;
                if (!Grabadora.quiere(nombre)) {
                    continue;
                }
                t.add(nombre + ": pacto", 5200, () -> {
                    t.cmd("kill @e[type=!player]");
                    t.cmd("tp @a 0.5 -60 0.5 0 0");
                    t.cmd(DivinePacts.MODID + " dios " + p.dios());
                    t.cmd(DivinePacts.MODID + " favor 100");
                });
                // quien vuelve atrás en el tiempo necesita un camino andado: tres pasos antes de la toma
                for (int paso = 1; paso <= 2 && p.adelante() > 0; paso++) {
                    final double z = 0.5 + p.adelante() * paso / 3.0;
                    t.add(nombre + ": camino " + paso, 1000, () -> t.cmd("tp @a 0.5 -60 " + z + " 0 0"));
                }
                t.add(nombre + ": enemigos", 700, () -> {
                    // la ventana de elegir dios se abre sola al entrar sin pacto: fuera
                    com.axeliscore.plat.client.Screens.close();
                    t.cmd("tp @a 0.5 -60 " + (0.5 + p.adelante()) + " 0 0");
                    for (String h : p.husks()) {
                        String[] q = h.split(" ");
                        t.cmd("summon minecraft:husk " + q[0] + " -60 " + q[1] + " {Rotation:[180f,0f],PersistenceRequired:1b" + (q.length > 2 ? ",NoAI:1b" : "") + "}");
                    }
                });
                Grabadora.Toma toma;
                if (vista == 1) {
                    // la cámara solo lo coloca al empezar: después queda libre, para que lo que lo mueve (un gancho, un salto en el
                    // tiempo, un empujón) se vea como lo vería jugando (una cámara fija lo devolvería a su sitio en cada cuadro)
                    final Grabadora.Vista inicio = new Grabadora.Vista(new Vec3(0.5, -58.4, 0.5 + p.adelante()), new Vec3(0.5, -58.4, 10 + p.adelante()));
                    toma = new Grabadora.Toma(nombre, p.seg(), seg -> seg <= 0F ? inicio : null).primeraPersona();
                } else {
                    toma = new Grabadora.Toma(nombre, p.seg(), Camarografo.detras(Camarografo.jugador()).distancia(p.lejos()).altura(p.alto())).conJugador();
                }
                Grabadora.grabar(t, toma.sinAvisos().fov(70F).en(0.5F, () -> t.cmd(DivinePacts.MODID + " poder")));
                t.add(nombre + ": soltar", 400, Grabadora::soltar);
            }
        }
        t.add("fin", 500, () -> t.cmd("kill @e[type=!player]"));
    }
}
//#endif
