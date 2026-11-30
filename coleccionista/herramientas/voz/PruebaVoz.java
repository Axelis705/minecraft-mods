package com.coleccionista.voz;

import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.audiochannel.StaticAudioChannel;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.PacketEvent;
import de.maxhenkel.voicechat.api.packets.MicrophonePacket;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Prueba de la voz SIN Minecraft (30-nov-2026, Axelis: "no sé cómo testearla"): le da al complemento de Simple Voice Chat paquetes de
 * micrófono falsos y revisa a quién le llegan. Cinta = nadie la oye; venda = se oye normal con su equipo; otro equipo = no se oye;
 * fantasma = solo lo oyen los fantasmas (y el organizador), por su canal.
 */
public final class PruebaVoz {
    private static int fallas;
    /** Lo que mandó cada canal directo: a quién. */
    private static final List<UUID> llegaron = new ArrayList<>();

    @SuppressWarnings("unchecked")
    private static <T> T falso(Class<T> c, Map<String, java.util.function.Function<Object[], Object>> f) {
        return (T) Proxy.newProxyInstance(PruebaVoz.class.getClassLoader(), new Class<?>[] {c}, (p, m, a) -> {
            java.util.function.Function<Object[], Object> h = f.get(m.getName());
            if (h != null) {
                return h.apply(a);
            }
            Class<?> r = m.getReturnType();
            if (r == boolean.class) {
                return false;
            }
            if (r == int.class || r == long.class || r == double.class || r == float.class || r == short.class || r == byte.class) {
                return r == double.class ? 0D : r == float.class ? 0F : r == long.class ? 0L : 0;
            }
            if (m.getName().equals("hashCode")) {
                return System.identityHashCode(p);
            }
            if (m.getName().equals("equals")) {
                return p == a[0];
            }
            return null;
        });
    }

    private static VoicechatConnection conexion(UUID id) {
        de.maxhenkel.voicechat.api.ServerPlayer jugador = falso(de.maxhenkel.voicechat.api.ServerPlayer.class, Map.of("getUuid", a -> id));
        return falso(VoicechatConnection.class, Map.of("getPlayer", a -> jugador, "isConnected", a -> true));
    }

    /** ¿Se canceló (nadie lo oye por cercanía) el paquete de micrófono de {@code quien}? */
    private static boolean callado(VozPlugin pl, UUID quien) throws Exception {
        boolean[] cancelado = {false};
        MicrophonePacket paquete = falso(MicrophonePacket.class, Map.of("getOpusEncodedData", a -> new byte[] {1, 2, 3}));
        MicrophonePacketEvent e = falso(MicrophonePacketEvent.class, Map.of("getSenderConnection", a -> conexion(quien), "getPacket", a -> paquete,
                "cancel", a -> {
                    cancelado[0] = true;
                    return true;
                }, "isCancelled", a -> cancelado[0]));
        Method m = VozPlugin.class.getDeclaredMethod("alHablar", MicrophonePacketEvent.class);
        m.setAccessible(true);
        m.invoke(pl, e);
        return cancelado[0];
    }

    /** ¿Le llega a {@code oye} la voz de {@code habla} por cercanía? (el filtro de Simple Voice Chat) */
    private static boolean llega(VozPlugin pl, UUID habla, UUID oye) throws Exception {
        boolean[] cancelado = {false};
        PacketEvent<?> e = falso(PacketEvent.class, Map.of("getSenderConnection", a -> conexion(habla), "getReceiverConnection", a -> conexion(oye),
                "cancel", a -> {
                    cancelado[0] = true;
                    return true;
                }));
        Method m = VozPlugin.class.getDeclaredMethod("filtrar", PacketEvent.class);
        m.setAccessible(true);
        m.invoke(pl, e);
        return !cancelado[0];
    }

    private static void ver(boolean bien, String que) {
        System.out.println((bien ? "  bien: " : "  MAL:  ") + que);
        if (!bien) {
            fallas++;
        }
    }

    public static void main(String[] args) throws Exception {
        UUID venda = UUID.randomUUID(), cinta = UUID.randomUUID(), esposas = UUID.randomUUID(), otro = UUID.randomUUID();
        UUID fantasma = UUID.randomUUID(), org = UUID.randomUUID();
        Map<UUID, String> nombre = Map.of(venda, "venda", cinta, "cinta", esposas, "esposas", otro, "otro equipo", fantasma, "fantasma", org, "organizador");
        VozPuente.vivos = Set.of(venda, cinta, esposas, otro);
        VozPuente.fantasmas = Set.of(fantasma);
        VozPuente.organizadores = Set.of(org);
        VozPuente.separados = Map.of(venda, 1, cinta, 1, esposas, 1, otro, 2);
        VozPuente.mudos = Set.of(cinta);
        // el servidor de voz falso: conexiones para todos y canales directos que anotan a quién mandan
        Map<UUID, VoicechatConnection> con = new HashMap<>();
        for (UUID id : nombre.keySet()) {
            con.put(id, conexion(id));
        }
        VoicechatServerApi api = falso(VoicechatServerApi.class, Map.of("getConnectionOf", a -> con.get((UUID) a[0]),
                "createStaticAudioChannel", a -> {
                    UUID a2 = ((VoicechatConnection) a[2]).getPlayer().getUuid();
                    return falso(StaticAudioChannel.class, Map.of("send", b -> {
                        llegaron.add(a2);
                        return null;
                    }));
                }));
        java.lang.reflect.Field f = VozPlugin.class.getDeclaredField("server");
        f.setAccessible(true);
        f.set(null, api);
        VozPlugin pl = new VozPlugin();

        System.out.println("PRUEBA DE LA VOZ (sin Minecraft)");
        ver(callado(pl, cinta), "la cinta: su micrófono se calla (nadie la oye)");
        ver(!callado(pl, venda), "la venda: su voz sale normal (la venda solo tapa los ojos)");
        ver(!callado(pl, esposas), "las esposas: su voz sale normal");
        ver(llega(pl, venda, esposas), "la venda se oye con su equipo");
        ver(!llega(pl, venda, otro), "la venda NO se oye en el otro equipo");
        ver(!llega(pl, otro, esposas), "el otro equipo NO se oye aquí");
        ver(llega(pl, venda, org), "el organizador oye a todos");
        ver(llega(pl, venda, fantasma), "los fantasmas oyen a los vivos");
        llegaron.clear();
        ver(callado(pl, fantasma), "el fantasma no se oye por cercanía");
        ver(llegaron.contains(org) && !llegaron.contains(venda) && !llegaron.contains(otro) && !llegaron.contains(cinta),
                "al fantasma solo lo oye el organizador por el canal (los vivos no): " + llegaron.stream().map(nombre::get).toList());
        // la prueba de voz (eco): la venda se oye a sí misma; la cinta, aunque tenga eco, no (así sabe que va callada)
        VozPuente.eco = Set.of(venda, cinta);
        llegaron.clear();
        callado(pl, venda);
        ver(llegaron.contains(venda), "con eco, la venda se oye a sí misma");
        llegaron.clear();
        callado(pl, cinta);
        ver(!llegaron.contains(cinta), "con eco, la cinta no se oye (va callada)");
        VozPuente.eco = Set.of();
        System.out.println(fallas == 0 ? "PRUEBA_VOZ OK" : "PRUEBA_VOZ FALLA " + fallas);
        System.exit(fallas == 0 ? 0 : 1);
    }
}
