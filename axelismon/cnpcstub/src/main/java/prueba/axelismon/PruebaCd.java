package prueba.axelismon;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.harmex.cobbledollars.common.utils.extensions.PlayerExtensionKt;
import net.cnpccobblemon.pokemon.economy.Economy;
import net.cnpccobblemon.pokemon.economy.EconomyProvider;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Pruebas con CobbleDollars (imitación): una sola moneda. Solo se carga en las fases cd1, cd2 y clientecd. */
final class PruebaCd {
    private PruebaCd() {
    }

    private static UUID id(MinecraftServer s, String nombre) {
        GameProfile g = UUIDUtil.createOfflineProfile(nombre);
        if (s.getProfileCache() != null) {
            s.getProfileCache().add(g);
        }
        return g.getId();
    }

    private static ServerPlayer jugador(MinecraftServer s, String nombre) {
        id(s, nombre);
        return FakePlayer.get(s.overworld(), UUIDUtil.createOfflineProfile(nombre));
    }

    /** Lo que CobbleDollars tiene para alguien desconectado: saldo guardado + ganado sin conexión. */
    private static String enCd(MinecraftServer s, String nombre) {
        UUID u = id(s, nombre);
        try {
            Path f = PlayerExtensionKt.getAccountFile(u, s).toPath();
            com.google.gson.JsonObject j = com.google.gson.JsonParser.parseString(Files.readString(f)).getAsJsonObject();
            BigInteger a = j.has("cobbledollars") ? j.get("cobbledollars").getAsBigInteger() : BigInteger.ZERO;
            return a.add(PlayerExtensionKt.getOfflineCobbleDollars(u, s)).toString();
        } catch (Exception e) {
            return "sin cuenta (" + e + ")";
        }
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

    static void fase1(MinecraftServer s, BiConsumer<String, Object[]> igual) throws Exception {
        EconomyProvider e = Economy.get().orElseThrow();
        CommandSourceStack consola = s.createCommandSourceStack();
        igual.accept("proveedor de CNPC", new Object[]{"axelismon", e.id()});
        for (String n : List.of("PruebaUno", "PruebaDos", "Veterano", "Nuevo")) {
            id(s, n);
        }
        igual.accept("saldo que se pasó a CobbleDollars (A)", new Object[]{"200", enCd(s, "PruebaUno")});
        igual.accept("Axelismon lee A desde CobbleDollars", new Object[]{200, cmd(consola, "monedas ver PruebaUno")});
        igual.accept("cuenta que ya existía en CobbleDollars", new Object[]{5000, cmd(consola, "monedas ver Veterano")});
        igual.accept("sin saldo inicial para el veterano", new Object[]{"5000", enCd(s, "Veterano")});
        ServerPlayer nuevo = jugador(s, "Nuevo");
        igual.accept("jugador nuevo: saldo inicial", new Object[]{100L, e.getBalance(nuevo)});
        igual.accept("el saldo inicial quedó en CobbleDollars", new Object[]{"100", enCd(s, "Nuevo")});
        ServerPlayer a = jugador(s, "PruebaUno");
        igual.accept("NPC paga 50", new Object[]{true, e.deposit(a, 50)});
        igual.accept("CobbleDollars lo ve", new Object[]{"250", enCd(s, "PruebaUno")});
        // como si A comprara algo de 30 en una tienda de CobbleDollars
        PlayerExtensionKt.addOfflineCobbleDollars(id(s, "PruebaUno"), s, BigInteger.valueOf(-30));
        igual.accept("Axelismon ve la compra en CobbleDollars", new Object[]{220L, e.getBalance(a)});
        igual.accept("jugador paga 20", new Object[]{200, cmd(a.createCommandSourceStack(), "pagar PruebaDos 20")});
        igual.accept("B en CobbleDollars", new Object[]{"220", enCd(s, "PruebaDos")});
        igual.accept("cobrar sin alcanzar", new Object[]{0, cmd(consola, "monedas cobrar Nuevo 1000")});
        igual.accept("no quedó negativo", new Object[]{"100", enCd(s, "Nuevo")});
        igual.accept("retiro del NPC", new Object[]{true, e.withdraw(nuevo, 40)});
        igual.accept("CobbleDollars tras el retiro", new Object[]{"60", enCd(s, "Nuevo")});
        igual.accept("top", new Object[]{true, cmd(consola, "topmonedas") >= 5});
        Files.writeString(FabricLoader.getInstance().getGameDir().resolve("prueba_esperado_cd.txt"), "200,220,5000,60", StandardCharsets.UTF_8);
    }

    static void fase2(MinecraftServer s, BiConsumer<String, Object[]> igual) throws Exception {
        String[] esp = Files.readString(FabricLoader.getInstance().getGameDir().resolve("prueba_esperado_cd.txt")).trim().split(",");
        List<String> nombres = List.of("PruebaUno", "PruebaDos", "Veterano", "Nuevo");
        CommandSourceStack consola = s.createCommandSourceStack();
        for (String n : nombres) {
            id(s, n);
        }
        for (int i = 0; i < nombres.size(); i++) {
            igual.accept("tras reiniciar en CobbleDollars: " + nombres.get(i), new Object[]{esp[i], enCd(s, nombres.get(i))});
            igual.accept("tras reiniciar en Axelismon: " + nombres.get(i), new Object[]{esp[i], String.valueOf(cmd(consola, "monedas ver " + nombres.get(i)))});
        }
    }

    /** Como si el jugador comprara algo de 75 en una tienda de CobbleDollars (sin pasar por Axelismon). */
    static void compraEnTienda(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            BigInteger antes = PlayerExtensionKt.getCobbleDollars(p);
            PlayerExtensionKt.setCobbleDollars(p, antes.subtract(BigInteger.valueOf(75)));
            System.out.println("[PRUEBA] compra de 75 en CobbleDollars: " + antes + " → " + PlayerExtensionKt.getCobbleDollars(p));
        }
    }
}
