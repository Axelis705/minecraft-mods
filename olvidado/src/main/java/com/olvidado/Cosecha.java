package com.olvidado;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Cosecha con clic derecho: un cultivo maduro se cosecha y se vuelve a plantar solo (con una semilla de lo que dio). Sirve con trigo,
 * zanahorias, papas, betabel, verrugas del Nether, cacao y los cultivos de otros mods que sean como los de Minecraft. Con azada, 3×3.
 */
public final class Cosecha {
    private Cosecha() {
    }

    static boolean maduro(BlockState st) {
        if (st.getBlock() instanceof CropBlock c) {
            return c.isMaxAge(st);
        }
        if (st.getBlock() instanceof NetherWartBlock) {
            return st.getValue(NetherWartBlock.AGE) >= 3;
        }
        if (st.getBlock() instanceof CocoaBlock) {
            return st.getValue(CocoaBlock.AGE) >= 2;
        }
        return false;
    }

    private static BlockState replantado(BlockState st) {
        if (st.getBlock() instanceof CropBlock c) {
            return c.getStateForAge(0);
        }
        if (st.getBlock() instanceof NetherWartBlock) {
            return st.setValue(NetherWartBlock.AGE, 0);
        }
        return st.setValue(CocoaBlock.AGE, 0);
    }

    /**
     * Clic derecho en un bloque. Devuelve true si cosechó (entonces el clic ya no hace nada más: no se usa la semilla ni el objeto de la
     * mano). En el cliente solo dice que sí, para que el brazo se mueva; lo de verdad lo hace el servidor.
     */
    static boolean clic(Player p, Level level, BlockPos pos, InteractionHand hand) {
        if (!Config.cosecha || hand != InteractionHand.MAIN_HAND || p.isSpectator() || p.isShiftKeyDown()) {
            return false;
        }
        BlockState st = level.getBlockState(pos);
        if (!maduro(st)) {
            return false;
        }
        if (level instanceof ServerLevel sl) {
            ItemStack mano = p.getMainHandItem();
            cosechar(sl, pos, st, p, mano);
            if (Config.cosechaAzada && mano.is(ItemTags.HOES)) {
                int n = 0;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos q = pos.offset(dx, 0, dz);
                        BlockState qs = sl.getBlockState(q);
                        if ((dx != 0 || dz != 0) && maduro(qs)) {
                            cosechar(sl, q, qs, p, mano);
                            n++;
                        }
                    }
                }
                if (n > 0 && !p.isCreative()) {
                    //#if MC >= 1.20.5
                    //$$ mano.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
                    //#else
                    mano.hurtAndBreak(1, p, x -> x.broadcastBreakEvent(EquipmentSlot.MAINHAND));
                    //#endif
                }
            }
        }
        return true;
    }

    /** Cosecha un cultivo maduro: suelta lo que da (con la fortuna de la herramienta), menos una semilla, y lo deja recién plantado. */
    public static void cosechar(ServerLevel level, BlockPos pos, BlockState st, Player p, ItemStack herramienta) {
        List<ItemStack> sale = Block.getDrops(st, level, pos, null, p, herramienta);
        Item semilla = st.getBlock().asItem();
        for (ItemStack s : sale) {
            if (s.is(semilla) && !s.isEmpty()) {
                s.shrink(1);
                break;
            }
        }
        level.setBlock(pos, replantado(st), 3);
        level.levelEvent(2001, pos, Block.getId(st)); // las partículas y el sonido de romperlo
        for (ItemStack s : sale) {
            if (!s.isEmpty()) {
                Block.popResource(level, pos, s);
            }
        }
        if (p != null) {
            p.causeFoodExhaustion(0.005F);
        }
    }
}
