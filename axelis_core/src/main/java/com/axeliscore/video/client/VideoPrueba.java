//#if MC < 1.20.5
package com.axeliscore.video.client;

import com.axeliscore.test.ClientTest;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * Prueba de las tomas en tercera persona (escenario {@code axcore_video}, flujo "Grabar tomas" con cualquier mod del Core): dos jugadores
 * en un mundo plano, el propio con su skin ({@code axcore.piel} o la de muestra) y un {@link Actor}; saludan de frente, corren y saltan
 * de lado, la cámara sube como grúa; entran a un cuarto por la puerta rodeando los muebles; y una foto de cada gesto.
 */
final class VideoPrueba {
    static final String ESCENARIO = "axcore_video";

    private VideoPrueba() {
    }

    private static Vec3 v(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    /** La skin que hay en la carpeta o, si no, una de muestra del Core. */
    private static String piel(String quiero, String muestra) {
        return Pieles.cargar(quiero) != null ? quiero : "axelis_core:textures/entity/persona/" + muestra + ".png";
    }

    static void escenario(ClientTest.Script t) {
        Actor[] p2 = new Actor[1];
        t.add("preparar", 2500, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("clear @a");
            t.cmd("time set 6000");
            t.cmd("weather clear");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule sendCommandFeedback false");
            t.cmd("kill @e[type=!player]");
            t.cmd("tp @a 0.5 -60 0.5 180 0");
        });
        // sin pasto alto donde se graba (tapa a los personajes)
        t.add("despejar", 1000, () -> t.cmd("fill -12 -60 -10 26 -58 10 minecraft:air"));
        t.add("hud", 1500, () -> t.hud(false));
        t.add("skins y actor", 1500, () -> {
            String yo = piel(System.getProperty("axcore.piel", "Axelis705"), "iker");
            t.check(Pieles.ponerJugador(yo), "skin del jugador: " + yo);
            p2[0] = Actor.crear("P2", piel("Odette", "mara"), v(-1.5, -60, -0.5), 180F);
            t.check(p2[0] != null, "actor creado");
            Protagonista.get().ponerEn(v(0.5, -60, 0.5), 180F);
        });
        t.add("de frente", 800, () -> {
            Protagonista.get().mirarCamara();
            p2[0].mirarCamara();
        });
        // V-01 · los dos de frente saludando a la cámara
        Grabadora.grabar(t, new Grabadora.Toma("V-01", 4F, Camarografo.dos(Protagonista::entidadJugador, () -> p2[0] == null ? null : p2[0].entidad())
                .distancia(3.4F))
                .conJugador().fov(55F)
                .en(0.6F, () -> Protagonista.get().gesto(Gestos.SALUDAR))
                .en(1.0F, () -> p2[0].gesto(Gestos.SALUDAR_DOS)));
        t.add("soltar 1", 300, Grabadora::soltar);
        // V-02 · de lado: corren y saltan
        t.add("a correr", 400, () -> {
            Protagonista.get().ponerEn(v(0.5, -60, 0.5), -90F).mirarAdelante();
            p2[0].ponerEn(v(0.5, -60, 2.0), -90F).mirarAdelante();
        });
        Grabadora.grabar(t, new Grabadora.Toma("V-02", 5F, Camarografo.lado(Protagonista::entidadJugador).distancia(6F)).conJugador()
                .en(0.3F, () -> {
                    Protagonista.get().correr(v(20.5, -60, 0.5));
                    p2[0].correr(v(20.5, -60, 2.0));
                })
                .en(1.6F, () -> p2[0].saltar(2))
                .en(2.2F, () -> Protagonista.get().saltar())
                .en(3.6F, () -> Protagonista.get().gesto(Gestos.FESTEJAR)));
        t.add("soltar 2", 300, Grabadora::soltar);
        // V-03 · grúa: de cerca a lo alto
        t.add("quietos", 600, () -> {
            Protagonista.get().cortar();
            p2[0].cortar().mirar(Protagonista::entidadJugador);
        });
        Grabadora.grabar(t, new Grabadora.Toma("V-03", 5F, Camarografo.grua(Protagonista::entidadJugador).angulo(150).hasta(10F, 8F).durante(5F))
                .conJugador()
                .en(1F, () -> p2[0].gesto(Gestos.APLAUDIR)));
        t.add("soltar 3", 300, Grabadora::soltar);
        // V-04 · un cuarto con puerta y muebles: entran uno detrás del otro (abren la puerta, rodean la mesa, sin encimarse)
        t.add("cuarto", 1500, () -> {
            t.cmd("fill 1 -61 3 9 -57 11 minecraft:oak_planks hollow");
            t.cmd("fill 2 -57 4 8 -57 10 minecraft:air");
            t.cmd("setblock 5 -59 3 minecraft:oak_door[half=upper,facing=south]");
            t.cmd("setblock 5 -60 3 minecraft:oak_door[half=lower,facing=south]");
            t.cmd("fill 4 -60 6 6 -60 6 minecraft:crafting_table");
            t.cmd("setblock 5 -60 7 minecraft:barrel");
            t.cmd("setblock 2 -60 10 minecraft:chest");
        });
        t.add("a la puerta", 800, () -> {
            Protagonista.get().cortar().natural().ponerEn(v(5.5, -60, 1.2), 0F).mirarAdelante();
            p2[0].cortar().natural().ponerEn(v(4.5, -60, -0.6), 0F).mirarAdelante();
        });
        Grabadora.grabar(t, new Grabadora.Toma("V-04", 7F, Camarografo.tripode(v(8.1, -58.3, 10.1), Protagonista::entidadJugador,
                () -> p2[0] == null ? null : p2[0].entidad())).conJugador().fov(62F)
                .en(0.3F, () -> {
                    Protagonista.get().caminar(v(5.5, -60, 9.3));
                    p2[0].caminar(v(3.6, -60, 8.6));
                })
                .en(5.6F, () -> Protagonista.get().mirarCamara())
                .en(6.0F, () -> p2[0].mirar(Protagonista::entidadJugador)));
        t.add("revisar cuarto", 300, () -> {
            var a = Protagonista.entidadJugador();
            var b = p2[0].entidad();
            t.check(a != null && a.getZ() > 4, "P1 entró al cuarto: " + (a == null ? "?" : a.position()));
            t.check(b != null && b.getZ() > 4, "P2 entró al cuarto: " + (b == null ? "?" : b.position()));
            t.check(a != null && b != null && a.distanceTo(b) >= 0.95, "1 bloque entre los dos: " + (a == null || b == null ? "?" : a.distanceTo(b)));
        });
        t.add("soltar 4", 300, Grabadora::soltar);
        // fotos de cada gesto (el actor de frente)
        t.add("posar", 800, () -> {
            Protagonista.soltar();
            p2[0].cortar().ponerEn(v(0.5, -60, -3.5), 0F);
            t.lookFrom(0.5, -60, 0.4, 0.5, -59.1, -3.5);
        });
        for (String g : Gestos.TODOS) {
            t.add("gesto " + g, 650, () -> com.axeliscore.anim.client.PosesJugadorCliente.tocar(p2[0].entidad().getId(), Gestos.ARCHIVO, g, 1F));
            t.add("foto " + g, 400, () -> t.shot("gesto_" + g));
        }
        t.add("fin", 500, () -> {
            Actor.quitarTodos();
            Minecraft.getInstance().options.hideGui = false;
        });
    }
}
//#endif
