package prueba.axelismon;

import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState;
import com.cobblemon.mod.common.client.render.models.blockbench.repository.VaryingModelRepository;
import com.cobblemon.mod.common.pokemon.Species;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Con los mods de Pokémon juntos: cuáles no tienen modelo o textura, y una foto de grupo de todos los nuevos. */
final class PruebaPokes {
    private PruebaPokes() {
    }

    private static int ticks;
    private static final List<Species> NUEVOS = new ArrayList<>();
    private static final int COLS = 9;
    private static final int FILAS = 4;

    private static void orden(Minecraft mc, String... c) {
        MinecraftServer s = mc.getSingleplayerServer();
        s.execute(() -> {
            for (String x : c) {
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), x);
            }
        });
    }

    private static void revisar() {
        Set<String> base = new HashSet<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(Class.forName("com.axelismon.Axelismon").getResourceAsStream("/data/axelismon/especies_base.txt")))) {
            r.lines().forEach(base::add);
        } catch (Exception e) {
            System.out.println("[PRUEBA] FALLA: " + e);
        }
        int bien = 0;
        StringBuilder mal = new StringBuilder();
        for (Species s : PokemonSpecies.INSTANCE.getImplemented()) {
            var id = s.getResourceIdentifier();
            if (!base.contains(id.getPath())) {
                NUEVOS.add(s);
            }
            FloatingState e = new FloatingState();
            try {
                boolean hay = VaryingModelRepository.INSTANCE.getVariations().containsKey(id);
                VaryingModelRepository.INSTANCE.getPoser(id, e);
                var t = VaryingModelRepository.INSTANCE.getTextureNoSubstitute(id, e);
                if (!hay || Minecraft.getInstance().getResourceManager().getResource(t).isEmpty()) {
                    mal.append(id).append(hay ? "(textura) " : "(modelo) ");
                } else {
                    bien++;
                }
            } catch (Throwable x) {
                mal.append(id).append("(").append(x.getClass().getSimpleName()).append(") ");
            }
        }
        NUEVOS.sort(java.util.Comparator.comparing(x -> x.getResourceIdentifier().toString()));
        System.out.println("[PRUEBA] con modelo y textura: " + bien + "; nuevos: " + NUEVOS.size());
        System.out.println("[PRUEBA] sin skin: " + mal);
    }

    private static void poner(Minecraft mc, int pagina) {
        MinecraftServer s = mc.getSingleplayerServer();
        s.execute(() -> {
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "kill @e[type=cobblemon:pokemon]");
            ServerLevel w = s.overworld();
            StringBuilder n = new StringBuilder();
            for (int i = 0; i < COLS * FILAS && pagina * COLS * FILAS + i < NUEVOS.size(); i++) {
                Species q = NUEVOS.get(pagina * COLS * FILAS + i);
                try {
                    var e = PokemonProperties.Companion.parse(q.getResourceIdentifier() + " level=20 uncatchable").createEntity(w);
                    e.setNoAi(true);
                    e.moveTo(0.5 + (i % COLS - COLS / 2) * 3.4, -60 + 0, 0.5 - (i / COLS) * 5, 0, 0);
                    e.setYBodyRot(0);
                    e.setYHeadRot(0);
                    w.addFreshEntity(e);
                    n.append(q.getResourceIdentifier().getPath()).append(' ');
                } catch (Throwable x) {
                    System.out.println("[PRUEBA] no se pudo poner a " + q.getResourceIdentifier() + ": " + x);
                }
            }
            System.out.println("[PRUEBA] grupo " + pagina + ": " + n);
        });
    }

    static void registrar() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            mc.getToasts().clear();
            if (mc.level == null) {
                if (mc.getOverlay() == null && mc.screen != null && mc.screen.getClass().getSimpleName().equals("PantallaInicio") && ++ticks == 40) {
                    ticks = 0;
                    mc.createWorldOpenFlows().openWorld("prueba", () -> System.out.println("[PRUEBA] FALLA: no abrió el mundo"));
                }
                return;
            }
            if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) {
                return;
            }
            ticks++;
            if (mc.screen != null && ticks % 20 == 0) {
                mc.setScreen(null);
            }
            if (ticks == 60) {
                orden(mc, "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "gamerule doPokemonSpawning false", "time set 3000", "gamemode creative @a", "tp @a 0.5 -52 16 180 24");
                revisar();
            }
            if (ticks == 70) {
                mc.player.getAbilities().flying = true;
                mc.options.hideGui = true;
            }
            int t = ticks - 100;
            int paginas = (NUEVOS.size() + COLS * FILAS - 1) / (COLS * FILAS);
            if (t >= 0 && t % 70 == 0 && t / 70 < paginas) {
                poner(mc, t / 70);
            }
            if (t > 0 && t % 70 == 62 && t / 70 < paginas) {
                String n = String.format("pokes_%02d", t / 70);
                Screenshot.grab(mc.gameDirectory, n + ".png", mc.getMainRenderTarget(), c -> {
                });
            }
            if (t == paginas * 70 + 20 && ticks > 200) {
                Runtime r = Runtime.getRuntime();
                System.out.println("[PRUEBA] memoria en uso: " + (r.totalMemory() - r.freeMemory()) / 1_000_000 + " MB");
                System.out.println("[PRUEBA] pokes terminado");
                mc.stop();
            }
        });
    }
}
