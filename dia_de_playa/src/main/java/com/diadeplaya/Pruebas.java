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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * /dia_de_playa prueba (operadores): prueba la cubeta, los castillos, las figuras, el agua y los dibujos con un jugador de mentira y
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
        // una playa de prueba: arena, sin nada encima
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
        f.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 3.5, 180, 30);
        BlockPos a0 = b.below(); // arena donde se hace el castillo
        // 1) cinco paladas buenas llenan la cubeta de arena (cualquier arena, sin mojarla)
        tener(f, Registro.CUBETA.get());
        for (int i = 0; i < 4; i++) {
            Playa.palada(f, a0, false);
        }
        si(f.getMainHandItem().is(Registro.CUBETA.get()), "paladas_aun_no", f.getMainHandItem());
        Playa.palada(f, a0, true);
        si(f.getMainHandItem().is(Registro.CUBETA_ARENA.get()), "cubeta_paladas", f.getMainHandItem());
        // 2) el dibujo de la torre: sale una torre (y la cubeta queda vacía)
        Playa.crear(f, a0, Direction.UP.get3DDataValue(), Direction.SOUTH.get3DDataValue(), Boceto.TORRE.ordinal());
        BlockPos t1 = a0.above();
        si(level.getBlockState(t1).is(Registro.TORRE.get()) && f.getMainHandItem().is(Registro.CUBETA.get()), "torre", level.getBlockState(t1));
        // 3) otra torre sobre la torre: crece (y la de abajo pierde las almenas)
        tener(f, Registro.CUBETA_ARENA.get());
        Playa.crear(f, t1, Direction.UP.get3DDataValue(), Direction.SOUTH.get3DDataValue(), Boceto.TORRE.ordinal());
        BlockState abajo = level.getBlockState(t1), arriba = level.getBlockState(t1.above());
        si(arriba.is(Registro.TORRE.get()) && abajo.getValue(Torre.ARRIBA) && !arriba.getValue(Torre.ARRIBA), "torre_apilada", abajo + " / " + arriba);
        // 4) una muralla junto a la torre: se unen (la muralla hacia la torre y la torre hacia la muralla)
        tener(f, Registro.CUBETA_ARENA.get());
        Playa.crear(f, a0.east(), Direction.UP.get3DDataValue(), Direction.SOUTH.get3DDataValue(), Boceto.MURALLA.ordinal());
        BlockState mu = level.getBlockState(t1.east()), to = level.getBlockState(t1);
        si(mu.is(Registro.MURALLA.get()) && mu.getValue(Muralla.WEST) && to.getValue(Torre.EAST), "muralla_une", mu + " / " + to);
        // 5) el portón junto a la muralla (de frente al sur: va de este a oeste) también se une
        tener(f, Registro.CUBETA_ARENA.get());
        Playa.crear(f, a0.east(2), Direction.UP.get3DDataValue(), Direction.SOUTH.get3DDataValue(), Boceto.PORTON.ordinal());
        BlockState po = level.getBlockState(t1.east(2));
        mu = level.getBlockState(t1.east());
        si(po.is(Registro.PORTON.get()) && mu.getValue(Muralla.EAST), "porton_une", po + " / " + mu);
        // 6) adornos: conchas, y la banderita dibujada en la torre de arriba
        tener(f, Registro.CONCHA.get());
        usar(level, f, t1.above(), Direction.SOUTH);
        tener(f, Registro.CUBETA_ARENA.get());
        Playa.crear(f, t1.above(), Direction.UP.get3DDataValue(), Direction.SOUTH.get3DDataValue(), Boceto.BANDERITA.ordinal());
        BlockState top = level.getBlockState(t1.above());
        si(top.is(Registro.TORRE.get()) && top.getValue(Torre.CONCHAS) && top.getValue(Torre.BANDERA), "adornos", top);
        // 7) la estrella de mar dibujada en la libreta
        BlockPos m0 = b.offset(4, -1, 0);
        tener(f, Registro.CUBETA_ARENA.get());
        Playa.crear(f, m0, Direction.UP.get3DDataValue(), Direction.SOUTH.get3DDataValue(), Boceto.ESTRELLA.ordinal());
        BlockState fig = level.getBlockState(m0.above());
        si(fig.is(Registro.FIGURA.get()) && fig.getValue(Figura.FORMA) == Figura.Forma.ESTRELLA, "figura", fig);
        // 8) una banderita suelta en la arena
        tener(f, Registro.CUBETA_ARENA.get());
        Playa.crear(f, b.offset(6, -1, 0), Direction.UP.get3DDataValue(), Direction.SOUTH.get3DDataValue(), Boceto.BANDERITA.ordinal());
        si(level.getBlockState(b.offset(6, 0, 0)).is(Registro.BANDERITA.get()), "banderita", level.getBlockState(b.offset(6, 0, 0)));
        // 9) pasar por encima de una figura la deshace (agachado no)
        f.setShiftKeyDown(true);
        Figura.pasar(level, m0.above(), f);
        boolean agachado = level.getBlockState(m0.above()).is(Registro.FIGURA.get());
        f.setShiftKeyDown(false);
        f.moveTo(m0.getX() + 0.5, m0.getY() + 1, m0.getZ() + 0.5, 0, 0);
        Figura.pasar(level, m0.above(), f);
        si(agachado && level.getBlockState(m0.above()).isAir(), "pisar_derrumba", "agachado=" + agachado + " " + level.getBlockState(m0.above()));
        f.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 3.5, 180, 30);
        // 10) el agua que llega se lleva la torre
        BlockPos w0 = b.offset(8, -1, 0);
        level.setBlock(w0.above(), Registro.TORRE.get().defaultBlockState(), 3);
        level.setBlock(w0.above().north(), Blocks.WATER.defaultBlockState(), 3);
        // 11) la arena mojada de antes se seca sola
        BlockPos s0 = b.offset(14, -1, 8);
        level.setBlock(s0, Registro.ARENA_MOJADA.get().defaultBlockState(), 3);
        level.getBlockState(s0).randomTick(level, s0, RandomSource.create(7));
        si(level.getBlockState(s0).is(Blocks.SAND), "secar", level.getBlockState(s0));
        Tareas.en(30, () -> si(!level.getBlockState(w0.above()).is(Registro.TORRE.get()), "agua_derrumba", level.getBlockState(w0.above())));
        // 12) dibujar con el palo, pixel por pixel
        // (lejos del agua de arriba, que se va extendiendo por la arena)
        Tareas.en(35, () -> dibujar(level, f, b.offset(16, -1, 6)));
    }

    private static void dibujar(ServerLevel level, ServerPlayer f, BlockPos a) {
        tener(f, Items.STICK);
        f.setShiftKeyDown(false);
        f.moveTo(a.getX() + 1.0, a.getY() + 1, a.getZ() + 3.0, 180, 50);
        int antes = Dibujo.hechos;
        // una raya de 29 pixeles que cruza dos bloques: todos sus pixeles, sin huecos
        int y = a.getY(), ax = a.getX() * 16 + 2, az = a.getZ() * 16 + 5;
        Dibujo.tramo(f, y, ax, az, ax + 28, az + 6);
        int n = Dibujo.hechos - antes;
        boolean dibujada = level.getBlockState(a).is(Registro.ARENA_DIBUJADA.get()) && level.getBlockState(a.east()).is(Registro.ARENA_DIBUJADA.get());
        si(dibujada && n == 29, "dibujo", "pixeles=" + n + " bloques=" + level.getBlockState(a) + "," + level.getBlockState(a.east()));
        // fuera del alcance no dibuja
        int lejos = Dibujo.hechos;
        Dibujo.tramo(f, y, ax + 16 * 20, az, ax + 16 * 20 + 5, az);
        si(Dibujo.hechos == lejos, "dibujo_alcance", "pixeles=" + (Dibujo.hechos - lejos));
        // los pasos borran: algo camina sobre la raya (un soporte de armadura)
        BlockPos c = a.offset(3, 0, 0);
        Dibujo.tramo(f, y, c.getX() * 16, c.getZ() * 16 + 8, c.getX() * 16 + 15, c.getZ() * 16 + 8);
        int antesPaso = Dibujo.cuantos(level, c);
        var cerdo = Plat.create(Plat.tipo("minecraft:armor_stand"), level); // (no un animal: este servidor de prueba no los deja aparecer)
        cerdo.moveTo(c.getX() + 0.1, c.getY() + 1, c.getZ() + 0.5, 0, 0);
        level.addFreshEntity(cerdo);
        // (el servidor de la prueba no tiene jugadores de verdad y a los 15 segundos deja de mover entidades y entidades de bloque: el cerdo
        // se mueve a mano, se le dice que pisa el suelo y el dibujo revisa sus pasos como lo haría en cada tick)
        for (int k = 1; k <= 12; k++) {
            int kk = k;
            Tareas.en(4 + k * 2, () -> {
                cerdo.moveTo(c.getX() + 0.1 + kk * 0.07, c.getY() + 1, c.getZ() + 0.5, 0, 0);
                cerdo.setOnGround(true);
                if (level.getBlockEntity(c) instanceof com.diadeplaya.bloque.DibujoBE be) {
                    com.diadeplaya.bloque.DibujoBE.pasos(level, c, be);
                }
            });
        }
        Tareas.en(32, () -> {
            int despues = Dibujo.cuantos(level, c);
            si(antesPaso > 10 && despues < antesPaso, "dibujo_pisadas", "antes=" + antesPaso + " despues=" + despues + " pisados="
                    + com.diadeplaya.bloque.DibujoBE.pisados + " suelo=" + cerdo.onGround() + " y=" + cerdo.getY() + " encima="
                    + level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(c.above()).inflate(0.25, 0, 0.25)).size()
                    + " vivo=" + cerdo.isAlive() + " en_mundo=" + (level.getEntity(cerdo.getId()) != null));
            cerdo.discard();
            // el agua encima la borra (vuelve a ser arena)
            level.setBlock(a.above(), Blocks.WATER.defaultBlockState(), 3);
            Tareas.en(5, () -> {
                si(level.getBlockState(a).is(Blocks.SAND), "dibujo_agua", level.getBlockState(a));
                level.setBlock(a.above(), Blocks.AIR.defaultBlockState(), 3);
                // agachado con el palo se alisa la arena
                Dibujo.alisar(level, a.east());
                si(level.getBlockState(a.east()).is(Blocks.SAND), "dibujo_alisar", level.getBlockState(a.east()));
                // la cubeta de agua es una ola: deshace castillos y borra dibujos
                BlockPos o = a.offset(-6, 0, 4);
                level.setBlock(o.above(), Registro.TORRE.get().defaultBlockState(), 3);
                Dibujo.marcar(level, o.east().getY(), o.east().getX() * 16 + 5, o.east().getZ() * 16 + 5);
                Playa.ola(level, o.above());
                si(level.getBlockState(o.above()).isAir() && level.getBlockState(o.east()).is(Blocks.SAND), "ola",
                        level.getBlockState(o.above()) + " " + level.getBlockState(o.east()));
                DiaDePlaya.LOGGER.info("PRUEBA_PLAYA fin");
            });
        });
    }

    /** Un corazón dibujado en la arena frente a la posición dada (para las fotos del CI). */
    static void corazon(ServerLevel level, Vec3 desde) {
        BlockPos b = BlockPos.containing(desde.x, desde.y - 0.5, desde.z);
        double cx = b.getX() + 0.5, cz = b.getZ() - 2.5;
        int ax = 0, az = 0;
        for (int i = 0; i <= 64; i++) {
            double t = i / 64.0 * Math.PI * 2;
            // la curva del corazón, de 1.6 bloques de ancho
            double x = 16 * Math.pow(Math.sin(t), 3) / 16.0 * 0.8;
            double z = -(13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) / 16.0 * 0.8;
            int px = (int) Math.floor((cx + x) * 16), pz = (int) Math.floor((cz + z) * 16);
            if (i > 0) {
                Dibujo.linea(level, null, b.getY(), ax, az, px, pz);
            }
            ax = px;
            az = pz;
        }
    }
}
