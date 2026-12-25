package com.endupdate.client;

import com.endupdate.dragon.Guardian;
import net.minecraft.client.Minecraft;

/** (Cliente) Lo que la pelea cambia de la pantalla: la niebla del End. */
final class Pantalla {
    private Pantalla() {
    }

    /** Los dragones nuevos que hay cerca. Lo preguntan muchas cosas en cada cuadro: se busca una sola vez por tick. */
    static java.util.List<Guardian> dragones(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            hay = java.util.List.of();
            mundo = null;
            return hay;
        }
        long t = mc.level.getGameTime();
        if (t != visto || mundo != mc.level) {
            visto = t;
            mundo = mc.level;
            hay = mc.level.getEntitiesOfClass(Guardian.class, mc.player.getBoundingBox().inflate(250));
        }
        return hay;
    }

    private static long visto = -1;
    private static Object mundo;
    private static java.util.List<Guardian> hay = java.util.List.of();

    /** En la pelea Minecraft cierra la niebla y a lo lejos el dragón no se vería venir: aquí se abre hasta donde alcance la vista. */
    static boolean niebla(net.minecraftforge.client.event.ViewportEvent.RenderFog e) {
        if (e.getType() != net.minecraft.world.level.material.FogType.NONE || dragones(Minecraft.getInstance()).isEmpty()) {
            return false;
        }
        float lejos = Math.max(e.getFarPlaneDistance(), Math.min(192F, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16F));
        e.setFarPlaneDistance(lejos);
        e.setNearPlaneDistance(lejos * 0.55F);
        return true;
    }
}
