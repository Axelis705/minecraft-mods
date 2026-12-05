package com.navidad.client;

import com.axeliscore.test.ClientTest;
import com.navidad.Navidad;
import com.navidad.client.Grabadora.Toma;
import com.navidad.client.Grabadora.Vista;
import com.navidad.entidad.RegaloCayendo;
import com.navidad.entidad.TrineoSanta;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Las tomas para los videos de redes (escenario {@code navidad_video1}, se graban con el flujo "Grabar tomas"). Todo pasa en la aldea
 * de Santa ({@code /navidad aldea} en 0,-60,0, sobre un mundo plano nevado). Cada toma sale en su archivo (1-01, 1-02...).
 * <p>Video 1 · Nochebuena: el aviso del amanecer, la aurora y la estrella, el trineo con los renos, un regalo que se atrapa en el aire,
 * las galletas y los calcetines, la medianoche (Santa se come las galletas y deja regalos), "¡Feliz Navidad!" y abrir una caja.
 */
final class VideoNavidad {
    private VideoNavidad() {
    }

    /** Dónde está el pino de Navidad del jugador (dentro de la casa de Santa) y la mesa de las galletas. */
    static final BlockPos PINO = new BlockPos(-3, -60, -24), GALLETAS = new BlockPos(4, -59, -23);

    static Vec3 v(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    /** Hacia dónde queda algo en el cielo (como lo dibuja CieloNavidad): az en radianes (pi = norte), el = elevación. */
    static Vec3 cielo(Vec3 ojo, double az, double el) {
        return ojo.add(Math.sin(az) * Math.cos(el) * 60, Math.sin(el) * 60, Math.cos(az) * Math.cos(el) * 60);
    }

    static void grabar(ClientTest.Script t, Toma toma) {
        if (!Grabadora.quiere(toma.nombre)) {
            t.add("sin grabar " + toma.nombre, 50, () -> {
            });
            return;
        }
        t.add("grabar " + toma.nombre, 100, () -> Grabadora.grabar(toma));
        t.waitFor("grabó " + toma.nombre, 40 * 60 * 1000L, () -> !Grabadora.ocupada());
    }

    static <T extends Entity> T cerca(Class<T> c, Vec3 de) {
        T mejor = null;
        double d = Double.MAX_VALUE;
        for (var e : Minecraft.getInstance().level.entitiesForRendering()) {
            if (c.isInstance(e) && e.isAlive() && e.position().distanceToSqr(de) < d) {
                d = e.position().distanceToSqr(de);
                mejor = c.cast(e);
            }
        }
        return mejor;
    }

    static void clicBloque(BlockPos bp, Direction cara, Vec3 donde) {
        Minecraft mc = Minecraft.getInstance();
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(donde, cara, bp, false));
        mc.player.swing(InteractionHand.MAIN_HAND);
    }

    static void registrar() {
        ClientTest.scenario(Navidad.MODID + "_video1", VideoNavidad::video1);
        ClientTest.scenario(Navidad.MODID + "_video1_antes", VideoNavidad::antes);
    }

    // ------------------------------------------------------------------ el set: la aldea, tu pino y la mesa de las galletas

    static void set(ClientTest.Script t) {
        t.add("preparar", 2500, () -> {
            com.navidad.Fiestas.automatico = false;
            t.cmd("gamemode creative @a");
            t.cmd("clear @a");
            t.cmd("time set 6000");
            t.cmd("weather clear");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule doWeatherCycle false");
            t.cmd("gamerule sendCommandFeedback false");
            t.cmd("navidad temporada si");
            t.cmd("navidad krampus visitas no");
            t.cmd("navidad ciclo dias 4");
            t.cmd("kill @e[type=!player]");
            t.cmd("tp @a 0.5 -60 0.5 0 0");
        });
        t.add("aldea", 8000, () -> t.cmd("navidad aldea sin_gente"));
        t.add("casa de santa", 1500, () -> {
            // fuera el pino de adorno y sus regalos; la mesa de galletas se vuelve una barra de madera (para que la caja quepa junto)
            t.cmd("fill -5 -60 -25 -2 -57 -24 minecraft:air");
            t.cmd("fill 4 -60 -23 4 -58 -23 minecraft:air");
            t.cmd("fill 3 -60 -23 5 -60 -23 minecraft:spruce_slab[type=top]");
            t.cmd("tp @a -2.5 -60 -19.5 200 20");
            t.cmd("item replace entity @p weapon.mainhand with navidad:pino_navidad");
        });
        t.add("poner el pino", 1200, () -> clicBloque(PINO.below(), Direction.UP, v(PINO.getX() + 0.5, PINO.getY(), PINO.getZ() + 0.5)));
        String[] ads = {"adorno_esfera_roja", "adorno_esfera_azul", "adorno_esfera_dorada", "adorno_baston", "adorno_mono",
                "adorno_campanita", "adorno_copo", "adorno_galleta", "adorno_pina", "adorno_cristal", "adorno_pajarito",
                "adorno_pinguino", "adorno_renito", "adorno_esfera_roja", "adorno_esfera_dorada", "adorno_copo", "adorno_campanita",
                "adorno_esfera_azul", "adorno_baston", "adorno_cristal", "adorno_galleta", "adorno_esfera_roja"};
        for (int k = 0; k < ads.length; k++) {
            final int kk = k;
            t.add("adorno " + k, 200, () -> t.cmd("item replace entity @p weapon.mainhand with navidad:" + ads[kk]));
            t.add("colgar " + k, 200, () -> {
                float[] q = com.navidad.arbol.PuntosArbol.LUGARES[(kk * 8 + 3) % com.navidad.arbol.PuntosArbol.LUGARES.length];
                float e = com.navidad.arbol.PinoNavidad.ESCALA;
                double y = PINO.getY() + q[1] * e;
                BlockPos bp = new BlockPos(PINO.getX(), PINO.getY() + Math.min(2, (int) Math.floor(q[1] * e)), PINO.getZ());
                clicBloque(bp, Direction.SOUTH, v(PINO.getX() + 0.5 + q[0] * e, y, PINO.getZ() + 0.5 + q[2] * e));
            });
        }
        for (String x : new String[]{"adorno_luces", "adorno_luces", "adorno_guirnalda", "adorno_guirnalda", "punta_estrella"}) {
            t.add("poner " + x, 300, () -> t.cmd("item replace entity @p weapon.mainhand with navidad:" + x));
            t.add("clic " + x, 300, () -> clicBloque(PINO.above(), Direction.SOUTH, v(PINO.getX() + 0.5, PINO.getY() + 1.8, PINO.getZ() + 1.0)));
        }
        t.add("manos vacías", 500, () -> t.cmd("item replace entity @p weapon.mainhand with minecraft:air"));
    }

    // ------------------------------------------------------------------ Video 1: Nochebuena

    static void video1(ClientTest.Script t) {
        set(t);
        t.add("hud", 200, () -> t.hud(false));

        // 1-01 · el aviso del amanecer: la aldea al salir el sol y "¡Mañana es Nochebuena!" en la barra
        t.add("amanecer", 4000, () -> {
            t.cmd("time set 23250");
            t.cmd("gamerule doDaylightCycle true");
            t.cmd("tp @a 0.5 -60 6.5 180 0");
        });
        grabar(t, new Toma("1-01", 8F, Grabadora.mover(v(-17, -47, 26), v(-12, -50.5, 18), v(0.5, -52, -2), v(0.5, -54, -6), 8F))
                .conTextos()
                .en(1.2F, () -> Prueba.sv(sp -> sp.displayClientMessage(Component.translatable("navidad.ciclo.falta_una")
                        .withStyle(ChatFormatting.AQUA), true))));
        t.add("soltar 1", 300, Grabadora::soltar);

        // 1-02 · Nochebuena de noche: la aurora y la estrella de Navidad (de la aurora, al norte, a la estrella, al sureste)
        t.add("nochebuena", 2500, () -> {
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("navidad nochebuena");
        });
        t.add("de noche", 6000, () -> t.cmd("time set 17500"));
        Vec3 ojo2 = v(0.5, -57.2, 14.5);
        grabar(t, new Toma("1-02", 12F, s -> {
            float k = s / 12F;
            k = k * k * (3 - 2 * k);
            double az = Math.PI - k * (Math.PI * 0.75), el = 0.30 + 0.32 * k;
            return new Vista(ojo2, cielo(ojo2, az, el));
        }));
        t.add("soltar 2", 300, Grabadora::soltar);

        // 1-00 · el gancho: Santa cruza el cielo de la aldea con la aurora atrás (pasa de izquierda a derecha)
        t.add("trineo gancho", 300, () -> {
            t.cmd("kill @e[type=navidad:trineo_santa]");
            t.cmd("kill @e[type=navidad:regalo_cayendo]");
            t.cmd("tp @a 0.5 -60 38.5 0 0");
        });
        t.add("viene", 50, () -> Prueba.sv(sp -> com.navidad.Fiestas.trineoDesde(sp.serverLevel(), sp, 0, 70)));
        grabar(t, new Toma("1-00", 12F, Grabadora.mover(v(-2.5, -59.3, 63), v(2.5, -59.1, 61.5), v(-3, -46, 30), v(4, -45.5, 30), 12F)));
        t.add("soltar 3", 300, Grabadora::soltar);

        // 1-03 · el trineo con los 8 renos, de cerca (la cámara va a su lado) · 1-04 · un regalo en paracaídas que se atrapa en el aire
        t.add("otra pasada", 4000, () -> {
            t.cmd("kill @e[type=navidad:trineo_santa]");
            t.cmd("kill @e[type=navidad:regalo_cayendo]");
            t.cmd("kill @e[type=minecraft:item]");
            t.cmd("tp @a 0.5 -60 38.5 180 -40");
        });
        t.add("viene otra vez", 50, () -> Prueba.sv(sp -> com.navidad.Fiestas.trineoDesde(sp.serverLevel(), sp, 0, 46)));
        grabar(t, new Toma("1-03", 10F, Grabadora.sigue(() -> cerca(TrineoSanta.class, Minecraft.getInstance().player.position()),
                v(-5.5, -1.8, 11.5), v(5, 0.6, 0), Grabadora.fija(v(0.5, -57, 50), v(-20, -38, 38)))));
        Vec3[] ini = new Vec3[1];
        Vista[] ultima = new Vista[1];
        grabar(t, new Toma("1-04", 9F, s -> {
            Minecraft mc = Minecraft.getInstance();
            if (ini[0] == null) {
                ini[0] = mc.player.getEyePosition();
            }
            RegaloCayendo r = cerca(RegaloCayendo.class, ini[0]);
            TrineoSanta tr = cerca(TrineoSanta.class, ini[0]);
            if (r == null) {
                return ultima[0] != null ? ultima[0] : new Vista(ini[0], tr != null ? tr.position() : ini[0].add(0, 10, -2));
            }
            Vec3 g = r.getPosition(mc.getFrameTime());
            Vec3 hacia = new Vec3(g.x - ini[0].x, 0, g.z - ini[0].z);
            Vec3 h = hacia.lengthSqr() < 0.01 ? new Vec3(0, 0, -1) : hacia.normalize();
            // primero lo ve bajar; luego sube volando hacia él y lo atrapa
            float k = Math.max(0, Math.min(1, (s - 1.5F) / 4F));
            k = k * k * (3 - 2 * k);
            Vec3 cerca = g.subtract(h.scale(2.0)).add(0, -0.6, 0);
            ultima[0] = new Vista(ini[0].lerp(cerca, k), g.add(0, 0.2, 0));
            return ultima[0];
        }).primeraPersona().seguida().en(0.1F, () -> {
            Minecraft.getInstance().player.getAbilities().flying = true;
        }).en(5.8F, () -> {
            Minecraft mc = Minecraft.getInstance();
            RegaloCayendo r = cerca(RegaloCayendo.class, mc.player.getEyePosition());
            if (r != null) {
                mc.gameMode.attack(mc.player, r);
                mc.player.swing(InteractionHand.MAIN_HAND);
                Navidad.LOGGER.info("NAVIDAD_GRABAR atrapé un regalo a {} bloques", String.format(java.util.Locale.ROOT, "%.1f",
                        r.position().distanceTo(mc.player.getEyePosition())));
            }
        }));
        t.add("soltar 4", 300, Grabadora::soltar);

        // 1-05 · las galletas y la leche para Santa (con los calcetines colgados en la chimenea)
        t.add("adentro", 3000, () -> {
            t.cmd("kill @e[type=navidad:trineo_santa]");
            t.cmd("kill @e[type=navidad:regalo_cayendo]");
            t.cmd("kill @e[type=minecraft:item]");
            t.cmd("time set 16500");
            t.cmd("tp @a 2.5 -60 -19.5 180 10");
            t.cmd("item replace entity @p weapon.mainhand with navidad:galletas_leche");
        });
        grabar(t, new Toma("1-05", 9F, Grabadora.mover(v(1.2, -58.4, -19.6), v(3.6, -58.4, -20.4), v(0.3, -57.9, -26), v(4.4, -59.2, -23), 4.5F))
                .primeraPersona().conTextos()
                .en(5.2F, () -> clicBloque(GALLETAS.below(), Direction.UP, v(4.5, -59.0, -22.6))));
        t.add("soltar 5", 300, Grabadora::soltar);

        // 1-06 · medianoche: Santa se come las galletas (plato con migajas y una caja) y deja regalos bajo tu pino
        t.add("medianoche", 2500, () -> {
            t.cmd("item replace entity @p weapon.mainhand with minecraft:air");
            t.cmd("time set 17000");
            t.cmd("tp @a 0.5 -60 -19.5 180 10");
        });
        grabar(t, new Toma("1-06", 12F, Grabadora.mover(v(0.6, -57.6, -18.4), v(0.4, -57.9, -19.6), v(0.6, -59.2, -24.5), v(0.4, -59.4, -24.5), 12F))
                .en(2.0F, () -> t.cmd("navidad galletas"))
                .en(6.5F, () -> t.cmd("navidad arbol")));
        t.add("soltar 6", 300, Grabadora::soltar);

        // 1-08 · abrir la caja que dejó Santa junto al plato
        t.add("frente a la caja", 2500, () -> t.cmd("tp @a 3.0 -60 -20.6 180 30"));
        grabar(t, new Toma("1-08", 8F, s -> {
            BlockPos c = buscarCaja(new BlockPos(4, -59, -23));
            Vec3 bc = c == null ? v(3.5, -58.8, -22.5) : v(c.getX() + 0.5, c.getY() + 0.3, c.getZ() + 0.5);
            float k = Math.min(1F, s / 8F);
            return new Vista(bc.add(-0.3, 1.15 - 0.15 * k, 2.4 - 0.5 * k), bc.add(0, 0.25 + 0.4 * k, 0));
        }).primeraPersona().conTextos()
                .en(1.5F, () -> {
                    BlockPos caja = buscarCaja(new BlockPos(4, -59, -23));
                    if (caja != null) {
                        clicBloque(caja, Direction.UP, v(caja.getX() + 0.5, caja.getY() + 0.5, caja.getZ() + 0.5));
                    }
                    Navidad.LOGGER.info("NAVIDAD_GRABAR caja {}", caja);
                }));
        t.add("soltar 8", 300, Grabadora::soltar);

        // 1-07 · a la mañana siguiente: "¡Feliz Navidad!" con confeti, frente al pino gigante de la plaza
        t.add("mañana", 3000, () -> {
            t.cmd("time set 23600");
            t.cmd("clear @a");
            t.cmd("kill @e[type=navidad:trineo_santa]");
            t.cmd("kill @e[type=navidad:regalo_cayendo]");
            SantaAviso.limpiar();
            t.cmd("gamerule doDaylightCycle true");
            t.cmd("tp @a 0.5 -60 17.5 180 -12");
        });
        t.add("sin aviso de santa", 200, SantaAviso::limpiar);
        grabar(t, new Toma("1-07", 8F, Grabadora.mover(v(0.5, -58.4, 17.5), v(0.5, -58.3, 16.2), v(0.5, -52.5, 0.5), v(0.5, -52, 0.5), 8F))
                .primeraPersona().sinMano().conTextos().sinAvisos()
                .en(1.0F, () -> Prueba.sv(com.navidad.Ciclo::felizNavidad)));
        t.add("soltar 7", 300, Grabadora::soltar);
        t.add("fin video 1", 500, () -> t.cmd("gamerule doDaylightCycle false"));
    }

    /** La caja de regalo llena más cerca de un lugar (en el cliente). */
    static BlockPos buscarCaja(BlockPos cerca) {
        var l = Minecraft.getInstance().level;
        BlockPos mejor = null;
        double d = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(cerca.offset(-3, -2, -3), cerca.offset(3, 2, 3))) {
            if (l.getBlockEntity(p) instanceof com.navidad.bloque.CajaRegaloBE && p.distSqr(cerca) < d) {
                d = p.distSqr(cerca);
                mejor = p.immutable();
            }
        }
        return mejor;
    }

    // ------------------------------------------------------------------ Video 1 · el "antes": un mundo normal, sin Navidad

    /** El lugar de las tomas del "antes" (lo busca el servidor: pasto sin árboles cerca). */
    static volatile BlockPos LUGAR = new BlockPos(400, -60, 400);

    /** ¿Hay un árbol (tronco u hojas) cerca de este lugar? */
    static boolean arbolCerca(net.minecraft.server.level.ServerLevel l, BlockPos p, int r) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-r, 0, -r), p.offset(r, 9, r))) {
            var st = l.getBlockState(q);
            if (st.is(net.minecraft.tags.BlockTags.LOGS) || st.is(net.minecraft.tags.BlockTags.LEAVES)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 1-09 "ANTES" (4 s): una llanura normal de día, sin nada del mod (sin temporada: ni nieve ni gorros), cámara quieta desde arriba como
     * en la 1-01. 1-10 "EL CAMBIO" (5 s): en primera persona, en ese mismo lugar, pone una caja de regalo en el pasto y casi en seguida
     * se corta. 1-10b: lo mismo con el árbol de Navidad de adorno (por si prefieren el pino). Se graba en un mundo plano de llanura con
     * pasto, flores y árboles (flujo "Grabar tomas" con bioma plains, piso grass_block y naturaleza si).
     */
    static void antes(ClientTest.Script t) {
        t.add("preparar", 2500, () -> {
            com.navidad.Fiestas.automatico = false;
            t.cmd("gamemode creative @a");
            t.cmd("clear @a");
            t.cmd("navidad temporada no");
            t.cmd("navidad krampus visitas no");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule doWeatherCycle false");
            t.cmd("gamerule sendCommandFeedback false");
            t.cmd("weather clear");
            t.cmd("time set 124000");
            t.cmd("kill @e[type=!player]");
            t.cmd("tp @a 400.5 -60 400.5 180 30");
        });
        t.add("hud", 6000, () -> t.hud(false));
        t.add("buscar lugar", 1500, () -> Prueba.sv(sp -> {
            var l = sp.serverLevel();
            BlockPos mejor = null;
            for (int r = 0; r <= 64 && mejor == null; r += 8) {
                for (int dx = -r; dx <= r && mejor == null; dx += 8) {
                    for (int dz = -r; dz <= r && mejor == null; dz += 8) {
                        BlockPos p = new BlockPos(400 + dx, -60, 400 + dz);
                        // pasto debajo, el lugar libre y sin árboles cerca (la cámara de la 1-09 queda al suroeste)
                        if (l.getBlockState(p.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) && !arbolCerca(l, p, 5)
                                && !arbolCerca(l, p.offset(-10, 0, 14), 6)) {
                            mejor = p;
                        }
                    }
                }
            }
            LUGAR = mejor != null ? mejor : new BlockPos(400, -60, 400);
            Navidad.LOGGER.info("NAVIDAD_GRABAR lugar del antes {}", LUGAR);
        }));
        t.add("unos robles y animales (como una llanura de verdad)", 1500, () -> {
            BlockPos p = LUGAR;
            int[][] robles = {{9, -13}, {-7, -21}, {21, -7}, {15, -31}, {-16, -6}, {30, -24}, {-3, -38}};
            for (int[] r : robles) {
                t.cmd("place feature minecraft:oak " + (p.getX() + r[0]) + " -60 " + (p.getZ() + r[1]));
            }
            t.cmd("summon minecraft:sheep " + (p.getX() + 9.5) + " -60 " + (p.getZ() - 8.5));
            t.cmd("summon minecraft:cow " + (p.getX() - 8.5) + " -60 " + (p.getZ() - 12.5));
            t.cmd("summon minecraft:cow " + (p.getX() + 14.5) + " -60 " + (p.getZ() - 2.5));
            t.cmd("summon minecraft:sheep " + (p.getX() + 3.5) + " -60 " + (p.getZ() - 17.5));
        });
        t.add("sin pasto alto en el lugar", 600, () -> {
            BlockPos p = LUGAR;
            t.cmd("setblock " + p.getX() + " " + p.getY() + " " + p.getZ() + " minecraft:air");
            t.cmd("tp @a " + (p.getX() + 0.5) + " -60 " + (p.getZ() + 2.6) + " 180 40");
        });
        // 1-09 · ANTES: quieta, desde arriba hacia el centro (como la 1-01)
        grabar(t, new Toma("1-09", 4F, s -> {
            Vec3 c = Vec3.atBottomCenterOf(LUGAR);
            return new Vista(c.add(-13.5, 11.5, 21), c.add(0, 0.6, -1.5));
        }));
        t.add("soltar 9", 300, Grabadora::soltar);
        // 1-10 · EL CAMBIO: pone una caja de regalo en el pasto y se corta enseguida
        t.add("con el regalo", 1200, () -> {
            t.cmd("item replace entity @p weapon.mainhand with navidad:caja_regalo");
            BlockPos p = LUGAR;
            t.cmd("tp @a " + (p.getX() + 0.5) + " -60 " + (p.getZ() + 2.6) + " 180 40");
        });
        grabar(t, cambio("1-10", 0F));
        t.add("soltar 10", 300, Grabadora::soltar);
        // 1-10b · lo mismo con el árbol de Navidad de adorno
        t.add("quitar el regalo", 600, () -> {
            BlockPos p = LUGAR;
            t.cmd("setblock " + p.getX() + " " + p.getY() + " " + p.getZ() + " minecraft:air");
            t.cmd("item replace entity @p weapon.mainhand with navidad:arbol_navidad");
        });
        t.add("en su lugar", 1200, () -> {
            BlockPos p = LUGAR;
            t.cmd("tp @a " + (p.getX() + 0.5) + " -60 " + (p.getZ() + 2.6) + " 180 40");
        });
        grabar(t, cambio("1-10b", 0.9F));
        t.add("soltar 10b", 300, Grabadora::soltar);
    }

    /**
     * Primera persona: mira el pasto, baja la vista al lugar y pone lo que trae en la mano a los 4.2 s (la toma dura 5 s). Con la
     * interfaz "a la vista" pero filtrada (sin barra, mira ni nombres): con F1 Minecraft tampoco dibuja la mano. {@code alto}: a qué
     * altura del objeto mira al final (para que el árbol quepa).
     */
    static Toma cambio(String nombre, float alto) {
        return new Toma(nombre, 5F, s -> {
            Vec3 c = Vec3.atBottomCenterOf(LUGAR);
            float k = Math.min(1F, s / 3.8F);
            k = k * k * (3 - 2 * k);
            Vec3 ojo = c.add(0, 1.62, 2.1);
            Vec3 mira = c.add(0.35 - 0.35 * k, 0.9 - (0.9 - alto) * k, -2.5 + 2.5 * k);
            return new Vista(ojo, mira);
        }).primeraPersona().conTextos().sinAvisos().en(4.2F, () -> {
            BlockPos p = LUGAR;
            clicBloque(p.below(), Direction.UP, v(p.getX() + 0.5, p.getY(), p.getZ() + 0.5));
            Navidad.LOGGER.info("NAVIDAD_GRABAR puesto en {}", p);
        });
    }
}
