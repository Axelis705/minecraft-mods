package com.renacer.red;

import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Un aviso en medio de la pantalla (título y subtítulo): en lugar del título de Minecraft, que es enorme, se dibuja más chico y con su marco
 * ({@code cliente/Avisos}).
 */
public class MsgAviso {
    public final ITextComponent arriba, abajo;

    public MsgAviso(ITextComponent arriba, ITextComponent abajo) {
        this.arriba = arriba;
        this.abajo = abajo;
    }

    public static void escribir(MsgAviso m, PacketBuffer b) {
        b.writeComponent(m.arriba);
        b.writeComponent(m.abajo);
    }

    public static MsgAviso leer(PacketBuffer b) {
        return new MsgAviso(b.readComponent(), b.readComponent());
    }

    public static void manejar(MsgAviso m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.renacer.cliente.Avisos.mostrar(m.arriba, m.abajo)));
        ctx.get().setPacketHandled(true);
    }
}
