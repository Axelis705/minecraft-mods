package com.celular.client;

import com.celular.plat.client.G;
import net.minecraft.client.Minecraft;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * La letra del celular (Inter, de licencia libre) con la misma forma de usarse que la de Minecraft: mide y parte los renglones con sus
 * propios anchos, y {@link G#drawString} la reconoce y la dibuja con {@link Nitido}. Nunca se le pasa a los dibujos de Minecraft.
 */
public final class Letra extends Font {
    private static Letra una;
    private final StringSplitter partir = new StringSplitter(Nitido::ancho);

    private Letra() {
        //#if MC >= 26.1
        //$$ super(null);
        //#else
        super(rl -> null, false);
        //#endif
    }

    /** La letra del celular, o la de Minecraft si no se pudo cargar. */
    public static Font get() {
        if (!Nitido.hayLetra()) {
            return Minecraft.getInstance().font;
        }
        if (una == null) {
            una = new Letra();
        }
        return una;
    }

    public int dibujar(G g, FormattedCharSequence s, int x, int y, int color, boolean shadow) {
        return Nitido.texto(g, s, x, y, color, shadow);
    }

    public int dibujar(G g, String s, int x, int y, int color, boolean shadow) {
        return Nitido.texto(g, s, x, y, color, shadow);
    }

    // (sin @Override: si una versión de Minecraft quita alguno, sigue compilando)

    public int width(String s) {
        return Mth.ceil(partir.stringWidth(s));
    }

    public int width(FormattedText s) {
        return Mth.ceil(partir.stringWidth(s));
    }

    public int width(FormattedCharSequence s) {
        return Mth.ceil(partir.stringWidth(s));
    }

    public String plainSubstrByWidth(String s, int w, boolean cola) {
        return cola ? partir.plainTailByWidth(s, w, Style.EMPTY) : partir.plainHeadByWidth(s, w, Style.EMPTY);
    }

    public String plainSubstrByWidth(String s, int w) {
        return partir.plainHeadByWidth(s, w, Style.EMPTY);
    }

    public FormattedText substrByWidth(FormattedText s, int w) {
        return partir.headByWidth(s, w, Style.EMPTY);
    }

    public int wordWrapHeight(String s, int w) {
        return 9 * partir.splitLines(s, w, Style.EMPTY).size();
    }

    public int wordWrapHeight(FormattedText s, int w) {
        return 9 * partir.splitLines(s, w, Style.EMPTY).size();
    }

    public List<FormattedCharSequence> split(FormattedText s, int w) {
        return Language.getInstance().getVisualOrder(partir.splitLines(s, w, Style.EMPTY));
    }

    public StringSplitter getSplitter() {
        return partir;
    }
}
