package com.axelismon.client;

import com.axelismon.serie.Lugares;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import org.joml.Vector3f;

/** Chispas doradas que suben alrededor de los cofres de las ruinas (su dibujo es entity/chest/ruina.png; ver CofreMixin). */
final class CofreRuina {
    private CofreRuina() {
    }

    private static final DustParticleOptions ORO = new DustParticleOptions(new Vector3f(1f, 0.82f, 0.35f), 0.7f);

    static void registrar() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level == null || mc.player == null || mc.isPaused() || mc.level.dimension() != Level.OVERWORLD || mc.player.tickCount % 3 != 0) {
                return;
            }
            for (long l : Lugares.cofres()) {
                BlockPos p = BlockPos.of(l);
                if (p.distSqr(mc.player.blockPosition()) > 28 * 28 || !(mc.level.getBlockState(p).getBlock() instanceof ChestBlock)) {
                    continue;
                }
                var r = mc.level.random;
                // en círculo alrededor del cofre
                double a = mc.player.tickCount * 0.13 + (r.nextInt(2) == 0 ? 0 : Math.PI);
                mc.level.addParticle(ORO, p.getX() + 0.5 + Math.cos(a) * 0.85, p.getY() + 0.15 + (mc.player.tickCount % 60) / 60.0 * 1.1, p.getZ() + 0.5 + Math.sin(a) * 0.85, 0, 0.02, 0);
                if (r.nextInt(9) == 0) {
                    mc.level.addParticle(ParticleTypes.END_ROD, p.getX() + r.nextDouble(), p.getY() + 1, p.getZ() + r.nextDouble(), 0, 0.03, 0);
                }
            }
        });
    }
}
