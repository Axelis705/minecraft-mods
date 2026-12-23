package com.celular.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;

/**
 * Caminar con el celular en la mano: las teclas de moverse siguen sirviendo mientras está abierto (salvo al escribir). Minecraft suelta
 * todas las teclas al abrir una pantalla y Forge las marca como "solo en el juego", así que aquí se vuelven a permitir mientras dura.
 */
final class Caminar {
    private static KeyMapping[] teclas;
    private static IKeyConflictContext[] antes;

    private Caminar() {
    }

    static void empezar() {
        Prefs.load();
        if (teclas != null || !Prefs.walk) {
            return;
        }
        var o = Minecraft.getInstance().options;
        teclas = new KeyMapping[]{o.keyUp, o.keyLeft, o.keyDown, o.keyRight, o.keyJump, o.keySprint};
        antes = new IKeyConflictContext[teclas.length];
        for (int i = 0; i < teclas.length; i++) {
            antes[i] = teclas[i].getKeyConflictContext();
            teclas[i].setKeyConflictContext(KeyConflictContext.UNIVERSAL);
        }
    }

    static void terminar() {
        if (teclas == null) {
            return;
        }
        soltar();
        for (int i = 0; i < teclas.length; i++) {
            teclas[i].setKeyConflictContext(antes[i]);
        }
        teclas = null;
    }

    /** Deja de caminar (al escribir, por ejemplo). */
    static void soltar() {
        if (teclas != null) {
            for (KeyMapping k : teclas) {
                k.setDown(false);
            }
        }
    }

    /** ¿Era una tecla de moverse? Si sí, la aprieta o la suelta. */
    static boolean tecla(java.util.function.Predicate<KeyMapping> es, boolean abajo) {
        boolean si = false;
        if (teclas != null) {
            for (KeyMapping k : teclas) {
                if (es.test(k)) {
                    k.setDown(abajo);
                    si = true;
                }
            }
        }
        return si;
    }

    static boolean caminando() {
        return teclas != null && (teclas[0].isDown() || teclas[1].isDown() || teclas[2].isDown() || teclas[3].isDown());
    }
}
