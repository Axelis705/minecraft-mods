package com.axeliscore.anim.mc;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.PlayerStore;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Poses del jugador (servidor): una animación de Blockbench en el cuerpo de un jugador de verdad (brazos, cabeza, cuerpo y piernas), que
 * ven todos los que estén cerca. Sirve para gestos y trucos (brindar, lanzar una botella, saludar) sin cambiar el modelo del jugador.
 * <pre>
 * PosesJugador.tocar(jugador, Ids.rl("mimod", "animations/jugador.animation.json"), "brindis");
 * PosesJugador.parar(jugador);
 * </pre>
 * La animación se hace sobre la plantilla de jugador de Blockbench: los huesos se llaman {@code head}, {@code body}, {@code right_arm},
 * {@code left_arm}, {@code right_leg}, {@code left_leg} (o en español: cabeza, cuerpo, brazo_der, brazo_izq, pierna_der, pierna_izq). Los
 * giros van en grados como en Blockbench (un brazo a -90 en x queda hacia delante). La cabeza se suma a donde mira el jugador.
 * <p>
 * En 1.20.1 y 1.21.1 se ve siempre; en 26.x solo mientras el jugador tiene en la mano un objeto que la pida
 * ({@code PosesJugadorCliente.pose(...)} desde la extensión de cliente del objeto; los {@link com.axeliscore.item.CoreItem} ya lo hacen).
 */
public final class PosesJugador {
    public static final String KEY = AxelisCore.MODID + ":pose_jugador";

    private PosesJugador() {
    }

    /** Toca una animación una vez (o en bucle si así está en el archivo). */
    public static void tocar(ServerPlayer p, ResourceLocation archivo, String animacion) {
        tocar(p, archivo, animacion, 1F);
    }

    public static void tocar(ServerPlayer p, ResourceLocation archivo, String animacion, float velocidad) {
        CompoundTag t = new CompoundTag();
        t.putInt("e", p.getId());
        t.putString("archivo", archivo.toString());
        t.putString("anim", animacion);
        t.putFloat("vel", velocidad);
        var s = com.axeliscore.plat.Plat.server(p);
        if (s != null) {
            PlayerStore.Sync.toAll(s, KEY, t);
        }
    }

    /** Deja de animar (vuelve a la pose normal, suave). */
    public static void parar(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.putInt("e", p.getId());
        t.putString("anim", "");
        var s = com.axeliscore.plat.Plat.server(p);
        if (s != null) {
            PlayerStore.Sync.toAll(s, KEY, t);
        }
    }
}
