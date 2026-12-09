package com.axeliscore.juego.client;

import com.axeliscore.plat.client.CoreScreen;
import com.axeliscore.plat.client.G;
import com.axeliscore.plat.client.Screens;
import com.axeliscore.ui.Theme;
import com.axeliscore.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * (Cliente) Base de los minijuegos de habilidad del Core: un panel abajo de la pantalla (el mundo se sigue viendo y no se pausa), una
 * cuenta "3, 2, 1, ¡Ya!", letreros que saltan ("¡Perfecto!", "Bien", "Fallo"), la racha, una barra de avance y, al final, las estrellas
 * que se ganaron (de 1 a 5). Cada juego dibuja lo suyo en {@link #dibujarJuego} y recibe las teclas en {@link #accion}.
 * <pre>
 * Minijuego.abrir(new BarraPunto().intentos(3).nombre(Component.literal("Vendimia")).icono(uvas)
 *         .alTerminar(r -&gt; ClientData.send("mimod:vendimia", ...r.puntaje()...)));
 * </pre>
 * Juegos listos: {@link BarraPunto} (parar en la zona), {@link Ritmo} (al compás), {@link Aguja} (mantener en la zona y cortar a tiempo)
 * y {@link Secuencia} (teclas que llegan con anillos, para trucos). El resultado llega una sola vez: también si se sale con Esc
 * ({@link Resultado#cancelado()}).
 */
public abstract class Minijuego extends CoreScreen {
    /** Lo que salió: puntaje de 0 a 1, estrellas de 1 a 5 y cuántos aciertos perfectos, buenos y fallos hubo. */
    public record Resultado(float puntaje, int estrellas, int perfectos, int buenos, int fallos, boolean cancelado) {
        public static Resultado salir() {
            return new Resultado(0, 0, 0, 0, 0, true);
        }
    }

    /**
     * Algo que pasó en el juego, al momento (para que el mod haga sonidos, partículas o animaciones): {@code tipo} es "perfecto", "bien",
     * "fallo", "corte" o el que use cada juego; {@code indice} el intento o paso; {@code precision} de 0 a 1; {@code tecla} la que se apretó.
     */
    public record Evento(String tipo, int indice, float precision, int tecla) {
    }

    /** Teclas (códigos GLFW de siempre) y botones del mouse como "teclas" negativas. */
    public static final int ESPACIO = 32, TECLA_E = 69, TECLA_W = 87, TECLA_A = 65, TECLA_S = 83, TECLA_D = 68, CLIC = -1, CLIC_DER = -2,
            ESC = 256;

    protected Theme tema = Theme.MADERA;
    protected Component nombre = Component.empty();
    protected Component ayuda = Component.empty();
    protected ItemStack icono = ItemStack.EMPTY;
    private Consumer<Resultado> fin = r -> {
    };
    private Consumer<Evento> eventos = e -> {
    };
    private long inicio;
    /** Segundos de la cuenta antes de empezar. */
    protected float cuenta = 1.6F;
    private Resultado resultado;
    private long resultadoEn;
    private boolean avisado;
    protected int perfectos, buenos, fallos, racha, mejorRacha;
    private final List<Pop> pops = new ArrayList<>();
    private float sacudida;
    private long sacudidaEn;
    /** El panel: ancho y alto (se acomoda abajo y al centro). */
    protected int pw = 286, ph = 98;
    protected int px, py;
    /** Panel bajito pegado abajo (para juegos donde hay que ver la escena, como un show con la cámara de cine). */
    protected boolean compacto;
    private int ultimaCuenta = 99;

    private record Pop(String texto, int color, long en, float x, float y, float escala) {
    }

    protected Minijuego() {
        super(Component.literal("minijuego"));
    }

    // ------------------------------------------------------------------------------------------------ configuración

    @SuppressWarnings("unchecked")
    private <T extends Minijuego> T yo() {
        return (T) this;
    }

    public <T extends Minijuego> T tema(Theme t) {
        tema = t;
        return yo();
    }

    public <T extends Minijuego> T nombre(Component c) {
        nombre = c;
        return yo();
    }

    /** Una línea de ayuda debajo del panel ("Espacio: pisar · Esc: salir"). */
    public <T extends Minijuego> T ayuda(Component c) {
        ayuda = c;
        return yo();
    }

    /** Panel bajito pegado al borde de abajo: deja ver la escena (la ayuda sale arriba del panel solo al empezar). */
    public <T extends Minijuego> T compacto() {
        compacto = true;
        pw = 300;
        ph = 66;
        return yo();
    }

    public <T extends Minijuego> T icono(ItemStack st) {
        icono = st == null ? ItemStack.EMPTY : st.copy();
        return yo();
    }

    public <T extends Minijuego> T alTerminar(Consumer<Resultado> c) {
        fin = c;
        return yo();
    }

    public <T extends Minijuego> T alEvento(Consumer<Evento> c) {
        eventos = c;
        return yo();
    }

    /** Se juega solo y perfecto (para demostraciones y las pruebas con fotos). */
    protected boolean demo;

    public <T extends Minijuego> T demo(boolean d) {
        demo = d;
        return yo();
    }

    /** Segundos de la cuenta "3, 2, 1" (0 = empieza de una vez). */
    public <T extends Minijuego> T cuenta(float s) {
        cuenta = Math.max(0, s);
        return yo();
    }

    /** Abre el minijuego. */
    public static void abrir(Minijuego m) {
        Screens.open(m);
    }

    /** ¿Hay un minijuego abierto? */
    public static boolean abierto() {
        return Screens.current() instanceof Minijuego;
    }

    // ------------------------------------------------------------------------------------------------ lo que hace cada juego

    /** Dibuja el juego dentro del panel (x, y, ancho, alto ya sin el encabezado). {@code t} en segundos desde "¡Ya!". */
    protected abstract void dibujarJuego(G g, float t, int x, int y, int w, int h);

    /** Una tecla o botón (ver {@link #ESPACIO}...); {@code soltar} = se dejó de apretar. */
    protected abstract void accion(int tecla, boolean soltar);

    /** Cada cuadro mientras se juega (para lo que se pasa de tiempo). */
    protected void avanzar(float t) {
    }

    /** Avance del juego de 0 a 1 (la barrita de arriba). */
    protected abstract float avance();

    // ------------------------------------------------------------------------------------------------ ayudas para los juegos

    /** Segundos desde "¡Ya!" (negativo durante la cuenta). */
    protected float t() {
        return inicio == 0 ? -cuenta : (System.currentTimeMillis() - inicio) / 1000F - cuenta;
    }

    protected boolean jugando() {
        return resultado == null && t() >= 0;
    }

    /** Califica un acierto: precision 1 = perfecto. Cuenta la racha, salta el letrero y avisa al mod. */
    protected void calificar(String tipo, int indice, float precision, int tecla) {
        switch (tipo) {
            case "perfecto" -> {
                perfectos++;
                racha++;
                pop(Component.translatable("axelis_core.juego.perfecto").getString(), 0xFFFFD35A, 1.4F);
                sonar(SoundEvents.NOTE_BLOCK_BELL.value(), 1.5F + Math.min(0.5F, racha * 0.05F));
            }
            case "bien" -> {
                buenos++;
                racha++;
                pop(Component.translatable("axelis_core.juego.bien").getString(), 0xFF8EF08A, 1.15F);
                sonar(SoundEvents.NOTE_BLOCK_PLING.value(), 1.2F);
            }
            case "fallo" -> {
                fallos++;
                racha = 0;
                pop(Component.translatable("axelis_core.juego.fallo").getString(), 0xFFFF6A5A, 1.15F);
                sonar(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F);
                sacudir(1F);
            }
            default -> {
            }
        }
        mejorRacha = Math.max(mejorRacha, racha);
        if (racha > 0 && racha % 5 == 0) {
            pop(Component.translatable("axelis_core.juego.racha", racha).getString(), 0xFF7FE8FF, 1.0F);
        }
        evento(new Evento(tipo, indice, precision, tecla));
    }

    /** Avisa al mod de algo (sin calificar). */
    protected void evento(Evento e) {
        try {
            eventos.accept(e);
        } catch (RuntimeException ex) {
            com.axeliscore.AxelisCore.LOGGER.error("Axelis Core: falló un evento del minijuego", ex);
        }
    }

    /** Un letrero que sube y se desvanece, encima del panel. */
    protected void pop(String texto, int color, float escala) {
        float x = 0.5F + (float) (Math.random() - 0.5) * 0.25F;
        pops.add(new Pop(texto, color, System.currentTimeMillis(), x, 0, escala));
    }

    /** Un letrero en un punto del panel (0..1 a lo ancho y alto). */
    protected void popEn(String texto, int color, float escala, float x, float y) {
        pops.add(new Pop(texto, color, System.currentTimeMillis(), x, y, escala));
    }

    protected void sacudir(float fuerza) {
        sacudida = fuerza;
        sacudidaEn = System.currentTimeMillis();
    }

    protected static void sonar(SoundEvent s, float tono) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, tono));
    }

    protected static void sonar(SoundEvent s, float tono, float volumen) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, tono, volumen));
    }

    /** Termina con un puntaje (0..1): salen las estrellas y luego se cierra solo. */
    protected void terminar(float puntaje) {
        if (resultado != null) {
            return;
        }
        float p = Math.max(0, Math.min(1, puntaje));
        resultado = new Resultado(p, estrellas(p), perfectos, buenos, fallos, false);
        resultadoEn = System.currentTimeMillis();
        sonar(resultado.estrellas() >= 4 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.EXPERIENCE_ORB_PICKUP, resultado.estrellas() >= 4 ? 1.2F
                : 0.8F + resultado.estrellas() * 0.1F, 0.7F);
    }

    /** Estrellas (1..5) para un puntaje. */
    public static int estrellas(float p) {
        return p >= 0.88F ? 5 : p >= 0.72F ? 4 : p >= 0.55F ? 3 : p >= 0.35F ? 2 : 1;
    }

    /** Nombre de una tecla para mostrarla. */
    public static String tecla(int k) {
        return switch (k) {
            case ESPACIO -> Component.translatable("axelis_core.juego.espacio").getString();
            case CLIC -> Component.translatable("axelis_core.juego.clic").getString();
            case CLIC_DER -> Component.translatable("axelis_core.juego.clic_der").getString();
            case 265 -> "↑";
            case 264 -> "↓";
            case 263 -> "←";
            case 262 -> "→";
            default -> k >= 32 && k < 127 ? String.valueOf((char) k) : "?";
        };
    }

    /** Dibuja una tecla como botoncito (centrada en cx, cy). */
    protected static void teclaDibujo(G g, int k, int cx, int cy, int color, float escala) {
        String s = tecla(k);
        int w = Math.max(14, Ui.font().width(s) + 8);
        g.push();
        g.translate(cx, cy, 0);
        g.scale(escala, escala, 1);
        if (com.axeliscore.ui.Axelis.activo()) {
            // estilo Axelis: tecla de cristal con línea fina, del color que pida el juego
            int tw = com.axeliscore.ui.Axelis.ancho(s) + 8;
            g.fill(-tw / 2, -7, tw / 2, 7, Ui.alpha(com.axeliscore.ui.Axelis.TINTA, 0.85F));
            com.axeliscore.ui.Axelis.marco(g, -tw / 2, -7, tw, 14, color | 0xFF000000);
            com.axeliscore.ui.Axelis.texto(g, s, -com.axeliscore.ui.Axelis.ancho(s) / 2, -3, color | 0xFF000000);
            g.pop();
            return;
        }
        Ui.round(g, -w / 2 - 1, -8, w + 2, 16, 0xFF000000);
        Ui.round(g, -w / 2, -7, w, 14, color);
        g.fill(-w / 2 + 1, -6, w / 2 - 1, -5, 0x55FFFFFF);
        g.fill(-w / 2 + 1, 4, w / 2 - 1, 6, 0x44000000);
        g.drawString(Ui.font(), s, -Ui.font().width(s) / 2, -4, 0xFF1A1208, false);
        g.pop();
    }

    // ------------------------------------------------------------------------------------------------ pantalla

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void draw(G g, int mx, int my, float pt) {
        // estilo Axelis (tema(Theme.AXELIS)): mientras se dibuja, todo el texto sale con las letras propias
        boolean ax = tema != null && tema.axelis;
        if (ax) {
            com.axeliscore.ui.Axelis.entrar();
        }
        try {
            dibujar(g, ax);
        } finally {
            if (ax) {
                com.axeliscore.ui.Axelis.salir();
            }
        }
    }

    private void dibujar(G g, boolean ax) {
        long ahora = System.currentTimeMillis();
        if (inicio == 0) {
            inicio = ahora;
        }
        float t = t();
        if (resultado == null && t >= 0) {
            avanzar(t);
        }
        px = (width - pw) / 2;
        py = compacto ? height - ph - 4 : height - ph - 40;
        float abrir = Math.min(1, (ahora - inicio) / 260F);
        int dy = (int) ((1 - Ui.pop(abrir)) * 40);
        int sx = 0, sy = 0;
        float k = 1 - (ahora - sacudidaEn) / 300F;
        if (k > 0 && sacudida > 0) {
            sx = (int) (Math.sin(ahora * 0.09) * 4 * sacudida * k);
            sy = (int) (Math.cos(ahora * 0.13) * 2 * sacudida * k);
        }
        g.push();
        g.translate(sx, sy + dy, 0);
        Ui.panel(g, px, py, pw, ph, tema, abrir);
        // encabezado: ícono, nombre, racha y barra de avance
        int hx = px + 8;
        if (!icono.isEmpty()) {
            g.renderItem(icono, px + 6, py + 6);
            hx = px + 26;
        }
        if (ax) {
            com.axeliscore.ui.Axelis.negra(g, nombre.getString(), hx, py + 7, tema.title);
        } else {
            g.drawString(Ui.font(), nombre, hx, py + 9, tema.title, true);
        }
        if (racha >= 2) {
            String r = Component.translatable("axelis_core.juego.racha_corta", racha).getString();
            g.drawString(Ui.font(), r, px + pw - 10 - Ui.font().width(r), py + 9, Ui.mix(tema.accent, 0xFFFFFFFF,
                    0.3F + 0.3F * (float) Math.sin(ahora / 120.0)), true);
        }
        int bx0 = px + 8, bx1 = px + pw - 8;
        int bx = bx0 + (int) ((bx1 - bx0) * Math.max(0, Math.min(1, avance())));
        if (ax) {
            // el avance: una línea fina y un diamante que la recorre
            g.fill(bx0, py + 21, bx1, py + 22, Ui.alpha(com.axeliscore.ui.Axelis.BLANCO, 0.25F));
            g.fill(bx0, py + 21, bx, py + 22, com.axeliscore.ui.Axelis.ORO);
            com.axeliscore.ui.Axelis.diamante(g, bx, py + 21, 2, com.axeliscore.ui.Axelis.ORO, 1F);
        } else {
            g.fill(bx0, py + 20, bx1, py + 22, 0x66000000);
            g.fill(bx0, py + 20, bx, py + 22, tema.accent);
        }
        dibujarJuego(g, t, px + 8, py + 26, pw - 16, ph - 32);
        g.pop();
        // ayuda debajo (en compacto, arriba del panel y solo al empezar), partida en renglones si no cabe
        if (!ayuda.getString().isEmpty() && (!compacto || t < 2.5F)) {
            var lineas = Ui.font().split(ax ? com.axeliscore.ui.Axelis.fina(ayuda) : ayuda, Math.min(width - 16, Math.max(pw + 80, 320)));
            int ly = compacto ? py - 4 - lineas.size() * 10 + dy : py + ph + 6 + dy;
            int a = compacto ? (int) (0xCC * Math.max(0, Math.min(1, (2.5F - t) / 0.6F))) : 0xCC;
            if (a > 4) {
                for (var l : lineas) {
                    if (ax) {
                        // va sobre el mundo: una franja oscura detrás para que se lea
                        int lw = Ui.font().width(l);
                        g.fill((width - lw) / 2 - 4, ly - 1, (width + lw) / 2 + 4, ly + 9, Ui.alpha(com.axeliscore.ui.Axelis.TINTA, 0.55F * a / 204F));
                    }
                    g.drawString(Ui.font(), l, (width - Ui.font().width(l)) / 2, ly, (a << 24) | 0xFFFFFF, true);
                    ly += 10;
                }
            }
        }
        // cuenta
        if (t < 0 && resultado == null) {
            int n = (int) Math.ceil(-t / (cuenta / 3F));
            if (n != ultimaCuenta) {
                ultimaCuenta = n;
                sonar(SoundEvents.NOTE_BLOCK_HAT.value(), 1.0F + (3 - n) * 0.1F);
            }
            float f = 1 - ((-t) % (cuenta / 3F)) / (cuenta / 3F);
            grande(g, String.valueOf(Math.max(1, n)), width / 2, py - 26, 0xFFFFFFFF, 2.2F + f * 0.8F, 1 - f * 0.3F);
        } else if (t < 0.5F && resultado == null) {
            if (ultimaCuenta != 0) {
                ultimaCuenta = 0;
                sonar(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2F);
            }
            grande(g, Component.translatable("axelis_core.juego.ya").getString(), width / 2, py - 26, 0xFFFFD35A, 3.0F - t * 1.5F, 1 - t * 2);
        }
        // letreros
        for (int i = pops.size() - 1; i >= 0; i--) {
            Pop p = pops.get(i);
            float e = (ahora - p.en()) / 900F;
            if (e >= 1) {
                pops.remove(i);
                continue;
            }
            float x = px + pw * p.x(), y = p.y() == 0 ? py - 8 - e * 22 : py + ph * p.y() - e * 18;
            float esc = p.escala() * (e < 0.15F ? Ui.pop(e / 0.15F) : 1);
            grande(g, p.texto(), (int) x, (int) y, p.color(), esc, 1 - e * e);
        }
        // final: estrellas
        if (resultado != null) {
            float e = (ahora - resultadoEn) / 1000F;
            int cx = width / 2, cy = py - 30;
            float fa = Math.min(1F, e * 3);
            if (ax) {
                g.fill(px, cy - 16, px + pw, cy + 18, Ui.alpha(com.axeliscore.ui.Axelis.TINTA, 0.72F * fa));
                com.axeliscore.ui.Axelis.guia(g, px, px + pw, cy - 16, fa, true);
                com.axeliscore.ui.Axelis.guia(g, px, px + pw, cy + 18, fa, true);
            } else {
                g.fill(px, cy - 16, px + pw, cy + 18, Ui.alpha(0xFF000000, Math.min(0.6F, e * 2)));
            }
            for (int i = 0; i < 5; i++) {
                float ei = (e - i * 0.12F) / 0.25F;
                if (ei <= 0) {
                    continue;
                }
                boolean llena = i < resultado.estrellas();
                float s = 1.8F * Ui.pop(Math.min(1, ei));
                if (ax) {
                    // la calificación en diamantes: dorado el ganado, hueco el que faltó
                    int r = Math.round(5 * Ui.pop(Math.min(1, ei)));
                    if (llena) {
                        com.axeliscore.ui.Axelis.diamante(g, cx + (i - 2) * 22, cy - 4, r, com.axeliscore.ui.Axelis.ORO, 1F);
                    } else {
                        com.axeliscore.ui.Axelis.diamanteHueco(g, cx + (i - 2) * 22, cy - 4, r, com.axeliscore.ui.Axelis.GRIS, 1F);
                    }
                } else {
                    grande(g, "★", cx + (i - 2) * 22, cy - 4, llena ? 0xFFFFD35A : 0xFF4A4A4A, s, 1);
                }
            }
            String q = Component.translatable("axelis_core.juego.estrellas." + resultado.estrellas()).getString();
            if (e > 0.7F) {
                g.drawString(Ui.font(), q, cx - Ui.font().width(q) / 2, cy + 8, 0xFFFFFFFF, true);
            }
            if (e > 1.9F && !avisado) {
                avisar(resultado);
                Screens.close();
            }
        }
    }

    /** Texto grande centrado con sombra (para la cuenta y los letreros). */
    protected static void grande(G g, String s, int cx, int cy, int color, float escala, float alfa) {
        if (alfa <= 0.02F) {
            return;
        }
        g.push();
        g.translate(cx, cy, 0);
        if (com.axeliscore.ui.Axelis.activo()) {
            // estilo Axelis: letra Negra con contorno (es más gruesa: un poco más chica)
            g.scale(escala * 0.8F, escala * 0.8F, 1);
            Component c = com.axeliscore.ui.Axelis.negra(s);
            com.axeliscore.ui.Axelis.contorno(g, c, -Ui.font().width(c) / 2, -5, color | 0xFF000000, Math.min(1, alfa));
            g.pop();
            return;
        }
        g.scale(escala, escala, 1);
        int w = Ui.font().width(s);
        g.drawString(Ui.font(), s, -w / 2, -4, Ui.alpha(color, Math.min(1, alfa)), true);
        g.pop();
    }

    private void avisar(Resultado r) {
        if (avisado) {
            return;
        }
        avisado = true;
        try {
            fin.accept(r);
        } catch (RuntimeException ex) {
            com.axeliscore.AxelisCore.LOGGER.error("Axelis Core: falló el final del minijuego", ex);
        }
    }

    @Override
    public void removed() {
        super.removed();
        // si se cerró de otra forma (Esc, otra pantalla, morir): cuenta como salir
        avisar(resultado != null ? resultado : Resultado.salir());
    }

    @Override
    protected boolean onKey(int key, int scan, int mods) {
        if (key == ESC) {
            Screens.close();
            return true;
        }
        if (jugando()) {
            accion(key, false);
        }
        return true;
    }

    @Override
    protected boolean onKeyRelease(int key, int scan, int mods) {
        if (jugando()) {
            accion(key, true);
        }
        return true;
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        if (jugando()) {
            accion(b == 0 ? CLIC : CLIC_DER, false);
        }
        return true;
    }

    @Override
    protected boolean onRelease(double x, double y, int b) {
        if (jugando()) {
            accion(b == 0 ? CLIC : CLIC_DER, true);
        }
        return true;
    }
}
