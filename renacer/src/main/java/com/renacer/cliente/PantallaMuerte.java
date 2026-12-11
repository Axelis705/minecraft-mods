package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.DirtMessageScreen;
import net.minecraft.client.gui.screen.MainMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.Widget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Random;

/**
 * (Cliente) La pantalla de muerte del Renacer (cuando mueres en survival con el mod en el servidor): todo se oscurece, tu alma (tu cara)
 * sale de tu cuerpo y sube entre chispas, y te explica qué pasa ahora. "Continuar como alma" te deja como alma; también puedes salir al
 * menú.
 */
public class PantallaMuerte extends Screen {
    private final ITextComponent causa;
    private final double x, y, z;
    private int ticks;
    private Button alma, salir;

    public PantallaMuerte(ITextComponent causa) {
        super(new TranslationTextComponent("renacer.muerte.titulo"));
        this.causa = causa;
        Minecraft mc = Minecraft.getInstance();
        this.x = mc.player == null ? 0 : mc.player.getX();
        this.y = mc.player == null ? 0 : mc.player.getY();
        this.z = mc.player == null ? 0 : mc.player.getZ();
    }

    /** La causa de la muerte que trae la pantalla de muerte de siempre (su primer texto fijo). */
    public static ITextComponent causa(DeathScreen d) {
        try {
            for (Field f : DeathScreen.class.getDeclaredFields()) {
                if (ITextComponent.class.isAssignableFrom(f.getType()) && Modifier.isFinal(f.getModifiers()) && !Modifier.isStatic(f.getModifiers())) {
                    f.setAccessible(true);
                    Object o = f.get(d);
                    if (o instanceof ITextComponent) {
                        return (ITextComponent) o;
                    }
                }
            }
        } catch (Exception ignorada) {
            // sin causa: no pasa nada
        }
        return StringTextComponent.EMPTY;
    }

    @Override
    protected void init() {
        int bx = width / 2 - 100;
        int by = height - 62;
        alma = addButton(new Button(bx, by, 200, 20, new TranslationTextComponent("renacer.muerte.boton"), b -> continuar()));
        salir = addButton(new Button(bx, by + 24, 200, 20, new TranslationTextComponent("deathScreen.titleScreen"), b -> preguntarSalir()));
        for (Widget w : buttons) {
            w.active = ticks >= 20;
        }
    }

    private void continuar() {
        if (minecraft.player != null) {
            minecraft.player.respawn();
        }
        minecraft.setScreen(null);
    }

    private void preguntarSalir() {
        minecraft.setScreen(new ConfirmScreen(si -> {
            if (si) {
                if (minecraft.level != null) {
                    minecraft.level.disconnect();
                }
                minecraft.clearLevel(new DirtMessageScreen(new TranslationTextComponent("menu.savingLevel")));
                minecraft.setScreen(new MainMenuScreen());
            } else {
                minecraft.setScreen(this);
            }
        }, new TranslationTextComponent("deathScreen.quit.confirm"), StringTextComponent.EMPTY, new TranslationTextComponent("deathScreen.titleScreen"),
                new TranslationTextComponent("deathScreen.respawn")));
    }

    @Override
    public void tick() {
        ticks++;
        if (ticks == 20) {
            for (Widget w : buttons) {
                w.active = true;
            }
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(MatrixStack ms, int mx, int my, float parcial) {
        float t = ticks + parcial;
        float entra = MathHelper.clamp(t / 30F, 0, 1);
        // fondo: rojo oscuro arriba que se vuelve azul de alma abajo, y se oscurece al entrar
        int a1 = (int) (entra * 0xE8), a2 = (int) (entra * 0xF4);
        fillGradient(ms, 0, 0, width, height, (a1 << 24) | 0x2A0508, (a2 << 24) | 0x05101E);
        // viñeta
        fillGradient(ms, 0, 0, width, height / 5, (int) (entra * 0x90) << 24, 0);
        fillGradient(ms, 0, height - height / 5, width, height, 0, (int) (entra * 0xA0) << 24);
        chispas(ms, t);
        alma(ms, t);
        // los textos
        int cx = width / 2;
        float aparece = MathHelper.clamp((t - 8) / 20F, 0, 1);
        int alfa = Math.max(4, (int) (aparece * 255)) << 24;
        ms.pushPose();
        ms.translate(cx, height * 0.13F, 0);
        ms.scale(1.8F, 1.8F, 1.8F);
        drawCenteredString(ms, font, title.copy().withStyle(TextFormatting.BOLD), 0, 0, 0xFF5050 | alfa);
        ms.popPose();
        if (causa != null && !causa.getString().isEmpty()) {
            drawCenteredString(ms, font, causa, cx, (int) (height * 0.13F) + 26, 0xE0C8C8 | alfa);
        }
        float abajo = MathHelper.clamp((t - 30) / 20F, 0, 1);
        int alfa2 = Math.max(4, (int) (abajo * 255)) << 24;
        int ty = height - 120;
        drawCenteredString(ms, font, new TranslationTextComponent("renacer.muerte.alma").withStyle(TextFormatting.ITALIC), cx, ty, 0x9FE8FF | alfa2);
        drawCenteredString(ms, font, new TranslationTextComponent("renacer.muerte.linea1"), cx, ty + 14, 0xD0D0D0 | alfa2);
        drawCenteredString(ms, font, new TranslationTextComponent("renacer.muerte.linea2"), cx, ty + 26, 0xD0D0D0 | alfa2);
        drawCenteredString(ms, font, new TranslationTextComponent("renacer.muerte.donde", (int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)), cx,
                ty + 40, 0x7FA0B0 | alfa2);
        super.render(ms, mx, my, parcial);
    }

    /** Tu cara (de tu piel) que sube despacio, brillando, y se vuelve azul de alma. */
    private void alma(MatrixStack ms, float t) {
        Minecraft mc = minecraft;
        if (mc.player == null) {
            return;
        }
        ResourceLocation piel = Pieles.piel(mc.player.getUUID(), mc.player.getScoreboardName(), "");
        float sube = 1 - (float) Math.pow(1 - MathHelper.clamp(t / 70F, 0, 1), 3);
        int tam = 40;
        int px = width / 2 - tam / 2;
        int py = (int) (height * 0.52F - sube * height * 0.14F + MathHelper.sin(t * 0.08F) * 3);
        float azul = MathHelper.clamp((t - 20) / 50F, 0, 1);
        // el halo
        for (int i = 4; i >= 1; i--) {
            int r = tam / 2 + i * 7 + (int) (MathHelper.sin(t * 0.1F + i) * 2);
            int a = (int) ((0.10F + 0.05F * (4 - i)) * 255 * sube) << 24;
            fill(ms, width / 2 - r, py + tam / 2 - r, width / 2 + r, py + tam / 2 + r, a | 0x40C8FF);
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        mc.getTextureManager().bind(piel);
        float alfa = 0.35F + 0.55F * sube;
        RenderSystem.color4f(1 - 0.45F * azul, 1 - 0.1F * azul, 1, alfa);
        blit(ms, px, py, tam, tam, 8, 8, 8, 8, 64, 64);
        blit(ms, px, py, tam, tam, 40, 8, 8, 8, 64, 64);
        RenderSystem.color4f(1, 1, 1, 1);
        RenderSystem.disableBlend();
        // el hilo que lo une a su cuerpo, que se corta
        float hilo = 1 - MathHelper.clamp((t - 40) / 25F, 0, 1);
        if (hilo > 0) {
            int a = (int) (hilo * 160) << 24;
            fill(ms, width / 2 - 1, py + tam, width / 2 + 1, (int) (height * 0.62F), a | 0x9FE8FF);
        }
    }

    /** Chispas de alma que suben por toda la pantalla. */
    private void chispas(MatrixStack ms, float t) {
        Random r = new Random(77);
        for (int i = 0; i < 60; i++) {
            float vel = 0.4F + r.nextFloat() * 0.9F;
            float x0 = r.nextFloat() * width;
            float y = height - ((t * vel + r.nextFloat() * height) % (height + 20));
            float x = x0 + MathHelper.sin(t * 0.05F + i) * 8;
            float f = MathHelper.clamp(t / 40F, 0, 1) * (0.3F + 0.7F * r.nextFloat()) * MathHelper.clamp(y / height * 2, 0, 1);
            int a = (int) (f * 200) << 24;
            int s = r.nextInt(3) == 0 ? 2 : 1;
            fill(ms, (int) x, (int) y, (int) x + s, (int) y + s, a | (r.nextBoolean() ? 0x9FE8FF : 0x5FB0FF));
        }
    }
}
