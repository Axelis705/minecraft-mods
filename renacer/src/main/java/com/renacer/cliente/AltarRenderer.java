package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import com.renacer.altar.AltarTile;
import com.renacer.altar.Ritual;
import com.renacer.reliquia.ReliquiaItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.item.ItemStack;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraft.world.World;

import java.util.Random;

/**
 * (Cliente) El Altar del Renacer y su ritual, todo a partir del tiempo del ritual ({@link Ritual}):
 * <ol>
 * <li>la reliquia sube del cuenco girando y las runas del altar se encienden;</li>
 * <li>un círculo de runas se abre en el suelo y gira (con otro más chico al revés);</li>
 * <li>llegan almas en espiral desde lejos, con su estela;</li>
 * <li>baja un rayo de luz del cielo sobre el altar;</li>
 * <li>se abre un portal que da vueltas;</li>
 * <li>el cuerpo sale del altar hecho de luz, con los brazos abiertos, y la luz se vuelve su piel;</li>
 * <li>¡renace!: destello, onda que barre el suelo y todo se apaga despacio.</li>
 * </ol>
 */
public class AltarRenderer extends TileEntityRenderer<AltarTile> {
    private ItemStack reliquia;

    public AltarRenderer(TileEntityRendererDispatcher d) {
        super(d);
    }

    @Override
    public boolean shouldRenderOffScreen(AltarTile t) {
        return true;
    }

    @Override
    public void render(AltarTile a, float parcial, MatrixStack ms, IRenderTypeBuffer buf, int luz, int overlay) {
        World w = a.getLevel();
        if (w == null) {
            return;
        }
        float reloj = (w.getGameTime() % 24000L) + parcial;
        float t = a.tiempo(parcial);
        boolean ritual = t >= 0;
        // fuerza de las runas: laten despacio sin ritual; con ritual se encienden y al final se apagan
        float runas = ritual ? Math.max(0.3F, Ritual.entre(t, 0, 25) * (1 - 0.7F * Ritual.entre(t, Ritual.RENACE + 10, Ritual.FIN)))
                : 0.28F + 0.12F * MathHelper.sin(reloj * 0.06F);
        float oro = ritual ? Ritual.entre(t, Ritual.CUERPO, Ritual.RENACE) : 0F;
        float rr = MathHelper.lerp(oro, 0.35F, 1.0F), rg = MathHelper.lerp(oro, 0.9F, 0.8F), rb = MathHelper.lerp(oro, 1.0F, 0.35F);
        runas(ms, buf, runas, rr, rg, rb);
        if (!ritual) {
            return;
        }
        Quaternion cam = Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation();
        Vector3d c = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double cx = c.x - (a.getBlockPos().getX() + 0.5), cz = c.z - (a.getBlockPos().getZ() + 0.5);
        ms.pushPose();
        ms.translate(0.5, 0, 0.5);
        float apaga = 1 - Ritual.entre(t, Ritual.RENACE + 5, Ritual.FIN);
        circulo(ms, buf, t, apaga, oro);
        almas(ms, buf, cam, t, a.getBlockPos().asLong());
        rayo(ms, buf, cam, t, cx, cz);
        portal(ms, buf, cam, t);
        cuerpo(a, ms, buf, cam, t);
        reliquia(ms, buf, cam, t);
        renace(ms, buf, cam, t);
        ms.popPose();
        particulas(a, w, t);
        Pantalla.cercaDeRitual(a.getBlockPos(), t);
    }

    /** Las runas talladas del altar, que brillan. */
    private void runas(MatrixStack ms, IRenderTypeBuffer buf, float f, float r, float g, float b) {
        IVertexBuilder col = Pincel.luz(buf, Pincel.RUNAS_COLUMNA);
        float R = r * f, G = g * f, B = b * f;
        for (int lado = 0; lado < 4; lado++) {
            ms.pushPose();
            ms.translate(0.5, 0, 0.5);
            ms.mulPose(Vector3f.YP.rotationDegrees(lado * 90));
            ms.translate(-0.5, 0, -0.5);
            // columna: de x 4.5 a 11.5, y 6 a 12, la cara de enfrente en z 11.5 (un poquito afuera)
            Pincel.caraRuna(ms, col, 4.5F, 6F, 11.5F, 12F, 11.52F, 4.5F, 5F, 11.5F, 11F, R, G, B);
            ms.popPose();
        }
        IVertexBuilder base = Pincel.luz(buf, Pincel.RUNAS_BASE);
        for (int lado = 0; lado < 4; lado++) {
            ms.pushPose();
            ms.translate(0.5, 0, 0.5);
            ms.mulPose(Vector3f.YP.rotationDegrees(lado * 90));
            ms.translate(-0.5, 0, -0.5);
            Pincel.caraRuna(ms, base, 1F, 2F, 15F, 5F, 15.02F, 1F, 5F, 15F, 11F, R * 0.8F, G * 0.8F, B * 0.8F);
            ms.popPose();
        }
        // el fuego de alma del cuenco
        IVertexBuilder tapa = Pincel.luz(buf, Pincel.TAPA);
        ms.pushPose();
        ms.translate(0.5, 0, 0.5);
        Pincel.suelo(ms, tapa, 6F / 16F, 15.02F / 16F, 0, R * 1.2F, G * 1.2F, B * 1.2F);
        ms.popPose();
    }

    /** El círculo de runas que se abre en el suelo. */
    private void circulo(MatrixStack ms, IRenderTypeBuffer buf, float t, float apaga, float oro) {
        float abre = Ritual.entre(t, Ritual.CIRCULO, Ritual.CIRCULO_FIN);
        if (abre <= 0) {
            return;
        }
        float late = 0.85F + 0.15F * MathHelper.sin(t * 0.25F);
        float f = abre * apaga * late;
        // al renacer el círculo se abre más y se apaga
        float extra = 1 + 0.35F * Ritual.entre(t, Ritual.RENACE, Ritual.RENACE + 20);
        float r = MathHelper.lerp(oro, 0.25F, 1.0F) * f, g = MathHelper.lerp(oro, 0.75F, 0.78F) * f, b = MathHelper.lerp(oro, 1.0F, 0.3F) * f;
        IVertexBuilder vb = Pincel.luz(buf, Pincel.CIRCULO);
        Pincel.suelo(ms, vb, 3.4F * abre * extra, 0.03F, t * 0.6F, r, g, b);
        Pincel.suelo(ms, vb, 1.7F * abre * extra, 0.04F, -t * 1.4F, r * 0.8F, g * 0.8F, b * 0.8F);
        IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
        Pincel.suelo(ms, halo, 4.4F * abre, 0.02F, 0, r * 0.35F, g * 0.35F, b * 0.35F);
    }

    /** Almas que llegan en espiral desde lejos hasta el altar, cada una con su estela. */
    private void almas(MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float t, long semilla) {
        if (t < Ritual.ALMAS || t > Ritual.ALMAS_FIN + 40) {
            return;
        }
        IVertexBuilder vb = Pincel.luz(buf, Pincel.HALO);
        Random r = new Random(semilla);
        int n = 22;
        float periodo = 46;
        for (int i = 0; i < n; i++) {
            float desfase = r.nextFloat() * periodo;
            float a0 = r.nextFloat() * 360F;
            float alto = 0.6F + r.nextFloat() * 2.2F;
            float lejos = 5.5F + r.nextFloat() * 3F;
            float vuelta = (r.nextBoolean() ? 1 : -1) * (300 + r.nextFloat() * 180);
            for (int k = 0; k < 7; k++) {
                float tt = t - k * 1.6F;
                if (tt < Ritual.ALMAS + desfase || tt > Ritual.ALMAS_FIN + desfase) {
                    continue;
                }
                float p = ((tt - Ritual.ALMAS - desfase) % periodo) / periodo;
                float rad = lejos * (float) Math.pow(1 - p, 1.3);
                double ang = Math.toRadians(a0 + p * vuelta);
                double x = Math.cos(ang) * rad, z = Math.sin(ang) * rad;
                double y = 0.3 + p * (1.6 + alto * (1 - p)) + 0.25 * Math.sin(tt * 0.2 + i);
                float aparece = Math.min(1F, p * 5F) * (p > 0.92F ? (1 - p) / 0.08F : 1F);
                float f = aparece * (1 - k / 7F);
                float tam = (k == 0 ? 0.55F : 0.42F) * (1 - k * 0.07F);
                Pincel.cartel(ms, vb, cam, x, y, z, tam, 0, 0.30F * f, 0.85F * f, 1.0F * f);
            }
        }
    }

    /** El rayo de luz que baja del cielo. */
    private void rayo(MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float t, double cx, double cz) {
        if (t < Ritual.RAYO) {
            return;
        }
        float baja = Ritual.entre(t, Ritual.RAYO, Ritual.RAYO + 22);
        float sube = Ritual.entre(t, Ritual.RENACE + 2, Ritual.RENACE + 40);
        float abajo = 1.0F + 70F * (1 - baja) + 70F * sube;
        float arriba = 90F;
        if (abajo >= arriba) {
            return;
        }
        float late = 0.85F + 0.15F * MathHelper.sin(t * 0.4F);
        float golpe = 1 + 1.2F * (1 - Ritual.entre(t, Ritual.RAYO + 20, Ritual.RAYO + 40)) * Ritual.entre(t, Ritual.RAYO + 15, Ritual.RAYO + 22);
        float ancho = (0.7F + 0.5F * Ritual.entre(t, Ritual.CUERPO, Ritual.RENACE)) * golpe;
        IVertexBuilder vb = Pincel.luz(buf, Pincel.RAYO);
        Pincel.columna(ms, vb, abajo, arriba, ancho * 2.2F, cx, cz, t * 0.05F, 0.12F * late, 0.40F * late, 0.55F * late);
        Pincel.columna(ms, vb, abajo, arriba, ancho, cx, cz, t * 0.09F, 0.55F * late, 0.85F * late, 1.0F * late);
        // donde pega
        if (baja > 0.9F && sube < 0.5F) {
            IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
            Pincel.cartel(ms, halo, cam, 0, 1.3, 0, 3.5F * golpe, 0, 0.25F * late, 0.6F * late, 0.75F * late);
        }
    }

    /** El portal que gira detrás de donde sale el cuerpo. */
    private void portal(MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float t) {
        float abre = Ritual.entre(t, Ritual.PORTAL, Ritual.PORTAL + 30) * (1 - Ritual.entre(t, Ritual.RENACE, Ritual.RENACE + 12));
        if (abre <= 0) {
            return;
        }
        IVertexBuilder vb = Pincel.luz(buf, Pincel.PORTAL);
        float tam = 3.3F * abre;
        float f = abre;
        Pincel.cartel(ms, vb, cam, 0, 1.95, 0, tam, -t * 7F, 0.45F * f, 0.25F * f, 0.85F * f);
        Pincel.cartel(ms, vb, cam, 0, 1.95, 0, tam * 0.72F, t * 11F, 0.25F * f, 0.75F * f, 1.0F * f);
        IVertexBuilder halo = Pincel.luz(buf, Pincel.ONDA);
        Pincel.cartel(ms, halo, cam, 0, 1.95, 0, tam * 1.12F, 0, 0.5F * f, 0.8F * f, 1.0F * f);
    }

    /** El cuerpo que sale del altar hecho de luz y se vuelve piel. */
    private void cuerpo(AltarTile a, MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float t) {
        if (t < Ritual.CUERPO || t > Ritual.RENACE + 1) {
            return;
        }
        float sube = Ritual.entre(t, Ritual.CUERPO, Ritual.CUERPO + 50);
        float piel = Ritual.entre(t, Ritual.CUERPO + 35, Ritual.RENACE - 6);
        float luz = 1.0F - 0.75F * piel + 0.4F * Ritual.entre(t, Ritual.RENACE - 8, Ritual.RENACE);
        float brazos = Ritual.entre(t, Ritual.RENACE - 30, Ritual.RENACE);
        ms.pushPose();
        // de dentro del altar hasta parado sobre el cuenco (lo de abajo queda tapado por el altar)
        ms.translate(0, -0.95 + 1.9 * sube, 0);
        // gira despacio para que se vea de todos lados y queda de frente a la cámara
        ms.mulPose(Vector3f.YP.rotationDegrees(180F + (1 - sube) * 140F));
        ModeloJugador.dibujar(ms, buf, Pieles.piel(a.dueno, a.nombre, a.piel), Pieles.delgada(a.dueno), ModeloJugador.Postura.RENACE, t, brazos, 0, 0,
                Pincel.LUZ, 1, 1, 1, piel, 1F, luz, 0.55F, 0.92F, 1.0F);
        ms.popPose();
        // un halo de luz alrededor del cuerpo
        IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
        float f = sube * (0.6F + 0.2F * MathHelper.sin(t * 0.3F));
        Pincel.cartel(ms, halo, cam, 0, 0.9 + 1.9 * sube * 0.5, 0, 3.2F, 0, 0.18F * f, 0.45F * f, 0.55F * f);
    }

    /** La reliquia: sube del cuenco girando y, al final, entra al pecho del cuerpo. */
    private void reliquia(MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float t) {
        if (t > Ritual.RENACE) {
            return;
        }
        if (reliquia == null) {
            reliquia = ReliquiaItem.crear(java.util.UUID.randomUUID(), "");
        }
        float sube = Ritual.entre(t, 0, 30);
        float entra = Ritual.entre(t, Ritual.CUERPO + 30, Ritual.RENACE - 4);
        double y = 1.0 + 1.6 * sube + 0.1 * MathHelper.sin(t * 0.12F);
        y = MathHelper.lerp(entra, (float) y, 2.15F);
        float tam = 0.9F * (1 - entra * 0.85F);
        IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
        float late = 0.8F + 0.2F * MathHelper.sin(t * 0.5F);
        Pincel.cartel(ms, halo, cam, 0, y, 0, 1.6F * late * (1 - entra * 0.6F), 0, 0.25F, 0.75F, 0.9F);
        IVertexBuilder chispa = Pincel.luz(buf, Pincel.CHISPA);
        Pincel.cartel(ms, chispa, cam, 0, y, 0, 1.2F * late, t * 4F, 0.6F, 0.9F, 1F);
        ms.pushPose();
        ms.translate(0, y - 0.12, 0);
        ms.mulPose(Vector3f.YP.rotationDegrees(t * (4F + t * 0.06F)));
        ms.scale(tam, tam, tam);
        Minecraft.getInstance().getItemRenderer().renderStatic(reliquia, ItemCameraTransforms.TransformType.GROUND, Pincel.LUZ, OverlayTexture.NO_OVERLAY, ms,
                buf);
        ms.popPose();
    }

    /** ¡Renace!: destello y una onda que barre el suelo. */
    private void renace(MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float t) {
        if (t < Ritual.RENACE - 2 || t > Ritual.RENACE + 30) {
            return;
        }
        float p = Ritual.lineal(t, Ritual.RENACE, Ritual.RENACE + 22);
        float f = 1 - p;
        IVertexBuilder onda = Pincel.luz(buf, Pincel.ONDA);
        Pincel.suelo(ms, onda, 0.5F + 11F * p, 0.06F, 0, 0.9F * f, 0.85F * f, 0.55F * f);
        Pincel.suelo(ms, onda, 0.5F + 6F * p, 0.07F, 0, 0.5F * f, 0.9F * f, 1F * f);
        IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
        float d = 1 - Ritual.lineal(t, Ritual.RENACE, Ritual.RENACE + 10);
        Pincel.cartel(ms, halo, cam, 0, 1.2, 0, 7F * d + 1, 0, d, d, d * 0.9F);
        Pincel.cartel(ms, onda, cam, 0, 1.2, 0, 1 + 7F * p, 0, 0.8F * f, 0.9F * f, f);
    }

    /** Partículas de verdad (chispas que suben, fuego de alma en el círculo, polvo del suelo que se agrieta). */
    private void particulas(AltarTile a, World w, float t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || mc.level == null) {
            return;
        }
        Random r = w.random;
        double x = a.getBlockPos().getX() + 0.5, y = a.getBlockPos().getY(), z = a.getBlockPos().getZ() + 0.5;
        if (t > Ritual.CIRCULO && t < Ritual.RENACE && r.nextFloat() < 0.35F) {
            double ang = r.nextDouble() * Math.PI * 2, rad = 3.2 * Ritual.entre(t, Ritual.CIRCULO, Ritual.CIRCULO_FIN);
            w.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x + Math.cos(ang) * rad, y + 0.1, z + Math.sin(ang) * rad, 0, 0.03, 0);
        }
        if (t > Ritual.RAYO + 18 && t < Ritual.RENACE && r.nextFloat() < 0.5F) {
            w.addParticle(ParticleTypes.END_ROD, x + (r.nextDouble() - 0.5) * 0.8, y + 1 + r.nextDouble() * 2, z + (r.nextDouble() - 0.5) * 0.8,
                    (r.nextDouble() - 0.5) * 0.05, 0.05 + r.nextDouble() * 0.08, (r.nextDouble() - 0.5) * 0.05);
        }
        if (t > Ritual.CUERPO && t < Ritual.RENACE && r.nextFloat() < 0.3F) {
            double ang = r.nextDouble() * Math.PI * 2;
            w.addParticle(ParticleTypes.SOUL, x + Math.cos(ang) * 0.9, y + 1 + r.nextDouble() * 1.6, z + Math.sin(ang) * 0.9, -Math.cos(ang) * 0.03, 0.02,
                    -Math.sin(ang) * 0.03);
        }
        if (t > Ritual.RAYO + 15 && t < Ritual.RAYO + 25 && r.nextFloat() < 0.8F) {
            for (int i = 0; i < 3; i++) {
                double ang = r.nextDouble() * Math.PI * 2, rad = 0.5 + r.nextDouble() * 2.5;
                w.addParticle(ParticleTypes.LARGE_SMOKE, x + Math.cos(ang) * rad, y + 0.1, z + Math.sin(ang) * rad, Math.cos(ang) * 0.05, 0.02,
                        Math.sin(ang) * 0.05);
            }
        }
    }
}
