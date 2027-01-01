package com.axelismon.mixin;

import com.axelismon.Orilla;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

/** Más allá del mapa de la isla solo hay mar, igual al de su orilla (fondo de grava en 47 y agua hasta 62): nada de montañas ni aldeas asomándose. */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class MarMixin {
    @Inject(method = "createBiomes", at = @At("HEAD"), cancellable = true)
    private void axelismon$biomas(RandomState r, Blender b, StructureManager s, ChunkAccess c, CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cir) {
        if (Orilla.mar(this, c.getPos())) {
            for (Holder<Biome> h : ((ChunkGenerator) (Object) this).getBiomeSource().possibleBiomes()) {
                if (h.is(Biomes.DEEP_OCEAN)) {
                    c.fillBiomesFromNoise((x, y, z, q) -> h, r.sampler());
                    cir.setReturnValue(CompletableFuture.completedFuture(c));
                    return;
                }
            }
        }
    }

    @Inject(method = "fillFromNoise", at = @At("HEAD"), cancellable = true)
    private void axelismon$mar(Blender b, RandomState r, StructureManager s, ChunkAccess c, CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cir) {
        if (!Orilla.mar(this, c.getPos())) {
            return;
        }
        int min = c.getMinBuildHeight();
        Heightmap fondo = c.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap arriba = c.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        for (int y = min; y < 63; y++) {
            BlockState q = (y < min + 3 ? Blocks.BEDROCK : y < 0 ? Blocks.DEEPSLATE : y < 44 ? Blocks.STONE : y < 48 ? Blocks.GRAVEL : Blocks.WATER).defaultBlockState();
            LevelChunkSection e = c.getSection(c.getSectionIndex(y));
            for (int i = 0; i < 256; i++) {
                e.setBlockState(i & 15, y & 15, i >> 4, q, false);
                if (y == 47 || y == 62) {
                    fondo.update(i & 15, y, i >> 4, q);
                    arriba.update(i & 15, y, i >> 4, q);
                }
            }
        }
        cir.setReturnValue(CompletableFuture.completedFuture(c));
    }

    @Inject(method = "buildSurface(Lnet/minecraft/server/level/WorldGenRegion;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/chunk/ChunkAccess;)V",
            at = @At("HEAD"), cancellable = true)
    private void axelismon$superficie(WorldGenRegion w, StructureManager s, RandomState r, ChunkAccess c, CallbackInfo ci) {
        if (Orilla.mar(this, c.getPos())) {
            ci.cancel();
        }
    }

    @Inject(method = "applyCarvers", at = @At("HEAD"), cancellable = true)
    private void axelismon$cuevas(WorldGenRegion w, long l, RandomState r, BiomeManager b, StructureManager s, ChunkAccess c, GenerationStep.Carving g, CallbackInfo ci) {
        if (Orilla.mar(this, c.getPos())) {
            ci.cancel();
        }
    }
}
