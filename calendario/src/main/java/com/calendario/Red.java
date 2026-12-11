package com.calendario;

import com.calendario.Fechas.Cumple;
import com.calendario.Fechas.Evento;
import com.calendario.plat.Net;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/** Los mensajes entre el servidor y el cliente: los datos del calendario y el cumpleaños que elige cada jugador. */
public final class Red {
    public static final Net NET = new Net(Calendario.MODID, "main", 1);

    private Red() {
    }

    /**
     * Servidor → cliente: los cumpleaños y eventos del servidor. abrir = abre el calendario; pedir = pregunta "¿cuándo es tu cumpleaños?".
     * miDia/miMes = el cumpleaños de quien lo recibe (0 si no lo ha puesto).
     */
    public record Datos(boolean abrir, boolean pedir, int miDia, int miMes, List<Cumple> cumples, List<Evento> eventos) {
        void escribir(FriendlyByteBuf b) {
            b.writeBoolean(abrir);
            b.writeBoolean(pedir);
            b.writeVarInt(miDia);
            b.writeVarInt(miMes);
            b.writeVarInt(cumples.size());
            for (Cumple c : cumples) {
                b.writeUUID(c.id());
                b.writeUtf(c.nombre(), 64);
                b.writeVarInt(c.dia());
                b.writeVarInt(c.mes());
            }
            b.writeVarInt(eventos.size());
            for (Evento e : eventos) {
                b.writeVarInt(e.dia());
                b.writeVarInt(e.mes());
                b.writeUtf(e.texto(), 120);
            }
        }

        static Datos leer(FriendlyByteBuf b) {
            boolean abrir = b.readBoolean(), pedir = b.readBoolean();
            int dia = b.readVarInt(), mes = b.readVarInt();
            int n = Math.min(b.readVarInt(), 4096);
            List<Cumple> cs = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                cs.add(new Cumple(b.readUUID(), b.readUtf(64), b.readVarInt(), b.readVarInt()));
            }
            int m = Math.min(b.readVarInt(), 512);
            List<Evento> es = new ArrayList<>();
            for (int i = 0; i < m; i++) {
                es.add(new Evento(b.readVarInt(), b.readVarInt(), b.readUtf(120)));
            }
            return new Datos(abrir, pedir, dia, mes, cs, es);
        }
    }

    /** Cliente → servidor: "mi cumpleaños es tal día" (dia = 0: prefiero no decirlo). */
    public record MiCumple(int dia, int mes) {
        void escribir(FriendlyByteBuf b) {
            b.writeVarInt(dia);
            b.writeVarInt(mes);
        }

        static MiCumple leer(FriendlyByteBuf b) {
            return new MiCumple(b.readVarInt(), b.readVarInt());
        }
    }

    static void registrar() {
        NET.register(Datos.class, Datos::escribir, Datos::leer, (m, quien) -> {
            if (quien == null) {
                com.calendario.client.Cliente.recibir(m);
            }
        });
        NET.register(MiCumple.class, MiCumple::escribir, MiCumple::leer, (m, quien) -> {
            if (quien != null) {
                Cumples.elegir(quien, m.dia(), m.mes());
            }
        });
        NET.done();
    }
}
