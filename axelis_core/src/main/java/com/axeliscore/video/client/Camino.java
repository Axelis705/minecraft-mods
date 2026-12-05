//#if MC < 1.20.5
package com.axeliscore.video.client;

import com.axeliscore.AxelisCore;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * (Cliente; para grabar, 1.20.1) El camino de un personaje de las tomas: lo busca el mismo buscador de rutas de los mobs de Minecraft
 * (rodea paredes, sube escaleras y losas, pasa por puertas de madera abriéndolas), con un "maniquí" que nunca entra al mundo. A
 * diferencia de un mob, una persona no se sube a los muebles: solo brinca escalones de tierra, arena, nieve o piedra; la mesa, el
 * barril o la caja los rodea.
 */
final class Camino {
    private Camino() {
    }

    private static Zombie maniqui;
    private static GroundPathNavigation nav;

    /** Los puntos por donde pasar (centros de bloque, a la altura de los pies) hasta {@code destino}; null si no se pudo. */
    static List<Vec3> buscar(Entity quien, Vec3 destino) {
        Level l = Minecraft.getInstance().level;
        if (l == null || quien == null) {
            return null;
        }
        try {
            if (maniqui == null || maniqui.level() != l) {
                maniqui = new Zombie(EntityType.ZOMBIE, l);
                nav = new GroundPathNavigation(maniqui, l) {
                    @Override
                    protected PathFinder createPathFinder(int max) {
                        this.nodeEvaluator = new SinTrepar();
                        this.nodeEvaluator.setCanPassDoors(true);
                        return new PathFinder(this.nodeEvaluator, max);
                    }
                };
                nav.setCanOpenDoors(true);
                nav.setCanPassDoors(true);
            }
            maniqui.moveTo(quien.getX(), quien.getY(), quien.getZ(), quien.getYRot(), 0F);
            maniqui.setOnGround(true);
            Path p = nav.createPath(BlockPos.containing(destino), 0);
            if (p == null || p.getNodeCount() == 0) {
                return null;
            }
            List<Vec3> out = new ArrayList<>();
            for (int i = 0; i < p.getNodeCount(); i++) {
                Node n = p.getNode(i);
                out.add(new Vec3(n.x + 0.5, n.y, n.z + 0.5));
            }
            // el último punto: el lugar exacto que se pidió (si el camino llega)
            if (p.canReach()) {
                out.set(out.size() - 1, destino);
            }
            return out;
        } catch (RuntimeException e) {
            AxelisCore.LOGGER.warn("AXCORE_GRABAR no se pudo buscar el camino: {}", e.toString());
            return null;
        }
    }

    /** El buscador de rutas de los mobs, pero sin subirse a los muebles (como una persona). */
    private static final class SinTrepar extends WalkNodeEvaluator {
        @Override
        public int getNeighbors(Node[] out, Node n) {
            int k = super.getNeighbors(out, n);
            int j = 0;
            for (int i = 0; i < k; i++) {
                Node m = out[i];
                if (m.y > n.y && !sePuedeSubir(this.level, new BlockPos(m.x, m.y - 1, m.z))) {
                    continue;
                }
                out[j++] = m;
            }
            return j;
        }
    }

    /** ¿Se puede subir caminando (o brincando, como jugador) a pararse encima de este bloque? */
    static boolean sePuedeSubir(BlockGetter l, BlockPos debajo) {
        BlockState st = l.getBlockState(debajo);
        double alto = altura(l, debajo, st);
        if (alto <= 0.6 || st.getBlock() instanceof StairBlock) {
            // un escalón que se sube caminando (losa, capa de nieve, escalera)
            return true;
        }
        // el terreno sí se brinca; los muebles (mesas, barriles, cajas, tablones...) se rodean
        return st.is(BlockTags.DIRT) || st.is(BlockTags.SAND) || st.is(BlockTags.SNOW) || st.is(BlockTags.BASE_STONE_OVERWORLD);
    }

    /** ¿Para pararse en ese punto del camino hay que brincar? (un bloque entero abajo, no una escalera ni una losa) */
    static boolean hayQueSaltar(Level l, Vec3 punto) {
        BlockPos debajo = BlockPos.containing(punto.x, punto.y - 0.5, punto.z);
        BlockState st = l.getBlockState(debajo);
        return altura(l, debajo, st) > 0.6 && !(st.getBlock() instanceof StairBlock);
    }

    private static double altura(BlockGetter l, BlockPos p, BlockState st) {
        VoxelShape s = st.getCollisionShape(l, p);
        return s.isEmpty() ? 0 : s.max(Direction.Axis.Y);
    }

    /** ¿Hay una puerta de madera cerrada en ese lugar (a la altura de los pies o de la cabeza)? Devuelve dónde (la mitad de abajo). */
    static BlockPos puertaCerrada(Level l, Vec3 punto) {
        BlockPos b = BlockPos.containing(punto.x, punto.y + 0.2, punto.z);
        for (BlockPos q : new BlockPos[]{b, b.above()}) {
            BlockState st = l.getBlockState(q);
            if (st.getBlock() instanceof DoorBlock && DoorBlock.isWoodenDoor(st) && !st.getValue(DoorBlock.OPEN)) {
                return st.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? q.below() : q;
            }
        }
        return null;
    }
}
//#endif
