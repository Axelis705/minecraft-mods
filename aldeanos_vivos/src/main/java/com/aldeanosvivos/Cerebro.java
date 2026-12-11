package com.aldeanosvivos;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.phys.Vec3;

/**
 * Los aldeanos se mueven con su "cerebro" (memorias que leen sus comportamientos): para llevarlos a un lugar se les pone la memoria de
 * "caminar hacia..." y para que miren algo, la de "mirar a...". Sus otros comportamientos pueden cambiarlas, así que se repiten seguido.
 */
final class Cerebro {
    private Cerebro() {
    }

    static void ir(Mob m, BlockPos p, float velocidad, int cerca) {
        m.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(p, velocidad, cerca));
    }

    static void ir(Mob m, Vec3 p, float velocidad, int cerca) {
        m.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(p, velocidad, cerca));
    }

    static void ir(Mob m, Entity e, float velocidad, int cerca) {
        m.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(e, velocidad, cerca));
    }

    static void mirar(Mob m, Vec3 p) {
        m.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(p));
    }

    static void mirar(Mob m, Entity e) {
        m.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(e, true));
    }

    static void quieto(Mob m) {
        m.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        m.getNavigation().stop();
    }

    /** Lo deja libre otra vez (sus comportamientos normales siguen solos). */
    static void soltar(Mob m) {
        m.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        m.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
    }

    /** ¿Ya llegó? (cerca en horizontal y casi a la misma altura). */
    static boolean llego(Entity e, BlockPos p, double radio) {
        double dx = e.getX() - (p.getX() + 0.5), dz = e.getZ() - (p.getZ() + 0.5);
        return dx * dx + dz * dz <= radio * radio && Math.abs(e.getY() - p.getY()) < 1.2;
    }
}
