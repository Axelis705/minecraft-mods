package com.campanero.client;

import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Protagonista;
import com.campanero.Arena;
import com.campanero.Campanero;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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

    private static void jugador(ClientTest.Script t, double z, double mira) {
        t.add("jugador", 1200, () -> t.cmd("tp @a 0.5 171 " + (C.z + z) + " 180 0"));
        t.add("viéndolo", 1500, () -> Protagonista.get().exacto().mirar(p(0, mira, 0)));
    }

    private static void toma(ClientTest.Script t, Grabadora.Toma x) {
        Grabadora.grabar(t, x);
        t.add("soltar", 300, Grabadora::soltar);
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
        for (String[] h : new String[][] {{"C-01", "18000"}, {"P-01a", "13100"}, {"P-01b", "12700"}, {"P-01c", "23300"}}) {
            if (Grabadora.quiere(h[0])) {
                t.add("hora " + h[0], 1500, () -> t.cmd("time set " + h[1]));
                toma(t, new Grabadora.Toma(h[0], h[0].startsWith("P") ? 0.2F : 5F, riel(p(0, 2.8, 16.2), p(0, 2.5, 13.8), p(0, 4.7, 0), p(0, 4.9, 0), 0, 5)).conJugador().fov(60).sinAvisos().sinDestellos());
            }
        }
        t.add("noche", 800, () -> t.cmd("time set 18000"));
        // C-02: de la catedral al futuro (se recorta a 5 s: el golpe que lo provoca va antes)
        if (Grabadora.quiere("C-02")) {
            jefe(t, false, 0, 9000);
            jugador(t, 7, 5.5);
            toma(t, new Grabadora.Toma("C-02", 8F, cambio()).conJugador().fov(62).sinAvisos().sinDestellos().en(0.3F, () -> Escenario.sv(Escenario::aLaQueSigue)));
        }
        // C-06: los corazones
        if (Grabadora.quiere("C-06")) {
            t.add("sin jefe", 1500, () -> Escenario.mundo().getServer().execute(() -> {
                ServerLevel l = Escenario.mundo();
                l.getEntitiesOfClass(Campanero.class, new AABB(BlockPos.containing(C)).inflate(90)).forEach(net.minecraft.world.entity.Entity::discard);
            }));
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
