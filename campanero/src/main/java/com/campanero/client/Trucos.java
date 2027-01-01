package com.campanero.client;

import com.campanero.Campanero;
import net.minecraft.util.Mth;

/** (Cliente, solo para grabar videos con {@link Tomas}) Cosas que en el juego decide la pelea y en una toma decide el guion. Aquí, apagadas. */
public final class Trucos {
    /** En qué tick de su muerte está, aunque siga vivo (-1 = lo normal). */
    static float muerte = -1;
    /** Cuánto se ha deshecho (-1 = lo normal). */
    static float deshecho = -1;
    /** Cuántos grados lleva la manecilla de su espalda, y cuántas horas van encendidas (-1 = lo normal). */
    public static float manecilla = -1;
    public static int horas = -1;
    /** Qué tanto lo alumbra su propia luz (1 = lo normal). */
    static float luz = 1;

    private Trucos() {
    }

    static void nada() {
        muerte = deshecho = manecilla = horas = -1;
        luz = 1;
    }

    /** El tick de su muerte (0 = vive). */
    static float muerte(Campanero j, float pt) {
        return muerte >= 0 ? muerte : j.deathTime > 0 ? j.deathTime + pt : 0;
    }

    static float deshecho(float q) {
        return deshecho >= 0 ? deshecho : Mth.clamp((q - 226) / 32F, 0, 1);
    }
}
