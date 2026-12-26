package com.axeliscore.ui;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import net.minecraft.network.chat.Component;

/**
 * (Cliente) Los ajustes del Core para el jugador, con el estilo Axelis (tecla F8, se cambia en Controles): barra de vida sobre las
 * criaturas, números de daño, el tamaño de la interfaz, las mejoras de cofres, y en otra pestaña las comodidades (rellenar la mano, avisos, dónde moriste, brújula y reloj, puertas dobles, hojas, sentarse, datos de los objetos) y el modo de pantalla (completa en ventana, ventana o completa). Cada interruptor se guarda al momento en {@code config/axelis_core.json}.
 */
public class AjustesScreen extends UiScreen {
    public static final String ID = AxelisCore.MODID + ":ajustes";

    /** La pestaña abierta: 0 general, 1 comodidades, 2 rendimiento, 3 shaders. Se recuerda mientras el juego está abierto. */
    public static int pestana;

    public AjustesScreen() {
        super(Component.translatable("axelis_core.ajustes.titulo"), 372, 232, Theme.AXELIS);
    }

    @Override
    protected void build() {
        Tabs t = add(new Tabs(px + 10, py + 24, pw - 20, 16, i -> {
            pestana = i;
            llenar();
        }, Component.translatable("axelis_core.ajustes.pestana.general").getString(),
                Component.translatable("axelis_core.ajustes.pestana.comodidades").getString(),
                Component.translatable("axelis_core.ajustes.pestana.rendimiento").getString(),
                Component.translatable("axelis_core.ajustes.pestana.shaders").getString()));
        t.active = pestana;
        llenar();
    }

    /** Los interruptores van en dos columnas, de arriba abajo y luego la de la derecha. */
    private void llenar() {
        widgets.removeIf(w -> !(w instanceof Tabs));
        Config c = Config.of(AxelisCore.MODID);
        int x = px + 12, y = py + 50, w = (pw - 24 - 12) / 2, x2 = x + w + 12;
        if (pestana == 1) {
            // comodidades: cada una se guarda aquí; las del servidor se le avisan
            String[] vida = com.axeliscore.vida.Vida.CLAVES;
            String[] mias = {"info", "encantos", "shulker"};
            int total = vida.length + mias.length, porColumna = (total + 1) / 2;
            for (int i = 0; i < total; i++) {
                String clave = i < vida.length ? vida[i] : mias[i - vida.length];
                boolean delServidor = i < vida.length;
                add(interruptor(i < porColumna ? x : x2, y + (i % porColumna) * 18, w, clave, com.axeliscore.vida.client.VidaCliente.prendida(clave), v -> {
                    c.set("vida_" + clave, v);
                    if (delServidor) {
                        com.axeliscore.vida.client.VidaCliente.avisar();
                    }
                }));
            }
            return;
        }
        if (pestana == 2) {
            rendimiento(x, y);
            return;
        }
        if (pestana == 3) {
            shaders(x, y);
            return;
        }
        add(interruptor(x, y, w, "barras", c.bool("barras_vida", true, "Barra de vida sobre las criaturas heridas"), v -> {
            c.set("barras_vida", v);
            com.axeliscore.combat.client.CombateHud.releer();
        }));
        add(interruptor(x, y + 18, w, "numeros", c.bool("numeros_dano", true, "Números de daño que saltan al pegar"), v -> {
            c.set("numeros_dano", v);
            com.axeliscore.combat.client.CombateHud.releer();
        }));
        add(interruptor(x2, y, w, "escala", com.axeliscore.client.EscalaInterfaz.elegida() == 3, v -> {
            c.set("escala_elegida", v);
            c.set("escala_interfaz", v ? 3 : 0);
            if (v) {
                com.axeliscore.client.EscalaInterfaz.aplicar(3);
            }
        }));
        add(interruptor(x2, y + 18, w, "cofres", com.axeliscore.cofre.Cofres.activo(), v -> c.set("cofres", v)));
        add(interruptor(x, y + 36, w, "fps", com.axeliscore.rendimiento.client.MostrarFps.prendido(), com.axeliscore.rendimiento.client.MostrarFps::prender));
        // el modo de pantalla: cada clic pasa al siguiente (no tocar -> completa en ventana -> ventana -> pantalla completa)
        int modo = com.axeliscore.client.ModoPantalla.modo();
        int ahora = modo < 0 || modo > 3 ? 0 : modo;
        add(new Button(x, y + 62, pw - 24, 18, Component.translatable("axelis_core.ajustes.pantalla",
                Component.translatable("axelis_core.ajustes.pantalla." + ahora)).getString(), () -> {
            com.axeliscore.client.ModoPantalla.poner((ahora + 1) % 4);
            ScreenRegistry.open(ID);
        }).card(new InfoCard(Component.translatable("axelis_core.ajustes.pantalla", Component.translatable("axelis_core.ajustes.pantalla." + ahora)))
                .text(Component.translatable("axelis_core.ajustes.pantalla.ayuda"))));
    }

    /** Una mejora por renglón y abajo cómo va el juego ahora mismo. Si otro mod ya hace una, su interruptor queda quieto y lo dice. */
    private void rendimiento(int x, int y) {
        int w = pw - 24, fila = 0;
        for (String clave : com.axeliscore.rendimiento.Rendimiento.claves()) {
            String otro = com.axeliscore.rendimiento.Rendimiento.yaLoHace(clave);
            Toggle t = interruptor(x, y + fila++ * 18, w, "rend." + clave, com.axeliscore.rendimiento.Rendimiento.activa(clave),
                    v -> com.axeliscore.rendimiento.client.RendimientoCliente.cambio(clave, v));
            if (otro != null) {
                t.enabled = false;
                t.label = Component.translatable("axelis_core.ajustes.rend.otro", t.label, otro).getString();
            }
            add(t);
        }
        add(new Button(x, y + fila * 18 + 38, w, 18, Component.translatable("axelis_core.medidor.boton").getString(), MedidorScreen::empezar)
                .card(new InfoCard(Component.translatable("axelis_core.medidor.boton")).text(Component.translatable("axelis_core.medidor.ayuda"))));
        add(new Widget(x, y + fila * 18 + 6, w, 24) {
            @Override
            protected void draw(com.axeliscore.plat.client.G g, int mx, int my, Theme t) {
                g.fill(x, y, x + w, y + 1, Ui.alpha(t.accent, 0.35F));
                g.drawString(Ui.font(), Component.translatable("axelis_core.ajustes.rend.ahora", com.axeliscore.rendimiento.client.RendimientoCliente.fps(),
                        com.axeliscore.rendimiento.client.Tapadas.criaturasTapadas, com.axeliscore.rendimiento.client.Tapadas.bloquesTapados).getString(),
                        x, y + 7, t.text, false);
                g.drawString(Ui.font(), Component.translatable("axelis_core.ajustes.rend.consejo").getString(), x, y + 19, t.textDim, false);
            }
        });
    }

    /** Los shaders propios: prenderlos y la calidad. Se ven al momento detrás de la ventana. */
    private void shaders(int x, int y) {
        int w = pw - 24;
        if (!com.axeliscore.shaders.client.ShadersCore.hay()) {
            add(linea(x, y, w, () -> Component.translatable("axelis_core.ajustes.shaders.no").getString(), false));
            return;
        }
        add(interruptor(x, y, w, "shaders", com.axeliscore.shaders.client.ShadersCore.elegidos(), com.axeliscore.shaders.client.ShadersCore::prender));
        // la calidad: tres botones, de la más ligera a la mejor; la elegida lleva su diamante
        String[] cs = com.axeliscore.shaders.client.ShadersCore.CALIDADES;
        int bw = (w - (cs.length - 1) * 6) / cs.length;
        for (int i = 0; i < cs.length; i++) {
            int c = i;
            Component nombre = Component.translatable("axelis_core.ajustes.shaders." + cs[i]);
            add(new Button(x + i * (bw + 6), y + 24, bw, 18, (com.axeliscore.shaders.client.ShadersCore.calidad() == c ? "\u25C6 " : "") + nombre.getString(), () -> {
                com.axeliscore.shaders.client.ShadersCore.calidad(c);
                llenar();
            }).card(new InfoCard(nombre).text(Component.translatable("axelis_core.ajustes.shaders." + cs[i] + ".ayuda"))));
        }
        // qué trae la elegida, sin tener que pasar el cursor
        add(linea(x, y + 50, w, () -> Component.translatable("axelis_core.ajustes.shaders."
                + cs[com.axeliscore.shaders.client.ShadersCore.calidad()] + ".trae").getString(), false));
        add(linea(x, y + 70, w, () -> Component.translatable("axelis_core.ajustes.shaders.fps", com.axeliscore.rendimiento.client.RendimientoCliente.fps()).getString()
                + (com.axeliscore.shaders.client.Ajuste.nivel() > 0 ? " · " + Component.translatable("axelis_core.ajustes.shaders_auto.nivel").getString() : ""), true));
        add(interruptor(x, y + 100, w, "shaders_auto", com.axeliscore.shaders.client.Ajuste.prendido(), com.axeliscore.shaders.client.Ajuste::prender));
        // por qué no se ven, si están prendidos y no salen (o salen a medias)
        add(linea(x, y + 82, w, () -> {
            String que = com.axeliscore.shaders.client.ShadersCore.aviso();
            return que == null ? "" : Component.translatable("axelis_core.ajustes.shaders." + que).getString();
        }, false));
    }

    /** Un renglón de texto que se actualiza solo. */
    private static Widget linea(int x, int y, int w, java.util.function.Supplier<String> texto, boolean claro) {
        return new Widget(x, y, w, 10) {
            @Override
            protected void draw(com.axeliscore.plat.client.G g, int mx, int my, Theme t) {
                g.drawString(Ui.font(), texto.get(), x, y, claro ? t.text : t.textDim, false);
            }
        };
    }

    private static Toggle interruptor(int x, int y, int w, String clave, boolean valor, java.util.function.Consumer<Boolean> cambio) {
        return new Toggle(x, y, w, Component.translatable("axelis_core.ajustes." + clave).getString(), valor, cambio)
                .card(new InfoCard(Component.translatable("axelis_core.ajustes." + clave))
                        .text(Component.translatable("axelis_core.ajustes." + clave + ".ayuda")));
    }
}
