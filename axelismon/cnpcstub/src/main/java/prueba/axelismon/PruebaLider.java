package prueba.axelismon;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.ShowdownActionResponse;
import com.cobblemon.mod.common.battles.ShowdownMoveset;
import com.cobblemon.mod.common.battles.ai.RandomBattleAI;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;

/** El juego de verdad con Cobblemon: habla con Rafa, pelea la batalla completa contra él y recoge sus premios (fotos). */
final class PruebaLider {
    private PruebaLider() {
    }

    private static int ticks;
    private static int paso;
    private static int desde;
    private static int batallas;

    private static void orden(Minecraft mc, String... c) {
        MinecraftServer s = mc.getSingleplayerServer();
        s.execute(() -> {
            for (String x : c) {
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), x);
            }
        });
    }

    private static void di(String t) {
        System.out.println("[PRUEBA] " + t);
    }

    private static void foto(Minecraft mc, String n) {
        Screenshot.grab(mc.gameDirectory, n + ".png", mc.getMainRenderTarget(), c -> di("foto " + n));
    }

    private static boolean charla(Minecraft mc) {
        return mc.screen != null && mc.screen.getClass().getSimpleName().equals("PantallaCharla");
    }

    private static void hablar(Minecraft mc, String nombre) {
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e.getName().getString().equals(nombre)) {
                mc.gameMode.interact(mc.player, e, InteractionHand.MAIN_HAND);
                return;
            }
        }
        di("FALLA: no está " + nombre);
    }

    private static void enter(Minecraft mc) {
        if (mc.screen != null) {
            mc.screen.keyPressed(257, 0, 0);
        }
    }

    /** Pasa todas las líneas: dos veces Enter por cada una, sin elegir botón. */
    private static void alFinal(Minecraft mc) {
        try {
            var f = mc.screen.getClass().getDeclaredField("cual");
            f.setAccessible(true);
            var d = mc.screen.getClass().getDeclaredField("de");
            d.setAccessible(true);
            Object p = d.get(mc.screen);
            f.set(mc.screen, ((List<?>) p.getClass().getMethod("lineas").invoke(p)).size() - 1);
            enter(mc);
        } catch (ReflectiveOperationException x) {
            di("FALLA " + x);
        }
    }

    static void registrar() {
        ClientTickEvents.END_CLIENT_TICK.register(c -> c.getToasts().clear());
        // el jugador automático: cada medio segundo elige una jugada
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            if (s.getTickCount() % 10 != 0) {
                return;
            }
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                PokemonBattle b = BattleRegistry.getBattleByParticipatingPlayer(p);
                BattleActor a = b == null ? null : b.getActor(p);
                if (a == null || !a.getMustChoose() || a.getRequest() == null) {
                    continue;
                }
                try {
                    List<ShowdownActionResponse> r = new ArrayList<>();
                    for (int i = 0; i < a.getActivePokemon().size(); i++) {
                        ShowdownMoveset m = a.getRequest().getActive() == null ? null : a.getRequest().getActive().get(i);
                        r.add(new RandomBattleAI().choose(a.getActivePokemon().get(i), b, a.getSide(), m, a.getRequest().getForceSwitch() != null && a.getRequest().getForceSwitch().contains(true)));
                    }
                    a.setActionResponses(r);
                    batallas++;
                } catch (Throwable x) {
                    di("FALLA jugada: " + x);
                }
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level == null) {
                if (ticks == 0 && mc.getOverlay() == null) {
                    java.util.Map<String, String> usa = new java.util.TreeMap<>();
                    for (var k : mc.options.keyMappings) {
                        if (!k.isUnbound() && !k.getName().startsWith("key.jei.")) { // las de JEI solo viven en sus ventanas
                            String otra = usa.put(k.saveString(), k.getName());
                            if (otra != null) {
                                di("FALLA: tecla repetida " + k.saveString() + ": " + otra + " y " + k.getName());
                            }
                        }
                    }
                    di("teclas: " + usa);
                }
                if (mc.getOverlay() == null && mc.screen != null && mc.screen.getClass().getSimpleName().equals("PantallaInicio") && ++ticks == 40) {
                    ticks = 41;
                    mc.createWorldOpenFlows().openWorld("prueba", () -> di("FALLA: no abrió el mundo"));
                }
                return;
            }
            if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) {
                return;
            }
            desde++;
            if (desde > 3600) {
                di("FALLA: se acabó el tiempo en el paso " + paso);
                foto(mc, "lider_z_atorado");
                mc.stop();
                return;
            }
            switch (paso) {
                case 0 -> {
                    if (desde == 40) {
                        orden(mc, "gamerule doDaylightCycle false", "gamerule doMobSpawning false", "time set 5000", "serie iniciar", "gamemode survival @a",
                                "fill -9 99 -9 9 99 9 minecraft:polished_andesite", "fill -9 100 -9 9 106 -9 minecraft:deepslate_bricks",
                                "setblock 2 100 -1 axelismon:trofeo_rafa[facing=south]", "setblock 1 100 -1 minecraft:lantern", "setblock 3 100 -1 axelismon:trofeo_rafa[facing=east]", "lugar crear Santuario_de_Prueba -8 90 -8 8 120 8 0 true", "tp @a 0.5 100 3.6 180 5", "lider poner rafa 0.5 100 0.5 0",
                                "lider poner beto -2.5 100 0.5 0", "lider poner rocio 5.5 100 0.5 0", "cupula crear zona5 60 -20 120 40 1 4 100", "cupula crear zona2 -120 -20 -60 40 1 1 100", "fill -40 99 10 40 99 40 minecraft:grass_block", "spawnpokemonat 18 100 14 charmander level=5", "spawnpokemonat -18 100 14 pikachu level=5", "spawnpokemonat 20 100 26 onix level=5", "spawnpokemonat -20 100 26 snorlax level=5", "spawnpokemonat 0 100 28 bulbasaur level=5", "spawnpokemonat 9 100 20 pidgey level=5", "spawnpokemonat -9 100 20 zubat level=5", "summon minecraft:cow 0 100 16");
                        mc.getSingleplayerServer().execute(() -> {
                            ServerPlayer sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                            Cobblemon.INSTANCE.getStorage().getParty(sp).add(PokemonProperties.Companion.parse("squirtle level=40").create(sp));
                        });
                    }
                    if (desde == 125) {
                        orden(mc, "lugar quitar Santuario_de_Prueba", "lugar crear Santuario_Dos -8 90 -8 8 120 8 0 true", "lider ganar rafa @p", "lider olvidar @p", "medalla quitar @p 1", "clear @a");
                    }
                    if (desde == 132 || desde == 138 || desde == 146 || desde == 165) {
                        foto(mc, "lider_0_aviso_" + (1000 + desde));
                    }
                    if (desde == 172) {
                        foto(mc, "lider_a_los_tres");
                    }
                    if (desde == 200 && charla(mc)) {
                        mc.setScreen(null);
                    }
                    if (desde == 205) {
                        // a la fuerza, sin pasar por la plática: no debe empezar, y Rafa contesta que falta Beto
                        mc.getSingleplayerServer().execute(() -> {
                            var sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                            for (var e : sp.serverLevel().getEntitiesOfClass(com.cobblemon.mod.common.entity.npc.NPCEntity.class, sp.getBoundingBox().inflate(12))) {
                                if (e.getName().getString().equals("Rafa")) {
                                    var r = com.cobblemon.mod.common.battles.BattleBuilder.INSTANCE.pvn(sp, e, null, com.cobblemon.mod.common.battles.BattleFormat.Companion.getGEN_9_SINGLES(), false, false);
                                    boolean pelea = com.cobblemon.mod.common.battles.BattleRegistry.getBattleByParticipatingPlayer(sp) != null;
                                    di((pelea ? "FALLA: " : "") + "reto a la fuerza a Rafa: " + r.getClass().getSimpleName() + ", en pelea " + pelea);
                                }
                            }
                        });
                        hablar(mc, "Rafa");
                    }
                    if (desde == 232) {
                        foto(mc, "lider_b_falta");
                    }
                    if (desde == 234) {
                        alFinal(mc);
                    }
                    if (desde == 243) {
                        foto(mc, "lider_c_falta_fin");
                        enter(mc);
                    }
                    if (desde == 250) {
                        orden(mc, "lider ganar beto @p");
                    }
                    if (desde == 330) {
                        di("Beto felicita: " + charla(mc));
                        alFinal(mc);
                    }
                    if (desde == 350) {
                        foto(mc, "lider_d_premio_beto");
                        enter(mc);
                        orden(mc, "lider ganar rocio @p");
                    }
                    if (desde == 440 && charla(mc)) {
                        alFinal(mc);
                    }
                    if (desde == 455) {
                        foto(mc, "lider_e_premio_rocio");
                        enter(mc);
                    }
                    if (desde == 480) {
                        hablar(mc, "Rafa");
                    }
                    if (desde == 520) {
                        foto(mc, "lider_f_hola");
                        alFinal(mc);
                    }
                    if (desde == 535) {
                        foto(mc, "lider_g_botones");
                    }
                    if (desde == 540) {
                        enter(mc);
                        sigue();
                    }
                }
                case 1 -> {
                    if (desde == 60 || desde == 140 || desde == 260 || desde == 420) {
                        foto(mc, "lider_h_batalla_" + (1000 + desde));
                    }
                    if (desde > 60 && charla(mc)) {
                        di("batalla terminada en " + desde + " ticks, jugadas: " + batallas);
                        sigue();
                    }
                }
                case 2 -> {
                    if (desde == 40) {
                        foto(mc, "lider_i_perdio");
                        alFinal(mc);
                    }
                    if (desde == 65) {
                        foto(mc, "lider_j_premios");
                        mc.getSingleplayerServer().execute(() -> {
                            ServerPlayer sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                            di("medalla: " + sp.getTags().contains("medalla_1") + ", trofeo: " + sp.getInventory().hasAnyMatching(x -> x.toString().contains("trofeo_rafa"))
                                    + ", llaves: " + sp.getInventory().items.stream().filter(x -> x.toString().contains("llave")).mapToInt(net.minecraft.world.item.ItemStack::getCount).sum());
                        });
                    }
                    if (desde == 70) {
                        enter(mc);
                    }
                    if (desde == 90) {
                        mc.setScreen(new InventoryScreen(mc.player));
                    }
                    if (desde == 110) {
                        foto(mc, "lider_k_inventario");
                        mc.setScreen(null);
                        hablar(mc, "Rafa");
                    }
                    if (desde == 150) {
                        foto(mc, "lider_l_practica");
                        enter(mc);
                        mc.setScreen(null);
                        orden(mc, "tp @a 2.0 100 1.6 180 28");
                    }
                    if (desde == 190) {
                        foto(mc, "lider_m_trofeo");
                        orden(mc, "fill 40 99 0 60 99 20 minecraft:polished_andesite", "tp @a 51.5 100 10.5 -90 -18");
                    }
                    if (desde == 270) {
                        foto(mc, "lider_n_cupula_sin_nombre");
                        di("lider terminado");
                        mc.stop();
                    }
                }
                default -> {
                }
            }
        });
    }

    private static void sigue() {
        paso++;
        desde = 0;
    }
}
