package com.dulcessuenos;

import com.dulcessuenos.plat.Plat;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** /dulces_suenos prueba (operadores): prueba la cama revuelta y los bostezos; escribe "PRUEBA_SUENOS ..." en el registro. */
public final class Pruebas {
    private Pruebas() {
    }

    static void registrar(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(DulcesSuenos.MODID).requires(Plat::isOp)
                .then(Commands.literal("prueba").executes(c -> {
                    correr(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()));
                    return 1;
                }))
                .then(Commands.literal("bostezar").executes(c -> {
                    if (c.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity le) {
                        Bostezo.limpiarPrueba();
                        Bostezo.bostezar(le, true);
                    }
                    return 1;
                })));
    }

    private static net.minecraft.world.level.block.state.BlockState cama() {
        //#if MC >= 26.3
        //$$ return Blocks.BED.red().defaultBlockState();
        //#else
        return Blocks.RED_BED.defaultBlockState();
        //#endif
    }

    private static void si(boolean b, String que, Object detalle) {
        if (b) {
            DulcesSuenos.LOGGER.info("PRUEBA_SUENOS {} ok", que);
        } else {
            DulcesSuenos.LOGGER.info("PRUEBA_SUENOS_FALLO {} {}", que, detalle);
        }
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
        int x = sp.getX() + 5, z = sp.getZ() + 5;
        BlockPos b = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        ServerPlayer f = com.dulcessuenos.plat.JugadorPrueba.de(level);
        BlockPos cabeza = b, pie = b.south();
        level.setBlock(cabeza, cama().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD), 3);
        level.setBlock(pie, cama().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT), 3);
        Cama.revolver(level, pie);
        Tareas.en(2, () -> {
            si(Cama.revuelta(level, cabeza) && Cama.revuelta(level, pie), "cama_revuelta", Cama.sabanas(level, cabeza).size());
            Cama.revolver(level, cabeza); // otra vez: no se duplica
            Tareas.en(2, () -> {
                si(Cama.sabanas(level, cabeza).size() == Cama.PIEZAS.size(), "cama_una_sola", Cama.sabanas(level, cabeza).size());
                f.setShiftKeyDown(true);
                f.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                boolean t = Cama.tender(f, pie);
                f.setShiftKeyDown(false);
                si(t && !Cama.revuelta(level, cabeza) && !f.getActiveEffects().isEmpty(), "cama_tendida", f.getActiveEffects());
                f.removeAllEffects();
            });
        });
        // bostezos: un jugador bosteza junto a cinco aldeanos; a alguno se le pega
        List<Entity> aldeanos = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            var v = (net.minecraft.world.entity.Mob) Plat.create(com.dulcessuenos.plat.Tipos.VILLAGER, level);
            if (v != null) {
                v.moveTo(b.getX() + 3 + i, b.getY(), b.getZ() + 4, 0, 0);
                v.setNoAi(true);
                level.addFreshEntity(v);
                aldeanos.add(v);
            }
        }
        f.moveTo(b.getX() + 5, b.getY(), b.getZ() + 6, 0, 0);
        Bostezo.limpiarPrueba();
        int antes = Bostezo.cuenta;
        Bostezo.siempreContagia = true;
        boolean yo = Bostezo.bostezar(f, true);
        Bostezo.siempreContagia = false;
        Tareas.en(80, () -> {
            si(yo && Bostezo.cuenta - antes >= 2, "bostezo_contagioso", "bostezos=" + (Bostezo.cuenta - antes));
            aldeanos.forEach(Entity::discard);
            DulcesSuenos.LOGGER.info("PRUEBA_SUENOS fin");
        });
    }
}
