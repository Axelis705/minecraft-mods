package com.animalesvivos;

import com.animalesvivos.plat.JugadorPrueba;
import com.animalesvivos.plat.Plat;
import com.animalesvivos.plat.Tipos;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/**
 * /animales_vivos prueba (operadores): prueba los pollitos en fila, la gallina enojada, la oveja mojada y la bienvenida con un jugador
 * de mentira; escribe "PRUEBA_ANIMALES ..." en el registro (el CI lo revisa con ci_commands.txt).
 */
public final class Pruebas {
    private Pruebas() {
    }

    static void registrar(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(AnimalesVivos.MODID).requires(Plat::isOp)
                .then(Commands.literal("prueba").executes(c -> {
                    correr(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()));
                    return 1;
                })));
    }

    private static void si(boolean b, String que, Object detalle) {
        if (b) {
            AnimalesVivos.LOGGER.info("PRUEBA_ANIMALES {} ok", que);
        } else {
            AnimalesVivos.LOGGER.info("PRUEBA_ANIMALES_FALLO {} {}", que, detalle);
        }
    }

    private static Mob nuevo(ServerLevel level, net.minecraft.world.entity.EntityType<?> tipo, double x, double y, double z) {
        Mob m = (Mob) Plat.create(tipo, level);
        m.moveTo(x, y, z, 0, 0);
        level.addFreshEntity(m);
        return m;
    }

    /**
     * En 26.x ya no hay chunks de aparición siempre cargados: sin jugadores, lo que se pone ahí se descarga enseguida. Así que primero se
     * carga la zona de la prueba a la fuerza y se espera un segundo.
     */
    static void correr(ServerLevel level, BlockPos sp) {
        var s = level.getServer();
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withLevel(level).withSuppressedOutput(),
                String.format(java.util.Locale.ROOT, "forceload add %d %d %d %d", sp.getX() - 16, sp.getZ() - 16, sp.getX() + 48, sp.getZ() + 48));
        Tareas.en(20, () -> correrYa(level, sp));
    }

    static void correrYa(ServerLevel level, BlockPos sp) {
        int x0 = sp.getX() + 6, z0 = sp.getZ() + 6;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
        BlockPos b = new BlockPos(x0, y, z0);
        AnimalesVivos.LOGGER.info("PRUEBA_ANIMALES inicio en {}", b);
        for (int dx = -2; dx < 30; dx++) {
            for (int dz = -2; dz < 20; dz++) {
                level.setBlock(b.offset(dx, -1, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int dy = 0; dy < 5; dy++) {
                    level.setBlock(b.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        // fuera los animales que aparecieron solos (en 1.20.1 la prueba corre con spawn-animals=true)
        level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(b).inflate(40, 10, 40)).forEach(Mob::discard);
        ServerPlayer f = JugadorPrueba.de(level);
        f.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 0, 0);
        // 1) tres pollitos adoptados lejos: vienen hacia el jugador, en fila
        List<Mob> pollitos = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Mob c = nuevo(level, Tipos.CHICKEN, b.getX() + 9.5 + i, b.getY(), b.getZ() + 0.5);
            ((AgeableMob) c).setAge(-24000);
            Pollitos.adoptar(c, f);
            pollitos.add(c);
        }
        double lejos = pollitos.get(0).distanceTo(f);
        for (int k = 1; k <= 30; k++) {
            Tareas.en(k * 5, () -> Pollitos.guiar(level, f));
        }
        Tareas.en(160, () -> {
            double cerca = pollitos.get(0).distanceTo(f);
            si(cerca < 4.5 && cerca < lejos - 3, "pollitos_siguen", String.format("%.1f -> %.1f", lejos, cerca));
            double fila = pollitos.get(1).distanceTo(pollitos.get(0)) + pollitos.get(2).distanceTo(pollitos.get(1));
            si(fila < 6.0, "pollitos_fila", String.format("separación %.1f", fila));
            pollitos.forEach(Mob::discard);
        });
        // 2) recoger un huevo junto a una gallina: se enoja y pica
        Mob gallina = nuevo(level, Tipos.CHICKEN, b.getX() + 2.5, b.getY(), b.getZ() + 8.5);
        ServerPlayer f2 = f;
        Tareas.en(170, () -> {
            // la gallina pudo caminar un poco mientras tanto: el jugador se pone a su lado y recoge el huevo
            f2.moveTo(gallina.getX() + 2.0, gallina.getY(), gallina.getZ(), 90, 0);
            int antes = Gallinas.picotazosTotal;
            Gallinas.recogio(f2, new ItemStack(Items.EGG));
            Tareas.en(125, () -> { // (antes de los 300 ticks: ahí la prueba de la bienvenida mueve al jugador)
                si(Gallinas.picotazosTotal > antes, "gallina_picotea", "picotazos=" + (Gallinas.picotazosTotal - antes)
                        + String.format(java.util.Locale.ROOT, " distancia=%.2f", gallina.distanceTo(f2)));
                gallina.discard();
            });
        });
        // 3) una oveja en el agua se moja; al salir se sacude
        BlockPos charco = b.offset(14, 0, 8);
        level.setBlock(charco.below(), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(charco, Blocks.WATER.defaultBlockState(), 3);
        Mob oveja = nuevo(level, Tipos.SHEEP, charco.getX() + 0.5, charco.getY(), charco.getZ() + 0.5);
        oveja.setNoAi(true);
        Tareas.en(40, () -> {
            si(Ovejas.mojada(oveja) > 0 && !oveja.getActiveEffects().isEmpty(), "oveja_mojada", "mojada=" + Ovejas.mojada(oveja));
            level.setBlock(charco, Blocks.AIR.defaultBlockState(), 3);
            int antes = Ovejas.sacudidas;
            Tareas.en(90, () -> {
                si(Ovejas.sacudidas > antes, "oveja_sacude", "sacudidas=" + (Ovejas.sacudidas - antes));
                oveja.discard();
            });
        });
        // 4) bienvenida: el perro sentado saluda sin levantarse, y solo una vez
        TamableAnimal perro = (TamableAnimal) nuevo(level, Tipos.WOLF, b.getX() + 20.5, b.getY(), b.getZ() + 2.5);
        perro.tame(f);
        perro.setOrderedToSit(true);
        perro.setInSittingPose(true);
        Tareas.en(300, () -> {
            f.moveTo(b.getX() + 22.5, b.getY(), b.getZ() + 4.5, 0, 0);
            int antes = Bienvenida.saludos;
            Bienvenida.revisar(level, f);
            Bienvenida.revisar(level, f);
            Tareas.en(40, () -> {
                si(Bienvenida.saludos - antes == 1, "bienvenida_una_vez", "saludos=" + (Bienvenida.saludos - antes));
                si(perro.isInSittingPose() && perro.isOrderedToSit(), "bienvenida_sentado", perro.isInSittingPose());
                perro.discard();
                muchosPollitos(level, b, f);
            });
        });
        // 5) a los 3 minutos los pollitos se cansan de seguirte y hacen su vida
        Mob cansado = nuevo(level, Tipos.CHICKEN, b.getX() + 3.5, b.getY(), b.getZ() + 16.5);
        ((AgeableMob) cansado).setAge(-24000);
        Pollitos.adoptar(cansado, f);
        cansado.getPersistentData().putLong(Pollitos.DESDE, level.getGameTime() - Pollitos.dura - 5);
        Pollitos.guiar(level, f);
        si(!Pollitos.tieneMama(cansado), "pollitos_se_cansan", "mamá=" + Pollitos.tieneMama(cansado));
        cansado.discard();
    }

    /** 6) muchos pollitos (ocho) que vienen de lejos: llegan todos, en fila, sin amontonarse unos encima de otros. */
    static void muchosPollitos(ServerLevel level, BlockPos b, ServerPlayer f) {
        f.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 4.5, 0, 0);
        List<Mob> pollitos = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            Mob c = nuevo(level, Tipos.CHICKEN, b.getX() + 10.5 + (i % 4), b.getY(), b.getZ() + 3.5 + (i / 4));
            ((AgeableMob) c).setAge(-24000);
            Pollitos.adoptar(c, f);
            pollitos.add(c);
        }
        for (int k = 1; k <= 40; k++) {
            Tareas.en(k * 5, () -> Pollitos.guiar(level, f));
        }
        Tareas.en(205, () -> {
            double lejos = 0, junto = 99;
            for (int i = 0; i < pollitos.size(); i++) {
                lejos = Math.max(lejos, pollitos.get(i).distanceTo(f));
                for (int j = i + 1; j < pollitos.size(); j++) {
                    junto = Math.min(junto, pollitos.get(i).distanceTo(pollitos.get(j)));
                }
            }
            StringBuilder ds = new StringBuilder();
            for (Mob c : pollitos) {
                ds.append(String.format(java.util.Locale.ROOT, " %.1f", c.distanceTo(f)));
            }
            si(lejos < 11.0, "muchos_pollitos_llegan", "distancias:" + ds);
            si(junto > 0.2, "muchos_pollitos_sin_amontonarse", String.format(java.util.Locale.ROOT, "los más juntos a %.2f", junto));
            pollitos.forEach(Mob::discard);
            AnimalesVivos.LOGGER.info("PRUEBA_ANIMALES fin");
        });
    }
}
