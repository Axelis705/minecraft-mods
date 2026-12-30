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

        var ini = PokemonProperties.Companion.parse("charmander level=10").createEntity(w).getPokemon();
        Class.forName("com.axelismon.compat.CobblemonNiveles").getMethod("inicial", com.cobblemon.mod.common.pokemon.Pokemon.class).invoke(null, ini);
        igual.accept("el inicial empieza en 5", new Object[]{5, ini.getLevel()});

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
        igual.accept("vender 2 diamantes y 10 hierros", new Object[]{1500L, vender.invoke(null, p)});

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

        // parcelas y protección
        w.setBlockAndUpdate(new BlockPos(20, 100, 20), Blocks.STONE.defaultBlockState());
        w.setBlockAndUpdate(new BlockPos(40, 100, 40), Blocks.STONE.defaultBlockState());
        igual.accept("proteger la isla", new Object[]{1, cmd(con, "isla proteger true")});
        igual.accept("crear parcela", new Object[]{1, cmd(con, "parcela crear casa1 18 90 18 24 120 24 500")});
        igual.accept("no se enciman", new Object[]{0, cmd(con, "parcela crear casa2 20 90 20 30 120 30 500")});
        p.gameMode.destroyBlock(new BlockPos(40, 100, 40));
        igual.accept("fuera de parcela no se rompe", new Object[]{true, w.getBlockState(new BlockPos(40, 100, 40)).is(Blocks.STONE)});
        igual.accept("fuera de parcela no se pone", new Object[]{true, poner(p, w, new BlockPos(40, 100, 40)).isAir()});
        cmd(con, "monedas fijar PruebaUno 600");
        p.setPos(21, 101, 21);
        CommandSourceStack cp = p.createCommandSourceStack();
        igual.accept("en parcela sin comprar no se pone", new Object[]{true, poner(p, w, new BlockPos(20, 100, 20)).isAir()});
        igual.accept("comprar", new Object[]{1, cmd(cp, "parcela comprar")});
        igual.accept("cobró 500", new Object[]{100, cmd(con, "monedas ver PruebaUno")});
        igual.accept("en mi parcela sí se pone", new Object[]{true, poner(p, w, new BlockPos(20, 100, 20)).is(Blocks.OAK_PLANKS)});
        p.gameMode.destroyBlock(new BlockPos(20, 100, 20));
        igual.accept("en mi parcela sí se rompe", new Object[]{true, w.getBlockState(new BlockPos(20, 100, 20)).isAir()});
        igual.accept("dejarla regresa la mitad", new Object[]{1, cmd(cp, "parcela dejar")});
        igual.accept("quedó con 350", new Object[]{350, cmd(con, "monedas ver PruebaUno")});

        // medallas
        Method med = Class.forName("com.axelismon.serie.Medallas").getDeclaredMethod("cambiar", ServerPlayer.class, int.class, boolean.class);
        med.setAccessible(true);
        med.invoke(null, p, 1, true);
        igual.accept("etiqueta para CobbleLvlCap", new Object[]{true, p.getTags().contains("cap_15") && p.getTags().contains("medalla_1")});

        // lugares por descubrir
        igual.accept("crear lugar secreto", new Object[]{1, cmd(con, "lugar crear Cueva_Oculta 60 90 60 70 110 70 400 true")});
        Method revisar = Class.forName("com.axelismon.serie.Zonas").getMethod("revisar", ServerPlayer.class);
        p.setPos(50, 100, 50);
        igual.accept("afuera no descubre", new Object[]{false, revisar.invoke(null, p)});
        int saldo = cmd(con, "monedas ver PruebaUno");
        p.setPos(65, 100, 65);
        igual.accept("adentro sí", new Object[]{true, revisar.invoke(null, p)});
        igual.accept("premio del lugar", new Object[]{saldo + 400, cmd(con, "monedas ver PruebaUno")});
        p.setPos(50, 100, 50);
        revisar.invoke(null, p);
        p.setPos(65, 100, 65);
        igual.accept("solo una vez", new Object[]{false, revisar.invoke(null, p)});
        igual.accept("/lugares", new Object[]{1, cmd(cp, "lugares")});

        s.getCommands().performPrefixedCommand(con, "function axelismon:meridian");
        igual.accept("la función de la isla puso 14 lugares más", new Object[]{15, cmd(con, "lugar lista")});

        // misiones del día
        Class<?> mis = Class.forName("com.axelismon.serie.Misiones");
        @SuppressWarnings("unchecked")
        java.util.Map<String, Integer> hoy = (java.util.Map<String, Integer>) mis.getMethod("deHoy", ServerPlayer.class).invoke(null, p);
        System.out.println("[PRUEBA] misiones sorteadas: " + hoy);
        igual.accept("tocan 3 misiones", new Object[]{3, hoy.size()});
        hoy.clear();
        hoy.put("fuego", 0);
        hoy.put("capturar5", 0);
        Method avance = mis.getMethod("avance", ServerPlayer.class, String.class, String.class, int.class);
        String pal = (String) Class.forName("com.axelismon.compat.CobblemonMisiones").getMethod("palabras", com.cobblemon.mod.common.pokemon.Pokemon.class)
                .invoke(null, PokemonProperties.Companion.parse("charizard level=40").createEntity(w).getPokemon());
        igual.accept("palabras de charizard", new Object[]{"charizard fire flying", pal});
        saldo = cmd(con, "monedas ver PruebaUno");
        avance.invoke(null, p, "capturar", "pidgey normal flying", 1);
        avance.invoke(null, p, "vencer", pal, 1);
        avance.invoke(null, p, "capturar", pal, 1);
        igual.accept("van 1 de fuego y 2 en total", new Object[]{"{fuego=1, capturar5=2}", hoy.toString()});
        avance.invoke(null, p, "capturar", pal, 1);
        igual.accept("fuego cumplida", new Object[]{"{fuego=-1, capturar5=3}", hoy.toString()});
        igual.accept("pagó 900 una vez", new Object[]{saldo + 900, cmd(con, "monedas ver PruebaUno")});
        avance.invoke(null, p, "capturar", pal, 1);
        igual.accept("no vuelve a pagar", new Object[]{saldo + 900, cmd(con, "monedas ver PruebaUno")});
        igual.accept("/misiones", new Object[]{1, cmd(cp, "misiones")});
    }

    /** Intenta poner tablas encima de ese bloque; devuelve lo que quedó arriba. */
    private static net.minecraft.world.level.block.state.BlockState poner(ServerPlayer p, ServerLevel w, BlockPos abajo) {
        ItemStack t = new ItemStack(Items.OAK_PLANKS, 4);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, t);
        p.gameMode.useItemOn(p, w, t, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(abajo), net.minecraft.core.Direction.UP, abajo, false));
        return w.getBlockState(abajo.above());
    }
}
