package com.axeliscore.shaders.client;

/**
 * Los shaders propios en 26.x: resplandor y color de cada calidad (el juego dibuja el mundo de otra forma, y las sombras y el agua de aquí
 * todavía no están hechas para esa versión). Son los efectos de {@code assets/axelis_core/post_effect}; en cada cuadro se pide el que toca.
 */
public final class Pantalla26 {
    /** (Pruebas) Cuadros en los que se pidió el efecto. */
    public static int pedidos;

    private Pantalla26() {
    }

    /** (Core) Al colocar la cámara de cada cuadro: el juego acaba de juntar la lista de efectos de pantalla de este cuadro. */
    public static void cuadro() {
        //#if MC >= 26.1
        //$$ net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        //$$ if (!ShadersCore.activos() || mc.level == null) {
        //$$     return;
        //$$ }
        //$$ try {
        //$$     // de día (0) a noche (5), según cuánto oscurece el cielo
        //$$     float oscuro = mc.level.dimensionType().hasSkyLight() ? Math.max(0, Math.min(1, mc.level.getSkyDarken() / 11F)) : 0.8F;
        //$$     var id = com.axeliscore.plat.Ids.core(ShadersCore.CALIDADES[ShadersCore.calidad()] + "_" + Math.round(oscuro * 5));
        //$$     var lista = mc.gameRenderer.getRequestedPostEffects();
        //$$     if (!lista.contains(id)) {
        //$$         lista.add(id);
        //$$         pedidos++;
        //$$     }
        //$$ } catch (RuntimeException e) {
        //$$     ShadersCore.fallo("pedir los efectos de pantalla", e);
        //$$ }
        //#endif
    }
}
