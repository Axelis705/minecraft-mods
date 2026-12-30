package com.axelismon.serie;

import com.axelismon.Banco;
import com.axelismon.Config;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;

/**
 * Minas que se regeneran: dentro de la zona solo se pueden picar minerales; cada uno deja piedra y a los minutos vuelve un mineral al
 * azar. Lo demás está protegido (menos en creativo).
 */
public final class Mina {
    private Mina() {
    }

    static void registrar() {
        PlayerBlockBreakEvents.BEFORE.register((w, p, pos, st, be) -> {
            if (p.isCreative() || en(w, pos) == null || esMineral(st)) {
                return true;
            }
            p.displayClientMessage(Component.literal("Aquí solo puedes picar minerales.").withStyle(ChatFormatting.RED), true);
            return false;
        });
        PlayerBlockBreakEvents.AFTER.register((w, p, pos, st, be) -> {
            Datos.Zona z = en(w, pos);
            if (z == null || p.isCreative() || !esMineral(st)) {
                return;
            }
            boolean profundo = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath().startsWith("deepslate");
            w.setBlockAndUpdate(pos, (profundo ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState());
            z.pendientes.put(pos.getX() + " " + pos.getY() + " " + pos.getZ(),
                    System.currentTimeMillis() + Math.max(1, Config.actual.minaSegundos) * 1000L);
            Datos.cambio();
        });
        UseBlockCallback.EVENT.register((p, w, mano, hit) -> {
            if (w.isClientSide || p.isCreative() || !(p.getItemInHand(mano).getItem() instanceof BlockItem)) {
                return InteractionResult.PASS;
            }
            return en(w, hit.getBlockPos().relative(hit.getDirection())) != null ? InteractionResult.FAIL : InteractionResult.PASS;
        });
    }

    private static boolean esMineral(BlockState st) {
        String n = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
        return n.endsWith("_ore");
    }

    private static Datos.Zona en(Level w, BlockPos p) {
        if (w.isClientSide || Datos.get().minas.isEmpty()) {
            return null;
        }
        String m = w.dimension().location().toString();
        for (Datos.Zona z : Datos.get().minas.values()) {
            if (z.mundo.equals(m) && p.getX() >= z.min[0] && p.getX() <= z.max[0] && p.getY() >= z.min[1] && p.getY() <= z.max[1]
                    && p.getZ() >= z.min[2] && p.getZ() <= z.max[2]) {
                return z;
            }
        }
        return null;
    }

    private static BlockState azar(ServerLevel w, boolean profundo) {
        Map<String, Integer> t = Config.actual.minaMinerales;
        int total = t.values().stream().mapToInt(v -> Math.max(0, v)).sum();
        int r = total > 0 ? w.random.nextInt(total) : 0;
        String elegido = "iron_ore";
        for (Map.Entry<String, Integer> e : t.entrySet()) {
            r -= Math.max(0, e.getValue());
            if (r < 0) {
                elegido = e.getKey();
                break;
            }
        }
        ResourceLocation id = ResourceLocation.tryParse(elegido);
        if (id != null && profundo) {
            ResourceLocation d = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "deepslate_" + id.getPath());
            if (BuiltInRegistries.BLOCK.containsKey(d)) {
                id = d;
            }
        }
        Block b = id == null ? Blocks.AIR : BuiltInRegistries.BLOCK.get(id);
        return (b == Blocks.AIR ? Blocks.IRON_ORE : b).defaultBlockState();
    }

    static void segundo(MinecraftServer s) {
        long ahora = System.currentTimeMillis();
        for (Datos.Zona z : Datos.get().minas.values()) {
            if (z.pendientes.isEmpty()) {
                continue;
            }
            ServerLevel w = mundo(s, z);
            if (w == null) {
                continue;
            }
            for (String k : z.listos(ahora)) {
                String[] c = k.split(" ");
                BlockPos p = new BlockPos(Integer.parseInt(c[0]), Integer.parseInt(c[1]), Integer.parseInt(c[2]));
                // si nadie está cerca se espera: así no se cargan pedazos del mapa sin necesidad
                if (!w.isLoaded(p)) {
                    continue;
                }
                w.setBlockAndUpdate(p, azar(w, w.getBlockState(p).is(Blocks.DEEPSLATE)));
                w.levelEvent(2001, p, Block.getId(w.getBlockState(p)));
                z.pendientes.remove(k);
                Datos.cambio();
            }
        }
    }

    private static ServerLevel mundo(MinecraftServer s, Datos.Zona z) {
        for (ServerLevel w : s.getAllLevels()) {
            if (w.dimension().location().toString().equals(z.mundo)) {
                return w;
            }
        }
        return null;
    }

    /** Vende los minerales del inventario a los precios de la config. Devuelve lo que ganó. */
    public static long vender(ServerPlayer p) {
        long total = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack it = p.getInventory().getItem(i);
            Integer precio = it.isEmpty() ? null : Config.actual.minaPrecios.get(BuiltInRegistries.ITEM.getKey(it.getItem()).getPath());
            if (precio != null && precio > 0 && it.getComponentsPatch().isEmpty()) {
                total += (long) precio * it.getCount();
                p.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }
        if (total > 0) {
            Banco.depositar(p.getUUID(), total);
        }
        return total;
    }

    static void comandos(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("mina").requires(x -> x.hasPermission(2))
                .then(Commands.literal("crear").then(Commands.argument("nombre", StringArgumentType.word())
                        .then(Commands.argument("desde", BlockPosArgument.blockPos()).then(Commands.argument("hasta", BlockPosArgument.blockPos())
                                .executes(c -> {
                                    BlockPos a = BlockPosArgument.getBlockPos(c, "desde");
                                    BlockPos b = BlockPosArgument.getBlockPos(c, "hasta");
                                    Datos.Zona z = new Datos.Zona();
                                    z.mundo = c.getSource().getLevel().dimension().location().toString();
                                    z.min = new int[]{Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ())};
                                    z.max = new int[]{Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ())};
                                    String n = StringArgumentType.getString(c, "nombre");
                                    Datos.get().minas.put(n, z);
                                    return di(c.getSource(), "Mina \"" + n + "\" lista. Para ponerle minerales: /mina llenar " + n + " 15", 1);
                                })))))
                .then(Commands.literal("llenar").then(Commands.argument("nombre", StringArgumentType.word())
                        .then(Commands.argument("porcentaje", IntegerArgumentType.integer(1, 100)).executes(c -> {
                            Datos.Zona z = Datos.get().minas.get(StringArgumentType.getString(c, "nombre"));
                            if (z == null) {
                                return di(c.getSource(), "No existe esa mina.", 0);
                            }
                            long tam = (long) (z.max[0] - z.min[0] + 1) * (z.max[1] - z.min[1] + 1) * (z.max[2] - z.min[2] + 1);
                            if (tam > 2_000_000) {
                                return di(c.getSource(), "Esa mina es demasiado grande para llenarla de una vez (" + tam + " bloques).", 0);
                            }
                            int n = llenar(mundo(c.getSource().getServer(), z), z, IntegerArgumentType.getInteger(c, "porcentaje"));
                            return di(c.getSource(), "Puse " + n + " minerales en las paredes.", n);
                        }))))
                .then(Commands.literal("borrar").then(Commands.argument("nombre", StringArgumentType.word()).executes(c ->
                        Datos.get().minas.remove(StringArgumentType.getString(c, "nombre")) != null
                                ? di(c.getSource(), "Mina borrada (los bloques se quedan).", 1) : di(c.getSource(), "No existe esa mina.", 0))))
                .then(Commands.literal("lista").executes(c -> di(c.getSource(), "Minas: " + Datos.get().minas.keySet(), Datos.get().minas.size())))
                .then(Commands.literal("vender").then(Commands.argument("jugador", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "jugador");
                    long g = vender(p);
                    p.sendSystemMessage(Component.literal(g > 0 ? "Vendiste tus minerales por " + Config.formatear(g) + "." : "No traes minerales para vender.")
                            .withStyle(g > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
                    return (int) Math.min(Integer.MAX_VALUE, g);
                }))));
    }

    /** Cambia por mineral parte de la piedra que se ve (la que toca aire). */
    private static int llenar(ServerLevel w, Datos.Zona z, int pct) {
        if (w == null) {
            return 0;
        }
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(z.min[0], z.min[1], z.min[2], z.max[0], z.max[1], z.max[2])) {
            BlockState st = w.getBlockState(p);
            if (!st.is(BlockTags.BASE_STONE_OVERWORLD) || w.random.nextInt(100) >= pct) {
                continue;
            }
            for (Direction d : Direction.values()) {
                if (w.getBlockState(p.relative(d)).isAir()) {
                    w.setBlock(p.immutable(), azar(w, st.is(Blocks.DEEPSLATE)), 2);
                    n++;
                    break;
                }
            }
        }
        return n;
    }

    private static int di(CommandSourceStack s, String t, int r) {
        Datos.cambio();
        Datos.guardar(true);
        s.sendSuccess(() -> Component.literal(t).withStyle(r > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED), false);
        return r;
    }
}
