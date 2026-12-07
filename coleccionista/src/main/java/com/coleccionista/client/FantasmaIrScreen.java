package com.coleccionista.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Ui;
import com.coleccionista.Coleccionista;
import com.coleccionista.evento.Fantasmas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * (Cliente) (6-dic, Axelis) Para los fantasmas: la lista de las piezas (primero las vivas, luego los demás fantasmas) con su cara, número
 * y nombre; con un clic vas con esa persona. El organizador no aparece (no es pieza) y el servidor tampoco deja ir con él.
 * Se abre con la tecla J (se puede cambiar en los controles).
 */
public class FantasmaIrScreen extends Screen {
    private static final String MOD = Coleccionista.MODID;
    private static final int FILA = 22, ANCHO = 150, SEP = 6;
    private long abierta;
    private final List<CompoundTag> lista = new ArrayList<>();
    private int scroll;

    public FantasmaIrScreen() {
        super(Component.translatable(MOD + ".fantasma.ir_titulo"));
    }

    /** ¿Puedo abrirla? (soy fantasma del evento) */
    public static boolean puedo() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && EventoCliente.esFantasma(mc.player.getUUID());
    }

    @Override
    protected void init() {
        abierta = System.currentTimeMillis();
        armar();
    }

    private void armar() {
        lista.clear();
        UUID yo = Minecraft.getInstance().player == null ? null : Minecraft.getInstance().player.getUUID();
        for (CompoundTag p : EventoCliente.piezas()) {
            if (p.hasUUID("id") && !p.getUUID("id").equals(yo)) {
                lista.add(p);
            }
        }
        // primero los vivos, luego los fantasmas; cada grupo por número
        lista.sort(Comparator.comparing((CompoundTag p) -> !EventoCliente.vivo(p)).thenComparingInt(p -> Nbt.i(p, "numero")));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!puedo()) {
            onClose();
        }
    }

    private int columnas() {
        return Math.max(1, Math.min(3, (width - 40) / (ANCHO + SEP)));
    }

    private int filasVisibles() {
        return Math.max(1, (height - 90) / FILA);
    }

    /** (Para la prueba) Las piezas de la lista, en orden. */
    List<CompoundTag> lista() {
        return lista;
    }

    /** El rectángulo de la casilla i (o null si no se ve). */
    int[] casilla(int i) {
        int cols = columnas();
        int fila = i / cols - scroll, col = i % cols;
        if (fila < 0 || fila >= filasVisibles()) {
            return null;
        }
        int total = cols * ANCHO + (cols - 1) * SEP;
        return new int[] {width / 2 - total / 2 + col * (ANCHO + SEP), 58 + fila * FILA, ANCHO, FILA - 4};
    }

    private void ir(CompoundTag p) {
        CompoundTag t = new CompoundTag();
        t.putUUID("a", p.getUUID("id"));
        ClientData.send(Fantasmas.IR, t);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.SOUL_ESCAPE, 1.2F, 0.8F));
        onClose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (b == 0) {
            for (int i = 0; i < lista.size(); i++) {
                int[] r = casilla(i);
                if (r != null && mx >= r[0] && mx <= r[0] + r[2] && my >= r[1] && my <= r[1] + r[3]) {
                    ir(lista.get(i));
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        int filas = (lista.size() + columnas() - 1) / columnas();
        scroll = Math.max(0, Math.min(Math.max(0, filas - filasVisibles()), scroll - (int) Math.signum(d)));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        // la misma tecla que la abre la cierra
        for (com.axeliscore.ui.Teclas.Tecla k : com.axeliscore.ui.Teclas.TODAS) {
            if (k.modid.equals(MOD) && k.nombre.equals("ir") && k.mapping instanceof net.minecraft.client.KeyMapping m && m.matches(key, scan)) {
                onClose();
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g0, int mx, int my, float pt) {
        G g = new G(g0);
        float a = Math.min(1F, (System.currentTimeMillis() - abierta) / 250F);
        g.fillGradient(0, 0, width, height, Ui.alpha(0xA0061016, a), Ui.alpha(0xD00A1A22, a));
        Font f = Ui.font();
        EventoHud.texto(g, f, Component.translatable(MOD + ".fantasma.ir_titulo").getString(), width / 2, 16, 1.6F, EventoHud.FANTASMA);
        g.drawCenteredString(f, Component.translatable(MOD + ".fantasma.ir_ayuda").getString(), width / 2, 38, 0xFFB0C8D0);
        if (lista.isEmpty()) {
            g.drawCenteredString(f, Component.translatable(MOD + ".fantasma.ir_nadie").getString(), width / 2, height / 2, 0xFF8A9AA0);
        }
        for (int i = 0; i < lista.size(); i++) {
            int[] r = casilla(i);
            if (r == null) {
                continue;
            }
            CompoundTag p = lista.get(i);
            boolean vivo = EventoCliente.vivo(p);
            boolean sobre = mx >= r[0] && mx <= r[0] + r[2] && my >= r[1] && my <= r[1] + r[3];
            int borde = sobre ? EventoHud.FANTASMA : vivo ? 0xFF5A4A44 : 0xFF2A4A58;
            g.fill(r[0] - 1, r[1] - 1, r[0] + r[2] + 1, r[1] + r[3] + 1, borde);
            g.fillGradient(r[0], r[1], r[0] + r[2], r[1] + r[3], sobre ? 0xFF22404C : 0xFF1A1416, sobre ? 0xFF14303A : 0xFF100A0C);
            int cara = r[3] - 4;
            PlayerFaceRenderer.draw(g0, EventoCliente.piel(p.getUUID("id")), r[0] + 2, r[1] + 2, cara);
            if (!vivo) {
                g.fill(r[0] + 2, r[1] + 2, r[0] + 2 + cara, r[1] + 2 + cara, 0x8840A0C0);
            }
            String num = String.format("%02d", Nbt.i(p, "numero"));
            String nombre = Nbt.s(p, "nombre");
            int tx = r[0] + cara + 7;
            g.drawString(f, num, tx, r[1] + (r[3] - 8) / 2, vivo ? EventoHud.ROJO_CL : EventoHud.FANTASMA, true);
            int nx = tx + f.width(num) + 5, max = r[0] + r[2] - 4 - nx;
            if (f.width(nombre) > max) {
                nombre = f.plainSubstrByWidth(nombre, max - 6) + "…";
            }
            g.drawString(f, nombre, nx, r[1] + (r[3] - 8) / 2, vivo ? 0xFFFFFFFF : 0xFFB0C8D0, true);
        }
        int filas = (lista.size() + columnas() - 1) / columnas();
        if (filas > filasVisibles()) {
            g.drawCenteredString(f, Component.translatable(MOD + ".fantasma.ir_rueda").getString(), width / 2, height - 22, 0xFF8A9AA0);
        }
        super.render(g0, mx, my, pt);
    }
}
