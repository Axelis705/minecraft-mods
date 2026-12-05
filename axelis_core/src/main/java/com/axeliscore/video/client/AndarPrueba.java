//#if MC < 1.20.5
package com.axeliscore.video.client;

import com.axeliscore.anim.client.AndarCliente;
import com.axeliscore.plat.Ids;
import com.axeliscore.test.ClientTest;
import com.axeliscore.vestir.client.TelaCliente;
import com.axeliscore.vestir.client.VestuarioCliente;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * "Antes y después" del caminar natural ({@link AndarCliente}) y de la tela ({@link TelaCliente}), escenario {@code axcore_andar}
 * (flujo "Grabar tomas"; con el mod del Coleccionista se pone su uniforme, si no el overol de muestra). Cada toma se graba dos veces:
 * "A" como Minecraft normal y "B" con todo prendido. AN-1 de lado: camina, corre, salta corriendo y frena. AN-2 de tres cuartos: corre
 * en zigzag (se ladea en las vueltas). AN-3 de cerca: camina, corre y salta en su lugar (para ver la camisa).
 */
final class AndarPrueba {
    static final String ESCENARIO = "axcore_andar";

    private AndarPrueba() {
    }

    private static Vec3 v(double x, double z) {
        return new Vec3(x, -60, z);
    }

    private static void modo(boolean nuevo) {
        AndarCliente.activar(nuevo);
        TelaCliente.activar(nuevo);
    }

    static void escenario(ClientTest.Script t) {
        boolean[] antes = {AndarCliente.activo(), TelaCliente.activa()};
        t.add("preparar", 2500, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("clear @a");
            t.cmd("time set 6000");
            t.cmd("weather clear");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule sendCommandFeedback false");
            t.cmd("kill @e[type=!player]");
            t.cmd("tp @a 0.5 -60 0.5 -90 0");
        });
        t.add("despejar", 1000, () -> t.cmd("fill -6 -60 -12 40 -58 12 minecraft:air"));
        t.add("hud", 1500, () -> t.hud(false));
        t.add("vestir", 1500, () -> {
            String yo = System.getProperty("axcore.piel", "Axelis705");
            if (Pieles.cargar(yo) != null) {
                Pieles.ponerJugador(yo);
            }
            boolean uniforme = VestuarioCliente.prenda(Ids.rl("coleccionista", "uniforme")) != null;
            t.cmd("axeliscore vestir @a " + (uniforme ? "coleccionista:uniforme numero=07" : "axelis_core:overol numero=07"));
        });
        t.add("vestido", 600, () -> {
            var p = Minecraft.getInstance().player;
            t.check(p != null && !VestuarioCliente.de(p.getUUID()).isEmpty(), "lleva puesto el uniforme");
        });
        for (String ab : new String[] {"A", "B"}) {
            boolean nuevo = ab.equals("B");
            // AN-1 · de lado: camina, corre, salta corriendo y frena de golpe
            t.add("AN-1" + ab + " lugar", 800, () -> {
                modo(nuevo);
                Protagonista.get().cortar().natural().ponerEn(v(0.5, 0.5), -90F).mirarAdelante();
            });
            Grabadora.grabar(t, new Grabadora.Toma("AN-1" + ab, 7.5F, Camarografo.lado(Protagonista::entidadJugador).distancia(5.2F)).conJugador()
                    .en(0.4F, () -> Protagonista.get().caminar(v(6.5, 0.5)).correr(v(15.5, 0.5)).correrYSaltar(v(22.5, 0.5), 0.3F)
                            .correr(v(29.5, 0.5)).esperar(1.5F)));
            t.add("AN-1" + ab + " soltar", 300, Grabadora::soltar);
            // AN-2 · de tres cuartos: corre en zigzag
            t.add("AN-2" + ab + " lugar", 800, () -> Protagonista.get().cortar().natural().ponerEn(v(0.5, 0.5), -90F).mirarAdelante());
            Grabadora.grabar(t, new Grabadora.Toma("AN-2" + ab, 7F, Camarografo.lado(Protagonista::entidadJugador).angulo(135).distancia(5.5F))
                    .conJugador()
                    .en(0.3F, () -> Protagonista.get().correr(v(8.5, 5.5)).correr(v(16.5, -4.5)).correr(v(24.5, 4.5)).correr(v(30.5, 0.5))
                            .esperar(1F)));
            t.add("AN-2" + ab + " soltar", 300, Grabadora::soltar);
            // AN-3 · de cerca: camina despacio, corre, frena y salta dos veces en su lugar
            t.add("AN-3" + ab + " lugar", 800, () -> Protagonista.get().cortar().natural().ponerEn(v(0.5, 0.5), -90F).mirarAdelante());
            Grabadora.grabar(t, new Grabadora.Toma("AN-3" + ab, 7F, Camarografo.lado(Protagonista::entidadJugador).angulo(110).distancia(2.8F)
                    .altura(1.25F).mira(0.95F)).conJugador()
                    .en(0.3F, () -> Protagonista.get().caminar(v(4.5, 0.5)).correr(v(12.5, 0.5)).esperar(0.6F).saltar(2).esperar(1F)));
            t.add("AN-3" + ab + " soltar", 300, Grabadora::soltar);
        }
        t.add("fin", 500, () -> {
            Protagonista.soltar();
            AndarCliente.activar(antes[0]);
            TelaCliente.activar(antes[1]);
            Minecraft.getInstance().options.hideGui = false;
        });
    }
}
//#endif
