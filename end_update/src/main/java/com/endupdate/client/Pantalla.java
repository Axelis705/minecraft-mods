package com.endupdate.client;

import com.endupdate.dragon.Guardian;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;

/** (Cliente) Lo que la pelea cambia de la pantalla: la niebla del End y la barra de Minecraft, que se esconde. */
final class Pantalla {
    private Pantalla() {
    }

    /** ¿Hay un dragón nuevo cerca? (se revisa una vez por tick) */
    private static boolean hayDragon() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return false;
        }
        long t = mc.level.getGameTime();
        if (t != visto) {
            visto = t;
            hay = !mc.level.getEntitiesOfClass(Guardian.class, mc.player.getBoundingBox().inflate(250)).isEmpty();
        }
        return hay;
    }

    private static long visto = -1;
    private static boolean hay;

    /** En la pelea Minecraft cierra la niebla y a lo lejos el dragón no se vería venir: aquí se abre hasta donde alcance la vista. */
    static boolean niebla(net.minecraftforge.client.event.ViewportEvent.RenderFog e) {
        if (e.getType() != net.minecraft.world.level.material.FogType.NONE || !hayDragon()) {
            return false;
        }
        float lejos = Math.max(e.getFarPlaneDistance(), Math.min(192F, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16F));
        e.setFarPlaneDistance(lejos);
        e.setNearPlaneDistance(lejos * 0.55F);
        return true;
    }

    /** La barra del dragón de Minecraft no se dibuja mientras está el nuevo, que trae la suya. */
    static boolean barraVieja(CustomizeGuiOverlayEvent.BossEventProgress e) {
        if (e.getBossEvent().getName().getContents() instanceof TranslatableContents t && t.getKey().equals("entity.minecraft.ender_dragon") && hayDragon()) {
            e.setIncrement(0);
            return true;
        }
        return false;
    }
}
