package com.axeliscore.mundo;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * La revisión del mundo ya construido (28-nov-2026, después de un hotel con camas a la mitad, puertas sin la parte de arriba y faroles en
 * el aire): recorre una caja del mundo y encuentra lo que NUNCA debe quedar así, sin importar qué mod lo construyó.
 * <ul>
 *     <li><b>mitad sola</b>: un bloque de dos (puerta, planta alta, mueble de dos pisos) sin su otra mitad, o una cama sin cabecera o sin
 *     pies.</li>
 *     <li><b>no se sostiene</b>: un bloque que el propio juego dice que no puede estar ahí ({@code canSurvive}): una antorcha, un farol, una
 *     alfombra, una puerta o un letrero sin nada que los sostenga. (Al construir con {@code setBlock(..., 2)} el juego no los tira: se quedan
 *     flotando.)</li>
 * </ul>
 * Es solo lectura: no cambia nada. Quien construye decide qué hacer (escribirlo en el registro, arreglarlo, fallar una prueba).
 */
public final class Revision {
    /** Un problema: qué es, dónde y qué bloque. */
    public record Problema(String tipo, BlockPos pos, String bloque) {
        @Override
        public String toString() {
            return tipo + " en " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + ": " + bloque;
        }
    }

    /** El resultado: los problemas (hasta el máximo pedido) y cuántos hubo en total. */
    public record Resultado(List<Problema> problemas, int total, int revisados) {
        public boolean ok() {
            return total == 0;
        }

        /** Cuántos de cada tipo ("mitad sola" = 3, ...). */
        public Map<String, Integer> porTipo() {
            Map<String, Integer> m = new LinkedHashMap<>();
            for (Problema p : problemas) {
                m.merge(p.tipo(), 1, Integer::sum);
            }
            return m;
        }
    }

    private Revision() {
    }

    /**
     * Revisa la caja de {@code a} a {@code b} (incluidas). {@code max}: cuántos problemas guardar con detalle (los demás solo se cuentan).
     * Los chunks que no estén cargados se saltan.
     */
    public static Resultado revisar(Level l, BlockPos a, BlockPos b, int max) {
        List<Problema> out = new ArrayList<>();
        int total = 0, revisados = 0;
        int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX());
        int y0 = Math.min(a.getY(), b.getY()), y1 = Math.max(a.getY(), b.getY());
        int z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ());
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!l.isLoaded(p.set(x, y0, z))) {
                    continue;
                }
                for (int y = y0; y <= y1; y++) {
                    p.set(x, y, z);
                    BlockState s = l.getBlockState(p);
                    if (s.isAir()) {
                        continue;
                    }
                    revisados++;
                    String tipo = problema(l, p, s);
                    if (tipo != null) {
                        total++;
                        if (out.size() < max) {
                            out.add(new Problema(tipo, p.immutable(), s.toString()));
                        }
                    }
                }
            }
        }
        return new Resultado(out, total, revisados);
    }

    /** ¿Qué tiene de malo este bloque? (null si nada) */
    public static String problema(Level l, BlockPos p, BlockState s) {
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            boolean abajo = s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER;
            BlockState o = l.getBlockState(abajo ? p.above() : p.below());
            if (o.getBlock() != s.getBlock() || !o.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                    || o.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                return "mitad sola";
            }
        }
        if (s.hasProperty(BlockStateProperties.BED_PART) && s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            Direction f = s.getValue(BlockStateProperties.HORIZONTAL_FACING);
            boolean pies = s.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT;
            BlockState o = l.getBlockState(pies ? p.relative(f) : p.relative(f.getOpposite()));
            if (o.getBlock() != s.getBlock() || !o.hasProperty(BlockStateProperties.BED_PART)
                    || o.getValue(BlockStateProperties.BED_PART) == s.getValue(BlockStateProperties.BED_PART)) {
                return "cama partida";
            }
        }
        if (!s.canSurvive(l, p)) {
            return "no se sostiene";
        }
        return null;
    }
}
