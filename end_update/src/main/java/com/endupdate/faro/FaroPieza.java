package com.endupdate.faro;

import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.ArrayList;
import java.util.List;

/** El Faro entero como una sola pieza: cada pedazo del mundo pone lo suyo del {@link Plano}. */
public class FaroPieza extends StructurePiece {
    private final int x, z, giro;

    public FaroPieza(int x, int z, int giro) {
        super(Faros.PIEZA.get(), 0, new BoundingBox(x - Plano.RADIO, 1, z - Plano.RADIO, x + Plano.RADIO, Plano.ALTO - 1, z + Plano.RADIO));
        this.x = x;
        this.z = z;
        this.giro = giro;
    }

    public FaroPieza(CompoundTag t) {
        super(Faros.PIEZA.get(), t);
        this.x = Nbt.i(t, "cx");
        this.z = Nbt.i(t, "cz");
        this.giro = Nbt.i(t, "giro");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext c, CompoundTag t) {
        t.putInt("cx", x);
        t.putInt("cz", z);
        t.putInt("giro", giro);
    }

    public int giro() {
        return giro;
    }

    public BlockPos centro() {
        return new BlockPos(x, Plano.MAR, z);
    }

    @Override
    public void postProcess(WorldGenLevel l, StructureManager sm, ChunkGenerator g, RandomSource r, BoundingBox caja, ChunkPos cp, BlockPos pivote) {
        Plano p = Plano.leer();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int x0 = Math.max(caja.minX(), x - Plano.RADIO), x1 = Math.min(caja.maxX(), x + Plano.RADIO), z0 = Math.max(caja.minZ(), z - Plano.RADIO), z1 = Math.min(caja.maxZ(), z + Plano.RADIO);
        List<BlockPos> escalones = l instanceof ServerLevel ? new ArrayList<>() : null;
        for (int wx = x0; wx <= x1; wx++) {
            for (int wz = z0; wz <= z1; wz++) {
                for (int y = Math.max(1, caja.minY()); y <= Math.min(Plano.ALTO - 1, caja.maxY()); y++) {
                    int q = p.que(wx - x, y, wz - z, giro);
                    if (q == Plano.NADA) {
                        continue;
                    }
                    m.set(wx, y, wz);
                    if (q == Plano.AIRE) {
                        if (!l.getBlockState(m).isAir()) {
                            l.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
                        }
                        continue;
                    }
                    l.setBlock(m, p.bloque(q, giro), 2);
                    if (p.esEscalon(q)) {
                        // las esquinas de los escalones se acomodan cuando ya están sus vecinos
                        if (escalones == null) {
                            l.getChunk(m).markPosForPostprocessing(m.immutable());
                        } else {
                            escalones.add(m.immutable());
                        }
                    }
                }
            }
        }
        if (escalones != null) {
            for (BlockPos q : escalones) {
                BlockState a = l.getBlockState(q), b = Block.updateFromNeighbourShapes(a, l, q);
                if (a != b) {
                    l.setBlock(q, b, 2);
                }
            }
        }
        if (caja.isInside(new BlockPos(x, Luz.ALTURA, z))) {
            Luz luz = Plat.create(Faros.LUZ.get(), l.getLevel());
            if (luz != null) {
                luz.setPos(x + 0.5, Luz.ALTURA, z + 0.5);
                l.addFreshEntity(luz);
            }
        }
    }
}
