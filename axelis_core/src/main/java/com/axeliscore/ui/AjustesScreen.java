package com.axeliscore.ui;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import net.minecraft.network.chat.Component;

/**
 * (Cliente) Los ajustes del Core para el jugador, con el estilo Axelis (tecla F8, se cambia en Controles): barra de vida sobre las
 * criaturas, números de daño, el tamaño de la interfaz, las mejoras de cofres, la calidad de vida (rellenar la mano, avisos, dónde moriste, brújula y reloj, puertas dobles) y el modo de pantalla (completa en ventana, ventana o completa). Cada interruptor se guarda al momento en {@code config/axelis_core.json}.
 */
public class AjustesScreen extends UiScreen {
    public static final String ID = AxelisCore.MODID + ":ajustes";

    public AjustesScreen() {
        super(Component.translatable("axelis_core.ajustes.titulo"), 230, 228, Theme.AXELIS);
    }

    @Override
    protected void build() {
        Config c = Config.of(AxelisCore.MODID);
        int x = px + 12, y = py + 30, w = pw - 24;
        add(interruptor(x, y, w, "barras", c.bool("barras_vida", true, "Barra de vida sobre las criaturas heridas"), v -> {
            c.set("barras_vida", v);
            com.axeliscore.combat.client.CombateHud.releer();
        }));
        add(interruptor(x, y + 18, w, "numeros", c.bool("numeros_dano", true, "Números de daño que saltan al pegar"), v -> {
            c.set("numeros_dano", v);
            com.axeliscore.combat.client.CombateHud.releer();
        }));
        add(interruptor(x, y + 36, w, "escala", c.num("escala_interfaz", 3, 0, 8, "") == 3, v -> {
            c.set("escala_interfaz", v ? 3 : 0);
            if (v) {
                com.axeliscore.client.EscalaInterfaz.aplicar(3);
            }
        }));
        add(interruptor(x, y + 54, w, "cofres", com.axeliscore.cofre.Cofres.activo(), v -> c.set("cofres", v)));
        // calidad de vida: cada una se guarda aquí y se le avisa al servidor
        String[] vida = com.axeliscore.vida.Vida.CLAVES;
        for (int i = 0; i < vida.length; i++) {
            String clave = vida[i];
            add(interruptor(x, y + 72 + i * 18, w, clave, com.axeliscore.vida.client.VidaCliente.prendida(clave), v -> {
                c.set("vida_" + clave, v);
                com.axeliscore.vida.client.VidaCliente.avisar();
            }));
        }
        // el modo de pantalla: cada clic pasa al siguiente (completa en ventana -> ventana -> pantalla completa)
        int modo = com.axeliscore.client.ModoPantalla.modo();
        int ahora = modo < 1 || modo > 3 ? 1 : modo;
        add(new Button(x, y + 166, w, 18, Component.translatable("axelis_core.ajustes.pantalla",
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
