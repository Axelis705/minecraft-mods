package com.cajitamusical.client;

import com.cajitamusical.CajitaBlock;
import com.cajitamusical.CajitaMusical;
import com.cajitamusical.Escenario;
import com.cajitamusical.Regalo;
import com.cajitamusical.Tiempos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.PinkPetalsBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * La historia de una cajita abierta, vista por este cliente: en qué segundo va cada cosa y qué bloques cambian. Los bloques se cambian solo
 * en la copia del mundo que tiene el cliente (el servidor ni se entera), y al cerrar se devuelven uno por uno.
 */
final class Cuento {
    final BlockPos caja;
    final Direction f, r;
    final ClientLevel nivel;
    /** Segundos desde que se abrió (-1 = cerrada), bloques de camino recorridos, segundos desde cada recuerdo y desde el final, y desde que se cerró. */
    float t = -1, avance, fin = -1, cierre = -1;
    final float[] hito = {-1, -1, -1};

    List<Pieza> piezas = List.of();
    /** Las que se están dibujando ahora. */
    final List<Pieza> activas = new ArrayList<>();
    private final List<Pieza> pendientes = new ArrayList<>();
    private int sigue;
    private final Map<BlockPos, BlockState> originales = new HashMap<>();
    /** Lo alto del suelo en cada columna (83 x 83), para el anillo y lo que se posa. */
    private final int[] suelo = new int[91 * 91];
    /** Los faroles: lugar y a qué altura del camino van. */
    final List<Farol> faroles = new ArrayList<>();
    final Recuerdos recuerdos;
    final Vec3 centro;
    private float antes = -1;
    private boolean planeado;
    int luzCaja = -1;

    static final class Farol {
        final BlockPos pos;
        final float s, lado;
        float sale = Float.NaN, prende = Float.NaN;
        int luz = -1;

        Farol(BlockPos p, float s, float lado) {
            pos = p;
            this.s = s;
            this.lado = lado;
        }
    }

    Cuento(ClientLevel l, BlockPos p, Direction f) {
        nivel = l;
        caja = p.immutable();
        this.f = f;
        r = f.getClockWise();
        centro = new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
        recuerdos = new Recuerdos(this);
    }

    /** Un punto: a lo largo del camino, a un lado (derecha) y alto sobre la base de la cajita. */
    Vec3 en(double s, double w, double y) {
        return centro.add(f.getStepX() * s + r.getStepX() * w, y, f.getStepZ() * s + r.getStepZ() * w);
    }

    BlockPos bloque(int s, int w, int y) {
        return caja.offset(f.getStepX() * s + r.getStepX() * w, y, f.getStepZ() * s + r.getStepZ() * w);
    }

    /** Lo alto (coordenada y) donde se pisa en ese lugar. */
    double piso(double x, double z) {
        if (!planeado) {
            return caja.getY();
        }
        int i = Mth.floor(x) - caja.getX() + 45, j = Mth.floor(z) - caja.getZ() + 45;
        return i < 0 || j < 0 || i > 90 || j > 90 ? caja.getY() : suelo[j * 91 + i];
    }

    double pisoEn(double s, double w) {
        Vec3 p = en(s, w, 0);
        return piso(p.x, p.z);
    }

    // ------------------------------------------------------------------ el plan

    /** Por dónde va el camino: se mece un poco a los lados. */
    static double curva(double s) {
        return Math.sin(s * 0.17) * 1.1 * Tiempos.suave(1, 7, (float) s) * (1 - Tiempos.suave(28, 34, (float) s));
    }

    private void planear() {
        planeado = true;
        List<Pieza> l = new ArrayList<>();
        originales.clear();
        faroles.clear();
        Random a = new Random(caja.asLong() * 31 + 5);
        int R = (int) Tiempos.RADIO + 5;
        BlockState pasto = CajitaMusical.PASTO.get().defaultBlockState(), aire = Blocks.AIR.defaultBlockState(), agua = Blocks.WATER.defaultBlockState();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        Arrays.fill(suelo, caja.getY());
        Set<BlockPos> lenos = new HashSet<>();
        int[] lagoAlto = {Integer.MIN_VALUE};
        for (int dz = -45; dz <= 45; dz++) {
            for (int dx = -45; dx <= 45; dx++) {
                int x = caja.getX() + dx, z = caja.getZ() + dz;
                double d = Math.sqrt(dx * dx + dz * dz);
                int arriba = nivel.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                // el suelo: bajando desde arriba, lo primero que no sea árbol, planta ni nieve delgada
                int y = Math.min(arriba, caja.getY() + 24) - 1;
                boolean hay = false;
                for (int n = 0; n < 60 && y > nivel.getMinBuildHeight(); n++, y--) {
                    BlockState s = nivel.getBlockState(q.set(x, y, z));
                    if (s.is(BlockTags.LOGS) || s.is(CajitaMusical.RAMA.get())) {
                        if (d <= R) {
                            lenos.add(q.immutable());
                        }
                        continue;
                    }
                    if (s.isAir() || s.is(BlockTags.LEAVES) || s.is(Blocks.SNOW) || s.canBeReplaced() && s.getFluidState().isEmpty() || s.is(CajitaMusical.CAJITA.get())) {
                        continue;
                    }
                    hay = s.isSolidRender(nivel, q) || s.is(Blocks.ICE) || !s.getFluidState().isEmpty() || s.is(Blocks.DIRT_PATH) || s.is(Blocks.FARMLAND);
                    break;
                }
                suelo[(dz + 45) * 91 + dx + 45] = y + 1;
                if (!hay || d > R || Math.abs(y + 1 - caja.getY()) > 16) {
                    continue;
                }
                // la orilla de la ola no es un círculo perfecto: se deshace
                double borde = d + 1.8 * Math.sin(Math.atan2(dz, dx) * 7) + (a.nextDouble() - 0.5) * 3;
                double sl = dx * f.getStepX() + dz * f.getStepZ(), wl = dx * r.getStepX() + dz * r.getStepZ();
                // (hacia el lago llega completa: no quedan manchas de nieve en la playa)
                if (borde > Tiempos.RADIO && (sl < 26 || Math.abs(wl) > 30)) {
                    continue;
                }
                BlockPos p = new BlockPos(x, y, z);
                BlockState s = nivel.getBlockState(p), capa = nivel.getBlockState(p.above());
                float t0 = Tiempos.llega(d) + (a.nextFloat() - 0.5F) * 0.10F;
                boolean lago = s.is(Blocks.ICE) || s.is(Blocks.PACKED_ICE) || s.is(Blocks.FROSTED_ICE);
                if (lago) {
                    lagoAlto[0] = Math.max(lagoAlto[0], y);
                    l.add(new Pieza(p, s, agua, Pieza.AGUA, Pieza.R_OLA, t0, 0, 0.9F, a.nextFloat()));
                    continue;
                }
                if (!s.getFluidState().isEmpty()) {
                    continue;
                }
                if (!s.is(BlockTags.LOGS)) {
                    l.add(new Pieza(p, s, pasto, Pieza.BRINCO, Pieza.R_OLA, t0, 0, 0.62F, a.nextFloat()));
                }
                boolean eraCapa = capa.is(Blocks.SNOW) || !capa.isAir() && capa.canBeReplaced();
                if (!capa.isAir() && !eraCapa) {
                    continue;
                }
                double c = Math.abs(wl - curva(sl));
                boolean camino = sl > 0.8 && sl <= Tiempos.LARGO + 0.5 && c < (sl > Tiempos.LARGO - 3 ? 3.4 : 1.55 + 0.35 * Math.sin(sl * 1.9 + Math.signum(wl)));
                if (camino) {
                    l.add(new Pieza(p, pasto, CajitaMusical.CAMINO.get().defaultBlockState(), Pieza.CAMINO, Pieza.R_AVANCE, (float) sl, (float) (c * 0.09 + a.nextFloat() * 0.16), 0.55F, a.nextFloat()));
                }
                BlockState flor = camino || d < 1.2 || DESPEJAR.stream().anyMatch(o -> Math.hypot(o[0] - sl, o[1] - wl) < o[2]) || recuerdos.ocupa(sl, wl) ? null : flor(a, d, c, x, z);
                if (flor != null) {
                    if (eraCapa) {
                        l.add(new Pieza(p.above(), capa, aire, Pieza.QUITA, Pieza.R_OLA, t0, 0, 0.3F, 0));
                    }
                    l.add(new Pieza(p.above(), capa, flor, Pieza.BROTE, Pieza.R_OLA, t0 + 0.22F + a.nextFloat() * 1.25F, 0, 0.75F + a.nextFloat() * 0.35F, a.nextFloat()));
                } else if (eraCapa) {
                    l.add(new Pieza(p.above(), capa, aire, Pieza.QUITA, Pieza.R_OLA, t0, 0, 0.3F, 0));
                }
            }
        }
        // el lago sigue más allá de la ola: todo el hielo de enfrente se descongela al final de ella
        if (lagoAlto[0] > Integer.MIN_VALUE) {
            for (int s = 20; s < 150; s++) {
                for (int w = -100; w <= 100; w++) {
                    BlockPos p = bloque(s, w, lagoAlto[0] - caja.getY());
                    double d = Math.sqrt(s * s + w * w);
                    if (d > Tiempos.RADIO - 4 && nivel.getBlockState(p).is(Blocks.ICE)) {
                        l.add(new Pieza(p, Blocks.ICE.defaultBlockState(), agua, Pieza.AGUA, Pieza.R_OLA, Tiempos.llega(Math.min(d, 40)) + (float) Math.max(0, d - 40) * 0.035F, 0, 0.9F, 0));
                    }
                }
            }
        }
        arboles(lenos, l, a);
        // los faroles, a los dos lados
        for (float s = 3; s < Tiempos.LARGO - 1; s += 4.4F) {
            for (int k = -1; k <= 1; k += 2) {
                float sl = s + (k > 0 ? 0.9F : 0);
                int w = (int) Math.round(curva(sl) + k * 3.1);
                float fs = sl;
                if (DESPEJAR.stream().anyMatch(o -> Math.hypot(o[0] - fs, o[1] - w) < o[2])) {
                    continue;
                }
                BlockPos b = bloque(Math.round(sl), w, 0);
                faroles.add(new Farol(new BlockPos(b.getX(), (int) piso(b.getX() + 0.5, b.getZ() + 0.5), b.getZ()), sl, k));
            }
        }
        recuerdos.planear(l, a);
        l.sort(Comparator.comparingDouble(p -> p.reloj == Pieza.R_OLA ? p.t0 : 1000 + p.reloj));
        piezas = l;
    }

    private static BlockState flor(Random a, double d, double c, int x, int z) {
        // manchones: cada zona tiene sus flores, y junto al camino hay más
        double n = Math.sin(x * 0.21 + 1) * Math.cos(z * 0.19) + 0.5 * Math.sin(x * 0.47 - z * 0.39), k = a.nextDouble();
        double tupido = 0.50 + 0.22 * n + (c < 6 ? 0.16 : 0) + (d < 9 ? 0.12 : 0);
        if (k > tupido) {
            return a.nextDouble() < 0.42 ? CajitaMusical.HIERBA.get().defaultBlockState() : null;
        }
        double q = a.nextDouble() + n * 0.28;
        BlockState[] op = {CajitaMusical.HIERBA.get().defaultBlockState(), petalos(a), CajitaMusical.CREMA.get().defaultBlockState(), CajitaMusical.ROSA.get().defaultBlockState(),
                Blocks.PINK_TULIP.defaultBlockState(), petalos(a), CajitaMusical.DORADA.get().defaultBlockState(), CajitaMusical.ROSA.get().defaultBlockState(), Blocks.WHITE_TULIP.defaultBlockState(),
                CajitaMusical.HIERBA.get().defaultBlockState()};
        return op[Mth.clamp((int) ((q + 0.25) / 1.5 * op.length), 0, op.length - 1)];
    }

    private static BlockState petalos(Random a) {
        return Blocks.PINK_PETALS.defaultBlockState().setValue(PinkPetalsBlock.AMOUNT, 3 + a.nextInt(2)).setValue(PinkPetalsBlock.FACING, Direction.from2DDataValue(a.nextInt(4)));
    }

    /** Cada árbol pelón se llena de hojas, del tronco hacia las puntas. */
    private void arboles(Set<BlockPos> lenos, List<Pieza> l, Random a) {
        Set<BlockPos> vistos = new HashSet<>();
        for (BlockPos b : lenos.stream().sorted(Comparator.comparingInt((BlockPos o) -> o.getY()).thenComparingLong(o -> o.asLong())).toList()) {
            if (vistos.add(b)) {
                List<BlockPos> uno = new ArrayList<>();
                ArrayDeque<BlockPos> cola = new ArrayDeque<>(List.of(b));
                Map<BlockPos, Integer> lejos = new LinkedHashMap<>();
                lejos.put(b, 0);
                while (!cola.isEmpty() && uno.size() < 400) {
                    BlockPos p = cola.poll();
                    uno.add(p);
                    for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                        if (lenos.contains(q) && vistos.add(q.immutable())) {
                            lejos.put(q.immutable(), lejos.get(p) + 1);
                            cola.add(q.immutable());
                        }
                    }
                }
                Vec3 c = Vec3.atCenterOf(b);
                double d = Math.hypot(c.x - centro.x, c.z - centro.z);
                if (d < Tiempos.RADIO + 1 && uno.size() >= 3) {
                    florecer(uno, lejos, Tiempos.llega(Math.min(d, 40)) + 0.15F, Pieza.R_OLA, l, a, true);
                }
            }
        }
    }

    /** Las piezas de un árbol que florece a partir de {@code t0}. */
    void florecer(List<BlockPos> lenos, Map<BlockPos, Integer> lejos, float t0, int reloj, List<Pieza> l, Random a, boolean corteza) {
        int base = lenos.stream().mapToInt(BlockPos::getY).min().orElse(0), alto = lenos.stream().mapToInt(BlockPos::getY).max().orElse(0) - base + 1;
        int max = lejos.values().stream().mapToInt(i -> i).max().orElse(1);
        float paso = Math.min(0.22F, 1.9F / Math.max(6, max));
        Set<BlockPos> son = new HashSet<>(lenos);
        Map<BlockPos, float[]> hojas = new HashMap<>();
        for (BlockPos p : lenos) {
            int n = lejos.getOrDefault(p, 0);
            if (corteza) {
                BlockState s = nivel.getBlockState(p), c = Blocks.CHERRY_LOG.defaultBlockState();
                if (s.is(CajitaMusical.RAMA.get())) {
                    c = s.setValue(com.cajitamusical.RamaBlock.VIVA, true).setValue(com.cajitamusical.RamaBlock.NIEVE, false);
                } else if (s.hasProperty(RotatedPillarBlock.AXIS)) {
                    c = c.setValue(RotatedPillarBlock.AXIS, s.getValue(RotatedPillarBlock.AXIS));
                }
                l.add(new Pieza(p, s, c, Pieza.TRONCO, reloj, t0 + n * paso, 0, 0.5F, a.nextFloat()));
            }
            if (p.getY() - base < alto * 0.42) {
                continue;
            }
            float rad = alto >= 9 ? 2.6F : 2.2F;
            for (int x = -3; x <= 3; x++) {
                for (int y = -2; y <= 2; y++) {
                    for (int z = -3; z <= 3; z++) {
                        double e = Math.sqrt(x * x + y * y * 2.1 + z * z);
                        if (e > rad) {
                            continue;
                        }
                        float cuando = n * paso + (float) e * 0.15F;
                        hojas.merge(p.offset(x, y, z), new float[]{cuando, (float) e / rad}, (u, v) -> new float[]{Math.min(u[0], v[0]), Math.min(u[1], v[1])});
                    }
                }
            }
        }
        for (BlockPos p : lenos) {
            BlockPos q = p.above();
            if (!hojas.containsKey(q) && nivel.getBlockState(q).is(Blocks.SNOW)) {
                l.add(new Pieza(q, nivel.getBlockState(q), Blocks.AIR.defaultBlockState(), Pieza.QUITA, reloj, t0 + lejos.getOrDefault(p, 0) * paso, 0, 0.3F, 0));
            }
        }
        BlockState hoja = Blocks.CHERRY_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true).setValue(LeavesBlock.DISTANCE, 1);
        hojas.forEach((p, v) -> {
            BlockState s = nivel.getBlockState(p);
            if (son.contains(p) || !(s.isAir() || s.is(Blocks.SNOW) || s.is(BlockTags.LEAVES)) || v[1] > 0.88F && a.nextFloat() < 0.45F) {
                return;
            }
            l.add(new Pieza(p, s, hoja, Pieza.HOJA, reloj, t0 + 0.25F + v[0] + a.nextFloat() * 0.35F, 0, 0.7F + a.nextFloat() * 0.3F, a.nextFloat()));
        });
    }

    // ------------------------------------------------------------------ cada cuadro

    /** Cuánto lleva esa pieza (negativo = todavía no). */
    float lleva(Pieza p) {
        if (p.reloj == Pieza.R_OLA) {
            return t - p.t0;
        }
        if (p.reloj == Pieza.R_AVANCE) {
            return Float.isNaN(p.empezo) ? -1 : t - p.empezo - p.espera;
        }
        float h = hito[p.reloj - Pieza.R_RECUERDO];
        return h < 0 ? -1 : h - p.t0;
    }

    /** Pone todo como va en este momento. Si el tiempo brincó (alguien llegó tarde, o empieza una toma), lo que ya pasó se pone de una vez. */
    void actualizar() {
        if (t < 0) {
            if (planeado) {
                deshacer();
            }
            antes = -1;
            return;
        }
        if (planeado && t < antes - 0.01F) {
            deshacer();
        }
        if (!planeado) {
            planear();
            sigue = 0;
            activas.clear();
            pendientes.clear();
            for (Pieza p : piezas) {
                if (p.reloj != Pieza.R_OLA) {
                    pendientes.add(p);
                }
            }
            antes = -1;
        }
        boolean brinco = antes < 0 || t - antes > 1.5F;
        float bt = brinco ? t - 100 : t;
        for (int i = pendientes.size() - 1; i >= 0; i--) {
            Pieza p = pendientes.get(i);
            if (p.reloj == Pieza.R_AVANCE && Float.isNaN(p.empezo) && avance + 3.6F >= p.t0 && t > Tiempos.llega(p.t0) + 0.7F) {
                p.empezo = bt;
            }
            if (lleva(p) >= 0) {
                activas.add(p);
                pendientes.remove(i);
            }
        }
        while (sigue < piezas.size() && piezas.get(sigue).reloj == Pieza.R_OLA && piezas.get(sigue).t0 <= t) {
            activas.add(piezas.get(sigue++));
        }
        for (int i = activas.size() - 1; i >= 0; i--) {
            Pieza p = activas.get(i);
            float k = lleva(p) / p.dura;
            if (p.estado == 0 && k >= cuandoPone(p.tipo)) {
                poner(p.pos, p.despues);
                p.estado = 1;
                p.puestoEn = brinco ? t - 100 : t;
            }
            // ya puesto el bloque de verdad, la pieza se queda un ratito encima mientras el juego lo prepara
            if (p.estado == 1 && k >= 1 && t - p.puestoEn > 0.45F) {
                p.estado = 2;
                activas.set(i, activas.get(activas.size() - 1));
                activas.remove(activas.size() - 1);
            }
        }
        for (Farol x : faroles) {
            if (Float.isNaN(x.sale) && avance + 6.5F >= x.s && t > Tiempos.llega(Math.abs(x.s)) + 0.7F) {
                x.sale = bt;
            }
            if (Float.isNaN(x.prende) && !Float.isNaN(x.sale) && t - x.sale > 0.9F && avance + 2.6F >= x.s) {
                x.prende = bt;
                if (!brinco) {
                    Sonidos.en(CajitaMusical.S_FAROL.get(), Vec3.atCenterOf(x.pos).add(0, 1.5, 0), 0.5F, 0.92F + 0.03F * (x.s % 5));
                }
            }
            int luz = Float.isNaN(x.prende) ? -1 : Math.round(7 * Tiempos.suave(0, 1.1F, t - x.prende));
            if (luz > 0 && luz != x.luz) {
                BlockPos p = x.pos.above(2);
                if (nivel.getBlockState(p).isAir() || nivel.getBlockState(p).is(CajitaMusical.FAROL.get())) {
                    poner(p, CajitaMusical.FAROL.get().defaultBlockState().setValue(com.cajitamusical.FarolBlock.LUZ, luz));
                }
                x.luz = luz;
            }
        }
        int lc = Math.round(4 * Tiempos.suave(0.3F, 1.9F, t));
        if (nivel.getBlockState(caja).is(CajitaMusical.CAJITA.get()) && nivel.getBlockState(caja).getValue(CajitaBlock.LUZ) != lc) {
            luzCaja = lc;
            nivel.setBlock(caja, nivel.getBlockState(caja).setValue(CajitaBlock.LUZ, lc), 18);
        }
        if (cierre < 0) {
            vigilar();
        }
        if (!brinco && cierre < 0) {
            ecos(antes);
        }
        if (cierre >= 0) {
            cerrar();
        }
        antes = t;
        finAntes = fin;
        System.arraycopy(hito, 0, hitoAntes, 0, 3);
    }

    private float finAntes = -1;
    private final float[] hitoAntes = {-1, -1, -1};

    private static boolean pasa(float a, float b, float en) {
        return a < en && b >= en;
    }

    /** Los sonidos de cada momento. */
    private void ecos(float a) {
        Vec3 c = centro.add(0, 0.6, 0);
        if (pasa(a, t, Tiempos.OLA - 0.3F)) {
            Sonidos.en(CajitaMusical.S_OLA.get(), c, 1.0F, 1);
        }
        // brotes: unos cuantos, donde va pasando la ola y cerca de quien mira
        float R = Tiempos.radio(t);
        if (R > 0.5F && R < 39 && (int) (t * 11) != (int) (a * 11)) {
            Vec3 ojo = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            double g = Math.atan2(ojo.z - centro.z, ojo.x - centro.x) + (azar.nextDouble() - 0.5) * 1.6;
            Sonidos.en(CajitaMusical.S_BROTE.get(), new Vec3(centro.x + Math.cos(g) * R, centro.y + 0.3, centro.z + Math.sin(g) * R), 0.16F, 0.8F + azar.nextFloat() * 0.5F);
        }
        for (int i = 0; i < 3; i++) {
            float h = hito[i], q = hitoAntes[i];
            if (h < 0) {
                continue;
            }
            Vec3 p = en(Tiempos.RECUERDO[i], Recuerdos.LADO[i], 0.6);
            if (recuerdos.esMascota(i)) {
                if (pasa(q, h, 0.8F) || pasa(q, h, 1.3F) || pasa(q, h, 5.2F)) {
                    Sonidos.en(CajitaMusical.S_PERRO.get(), recuerdos.perroEn, 0.45F, 1.0F + azar.nextFloat() * 0.12F);
                }
                if (h > 6 && (int) (h / 1.6F) != (int) (q / 1.6F)) {
                    Sonidos.en(CajitaMusical.S_JADEO.get(), recuerdos.perroEn, 0.22F, 1);
                }
            } else if (h > 1.4F && h < 4.4F && (int) (h * 7) != (int) (Math.max(0, q) * 7)) {
                Sonidos.en(CajitaMusical.S_PIEZA.get(), p, 0.30F, 0.85F + azar.nextFloat() * 0.35F);
            }
        }
        if (fin >= 0) {
            if (pasa(finAntes, fin, Final.SUBEN) || pasa(finAntes, fin, Final.SUBEN + 1.4F) || pasa(finAntes, fin, Final.SUBEN + 3.0F)) {
                Sonidos.en(CajitaMusical.S_LINTERNA.get(), en(LARGO_LAGO, 0, 3), 0.9F, 0.9F + azar.nextFloat() * 0.25F);
            }
            if (pasa(finAntes, fin, Final.BAJA + 5.5F)) {
                Sonidos.en(CajitaMusical.S_CARTA.get(), en(Tiempos.LARGO + 1, 0, 1.6), 0.6F, 1);
            }
        }
    }

    private static final double LARGO_LAGO = 46;
    private final Random azar = new Random(9);

    /** En qué parte del cambio se pone ya el bloque de verdad. */
    private static float cuandoPone(int tipo) {
        return switch (tipo) {
            case Pieza.BRINCO, Pieza.CAMINO -> 0.55F;
            case Pieza.QUITA -> 0;
            case Pieza.TRONCO -> 0.5F;
            case Pieza.AGUA -> 0.15F;
            default -> 1;
        };
    }

    void poner(BlockPos p, BlockState s) {
        BlockState o = nivel.getBlockState(p);
        if (o != s) {
            originales.putIfAbsent(p.immutable(), o);
            nivel.setBlock(p, s, 2 | 16);
        }
        puestos.put(p.immutable(), s);
    }

    private final Map<BlockPos, BlockState> puestos = new HashMap<>();
    private int columna;
    /** (Videos) Lugares sin flores, para que no tapen a la cámara: {a lo largo, a un lado, radio}. */
    static final List<double[]> DESPEJAR = new ArrayList<>();

    /** Si el servidor cambia algo aquí (por ejemplo, sigue cayendo nieve de verdad), se apunta y se vuelve a poner lo de la ilusión. */
    private void vigilar() {
        double R = Tiempos.radio(t) - 1.5;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        int vueltas = Mth.clamp((int) (suelo.length * (t - antes) / 0.6F), 60, suelo.length);
        for (int n = 0; n < vueltas; n++) {
            columna = (columna + 1) % suelo.length;
            int dx = columna % 91 - 45, dz = columna / 91 - 45;
            if (dx * dx + dz * dz > R * R || R < 0) {
                continue;
            }
            for (int y = -1; y <= 0; y++) {
                q.set(caja.getX() + dx, suelo[columna] + y, caja.getZ() + dz);
                BlockState hay = nivel.getBlockState(q), va = puestos.get(q);
                if (va == null && y == 0 && hay.is(Blocks.SNOW)) {
                    va = Blocks.AIR.defaultBlockState();
                }
                if (va != null && va != hay) {
                    BlockPos p = q.immutable();
                    originales.put(p, hay);
                    nivel.setBlock(p, va, 2 | 16);
                    puestos.put(p, va);
                }
            }
        }
    }

    /** Al cerrar: la ola regresa hacia la cajita y cada bloque vuelve a ser el que era. */
    private void cerrar() {
        double hasta = 46 * (1 - Tiempos.suave(0, Tiempos.CIERRA, cierre));
        activas.clear();
        pendientes.clear();
        sigue = piezas.size();
        var it = originales.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            BlockPos p = e.getKey();
            if (cierre > Tiempos.CIERRA || Math.hypot(p.getX() - caja.getX(), p.getZ() - caja.getZ()) >= hasta) {
                nivel.setBlock(p, e.getValue(), 2 | 16);
                it.remove();
            }
        }
        if (cierre > Tiempos.CIERRA + 0.2F) {
            deshacer();
            t = -1;
        }
    }

    /** Todo como estaba, de una vez. */
    void deshacer() {
        originales.forEach((p, s) -> nivel.setBlock(p, s, 2 | 16));
        originales.clear();
        puestos.clear();
        if (nivel.getBlockState(caja).is(CajitaMusical.CAJITA.get())) {
            nivel.setBlock(caja, nivel.getBlockState(caja).setValue(CajitaBlock.LUZ, 0), 18);
        }
        luzCaja = -1;
        piezas = List.of();
        activas.clear();
        pendientes.clear();
        faroles.clear();
        recuerdos.soltar();
        planeado = false;
        antes = -1;
    }

    boolean vivo() {
        return planeado;
    }

    // ------------------------------------------------------------------ lo que va cambiando en el ambiente

    /** Cuánto se abrió la tapa. */
    float tapa() {
        float a = t < 0 ? 0 : Tiempos.suave(0, Tiempos.TAPA, t);
        return cierre < 0 ? a : a * (1 - Tiempos.suave(0.4F, 2.0F, cierre));
    }

    float calor() {
        float a = t < 0 ? 0 : Tiempos.suave(0.25F, 2.1F, t);
        return cierre < 0 ? a : a * (1 - Tiempos.suave(0, 1.6F, cierre));
    }

    /** De gris (0) a atardecer rosa (1). */
    float color() {
        float a = t < 0 ? 0 : Tiempos.suave(Tiempos.OLA + 0.3F, Tiempos.OLA + Tiempos.OLA_DURA + 1.5F, t);
        return cierre < 0 ? a : a * (1 - Tiempos.suave(0, Tiempos.CIERRA, cierre));
    }

    /** Qué tan de noche va (0 a 1). */
    float noche() {
        float a = fin < 0 ? 0 : Tiempos.suave(0, 9, fin);
        return cierre < 0 ? a : a * (1 - Tiempos.suave(0, Tiempos.CIERRA, cierre));
    }

    float todo() {
        return cierre < 0 ? 1 : 1 - Tiempos.suave(0, 1.8F, cierre);
    }

    static Block nada() {
        return Blocks.AIR;
    }

    static double orilla(double w) {
        return Escenario.orilla(w);
    }

    static String carta() {
        return Regalo.carta();
    }
}
