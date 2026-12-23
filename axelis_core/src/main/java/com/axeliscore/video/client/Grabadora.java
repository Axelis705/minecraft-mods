//#if MC < 1.20.5
package com.axeliscore.video.client;

import com.axeliscore.AxelisCore;
import com.axeliscore.plat.Reloj;
import com.axeliscore.test.ClientTest;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Event;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Supplier;

/**
 * (Cliente, solo para grabar videos en el CI con {@code -Daxcore.grabar=si}; 1.20.1) Graba tomas del juego de verdad, cuadro por cuadro,
 * a 60 cuadros por segundo (o los de {@code axcore.fps}) <b>con el mundo en movimiento</b>, aunque la computadora dibuje despacio: detiene el reloj del juego
 * ({@code Util.timeSource}, que usan el cliente y el servidor) y del Core ({@link Reloj}) y lo adelanta exactamente 1/60 de segundo por
 * cuadro; antes de dibujar el siguiente espera a que el servidor termine sus ticks. Cada toma queda como JPEG en
 * {@code screenshots/grabar/<toma>/0001.jpg...} con su lista de sonidos ({@code sonidos.txt}: qué sonó, en qué cuadro, dónde y con qué
 * volumen; {@code tools/grabar_audio.py} arma el audio). Entre tomas el mundo se queda detenido hasta {@link #soltar()}.
 * <p>La cámara es una función del tiempo de la toma que dice dónde está el ojo y a dónde mira ({@link Camara}). En primera persona es el
 * jugador (se ve su mano); si no, una cámara invisible. Para grabar al jugador en tercera persona (con su skin, ver {@link Pieles}) se
 * usa {@link Toma#conJugador()} con un {@link Camarografo}; los demás personajes son {@link Actor}es y al jugador se le dirige con
 * {@link Protagonista}.
 * <pre>
 * Grabadora.grabar(new Grabadora.Toma("2-01", 8F, Camarografo.frente(Protagonista::entidad).distancia(3.2F)).conJugador()
 *         .en(1F, () -&gt; Protagonista.get().gesto(Gestos.SALUDAR)));
 * </pre>
 */
public final class Grabadora {
    public static final boolean ACTIVA = "si".equals(System.getProperty("axcore.grabar", ""));
    /** Cuadros por segundo de las tomas (60 por defecto; se cambia con {@code -Daxcore.fps=30}). */
    public static final int FPS = Math.max(20, Math.min(120, Integer.getInteger("axcore.fps", 60)));

    /** Dónde está el ojo y a dónde mira. */
    public record Vista(Vec3 ojo, Vec3 mira) {
    }

    /** La cámara según los segundos que van de la toma (0..duración). Se llama una vez por cuadro, en orden. */
    public interface Camara {
        Vista en(float seg);
    }

    /** Una toma. */
    public static final class Toma {
        final String nombre;
        final float seg;
        final Camara cam;
        boolean primera, textos, calentar = true, sinAvisos, sinMano, conJugador, sinDestellos;
        float fov;
        final List<Object[]> eventos = new ArrayList<>();

        public Toma(String nombre, float seg, Camara cam) {
            this.nombre = nombre;
            this.seg = seg;
            this.cam = cam;
        }

        public String nombre() {
            return nombre;
        }

        /** En primera persona (el jugador es la cámara y se ve su mano). */
        public Toma primeraPersona() {
            primera = true;
            return this;
        }

        /** Que se vea al jugador (tercera persona: la cámara es aparte y el jugador sale en la toma, con su skin). */
        public Toma conJugador() {
            conJugador = true;
            return this;
        }

        /** Que se vean los títulos y los mensajes de la barra (lo demás de la interfaz no). */
        public Toma conTextos() {
            textos = true;
            return this;
        }

        /** En primera persona, pero sin que se vea la mano. */
        public Toma sinMano() {
            sinMano = true;
            return this;
        }

        /** Sin los avisos del Core (tareas cumplidas, regalos) encima de la toma. */
        public Toma sinAvisos() {
            sinAvisos = true;
            return this;
        }

        /** Sin destellos de pantalla (fogonazos blancos de los efectos del Core); los rayos de luz, el confeti y lo demás sí. */
        public Toma sinDestellos() {
            sinDestellos = true;
            return this;
        }

        /** Sigue justo donde se quedó la anterior (sin cuadros de espera). */
        public Toma seguida() {
            calentar = false;
            return this;
        }

        /**
         * Campo de visión de la toma, en grados (Minecraft usa 70; 40-55 se ve "de cine": menos deformado, más cerca; 80-90 abarca
         * más). 0 = el normal.
         */
        public Toma fov(float grados) {
            fov = grados;
            return this;
        }

        /** Algo que pasa a los {@code s} segundos de la toma (en el cliente; para el servidor usar {@link ClientTest.Script#cmd}). */
        public Toma en(float s, Runnable r) {
            eventos.add(new Object[]{s, r, false});
            return this;
        }
    }

    /** Zoom e inclinación en vivo (los cambia la cámara de la toma en cada cuadro): grados de visión (0 = el de la toma) y ladeo en grados. */
    public static float fovVivo, ladeoVivo;

    private static Toma toma;
    private static boolean grabando;
    private static int cuadro, total, espera;
    private static Path dir;
    private static final List<String> SONIDOS = new ArrayList<>();
    private static ArmorStand cam;
    /**
     * Tercera persona ({@link Toma#conJugador()}): la cámara de Minecraft sigue siendo el jugador (así puede caminar y usar cosas; con
     * otra entidad de cámara Minecraft no lo mueve) en vista de tercera persona, y en cada cuadro se pone donde dice la toma.
     */
    private static boolean tercera;
    private static Vista vista;
    private static net.minecraft.client.CameraType tipoAntes;
    private static java.lang.reflect.Method ponerPos;
    private static boolean sinMover;
    private static boolean guiAntes;
    private static volatile int finTick = -1;
    private static final ExecutorService ESCRIBIR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "grabadora-jpeg");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicInteger PENDIENTES = new AtomicInteger();
    /** Las capas de la interfaz de Minecraft que sí se ven con {@link Toma#conTextos()}. */
    private static final Set<String> TEXTOS = Set.of("title_text", "record_overlay", "vignette", "boss_event_progress");
    private static boolean iniciada;

    private Grabadora() {
    }

    /** (Lo llama el Core al arrancar el cliente) Si se pidió grabar, toma el reloj del juego y escucha lo que hace falta. */
    public static void init() {
        ClientTest.scenario(VideoPrueba.ESCENARIO, VideoPrueba::escenario);
        ClientTest.scenario(AndarPrueba.ESCENARIO, AndarPrueba::escenario);
        if (!ACTIVA || iniciada) {
            return;
        }
        iniciada = true;
        // el reloj del juego (cliente y servidor) es el del Core: así se puede detener y adelantar
        Reloj.continuarDesde(Util.getNanos());
        Util.timeSource = Reloj::nanos;
        ClientTest.pausa = Grabadora::ocupada;
        MinecraftForge.EVENT_BUS.addListener(Grabadora::cuadro);
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                finTick = e.getServer().getTickCount();
            }
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.START) {
                Pieles.tick();
            }
        });
        MinecraftForge.EVENT_BUS.addListener((RenderGuiOverlayEvent.Pre e) -> {
            if (grabando && toma != null && (toma.textos || toma.primera)) {
                var id = e.getOverlay().id();
                if (!toma.textos || id.getNamespace().equals("minecraft") && !TEXTOS.contains(id.getPath())) {
                    e.setCanceled(true);
                }
            }
        });
        MinecraftForge.EVENT_BUS.addListener((RenderHandEvent e) -> {
            if (grabando && toma != null && (!toma.primera || toma.sinMano)) {
                e.setCanceled(true);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((RenderLivingEvent.Pre<?, ?> e) -> {
            if (grabando && toma != null && !toma.primera && !toma.conJugador && e.getEntity() == Minecraft.getInstance().player) {
                e.setCanceled(true);
            }
        });
        // sin el contorno negro del bloque que se mira (con F1 tampoco sale)
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderHighlightEvent.Block e) -> {
            if (grabando) {
                e.setCanceled(true);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((RenderNameTagEvent e) -> {
            if (grabando) {
                e.setResult(Event.Result.DENY);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ViewportEvent.ComputeFov e) -> {
            if (grabando && toma != null && e.usedConfiguredFov()) {
                if (fovVivo > 0) {
                    e.setFOV(fovVivo);
                } else if (toma.fov > 0) {
                    e.setFOV(toma.fov);
                }
            }
        });
        MinecraftForge.EVENT_BUS.addListener(Grabadora::sonido);
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, Grabadora::camara);
        AxelisCore.LOGGER.info("AXCORE_GRABAR lista ({} cuadros por segundo)", FPS);
    }

    /** Las tomas que se quieren ({@code -Daxcore.tomas=1-00,1-07}); vacío = todas. */
    private static final Set<String> SOLO = new HashSet<>(Arrays.asList(System.getProperty("axcore.tomas", "").replace(" ", "").split(",")));

    public static boolean quiere(String nombre) {
        return SOLO.isEmpty() || SOLO.contains("") && SOLO.size() == 1 || SOLO.contains(nombre);
    }

    /** ¿Está grabando (o terminando de guardar cuadros)? */
    public static boolean ocupada() {
        return grabando || PENDIENTES.get() > 0;
    }

    /** ¿Está grabando una toma ahora mismo? */
    public static boolean grabando() {
        return grabando;
    }

    /** Segundos que van de la toma que se graba (-1 si no hay). */
    public static float segundo() {
        return grabando ? cuadro / (float) FPS : -1;
    }

    /** Dónde está la cámara de la toma (o la del juego si no se graba). */
    public static Vec3 ojo() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    /**
     * Para los escenarios de prueba: graba la toma (si se pidió con {@code axcore.tomas}) y espera a que termine. Si no se graba, solo
     * sigue (los pasos de la toma no corren).
     */
    public static void grabar(ClientTest.Script t, Toma toma) {
        if (!quiere(toma.nombre)) {
            t.add("sin grabar " + toma.nombre, 50, () -> {
            });
            return;
        }
        t.add("grabar " + toma.nombre, 100, () -> grabar(toma));
        t.waitFor("grabó " + toma.nombre, 40 * 60 * 1000L, () -> !ocupada());
    }

    /** Empieza una toma (el mundo queda detenido al terminar, hasta {@link #soltar()}). */
    public static void grabar(Toma t) {
        Minecraft mc = Minecraft.getInstance();
        if (!ACTIVA || mc.level == null || mc.player == null) {
            return;
        }
        toma = t;
        total = Math.max(2, Math.round(t.seg * FPS));
        cuadro = 0;
        espera = t.calentar ? 45 : 2;
        SONIDOS.clear();
        for (Object[] ev : t.eventos) {
            ev[2] = false;
        }
        dir = net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().resolve("screenshots").resolve("grabar").resolve(t.nombre);
        try {
            Files.createDirectories(dir);
        } catch (Exception e) {
            AxelisCore.LOGGER.warn("AXCORE_GRABAR no se pudo crear {}", dir);
        }
        if (cam == null || cam.level() != mc.level) {
            cam = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
            cam.setInvisible(true);
            cam.setNoGravity(true);
        }
        guiAntes = mc.options.hideGui;
        // en primera persona Minecraft no dibuja la mano con la interfaz escondida: se deja y se quitan las capas una por una
        mc.options.hideGui = !t.textos && !(t.primera && !t.sinMano);
        com.axeliscore.fx.client.FxClient.sinDestellos = t.sinDestellos;
        Reloj.detener();
        tercera = t.conJugador && !t.primera;
        vista = null;
        if (tercera) {
            tipoAntes = mc.options.getCameraType();
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        }
        poner(0);
        mc.setCameraEntity(t.primera || tercera ? mc.player : cam);
        grabando = true;
        AxelisCore.LOGGER.info("AXCORE_GRABAR empieza {} ({} cuadros)", t.nombre, total);
    }

    /** El mundo vuelve a correr solo. */
    public static void soltar() {
        Reloj.soltar();
    }

    /** Pone la cámara (o al jugador) en su lugar para el segundo que toca. */
    private static void poner(int i) {
        Minecraft mc = Minecraft.getInstance();
        Vista v = toma.cam == null ? null : toma.cam.en(i / (float) FPS);
        if (v == null) {
            return;
        }
        if (tercera) {
            vista = v;
            return;
        }
        Vec3 d = v.mira().subtract(v.ojo());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z)));
        net.minecraft.world.entity.LivingEntity e = toma.primera ? mc.player : cam;
        double y = v.ojo().y - e.getEyeHeight();
        e.setPos(v.ojo().x, y, v.ojo().z);
        e.xo = v.ojo().x;
        e.yo = y;
        e.zo = v.ojo().z;
        e.xOld = v.ojo().x;
        e.yOld = y;
        e.zOld = v.ojo().z;
        e.setYRot(yaw);
        e.yRotO = yaw;
        e.setXRot(pitch);
        e.xRotO = pitch;
        e.setYHeadRot(yaw);
        e.yHeadRotO = yaw;
        e.yBodyRot = yaw;
        e.yBodyRotO = yaw;
        if (e == mc.player) {
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
    }

    private static void cuadro(TickEvent.RenderTickEvent e) {
        if (!grabando) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            terminar();
            return;
        }
        if (e.phase == TickEvent.Phase.START) {
            // sin los avisos de logros de Minecraft (tapan la toma)
            mc.getToasts().clear();
            if (toma.sinAvisos) {
                com.axeliscore.ui.Toasts.limpiar();
            }
            Object quiere = toma.primera || tercera ? mc.player : cam;
            if (mc.getCameraEntity() != quiere) {
                mc.setCameraEntity((net.minecraft.world.entity.Entity) quiere);
            }
            // lo que pasa en este momento de la toma
            if (espera <= 0) {
                float s = cuadro / (float) FPS;
                for (Object[] ev : toma.eventos) {
                    if (!(Boolean) ev[2] && (Float) ev[0] <= s + 1e-4F) {
                        ev[2] = true;
                        try {
                            ((Runnable) ev[1]).run();
                        } catch (Throwable ex) {
                            AxelisCore.LOGGER.warn("AXCORE_GRABAR evento: {}", ex.toString());
                        }
                    }
                }
            }
            poner(cuadro);
            return;
        }
        // fin del cuadro: ya se dibujó
        if (espera > 0) {
            // cuadros de espera (que carguen los pedazos del mundo donde está la cámara): el tiempo no corre
            espera--;
            return;
        }
        if (PENDIENTES.get() >= 6) {
            return;
        }
        guardar(cuadro);
        cuadro++;
        if (cuadro >= total) {
            terminar();
            return;
        }
        // el siguiente cuadro, 1/FPS de segundo después (contado desde el inicio, sin que se acumule el redondeo): el servidor hace sus
        // ticks antes de dibujar
        Reloj.avanzar(cuadro * 1_000_000_000L / FPS - (cuadro - 1) * 1_000_000_000L / FPS);
        esperarServidor();
    }

    /** En tercera persona: la cámara de Minecraft (que sigue al jugador) se pone donde dice la toma, mirando a donde dice. */
    private static void camara(ViewportEvent.ComputeCameraAngles e) {
        if (!grabando || !tercera || vista == null || sinMover) {
            return;
        }
        Vec3 d = vista.mira().subtract(vista.ojo());
        e.setYaw((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        e.setPitch((float) Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z))));
        e.setRoll(ladeoVivo);
        // Forge cambia los ángulos pero no el giro guardado de la cámara, y las partículas y las bolas de nieve se dibujan con ese giro: sin
        // esto veían hacia donde ve el jugador (de canto o de espaldas: no se veían)
        var cm = e.getCamera();
        cm.rotation().rotationYXZ((float) Math.toRadians(-e.getYaw()), (float) Math.toRadians(e.getPitch()), 0F);
        cm.getLookVector().set(0F, 0F, 1F).rotate(cm.rotation());
        cm.getUpVector().set(0F, 1F, 0F).rotate(cm.rotation());
        cm.getLeftVector().set(1F, 0F, 0F).rotate(cm.rotation());
        try {
            if (ponerPos == null) {
                // Camera.setPosition(Vec3) es protegido (y en el juego de verdad no se llama así): el único método void con un Vec3
                for (java.lang.reflect.Method m : net.minecraft.client.Camera.class.getDeclaredMethods()) {
                    if (m.getReturnType() == void.class && m.getParameterCount() == 1 && m.getParameterTypes()[0] == Vec3.class) {
                        m.setAccessible(true);
                        ponerPos = m;
                        break;
                    }
                }
                if (ponerPos == null) {
                    throw new NoSuchMethodException("Camera.setPosition(Vec3)");
                }
            }
            ponerPos.invoke(e.getCamera(), vista.ojo());
        } catch (ReflectiveOperationException | RuntimeException ex) {
            AxelisCore.LOGGER.warn("AXCORE_GRABAR no se pudo mover la cámara: {}", ex.toString());
            sinMover = true;
        }
    }

    private static void esperarServidor() {
        IntegratedServer s = Minecraft.getInstance().getSingleplayerServer();
        if (s == null) {
            return;
        }
        long hasta = System.nanoTime() + 5_000_000_000L;
        while (System.nanoTime() < hasta) {
            if (finTick == s.getTickCount() && s.getNextTickTime() > Util.getMillis()) {
                return;
            }
            LockSupport.parkNanos(150_000L);
        }
        AxelisCore.LOGGER.warn("AXCORE_GRABAR el servidor tardó en el cuadro {}", cuadro);
    }

    private static void guardar(int i) {
        NativeImage n = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget());
        int w = n.getWidth(), h = n.getHeight();
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = n.getPixelRGBA(x, y); // ABGR
                px[y * w + x] = (c & 0xFF) << 16 | (c & 0xFF00) | (c >> 16 & 0xFF);
            }
        }
        n.close();
        File f = dir.resolve(String.format("%04d.jpg", i + 1)).toFile();
        PENDIENTES.incrementAndGet();
        ESCRIBIR.submit(() -> {
            try {
                BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                bi.setRGB(0, 0, w, h, px, 0, w);
                ImageWriter wr = ImageIO.getImageWritersByFormatName("jpg").next();
                ImageWriteParam p = wr.getDefaultWriteParam();
                p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                p.setCompressionQuality(0.95F);
                try (ImageOutputStream out = ImageIO.createImageOutputStream(f)) {
                    wr.setOutput(out);
                    wr.write(null, new IIOImage(bi, null, null), p);
                }
                wr.dispose();
            } catch (Exception ex) {
                AxelisCore.LOGGER.warn("AXCORE_GRABAR no se pudo guardar {}: {}", f, ex.toString());
            } finally {
                PENDIENTES.decrementAndGet();
            }
        });
    }

    private static void terminar() {
        Minecraft mc = Minecraft.getInstance();
        grabando = false;
        if (mc.player != null) {
            mc.setCameraEntity(mc.player);
        }
        if (tercera && tipoAntes != null) {
            mc.options.setCameraType(tipoAntes);
        }
        tercera = false;
        vista = null;
        mc.options.hideGui = guiAntes;
        com.axeliscore.fx.client.FxClient.sinDestellos = false;
        try {
            Files.write(dir.resolve("sonidos.txt"), SONIDOS, StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("toma.txt"), "cuadros=" + cuadro + "\nfps=" + FPS + "\n", StandardCharsets.UTF_8);
        } catch (Exception e) {
            AxelisCore.LOGGER.warn("AXCORE_GRABAR no se pudieron guardar los sonidos de {}", toma.nombre);
        }
        AxelisCore.LOGGER.info("AXCORE_GRABAR lista {} cuadros={} sonidos={}", toma.nombre, cuadro, SONIDOS.size());
    }

    /** Apunta cada sonido que suena mientras se graba (para armar el audio de la toma después). */
    private static void sonido(PlaySoundEvent e) {
        if (!grabando || espera > 0 || e.getSound() == null) {
            return;
        }
        SoundInstance s = e.getSound();
        if (s.getSource() == SoundSource.MUSIC) {
            return;
        }
        try {
            Minecraft mc = Minecraft.getInstance();
            s.resolve(mc.getSoundManager());
            var snd = s.getSound();
            if (snd == null || snd.getPath() == null) {
                return;
            }
            Vec3 ojo = mc.gameRenderer.getMainCamera().getPosition();
            float yaw = mc.gameRenderer.getMainCamera().getYRot();
            float max = Math.max(s.getVolume(), 1F) * snd.getAttenuationDistance();
            SONIDOS.add(String.format(Locale.ROOT, "%d\t%s\t%.3f\t%.3f\t%.2f\t%.2f\t%.2f\t%s\t%s\t%.2f\t%.2f\t%.2f\t%.1f\t%.1f\t%s",
                    cuadro, snd.getPath(), s.getVolume(), s.getPitch(), s.getX(), s.getY(), s.getZ(), s.isRelative(),
                    s.getAttenuation(), ojo.x, ojo.y, ojo.z, yaw, max, s.getSource().getName()));
        } catch (Throwable ex) {
            AxelisCore.LOGGER.warn("AXCORE_GRABAR sonido: {}", ex.toString());
        }
    }

    // ------------------------------------------------------------------ cámaras sencillas (las de seguir a alguien: Camarografo)

    static float suave(float x) {
        x = Math.max(0, Math.min(1, x));
        // arranca y frena sin tirón (ni la velocidad ni la aceleración cambian de golpe)
        return x * x * x * (x * (x * 6 - 15) + 10);
    }

    /** Quieta. */
    public static Camara fija(Vec3 ojo, Vec3 mira) {
        return s -> new Vista(ojo, mira);
    }

    /** De un lugar a otro (con arranque y frenado suaves) en {@code dura} segundos. */
    public static Camara mover(Vec3 ojo0, Vec3 ojo1, Vec3 mira0, Vec3 mira1, float dura) {
        return s -> {
            float k = suave(s / dura);
            return new Vista(ojo0.lerp(ojo1, k), mira0.lerp(mira1, k));
        };
    }

    /** Sigue a algo que se mueve: el ojo a un lado (desplazado), mirando a lo que sigue (más un ajuste). */
    public static Camara sigue(Supplier<net.minecraft.world.entity.Entity> quien, Vec3 desde, Vec3 ajuste, Camara siNo) {
        return s -> {
            var e = quien.get();
            if (e == null) {
                return siNo == null ? null : siNo.en(s);
            }
            float pt = Minecraft.getInstance().getFrameTime();
            Vec3 p = e.getPosition(pt);
            return new Vista(p.add(desde), p.add(ajuste));
        };
    }
}
//#endif
