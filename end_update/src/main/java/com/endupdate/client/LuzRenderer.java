package com.endupdate.client;

import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.CoreEntityRenderer;
import com.axeliscore.plat.client.Draw;
import com.endupdate.EndUpdate;
import com.endupdate.faro.Luz;
import com.endupdate.faro.Plano;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** El haz del faro: dos conos de luz que giran arriba, y su reflejo morado que gira al revés abajo. */
public class LuzRenderer extends CoreEntityRenderer<Luz, LuzRenderer.Snap> {
    private static final ResourceLocation RAYO = Ids.rl(EndUpdate.MODID, "textures/efecto/rayo.png"), BRILLO = Ids.rl(EndUpdate.MODID, "textures/efecto/brillo.png");
    private static final double LARGO = 190;

    public static final class Snap {
        double angulo;
        float t;
        Vec3 cam;
    }

    public LuzRenderer(EntityRendererProvider.Context c) {
        super(c);
    }

    @Override
    protected Snap snap(Luz e, float pt) {
        Snap s = new Snap();
        s.angulo = Luz.angulo(e.level(), pt);
        s.t = e.tickCount + pt;
        s.cam = Draw.camPos().subtract(e.position());
        return s;
    }

    @Override
    protected void draw(Snap s, PoseStack ps, Draw d, int light) {
        haz(s, ps, d, new Vec3(0, 0.5, 0), s.angulo, 0xFFE2B0, 0xFFF6E4, 1);
        // el reflejo: la misma luz, del otro lado del mar, al revés y sin calor
        haz(s, ps, d, new Vec3(0, 2 * (Plano.MAR - Luz.ALTURA) + 0.5, 0), -s.angulo + Math.PI / 2, 0x8A3CFF, 0xC9A0FF, 0.7F);
    }

    private static void haz(Snap s, PoseStack ps, Draw d, Vec3 o, double angulo, int color, int claro, float fuerza) {
        Pincel p = new Pincel(d.luz(RAYO), ps.last(), true);
        float late = 0.94F + 0.06F * (float) Math.sin(s.t * 0.13);
        for (int lado = 0; lado < 2; lado++) {
            Vec3 u = new Vec3(Math.cos(angulo + lado * Math.PI), 0.015, Math.sin(angulo + lado * Math.PI));
            // tres capas encimadas, cada una más angosta y más clara; se apagan con la distancia
            for (int capa = 0; capa < 3; capa++) {
                double ancho = capa == 0 ? 1 : capa == 1 ? 0.6 : 0.24;
                Vec3 antes = o.add(u.scale(4));
                int n = 12;
                for (int i = 1; i <= n; i++) {
                    double k0 = (i - 1) / (double) n, k = i / (double) n;
                    Vec3 q = o.add(u.scale(4 + LARGO * k));
                    float f = (float) (Math.pow(1 - (k0 + k) / 2, 1.5) * (capa == 0 ? 0.20 : capa == 1 ? 0.22 : 0.34)) * fuerza * late;
                    p.color(capa == 2 ? claro : color, f).tira(antes, q, (3.2 + 27 * k0) * ancho, (3.2 + 27 * k) * ancho, s.cam, 0.4F, 0.6F);
                    antes = q;
                }
            }
        }
        // el resplandor de la linterna: crece cuando el haz le pega de frente a quien mira
        Vec3 c = s.cam.subtract(o);
        double frente = Math.abs(c.x * Math.cos(angulo) + c.z * Math.sin(angulo)) / Math.max(1, Math.hypot(c.x, c.z));
        float g = (0.45F + 0.55F * (float) Math.pow(frente, 24)) * fuerza * late;
        Pincel b = new Pincel(d.luz(BRILLO), ps.last(), true);
        b.color(color, 0.55F * g).frente(o, 46, 0.4F, s.cam, 0, 0, 1, 1);
        b.color(color, 0.8F * g).frente(o, 26, 1.1F, s.cam, 0, 0, 1, 1);
        b.color(claro, g).frente(o, 13, 0, s.cam, 0, 0, 1, 1);
    }
}
