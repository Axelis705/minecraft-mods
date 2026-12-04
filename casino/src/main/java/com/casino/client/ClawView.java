package com.casino.client;

import com.casino.Casino;
import com.casino.arcade.ArcadeBE;
import com.casino.arcade.ClawBE;
import com.casino.arcade.HoopBE;
import com.casino.game.ClawRules;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.client.event.ViewportEvent;
//#if MC >= 26.1
//$$ import net.minecraft.client.renderer.entity.state.AvatarRenderState;
//$$ import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
//$$ import net.minecraftforge.client.event.RenderLivingEvent;
//#elif MC >= 1.21.2
//$$ import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
//$$ import net.minecraft.client.renderer.entity.state.PlayerRenderState;
//$$ import net.minecraftforge.client.event.RenderLivingEvent;
//#else
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RenderPlayerEvent;
//#endif

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * La máquina de garra "en persona": al jugar, tu personaje camina hasta el mueble, la cámara sale de tu cabeza y se pone detrás de tu
 * hombro (y se acerca cuando baja la garra); tu mano derecha agarra la palanca y la mueve con el ratón, y la izquierda aprieta el
 * botón. Los brazos se ven igual para los que miran (salen de lo que la máquina manda a todos).
 * <p>
 * Medidas en coordenadas de la máquina (como el renderizador): x a la derecha del jugador, z hacia el jugador, y desde el piso.
 */
@Mod.EventBusSubscriber(modid = Casino.MODID, value = Dist.CLIENT)
public final class ClawView {
    /** La palanca y el botón sobre la repisa de controles. */
    public static final float SHELF = 0.93F;
    public static final float STICK_X = 0.20F, STICK_Z = 0.53F, STICK_LEN = 0.085F, STICK_TILT = 0.035F;
    public static final float BUTTON_X = -0.20F, BUTTON_Z = 0.55F, BUTTON_R = 0.034F, BUTTON_H = 0.028F;
    /** Dónde se para el jugador (frente a la máquina). */
    public static final float STAND_Z = 0.92F;

    private static BlockPos pos;
    /** 0 nada, 1 jugando, 2 la cámara vuelve a tu cabeza. */
    private static int stage;
    private static Vec3 cam, look;
    private static long last;
    private static CameraType prev;
    private static int walk;

    private ClawView() {
    }

    // ------------------------------------------------------------------ medidas

    /** De coordenadas de la máquina a coordenadas del mundo (igual que el renderizador). */
    public static Vec3 world(ArcadeBE be, double lx, double ly, double lz) {
        Vector3f v = new Quaternionf().rotationY((float) Math.toRadians(-be.facing().toYRot())).transform(new Vector3f((float) lx, (float) ly, (float) lz));
        BlockPos b = be.getBlockPos();
        return new Vec3(b.getX() + 0.5 + v.x, b.getY() + v.y, b.getZ() + 0.5 + v.z);
    }

    /** Arriba de la bolita de la palanca (donde va la mano). */
    public static Vec3 stickTop(ClawBE c, float pt) {
        float tx = c.tiltX(pt) * STICK_TILT, tz = c.tiltZ(pt) * STICK_TILT;
        return world(c, STICK_X + tx, SHELF + STICK_LEN + 0.03, STICK_Z + tz);
    }

    /** Sobre el botón (más abajo cuando se aprieta). */
    public static Vec3 buttonTop(ClawBE c, float pt) {
        return world(c, BUTTON_X, SHELF + BUTTON_H + 0.035 - c.press(pt) * 0.03, BUTTON_Z);
    }

    /** La máquina que está jugando este jugador (o null). */
    public static ClawBE clawOf(Player p) {
        for (ClawBE c : ClawBE.CLIENT) {
            if (!c.isRemoved() && c.getLevel() == p.level() && c.phase() != ClawBE.IDLE && p.getUUID().equals(c.owner())) {
                return c;
            }
        }
        return null;
    }

    /** La máquina "en persona" (garra o canasta) que está jugando este jugador (o null). */
    public static ArcadeBE seatOf(Player p) {
        ClawBE c = clawOf(p);
        if (c != null) {
            return c;
        }
        for (HoopBE h : HoopBE.CLIENT) {
            if (!h.isRemoved() && h.getLevel() == p.level() && h.phase() == HoopBE.PLAY && p.getUUID().equals(h.owner())) {
                return h;
            }
        }
        return null;
    }

    /** ¿Sigue jugando alguien en esta máquina? */
    private static boolean active(ArcadeBE b) {
        if (b == null || b.isRemoved()) {
            return false;
        }
        return b instanceof ClawBE || b instanceof HoopBE h && h.phase() == HoopBE.PLAY;
    }

    /** Dónde va la mano derecha o la izquierda (en el mundo). */
    private static Vec3 handTarget(ArcadeBE b, boolean right, float pt) {
        if (b instanceof ClawBE c) {
            return right ? stickTop(c, pt) : buttonTop(c, pt);
        }
        float[] h = ((HoopBE) b).hand(right, pt);
        return world(b, h[0], h[1], h[2]);
    }

    // ------------------------------------------------------------------ empezar y terminar (los llama la pantalla de la garra)

    public static void begin(BlockPos p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (stage == 0) {
            prev = mc.options.getCameraType();
            cam = mc.player.getEyePosition().subtract(mc.player.getViewVector(1).scale(0.6));
            look = mc.player.getEyePosition().add(mc.player.getViewVector(1).scale(3));
        }
        pos = p;
        stage = 1;
        walk = 0;
        last = System.nanoTime();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (!hidGui) {
            hidGui = true;
            guiWas = hud(true);   // sin la barra de abajo: no tapa tus manos
        }
    }

    /** Esconde o muestra la barra de abajo (el HUD); devuelve cómo estaba. */
    private static boolean hud(boolean hidden) {
        Minecraft mc = Minecraft.getInstance();
        //#if MC >= 26.3
        //$$ boolean was = mc.gui.hud.isHidden();
        //$$ try {
        //$$     net.minecraftforge.fml.util.ObfuscationReflectionHelper.setPrivateValue(net.minecraft.client.gui.Hud.class, mc.gui.hud, hidden, "isHidden");
        //$$ } catch (Exception ex) {
        //$$     Casino.LOGGER.debug("No se pudo ocultar el HUD", ex);
        //$$ }
        //$$ return was;
        //#elif MC >= 26.1
        //$$ return false;
        //#else
        boolean was = mc.options.hideGui;
        mc.options.hideGui = hidden;
        return was;
        //#endif
    }

    private static boolean hidGui, guiWas;

    /** ¿Estás viendo la máquina en primera persona (tu cabeza no se dibuja para ti)? */
    public static boolean firstPerson(Player p) {
        return stage != 0 && testCam == null && p == Minecraft.getInstance().player;
    }

    /** Para la prueba automática: la cámara en un lugar fijo mirando a otro (null = normal), para ver al personaje desde fuera. */
    private static Vec3 testCam, testLook;

    static void testCamera(Vec3 at, Vec3 lookAt) {
        testCam = at;
        testLook = lookAt;
    }

    public static void end() {
        if (stage == 1) {
            stage = 2;
        }
    }

    private static void finish() {
        Minecraft mc = Minecraft.getInstance();
        stage = 0;
        cam = null;
        if (prev != null && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
            mc.options.setCameraType(prev);
        }
        prev = null;
        if (hidGui) {
            hidGui = false;
            hud(guiWas);
        }
    }

    /** Cada tick mientras juegas: caminar hasta la máquina, quedarse ahí y mirar la garra. */
    public static void tick(ArcadeBE c) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || c == null) {
            return;
        }
        Vec3 spot = world(c, 0, 0, STAND_Z);
        double dx = spot.x - p.getX(), dz = spot.z - p.getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        float body = c.facing().getOpposite().toYRot();
        float yaw, pitch;
        if (d > 0.05 && walk < 50) {
            walk++;
            double sp = Math.min(0.17, d * 0.55 + 0.02);
            p.setDeltaMovement(dx / d * sp, p.getDeltaMovement().y, dz / d * sp);
            yaw = d > 0.35 ? (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90F : body;
            pitch = 10;
        } else {
            walk = 50;
            p.setDeltaMovement(0, p.getDeltaMovement().y, 0);
            if (d > 0.02 && d < 0.4) {
                p.setPos(spot.x, p.getY(), spot.z);
            }
            // mirar la garra (o el aro)
            Vec3 claw;
            if (c instanceof ClawBE cl) {
                float h = ClawRules.drop(cl.phase(), (int) cl.phaseTime(0));
                claw = world(c, cl.x, 1.65 - h * 0.58, cl.z);
            } else {
                float[] l = ((HoopBE) c).look(0);
                claw = world(c, l[0], l[1], l[2]);
            }
            Vec3 eye = p.getEyePosition();
            double lx = claw.x - eye.x, ly = claw.y - eye.y, lz = claw.z - eye.z;
            yaw = (float) (Math.atan2(lz, lx) * 180 / Math.PI) - 90F;
            pitch = (float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180 / Math.PI);
            yaw = body + Mth.clamp(Mth.wrapDegrees(yaw - body), -45, 45);
        }
        float ny = p.getYRot() + Mth.wrapDegrees(yaw - p.getYRot()) * 0.35F;
        float np = p.getXRot() + (Mth.clamp(pitch, -30, 60) - p.getXRot()) * 0.35F;
        p.setYRot(ny);
        p.setXRot(np);
        p.setYHeadRot(ny);
        if (d < 0.35) {
            p.yBodyRot = p.yBodyRot + Mth.wrapDegrees(body - p.yBodyRot) * 0.4F;
        }
    }

    // ------------------------------------------------------------------ cámara

    private static Method setPos;
    private static boolean searched;

    /** La cámara de Minecraft no deja mover su posición desde afuera: se busca su método protegido "poner posición (Vec3)". */
    private static boolean place(Camera c, Vec3 v) {
        if (!searched) {
            searched = true;
            for (Method m : Camera.class.getDeclaredMethods()) {
                if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == Vec3.class && m.getReturnType() == void.class
                        && !Modifier.isStatic(m.getModifiers())) {
                    try {
                        m.setAccessible(true);
                        setPos = m;
                    } catch (RuntimeException ex) {
                        setPos = null;
                    }
                    break;
                }
            }
        }
        if (setPos == null) {
            return false;
        }
        try {
            setPos.invoke(c, v);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            setPos = null;
            return false;
        }
    }

    private static float smooth(float k, float dt) {
        return 1 - (float) Math.exp(-k * dt);
    }

    /** Calcula dónde va la cámara en este cuadro; devuelve {x, y, z, yaw, pitch} o null si no hay que tocarla. */
    static double[] frame(float pt) {
        if (stage == 0) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || cam == null) {
            stage = 0;
            return null;
        }
        long now = System.nanoTime();
        float dt = Math.min(0.1F, (now - last) / 1e9F);
        last = now;
        Vec3 eye = p.getEyePosition(pt);
        Vec3 tCam, tLook;
        float k;
        ArcadeBE be = pos != null && mc.level.getBlockEntity(pos) instanceof ArcadeBE b ? b : null;
        if (stage == 1 && be instanceof HoopBE h && !h.isRemoved()) {
            // canasta: desde tus ojos, mirando al aro; abajo se ven tus manos con el balón
            Vec3 ahead = world(h, 0, 0, -0.10).subtract(world(h, 0, 0, 0));
            tCam = eye.add(ahead).add(0, 0.05, 0);
            k = 9F;
            float[] l = h.look(pt);
            tLook = world(h, l[0], l[1], l[2]);
        } else if (stage == 1 && be instanceof ClawBE c && !c.isRemoved()) {
            int ph = c.phase();
            float t = c.phaseTime(pt);
            float cx = c.px + (c.x - c.px) * pt, cz = c.pz + (c.z - c.pz) * pt;
            int ti = (int) t;
            float drop = ClawRules.drop(ph, ti) + (ClawRules.drop(ph, ti + 1) - ClawRules.drop(ph, ti)) * (t - ti);
            float headY = 1.65F - drop * 0.58F;
            // primera persona: desde tus ojos (un poquito al frente, tu cabeza no se dibuja para ti); abajo se ven tus brazos en la
            // palanca y el botón. Tus ojos siguen a la garra.
            // un poquito al frente de tu cara: el torso y los hombros quedan detrás; se ven tus antebrazos y manos
            Vec3 ahead = world(c, 0, 0, -0.17).subtract(world(c, 0, 0, 0));
            tCam = eye.add(ahead).add(0, 0.05, 0);
            k = 9F;
            if (ph == ClawBE.DOWN && t < 9) {
                // primero ves cómo tu mano aprieta el botón
                tLook = world(c, (cx + BUTTON_X) * 0.5, 0.98, (cz + BUTTON_Z) * 0.5);
            } else if (ph == ClawBE.DOWN || ph == ClawBE.GRAB || ph == ClawBE.UP) {
                tLook = world(c, cx, headY - 0.12, cz);
            } else if (ph == ClawBE.CARRY || ph == ClawBE.RELEASE) {
                tLook = world(c, (cx + ClawRules.CHUTE_X) / 2, 1.05, (cz + ClawRules.CHUTE_Z) / 2);
            } else {
                // un poco hacia abajo: se ven la palanca, el botón y tus manos, y todo el foso
                tLook = world(c, cx * 0.5, 0.98, cz * 0.5 + 0.28);
            }
        } else {
            stage = 2;
            tCam = eye;
            tLook = eye.add(p.getViewVector(pt).scale(4));
            k = 7F;
        }
        float a = smooth(k, dt);
        cam = cam.add(tCam.subtract(cam).scale(a));
        look = look.add(tLook.subtract(look).scale(smooth(stage == 1 ? 3.5F : k * 1.4F, dt)));
        if (stage == 2 && cam.distanceTo(eye) < 0.12) {
            finish();
            return null;
        }
        double lx = look.x - cam.x, ly = look.y - cam.y, lz = look.z - cam.z;
        double yaw = Math.atan2(lz, lx) * 180 / Math.PI - 90;
        double pitch = -Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180 / Math.PI;
        return new double[]{cam.x, cam.y, cam.z, yaw, pitch};
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        if (testCam != null && place(e.getCamera(), testCam)) {
            double lx = testLook.x - testCam.x, ly = testLook.y - testCam.y, lz = testLook.z - testCam.z;
            e.setYaw((float) (Math.atan2(lz, lx) * 180 / Math.PI - 90));
            e.setPitch((float) (-Math.atan2(ly, Math.sqrt(lx * lx + lz * lz)) * 180 / Math.PI));
            return;
        }
        double[] f = frame((float) e.getPartialTick());
        if (f == null) {
            return;
        }
        if (place(e.getCamera(), new Vec3(f[0], f[1], f[2]))) {
            e.setYaw((float) f[3]);
            e.setPitch((float) f[4]);
        }
    }

    // ------------------------------------------------------------------ brazos del que juega

    private static HumanoidModel.ArmPose pose;

    /** Hay que crear la pose antes de dibujar a cualquier jugador (Minecraft arma su tabla de poses la primera vez). */
    public static void initPose() {
        if (pose == null) {
            //#if MC >= 26.1
            //$$ pose = HumanoidModel.ArmPose.create("CASINO_CLAW", false, true, ClawView::arm);
            //#else
            pose = HumanoidModel.ArmPose.create("CASINO_CLAW", false, ClawView::arm);
            //#endif
        }
    }

    private static HumanoidModel.ArmPose pose() {
        initPose();
        return pose;
    }

    /**
     * Pone un brazo apuntando a la palanca (derecho) o al botón (izquierdo). (ex, ey, ez) y body: dónde se dibuja el jugador y hacia
     * dónde mira su cuerpo en este cuadro; age: sus ticks de vida (con fracción); scale: su tamaño.
     */
    private static void poseArm(HumanoidModel<?> m, ArcadeBE c, boolean right, double ex, double ey, double ez, float body, float age, float pt,
                                float scale) {
        ModelPart part = right ? m.rightArm : m.leftArm;
        Vec3 target = handTarget(c, right, pt);
        // qué tan cerca está de su lugar (mientras camina, los brazos se mueven normal)
        Vec3 spot = world(c, 0, 0, STAND_Z);
        double away = Math.sqrt((spot.x - ex) * (spot.x - ex) + (spot.z - ez) * (spot.z - ez));
        float w = (float) Mth.clamp(1 - (away - 0.12) / 0.35, 0, 1);
        if (w <= 0) {
            return;
        }
        // del mundo al modelo: el renderizador gira el cuerpo (180 - giro), voltea x e y, escala 0.9375 y baja 1.501
        double k = 0.9375 * (scale > 0 ? scale : 1);
        double th = Math.toRadians(-(180 - body));
        double wx = target.x - ex, wy = target.y - ey, wz = target.z - ez;
        double qx = wx * Math.cos(th) + wz * Math.sin(th);
        double qz = -wx * Math.sin(th) + wz * Math.cos(th);
        double mx = -qx / k, my = -wy / k + 1.501, mz = qz / k;
        // hombro (el centro del brazo está un pixel más afuera que su eje)
        double sx = (right ? -6 : 6) / 16.0, sy = 2 / 16.0;
        double dx = mx - sx, dy = my - sy, dz = mz;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4) {
            return;
        }
        dx /= len;
        dy /= len;
        dz /= len;
        float xr = (float) Math.asin(Mth.clamp(dz, -1, 1));
        float zr = (float) Math.atan2(-dx, dy);
        // después de esto Minecraft mece un poquito los brazos: se descuenta para que la mano no se despegue
        float s = right ? 1 : -1;
        xr -= s * Mth.sin(age * 0.067F) * 0.05F;
        zr -= s * (Mth.cos(age * 0.09F) * 0.05F + 0.05F);
        part.xRot = Mth.lerp(w, part.xRot, xr);
        part.yRot = Mth.lerp(w, part.yRot, 0);
        part.zRot = Mth.lerp(w, part.zRot, zr);
    }

    //#if MC >= 1.21.2
    //$$ /** Jugadores que se están dibujando en la máquina (por número de entidad): el modelo se pone después, con su "estado". */
    //$$ private static final java.util.Map<Integer, ArcadeBE> POSED = new java.util.HashMap<>();
    //$$
    //$$ @SubscribeEvent
    //$$ public static void onLiving(RenderLivingEvent.Pre<?, ?, ?> e) {
    //#if MC >= 26.1
    //$$     if (!(e.getState() instanceof AvatarRenderState s)) {
    //#else
    //$$     if (!(e.getState() instanceof PlayerRenderState s)) {
    //#endif
    //$$         return;
    //$$     }
    //$$     var level = Minecraft.getInstance().level;
    //$$     ArcadeBE c = level != null && level.getEntity(s.id) instanceof Player p ? seatOf(p) : null;
    //$$     if (c == null) {
    //$$         POSED.remove(s.id);
    //$$         return;
    //$$     }
    //$$     POSED.put(s.id, c);
    //$$     s.rightArmPose = pose();
    //$$     s.leftArmPose = pose();
    //$$     // con las manos en la palanca y el botón no se dibuja lo que tiene en la mano
    //#if MC >= 26.1
    //$$     s.rightHandItemState.clear();
    //$$     s.leftHandItemState.clear();
    //#else
    //$$     s.rightHandItem.clear();
    //$$     s.leftHandItem.clear();
    //#endif
    //$$ }
    //$$
    //$$ private static void arm(HumanoidModel<? extends HumanoidRenderState> m, HumanoidRenderState st, HumanoidArm side) {
    //#if MC >= 26.1
    //$$     if (!(st instanceof AvatarRenderState s)) {
    //#else
    //$$     if (!(st instanceof PlayerRenderState s)) {
    //#endif
    //$$         return;
    //$$     }
    //$$     ArcadeBE c = POSED.get(s.id);
    //$$     if (c == null || c.isRemoved()) {
    //$$         return;
    //$$     }
    //$$     float pt = s.ageInTicks - (float) Math.floor(s.ageInTicks);
    //$$     // los dos brazos a la vez: según la versión, Minecraft puede pedir la pose propia para uno solo de ellos
    //$$     poseArm(m, c, true, s.x, s.y, s.z, s.bodyRot, s.ageInTicks, pt, s.scale);
    //$$     poseArm(m, c, false, s.x, s.y, s.z, s.bodyRot, s.ageInTicks, pt, s.scale);
    //$$     var me = Minecraft.getInstance().player;
    //$$     if (me != null && me.getId() == s.id && firstPerson(me)) {
    //$$         // la cámara está en tus ojos: tu cabeza (y lo que lleva) no se dibuja; el modelo vuelve a su tamaño en el siguiente cuadro
    //$$         m.head.xScale = 0;
    //$$         m.head.yScale = 0;
    //$$         m.head.zScale = 0;
    //$$         m.hat.xScale = 0;
    //$$         m.hat.yScale = 0;
    //$$         m.hat.zScale = 0;
    //$$     }
    //$$ }
    //#else
    private static ArcadeBE current;
    private static Player currentPlayer;
    private static float currentPt;
    private static ItemStack hiddenMain = ItemStack.EMPTY, hiddenOff = ItemStack.EMPTY;
    private static Player hiddenFrom;

    @SubscribeEvent
    public static void onPlayer(RenderPlayerEvent.Pre e) {
        restore();
        Player p = e.getEntity();
        ArcadeBE c = seatOf(p);
        current = c;
        currentPlayer = p;
        currentPt = e.getPartialTick();
        if (c != null) {
            HumanoidModel<?> m = e.getRenderer().getModel();
            m.rightArmPose = pose();
            m.leftArmPose = pose();
            // con las manos en la palanca y el botón no se dibuja lo que tiene en la mano (se devuelve al terminar de dibujarlo)
            var inv = p.getInventory();
            hiddenFrom = p;
            hiddenMain = inv.items.get(inv.selected);
            hiddenOff = inv.offhand.get(0);
            inv.items.set(inv.selected, ItemStack.EMPTY);
            inv.offhand.set(0, ItemStack.EMPTY);
            if (firstPerson(p)) {
                // la cámara está en tus ojos: tu cabeza no se dibuja (se devuelve al terminar)
                headless = m;
                hatWas = m.hat.visible;
                m.head.visible = false;
                m.hat.visible = false;
            }
        }
    }

    private static HumanoidModel<?> headless;
    private static boolean hatWas;

    @SubscribeEvent
    public static void onPlayerDone(RenderPlayerEvent.Post e) {
        restore();
    }

    /** Devuelve a la mano lo que se escondió para dibujar al jugador (y su cabeza). */
    private static void restore() {
        if (headless != null) {
            headless.head.visible = true;
            headless.hat.visible = hatWas;
            headless = null;
        }
        if (hiddenFrom != null) {
            var inv = hiddenFrom.getInventory();
            if (inv.items.get(inv.selected).isEmpty()) {
                inv.items.set(inv.selected, hiddenMain);
            }
            if (inv.offhand.get(0).isEmpty()) {
                inv.offhand.set(0, hiddenOff);
            }
            hiddenFrom = null;
            hiddenMain = ItemStack.EMPTY;
            hiddenOff = ItemStack.EMPTY;
        }
    }

    private static void arm(HumanoidModel<?> m, LivingEntity e, HumanoidArm side) {
        ArcadeBE c = current;
        if (c == null || e != currentPlayer) {
            return;
        }
        float pt = currentPt;
        double ex = Mth.lerp(pt, e.xo, e.getX()), ey = Mth.lerp(pt, e.yo, e.getY()), ez = Mth.lerp(pt, e.zo, e.getZ());
        poseArm(m, c, side == HumanoidArm.RIGHT, ex, ey, ez, Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot), e.tickCount + pt, pt, 1F);
    }
    //#endif
}
