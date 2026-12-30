//#if MC < 1.20.5
package com.endupdate.client;

import com.axeliscore.plat.Plat;
import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Actor;
import com.axeliscore.video.client.Gestos;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Pieles;
import com.axeliscore.video.client.Protagonista;
import com.endupdate.Ver;
import com.endupdate.dragon.Cadena;
import com.endupdate.dragon.Guardian;
import com.endupdate.dragon.Pelea;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

/** (Solo para grabar; esta rama no se une) Las tomas de la cadena, 30-dic. Escenario {@code end_update_cadena}. */
final class TomasCadena {
    private static final Minecraft MC = Minecraft.getInstance();
    private static ClientTest.Script t;
    /** El eje de las tomas: sale del centro y pasa entre dos torres. {@code U} hacia afuera, {@code L} de lado. */
    private static final double EJE = Math.toRadians(18);
    private static final Vec3 U = new Vec3(Math.cos(EJE), 0, Math.sin(EJE)), L = new Vec3(-Math.sin(EJE), 0, Math.cos(EJE));

    private TomasCadena() {
    }

    // ------------------------------------------------------------------ ayudas

    private static ServerLevel fin() {
        return MC.getSingleplayerServer().getLevel(Level.END);
    }

    private static Guardian g() {
        return Pelea.vivo(fin());
    }

    private static ServerPlayer yo() {
        return MC.getSingleplayerServer().getPlayerList().getPlayers().get(0);
    }

    private static void sv(Consumer<Guardian> c) {
        MC.getSingleplayerServer().execute(() -> {
            Guardian d = g();
            if (d != null) {
                c.accept(d);
            }
        });
    }

    private static double suelo(double x, double z) {
        return MC.level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
    }

    /** Un punto a {@code r} del centro sobre el eje, {@code l} de lado y {@code h} arriba del piso de la arena. */
    private static Vec3 e(double r, double l, double h) {
        Vec3 q = U.scale(r).add(L.scale(l));
        return new Vec3(q.x, suelo(14, 12) + h, q.z);
    }

    /** Lo mismo, pero pegado al suelo de ahí. */
    private static Vec3 s(double r, double l) {
        Vec3 q = U.scale(r).add(L.scale(l));
        return new Vec3(q.x, suelo(q.x, q.z), q.z);
    }

    private static Vec3 dragon() {
        Guardian d = Escenario.cliente();
        return d == null ? null : d.getPosition(MC.getFrameTime());
    }

    private static Vec3 jugador() {
        return MC.player.getPosition(MC.getFrameTime());
    }

    private static float suave(double a, double b, double x) {
        double k = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return (float) (k * k * k * (k * (k * 6 - 15) + 10));
    }

    private static String toma = "";
    private static String ultimo = "";

    private static void marca(String que) {
        com.axeliscore.AxelisCore.LOGGER.info("TOMA_MARCA {} {} {}", toma, String.format(Locale.ROOT, "%.2f", Math.max(0, Grabadora.segundo())), que);
    }

    /** La cámara de una toma: suaviza lo que mira y apunta en el registro cada cambio del dragón. */
    private static Grabadora.Toma hacer(String n, float seg, double retraso, Function<Float, Vec3> ojo, Function<Float, Vec3> mira) {
        Vec3[] va = {null, null};
        return new Grabadora.Toma(n, seg, x -> {
            Guardian d = Escenario.cliente();
            String m = d == null ? "sin dragon" : Guardian.NOMBRES[d.momento()] + " " + d.etapa() + (d.deathTime > 0 ? " muriendo" : "");
            toma = n;
            if (!m.equals(ultimo)) {
                ultimo = m;
                marca(m + (d == null ? "" : String.format(Locale.ROOT, " en %.1f %.1f %.1f", d.getX(), d.getY(), d.getZ())));
            }
            double k = retraso <= 0 || va[0] == null ? 1 : 1 - Math.exp(-1 / (Grabadora.FPS * retraso));
            Vec3 o = ojo.apply(x), q = mira.apply(x);
            va[0] = va[0] == null ? o : va[0].lerp(o, k);
            va[1] = va[1] == null ? q : va[1].lerp(q, k);
            return new Grabadora.Vista(va[0], va[1]);
        }).sinAvisos().sinDestellos();
    }

    private static boolean quiere(String n) {
        return Grabadora.quiere(n + "A") || Grabadora.quiere(n + "B");
    }

    private static void lleva(Vec3 p, Vec3 mira) {
        double yaw = Math.toDegrees(Math.atan2(-(mira.x - p.x), mira.z - p.z)), pitch = Math.toDegrees(-Math.atan2(mira.y - p.y - 1.6, Math.hypot(mira.x - p.x, mira.z - p.z)));
        t.cmd(String.format(Locale.ROOT, "execute in minecraft:the_end run tp @a %.2f %.2f %.2f %.1f %.1f", p.x, p.y + 0.05, p.z, yaw, pitch));
    }

    /** Un dragón recién llegado, sin la cinemática y sin nada de la toma anterior. */
    private static void nuevo(String traje) {
        t.add("limpio", 2500, () -> {
            Grabadora.soltar();
            Protagonista.soltar();
            corre = false;
            Guardian.videoYa = Guardian.videoNunca = Guardian.videoCadena = Guardian.videoTiron = false;
            Actor.quitarTodos();
            Pieles.ponerJugador("Axelis705");
            Protagonista.get().agacharse(false);
            Protagonista.soltar();
            Guardian.videoSitio = null;
            Guardian.videoAncla = null;
            Guardian.videoCuras = null;
            sv(d -> d.discard());
            t.cmd("effect clear @a");
            t.cmd("effect give @a minecraft:resistance infinite 4 true");
            t.cmd("effect give @a minecraft:saturation infinite 1 true");
            t.cmd("item replace entity @a armor.head with air");
            t.cmd("item replace entity @a armor.chest with " + traje);
            t.cmd("item replace entity @a armor.legs with air");
            t.cmd("item replace entity @a armor.feet with air");
            t.cmd("item replace entity @a hotbar.0 with air");
            MC.player.getInventory().selected = 0;
            t.cmd("kill @e[type=item]");
            t.cmd("kill @e[type=end_update:efecto]");
        });
        t.add("lo llama", 1500, () -> {
            lleva(s(8, 10), e(20, 0, 5));
            t.cmd("end_update dragon");
        });
        t.waitFor("lo veo", 60000, () -> Escenario.cliente() != null);
        t.waitFor("termina la entrada", 90000, () -> g() != null && g().momento() != Guardian.ENTRA && g().listo() && !com.axeliscore.cine.client.CamaraCine.activa());
        t.add("calma", 2500, () -> {
        });
    }


    static void todas(ClientTest.Script s) {
        t = s;
        Guardian.videoLimpio = true;
        VerCliente.cadaTick(TomasCadena::correr);
        Escenario.alEnd(t);
        t.add("ajustes", 6000, () -> {
            com.axeliscore.shaders.client.ShadersCore.calidad(2);
            com.axeliscore.shaders.client.ShadersCore.prender(true);
            MC.options.bobView().set(false);
            MC.options.damageTiltStrength().set(0.0);
            MC.options.screenEffectScale().set(0.0);
            MC.options.fovEffectScale().set(0.0);
            MC.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).set(0.0);
        });
        for (String c : new String[] {"A", "B"}) {
            boolean a = c.equals("A");
            si("K-01" + c, a, TomasCadena::gancho);
            si("K-02" + c, a, TomasCadena::agarra);
            si("K-03" + c, a, TomasCadena::vueltas);
            si("K-04" + c, a, TomasCadena::aguanta);
            si("K-05" + c, a, TomasCadena::rafa);
            si("K-06" + c, a, TomasCadena::cae);
            si("K-07" + c, a, TomasCadena::cristales);
            si("K-08" + c, a, TomasCadena::rompe);
            si("K-09" + c, a, TomasCadena::juntos);
        }
        t.add("fin", 500, Grabadora::soltar);
    }

    private static void si(String n, boolean a, java.util.function.BiConsumer<String, Boolean> que) {
        if (Grabadora.quiere(n)) {
            nuevo("air");
            que.accept(n, a);
        }
    }

    private static float giro(Vec3 de, Vec3 a) {
        return (float) Math.toDegrees(Math.atan2(-(a.x - de.x), a.z - de.z));
    }

    private static Vec3 collar() {
        Guardian d = Escenario.cliente();
        return d == null ? e(20, 0, 14) : d.collar(MC.getFrameTime());
    }

    /** El dragón aletea en {@code donde}, viendo hacia el centro, con la cadena colgando. */
    private static void flota(Vec3 donde, Vec3 mira) {
        sv(d -> {
            d.setPos(donde.x, donde.y, donde.z);
            d.videoMira(mira);
            d.videoSitioQuieto(donde);
        });
    }

    /** Que no se voltee mientras acomoda la toma. */
    private static void quieto(Grabadora.Toma q, float hasta, Vec3 mira) {
        for (float s = 0.02F; s < hasta; s += 0.05F) {
            q.en(s, () -> sv(d -> {
                if (d.momento() == Guardian.FLOTA) {
                    d.videoMira(mira);
                }
            }));
        }
    }

    private static void ruge(String accion) {
        sv(d -> {
            d.playAction(accion);
            com.axeliscore.combat.Combate.sonido(fin(), d.position(), "end_update:dragon.rugido", 8F, 1F);
        });
    }

    // ------------------------------------------------------------------ K-01

    private static void gancho(String n, boolean a) {
        t.add("en su lugar", 5000, () -> {
            lleva(s(9, 1.2), e(21, 0, 13));
            flota(e(22, 0, 9.5), e(0, 0, 9.5));
        });
        Vec3[] c = {null};
        Grabadora.Toma q = hacer(n, 8F, 0.15, x -> {
            if (c[0] == null) {
                c[0] = e(20, 0, 16);
            }
            double k = suave(1.4, 6.8, x);
            return a ? c[0].add(U.scale(-5.5)).add(L.scale(4.6)).add(0, 0.8, 0).lerp(e(-5, 6, 2.4), k) : e(10.5, -7.5, 12.5).lerp(e(-1, -9, 2.2), k);
        }, x -> {
            double k = suave(1.2, 6.6, x);
            return a ? e(19.8, 0, 14.6).lerp(e(17, 0.6, 8.6), k) : e(18.5, 0, 15.2).lerp(e(15.5, 0.5, 8.4), k);
        }).conJugador().fov(a ? 64 : 64);
        quieto(q, 8, e(0, 0, 9.5));
        q.en(0F, () -> Protagonista.get().exacto().mirar(e(18.5, 0, 6)));
        q.en(a ? 5.2F : 1.0F, () -> {
            marca("ruge");
            ruge("rugido");
        });
        Grabadora.grabar(t, q);
    }

    // ------------------------------------------------------------------ K-02

    private static void agarra(String n, boolean a) {
        t.add("en su lugar", 5000, () -> {
            lleva(s(13.2, 0), e(24, 0, 6));
            flota(e(20, 0, 9.0), e(0, 0, 9.0));
        });
        Vec3[] m = {null};
        Grabadora.Toma q = hacer(n, 6F, 0.10, x -> {
            if (m[0] == null) {
                m[0] = s(13, 0);
            }
            double k = suave(0, 6, x);
            return a ? m[0].add(U.scale(-6.6 + 0.8 * k)).add(L.scale(9.4 - 0.8 * k)).add(0, 2.0, 0) : m[0].add(U.scale(-5.2)).add(L.scale(-4.6 + 0.8 * k)).add(0, 1.3, 0);
        }, x -> a ? m[0].add(U.scale(3.0)).add(0, 5.6, 0) : m[0].add(U.scale(3.6)).add(0, 4.4, 0)).conJugador().fov(a ? 64 : 66);
        quieto(q, 2.4F, e(0, 0, 9));
        q.en(1.1F, () -> {
            Cadena c = Escenario.cliente().cadena();
            Vec3 p = c.position(), b = MC.player.position(), d = new Vec3(b.x - p.x, 0, b.z - p.z).normalize().scale(1.1);
            marca("camina a la cadena, que está en " + p);
            Protagonista.get().exacto().caminar(new Vec3(p.x + d.x, b.y, p.z + d.z)).mirar(p.add(0, 1.0, 0));
        });
        q.en(2.4F, () -> {
            marca("la toma");
            MC.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            MC.gameMode.interact(MC.player, Escenario.cliente().cadena(), net.minecraft.world.InteractionHand.MAIN_HAND);
            Protagonista.get().mirar(() -> Escenario.cliente());
        });
        q.en(2.6F, () -> sv(d -> marca("servidor: " + d.resumen())));
        Grabadora.grabar(t, q);
    }

    // ------------------------------------------------------------------ la carrera alrededor de una torre

    private static boolean corre;
    private static Ver.Torre torre;
    private static Vec3 TU = U, TL = L;

    /** La torre más delgada: así las vueltas se ven completas en la franja. */
    private static void elegir() {
        for (Ver.Torre x : Ver.torres(fin())) {
            if (torre == null || x.radio() < torre.radio()) {
                torre = x;
            }
        }
        TU = new Vec3(torre.x(), 0, torre.z()).normalize();
        TL = new Vec3(-TU.z, 0, TU.x);
    }

    /** Un punto junto a la torre: {@code u} hacia afuera de la isla, {@code l} de lado, {@code h} sobre el piso de ahí. */
    private static Vec3 q(double u, double l, double h) {
        return new Vec3(torre.x() + 0.5, h + pie, torre.z() + 0.5).add(TU.scale(u)).add(TL.scale(l));
    }

    private static double pie;

    private static void correr() {
        if (!corre || MC.player == null || torre == null) {
            return;
        }
        Vec3 p = MC.player.position();
        double x = p.x - torre.x() - 0.5, z = p.z - torre.z() - 0.5, r = Math.hypot(x, z), quiere = torre.radio() + 4.6, b = Math.atan2(z, x) + 0.62, k = quiere + (r < quiere ? 1.2 : 0);
        MC.player.setYRot((float) Math.toDegrees(Math.atan2(-(torre.x() + 0.5 + Math.cos(b) * k - p.x), torre.z() + 0.5 + Math.sin(b) * k - p.z)));
        MC.player.setXRot(4);
        MC.options.keyUp.setDown(true);
        MC.options.keySprint.setDown(true);
        MC.options.keyJump.setDown(MC.player.horizontalCollision);
    }

    private static void para() {
        corre = false;
        MC.options.keyUp.setDown(false);
        MC.options.keySprint.setDown(false);
        MC.options.keyJump.setDown(false);
    }

    /** Toma la cadena junto a la torre y corre hasta llevar esa parte enredada. */
    private static void hastaAvance(float cuanto, double au, double al) {
        t.add("junto a la torre", 3500, () -> {
            elegir();
            Vec3 p = new Vec3(torre.x() + 0.5, 0, torre.z() + 0.5).add(TL.scale(torre.radio() + 4.6));
            p = new Vec3(p.x, suelo(p.x, p.z), p.z);
            pie = p.y;
            Vec3 d = q(au, al, 12);
            Guardian.videoAncla = d;
            lleva(p, d);
            flota(d, p);
        });
        t.add("la toma", 300, () -> sv(d -> marca("la toma: " + d.videoToma(yo()))));
        t.add("corre", 0, () -> corre = true);
        t.waitFor("va enredada", 60000, () -> {
            Cadena c = Escenario.cliente() == null ? null : Escenario.cliente().cadena();
            return c != null && c.avance() >= cuanto;
        });
    }

    // ------------------------------------------------------------------ K-03

    private static void vueltas(String n, boolean a) {
        t.add("sin acabar", 0, () -> Guardian.videoNunca = true);
        hastaAvance(0.12F, a ? 4 : -1.1, a ? 7 : 8);
        float[] ultimo = {-1};
        Grabadora.Toma q = hacer(n, 9F, 0, x -> {
            Cadena c = Escenario.cliente().cadena();
            if (c != null && c.avance() > ultimo[0] + 0.1F) {
                ultimo[0] = c.avance();
                marca(String.format(Locale.ROOT, "enredada %.0f%%", c.avance() * 100));
            }
            return a ? q(-21, 0, 10.5) : q(-16.5, -12.5, 14);
        }, x -> a ? q(0, 0.9, 4.8) : q(0, 0.7, 5.2)).conJugador().fov(64);
        Grabadora.grabar(t, q);
        t.add("para", 100, TomasCadena::para);
    }

    // ------------------------------------------------------------------ K-04 y K-05

    private static void tomada() {
        t.add("en su lugar", 4500, () -> {
            lleva(s(11, 0), e(24, 0, 8));
            flota(e(19, 0, 9), e(0, 0, 9));
        });
        t.add("la toma", 3500, () -> sv(d -> marca("la toma: " + d.videoToma(yo()))));
    }

    private static void aguanta(String n, boolean a) {
        tomada();
        Vec3[] m = {null};
        Grabadora.Toma q = hacer(n, 7F, 0.10, x -> {
            if (m[0] == null) {
                m[0] = jugador();
            }
            double k = suave(0, 7, x);
            return a ? m[0].add(U.scale(-3.3 + 0.4 * k)).add(L.scale(2.9 - 0.4 * k)).add(0, 1.0, 0) : m[0].add(U.scale(3.0 - 0.3 * k)).add(L.scale(3.0 - 0.3 * k)).add(0, 0.9, 0);
        }, x -> a ? m[0].add(U.scale(1.6)).add(0, 2.35, 0) : m[0].add(U.scale(0.5)).add(0, 1.75, 0)).conJugador().fov(a ? 66 : 60);
        q.en(0F, () -> Protagonista.get().exacto().mirar(() -> Escenario.cliente()));
        q.en(1.8F, () -> {
            marca("la cadena se pone roja (avisa el tirón)");
            Guardian.videoTiron = true;
        });
        q.en(2.4F, () -> {
            marca("se agacha");
            Protagonista.get().agacharse(true);
        });
        q.en(3.1F, () -> marca("llega el tirón y aguanta"));
        q.en(5.4F, () -> {
            marca("se levanta");
            Protagonista.get().agacharse(false);
        });
        Grabadora.grabar(t, q);
    }

    private static final Actor[] P = new Actor[2];

    private static void rafa(String n, boolean a) {
        t.add("es Rafa", 300, () -> marca("skin de Rafa: " + Pieles.ponerJugador("Rafa")));
        tomada();
        Vec3[] m = {null};
        t.add("los otros", 1200, () -> {
            Vec3 j = MC.player.position(), i = s(10.2, 1.9), d = s(10.0, -1.9);
            P[0] = Actor.crear("Axel", "Axelis705", i, giro(i, j.add(U.scale(9))));
            P[1] = Actor.crear("Odette", "Odette", d, giro(d, j.add(U.scale(9))));
            for (Actor x : P) {
                x.exacto().mirar(() -> Escenario.cliente());
            }
        });
        Grabadora.Toma q = hacer(n, 7F, 0.16, x -> {
            if (m[0] == null) {
                m[0] = jugador();
            }
            double k = suave(0, 7, x);
            return a ? m[0].add(U.scale(-9.0 + 0.8 * k)).add(L.scale(0.7)).add(0, 1.7, 0) : m[0].add(U.scale(9.5 - 1.0 * k)).add(L.scale(-2.6)).add(0, 1.5, 0);
        }, x -> {
            Vec3 v = jugador().subtract(m[0]);
            return a ? m[0].add(U.scale(2.0)).add(0, 3.2, 0).add(v.scale(0.30)) : m[0].add(0, 1.9, 0).add(0, v.y * 0.4, 0);
        }).conJugador().fov(a ? 62 : 58);
        q.en(0F, () -> Protagonista.get().exacto().mirar(() -> Escenario.cliente()));
        q.en(1.6F, () -> {
            marca("la cadena se pone roja (avisa el tirón)");
            Guardian.videoTiron = true;
        });
        q.en(1.9F, () -> {
            marca("Axel y Odette se agachan; Rafa no");
            P[0].agacharse(true);
            P[1].agacharse(true);
        });
        q.en(2.85F, () -> {
            marca("el tirón se lleva a Rafa");
            Protagonista.get().gesto(Gestos.FESTEJAR);
        });
        q.en(3.3F, () -> {
            for (Actor x : P) {
                x.mirar(() -> MC.player);
            }
        });
        q.en(4.2F, () -> {
            marca("se levantan a verlo");
            P[0].agacharse(false);
            P[1].agacharse(false);
        });
        q.en(4.6F, () -> P[1].gesto(Gestos.SORPRESA));
        Grabadora.grabar(t, q);
    }

    // ------------------------------------------------------------------ K-06

    private static void cae(String n, boolean a) {
        hastaAvance(0.62F, -5, a ? 8 : 12);
        Grabadora.Toma q = hacer(n, 9F, 0.25, x -> {
            double k = suave(0, 9, x);
            return a ? q(-39, 6 - 1.5 * k, 7.5) : q(-31 - 1.5 * k, 21 - 1.5 * k, 6.5);
        }, x -> {
            double k = suave(2.2, 4.6, x);
            return a ? q(-3, 1, 10.5).lerp(q(-19, -2.5, 4.0), k) : q(-2, 1, 10.0).lerp(q(-19.5, -1.7, 4.0), k);
        }).conJugador().fov(66);
        q.en(1.3F, () -> {
            marca("termina de enredarlo");
            Guardian.videoYa = true;
        });
        q.en(1.6F, TomasCadena::para);
        Grabadora.grabar(t, q);
        t.add("para", 100, TomasCadena::para);
    }

    // ------------------------------------------------------------------ K-07

    private static void cristales(String n, boolean a) {
        Vec3 centro = null;
        t.add("en el piso", 2500, () -> {
            t.cmd("item replace entity @a hotbar.0 with minecraft:iron_sword");
            lleva(s(9, -7), e(24, 0, 2));
            sv(d -> {
                Vec3 p = s(24, 0);
                d.setPos(p.x, p.y, p.z);
                d.videoMira(e(-20, 0, 0));
                d.forzar("derribado");
            });
        });
        Vec3[] k = {null, null, null};
        t.add("cada quien", 900, () -> {
            Guardian d = Escenario.cliente();
            for (int i = 0; i < Guardian.cristales(); i++) {
                marca("cristal " + i + " en " + d.cristal(i));
            }
            Vec3 c = d.cristal(5);
            double yw = Math.toRadians(d.yBodyRot);
            Vec3 f = new Vec3(-Math.sin(yw), 0, Math.cos(yw)), la = new Vec3(Math.cos(yw), 0, Math.sin(yw));
            Vec3 p1 = c.add(f.scale(2.3)).add(la.scale(0.5)), p2 = c.add(la.scale(2.5)).add(f.scale(0.3));
            k[2] = f;
            p1 = new Vec3(p1.x, suelo(p1.x, p1.z), p1.z);
            p2 = new Vec3(p2.x, suelo(p2.x, p2.z), p2.z);
            k[0] = c;
            k[1] = la;
            Protagonista.get().exacto().ponerEn(p1, giro(p1, c)).mirar(c);
            P[1] = Actor.crear("Odette", "Odette", p2, giro(p2, c));
            P[1].exacto().sostener(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD)).mirar(c);
        });
        Grabadora.Toma q = hacer(n, 8F, 0, x -> {
            double z = suave(0, 8, x);
            return a ? k[0].add(k[2].scale(4.9 - 0.5 * z)).add(k[1].scale(4.9 - 0.5 * z)).add(0, 1.4, 0) : k[0].add(k[2].scale(6.4 - 0.5 * z)).add(k[1].scale(2.0 + 0.8 * z)).add(0, 0.9, 0);
        }, x -> k[0].add(k[1].scale(a ? 0.5 : 1.0)).add(0, a ? 0.6 : 0.9, 0)).conJugador().fov(a ? 60 : 62);
        for (int i = 0; i < 9; i++) {
            int j = i;
            q.en(1.0F + i * 0.68F, () -> {
                Vec3 o = MC.player.getEyePosition(), d = k[0].subtract(o);
                float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) Math.toDegrees(-Math.atan2(d.y, d.horizontalDistance()));
                MC.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                sv(g -> {
                    float v = g.getHealth();
                    yo().setYRot(yaw);
                    yo().setXRot(pitch);
                    yo().attack(g);
                    marca("golpe de Axel " + (j + 1) + ": " + (v - g.getHealth()));
                });
            });
            q.en(1.33F + i * 0.68F, () -> {
                marca("golpe de Odette " + (j + 1));
                P[1].golpear();
                sv(g -> com.axeliscore.combat.Combate.sonido(fin(), k[0], "minecraft:entity.player.attack.strong", 1F, 1.1F));
            });
        }
        Grabadora.grabar(t, q);
    }

    // ------------------------------------------------------------------ K-08

    private static void rompe(String n, boolean a) {
        t.add("fase 3", 9000, () -> {
            t.cmd("gamemode creative @a");
            lleva(s(-14, -14), e(20, 0, 5));
            Guardian.videoCadena = true;
            sv(d -> {
                Vec3 p = s(26, 4);
                d.setPos(p.x, p.y, p.z);
                d.videoMira(e(0, 4, 0));
                d.forzar("suelo");
                d.probarFase(0.45F);
                for (int i = 14; i <= 32; i += 6) {
                    for (int j = -8; j <= 16; j += 6) {
                        net.minecraft.core.BlockPos q = net.minecraft.core.BlockPos.containing(s(i, j).add(0, 3, 0));
                        if (fin().isEmptyBlock(q)) {
                            fin().setBlock(q, net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 11), 2);
                        }
                    }
                }
            });
        });
        Grabadora.Toma q = hacer(n, 8F, 0, x -> {
            double k = suave(0, 8, x);
            return a ? e(3.5 + 1.2 * k, 5.5, 2.2) : e(5.5 + 0.8 * k, -6.0 + 1.0 * k, 2.6);
        }, x -> a ? e(24, 3.0, 8.0) : e(23.0, 4.2, 7.8)).fov(a ? 62 : 64);
        q.en(0F, () -> sv(d -> d.videoMira(e(0, 4, 0))));
        q.en(1.6F, () -> {
            marca("rompe la cadena y ruge");
            sv(d -> d.probarFase(0.24F));
        });
        Grabadora.grabar(t, q);
        t.add("como antes", 200, () -> t.cmd("gamemode survival @a"));
    }

    // ------------------------------------------------------------------ K-09

    private static void juntos(String n, boolean a) {
        t.add("en su lugar", 2500, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("item replace entity @a hotbar.0 with minecraft:netherite_sword");
            lleva(s(12.5, 4), e(27, 4, 8));
            sv(d -> {
                Vec3 p = s(27.5, 4);
                d.setPos(p.x, p.y, p.z);
                d.videoMira(e(0, 4, 0));
                d.forzar("suelo");
            });
        });
        t.add("formados", 1200, () -> {
            Vec3 i = s(12.5, 5.7), d = s(12.5, 2.3);
            P[0] = Actor.crear("Odette", "Odette", i, giro(i, e(27, 5, 0)));
            P[1] = Actor.crear("Rafa", "Rafa", d, giro(d, e(27, 3, 0)));
            for (Actor x : P) {
                x.exacto().sostener(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD)).mirar(e(27, 4, 8));
            }
            Protagonista.get().exacto().mirar(e(27, 4, 8));
        });
        Grabadora.Toma q = hacer(n, 7F, 0, x -> {
            double k = suave(0, 7, x);
            return a ? e(3.6 + 1.0 * k, 4, 1.6) : e(3.8 + 0.6 * k, 6.0 - 0.6 * k, 0.8);
        }, x -> a ? e(27, 4, 8.2) : e(26, 3.0, 8.8)).conJugador().fov(a ? 54 : 58);
        q.en(0F, () -> sv(d -> d.videoMira(e(0, 4, 0))));
        q.en(1.8F, () -> {
            marca("abre las alas y ruge");
            ruge("rugido");
        });
        Grabadora.grabar(t, q);
        t.add("como antes", 200, () -> t.cmd("gamemode survival @a"));
    }
}
//#endif
