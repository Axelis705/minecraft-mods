package com.celular.plat;

import com.celular.Celular;
import io.netty.buffer.Unpooled;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Mensajes entre cliente y servidor (Fabric). Todos viajan por un solo canal: el número del mensaje y sus datos. Minecraft no deja mandar
 * más de 32 KB de una vez hacia el servidor, así que los grandes se parten y se vuelven a juntar al llegar (siempre llegan en orden).
 */
public final class Net {
    public interface Handler<M> {
        void handle(M msg, ServerPlayer sender);
    }

    private record Tipo<M>(int id, BiConsumer<M, FriendlyByteBuf> enc, Function<FriendlyByteBuf, M> dec, Handler<M> handler) {
        void llega(FriendlyByteBuf b, ServerPlayer sender) {
            handler.handle(dec.apply(b), sender);
        }
    }

    /** Un pedazo de mensaje; {@code fin} = es el último. */
    public record Pedazo(boolean fin, byte[] datos) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Pedazo> TYPE = new CustomPacketPayload.Type<>(Ids.mod("main"));
        static final StreamCodec<FriendlyByteBuf, Pedazo> CODEC = StreamCodec.of((b, p) -> {
            b.writeBoolean(p.fin);
            b.writeByteArray(p.datos);
        }, b -> new Pedazo(b.readBoolean(), b.readByteArray(PARTE)));

        @Override
        public CustomPacketPayload.Type<Pedazo> type() {
            return TYPE;
        }
    }

    private static final int PARTE = 30000, MAXIMO = 4 * 1024 * 1024;
    private static final Map<Integer, Tipo<?>> POR_ID = new HashMap<>();
    private static final Map<Class<?>, Tipo<?>> POR_CLASE = new HashMap<>();
    private static final Map<UUID, ByteArrayOutputStream> JUNTANDO = new HashMap<>();

    private Net() {
    }

    public static <M> void register(int id, Class<M> cls, BiConsumer<M, FriendlyByteBuf> enc, Function<FriendlyByteBuf, M> dec, Handler<M> handler) {
        Tipo<M> t = new Tipo<>(id, enc, dec, handler);
        if (POR_ID.put(id, t) != null) {
            throw new IllegalStateException("Mensaje repetido: " + id);
        }
        POR_CLASE.put(cls, t);
    }

    public static void done() {
        PayloadTypeRegistry.playC2S().register(Pedazo.TYPE, Pedazo.CODEC);
        PayloadTypeRegistry.playS2C().register(Pedazo.TYPE, Pedazo.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Pedazo.TYPE, (p, ctx) -> {
            ServerPlayer quien = ctx.player();
            recibir(p, JUNTANDO.computeIfAbsent(quien.getUUID(), k -> new ByteArrayOutputStream()), quien);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> JUNTANDO.remove(h.player.getUUID()));
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
            Cliente.registrar();
        }
    }

    private static void recibir(Pedazo p, ByteArrayOutputStream junta, ServerPlayer sender) {
        if (junta.size() + p.datos.length > MAXIMO) {
            junta.reset();
            return;
        }
        junta.writeBytes(p.datos);
        if (!p.fin) {
            return;
        }
        byte[] todo = junta.toByteArray();
        junta.reset();
        FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.wrappedBuffer(todo));
        try {
            Tipo<?> t = POR_ID.get(b.readVarInt());
            if (t != null) {
                t.llega(b, sender);
            }
        } catch (RuntimeException e) {
            Celular.LOGGER.error("Celular: mensaje que no se pudo leer", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static void partir(Object msg, Consumer<Pedazo> mandar) {
        Tipo<Object> t = (Tipo<Object>) POR_CLASE.get(msg.getClass());
        FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
        b.writeVarInt(t.id);
        t.enc.accept(msg, b);
        List<Pedazo> l = new ArrayList<>();
        do {
            byte[] d = new byte[Math.min(PARTE, b.readableBytes())];
            b.readBytes(d);
            l.add(new Pedazo(!b.isReadable(), d));
        } while (b.isReadable());
        l.forEach(mandar);
    }

    public static void toServer(Object msg) {
        Cliente.mandar(msg);
    }

    public static void toPlayer(ServerPlayer p, Object msg) {
        if (p.connection != null) {
            partir(msg, x -> ServerPlayNetworking.send(p, x));
        }
    }

    /** Corre algo solo si este es el cliente del juego (las clases del cliente no se cargan en un servidor). */
    public static void onClient(Runnable r) {
        if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) {
            r.run();
        }
    }

    private static final class Cliente {
        private static final ByteArrayOutputStream JUNTA = new ByteArrayOutputStream();

        static void registrar() {
            ClientPlayNetworking.registerGlobalReceiver(Pedazo.TYPE, (p, ctx) -> recibir(p, JUNTA, null));
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> JUNTA.reset());
        }

        static void mandar(Object msg) {
            if (Minecraft.getInstance().getConnection() != null) {
                partir(msg, ClientPlayNetworking::send);
            }
        }
    }
}
