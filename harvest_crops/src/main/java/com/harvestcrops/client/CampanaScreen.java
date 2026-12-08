package com.harvestcrops.client;

import com.axeliscore.arma.ArmaDef;
import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Button;
import com.axeliscore.ui.CardGrid;
import com.axeliscore.ui.InfoCard;
import com.axeliscore.ui.ListView;
import com.axeliscore.ui.Rareza;
import com.axeliscore.ui.Tabs;
import com.axeliscore.ui.Theme;
import com.axeliscore.ui.Ui;
import com.axeliscore.ui.UiScreen;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.arma.ArmasGranja;
import com.harvestcrops.economia.Mejoras;
import com.harvestcrops.net.MsgGranja;
import com.harvestcrops.registry.ModRegistry;
import net.minecraft.client.gui.Font;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * (Cliente) La pantalla de la campana. Tres pestañas:
 * <ul>
 *     <li>Granja: cómo va (oleada, contador, cultivos, quiénes defienden), empezar o pausar la temporada y cómo se juega.</li>
 *     <li>Armería: las armas en orden de desbloqueo (cada una pide la anterior); con tu dinero compras la siguiente o vuelves a sacar una
 *     que ya es tuya.</li>
 *     <li>Mejoras: de cada arma tuya, daño (solo contra la plaga), cargador y recarga, cinco niveles cada una.</li>
 * </ul>
 * Todo lo decide el servidor; la pantalla solo pide y se vuelve a armar cuando cambian los datos del jugador.
 */
public class CampanaScreen extends UiScreen {
    private static final String M = HarvestCrops.MODID;
    private static int tab;
    private static ArmaDef elegida;
    private int huella;

    public CampanaScreen() {
        super(Component.translatable(M + ".pantalla.titulo"), 420, 250, Theme.MADERA);
    }

    /** Para las pruebas: abre una pestaña con un arma elegida. */
    public void pestana(int i, String arma) {
        tab = i;
        elegida = arma == null ? null : ArmasGranja.porNombre(arma);
        init();
    }

    static CompoundTag datos() {
        return ClientData.player(M);
    }

    static int dinero() {
        return Nbt.i(datos(), "dinero");
    }

    static boolean tiene(ArmaDef a) {
        return a == ArmasGranja.TIRACHINAS || Nbt.b(datos(), "tiene_" + a.id.getPath());
    }

    static boolean abierta(ArmaDef a) {
        int i = ArmasGranja.indice(a);
        return i <= 0 || tiene(ArmasGranja.TODAS.get(i - 1));
    }

    static int nivel(ArmaDef a, String que) {
        return Nbt.i(Nbt.c(Nbt.c(datos(), "mejoras"), a.id.getPath()), que);
    }

    private static CompoundTag conCampana() {
        CompoundTag t = new CompoundTag();
        CompoundTag d = datos();
        t.putInt("x", Nbt.i(d, "cx"));
        t.putInt("y", Nbt.i(d, "cy"));
        t.putInt("z", Nbt.i(d, "cz"));
        return t;
    }

    private static ItemStack icono(ArmaDef a) {
        return new ItemStack(ModRegistry.get(a.id.getPath()));
    }

    private static Component nombre(ArmaDef a) {
        return Component.translatable("item." + M + "." + a.id.getPath());
    }

    private static Rareza rareza(ArmaDef a) {
        int i = ArmasGranja.indice(a);
        return i < 3 ? Rareza.COMUN : i < 6 ? Rareza.POCO_COMUN : i < 9 ? Rareza.RARO : i < 12 ? Rareza.EPICO : Rareza.LEGENDARIO;
    }

    // ------------------------------------------------------------------ armar

    @Override
    protected void build() {
        huella = huella();
        Tabs t = add(new Tabs(px + 12, py + 30, pw - 24, 16, i -> {
            tab = i;
            rebuild();
        }, Component.translatable(M + ".pantalla.granja").getString(), Component.translatable(M + ".pantalla.armeria").getString(),
                Component.translatable(M + ".pantalla.mejoras").getString(), Component.translatable(M + ".pantalla.defensas").getString()));
        t.active = tab;
        rebuild();
    }

    /** Cambia si cambian tus datos o la granja (para rehacer los botones). */
    private static int huella() {
        MsgGranja m = HudGranja.actual();
        return datos().toString().hashCode() * 31 + (m == null ? -1 : m.estado() * 1000 + m.intervalo());
    }

    private void rebuild() {
        widgets.removeIf(w -> !(w instanceof Tabs));
        if (tab == 0) {
            granja();
        } else if (tab == 1) {
            armeria();
        } else if (tab == 2) {
            mejoras();
        } else {
            defensas();
        }
    }

    private static com.harvestcrops.defensa.Defensa defensaElegida = com.harvestcrops.defensa.Defensa.ESPANTAPAJAROS;

    private void defensas() {
        CardGrid<com.harvestcrops.defensa.Defensa> grid = add(new CardGrid<>(px + 12, py + 52, 176, ph - 62, 30, 30, 4,
                (g, d, cx, cy, cw, ch, hov, sel, th) -> {
                    CardGrid.slot(g, cx, cy, cw, ch, new ItemStack(ModRegistry.get(d.id)), null, Rareza.values()[Math.min(4, d.ordinal())], false,
                            hov, sel || d == defensaElegida, th);
                    g.fill(cx + cw - 6, cy + 2, cx + cw - 2, cy + 6, dinero() >= d.precio ? 0xFFFFD866 : 0xFF8A6A30);
                }, d -> new InfoCard(Component.translatable("block." + M + "." + d.id)).icon(new ItemStack(ModRegistry.get(d.id)))
                .text(Component.translatable(M + ".defensa." + d.id)), d -> {
                    defensaElegida = d;
                    Ui.click(1.2F);
                    rebuild();
                }));
        grid.items.addAll(java.util.List.of(com.harvestcrops.defensa.Defensa.values()));
        com.harvestcrops.defensa.Defensa d = defensaElegida;
        Button b = add(new Button(px + 200, py + ph - 32, pw - 212, 20, Component.translatable(M + ".pantalla.comprar", d.precio).getString(), () -> {
            CompoundTag t = new CompoundTag();
            t.putString("defensa", d.id);
            ClientData.send(HarvestCrops.DEFENSA, t);
            Ui.click(0.9F);
        }));
        b.enabled = dinero() >= d.precio;
        b.help(Component.translatable(M + ".pantalla.defensa_ayuda", com.harvestcrops.defensa.Defensa.MAX_POR_GRANJA));
    }

    private void dibujarDefensa(G g, Font f) {
        com.harvestcrops.defensa.Defensa d = defensaElegida;
        int x = px + 200, y = py + 54, w = pw - 212;
        Ui.inset(g, x - 4, y - 2, w + 8, ph - 92, theme);
        g.renderItem(new ItemStack(ModRegistry.get(d.id)), x, y + 1);
        g.drawString(f, Ui.fit(Component.translatable("block." + M + "." + d.id).getString(), w - 22), x + 20, y + 1, theme.accent, false);
        g.drawString(f, Component.translatable(M + ".pantalla.precio", d.precio).getString(), x + 20, y + 10, 0xFFFFD866, false);
        int yy = Ui.text(g, Component.translatable(M + ".defensa." + d.id).getString(), x, y + 24, w, theme.text, 10) + 4;
        if (d.dispara()) {
            yy = barra(g, f, x, yy, w, M + ".stat.dano", d.dano / 12F, fmt(d.dano));
            yy = barra(g, f, x, yy, w, M + ".stat.cadencia", Math.min(1F, (20F / d.cadencia) / 5F), fmt(20F / d.cadencia) + "/s");
        }
        barra(g, f, x, yy, w, M + ".stat.alcance", Math.min(1F, d.alcance / 24F), Math.round(d.alcance) + "m");
    }

    private void granja() {
        MsgGranja m = HudGranja.actual();
        int bx = px + pw - 12 - 130, by = py + ph - 32;
        if (m == null || m.estado() == 0) {
            add(new Button(bx, by, 130, 20, Component.translatable(M + ".pantalla.empezar").getString(), () -> {
                ClientData.send(HarvestCrops.EMPEZAR, conCampana());
                Ui.click(0.8F);
            })).help(Component.translatable(M + ".pantalla.empezar_ayuda"));
        } else if (m.estado() == 1) {
            add(new Button(bx, by, 130, 20, Component.translatable(M + ".pantalla.pausar").getString(), () -> {
                ClientData.send(HarvestCrops.PAUSAR, conCampana());
                Ui.click(1.1F);
            })).help(Component.translatable(M + ".pantalla.pausar_ayuda"));
        }
        // cada cuánto llegan (10, 20, 30 o 60 minutos) y los avisos cuando estás lejos
        int cw = (pw / 2 - 24) / 2, cx = px + pw / 2 + 4, cy = by - 24;
        String cada = Component.translatable(M + ".pantalla.intervalo", m == null ? "?" : String.valueOf(m.intervalo())).getString();
        add(new Button(cx, cy, cw, 20, cada, () -> {
            ClientData.send(HarvestCrops.INTERVALO, conCampana());
            Ui.click(1.0F);
        })).help(Component.translatable(M + ".pantalla.intervalo_ayuda"));
        boolean avisos = !Nbt.b(datos(), "sin_avisos");
        add(new Button(cx + cw + 4, cy, cw, 20, Component.translatable(avisos ? M + ".pantalla.avisos_si" : M + ".pantalla.avisos_no").getString(),
                () -> {
                    ClientData.send(HarvestCrops.AVISOS, new CompoundTag());
                    Ui.click(avisos ? 0.8F : 1.2F);
                })).help(Component.translatable(M + ".pantalla.avisos_ayuda"));
    }

    private void armeria() {
        if (elegida == null) {
            elegida = siguiente();
        }
        CardGrid<ArmaDef> grid = add(new CardGrid<>(px + 12, py + 52, 176, ph - 62, 30, 30, 4, (g, a, cx, cy, cw, ch, hov, sel, th) -> {
            boolean ab = abierta(a), mia = tiene(a);
            CardGrid.slot(g, cx, cy, cw, ch, icono(a), null, ab ? rareza(a) : null, !ab, hov, sel || a == elegida, th);
            if (mia) {
                // palomita verde en la esquina
                g.fill(cx + cw - 7, cy + 2, cx + cw - 2, cy + 7, 0xFF2E7D32);
                g.fill(cx + cw - 6, cy + 4, cx + cw - 5, cy + 6, 0xFFE8FFE0);
                g.fill(cx + cw - 5, cy + 5, cx + cw - 3, cy + 6, 0xFFE8FFE0);
                g.fill(cx + cw - 4, cy + 3, cx + cw - 3, cy + 5, 0xFFE8FFE0);
            } else if (ab) {
                // una moneda chiquita: se puede comprar
                g.fill(cx + cw - 6, cy + 2, cx + cw - 2, cy + 6, dinero() >= precio(a) ? 0xFFFFD866 : 0xFF8A6A30);
            }
        }, this::tarjeta, a -> {
            elegida = a;
            Ui.click(1.2F);
            rebuild();
        }));
        grid.items.addAll(ArmasGranja.TODAS);
        // el botón de comprar o sacar
        ArmaDef a = elegida;
        int bx = px + 200, by = py + ph - 32, bw = pw - 212;
        if (tiene(a)) {
            add(new Button(bx, by, bw, 20, Component.translatable(M + ".pantalla.sacar").getString(), () -> {
                CompoundTag t = new CompoundTag();
                t.putString("arma", a.id.getPath());
                ClientData.send(HarvestCrops.SACAR, t);
                Ui.click(1F);
            })).help(Component.translatable(M + ".pantalla.sacar_ayuda"));
        } else {
            Button b = add(new Button(bx, by, bw, 20, Component.translatable(M + ".pantalla.comprar", precio(a)).getString(), () -> {
                CompoundTag t = new CompoundTag();
                t.putString("arma", a.id.getPath());
                ClientData.send(HarvestCrops.COMPRAR, t);
                Ui.click(0.9F);
            }));
            b.enabled = abierta(a) && dinero() >= precio(a);
            b.help(Component.translatable(abierta(a) ? M + ".pantalla.comprar_ayuda" : M + ".tienda.antes"));
        }
    }

    private void mejoras() {
        List<ArmaDef> mias = new ArrayList<>();
        for (ArmaDef a : ArmasGranja.TODAS) {
            if (tiene(a)) {
                mias.add(a);
            }
        }
        if (elegida == null || !tiene(elegida)) {
            elegida = mias.get(mias.size() - 1);
        }
        ListView<ArmaDef> lista = add(new ListView<>(px + 12, py + 52, 150, ph - 62, 22, (g, a, x, y, w, h, sel, hov, th) -> {
            if (sel || hov) {
                g.fill(x, y, x + w, y + h, Ui.alpha(th.accent, sel ? 0.28F : 0.14F));
            }
            g.renderItem(icono(a), x + 3, y + 3);
            Font f = Ui.font();
            g.drawString(f, Ui.fit(nombre(a).getString(), w - 26), x + 23, y + 3, th.text, false);
            int total = nivel(a, "dano") + nivel(a, "cargador") + nivel(a, "recarga");
            g.drawString(f, total + "/" + (Mejoras.MAX * 3), x + 23, y + 12, th.textDim, false);
        }, a -> {
            elegida = a;
            rebuild();
        }));
        lista.items.addAll(mias);
        lista.selected = mias.indexOf(elegida);
        // una fila por mejora: el botón de subir
        ArmaDef a = elegida;
        int idx = ArmasGranja.indice(a);
        for (int i = 0; i < Mejoras.DE_ARMA.length; i++) {
            String que = Mejoras.DE_ARMA[i];
            int n = nivel(a, que);
            int y = py + 82 + i * 40;
            if (n >= Mejoras.MAX) {
                continue;
            }
            int precio = Mejoras.precio(idx, n);
            Button b = add(new Button(px + pw - 12 - 84, y + 8, 84, 18, Component.translatable(M + ".pantalla.subir", precio).getString(), () -> {
                CompoundTag t = new CompoundTag();
                t.putString("arma", a.id.getPath());
                t.putString("que", que);
                ClientData.send(HarvestCrops.MEJORAR, t);
                Ui.click(1.3F);
            }));
            b.enabled = dinero() >= precio;
            b.help(Component.translatable(M + ".mejora." + que + ".ayuda"));
        }
    }

    /** La siguiente arma por comprar (o la última, si ya las tiene todas). */
    private static ArmaDef siguiente() {
        for (ArmaDef a : ArmasGranja.TODAS) {
            if (!tiene(a)) {
                return a;
            }
        }
        return ArmasGranja.TODAS.get(ArmasGranja.TODAS.size() - 1);
    }

    static int precio(ArmaDef a) {
        return ArmasGranja.PRECIOS[ArmasGranja.indice(a)];
    }

    private InfoCard tarjeta(ArmaDef a) {
        InfoCard c = new InfoCard(abierta(a) ? nombre(a) : Component.literal("???")).icon(abierta(a) ? icono(a) : ItemStack.EMPTY);
        if (abierta(a)) {
            c.rareza(rareza(a));
            c.text(Component.translatable("item." + M + "." + a.id.getPath() + ".desc"));
        } else {
            c.text(Component.translatable(M + ".tienda.antes"));
        }
        return c;
    }

    // ------------------------------------------------------------------ dibujar

    @Override
    protected void content(G g, int mx, int my, float pt) {
        int h = huella();
        if (h != huella) {
            // llegaron datos nuevos (compraste, mejoraste o ganaste monedas)
            huella = h;
            rebuild();
        }
        Font f = Ui.font();
        // "???" en la esquina (su capucha), y el dinero arriba a la derecha con su moneda
        int rx = px + 10, ry = py + 5;
        g.fill(rx - 1, ry - 1, rx + 19, ry + 19, 0xFF15100A);
        g.blit(com.harvestcrops.tienda.Tiendas.PIEL, rx, ry, 18, 18, 8, 8, 8, 8, 64, 64);
        g.blit(com.harvestcrops.tienda.Tiendas.PIEL, rx, ry, 18, 18, 40, 8, 8, 8, 64, 64);
        String din = String.valueOf(dinero());
        int dx = px + pw - 14 - f.width(din);
        g.drawString(f, din, dx, py + 10, 0xFFFFD866, true);
        moneda(g, dx - 13, py + 9);
        if (tab == 0) {
            dibujarGranja(g, f);
        } else if (tab == 1) {
            dibujarArma(g, f, elegida, px + 200, py + 54, pw - 212);
        } else if (tab == 2) {
            dibujarMejoras(g, f);
        } else {
            dibujarDefensa(g, f);
        }
    }

    private void dibujarGranja(G g, Font f) {
        MsgGranja m = HudGranja.actual();
        int x = px + 16, y = py + 56, w = pw / 2 - 24;
        Ui.inset(g, x - 4, y - 4, w + 8, ph - 66, theme);
        if (m == null) {
            g.drawString(f, Component.translatable(M + ".pantalla.sin_datos").getString(), x, y, theme.textDim, false);
        } else {
            String[] estados = {"quieta", "calma", "oleada", "resumen"};
            String est = Component.translatable(M + ".pantalla.estado." + estados[Math.min(3, Math.max(0, m.estado()))]).getString();
            g.drawString(f, Ui.fit(est, w), x, y, theme.accent, false);
            y += 14;
            y = fila(g, f, x, y, w, M + ".pantalla.oleada", m.oleada() + " / 10" + (m.jefe() ? " ☠" : ""));
            if (m.estado() == 1) {
                int s = (m.falta() + 19) / 20;
                y = fila(g, f, x, y, w, M + ".pantalla.falta", String.format("%d:%02d", s / 60, s % 60));
            }
            y = fila(g, f, x, y, w, M + ".pantalla.cultivos", m.cultivos() + " (" + m.maduros() + ")");
            y = fila(g, f, x, y, w, M + ".pantalla.jugadores", String.valueOf(m.jugadores()));
            y = fila(g, f, x, y, w, M + ".pantalla.vida", String.format(java.util.Locale.ROOT, "×%.2f", m.vida()));
            y = fila(g, f, x, y, w, M + ".pantalla.zona", m.radio() + " " + Component.translatable(M + ".pantalla.bloques").getString());
            y = fila(g, f, x, y, w, M + ".pantalla.record", String.valueOf(m.record()));
            fila(g, f, x, y, w, M + ".pantalla.temporadas", String.valueOf(m.temporadas()));
        }
        // cómo se juega
        int gx = px + pw / 2 + 4, gy = py + 56, gw = pw / 2 - 20;
        g.drawString(f, Component.translatable(M + ".pantalla.como").getString(), gx, gy, theme.accent, false);
        Ui.text(g, Component.translatable(M + ".pantalla.como_texto").getString(), gx, gy + 12, gw, theme.text, 10);
    }

    /** Una moneda de oro (dibujada con rectángulos). */
    private static void moneda(G g, int x, int y) {
        g.fill(x + 1, y, x + 9, y + 10, 0xFFE8A82A);
        g.fill(x, y + 1, x + 10, y + 9, 0xFFE8A82A);
        g.fill(x + 2, y + 2, x + 8, y + 8, 0xFFFFD866);
        g.fill(x + 4, y + 3, x + 6, y + 7, 0xFFB8781A);
    }

    private int fila(G g, Font f, int x, int y, int w, String clave, String valor) {
        g.drawString(f, Component.translatable(clave).getString(), x, y, theme.textDim, false);
        g.drawString(f, valor, x + w - f.width(valor), y, theme.text, false);
        return y + 11;
    }

    /** Lo de un arma: nombre, descripción y sus números en barras. */
    private void dibujarArma(G g, Font f, ArmaDef a, int x, int y, int w) {
        if (a == null) {
            return;
        }
        boolean ab = abierta(a);
        Ui.inset(g, x - 4, y - 2, w + 8, ph - 92, theme);
        // la vitrina: el arma en grande con su luz del color de su rareza
        int vx = x, vy = y, vw = 56, vh = 50;
        int luz = ab ? rareza(a).light : 0xFF404040;
        g.fillGradient(vx, vy, vx + vw, vy + vh, Ui.alpha(luz, 0.35F), Ui.alpha(0xFF000000, 0.25F));
        g.fill(vx, vy + vh - 2, vx + vw, vy + vh, Ui.alpha(luz, 0.8F));
        float bote = (float) Math.sin(time * 2.2F) * 1.5F;
        if (ab) {
            g.push();
            g.translate(vx + vw / 2F - 24, vy + 2 + bote, 0);
            g.scale(3F, 3F, 1F);
            g.renderItem(icono(a), 0, 0);
            g.pop();
        } else {   // todavía no se vende: solo un signo
            g.push();
            g.translate(vx + vw / 2F - 8, vy + vh / 2F - 12, 0);
            g.scale(3F, 3F, 1F);
            g.drawString(f, "?", 0, 0, 0xFF8A7A60, false);
            g.pop();
        }
        int tx = vx + vw + 6, tw = w - vw - 6;
        g.drawString(f, Ui.fit(ab ? nombre(a).getString() : "???", tw), tx, y + 2, ab ? rareza(a).light : theme.textDim, false);
        if (tiene(a)) {
            g.drawString(f, Component.translatable(M + ".pantalla.tuya").getString(), tx, y + 13, 0xFF8AD86A, false);
        } else {
            moneda(g, tx, y + 12);
            g.drawString(f, String.valueOf(precio(a)), tx + 13, y + 13, dinero() >= precio(a) ? 0xFFFFD866 : 0xFFE06A50, false);
        }
        if (!ab) {
            Ui.text(g, Component.translatable(M + ".tienda.antes").getString(), tx, y + 26, tw, theme.textDim, 10);
            return;
        }
        int fin = Ui.text(g, Component.translatable("item." + M + "." + a.id.getPath() + ".desc").getString(), tx, y + 25, tw, theme.textDim, 9);
        int yy = Math.max(y + vh + 5, fin + 3);
        float dano = a.dano * a.perdigones;
        yy = barra(g, f, x, yy, w, M + ".stat.dano", dano / 40F, a.perdigones > 1 ? a.perdigones + "×" + fmt(a.dano) : fmt(dano));
        yy = barra(g, f, x, yy, w, M + ".stat.cadencia", Math.min(1F, (20F / a.cadencia) / 10F), fmt(20F / a.cadencia) + "/s");
        yy = barra(g, f, x, yy, w, M + ".stat.cargador", Math.min(1F, a.cargador / 80F), String.valueOf(a.cargador));
        yy = barra(g, f, x, yy, w, M + ".stat.recarga", 1F - Math.min(1F, a.recarga / 90F), fmt(a.recarga / 20F) + "s");
        barra(g, f, x, yy, w, M + ".stat.alcance", Math.min(1F, a.alcance / 120F), Math.round(a.alcance) + "m");
    }

    private int barra(G g, Font f, int x, int y, int w, String clave, float frac, String valor) {
        g.drawString(f, Component.translatable(clave).getString(), x, y, theme.textDim, false);
        g.drawString(f, valor, x + w - f.width(valor), y, theme.text, false);
        Ui.bar(g, x, y + 9, w, 3, Math.max(0.03F, Math.min(1F, frac)), 0xFF8A5A20, 0xFFF0C060, time);
        return y + 14;
    }

    private static String fmt(float v) {
        return Math.abs(v - Math.round(v)) < 0.05F ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.ROOT, "%.1f", v);
    }

    private void dibujarMejoras(G g, Font f) {
        ArmaDef a = elegida;
        if (a == null) {
            return;
        }
        int x = px + 174, w = pw - 186;
        g.renderItem(icono(a), x, py + 54);
        g.drawString(f, Ui.fit(nombre(a).getString(), w - 22), x + 20, py + 58, rareza(a).light, false);
        int idx = ArmasGranja.indice(a);
        for (int i = 0; i < Mejoras.DE_ARMA.length; i++) {
            String que = Mejoras.DE_ARMA[i];
            int n = nivel(a, que);
            int y = py + 82 + i * 40;
            Ui.inset(g, x - 2, y - 2, w + 4, 34, theme);
            g.drawString(f, Component.translatable(M + ".mejora." + que).getString(), x + 2, y + 2, theme.text, false);
            String ef = Component.translatable(M + ".mejora." + que + ".efecto", efecto(a, que, n)).getString()
                    + (n < Mejoras.MAX ? "  →  " + efecto(a, que, n + 1) : "");
            g.drawString(f, Ui.fit(ef, w - 96), x + 2, y + 13, theme.textDim, false);
            // cinco cuadritos de nivel
            for (int k = 0; k < Mejoras.MAX; k++) {
                int cx = x + 2 + k * 10;
                g.fill(cx, y + 23, cx + 8, y + 29, k < n ? 0xFFF0C060 : Ui.alpha(0xFF000000, 0.45F));
                if (k < n) {
                    g.fill(cx, y + 23, cx + 8, y + 24, 0xFFFFF0B0);
                }
            }
            if (n >= Mejoras.MAX) {
                String mx = Component.translatable(M + ".pantalla.maximo").getString();
                g.drawString(f, mx, x + w - 4 - f.width(mx), y + 13, 0xFF8AD86A, false);
            }
        }
        if (idx >= 0) {
            Ui.text(g, Component.translatable(M + ".pantalla.mejoras_nota").getString(), x, py + ph - 24, w, theme.textDim, 9);
        }
    }

    /** Cómo queda con el nivel actual (para el texto). */
    private static String efecto(ArmaDef a, String que, int n) {
        return switch (que) {
            case "dano" -> "+" + (15 * n) + "%";
            case "cargador" -> a.cargador <= 2 ? String.valueOf(a.cargador + (n >= 3 ? 1 : 0)) : String.valueOf(Math.round(a.cargador * (1 + 0.2F * n)));
            default -> "-" + (10 * n) + "%";
        };
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
