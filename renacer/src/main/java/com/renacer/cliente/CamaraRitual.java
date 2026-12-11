package com.renacer.cliente;

import com.renacer.altar.Ritual;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.event.TickEvent;

/**
 * (Cliente) Mientras su ritual va en curso, el alma ve todo como en una película: da vueltas alrededor del altar acercándose poco a poco y
 * siempre mirando al centro, hasta el momento en que renace (entonces vuelve a sus ojos, ya parado sobre el altar).
 */
public final class CamaraRitual {
    private CamaraRitual() {
    }

    private static BlockPos altar;
    private static long inicio;
    private static boolean activa;
    private static float giro0;
    private static int hasta = Ritual.RENACE + 3;

    public static void empezar(BlockPos pos, long t0) {
        empezar(pos, t0, Ritual.RENACE + 3);
    }

    /** Igual, pero la cámara sigue dando vueltas hasta {@code fin} (para el video del ritual de muestra). */
    public static void empezar(BlockPos pos, long t0, int fin) {
        hasta = fin;
        altar = pos;
        inicio = t0;
        activa = true;
        ClientPlayerEntity p = Minecraft.getInstance().player;
        giro0 = p == null ? 0 : (float) Math.toDegrees(Math.atan2(p.getZ() - (pos.getZ() + 0.5), p.getX() - (pos.getX() + 0.5)));
    }

    public static boolean activa() {
        return activa;
    }

    private static Vector3d donde(float t) {
        float k = Ritual.entre(t, Ritual.CAMARA, Ritual.RENACE) - 0.25F * Ritual.entre(t, Ritual.RENACE + 5, Ritual.FIN);
        double rad = MathHelper.lerp(k, 7.0F, 4.2F);
        double alto = MathHelper.lerp(k, 3.6F, 1.9F);
        // da vueltas más despacio mientras la grieta está abierta (para verla bien)
        double ang = Math.toRadians(giro0 + t * 0.9 - 0.55 * Math.max(0, t - Ritual.GRIETA));
        return new Vector3d(altar.getX() + 0.5 + Math.cos(ang) * rad, altar.getY() + alto, altar.getZ() + 0.5 + Math.sin(ang) * rad);
    }

    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !activa) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.level == null || !p.isSpectator()) {
            activa = false;
            return;
        }
        float t = mc.level.getGameTime() - inicio;
        if (t > hasta || t < -Ritual.OFRENDA - 20) {
            activa = false;
            return;
        }
        if (t < Ritual.CAMARA) {
            return;
        }
        Vector3d v = donde(t);
        p.setPos(v.x, v.y, v.z);
        p.setDeltaMovement(0, 0, 0);
    }

    public static void camara(EntityViewRenderEvent.CameraSetup e) {
        if (!activa || altar == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float t = mc.level.getGameTime() - inicio + (float) e.getRenderPartialTicks();
        if (t < Ritual.CAMARA) {
            return;
        }
        Vector3d c = e.getInfo().getPosition();
        // mira a la reliquia, luego al centro de la grieta y al final a la cara del que renace
        double my = altar.getY() + 1.4 + 0.65 * Ritual.entre(t, Ritual.GRIETA, Ritual.ABRE) - 0.25 * Ritual.entre(t, Ritual.CUERPO + 20, Ritual.RENACE);
        double mx = altar.getX() + 0.5, mz = altar.getZ() + 0.5;
        double dx = mx - c.x, dy = my - c.y, dz = mz - c.z;
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90F;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        e.setYaw(yaw);
        e.setPitch(pitch);
        ClientPlayerEntity p = mc.player;
        if (p != null) {
            p.yRot = yaw;
            p.xRot = pitch;
        }
    }
}
