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

    /** La pestaña abierta: 0 general, 1 comodidades. Se recuerda mientras el juego está abierto. */
    public static int pestana;

    public AjustesScreen() {
        super(Component.translatable("axelis_core.ajustes.titulo"), 372, 208, Theme.AXELIS);
    }

    @Override
    protected void build() {
        Tabs t = add(new Tabs(px + 10, py + 24, pw - 20, 16, i -> {
            pestana = i;
            llenar();
        }, Component.translatable("axelis_core.ajustes.pestana.general").getString(),
                Component.translatable("axelis_core.ajustes.pestana.comodidades").getString()));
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
        add(interruptor(x, y, w, "barras", c.bool("barras_vida", true, "Barra de vida sobre las criaturas heridas"), v -> {
            c.set("barras_vida", v);
            com.axeliscore.combat.client.CombateHud.releer();
        }));
        add(interruptor(x, y + 18, w, "numeros", c.bool("numeros_dano", true, "Números de daño que saltan al pegar"), v -> {
            c.set("numeros_dano", v);
            com.axeliscore.combat.client.CombateHud.releer();
        }));
        add(interruptor(x2, y, w, "escala", c.num("escala_interfaz", 3, 0, 8, "") == 3, v -> {
            c.set("escala_interfaz", v ? 3 : 0);
            if (v) {
                com.axeliscore.client.EscalaInterfaz.aplicar(3);
            }
        }));
        add(interruptor(x2, y + 18, w, "cofres", com.axeliscore.cofre.Cofres.activo(), v -> c.set("cofres", v)));
        // el modo de pantalla: cada clic pasa al siguiente (completa en ventana -> ventana -> pantalla completa)
        int modo = com.axeliscore.client.ModoPantalla.modo();
        int ahora = modo < 1 || modo > 3 ? 1 : modo;
        add(new Button(x, y + 44, pw - 24, 18, Component.translatable("axelis_core.ajustes.pantalla",
                Component.translatable("axelis_core.ajustes.pantalla." + ahora)).getString(), () -> {
            com.axeliscore.client.ModoPantalla.poner(ahora % 3 + 1);
            ScreenRegistry.open(ID);
        }).card(new InfoCard(Component.translatable("axelis_core.ajustes.pantalla", Component.translatable("axelis_core.ajustes.pantalla." + ahora)))
                .text(Component.translatable("axelis_core.ajustes.pantalla.ayuda"))));
    }

    private static Toggle interruptor(int x, int y, int w, String clave, boolean valor, java.util.function.Consumer<Boolean> cambio) {
        return new Toggle(x, y, w, Component.translatable("axelis_core.ajustes." + clave).getString(), valor, cambio)
                .card(new InfoCard(Component.translatable("axelis_core.ajustes." + clave))
                        .text(Component.translatable("axelis_core.ajustes." + clave + ".ayuda")));
    }
}
