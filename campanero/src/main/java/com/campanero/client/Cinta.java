package com.campanero.client;

import com.axeliscore.cine.client.CamaraCine;
import com.axeliscore.combat.Combate;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.Ui;
import com.axeliscore.video.client.Grabadora;
import com.campanero.Campanero;
import com.campanero.CampaneroMod;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;

import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * (Cliente) La entrada, los cambios de época y la muerte, como en el cine: la cámara se suelta unos segundos. Agacharse la salta. Los planos están
 * en {@code assets/campanero/cine/*.json} (se ven sin abrir el juego con {@code herramientas/cine.py}).
 */
public final class Cinta {
    /** Un punto de la toma: segundo, dónde (giro respecto a su frente, distancia, altura), a qué altura mira, qué tan adelante de él y con qué lente. */
    private record Punto(float t, float giro, float lejos, float alto, float mira, float delante, float fov, boolean corte) {
    }

    private record Toma(Punto[] planos, float dura) {
    }

    private static final Map<String, Toma> TOMAS = new HashMap<>();
    private static boolean nuestra;
    private static float sale, lente;
    private static long antes;
    private static Campanero quien;
    private static Toma actual;

    private Cinta() {
    }

    static boolean activa() {
        return nuestra;
    }

    private static float f(JsonObject o, String k, float si) {
        return o.has(k) ? o.get(k).getAsFloat() : si;
    }

    private static Toma leer(String n) {
        return TOMAS.computeIfAbsent(n, k -> {
            try (InputStreamReader in = new InputStreamReader(Minecraft.getInstance().getResourceManager().open(new ResourceLocation(CampaneroMod.MODID, "cine/" + k + ".json")))) {
                JsonObject o = JsonParser.parseReader(in).getAsJsonObject();
                List<Punto> l = new ArrayList<>();
                for (JsonElement e : o.getAsJsonArray("planos")) {
                    JsonObject p = e.getAsJsonObject();
                    l.add(new Punto(f(p, "t", 0), f(p, "giro", 0), f(p, "lejos", 8), f(p, "alto", 2), f(p, "mira", 3), f(p, "delante", 0.8F), f(p, "fov", 60), p.has("corte")));
                }
                return new Toma(l.toArray(new Punto[0]), f(o, "dura", 5));
            } catch (IOException | RuntimeException ex) {
                CampaneroMod.LOGGER.error("No se pudo leer la toma {}", k, ex);
                return new Toma(new Punto[0], 0);
            }
        });
    }

    public static void entrada(Campanero j) {
        rodar(j, leer("entrada"), 40);
    }

    public static void cambio(Campanero j) {
        rodar(j, leer("cambio"), 40);
    }

    public static void salida(Campanero j) {
        rodar(j, leer("salida"), 56);
    }

    /** Entre qué puntos va la toma en ese segundo: {este, el que sigue, qué tanto}. */
    private static float donde(Punto[] ps, float t, int[] i) {
        int n = 0;
        while (n + 1 < ps.length && ps[n + 1].t <= t) {
            n++;
        }
        i[0] = n;
        i[1] = n + 1 < ps.length && !ps[n + 1].corte ? n + 1 : n;
        if (i[0] == i[1]) {
            return 0;
        }
        float k = Mth.clamp((t - ps[n].t) / (ps[n + 1].t - ps[n].t), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** (Videos) Dónde va la cámara de esa toma en ese segundo, y a dónde mira: {dónde, a dónde}. */
    static Vec3[] vista(String n, float frente, Vec3 pie, float t) {
        Toma x = leer(n);
        int[] i = new int[2];
        float k = donde(x.planos, Math.min(t, x.dura), i);
        Punto a = x.planos[i[0]], b = x.planos[i[1]];
        Vec3 f = Combate.adelante(frente + Mth.lerp(k, a.giro, b.giro)).scale(Mth.lerp(k, a.lejos, b.lejos));
        return new Vec3[] {pie.add(f.x, Mth.lerp(k, a.alto, b.alto), f.z), pie.add(0, Mth.lerp(k, a.mira, b.mira), 0).add(Combate.adelante(frente).scale(Mth.lerp(k, a.delante, b.delante)))};
    }

    private static void rodar(Campanero j, Toma x, double lejos) {
        Minecraft mc = Minecraft.getInstance();
        if (x.planos.length == 0 || mc.player == null || mc.player.distanceTo(j) > lejos || mc.player.isSpectator() || Grabadora.ocupada() || !mc.player.isAlive()) {
            return;
        }
        nuestra = true;
        quien = j;
        actual = x;
        lente = 0;
        quieto(mc.player);
        float frente = j.yBodyRot;
        Vec3 pie = j.position();
        Punto[] ps = x.planos;
        CamaraCine.tomar(new CamaraCine.Toma() {
            private final int[] i = new int[2];

            @Override
            public Vec3 donde(float t) {
                float k = Cinta.donde(ps, t, i);
                Punto a = ps[i[0]], b = ps[i[1]];
                Vec3 f = Combate.adelante(frente + Mth.lerp(k, a.giro, b.giro));
                double d = Mth.lerp(k, a.lejos, b.lejos), y = Mth.lerp(k, a.alto, b.alto);
                // un pulso de mano, y nunca detrás de una pared
                y += Mth.sin(t * 1.7F) * 0.04;
                Vec3 ojo = pie.add(f.x * d + Mth.sin(t * 1.3F) * 0.05, y, f.z * d), ve = pie.add(0, 3, 0);
                var c = j.level().clip(new ClipContext(ve, ojo, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, j));
                return c.getType() == HitResult.Type.MISS ? ojo : c.getLocation().add(ve.subtract(ojo).normalize().scale(0.5));
            }

            @Override
            public Vec3 mira(float t) {
                float k = Cinta.donde(ps, t, i);
                Punto a = ps[i[0]], b = ps[i[1]];
                return pie.add(0, Mth.lerp(k, a.mira, b.mira), 0).add(Combate.adelante(frente).scale(Mth.lerp(k, a.delante, b.delante)));
            }
        }, x.dura);
    }

    /**
     * Mientras la cámara está suelta, Minecraft deja de leer las teclas y el jugador se queda con la última que traía apretada: si iba brincando,
     * seguía brincando solo. Aquí se sueltan todas.
     */
    private static void quieto(LocalPlayer p) {
        p.setJumping(false);
        p.xxa = p.zza = 0;
        p.setSprinting(false);
        if (p.input != null) {
            p.input.jumping = p.input.up = p.input.down = p.input.left = p.input.right = false;
            p.input.forwardImpulse = p.input.leftImpulse = 0;
        }
        if (p.isUsingItem()) {
            p.stopUsingItem();
        }
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x * 0.5, Math.min(v.y, 0), v.z * 0.5);
    }

    static void tick(TickEvent.ClientTickEvent e) {
        if (!nuestra) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!CamaraCine.activa() || mc.player == null) {
            nuestra = false;
            return;
        }
        quieto(mc.player);
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        if (CamaraCine.tiempo() > 0.7F && mc.options.keyShift.isDown() || quien == null || quien.isRemoved() || !mc.player.isAlive()) {
            CamaraCine.soltar();
            nuestra = false;
        }
    }

    /** Ni golpes ni bloques mientras se ve la toma. */
    static void clics(InputEvent.InteractionKeyMappingTriggered e) {
        if (nuestra) {
            e.setCanceled(true);
            e.setSwingHand(false);
        }
    }

    /**
     * Minecraft pone los oídos donde está la cámara, pero mirando a donde mira su entidad; la de la toma nunca giraba, y todo se oía por un solo
     * lado. Aquí gira junto con la vista.
     */
    static void oido(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        Entity c = mc.getCameraEntity();
        if (CamaraCine.activa() && c != null && c != mc.player) {
            c.setYRot(e.getYaw());
            c.yRotO = e.getYaw();
            c.setXRot(e.getPitch());
            c.xRotO = e.getPitch();
        }
    }

    /** El lente de cada plano (entra y sale suave desde el del jugador). */
    static void lente(ViewportEvent.ComputeFov e) {
        long n = System.nanoTime();
        if (!nuestra && lente <= 0.001F || actual == null) {
            return;
        }
        float t = CamaraCine.tiempo();
        if (nuestra && t >= 0) {
            int[] i = new int[2];
            float k = donde(actual.planos, t, i);
            ultimoFov = Mth.lerp(k, actual.planos[i[0]].fov, actual.planos[i[1]].fov);
        }
        float dt = Mth.clamp((n - antesFov) / 1.0E9F, 0, 0.1F);
        antesFov = n;
        lente = Mth.clamp(lente + (nuestra && t < actual.dura ? dt / 0.55F : -dt / 0.4F), 0, 1);
        if (e.usedConfiguredFov()) {
            e.setFOV(Mth.lerp(Ui.ease(lente), (float) e.getFOV(), ultimoFov));
        }
    }

    private static float ultimoFov = 60;
    private static long antesFov;

    /** Las franjas negras de arriba y abajo, y cómo saltarla. */
    static void franjas(G g, int w, int h) {
        long ahora = System.nanoTime();
        float dt = Mth.clamp((ahora - antes) / 1.0E9F, 0, 0.1F);
        antes = ahora;
        sale = Mth.clamp(sale + (nuestra ? dt * 2.2F : -dt * 2.6F), 0, 1);
        if (sale <= 0.001F) {
            return;
        }
        int f = Math.round(h * 0.11F * Ui.ease(sale));
        g.fill(0, 0, w, f, 0xFF000000);
        g.fill(0, h - f, w, h, 0xFF000000);
        if (nuestra && CamaraCine.tiempo() > 0.8F && CamaraCine.tiempo() < 4.5F) {
            Axelis.textoDer(g, Component.translatable("campanero.saltar").getString(), w - 10, h - f / 2 - 4, Ui.alpha(0xFFB4AFC0, 0.8F * sale));
        }
    }
}
