package prueba.axelismon;

import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.lang.reflect.Method;
import java.util.function.BiConsumer;

/** La serie con Cobblemon de verdad. Llama a Axelismon por reflexión (este subproyecto no depende de él). */
final class PruebaSerie {
    private PruebaSerie() {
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

    static void fase(MinecraftServer s, BiConsumer<String, Object[]> igual) throws Exception {
        CommandSourceStack con = s.createCommandSourceStack();
        ServerLevel w = s.overworld();
        igual.accept("antes de empezar", new Object[]{0, cmd(con, "serie")});
        igual.accept("iniciar", new Object[]{1, cmd(con, "serie iniciar")});
        Class<?> serie = Class.forName("com.axelismon.serie.Serie");
        Method max = serie.getMethod("maximoSalvaje");
        Method ajustar = Class.forName("com.axelismon.compat.CobblemonNiveles").getMethod("ajustar", PokemonEntity.class, int.class);
        int[] esperado = {5, 15, 30};
        for (int d = 1; d <= 3; d++) {
            igual.accept("poner el día " + d, new Object[]{d, cmd(con, "serie dia " + d)});
            int m = (int) max.invoke(null);
            igual.accept("máximo del día " + d, new Object[]{esperado[d - 1], m});
            int lo = 999;
            int hi = 0;
            for (int i = 0; i < 400; i++) {
                PokemonEntity e = PokemonProperties.Companion.parse("pidgey level=42").createEntity(w);
                boolean sale = (boolean) ajustar.invoke(null, e, m);
                if (!sale) {
                    hi = 999;
                }
                lo = Math.min(lo, e.getPokemon().getLevel());
                hi = Math.max(hi, e.getPokemon().getLevel());
            }
            igual.accept("día " + d + ": pidgey del nivel 1 al " + m, new Object[]{"1-" + m, lo + "-" + hi});
        }
        PokemonEntity pg = PokemonProperties.Companion.parse("pidgeot level=60").createEntity(w);
        igual.accept("pidgeot no sale con máximo 30", new Object[]{false, ajustar.invoke(null, pg, 30)});
        PokemonEntity pt = PokemonProperties.Companion.parse("pidgeotto level=60").createEntity(w);
        igual.accept("pidgeotto sí sale con máximo 30", new Object[]{true, ajustar.invoke(null, pt, 30)});
        igual.accept("pidgeotto de nivel 18 o más", new Object[]{true, pt.getPokemon().getLevel() >= 18 && pt.getPokemon().getLevel() <= 30});
        PokemonEntity mt = PokemonProperties.Companion.parse("mewtwo level=70").createEntity(w);
        igual.accept("mewtwo no sale el día 3", new Object[]{false, ajustar.invoke(null, mt, 30)});
        igual.accept("pausar", new Object[]{3, cmd(con, "serie pausar")});
        igual.accept("seguir", new Object[]{3, cmd(con, "serie seguir")});

        // tiempo
        var g = UUIDUtil.createOfflineProfile("PruebaUno");
        s.getProfileCache().add(g);
        ServerPlayer p = FakePlayer.get(w, g);
        igual.accept("empieza con 5 horas", new Object[]{300, cmd(con, "tiempo ver PruebaUno")});
        igual.accept("dar 60 minutos", new Object[]{360, cmd(con, "tiempo dar PruebaUno 60")});
        igual.accept("quitar 90 minutos", new Object[]{270, cmd(con, "tiempo quitar PruebaUno 90")});
        igual.accept("reiniciar", new Object[]{300, cmd(con, "tiempo reiniciar PruebaUno")});

        // mina
        BlockPos o = new BlockPos(0, 100, 0);
        for (BlockPos q : BlockPos.betweenClosed(o, o.offset(6, 4, 6))) {
            w.setBlock(q, Blocks.STONE.defaultBlockState(), 2);
        }
        for (BlockPos q : BlockPos.betweenClosed(o.offset(2, 1, 2), o.offset(4, 3, 4))) {
            w.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
        }
        igual.accept("crear mina", new Object[]{1, cmd(con, "mina crear prueba 0 100 0 6 104 6")});
        int puestos = cmd(con, "mina llenar prueba 100");
        igual.accept("minerales en las paredes de adentro", new Object[]{true, puestos >= 54});
        BlockPos m = new BlockPos(1, 101, 3);
        igual.accept("la pared es mineral", new Object[]{true, w.getBlockState(m).toString().contains("_ore")});
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
        p.gameMode.destroyBlock(m);
        igual.accept("al picar queda piedra", new Object[]{true, w.getBlockState(m).is(Blocks.STONE)});
        p.gameMode.destroyBlock(m);
        igual.accept("la piedra no se puede picar", new Object[]{true, w.getBlockState(m).is(Blocks.STONE)});
        Object datos = Class.forName("com.axelismon.serie.Datos").getMethod("get").invoke(null);
        Object zona = ((java.util.Map<?, ?>) datos.getClass().getField("minas").get(datos)).get("prueba");
        @SuppressWarnings("unchecked")
        java.util.Map<String, Long> pend = (java.util.Map<String, Long>) zona.getClass().getField("pendientes").get(zona);
        igual.accept("espera para volver", new Object[]{1, pend.size()});
        pend.replaceAll((k, v) -> 0L);
        Method seg = Class.forName("com.axelismon.serie.Mina").getDeclaredMethod("segundo", MinecraftServer.class);
        seg.setAccessible(true);
        w.getChunk(m);
        w.setChunkForced(0, 0, true);
        seg.invoke(null, s);
        igual.accept("el mineral volvió", new Object[]{true, w.getBlockState(m).toString().contains("_ore")});
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(Items.DIAMOND, 2));
        p.getInventory().add(new ItemStack(Items.RAW_IRON, 10));
        Method vender = Class.forName("com.axelismon.serie.Mina").getMethod("vender", ServerPlayer.class);
        igual.accept("vender 2 diamantes y 10 hierros", new Object[]{150L, vender.invoke(null, p)});

        // ruleta
        Method girar = Class.forName("com.axelismon.serie.Ruleta").getMethod("girar", ServerPlayer.class);
        igual.accept("primer giro", new Object[]{1, girar.invoke(null, p)});
        Method tick = Class.forName("com.axelismon.serie.Ruleta").getDeclaredMethod("entregar", ServerPlayer.class);
        tick.setAccessible(true);
        long antes = ((Number) Class.forName("com.axelismon.Banco").getMethod("saldo", java.util.UUID.class).invoke(null, p.getUUID())).longValue();
        int cosas = p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
        tick.invoke(null, p);
        long despues = ((Number) Class.forName("com.axelismon.Banco").getMethod("saldo", java.util.UUID.class).invoke(null, p.getUUID())).longValue();
        int cosas2 = p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
        igual.accept("el premio llegó", new Object[]{true, despues > antes || cosas2 > cosas});
        tick.invoke(null, p);
        igual.accept("no se entrega dos veces", new Object[]{cosas2, p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum()});
    }
}
