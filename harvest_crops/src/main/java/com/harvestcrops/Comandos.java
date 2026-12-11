package com.harvestcrops;

import com.axeliscore.AxelisCore;
import com.axeliscore.arma.ArmaDef;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.plat.Plat;
import com.harvestcrops.arma.ArmasGranja;
import com.harvestcrops.economia.Dinero;
import com.harvestcrops.enemigo.Cuervo;
import com.harvestcrops.enemigo.Plaga;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.granja.Granjas;
import com.harvestcrops.oleada.Oleadas;
import com.harvestcrops.registry.ModRegistry;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.UUID;

/**
 * {@code /harvest_crops} y sus comandos de prueba (operadores): una granja de prueba con cultivos, empezar la oleada ya, dinero, todas
 * las armas, un cuervo de un tipo y forzar el final de una oleada.
 */
public final class Comandos {
    private static final String M = HarvestCrops.MODID;

    private Comandos() {
    }

    public static void registrar(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(M).executes(c -> {
                    c.getSource().sendSuccess(() -> Component.translatable(M + ".hola", AxelisCore.version()), false);
                    LOGGER_OK();
                    return 1;
                })
                .then(Commands.literal("campo").requires(Plat::isOp)
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(c -> campo(c.getSource(), BlockPosArgument.getBlockPos(c, "pos"), 8))
                                .then(Commands.argument("radio", IntegerArgumentType.integer(3, 20))
                                        .executes(c -> campo(c.getSource(), BlockPosArgument.getBlockPos(c, "pos"), IntegerArgumentType.getInteger(c,
                                                "radio"))))))
                // Odelín (pruebas): que llegue con el que lo pide, cambiar su paso en la historia o que grite algo
                .then(Commands.literal("odelin").requires(Plat::isOp).executes(c -> {
                    com.harvestcrops.odelin.Historia.llamar(c.getSource().getPlayerOrException());
                    return 1;
                }).then(Commands.literal("hablar").executes(c -> {
                    var p = c.getSource().getPlayerOrException();
                    var o = com.harvestcrops.odelin.Historia.buscar(c.getSource().getServer());
                    if (o == null) {
                        return 0;
                    }
                    com.harvestcrops.odelin.Historia.hablarCon(p, o);
                    return 1;
                })))
                .then(Commands.literal("tienda").requires(Plat::isOp).executes(c -> conGranja(c.getSource(), (l, g) -> {
                    var cam = com.harvestcrops.tienda.Tiendas.camioneta(l, g);
                    if (cam != null) {
                        return 0;
                    }
                    g.tienda = null;
                    return com.harvestcrops.tienda.Tiendas.traer(l, g, false) != null ? 1 : 0;
                })))
                .then(Commands.literal("historia").requires(Plat::isOp).then(Commands.argument("paso", IntegerArgumentType.integer(0, 7)).executes(c -> {
                    var p = c.getSource().getPlayerOrException();
                    com.harvestcrops.economia.Dinero.datos(p).putInt("historia", IntegerArgumentType.getInteger(c, "paso"));
                    if (IntegerArgumentType.getInteger(c, "paso") == 0) {
                        com.harvestcrops.economia.Dinero.datos(p).remove("odelin_viene");
                        com.harvestcrops.economia.Dinero.datos(p).remove("sembrados");
                    }
                    com.axeliscore.data.PlayerStore.save(p, M);
                    return 1;
                })))
                .then(Commands.literal("grito").requires(Plat::isOp).then(Commands.argument("clave", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(c -> {
                            HarvestCrops.NET.toPlayer(c.getSource().getPlayerOrException(), new com.harvestcrops.net.MsgGrito(M + "."
                                    + com.mojang.brigadier.arguments.StringArgumentType.getString(c, "clave"), ""));
                            return 1;
                        })))
                .then(Commands.literal("temporada").requires(Plat::isOp).executes(c -> conGranja(c.getSource(), (l, g) -> {
                    Granjas.empezarTemporada(l, g);
                    return 1;
                })))
                .then(Commands.literal("oleada").requires(Plat::isOp).executes(c -> conGranja(c.getSource(), (l, g) -> {
                    if (g.estado == Granja.Estado.OLEADA) {
                        return 0;
                    }
                    if (g.estado == Granja.Estado.QUIETA) {
                        Granjas.empezarTemporada(l, g);
                    }
                    Granjas.empezarOleada(l, g);
                    return 1;
                }))
                        .then(Commands.argument("numero", IntegerArgumentType.integer(1, 10)).executes(c -> conGranja(c.getSource(), (l, g) -> {
                            g.oleada = IntegerArgumentType.getInteger(c, "numero");
                            if (g.estado == Granja.Estado.QUIETA) {
                                Granjas.empezarTemporada(l, g);
                            }
                            if (g.estado != Granja.Estado.OLEADA) {
                                Granjas.empezarOleada(l, g);
                            }
                            return 1;
                        }))))
                .then(Commands.literal("calma").requires(Plat::isOp)
                        .then(Commands.argument("segundos", IntegerArgumentType.integer(0, 3600)).executes(c -> {
                            Granjas.prueba = IntegerArgumentType.getInteger(c, "segundos");
                            c.getSource().sendSuccess(() -> Component.literal("calma=" + Granjas.prueba + " s"), true);
                            return 1;
                        })))
                .then(Commands.literal("tiempo").requires(Plat::isOp)
                        .then(Commands.argument("segundos", IntegerArgumentType.integer(1, 3600)).executes(c -> conGranja(c.getSource(), (l, g) -> {
                            g.falta = IntegerArgumentType.getInteger(c, "segundos") * 20;
                            return 1;
                        }))))
                .then(Commands.literal("matar").requires(Plat::isOp).executes(c -> conGranja(c.getSource(), (l, g) -> {
                    int n = 0;
                    for (UUID id : new ArrayList<>(g.enemigos)) {
                        Entity e = l.getEntity(id);
                        if (e instanceof net.minecraft.world.entity.LivingEntity p && e instanceof com.harvestcrops.enemigo.Enemigo) {
                            Plat.hurt(p, l.damageSources().genericKill(), Math.max(1000F, p.getMaxHealth() * 10F)); // los jefes de la oleada 10 traen más de 1000
                            n++;
                        }
                    }
                    g.cola.clear();
                    g.porSalir = 0;
                    HarvestCrops.LOGGER.info("HARVEST_PRUEBA matados {}", n);
                    return n;
                })))
                .then(Commands.literal("comerse_todo").requires(Plat::isOp).executes(c -> conGranja(c.getSource(), (l, g) -> {
                    for (BlockPos p : new ArrayList<>(g.cultivos)) {
                        Granjas.perder(l, g, p);
                    }
                    return 1;
                })))
                .then(Commands.literal("estado").executes(c -> conGranja(c.getSource(), (l, g) -> {
                    String s = "estado=" + g.estado + " oleada=" + g.oleada + " falta=" + g.falta / 20 + "s enemigos=" + g.enemigos.size() + " porSalir="
                            + g.porSalir + " cultivos=" + g.cultivos.size() + " jugadores=" + g.jugadoresAhora + " temporadas=" + g.temporadas;
                    HarvestCrops.LOGGER.info("HARVEST_ESTADO {}", s);
                    c.getSource().sendSuccess(() -> Component.literal(s), false);
                    return 1;
                })))
                .then(Commands.literal("cuervo").requires(Plat::isOp)
                        .then(Commands.argument("tipo", StringArgumentType.word()).suggests((c, b) -> {
                            for (Cuervo.Tipo t : Cuervo.Tipo.values()) {
                                b.suggest(t.name().toLowerCase(java.util.Locale.ROOT));
                            }
                            return b.buildFuture();
                        }).then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(c -> cuervo(c.getSource(), StringArgumentType.getString(c, "tipo"), BlockPosArgument.getBlockPos(c, "pos"), -1))
                                .then(Commands.argument("quieto_mirando", IntegerArgumentType.integer(0, 359))
                                        .executes(c -> cuervo(c.getSource(), StringArgumentType.getString(c, "tipo"), BlockPosArgument.getBlockPos(c, "pos"),
                                                IntegerArgumentType.getInteger(c, "quieto_mirando")))))))
                .then(Commands.literal("defensa").requires(Plat::isOp)
                        .then(Commands.argument("tipo", StringArgumentType.word()).suggests((c, b) -> {
                            for (com.harvestcrops.defensa.Defensa df : com.harvestcrops.defensa.Defensa.values()) {
                                b.suggest(df.id);
                            }
                            return b.buildFuture();
                        }).then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> conGranja(c.getSource(), (l, g) -> {
                            com.harvestcrops.defensa.Defensa df = com.harvestcrops.defensa.Defensa.porId(StringArgumentType.getString(c, "tipo"));
                            BlockPos p = BlockPosArgument.getBlockPos(c, "pos");
                            if (df == null || !g.dentro(p)) {
                                return 0;
                            }
                            l.setBlock(p, ModRegistry.DEFENSAS.get(df).get().defaultBlockState(), 3);
                            if (l.getBlockEntity(p) instanceof com.harvestcrops.defensa.DefensaBE be && c.getSource().getEntity() instanceof ServerPlayer sp) {
                                be.dueno = sp.getUUID();
                                be.changed();
                            }
                            if (!g.defensas.contains(p)) {
                                g.defensas.add(p.immutable());
                            }
                            HarvestCrops.LOGGER.info("HARVEST_DEFENSA {} en {}", df.id, p);
                            return 1;
                        })))))
                .then(Commands.literal("jefe").requires(Plat::isOp)
                        .executes(c -> jefe(c.getSource(), -1))
                        .then(Commands.argument("quieto_mirando", IntegerArgumentType.integer(0, 359))
                                .executes(c -> jefe(c.getSource(), IntegerArgumentType.getInteger(c, "quieto_mirando")))))
                // el Espantapájaros Maldito (pruebas): dormido en el centro, despierto, o quieto (sin IA) mirando hacia esos grados (fotos)
                .then(Commands.literal("espantajo").requires(Plat::isOp)
                        .executes(c -> espantajo(c.getSource(), "dormido", 0))
                        .then(Commands.literal("despierto").executes(c -> espantajo(c.getSource(), "despierto", 0)))
                        .then(Commands.literal("quieto").then(Commands.argument("mirando", IntegerArgumentType.integer(0, 359))
                                .executes(c -> espantajo(c.getSource(), "quieto", IntegerArgumentType.getInteger(c, "mirando")))))
                        .then(Commands.literal("pose").then(Commands.argument("clip", StringArgumentType.word())
                                .executes(c -> pose(c.getSource(), StringArgumentType.getString(c, "clip"))))))
                // el jefe más cercano hace ese ataque ya / pasa a esa fase (pruebas)
                .then(Commands.literal("ataque").requires(Plat::isOp).then(Commands.argument("id", StringArgumentType.word())
                        .executes(c -> ataque(c.getSource(), StringArgumentType.getString(c, "id")))))
                .then(Commands.literal("fase").requires(Plat::isOp).then(Commands.argument("n", IntegerArgumentType.integer(0, 2))
                        .executes(c -> fase(c.getSource(), IntegerArgumentType.getInteger(c, "n")))))
                .then(Commands.literal("dinero").requires(Plat::isOp)
                        .then(Commands.argument("cuanto", IntegerArgumentType.integer(-1000000, 1000000))
                                .executes(c -> dinero(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "cuanto")))
                                .then(Commands.argument("jugador", EntityArgument.player())
                                        .executes(c -> dinero(EntityArgument.getPlayer(c, "jugador"), IntegerArgumentType.getInteger(c, "cuanto"))))))
                .then(Commands.literal("armas").requires(Plat::isOp).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    for (ArmaDef a : ArmasGranja.TODAS) {
                        Dinero.datos(p).putBoolean("tiene_" + a.id.getPath(), true);
                        Plat.give(p, new ItemStack(ModRegistry.get(a.id.getPath())));
                    }
                    PlayerStore.save(p, M);
                    return 1;
                })));
    }

    private static void LOGGER_OK() {
        HarvestCrops.LOGGER.info("PRUEBA_HARVEST_CROPS_OK {}", AxelisCore.version());
    }

    private interface ConGranja {
        int hacer(ServerLevel l, Granja g);
    }

    private static int conGranja(CommandSourceStack src, ConGranja f) {
        ServerLevel l = src.getLevel();
        Granja g = null;
        double md = Double.MAX_VALUE;
        for (Granja o : Granjas.todas(l.getServer())) {
            if (!o.dim.equals(Granjas.dim(l))) {
                continue;
            }
            double dd = src.getPosition().distanceToSqr(o.pos.getX() + 0.5, o.pos.getY(), o.pos.getZ() + 0.5);
            if (dd < md) {
                md = dd;
                g = o;
            }
        }
        if (g == null) {
            src.sendFailure(Component.translatable(M + ".cmd.sin_granja"));
            return 0;
        }
        return f.hacer(l, g);
    }

    /** Suelta un cuervo de un tipo en la granja más cercana. {@code quieto} >= 0: se queda en el aire mirando hacia esos grados (fotos). */
    private static int cuervo(CommandSourceStack src, String tipo, BlockPos p, int quieto) {
        return conGranja(src, (l, g) -> {
            Cuervo.Tipo t;
            try {
                t = Cuervo.Tipo.valueOf(tipo.toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                return 0;
            }
            if (g.estado != Granja.Estado.OLEADA) {
                // fuera de una oleada se van: para verlos se pone la granja en oleada sin cola
                g.estado = Granja.Estado.OLEADA;
                g.cultivosInicio = g.cultivos.size();
                g.ticksOleada = 0;
            }
            Plaga e = Oleadas.uno(l, g, t, p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
            if (e != null && quieto >= 0) {
                e.setNoAi(true);
                e.setYRot(quieto);
                e.setYHeadRot(quieto);
                e.setYBodyRot(quieto);
            }
            return 1;
        });
    }

    /** El Rey Cuervo sobre la granja más cercana. {@code quieto} >= 0: se queda en el aire mirando hacia esos grados (fotos). */
    private static int jefe(CommandSourceStack src, int quieto) {
        return conGranja(src, (l, g) -> {
            if (g.estado != Granja.Estado.OLEADA) {
                g.estado = Granja.Estado.OLEADA;
                g.cultivosInicio = g.cultivos.size();
                g.ticksOleada = 0;
            }
            com.harvestcrops.enemigo.ReyCuervo r = Plat.create(ModRegistry.REY_CUERVO.get(), l);
            if (r == null) {
                return 0;
            }
            r.moveTo(g.centro().getX() + 0.5, g.pos.getY() + 6, g.centro().getZ() - 6.5, quieto >= 0 ? quieto : 0, 0);
            r.unirse(g, Oleadas.multVida(g));
            if (quieto >= 0) {
                r.setNoAi(true);
                r.setYHeadRot(quieto);
                r.setYBodyRot(quieto);
            }
            l.addFreshEntity(r);
            g.enemigos.add(r.getUUID());
            HarvestCrops.LOGGER.info("HARVEST_JEFE rey_cuervo llega a {}", g.pos);
            return 1;
        });
    }

    /** El Espantapájaros Maldito en la granja más cercana ({@code modo}: "dormido", "despierto" o "quieto"). */
    private static int espantajo(CommandSourceStack src, String modo, int mirando) {
        return conGranja(src, (l, g) -> {
            if (g.estado != Granja.Estado.OLEADA) {
                g.estado = Granja.Estado.OLEADA;
                g.cultivosInicio = g.cultivos.size();
                g.ticksOleada = 0;
            }
            com.harvestcrops.enemigo.Espantajo e = Oleadas.espantajo(l, g);
            if (e == null) {
                return 0;
            }
            if (!modo.equals("dormido")) {
                e.despierto();
            }
            if (modo.equals("quieto")) {
                e.setNoAi(true);
                e.setYRot(mirando);
                e.setYHeadRot(mirando);
                e.setYBodyRot(mirando);
            }
            return 1;
        });
    }

    /** El jefe del Core más cercano (Rey Cuervo o Espantapájaros), o null. */
    private static com.axeliscore.combat.Jefe jefeCerca(CommandSourceStack src) {
        net.minecraft.world.phys.Vec3 c = src.getPosition();
        var lista = new ArrayList<>(src.getLevel().getEntitiesOfClass(com.axeliscore.combat.Jefe.class, new net.minecraft.world.phys.AABB(c.x - 64,
                c.y - 64, c.z - 64, c.x + 64, c.y + 64, c.z + 64), e -> e.isAlive()));
        lista.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(c)));
        return lista.isEmpty() ? null : lista.get(0);
    }

    /** El Espantapájaros más cercano hace esa animación (para las fotos). */
    private static int pose(CommandSourceStack src, String clip) {
        if (!(jefeCerca(src) instanceof com.harvestcrops.enemigo.Espantajo e)) {
            return 0;
        }
        e.playAction(clip);
        HarvestCrops.LOGGER.info("HARVEST_PRUEBA pose {}", clip);
        return 1;
    }

    private static int ataque(CommandSourceStack src, String id) {
        com.axeliscore.combat.Jefe j = jefeCerca(src);
        if (j == null) {
            return 0;
        }
        com.axeliscore.combat.Ataque a = j instanceof com.harvestcrops.enemigo.Espantajo e ? e.ataquePrueba(id)
                : j instanceof com.harvestcrops.enemigo.ReyCuervo r ? r.ataquePrueba(id) : j.buscarAtaque(id);
        if (a == null) {
            src.sendFailure(Component.literal("?: " + id));
            return 0;
        }
        net.minecraft.world.entity.LivingEntity t = j.getTarget() != null ? j.getTarget() : src.getLevel().getNearestPlayer(j, 64);
        j.empezar(a, t);
        HarvestCrops.LOGGER.info("HARVEST_PRUEBA ataque {}", id);
        return 1;
    }

    private static int fase(CommandSourceStack src, int n) {
        com.axeliscore.combat.Jefe j = jefeCerca(src);
        if (j == null) {
            return 0;
        }
        j.forzarFase(n);
        HarvestCrops.LOGGER.info("HARVEST_PRUEBA fase {}", n);
        return 1;
    }

    private static int dinero(ServerPlayer p, int n) {
        Dinero.sumar(p, n, "comando");
        return 1;
    }

    /** Una granja de prueba: tierra arada con agua en cruz, trigo, zanahorias y papas de varias edades, y la campana en medio. */
    private static int campo(CommandSourceStack src, BlockPos c, int r) {
        ServerLevel l = src.getLevel();
        java.util.Random rnd = new java.util.Random(c.asLong());
        BlockState[] plantas = {Blocks.WHEAT.defaultBlockState(), Blocks.CARROTS.defaultBlockState(), Blocks.POTATOES.defaultBlockState(),
                Blocks.BEETROOTS.defaultBlockState()};
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                BlockPos p = c.offset(dx, -1, dz);
                if (dx * dx + dz * dz > r * r) {
                    continue;
                }
                for (int up = 0; up <= 4; up++) {
                    l.setBlock(p.above(up + 1), Blocks.AIR.defaultBlockState(), 2);
                }
                boolean agua = (dx == 0 || dz == 0) && (Math.abs(dx) + Math.abs(dz)) % 4 == 2;
                if (agua) {
                    l.setBlock(p, Blocks.WATER.defaultBlockState(), 3);
                    continue;
                }
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    l.setBlock(p, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                    continue;
                }
                l.setBlock(p, Blocks.FARMLAND.defaultBlockState(), 3);
                BlockState pl = plantas[Math.floorMod(dx / 3 + dz / 3 * 7, plantas.length)];
                if (pl.getBlock() instanceof CropBlock cb) {
                    pl = cb.getStateForAge(Math.min(cb.getMaxAge(), 2 + rnd.nextInt(cb.getMaxAge())));
                }
                l.setBlock(p.above(), pl, 3);
            }
        }
        // la granja nace sola con los cultivos (sin campana): la zona abarca el campo
        Granja g = Granjas.en(l, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0);
        if (g == null) {
            g = Granjas.nueva(l, c, r + 2, src.getEntity() instanceof ServerPlayer sp ? sp : null);
        } else if (src.getEntity() instanceof ServerPlayer sp) {
            g.miembros.add(sp.getUUID());
        }
        Granjas.contar(l, g);
        HarvestCrops.LOGGER.info("HARVEST_PRUEBA campo en {} radio {} cultivos={}", c, g.radio, g.cultivos.size());
        return g == null ? 0 : 1;
    }
}
