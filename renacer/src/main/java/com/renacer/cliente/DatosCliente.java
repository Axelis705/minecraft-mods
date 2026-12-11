package com.renacer.cliente;

import com.renacer.red.MsgAlmas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** (Cliente) Lo último que mandó el servidor: las almas que vagan y las misiones de este jugador. */
public final class DatosCliente {
    private DatosCliente() {
    }

    private static volatile List<MsgAlmas.Entrada> almas = Collections.emptyList();
    private static volatile Set<UUID> muertos = Collections.emptySet();
    /** ¿El servidor tiene el mod? (ya mandó algo). */
    public static volatile boolean conMod;
    public static volatile String modo = "todos";
    /** Si se puede comprar un alma en el altar y cuánto cuesta (tótems y niveles). */
    public static volatile boolean comprar = true;
    public static volatile int precioTotems = 1, precioNiveles;

    public static void recibir(MsgAlmas m) {
        almas = new ArrayList<>(m.lista);
        Set<UUID> s = new HashSet<>();
        for (MsgAlmas.Entrada e : m.lista) {
            s.add(e.id);
        }
        muertos = s;
        modo = m.modo;
        comprar = m.comprar;
        precioTotems = m.precioTotems;
        precioNiveles = m.precioNiveles;
        conMod = true;
    }

    public static void olvidar() {
        almas = Collections.emptyList();
        muertos = Collections.emptySet();
        conMod = false;
    }

    public static List<MsgAlmas.Entrada> almas() {
        return almas;
    }

    public static boolean esAlma(UUID id) {
        return muertos.contains(id);
    }

    public static MsgAlmas.Entrada de(UUID id) {
        for (MsgAlmas.Entrada e : almas) {
            if (e.id.equals(id)) {
                return e;
            }
        }
        return null;
    }
}
