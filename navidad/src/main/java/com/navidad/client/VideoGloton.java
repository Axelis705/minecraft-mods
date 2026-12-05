package com.navidad.client;

import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Actor;
import com.axeliscore.video.client.Camarografo;
import com.axeliscore.video.client.Gestos;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Grabadora.Toma;
import com.axeliscore.video.client.Pieles;
import com.axeliscore.video.client.Protagonista;
import com.navidad.Navidad;
import com.navidad.entidad.Krampus;
import com.navidad.entidad.RegaloCayendo;
import com.navidad.entidad.TrineoSanta;
import com.navidad.registry.ModRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Video 1 · Nochebuena "El Glotón": tomas en tercera persona con dos jugadores. P1 = Axelis (el jugador, con su skin), P2 = Odette (un
 * {@link Actor} con su skin). Sin interfaz, sin nombres, cámara lenta y suave, sin destellos blancos, los jugadores al centro (se recorta a
 * vertical). Cada toma tiene dos intentos: A y B (otro ángulo u otro ritmo).
 * <ul>
 *     <li>{@code navidad_gloton_antes} (llanura normal, sin nada navideño; flujo "Grabar tomas" con bioma plains, piso grass_block y
 *     naturaleza si): T-01 aburrido, T-02 pone el pino.</li>
 *     <li>{@code navidad_gloton} (la aldea de Santa en el mundo nevado): T-03 a T-12.</li>
 * </ul>
 */
final class VideoGloton {
    private VideoGloton() {
    }

    private static final String P1_PIEL = "Axelis705", P2_PIEL = "Odette";
    private static final Actor[] P2 = new Actor[1];
    /** Lo que se usa al llamar a las tomas (para poder pasar al jugador y al actor como "quién sigue la cámara"). */
    private static final Supplier<Entity> YO = Protagonista::entidadJugador, ELLA = () -> P2[0] == null ? null : P2[0].entidad();

    static Vec3 v(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    static void registrar() {
        ClientTest.scenario(Navidad.MODID + "_gloton_antes", VideoGloton::antes);
        ClientTest.scenario(Navidad.MODID + "_gloton", VideoGloton::aldea);
    }

    /** Las reglas de este video en cada toma: sin destellos, con el jugador a la vista (si sale) y una vista un poco cerrada. */
    private static Toma toma(String nombre, float seg, Grabadora.Camara cam, boolean conJugador) {
        Toma t = new Toma(nombre, seg, cam).sinDestellos().sinAvisos().fov(62F);
        return conJugador ? t.conJugador() : t;
    }

    /** Graba los dos intentos de una toma (A y B), cada uno con su preparación (el lugar como estaba). */
    private static void ab(ClientTest.Script t, String numero, java.util.function.IntConsumer preparar, long esperar, Function<Integer, Toma> toma) {
        for (int i = 0; i < 2; i++) {
            final int k = i;
            String n = numero + (k == 0 ? "A" : "B");
            if (!Grabadora.quiere(n)) {
                continue;
            }
            t.add("preparar " + n, esperar, () -> preparar.accept(k));
            Grabadora.grabar(t, toma.apply(k));
            t.add("soltar " + n, 400, () -> {
                Grabadora.soltar();
                Protagonista.get().cortar();
                if (P2[0] != null) {
                    P2[0].cortar().pararGesto();
                }
            });
        }
    }

    /** P2 (Odette) en un lugar, viendo hacia {@code mirando} (si no está, la crea). */
    private static Actor p2En(Vec3 donde, float mirando) {
        if (P2[0] == null || P2[0].entidad() == null) {
            P2[0] = Actor.crear("Odette", P2_PIEL, donde, mirando);
        }
        return P2[0].cortar().pararGesto().ponerEn(donde, mirando).mirarAdelante().sostener(ItemStack.EMPTY).agacharse(false);
    }

    /** P1 (el jugador) en un lugar (también para el servidor), viendo hacia {@code mirando}. */
    private static Protagonista p1En(ClientTest.Script t, Vec3 donde, float mirando) {
        t.cmd(String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f 0", donde.x, donde.y, donde.z, mirando));
        return Protagonista.get().cortar().pararGesto().ponerEn(donde, mirando).mirarAdelante().agacharse(false);
    }

    private static void sinActores() {
        Actor.quitarTodos();
        P2[0] = null;
    }

    // ------------------------------------------------------------------ T-01 y T-02: la llanura normal (antes de la Navidad)

    static void antes(ClientTest.Script t) {
        prepararLlanura(t);
        tomasLlanura(t);
    }

    /** La llanura normal (sin nada navideño): busca un lugar con pasto, pone robles y animales y quita el pasto alto de cerca. */
    static void prepararLlanura(ClientTest.Script t) {
        t.add("preparar", 2500, () -> {
            com.navidad.Fiestas.automatico = false;
            t.cmd("gamemode creative @a");
            t.cmd("clear @a");
            t.cmd("navidad temporada no");
            t.cmd("navidad krampus visitas no");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule doWeatherCycle false");
            t.cmd("gamerule sendCommandFeedback false");
            t.cmd("weather clear");
            t.cmd("time set 124000");
            t.cmd("kill @e[type=!player]");
            t.cmd("tp @a 400.5 -60 400.5 180 0");
        });
        t.add("hud", 6000, () -> t.hud(false));
        t.add("buscar lugar", 1500, () -> Prueba.sv(sp -> {
            var l = sp.serverLevel();
            BlockPos mejor = null;
            for (int r = 0; r <= 64 && mejor == null; r += 8) {
                for (int dx = -r; dx <= r && mejor == null; dx += 8) {
                    for (int dz = -r; dz <= r && mejor == null; dz += 8) {
                        BlockPos p = new BlockPos(400 + dx, -60, 400 + dz);
                        if (l.getBlockState(p.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) && !VideoNavidad.arbolCerca(l, p, 7)) {
                            mejor = p;
                        }
                    }
                }
            }
            VideoNavidad.LUGAR = mejor != null ? mejor : new BlockPos(400, -60, 400);
            Navidad.LOGGER.info("NAVIDAD_GRABAR lugar del glotón (antes) {}", VideoNavidad.LUGAR);
        }));
        t.add("robles, animales y sin pasto alto cerca", 2000, () -> {
            BlockPos p = VideoNavidad.LUGAR;
            int[][] robles = {{11, -14}, {-9, -19}, {19, -4}, {14, -30}, {-17, -8}, {28, -20}, {-4, -34}, {-22, -26}};
            for (int[] r : robles) {
                t.cmd("place feature minecraft:oak " + (p.getX() + r[0]) + " -60 " + (p.getZ() + r[1]));
            }
            t.cmd("summon minecraft:sheep " + (p.getX() + 8.5) + " -60 " + (p.getZ() - 9.5));
            t.cmd("summon minecraft:cow " + (p.getX() - 9.5) + " -60 " + (p.getZ() - 11.5));
            t.cmd("summon minecraft:cow " + (p.getX() + 13.5) + " -60 " + (p.getZ() + 3.5));
            t.cmd("fill " + (p.getX() - 6) + " -60 " + (p.getZ() - 6) + " " + (p.getX() + 6) + " -59 " + (p.getZ() + 6)
                    + " minecraft:air replace minecraft:tall_grass");
            t.cmd("fill " + (p.getX() - 6) + " -60 " + (p.getZ() - 6) + " " + (p.getX() + 6) + " -60 " + (p.getZ() + 6)
                    + " minecraft:air replace minecraft:grass");
        });
    }

    private static void tomasLlanura(ClientTest.Script t) {
        // T-01 · aburrido en la llanura: cámara detrás y arriba; mira a un lado y al otro
        ab(t, "T-01", q -> p1En(t, centro(0, 1.5), 180F), 1500, k -> toma("T-01" + (k == 0 ? "A" : "B"), 7F,
                k == 0 ? Camarografo.detras(YO).distancia(5.2F).altura(4.4F).mira(1.0F).adelante(0.6F).suave(0.9F).rumboFijo()
                        .hasta(4.6F, 4.0F).durante(7F)
                        : Camarografo.detras(YO).angulo(28).distancia(6F).altura(5.2F).mira(1.0F).suave(0.9F).rumboFijo()
                        .girarHasta(14).durante(7F), true)
                .en(0.5F, () -> Protagonista.get().gesto(Gestos.MIRAR_LADOS))
                .en(4.7F, () -> {
                    if (k == 0) {
                        Protagonista.get().gesto(Gestos.ENCOGERSE);
                    } else {
                        Protagonista.get().caminar(centro(0, -0.2)).gesto(Gestos.TRISTE);
                    }
                }));

        // T-02 · de lado: pone el pino de Navidad y se queda viéndolo
        ab(t, "T-02", q -> {
            t.cmd("item replace entity @p weapon.mainhand with navidad:pino_navidad");
            t.cmd(setAire(VideoNavidad.LUGAR.offset(0, 0, -2)));
            p1En(t, centro(0, 1.5), 180F);
        }, 1500, k -> toma("T-02" + (k == 0 ? "A" : "B"), 7F,
                k == 0 ? Camarografo.lado(YO).distancia(5.4F).altura(1.7F).mira(1.25F).adelante(0.9F).suave(0.8F).rumboFijo()
                        : Camarografo.lado(YO).angulo(-70).distancia(5.8F).altura(2.4F).mira(1.1F).adelante(0.9F).suave(0.8F).rumboFijo(), true)
                .en(0.4F, () -> Protagonista.get().mirar(centro(0, -1.5).add(0, -0.3, 0)))
                .en(1.6F, () -> {
                    BlockPos b = VideoNavidad.LUGAR.offset(0, 0, -2);
                    Protagonista.get().usarEn(b.below(), Direction.UP);
                })
                .en(2.6F, () -> Protagonista.get().mirar(centro(0, -1.5).add(0, 1.6, 0)))
                .en(4.4F, () -> Protagonista.get().gesto(k == 0 ? Gestos.ASENTIR : Gestos.PENSAR)));
        t.add("fin", 500, () -> Protagonista.soltar());
    }

    static Vec3 centro(double dx, double dz) {
        return Vec3.atBottomCenterOf(VideoNavidad.LUGAR).add(dx, 0, dz);
    }

    static String setAire(BlockPos p) {
        return "setblock " + p.getX() + " " + p.getY() + " " + p.getZ() + " minecraft:air";
    }

    // ------------------------------------------------------------------ T-03 a T-12: la aldea

    /** Lugares de la aldea ({@code /navidad aldea} en 0,-60,0): la casa de Santa va de x -6..6, z -27..-17, puerta en (0, -17). */
    static final BlockPos REGALOS_P1_1 = new BlockPos(-1, -60, -23), REGALOS_P1_2 = new BlockPos(-1, -60, -24),
            REGALOS_P1_3 = new BlockPos(-1, -60, -25);
    /** Adentro de la casa de Santa (para que la cámara no voltee a la pared cuando alguien sale). */
    static final Vec3 CUARTO_MIN = new Vec3(-4.5, -61, -25.5), CUARTO_MAX = new Vec3(4.5, -50, -18.2);

    static void aldea(ClientTest.Script t) {
        VideoNavidad.set(t);
        t.add("hud", 200, () -> t.hud(false));
        t.add("puerta abierta y nada en la mano", 600, () -> {
            t.cmd("fill 0 -60 -17 0 -59 -17 minecraft:air");
            t.cmd("item replace entity @p weapon.mainhand with minecraft:air");
        });
        t.add("nochebuena", 2500, () -> t.cmd("navidad nochebuena"));
        t.add("de noche", 5000, () -> t.cmd("time set 17500"));

        // T-03 · la aldea de noche con la aurora: empieza pegada a P1 junto al pino gigante y sube hasta enseñar toda la aldea
        ab(t, "T-03", q -> {
            limpiarCielo(t);
            sinActores();
            p1En(t, v(0.5, -60, 13.5), 180F);
        }, 1800, k -> toma("T-03" + (k == 0 ? "A" : "B"), 8F,
                Camarografo.grua(YO).angulo(k == 0 ? 180 : 140).distancia(2.6F).altura(1.9F).mira(1.4F)
                        .hasta(k == 0 ? 24F : 20F, k == 0 ? 20F : 25F).mirarHasta(k == 0 ? 2.5F : 4F).durante(8F).suave(0.5F), true)
                .en(0.2F, () -> Protagonista.get().volteo(120).mirar(v(0.5, -42, 0.5)))
                .en(3.0F, () -> {
                    if (k == 1) {
                        Protagonista.get().gesto(Gestos.SENALAR_ARRIBA);
                    }
                }));

        // T-04 · cámara baja detrás de P1 y P2, que ven al cielo: pasa Santa con el trineo y caen regalos en paracaídas
        ab(t, "T-04", q -> {
            limpiarCielo(t);
            p1En(t, v(0.5, -60, 40.5), 180F);
            p2En(v(-1.0, -60, 40.7), 180F);
        }, 1800, k -> toma("T-04" + (k == 0 ? "A" : "B"), 8F,
                Camarografo.dosDetras(YO, ELLA).distancia(3.6F).altura(k == 0 ? 0.8F : 1.3F).mira(k == 0 ? 4.6F : 4.0F).adelante(6F)
                        .suave(0.8F).rumboFijo(), true)
                .en(0.1F, () -> trineoPor(v(0.5, -60, 8.5), k == 0 ? 0.0 : Math.PI, 58, 22))
                .en(0.3F, () -> {
                    Vec3 viene = v(k == 0 ? -14 : 15, -40, 10);
                    Protagonista.get().volteo(90).mirar(viene);
                    P2[0].volteo(90).mirar(viene);
                })
                .en(2.2F, () -> {
                    Supplier<Entity> tr = () -> cerca(TrineoSanta.class, v(0.5, -45, 20));
                    Protagonista.get().mirar(tr);
                    P2[0].mirar(tr);
                })
                .en(4.2F, () -> P2[0].gesto(Gestos.SENALAR_ARRIBA))
                .en(5.6F, () -> Protagonista.get().gesto(Gestos.FESTEJAR)));

        // T-05 · de lado: corren y saltan por el MISMO regalo; P1 lo atrapa y P2 se queda con las manos vacías
        ab(t, "T-05", q -> {
            limpiarCielo(t);
            t.cmd("item replace entity @p weapon.mainhand with minecraft:air");
            p1En(t, v(-6.5, -60, 40.5), -90F);
            p2En(v(-6.5, -60, 39.2), -90F);
        }, 1800, k -> toma("T-05" + (k == 0 ? "A" : "B"), 7.5F,
                k == 0 ? Camarografo.lado(YO).distancia(5.5F).altura(1.8F).mira(1.5F).suave(0.7F).rumboFijo()
                        : Camarografo.tripode(v(0.5, -58.2, 46.0), YO, ELLA).mira(1.7F).suave(0.7F), true)
                .en(0.05F, () -> regaloEn(v(1.0, -46.0, 40.0)))
                .en(0.2F, () -> {
                    Supplier<Entity> r = () -> cerca(RegaloCayendo.class, v(1, -55, 40));
                    Protagonista.get().volteo(160).mirar(r);
                    P2[0].volteo(160).mirar(r);
                })
                .en(2.3F, () -> P2[0].correr(v(0.4, -60, 39.6)))
                .en(2.45F, () -> Protagonista.get().correr(v(0.6, -60, 40.4)))
                .en(3.55F, () -> P2[0].saltar().gesto(Gestos.ATRAPAR))
                .en(3.75F, () -> Protagonista.get().saltar().gesto(Gestos.ATRAPAR))
                .en(3.95F, () -> Protagonista.get().atacar(() -> cerca(RegaloCayendo.class, Minecraft.getInstance().player.position())))
                .en(4.9F, () -> {
                    P2[0].mirar(YO).gesto(Gestos.ENCOGERSE);
                    Protagonista.get().gesto(Gestos.CARGAR);
                })
                .en(6.0F, () -> {
                    if (k == 1) {
                        P2[0].gesto(Gestos.TRISTE);
                    }
                }));

        // T-06 · dentro de la casa: P1 pone las galletas y la leche junto a la chimenea y se va
        ab(t, "T-06", q -> {
            t.cmd("time set 16500");
            limpiarCielo(t);
            sinActores();
            t.cmd(setAire(VideoNavidad.GALLETAS));
            t.cmd("item replace entity @p weapon.mainhand with navidad:galletas_leche");
            p1En(t, v(0.5, -60, -14.5), 180F);
        }, 2500, k -> toma("T-06" + (k == 0 ? "A" : "B"), 8F, camaraCasa(k, YO), true)
                .en(0.3F, () -> Protagonista.get().caminar(v(0.5, -60, -19.2)).caminar(v(3.5, -60, -21.3))
                        .mirar(v(4.5, -59.1, -22.7)).esperar(0.35F).usarEn(VideoNavidad.GALLETAS.below(), Direction.UP).esperar(1.1F)
                        .mirarAdelante().caminar(v(0.6, -60, -19.4)).caminar(v(0.5, -60, -14.0))));

        // T-07 · misma cámara: entra P2, mira a los lados y se come las galletas (queda el plato con migajas)
        ab(t, "T-07", q -> {
            sinActores();
            ponerGalletas(t);
            p1En(t, v(0.5, -60, -9.5), 180F);
            p2En(v(0.5, -60, -14.5), 180F);
        }, 2500, k -> toma("T-07" + (k == 0 ? "A" : "B"), 8F, camaraCasa(k, ELLA), false)
                .en(0.2F, () -> P2[0].ir(v(0.5, -60, -18.6), 3F).ir(v(2.0, -60, -20.6), 3F).agacharse(true)
                        .mirar(v(-4, -59, -21.5)).esperar(0.6F).mirar(v(5, -59, -18.5)).esperar(0.6F).agacharse(false)
                        .mirar(v(4.5, -59.1, -22.7)).ir(v(3.4, -60, -21.6), 3F)
                        .comer(new ItemStack(Items.COOKIE), 2.0F)
                        .hacer(VideoGloton::migajas)
                        .esperar(0.3F).mirarCamara()
                        .gesto(k == 0 ? Gestos.ENCOGERSE : Gestos.SALUDAR)));

        // T-08 · aérea afuera de la casa, de noche: Santa llega a medianoche
        ab(t, "T-08", q -> {
            t.cmd("time set 18000");
            limpiarCielo(t);
            sinActores();
            p1En(t, v(0.5, -60, -21.5), 180F);
        }, 2500, k -> toma("T-08" + (k == 0 ? "A" : "B"), 8F,
                k == 0 ? Grabadora.mover(v(14.5, -43.0, -3.5), v(12.0, -44.0, -7.0), v(0.5, -51.5, -22.0), v(0.5, -50.5, -22.0), 8F)
                        : Grabadora.mover(v(-13.5, -42.5, -4.5), v(-11.0, -43.5, -8.0), v(0.5, -51.5, -22.0), v(0.5, -50.5, -22.0), 8F), false)
                .en(0.15F, () -> trineoPor(v(0.5, -60, -22), k == 0 ? 0.0 : Math.PI, 46, 14)));

        // T-09 · en la mañana, de frente: P1 y P2 llegan al pino; los regalos están solo del lado de P1
        ab(t, "T-09", q -> {
            t.cmd("time set 25000");
            limpiarCielo(t);
            sinActores();
            t.cmd("item replace entity @p weapon.mainhand with minecraft:air");
            regalosP1(t);
            // entran uno detrás del otro (la puerta es de un bloque)
            p1En(t, v(0.5, -60, -15.0), 180F);
            p2En(v(0.5, -60, -13.4), 180F);
        }, 3500, k -> toma("T-09" + (k == 0 ? "A" : "B"), 8F,
                (k == 0 ? Camarografo.tripode(v(-2.5, -58.2, -18.6), YO, ELLA).mira(1.0F)
                        : Camarografo.tripode(v(2.4, -58.6, -19.2), YO, ELLA).mira(1.0F)).suave(0.9F).limites(CUARTO_MIN, CUARTO_MAX), true)
                .en(0.2F, () -> {
                    Protagonista.get().caminar(v(0.5, -60, -19.3)).caminar(v(-0.4, -60, -21.9)).mirar(v(-0.5, -59.6, -23.5))
                            .esperar(0.6F).mirarCamara().gesto(Gestos.FESTEJAR);
                    P2[0].caminar(v(0.5, -60, -19.0)).caminar(v(-1.0, -60, -20.8)).caminar(v(-4.4, -60, -22.0))
                            .mirar(v(-4.3, -60, -23.4)).esperar(0.6F).mirar(v(-0.5, -59.6, -23.5)).esperar(0.5F).gesto(Gestos.TRISTE);
                }));

        // T-10 · de cerca: P1 abre su regalo (luz y confeti) mientras P2 mira
        ab(t, "T-10", q -> {
            limpiarCielo(t);
            sinActores();
            regalosP1(t);
            p1En(t, v(-0.4, -60, -21.9), 180F);
            p2En(v(-2.2, -60, -20.4), 180F);
        }, 2500, k -> toma("T-10" + (k == 0 ? "A" : "B"), 7F,
                k == 0 ? Camarografo.tripode(v(1.4, -58.3, -24.9), YO, ELLA).mira(0.9F).suave(0.9F).limites(CUARTO_MIN, CUARTO_MAX)
                        : Camarografo.hombro(YO).lado(-0.75F).distancia(2.2F).altura(1.9F).mira(0.5F).adelante(1.0F).suave(0.6F).rumboFijo(), true)
                .en(0.2F, () -> {
                    Protagonista.get().mirar(Vec3.atCenterOf(REGALOS_P1_1)).agacharse(true);
                    P2[0].mirar(Vec3.atCenterOf(REGALOS_P1_1));
                })
                .en(1.2F, () -> Protagonista.get().usarEn(REGALOS_P1_1, Direction.UP))
                .en(3.4F, () -> {
                    Protagonista.get().agacharse(false).gesto(Gestos.FESTEJAR);
                    P2[0].gesto(Gestos.APLAUDIR);
                })
                .en(5.2F, () -> P2[0].mirar(YO).gesto(Gestos.ENCOGERSE)));

        // T-11 · de noche, detrás de P2 que camina sola por la aldea: a su espalda aparece el Krampus (no lo ve); se corta antes del ataque
        ab(t, "T-11", q -> {
            t.cmd("time set 42000");
            t.cmd("kill @e[type=navidad:krampus]");
            limpiarCielo(t);
            sinActores();
            t.cmd("gamemode survival @a");
            t.cmd("effect give @a minecraft:resistance 60 4 true");
            Pieles.ponerJugador(P2_PIEL);
            p1En(t, v(0.5, -60, 14.5), 180F);
        }, 2500, k -> toma("T-11" + (k == 0 ? "A" : "B"), 7F,
                Camarografo.detras(YO).angulo(k == 0 ? 8 : -12).distancia(k == 0 ? 9F : 8F).altura(k == 0 ? 6F : 4.5F).mira(1.0F)
                        .suave(0.8F).rumboFijo(), true)
                .en(0.2F, () -> Protagonista.get().ir(v(0.5, -60, 8.6), 1.0F))
                .en(3.4F, () -> Prueba.sv(sp -> {
                    Vec3 atras = sp.position().add(0, 0, 4.6);
                    Krampus.llamar(sp.serverLevel(), atras, sp);
                    Navidad.LOGGER.info("NAVIDAD_GRABAR krampus atrás de P2 en {}", atras);
                })));

        // T-12 (opcional) · primer plano del Krampus viendo a la cámara
        ab(t, "T-12", q -> {
            t.cmd("kill @e[type=navidad:krampus]");
            t.cmd("gamemode creative @a");
            p1En(t, v(0.5, -60, 18.5), 180F);
            Prueba.sv(sp -> {
                // quieto (sin IA), viendo al sur, hacia donde va la cámara: así ve a la cámara todo el tiempo
                Krampus kr = ModRegistry.KRAMPUS.get().create(sp.serverLevel());
                if (kr != null) {
                    kr.moveTo(0.5, -60, 11.5, 0F, 0F);
                    kr.setYHeadRot(0F);
                    kr.yBodyRot = 0F;
                    kr.setNoAi(true);
                    sp.serverLevel().addFreshEntity(kr);
                }
            });
        }, 3000, k -> toma("T-12" + (k == 0 ? "A" : "B"), 3F, primerPlano(k), false));

        t.add("fin", 800, () -> {
            Pieles.ponerJugador(P1_PIEL);
            sinActores();
            Protagonista.soltar();
            t.cmd("gamemode creative @a");
        });
    }

    /** T-12: primer plano del Krampus (la cámara donde está el jugador, que es a quien ve; la dirección se fija al empezar). */
    private static Grabadora.Camara primerPlano(int k) {
        Vec3[] hacia = new Vec3[1];
        return s -> {
            Krampus kr = cerca(Krampus.class, Minecraft.getInstance().player.position());
            if (kr == null) {
                return null;
            }
            float pt = Minecraft.getInstance().getFrameTime();
            Vec3 c = kr.getPosition(pt);
            Vec3 ojo = c.add(0, kr.getBbHeight() * 0.86, 0);
            // enfrente de su cara (hacia donde ve al empezar), acercándose muy despacio; B: un poco desde abajo y de lado
            if (hacia[0] == null || s <= 0.01F) {
                hacia[0] = Vec3.directionFromRotation(0, kr.yBodyRot);
            }
            Vec3 h = k == 0 ? hacia[0] : hacia[0].yRot((float) Math.toRadians(14 - s * 6));
            double d = (k == 0 ? 3.1 : 2.7) - s * 0.15;
            return new Grabadora.Vista(ojo.add(h.scale(d)).add(0, k == 0 ? -0.15 : -1.0, 0), ojo.add(0, -0.2, 0));
        };
    }

    /** La cámara dentro de la casa para T-06 y T-07 (A: esquina de la ventana, B: atrás de la barra), siguiendo a quien entra. */
    private static Grabadora.Camara camaraCasa(int k, Supplier<Entity> quien) {
        return (k == 0 ? Camarografo.tripode(v(-4.4, -57.4, -19.3), quien).mira(1.05F)
                : Camarografo.tripode(v(5.2, -57.2, -25.3), quien).mira(1.0F)).suave(0.9F).limites(CUARTO_MIN, CUARTO_MAX);
    }

    /** Sin trineos, regalos cayendo ni cosas sueltas. */
    static void limpiarCielo(ClientTest.Script t) {
        t.cmd("kill @e[type=navidad:trineo_santa]");
        t.cmd("kill @e[type=navidad:regalo_cayendo]");
        t.cmd("kill @e[type=minecraft:item]");
        SantaAviso.limpiar();
    }

    /** El trineo de Santa pasando por encima de un punto (sin avisos): sale a {@code dist} bloques en la dirección {@code ang}. */
    static void trineoPor(Vec3 centro, double ang, double dist, double alto) {
        Prueba.sv(sp -> {
            ServerLevel l = sp.serverLevel();
            Vec3 dir = new Vec3(Math.cos(ang), 0, Math.sin(ang));
            Vec3 desde = centro.add(dir.scale(-dist)).add(0, alto, 0);
            TrineoSanta tr = ModRegistry.TRINEO.get().create(l);
            if (tr == null) {
                return;
            }
            float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
            tr.moveTo(desde.x, desde.y, desde.z, yaw, 0);
            tr.setDeltaMovement(dir.scale(0.55));
            l.addFreshEntity(tr);
            Navidad.LOGGER.info("NAVIDAD_GRABAR trineo desde {}", desde);
        });
    }

    /** Un regalo con paracaídas que baja justo en ese lugar (para que lo atrapen). */
    private static void regaloEn(Vec3 p) {
        Prueba.sv(sp -> {
            RegaloCayendo r = RegaloCayendo.soltar(sp.serverLevel(), p.x, p.y, p.z, new ItemStack(Items.DIAMOND), null);
            if (r != null) {
                r.setDeltaMovement(0, -0.1, 0);
            }
        });
    }

    /** Las galletas con leche en la barra (como las puso P1). */
    static void ponerGalletas(ClientTest.Script t) {
        BlockPos g = VideoNavidad.GALLETAS;
        t.cmd("setblock " + g.getX() + " " + g.getY() + " " + g.getZ() + " navidad:galletas_leche[facing=south]");
    }

    /** P2 se las comió: el plato con migajas (como cuando las come Santa, sin la caja). */
    static void migajas() {
        Prueba.sv(sp -> {
            BlockPos g = VideoNavidad.GALLETAS;
            var l = sp.serverLevel();
            var plato = com.navidad.bloque.deco.Deco.block("plato_migajas");
            var st = l.getBlockState(g);
            if (plato != null) {
                var ps = plato.defaultBlockState();
                if (st.hasProperty(com.navidad.bloque.deco.DecoBlock.FACING) && ps.hasProperty(com.navidad.bloque.deco.DecoBlock.FACING)) {
                    ps = ps.setValue(com.navidad.bloque.deco.DecoBlock.FACING, st.getValue(com.navidad.bloque.deco.DecoBlock.FACING));
                }
                l.setBlock(g, ps, 3);
            }
        });
    }

    /** Los regalos de P1 junto a su pino (del lado derecho), llenos y a su nombre. */
    static void regalosP1(ClientTest.Script t) {
        Prueba.sv(sp -> {
            var l = sp.serverLevel();
            String yo = sp.getGameProfile().getName();
            for (BlockPos b : new BlockPos[]{REGALOS_P1_1, REGALOS_P1_2, REGALOS_P1_3}) {
                l.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            com.navidad.bloque.CajaRegalo.poner(l, REGALOS_P1_1, Direction.SOUTH, new ItemStack(Items.DIAMOND, 3), "Santa", yo, 0);
            com.navidad.bloque.CajaRegalo.poner(l, REGALOS_P1_2, Direction.EAST, new ItemStack(Items.EMERALD, 5), "Santa", yo, 2);
            com.navidad.bloque.CajaRegalo.poner(l, REGALOS_P1_3, Direction.SOUTH, new ItemStack(Items.GOLD_INGOT, 4), "Santa", yo, 3);
        });
    }

    static <T extends Entity> T cerca(Class<T> c, Vec3 de) {
        return VideoNavidad.cerca(c, de);
    }
}
