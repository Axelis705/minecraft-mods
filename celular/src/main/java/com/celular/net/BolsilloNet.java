package com.celular.net;

import com.celular.Bolsillo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/** El celular del bolsillo (el lugar del inventario que es solo para el celular): qué celular hay, y los clics en ese lugar. */
public final class BolsilloNet {
    private BolsilloNet() {
    }

    /** Un celular por la red: su tipo, su funda con colores y su nombre si se lo pusieron en un yunque. */
    private static void escribir(FriendlyByteBuf b, String s) {
        b.writeUtf(s, 400);
    }

    /** Clic en el lugar del celular. En creativo el objeto que lleva el cursor solo lo sabe el cliente, así que lo manda. */
    public static final class Pide {
        public final boolean creativo;
        public final String celular;

        public Pide(boolean creativo, ItemStack s) {
            this(creativo, Bolsillo.texto(s));
        }

        private Pide(boolean creativo, String celular) {
            this.creativo = creativo;
            this.celular = celular;
        }

        public void write(FriendlyByteBuf b) {
            b.writeBoolean(creativo);
            escribir(b, celular);
        }

        public static Pide read(FriendlyByteBuf b) {
            return new Pide(b.readBoolean(), b.readUtf(400));
        }
    }

    /** Del servidor a su dueño: el celular que trae en el bolsillo ("" = ninguno). */
    public static final class Datos {
        public final String celular;

        public Datos(ItemStack s) {
            this(Bolsillo.texto(s));
        }

        private Datos(String celular) {
            this.celular = celular;
        }

        public void write(FriendlyByteBuf b) {
            escribir(b, celular);
        }

        public static Datos read(FriendlyByteBuf b) {
            return new Datos(b.readUtf(400));
        }
    }
}
