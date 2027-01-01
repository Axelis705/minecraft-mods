package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.MapaIsla;
import com.axelismon.Orilla;
import com.axelismon.RespuestaPayload;
import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * El mapa de la isla: lo que falta por descubrir está bajo las nubes. Se mueve arrastrando y se acerca con la rueda. Cuando se acaba de vencer a un
 * vigía, las nubes se abren desde su torre. Siempre se abre viendo toda la isla.
 */
public final class PantallaMapa extends Screen {
    private static final ResourceLocation ICONOS = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "textures/gui/mapa.png");
    private static final int TORRE = 0;
    private static final int TORRE_SI = 1;
    private static final int GIMNASIO = 2;
    private static final int CURAR = 3;
    private static final int COMERCIAL = 4;
    private static final int CANDADO = 5;
    private static final int FLECHA = 6;
    private static final int BRILLO = 7;
    private static final int BANCO = 8;
    private static final int TIENDA = 9;
    private static final int CASAS = 10;
    private static final int FARO = 11;
    private static final int PARADA = 12;
    private static final int PARADA_NO = 13;
    private static final int CAMPAMENTO = 14;
    private static final int RUINA = 15;
    private static final int AYUNTAMIENTO = 16;
    private static final int ATLAS = 272;

    private record Marca(int icono, int x, int z, int zona, String texto) {
        /** Está fuera de la ciudad: se ve aunque la ciudad siga cerrada, y desde más lejos. */
        boolean afuera() {
            return icono == CAMPAMENTO || icono == RUINA;
        }
    }

    private static final class Torre {
        int zona;
        int x;
        int z;
    }

    private static List<Marca> marcas;
    private static final Torre[] TORRES = new Torre[10];

    private static List<Marca> marcas() {
        if (marcas == null) {
            marcas = new ArrayList<>();
            try (InputStreamReader r = new InputStreamReader(PantallaMapa.class.getResourceAsStream("/data/axelismon/torres.json"), StandardCharsets.UTF_8)) {
                for (Torre t : new Gson().fromJson(r, Torre[].class)) {
                    TORRES[t.zona] = t;
                }
            } catch (Exception e) {
                Axelismon.LOG.error("[Axelismon] No se pudo leer dónde están las torres", e);
            }
            int[][] gim = {{0, 831}, {-675, 580}, {-859, 114}, {-751, -751}, {0, -1040}, {678, -781}, {997, -69}, {669, 574}, {0, -93}};
            int[][] cura = {{-16, 1007}, {-749, 681}, {-1117, 43}, {-629, -648}, {-74, -940}, {606, -681}, {923, 30}, {596, 672}, {-74, 5}};
            for (int i = 0; i < 9; i++) {
                marcas.add(new Marca(GIMNASIO, gim[i][0], gim[i][1], i + 1, "Gimnasio " + (i + 1)));
                marcas.add(new Marca(CURAR, cura[i][0], cura[i][1], i + 1, "Curar Pokémon"));
            }
            int[][] tienda = {{65, 895}, {-599, 673}, {-967, -51}, {-597, -680}, {76, -945}};
            for (int i = 0; i < tienda.length; i++) {
                marcas.add(new Marca(TIENDA, tienda[i][0], tienda[i][1], i + 1, i == 0 ? "Poké Mart" : "Tiendas"));
            }
            marcas.add(new Marca(TIENDA, -1051, 47, 3, "Tienda de comida"));
            marcas.add(new Marca(BANCO, 121, 1012, 1, "Banco"));
            marcas.add(new Marca(FARO, 103, 1087, 1, "Faro"));
            int[][] casas = {{-116, 830, 1}, {114, 825, 1}, {-103, 1029, 1}, {-926, -127, 3}, {-1115, -107, 3}, {-790, -640, 4}, {-564, -776, 4}};
            for (int[] c : casas) {
                marcas.add(new Marca(CASAS, c[0], c[1], c[2], "Casas"));
            }
            marcas.add(new Marca(COMERCIAL, -164, 510, 1, "Centro Comercial"));
            for (com.axelismon.serie.Lugares.Lugar l : com.axelismon.serie.Lugares.todos()) {
                if (l.tipo.equals("ayuntamiento")) {
                    marcas.add(new Marca(AYUNTAMIENTO, l.x, l.z, 1, "Ayuntamiento"));
                    continue;
                }
                boolean c = l.tipo.equals("campamento");
                // en qué parte del mapa cae, que no siempre es la zona de sus entrenadores
                marcas.add(new Marca(c ? CAMPAMENTO : RUINA, l.x, l.z, MapaIsla.zona(l.x, l.z), c ? "Campamento de entrenadores" : "Ruinas antiguas"));
            }
        }
        return marcas;
    }

    // ------------------------------------------------------------------ las nubes: una textura de un octavo que se vuelve a pintar mientras está abierto

    private static final int PASO = 8;
    private static final int ORILLA = 40;
    private static final int NW = MapaIsla.ANCHO / PASO + 2 * ORILLA;
    private static final int NH = MapaIsla.ALTO / PASO + 2 * ORILLA;
    private static final int RUIDO = 256;
    private static final int NUBE = 0xB4C3DC;
    private static float[] ruido;
    private static byte[] deZona;
    /** Cuánto se meten las nubes desde la orilla de la isla. */
    private static float[] orilla;
    private DynamicTexture nubes;
    private ResourceLocation nubesId;
    private final float[] tapa = new float[10];
    private final float[] mascara = new float[NW * NH];
    private final float[] otra = new float[NW * NH];
    private long pintada;

    private double cx;
    private double cz;
    private double zoom;
    private double vaX;
    private double vaZ;
    private double vaZoom;
    private final long nace = Util.getMillis();
    private long antes = Util.getMillis();
    private int abre;
    private float abriendo = -1;
    private int sonido;
    /** Lo que está bajo el ratón (para que el marcador quede justo ahí), y dónde empezó el clic. */
    private double[] bajo;
    private double[] clic;
    private int[] botonEquipo = new int[4];

    /** La lista para viajar, si se abrió desde una parada. */
    private final PanelViaje viaje;

    PantallaMapa() {
        this(0);
    }

    PantallaMapa(int desdeParada) {
        super(Component.literal("Mapa de la isla"));
        viaje = desdeParada > 0 ? new PanelViaje(desdeParada) : null;
        marcas();
        ClientPlayNetworking.send(new RespuestaPayload("mapa", "estado"));
        for (int i = 1; i < 10; i++) {
            tapa[i] = visible(i) ? 0 : 1;
        }
    }

    private boolean visible(int z) {
        return MapaCliente.DESCUBIERTAS.contains(z) && MapaCliente.LAMINAS.containsKey(z) && z != MapaCliente.nueva && z != abre;
    }

    @Override
    protected void init() {
        if (nubes == null) {
            if (ruido == null) {
                ruido = hacerRuido();
                deZona = new byte[NW * NH];
                orilla = new float[NW * NH];
                for (int j = 0; j < NH; j++) {
                    for (int i = 0; i < NW; i++) {
                        double lejos = Orilla.distancia(MapaIsla.X0 + (i - ORILLA) * PASO + 4, MapaIsla.Z0 + (j - ORILLA) * PASO + 4);
                        boolean fuera = lejos > 0;
                        orilla[j * NW + i] = (float) Mth.clamp((lejos + 75) / 75, 0, 1);
                        deZona[j * NW + i] = (byte) (fuera ? 0 : MapaIsla.zona(MapaIsla.X0 + (i - ORILLA) * PASO + 4, MapaIsla.Z0 + (j - ORILLA) * PASO + 4));
                    }
                }
            }
            tapa[0] = 1;
            nubes = new DynamicTexture(NW, NH, true);
            nubes.setFilter(true, false);
            nubesId = ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "mapa/nubes");
            minecraft.getTextureManager().register(nubesId, nubes);
            abre = MapaCliente.nueva > 0 && MapaCliente.LAMINAS.containsKey(MapaCliente.nueva) ? MapaCliente.nueva : 0;
            if (abre > 0) {
                abriendo = 0;
            }
            // toda la isla, y se queda así: acercarse es cosa del jugador. Con la lista de viaje, un poco a la izquierda
            zoom = vaZoom = minimo();
            cx = vaX = MapaIsla.X0 + MapaIsla.ANCHO / 2.0 + (viaje != null ? Math.min(90, 4 + Math.max(0, MapaIsla.ANCHO * zoom / 2 + 182 - width / 2.0)) / zoom : 0);
            cz = vaZ = MapaIsla.Z0 + MapaIsla.ALTO / 2.0;
            Sonidos.tocar("abre", 0.8f, 0.5f);
        }
    }

    @Override
    public void removed() {
        if (nubesId != null) {
            minecraft.getTextureManager().release(nubesId);
            nubes = null;
            nubesId = null;
        }
        if (abre > 0) {
            MapaCliente.nueva = 0;
            abre = 0;
        }
    }

    private static float[] hacerRuido() {
        float[] r = new float[RUIDO * RUIDO];
        java.util.Random z = new java.util.Random(11);
        float fuerza = 0.5f;
        for (int celda = 64; celda >= 4; celda /= 2, fuerza *= 0.55f) {
            int n = RUIDO / celda;
            float[] v = new float[n * n];
            for (int i = 0; i < v.length; i++) {
                v[i] = z.nextFloat();
            }
            for (int y = 0; y < RUIDO; y++) {
                for (int x = 0; x < RUIDO; x++) {
                    float fx = x % celda / (float) celda;
                    float fy = y % celda / (float) celda;
                    fx = fx * fx * (3 - 2 * fx);
                    fy = fy * fy * (3 - 2 * fy);
                    int a = x / celda;
                    int b = y / celda;
                    float p = Mth.lerp(fx, v[b * n + a], v[b * n + (a + 1) % n]);
                    float q = Mth.lerp(fx, v[(b + 1) % n * n + a], v[(b + 1) % n * n + (a + 1) % n]);
                    r[y * RUIDO + x] += fuerza * Mth.lerp(fy, p, q);
                }
            }
        }
        float min = 9;
        float max = 0;
        for (float q : r) {
            min = Math.min(min, q);
            max = Math.max(max, q);
        }
        for (int i = 0; i < r.length; i++) {
            r[i] = (r[i] - min) / (max - min);
        }
        return r;
    }

    private void pintarNubes(float seg) {
        NativeImage im = nubes.getPixels();
        if (im == null) {
            return;
        }
        float radio = abriendo < 0.7f ? 0 : suave((abriendo - 0.7f) / 2.9f) * 1300;
        for (int j = 0; j < NH; j++) {
            for (int i = 0; i < NW; i++) {
                int q = j * NW + i;
                int z = deZona[q];
                float m = tapa[z];
                if (z == abre && abre > 0) {
                    float dx = MapaIsla.X0 + (i - ORILLA) * PASO - TORRES[abre].x;
                    float dz = MapaIsla.Z0 + (j - ORILLA) * PASO - TORRES[abre].z;
                    m = Mth.clamp((Mth.sqrt(dx * dx + dz * dz) - radio) / 150 + 1, 0, 1);
                }
                mascara[q] = Math.max(m, orilla[q]);
            }
        }
        for (int v = 0; v < 2; v++) { // suaviza la frontera
            for (int j = 1; j < NH - 1; j++) {
                for (int i = 1; i < NW - 1; i++) {
                    int q = j * NW + i;
                    otra[q] = (mascara[q] * 2 + mascara[q - 1] + mascara[q + 1] + mascara[q - NW] + mascara[q + NW]) / 6;
                }
            }
            for (int j = 1; j < NH - 1; j++) {
                System.arraycopy(otra, j * NW + 1, mascara, j * NW + 1, NW - 2);
            }
        }
        int ax = (int) (seg * 3.2f);
        int bx = (int) (seg * 1.7f);
        for (int j = 0; j < NH; j++) {
            for (int i = 0; i < NW; i++) {
                float m = mascara[j * NW + i];
                if (m <= 0.02f) {
                    im.setPixelRGBA(i, j, 0);
                    continue;
                }
                float a = ruido[(j * 2 & RUIDO - 1) * RUIDO + (i * 2 + ax & RUIDO - 1)];
                float b = ruido[(j + 90 & RUIDO - 1) * RUIDO + (i - bx & RUIDO - 1)];
                // relieve: más claro del lado de la luz
                float c = ruido[((j + 2) * 2 & RUIDO - 1) * RUIDO + ((i + 2) * 2 + ax & RUIDO - 1)];
                float borde = Math.min(1, Math.min(Math.min(i, NW - 1 - i), Math.min(j, NH - 1 - j)) / 30f);
                float luz = 1 + borde * ((a * 0.55f + b * 0.45f - 0.5f) * 0.42f + (a - c) * 0.9f);
                float alfa = Mth.clamp((m - 0.5f) * 2.4f + 0.5f + (a * 0.6f + b * 0.4f - 0.5f) * 1.1f * (m < 0.98f ? 1 : 0), 0, 1);
                int r = Math.min(255, (int) ((NUBE >> 16 & 255) * luz));
                int g = Math.min(255, (int) ((NUBE >> 8 & 255) * luz));
                int k = Math.min(255, (int) ((NUBE & 255) * (0.5f + luz * 0.5f)));
                im.setPixelRGBA(i, j, (int) (alfa * 255) << 24 | k << 16 | g << 8 | r);
            }
        }
        nubes.upload();
    }

    private static float suave(float k) {
        k = Mth.clamp(k, 0, 1);
        return k * k * (3 - 2 * k);
    }

    // ------------------------------------------------------------------ dibujar

    private double sx(double x) {
        return width / 2.0 + (x - cx) * zoom;
    }

    private double sz(double z) {
        return height / 2.0 + (z - cz) * zoom;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
    }

    private void lamina(GuiGraphics g, ResourceLocation t, double x, double z, double w, double h, int tw, int th) {
        g.pose().pushPose();
        g.pose().translate(sx(x), sz(z), 0);
        g.pose().scale((float) (w * zoom / tw), (float) (h * zoom / th), 1);
        g.blit(t, 0, 0, 0, 0, tw, th, tw, th);
        g.pose().popPose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float dt) {
        long ya = Util.getMillis();
        float paso = Math.min(0.1f, (ya - antes) / 1000f);
        antes = ya;
        float k = 1 - (float) Math.exp(-paso * 9);
        // acerca hacia donde apunta el ratón
        cx += (vaX - cx) * k;
        cz += (vaZ - cz) * k;
        zoom += (vaZoom - zoom) * k;
        for (int i = 1; i < 10; i++) {
            tapa[i] = Mth.clamp(tapa[i] + (visible(i) ? -paso * 1.4f : paso * 1.4f), 0, 1);
        }
        if (abre == 0 && MapaCliente.nueva > 0 && MapaCliente.LAMINAS.containsKey(MapaCliente.nueva)) {
            abre = MapaCliente.nueva; // llegó con el mapa ya abierto
            abriendo = 0;
            sonido = 0;
        }
        if (abre > 0) {
            abriendo += paso;
            if (sonido == 0 && abriendo > 0.6f) {
                sonido = 1;
                Sonidos.tocar("portal", 0.8f, 0.8f);
            }
            if (sonido == 1 && abriendo > 1.5f) {
                sonido = 2;
                Sonidos.tocar("medalla", 1f, 0.7f);
            }
            if (abriendo > 4.6f) {
                tapa[abre] = 0;
                MapaCliente.nueva = 0;
                abre = 0;
                abriendo = -1;
            }
        }
        float a = suave((ya - nace) / 260f);

        bajo = null;
        g.fill(0, 0, width, height, 0xFF000000 | NUBE);
        g.fill((int) sx(MapaIsla.X0), (int) sz(MapaIsla.Z0), (int) sx(MapaIsla.X0 + MapaIsla.ANCHO), (int) sz(MapaIsla.Z0 + MapaIsla.ALTO), 0xFF2A4F9E);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        double real = zoom * minecraft.getWindow().getGuiScale();
        for (MapaCliente.Lamina l : MapaCliente.LAMINAS.values()) {
            boolean lejos = real < 0.55;
            lamina(g, lejos ? l.lejos : l.cerca, l.x, l.z, l.ancho, l.alto, lejos ? l.ancho / 4 : l.ancho, lejos ? l.alto / 4 : l.alto);
        }
        if (ya - pintada > 60) {
            pintada = ya;
            pintarNubes((ya - nace) / 1000f);
        }
        RenderSystem.enableBlend();
        lamina(g, nubesId, MapaIsla.X0 - ORILLA * PASO, MapaIsla.Z0 - ORILLA * PASO, NW * PASO, NH * PASO, NW, NH);

        String dice = null;
        for (Marca m : marcas()) {
            // de una ciudad cerrada no se enseña nada: solo su candado
            if (tapa[m.zona] < 0.5f && abre != m.zona && (m.afuera() || !MapaCliente.FALTA.containsKey("z" + m.zona)) && zoom * minecraft.getWindow().getGuiScale() > (m.afuera() ? 0.3 : 0.42)) {
                boolean sobre = icono(g, m.icono, m.x, m.z, 12, mx, my, 1);
                String cierra = m.icono == GIMNASIO ? MapaCliente.FALTA.get("g" + m.zona) : null;
                if (cierra != null) {
                    g.pose().pushPose();
                    g.pose().translate(sx(m.x) + 3, sz(m.z) + 1, 1);
                    g.pose().scale(0.5f, 0.5f, 1);
                    g.blit(ICONOS, 0, 0, CANDADO * 16, 0, 16, 16, ATLAS, 16);
                    g.pose().popPose();
                }
                dice = sobre ? cierra == null ? m.texto : m.texto + " cerrado. " + cierra : dice;
            }
        }
        for (int i = 1; i < 10; i++) {
            boolean si = MapaCliente.DESCUBIERTAS.contains(i) && (abre != i || abriendo > 1);
            Torre t = TORRES[i];
            {
                // aunque todo esté bajo las nubes, las torres se ven: para eso se buscan
                if (!si) {
                    float p = 0.5f + 0.5f * Mth.sin(ya % 100000 / 260f);
                    g.setColor(1, 0.86f, 0.4f, 0.55f + 0.45f * p);
                    icono(g, BRILLO, t.x, t.z, 34 + (int) (10 * p), mx, my, 0);
                    g.setColor(1, 1, 1, 1);
                }
                if (icono(g, si ? TORRE_SI : TORRE, t.x, t.z, 16, mx, my, 1)) {
                    dice = si ? "Torre de " + MapaIsla.NOMBRE[i] : "Torre sin descubrir";
                }
            }
            // el nombre, o el candado de las que siguen
            double x = sx(MapaIsla.CENTRO[i][0]);
            double y = sz(MapaIsla.CENTRO[i][1]);
            if (abre > 0 && i == abre && abriendo > 1.2f) {
                continue; // ya está su nombre en grande
            }
            if (si) {
                // el nombre, arriba de la ciudad: que no tape sus íconos
                letrero(g, Pincel.negra(MapaIsla.NOMBRE[i]), x, y - Math.max(14, 175 * zoom) - 10, 0xFF000000 | CajaCliente.ZONAS[i], a);
                String falta = MapaCliente.FALTA.get("z" + i);
                if (falta != null) {
                    // ya se ve, pero todavía no se puede entrar
                    double lado = Math.max(14, Math.min(26, 90 * zoom));
                    if (icono(g, CANDADO, MapaIsla.CENTRO[i][0], MapaIsla.CENTRO[i][1], (int) lado, mx, my, 1)) {
                        dice = MapaIsla.NOMBRE[i] + " está cerrada. " + falta;
                    }
                    letrero(g, Pincel.fina(falta), x, y + lado / 2 + 3, Pincel.BLANCO, a);
                }
                if (MapaCliente.DESCUBIERTAS.contains(i) && !MapaCliente.LAMINAS.containsKey(i)) {
                    letrero(g, Pincel.fina("Dibujando el mapa..."), x, y - 12, Pincel.BLANCO, a);
                }
            } else {
                letrero(g, Pincel.negra("???"), x, y - 6, 0xFFF4F0E8, a);
            }
        }
        for (int i = 1; i <= com.axelismon.Paradas.CUANTAS && VueloCliente.dato != null; i++) {
            com.axelismon.Paradas.Parada q = com.axelismon.Paradas.de(i);
            boolean tiene = VueloCliente.tiene(i);
            if (q == null || q.zona > 0 && MapaCliente.FALTA.containsKey("z" + q.zona) || !tiene && tapa[MapaIsla.zona(q.x, q.z)] > 0.5f || viaje == null && zoom * minecraft.getWindow().getGuiScale() < 0.3) {
                continue;
            }
            if (viaje != null && viaje.elegida == i) {
                g.setColor(1, 0.86f, 0.4f, 0.6f + 0.4f * Mth.sin(ya % 100000 / 200f));
                icono(g, BRILLO, q.x, q.z, 40, mx, my, 0);
                g.setColor(1, 1, 1, 1);
            }
            if (icono(g, tiene ? PARADA : PARADA_NO, q.x, q.z, viaje != null ? 18 : 12, mx, my, 1)) {
                dice = q.zona > 0 ? "Parada de " + q.nombre() : q.nombre();
            }
        }
        for (AbstractClientPlayer p : minecraft.level.players()) {
            if (p != minecraft.player && !p.isSpectator() && Marcas.lugar(p.getUUID()) < 0) {
                int x = (int) sx(p.getX());
                int y = (int) sz(p.getZ());
                g.fill(x - 6, y - 6, x + 6, y + 6, 0xFF15131C);
                PlayerFaceRenderer.draw(g, p.getSkin(), x - 5, y - 5, 10);
                dice = Math.abs(mx - x) < 7 && Math.abs(my - y) < 7 ? p.getGameProfile().getName() : dice;
            }
        }
        dice = equipo(g, mx, my, dice);
        yo(g, ya);

        // arriba: título y cuántas van; abajo: cómo se usa
        int van = MapaCliente.DESCUBIERTAS.size();
        Component t1 = Pincel.negra("Mapa de la isla");
        Component t2 = Pincel.fina(van + " de 9 zonas descubiertas");
        int w = Math.max(font.width(t1), font.width(t2)) + 20;
        Pincel.panel(g, 8, 8, w, 42, a);
        g.fill(10, 10, 8 + w - 2, 48, Pincel.alfa(0xFF0B0C12, 0.35f * a));
        g.drawString(font, t1, 18, 13, Pincel.alfa(0xFFF2C14E, a), false);
        g.drawString(font, t2, 18, 27, Pincel.alfa(Pincel.BLANCO, 0.85f * a), false);
        for (int i = 0; i < 9; i++) {
            int x = 18 + i * (w - 20) / 9;
            g.fill(x, 40, x + (w - 20) / 9 - 2, 43, MapaCliente.DESCUBIERTAS.contains(i + 1) ? 0xFF000000 | CajaCliente.ZONAS[i + 1] : 0x55FFFFFF);
        }
        int invitan = Marcas.equipo == null ? 0 : Marcas.equipo.invitan().size();
        botonEquipo = new int[]{8, 54, w, 16};
        if (Marcas.equipo != null) {
            PanelViaje.boton(g, font, botonEquipo, invitan > 0 ? "¡Te invitan a un equipo!" : "Equipo", true, invitan > 0 ? 0xFF7BD66A : 0xFF6FC3E8, mx, my);
        }
        Component ayuda = Pincel.fina(viaje != null ? "Arrastra para moverte   ·   Rueda para acercar   ·   M o Esc para cerrar" : "Clic para marcar   ·   Arrastra para moverte   ·   Rueda para acercar   ·   M para cerrar");
        int wa = font.width(ayuda) + 16;
        Pincel.panel(g, (width - wa) / 2, height - 22, wa, 15, 0.9f * a);
        g.drawString(font, ayuda, (width - wa) / 2 + 8, height - 18, Pincel.alfa(Pincel.BLANCO, 0.8f * a), false);

        if (abre > 0 && abriendo > 1.3f) {
            float q = suave((abriendo - 1.3f) / 0.5f) * (1 - suave((abriendo - 4f) / 0.6f));
            titulo(g, Pincel.negra(MapaIsla.NOMBRE[abre]), height * 0.24f, 2.4f, 0xFF000000 | CajaCliente.ZONAS[abre], q);
            titulo(g, Pincel.fina("Zona descubierta"), height * 0.24f + 32, 1.2f, Pincel.BLANCO, q);
        }
        if (viaje != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 250);
            viaje.dibujar(g, font, width, height, mx, my);
            g.pose().popPose();
            dice = viaje.encima(mx, my) ? null : dice;
        }
        if (dice != null) {
            Component c = Pincel.fina(dice);
            int x = Math.min(mx + 10, width - font.width(c) - 14);
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            g.fill(x, my - 16, x + font.width(c) + 12, my - 1, 0xEE0B0C12);
            Pincel.panel(g, x, my - 16, font.width(c) + 12, 15, 1);
            g.drawString(font, c, x + 6, my - 12, Pincel.BLANCO, false);
            g.pose().popPose();
        }
    }

    /** Los del equipo y los marcadores, cada quien con su color. */
    private String equipo(GuiGraphics g, int mx, int my, String dice) {
        var e = Marcas.equipo;
        if (e == null) {
            return dice;
        }
        for (int i = 0; i < e.miembros().size(); i++) {
            var m = e.miembros().get(i);
            boolean yo = m.id().equals(minecraft.player.getUUID());
            if (m.aqui() && !yo) {
                var info = minecraft.getConnection().getPlayerInfo(m.id());
                int x = (int) sx(m.x());
                int y = (int) sz(m.z());
                g.fill(x - 7, y - 7, x + 7, y + 7, 0xFF15131C);
                g.fill(x - 6, y - 6, x + 6, y + 6, Marcas.color(i));
                if (info != null) {
                    PlayerFaceRenderer.draw(g, info.getSkin(), x - 5, y - 5, 10);
                }
                dice = Math.abs(mx - x) < 8 && Math.abs(my - y) < 8 ? m.nombre() : dice;
            }
            if (m.marca()) {
                double x = sx(m.mx() + 0.5);
                double y = sz(m.mz() + 0.5);
                Marcas.pin(g, x, y, 1.5f, Marcas.color(i), 1);
                if (Math.abs(mx - x) < 8 && my > y - 19 && my < y + 3) {
                    dice = yo ? "Tu marcador" : "Marcador de " + m.nombre();
                }
            }
        }
        return dice;
    }

    private void titulo(GuiGraphics g, Component c, float y, float k, int color, float a) {
        if (a < 0.03f) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(width / 2f, y, 200);
        g.pose().scale(k, k, 1);
        int w = font.width(c);
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                g.drawString(font, c, -w / 2 + i, j, Pincel.alfa(0xFF15131C, a * 0.8f), false);
            }
        }
        g.drawString(font, c, -w / 2, 0, Pincel.alfa(color, a), false);
        g.pose().popPose();
    }

    private void letrero(GuiGraphics g, Component c, double x, double y, int color, float a) {
        // de lejos, las letras se encogen para que no se encimen
        float k = (float) Mth.clamp(zoom / 0.24, 0.62, 1);
        g.pose().pushPose();
        g.pose().translate(x - font.width(c) * k / 2.0, y, 0);
        g.pose().scale(k, k, 1);
        for (int i = 0; i < 4; i++) {
            g.drawString(font, c, i == 0 ? -1 : i == 1 ? 1 : 0, i == 2 ? -1 : i == 3 ? 1 : 0, Pincel.alfa(0xFF15131C, a * 0.9f), false);
        }
        g.drawString(font, c, 0, 0, Pincel.alfa(color, a), false);
        g.pose().popPose();
    }

    private boolean icono(GuiGraphics g, int n, double wx, double wz, int lado, int mx, int my, int crece) {
        double x = sx(wx);
        double y = sz(wz);
        boolean si = crece > 0 && Math.abs(mx - x) < lado / 2.0 + 1 && Math.abs(my - y) < lado / 2.0 + 1;
        bajo = si ? new double[]{wx, wz} : bajo;
        float s = lado / 16f * (si ? 1.25f : 1);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(s, s, 1);
        RenderSystem.enableBlend();
        g.blit(ICONOS, -8, -8, n * 16, 0, 16, 16, ATLAS, 16);
        g.pose().popPose();
        return si;
    }

    private void yo(GuiGraphics g, long ya) {
        double x = sx(minecraft.player.getX());
        double y = sz(minecraft.player.getZ());
        float p = ya % 1600 / 1600f;
        g.setColor(1, 1, 1, 0.5f * (1 - p));
        icono(g, BRILLO, minecraft.player.getX(), minecraft.player.getZ(), 10 + (int) (34 * p), 0, 0, 0);
        g.setColor(1, 1, 1, 1);
        g.pose().pushPose();
        g.pose().translate(x, y, 100);
        g.pose().mulPose(Axis.ZP.rotationDegrees(minecraft.player.getYRot() + 180));
        g.pose().scale(0.85f, 0.85f, 1);
        g.blit(ICONOS, -8, -7, FLECHA * 16, 0, 16, 16, ATLAS, 16);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ mover

    private double minimo() {
        return Math.min(width / (double) MapaIsla.ANCHO, height / (double) MapaIsla.ALTO) * 0.95;
    }

    private void limites() {
        vaX = Mth.clamp(vaX, MapaIsla.X0, MapaIsla.X0 + MapaIsla.ANCHO);
        vaZ = Mth.clamp(vaZ, MapaIsla.Z0, MapaIsla.Z0 + MapaIsla.ALTO);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        clic = null;
        if (b == 0 && Marcas.equipo != null && PanelViaje.dentro(botonEquipo, mx, my)) {
            minecraft.setScreen(new PantallaEquipo(new PantallaMapa(viaje == null ? 0 : viaje.aqui)));
            return true;
        }
        if (viaje != null && b == 0) {
            if (viaje.encima(mx, my)) {
                if (viaje.clic(mx, my)) {
                    onClose();
                }
                return true;
            }
            for (int i = 1; i <= com.axelismon.Paradas.CUANTAS; i++) {
                com.axelismon.Paradas.Parada q = com.axelismon.Paradas.de(i);
                if (q != null && Math.abs(mx - sx(q.x)) < 11 && Math.abs(my - sz(q.z)) < 11) {
                    viaje.elegir(i);
                    return true;
                }
            }
        }
        if (b == 0 && viaje == null) {
            clic = new double[]{mx, my};
        }
        return super.mouseClicked(mx, my, b);
    }

    /** Un clic sin arrastrar pone el marcador ahí; otro clic encima lo quita. */
    @Override
    public boolean mouseReleased(double mx, double my, int b) {
        if (b == 0 && clic != null && Math.abs(mx - clic[0]) + Math.abs(my - clic[1]) < 4 && Marcas.equipo != null) {
            var yo = Marcas.mio();
            if (yo != null && yo.marca() && Math.abs(mx - sx(yo.mx() + 0.5)) < 8 && my > sz(yo.mz() + 0.5) - 19 && my < sz(yo.mz() + 0.5) + 4) {
                Marcas.quitar();
            } else {
                double x = bajo != null ? bajo[0] : cx + (mx - width / 2.0) / zoom;
                double z = bajo != null ? bajo[1] : cz + (my - height / 2.0) / zoom;
                Marcas.poner((int) Math.floor(x), (int) Math.floor(z));
            }
        }
        clic = null;
        return super.mouseReleased(mx, my, b);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        vaX -= dx / zoom;
        vaZ -= dy / zoom;
        limites();
        cx = vaX;
        cz = vaZ;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        double n = Mth.clamp(vaZoom * Math.pow(1.22, dy), minimo(), 4);
        // el punto bajo el ratón se queda en su lugar
        vaX += (mx - width / 2.0) * (1 / vaZoom - 1 / n);
        vaZ += (my - height / 2.0) * (1 / vaZoom - 1 / n);
        vaZoom = n;
        limites();
        return true;
    }

    @Override
    public boolean keyPressed(int k, int s, int m) {
        if (MapaCliente.tecla.matches(k, s)) {
            onClose();
            return true;
        }
        return super.keyPressed(k, s, m);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
