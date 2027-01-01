package com.axelismon.compat.mixin;

import com.axelismon.compat.CobblemonNiveles;
import com.axelismon.serie.Serie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** La luna de sangre de Fai's Mythical Monstrosities saca Pokémon de nivel 34 a 88: aquí también respetan el nivel del día. */
@Pseudo
@Mixin(targets = "net.fai.mythicalmonstrosities.spawn.ModSpawnUtil", remap = false)
public abstract class LunaMixin {
    @Inject(method = "spawnPokemonEntity", at = @At("RETURN"), cancellable = true, remap = false)
    private static void axelismon$nivel(CallbackInfoReturnable<Object> cir) {
        int max = Serie.maximoSalvaje();
        if (max > 0 && cir.getReturnValue() instanceof com.cobblemon.mod.common.entity.pokemon.PokemonEntity e && !CobblemonNiveles.ajustar(e, max)) {
            e.discard();
            cir.setReturnValue(null);
        }
    }
}
