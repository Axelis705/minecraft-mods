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
        int[] esperado = {5, 15, 30, 40};
        for (int d = 1; d <= 3; d++) {
            igual.accept("poner el día " + d, new Object[]{d, cmd(con, "serie dia " + d)});
            int m = (int) max.invoke(null);
            igual.accept("máximo del día " + d, new Object[]{esperado[d - 1], m});
            Method sortear = Class.forName("com.axelismon.compat.CobblemonNiveles").getMethod("sortear", int.class, int.class, java.util.Random.class);
            int[] veces = new int[m + 1];
            java.util.Random r = new java.util.Random(d);
            for (int i = 0; i < 200000; i++) {
                veces[(int) sortear.invoke(null, 1, m, r)]++;
            }
            boolean baja = veces[0] == 0;
            for (int i = 2; i <= m; i++) {
                baja &= veces[i] > 0 && veces[i] < veces[i - 1] * 1.12;
            }
            System.out.println("[PRUEBA] día " + d + ", de cada 1000: nivel 1 = " + veces[1] / 200 + ", nivel " + m + " = " + veces[m] / 200.0);
            igual.accept("día " + d + ": mientras más nivel, más raro", new Object[]{true, baja && veces[1] > veces[m] * 8});
            int lo = 999;
            int hi = 0;
            for (int i = 0; i < 200; i++) {
                PokemonEntity e = PokemonProperties.Companion.parse("pidgey level=42").createEntity(w);
                if (!(boolean) ajustar.invoke(null, e, m)) {
                    hi = 999;
                }
                lo = Math.min(lo, e.getPokemon().getLevel());
                hi = Math.max(hi, e.getPokemon().getLevel());
            }
            igual.accept("día " + d + ": pidgey del nivel 1 al " + m, new Object[]{true, lo == 1 && hi <= m});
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

        proteccion(s, w, p, con, igual);

        // cúpulas: cada ciudad pide la medalla anterior; cada gimnasio, su día
        igual.accept("la función puso 18 cúpulas", new Object[]{18, cmd(con, "cupula lista")});
        Class<?> cup = Class.forName("com.axelismon.serie.Cupulas");
        Method rev = cup.getMethod("revisar", ServerPlayer.class, int.class);
        Method cerradas = cup.getMethod("cerradas", ServerPlayer.class);
        java.util.function.Supplier<String> ce = () -> {
            try {
                StringBuilder b = new StringBuilder();
                for (Object ca : (java.util.List<?>) cerradas.invoke(null, p)) {
                    b.append(ca.getClass().getMethod("zona").invoke(ca)).append(" (").append(ca.getClass().getMethod("motivo").invoke(ca)).append(") ");
                }
                return b.toString();
            } catch (ReflectiveOperationException e) {
                return e.toString();
            }
        };
        p.removeTag("medalla_1");
        cmd(con, "serie dia 1");
        igual.accept("día 1: gimnasio 1 abierto, el 2 mañana y zona 2 cerrada", new Object[]{true, !ce.get().contains("Gimnasio 1") && ce.get().contains("Gimnasio 2 (Abre el día 2)") && ce.get().contains("Zona 2 (Primero vence a Rafa)")});
        p.setPos(-674, 80, 400);
        igual.accept("lejos no pasa nada", new Object[]{false, rev.invoke(null, p, 1)});
        p.setPos(-674, 80, 700);
        igual.accept("adentro lo saca", new Object[]{true, rev.invoke(null, p, 1)});
        igual.accept("lo regresa a donde estaba", new Object[]{"-674 400", (int) p.getX() + " " + (int) p.getZ()});
        p.addTag("medalla_1");
        igual.accept("con la medalla, el mismo día: zona 2 abierta, su gimnasio no", new Object[]{true, !ce.get().contains("Zona 2") && ce.get().contains("Gimnasio 2 (Abre el día 2)")});
        p.setPos(-674, 80, 700);
        igual.accept("ya pasea por la ciudad 2", new Object[]{false, rev.invoke(null, p, 1)});
        cmd(con, "serie dia 2");
        igual.accept("día 2: gimnasio 2 abierto", new Object[]{false, ce.get().contains("Gimnasio 2")});
        cmd(con, "serie dia 20");
        igual.accept("aunque pasen los días, sin vencer a Kiro no hay zona 3", new Object[]{true, ce.get().contains("Zona 3 (Primero vence a Kiro)") && !ce.get().contains("Gimnasio")});
        Method abren = cup.getMethod("abren", ServerPlayer.class, int.class);
        igual.accept("cada día se anuncia solo su gimnasio, sin decir quién es si no le toca", new Object[]{"[Gimnasio de Rafa] [Gimnasio de Kiro] [Gimnasio 9] []",
                abren.invoke(null, p, 1) + " " + abren.invoke(null, p, 2) + " " + abren.invoke(null, p, 9) + " " + abren.invoke(null, p, 10)});
        igual.accept("la zona 5 no dice el líder", new Object[]{true, ce.get().contains("Zona 5 (Primero vence a ???)")});
        igual.accept("abrir a mano", new Object[]{1, cmd(con, "cupula abrir zona3")});
        igual.accept("queda abierta", new Object[]{false, ce.get().contains("Zona 3")});
        cmd(con, "cupula auto zona3");
        // el choque: ni corriendo ni volando muy rápido se atraviesa, y en diagonal resbala
        Class<?> muro = Class.forName("com.axelismon.Muro");
        Object mu = muro.getConstructors()[0].newInstance(0, 0, 100, 100);
        Method frenar = muro.getMethod("frenar", net.minecraft.world.phys.Vec3.class, net.minecraft.world.phys.Vec3.class);
        Method dist = muro.getMethod("distancia", double.class, double.class);
        boolean nunca = true;
        java.util.Random az = new java.util.Random(4);
        for (int i = 0; i < 20000; i++) {
            net.minecraft.world.phys.Vec3 a = new net.minecraft.world.phys.Vec3(az.nextDouble() * 160 - 30, 0, az.nextDouble() * 160 - 30);
            if ((double) dist.invoke(mu, a.x, a.z) < 2) {
                continue;
            }
            double fuerza = az.nextInt(4) == 0 ? 200 : 6;
            net.minecraft.world.phys.Vec3 q = (net.minecraft.world.phys.Vec3) frenar.invoke(mu, a,
                    new net.minecraft.world.phys.Vec3((az.nextDouble() - 0.5) * fuerza, 0, (az.nextDouble() - 0.5) * fuerza));
            nunca &= (double) dist.invoke(mu, a.x + q.x, a.z + q.z) > 0.2;
        }
        igual.accept("nadie atraviesa la cúpula", new Object[]{true, nunca});
        net.minecraft.world.phys.Vec3 dia = (net.minecraft.world.phys.Vec3) frenar.invoke(mu, new net.minecraft.world.phys.Vec3(50, 0, -2),
                new net.minecraft.world.phys.Vec3(1, 0, 1));
        igual.accept("en diagonal resbala", new Object[]{"1.0 0.0", Math.round(dia.x * 1000) / 1000.0 + " " + Math.abs(Math.round(dia.z * 1000) / 1000.0)});

        // recorrer la orilla: cada punto cae en la orilla y "donde" lo vuelve a encontrar
        Method punto = muro.getMethod("punto", double.class);
        Method donde = muro.getMethod("donde", double.class, double.class);
        double largo = (double) muro.getMethod("largo").invoke(mu);
        double peor = 0;
        for (double q = 0; q < largo; q += 0.7) {
            Object pu = punto.invoke(mu, q);
            double px = (double) pu.getClass().getMethod("x").invoke(pu);
            double pz = (double) pu.getClass().getMethod("z").invoke(pu);
            peor = Math.max(peor, Math.abs((double) dist.invoke(mu, px, pz)));
            double v = (double) donde.invoke(mu, px, pz);
            double dif = Math.abs(v - q);
            peor = Math.max(peor, Math.min(dif, largo - dif));
        }
        igual.accept("la orilla de la cúpula cuadra", new Object[]{true, peor < 0.05});

        // carteles: se quitan una vez por pedazo, se anotan y se pueden devolver
        BlockPos car = new BlockPos(290, 100, 292);
        w.setBlockAndUpdate(car.below(), Blocks.STONE.defaultBlockState());
        w.setBlockAndUpdate(car, Blocks.OAK_SIGN.defaultBlockState());
        w.setBlockAndUpdate(car.east(2).below(), Blocks.STONE.defaultBlockState());
        w.setBlockAndUpdate(car.east(2), Blocks.OAK_SIGN.defaultBlockState());
        w.setBlockAndUpdate(car.east(4), Blocks.STONE.defaultBlockState());
        w.setBlockAndUpdate(car.east(5), Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.WallSignBlock.FACING, net.minecraft.core.Direction.EAST));
        letrero(w, car, "Tidemark Mall");
        letrero(w, car.east(2), "HEAL PARTY");
        Class<?> cart = Class.forName("com.axelismon.serie.Carteles");
        Method limpiar = cart.getMethod("limpiar", ServerLevel.class, net.minecraft.world.level.chunk.LevelChunk.class);
        igual.accept("quita los 3 carteles", new Object[]{3, limpiar.invoke(null, w, w.getChunkAt(car))});
        igual.accept("ya no están", new Object[]{true, w.getBlockState(car).isAir() && w.getBlockState(car.east(5)).isAir()});
        igual.accept("el de curar deja una máquina", new Object[]{"cobblemon:healing_machine",
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(w.getBlockState(car.east(2)).getBlock()).toString()});
        w.setBlockAndUpdate(car, Blocks.BIRCH_SIGN.defaultBlockState());
        igual.accept("los de los jugadores se quedan", new Object[]{0, limpiar.invoke(null, w, w.getChunkAt(car))});
        w.removeBlock(car, false);
        igual.accept("devolver", new Object[]{3, cmd(con, "carteles devolver")});
        cart.getDeclaredMethod("tick", MinecraftServer.class).setAccessible(true);
        Method ct = cart.getDeclaredMethod("tick", MinecraftServer.class);
        ct.setAccessible(true);
        ct.invoke(null, s);
        igual.accept("vuelve con su texto", new Object[]{"Tidemark Mall", w.getBlockEntity(car) instanceof net.minecraft.world.level.block.entity.SignBlockEntity x
                ? x.getFrontText().getMessage(0, false).getString() : "nada"});

        // un mundo preparado con la versión anterior se pone al día
        Class<?> dat = Class.forName("com.axelismon.serie.Datos");
        Object viejo = new com.google.gson.Gson().fromJson("{\"lugares\":{\"Bellwater\":{\"premio\":300},\"Santuario_del_Sol\":{\"premio\":2000}},"
                + "\"cupulas\":{\"Petalstep\":{\"dia\":3}},\"jugadores\":{\"x\":{\"descubiertos\":[\"Bellwater\"]}}}", dat);
        Method alDia = Class.forName("com.axelismon.serie.Isla").getDeclaredMethod("alDia", dat);
        alDia.setAccessible(true);
        alDia.invoke(null, viejo);
        String nuevo = new com.google.gson.Gson().toJson(viejo);
        igual.accept("nombres nuevos y sin dinero", new Object[]{true, nuevo.contains("Pueblo Raíz") && nuevo.contains("Ciudad Pétalo") && !nuevo.contains("Bellwater")
                && !nuevo.contains("2000") && nuevo.contains("gimnasio9") && nuevo.contains("\"sinCarteles\":true")});

        // sin Nether ni End
        for (int x = 0; x < 4; x++) {
            for (int y = 0; y < 5; y++) {
                if (x == 0 || x == 3 || y == 0 || y == 4) {
                    w.setBlockAndUpdate(new BlockPos(200 + x, 100 + y, 200), Blocks.OBSIDIAN.defaultBlockState());
                }
            }
        }
        w.setBlockAndUpdate(new BlockPos(201, 101, 200), Blocks.FIRE.defaultBlockState());
        igual.accept("el portal se prende", new Object[]{true, w.getBlockState(new BlockPos(201, 102, 200)).is(Blocks.NETHER_PORTAL)});
        igual.accept("pero no lleva a ningún lado", new Object[]{null, ((net.minecraft.world.level.block.NetherPortalBlock) Blocks.NETHER_PORTAL)
                .getPortalDestination(w, p, new BlockPos(201, 102, 200))});
        java.lang.reflect.Field esc = Class.forName("com.axelismon.serie.ManoIsla").getDeclaredField("ESCENAS");
        esc.setAccessible(true);
        var una = ((java.util.List<?>) esc.get(null)).get(0);
        Method paso = Class.forName("com.axelismon.serie.ManoIsla").getDeclaredMethod("paso", una.getClass());
        paso.setAccessible(true);
        for (int i = 0; i < 157; i++) {
            paso.invoke(null, una);
        }
        igual.accept("antes del golpe sigue ahí", new Object[]{true, w.getBlockState(new BlockPos(200, 102, 200)).is(Blocks.OBSIDIAN)});
        paso.invoke(null, una);
        int quedan = 0;
        for (BlockPos q : BlockPos.betweenClosed(200, 100, 200, 203, 104, 200)) {
            quedan += w.getBlockState(q).isAir() ? 0 : 1;
        }
        igual.accept("el golpe quita todo el portal", new Object[]{0, quedan});
        // End: se ponen los 12 marcos y el último ojo
        BlockPos c0 = new BlockPos(240, 100, 200);
        for (int i = -1; i <= 1; i++) {
            marco(w, c0.offset(i, 0, -2), net.minecraft.core.Direction.SOUTH, true);
            marco(w, c0.offset(i, 0, 2), net.minecraft.core.Direction.NORTH, true);
            marco(w, c0.offset(-2, 0, i), net.minecraft.core.Direction.EAST, true);
            marco(w, c0.offset(2, 0, i), net.minecraft.core.Direction.WEST, i != 0);
        }
        ItemStack ojo = new ItemStack(Items.ENDER_EYE);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ojo);
        ojo.useOn(new net.minecraft.world.item.context.UseOnContext(p, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(c0.offset(2, 0, 0)), net.minecraft.core.Direction.UP, c0.offset(2, 0, 0), false)));
        igual.accept("el portal del End también llama a la mano", new Object[]{"true 2", w.getBlockState(c0).is(Blocks.END_PORTAL) + " " + ((java.util.List<?>) esc.get(null)).size()});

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

        lideres(s, w, con, p, igual);
        cajas(s, w, con, p, igual);
    }

    /** Rafa y sus ayudantes: quién puede pelear, qué paga cada victoria y que los personajes estén en su lugar. */
    @SuppressWarnings("unchecked")
    private static void lideres(MinecraftServer s, ServerLevel w, CommandSourceStack con, ServerPlayer p, BiConsumer<String, Object[]> igual) throws Exception {
        Class<?> lid = Class.forName("com.axelismon.serie.Lideres");
        Class<?> ent = Class.forName("com.axelismon.serie.Entrenador");
        java.util.Map<String, Object> todos = (java.util.Map<String, Object>) ent.getMethod("todos").invoke(null);
        Method estado = lid.getMethod("estado", ServerPlayer.class, ent);
        Method termino = lid.getMethod("termino", ServerPlayer.class, String.class, boolean.class);
        Object datos = Class.forName("com.axelismon.serie.Datos").getMethod("get").invoke(null);
        java.util.Map<String, Object> puestos = (java.util.Map<String, Object>) datos.getClass().getField("lideres").get(datos);
        igual.accept("la isla ya trae a los 3 en su piso", new Object[]{"[beto, rocio, rafa]", puestos.keySet().toString()});
        for (int d = 4; d <= 11; d++) {
            cmd(con, "serie dia " + d);
            igual.accept("salvajes del día " + d, new Object[]{Math.min(100, d * 10), Class.forName("com.axelismon.serie.Serie").getMethod("maximoSalvaje").invoke(null)});
        }
        cmd(con, "serie dia 1");
        for (int i = 1; i <= 9; i++) {
            p.removeTag("medalla_" + i);
        }
        p.getInventory().clearContent();
        Object jug = Class.forName("com.axelismon.serie.Datos").getMethod("jugador", java.util.UUID.class).invoke(null, p.getUUID());
        java.util.Map<String, String> venc = (java.util.Map<String, String>) jug.getClass().getField("vencidos").get(jug);
        venc.clear();
        igual.accept("sin vencer a nadie, Rafa no pelea", new Object[]{"falta hola falta", estado.invoke(null, p, todos.get("rafa")) + " " + estado.invoke(null, p, todos.get("beto")) + " " + estado.invoke(null, p, todos.get("rocio"))});
        int sal = cmd(con, "monedas ver PruebaUno");
        termino.invoke(null, p, "beto", true);
        igual.accept("sigue Rocío, y Rafa todavía no", new Object[]{"falta hola", estado.invoke(null, p, todos.get("rafa")) + " " + estado.invoke(null, p, todos.get("rocio"))});
        termino.invoke(null, p, "rocio", true);
        igual.accept("ya puede con Rafa", new Object[]{"hola", estado.invoke(null, p, todos.get("rafa"))});
        igual.accept("los ayudantes pagan 350 entre los dos", new Object[]{sal + 350, cmd(con, "monedas ver PruebaUno")});
        termino.invoke(null, p, "beto", true);
        igual.accept("pero solo una vez", new Object[]{sal + 350, cmd(con, "monedas ver PruebaUno")});
        termino.invoke(null, p, "rafa", false);
        igual.accept("perder no da nada", new Object[]{false, venc.containsKey("rafa") || p.getTags().contains("medalla_1")});
        sal = cmd(con, "monedas ver PruebaUno");
        termino.invoke(null, p, "rafa", true);
        igual.accept("medalla 1 y tope 15", new Object[]{true, p.getTags().contains("medalla_1") && p.getTags().contains("cap_15")});
        igual.accept("premio grande", new Object[]{"1500 3 5 1", (cmd(con, "monedas ver PruebaUno") - sal) + " " + cuantos(p, "axelismon:llave_comun") + " " + cuantos(p, "cobblemon:poke_ball") + " " + cuantos(p, "axelismon:trofeo_rafa")});
        igual.accept("el mismo día solo se practica", new Object[]{"practica", estado.invoke(null, p, todos.get("rafa"))});
        termino.invoke(null, p, "rafa", true);
        igual.accept("y no paga", new Object[]{"1500 3", (cmd(con, "monedas ver PruebaUno") - sal) + " " + cuantos(p, "axelismon:llave_comun")});
        int llaves = 0;
        for (int i = 0; i < 200; i++) {
            venc.put("rafa", "2000-01-01");
            termino.invoke(null, p, "rafa", true);
        }
        igual.accept("otro día paga 150", new Object[]{1500 + 200 * 150, cmd(con, "monedas ver PruebaUno") - sal});
        llaves = cuantos(p, "axelismon:llave_comun") - 3;
        igual.accept("y a veces una llave (" + llaves + " de 200)", new Object[]{true, llaves > 15 && llaves < 75});
        igual.accept("sin trofeos ni Poké Balls de más", new Object[]{"5 1", cuantos(p, "cobblemon:poke_ball") + " " + cuantos(p, "axelismon:trofeo_rafa")});

        p.getInventory().clearContent();
        Method balls = lid.getMethod("primerasPokeBalls", ServerPlayer.class);
        balls.invoke(null, p);
        balls.invoke(null, p);
        igual.accept("5 Poké Balls al empezar, una sola vez", new Object[]{5, cuantos(p, "cobblemon:poke_ball")});

        // lo que flota en el mapa se arregla una vez
        BlockPos la = new BlockPos(5, 130, 5);
        w.setBlock(la, Blocks.STONE.defaultBlockState(), 2);
        w.setBlock(la.below(5), Blocks.CHAIN.defaultBlockState(), 18);
        w.setBlock(la.east(3), Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP), 18);
        w.setBlock(la.east(3).below(), Blocks.CHAIN.defaultBlockState(), 18);
        ((java.util.Set<Long>) datos.getClass().getField("arreglados").get(datos)).clear();
        Method arr = Class.forName("com.axelismon.serie.Arreglos").getMethod("arreglar", ServerLevel.class, net.minecraft.world.level.chunk.LevelChunk.class);
        igual.accept("2 lámparas arregladas", new Object[]{"2 0", arr.invoke(null, w, w.getChunkAt(la)) + " " + arr.invoke(null, w, w.getChunkAt(la))});
        igual.accept("la cadena llega al techo y la losa se completa", new Object[]{true, w.getBlockState(la.below()).is(Blocks.CHAIN) && w.getBlockState(la.below(4)).is(Blocks.CHAIN)
                && w.getBlockState(la.east(3)).getValue(net.minecraft.world.level.block.SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE});
        for (int[] q0 : new int[][]{{-1004, 122, -113}}) {
            BlockPos b0 = new BlockPos(q0[0], q0[1], q0[2]);
            var lista = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(Class.forName("com.axelismon.Axelismon").getResourceAsStream("/data/axelismon/arreglos.json"))).getAsJsonObject();
            var grupo = lista.getAsJsonArray("baja").get(lista.getAsJsonArray("baja").size() - 1).getAsJsonArray();
            for (var c0 : grupo) {
                var a0 = c0.getAsJsonArray();
                w.setBlock(new BlockPos(a0.get(0).getAsInt(), a0.get(1).getAsInt() + 100, a0.get(2).getAsInt()), Blocks.AIR.defaultBlockState(), 18);
                w.setBlock(new BlockPos(a0.get(0).getAsInt(), a0.get(1).getAsInt(), a0.get(2).getAsInt()), Blocks.BARREL.defaultBlockState(), 18);
            }
            var p0 = grupo.get(0).getAsJsonArray();
            BlockPos u = new BlockPos(p0.get(0).getAsInt(), p0.get(1).getAsInt(), p0.get(2).getAsInt());
            ((net.minecraft.world.level.block.entity.BarrelBlockEntity) w.getBlockEntity(u)).setItem(0, new ItemStack(Items.APPLE, 7));
            int y0 = 999;
            for (var c0 : grupo) {
                y0 = Math.min(y0, c0.getAsJsonArray().get(1).getAsInt());
            }
            int hizo = (int) arr.invoke(null, w, w.getChunkAt(u));
            igual.accept("un puesto baja un bloque con lo que tiene dentro", new Object[]{"1 7", hizo + " " + (w.getBlockEntity(u.below()) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity bb ? bb.getItem(0).getCount() : -1)});
        }

        // curar: sin receta y sin curarse solos
        igual.accept("no hay receta de la máquina de curar", new Object[]{false, s.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.parse("cobblemon:healing_machine")).isPresent()});
        igual.accept("sí hay receta de Poké Ball", new Object[]{true, s.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.parse("cobblemon:poke_ball")).isPresent()});
        var conf = com.cobblemon.mod.common.Cobblemon.INSTANCE.getConfig();
        igual.accept("no se curan solos", new Object[]{"0.0 0.0", conf.getHealPercent() + " " + conf.getFaintAwakenHealthPercent()});
        var par = com.cobblemon.mod.common.Cobblemon.INSTANCE.getStorage().getParty(p);
        var herido = PokemonProperties.Companion.parse("pidgey level=20").createEntity(w).getPokemon();
        par.add(herido);
        herido.setCurrentHealth(3);
        par.didSleep();
        igual.accept("ni durmiendo", new Object[]{3, herido.getCurrentHealth()});

        // los personajes: uno solo, con su equipo, y vuelven si se mueven o desaparecen
        w.setBlockAndUpdate(new BlockPos(3, 109, 3), Blocks.STONE.defaultBlockState());
        cmd(con, "lider poner rafa 3.5 110 3.5 0");
        Object q = puestos.get("rafa");
        Method rev = lid.getMethod("revisar", ServerLevel.class, ent, q.getClass());
        var e = (com.cobblemon.mod.common.entity.npc.NPCEntity) rev.invoke(null, w, todos.get("rafa"), q);
        igual.accept("aparece Rafa", new Object[]{"Rafa", e.getName().getString()});
        StringBuilder eq = new StringBuilder();
        for (var k : e.getPartyForChallenge(java.util.List.of(p))) {
            eq.append(k.getSpecies().getName()).append(' ').append(k.getLevel()).append(' ');
        }
        igual.accept("su equipo", new Object[]{"Geodude 5 Roggenrola 5 Onix 6 ", eq.toString()});
        igual.accept("cada batalla usa un equipo nuevo", new Object[]{false, e.getPartyForChallenge(java.util.List.of(p)) == e.getPartyForChallenge(java.util.List.of(p))});
        igual.accept("su skin", new Object[]{"[model-default]", e.getAspects().toString()});
        e.setPos(5, 110, 5);
        igual.accept("si lo mueven, regresa", new Object[]{true, rev.invoke(null, w, todos.get("rafa"), q) == e && e.getX() == 3.5});
        e.discard();
        var otro = (net.minecraft.world.entity.Entity) rev.invoke(null, w, todos.get("rafa"), q);
        igual.accept("si desaparece, vuelve", new Object[]{true, otro != null && otro != e && !otro.isRemoved()});
        igual.accept("quitar", new Object[]{1, cmd(con, "lider quitar rafa")});
        igual.accept("ya no está", new Object[]{true, otro.isRemoved()});
    }

    /** Las cajas: porcentajes completos, premios que existen, llaves, entrega y la garantía. */
    @SuppressWarnings("unchecked")
    private static void cajas(MinecraftServer s, ServerLevel w, CommandSourceStack con, ServerPlayer p, BiConsumer<String, Object[]> igual) throws Exception {
        Class<?> k = Class.forName("com.axelismon.serie.Cajas");
        Class<?> cp = Class.forName("com.axelismon.serie.Cajas$Premio");
        java.util.Map<String, Object> tipos = (java.util.Map<String, Object>) k.getMethod("tipos").invoke(null);
        igual.accept("5 cajas", new Object[]{"[comun, rara, epica, evento, legendaria]", tipos.keySet().toString()});
        for (int i = 0; i < 40; i++) {
            Object x = k.getMethod("decidir", ServerPlayer.class, String.class).invoke(null, p, "legendaria");
            String q = (String) cp.getField("pokemon").get(x);
            var e = com.cobblemon.mod.common.api.pokemon.PokemonSpecies.INSTANCE.getByName(PokemonProperties.Companion.parse(q).getSpecies());
            if (!(e.getLabels().contains("legendary") || e.getLabels().contains("mythical"))) {
                igual.accept("la legendaria solo da legendarios", new Object[]{"", q});
            }
        }
        // los legendarios más fuertes salen menos, y entre todos suman 100
        Object leg = ((java.util.List<?>) tipos.get("legendaria").getClass().getField("premios").get(tipos.get("legendaria"))).get(0);
        java.util.Map<String, Double> pct = new java.util.TreeMap<>();
        for (Object x : (java.util.List<?>) cp.getMethod("opciones").invoke(leg)) {
            pct.put(((String) cp.getField("pokemon").get(x)).split(" ")[0], Math.round((double) cp.getField("peso").get(x) * 100) / 100.0);
        }
        System.out.println("[PRUEBA] caja legendaria: " + pct);
        igual.accept("la caja legendaria suma 100", new Object[]{true, Math.abs(pct.values().stream().mapToDouble(q -> q).sum() - 100) < 0.2});
        igual.accept("los más fuertes son más difíciles", new Object[]{true, pct.get("mewtwo") * 4 < pct.get("articuno") && pct.get("eternatus") < pct.get("mewtwo") && pct.get("mew") < pct.get("articuno")});
        StringBuilder mal = new StringBuilder();
        for (var e : tipos.entrySet()) {
            double t = 0;
            java.util.List<Object> uno = new java.util.ArrayList<>();
            for (Object x : (java.util.List<?>) e.getValue().getClass().getField("premios").get(e.getValue())) {
                t += (double) cp.getField("peso").get(x);
                java.util.List<?> op = (java.util.List<?>) cp.getMethod("opciones").invoke(x);
                if (!((String) cp.getField("grupo").get(x)).isEmpty() && op.size() < 3) {
                    mal.append("grupo ").append(cp.getField("grupo").get(x)).append(' ');
                }
                uno.addAll(op);
            }
            System.out.println("[PRUEBA] " + e.getKey() + ": " + uno.size() + " premios distintos");
            for (Object x : uno) {
                String o = (String) cp.getField("objeto").get(x);
                String pk = (String) cp.getField("pokemon").get(x);
                long din = (long) cp.getField("dinero").get(x);
                if (din <= 0 && pk.isEmpty() && !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(o))) {
                    mal.append(o).append(' ');
                }
                if (!pk.isEmpty() && (PokemonProperties.Companion.parse(pk).getSpecies() == null
                        || !com.cobblemon.mod.common.api.pokemon.PokemonSpecies.INSTANCE.getByName(PokemonProperties.Companion.parse(pk).getSpecies()).getImplemented())) {
                    mal.append(pk).append(' ');
                }
            }
            igual.accept("suman 100 en " + e.getKey(), new Object[]{true, Math.abs(t - 100) < 1e-6});
        }
        igual.accept("todos los premios existen", new Object[]{"", mal.toString()});

        BlockPos b = new BlockPos(9, 140, 9);
        w.setBlockAndUpdate(b, net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("axelismon:caja_comun")).defaultBlockState());
        p.moveTo(9.5, 140, 12.5, 180, 0);
        p.getInventory().clearContent();
        Method abrir = k.getMethod("abrir", ServerPlayer.class, BlockPos.class);
        igual.accept("sin llave no abre", new Object[]{false, abrir.invoke(null, p, b)});
        p.getInventory().add(llave("rara", 1));
        igual.accept("con otra llave tampoco", new Object[]{false, abrir.invoke(null, p, b)});
        p.getInventory().add(llave("comun", 2));
        Object jug = Class.forName("com.axelismon.serie.Datos").getMethod("jugador", java.util.UUID.class).invoke(null, p.getUUID());
        java.util.List<?> por = (java.util.List<?>) jug.getClass().getField("porEntregar").get(jug);
        igual.accept("con su llave sí", new Object[]{true, abrir.invoke(null, p, b)});
        igual.accept("se gastó una y el premio quedó anotado", new Object[]{"1 1", cuantos(p, "axelismon:llave_comun") + " " + por.size()});
        igual.accept("dos veces a la vez, no", new Object[]{false, abrir.invoke(null, p, b)});
        Method tick = k.getDeclaredMethod("tick", MinecraftServer.class);
        tick.setAccessible(true);
        for (int i = 0; i < 125; i++) {
            tick.invoke(null, s);
        }
        // PruebaUno no está en la lista de jugadores del servidor: su premio espera a que vuelva, sin perderse
        igual.accept("si se desconecta, el premio lo espera", new Object[]{1, por.size()});
        p.getInventory().clearContent();
        Method todo = k.getDeclaredMethod("entregarTodo", ServerPlayer.class);
        todo.setAccessible(true);
        int antes = cmd(con, "monedas ver PruebaUno");
        var equipo = com.cobblemon.mod.common.Cobblemon.INSTANCE.getStorage().getParty(p);
        int pk = equipo.occupied();
        todo.invoke(null, p);
        igual.accept("y al volver lo recibe", new Object[]{"0 true", por.size() + " " + (!p.getInventory().isEmpty() || cmd(con, "monedas ver PruebaUno") > antes || equipo.occupied() > pk)});
        igual.accept("la caja queda libre", new Object[]{true, p.getInventory().add(llave("comun", 1)) && (boolean) abrir.invoke(null, p, b)});
        for (int i = 0; i < 125; i++) {
            tick.invoke(null, s);
        }
        todo.invoke(null, p);
        p.moveTo(9.5, 140, 40, 180, 0);
        p.getInventory().add(llave("comun", 1));
        igual.accept("de lejos no", new Object[]{false, abrir.invoke(null, p, b)});

        Object conf = Class.forName("com.axelismon.Config").getField("actual").get(null);
        Method dec = k.getMethod("decidir", ServerPlayer.class, String.class);
        java.util.Map<String, Integer> cuenta = new java.util.TreeMap<>();
        for (int i = 0; i < 20000; i++) {
            cuenta.merge((String) cp.getField("rareza").get(dec.invoke(null, p, "comun")), 1, Integer::sum);
        }
        igual.accept("salen según su porcentaje " + cuenta, new Object[]{true, Math.abs(cuenta.get("comun") - 12600) < 500 && Math.abs(cuenta.get("raro") - 6000) < 500
                && Math.abs(cuenta.get("epico") - 1300) < 250 && Math.abs(cuenta.get("legendario") - 100) < 60});
        conf.getClass().getField("cajaSegura").setInt(conf, 8);
        int peor = 0;
        int van = 0;
        for (int i = 0; i < 4000; i++) {
            String r = (String) cp.getField("rareza").get(dec.invoke(null, p, "comun"));
            van = r.equals("epico") || r.equals("legendario") ? 0 : van + 1;
            peor = Math.max(peor, van);
        }
        conf.getClass().getField("cajaSegura").setInt(conf, 0);
        igual.accept("con la garantía en 8, nunca pasa de 7 sin épico", new Object[]{7, peor});
        igual.accept("regalar un Pokémon", new Object[]{true, (boolean) Class.forName("com.axelismon.compat.CobblemonLideres").getMethod("regalar", ServerPlayer.class, String.class, int.class).invoke(null, p, "eevee level=30", 5)});
        int ultimo = 0;
        for (var q : com.cobblemon.mod.common.Cobblemon.INSTANCE.getStorage().getParty(p)) {
            ultimo = q.getSpecies().getName().equals("Eevee") ? q.getLevel() : ultimo;
        }
        igual.accept("sin pasar del tope del jugador", new Object[]{5, ultimo});
        java.util.Set<String> salen = new java.util.HashSet<>();
        for (int i = 0; i < 60000; i++) {
            Object x = dec.invoke(null, p, "evento");
            String q = (String) cp.getField("pokemon").get(x);
            if (!q.isEmpty()) {
                salen.add(q);
            }
        }
        igual.accept("salen muchos Pokémon distintos: " + salen.size(), new Object[]{true, salen.size() >= 30});
        Method nom = Class.forName("com.axelismon.serie.Nombres").getDeclaredMethod("objeto", String.class);
        nom.setAccessible(true);
        igual.accept("los premios se dicen en español", new Object[]{"Restos", nom.invoke(null, "cobblemon:leftovers")});

        mercado(s, w, igual);
    }

    private static Object de(Object o, String campo) throws Exception {
        var m = o.getClass().getDeclaredMethod(campo);
        m.setAccessible(true);
        return m.invoke(o);
    }

    private static java.util.Map<Long, java.util.List<?>> diseno(Class<?> k) throws Exception {
        return diseno(k, "DISENO");
    }

    private static java.util.Map<Long, java.util.List<?>> diseno(Class<?> k, String cual) throws Exception {
        var f = k.getDeclaredField(cual);
        f.setAccessible(true);
        return (java.util.Map<Long, java.util.List<?>>) de(f.get(null), "cambios");
    }

    private static void mercado(MinecraftServer s, ServerLevel w, BiConsumer<String, Object[]> igual) throws Exception {
        Class<?> k = Class.forName("com.axelismon.serie.Mercado");
        var cambios = diseno(k);
        igual.accept("las 9 torres se leen completas", new Object[]{true, diseno(Class.forName("com.axelismon.serie.Torres")).values().stream().mapToInt(java.util.List::size).sum() > 15000});
        int n = cambios.values().stream().mapToInt(java.util.List::size).sum();
        igual.accept("el diseño del centro comercial se lee completo: " + n, new Object[]{true, n > 30000});
        var c = new net.minecraft.world.level.ChunkPos(-173 >> 4, 505 >> 4);
        w.getChunk(c.x, c.z);
        var l = cambios.get(c.toLong());
        for (Object q : l) {
            w.setBlock((BlockPos) de(q, "p"), (net.minecraft.world.level.block.state.BlockState) de(q, "antes"), 18);
        }
        BlockPos tocado = (BlockPos) de(l.get(0), "p");
        w.setBlock(tocado, Blocks.EMERALD_BLOCK.defaultBlockState(), 18);
        int puso = (int) k.getMethod("poner", ServerLevel.class, net.minecraft.world.level.ChunkPos.class, boolean.class).invoke(null, w, c, false);
        int bien = 0;
        for (Object q : l) {
            bien += w.getBlockState((BlockPos) de(q, "p")) == de(q, "nuevo") ? 1 : 0;
        }
        igual.accept("pone todo el pedazo, menos lo que alguien cambió", new Object[]{(l.size() - 1) + " " + (l.size() - 1) + " true", puso + " " + bien + " " + w.getBlockState(tocado).is(Blocks.EMERALD_BLOCK)});
        igual.accept("si se repite, no cambia nada", new Object[]{0, k.getMethod("poner", ServerLevel.class, net.minecraft.world.level.ChunkPos.class, boolean.class).invoke(null, w, c, false)});
        // la orilla de la isla
        Class<?> or = Class.forName("com.axelismon.Orilla");
        Method dist = or.getMethod("distancia", double.class, double.class);
        Method donde = or.getMethod("donde", double.class, double.class);
        Method punto = or.getMethod("punto", double.class);
        double peor = 0;
        double largo = or.getField("LARGO").getDouble(null);
        for (int i = 0; i < 400; i++) {
            double e = largo * (i + 0.5) / 400;
            double[] q = (double[]) punto.invoke(null, e);
            double x = q[0] - q[2] * 30;
            double z = q[1] - q[3] * 30;
            double m = Math.abs((double) donde.invoke(null, x, z) - e);
            peor = Math.max(peor, Math.max(Math.abs((double) dist.invoke(null, x, z) + 30), Math.min(m, largo - m)));
        }
        igual.accept("la orilla cuadra en toda la vuelta", new Object[]{true, peor < 0.01});
        var v3 = (net.minecraft.world.phys.Vec3) or.getMethod("frenar", net.minecraft.world.phys.Vec3.class, net.minecraft.world.phys.Vec3.class).invoke(null, new net.minecraft.world.phys.Vec3(1500, 70, 0), new net.minecraft.world.phys.Vec3(90, 0, 2));
        igual.accept("no se cruza, pero se puede caminar a lo largo", new Object[]{"13 2", Math.round(v3.x) + " " + Math.round(v3.z)});
        Object d = Class.forName("com.axelismon.serie.Datos").getMethod("get").invoke(null);
        var cup = ((java.util.Map<String, ?>) d.getClass().getField("cupulas").get(d)).get("mercado");
        igual.accept("se entra sin medalla", new Object[]{0, cup.getClass().getField("medalla").get(cup)});
        Method tm = k.getDeclaredMethod("tick", MinecraftServer.class);
        tm.setAccessible(true);
        tm.invoke(null, s);
        long loc = ((java.util.Map<String, ?>) d.getClass().getField("parcelas").get(d)).keySet().stream().filter(x -> x.startsWith("Local_")).count();
        igual.accept("16 locales en venta", new Object[]{16L, loc});
        Method seg = Class.forName("com.axelismon.serie.Cajas").getDeclaredMethod("segundo", MinecraftServer.class);
        seg.setAccessible(true);
        ((java.util.Set<Long>) d.getClass().getField("mercado").get(d)).add(c.toLong());
        ((java.util.Set<String>) d.getClass().getField("cajasPuestas").get(d)).clear();
        w.getChunk(-16 >> 4, 1007 >> 4);
        w.setBlockAndUpdate(new BlockPos(-16, 69, 1007), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("axelismon:caja_comun")).defaultBlockState());
        seg.invoke(null, s);
        var caja = w.getBlockState(new BlockPos(-174, 94, 500));
        igual.accept("la caja común está en la plaza y la vieja se quitó", new Object[]{"caja_comun true", net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(caja.getBlock()).getPath() + " " + w.getBlockState(new BlockPos(-16, 69, 1007)).isAir()});
        w.setBlockAndUpdate(new BlockPos(-174, 94, 500), Blocks.AIR.defaultBlockState());
        seg.invoke(null, s);
        igual.accept("si la quitan, no regresa", new Object[]{true, w.getBlockState(new BlockPos(-174, 94, 500)).isAir()});

        // torres: vigías con Pokémon que existen, y el mapa de cada quien
        var todos = (java.util.Map<String, ?>) Class.forName("com.axelismon.serie.Entrenador").getMethod("todos").invoke(null);
        int vig = 0;
        StringBuilder mal = new StringBuilder();
        for (Object t : todos.values()) {
            vig += t.getClass().getField("torre").getBoolean(t) ? 1 : 0;
            for (String q : (java.util.List<String>) t.getClass().getField("equipo").get(t)) {
                var e = com.cobblemon.mod.common.api.pokemon.PokemonSpecies.INSTANCE.getByName(PokemonProperties.Companion.parse(q).getSpecies());
                mal.append(e == null || !e.getImplemented() ? q + " " : "");
            }
        }
        igual.accept("9 vigías con Pokémon que existen", new Object[]{"9 ", vig + " " + mal});
        // como si estos vinieran en un mod: cada uno cae en su caja
        java.util.Set<String> base = new java.util.HashSet<>();
        com.cobblemon.mod.common.api.pokemon.PokemonSpecies.INSTANCE.getImplemented().forEach(x -> base.add(x.getResourceIdentifier().getPath()));
        var cn = Class.forName("com.axelismon.compat.CobblemonNuevos");
        igual.accept("sin mods nuevos, las listas no cambian", new Object[]{"[]", cn.getMethod("de", String.class).invoke(null, "pokemon_legendaria").toString()});
        base.removeAll(java.util.List.of("mewtwo", "pidgey", "lapras", "tyranitar", "kadabra"));
        var g = (java.util.Map<String, java.util.List<String>>) cn.getMethod("acomodar", java.util.Set.class).invoke(null, base);
        igual.accept("los Pokémon de otros mods se acomodan solos", new Object[]{"[pokemon:mewtwo] [pokemon:pidgey] [pokemon:lapras] [pokemon:kadabra, pokemon:tyranitar] [pokemon:tyranitar]",
                g.get("pokemon_legendaria") + " " + g.get("pokemon_comun") + " " + g.get("pokemon_rara") + " " + g.get("pokemon_epica") + " " + g.get("pokemon_evento")});
        var puestos = (java.util.Map<String, ?>) d.getClass().getField("lideres").get(d);
        Method tt = Class.forName("com.axelismon.serie.Torres").getDeclaredMethod("tick", MinecraftServer.class);
        tt.setAccessible(true);
        tt.invoke(null, s);
        igual.accept("cada vigía tiene su lugar", new Object[]{true, puestos.containsKey("nico") && puestos.containsKey("aurora")});
        // afuera de las ciudades, para llegar sin medalla, y sin dejar rastro donde estaban
        Method ci = Class.forName("com.axelismon.serie.Proteccion").getMethod("ciudad", BlockPos.class);
        int afuera = 0;
        for (Object v : todos.values()) {
            if (v.getClass().getField("torre").getBoolean(v)) {
                double[] q = (double[]) v.getClass().getField("puesto").get(v);
                boolean en = false;
                for (Object cu : ((java.util.Map<String, ?>) d.getClass().getField("cupulas").get(d)).values()) {
                    Class<?> kc = cu.getClass();
                    en |= q[0] >= kc.getField("x0").getInt(cu) - 100 && q[0] <= kc.getField("x1").getInt(cu) + 100 && q[2] >= kc.getField("z0").getInt(cu) - 100 && q[2] <= kc.getField("z1").getInt(cu) + 100;
                }
                afuera += !en && (boolean) ci.invoke(null, BlockPos.containing(q[0], q[1], q[2])) ? 1 : 0;
            }
        }
        igual.accept("las 9 torres están a más de 100 bloques de toda ciudad, y protegidas", new Object[]{9, afuera});
        for (String nombre : java.util.List.of("V1", "ARBOLES_V1", "V2", "ARBOLES_V2")) {
            var fv = Class.forName("com.axelismon.serie.Torres").getDeclaredField(nombre);
            fv.setAccessible(true);
            Object vieja = fv.get(null);
            var cv = (java.util.Map<Long, java.util.List<?>>) de(vieja, "cambios");
            var cp = new net.minecraft.world.level.ChunkPos(cv.keySet().iterator().next());
            w.getChunk(cp.x, cp.z);
            Method pon = vieja.getClass().getDeclaredMethod("poner", ServerLevel.class, net.minecraft.world.level.ChunkPos.class, boolean.class);
            Method qui = vieja.getClass().getDeclaredMethod("quitar", ServerLevel.class, net.minecraft.world.level.ChunkPos.class);
            pon.setAccessible(true);
            qui.setAccessible(true);
            pon.invoke(vieja, w, cp, true);
            qui.invoke(vieja, w, cp);
            int igualitos = 0;
            for (Object q : cv.get(cp.toLong())) {
                igualitos += w.getBlockState((BlockPos) de(q, "p")).is(((net.minecraft.world.level.block.state.BlockState) de(q, "antes")).getBlock()) ? 1 : 0;
            }
            igual.accept("al quitar " + nombre + " queda como estaba", new Object[]{cv.get(cp.toLong()).size(), igualitos});
        }
        byte[] b = (byte[]) Class.forName("com.axelismon.serie.Cartografo").getMethod("dibujar", ServerLevel.class, int.class).invoke(null, w, 1);
        igual.accept("dibuja una zona aunque falten pedazos (" + b.length + " bytes)", new Object[]{true, b.length > 100});

        viajes(s, w, igual);
        repaso(s, w, igual);
        lugares(s, w, igual);

        // la luz cortada entre dos pedazos
        w.getChunk(20, 20);
        w.getChunk(21, 20);
        BlockPos lampara = new BlockPos(335, 180, 328);
        w.setBlockAndUpdate(lampara, Blocks.SEA_LANTERN.defaultBlockState());
        var luz = (net.minecraft.server.level.ThreadedLevelLightEngine) w.getLightEngine();
        espera(luz);
        int antes = w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, lampara.east(5));
        luz.queueSectionData(net.minecraft.world.level.LightLayer.BLOCK, net.minecraft.core.SectionPos.of(lampara.east()), new net.minecraft.world.level.chunk.DataLayer(0));
        espera(luz);
        int rota = w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, lampara.east(5));
        int arregla = (int) Class.forName("com.axelismon.serie.Luz").getMethod("revisar", ServerLevel.class, net.minecraft.world.level.ChunkPos.class).invoke(null, w, new net.minecraft.world.level.ChunkPos(20, 20));
        espera(luz);
        igual.accept("la luz cortada se repara (" + arregla + ")", new Object[]{"10 0 10 true", antes + " " + rota + " " + w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, lampara.east(5)) + " " + (arregla > 0)});
        igual.accept("y luego ya no encuentra nada", new Object[]{0, Class.forName("com.axelismon.serie.Luz").getMethod("revisar", ServerLevel.class, net.minecraft.world.level.ChunkPos.class).invoke(null, w, new net.minecraft.world.level.ChunkPos(20, 20))});
    }

    private static void espera(net.minecraft.server.level.ThreadedLevelLightEngine luz) throws Exception {
        for (int i = 0; i < 6; i++) {
            luz.tryScheduleUpdate();
            Thread.sleep(60);
        }
    }

    private static ItemStack llave(String t, int n) {
        return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("axelismon:llave_" + t)), n);
    }

    private static int cuantos(ServerPlayer p, String id) {
        var i = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id));
        return p.getInventory().items.stream().filter(x -> x.is(i)).mapToInt(ItemStack::getCount).sum();
    }

    /** Las paradas se reclaman yendo, el viaje cuesta 200 y volar en los propios pide permiso. */
    private static void viajes(MinecraftServer s, ServerLevel w, BiConsumer<String, Object[]> igual) throws Exception {
        CommandSourceStack con = s.createCommandSourceStack();
        Class<?> k = Class.forName("com.axelismon.serie.Vuelos");
        Class<?> pa = Class.forName("com.axelismon.Paradas");
        int bloques = diseno(k).values().stream().mapToInt(java.util.List::size).sum();
        igual.accept("las paradas se leen completas: " + bloques, new Object[]{true, bloques > 1800});
        int postes = 0;
        for (var l : diseno(k).values()) {
            for (Object q : l) {
                postes += net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(((net.minecraft.world.level.block.state.BlockState) de(q, "nuevo")).getBlock()).toString().equals("axelismon:parada") ? 1 : 0;
            }
        }
        igual.accept("un poste en cada parada", new Object[]{18, postes});
        var g = UUIDUtil.createOfflineProfile("PruebaVuelo");
        s.getProfileCache().add(g);
        ServerPlayer p = FakePlayer.get(w, g);
        cmd(con, "monedas fijar PruebaVuelo 500");
        Method usar = k.getMethod("usar", ServerPlayer.class, BlockPos.class);
        Method volar = k.getMethod("volar", ServerPlayer.class, int.class);
        Method pide = k.getMethod("pide", ServerPlayer.class, String.class);
        Class<?> pe = Class.forName("com.axelismon.serie.Permisos");
        Object[] per = pe.getEnumConstants();
        Method tiene = pe.getMethod("tiene", net.minecraft.world.entity.LivingEntity.class);
        Class<?> cv = Class.forName("com.axelismon.compat.CobblemonVuelo");
        Method falta = cv.getMethod("falta", net.minecraft.world.entity.LivingEntity.class, java.util.Set.class);
        Method sigue = cv.getMethod("falta", net.minecraft.world.entity.LivingEntity.class, java.util.Set.class, com.cobblemon.mod.common.api.riding.RidingStyle.class, int.class);
        var T = com.cobblemon.mod.common.api.riding.RidingStyle.LAND;
        var A = com.cobblemon.mod.common.api.riding.RidingStyle.LIQUID;
        var V = com.cobblemon.mod.common.api.riding.RidingStyle.AIR;
        BlockPos[] poste = new BlockPos[10];
        int[][] centro = new int[10][];
        for (int i = 1; i <= 9; i++) {
            Object q = pa.getMethod("de", int.class).invoke(null, i);
            int[] l = (int[]) q.getClass().getField("poste").get(q);
            poste[i] = new BlockPos(l[0], l[1], l[2]);
            centro[i] = new int[]{q.getClass().getField("x").getInt(q), q.getClass().getField("y").getInt(q), q.getClass().getField("z").getInt(q)};
        }
        Object vo = pa.getMethod("de", int.class).invoke(null, 11);
        int[] pv = (int[]) vo.getClass().getField("poste").get(vo);
        BlockPos volcan = new BlockPos(pv[0], pv[1], pv[2]);
        igual.accept("el nombre del volcán", new Object[]{"Volcán del Oeste", vo.getClass().getMethod("nombre").invoke(vo)});
        p.setPos(centro[1][0] + 0.5, centro[1][1], centro[1][2] + 0.5);
        igual.accept("sin reclamar no se vuela", new Object[]{false, volar.invoke(null, p, 2)});
        igual.accept("reclama la de la zona 1", new Object[]{1, usar.invoke(null, p, poste[1])});
        igual.accept("a una no reclamada tampoco", new Object[]{false, volar.invoke(null, p, 2)});
        igual.accept("reclama la de la zona 2", new Object[]{2, usar.invoke(null, p, poste[2])});
        cmd(con, "cupula cerrar zona2");
        igual.accept("a una ciudad cerrada no", new Object[]{false, volar.invoke(null, p, 2)});
        cmd(con, "cupula auto zona2");
        igual.accept("reclama la del volcán", new Object[]{11, usar.invoke(null, p, volcan)});
        igual.accept("nada de esto cobró", new Object[]{500, cmd(con, "monedas ver PruebaVuelo")});
        p.setPos(centro[2][0] + 60, centro[2][1], centro[2][2]);
        igual.accept("lejos de la parada no", new Object[]{false, volar.invoke(null, p, 1)});
        p.setPos(centro[2][0] + 0.5, centro[2][1], centro[2][2] + 0.5);
        cmd(con, "monedas fijar PruebaVuelo 199");
        igual.accept("con 199 no alcanza", new Object[]{false, volar.invoke(null, p, 1)});
        cmd(con, "monedas fijar PruebaVuelo 500");
        igual.accept("volar", new Object[]{true, pide.invoke(null, p, "ir:1")});
        igual.accept("cobró 200", new Object[]{300, cmd(con, "monedas ver PruebaVuelo")});
        if (p.getVehicle() != null) {
            p.getVehicle().discard();
        }
        p.stopRiding();
        igual.accept("sin permisos no monta nada", new Object[]{"TIERRA AGUA VUELO VUELO TIERRA", falta.invoke(null, p, java.util.Set.of(T)) + " " + falta.invoke(null, p, java.util.Set.of(A)) + " " + falta.invoke(null, p, java.util.Set.of(V))
                + " " + falta.invoke(null, p, java.util.Set.of(V, T)) + " " + falta.invoke(null, p, java.util.Set.of(T, A))});
        Method comprar = pe.getMethod("comprar", ServerPlayer.class, pe);
        igual.accept("en la parada ya no se venden", new Object[]{false, pide.invoke(null, p, "permiso:tierra")});
        cmd(con, "monedas fijar PruebaVuelo 31500");
        igual.accept("lejos del ayuntamiento no se compran", new Object[]{false, comprar.invoke(null, p, per[0])});
        cmd(con, "monedas fijar PruebaVuelo 300");
        Class<?> en = Class.forName("com.axelismon.serie.Entrenador");
        Object lupe = ((java.util.Map<?, ?>) en.getMethod("todos").invoke(null)).get("lupe");
        double[] q0 = (double[]) en.getField("puesto").get(lupe);
        p.setPos(q0[0], q0[1], q0[2] + 4);
        igual.accept("no le alcanza para el permiso", new Object[]{false, comprar.invoke(null, p, per[2])});
        cmd(con, "monedas fijar PruebaVuelo 31500");
        igual.accept("compra el de tierra", new Object[]{true, comprar.invoke(null, p, per[0])});
        igual.accept("cobró 3,000", new Object[]{28500, cmd(con, "monedas ver PruebaVuelo")});
        igual.accept("con el de tierra, solo los que corren", new Object[]{"null AGUA VUELO VUELO null", falta.invoke(null, p, java.util.Set.of(T)) + " " + falta.invoke(null, p, java.util.Set.of(A)) + " " + falta.invoke(null, p, java.util.Set.of(V))
                + " " + falta.invoke(null, p, java.util.Set.of(V, T)) + " " + falta.invoke(null, p, java.util.Set.of(T, A))});
        igual.accept("y si entra al agua, se baja", new Object[]{"null AGUA", sigue.invoke(null, p, java.util.Set.of(T, A), T, 99) + " " + sigue.invoke(null, p, java.util.Set.of(T, A), A, 0)});
        igual.accept("no se cobra dos veces", new Object[]{false, comprar.invoke(null, p, per[0])});
        igual.accept("compra el de vuelo", new Object[]{true, comprar.invoke(null, p, per[2])});
        igual.accept("cobró 20,000", new Object[]{8500, cmd(con, "monedas ver PruebaVuelo")});
        igual.accept("ya puede con los que vuelan", new Object[]{"null null", falta.invoke(null, p, java.util.Set.of(V, T)) + " " + sigue.invoke(null, p, java.util.Set.of(V), V, 0)});
        igual.accept("compra el de agua", new Object[]{true, comprar.invoke(null, p, per[1])});
        igual.accept("cobró 8,000", new Object[]{500, cmd(con, "monedas ver PruebaVuelo")});
        Object dj = Class.forName("com.axelismon.serie.Datos").getMethod("jugador", java.util.UUID.class).invoke(null, p.getUUID());
        dj.getClass().getField("permisoTierra").set(dj, false);
        igual.accept("solo con el de agua: camina un poco hasta el agua", new Object[]{"null null TIERRA", sigue.invoke(null, p, java.util.Set.of(T, A), A, 0) + " " + sigue.invoke(null, p, java.util.Set.of(T, A), T, 5)
                + " " + sigue.invoke(null, p, java.util.Set.of(T, A), T, 30)});
        igual.accept("tiene el de vuelo", new Object[]{true, tiene.invoke(per[2], p)});
        var mx = com.cobblemon.mod.common.api.riding.behaviour.RidingController.class.getDeclaredMethods();
        igual.accept("el permiso está puesto en las monturas de Cobblemon", new Object[]{true, java.util.Arrays.stream(mx).anyMatch(m -> m.getName().contains("axelismon$permiso"))});
        var solo = PokemonProperties.Companion.parse("pidgeot level=30").createEntity(w);
        System.out.println("[PRUEBA] pidgeot se monta por: " + solo.getRideProp().getBehaviours().keySet());
    }

    /** Campamentos que pagan una vez al día y ruinas con su cofre para cada quien. */
    private static void lugares(MinecraftServer s, ServerLevel w, BiConsumer<String, Object[]> igual) throws Exception {
        CommandSourceStack con = s.createCommandSourceStack();
        Class<?> k = Class.forName("com.axelismon.serie.Lugares");
        int campamentos = 0;
        java.util.List<BlockPos> cofres = new java.util.ArrayList<>();
        for (Object l : (java.util.List<?>) k.getMethod("todos").invoke(null)) {
            int[] c = (int[]) l.getClass().getField("cofre").get(l);
            campamentos += c == null ? 1 : 0;
            if (c != null) {
                cofres.add(new BlockPos(c[0], c[1], c[2]));
            }
        }
        igual.accept("campamentos, ayuntamiento y ruinas", new Object[]{"10 17", campamentos + " " + cofres.size()});
        int hay = 0;
        for (var l : diseno(k).values()) {
            for (Object q : l) {
                hay += ((net.minecraft.world.level.block.state.BlockState) de(q, "nuevo")).is(Blocks.CHEST) && cofres.contains((BlockPos) de(q, "p")) ? 1 : 0;
            }
        }
        igual.accept("cada ruina tiene su cofre", new Object[]{17, hay});
        var g1 = UUIDUtil.createOfflineProfile("PruebaRuinaA");
        var g2 = UUIDUtil.createOfflineProfile("PruebaRuinaB");
        s.getProfileCache().add(g1);
        ServerPlayer p = FakePlayer.get(w, g1);
        ServerPlayer o = FakePlayer.get(w, g2);
        Class<?> b = Class.forName("com.axelismon.serie.Botin");
        Method abrir = b.getMethod("abrir", ServerPlayer.class, ServerLevel.class, BlockPos.class, BlockPos.class);
        BlockPos c = cofres.get(0);
        w.setBlockAndUpdate(c, Blocks.CHEST.defaultBlockState());
        Method es = b.getDeclaredMethod("es", net.minecraft.world.level.Level.class, BlockPos.class);
        es.setAccessible(true);
        igual.accept("el cofre de la ruina da botín", new Object[]{true, es.invoke(null, w, c)});
        var mio = (net.minecraft.world.SimpleContainer) abrir.invoke(null, p, w, c, c);
        var suyo = (net.minecraft.world.SimpleContainer) abrir.invoke(null, o, w, c, c);
        long n1 = mio.getItems().stream().filter(x -> !x.isEmpty()).count();
        System.out.println("[PRUEBA] ruina: " + mio.getItems().stream().filter(x -> !x.isEmpty()).toList() + " / " + suyo.getItems().stream().filter(x -> !x.isEmpty()).toList());
        igual.accept("trae de 5 a 7 cosas", new Object[]{true, n1 >= 5 && n1 <= 7});
        igual.accept("a cada quien lo suyo", new Object[]{false, mio.getItems().toString().equals(suyo.getItems().toString())});
        mio.clearContent();
        igual.accept("una sola vez", new Object[]{true, ((net.minecraft.world.SimpleContainer) abrir.invoke(null, p, w, c, c)).isEmpty()});
        igual.accept("y el del otro sigue ahí", new Object[]{false, ((net.minecraft.world.SimpleContainer) abrir.invoke(null, o, w, c, c)).isEmpty()});

        Class<?> li = Class.forName("com.axelismon.serie.Lideres");
        Class<?> en = Class.forName("com.axelismon.serie.Entrenador");
        var todos = (java.util.Map<?, ?>) en.getMethod("todos").invoke(null);
        igual.accept("18 campistas", new Object[]{18L, todos.values().stream().filter(x -> {
            try {
                return x.getClass().getField("campamento").getBoolean(x);
            } catch (ReflectiveOperationException e) {
                return false;
            }
        }).count()});
        Method estado = li.getMethod("estado", ServerPlayer.class, en);
        Method termino = li.getMethod("termino", ServerPlayer.class, String.class, boolean.class);
        cmd(con, "monedas fijar PruebaRuinaA 0");
        igual.accept("al de la zona 9 se le habla desde el primer día", new Object[]{"hola", estado.invoke(null, p, todos.get("lalo"))});
        termino.invoke(null, p, "tomas", true);
        igual.accept("la primera vez paga doble", new Object[]{220, cmd(con, "monedas ver PruebaRuinaA")});
        igual.accept("hoy ya pagó", new Object[]{"practica", estado.invoke(null, p, todos.get("tomas"))});
        termino.invoke(null, p, "tomas", true);
        igual.accept("dos veces el mismo día no", new Object[]{220, cmd(con, "monedas ver PruebaRuinaA")});
        Object dj = Class.forName("com.axelismon.serie.Datos").getMethod("jugador", java.util.UUID.class).invoke(null, p.getUUID());
        @SuppressWarnings("unchecked") var v = (java.util.Map<String, String>) dj.getClass().getField("vencidos").get(dj);
        v.put("tomas", "2026-01-01");
        termino.invoke(null, p, "tomas", true);
        igual.accept("al otro día vuelve a pagar", new Object[]{330, cmd(con, "monedas ver PruebaRuinaA")});
    }

    /** El repaso de la isla: cercas unidas, el faro, los retoños de adorno; y el mapa de un pedazo sin alturas. */
    private static void repaso(MinecraftServer s, ServerLevel w, BiConsumer<String, Object[]> igual) throws Exception {
        Class<?> k = Class.forName("com.axelismon.serie.Repaso");
        Method re = k.getMethod("repasar", ServerLevel.class, net.minecraft.world.level.chunk.LevelChunk.class);
        Object datos = Class.forName("com.axelismon.serie.Datos").getMethod("get").invoke(null);
        @SuppressWarnings("unchecked") java.util.Set<Long> ya = (java.util.Set<Long>) datos.getClass().getField("repasados").get(datos);
        int f = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
        BlockPos a = new BlockPos(435, 160, 1215); // en la orilla de dos pedazos
        for (int i = 0; i < 3; i++) {
            w.setBlock(a.south(i), Blocks.SPRUCE_FENCE.defaultBlockState(), f);
            w.setBlock(a.east(4).south(i), Blocks.STONE_BRICK_WALL.defaultBlockState(), f);
        }
        w.setBlock(a.north(4), Blocks.SPRUCE_FENCE.defaultBlockState(), f);
        w.setBlock(a.north(5), Blocks.STONE.defaultBlockState(), f);
        for (int i = 0; i < 2; i++) {
            ya.remove(net.minecraft.world.level.ChunkPos.asLong(a.south(i * 2)));
            re.invoke(null, w, w.getChunkAt(a.south(i * 2)));
        }
        var n = net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH;
        var z = net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH;
        igual.accept("las cercas sueltas se unen", new Object[]{"false true true true true false", w.getBlockState(a).getValue(n) + " " + w.getBlockState(a).getValue(z) + " " + w.getBlockState(a.south()).getValue(n) + " "
                + w.getBlockState(a.south()).getValue(z) + " " + w.getBlockState(a.south(2)).getValue(n) + " " + w.getBlockState(a.south(2)).getValue(z)});
        igual.accept("los muros también", new Object[]{true, w.getBlockState(a.east(4).south()).getValue(net.minecraft.world.level.block.WallBlock.SOUTH_WALL) != net.minecraft.world.level.block.state.properties.WallSide.NONE});
        igual.accept("un poste pegado a una pared se queda igual", new Object[]{false, w.getBlockState(a.north(4)).getValue(n)});
        igual.accept("solo se hace una vez", new Object[]{0, re.invoke(null, w, w.getChunkAt(a))});

        // un árbol que creció de un retoño del mapa, junto a unas hojas que ya estaban
        Method leer = k.getDeclaredMethod("leer");
        leer.setAccessible(true);
        leer.invoke(null);
        var fr = k.getDeclaredField("retonos");
        fr.setAccessible(true);
        @SuppressWarnings("unchecked") var todos = (java.util.Map<Long, java.util.Map<BlockPos, net.minecraft.world.level.block.Block>>) fr.get(null);
        igual.accept("retoños del mapa", new Object[]{1679, todos.values().stream().mapToInt(java.util.Map::size).sum()});
        var uno = todos.values().stream().flatMap(q -> q.entrySet().stream()).filter(q -> q.getValue() == Blocks.OAK_SAPLING).findFirst().orElseThrow();
        BlockPos r = uno.getKey();
        w.setBlock(r.below(), Blocks.DIRT.defaultBlockState(), f);
        w.setBlock(r, Blocks.OAK_SAPLING.defaultBlockState(), f);
        for (int i = 0; i < 400; i++) {
            w.getBlockState(r).randomTick(w, r, w.random);
        }
        igual.accept("el retoño de adorno no crece", new Object[]{true, w.getBlockState(r).is(Blocks.OAK_SAPLING)});
        for (int i = 0; i < 5; i++) {
            w.setBlock(r.above(i), Blocks.OAK_LOG.defaultBlockState(), f);
            w.setBlock(r.above(i).east(), Blocks.OAK_LEAVES.defaultBlockState(), f);
        }
        w.setBlock(r.above(6), Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), f);
        ya.remove(net.minecraft.world.level.ChunkPos.asLong(r));
        re.invoke(null, w, w.getChunkAt(r));
        igual.accept("el que ya creció se quita y vuelve a ser retoño", new Object[]{true, w.getBlockState(r).is(Blocks.OAK_SAPLING) && w.getBlockState(r.above()).isAir() && w.getBlockState(r.above(2).east()).isAir()});
        igual.accept("las hojas puestas a propósito se quedan", new Object[]{true, w.getBlockState(r.above(6)).is(Blocks.OAK_LEAVES)});
        igual.accept("el faro se lee", new Object[]{true, diseno(k, "FARO").values().stream().mapToInt(java.util.List::size).sum() == 28});

        // el mapa: un pedazo guardado sin alturas se dibuja igual que con ellas
        Class<?> ca = Class.forName("com.axelismon.serie.Cartografo");
        Class<?> di = Class.forName("com.axelismon.serie.Cartografo$Dibujo");
        Method ped = ca.getDeclaredMethod("pedazo", di, int.class, net.minecraft.world.level.ChunkPos.class, net.minecraft.nbt.CompoundTag.class, int.class);
        ped.setAccessible(true);
        var nuevo = di.getDeclaredConstructor(int[].class);
        nuevo.setAccessible(true);
        var que = di.getDeclaredField("que");
        que.setAccessible(true);
        var c = w.getChunkAt(new BlockPos(16, 100, 896));
        int[] caja = {c.getPos().getMinBlockX(), c.getPos().getMinBlockZ(), c.getPos().getMaxBlockX() + 1, c.getPos().getMaxBlockZ() + 1};
        var tag = net.minecraft.world.level.chunk.storage.ChunkSerializer.write(w, c);
        Object d1 = nuevo.newInstance((Object) caja);
        ped.invoke(null, d1, 1, c.getPos(), tag, w.getMinBuildHeight());
        tag.remove("Heightmaps");
        Object d2 = nuevo.newInstance((Object) caja);
        ped.invoke(null, d2, 1, c.getPos(), tag, w.getMinBuildHeight());
        short[] q1 = (short[]) que.get(d1);
        int vacios = 0;
        for (short q : q1) {
            vacios += q == 0 ? 1 : 0;
        }
        igual.accept("un pedazo sin alturas también sale en el mapa", new Object[]{true, vacios < 256 && java.util.Arrays.equals(q1, (short[]) que.get(d2))});
    }

    /** Las construcciones no se rompen, el botín es de cada quien y la tienda de la zona 1 solo trae la bola normal. */
    private static void proteccion(MinecraftServer s, ServerLevel w, ServerPlayer p, CommandSourceStack con, BiConsumer<String, Object[]> igual) throws Exception {
        cmd(con, "isla proteger false");
        Class<?> pro = Class.forName("com.axelismon.serie.Proteccion");
        Method ciudad = pro.getMethod("ciudad", BlockPos.class);
        Method libre = pro.getMethod("libre", net.minecraft.world.level.Level.class, BlockPos.class);
        igual.accept("el banco y el faro están en la ciudad", new Object[]{true, (boolean) ciudad.invoke(null, new BlockPos(121, 66, 1012)) && (boolean) ciudad.invoke(null, new BlockPos(103, 90, 1087))});
        int[][] centros = {{-20, 880}, {-675, 675}, {-985, -10}, {-715, -660}, {0, -945}, {680, -690}, {998, 26}, {670, 670}, {0, 0}};
        int van = 0;
        for (int[] c : centros) {
            van += (boolean) ciudad.invoke(null, new BlockPos(c[0], 140, c[1])) ? 1 : 0;
        }
        igual.accept("las 9 ciudades están protegidas", new Object[]{9, van});

        // en la ciudad, ni poner ni romper
        BlockPos a = new BlockPos(100, 150, 900);
        w.setBlockAndUpdate(a, Blocks.STONE.defaultBlockState());
        p.setPos(101, 151, 901);
        p.gameMode.destroyBlock(a);
        igual.accept("en la ciudad no se rompe", new Object[]{true, w.getBlockState(a).is(Blocks.STONE)});
        igual.accept("en la ciudad no se pone", new Object[]{true, poner(p, w, a).isAir()});

        // afuera: la naturaleza sí, lo construido no, lo que puso un jugador sí
        BlockPos b = new BlockPos(400, 150, 900);
        w.setBlockAndUpdate(b, Blocks.STONE.defaultBlockState());
        w.setBlockAndUpdate(b.east(5), Blocks.STONE_BRICKS.defaultBlockState());
        w.setBlockAndUpdate(b.east(6), Blocks.STONE.defaultBlockState());
        p.setPos(402, 151, 901);
        igual.accept("afuera sí se pone", new Object[]{true, poner(p, w, b).is(Blocks.OAK_PLANKS)});
        igual.accept("lo que puso un jugador sí se rompe", new Object[]{true, libre.invoke(null, w, b.above())});
        igual.accept("la piedra de junto también", new Object[]{true, libre.invoke(null, w, b)});
        p.gameMode.destroyBlock(b.above());
        p.gameMode.destroyBlock(b);
        igual.accept("se rompieron los dos", new Object[]{true, w.getBlockState(b).isAir() && w.getBlockState(b.above()).isAir()});
        p.gameMode.destroyBlock(b.east(5));
        p.gameMode.destroyBlock(b.east(6));
        igual.accept("una construcción de afuera no", new Object[]{true, w.getBlockState(b.east(5)).is(Blocks.STONE_BRICKS) && w.getBlockState(b.east(6)).is(Blocks.STONE)});
        ItemStack puerta = new ItemStack(Items.OAK_DOOR);
        w.setBlockAndUpdate(b.north(4), Blocks.STONE.defaultBlockState());
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, puerta);
        p.gameMode.useItemOn(p, w, puerta, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(b.north(4)), net.minecraft.core.Direction.UP, b.north(4), false));
        igual.accept("las dos mitades de una puerta puesta", new Object[]{true, w.getBlockState(b.north(4).above(2)).is(Blocks.OAK_DOOR)
                && (boolean) libre.invoke(null, w, b.north(4).above()) && (boolean) libre.invoke(null, w, b.north(4).above(2))});

        // árbol y cabaña
        BlockPos t = new BlockPos(430, 150, 900);
        BlockPos v = new BlockPos(430, 150, 920);
        for (int i = 0; i < 5; i++) {
            w.setBlock(t.above(i), Blocks.OAK_LOG.defaultBlockState(), 2);
            w.setBlock(v.above(i), Blocks.OAK_LOG.defaultBlockState(), 2);
        }
        w.setBlock(t.above(5), Blocks.OAK_LEAVES.defaultBlockState(), 2);
        igual.accept("el tronco de un árbol sí", new Object[]{true, libre.invoke(null, w, t)});
        w.setBlock(t.above(5), Blocks.AIR.defaultBlockState(), 2);
        igual.accept("aunque ya no tenga hojas", new Object[]{true, libre.invoke(null, w, t.above(2))});
        igual.accept("la viga de una cabaña no", new Object[]{false, libre.invoke(null, w, v)});

        // explosiones
        w.setBlockAndUpdate(a.north(6), Blocks.BRICKS.defaultBlockState());
        w.setBlockAndUpdate(b.south(20), Blocks.DIRT.defaultBlockState());
        w.explode(null, 100.5, 151.5, 894.5, 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        w.explode(null, 400.5, 151.5, 920.5, 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        igual.accept("una explosión en la ciudad no rompe nada", new Object[]{true, w.getBlockState(a.north(6)).is(Blocks.BRICKS)});
        igual.accept("afuera, la tierra sí", new Object[]{true, w.getBlockState(b.south(20)).isAir()});
        igual.accept("apagar la protección", new Object[]{1, cmd(con, "isla construcciones false")});
        p.gameMode.destroyBlock(a);
        igual.accept("apagada, sí se rompe", new Object[]{true, w.getBlockState(a).isAir()});
        cmd(con, "isla construcciones true");

        // los cofres de la isla: a cada quien lo suyo
        BlockPos c = new BlockPos(90, 150, 880);
        w.setBlockAndUpdate(c, Blocks.CHEST.defaultBlockState());
        var ce = (net.minecraft.world.level.block.entity.ChestBlockEntity) w.getBlockEntity(c);
        ce.setLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.VILLAGE_PLAINS_HOUSE, 5L);
        Class<?> bo = Class.forName("com.axelismon.serie.Botin");
        Method es = bo.getDeclaredMethod("es", net.minecraft.world.level.Level.class, BlockPos.class);
        es.setAccessible(true);
        igual.accept("es un cofre de la isla", new Object[]{true, es.invoke(null, w, c)});
        Method abrir = bo.getMethod("abrir", ServerPlayer.class, ServerLevel.class, BlockPos.class, BlockPos.class);
        ServerPlayer otro = FakePlayer.get(w, UUIDUtil.createOfflineProfile("PruebaDos"));
        var mio = (net.minecraft.world.SimpleContainer) abrir.invoke(null, p, w, c, c);
        igual.accept("el botín no está vacío", new Object[]{false, mio.isEmpty()});
        mio.clearContent();
        mio.setChanged();
        igual.accept("lo que tomé ya no vuelve", new Object[]{true, ((net.minecraft.world.SimpleContainer) abrir.invoke(null, p, w, c, c)).isEmpty()});
        igual.accept("el otro jugador encuentra lo suyo", new Object[]{false, ((net.minecraft.world.SimpleContainer) abrir.invoke(null, otro, w, c, c)).isEmpty()});
        igual.accept("el cofre de la isla sigue igual", new Object[]{true, ce.getLootTable() != null});
        boolean bien = true;
        for (Object x : (java.util.List<?>) bo.getMethod("premios").invoke(null)) {
            String n = (String) x.getClass().getField("item").get(x);
            if (!net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(n))) {
                System.out.println("[PRUEBA] no existe " + n);
                bien = false;
            }
        }
        igual.accept("todo lo del botín existe", new Object[]{true, bien});
        java.util.Map<String, Integer> sale = new java.util.TreeMap<>();
        Method sortear = bo.getDeclaredMethod("sortear", long.class, java.util.UUID.class, BlockPos.class);
        sortear.setAccessible(true);
        for (int i = 0; i < 1000; i++) {
            for (ItemStack x : (java.util.List<ItemStack>) (java.util.List<?>) sortear.invoke(null, 7L, p.getUUID(), new BlockPos(-100 + i % 50, 70, 850 + i / 50))) {
                if (!x.isEmpty()) {
                    sale.merge(x.getItem().toString(), x.getCount(), Integer::sum);
                }
            }
        }
        System.out.println("[PRUEBA] en 1000 cofres de la zona 1: " + sale);

        // la tienda de la zona 1
        var tienda = net.minecraft.nbt.TagParser.parseTag("{CobbleDollars:{Shop:{type:\"inline\",shop:[{name:\"Pokeballs\",offers:[{item:\"cobblemon:poke_ball\",price:\"200\"},{item:\"cobblemon:great_ball\",price:\"600\"},{item:\"cobblemon:ultra_ball\",price:\"800\"}]},{name:\"Healing\",offers:[{item:\"cobblemon:potion\",price:\"200\"}]}]}}}");
        igual.accept("quita 2 bolas de la tienda", new Object[]{2, Class.forName("com.axelismon.serie.Tiendas").getMethod("filtrar", net.minecraft.nbt.CompoundTag.class).invoke(null, tienda)});
        igual.accept("deja la normal y la medicina", new Object[]{true, tienda.toString().contains("poke_ball") && tienda.toString().contains("potion") && !tienda.toString().contains("great_ball")});
        cmd(con, "isla proteger true");
    }

    private static void letrero(ServerLevel w, BlockPos p, String t) {
        if (w.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.SignBlockEntity s) {
            s.setText(s.getFrontText().setMessage(0, net.minecraft.network.chat.Component.literal(t)), true);
        }
    }

    private static void marco(ServerLevel w, BlockPos p, net.minecraft.core.Direction d, boolean ojo) {
        w.setBlockAndUpdate(p, Blocks.END_PORTAL_FRAME.defaultBlockState().setValue(net.minecraft.world.level.block.EndPortalFrameBlock.FACING, d)
                .setValue(net.minecraft.world.level.block.EndPortalFrameBlock.HAS_EYE, ojo));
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
