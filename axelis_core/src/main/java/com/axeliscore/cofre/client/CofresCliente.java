package com.axeliscore.cofre.client;

import com.axeliscore.cofre.Cofres;
import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import com.axeliscore.plat.client.CoreScreen;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Ui;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ContainerScreenEvent;
import net.minecraftforge.client.event.ScreenEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * (Cliente) Lo que se ve de las mejoras de cofres ({@link Cofres}): los botoncitos a la izquierda del cofre y del inventario (al pasar el mouse dicen qué hacen), la cajita de
 * buscar, el candado de los espacios bloqueados (Alt + clic) y el resaltado de lo que se busca. No cambia ninguna pantalla de
 * Minecraft: se dibuja encima con los eventos de Forge, así que también sale en cofres dobles, barriles, cofres de ender y cajas de
 * shulker. Se apaga con el interruptor "Mejoras de cofres" de los ajustes (F8).
 */
public final class CofresCliente {
    private static final ResourceLocation TEX = Ids.core("textures/gui/cofres.png");
    private static final int LADO = 11;
    /** Cuánto se recuerda lo que se buscó después de cerrar un cofre (para ir de cofre en cofre buscando lo mismo). */
    private static final long RECUERDA_MS = 45_000L;

    /** Un botón: dónde va (contando desde la esquina de la ventana), qué dibujo lleva y qué le pide al servidor. */
    /**
     * Un botón: dónde va (contando desde la esquina de la ventana), su tamaño, su dibujo y qué le pide al servidor. Son chiquitos,
     * con un dibujo, y al pasar el mouse dicen qué hacen. Van pegados por fuera a la izquierda de la ventana ({@code fuera}), uno
     * por fila de casillas; si no hay lugar a ese lado (ventana muy chica), van dentro, en los renglones de los títulos.
     */
    public record Boton(int x, int y, int w, int h, int dibujo, String que, boolean fuera) {
    }

    /** Lo que se separan de la ventana los botones de fuera, y el alto de una fila de casillas. */
    private static final int SEPARA = 1, FILA = 18;

    /**
     * Dónde queda un botón a lo ancho. Los de fuera van a la izquierda; en el inventario, si el libro de recetas está abierto (ocupa
     * ese lado y recorre la ventana), pasan a la derecha.
     */
    public static int equis(Boton b, AbstractContainerScreen<?> s) {
        if (b.fuera && s.getGuiLeft() != (s.width - s.getXSize()) / 2) {
            return s.getXSize() + SEPARA;
        }
        return b.x;
    }

    private static boolean tiene(Boton b, AbstractContainerScreen<?> s, int mx, int my) {
        int x = equis(b, s);
        return mx >= x && mx < x + b.w && my >= b.y && my < b.y + b.h;
    }

    private static Screen pantalla;
    private static List<Boton> botones = List.of();
    private static Buscador caja;
    private static Boton encima;
    private static String texto = "";
    private static long textoHasta;
    /** Los candados como los ve este cliente (se adelanta al servidor para que el clic se sienta al instante). */
    private static long candados;
    private static boolean candadosListos;
    /** Dónde empiezan las casillas del cofre abierto (para la barra de los cofres recorribles) y hasta dónde llegan a lo ancho. */
    private static int cofreArriba, cofreDerecha;
    /** La fila pedida al servidor que todavía no confirma (-1 = ninguna): así la rueda no se atora si se gira rápido. */
    private static int filaPedida = -1;
    /** (Pruebas) Un mouse de mentira para las fotos: {x, y} en la pantalla, o null. */
    public static int[] raton;

    private CofresCliente() {
    }

    /** (Core) Una vez, al arrancar el cliente. */
    public static void init() {
        ClientData.listen(com.axeliscore.data.PlayerStore.key(Cofres.DATOS), t -> {
            candados = Nbt.l(t, "candados");
            candadosListos = true;
        });
        ClientData.listen(Cofres.VENTANA, t -> filaPedida = -1);
        //#if MC >= 26.1
        //$$ ScreenEvent.MouseScrolled.Pre.BUS.addListener((java.util.function.Predicate<ScreenEvent.MouseScrolled.Pre>) CofresCliente::alRodar);
        //$$ net.minecraftforge.event.entity.player.ItemTooltipEvent.BUS.addListener(CofresCliente::ayudaPlaca);
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CofresCliente::alRodar);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CofresCliente::ayudaPlaca);
        //#endif
        //#if MC >= 26.1
        //$$ ScreenEvent.Init.Post.BUS.addListener(CofresCliente::alAbrir);
        //$$ ContainerScreenEvent.Render.Foreground.BUS.addListener(CofresCliente::alDibujar);
        //$$ ScreenEvent.Render.Post.BUS.addListener(CofresCliente::alFinal);
        //$$ ScreenEvent.MouseButtonPressed.Pre.BUS.addListener((java.util.function.Predicate<ScreenEvent.MouseButtonPressed.Pre>) CofresCliente::alClic);
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CofresCliente::alAbrir);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CofresCliente::alDibujar);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CofresCliente::alFinal);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(CofresCliente::alClic);
        //#endif
    }

    // ---- al abrir una pantalla: decidir qué botones lleva

    private static void alAbrir(ScreenEvent.Init.Post e) {
        Screen s = e.getScreen();
        pantalla = null;
        botones = List.of();
        caja = null;
        encima = null;
        Minecraft mc = Minecraft.getInstance();
        if (!(s instanceof AbstractContainerScreen<?> acs) || mc.player == null || !Cofres.activo()) {
            return;
        }
        AbstractContainerMenu m = acs.getMenu();
        boolean almacen = Cofres.esAlmacen(m), inventario = s instanceof InventoryScreen;
        if (!almacen && !inventario) {
            return;
        }
        // las casillas dicen dónde va todo: así sirve con cofres de 3 o de 6 filas y con contenedores de otros mods
        Inventory inv = mc.player.getInventory();
        int cofreY = Integer.MAX_VALUE, cofreX = Integer.MIN_VALUE, mioY = Integer.MAX_VALUE, mioX = Integer.MIN_VALUE;
        for (Slot sl : m.slots) {
            if (sl.container != inv) {
                if (almacen) {
                    cofreY = Math.min(cofreY, sl.y);
                    cofreX = Math.max(cofreX, sl.x);
                }
            } else if (sl.getContainerSlot() >= 9 && sl.getContainerSlot() < 36) {
                mioY = Math.min(mioY, sl.y);
                mioX = Math.max(mioX, sl.x);
            }
        }
        if (mioY == Integer.MAX_VALUE) {
            return;
        }
        cofreArriba = cofreY;
        cofreDerecha = cofreX + 17;
        filaPedida = -1;
        List<Boton> l = new ArrayList<>();
        // los botones van pegados por fuera, a la izquierda de la ventana, uno por fila de casillas: los del cofre junto a las
        // filas del cofre y los del inventario junto a las del inventario
        int fuera = -LADO - SEPARA, centro = (16 - LADO) / 2;
        boolean cabe = (s.width - acs.getXSize()) / 2 + fuera >= 1;
        if (almacen && cofreY != Integer.MAX_VALUE) {
            if (cabe) {
                l.add(new Boton(fuera, cofreY + centro, LADO, LADO, 0, "ordenar", true));
                l.add(new Boton(fuera, cofreY + centro + FILA, LADO, LADO, 1, "guardar", true));
                l.add(new Boton(fuera, cofreY + centro + 2 * FILA, LADO, LADO, 2, "sacar", true));
                l.add(new Boton(fuera, mioY + centro, LADO, LADO, 0, "ordenar_inv", true));
                l.add(new Boton(fuera, mioY + centro + FILA, LADO, LADO, 3, "cercanos", true));
            } else {
                // sin lugar a la izquierda: dentro, en el renglón del título del cofre y en el de "Inventario"
                int x = cofreX + 6, y = cofreY - 13;
                l.add(new Boton(x - 24, y, LADO, LADO, 0, "ordenar", false));
                l.add(new Boton(x - 12, y, LADO, LADO, 1, "guardar", false));
                l.add(new Boton(x, y, LADO, LADO, 2, "sacar", false));
                l.add(new Boton(mioX + 6, mioY - 12, LADO, LADO, 0, "ordenar_inv", false));
                l.add(new Boton(mioX - 6, mioY - 12, LADO, LADO, 3, "cercanos", false));
            }
            // la cajita de buscar: arriba de la ventana, a la derecha
            int anchoCaja = 86;
            caja = new Buscador(mc.font, acs.getGuiLeft() + cofreX + 17 - anchoCaja, Math.max(1, acs.getGuiTop() - 15), anchoCaja, 13);
            if (!texto.isEmpty() && System.currentTimeMillis() < textoHasta) {
                caja.setValue(texto);
            } else {
                texto = "";
            }
            caja.setResponder(v -> texto = v);
            e.addListener(caja);
        } else if (inventario) {
            if (cabe) {
                l.add(new Boton(fuera, mioY + centro, LADO, LADO, 0, "ordenar_inv", true));
                l.add(new Boton(fuera, mioY + centro + FILA, LADO, LADO, 3, "cercanos", true));
            } else {
                l.add(new Boton(mioX + 7, mioY - 20, LADO, LADO, 0, "ordenar_inv", false));
                l.add(new Boton(mioX - 4, mioY - 20, LADO, LADO, 3, "cercanos", false));
            }
        }
        if (!candadosListos) {
            candados = Nbt.l(ClientData.player(Cofres.DATOS), "candados");
        }
        botones = l;
        pantalla = s;
    }

    // ---- dibujar (encima de las casillas y debajo de la ayuda y del objeto que se lleva en el mouse)

    private static void alDibujar(ContainerScreenEvent.Render.Foreground e) {
        AbstractContainerScreen<?> s = e.getContainerScreen();
        encima = null;
        if (s != pantalla) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        G g = new G(e.getGuiGraphics());
        int[] r = raton;
        int mx = (r != null ? r[0] : e.getMouseX()) - s.getGuiLeft(), my = (r != null ? r[1] : e.getMouseY()) - s.getGuiTop();
        Inventory inv = mc.player.getInventory();
        // lo que se busca: lo que coincide se queda con un marco dorado y lo demás se apaga
        String busca = caja == null ? "" : limpio(texto);
        if (!busca.isEmpty()) {
            textoHasta = System.currentTimeMillis() + RECUERDA_MS;
            g.push();
            g.translate(0, 0, 300);
            for (Slot sl : s.getMenu().slots) {
                if (!sl.isActive()) {
                    continue;
                }
                if (coincide(sl.getItem(), busca)) {
                    marco(g, sl.x - 1, sl.y - 1, 18, 0xFFECBE46);
                } else {
                    g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, 0x96141414);
                }
            }
            g.pop();
        }
        // los candados de los espacios bloqueados
        for (Slot sl : s.getMenu().slots) {
            if (sl.container == inv && Cofres.bloqueado(candados, sl.getContainerSlot()) && sl.isActive()) {
                g.blit(TEX, sl.x - 1, sl.y - 1, 7, 8, 48, 0, 7, 8, 64, 32);
            }
        }
        // la barra de un cofre con más filas de las que caben
        int[] v = vista(s);
        if (v != null) {
            barra(g, s, v, mx, my);
        }
        // los botones
        for (Boton b : botones) {
            boolean aqui = tiene(b, s, mx, my);
            if (aqui) {
                encima = b;
            }
            g.blit(TEX, equis(b, s), b.y, LADO, LADO, b.dibujo * 12, aqui ? 12 : 0, LADO, LADO, 64, 32);
        }
        //#if MC >= 26.1
        //$$ // en 26.x la ayuda se pide aquí (Minecraft la dibuja al final del cuadro); pedida después ya no sale
        //$$ if (encima != null) {
        //$$     ayuda(g, encima, mx + s.getGuiLeft(), my + s.getGuiTop());
        //$$ }
        //#endif
    }

    private static void ayuda(G g, Boton b, int x, int y) {
        List<Component> lineas = new ArrayList<>();
        lineas.add(Component.translatable("axelis_core.cofres." + b.que));
        lineas.add(Component.translatable("axelis_core.cofres." + b.que + ".ayuda").withStyle(ChatFormatting.GRAY));
        if (b.que.equals("guardar")) {
            lineas.add(Component.translatable("axelis_core.cofres.guardar.shift").withStyle(ChatFormatting.DARK_GRAY));
        }
        g.renderTooltip(Minecraft.getInstance().font, lineas, x, y);
    }

    // ---- cofres con más filas de las que caben en la ventana (los reforzados): una barra a la derecha y la rueda del mouse

    private static final int BARRA_ANCHO = 6;

    /** Cómo va la vista del cofre abierto: {filas en total, filas que se ven, primera fila}; null si el cofre cabe completo. */
    private static int[] vista(AbstractContainerScreen<?> s) {
        CompoundTag t = ClientData.get(Cofres.VENTANA);
        int filas = Nbt.i(t, "filas"), ve = Nbt.i(t, "vista");
        if (s != pantalla || Nbt.i(t, "id") != s.getMenu().containerId || ve <= 0 || filas <= ve) {
            return null;
        }
        int fila = filaPedida >= 0 ? filaPedida : Nbt.i(t, "fila");
        return new int[] {filas, ve, Math.max(0, Math.min(filas - ve, fila))};
    }

    /** Dónde va la barra: {x, y, alto} contando desde la esquina de la ventana (pegada por fuera, a la derecha de las filas del cofre). */
    private static int[] dondeBarra(AbstractContainerScreen<?> s, int[] v) {
        return new int[] {s.getXSize() + SEPARA, cofreArriba - 1, v[1] * FILA};
    }

    private static void barra(G g, AbstractContainerScreen<?> s, int[] v, int mx, int my) {
        int[] b = dondeBarra(s, v);
        int x = b[0], y = b[1], alto = b[2];
        int mango = Math.max(10, alto * v[1] / v[0]), baja = (alto - mango) * v[2] / (v[0] - v[1]);
        g.fill(x, y, x + BARRA_ANCHO, y + alto, 0xFF000000);
        g.fill(x + 1, y + 1, x + BARRA_ANCHO - 1, y + alto - 1, 0xFF373737);
        int my0 = y + baja;
        g.fill(x + 1, my0 + 1, x + BARRA_ANCHO - 1, my0 + mango - 1, 0xFFC6C6C6);
        g.fill(x + 1, my0 + 1, x + BARRA_ANCHO - 2, my0 + 2, 0xFFFFFFFF);
        g.fill(x + 1, my0 + mango - 2, x + BARRA_ANCHO - 1, my0 + mango - 1, 0xFF555555);
    }

    /** Pide ver desde esa fila. */
    public static void irAFila(int fila) {
        Screen s = com.axeliscore.plat.client.Screens.current();
        int[] v = s instanceof AbstractContainerScreen<?> acs ? vista(acs) : null;
        if (v == null) {
            return;
        }
        int f = Math.max(0, Math.min(v[0] - v[1], fila));
        if (f == v[2]) {
            return;
        }
        filaPedida = f;
        CompoundTag t = new CompoundTag();
        t.putString("que", "fila");
        t.putInt("fila", f);
        ClientData.send(Cofres.ACCION, t);
    }

    /** (Pruebas) {filas en total, filas que se ven, primera fila} del cofre abierto, o null. */
    public static int[] vistaAbierta() {
        return com.axeliscore.plat.client.Screens.current() instanceof AbstractContainerScreen<?> acs ? vista(acs) : null;
    }

    /** La rueda del mouse recorre el cofre de fila en fila. */
    //#if MC >= 26.1
    //$$ private static boolean alRodar(ScreenEvent.MouseScrolled.Pre e) {
    //$$     return rodar(e.getScreen(), e.getDeltaY());
    //$$ }
    //#elif MC >= 1.20.2
    //$$ private static void alRodar(ScreenEvent.MouseScrolled.Pre e) {
    //$$     if (rodar(e.getScreen(), e.getDeltaY())) {
    //$$         e.setCanceled(true);
    //$$     }
    //$$ }
    //#else
    private static void alRodar(ScreenEvent.MouseScrolled.Pre e) {
        if (rodar(e.getScreen(), e.getScrollDelta())) {
            e.setCanceled(true);
        }
    }
    //#endif

    private static boolean rodar(Screen s, double cuanto) {
        int[] v = s instanceof AbstractContainerScreen<?> acs ? vista(acs) : null;
        if (v == null || cuanto == 0) {
            return false;
        }
        irAFila(v[2] + (cuanto > 0 ? -1 : 1));
        return true;
    }

    /** Lo que dice una placa de refuerzo al pasarle el mouse. */
    private static void ayudaPlaca(net.minecraftforge.event.entity.player.ItemTooltipEvent e) {
        if (e.getItemStack().getItem() instanceof com.axeliscore.cofre.PlacaItem p) {
            e.getToolTip().add(p.ayuda());
        }
    }

    private static void marco(G g, int x, int y, int lado, int color) {
        g.fill(x, y, x + lado, y + 1, color);
        g.fill(x, y + lado - 1, x + lado, y + lado, color);
        g.fill(x, y + 1, x + 1, y + lado - 1, color);
        g.fill(x + lado - 1, y + 1, x + lado, y + lado - 1, color);
    }

    /** Al final de todo (hasta 1.21): la ayuda del botón que tiene el mouse encima, arriba de lo demás. */
    private static void alFinal(ScreenEvent.Render.Post e) {
        //#if MC < 26.1
        Boton b = encima;
        if (b == null || e.getScreen() != pantalla) {
            return;
        }
        int[] r = raton;
        ayuda(new G(e.getGuiGraphics()), b, r != null ? r[0] : e.getMouseX(), r != null ? r[1] : e.getMouseY());
        //#endif
    }

    // ---- clics

    //#if MC >= 26.1
    //$$ private static boolean alClic(ScreenEvent.MouseButtonPressed.Pre e) {
    //$$     int b = e.getInfo().button();
    //#if MC >= 26.3
    //$$     b = b == 1 ? 0 : b == 3 ? 1 : b == 2 ? 2 : b - 1; // 26.3 cuenta los botones desde 1 (izquierdo 1, central 2, derecho 3)
    //#endif
    //$$     return clic(e.getScreen(), e.getMouseX(), e.getMouseY(), b, e.getInfo().hasAltDown(), e.getInfo().hasShiftDown());
    //$$ }
    //#else
    private static void alClic(ScreenEvent.MouseButtonPressed.Pre e) {
        if (clic(e.getScreen(), e.getMouseX(), e.getMouseY(), e.getButton(), Screen.hasAltDown(), CoreScreen.shift())) {
            e.setCanceled(true);
        }
    }
    //#endif

    /** Un clic en la pantalla. Devuelve true si era para los cofres (y entonces Minecraft ya no lo recibe). */
    private static boolean clic(Screen s, double x, double y, int boton, boolean alt, boolean shift) {
        if (s != pantalla || !(s instanceof AbstractContainerScreen<?> acs)) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return false;
        }
        if (caja != null) {
            boolean dentro = x >= caja.getX() && x < caja.getX() + caja.getWidth() && y >= caja.getY() && y < caja.getY() + caja.getHeight();
            if (dentro && boton == 1) {
                // clic derecho: borrar lo que se buscaba
                caja.setValue("");
                return true;
            }
            if (!dentro && caja.isFocused()) {
                // un clic fuera de la cajita: se deja de escribir (si no, los números seguirían entrando en ella)
                caja.setFocused(false);
                s.setFocused(null);
            }
        }
        int mx = (int) Math.floor(x) - acs.getGuiLeft(), my = (int) Math.floor(y) - acs.getGuiTop();
        int[] v = vista(acs);
        if (v != null && boton == 0) {
            int[] b = dondeBarra(acs, v);
            if (mx >= b[0] - 1 && mx < b[0] + BARRA_ANCHO + 1 && my >= b[1] && my < b[1] + b[2]) {
                // clic en la barra: la vista salta a esa altura
                int mango = Math.max(10, b[2] * v[1] / v[0]);
                irAFila(Math.round((my - b[1] - mango / 2F) * (v[0] - v[1]) / Math.max(1, b[2] - mango)));
                Ui.click(1F);
                return true;
            }
        }
        if (boton == 0) {
            for (Boton b : botones) {
                if (tiene(b, acs, mx, my)) {
                    pulsar(b.que, shift);
                    return true;
                }
            }
        }
        if (boton == 0 && alt) {
            Slot sl = acs.getSlotUnderMouse();
            if (sl != null && sl.container == mc.player.getInventory() && sl.getContainerSlot() >= 0 && sl.getContainerSlot() < 36) {
                candado(sl.getContainerSlot());
                return true;
            }
        }
        return false;
    }

    /** Hace lo de un botón (con Shift, "guardar" pasa a "guardar todo"). */
    public static void pulsar(String que, boolean shift) {
        CompoundTag t = new CompoundTag();
        t.putString("que", que.equals("guardar") && shift ? "guardar_todo" : que);
        ClientData.send(Cofres.ACCION, t);
        Ui.click(1F);
    }

    /** Bloquea o suelta un espacio del inventario (0 a 35). */
    public static void candado(int espacio) {
        candados ^= 1L << espacio;
        candadosListos = true;
        CompoundTag t = new CompoundTag();
        t.putString("que", "candado");
        t.putInt("espacio", espacio);
        ClientData.send(Cofres.ACCION, t);
        Ui.click(Cofres.bloqueado(candados, espacio) ? 1.6F : 0.8F);
    }

    // ---- buscar

    /** (Pruebas y teclas) Pone lo que se busca en la cajita de la pantalla abierta. */
    public static void buscar(String que) {
        texto = que == null ? "" : que;
        if (caja != null) {
            caja.setValue(texto);
        }
    }

    /** Los botones de la pantalla abierta (vacío si no lleva). */
    public static List<Boton> botones() {
        return botones;
    }

    public static boolean bloqueado(int espacio) {
        return Cofres.bloqueado(candados, espacio);
    }

    /** Minúsculas y sin acentos: "Lingote de Hierro" y "hierro" se encuentran igual. */
    public static String limpio(String s) {
        String n = java.text.Normalizer.normalize(s == null ? "" : s, java.text.Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder(n.length());
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if (Character.getType(c) != Character.NON_SPACING_MARK) {
                sb.append(c);
            }
        }
        return sb.toString().toLowerCase(Locale.ROOT).trim();
    }

    /**
     * ¿Este objeto es lo que se busca? Cada palabra tiene que estar en el nombre; una palabra con @ busca por mod ("@navidad").
     * {@code busca} ya viene de {@link #limpio}.
     */
    public static boolean coincide(ItemStack st, String busca) {
        if (st == null || st.isEmpty()) {
            return false;
        }
        String nombre = null, mod = null;
        for (String p : busca.split(" ")) {
            if (p.isEmpty()) {
                continue;
            }
            if (p.charAt(0) == '@') {
                if (mod == null) {
                    String id = Plat.itemId(st.getItem());
                    mod = id.substring(0, Math.max(0, id.indexOf(':')));
                }
                if (!mod.contains(p.substring(1))) {
                    return false;
                }
            } else {
                if (nombre == null) {
                    nombre = limpio(st.getHoverName().getString());
                }
                if (!nombre.contains(p)) {
                    return false;
                }
            }
        }
        return true;
    }
}
