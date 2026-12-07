package com.axeliscore.arma;

import com.axeliscore.item.CoreItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Un arma (API 16): un {@link CoreItem} con su {@link ArmaDef}. Se dibuja con su modelo de Blockbench ({@link #modelo3d}); en primera
 * persona va con guantes y se mueve sola al disparar y al recargar (huesos {@code corredera}, {@code martillo}, {@code tambor},
 * {@code bomba}, {@code cerrojo}, {@code cargador}, {@code cuerda}, {@code canones}, {@code mano_izq}, {@code mano_der} y {@code fogonazo},
 * si el modelo los tiene; ver {@link com.axeliscore.arma.client.ArmaRenderer}).
 * <p>
 * Clic izquierdo dispara, clic derecho apunta y R recarga. No golpea cuerpo a cuerpo ni rompe bloques.
 */
public class ArmaItem extends CoreItem {
    private final ArmaDef def;
    /** El modelo con las manos (primera persona); null = el mismo de siempre. */
    private net.minecraft.resources.ResourceLocation geoMano;

    public ArmaItem(Properties props, ArmaDef def) {
        super(props.stacksTo(1));
        this.def = def;
    }

    public ArmaDef def() {
        return def;
    }

    /** El modelo que se ve en primera persona (con guantes); si no se da, el normal. */
    public ArmaItem modeloMano(net.minecraft.resources.ResourceLocation geo) {
        this.geoMano = geo;
        return this;
    }

    public net.minecraft.resources.ResourceLocation geoMano() {
        return geoMano != null ? geoMano : geo3d();
    }

    @Override
    protected boolean onUse(Level level, Player player, InteractionHand hand) {
        // el clic derecho apunta (lo hace el cliente); no hace nada más
        return false;
    }

    @Override
    protected void tooltip(ItemStack stack, Consumer<Component> add) {
        add.accept(Component.translatable("axelis_core.arma.dano", fmt(def.dano * def.perdigones)).withStyle(net.minecraft.ChatFormatting.GRAY));
        add.accept(Component.translatable("axelis_core.arma.cadencia", fmt(20F / def.cadencia)).withStyle(net.minecraft.ChatFormatting.GRAY));
        add.accept(Component.translatable("axelis_core.arma.cargador", def.cargador).withStyle(net.minecraft.ChatFormatting.GRAY));
        add.accept(Component.translatable("axelis_core.arma.teclas").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }

    static String fmt(float v) {
        return v == Math.round(v) ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.ROOT, "%.1f", v);
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, net.minecraft.world.entity.Entity entity) {
        // no se golpea con el arma
        return true;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    //#if MC < 26.1
    @Override
    public boolean canAttackBlock(net.minecraft.world.level.block.state.BlockState state, Level level, net.minecraft.core.BlockPos pos, Player player) {
        return false;
    }

    @Override
    public void initializeClient(Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> c) {
        c.accept(com.axeliscore.arma.client.ArmaRenderer.extension());
    }
    //#endif
}
