package com.axelismon.client.mixin;

import com.axelismon.client.Estilo;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lo que se le agrega a las ventanas con casillas (inventario, cofres, hornos, mesas...): la entrada suave, el brillo de la casilla bajo
 * el mouse, el logo de Axelis Studio abajo y, en el inventario, la pestaña del dinero. Si un enganche no encaja, simplemente no se usa
 * (defaultRequire = 0): el juego nunca se cae por esto.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class PantallaContenedorMixin extends Screen {
    @Shadow
    protected int leftPos;
    @Shadow
    protected int topPos;
    @Shadow
    protected int imageWidth;
    @Shadow
    protected int imageHeight;
    @Shadow
    protected Slot hoveredSlot;

    @Unique
    private long axelismon$abierta = -1;
    @Unique
    private boolean axelismon$movida;

    protected PantallaContenedorMixin(Component titulo) {
        super(titulo);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void axelismon$alAbrir(CallbackInfo ci) {
        if (axelismon$abierta < 0) {
            axelismon$abierta = Estilo.ahora();
        }
    }

    /** Justo después de oscurecer el fondo y antes de dibujar la ventana: aquí empieza la entrada suave. */
    @Inject(method = "renderBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"))
    private void axelismon$antesDeLaVentana(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        if (!axelismon$movida && Estilo.empezarEntrada(g, (Screen) (Object) this, axelismon$abierta, leftPos, topPos, imageWidth, imageHeight)) {
            axelismon$movida = true;
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void axelismon$despues(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        Estilo.extras(g, (Screen) (Object) this, leftPos, topPos, imageWidth, imageHeight, hoveredSlot);
        if (axelismon$movida) {
            g.pose().popPose();
            axelismon$movida = false;
        }
    }
}
