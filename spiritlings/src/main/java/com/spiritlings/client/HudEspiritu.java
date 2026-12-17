package com.spiritlings.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.Ui;
import com.spiritlings.Spiritlings;
import com.spiritlings.espiritu.Elemento;
import com.spiritlings.espiritu.Espiritus;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/**
 * Tu compañero en la pantalla de juego (arriba a la izquierda, chiquito): su retrato, su nombre, su nivel con la barra de lazo, y el
 * truco con su tecla y lo que le falta para volver.
 */
public final class HudEspiritu {
    private static final boolean DEBAJO = hay("com.divinepacts.DivinePacts");

    /** ¿Está ese mod? (por su clase: la lista de mods no se pregunta igual en todas las versiones) */
    private static boolean hay(String clase) {
        try {
            Class.forName(clase, false, HudEspiritu.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    private HudEspiritu() {
    }

    static void dibujar(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) {
            return;
        }
        CompoundTag t = ClientData.player(Spiritlings.MODID);
        String id = Nbt.s(t, "activo");
        Elemento e = Espiritus.elementoDe(id);
        if (e == null) {
            return;
        }
        boolean fuera = Nbt.b(t, "fuera");
        long desmayo = Nbt.l(t, id + ".desmayo") - mc.level.getGameTime();
        int color = 0xFF000000 | e.color;
        int lazo = Nbt.i(t, id + ".lazo"), nivel = Espiritus.nivel(lazo);
        String nombre = ModClient.nombre(t, id), nv = Component.translatable("spiritlings.nv", nivel).getString();
        // montado, la V es atacar hacia donde miras (no el truco)
        boolean montado = mc.player.getVehicle() instanceof com.spiritlings.espiritu.Espiritin;
        String truco = Component.translatable(montado ? "spiritlings.hud.montado" : e.truco()).getString();
        String ordenes = Component.translatable("spiritlings.orden." + Nbt.i(t, id + ".orden")).getString() + " · "
                + Component.translatable("spiritlings.actitud." + Espiritus.actitud(t, id)).getString();
        int pw = Math.max(Math.max(Math.max(112, 30 + Axelis.anchoEtiqueta(nombre, 2) + 8 + Axelis.ancho(nv) + 6), 44 + Axelis.ancho(truco) + Axelis.ancho("00 s") + 14),
                36 + Axelis.ancho(ordenes));
        // arriba a la izquierda; si está Divine Pacts (que pone ahí su panel), justo debajo
        int ph = 44, x = 6, y = 6 + (DEBAJO ? 52 : 0);
        float a = fuera ? 1F : 0.55F;
        Axelis.panel(g, x, y, pw, ph, 0, 0.9F * a, 0.6F * a);
        g.blitTint(ModClient.retrato(e, ModClient.forma(t, id)), x + 3, y + 4, 24, 24, 0, 0, 96, 96, 96, 96, fuera && desmayo <= 0 ? 0xFFFFFFFF : 0x88FFFFFF);
        Axelis.etiqueta(g, nombre, x + 30, y + 5, fuera ? color : Axelis.TENUE);
        Axelis.textoDer(g, nv, x + pw - 6, y + 5, Axelis.GRIS);
        int base = Espiritus.total(nivel), sig = Espiritus.total(nivel + 1);
        float frac = nivel >= Espiritus.NIVEL_MAX ? 1F : (lazo - base) / (float) Math.max(1, sig - base);
        Axelis.barra(g, x + 30, y + 15, pw - 36, 2, frac, fuera ? color : Axelis.TENUE);
        // su vida (roja; verde si está llena)
        int vida = Nbt.i(t, "hud.vida"), max = Math.max(1, Nbt.i(t, "hud.max"));
        Axelis.barra(g, x + 30, y + 19, pw - 36, 2, desmayo > 0 ? 0F : Math.min(1F, vida / (float) max), vida >= max ? 0xFF5BD45B : 0xFFE0453A);
        Axelis.texto(g, ordenes, x + 30, y + 23, Axelis.TENUE);
        if (desmayo > 0) {
            Axelis.texto(g, Component.translatable("spiritlings.hud.desmayado", (desmayo + 19) / 20).getString(), x + 30, y + 33, 0xFFE0453A);
            return;
        }
        if (!fuera) {
            int fin = Axelis.tecla(g, x + 30, y + 32, ModClient.tecla(Spiritlings.TECLA_LLAMAR, "H"));
            Axelis.texto(g, Component.translatable("spiritlings.hud.guardado").getString(), fin + 4, y + 33, Axelis.TENUE);
            return;
        }
        long ahora = mc.level.getGameTime(), hasta = Nbt.l(t, "cd");
        int cmax = Math.max(1, Nbt.i(t, "cdMax"));
        float falta = !montado && hasta > ahora && hasta - ahora <= cmax ? (hasta - ahora) / (float) cmax : 0F;
        int fin = Axelis.tecla(g, x + 30, y + 32, ModClient.tecla(Spiritlings.TECLA_TRUCO, "V"));
        if (falta > 0) {
            Axelis.texto(g, truco, fin + 4, y + 33, Axelis.TENUE);
            Axelis.textoDer(g, ((hasta - ahora + 19) / 20) + " s", x + pw - 6, y + 33, Axelis.GRIS);
            g.fill(fin + 4, y + 41, x + pw - 6, y + 42, Ui.alpha(Axelis.BLANCO, 0.2F));
            g.fill(fin + 4, y + 41, fin + 4 + Math.round((x + pw - 6 - fin - 4) * (1 - falta)), y + 42, color);
        } else {
            Axelis.texto(g, truco, fin + 4, y + 33, Axelis.BLANCO);
            Axelis.diamante(g, x + pw - 9, y + 36, 2, Axelis.ORO, 1F);
        }
    }

}
