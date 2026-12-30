package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.Config;
import com.axelismon.SaldoPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** El estilo de Axelis Studio en las ventanas: entrada suave, brillo bajo el mouse, logo abajo y pestaña del dinero. */
public final class Estilo {
    private Estilo() {
    }

    private static final ResourceLocation MONEDA = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/gui/moneda.png");
    private static final long DURA_ENTRADA = 220;
    private static boolean avisado;

    public static long ahora() {
        return Util.getMillis();
    }

    private static boolean propia(Screen s) {
        // el inventario de creativo tiene pestañas arriba y abajo: ahí no se pone nada
        return !(s instanceof CreativeModeInventoryScreen);
    }

    /** Mueve la ventana mientras entra (sube un poco y crece de 96 % a 100 %). Devuelve true si empujó la pila (hay que sacarla). */
    public static boolean empezarEntrada(GuiGraphics g, Screen s, long abierta, int x, int y, int w, int h) {
        if (!avisado) {
            avisado = true;
            Axelismon.LOG.info("[Axelismon] Estilo de ventanas activo");
        }
        if (!Config.actual.animaciones || abierta < 0 || !propia(s)) {
            return false;
        }
        long t = ahora() - abierta;
        if (t >= DURA_ENTRADA) {
            return false;
        }
        float p = Math.max(0f, t / (float) DURA_ENTRADA);
        float e = 1f - (1f - p) * (1f - p) * (1f - p);
        float cx = x + w / 2f;
        float cy = y + h / 2f;
        float esc = 0.96f + 0.04f * e;
        g.pose().pushPose();
        g.pose().translate(cx, cy + (1f - e) * 8f, 0);
        g.pose().scale(esc, esc, 1f);
        g.pose().translate(-cx, -cy, 0);
        return true;
    }

    public static void extras(GuiGraphics g, Screen s, int x, int y, int w, int h, Slot bajoMouse, int mx, int my) {
        if (!propia(s)) {
            return;
        }
        Config c = Config.actual;
        Font font = Minecraft.getInstance().font;
        long t = ahora();
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        if (c.animaciones && bajoMouse != null && bajoMouse.isActive()) {
            // aro de luz alrededor de la casilla (late despacio)
            float pulso = 0.5f + 0.5f * (float) Math.sin(t / 260.0);
            int a = (int) (70 + 60 * pulso);
            int col = (a << 24) | 0xFFE7A0;
            int sx = x + bajoMouse.x - 2;
            int sy = y + bajoMouse.y - 2;
            g.fill(sx, sy, sx + 20, sy + 1, col);
            g.fill(sx, sy + 19, sx + 20, sy + 20, col);
            g.fill(sx, sy + 1, sx + 1, sy + 19, col);
            g.fill(sx + 19, sy + 1, sx + 20, sy + 19, col);
        }
        // en ventanas muy altas (cofre grande con interfaz grande) no cabe: mejor nada que letras cortadas
        if (c.logoEnVentanas && y + h + 15 <= s.height) {
            pestanaAbajo(g, font, x, y, w, h);
        }
        if (c.pestanaDinero && s instanceof InventoryScreen) {
            pestana(g, font, x, y, w);
        }
        esquina(g, s, font, x, y, w, mx, my);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ estilos

    /** La ventana que se ve ahora, si es de las nuestras (se guarda para el clic, que llega fuera del dibujo). */
    private static String abierta;
    private static ItemStack bola;

    /** En el estilo Pokémon, uno vivo se para arriba de la ventana. Va detrás, así parece que se asoma. */
    public static void detras(GuiGraphics g, Screen s, int x, int y, int w) {
        if (!"pokemon".equals(Temas.actual()) || !Config.actual.pokemonEnVentanas || !Temas.hayCobblemon() || !propia(s) || abierta == null || y < 24) {
            return;
        }
        String especie = Temas.pokemonDe(abierta);
        if (especie != null) {
            float px = Math.min(34, (y - 4) * 0.95f);
            PokemonVivo.dibujar(g, "ventana", especie, x + 26, y + 2, px, 28, "STAND", 0, 0);
        }
    }

    public static void alAbrir() {
        abierta = null;
    }

    private static boolean enEsquina(int x, int y, int w, double mx, double my) {
        return mx >= x + w - 18 && mx < x + w - 4 && my >= y + 3 && my < y + 16;
    }

    public static boolean clicEnEstilo(Screen s, int x, int y, int w, double mx, double my) {
        if (abierta == null || !propia(s) || !enEsquina(x, y, w, mx, my)) {
            return false;
        }
        Temas.siguiente();
        Sonidos.tocar("estilo", 1f, 0.6f);
        return true;
    }

    /** El botón de la esquina: en el estilo normal ya está grabado en la ventana; en los otros se dibuja aquí. */
    private static void esquina(GuiGraphics g, Screen s, Font font, int x, int y, int w, int mx, int my) {
        abierta = Temas.ventana();
        if (abierta == null) {
            return;
        }
        String tema = Temas.actual();
        boolean encima = enEsquina(x, y, w, mx, my);
        if (!tema.equals("normal")) {
            if (bola == null) {
                bola = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("cobblemon", "poke_ball")));
            }
            g.pose().pushPose();
            g.pose().translate(x + w - 11, y + 9.5f, 0);
            float k = encima ? 1.15f : 1f;
            g.pose().scale(k, k, 1);
            if (tema.equals("pokemon") && !bola.isEmpty()) {
                g.pose().scale(0.75f, 0.75f, 0.75f);
                g.renderItem(bola, -8, -8);
            } else {
                g.blit(MONEDA, -5, -5, 10, 10, 0, 0, 20, 20, 20, 20);
            }
            g.pose().popPose();
        } else if (encima) {
            g.fill(x + w - 18, y + 4, x + w - 5, y + 15, 0x40B57BFF);
        }
        if (encima) {
            g.renderComponentTooltip(font, List.of(Component.literal("Estilo: " + Temas.bonito(tema)),
                    Component.literal("Clic para cambiarlo").withStyle(ChatFormatting.GRAY)), mx, my);
        }
    }

    /** "AXELIS STUDIO" en una pestaña pegada abajo de la ventana, con los colores de cada estilo. */
    private static void pestanaAbajo(GuiGraphics g, Font font, int x, int y, int w, int h) {
        int[] c = Temas.colores();
        String texto = "AXELIS STUDIO";
        int ancho = 8 + 10 + 4 + font.width(texto) + 8;
        int alto = 17;
        int px = x + (w - ancho) / 2;
        int py = y + h - 3;
        int fondo = c[0];
        int borde = c[1];
        int luz = c[2];
        int sombra = c[3];
        // cuerpo: tapa el borde de abajo de la ventana, así se ve de una sola pieza
        g.fill(px + 1, py, px + ancho - 1, py + alto - 2, fondo);
        g.fill(px + 2, py + alto - 2, px + ancho - 2, py + alto - 1, fondo);
        // contorno con las esquinas de abajo redondeadas
        g.fill(px, py + 2, px + 1, py + alto - 2, borde);
        g.fill(px + ancho - 1, py + 2, px + ancho, py + alto - 2, borde);
        g.fill(px + 1, py + alto - 2, px + 2, py + alto - 1, borde);
        g.fill(px + ancho - 2, py + alto - 2, px + ancho - 1, py + alto - 1, borde);
        g.fill(px + 2, py + alto - 1, px + ancho - 2, py + alto, borde);
        // relieve: luz a la izquierda, sombra a la derecha y abajo
        g.fill(px + 1, py + 1, px + 3, py + alto - 2, luz);
        g.fill(px + ancho - 3, py + 1, px + ancho - 1, py + alto - 2, sombra);
        g.fill(px + 2, py + alto - 3, px + ancho - 2, py + alto - 1, sombra);
        g.blit(MONEDA, px + 8, py + 2, 10, 10, 0, 0, 20, 20, 20, 20);
        g.drawString(font, texto, px + 22, py + 3, c[4], c[4] == 0xFFFFFFFF);
    }

    /** La pestaña con el dinero, pegada arriba a la derecha de la ventana del inventario (como las pestañas de creativo). */
    private static void pestana(GuiGraphics g, Font font, int x, int y, int w) {
        SaldoPayload p = AxelismonClient.saldo();
        if (p == null) {
            return;
        }
        String texto = Config.formatear(p.saldo(), p.nombre(), p.simbolo(), p.formato(), p.miles());
        int ancho = 6 + 10 + 4 + font.width(texto) + 7;
        int alto = 20;
        int px = x + w - ancho - 4;
        int py = y - alto + 3;
        int borde = 0xFF1C1921;
        String tema = Temas.actual();
        boolean morado = tema.equals("morado");
        boolean poke = tema.equals("pokemon");
        int fondo = morado ? 0xFF68449E : poke ? 0xFF52A460 : 0xFFD2CFCB;
        int luz = morado ? 0xFFECBC5C : poke ? 0xFFF6FAEC : 0xFFFCFAF6;
        int sombra = morado ? 0xFF96602A : poke ? 0xFFB2CAB0 : 0xFF5C5660;
        // contorno con esquinas redondeadas arriba
        g.fill(px + 2, py, px + ancho - 2, py + 1, borde);
        g.fill(px + 1, py + 1, px + 2, py + 2, borde);
        g.fill(px + ancho - 2, py + 1, px + ancho - 1, py + 2, borde);
        g.fill(px, py + 2, px + 1, py + alto, borde);
        g.fill(px + ancho - 1, py + 2, px + ancho, py + alto, borde);
        // cuerpo (se funde con la ventana: tapa su borde de arriba)
        g.fill(px + 1, py + 2, px + ancho - 1, py + alto + 1, fondo);
        g.fill(px + 2, py + 1, px + ancho - 2, py + 2, fondo);
        g.fill(px + 2, py + 1, px + ancho - 2, py + 3, luz);
        g.fill(px + 1, py + 2, px + 3, py + alto + 1, luz);
        g.fill(px + ancho - 3, py + 3, px + ancho - 1, py + alto - 1, sombra);
        g.blit(MONEDA, px + 6, py + 6, 10, 10, 0, 0, 20, 20, 20, 20);
        g.drawString(font, texto, px + 20, py + 7, morado || poke ? 0xFFFFFFFF : 0xFF3F3A46, morado || poke);
    }
}
