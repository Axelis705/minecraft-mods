package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.Config;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * La pantalla de inicio de Axelis Studio. Entrada: se abre un portal, de él cae el logo, caen las letras una por una, todo se mueve a la
 * izquierda, aterriza un Pokémon y caen los botones. Un clic o una tecla la salta, y al volver al menú solo se ve el final. El botón Jugar entra
 * directo al servidor de la config; si no hay ninguno puesto, abre tus mundos.
 */
public final class PantallaInicio extends Screen {
    private static final ResourceLocation TITULO = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/gui/titulo.png");
    private static final int TW = 256;
    private static final int TH = 64;
    /** Dónde está cada letra de AXELIS en titulo.png: x y ancho (lo calcula herramientas/titulo.py). */
    private static final int[][] LETRAS = {{44, 30}, {74, 30}, {104, 30}, {134, 30}, {164, 20}, {184, 30}};
    private static final int CORTE = 41;

    // ---- tiempos de la entrada, en segundos
    private static final float CAE_LOGO = 1.0f;
    private static final float TOCA_LOGO = 1.55f;
    private static final float LETRA_1 = 1.8f;
    private static final float ENTRE_LETRAS = 0.16f;
    private static final float CAIDA = 0.38f;
    private static final float ESTUDIO = 3.1f;
    private static final float MUEVE = 3.9f;
    private static final float BOTONES = 4.3f;
    private static final float FIN = 5.6f;
    /** Cuando el Pokémon entra volando; aterriza justo al caer los botones. */
    static final float APARECE = 3.2f;

    /** Las letras suenan como una escala que sube (pentatónica). */
    private static final float[] TONOS = {0.8f, 0.9f, 1f, 1.2f, 1.35f, 1.6f};

    private static boolean yaVista;

    /** turno: el 0 es el de más arriba; caen primero los de abajo, para que ninguno atraviese a otro. */
    private record Boton(Button b, int y, int turno) {
    }

    private final List<Boton> botones = new ArrayList<>();
    private long inicio = -1;
    private int sonados;

    public PantallaInicio() {
        super(Component.literal("Axelis Studio"));
    }

    // ------------------------------------------------------------------ botones

    @Override
    protected void init() {
        botones.clear();
        int bw = Math.round(Mth.clamp(width * 0.36f, 130, 210));
        int medio = (bw - 6) / 2;
        int x = Math.round(lado()) - bw / 2;
        int y = Math.round(arribaTitulo() + TH * escala(1) + 12);
        poner(new BotonAxelis(x, y, bw, 30, "Jugar", BotonAxelis.Tipo.JUGAR, b -> jugar()), 0);
        poner(new BotonAxelis(x, y + 36, medio, 23, "Opciones", BotonAxelis.Tipo.OPCIONES, b -> minecraft.setScreen(new OptionsScreen(this, minecraft.options))), 1);
        poner(new BotonAxelis(x + bw - medio, y + 36, medio, 23, "Salir", BotonAxelis.Tipo.SALIR, b -> minecraft.stop()), 2);
    }

    // ---- dónde queda todo cuando termina la entrada: una columna a la izquierda; a la derecha, los Pokémon

    private float lado() {
        return width * 0.235f;
    }

    /** Tamaño del título: 0 = grande y al centro (entrada), 1 = en su columna. */
    private float escala(float quieto) {
        float grande = Math.min(1.6f, width * 0.8f / 175f);
        // en reposo, cada punto de las letras mide un número entero de píxeles: así todas quedan parejas
        float gs = Logo.escala();
        float chico = Math.max(1f, Mth.floor(Math.min(1.7f, width * 0.43f / 175f) * gs) / gs);
        return Mth.lerp(quieto, grande, chico);
    }

    /** Todo el bloque (logo, letras y botones) va centrado de arriba a abajo. */
    private float arribaTitulo() {
        float alto = 54 + TH * escala(1) + 12 + 59;
        return Math.max(4, (height - alto) / 2f - 4) + 54;
    }

    private void poner(Button b, int turno) {
        b.visible = false;
        botones.add(new Boton(b, b.getY(), turno));
        addRenderableWidget(b);
    }

    /** Con servidor en la config entra directo. Sin servidor (mientras se arma el mapa) abre tus mundos; con Mayús, el menú clásico. */
    private void jugar() {
        if (hasShiftDown()) {
            AxelismonClient.clasicoUnaVez = true;
            minecraft.setScreen(new TitleScreen());
            return;
        }
        Config c = Config.actual;
        if (c.servidorDireccion == null || c.servidorDireccion.isBlank()) {
            minecraft.setScreen(new SelectWorldScreen(this));
            return;
        }
        String nombre = c.servidorNombre == null || c.servidorNombre.isBlank() ? "Servidor de Axelis" : c.servidorNombre;
        ServerData datos = new ServerData(nombre, c.servidorDireccion.trim(), ServerData.Type.OTHER);
        ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(datos.ip), datos, false, null);
    }

    // ------------------------------------------------------------------ tiempo

    private float tiempo() {
        // el reloj empieza cuando se va la pantalla de carga, para que no se pierda el portal
        if (inicio < 0) {
            if (minecraft.getOverlay() != null) {
                return 0;
            }
            inicio = Util.getMillis();
            if (yaVista || !Config.actual.animaciones) {
                saltar();
            }
        }
        float t = (Util.getMillis() - inicio) / 1000f;
        if (t >= FIN) {
            yaVista = true;
        }
        return t;
    }

    private void saltar() {
        inicio = Util.getMillis() - (long) (BOTONES * 1000);
        sonados = 99;
        yaVista = true;
    }

    private boolean enEntrada() {
        return inicio < 0 || (Util.getMillis() - inicio) / 1000f < BOTONES;
    }

    @Override
    public boolean mouseClicked(double x, double y, int boton) {
        if (enEntrada()) {
            if (inicio >= 0) {
                saltar();
            }
            return true;
        }
        if (enNombre(x, y)) {
            Pagina.abrir(this);
            return true;
        }
        return super.mouseClicked(x, y, boton) || Fondo.propio() && Fondo.clic(x, y);
    }

    /** "Axelis Studio", abajo a la izquierda: abre la página. */
    private boolean enNombre(double x, double y) {
        return Pagina.hay() && x >= 4 && x < 24 + font.width("Axelis Studio") && y >= height - 19 && y < height - 3;
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modos) {
        if (enEntrada()) {
            if (inicio >= 0) {
                saltar();
            }
            return true;
        }
        return super.keyPressed(tecla, codigo, modos);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    // ------------------------------------------------------------------ curvas

    private static float paso(float t, float desde, float dura) {
        return Mth.clamp((t - desde) / dura, 0f, 1f);
    }

    private static float suave(float p) {
        return p * p * (3 - 2 * p);
    }

    /** Cae y rebota dos veces: 0 arriba, 1 en su lugar. */
    private static float rebote(float p) {
        if (p < 1 / 2.75f) {
            return 7.5625f * p * p;
        } else if (p < 2 / 2.75f) {
            p -= 1.5f / 2.75f;
            return 7.5625f * p * p + 0.75f;
        } else if (p < 2.5f / 2.75f) {
            p -= 2.25f / 2.75f;
            return 7.5625f * p * p + 0.9375f;
        }
        p -= 2.625f / 2.75f;
        return 7.5625f * p * p + 0.984375f;
    }

    private void sonar(int numero, float t, float cuando, String s, float tono, float volumen) {
        if (sonados == numero && t >= cuando) {
            sonados++;
            Sonidos.tocar(s, tono, volumen);
        }
    }

    // ------------------------------------------------------------------ dibujo

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        float t = tiempo();
        // empieza casi de noche y amanece cuando todo se acomoda
        float dia = suave(paso(t, ESTUDIO, 1.0f));
        boolean propio = Fondo.propio();
        g.pose().pushPose();
        temblor(g, t);
        if (propio) {
            Fondo.dibujar(g, width, height, t);
        } else {
            renderPanorama(g, pt);
        }
        g.pose().popPose();
        int arriba = (int) Mth.lerp(dia, 215, propio ? 0 : 60);
        int abajo = (int) Mth.lerp(dia, 200, propio ? 0 : 140);
        if (arriba > 3 || abajo > 3) {
            g.fillGradient(0, 0, width, height, (arriba << 24) | 0x07030F, (abajo << 24) | 0x160A2A);
        }
        // la columna de la izquierda se oscurece poco a poco para que el título y los botones resalten
        float col = suave(paso(t, MUEVE, 0.7f));
        int hasta = (int) (width * 0.56f);
        for (int i = 0; i < 48; i++) {
            float f = 1 - i / 48f;
            int a = (int) (150 * col * f * f * (3 - 2 * f));
            if (a > 3) {
                g.fill(hasta * i / 48, 0, hasta * (i + 1) / 48, height, a << 24 | 0x1B0B36);
            }
        }
    }

    /** El golpe del logo y la caída de las letras sacuden la pantalla. */
    private static void temblor(GuiGraphics g, float t) {
        float f = golpe(t, TOCA_LOGO, 0.45f, 5f) + (Fondo.propio() ? Fondo.golpe() : 0);
        for (int i = 0; i < LETRAS.length; i++) {
            f += golpe(t, LETRA_1 + i * ENTRE_LETRAS + CAIDA * 0.8f, 0.16f, 1.6f);
        }
        if (f > 0.02f && Config.actual.animaciones) {
            g.pose().translate(Mth.sin(t * 97) * f, Mth.cos(t * 83) * f, 0);
        }
    }

    private static float golpe(float t, float cuando, float dura, float fuerza) {
        float p = (t - cuando) / dura;
        return p < 0 || p > 1 ? 0 : fuerza * (1 - p) * (1 - p);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        float t = tiempo();
        for (Boton b : botones) {
            float p = paso(t, BOTONES + (2 - b.turno()) * 0.16f, 0.42f);
            b.b().visible = p > 0;
            // caen de abajo hacia arriba y casi sin rebote, para que ninguno cruce por encima de otro
            float q = p - 1;
            float cae = 1 + 1.6f * q * q * q + 0.6f * q * q;
            b.b().setY(Math.round(Mth.lerp(cae, -40f, b.y())));
        }
        super.render(g, mx, my, pt);

        g.pose().pushPose();
        temblor(g, t);
        float lado = suave(paso(t, MUEVE, 0.7f));
        float cx = Mth.lerp(lado, width * 0.5f, lado());
        float esc = escala(lado);
        float yTitulo = Mth.lerp(lado, height * 0.5f - 8, arribaTitulo());
        float yLogo = yTitulo - Mth.lerp(lado, 36, 30);
        float yPortal = Math.max(34, height * 0.5f - 92);

        if (!Fondo.propio()) {
            estrellas(g, t);
        }
        float portal = suave(paso(t, 0.1f, 0.8f)) * (1 - suave(paso(t, 2.0f, 0.8f)));
        if (portal > 0.01f) {
            portal(g, width * 0.5f, yPortal, 34 * portal, t);
        }
        // rayos de luz girando detrás del logo
        rayos(g, cx, yLogo, t, suave(paso(t, TOCA_LOGO, 0.4f)) * (1 - 0.55f * lado));
        // onda del golpe
        onda(g, cx, yLogo, (t - TOCA_LOGO) / 0.6f, width * 0.45f);
        onda(g, cx, yLogo, (t - TOCA_LOGO - 0.1f) / 0.7f, width * 0.3f);
        onda(g, cx, yTitulo + 30, (t - ESTUDIO - 0.45f) / 0.8f, width * 0.6f);

        // el logo cae del portal girando sobre sí mismo
        float pl = paso(t, CAE_LOGO, 0.95f);
        if (pl > 0) {
            float y = Mth.lerp(rebote(pl), yPortal, yLogo) + (t > FIN ? Mth.sin(t * 1.6f) * 2 : 0);
            float giro = pl < 1 ? Math.max(0.08f, Math.abs(Mth.cos((1 - pl) * 9.42f))) : 1;
            float s = Mth.clamp(pl * 4, 0.2f, 1f);
            g.pose().pushPose();
            g.pose().translate(cx, y, 0);
            g.pose().scale(giro * s, s, 1);
            Logo.grande(g);
            g.pose().popPose();
            chispas(g, cx, yLogo + 22, t - TOCA_LOGO, 60, 11);
        }

        // AXELIS: cada letra cae por su cuenta
        for (int i = 0; i < LETRAS.length; i++) {
            float sale = LETRA_1 + i * ENTRE_LETRAS;
            float p = paso(t, sale, CAIDA * 2.2f);
            if (p <= 0) {
                continue;
            }
            float lx = cx + (LETRAS[i][0] - TW / 2f) * esc;
            float y = Mth.lerp(rebote(p), -50f, yTitulo);
            // ya en su lugar, una ola muy suave las recorre
            y += t > FIN ? Mth.sin(t * 2f - i * 0.6f) * 1.2f : 0;
            trozo(g, parejo(lx), parejo(y), esc, LETRAS[i][0], 0, LETRAS[i][1], CORTE);
            chispas(g, lx + LETRAS[i][1] * esc / 2, yTitulo + CORTE * esc, t - sale - CAIDA * 0.8f, 16, 31 + i * 7);
        }

        // STUDIO sube desde abajo
        float ps = suave(paso(t, ESTUDIO, 0.5f));
        if (ps > 0) {
            float y = Mth.lerp(ps, height + 10f, yTitulo + CORTE * esc);
            trozo(g, parejo(cx - TW / 2f * esc), parejo(y), esc, 0, CORTE, TW, TH - CORTE);
        }
        // destello que cruza cuando todo queda armado
        float d = paso(t, ESTUDIO + 0.45f, 0.35f);
        if (d > 0 && d < 1) {
            int a = (int) (110 * (1 - d));
            g.fill(0, 0, width, height, (a << 24) | 0xF3E8FF);
        }

        g.pose().popPose();

        int as = (int) (255 * paso(t, BOTONES + 0.4f, 0.6f));
        if (as > 8) {
            Logo.chica(g, 5, height - 17);
            boolean encima = enNombre(mx, my);
            g.drawString(font, "Axelis Studio", 21, height - 15, (as << 24) | (encima ? 0xFFE27A : 0xFFFFFF), true);
            if (encima) {
                g.fill(21, height - 6, 21 + font.width("Axelis Studio"), height - 5, (as << 24) | 0xFFE27A);
            }
        }
        if (t > 0.6f && t < BOTONES && !yaVista) {
            g.drawCenteredString(font, "Clic para saltar", width / 2, height - 14, 0x55FFFFFF);
        }

        sonar(0, t, 0.1f, "portal", 0.9f, 0.7f);
        sonar(1, t, TOCA_LOGO, "logo", 1f, 0.9f);
        for (int i = 0; i < LETRAS.length; i++) {
            sonar(2 + i, t, LETRA_1 + i * ENTRE_LETRAS + CAIDA * 0.8f, "letra", TONOS[i], 0.7f);
        }
        sonar(8, t, ESTUDIO + 0.4f, "final", 1f, 0.75f);
    }

    /** Un aro de luz que se abre desde el centro. */
    private static void onda(GuiGraphics g, float x, float y, float p, float radio) {
        if (p <= 0 || p >= 1) {
            return;
        }
        float r = radio * (1 - (1 - p) * (1 - p));
        int a = (int) (200 * (1 - p));
        for (int i = 0; i < 160; i++) {
            float ang = i / 160f * Mth.TWO_PI;
            for (int k = 0; k < 3; k++) {
                int px = (int) (x + Mth.cos(ang) * (r - k * 3));
                int py = (int) (y + Mth.sin(ang) * (r - k * 3) * 0.55f);
                g.fill(px, py, px + 3, py + 2, (a / (k + 1)) << 24 | (k == 0 ? 0xFFFFFF : 0xC58BFF));
            }
        }
    }

    private static void rayos(GuiGraphics g, float x, float y, float t, float fuerza) {
        if (fuerza <= 0.02f) {
            return;
        }
        for (int i = 0; i < 12; i++) {
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(i * 30 + t * 9));
            int largo = i % 2 == 0 ? 62 : 46;
            for (int k = 0; k < largo; k += 4) {
                int a = (int) (70 * fuerza * (1 - k / (float) largo));
                int m = 1 + k / 9;
                if (a > 3) {
                    g.fill(-m, k, m, k + 4, a << 24 | (i % 2 == 0 ? 0xFFE9A8 : 0xDDB8FF));
                }
            }
            g.pose().popPose();
        }
    }

    /** Al píxel de la pantalla más cercano. */
    private static float parejo(float v) {
        float gs = Logo.escala();
        return Math.round(v * gs) / gs;
    }

    private static void trozo(GuiGraphics g, float x, float y, float esc, int u, int v, int w, int h) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(esc, esc, 1);
        g.blit(TITULO, 0, 0, w, h, u, v, w, h, TW, TH);
        g.pose().popPose();
    }

    /** Un número fijo entre 0 y 1 para cada semilla (las partículas no guardan estado: se calculan con el tiempo). */
    private static float azar(int n) {
        int h = n * 0x9E3779B1;
        h ^= h >>> 15;
        h *= 0x85EBCA77;
        h ^= h >>> 13;
        return (h & 0xFFFF) / 65535f;
    }

    private void estrellas(GuiGraphics g, float t) {
        float ver = 1 - suave(paso(t, ESTUDIO, 1.2f)) * 0.8f;
        for (int i = 0; i < 70; i++) {
            int x = (int) (azar(i) * width);
            int y = (int) (azar(i + 500) * height * 0.8f);
            int a = (int) (190 * ver * (0.4f + 0.6f * Math.abs(Mth.sin(t * (0.6f + azar(i + 900)) + i))));
            g.fill(x, y, x + 1, y + 1, (a << 24) | 0xE9DDFF);
        }
    }

    /** El portal: brazos en espiral que giran, un aro que brilla y chispas que se van hacia el centro. */
    private void portal(GuiGraphics g, float cx, float cy, float radio, float t) {
        int[] tonos = {0x5B1FA8, 0x8A3FE0, 0xB57BFF, 0xE6CCFF};
        for (int brazo = 0; brazo < 5; brazo++) {
            for (int i = 0; i < 46; i++) {
                float f = i / 46f;
                float ang = brazo * 1.2566f + f * 4.2f - t * 3.2f;
                float r = radio * f;
                int x = (int) (cx + Mth.cos(ang) * r * 1.35f);
                int y = (int) (cy + Mth.sin(ang) * r * 0.75f);
                g.fill(x - 1, y - 1, x + 2, y + 2, 0xB0000000 | tonos[(i / 6 + brazo) % 3]);
            }
        }
        for (int i = 0; i < 110; i++) {
            float ang = i / 110f * Mth.TWO_PI;
            float r = radio * (1.02f + 0.05f * Mth.sin(ang * 6 + t * 7));
            int x = (int) (cx + Mth.cos(ang) * r * 1.35f);
            int y = (int) (cy + Mth.sin(ang) * r * 0.75f);
            g.fill(x - 1, y - 1, x + 1, y + 1, 0xFF000000 | tonos[2 + (i % 7 == 0 ? 1 : 0)]);
        }
        for (int i = 0; i < 26; i++) {
            float vida = (t * (0.7f + azar(i + 60) * 0.6f) + azar(i)) % 1f;
            float ang = azar(i + 30) * Mth.TWO_PI + vida * 2;
            float r = radio * (2.1f - 1.6f * vida);
            int x = (int) (cx + Mth.cos(ang) * r * 1.35f);
            int y = (int) (cy + Mth.sin(ang) * r * 0.75f);
            g.fill(x, y, x + 2, y + 2, ((int) (220 * vida) << 24) | 0xD9B3FF);
        }
    }

    private static void chispas(GuiGraphics g, float x, float y, float dt, int cuantas, int semilla) {
        if (dt < 0 || dt > 0.8f) {
            return;
        }
        for (int i = 0; i < cuantas; i++) {
            float ang = Mth.PI + azar(semilla * 97 + i) * Mth.PI;
            float vel = 40 + 80 * azar(semilla * 131 + i);
            int px = (int) (x + Mth.cos(ang) * vel * dt * 1.4f);
            int py = (int) (y + Mth.sin(ang) * vel * dt + 150 * dt * dt);
            int a = (int) (255 * (1 - dt / 0.8f));
            g.fill(px, py, px + 2, py + 2, (a << 24) | (i % 3 == 0 ? 0xFFFFFF : i % 3 == 1 ? 0xFFD45A : 0xC58BFF));
        }
    }
}
