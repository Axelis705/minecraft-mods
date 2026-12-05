package com.navidad.client;

import com.axeliscore.test.ClientTest;
import com.navidad.Ciclo;
import com.navidad.Navidad;
import com.navidad.entidad.TrineoSanta;
import net.minecraft.client.Minecraft;

/**
 * Prueba con fotos de la gran actualización (escenario {@code navidad_gran}, más corto que el de todo el mod): el ciclo y la
 * Nochebuena, la aurora y la estrella, la estela del trineo, los regalos con luz, el Krampus nuevo y los animales nuevos.
 */
final class PruebaGran {
    private PruebaGran() {
    }

    static TrineoSanta trineo() {
        for (var e : Minecraft.getInstance().level.entitiesForRendering()) {
            if (e instanceof TrineoSanta tr) {
                return tr;
            }
        }
        return null;
    }

    static void registrar() {
        ClientTest.scenario(Navidad.MODID + "_gran", t -> {
            t.add("preparar", 2500, () -> {
                com.navidad.Fiestas.automatico = false;
                t.cmd("gamemode creative @a");
                t.cmd("clear @a");
                t.cmd("time set 6000");
                t.cmd("weather clear");
                t.cmd("gamerule doDaylightCycle false");
                t.cmd("gamerule doMobSpawning false");
                t.cmd("gamerule doWeatherCycle false");
                t.cmd("navidad temporada si");
                t.cmd("kill @e[type=!player]");
                t.cmd("fill -30 -61 -30 30 -61 30 minecraft:snow_block");
                t.cmd("fill -30 -60 -30 30 -50 30 minecraft:air");
            });
            t.add("hud", 200, () -> t.hud(false));
            // ---------------------------------------------------------------- el ciclo
            t.add("ciclo", 800, () -> {
                t.cmd("navidad ciclo dias 4");
                t.cmd("navidad ciclo");
            });
            t.add("ciclo llegó", 300, () -> t.check(Ciclo.cliente.dias() == 4 && Ciclo.cliente.faltan() >= 0,
                    "el cliente sabe cuánto falta (" + Ciclo.cliente + ")"));
            // ---------------------------------------------------------------- el cielo de Nochebuena
            t.add("noche", 1200, () -> {
                t.cmd("time set 18000");
                CieloNavidad.forzar = 1;
                CieloNavidad.aurora = 1;
                CieloNavidad.estrella = 1;
            });
            t.photo("cielo_aurora", 1500, () -> t.lookFrom(0.5, -59, 0.5, 0.5, -30, -60));
            t.add("aurora dibujada", 100, () -> t.check(CieloNavidad.cuadrosDibujados > 100, "se dibuja la aurora (" + CieloNavidad.cuadrosDibujados + ")"));
            t.photo("cielo_aurora_este", 1500, () -> t.lookFrom(0.5, -59, 0.5, -60, -28, -40));
            t.photo("cielo_estrella", 1500, () -> t.lookFrom(0.5, -59, 0.5, 60, -12, 60));
            t.photo("cielo_amplio", 1500, () -> t.lookFrom(0.5, -60, 20, 0.5, -38, -40));
            t.add("sin forzar", 300, () -> CieloNavidad.forzar = -1);
            // ---------------------------------------------------------------- Nochebuena de verdad (con el comando)
            t.add("hud nochebuena", 200, () -> t.hud(true));
            t.add("nochebuena", 2500, () -> {
                t.cmd("time set 6000");
                t.cmd("navidad nochebuena");
            });
            t.photo("nochebuena_titulo", 300, () -> t.lookFrom(0.5, -59, 0.5, 0.5, -40, -40));
            t.add("es nochebuena", 300, () -> t.check(Ciclo.cliente.nochebuena(), "llegó la Nochebuena al cliente (" + Ciclo.cliente + ")"));
            t.add("hud fin", 200, () -> t.hud(false));
            t.add("de noche", 4000, () -> t.cmd("time set 17000"));
            t.add("aurora sola", 300, () -> t.check(CieloNavidad.aurora > 0.5F, "en Nochebuena sale sola la aurora (" + CieloNavidad.aurora + ")"));
            // ---------------------------------------------------------------- el trineo con su estela de luz, de noche
            t.add("trineo", 2500, () -> {
                t.cmd("gamemode spectator @a");
                t.cmd("summon navidad:trineo_santa -40 -50 -6 {Motion:[0.5,0.0,0.0]}");
            });
            t.photo("trineo_estela", 300, () -> {
                var tr = trineo();
                if (tr != null) {
                    t.lookFrom(tr.getX() - 4, tr.getY() + 2.5, tr.getZ() + 9, tr.getX() - 1, tr.getY() + 0.5, tr.getZ());
                }
            });
            t.photo("trineo_estela_atras", 1200, () -> {
                var tr = trineo();
                if (tr != null) {
                    t.lookFrom(tr.getX() - 14, tr.getY() + 3, tr.getZ() + 4, tr.getX(), tr.getY() + 0.8, tr.getZ());
                }
            });
            t.photo("trineo_nariz", 800, () -> {
                var tr = trineo();
                if (tr != null) {
                    t.lookFrom(tr.getX() + 10, tr.getY() + 1.5, tr.getZ() + 5, tr.getX() + 5, tr.getY() + 1.4, tr.getZ());
                }
            });
            t.add("quitar trineo", 300, () -> t.cmd("kill @e[type=navidad:trineo_santa]"));
            // ---------------------------------------------------------------- un regalo que baja con luz
            t.add("regalo baja", 3200, () -> t.cmd("summon navidad:regalo_cayendo 0.5 -40 -8.5"));
            t.photo("regalo_luz", 200, () -> t.lookFrom(5.5, -56, -1.5, 0.5, -49, -8.5));
            t.add("regalo aterriza", 8500, () -> {
            });
            t.photo("regalo_aterrizo_luz", 400, () -> t.lookFrom(3.5, -58.5, -4.5, 0.5, -60, -8.5));
            krampus(t);
            t.add("fin", 500, () -> t.cmd("gamemode creative @a"));
        });
    }

    private static void k(java.util.function.BiConsumer<com.navidad.entidad.Krampus, net.minecraft.server.level.ServerPlayer> c) {
        Prueba.sv(sp -> {
            var k = Prueba.krampusDe(sp);
            if (k != null) {
                k.setTarget(sp);
                c.accept(k, sp);
            }
        });
    }

    /** El Krampus netherite: llegada de cine, vida según jugadores, embestida, lluvia de carbón, cadenas del suelo, salto y fase 4. */
    static void krampus(ClientTest.Script t) {
        t.add("krampus: arena", 2500, () -> {
            t.cmd("gamemode survival @a");
            t.cmd("effect give @a minecraft:resistance 9999 4 true");
            t.cmd("effect give @a minecraft:regeneration 9999 4 true");
            t.cmd("effect give @a minecraft:saturation 9999 4 true");
            t.cmd("time set 16000");
            t.cmd("tp @a 0.5 -60 14.5 180 0");
            t.cmd("kill @e[type=!player]");
        });
        t.add("hud krampus", 200, () -> t.hud(true));
        t.add("llega", 100, () -> Prueba.sv(sp -> com.navidad.entidad.Krampus.llamar(sp.serverLevel(), new net.minecraft.world.phys.Vec3(0.5, -60, 0.5), sp)));
        t.photo("krampus_llega", 900, () -> t.lookFrom(0.5, -58.4, 14.5, 0.5, -57, 0.5));
        t.add("hud krampus fin", 200, () -> t.hud(false));
        t.add("vida", 300, () -> k((k, sp) -> com.navidad.Navidad.LOGGER.info("NAVIDAD_PRUEBA krampus vida={} para={}", k.getMaxHealth(), k.vidaPara())));
        t.photo("krampus_grande", 2500, () -> t.lookFrom(7.5, -59, 9.5, 0.5, -57.5, 0.5));
        // embestida: la franja roja y después se lanza hacia la cámara
        t.add("embestida", 100, () -> k((k, sp) -> k.probar("embestida", sp)));
        t.photo("krampus_embestida_aviso", 500, () -> t.lookFrom(9.5, -57, 12.5, 0.5, -59, 6.5));
        t.photo("krampus_embestida", 450, () -> {
        });
        t.add("embistió?", 1500, () -> t.check(com.navidad.entidad.Krampus.embestidas > 0, "embistió (" + com.navidad.entidad.Krampus.embestidas + ")"));
        t.add("acomodar 1", 1500, () -> {
            t.cmd("tp @e[type=navidad:krampus] 0.5 -60 0.5");
            t.cmd("tp @a 0.5 -60 14.5 180 0");
        });
        // lluvia de carbón
        t.add("lluvia", 100, () -> k((k, sp) -> {
            k.forzarFase(1);
        }));
        t.add("lluvia ya", 2800, () -> k((k, sp) -> k.probar("lluvia", sp)));
        t.photo("krampus_lluvia_ruge", 1000, () -> t.lookFrom(10.5, -57.5, 16.5, 0.5, -55, 3.5));
        t.photo("krampus_lluvia", 1000, () -> t.lookFrom(-6.5, -55, 22.5, 0.5, -60, 12.5));
        t.photo("krampus_lluvia_2", 900, () -> {
        });
        t.add("cayeron?", 600, () -> t.check(com.navidad.entidad.Krampus.meteoros > 3, "cayeron carbones (" + com.navidad.entidad.Krampus.meteoros + ")"));
        // cadenas del infierno
        t.add("acomodar 2", 2500, () -> {
            t.cmd("tp @e[type=navidad:krampus] 0.5 -60 0.5");
            t.cmd("tp @a 0.5 -60 12.5 180 0");
        });
        t.add("cadenas", 100, () -> k((k, sp) -> k.probar("cadenas_suelo", sp)));
        t.photo("krampus_cadenas_aviso", 600, () -> t.lookFrom(12.5, -52, 14.5, 0.5, -60, 2.5));
        t.photo("krampus_cadenas", 700, () -> {
        });
        t.add("brotaron?", 600, () -> t.check(com.navidad.entidad.Krampus.cadenasBrotadas > 0, "brotaron cadenas"));
        // salto sísmico
        t.add("acomodar 3", 2500, () -> {
            t.cmd("tp @e[type=navidad:krampus] 0.5 -60 0.5");
            t.cmd("tp @a 0.5 -60 14.5 180 0");
        });
        t.add("salto", 100, () -> k((k, sp) -> k.probar("salto", sp)));
        t.photo("krampus_salto_aire", 750, () -> t.lookFrom(11.5, -58, 18.5, 0.5, -56, 8.5));
        t.photo("krampus_salto_cae", 600, () -> {
        });
        t.photo("krampus_salto_ondas", 450, () -> {
        });
        t.add("saltó?", 1200, () -> t.check(com.navidad.entidad.Krampus.saltos > 0, "saltó"));
        // fase 4: desatado
        t.add("acomodar 4", 2500, () -> {
            t.cmd("tp @e[type=navidad:krampus] 0.5 -60 0.5");
            t.cmd("tp @a 0.5 -60 13.5 180 0");
        });
        t.add("hud fase", 200, () -> t.hud(true));
        t.add("desatar", 100, () -> k((k, sp) -> k.forzarFase(3)));
        t.photo("krampus_desatado_carga", 1400, () -> t.lookFrom(0.5, -58.5, 12.5, 0.5, -57, 0.5));
        t.photo("krampus_desatado_explota", 750, () -> {
        });
        t.add("hud fase fin", 200, () -> t.hud(false));
        t.photo("krampus_desatado", 2500, () -> t.lookFrom(6.5, -58.5, 9.5, 0.5, -57.5, 0.5));
        t.add("desató?", 300, () -> t.check(com.navidad.entidad.Krampus.desatados > 0, "se desató"));
        t.photo("krampus_desatado_cerca", 1500, () -> t.lookFrom(3.5, -57.5, 5.5, 0.5, -56.5, 0.5));
        // vencido: la gran explosión dorada
        t.add("vencerlo", 100, () -> k((k, sp) -> k.kill()));
        t.photo("krampus_muere", 500, () -> t.lookFrom(0.5, -58, 14.5, 0.5, -56, 0.5));
        t.photo("krampus_muere_2", 1200, () -> {
        });
        t.add("limpiar krampus", 1500, () -> {
            t.cmd("kill @e[type=!player]");
            t.cmd("effect clear @a");
            t.cmd("gamemode creative @a");
        });
    }
}
