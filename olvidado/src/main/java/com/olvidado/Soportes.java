package com.olvidado;

import com.olvidado.plat.Plat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Rotations;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Soportes de armadura como en Bedrock: se ponen con brazos, y agachado con la mano vacía, clic derecho cambia su pose (13 poses).
 * Agachado con un palo: quita o pone los brazos. Agachado con tijeras: quita o pone la base.
 */
public final class Soportes {
    private record Pose(String id, float[] v) {
    }

    /** cabeza, cuerpo, brazo izquierdo, brazo derecho, pierna izquierda, pierna derecha (x, y, z en grados). */
    private static final Pose[] POSES = {
            new Pose("normal", new float[]{0, 0, 0, 0, 0, 0, -10, 0, -10, -15, 0, 10, -1, 0, -1, 1, 0, 1}),
            new Pose("firme", new float[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}),
            new Pose("solemne", new float[]{15, 0, 0, 0, 0, 2, -30, 15, 15, -60, -20, -10, -1, 0, -1, 1, 0, 1}),
            new Pose("atenea", new float[]{-5, 0, 0, 0, 0, 2, 10, 0, -5, -60, 20, -10, -3, -3, -3, 3, 3, 3}),
            new Pose("blandir", new float[]{-15, 0, 0, 0, 0, -2, 20, 0, -10, -110, 50, 0, 5, -3, -3, -5, 3, 3}),
            new Pose("honor", new float[]{-15, 0, 0, 0, 0, 0, -110, 35, 0, -110, -35, 0, 5, -3, -3, -5, 3, 3}),
            new Pose("entretener", new float[]{-15, 0, 0, 0, 0, 0, -110, -35, 0, -110, 35, 0, 5, -3, -3, -5, 3, 3}),
            new Pose("saludo", new float[]{0, 0, 0, 0, 0, 0, 10, 0, -5, -70, -40, 0, -1, 0, -1, 1, 0, 1}),
            new Pose("estocada", new float[]{16, 20, 0, 0, 0, 0, 4, 8, 237, 246, 0, 89, -14, -18, -16, 8, 20, 4}),
            new Pose("zombi", new float[]{-10, 0, -5, 0, 0, 0, -105, 0, 0, -100, 0, 0, 7, 0, 0, -46, 0, 0}),
            new Pose("cancan_a", new float[]{-5, 18, 0, 0, 22, 0, 8, 0, -114, 0, 84, 111, -111, 55, 0, 0, 23, -13}),
            new Pose("cancan_b", new float[]{-10, -20, 0, 0, -18, 0, 0, 0, -112, 8, 90, 111, 0, 0, 13, -119, -42, 0}),
            new Pose("heroe", new float[]{-4, 67, 0, 0, 8, 0, 16, 32, -8, -99, 63, 0, 0, -75, -8, 4, 63, 8}),
    };

    /** Clics recientes con un soporte en la mano: el soporte que aparezca ahí mismo se pone con brazos. */
    private record Puesto(Level level, BlockPos pos, long tick) {
    }

    private static final List<Puesto> PUESTOS = new ArrayList<>();

    private Soportes() {
    }

    static int poses() {
        return POSES.length;
    }

    /** Clic derecho en un bloque con un soporte de armadura en la mano. */
    static void colocando(Player p, Level level, BlockPos pos) {
        if (!Config.soportesConBrazos || level.isClientSide() || !p.getItemInHand(InteractionHand.MAIN_HAND).is(Items.ARMOR_STAND)
                && !p.getItemInHand(InteractionHand.OFF_HAND).is(Items.ARMOR_STAND)) {
            return;
        }
        PUESTOS.add(new Puesto(level, pos.immutable(), Tareas.ahora()));
        if (PUESTOS.size() > 32) {
            PUESTOS.remove(0);
        }
    }

    /** Apareció una entidad nueva: si es un soporte recién puesto por un jugador, le pone brazos. */
    static void aparecio(Entity e, boolean deDisco) {
        if (deDisco || !(e instanceof ArmorStand st) || e.level().isClientSide() || PUESTOS.isEmpty()) {
            return;
        }
        long ahora = Tareas.ahora();
        PUESTOS.removeIf(x -> ahora - x.tick > 4);
        for (Puesto x : PUESTOS) {
            if (x.level == e.level() && e.blockPosition().distSqr(x.pos) <= 9) {
                st.setShowArms(true);
                return;
            }
        }
    }

    /** Clic derecho en un soporte (en un punto). Devuelve true si lo manejó (entonces no se toma ni se pone nada en él). */
    static boolean clic(Player p, Entity e, InteractionHand hand) {
        if (!(e instanceof ArmorStand st) || hand != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || st.isMarker()) {
            return false;
        }
        var mano = p.getMainHandItem();
        if (mano.isEmpty() && Config.soportesPoses) {
            if (!p.level().isClientSide()) {
                int i = (com.olvidado.plat.Nbt.i(e.getPersistentData(), "olvidado_pose") + 1) % POSES.length;
                e.getPersistentData().putInt("olvidado_pose", i);
                poner(st, i);
                Plat.msg(p, Component.translatable("olvidado.soporte.pose", Component.translatable("olvidado.pose." + POSES[i].id), i + 1,
                        POSES.length).withStyle(ChatFormatting.AQUA), true);
                p.level().playSound(null, st.blockPosition(), SoundEvents.ARMOR_STAND_HIT, SoundSource.PLAYERS, 0.6F, 1.3F);
            }
            return true;
        }
        if (mano.is(Items.STICK) && Config.soportesConBrazos) {
            if (!p.level().isClientSide()) {
                st.setShowArms(!brazos(st));
                p.level().playSound(null, st.blockPosition(), SoundEvents.ARMOR_STAND_PLACE, SoundSource.PLAYERS, 0.6F, 1.2F);
            }
            return true;
        }
        if (mano.is(Items.SHEARS)) {
            if (!p.level().isClientSide()) {
                st.setNoBasePlate(!sinBase(st));
                p.level().playSound(null, st.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.6F, 1.2F);
            }
            return true;
        }
        return false;
    }

    static void poner(ArmorStand st, int i) {
        float[] v = POSES[Math.floorMod(i, POSES.length)].v;
        st.setHeadPose(new Rotations(v[0], v[1], v[2]));
        st.setBodyPose(new Rotations(v[3], v[4], v[5]));
        st.setLeftArmPose(new Rotations(v[6], v[7], v[8]));
        st.setRightArmPose(new Rotations(v[9], v[10], v[11]));
        st.setLeftLegPose(new Rotations(v[12], v[13], v[14]));
        st.setRightLegPose(new Rotations(v[15], v[16], v[17]));
        if (i != 0 && Config.soportesConBrazos) {
            st.setShowArms(true);
        }
    }

    /** ¿Tiene brazos? (en 26.x el método se llama distinto). */
    public static boolean brazos(ArmorStand s) {
        //#if MC >= 26.1
        //$$ return s.showArms();
        //#else
        return s.isShowArms();
        //#endif
    }

    /** ¿Está sin la base de piedra? */
    public static boolean sinBase(ArmorStand s) {
        //#if MC >= 26.1
        //$$ return !s.showBasePlate();
        //#else
        return s.isNoBasePlate();
        //#endif
    }
}
