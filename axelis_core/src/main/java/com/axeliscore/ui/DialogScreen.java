package com.axeliscore.ui;

import com.axeliscore.net.CoreNet;
import com.axeliscore.net.Txt;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.G;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * Ventana de diálogo: retrato (la cara de la piel de quien habla, con su sombrero), nombre, texto que se escribe solo (clic para
 * verlo completo) y respuestas cuando termina. La abre el servidor con {@link Dialogs#show}.
 */
public class DialogScreen extends UiScreen {
    private final CoreNet.DialogMsg msg;
    private final Component speaker, text;
    private final List<Component> options = new ArrayList<>();
    private final ResourceLocation skin;
    private boolean replied, skip;
    private int lastShown;

    public DialogScreen(CoreNet.DialogMsg m) {
        super(Txt.unpack(m.speaker()), 300, 128, m.theme() == Dialogs.THEME_AXELIS ? Theme.AXELIS : m.theme() == Dialogs.THEME_NOCHE ? Theme.NOCHE
                : m.theme() == Dialogs.THEME_MAR ? Theme.MAR : Theme.PERGAMINO);
        this.msg = m;
        if (theme.axelis) {
            // la franja dibuja lo suyo: sin cabecera con logo y sin velo sobre el mundo
            cabecera = 0;
            velo = false;
        }
        this.speaker = Txt.unpack(m.speaker());
        this.text = Txt.unpack(m.text());
        for (String o : m.options()) {
            options.add(Txt.unpack(o));
        }
        if (options.isEmpty()) {
            options.add(Component.translatable("axelis_core.dialog.seguir"));
        }
        this.skin = m.skin().isEmpty() ? null : Ids.parse(m.skin());
    }

    public static void open(CoreNet.DialogMsg m) {
        com.axeliscore.plat.client.Screens.open(new DialogScreen(m));
    }

    /** Estilo Axelis: una franja abajo, tan alta como pida el texto. */
    @Override
    protected void colocar() {
        if (!theme.axelis) {
            super.colocar();
            return;
        }
        pw = Math.min(380, width - 32);
        int ancho = pw - (skin != null ? 64 : 14) - 14;
        int lineas = Math.max(2, Ui.font().split(Axelis.fina(text), ancho).size());
        ph = Math.min(height - 60, 30 + lineas * 10 + 30);
        px = (width - pw) / 2;
        py = height - ph - 30;
    }

    private int textX() {
        return px + (skin != null ? 64 : 12);
    }

    private int shown() {
        int total = text.getString().length();
        return skip ? total : Math.min(total, (int) Math.max(0, (openTime() - 0.25F) * 45));
    }

    private boolean done() {
        return shown() >= text.getString().length();
    }

    @Override
    protected void build() {
        if (theme.axelis) {
            // respuestas pegadas a la derecha, la primera resaltada
            int x = px + pw - 12;
            for (int i = options.size() - 1; i >= 0; i--) {
                final int k = i;
                String txt = (options.size() > 1 ? (i + 1) + "  " : "") + options.get(i).getString();
                int bw = Math.max(54, Axelis.ancho(txt) + 22);
                x -= bw;
                Button b = add(new Button(x, py + ph - 24, bw, 16, txt, () -> choose(k)));
                if (i == 0) {
                    b.principal();
                }
                b.visible = false;
                x -= 5;
            }
            return;
        }
        int n = options.size();
        int bw = Math.min(120, (pw - 24 - (n - 1) * 6) / n);
        int total = n * bw + (n - 1) * 6;
        for (int i = 0; i < n; i++) {
            final int k = i;
            Button b = add(new Button(px + (pw - total) / 2 + i * (bw + 6), py + ph - 26, bw, 18, options.get(i).getString(), () -> choose(k)));
            b.visible = false;
        }
    }

    private void choose(int k) {
        if (!replied) {
            replied = true;
            CoreNet.NET.toServer(new CoreNet.ReplyMsg(msg.id(), k));
        }
        onClose();
    }

    @Override
    public void onClose() {
        if (!replied) {
            replied = true;
            CoreNet.NET.toServer(new CoreNet.ReplyMsg(msg.id(), -1));
        }
        super.onClose();
    }

    /** La franja del estilo Axelis: retrato en un hueco, nombre en Negra con su guía, texto y un diamante que late para seguir. */
    private void axelis(G g) {
        float op = Math.min(1F, openTime() / 0.15F);
        int tx = textX();
        if (skin != null) {
            Axelis.hueco(g, px + 9, py + 9, 46, 46, op);
            g.blit(skin, px + 12, py + 12, 40, 40, 8, 8, 8, 8, 64, 64);
            g.blit(skin, px + 12, py + 12, 40, 40, 40, 8, 8, 8, 64, 64);
            if (!done() && ((int) (openTime() * 8)) % 2 == 0) {
                g.blit(skin, px + 12, py + 12, 40, 40, 24, 0, 8, 8, 64, 64);
            }
        }
        Axelis.diamante(g, tx + 3, py + 13, 2, Axelis.ORO, op);
        Axelis.negra(g, speaker.getString(), tx + 10, py + 8, Ui.alpha(Axelis.ORO, op));
        Axelis.guia(g, tx, px + pw - 12, py + 22, op * 0.7F, false);
        String s = text.getString();
        int n = shown();
        if (n > lastShown && n % 3 == 0 && n < s.length()) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 2.0F, 0.08F));
        }
        lastShown = n;
        Ui.text(g, s.substring(0, n), tx, py + 28, px + pw - tx - 14, theme.text, 10);
        if (!done()) {
            float late = 0.5F + 0.5F * (float) Math.sin(openTime() * 6);
            Axelis.diamante(g, px + pw - 16, py + ph - 14 + Math.round(late), 3, Axelis.ORO, 0.5F + 0.5F * late);
        }
        for (Widget w : widgets) {
            w.visible = done();
        }
    }

    /** Espacio o Enter: ver todo el texto o seguir (si solo hay una respuesta). 1, 2, 3...: responder. */
    @Override
    protected boolean onKey(int key, int scan, int mods) {
        if (theme.axelis) {
            if (key == 32 || key == 257 || key == 335) {
                if (!done()) {
                    skip = true;
                } else if (options.size() == 1) {
                    choose(0);
                }
                return true;
            }
            if (done() && key >= 49 && key < 49 + Math.min(9, options.size())) {
                choose(key - 49);
                return true;
            }
        }
        return super.onKey(key, scan, mods);
    }

    @Override
    protected void content(G g, int mx, int my, float pt) {
        if (theme.axelis) {
            axelis(g);
            return;
        }
        if (skin != null) {
            Ui.inset(g, px + 10, py + 22, 46, 46, theme);
            g.blit(skin, px + 13, py + 25, 40, 40, 8, 8, 8, 8, 64, 64);
            g.blit(skin, px + 13, py + 25, 40, 40, 40, 8, 8, 8, 64, 64);
            // la boca se mueve mientras escribe
            if (!done() && ((int) (openTime() * 8)) % 2 == 0) {
                g.blit(skin, px + 13, py + 25, 40, 40, 24, 0, 8, 8, 64, 64);
            }
        }
        String s = text.getString();
        int n = shown();
        if (n > lastShown && n % 3 == 0 && n < s.length()) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 2.0F, 0.08F));
        }
        lastShown = n;
        Ui.text(g, s.substring(0, n), textX(), py + 24, px + pw - textX() - 12, theme.text, 10);
        if (!done() && ((int) (openTime() * 3)) % 2 == 0) {
            g.drawString(Ui.font(), "▼", px + pw - 18, py + ph - 20, theme.accent, false);
        }
        for (Widget w : widgets) {
            w.visible = done();
        }
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        if (!done()) {
            skip = true;
            return true;
        }
        return super.onClick(x, y, b);
    }
}
