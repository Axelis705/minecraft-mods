package com.diadeplaya.bloque;

import com.diadeplaya.Registro;
import com.diadeplaya.plat.BE;
import com.diadeplaya.plat.Nbt;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Map;

/**
 * Lo dibujado en la cara de arriba de un bloque de arena: 16 x 16 pixeles (1 = surco). Lo borran los pasos (alrededor del pie de quien
 * camina encima), la lluvia (poco a poco) y el agua.
 */
public class DibujoBE extends BE {
    /** 256 pixeles en 8 enteros: el pixel (i, j) es el bit (j * 16 + i). i va de oeste a este, j de norte a sur. */
    private int[] px = new int[8];
    private int t;
    /** Dónde estaba cada uno que camina encima (para saber si se movió). */
    private final Map<Integer, double[]> pasos = new HashMap<>();
    /** Para las pruebas: cuántos pixeles han borrado los pasos. */
    public static int pisados;

    public DibujoBE(BlockPos pos, BlockState st) {
        super(Registro.DIBUJO_BE.get(), pos, st);
    }

    public boolean get(int i, int j) {
        int b = j * 16 + i;
        return (px[b >> 5] >>> (b & 31) & 1) != 0;
    }

    /** Cambia un pixel; devuelve true si cambió. */
    public boolean set(int i, int j, boolean v) {
        if (i < 0 || j < 0 || i > 15 || j > 15 || get(i, j) == v) {
            return false;
        }
        int b = j * 16 + i;
        px[b >> 5] ^= 1 << (b & 31);
        return true;
    }

    public boolean vacio() {
        for (int v : px) {
            if (v != 0) {
                return false;
            }
        }
        return true;
    }

    public int cuantos() {
        int n = 0;
        for (int v : px) {
            n += Integer.bitCount(v);
        }
        return n;
    }

    /** Copia de los pixeles (para dibujarlos). */
    public int[] pixeles() {
        return px.clone();
    }

    @Override
    protected void writeData(CompoundTag tag) {
        tag.putIntArray("px", px);
    }

    @Override
    protected void readData(CompoundTag tag) {
        int[] a = Nbt.ia(tag, "px");
        px = a != null && a.length == 8 ? a.clone() : new int[8];
    }

    /** Borra un círculo de pixeles (radio en pixeles) con algo de azar; devuelve cuántos borró. */
    public int borrar(double ci, double cj, double radio, float prob, RandomSource r) {
        int n = 0;
        for (int j = Math.max(0, (int) (cj - radio)); j <= Math.min(15, (int) (cj + radio)); j++) {
            for (int i = Math.max(0, (int) (ci - radio)); i <= Math.min(15, (int) (ci + radio)); i++) {
                double di = i + 0.5 - ci, dj = j + 0.5 - cj;
                if (di * di + dj * dj <= radio * radio && get(i, j) && r.nextFloat() < prob && set(i, j, false)) {
                    n++;
                }
            }
        }
        return n;
    }

    /** En el servidor, cada tick: los pasos de quien camina encima y la lluvia. */
    static void tick(Level l, BlockPos pos, BlockState st, DibujoBE be) {
        be.t++;
        if (be.t % 2 != 0) {
            return;
        }
        boolean cambio = pisar(l, pos, be);
        RandomSource r = l.getRandom();
        if (be.t % 40 == 0) {
            be.pasos.clear();
            if (l.isRainingAt(pos.above())) {
                // la lluvia la va alisando
                cambio |= be.borrar(r.nextInt(16), r.nextInt(16), 3, 0.7F, r) > 0;
            }
        }
        if (be.vacio()) {
            l.setBlock(pos, ArenaDibujada.arena(st), 3);
            return;
        }
        if (cambio) {
            be.changed();
        }
    }

    /** Para las pruebas: revisa ya los pasos de quien está encima. */
    public static void pasos(Level l, BlockPos pos, DibujoBE be) {
        if (pisar(l, pos, be)) {
            be.changed();
        }
    }

    /** Quien camina encima deja su huella: se borran los pixeles alrededor de su pie. Devuelve true si borró algo. */
    private static boolean pisar(Level l, BlockPos pos, DibujoBE be) {
        boolean cambio = false;
        RandomSource r = l.getRandom();
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(pos.above()).inflate(0.25, 0, 0.25))) {
            double[] antes = be.pasos.put(e.getId(), new double[]{e.getX(), e.getZ()});
            boolean seMovio = antes != null && (Math.abs(antes[0] - e.getX()) > 0.02 || Math.abs(antes[1] - e.getZ()) > 0.02);
            if (!seMovio || !e.onGround() || e.isSpectator() || e.isSteppingCarefully() || e.getY() > pos.getY() + 1.2) {
                continue;
            }
            // la huella: un círculo alrededor del pie (del tamaño de quien pisa)
            double ci = (e.getX() - pos.getX()) * 16, cj = (e.getZ() - pos.getZ()) * 16;
            int n = be.borrar(ci, cj, Math.max(2.5, e.getBbWidth() * 16 * 0.45), 0.8F, r);
            if (n > 0) {
                pisados += n;
                cambio = true;
            }
        }
        return cambio;
    }
}
