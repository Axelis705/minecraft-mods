package com.endupdate.dragon;

import com.endupdate.Ver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayDeque;
import java.util.List;

/**
 * Las torres del End con otro aspecto: en vez de un tubo de obsidiana con un cristal encima, son agujas de una catedral en ruinas. Una
 * base de piedra labrada y rota; cuatro costillas que suben por los lados, de piedra negra a hueso, y se cierran arriba como garras;
 * abrazaderas de bronce con luces, de las que cuelgan cadenas (la misma mano que hizo la campana); vetas de obsidiana que llora y una
 * lámpara entre las garras. El tubo de Minecraft queda adentro (la pelea lo usa), y los cristales se quitan. Alrededor de cada una hay
 * un andén: un anillo parejo por donde se corre con la cadena (en algunos mundos la torre cae junto a un hoyo o en una ladera, y ahí no se
 * podía dar la vuelta). Y en el centro, un patio con su dibujo ({@link Mosaico}). Se arma por partes, unas capas por tick, para que no se trabe.
 */
public final class Torres {
    private record Trabajo(Ver.Torre t, int piso, int[] y) {
    }

    private static final ArrayDeque<Trabajo> PENDIENTES = new ArrayDeque<>();
    private static ServerLevel de;
    /** El andén: por qué fila va (null: ya está), las alturas de las torres y si también rebaja lo que estorba. */
    private static int[] fila;
    private static List<Trabajo> todas = List.of();
    private static boolean rebaja;
    /** La altura del patio del centro y las torres como las pide {@link Mosaico}. */
    private static int patio;
    private static double[][] lugares = {};

    private Torres() {
    }

    /**
     * Las deja todas enteras y con su aspecto. La primera vez también rebaja las lomas del andén; después solo tapa hoyos, por si alguien
     * construyó ahí.
     */
    public static void vestir(ServerLevel l, boolean nuevas) {
        PENDIENTES.clear();
        de = l;
        rebaja = nuevas;
        fila = new int[] {-LEJOS};
        for (Ver.Torre t : Ver.torres(l)) {
            int piso = piso(l, t);
            PENDIENTES.add(new Trabajo(t, piso, new int[] {piso - 3}));
        }
        todas = List.copyOf(PENDIENTES);
        patio = patio(l);
        lugares = todas.stream().map(w -> new double[] {w.t.x(), w.t.z(), w.t.radio()}).toArray(double[][]::new);
    }

    /** Donde se pisa junto al altar: la columna del centro mide cuatro bloques. */
    private static int patio(ServerLevel l) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(0, 100, 0);
        while (m.getY() > 40 && !l.getBlockState(m).is(Blocks.BEDROCK)) {
            m.move(Direction.DOWN);
        }
        return m.getY() > 40 ? m.getY() - 4 : piso(l, new Ver.Torre(0, 0, 2, 0, null)) - 1;
    }

    public static boolean listas() {
        return PENDIENTES.isEmpty() && fila == null;
    }

    /** La altura de la isla junto a la torre. */
    private static int piso(ServerLevel l, Ver.Torre t) {
        int suma = 0, n = 0, r = t.radio() + 6;
        for (int i = 0; i < 8; i++) {
            int x = t.x() + (int) Math.round(Math.cos(i * Math.PI / 4) * r), z = t.z() + (int) Math.round(Math.sin(i * Math.PI / 4) * r);
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, 80, z);
            while (m.getY() > 40 && !tierra(l.getBlockState(m))) {
                m.move(Direction.DOWN);
            }
            if (m.getY() > 40) {
                suma += m.getY() + 1;
                n++;
            }
        }
        return n == 0 ? 62 : Math.round(suma / (float) n);
    }

    static void avanzar(ServerLevel l) {
        if (de != l) {
            return;
        }
        if (fila != null) {
            for (int i = 0; i < 3 && fila != null; i++) {
                for (int z = -LEJOS; z <= LEJOS; z++) {
                    anden(l, fila[0], z);
                }
                if (++fila[0] > LEJOS) {
                    fila = null;
                }
            }
            // a quien le tocó que el piso subiera, se le sube con él
            for (var p : l.players()) {
                if (Math.max(Math.abs(p.getX()), Math.abs(p.getZ())) < LEJOS + 1 && !p.isSpectator() && l.getBlockState(p.blockPosition()).is(Blocks.END_STONE)) {
                    BlockPos.MutableBlockPos m = p.blockPosition().mutable();
                    while (m.getY() < 110 && !l.getBlockState(m).isAir()) {
                        m.move(Direction.UP);
                    }
                    p.teleportTo(p.getX(), m.getY(), p.getZ());
                }
            }
            return;
        }
        Trabajo w = PENDIENTES.peek();
        if (w == null) {
            return;
        }
        Ver.Torre t = w.t;
        if (w.y[0] == w.piso - 3) {
            for (var c : l.getEntitiesOfClass(net.minecraft.world.entity.boss.enderdragon.EndCrystal.class, t.arriba())) {
                c.discard();
            }
        }
        for (int i = 0; i < 5; i++) {
            if (w.y[0] > t.alto() + 11) {
                PENDIENTES.poll();
                return;
            }
            capa(l, t, w.piso, w.y[0]++);
        }
    }

    /** Hasta dónde llega el trabajo del andén desde el centro. */
    private static final int LEJOS = 64;

    private static final java.util.Map<Character, BlockState> LOSAS = new java.util.HashMap<>();
    private static final java.util.Set<net.minecraft.world.level.block.Block> TIERRA = new java.util.HashSet<>();

    /** La piedra de cada letra del mosaico. */
    private static BlockState losa(char c) {
        if (LOSAS.isEmpty()) {
            LOSAS.put(Mosaico.LADRILLO, Blocks.END_STONE_BRICKS.defaultBlockState());
            LOSAS.put(Mosaico.NEGRA, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            LOSAS.put(Mosaico.ROTA, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            LOSAS.put(Mosaico.PURPURA, Blocks.PURPUR_BLOCK.defaultBlockState());
            LOSAS.put(Mosaico.PILAR, Blocks.SMOOTH_BASALT.defaultBlockState());
            LOSAS.put(Mosaico.BRONCE, Ver.bloque("waxed_exposed_cut_copper"));
            LOSAS.put(Mosaico.OXIDO, Ver.bloque("waxed_oxidized_cut_copper"));
            LOSAS.put(Mosaico.LLORA, Blocks.CRYING_OBSIDIAN.defaultBlockState());
            LOSAS.put(Mosaico.LUZ, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
            LOSAS.put(Mosaico.AMATISTA, Blocks.AMETHYST_BLOCK.defaultBlockState());
            LOSAS.put(Mosaico.HUESO, Blocks.CALCITE.defaultBlockState());
        }
        return LOSAS.get(c);
    }

    private static boolean tierra(BlockState b) {
        if (TIERRA.isEmpty()) {
            losa(Mosaico.NEGRA);
            LOSAS.values().forEach(x -> TIERRA.add(x.getBlock()));
            TIERRA.add(Blocks.END_STONE);
        }
        return TIERRA.contains(b.getBlock());
    }

    private static double suave(double k) {
        k = Math.max(0, Math.min(1, k));
        return k * k * (3 - 2 * k);
    }

    /** Una columna del piso: pareja en el patio del centro y junto a las torres, y entre ellos se une poco a poco con la isla. */
    private static void anden(ServerLevel l, int x, int z) {
        double r = Math.hypot(x, z), k = suave((Mosaico.PATIO + 8.5 - r) / 7), suma = k * k * patio, pesos = k * k, mas = k, borde = 99;
        if (r < 3.6) {
            return;                 // el altar
        }
        for (Trabajo w : todas) {
            double d = Math.hypot(x - w.t.x(), z - w.t.z()) - w.t.radio();
            if (d < 3.4) {
                return;             // aquí va la base de la torre
            }
            k = suave((14 - d) / 6);
            suma += k * k * (w.piso - 1);
            pesos += k * k;
            mas = Math.max(mas, k);
            borde = Math.min(borde, d);
        }
        if (mas <= 0.001) {
            return;
        }
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, 96, z);
        while (m.getY() > 30 && !tierra(l.getBlockState(m))) {
            m.move(Direction.DOWN);
        }
        int n = azar(x, 7, z), hay = m.getY() > 30 ? m.getY() : Integer.MIN_VALUE;
        double libre = 1 - mas, meta = hay == Integer.MIN_VALUE ? suma / pesos : (suma + libre * libre * hay) / (pesos + libre * libre);
        int y = (int) Math.round(meta), abajo;
        if (hay == Integer.MIN_VALUE) {
            // no hay isla: una repisa rota, más delgada hacia afuera
            if (borde > 9 + (n & 3) * 0.7) {
                return;
            }
            abajo = y - Math.max(1, (int) Math.round(6 - borde * 0.45 + (n >> 2 & 1)));
        } else {
            abajo = hay + 1;
        }
        if (rebaja) {
            for (int q = hay; q > y; q--) {
                m.setY(q);
                if (l.getBlockState(m).is(Blocks.END_STONE)) {
                    l.setBlock(m, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
        } else if (hay != Integer.MIN_VALUE && y - hay < 2) {
            y = hay;                // ya había pelea: solo se tapan los hoyos
        }
        // si hay algo construido encima, no se toca
        for (int q = abajo; q <= y; q++) {
            m.setY(q);
            if (!l.getBlockState(m).isAir()) {
                return;
            }
        }
        for (int q = abajo; q <= y; q++) {
            m.setY(q);
            l.setBlock(m, Blocks.END_STONE.defaultBlockState(), 2 | 16);
        }
        m.setY(y);
        BlockState b = losa(Mosaico.losa(x, z, lugares));
        if (b != null && l.getBlockState(m).is(Blocks.END_STONE)) {
            l.setBlock(m, b, 2 | 16);
        }
    }

    private static int azar(int x, int y, int z) {
        int n = x * 73856093 ^ y * 19349663 ^ z * 83492791;
        n = (n ^ n >>> 13) * 1274126177;
        return (n ^ n >>> 16) & 0xFF;
    }

    private static void capa(ServerLevel l, Ver.Torre t, int piso, int y) {
        int r = t.radio(), R = r + 4, sube = y - piso, falta = t.alto() - y;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                m.set(t.x() + dx, y, t.z() + dz);
                BlockState b = bloque(t, dx, dz, y, r, sube, falta), hay = l.getBlockState(m);
                if (hay.hasBlockEntity()) {
                    continue;           // un cofre o la lápida de alguien: ahí hay cosas guardadas
                }
                if (b == null) {
                    // lo que dejó otra versión de la torre (la jaula, el cristal, su lecho de roca) se limpia; la isla no se toca
                    if (falta <= 0 && dx * dx + dz * dz <= (r + 4) * (r + 4) && !hay.isAir()) {
                        l.setBlock(m, Blocks.AIR.defaultBlockState(), 2 | 16);
                    }
                    continue;
                }
                if (hay != b) {
                    l.setBlock(m, b, 2 | 16);
                }
            }
        }
    }

    private static BlockState bloque(Ver.Torre t, int dx, int dz, int y, int r, int sube, int falta) {
        int d2 = dx * dx + dz * dz, ax = Math.abs(dx), az = Math.abs(dz), n = azar(t.x() + dx, y, t.z() + dz);
        boolean tubo = d2 <= r * r + 1;
        // el eje de las costillas: en cruz; "fuera" es cuánto se salen del tubo
        boolean eje = dx == 0 || dz == 0, junto = ax == 1 && az > 1 || az == 1 && ax > 1;
        int fuera = Math.max(ax, az) - r;
        int banda = Math.floorMod(falta, BANDA);
        boolean conBanda = sube > 8 && falta > 4, fila = conBanda && banda <= 1 && falta >= BANDA;
        if (falta >= 1) {
            if (tubo) {
                if (sube > 3 && d2 > (r - 1) * (r - 1)) {
                    // un anillo que llora justo bajo la punta y a la mitad de cada tramo; y vetas que bajan por las esquinas
                    int veta = azar(t.x() + dx, Math.floorDiv(y, 6), t.z() + dz);
                    if (falta == 3 || banda == BANDA / 2 + 1 || !eje && !junto && veta < 34) {
                        return Blocks.CRYING_OBSIDIAN.defaultBlockState();
                    }
                }
                return Blocks.OBSIDIAN.defaultBlockState();
            }
            // la base: dos escalones de piedra labrada, comidos por el tiempo
            if (sube >= -3 && sube <= 4 && d2 <= (r + 3) * (r + 3) + 1) {
                boolean grande = d2 > (r + 2) * (r + 2);
                int alto = grande ? 0 : sube <= 3 ? 3 : 0;
                if (sube <= (grande ? (n & 3) == 0 ? -1 : 0 : alto - ((n & 7) == 0 ? 2 : (n & 3) == 1 ? 1 : 0)) || eje && fuera <= 3 && sube <= 4 - fuera) {
                    return (n & 15) == 3 ? Blocks.PURPUR_BLOCK.defaultBlockState() : (n & 7) == 5 ? Blocks.END_STONE.defaultBlockState() : Blocks.END_STONE_BRICKS.defaultBlockState();
                }
            }
            if (sube > 0) {
                // las abrazaderas de bronce: dos hileras, con una luz en cada esquina
                if (fila && fuera >= 1 && d2 <= (r + 1.5) * (r + 1.5) + 0.5) {
                    if (!eje && Math.abs(ax - az) <= 1 && banda == 1) {
                        return Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
                    }
                    return (n & 3) == 0 ? Ver.bloque("waxed_oxidized_cut_copper") : (n & 3) == 1 ? Ver.bloque("waxed_weathered_cut_copper") : Ver.bloque("waxed_exposed_cut_copper");
                }
                // las costillas: gruesas abajo, delgadas al subir; con la altura se vuelven hueso
                int sale = sube < 7 ? 2 : 1;
                if (eje && fuera >= 1 && fuera <= sale || fila && eje && fuera == 2) {
                    return costilla(sube / (double) Math.max(1, sube + falta), n, fila);
                }
                if (junto && fuera == 1 && (sube < 12 - (n & 3) || falta < 9)) {
                    return falta < 9 ? costilla(1, n, false) : Blocks.BLACKSTONE.defaultBlockState();
                }
                // cadenas viejas que cuelgan de las abrazaderas
                if (fuera == 1 && !junto && d2 <= (r + 1.5) * (r + 1.5) + 0.5 && banda >= 2 && falta > BANDA) {
                    int c = azar(t.x() + dx, Math.floorDiv(falta, BANDA), t.z() + dz);
                    if (c % 3 == 0 && banda <= 2 + (c >> 3) % 6) {
                        return Ver.bloque("iron_chain", "chain");
                    }
                }
            }
            return null;
        }
        // la punta
        int h = -falta;
        if (h == 0 && tubo) {
            return d2 <= 1 ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        }
        if (h == 0 && d2 <= (r + 1.5) * (r + 1.5) + 0.5 && !eje) {
            return Ver.bloque((n & 1) == 0 ? "waxed_oxidized_cut_copper" : "waxed_exposed_cut_copper");
        }
        if (dx == 0 && dz == 0) {
            // la lámpara, donde estaba el cristal
            return h == 1 ? Blocks.AMETHYST_BLOCK.defaultBlockState() : h == 2 || h == 3 ? Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState()
                    : h == 4 ? Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP) : null;
        }
        if (eje) {
            // las garras: salen, suben y se cierran sobre la lámpara
            int k = Math.max(ax, az), quiere = h <= 1 ? r + 1 : h <= 4 ? r + 2 : h <= 6 ? r + 1 : r + 7 - h;
            if (h <= 9 && (k == Math.max(1, quiere) || k == r + 1 && (h == 2 || h == 4) || h == 0 && k <= r + 2)) {
                return costilla(1, n, h == 0);
            }
            if (h == 10 && k == Math.max(1, r - 2)) {
                return Blocks.END_ROD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
            }
        } else if (junto && h <= 3 && fuera == 1) {
            return costilla(1, n, false);
        }
        return null;
    }

    /** Cada cuántas capas va una abrazadera. */
    private static final int BANDA = 14;

    /** De qué está hecha una costilla a esa altura (0 el piso, 1 la punta): piedra negra, basalto y al final hueso. */
    private static BlockState costilla(double u, int n, boolean remate) {
        if (remate) {
            return Ver.bloque("waxed_cut_copper", "cut_copper");
        }
        double k = u + ((n & 31) - 16) / 160.0;
        return k < 0.42 ? (n & 7) == 2 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState()
                : k < 0.58 ? Blocks.POLISHED_BASALT.defaultBlockState() : k < 0.70 ? Blocks.SMOOTH_BASALT.defaultBlockState() : k < 0.82 ? Ver.bloque("dead_brain_coral_block", "andesite")
                : (n & 7) == 1 ? Blocks.CALCITE.defaultBlockState() : Blocks.BONE_BLOCK.defaultBlockState();
    }
}
