package com.axelismon.mixin;

import com.axelismon.Config;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** Quita las recetas prohibidas (la máquina de curar) antes de que el juego las lea. */
@Mixin(RecipeManager.class)
public abstract class RecetasMixin {
    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("HEAD"))
    private void axelismon$quitar(Map<ResourceLocation, JsonElement> m, ResourceManager r, ProfilerFiller p, CallbackInfo ci) {
        m.keySet().removeIf(k -> Config.actual.recetasFuera.contains(k.toString()));
    }
}
