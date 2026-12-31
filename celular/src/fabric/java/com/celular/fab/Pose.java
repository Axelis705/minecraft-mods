package com.celular.fab;

import com.celular.Bolsillo;
import com.celular.client.PhonePoses;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Cómo se ponen los brazos de quien usa el celular (Forge deja crear poses nuevas; en Fabric las acomoda HumanoidModelMixin). */
public record Pose(String nombre, boolean dosManos, Fn fn) {
    public interface Fn {
        void apply(HumanoidModel<?> m, LivingEntity who, HumanoidArm arm);
    }

    /** La de siempre: tener algo en la mano. */
    public static final Pose ITEM = new Pose("ITEM", false, null);

    public static Pose create(String nombre, boolean dosManos, Fn fn) {
        return new Pose(nombre, dosManos, fn);
    }

    private static Pose de(LivingEntity e, InteractionHand h) {
        ItemStack s = e.getItemInHand(h);
        Pose p = Bolsillo.celular(s) ? PhonePoses.EXT.getArmPose(e, h, s) : ITEM;
        return p == ITEM ? null : p;
    }

    /** Acomoda ese brazo. true = ya quedó y el juego no debe tocarlo. */
    public static boolean poner(HumanoidModel<?> m, LivingEntity e, HumanoidArm arm) {
        if (!(e instanceof Player)) {
            return false;
        }
        InteractionHand h = e.getMainArm() == arm ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        Pose p = de(e, h);
        if (p != null) {
            p.fn.apply(m, e, arm);
            return true;
        }
        // el otro brazo tiene el celular agarrado con las dos manos: este también lo mueve él
        Pose o = de(e, h == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        return o != null && o.dosManos;
    }
}
