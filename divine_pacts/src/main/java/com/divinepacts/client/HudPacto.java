package com.divinepacts.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.Ui;
import com.divinepacts.pacto.Dios;
import com.divinepacts.pacto.Dioses;
import com.divinepacts.pacto.Pactos;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * El pacto en la pantalla de juego (arriba a la izquierda): emblema y nombre del dios, el favor con sus tres niveles en diamantes,
 * el poder con su tecla y su espera, y el medidor propio del dios si tiene (la humedad de Poseidón).
 */
public final class HudPacto {
    /** Desde cuándo el jugador está sin pacto y sin la ventana de elegir abierta (0 = no lo está). */
    private static long sinPacto;

    private HudPacto() {
    }

    static void dibujar(G g, int w, int h) {
        BotonPacto.acomodar();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        CompoundTag t = ClientData.player(Pactos.M);
        Dios d = Dioses.de(Nbt.s(t, "dios"));
        if (d == null) {
            // sin pacto no se juega: si la ventana de elegir no está (algo la cerró), vuelve a abrirse sola al segundo y medio
            boolean falta = ClientData.has(com.axeliscore.data.PlayerStore.key(Pactos.M)) && com.axeliscore.plat.client.Screens.current() == null
                    && !mc.player.isSpectator();
            long ahora = System.currentTimeMillis();
            if (!falta) {
                sinPacto = 0;
            } else if (sinPacto == 0) {
                sinPacto = ahora;
            } else if (ahora - sinPacto > 1500) {
                sinPacto = 0;
                com.axeliscore.ui.ScreenRegistry.open(Pactos.PANTALLA);
            }
            return;
        }
        sinPacto = 0;
        int color = 0xFF000000 | d.color;
        float favor = Nbt.f(t, "favor"), med = Nbt.has(t, "med") ? Nbt.f(t, "med") : -1F;
        int nivel = Pactos.nivel(favor);
        boolean conMedidor = med >= 0 && !d.medidor.isEmpty();
        String nombreDios = Component.translatable(d.clave()).getString();
        // el panel se ensancha si el nombre del dios es largo (Quetzalcóatl)
        String nombre = Component.translatable(d.clave() + ".poder.nombre").getString();
        // ...y también si lo es el de su poder ("Grito de guerra"), para que no pise la cuenta de la espera
        int x = 6, y = 6, ph = conMedidor ? 47 : 37;
        int pw = Math.max(Math.max(124, 24 + Axelis.anchoEtiqueta(nombreDios, 2) + 34), 24 + Axelis.ancho(nombre) + 8 + Axelis.ancho("000 s") + 6);
        Axelis.panel(g, x, y, pw, ph, 0, 0.9F, 0.6F);
        g.renderItem(new ItemStack(Plat.item(d.emblema)), x + 4, y + 4);
        Axelis.etiqueta(g, nombreDios, x + 24, y + 5, color);
        // los tres niveles: un diamante por cada uno
        for (int n = 1; n <= 3; n++) {
            int dx = x + pw - 28 + n * 7;
            if (n <= nivel) {
                Axelis.diamante(g, dx, y + 8, 2, color, 1F);
            } else {
                Axelis.diamanteHueco(g, dx, y + 8, 2, Axelis.TENUE, 1F);
            }
        }
        Axelis.barra(g, x + 24, y + 16, pw - 30, 2, favor / 100F, color);
        // el poder: su tecla y, si falta, cuánto
        long ahora = mc.level.getGameTime(), hasta = Nbt.l(t, "cd");
        int max = Math.max(1, Nbt.i(t, "cdMax"));
        float falta = hasta > ahora && hasta - ahora <= max ? (hasta - ahora) / (float) max : 0F;
        int fin = Axelis.tecla(g, x + 5, y + 23, ModClient.teclaPoder());
        if (falta > 0) {
            Axelis.texto(g, nombre, fin + 4, y + 24, Axelis.TENUE);
            Axelis.textoDer(g, ((hasta - ahora + 19) / 20) + " s", x + pw - 6, y + 24, Axelis.GRIS);
            g.fill(fin + 4, y + 33, x + pw - 6, y + 34, Ui.alpha(Axelis.BLANCO, 0.2F));
            g.fill(fin + 4, y + 33, fin + 4 + Math.round((x + pw - 6 - fin - 4) * (1 - falta)), y + 34, color);
        } else {
            Axelis.texto(g, nombre, fin + 4, y + 24, Axelis.BLANCO);
            Axelis.diamante(g, x + pw - 9, y + 27, 2, Axelis.ORO, 1F);
        }
        if (conMedidor) {
            Axelis.texto(g, Component.translatable(d.medidor).getString(), x + 6, y + 36, med < 0.15F ? Axelis.ROJO_CLARO : Axelis.GRIS);
            Axelis.barra(g, x + 56, y + 39, pw - 62, 2, med, med < 0.15F ? Axelis.ROJO_CLARO : color);
        }
    }
}
