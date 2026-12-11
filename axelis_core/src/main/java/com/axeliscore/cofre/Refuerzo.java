package com.axeliscore.cofre;

import com.axeliscore.plat.Plat;
import com.axeliscore.registry.CoreBlocks;
import com.axeliscore.registry.CoreItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

import java.util.ArrayList;
import java.util.List;

/**
 * Poner una placa de refuerzo a un cofre. Las reglas: sirve en el cofre normal de Minecraft y en un cofre reforzado con una placa
 * peor; un cofre doble pide dos placas (una por mitad); el cofre no se vacía; si ya tenía placa, se devuelve; no se puede con el
 * cofre abierto (para que nadie se quede con una ventana vieja).
 */
public final class Refuerzo {
    private Refuerzo() {
    }

    /** ¿Es el cofre normal de Minecraft? (ni el cofre trampa ni los de cobre ni los de otros mods). */
    public static boolean esCofreNormal(BlockState st) {
        return st.getBlock() instanceof ChestBlock && "minecraft:chest".equals(BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString());
    }

    /** Clic derecho con la placa sobre un bloque. */
    public static InteractionResult usar(Player player, Level level, BlockPos pos, ItemStack placa, int nivel) {
        BlockState st = level.getBlockState(pos);
        boolean normal = esCofreNormal(st), reforzado = st.getBlock() instanceof CofreReforzadoBlock;
        if (player == null || (!normal && !reforzado)) {
            return InteractionResult.PASS;
        }
        // si el cofre ya tiene esa placa o una mejor, la placa no hace nada: el cofre se abre como siempre
        if (reforzado && st.getValue(CofreReforzadoBlock.NIVEL) >= nivel) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            // el servidor decide; aquí solo se evita que el cofre se abra
            return Plat.ok(true);
        }
        String error = poner(player, (ServerLevel) level, pos, placa, nivel, player.getAbilities().instabuild);
        if (error != null) {
            Plat.msg(player, Component.translatable("axelis_core.placa." + error), true);
        }
        return Plat.ok(false);
    }

    /**
     * Pone la placa (ya en el servidor). Devuelve null si se pudo, o por qué no: "igual" (ya tiene una igual o mejor), "dos" (un
     * cofre doble pide dos), "abierto" (alguien lo tiene abierto) o "nada" (ahí no hay un cofre).
     */
    public static String poner(Player player, ServerLevel level, BlockPos pos, ItemStack placa, int nivel, boolean gratis) {
        BlockState st = level.getBlockState(pos);
        boolean normal = esCofreNormal(st), reforzado = st.getBlock() instanceof CofreReforzadoBlock;
        if (!normal && !reforzado) {
            return "nada";
        }
        int tenia = reforzado ? st.getValue(CofreReforzadoBlock.NIVEL) : 0;
        if (tenia >= nivel) {
            return "igual";
        }
        // las mitades (una o dos), con su estado de AHORA: al cambiar una, la otra no debe enterarse hasta que cambien las dos
        List<BlockPos> mitades = new ArrayList<>();
        mitades.add(pos);
        BlockPos otra = null;
        if (reforzado) {
            otra = CofreReforzadoBlock.otra(level, pos, st);
        } else if (st.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos q = pos.relative(ChestBlock.getConnectedDirection(st));
            BlockState o = level.getBlockState(q);
            if (esCofreNormal(o) && o.getValue(ChestBlock.TYPE) == st.getValue(ChestBlock.TYPE).getOpposite()
                    && o.getValue(ChestBlock.FACING) == st.getValue(ChestBlock.FACING)) {
                otra = q;
            }
        }
        if (otra != null) {
            mitades.add(otra);
        }
        int cuesta = mitades.size();
        if (!gratis && placa.getCount() < cuesta) {
            return "dos";
        }
        for (BlockPos q : mitades) {
            if (level.getBlockEntity(q) instanceof CofreReforzadoBE be ? be.abiertos > 0 : ChestBlockEntity.getOpenCount(level, q) > 0) {
                return "abierto";
            }
        }
        List<BlockState> estados = new ArrayList<>();
        for (BlockPos q : mitades) {
            estados.add(level.getBlockState(q));
        }
        for (int i = 0; i < mitades.size(); i++) {
            cambiar(player, level, mitades.get(i), estados.get(i), nivel, otra != null);
        }
        if (!gratis) {
            placa.shrink(cuesta);
            if (tenia > 0) {
                Plat.give(player, new ItemStack(CoreItems.placa(tenia), cuesta));
            }
        }
        for (BlockPos q : mitades) {
            level.sendParticles(ParticleTypes.WAX_ON, q.getX() + 0.5, q.getY() + 0.6, q.getZ() + 0.5, 14, 0.45, 0.4, 0.45, 0.0);
        }
        level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.9F, 1.1F);
        return null;
    }

    /** Cambia una mitad: de cofre normal a reforzado (pasando lo que guarda y su nombre), o de una placa a otra mejor. */
    private static void cambiar(Player player, ServerLevel level, BlockPos pos, BlockState st, int nivel, boolean doble) {
        // 2 = avisar a los clientes, 16 = sin avisar a los vecinos (la otra mitad no debe "soltarse" a medio cambio)
        int modo = 2 | 16;
        if (st.getBlock() instanceof CofreReforzadoBlock) {
            level.setBlock(pos, st.setValue(CofreReforzadoBlock.NIVEL, nivel), modo);
            if (level.getBlockEntity(pos) instanceof CofreReforzadoBE be) {
                be.getContainerSize();
                be.changed();
            }
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity viejo)) {
            return;
        }
        // un cofre de botín sin abrir: primero se llena, como si el jugador lo abriera
        viejo.unpackLootTable(player);
        List<ItemStack> guarda = new ArrayList<>();
        for (int i = 0; i < viejo.getContainerSize(); i++) {
            guarda.add(viejo.getItem(i).copy());
        }
        Component nombre = viejo.hasCustomName() ? viejo.getCustomName() : null;
        // vacío antes de cambiarlo: al quitar el bloque no debe tirar nada
        viejo.clearContent();
        BlockState nuevo = CoreBlocks.COFRE_REFORZADO.get().defaultBlockState()
                .setValue(CofreReforzadoBlock.FRENTE, st.getValue(ChestBlock.FACING))
                .setValue(CofreReforzadoBlock.TIPO, doble ? st.getValue(ChestBlock.TYPE) : ChestType.SINGLE)
                .setValue(CofreReforzadoBlock.CON_AGUA, st.getValue(ChestBlock.WATERLOGGED))
                .setValue(CofreReforzadoBlock.NIVEL, nivel);
        level.setBlock(pos, nuevo, modo);
        if (level.getBlockEntity(pos) instanceof CofreReforzadoBE be) {
            for (int i = 0; i < guarda.size() && i < be.getContainerSize(); i++) {
                be.setItem(i, guarda.get(i));
            }
            be.nombre = nombre;
            be.etiquetar();
            be.changed();
        } else {
            // no debería pasar; si pasa, nada se pierde: lo que guardaba cae al suelo
            for (ItemStack g : guarda) {
                net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, g);
            }
        }
    }
}
