package com.diadeplaya;

import com.diadeplaya.bloque.Figura;
import com.diadeplaya.bloque.Muralla;
import com.diadeplaya.bloque.Torre;
import com.diadeplaya.plat.JugadorPrueba;
import com.diadeplaya.plat.Plat;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * /dia_de_playa prueba (operadores): prueba la cubeta, los castillos, los moldes, el agua y los dibujos con un jugador de mentira y
 * escribe "PRUEBA_PLAYA ..." en el registro (el CI lo revisa con ci_commands.txt).
 * /dia_de_playa corazon: dibuja un corazón en la arena delante de quien lo pide (para las fotos).
 */
public final class Pruebas {
    private Pruebas() {
    }

    static void registrar(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(DiaDePlaya.MODID).requires(Plat::isOp)
                .then(Commands.literal("prueba").executes(c -> {
                    correr(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()));
                    return 1;
                }))
                .then(Commands.literal("corazon").executes(c -> {
                    corazon(c.getSource().getLevel(), c.getSource().getPosition());
                    return 1;
                })));
    }

    private static void si(boolean b, String que, Object detalle) {
        if (b) {
            DiaDePlaya.LOGGER.info("PRUEBA_PLAYA {} ok", que);
        } else {
            DiaDePlaya.LOGGER.info("PRUEBA_PLAYA_FALLO {} {}", que, detalle);
        }
    }

    private static void usar(ServerLevel level, ServerPlayer f, BlockPos pos, Direction cara) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(cara.getStepX() * 0.5, cara.getStepY() * 0.5, cara.getStepZ() * 0.5),
                cara, pos, false);
        f.gameMode.useItemOn(f, level, f.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static void tener(ServerPlayer f, Item it) {
        f.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(it));
    }

    private static void mirar(ServerPlayer f, Vec3 ojo, Vec3 punto) {
        double dx = punto.x - ojo.x, dy = punto.y - ojo.y, dz = punto.z - ojo.z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        f.moveTo(ojo.x, ojo.y - f.getEyeHeight(), ojo.z, yaw, pitch);
        f.setYHeadRot(yaw);
    }

    /**
     * En 26.x ya no hay chunks de aparición siempre cargados: sin jugadores, lo que se pone ahí se descarga enseguida. Así que primero se
     * carga la zona de la prueba a la fuerza y se espera un segundo.
     */
    static void correr(ServerLevel level, BlockPos sp) {
        var s = level.getServer();
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withLevel(level).withSuppressedOutput(),
                String.format(java.util.Locale.ROOT, "forceload add %d %d %d %d", sp.getX() - 16, sp.getZ() - 16, sp.getX() + 48, sp.getZ() + 48));
        Tareas.en(20, () -> correrYa(level, sp));
    }

    static void correrYa(ServerLevel level, BlockPos sp) {
        int x0 = sp.getX() + 6, z0 = sp.getZ() + 6;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
        BlockPos b = new BlockPos(x0, y, z0);
        ServerPlayer f = JugadorPrueba.de(level);
        DiaDePlaya.LOGGER.info("PRUEBA_PLAYA inicio en {}", b);
        // una playa de prueba: arena seca, sin nada encima
        for (int dx = -2; dx < 24; dx++) {
            for (int dz = -2; dz < 12; dz++) {
                level.setBlock(b.offset(dx, -1, dz), Blocks.SAND.defaultBlockState(), 2);
                level.setBlock(b.offset(dx, -2, dz), Blocks.STONE.defaultBlockState(), 2);
                for (int dy = 0; dy < 6; dy++) {
                    level.setBlock(b.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        f.setShiftKeyDown(false);
        BlockPos a0 = b.below(); // arena donde se hace el castillo
        // 1) la cubeta con agua moja la arena (y la de al lado)
        tener(f, Registro.CUBETA_AGUA.get());
        usar(level, f, a0, Direction.UP);
        si(level.getBlockState(a0).is(Registro.ARENA_MOJADA.get()) && level.getBlockState(a0.east()).is(Registro.ARENA_MOJADA.get())
                && f.getMainHandItem().is(Registro.CUBETA.get()), "cubeta_mojar", level.getBlockState(a0) + " " + f.getMainHandItem());
        // 2) la cubeta vacía se llena con arena mojada
        usar(level, f, a0, Direction.UP);
        si(f.getMainHandItem().is(Registro.CUBETA_ARENA.get()), "cubeta_llenar", f.getMainHandItem());
        // 3) con arena seca no se puede
        BlockPos seca = b.offset(8, -1, 8);
        tener(f, Registro.CUBETA.get());
        usar(level, f, seca, Direction.UP);
        si(f.getMainHandItem().is(Registro.CUBETA.get()), "arena_seca", f.getMainHandItem());
        // 4) voltear: sale una torre
        tener(f, Registro.CUBETA_ARENA.get());
        usar(level, f, a0, Direction.UP);
        BlockPos t1 = a0.above();
        si(level.getBlockState(t1).is(Registro.TORRE.get()) && f.getMainHandItem().is(Registro.CUBETA.get()), "torre", level.getBlockState(t1));
        // 5) otra encima: la torre crece (y la de abajo pierde las almenas)
        tener(f, Registro.CUBETA_ARENA.get());
        usar(level, f, t1, Direction.UP);
        BlockState abajo = level.getBlockState(t1), arriba = level.getBlockState(t1.above());
        si(arriba.is(Registro.TORRE.get()) && abajo.getValue(Torre.ARRIBA) && !arriba.getValue(Torre.ARRIBA), "torre_apilada", abajo + " / " + arriba);
        // 6) agachado, en el costado de la torre: muralla unida a la torre
        tener(f, Registro.CUBETA_ARENA.get());
        f.setShiftKeyDown(true);
        usar(level, f, t1, Direction.EAST);
        f.setShiftKeyDown(false);
        BlockState mu = level.getBlockState(t1.east());
        si(mu.is(Registro.MURALLA.get()) && mu.getValue(Muralla.WEST), "muralla_une", mu);
        // 7) adornos: conchas en la torre y banderita en la de arriba
        tener(f, Registro.CONCHA.get());
        usar(level, f, t1.above(), Direction.SOUTH);
        tener(f, Items.PAPER);
        usar(level, f, t1.above(), Direction.SOUTH);
        BlockState top = level.getBlockState(t1.above());
        si(top.is(Registro.TORRE.get()) && top.getValue(Torre.CONCHAS) && top.getValue(Torre.BANDERA), "adornos", top);
        // 8) un molde sobre arena mojada deja su figura
        BlockPos m0 = b.offset(4, -1, 0);
        Arena.mojar(level, m0);
        tener(f, Registro.MOLDE_ESTRELLA.get());
        usar(level, f, m0, Direction.UP);
        BlockState fig = level.getBlockState(m0.above());
        si(fig.is(Registro.FIGURA.get()) && fig.getValue(Figura.FORMA) == Figura.Forma.ESTRELLA && f.getMainHandItem().is(Registro.MOLDE_ESTRELLA.get()),
                "molde", fig);
        // 9) pisar un castillo lo derrumba
        Registro.FIGURA.get().stepOn(level, m0.above(), fig, f);
        si(level.getBlockState(m0.above()).isAir(), "pisar_derrumba", level.getBlockState(m0.above()));
        // 10) el agua que llega se lleva la torre
        BlockPos w0 = b.offset(8, -1, 0);
        Arena.mojar(level, w0);
        level.setBlock(w0.above(), Registro.TORRE.get().defaultBlockState(), 3);
        level.setBlock(w0.above().north(), Blocks.WATER.defaultBlockState(), 3);
        // 11) la arena mojada sola se seca (sin agua cerca)
        BlockPos s0 = b.offset(14, -1, 8);
        level.setBlock(s0, Registro.ARENA_MOJADA.get().defaultBlockState(), 3);
        RandomSource r = RandomSource.create(7);
        for (int i = 0; i < 40 && level.getBlockState(s0).is(Registro.ARENA_MOJADA.get()); i++) {
            level.getBlockState(s0).randomTick(level, s0, r);
        }
        si(level.getBlockState(s0).is(Blocks.SAND), "secar", level.getBlockState(s0));
        Tareas.en(30, () -> si(!level.getBlockState(w0.above()).is(Registro.TORRE.get()), "agua_derrumba", level.getBlockState(w0.above())));
        // 12) dibujar con el palo: la mirada recorre una raya sobre la arena
        Tareas.en(35, () -> dibujar(level, f, b.offset(14, -1, 0)));
    }

    private static void dibujar(ServerLevel level, ServerPlayer f, BlockPos a) {
        tener(f, Items.STICK);
        f.setShiftKeyDown(false);
        Vec3 ojo = new Vec3(a.getX() + 1.0, a.getY() + 2.6, a.getZ() + 3.2);
        int antes = Dibujo.hechos;
        for (int i = 0; i <= 16; i++) {
            double t = i / 16.0;
            Vec3 punto = new Vec3(a.getX() + 0.1 + 1.8 * t, a.getY() + 1.0, a.getZ() + 0.5 + 0.4 * Math.sin(t * Math.PI * 2));
            mirar(f, ojo, punto);
            Dibujo.probar(f);
        }
        Dibujo.soltar(f);
        AABB zona = new AABB(a.above()).inflate(2.5, 0.3, 2.5);
        int n = Dibujo.cuantas(level, zona);
        si(n >= 8 && Dibujo.hechos - antes == n, "dibujo", "rayas=" + n + " hechas=" + (Dibujo.hechos - antes));
        // el agua borra lo que toca
        BlockPos celda = a.above().east();
        int enCelda = Dibujo.cuantas(level, new AABB(celda));
        level.setBlock(celda, Blocks.WATER.defaultBlockState(), 3);
        Tareas.en(45, () -> {
            int quedan = Dibujo.cuantas(level, new AABB(celda));
            si(enCelda > 0 && quedan == 0, "dibujo_agua", "antes=" + enCelda + " quedan=" + quedan);
            level.setBlock(celda, Blocks.AIR.defaultBlockState(), 3);
            // agachado con el palo se alisa la arena
            Dibujo.alisar(level, a);
            Dibujo.alisar(level, a.east(2));
            int resto = Dibujo.cuantas(level, zona);
            si(resto == 0, "dibujo_alisar", "quedan=" + resto);
            DiaDePlaya.LOGGER.info("PRUEBA_PLAYA fin");
        });
    }

    /** Un corazón dibujado en la arena frente a la posición dada (para las fotos del CI). */
    static void corazon(ServerLevel level, Vec3 desde) {
        BlockPos b = BlockPos.containing(desde.x, desde.y - 0.5, desde.z);
        double cx = b.getX() + 0.5, cz = b.getZ() - 2.5;
        Vec3 ant = null;
        for (int i = 0; i <= 48; i++) {
            double t = i / 48.0 * Math.PI * 2;
            // la curva del corazón, de 1.6 bloques de ancho
            double x = 16 * Math.pow(Math.sin(t), 3) / 16.0 * 0.8;
            double z = -(13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) / 16.0 * 0.8;
            Vec3 p = new Vec3(cx + x, b.getY() + 1.0, cz + z);
            BlockPos celda = new BlockPos((int) Math.floor(p.x), b.getY(), (int) Math.floor(p.z));
            if (ant != null) {
                Dibujo.tramo(level, ant, p, celda);
            }
            ant = p;
        }
    }
}
