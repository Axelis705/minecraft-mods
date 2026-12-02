package com.coleccionista.evento;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.PlayerStore;
import com.coleccionista.Coleccionista;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * El indicador de "ir acá" (como en los videojuegos): a cada pieza viva se le dice a dónde tiene que ir ahora (el portón, la sala, un
 * ascensor, la siguiente puerta del circuito, una silla...). El cliente lo dibuja como un rombo en la pantalla con la distancia; si queda
 * atrás o fuera de la vista, una flecha en la orilla. Cada parte del evento dice su objetivo ({@link #calcular}).
 */
public final class Objetivo {
    private static final String MOD = Coleccionista.MODID;
    public static final String KEY = MOD + ":objetivo";

    /** A dónde ir: el punto y el texto (clave de idioma) que se ve junto al rombo. */
    public record Meta(double x, double y, double z, String clave) {
        public static Meta en(BlockPos b, double dy, String clave) {
            return b == null ? null : new Meta(b.getX() + 0.5, b.getY() + dy, b.getZ() + 0.5, clave);
        }

        String firma() {
            return String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f %s", x, y, z, clave);
        }

        CompoundTag tag() {
            CompoundTag t = new CompoundTag();
            t.putDouble("x", x);
            t.putDouble("y", y);
            t.putDouble("z", z);
            t.putString("texto", clave);
            return t;
        }
    }

    /** Más lejos que esto (bloques) no se dibuja: ya no es "camina hacia allá". */
    public static double LEJOS = 160;
    /** A quiénes el organizador les quitó el indicador (para probar). */
    public static final java.util.Set<UUID> SIN = new java.util.HashSet<>();

    /** Lo último que se le mandó a cada jugador (para no mandar lo mismo cada medio segundo). */
    private static final Map<UUID, String> ENVIADO = new HashMap<>();

    private Objetivo() {
    }

    public static void init() {
        AxelisCore.onServerTick(Objetivo::tick);
        AxelisCore.onLogin(p -> ENVIADO.remove(p.getUUID()));
    }

    private static void tick(MinecraftServer s) {
        if (s.getTickCount() % 10 != 3) {
            return;
        }
        Evento ev = Evento.get(s);
        for (ServerPlayer sp : s.getPlayerList().getPlayers()) {
            Pieza p = ev.pieza(sp);
            Meta m = p == null || !p.vivo() || ev.fase() == Evento.Fase.PAUSA || SIN.contains(sp.getUUID()) ? null : calcular(s, ev, p, sp);
            // (29-nov-2026: en una prueba quedó un indicador a 600 m: lo que está tan lejos no es a donde hay que caminar; no se dibuja)
            if (m != null && sp.distanceToSqr(m.x(), m.y(), m.z()) > LEJOS * LEJOS) {
                m = null;
            }
            String firma = m == null ? "" : m.firma();
            if (!firma.equals(ENVIADO.get(sp.getUUID()))) {
                ENVIADO.put(sp.getUUID(), firma);
                PlayerStore.Sync.toPlayer(sp, KEY, m == null ? new CompoundTag() : m.tag());
            }
        }
    }

    /** A dónde tiene que ir esa pieza ahora (null: a ningún lado, o no se le dice). */
    private static Meta calcular(MinecraftServer s, Evento ev, Pieza p, ServerPlayer sp) {
        if (!Complejo.construido(s)) {
            return null;
        }
        // el patio: ya fuera de la celda, al portón (y por él a la sala grande)
        if (Despertar.saliendo() || Celdas.portonAbierto(s) && Capitulo1.fase() == Capitulo1.Fase.SALA) {
            if (Celdas.enCelda(s, sp.blockPosition()) || Capitulo1.enSala(s, sp)) {
                return null;
            }
            return Meta.en(Complejo.pos(s, "porton.2"), 1.5, MOD + ".obj.porton");
        }
        if (Desenlace.activo()) {
            return Desenlace.objetivo(s, sp);
        }
        // subiéndose a un vehículo (el autobús de la casa): a su puerta; ya adentro del tren o del elevador de un pasillo, nada
        if (Transbordo.activo() && Transbordo.enVehiculo(s, sp)) {
            return null;
        }
        if (Transbordo.activo()) {
            Meta t = Transbordo.objetivo(s, sp);
            if (t != null) {
                return t;
            }
        }
        Meta h = com.coleccionista.hotel.JuegoHotel.objetivo(s, sp);
        if (h != null) {
            return h;
        }
        // (2-dic) al formar equipos ya no se marca un ascensor: sirven todos y cada equipo elige el suyo (Capitulo1.objetivo se deja sin usar)
        if (com.coleccionista.prueba.Veintiuno.abierta()) {
            return com.coleccionista.prueba.Veintiuno.objetivo(s, sp);
        }
        if (com.coleccionista.prueba.Piano.abierta()) {
            return com.coleccionista.prueba.Piano.objetivo(s, sp);
        }
        if (com.coleccionista.prueba.Te.abierta()) {
            return com.coleccionista.prueba.Te.objetivo(s, sp);
        }
        if (com.coleccionista.prueba.Sorpresa.abierta()) {
            return com.coleccionista.prueba.Sorpresa.objetivo(s, sp);
        }
        if (com.coleccionista.prueba.Caja.abierta()) {
            return com.coleccionista.prueba.Caja.objetivo(s, sp);
        }
        if (com.coleccionista.prueba.Mascota.abierta()) {
            return com.coleccionista.prueba.Mascota.objetivo(s, sp);
        }
        return com.coleccionista.prueba.Sentidos.objetivo(s, sp);
    }
}
