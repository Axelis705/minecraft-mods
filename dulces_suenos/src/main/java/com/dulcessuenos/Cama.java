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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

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

    static final String TAG = "dulces_suenos_cama";

    /** Las piezas de la cama revuelta (también las de la versión anterior del mod, que eran una sola entidad de objeto). */
    static List<Entity> sabanas(ServerLevel level, BlockPos cabeza) {
        return level.getEntities((Entity) null, caja(level, cabeza), e -> com.dulcessuenos.plat.Tipos.etiquetas(e).contains(TAG));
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

    /**
     * Una pieza de la cama revuelta: un bloque de lana encogido y girado (entidad de bloque, la ven todos sin nada extra). {@code u} va de
     * la cabecera (-1) a los pies (+1), {@code v} de lado a lado; los tamaños son ancho (de lado a lado), alto y largo.
     */
    private record Pieza(boolean blanca, double u, double v, double alto, double ancho, double grueso, double largo, float giro, float inclina,
                         float ladea) {
    }

    /** La cama revuelta: sábana blanca a la vista, el edredón (del color de la cama) hecho bola hacia los pies y la almohada chueca. */
    static final List<Pieza> PIEZAS = List.of(
            new Pieza(true, 0, 0, 0.004, 0.97, 0.02, 1.95, 0, 0, 0),             // la sábana (tapa la cobija de la cama)
            new Pieza(false, 0.62, 0.02, 0.02, 0.96, 0.17, 0.58, 4, 7, 0),       // el edredón doblado a los pies
            new Pieza(false, 0.22, 0.10, 0.03, 0.80, 0.22, 0.42, 14, -9, 6),     // un bulto
            new Pieza(false, 0.42, -0.36, 0.02, 0.36, 0.13, 0.80, -18, 0, 38),   // la orilla que se cae por un lado
            new Pieza(false, -0.08, 0.24, 0.02, 0.42, 0.10, 0.26, 32, 0, -8),    // un pliegue suelto
            new Pieza(true, -0.70, 0.12, 0.03, 0.62, 0.15, 0.34, 17, 0, 9));     // la almohada, chueca

    public static void revolver(ServerLevel level, BlockPos pos) {
        BlockPos c = cabecera(level, pos);
        if (c == null || !sabanas(level, c).isEmpty()) {
            return;
        }
        BlockState st = level.getBlockState(c);
        Direction f = st.getValue(BedBlock.FACING);
        String lana = "minecraft:" + ((BedBlock) st.getBlock()).getColor().getName() + "_wool";
        // u: de la cabecera a los pies; v: de lado a lado
        Vec3 u = new Vec3(-f.getStepX(), 0, -f.getStepZ());
        double phi = Math.atan2(u.x, u.z);
        Vec3 v = new Vec3(Math.cos(phi), 0, -Math.sin(phi));
        Vec3 centro = Vec3.atBottomCenterOf(c).add(u.scale(0.5)).add(0, 9 / 16.0, 0);
        var srv = level.getServer();
        for (Pieza p : PIEZAS) {
            // giro total: el de la cama (alrededor de Y), luego inclinar (alrededor del ancho) y ladear (alrededor del largo)
            Quaternionf q = new Quaternionf().rotateY((float) phi + (float) Math.toRadians(p.giro))
                    .rotateX((float) Math.toRadians(p.inclina)).rotateZ((float) Math.toRadians(p.ladea));
            Vector3f esc = new Vector3f((float) p.ancho, (float) p.grueso, (float) p.largo);
            Vec3 pc = centro.add(u.scale(p.u)).add(v.scale(p.v)).add(0, p.alto + p.grueso / 2, 0);
            // la entidad dibuja el bloque de (0,0,0) a (1,1,1): se mueve para que quede centrado en pc
            Vector3f medio = q.transform(new Vector3f(esc).mul(0.5F));
            // (la entidad va a la altura del colchón: si quedara justo en el piso del bloque, la caja que busca las piezas no la vería)
            Vec3 base = Vec3.atBottomCenterOf(c).add(0, 0.5, 0);
            float tx = (float) (pc.x - base.x) - medio.x, ty = (float) (pc.y - base.y) - medio.y, tz = (float) (pc.z - base.z) - medio.z;
            String bloque = p.blanca ? "minecraft:white_wool" : lana;
            String cmd = String.format(java.util.Locale.ROOT, "summon minecraft:block_display %.4f %.4f %.4f {block_state:{Name:\"%s\",id:\"%s\"},"
                            + "transformation:{translation:[%.4ff,%.4ff,%.4ff],left_rotation:[%.5ff,%.5ff,%.5ff,%.5ff],scale:[%.4ff,%.4ff,%.4ff],"
                            + "right_rotation:[0f,0f,0f,1f]},Tags:[\"%s\"]}",
                    base.x, base.y, base.z, bloque, bloque, tx, ty, tz, q.x, q.y, q.z, q.w, esc.x, esc.y, esc.z, TAG);
            srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withLevel(level).withSuppressedOutput(), cmd);
        }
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
