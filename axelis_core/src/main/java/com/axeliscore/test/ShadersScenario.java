package com.axeliscore.test;

import com.axeliscore.rendimiento.client.RendimientoCliente;
import com.axeliscore.shaders.client.ShadersCore;
//#if MC < 1.21.2
import com.axeliscore.shaders.client.Sombreado;
//#endif
import net.minecraft.client.Minecraft;

/** Prueba con cliente de los shaders propios (API 26): un pueblito con lago, árboles, una casa y una cueva, a varias horas y con cada estilo. */
final class ShadersScenario {
    private static long cuadros0, t0;

    private ShadersScenario() {
    }

    private static void medir(ClientTest.Script t, String que) {
        t.add("medir " + que, 5000, () -> {
            cuadros0 = RendimientoCliente.cuadros;
            t0 = System.nanoTime();
        });
        t.add("medido " + que, 50, () -> t.log(String.format(java.util.Locale.ROOT, "FPS %s = %.1f", que,
                (RendimientoCliente.cuadros - cuadros0) * 1e9 / (System.nanoTime() - t0))));
    }

    /** La misma foto en cada calidad: cada una se tiene que ver mejor que la anterior. */
    private static void porCalidad(ClientTest.Script t, String foto, int ms, Runnable antes) {
        for (int c = 0; c < ShadersCore.CALIDADES.length; c++) {
            int q = c;
            t.photo(foto + "_" + ShadersCore.CALIDADES[c], q == 0 ? ms + 700 : q == 1 ? 900 : 4500, () -> {
                if (q == 0) {
                    antes.run();
                }
                ShadersCore.calidad(q);
            });
        }
    }

    /** (En el servidor) Un buen lugar para mirar en esa zona: piso firme y mucho espacio libre enfrente. {x, y, z, hacia dónde}, o null. */
    private static double[] mirador(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> mundo,
            net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> zona, net.minecraft.core.BlockPos desde, int abajo, int arriba) {
        var s = Minecraft.getInstance().getSingleplayerServer();
        return s.submit(() -> {
            var w = s.getLevel(mundo);
            var hallado = w.findClosestBiome3d(b -> b.is(zona), desde, 4000, 32, 64);
            var c = hallado == null ? desde : hallado.getFirst();
            double mejor = -1;
            double[] r = null;
            for (int i = 0; i < 160; i++) {
                int x = c.getX() + (i * 37 % 81) - 40, z = c.getZ() + (i * 53 % 83) - 41;
                for (int y = abajo; y < arriba; y++) {
                    var p = new net.minecraft.core.BlockPos(x, y, z);
                    if (w.getBlockState(p).isAir() || !w.getBlockState(p).getFluidState().isEmpty() || !w.getBlockState(p.above()).isAir() || !w.getBlockState(p.above(2)).isAir()
                            || !w.getBlockState(p.above(3)).isAir()) {
                        continue;
                    }
                    for (int g = 0; g < 8; g++) {
                        double a = g * Math.PI / 4, libre = 0;
                        for (int d = 1; d < 48; d++) {
                            if (!w.getBlockState(net.minecraft.core.BlockPos.containing(x + 0.5 - Math.sin(a) * d, y + 2.5, z + 0.5 + Math.cos(a) * d)).isAir()) {
                                break;
                            }
                            libre = d;
                        }
                        // ni pegado a una pared ni frente a la nada
                        double vale = libre >= 46 ? 38 : libre;
                        if (vale > mejor && w.getBiome(p).is(zona)) {
                            mejor = vale;
                            r = new double[]{x + 0.5, y + 1, z + 0.5, g * 45};
                        }
                    }
                }
            }
            return r;
        }).join();
    }

    private static void ir(ClientTest.Script t, String mundo, double[] l, double inclina) {
        t.check(l != null, "hay dónde pararse en " + mundo);
        // volando: si el piso tarda en cargar, no se cae al vacío
        var yo = Minecraft.getInstance().player;
        yo.getAbilities().flying = true;
        yo.onUpdateAbilities();
        t.cmd(String.format(java.util.Locale.ROOT, "execute in minecraft:%s run tp @a %.2f %.2f %.2f %.1f %.1f", mundo, l[0], l[1], l[2], l[3], inclina));
    }

    private static void enSitio(ClientTest.Script t, String foto, int ms, java.util.function.Supplier<double[]> donde, String mundo, double inclina) {
        double[][] l = new double[1][];
        t.add("buscar " + foto, 200, () -> l[0] = donde.get());
        t.add("ir a " + foto, ms, () -> ir(t, mundo, l[0], inclina));
        // tres veces lo mismo: al llegar, Minecraft todavía está armando el terreno
        porCalidad(t, foto, 3000, () -> {
        });
    }

    /** El Nether y el End de verdad (los que hace Minecraft), con cada calidad. */
    static void mundos(ClientTest.Script t) {
        if (!ShadersCore.hay()) {
            return;
        }
        var nether = net.minecraft.world.level.Level.NETHER;
        var end = net.minecraft.world.level.Level.END;
        var centro = new net.minecraft.core.BlockPos(0, 64, 0);
        // (en 1.21.1 con --quickPlaySingleplayer Forge no carga los modificadores de botín hasta recargar los datos: ver CoreScenario)
        t.add("recargar", 6000, () -> t.cmd("reload"));
        t.add("preparar", 2000, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doWeatherCycle false");
            t.hud(false);
            Minecraft.getInstance().options.renderDistance().set(9);
            Minecraft.getInstance().options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
            ShadersCore.calidad(ShadersCore.PATATA);
            ShadersCore.prender(true);
        });
        enSitio(t, "end_isla", 22000, () -> new double[]{-14.5, 72, 62.5, 180}, "the_end", -8);
        t.photo("end_cielo_ultra", 5000, () -> t.cmd("execute in minecraft:the_end run tp @a -14.5 72 62.5 208 -28"));
        t.photo("end_islas_ultra", 5000, () -> t.cmd("execute in minecraft:the_end run tp @a 78 74 0 110 14"));
        enSitio(t, "end_afuera", 26000, () -> mirador(end, net.minecraft.world.level.biome.Biomes.END_HIGHLANDS, new net.minecraft.core.BlockPos(1100, 64, 0), 45, 90), "the_end", 4);
        enSitio(t, "nether_lava", 24000, () -> mirador(nether, net.minecraft.world.level.biome.Biomes.NETHER_WASTES, centro, 32, 60), "the_nether", 8);
        enSitio(t, "nether_rojo", 22000, () -> mirador(nether, net.minecraft.world.level.biome.Biomes.CRIMSON_FOREST, centro, 33, 90), "the_nether", 2);
        enSitio(t, "nether_azul", 22000, () -> mirador(nether, net.minecraft.world.level.biome.Biomes.WARPED_FOREST, centro, 33, 90), "the_nether", 2);
        enSitio(t, "nether_almas", 22000, () -> mirador(nether, net.minecraft.world.level.biome.Biomes.SOUL_SAND_VALLEY, centro, 33, 90), "the_nether", 2);
        t.add("fin mundos", 1500, () -> {
            t.check(ShadersCore.activos(), "llegaron al final sin fallos");
            t.check(ShadersCore.aviso() == null, "sin avisos: " + ShadersCore.aviso());
        });
        // una muerte con botín
        t.add("botín", 3000, () -> {
            t.cmd("execute as @p at @s run summon minecraft:cow ~ ~ ~ {NoAI:1b}");
            t.cmd("kill @e[type=minecraft:cow]");
        });
        t.add("botín bien", 100, () -> t.check(Minecraft.getInstance().getSingleplayerServer() != null && Minecraft.getInstance().getSingleplayerServer().isRunning(), "el servidor sigue"));
    }

    /** Una ráfaga de fotos seguidas mientras camina (o gira): lo que solo se nota en movimiento. */
    private static void rafaga(ClientTest.Script t, String nombre, int cuantas, boolean camina, float giro) {
        var mc = Minecraft.getInstance();
        t.add("empieza " + nombre, camina ? 700 : 50, () -> {
            mc.player.getAbilities().flying = false;
            mc.player.onUpdateAbilities();
            mc.options.keyUp.setDown(camina);
            mc.options.keySprint.setDown(camina);
        });
        for (int i = 0; i < cuantas; i++) {
            int n = i;
            t.add(nombre + n, 90, () -> {
                t.shot(nombre + "_" + (char) ('a' + n));
                mc.player.setYRot(mc.player.getYRot() + giro);
            });
        }
        t.add("para " + nombre, 300, () -> {
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
        });
    }

    private static int pedazos() {
        //#if MC >= 26.3
        //$$ return com.axeliscore.shaders.client.Mundo26.pedazos;
        //#elif MC < 1.21.2
        return Sombreado.pedazos;
        //#else
        //$$ return 0;
        //#endif
    }

    /** Lo que Axelis señaló en ultra (25 dic): agua y arbustos a lo lejos, estar dentro de una nube, cruzar el 0, lava que cae y la mano. */
    static void pulir(ClientTest.Script t) {
        if (!ShadersCore.hay()) {
            return;
        }
        var mc = Minecraft.getInstance();
        var normal = net.minecraft.world.level.Level.OVERWORLD;
        t.add("recargar", 6000, () -> t.cmd("reload"));
        t.add("preparar", 3000, () -> {
            for (String c : new String[]{"gamemode creative @a", "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false",
                    "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule randomTickSpeed 0", "time set 2500"}) {
                t.cmd(c);
            }
            t.hud(false);
            mc.options.renderDistance().set(12);
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
            ShadersCore.calidad(ShadersCore.ULTRA);
            ShadersCore.prender(true);
        });
        double[][] l = new double[2][];
        t.add("buscar", 200, () -> {
            l[0] = mirador(normal, net.minecraft.world.level.biome.Biomes.BADLANDS, new net.minecraft.core.BlockPos(0, 70, 0), 62, 120);
            l[1] = mirador(normal, net.minecraft.world.level.biome.Biomes.RIVER, new net.minecraft.core.BlockPos(0, 70, 0), 60, 64);
        });
        t.add("ir a la mesa", 60000, () -> ir(t, "overworld", l[0] = l[0] == null ? new double[]{0.5, -60, 0.5, 180} : l[0], 4));
        t.shot2("mesa");
        // un lago con arbustos secos y pasto alrededor, visto desde lejos y de cerca
        t.add("lago", 25000, () -> {
            String e = String.format(java.util.Locale.ROOT, "execute positioned %.1f 210 %.1f run ", l[0][0], l[0][2]);
            t.cmd(e + "fill ~-24 ~-4 ~10 ~24 ~-1 ~70 minecraft:orange_terracotta");
            t.cmd(e + "fill ~-16 ~-2 ~24 ~16 ~-1 ~60 minecraft:water");
            for (int i = 0; i < 90; i++) {
                int x = (i * 37 % 47) - 23, z = 11 + i * 29 % 13 + (i % 4 == 0 ? 49 : 0);
                t.cmd(e + "setblock ~" + x + " ~-1 ~" + z + " minecraft:grass_block");
                t.cmd(e + "setblock ~" + x + " ~ ~" + z + " minecraft:" + (i % 3 == 0 ? "short_grass" : i % 3 == 1 ? "grass" : "fern"));
                if (i % 2 == 0) {
                    t.cmd(e + "setblock ~" + x + " ~-1 ~" + z + " minecraft:orange_terracotta");
                    t.cmd(e + "setblock ~" + x + " ~ ~" + z + " minecraft:dead_bush");
                }
            }
            t.cmd(e + "tp @a ~ ~6 ~-26 0 8");
        });
        t.shot2("lago_lejos");
        t.add("cerca", 9000, () -> t.cmd(String.format(java.util.Locale.ROOT, "execute positioned %.1f 210 %.1f run tp @a ~ ~0.5 ~7 0 14", l[0][0], l[0][2])));
        t.shot2("lago_cerca");
        t.add("al ras", 2500, () -> t.cmd(String.format(java.util.Locale.ROOT, "execute positioned %.1f 210 %.1f run tp @a ~3 ~0.2 ~11 20 18", l[0][0], l[0][2])));
        t.shot2("arbustos");
        t.add("tarde", 2500, () -> t.cmd("time set 11600"));
        t.shot2("arbustos_tarde");
        t.add("de día", 1500, () -> t.cmd("time set 2500"));
        if (true) {
            t.add("río", 25000, () -> ir(t, "overworld", l[1] == null ? l[0] : l[1], 6));
            t.shot2("rio");
        }
        // dentro y a la altura de las nubes, mirando al horizonte
        for (int i = 0; i < 6; i++) {
            int n = i;
            t.add("nube " + n, 2500, () -> t.cmd("execute in minecraft:overworld run tp @a " + (n * 170 - 400) + " " + (n % 3 == 0 ? 225 : n % 3 == 1 ? 250 : 285) + " " + n * 90 + " " + n * 60 + " 0"));
            t.shot2("nube_" + n);
        }
        // las nubes al cruzar el 0: tienen que ser las mismas
        t.add("a un lado del 0", 2500, () -> t.cmd("execute in minecraft:overworld run tp @a -0.02 130 5 200 -14"));
        t.shot2("cero_a");
        t.add("al otro lado", 100, () -> t.cmd("execute in minecraft:overworld run tp @a 0.02 130 5 200 -14"));
        t.shot2("cero_b");
        // el Nether: lava que cae, y la mano por delante
        t.add("ir al nether", 15000, () -> t.cmd("execute in minecraft:the_nether run tp @a 0.5 61 -4 0 15"));
        t.add("lava", 6000, () -> {
            String e = "execute in minecraft:the_nether run ";
            t.cmd(e + "fill -10 60 -8 10 78 24 minecraft:air");
            t.cmd(e + "fill -10 59 -8 10 59 24 minecraft:netherrack");
            t.cmd(e + "fill -10 58 -8 10 58 24 minecraft:netherrack");
            t.cmd(e + "fill -6 59 2 6 59 16 minecraft:lava");
            t.cmd(e + "setblock 3 76 8 minecraft:lava");
            t.cmd(e + "fill -5 60 12 -3 74 12 minecraft:lava");
            t.cmd(e + "tp @a 0.02 61 -4 0 4");
        });
        t.shot2("lava_cae");
        t.add("cerca", 1500, () -> t.cmd("execute in minecraft:the_nether run tp @a 0.02 61 4.5 -35 -4"));
        t.shot2("lava_cae_cerca");
        t.add("lo mismo sin shaders", 600, () -> ShadersCore.prender(false));
        t.shot2("lava_cae_cerca_sin");
        t.add("otra vez con shaders", 600, () -> ShadersCore.prender(true));
        t.add("mano", 1500, () -> {
            t.hud(true);
            t.cmd("execute in minecraft:the_nether run tp @a 0.02 61 0 0 34");
        });
        t.shot2("lava_mano");
        t.add("cruza el 0", 100, () -> t.cmd("execute in minecraft:the_nether run tp @a -0.02 61 0 0 34"));
        t.shot2("lava_mano_cero");
        t.add("fin", 500, () -> {
            t.hud(true);
            t.check(ShadersCore.activos() && ShadersCore.aviso() == null, "llegaron al final sin fallos: " + ShadersCore.aviso());
        });
    }

    /** Caminar y girar en un mundo de verdad (el CI lo crea normal, no plano), en el día y en el End. */
    static void caminar(ClientTest.Script t) {
        if (!ShadersCore.hay()) {
            return;
        }
        var normal = net.minecraft.world.level.Level.OVERWORLD;
        // (en 1.21.1, soltar botín cierra el servidor de la prueba hasta recargar los datos)
        t.add("recargar", 6000, () -> t.cmd("reload"));
        t.add("preparar", 3000, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doWeatherCycle false");
            t.cmd("gamerule spawn_mobs false");         // (así se llaman en 26.x)
            t.cmd("gamerule advance_time false");
            t.cmd("gamerule advance_weather false");
            t.cmd("time set 2500");
            t.hud(false);
            var o = Minecraft.getInstance().options;
            o.renderDistance().set(12);
            o.bobView().set(true);
            o.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
            ShadersCore.calidad(ShadersCore.PATATA);
            ShadersCore.prender(false);
        });
        double[][] l = new double[2][];
        t.add("buscar", 200, () -> l[0] = mirador(normal, net.minecraft.world.level.biome.Biomes.PLAINS, new net.minecraft.core.BlockPos(0, 70, 0), 62, 110));
        // (sin campo: es el mundo plano de la prueba)
        t.add("ir", 60000, () -> ir(t, "overworld", l[0] = l[0] == null ? new double[]{0.5, -60, 0.5, 180} : l[0], -6));
        medir(t, "campo sin shaders");
        for (int q = 0; q < 3; q++) {
            int c = q;
            t.add("calidad", 3500, () -> {
                ShadersCore.prender(true);
                ShadersCore.calidad(c);
            });
            medir(t, "campo " + ShadersCore.CALIDADES[q]);
            t.add("medir por partes", 6000, () -> {
                ShadersCore.medir = true;
                ShadersCore.tiempos();
            });
            t.add("tiempos", 100, () -> t.log("TIEMPOS " + ShadersCore.CALIDADES[c] + " " + ShadersCore.tiempos()));
            t.add("sin medir", 50, () -> ShadersCore.medir = false);
            if (q > 0) {
                rafaga(t, "campo_" + ShadersCore.CALIDADES[q], 8, true, 0);
                t.add("volver", 1500, () -> ir(t, "overworld", l[0], -6));
                rafaga(t, "giro_" + ShadersCore.CALIDADES[q], 5, false, 4);
                t.add("volver", 1500, () -> ir(t, "overworld", l[0], -6));
            }
        }
        t.photo("sombras_sin_recorte", 9000, () -> {
            com.axeliscore.shaders.client.Enterrado.apagado = true;
            ShadersCore.medir = true;
            ShadersCore.tiempos();
        });
        t.add("tiempos", 9000, () -> {
            t.log("TIEMPOS completo pedazos=" + pedazos() + " " + ShadersCore.tiempos());
            com.axeliscore.shaders.client.Enterrado.apagado = false;
        });
        t.photo("sombras_con_recorte", 50, () -> t.log("TIEMPOS recortado pedazos=" + pedazos() + " " + ShadersCore.tiempos()));
        t.add("sin medir", 50, () -> ShadersCore.medir = false);
        t.photo("tarde_ultra", 4000, () -> t.cmd("time set 11800"));
        rafaga(t, "tarde", 6, true, 0);
        t.add("bosque", 200, () -> {
            t.cmd("time set 2500");
            l[1] = mirador(normal, net.minecraft.world.level.biome.Biomes.FOREST, new net.minecraft.core.BlockPos(0, 70, 0), 62, 110);
            l[1] = l[1] == null ? l[0] : l[1];
        });
        t.add("ir al bosque", 45000, () -> ir(t, "overworld", l[1], 0));
        t.photo("bosque_ultra", 3000, () -> {
        });
        medir(t, "bosque ultra");
        rafaga(t, "bosque", 4, true, 0);
        // el ajuste automático, fingiendo cuadros: baja un paso cada vez que van lentos, y los regresa cuando sobran
        float[] f = {20, 24, 29};
        for (int i = 0; i < 3; i++) {
            int n = i;
            t.add("van lentos", 0, () -> com.axeliscore.shaders.client.Ajuste.fingir = f[n]);
            t.waitFor("se aligera al paso " + (n + 1), 30000, () -> com.axeliscore.shaders.client.Ajuste.nivel() == n + 1);
            t.photo("ligero_" + (n + 1), 1500, () -> com.axeliscore.shaders.client.Ajuste.fingir = 60);
            t.add("medir", 6000, () -> {
                ShadersCore.tiempos();
                ShadersCore.medir = true;
            });
            t.add("medido", 50, () -> {
                t.log("TIEMPOS aligerado " + (n + 1) + " " + ShadersCore.tiempos());
                ShadersCore.medir = false;
            });
        }
        t.add("sobran", 0, () -> com.axeliscore.shaders.client.Ajuste.fingir = 200);
        t.waitFor("recupera un paso", 60000, () -> com.axeliscore.shaders.client.Ajuste.nivel() < 3);
        t.add("de verdad", 100, () -> com.axeliscore.shaders.client.Ajuste.fingir = 0);
        t.add("al End", 25000, () -> ir(t, "the_end", new double[]{-14.5, 72, 62.5, 208}, -16));
        rafaga(t, "end", 10, true, 0);
        t.add("fin", 500, () -> {
            t.check(ShadersCore.activos(), "llegaron al final sin fallos");
            t.check(ShadersCore.aviso() == null, "sin avisos: " + ShadersCore.aviso());
        });
    }

    static void shaders(ClientTest.Script t) {
        if (!ShadersCore.hay()) {
            t.add("sin shaders", 100, () -> t.log("ok: en esta versión del juego no hay shaders propios"));
            return;
        }
        t.add("recargar", 6000, () -> t.cmd("reload"));
        t.add("preparar", 3000, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doWeatherCycle false");
            t.cmd("gamerule randomTickSpeed 0");
            t.cmd("time set 3000");
            t.cmd("weather clear");
            t.cmd("kill @e[type=!player]");
            t.hud(false);
            // un lago con orilla de arena
            t.cmd("fill -14 -64 14 4 -61 30 minecraft:sandstone");
            t.cmd("fill -14 -61 14 4 -61 30 minecraft:sand");
            t.cmd("fill -12 -63 16 2 -61 28 minecraft:water");
            t.cmd("fill -9 -63 19 -5 -63 25 minecraft:gravel");
            t.cmd("setblock -2 -63 21 minecraft:seagrass");
            t.cmd("setblock -3 -63 23 minecraft:brain_coral_block");
            t.cmd("setblock -6 -62 22 minecraft:sea_lantern");
            // una casa con antorchas y ventanas
            t.cmd("fill 9 -60 14 17 -55 22 minecraft:oak_planks hollow");
            t.cmd("fill 9 -60 14 9 -56 14 minecraft:oak_log");
            t.cmd("fill 17 -60 14 17 -56 14 minecraft:oak_log");
            t.cmd("fill 8 -54 13 18 -54 23 minecraft:dark_oak_slab[type=bottom]");
            t.cmd("fill 11 -58 14 12 -57 14 minecraft:glass_pane[east=true,west=true]");
            t.cmd("fill 9 -58 17 9 -57 19 minecraft:glass_pane[north=true,south=true]");
            t.cmd("setblock 15 -60 14 minecraft:oak_door[half=lower,facing=south]");
            t.cmd("setblock 15 -59 14 minecraft:oak_door[half=upper,facing=south]");
            t.cmd("setblock 14 -57 13 minecraft:wall_torch[facing=north]");
            t.cmd("setblock 16 -57 13 minecraft:wall_torch[facing=north]");
            t.cmd("setblock 13 -56 18 minecraft:lantern[hanging=true]");
            t.cmd("setblock 7 -60 12 minecraft:campfire");
            t.cmd("setblock 20 -60 12 minecraft:glowstone");
            t.cmd("fill 20 -61 15 22 -61 18 minecraft:lava");
            t.cmd("setblock 5 -60 13 minecraft:red_stained_glass");
            t.cmd("setblock 5 -59 13 minecraft:blue_stained_glass");
            for (int i = 0; i < 40; i++) {
                int x = -16 + i * 7 % 40, z = 4 + i * 11 % 9;
                t.cmd("setblock " + x + " -60 " + z + " minecraft:" + new String[]{"grass", "short_grass", "poppy", "dandelion", "cornflower", "oxeye_daisy"}[i % 6]);
            }
            for (int i = 0; i < 6; i++) {
                t.cmd("setblock " + (-3 + i * 2) + " -60 12 minecraft:tall_grass[half=lower]");
                t.cmd("setblock " + (-3 + i * 2) + " -59 12 minecraft:tall_grass[half=upper]");
            }
            t.cmd("place feature minecraft:oak -14 -60 11");
            t.cmd("place feature minecraft:birch -17 -60 20");
            t.cmd("place feature minecraft:fancy_oak 5 -60 27");
            t.cmd("place feature minecraft:spruce 21 -60 27");
            t.cmd("place feature minecraft:oak 1 -60 33");
            t.cmd("place feature minecraft:birch -8 -60 33");
            t.cmd("summon minecraft:cow -2 -60 9 {NoAI:1b,Rotation:[150f,0f]}");
            t.cmd("summon minecraft:villager 11 -60 11 {NoAI:1b,Rotation:[190f,0f]}");
            // una cueva
            t.cmd("fill 26 -60 4 36 -54 14 minecraft:stone");
            t.cmd("fill 27 -60 4 35 -56 13 minecraft:air");
            t.cmd("setblock 30 -60 12 minecraft:torch");
            t.lookFrom(2.5, -58, -3.5, 1, -58.5, 20);
        });
        // con nubes, como las tiene cualquiera (la prueba las trae apagadas)
        t.add("nubes", 200, () -> net.minecraft.client.Minecraft.getInstance().options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY));
        t.photo("0_sin_shaders", 2500, () -> {
        });
        medir(t, "sin shaders");
        t.add("prender", 12000, () -> {
            ShadersCore.calidad(ShadersCore.MEDIA);
            ShadersCore.prender(true);
        });
        t.add("van", 100, () -> {
            t.check(ShadersCore.activos(), "los shaders están prendidos y sin fallos");
            //#if MC >= 26.3
            //$$ t.check(com.axeliscore.shaders.client.Mundo26.cuadros > 5, "salen cuadros completos (" + com.axeliscore.shaders.client.Mundo26.cuadros + ")");
            //$$ t.check(ShadersCore.aviso() == null, "sin avisos: " + ShadersCore.aviso());
            //$$ t.log("pedazos en el mapa de sombras: " + com.axeliscore.shaders.client.Mundo26.pedazos + ", programas cambiados: " + com.axeliscore.shaders.client.Mundo26.cambiados);
            //#elif MC >= 26.1
            //$$ t.check(com.axeliscore.shaders.client.Pantalla26.pedidos > 5, "se pide el efecto de pantalla");
            //#else
            t.check(Sombreado.cuadros > 5, "salen cuadros completos (" + Sombreado.cuadros + ")");
            t.log("pedazos en el mapa de sombras: " + Sombreado.pedazos);
            //#endif
        });
        for (int c = 0; c < ShadersCore.CALIDADES.length; c++) {
            int q = c;
            t.add("calidad " + q, 2500, () -> ShadersCore.calidad(q));
            medir(t, "con shaders (" + ShadersCore.CALIDADES[c] + ")");
        }
        porCalidad(t, "1_dia", 100, () -> {
        });
        porCalidad(t, "1_nubes", 1200, () -> t.lookFrom(2.5, -58, -3.5, 4, -48, 20));
        porCalidad(t, "2_casa", 1200, () -> t.lookFrom(13.5, -58.5, 5.5, 13.2, -57.5, 16));
        porCalidad(t, "2_criaturas", 1500, () -> {
            t.cmd("summon minecraft:horse 6 -60 8 {NoAI:1b,Tame:1b,Rotation:[120f,0f],ArmorItem:{id:\"minecraft:diamond_horse_armor\",Count:1b}}");
            t.cmd("summon minecraft:sheep 9 -60 9 {NoAI:1b,Color:14b,Rotation:[200f,0f]}");
            t.cmd("setblock 7 -60 11 minecraft:chest[facing=north]");
            t.lookFrom(7, -58.6, 3.5, 7.5, -59.4, 9);
        });
        porCalidad(t, "3_lago", 1200, () -> t.lookFrom(-5, -58.8, 12, -5, -61, 24));
        t.photo("3_bajo_el_agua", 1500, () -> t.lookFrom(-5, -63, 18, -5, -61.8, 25));
        t.photo("4_cueva", 1200, () -> t.lookFrom(31, -60, 5.5, 30, -59.2, 12));
        porCalidad(t, "4_dentro_casa", 1200, () -> t.lookFrom(15.5, -59, 20.5, 11, -58, 15));
        porCalidad(t, "5_atardecer", 1800, () -> {
            t.cmd("time set 12200");
            t.lookFrom(10, -58, 8.5, -8, -57, 14);
        });
        // mirando al sol entre los árboles
        porCalidad(t, "5_contraluz", 1800, () -> {
            t.cmd("time set 11000");
            t.lookFrom(-7, -59, 13.5, -18, -56.5, 14.5);
        });
        t.photo("5_atardecer_lago", 1200, () -> {
            t.cmd("time set 12200");
            t.lookFrom(6.5, -59.5, 22, -8, -60.5, 22);
        });
        porCalidad(t, "6_noche", 1800, () -> {
            t.cmd("time set 18000");
            t.lookFrom(10, -58, 2.5, 12, -58.5, 16);
        });
        porCalidad(t, "7_lluvia", 6000, () -> {
            t.cmd("time set 6000");
            t.cmd("weather rain");
            t.lookFrom(2.5, -58, -3.5, 1, -58.5, 20);
        });
        t.add("despejar", 5000, () -> t.cmd("weather clear"));
        t.add("ir al nether", 9000, () -> t.cmd("execute in minecraft:the_nether run tp @a 0 61 -4 0 15"));
        t.photo("9_nether", 3500, () -> {
            ShadersCore.calidad(ShadersCore.ULTRA);
            t.cmd("execute in minecraft:the_nether run fill -8 60 -8 12 72 20 minecraft:air");
            t.cmd("execute in minecraft:the_nether run fill -8 59 -8 12 59 20 minecraft:netherrack");
            t.cmd("execute in minecraft:the_nether run fill -6 59 2 6 59 16 minecraft:lava");
            t.cmd("execute in minecraft:the_nether run setblock 6 63 12 minecraft:glowstone");
            t.cmd("execute in minecraft:the_nether run tp @a 0 61 -4 0 15");
        });
        t.photo("9_mano", 5000, () -> {
            t.cmd("execute in minecraft:overworld run tp @a 10 -58 2.5 0 10");
            t.cmd("time set 18000");
            t.cmd("item replace entity @a weapon.mainhand with minecraft:torch");
            t.hud(true);
        });
        t.photo("9_ajustes", 1500, () -> {
            com.axeliscore.ui.AjustesScreen.pestana = 3;
            com.axeliscore.ui.ScreenRegistry.open(com.axeliscore.ui.AjustesScreen.ID);
        });
        t.add("cerrar ajustes", 300, () -> {
            com.axeliscore.ui.AjustesScreen.pestana = 0;
            com.axeliscore.plat.client.Screens.close();
        });
        // recargar los recursos (F3 + T) y los gráficos "fabulosos" no los rompen
        t.add("F3 T", 15000, () -> Minecraft.getInstance().reloadResourcePacks());
        t.photo("9_recargado", 2500, () -> {
            t.cmd("time set 6000");
            t.cmd("clear @a");
            t.hud(false);
            t.check(ShadersCore.activos(), "siguen activos después de recargar los recursos");
        });
        //#if MC < 1.21.2
        t.photo("9_fabulosos", 5000, () -> {
            Minecraft.getInstance().options.graphicsMode().set(net.minecraft.client.GraphicsStatus.FABULOUS);
            Minecraft.getInstance().levelRenderer.allChanged();
            t.lookFrom(-5, -58.8, 12, -5, -61, 24);
        });
        t.add("elegantes", 3000, () -> {
            Minecraft.getInstance().options.graphicsMode().set(net.minecraft.client.GraphicsStatus.FANCY);
            Minecraft.getInstance().levelRenderer.allChanged();
        });
        //#endif
        t.add("apagar", 1500, () -> {
            t.check(ShadersCore.activos(), "llegaron al final sin fallos");
            ShadersCore.prender(false);
            t.cmd("time set 3000");
            t.cmd("clear @a");
            t.hud(false);
            t.lookFrom(2.5, -58, -3.5, 1, -58.5, 20);
        });
        t.photo("9_apagados", 1500, () -> {
        });
    }
}
