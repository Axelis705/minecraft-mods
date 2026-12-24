package com.celular.client;

import com.celular.PhoneUse;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/**
 * Cómo se ve en tercera persona quien usa el celular. Lo ven todos porque sale del número de pantalla que lleva el celular en la mano:
 * <ul>
 *     <li>cualquier app: el celular parado delante del pecho, inclinado hacia la cara, y la otra mano tocando la pantalla;</li>
 *     <li>juegos: acostado, agarrado de los dos lados;</li>
 *     <li>cámara: las dos manos arriba, delante de la cara, como tomando una foto;</li>
 *     <li>llamada: el celular en la oreja;</li>
 *     <li>linterna: el brazo estirado hacia donde mira y la espalda del celular (la luz) hacia adelante.</li>
 * </ul>
 * En todas se ve la funda desde afuera.
 * Cada pose se define por hacia dónde apunta el brazo y hacia dónde mira la palma (y por lo tanto la pantalla), y de ahí se sacan los
 * ángulos del brazo. La forma de tener el celular en la mano está en los modelos (models/item/phone3d/base_*.json); las dos cosas se
 * calculan juntas en herramientas/sim/posturas.py (los números de aquí y de allá tienen que ser iguales).
 */
public final class PhonePoses {
    private PhonePoses() {
    }

    //#if MC >= 26.1
    //$$ private static HumanoidModel.ArmPose make(String name, boolean both, java.util.function.BiConsumer<HumanoidModel<?>, HumanoidArm> fn) {
    //$$     return HumanoidModel.ArmPose.create(name, both, both, (model, who, arm) -> fn.accept(model, arm));
    //$$ }
    //#else
    private static HumanoidModel.ArmPose make(String name, boolean both, java.util.function.BiConsumer<HumanoidModel<?>, HumanoidArm> fn) {
        return HumanoidModel.ArmPose.create(name, both, (model, who, arm) -> fn.accept(model, arm));
    }
    //#endif

    /*
     * Las poses se crean AL INICIAR el juego (cuando se registra el celular), nunca después: el juego decide qué hacer con cada pose
     * con una tabla que arma la primera vez que dibuja a alguien, del tamaño de las poses que existen en ese momento. Una pose creada
     * después queda fuera de la tabla y el juego se cae ("Index 10 out of bounds for length 10" en HumanoidModel.poseRightArm) a
     * todos los que ven a un jugador usar el celular. Lo encontró la prueba con el cliente real.
     */
    private static final HumanoidModel.ArmPose TEXT = make("CELULAR_TEXT", true, PhonePoses::texting);
    /** Con algo en la otra mano (o en llamada con linterna): solo la mano del celular. */
    private static final HumanoidModel.ArmPose TEXT_UNA = make("CELULAR_TEXT_UNA", false, PhonePoses::textingOne);
    private static final HumanoidModel.ArmPose GAME = make("CELULAR_GAME", true, PhonePoses::playing);
    private static final HumanoidModel.ArmPose FLASH = make("CELULAR_FLASH", false, PhonePoses::pointing);
    private static final HumanoidModel.ArmPose EAR = make("CELULAR_EAR", false, PhonePoses::atEar);
    private static final HumanoidModel.ArmPose PHOTO = make("CELULAR_PHOTO", true, PhonePoses::takingPhoto);

    /** Solo para asegurarse de que las poses ya existen (lo llama el registro de teclas al iniciar, por si acaso). */
    static void init() {
    }

    // ------------------------------------------------------------------ matemática del brazo

    /**
     * Pone el brazo apuntando a (dx, dy, dz) con la palma hacia (px, py, pz) (en el modelo: y hacia abajo, el frente es -z). El brazo
     * derecho tiene la palma hacia +x con el brazo quieto y el izquierdo hacia -x. Los ángulos son los de ModelPart (orden Z·Y·X).
     */
    static void aim(ModelPart arm, boolean right, float dx, float dy, float dz, float px, float py, float pz) {
        float dl = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dl < 1e-5F) {
            return;
        }
        dx /= dl;
        dy /= dl;
        dz /= dl;
        // la palma, perpendicular al brazo
        float dot = px * dx + py * dy + pz * dz;
        px -= dot * dx;
        py -= dot * dy;
        pz -= dot * dz;
        float pl = (float) Math.sqrt(px * px + py * py + pz * pz);
        if (pl < 1e-4F) {
            px = right ? 1 : -1;
            py = 0;
            pz = 0;
            dot = px * dx;
            px -= dot * dx;
            py -= dot * dy;
            pz -= dot * dz;
            pl = (float) Math.sqrt(px * px + py * py + pz * pz);
            if (pl < 1e-4F) {
                return;
            }
        }
        float s = right ? 1 : -1;
        // columnas de la rotación: x local = palma (con signo), y local = brazo, z = x × y
        float c0x = s * px / pl, c0y = s * py / pl, c0z = s * pz / pl;
        float c2z = c0x * dy - c0y * dx;
        arm.yRot = (float) Math.asin(Math.max(-1F, Math.min(1F, -c0z)));
        arm.xRot = (float) Math.atan2(dz, c2z);
        arm.zRot = (float) Math.atan2(c0y, c0x);
        if (Float.isNaN(arm.xRot) || Float.isNaN(arm.yRot) || Float.isNaN(arm.zRot)) {
            arm.xRot = arm.yRot = arm.zRot = 0;
        }
    }

    private static float time() {
        return (System.currentTimeMillis() % 1_000_000L) / 1000F;
    }

    // ------------------------------------------------------------------ las poses

    /** La mano hacia (x, y, z) del modelo con el jugador parado; agachado, el hombro baja y la mano con él. */
    private static void mano(ModelPart a, boolean right, float x, float y, float z, float px, float py, float pz) {
        aim(a, right, x - a.x, y - 2F, z - a.z, px, py, pz);
    }

    /**
     * Escribiendo: la mano del celular delante del pecho, con el celular parado e inclinado hacia la cara (los demás ven la funda), y la
     * otra mano al lado tocando la pantalla.
     */
    private static void texting(HumanoidModel<?> m, HumanoidArm arm) {
        texting(m, arm, true);
    }

    private static void textingOne(HumanoidModel<?> m, HumanoidArm arm) {
        texting(m, arm, false);
    }

    private static void texting(HumanoidModel<?> m, HumanoidArm arm, boolean dos) {
        float t = time(), in = arm == HumanoidArm.RIGHT ? 1F : -1F;
        float sube = 1.6F * (float) Math.sin(Math.max(-0.7F, Math.min(0.7F, m.head.xRot)) - 0.35F) + (float) Math.sin(t * 1.3) * 0.15F;
        ModelPart a = in > 0 ? m.rightArm : m.leftArm, b = in > 0 ? m.leftArm : m.rightArm;
        mano(a, in > 0, -2.4F * in, 6.6F + sube, -7.8F, in, -0.9F, 0F);
        if (!dos) {
            return;
        }
        // el dedo: toca, espera un poco y vuelve a tocar en otro lado
        float toque = Math.max(0F, (float) Math.sin(t * 7.0)) * Math.max(0F, (float) Math.sin(t * 0.9 + 1) + 0.6F);
        mano(b, in < 0, (1.9F - toque * 0.7F) * in, 5.6F + sube - toque * 0.5F + (float) Math.sin(t * 1.7) * 0.25F, -7.6F, -in, -0.5F, 0F);
    }

    /** Jugando: el celular acostado, agarrado de los dos lados. */
    private static void playing(HumanoidModel<?> m, HumanoidArm arm) {
        float t = time();
        float sube = 1.6F * (float) Math.sin(Math.max(-0.7F, Math.min(0.7F, m.head.xRot)) - 0.35F) + (float) Math.sin(t * 1.1) * 0.15F;
        for (int k = 0; k < 2; k++) {
            boolean right = (arm == HumanoidArm.RIGHT) == (k == 0);
            float in = right ? 1F : -1F, tap = k == 0 ? 0F : Math.max(0F, (float) Math.sin(t * 6.1)) * 0.3F;
            mano(right ? m.rightArm : m.leftArm, right, -3.7F * in, 5F + sube + tap, -8F, in, -0.7F, 0F);
        }
    }

    /** La linterna: el brazo estirado hacia donde mira y el celular parado en la mano, con la espalda (la luz) hacia adelante. */
    private static void pointing(HumanoidModel<?> m, HumanoidArm arm) {
        boolean right = arm == HumanoidArm.RIGHT;
        float in = right ? 1F : -1F;
        float[] d = headRot(0F, 0F, -1F, m.head.xRot, m.head.yRot), p = headRot(0.4F * in, -1F, 0F, m.head.xRot, m.head.yRot);
        aim(right ? m.rightArm : m.leftArm, right, d[0], d[1], d[2], p[0], p[1], p[2]);
    }

    /** Hablando: el celular pegado a la oreja y la mano por fuera, sosteniéndolo. Sigue a la cabeza cuando mira arriba, abajo o a los lados. */
    private static void atEar(HumanoidModel<?> m, HumanoidArm arm) {
        boolean right = arm == HumanoidArm.RIGHT;
        ModelPart a = right ? m.rightArm : m.leftArm;
        float in = right ? 1F : -1F;
        float pitch = Math.max(-0.6F, Math.min(0.6F, m.head.xRot)) * 0.8F + (float) Math.sin(time() * 1.1) * 0.03F;
        float yaw = Math.max(-0.8F, Math.min(0.8F, m.head.yRot));
        float[] t = headRot(-7.3F * in, -6.5F, -3.2F, pitch, yaw);
        float[] p = headRot(in, 0.2F, -0.3F, pitch, yaw);
        mano(a, right, t[0], t[1], t[2], p[0], p[1], p[2]);
    }

    /** Gira un punto del espacio de la cabeza como gira la cabeza (primero hacia arriba/abajo y luego a los lados). */
    private static float[] headRot(float x, float y, float z, float pitch, float yaw) {
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        float y1 = y * cp - z * sp, z1 = y * sp + z * cp;
        float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw);
        return new float[]{x * cy + z1 * sy, y1, -x * sy + z1 * cy};
    }

    /** Las dos manos arriba y el celular parado delante de la cara, como tomando una foto. Sigue a la cabeza. */
    private static void takingPhoto(HumanoidModel<?> m, HumanoidArm arm) {
        float pitch = Math.max(-1F, Math.min(1F, m.head.xRot)), yaw = m.head.yRot;
        if (CameraScreen.selfie()) {
            // selfie: el brazo estirado hacia un lado de la cámara (la cara queda libre) y la otra mano, saludando
            float in = arm == HumanoidArm.RIGHT ? 1F : -1F, t = time();
            mano(in > 0 ? m.rightArm : m.leftArm, in > 0, -11.5F * in, -1.5F, -7.5F, in, -0.6F, 0F);
            mano(in > 0 ? m.leftArm : m.rightArm, in < 0, (10F + (float) Math.sin(t * 5)) * in, -5.5F, -2.5F, -in, 0F, -0.6F);
            return;
        }
        for (int k = 0; k < 2; k++) {
            boolean right = (arm == HumanoidArm.RIGHT) == (k == 0);
            float in = right ? 1F : -1F;
            float[] h = k == 0 ? headRot(-3F * in, -2.4F, -9F, pitch, yaw) : headRot(-2.2F * in, -2.6F, -8.6F, pitch, yaw);
            float[] p = headRot(in, k == 0 ? -0.6F : -0.4F, 0F, pitch, yaw);
            mano(right ? m.rightArm : m.leftArm, right, h[0], h[1] + 2F, h[2], p[0], p[1], p[2]);
        }
    }

    /** Para PhoneItem: la pose según la pantalla que lleva el celular. */
    public static final IClientItemExtensions EXT = new IClientItemExtensions() {
        @Override
        public HumanoidModel.ArmPose getArmPose(LivingEntity who, InteractionHand hand, ItemStack stack) {
            // apagado: la pose normal de tener algo en la mano. NUNCA null: en 26.3 el juego ya no lo acepta y se cerraba en cuanto
            // alguien (tú también, en primera persona) tenía el celular en la mano (lo encontró la prueba con el cliente real)
            boolean ocupada = !(hand == InteractionHand.MAIN_HAND ? who.getOffhandItem() : who.getMainHandItem()).isEmpty();
            return switch (PhoneUse.get(stack)) {
                case PhoneUse.OFF -> HumanoidModel.ArmPose.ITEM;
                case PhoneUse.FLASH -> FLASH;
                case PhoneUse.EAR -> EAR;
                case PhoneUse.CAMERA -> ocupada ? TEXT_UNA : PHOTO;
                case PhoneUse.GAME -> ocupada ? TEXT_UNA : GAME;
                default -> ocupada ? TEXT_UNA : TEXT;
            };
        }
    };
}
