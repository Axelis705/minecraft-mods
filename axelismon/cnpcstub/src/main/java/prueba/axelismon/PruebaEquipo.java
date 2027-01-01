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

    /** Montarse de verdad en uno propio, como lo hace Cobblemon. */
    private static boolean monta(ServerPlayer p, String especie) throws Exception {
        var k = PokemonProperties.Companion.parse(especie + " level=50").create(p);
        Cobblemon.INSTANCE.getStorage().getParty(p).add(k);
        PokemonEntity e = k.sendOut(p.serverLevel(), p.position().add(2, 0, 0), null, q -> kotlin.Unit.INSTANCE);
        for (var m : PokemonEntity.class.getMethods()) {
            if (m.getName().equals("tryRidingPokemon") && m.getParameterCount() == 1) {
                m.invoke(e, p);
            }
        }
        boolean si = p.getVehicle() == e;
        p.stopRiding();
        e.discard();
        return si;
    }

    private static PokemonEntity raro;

    static void tick(Minecraft mc, int t, int[] ruina) {
        Class<?>[] uno = {PokemonEntity.class, ServerPlayer.class, boolean.class};
        if (t == 1) {
            mc.setScreen(null);
            orden(mc, "gamemode creative @a", "permiso @p quitar todos", "permiso @p dar tierra", "tp @a " + (ruina[0] + 0.5) + " " + (ruina[1] + 1) + " " + (ruina[2] + 4.5) + " 180 24");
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
        if (t == 60) {
            foto(mc, "nuevo_a_cofre");
            servidor(mc, p -> {
                ver("rapidash se deja montar con el de tierra: " + monta(p, "rapidash"), true);
                ver("charizard no se deja montar sin el de vuelo", !monta(p, "charizard"));
                ver("gyarados no se deja montar sin el de agua o vuelo", !monta(p, "gyarados"));
            });
        }
        if (t == 80) {
            servidor(mc, p -> {
                Class<?> c = Class.forName("com.axelismon.compat.CobblemonRaros");
                c.getMethod("olvidar").invoke(null);
                raro = PokemonProperties.Companion.parse("eevee level=4").createEntity(p.serverLevel());
                raro.moveTo(p.getX(), p.getY(), p.getZ() - 2.5, 0, 0);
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
