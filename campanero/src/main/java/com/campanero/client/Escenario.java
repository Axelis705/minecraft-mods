package com.campanero.client;

import com.axeliscore.combat.Ataque;
import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Protagonista;
import com.campanero.Arena;
import com.campanero.Campanero;
import com.campanero.Suceso;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * (Pruebas, CI) "campanero_video": cada momento de la pelea como una toma (con {@code grabar.yml}); "campanero": comprueba las mecánicas
 * con un jugador de verdad (la onda pega en el piso y no en el aire, el reloj llega a las doce, la campanada se rompe, muere).
 */
final class Escenario {
    static final Vec3 CENTRO = new Vec3(0.5, -60, 0.5);

    private Escenario() {
    }

    static void registrar() {
        if (ClientTest.enabled()) {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(Escenario::mirar);
        }
        Tomas.registrar();
        ClientTest.scenario("campanero_video", Escenario::video);
        ClientTest.scenario("campanero", Escenario::pelea);
        ClientTest.scenario("campanero_solo", Escenario::solo);
        ClientTest.scenario("campanero_probar", Escenario::probar);
        ClientTest.scenario("campanero_varios", Varios::varios);
    }

    static ServerLevel mundo() {
        return Minecraft.getInstance().getSingleplayerServer().overworld();
    }

    /** El jefe vivo y cuántos hay, mirados por el propio servidor en cada tick (leer sus entidades desde el cliente lo puede cerrar). */
    private static volatile Campanero visto;
    private static volatile int cuantosHay;

    private static final float LIMITE_NEGROS = 2F;

    private static void mirar(net.minecraftforge.event.TickEvent.ServerTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) {
            return;
        }
        Campanero j = null;
        int n = 0;
        for (var x : e.getServer().overworld().getAllEntities()) {
            if (x instanceof Campanero c && c.isAlive()) {
                j = c;
            }
            n += x instanceof Campanero ? 1 : 0;
        }
        visto = j;
        cuantosHay = n;
    }

    static Campanero jefe() {
        return visto;
    }

    static void sv(Consumer<Campanero> c) {
        Minecraft.getInstance().getSingleplayerServer().execute(() -> {
            Campanero j = jefe();
            if (j != null) {
                c.accept(j);
            }
        });
    }

    static void ataque(String id) {
        sv(j -> {
            Ataque a = j.buscarAtaque(id);
            j.empezar(a, j.level().getNearestPlayer(j, 64));
        });
    }

    static void nuevo(ClientTest.Script t, String nombre, boolean dormido, int fase, int hora, int ms) {
        t.add("jefe " + nombre, ms, () -> Minecraft.getInstance().getSingleplayerServer().execute(() -> {
            ServerLevel l = mundo();
            l.getEntitiesOfClass(Campanero.class, new AABB(BlockPos.containing(CENTRO)).inflate(90)).forEach(net.minecraft.world.entity.Entity::discard);
            Campanero j = Campanero.invocar(l, CENTRO, 0, dormido);
            j.goalSelector.removeAllGoals(g -> true);
            j.targetSelector.removeAllGoals(g -> true);
            j.conIA = false;
            if (fase > 0) {
                j.forzarFase(fase);
            }
            if (hora > 0) {
                l.getServer().getCommands().performPrefixedCommand(l.getServer().createCommandSourceStack(), "execute positioned 0 -59 0 run campanero hora " + hora);
            }
        }));
    }

    static void preparar(ClientTest.Script t) {
        t.add("preparar", 2000, () -> {
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doWeatherCycle false");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule sendCommandFeedback false");
            t.cmd("gamerule doImmediateRespawn true");
            t.cmd("weather clear");
            t.cmd("time set 18000");
            t.cmd("gamemode creative @a");
            t.cmd("kill @e[type=!player]");
            t.cmd("tp @a 0.5 -60 34 180 0");
        });
        t.add("arena", 4000, () -> mundo().getServer().execute(() -> Arena.construir(mundo(), BlockPos.containing(CENTRO).below())));
        t.add("hud", 500, () -> t.hud(false));
    }

    /** Cámara que va de un punto a otro (suave) mirando de un punto a otro. */
    private static Grabadora.Camara viaje(Vec3 a, Vec3 b, Vec3 ma, Vec3 mb, float seg) {
        return s -> {
            double k = Math.min(1, Math.max(0, s / seg));
            k = k * k * (3 - 2 * k);
            return new Grabadora.Vista(CENTRO.add(a.lerp(b, k)), CENTRO.add(ma.lerp(mb, k)));
        };
    }

    private static Grabadora.Camara orbita(double r, double alto, double desde, double hasta, Vec3 mira, float seg) {
        return s -> {
            double k = Math.min(1, s / seg), a = Math.toRadians(desde + (hasta - desde) * (k * k * (3 - 2 * k)));
            return new Grabadora.Vista(CENTRO.add(Math.sin(a) * r, alto, Math.cos(a) * r), CENTRO.add(mira));
        };
    }

    private static Vec3 p(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    /** La misma cámara que ve el jugador en esa cinemática (empieza {@code tarda} segundos después). */
    private static Grabadora.Camara cine(String n, float tarda) {
        return s -> {
            Vec3[] v = Cinta.vista(n, 0, CENTRO, (float) Math.max(0, s - tarda));
            return new Grabadora.Vista(v[0], v[1]);
        };
    }

    /** Le deja un poquito de vida de esta fase y le pega: pasa a la que sigue. */
    static void aLaQueSigue(Campanero j) {
        j.setHealth(j.getMaxHealth() * (j.fase() == 0 ? 0.665F : 0.335F));
        j.invulnerableTime = 0;
        j.hurt(j.level().damageSources().playerAttack(yo()), 300);
    }

    private static void golpeCristal() {
        sv(j -> {
            Suceso s = j.cristalListo();
            if (s != null) {
                s.hurt(j.level().damageSources().playerAttack(yo()), 7);
            }
        });
    }

    private static void toma(ClientTest.Script t, Grabadora.Toma x) {
        Grabadora.grabar(t, x);
        t.add("soltar", 300, Grabadora::soltar);
    }

    static void video(ClientTest.Script t) {
        preparar(t);
        nuevo(t, "dormido", true, 0, 0, 2500);
        toma(t, new Grabadora.Toma("C-01", 13F, cine("entrada", 0.45F)).fov(48).sinAvisos()
                .en(0.4F, () -> sv(Campanero::despertarAhora)));
        nuevo(t, "tajo", false, 0, 3, 2500);
        toma(t, new Grabadora.Toma("C-02", 4.2F, viaje(p(9, 2.2, 10), p(11, 3, 8), p(0, 3.2, 2.5), p(0, 3, 3.5), 4F)).fov(64).en(0.3F, () -> ataque("tajo")));
        nuevo(t, "estocada", false, 0, 3, 2500);
        toma(t, new Grabadora.Toma("C-03", 3.2F, viaje(p(12, 3, 11), p(12, 2.4, 13), p(0, 3, 4), p(0, 3, 10), 2.5F)).fov(64).en(0.3F, () -> ataque("estocada")));
        nuevo(t, "campanada", false, 2, 6, 5500);
        toma(t, new Grabadora.Toma("C-04", 4.5F, viaje(p(-7, 4, 13), p(-9, 7, 16), p(0, 3, 0), p(0, 2, 0), 4.5F)).fov(66).en(0.4F, () -> ataque("campanada")));
        nuevo(t, "clavar", false, 0, 7, 2500);
        toma(t, new Grabadora.Toma("C-05", 7.5F, orbita(15.5, 9.5, 20, 80, p(0, 1, 0), 7.5F)).fov(72).en(0.3F, () -> ataque("clavar")));
        nuevo(t, "ultima", false, 1, 12, 5500);
        toma(t, new Grabadora.Toma("C-06", 14F, viaje(p(-4, 1.3, 11), p(3.5, 2.2, 10.5), p(0, 5.2, 0), p(0, 5.2, 0), 10F)).fov(72)
                .en(0.3F, () -> ataque("ultima")).en(9.2F, () -> sv(Campanero::romperCristales)));
        nuevo(t, "ultima cae", false, 2, 12, 5500);
        toma(t, new Grabadora.Toma("C-07", 26.5F, orbita(15.5, 3.2, -30, 24, p(0, 6, 0), 26F)).fov(76).en(0.3F, () -> ataque("ultima")));
        nuevo(t, "muerte", false, 2, 12, 5500);
        toma(t, new Grabadora.Toma("C-08", 14F, cine("salida", 0.35F)).fov(50)
                .en(0.3F, () -> sv(j -> j.hurt(j.level().damageSources().fellOutOfWorld(), 99999))));
        nuevo(t, "pendulo", false, 1, 6, 5500);
        toma(t, new Grabadora.Toma("C-11", 11F, orbita(21, 5, 35, 75, p(0, 6, 0), 11F)).fov(76).en(0.3F, () -> ataque("pendulo")));
        nuevo(t, "requiem", false, 1, 6, 5500);
        toma(t, new Grabadora.Toma("C-12", 10F, viaje(p(-15, 2, 38), p(-11, 5, 44), p(0, 8, 14), p(0, 5, 24), 6F)).fov(74).en(0.3F, () -> ataque("requiem")));
        nuevo(t, "horas", false, 1, 6, 5500);
        toma(t, new Grabadora.Toma("C-13", 7.5F, orbita(20, 11, -20, 20, p(0, 5, 0), 7.5F)).fov(78).en(0.3F, () -> ataque("horas")));
        nuevo(t, "engranes", false, 2, 6, 5500);
        toma(t, new Grabadora.Toma("C-14", 7F, viaje(p(16, 6, 20), p(9, 5, 24), p(0, 3, 4), p(0, 3, 6), 6F)).fov(74).en(0.3F, () -> ataque("engranes")));
        nuevo(t, "molinete", false, 1, 5, 5500);
        toma(t, new Grabadora.Toma("C-15", 5F, viaje(p(10, 3, 12), p(8, 2.4, 15), p(0, 3, 1), p(0, 3, 5), 4.5F)).fov(66).en(0.3F, () -> ataque("molinete")));
        nuevo(t, "al futuro", false, 0, 5, 9000);
        toma(t, new Grabadora.Toma("C-16", 9F, cine("cambio", 0.4F)).fov(62).en(0.3F, () -> sv(Escenario::aLaQueSigue)));
        nuevo(t, "a la caida", false, 1, 5, 9000);
        toma(t, new Grabadora.Toma("C-17", 10F, cine("cambio", 0.4F)).fov(62).en(0.3F, () -> sv(Escenario::aLaQueSigue)));
        nuevo(t, "cristales", false, 0, 12, 9000);
        toma(t, new Grabadora.Toma("C-18", 15F, orbita(17.5, 4.5, -50, 30, p(0, 3.5, 0), 15F)).fov(74).en(0.3F, () -> ataque("ultima"))
                .en(4.6F, Escenario::golpeCristal).en(5.3F, Escenario::golpeCristal).en(6.0F, Escenario::golpeCristal).en(7.4F, Escenario::golpeCristal).en(8.0F, Escenario::golpeCristal).en(8.6F, Escenario::golpeCristal)
                .en(10.0F, Escenario::golpeCristal).en(10.6F, Escenario::golpeCristal).en(11.2F, Escenario::golpeCristal));
        for (int k = 0; k < 3; k++) {
            int f = k;
            nuevo(t, "sentencia " + f, false, f, 5, 9000);
            toma(t, new Grabadora.Toma("C-2" + f, 7.5F, f == 1 ? orbita(19, 13, -30, 10, p(0, 1, 0), 7.5F) : viaje(p(-13, 2.2, 15), p(-15, 4.5, 15), p(2, 4.5, 0), p(1, 3.5, 0), 7F)).fov(78).en(0.3F, () -> ataque(f == 0 ? "tajo" : "sentencia"))
                    .en(4F, () -> {
                        if (f == 0) {
                            ataque("molinete");
                        }
                    }));
        }
        // con el jugador: salta la onda, y corre de su propio eco
        nuevo(t, "salto", false, 0, 4, 2500);
        t.add("al frente", 1200, () -> {
            t.cmd("gamemode survival @a");
            t.cmd("effect give @a minecraft:resistance 600 4 true");
            t.cmd("tp @a 0.5 -60 10.5 180 0");
        });
        t.add("listo", 800, () -> Protagonista.get().mirarAdelante());
        toma(t, new Grabadora.Toma("C-09", 4F, viaje(p(5.5, 1.5, 14.5), p(4.5, 1.2, 14), p(-0.5, 2.6, 3), p(-0.5, 2.4, 3), 3.5F)).conJugador().fov(66).sinAvisos()
                .en(0.3F, () -> ataque("campanada")).en(1.74F, () -> Protagonista.get().saltar()));
        nuevo(t, "eco", false, 1, 6, 5500);
        t.add("a correr", 1500, () -> {
            Protagonista.get().cortar();
            t.cmd("tp @a -9.5 -60 9.5 -90 0");
        });
        t.add("listo 2", 800, () -> Protagonista.get().mirarAdelante());
        toma(t, new Grabadora.Toma("C-10", 9.5F, viaje(p(5, 6.5, 16.5), p(3, 5, 16), p(0, 0.8, 5), p(0, 0.9, 6), 9F)).conJugador().fov(66).sinAvisos()
                .en(0.1F, () -> Protagonista.get().correr(p(9.5, -60, 9.5))).en(3.4F, () -> ataque("eco"))
                .en(4.2F, () -> Protagonista.get().correr(p(-3.5, -60, 12.5))).en(7.4F, () -> Protagonista.get().correr(p(6.5, -60, 7.5))));
        t.add("fin", 500, () -> t.log("tomas listas"));
    }

    static ServerPlayer yo() {
        return Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayers().get(0);
    }

    private static int cuantos(net.minecraft.world.item.Item i) {
        return yo().getInventory().countItem(i);
    }

    /** Los resplandores de las luces se suman: si algo deja mal la mezcla, salen como cuadros negros. Parte de la pantalla casi negra, en mil. */
    private static void sinCuadrosNegros(ClientTest.Script t, String donde) {
        t.add("sin cuadros negros " + donde, 300, () -> {
            int negros = 0, todos = 0;
            try (com.mojang.blaze3d.platform.NativeImage im = net.minecraft.client.Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
                // sin la barra, los avisos, las letras ni los corazones (su contorno sí es negro): con el error daba 15 de mil; sin él, 0.3
                for (int y = im.getHeight() * 14 / 100; y < im.getHeight() * 64 / 100; y += 2) {
                    for (int x = 0; x < im.getWidth() * 6 / 10; x += 2) {
                        int c = im.getPixelRGBA(x, y);
                        negros += (c & 255) + (c >> 8 & 255) + (c >> 16 & 255) < 9 ? 1 : 0;
                        todos++;
                    }
                }
            }
            t.check(negros * 1000F / todos < (donde.equals("dormido") ? 5 : LIMITE_NEGROS), "las luces brillan, sin cuadros negros (" + donde + ": " + negros * 1000F / todos + " de mil)");
        });
    }

    /** Lo que va a hacer Axelis: un solo comando, y a pelear. También con gráficos fabulosos y con los shaders Ultra del Core. */
    static void probar(ClientTest.Script t) {
        var mc = Minecraft.getInstance();
        t.add("limpio", 1500, () -> {
            t.cmd("gamerule doMobSpawning false");
            t.cmd("difficulty peaceful");
            t.cmd("clear @a");
            t.cmd("gamemode creative @a");
            t.cmd("item replace entity @p armor.chest with minecraft:elytra");
            t.cmd("item replace entity @p hotbar.0 with minecraft:spyglass");
        });
        t.add("probar", 7000, () -> t.cmd("execute as @p at @s run campanero probar"));
        t.add("todo listo", 300, () -> {
            var p = yo();
            t.check(jefe() != null && jefe().dormido(), "el jefe aparece dormido");
            t.check(Math.abs(p.distanceTo(jefe()) - 19) < 2, "a 19 bloques del jugador (" + p.distanceTo(jefe()) + ")");
            t.check(p.onGround() && p.getY() > 150, "de pie en la arena del cielo (y=" + p.getY() + ")");
            t.check(!p.isCreative() && mundo().getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL, "en supervivencia y no en pacífico");
            t.check(p.getArmorValue() == 20 && p.getMainHandItem().is(net.minecraft.world.item.Items.DIAMOND_SWORD), "con el kit de diamante puesto (armadura " + p.getArmorValue() + ")");
            t.check(cuantos(net.minecraft.world.item.Items.ELYTRA) == 1 && cuantos(net.minecraft.world.item.Items.SPYGLASS) == 1, "lo que traía sigue en el inventario");
        });
        sinCuadrosNegros(t, "dormido");
        t.shot2("listo");
        t.add("kit otra vez", 800, () -> t.cmd("execute as @p run kit"));
        t.add("sin duplicar", 300, () -> t.check(cuantos(net.minecraft.world.item.Items.DIAMOND_SWORD) == 1 && cuantos(net.minecraft.world.item.Items.GOLDEN_APPLE) == 8
                && cuantos(net.minecraft.world.item.Items.ELYTRA) == 1, "pedir el kit otra vez no lo duplica"));
        t.add("acercarse", 4500, () -> t.cmd("execute as @p at @s run tp @s ~ ~ ~-9"));
        t.add("despierta", 300, () -> t.check(!jefe().dormido(), "despierta al acercarse"));
        t.shot2("entrada");
        t.add("que termine de entrar", 9500, () -> {
        });
        t.shot2("barra");
        sinCuadrosNegros(t, "peleando");
        float[] v = {0};
        t.add("pegarle", 500, () -> mundo().getServer().execute(() -> {
            v[0] = jefe().getHealth();
            jefe().invulnerableTime = 0;
            yo().resetAttackStrengthTicker();
            jefe().hurt(mundo().damageSources().playerAttack(yo()), 9.5F);
        }));
        t.add("le duele", 300, () -> t.check(jefe().getHealth() < v[0], "se le puede pegar (" + v[0] + " → " + jefe().getHealth() + ")"));
        t.add("que dure", 300, () -> {
            t.cmd("effect give @a minecraft:resistance 900 4 true");
            t.cmd("effect give @a minecraft:regeneration 900 4 true");
        });
        for (String modo : new String[] {"elegante", "fabuloso", "ultra"}) {
            t.add("graficos " + modo, modo.equals("ultra") ? 20000 : 9000, () -> {
                try {
                    mc.options.graphicsMode().set(modo.equals("fabuloso") ? net.minecraft.client.GraphicsStatus.FABULOUS : net.minecraft.client.GraphicsStatus.FANCY);
                    mc.levelRenderer.allChanged();
                    if (modo.equals("ultra")) {
                        com.axeliscore.shaders.client.ShadersCore.calidad(com.axeliscore.shaders.client.ShadersCore.ULTRA);
                        com.axeliscore.shaders.client.ShadersCore.prender(true);
                    }
                } catch (RuntimeException ex) {
                    t.log("no se pudo poner " + modo + ": " + ex);
                }
            });
            t.add("mirar " + modo, 300, () -> t.cmd("execute as @p at @s run tp @s ~ ~ ~ facing entity @e[type=campanero:campanero,limit=1,sort=nearest] eyes"));
            t.add("onda " + modo, 1500, () -> mundo().getServer().execute(() -> {
                Campanero j = jefe();
                j.conIA = false;
                j.empezar(j.buscarAtaque("campanada"), yo());
            }));
            t.shot2(modo + "_onda");
            t.add("doce " + modo, 5200, () -> mundo().getServer().execute(() -> {
                Campanero j = jefe();
                j.empezar(j.buscarAtaque("ultima"), yo());
            }));
            t.shot2(modo + "_doce");
            t.add("romper " + modo, 2500, () -> mundo().getServer().execute(() -> jefe().romperCristales()));
        }
        t.add("apagar shaders", 1500, () -> com.axeliscore.shaders.client.ShadersCore.prender(false));
        t.add("otra vez", 6000, () -> t.cmd("execute as @p at @s run campanero probar"));
        t.add("empezar de nuevo", 300, () -> {
            t.check(cuantosHay == 1 && jefe().dormido() && jefe().getHealth() == jefe().getMaxHealth(), "otra vez el comando = un solo jefe, dormido y con la vida llena");
        });
        t.add("despertarlo", 12000, () -> mundo().getServer().execute(() -> jefe().despertarAhora()));
        t.add("matarlo", 2000, () -> mundo().getServer().execute(() -> {
            jefe().hurt(mundo().damageSources().fellOutOfWorld(), 99999);
        }));
        t.waitFor("muere", 60000, () -> cuantosHay == 0);
        t.add("fin", 2500, () -> t.log("listo"));
    }

    /** El jefe solo, con su propia IA: despierta al acercarse, elige sus ataques, el reloj avanza, cambia de fase y llega a las doce. */
    static void solo(ClientTest.Script t) {
        preparar(t);
        java.util.Set<String> vistos = new java.util.TreeSet<>();
        int[] max = {0};
        double[] lejos = {0};
        t.add("aparece dormido", 1500, () -> mundo().getServer().execute(() -> {
            mundo().getEntitiesOfClass(Campanero.class, new AABB(BlockPos.containing(CENTRO)).inflate(90)).forEach(net.minecraft.world.entity.Entity::discard);
            Campanero.invocar(mundo(), CENTRO, 0, true);
        }));
        t.add("lejos sigue dormido", 300, () -> t.check(jefe() != null && jefe().dormido(), "de lejos sigue dormido"));
        t.add("me acerco", 500, () -> {
            t.cmd("gamemode survival @a");
            t.cmd("effect give @a minecraft:resistance 900 4 true");
            t.cmd("effect give @a minecraft:regeneration 900 4 true");
            t.cmd("tp @a 0.5 -60 10.5 180 0");
        });
        t.waitFor("despierta al acercarse", 10000, () -> jefe() != null && !jefe().dormido());
        long[] fin = {0};
        for (int f = 1; f <= 3; f++) {
            int fase = f;
            t.add("turbulencia antes de la caída " + f, 0, () -> t.check(Mundo.masLadeo == 0, "antes de la caída la cámara no se mece"));
            t.add("pelea fase " + f, 0, () -> fin[0] = System.currentTimeMillis() + 50000);
            t.waitFor("pelea solo, fase " + f, 60000, () -> {
                Campanero j = jefe();
                if (j != null) {
                    lejos[0] = Math.max(lejos[0], j.position().distanceTo(CENTRO));
                }
                if (j != null && j.ataqueActual() != null) {
                    vistos.add(j.ataqueActual().id);
                    max[0] = Math.max(max[0], j.hora());
                }
                return System.currentTimeMillis() > fin[0];
            });
            t.shot2("solo_fase" + f);
            if (f == 1) {
                t.add("tratar de irse", 1500, () -> t.cmd("tp @a 0.5 -60 60.5 0 0"));
                t.add("no lo deja", 300, () -> t.check(yo().position().distanceTo(CENTRO) < 25.5, "la barrera no deja salir (quedó a " + Math.round(yo().position().distanceTo(CENTRO)) + " bloques)"));
                t.add("tratar de volar", 1500, () -> t.cmd("tp @a 0.5 -10 0.5"));
                t.add("no lo deja 2", 300, () -> t.check(yo().getY() < -35, "tampoco por arriba (y=" + Math.round(yo().getY()) + ")"));
                t.add("de vuelta a pelear", 300, () -> t.cmd("tp @a 0.5 -60 8.5 180 0"));
            }
            t.add("anotar " + f, 300, () -> t.log("fase=" + (jefe().fase() + 1) + " hora=" + jefe().hora() + " ataques=" + vistos + " lugar=" + jefe().position()));
            if (f < 3) {
                t.add("a la otra fase", 500, () -> sv(j -> j.setHealth(j.getMaxHealth() * (fase == 1 ? 0.6F : 0.3F))));
            }
        }
        t.add("el reloj", 300, () -> {
            t.check(max[0] >= 6, "el reloj avanza solo (llegó a las " + max[0] + ")");
            t.check(vistos.size() >= 6, "usa ataques distintos por su cuenta: " + vistos);
            t.check(jefe().fase() == 2, "pasó por sus tres fases");
            t.check(vistos.contains("tajo"), "también usa los tajos");
            t.check(Mundo.masLadeo > 0.4F && Mundo.masLadeo < 1.8F, "en la caída la cámara se mece, poquito (lo más: " + Mundo.masLadeo + " grados)");
            t.check(lejos[0] < 22.5, "no se sale de su reloj (lo más lejos: " + Math.round(lejos[0]) + " bloques)");
        });
        t.waitFor("llega a las doce por su cuenta", 150000, () -> jefe() != null && jefe().detenido());
        t.shot2("solo_doce");
        t.add("se van todos", 500, () -> t.cmd("gamemode spectator @a"));
        t.waitFor("sin nadie con quién pelear, vuelve a dormir", 60000, () -> jefe() != null && jefe().dormido());
        t.add("curado y en su lugar", 300, () -> t.check(jefe().getHealth() == jefe().getMaxHealth() && jefe().fase() == 0 && jefe().position().distanceTo(CENTRO) < 2,
                "se curó y regresó al centro"));
    }

    static void pelea(ClientTest.Script t) {
        preparar(t);
        t.add("sin escenarios", 100, () -> Mundo.apagado = true);               // la nube dibuja lento: el salto se mide en ticks
        nuevo(t, "onda", false, 0, 0, 1500);
        t.add("supervivencia", 800, () -> {
            t.cmd("gamemode survival @a");
            t.cmd("effect clear @a");
            t.cmd("tp @a 0.5 -60 9.5 180 0");
        });
        float[] antes = {0};
        t.add("campanada en el piso", 3200, () -> {
            antes[0] = yo().getHealth();
            ataque("campanada");
        });
        t.add("la onda pega", 300, () -> t.check(yo().getHealth() < antes[0], "la onda le pega a quien está en el piso (" + antes[0] + " → " + yo().getHealth() + ")"));
        t.add("la hora", 300, () -> t.check(jefe() != null && jefe().hora() == 1, "se encendió la primera hora"));
        t.add("curar y subir", 800, () -> {
            t.cmd("effect give @a minecraft:instant_health 1 10 true");
            t.cmd("setblock 0 -58 9 minecraft:stone");
            t.cmd("tp @a 0.5 -57 9.5 180 0");
        });
        t.add("campanada en alto", 3200, () -> {
            antes[0] = yo().getHealth();
            ataque("campanada");
        });
        t.add("la onda no pega arriba", 300, () -> t.check(yo().getHealth() >= antes[0], "la onda no le pega a quien está arriba de ella"));
        t.add("bajar", 1500, () -> {
            t.cmd("setblock 0 -58 9 minecraft:air");
            t.cmd("tp @a 0.5 -60 9.5 180 0");
        });
        // la prueba que importa: saltar a tiempo la libra (la onda llega a 9 bloques unos 13 ticks después del golpe)
        int[] salto = {-1};
        t.add("campanada saltando", 0, () -> {
            antes[0] = yo().getHealth();
            salto[0] = Minecraft.getInstance().player.tickCount + 22 + 9;
            ataque("campanada");
        });
        t.waitFor("salta", 8000, () -> Minecraft.getInstance().player.tickCount >= salto[0]);
        t.add("salto", 2500, () -> Minecraft.getInstance().player.jumpFromGround());
        t.add("el salto la libra", 300, () -> t.check(yo().getHealth() >= antes[0], "un salto a tiempo libra la onda (" + antes[0] + " → " + yo().getHealth() + ")"));
        t.add("con escenarios", 100, () -> Mundo.apagado = false);
        t.add("quitar bloque", 500, () -> t.cmd("setblock 0 -58 9 minecraft:air"));
        nuevo(t, "romper", false, 0, 12, 1500);
        t.add("las doce", 4500, () -> {
            t.cmd("effect give @a minecraft:instant_health 1 10 true");
            ataque("ultima");
        });
        t.shot2("ultima");
        t.add("detenido", 200, () -> t.check(jefe() != null && jefe().detenido(), "a las doce se detiene el tiempo"));
        float[] vida = {0};
        t.add("pegarle a él", 600, () -> sv(j -> {
            vida[0] = j.getHealth();
            j.hurt(j.level().damageSources().playerAttack(yo()), 160);
        }));
        t.add("protegido", 200, () -> t.check(jefe().detenido() && jefe().getHealth() == vida[0] && jefe().quedan() == 3, "con el tiempo detenido no le entra nada, y hay 3 campanas de cristal (" + jefe().quedan() + ")"));
        for (int c = 0; c < 3; c++) {
            int cual = c;
            t.waitFor("campana " + c + " encendida", 8000, () -> jefe() != null && jefe().cristalListo() != null);
            for (int g = 0; g < 3; g++) {
                t.add("golpe " + c + g, 600, () -> sv(j -> {
                    Suceso s = j.cristalListo();
                    if (s != null) {
                        s.hurt(j.level().damageSources().playerAttack(yo()), 1);              // un manotazo no cuenta
                        s.hurt(j.level().damageSources().playerAttack(yo()), 7);
                    }
                }));
                if (c == 1 && g == 1) {
                    t.shot2("cristal");
                }
            }
            t.add("rota " + c, 100, () -> t.check(jefe().quedan() == 2 - cual, "tres golpes rompen la campana " + (cual + 1) + " (quedan " + jefe().quedan() + ")"));
        }
        t.add("roto", 200, () -> t.check(jefe() != null && !jefe().detenido() && jefe().hora() == 0, "romper las campanas rompe las doce y el reloj vuelve a cero"));
        t.shot2("roto");
        t.add("lejos", 1000, () -> t.cmd("gamemode creative @a"));
        // un golpe enorme no se come la fase que sigue: se detiene justo donde empieza, y mientras entra no recibe nada
        nuevo(t, "fases", false, 0, 0, 2500);
        for (int k = 0; k < 4; k++) {
            t.add("golpe de fase " + k, 120, () -> sv(j -> {
                if (j.fase() == 0 && !j.entrando()) {
                    aLaQueSigue(j);
                } else {
                    j.invulnerableTime = 0;
                    j.hurt(j.level().damageSources().playerAttack(yo()), 2400);
                }
            }));
        }
        t.add("fase completa", 300, () -> t.check(jefe() != null && jefe().fase() == 1 && Math.abs(jefe().getHealth() - jefe().getMaxHealth() * 0.66F) < 0.5F && jefe().vidaDeFase() > 0.999F,
                "entra a la fase 2 con esa vida completa (" + jefe().getHealth() + ", fase " + (jefe().fase() + 1) + ")"));
        t.add("llega el futuro", 7000, () -> {
        });
        t.add("epoca", 200, () -> t.check(Mundo.epocaActual() == 2 && jefe().fase() == 1 && !jefe().entrando() && !Cinta.activa(), "con la fase 2 llega el futuro (época " + Mundo.epocaActual() + "), la cámara regresa y se queda en la fase 2 (está en la " + (jefe().fase() + 1) + ")"));
        t.shot2("futuro");
        // lo que marca en el piso es por donde sale, aunque te quites
        nuevo(t, "rumbo", false, 0, 0, 2500);
        float[] rumbo = new float[1];
        Vec3[] de = new Vec3[1];
        t.add("estocada apuntada", 450, () -> {
            t.cmd("tp @a 0.5 -60 13.5 180 0");
            ataque("estocada");
        });
        t.add("quitarse", 1900, () -> {
            rumbo[0] = jefe().getYRot();
            de[0] = jefe().position();
            t.cmd("tp @a 14.5 -60 0.5 90 0");
        });
        t.add("sale derecho", 300, () -> {
            Vec3 d = jefe().position().subtract(de[0]);
            float g = com.axeliscore.combat.Combate.giro(de[0], jefe().position());
            t.check(d.horizontalDistance() > 3 && Math.abs(net.minecraft.util.Mth.wrapDegrees(g - rumbo[0])) < 4, "la estocada sale por donde se marcó (marcó " + rumbo[0] + ", salió " + g + ", " + d.horizontalDistance() + " bloques)");
        });
        // cada ataque enorme: se ve y pega
        String[][] enormes = {{"pendulo", "2600", "1300", "900", "800"}, {"requiem", "1900", "1700", "600", "1900"}, {"horas", "2300", "900", "1000", "1200"}, {"engranes", "2300", "1100", "1200", "1300"}, {"molinete", "900", "350", "350", "500"}, {"sentencia", "1900", "700", "500", "1500", "1300", "1500"}};
        for (String[] a : enormes) {
            nuevo(t, a[0], false, 2, 7, 5500);
            t.add("modo " + a[0], 900, () -> {
                t.cmd("gamemode survival @a");
                t.cmd("effect clear @a");
                t.cmd("effect give @a minecraft:instant_health 1 10 true");
                t.cmd("tp @a 0.5 -60 " + (a[0].equals("molinete") ? "5.5" : a[0].equals("pendulo") ? "7.5" : "13.5") + " 180 -12");
            });
            t.add(a[0], Integer.parseInt(a[1]), () -> {
                antes[0] = yo().getHealth();
                ataque(a[0]);
            });
            t.shot2(a[0]);
            for (int k = 2; k < a.length; k++) {
                t.add("seguir " + a[0] + k, Integer.parseInt(a[k]), () -> {
                });
                t.shot2(a[0] + "_" + k);
            }
            t.add("pega " + a[0], 300, () -> t.check(yo().getHealth() < antes[0] || yo().deathTime > 0 || yo().tickCount < 200, a[0] + " le pega a quien se queda quieto (" + antes[0] + " → " + yo().getHealth() + ")"));
            t.add("curar " + a[0], 1500, () -> t.cmd("gamemode creative @a"));
        }
        for (String a : new String[] {"tajo", "estocada", "clavar", "eco", "robo", "lluvia"}) {
            nuevo(t, a, false, 2, 5, 4500);
            t.add("modo", 300, () -> {
                t.cmd("gamemode survival @a");
                t.cmd("effect give @a minecraft:resistance 60 4 true");
                t.cmd("tp @a 0.5 -60 10.5 180 -5");
            });
            t.add(a, 1700, () -> ataque(a));
            t.shot2(a);
            t.add("seguir " + a, 1800, () -> {
            });
            t.shot2(a + "_2");
        }
        t.add("matar", 2000, () -> sv(j -> j.hurt(j.level().damageSources().fellOutOfWorld(), 99999)));
        t.shot2("muerte_1");
        t.add("sigue muriendo", 5200, () -> {
        });
        t.shot2("muerte_2");
        t.add("sigue muriendo 2", 2500, () -> {
        });
        t.shot2("muerte_3");
        t.waitFor("desaparece al terminar de morir", 60000, () -> cuantosHay == 0);
    }
}
