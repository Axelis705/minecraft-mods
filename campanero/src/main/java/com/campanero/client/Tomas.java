package com.campanero.client;

import com.axeliscore.combat.Combate;
import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Protagonista;
import com.campanero.Arena;
import com.campanero.Campanero;
import com.campanero.CampaneroMod;
import com.campanero.Suceso;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;

/**
 * (Solo para grabar, con {@code grabar.yml}) "campanero_vertical": las tomas que completan el video vertical de Axelis. La arena va en el cielo,
 * como en su pelea; todo lo importante cabe en la franja del centro (608 de 1920) y los destellos van tenues ({@link Magia#tenue}). En el juego
 * normal nada de esto corre.
 */
final class Tomas {
    private static final Vec3 C = new Vec3(0.5, 171, 0.5);
    /** Solo los corazones de Minecraft, enormes y sobre negro. */
    private static boolean corazones;

    private Tomas() {
    }

    static void registrar() {
        ClientTest.scenario("campanero_vertical", Tomas::vertical);
        if (!Grabadora.ACTIVA) {
            return;
        }
        // al final de la fila: la grabadora ya quitó toda la interfaz y aquí se regresan solo los corazones
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, RenderGuiOverlayEvent.Pre.class, e -> {
            if (Barra.ficha != null && Barra.ficha.ancho > 0) {
                boolean aqui = e.getOverlay().id().toString().equals("minecraft:player_health");
                if (aqui) {
                    int w = e.getWindow().getGuiScaledWidth(), h = e.getWindow().getGuiScaledHeight();
                    e.getGuiGraphics().fill(0, 0, w, h, 0xFF000000);
                    Barra.dibujar(new com.axeliscore.plat.client.G(e.getGuiGraphics()), w, h);
                }
                e.setCanceled(true);
                return;
            }
            if (!corazones) {
                return;
            }
            boolean son = e.getOverlay().id().toString().equals("minecraft:player_health");
            e.setCanceled(!son);
            if (son) {
                var g = e.getGuiGraphics();
                var w = e.getWindow();
                int an = w.getGuiScaledWidth(), al = w.getGuiScaledHeight();
                g.fill(0, 0, an, al, 0xFF000000);
                // siete pixeles de pantalla por cada pixel de Minecraft: los 81 de la fila ocupan 567 de los 608 del centro
                float gs = (float) w.getGuiScale(), k = 7 / gs, x = an / 2F - 91 + 40.5F, y = al - 39 + 4.5F;
                g.pose().pushPose();
                g.pose().translate(Math.round((an / 2F - x * k) * gs) / gs, Math.round((al / 2F - y * k) * gs) / gs, 0);
                g.pose().scale(k, k, 1);
            }
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, RenderGuiOverlayEvent.Post.class, e -> {
            if (corazones && e.getOverlay().id().toString().equals("minecraft:player_health")) {
                e.getGuiGraphics().pose().popPose();
            }
        });
    }

    private static Vec3 p(double x, double y, double z) {
        return C.add(x, y, z);
    }

    /** Va de un punto a otro: arranca suave, sigue parejo y frena suave (sin el acelerón de en medio). */
    private static Grabadora.Camara riel(Vec3 a, Vec3 b, Vec3 ma, Vec3 mb, float desde, float hasta) {
        return s -> {
            double u = Math.max(0, Math.min(1, (s - desde) / (hasta - desde))), r = 0.22, k;
            k = u < r ? u * u / (2 * r) : u > 1 - r ? 1 - r - (1 - u) * (1 - u) / (2 * r) : u - r / 2;
            k /= 1 - r;
            return new Grabadora.Vista(a.lerp(b, k), ma.lerp(mb, k));
        };
    }

    private static void jefe(ClientTest.Script t, boolean dormido, int fase, int ms) {
        t.add("jefe", ms, () -> Escenario.mundo().getServer().execute(() -> {
            ServerLevel l = Escenario.mundo();
            l.getEntitiesOfClass(Campanero.class, new AABB(BlockPos.containing(C)).inflate(90)).forEach(net.minecraft.world.entity.Entity::discard);
            Campanero j = Campanero.invocar(l, C, 0, dormido);
            j.goalSelector.removeAllGoals(g -> true);
            j.targetSelector.removeAllGoals(g -> true);
            j.conIA = false;
            j.setNoAi(dormido);                                                 // que no despierte por tenerlo cerca
            if (!dormido) {
                j.ponerCaratula();
            }
            if (fase > 0) {
                j.forzarFase(fase);
            }
        }));
    }

    private static float ultimoTic = -9;

    private static void fuera(ClientTest.Script t) {
        t.add("sin jefe", 1500, () -> Escenario.mundo().getServer().execute(() -> {
            ServerLevel l = Escenario.mundo();
            l.getEntitiesOfClass(Campanero.class, new AABB(BlockPos.containing(C)).inflate(90)).forEach(net.minecraft.world.entity.Entity::discard);
        }));
    }

    /** Un sonido del mod, sin lugar (suena parejo en los dos lados). */
    private static void oido(String n, float fuerza, float tono) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(new ResourceLocation(CampaneroMod.MODID, n)), tono, fuerza));
    }

    private static void jugador(ClientTest.Script t, double z, double mira) {
        t.add("jugador", 1200, () -> t.cmd("tp @a 0.5 171 " + (C.z + z) + " 180 0"));
        t.add("viéndolo", 1500, () -> Protagonista.get().exacto().mirar(p(0, mira, 0)));
    }

    private static void toma(ClientTest.Script t, Grabadora.Toma x) {
        Grabadora.grabar(t, x);
        t.add("soltar", 300, Grabadora::soltar);
    }

    private static Grabadora.Camara acercarse() {
        return riel(p(0, 2.9, 17.4), p(0, 2.6, 14.7), p(0, 4.5, 0), p(0, 4.5, 0), 0, 5);
    }

    /** Un sonido del mod donde está él. */
    private static void sonido(String n, float fuerza, float tono) {
        Escenario.sv(j -> Combate.sonido(j.level(), j.position(), "campanero:" + n, fuerza, tono));
    }

    private static void suceso(int tipo, double alto, int dura, float a, float b) {
        Escenario.sv(j -> Suceso.poner(j.level(), tipo, j.position().add(0, alto, 0), 0, dura, a, b, 0));
    }

    /** Segundo de la toma C-05 -> segundo de la muerte de verdad (lo mismo que COMPAS en herramientas/coreografia.py). */
    private static final float[][] COMPAS = {{0, 2.35F}, {0.85F, 3.2F}, {1.15F, 3.6F}, {2.55F, 6.75F}, {2.75F, 7.0F}, {6.0F, 12.7F}};

    private static float compas(float s) {
        for (int i = 1; i < COMPAS.length; i++) {
            if (s <= COMPAS[i][0]) {
                return Mth.lerp((s - COMPAS[i - 1][0]) / (COMPAS[i][0] - COMPAS[i - 1][0]), COMPAS[i - 1][1], COMPAS[i][1]);
            }
        }
        return COMPAS[COMPAS.length - 1][1];
    }

    /** Cuántas vueltas lleva la manecilla de C-08: una despacio y luego cada vez más rápido. */
    private static float vueltas(float s) {
        return 0.16F * s + 0.045F * s * s + 0.052F * s * s * s;
    }

    private static int ultimaHora;

    /** La barra de C-07: se vacía con cuatro golpes, espera un segundo y se llena con el color de la fase que sigue; dos veces. */
    private static void barra(float s) {
        float q = s < 3.05F ? s - 0.25F : s - 3.05F;
        int de = s < 3.05F ? 0 : 1;
        Barra.ficha.fase = de + (q >= 1.8F ? 1 : 0);
        float v = 1;
        if (q >= 0 && q < 1.8F) {
            v = Math.max(0, 1 - 0.25F * (1 + (int) (q / 0.2F)));
        }
        Barra.ficha.vida = v;
    }

    /** La cámara de los dos cambios de época: la misma, para que peguen uno con otro. */
    private static Grabadora.Camara cambio() {
        return riel(p(0, 4.7, 17), p(0, 4.4, 15.4), p(0, 4.5, 0), p(0, 4.5, 0), 1.2F, 7.6F);
    }

    static void vertical(ClientTest.Script t) {
        Magia.tenue = 0.3F;
        Mundo.rapidez = 1.3F;
        t.add("preparar", 2500, () -> {
            for (String s : new String[] {"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false",
                    "gamerule naturalRegeneration false", "gamerule announceAdvancements false", "difficulty normal", "weather clear", "time set 18000", "gamemode creative @a",
                    "kill @e[type=!player]", "fill -3 170 14 3 170 20 minecraft:stone", "tp @a 0.5 171 17.5 180 0"}) {
                t.cmd(s);
            }
        });
        t.add("arena", 5000, () -> Escenario.mundo().getServer().execute(() -> Arena.construir(Escenario.mundo(), BlockPos.containing(C).below())));
        t.add("equipo", 800, () -> t.cmd("execute as @p run kit"));
        t.add("hud", 500, () -> t.hud(false));

        // C-01: de espaldas, chiquito, frente al gigante quieto
        jefe(t, true, 0, 3000);
        jugador(t, 7, 5.5);
        for (String[] h : new String[][] {{"C-01", "13000"}}) {
            if (Grabadora.quiere(h[0])) {
                t.add("hora " + h[0], 1500, () -> t.cmd("time set " + h[1]));
                toma(t, new Grabadora.Toma(h[0], 5F, acercarse()).conJugador().fov(60).sinAvisos().sinDestellos());
            }
        }
        // C-01B: la misma toma, pero despierta: un toque de campana, cae, se levanta y se queda viéndolo
        if (Grabadora.quiere("C-01B")) {
            jefe(t, true, 0, 3000);
            jugador(t, 7, 5.5);
            t.add("anochecer", 1500, () -> t.cmd("time set 13000"));
            toma(t, new Grabadora.Toma("C-01B", 5F, acercarse()).conJugador().fov(60).sinAvisos().sinDestellos()
                    .en(0.15F, () -> Escenario.sv(j -> {
                        j.despertarAhora();
                        j.playAction("toma_despierta");
                    })).en(1.2F, () -> sonido("campanada", 4F, 1F)));
        }
        t.add("noche", 800, () -> t.cmd("time set 18000"));
        // C-02: de la catedral al futuro (se recorta a 5 s: el golpe que lo provoca va antes)
        if (Grabadora.quiere("C-02")) {
            jefe(t, false, 0, 9000);
            jugador(t, 7, 5.5);
            toma(t, new Grabadora.Toma("C-02", 8F, cambio()).conJugador().fov(62).sinAvisos().sinDestellos().en(0.3F, () -> Escenario.sv(Escenario::aLaQueSigue)));
        }
        // C-03: del futuro a la caída, con la cámara de C-02
        if (Grabadora.quiere("C-03")) {
            jefe(t, false, 1, 10000);
            jugador(t, 7, 5.5);
            toma(t, new Grabadora.Toma("C-03", 8F, cambio()).conJugador().fov(62).sinAvisos().sinDestellos().en(0.3F, () -> Escenario.sv(Escenario::aLaQueSigue)));
        }
        // C-04: la Gran Campana le cae encima y él se quita corriendo hacia la cámara (se recorta a 4 s)
        if (Grabadora.quiere("C-04")) {
            jefe(t, false, 1, 10000);
            double ang = Math.toRadians(15), sx = Math.sin(ang), sz = Math.cos(ang);
            t.add("atrás", 1500, () -> Escenario.sv(j -> {
                j.moveTo(C.x - sx * 9, C.y, C.z - sz * 9, -15, 0);
                j.yBodyRot = j.yHeadRot = -15;
            }));
            t.add("en medio", 1200, () -> t.cmd("tp @a " + (C.x + sx) + " 171 " + (C.z + sz) + " 165 0"));
            t.add("viéndolo", 1500, () -> Protagonista.get().exacto().mirar(p(-sx * 9, 5, -sz * 9)));
            toma(t, new Grabadora.Toma("C-04", 6.5F, riel(p(sx * 23, 6.1, sz * 23), p(sx * 21.4, 5.5, sz * 21.4), p(0, 5.8, 0), p(0, 5.5, 0), 0.8F, 6)).conJugador().fov(62).sinAvisos().sinDestellos()
                    .en(0.1F, () -> Escenario.ataque("requiem"))
                    .en(1.85F, () -> Protagonista.get().mirarAdelante().correr(p(sx * 9, 0, sz * 9)))
                    .en(4.0F, () -> Protagonista.get().mirar(p(0, 5, 0))));
        }
        // C-05: se arrodilla, revienta su campana y su reloj sube y se deshace
        if (Grabadora.quiere("C-05")) {
            jefe(t, false, 2, 10000);
            jugador(t, 7, 5.5);
            Grabadora.Camara cam = riel(p(0, 4.7, 17), p(0, 4.5, 16), p(0, 4.9, 0), p(0, 5.4, 0), 0.5F, 6);
            Grabadora.Toma x = new Grabadora.Toma("C-05", 6F, s -> {
                Trucos.muerte = compas(s) * 20;
                Trucos.deshecho = Mth.clamp((s - 4.55F) / 1.25F, 0, 1);
                return cam.en(s);
            }).conJugador().fov(62).sinAvisos().sinDestellos();
            x.en(0, () -> Escenario.sv(j -> {
                j.hora(12);
                j.playAction("toma_muerte");
            }));
            t.add("sin encandilar", 100, () -> {
                Magia.tenue = 0.14F;
                Magia.chispas = 0.5F;
            });
            x.en(0.86F, () -> {
                sonido("cae", 4F, 1F);
                suceso(Suceso.GOLPE, 0, 30, 4F, 0);
            });
            float[] cruje = {1.51F, 1.91F, 2.23F};
            for (int i = 0; i < 3; i++) {
                int k = i;
                x.en(cruje[i], () -> {
                    sonido("romper", 3F, 0.7F + 0.1F * k);
                    suceso(Suceso.DESTELLO, 3, 9, 2.6F + 0.7F * k, 0);
                    Escenario.sv(j -> j.hora(9 - 3 * k));
                });
            }
            x.en(2.75F, () -> {
                sonido("muerte", 7F, 1F);
                suceso(Suceso.DESTELLO, 4.5, 24, 9F, 0);
                suceso(Suceso.COLUMNA, 0, 70, 60F, 4.6F);
                suceso(Suceso.ONDA, 0, 44, 1F, 0);
                suceso(Suceso.GOLPE, 0, 44, 10F, 0);
                Escenario.sv(j -> j.hora(0));
            });
            x.en(4.4F, () -> sonido("final", 6F, 1F));
            toma(t, x);
            t.add("fin muerte", 300, () -> {
                Trucos.nada();
                Magia.tenue = 0.3F;
                Magia.chispas = 1;
            });
        }
        // C-07: solo su barra
        if (Grabadora.quiere("C-07")) {
            fuera(t);
            t.add("supervivencia", 1500, () -> t.cmd("gamemode survival @a"));
            Grabadora.Toma x = new Grabadora.Toma("C-07", 6F, s -> {
                barra(s);
                return null;
            }).primeraPersona().conTextos().sinMano().sinAvisos().sinDestellos();
            t.add("barra llena", 1500, () -> {
                Barra.ficha = new Barra.Ficha();
                Barra.ficha.ancho = 604;
            });
            for (float z : new float[] {0.25F, 3.05F}) {
                for (int i = 0; i < 4; i++) {
                    float tono = 1 - 0.06F * i;
                    x.en(z + 0.2F * i, () -> oido("herido", 0.55F, tono));
                }
                x.en(z + 1.8F, () -> oido("cargar", 0.6F, 1F));
            }
            toma(t, x);
            t.add("fin barra", 300, () -> Barra.ficha = null);
            t.add("creativo", 300, () -> t.cmd("gamemode creative @a"));
        }
        // C-08: el reloj de su espalda, de cerca y de frente (desde atrás los números salen al revés): suelto en el cielo, como cuando muere
        if (Grabadora.quiere("C-08")) {
            t.add("sin épocas", 100, () -> Mundo.apagado = true);
            jefe(t, false, 0, 5000);
            jugador(t, 9, 5.5);
            t.add("anochecer 2", 1500, () -> t.cmd("time set 13000"));
            Grabadora.Camara cam = riel(p(0, 30.9, 17.6), p(0, 31.1, 16.5), p(0, 31.27, 0), p(0, 31.27, 0), 0, 4);
            Grabadora.Toma x = new Grabadora.Toma("C-08", 4F, s -> {
                float v = vueltas(s) * 12;
                Trucos.manecilla = v * 30;
                Trucos.horas = Math.min(12, (int) v);
                if ((int) v > ultimaHora && s * 20 - ultimoTic >= 1.2F) {
                    ultimoTic = s * 20;
                    oido((int) v % 2 == 0 ? "tic" : "tac", 0.9F, 1);
                }
                ultimaHora = (int) v;
                return cam.en(s);
            }).conJugador().fov(46).sinAvisos().sinDestellos();
            t.add("reloj", 900, () -> {
                ultimaHora = 0;
                Trucos.manecilla = 0;
                Trucos.horas = 0;
                Trucos.luz = 0.55F;
                Minecraft.getInstance().options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
                Escenario.sv(j -> j.playAction("toma_reloj"));
            });
            toma(t, x);
            t.add("fin reloj", 300, () -> {
                Trucos.nada();
                Mundo.apagado = false;
                Minecraft.getInstance().options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
            });
        }
        // C-06: los corazones
        if (Grabadora.quiere("C-06")) {
            fuera(t);
            t.add("cinco corazones", 3000, () -> {
                t.cmd("clear @a");
                t.cmd("gamemode survival @a");
                Escenario.mundo().getServer().execute(() -> Escenario.yo().setHealth(10));
            });
            toma(t, new Grabadora.Toma("C-06", 5F, null).primeraPersona().conTextos().sinMano().sinAvisos().sinDestellos()
                    .en(0F, () -> corazones = true).en(1.5F, () -> t.cmd("damage @p 7 minecraft:generic")));
            t.add("fin corazones", 300, () -> corazones = false);
        }
        t.add("fin", 500, () -> t.log("tomas listas"));
    }
}
