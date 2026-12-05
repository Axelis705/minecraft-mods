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
            animales(t);
            krampus(t);
            t.add("fin", 500, () -> t.cmd("gamemode creative @a"));
        });
    }

    /** (En el servidor) Hace algo con todos los de una clase cerca del jugador. */
    private static <T extends net.minecraft.world.entity.Entity> void todos(Class<T> c, java.util.function.BiConsumer<T, net.minecraft.server.level.ServerPlayer> f) {
        Prueba.sv(sp -> {
            for (T e : sp.serverLevel().getEntitiesOfClass(c, sp.getBoundingBox().inflate(90))) {
                f.accept(e, sp);
            }
        });
    }

    /** (En el cliente) El primero de una clase. */
    static <T extends net.minecraft.world.entity.Entity> T primero(Class<T> c) {
        for (var e : Minecraft.getInstance().level.entitiesForRendering()) {
            if (c.isInstance(e)) {
                return c.cast(e);
            }
        }
        return null;
    }

    /** Los animales nuevos (búho nival y foca bebé) y el pingüino aleteando (antes metía las aletas en la panza). */
    static void animales(ClientTest.Script t) {
        t.add("animales: de día", 1500, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("time set 6000");
            t.cmd("kill @e[type=!player]");
            t.cmd("setblock -6 -60 -6 minecraft:stripped_spruce_log");
            t.cmd("setblock -6 -59 -6 minecraft:stripped_spruce_log");
            t.cmd("summon navidad:buho -5.5 -58 -5.5 {Rotation:[200f,0f]}");
            t.cmd("summon navidad:foca 6.5 -60 -5.5 {NoAI:1b,Rotation:[180f,0f]}");
            t.cmd("summon navidad:foca 8.5 -60 -4.5 {NoAI:1b,Rotation:[160f,0f]}");
            t.cmd("summon navidad:pinguino 3.5 -60 -5.5 {NoAI:1b,Rotation:[180f,0f]}");
        });
        t.add("asentarse", 2500, () -> {
        });
        t.add("duerme de día?", 200, () -> {
            var b = primero(com.navidad.entidad.Buho.class);
            t.check(b != null && b.durmiendo(), "el búho duerme de día" + (b == null ? " (no hay búho)" : ""));
        });
        t.photo("buho_duerme", 300, () -> t.lookFrom(-4.6, -59.4, -7.3, -5.5, -57.5, -5.5));
        // (la animación empieza cuando se ve: primero la cámara, luego el aplauso)
        t.add("ver focas", 600, () -> t.lookFrom(7.1, -60.3, -7.6, 7.4, -59.7, -5.0));
        t.add("aplauden", 250, () -> todos(com.navidad.entidad.Foca.class, (f, sp) -> f.aplaudir()));
        t.photo("foca_aplaude", 60, () -> {
        });
        t.photo("foca_aplaude_2", 100, () -> {
        });
        t.add("aplaudió?", 1500, () -> t.check(com.navidad.entidad.Foca.aplausos >= 2, "las focas aplauden (" + com.navidad.entidad.Foca.aplausos + ")"));
        t.add("pescado a la foca", 400, () -> todos(com.navidad.entidad.Foca.class, (f, sp) -> {
            sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COD));
            f.mobInteract(sp, net.minecraft.world.InteractionHand.MAIN_HAND);
        }));
        t.add("rueda", 100, () -> todos(com.navidad.entidad.Foca.class, (f, sp) -> f.gesto("roll")));
        t.photo("foca_rueda", 520, () -> t.lookFrom(7.1, -60.3, -7.6, 7.4, -59.7, -5.0));
        t.add("antes de aletear", 1200, () -> t.lookFrom(3.5, -60.2, -8.0, 3.5, -59.4, -5.5));
        t.add("aletea", 250, () -> todos(com.navidad.entidad.Pinguino.class, (p, sp) -> p.gesto("flap")));
        t.photo("pinguino_aletea", 30, () -> {
        });
        // de noche: el búho se despierta, vuela y, si es tuyo, vigila
        t.add("de noche", 2500, () -> {
            t.cmd("time set 18000");
            CieloNavidad.forzar = 1;
            CieloNavidad.aurora = 1;
            t.cmd("item replace entity @p weapon.mainhand with minecraft:air");
        });
        t.add("vuela?", 3500, () -> {
            var b = primero(com.navidad.entidad.Buho.class);
            t.check(b != null && !b.durmiendo(), "de noche el búho está despierto");
        });
        t.photo("buho_posado_noche", 300, () -> t.lookFrom(-4.6, -59.4, -7.3, -5.5, -57.5, -5.5));
        // uno que vuela: sale en el aire, de noche
        t.add("búho en el aire", 700, () -> t.cmd("summon navidad:buho 0.5 -52 -6.5 {Rotation:[90f,0f]}"));
        t.photo("buho_vuela", 200, () -> {
            // el que va más alto (el que acaba de salir en el aire)
            com.navidad.entidad.Buho b = null;
            for (var e : Minecraft.getInstance().level.entitiesForRendering()) {
                if (e instanceof com.navidad.entidad.Buho o && (b == null || o.getY() > b.getY())) {
                    b = o;
                }
            }
            if (b != null) {
                t.lookFrom(b.getX() + 2.6, b.getY() - 1.0, b.getZ() + 2.2, b.getX(), b.getY() + 0.4, b.getZ());
            }
        });
        t.add("domar búho", 300, () -> todos(com.navidad.entidad.Buho.class, (b, sp) -> b.domar(sp)));
        t.add("monstruo", 3500, () -> t.cmd("summon minecraft:zombie 0.5 -60 -14.5 {NoAI:1b,PersistenceRequired:1b}"));
        t.add("vigía?", 200, () -> t.check(com.navidad.entidad.Buho.vigilados > 0, "el búho vigía ve al monstruo (" + com.navidad.entidad.Buho.vigilados + ")"));
        t.photo("buho_vigia", 300, () -> t.lookFrom(0.5, -58.4, -4.5, 0.5, -59, -14.5));
        t.add("animales fin", 300, () -> {
            CieloNavidad.forzar = -1;
            t.cmd("kill @e[type=!player]");
            t.cmd("setblock -6 -60 -6 minecraft:air");
            t.cmd("setblock -6 -59 -6 minecraft:air");
        });
    }

    /** (En el servidor) Hace algo con el Krampus y el primer luchador de netherite (el blanco de las fotos). */
    private static void k(java.util.function.BiConsumer<com.navidad.entidad.Krampus, net.minecraft.world.entity.LivingEntity> c) {
        Prueba.sv(sp -> {
            var k = Prueba.krampusDe(sp);
            var l = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, sp.getBoundingBox().inflate(90),
                    z -> z.getTags().contains("luchador"));
            if (k != null && !l.isEmpty()) {
                l.sort(java.util.Comparator.comparing(z -> z.getTags().contains("uno") ? 0 : 1));
                k.setTarget(l.get(0));
                c.accept(k, l.get(0));
            }
        });
    }

    /** (En el cliente) El Krampus, para poner la cámara según donde esté. */
    static com.navidad.entidad.Krampus kc() {
        for (var e : Minecraft.getInstance().level.entitiesForRendering()) {
            if (e instanceof com.navidad.entidad.Krampus k) {
                return k;
            }
        }
        return null;
    }

    /** La cámara a un lado del Krampus: {@code lado} bloques a su derecha, {@code atras} hacia atrás y {@code alto} arriba. */
    static void camK(ClientTest.Script t, double lado, double atras, double alto, double mira) {
        var k = kc();
        if (k == null) {
            return;
        }
        double yaw = Math.toRadians(k.yBodyRot);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -fz, rz = fx;
        t.lookFrom(k.getX() + rx * lado - fx * atras, k.getY() + alto, k.getZ() + rz * lado - fz * atras, k.getX(), k.getY() + mira, k.getZ());
    }

    private static String luchador(double x, double z, String nombre, String tag) {
        return "summon minecraft:zombie " + x + " -60 " + z + " {NoAI:1b,PersistenceRequired:1b,Silent:1b,IsBaby:0b,Tags:[\"luchador\",\"" + tag
                + "\"],CustomName:'\"" + nombre + "\"',ArmorItems:[{id:\"minecraft:netherite_boots\",Count:1b},{id:\"minecraft:netherite_leggings\",Count:1b},"
                + "{id:\"minecraft:netherite_chestplate\",Count:1b},{id:\"minecraft:netherite_helmet\",Count:1b}],HandItems:[{id:\"minecraft:netherite_sword\","
                + "Count:1b},{}],Attributes:[{Name:\"generic.knockback_resistance\",Base:1.0d}]}";
    }

    /** Pone otra vez al Krampus en el centro mirando a los luchadores, y a los luchadores en su lugar. */
    private static void acomodar(ClientTest.Script t) {
        t.cmd("tp @e[type=navidad:krampus] 0.5 -60 0.5 0 0");
        t.cmd("tp @e[tag=uno] -1.5 -60 13.5 180 0");
        t.cmd("tp @e[tag=dos] 2.5 -60 14.5 180 0");
        t.cmd("effect give @e[tag=luchador] minecraft:resistance 9999 4 true");
        t.cmd("effect give @e[tag=luchador] minecraft:fire_resistance 9999 0 true");
    }

    /**
     * El Krampus netherite contra dos luchadores con armadura de netherite (zombis quietos, para que el Krampus tenga a quién pegarle y la
     * cámara pueda estar donde quiera): llegada de cine, embestida, lluvia de carbón, cadenas del suelo, salto, fase 4 y su muerte.
     */
    static void krampus(ClientTest.Script t) {
        t.add("krampus: arena", 2500, () -> {
            t.cmd("gamemode spectator @a");
            t.cmd("effect give @a minecraft:night_vision 9999 0 true");
            t.cmd("time set 16000");
            t.cmd("kill @e[type=!player]");
            t.cmd("tp @a 0.5 -58 22.5 180 10");
        });
        t.add("luchadores", 600, () -> {
            t.cmd(luchador(-1.5, 13.5, "Axelis", "uno"));
            t.cmd(luchador(2.5, 14.5, "Amigo", "dos"));
            t.cmd("effect give @e[tag=luchador] minecraft:resistance 9999 4 true");
            t.cmd("effect give @e[tag=luchador] minecraft:fire_resistance 9999 0 true");
        });
        t.add("hud krampus", 200, () -> t.hud(true));
        t.add("llega", 100, () -> Prueba.sv(sp -> {
            var l = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, sp.getBoundingBox().inflate(90),
                    z -> z.getTags().contains("uno"));
            com.navidad.entidad.Krampus.llamar(sp.serverLevel(), new net.minecraft.world.phys.Vec3(0.5, -60, 0.5), l.isEmpty() ? sp : l.get(0));
        }));
        t.photo("krampus_llega", 900, () -> t.lookFrom(0.5, -58.2, 19.5, 0.5, -57, 0.5));
        t.add("hud krampus fin", 200, () -> t.hud(false));
        t.add("vida", 300, () -> k((k, v) -> com.navidad.Navidad.LOGGER.info("NAVIDAD_PRUEBA krampus vida={} para={}", k.getMaxHealth(), k.vidaPara())));
        t.photo("krampus_grande", 2600, () -> t.lookFrom(13.5, -58.5, 9.5, 0.5, -57.5, 6.5));
        t.photo("krampus_frente", 400, () -> camK(t, 1.5, -9, 2.2, 3.2));
        // embestida: la franja roja y luego se lanza
        t.add("acomodar 0", 800, () -> acomodar(t));
        t.add("embestida", 100, () -> k((k, v) -> k.probar("embestida", v)));
        t.photo("krampus_embestida_aviso", 450, () -> t.lookFrom(11.5, -54.5, 2.5, 0.5, -59.5, 7.5));
        t.photo("krampus_embestida", 500, () -> camK(t, 8, -2, 2.5, 2.2));
        t.add("embistió?", 1500, () -> t.check(com.navidad.entidad.Krampus.embestidas > 0, "embistió (" + com.navidad.entidad.Krampus.embestidas + ")"));
        // lluvia de carbón
        t.add("acomodar 1", 1500, () -> acomodar(t));
        t.add("fase 2", 2800, () -> k((k, v) -> k.forzarFase(1)));
        t.add("acomodar 1b", 300, () -> acomodar(t));
        t.add("lluvia", 100, () -> k((k, v) -> k.probar("lluvia", v)));
        t.photo("krampus_lluvia_ruge", 1000, () -> camK(t, 3, -10, 1.8, 3.4));
        t.photo("krampus_lluvia", 900, () -> t.lookFrom(-11.5, -54, 22.5, 0.5, -60, 10.5));
        t.photo("krampus_lluvia_2", 700, () -> t.lookFrom(12.5, -56, 20.5, 0.5, -59, 11.5));
        t.add("cayeron?", 600, () -> t.check(com.navidad.entidad.Krampus.meteoros > 3, "cayeron carbones (" + com.navidad.entidad.Krampus.meteoros + ")"));
        // cadenas del infierno
        t.add("acomodar 2", 2500, () -> acomodar(t));
        t.add("cadenas", 100, () -> k((k, v) -> k.probar("cadenas_suelo", v)));
        t.photo("krampus_cadenas_aviso", 600, () -> t.lookFrom(14.5, -49, 16.5, 0.5, -60, 0.5));
        t.photo("krampus_cadenas", 700, () -> t.lookFrom(14.5, -49, 16.5, 0.5, -60, 0.5));
        t.add("brotaron?", 600, () -> t.check(com.navidad.entidad.Krampus.cadenasBrotadas > 0, "brotaron cadenas"));
        // salto sísmico
        t.add("acomodar 3", 2500, () -> acomodar(t));
        t.add("salto", 100, () -> k((k, v) -> k.probar("salto", v)));
        t.photo("krampus_salto_aire", 750, () -> t.lookFrom(15.5, -57, 6.5, 0.5, -55.5, 7.5));
        t.photo("krampus_salto_cae", 550, () -> t.lookFrom(15.5, -57, 6.5, 0.5, -57.5, 9.5));
        t.photo("krampus_salto_ondas", 450, () -> t.lookFrom(16.5, -52, 26.5, 0.5, -60, 12.5));
        t.add("saltó?", 1200, () -> t.check(com.navidad.entidad.Krampus.saltos > 0, "saltó"));
        // fase 4: desatado
        t.add("acomodar 4", 2500, () -> acomodar(t));
        t.add("hud fase", 200, () -> t.hud(true));
        t.add("desatar", 100, () -> k((k, v) -> k.forzarFase(3)));
        t.photo("krampus_desatado_carga", 1400, () -> camK(t, 1, -11, 1.6, 3.2));
        t.photo("krampus_desatado_explota", 750, () -> camK(t, 1, -11, 1.6, 3.2));
        t.add("hud fase fin", 200, () -> t.hud(false));
        t.photo("krampus_desatado", 2500, () -> camK(t, 6, -8, 1.6, 3.0));
        t.add("desató?", 300, () -> t.check(com.navidad.entidad.Krampus.desatados > 0, "se desató"));
        t.photo("krampus_desatado_cerca", 1200, () -> camK(t, 2.5, -5, 3.2, 4.2));
        t.add("acomodar 5", 600, () -> acomodar(t));
        t.add("giro desatado", 100, () -> k((k, v) -> k.probar("giro", v)));
        t.photo("krampus_desatado_giro", 700, () -> camK(t, 7, -6, 2.5, 2.2));
        // vencido: la gran explosión dorada
        t.add("acomodar 6", 1500, () -> acomodar(t));
        t.add("vencerlo", 100, () -> k((k, v) -> k.kill()));
        t.photo("krampus_muere", 500, () -> camK(t, 2, -11, 2, 3));
        t.photo("krampus_muere_2", 1200, () -> t.lookFrom(10.5, -57, 14.5, 0.5, -58, 2.5));
        t.add("limpiar krampus", 1500, () -> {
            t.cmd("kill @e[type=!player]");
            t.cmd("effect clear @a");
            t.cmd("gamemode creative @a");
        });
    }
}
