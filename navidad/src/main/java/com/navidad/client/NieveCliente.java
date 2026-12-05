package com.navidad.client;

import com.navidad.Navidad;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * En temporada navideña caen copitos de nieve alrededor de quien está a cielo abierto (solo se ve; no cambia el clima): más en lo frío,
 * poquitos en lo templado y nada en el desierto, la sabana o las tierras baldías.
 */
@Mod.EventBusSubscriber(modid = Navidad.MODID, value = Dist.CLIENT)
public final class NieveCliente {
    private NieveCliente() {
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused() || mc.level.isRaining() || !Montar.temporada()) {
            return;
        }
        if (!mc.level.dimensionType().hasSkyLight() || mc.level.dimensionType().hasCeiling()) {
            return;
        }
        // en el desierto, la sabana o las tierras baldías no cae; en lo frío cae más
        float temp = mc.level.getBiome(mc.player.blockPosition()).value().getBaseTemperature();
        if (temp >= 1.0F) {
            return;
        }
        int copos = temp < 0.3F ? 6 : temp < 0.7F ? 3 : 2;
        // en Nochebuena nieva más (también en lo templado) y entre los copos bajan chispitas doradas
        boolean nochebuena = com.navidad.Ciclo.cliente.nochebuena();
        if (nochebuena) {
            copos = copos * 2 + 2;
        }
        RandomSource r = mc.level.random;
        if (nochebuena && r.nextInt(3) == 0) {
            double x = mc.player.getX() + (r.nextDouble() - 0.5) * 22, y = mc.player.getEyeY() + 2 + r.nextDouble() * 6;
            double z = mc.player.getZ() + (r.nextDouble() - 0.5) * 22;
            if (mc.level.canSeeSky(BlockPos.containing(x, y, z))) {
                com.axeliscore.fx.client.Brillos.add(com.axeliscore.fx.client.Brillos.CHISPA, x, y, z, (r.nextDouble() - 0.5) * 0.01, -0.025, (r.nextDouble() - 0.5) * 0.01,
                        0xFFE6A0, 0xFFB040, 0.09F, 0.05F, 90 + r.nextInt(60), 0F, 1F, 1F);
            }
        }
        double px = mc.player.getX(), py = mc.player.getEyeY(), pz = mc.player.getZ();
        for (int i = 0; i < copos; i++) {
            double x = px + (r.nextDouble() - 0.5) * 28, y = py + 4 + r.nextDouble() * 10, z = pz + (r.nextDouble() - 0.5) * 28;
            BlockPos b = BlockPos.containing(x, y, z);
            if (!mc.level.canSeeSky(b)) {
                continue;
            }
            mc.level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, (r.nextDouble() - 0.5) * 0.03, -0.06 - r.nextDouble() * 0.04,
                    (r.nextDouble() - 0.5) * 0.03);
        }
    }
}
