package com.campanero;

import com.axeliscore.combat.Jefe;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;

/** Reglas de sus golpes que no dependen de cada ataque. */
final class Golpes {
    /**
     * Lo más que puede traer un golpe de un jefe. El remate del Core llega con mil millones de daño, y Minecraft calcula el desgaste de la armadura
     * punto por punto si tiene «Irrompibilidad»: el servidor se quedaba 14 segundos contando. Con esto sobra para matar a quien ya está en medio
     * corazón, con la mejor armadura y Resistencia IV, y la armadura casi no se gasta.
     */
    static final float TOPE = 60F;

    private Golpes() {
    }

    static void registrar() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, Golpes::alDanar);
        MinecraftForge.EVENT_BUS.addListener(Golpes::alAtacar);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, Golpes::alMorir);
    }

    private static void alDanar(LivingHurtEvent e) {
        if (e.getEntity() instanceof ServerPlayer && e.getSource().getEntity() instanceof Jefe && e.getAmount() > 10000F) {
            e.setAmount(TOPE);
        }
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
