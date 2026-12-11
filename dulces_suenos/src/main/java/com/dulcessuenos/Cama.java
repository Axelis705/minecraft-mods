package com.dulcessuenos;

import com.dulcessuenos.plat.Plat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * La cama revuelta: al despertar después de dormir, las sábanas quedan hechas bola sobre la cama. Agachado y con la mano vacía, clic
 * derecho en la cama la tiende: te sientes bien descansado (un rato más rápido y más ágil para picar). Las sábanas son una entidad de
 * Minecraft (item_display) con el modelo del mod, así todos los jugadores las ven sin nada extra y se guardan con el mundo.
 */
public final class Cama {
    private Cama() {
    }

    /** La cabecera de una cama (cualquiera de sus dos partes), o null si no es cama. */
    static BlockPos cabecera(ServerLevel level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (!(st.getBlock() instanceof BedBlock)) {
            return null;
        }
        return st.getValue(BedBlock.PART) == BedPart.HEAD ? pos : pos.relative(st.getValue(BedBlock.FACING));
    }

    /** La caja que cubre las dos partes de la cama (para buscar sus sábanas). */
    static AABB caja(ServerLevel level, BlockPos cabeza) {
        Direction f = level.getBlockState(cabeza).getValue(BedBlock.FACING);
        BlockPos pie = cabeza.relative(f.getOpposite());
        return new AABB(Math.min(cabeza.getX(), pie.getX()), cabeza.getY(), Math.min(cabeza.getZ(), pie.getZ()),
                Math.max(cabeza.getX(), pie.getX()) + 1, cabeza.getY() + 1.5, Math.max(cabeza.getZ(), pie.getZ()) + 1);
    }

    static List<Entity> sabanas(ServerLevel level, BlockPos cabeza) {
        return level.getEntities((Entity) null, caja(level, cabeza), e -> e.getType() == EntityType.ITEM_DISPLAY);
    }

    public static boolean revuelta(ServerLevel level, BlockPos pos) {
        BlockPos c = cabecera(level, pos);
        return c != null && !sabanas(level, c).isEmpty();
    }

    /** Se despertó después de dormir: la cama queda revuelta. */
    static void desperto(Player p) {
        if (!(p.level() instanceof ServerLevel level) || !Config.camaRevuelta || !p.isSleepingLongEnough()) {
            return;
        }
        p.getSleepingPos().ifPresent(pos -> revolver(level, pos));
    }

    public static void revolver(ServerLevel level, BlockPos pos) {
        BlockPos c = cabecera(level, pos);
        if (c == null || !sabanas(level, c).isEmpty()) {
            return;
        }
        Direction f = level.getBlockState(c).getValue(BedBlock.FACING);
        Vec3 centro = Vec3.atBottomCenterOf(c).add(-f.getStepX() * 0.5, 0, -f.getStepZ() * 0.5);
        float yaw = f.toYRot();
        //#if MC >= 1.20.5
        //$$ String cosa = "{id:\"dulces_suenos:sabanas\",count:1}";
        //#else
        String cosa = "{id:\"dulces_suenos:sabanas\",Count:1b}";
        //#endif
        String cmd = String.format(java.util.Locale.ROOT, "summon minecraft:item_display %.3f %.4f %.3f {item:%s,Rotation:[%.1ff,0f],Tags:[\"dulces_suenos_cama\"]}",
                centro.x, c.getY() + 1.0625, centro.z, cosa, yaw);
        var srv = level.getServer();
        srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withLevel(level).withSuppressedOutput(), cmd);
    }

    /** Agachado, mano vacía, clic derecho en la cama revuelta: la tiende. Devuelve true si la tendió. */
    static boolean tender(Player p, BlockPos pos) {
        if (!(p.level() instanceof ServerLevel level) || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()) {
            return false;
        }
        BlockPos c = cabecera(level, pos);
        if (c == null) {
            return false;
        }
        List<Entity> s = sabanas(level, c);
        if (s.isEmpty()) {
            return false;
        }
        s.forEach(Entity::discard);
        Plat.efecto(p, "minecraft:speed", 20 * 90, 0);
        Plat.efecto(p, "minecraft:haste", 20 * 90, 0);
        level.playSound(null, c, Registro.TENDER.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        Vec3 m = Vec3.atBottomCenterOf(c).add(0, 0.7, 0);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, m.x, m.y, m.z, 12, 0.6, 0.2, 0.6, 0.0);
        Plat.msg(p, Component.translatable("dulces_suenos.cama.tendida").withStyle(ChatFormatting.GREEN), true);
        return true;
    }

    /** Si rompen la cama, sus sábanas se van con ella. */
    static void rota(ServerLevel level, BlockPos pos) {
        BlockPos c = cabecera(level, pos);
        if (c != null) {
            sabanas(level, c).forEach(Entity::discard);
        }
    }
}
