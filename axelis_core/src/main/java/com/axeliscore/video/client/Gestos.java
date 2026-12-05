//#if MC < 1.20.5
package com.axeliscore.video.client;

import com.axeliscore.plat.Ids;
import net.minecraft.resources.ResourceLocation;

/**
 * Los gestos del jugador que trae el Core ({@code assets/axelis_core/animations/gestos.animation.json}, hechos sobre la plantilla de
 * jugador de Blockbench; se generan con {@code herramientas/gestos.py} y se revisan con {@code herramientas/ver_gestos.py}). Sirven
 * para el jugador propio y para los {@link Actor}es con {@link Papel#gesto(String)}, o con
 * {@code PosesJugadorCliente.tocar(id, Gestos.ARCHIVO, Gestos.SALUDAR, 1F)}.
 */
public final class Gestos {
    public static final ResourceLocation ARCHIVO = Ids.core("animations/gestos.animation.json");

    /** Saluda con la mano derecha en alto (1.9 s). */
    public static final String SALUDAR = "saludar";
    /** Saluda con los dos brazos arriba, para llamar la atención (2 s). */
    public static final String SALUDAR_DOS = "saludar_dos";
    /** Aplaude (1.6 s). */
    public static final String APLAUDIR = "aplaudir";
    /** Festeja con los brazos arriba (1.6 s; se ve mejor junto con saltos). */
    public static final String FESTEJAR = "festejar";
    /** Señala hacia adelante (1.6 s). */
    public static final String SENALAR = "senalar";
    /** Señala hacia arriba, al cielo (2 s). */
    public static final String SENALAR_ARRIBA = "senalar_arriba";
    /** Se encoge de hombros con las manos vacías (1.6 s). */
    public static final String ENCOGERSE = "encogerse";
    /** Dice que sí con la cabeza (1 s). */
    public static final String ASENTIR = "asentir";
    /** Dice que no con la cabeza (1.2 s). */
    public static final String NEGAR = "negar";
    /** Pensando, con la mano en la barbilla (en bucle). */
    public static final String PENSAR = "pensar";
    /** Aburrido: mira a un lado y al otro, suspira (4 s). */
    public static final String MIRAR_LADOS = "mirar_lados";
    /** Sorprendido: brazos hacia afuera y la cabeza para atrás (1.4 s). */
    public static final String SORPRESA = "sorpresa";
    /** Triste: cabeza abajo y brazos caídos (en bucle). */
    public static final String TRISTE = "triste";
    /** Bailando (en bucle). */
    public static final String BAILAR = "bailar";
    /** Come con la mano en la boca (en bucle; lo usa {@link Papel#comer}). */
    public static final String COMER = "comer";
    /** Estira los brazos arriba para atrapar algo (1 s). */
    public static final String ATRAPAR = "atrapar";
    /** Abraza contra el pecho lo que trae (un regalo) (en bucle). */
    public static final String CARGAR = "cargar";

    /** Todos (para las pruebas). */
    public static final String[] TODOS = {SALUDAR, SALUDAR_DOS, APLAUDIR, FESTEJAR, SENALAR, SENALAR_ARRIBA, ENCOGERSE, ASENTIR, NEGAR,
            PENSAR, MIRAR_LADOS, SORPRESA, TRISTE, BAILAR, COMER, ATRAPAR, CARGAR};

    private Gestos() {
    }
}
//#endif
