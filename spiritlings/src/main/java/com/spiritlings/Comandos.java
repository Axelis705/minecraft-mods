package com.spiritlings;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.plat.Plat;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.spiritlings.espiritu.Elemento;
import com.spiritlings.espiritu.Espiritin;
import com.spiritlings.espiritu.Espiritus;
import com.spiritlings.registry.ModRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Comandos. Para cualquiera: {@code /spiritlings} dice que funciona y {@code nombre <texto>} le pone nombre a tu compañero. Solo
 * operadores (para probar): {@code dar <elemento>} hace nacer uno junto a ti;
 * {@code lazo <n>} le suma lazo al compañero; {@code truco} lo hace sin espera; {@code galeria} pone a todos en fila (las
 * crías y los evolucionados) y {@code galeria quitar} los quita; {@code limpiar} borra tus espiritines; {@code ver} lo cuenta.
 */
public final class Comandos {
    private Comandos() {
    }

    static void registrar() {
        AxelisCore.commands(d -> d.register(Commands.literal(Spiritlings.MODID).executes(c -> {
            c.getSource().sendSuccess(() -> Component.translatable(Spiritlings.MODID + ".hola", AxelisCore.version()), false);
            Spiritlings.LOGGER.info("PRUEBA_SPIRITLINGS_OK {}", AxelisCore.version());
            return 1;
        }).then(Commands.literal("dar").requires(Plat::isOp).then(Commands.argument("elemento", StringArgumentType.word()).executes(c -> {
            ServerPlayer p = jugador(c.getSource());
            Elemento e = Elemento.de(StringArgumentType.getString(c, "elemento"));
            if (p == null || e == null) {
                c.getSource().sendFailure(Component.literal("fuego, agua, tierra, aire, luz, sombra"));
                return 0;
            }
            float yaw = p.getYRot() * Mth.DEG_TO_RAD;
            Vec3 donde = p.position().add(-Mth.sin(yaw) * 2, 1.0, Mth.cos(yaw) * 2);
            if (!Espiritus.nacer(p, e, donde)) {
                Espiritus.elegir(p, e);
            }
            return 1;
        }))).then(Commands.literal("lazo").requires(Plat::isOp).then(Commands.argument("n", IntegerArgumentType.integer(1, 5000)).executes(c -> {
            ServerPlayer p = jugador(c.getSource());
            if (p == null || Espiritus.activo(p) == null) {
                return 0;
            }
            Espiritus.lazo(p, IntegerArgumentType.getInteger(c, "n"));
            return 1;
        }))).then(Commands.literal("truco").requires(Plat::isOp).executes(c -> {
            ServerPlayer p = jugador(c.getSource());
            if (p == null) {
                return 0;
            }
            Espiritus.datos(p).putLong("cd", 0);
            Espiritus.truco(p);
            return 1;
        })).then(Commands.literal("sembrar").requires(Plat::isOp).executes(c -> {
            // como usar la semilla en el bloque donde se ejecuta (execute positioned x y z run spiritlings sembrar)
            ServerPlayer p = jugador(c.getSource());
            net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(c.getSource().getPosition());
            Elemento e = com.spiritlings.objeto.SemillaItem.elemento(c.getSource().getLevel(), pos, net.minecraft.core.Direction.UP);
            Spiritlings.LOGGER.info("SP_SEMBRAR {} {}", pos.toShortString(), e == null ? "nada" : e.id);
            if (p == null || e == null) {
                return 0;
            }
            return Espiritus.nacer(p, e, Vec3.atCenterOf(pos.above()).add(0, -0.2, 0)) ? 1 : 0;
        })).then(Commands.literal("tocar").requires(Plat::isOp).executes(c -> {
            // como hacerle clic agachado con lo que tengas en la mano (darle un objeto, quitárselo o acariciarlo)
            ServerPlayer p = jugador(c.getSource());
            Espiritin ent = p == null ? null : Espiritus.afuera(p);
            if (ent == null) {
                return 0;
            }
            ent.tocar(p, net.minecraft.world.InteractionHand.MAIN_HAND);
            return 1;
        })).then(Commands.literal("hogar").requires(Plat::isOp).executes(c -> {
            // pone un farol donde se ejecuta y lo hace el hogar del jugador (como si lo colocara él)
            ServerPlayer p = jugador(c.getSource());
            if (p == null) {
                return 0;
            }
            net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(c.getSource().getPosition());
            c.getSource().getLevel().setBlock(pos, ModRegistry.FAROL.get().defaultBlockState(), 3);
            Espiritus.hogar(p, pos);
            return 1;
        })).then(Commands.literal("hombro").requires(Plat::isOp).executes(c -> {
            // para las tomas: el compañero vuelve al hombro ya mismo
            ServerPlayer p = jugador(c.getSource());
            Espiritin ent = p == null ? null : Espiritus.afuera(p);
            if (ent == null) {
                return 0;
            }
            ent.calma();
            return 1;
        })).then(Commands.literal("nombre").then(Commands.argument("texto", StringArgumentType.greedyString()).executes(c -> {
            // cualquier jugador: le pone nombre a su compañero de ahora (hasta 16 letras)
            ServerPlayer p = jugador(c.getSource());
            Elemento e = p == null ? null : Espiritus.activo(p);
            if (e == null) {
                c.getSource().sendFailure(Component.translatable("spiritlings.sin_espiritu"));
                return 0;
            }
            Espiritus.nombrar(p, e, StringArgumentType.getString(c, "texto"));
            Plat.msg(p, Component.translatable("spiritlings.nombre.puesto", Espiritus.nombre(p, e)), true);
            return 1;
        }))).then(Commands.literal("llamar").requires(Plat::isOp).executes(c -> {
            ServerPlayer p = jugador(c.getSource());
            if (p == null) {
                return 0;
            }
            Espiritus.alternar(p);
            return 1;
        })).then(Commands.literal("galeria").requires(Plat::isOp).executes(c -> galeria(c.getSource(), true))
                .then(Commands.literal("quitar").executes(c -> galeria(c.getSource(), false)))).then(Commands.literal("limpiar").requires(Plat::isOp).executes(c -> {
            ServerPlayer p = jugador(c.getSource());
            if (p == null) {
                return 0;
            }
            CompoundTag t = Espiritus.datos(p);
            for (String k : new String[] {"activo", "fuera", "cd", "cdMax", "farol", "consejos", "logro.amigo", "logro.hogar", "logro.golosina", "logro.regalo", "logro.cabeza", "logro.evolucion",
                "logro.maximo", "logro.cinco", "logro.secreto"}) {
                t.remove(k);
            }
            for (Elemento e : Elemento.values()) {
                for (String k : new String[] {".tiene", ".lazo", ".evo", ".mayor", ".nombre", ".objeto"}) {
                    t.remove(e.id + k);
                }
            }
            PlayerStore.save(p, Spiritlings.MODID);
            return 1;
        })).then(Commands.literal("ver").executes(c -> {
            ServerPlayer p = jugador(c.getSource());
            Elemento e = p == null ? null : Espiritus.activo(p);
            String r = "SP_VER activo=" + (e == null ? "ninguno" : e.id) + " nivel=" + (e == null ? 0 : Espiritus.nivel(p, e)) + " evo="
                    + (e != null && Espiritus.evolucionado(p, e)) + " forma=" + (e == null ? 0 : Espiritus.forma(p, e)) + " fuera=" + (p != null && Espiritus.afuera(p) != null);
            Spiritlings.LOGGER.info(r);
            c.getSource().sendSuccess(() -> Component.literal(r), false);
            return 1;
        }))));
    }

    /** Los diez en fila delante de quien lo pide, quietos y saludando (para fotos); o los quita. */
    private static int galeria(CommandSourceStack s, boolean poner) {
        ServerLevel l = s.getLevel();
        Vec3 c = s.getPosition();
        for (Espiritin viejo : l.getEntitiesOfClass(Espiritin.class, new net.minecraft.world.phys.AABB(c, c).inflate(24), x -> x.showcasing())) {
            viejo.discard();
        }
        if (!poner) {
            return 1;
        }
        int n = 0;
        for (Elemento e : Elemento.values()) {
            for (int f = 0; f < Elemento.FORMAS; f++) {
                Espiritin ent = Plat.create(ModRegistry.ESPIRITIN.get(), l);
                if (ent == null) {
                    continue;
                }
                ent.setPos(c.x + (e.ordinal() - 2.5) * 1.7, c.y + 0.8 + f * 1.5 + (f == 2 ? 0.3 : 0), c.z + 4 + f * 0.8);
                ent.setYRot(180);
                ent.setYHeadRot(180);
                ent.setYBodyRot(180);
                ent.setVariant(e.variante(f));
                ent.showcase(f == 1 ? "happy" : f == 2 ? "truco" : "saludar", 70 + e.ordinal() * 6 + f * 9);
                l.addFreshEntity(ent);
                n++;
            }
        }
        Spiritlings.LOGGER.info("SP_GALERIA {}", n);
        return 1;
    }

    private static ServerPlayer jugador(CommandSourceStack s) {
        if (s.getEntity() instanceof ServerPlayer p) {
            return p;
        }
        // desde la consola (o las pruebas): el primer jugador conectado
        var todos = s.getServer().getPlayerList().getPlayers();
        return todos.isEmpty() ? null : todos.get(0);
    }
}
