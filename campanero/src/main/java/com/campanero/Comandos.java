package com.campanero;

import com.axeliscore.combat.Ataque;
import com.axeliscore.combat.Combate;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;

import java.util.function.Consumer;

/**
 * (Operadores) {@code /campanero arena} construye la arena del reloj a tus pies; {@code invocar [dormido]}; {@code ataque <nombre>},
 * {@code hora <0-12>} y {@code fase <1-3>} para el jefe más cercano; {@code quitar}.
 */
public final class Comandos {
    private static final String[] ATAQUES = {"tajo", "estocada", "clavar", "campanada", "eco", "robo", "lluvia", "ultima", "roto"};

    private Comandos() {
    }

    public static void registrar(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("campanero").requires(s -> s.hasPermission(2))
                .then(Commands.literal("arena").executes(c -> arena(c.getSource())))
                .then(Commands.literal("invocar").executes(c -> invocar(c.getSource(), false))
                        .then(Commands.literal("dormido").executes(c -> invocar(c.getSource(), true))))
                .then(Commands.literal("ataque").then(Commands.argument("cual", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(ATAQUES, b)).executes(c -> ataque(c.getSource(), StringArgumentType.getString(c, "cual")))))
                .then(Commands.literal("hora").then(Commands.argument("n", IntegerArgumentType.integer(0, 12))
                        .executes(c -> con(c.getSource(), j -> {
                            j.hora(IntegerArgumentType.getInteger(c, "n"));
                            j.ponerCaratula();
                        }))))
                .then(Commands.literal("fase").then(Commands.argument("n", IntegerArgumentType.integer(1, 3))
                        .executes(c -> con(c.getSource(), j -> j.forzarFase(IntegerArgumentType.getInteger(c, "n") - 1)))))
                .then(Commands.literal("despertar").executes(c -> con(c.getSource(), Campanero::despertarAhora)))
                .then(Commands.literal("quitar").executes(c -> con(c.getSource(), Campanero::discard))));
    }

    static Campanero cerca(CommandSourceStack s) {
        Campanero mejor = null;
        for (Campanero j : s.getLevel().getEntitiesOfClass(Campanero.class, new AABB(BlockPos.containing(s.getPosition())).inflate(96))) {
            if (mejor == null || j.distanceToSqr(s.getPosition()) < mejor.distanceToSqr(s.getPosition())) {
                mejor = j;
            }
        }
        return mejor;
    }

    private static int con(CommandSourceStack s, Consumer<Campanero> c) {
        Campanero j = cerca(s);
        if (j == null) {
            s.sendFailure(Component.translatable("campanero.comando.nadie"));
            return 0;
        }
        c.accept(j);
        s.sendSuccess(() -> Component.literal("CAMPANERO hora=" + j.hora() + " fase=" + (j.fase() + 1) + " vida=" + Math.round(j.getHealth())
                + " dormido=" + j.dormido()), false);
        return 1;
    }

    private static int arena(CommandSourceStack s) {
        int n = Arena.construir(s.getLevel(), BlockPos.containing(s.getPosition()).below());
        s.sendSuccess(() -> Component.literal("CAMPANERO arena bloques=" + n), false);
        return 1;
    }

    private static int invocar(CommandSourceStack s, boolean dormido) {
        Vec3 p = s.getPosition().add(Combate.adelante(s.getRotation().y).scale(dormido ? 15 : 9));
        Campanero.invocar(s.getLevel(), Combate.alSuelo(s.getLevel(), p.add(0, 1, 0)), s.getRotation().y + 180F, dormido);
        s.sendSuccess(() -> Component.translatable("campanero.comando.invocado"), false);
        return 1;
    }

    private static int ataque(CommandSourceStack s, String cual) {
        return con(s, j -> {
            Ataque a = j.buscarAtaque(cual);
            if (a == null) {
                s.sendFailure(Component.translatable("campanero.comando.ataque"));
                return;
            }
            LivingEntity o = j.getTarget() != null ? j.getTarget() : j.level().getNearestPlayer(j, 48);
            j.dormir(false);
            j.empezar(a, o);
        });
    }
}
