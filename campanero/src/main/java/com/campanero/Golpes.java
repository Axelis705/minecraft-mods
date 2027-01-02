package com.campanero;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;

/** Reglas de sus golpes que no dependen de cada ataque. */
final class Golpes {
    private Golpes() {
    }

    static void registrar() {
        MinecraftForge.EVENT_BUS.addListener(Golpes::alAtacar);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, Golpes::alMorir);
    }

    /** Si el servidor se acaba de trabar, sus golpes no entran: nadie pudo moverse. */
    private static void alAtacar(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer && e.getSource().getEntity() instanceof Campanero j && j.enGracia()) {
            e.setCanceled(true);
        }
    }

    private static void alMorir(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            for (Campanero j : p.level().getEntitiesOfClass(Campanero.class, p.getBoundingBox().inflate(128))) {
                j.murio(p);
            }
        }
    }
}
