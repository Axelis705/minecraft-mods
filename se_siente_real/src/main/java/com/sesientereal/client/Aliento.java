package com.sesientereal.client;

import com.sesientereal.Clima;
import com.sesientereal.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** (Cliente) En el frío se ve el aliento: cada pocos segundos sale una nubecita de la boca de cada jugador. */
public final class Aliento {
    /** Para la prueba con fotos: echar vaho todo el tiempo. */
    static boolean siempre;
    private static int ticks;

    private Aliento() {
    }

    static void tick() {
        ticks++;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel l = mc.level;
        if (l == null || !Config.aliento || mc.player == null) {
            return;
        }
        for (Player p : l.players()) {
            if (p.isSpectator() || p.isInvisible() || p.isUnderWater() || p.distanceToSqr(mc.player) > 32 * 32) {
                continue;
            }
            int fase = (ticks + Math.abs(p.getId() * 37)) % 70;
            if (!(siempre ? fase % 10 < 5 : fase < 6) || !Clima.frio(l, BlockPos.containing(p.getEyePosition()))) {
                continue;
            }
            Vec3 mira = p.getLookAngle();
            Vec3 boca = p.getEyePosition().add(mira.scale(0.32)).add(0, -0.13, 0);
            l.addParticle(ParticleTypes.POOF, boca.x, boca.y, boca.z, mira.x * 0.03, 0.008, mira.z * 0.03);
        }
    }
}
