package com.coleccionista.prueba;

import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.List;

/** Todas las pruebas juntas: arrancan, se enteran cuando se acaba el reloj y se borran al reiniciar el evento. */
public final class Pruebas {
    private Pruebas() {
    }

    public static void init() {
        Encadenados.init();
        Compartir.init();
        LasPuertas.init();
        LasCopas.init();
        Sacrificio.init();
        Traidor.init();
        ACiegas.init();
        TresSentidos.init();
        Sentidos.init();
        Mascota.init();
        Caja.init();
        Sorpresa.init();
        Te.init();
        Piano.init();
        Veintiuno.init();
        RolesPrueba.init();
    }

    /** Cuántos segundos para mirar el lugar al llegar a una sala, antes de que hable el Coleccionista (0: empieza de una vez). */
    public static int explorar = 30;

    /**
     * La espera para mirar el lugar (30-nov-2026, Axelis: "déjales unos 30 segundos, que caminen y traten de adivinar qué juego es"): cuando
     * ya llegaron todos al salón, se avisa y se cuentan los segundos; después empieza. Cada sala tiene la suya.
     */
    public static final class Explorar {
        private long listos = -1, ultimo = -100;
        private int dicho = -1;

        /**
         * ¿Ya puede empezar? {@code todos}: ya llegaron todos; {@code agotado}: se acabó la espera máxima (los que no llegaron, ni modo);
         * {@code t}: el reloj de la sala (ticks).
         */
        public boolean listo(MinecraftServer s, boolean todos, boolean agotado, long t) {
            if (t - ultimo > 40) {
                // (otra llegada: de cero)
                listos = -1;
                dicho = -1;
            }
            ultimo = t;
            if (explorar <= 0) {
                return todos || agotado;
            }
            if (listos < 0 && (todos || agotado)) {
                listos = t;
                com.coleccionista.evento.Anuncio.titulo(s, net.minecraft.network.chat.Component.empty(),
                        net.minecraft.network.chat.Component.translatable("coleccionista.explorar.mira", explorar));
            }
            if (listos < 0) {
                return false;
            }
            int falta = (int) Math.ceil((explorar * 20L - (t - listos)) / 20.0);
            if (falta != dicho && falta > 0 && (falta <= 3 || falta == 10)) {
                dicho = falta;
                com.coleccionista.evento.Anuncio.titulo(s, net.minecraft.network.chat.Component.literal(String.valueOf(falta)),
                        net.minecraft.network.chat.Component.translatable("coleccionista.explorar.empieza"));
                com.coleccionista.evento.Anuncio.sonido(s, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT.get(), 0.8F, falta <= 3 ? 1.4F : 1F);
            }
            if (t - listos >= explorar * 20L) {
                listos = -1;
                dicho = -1;
                ultimo = -100;
                return true;
            }
            return false;
        }
    }

    /** El reloj del evento llegó a cero: le toca a la prueba que esté en marcha. Devuelve si alguna lo atendió. */
    public static boolean alAcabarReloj(MinecraftServer s) {
        return Encadenados.alAcabarReloj(s) || Compartir.alAcabarReloj(s) || LasPuertas.alAcabarReloj(s) || LasCopas.alAcabarReloj(s) || Sacrificio.alAcabarReloj(s)
                || Traidor.alAcabarReloj(s) || ACiegas.alAcabarReloj(s) || TresSentidos.alAcabarReloj(s)
                || Sentidos.alAcabarReloj(s) || Mascota.alAcabarReloj(s) || Caja.alAcabarReloj(s)
                || Sorpresa.alAcabarReloj(s) || Te.alAcabarReloj(s) || Piano.alAcabarReloj(s) || Veintiuno.alAcabarReloj(s);
    }

    /**
     * Antes de preparar una prueba: las demás que quedaron abiertas (por ejemplo, una que terminó y no se limpió) se cierran sin eliminar a
     * nadie, para que no se encimen sus avisos, sus voces ni sus rejas con la nueva.
     */
    public static void cerrarOtras(MinecraftServer s, String nueva) {
        cerrar(s, nueva, "encadenados", Encadenados.abierta(), () -> Encadenados.terminar(s));
        cerrar(s, nueva, "compartir", Compartir.abierta(), () -> Compartir.terminar(s));
        cerrar(s, nueva, "puertas", LasPuertas.abierta(), () -> LasPuertas.terminar(s));
        cerrar(s, nueva, "copas", LasCopas.abierta(), () -> LasCopas.terminar(s));
        cerrar(s, nueva, "sacrificio", Sacrificio.abierta(), () -> Sacrificio.terminar(s));
        cerrar(s, nueva, "traidor", Traidor.abierta(), () -> Traidor.terminar(s));
        cerrar(s, nueva, "ciegas", ACiegas.abierta(), () -> ACiegas.terminar(s));
        cerrar(s, nueva, "tres", TresSentidos.abierta(), () -> TresSentidos.terminar(s));
        cerrar(s, nueva, "sentidos", Sentidos.abierta(), () -> Sentidos.terminar(s));
        cerrar(s, nueva, "mascota", Mascota.abierta(), () -> Mascota.reiniciar(s));
        cerrar(s, nueva, "caja", Caja.abierta(), () -> Caja.reiniciar(s));
        cerrar(s, nueva, "sorpresa", Sorpresa.abierta(), () -> Sorpresa.reiniciar(s));
        cerrar(s, nueva, "te", Te.abierta(), () -> Te.reiniciar(s));
        cerrar(s, nueva, "piano", Piano.abierta(), () -> Piano.reiniciar(s));
        cerrar(s, nueva, "veintiuno", Veintiuno.abierta(), () -> Veintiuno.reiniciar(s));
    }

    private static void cerrar(MinecraftServer s, String nueva, String id, boolean abierta, Runnable terminar) {
        if (abierta && !id.equals(nueva)) {
            terminar.run();
            com.coleccionista.Coleccionista.LOGGER.info("COLECCIONISTA_PRUEBAS cerrada {} (se prepara {})", id, nueva);
        }
    }

    /** Los equipos que formaron las piezas en los cubículos (los usa el siguiente "preparar" en lugar de hacerlos al azar). */
    private static List<List<java.util.UUID>> dados;

    public static void darEquipos(List<List<java.util.UUID>> equipos) {
        dados = equipos;
    }

    /** Los equipos dados (solo piezas vivas, sin equipos vacíos), o null si no hay; se usan una sola vez. */
    public static List<List<com.coleccionista.evento.Pieza>> dados(com.coleccionista.evento.Evento ev) {
        if (dados == null) {
            return null;
        }
        List<List<com.coleccionista.evento.Pieza>> out = new ArrayList<>();
        for (List<java.util.UUID> eq : dados) {
            List<com.coleccionista.evento.Pieza> l = new ArrayList<>();
            for (java.util.UUID id : eq) {
                com.coleccionista.evento.Pieza p = ev.pieza(id);
                if (p != null && p.vivo()) {
                    l.add(p);
                }
            }
            if (!l.isEmpty()) {
                out.add(l);
            }
        }
        dados = null;
        return out.isEmpty() ? null : out;
    }

    public static void reiniciar(MinecraftServer s) {
        Encadenados.reiniciar(s);
        Compartir.reiniciar(s);
        LasPuertas.reiniciar(s);
        LasCopas.reiniciar(s);
        Sacrificio.reiniciar(s);
        Traidor.reiniciar(s);
        ACiegas.reiniciar(s);
        TresSentidos.reiniciar(s);
        Sentidos.reiniciar(s);
        Mascota.reiniciar(s);
        Caja.reiniciar(s);
        Sorpresa.reiniciar(s);
        Te.reiniciar(s);
        Piano.reiniciar(s);
        Veintiuno.reiniciar(s);
    }
}
