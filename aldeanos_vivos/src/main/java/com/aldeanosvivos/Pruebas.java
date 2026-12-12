package com.aldeanosvivos;

import com.aldeanosvivos.plat.JugadorPrueba;
import com.aldeanosvivos.plat.Plat;
import com.aldeanosvivos.plat.Tipos;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
//#if MC >= 26.1
//$$ import net.minecraft.world.entity.animal.golem.IronGolem;
//#else
import net.minecraft.world.entity.animal.IronGolem;
//#endif

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * /aldeanos_vivos prueba (operadores): prueba los globos, los escondites, sentarse en la orilla, el golem (avienta niños y regala flores)
 * y las escondidas (con un jugador de mentira y solo entre niños); escribe "PRUEBA_ALDEANOS ..." en el registro (el CI lo revisa).
 */
public final class Pruebas {
    /** Mientras corre la prueba no empiezan juegos solos (para que no se mezclen). */
    public static boolean activa;
    /** Partes de la prueba que faltan por terminar (las escondidas y el golem que carga al niño). */
    private static int faltan;

    private static void terminar() {
        if (--faltan <= 0) {
            AldeanosVivos.LOGGER.info("PRUEBA_ALDEANOS fin");
        }
    }

    private Pruebas() {
    }

    static void registrar(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(AldeanosVivos.MODID).requires(Plat::isOp)
                .then(Commands.literal("prueba").executes(c -> {
                    correr(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()));
                    return 1;
                })));
    }

    private static void si(boolean b, String que, Object detalle) {
        if (b) {
            AldeanosVivos.LOGGER.info("PRUEBA_ALDEANOS {} ok", que);
        } else {
            AldeanosVivos.LOGGER.info("PRUEBA_ALDEANOS_FALLO {} {}", que, detalle);
        }
    }

    private static void cmd(ServerLevel level, String c) {
        var s = level.getServer();
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withLevel(level).withSuppressedOutput(), c);
    }

    public static Mob nuevo(ServerLevel level, net.minecraft.world.entity.EntityType<?> tipo, double x, double y, double z, boolean nino) {
        Mob m = (Mob) Plat.create(tipo, level);
        m.moveTo(x, y, z, 0, 0);
        if (nino && m instanceof AgeableMob a) {
            a.setAge(-24000);
        }
        m.setPersistenceRequired();
        level.addFreshEntity(m);
        return m;
    }

    /** En 26.x no hay chunks de aparición siempre cargados: primero se carga la zona a la fuerza y se espera un segundo. */
    static void correr(ServerLevel level, BlockPos sp) {
        cmd(level, String.format(Locale.ROOT, "forceload add %d %d %d %d", sp.getX() - 16, sp.getZ() - 16, sp.getX() + 64, sp.getZ() + 64));
        cmd(level, "time set 1000");
        cmd(level, "weather clear");
        cmd(level, "gamerule doDaylightCycle false");
        activa = true;
        Tareas.en(20, () -> correrYa(level, sp));
    }

    /** Un cubo de bloques (para las casitas y la orilla). */
    private static void cubo(ServerLevel level, BlockPos a, int dx, int dy, int dz, net.minecraft.world.level.block.Block b) {
        for (int x = 0; x < dx; x++) {
            for (int y = 0; y < dy; y++) {
                for (int z = 0; z < dz; z++) {
                    level.setBlock(a.offset(x, y, z), b.defaultBlockState(), 2);
                }
            }
        }
    }

    static void correrYa(ServerLevel level, BlockPos sp) {
        faltan = 2;
        int x0 = sp.getX() + 8, z0 = sp.getZ() + 8;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
        BlockPos b = new BlockPos(x0, y, z0);
        AldeanosVivos.LOGGER.info("PRUEBA_ALDEANOS inicio en {}", b);
        for (int dx = -14; dx < 44; dx++) {
            for (int dz = -14; dz < 44; dz++) {
                level.setBlock(b.offset(dx, -1, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int dy = 0; dy < 7; dy++) {
                    level.setBlock(b.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        level.getEntitiesOfClass(Mob.class, new AABB(b).inflate(60, 12, 60)).forEach(Mob::discard);
        // A) patio de las escondidas: casitas y un seto alrededor de la base
        cubo(level, b.offset(5, 0, -1), 2, 3, 3, Blocks.STONE_BRICKS);
        cubo(level, b.offset(-6, 0, 1), 2, 3, 3, Blocks.OAK_PLANKS);
        cubo(level, b.offset(-1, 0, 6), 3, 3, 2, Blocks.STONE_BRICKS);
        cubo(level, b.offset(1, 0, -7), 3, 3, 2, Blocks.OAK_PLANKS);
        cubo(level, b.offset(-5, 0, -5), 3, 2, 1, Blocks.OAK_LEAVES);
        // B) la orilla: una torre de 5x5 de 4 de alto (se cae por los cuatro lados)
        BlockPos torre = b.offset(26, 0, 0);
        cubo(level, torre, 5, 4, 5, Blocks.STONE);
        // C) el golem
        BlockPos g0 = b.offset(26, 0, 22);
        ServerPlayer f = JugadorPrueba.de(level);
        f.moveTo(g0.getX() + 0.5, g0.getY(), g0.getZ() + 3.5, 180, 0);
        f.getInventory().clearContent();

        // 1) globo
        Mob v0 = nuevo(level, Tipos.VILLAGER, b.getX() + 12.5, b.getY(), b.getZ() + 12.5, false);
        int antes = Globos.mostrados;
        Globos.decir(v0, 30, AldeanosVivos.MODID + ".escondidas.listos");
        long globos = level.getEntitiesOfClass(Display.TextDisplay.class, v0.getBoundingBox().inflate(1, 2, 1),
                e -> Tipos.etiquetas(e).contains(Globos.TAG)).size();
        si(Globos.mostrados > antes && globos == 1, "globo", "mostrados=" + (Globos.mostrados - antes) + " cerca=" + globos);
        Tareas.en(50, () -> {
            long quedan = level.getEntitiesOfClass(Display.TextDisplay.class, v0.getBoundingBox().inflate(1, 2, 1),
                    e -> Tipos.etiquetas(e).contains(Globos.TAG)).size();
            si(quedan == 0, "globo_se_va", "quedan=" + quedan);
            v0.discard();
        });

        // 2) escondites: que no se vean desde la base
        Mob k0 = nuevo(level, Tipos.VILLAGER, b.getX() + 0.5, b.getY(), b.getZ() + 0.5, true);
        Tareas.en(6, () -> {
            Vec3 ojo = Vec3.atBottomCenterOf(b).add(0, 0.85, 0);
            List<BlockPos> lugares = Escondidas.lugares(level, b, ojo, 3, k0);
            boolean ocultos = lugares.stream().noneMatch(p -> Escondidas.visible(level, ojo, Vec3.atBottomCenterOf(p).add(0, 0.75, 0), k0));
            si(lugares.size() >= 2 && ocultos, "lugares_escondidos", lugares + " ocultos=" + ocultos);
            k0.discard();
        });

        // 3) la orilla: buscarla, sentarse con las piernas colgando, levantarse en el borde
        Tareas.en(8, () -> {
            Mob v1 = nuevo(level, Tipos.VILLAGER, torre.getX() + 2.5, torre.getY() + 4, torre.getZ() + 2.5, false);
            Tareas.en(6, () -> {
                Horizonte.Lugar lu = Horizonte.buscar(level, v1, true);
                si(lu != null && lu.dir() == Direction.WEST && lu.pie().getY() == torre.getY() + 4, "orilla", lu);
                if (lu == null) {
                    v1.discard();
                    return;
                }
                boolean ok = Horizonte.sentar(v1, lu, level.getGameTime() + 2000);
                si(ok && v1.isPassenger() && v1.getVehicle() instanceof Asiento, "sentado", "ok=" + ok + " vehiculo=" + v1.getVehicle());
                Tareas.en(10, () -> {
                    double esperadoX = lu.pie().getX() + 0.5 - (0.5 + Horizonte.BORDE * 0.9375), esperadoY = lu.pie().getY() - 0.703 + 0.03;
                    boolean bien = Math.abs(v1.getX() - esperadoX) < 0.06 && Math.abs(v1.getY() - esperadoY) < 0.06 && v1.isPassenger()
                            && Math.abs(net.minecraft.util.Mth.wrapDegrees(v1.yBodyRot - 90F)) < 10;
                    si(bien, "sentado_en_la_orilla", String.format(Locale.ROOT, "x=%.3f (%.3f) y=%.3f (%.3f) giro=%.1f", v1.getX(), esperadoX,
                            v1.getY(), esperadoY, v1.yBodyRot));
                    Horizonte.levantar(v1);
                    Tareas.en(5, () -> {
                        boolean parado = !v1.isPassenger() && Math.abs(v1.getY() - lu.pie().getY()) < 0.1
                                && level.getEntitiesOfClass(Asiento.class, new AABB(lu.pie()).inflate(3)).isEmpty();
                        si(parado, "se_levanta", "y=" + v1.getY() + " pasajero=" + v1.isPassenger());
                        v1.discard();
                    });
                });
            });
        });

        // 3b) sin orillas cerca (en el llano), al atardecer se sienta en el pasto mirando al poniente, con las piernas estiradas
        Tareas.en(10, () -> {
            Mob v2 = nuevo(level, Tipos.VILLAGER, b.getX() + 10.5, b.getY(), b.getZ() + 30.5, false);
            Tareas.en(6, () -> {
                Horizonte.Lugar lu = Horizonte.buscar(level, v2, true);
                si(lu != null && lu.suelo() && lu.dir() == Direction.WEST, "pasto", lu);
                if (lu == null) {
                    v2.discard();
                    return;
                }
                boolean ok = Horizonte.sentar(v2, lu, level.getGameTime() + 2000);
                Tareas.en(10, () -> {
                    double esperadoY = lu.pie().getY() - 0.703 + Horizonte.PIERNA * 0.9375;
                    boolean bien = ok && v2.getVehicle() instanceof Asiento && Math.abs(v2.getY() - esperadoY) < 0.06;
                    si(bien, "sentado_en_el_pasto", String.format(Locale.ROOT, "y=%.3f (%.3f) pasajero=%s", v2.getY(), esperadoY,
                            v2.isPassenger()));
                    Horizonte.levantar(v2);
                    v2.discard();
                });
            });
        });

        // 4) el golem: avienta a un niño, ofrece una flor (al jugador y luego a un niño)
        Tareas.en(14, () -> {
            IronGolem g = (IronGolem) nuevo(level, Tipos.IRON_GOLEM, g0.getX() + 0.5, g0.getY(), g0.getZ() + 0.5, false);
            Mob k = nuevo(level, Tipos.VILLAGER, g0.getX() + 1.8, g0.getY(), g0.getZ() + 0.5, true);
            Tareas.en(4, () -> {
                int l0 = Golem.lanzados;
                Golem.lanzar(g, k);
                si(Golem.lanzados > l0 && k.getDeltaMovement().y > 0.3, "golem_lanza", "vy=" + k.getDeltaMovement().y);
                Golem.ofrecer(g, f);
                si(g.getOfferFlowerTick() > 0, "golem_ofrece", "tick=" + g.getOfferFlowerTick());
                Golem.tomar(f, g);
                int amapolas = 0;
                for (int i = 0; i < f.getInventory().getContainerSize(); i++) {
                    if (f.getInventory().getItem(i).is(Items.POPPY)) {
                        amapolas += f.getInventory().getItem(i).getCount();
                    }
                }
                si(amapolas == 1 && g.getOfferFlowerTick() == 0, "golem_flor_jugador", "amapolas=" + amapolas + " tick=" + g.getOfferFlowerTick());
                g.offerFlower(true);
                Golem.tomarNino(g, k);
                si(k.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.POPPY) && g.getOfferFlowerTick() == 0, "golem_flor_nino",
                        k.getItemBySlot(EquipmentSlot.MAINHAND));
                Tareas.en(10, () -> {
                    g.discard();
                    k.discard();
                });
            });
        });

        // 4b) el golem carga a un niño como a un bebé: lo levanta, lo avienta y lo cacha varias veces, y lo baja donde estaba
        Tareas.en(40, () -> {
            IronGolem g = (IronGolem) nuevo(level, Tipos.IRON_GOLEM, g0.getX() - 7.5, g0.getY(), g0.getZ() + 0.5, false);
            Mob k = nuevo(level, Tipos.VILLAGER, g0.getX() - 7.5, g0.getY(), g0.getZ() + 2.3, true);
            Tareas.en(4, () -> {
                int c0 = Golem.cargados, b0 = Golem.bajados, l0 = Golem.lanzados;
                double y0 = k.getY();
                boolean ok = Golem.cargar(g, k);
                Tareas.en(Golem.LEVANTAR + 4, () -> si(ok && Golem.cargados > c0 && k.isNoGravity() && k.getY() > y0 + 1.6,
                        "golem_levanta", String.format(Locale.ROOT, "ok=%s alto=%.2f", ok, k.getY() - y0)));
                Tareas.en(300, () -> {
                    boolean bien = Golem.bajados > b0 && !k.isNoGravity() && Math.abs(k.getY() - y0) < 0.2 && Golem.lanzados - l0 >= 3
                            && !k.getPersistentData().contains(Golem.CARGADO);
                    si(bien, "golem_carga_y_baja", String.format(Locale.ROOT, "aventado=%d bajado=%d alto=%.2f",
                            Golem.lanzados - l0, Golem.bajados - b0, k.getY() - y0));
                    g.discard();
                    k.discard();
                    terminar();
                });
            });
        });

        // 5) escondidas contigo (el jugador de mentira cuenta y los encuentra a todos: le regalan la corona)
        Tareas.en(30, () -> {
            Escondidas.contar = 40;
            f.getInventory().clearContent();
            f.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 0, 0);
            List<Mob> ninos = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                ninos.add(nuevo(level, Tipos.VILLAGER, b.getX() + 0.5 + i * 0.7, b.getY(), b.getZ() + 1.5, true));
            }
            Tareas.en(4, () -> {
                int g1 = Escondidas.ganados;
                boolean ok = Escondidas.empezar(level, null, ninos, f);
                si(ok && Escondidas.juegos() == 1, "escondidas_empieza", "ok=" + ok + " juegos=" + Escondidas.juegos());
                Tareas.en(60, () -> {
                    for (Mob n : ninos) {
                        Escondidas.clic(f, n, InteractionHand.MAIN_HAND);
                    }
                    Tareas.en(12, () -> {
                        si(Escondidas.ganados > g1 && Escondidas.juegos() == 0, "escondidas_jugador",
                                "ganados=" + (Escondidas.ganados - g1) + " juegos=" + Escondidas.juegos());
                        long coronas = level.getEntitiesOfClass(ItemEntity.class, new AABB(b).inflate(16, 4, 16),
                                e -> e.getItem().is(Registro.CORONA.get())).size();
                        si(coronas == 1, "regalo_corona", "coronas=" + coronas);
                        ninos.forEach(Mob::discard);
                        level.getEntitiesOfClass(ItemEntity.class, new AABB(b).inflate(16, 4, 16)).forEach(ItemEntity::discard);
                        ninosSolos(level, b);
                    });
                });
            });
        });
    }

    /** 6) escondidas solo entre niños: uno cuenta y busca a los otros dos hasta encontrarlos. */
    private static void ninosSolos(ServerLevel level, BlockPos b) {
        Escondidas.contar = 40;
        Escondidas.buscarNino = 1000;
        Mob buscador = nuevo(level, Tipos.VILLAGER, b.getX() + 0.5, b.getY(), b.getZ() + 0.5, true);
        List<Mob> otros = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            otros.add(nuevo(level, Tipos.VILLAGER, b.getX() + 1.2 + i * 0.7, b.getY(), b.getZ() + 1.0, true));
        }
        Tareas.en(4, () -> {
            int e0 = Escondidas.encontradosTotal, t0 = Escondidas.terminados;
            boolean ok = Escondidas.empezar(level, buscador, otros, null);
            esperar(level, 0, () -> Escondidas.terminados > t0, () -> {
                int n = Escondidas.encontradosTotal - e0;
                si(ok && n == 2, "escondidas_ninos", "ok=" + ok + " encontrados=" + n);
                buscador.discard();
                otros.forEach(Mob::discard);
                Escondidas.contar = 200;
                Escondidas.buscarNino = 1400;
                activa = false;
                terminar();
            });
        });
    }

    /** Espera (revisando cada segundo, hasta 60 s) a que se cumpla algo y luego sigue. */
    private static void esperar(ServerLevel level, int n, java.util.function.BooleanSupplier cond, Runnable luego) {
        if (cond.getAsBoolean() || n >= 60) {
            luego.run();
            return;
        }
        Tareas.en(20, () -> esperar(level, n + 1, cond, luego));
    }
}
