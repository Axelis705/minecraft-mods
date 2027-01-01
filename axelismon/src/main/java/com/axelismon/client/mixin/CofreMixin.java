package com.axelismon.client.mixin;

import com.axelismon.Axelismon;
import com.axelismon.serie.Lugares;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Los cofres de las ruinas tienen su propio dibujo: piedra con musgo, herrajes de oro y una gema. */
@Mixin(Sheets.class)
public abstract class CofreMixin {
    @Unique
    private static final Material AXELISMON$RUINA = new Material(Sheets.CHEST_SHEET, ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "entity/chest/ruina"));

    @Inject(method = "chooseMaterial(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/level/block/state/properties/ChestType;Z)Lnet/minecraft/client/resources/model/Material;",
            at = @At("HEAD"), cancellable = true)
    private static void axelismon$ruina(BlockEntity b, ChestType t, boolean navidad, CallbackInfoReturnable<Material> cir) {
        if (t == ChestType.SINGLE && b.getLevel() != null && b.getLevel().dimension() == Level.OVERWORLD && Lugares.cofre(b.getBlockPos())) {
            cir.setReturnValue(AXELISMON$RUINA);
        }
    }
}
