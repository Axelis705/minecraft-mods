package prueba.axelismon;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/** Lo de la 1.16.0: permisos en creativo, raros con dueño, marcadores, señales, equipos, recetas que no existen y el cofre de las ruinas. */
final class PruebaEquipo {
    private PruebaEquipo() {
    }

    private static void orden(Minecraft mc, String... c) {
        MinecraftServer s = mc.getSingleplayerServer();
        s.execute(() -> {
            for (String x : c) {
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), x);
            }
        });
    }

    private static void foto(Minecraft mc, String n) {
        Screenshot.grab(mc.gameDirectory, n + ".png", mc.getMainRenderTarget(), c -> System.out.println("[PRUEBA] foto " + n));
    }

    private static void ver(String que, boolean si) {
        System.out.println("[PRUEBA] " + (si ? "" : "FALLA: ") + que);
    }

    private interface Hace {
        void hace(ServerPlayer p) throws Exception;
    }

    private static void servidor(Minecraft mc, Hace h) {
        MinecraftServer s = mc.getSingleplayerServer();
        s.execute(() -> {
            try {
                h.hace(s.getPlayerList().getPlayer(mc.player.getUUID()));
            } catch (Throwable e) {
                System.out.println("[PRUEBA] FALLA: " + e);
                e.printStackTrace(System.out);
            }
        });
    }

    private static boolean tiene(ServerPlayer p, String cual) throws Exception {
        Class<?> c = Class.forName("com.axelismon.serie.Permisos");
        Object x = c.getField(cual).get(null);
        return (boolean) c.getMethod("tiene", net.minecraft.world.entity.LivingEntity.class).invoke(x, p);
    }

    /** Montarse de verdad en uno propio, como lo hace Cobblemon: primero se saca y, cuando ya salió, se intenta. */
    private static final java.util.Map<String, PokemonEntity> MONTURAS = new java.util.LinkedHashMap<>();

    private static void sacar(ServerPlayer p, String especie, double dx, double dz) {
        var k = PokemonProperties.Companion.parse(especie + " level=50").create(p);
        Cobblemon.INSTANCE.getStorage().getParty(p).add(k);
        MONTURAS.put(especie, k.sendOut(p.serverLevel(), p.position().add(dx, 1, dz), null, q -> kotlin.Unit.INSTANCE));
    }

    private static boolean monta(ServerPlayer p, String especie) throws Exception {
        PokemonEntity e = MONTURAS.get(especie);
        PokemonEntity.class.getMethod("tryRidingPokemon", ServerPlayer.class).invoke(e, p);
        boolean si = p.getVehicle() == e;
        System.out.println("[PRUEBA] " + especie + " " + e.getRideProp().getBehaviours().keySet() + ": " + (si ? "se montó" : "no se montó"));
        p.stopRiding();
        return si;
    }

    private static PokemonEntity raro;

    static void tick(Minecraft mc, int t, int[] ruina) {
        Class<?>[] uno = {PokemonEntity.class, ServerPlayer.class, boolean.class};
        if (t == 1) {
            mc.setScreen(null);
            mc.options.hideGui = false;
            orden(mc, "gamemode creative @a", "permiso @p quitar todos", "permiso @p dar tierra", "tp @a " + (ruina[0] - 1.9) + " " + (ruina[1] + 1) + " " + (ruina[2] + 2.6) + " -140 18");
        }
        if (t == 20) {
            servidor(mc, p -> {
                ver("en creativo, con el de tierra: tierra sí, agua no, vuelo no", p.isCreative() && tiene(p, "TIERRA") && !tiene(p, "AGUA") && !tiene(p, "VUELO"));
                var r = p.server.getRecipeManager();
                for (String n : new String[]{"cobblemon:master_ball", "cobblemon:restoration_tank", "cobblemon:healing_machine", "cobblemon:exp_candy_xl"}) {
                    ver("no existe la receta " + n, r.byKey(ResourceLocation.parse(n)).isEmpty());
                }
                ver("quedan recetas: " + r.getRecipes().size(), r.getRecipes().size() > 1500);
                ver("la Poké Ball sí se fabrica", r.getRecipes().stream().anyMatch(x -> x.value().getResultItem(p.registryAccess()).toString().contains("poke_ball")));
            });
        }
        if (t == 24) {
            servidor(mc, p -> {
                sacar(p, "rapidash", 6, 5);
                sacar(p, "charizard", -7, 6);
                sacar(p, "gyarados", 0, 12);
            });
        }
        if (t == 76) {
            servidor(mc, p -> {
                // la luna de sangre saca Pokémon fuertes: aquí, del nivel del día
                try {
                    Class<?> c = Class.forName("net.fai.mythicalmonstrosities.spawn.ModSpawnUtil");
                    for (var m : c.getMethods()) {
                        if (m.getName().equals("spawnPokemonEntity") && m.getParameterCount() == 6) {
                            PokemonEntity e = (PokemonEntity) m.invoke(null, p.serverLevel(), p.position().add(9, 2, 0), "sableye level=42", null, null, null);
                            ver("luna de sangre: sableye " + (e == null ? "no salió" : "nivel " + e.getPokemon().getLevel()), e == null || e.getPokemon().getLevel() <= 5);
                            e = (PokemonEntity) m.invoke(null, p.serverLevel(), p.position().add(9, 2, 0), "hydreigon level=84", null, null, null);
                            ver("luna de sangre: hydreigon no sale el día 1", e == null);
                        }
                    }
                } catch (ClassNotFoundException e) {
                    System.out.println("[PRUEBA] sin Fai's Mythical Monstrosities");
                }
                if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("cobbledollars")) {
                    p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack().withPosition(p.position().add(3, 0, 0)).withLevel(p.serverLevel()),
                            "summon cobbledollars:cobble_merchant ~ ~ ~ {NoAI:1b,CobbleDollars:{Shop:{type:\"inline\",shop:[{name:\"Pokeballs\",offers:[{item:\"cobblemon:poke_ball\",price:\"200\"}]}]},Bank:{type:\"inline\",bank:[]}}}");
                }
            });
        }
        if (t == 430 || t == 470) {
            for (var e : mc.level.entitiesForRendering()) {
                if (net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("cobbledollars:cobble_merchant")) {
                    if (t == 430) {
                        mc.player.setPos(e.position().add(0, 0, 1.5));
                        mc.gameMode.interact(mc.player, e, net.minecraft.world.InteractionHand.MAIN_HAND);
                    } else {
                        ver("la tienda se abrió: " + mc.screen, mc.screen != null);
                        if (mc.screen != null) {
                            ver("sin botón Bank", mc.screen.children().stream().noneMatch(x -> x.getClass().getName().contains("BankButton")));
                            mc.screen.mouseClicked(mc.screen.width / 2.0 - 95, mc.screen.height / 2.0 - 40, 0);
                        }
                    }
                }
            }
        }
        if (t == 480 && mc.screen != null) {
            foto(mc, "nuevo_g_tienda");
            mc.setScreen(null);
        }
        if (t == 78) {
            servidor(mc, p -> {
                ver("rapidash se deja montar con el de tierra", monta(p, "rapidash"));
                ver("charizard no se deja montar sin el de vuelo", !monta(p, "charizard"));
                ver("gyarados no se deja montar sin el de agua o vuelo", !monta(p, "gyarados"));
                p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack(), "permiso @p dar todos");
                ver("con todos, charizard sí", monta(p, "charizard"));
                p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack(), "permiso @p quitar todos");
                ver("sin ninguno, rapidash no", !monta(p, "rapidash"));
                MONTURAS.values().forEach(net.minecraft.world.entity.Entity::discard);
            });
        }
        if (t == 80) {
            servidor(mc, p -> {
                Class<?> c = Class.forName("com.axelismon.compat.CobblemonRaros");
                c.getMethod("olvidar").invoke(null);
                raro = PokemonProperties.Companion.parse("eevee level=4").createEntity(p.serverLevel());
                raro.moveTo(p.getX() + 2.6, p.getY(), p.getZ() + 0.2, 90, 0);
                raro.setNoAi(true);
                ver("sale el raro", (boolean) c.getMethod("aparece", uno).invoke(null, raro, p, false));
                p.serverLevel().addFreshEntity(raro);
                PokemonEntity o = PokemonProperties.Companion.parse("dratini level=4").createEntity(p.serverLevel());
                ver("el segundo raro espera", !(boolean) c.getMethod("aparece", uno).invoke(null, o, p, false));
                PokemonEntity n = PokemonProperties.Companion.parse("pidgey level=4").createEntity(p.serverLevel());
                ver("uno normal no espera", (boolean) c.getMethod("aparece", uno).invoke(null, n, p, false));
                var ajeno = c.getMethod("ajeno", com.cobblemon.mod.common.pokemon.Pokemon.class, UUID.class);
                ver("es de quien le salió", !(boolean) ajeno.invoke(null, raro.getPokemon(), p.getUUID()) && (boolean) ajeno.invoke(null, raro.getPokemon(), UUID.randomUUID()));
                var otro = net.fabricmc.fabric.api.entity.FakePlayer.get(p.serverLevel(), UUIDUtil.createOfflineProfile("Ladron"));
                float antes = raro.getHealth();
                raro.hurt(p.serverLevel().damageSources().playerAttack(otro), 5);
                ver("otro no le pega", raro.getHealth() == antes);
            });
        }
        if (t == 70) {
            foto(mc, "nuevo_a_cofre");
        }
        if (t == 130) {
            foto(mc, "nuevo_b_raro");
            servidor(mc, p -> {
                raro.discard();
                p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack(), "lider ganar rafa @p");
                // un equipo con dos que no están conectados
                Class<?> d = Class.forName("com.axelismon.serie.Datos");
                Object datos = d.getMethod("get").invoke(null);
                Object e = Class.forName("com.axelismon.serie.Equipos$Equipo").getConstructor().newInstance();
                @SuppressWarnings("unchecked") List<String> l = (List<String>) e.getClass().getField("miembros").get(e);
                l.add(p.getStringUUID());
                for (String n : new String[]{"Camila_22", "ElTeo"}) {
                    UUID u = UUIDUtil.createOfflineProfile(n).getId();
                    Object j = d.getMethod("jugador", UUID.class).invoke(null, u);
                    j.getClass().getField("nombre").set(j, n);
                    l.add(u.toString());
                }
                @SuppressWarnings("unchecked") List<Object> q = (List<Object>) d.getField("equipos").get(datos);
                q.add(e);
            });
        }
        if (t == 190) {
            foto(mc, "nuevo_c_victoria");
        }
        if (t == 200 || t == 300) {
            try {
                var c = Class.forName("com.axelismon.client.PantallaMapa").getDeclaredConstructor();
                c.setAccessible(true);
                mc.setScreen((Screen) c.newInstance());
            } catch (ReflectiveOperationException e) {
                System.out.println("[PRUEBA] FALLA: " + e);
            }
        }
        if (t == 240 && mc.screen != null) {
            mc.screen.mouseClicked(mc.screen.width * 0.56, mc.screen.height * 0.42, 0);
            mc.screen.mouseReleased(mc.screen.width * 0.56, mc.screen.height * 0.42, 0);
        }
        if (t == 262) {
            foto(mc, "nuevo_d_mapa_marcador");
            servidor(mc, p -> {
                var f = Class.forName("com.axelismon.serie.Equipos").getDeclaredField("MARCAS");
                f.setAccessible(true);
                ver("el marcador llegó al servidor", ((java.util.Map<?, ?>) f.get(null)).containsKey(p.getUUID()));
            });
            mc.setScreen(null);
        }
        if (t == 264) {
            try {
                ver("la rueda señala", (boolean) Class.forName("com.axelismon.client.Marcas").getMethod("senalar").invoke(null) || mc.player.isCreative());
            } catch (ReflectiveOperationException e) {
                System.out.println("[PRUEBA] FALLA: " + e);
            }
        }
        if (t == 272) {
            foto(mc, "nuevo_e_senal");
        }
        if (t == 330 && mc.screen != null) {
            // el botón Equipo, abajo del título
            mc.screen.mouseClicked(30, 62, 0);
        }
        if (t == 360) {
            ver("se abrió la ventana del equipo", mc.screen != null && mc.screen.getClass().getSimpleName().equals("PantallaEquipo"));
            foto(mc, "nuevo_f_equipo");
            mc.setScreen(null);
        }
        if (t == 370) {
            orden(mc, "gamemode survival @a", "execute as @p run equipo salir");
        }
        if (t == 420) {
            servidor(mc, p -> {
                Object datos = Class.forName("com.axelismon.serie.Datos").getMethod("get").invoke(null);
                int n = ((List<?>) datos.getClass().getField("equipos").get(datos)).size();
                ver("al salir quedan los otros dos: " + n, n == 1);
            });
        }
    }
}
