package com.axelismon.client;

import com.axelismon.Axelismon;
import com.axelismon.Config;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Una tecla, una acción. La primera vez que ve cada tecla (también las de un mod que se agregue después) quita las que nadie usa y las que repiten una
 * que ya tiene dueño. Las que ya vio no las vuelve a tocar: lo que el jugador cambie en Controles se queda.
 */
final class Teclas {
    private Teclas() {
    }

    /** Las importantes, en orden: si dos piden la misma tecla, gana la que está primero. */
    private static final List<String> PRIMERO = List.of("key.attack", "key.use", "key.forward", "key.left", "key.back", "key.right", "key.jump", "key.sneak", "key.sprint",
            "key.inventory", "key.drop", "key.swapOffhand", "key.chat", "key.command", "key.playerlist", "key.pickItem", "key.togglePerspective", "key.screenshot",
            "key.fullscreen", "key.hotbar.1", "key.hotbar.2", "key.hotbar.3", "key.hotbar.4", "key.hotbar.5", "key.hotbar.6", "key.hotbar.7", "key.hotbar.8",
            "key.hotbar.9", "key.cobblemon.throwpartypokemon", "key.cobblemon.upshiftparty", "key.cobblemon.downshiftparty", "key.cobblemon.ridingfreelook",
            "key.celular.open", "key.celular.answer", "key.celular.hangup", "key.axelismon.mapa", "key.cobblemon.summary", "Quest Log");

    /** Las que sí cambian de tecla: la M es del mapa, así que el resumen del Pokémon va en la P. */
    private static final Map<String, String> MUEVE = Map.of("key.cobblemon.summary", "key.keyboard.p");

    /** Las que nadie usa: se quedan sin tecla. De Xaero no queda ninguna: la M abre el mapa de la isla. */
    private static final Set<String> QUITA = Set.of("key.socialInteractions", "key.advancements", "key.saveToolbarActivator", "key.loadToolbarActivator", "key.smoothCamera",
            "key.spectatorOutlines", "key.cobblemon.hideparty", "Scene1 start/pause", "Scene2 start/pause", "Scene3 start/pause", "Scene reset");

    static void registrar() {
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
            if (Config.actual.ordenarTeclas) {
                ordenar(mc);
            }
        });
    }

    static int ordenar(Minecraft mc) {
        Set<String> vistas = new HashSet<>(Config.actual.teclasVistas);
        Set<String> ocupadas = new HashSet<>();
        KeyMapping[] l = mc.options.keyMappings.clone();
        java.util.Arrays.sort(l, java.util.Comparator.comparingInt(k -> PRIMERO.contains(k.getName()) ? PRIMERO.indexOf(k.getName()) : PRIMERO.size()));
        for (KeyMapping k : l) {
            if (vistas.contains(k.getName()) && !k.isUnbound() && !k.getName().startsWith("key.jei.")) {
                ocupadas.add(k.saveString());
            }
        }
        int cambios = 0;
        // antes la M era del mapa de Xaero; quien ya lo tenía así, pasa al de la isla
        if (!vistas.contains("key.axelismon.mapa")) {
            for (KeyMapping k : l) {
                if (k.getName().equals("gui.xaero_open_map") && !k.isUnbound()) {
                    ocupadas.remove(k.saveString());
                    k.setKey(InputConstants.UNKNOWN);
                    cambios++;
                }
            }
        }
        for (KeyMapping k : l) {
            String n = k.getName();
            // las de JEI solo sirven dentro de sus ventanas y no estorban: se quedan (la 1.15.0 se las quitaba)
            if (n.startsWith("key.jei.")) {
                if (vistas.contains(n)) {
                    Config.actual.teclasVistas.remove(n);
                    if (k.isUnbound() && !k.isDefault()) {
                        k.setKey(k.getDefaultKey());
                        cambios++;
                    }
                }
                continue;
            }
            if (vistas.contains(n)) {
                continue;
            }
            Config.actual.teclasVistas.add(n);
            if (k.isUnbound()) {
                continue;
            }
            if (MUEVE.containsKey(n) && k.isDefault()) {
                k.setKey(InputConstants.getKey(MUEVE.get(n)));
                cambios++;
            }
            boolean sobra = QUITA.contains(n) || n.startsWith("gui.xaero_");
            if (sobra || !ocupadas.add(k.saveString())) {
                Axelismon.LOG.info("[Axelismon] Tecla quitada: {} ({})", n, k.saveString());
                k.setKey(InputConstants.UNKNOWN);
                cambios++;
            }
        }
        if (Config.actual.teclasVistas.size() != vistas.size()) {
            Config.guardar();
        }
        if (cambios > 0) {
            KeyMapping.resetMapping();
            mc.options.save();
        }
        return cambios;
    }
}
