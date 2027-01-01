package com.axelismon.client.mixin;

import com.axelismon.client.Estilo;
import com.axelismon.client.Sonidos;
import com.axelismon.client.Temas;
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
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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

    @Inject(method = "render", at = @At("HEAD"))
    private void axelismon$antes(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        Temas.empieza();
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void axelismon$alCerrar(CallbackInfo ci) {
        Sonidos.tocar("cierra", 1f, 0.3f);
    }

    /** Clic en el logo de la esquina: cambia el estilo de las ventanas. */
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void axelismon$clic(double x, double y, int boton, CallbackInfoReturnable<Boolean> cir) {
        if (Estilo.clicEnEstilo((Screen) (Object) this, leftPos, topPos, imageWidth, x, y) || Estilo.clicEnNombre((Screen) (Object) this, x, y)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void axelismon$alAbrir(CallbackInfo ci) {
        if (axelismon$abierta < 0) {
            Estilo.alAbrir();
            Sonidos.tocar("abre", 1f, 0.3f);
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
        Estilo.detras(g, (Screen) (Object) this, leftPos, topPos, imageWidth);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void axelismon$despues(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        com.axelismon.client.RelojCliente.dibujar(g, (Screen) (Object) this, leftPos, topPos, imageWidth, imageHeight);
        Estilo.extras(g, (Screen) (Object) this, leftPos, topPos, imageWidth, imageHeight, hoveredSlot, mx, my);
        Temas.termina();
        if (axelismon$movida) {
            g.pose().popPose();
            axelismon$movida = false;
        }
    }
}
