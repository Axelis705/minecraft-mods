package com.navidad.client;

import com.axeliscore.test.ClientTest;
import com.axeliscore.video.client.Gestos;
import com.axeliscore.video.client.Grabadora;
import com.axeliscore.video.client.Protagonista;
import com.mundosdeaxelis.cartas.CartasNet;
import com.mundosdeaxelis.cartas.client.PackOpenScreen;
import com.pooltable.block.AirHockeyBE;
import com.pooltable.block.AirHockeyBlock;
import com.pooltable.block.PoolTableBE;
import com.pooltable.block.PoolTableBlock;
import com.pooltable.game.HockeyMatch;
import com.pooltable.game.HockeyPhysics;
import com.pooltable.game.PoolPhysics;
import com.pooltable.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;

import java.lang.reflect.Field;
import java.util.List;

/**
 * (Solo se compila en el flujo "Grabar tomas" con {@code extras=cartas,pooltable,animales_vivos}) Las tomas de "Mi sueño" que usan otros
 * mods de Axelis: el sobre de cartas con una legendaria (E-05b), un tiro de billar que entra (E-05d) y un gol de hockey de mesa que P1 y
 * P2 festejan (E-09). Las llama {@link VideoSueno} al final de la pradera si esta clase está.
 */
public final class VideoSuenoExtra {
    private VideoSuenoExtra() {
    }

    private static boolean escuchando;
    private static Field lastNs, holding, auto;
    private static java.lang.reflect.Method voltear;

    static Vec3 v(double x, double y, double z) {
        return new Vec3(x, y, z);
    }

    /** La pantalla del sobre mide su tiempo con el reloj de la computadora: al grabar se le da justo un cuadro por dibujo. */
    private static void relojDelSobre() {
        if (escuchando) {
            return;
        }
        escuchando = true;
        try {
            lastNs = PackOpenScreen.class.getDeclaredField("lastNs");
            holding = PackOpenScreen.class.getDeclaredField("holding");
            auto = PackOpenScreen.class.getDeclaredField("auto");
            lastNs.setAccessible(true);
            holding.setAccessible(true);
            auto.setAccessible(true);
            voltear = PackOpenScreen.class.getDeclaredMethod("startFlip", int.class);
            voltear.setAccessible(true);
        } catch (ReflectiveOperationException e) {
            com.navidad.Navidad.LOGGER.warn("NAVIDAD_GRABAR sin campos del sobre: {}", e.toString());
        }
        MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Render.Pre e) -> {
            if (e.getScreen() instanceof PackOpenScreen s && lastNs != null && Grabadora.grabando()) {
                try {
                    lastNs.setLong(s, System.nanoTime() - 1_000_000_000L / Grabadora.FPS);
                } catch (IllegalAccessException ignored) {
                }
            }
        });
    }

    private static void poner(Field f, boolean valor) {
        if (f != null && Minecraft.getInstance().screen instanceof PackOpenScreen s) {
            try {
                f.setBoolean(s, valor);
            } catch (IllegalAccessException ignored) {
            }
        }
    }

    /** Voltea la carta {@code i} (como el clic del jugador). */
    private static void voltear(int i) {
        if (voltear != null && Minecraft.getInstance().screen instanceof PackOpenScreen s) {
            try {
                voltear.invoke(s, i);
            } catch (ReflectiveOperationException ignored) {
            }
        }
    }

    private static void cerrarPantalla() {
        if (Minecraft.getInstance().screen != null) {
            Minecraft.getInstance().setScreen(null);
        }
    }

    // ------------------------------------------------------------------ el billar y el hockey (al norte de la pradera)

    static final BlockPos MESA = new BlockPos(-14, -60, -14), HOCKEY = new BlockPos(-14, -60, 0);

    static PoolTableBE mesa(ServerLevel l) {
        return l.getBlockEntity(MESA) instanceof PoolTableBE be ? be : null;
    }

    static AirHockeyBE hockey(ServerLevel l) {
        return l.getBlockEntity(HOCKEY) instanceof AirHockeyBE be ? be : null;
    }

    static void ponerMesas(ServerLevel l) {
        // el suelo parejo y despejado
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(-20, -60, -20), new BlockPos(-2, -55, 6))) {
            if (!l.getBlockState(q).isAir()) {
                l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(-20, -61, -20), new BlockPos(-2, -61, 6))) {
            l.setBlock(q, ((q.getX() + q.getZ()) & 1) == 0 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.BIRCH_PLANKS.defaultBlockState(), 2);
        }
        Direction f = Direction.EAST;
        BlockState mesa = ModBlocks.POOL_TABLE.get().defaultBlockState().setValue(PoolTableBlock.FACING, f);
        l.setBlock(MESA, mesa, 3);
        mesa.getBlock().setPlacedBy(l, MESA, mesa, null, ItemStack.EMPTY);
        BlockState hk = ModBlocks.AIR_HOCKEY.get().defaultBlockState().setValue(AirHockeyBlock.FACING, f);
        l.setBlock(HOCKEY, hk, 3);
        hk.getBlock().setPlacedBy(l, HOCKEY, hk, null, ItemStack.EMPTY);
        // faroles en postes alrededor (luz cálida)
        for (int[] p : new int[][]{{-17, -16}, {-6, -16}, {-17, -9}, {-6, -9}, {-17, 3}, {-9, 3}}) {
            l.setBlock(new BlockPos(p[0], -60, p[1]), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
            l.setBlock(new BlockPos(p[0], -59, p[1]), Blocks.LANTERN.defaultBlockState(), 3);
        }
    }

    /** La bola 3 frente a la tronera del costado (v = 0) y la blanca detrás; el resto del triángulo donde va. */
    static void armarTiro(PoolTableBE be) {
        PoolPhysics ph = be.ph;
        ph.rack(new java.util.Random(7));
        ph.x[0] = 2.5;
        ph.z[0] = 1.75;
        ph.x[3] = 2.5;
        ph.z[3] = 0.42;
        for (int i = 0; i < PoolPhysics.N; i++) {
            ph.vx[i] = 0;
            ph.vz[i] = 0;
        }
        be.playing = false;
        be.sync();
    }

    static void tirar(PoolTableBE be) {
        be.ph.shoot(-Math.PI / 2, 3.4);
        try {
            Field f = PoolTableBE.class.getDeclaredField("shotActive");
            f.setAccessible(true);
            f.setBoolean(be, true);
        } catch (ReflectiveOperationException ignored) {
        }
        Vec3 w = be.world(be.ph.x[0], be.ph.z[0]);
        be.getLevel().playSound(null, w.x, w.y, w.z, SoundEvents.BAMBOO_WOOD_HIT, SoundSource.BLOCKS, 0.8F, 0.9F);
    }

    static void tomas(ClientTest.Script t) {
        relojDelSobre();
        t.add("mesas", 2500, () -> Prueba.sv(sp -> ponerMesas(sp.serverLevel())));

        // ---------------------------------------------------------- E-05b · montaje: se abre un sobre y sale una legendaria brillando
        VideoSueno.ab(t, "E-05b", k -> {
            VideoSueno.limpiar(t);
            cerrarPantalla();
            VideoSueno.sinP2();
            VideoSueno.sinAmigos();
            t.cmd("time set 11600");
            t.cmd("weather clear");
            VideoSueno.mano(t, "minecraft:air");
            VideoSueno.p1En(t, v(-10.5, -60, 12.5), 90F);
        }, 2000, (k, n) -> {
            // en vertical caben pocas cartas: A = solo la legendaria (al centro); B = tres, y la legendaria (al centro) se voltea al final
            Grabadora.Toma tm = VideoSueno.toma(n, 6.0F, Grabadora.fija(v(-12.5, -58.6, 12.5), v(-9.0, -58.8, 12.5)), true)
                    .en(0.15F, () -> Minecraft.getInstance().setScreen(new PackOpenScreen(k == 0
                            ? new CartasNet.PackOpen("oro", List.of("fosu"), List.of(true), List.of(true))
                            : new CartasNet.PackOpen("oro", List.of("rafa", "fosu", "lobo_escarcha"), List.of(false, true, false),
                            List.of(true, true, true)))))
                    .en(0.6F, () -> poner(holding, true))
                    .en(5.95F, VideoSuenoExtra::cerrarPantalla);
            if (k == 0) {
                tm.en(2.9F, () -> voltear(0));
            } else {
                tm.en(2.8F, () -> voltear(0)).en(3.2F, () -> voltear(2)).en(3.9F, () -> voltear(1));
            }
            return tm;
        });

        // ---------------------------------------------------------- E-05d · montaje: un tiro de billar que entra (3 s)
        ab05d(t);

        // ---------------------------------------------------------- E-09 · jugando: P1 mete un gol de hockey de mesa y los dos festejan
        ab09(t);
    }

    private static void ab05d(ClientTest.Script t) {
        Vec3[] p1 = new Vec3[1];
        VideoSueno.ab(t, "E-05d", k -> {
            VideoSueno.limpiar(t);
            cerrarPantalla();
            VideoSueno.sinP2();
            VideoSueno.sinAmigos();
            t.cmd("time set 12000");
            VideoSueno.mano(t, "pooltable:pool_cue");
            // la mesa ve al este: u = +x, v = +z; P1 al sur de la blanca, viendo al norte
            // el centro de la mesa queda en (−11, −12): la blanca en (−11, −11.5), la bola 3 en z −12.83 y la tronera en z −13.28
            p1[0] = v(-11.0, -60, -9.35);
            VideoSueno.p1En(t, p1[0], 180F).mirar(v(-11.0, -59.2, -12.6));
            Prueba.sv(sp -> {
                PoolTableBE be = mesa(sp.serverLevel());
                if (be != null) {
                    armarTiro(be);
                }
            });
        }, 2500, (k, n) -> {
            // la tronera del costado en el mundo: u 2.5, v 0 → (x de la blanca, z del borde norte del fieltro)
            double bx = p1[0] == null ? -11 : p1[0].x;
            double fieltro = -60 + PoolTableBE.FELT_Y;
            double borde = -13.28;
            Grabadora.Camara cam = k == 0
                    ? Grabadora.mover(v(bx - 0.25, fieltro + 0.55, borde - 1.3), v(bx - 0.25, fieltro + 0.5, borde - 1.15), v(bx, fieltro, borde + 1.6),
                    v(bx, fieltro, borde + 1.4), 3.5F)
                    : Grabadora.mover(v(bx + 4.4, fieltro + 1.2, borde + 1.6), v(bx + 4.1, fieltro + 1.1, borde + 1.5), v(bx, fieltro, borde + 0.9),
                    v(bx, fieltro, borde + 0.8), 3.5F);
            return VideoSueno.toma(n, 3.5F, cam, true)
                    .en(0.7F, () -> Protagonista.get().golpear())
                    .en(0.75F, () -> Prueba.sv(sp -> {
                        PoolTableBE be = mesa(sp.serverLevel());
                        if (be != null) {
                            tirar(be);
                        }
                    }))
                    .en(2.4F, () -> Protagonista.get().gesto(Gestos.FESTEJAR));
        });
    }

    private static void ab09(ClientTest.Script t) {
        VideoSueno.ab(t, "E-09", k -> {
            VideoSueno.limpiar(t);
            cerrarPantalla();
            VideoSueno.sinAmigos();
            t.cmd("time set 12100");
            VideoSueno.mano(t, "minecraft:air");
            // P1 en su lado (al oeste; el servidor lo acomoda al empezar contra la computadora)
            Vec3 lado = v(HOCKEY.getX() - 0.6, -60, HOCKEY.getZ() + 1.0);
            VideoSueno.p1En(t, lado, -90F);
            VideoSueno.p2En(v(lado.x - 0.4, -60, lado.z + 1.7), -110F);
            Prueba.sv(sp -> {
                AirHockeyBE be = hockey(sp.serverLevel());
                if (be == null) {
                    return;
                }
                if (be.match.state != HockeyMatch.State.IDLE) {
                    be.menuAction(sp, AirHockeyBE.A_LEAVE, 0);
                }
                be.menuAction(sp, AirHockeyBE.A_CPU, 0);
                HockeyMatch m = be.match;
                m.state = HockeyMatch.State.PLAYING;
                // el mazo de la computadora, a un lado y lento (así entra el gol); el marcador con nombres de la historia
                m.ph.maxSpeed[1] = 0.05;
                m.ph.putMallet(1, 1.0, 0.5);
                be.pname[0] = "Axel";
                be.pname[1] = "CPU";
                be.sync();
                m.ph.placePuck(-0.55, 0.12);
                m.ph.pvx = 0;
                m.ph.pvz = 0;
                m.ph.tx[0] = -1.0;
                m.ph.tz[0] = 0.1;
                m.ph.tx[1] = 1.0;
                m.ph.tz[1] = 0.5;
            });
        }, 2500, (k, n) -> {
            Vec3 c = v(HOCKEY.getX() + 1.5, -60 + AirHockeyBE.SURFACE_Y, HOCKEY.getZ() + 1.0);
            Grabadora.Camara cam = k == 0
                    ? Grabadora.mover(v(c.x + 3.4, c.y + 1.3, c.z - 0.3), v(c.x + 3.1, c.y + 1.2, c.z - 0.2), v(c.x - 1.6, c.y + 0.5, c.z + 0.4),
                    v(c.x - 1.6, c.y + 0.6, c.z + 0.4), 7F)
                    : Grabadora.mover(v(c.x + 2.7, c.y + 2.2, c.z - 2.3), v(c.x + 2.5, c.y + 2.0, c.z - 2.1), v(c.x - 1.4, c.y + 0.6, c.z + 0.3),
                    v(c.x - 1.5, c.y + 0.7, c.z + 0.3), 7F);
            return VideoSueno.toma(n, 7F, cam, true)
                    .en(0.3F, () -> Protagonista.get().mirar(v(c.x, c.y, c.z)))
                    .en(0.3F, () -> VideoSueno.P2[0].mirar(v(c.x, c.y, c.z)))
                    .en(1.2F, () -> Prueba.sv(sp -> {
                        AirHockeyBE be = hockey(sp.serverLevel());
                        if (be != null) {
                            be.match.ph.tx[0] = -0.45;
                            be.match.ph.tz[0] = 0.12;
                        }
                    }))
                    .en(1.45F, () -> Prueba.sv(sp -> {
                        AirHockeyBE be = hockey(sp.serverLevel());
                        if (be != null) {
                            HockeyPhysics ph = be.match.ph;
                            ph.pvx = 6.2;
                            ph.pvz = -0.25;
                            sp.serverLevel().playSound(null, c.x, c.y, c.z, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 1F, 1.4F);
                        }
                    }))
                    .en(1.5F, () -> Protagonista.get().golpear())
                    .en(2.3F, () -> {
                        Protagonista.get().saltar(2).gesto(Gestos.FESTEJAR);
                        VideoSueno.P2[0].saltar(2).gesto(Gestos.APLAUDIR);
                    })
                    .en(4.0F, () -> {
                        Protagonista.get().mirar(VideoSueno.ELLA);
                        VideoSueno.P2[0].mirar(Protagonista::entidadJugador);
                    })
                    .en(4.6F, () -> VideoSueno.P2[0].gesto(Gestos.FESTEJAR));
        });
    }
}
