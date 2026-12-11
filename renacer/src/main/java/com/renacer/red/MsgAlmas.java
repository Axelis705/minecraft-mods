package com.renacer.red;

import net.minecraft.network.PacketBuffer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Las almas que andan vagando y, para quien lo recibe, cuáles misiones son suyas y a dónde ir. Se manda cada segundo. */
public class MsgAlmas {
    public static class Entrada {
        public UUID id;
        public String nombre;
        public int estado;
        /** A dónde ir: el cuerpo, la reliquia o el altar. */
        public String dim;
        public double x, y, z;
        /** Quién trae la reliquia ("" = nadie: está en el cuerpo o en el suelo). */
        public String portador;
        /** ¿Es misión de quien lo recibe? */
        public boolean mia;
        public boolean todos;
        /** A quién se le dio la misión (para mostrárselo al muerto). */
        public String asignados;
    }

    public final List<Entrada> lista;
    /** El modo de las misiones del servidor. */
    public final String modo;
    /** Si se puede comprar un alma en el altar y cuánto cuesta. */
    public boolean comprar = true;
    public int precioTotems = 1, precioNiveles;

    public MsgAlmas(List<Entrada> lista, String modo) {
        this.lista = lista;
        this.modo = modo;
    }

    public MsgAlmas precio(boolean comprar, int totems, int niveles) {
        this.comprar = comprar;
        this.precioTotems = totems;
        this.precioNiveles = niveles;
        return this;
    }

    public static void escribir(MsgAlmas m, PacketBuffer b) {
        b.writeUtf(m.modo, 32);
        b.writeBoolean(m.comprar);
        b.writeVarInt(m.precioTotems);
        b.writeVarInt(m.precioNiveles);
        b.writeVarInt(m.lista.size());
        for (Entrada e : m.lista) {
            b.writeUUID(e.id);
            b.writeUtf(e.nombre, 64);
            b.writeVarInt(e.estado);
            b.writeUtf(e.dim, 128);
            b.writeDouble(e.x);
            b.writeDouble(e.y);
            b.writeDouble(e.z);
            b.writeUtf(e.portador, 64);
            b.writeBoolean(e.mia);
            b.writeBoolean(e.todos);
            b.writeUtf(e.asignados, 512);
        }
    }

    public static MsgAlmas leer(PacketBuffer b) {
        String modo = b.readUtf(32);
        boolean comprar = b.readBoolean();
        int totems = b.readVarInt(), niveles = b.readVarInt();
        int n = b.readVarInt();
        List<Entrada> l = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Entrada e = new Entrada();
            e.id = b.readUUID();
            e.nombre = b.readUtf(64);
            e.estado = b.readVarInt();
            e.dim = b.readUtf(128);
            e.x = b.readDouble();
            e.y = b.readDouble();
            e.z = b.readDouble();
            e.portador = b.readUtf(64);
            e.mia = b.readBoolean();
            e.todos = b.readBoolean();
            e.asignados = b.readUtf(512);
            l.add(e);
        }
        return new MsgAlmas(l, modo).precio(comprar, totems, niveles);
    }

    public static void manejar(MsgAlmas m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.renacer.cliente.DatosCliente.recibir(m)));
        ctx.get().setPacketHandled(true);
    }
}
