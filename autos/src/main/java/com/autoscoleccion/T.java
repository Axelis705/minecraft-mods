package com.autoscoleccion;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Textos traducibles (2-dic-2026: el mod ya habla inglés y español). Todas las claves van en {@code assets/autos_coleccion/lang}.
 * <ul>
 *   <li>{@link #c}: un texto como Component (para mensajes que manda el servidor: cada jugador lo ve en su idioma).</li>
 *   <li>{@link #s}: el texto ya traducido (solo en el cliente: pantallas, letreros, dibujos).</li>
 *   <li>{@link #enc} / {@link #dec}: para textos que viajan como String en un paquete (la tabla de la carrera, los corredores): el
 *   servidor manda marcas {@code ⟦clave¦arg¦arg⟧} y el cliente las traduce al dibujar.</li>
 * </ul>
 */
public final class T {
    public static final String P = AutosMod.MODID + ".";
    private static final char A = '⟦', B = '⟧', SEP = '¦';

    private T() {
    }

    private static String key(String k) {
        return k.startsWith("item.") || k.startsWith("block.") ? k : P + k;
    }

    public static MutableComponent c(String k, Object... args) {
        return Component.translatable(key(k), args);
    }

    public static String s(String k, Object... args) {
        return c(k, args).getString();
    }

    // ---- los datos de la colección (las clases de game/ no usan Minecraft: así se prueban solas)

    /** El nombre del auto (el de su objeto). */
    public static MutableComponent car(com.autoscoleccion.game.CarDef c) {
        return Component.translatable("item.autos_coleccion.auto_" + c.id);
    }

    public static String carS(com.autoscoleccion.game.CarDef c) {
        return car(c).getString();
    }

    public static String carInfo(com.autoscoleccion.game.CarDef c) {
        return s("car." + c.id);
    }

    public static MutableComponent rarity(com.autoscoleccion.game.Rarity r) {
        return c("rarity." + r.name().toLowerCase(java.util.Locale.ROOT));
    }

    public static String rarityS(com.autoscoleccion.game.Rarity r) {
        return rarity(r).getString();
    }

    public static MutableComponent box(int b) {
        return c("box." + b);
    }

    public static String boxS(int b) {
        return s("box." + b);
    }

    public static String track(com.autoscoleccion.game.TrackLayout t, String suffix) {
        int i = 0;
        for (int j = 0; j < com.autoscoleccion.game.TrackLayout.ALL.length; j++) {
            if (com.autoscoleccion.game.TrackLayout.ALL[j] == t) {
                i = j;
            }
        }
        return s("track." + i + suffix);
    }

    /** Una marca para traducir en el cliente (los argumentos van como texto). */
    public static String enc(String k, Object... args) {
        StringBuilder b = new StringBuilder().append(A).append(k);
        for (Object a : args) {
            b.append(SEP).append(a);
        }
        return b.append(B).toString();
    }

    /** Traduce las marcas {@code ⟦clave¦arg⟧} de un texto que llegó del servidor. */
    public static String dec(String in) {
        if (in.indexOf(A) < 0) {
            return in;
        }
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < in.length()) {
            int a = in.indexOf(A, i);
            int b = a < 0 ? -1 : in.indexOf(B, a);
            if (a < 0 || b < 0) {
                out.append(in, i, in.length());
                break;
            }
            out.append(in, i, a);
            String[] parts = in.substring(a + 1, b).split(String.valueOf(SEP), -1);
            Object[] args = new Object[parts.length - 1];
            System.arraycopy(parts, 1, args, 0, args.length);
            out.append(s(parts[0], args));
            i = b + 1;
        }
        return out.toString();
    }
}
