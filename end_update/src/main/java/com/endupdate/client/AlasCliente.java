package com.endupdate.client;

import com.axeliscore.anim.Animator;
import com.axeliscore.anim.Clip;
import com.axeliscore.fx.client.Brillos;
import com.axeliscore.fx.client.Hud;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.Ui;
import com.axeliscore.vestir.client.Prenda;
import com.axeliscore.vestir.client.VestuarioCliente;
import com.endupdate.EndUpdate;
import com.endupdate.dragon.Variante;
import com.endupdate.objeto.AlasItem;
import com.endupdate.objeto.Aletazo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** (Cliente) Las Alas del Guardián: cómo se mueven en la espalda, el aletazo al saltar en el aire, la estela de las puntas y su medidor. */
public final class AlasCliente {
    /** El último aletazo de cada quien (en segundos de {@link Ui#tiempo}), por número de entidad. */
    private static final Map<Integer, Float> GOLPES = new HashMap<>();
    /** Dónde iba cada punta el tick pasado. */
    private static final Map<Integer, Vec3[]> PUNTAS = new HashMap<>();
    private static float quedan = Aletazo.MAX, seVe;
    private static boolean apretado, volaba;

    private AlasCliente() {
    }

    /** (Pruebas) Cuántos aletazos le quedan a quien juega. */
    static float quedan() {
        return quedan;
    }

    static void init() {
        ResourceLocation geo = rl("geo/alas.geo.json"), brillo = rl("geo/alas_brillo.geo.json"), anim = rl("animations/alas.animation.json");
        for (Variante v : Variante.values()) {
            ResourceLocation luz = rl("textures/objeto/alas" + v.sufijo() + "_brillo.png");
            VestuarioCliente.registrar(rl("alas" + v.sufijo()), Prenda.modelo(geo, rl("textures/objeto/alas" + v.sufijo() + ".png")).animada(anim, AlasCliente::mover)
                    .brillo(brillo, c -> luz).sinPrimeraPersona());
        }
        Hud.add(AlasCliente::hud);
        //#if MC >= 26.1
        //$$ net.minecraftforge.event.TickEvent.ClientTickEvent.Post.BUS.addListener(e -> tick());
        //#else
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent e) -> {
            if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) {
                tick();
            }
        });
        //#endif
    }

    private static ResourceLocation rl(String s) {
        return Ids.rl(EndUpdate.MODID, s);
    }

    /** Lo que avisa el servidor. */
    public static void va(Aletazo.Va m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        boolean yo = mc.player != null && mc.player.getId() == m.quien();
        if (yo) {
            quedan = m.quedan();
        }
        if (!m.da()) {
            return;
        }
        GOLPES.put(m.quien(), Ui.tiempo());
        if (yo) {
            Vec3 v = mc.player.getDeltaMovement(), d = mc.player.getLookAngle();
            // empuja hacia donde mira y siempre un poco hacia arriba; a gran velocidad ya casi no suma
            double falta = Mth.clamp(1.9 - v.length(), 0.25, 1.1);
            mc.player.setDeltaMovement(v.x * 0.9 + d.x * falta, Math.max(v.y, -0.25) * 0.7 + d.y * falta * 0.9 + 0.42, v.z * 0.9 + d.z * falta);
            mc.player.fallDistance = 0;
        }
        if (mc.level.getEntity(m.quien()) instanceof Player p) {
            AlasItem a = AlasItem.puestas(p);
            int c1 = a == null ? 0xFFFFFF : a.variante.claro, c2 = a == null ? 0xB060FF : a.variante.fuerte;
            // el aire que azota: dos abanicos hacia abajo
            Vec3[] q = puntas(p);
            for (int i = 0; i < 22; i++) {
                Vec3 o = p.position().add(0, 0.6, 0).lerp(q[i & 1], 0.25 + 0.75 * Math.random());
                Brillos.add(i % 4 == 0 ? Brillos.CHISPA : Brillos.LUZ, o.x, o.y, o.z, (Math.random() - 0.5) * 0.12, -0.16 - Math.random() * 0.16, (Math.random() - 0.5) * 0.12, c1, c2,
                        i % 4 == 0 ? 0.05F : 0.16F, 0.02F, 9 + (int) (Math.random() * 8), 0F, 0.9F, 0.9F);
            }
        }
    }

    // ------------------------------------------------------------------ cómo se mueven

    private static void mover(Prenda.Contexto c, Animator an, Clip.Library k) {
        String cual = "plegada";
        float mezcla = 0.35F, rapidez = 1;
        if (c.entidad() instanceof LivingEntity e) {
            Vec3 v = new Vec3(e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo);
            if (e.isFallFlying()) {
                float mira = e.getXRot();
                cual = mira > 40 && v.length() > 0.8 ? "picada" : mira < -16 ? "freno" : "planeo";
                mezcla = 0.28F;
            } else if (!e.onGround() && !e.isInWater() && v.y < -0.62) {
                cual = "freno";                 // cayendo: las abre por instinto
            } else if (v.horizontalDistance() > 0.19) {
                cual = "carrera";
                rapidez = (float) Mth.clamp(v.horizontalDistance() / 0.28, 0.7, 1.5);
            }
            Float g = GOLPES.get(e.getId());
            if (g != null) {
                float hace = Ui.tiempo() - g;
                if (hace < 0.12F && hace >= 0) {
                    Animator.Layer l = an.get("golpe");
                    if (l == null || !l.playing() || l.time() > 0.3F) {
                        an.play("golpe", k.get("aleteo"), 0.05F, 1, true);
                    }
                } else if (hace > 0.55F) {
                    an.stop("golpe", 0.16F);
                    GOLPES.remove(e.getId());
                }
            }
        }
        an.play("base", k.get(cual), mezcla, rapidez, false);
    }

    // ------------------------------------------------------------------ cada tick

    /** Dónde van las puntas de las alas: {derecha, izquierda}. */
    private static Vec3[] puntas(Player p) {
        Vec3 d = p.getLookAngle(), r = d.cross(new Vec3(0, 1, 0));
        r = r.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : r.normalize();
        Vec3 u = r.cross(d).normalize(), o = p.position().add(0, 0.35, 0).add(u.scale(0.30));
        return new Vec3[] {o.add(r.scale(2.3)), o.add(r.scale(-2.3))};
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer yo = mc.player;
        if (yo == null || mc.level == null || mc.isPaused()) {
            return;
        }
        boolean ya = mc.options.keyJump.isDown(), mias = AlasItem.puestas(yo) != null, vuela = mias && yo.isFallFlying();
        if (vuela && volaba && ya && !apretado) {
            Aletazo.NET.toServer(new Aletazo.Pide());
        }
        if (vuela && !volaba) {
            GOLPES.put(yo.getId(), Ui.tiempo());    // al abrirlas, se sacuden una vez
        }
        apretado = ya;
        volaba = vuela;
        seVe = Mth.clamp(seVe + (vuela || mias && quedan < Aletazo.MAX - 0.01F ? 0.15F : -0.06F), 0, 1);
        for (Player p : mc.level.players()) {
            AlasItem a = AlasItem.puestas(p);
            if (a == null || !p.isFallFlying() || p.isInvisible()) {
                PUNTAS.remove(p.getId());
                continue;
            }
            Vec3[] q = puntas(p), antes = PUNTAS.put(p.getId(), q);
            double v = Math.sqrt(Math.pow(p.getX() - p.xo, 2) + Math.pow(p.getY() - p.yo, 2) + Math.pow(p.getZ() - p.zo, 2));
            if (antes == null || v < 0.55 || p == yo && mc.options.getCameraType().isFirstPerson()) {
                continue;
            }
            for (int i = 0; i < 2; i++) {
                int n = Mth.clamp((int) (antes[i].distanceTo(q[i]) / 0.10), 1, 20);
                for (int j = 0; j < n; j++) {
                    Vec3 o = antes[i].lerp(q[i], j / (double) n);
                    Brillos.add(Brillos.LUZ, o.x, o.y, o.z, 0, 0, 0, a.variante.claro, a.variante.fuerte, 0.085F, 0.005F, 10, 0F, 1F, (float) Math.min(0.55, (v - 0.5) * 0.8));
                }
            }
        }
    }

    // ------------------------------------------------------------------ el medidor

    /** Los aletazos que quedan: tres plumas de escama bajo la mira, que se llenan solas. */
    private static void hud(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        AlasItem a = mc.player == null ? null : AlasItem.puestas(mc.player);
        if (a == null || seVe <= 0.02F) {
            return;
        }
        int cx = w / 2, y = h / 2 + 15;
        for (int i = 0; i < Aletazo.MAX; i++) {
            float k = Mth.clamp(quedan - i, 0, 1);
            int x = cx + (i - 1) * 9;
            // un rombo de 7 de alto, de abajo hacia arriba
            for (int f = -4; f <= 4; f++) {
                int m = 4 - Math.abs(f);
                g.fill(x - m, y + f, x + m + 1, y + f + 1, Ui.alpha(Axelis.NEGRO, 0.55F * seVe));
            }
            for (int f = -3; f <= 3; f++) {
                int m = 3 - Math.abs(f);
                boolean lleno = 3 - f < k * 7;
                int color = lleno ? k >= 1 ? Ui.mix(0xFF000000 | a.variante.fuerte, 0xFFFFFFFF, f < 0 ? 0.55F : 0.15F) : 0xFF000000 | a.variante.fuerte : 0xFFFFFFFF;
                g.fill(x - m, y + f, x + m + 1, y + f + 1, Ui.alpha(color, (lleno ? k >= 1 ? 0.95F : 0.60F : 0.10F) * seVe));
            }
        }
    }
}
