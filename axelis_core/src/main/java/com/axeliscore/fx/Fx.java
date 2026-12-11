package com.axeliscore.fx;

import com.axeliscore.net.CoreNet;
import com.axeliscore.net.Txt;
import com.axeliscore.plat.Plat;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/**
 * Efectos para un jugador, desde el servidor: temblor de cámara, destello, viñeta, título grande y avisos. Ejemplos:
 * <pre>
 *     Fx.shake(p, 0.8F, 20);                                   // temblor fuerte un segundo
 *     Fx.flash(p, 0xFFFFFFFF, 8);                              // destello blanco
 *     Fx.rayos(p, portal, 0xB0FFE0A0, 100);                    // rayos de luz desde un punto (1.8)
 *     Fx.title(p, Component.literal("¡Récord!"), Component.literal("42 cm"), 0xFFD166);
 *     Fx.toast(p, new ItemStack(Items.COD), Component.literal("¡Nuevo pez!"), Component.literal("Bacalao"), 0x7FF0E0);
 * </pre>
 */
public final class Fx {
    public static final int SHAKE = 0, FLASH = 1, VIGNETTE = 2;

    private Fx() {
    }

    /** Temblor: {@code strength} 0.2 suave … 1.5 muy fuerte. */
    public static void shake(ServerPlayer p, float strength, int ticks) {
        CoreNet.NET.toPlayer(p, new CoreNet.FxMsg(SHAKE, 0, strength, ticks));
    }

    /** Temblor para todos los jugadores cerca de algo (más suave cuanto más lejos). */
    public static void shakeNear(Entity at, double radius, float strength, int ticks) {
        for (var pl : at.level().players()) {
            if (pl instanceof ServerPlayer sp) {
                double d = sp.distanceTo(at);
                if (d <= radius) {
                    shake(sp, strength * (float) (1 - d / radius * 0.7), ticks);
                }
            }
        }
    }

    /** Destello de un color (ARGB; la opacidad es la del inicio y se desvanece). */
    public static void flash(ServerPlayer p, int argb, int ticks) {
        CoreNet.NET.toPlayer(p, new CoreNet.FxMsg(FLASH, argb, 1F, ticks));
    }

    /** Bordes oscurecidos (o de un color) que se desvanecen. */
    public static void vignette(ServerPlayer p, int argb, int ticks) {
        CoreNet.NET.toPlayer(p, new CoreNet.FxMsg(VIGNETTE, argb, 1F, ticks));
    }

    /**
     * Rayos de luz que salen de un punto del mundo (el brillo de un jefe, un portal, un tesoro, el sol): se ven cuando el jugador tiene
     * ese punto a la vista y se apagan suave si algo lo tapa. Color ARGB (la opacidad es la fuerza).
     */
    public static void rayos(ServerPlayer p, net.minecraft.world.phys.Vec3 pos, int argb, int ticks) {
        CoreNet.NET.toPlayer(p, new CoreNet.RayosMsg(pos.x, pos.y, pos.z, argb, ticks));
    }

    /** Rayos de luz para todos los jugadores cerca de un punto. */
    public static void rayosCerca(net.minecraft.server.level.ServerLevel l, net.minecraft.world.phys.Vec3 pos, double radio, int argb, int ticks) {
        for (ServerPlayer p : l.players()) {
            if (p.distanceToSqr(pos) <= radio * radio) {
                rayos(p, pos, argb, ticks);
            }
        }
    }

    /** Título grande en el centro con subtítulo (aparece con un salto y se desvanece). */
    public static void title(ServerPlayer p, Component title, Component sub, int rgb) {
        CoreNet.NET.toPlayer(p, new CoreNet.TitleMsg(Txt.pack(title), Txt.pack(sub), rgb, 60));
    }

    /** Título grande con el estilo Axelis (letra Negra entre dos guías, con el diamante arriba). */
    public static void titleAxelis(ServerPlayer p, Component title, Component sub, int rgb) {
        CoreNet.NET.toPlayer(p, new CoreNet.TitleMsg(Txt.pack(title), Txt.pack(sub), (rgb & 0xFFFFFF) | com.axeliscore.ui.Toasts.AXELIS << 24, 60));
    }

    /** Aviso con el estilo Axelis (cristal, etiqueta espaciada, letra propia). {@code rgb}: color de la etiqueta (0 = dorado). */
    public static void toastAxelis(ServerPlayer p, ItemStack icon, Component title, Component text, int rgb) {
        toast(p, icon, title, text, ((rgb & 0xFFFFFF) == 0 ? com.axeliscore.ui.Axelis.ORO & 0xFFFFFF : rgb & 0xFFFFFF)
                | com.axeliscore.ui.Toasts.AXELIS << 24);
    }

    /** Aviso que entra por la derecha con el dibujo de un objeto. */
    public static void toast(ServerPlayer p, ItemStack icon, Component title, Component text, int rgb) {
        CoreNet.NET.toPlayer(p, new CoreNet.ToastMsg(icon.isEmpty() ? "" : Plat.itemId(icon.getItem()), Txt.pack(title), Txt.pack(text), rgb));
    }
}
