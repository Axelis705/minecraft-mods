package com.aldeanosvivos;

import net.minecraft.world.level.Level;

/** La hora del día (lo que se ve en el cielo) en todas las versiones: en 26.x Minecraft la cuenta con "relojes del mundo". */
public final class Hora {
    /** El atardecer: el cielo se pone naranja y el sol baja (en ticks del día). */
    public static final long TARDE = 11000, NOCHE = 12400;

    private Hora() {
    }

    /** Ticks desde el amanecer de hoy (0 a 23999). */
    public static long delDia(Level level) {
        //#if MC >= 26.1
        //$$ return Math.floorMod(level.getDefaultClockTime(), 24000L);
        //#else
        return Math.floorMod(level.getDayTime(), 24000L);
        //#endif
    }

    /** ¿Es de día (con luz)? */
    public static boolean deDia(Level level) {
        //#if MC >= 26.1
        //$$ return level.isBrightOutside();
        //#else
        return level.isDay();
        //#endif
    }

    /** ¿Se está poniendo el sol? */
    public static boolean atardecer(Level level) {
        long t = delDia(level);
        return t >= TARDE && t < NOCHE;
    }
}
