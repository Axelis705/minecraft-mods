package com.axeliscore.arma;

import com.axeliscore.AxelisCore;
import com.axeliscore.combat.Combate;
import com.axeliscore.combat.Proyectil;
import com.axeliscore.combat.ProyectilTipo;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Net;
import com.axeliscore.plat.Plat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Armas de fuego, arcos y lanzadores (API 16, Core 1.11). El servidor manda: cuántas balas quedan, cuándo se puede disparar, qué le pega
 * a quién. El cliente dispara al instante (fogonazo, sonido, retroceso, la raya de su bala) y le avisa al servidor, que comprueba todo y
 * les manda el disparo a los demás.
 * <ul>
 *     <li>{@link #registrar(ArmaDef)}: un arma nueva; el objeto es un {@link ArmaItem} con esa definición.</li>
 *     <li>{@link #mejora(Mejora)}: cambiar los números de un arma según el jugador (mejoras compradas, ventajas).</li>
 *     <li>{@link #alDanar(Golpe)}: enterarse de cada golpe (para dar puntos, contar críticos...).</li>
 * </ul>
 * Teclas: clic izquierdo dispara (mantener para las automáticas), clic derecho apunta y R recarga.
 */
public final class Armas {
    /** Canal propio de las armas (no toca el canal principal del Core). */
    public static final Net NET = new Net(AxelisCore.MODID, "armas", 1);
    private static final Map<ResourceLocation, ArmaDef> DEFS = new LinkedHashMap<>();
    private static final List<Mejora> MEJORAS = new CopyOnWriteArrayList<>();
    private static final List<Golpe> GOLPES = new CopyOnWriteArrayList<>();
    private static final Map<UUID, Map<ResourceLocation, Estado>> ESTADOS = new HashMap<>();
    /** Números que se pueden cambiar con una {@link Mejora}. */
    public static final String DANO = "dano", CADENCIA = "cadencia", CARGADOR = "cargador", RECARGA = "recarga", DISPERSION = "dispersion",
            PERDIGONES = "perdigones", ALCANCE = "alcance", CRITICO = "critico", ATRAVIESA = "atraviesa", EMPUJE = "empuje";

    private Armas() {
    }

    /** Cambia un número de un arma según quién la usa. Devuelve el valor nuevo (o el mismo). */
    @FunctionalInterface
    public interface Mejora {
        float aplicar(ServerPlayer p, ArmaDef arma, String que, float valor);
    }

    /** Un golpe de un arma: quién, a quién, cuánto (ya con críticos) y si fue en la cabeza. */
    @FunctionalInterface
    public interface Golpe {
        void golpe(ServerPlayer p, ArmaDef arma, LivingEntity a, float dano, boolean cabeza);
    }

    /** Lo que se sabe de un arma de un jugador: balas en el cargador y la recarga. */
    public static final class Estado {
        public int balas = -1;
        public long recargaHasta = -1, ultimo = -100;
        public int recargaDur;
    }

    public static ArmaDef registrar(ArmaDef d) {
        DEFS.put(d.id, d);
        return d;
    }

    public static ArmaDef def(ResourceLocation id) {
        return DEFS.get(id);
    }

    public static java.util.Collection<ArmaDef> todas() {
        return DEFS.values();
    }

    public static void mejora(Mejora m) {
        MEJORAS.add(m);
    }

    public static void alDanar(Golpe g) {
        GOLPES.add(g);
    }

    /** El valor de un número del arma para ese jugador (con las mejoras). */
    public static float stat(ServerPlayer p, ArmaDef d, String que, float base) {
        float v = base;
        for (Mejora m : MEJORAS) {
            try {
                v = m.aplicar(p, d, que, v);
            } catch (RuntimeException e) {
                AxelisCore.LOGGER.error("Axelis Core: falló una mejora de arma", e);
            }
        }
        return v;
    }

    public static int cargador(ServerPlayer p, ArmaDef d) {
        return Math.max(1, Math.round(stat(p, d, CARGADOR, d.cargador)));
    }

    public static Estado estado(ServerPlayer p, ArmaDef d) {
        Estado e = ESTADOS.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).computeIfAbsent(d.id, k -> new Estado());
        if (e.balas < 0) {
            e.balas = cargador(p, d);
        }
        return e;
    }

    // ------------------------------------------------------------------ arranque

    /** (Core) Al construir el Core. */
    public static void init() {
        AxelisCore.onServerTick(Armas::tick);
        AxelisCore.onLogin(p -> ESTADOS.remove(p.getUUID()));
    }

    /** (Core) Al arrancar (dentro de enqueueWork): los mensajes. */
    public static void red() {
        NET.register(Disparo.class, Disparo::write, Disparo::read, (m, p) -> {
            if (p != null) {
                disparar(p, m);
            }
        });
        NET.register(Recargar.class, Recargar::write, Recargar::read, (m, p) -> {
            if (p != null && p.getMainHandItem().getItem() instanceof ArmaItem ai) {
                empezarRecarga(p, ai.def(), true);
            }
        });
        NET.register(EstadoMsg.class, EstadoMsg::write, EstadoMsg::read, (m, p) -> Net.onClient(() -> Cliente.estado(m)));
        NET.register(Efecto.class, Efecto::write, Efecto::read, (m, p) -> Net.onClient(() -> Cliente.efecto(m)));
        NET.done();
    }

    // ------------------------------------------------------------------ mensajes

    /** Cliente → servidor: disparé (número de disparo, a dónde miraba y si apuntaba). */
    public record Disparo(int seq, float yaw, float pitch, boolean apuntando) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(seq);
            b.writeFloat(yaw);
            b.writeFloat(pitch);
            b.writeBoolean(apuntando);
        }

        static Disparo read(FriendlyByteBuf b) {
            return new Disparo(b.readVarInt(), b.readFloat(), b.readFloat(), b.readBoolean());
        }
    }

    /** Cliente → servidor: quiero recargar. */
    public record Recargar(int nada) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(nada);
        }

        static Recargar read(FriendlyByteBuf b) {
            return new Recargar(b.readVarInt());
        }
    }

    /** Servidor → cliente: cómo va su arma (balas, cargador, recarga en ticks que faltan y lo que dura). */
    public record EstadoMsg(String arma, int balas, int cargador, int recargaFalta, int recargaDur, int cadencia, int perdigones) {
        void write(FriendlyByteBuf b) {
            b.writeUtf(arma);
            b.writeVarInt(balas);
            b.writeVarInt(cargador);
            b.writeVarInt(recargaFalta);
            b.writeVarInt(recargaDur);
            b.writeVarInt(cadencia);
            b.writeVarInt(perdigones);
        }

        static EstadoMsg read(FriendlyByteBuf b) {
            return new EstadoMsg(b.readUtf(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt());
        }
    }

    /** Servidor → los demás: alguien disparó (desde dónde, y a dónde llegó cada bala: 0 aire, 1 bloque, 2 criatura, 3 cabeza). */
    public record Efecto(int quien, String arma, double x, double y, double z, double[] fin, byte[] tipo) {
        void write(FriendlyByteBuf b) {
            b.writeVarInt(quien);
            b.writeUtf(arma);
            b.writeDouble(x);
            b.writeDouble(y);
            b.writeDouble(z);
            b.writeVarInt(tipo.length);
            for (int i = 0; i < tipo.length; i++) {
                b.writeFloat((float) (fin[i * 3] - x));
                b.writeFloat((float) (fin[i * 3 + 1] - y));
                b.writeFloat((float) (fin[i * 3 + 2] - z));
                b.writeByte(tipo[i]);
            }
        }

        static Efecto read(FriendlyByteBuf b) {
            int q = b.readVarInt();
            String a = b.readUtf();
            double x = b.readDouble(), y = b.readDouble(), z = b.readDouble();
            int n = Math.min(64, b.readVarInt());
            double[] f = new double[n * 3];
            byte[] t = new byte[n];
            for (int i = 0; i < n; i++) {
                f[i * 3] = x + b.readFloat();
                f[i * 3 + 1] = y + b.readFloat();
                f[i * 3 + 2] = z + b.readFloat();
                t[i] = b.readByte();
            }
            return new Efecto(q, a, x, y, z, f, t);
        }
    }

    /** Puente al cliente (sus clases solo existen allá). */
    static final class Cliente {
        static void estado(EstadoMsg m) {
            com.axeliscore.arma.client.ArmasCliente.recibirEstado(m);
        }

        static void efecto(Efecto m) {
            com.axeliscore.arma.client.ArmasCliente.recibirEfecto(m);
        }
    }

    /** Le manda al jugador cómo va su arma. */
    public static void avisar(ServerPlayer p, ArmaDef d) {
        Estado e = estado(p, d);
        long now = p.level().getGameTime();
        int falta = e.recargaHasta > now ? (int) (e.recargaHasta - now) : 0;
        NET.toPlayer(p, new EstadoMsg(d.id.toString(), e.balas, cargador(p, d), falta, e.recargaDur,
                Math.max(1, Math.round(stat(p, d, CADENCIA, d.cadencia))), Math.max(1, Math.round(stat(p, d, PERDIGONES, d.perdigones)))));
    }

    // ------------------------------------------------------------------ disparar (servidor)

    static void disparar(ServerPlayer p, Disparo m) {
        ItemStack st = p.getMainHandItem();
        if (!(st.getItem() instanceof ArmaItem ai) || p.isSpectator() || !p.isAlive()) {
            return;
        }
        ArmaDef d = ai.def();
        Estado e = estado(p, d);
        Level l = p.level();
        long now = l.getGameTime();
        int cad = Math.max(1, Math.round(stat(p, d, CADENCIA, d.cadencia)));
        // un tick de margen (el cliente y el servidor no van exactamente igual)
        if (now - e.ultimo < cad - 1) {
            return;
        }
        if (e.recargaHasta > now) {
            if (d.tipoRecarga == ArmaDef.Recarga.UNO_A_UNO && e.balas > 0) {
                e.recargaHasta = -1;
            } else {
                return;
            }
        }
        if (e.balas <= 0) {
            Combate.sonido(l, p.getEyePosition(), d.sonidoVacio, 0.7F, 1.2F);
            empezarRecarga(p, d, false);
            return;
        }
        e.balas--;
        e.ultimo = now;
        // a dónde miraba (lo que dice el cliente, sin alejarse mucho de lo que sabe el servidor)
        float yaw = cerca(m.yaw(), p.getYRot(), 30F), pitch = Mth.clamp(cerca(m.pitch(), p.getXRot(), 30F), -90F, 90F);
        Vec3 ojo = p.getEyePosition();
        Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
        Random rnd = new Random(m.seq() * 341873128712L + p.getId() * 132897987541L);
        int perd = Math.max(1, Math.round(stat(p, d, PERDIGONES, d.perdigones)));
        float disp = stat(p, d, DISPERSION, m.apuntando() ? d.dispersionApuntando : d.dispersion);
        float dano = stat(p, d, DANO, d.dano);
        float alcance = stat(p, d, ALCANCE, d.alcance);
        double[] fin = new double[perd * 3];
        byte[] tipo = new byte[perd];
        for (int i = 0; i < perd; i++) {
            Vec3 r = desviar(dir, disp, rnd);
            if (d.proyectil != null) {
                ProyectilTipo t = ProyectilTipo.porId(d.proyectil);
                if (t != null) {
                    Proyectil pr = Proyectil.lanzar(l, t, p, ojo.add(r.scale(0.6)).add(0, -0.1, 0), r.scale(d.rapidezProyectil));
                    pr.con(dano, d.blancos);
                }
                Vec3 f = ojo.add(r.scale(4));
                fin[i * 3] = f.x;
                fin[i * 3 + 1] = f.y;
                fin[i * 3 + 2] = f.z;
                tipo[i] = 0;
                continue;
            }
            Vec3 f = bala(p, d, ojo, r, alcance, dano, tipo, i);
            fin[i * 3] = f.x;
            fin[i * 3 + 1] = f.y;
            fin[i * 3 + 2] = f.z;
        }
        // el sonido para los demás (el que dispara ya lo oyó en su juego)
        if (!d.sonidoDisparo.isEmpty()) {
            l.playSound(p, ojo.x, ojo.y, ojo.z, SoundEvent.createVariableRangeEvent(Ids.parse(d.sonidoDisparo)), SoundSource.PLAYERS,
                    d.proyectil == null ? 2.5F : 1.2F, 0.95F + rnd.nextFloat() * 0.1F);
        }
        // fogonazo: un destello de luz de verdad (de noche se nota)
        if (d.colorFogonazo != 0 && l instanceof ServerLevel sl) {
            com.axeliscore.luz.Luces.punto(sl, ojo.add(dir.scale(1.2)), 12, 2);
        }
        Efecto fx = new Efecto(p.getId(), d.id.toString(), ojo.x, ojo.y, ojo.z, fin, tipo);
        for (net.minecraft.world.entity.player.Player o : l.players()) {
            if (o != p && o instanceof ServerPlayer sp && sp.distanceToSqr(p) < 128 * 128) {
                NET.toPlayer(sp, fx);
            }
        }
        if (e.balas <= 0) {
            empezarRecarga(p, d, false);
        } else {
            avisar(p, d);
        }
    }

    /** Una bala instantánea: atraviesa a los que no puede dañar, le pega a los que sí (hasta {@code atraviesa}) y para en un bloque. */
    private static Vec3 bala(ServerPlayer p, ArmaDef d, Vec3 desde, Vec3 dir, float alcance, float dano, byte[] tipo, int i) {
        Level l = p.level();
        Vec3 hasta = desde.add(dir.scale(alcance));
        BlockHitResult bh = l.clip(new ClipContext(desde, hasta, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 fin = bh.getType() == HitResult.Type.MISS ? hasta : bh.getLocation();
        tipo[i] = (byte) (bh.getType() == HitResult.Type.MISS ? 0 : 1);
        AABB caja = new AABB(desde, fin).inflate(1.0);
        List<Object[]> golpes = new ArrayList<>();
        for (Entity e : l.getEntities(p, caja, x -> x instanceof LivingEntity && x.isAlive() && !x.isSpectator() && x.isPickable())) {
            if (!Combate.blanco(p, e) || !d.puedeDanar(e)) {
                continue;
            }
            Optional<Vec3> hit = e.getBoundingBox().inflate(0.12).clip(desde, fin);
            if (hit.isPresent()) {
                golpes.add(new Object[] {e, hit.get(), desde.distanceToSqr(hit.get())});
            }
        }
        golpes.sort((a, b) -> Double.compare((double) a[2], (double) b[2]));
        int max = Math.max(1, Math.round(stat(p, d, ATRAVIESA, d.atraviesa)));
        float empuje = stat(p, d, EMPUJE, d.empuje);
        for (int k = 0; k < golpes.size() && k < max; k++) {
            LivingEntity e = (LivingEntity) golpes.get(k)[0];
            Vec3 h = (Vec3) golpes.get(k)[1];
            boolean cabeza = h.y >= e.getEyeY() - e.getBbHeight() * 0.12 && e.getBbHeight() > 0.5;
            float dn = dano * (cabeza ? stat(p, d, CRITICO, d.critico) : 1F) * (k == 0 ? 1F : 0.7F);
            Plat.sinInvulnerable(e);
            boolean ok = Combate.danar(e, l.damageSources().playerAttack(p), dn);
            if (ok) {
                Plat.push(e, dir.x * empuje, 0.05 + empuje * 0.25, dir.z * empuje);
                for (Golpe g : GOLPES) {
                    try {
                        g.golpe(p, d, e, dn, cabeza);
                    } catch (RuntimeException ex) {
                        AxelisCore.LOGGER.error("Axelis Core: falló alDanar de un arma", ex);
                    }
                }
            }
            tipo[i] = (byte) (cabeza ? 3 : 2);
            if (k == Math.min(golpes.size(), max) - 1 && golpes.size() >= max) {
                fin = h;
            }
        }
        return fin;
    }

    private static Vec3 desviar(Vec3 dir, float grados, Random r) {
        if (grados <= 0) {
            return dir;
        }
        double a = Math.toRadians(grados) * r.nextGaussian() * 0.5;
        double b = Math.toRadians(grados) * r.nextGaussian() * 0.5;
        Vec3 arriba = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 lado = dir.cross(arriba).normalize();
        Vec3 up = lado.cross(dir).normalize();
        return dir.add(lado.scale(Math.tan(a))).add(up.scale(Math.tan(b))).normalize();
    }

    private static float cerca(float pedido, float real, float max) {
        float d = Mth.wrapDegrees(pedido - real);
        return real + Mth.clamp(d, -max, max);
    }

    // ------------------------------------------------------------------ recargar

    /** Empieza a recargar (si hace falta). {@code pedido}: lo pidió el jugador (con R). */
    public static void empezarRecarga(ServerPlayer p, ArmaDef d, boolean pedido) {
        Estado e = estado(p, d);
        long now = p.level().getGameTime();
        int cap = cargador(p, d);
        if (e.recargaHasta > now || e.balas >= cap) {
            avisar(p, d);
            return;
        }
        int dur = Math.max(4, Math.round(stat(p, d, RECARGA, d.recarga)));
        if (d.tipoRecarga == ArmaDef.Recarga.UNO_A_UNO) {
            dur = Math.max(4, dur / Math.max(1, cap));
        }
        e.recargaDur = dur;
        e.recargaHasta = now + dur;
        Combate.sonido(p.level(), p.getEyePosition(), d.sonidoRecarga, 0.9F, 1F);
        avisar(p, d);
    }

    /** Termina las recargas que ya pasaron su tiempo. */
    private static void tick(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            Map<ResourceLocation, Estado> m = ESTADOS.get(p.getUUID());
            if (m == null) {
                continue;
            }
            long now = p.level().getGameTime();
            for (Map.Entry<ResourceLocation, Estado> en : m.entrySet()) {
                Estado e = en.getValue();
                if (e.recargaHasta < 0 || e.recargaHasta > now) {
                    continue;
                }
                ArmaDef d = DEFS.get(en.getKey());
                if (d == null) {
                    e.recargaHasta = -1;
                    continue;
                }
                // solo se recarga con el arma en la mano
                boolean enMano = p.getMainHandItem().getItem() instanceof ArmaItem ai && ai.def() == d;
                if (!enMano) {
                    e.recargaHasta = -1;
                    continue;
                }
                int cap = cargador(p, d);
                if (d.tipoRecarga == ArmaDef.Recarga.UNO_A_UNO) {
                    e.balas = Math.min(cap, e.balas + 1);
                    Combate.sonido(p.level(), p.getEyePosition(), d.sonidoCartucho, 0.8F, 1F);
                    if (e.balas < cap) {
                        e.recargaHasta = now + e.recargaDur;
                    } else {
                        e.recargaHasta = -1;
                        Combate.sonido(p.level(), p.getEyePosition(), d.sonidoListo, 0.9F, 1F);
                    }
                } else {
                    e.balas = cap;
                    e.recargaHasta = -1;
                    Combate.sonido(p.level(), p.getEyePosition(), d.sonidoListo, 0.9F, 1F);
                }
                avisar(p, d);
            }
        }
    }

    /** Llena el cargador de todas sus armas (al empezar una ronda, por ejemplo). */
    public static void llenar(ServerPlayer p) {
        Map<ResourceLocation, Estado> m = ESTADOS.get(p.getUUID());
        if (m != null) {
            for (Map.Entry<ResourceLocation, Estado> en : m.entrySet()) {
                ArmaDef d = DEFS.get(en.getKey());
                if (d != null) {
                    en.getValue().balas = cargador(p, d);
                    en.getValue().recargaHasta = -1;
                }
            }
        }
        if (p.getMainHandItem().getItem() instanceof ArmaItem ai) {
            avisar(p, ai.def());
        }
    }
}
