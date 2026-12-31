package com.cajitamusical;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * El lugar nevado para el regalo ({@code /cajita escenario}, para operadores): campo de nieve, árboles secos, un lago congelado y lomas al
 * fondo, con la cajita en su sitio. Esto sí construye de verdad: es para un mundo nuevo, hecho para el regalo.
 */
public final class Escenario {
    private Escenario() {
    }

    /** Un pedazo de árbol: dónde, hacia qué lados se une y qué tan grueso. */
    public record Leno(BlockPos p, int lados, int grosor) {
        public BlockState estado(boolean viva, boolean nieve) {
            return CajitaMusical.RAMA.get().de(lados, grosor, viva, nieve);
        }
    }

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("cajita").requires(s -> s.hasPermission(2))
                .then(Commands.literal("escenario").executes(c -> {
                    CommandSourceStack s = c.getSource();
                    BlockPos p = BlockPos.containing(s.getPosition());
                    Direction f = s.getEntity() == null ? Direction.WEST : s.getEntity().getDirection();
                    construir(s.getLevel(), p, f, 95);
                    s.sendSuccess(() -> Component.translatable("cajita_musical.escenario"), true);
                    return 1;
                }).then(Commands.argument("tamano", IntegerArgumentType.integer(50, 95)).executes(c -> {
                    CommandSourceStack s = c.getSource();
                    construir(s.getLevel(), BlockPos.containing(s.getPosition()), Direction.WEST, IntegerArgumentType.getInteger(c, "tamano"));
                    return 1;
                })))
                .then(Commands.literal("recargar").executes(c -> {
                    Regalo.cargar();
                    c.getSource().sendSuccess(() -> Component.translatable("cajita_musical.recargado"), false);
                    return 1;
                })));
    }

    /** Dónde empieza el lago, según qué tan a un lado. */
    public static double orilla(double w) {
        return 37.6 + 2.6 * Math.sin(w * 0.085 + 0.4) + 1.3 * Math.sin(w * 0.21 + 1) + Math.max(0, Math.abs(w) - 34) * 0.55;
    }

    private static double ruido(double x, double z) {
        return Math.sin(x * 0.071 + 1.3) * Math.cos(z * 0.083 - 0.7) * 0.6 + Math.sin(x * 0.17 - z * 0.13) * 0.28 + Math.cos(x * 0.31 + z * 0.27 + 2) * 0.12;
    }

    static boolean lago(double s, double w) {
        double fondo = 128 + 5 * Math.sin(w * 0.07);
        return s > orilla(w) && s < fondo - Math.abs(w) * 0.25;
    }

    /** Lo alto del suelo (0 = al nivel de la cajita). */
    static int alto(double s, double w) {
        double o = orilla(w), n = 0.5 + 0.5 * ruido(s, w);
        double lados = Tiempos.suave(18, 62, (float) Math.abs(w)) * (4 + 7 * n), atras = Tiempos.suave(16, 60, (float) -s) * (3 + 6 * n);
        double lejos = Tiempos.suave(124, 146, (float) s) * (2.5 + 2 * n + (3 + 7 * n) * Tiempos.suave(16, 46, (float) Math.abs(w))), playa = Tiempos.suave(0, 9, (float) (o - s));
        double h = Math.max(Math.max(lados * (s > o ? Tiempos.suave(0, 20, (float) (s - 128 + Math.abs(w) * 0.25)) : playa), atras), lejos);
        if (Math.abs(w) > 9 && s < o - 4 && ruido(s * 2.1 + 40, w * 2.1) > 0.42) {
            h += 1;
        }
        return (int) Math.floor(h);
    }

    static BlockPos en(BlockPos c, Direction f, int s, int w, int y) {
        Direction r = f.getClockWise();
        return c.offset(f.getStepX() * s + r.getStepX() * w, y, f.getStepZ() * s + r.getStepZ() * w);
    }

    /** Los árboles secos que quedan dentro de la ola: lugar (a lo largo, a un lado) y tamaño. El primero es el grande. */
    public static List<int[]> arboles() {
        List<int[]> l = new ArrayList<>();
        l.add(new int[]{15, -11, 9});
        int[][] fijos = {{5, 9, 6}, {22, 10, 7}, {28, -10, 7}, {33, 9, 6}, {3, -15, 6}, {-7, 13, 7}, {-9, -14, 6}, {34, -13, 6}};
        l.addAll(List.of(fijos));
        Random a = new Random(214);
        for (int k = 0; k < 900 && l.size() < 30; k++) {
            int s = a.nextInt(74) - 38, w = a.nextInt(76) - 38;
            if (s * s + w * w > 38 * 38 || Math.abs(w) < 9 || s > orilla(w) - 4 || l.stream().anyMatch(o -> Mth.square(o[0] - s) + Mth.square(o[1] - w) < 58)) {
                continue;
            }
            l.add(new int[]{s, w, 5 + a.nextInt(3)});
        }
        return l;
    }

    /** El esqueleto de un árbol: tronco un poco chueco y ramas que suben y se dividen. El orden va del pie hacia las puntas. */
    public static List<Leno> arbol(BlockPos pie, int alto, long semilla) {
        Map<BlockPos, int[]> m = new LinkedHashMap<>();       // {lados a los que se une, grosor}
        Random a = new Random(semilla);
        boolean grande = alto >= 8;
        double x = 0.5, z = 0.5, vx = (a.nextDouble() - 0.5) * 0.22, vz = (a.nextDouble() - 0.5) * 0.22;
        List<BlockPos> eje = new ArrayList<>();
        BlockPos p = pie;
        m.put(p, new int[]{1 << Direction.DOWN.get3DDataValue(), 2});
        for (int y = 0; y < alto; y++) {
            BlockPos q = pie.offset(Mth.floor(x), y, Mth.floor(z));
            p = unir(m, p, q, y < alto * (grande ? 0.55 : 0.36) ? 2 : y < alto * 0.8 ? 1 : 0);
            eje.add(p);
            x += vx;
            z += vz;
        }
        int n = 4 + alto / 2;
        double g = a.nextDouble() * 6.28;
        for (int i = 0; i < n; i++) {
            int y = (int) Math.round(alto * (0.38 + 0.58 * i / n));
            BlockPos o = eje.get(Math.min(eje.size() - 1, y));
            double an = g + i * 2.4 + (a.nextDouble() - 0.5) * 0.5, largo = (grande ? 5.8 : 3.9) * (1 - 0.42 * i / n), sube = 0.38 + a.nextDouble() * 0.40;
            rama(m, a, o, an, largo, sube, i < 3 ? 1 : 0, grande || a.nextFloat() < 0.6F);
        }
        List<Leno> l = new ArrayList<>();
        m.forEach((k, v) -> l.add(new Leno(k, v[0], v[1])));
        return l;
    }

    private static void rama(Map<BlockPos, int[]> m, Random a, BlockPos o, double an, double largo, double sube, int grueso, boolean divide) {
        BlockPos p = o;
        for (double d = 0.4; d <= largo; d += 0.4) {
            p = unir(m, p, o.offset((int) Math.round(Math.cos(an) * d), (int) Math.round(sube * d * (0.7 + 0.3 * d / largo)), (int) Math.round(Math.sin(an) * d)), d < largo * 0.45 ? grueso : 0);
            if (divide && d >= largo * 0.5) {
                divide = false;
                double lado = a.nextBoolean() ? 0.85 : -0.85;
                rama(m, a, p, an + lado, largo * 0.5, sube + 0.35, 0, false);
            }
        }
        // la puntita mira hacia arriba
        if (!m.containsKey(p.above())) {
            unir(m, p, p.above(), 0);
        }
    }

    /** Lleva la rama de un bloque a otro, un lado a la vez, para que siempre quede unida. */
    private static BlockPos unir(Map<BlockPos, int[]> m, BlockPos p, BlockPos q, int grosor) {
        while (!p.equals(q)) {
            int dx = q.getX() - p.getX(), dy = q.getY() - p.getY(), dz = q.getZ() - p.getZ();
            Direction d = Math.abs(dx) >= Math.abs(dz) && Math.abs(dx) >= Math.abs(dy) ? dx > 0 ? Direction.EAST : Direction.WEST : Math.abs(dz) >= Math.abs(dy) ? dz > 0 ? Direction.SOUTH : Direction.NORTH
                    : dy > 0 ? Direction.UP : Direction.DOWN;
            BlockPos r = p.relative(d);
            boolean ya = m.containsKey(r);
            if (!ya) {
                m.get(p)[0] |= 1 << d.get3DDataValue();
                m.put(r, new int[]{1 << d.getOpposite().get3DDataValue(), grosor});
            }
            p = r;
        }
        return p;
    }

    /** Lo arma todo alrededor de {@code c} (donde queda la cajita), con el lago hacia {@code f}. */
    public static void construir(ServerLevel l, BlockPos c, Direction f, int lado) {
        BlockState nieve = Blocks.SNOW_BLOCK.defaultBlockState(), aire = Blocks.AIR.defaultBlockState();
        Random a = new Random(7);
        for (int s = -Math.min(70, lado); s <= 150; s++) {
            for (int w = -lado; w <= lado; w++) {
                if (lago(s, w)) {
                    poner(l, en(c, f, s, w, 0), aire);
                    poner(l, en(c, f, s, w, -1), Blocks.ICE.defaultBlockState());
                    poner(l, en(c, f, s, w, -2), Blocks.CYAN_TERRACOTTA.defaultBlockState());
                    continue;
                }
                int h = alto(s, w);
                for (int y = -1; y < h; y++) {
                    poner(l, en(c, f, s, w, y), nieve);
                }
                boolean cerca = s * s + w * w < 5;
                boolean capa = !cerca && Math.abs(w) > 2 && ruido(s * 3.3 + 9, w * 3.1) > 0.38;
                poner(l, en(c, f, s, w, h), capa ? Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + a.nextInt(2)) : aire);
            }
        }
        int k = 0;
        for (int[] t : arboles()) {
            BlockPos pie = en(c, f, t[0], t[1], alto(t[0], t[1]));
            for (Leno x : arbol(pie, t[2], 40 + k)) {
                poner(l, x.p(), x.estado(false, a.nextFloat() < 0.8F));
            }
            k++;
        }
        // pinos nevados a lo lejos: dan fondo
        for (int i = 0; i < 260; i++) {
            int s = a.nextInt(Math.min(70, lado) + 145) - Math.min(70, lado), w = a.nextInt(lado * 2 - 8) - lado + 4;
            if (s * s + w * w < 47 * 47 || lago(s, w) || lago(s - 3, w) || lago(s + 3, w) || lago(s, w - 3) || lago(s, w + 3) || Math.abs(w) < (s < 60 ? 14 : 24)) {
                continue;
            }
            pino(l, en(c, f, s, w, alto(s, w)), 6 + a.nextInt(6), a);
        }
        l.setBlock(c, CajitaMusical.CAJITA.get().defaultBlockState().setValue(CajitaBlock.FRENTE, f), 3);
    }

    private static void pino(ServerLevel l, BlockPos p, int h, Random a) {
        BlockState hoja = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        for (int y = 0; y < h; y++) {
            poner(l, p.above(y), Blocks.SPRUCE_LOG.defaultBlockState());
        }
        for (int y = 2; y <= h; y++) {
            float r = y >= h - 1 ? 0.8F : (h - y) * 0.36F * ((h - y) % 2 == 0 ? 0.72F : 1.12F) + 0.5F;
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    if (x * x + z * z <= r * r && (x != 0 || z != 0 || y >= h)) {
                        poner(l, p.offset(x, y, z), hoja);
                    }
                }
            }
        }
        poner(l, p.above(h + 1), hoja);
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                for (int y = h + 1; y > 1; y--) {
                    if (l.getBlockState(p.offset(x, y, z)).is(Blocks.SPRUCE_LEAVES)) {
                        if (a.nextFloat() < 0.85F) {
                            poner(l, p.offset(x, y + 1, z), Blocks.SNOW.defaultBlockState());
                        }
                        break;
                    }
                }
            }
        }
    }

    private static void poner(ServerLevel l, BlockPos p, BlockState s) {
        if (l.getBlockState(p) != s) {
            l.setBlock(p, s, 2 | 16);
        }
    }
}
