package com.endupdate.objeto;

import com.axeliscore.combat.Combate;
import com.axeliscore.plat.Net;
import com.endupdate.EndUpdate;
import com.endupdate.dragon.Efecto;
import com.endupdate.dragon.Variante;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * El aletazo de las {@link AlasItem}: tres guardados; se recuperan solos, despacio en el aire y rápido con los pies en el suelo. El
 * servidor lleva la cuenta; el empujón lo da el cliente de quien vuela (él manda en su propio movimiento) cuando el servidor le dice que sí.
 */
public final class Aletazo {
    public static final Net NET = new Net(EndUpdate.MODID, "main", 1);
    public static final int MAX = 3;
    private static final float AIRE = 1 / 70F, SUELO = 1 / 14F;
    private static final Map<UUID, Aletazo> DE = new HashMap<>();

    private float quedan = MAX;
    private int ultimo = -100, avisado = -1;

    private Aletazo() {
    }

    /** El jugador apretó saltar en pleno vuelo. */
    public record Pide() {
    }

    /** {@code quien} dio un aletazo ({@code da}) o le cambiaron los que le quedan. */
    public record Va(int quien, float quedan, boolean da) {
    }

    /** Dentro de enqueueWork del arranque común. */
    public static void red() {
        NET.register(Pide.class, (m, b) -> {
        }, b -> new Pide(), (m, p) -> pedir(p));
        NET.register(Va.class, (m, b) -> escribir(m, b), b -> new Va(b.readVarInt(), b.readFloat(), b.readBoolean()), (m, p) -> Net.onClient(() -> Cliente.va(m)));
        NET.done();
    }

    private static void escribir(Va m, FriendlyByteBuf b) {
        b.writeVarInt(m.quien);
        b.writeFloat(m.quedan);
        b.writeBoolean(m.da);
    }

    /** Aparte, para que un servidor no cargue clases del cliente. */
    private static final class Cliente {
        static void va(Va m) {
            com.endupdate.client.AlasCliente.va(m);
        }
    }

    private static void pedir(ServerPlayer p) {
        AlasItem a = p == null ? null : AlasItem.puestas(p);
        if (a == null || !p.isFallFlying() || !(p.level() instanceof ServerLevel l)) {
            return;
        }
        Aletazo d = DE.computeIfAbsent(p.getUUID(), k -> new Aletazo());
        if (d.quedan < 1 || p.tickCount - d.ultimo < 9 && p.tickCount >= d.ultimo) {
            return;
        }
        d.quedan -= 1;
        d.ultimo = p.tickCount;
        d.avisado = (int) (d.quedan * 20);
        NET.toNear(p, 128, new Va(p.getId(), d.quedan, true));
        Combate.sonido(l, p.position(), "end_update:dragon.aleteo", 0.9F, 1.45F);
        estela(l, p, a.variante);
        EndUpdate.logro(p, "aletazo");
    }

    /** Lo que deja cada variante al aletear: quema, congela o le cae un rayo a lo que esté cerca detrás. */
    private static void estela(ServerLevel l, ServerPlayer p, Variante v) {
        if (v == Variante.NORMAL) {
            return;
        }
        Vec3 q = Combate.alSuelo(l, p.position());
        if (l.getBlockState(net.minecraft.core.BlockPos.containing(q.x, q.y - 0.5, q.z)).isAir()) {
            return;                             // va muy alto: no llega al suelo
        }
        Efecto.deJugador(p, v, Efecto.COLUMNA, q, 6, v == Variante.TORMENTA ? 14 : 3, 1.8F, 7, new java.util.HashSet<>());
    }

    /** Cada tick del servidor. */
    public static void tick(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (AlasItem.puestas(p) == null) {
                continue;
            }
            Aletazo d = DE.get(p.getUUID());
            if (d == null) {
                DE.put(p.getUUID(), d = new Aletazo());
                EndUpdate.logro(p, "alas");
            }
            if (p.tickCount < d.ultimo) {
                d.ultimo = -100;                // volvió a aparecer
            }
            d.quedan = Math.min(MAX, d.quedan + (p.onGround() ? SUELO : AIRE));
            int n = (int) (d.quedan * 20);
            if (n != d.avisado && (p.tickCount % 5 == 0 || d.quedan >= MAX)) {
                d.avisado = n;
                NET.toPlayer(p, new Va(p.getId(), d.quedan, false));
            }
        }
        if (s.getTickCount() % 6000 == 0) {
            DE.keySet().removeIf(id -> s.getPlayerList().getPlayer(id) == null);
        }
    }
}
