package com.axelismon.mixin;

import com.axelismon.Orilla;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** En el mar de afuera no hay adornos ni construcciones del juego. */
@Mixin(ChunkGenerator.class)
public abstract class MarSinNadaMixin {
    @Inject(method = "applyBiomeDecoration", at = @At("HEAD"), cancellable = true)
    private void axelismon$adornos(WorldGenLevel w, ChunkAccess c, StructureManager s, CallbackInfo ci) {
        if (Orilla.mar(this, c.getPos())) {
            ci.cancel();
        }
    }

    @Inject(method = "createStructures", at = @At("HEAD"), cancellable = true)
    private void axelismon$construcciones(RegistryAccess a, ChunkGeneratorStructureState e, StructureManager s, ChunkAccess c, StructureTemplateManager t, CallbackInfo ci) {
        if (Orilla.mar(this, c.getPos())) {
            ci.cancel();
        }
    }
}
