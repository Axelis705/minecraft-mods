package com.axelismon.mixin;

import com.axelismon.Axelismon;
import com.axelismon.serie.Crafteos;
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

/** Quita las recetas prohibidas (ver serie/Crafteos) antes de que el juego las lea. */
@Mixin(RecipeManager.class)
public abstract class RecetasMixin {
    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("HEAD"))
    private void axelismon$quitar(Map<ResourceLocation, JsonElement> m, ResourceManager r, ProfilerFiller p, CallbackInfo ci) {
        int antes = m.size();
        m.entrySet().removeIf(e -> Crafteos.fuera(e.getKey(), e.getValue()));
        Axelismon.LOG.info("[Axelismon] Recetas que no existen aquí: {}", antes - m.size());
    }
}
