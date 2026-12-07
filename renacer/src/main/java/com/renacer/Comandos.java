package com.renacer;

import com.mojang.brigadier.CommandDispatcher;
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
 * Comandos: {@code /mision <muerto> <jugador|todos>} (cualquiera) y {@code /renacer estado|modo|revivir|probar|prueba}.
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
                .then(Commands.literal("modo").requires(s -> s.hasPermission(2))
                        .then(Commands.literal(Almas.TODOS).executes(c -> modo(c, Almas.TODOS)))
                        .then(Commands.literal(Almas.CERCANIA).executes(c -> modo(c, Almas.CERCANIA)))
                        .then(Commands.literal(Almas.MANUAL).executes(c -> modo(c, Almas.MANUAL))))
                .then(Commands.literal("revivir").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("muerto", StringArgumentType.word()).suggests(MUERTOS).executes(Comandos::revivir)))
                .then(Commands.literal("probar").requires(s -> s.hasPermission(2)).executes(c -> probar(c, null))
                        .then(Commands.argument("altar", BlockPosArgument.blockPos())
                                .executes(c -> probar(c, BlockPosArgument.getLoadedBlockPos(c, "altar")))))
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
        int n = 0;
        for (Alma a : almas.almas.values()) {
            String donde;
            switch (a.estado) {
                case Alma.CUERPO:
                    donde = new TranslationTextComponent("renacer.estado.cuerpo", (int) a.x, (int) a.y, (int) a.z).getString();
                    break;
                case Alma.LLEVADA:
                    donde = a.portadorNombre.isEmpty() ? new TranslationTextComponent("renacer.estado.suelo", (int) a.rx, (int) a.ry, (int) a.rz).getString()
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

    /** Un ritual de muestra en el altar que mira (o el más cercano): se ve todo, nadie renace. */
    private static int probar(CommandContext<CommandSource> c, BlockPos donde) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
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
            BlockPos b = p.blockPosition();
            for (BlockPos q : BlockPos.betweenClosed(b.offset(-6, -3, -6), b.offset(6, 3, 6))) {
                TileEntity te = w.getBlockEntity(q);
                if (te instanceof AltarTile) {
                    altar = (AltarTile) te;
                    break;
                }
            }
        }
        if (altar == null) {
            c.getSource().sendFailure(new TranslationTextComponent("renacer.cmd.sin_altar"));
            return 0;
        }
        if (altar.enRitual()) {
            c.getSource().sendFailure(new TranslationTextComponent("renacer.altar.ocupado"));
            return 0;
        }
        String piel = "";
        for (com.mojang.authlib.properties.Property pr : p.getGameProfile().getProperties().get("textures")) {
            piel = pr.getValue();
        }
        altar.empezar(p.getUUID(), p.getScoreboardName(), piel, true);
        Renacer.LOGGER.info("RENACER_DEMO empieza en {}", altar.getBlockPos());
        c.getSource().sendSuccess(new TranslationTextComponent("renacer.cmd.probar"), false);
        return 1;
    }
}
