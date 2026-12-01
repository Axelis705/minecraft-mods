package com.axeliscocktails;

import com.axeliscocktails.bar.EstacionBE;
import com.axeliscocktails.bar.EstanteBE;
import com.axeliscocktails.bar.PuestoBE;
import com.axeliscocktails.bebida.Calidad;
import com.axeliscocktails.bebida.Licor;
import com.axeliscocktails.bebida.Mezcla;
import com.axeliscocktails.bebida.Tragos;
import com.axeliscocktails.borrachera.Borrachera;
import com.axeliscocktails.cultivo.CultivoBlock;
import com.axeliscocktails.cultivo.Cultivo;
import com.axeliscocktails.cultivo.EspalderaBlock;
import com.axeliscocktails.cultivo.VidBlock;
import com.axeliscocktails.item.BebidaItem;
import com.axeliscocktails.proceso.AlambiqueBE;
import com.axeliscocktails.proceso.AlambiqueBlock;
import com.axeliscocktails.proceso.BarrilBE;
import com.axeliscocktails.proceso.Barricas;
import com.axeliscocktails.proceso.TinaBE;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.AxelisCore;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * {@code /axelis_cocktails}: la versión, y para probar: {@code kit} (todo el mod), {@code bar x y z} (arma un bar de prueba con todo),
 * {@code borracho n [jugador]}, {@code crecer [radio]}, {@code revisar} (recetas y procesos sin jugador, para las pruebas automáticas)
 * y {@code minijuego tipo x y z estrellas} (termina un minijuego como si se hubiera jugado).
 */
public final class Comandos {
    private Comandos() {
    }

    public static void registrar(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(Cocktails.MODID)
                .executes(c -> {
                    c.getSource().sendSuccess(() -> Component.translatable(Cocktails.MODID + ".hola", AxelisCore.version()), false);
                    Cocktails.LOGGER.info("PRUEBA_AXELIS_COCKTAILS_OK {}", AxelisCore.version());
                    return 1;
                })
                .then(Commands.literal("kit").requires(com.axeliscore.plat.Plat::isOp).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    for (var it : ModRegistry.ITEM.values()) {
                        ItemStack st = new ItemStack(it.get());
                        if (st.getItem() instanceof BebidaItem || st.getItem() instanceof com.axeliscocktails.item.TragoItem) {
                            Calidad.poner(st, 4);
                        }
                        com.axeliscore.plat.Plat.give(p, st);
                    }
                    return 1;
                }))
                .then(Commands.literal("borracho").requires(com.axeliscore.plat.Plat::isOp)
                        .then(Commands.argument("nivel", IntegerArgumentType.integer(0, 100))
                                .executes(c -> borracho(c.getSource(), c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "nivel")))
                                .then(Commands.argument("jugador", EntityArgument.player())
                                        .executes(c -> borracho(c.getSource(), EntityArgument.getPlayer(c, "jugador"),
                                                IntegerArgumentType.getInteger(c, "nivel"))))))
                .then(Commands.literal("crecer").requires(com.axeliscore.plat.Plat::isOp)
                        .executes(c -> crecer(c.getSource(), 8))
                        .then(Commands.argument("radio", IntegerArgumentType.integer(1, 32))
                                .executes(c -> crecer(c.getSource(), IntegerArgumentType.getInteger(c, "radio")))))
                .then(Commands.literal("bar").requires(com.axeliscore.plat.Plat::isOp)
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(c -> bar(c.getSource(), BlockPosArgument.getBlockPos(c, "pos")))))
                .then(Commands.literal("revisar").requires(com.axeliscore.plat.Plat::isOp).executes(c -> revisar(c.getSource())))
                .then(Commands.literal("galeria").requires(com.axeliscore.plat.Plat::isOp)
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(c -> galeria(c.getSource(), BlockPosArgument.getBlockPos(c, "pos")))))
                .then(Commands.literal("sentar").requires(com.axeliscore.plat.Plat::isOp)
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(c -> {
                                    boolean ok = com.axeliscore.mundo.Asientos.sentar(c.getSource().getPlayerOrException(),
                                            BlockPosArgument.getBlockPos(c, "pos"), 12 / 16.0);
                                    Cocktails.LOGGER.info("AXC_SENTAR {}", ok);
                                    return ok ? 1 : 0;
                                })))
                .then(Commands.literal("minijuego").requires(com.axeliscore.plat.Plat::isOp)
                        .then(Commands.argument("tipo", StringArgumentType.word())
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .then(Commands.argument("estrellas", IntegerArgumentType.integer(1, 5))
                                                .executes(c -> minijuego(c.getSource(), StringArgumentType.getString(c, "tipo"),
                                                        BlockPosArgument.getBlockPos(c, "pos"), IntegerArgumentType.getInteger(c, "estrellas"))))))));
    }

    private static int borracho(CommandSourceStack s, ServerPlayer p, int n) {
        Borrachera.fijar(p, n);
        s.sendSuccess(() -> Component.literal("borrachera de " + p.getGameProfile().getName() + " = " + n), true);
        Cocktails.LOGGER.info("AXC_BORRACHO {} {}", p.getGameProfile().getName(), n);
        return 1;
    }

    private static int crecer(CommandSourceStack s, int r) {
        ServerLevel l = s.getLevel();
        BlockPos c = BlockPos.containing(s.getPosition());
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
            BlockState st = l.getBlockState(p);
            if (st.getBlock() instanceof VidBlock) {
                l.setBlock(p, st.setValue(VidBlock.EDAD, 7), 3);
                n++;
            } else if (st.getBlock() instanceof CultivoBlock) {
                l.setBlock(p, st.setValue(CultivoBlock.EDAD, 4), 3);
                n++;
            }
        }
        int total = n;
        s.sendSuccess(() -> Component.literal("crecieron " + total), true);
        Cocktails.LOGGER.info("AXC_CRECER {}", total);
        return 1;
    }

    /** Termina un minijuego en un bloque como si se hubiera jugado (para pruebas sin pantalla). */
    private static int minijuego(CommandSourceStack s, String tipo, BlockPos pos, int estrellas) {
        ServerPlayer p = s.getPlayer();
        ServerLevel l = s.getLevel();
        switch (tipo) {
            case "vendimia" -> {
                if (p != null) {
                    VidBlock.cosechar(p, l, pos, l.getBlockState(pos), estrellas, true);
                }
            }
            case "pisar" -> {
                if (p != null) {
                    com.axeliscocktails.proceso.TinaBlock.terminar(p, pos, estrellas);
                }
            }
            case "destilar" -> {
                if (p != null) {
                    AlambiqueBlock.terminar(p, pos, estrellas);
                }
            }
            case "agitar" -> {
                if (p != null) {
                    com.axeliscocktails.bar.EstacionBlock.mezclar(p, pos, estrellas);
                }
            }
            case "barril" -> {
                if (l.getBlockEntity(pos) instanceof BarrilBE be && be.cerrado) {
                    Barricas.Plan plan = Barricas.plan(be);
                    be.desde -= plan == null || plan.ticks() == 0 ? Barricas.DIA * 3L : plan.ticks();
                    be.changed();
                }
            }
            default -> {
                s.sendFailure(Component.literal("tipo: vendimia, pisar, destilar, agitar o barril"));
                return 0;
            }
        }
        Cocktails.LOGGER.info("AXC_MINIJUEGO {} {} {}", tipo, pos.toShortString(), estrellas);
        return 1;
    }

    /** Revisa recetas y procesos sin jugador (para la prueba del servidor). */
    private static int revisar(CommandSourceStack s) {
        int bien = 0, mal = 0;
        // cada cóctel sale con su receta exacta
        for (Tragos.Trago t : Tragos.cocteles()) {
            Mezcla.Resultado r = Mezcla.buscar(new LinkedHashMap<>(t.receta()));
            if (r.trago().id().equals(t.id()) && r.exacta()) {
                bien++;
            } else {
                mal++;
                Cocktails.LOGGER.error("AXC_REVISAR receta {} da {}", t.id(), r.trago().id());
            }
            if (ModRegistry.item(t.id()) == Items.AIR) {
                mal++;
                Cocktails.LOGGER.error("AXC_REVISAR falta el objeto {}", t.id());
            }
            for (String k : t.receta().keySet()) {
                if (com.axeliscocktails.bebida.Ingredientes.muestra(k).isEmpty()) {
                    mal++;
                    Cocktails.LOGGER.error("AXC_REVISAR ingrediente desconocido {} en {}", k, t.id());
                }
            }
        }
        // dos recetas no pueden tener los mismos ingredientes
        Map<java.util.Set<String>, String> vistos = new LinkedHashMap<>();
        for (Tragos.Trago t : Tragos.cocteles()) {
            String otro = vistos.put(t.receta().keySet(), t.id());
            if (otro != null) {
                mal++;
                Cocktails.LOGGER.error("AXC_REVISAR {} y {} llevan lo mismo", otro, t.id());
            }
        }
        // barril: vino, cerveza, añejar
        BlockState barril = ModRegistry.BARRIL.get().defaultBlockState();
        BarrilBE be = new BarrilBE(BlockPos.ZERO, barril);
        for (int i = 0; i < 4; i++) {
            be.dentro.add(Calidad.poner(ModRegistry.stack(Licor.MOSTO_TINTO.itemId()), 4));
        }
        Barricas.Plan vino = Barricas.plan(be);
        bien += check(vino != null && vino.producto() == Licor.VINO_TINTO && vino.unidades() == 2 && vino.calidad() == 4, "barril vino");
        be.dentro.clear();
        be.agua = true;
        be.dentro.add(ModRegistry.stack("malta").copyWithCount(3));
        be.dentro.add(ModRegistry.stack("lupulo"));
        be.dentro.add(ModRegistry.stack("levadura"));
        Barricas.Plan cerveza = Barricas.plan(be);
        bien += check(cerveza != null && cerveza.producto() == Licor.CERVEZA, "barril cerveza");
        be.dentro.clear();
        be.agua = false;
        ItemStack ron = BebidaItem.nueva(Licor.RON_BLANCO, 3);
        be.dentro.add(ron);
        Barricas.Plan anejar = Barricas.plan(be);
        bien += check(anejar != null && anejar.proceso().equals("anejar"), "barril añejar");
        Barricas.anejar(be, Barricas.DIA * 3L);
        bien += check(be.dentro.get(0).getItem() == ModRegistry.item(Licor.RON_ANEJO.itemId()) && Calidad.de(be.dentro.get(0)) == 4,
                "ron añejado");
        be.dentro.clear();
        be.dentro.add(BebidaItem.nueva(Licor.VINO_BLANCO, 3));
        be.dentro.add(new ItemStack(Items.SUGAR));
        be.dentro.add(ModRegistry.stack("levadura"));
        Barricas.Plan espumoso = Barricas.plan(be);
        bien += check(espumoso != null && espumoso.producto() == Licor.ESPUMOSO, "barril espumoso");
        // alambique
        AlambiqueBE al = new AlambiqueBE(BlockPos.ZERO, ModRegistry.ALAMBIQUE.get().defaultBlockState());
        al.carga.add(ModRegistry.stack(Licor.FERMENTO_AGAVE.itemId()));
        al.carga.add(ModRegistry.stack(Licor.FERMENTO_AGAVE.itemId()));
        bien += check(AlambiqueBlock.destilado(al) == Licor.TEQUILA_BLANCO, "alambique tequila");
        al.carga.clear();
        al.carga.add(ModRegistry.stack(Licor.FERMENTO_GRANO.itemId()));
        al.carga.add(new ItemStack(Items.SWEET_BERRIES, 2));
        bien += check(AlambiqueBlock.destilado(al) == Licor.GINEBRA, "alambique ginebra");
        // tina
        bien += check(com.axeliscocktails.proceso.TinaBlock.mosto("uva_mezcla") == Licor.MOSTO_ROSADO, "tina rosado");
        mal += 0;
        int b = bien, m = mal + fallos;
        fallos = 0;
        s.sendSuccess(() -> Component.literal("revisar: " + b + " bien, " + m + " mal"), true);
        Cocktails.LOGGER.info("AXC_REVISAR bien={} mal={} cocteles={} objetos={}", b, m, Tragos.cocteles().size(), ModRegistry.ITEM.size());
        return m == 0 ? 1 : 0;
    }

    private static int fallos;

    private static int check(boolean ok, String que) {
        if (!ok) {
            fallos++;
            Cocktails.LOGGER.error("AXC_REVISAR falló: {}", que);
            return 0;
        }
        return 1;
    }

    /** Pone todas las botellas, copas y bebidas en una fila de barra (para verlas todas en las fotos). */
    private static int galeria(CommandSourceStack s, BlockPos o) {
        ServerLevel l = s.getLevel();
        java.util.List<ItemStack> todo = new java.util.ArrayList<>();
        for (Licor li : Licor.values()) {
            if (li.tipo == Licor.Tipo.LICOR) {
                todo.add(BebidaItem.nueva(li, 4));
            }
        }
        for (String v : ModRegistry.VASOS) {
            todo.add(ModRegistry.stack(v));
        }
        for (Tragos.Trago t : Tragos.todos()) {
            todo.add(Calidad.poner(ModRegistry.stack(t.id()), 4));
        }
        todo.add(ModRegistry.stack("coctelera"));
        int fila = 0, col = 0;
        for (ItemStack st : todo) {
            BlockPos base = o.offset(col, 0, -fila * 2);
            l.setBlock(base, ModRegistry.BARRA_ROBLE.get().defaultBlockState().setValue(com.axeliscocktails.bar.Orientado.FRENTE, Direction.SOUTH), 3);
            l.setBlock(base.above(), ModRegistry.PUESTO.get().defaultBlockState(), 3);
            if (l.getBlockEntity(base.above()) instanceof PuestoBE pb) {
                pb.objeto = st;
                pb.giro = 0;
                pb.changed();
            }
            col++;
            if (col >= 30) {
                col = 0;
                fila++;
            }
        }
        Cocktails.LOGGER.info("AXC_GALERIA {}", todo.size());
        return 1;
    }

    /** Arma un bar de prueba con todo (para fotos y para jugar). Mira al sur. */
    private static int bar(CommandSourceStack s, BlockPos o) {
        ServerLevel l = s.getLevel();
        // piso
        for (int x = -6; x <= 10; x++) {
            for (int z = -6; z <= 8; z++) {
                l.setBlock(o.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
                for (int y = 0; y < 4; y++) {
                    l.setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        // viñedo: tierra arada con agua, espalderas con vides en todas las etapas
        for (int i = 0; i < 8; i++) {
            BlockPos p = o.offset(-5 + i, 0, -5);
            l.setBlock(p.below(), Blocks.FARMLAND.defaultBlockState(), 3);
            Cultivo c = i < 3 ? Cultivo.UVA_ROJA : i < 6 ? Cultivo.UVA_BLANCA : Cultivo.LUPULO;
            l.setBlock(p, ModRegistry.CULTIVOS.get(c).get().defaultBlockState().setValue(VidBlock.EDAD, Math.min(7, i + (i >= 6 ? 0 : 0)))
                    .setValue(EspalderaBlock.EJE, Direction.Axis.X), 3);
            l.setBlock(p.above(), ModRegistry.ESPALDERA.get().defaultBlockState().setValue(EspalderaBlock.EJE, Direction.Axis.X), 3);
        }
        for (int i = 0; i < 4; i++) {
            BlockPos p = o.offset(-5 + i, 0, -3);
            l.setBlock(p.below(), Blocks.FARMLAND.defaultBlockState(), 3);
            l.setBlock(p, ModRegistry.CULTIVOS.get(Cultivo.UVA_ROJA).get().defaultBlockState().setValue(VidBlock.EDAD, 7)
                    .setValue(EspalderaBlock.EJE, Direction.Axis.X), 3);
            l.setBlock(p.above(), ModRegistry.CULTIVOS.get(Cultivo.UVA_ROJA).get().defaultBlockState().setValue(VidBlock.EDAD, 6)
                    .setValue(EspalderaBlock.EJE, Direction.Axis.X), 3);
        }
        l.setBlock(o.offset(-1, -1, -3), Blocks.WATER.defaultBlockState(), 3);
        // huerto: todos los demás cultivos maduros y a medias
        int k = 0;
        for (Cultivo c : Cultivo.values()) {
            if (c.tipo == Cultivo.Tipo.ESPALDERA) {
                continue;
            }
            for (int e = 0; e < 2; e++) {
                BlockPos p = o.offset(4 + k, 0, -5 + e);
                Block suelo = c.tipo == Cultivo.Tipo.DESIERTO ? Blocks.SAND : c.tipo == Cultivo.Tipo.ARBUSTO ? Blocks.GRASS_BLOCK : Blocks.FARMLAND;
                l.setBlock(p.below(), suelo.defaultBlockState(), 3);
                l.setBlock(p, ModRegistry.CULTIVOS.get(c).get().defaultBlockState().setValue(CultivoBlock.EDAD, e == 0 ? 4 : 2), 3);
            }
            k++;
        }
        // procesos: tina con uvas, barril, alambique con fogata, máquina de soda
        l.setBlock(o.offset(0, 0, 0), ModRegistry.TINA.get().defaultBlockState(), 3);
        if (l.getBlockEntity(o.offset(0, 0, 0)) instanceof TinaBE t) {
            t.fruta = "uva_roja";
            t.cantidad = 12;
            t.sumaCalidad = 48;
            t.changed();
        }
        l.setBlock(o.offset(2, 0, 0), ModRegistry.BARRIL.get().defaultBlockState().setValue(com.axeliscocktails.bar.Orientado.FRENTE, Direction.SOUTH), 3);
        l.setBlock(o.offset(3, 0, 0), ModRegistry.BARRIL.get().defaultBlockState().setValue(com.axeliscocktails.bar.Orientado.FRENTE, Direction.SOUTH)
                .setValue(com.axeliscocktails.proceso.BarrilBlock.CERRADO, true), 3);
        l.setBlock(o.offset(5, -1, 0), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), 3);
        l.setBlock(o.offset(5, 0, 0), ModRegistry.ALAMBIQUE.get().defaultBlockState().setValue(com.axeliscocktails.bar.Orientado.FRENTE, Direction.SOUTH), 3);
        if (l.getBlockEntity(o.offset(5, 0, 0)) instanceof AlambiqueBE a) {
            a.carga.add(ModRegistry.stack(Licor.FERMENTO_CANA.itemId()));
            a.carga.add(ModRegistry.stack(Licor.FERMENTO_CANA.itemId()));
            a.destilandoHasta = l.getGameTime() + 100000;
            a.changed();
        }
        l.setBlock(o.offset(7, 0, 0), ModRegistry.DISPENSADOR.get().defaultBlockState().setValue(com.axeliscocktails.bar.Orientado.FRENTE, Direction.SOUTH)
                .setValue(com.axeliscocktails.bar.DispensadorBlock.AGUA, 6), 3);
        // la barra: mármol, roble y oscura, con la barra de coctelería en medio; detrás, la pared con estantes y el letrero
        Block[] barras = {ModRegistry.BARRA_MARMOL.get(), ModRegistry.BARRA_ROBLE.get(), ModRegistry.ESTACION.get(), ModRegistry.BARRA_ROBLE.get(),
                ModRegistry.BARRA_OSCURA.get(), ModRegistry.BARRA_OSCURA.get()};
        for (int i = 0; i < barras.length; i++) {
            l.setBlock(o.offset(-2 + i, 0, 4), barras[i].defaultBlockState().setValue(com.axeliscocktails.bar.Orientado.FRENTE, Direction.SOUTH), 3);
        }
        BlockPos est = o.offset(0, 0, 4);
        if (l.getBlockEntity(est) instanceof EstacionBE e) {
            e.vaso = ModRegistry.stack("vaso_alto");
            e.agregar("ron_blanco", 4);
            e.agregar("ron_blanco", 4);
            e.agregar("limon", 3);
            e.agregar("menta", 3);
            e.changed();
        }
        for (int i = 0; i < 6; i++) {
            l.setBlock(o.offset(-2 + i, 0, 2), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
            l.setBlock(o.offset(-2 + i, 1, 2), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
            l.setBlock(o.offset(-2 + i, 2, 2), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
            l.setBlock(o.offset(-2 + i, 1, 3), ModRegistry.ESTANTE.get().defaultBlockState().setValue(com.axeliscocktails.bar.Orientado.FRENTE, Direction.SOUTH), 3);
        }
        l.setBlock(o.offset(0, 2, 3), ModRegistry.LETRERO.get().defaultBlockState().setValue(com.axeliscocktails.bar.Orientado.FRENTE, Direction.SOUTH), 3);
        l.setBlock(o.offset(0, 1, 3), Blocks.AIR.defaultBlockState(), 3);
        l.setBlock(o.offset(0, 2, 3), ModRegistry.LETRERO.get().defaultBlockState().setValue(com.axeliscocktails.bar.Orientado.FRENTE, Direction.SOUTH), 3);
        int j = 0;
        for (Licor li : Licor.values()) {
            if (li.tipo != Licor.Tipo.LICOR) {
                continue;
            }
            int e = j / 3, lugar = j % 3;
            if (e >= 6) {
                break;
            }
            BlockPos ep = o.offset(-2 + e, 1, 3);
            if (ep.equals(o.offset(0, 1, 3))) {
                ep = o.offset(-2 + e, 1, 3);
            }
            if (l.getBlockEntity(ep) instanceof EstanteBE eb) {
                eb.botellas[lugar] = BebidaItem.nueva(li, 3 + j % 3);
                eb.changed();
            }
            j++;
        }
        // en la barra: botellas y bebidas servidas
        String[] encima = {"mojito", "margarita", "pina_colada", "coctel_axelis", "cuba_libre", "tequila_sunrise"};
        for (int i = 0; i < encima.length; i++) {
            BlockPos p = o.offset(-2 + i, 1, 4);
            if (i == 2) {
                continue;
            }
            l.setBlock(p, ModRegistry.PUESTO.get().defaultBlockState(), 3);
            if (l.getBlockEntity(p) instanceof PuestoBE pb) {
                pb.objeto = Calidad.poner(ModRegistry.stack(encima[i]), 5);
                pb.giro = 15 * i;
                pb.changed();
            }
        }
        // taburetes
        for (int i = 0; i < 4; i++) {
            l.setBlock(o.offset(-2 + i + (i > 1 ? 1 : 0), 0, 6), ModRegistry.block(ModRegistry.TABURETES[i]).defaultBlockState(), 3);
        }
        Cocktails.LOGGER.info("AXC_BAR_LISTO {}", o.toShortString());
        s.sendSuccess(() -> Component.literal("bar listo en " + o.toShortString()), true);
        return 1;
    }
}
