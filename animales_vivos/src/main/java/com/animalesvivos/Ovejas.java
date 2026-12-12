package com.animalesvivos;

import com.animalesvivos.plat.Nbt;
import com.animalesvivos.plat.Plat;
import com.animalesvivos.plat.Tipos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Ovejas mojadas: con la lluvia o en el agua se empapan. Mojadas caminan más lento (la lana pesa) y al salir del agua, a los dos
 * segundos, se sacuden salpicando. Se secan solas en unos 45 segundos. (Las gotas que escurren las dibuja cada cliente, para casi
 * todos los animales: {@code client/Goteo}.)
 */
public final class Ovejas {
    static final String MOJADA = AnimalesVivos.MODID + "_mojada";
    static final int SECADO = 900, SACUDE = SECADO - 40;
    /** Cuántas veces se sacudió una oveja (para las pruebas). */
    public static int sacudidas;

    private Ovejas() {
    }

    /** Cada 10 ticks. */
    static void tick(ServerLevel l) {
        if (!Config.ovejasMojadas) {
            return;
        }
        for (Entity e : l.getEntities(Tipos.SHEEP, x -> x.isAlive())) {
            revisar(l, e);
        }
    }

    public static int mojada(Entity e) {
        return Nbt.i(e.getPersistentData(), MOJADA);
    }

    public static void revisar(ServerLevel l, Entity e) {
        if (!(e instanceof LivingEntity o)) {
            return;
        }
        CompoundTag t = e.getPersistentData();
        int m = Nbt.i(t, MOJADA);
        if (e.isInWaterOrRain()) {
            m = SECADO;
            Plat.efecto(o, "minecraft:slowness", 30, 0);
        } else if (m > 0) {
            int antes = m;
            m = Math.max(0, m - 10);
            if (antes > SACUDE && m <= SACUDE) {
                sacudir(l, e);
            }
            if (m > SECADO / 2) {
                Plat.efecto(o, "minecraft:slowness", 30, 0);
            }
        }
        if (m > 0) {
            t.putInt(MOJADA, m);
        } else {
            t.remove(MOJADA);
        }
    }

    public static void sacudir(ServerLevel l, Entity e) {
        l.sendParticles(ParticleTypes.SPLASH, e.getX(), e.getY() + e.getBbHeight() * 0.7, e.getZ(), 45, 0.55, 0.3, 0.55, 0.3);
        if (e.onGround()) {
            e.setDeltaMovement(e.getDeltaMovement().add(0, 0.18, 0));
        }
        sacudidas++;
    }
}
