package com.axeliscocktails.client;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.bebida.Ingredientes;
import com.axeliscocktails.bebida.Licor;
import com.axeliscocktails.bebida.Tragos;
import com.axeliscocktails.cultivo.Cultivo;
import com.axeliscocktails.item.TragoItem;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.CardGrid;
import com.axeliscore.ui.InfoCard;
import com.axeliscore.ui.ListView;
import com.axeliscore.ui.Rareza;
import com.axeliscore.ui.Tabs;
import com.axeliscore.ui.Theme;
import com.axeliscore.ui.Ui;
import com.axeliscore.ui.UiScreen;
import com.axeliscore.ui.client.Cards;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * (Cliente) El recetario del bartender. Cuatro pestañas:
 * <ul>
 *     <li>Cócteles: todos, con palomita en los que ya preparaste; al elegir uno, su receta con dibujos (qué lleva y cuánto, en qué copa).</li>
 *     <li>Licores: cada botella y cómo se consigue (tina, barril, alambique, añejado).</li>
 *     <li>Cultivos: dónde salen las semillas, dónde se plantan y qué dan.</li>
 *     <li>Cómo se hace: la guía paso a paso (vendimia, pisar, barril, alambique, la barra, el show, brindis y borrachera).</li>
 * </ul>
 */
public class RecetarioScreen extends UiScreen {
    private static final String M = Cocktails.MODID;
    private static final String[] GUIA = {"vendimia", "poda", "tina", "barril", "cerveza", "alambique", "anejar", "licores", "barra", "flair",
            "brindis", "borrachera", "muebles"};
    private int tab;
    private Tragos.Trago elegido;

    public RecetarioScreen() {
        super(Component.translatable(M + ".recetario.titulo"), 404, 236, Theme.MADERA);
    }

    /** Para las pruebas: abre una pestaña y elige un cóctel. */
    public void pestana(int i, String coctel) {
        tab = i;
        elegido = coctel == null ? null : Tragos.get(coctel);
        init();
    }

    private static CompoundTag datos() {
        return ClientData.player(M);
    }

    static boolean preparado(String id) {
        return Nbt.b(Nbt.c(datos(), "preparados"), id);
    }

    @Override
    protected void build() {
        Tabs t = add(new Tabs(px + 12, py + 34, pw - 24, 16, i -> {
            tab = i;
            rebuild();
        }, Component.translatable(M + ".recetario.cocteles").getString(), Component.translatable(M + ".recetario.licores").getString(),
                Component.translatable(M + ".recetario.cultivos").getString(), Component.translatable(M + ".recetario.guia").getString()));
        t.active = tab;
        rebuild();
    }

    private void rebuild() {
        widgets.removeIf(w -> !(w instanceof Tabs));
        int x = px + 12, y = py + 56, h = ph - 66;
        if (tab == 0) {
            CardGrid<Tragos.Trago> grid = add(new CardGrid<>(x, y, 186, h, 30, 34, 3, (g, tr, cx, cy, cw, ch, hov, sel, th) -> {
                ItemStack st = ModRegistry.stack(tr.id());
                boolean hecho = preparado(tr.id());
                CardGrid.slot(g, cx, cy, cw, ch, null, null, hecho ? Rareza.RARO : null, false, hov, sel || tr == elegido, th);
                g.push();
                g.translate(cx + cw / 2F - 12, cy + 3, 0);
                g.scale(1.5F, 1.5F, 1);
                g.renderItem(st, 0, 0);
                g.pop();
                if (hecho) {
                    g.drawString(Ui.font(), "✔", cx + cw - 8, cy + ch - 10, 0xFF8EF08A, true);
                }
                if (tr.sinAlcohol()) {
                    g.drawString(Ui.font(), "0%", cx + 2, cy + ch - 10, 0xFF9CD8FF, true);
                }
            }, tr -> ((TragoItem) ModRegistry.item(tr.id())).card(ModRegistry.stack(tr.id()), true), tr -> elegido = tr));
            grid.items.addAll(Tragos.cocteles());
        } else if (tab == 1) {
            ListView<Licor> l = add(new ListView<>(x, y, pw - 24, h, 22, (g, li, rx, ry, rw, rh, sel, hov, th) -> {
                ItemStack st = ModRegistry.stack(li.itemId());
                g.renderItem(st, rx + 2, ry + 3);
                g.drawString(Ui.font(), st.getHoverName().getString(), rx + 24, ry + 3, 0xFFFFE6A0, false);
                String c = Component.translatable(M + ".recetario.como." + li.id).getString();
                g.drawString(Ui.font(), Ui.fit(c, rw - 28), rx + 24, ry + 12, th.textDim, false);
            }, null));
            l.cards = li -> new InfoCard(ModRegistry.stack(li.itemId()).getHoverName()).icon(ModRegistry.stack(li.itemId())).color(li.color | 0xFF000000)
                    .text(Component.translatable(M + ".recetario.como." + li.id)).divider()
                    .text(Component.translatable("item." + M + "." + li.itemId() + ".desc"), 0xFFB8B0A0);
            for (Licor li : Licor.values()) {
                if (li.tipo == Licor.Tipo.LICOR) {
                    l.items.add(li);
                }
            }
        } else if (tab == 2) {
            ListView<Cultivo> l = add(new ListView<>(x, y, pw - 24, h, 22, (g, c, rx, ry, rw, rh, sel, hov, th) -> {
                ItemStack fruto = ModRegistry.stack(c.fruto), semilla = ModRegistry.stack(c.semilla);
                g.renderItem(fruto, rx + 2, ry + 3);
                g.drawString(Ui.font(), fruto.getHoverName().getString(), rx + 24, ry + 3, 0xFFB8F0A0, false);
                String s = Component.translatable(M + ".recetario.semilla." + c.name().toLowerCase(java.util.Locale.ROOT)).getString();
                g.drawString(Ui.font(), Ui.fit(s, rw - 46), rx + 24, ry + 12, th.textDim, false);
                g.renderItem(semilla, rx + rw - 20, ry + 3);
            }, null));
            l.cards = c -> new InfoCard(ModRegistry.stack(c.fruto).getHoverName()).icon(ModRegistry.stack(c.semilla)).color(0xFF7FD36A)
                    .pair(Component.translatable(M + ".recetario.semilla"), ModRegistry.stack(c.semilla).getHoverName())
                    .text(Component.translatable(M + ".recetario.semilla." + c.name().toLowerCase(java.util.Locale.ROOT)))
                    .text(Component.translatable(M + ".plantar." + c.tipo.name().toLowerCase(java.util.Locale.ROOT)), 0xFFB8B0A0);
            for (Cultivo c : Cultivo.values()) {
                l.items.add(c);
            }
        } else {
            ListView<String> l = add(new ListView<>(x, y, pw - 24, h, 24, (g, k, rx, ry, rw, rh, sel, hov, th) -> {
                g.drawString(Ui.font(), Component.translatable(M + ".guia." + k).getString(), rx + 4, ry + 3, 0xFFFFD98A, false);
                String s = Component.translatable(M + ".guia." + k + ".texto").getString();
                g.drawString(Ui.font(), Ui.fit(s, rw - 8), rx + 4, ry + 13, th.textDim, false);
            }, null));
            l.cards = k -> new InfoCard(Component.translatable(M + ".guia." + k)).width(220).color(0xFFE8B84A)
                    .text(Component.translatable(M + ".guia." + k + ".texto"));
            for (String k : GUIA) {
                l.items.add(k);
            }
        }
    }

    @Override
    protected void content(G g, int mx, int my, float pt) {
        int x = px + 12, y = py + 20;
        int hechos = 0, total = Tragos.cocteles().size();
        for (Tragos.Trago t : Tragos.cocteles()) {
            hechos += preparado(t.id()) ? 1 : 0;
        }
        String a = Component.translatable(M + ".recetario.progreso", hechos, total).getString();
        g.drawString(Ui.font(), a, x, y, theme.text, false);
        Ui.bar(g, x + Ui.font().width(a) + 6, y + 1, 110, 6, hechos / (float) Math.max(1, total), 0xFFFFC14D, 0xFFB86A10, time);
        int rec = Nbt.i(datos(), "flair_record");
        if (rec > 0) {
            String r = Component.translatable(M + ".recetario.record", rec).getString();
            g.drawString(Ui.font(), r, px + pw - 12 - Ui.font().width(r), y, 0xFF7FE8FF, false);
        }
        if (tab != 0) {
            return;
        }
        int ox = px + 12 + 186 + 8, w = pw - 24 - 186 - 8, oy = py + 56;
        if (elegido == null) {
            Ui.text(g, Component.translatable(M + ".recetario.elige").getString(), ox + 4, oy + 6, w - 8, theme.textDim, 10);
            return;
        }
        pagina(g, elegido, ox, oy, w);
    }

    /** La receta dibujada: bebida grande, copa, ingredientes con sus dibujos y cantidad, y qué hace. */
    private void pagina(G g, Tragos.Trago t, int x, int y, int w) {
        Ui.inset(g, x, y, w, ph - 66, theme);
        ItemStack bebida = ModRegistry.stack(t.id());
        g.push();
        g.translate(x + 6, y + 6, 0);
        g.scale(2.4F, 2.4F, 1);
        g.renderItem(bebida, 0, 0);
        g.pop();
        g.drawString(Ui.font(), bebida.getHoverName().getString(), x + 50, y + 8, 0xFFFFE6A0, true);
        g.drawString(Ui.font(), Ui.fit(Component.translatable(M + ".recetario.en", ModRegistry.stack(t.vaso()).getHoverName()).getString(), w - 56),
                x + 50, y + 20, theme.textDim, false);
        boolean hecho = preparado(t.id());
        g.drawString(Ui.font(), Component.translatable(hecho ? M + ".recetario.hecho" : M + ".recetario.no_hecho").getString(), x + 50, y + 32,
                hecho ? 0xFF8EF08A : 0xFFE0A060, false);
        int iy = y + 52;
        g.drawString(Ui.font(), Component.translatable(M + ".recetario.lleva").getString(), x + 6, iy, 0xFFFFD98A, false);
        iy += 12;
        int col = 0;
        for (var e : t.receta().entrySet()) {
            int cx = x + 6 + col * ((w - 12) / 2), cy = iy;
            ItemStack st = Ingredientes.muestra(e.getKey());
            Ui.ranura(g, cx, cy, theme, false);
            g.renderItem(st, cx + 1, cy + 1);
            // los licores van por medidas (en dorado); lo demás, por pieza
            boolean licor = Ingredientes.esLicor(e.getKey());
            String n = "x" + e.getValue() + " " + st.getHoverName().getString();
            g.drawString(Ui.font(), Ui.fit(n, (w - 12) / 2 - 22), cx + 21, cy + 5, licor ? 0xFFFFD98A : theme.text, false);
            col++;
            if (col == 2) {
                col = 0;
                iy += 20;
            }
        }
        if (col != 0) {
            iy += 20;
        }
        iy += 4;
        Ui.text(g, Component.translatable("item." + M + "." + t.id() + ".desc").getString(), x + 6, iy, w - 12, 0xFFB8B0A0, 10);
    }
}
