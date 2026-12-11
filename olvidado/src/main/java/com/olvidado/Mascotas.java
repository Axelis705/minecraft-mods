package com.olvidado;

import com.olvidado.plat.Plat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Mascotas a salvo: tus golpes, flechas y barridos de espada ya no lastiman a tus propias mascotas (perros, gatos, loros, caballos...)
 * por accidente. Si de verdad quieres pegarle a tu mascota, agáchate.
 */
public final class Mascotas {
    private static final Map<UUID, Long> AVISO = new HashMap<>();

    private Mascotas() {
    }

    /** Devuelve true si ese daño se debe evitar. */
    static boolean proteger(LivingEntity victima, DamageSource src) {
        if (!Config.mascotasASalvo || victima.level().isClientSide()) {
            return false;
        }
        Entity e = src.getEntity();
        if (!(e instanceof Player p) || p.isShiftKeyDown()) {
            return false;
        }
        // perros, gatos, loros, caballos, burros, llamas...: todos los que pueden tener dueño
        if (!(victima instanceof OwnableEntity o)) {
            return false;
        }
        UUID dueno = dueno(o);
        if (dueno == null || !dueno.equals(p.getUUID())) {
            return false;
        }
        long ahora = System.currentTimeMillis();
        Long antes = AVISO.get(p.getUUID());
        if (antes == null || ahora - antes > 3000) {
            AVISO.put(p.getUUID(), ahora);
            Plat.msg(p, Component.translatable("olvidado.mascota.cuidado", victima.getDisplayName()).withStyle(ChatFormatting.YELLOW), true);
            if (victima.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HEART, victima.getX(), victima.getY() + victima.getBbHeight() + 0.3, victima.getZ(), 2,
                        0.2, 0.1, 0.2, 0.0);
            }
        }
        return true;
    }

    private static UUID dueno(OwnableEntity o) {
        //#if MC >= 26.1
        //$$ var r = o.getOwnerReference();
        //$$ return r == null ? null : r.getUUID();
        //#else
        return o.getOwnerUUID();
        //#endif
    }

    static void salio(UUID u) {
        AVISO.remove(u);
    }
}
