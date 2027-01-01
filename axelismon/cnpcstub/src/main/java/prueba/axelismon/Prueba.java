package prueba.axelismon;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.cnpccobblemon.pokemon.economy.Economy;
import net.cnpccobblemon.pokemon.economy.EconomyProvider;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Prueba automática (solo en GitHub Actions): hace de CNPC Cobblemon Trainers, revisa que Axelismon gane la prioridad, cobra y paga
 * con jugadores de mentira, usa los comandos desde la consola y como jugador, y en la fase 2 revisa que los saldos sigan ahí.
 */
public final class Prueba implements ModInitializer {
    private int esperando;
    private int tienda;
    private int bloques;
    private final List<String> fallos = new ArrayList<>();
    private int bien;

    @Override
    public void onInitialize() {
        // la moneda por objetos de CNPC, con prioridad 0 como en el mod real
        Economy.register(new EconomyProvider() {
            public String id() { return "item"; }
            public String currencyName() { return "Relic Coin"; }
            public long getBalance(ServerPlayer p) { return 0; }
            public boolean withdraw(ServerPlayer p, long a) { return false; }
            public boolean deposit(ServerPlayer p, long a) { return false; }
        }, 0);
        String fase = System.getProperty("prueba.fase", "0");
        if (fase.equals("0")) {
            return;
        }
        if (fase.equals("mano") || fase.equals("lider") || fase.equals("cajas") || fase.equals("mercado") || fase.equals("mapa") || fase.equals("viaje") || fase.equals("pokes") || fase.equals("estilos") || fase.equals("paisajes") || fase.equals("menu")) {
            return;
        }
        if (fase.equals("cliente") || fase.equals("clientecd")) {
            // prueba de la pantalla: a los 4 segundos de entrar, una tienda de CNPC le "paga" 250 al jugador
            ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> {
                esperando = 80;
                tienda = 160;
                bloques = 20;
            });
            ServerTickEvents.END_SERVER_TICK.register(server -> {
                if (fase.equals("clientecd") && tienda > 0 && --tienda == 0) {
                    PruebaCd.compraEnTienda(server);
                }
                if (fase.equals("cliente") && bloques > 0 && --bloques == 0) {
                    // cofre grande, horno encendido y mesa al lado del jugador, y cosas en su inventario, para las fotos de las ventanas
                    for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                        String n = p.getGameProfile().getName();
                        var src = server.createCommandSourceStack();
                        String[] cmds = {
                                "execute at " + n + " run setblock ~2 ~ ~ chest[facing=west,type=right]{Items:[{Slot:0b,id:\"minecraft:diamond\",count:12},{Slot:4b,id:\"minecraft:golden_apple\",count:3},{Slot:10b,id:\"minecraft:oak_log\",count:64}]}",
                                "execute at " + n + " run setblock ~2 ~ ~1 chest[facing=west,type=left]{Items:[{Slot:20b,id:\"minecraft:emerald\",count:7}]}",
                                "execute at " + n + " run setblock ~-2 ~ ~ furnace[facing=east]{Items:[{Slot:0b,id:\"minecraft:raw_iron\",count:16},{Slot:1b,id:\"minecraft:coal\",count:8}]}",
                                "execute at " + n + " run setblock ~ ~ ~2 crafting_table",
                                "give " + n + " minecraft:diamond_sword", "give " + n + " minecraft:bread 32", "give " + n + " minecraft:torch 48",
                                "give " + n + " minecraft:iron_pickaxe", "item replace entity " + n + " armor.chest with minecraft:iron_chestplate",
                                "time set day", "gamerule doDaylightCycle false"};
                        for (String c : cmds) {
                            server.getCommands().performPrefixedCommand(src, c);
                        }
                        System.out.println("[PRUEBA] bloques puestos junto a " + n + " en " + p.blockPosition());
                    }
                }
                if (esperando > 0 && --esperando == 0) {
                    for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                        boolean ok = Economy.get().orElseThrow().deposit(p, 250);
                        System.out.println("[PRUEBA] depósito de 250 a " + p.getGameProfile().getName() + ": " + ok);
                    }
                }
            });
            return;
        }
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            try {
                switch (fase) {
                    case "1" -> fase1(server);
                    case "2" -> fase2(server);
                    case "cd1" -> PruebaCd.fase1(server, (q, v) -> igual(q, v[0], v[1]));
                    case "cd2" -> PruebaCd.fase2(server, (q, v) -> igual(q, v[0], v[1]));
                    case "serie" -> PruebaSerie.fase(server, (q, v) -> igual(q, v[0], v[1]));
                    default -> fallos.add("fase desconocida " + fase);
                }
            } catch (Throwable t) {
                fallos.add("excepción: " + t);
                t.printStackTrace();
            }
            String r = fallos.isEmpty() ? "PRUEBA OK fase " + fase + " (" + bien + " revisiones)" : "PRUEBA FALLO fase " + fase + ": " + String.join(" | ", fallos);
            System.out.println("[PRUEBA] " + r);
            try {
                Files.writeString(FabricLoader.getInstance().getGameDir().resolve("prueba_resultado_" + fase + ".txt"), r, StandardCharsets.UTF_8);
            } catch (Exception ignored) {
            }
            server.halt(false);
        });
    }

    private void igual(String que, Object esperado, Object real) {
        if (String.valueOf(esperado).equals(String.valueOf(real))) {
            bien++;
            System.out.println("[PRUEBA] bien: " + que + " = " + real);
        } else {
            fallos.add(que + ": esperaba " + esperado + " y salió " + real);
            System.out.println("[PRUEBA] MAL: " + que + ": esperaba " + esperado + " y salió " + real);
        }
    }

    private static ServerPlayer jugador(MinecraftServer s, String nombre) {
        GameProfile g = UUIDUtil.createOfflineProfile(nombre);
        if (s.getProfileCache() != null) {
            s.getProfileCache().add(g);
        }
        return FakePlayer.get(s.overworld(), g);
    }

    private static int cmd(CommandSourceStack src, String c) {
        try {
            int r = src.getServer().getCommands().getDispatcher().execute(c, src);
            System.out.println("[PRUEBA] /" + c + " → " + r);
            return r;
        } catch (CommandSyntaxException e) {
            System.out.println("[PRUEBA] /" + c + " → error: " + e.getMessage());
            return -1;
        }
    }

    private void fase1(MinecraftServer s) throws Exception {
        EconomyProvider e = Economy.get().orElseThrow();
        igual("proveedor que usa CNPC", "axelismon", e.id());
        igual("nombre de la moneda", "Axelis Coin", e.currencyName());
        igual("formato con símbolo", "1,234 Ⓐ", e.format(1234));

        ServerPlayer a = jugador(s, "PruebaUno");
        ServerPlayer b = jugador(s, "PruebaDos");
        igual("saldo inicial", 100, e.getBalance(a));
        igual("depositar 50", true, e.deposit(a, 50));
        igual("saldo tras depositar", 150, e.getBalance(a));
        igual("retirar más de lo que tiene", false, e.withdraw(a, 200));
        igual("saldo intacto", 150, e.getBalance(a));
        igual("retirar negativo", false, e.withdraw(a, -5));
        igual("depositar negativo", false, e.deposit(a, -5));
        igual("retirar todo", true, e.withdraw(a, 150));
        igual("saldo en cero", 0, e.getBalance(a));

        CommandSourceStack consola = s.createCommandSourceStack();
        igual("consola: dar 500", 500, cmd(consola, "monedas dar PruebaUno 500"));
        igual("consola: cobrar 1000 sin alcanzar", 0, cmd(consola, "monedas cobrar PruebaUno 1000"));
        igual("no se cobró nada", 500, e.getBalance(a));
        igual("consola: cobrar 200", 1, cmd(consola, "monedas cobrar PruebaUno 200"));
        igual("consola: quitar 1000 (deja en 0)", 0, cmd(consola, "monedas quitar PruebaUno 1000"));
        igual("consola: fijar 300", 300, cmd(consola, "monedas fijar PruebaUno 300"));
        igual("consola: ver", 300, cmd(consola, "monedas ver PruebaUno"));
        igual("atajo /saldo de admin", 300, cmd(consola, "saldo PruebaUno"));

        CommandSourceStack ca = a.createCommandSourceStack();
        igual("jugador: /saldo", 300, cmd(ca, "saldo"));
        igual("jugador: pagar 100", 200, cmd(ca, "pagar PruebaDos 100"));
        igual("B recibió", 200, e.getBalance(b));
        igual("jugador: pagarse a sí mismo", 0, cmd(ca, "pagar PruebaUno 5"));
        igual("jugador: pagar sin alcanzar", 0, cmd(ca, "pagar PruebaDos 999999"));
        igual("jugador: no puede usar dar", -1, cmd(ca, "monedas dar PruebaUno 5"));
        igual("jugador: no puede usar ver", -1, cmd(ca, "saldo PruebaDos"));
        igual("saldo final A", 200, e.getBalance(a));

        ServerPlayer rico = jugador(s, "PruebaRico");
        igual("fijar al máximo", Integer.MAX_VALUE, cmd(consola, "monedas fijar PruebaRico 9223372036854775807"));
        igual("no se pasa del máximo", false, e.deposit(rico, 1));
        igual("máximo intacto", Long.MAX_VALUE, e.getBalance(rico));
        igual("top", 3, cmd(consola, "topmonedas"));
        igual("jugador: top", 3, cmd(ca, "monedas top"));

        // config cambiada sin recompilar
        Path cfg = FabricLoader.getInstance().getConfigDir().resolve("axelismon.json");
        String texto = Files.readString(cfg, StandardCharsets.UTF_8)
                .replace("\"Axelis Coin\"", "\"Prueba Coin\"").replace("\"Ⓐ\"", "\"PC\"").replace("\"saldoInicial\": 100", "\"saldoInicial\": 7");
        Files.writeString(cfg, texto, StandardCharsets.UTF_8);
        igual("recargar", 1, cmd(consola, "monedas recargar"));
        igual("nombre nuevo", "Prueba Coin", e.currencyName());
        igual("símbolo nuevo", "1,234 PC", e.format(1234));
        igual("saldo inicial nuevo", 7, e.getBalance(jugador(s, "PruebaTres")));

        Files.writeString(FabricLoader.getInstance().getGameDir().resolve("prueba_esperado.txt"), "200,200,7", StandardCharsets.UTF_8);
    }

    private void fase2(MinecraftServer s) throws Exception {
        EconomyProvider e = Economy.get().orElseThrow();
        String[] esp = Files.readString(FabricLoader.getInstance().getGameDir().resolve("prueba_esperado.txt")).trim().split(",");
        igual("después de reiniciar: A", esp[0], e.getBalance(jugador(s, "PruebaUno")));
        igual("después de reiniciar: B", esp[1], e.getBalance(jugador(s, "PruebaDos")));
        igual("después de reiniciar: C", esp[2], e.getBalance(jugador(s, "PruebaTres")));
        igual("después de reiniciar: rico", Long.MAX_VALUE, e.getBalance(jugador(s, "PruebaRico")));
        igual("la config se quedó", "Prueba Coin", e.currencyName());
    }
}
