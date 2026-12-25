package com.celular.client;

import com.axeliscore.test.ClientTest;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Solo para grabar videos (no va en el mod: {@code src/video} se compila únicamente en el flujo "Grabar tomas"). Registra los escenarios
 * de la grabadora del Core: {@code celular_explora} busca lugares bonitos en el mundo y les toma fotos; {@code celular_tomas} graba.
 */
@Mod.EventBusSubscriber(modid = "celular", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TomasCelular {
    private TomasCelular() {
    }

    @SubscribeEvent
    public static void inicio(FMLClientSetupEvent e) {
        ClientTest.scenario("celular_explora", TomasCelular::explora);
        ClientTest.scenario("celular_lugares", Lugares::escenario);
        ClientTest.scenario("celular_tomas", Escenas::escenario);
        ClientTest.scenario("celular_mapa", MapaBotones::escenario);
        ClientTest.scenario("celular_nuevas", Nuevas::escenario);
    }

    static ServerLevel nivel() {
        return Minecraft.getInstance().getSingleplayerServer().overworld();
    }

    /** La altura del suelo (sin contar hojas) en esa columna; carga el pedazo de mundo si hace falta. En el hilo del servidor. */
    static int suelo(int x, int z) {
        ServerLevel l = nivel();
        l.getChunk(x >> 4, z >> 4);
        return l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private static void explora(ClientTest.Script t) {
        Map<String, BlockPos> sitios = new LinkedHashMap<>();
        boolean[] listo = {false};
        t.add("reglas", 1000, () -> {
            t.cmd("gamemode creative @a");
            t.cmd("time set 2500");
            t.cmd("weather clear 999999");
            t.cmd("gamerule doDaylightCycle false");
            t.cmd("gamerule doMobSpawning false");
            t.cmd("gamerule sendCommandFeedback false");
            Minecraft.getInstance().options.hideGui = true;
        });
        t.add("buscar", 500, () -> Minecraft.getInstance().getSingleplayerServer().execute(() -> {
            try {
                ServerLevel l = nivel();
                BlockPos s = l.getSharedSpawnPos();
                sitios.put("inicio", s);
                for (String b : new String[]{"cherry_grove", "meadow", "flower_forest", "sunflower_plains"}) {
                    var k = ResourceKey.create(Registries.BIOME, new ResourceLocation(b));
                    var p = l.findClosestBiome3d(h -> h.is(k), s, 3200, 32, 64);
                    if (p != null) {
                        sitios.put(b, p.getFirst());
                    }
                }
                BlockPos v = l.findNearestMapStructure(StructureTags.VILLAGE, s, 60, false);
                if (v != null) {
                    sitios.put("aldea", v);
                }
                for (var e : new LinkedHashMap<>(sitios).entrySet()) {
                    BlockPos p = e.getValue();
                    int y = suelo(p.getX(), p.getZ());
                    sitios.put(e.getKey(), new BlockPos(p.getX(), y, p.getZ()));
                    t.log("SITIO " + e.getKey() + " " + p.getX() + " " + y + " " + p.getZ());
                }
            } catch (Throwable ex) {
                t.log("SITIO error " + ex);
            }
            listo[0] = true;
        }));
        t.waitFor("lugares", 10 * 60 * 1000L, () -> listo[0]);
        for (String n : new String[]{"inicio", "cherry_grove", "meadow", "flower_forest", "sunflower_plains", "aldea"}) {
            t.add("ir a " + n, 14000, () -> {
                BlockPos p = sitios.get(n);
                if (p != null) {
                    t.cmd("tp @a " + (p.getX() + 0.5) + " " + (p.getY() + 5) + " " + (p.getZ() + 0.5) + " 0 12");
                    Minecraft.getInstance().player.getAbilities().flying = true;
                }
            });
            for (int g = 0; g < 4; g++) {
                int yaw = g * 90;
                t.add("girar", 3500, () -> {
                    if (sitios.containsKey(n)) {
                        BlockPos p = sitios.get(n);
                        Minecraft.getInstance().player.getAbilities().flying = true;
                        t.cmd("tp @a " + (p.getX() + 0.5) + " " + (p.getY() + 5) + " " + (p.getZ() + 0.5) + " " + yaw + " 12");
                    }
                });
                t.add("foto", 600, () -> {
                    if (sitios.containsKey(n)) {
                        t.shot(n + "_" + yaw);
                    }
                });
            }
        }
    }
}
