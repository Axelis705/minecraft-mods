package com.calendario;

import com.calendario.Fechas.Cumple;
import com.calendario.Fechas.Evento;
import com.calendario.bloque.BloqueCalendario;
import com.calendario.plat.JugadorPrueba;
import com.calendario.plat.Plat;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * /calendario (abre el calendario), /calendario cumple (elegir o cambiar tu cumpleaños) y, para operadores: eventos del servidor,
 * festejar a alguien y la prueba del CI ("PRUEBA_CALENDARIO ...").
 */
public final class Comandos {
    private Comandos() {
    }

    static void registrar(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(Calendario.MODID)
                .executes(c -> {
                    Cumples.abrir(c.getSource().getPlayerOrException());
                    return 1;
                })
                .then(Commands.literal("cumple").executes(c -> {
                    Cumples.preguntar(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("evento").requires(Plat::isOp)
                        .then(Commands.literal("agregar")
                                .then(Commands.argument("dia", IntegerArgumentType.integer(1, 31))
                                        .then(Commands.argument("mes", IntegerArgumentType.integer(1, 12))
                                                .then(Commands.argument("texto", StringArgumentType.greedyString()).executes(c -> {
                                                    int dia = IntegerArgumentType.getInteger(c, "dia"), mes = IntegerArgumentType.getInteger(c, "mes");
                                                    if (!Fechas.valida(dia, mes)) {
                                                        c.getSource().sendFailure(Component.translatable(Calendario.MODID + ".evento.fecha_mala"));
                                                        return 0;
                                                    }
                                                    String t = StringArgumentType.getString(c, "texto");
                                                    Datos.agregarEvento(c.getSource().getServer(), new Evento(dia, mes, t.length() > 100 ? t.substring(0, 100) : t));
                                                    c.getSource().sendSuccess(() -> Component.translatable(Calendario.MODID + ".evento.agregado", t), true);
                                                    return 1;
                                                })))))
                        .then(Commands.literal("quitar").then(Commands.argument("numero", IntegerArgumentType.integer(1)).executes(c -> {
                            boolean ok = Datos.quitarEvento(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "numero") - 1);
                            if (ok) {
                                c.getSource().sendSuccess(() -> Component.translatable(Calendario.MODID + ".evento.quitado"), true);
                            } else {
                                c.getSource().sendFailure(Component.translatable(Calendario.MODID + ".evento.no_existe"));
                            }
                            return ok ? 1 : 0;
                        })))
                        .then(Commands.literal("lista").executes(c -> {
                            List<Evento> l = Datos.eventos(c.getSource().getServer());
                            if (l.isEmpty()) {
                                c.getSource().sendSuccess(() -> Component.translatable(Calendario.MODID + ".evento.ninguno"), false);
                            }
                            for (int i = 0; i < l.size(); i++) {
                                Evento e = l.get(i);
                                int n = i + 1;
                                c.getSource().sendSuccess(() -> Component.literal(n + ". " + e.dia() + "/" + e.mes() + " - " + e.texto()), false);
                            }
                            return 1;
                        })))
                .then(Commands.literal("festejar").requires(Plat::isOp).then(Commands.argument("jugador", EntityArgument.player()).executes(c -> {
                    Cumples.festejar(EntityArgument.getPlayer(c, "jugador"));
                    return 1;
                })))
                .then(Commands.literal("prueba").requires(Plat::isOp).executes(c -> {
                    prueba(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()));
                    return 1;
                })));
    }

    // ------------------------------------------------------------------------------------------------ prueba del CI

    private static void si(boolean b, String que, Object detalle) {
        if (b) {
            Calendario.LOGGER.info("PRUEBA_CALENDARIO {} ok", que);
        } else {
            Calendario.LOGGER.info("PRUEBA_CALENDARIO_FALLO {} {}", que, detalle);
        }
    }

    static void prueba(ServerLevel level, BlockPos sp) {
        MinecraftServer s = level.getServer();
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withLevel(level).withSuppressedOutput(),
                String.format(java.util.Locale.ROOT, "forceload add %d %d %d %d", sp.getX() - 16, sp.getZ() - 16, sp.getX() + 48, sp.getZ() + 48));
        Tareas.en(20, () -> pruebaYa(level, sp));
    }

    private static void pruebaYa(ServerLevel level, BlockPos sp) {
        MinecraftServer s = level.getServer();
        int x0 = sp.getX() + 6, z0 = sp.getZ() + 6;
        BlockPos b = new BlockPos(x0, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0), z0);
        Calendario.LOGGER.info("PRUEBA_CALENDARIO inicio en {}", b);
        // 1) fechas
        LocalDate d = LocalDate.of(2027, 2, 20);
        boolean fechas = Fechas.valida(29, 2) && !Fechas.valida(31, 4) && Fechas.proxima(d, 29, 2).equals(LocalDate.of(2027, 2, 28))
                && Fechas.proxima(d, 10, 1).equals(LocalDate.of(2028, 1, 10)) && Fechas.fiestasDe(25, 12).size() == 1
                && Fechas.fiestasDe(2, 11).size() == 1 && Fechas.fiestasDe(10, 5).size() == 1;
        List<Fechas.Cosa> prox = Fechas.proximas(LocalDate.of(2026, 10, 30), List.of(new Cumple(UUID.randomUUID(), "Ana", 1, 11)), List.of(), 4);
        fechas &= prox.size() == 4 && prox.get(0).texto().equals("halloween") && prox.get(1).tipo() == Fechas.Cosa.CUMPLE
                && prox.get(2).texto().equals("muertos") && prox.get(3).texto().equals("nochebuena");
        si(fechas, "fechas", prox);
        // 2) guardar y volver a leer los cumpleaños
        UUID a = UUID.fromString("00000000-0000-0000-0000-00000000000a");
        Datos.ponerCumple(s, a, "Prueba_A", 14, 2);
        Datos.agregarEvento(s, new Evento(3, 3, "Torneo de pesca"));
        Datos.recargar(s);
        Cumple ca = Datos.cumple(s, a);
        si(ca != null && ca.dia() == 14 && ca.mes() == 2 && ca.nombre().equals("Prueba_A") && !Datos.eventos(s).isEmpty(), "datos_guardar", ca);
        // 3) el paquete de datos va y viene igual
        Red.Datos msg = new Red.Datos(true, false, 5, 7, Datos.cumples(s), Datos.eventos(s));
        FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        msg.escribir(buf);
        Red.Datos vuelta = Red.Datos.leer(buf);
        si(vuelta.equals(msg) && buf.readableBytes() == 0, "red_datos", vuelta);
        // 4) elegir el cumpleaños (una fecha que no existe no se guarda)
        ServerPlayer f = JugadorPrueba.de(level);
        f.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 0, 0);
        Cumples.elegir(f, 31, 4);
        boolean malo = Datos.cumple(s, f.getUUID()) == null;
        Cumples.elegir(f, 15, 9);
        Cumple cf = Datos.cumple(s, f.getUUID());
        si(malo && cf != null && cf.dia() == 15 && cf.mes() == 9, "elegir_cumple", cf);
        // 5) el calendario de pared: cuelga de una pared, marca el mes de verdad y se cae si quitas la pared
        BlockPos pared = b.offset(4, 1, 0), cal = pared.north();
        level.setBlock(pared, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(cal, Registro.CALENDARIO.get().defaultBlockState().setValue(BloqueCalendario.FACING, Direction.NORTH)
                .setValue(BloqueCalendario.MES, BloqueCalendario.mesDeHoy() % 12 + 1), 3);
        BlockState st = level.getBlockState(cal);
        st.randomTick(level, cal, RandomSource.create(1));
        si(level.getBlockState(cal).is(Registro.CALENDARIO.get()) && level.getBlockState(cal).getValue(BloqueCalendario.MES) == BloqueCalendario.mesDeHoy(),
                "bloque_mes", level.getBlockState(cal));
        level.setBlock(pared, Blocks.AIR.defaultBlockState(), 3);
        si(!level.getBlockState(cal).is(Registro.CALENDARIO.get()), "bloque_se_cae", level.getBlockState(cal));
        // 6) la fiesta: regalos y cohetes
        int antes = Cumples.fiestas;
        Cumples.festejar(f);
        Tareas.en(25, () -> {
            int cohetes = level.getEntitiesOfClass(FireworkRocketEntity.class, new AABB(f.blockPosition()).inflate(10)).size();
            si(cohetes > 0, "fiesta_cohetes", "cohetes=" + cohetes);
        });
        Tareas.en(50, () -> {
            boolean pastel = false, gorro = false;
            for (int i = 0; i < f.getInventory().getContainerSize(); i++) {
                Item it = f.getInventory().getItem(i).getItem();
                pastel |= it == net.minecraft.world.item.Items.CAKE;
                gorro |= Registro.GORROS.stream().anyMatch(g -> g.get() == it);
            }
            si(Cumples.fiestas == antes + 1 && pastel && gorro, "fiesta_regalos", "pastel=" + pastel + " gorro=" + gorro);
            si(LocalDate.now().toString().equals(Datos.festejado(s, f.getUUID())), "fiesta_una_vez", Datos.festejado(s, f.getUUID()));
            Calendario.LOGGER.info("PRUEBA_CALENDARIO fin");
        });
    }
}
