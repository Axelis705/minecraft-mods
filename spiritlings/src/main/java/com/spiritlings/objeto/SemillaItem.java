package com.spiritlings.objeto;

import com.axeliscore.item.CoreItem;
import com.axeliscore.plat.Plat;
import com.spiritlings.espiritu.Elemento;
import com.spiritlings.espiritu.Espiritus;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * La semilla de espíritu: se usa sobre un bloque y <b>el lugar decide quién nace</b>. Fuego (fogata, magma, horno), agua (agua,
 * hielo, prismarina), tierra (pasto, tierra, hojas, musgo), aire (lana, nieve o muy alto) y luz (piedra luminosa, linterna, antorcha).
 * Hay un sexto, secreto: la sombra (obsidiana, sculk o arena de almas). Cada jugador puede tener uno de cada elemento.
 */
public class SemillaItem extends CoreItem {
    public SemillaItem(Properties props) {
        super(props);
    }

    /** Qué elemento nace al usar la semilla en ese bloque, por esa cara (null = aquí no nace nada). */
    public static Elemento elemento(Level l, BlockPos pos, Direction cara) {
        String id = BuiltInRegistries.BLOCK.getKey(l.getBlockState(pos).getBlock()).getPath();
        if (tiene(id, "obsidian", "sculk", "soul_sand", "soul_soil")) {
            // el secreto: sobre lo más oscuro nace la sombra
            return Elemento.SOMBRA;
        }
        if (l.getFluidState(pos.relative(cara)).is(FluidTags.WATER) || l.getFluidState(pos).is(FluidTags.WATER) || l.getFluidState(pos.above()).is(FluidTags.WATER)) {
            return Elemento.AGUA;
        }
        if (tiene(id, "campfire", "magma", "lava", "furnace", "smoker", "netherrack", "fire")) {
            return Elemento.FUEGO;
        }
        if (tiene(id, "glowstone", "lantern", "torch", "shroomlight", "end_rod", "beacon", "amethyst", "redstone_lamp", "froglight", "glow_lichen", "candle")) {
            return Elemento.LUZ;
        }
        if (tiene(id, "ice", "prismarine", "sponge", "coral", "kelp", "water_cauldron")) {
            return Elemento.AGUA;
        }
        if (tiene(id, "wool", "snow", "quartz")) {
            return Elemento.AIRE;
        }
        if (tiene(id, "grass", "dirt", "moss", "podzol", "mycelium", "farmland", "mud", "leaves", "_log", "clay")) {
            return pos.getY() >= 150 ? Elemento.AIRE : Elemento.TIERRA;
        }
        return pos.getY() >= 150 ? Elemento.AIRE : null;
    }

    private static boolean tiene(String id, String... partes) {
        for (String s : partes) {
            if (id.contains(s)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level l = ctx.getLevel();
        if (!l.isClientSide() && ctx.getPlayer() instanceof ServerPlayer p) {
            Elemento e = elemento(l, ctx.getClickedPos(), ctx.getClickedFace());
            if (e == null) {
                Plat.msg(p, Component.translatable("spiritlings.semilla.nada"), true);
            } else if (Espiritus.tiene(p, e)) {
                Plat.msg(p, Component.translatable("spiritlings.semilla.repetido", Espiritus.nombre(p, e), Component.translatable(e.clave())), true);
            } else {
                Vec3 donde = Vec3.atCenterOf(ctx.getClickedPos().relative(ctx.getClickedFace())).add(0, -0.2, 0);
                if (Espiritus.nacer(p, e, donde) && !p.isCreative()) {
                    ctx.getItemInHand().shrink(1);
                }
            }
        }
        return Plat.ok(l.isClientSide());
    }

    @Override
    protected void tooltip(ItemStack stack, Consumer<Component> add) {
        add.accept(Component.translatable("item.spiritlings.semilla.ayuda").withStyle(ChatFormatting.GRAY));
        for (Elemento e : Elemento.values()) {
            if (e.secreto()) {
                continue;
            }
            add.accept(Component.literal(" ").append(Component.translatable(e.clave()).withStyle(s -> s.withColor(e.color)))
                    .append(Component.literal(": ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable("spiritlings.nace." + e.id).withStyle(ChatFormatting.GRAY)));
        }
    }
}
