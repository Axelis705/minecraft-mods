package com.renacer;

import net.minecraft.advancements.Advancement;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.FakePlayer;

/**
 * Los logros de la pestaña "Renacer" (data/renacer/advancements): casi todos se dan desde el código (criterio "hecho", que el juego no da
 * solo). La receta del altar se desbloquea al tener una lágrima de ghast u obsidiana llorona, o cuando alguien muere.
 */
public final class Logros {
    private Logros() {
    }

    public static final String ALMA = "alma", FANTASMA = "fantasma", RELIQUIA = "reliquia", SALVADOR = "salvador", TRATO = "trato", RENACIDO = "renacido";
    public static final ResourceLocation RECETA_ALTAR = new ResourceLocation(Renacer.MODID, "altar");

    /** Le da el logro {@code id} a un jugador de verdad (los de mentira de las pruebas no tienen logros). */
    public static void dar(ServerPlayerEntity p, String id) {
        Advancement a = logro(p, id);
        if (a != null && p.getAdvancements().award(a, "hecho")) {
            Renacer.LOGGER.info("RENACER_LOGRO {} {}", p.getScoreboardName(), id);
        }
    }

    /** ¿Ya tiene el logro? (para no revisarlo a cada rato). */
    public static boolean tiene(ServerPlayerEntity p, String id) {
        Advancement a = logro(p, id);
        return a == null || p.getAdvancements().getOrStartProgress(a).isDone();
    }

    /** La receta del Altar del Renacer en su libro de recetas (con el aviso de "receta nueva"). */
    public static void receta(ServerPlayerEntity p) {
        if (p != null && !(p instanceof FakePlayer) && p.connection != null) {
            p.awardRecipesByKey(new ResourceLocation[] {RECETA_ALTAR});
        }
    }

    private static Advancement logro(ServerPlayerEntity p, String id) {
        if (p == null || p instanceof FakePlayer || p.connection == null || p.getServer() == null) {
            return null;
        }
        return p.getServer().getAdvancements().getAdvancement(new ResourceLocation(Renacer.MODID, id));
    }

    /** ¿Están cargados los logros del mod? (para la prueba automática). */
    public static boolean cargados(net.minecraft.server.MinecraftServer s) {
        for (String id : new String[] {"raiz", ALMA, FANTASMA, RELIQUIA, "altar", SALVADOR, TRATO, RENACIDO}) {
            if (s.getAdvancements().getAdvancement(new ResourceLocation(Renacer.MODID, id)) == null) {
                Renacer.LOGGER.error("RENACER_PRUEBA_FALLO no se cargó el logro renacer:{}", id);
                return false;
            }
        }
        return s.getAdvancements().getAdvancement(new ResourceLocation(Renacer.MODID, "recipes/altar")) != null;
    }
}
