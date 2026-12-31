//#if MC < 1.20.5
package com.endupdate.client.fin;

import com.axeliscore.anim.client.PosesJugadorCliente;
import com.axeliscore.plat.Ids;
import com.axeliscore.video.client.Actor;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** (Video de fin de año) Los 17 amigos: dónde se sientan, y lo que hacen solos mientras cenan (platican, ríen, comen, brindan). */
final class Amigos {
    private Amigos() {
    }

    static final ResourceLocation GESTOS = Ids.rl("end_update", "animations/gestos_fin.animation.json");
    /** De la silla vacía hacia la cámara. Izquierda de la cámara (norte) y derecha (sur). */
    static final String[] NORTE = {"Axel", "Odette", "Roier", "Pavi223", "Scardax", "Marizux", "Ushio", "Anyael26", "Jadiel"};
    static final String[] SUR = {"Rafa", "Xavierduckyy", "Hnamiya", "IvoDarkCamera", "Shy1y1", "Dani_Waton", "Chafet", "Angel"};

    static final class Amigo {
        final String nombre;
        Actor actor;
        ArmorStand asiento;
        int lado, i;
        final Random a;
        int sigueMirar, sigueGesto, copaHasta;
        boolean solo = true;        // hace cosas por su cuenta
        String ultimo = "";

        Amigo(String n) {
            nombre = n;
            a = new Random(n.hashCode() * 7L + semilla);
        }

        Entity e() {
            return actor == null ? null : actor.entidad();
        }

        Vec3 cara() {
            Entity e = e();
            return e == null ? Vec3.ZERO : e.getEyePosition();
        }
    }

    static long semilla = 1;
    static final Map<String, Amigo> TODOS = new LinkedHashMap<>();
    private static int siguiente = -61000;
    static int tick;
    /** Qué tan animada está la plática (0 = quietos). */
    static float animo = 1;

    static Amigo de(String n) {
        return TODOS.get(n);
    }

    static void quitar() {
        for (Amigo m : TODOS.values()) {
            parar(m);
            if (m.actor != null) {
                m.actor.quitar();
            }
        }
        TODOS.clear();
        Actor.quitarTodos();
    }

    static void parar(Amigo m) {
        if (m.asiento != null) {
            m.asiento.ejectPassengers();
            var l = Minecraft.getInstance().level;
            if (l != null) {
                l.removeEntity(m.asiento.getId(), Entity.RemovalReason.DISCARDED);
            }
            m.asiento = null;
        }
    }

    private static Amigo crear(String n, Vec3 donde, float giro) {
        Amigo m = new Amigo(n);
        m.actor = Actor.crear(n, n.equals("Axel") ? "Axelis705" : n, donde, giro);
        m.sigueMirar = m.a.nextInt(30);
        m.sigueGesto = m.a.nextInt(40);
        TODOS.put(n, m);
        return m;
    }

    /** Todos a la mesa (o solo un lado: -1 norte, 1 sur, 0 los dos). */
    static void sentar(int lados) {
        quitar();
        for (int k = -1; k <= 1; k += 2) {
            if (lados != 0 && lados != k) {
                continue;
            }
            String[] f = k < 0 ? NORTE : SUR;
            for (int i = 0; i < f.length; i++) {
                float giro = k < 0 ? 0 : 180;
                Vec3 p = new Vec3(Lugar.lugarX(i), Lugar.ASIENTO + 0.09, k * (Lugar.FILA - 0.04));
                Amigo m = crear(f[i], p.add(0, 0.2, 0), giro);
                m.lado = k;
                m.i = i;
                sentar(m, p, giro);
            }
        }
    }

    private static void sentar(Amigo m, Vec3 cadera, float giro) {
        Minecraft mc = Minecraft.getInstance();
        ArmorStand a = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        a.addAdditionalSaveData(t);
        t.putBoolean("Marker", true);
        t.putBoolean("Invisible", true);
        t.putBoolean("NoGravity", true);
        a.readAdditionalSaveData(t);
        a.moveTo(cadera.x, cadera.y - 0.30, cadera.z, giro, 0);
        a.yBodyRot = a.yBodyRotO = a.yHeadRot = a.yHeadRotO = giro;
        a.setId(siguiente--);
        mc.level.putNonPlayerEntity(a.getId(), a);
        m.asiento = a;
        Entity e = m.e();
        e.startRiding(a, true);
        e.setYRot(giro);
        e.setYHeadRot(giro);
    }

    /** De pie en el mirador, de espaldas a la cámara y viendo el lago (dos filas; la silla al centro de la de atrás). */
    static final String[] ATRAS = {"Marizux", "Roier", "Rafa", "Axel", "Odette", "Xavierduckyy", "Jadiel", "Hnamiya"},
            ADELANTE = {"Chafet", "Ushio", "Pavi223", "Scardax", "Angel", "Anyael26", "IvoDarkCamera", "Shy1y1", "Dani_Waton"};
    static final double FILA_ATRAS = 9.6, FILA_ADELANTE = 11.2;

    static void enElMirador() {
        quitar();
        for (int i = 0; i < ATRAS.length; i++) {
            int k = i - 4;
            double z = k < 0 ? -0.98 + (k + 1) * 0.92 : 0.98 + k * 0.92;
            parado(ATRAS[i], new Vec3(FILA_ATRAS + 0.12 * Math.sin(i * 2.3), Lugar.PISO, Lugar.MIRADOR + z), i);
        }
        for (int i = 0; i < ADELANTE.length; i++) {
            // cuatro a la izquierda y cinco a la derecha; al centro queda libre para que se vea el sol detrás de la silla
            double z = i < 4 ? -4.15 + i * 0.95 : 0.98 + 0.45 + (i - 4) * 0.90 - 0.10;
            parado(ADELANTE[i], new Vec3(FILA_ADELANTE + 0.15 * Math.sin(i * 1.7 + 1), Lugar.PISO, Lugar.MIRADOR + z), i + 8);
        }
    }

    private static void parado(String n, Vec3 p, int i) {
        Amigo m = crear(n, p, -90);
        m.lado = 0;
        m.i = i;
        m.actor.mirar(new Vec3(70, -52 + (i * 7 % 5), p.z + (i * 5 % 7 - 3) * 3));
    }

    // ------------------------------------------------------------------ lo que hacen solos

    static void gesto(Amigo m, String g) {
        gesto(m, g, 1);
    }

    static void gesto(Amigo m, String g, float vel) {
        if (m == null || m.e() == null) {
            return;
        }
        m.ultimo = g;
        PosesJugadorCliente.tocar(m.e().getId(), GESTOS, g, vel);
        if (g.equals("brindar")) {
            m.actor.sostener(Lugar.objeto("navidad:ponche"));
            m.copaHasta = tick + 68;
        } else if (g.equals("comer")) {
            m.actor.sostener(Lugar.objeto(m.a.nextBoolean() ? "minecraft:bread" : "minecraft:cookie"));
            m.copaHasta = tick + 46;
        }
    }

    /** Voltea a ver un punto sin torcerse: la cabeza hasta 66 grados de donde está sentado, y poco arriba o abajo. */
    static void mira(Amigo m, Vec3 p) {
        Entity e = m.e();
        if (e == null) {
            return;
        }
        if (m.asiento == null) {
            m.actor.mirar(p);
            return;
        }
        Vec3 o = e.getEyePosition(), d = p.subtract(o);
        double yaw = Math.toDegrees(Math.atan2(-d.x, d.z)), dif = net.minecraft.util.Mth.wrapDegrees(yaw - m.asiento.getYRot());
        dif = Math.max(-66, Math.min(66, dif));
        double alto = Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        alto = Math.max(-34, Math.min(30, alto));
        double r = Math.toRadians(m.asiento.getYRot() + dif), a = Math.toRadians(alto);
        m.actor.mirar(o.add(-Math.sin(r) * Math.cos(a) * 6, Math.sin(a) * 6, Math.cos(r) * Math.cos(a) * 6));
    }

    /** Voltea a ver la cara de otro. */
    static void mira(Amigo m, Amigo o) {
        if (m.e() != null && o != null && o.e() != null) {
            mira(m, new Vec3(o.e().getX(), m.e().getEyeY() + 0.02 + 0.12 * (m.a.nextDouble() - 0.5), o.e().getZ()));
        }
    }

    /** Todos voltean a un punto, desfasados. */
    static void voltean(Vec3 p, float seg) {
        for (Amigo m : TODOS.values()) {
            m.sigueMirar = tick + 200;
            final Vec3 q = p.add(0, m.a.nextDouble() * 0.6, (m.a.nextDouble() - 0.5) * 1.2);
            luego(Math.round(m.a.nextFloat() * seg * 20), () -> mira(m, q));
        }
    }

    private static final List<Object[]> LUEGO = new ArrayList<>();

    static void luego(int ticks, Runnable r) {
        LUEGO.add(new Object[]{tick + Math.max(0, ticks), r});
    }

    static void olvidar() {
        LUEGO.clear();
    }

    /** Cada tick del cliente. */
    static void tick() {
        tick++;
        for (Object[] o : new ArrayList<>(LUEGO)) {
            if ((Integer) o[0] <= tick) {
                LUEGO.remove(o);
                ((Runnable) o[1]).run();
            }
        }
        for (Amigo m : TODOS.values()) {
            if (m.e() == null) {
                continue;
            }
            if (m.copaHasta > 0 && tick >= m.copaHasta) {
                m.copaHasta = 0;
                m.actor.sostener(ItemStack.EMPTY);
            }
            if (!m.solo || m.asiento == null || animo <= 0) {
                continue;
            }
            if (tick >= m.sigueMirar) {
                m.sigueMirar = tick + 26 + m.a.nextInt(46);
                Amigo o = vecino(m);
                m.actor.volteo(150 + m.a.nextInt(90));
                boolean alFrente = de(m.lado < 0 ? SUR[0] : NORTE[0]) == null && m.a.nextInt(100) < 62;
                if (o != null && !alFrente) {
                    mira(m, o);
                } else {
                    // a los de enfrente (que en esta toma no salen)
                    mira(m, new Vec3(m.e().getX() + (m.a.nextDouble() - 0.5) * 3.2, m.e().getEyeY() - 0.05 + 0.1 * m.a.nextDouble(), -m.lado * Lugar.FILA));
                }
            }
            if (tick >= m.sigueGesto && !PosesJugadorCliente.animando(m.e())) {
                m.sigueGesto = tick + Math.round((10 + m.a.nextInt(44)) / animo);
                int k = m.a.nextInt(100);
                String g = k < 26 ? "hablar1" : k < 48 ? "hablar2" : k < 70 ? "reir" : k < 84 ? "comer" : k < 93 ? "brindar" : "asentir";
                if (g.equals(m.ultimo) && !g.startsWith("hablar")) {
                    g = "hablar1";
                }
                gesto(m, g, 0.92F + m.a.nextFloat() * 0.16F);
            }
        }
    }

    /** Alguien cerca con quien platicar: enfrente, en diagonal o al lado. */
    private static Amigo vecino(Amigo m) {
        List<Amigo> v = new ArrayList<>();
        for (Amigo o : TODOS.values()) {
            if (o != m && o.asiento != null && Math.abs(o.i - m.i) <= 2 && (o.lado != m.lado || o.i != m.i)) {
                v.add(o);
                if (o.lado != m.lado) {
                    v.add(o);
                }
            }
        }
        return v.isEmpty() ? null : v.get(m.a.nextInt(v.size()));
    }
}
//#endif
