package com.endupdate.faro;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * Dónde aparece El Faro: flotando sobre el vacío, en las islas de afuera, con tierra cerca hacia el lado de su cadena (por ahí se llega).
 */
public class FaroEstructura extends Structure {
    //#if MC >= 1.20.5
    //$$ public static final com.mojang.serialization.MapCodec<FaroEstructura> CODEC = simpleCodec(FaroEstructura::new);
    //#else
    public static final Codec<FaroEstructura> CODEC = simpleCodec(FaroEstructura::new);
    //#endif
    /** Cuánto se puede correr desde el pedazo que le tocó (más lejos, el juego ya no lo dibuja completo). */
    private static final int[] CORRE = {0, -24, 24};

    public FaroEstructura(StructureSettings s) {
        super(s);
    }

    private static int alto(GenerationContext c, double x, double z) {
        return c.chunkGenerator().getBaseHeight((int) Math.round(x), (int) Math.round(z), Heightmap.Types.WORLD_SURFACE_WG, c.heightAccessor(), c.randomState());
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        int x0 = c.chunkPos().getMiddleBlockX(), z0 = c.chunkPos().getMiddleBlockZ(), primero = c.random().nextInt(4);
        if (Math.hypot(x0, z0) < 1100) {
            return Optional.empty();
        }
        for (int dx : CORRE) {
            for (int dz : CORRE) {
                int x = x0 + dx, z = z0 + dz;
                if (!vacio(c, x, z)) {
                    continue;
                }
                for (int i = 0; i < 4; i++) {
                    int g = primero + i & 3;
                    if (tierra(c, x, z, g)) {
                        return Optional.of(new GenerationStub(new BlockPos(x, Plano.MAR, z), b -> b.addPiece(new FaroPieza(x, z, g))));
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static boolean vacio(GenerationContext c, int x, int z) {
        if (alto(c, x, z) > 8) {
            return false;
        }
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6, r = i % 2 == 0 ? 68 : 38;
            if (alto(c, x + Math.cos(a) * r, z + Math.sin(a) * r) > 8) {
                return false;
            }
        }
        return true;
    }

    /** ¿Hay isla hacia donde baja la cadena? */
    private static boolean tierra(GenerationContext c, int x, int z, int giro) {
        for (int r = 104; r <= 152; r += 16) {
            int[] q = Plano.girar(0, r, giro);
            if (alto(c, x + q[0], z + q[1]) > 44) {
                return true;
            }
        }
        return false;
    }

    @Override
    public StructureType<?> type() {
        return Faros.TIPO.get();
    }
}
