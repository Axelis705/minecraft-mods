package com.cajitamusical.client;

import com.axeliscore.plat.Reloj;
import com.cajitamusical.CajitaBE;
import com.cajitamusical.CajitaBlock;
import com.cajitamusical.CajitaMusical;
import com.cajitamusical.Regalo;
import com.cajitamusical.Tiempos;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Map;

/** El lado del cliente: sigue a cada cajita abierta, cambia la hora y el clima (solo a la vista) y dibuja todo. */
@Mod.EventBusSubscriber(modid = CajitaMusical.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class Cliente {
    private Cliente() {
    }

    static final Map<BlockPos, Cuento> CUENTOS = new HashMap<>();
    /** (Videos) El cuento que lleva el guion, en vez de la cajita de verdad. */
    static Cuento guion;
    static boolean sinMelodia;
    private static ClientLevel nivel;
    private static long reloj;
    private static Sonidos.Melodia melodia;

    @SubscribeEvent
    public static void pintores(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(CajitaMusical.ILUSION.get(), Escena.Pintor::new);
        e.registerBlockEntityRenderer(CajitaMusical.CAJITA_BE.get(), c -> new Caja());
    }

    @SubscribeEvent
    public static void colores(RegisterColorHandlersEvent.Block e) {
        // el pasto de la ilusión: un verde tierno que varía un poquito, con manchones más dorados
        e.register((s, l, p, i) -> {
            double n = p == null ? 0 : 0.5 + 0.5 * Math.sin(p.getX() * 0.23 + 1.1) * Math.cos(p.getZ() * 0.21) + 0.12 * Math.sin(p.getX() * 1.7 + p.getZ() * 2.3);
            int r = (int) (158 + 40 * n), g = (int) (208 + 10 * n), b = (int) (112 - 4 * n);
            return r << 16 | g << 8 | b;
        }, CajitaMusical.PASTO.get(), CajitaMusical.HIERBA.get());
    }

    @SubscribeEvent
    public static void listo(FMLClientSetupEvent e) {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.RenderTickEvent x) -> {
            if (x.phase == TickEvent.Phase.START) {
                cuadro(x.renderTickTime);
            }
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, Cliente::cielo);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Cliente::mundo);
        e.enqueueWork(TomasCajita::registrar);
    }

    // ------------------------------------------------------------------ el tiempo

    private static void cuadro(float pt) {
        Minecraft mc = Minecraft.getInstance();
        long n = Reloj.nanos();
        float dt = Mth.clamp((n - reloj) / 1e9F, 0, 0.25F);
        reloj = n;
        if (mc.level != nivel) {
            CUENTOS.clear();
            nivel = mc.level;
            guion = null;
            horaDe = Long.MIN_VALUE;
        }
        if (nivel == null || mc.player == null) {
            return;
        }
        if (guion != null) {
            if (horaDe == Long.MIN_VALUE) {
                horaDe = Math.floorDiv(nivel.getDayTime(), 24000L) * 24000L + 8200;
            }
            lluviaDe = 1;           // en los videos empieza nublado y nevando
            guion.actualizar();
            guion.recuerdos.actualizar(dt);
            ambiente(guion);
            return;
        }
        // las cajitas cargadas
        for (CajitaBE b : CajitaBE.EN_CLIENTE) {
            if (b.getLevel() != nivel || b.isRemoved()) {
                continue;
            }
            Cuento c = CUENTOS.get(b.getBlockPos());
            float va = b.abre < 0 ? -1 : (nivel.getGameTime() - b.abre + pt) / 20F;
            if (c == null || c.f != b.getBlockState().getValue(CajitaBlock.FRENTE)) {
                if (va < 0 || b.cierra >= 0) {
                    continue;
                }
                Regalo.cargar();
                Imagenes.olvidar();
                c = new Cuento(nivel, b.getBlockPos(), b.getBlockState().getValue(CajitaBlock.FRENTE));
                CUENTOS.put(b.getBlockPos().immutable(), c);
            }
            seguir(c, b, va, dt, pt);
        }
        var it = CUENTOS.values().iterator();
        Cuento uno = null;
        while (it.hasNext()) {
            Cuento c = it.next();
            // la rompieron o quedó muy lejos: todo vuelve
            if (!(nivel.getBlockEntity(c.caja) instanceof CajitaBE)) {
                c.deshacer();
                it.remove();
                continue;
            }
            c.actualizar();
            c.recuerdos.actualizar(dt);
            if (c.t < 0) {
                it.remove();
                continue;
            }
            if (uno == null || c.centro.distanceToSqr(mc.player.position()) < uno.centro.distanceToSqr(mc.player.position())) {
                uno = c;
            }
        }
        ambiente(uno);
        if (uno != null && !sinMelodia && (melodia == null || !mc.getSoundManager().isActive(melodia)) && uno.calor() > 0.02F && uno.cierre < 0) {
            melodia = new Sonidos.Melodia(uno);
            mc.getSoundManager().play(melodia);
        }
    }

    /** El reloj de aquí corre solo y se va acercando poquito a poco al del servidor: así nada da brincos. */
    private static void seguir(Cuento c, CajitaBE b, float va, float dt, float pt) {
        float antes = c.t;
        c.t = c.t < 0 || Math.abs(va - c.t) > 1.2F ? va : c.t + dt + (va - c.t - dt) * Math.min(1, dt * 1.5F);
        float d = antes < 0 ? 0 : c.t - antes;
        c.avance = antes < 0 ? b.avance : c.avance + (b.avance - c.avance) * Math.min(1, dt * 3);
        for (int i = 0; i < 3; i++) {
            c.hito[i] = b.hitos[i] < 0 ? -1 : c.hito[i] < 0 ? Math.max(0, (nivel.getGameTime() - b.hitos[i] + pt) / 20F) : c.hito[i] + d;
        }
        c.fin = b.fin < 0 ? -1 : c.fin < 0 ? Math.max(0, (nivel.getGameTime() - b.fin + pt) / 20F) : c.fin + d;
        c.cierre = b.cierra < 0 ? -1 : c.cierre < 0 ? 0.0001F : c.cierre + d;
    }

    // ------------------------------------------------------------------ la hora y el clima, solo a la vista

    private static long horaDe = Long.MIN_VALUE;
    private static float lluviaDe, lluvia;

    private static void ambiente(Cuento c) {
        if (guion != null && c != null && c.t < 0) {
            nivel.setDayTime(horaDe);
            nivel.setRainLevel(1);
            nivel.setThunderLevel(0);
            return;
        }
        if (c == null || c.t < 0) {
            if (horaDe != Long.MIN_VALUE) {
                // se acabó: la hora y el clima, como estaban
                nivel.setDayTime(horaDe);
                nivel.setRainLevel(lluviaDe);
                horaDe = Long.MIN_VALUE;
            }
            return;
        }
        if (horaDe == Long.MIN_VALUE) {
            horaDe = nivel.getDayTime();
            lluviaDe = nivel.getRainLevel(1);
        }
        long dia = Math.floorDiv(horaDe, 24000L) * 24000L, h = horaDe - dia, tarde = 11250;
        if (h > 20000) {
            h -= 24000;
        }
        float k = c.color(), n = c.noche();
        long va = Math.round(Mth.lerp((double) n, Mth.lerp((double) k, h, tarde), 16400));
        nivel.setDayTime(dia + va);
        lluvia = lluviaDe * (1 - Tiempos.suave(0, 0.8F, k));
        nivel.setRainLevel(lluvia);
        nivel.setThunderLevel(0);
    }

    // ------------------------------------------------------------------ dibujar

    private static Iterable<Cuento> vivos() {
        return guion != null ? java.util.List.of(guion) : CUENTOS.values();
    }

    private static void cielo(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || nivel == null) {
            return;
        }
        for (Cuento c : vivos()) {
            if (c.t >= 0) {
                var cam = e.getCamera();
                Efectos.cielo(c, e.getPoseStack(), Minecraft.getInstance().renderBuffers().bufferSource(), new Vec3(cam.getLeftVector()).scale(-1), new Vec3(cam.getUpVector()));
                return;
            }
        }
    }

    private static float guardada = -1;

    private static void mundo(RenderLevelStageEvent e) {
        var s = e.getStage();
        if (nivel == null || s != RenderLevelStageEvent.Stage.AFTER_ENTITIES && s != RenderLevelStageEvent.Stage.AFTER_PARTICLES && (s != RenderLevelStageEvent.Stage.AFTER_WEATHER || guardada < 0)) {
            return;
        }
        if (s == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            nivel.setRainLevel(guardada);
            guardada = -1;
            return;
        }
        if (s == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            guardada = nivel.getRainLevel(1);
        }
        MultiBufferSource.BufferSource buf = Minecraft.getInstance().renderBuffers().bufferSource();
        PoseStack ps = e.getPoseStack();
        var ca = e.getCamera();
        Vec3 cam = ca.getPosition(), der = new Vec3(ca.getLeftVector()).scale(-1), arr = new Vec3(ca.getUpVector());
        for (Cuento c : vivos()) {
            if (s == RenderLevelStageEvent.Stage.AFTER_PARTICLES && guardada > 0) {
                // la nieve del juego (cruces grandes) se cambia por copos finos mientras dura la cajita
                float mia = guion != null ? 1 : c.t < 0 ? 0 : Tiempos.suave(0.2F, 2, c.t);
                if (mia > 0) {
                    ps.pushPose();
                    ps.translate(-cam.x, -cam.y, -cam.z);
                    Efectos.nieve(c, ps, buf, cam, der, arr, mia * guardada);
                    ps.popPose();
                    nivel.setRainLevel(guardada * (1 - mia));
                }
            }
            if (c.t < 0) {
                continue;
            }
            if (s == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
                Escena.piezas(c, ps, buf, cam);
                Escena.faroles(c, ps, buf, cam);
                ps.pushPose();
                ps.translate(-cam.x, -cam.y, -cam.z);
                Efectos.petalos(c, ps, buf, cam);
                Final.papel(c, ps, buf);
                carta(c, ps, buf);
                ps.popPose();
            } else {
                ps.pushPose();
                ps.translate(-cam.x, -cam.y, -cam.z);
                Efectos.luces(c, ps, buf, cam, der, arr);
                Final.luces(c, ps, buf, cam, der, arr);
                ps.popPose();
            }
            buf.endBatch();
        }
    }

    /** (Videos) Otro lugar para la carta: {lugar, hacia dónde mira en grados, segundos, tamaño}. */
    static Object[] cartaEn;

    private static void carta(Cuento c, PoseStack ps, MultiBufferSource buf) {
        float t = cartaEn != null ? (Float) cartaEn[2] : c.fin < 0 ? -1 : c.fin - Final.BAJA;
        if (t <= 0) {
            return;
        }
        Vec3 p;
        float g, tam = 1;
        if (cartaEn != null) {
            p = (Vec3) cartaEn[0];
            g = (Float) cartaEn[1];
            tam = (Float) cartaEn[3];
        } else {
            // al final del camino, frente a quien mira el lago
            Vec3 o = c.en(Tiempos.LARGO + 1.6, 0, 0);
            p = new Vec3(o.x, c.piso(o.x, o.z) + 1.65, o.z);
            g = (float) Math.toDegrees(Math.atan2(-c.f.getStepX(), -c.f.getStepZ()));
        }
        ps.pushPose();
        ps.translate(p.x, p.y, p.z);
        ps.mulPose(new Quaternionf().rotationY((float) Math.toRadians(g)));
        int l = LevelRenderer.getLightColor(nivel, BlockPos.containing(p));
        // la carta trae su propia lucecita, para que se lea de noche
        float f = tam * c.todo();
        if (f > 0.01F) {
            Final.carta(ps, buf, t, LightTexture.pack(Math.max(13, LightTexture.block(l)), LightTexture.sky(l)), f);
        }
        ps.popPose();
    }

    /** La cajita. */
    private static final class Caja implements BlockEntityRenderer<CajitaBE> {
        @Override
        public void render(CajitaBE b, float pt, PoseStack ps, MultiBufferSource buf, int luz, int ov) {
            Cuento c = guion != null && guion.caja.equals(b.getBlockPos()) ? guion : CUENTOS.get(b.getBlockPos());
            float tapa = c == null ? 0 : c.tapa(), t = c == null ? 0 : Math.max(0, c.t);
            Direction f = b.getBlockState().getValue(CajitaBlock.FRENTE);
            ps.pushPose();
            ps.translate(0.5, 0, 0.5);
            ps.mulPose(new Quaternionf().rotationY((float) Math.atan2(f.getStepX(), f.getStepZ())));
            CajaModelo.dibujar(ps, buf, luz, tapa, t * 24, c == null ? 0 : c.calor(), t);
            ps.popPose();
        }

        @Override
        public int getViewDistance() {
            return 96;
        }
    }
}
