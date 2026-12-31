package com.celular.fab.mixin.client;

import com.celular.fab.Luz;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.renderer.block.model.BlockElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Type;

/** Lee del modelo qué piezas brillan solas. */
@Mixin(targets = "net.minecraft.client.renderer.block.model.BlockElement$Deserializer")
public abstract class BlockElementDeserializerMixin {
    @Inject(method = "deserialize(Lcom/google/gson/JsonElement;Ljava/lang/reflect/Type;Lcom/google/gson/JsonDeserializationContext;)"
            + "Lnet/minecraft/client/renderer/block/model/BlockElement;", at = @At("RETURN"))
    private void celular$leer(JsonElement j, Type t, JsonDeserializationContext c, CallbackInfoReturnable<BlockElement> ci) {
        if (j instanceof JsonObject o && o.get("forge_data") instanceof JsonObject d && d.has("block_light")) {
            int cielo = d.has("sky_light") ? d.get("sky_light").getAsInt() : 0;
            ((Luz) ci.getReturnValue()).celular$luz(d.get("block_light").getAsInt() << 4 | cielo << 20);
        }
    }
}
