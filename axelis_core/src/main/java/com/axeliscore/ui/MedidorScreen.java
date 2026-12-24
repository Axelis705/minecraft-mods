package com.axeliscore.ui;

import com.axeliscore.AxelisCore;
import com.axeliscore.plat.client.G;
import com.axeliscore.rendimiento.client.Medidor;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/** (Cliente) El resultado de {@link Medidor}: cuánto de cada cuadro se lleva cada mod, del que más gasta al que menos. */
public class MedidorScreen extends UiScreen {
    public static final String ID = AxelisCore.MODID + ":medidor";
    private static final int FILAS = 10;

    public MedidorScreen() {
        super(Component.translatable("axelis_core.medidor.titulo"), 330, 214, Theme.AXELIS);
    }

    @Override
    protected void build() {
        add(new Button(px + 12, py + ph - 26, pw - 24, 18, Component.translatable("axelis_core.medidor.otra").getString(), MedidorScreen::empezar));
    }

    /** Cierra la ventana (hay que ver el mundo para medirlo), mide y vuelve a abrirse con el resultado. */
    public static void empezar() {
        com.axeliscore.plat.client.Screens.open(null);
        Toasts.addAxelis(net.minecraft.world.item.Items.CLOCK, Component.translatable("axelis_core.medidor.boton"),
                Component.translatable("axelis_core.medidor.midiendo"), 0);
        Medidor.medir(10, () -> ScreenRegistry.open(ID));
    }

    @Override
    protected void content(G g, int mx, int my, float pt) {
        List<Medidor.Parte> r = Medidor.resultado;
        int x = px + 12, y = py + 28, w = pw - 24;
        if (r == null) {
            return;
        }
        g.drawString(Ui.font(), Component.translatable("axelis_core.medidor.fps", String.format(Locale.ROOT, "%.0f", Medidor.fps)).getString(), x, y, theme.text, false);
        y += 14;
        double mayor = r.isEmpty() ? 1 : Math.max(0.0001, r.get(0).ms());
        for (int i = 0; i < Math.min(FILAS, r.size()); i++) {
            Medidor.Parte p = r.get(i);
            boolean mod = !p.nombre().startsWith("*");
            int fy = y + i * 13;
            g.fill(x, fy, x + (int) Math.max(1, w * p.ms() / mayor), fy + 11, Ui.alpha(theme.accent, mod ? 0.45F : 0.16F));
            g.drawString(Ui.font(), Medidor.nombre(p.nombre()), x + 4, fy + 2, mod ? theme.text : theme.textDim, false);
            String n = String.format(Locale.ROOT, "%.2f ms · %.0f%%", p.ms(), p.parte() * 100);
            g.drawString(Ui.font(), n, x + w - 4 - Ui.font().width(n), fy + 2, theme.text, false);
        }
    }
}
