package com.campanero;

import com.axeliscore.combat.Ataque;
import com.axeliscore.combat.Combate;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;

import java.util.function.Consumer;

/**
 * (Operadores) {@code /campanero arena} construye la arena del reloj a tus pies; {@code invocar [dormido]}; {@code ataque <nombre>},
 * {@code hora <0-12>} y {@code fase <1-3>} para el jefe más cercano; {@code quitar}.
 */
public final class Comandos {
    private static final String[] ATAQUES = {"tajo", "estocada", "clavar", "campanada", "eco", "robo", "lluvia", "ultima", "roto", "molinete", "pendulo", "requiem", "horas", "engranes"};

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
                .then(Commands.literal("probar").executes(c -> probar(c.getSource().getPlayerOrException())))
                .then(Commands.literal("quitar").executes(c -> con(c.getSource(), Campanero::discard))));
        e.getDispatcher().register(Commands.literal("kit").requires(s -> s.hasPermission(2)).executes(c -> kit(java.util.List.of(c.getSource().getPlayerOrException())))
                .then(Commands.argument("quien", EntityArgument.players()).executes(c -> kit(EntityArgument.getPlayers(c, "quien")))));
    }

    private static int kit(java.util.Collection<ServerPlayer> l) {
        l.forEach(Kit::dar);
        return l.size();
    }

    /**
     * Todo listo para pelear con un solo comando: la arena flotando en el cielo (no toca tu mundo; siempre la misma), de noche, el kit puesto,
     * la vida llena y el jefe dormido enfrente. Otra vez el comando = empezar de nuevo.
     */
    static int probar(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        if (l.dimensionType().hasCeiling()) {
            p.sendSystemMessage(Component.translatable("campanero.comando.techo"));
            return 0;
        }
        CompoundTag d = p.getPersistentData().getCompound(ServerPlayer.PERSISTED_NBT_TAG);
        BlockPos c;
        if (d.getString("campanero_dim").equals(l.dimension().location().toString())) {
            c = BlockPos.of(d.getLong("campanero_arena"));
        } else {
            c = new BlockPos(p.getBlockX(), Math.min(l.getMaxBuildHeight() - 40, Math.max(170, p.getBlockY() + 60)), p.getBlockZ());
            d.putString("campanero_dim", l.dimension().location().toString());
            d.putLong("campanero_arena", c.asLong());
            p.getPersistentData().put(ServerPlayer.PERSISTED_NBT_TAG, d);
        }
        // primero el jugador (carga esa parte del mundo), luego la arena y el jefe
        p.stopRiding();
        p.teleportTo(l, c.getX() + 0.5, c.getY() + 1, c.getZ() + 19.5, 180F, 0F);
        Arena.construir(l, c);
        l.getEntitiesOfClass(Campanero.class, new AABB(c).inflate(80)).forEach(Campanero::discard);
        if (l.getDifficulty() == Difficulty.PEACEFUL) {
            l.getServer().setDifficulty(Difficulty.NORMAL, true);                  // en pacífico Minecraft no deja que nada te pegue
        }
        l.setDayTime(18000);
        p.removeAllEffects();
        Kit.dar(p);
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(10);
        p.clearFire();
        p.fallDistance = 0;
        p.setGameMode(GameType.SURVIVAL);
        Campanero.invocar(l, new Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5), 0, true);
        p.sendSystemMessage(Component.translatable("campanero.probar"));
        return 1;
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
