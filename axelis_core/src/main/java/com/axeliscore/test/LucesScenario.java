package com.axeliscore.test;

import com.axeliscore.fx.client.Brillos;
import com.axeliscore.fx.client.FxClient;
import com.axeliscore.luz.LuzBlock;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Prueba con cliente de las luces y efectos del Core 1.8: luces dinámicas (antorcha en la mano, un blaze, un destello de luz), las
 * partículas que brillan de noche, el resplandor de lo que alumbra y los efectos de pantalla (rayos de luz, viñeta y destello).
 */
final class LucesScenario {
    private LucesScenario() {
    }

    /** ¿Hay una luz dinámica cerca de este punto (en el cliente)? */
    private static int luzCerca(double x, double y, double z) {
        var l = Minecraft.getInstance().level;
        int best = 0;
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(x - 2, y - 2, z - 2), BlockPos.containing(x + 2, y + 2, z + 2))) {
            BlockState st = l.getBlockState(p);
            if (st.getBlock() instanceof LuzBlock) {
                best = Math.max(best, st.getValue(LuzBlock.NIVEL));
            }
        }
        return best;
    }

    static void luces(ClientTest.Script t) {
        double z0 = 60;
        t.add("luces: noche", 1500, () -> {
            t.cmd("time set 18000");
            t.cmd("weather clear");
            t.cmd("gamemode creative @a");
            t.cmd("kill @e[type=!player]");
            t.cmd("fill -6 -60 " + (int) (z0 - 8) + " 6 -56 " + (int) (z0 - 8) + " minecraft:stone_bricks");
            t.cmd("tp @a 0.5 -60 " + z0 + " 180 25");
            t.cmd("clear @a");
            t.hud(false);
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
        });
        // ---- luces dinámicas
        t.add("antorcha en la mano", 1600, () -> t.cmd("item replace entity @a weapon.mainhand with minecraft:torch"));
        t.add("hay luz de la antorcha", 100, () -> {
            var p = Minecraft.getInstance().player;
            int n = luzCerca(p.getX(), p.getEyeY(), p.getZ());
            t.check(n >= 12, "la antorcha en la mano alumbra (" + n + ")");
        });
        t.photo("40_luz_antorcha", 600, () -> {
        });
        t.photo("40_luz_antorcha_tercera", 1000, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        t.add("resplandor", 100, () -> t.check(Brillos.ultimosResplandores >= 1, "la antorcha tiene resplandor (" + Brillos.ultimosResplandores + ")"));
        t.photo("40_luz_linterna_alma", 1500, () -> {
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            t.cmd("item replace entity @a weapon.mainhand with minecraft:soul_lantern");
        });
        t.add("sin antorcha", 1500, () -> {
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
            t.cmd("clear @a");
        });
        t.add("se apagó", 100, () -> {
            var p = Minecraft.getInstance().player;
            int n = luzCerca(p.getX(), p.getEyeY(), p.getZ());
            t.check(n == 0, "al guardar la antorcha se quita la luz (" + n + ")");
        });
        t.photo("40_luz_blaze", 2200, () -> {
            t.cmd("summon minecraft:blaze 2.5 -60 " + (z0 - 5) + " {NoAI:1b,Silent:1b}");
            t.lookFrom(0.5, -60, z0, 2.5, -59, z0 - 5);
        });
        t.add("luz del blaze", 100, () -> t.check(luzCerca(2.5, -58.5, z0 - 5) >= 10, "el blaze alumbra"));
        t.add("quitar el blaze", 1800, () -> t.cmd("tp @e[type=minecraft:blaze] 0 -200 0"));   // sin el humo de morir en la foto
        t.photo("40_luz_punto", 1200, () -> {
            t.cmd("kill @e[type=!player]");
            t.cmd("execute positioned -2.5 -59 " + (z0 - 6) + " run axeliscore luces punto 15 60");
            t.lookFrom(0.5, -60, z0, -2.5, -59.5, z0 - 6);
        });
        t.add("luces info", 300, () -> t.cmd("axeliscore luces"));
        // resplandor de las luces puestas en el mundo (antorchas en la pared, farol, piedra luminosa)
        t.photo("40_resplandor_mundo", 2600, () -> {
            int zp = (int) (z0 - 7);
            t.cmd("setblock -3 -58 " + zp + " minecraft:wall_torch[facing=south]");
            t.cmd("setblock 3 -58 " + zp + " minecraft:soul_wall_torch[facing=south]");
            t.cmd("setblock 0 -60 " + zp + " minecraft:lantern");
            t.cmd("setblock 5 -60 " + zp + " minecraft:glowstone");
            t.lookFrom(0.5, -60, z0, 0.5, -58.8, z0 - 7);
        });
        t.add("halos de las luces puestas", 100, () -> t.check(Brillos.ultimasFuentes >= 3,
                "las luces puestas en el mundo tienen halo (" + Brillos.ultimasFuentes + ")"));
        t.add("quitar luces puestas", 300, () -> {
            int zp = (int) (z0 - 7);
            t.cmd("fill -6 -60 " + zp + " 6 -56 " + zp + " minecraft:air");
        });
        // ---- partículas que brillan, de noche
        String[][] efectos = {{"explosion_magica", "300"}, {"fuego_circulo", "900"}, {"subir_nivel", "550"}, {"aparecer", "400"}, {"portal", "1000"},
                {"curacion", "700"}, {"chispas", "120"}, {"golpe", "100"}};
        t.add("efectos de noche", 600, () -> t.lookFrom(0.5, -60, z0 - 1.5, 0.5, -59.2, z0 - 6));
        for (String[] e : efectos) {
            t.photo("41_noche_" + e[0], Long.parseLong(e[1]), () -> t.cmd("execute positioned 0.5 -59.8 " + (z0 - 6) + " run axeliscore particulas " + e[0]));
            t.add("esperar " + e[0], 1600, () -> {
            });
        }
        t.add("partículas", 100, () -> t.check(Brillos.ultimasParticulas >= 0, "partículas del Core (" + Brillos.ultimasParticulas + ")"));
        t.add("brillan", 450, () -> {
            t.cmd("execute positioned 0.5 -59.8 " + (z0 - 6) + " run axeliscore particulas explosion_magica");
        });
        t.add("hay partículas", 100, () -> t.check(Brillos.ultimasParticulas > 10, "salen las partículas que brillan (" + Brillos.ultimasParticulas + ")"));
        // con la interfaz escondida (F1) siguen saliendo los efectos (antes, en 1.20.1, se paraban)
        t.add("efecto con F1", 450, () -> t.cmd("execute positioned 0.5 -59.8 " + (z0 - 6) + " run axeliscore particulas chispas"));
        t.add("salen con F1", 100, () -> t.check(Brillos.ultimasParticulas > 5, "con la interfaz escondida salen los efectos (" + Brillos.ultimasParticulas + ")"));
        // ---- efectos de pantalla (con la interfaz a la vista: en 1.20.1 F1 también esconde lo que se dibuja en la pantalla)
        t.photo("42_fx_rayos", 1500, () -> {
            t.hud(true);
            t.lookFrom(0.5, -60, z0, 0.5, -53, z0 + 14);     // hacia el lado sin muro (detrás de un muro los rayos no se ven)
            t.cmd("execute as @p run axeliscore efecto rayos @s");
        });
        t.add("rayos", 100, () -> t.check(FxClient.rayosVistos >= 1, "se ven los rayos de luz (" + FxClient.rayosVistos + ")"));
        t.photo("42_fx_vineta_noche", 500, () -> {
            t.lookFrom(0.5, -60, z0, 0.5, -59, z0 - 8);
            t.cmd("axeliscore efecto vineta");
        });
        t.photo("42_fx_destello_noche", 150, () -> t.cmd("axeliscore efecto destello"));
        t.add("luces: fin", 1500, () -> {
            t.cmd("kill @e[type=!player]");
            t.cmd("fill -6 -60 " + (int) (z0 - 8) + " 6 -56 " + (int) (z0 - 8) + " minecraft:air");
            t.cmd("time set 6000");
            t.hud(true);
        });
    }
}
