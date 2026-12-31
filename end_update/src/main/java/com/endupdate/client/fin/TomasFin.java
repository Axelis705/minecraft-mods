//#if MC < 1.20.5
package com.endupdate.client.fin;

import com.axeliscore.AxelisCore;
import com.axeliscore.character.CoreMob;
import com.axeliscore.shaders.client.ShadersCore;
import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Actor;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Grabadora.Toma;
import com.axeliscore.video.client.Grabadora.Vista;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Video "Aparté un lugar para ti" (esta rama no se une). Escenario {@code end_update_fin}: tomas F-01 a F-13, A y B. Todo pasa solo en
 * esta computadora: amigos, dragón, Krampus, Coleccionista, Gran Herrero y Cookie son de adorno (no pelean ni existen en el servidor).
 */
public final class TomasFin {
    private TomasFin() {
    }

    private static final Minecraft MC = Minecraft.getInstance();
    static final double Y = Lugar.PISO, M = Lugar.MIRADOR;
    private static final Random R = new Random(99);

    // ------------------------------------------------------------------ ayudas

    static Vec3 v(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    static double suave(double a, double b, double t) {
        t = Mth.clamp((t - a) / (b - a), 0, 1);
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static final List<Runnable> CADA = new ArrayList<>();
    private static final List<Runnable> CUADRO = new ArrayList<>();
    private static final List<Entity> CRIATURAS = new ArrayList<>();
    private static int id = -71000;
    private static int hora = 18000;
    private static boolean nieve = true, puesto;

    static float s() {
        return Math.max(0, Grabadora.segundo());
    }

    static void marca(String q) {
        AxelisCore.LOGGER.info("TOMA_MARCA {} {}", String.format(java.util.Locale.ROOT, "%.2f", Grabadora.segundo()), q);
    }

    static void suena(String id, Vec3 p, float vol, float tono) {
        ResourceLocation r = new ResourceLocation(id);
        SoundEvent e = BuiltInRegistries.SOUND_EVENT.containsKey(r) ? BuiltInRegistries.SOUND_EVENT.get(r) : SoundEvent.createVariableRangeEvent(r);
        MC.level.playLocalSound(p.x, p.y, p.z, e, SoundSource.NEUTRAL, vol, tono, false);
    }

    /** Una criatura solo de esta computadora, que hace lo que se le diga. */
    @SuppressWarnings("unchecked")
    static <T extends Entity> T criatura(String tipo, Vec3 p, float giro) {
        ResourceLocation r = new ResourceLocation(tipo);
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(r)) {
            AxelisCore.LOGGER.warn("FIN no está la criatura {}", tipo);
            return null;
        }
        EntityType<?> t = BuiltInRegistries.ENTITY_TYPE.get(r);
        Entity e = t.create(MC.level);
        if (e == null) {
            return null;
        }
        e.setId(id--);
        e.moveTo(p.x, p.y, p.z, giro, 0);
        e.setNoGravity(true);
        e.noPhysics = true;
        if (e instanceof LivingEntity l) {
            l.yBodyRot = l.yBodyRotO = l.yHeadRot = l.yHeadRotO = giro;
        }
        e.setCustomNameVisible(false);
        MC.level.putNonPlayerEntity(e.getId(), e);
        CRIATURAS.add(e);
        return (T) e;
    }

    /** La lleva a un lugar en este tick (como lo haría el servidor: así camina de verdad). */
    static void llevar(Entity e, Vec3 p, float giro) {
        if (e == null) {
            return;
        }
        e.lerpTo(p.x, p.y, p.z, giro, 0, 1, false);
        e.lerpHeadTo(giro, 1);
        if (e instanceof LivingEntity l) {
            float d = Mth.wrapDegrees(giro - l.yBodyRot);
            l.yBodyRot += Mth.clamp(d, -14, 14);
        }
        e.setOnGround(true);
    }

    static float rumbo(Vec3 a, Vec3 b) {
        return (float) Math.toDegrees(Math.atan2(-(b.x - a.x), b.z - a.z));
    }

    /** Un camino por puntos con velocidad pareja, que arranca y frena suave. */
    static Vec3 camino(Vec3[] p, double k) {
        double total = 0;
        for (int i = 1; i < p.length; i++) {
            total += p[i].distanceTo(p[i - 1]);
        }
        double d = Mth.clamp(k, 0, 1) * total;
        for (int i = 1; i < p.length; i++) {
            double l = p[i].distanceTo(p[i - 1]);
            if (d <= l || i == p.length - 1) {
                return p[i - 1].lerp(p[i], l < 1e-6 ? 1 : Math.min(1, d / l));
            }
            d -= l;
        }
        return p[p.length - 1];
    }

    static void limpiar() {
        for (Entity e : CRIATURAS) {
            MC.level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
        }
        CRIATURAS.clear();
        CADA.clear();
        CUADRO.clear();
        Amigos.olvidar();
        Amigos.quitar();
        Amigos.animo = 1;
        for (var c : Cosas.COSAS) {
            c.ver = true;
            c.aparte = Vec3.ZERO;
            c.ladeo = 0;
        }
        Cosas.COSAS.removeIf(c -> c.grupo.equals("toma"));
        Cosas.LINTERNAS.removeIf(l -> l.cielo || l.grupo.equals("toma"));
        for (var l : Cosas.LINTERNAS) {
            l.ver = true;
            l.luz = l.grupo.equals("vacia") ? 0 : 1;
        }
        Cosas.estrellas = 1;
        Cosas.amanece = 0;
        Cosas.camino = 0;
        hora = 18000;
        nieve = true;
        Cosas.cruzadas = true;
    }

    static void grupo(String g, boolean ver) {
        for (var c : Cosas.COSAS) {
            if (c.grupo.startsWith(g)) {
                c.ver = ver;
            }
        }
    }

    static Cosas.Linterna mia() {
        for (var l : Cosas.LINTERNAS) {
            if (l.grupo.equals("vacia")) {
                return l;
            }
        }
        return null;
    }

    private static void registrar() {
        if (puesto) {
            return;
        }
        puesto = true;
        MinecraftForge.EVENT_BUS.addListener(Cosas::dibujar);
        // Minecraft no regresa a su lugar lo que un gesto mueve hacia adelante (se iría sumando en cada cuadro, y a todos)
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.HIGHEST, false, net.minecraftforge.client.event.RenderPlayerEvent.Pre.class, e -> {
            var m = e.getRenderer().getModel();
            m.head.x = m.head.z = m.body.x = m.body.z = m.body.yRot = m.body.zRot = m.head.zRot = 0;
            m.hat.copyFrom(m.head);
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase != TickEvent.Phase.START || MC.level == null) {
                return;
            }
            Amigos.tick();
            for (Runnable r : new ArrayList<>(CADA)) {
                r.run();
            }
            ambiente();
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.RenderTickEvent e) -> {
            if (e.phase == TickEvent.Phase.START && MC.level != null) {
                for (Runnable r : new ArrayList<>(CUADRO)) {
                    r.run();
                }
                MC.level.getLevelData().setDayTime(hora);
            }
        });
    }

    /** Con el RPG puesto, Minecraft pregunta antes de abrir el mundo (trae su propia dimensión): aquí nadie puede dar clic. */
    public static void entrar() {
        if (!Grabadora.ACTIVA) {
            return;
        }
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            var p = MC.screen;
            if (e.phase != TickEvent.Phase.END || MC.level != null || p == null) {
                return;
            }
            boolean respaldo = p instanceof net.minecraft.client.gui.screens.BackupConfirmScreen;
            if (respaldo || p instanceof net.minecraft.client.gui.screens.ConfirmScreen) {
                List<net.minecraft.client.gui.components.Button> b = new ArrayList<>();
                for (var c : p.children()) {
                    if (c instanceof net.minecraft.client.gui.components.Button q) {
                        b.add(q);
                    }
                }
                AxelisCore.LOGGER.info("FIN pantalla {} con {} botones", p.getClass().getSimpleName(), b.size());
                if (!b.isEmpty()) {
                    b.get(respaldo && b.size() > 1 ? 1 : 0).onPress();
                }
            }
        });
    }

    private static int tickAmb;

    /** Nieve suave, y los sonidos del lugar: la lumbre, el agua, los platos. */
    private static void ambiente() {
        tickAmb++;
        Vec3 c = MC.gameRenderer.getMainCamera().getPosition();
        if (nieve) {
            for (int i = 0; i < 16; i++) {
                double x = c.x + 1 + R.nextDouble() * 34, z = c.z + (R.nextDouble() - 0.5) * 40, y = Y + 1 + R.nextDouble() * 13;
                if (Math.hypot(x - c.x, z - c.z) < 2.2) {
                    continue;
                }
                MC.level.addParticle(ParticleTypes.SNOWFLAKE, true, x, y, z, 0.008 * (R.nextDouble() - 0.5), -0.03, 0.02 + 0.01 * R.nextDouble());
            }
        }
        if (tickAmb % 26 == 0) {
            MC.level.playLocalSound(-6, Y + 1, 5, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.55F, 0.8F + R.nextFloat() * 0.3F, false);
        }
        if (tickAmb % 74 == 0) {
            MC.level.playLocalSound(c.x + 9, Y, c.z + 4, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 0.16F, 0.7F + R.nextFloat() * 0.3F, false);
        }
        if (!Amigos.TODOS.isEmpty() && Amigos.animo > 0 && c.z > -30 && R.nextInt(17) == 0) {
            double x = -3 - R.nextInt(9);
            MC.level.playLocalSound(x, Y + 1, 0, R.nextInt(3) == 0 ? SoundEvents.DECORATED_POT_HIT : SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 0.10F, 1.5F + R.nextFloat() * 0.4F, false);
        }
    }

    /** Copos que levanta un golpe. */
    static void polvo(Vec3 p, double radio, int n, double fuerza) {
        var b = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState());
        for (int i = 0; i < n; i++) {
            double a = R.nextDouble() * Math.PI * 2, r = radio * Math.sqrt(R.nextDouble()), k = fuerza * (0.4 + 0.6 * R.nextDouble());
            Vec3 q = p.add(Math.cos(a) * r, 0.15 + R.nextDouble() * 0.5, Math.sin(a) * r);
            MC.level.addParticle(i % 3 == 0 ? b : ParticleTypes.SNOWFLAKE, true, q.x, q.y, q.z, Math.cos(a) * k, 0.12 + 0.32 * R.nextDouble() * fuerza * 3, Math.sin(a) * k);
        }
    }

    interface Prepara {
        Toma de(String n, boolean a);
    }

    /** Una toma en A y B: prepara, espera a que todo cargue y graba. */
    private static void ab(ClientTest.Script t, String num, Prepara p) {
        for (int k = 0; k < 2; k++) {
            boolean a = k == 0;
            String n = num + (a ? "A" : "B");
            if (!Grabadora.quiere(n)) {
                continue;
            }
            Toma[] q = {null};
            t.add("antes " + n, 1500, () -> {
                limpiar();
                Amigos.semilla = n.hashCode();
                Amigos.tick = 0;
                R.setSeed(n.hashCode());
                q[0] = p.de(n, a);
                AxelisCore.LOGGER.info("TOMA_MARCA -1 {}", n);
            });
            t.add("graba " + n, 2600, () -> Grabadora.grabar(q[0].sinDestellos().sinAvisos()));
            t.waitFor("grabó " + n, 60 * 60 * 1000L, () -> !Grabadora.ocupada());
            t.add("suelta " + n, 300, Grabadora::soltar);
        }
    }

    // ------------------------------------------------------------------ el escenario

    public static void todas(ClientTest.Script t) {
        t.add("registrar", 500, () -> {
            registrar();
            ShadersCore.calidad(Integer.getInteger("axcore.fin.calidad", 2));
            ShadersCore.prender(true);
        });
        for (String c : new String[]{"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "gamerule randomTickSpeed 0",
                "gamerule sendCommandFeedback false", "gamerule announceAdvancements false", "gamerule doFireTick false", "weather clear", "difficulty peaceful", "time set 18000", "gamemode spectator @a"}) {
            t.cmd(c);
        }
        t.add("el lago", 6000, () -> Lugar.enServidor(Lugar::mundo));
        t.cmd("tp @a -4 -50 -36 -90 10");
        t.add("los árboles", 9000, () -> Lugar.enServidor(Lugar::arboles));
        t.add("la nieve", 4000, () -> Lugar.enServidor(Lugar::nevar));
        t.add("postes, luz y pino", 1500, () -> Lugar.enServidor(l -> {
            Lugar.adornos(l);
            Lugar.alumbrar(l, 12, 9);
            Lugar.pino(l, new BlockPos(3, -60, 6));
            Lugar.luz(l, 1, -58, 7, 13);
            Lugar.luz(l, 5, -58, 5, 11);
        }));
        t.add("poner la mesa", 500, () -> {
            Lugar.mesa();
            Cosas.prendido = true;
        });
        t.cmd("kill @e[type=item]");
        ab(t, "F-01", TomasFin::gancho);
        ab(t, "F-02a", (n, a) -> cuatro(a, -1, 1));
        ab(t, "F-02b", (n, a) -> cuatro(a, 1, 0));
        ab(t, "F-02c", (n, a) -> cuatro(a, -1, 5));
        ab(t, "F-02d", (n, a) -> cuatro(a, 1, 4));
        ab(t, "F-03", TomasFin::dragon);
        ab(t, "F-04", TomasFin::coleccionista);
        ab(t, "F-05", TomasFin::krampus);
        ab(t, "F-06", TomasFin::herrero);
        ab(t, "F-07", TomasFin::cookie);
        ab(t, "F-08", TomasFin::axel);
        ab(t, "F-11", TomasFin::amanecer);
        ab(t, "F-12", TomasFin::tuLinterna);
        if (Grabadora.quiere("FOTO-1")) {
            foto(t, "FOTO-1", () -> {
                Amigos.sentar(0);
                dormido();
                Cosas.cruzadas = false;
            }, v(-11.8, Y + 3.0, 0), v(0.8, Y + 1.75, 0.1), 60);
        }
        t.add("al mirador", 1500, () -> {
            limpiar();
            var s = MC.getSingleplayerServer();
            s.execute(() -> Lugar.comando(s.overworld(), "tp @a 6 -48 -72 -90 10"));
        });
        t.add("que cargue", 4000, () -> {
        });
        ab(t, "F-09", TomasFin::sueltan);
        ab(t, "F-10", TomasFin::numero);
        ab(t, "F-13", TomasFin::fin);
        if (Grabadora.quiere("FOTO-2")) {
            foto(t, "FOTO-2", () -> {
                Amigos.enElMirador();
                sillaDelMirador(0);
                formar(false, -20);
            }, v(-3.0, Y + 6.2, M), v(60, Y + 2.1, M), 62);
        }
    }

    /** Una foto: una "toma" de dos cuadros. */
    private static void foto(ClientTest.Script t, String n, Runnable prepara, Vec3 ojo, Vec3 mira, float fov) {
        t.add("antes " + n, 1500, () -> {
            limpiar();
            Amigos.semilla = 5;
            R.setSeed(5);
            prepara.run();
        });
        t.add("graba " + n, 5200, () -> Grabadora.grabar(new Toma(n, 1.5F, Grabadora.fija(ojo, mira)).fov(fov).sinDestellos().sinAvisos()));
        t.waitFor("grabó " + n, 60 * 60 * 1000L, () -> !Grabadora.ocupada());
        t.add("suelta " + n, 300, Grabadora::soltar);
    }

    // ------------------------------------------------------------------ F-01 y su encuadre final

    static final Vec3 FIN_OJO_A = v(-7.9, Y + 2.30, 0.0), FIN_MIRA_A = v(0.4, Y + 1.35, 0), FIN_OJO_B = v(-6.9, Y + 1.85, -0.40), FIN_MIRA_B = v(0.4, Y + 1.30, 0.05);

    private static Toma gancho(String n, boolean a) {
        Amigos.sentar(0);
        Vec3 o0 = a ? v(-17.6, Y + 2.75, 0) : v(-16.4, Y + 2.10, 0.5), o1 = a ? FIN_OJO_A : FIN_OJO_B;
        Vec3 m0 = a ? v(-5.5, Y + 1.25, 0) : v(-5.5, Y + 1.3, 0.1), m1 = a ? FIN_MIRA_A : FIN_MIRA_B;
        return new Toma(n, 10F, x -> {
            double k = suave(0.8, 8.8, x);
            return new Vista(o0.lerp(o1, k), m0.lerp(m1, suave(0.8, 8.0, x)));
        }).fov(58);
    }

    // ------------------------------------------------------------------ F-02

    private static Toma cuatro(boolean a, int lado, int desde) {
        Amigos.sentar(lado);
        grupo("silla_" + (lado < 0 ? "s" : "n"), false);
        double x = (Lugar.lugarX(desde) + Lugar.lugarX(desde + 3)) / 2;
        // la copa en alto a mitad de la toma, uno le pasa comida a otro
        String[] f = lado < 0 ? Amigos.NORTE : Amigos.SUR;
        var m = new Amigos.Amigo[4];
        for (int i = 0; i < 4; i++) {
            m[i] = Amigos.de(f[desde + i]);
        }
        Toma t = new Toma("F-02" + (lado < 0 ? desde == 1 ? "a" : "c" : desde == 0 ? "b" : "d") + (a ? "A" : "B"), 8F, s -> {
            double k = suave(0.5, 7.5, s);
            if (a) {
                double dx = -0.30 + 0.6 * k;
                return new Vista(v(x + dx, Y + 2.75, -lado * 4.35), v(x + dx * 0.6, Y + 1.62, lado * Lugar.FILA));
            }
            // desde la esquina: los cuatro en diagonal, más de cerca
            double s0 = desde >= 4 ? 1 : -1;
            return new Vista(v(x + s0 * (4.7 - 0.3 * k), Y + 2.2, -lado * (2.95 + 0.2 * k)), v(x + s0 * (0.58 - 0.14 * k), Y + 1.45, lado * 1.52));
        }).fov(a ? 60 : 57);
        t.en(2.2F, () -> {
            for (int i = 0; i < 4; i++) {
                final var q = m[i];
                q.sigueGesto = Amigos.tick + 90;
                Amigos.luego(i * 3 + q.a.nextInt(3), () -> Amigos.gesto(q, a ? "brindar" : "reir"));
            }
            marca(a ? "brindan" : "se ríen los cuatro");
        });
        t.en(5.4F, () -> {
            Amigos.gesto(m[1], "dar");
            Amigos.mira(m[1], m[2]);
            Amigos.mira(m[2], m[1]);
            Amigos.luego(4, () -> Amigos.gesto(m[2], "recibir"));
            marca("se pasan comida");
        });
        return t;
    }

    // ------------------------------------------------------------------ el dragón

    static final Vec3 CAMA = v(16.2, Y, -0.4);

    /** El dragón ya dormido detrás de la silla. */
    static CoreMob dormido() {
        CoreMob d = criatura("end_update:guardian", CAMA, 90);
        if (d == null) {
            d = criatura("end_update:dragon", CAMA, 90);
        }
        if (d != null) {
            suelo(d);
            final CoreMob q = d;
            q.playAction("duerme", 100000);
            CADA.add(() -> llevar(q, CAMA, 90));
            int[] n = {0};
            CADA.add(() -> {
                if (n[0]++ % 100 == 30) {
                    suena("end_update:dragon.grunido", v(5, Y + 1, 0), 0.16F, 0.5F);
                }
            });
        }
        return d;
    }

    /** El momento "de pie" del dragón (para que no aletee). */
    private static void suelo(CoreMob d) {
        try {
            var f = d.getClass().getDeclaredField("MOMENTO");
            f.setAccessible(true);
            @SuppressWarnings("unchecked") var acc = (net.minecraft.network.syncher.EntityDataAccessor<Integer>) f.get(null);
            d.getEntityData().set(acc, com.endupdate.dragon.Guardian.SUELO);
        } catch (ReflectiveOperationException e) {
            AxelisCore.LOGGER.warn("FIN dragón: {}", e.toString());
        }
    }

    private static Toma dragon(String n, boolean a) {
        Amigos.sentar(0);
        float golpe = 2.6F;
        Cosas.cruzadas = false;
        CoreMob[] d = {null};
        double[] cae = {-1};
        CADA.add(() -> {
            if (d[0] != null) {
                double x = s();
                double h = x >= golpe ? 0 : (golpe - x) * 62;
                llevar(d[0], CAMA.add(0, h, 0), 90);
            }
        });
        CUADRO.add(() -> {
            // la comida brinca, desfasada según qué tan lejos está del golpe
            if (cae[0] < 0) {
                return;
            }
            for (var c : Cosas.COSAS) {
                if (c.salta <= 0) {
                    continue;
                }
                double t = s() - cae[0] - (2 - c.pos.x) * 0.012, vy = 1.5 + 1.3 * c.salta, g = 9.5;
                double y = t <= 0 ? 0 : vy * t - g * t * t / 2;
                double t1 = 2 * vy / g;
                if (t > t1) {
                    double t2 = t - t1, w = vy * 0.32;
                    y = w * t2 - g * t2 * t2 / 2;
                }
                c.aparte = new Vec3(0, Math.max(0, y * 0.75), 0);
                c.ladeo = y > 0 ? (float) (Math.sin(t * 9 + c.pos.x * 3) * 16 * c.salta) : 0;
            }
        });
        Vec3 o0 = a ? v(-11.6, Y + 2.75, 0) : v(-10.6, Y + 2.25, 0.75), o1 = a ? v(-12.4, Y + 3.1, 0) : v(-11.4, Y + 2.6, 0.85);
        Toma t = new Toma(n, 12.5F, x -> {
            // la cámara sube la mirada despacio cuando el dragón levanta la cabeza; no tiembla con el golpe
            double k = suave(2.8, 6.2, x) - 0.75 * suave(8.2, 11.4, x);
            return new Vista(o0.lerp(o1, suave(2.5, 6.5, x)), v(4, Y + 1.5 + 2.7 * k, 0));
        }).fov(a ? 60 : 62);
        t.en(golpe - 0.75F, () -> {
            d[0] = criatura("end_update:guardian", CAMA.add(0, 46, 0), 90);
            if (d[0] != null) {
                suelo(d[0]);
                d[0].playAction("caida", 100000);
            }
            suena("end_update:dragon.aleteo", v(4, Y + 14, 0), 2.2F, 0.8F);
        });
        t.en(golpe, () -> {
            marca("cae el dragón");
            cae[0] = golpe;
            if (d[0] != null) {
                d[0].playAction("siesta", 0);
            }
            polvo(CAMA.add(-3, 0, 0), 9, 420, 0.42);
            suena("minecraft:entity.generic.explode", v(5, Y, 0), 0.7F, 0.55F);
            suena("minecraft:block.snow.break", v(3, Y, 0), 2F, 0.5F);
            suena("minecraft:entity.ender_dragon.hurt", v(6, Y + 1, 0), 0.6F, 1.3F);
            for (var m : Amigos.TODOS.values()) {
                m.solo = false;
                int ret = 2 + m.a.nextInt(5) + m.i;
                Amigos.luego(ret, () -> {
                    if (m.a.nextInt(4) > 0) {
                        Amigos.gesto(m, "susto");
                    }
                    m.actor.volteo(260);
                    Amigos.mira(m, v(7, Y + 3.0 + m.a.nextDouble(), (m.a.nextDouble() - 0.5) * 2));
                });
            }
        });
        t.en(golpe + 0.25F, () -> polvo(CAMA.add(-5, 0, 0), 7, 160, 0.25));
        t.en(golpe + 0.35F, () -> {
            for (int i = 0; i < 5; i++) {
                suena("minecraft:block.decorated_pot.hit", v(-2 - i * 2, Y + 1, 0), 0.4F, 1.3F + 0.1F * i);
            }
        });
        t.en(golpe + 2.3F, () -> {
            marca("se sacude la nieve");
            suena("end_update:dragon.aleteo", v(6, Y + 3, 0), 1.2F, 1.3F);
            CADA.add(new Runnable() {
                int k;

                @Override
                public void run() {
                    if (k++ < 26) {
                        polvo(CAMA.add(-4, 3.2, 0), 4.5, 16, 0.22);
                    }
                }
            });
        });
        t.en(golpe + 4.0F, () -> {
            marca("bosteza");
            suena("end_update:dragon.grunido", v(6, Y + 5, 0), 1.3F, 0.62F);
        });
        t.en(golpe + 5.4F, () -> marca("se enrosca"));
        t.en(golpe + 6.2F, () -> {
            // se miran entre ellos y se ríen
            int k = 0;
            for (var m : Amigos.TODOS.values()) {
                Amigos.luego(m.a.nextInt(26), () -> {
                    m.solo = true;
                    m.sigueMirar = 0;
                    Amigos.gesto(m, m.a.nextInt(3) == 0 ? "hablar2" : "reir");
                });
            }
        });
        t.en(golpe + 7.6F, () -> marca("ya duerme"));
        t.en(golpe + 8.7F, () -> {
            if (d[0] != null) {
                d[0].playAction("duerme", 100000);
            }
        });
        return t;
    }

    // ------------------------------------------------------------------ F-04 el Coleccionista

    private static Toma coleccionista(String n, boolean a) {
        Amigos.sentar(1);
        grupo("silla_n", false);
        // se lleva el plato de Hnamiya (s2) pasando entre Hnamiya e IvoDarkCamera
        double xp = Lugar.lugarX(2), paso = xp - Lugar.PASO / 2 - 0.22;
        recorre(3, -0.44);
        double z = 2.42;
        Actor c = Actor.crear("coleccionista_fin", "coleccionista:textures/entity/coleccionista.png", v(-13.5, Y, z), -90);
        sombrero(c);
        Vec3[] ida = {v(-13.5, Y, z), v(paso, Y, z)}, vuelta = {v(paso, Y, z), v(paso + 9, Y, z + 0.5)};
        float llega = 3.6F, toma = 4.9F, sale = 8.1F;
        CADA.add(() -> {
            float x = s();
            Entity e = c.entidad();
            if (e == null) {
                return;
            }
            Vec3 p = x < sale ? camino(ida, 1 - Math.pow(1 - Mth.clamp((x + 0.4) / (llega + 0.4), 0, 1), 1.35)) : camino(vuelta, Math.pow(Mth.clamp((x - sale) / 3.4, 0, 1), 1.3));
            double vx = p.x - e.getX(), vz = p.z - e.getZ();
            e.setPos(p.x, p.y, p.z);
            ((LivingEntity) e).setSpeed((float) Math.hypot(vx, vz));
            ((LivingEntity) e).walkAnimation.update((float) Math.min(1, Math.hypot(vx, vz) * 4), 0.4F);
        });
        // el plato: de la mesa a su mano
        List<Cosas.Cosa> plato = new ArrayList<>();
        for (var q : Cosas.COSAS) {
            if (q.grupo.equals("plato_s2")) {
                plato.add(q);
            }
        }
        CUADRO.add(() -> {
            float x = s();
            Entity e = c.entidad();
            if (e == null || x < toma) {
                return;
            }
            double k = suave(toma, toma + 1.1, x);
            float pt = MC.getFrameTime();
            Vec3 p = e.getPosition(pt);
            float g = Mth.rotLerp(pt, ((LivingEntity) e).yBodyRotO, ((LivingEntity) e).yBodyRot);
            double r = Math.toRadians(g);
            Vec3 ad = v(-Math.sin(r), 0, Math.cos(r)), der = v(-Math.cos(r), 0, -Math.sin(r));
            Vec3 mano = p.add(ad.scale(0.60)).add(der.scale(0.02)).add(0, 1.44, 0);
            for (var q : plato) {
                Vec3 q0 = q.pos;
                Vec3 meta = mano.add(0, q.item == null ? 0 : 0.045, 0);
                q.aparte = meta.subtract(q0).scale(k).add(0, 0.18 * Math.sin(Math.PI * k), 0);
            }
        });
        var h = Amigos.de("Hnamiya");
        double mx = paso + (a ? 0.15 : 0.3);
        Toma t = new Toma(n, 10F, x -> {
            double k = suave(0.5, 9.5, x);
            return a ? new Vista(v(mx - 0.25 + 0.5 * k, Y + 3.05, -2.8), v(mx + 0.05, Y + 1.66, 1.9)) : new Vista(v(mx - 2.3 + 0.5 * k, Y + 2.55, -2.1), v(mx + 0.05, Y + 1.60, 1.9));
        }).fov(60);
        c.exacto();
        c.gesto(Amigos.GESTOS, "elegante", 1F);
        c.mirar(v(6, Y + 1.6, z));
        t.en(0.05F, () -> marca("entra el Coleccionista por la derecha de la mesa"));
        t.en(1.5F, () -> {
            h.solo = false;
            Amigos.mira(h, Amigos.de("Xavierduckyy"));
            Amigos.gesto(h, "hablar1");
        });
        t.en(llega - 0.1F, () -> {
            c.mirar(v(xp, Y + 0.9, 0.74));
            marca("se detiene y ve el plato de Hnamiya");
        });
        t.en(toma - 0.8F, () -> c.gesto(Amigos.GESTOS, "tomar", 1F));
        t.en(toma, () -> {
            marca("toma el plato");
            suena("minecraft:block.decorated_pot.hit", v(xp, Y + 1, 0.8), 0.5F, 1.5F);
        });
        t.en(toma + 1.3F, () -> {
            c.gesto(Amigos.GESTOS, "admirar", 1F);
            c.mirar(v(paso, Y + 1.5, 0));
            marca("lo admira");
        });
        t.en(7.4F, () -> {
            Amigos.mira(h, v(xp, Y + 1.0, 0.6));
            marca("Hnamiya ve su lugar vacío");
        });
        t.en(sale, () -> {
            c.mirar(v(12, Y + 1.6, z));
            marca("se lo lleva");
        });
        t.en(8.6F, () -> Amigos.gesto(h, "dar"));
        return t;
    }

    /** Recorre los lugares del sur (desde {@code i}) a lo largo de la mesa, con todo y su silla y su plato. */
    private static void recorre(int i, double dx) {
        for (var m : Amigos.TODOS.values()) {
            if (m.lado > 0 && m.i >= i) {
                m.asiento.setPos(m.asiento.getX() + dx, m.asiento.getY(), m.asiento.getZ());
            }
        }
        for (var c : Cosas.COSAS) {
            for (int k = i; k < Lugar.POR_LADO; k++) {
                if (c.grupo.endsWith("_s" + k)) {
                    c.aparte = v(dx, 0, 0);
                }
            }
        }
    }

    /** El sombrero y los ojos del Coleccionista (su dibujo de verdad, el del mod). */
    private static java.util.Set<java.util.UUID> disfraz;

    private static void sombrero(Actor c) {
        if (disfraz == null) {
            disfraz = new java.util.HashSet<>();
            try {
                Class<?> k = Class.forName("com.coleccionista.client.DisfrazRender");
                var f = k.getDeclaredField("renderer");
                f.setAccessible(true);
                boolean[] dentro = {false};
                MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderPlayerEvent.Pre e) -> {
                    if (dentro[0] || !disfraz.contains(e.getEntity().getUUID())) {
                        return;
                    }
                    try {
                        var r = (net.minecraft.client.renderer.entity.player.PlayerRenderer) f.get(null);
                        if (r == null) {
                            return;
                        }
                        e.setCanceled(true);
                        dentro[0] = true;
                        var p = (net.minecraft.client.player.AbstractClientPlayer) e.getEntity();
                        r.render(p, p.getViewYRot(e.getPartialTick()), e.getPartialTick(), e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight());
                    } catch (ReflectiveOperationException ex) {
                        AxelisCore.LOGGER.warn("FIN sombrero: {}", ex.toString());
                    } finally {
                        dentro[0] = false;
                    }
                });
            } catch (ReflectiveOperationException ex) {
                AxelisCore.LOGGER.warn("FIN sin el sombrero del Coleccionista: {}", ex.toString());
            }
        }
        disfraz.add(c.entidad().getUUID());
    }

    // ------------------------------------------------------------------ F-05 el Krampus

    private static Toma krampus(String n, boolean a) {
        Amigos.sentar(1);
        grupo("silla_n", false);
        double x0 = Lugar.lugarX(0);
        var r = Amigos.de("Rafa");
        r.solo = false;
        // su pan, bien a la vista
        for (var c : Cosas.COSAS) {
            if (c.grupo.equals("plato_s0") && c.item != null) {
                c.ver = false;
            }
        }
        for (int i = 0; i < 2; i++) {
            Cosas.item(Lugar.objeto("minecraft:bread"), x0 + 0.02 * i, Lugar.MESA + 0.05 + 0.04 * i, 0.74, 0.36, 30 + 70 * i, 90).grupo("toma");
        }
        CoreMob[] k = {null};
        Vec3 donde = v(x0 + 0.62, Y, Lugar.FILA + 1.85), viene = donde.add(1.0, 0, 7.5);
        CADA.add(() -> llevar(k[0], viene.lerp(donde, 1 - Math.pow(1 - Mth.clamp((s() - 1.0) / 1.7, 0, 1), 2)), 180));
        Toma t = new Toma(n, 10F, x -> {
            double q = suave(1.4, 6.0, x);
            return a ? new Vista(v(x0 + 0.2, Y + 1.95, -2.6 - 0.8 * q), v(x0 + 0.25 * q, Y + 1.50 + 0.60 * q, 2.0)) : new Vista(v(x0 - 1.8, Y + 1.70, -2.2 - 0.7 * q), v(x0 + 0.10 + 0.15 * q, Y + 1.50 + 0.60 * q, 2.1));
        }).fov(60);
        t.en(0.4F, () -> {
            Amigos.mira(r, v(x0, Y + 1.0, 0.7));
            Amigos.gesto(r, "comer");
            marca("Rafa come");
        });
        t.en(1.0F, () -> {
            k[0] = criatura("navidad:krampus", viene, 180);
            if (k[0] != null) {
                k[0].playAction("pide", 100000);
            }
            suena("navidad:krampus_cascabeles", donde, 0.5F, 0.9F);
            marca("sale el Krampus de lo oscuro y se para atrás de él");
        });
        t.en(3.4F, () -> {
            r.actor.volteo(34);
            Amigos.mira(r, v(x0 + 2.2, Y + 1.8, 1.0));
            marca("Rafa deja de comer y empieza a voltear");
        });
        t.en(4.7F, () -> {
            r.actor.volteo(34);
            Amigos.mira(r, v(x0 + 0.9, Y + 3.4, Lugar.FILA + 1.2));
        });
        t.en(5.0F, () -> marca("el Krampus le señala el pan"));
        t.en(6.5F, () -> {
            r.actor.volteo(60);
            Amigos.mira(r, v(x0, Y + 0.95, 0.74));
        });
        t.en(7.6F, () -> Amigos.mira(r, v(x0 + 0.9, Y + 3.4, Lugar.FILA + 1.2)));
        t.en(8.4F, () -> marca("se lo pide con la cabeza de lado"));
        return t;
    }

    // ------------------------------------------------------------------ F-06 el Gran Herrero

    static final Vec3 PARRILLA = v(-2.5, Y, 10.4);

    private static Toma herrero(String n, boolean a) {
        Amigos.sentar(1);
        double x = PARRILLA.x, z = PARRILLA.z;
        for (int i = -1; i <= 1; i++) {
            Cosas.bloque(Blocks.BRICKS.defaultBlockState(), x + i * 0.8, Y, z, 0.8, 0.75, 0.9).grupo("toma");
            Cosas.bloque(Blocks.MAGMA_BLOCK.defaultBlockState(), x + i * 0.76, Y + 0.75, z, 0.76, 0.10, 0.8).grupo("toma").brilla = true;
            Cosas.bloque(Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(), x + i * 0.8, Y + 0.98, z, 0.9, 0.5, 1.0).grupo("toma");
        }
        Cosas.Cosa[] carne = new Cosas.Cosa[5];
        for (int i = 0; i < 5; i++) {
            carne[i] = Cosas.item(Lugar.objeto(i % 2 == 0 ? "minecraft:cooked_beef" : "minecraft:cooked_porkchop"), x - 0.9 + i * 0.45, Y + 1.05, z - 0.16 + 0.24 * (i % 2), 0.62, 40 * i, 90).grupo("toma");
        }
        Mob h = criatura("mundos_de_axelis:gran_herrero", v(x, Y, z + 1.9), 180);
        float[] golpes = {2.4F, 5.4F};
        if (h != null) {
            h.setCustomName(null);
            CADA.add(() -> {
                llevar(h, v(x, Y, z + 1.9), 180 + 8 * Mth.sin(s() * 0.8F));
                int slam = 0;
                for (float g : golpes) {
                    float d = s() - g;
                    if (d > -1.5F && d <= 0) {
                        slam = Math.round(18 * (1 + d / 1.5F));
                    } else if (d > 0 && d < 0.7F) {
                        slam = -Math.round(14 * (1 - d / 0.7F));
                    }
                }
                poner(h, "SLAM", slam);
            });
        }
        CUADRO.add(() -> {
            for (int g = 0; g < golpes.length; g++) {
                float d = s() - golpes[g];
                Cosas.Cosa c = carne[g == 0 ? 2 : 1];
                if (d > 0 && d < 1.0F) {
                    c.aparte = v(0, 1.25 * 4 * d * (1 - d), 0);
                    c.ladeo = 360 * d;
                } else if (d >= 1.0F) {
                    c.aparte = Vec3.ZERO;
                    c.ladeo = 0;
                }
            }
        });
        CADA.add(() -> {
            MC.level.addParticle(ParticleTypes.SMOKE, x + (R.nextDouble() - 0.5) * 2, Y + 1.1, z, 0, 0.03, 0);
            if (R.nextInt(3) == 0) {
                if (R.nextInt(5) == 0) MC.level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x + (R.nextDouble() - 0.5) * 2, Y + 1.2, z, 0, 0.05, 0);
            }
        });
        Toma t = new Toma(n, 8F, s -> {
            double k = suave(0.5, 7.5, s);
            return a ? new Vista(v(x - 0.4 + 0.8 * k, Y + 3.0, z - 6.4 + 0.5 * k), v(x, Y + 2.15, z + 1.2)) : new Vista(v(x + 2.6 - 0.5 * k, Y + 2.7, z - 5.8), v(x, Y + 2.2, z + 1.0));
        }).fov(60);
        for (float g : golpes) {
            t.en(g, () -> {
                marca("voltea la carne");
                suena("minecraft:block.fire.extinguish", PARRILLA, 0.35F, 1.4F);
                suena("minecraft:block.anvil.place", PARRILLA, 0.12F, 1.6F);
            });
        }
        return t;
    }

    @SuppressWarnings("unchecked")
    static void poner(Entity e, String campo, Object valor) {
        try {
            var f = e.getClass().getDeclaredField(campo);
            f.setAccessible(true);
            e.getEntityData().set((net.minecraft.network.syncher.EntityDataAccessor<Object>) f.get(null), valor);
        } catch (ReflectiveOperationException ex) {
            AxelisCore.LOGGER.warn("FIN {}: {}", campo, ex.toString());
        }
    }

    // ------------------------------------------------------------------ F-07 Cookie

    private static Toma cookie(String n, boolean a) {
        Amigos.sentar(0);
        double y = Lugar.MESA + 0.01;
        // corre de la silla vacía hacia la cámara, esquivando los platones; brinca los altos
        Vec3[] p = {v(-1.9, y, 0.30), v(-3.3, y, -0.30), v(-4.9, y, 0.28), v(-6.35, y, -0.30), v(-7.6, y, -0.30), v(-9.2, y, 0.30), v(-10.9, y, -0.28), v(-12.6, y, 0.25), v(-14.0, y, 0), v(-15.4, Y, 0.6), v(-19, Y, 2)};
        Mob h = criatura("mundos_de_axelis:mascota", p[0], 90);
        if (h != null) {
            try {
                h.getClass().getMethod("setSpecies", int.class).invoke(h, 48);
            } catch (ReflectiveOperationException e) {
                AxelisCore.LOGGER.warn("FIN Cookie: {}", e.toString());
            }
            h.setInvisible(false);
        }
        // el pan que se roba: el tercero del centro que no sea bloque
        Cosas.Cosa[] pan = {Cosas.item(Lugar.objeto("minecraft:bread"), -7.05, Lugar.MESA + 0.03, -0.32, 0.24, 40, 90).grupo("toma")};
        float roba = 3.4F, sigue = 4.3F;
        double kRoba = 0.30;
        double[] kAntes = {0};
        CADA.add(() -> {
            float x = s();
            double k = x < roba ? kRoba * Math.pow(Mth.clamp((x - 1.0) / (roba - 1.0), 0, 1), 1.1) : x < sigue ? kRoba : kRoba + (1 - kRoba) * Math.pow(Mth.clamp((x - sigue) / 3.6, 0, 1), 1.15);
            Vec3 q = camino(p, k), q2 = camino(p, Math.min(1, k + 0.02));
            float g = q2.distanceTo(q) < 1e-3 ? 90 : rumbo(q, q2);
            double br = 0.07 * Math.abs(Math.sin(k * 60));
            llevar(h, q.add(0, k > kAntes[0] + 1e-4 ? br : 0, 0), g);
            if (k > kAntes[0] + 1e-4 && Amigos.tick % 4 == 0) {
                suena("minecraft:block.wood.step", q, 0.35F, 1.7F);
            }
            kAntes[0] = k;
        });
        CUADRO.add(() -> {
            if (h != null && s() > roba + 0.35F) {
                float pt = MC.getFrameTime();
                Vec3 q = h.getPosition(pt);
                double r = Math.toRadians(Mth.rotLerp(pt, h.yBodyRotO, h.yBodyRot));
                pan[0].aparte = q.add(-Math.sin(r) * 0.46, 0.17, Math.cos(r) * 0.46).subtract(pan[0].pos);
                pan[0].giroY = (float) Math.toDegrees(r);
            }
        });
        Vec3 o = a ? v(-10.7, Y + 2.15, 0.02) : v(-10.3, Y + 1.75, 0.62);
        Toma t = new Toma(n, 9.5F, x -> {
            double k = suave(0.6, 8.6, x);
            return new Vista(o.add(-0.9 * k, 0.1 * k, 0), v(-6.7 - 0.5 * k, Y + 1.12, -0.24));
        }).fov(a ? 43 : 46);
        t.en(1.0F, () -> marca("sale Cookie corriendo por la mesa"));
        t.en(1.6F, () -> {
            for (var m : Amigos.TODOS.values()) {
                if (m.i < 7) {
                    m.sigueMirar = Amigos.tick + 160;
                    Amigos.luego(m.i * 4 + m.a.nextInt(6), () -> {
                        m.actor.volteo(260);
                        Amigos.mira(m, h == null ? v(-6, Y + 1, 0) : h.position().add(0, 0.2, 0));
                    });
                }
            }
        });
        t.en(roba, () -> {
            marca("se detiene y agarra el pan");
            suena("minecraft:entity.fox.eat", v(-7, y, 0), 0.7F, 1.4F);
        });
        // Pavi223 (norte 3, x = -6.2) y Scardax (norte 4, x = -7.55) están junto al pan
        var s = Amigos.de("Scardax");
        t.en(roba - 1.2F, () -> {
            s.solo = false;
            Amigos.mira(s, v(-7.0, Y + 1.0, -0.3));
        });
        t.en(sigue - 0.18F, () -> {
            Amigos.gesto(s, "agarrar");
            marca("Scardax intenta agarrarlo y no puede");
        });
        t.en(sigue + 1.6F, () -> {
            for (String q : new String[]{"Pavi223", "Shy1y1", "IvoDarkCamera", "Marizux"}) {
                var m = Amigos.de(q);
                Amigos.luego(m.a.nextInt(12), () -> Amigos.gesto(m, "reir"));
            }
            s.solo = true;
            marca("se ríen");
        });
        return t;
    }

    // ------------------------------------------------------------------ F-08 Axel

    private static Toma axel(String n, boolean a) {
        Amigos.sentar(-1);
        grupo("silla_s", false);
        var m = Amigos.de("Axel");
        m.solo = false;
        double x0 = Lugar.lugarX(0);
        for (var l : Cosas.LINTERNAS) {
            if (l.grupo.equals("n0")) {
                l.pos = v(x0 - 0.34, Lugar.MESA, -0.62);
            }
        }
        Toma t = new Toma(n, 9F, x -> {
            double k = suave(0.5, 8.5, x);
            return a ? new Vista(v(x0 + 0.05, Y + 1.72, 1.15 - 0.45 * k), v(x0, Y + 1.50, -1.6)) : new Vista(v(x0 + 1.05 - 0.15 * k, Y + 1.66, 0.85 - 0.35 * k), v(x0 - 0.05, Y + 1.50, -1.55));
        }).fov(48);
        t.en(0.05F, () -> {
            m.actor.volteo(120).mirar(v(x0 - 1.4, Y + 1.55, 0.6));
            Amigos.gesto(m, "reir");
            marca("Axel se ríe");
        });
        t.en(2.9F, () -> m.actor.volteo(60).mirar(v(x0, Y + 1.35, 1.2)));
        t.en(3.9F, () -> {
            m.actor.volteo(34);
            Amigos.mira(m, v(-0.2, Y + 1.36, 0));
            marca("voltea hacia la silla vacía");
        });
        t.en(6.3F, () -> {
            Amigos.gesto(m, "asentir", 0.85F);
            marca("asiente");
        });
        return t;
    }

    // ------------------------------------------------------------------ F-11 y F-12

    private static void manana(double k) {
        hora = (int) Math.round(21600 + (23560 - 21600) * k);
        Cosas.amanece = (float) suave(0.12, 0.95, k);
        Cosas.estrellas = (float) (1 - suave(0.05, 0.6, k));
        Cosas.camino = (float) suave(0.7, 1, k);
    }

    private static void dormidos(boolean todos) {
        String[] d = {"Odette", "Xavierduckyy", "Pavi223", "Hnamiya", "Scardax", "Dani_Waton", "Marizux", "Jadiel"};
        int i = 0;
        for (var m : Amigos.TODOS.values()) {
            m.solo = false;
            m.actor.volteo(60);
            Amigos.mira(m, v(8, Y + 2.2 + 0.3 * (i++ % 3), m.lado * -1));
        }
        for (String q : d) {
            var m = Amigos.de(q);
            // en el ángulo B del amanecer Pavi223 está pegado a la cámara: dormido taparía el cuadro
            if (m != null && (todos || !q.equals("Pavi223"))) {
                m.actor.mirar(v(Lugar.lugarX(m.i), Y + 1.45, 0));
                Amigos.gesto(m, m.a.nextBoolean() ? "dormir" : "dormir2", 0.9F + 0.2F * m.a.nextFloat());
            }
        }
        Amigos.animo = 0;
    }

    private static Toma amanecer(String n, boolean a) {
        Amigos.sentar(0);
        dormido();
        dormidos(a);
        manana(0);
        CUADRO.add(() -> manana(suave(0.8, 8.2, s())));
        Toma t = new Toma(n, 10F, Grabadora.fija(a ? FIN_OJO_A : FIN_OJO_B, a ? FIN_MIRA_A : FIN_MIRA_B)).fov(58);
        t.en(1F, () -> marca("empieza a aclarar"));
        t.en(5F, () -> marca("el cielo ya está rosa y naranja"));
        return t;
    }

    private static Toma tuLinterna(String n, boolean a) {
        Amigos.sentar(0);
        CoreMob d = dormido();
        dormidos(true);
        manana(1);
        Cosas.Linterna l = mia();
        CUADRO.add(() -> l.luz = (float) suave(2.0, 4.4, s()));
        int[] antes = {0};
        CADA.add(() -> {
            int q = (int) Math.round(11 * suave(2.0, 4.4, s()));
            if (q != antes[0]) {
                antes[0] = q;
                Lugar.enServidor(sv -> Lugar.luz(sv, -1, -58, 0, q));
            }
        });
        Toma t = new Toma(n, 10.5F, x -> {
            double k = suave(0.5, 9.5, x);
            return a ? new Vista(v(-4.1 + 0.5 * k, Y + 1.78, 0.10), v(0.6, Y + 1.24, 0.03)) : new Vista(v(-4.75 + 0.5 * k, Y + 1.5, -0.12), v(0.6, Y + 1.36, -0.16));
        }).fov(54);
        t.en(2F, () -> {
            marca("se empieza a prender la linterna");
            suena("minecraft:item.flintandsteel.use", v(-1.3, Y + 1, 0), 0.12F, 0.7F);
        });
        t.en(4.4F, () -> marca("ya está prendida"));
        t.en(4.0F, () -> {
            if (d != null) {
                d.playAction("ojo", 0);
            }
        });
        t.en(5.5F, () -> marca("el dragón abre un ojo"));
        t.en(8.7F, () -> marca("se vuelve a dormir"));
        t.en(9.95F, () -> {
            if (d != null) {
                d.playAction("duerme", 100000);
            }
        });
        t.en(10.4F, () -> Lugar.enServidor(sv -> Lugar.luz(sv, -1, -58, 0, 0)));
        return t;
    }

    // ------------------------------------------------------------------ el mirador: F-09, F-10, F-13

    /** La silla vacía a la orilla del lago (de espaldas), con su linterna en el asiento. */
    static Cosas.Linterna sillaDelMirador(float luz) {
        double x = Amigos.FILA_ATRAS + 0.05;
        int antes = Cosas.COSAS.size();
        Lugar.silla(x, M, -90, true, "toma");
        Cosas.Linterna l = new Cosas.Linterna(v(x + 0.02, Lugar.ASIENTO + 0.08, M), 0.36F, luz, 0.4F);
        l.grupo = "toma";
        Cosas.LINTERNAS.add(l);
        return l;
    }

    private static Toma sueltan(String n, boolean a) {
        Amigos.enElMirador();
        sillaDelMirador(0);
        int k = 0;
        String[] orden = {"Axel", "Odette", "Pavi223", "Xavierduckyy", "Marizux", "Rafa", "Angel", "Ushio", "Hnamiya", "Scardax", "Roier", "Dani_Waton", "Chafet", "Jadiel", "Anyael26", "Shy1y1", "IvoDarkCamera"};
        for (String q : orden) {
            var m = Amigos.de(q);
            float cuando = k == 0 ? 2.0F : 3.7F + (k - 1) * 0.19F + m.a.nextFloat() * 0.12F;
            Cosas.Linterna l = new Cosas.Linterna(m.e().position().add(0.48, 1.12, 0), 0.40F, 1, m.a.nextFloat());
            l.cielo = true;
            Cosas.LINTERNAS.add(l);
            Vec3 mano = l.pos;
            double vz = (m.a.nextDouble() - 0.5) * 0.24, vx = 0.45 + m.a.nextDouble() * 0.3, sube = 0.95 + m.a.nextDouble() * 0.35;
            Amigos.gesto(m, "linterna");
            boolean[] ya = {false};
            CUADRO.add(() -> {
                double d = s() - cuando;
                if (d < 0) {
                    l.pos = mano;
                    return;
                }
                // las manos la suben y luego se va sola
                double manos = suave(0, 1.0, d);
                double solo = Math.max(0, d - 0.75), va = solo * solo / (solo + 1.4);
                l.pos = mano.add(0.06 * manos + vx * va, 0.78 * manos + sube * va, vz * va + 0.10 * Math.sin(d * 1.1 + l.fase * 6) * Math.min(1, solo));
                l.ladeo = (float) (0.06 * Math.sin(d * 1.3 + l.fase * 9));
                l.giro = (float) (0.25 * d * (l.fase - 0.5));
            });
            CADA.add(() -> {
                if (!ya[0] && s() >= cuando) {
                    ya[0] = true;
                    Amigos.gesto(m, "soltar");
                    m.actor.volteo(60).mirar(() -> null);
                    m.actor.mirar(v(26, Y + 9, M + (m.e().getZ() - M) * 1.4));
                    suena("minecraft:block.wool.place", mano, 0.3F, 1.4F);
                    if (cuando < 2.5F) {
                        marca("Axel suelta la suya");
                    }
                }
            });
            k++;
        }
        Toma t = new Toma(n, 10F, x -> {
            double q = suave(1.6, 9.2, x);
            return a ? new Vista(v(-0.2 - 0.8 * q, Y + 1.9, M), v(14, Y + 3.7 + 3.0 * q, M)) : new Vista(v(2.4 - 0.6 * q, Y + 1.25, M + 2.1 - 0.4 * q), v(13, Y + 3.0 + 3.6 * q, M - 0.25));
        }).fov(60);
        t.en(3.7F, () -> marca("los demás, uno por uno"));
        t.en(7.0F, () -> marca("ya van todas en el aire"));
        return t;
    }

    // ---- el 2027

    /** Los trazos de cada número en una casilla de 1 de ancho por 1.6 de alto (y hacia arriba). */
    private static List<double[]> trazo(char c, int cuantas) {
        List<double[]> p = new ArrayList<>();
        if (c == '0') {
            for (int i = 0; i <= 60; i++) {
                double a = Math.PI * 2 * i / 60;
                p.add(new double[]{0.5 + 0.46 * Math.sin(a), 0.8 + 0.78 * Math.cos(a)});
            }
        } else if (c == '2') {
            for (int i = 0; i <= 30; i++) {
                double a = Math.toRadians(-80 + 215.0 * i / 30);
                p.add(new double[]{0.5 + 0.44 * Math.sin(a), 1.14 + 0.44 * Math.cos(a)});
            }
            p.add(new double[]{0.04, 0.03});
            p.add(new double[]{0.98, 0.03});
        } else {
            p.add(new double[]{0.03, 1.57});
            p.add(new double[]{0.97, 1.57});
            p.add(new double[]{0.62, 0.8});
            p.add(new double[]{0.36, 0.02});
        }
        double total = 0;
        for (int i = 1; i < p.size(); i++) {
            total += Math.hypot(p.get(i)[0] - p.get(i - 1)[0], p.get(i)[1] - p.get(i - 1)[1]);
        }
        List<double[]> r = new ArrayList<>();
        int n = c == '0' ? cuantas : cuantas - 1;
        for (int k = 0; k < cuantas; k++) {
            double d = total * k / n;
            for (int i = 1; i < p.size(); i++) {
                double l = Math.hypot(p.get(i)[0] - p.get(i - 1)[0], p.get(i)[1] - p.get(i - 1)[1]);
                if (d <= l || i == p.size() - 1) {
                    double q = Math.min(1, d / l);
                    r.add(new double[]{Mth.lerp(q, p.get(i - 1)[0], p.get(i)[0]), Mth.lerp(q, p.get(i - 1)[1], p.get(i)[1])});
                    break;
                }
                d -= l;
            }
        }
        return r;
    }

    /** Las linternas que forman 2027: suben desde la orilla y se acomodan entre los 1 y los 7.6 s. {@code desde}: a qué segundo empieza. */
    private static void formar(boolean cerca, float desde) {
        double x = 74, casilla = cerca ? 7.9 : 9.7, junto = casilla * 1.21, base = Y + (cerca ? 9.0 : 5.2);
        String num = "2027";
        int[] cuantas = {26, 28, 26, 21};
        Random a = new Random(2027);
        double ancho = junto * 3 + casilla;
        for (int c = 0; c < 4; c++) {
            for (double[] q : trazo(num.charAt(c), cuantas[c])) {
                Vec3 meta = v(x + (a.nextDouble() - 0.5) * 0.8, base + q[1] * casilla, M - ancho / 2 + c * junto + q[0] * casilla);
                Vec3 ini = v(30 + a.nextDouble() * 34, Y + 2 + a.nextDouble() * 9, M + (a.nextDouble() - 0.5) * 34);
                Vec3 medio = v((ini.x + meta.x) / 2, Math.max(ini.y, meta.y) * 0.4 + meta.y * 0.6 + 3 + a.nextDouble() * 5 + 0, (ini.z + meta.z) / 2 + (a.nextDouble() - 0.5) * 9);
                Cosas.Linterna l = new Cosas.Linterna(ini, 1.02F, 1, a.nextFloat());
                l.cielo = true;
                Cosas.LINTERNAS.add(l);
                float t0 = desde + 0.0F + a.nextFloat() * 1.6F, dura = 5.6F + a.nextFloat() * 1.0F;
                CUADRO.add(() -> {
                    double t = s() - (desde < 0 ? desde : 0), k = suave(0, 1, (s() - t0) / dura);
                    Vec3 p = ini.lerp(medio, k).lerp(medio.lerp(meta, k), k);
                    double m = 0.55 * (1 - k) + 0.05;
                    l.pos = p.add(0, m * Math.sin(t * 0.9 + l.fase * 7), m * Math.cos(t * 0.7 + l.fase * 11));
                    l.ladeo = (float) (0.05 * Math.sin(t + l.fase * 8));
                });
            }
        }
    }

    private static Toma numero(String n, boolean a) {
        if (a) {
            Amigos.enElMirador();
            sillaDelMirador(0);
            for (var m : Amigos.TODOS.values()) {
                m.actor.mirar(v(74, Y + 10, M + (m.e().getZ() - M) * 2));
            }
        }
        formar(!a, 0);
        Toma t = new Toma(n, 12F, x -> {
            double k = suave(0.4, 7.4, x);
            return a ? new Vista(v(-1.5 - 1.5 * k, Y + 5.2 + 1.0 * k, M), v(60, Y + 6.5 - 4.4 * k, M)) : new Vista(v(15.6, Y + 1.7, M), v(74, Y + 15 - 4.5 * k, M));
        }).fov(62);
        t.en(0F, () -> marca("las linternas suben"));
        t.en(4F, () -> marca("se empiezan a acomodar"));
        t.en(8.2F, () -> marca("2027 completo y quieto"));
        return t;
    }

    private static Toma fin(String n, boolean a) {
        Amigos.enElMirador();
        Cosas.Linterna l = sillaDelMirador(1);
        for (var m : Amigos.TODOS.values()) {
            m.actor.volteo(50).mirar(v(80, Y + 6, M + (m.e().getZ() - M) * 0.5));
        }
        manana(0.9);
        CUADRO.add(() -> {
            double k = s() / 10;
            hora = (int) Math.round(23400 + 280 * k);
            Cosas.amanece = 1;
            Cosas.estrellas = 0;
            Cosas.camino = 1;
        });
        var ax = Amigos.de("Axel");
        Toma t = new Toma(n, 10F, x -> {
            double k = suave(0.6, 9.4, x);
            return a ? new Vista(v(3.0 - 5.6 * k, Y + 1.7 + 0.5 * k, M), v(20, Y + 3.4 + 2.2 * k, M)) : new Vista(v(2.2 - 4.6 * k, Y + 3.5 + 0.6 * k, M), v(20, Y + 3.0 + 1.6 * k, M));
        }).fov(60);
        t.en(3F, () -> {
            ax.actor.volteo(50).mirar(v(Amigos.FILA_ATRAS, Y + 1.0, M));
            marca("Axel voltea a ver la silla");
        });
        t.en(5.4F, () -> ax.actor.volteo(50).mirar(v(80, Y + 6, M)));
        return t;
    }
}
//#endif
