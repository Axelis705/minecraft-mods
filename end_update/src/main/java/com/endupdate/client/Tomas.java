//#if MC < 1.20.5
package com.endupdate.client;

import com.axeliscore.plat.Plat;
import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Protagonista;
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

/** (Solo para grabar; esta rama no se une) Las tomas del video vertical del dragón, 26-dic. Escenario {@code end_update_tomas}. */
final class Tomas {
    private static final Minecraft MC = Minecraft.getInstance();
    private static ClientTest.Script t;
    /** El eje de las tomas: sale del centro y pasa entre dos torres. {@code U} hacia afuera, {@code L} de lado. */
    private static final double EJE = Math.toRadians(18);
    private static final Vec3 U = new Vec3(Math.cos(EJE), 0, Math.sin(EJE)), L = new Vec3(-Math.sin(EJE), 0, Math.cos(EJE));

    private Tomas() {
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
            vuelo = false;
            Guardian.videoSitio = null;
            Guardian.videoCuras = null;
            sv(d -> d.discard());
            t.cmd("effect clear @a");
            t.cmd("effect give @a minecraft:resistance infinite 4 true");
            t.cmd("effect give @a minecraft:saturation infinite 1 true");
            t.cmd("item replace entity @a armor.head with air");
            t.cmd("item replace entity @a armor.chest with " + traje);
            t.cmd("item replace entity @a armor.legs with air");
            t.cmd("item replace entity @a armor.feet with air");
            t.cmd("item replace entity @a hotbar.0 with minecraft:netherite_sword{Enchantments:[{id:sharpness,lvl:5}]}");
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

    private static boolean vuelo;
    private static double altoVuelo;

    static void todas(ClientTest.Script s) {
        t = s;
        VerCliente.cadaTick(Tomas::volar);
        Escenario.alEnd(t);
        t.add("ajustes", 6000, () -> {
            com.axeliscore.shaders.client.ShadersCore.calidad(2);
            com.axeliscore.shaders.client.ShadersCore.prender(true);
            MC.options.bobView().set(false);
            MC.options.damageTiltStrength().set(0.0);
            MC.options.screenEffectScale().set(0.0);
            MC.options.fovEffectScale().set(0.0);
        });
        gancho("A");
        gancho("B");
        rayo("A");
        rayo("B");
        cura("A");
        cura("B");
        caida("A");
        caida("B");
        muerte("A");
        muerte("B");
        alas("A");
        alas("B");
        colmillo("A");
        colmillo("B");
        t.add("fin", 500, Grabadora::soltar);
    }

    // ------------------------------------------------------------------ D-01: aterriza enfrente y ruge

    private static void gancho(String c) {
        String n = "D-01" + c;
        if (!Grabadora.quiere(n)) {
            return;
        }
        nuevo("air");
        t.add("en su lugar", 1200, () -> {
            lleva(s(13.5, 4), e(28, 4, 9));
            sv(d -> {
                Vec3 a = e(38, 4, 30);
                d.setPos(a.x, a.y, a.z);
                d.videoMira(e(0, 4, 0));
                d.videoSitioQuieto(a);
            });
        });
        Vec3[] p = {null};
        boolean a = c.equals("A");
        Grabadora.Toma q = hacer(n, 7.5F, 0, x -> {
            if (p[0] == null) {
                p[0] = s(13.5, 4);
            }
            return a ? p[0].add(U.scale(-9.6 + 1.3 * suave(0, 7.5, x))).add(L.scale(0.5)).add(0, 1.15, 0)
                    : p[0].add(U.scale(-7.4 + 0.8 * suave(0, 7.5, x))).add(L.scale(3.3 - 0.7 * suave(0, 7.5, x))).add(0, 0.9, 0);
        }, x -> a ? e(27, 4, 8.5 - 1.2 * suave(1.2, 3, x)) : e(25, 3.0, 8.3 - 1.2 * suave(1.2, 3, x))).conJugador().fov(a ? 55 : 60);
        q.en(0.3F, () -> sv(d -> d.videoAterriza(e(35, 4, 17), s(27, 4))));
        boolean[] ya = {false};
        for (int i = 10; i < 70; i++) {
            q.en(i / 10F + 0.03F, () -> sv(d -> {
                if (!ya[0] && d.momento() == Guardian.SUELO) {
                    ya[0] = true;
                    d.probarFase(0.72F);
                    marca("ruge (casi enseguida de aterrizar)");
                }
            }));
        }
        Grabadora.grabar(t, q);
    }

    // ------------------------------------------------------------------ D-02: el Rayo del vacío

    private static void rayo(String c) {
        String n = "D-02" + c;
        if (!Grabadora.quiere(n)) {
            return;
        }
        boolean a = c.equals("A");
        nuevo("air");
        // corre por una línea recta sobre el mosaico (parejo), con las torres de fondo; él lo persigue volando atrás
        t.add("en su lugar", 2500, () -> {
            lleva(s(-20, 9), e(20, 9, 1.6));
            Guardian.videoEspera = true;
            Guardian.videoSitio = () -> {
                ServerPlayer p = yo();
                return new Vec3(p.getX(), 0, p.getZ()).add(U.scale(a ? -13.5 : -17)).add(L.scale(a ? 0 : 1.2)).add(0, suelo(14, 12) + (a ? 11 : 9), 0);
            };
            sv(d -> {
                Vec3 q = Guardian.videoSitio.get();
                d.setPos(q.x, q.y, q.z);
                d.videoMira(q.add(U));
                d.forzar("rayo");
            });
        });
        t.waitFor("listo", 20000, () -> g().momento() == Guardian.RAYO);
        Grabadora.Toma q = hacer(n, 7.5F, 0, x -> {
            Vec3 p = jugador();
            double y = suelo(14, 12) - p.y, k = suave(0, 7.5, x);
            return a ? p.add(U.scale(-4.9)).add(L.scale(-23 + 1.5 * k)).add(0, y + 6, 0) : p.add(U.scale(8.0 - 0.8 * k)).add(L.scale(-2.2 + 0.9 * k)).add(0, y + 1.1, 0);
        }, x -> {
            Vec3 p = jugador();
            double y = suelo(14, 12) - p.y;
            return a ? p.add(U.scale(-4.9)).add(0, y + 8.2, 0) : p.add(U.scale(-9)).add(L.scale(0.9)).add(0, y + 6.6, 0);
        }).conJugador().fov(a ? 68 : 64);
        q.en(0.2F, () -> {
            marca("apunta");
            sv(d -> Guardian.videoEspera = false);
        });
        q.en(0.9F, () -> {
            marca("corre");
            Protagonista.get().correr(s(17, 9));
        });
        q.en(1.7F, () -> marca("el rayo se enciende (1.5 s después de apuntar)"));
        Grabadora.grabar(t, q);
    }

    // ------------------------------------------------------------------ D-03: se cura con los tres cristales

    private static void cura(String c) {
        String n = "D-03" + c;
        if (!Grabadora.quiere(n)) {
            return;
        }
        boolean a = c.equals("A");
        nuevo("air");
        t.add("en su lugar", 500, () -> {
            lleva(s(6, -5), e(20, 0, 20));
            Guardian.videoSitio = () -> e(20, 0, 21);
            Guardian.videoCuras = new Vec3[] {e(17, 7.5, 14.5), e(16, -7.5, 16.5), e(11, 0.8, 11.5)};
            sv(d -> {
                d.setPos(e(22, 0, 22).x, e(22, 0, 22).y, e(22, 0, 22).z);
                d.videoMira(e(0, 0, 0));
                d.setHealth(d.getMaxHealth() * 0.8F);
                d.forzar("cura");
            });
        });
        t.waitFor("sube los cristales", 30000, () -> g().momento() == Guardian.CURA && g().etapa() == 1);
        t.add("se conectan", 2600, () -> {
        });
        Grabadora.Toma q = hacer(n, 6F, 0, x -> {
            double k = suave(0, 6, x);
            return a ? e(3.4 + 1.8 * k, 3.6 - 2.2 * k, 1.7 + 0.5 * k) : e(12 + 3 * k, 13 - 3 * k, 1.5);
        }, x -> a ? e(16, -1.2, 18.0) : e(17, 0.8, 18.5)).fov(a ? 76 : 78);
        Grabadora.grabar(t, q);
    }

    // ------------------------------------------------------------------ D-04: se cae y le pega en los cristales

    private static void caida(String c) {
        String n = "D-04" + c;
        if (!Grabadora.quiere(n)) {
            return;
        }
        boolean a = c.equals("A");
        nuevo("air");
        t.add("en su lugar", 1200, () -> {
            lleva(s(9, -9), e(24, 0, 10));
            Guardian.videoSitio = () -> e(27, 0, 21);
            sv(d -> {
                Vec3 q = e(27, 0, 21);
                d.setPos(q.x, q.y, q.z);
                d.videoMira(e(0, 0, 0));
                d.setHealth(d.getMaxHealth() * 0.9F);
                d.videoSitioQuieto(q);
            });
        });
        // la cabeza queda a 11 bloques, hacia el centro
        Vec3[] cristal = {null};
        Grabadora.Toma q = hacer(n, 8F, 0.12, x -> {
            double k = suave(1.2, 8, x);
            return a ? e(4.6 - 0.4 * k, 5.4 - 2.2 * k, 2.4) : e(4.8 + 0.6 * k, -9.0 + 1.6 * k, 2.2);
        }, x -> {
            Vec3 d = dragon(), fijo = a ? e(12.6, -2.1, 3.2) : e(14.5, -1.6, 3.3);
            double k = suave(0.9, 2.1, x);
            return d == null ? fijo : d.add(0, 4, 0).add(U.scale(-5)).lerp(fijo, k);
        }).conJugador().fov(a ? 60 : 58);
        q.en(0.4F, () -> sv(d -> {
            d.videoCae(s(24, 0));
            d.videoMira(e(-20, 0, 0));
        }));
        for (int i = 0; i < 34; i++) {
            q.en(0.45F + i * 0.05F, () -> sv(d -> d.videoMira(d.position().add(U.scale(-20)))));
        }
        q.en(2.15F, () -> {
            Vec3 k = Escenario.cliente().cristal(7), o = k.subtract(s(24, 0));
            cristal[0] = k;
            Vec3 afuera = new Vec3(o.x, 0, o.z).normalize().scale(2.1), p = new Vec3(k.x, 0, k.z).add(afuera);
            p = new Vec3(p.x, suelo(p.x, p.z), p.z);
            marca("corre hacia el cristal de la cabeza " + k);
            Protagonista.get().correr(p).mirar(k);
        });
        for (int i = 0; i < 6; i++) {
            q.en(4.0F + i * 0.62F, () -> {
                Vec3 k = Escenario.cliente().cristal(7), o = MC.player.getEyePosition(), d = k.subtract(o);
                float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) Math.toDegrees(-Math.atan2(d.y, d.horizontalDistance()));
                MC.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                sv(g -> {
                    float v = g.getHealth();
                    yo().setYRot(yaw);
                    yo().setXRot(pitch);
                    yo().attack(g);
                    marca("golpe: " + (v - g.getHealth()));
                });
            });
        }
        Grabadora.grabar(t, q);
    }

    // ------------------------------------------------------------------ D-05: la muerte

    private static void muerte(String c) {
        String n = "D-05" + c;
        if (!Grabadora.quiere(n)) {
            return;
        }
        boolean a = c.equals("A");
        nuevo("air");
        t.add("en las últimas", 6000, () -> sv(d -> d.probarFase(0.2F)));
        t.add("en su lugar", 1200, () -> {
            lleva(s(11, -5), e(26, 0, 8));
            sv(d -> {
                Vec3 q = e(26, 0, 15);
                d.setPos(q.x, q.y, q.z);
                d.videoMira(e(0, 0, 0));
                d.videoSitioQuieto(q);
            });
        });
        Grabadora.Toma q = hacer(n, 11F, 0, x -> {
            double k = suave(0, 11, x);
            return a ? e(3.5 - 1.0 * k, -7.5 + 1.0 * k, 1.8) : e(12 + 1 * k, 19 - 5 * k, 3.2);
        }, x -> {
            double k = suave(0.4, 2.2, x), z = suave(7.6, 9.2, x);
            return a ? e(26, 0.5, 14 - 7.5 * k + 6 * z) : e(20.5 + 3 * z, 0, 14 - 8 * k + 6 * z);
        }).conJugador().fov(a ? 62 : 72);
        q.en(0.4F, () -> sv(d -> {
            marca("muere");
            Plat.hurt(d, fin().damageSources().genericKill(), 1.0E9F);
        }));
        Grabadora.grabar(t, q);
    }

    // ------------------------------------------------------------------ D-06: las alas

    private static void volar() {
        if (!vuelo || MC.player == null || !MC.player.isFallFlying()) {
            return;
        }
        // rapidez pareja: planea, y con cada aletazo sube un poco
        Vec3 v = MC.player.getDeltaMovement();
        double falta = altoVuelo - MC.player.getY(), vy = v.y > 0.12 ? v.y * 0.86 : Math.max(-0.10, Math.min(0.06, falta * 0.03));
        MC.player.setDeltaMovement(-U.x * 0.72, vy, -U.z * 0.72);
    }

    private static void alas(String c) {
        String n = "D-06" + c;
        if (!Grabadora.quiere(n)) {
            return;
        }
        boolean a = c.equals("A");
        nuevo("end_update:alas");
        t.add("sin dragón", 1500, () -> sv(d -> d.discard()));
        t.add("al aire", 700, () -> {
            altoVuelo = e(0, 0, 27).y;
            Vec3 q = e(a ? 96 : 78, 0, 30);
            lleva(q, new Vec3(0, q.y + 1.6, 0));
        });
        t.add("abre", 100, () -> MC.getSingleplayerServer().execute(() -> yo().startFallFlying()));
        t.waitFor("vuela", 5000, () -> MC.player.isFallFlying());
        t.add("parejo", 900, () -> {
            vuelo = true;
            MC.player.setYRot((float) Math.toDegrees(Math.atan2(U.x, -U.z)));
            MC.player.setXRot(4);
        });
        Vec3 f = U.scale(-1);
        Grabadora.Toma q = hacer(n, 7.5F, 0, x -> {
            double k = suave(0, 7.5, x);
            return a ? jugador().add(f.scale(-5.8)).add(L.scale(2.4 - 4.0 * k)).add(0, 2.4 - 0.6 * k, 0) : jugador().add(f.scale(7.5 - 1.0 * k)).add(L.scale(-3.8 + 1.2 * k)).add(0, -0.9 + 1.6 * k, 0);
        }, x -> jugador().add(0, 0.7, 0).add(f.scale(a ? 1.5 : 0))).conJugador().fov(60);
        for (float s : new float[] {1.0F, 3.2F, 5.4F}) {
            q.en(s, () -> {
                marca("aletazo");
                MC.options.keyJump.setDown(true);
            });
            q.en(s + 0.2F, () -> MC.options.keyJump.setDown(false));
        }
        Grabadora.grabar(t, q);
    }

    // ------------------------------------------------------------------ D-07: el Colmillo (la daga fundida con el del dragón) lanza su Rayo del Vacío

    private static void colmillo(String c) {
        String n = "D-07" + c;
        if (!Grabadora.quiere(n)) {
            return;
        }
        boolean a = c.equals("A");
        nuevo("air");
        t.add("en su lugar", 2500, () -> {
            t.cmd("item replace entity @a hotbar.0 with end_update:colmillo");
            lleva(s(8, 4), e(27, 4, 12));
            sv(d -> {
                Vec3 q = e(27, 4, 7);
                d.setPos(q.x, q.y, q.z);
                d.videoMira(e(0, 4, 0));
                d.videoSitioQuieto(q);
            });
        });
        Vec3[] p = {null};
        Grabadora.Toma q = hacer(n, 6.5F, 0, x -> {
            if (p[0] == null) {
                p[0] = s(8, 4);
            }
            double k = suave(0, 6.5, x);
            return a ? p[0].add(U.scale(-5.6 - 0.9 * k)).add(L.scale(0.9)).add(0, 1.5, 0) : p[0].add(U.scale(-6.0 + 0.8 * k)).add(L.scale(3.4 - 0.6 * k)).add(0, 0.9, 0);
        }, x -> a ? e(24, 3.7, 9.0) : e(20, 3.4, 7.6)).conJugador().fov(a ? 58 : 62);
        q.en(0F, () -> {
            Vec3 o = MC.player.getEyePosition(), d = e(20, 4, 12.5).subtract(o);
            MC.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            MC.player.setXRot((float) Math.toDegrees(-Math.atan2(d.y, d.horizontalDistance())));
        });
        q.en(0.6F, () -> {
            marca("levanta la hoja y carga");
            MC.options.keyUse.setDown(true);
        });
        q.en(2.4F, () -> {
            marca("suelta el rayo");
            MC.options.keyUse.setDown(false);
        });
        Grabadora.grabar(t, q);
    }
}
//#endif
