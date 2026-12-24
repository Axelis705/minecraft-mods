package com.celular.client;

import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Actor;
import com.axeliscore.video.client.Camarografo;
import com.axeliscore.video.client.Gestos;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Pieles;
import com.axeliscore.video.client.Protagonista;
import com.celular.CelularReg;
import com.celular.Fundas;
import com.celular.PhoneUse;
import com.celular.music.Letra;
import com.celular.music.MusicPlayer;
import com.celular.net.BoomNet;
import com.celular.net.DraftNet;
import com.celular.net.MascotaNet;
import com.celular.plat.Plat;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Supplier;

/** Las tomas del video del celular: cada una prepara lo suyo y sale en su propio archivo. El ratón ({@link Raton}) hace clics de verdad. */
final class Escenas {
    /** Lugares del mundo 424242: x, z, hacia dónde. */
    private static final double[] CEREZOS = {576, -224, 270}, PRADERA = {576, -224, 180}, ALDEA = {-496, 576, 270}, ALDEA2 = {-484, 588, 180}, ARBOLEDA = {501, -242, 90};
    private static final String LETRA = """
            [00:00.60]Salgo a caminar con mi canción
            [00:05.00]las palabras brotan del suelo
            [00:09.40]los árboles se abren para cantar
            [00:13.80]el lago también se la sabe
            [00:18.20]corro más rápido que la noche
            [00:22.60]y la música viene conmigo
            [00:27.00]""";

    private static final String LETRA2 = """
            [00:03.00]Los cerezos cantan conmigo
            [00:07.40]y el viento lleva el compás
            [00:11.80]cada flor se sabe un verso
            [00:16.20]y yo me los sé todos
            [00:20.40]""";

    private static ClientTest.Script t;
    private static Actor odette;

    private Escenas() {
    }

    // ================================================================== ayudantes

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static PhoneScreen cel() {
        return (PhoneScreen) mc().screen;
    }

    private static void abre(String app) {
        ClientHooks.open(new PhoneScreen(0, app));
    }

    private static boolean quiere(String n) {
        return Grabadora.quiere(n);
    }

    private static double x, z;
    private static int y;

    /** Me lleva ahí (al suelo) y espera a que cargue. */
    private static void ir(double[] s, double pitch) {
        t.add("ir", 7000, () -> mc().getSingleplayerServer().execute(() -> {
            x = s[0] + 0.5;
            z = s[1] + 0.5;
            y = TomasCelular.suelo((int) s[0], (int) s[1]);
            t.cmd("tp @a " + x + " " + y + " " + z + " " + s[2] + " " + pitch);
        }));
        t.add("al suelo", 1200, () -> {
            mc().player.getAbilities().flying = false;
            mc().player.onUpdateAbilities();
        });
    }

    /** Antes de cada toma todo queda como nuevo: sin pantallas, con todas las apps y el celular en la mano. */
    private static void limpio() {
        t.add("limpio", 900, () -> {
            Raton.limpiar();
            Raton.pon(490, 250);
            ClientHooks.open(null);
            PhoneScreen.recuerda = false;
            Prefs.lockScreen = false;
            Prefs.musicToasts = true;
            Apps.deFabrica();
            Apps.todas();
            CameraScreen.reiniciarFiltro();
            LetrasHud.debugDesde = 0;
            LetrasHud.debugSeg = -1;
            LetrasHud.debugMia = null;
            LetrasMundo.forzar = -1;
            LetrasMundo.juntas = 1;
            LetrasMundo.reset();
            Prefs.lyricsNet = false;
            Prefs.lyricsSubs = Prefs.lyricsMine = Prefs.lyricsWorld = Prefs.lyricsNeon = true;
            MusicPlayer.stop();
            Flash.on = false;
            t.cmd("time set 2500");
            mc().player.getInventory().selected = 0;
        });
    }

    /** Graba con el ratón: {@code guion} llena la lista de pasos al empezar. */
    private static void graba(String n, double seg, Runnable guion) {
        var toma = new Grabadora.Toma(n, (float) seg, null).primeraPersona().conTextos().sinAvisos().en(0F, guion);
        Grabadora.grabar(t, n.equals("C-01") || n.equals("C-22") ? toma : toma.sinMano());
        t.add("soltar", 500, () -> {
            Grabadora.soltar();
            Raton.limpiar();
        });
    }

    /** Una app: el celular ya está abierto en ella al empezar. */
    private static void app(String n, double seg, double[] sitio, String app, Runnable antes, Runnable guion) {
        if (!quiere(n)) {
            return;
        }
        limpio();
        ir(sitio, 2);
        if (antes != null) {
            t.add("antes " + n, 3000, antes);
        }
        t.add("abrir " + app, 2500, () -> {
            if (app != null) {
                abre(app);
            }
        });
        graba(n, seg, guion);
    }

    private static Object llama(Object o, Class<?> c, String m, Object... a) {
        for (Method q : c.getDeclaredMethods()) {
            if (q.getName().equals(m) && q.getParameterCount() == a.length) {
                try {
                    q.setAccessible(true);
                    return q.invoke(o, a);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(m, e);
                }
            }
        }
        throw new IllegalStateException("no hay " + m);
    }

    private static double num(Object v) {
        return ((Number) v).doubleValue();
    }

    /** Cámara: el botón de disparo, el filtro i, el zoom i, el de girar. */
    private static Supplier<double[]> cam(String que, int i) {
        return () -> {
            CameraScreen c = (CameraScreen) mc().screen;
            double sx = num(llama(c, CameraScreen.class, "shutterX")), sy = num(llama(c, CameraScreen.class, "shutterY"));
            return switch (que) {
                case "foto" -> new double[]{sx, sy};
                case "galeria" -> new double[]{sx, sy + num(llama(c, CameraScreen.class, "lado"))};
                case "girar" -> new double[]{sx, sy - num(llama(c, CameraScreen.class, "lado"))};
                case "zoom" -> new double[]{320 + (i - 1) * 22, num(llama(c, CameraScreen.class, "vy")) + num(llama(c, CameraScreen.class, "side")) - 17};
                default -> new double[]{num(llama(c, CameraScreen.class, "filtroX")), num(llama(c, CameraScreen.class, "filtroY", i))};
            };
        };
    }

    private static final double BARRA = -7;

    private static void inicio() {
        Raton.toca(Raton.cel(0.5, BARRA), 0.5);
        Raton.espera(0.9);
    }

    private static void baja(int veces) {
        for (int i = 0; i < veces; i++) {
            Raton.rueda(-1);
            Raton.espera(0.16);
        }
    }

    private static void mirar(DoubleUnaryOperator yaw, DoubleUnaryOperator pitch) {
        Raton.SIEMPRE.add(s -> {
            var p = mc().player;
            float a = (float) yaw.applyAsDouble(s), b = (float) pitch.applyAsDouble(s);
            p.setYRot(a);
            p.setXRot(b);
            p.yRotO = a;
            p.xRotO = b;
        });
    }

    /** Quita el pasto alto de enfrente (deja las flores) para que se vea quien posa. */
    private static void poda(double[] s, int n) {
        int bx = (int) s[0], bz = (int) s[1];
        for (String q : new String[]{"grass", "tall_grass"}) {
            t.cmd("fill " + (bx - n) + " " + (y - 3) + " " + (bz - n) + " " + (bx + n) + " " + (y + 4) + " " + (bz + n) + " minecraft:air replace minecraft:" + q);
        }
    }

    private static void animales() {
        mc().getSingleplayerServer().execute(() -> {
            // enfrente, según hacia dónde miro
            double a = Math.toRadians(mc().player.getYRot());
            poda(Donde.CLARO, 12);
            String[] que = {"cow", "sheep", "pig", "rabbit"};
            double[][] d = {{5, 0.1}, {8, -3}, {11, 4}, {5, -2}};
            for (int i = 0; i < que.length; i++) {
                double px = x - Math.sin(a) * d[i][0] - Math.cos(a) * d[i][1], pz = z + Math.cos(a) * d[i][0] - Math.sin(a) * d[i][1];
                int py = TomasCelular.suelo((int) Math.floor(px), (int) Math.floor(pz));
                t.cmd("summon minecraft:" + que[i] + " " + px + " " + py + " " + pz + (i == 0 ? " {NoAI:1b,Rotation:[" + (mc().player.getYRot() + 140) + "f,0f]}" : ""));
            }
        });
    }

    /** Quita a las criaturas sin que suelten humo. */
    private static void fuera() {
        mc().getSingleplayerServer().execute(() -> {
            for (var e : TomasCelular.nivel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, mc().player.getBoundingBox().inflate(30))) {
                e.discard();
            }
        });
    }

    /** Retratos para el Mobdex: cada criatura posa un momento y se le toma su foto con el celular, como lo haría un jugador. */
    private static void retratos() {
        ir(Donde.CLARO, 4);
        t.add("podar", 1200, () -> mc().getSingleplayerServer().execute(() -> poda(Donde.CLARO, 12)));
        List<String> d = com.celular.mobdex.Mobdex.dex();
        int van = 0;
        for (int i = 0; i < d.size() && van < 24; i++) {
            String q = d.get(i);
            if (i % 7 == 5 || q.contains("dragon") || q.contains("wither") || q.contains("ghast") || q.contains("elder")) {
                continue;
            }
            van++;
            t.add("posa " + q, 900, () -> {
                fuera();
                // cerca o lejos según su tamaño, y la cámara apunta a su mitad
                var dim = net.minecraft.world.entity.EntityType.byString(q).orElseThrow().getDimensions();
                double yaw = Donde.CLARO[2], g = Math.toRadians(yaw), lejos = Math.max(1.5, Math.max(dim.height, dim.width) * 1.75 + dim.width / 2);
                double sube = q.contains("bee") || q.contains("allay") || q.contains("bat") || q.contains("parrot") ? 1.1 : 0;
                double mira = Math.toDegrees(Math.atan2(1.62 - sube - dim.height / 2, lejos));
                t.cmd("tp @a " + x + " " + y + " " + z + " " + yaw + " " + mira);
                t.cmd("summon " + q + " " + (x - Math.sin(g) * lejos) + " " + (y + sube) + " " + (z + Math.cos(g) * lejos) + " {NoAI:1b,NoGravity:1b,Silent:1b,PersistenceRequired:1b,Rotation:[" + (yaw + 150) + "f,0f]}");
            });
            t.add("camara", 700, () -> ClientHooks.open(new CameraScreen(0)));
            t.add("foto", 1100, () -> ((CameraScreen) mc().screen).pruebaFoto());
        }
        t.add("listo", 800, () -> {
            ClientHooks.open(null);
            fuera();
        });
    }

    private static void actividad() {
        com.celular.fit.Diario d = Actividad.diario();
        java.time.LocalDate hoy = java.time.LocalDate.now();
        long[][] sem = {{3200, 40, 12}, {6100, 130, 35}, {5400, 110, 41}, {800, 20, 6}, {7300, 160, 52}, {2600, 95, 25}, {4100, 72, 22}};
        for (int i = 0; i < 7; i++) {
            com.celular.fit.Diario.Dia q = d.dia(hoy.minusDays(6 - i));
            q.v[com.celular.fit.Diario.PIE] = sem[i][0] * com.celular.fit.Diario.CM_PASO;
            q.v[com.celular.fit.Diario.CORRE] = sem[i][0] * 30L;
            q.v[com.celular.fit.Diario.BLOQUES] = sem[i][1];
            q.v[com.celular.fit.Diario.ACTIVO] = sem[i][2] * 1200L;
        }
        ActivityApp.tab = 0;
    }

    private static ItemStack funda(int color, int f) {
        ItemStack s = new ItemStack(CelularReg.PHONES.get(color).get());
        Fundas.poner(s, f, 0, 0);
        return s;
    }

    // ================================================================== el guion

    static void escenario(ClientTest.Script s) {
        t = s;
        t.add("reglas", 2000, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("weather clear 999999");
            for (String r : new String[]{"doDaylightCycle", "doWeatherCycle", "doMobSpawning", "sendCommandFeedback", "announceAdvancements", "doFireTick"}) {
                t.cmd("gamerule " + r + " false");
            }
            t.cmd("clear @a");
            t.cmd("item replace entity @a hotbar.0 with celular:phone");
            Prefs.load();
            Prefs.lyricsNet = false;
            MusicPlayer.volume = 0F;
            MusicPlayer.scan();
            Pieles.ponerJugador("Axelis705");
            t.log("canciones=" + MusicPlayer.library.size());
        });
        t.waitFor("mobdex", 8000, () -> true);
        telefono();
        camara();
        redes();
        juegos();
        letras();
        afuera();
        t.add("fin", 500, Actor::quitarTodos);
    }

    // ------------------------------------------------------------------ inicio, tienda de apps y utilidades

    private static void telefono() {
        app("C-01", 9, CEREZOS, null, null, () -> {
            Prefs.lockScreen = true;
            Raton.espera(0.9);
            Raton.haz(() -> ClientHooks.openPhone(0));
            Raton.espera(1.6);
            Raton.toca(Raton.cel(0.55, 190), 0.8);
            Raton.espera(1.3);
            Raton.ve(Raton.cel(0.7, 100), 0.6);
            Raton.rueda(-1);
            Raton.espera(1.1);
            Raton.rueda(1);
            Raton.espera(0.6);
            Raton.ve(Raton.cel(0.3, 160), 0.7);
        });
        app("C-02", 16, PRADERA, "home", Apps::deFabrica, () -> {
            Raton.espera(0.5);
            Raton.toca(Raton.icono(Apps.STORE), 0.8);
            Raton.espera(1.3);
            Raton.toca(Raton.zona(5), 0.8);
            Raton.espera(1.8);
            Raton.toca(Raton.zona(9), 0.6);
            Raton.espera(0.7);
            Raton.toca(Raton.zona(4), 0.6);
            Raton.espera(1.3);
            baja(5);
            Raton.espera(0.9);
            inicio();
            Raton.espera(0.8);
        });
        app("C-03", 11, CEREZOS, "home", null, () -> {
            Raton.espera(0.4);
            Raton.ve(Raton.icono(D.APP_DRAFT), 0.6);
            Raton.haz(Raton::aprieta);
            Raton.espera(0.7);
            Raton.ve(Raton.icono(Apps.STORE), 0.9);
            Raton.espera(0.5);
            Raton.haz(Raton::suelta);
            Raton.espera(0.7);
            Raton.ve(Raton.icono(D.APP_WALLET), 0.6);
            Raton.haz(Raton::aprieta);
            Raton.espera(0.7);
            Raton.ve(() -> {
                int[] b = cel().basura();
                return new double[]{b[0], b[1]};
            }, 0.9);
            Raton.espera(0.6);
            Raton.haz(Raton::suelta);
            Raton.espera(0.4);
            Raton.ve(Raton.cel(1.35, 200), 0.7);
        });
        if (quiere("C-29")) {
            limpio();
            ir(ALDEA2, 2);
            t.add("clima", 2500, () -> {
                Raton.pon(320, 200);
                abre("home");
            });
            t.add("actividad", 300, Escenas::actividad);
            graba("C-29", 26, () -> {
                for (int a : new int[]{D.APP_WEATHER, D.APP_MAP, D.APP_SLEEP, D.APP_ACTIVITY, D.APP_COMPASS}) {
                    Raton.espera(0.3);
                    Raton.toca(Raton.icono(a), 0.6);
                    Raton.espera(a == D.APP_MAP ? 1.8 : 1.5);
                    if (a == D.APP_COMPASS) {
                        Raton.toca(Raton.cel(0.5, 188), 0.4);
                        Raton.espera(0.7);
                        for (int i = 0; i < 7; i++) {
                            Raton.tecla(259);
                            Raton.espera(0.05);
                        }
                        Raton.escribe("Casa del lago", 0.07);
                        Raton.espera(0.4);
                        Raton.tecla(257);
                    }
                    if (a != D.APP_COMPASS) {
                        Raton.toca(Raton.cel(0.5, BARRA), 0.45);
                        Raton.espera(0.45);
                    }
                }
            });
        }
        app("C-30", 17, CEREZOS, "music", () -> {
            Prefs.lyricsWorld = false;
            MusicPlayer.volume = 0.7F;
        }, () -> {
            Raton.espera(0.5);
            Raton.toca(Raton.cel(0.4, 158), 0.7);
            Raton.espera(3);
            Raton.ve(Raton.cel(0.5, 200), 0.6);
            Raton.espera(1.2);
            Raton.toca(Raton.cel(0.5, -40), 0.7);
            Raton.espera(6);
            Raton.ve(Raton.cel(1.3, 220), 0.6);
        });
        app("C-23", 17, PRADERA, "cases", () -> FundasApp.poner(0, 0, 0), () -> {
            Raton.espera(0.5);
            for (int i : new int[]{3, 5, 9, 8}) {
                Raton.toca(Raton.zona(i), 0.55);
                Raton.espera(0.9);
            }
            for (int i : new int[]{2, 5, 6, 9, 3, 6, -4}) {
                Raton.toca(Raton.zona(i), 0.5);
                Raton.espera(0.8);
            }
            Raton.ve(Raton.cel(1.35, 200), 0.6);
        });
    }

    // ------------------------------------------------------------------ cámara, Mobdex e Instacraft

    private static void fotos() {
        // unas fotos de antes, para la galería
        if (Photos.gallery().size() >= 4) {
            return;
        }
        double[][] q = {{501, -242, 270, -4}, {-484, 588, 90, 0}, {576, -224, 180, -4}, {-484, 588, 180, 0}};
        for (int i = 0; i < q.length; i++) {
            int f = i;
            ir(q[i], q[i][3]);
            t.add("camara", 1500, () -> ClientHooks.open(new CameraScreen(0)));
            t.add("foto", 2500, () -> {
                ((CameraScreen) mc().screen).filtrar(new int[]{0, 0, 1, 0}[f]);
                ((CameraScreen) mc().screen).pruebaFoto();
            });
            t.add("guardar", 500, () -> ClientHooks.open(null));
        }
    }

    private static void camara() {
        if (quiere("C-04")) {
            limpio();
            ir(Donde.CLARO, 5);
            t.add("animales", 2500, Escenas::animales);
            t.add("abrir", 1500, () -> abre("home"));
            graba("C-04", 15, () -> {
                Raton.espera(0.4);
                Raton.toca(Raton.icono(D.APP_CAMERA), 0.7);
                Raton.espera(1.0);
                Raton.toca(cam("zoom", 1), 0.7);
                Raton.espera(1.2);
                Raton.toca(cam("filtro", 1), 0.7);
                Raton.espera(0.8);
                Raton.toca(cam("filtro", 2), 0.35);
                Raton.espera(0.9);
                Raton.toca(cam("foto", 0), 0.8);
                Raton.espera(1.6);
                Raton.toca(cam("galeria", 0), 0.6);
                Raton.espera(1.0);
                Raton.toca(Raton.cel(0.17, 60), 0.7);
                Raton.espera(2);
            });
        }
        if (quiere("C-05")) {
            limpio();
            ir(CEREZOS, 0);
            t.add("abrir", 1800, () -> ClientHooks.open(new CameraScreen(0)));
            graba("C-05", 12, () -> {
                Raton.espera(0.5);
                Raton.toca(cam("girar", 0), 0.6);
                Raton.espera(1.0);
                for (int i = 6; i <= 8; i++) {
                    Raton.toca(cam("filtro", i), i == 6 ? 0.8 : 0.35);
                    Raton.espera(1.1);
                }
                Raton.toca(cam("filtro", 6), 0.4);
                Raton.espera(0.5);
                Raton.toca(cam("foto", 0), 0.8);
                Raton.espera(1.5);
            });
        }
        if (quiere("C-06")) {
            limpio();
            retratos();
        }
        app("C-06", 13, PRADERA, "mobdex", null, () -> {
            Raton.espera(0.6);
            Raton.ve(Raton.cel(0.5, 170), 0.6);
            baja(7);
            Raton.espera(0.6);
            Raton.toca(Raton.cel(0.5, 160), 0.4);
            Raton.espera(2.6);
            Raton.toca(Raton.cel(0.09, 27), 0.7);
            Raton.espera(0.7);
            baja(4);
        });
        if (quiere("C-07")) {
            limpio();
            fotos();
            t.add("publicar una", 3000, () -> {
                abre("insta");
            });
            t.add("publicar una (2)", 3000, () -> ((InstaApp) cel().apps[0]).prueba(Photos.gallery().get(2), 0, "El árbol más bonito del server"));
            app("C-07", 16, CEREZOS, "insta", null, () -> {
                Raton.espera(0.6);
                Raton.ve(Raton.cel(0.5, 130), 0.6);
                Raton.clic();
                Raton.espera(0.08);
                Raton.clic();
                Raton.espera(1.2);
                Raton.toca(Raton.cel(0.5, -26), 0.7);
                Raton.espera(1.1);
                Raton.toca(Raton.cel(0.2, 60), 0.6);
                Raton.espera(1.0);
                Raton.toca(cel2("captionY", 6), 0.7);
                Raton.escribe("¡Miren mi aldea junto al lago!", 0.055);
                Raton.espera(0.5);
                Raton.toca(cel2("captionY", 28), 0.6);
                Raton.espera(3.0);
            });
        }
    }

    private static Supplier<double[]> cel2(String metodo, double mas) {
        return () -> {
            PhoneScreen c = cel();
            return new double[]{c.px + c.pw / 2.0, num(llama(c.app, InstaApp.class, metodo)) + mas};
        };
    }

    // ------------------------------------------------------------------ Xcraft, Shopcraft y Petcraft

    private static void redes() {
        app("C-08", 14, ALDEA2, "xcraft", () -> AutoTest.onServer(sp -> com.celular.xcraft.Xcraft.examples(Plat.server(sp), sp)), () -> {
            Raton.espera(0.6);
            Raton.ve(Raton.cel(0.5, 150), 0.5);
            baja(2);
            Raton.espera(0.4);
            Raton.rueda(1);
            Raton.rueda(1);
            Raton.espera(0.5);
            Raton.toca(Raton.cel(0.6, 118), 0.5);
            Raton.espera(0.8);
            Raton.toca(Raton.zona(-1), 0.7);
            Raton.espera(0.8);
            Raton.escribe("Hoy abro mi tienda, ¡vengan! #trueque", 0.055);
            Raton.espera(0.5);
            Raton.toca(Raton.zona(1), 0.7);
            Raton.espera(2.5);
        });
        app("C-09", 17, ALDEA, "shop", () -> AutoTest.onServer(sp -> com.celular.tienda.Tiendas.examples(Plat.server(sp), sp.getX(), sp.getY(), sp.getZ(), CompassApp.currentDim())), () -> {
            Raton.espera(0.7);
            Raton.ve(Raton.cel(0.5, 200), 0.6);
            baja(4);
            Raton.espera(0.7);
            for (int i = 0; i < 4; i++) {
                Raton.rueda(1);
                Raton.espera(0.08);
            }
            Raton.espera(0.4);
            Raton.toca(Raton.cel(0.5, 230), 0.6);
            Raton.espera(1.5);
            baja(2);
            Raton.espera(0.8);
            Raton.rueda(1);
            Raton.rueda(1);
            Raton.espera(0.4);
            Raton.toca(Raton.zona(3), 0.6);
            Raton.espera(1.4);
            Raton.toca(Raton.zona(5), 0.5);
            Raton.espera(1.5);
            Raton.toca(Raton.zona(0), 0.6);
            Raton.espera(2.5);
        });
        if (quiere("C-10")) {
            limpio();
            ir(CEREZOS, 2);
            t.add("adoptar", 3000, () -> {
                abre("pet");
                Mascota.send(MascotaNet.Pide.CREATE, "{\"name\":\"Nube\",\"color\":2}", 2);
            });
            t.add("crece", 2500, () -> AutoTest.onServer(sp -> {
                com.celular.mascota.Mascotas.grow(sp, 2);
                com.celular.mascota.Mascotas.coins(sp, 600);
            }));
            t.add("otra vez", 2000, () -> abre("pet"));
            graba("C-10", 21, () -> {
                Raton.espera(0.5);
                Raton.toca(Raton.zona(0), 0.6);
                Raton.espera(0.9);
                Raton.toca(Raton.zona(1), 0.7);
                Raton.espera(0.9);
                Raton.toca(Raton.zona(1), 0.6);
                Raton.espera(2.2);
                Raton.toca(Raton.zona(4), 0.7);
                Raton.espera(0.9);
                Raton.toca(Raton.zona(3), 0.5);
                Raton.espera(0.8);
                Raton.toca(Raton.zona(11), 0.6);
                Raton.espera(1.2);
                Raton.toca(Raton.zona(0), 0.6);
                Raton.espera(1.6);
                Raton.toca(Raton.zona(2), 0.6);
                Raton.espera(1.7);
                Raton.toca(Raton.zona(0), 0.6);
                Raton.espera(2);
            });
        }
    }

    // ------------------------------------------------------------------ juegos

    private static Raton.Zona[] zonas(java.util.function.Predicate<Raton.Zona> q) {
        return Raton.zonas().stream().filter(q).toArray(Raton.Zona[]::new);
    }

    private static Supplier<double[]> centro(Raton.Zona q) {
        return q::centro;
    }

    /** Juega Boom! solo: en mi turno escoge carta (o roba) y le da clic, como una persona que lo piensa un poquito. */
    private static void juegaBoom() {
        Raton.SIEMPRE.add(s -> {
            JsonObject m = Boom.mesa;
            // el botón de gritar sale cuando me quedan pocas: hay que apretarlo a tiempo
            if (!Raton.ocupado() && m != null && mc().screen instanceof BoomScreen) {
                var g = zonas(q -> q.x0() > 540 && q.y0() > 250 && q.y1() - q.y0() == 18);
                if (g.length > 0) {
                    Raton.toca(centro(g[0]), 0.45);
                    Raton.espera(0.35);
                    return;
                }
            }
            if (Raton.ocupado() || m == null || !(mc().screen instanceof BoomScreen) || Tiendas.bool(m, "over", false) || !Tiendas.bool(m, "myTurn", false)) {
                return;
            }
            Raton.espera(0.45);
            Raton.haz(() -> {
                JsonObject n = Boom.mesa;
                if (n == null || !Tiendas.bool(n, "myTurn", false)) {
                    return;
                }
                JsonArray mano = Tiendas.arr(n, "hand");
                int top = Tiendas.num(n, "top", -1), color = Tiendas.num(n, "color", 0);
                boolean robo = Tiendas.bool(n, "drew", false);
                var botones = zonas(q -> q.x0() > 540 && q.y0() > 270);
                var cartas = zonas(q -> q.y1() - q.y0() > 50 && q.y0() > 240);
                int va = 0, cual = -1;
                boolean comodin = false;
                for (int i = 0; i < mano.size(); i++) {
                    int c = mano.get(i).getAsInt();
                    if (com.celular.cartas.Reglas.playable(c, top, color) && (!robo || i == mano.size() - 1)) {
                        if (cual < 0 || comodin && !com.celular.cartas.Reglas.wild(c)) {
                            cual = va;
                            comodin = com.celular.cartas.Reglas.wild(c);
                        }
                        va++;
                    }
                }
                if (cual >= 0 && cual < cartas.length) {
                    var q = cartas[cual];
                    Raton.toca(() -> new double[]{q.x0() + Math.min(12, (q.x1() - q.x0()) / 2.0), q.y0() + 30}, 0.5);
                    if (comodin) {
                        Raton.espera(0.5);
                        Raton.toca(() -> {
                            var c = zonas(w -> w.x1() - w.x0() == 26 && w.y1() - w.y0() == 26);
                            return c.length < 4 ? null : c[1].centro();
                        }, 0.5);
                    }
                } else {
                    for (var q : botones) {
                        if (q.y1() - q.y0() == 15) {
                            Raton.toca(centro(q), 0.45);
                            break;
                        }
                    }
                }
                Raton.espera(0.5);
            });
        });
    }

    private static JsonObject yo() {
        if (Draft.sala != null) {
            for (var e : Tiendas.arr(Draft.sala, "players")) {
                if (Tiendas.bool(e.getAsJsonObject(), "me", false)) {
                    return e.getAsJsonObject();
                }
            }
        }
        return null;
    }

    private static long yaTiro;

    private static void juegaDraft(int tope) {
        Raton.SIEMPRE.add(s -> {
            JsonObject m = Draft.sala, p = yo();
            if (Raton.ocupado() || m == null || p == null || !(mc().screen instanceof DraftScreen)) {
                return;
            }
            if (Draft.fase() == 3 && yaTiro != -3) {
                yaTiro = -3;
                Raton.ve(Raton.en(612, 200), 0.7);              // a un lado, que se vea el resultado
            } else if (Draft.fase() == 1 && Tiendas.bool(p, "turn", false)) {
                int of = Tiendas.num(m, "bid", 0);
                boolean doy = of + 1 <= Math.min(tope, Tiendas.num(p, "max", 0));
                Raton.espera(0.5);
                Raton.toca(() -> {
                    var b = zonas(q -> q.y1() - q.y0() == 18 && q.x1() - q.x0() > 20);
                    return b.length < 2 ? null : b[doy ? 0 : 1].centro();
                }, 0.5);
                Raton.espera(0.6);
            } else if (Draft.fase() == 5 && !Tiendas.bool(p, "ready", false) && Tiendas.num(m, "duel", 0) * 100L + Draft.fase() != yaTiro) {
                yaTiro = Tiendas.num(m, "duel", 0) * 100L + Draft.fase();
                Raton.espera(1.6);
                Raton.hasta(() -> zonas(q -> q.y1() - q.y0() > 100).length > 0, 3);
                Raton.toca(() -> {
                    var b = zonas(q -> q.y1() - q.y0() > 100);
                    return b.length == 0 ? null : b[(int) (yaTiro / 100) % b.length].centro();
                }, 0.7);
                Raton.espera(0.6);
            }
        });
    }

    private static void traza(double porPunto, int... p) {
        Raton.ve(lienzo(p[0], p[1]), 0.3);
        Raton.haz(Raton::aprieta);
        for (int i = 2; i < p.length; i += 2) {
            Raton.recto(lienzo(p[i], p[i + 1]), porPunto);
        }
        Raton.haz(Raton::suelta);
        Raton.espera(0.05);
    }

    private static Supplier<double[]> lienzo(int a, int b) {
        return () -> {
            Object d = mc().screen;
            int lx = Raton.num(d, "lx"), ly = Raton.num(d, "ly"), lw = Raton.num(d, "lw"), lh = Raton.num(d, "lh");
            return new double[]{lx + a * lw / (double) com.celular.dibujo.Trazo.W, ly + b * lh / (double) com.celular.dibujo.Trazo.H};
        };
    }

    private static void color(int i) {
        Raton.toca(() -> {
            var q = zonas(w -> w.y1() - w.y0() == 10 && w.x1() - w.x0() >= 9 && w.x1() - w.x0() <= 13);
            return i < q.length ? q[i].centro() : null;
        }, 0.32);
    }

    private static void bote() {
        Raton.toca(() -> {
            var q = zonas(w -> w.x1() - w.x0() == 15 && w.y1() - w.y0() > 18);
            return q.length < 3 ? null : q[0].centro();
        }, 0.32);
    }

    private static void rellena(int a, int b) {
        bote();
        Raton.toca(lienzo(a, b), 0.3);
        Raton.espera(0.12);
        bote();
    }

    private static void doodle(String chat, int n, int falta, boolean alex, boolean luna) {
        int w = 0;
        while (!com.celular.dibujo.Palabras.clave(w).equals("entity.minecraft.creeper")) {
            w++;
        }
        String[] q = {mc().player.getScoreboardName(), "Odette", "Alex", "Steve", "Luna"};
        int[] pts = {340, 415, 180, 260, 95};
        StringBuilder ps = new StringBuilder();
        for (int i = 0; i < q.length; i++) {
            ps.append(i == 0 ? "" : ",").append("{\"name\":\"").append(q[i]).append("\",\"id\":\"").append(i == 0 ? mc().player.getUUID() : new java.util.UUID(9, i))
                    .append("\",\"score\":").append(pts[i]).append(",\"last\":0,\"ok\":").append(i == 2 && alex || i == 4 && luna).append(",\"draws\":").append(i == 0)
                    .append(",\"wins\":").append(i == 1 ? 1 : 0).append(",\"me\":").append(i == 0).append('}');
        }
        Doodle.received(new com.celular.net.DoodleNet.Datos("{\"id\":99,\"name\":\"" + q[0] + "\",\"host\":true,\"solo\":false,\"phase\":2,\"round\":1,\"rounds\":2,\"left\":" + falta
                + ",\"total\":80000,\"mine\":true,\"seed\":5,\"guessed\":false,\"w\":" + (w * 7 + 5) + ",\"players\":[" + ps + "],\"chat\":[" + chat + "],\"chatN\":" + n + "}"));
    }

    private static void juegos() {
        app("C-11", 60, CEREZOS, "boom", null, () -> {
            Raton.espera(0.8);
            Raton.toca(Raton.zona(0), 0.8);
            Raton.hasta(() -> mc().screen instanceof BoomScreen && Boom.mesa != null, 5);
            Raton.espera(1.3);
            Raton.toca(() -> {
                var q = zonas(w -> w.y1() - w.y0() == 16);
                return q.length < 2 ? null : q[1].centro();
            }, 0.6);
            juegaBoom();
        });
        app("C-12", 45, PRADERA, "draft", null, () -> {
            Raton.espera(0.8);
            Raton.ve(Raton.cel(0.7, 80), 0.6);
            Raton.espera(0.3);
            Raton.toca(Raton.zona(0), 0.5);
            Raton.espera(0.5);
            Raton.toca(Raton.zona(8), 0.8);
            Raton.hasta(() -> mc().screen instanceof DraftScreen, 5);
            juegaDraft(6);
        });
        t.add("dejar juegos", 500, () -> {
            Boom.send(BoomNet.Pide.LEAVE);
            Draft.send(DraftNet.Pide.LEAVE);
        });
        if (quiere("C-13")) {
            limpio();
            ir(CEREZOS, 2);
            t.add("sala", 2500, () -> {
                Draft.send(DraftNet.Pide.LEAVE);
                Draft.send(DraftNet.Pide.CREATE, 3, "mobs");
                ClientHooks.open(new DraftScreen());
            });
            t.add("empieza", 1500, () -> Draft.send(DraftNet.Pide.START));
            // la subasta se juega sola (no se graba); en cuanto toca escoger la primera carta, a grabar
            long[] cada = {0};
            t.waitFor("subasta", 8 * 60 * 1000L, () -> {
                JsonObject p = yo();
                long n = System.nanoTime();
                if (p != null && Draft.fase() == 1 && Tiendas.bool(p, "turn", false) && n - cada[0] > 300_000_000L) {
                    cada[0] = n;
                    int of = Tiendas.num(Draft.sala, "bid", 0);
                    if (of + 1 <= Math.min(6, Tiendas.num(p, "max", 0))) {
                        Draft.send(DraftNet.Pide.BID, of + 1, "");
                    } else {
                        Draft.send(DraftNet.Pide.PASS);
                    }
                }
                return Draft.fase() == 5;
            });
            graba("C-13", 70, () -> {
                yaTiro = 0;
                juegaDraft(6);
            });
            t.add("dejar", 500, () -> Draft.send(DraftNet.Pide.LEAVE));
        }
        if (quiere("C-14")) {
            limpio();
            ir(PRADERA, 2);
            t.add("sala inventada", 1500, () -> {
                doodle("\"join|Odette\",\"join|Alex\"", 2, 79000, false, false);
                ClientHooks.open(new DoodleScreen(false));
                Doodle.LIENZO.vaciar();
            });
            graba("C-14", 26, () -> {
                String d = "\"draws|" + mc().player.getScoreboardName() + "\"";
                Raton.haz(() -> doodle(d, 3, 78000, false, false));
                Raton.espera(0.5);
                color(6);
                traza(0.42, 150, 50, 332, 47, 336, 236, 147, 239, 150, 48);
                rellena(240, 140);
                Raton.haz(() -> doodle(d + ",\"msg|Steve|cactus?\"", 4, 69000, false, false));
                color(0);
                int[][] ojos = {{182, 92, 218, 128}, {262, 92, 298, 128}, {219, 129, 261, 188}, {200, 158, 219, 208}, {261, 158, 280, 208}};
                for (int k = 0; k < ojos.length; k++) {
                    int[] q = ojos[k];
                    traza(0.17, q[0], q[1], q[2], q[1], q[2], q[3], q[0], q[3], q[0], q[1] - 2);
                    rellena((q[0] + q[2]) / 2, (q[1] + q[3]) / 2);
                    if (k == 1) {
                        Raton.haz(() -> doodle(d + ",\"msg|Steve|cactus?\",\"msg|Luna|slime\"", 5, 61000, false, false));
                    }
                }
                Raton.haz(() -> doodle(d + ",\"msg|Steve|cactus?\",\"msg|Luna|slime\",\"ok|Alex|212\"", 6, 54000, true, false));
                color(7);
                traza(0.3, 40, 268, 120, 262, 240, 270, 360, 262, 440, 268);
                Raton.espera(0.4);
                Raton.haz(() -> doodle(d + ",\"msg|Steve|cactus?\",\"msg|Luna|slime\",\"ok|Alex|212\",\"ok|Luna|180\"", 7, 51000, true, true));
            });
            t.add("cerrar sala", 300, Doodle::reset);
        }
        app("C-15", 29, CEREZOS, "doodle", null, () -> {
            Raton.espera(0.7);
            Raton.toca(Raton.zona(0), 0.8);
            Raton.hasta(() -> mc().screen instanceof DoodleScreen && Doodle.fase() == 2, 6);
            Raton.espera(18);
            Raton.haz(() -> {
                String p = Doodle.nombre(Doodle.palabra()).toLowerCase();
                t.log("doodle palabra=" + p);
                Raton.escribe(p, 0.11);
                Raton.espera(0.35);
                Raton.tecla(257);
            });
        });
        t.add("dejar doodle", 300, () -> Doodle.send(com.celular.net.DoodleNet.Pide.LEAVE));
    }

    // ------------------------------------------------------------------ las letras por el mundo y la linterna

    private static void cancion(String letra, double desde) {
        Prefs.musicToasts = false;
        if (!MusicPlayer.library.isEmpty()) {
            int cual = 0;
            for (int i = 0; i < MusicPlayer.library.size(); i++) {
                cual = MusicPlayer.library.get(i).title.contains("Cerezos") ? i : cual;
            }
            MusicPlayer.playList(new ArrayList<>(MusicPlayer.library), cual);
        }
        LetrasHud.debugMia = Letra.lrc(letra);
        LetrasHud.debugDesde = com.axeliscore.plat.Reloj.nanos() - (long) (desde * 1e9);
    }

    /** Una línea de la canción en un lugar del terreno; la cámara respira despacito. */
    private static void letra(String n, double seg, double[] sitio, double pitch, String uno, String dos, Runnable antes) {
        if (!quiere(n)) {
            return;
        }
        limpio();
        ir(sitio, pitch);
        if (antes != null) {
            t.add("antes " + n, 6000, antes);
        }
        t.add("sin animales", 600, () -> t.cmd("kill @e[type=!player]"));
        Grabadora.grabar(t, new Grabadora.Toma(n, (float) seg, null).primeraPersona().conTextos().sinAvisos().sinMano().fov(54F).en(0F, () -> {
            LetrasMundo.reset();
            LetrasMundo.forzar = LetrasMundo.TERRENO;
            LetrasMundo.juntas = n.equals("C-17") ? 0 : 0.3;
            cancion("[00:00.90]" + uno + "\n[00:05.30]" + dos + "\n[00:09.60]", 0);
            mirar(s -> sitio[2] + 2 * Math.sin(s * 0.5), s -> pitch - 1.2 * Math.sin(s * 0.4));
        }));
        t.add("lugar " + n, 400, () -> t.log("LETRA " + n + " lugar=" + LetrasMundo.ultimo + " estilo=" + LetrasMundo.ultimoEstilo));
        t.add("soltar", 500, () -> {
            Grabadora.soltar();
            Raton.limpiar();
        });
    }

    private static void bloque(double[] s, int ad, int la, int al, String b) {
        double a = Math.toRadians(s[2]);
        int px = (int) Math.floor(s[0] + 0.5 - Math.sin(a) * ad - Math.cos(a) * la), pz = (int) Math.floor(s[1] + 0.5 + Math.cos(a) * ad - Math.sin(a) * la);
        t.cmd("setblock " + px + " " + (y + al) + " " + pz + " minecraft:" + b);
    }

    /** Una poza de lava con orilla de piedra dispareja (en ese claro no hay lava). */
    private static void poza(double[] s) {
        for (int ad = 3; ad <= 21; ad++) {
            for (int la = -11; la <= 11; la++) {
                double r = Math.hypot((ad - 12) / 7.5, la / 9.0) + 0.09 * Math.sin(ad * 1.7) + 0.08 * Math.sin(la * 1.3 + 1);
                if (r > 1.16) {
                    continue;
                }
                bloque(s, ad, la, 1, "air");
                bloque(s, ad, la, 0, r > 1.06 && (ad * 7 + la * 3) % 4 == 0 && ad > 9 ? "blackstone_slab" : "air");
                bloque(s, ad, la, -2, "blackstone");
                bloque(s, ad, la, -1, r < 1 ? "lava" : (ad * 5 + la) % 3 == 0 ? "magma_block" : (ad + la * 3) % 2 == 0 ? "blackstone" : "basalt");
            }
        }
    }

    /** Un peñasco de piedra con la cara pareja, pasto arriba y musgo en las orillas. */
    private static void penasco(double[] s) {
        for (int la = -13; la <= 13; la++) {
            int alto = (int) Math.round(10.5 - la * la / 24.0 + 1.2 * Math.sin(la * 0.9));
            for (int ad = 9; ad <= 15; ad++) {
                int h = alto - Math.max(0, ad - 12);
                for (int al = -1; al < h; al++) {
                    boolean orilla = Math.abs(la) > 9 && (la * 5 + al * 3) % 3 == 0;
                    bloque(s, ad, la, al, al == h - 1 ? "grass_block" : al == h - 2 ? "dirt" : orilla ? (al % 2 == 0 ? "mossy_cobblestone" : "andesite") : "stone");
                }
                if (h > 1 && (la * 3 + ad) % 4 == 0) {
                    bloque(s, ad, la, h, (la + ad) % 3 == 0 ? "dandelion" : "grass");
                }
            }
        }
    }

    private static void paseo(String n, double seg, double[] s, String letra, double desde, double corre) {
        if (!quiere(n)) {
            return;
        }
        limpio();
        ir(s, 0);
        Riel[] riel = {null};
        t.add("camino", 6000, () -> mc().getSingleplayerServer().execute(() -> riel[0] = new Riel(s[0] + 0.5, s[1] + 0.5, s[2], (int) (seg * 4.4 + 40), corre, 0F)));
        t.waitFor("camino", 60000, () -> riel[0] != null);
        Grabadora.grabar(t, new Grabadora.Toma(n, (float) seg, k -> riel[0].en(k)).primeraPersona().conTextos().sinAvisos().sinMano().en(0F, () -> {
            LetrasMundo.reset();
            cancion(letra, desde);
            int[] van = {-1};
            Raton.SIEMPRE.add(k -> {
                if ((int) (k * 2) != van[0]) {
                    van[0] = (int) (k * 2);
                    mc().getSingleplayerServer().execute(() -> riel[0].despejar(k));
                }
            });
        }));
        t.add("soltar", 500, () -> {
            Grabadora.soltar();
            Raton.limpiar();
        });
    }

    private static void letras() {
        letra("C-16", 10.5, Donde.CLARO, 2, "Las palabras brotan del suelo", "y florecen con la música", null);
        letra("C-17", 10.5, Donde.ARBOL, -4, "Los árboles se abren para cantar", "y sueltan todas sus flores", () -> mc().getSingleplayerServer().execute(() -> {
            double[] q = Lugares.arbol(501, -242, 24);
            System.arraycopy(q, 0, Donde.ARBOL, 0, 3);
            y = TomasCelular.suelo((int) q[0], (int) q[1]);
            t.log("ARBOL " + q[0] + " " + q[1] + " " + q[2]);
            t.cmd("tp @a " + (q[0] + 0.5) + " " + y + " " + (q[1] + 0.5) + " " + q[2] + " -4");
            poda(q, 9);
        }));
        letra("C-18", 10.5, Donde.AGUA, 2, "El lago también se la sabe", "y la canta despacito", null);
        letra("C-19", 10.5, Donde.LAVA, 4, "Hasta la lava se pone a cantar", "cuando subo el volumen", () -> poza(Donde.LAVA));
        letra("C-20", 10.5, Donde.PIEDRA, -6, "Las piedras guardan mi canción", "para que nadie la olvide", () -> penasco(Donde.PIEDRA));
        paseo("C-21", 30, Donde.PASEO, LETRA, -2.6, 20);
        paseo("C-31", 21, Donde.PASEO2, LETRA2, 0, 99);
        if (quiere("C-22")) {
            limpio();
            ir(Donde.PASEO, 6);
            t.add("noche", 2000, () -> t.cmd("time set 18000"));
            graba("C-22", 13, () -> {
                double a = Donde.PASEO[2];
                Raton.espera(1.2);
                Raton.haz(() -> {
                    if (!Flash.on) {
                        Flash.toggle();
                    }
                });
                mirar(s -> a + 24 * Math.sin(Math.max(0, s - 1.5) * 0.8), s -> 7 - 6 * Math.sin(Math.max(0, s - 2) * 0.6));
                Raton.SIEMPRE.add(s -> {
                    mc().options.keyUp.setDown(s > 5);
                    if (mc().player.horizontalCollision && mc().player.onGround()) {
                        mc().player.jumpFromGround();
                    }
                });
            });
            t.add("dia", 800, () -> {
                Flash.on = false;
                t.cmd("time set 2500");
            });
        }
    }

    // ------------------------------------------------------------------ en tercera persona, con Axelis705 y Odette

    private static void usa(int pantalla) {
        AutoTest.myScreen(pantalla);
    }

    private static void usaOdette(int pantalla, float pitch) {
        if (odette != null && odette.entidad() instanceof net.minecraft.world.entity.player.Player p) {
            PhoneUse.put(p.getMainHandItem(), pantalla);
        }
    }

    private static Vec3 al(double adelante, double lado, double[] sitio) {
        double a = Math.toRadians(sitio[2]);
        double px = x - Math.sin(a) * adelante - Math.cos(a) * lado, pz = z + Math.cos(a) * adelante - Math.sin(a) * lado;
        return new Vec3(px, y, pz);
    }

    private static void pareja(String n, double seg, double[] sitio, Camarografo[] camara, Runnable antes, Object... eventos) {
        limpio();
        ir(sitio, 0);
        t.add("plano", 1500, () -> mc().getSingleplayerServer().execute(() -> {
            if (sitio == ALDEA2) {
                // un cuadrito parejo para que no queden en escalones
                int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
                t.cmd("fill " + (bx - 5) + " " + y + " " + (bz - 5) + " " + (bx + 5) + " " + (y + 3) + " " + (bz + 5) + " minecraft:air");
                t.cmd("fill " + (bx - 5) + " " + (y - 1) + " " + (bz - 5) + " " + (bx + 5) + " " + (y - 1) + " " + (bz + 5) + " minecraft:grass_block");
                t.cmd("fill " + (bx - 4) + " " + (y - 2) + " " + (bz - 4) + " " + (bx + 4) + " " + (y - 2) + " " + (bz + 4) + " minecraft:dirt");
            } else {
                poda(sitio, 7);
            }
            t.cmd("kill @e[type=item]");
            var sp = mc().getSingleplayerServer().getPlayerList().getPlayers().get(0);
            sp.getInventory().setItem(0, funda(0, 1));
        }));
        t.add("odette", 1500, () -> {
            Actor.quitarTodos();
            odette = Actor.crear("P2", "Odette", al(0, 1.1, sitio), (float) sitio[2]);
            if (odette != null) {
                odette.sostener(funda(2, 5)).exacto();
            }
            Protagonista.get().ponerEn(al(0, -0.4, sitio), (float) sitio[2]).exacto().mirarAdelante();
            if (antes != null) {
                antes.run();
            }
        });
        var toma = new Grabadora.Toma(n, (float) seg, camara[0]).conJugador().sinAvisos().fov(55F);
        for (int i = 0; i + 1 < eventos.length; i += 2) {
            toma.en(((Number) eventos[i]).floatValue(), (Runnable) eventos[i + 1]);
        }
        Grabadora.grabar(t, toma);
        t.add("soltar", 600, () -> {
            Grabadora.soltar();
            usa(PhoneUse.OFF);
            Protagonista.get().cortar();
            Protagonista.soltar();
            Actor.quitarTodos();
            odette = null;
        });
    }

    private static Supplier<net.minecraft.world.entity.Entity> ella() {
        return () -> odette == null ? Protagonista.entidadJugador() : odette.entidad();
    }

    private static void afuera() {
        if (quiere("C-24")) {
            pareja("C-24", 7, ARBOLEDA, new Camarografo[]{Camarografo.dos(Protagonista::entidadJugador, ella()).distancia(3.1F)}, null,
                    0.2, (Runnable) () -> {
                        usa(PhoneUse.HOME);
                        usaOdette(PhoneUse.HOME, 20);
                    },
                    3.6, (Runnable) () -> odette.mirar(Protagonista::entidadJugador),
                    4.4, (Runnable) () -> {
                        usaOdette(PhoneUse.OFF, 0);
                        odette.gesto(Gestos.SORPRESA);
                    });
        }
        if (quiere("C-25")) {
            pareja("C-25", 8, ARBOLEDA, new Camarografo[]{Camarografo.frente(Protagonista::entidadJugador).distancia(2.7F).angulo(132).girarHasta(226).durante(7.6F)},
                    () -> odette.ponerEn(al(3, 6, ARBOLEDA), 0), 0.1, (Runnable) () -> usa(PhoneUse.HOME));
        }
        if (quiere("C-26")) {
            pareja("C-26", 7, ALDEA2, new Camarografo[]{Camarografo.dos(Protagonista::entidadJugador, ella()).distancia(3.3F)}, null,
                    0.3, (Runnable) () -> usa(PhoneUse.CAMERA),
                    1.2, (Runnable) () -> odette.gesto(Gestos.SALUDAR_DOS),
                    4.0, (Runnable) () -> odette.gesto(Gestos.FESTEJAR));
        }
        if (quiere("C-27")) {
            pareja("C-27", 7, ARBOLEDA, new Camarografo[]{Camarografo.frente(Protagonista::entidadJugador).distancia(2.6F)},
                    () -> odette.ponerEn(al(3, 6, ARBOLEDA), 0),
                    0.3, (Runnable) () -> usa(PhoneUse.EAR),
                    2.2, (Runnable) () -> Protagonista.get().volteo(60).mirarAdelante());
        }
        if (quiere("C-28")) {
            pareja("C-28", 9, ARBOLEDA, new Camarografo[]{Camarografo.dos(Protagonista::entidadJugador, ella()).distancia(4.2F)}, () -> {
                Vec3 b = al(0.6, -2.3, ARBOLEDA);
                t.cmd("setblock " + (int) Math.floor(b.x) + " " + y + " " + (int) Math.floor(b.z) + " celular:speaker[facing=west,on=true]");
            }, 0.4, (Runnable) () -> Protagonista.get().gesto(Gestos.BAILAR), 0.7, (Runnable) () -> odette.gesto(Gestos.BAILAR),
                    4.6, (Runnable) () -> Protagonista.get().gesto(Gestos.BAILAR), 4.9, (Runnable) () -> odette.gesto(Gestos.BAILAR));
        }
    }

    /** Dónde se graban las letras (los encontró {@link Lugares}): x, z, hacia dónde. */
    static final class Donde {
static final double[] CLARO = {525, -131, 90}, ARBOL = {501, -242, 270}, AGUA = {654, -113, 270}, LAVA = {-566, 545, 90}, PIEDRA = {-566, 569, 180},
                PASEO = {495, -125, 270}, PASEO2 = {501, -242, 270};
    }
}
