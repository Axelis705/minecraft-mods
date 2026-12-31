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
        Cliente.cartaEn = null;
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
        t.add("graba " + n, 5000, () -> Grabadora.grabar(q[0].sinDestellos().sinAvisos()));
        t.waitFor("grabó " + n, 100 * 60 * 1000L, () -> !Grabadora.ocupada());
        t.add("suelta " + n, 300, Grabadora::soltar);
    }

    private static void todas(ClientTest.Script t) {
        t.add("registrar", 500, () -> {
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (TickEvent.RenderTickEvent e) -> {
                if (e.phase == TickEvent.Phase.START && MC.level != null && c != null) {
                    float s = s();
                    guion.accept(s);
                    GENTE.forEach(p -> p.actualizar(s));
                }
            });
            ShadersCore.calidad(2);
            ShadersCore.prender(true);
        });
        for (String x : new String[]{"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "gamerule randomTickSpeed 0", "gamerule sendCommandFeedback false",
                "gamerule announceAdvancements false", "difficulty peaceful", "time set 8200", "weather rain 1000000", "gamemode spectator @a"}) {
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
        guion = s -> c.t = 3.95F + s * 0.4F;
        gente(0).quieto(0.62, -1.12, 128).gesto(-9, 1, 99, 1, TomasCajita::hincada).mira(-9, 1, s -> v(-0.3, 0, 0.78));
        gente(1).quieto(0.60, 1.18, -126).gesto(-9, 1, 99, 1, TomasCajita::hincado).mira(-9, 1, s -> v(-0.3, 0, 0.82));
        return new Toma(n, 1.0F, cam(v(-2.55, 0.42, 1.02), v(-2.50, 0.40, 1.01), v(0.2, 0.02, 0.66), v(0.2, 0.02, 0.66), 1)).fov(42);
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
        guion = s -> c.t = 5.75F + s * 0.4F;
        gente(0).quieto(-1.7, -0.75, 6).mira(-9, 1, s -> v(14, -8, 3.5));
        gente(1).quieto(-1.8, 0.55, -4).mira(-9, 1, s -> v(16, 2, 3));
        return new Toma(n, 1.0F, cam(v(-9.5, 1.2, 6.4), v(-9.45, 1.2, 6.38), v(7, -0.6, 1.2), v(7, -0.6, 1.2), 1)).fov(62);
    }

    /** Los nombres en el cielo y en el lago. */
    private static Toma foto3(String n, boolean a) {
        guion = s -> {
            c.t = 60 + s * 0.4F;
            c.avance = Tiempos.LARGO;
            c.hito[0] = c.hito[1] = c.hito[2] = 40 + s;
            c.fin = 16.2F + s * 0.4F;
            c.recuerdos.perroGuion = () -> {
                c.recuerdos.perroEn = v(33.2, 1.75, 0);
                c.recuerdos.perroGiro = (float) Math.toDegrees(Math.atan2(-F.getStepX(), F.getStepZ())) - 8;
                c.recuerdos.perro.sentado = 1;
                c.recuerdos.perro.t = c.t;
                c.recuerdos.perro.cabezaX = -18;
            };
            c.fin = 16.2F + s * 0.4F;
        };
        gente(0).quieto(33, -0.42, 3).mira(-9, 1, s -> v(82, 0, 17));
        gente(1).quieto(33, 0.42, -3).mira(-9, 1, s -> v(82, 0, 15));
        return new Toma(n, 1.0F, cam(v(26.2, 0, 5.0), v(26.3, 0, 5.0), v(60, 0, 8.6), v(60, 0, 8.6), 1)).fov(72);
    }

    static float ss(float a, float b, float t) {
        return suave(a, b, t);
    }
}
