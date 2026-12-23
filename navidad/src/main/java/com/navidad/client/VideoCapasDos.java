package com.navidad.client;

import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Actor;
import com.axeliscore.video.client.Gestos;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Grabadora.Camara;
import com.axeliscore.video.client.Grabadora.Toma;
import com.axeliscore.video.client.Grabadora.Vista;
import com.axeliscore.video.client.Papel;
import com.axeliscore.video.client.Protagonista;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.navidad.Navidad;
import com.navidad.registry.ModRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Video "4 capas gratis", segunda versión (la que se entrega): una arena con tres bases de color (rojo = zorros, azul = allays,
 * turquesa = escarcha), jugadores que se disparan con el lanzanieves, tiros con estela del color del equipo, golpes con destello rojo,
 * cámaras rápidas (látigos, zoom, ladeo, temblor en los golpes). Escenario {@code navidad_capas2}. Tomas C-01 a C-20, A y B.
 */
final class VideoCapasDos {
    private VideoCapasDos() {
    }

    static final int ROJO = 0, AZUL = 1, HIELO = 2, ORO = 3;
    static final int[] COLOR = {0xFF3B30, 0x38A8FF, 0x35D98C, 0xFFCC33};
    static final ResourceLocation[] CAPA = {VideoCapas.ZORROS, VideoCapas.ALLAYS, VideoCapas.ESCARCHA, VideoCapas.CAMPEONES};
    private static final String YO = "YO";
    private static ClientTest.Script t;

    static Vec3 v(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    static Vec3 s(double x, double z) {
        return new Vec3(x, -60, z);
    }

    static void registrar() {
        ClientTest.scenario(Navidad.MODID + "_capas2", VideoCapasDos::grabar);
        MinecraftForge.EVENT_BUS.addListener(VideoCapasDos::tickServidor);
        MinecraftForge.EVENT_BUS.addListener(VideoCapasDos::tickCliente);
        MinecraftForge.EVENT_BUS.addListener(VideoCapasDos::dibujar);
    }

    // ================================================================== cámara

    /** Un momento de la cámara: segundo, ojo, a dónde mira, zoom (grados) y ladeo. */
    record Clave(double t, Vec3 ojo, Vec3 mira, double fov, double ladeo) {
    }

    static Clave c(double t, double ox, double oy, double oz, double mx, double my, double mz, double fov, double ladeo) {
        return new Clave(t, v(ox, oy, oz), v(mx, my, mz), fov, ladeo);
    }

    /** Golpes de cámara de la toma (segundo, fuerza): los pide cada toma; tiemblan y se apagan en medio segundo. */
    private static final List<double[]> GOLPES = new ArrayList<>();

    static double[] g(double t, double f) {
        return new double[]{t, f};
    }

    /** Cámara por momentos con curva suave (pasa por todos sin frenar), pulso de mano y golpes. */
    static Camara cam(double[][] golpes, Clave... k) {
        return seg -> {
            int i = 0;
            while (i < k.length - 2 && seg > k[i + 1].t) {
                i++;
            }
            Clave a = k[i], b = k[Math.min(i + 1, k.length - 1)];
            double d = Math.max(1e-4, b.t - a.t), u = Math.max(0, Math.min(1, (seg - a.t) / d));
            Clave a0 = k[Math.max(0, i - 1)], b1 = k[Math.min(k.length - 1, i + 2)];
            Vec3 ojo = hermite(a0.t, a.t, b.t, b1.t, a0.ojo, a.ojo, b.ojo, b1.ojo, u);
            Vec3 mira = hermite(a0.t, a.t, b.t, b1.t, a0.mira, a.mira, b.mira, b1.mira, u);
            double e = u * u * (3 - 2 * u);
            return poner(seg, golpes, ojo, mira, a.fov + (b.fov - a.fov) * e, a.ladeo + (b.ladeo - a.ladeo) * e);
        };
    }

    private static Vec3 hermite(double t0, double t1, double t2, double t3, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, double u) {
        double d = Math.max(1e-4, t2 - t1);
        Vec3 m1 = t1 - t0 < 1e-4 ? Vec3.ZERO : tang(p0, p1, p2, t1 - t0, d);
        Vec3 m2 = t3 - t2 < 1e-4 ? Vec3.ZERO : tang(p1, p2, p3, d, t3 - t2);
        double u2 = u * u, u3 = u2 * u;
        return p1.scale(2 * u3 - 3 * u2 + 1).add(m1.scale(d * (u3 - 2 * u2 + u))).add(p2.scale(-2 * u3 + 3 * u2)).add(m2.scale(d * (u3 - u2)));
    }

    /** Velocidad al pasar por un momento, sin pasarse de largo (la menor de las dos cuando va para el mismo lado; si cambia de lado, 0). */
    private static Vec3 tang(Vec3 a, Vec3 b, Vec3 c, double d1, double d2) {
        return v(tang(a.x, b.x, c.x, d1, d2), tang(a.y, b.y, c.y, d1, d2), tang(a.z, b.z, c.z, d1, d2));
    }

    private static double tang(double a, double b, double c, double d1, double d2) {
        double x = (b - a) / d1, y = (c - b) / d2;
        return x * y <= 0 ? 0 : 2 * x * y / (x + y);
    }

    static Vista poner(double seg, double[][] golpes, Vec3 ojo, Vec3 mira, double fov, double ladeo) {
        double mano = 0.018, sx = 0, sy = 0, sr = 0, zoom = 0;
        sx += mano * (Math.sin(seg * 2.3) + 0.6 * Math.sin(seg * 5.1 + 1));
        sy += mano * (Math.sin(seg * 2.9 + 2) + 0.5 * Math.sin(seg * 6.3));
        for (double[] h : golpes) {
            double q = seg - h[0];
            if (q >= 0 && q < 0.6) {
                double f = h[1] * Math.exp(-q * 7);
                sx += f * 0.10 * Math.sin(q * 71);
                sy += f * 0.10 * Math.sin(q * 83 + 1);
                sr += f * 2.6 * Math.sin(q * 60);
                zoom += f * 7 * Math.exp(-q * 5);
            }
        }
        Grabadora.fovVivo = (float) Math.max(12, fov - zoom);
        Grabadora.ladeoVivo = (float) (ladeo + sr);
        double lejos = Math.max(1, ojo.distanceTo(mira));
        return new Vista(ojo.add(sx * 0.4, sy * 0.4, 0), mira.add(sx * lejos * 0.6, sy * lejos * 0.6, 0));
    }

    // ================================================================== cosas dibujadas (figuras que giran, la bola protagonista)

    /** Un objeto grande que se dibuja en el aire: gira solo, o ve a la cámara si {@code plano}. */
    static final class Figura {
        final ItemStack cosa;
        Vec3 pos;
        final float tam;
        final boolean plano;
        boolean viva = true;
        double nace;

        Figura(ItemStack cosa, Vec3 pos, float tam, boolean plano) {
            this.cosa = cosa;
            this.pos = pos;
            this.tam = tam;
            this.plano = plano;
        }
    }

    private static final List<Figura> FIGURAS = new CopyOnWriteArrayList<>();

    static Figura figura(net.minecraft.world.level.ItemLike i, Vec3 p, float tam, boolean plano) {
        Figura f = new Figura(new ItemStack(i), p, tam, plano);
        f.nace = Math.max(0, Grabadora.segundo());
        FIGURAS.add(f);
        return f;
    }

    private static void dibujar(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || FIGURAS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Vec3 o = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        double s = Math.max(0, Grabadora.segundo());
        for (Figura f : FIGURAS) {
            if (!f.viva) {
                continue;
            }
            ps.pushPose();
            double sube = f.plano ? 0 : Math.sin(s * 2.4 + f.pos.x) * 0.12;
            ps.translate(f.pos.x - o.x, f.pos.y - o.y + sube, f.pos.z - o.z);
            if (f.plano) {
                ps.mulPose(e.getCamera().rotation());
                ps.mulPose(Axis.ZP.rotationDegrees((float) (s * 420)));
            } else {
                ps.mulPose(Axis.YP.rotationDegrees((float) (s * 110 + f.pos.x * 40)));
            }
            // aparece creciendo
            double k = Math.min(1, (s - f.nace) / 0.22);
            float z = f.tam * (f.nace <= 0 ? 1 : (float) (k * (1 + 0.5 * Math.sin(k * Math.PI))));
            ps.scale(z, z, z);
            mc.getItemRenderer().renderStatic(f.cosa, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ps, buf,
                    mc.level, 0);
            ps.popPose();
        }
        buf.endBatch();
    }

    // ================================================================== tiros (servidor)

    static final class Bala {
        final UUID id;
        final int equipo;
        final double alcance;
        final Vec3 sale;
        final Runnable llega;
        Vec3 antes;

        Bala(UUID id, int equipo, Vec3 sale, double alcance, Runnable llega) {
            this.id = id;
            this.equipo = equipo;
            this.sale = sale;
            this.antes = sale;
            this.alcance = alcance;
            this.llega = llega;
        }
    }

    record Cuerpo(Vec3 pos, int equipo) {
    }

    private static final List<Bala> BALAS = new CopyOnWriteArrayList<>();
    private static final Map<String, Cuerpo> CUERPOS = new ConcurrentHashMap<>();
    private static final Map<String, Integer> EQUIPO = new ConcurrentHashMap<>();
    /** Columnas de luz de color (lugar, color). */
    private static final List<Object[]> COLUMNAS = new CopyOnWriteArrayList<>();
    static volatile boolean copos, confeti;
    private static volatile Vec3 ojoCam = Vec3.ZERO;

    static DustParticleOptions polvo(int color, float tam) {
        return new DustParticleOptions(new org.joml.Vector3f(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F, (color & 255) / 255F), tam);
    }

    /** En las tomas donde la nieve sí debe tapar la cámara. */
    private static volatile boolean lente;

    private static void chispas(ServerLevel l, ParticleOptions p, Vec3 q, int n, double abre, double vel) {
        // pegadas a la cámara se verían como cuadros enormes
        if (!lente && q.distanceTo(ojoCam) < 2.9) {
            return;
        }
        for (ServerPlayer sp : l.players()) {
            l.sendParticles(sp, p, true, q.x, q.y, q.z, n, abre, abre, abre, vel);
        }
    }

    private static void suena(ServerLevel l, Vec3 q, SoundEvent s, float vol, float tono) {
        l.playSound(null, q.x, q.y, q.z, s, SoundSource.PLAYERS, vol, tono);
    }

    /** Reventón de nieve con el color del equipo. */
    static void reventar(ServerLevel l, Vec3 q, int color, float f) {
        chispas(l, ParticleTypes.ITEM_SNOWBALL, q, (int) (26 * f), 0.12 * f, 0.22 * f);
        chispas(l, ParticleTypes.SNOWFLAKE, q, (int) (14 * f), 0.12 * f, 0.16 * f);
        chispas(l, ParticleTypes.POOF, q, (int) (5 * f), 0.12 * f, 0.05 * f);
        chispas(l, polvo(color, 1.5F), q, (int) (12 * f), 0.32 * f, 0);
        suena(l, q, ModRegistry.LANZANIEVES_IMPACTO.get(), 0.9F, 0.9F + l.random.nextFloat() * 0.3F);
    }

    static void reventar(Vec3 q, int color, float f) {
        Prueba.sv(sp -> reventar(sp.serverLevel(), q, color, f));
    }

    /** Aro de luz que se abre en el piso + chispas que suben (cambio de capa, de clase, elegir equipo). */
    static void aro(Vec3 p, int color) {
        aro(p, color, false);
    }

    /** {@code bajo}: las chispas de color solo a los pies (para que se vea bien la capa). */
    static void aro(Vec3 p, int color, boolean bajo) {
        Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            for (int i = 0; i < 40; i++) {
                double a = i * Math.PI * 2 / 40, x = Math.cos(a), z = Math.sin(a);
                for (ServerPlayer q : l.players()) {
                    l.sendParticles(q, ParticleTypes.END_ROD, true, p.x + x * 0.5, p.y + 0.15, p.z + z * 0.5, 0, x, 0.12, z, 0.16);
                    l.sendParticles(q, polvo(color, bajo ? 1.1F : 1.7F), true, p.x + x * (bajo ? 1.25 : 0.95), p.y + 0.1 + (bajo ? (i % 3) * 0.12 : (i % 8) * 0.27), p.z + z * (bajo ? 1.25 : 0.95), 1, 0.02, 0.05, 0.02, 0);
                }
            }
            if (!bajo) {
                chispas(l, ParticleTypes.POOF, p.add(0, 1, 0), 8, 0.35, 0.03);
            }
            suena(l, p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 1.3F);
            suena(l, p, SoundEvents.FIREWORK_ROCKET_BLAST, 0.7F, 1.4F);
        });
    }

    private static Entity ent(String n) {
        if (YO.equals(n)) {
            return Protagonista.entidadJugador();
        }
        Actor a = VideoCapas.ACTORES.get(n);
        return a == null ? null : a.entidad();
    }

    private static Papel<?> papel(String n) {
        return YO.equals(n) ? Protagonista.get() : VideoCapas.ACTORES.get(n);
    }

    /** Dispara un tiro de {@code quien} a un punto. {@code llega}: lo que pasa (en el servidor) al llegar; null = sigue de largo. */
    static void tiro(String quien, Vec3 a, double vel, Runnable llega) {
        Entity e = ent(quien);
        if (e == null) {
            return;
        }
        Vec3 ojo = e.getEyePosition(), dir = a.subtract(ojo).normalize();
        Vec3 der = v(-dir.z, 0, dir.x).normalize();
        Vec3 boca = ojo.add(dir.scale(1.0)).add(der.scale(0.24)).add(0, -0.24, 0);
        int eq = EQUIPO.getOrDefault(quien, ROJO);
        lanza(boca, a, vel, eq, llega);
    }

    static void lanza(Vec3 boca, Vec3 a, double vel, int eq, Runnable llega) {
        Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            Vec3 d = a.subtract(boca).normalize();
            Snowball b = new Snowball(l, boca.x, boca.y, boca.z);
            b.setNoGravity(true);
            b.setDeltaMovement(d.scale(vel));
            l.addFreshEntity(b);
            BALAS.add(new Bala(b.getUUID(), eq, boca, llega != null ? a.distanceTo(boca) : 30, llega));
            chispas(l, ParticleTypes.SNOWFLAKE, boca, 2, 0.04, 0.07);
            suena(l, boca, ModRegistry.LANZANIEVES_DISPARA.get(), 0.7F, 0.9F + l.random.nextFloat() * 0.3F);
        });
    }

    private static void tickServidor(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.getServer().getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        if (!copos && !confeti && BALAS.isEmpty() && COLUMNAS.isEmpty()) {
            return;
        }
        ServerLevel l = e.getServer().getPlayerList().getPlayers().get(0).serverLevel();
        if (copos) {
            for (int i = 0; i < 12; i++) {
                Vec3 q = ojoCam.add((l.random.nextDouble() - 0.5) * 22, l.random.nextDouble() * 9 - 1, (l.random.nextDouble() - 0.5) * 22);
                if (q.distanceTo(ojoCam) > 2.5) {
                    chispas(l, ParticleTypes.SNOWFLAKE, q, 1, 0, 0);
                }
            }
        }
        if (confeti) {
            for (int i = 0; i < 7; i++) {
                Vec3 q = v(0.5 + (l.random.nextDouble() - 0.5) * 9, -55.5 + l.random.nextDouble() * 2, (l.random.nextDouble() - 0.5) * 8);
                chispas(l, polvo(new int[]{0xFFD23A, 0xFF4A4A, 0x4AC8FF, 0xFFFFFF, 0x4AF0B0}[l.random.nextInt(5)], 1.2F), q, 1, 0.1, 0);
            }
        }
        for (Object[] c : COLUMNAS) {
            Vec3 p = (Vec3) c[0];
            int col = (Integer) c[1];
            for (int i = 0; i < 5; i++) {
                double a = l.random.nextDouble() * Math.PI * 2;
                chispas(l, polvo(col, 1.6F), p.add(Math.cos(a) * 1.1, l.random.nextDouble() * 4.5, Math.sin(a) * 1.1), 1, 0, 0);
            }
            chispas(l, ParticleTypes.END_ROD, p.add((l.random.nextDouble() - 0.5) * 1.6, 0.2, (l.random.nextDouble() - 0.5) * 1.6), 1, 0, 0.04);
        }
        for (Bala b : BALAS) {
            Entity en = l.getEntity(b.id);
            if (en == null) {
                // pegó en un bloque
                reventar(l, b.antes, COLOR[b.equipo], 0.8F);
                BALAS.remove(b);
                continue;
            }
            Vec3 q = en.position(), dq = q.subtract(b.antes);
            for (int i = 0; i < 4; i++) {
                chispas(l, polvo(COLOR[b.equipo], 1.15F - i * 0.12F), b.antes.add(dq.scale(i / 4.0)), 1, 0.01, 0);
            }
            boolean fuera = false;
            if (b.llega != null && q.distanceTo(b.sale) >= b.alcance - 0.3) {
                b.llega.run();
                fuera = true;
            } else if (q.distanceTo(b.sale) > b.alcance + 4) {
                fuera = true;
            } else {
                for (Map.Entry<String, Cuerpo> c : CUERPOS.entrySet()) {
                    if (c.getValue().equipo() == b.equipo) {
                        continue;
                    }
                    Vec3 centro = c.getValue().pos().add(0, 1.1, 0);
                    Vec3 cerca = b.antes.add(dq.scale(Math.max(0, Math.min(1, centro.subtract(b.antes).dot(dq) / Math.max(1e-6, dq.lengthSqr())))));
                    if (Math.abs(cerca.y - centro.y) < 1.0 && Math.hypot(cerca.x - centro.x, cerca.z - centro.z) < 0.55) {
                        reventar(l, cerca, COLOR[b.equipo], 0.6F);
                        golpeado(c.getKey());
                        fuera = true;
                        break;
                    }
                }
            }
            b.antes = q;
            if (fuera) {
                en.discard();
                BALAS.remove(b);
            }
        }
    }

    /** Destello rojo del que recibe el golpe. */
    static void golpeado(String quien) {
        Minecraft.getInstance().execute(() -> {
            if (ent(quien) instanceof LivingEntity le) {
                le.hurtTime = 10;
                le.hurtDuration = 10;
                le.walkAnimation.setSpeed(1.5F);
            }
        });
    }

    private static void tickCliente(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || EQUIPO.isEmpty() || Minecraft.getInstance().level == null) {
            return;
        }
        ojoCam = Grabadora.ojo();
        for (Map.Entry<String, Integer> x : EQUIPO.entrySet()) {
            Entity en = ent(x.getKey());
            if (en != null) {
                CUERPOS.put(x.getKey(), new Cuerpo(en.position(), x.getValue()));
            }
        }
    }

    // ================================================================== personajes

    private static ItemStack lanza() {
        return new ItemStack(ModRegistry.LANZANIEVES.get());
    }

    private static ItemStack cuero(net.minecraft.world.item.Item i, int color) {
        ItemStack st = new ItemStack(i);
        st.getOrCreateTagElement("display").putInt("color", color);
        return st;
    }

    /** Jugador de un equipo: su capa, su lanzanieves y botas (y pechera, si no es de los conocidos) del color del equipo. */
    static Actor act(String n, Vec3 p, float giro, int eq, boolean arma) {
        String piel = n.equals("Odette") || n.equals("Rafa") ? n : null;
        Actor a = VideoCapas.actor(n, piel, p, giro, CAPA[eq]).exacto();
        EQUIPO.put(n, eq);
        LivingEntity le = (LivingEntity) a.entidad();
        le.setItemSlot(EquipmentSlot.MAINHAND, arma ? lanza() : ItemStack.EMPTY);
        a.sostener(arma ? lanza() : ItemStack.EMPTY);
        le.setItemSlot(EquipmentSlot.FEET, eq == ORO ? ItemStack.EMPTY : cuero(Items.LEATHER_BOOTS, COLOR[eq]));
        le.setItemSlot(EquipmentSlot.CHEST, piel != null || eq == ORO ? ItemStack.EMPTY : cuero(Items.LEATHER_CHESTPLATE, COLOR[eq]));
        return a;
    }

    static Protagonista yo(Vec3 p, float giro, int eq, boolean arma) {
        Protagonista q = VideoCapas.p1(t, p, giro, eq < 0 ? null : CAPA[eq]).exacto();
        EQUIPO.put(YO, Math.max(0, eq));
        if (arma) {
            t.cmd("item replace entity @a weapon.mainhand with navidad:lanzanieves");
        }
        return q;
    }

    private static Supplier<Entity> a(String n) {
        return () -> ent(n);
    }

    /** Pelea: cada uno le dispara a su rival en ráfagas de 3 (con un poquito de mala puntería), de {@code t0} a {@code t1}. */
    static void pelea(Toma tm, float t0, float t1, String[][] parejas) {
        Random r = new Random(parejas.length * 77L + (long) (t1 * 10));
        for (String[] p : parejas) {
            tm.en(Math.max(0, t0 - 0.3F), () -> mirarYa(p[0], p[1]));
            for (float s = t0 + r.nextFloat() * 0.5F; s < t1; s += 0.75F + r.nextFloat() * 0.45F) {
                for (int k = 0; k < 3; k++) {
                    double ex = (r.nextDouble() - 0.5) * 1.3, ey = (r.nextDouble() - 0.4) * 0.9;
                    tm.en(s + k * 0.11F, () -> {
                        Entity b = ent(p[1]);
                        if (b != null) {
                            tiro(p[0], b.position().add(ex, 1.1 + ey, 0), 1.5, null);
                        }
                    });
                }
            }
        }
    }

    private static void mirarYa(String quien, String aQuien) {
        Papel<?> p = papel(quien);
        if (p != null) {
            p.mirar(a(aQuien));
        }
    }

    /** Se mueve por varios lugares sin dejar de apuntar. */
    private static void pasos(String quien, float vel, Vec3... l) {
        Papel<?> p = papel(quien);
        if (p != null) {
            for (Vec3 q : l) {
                p.ir(q, vel);
            }
        }
    }

    // ================================================================== grabar

    private static void ab(String numero, IntConsumer preparar, long esperar, Function<Integer, Toma> toma) {
        for (int i = 0; i < 2; i++) {
            final int k = i;
            String n = numero + (k == 0 ? "A" : "B");
            if (!Grabadora.quiere(n)) {
                continue;
            }
            t.add("limpiar " + n, 700, VideoCapasDos::limpiar);
            t.add("preparar " + n, esperar, () -> preparar.accept(k));
            Grabadora.grabar(t, toma.apply(k).sinDestellos().sinAvisos());
            t.add("soltar " + n, 400, () -> {
                Grabadora.soltar();
                Grabadora.fovVivo = 0;
                Grabadora.ladeoVivo = 0;
                Protagonista.get().cortar();
                limpiar();
            });
        }
    }

    private static Toma toma(String n, int k, float seg, Camara cam) {
        return new Toma(n + (k == 0 ? "A" : "B"), seg, cam).conJugador();
    }

    private static void limpiar() {
        FIGURAS.clear();
        COLUMNAS.clear();
        BALAS.clear();
        CUERPOS.clear();
        EQUIPO.clear();
        VideoCapas.limpiarServidor();
        VideoCapas.centroVueltas = null;
        VideoCapas.sinActores();
        copos = true;
        confeti = false;
        lente = false;
        t.cmd("time set 12650");
        t.cmd("tp @e[type=minecraft:slime] 3000 -60 3000");
        t.cmd("kill @e[type=!minecraft:player]");
        t.cmd("fill -7 -60 -6 7 -54 -6 minecraft:air");
        t.cmd("fill -4 -60 7 5 -54 9 minecraft:air");
        t.cmd("fill -5 -60 -9 6 -52 -9 minecraft:air");
        luces();
        coberturas(true);
    }

    /** Luz suave e invisible en toda la arena: los personajes se ven claros aunque sea de noche. */
    private static void luces() {
        for (int x = -12; x <= 12; x += 6) {
            for (int z = -12; z <= 12; z += 6) {
                t.cmd("setblock " + x + " -56 " + z + " minecraft:light[level=13] keep");
            }
        }
    }

    /** Muritos de nieve y pilares de hielo para cubrirse. */
    private static void coberturas(boolean si) {
        int[][] m = {{-6, -5, 4, 0}, {5, 6, 4, 0}, {-6, -5, -4, 1}, {5, 6, -4, 1}, {-9, -9, 1, 2}, {9, 9, -1, 2}};
        String[] tapa = {"minecraft:red_carpet", "minecraft:light_blue_carpet", "minecraft:cyan_carpet"};
        for (int[] q : m) {
            t.cmd("fill " + q[0] + " -60 " + q[2] + " " + q[1] + " -60 " + q[2] + " " + (si ? "minecraft:snow_block" : "minecraft:air"));
            t.cmd("fill " + q[0] + " -59 " + q[2] + " " + q[1] + " -59 " + q[2] + " " + (si ? tapa[q[3]] : "minecraft:air"));
        }
    }

    private static void base(int z, int d, String lana, String borde, String bandera, int giro) {
        // muro con almenas, dos torres con faroles y banderas; hueco al centro para salir
        t.cmd(String.format("fill -9 -60 %d 9 -58 %d %s", z, z, lana));
        t.cmd(String.format("fill -9 -57 %d 9 -57 %d minecraft:snow_block", z, z));
        for (int x = -9; x <= 9; x += 2) {
            t.cmd(String.format("setblock %d -56 %d %s", x, z, borde));
        }
        t.cmd(String.format("fill -2 -60 %d 2 -56 %d minecraft:air", z, z));
        for (int x : new int[]{-3, 3}) {
            t.cmd(String.format("fill %d -60 %d %d -55 %d %s", x, z, x, z + d, borde));
            t.cmd(String.format("setblock %d -54 %d minecraft:sea_lantern", x, z));
            t.cmd(String.format("setblock %d -53 %d minecraft:snow", x, z));
        }
        t.cmd(String.format("fill -2 -55 %d 2 -55 %d %s", z, z, borde));
        for (int x : new int[]{-8, -6, -4, 4, 6, 8}) {
            t.cmd(String.format("setblock %d -58 %d minecraft:%s_wall_banner[facing=%s]", x, z - d, bandera, d > 0 ? "north" : "south"));
        }
        for (int x : new int[]{-1, 0, 1}) {
            t.cmd(String.format("setblock %d -56 %d minecraft:%s_wall_banner[facing=%s]", x, z - d, bandera, d > 0 ? "north" : "south"));
        }
    }

    static void arena() {
        t.add("arena vacía", 2500, () -> {
            VideoCapas.nevar = false;
            t.cmd("fill -15 -60 -15 15 -52 15 minecraft:air");
            t.cmd("fill -15 -61 -15 15 -61 15 minecraft:snow_block");
        });
        t.add("pista de hielo", 1500, () -> {
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    double r = Math.hypot(x, z);
                    String b = r < 1.5 ? "minecraft:sea_lantern" : r > 6.2 && r < 7.2 ? "minecraft:blue_ice" : r < 6.2 && (x == 0 || z == 0 || Math.abs(x) == Math.abs(z))
                            ? "minecraft:packed_ice" : null;
                    if (b != null) {
                        t.cmd("setblock " + x + " -61 " + z + " " + b);
                    }
                }
            }
            // caminos de color a cada base
            for (int z = 8; z <= 12; z++) {
                t.cmd("fill -1 -61 " + z + " 1 -61 " + z + (z % 2 == 0 ? " minecraft:red_wool" : " minecraft:snow_block"));
                t.cmd("fill -1 -61 " + -z + " 1 -61 " + -z + (z % 2 == 0 ? " minecraft:light_blue_wool" : " minecraft:snow_block"));
                t.cmd("fill " + -z + " -61 -1 " + -z + " -61 1" + (z % 2 == 0 ? " minecraft:cyan_wool" : " minecraft:snow_block"));
            }
        });
        t.add("bases", 2500, () -> {
            base(13, 1, "minecraft:red_wool", "minecraft:red_concrete", "red", 0);
            base(-13, -1, "minecraft:light_blue_wool", "minecraft:blue_ice", "light_blue", 0);
            // la base turquesa (al oeste)
            t.cmd("fill -13 -60 -8 -13 -58 8 minecraft:cyan_wool");
            t.cmd("fill -13 -57 -8 -13 -57 8 minecraft:snow_block");
            t.cmd("fill -13 -60 -2 -13 -56 2 minecraft:air");
            for (int z : new int[]{-3, 3}) {
                t.cmd("fill -14 -60 " + z + " -13 -55 " + z + " minecraft:packed_ice");
                t.cmd("setblock -13 -54 " + z + " minecraft:sea_lantern");
            }
            t.cmd("fill -13 -55 -2 -13 -55 2 minecraft:packed_ice");
            for (int z : new int[]{-7, -5, -1, 0, 1, 5, 7}) {
                t.cmd("setblock -12 " + (Math.abs(z) < 2 ? -56 : -58) + " " + z + " minecraft:cyan_wall_banner[facing=east]");
            }
        });
        t.add("adornos", 2500, () -> {
            // pinos con faroles, pilares de hielo y guirnaldas de luces
            for (int[] p : new int[][]{{-12, 11}, {12, 11}, {12, -11}, {-12, -11}, {13, 0}}) {
                t.cmd("place feature minecraft:spruce " + p[0] + " -60 " + p[1]);
            }
            for (int[] p : new int[][]{{8, 8}, {-8, 8}, {8, -8}, {-8, -8}}) {
                t.cmd("fill " + p[0] + " -60 " + p[1] + " " + p[0] + " -57 " + p[1] + " minecraft:packed_ice");
                t.cmd("setblock " + p[0] + " -56 " + p[1] + " minecraft:sea_lantern");
            }
            Random r = new Random(5);
            for (int i = 0; i < 60; i++) {
                int x = r.nextInt(29) - 14, z = r.nextInt(29) - 14;
                if (Math.hypot(x, z) > 8 && Math.abs(x) > 2 && Math.abs(z) > 2) {
                    t.cmd("setblock " + x + " -60 " + z + " minecraft:snow[layers=" + (1 + r.nextInt(2)) + "] keep");
                }
            }
        });
        t.add("sin cosas tiradas", 1500, () -> t.cmd("kill @e[type=item]"));
    }

    private static final double[][] NADA = {};

    static void grabar(ClientTest.Script script) {
        t = script;
        VideoCapas.preparar(t);
        arena();
        abre();
        presenta();
        juego();
        cierra();
        t.add("fin", 800, () -> {
            limpiar();
            Protagonista.soltar();
        });
    }

    // ------------------------------------------------------------------ equipos completos

    private static void rojos(double z, boolean conYo) {
        if (conYo) {
            yo(s(0.5, z), 180F, ROJO, true);
        }
        act("Rafa", s(-1.6, z + 0.7), 180F, ROJO, true);
        act("R1", s(2.6, z + 0.8), 180F, ROJO, true);
        act("R2", s(-3.6, z + 1.8), 180F, ROJO, true);
        act("R3", s(4.6, z + 1.9), 180F, ROJO, true);
    }

    private static void azules(double z) {
        act("Odette", s(0.6, z), 0F, AZUL, true);
        act("B1", s(-1.6, z - 0.6), 0F, AZUL, true);
        act("B2", s(2.8, z - 0.7), 0F, AZUL, true);
        act("B3", s(-3.8, z - 1.7), 0F, AZUL, true);
        act("B4", s(4.8, z - 1.8), 0F, AZUL, true);
    }

    private static final String[][] TODOS = {{YO, "Odette"}, {"Rafa", "B1"}, {"R1", "B2"}, {"R2", "B3"}, {"R3", "B4"}, {"Odette", YO}, {"B1", "Rafa"},
            {"B2", "R1"}, {"B3", "R2"}, {"B4", "R3"}};

    /** Los dos equipos salen corriendo de sus bases y se quedan peleando de lado a lado. */
    private static void choque(Toma tm, float desde, double cerca) {
        String[] r = {YO, "Rafa", "R1", "R2", "R3"}, b = {"Odette", "B1", "B2", "B3", "B4"};
        double[] x = {0.5, -1.7, 2.8, -4.0, 5.0};
        for (int i = 0; i < 5; i++) {
            int q = i;
            tm.en(desde + i * 0.07F, () -> {
                double l = q % 2 == 0 ? 1 : -1, z = cerca + (q % 3) * 0.9;
                pasos(r[q], 5.6F, s(x[q], z), s(x[q] + 1.1 * l, z + 0.3), s(x[q] - 0.8 * l, z), s(x[q] + 0.9 * l, z + 0.4), s(x[q], z));
                pasos(b[q], 5.6F, s(x[q], -z), s(x[q] - 1.1 * l, -z - 0.3), s(x[q] + 0.9 * l, -z), s(x[q] - 0.7 * l, -z - 0.4), s(x[q], -z));
            });
        }
    }

    // ------------------------------------------------------------------ C-01 a C-04: el gancho y la guerra

    private static void abre() {
        // C-01 · LA BOLA: la cámara viaja pegada a una bola de nieve, de P1 al otro equipo, y revienta. B: la bola viene hacia la cámara
        ab("C-01", k -> {
            lente = false;
            rojos(9.0, true);
            azules(-8.5);
        }, 2200, k -> {
            Vec3 a = v(0.72, -58.62, 7.9), b = v(0.6, -58.75, -8.0);
            Figura[] f = new Figura[1];
            double sale = 0.75, llega = 2.75;
            Camara base = k == 0
                    ? cam(new double[][]{g(sale, 0.7), g(llega, 1.8)}, c(0, 1.9, -58.0, 11.4, 0.4, -58.7, 4, 62, -4), c(0.7, 1.5, -58.2, 10.6, 0.5, -58.7, 3, 58, 0),
                            c(1.15, 1.05, -58.35, 6.6, 0.6, -58.7, -4, 88, 10), c(1.9, 0.35, -58.45, 0.9, 0.6, -58.7, -8, 92, -12),
                            c(2.6, 0.75, -58.5, -4.6, 0.6, -58.75, -8.5, 80, 4), c(2.85, 0.7, -58.5, -5.2, 0.6, -58.75, -8.5, 62, 0),
                            c(4.0, 1.0, -58.3, -4.9, 0.6, -58.9, -8.5, 58, 0))
                    : cam(new double[][]{g(sale, 0.8), g(llega, 2.2)}, c(0, 0.62, -58.75, 5.4, 0.55, -58.6, 9, 48, 0), c(0.7, 0.6, -58.75, 5.2, 0.55, -58.6, 9, 40, 0),
                            c(1.2, 0.5, -58.6, 1.4, 0.6, -58.62, 9, 78, -10), c(2.2, 0.62, -58.6, -5.4, 0.6, -58.62, 9, 88, 9), c(2.75, 0.62, -58.62, -6.8, 0.6, -58.62, 9, 74, 0),
                            c(4.0, 0.62, -58.62, -6.9, 0.6, -58.62, 9, 66, 0));
            Camara conBola = seg -> {
                double u = (seg - sale) / (llega - sale);
                if (u >= 0 && u < 1) {
                    if (f[0] == null) {
                        f[0] = figura(Items.SNOWBALL, a, 0.62F, true);
                        f[0].nace = 0;
                    }
                    Vec3 fin = k == 0 ? b : v(0.62, -58.62, -6.35);
                    f[0].pos = a.lerp(fin, u);
                } else if (f[0] != null) {
                    f[0].viva = false;
                }
                return base.en(seg);
            };
            Toma tm = toma("C-01", k, 4.0F, conBola);
            tm.en(0F, () -> {
                papel(YO).mirar(a("Odette"));
                mirarYa("Odette", YO);
            });
            tm.en((float) sale, () -> Prueba.sv(sp -> {
                chispas(sp.serverLevel(), ParticleTypes.POOF, a, 10, 0.1, 0.08);
                suena(sp.serverLevel(), a, ModRegistry.LANZANIEVES_DISPARA.get(), 1.6F, 0.8F);
            }));
            for (int i = 0; i < 16; i++) {
                double u = i / 16.0;
                tm.en((float) (sale + 0.05 + u * (llega - sale)), () -> Prueba.sv(sp -> {
                    Vec3 q = a.lerp(b, u);
                    chispas(sp.serverLevel(), polvo(COLOR[ROJO], 1.0F), q, 3, 0.05, 0);
                    chispas(sp.serverLevel(), ParticleTypes.SNOWFLAKE, q, 2, 0.05, 0.02);
                }));
            }
            tm.en((float) llega, () -> {
                lente = k == 1;
                reventar(k == 0 ? b.add(0, 0, 0.4) : v(0.62, -58.62, -5.6), k == 0 ? COLOR[ROJO] : 0xFFFFFF, 3.2F);
                if (k == 0) {
                    golpeado("Odette");
                    VideoCapas.ACTORES.get("Odette").cortar().gesto(Gestos.SORPRESA);
                }
            });
            pelea(tm, 1.0F, 3.8F, new String[][]{{"Rafa", "B1"}, {"R1", "B2"}, {"B1", "Rafa"}, {"B2", "R1"}, {"B3", "R2"}, {"R3", "B4"}});
            return tm;
        });

        // C-02 · EL CHOQUE: los dos equipos salen corriendo y se encuentran al centro. A: persiguiendo a P1 por detrás; B: desde arriba (dron)
        ab("C-02", k -> {
            rojos(12.0, true);
            azules(-11.5);
        }, 2200, k -> {
            Toma tm = toma("C-02", k, 6.5F, k == 0
                    ? cam(new double[][]{g(2.4, 0.8), g(3.6, 0.8), g(4.8, 0.8)}, c(0, 1.6, -59.2, 15.2, 0.5, -58.4, 4, 70, 0), c(1.0, 1.4, -58.9, 11.6, 0.5, -58.6, 0, 82, 5),
                            c(2.2, 2.2, -58.0, 8.0, 0.4, -58.9, -3, 72, -5), c(4.2, -0.9, -57.8, 7.4, 0.6, -59.0, -4, 64, 4), c(6.5, -1.9, -57.2, 7.0, 0.8, -59.2, -4, 56, 0))
                    : cam(new double[][]{g(2.2, 0.6), g(3.9, 0.6)}, c(0, 0.5, -43.5, 0.6, 0.5, -60, 0, 74, 0), c(2.0, 0.5, -50.0, 0.6, 0.5, -60, 0, 68, 14),
                            c(4.5, 0.5, -51.6, 0.6, 0.5, -60, 0, 66, 34), c(6.5, 0.5, -46.0, 0.6, 0.5, -60, 0, 74, 52)));
            choque(tm, 0.15F, 3.6);
            pelea(tm, 0.9F, 6.3F, TODOS);
            return tm;
        });

        // C-03 · PRIMERA PERSONA: el lanzanieves en la mano, corriendo entre los muritos y disparándole a los azules
        ab("C-03", k -> {
            yo(s(0.5, 9.5), 180F, ROJO, true);
            act("Rafa", s(-2.6, 7.5), 180F, ROJO, true);
            act("R1", s(3.6, 7.2), 180F, ROJO, true);
            azules(-6.5);
        }, 2200, k -> {
            double l = k == 0 ? 1 : -1;
            float[] tiros = {0.7F, 0.82F, 0.94F, 1.9F, 2.02F, 2.14F, 2.26F, 3.3F, 3.42F, 3.54F, 4.2F, 4.32F, 4.44F, 4.56F};
            double[][] gs = new double[tiros.length][];
            for (int i = 0; i < tiros.length; i++) {
                gs[i] = g(tiros[i], 0.32);
            }
            Camara cm = cam(gs, c(0, 0.5, -58.38, 9.6, 0.5, -58.9, -6, 78, 0), c(1.0, 0.5 + 1.8 * l, -58.3, 6.6, 0.4, -58.8, -6.5, 84, 3 * l),
                    c(1.8, 0.5 + 2.6 * l, -58.42, 4.6, -1.6, -58.8, -7.0, 80, 0), c(3.0, 0.5 - 0.8 * l, -58.28, 2.8, 2.8, -58.8, -7.0, 84, -4 * l),
                    c(4.0, 0.5 - 1.6 * l, -58.4, 0.9, 0.6, -58.8, -6.5, 76, 0), c(5.0, 0.5, -58.38, 0.2, 0.6, -58.7, -6.5, 66, 0));
            Toma tm = new Toma("C-03" + (k == 0 ? "A" : "B"), 5.0F, cm).primeraPersona();
            String[] blanco = {"Odette", "Odette", "Odette", "B1", "B1", "B3", "B1", "B2", "B2", "B4", "Odette", "Odette", "B1", "Odette"};
            for (int i = 0; i < tiros.length; i++) {
                int q = i;
                tm.en(tiros[i], () -> {
                    Entity e = ent(blanco[q]);
                    Vista vi = cm.en(tiros[q]);
                    if (e != null) {
                        Vec3 d = vi.mira().subtract(vi.ojo()).normalize(), der = v(-d.z, 0, d.x);
                        lanza(vi.ojo().add(d.scale(1.3)).add(der.scale(0.34)).add(0, -0.3, 0), e.position().add(0, 1.2, 0), 1.7, ROJO, null);
                    }
                });
            }
            tm.en(0.1F, () -> {
                for (String b : new String[]{"Odette", "B1", "B2", "B3", "B4"}) {
                    Vec3 p = ent(b).position();
                    pasos(b, 3.4F, p.add(1.4, 0, 1.2), p.add(-1.0, 0, 2.0), p.add(1.0, 0, 2.6), p.add(-0.6, 0, 2.2));
                }
            });
            // los tiros de ellos pasan cerca de la cámara (sin pegarle)
            for (int i = 0; i < 16; i++) {
                String de = new String[]{"Odette", "B1", "B2", "B3", "B4"}[i % 5];
                double dx = (i % 2 == 0 ? 1 : -1) * (0.9 + (i % 3) * 0.4);
                float cu = 0.5F + i * 0.27F;
                tm.en(cu, () -> tiro(de, cm.en(cu).ojo().add(dx, 0.1, 0), 1.35, null));
            }
            pelea(tm, 0.5F, 4.8F, new String[][]{{"Rafa", "B3"}, {"R1", "B4"}});
            return tm;
        });

        // C-04 · EN MEDIO DEL FUEGO: la cámara cruza la arena entre los dos equipos mientras los tiros le pasan por los lados; al fondo entra el
        // tercer equipo (escarcha)
        ab("C-04", k -> {
            rojos(5.2, true);
            azules(-4.8);
            act("F0", s(-11.5, 0.5), -90F, HIELO, true);
            act("F1", s(-12.2, -0.9), -90F, HIELO, true);
            act("F2", s(-12.2, 1.9), -90F, HIELO, true);
        }, 2200, k -> {
            Toma tm = toma("C-04", k, 6.0F, k == 0
                    ? cam(new double[][]{g(1.2, 0.7), g(2.1, 0.7), g(3.0, 0.7), g(4.6, 1.2)}, c(0, 11.5, -57.6, 0.5, -4, -58.8, 0.5, 76, 0), c(1.5, 6.5, -58.6, 0.9, -5, -58.7, 0.4, 86, -9),
                            c(3.0, 1.6, -58.7, 0.0, -8, -58.8, 0.5, 86, 9), c(4.2, -2.2, -58.9, 0.5, -11, -58.7, 0.5, 74, 0), c(6.0, -3.2, -59.1, 0.5, -11, -58.6, 0.5, 58, 0))
                    : cam(new double[][]{g(1.4, 0.7), g(2.8, 0.7), g(4.4, 1.0)}, c(0, 6.0, -58.9, -1.5, 0.5, -58.8, 5.2, 72, 0), c(1.6, 2.4, -58.7, -0.2, 0.3, -58.7, 5.2, 80, 8),
                            c(2.2, 1.2, -58.6, 0.4, -0.2, -58.7, -4.8, 86, -8), c(3.8, -0.6, -58.7, 0.8, 0.4, -58.7, -4.8, 74, 0), c(4.3, -1.4, -58.8, 0.5, -11, -58.7, 0.5, 78, 6),
                            c(6.0, -2.6, -58.9, 0.5, -11, -58.6, 0.5, 58, 0)));
            pelea(tm, 0.3F, 5.8F, TODOS);
            tm.en(2.9F, () -> {
                pasos("F0", 4.6F, s(-6.4, 0.5));
                pasos("F1", 4.6F, s(-7.6, -1.0));
                pasos("F2", 4.6F, s(-7.6, 2.0));
                aro(s(-11.0, 0.5), COLOR[HIELO]);
            });
            pelea(tm, 4.0F, 5.9F, new String[][]{{"F0", "Rafa"}, {"F1", "B1"}, {"F2", "R2"}});
            return tm;
        });
    }

    // ------------------------------------------------------------------ C-05 a C-10: las capas y los equipos

    private static void presenta() {
        // C-05 · MIRA ESTA CAPA, MIRA ESTA OTRA: P1 de espaldas y la capa cambia con cada golpe (1.0, 2.0, 3.0 y 4.0 s)
        ab("C-05", k -> yo(s(0.5, 0.5), 180F, -1, false), 1800, k -> {
            double[][] gs = {g(1, 1.3), g(2, 1.3), g(3, 1.3), g(4, 1.8)};
            Camara cm;
            if (k == 0) {
                cm = cam(gs, c(0, 0.5, -58.9, 4.4, 0.5, -58.85, 0.5, 58, 0), c(0.95, 0.5, -58.9, 3.6, 0.5, -58.85, 0.5, 50, 0), c(1.1, 0.0, -58.9, 4.1, 0.5, -58.6, 0.5, 58, 6),
                        c(1.95, -0.2, -58.9, 3.3, 0.5, -58.85, 0.5, 50, 4), c(2.1, 1.2, -58.7, 4.0, 0.5, -58.6, 0.5, 58, -6), c(2.95, 1.4, -58.7, 3.2, 0.5, -58.85, 0.5, 50, -4),
                        c(3.1, 0.3, -59.2, 4.1, 0.5, -58.6, 0.5, 58, 3), c(3.95, 0.4, -59.3, 3.1, 0.5, -58.75, 0.5, 50, 0), c(4.15, 0.5, -58.9, 3.9, 0.5, -58.6, 0.5, 56, 0),
                        c(6.0, 0.5, -58.6, 4.6, 0.5, -58.8, 0.5, 58, 0));
            } else {
                // una vuelta completa alrededor de él en cada cambio
                cm = seg -> {
                    double n = Math.min(4, Math.floor(seg)), q = seg - n, giro = 0;
                    if (seg < 4.2) {
                        double u = q < 0.18 ? (q + 0.27) / 0.45 : q > 0.73 && seg < 4 ? (q - 0.73) / 0.45 : q < 0.18 ? 1 : q > 0.18 && q <= 0.73 ? 1 : 1;
                        double e = u * u * (3 - 2 * u);
                        giro = q > 0.73 && seg < 4 || q < 0.18 && n > 0 ? e * Math.PI * 2 : 0;
                    }
                    double r = 3.5 - 0.12 * q;
                    return poner(seg, gs, v(0.5 + Math.sin(giro) * r, -58.8, 0.5 + Math.cos(giro) * r), v(0.5, -58.85, 0.5), 52 + (giro > 0 ? 14 * Math.sin(giro / 2) : 0), 0);
                };
            }
            Toma tm = toma("C-05", k, 6.0F, cm);
            for (int i = 0; i < 4; i++) {
                int q = i;
                tm.en(1.0F + i, () -> {
                    VideoCapas.capaJugador(CAPA[q]);
                    aro(s(0.5, 0.5), COLOR[q], true);
                    Protagonista.get().saltar();
                });
            }
            tm.en(0.1F, () -> Protagonista.get().mirar(v(0.5, -57.8, -12)));
            tm.en(4.9F, () -> Protagonista.get().gesto(Gestos.FESTEJAR));
            return tm;
        });

        // C-06 · LOS ZORROS (rojo): el ataque sorpresa, salen de atrás del muro de nieve con zorros y disparando a la cámara. B: por detrás
        ab("C-06", k -> {
            t.cmd("fill -3 -60 7 4 -59 7 minecraft:snow_block");
            t.cmd("fill -3 -58 7 4 -58 7 minecraft:red_carpet");
            yo(s(0.5, 9.4), 180F, ROJO, true);
            act("Rafa", s(-1.3, 9.8), 180F, ROJO, true).agacharse(true);
            act("R1", s(2.3, 9.8), 180F, ROJO, true).agacharse(true);
            for (int i = 0; i < 4; i++) {
                VideoCapas.zorro(t, s(-4.2 + (i % 2) * 9.4, 8.6 + (i / 2) * 1.2), 180F, false, false);
            }
        }, 2200, k -> {
            Toma tm = toma("C-06", k, 5.0F, k == 0
                    ? cam(new double[][]{g(1.0, 1.4), g(2.6, 0.7), g(3.3, 0.7)}, c(0, 0.5, -59.2, 3.6, 0.5, -58.4, 8, 44, 0), c(0.95, 0.5, -59.2, 3.2, 0.5, -58.2, 8, 40, 0),
                            c(1.3, 0.5, -59.2, 2.0, 0.5, -58.0, 8, 66, 4), c(2.6, 0.8, -59.1, -1.4, 0.5, -58.6, 5, 62, -4), c(5.0, 0.5, -59.0, -1.0, 0.5, -58.8, 3, 50, 0))
                    : cam(new double[][]{g(1.0, 1.4), g(2.4, 0.7)}, c(0, 1.6, -58.5, 13.2, 0.5, -58.9, 6, 56, 0), c(0.95, 1.4, -58.6, 12.6, 0.5, -58.8, 6, 52, 0),
                            c(2.2, 0.3, -58.5, 7.4, 0.5, -58.9, -2, 76, 6), c(5.0, -0.3, -58.8, 5.6, 0.5, -58.9, -4, 60, 0)));
            tm.en(0.02F, () -> Protagonista.get().agacharse(true).mirar(v(0.5, -58.6, -6)));
            tm.en(1.0F, () -> {
                t.cmd("fill -3 -60 7 4 -58 7 minecraft:air");
                for (int x = -3; x <= 4; x++) {
                    reventar(v(x + 0.5, -59.2, 7.4), 0xFFFFFF, 1.2F);
                }
                Prueba.sv(sp -> suena(sp.serverLevel(), s(0.5, 7), SoundEvents.FOX_SCREECH, 1.2F, 1.1F));
                Protagonista.get().agacharse(false).ir(s(0.5, 3.2), 5F);
                VideoCapas.ACTORES.get("Rafa").agacharse(false).mirar(v(-1.0, -58.6, -6)).ir(s(-1.0, 4.2), 5F);
                VideoCapas.ACTORES.get("R1").agacharse(false).mirar(v(2.0, -58.6, -6)).ir(s(2.0, 4.2), 5F);
                VideoCapas.etiquetadas("capas", (i, en) -> VideoCapas.SIGUEN.add(new VideoCapas.Sigue(en.getUUID(), s(-2.4 + i * 1.9, 1.6 + (i % 2)), true, 1.7)));
            });
            for (int i = 0; i < 15; i++) {
                String de = new String[]{YO, "Rafa", "R1"}[i % 3];
                double dx = new double[]{1.5, -1.8, 2.6, -1.2, 1.9}[i % 5], dy = 0.5 + (i % 4) * 0.35;
                tm.en(1.5F + i * 0.2F, () -> tiro(de, v(0.5 + dx, -59.2 + dy, -4), 1.2, null));
            }
            return tm;
        });

        // C-07 · LOS ALLAYS (azul): Odette dispara girando, con allays dando vueltas y luces; muy rápido y ligero
        ab("C-07", k -> {
            yo(s(0.5, 14.8), 180F, ROJO, false);
            act("Odette", s(0.5, -1.0), 0F, AZUL, true);
            act("B1", s(-1.6, -3.6), 0F, AZUL, true);
            act("B2", s(2.6, -3.6), 0F, AZUL, true);
            VideoCapas.centroVueltas = s(0.5, -1.0);
            for (int i = 0; i < 7; i++) {
                t.cmd("summon minecraft:allay 0.5 -57 " + (-1.0 + i * 0.3) + " {NoAI:1b,Tags:[\"vuelta\"],PersistenceRequired:1b}");
            }
            VideoCapas.etiquetadas("vuelta", (i, en) -> VideoCapas.VUELTAS.add(new VideoCapas.Vuelta(en.getUUID(), 1.7 + (i % 3) * 0.45, 0.9 + (i % 4) * 0.5,
                    i % 2 == 0 ? 0.42 : -0.36, i * 0.9)));
        }, 2200, k -> {
            double[][] gs = {g(1.2, 0.9), g(2.4, 0.9), g(3.6, 1.2)};
            Camara cm = k == 0 ? seg -> {
                double an = 0.95 * Math.sin(seg * 1.5 - 1.2), r = 4.3 - seg * 0.26;
                return poner(seg, gs, v(0.5 + Math.sin(an) * r, -59.0 + seg * 0.12, -1 + Math.cos(an) * r), v(0.5, -58.7, -1), 62 - seg, 7 * Math.sin(seg * 1.6));
            } : cam(gs, c(0, 0.5, -59.5, 3.6, 0.5, -57.2, -1, 66, 0), c(1.2, 0.5, -59.3, 2.4, 0.5, -58.2, -1, 60, -5), c(3.4, 1.2, -58.7, 1.9, 0.5, -58.5, -1, 54, 5),
                    c(5.0, 0.4, -58.5, 2.6, 0.5, -58.5, -1, 58, 0));
            Toma tm = toma("C-07", k, 5.0F, cm);
            tm.en(0.1F, () -> {
                VideoCapas.ACTORES.get("Odette").mirar(v(0.8, -58.2, 9)).esperar(0.9F).saltar().mirar(v(4, -58.0, 8)).esperar(0.7F).saltar().mirar(v(-3, -58.0, 8)).esperar(0.6F)
                        .mirarCamara();
                VideoCapas.ACTORES.get("B1").mirar(v(-3.5, -58.2, 9));
                VideoCapas.ACTORES.get("B2").mirar(v(4.5, -58.2, 9));
            });
            for (int i = 0; i < 18; i++) {
                float cu = 0.8F + i * 0.2F;
                String de = new String[]{"Odette", "Odette", "B1", "B2"}[i % 4];
                Vec3 a = de.equals("Odette") ? cu < 1.6 ? v(1.6, -58.0, 9) : cu < 2.6 ? v(4, -57.8, 8) : v(-3, -57.8, 8) : de.equals("B1") ? v(-3.5, -58.2, 9) : v(4.5, -58.2, 9);
                tm.en(cu, () -> tiro(de, a, 1.3, null));
            }
            tm.en(3.6F, () -> aro(s(0.5, -1.0), COLOR[AZUL]));
            return tm;
        });

        // C-08 · LOS ESCARCHA (turquesa): de noche con aurora, avanzan despacio en fila sin que los paren los tiros
        ab("C-08", k -> {
            t.cmd("time set 14000");
            yo(s(0.5, 14.8), 180F, ROJO, false);
            act("F0", s(0.5, -8.0), 0F, HIELO, true);
            act("F1", s(-1.5, -8.8), 0F, HIELO, true);
            act("F2", s(2.5, -8.8), 0F, HIELO, true);
            act("F3", s(-3.3, -9.8), 0F, HIELO, true);
            act("F4", s(4.3, -9.8), 0F, HIELO, true);
        }, 2200, k -> {
            Toma tm = toma("C-08", k, 5.5F, k == 0
                    ? cam(new double[][]{g(1.0, 0.8), g(2.0, 0.8), g(3.0, 0.8), g(4.2, 1.5)}, c(0, 0.5, -59.6, -3.2, 0.5, -58.2, -9, 46, 0), c(2.6, 0.7, -59.55, -0.4, 0.5, -58.3, -7, 54, -3),
                            c(4.1, 0.5, -59.5, 1.2, 0.5, -58.4, -4, 58, 0), c(4.35, 0.5, -59.4, 0.4, 0.5, -58.4, -4, 74, 3), c(5.5, 0.5, -59.4, 0.0, 0.5, -58.4, -3.4, 62, 0))
                    : cam(new double[][]{g(1.4, 0.8), g(2.8, 0.8), g(4.2, 1.5)}, c(0, 3.4, -58.9, -11.4, 0.5, -58.8, -8, 60, 0), c(2.6, 1.4, -58.5, -10.4, 0.5, -58.8, -4, 60, 4),
                            c(5.5, 0.5, -58.0, -8.0, 0.5, -58.8, 0, 66, 0)));
            tm.en(0.05F, () -> {
                double[] x = {0.5, -1.5, 2.5, -3.3, 4.3}, z = {-3.4, -4.2, -4.2, -5.2, -5.2};
                for (int i = 0; i < 5; i++) {
                    VideoCapas.ACTORES.get("F" + i).mirar(v(x[i], -58.4, 12)).ir(s(x[i], z[i]), 1.15F);
                }
            });
            // les pegan y no se detienen
            for (int i = 0; i < 16; i++) {
                double x = new double[]{0.5, -1.5, 2.5, -3.3, 4.3}[i % 5];
                int eq = i % 2;
                double lado = i % 2 == 0 ? 1.8 : -1.8;
                tm.en(0.5F + i * 0.21F, () -> lanza(v(x + lado, -57.8, 9), v(x, -58.8, -6), 1.5, eq, null));
            }
            tm.en(4.2F, () -> {
                aro(s(0.5, -3.6), COLOR[HIELO]);
                for (int i = 0; i < 5; i++) {
                    double dx = -2 + i;
                    String de = "F" + i;
                    tiro(de, v(0.5 + dx * 1.6, -58.6 + (i % 2) * 0.5, 9), 1.2, null);
                }
            });
            return tm;
        });

        // C-09 · ELIGE TU EQUIPO: tres columnas de luz; P1 voltea a cada una (látigos de cámara) y corre a la roja: le aparece la capa
        ab("C-09", k -> {
            coberturas(false);
            yo(s(0.5, 4.0), 180F, -1, false);
            Vec3[] p = {s(-4.0, -3.0), s(0.5, -5.0), s(5.0, -3.0)};
            String[] lana = {"red", "light_blue", "cyan"};
            for (int i = 0; i < 3; i++) {
                COLUMNAS.add(new Object[]{p[i], COLOR[i]});
                act("G" + i, p[i], 0F, i, true);
            }
        }, 2200, k -> {
            Toma tm = toma("C-09", k, 6.5F, k == 0
                    ? cam(new double[][]{g(0.75, 0.5), g(1.65, 0.5), g(2.55, 0.5), g(4.6, 1.8)}, c(0, 1.3, -58.0, 7.0, -3.4, -58.7, -3, 56, 0), c(0.9, 1.3, -58.0, 6.8, -3.6, -58.7, -3, 52, 0),
                            c(1.1, 1.2, -58.0, 6.8, 0.3, -58.7, -5, 60, 5), c(1.8, 1.2, -58.0, 6.6, 0.4, -58.7, -5, 52, 0), c(2.0, 1.1, -58.0, 6.6, 4.6, -58.7, -3, 60, 5),
                            c(2.8, 1.0, -58.0, 6.5, 4.8, -58.7, -3, 52, 0), c(3.1, 1.0, -58.2, 6.5, 0.0, -58.8, 1, 64, -6), c(4.5, -1.2, -58.4, 3.2, -3.4, -58.8, -1.6, 66, 0),
                            c(4.8, -1.6, -58.5, 2.2, -3.4, -58.8, -1.4, 58, 0), c(6.5, -2.4, -58.6, 1.7, -3.4, -58.85, -1.4, 50, 0))
                    : cam(new double[][]{g(4.6, 1.8)}, c(0, 0.5, -58.7, 1.2, 0.5, -58.5, 4, 58, 0), c(2.8, 0.5, -58.7, 1.6, 0.5, -58.5, 4, 46, 0), c(3.3, 0.6, -58.8, 0.6, 0.2, -58.6, 3, 64, 4),
                            c(4.6, -0.9, -58.9, -3.9, -3.2, -58.7, -1.4, 66, 0), c(6.5, -1.3, -58.9, -3.7, -3.3, -58.7, -1.4, 58, 0)));
            tm.en(0.02F, () -> Protagonista.get().volteo(400).mirar(v(-4, -58.6, -3)).esperar(0.95F).mirar(v(0.5, -58.6, -5)).esperar(0.85F).mirar(v(5, -58.6, -3))
                    .esperar(0.8F).mirar(v(-4, -58.6, -3)).esperar(0.15F).correr(s(-3.4, -1.4)));
            for (int i = 0; i < 3; i++) {
                int q = i;
                tm.en(0.65F + i * 0.9F, () -> {
                    VideoCapas.ACTORES.get("G" + q).gesto(q == 1 ? Gestos.SALUDAR : Gestos.FESTEJAR).saltar();
                    aro(new Vec3[]{s(-4.0, -3.0), s(0.5, -5.0), s(5.0, -3.0)}[q], COLOR[q]);
                });
            }
            tm.en(4.6F, () -> {
                VideoCapas.capaJugador(CAPA[ROJO]);
                aro(s(-3.4, -1.4), COLOR[ROJO]);
                Protagonista.get().cortar();
                if (k == 0) {
                    Protagonista.get().mirar(v(-3.4, -58.4, -12)).gesto(Gestos.FESTEJAR);
                } else {
                    Protagonista.get().mirarCamara().gesto(Gestos.FESTEJAR);
                }
            });
            return tm;
        });

        // C-10 · YA NO LO PUEDES CAMBIAR: corre a la puerta azul y se le cierra en la cara (hielo). B: visto desde adentro: la puerta tapa la cámara
        ab("C-10", k -> {
            t.cmd("fill -7 -60 -6 7 -55 -6 minecraft:packed_ice");
            t.cmd("fill -7 -54 -6 7 -54 -6 minecraft:blue_ice");
            t.cmd("fill -1 -60 -6 1 -57 -6 minecraft:air");
            t.cmd("fill -2 -60 -6 -2 -56 -6 minecraft:light_blue_concrete");
            t.cmd("fill 2 -60 -6 2 -56 -6 minecraft:light_blue_concrete");
            t.cmd("fill -1 -56 -6 1 -56 -6 minecraft:sea_lantern");
            yo(s(0.5, 4.0), 180F, ROJO, false);
        }, 2200, k -> {
            Toma tm = toma("C-10", k, 5.0F, k == 0
                    ? cam(new double[][]{g(1.45, 1.2), g(1.6, 1.2), g(1.75, 2.0)}, c(0, 0.9, -58.1, 7.4, 0.5, -58.6, -2, 62, 0), c(1.0, 2.0, -57.8, 4.6, 0.6, -58.7, -6, 68, 3), c(1.4, 2.0, -57.9, 1.8, 0.5, -58.7, -6, 68, 3),
                            c(1.9, 1.0, -58.8, 0.6, 0.5, -58.6, -6, 60, 0), c(3.0, 0.6, -58.7, -0.9, 0.5, -58.6, -4.4, 54, 0), c(5.0, 0.5, -58.6, -1.4, 0.5, -58.55, -4.4, 46, 0))
                    : cam(new double[][]{g(1.45, 1.2), g(1.6, 1.2), g(1.75, 2.2)}, c(0, 0.5, -58.8, -10.0, 0.5, -58.6, 4, 52, 0), c(1.5, 0.5, -58.8, -8.4, 0.5, -58.6, 0, 60, 0),
                            c(2.2, 0.5, -58.8, -7.4, 0.5, -58.7, -5, 62, 0), c(5.0, 0.5, -58.8, -7.0, 0.5, -58.7, -5, 58, 0)));
            tm.en(0.1F, () -> Protagonista.get().correr(s(0.5, -4.3)));
            for (int y = 0; y < 4; y++) {
                int q = y;
                tm.en(1.4F + y * 0.12F, () -> {
                    t.cmd("fill -1 " + (-57 - q) + " -6 1 " + (-57 - q) + " -6 minecraft:blue_ice");
                    reventar(v(0.5, -56.6 - q, -5.2), COLOR[AZUL], 1.4F);
                    t.cmd("playsound minecraft:block.anvil.land block @a 0.5 -59 -6 0.6 " + (0.7 + q * 0.1));
                });
            }
            tm.en(2.3F, () -> Protagonista.get().cortar().mirarCamara().esperar(0.4F).gesto(Gestos.ENCOGERSE));
            return tm;
        });
    }

    // ------------------------------------------------------------------ C-11 a C-15: cómo se juega

    private static void rompe(Figura f, int color, float fuerza) {
        Vec3 q = f.pos;
        f.viva = false;
        Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            chispas(l, polvo(color, 2.0F), q, (int) (34 * fuerza), 0.45 * fuerza, 0);
            chispas(l, ParticleTypes.END_ROD, q, (int) (22 * fuerza), 0.1, 0.16 * fuerza);
            chispas(l, ParticleTypes.POOF, q, 5, 0.2, 0.04);
            suena(l, q, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2F, fuerza > 1.5F ? 0.8F : 1.2F);
            suena(l, q, SoundEvents.GLASS_BREAK, 0.8F, 1.5F);
        });
    }

    private static void juego() {
        // C-11 · FIGURAS: P1 rompe un cuadro amarillo (+10, 1.1 s), un triángulo rojo (+25, 2.4 s) y el cristal de hielo (+100, 3.9 s)
        ab("C-11", k -> yo(s(0.5, 5.0), 180F, ROJO, true), 1800, k -> {
            Vec3 p1 = v(-1.5, -57.9, -1.0), p2 = v(2.6, -57.7, -1.6), p3 = v(0.5, -57.4, -2.6);
            Figura[] f = new Figura[3];
            Toma tm = toma("C-11", k, 5.5F, k == 0
                    ? cam(new double[][]{g(1.1, 1.0), g(2.4, 1.2), g(3.9, 2.2)}, c(0, 1.7, -58.0, 7.4, -1.2, -58.0, -1, 58, 0), c(1.2, 1.7, -58.0, 7.0, -1.4, -58.0, -1, 50, 0),
                            c(1.6, 0.0, -58.0, 7.2, 2.4, -57.9, -1.6, 58, -5), c(2.6, -0.2, -58.0, 6.9, 2.5, -57.9, -1.6, 50, 0), c(3.0, 1.4, -58.3, 7.0, 0.5, -57.7, -2.6, 58, 5),
                            c(3.85, 1.2, -58.2, 6.6, 0.5, -57.6, -2.6, 44, 0), c(4.2, 1.3, -58.2, 7.2, 0.5, -57.9, -2, 66, 0), c(5.5, 1.4, -58.1, 7.6, 0.5, -58.1, 2, 60, 0))
                    : cam(new double[][]{g(1.1, 1.0), g(2.4, 1.2), g(3.9, 2.2)}, c(0, -2.0, -57.8, -3.8, -0.4, -58.3, 5, 60, 0), c(1.3, -1.9, -57.8, -3.6, -0.2, -58.3, 5, 54, 0),
                            c(1.7, 3.0, -57.6, -4.4, 1.2, -58.3, 5, 62, 5), c(2.7, 2.9, -57.6, -4.2, 1.0, -58.3, 5, 54, 0), c(3.1, 0.6, -57.9, -5.6, 0.5, -57.8, 5, 60, 0),
                            c(3.85, 0.6, -57.9, -5.2, 0.5, -57.8, 5, 48, 0), c(4.2, 0.6, -57.9, -4.6, 0.5, -58.2, 5, 64, 0), c(5.5, 0.6, -58.2, -1.0, 0.5, -58.5, 5, 56, 0)));
            tm.en(0F, () -> {
                lente = true;
                f[0] = figura(Items.YELLOW_DYE, p1, 1.5F, false);
                f[1] = figura(Items.RED_DYE, p2, 1.6F, false);
                f[2] = figura(Items.LIGHT_BLUE_DYE, p3, 2.1F, false);
                Protagonista.get().volteo(400).mirar(p1).esperar(1.35F).mirar(p2).esperar(1.35F).mirar(p3).esperar(1.6F).mirarCamara().gesto(Gestos.FESTEJAR);
            });
            tm.en(0.85F, () -> tiro(YO, p1, 1.5, () -> rompe(f[0], 0xFFD028, 1F)));
            tm.en(2.13F, () -> tiro(YO, p2, 1.5, () -> rompe(f[1], 0xFF3A3A, 1.2F)));
            for (int i = 0; i < 3; i++) {
                int q = i;
                tm.en(3.3F + i * 0.12F, () -> tiro(YO, p3, 1.5, () -> {
                    if (q == 2) {
                        rompe(f[2], 0x8AE4FF, 2.2F);
                    }
                }));
            }
            tm.en(4.3F, () -> aro(s(0.5, 5.0), 0x8AE4FF));
            return tm;
        });

        // C-12 · LLUVIA DE FIGURAS: muchas figuras girando en el aire; la cámara pasa entre ellas y van reventando una tras otra
        ab("C-12", k -> {
            yo(s(0.5, 9.0), 180F, ROJO, true);
            act("Odette", s(-1.6, 9.4), 180F, AZUL, true);
            act("Rafa", s(2.6, 9.4), 180F, ROJO, true);
        }, 1800, k -> {
            Figura[] f = new Figura[14];
            Toma tm = toma("C-12", k, 5.0F, k == 0
                    ? cam(new double[][]{g(1.2, 0.5), g(1.9, 0.5), g(2.6, 0.5), g(3.3, 0.5), g(4.0, 1.5)}, c(0, 0.5, -57.8, 11.8, 0.5, -57.8, 0, 62, 0), c(1.0, 0.7, -57.6, 10.6, 0.5, -57.7, 0, 60, 0),
                            c(3.6, 0.3, -57.6, 2.6, 0.5, -57.6, -6, 80, 10), c(5.0, 0.5, -57.6, -0.4, 0.5, -57.5, -7, 64, 0))
                    : cam(new double[][]{g(1.2, 0.5), g(1.9, 0.5), g(2.6, 0.5), g(3.3, 0.5), g(4.0, 1.5)}, c(0, 0.5, -58.9, -11.0, 0.5, -57.8, 0, 58, 0), c(1.8, -1.2, -58.8, -6.6, 0.5, -57.8, 2, 64, 5), c(3.6, 0.6, -58.4, -2.5, 0.5, -57.8, 6, 66, -6),
                            c(5.0, 0.5, -58.4, 2.0, 0.5, -58.4, 9, 56, 0)));
            tm.en(0F, () -> {
                Random r = new Random(9);
                for (int i = 0; i < f.length; i++) {
                    boolean cr = i == f.length - 1;
                    Vec3 p = cr ? v(0.5, -57.2, -6.0) : v(0.5 + (i % 2 == 0 ? -1 : 1) * (0.9 + r.nextDouble() * 1.7), -58.6 + r.nextDouble() * 2.6, 4.6 - i * 0.75);
                    f[i] = figura(cr ? Items.LIGHT_BLUE_DYE : i % 3 == 1 ? Items.RED_DYE : Items.YELLOW_DYE, p, cr ? 2.6F : 1.1F, false);
                }
                papel(YO).mirar(v(0.5, -57.6, 0));
                papel("Odette").mirar(v(-0.5, -57.6, 0));
                papel("Rafa").mirar(v(1.5, -57.6, 0));
            });
            for (int i = 0; i < 14; i++) {
                int q = i;
                String de = new String[]{YO, "Odette", "Rafa"}[i % 3];
                tm.en(0.9F + i * 0.21F, () -> tiro(de, f[q].pos, 1.8,
                        () -> rompe(f[q], q == 13 ? 0x8AE4FF : q % 3 == 1 ? 0xFF3A3A : 0xFFD028, q == 13 ? 2.4F : 0.8F)));
            }
            return tm;
        });

        // C-13 · TU CLASE: el lanzanieves mejora tres veces: 1 tiro, luego 2, luego 3 y al final un abanico de 7
        ab("C-13", k -> yo(s(0.5, 1.5), 180F, ROJO, true), 1800, k -> {
            Toma tm = toma("C-13", k, 5.5F, k == 0
                    ? cam(new double[][]{g(1.2, 0.8), g(2.4, 1.0), g(3.6, 1.8)}, c(0, 0.0, -58.9, -2.6, 0.5, -58.6, 1.5, 48, 0), c(1.15, 0.1, -58.9, -2.4, 0.5, -58.6, 1.5, 44, 0),
                            c(1.4, 1.2, -58.8, -2.6, 0.5, -58.6, 1.5, 52, 5), c(2.35, 1.1, -58.8, -2.3, 0.5, -58.6, 1.5, 46, 3), c(2.6, -0.4, -59.2, -2.6, 0.5, -58.5, 1.5, 54, -5),
                            c(3.55, -0.2, -59.2, -2.3, 0.5, -58.5, 1.5, 48, 0), c(3.9, 0.5, -58.9, -4.2, 0.5, -58.6, 1.5, 70, 0), c(5.5, 0.5, -58.8, -4.8, 0.5, -58.6, 1.5, 60, 0))
                    : cam(new double[][]{g(1.2, 0.8), g(2.4, 1.0), g(3.6, 1.8)}, c(0, 2.2, -57.9, 4.2, 0.4, -58.7, -4, 60, 0), c(2.3, 1.7, -58.0, 4.0, 0.4, -58.7, -4, 56, 3),
                            c(3.5, 0.9, -57.8, 4.6, 0.5, -58.7, -5, 58, 0), c(4.0, 0.5, -57.3, 5.8, 0.5, -58.8, -5, 76, 0), c(5.5, 0.5, -57.0, 6.4, 0.5, -58.8, -5, 70, 0)));
            tm.en(0F, () -> Protagonista.get().mirar(v(0.5, -58.4, -12)));
            int[] cuantos = {1, 2, 3, 7};
            float[] cu = {0.25F, 1.5F, 2.7F, 3.9F};
            for (int i = 0; i < 4; i++) {
                int n = cuantos[i], col = i;
                if (i > 0) {
                    tm.en(cu[i] - 0.3F, () -> aro(s(0.5, 1.5), COLOR[ORO]));
                }
                for (int r = 0; r < (i == 3 ? 6 : 3); r++) {
                    tm.en(cu[i] + r * 0.24F, () -> {
                        for (int j = 0; j < n; j++) {
                            double an = (j - (n - 1) / 2.0) * (n == 7 ? 0.17 : 0.14);
                            tiro(YO, v(0.5 + Math.sin(an) * 13, -58.3, 1.5 - Math.cos(an) * 13), 1.2, null);
                        }
                    });
                }
            }
            return tm;
        });

        // C-14 · PIERDES LA MITAD: rodean a P1 y le llueven tiros; destello rojo en cada golpe, se le caen los puntos y queda agachado
        ab("C-14", k -> {
            yo(s(0.5, 0.5), 180F, ROJO, true);
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3 + 0.4;
                Actor x = act(i == 0 ? "Odette" : "H" + i, s(0.5 + Math.sin(a) * 6.0, 0.5 + Math.cos(a) * 6.0), 0F, i % 2 == 0 ? AZUL : HIELO, true);
                x.mirar(a(YO));
            }
        }, 2200, k -> {
            double[][] gs = {g(0.9, 0.8), g(1.3, 0.8), g(1.7, 0.9), g(2.1, 1.0), g(2.5, 1.1), g(2.9, 1.2), g(3.4, 2.4)};
            Toma tm = toma("C-14", k, 5.5F, k == 0 ? seg -> {
                double u = Math.min(1, seg / 3.4), an = Math.PI + u * u * 5.2 + Math.max(0, seg - 3.4) * 0.12, r = 3.8 - u * 0.6 + Math.max(0, seg - 3.4) * 0.25;
                return poner(seg, gs, v(0.5 + Math.sin(an) * r, -58.6 + (seg > 3.4 ? -(seg - 3.4) * 0.15 : 0), 0.5 + Math.cos(an) * r), v(0.5, -58.8, 0.5), 60 - u * 6, 10 * Math.sin(u * 6));
            } : cam(gs, c(0, 0.5, -58.6, -3.4, 0.5, -58.6, 0.5, 52, 0), c(3.3, 0.4, -58.7, -2.6, 0.5, -58.6, 0.5, 46, -6), c(3.8, 0.5, -57.0, -2.8, 0.5, -59.2, 0.5, 66, 0),
                    c(5.5, 0.5, -55.6, -2.6, 0.5, -59.4, 0.5, 62, 0)));
            String[] q = {"Odette", "H1", "H2", "H3", "H4", "H5"};
            for (int i = 0; i < 30; i++) {
                String de = q[(i * 5) % 6];
                double ex = ((i * 7) % 5 - 2) * 0.12, ey = ((i * 3) % 4) * 0.2;
                tm.en(0.5F + i * 0.095F, () -> tiro(de, s(0.5 + ex, 0.5).add(0, 0.8 + ey, 0), 1.5, null));
            }
            tm.en(0.05F, () -> Protagonista.get().volteo(400).mirar(a("Odette")).esperar(0.6F).mirar(a("H2")).esperar(0.6F).mirar(a("H4")).esperar(0.6F).mirar(a("H1")));
            tm.en(3.4F, () -> {
                golpeado(YO);
                reventar(v(0.5, -58.8, 0.5), COLOR[AZUL], 2.6F);
                Protagonista.get().cortar().mirarCamara().agacharse(true).gesto(Gestos.TRISTE);
                Prueba.sv(sp -> {
                    ServerLevel l = sp.serverLevel();
                    suena(l, s(0.5, 0.5), SoundEvents.PLAYER_HURT, 1F, 0.9F);
                    suena(l, s(0.5, 0.5), SoundEvents.TOTEM_USE, 0.35F, 1.6F);
                    // los puntos (chispas verdes y amarillas) salen volando
                    chispas(l, ParticleTypes.TOTEM_OF_UNDYING, v(0.5, -58.6, 0.5), 90, 0.25, 0.5);
                });
            });
            return tm;
        });

        // C-15 · LA CAPA EN MOVIMIENTO (también sirve en Java): P1 corre y salta por la arena con la cámara pegada a la capa
        ab("C-15", k -> yo(s(0.5, 11.0), 180F, ORO, false), 1800, k -> {
            Toma tm = toma("C-15", k, 5.0F, seg -> {
                Entity e = Protagonista.entidadJugador();
                float pt = Minecraft.getInstance().getFrameTime();
                Vec3 p = e.getPosition(pt);
                double u = Math.min(1, seg / 5.0);
                double an = k == 0 ? -0.35 + 0.7 * u : 0.5 + Math.PI * 0.95 * u * u, r = k == 0 ? 2.5 : 2.9;
                Vec3 ojo = v(p.x + Math.sin(an) * r, -58.9 + 0.35 * Math.sin(seg), p.z + Math.cos(an) * r);
                return poner(seg, NADA, ojo, v(p.x, -58.9 + (p.y + 60) * 0.5, p.z), 62, 5 * Math.sin(seg * 1.7));
            });
            tm.en(0.1F, () -> Protagonista.get().correrYSaltar(s(0.5, 2.0), 0.7F).correrYSaltar(s(0.5, -9.0), 0.8F).mirarCamara().gesto(Gestos.SALUDAR));
            return tm;
        });
    }

    // ------------------------------------------------------------------ C-16 a C-20: premios, equipo ganador y cierre

    private static void cierra() {
        // C-16 · VER LA TRANSMISIÓN: tres amigos frente a una pantalla gigante; a los 1.6 s empiezan a caer 8 regalos, uno por uno
        ab("C-16", k -> {
            t.cmd("time set 14000");
            t.cmd("fill -5 -60 -9 6 -52 -9 minecraft:black_concrete");
            t.cmd("fill -4 -59 -9 5 -53 -9 minecraft:purple_concrete");
            int[] ancho = {1, 2, 3, 4, 3, 2, 1};
            for (int y = 0; y < 7; y++) {
                // triángulo de "play"
                t.cmd("fill -1 " + (-59 + y) + " -9 " + (-2 + ancho[y]) + " " + (-59 + y) + " -9 " + "minecraft:sea_lantern");
            }
            coberturas(false);
            yo(s(0.5, 0.0), 180F, ROJO, false);
            act("Odette", s(-1.2, 0.4), 180F, AZUL, false);
            act("Rafa", s(2.2, 0.4), 180F, HIELO, false);
        }, 2200, k -> {
            Toma tm = toma("C-16", k, 5.5F, k == 0
                    ? cam(new double[][]{g(1.6, 1.2)}, c(0, 0.5, -58.6, 5.4, 0.5, -57.0, -9, 62, 0), c(1.5, 0.5, -58.7, 4.6, 0.5, -57.2, -9, 56, 0), c(1.9, 0.5, -58.7, 5.0, 0.5, -57.6, -6, 66, 0),
                            c(5.5, 0.5, -58.4, 5.8, 0.5, -57.8, -5, 60, 0))
                    : cam(new double[][]{g(1.6, 1.2)}, c(0, 0.5, -58.9, -5.6, 0.5, -58.6, 0.3, 58, 0), c(1.5, 0.5, -58.9, -5.0, 0.5, -58.6, 0.3, 50, 0), c(1.9, 0.5, -59.2, -5.2, 0.5, -58.2, 0.3, 64, 0),
                            c(5.5, 0.9, -59.1, -5.8, 0.5, -58.2, 0.3, 58, 0)));
            tm.en(0F, () -> {
                papel(YO).mirar(v(0.5, -56.8, -9));
                papel("Odette").mirar(v(0.5, -56.8, -9));
                papel("Rafa").mirar(v(0.5, -56.8, -9));
            });
            tm.en(1.6F, () -> {
                aro(s(0.5, -4.0), 0xB066FF);
                papel(YO).saltar(2).gesto(Gestos.FESTEJAR);
                papel("Odette").esperar(0.15F).saltar().gesto(Gestos.APLAUDIR);
                papel("Rafa").esperar(0.3F).saltar(2).gesto(Gestos.SORPRESA);
            });
            for (int i = 0; i < 8; i++) {
                double x = -1.75 + (i % 4) * 1.5;
                double y = i < 4 ? -55.9 : -57.4;
                tm.en(1.7F + i * 0.3F, () -> {
                    figura(ModRegistry.CAJA_REGALO_ITEM.get(), v(x, y, k == 0 ? -4.0 : -1.6), 1.25F, false);
                    Prueba.sv(sp -> {
                        chispas(sp.serverLevel(), ParticleTypes.END_ROD, v(x, y, k == 0 ? -4.0 : -1.6), 14, 0.1, 0.1);
                        suena(sp.serverLevel(), v(x, y, -2), SoundEvents.NOTE_BLOCK_BELL.value(), 1.4F, 0.8F + (float) (y > -56.5 ? x + 2 : x + 6) * 0.09F);
                    });
                });
            }
            return tm;
        });

        // C-17 · LA CAPA DEL EQUIPO GANADOR: de noche, los tres con la capa dorada, fuegos artificiales y confeti. A: de frente; B: de espaldas
        ab("C-17", k -> {
            t.cmd("time set 14000");
            coberturas(false);
            float g = k == 0 ? 0F : 180F;
            yo(s(0.5, 0.5), g, ORO, false);
            act("Odette", s(-1.1, k == 0 ? 0.0 : 1.0), g, ORO, false);
            act("Rafa", s(2.1, k == 0 ? 0.0 : 1.0), g, ORO, false);
            act("W1", s(-2.6, k == 0 ? -1.0 : 2.0), g, ORO, false);
            act("W2", s(3.6, k == 0 ? -1.0 : 2.0), g, ORO, false);
        }, 2200, k -> {
            Toma tm = toma("C-17", k, 7.0F, k == 0
                    ? cam(new double[][]{g(0.9, 1.6), g(2.4, 0.6), g(4.0, 0.6)}, c(0, 0.5, -59.3, 3.4, 0.5, -58.2, 0, 50, 0), c(0.85, 0.5, -59.3, 3.2, 0.5, -58.2, 0, 46, 0),
                            c(1.3, 0.5, -59.4, 5.2, 0.5, -57.0, -2, 70, 0), c(4.0, 1.6, -59.3, 5.6, 0.5, -56.8, -2, 66, -4), c(7.0, -0.4, -59.2, 6.2, 0.5, -56.8, -2, 68, 3))
                    : cam(new double[][]{g(0.9, 1.6), g(2.4, 0.6), g(4.0, 0.6)}, c(0, 0.5, -58.9, 3.4, 0.5, -58.8, 0.5, 48, 0), c(0.85, 0.5, -58.9, 3.2, 0.5, -58.8, 0.5, 46, 0),
                            c(1.4, 0.5, -59.0, 5.0, 0.5, -57.0, -4, 68, 0), c(7.0, 0.5, -58.6, 6.6, 0.5, -56.4, -6, 70, 0)));
            tm.en(0.05F, () -> {
                int[] col = {0xFFD700, 0xFF5555, 0x55DDFF, 0xFFFFFF, 0xAA66FF, 0x66FF88};
                for (int i = 0; i < 14; i++) {
                    VideoCapas.cohete(0.5 + new double[]{-2.2, 2.6, 0.2, -3.8, 3.8, -1.0, 1.6}[i % 7], -8.0 - (i % 3) * 1.5, 7.0 + (i % 4) * 1.1, 0.2F + i * 0.42F,
                            col[i % col.length]);
                }
                for (String n : new String[]{YO, "Odette", "Rafa", "W1", "W2"}) {
                    if (k == 0) {
                        papel(n).mirarCamara();
                    } else {
                        papel(n).mirar(v(0.5, -53, -9));
                    }
                }
            });
            tm.en(0.9F, () -> {
                confeti = true;
                aro(s(0.5, 0.5), COLOR[ORO]);
                papel(YO).saltar(3).gesto(Gestos.FESTEJAR).esperar(1.4F).gesto(Gestos.BAILAR);
                papel("Odette").esperar(0.1F).saltar(2).gesto(Gestos.APLAUDIR).esperar(1.2F).saltar(2).gesto(Gestos.FESTEJAR);
                papel("Rafa").esperar(0.2F).saltar(3).gesto(Gestos.BAILAR);
                papel("W1").esperar(0.15F).saltar(2).gesto(Gestos.FESTEJAR).esperar(1F).saltar(3);
                papel("W2").esperar(0.05F).saltar(3).gesto(Gestos.APLAUDIR).esperar(1F).saltar(2);
            });
            return tm;
        });

        // C-18 · ¿TÚ A QUÉ EQUIPO ENTRAS?: P1 al centro habla con la cámara mientras atrás los dos equipos se tiran nieve por encima de él
        ab("C-18", k -> {
            coberturas(false);
            yo(s(0.5, 3.0), 0F, ROJO, false);
            act("Rafa", s(-2.4, -1.5), -90F, ROJO, true);
            act("R1", s(-3.2, -3.6), -90F, ROJO, true);
            act("Odette", s(3.4, -1.5), 90F, AZUL, true);
            act("B1", s(4.2, -3.6), 90F, AZUL, true);
        }, 2200, k -> {
            Toma tm = toma("C-18", k, 5.5F, k == 0
                    ? cam(new double[][]{g(2.9, 0.8)}, c(0, 0.5, -58.6, 6.6, 0.5, -58.5, 3, 56, 0), c(2.8, 0.5, -58.6, 6.0, 0.5, -58.5, 3, 50, 0), c(3.1, 0.5, -58.55, 5.6, 0.5, -58.45, 3, 52, 0),
                            c(5.5, 0.5, -58.55, 5.4, 0.5, -58.45, 3, 48, 0))
                    : cam(new double[][]{g(2.9, 0.8)}, c(0, 0.2, -59.3, 6.0, 0.5, -58.3, 3, 60, -4), c(2.8, 0.9, -59.2, 5.6, 0.5, -58.3, 3, 56, 4), c(5.5, 0.4, -59.0, 5.2, 0.5, -58.4, 3, 52, 0)));
            tm.en(0F, () -> Protagonista.get().volteo(400).mirar(v(-3.5, -58.4, 5.0)).esperar(0.9F).mirar(v(4.5, -58.4, 5.0)).esperar(0.9F).mirarCamara().esperar(0.5F)
                    .gesto(Gestos.SENALAR).esperar(1.2F).gesto(Gestos.ENCOGERSE));
            pelea(tm, 0.3F, 5.3F, new String[][]{{"Rafa", "Odette"}, {"R1", "B1"}, {"Odette", "Rafa"}, {"B1", "R1"}});
            return tm;
        });

        // C-19 · EL MURO REVIENTA: un muro de nieve tapa todo; explota y aparecen los dos equipos (sirve para abrir o para la fecha)
        ab("C-19", k -> {
            t.cmd("fill -4 -60 7 5 -54 7 minecraft:snow_block");
            yo(s(0.5, 2.0), 0F, ROJO, true);
            act("Rafa", s(-0.9, 1.2), 0F, ROJO, true);
            act("R1", s(-2.2, 0.2), 0F, ROJO, true);
            act("Odette", s(1.9, 1.2), 0F, AZUL, true);
            act("B1", s(3.2, 0.2), 0F, AZUL, true);
            act("F0", s(0.5, -0.6), 0F, HIELO, true);
        }, 2200, k -> {
            Toma tm = toma("C-19", k, 4.5F, k == 0
                    ? cam(new double[][]{g(0.35, 0.8), g(0.7, 1.0), g(1.05, 2.6)}, c(0, 0.5, -58.6, 11.0, 0.5, -58.4, 7, 60, 0), c(1.0, 0.5, -58.6, 10.2, 0.5, -58.4, 7, 52, 0),
                            c(1.7, 0.5, -58.8, 7.2, 0.5, -58.5, 1, 70, 0), c(4.5, 0.5, -59.0, 5.9, 0.5, -58.5, 1, 56, 0))
                    : cam(new double[][]{g(0.35, 0.8), g(0.7, 1.0), g(1.05, 2.6)}, c(0, 1.6, -59.4, 11.0, 0.5, -57.8, 7, 64, 0), c(1.0, 1.4, -59.4, 10.4, 0.5, -57.8, 7, 58, 0),
                            c(1.8, -0.6, -59.4, 6.6, 0.5, -58.3, 1, 68, -7), c(4.5, 1.2, -59.3, 5.8, 0.5, -58.4, 1, 58, 4)));
            tm.en(0F, () -> {
                for (String n : new String[]{YO, "Rafa", "R1", "Odette", "B1", "F0"}) {
                    papel(n).mirarCamara();
                }
            });
            for (float s0 : new float[]{0.35F, 0.7F}) {
                tm.en(s0, () -> {
                    reventar(v(0.2 + s0, -58.3, 8.2), 0xFFFFFF, 1.8F);
                    t.cmd("playsound minecraft:block.snow.break block @a 0.5 -58 8 2 0.6");
                });
            }
            tm.en(1.05F, () -> {
                t.cmd("fill -4 -60 7 5 -54 7 minecraft:air");
                for (int i = 0; i < 24; i++) {
                    reventar(v(-3.5 + (i % 6) * 1.6, -59.4 + (i / 6) * 1.5, 7.6), 0xFFFFFF, 1.5F);
                }
                t.cmd("playsound minecraft:entity.generic.explode block @a 0.5 -58 8 1 1.2");
            });
            tm.en(1.9F, () -> {
                papel(YO).saltar();
                papel("Rafa").saltar();
                papel("Odette").saltar();
            });
            return tm;
        });

        // C-20 · CIERRE: todos corren hacia la cámara, se frenan y le disparan juntos: la nieve la tapa toda
        ab("C-20", k -> {
            coberturas(false);
            yo(s(0.5, -7.0), 0F, ROJO, true);
            act("Rafa", s(-1.0, -7.8), 0F, ROJO, true);
            act("R1", s(-2.6, -8.8), 0F, ROJO, true);
            act("Odette", s(2.0, -7.8), 0F, AZUL, true);
            act("B1", s(3.6, -8.8), 0F, AZUL, true);
            act("F0", s(-0.3, -9.4), 0F, HIELO, true);
            act("F1", s(1.4, -9.4), 0F, HIELO, true);
        }, 2200, k -> {
            Camara cm = k == 0
                    ? cam(new double[][]{g(2.2, 0.8), g(3.3, 1.2), g(3.6, 2.4)}, c(0, 0.5, -59.0, 1.0, 0.5, -58.5, -7, 58, 0), c(1.8, 0.5, -59.0, 5.6, 0.5, -58.5, 0, 68, 0),
                            c(3.0, 0.5, -58.9, 6.0, 0.5, -58.5, 1, 56, 0), c(4.6, 0.5, -58.9, 5.6, 0.5, -58.5, 1, 50, 0))
                    : cam(new double[][]{g(2.2, 0.8), g(3.3, 1.2), g(3.6, 2.4)}, c(0, 2.4, -57.0, 1.0, 0.5, -58.8, -7, 60, 5), c(1.8, 1.4, -57.6, 5.4, 0.5, -58.8, 0, 68, -4),
                            c(3.0, 0.5, -58.2, 5.8, 0.5, -58.6, 1, 58, 0), c(4.6, 0.5, -58.3, 5.4, 0.5, -58.6, 1, 52, 0));
            Toma tm = toma("C-20", k, 4.6F, cm);
            String[] n = {YO, "Rafa", "R1", "Odette", "B1", "F0", "F1"};
            double[] x = {0.5, -0.9, -2.3, 1.9, 3.3, -0.3, 1.4}, z = {1.6, 0.9, 0.0, 0.9, 0.0, -0.8, -0.8};
            tm.en(0.05F, () -> {
                for (int i = 0; i < n.length; i++) {
                    papel(n[i]).mirarCamara().correrYSaltar(s(x[i], z[i]), 0.5F + (i % 3) * 0.2F);
                }
            });
            for (int i = 0; i < 24; i++) {
                String de = n[i % 7];
                float cu = 2.7F + i * 0.055F;
                double dx = ((i * 5) % 7 - 3) * 0.12, dy = ((i * 3) % 5 - 2) * 0.1;
                tm.en(cu, () -> {
                    Vista vi = cm.en(cu);
                    Vec3 d = vi.mira().subtract(vi.ojo()).normalize();
                    lente = true;
                    Vec3 q = vi.ojo().add(d.scale(1.5)).add(dx, dy, 0);
                    tiro(de, q, 1.1, () -> Prueba.sv(sp -> {
                        ServerLevel l = sp.serverLevel();
                        chispas(l, ParticleTypes.ITEM_SNOWBALL, q, 40, 0.3, 0.12);
                        chispas(l, ParticleTypes.SNOWFLAKE, q, 26, 0.4, 0.05);
                        suena(l, q, ModRegistry.LANZANIEVES_IMPACTO.get(), 1F, 1F);
                    }));
                });
            }
            return tm;
        });
    }
}
