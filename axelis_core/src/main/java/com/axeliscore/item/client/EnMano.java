package com.axeliscore.item.client;

import com.axeliscore.item.CoreItem;
import com.axeliscore.item.Empunadura;
import com.axeliscore.ui.Ui;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;

/** (Cliente) Mueve un objeto en la mano del jugador como lo pide su {@link CoreItem#empunar}. */
final class EnMano {
    /** Una por mano: 0 = derecha, 1 = izquierda. */
    private static final Empunadura[] MANOS = {new Empunadura(), new Empunadura()};
    private static final float[] SUELTA = {-1000, -1000}, PEGA = {-1000, -1000};
    private static final net.minecraft.world.item.Item[] QUE = new net.minecraft.world.item.Item[2];

    private EnMano() {
    }

    static boolean mover(CoreItem it, PoseStack ps, LocalPlayer p, HumanoidArm brazo, ItemStack st, float parte, float baja, float golpe) {
        int m = brazo == HumanoidArm.RIGHT ? 0 : 1;
        Empunadura e = MANOS[m];
        float t = Ui.tiempo(), lado = m == 0 ? 1 : -1;
        boolean principal = brazo == p.getMainArm();
        boolean usa = p.isUsingItem() && (p.getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND) == principal;
        if (QUE[m] != it) {
            QUE[m] = it;
            e.uso = -1;
            SUELTA[m] = PEGA[m] = -1000;
            e.golpe = 0;
        }
        if (golpe > 0 && (e.golpe <= 0 || golpe < e.golpe)) {
            PEGA[m] = t;
        }
        if (usa) {
            e.uso = Math.max(0, p.getTicksUsingItem() + parte);
        } else if (e.uso >= 0) {
            e.cargo = e.uso;
            e.uso = -1;
            SUELTA[m] = t;
        }
        e.soltado = t - SUELTA[m];
        e.pegado = t - PEGA[m];
        e.golpe = golpe;
        e.baja = baja;
        e.tiempo = t;
        e.limpiar();
        if (!it.empunar(st, e)) {
            return false;
        }
        ps.translate(lado * 0.56F, -0.52F - e.baja * 0.6F, -0.72F);
        ps.translate(lado * (e.x + e.px), e.y + e.py, e.z + e.pz);
        ps.mulPose(new Quaternionf().rotationYXZ((float) Math.toRadians(lado * e.gy), (float) Math.toRadians(e.gx), (float) Math.toRadians(lado * e.gz)));
        ps.translate(-lado * e.px, -e.py, -e.pz);
        return true;
    }
}
