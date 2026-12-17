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
            if (Espiritus.tiene(p, e.id)) {
                Espiritus.elegir(p, e.id);
            } else {
                Espiritus.nacer(p, e, donde);
            }
            return 1;
        }))).then(Commands.literal("nuevo").requires(Plat::isOp).then(Commands.argument("elemento", StringArgumentType.word()).executes(c -> {
            // otro más de ese elemento (aunque ya tenga uno)
            ServerPlayer p = jugador(c.getSource());
            Elemento e = Elemento.de(StringArgumentType.getString(c, "elemento"));
            if (p == null || e == null) {
                return 0;
            }
            float yaw = p.getYRot() * Mth.DEG_TO_RAD;
            return Espiritus.nacer(p, e, p.position().add(-Mth.sin(yaw) * 2, 1.0, Mth.cos(yaw) * 2)) ? 1 : 0;
        }))).then(Commands.literal("desmayar").requires(Plat::isOp).executes(c -> {
            // (pruebas) su compañero se desmaya ya
            ServerPlayer p = jugador(c.getSource());
            Espiritin ent = p == null ? null : Espiritus.afuera(p);
            if (ent == null) {
                return 0;
            }
            Plat.hurt(ent, c.getSource().getLevel().damageSources().magic(), 10000F);
            return 1;
        })).then(Commands.literal("actitud").requires(Plat::isOp).then(Commands.argument("n", IntegerArgumentType.integer(0, 2)).executes(c -> {
            // (tomas y pruebas) 0 pacífico, 1 defensivo, 2 agresivo
            ServerPlayer p = jugador(c.getSource());
            Espiritin ent = p == null ? null : Espiritus.afuera(p);
            if (ent == null) {
                return 0;
            }
            ent.ordenes(ent.orden(), IntegerArgumentType.getInteger(c, "n"), ent.position());
            Espiritus.ordenGuardada(p, ent);
            return 1;
        }))).then(Commands.literal("monturas").requires(Plat::isOp).executes(c -> {
            // (tomas y pruebas) le pone sus dos monturas a su compañero
            ServerPlayer p = jugador(c.getSource());
            Espiritin ent = p == null ? null : Espiritus.afuera(p);
            if (ent == null) {
                return 0;
            }
            Espiritus.monturas(p, ent, new net.minecraft.world.item.ItemStack(ModRegistry.MONTURA.get()),
                    new net.minecraft.world.item.ItemStack(ModRegistry.MONTURA.get()));
            return 1;
        })).then(Commands.literal("curar").requires(Plat::isOp).executes(c -> {
            // (pruebas) se recupera ya de su desmayo
            ServerPlayer p = jugador(c.getSource());
            String id = p == null ? null : Espiritus.activoId(p);
            if (id == null) {
                return 0;
            }
            Espiritus.datos(p).remove(id + ".desmayo");
            PlayerStore.save(p, Spiritlings.MODID);
            return 1;
        })).then(Commands.literal("lazo").requires(Plat::isOp).then(Commands.argument("n", IntegerArgumentType.integer(1, 5000)).executes(c -> {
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
        })).then(Commands.literal("maceta").requires(Plat::isOp).then(Commands.literal("poner").executes(c -> {
            // pone una maceta vacía donde se ejecuta (execute positioned x y z run spiritlings maceta poner)
            net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(c.getSource().getPosition());
            c.getSource().getLevel().setBlock(pos, com.spiritlings.registry.ModRegistry.MACETA.get().defaultBlockState(), 3);
            return 1;
        })).then(Commands.literal("crecer").executes(c -> {
            // lo plantado en la maceta de ahí termina de crecer su etapa ya (sin esperar)
            net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(c.getSource().getPosition());
            net.minecraft.world.level.block.state.BlockState st = c.getSource().getLevel().getBlockState(pos);
            if (!(st.getBlock() instanceof com.spiritlings.bloque.MacetaBlock)) {
                return 0;
            }
            com.spiritlings.bloque.MacetaBlock.crecer(c.getSource().getLevel(), pos, st);
            net.minecraft.world.level.block.state.BlockState ya = c.getSource().getLevel().getBlockState(pos);
            Elemento el = com.spiritlings.bloque.MacetaBlock.elemento(ya);
            Spiritlings.LOGGER.info("SP_MACETA etapa={} elemento={} sed={}", ya.getValue(com.spiritlings.bloque.MacetaBlock.ETAPA),
                    el == null ? "nada" : el.id, ya.getValue(com.spiritlings.bloque.MacetaBlock.SED));
            return 1;
        })).then(Commands.literal("forzar").then(Commands.argument("elemento", StringArgumentType.word()).executes(c -> {
            // la siguiente semilla que se plante será de ese elemento (para pruebas)
            com.spiritlings.bloque.MacetaBlock.forzar = Elemento.de(StringArgumentType.getString(c, "elemento"));
            return com.spiritlings.bloque.MacetaBlock.forzar == null ? 0 : 1;
        }))).then(Commands.literal("estado").then(Commands.argument("elemento", StringArgumentType.word())
                .then(Commands.argument("etapa", IntegerArgumentType.integer(0, 4)).then(Commands.argument("sed", IntegerArgumentType.integer(0, 1)).executes(c -> {
            // pone ahí una maceta ya en ese estado (para fotos): elemento («nada» = todavía no se sabe), etapa 0-4 y sed 0/1
            net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(c.getSource().getPosition());
            Elemento e = Elemento.de(StringArgumentType.getString(c, "elemento"));
            c.getSource().getLevel().setBlock(pos, com.spiritlings.registry.ModRegistry.MACETA.get().defaultBlockState()
                    .setValue(com.spiritlings.bloque.MacetaBlock.FACING, net.minecraft.core.Direction.NORTH)
                    .setValue(com.spiritlings.bloque.MacetaBlock.ELEMENTO, e == null ? 0 : e.ordinal() + 1)
                    .setValue(com.spiritlings.bloque.MacetaBlock.ETAPA, IntegerArgumentType.getInteger(c, "etapa"))
                    .setValue(com.spiritlings.bloque.MacetaBlock.SED, IntegerArgumentType.getInteger(c, "sed") == 1), 3);
            return 1;
        })))))).then(Commands.literal("tocar").requires(Plat::isOp).executes(c -> {
            // como hacerle clic agachado con lo que tengas en la mano (darle un objeto, quitárselo o acariciarlo)
            ServerPlayer p = jugador(c.getSource());
            Espiritin ent = p == null ? null : Espiritus.afuera(p);
            if (ent == null) {
                return 0;
            }
            ent.tocar(p, net.minecraft.world.InteractionHand.MAIN_HAND);
            return 1;
        })).then(Commands.literal("hogar").requires(Plat::isOp).executes(c -> {
            // pone una cama de espíritu donde se ejecuta y se la da a su compañero de ahora (como si le diera clic)
            ServerPlayer p = jugador(c.getSource());
            if (p == null) {
                return 0;
            }
            net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(c.getSource().getPosition());
            c.getSource().getLevel().setBlock(pos, ModRegistry.CAMA.get().defaultBlockState(), 3);
            Espiritus.asignarCama(p, pos);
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
            String e = p == null ? null : Espiritus.activoId(p);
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
                .then(Commands.literal("quitar").executes(c -> galeria(c.getSource(), false)))
                .then(Commands.literal("gesto").then(Commands.argument("clip", StringArgumentType.word()).executes(c -> {
                    // los de la galería hacen un gesto (para verlo de cerca o grabarlo)
                    Vec3 aqui = c.getSource().getPosition();
                    String clip = StringArgumentType.getString(c, "clip");
                    int n = 0;
                    for (Espiritin x : c.getSource().getLevel().getEntitiesOfClass(Espiritin.class, new net.minecraft.world.phys.AABB(aqui, aqui).inflate(24),
                            Espiritin::showcasing)) {
                        x.playAction(clip);
                        n++;
                    }
                    return n;
                })))
                .then(Commands.literal("edades").then(Commands.argument("elemento", StringArgumentType.word()).executes(c -> {
                    Elemento e = Elemento.de(StringArgumentType.getString(c, "elemento"));
                    return e == null ? 0 : edades(c.getSource(), e);
                })))).then(Commands.literal("limpiar").requires(Plat::isOp).executes(c -> {
            ServerPlayer p = jugador(c.getSource());
            if (p == null) {
                return 0;
            }
            CompoundTag t = Espiritus.datos(p);
            for (String k : new String[] {"activo", "fuera", "cd", "cdMax", "farol", "consejos", "logro.amigo", "logro.hogar", "logro.golosina", "logro.regalo", "logro.cabeza", "logro.evolucion",
                "logro.maximo", "logro.cinco", "logro.secreto"}) {
                t.remove(k);
            }
            for (String id : Espiritus.lista(t)) {
                for (String k : new java.util.ArrayList<>(t.getAllKeys())) {
                    if (k.startsWith(id + ".")) {
                        t.remove(k);
                    }
                }
            }
            t.remove("lista");
            PlayerStore.save(p, Spiritlings.MODID);
            return 1;
        })).then(Commands.literal("ver").executes(c -> {
            ServerPlayer p = jugador(c.getSource());
            String e = p == null ? null : Espiritus.activoId(p);
            String r = "SP_VER activo=" + (e == null ? "ninguno" : e) + " nivel=" + (e == null ? 0 : Espiritus.nivel(p, e)) + " evo="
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

    /** Las tres edades de un elemento, una junto a otra y de tres cuartos (para fotos de cerca). */
    private static int edades(CommandSourceStack s, Elemento e) {
        galeria(s, false);
        ServerLevel l = s.getLevel();
        Vec3 c = s.getPosition();
        double[] dx = {2.5, 0.5, -2.4};  // de frente, el bebé queda a la izquierda y el adulto a la derecha
        for (int f = 0; f < Elemento.FORMAS; f++) {
            Espiritin ent = Plat.create(ModRegistry.ESPIRITIN.get(), l);
            if (ent == null) {
                continue;
            }
            ent.setPos(c.x + dx[f], c.y + 0.35, c.z + 3.6 + f * 0.5);
            float giro = 180 + (f == 0 ? 16 : f == 1 ? -20 : -34);
            ent.setYRot(giro);
            ent.setYHeadRot(giro);
            ent.setYBodyRot(giro);
            ent.setVariant(e.variante(f));
            ent.showcase("saludar", 400);
            l.addFreshEntity(ent);
        }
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
