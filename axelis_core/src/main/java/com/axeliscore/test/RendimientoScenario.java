package com.axeliscore.test;

import com.axeliscore.rendimiento.Memoria;
import com.axeliscore.rendimiento.Orbes;
import com.axeliscore.rendimiento.Rendimiento;
import com.axeliscore.rendimiento.client.RendimientoCliente;
import com.axeliscore.rendimiento.client.Tapadas;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;

import java.util.Random;

/**
 * Prueba del rendimiento del Core (API 26) con el juego de verdad: mide los cuadros por segundo con cada mejora apagada y prendida en la
 * misma escena, y comprueba que no se pierde nada (lo que se ve se sigue dibujando, la experiencia vale lo mismo, los estados de los bloques
 * cambian igual).
 */
final class RendimientoScenario {
    private static long cuadros0, t0;
    private static double antes, despues;
    private static int orbesAntes;

    private RendimientoScenario() {
    }

    /** Cuenta cuadros durante unos segundos y lo escribe. */
    private static void medir(ClientTest.Script t, String que, int ms, java.util.function.DoubleConsumer c) {
        t.add("medir " + que, ms, () -> {
            cuadros0 = RendimientoCliente.cuadros;
            t0 = System.nanoTime();
        });
        t.add("medido " + que, 50, () -> {
            double fps = (RendimientoCliente.cuadros - cuadros0) * 1e9 / (System.nanoTime() - t0);
            t.log(String.format(java.util.Locale.ROOT, "FPS %s = %.1f (criaturas tapadas %d de %d, bloques tapados %d, mirar costó %d us)", que, fps,
                    Tapadas.criaturasTapadas, Tapadas.miradas, Tapadas.bloquesTapados, Tapadas.gasto));
            c.accept(fps);
        });
    }

    private static void enServidor(java.util.function.Consumer<ServerLevel> c) {
        var s = Minecraft.getInstance().getSingleplayerServer();
        s.execute(() -> c.accept(s.overworld()));
    }

    private static int[] orbes(ServerLevel l) {
        int n = 0, v = 0;
        for (ExperienceOrb o : l.getEntitiesOfClass(ExperienceOrb.class, new AABB(-40, -64, -80, 40, -20, 80))) {
            n++;
            v += Orbes.vale(o);
        }
        return new int[]{n, v};
    }

    private static <T extends Comparable<T>> int cambios(BlockState e, Property<T> p) {
        int mal = 0;
        for (T v : p.getPossibleValues()) {
            BlockState q = e.setValue(p, v);
            if (!q.getValue(p).equals(v) || q.getBlock() != e.getBlock()) {
                mal++;
            }
            for (Property<?> otra : e.getProperties()) {
                if (otra != p && !q.getValue(otra).equals(e.getValue(otra))) {
                    mal++;
                }
            }
        }
        return mal;
    }

    static void rendimiento(ClientTest.Script t) {
        // (en la 1.21.1 con --quickPlaySingleplayer hay que recargar los datos: sin eso, matar criaturas cierra el servidor)
        t.add("recargar", 6000, () -> t.cmd("reload"));
        t.add("preparar", 1500, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule spawn_mobs false");
            t.cmd("time set 6000");
            t.cmd("weather clear");
            t.cmd("kill @e[type=!player]");
            t.hud(false);
            Minecraft.getInstance().options.framerateLimit().set(260);
            //#if MC < 26.1
            Minecraft.getInstance().options.enableVsync().set(false);
            //#endif
            for (String k : Rendimiento.claves()) {
                t.log("mejora " + k + " activa=" + Rendimiento.activa(k) + " otro=" + Rendimiento.yaLoHace(k));
            }
        });
        // ---- los estados de los bloques cambian igual que siempre
        t.add("estados de los bloques", 200, () -> {
            int mal = 0, total = 0;
            for (Block b : BuiltInRegistries.BLOCK) {
                for (BlockState e : b.getStateDefinition().getPossibleStates()) {
                    total++;
                    if (total % 7 == 0) {
                        for (Property<?> p : e.getProperties()) {
                            mal += cambios(e, p);
                        }
                    }
                }
            }
            t.log("estados=" + total + " compactados=" + Memoria.cambiados + " dejados=" + Memoria.dejados);
            t.check(mal == 0, "los estados de los bloques cambian bien (mal=" + mal + ")");
            //#if MC < 1.21.2
            t.log("caras de modelos=" + com.axeliscore.rendimiento.client.ModelosIguales.caras + " compartidas="
                    + com.axeliscore.rendimiento.client.ModelosIguales.repetidas);
            t.check(Memoria.cambiados > 10000 || Rendimiento.yaLoHace(Rendimiento.MEMORIA) != null, "los bloques comparten su lista de vecinos");
            //#endif
        });
        // ---- una granja detrás de una pared
        t.add("granja", 6000, () -> {
            String[] quien = {"cow", "pig", "sheep", "chicken", "villager"};
            t.cmd("fill -22 -60 8 22 -51 8 minecraft:stone_bricks");
            for (int i = 0; i < 160; i++) {
                double x = -14 + i % 20 * 1.45, z = 11 + i / 20 * 1.6;
                t.cmd(String.format(java.util.Locale.ROOT, "summon minecraft:%s %.2f -60 %.2f {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}",
                        quien[i % 5], x, z));
            }
            t.cmd("fill -14 -60 26 14 -57 27 minecraft:chest[facing=north]");
            t.lookFrom(0.5, -60, -3.5, 0.5, -57.5, 8);
        });
        for (int v = 1; v <= 2; v++) {
            t.add("pared: apagado", 1500, () -> RendimientoCliente.cambio(Rendimiento.TAPADAS, false));
            boolean primera = v == 1;
            medir(t, "granja tras la pared, apagado", 6000, f -> antes = primera ? f : (antes + f) / 2);
            t.add("pared: prendido", 1500, () -> RendimientoCliente.cambio(Rendimiento.TAPADAS, true));
            medir(t, "granja tras la pared, PRENDIDO", 6000, f -> despues = primera ? f : (despues + f) / 2);
        }
        t.add("pared: tapadas", 100, () -> {
            if (Rendimiento.yaLoHace(Rendimiento.TAPADAS) != null) {
                return;             // lo hace otro mod: aquí no hay nada que medir
            }
            t.check(Tapadas.miradas >= 150, "el enganche de las criaturas está puesto (" + Tapadas.miradas + ")");
            t.check(Tapadas.criaturasTapadas >= 155, "las criaturas de atrás no se dibujan (" + Tapadas.criaturasTapadas + ")");
            t.check(Tapadas.bloquesTapados >= 130, "los cofres de atrás no se dibujan (" + Tapadas.bloquesTapados + ")");
            t.check(despues > antes * 1.15, "va más fluido (" + Math.round(antes) + " -> " + Math.round(despues) + ")");
        });
        t.photo("1_pared", 300, () -> {
        });
        // un hueco de un bloque: lo que se ve por ahí tiene que salir
        t.photo("2_hueco_prendido", 1500, () -> t.cmd("setblock 0 -59 8 minecraft:air"));
        t.photo("2_hueco_apagado", 1500, () -> RendimientoCliente.cambio(Rendimiento.TAPADAS, false));
        t.photo("3_ventana_apagado", 1500, () -> t.cmd("fill -4 -59 8 4 -56 8 minecraft:glass"));
        t.photo("3_ventana_prendido", 1500, () -> RendimientoCliente.cambio(Rendimiento.TAPADAS, true));
        // al quitar la pared se ven todas al instante
        t.photo("4_sin_pared", 700, () -> t.cmd("fill -22 -60 8 22 -51 8 minecraft:air"));
        t.add("sin pared", 100, () -> {
            t.check(Tapadas.criaturasTapadas == 0, "sin pared se ven todas (" + Tapadas.criaturasTapadas + " tapadas)");
        });
        medir(t, "granja a la vista, prendido (lo que cuesta mirar)", 5000, f -> despues = f);
        t.add("a la vista apagado", 1000, () -> RendimientoCliente.cambio(Rendimiento.TAPADAS, false));
        medir(t, "granja a la vista, apagado", 5000, f -> antes = f);
        t.add("quitar granja", 1500, () -> {
            RendimientoCliente.cambio(Rendimiento.TAPADAS, true);
            t.cmd("kill @e[type=!player]");
            t.cmd("fill -14 -60 26 14 -57 27 minecraft:air");
            t.cmd("tp @a 0.5 -60 -30.5 0 10");
        });
        // ---- orbes de experiencia
        for (boolean si : new boolean[]{false, true}) {
            t.add("orbes " + si, 3000, () -> {
                t.cmd("kill @e[type=!player]");
                RendimientoCliente.cambio(Rendimiento.ORBES, si);
                enServidor(l -> {
                    Random r = new Random(5);
                    for (int i = 0; i < 400; i++) {
                        l.addFreshEntity(new ExperienceOrb(l, r.nextDouble() * 4 - 2, -58, r.nextDouble() * 4 + 4, 1 + r.nextInt(30)));
                    }
                });
            });
            t.add("contar orbes " + si, 600, () -> enServidor(l -> {
                int[] o = orbes(l);
                t.log("ORBES unir=" + si + " cuantos=" + o[0] + " valen=" + o[1]);
                if (Rendimiento.yaLoHace(Rendimiento.ORBES) != null) {
                    return;
                }
                if (!si) {
                    orbesAntes = o[1];
                } else {
                    t.log((o[1] == orbesAntes ? "ok: " : "FALLO ") + "la experiencia vale lo mismo (" + orbesAntes + " y " + o[1] + ")");
                    t.log((o[0] <= 40 ? "ok: " : "FALLO ") + "quedan pocos orbes (" + o[0] + ")");
                    if (o[1] != orbesAntes || o[0] > 40) {
                        t.fails++;
                    }
                }
            }));
        }
        t.photo("5_orbes_unidos", 500, () -> t.lookFrom(0.5, -60, -3.5, 0.5, -60, 6));
        // ---- hojas
        t.add("bosque", 3000, () -> {
            t.cmd("kill @e[type=!player]");
            for (int x = -18; x <= 18; x += 9) {
                for (int z = 14; z <= 50; z += 9) {
                    t.cmd("fill " + (x - 3) + " -55 " + (z - 3) + " " + (x + 3) + " -51 " + (z + 3) + " minecraft:oak_leaves[persistent=true]");
                    t.cmd("fill " + x + " -60 " + z + " " + x + " -52 " + z + " minecraft:oak_log");
                }
            }
            t.cmd("place feature minecraft:oak -5 -60 7");
            t.cmd("place feature minecraft:birch 0 -60 8");
            t.cmd("place feature minecraft:spruce 5 -60 7");
            t.lookFrom(0.5, -56, 0.5, 0.5, -54, 20);
        });
        if (Rendimiento.claves().contains(Rendimiento.HOJAS)) {
            t.add("hojas de antes", 4000, () -> RendimientoCliente.cambio(Rendimiento.HOJAS, false));
            medir(t, "bosque, hojas de siempre", 5000, f -> antes = f);
            t.photo("6_hojas_siempre", 300, () -> {
            });
            t.add("hojas ligeras", 4000, () -> RendimientoCliente.cambio(Rendimiento.HOJAS, true));
            medir(t, "bosque, hojas ligeras", 5000, f -> despues = f);
            t.photo("6_hojas_ligeras", 300, () -> {
            });
        }
        t.photo("7_ajustes", 1200, () -> {
            com.axeliscore.ui.AjustesScreen.pestana = 2;
            com.axeliscore.ui.ScreenRegistry.open(com.axeliscore.ui.AjustesScreen.ID);
        });
        t.add("cerrar", 300, () -> {
            com.axeliscore.ui.AjustesScreen.pestana = 0;
            com.axeliscore.plat.client.Screens.close();
        });
    }
}
