package com.celular.client;

import com.celular.PhoneItem;
import com.celular.PhoneUse;
import com.celular.net.CelularNet;
import com.celular.plat.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * La linterna y "qué se ve en mi celular": cada cuadro decide qué pantalla mostrar (la app abierta, la linterna o nada) y se la
 * dice al servidor solo cuando cambia. La linterna necesita el celular en la mano; si lo sueltas, se apaga.
 */
public final class Flash {
    /** Linterna encendida. */
    public static boolean on;
    /** Cuándo se prendió (para el parpadeo al prender). */
    static long onAt;
    private static int sent = -1;

    private Flash() {
    }

    /** ¿Tiene un celular en alguna mano? */
    public static boolean inHand(Minecraft mc) {
        return mc.player != null && (mc.player.getMainHandItem().getItem() instanceof PhoneItem
                || mc.player.getOffhandItem().getItem() instanceof PhoneItem);
    }

    public static void toggle() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (!on && !inHand(mc)) {
            com.celular.plat.Plat.msg(mc.player, Component.translatable("celular.flash.need_hand"), true);
            return;
        }
        on = !on;
        if (on) {
            onAt = System.currentTimeMillis();
        }
        ClientHooks.play(on ? com.celular.CelularReg.FLASH_ON.get() : com.celular.CelularReg.FLASH_OFF.get(), 1.0F, 0.5F);
    }

    /** La pantalla que debe verse ahora en mi celular. */
    private static int screen(Minecraft mc) {
        Object sc = ClientHooks.screen();
        if (sc instanceof PhoneScreen ps) {
            return ps.useScreen();
        }
        if (sc instanceof CameraScreen) {
            return PhoneUse.CAMERA;
        }
        int st = ClientHooks.call.state;
        if (st == CelularNet.CallState.ACTIVE || st == CelularNet.CallState.DIALING) {
            return PhoneUse.EAR;                           // hablando por teléfono: el celular a la oreja
        }
        return on ? PhoneUse.FLASH : PhoneUse.OFF;
    }

    static void frame(Minecraft mc) {
        if (mc.player == null || mc.getConnection() == null) {
            return;
        }
        ClientHooks.putAwayIfClosed();
        if (on && !inHand(mc) && !(ClientHooks.screen() instanceof PhoneScreen)) {
            on = false;                                    // soltó el celular (o lo cambió de mano a la barra)
            ClientHooks.play(com.celular.CelularReg.FLASH_OFF.get(), 1.0F, 0.5F);
            com.celular.plat.Plat.msg(mc.player, Component.translatable("celular.flash.off_msg"), true);
        }
        beams(mc);
        int want = screen(mc);
        if (sent == -1 && !Prefs.shareLocation) {
            // recién entró al mundo: el servidor no sabe que no quiere compartir su ubicación
            Net.toServer(new com.celular.net.AppNet.Req(com.celular.net.AppNet.Req.SHARE, null, 0, ""));
        }
        if (want != sent) {
            sent = want;
            Net.toServer(new CelularNet.UseScreen(want));
        }
    }

    private static long beamAt;
    private static final java.util.Random RND = new java.util.Random();

    /** El haz de la linterna se ve: motitas de luz flotando delante de quien alumbra (de cualquier jugador cerca). */
    private static void beams(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now - beamAt < 70 || mc.isPaused()) {
            return;
        }
        beamAt = now;
        for (net.minecraft.world.entity.player.Player p : mc.level.players()) {
            boolean lit = PhoneUse.get(p.getMainHandItem()) == PhoneUse.FLASH || PhoneUse.get(p.getOffhandItem()) == PhoneUse.FLASH;
            if (!lit || p.distanceToSqr(mc.player) > 48 * 48) {
                continue;
            }
            if (p == mc.player && (mc.options.getCameraType().isFirstPerson()
                    || mc.options.getCameraType() == net.minecraft.client.CameraType.THIRD_PERSON_FRONT)) {
                continue;               // la mía en primera persona (o viéndome de frente): las chispas tapaban la vista
            }
            net.minecraft.world.phys.Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
            double d = 1.2 + RND.nextDouble() * 9.0;
            double spread = 0.08 * d;
            double x = eye.x + look.x * d + (RND.nextDouble() - 0.5) * spread;
            double y = eye.y - 0.2 + look.y * d + (RND.nextDouble() - 0.5) * spread;
            double z = eye.z + look.z * d + (RND.nextDouble() - 0.5) * spread;
            mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD, x, y, z, 0.0, 0.002, 0.0);
        }
    }

    static void reset() {
        on = false;
        sent = -1;
    }

    // ------------------------------------------------------------------ cómo se ve en primera persona

    private static final net.minecraft.resources.ResourceLocation DARK = com.celular.plat.Ids.mod("textures/gui/flash_dark.png");
    private static final net.minecraft.resources.ResourceLocation GLOW = com.celular.plat.Ids.mod("textures/gui/flash_glow.png");

    /**
     * De noche (o bajo tierra) con la linterna prendida en primera persona: las orillas de la pantalla se oscurecen y el centro tiene
     * un brillo cálido, como un haz de luz. Al prender parpadea un poquito.
     */
    static void hud(com.celular.plat.client.G g, Minecraft mc, int sw, int sh) {
        boolean want = on && mc.player != null && mc.level != null && mc.options.getCameraType().isFirstPerson() && ClientHooks.screen() == null;
        float dark = 0;
        if (want) {
            net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(mc.player.getEyePosition());
            // (el "oscurecimiento del cielo" del cliente no se actualiza solo: se calcula con la hora, como lo hace el juego)
            long tod = Math.floorMod(WeatherApp.dayTime(mc.level), 24000L);
            double c = Math.cos(((tod / 24000.0) - 0.25) * 2 * Math.PI);
            double day = 0.5 + 2 * Math.max(-0.25, Math.min(0.25, c));
            int skyDark = (int) ((1 - day) * 11);
            int sky = mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, bp) - skyDark;
            dark = Math.max(0F, Math.min(1F, (10 - sky) / 7F));
        }
        float k = Anim.ease("linterna:hud", dark, 7F);
        long t = System.currentTimeMillis() - onAt;
        if (want && t < 320) {
            // parpadeo al prender: luz, nada, luz
            k *= t < 70 ? 0.9F : t < 140 ? 0.25F : t < 200 ? 1F : 0.85F;
        }
        if (k < 0.02F) {
            return;
        }
        int size = (int) (Math.max(sw, sh * 1.78F) * 1.3F);
        sway(mc, sw, sh);
        int x = sw / 2 - size / 2 + Math.round(swayX), y = sh / 2 - size / 2 + Math.round(swayY);
        int a = (int) (k * 0.6F * 255);
        g.blitTint(DARK, x, y, size, size, 0, 0, 128, 128, 128, 128, a << 24 | 0xFFFFFF);
        if (y > 0) {
            g.fill(0, 0, sw, y, a << 24);
            g.fill(0, y + size, sw, sh, a << 24);
        }
        if (x > 0) {
            g.fill(0, 0, x, sh, a << 24);
            g.fill(x + size, 0, sw, sh, a << 24);
        }
        int gs = (int) (size * 0.55F);
        int ga = (int) (k * 0.13F * 255);
        g.blitTint(GLOW, sw / 2 - gs / 2 + Math.round(swayX * 1.2F), sh / 2 - gs / 2 + Math.round(swayY * 1.2F), gs, gs, 0, 0, 128, 128,
                128, 128, ga << 24 | 0xFFFFFF);
    }

    private static float lastYaw = Float.NaN, lastPitch, swayX, swayY;
    private static long swayAt;

    /**
     * El haz se queda un poquito atrás cuando giras la cabeza y vuelve solo (como una linterna en la mano). Se mide cuánto giró la
     * vista desde el cuadro anterior.
     */
    private static void sway(Minecraft mc, int sw, int sh) {
        long now = System.nanoTime();
        // si no se dibujó por un rato (con una pantalla abierta, el chat...) se empieza de cero: si no, el giro de ese rato daría un salto
        boolean gap = swayAt == 0 || now - swayAt > 150_000_000L;
        float dt = gap ? 0 : Math.min(0.1F, (now - swayAt) / 1e9F);
        swayAt = now;
        if (gap) {
            swayX = swayY = 0;
        }
        float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
        if (Float.isNaN(lastYaw) || dt == 0) {
            lastYaw = yaw;
            lastPitch = pitch;
            return;
        }
        float dy = net.minecraft.util.Mth.wrapDegrees(yaw - lastYaw), dp = pitch - lastPitch;
        lastYaw = yaw;
        lastPitch = pitch;
        float px = sw / 90F;                       // píxeles por grado (más o menos)
        swayX = Math.max(-sw * 0.07F, Math.min(sw * 0.07F, swayX - dy * px * 0.35F));
        swayY = Math.max(-sh * 0.07F, Math.min(sh * 0.07F, swayY - dp * px * 0.35F));
        float back = (float) Math.exp(-7 * dt);    // vuelve al centro
        swayX *= back;
        swayY *= back;
    }
}
