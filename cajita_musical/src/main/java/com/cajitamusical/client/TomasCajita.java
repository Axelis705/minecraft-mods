package com.cajitamusical.client;

import com.axeliscore.AxelisCore;
import com.axeliscore.shaders.client.ShadersCore;
import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Grabadora.Camara;
import com.axeliscore.video.client.Grabadora.Toma;
import com.axeliscore.video.client.Grabadora.Vista;
import com.cajitamusical.Escenario;
import com.cajitamusical.Tiempos;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static com.cajitamusical.Tiempos.suave;

/** Las fotos y las tomas del video de la cajita (solo corre al grabar, con {@code -Daxcore.grabar=si}). */
final class TomasCajita {
    private TomasCajita() {
    }

    private static final Minecraft MC = Minecraft.getInstance();
    static final BlockPos CAJA = new BlockPos(0, -60, 0);
    static final Direction F = Direction.WEST;
    private static Cuento c;
    /** Lo que mueve la toma en cada cuadro (con el segundo que va). */
    private static Consumer<Float> guion = s -> {
    };
    private static final List<Persona> GENTE = new ArrayList<>();

    static void registrar() {
        if (Grabadora.ACTIVA) {
            ClientTest.scenario("cajita", TomasCajita::todas);
            ClientTest.scenario("cajita_juego", TomasCajita::juego);
        }
    }

    static float s() {
        return Math.max(0, Grabadora.segundo());
    }

    static void marca(String q) {
        AxelisCore.LOGGER.info("TOMA_MARCA {} {}", String.format(Locale.ROOT, "%.2f", Grabadora.segundo()), q);
    }

    /** Un punto del lugar: a lo largo del camino, a la derecha y de alto. */
    static Vec3 v(double s, double w, double y) {
        return c.en(s, w, y);
    }

    private static void limpiar() {
        GENTE.forEach(Persona::quitar);
        GENTE.clear();
        caricia = 0;
        Final.vuelo = 0;
        PASO[0] = PASO[1] = 0;
        Cliente.cartaEn = null;
        Cuento.DESPEJAR.clear();
        guion = s -> {
        };
        if (c != null) {
            c.deshacer();
        }
        c = new Cuento(MC.level, CAJA, F);
        Cliente.guion = c;
        Cliente.sinMelodia = true;
    }

    static Persona gente(int i) {
        Persona p = new Persona(c, i);
        GENTE.add(p);
        return p;
    }

    /** Cámara que va de un lado a otro, despacio, con arranque y frenado muy suaves. */
    static Camara cam(Vec3 a, Vec3 b, Vec3 ma, Vec3 mb, float dura) {
        return s -> {
            double k = s / dura;
            k = Mth.clamp(k, 0, 1);
            k = k * k * (3 - 2 * k) * 0.45 + 0.55 * k;
            return new Vista(a.lerp(b, k), ma.lerp(mb, k));
        };
    }

    interface Prepara {
        Toma de(String n, boolean a);
    }

    private static void una(ClientTest.Script t, String n, boolean a, Prepara p) {
        if (!Grabadora.quiere(n)) {
            return;
        }
        Toma[] q = {null};
        t.add("antes " + n, 1500, () -> {
            limpiar();
            q[0] = p.de(n, a);
            AxelisCore.LOGGER.info("TOMA_MARCA -1 {}", n);
        });
        t.add("graba " + n, 5000, () -> {
            Toma x = q[0];
            // el viento, bajito, toda la toma
            for (float f = 0; f < 20; f += 9.5F) {
                x.en(f, () -> Sonidos.en(com.cajitamusical.CajitaMusical.S_VIENTO.get(), MC.gameRenderer.getMainCamera().getPosition(), 0.22F, 1));
            }
            Grabadora.grabar(x.sinDestellos().sinAvisos());
        });
        t.waitFor("grabó " + n, 100 * 60 * 1000L, () -> !Grabadora.ocupada());
        t.add("suelta " + n, 300, Grabadora::soltar);
    }

    private static void ab(ClientTest.Script t, String n, Prepara p) {
        una(t, n + "A", true, p);
        una(t, n + "B", false, p);
    }

    private static void todas(ClientTest.Script t) {
        t.add("registrar", 500, () -> {
            // al grabar, los pedazos de mundo que cambian se preparan en el mismo cuadro
            MC.options.prioritizeChunkUpdates().set(net.minecraft.client.PrioritizeChunkUpdates.NEARBY);
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (TickEvent.RenderTickEvent e) -> {
                if (e.phase == TickEvent.Phase.START && MC.level != null && c != null) {
                    float s = s();
                    guion.accept(s);
                    GENTE.forEach(p -> p.actualizar(s));
                    pasos(s);
                }
            });
            ShadersCore.calidad(2);
            ShadersCore.prender(true);
        });
        for (String x : new String[]{"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "gamerule randomTickSpeed 0", "gamerule sendCommandFeedback false",
                "gamerule announceAdvancements false", "difficulty peaceful", "time set 8200", "weather clear 1000000", "gamemode spectator @a"}) {
            t.cmd(x);
        }
        t.cmd("tp @a -22 -52 24 90 10");
        t.add("el lugar", 9000, () -> {
            var sv = MC.getSingleplayerServer();
            sv.execute(() -> Escenario.construir(sv.overworld(), CAJA, F, 95));
        });
        t.add("que cargue", 14000, () -> {
        });
        t.add("lo de lejos", 6000, () -> {
        });
        ab(t, "C-01", TomasCajita::c01);
        ab(t, "C-02", TomasCajita::c02);
        ab(t, "C-03", TomasCajita::c03);
        ab(t, "C-04", TomasCajita::c04);
        ab(t, "C-05", TomasCajita::c05);
        ab(t, "C-06", TomasCajita::c06);
        ab(t, "C-07", TomasCajita::c07);
        ab(t, "C-08", TomasCajita::c08);
        ab(t, "C-09", TomasCajita::c09);
        ab(t, "C-10", TomasCajita::c10);
        ab(t, "C-11", TomasCajita::c11);
        ab(t, "C-12", TomasCajita::c12);
        una(t, "RETRATO", true, TomasCajita::retrato);
        una(t, "MINI-2", true, TomasCajita::mini2);
        una(t, "FOTO-1", true, TomasCajita::foto1);
        una(t, "FOTO-2", true, TomasCajita::foto2);
        una(t, "FOTO-3", true, TomasCajita::foto3);
        t.add("fin", 500, () -> {
            limpiar();
            c.t = -1;
            AxelisCore.LOGGER.info("AUTOTEST_FIN cajita");
        });
    }

    // ------------------------------------------------------------------ las fotos

    /** La cajita abierta: la luz tibia, los dos bailando adentro y las primeras flores. */
    private static Toma foto1(String n, boolean a) {
        guion = s -> c.t = 4.15F + s * 0.4F;
        Cuento.DESPEJAR.add(new double[]{-1.6, 0.4, 2.6});
        gente(0).quieto(0.66, -0.98, 132).gesto(-9, 1, 99, 1, TomasCajita::hincada).mira(-9, 1, s -> v(-0.3, 0, 0.78));
        gente(1).quieto(0.68, 1.02, -132).gesto(-9, 1, 99, 1, TomasCajita::hincado).mira(-9, 1, s -> v(-0.3, 0, 0.82));
        return new Toma(n, 1.0F, cam(v(-3.0, 0.22, 1.12), v(-2.95, 0.21, 1.11), v(0.2, 0.01, 0.70), v(0.2, 0.01, 0.70), 1)).fov(41);
    }

    /** De rodillas en la nieve, con las manos hacia la cajita. */
    static void hincada(Postura p) {
        p.baja = 5.7F;
        p.pdX = 7;
        p.piX = 9;
        p.rodD = 97;
        p.rodI = 99;
        p.pdZ = p.piZ = 3;
        p.troncoX = 9;
        p.bdX = 34;
        p.codoD = 34;
        p.biX = 30;
        p.codoI = 30;
        p.bdZ = p.biZ = -3;
        p.bdY = p.biY = 0;
    }

    static void hincado(Postura p) {
        hincada(p);
        p.bdX = 22;
        p.codoD = 26;
        p.biX = 26;
        p.codoI = 40;
    }

    /** La ola a la mitad: ellos entre las flores y, al fondo, todavía el invierno. */
    private static Toma foto2(String n, boolean a) {
        guion = s -> c.t = 6.35F + s * 0.4F;
        gente(0).quieto(-1.7, -0.75, 6).mira(-9, 1, s -> v(14, -8, 3.5));
        gente(1).quieto(-1.8, 0.55, -4).mira(-9, 1, s -> v(16, 2, 3));
        return new Toma(n, 1.0F, cam(v(-10.5, 0.8, 7.0), v(-10.45, 0.8, 6.98), v(8, -0.4, 1.9), v(8, -0.4, 1.9), 1)).fov(64);
    }

    /** Los nombres en el cielo y en el lago. */
    private static Toma foto3(String n, boolean a) {
        guion = s -> {
            c.t = 60 + s * 0.4F;
            c.avance = Tiempos.LARGO;
            c.hito[0] = c.hito[1] = c.hito[2] = 40 + s;
            c.fin = 16.2F + s * 0.4F;
            c.recuerdos.perroGuion = () -> {
                c.recuerdos.perroEn = v(33.2, 1.45, 0);
                c.recuerdos.perroGiro = (float) Math.toDegrees(Math.atan2(-F.getStepX(), F.getStepZ())) - 8;
                c.recuerdos.perro.sentado = 1;
                c.recuerdos.perro.t = c.t;
                c.recuerdos.perro.cabezaX = -18;
            };
            c.fin = 16.2F + s * 0.4F;
        };
        gente(0).quieto(33, -0.42, 3).mira(-9, 1, s -> v(82, 0, 17));
        gente(1).quieto(33, 0.42, -3).mira(-9, 1, s -> v(82, 0, 15));
        return new Toma(n, 1.0F, cam(v(26.2, 0, 5.0), v(26.3, 0, 5.0), v(60, 0, 4.2), v(60, 0, 4.2), 1)).fov(77);
    }

    /** Cuántos bloques ve distintos este cliente respecto al mundo de verdad. */
    private static int distintos() {
        var sv = MC.getSingleplayerServer().overworld();
        int n = 0;
        java.util.Map<String, Integer> pares = new java.util.HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(CAJA.offset(-46, -3, -46), CAJA.offset(46, 24, 46))) {
            var a = MC.level.getBlockState(p);
            var b = sv.getBlockState(p);
            // (la nieve que sigue cayendo de verdad no cuenta)
            if (a != b && !b.is(net.minecraft.world.level.block.Blocks.SNOW)) {
                n++;
                String k = a + " <- " + b;
                pares.merge(k, 1, Integer::sum);
            }
        }
        pares.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(6).forEach(e -> AxelisCore.LOGGER.info("JUEGO   {} x{}", e.getKey(), e.getValue()));
        return n;
    }

    private static void clic() {
        MC.gameMode.useItemOn(MC.player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(CAJA), Direction.UP, CAJA, false));
    }

    /** Prueba del mod jugando de verdad: abrir con clic, caminar hasta el lago, y cerrar. */
    private static void juego(ClientTest.Script t) {
        t.add("shaders", 500, () -> {
            ShadersCore.calidad(2);
            ShadersCore.prender(true);
        });
        for (String x : new String[]{"gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "difficulty peaceful", "time set 8200", "weather rain 1000000", "gamemode creative @a"}) {
            t.cmd(x);
        }
        t.add("el lugar", 9000, () -> {
            var sv = MC.getSingleplayerServer();
            sv.execute(() -> Escenario.construir(sv.overworld(), CAJA, F, 95));
        });
        t.add("va", 700, () -> t.cmd("tp @a 2.6 -60 0.5 90 22"));
        t.add("espera", 9000, () -> AxelisCore.LOGGER.info("JUEGO antes: {} distintos", distintos()));
        t.shot2("j00_cerrada");
        t.add("abre", 1700, TomasCajita::clic);
        t.shot2("j01_abriendo");
        t.add("ola", 2500, () -> {
        });
        t.shot2("j02_ola");
        t.add("ola2", 6000, () -> AxelisCore.LOGGER.info("JUEGO en la ola: {} distintos", distintos()));
        t.shot2("j03_flores");
        double[][] ruta = {{3, 0}, {6, 0}, {9, 0}, {12, 0}, {15, 0}, {18, 0}, {21, 0}, {24, 0}, {27, 0}, {30, 0}, {33, 0}};
        int k = 4;
        for (double[] r : ruta) {
            t.add("va", 300, () -> t.cmd(String.format(Locale.ROOT, "tp @a %.1f -60 %.1f 90 5", 0.5 - r[0], 0.5 - Cuento.curva(r[0]))));
            t.add("camina", 2600, () -> {
            });
            t.shot2(String.format(Locale.ROOT, "j%02d_s%d", k++, (int) r[0]));
        }
        t.add("va", 700, () -> t.cmd("tp @a -32.5 -60 0.5 90 -14"));
        t.add("noche", 14000, () -> {
        });
        t.shot2("j20_nombres");
        t.add("carta", 12000, () -> {
        });
        t.shot2("j21_carta");
        t.add("va", 700, () -> t.cmd("tp @a 2.6 -60 0.5 90 22"));
        t.add("cierra", 1300, TomasCajita::clic);
        t.shot2("j22_cerrando");
        t.add("cerrada", 6000, () -> {
        });
        t.add("cuenta", 500, () -> {
            int n = distintos();
            AxelisCore.LOGGER.info("JUEGO al cerrar: {} distintos", n);
            t.check(n == 0, "al cerrar, el mundo queda igual (" + n + " distintos)");
            t.check(MC.level.getDayTime() % 24000 == 8200, "la hora regresa (" + MC.level.getDayTime() % 24000 + ")");
        });
        t.add("reposa", 14000, () -> AxelisCore.LOGGER.info("JUEGO lluvia {}", MC.level.getRainLevel(1)));
        t.shot2("j23_igual");
        t.add("mas", 45000, () -> AxelisCore.LOGGER.info("JUEGO fps {}", MC.getFps()));
        t.shot2("j24_despues");
        t.add("fin", 500, () -> AxelisCore.LOGGER.info("AUTOTEST_FIN cajita_juego"));
    }

    // ------------------------------------------------------------------ ayudas de las tomas

    private static final float[] PASO = new float[2];

    /** Las pisadas, al ritmo de cada quien. */
    private static void pasos(float s) {
        for (Persona p : GENTE) {
            float d = p.distancia(s) / 0.81F;
            if ((int) d != (int) PASO[p.quien] && s > 0.05F && d - PASO[p.quien] < 2 && d > PASO[p.quien]) {
                Vec3 q = p.pies(s);
                MC.level.playLocalSound(q.x, q.y, q.z, c.t > 6 ? net.minecraft.sounds.SoundEvents.GRASS_STEP : net.minecraft.sounds.SoundEvents.SNOW_STEP, net.minecraft.sounds.SoundSource.PLAYERS, 0.16F,
                        0.92F + 0.1F * p.quien, false);
            }
            PASO[p.quien] = d;
        }
    }

    /** De 0 a 1 a velocidad pareja, arrancando y frenando en {@code r} segundos. */
    static double anda(float a, float b, float r, float t) {
        double v = 1 / (b - a - r), x = t - a, T = b - a;
        if (x <= 0) {
            return 0;
        }
        if (x >= T) {
            return 1;
        }
        // rampas con curva de coseno: la velocidad no tiene picos
        if (x < r) {
            return v * (x / 2 - r / (2 * Math.PI) * Math.sin(Math.PI * x / r));
        }
        if (x > T - r) {
            double y = T - x;
            return 1 - v * (y / 2 - r / (2 * Math.PI) * Math.sin(Math.PI * y / r));
        }
        return v * (x - r / 2);
    }

    static double mez(double a, double b, double k) {
        return a + (b - a) * k;
    }

    /** El punto entre los ojos del otro. */
    private static Persona.Punto a(int quien) {
        return s -> GENTE.get(quien).ojos(s);
    }

    private static void perro(double s, double w, float giro, float sentado, float corre, float fase, float t) {
        var r = c.recuerdos;
        r.perroEn = v(s, w, 0);
        r.perroEn = new Vec3(r.perroEn.x, c.piso(r.perroEn.x, r.perroEn.z), r.perroEn.z);
        r.perroGiro = (float) Math.toDegrees(Math.atan2(-F.getStepX(), F.getStepZ())) + giro;
        r.perro.sentado = sentado;
        r.perro.corre = corre;
        r.perro.fase = fase;
        r.perro.t = t;
        r.perro.lengua = 1;
    }

    /** Ya es de tarde y todo floreció; {@code s} del camino andado. */
    private static void tarde(float s, double avance) {
        c.t = 22 + s;
        c.avance = (float) avance;
    }

    private static void punta(Postura p) {
        // señala con el brazo derecho, al frente y un poco abajo
        p.bdX = 66;
        p.bdZ = 6;
        p.codoD = 6;
        p.troncoX = 4;
    }

    // ------------------------------------------------------------------ las tomas

    /** GANCHO: la ve, voltea con él, él asiente, la abre; sale la luz y la ola viene hacia la cámara. */
    private static Toma c01(String n, boolean a) {
        float abre = 7.0F;
        guion = s -> c.t = s < abre ? -1 : s - abre;
        Cuento.DESPEJAR.add(new double[]{-2.4, -0.6, 3.0});
        Persona ella = gente(0).quieto(0.72, -0.86, 140), el = gente(1).quieto(0.74, 0.90, -140);
        ella.gesto(-9, 1, 99, 1, TomasCajita::hincada).gesto(5.7F, 1.0F, 8.7F, 1.5F, p -> {
            hincada(p);
            // las manos a la tapa
            p.troncoX = 17;
            p.bdX = 62;
            p.codoD = 12;
            p.biX = 56;
            p.codoI = 14;
            p.bdZ = -8;
            p.biZ = -14;
        });
        el.gesto(-9, 1, 99, 1, TomasCajita::hincado).gesto(3.75F, 0.32F, 4.1F, 0.34F, p -> {
            hincado(p);
            p.cabezaX = 15;
        }).gesto(4.45F, 0.30F, 4.78F, 0.42F, p -> {
            hincado(p);
            p.cabezaX = 12;
        });
        Persona.Punto caja = s -> v(-0.25, 0, 0.62);
        ella.mira(-9, 1, caja).mira(2.0F, 0.75F, a(1)).mira(5.3F, 0.8F, caja).mira(10.2F, 1.0F, s -> v(-1.5, 0.4, 1.0));
        el.mira(-9, 1, caja).mira(2.5F, 0.7F, a(0)).mira(5.9F, 0.9F, caja);
        el.gesto(8.6F, 0.9F, 99, 1, p -> {
            hincado(p);
            p.troncoX = 13;
        });
        return a ? new Toma(n, 14, cam(v(-5.3, 0.12, 1.25), v(-4.55, 0.10, 1.08), v(0.3, 0.01, 0.72), v(0.3, 0.01, 0.72), 14)).fov(36)
                : new Toma(n, 14, cam(v(-4.3, -2.7, 0.55), v(-3.9, -2.0, 0.75), v(0.4, 0.02, 0.72), v(0.4, 0.02, 0.70), 14)).fov(37);
    }

    /** La ola desde arriba. */
    private static Toma c02(String n, boolean a) {
        guion = s -> c.t = 1.0F + s * 0.95F;
        gente(0).quieto(-1.25, -0.5, 4).mira(1.5F, 1.4F, s -> v(10, -7, 2)).mira(5.2F, 1.4F, s -> v(16, 5, 3));
        gente(1).quieto(-1.3, 0.55, -3).mira(2.3F, 1.5F, s -> v(12, 6, 2)).mira(6.4F, 1.4F, a(0));
        return a ? new Toma(n, 11, cam(v(-17, 2, 17), v(-20, 1, 22), v(3.5, 0, 0), v(7, 0, 0), 11)).fov(62)
                : new Toma(n, 11, cam(v(-6, 13, 26), v(-9, 9, 28), v(3, 0, 0), v(4, 0, 0), 11)).fov(66);
    }

    /** A ras del suelo: la ola llega y pasa por encima. */
    private static Toma c03(String n, boolean a) {
        guion = s -> c.t = 1.6F + s * 0.72F;
        Cuento.DESPEJAR.add(a ? new double[]{13.4, 0.9, 0.9} : new double[]{8.3, 1.4, 0.8});
        gente(0).quieto(-1.0, -0.5, 4);
        gente(1).quieto(-1.05, 0.55, -3);
        // (A) de frente a la cajita; (B) de espaldas, y se ve cómo la ola se va hacia el lago
        return a ? new Toma(n, 10, cam(v(13.6, 0.8, 0.34), v(13.1, 0.9, 0.42), v(0, 0, 1.25), v(0, 0, 1.35), 10)).fov(58)
                : new Toma(n, 10, cam(v(8.0, 1.5, 0.36), v(8.6, 1.4, 0.55), v(24, -3.0, 2.2), v(24, -3.4, 2.9), 10)).fov(60);
    }

    /** El árbol seco se llena de hojas rosas, de abajo hacia arriba. */
    private static Toma c04(String n, boolean a) {
        guion = s -> c.t = s < 1 ? 4.75F + s * 0.5F : 5.25F + (s - 1) * 0.44F;
        return a ? new Toma(n, 11, cam(v(25.2, -4.4, 1.5), v(26.0, -4.0, 2.2), v(15.3, -11, 4.2), v(15.3, -11, 5.8), 11)).fov(60)
                : new Toma(n, 11, cam(v(4.2, -4.6, 1.3), v(3.2, -4.0, 1.9), v(15, -10.7, 4.0), v(15, -10.7, 5.6), 11)).fov(58);
    }

    /** Las figuritas bailando. */
    private static Toma c05(String n, boolean a) {
        guion = s -> c.t = 9 + s;
        Cuento.DESPEJAR.add(new double[]{-1, 0, 2.2});
        return a ? new Toma(n, 10, cam(v(-1.02, -0.34, 0.74), v(-0.88, 0.30, 0.70), v(0, 0, 0.475), v(0, 0, 0.475), 10)).fov(30)
                : new Toma(n, 10, cam(v(-0.80, 0.62, 0.98), v(-0.70, 0.36, 0.84), v(0.02, 0, 0.45), v(0.02, 0, 0.47), 10)).fov(32);
    }

    /** ELLA de frente: mira alrededor mientras atrás todo cambia; voltea con él, emocionada, y señala las flores. */
    private static Toma c06(String n, boolean a) {
        guion = s -> c.t = 1.9F + s * 0.86F;
        Cuento.DESPEJAR.add(new double[]{4.0, 0.3, 2.6});
        Cuento.DESPEJAR.add(new double[]{6.0, -1.0, 1.4});
        Persona ella = gente(0).quieto(6.6, 0, 178), el = gente(1).quieto(6.15, -0.96, 146);
        ella.mira(-9, 1, s -> v(0, 0, 0.8)).mira(2.0F, 1.0F, s -> v(3.5, 5, 3.6)).mira(3.7F, 1.3F, s -> v(4, -6, 4.6)).mira(5.5F, 0.9F, a(1)).mira(7.7F, 0.9F, s -> v(5.0, 3.0, 0.5)).mira(9.9F, 0.9F, a(1));
        ella.gesto(2.2F, 0.8F, 5.6F, 0.9F, p -> {
            // las manos al pecho, sorprendida
            p.bdX = 48;
            p.codoD = 98;
            p.bdZ = -16;
            p.biX = 44;
            p.codoI = 100;
            p.biZ = -16;
            p.troncoX = -4;
        }).gesto(6.7F, 0.7F, 10.3F, 1.0F, p -> {
            p.biX = 26;
            p.biZ = 62;
            p.codoI = 4;
            p.bdX = 26;
            p.codoD = 78;
            p.bdZ = -8;
            p.troncoX = 4;
        });
        el.mira(-9, 1, s -> v(0, 0, 0.8)).mira(2.9F, 1.3F, s -> v(4, -8, 4)).mira(5.9F, 0.9F, a(0)).mira(8.3F, 0.9F, s -> v(5.0, 3.0, 0.5)).mira(10.4F, 0.9F, a(0));
        return a ? new Toma(n, 13, cam(v(2.7, 0.05, 1.50), v(3.15, -0.05, 1.50), v(6.6, -0.06, 1.38), v(6.6, -0.40, 1.38), 13)).fov(52)
                : new Toma(n, 13, cam(v(3.1, 1.9, 1.25), v(3.5, 1.5, 1.35), v(6.5, -0.38, 1.36), v(6.5, -0.42, 1.38), 13)).fov(50);
    }

    private static Persona camina(int i, double s0, double s1, float t0, float t1, double lado) {
        return gente(i).camino(s -> {
            double x = mez(s0, s1, anda(t0, t1, 1.1F, s)), w = Cuento.curva(x) + lado, d = (Cuento.curva(x + 0.1) - Cuento.curva(x - 0.1)) / 0.2;
            return new double[]{x, w, Math.toDegrees(Math.atan(d))};
        });
    }

    /** Caminan de espaldas y los faroles se prenden a su paso. */
    private static Toma c07(String n, boolean a) {
        Persona ella = camina(0, 5.2, 19.0, -1.2F, 11.6F, -0.48), el = camina(1, 4.9, 18.5, -1.0F, 11.9F, 0.50);
        guion = s -> tarde(s, ella.camino.en(s)[0]);
        ella.mira(1.6F, 1.0F, s -> v(8, -4, 2.2)).mira(4.0F, 1.0F, s -> v(ella.camino.en(s)[0] + 5, 0, 1.6)).mira(6.3F, 0.9F, a(1)).mira(9.0F, 1.0F, s -> v(24, 0, 1.8));
        el.mira(2.6F, 1.1F, s -> v(10, 4, 2.2)).mira(5.0F, 1.1F, s -> v(el.camino.en(s)[0] + 6, 0, 1.6)).mira(7.0F, 0.8F, a(0)).mira(9.8F, 1.0F, s -> v(24, 0, 1.8));
        double x0 = a ? 0.8 : -0.6, x1 = a ? 13.4 : 13.6, y = a ? 1.75 : 3.1;
        Camara k = s -> {
            double x = mez(x0, x1, anda(-1.4F, 12.2F, 1.5F, s)), w = Cuento.curva(Math.max(0, x + 2)) * 0.6 + (a ? 0 : 1.1);
            return new Vista(v(x, w, y), v(x + 7, Cuento.curva(x + 6) * 0.7, a ? 1.45 : 0.9));
        };
        return new Toma(n, 11, k).fov(a ? 56 : 60);
    }

    /** Ella se detiene, señala la banca, voltea con él; la banca se arma. */
    private static Toma c08(String n, boolean a) {
        Persona ella = camina(0, 6.2, 8.6, -0.9F, 2.4F, 0.50), el = camina(1, a ? 4.7 : 6.0, a ? 7.0 : 8.3, -0.7F, 2.9F, a ? -1.25 : -0.80);
        for (Persona p : GENTE) {
            Persona.Camino k = p.camino;
            float t0 = p.quien == 0 ? 2.1F : 3.0F;
            p.camino(s -> {
                double[] q = k.en(s);
                q[2] = mez(q[2], p.quien == 0 ? 66 : 40, suave(t0, t0 + 1.3F, s));
                return q;
            });
        }
        guion = s -> {
            tarde(s, 9);
            c.hito[0] = s < 3.4F ? -1 : s - 3.4F;
        };
        Persona.Punto b = s -> v(10, 4.7, 0.9);
        ella.mira(1.8F, 0.9F, b).mira(8.0F, 0.9F, a(1)).mira(11.0F, 0.9F, b);
        el.mira(2.9F, 1.0F, b).mira(8.5F, 0.8F, a(0)).mira(11.6F, 0.9F, b);
        ella.gesto(2.7F, 0.8F, 5.6F, 1.0F, TomasCajita::punta);
        Cuento.DESPEJAR.add(new double[]{a ? 3.4 : 13.0, a ? -1.6 : 5.0, 1.7});
        Cuento.DESPEJAR.add(new double[]{8.4, 3.8, 1.9});
        return a ? new Toma(n, 13, cam(v(3.0, -1.9, 1.95), v(3.5, -1.6, 1.85), v(9.4, 2.3, 1.35), v(9.6, 2.5, 1.45), 13)).fov(60)
                : new Toma(n, 13, cam(v(14.3, 5.75, 1.45), v(13.8, 5.5, 1.5), v(9.6, 3.2, 1.15), v(9.6, 3.2, 1.2), 13)).fov(62);
    }

    /** El perrito: por dónde anda en cada segundo. */
    private static double[] corre(float s) {
        // llega corriendo del fondo, da dos vueltas y media alrededor de los dos y se sienta frente a ella
        float t1 = 4.0F, t2 = 9.0F;
        double cs = 16.6, r = 1.55, a0 = 0.35;
        if (s < t1) {
            double k = 1 - s / t1, x = cs + Math.cos(a0) * r, w = Math.sin(a0) * r;
            // entra tangente al círculo
            double tx = Math.sin(a0), tw = -Math.cos(a0), L = 6.1 * t1;
            double u = k * L;
            return new double[]{x + tx * u * 0.42 + 0.9 * k * k * L * 0.42, w + tw * u * 0.62 - 1.6 * k * k * 2.2 * (1 - k)};
        }
        double v0 = 6.1 / r * 0.72, T = t2 - t1, x = Math.min(1, (s - t1) / T);
        // va soltando velocidad hasta quedar enfrente
        double an = a0 + v0 * T * (x - x * x * x / 3) * 1.0;
        double total = a0 + v0 * T * (2 / 3.0), fin = Math.PI * 2 * Math.round(total / (Math.PI * 2)) - 1.208;
        an = a0 + (an - a0) * (fin - a0) / (total - a0);
        double rr = r - 0.16 * suave(t2 - 2.2F, t2, s);
        return new double[]{cs + Math.cos(an) * rr, Math.sin(an) * rr};
    }

    /** El perrito llega, da vueltas contento y ella se agacha a acariciarlo. */
    private static Toma c09(String n, boolean a) {
        gente(0).camino(s -> new double[]{16.6, -0.42, mez(2, -52, suave(8.6F, 10.0F, s))});
        gente(1).quieto(a ? 16.5 : 15.85, a ? 0.48 : 0.15, a ? -4 : -14);
        float[] dist = new float[1700], giro = new float[1700];
        for (int i = 0; i < dist.length; i++) {
            double[] p = corre((i - 1) / 100F), q = corre((i + 1) / 100F);
            double dx = q[0] - p[0], dw = q[1] - p[1], d = Math.hypot(dx, dw);
            float g = d < 2e-4 ? giro[Math.max(0, i - 1)] : (float) Math.toDegrees(Math.atan2(dw, dx));
            giro[i] = i == 0 ? g : giro[i - 1] + Mth.wrapDegrees(g - giro[i - 1]) * (d < 0.004 ? 0.02F : 1);
            dist[i] = i == 0 ? 0 : dist[i - 1] + (float) d / 2;
        }
        guion = s -> {
            tarde(s, 17);
            c.hito[0] = 40 + s;
            c.hito[1] = 1 + s;
        };
        c.recuerdos.perroGuion = () -> {
            float s = s();
            int i = Mth.clamp((int) (s * 100), 0, dist.length - 2);
            float k = Math.min(1, s * 100 - i), vel = (dist[i + 1] - dist[i]) * 100;
            double[] p = corre(s);
            // al final voltea hacia ella
            float ya = suave(8.5F, 9.6F, s), g = giro[i] + Mth.wrapDegrees(giro[i + 1] - giro[i]) * k;
            g += Mth.wrapDegrees(118 - g) * ya;
            perro(p[0], p[1], g, suave(9.0F, 9.9F, s), Math.min(1, vel / 3.4F), (dist[i] + (dist[i + 1] - dist[i]) * k) / 1.25F, c.t);
            c.recuerdos.perro.cabezaX = -22 * ya;
            c.recuerdos.perro.cabezaZ = 8 * ya * (float) Math.sin(s * 1.1);
        };
        Persona.Punto pe = s -> c.recuerdos.perroEn.add(0, 0.45, 0);
        GENTE.get(0).mira(-9, 1, s -> v(24, -3, 0.7)).mira(1.2F, 0.8F, pe).mira(11.6F, 0.9F, a(1)).mira(14, 0.8F, pe);
        GENTE.get(1).mira(-9, 1, s -> v(24, -2, 0.7)).mira(1.8F, 0.9F, pe).mira(9.6F, 0.9F, a(0));
        GENTE.get(0).gesto(9.4F, 1.2F, 99, 1, p -> {
            hincada(p);
            p.troncoX = 16;
            p.bdX = 40;
            p.codoD = 30;
            p.biX = 56;
            p.codoI = 14;
            p.biZ = -4;
        });
        // la caricia: la mano va y viene despacio
        caricia = 10.4F;
        GENTE.get(1).gesto(9.9F, 1.1F, 99, 1, p -> {
            p.troncoX = 9;
            p.bdX = p.biX = 14;
            p.codoD = p.codoI = 26;
        });
        Cuento.DESPEJAR.add(new double[]{16.6, 0, 3.2});
        Cuento.DESPEJAR.add(new double[]{a ? 21 : 16.6, a ? -0.8 : -4.2, 2.2});
        return a ? new Toma(n, 14, cam(v(21.6, -0.5, 1.05), v(20.8, -0.9, 1.10), v(16.6, -0.2, 1.0), v(16.7, -0.5, 0.88), 14)).fov(52)
                : new Toma(n, 14, cam(v(17.2, -5.0, 1.45), v(16.1, -4.5, 1.05), v(16.7, -0.1, 0.95), v(16.8, -0.6, 0.80), 14)).fov(54);
    }

    /** Desde qué segundo acaricia (0 = nunca). */
    static float caricia;

    /** El marco se arma y aparece la foto. */
    private static Toma c10(String n, boolean a) {
        gente(0).quieto(24.85, a ? -1.5 : -1.0, -66).mira(-9, 1, s -> v(26, -4.6, 1.5)).mira(8.6F, 0.9F, a(1));
        gente(1).quieto(a ? 27.15 : 28.6, -1.45, -114).mira(-9, 1, s -> v(26, -4.6, 1.6)).mira(9.2F, 0.8F, a(0));
        GENTE.get(0).gesto(5.6F, 0.9F, 99, 1, p -> {
            p.bdX = 46;
            p.codoD = 104;
            p.bdZ = -14;
            p.biX = 42;
            p.codoI = 102;
            p.biZ = -14;
        });
        guion = s -> {
            tarde(s, 25);
            c.hito[0] = 40 + s;
            c.hito[1] = -1;
            c.hito[2] = s < 0.9F ? -1 : (s - 0.9F) * 0.92F;
        };
        Cuento.DESPEJAR.add(new double[]{26, -2.5, 2.4});
        Cuento.DESPEJAR.add(new double[]{26, 2.7, 2.2});
        Cuento.DESPEJAR.add(new double[]{28.6, -2.9, 1.8});
        return a ? new Toma(n, 11, cam(v(26, 2.9, 1.8), v(26, 2.2, 1.75), v(26, -4.6, 1.35), v(26, -4.6, 1.4), 11)).fov(52)
                : new Toma(n, 11, cam(v(27.5, -1.95, 1.05), v(26.9, -1.35, 1.35), v(26, -4.6, 1.45), v(26, -4.6, 1.50), 11)).fov(56);
    }

    private static void juntoPerro(float s) {
        c.recuerdos.perroGuion = () -> {
            perro(33.1, 1.5, -8, 1, 0, 0, c.t);
            c.recuerdos.perro.cabezaX = -20;
            c.recuerdos.perro.cabezaZ = 5 * (float) Math.sin(c.t * 0.5);
        };
    }

    /** Las linternas suben del lago y escriben los nombres. */
    private static Toma c11(String n, boolean a) {
        guion = s -> {
            c.t = 60 + s;
            c.avance = Tiempos.LARGO;
            c.hito[0] = c.hito[1] = c.hito[2] = 40 + s;
            c.fin = 2.7F + s * 1.12F;
            Cliente.cartaEn = new Object[]{Vec3.ZERO, 0F, 0F, 0F};
            juntoPerro(s);
        };
        gente(0).camino(s -> new double[]{33 + 0.42 * anda(10.4F, 11.8F, 0.6F, s), -0.44, mez(2, 14, suave(12.0F, 13.2F, s))});
        gente(1).quieto(33, 0.44, -2);
        Persona.Punto cielo = s -> v(82, 0, mez(3, 19, suave(0.5F, 9.0F, s)));
        GENTE.get(0).mira(-9, 1, cielo).mira(12.1F, 1.0F, a(1));
        GENTE.get(1).mira(-9, 1, cielo).mira(12.9F, 0.9F, a(0));
        return a ? new Toma(n, 15, cam(v(25.6, 0, 4.9), v(26.6, 0, 4.9), v(60, 0, 3.6), v(60, 0, 4.4), 15)).fov(77)
                : new Toma(n, 15, cam(v(27.4, -1.0, 2.6), v(28.4, -0.6, 2.5), v(60, 0, 8.6), v(60, 0, 9.0), 15)).fov(72);
    }

    /** La carta baja, se abre y se lee; al final, hombro con hombro. */
    private static Toma c12(String n, boolean a) {
        float g = (float) Math.toDegrees(Math.atan2(-F.getStepX(), -F.getStepZ()));
        guion = s -> {
            c.t = 80 + s;
            c.avance = Tiempos.LARGO;
            c.hito[0] = c.hito[1] = c.hito[2] = 60 + s;
            c.fin = 24 + s;
            Final.vuelo = 9 + s;
            juntoPerro(s);
            Cliente.cartaEn = new Object[]{v(34.5, 0, 2.58), g, Math.max(0, (s - 0.4F) * 1.08F), 1.0F};
        };
        gente(0).camino(s -> new double[]{33, mez(-0.54, -0.31, anda(11.4F, 12.8F, 0.6F, s)), mez(3, 6, suave(12, 13, s))});
        gente(1).camino(s -> new double[]{33, mez(0.54, 0.32, anda(11.6F, 13.0F, 0.6F, s)), mez(-3, -6, suave(12, 13, s))});
        Persona.Punto carta = s -> v(34.5, 0, mez(6, 2.58, suave(0.4F, 5.2F, s)));
        GENTE.get(0).mira(-9, 1, carta).mira(12.9F, 1.0F, s -> v(82, 0, 19));
        GENTE.get(1).mira(-9, 1, carta).mira(6.4F, 0.9F, a(0)).mira(9.2F, 0.9F, carta).mira(13.3F, 1.0F, s -> v(82, 0, 18));
        // al final ella recarga la cabeza en su hombro
        GENTE.get(0).gesto(13.0F, 1.3F, 99, 1, p -> {
            p.cabezaZ = 13;
            p.troncoZ = 2.5F;
        });
        return a ? new Toma(n, 16, cam(v(30.2, 0, 1.85), v(29.7, 0, 1.95), v(34.5, 0, 2.08), v(34.5, 0, 2.12), 16)).fov(50)
                : new Toma(n, 16, cam(v(31.1, 0.02, 1.5), v(29.5, 0.3, 1.45), v(34.5, 0, 2.42), v(34.5, 0, 2.2), 16)).fov(48);
    }

    /** La foto del marco: los dos juntos, de cerca, con las flores atrás. */
    private static Toma retrato(String n, boolean a) {
        guion = s -> {
            tarde(s, 20);
            c.hito[0] = 40;
        };
        Cuento.DESPEJAR.add(new double[]{10.4, 0, 1.5});
        gente(0).quieto(12.6, -0.34, 172).gesto(-9, 1, 99, 1, p -> {
            p.cabezaZ = -7;
            p.troncoZ = -2;
        }).mira(-9, 1, s -> v(9, 0.1, 1.5));
        gente(1).quieto(12.65, 0.36, -172).gesto(-9, 1, 99, 1, p -> {
            p.cabezaZ = 5;
            p.troncoZ = 2;
        }).mira(-9, 1, s -> v(9, 0, 1.45));
        return new Toma(n, 1, cam(v(10.55, 0.02, 1.52), v(10.55, 0.02, 1.52), v(12.6, 0.02, 1.36), v(12.6, 0.02, 1.36), 1)).fov(44);
    }

    /** Miniatura: los dos en el camino de flores. */
    private static Toma mini2(String n, boolean a) {
        guion = s -> tarde(s, 15);
        Persona ella = camina(0, 13.2, 10.2, -1.5F, 2.5F, -0.46), el = camina(1, 13.4, 10.4, -1.7F, 2.3F, 0.48);
        for (Persona p : GENTE) {
            Persona.Camino k = p.camino;
            p.camino(s -> {
                double[] q = k.en(s);
                q[2] += 180;
                return q;
            });
        }
        ella.mira(-9, 1, s -> v(8, 1.6, 1.5));
        el.mira(-9, 1, a(0));
        Cuento.DESPEJAR.add(new double[]{7.6, 0, 1.4});
        return new Toma(n, 1, cam(v(7.6, 0.25, 1.15), v(7.6, 0.25, 1.15), v(12, 0.1, 1.35), v(12, 0.1, 1.35), 1)).fov(50);
    }
}
