package com.axeliscore.cine.client;

import com.axeliscore.cine.Cine;
import com.axeliscore.data.client.ClientData;
import com.axeliscore.mundo.Asiento;
import com.axeliscore.plat.Nbt;
import com.axeliscore.ui.Ui;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ViewportEvent;

/**
 * (Cliente) La cámara de cine: una vista aparte que se mueve sola mientras el jugador se ve a sí mismo. Entra y sale suave desde los ojos
 * del jugador. Tomas: {@link #orbitar}, {@link #fija}, {@link #viaje} o una propia con {@link #tomar}.
 * <pre>
 * CamaraCine.orbitar(jugador, 2.6F, 1.5F, 25F, 0F, 6F);   // 6 segundos dando vueltas
 * </pre>
 */
public final class CamaraCine {
    /** Dónde está la cámara y a dónde mira en el segundo {@code t} de la toma. */
    public interface Toma {
        Vec3 donde(float t);

        Vec3 mira(float t);
    }

    private static final float ENTRAR = 0.6F, SALIR = 0.45F;
    private static Asiento cam;
    private static Toma toma;
    private static long inicio;
    private static float dur;
    private static long saliendo = -1;
    private static CameraType antes;
    /** La cámara todavía pasa junto a la cabeza del jugador: mientras, no se dibuja (se vería su cara por dentro). */
    private static boolean encima;

    private CamaraCine() {
    }

    public static void init() {
        ClientData.listen(Cine.KEY, CamaraCine::recibir);
        //#if MC >= 26.1
        //$$ net.minecraftforge.client.event.RenderHandEvent.BUS.addListener((java.util.function.Predicate<net.minecraftforge.client.event.RenderHandEvent>) e -> activa());
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderHandEvent e) -> {
            if (activa()) {
                e.setCanceled(true);
            }
        });
        //#endif
        //#if MC < 26.1
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderPlayerEvent.Pre e) -> {
            if (activa() && encima && e.getEntity() == Minecraft.getInstance().player) {
                e.setCanceled(true);
            }
        });
        //#endif
        //#if MC < 1.20.5
        // en la toma no se ve el nombre arriba de uno mismo
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderNameTagEvent e) -> {
            if (activa() && e.getEntity() == Minecraft.getInstance().player) {
                e.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
            }
        });
        //#endif
    }

    /** ¿Hay una toma en curso? */
    public static boolean activa() {
        return toma != null;
    }

    /** Segundos desde que empezó la toma (o -1). */
    public static float tiempo() {
        return toma == null ? -1 : (com.axeliscore.plat.Reloj.ms() - inicio) / 1000F;
    }

    /** Empieza una toma propia de tantos segundos. */
    public static void tomar(Toma t, float segundos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (toma == null) {
            antes = mc.options.getCameraType();
        }
        toma = t;
        inicio = com.axeliscore.plat.Reloj.ms();
        dur = Math.max(0.5F, segundos);
        saliendo = -1;
        encima = true;
        if (cam == null || cam.level() != mc.level) {
            cam = Asiento.crear(mc.level);
        }
        Vec3 o = ojos(1F);
        mover(o);
        //#if MC >= 26.1
        //$$ // en 26.x el jugador propio solo se dibuja si la cámara es él y va "separada": tercera persona con el jugador como
        //$$ // entidad de la cámara, y después de que Minecraft la acomoda se pone donde pide la toma (Camera.setPosition, protegido)
        //$$ // (los primeros pasos, en primera persona: así no se ve su propia cabeza por dentro)
        //$$ mc.options.setCameraType(CameraType.FIRST_PERSON);
        //#else
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setCameraEntity(cam);
        //#endif
    }

    /** Da vueltas alrededor de una entidad mirando su pecho. */
    public static void orbitar(Entity e, float radio, float altura, float gradosPorSeg, float desde, float segundos) {
        tomar(new Toma() {
            @Override
            public Vec3 donde(float t) {
                double a = Math.toRadians(desde + gradosPorSeg * t);
                Vec3 c = e.position();
                return new Vec3(c.x + Math.sin(a) * radio, c.y + altura, c.z + Math.cos(a) * radio);
            }

            @Override
            public Vec3 mira(float t) {
                return e.position().add(0, e.getBbHeight() * 0.62, 0);
            }
        }, segundos);
    }

    public static void fija(Vec3 donde, Vec3 mira, float segundos) {
        viaje(donde, donde, mira, segundos);
    }

    public static void viaje(Vec3 a, Vec3 b, Vec3 mira, float segundos) {
        tomar(new Toma() {
            @Override
            public Vec3 donde(float t) {
                float k = Ui.ease(Math.min(1, t / segundos));
                return a.add(b.subtract(a).scale(k));
            }

            @Override
            public Vec3 mira(float t) {
                return mira;
            }
        }, segundos);
    }

    /** Termina la toma (sale suave hacia los ojos del jugador). */
    public static void soltar() {
        if (toma != null && saliendo < 0) {
            saliendo = com.axeliscore.plat.Reloj.ms();
        }
    }

    /** Termina de golpe. */
    public static void cortar() {
        Minecraft mc = Minecraft.getInstance();
        if (toma != null) {
            toma = null;
            saliendo = -1;
            if (mc.player != null) {
                mc.setCameraEntity(mc.player);
            }
            if (antes != null) {
                mc.options.setCameraType(antes);
            }
        }
    }

    private static Vec3 ojos(float pt) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player.getEyePosition(pt);
    }

    //#if MC >= 26.1
    //$$ private static java.lang.reflect.Method setPosition;
    //$$ private static boolean sinSetPosition;
    //$$
    //$$ /** Pone la cámara de Minecraft en p (después de que la acomodó detrás del jugador). */
    //$$ private static boolean ponerCamara(net.minecraft.client.Camera c, Vec3 p) {
    //$$     if (sinSetPosition) {
    //$$         return false;
    //$$     }
    //$$     try {
    //$$         if (setPosition == null) {
    //$$             setPosition = net.minecraft.client.Camera.class.getDeclaredMethod("setPosition", Vec3.class);
    //$$             setPosition.setAccessible(true);
    //$$         }
    //$$         setPosition.invoke(c, p);
    //$$         return true;
    //$$     } catch (ReflectiveOperationException | RuntimeException ex) {
    //$$         sinSetPosition = true;
    //$$         com.axeliscore.AxelisCore.LOGGER.warn("Axelis Core: la cámara de cine no puede moverse en esta versión ({})", ex.toString());
    //$$         return false;
    //$$     }
    //$$ }
    //#endif

    /** Pone la entidad de la cámara en p. */
    private static void mover(Vec3 p) {
        double y = p.y - cam.getEyeHeight();
        cam.setPos(p.x, y, p.z);
        cam.xo = p.x;
        cam.yo = y;
        cam.zo = p.z;
        cam.xOld = p.x;
        cam.yOld = y;
        cam.zOld = p.z;
    }

    private static void recibir(CompoundTag t) {
        Minecraft mc = Minecraft.getInstance();
        switch (Nbt.s(t, "tipo")) {
            case "orbitar" -> {
                Entity e = mc.level == null ? null : mc.level.getEntity(Nbt.i(t, "e"));
                if (e != null) {
                    orbitar(e, Nbt.f(t, "r"), Nbt.f(t, "h"), Nbt.f(t, "v"), Nbt.f(t, "a"), Nbt.f(t, "s"));
                }
            }
            case "viaje" -> viaje(v(t, "a"), v(t, "b"), v(t, "m"), Nbt.f(t, "s"));
            default -> soltar();
        }
    }

    private static Vec3 v(CompoundTag t, String k) {
        return new Vec3(Nbt.d(t, k + "x"), Nbt.d(t, k + "y"), Nbt.d(t, k + "z"));
    }

    /** Cada cuadro (lo llama el evento de la cámara del Core): mueve la cámara y la hace mirar. */
    public static void angulos(ViewportEvent.ComputeCameraAngles e) {
        if (toma == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || cam == null || cam.level() != mc.level || !mc.player.isAlive()) {
            cortar();
            return;
        }
        long ahora = com.axeliscore.plat.Reloj.ms();
        float t = (ahora - inicio) / 1000F;
        if (t >= dur && saliendo < 0) {
            saliendo = ahora;
        }
        Vec3 donde = toma.donde(Math.min(t, dur)), mira = toma.mira(Math.min(t, dur));
        Vec3 ojo = ojos(1F);
        // entrar y salir suave desde los ojos
        float k = Ui.ease(Math.min(1, t / ENTRAR));
        if (saliendo >= 0) {
            float s = (ahora - saliendo) / 1000F / SALIR;
            if (s >= 1) {
                cortar();
                return;
            }
            k = Math.min(k, 1 - Ui.ease(s));
        }
        Vec3 pos = ojo.add(donde.subtract(ojo).scale(k));
        // (este cuadro todavía se dibuja desde donde estaba la cámara en el anterior: con el juego lento se alcanzaba a ver su cabeza por dentro)
        encima = Math.min(pos.distanceToSqr(ojo), cam.position().add(0, cam.getEyeHeight(), 0).distanceToSqr(ojo)) < 1.3 * 1.3;
        //#if MC >= 26.1
        //$$ CameraType va = encima ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK;
        //$$ if (mc.options.getCameraType() != va) {
        //$$     mc.options.setCameraType(va);
        //$$ }
        //#endif
        // a dónde mira: de lo que mira el jugador a lo que pide la toma
        Vec3 dirJugador = mc.player.getViewVector(1F);
        Vec3 dirToma = mira.subtract(pos).normalize();
        Vec3 dir = dirJugador.scale(1 - k).add(dirToma.scale(k));
        if (dir.lengthSqr() < 1e-6) {
            dir = dirToma;
        }
        double h = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        //#if MC >= 26.1
        //$$ if (!ponerCamara(e.getCamera(), pos)) {
        //$$     return; // si no se puede mover, se queda la tercera persona normal (se ve al jugador por detrás)
        //$$ }
        //#endif
        e.setYaw((float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
        e.setPitch((float) Math.toDegrees(-Math.atan2(dir.y, h)));
        mover(pos);
    }
}
