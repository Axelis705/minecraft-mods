package com.axeliscore;

/**
 * Los ejemplos del Core (Mara e Iker, la Persona de muestra, las criaturas, el Coloso, la galería y los comandos que los usan) son
 * solo para probar la librería: en los mods que usan el Core no aparecen. Se activan solos en el entorno de desarrollo (runClient,
 * runServer), en las pruebas automáticas ({@code -Daxcore.autotest=...}) o a mano: con {@code -Daxcore.ejemplos=true} o, más fácil
 * en una instancia normal (CurseForge), con un archivo vacío {@code config/axelis_core_ejemplos.txt} en la carpeta del juego (borrarlo
 * los apaga). En el servidor y en el cliente a la vez: si solo uno los tiene, no se pueden conectar.
 */
public final class Ejemplos {
    private static final boolean ACTIVOS = calcular();

    private Ejemplos() {
    }

    private static boolean calcular() {
        if (Boolean.getBoolean("axcore.ejemplos")) {
            return true;
        }
        if (!System.getProperty("axcore.autotest", "").isEmpty()) {
            return true;
        }
        try {
            // la carpeta del juego es la carpeta de trabajo, en el cliente y en el servidor
            if (java.nio.file.Files.exists(java.nio.file.Paths.get("config", "axelis_core_ejemplos.txt"))) {
                return true;
            }
        } catch (RuntimeException e) {
            // sin permiso de leer: como si no estuviera
        }
        try {
            return !net.minecraftforge.fml.loading.FMLEnvironment.production;
        } catch (Throwable e) {
            return false;
        }
    }

    /** ¿Están los ejemplos? */
    public static boolean activos() {
        return ACTIVOS;
    }

    /** Mensaje para los comandos de ejemplo cuando no están. */
    public static int noEstan(net.minecraft.commands.CommandSourceStack s) {
        s.sendFailure(net.minecraft.network.chat.Component.literal(
                "Los ejemplos del Core solo están en pruebas (crea el archivo config/axelis_core_ejemplos.txt y reinicia el juego)"));
        return 0;
    }
}
