package com.axeliscore.vida.client;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import com.axeliscore.data.client.ClientData;
import com.axeliscore.ui.Teclas;
import com.axeliscore.vida.Vida;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ViewportEvent;

/**
 * (Cliente) Lo que va en el juego del jugador de la calidad de vida ({@link Vida}): el acercamiento con tecla (Z, se cambia en
 * Controles) y avisarle al servidor qué comodidades tiene prendidas en sus ajustes.
 */
public final class VidaCliente {
    /** Cuánto acerca (4 = las cosas se ven cuatro veces más cerca). */
    private static final float ACERCA = 4F;
    private static Object conexion;
    private static float nivel;
    private static long cuando;
    /** (Pruebas) Como si la tecla de acercar estuviera apretada. */
    public static boolean prueba;

    private VidaCliente() {
    }

    /** ¿Está prendida esa comodidad en los ajustes de este jugador? */
    public static boolean prendida(String clave) {
        return Config.of(AxelisCore.MODID).bool("vida_" + clave, true, "Calidad de vida: " + clave);
    }

    /** Le manda al servidor las preferencias (al entrar a un mundo y cada vez que se cambia un interruptor). */
    public static void avisar() {
        if (Minecraft.getInstance().getConnection() != null) {
            boolean[] v = new boolean[Vida.CLAVES.length];
            for (int i = 0; i < v.length; i++) {
                v[i] = prendida(Vida.CLAVES[i]);
            }
            ClientData.send(Vida.PREF, Vida.paquete(v));
        }
    }

    /** (Core) Cada tick del cliente. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Object c = mc.player == null ? null : mc.getConnection();
        if (c != conexion) {
            conexion = c;
            if (c != null) {
                avisar();
            }
        }
    }

    private static boolean apretada() {
        if (prueba) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        Teclas.Tecla tecla = Vida.teclaAcercar;
        return tecla != null && tecla.mapping instanceof KeyMapping k && k.isDown() && mc.player != null
                && com.axeliscore.plat.client.Screens.current() == null;
    }

    /** (Core) El campo de visión de este cuadro: con la tecla apretada se acerca suave, y al soltarla vuelve. */
    public static void fov(ViewportEvent.ComputeFov e) {
        long ahora = System.nanoTime();
        float dt = cuando == 0 ? 0F : Math.min(0.1F, (ahora - cuando) / 1.0e9F);
        cuando = ahora;
        float meta = apretada() ? 1F : 0F;
        // llega en un sexto de segundo
        nivel = meta > nivel ? Math.min(meta, nivel + dt * 6F) : Math.max(meta, nivel - dt * 6F);
        if (nivel > 0.001F && e.usedConfiguredFov()) {
            float s = nivel * nivel * (3F - 2F * nivel);
            e.setFOV((float) (e.getFOV() / (1F + (ACERCA - 1F) * s)));
        }
    }

    /** (Pruebas) Cuánto está acercado ahora (0 a 1). */
    public static float nivel() {
        return nivel;
    }
}
