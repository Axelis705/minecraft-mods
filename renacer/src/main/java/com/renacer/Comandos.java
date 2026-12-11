package com.renacer;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.renacer.altar.AltarTile;
import com.renacer.datos.Alma;
import com.renacer.datos.Almas;
import net.minecraft.command.CommandSource;
import net.minecraft.command.Commands;
import net.minecraft.command.ISuggestionProvider;
import net.minecraft.command.arguments.BlockPosArgument;
import net.minecraft.command.arguments.EntityArgument;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Comandos: {@code /mision <muerto> <jugador|todos>} (cualquiera) y {@code /renacer estado|modo|revivir|precio|comprar|probar|prueba}.
 */
public final class Comandos {
    private Comandos() {
    }

    private static final SuggestionProvider<CommandSource> MUERTOS = (c, b) -> {
        List<String> l = new ArrayList<>();
        for (Alma a : Almas.get(c.getSource().getServer()).almas.values()) {
            if (a.estado != Alma.PENDIENTE) {
                l.add(a.nombre);
            }
        }
        return ISuggestionProvider.suggest(l, b);
    };

    public static void registrar(RegisterCommandsEvent e) {
        CommandDispatcher<CommandSource> d = e.getDispatcher();
        d.register(Commands.literal("mision")
                .then(Commands.argument("muerto", StringArgumentType.word()).suggests(MUERTOS)
                        .then(Commands.literal("todos").executes(c -> mision(c, Collections.emptyList(), true)))
                        .then(Commands.argument("jugador", EntityArgument.players())
                                .executes(c -> mision(c, EntityArgument.getPlayers(c, "jugador"), false)))));
        d.register(Commands.literal("renacer")
                .executes(Comandos::estado)
                .then(Commands.literal("estado").executes(Comandos::estado))
                .then(Commands.literal("ayuda").executes(Comandos::ayuda))
                .then(Commands.literal("modo").requires(s -> s.hasPermission(2))
                        .then(Commands.literal(Almas.TODOS).executes(c -> modo(c, Almas.TODOS)))
                        .then(Commands.literal(Almas.CERCANIA).executes(c -> modo(c, Almas.CERCANIA)))
                        .then(Commands.literal(Almas.MANUAL).executes(c -> modo(c, Almas.MANUAL))))
                .then(Commands.literal("revivir").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("muerto", StringArgumentType.word()).suggests(MUERTOS).executes(Comandos::revivir)))
                // cuánto cuesta comprar un alma en el altar (tótems y niveles de quien la compra); sin números, lo dice
                .then(Commands.literal("precio").executes(Comandos::verPrecio)
                        .then(Commands.argument("totems", IntegerArgumentType.integer(0, 64)).requires(s -> s.hasPermission(2))
                                .executes(c -> precio(c, IntegerArgumentType.getInteger(c, "totems"), 0))
                                .then(Commands.argument("niveles", IntegerArgumentType.integer(0, 1000))
                                        .executes(c -> precio(c, IntegerArgumentType.getInteger(c, "totems"), IntegerArgumentType.getInteger(c, "niveles"))))))
                // si se pueden comprar almas o no (solo con su reliquia)
                .then(Commands.literal("comprar").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("si").executes(c -> comprar(c, true)))
                        .then(Commands.literal("no").executes(c -> comprar(c, false))))
                .then(Commands.literal("probar").requires(s -> s.hasPermission(2)).executes(c -> probar(c, null, false))
                        // el ritual de muestra en el altar más cercano (si no hay, pone uno frente a ti)
                        .then(Commands.literal("ritual").executes(c -> probar(c, null, false)))
                        // igual, pero lo ves como lo vería el que renace: tu cámara da vueltas y al final apareces sobre el altar
                        .then(Commands.literal("pelicula").executes(c -> probar(c, null, true)))
                        // un alma de prueba muere frente a ti (con tu piel): toma su reliquia y haz todo el rescate tú solo
                        .then(Commands.literal("cuerpo").executes(Comandos::probarCuerpo))
                        // un fantasma con tu piel da vueltas frente a ti: así te ven los vivos cuando eres alma
                        .then(Commands.literal("fantasma").executes(c -> {
                            Apariciones.probar(c.getSource().getPlayerOrException());
                            c.getSource().sendSuccess(new TranslationTextComponent("renacer.cmd.fantasma").withStyle(TextFormatting.AQUA), false);
                            return 1;
                        }))
                        .then(Commands.argument("altar", BlockPosArgument.blockPos())
                                .executes(c -> probar(c, BlockPosArgument.getLoadedBlockPos(c, "altar"), false))))
                .then(Commands.literal("dev").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("cuerpo").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
                            boolean ok = Herramientas.cuerpo(c.getSource().getLevel(), BlockPosArgument.getLoadedBlockPos(c, "pos"));
                            c.getSource().sendSuccess(new StringTextComponent("alma de muestra: " + ok), false);
                            return ok ? 1 : 0;
                        })))
                        .then(Commands.literal("rescatar").then(Commands.argument("muerto", StringArgumentType.word()).suggests(MUERTOS)
                                .then(Commands.argument("altar", BlockPosArgument.blockPos()).executes(c -> {
                                    String r = Herramientas.rescatar(c.getSource().getLevel(), StringArgumentType.getString(c, "muerto"),
                                            BlockPosArgument.getLoadedBlockPos(c, "altar"));
                                    Renacer.LOGGER.info("RENACER_DEV rescatar {}", r);
                                    c.getSource().sendSuccess(new StringTextComponent("rescatar: " + r), false);
                                    return "ok".equals(r) ? 1 : 0;
                                })))))
                .then(Commands.literal("prueba").requires(s -> s.hasPermission(2)).executes(c -> {
                    Prueba.empezar(c.getSource().getServer());
                    c.getSource().sendSuccess(new StringTextComponent("Prueba de Renacer en marcha (ver el registro: RENACER_PRUEBA)"), true);
                    return 1;
                })));
    }

    private static Alma muerto(CommandContext<CommandSource> c) {
        String n = StringArgumentType.getString(c, "muerto");
        Alma a = Almas.get(c.getSource().getServer()).porNombre(n);
        if (a == null || a.estado == Alma.PENDIENTE) {
            c.getSource().sendFailure(new TranslationTextComponent("renacer.cmd.no_muerto", n));
            return null;
        }
        return a;
    }

    private static int mision(CommandContext<CommandSource> c, Collection<ServerPlayerEntity> quienes, boolean todos) {
        Alma a = muerto(c);
        if (a == null) {
            return 0;
        }
        Muerte.asignar(c.getSource().getServer(), a, quienes, todos);
        c.getSource().sendSuccess(todos ? new TranslationTextComponent("renacer.cmd.mision_todos", a.nombre)
                : new TranslationTextComponent("renacer.cmd.mision", a.nombre, String.join(", ", a.asignadosNombres)), false);
        return 1;
    }

    private static int estado(CommandContext<CommandSource> c) {
        Almas almas = Almas.get(c.getSource().getServer());
        CommandSource s = c.getSource();
        s.sendSuccess(new TranslationTextComponent("renacer.cmd.estado", almas.modo).withStyle(TextFormatting.AQUA), false);
        s.sendSuccess((almas.comprar ? new TranslationTextComponent("renacer.cmd.precio", Muerte.precio(almas.precioTotems, almas.precioNiveles))
                : new TranslationTextComponent("renacer.cmd.comprar_apagado")).withStyle(TextFormatting.GRAY), false);
        int n = 0;
        for (Alma a : almas.almas.values()) {
            String donde;
            switch (a.estado) {
                case Alma.CUERPO:
                    donde = new TranslationTextComponent("renacer.estado.cuerpo", (int) a.x, (int) a.y, (int) a.z).getString();
                    break;
                case Alma.LLEVADA:
                    donde = Muerte.laTrae(c.getSource().getServer(), a) == null
                            ? new TranslationTextComponent("renacer.estado.suelo", (int) a.rx, (int) a.ry, (int) a.rz).getString()
                            : new TranslationTextComponent("renacer.estado.llevada", a.portadorNombre).getString();
                    break;
                case Alma.RITUAL:
                    donde = new TranslationTextComponent("renacer.estado.ritual").getString();
                    break;
                default:
                    donde = new TranslationTextComponent("renacer.estado.pendiente").getString();
                    break;
            }
            String quien = a.todos ? new TranslationTextComponent("renacer.estado.todos").getString() : String.join(", ", a.asignadosNombres);
            s.sendSuccess(new StringTextComponent(" • " + a.nombre + ": " + donde + " — " + quien), false);
            n++;
        }
        if (n == 0) {
            s.sendSuccess(new TranslationTextComponent("renacer.cmd.nadie"), false);
        }
        return n;
    }

    private static int modo(CommandContext<CommandSource> c, String modo) {
        Almas almas = Almas.get(c.getSource().getServer());
        almas.modo = modo;
        almas.setDirty();
        Renacer.LOGGER.info("RENACER_MODO {}", modo);
        c.getSource().sendSuccess(new TranslationTextComponent("renacer.cmd.modo." + modo), true);
        Muerte.sync(c.getSource().getServer());
        return 1;
    }

    /** {@code /renacer ayuda}: cómo se juega y los comandos (los de administrador, solo a quien puede usarlos). */
    private static int ayuda(CommandContext<CommandSource> c) {
        CommandSource s = c.getSource();
        Almas almas = Almas.get(s.getServer());
        s.sendSuccess(new TranslationTextComponent("renacer.ayuda.titulo").withStyle(TextFormatting.AQUA, TextFormatting.BOLD), false);
        for (int i = 1; i <= 5; i++) {
            if (i == 5 && !almas.comprar) {
                continue;
            }
            s.sendSuccess(new TranslationTextComponent("renacer.ayuda." + i, Muerte.precio(almas.precioTotems, almas.precioNiveles))
                    .withStyle(TextFormatting.GRAY), false);
        }
        if (s.hasPermission(2)) {
            s.sendSuccess(new TranslationTextComponent("renacer.ayuda.ops").withStyle(TextFormatting.GOLD), false);
            for (int i = 1; i <= 5; i++) {
                s.sendSuccess(new TranslationTextComponent("renacer.ayuda.op" + i).withStyle(TextFormatting.GRAY), false);
            }
        }
        return 1;
    }

    private static int verPrecio(CommandContext<CommandSource> c) {
        Almas almas = Almas.get(c.getSource().getServer());
        c.getSource().sendSuccess(almas.comprar ? new TranslationTextComponent("renacer.cmd.precio", Muerte.precio(almas.precioTotems, almas.precioNiveles))
                : new TranslationTextComponent("renacer.cmd.comprar_apagado"), false);
        return 1;
    }

    private static int precio(CommandContext<CommandSource> c, int totems, int niveles) {
        Almas almas = Almas.get(c.getSource().getServer());
        almas.precioTotems = totems;
        almas.precioNiveles = niveles;
        almas.setDirty();
        Renacer.LOGGER.info("RENACER_PRECIO {} totems {} niveles", totems, niveles);
        c.getSource().sendSuccess(new TranslationTextComponent("renacer.cmd.precio_puesto", Muerte.precio(totems, niveles)).withStyle(TextFormatting.GOLD), true);
        Muerte.sync(c.getSource().getServer());
        return 1;
    }

    private static int comprar(CommandContext<CommandSource> c, boolean si) {
        Almas almas = Almas.get(c.getSource().getServer());
        almas.comprar = si;
        almas.setDirty();
        Renacer.LOGGER.info("RENACER_COMPRAR {}", si);
        c.getSource().sendSuccess(si ? new TranslationTextComponent("renacer.cmd.comprar.si", Muerte.precio(almas.precioTotems, almas.precioNiveles))
                : new TranslationTextComponent("renacer.cmd.comprar.no"), true);
        Muerte.sync(c.getSource().getServer());
        return 1;
    }

    private static int revivir(CommandContext<CommandSource> c) {
        Alma a = muerto(c);
        if (a == null) {
            return 0;
        }
        if (!Muerte.revivirYa(c.getSource().getServer(), a)) {
            c.getSource().sendFailure(new TranslationTextComponent("renacer.cmd.no_conectado", a.nombre));
            return 0;
        }
        return 1;
    }

    /** Un ritual de muestra en el altar que mira (o el más cercano; si no hay, pone uno frente a él): se ve todo, nadie renace. */
    private static int probar(CommandContext<CommandSource> c, BlockPos donde, boolean pelicula) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity p = c.getSource().getPlayerOrException();
        ServerWorld w = p.getLevel();
        AltarTile altar = null;
        if (donde != null && w.getBlockEntity(donde) instanceof AltarTile) {
            altar = (AltarTile) w.getBlockEntity(donde);
        }
        RayTraceResult r = altar != null ? null : p.pick(8, 1F, false);
        if (r instanceof BlockRayTraceResult) {
            TileEntity te = w.getBlockEntity(((BlockRayTraceResult) r).getBlockPos());
            if (te instanceof AltarTile) {
                altar = (AltarTile) te;
            }
        }
        if (altar == null) {
            BlockPos b = new BlockPos(p.getX(), p.getY(), p.getZ());
            double mejor = Double.MAX_VALUE;
            for (BlockPos q : BlockPos.betweenClosed(b.offset(-8, -4, -8), b.offset(8, 4, 8))) {
                TileEntity te = w.getBlockEntity(q);
                if (te instanceof AltarTile && q.distSqr(b) < mejor) {
                    altar = (AltarTile) te;
                    mejor = q.distSqr(b);
                }
            }
        }
        if (altar == null) {
            // no hay: pone uno frente a él
            BlockPos q = frente(p, 3);
            if (q == null) {
                c.getSource().sendFailure(new TranslationTextComponent("renacer.cmd.sin_altar"));
                return 0;
            }
            w.setBlockAndUpdate(q, Registros.ALTAR.get().defaultBlockState());
            TileEntity te = w.getBlockEntity(q);
            if (!(te instanceof AltarTile)) {
                c.getSource().sendFailure(new TranslationTextComponent("renacer.cmd.sin_altar"));
                return 0;
            }
            altar = (AltarTile) te;
            c.getSource().sendSuccess(new TranslationTextComponent("renacer.cmd.puse_altar").withStyle(TextFormatting.GRAY), false);
        }
        if (altar.enRitual()) {
            c.getSource().sendFailure(new TranslationTextComponent("renacer.altar.ocupado"));
            return 0;
        }
        altar.empezar(p.getUUID(), p.getScoreboardName(), piel(p), true);
        Renacer.LOGGER.info("RENACER_DEMO empieza en {}{}", altar.getBlockPos(), pelicula ? " (pelicula)" : "");
        if (pelicula) {
            Muerte.empezarPelicula(p, altar);
            c.getSource().sendSuccess(new TranslationTextComponent("renacer.cmd.pelicula").withStyle(TextFormatting.LIGHT_PURPLE), false);
        } else {
            c.getSource().sendSuccess(new TranslationTextComponent("renacer.cmd.probar"), false);
        }
        return 1;
    }

    /** Un alma de prueba muere frente al jugador (con su piel): su cuerpo queda ahí con la reliquia para hacer el rescate completo. */
    private static int probarCuerpo(CommandContext<CommandSource> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity p = c.getSource().getPlayerOrException();
        BlockPos q = frente(p, 3);
        if (q == null) {
            q = new BlockPos(p.getX(), p.getY(), p.getZ());
        }
        if (!Herramientas.cuerpo(p.getLevel(), q, piel(p))) {
            c.getSource().sendFailure(new StringTextComponent("No se pudo crear el alma de prueba"));
            return 0;
        }
        c.getSource().sendSuccess(new TranslationTextComponent("renacer.cmd.probar_cuerpo").withStyle(TextFormatting.AQUA), false);
        c.getSource().sendSuccess(new TranslationTextComponent("renacer.cmd.probar_cuerpo2").withStyle(TextFormatting.GRAY), false);
        return 1;
    }

    /** La piel del jugador (la propiedad "textures" de su perfil), para que el cuerpo que sale de la grieta sea él. */
    static String piel(ServerPlayerEntity p) {
        String piel = "";
        for (com.mojang.authlib.properties.Property pr : p.getGameProfile().getProperties().get("textures")) {
            piel = pr.getValue();
        }
        return piel;
    }

    /** Un lugar libre en el suelo a {@code n} bloques frente al jugador (con 3 de aire encima), o null. */
    private static BlockPos frente(ServerPlayerEntity p, int n) {
        ServerWorld w = p.getLevel();
        double ang = Math.toRadians(p.yRot);
        double x = p.getX() - Math.sin(ang) * n, z = p.getZ() + Math.cos(ang) * n;
        BlockPos base = new BlockPos(x, p.getY(), z);
        for (int dy = 2; dy >= -4; dy--) {
            BlockPos q = base.above(dy);
            boolean suelo = !w.getBlockState(q.below()).getCollisionShape(w, q.below()).isEmpty();
            boolean libre = true;
            for (int i = 0; i < 3; i++) {
                BlockPos k = q.above(i);
                if (!w.getBlockState(k).getCollisionShape(w, k).isEmpty() || !w.getFluidState(k).isEmpty()) {
                    libre = false;
                }
            }
            if (suelo && libre) {
                return q;
            }
        }
        return null;
    }
}
