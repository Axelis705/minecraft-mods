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
import com.celular.net.MascotaNet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Tomas nuevas del video vertical del celular (25-dic, guion de la conversación que edita): N-01 a N-12, cada una con toma A y B
 * (otro ángulo), con 1 s de sobra al inicio y al final. La letra es una sola canción inventada a 100 BPM (una palabra por tiempo):
 * "Sube la música / no pares hoy / déjate llevar / siente el calor / un paso más / brilla conmigo / canta con nosotros".
 * Escenario {@code celular_nuevas}.
 */
final class Nuevas {
    private Nuevas() {
    }

    /** Un tiempo a 100 BPM. */
    static final double B = 0.6;
    /** Lo que sobra al inicio de cada toma. */
    static final double S = 1.0;

    static ClientTest.Script t;
    static double x, z;
    static int y;
    static final List<Actor> GENTE = new ArrayList<>();
    static final List<ArmorStand> ASIENTOS = new ArrayList<>();
    static int idAsiento = -61000;

    static Minecraft mc() {
        return Minecraft.getInstance();
    }

    static Vec3 v(double a, double b, double c) {
        return new Vec3(a, b, c);
    }

    // ================================================================== la letra (100 BPM, una palabra por tiempo)

    static String ts(double s) {
        return String.format(Locale.ROOT, "%02d:%05.2f", (int) (s / 60), s % 60);
    }

    /** Una línea: empieza en {@code t0} y cada palabra cae en un tiempo. */
    static String linea(double t0, String... palabras) {
        StringBuilder sb = new StringBuilder("[" + ts(t0) + "]");
        for (int i = 0; i < palabras.length; i++) {
            sb.append('<').append(ts(t0 + i * B)).append('>').append(palabras[i]).append(' ');
        }
        return sb.toString().trim();
    }

    /** Dos renglones: el segundo cuatro tiempos después del primero; la letra termina cuatro tiempos después. */
    static String dos(double t0, String[] uno, String[] dos) {
        return linea(t0, uno) + "\n" + linea(t0 + 4 * B, dos) + "\n[" + ts(t0 + 8 * B) + "]";
    }

    /** Suena la canción (en silencio: no hay bocinas) y su letra empieza a contar desde ya. */
    static void cancion(String lrc) {
        Prefs.musicToasts = false;
        if (!MusicPlayer.library.isEmpty()) {
            int cual = 0;
            for (int i = 0; i < MusicPlayer.library.size(); i++) {
                cual = MusicPlayer.library.get(i).title.contains("Sube") ? i : cual;
            }
            MusicPlayer.playList(new ArrayList<>(MusicPlayer.library), cual);
        }
        LetrasHud.debugMia = Letra.lrc(lrc);
        LetrasHud.debugDesde = com.axeliscore.plat.Reloj.nanos();
    }

    // ================================================================== preparar

    static boolean quiere(String n) {
        return Grabadora.quiere(n + "A") || Grabadora.quiere(n + "B") || Grabadora.quiere(n + "C") || Grabadora.quiere(n + "X");
    }

    static void limpio(long tiempo) {
        t.add("limpio", 900, () -> {
            Raton.limpiar();
            Raton.pon(490, 250);
            ClientHooks.open(null);
            PhoneScreen.recuerda = false;
            Prefs.lockScreen = false;
            Prefs.musicToasts = false;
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
            // sin la letra chiquita de la esquina; la del mundo, sí
            Prefs.lyricsSubs = false;
            Prefs.lyricsMine = true;
            Prefs.lyricsWorld = true;
            Prefs.lyricsNeon = false;
            MusicPlayer.stop();
            Flash.on = false;
            sinGente();
            t.cmd("difficulty peaceful");
            t.cmd("ride @p dismount");
            t.cmd("time set " + tiempo);
            t.cmd("weather clear 999999");
            t.cmd("kill @e[type=!player]");
            t.cmd("item replace entity @a hotbar.0 with celular:phone");
            mc().player.getInventory().selected = 0;
            AutoTest.myScreen(PhoneUse.OFF);
        });
    }

    /** Me lleva ahí (al suelo) y espera a que cargue. {@code s}: x, z, hacia dónde. */
    /** La altura del suelo de cada sitio, la primera vez (después ya hay techos y cabañas encima). */
    static final java.util.Map<double[], Integer> ALTURA = new java.util.IdentityHashMap<>();

    static void ir(double[] s, double pitch) {
        t.add("ir", 7000, () -> mc().getSingleplayerServer().execute(() -> {
            x = s[0] + 0.5;
            z = s[1] + 0.5;
            y = ALTURA.computeIfAbsent(s, q -> TomasCelular.suelo((int) q[0], (int) q[1]));
            t.cmd("tp @a " + x + " " + y + " " + z + " " + s[2] + " " + pitch);
        }));
        t.add("al suelo", 1200, () -> {
            mc().player.getAbilities().flying = false;
            mc().player.onUpdateAbilities();
        });
    }

    /** Un punto a {@code ad} bloques enfrente y {@code la} a la izquierda (según hacia dónde ve el sitio), {@code al} arriba del suelo. */
    static Vec3 al(double[] s, double ad, double la, double alto) {
        double a = Math.toRadians(s[2]);
        return v(x - Math.sin(a) * ad + Math.cos(a) * la, y + alto, z + Math.cos(a) * ad + Math.sin(a) * la);
    }

    static BlockPos bp(Vec3 p) {
        return BlockPos.containing(p);
    }

    /** Quita el pasto alto alrededor. */
    static void poda(int n) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        for (String q : new String[]{"grass", "tall_grass", "fern", "large_fern"}) {
            t.cmd("fill " + (bx - n) + " " + (y - 3) + " " + (bz - n) + " " + (bx + n) + " " + (y + 4) + " " + (bz + n) + " minecraft:air replace minecraft:" + q);
        }
    }

    static ItemStack cel(int color, int funda, int pantalla) {
        ItemStack s = new ItemStack(CelularReg.PHONES.get(color).get());
        Fundas.poner(s, funda, 0, 0);
        if (pantalla > 0) {
            PhoneUse.put(s, pantalla);
        }
        return s;
    }

    static Actor gente(String nombre, String piel, Vec3 donde, float yaw, ItemStack mano) {
        Actor a = Actor.crear(nombre, piel, donde, yaw);
        if (a != null) {
            a.sostener(mano).exacto();
            GENTE.add(a);
        }
        return a;
    }

    static void sinGente() {
        levantar();
        Actor.quitarTodos();
        GENTE.clear();
    }

    // ---------------------------------------------------------------- sentados (como en el video "Mi sueño")

    static void marcador(ArmorStand a) {
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        a.addAdditionalSaveData(tag);
        tag.putBoolean("Marker", true);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("NoGravity", true);
        a.readAdditionalSaveData(tag);
    }

    /** P1 sentado: un soporte invisible en el servidor y el jugador montado. {@code cadera}: dónde queda la cadera. */
    static void sentarP1(Vec3 cadera, float yaw) {
        AutoTest.onServer(sp -> {
            ServerLevel l = sp.serverLevel();
            ArmorStand a = EntityType.ARMOR_STAND.create(l);
            if (a == null) {
                return;
            }
            sp.stopRiding();
            sp.teleportTo(l, cadera.x, cadera.y, cadera.z, yaw, 0);
            a.moveTo(cadera.x, cadera.y - 0.65 + 0.35, cadera.z, yaw, 0);
            marcador(a);
            a.addTag("asiento_video");
            l.addFreshEntity(a);
            sp.setYRot(yaw);
            sp.startRiding(a, true);
        });
    }

    /** Un actor sentado: un soporte solo del cliente. */
    static void sentar(Actor actor, Vec3 cadera, float yaw) {
        if (mc().level == null || actor == null || actor.entidad() == null) {
            return;
        }
        ArmorStand a = new ArmorStand(EntityType.ARMOR_STAND, mc().level);
        marcador(a);
        a.moveTo(cadera.x, cadera.y - 0.65 + 0.35, cadera.z, yaw, 0);
        a.setId(idAsiento--);
        mc().level.putNonPlayerEntity(a.getId(), a);
        ASIENTOS.add(a);
        Entity e = actor.entidad();
        e.startRiding(a, true);
        e.setYRot(yaw);
        e.setYHeadRot(yaw);
    }

    static void levantar() {
        for (ArmorStand a : ASIENTOS) {
            a.ejectPassengers();
            if (mc().level != null) {
                mc().level.removeEntity(a.getId(), Entity.RemovalReason.DISCARDED);
            }
        }
        ASIENTOS.clear();
        if (mc().getSingleplayerServer() != null) {
            mc().getSingleplayerServer().execute(() -> {
                for (ArmorStand a : TomasCelular.nivel().getEntitiesOfClass(ArmorStand.class, mc().player.getBoundingBox().inflate(80),
                        a -> a.getTags().contains("asiento_video"))) {
                    a.discard();
                }
            });
        }
    }

    // ---------------------------------------------------------------- grabar

    interface Hacer {
        Grabadora.Toma de(int k, String nombre);
    }

    /** Agrega al guion lo que hay que preparar antes de la toma {@code k} (limpio, ir, poner cosas...). */
    interface Armar {
        void de(int k);
    }

    /** Las tomas A, B (y C...) de una escena: {@code armar} agrega los pasos de preparación de cada una. */
    static void ab(String numero, String letras, Armar armar, Hacer toma) {
        for (int i = 0; i < letras.length(); i++) {
            int k = i;
            String n = numero + letras.charAt(i);
            if (!Grabadora.quiere(n)) {
                continue;
            }
            armar.de(k);
            Grabadora.grabar(t, toma.de(k, n));
            t.add("soltar " + n, 600, () -> {
                Grabadora.soltar();
                Raton.limpiar();
                Protagonista.get().cortar();
                for (Actor a : GENTE) {
                    a.cortar().pararGesto();
                }
                t.log("TOMA " + n + " lugar=" + LetrasMundo.ultimo + " estilo=" + LetrasMundo.ultimoEstilo);
            });
        }
    }

    /** Primera persona (la vista del jugador; el ratón hace clics de verdad). */
    static Grabadora.Toma primera(String n, double seg) {
        return new Grabadora.Toma(n, (float) seg, null).primeraPersona().conTextos().sinAvisos().sinMano().sinDestellos().fov(46F);
    }

    /** Primera persona con el celular en la mano (se ve la pantalla de cerca). */
    static Grabadora.Toma pantalla(String n, double seg) {
        return new Grabadora.Toma(n, (float) seg, null).primeraPersona().conTextos().sinAvisos().sinDestellos();
    }

    /** Cámara libre: con P1 ({@code jugador}) o sin él. */
    static Grabadora.Toma libre(String n, double seg, Grabadora.Camara cam, boolean jugador) {
        Grabadora.Toma tm = new Grabadora.Toma(n, (float) seg, cam).conTextos().sinAvisos().sinDestellos().fov(56F);
        return jugador ? tm.conJugador() : tm;
    }

    /** Las tomas de letras sin P1: el jugador se va detrás de la cámara (si no, se ve su sombra). */
    static void esconder(double[] s) {
        t.add("esconder", 600, () -> {
            Vec3 q = al(s, -4.5, 0, 0);
            t.cmd(String.format(Locale.ROOT, "tp @a %.2f %d %.2f %.1f 0", q.x, y, q.z, s[2]));
        });
    }

    /** La cámara "respira" despacio en primera persona (como en las tomas de antes). */
    static void respira(double yaw, double pitch) {
        Raton.SIEMPRE.add(s -> {
            var p = mc().player;
            float a = (float) (yaw + 2 * Math.sin(s * 0.5)), b = (float) (pitch - 1.2 * Math.sin(s * 0.4));
            p.setYRot(a);
            p.setXRot(b);
            p.yRotO = a;
            p.xRotO = b;
        });
    }

    static Supplier<Entity> yo() {
        return Protagonista::entidadJugador;
    }

    // ================================================================== el guion

    static void escenario(ClientTest.Script s) {
        t = s;
        t.add("reglas", 2000, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("weather clear 999999");
            t.cmd("difficulty peaceful");
            for (String r : new String[]{"doDaylightCycle", "doWeatherCycle", "doMobSpawning", "sendCommandFeedback", "announceAdvancements", "doFireTick", "mobGriefing"}) {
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
        NuevasLetras.todas();
        NuevasCelular.todas();
        t.add("fin", 500, () -> {
            sinGente();
            MusicPlayer.stop();
        });
    }

    /** Un sonido del juego en un lugar (en el servidor, así lo apunta la grabadora). */
    static void sonido(net.minecraft.sounds.SoundEvent e, Vec3 p, float vol, float tono) {
        AutoTest.onServer(sp -> sp.serverLevel().playSound(null, p.x, p.y, p.z, e, SoundSource.PLAYERS, vol, tono));
    }

    static ServerPlayer unico(ServerPlayer sp) {
        return sp;
    }

    static final net.minecraft.sounds.SoundEvent CLIC = SoundEvents.UI_BUTTON_CLICK.value();
}
