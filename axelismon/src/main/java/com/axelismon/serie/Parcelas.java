package com.axelismon.serie;

import com.axelismon.Banco;
import com.axelismon.Config;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Parcelas que se compran, casas que se rentan y la protección de la isla. Con la protección prendida (/isla proteger true) solo se
 * construye en parcelas propias (o de quien te agregó) y solo se pica en las minas. En creativo no hay límites.
 */
public final class Parcelas {
    private Parcelas() {
    }

    private static final long DIA = 86_400_000L;
    private static final Map<UUID, String> DONDE = new HashMap<>();

    // ------------------------------------------------------------------ quién puede

    static Map.Entry<String, Datos.Parcela> en(Level w, BlockPos p) {
        if (w.isClientSide) {
            return null;
        }
        for (Map.Entry<String, Datos.Parcela> e : Datos.get().parcelas.entrySet()) {
            if (e.getValue().contiene(w, p)) {
                return e;
            }
        }
        return null;
    }

    /** ¿Puede este jugador cambiar ese bloque? Lo usan romper, poner bloques, cubetas y herramientas. */
    public static boolean puede(Player jugador, Level w, BlockPos p) {
        if (w.isClientSide || jugador == null || jugador.isCreative()) {
            return true;
        }
        Map.Entry<String, Datos.Parcela> e = en(w, p);
        if (e != null) {
            return e.getValue().esDe(jugador.getUUID());
        }
        return Mina.en(w, p) == null && !Datos.get().islaProtegida && !(Proteccion.activa(w) && Proteccion.ciudad(p));
    }

    /** Romper pide más que poner: fuera de las ciudades tampoco se rompen los puentes, las torres ni las casas que trae la isla. */
    public static boolean puedeRomper(Player jugador, Level w, BlockPos p) {
        return puede(jugador, w, p) && (w.isClientSide || jugador == null || jugador.isCreative() || en(w, p) != null || Proteccion.libre(w, p));
    }

    private static void no(Player p) {
        com.axelismon.Aviso.no(p, "protegida", "Zona protegida", "Aquí no se puede construir ni romper");
    }

    private static void noRomper(Player p, Level w, BlockPos pos) {
        if (puede(p, w, pos)) {
            com.axelismon.Aviso.no(p, "protegida", "Es parte de la isla", "Las construcciones no se pueden romper");
        } else {
            no(p);
        }
    }

    static void registrar() {
        PlayerBlockBreakEvents.BEFORE.register((w, p, pos, st, be) -> {
            // en las minas decide Mina
            if (Mina.en(w, pos) != null || puedeRomper(p, w, pos)) {
                return true;
            }
            noRomper(p, w, pos);
            return false;
        });
        UseBlockCallback.EVENT.register((p, w, mano, hit) -> {
            if (w.isClientSide || p.isSpectator()) {
                return InteractionResult.PASS;
            }
            BlockPos pos = hit.getBlockPos();
            boolean letrero = w.getBlockEntity(pos) instanceof SignBlockEntity;
            if (letrero && p instanceof ServerPlayer sp && Curacion.letrero(sp, (SignBlockEntity) w.getBlockEntity(pos))) {
                return InteractionResult.SUCCESS;
            }
            if (puedeRomper(p, w, pos)) {
                return InteractionResult.PASS;
            }
            Item it = p.getItemInHand(mano).getItem();
            BlockState st = w.getBlockState(pos);
            Map.Entry<String, Datos.Parcela> e = en(w, pos);
            boolean ajeno = e != null && e.getValue().dueno != null && w.getBlockEntity(pos) instanceof Container;
            boolean cambia = letrero || it instanceof FlintAndSteelItem || it instanceof FireChargeItem
                    || (it instanceof HoeItem || it instanceof ShovelItem) && st.is(BlockTags.DIRT) || it instanceof AxeItem && st.is(BlockTags.LOGS);
            if (ajeno || cambia) {
                noRomper(p, w, pos);
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
        // los cuadros, marcos y maniquíes de las ciudades
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((p, w, mano, e, hit) -> adorno(p, w, e));
        net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((p, w, mano, e, hit) -> adorno(p, w, e));
        UseItemCallback.EVENT.register((p, w, mano) -> {
            var pila = p.getItemInHand(mano);
            if (!w.isClientSide && pila.getItem() instanceof BucketItem && p.pick(6, 0, true) instanceof BlockHitResult h
                    && !(puede(p, w, h.getBlockPos()) && puede(p, w, h.getBlockPos().relative(h.getDirection())))) {
                no(p);
                p.inventoryMenu.sendAllDataToRemote();
                return InteractionResultHolder.fail(pila);
            }
            return InteractionResultHolder.pass(pila);
        });
    }

    private static InteractionResult adorno(Player p, Level w, net.minecraft.world.entity.Entity e) {
        if (!w.isClientSide && !p.isSpectator() && (e instanceof net.minecraft.world.entity.decoration.HangingEntity || e instanceof net.minecraft.world.entity.decoration.ArmorStand)
                && !puede(p, w, e.blockPosition())) {
            no(p);
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    /** Lo llama el mixin de BlockItem antes de poner un bloque. */
    public static boolean alPoner(Player p, Level w, BlockPos pos) {
        if (puede(p, w, pos)) {
            return true;
        }
        no(p);
        p.inventoryMenu.sendAllDataToRemote();
        return false;
    }

    // ------------------------------------------------------------------ cada segundo

    static void segundo(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            Map.Entry<String, Datos.Parcela> e = en(p.level(), p.blockPosition());
            String n = e == null ? "" : e.getKey();
            if (!n.equals(DONDE.getOrDefault(p.getUUID(), "")) && e != null) {
                com.axelismon.Aviso.mandar(p, "parcela", com.axelismon.Aviso.Icono.LOGO, com.axelismon.Aviso.AZUL, "Parcela", describe(e), "aviso");
            }
            DONDE.put(p.getUUID(), n);
        }
        long ahora = System.currentTimeMillis();
        for (Map.Entry<String, Datos.Parcela> e : Datos.get().parcelas.entrySet()) {
            Datos.Parcela x = e.getValue();
            if (x.dueno == null || x.dias == 0 || x.vence > ahora) {
                continue;
            }
            UUID id = UUID.fromString(x.dueno);
            ServerPlayer p = s.getPlayerList().getPlayer(id);
            if (Banco.retirar(id, x.precio)) {
                x.vence = ahora + x.dias * DIA;
                avisa(p, "Se renovó la renta de " + e.getKey() + " por " + Config.formatear(x.precio) + ".", ChatFormatting.GREEN);
            } else {
                x.soltar();
                avisa(p, "Se acabó la renta de " + e.getKey() + ": no te alcanzó para renovarla.", ChatFormatting.RED);
            }
            Datos.cambio();
        }
    }

    private static void avisa(ServerPlayer p, String t, ChatFormatting c) {
        if (p != null) {
            com.axelismon.Aviso.mandar(p, "renta", c == ChatFormatting.RED ? com.axelismon.Aviso.Icono.CANDADO : com.axelismon.Aviso.Icono.MONEDA, c == ChatFormatting.RED ? com.axelismon.Aviso.ROJO : com.axelismon.Aviso.VERDE, "Renta", t, "aviso");
        }
    }

    private static String describe(Map.Entry<String, Datos.Parcela> e) {
        Datos.Parcela x = e.getValue();
        String costo = Config.formatear(x.precio) + (x.dias > 0 ? " cada " + x.dias + " día(s)" : "");
        return x.dueno == null ? e.getKey() + ": " + (x.dias > 0 ? "se renta por " : "en venta por ") + costo + " → /parcela comprar"
                : e.getKey() + ": de " + x.nombreDueno;
    }

    // ------------------------------------------------------------------ comandos

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("isla").requires(x -> x.hasPermission(2))
                .then(Commands.literal("proteger").then(Commands.argument("si", BoolArgumentType.bool()).executes(c -> {
                    Datos.get().islaProtegida = BoolArgumentType.getBool(c, "si");
                    return di(c.getSource(), Datos.get().islaProtegida ? "La isla está protegida: solo se construye en parcelas y se pica en minas."
                            : "La isla ya no está protegida.", 1);
                })))
                .then(Commands.literal("construcciones").then(Commands.argument("si", BoolArgumentType.bool()).executes(c -> {
                    Datos.get().estructuras = BoolArgumentType.getBool(c, "si");
                    Datos.cambio();
                    return di(c.getSource(), Datos.get().estructuras ? "Las construcciones de la isla no se pueden romper."
                            : "Las construcciones de la isla ya se pueden romper.", 1);
                }))));
        d.register(Commands.literal("parcela").executes(c -> {
                    Map.Entry<String, Datos.Parcela> e = aqui(c);
                    return e == null ? 0 : di(c.getSource(), describe(e), 1);
                })
                .then(Commands.literal("comprar").executes(Parcelas::comprar))
                .then(Commands.literal("dejar").executes(c -> {
                    Map.Entry<String, Datos.Parcela> e = mia(c);
                    if (e == null) {
                        return 0;
                    }
                    Datos.Parcela x = e.getValue();
                    long vuelve = x.dias > 0 ? 0 : x.precio / 2;
                    UUID id = c.getSource().getPlayerOrException().getUUID();
                    x.soltar();
                    if (vuelve > 0) {
                        Banco.depositar(id, vuelve);
                    }
                    return di(c.getSource(), "Dejaste " + e.getKey() + (vuelve > 0 ? " y te regresaron " + Config.formatear(vuelve) : "") + ".", 1);
                }))
                .then(amigo("invitar", true)).then(amigo("sacar", false))
                .then(Commands.literal("lista").executes(c -> {
                    for (Map.Entry<String, Datos.Parcela> e : Datos.get().parcelas.entrySet()) {
                        int[] m = e.getValue().min;
                        c.getSource().sendSuccess(() -> Component.literal(describe(e) + "  (" + m[0] + ", " + m[1] + ", " + m[2] + ")")
                                .withStyle(ChatFormatting.GRAY), false);
                    }
                    return Datos.get().parcelas.size();
                }))
                .then(Commands.literal("crear").requires(x -> x.hasPermission(2)).then(Commands.argument("nombre", StringArgumentType.word())
                        .then(Commands.argument("desde", BlockPosArgument.blockPos()).then(Commands.argument("hasta", BlockPosArgument.blockPos())
                                .then(Commands.argument("precio", LongArgumentType.longArg(0)).executes(c -> crear(c, 0))
                                        .then(Commands.argument("diasDeRenta", IntegerArgumentType.integer(1, 365))
                                                .executes(c -> crear(c, IntegerArgumentType.getInteger(c, "diasDeRenta")))))))))
                .then(Commands.literal("borrar").requires(x -> x.hasPermission(2)).then(Commands.argument("nombre", StringArgumentType.word())
                        .executes(c -> Datos.get().parcelas.remove(StringArgumentType.getString(c, "nombre")) != null
                                ? di(c.getSource(), "Parcela borrada (los bloques se quedan).", 1) : di(c.getSource(), "No existe esa parcela.", 0))))
                .then(Commands.literal("liberar").requires(x -> x.hasPermission(2)).then(Commands.argument("nombre", StringArgumentType.word())
                        .executes(c -> {
                            Datos.Parcela x = Datos.get().parcelas.get(StringArgumentType.getString(c, "nombre"));
                            if (x == null) {
                                return di(c.getSource(), "No existe esa parcela.", 0);
                            }
                            x.soltar();
                            return di(c.getSource(), "La parcela quedó libre.", 1);
                        }))));
    }

    private static int crear(CommandContext<CommandSourceStack> c, int dias) throws CommandSyntaxException {
        Datos.Parcela x = new Datos.Parcela();
        x.poner(c.getSource().getLevel(), BlockPosArgument.getBlockPos(c, "desde"), BlockPosArgument.getBlockPos(c, "hasta"));
        x.precio = LongArgumentType.getLong(c, "precio");
        x.dias = dias;
        String n = StringArgumentType.getString(c, "nombre");
        for (Map.Entry<String, Datos.Parcela> e : Datos.get().parcelas.entrySet()) {
            if (e.getKey().equals(n) || e.getValue().choca(x)) {
                return di(c.getSource(), "No se puede: ya existe o se encima con " + e.getKey() + ".", 0);
            }
        }
        Datos.get().parcelas.put(n, x);
        return di(c.getSource(), "Parcela \"" + n + "\" lista.", 1);
    }

    private static int comprar(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Map.Entry<String, Datos.Parcela> e = aqui(c);
        if (e == null) {
            return 0;
        }
        Datos.Parcela x = e.getValue();
        if (x.dueno != null) {
            return di(c.getSource(), "Ya es de " + x.nombreDueno + ".", 0);
        }
        long tiene = Datos.get().parcelas.values().stream().filter(y -> p.getStringUUID().equals(y.dueno)).count();
        if (tiene >= Config.actual.parcelasPorJugador) {
            return di(c.getSource(), "Ya tienes " + tiene + " parcela(s), que es el máximo.", 0);
        }
        if (x.precio > 0 && !Banco.retirar(p.getUUID(), x.precio)) {
            return di(c.getSource(), "No te alcanza: cuesta " + Config.formatear(x.precio) + ".", 0);
        }
        x.dueno = p.getStringUUID();
        x.nombreDueno = p.getGameProfile().getName();
        x.vence = System.currentTimeMillis() + x.dias * DIA;
        return di(c.getSource(), x.dias > 0 ? "¡Rentaste " + e.getKey() + "! Se renueva sola cada " + x.dias + " día(s)." : "¡" + e.getKey() + " ya es tuya!", 1);
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> amigo(String nombre, boolean agrega) {
        return Commands.literal(nombre).then(Commands.argument("jugador", GameProfileArgument.gameProfile()).executes(c -> {
            Map.Entry<String, Datos.Parcela> e = mia(c);
            if (e == null) {
                return 0;
            }
            for (GameProfile g : GameProfileArgument.getGameProfiles(c, "jugador")) {
                if (agrega) {
                    e.getValue().amigos.put(g.getId().toString(), g.getName());
                } else {
                    e.getValue().amigos.remove(g.getId().toString());
                }
            }
            return di(c.getSource(), "Pueden construir en " + e.getKey() + ": tú y " + e.getValue().amigos.values() + ".", 1);
        }));
    }

    private static Map.Entry<String, Datos.Parcela> aqui(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Map.Entry<String, Datos.Parcela> e = en(p.level(), p.blockPosition());
        if (e == null) {
            di(c.getSource(), "No estás parado en ninguna parcela.", 0);
        }
        return e;
    }

    private static Map.Entry<String, Datos.Parcela> mia(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        Map.Entry<String, Datos.Parcela> e = aqui(c);
        if (e != null && !c.getSource().getPlayerOrException().getStringUUID().equals(e.getValue().dueno)) {
            di(c.getSource(), "Esta parcela no es tuya.", 0);
            return null;
        }
        return e;
    }

    static int di(CommandSourceStack s, String t, int r) {
        Datos.cambio();
        Datos.guardar(true);
        s.sendSuccess(() -> Component.literal(t).withStyle(r > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED), false);
        return r;
    }
}
