package com.renacer.cliente;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import com.renacer.altar.AltarTile;
import com.renacer.altar.Ritual;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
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
 * <li>sin ritual: las runas laten y un anillo de runas flota sobre el cuenco con chispas que le dan vueltas;</li>
 * <li>la reliquia (el alma) sube del cuenco y las runas se encienden;</li>
 * <li>un círculo de runas se abre en el suelo y llegan almas en espiral;</li>
 * <li>baja un rayo de luz del cielo;</li>
 * <li>el aire se agrieta y se abre una grieta a otra dimensión ({@link Grieta});</li>
 * <li>el alma vuela y entra en la grieta;</li>
 * <li>de la grieta sale el cuerpo nuevo, primero pequeño y hecho de luz, y se acerca hasta pararse sobre el altar mientras la luz se vuelve
 * su piel y los hilos de alma lo llenan;</li>
 * <li>la grieta se cierra de golpe y ¡renace!: destello, onda que barre el suelo y todo se apaga despacio.</li>
 * </ol>
 * Si el alma se compró, antes va la ofrenda del tótem ({@link #ofrenda}) y su reliquia baja del cielo en vez de salir del cuenco.
 */
public class AltarRenderer extends TileEntityRenderer<AltarTile> {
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
        // la ofrenda del tótem (alma comprada): el tiempo del ritual todavía va en negativo
        boolean ofrenda = a.enRitual() && a.comprada && t < 0;
        float o = ofrenda ? t + Ritual.OFRENDA : 0;
        // fuerza de las runas: laten despacio sin ritual; con ritual se encienden y al final se apagan; con la ofrenda se encienden en oro
        float runas = ritual ? Math.max(0.3F, Ritual.entre(t, 0, 25) * (1 - 0.7F * Ritual.entre(t, Ritual.RENACE + 10, Ritual.FIN)))
                : ofrenda ? 0.3F + 0.7F * Ritual.entre(o, 0, Ritual.OFRENDA_ROMPE) : 0.28F + 0.12F * MathHelper.sin(reloj * 0.06F);
        // las runas se vuelven violetas con la grieta y doradas al renacer (y con la ofrenda)
        float violeta = ritual ? Grieta.abierta(t) * 0.8F : 0F;
        float oro = ritual ? Math.max(Ritual.entre(t, Ritual.CIERRA - 10, Ritual.RENACE), a.comprada ? 1 - Ritual.entre(t, 0, 30) : 0)
                : ofrenda ? Ritual.entre(o, 0, Ritual.OFRENDA_LLEGA) : 0F;
        float rr = mezcla(0.35F, 0.62F, 1.0F, violeta, oro), rg = mezcla(0.9F, 0.42F, 0.8F, violeta, oro), rb = mezcla(1.0F, 1.0F, 0.35F, violeta, oro);
        runas(ms, buf, runas, rr, rg, rb);
        Quaternion cam = Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation();
        Vector3d c = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double cx = c.x - (a.getBlockPos().getX() + 0.5), cz = c.z - (a.getBlockPos().getZ() + 0.5);
        ms.pushPose();
        ms.translate(0.5, 0, 0.5);
        if (!ritual || t > Ritual.FIN - 20) {
            float vuelve = ritual ? Ritual.entre(t, Ritual.FIN - 20, Ritual.FIN) : 1F;
            reposo(ms, buf, cam, reloj, vuelve);
        }
        if (ofrenda) {
            ofrenda(ms, buf, cam, o, a, cx, cz);
        }
        if (ritual) {
            long semilla = a.getBlockPos().asLong();
            float apaga = 1 - Ritual.entre(t, Ritual.RENACE + 5, Ritual.FIN);
            circulo(ms, buf, t, apaga, violeta, oro);
            almas(ms, buf, cam, t, semilla);
            rayo(ms, buf, cam, t, cx, cz);
            Grieta.dibujar(ms, buf, cam, t, cx, cz, semilla);
            cuerpo(a, ms, buf, cam, t, cx, cz);
            hilos(ms, buf, cam, t, cx, cz, semilla);
            reliquia(ms, buf, cam, t, cx, cz, a.comprada);
            renace(ms, buf, cam, t);
        }
        ms.popPose();
        if (ofrenda) {
            particulasOfrenda(a, w, o);
        }
        if (ritual) {
            particulas(a, w, t, cx, cz);
            Pantalla.cercaDeRitual(a.getBlockPos(), t);
        }
    }

    // ------------------------------------------------------------------ la ofrenda del tótem (al comprar un alma)

    private static net.minecraft.item.ItemStack totem;

    /** El tótem (se crea la primera vez que se dibuja, no al cargar la clase). */
    private static net.minecraft.item.ItemStack totem() {
        if (totem == null) {
            totem = new net.minecraft.item.ItemStack(net.minecraft.item.Items.TOTEM_OF_UNDYING);
        }
        return totem;
    }

    /** Dónde va el tótem en el tiempo {@code o} de la ofrenda (respecto al centro de la base del altar). */
    private static Vector3d posTotem(AltarTile a, float o) {
        float k = Ritual.entre(o, 0, Ritual.OFRENDA_LLEGA);
        double x = MathHelper.lerp(k, a.ox, 0F), z = MathHelper.lerp(k, a.oz, 0F);
        double y;
        if (o < Ritual.OFRENDA_LLEGA) {
            // vuela en arco de la mano al cuenco
            y = MathHelper.lerp(k, a.oy, 1.9F) + Math.sin(Math.PI * Ritual.lineal(o, 0, Ritual.OFRENDA_LLEGA)) * 1.0;
        } else {
            y = 1.9 + 0.07 * Math.sin((o - Ritual.OFRENDA_LLEGA) * 0.35);
        }
        return new Vector3d(x, y, z);
    }

    /**
     * Pagar con el tótem: sale volando de la mano de quien pagó, flota sobre el cuenco girando cada vez más rápido con un halo dorado, se
     * agrieta (tiembla) y se rompe en un destello dorado; una luz dorada sube al cielo a llamar al alma.
     */
    private void ofrenda(MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float o, AltarTile a, double cx, double cz) {
        if (o < Ritual.OFRENDA_ROMPE) {
            Vector3d p = posTotem(a, o);
            double x = p.x, y = p.y, z = p.z;
            float tiembla = Ritual.entre(o, Ritual.OFRENDA_ROMPE - 8, Ritual.OFRENDA_ROMPE);
            if (tiembla > 0) {
                Random r = new Random((long) (o * 7));
                x += (r.nextFloat() - 0.5F) * 0.08F * tiembla;
                y += (r.nextFloat() - 0.5F) * 0.08F * tiembla;
                z += (r.nextFloat() - 0.5F) * 0.08F * tiembla;
            }
            float brillo = Ritual.entre(o, 6, Ritual.OFRENDA_ROMPE);
            float late = 0.8F + 0.2F * MathHelper.sin(o * 0.6F);
            IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
            Pincel.cartel(ms, halo, cam, x, y, z, (1.0F + 2.4F * brillo + 0.8F * tiembla) * late, o * 3F, 0.95F * brillo * late, 0.72F * brillo * late,
                    0.25F * brillo * late);
            // gira cada vez más rápido
            float giro = o * 9F + 14F * Math.max(0, o - Ritual.OFRENDA_LLEGA) * Ritual.entre(o, Ritual.OFRENDA_LLEGA, Ritual.OFRENDA_ROMPE);
            float esc = 1.15F + 0.15F * tiembla + 0.06F * MathHelper.sin(o * 0.8F) * brillo;
            ms.pushPose();
            ms.translate(x, y, z);
            ms.mulPose(Vector3f.YP.rotationDegrees(giro));
            ms.scale(esc, esc, esc);
            Minecraft.getInstance().getItemRenderer().renderStatic(totem(), net.minecraft.client.renderer.model.ItemCameraTransforms.TransformType.FIXED,
                    Pincel.LUZ, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, ms, buf);
            ms.popPose();
        }
        if (o >= Ritual.OFRENDA_ROMPE - 1) {
            // se rompe: destello y onda dorados, y la luz que sube al cielo
            float p = Ritual.lineal(o, Ritual.OFRENDA_ROMPE, Ritual.OFRENDA);
            float f = 1 - p;
            IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
            Pincel.cartel(ms, halo, cam, 0, 1.9, 0, 1.5F + 7F * p, 0, 1.0F * f, 0.8F * f, 0.3F * f);
            IVertexBuilder onda = Pincel.luz(buf, Pincel.ONDA);
            Pincel.cartel(ms, onda, cam, 0, 1.9, 0, 0.5F + 5.5F * p, 0, 0.9F * f, 0.7F * f, 0.25F * f);
            IVertexBuilder rayo = Pincel.luz(buf, Pincel.RAYO);
            float arriba = 1.9F + 60F * Ritual.entre(o, Ritual.OFRENDA_ROMPE, Ritual.OFRENDA_ROMPE + 5);
            float apaga = 1 - Ritual.lineal(o, Ritual.OFRENDA_ROMPE + 3, Ritual.OFRENDA);
            Pincel.columna(ms, rayo, 1.9F, arriba, 0.6F, cx, cz, o * 0.2F, 1.0F * apaga, 0.8F * apaga, 0.3F * apaga);
        }
    }

    /** Chispas del tótem que va dejando al volar (no pegadas a la cámara: de cerca se ven enormes). */
    private void particulasOfrenda(AltarTile a, World w, float o) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || o >= Ritual.OFRENDA_ROMPE) {
            return;
        }
        Random r = w.random;
        Vector3d p = posTotem(a, o);
        double x = a.getBlockPos().getX() + 0.5 + p.x, y = a.getBlockPos().getY() + p.y, z = a.getBlockPos().getZ() + 0.5 + p.z;
        if (mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(x, y, z) < 2.5 * 2.5) {
            return;
        }
        if (r.nextFloat() < 0.35F) {
            w.addParticle(ParticleTypes.TOTEM_OF_UNDYING, x + (r.nextDouble() - 0.5) * 0.4, y + (r.nextDouble() - 0.5) * 0.4, z + (r.nextDouble() - 0.5) * 0.4,
                    0, 0.01, 0);
        }
    }

    private static float mezcla(float base, float violeta, float oro, float kv, float ko) {
        return MathHelper.lerp(ko, MathHelper.lerp(kv, base, violeta), oro);
    }

    // ------------------------------------------------------------------ el altar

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

    /** Sin ritual: un anillo de runas flota sobre el cuenco, girando, con chispas que le dan vueltas. */
    private void reposo(MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float reloj, float f) {
        if (f <= 0.01F) {
            return;
        }
        float late = (0.75F + 0.25F * MathHelper.sin(reloj * 0.07F)) * f;
        float y = 1.32F + 0.05F * MathHelper.sin(reloj * 0.05F);
        IVertexBuilder anillo = Pincel.luz(buf, Pincel.CIRCULO);
        Pincel.suelo(ms, anillo, 0.62F, y, reloj * 1.1F, 0.16F * late, 0.5F * late, 0.62F * late);
        Pincel.suelo(ms, anillo, 0.38F, y + 0.18F, -reloj * 1.8F, 0.1F * late, 0.35F * late, 0.45F * late);
        IVertexBuilder chispa = Pincel.luz(buf, Pincel.CHISPA);
        for (int i = 0; i < 3; i++) {
            double ang = reloj * 0.06 + i * Math.PI * 2 / 3;
            double yy = 1.15 + 0.25 * Math.sin(reloj * 0.04 + i * 2.1);
            Pincel.cartel(ms, chispa, cam, Math.cos(ang) * 0.5, yy, Math.sin(ang) * 0.5, 0.28F, reloj * 6F, 0.35F * late, 0.85F * late, late);
        }
        IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
        Pincel.cartel(ms, halo, cam, 0, 1.25, 0, 1.6F, 0, 0.06F * late, 0.2F * late, 0.25F * late);
    }

    // ------------------------------------------------------------------ el ritual

    /** El círculo de runas que se abre en el suelo. */
    private void circulo(MatrixStack ms, IRenderTypeBuffer buf, float t, float apaga, float violeta, float oro) {
        float abre = Ritual.entre(t, Ritual.CIRCULO, Ritual.CIRCULO_FIN);
        if (abre <= 0) {
            return;
        }
        float late = 0.85F + 0.15F * MathHelper.sin(t * 0.25F);
        float f = abre * apaga * late;
        // al renacer el círculo se abre más y se apaga
        float extra = 1 + 0.35F * Ritual.entre(t, Ritual.RENACE, Ritual.RENACE + 20);
        float r = mezcla(0.25F, 0.55F, 1.0F, violeta, oro) * f, g = mezcla(0.75F, 0.3F, 0.78F, violeta, oro) * f, b = mezcla(1.0F, 1.0F, 0.3F, violeta, oro) * f;
        // gira más rápido mientras la grieta está abierta
        float vel = 1 + 2.5F * violeta;
        IVertexBuilder vb = Pincel.luz(buf, Pincel.CIRCULO);
        Pincel.suelo(ms, vb, 3.4F * abre * extra, 0.03F, t * 0.6F * vel, r, g, b);
        Pincel.suelo(ms, vb, 1.7F * abre * extra, 0.04F, -t * 1.4F * vel, r * 0.8F, g * 0.8F, b * 0.8F);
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

    /** El rayo de luz que baja del cielo (se adelgaza mientras la grieta está abierta y se va al renacer). */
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
        float delgado = 1 - 0.6F * Grieta.abierta(t);
        float ancho = (0.7F + 0.6F * Ritual.entre(t, Ritual.CIERRA, Ritual.RENACE)) * golpe * delgado;
        IVertexBuilder vb = Pincel.luz(buf, Pincel.RAYO);
        Pincel.columna(ms, vb, abajo, arriba, ancho * 2.2F, cx, cz, t * 0.05F, 0.12F * late, 0.40F * late, 0.55F * late);
        Pincel.columna(ms, vb, abajo, arriba, ancho, cx, cz, t * 0.09F, 0.55F * late, 0.85F * late, 1.0F * late);
        // donde pega (antes de que se abra la grieta)
        float pega = (1 - Ritual.entre(t, Ritual.GRIETA, Ritual.ABRE)) * (baja > 0.9F ? 1 : 0);
        if (pega > 0.01F) {
            IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
            Pincel.cartel(ms, halo, cam, 0, 1.3, 0, 3.5F * golpe, 0, 0.25F * late * pega, 0.6F * late * pega, 0.75F * late * pega);
        }
    }

    /** Dónde queda (respecto al centro del altar) un punto del marco de la grieta: x a lo ancho, y alto, z hacia la cámara. */
    private static Vector3d enGrieta(double cx, double cz, double x, double y, double z) {
        double g = Math.toRadians(Grieta.giro(cx, cz));
        double cos = Math.cos(g), sin = Math.sin(g);
        double zz = z - Grieta.ATRAS;
        return new Vector3d(x * cos + zz * sin, y, -x * sin + zz * cos);
    }

    /** Qué tanto ha salido el cuerpo (0..1) y su tamaño. */
    private static float sale(float t) {
        return Ritual.frena(t, Ritual.CUERPO, Ritual.CUERPO + 46);
    }

    private static float tamCuerpo(float t) {
        // empieza pequeño, lejos en el infinito, y se acerca cada vez más rápido
        float k = Ritual.entre(t, Ritual.CUERPO, Ritual.CUERPO + 52);
        return 0.1F + 0.9F * k;
    }

    /** Qué tanto se acerca el cuerpo desde la grieta hasta pararse sobre el altar (0..1). */
    private static float baja(float t) {
        return Ritual.entre(t, Ritual.CUERPO + 18, Ritual.CUERPO + 58);
    }

    /** Altura de los pies del cuerpo. */
    private static float pies(float t) {
        float s = tamCuerpo(t);
        return MathHelper.lerp(baja(t), Grieta.ALTO - 0.95F * s, 0.95F) + 0.04F * MathHelper.sin(t * 0.2F) * (1 - Ritual.entre(t, Ritual.CIERRA, Ritual.RENACE));
    }

    /** Qué tan adelante de la grieta va (en el marco de la grieta, z hacia la cámara). */
    private static float adelante(float t) {
        return 0.07F + (Grieta.ATRAS - 0.07F) * baja(t);
    }

    /** El cuerpo que sale de la grieta: primero pequeño, hecho de luz y lejos (en el infinito); se acerca, crece y la luz se vuelve su piel. */
    private void cuerpo(AltarTile a, MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float t, double cx, double cz) {
        if (t < Ritual.CUERPO || t > Ritual.RENACE + 1) {
            return;
        }
        float s = tamCuerpo(t);
        float aparece = Ritual.entre(t, Ritual.CUERPO, Ritual.CUERPO + 8);
        float piel = Ritual.entre(t, Ritual.CUERPO + 26, Ritual.RENACE - 10);
        // hecho de luz de alma (cian), más tenue mientras está lejos; al final brilla de nuevo justo antes de renacer
        float luz = (0.62F - 0.5F * piel + 0.45F * Ritual.entre(t, Ritual.RENACE - 8, Ritual.RENACE)) * aparece * (0.45F + 0.55F * s);
        float brazos = Ritual.entre(t, Ritual.RENACE - 34, Ritual.RENACE - 2);
        ms.pushPose();
        ms.mulPose(Vector3f.YP.rotationDegrees(Grieta.giro(cx, cz)));
        ms.translate(0, pies(t), -Grieta.ATRAS + adelante(t));
        // de frente a la cámara; al principio viene un poco inclinado hacia atrás, como si flotara
        ms.mulPose(Vector3f.YP.rotationDegrees(180F));
        ms.mulPose(Vector3f.XP.rotationDegrees(-14F * (1 - baja(t))));
        ms.scale(s, s, s);
        ModeloJugador.dibujar(ms, buf, Pieles.piel(a.dueno, a.nombre, a.piel), Pieles.delgada(a.dueno), ModeloJugador.Postura.RENACE, t, brazos, 0, 0,
                Pincel.LUZ, 1, 1, 1, piel, 1F, luz, 0.4F, 0.8F, 1.0F);
        ms.popPose();
        // un halo de luz alrededor del cuerpo
        Vector3d centro = enGrieta(cx, cz, 0, pies(t) + 0.95F * s, adelante(t));
        IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
        float f = aparece * (0.55F + 0.2F * MathHelper.sin(t * 0.3F));
        Pincel.cartel(ms, halo, cam, centro.x, centro.y, centro.z, 3.4F * s, 0, 0.2F * f, 0.42F * f, 0.6F * f);
    }

    /** Hilos de alma: chispas que salen de las orillas de la grieta y entran al cuerpo mientras se forma. */
    private void hilos(MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float t, double cx, double cz, long semilla) {
        if (t < Ritual.CUERPO || t > Ritual.RENACE - 2) {
            return;
        }
        float fuerza = Ritual.entre(t, Ritual.CUERPO, Ritual.CUERPO + 10) * (1 - Ritual.entre(t, Ritual.RENACE - 12, Ritual.RENACE - 2));
        float s = tamCuerpo(t);
        Vector3d destino = enGrieta(cx, cz, 0, pies(t) + 0.95F * s, adelante(t));
        IVertexBuilder vb = Pincel.luz(buf, Pincel.HALO);
        Random r = new Random(semilla * 7 + 3);
        for (int i = 0; i < 14; i++) {
            float desfase = r.nextFloat();
            float lado = r.nextBoolean() ? 1 : -1;
            float yy = (r.nextFloat() - 0.5F) * 2.8F;
            float vel = 0.018F + r.nextFloat() * 0.014F;
            for (int k = 0; k < 4; k++) {
                float p = ((t - k * 1.2F - Ritual.CUERPO) * vel + desfase) % 1F;
                if (p < 0) {
                    continue;
                }
                // de la orilla hacia el cuerpo, en curva
                float q = p * p;
                Vector3d desde = enGrieta(cx, cz, lado * (0.55 + 0.2 * Math.sin(i)), Grieta.ALTO + yy, 0.02);
                double x = MathHelper.lerp(q, desde.x, destino.x) + Math.sin(p * Math.PI) * lado * 0.35 * Math.cos(Math.toRadians(Grieta.giro(cx, cz)));
                double y = MathHelper.lerp(q, desde.y, destino.y) + Math.sin(p * Math.PI * 2) * 0.15;
                double z = MathHelper.lerp(q, desde.z, destino.z);
                float f = fuerza * Math.min(1F, p * 6F) * (1 - k / 4F) * (p > 0.9F ? (1 - p) * 10 : 1);
                Pincel.cartel(ms, vb, cam, x, y, z, 0.32F * (1 - k * 0.15F), 0, 0.45F * f, 0.8F * f, f);
            }
        }
    }

    /**
     * La reliquia (el alma): sube del cuenco, flota frente a la grieta y vuela hacia adentro. Si el alma se compró ({@code comprada}), su
     * reliquia llega volando del cielo, con una estela de luz, y se posa sobre el cuenco con un destello.
     */
    private void reliquia(MatrixStack ms, IRenderTypeBuffer buf, Quaternion cam, float t, double cx, double cz, boolean comprada) {
        if (t > Ritual.ABSORBE_FIN + 14) {
            return;
        }
        if (comprada && t < Ritual.LLEGA + 10) {
            // al llegar: un destello azul sobre el cuenco
            float f = Ritual.entre(t, Ritual.LLEGA - 2, Ritual.LLEGA) * (1 - Ritual.lineal(t, Ritual.LLEGA, Ritual.LLEGA + 10));
            if (f > 0.01F) {
                IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
                Pincel.cartel(ms, halo, cam, 0, 2.25, 0, 3.2F * f, 0, 0.3F * f, 0.75F * f, f);
            }
        }
        if (comprada && t < Ritual.LLEGA) {
            // muy arriba, como una estrella (mientras al que pagó le sale el tótem); luego cae cada vez más rápido, con su estela
            float cae = Ritual.lineal(t, Ritual.CAE, Ritual.LLEGA);
            float y = MathHelper.lerp(cae * cae, 44F, 2.25F) + (cae <= 0 ? 0.3F * MathHelper.sin(t * 0.25F) : 0F);
            IVertexBuilder estela = Pincel.luz(buf, Pincel.RAYO);
            float largo = 1.2F + 22F * cae;
            Pincel.columna(ms, estela, y, y + largo, 1.1F, cx, cz, t * 0.2F, 0.16F, 0.45F, 0.75F);
            Pincel.columna(ms, estela, y, y + largo * 0.75F, 0.4F, cx, cz, t * 0.3F, 0.6F, 0.9F, 1.0F);
            // brilla como una estrella: así se ve aunque esté muy arriba
            IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
            float late = 0.75F + 0.25F * MathHelper.sin(t * 0.4F);
            float tamHalo = (3.6F + 0.18F * y) * late;
            Pincel.cartel(ms, halo, cam, 0, y, 0, tamHalo, t * 2F, 0.25F * late, 0.65F * late, 1.0F * late);
            ms.pushPose();
            ms.translate(0, y, 0);
            ms.mulPose(Vector3f.YP.rotationDegrees(t * 18F));
            Reliquia3D.dibujar(ms, buf, cam, t * 2, 1.05F + 0.035F * y, 1.3F);
            ms.popPose();
            return;
        }
        if (t <= Ritual.ABSORBE_FIN) {
            float sube = comprada ? 1F : Ritual.entre(t, 0, 34);
            double y = 1.0 + 1.25 * sube + 0.09 * MathHelper.sin(t * 0.12F);
            float entra = Ritual.entre(t, Ritual.ABSORBE, Ritual.ABSORBE_FIN);
            double x = 0, z = 0;
            if (entra > 0) {
                // en espiral hacia el centro de la grieta
                Vector3d g = enGrieta(cx, cz, 0.25 * Math.sin(entra * 9) * (1 - entra), Grieta.ALTO, -0.15);
                x = MathHelper.lerp(entra, 0, (float) g.x);
                y = MathHelper.lerp(entra, (float) y, (float) g.y);
                z = MathHelper.lerp(entra, 0, (float) g.z);
            }
            float tam = 1.05F * (1 - entra * 0.9F) * (0.25F + 0.75F * sube);
            float brillo = 0.4F + 0.6F * Ritual.entre(t, Ritual.GRIETA, Ritual.ABSORBE) + entra;
            ms.pushPose();
            ms.translate(x, y, z);
            ms.mulPose(Vector3f.YP.rotationDegrees(t * entra * 12F));
            Reliquia3D.dibujar(ms, buf, cam, t * (1 + entra * 3), tam, Math.min(1.5F, brillo));
            ms.popPose();
        }
        // al entrar, la grieta se ilumina de golpe
        float destello = Ritual.entre(t, Ritual.ABSORBE_FIN - 3, Ritual.ABSORBE_FIN) * (1 - Ritual.lineal(t, Ritual.ABSORBE_FIN, Ritual.ABSORBE_FIN + 14));
        if (destello > 0.01F) {
            Vector3d g = enGrieta(cx, cz, 0, Grieta.ALTO, 0.05);
            IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
            Pincel.cartel(ms, halo, cam, g.x, g.y, g.z, 6.5F * destello, 0, 0.75F * destello, 0.55F * destello, destello);
            IVertexBuilder onda = Pincel.luz(buf, Pincel.ONDA);
            float p = Ritual.lineal(t, Ritual.ABSORBE_FIN - 2, Ritual.ABSORBE_FIN + 14);
            Pincel.cartel(ms, onda, cam, g.x, g.y, g.z, 0.5F + 6F * p, 0, 0.6F * (1 - p), 0.5F * (1 - p), 1 - p);
        }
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
        Pincel.suelo(ms, onda, 0.5F + 6F * p, 0.07F, 0, 0.6F * f, 0.45F * f, 1F * f);
        IVertexBuilder halo = Pincel.luz(buf, Pincel.HALO);
        float d = 1 - Ritual.lineal(t, Ritual.RENACE, Ritual.RENACE + 10);
        Pincel.cartel(ms, halo, cam, 0, 1.9, 0, 7F * d + 1, 0, d, d, d * 0.9F);
        Pincel.cartel(ms, onda, cam, 0, 1.9, 0, 1 + 7F * p, 0, 0.8F * f, 0.9F * f, f);
    }

    /** Partículas de verdad: fuego de alma en el círculo, chispas en el rayo, la grieta que chupa y escupe luz, almas alrededor del cuerpo. */
    private void particulas(AltarTile a, World w, float t, double cx, double cz) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || mc.level == null) {
            return;
        }
        Random r = w.random;
        double x = a.getBlockPos().getX() + 0.5, y = a.getBlockPos().getY(), z = a.getBlockPos().getZ() + 0.5;
        // la reliquia comprada va dejando chispas al caer
        if (a.comprada && t > Ritual.CAE && t < Ritual.LLEGA && r.nextFloat() < 0.6F) {
            float cae = Ritual.lineal(t, Ritual.CAE, Ritual.LLEGA);
            double ry = y + MathHelper.lerp(cae * cae, 44F, 2.25F);
            w.addParticle(r.nextBoolean() ? ParticleTypes.END_ROD : ParticleTypes.SOUL_FIRE_FLAME, x + (r.nextDouble() - 0.5) * 0.5, ry + r.nextDouble() * 1.5,
                    z + (r.nextDouble() - 0.5) * 0.5, 0, 0.02, 0);
        }
        if (t > Ritual.CIRCULO && t < Ritual.RENACE && r.nextFloat() < 0.35F) {
            double ang = r.nextDouble() * Math.PI * 2, rad = 3.2 * Ritual.entre(t, Ritual.CIRCULO, Ritual.CIRCULO_FIN);
            w.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x + Math.cos(ang) * rad, y + 0.1, z + Math.sin(ang) * rad, 0, 0.03, 0);
        }
        if (t > Ritual.RAYO + 18 && t < Ritual.GRIETA && r.nextFloat() < 0.5F) {
            w.addParticle(ParticleTypes.END_ROD, x + (r.nextDouble() - 0.5) * 0.8, y + 1 + r.nextDouble() * 2, z + (r.nextDouble() - 0.5) * 0.8,
                    (r.nextDouble() - 0.5) * 0.05, 0.05 + r.nextDouble() * 0.08, (r.nextDouble() - 0.5) * 0.05);
        }
        if (t > Ritual.RAYO + 15 && t < Ritual.RAYO + 25 && r.nextFloat() < 0.8F) {
            for (int i = 0; i < 3; i++) {
                double ang = r.nextDouble() * Math.PI * 2, rad = 0.5 + r.nextDouble() * 2.5;
                w.addParticle(ParticleTypes.CLOUD, x + Math.cos(ang) * rad, y + 0.1, z + Math.sin(ang) * rad, Math.cos(ang) * 0.08, 0.02,
                        Math.sin(ang) * 0.08);
            }
        }
        // la grieta: al partirse salta luz; abierta, chupa partículas de portal y escupe partículas moradas
        float abierta = Grieta.abierta(t);
        if (t > Ritual.GRIETA && t < Ritual.GRIETA + 14) {
            for (int i = 0; i < 2; i++) {
                Vector3d p = enGrieta(cx, cz, (r.nextDouble() - 0.5) * 0.2, Grieta.ALTO + (r.nextDouble() - 0.5) * 3.4 * Grieta.largo(t), 0.05);
                w.addParticle(ParticleTypes.END_ROD, x + p.x, y + p.y, z + p.z, (r.nextDouble() - 0.5) * 0.12, (r.nextDouble() - 0.5) * 0.06,
                        (r.nextDouble() - 0.5) * 0.12);
            }
        }
        if (abierta > 0.1F && t < Ritual.RENACE) {
            Vector3d centro = enGrieta(cx, cz, 0, Grieta.ALTO, 0);
            if (r.nextFloat() < 0.9F) {
                // el portal "chupa": la partícula va de afuera hacia el centro
                double ang = r.nextDouble() * Math.PI * 2;
                double d = 1.5 + r.nextDouble() * 1.5;
                w.addParticle(ParticleTypes.PORTAL, x + centro.x, y + centro.y, z + centro.z, Math.cos(ang) * d, (r.nextDouble() - 0.5) * 3,
                        Math.sin(ang) * d);
            }
            if (r.nextFloat() < 0.6F) {
                Vector3d p = enGrieta(cx, cz, (r.nextDouble() - 0.5) * 1.2 * abierta, Grieta.ALTO + (r.nextDouble() - 0.5) * 3.0, 0.05);
                w.addParticle(ParticleTypes.REVERSE_PORTAL, x + p.x, y + p.y, z + p.z, (r.nextDouble() - 0.5) * 0.04, 0.02, (r.nextDouble() - 0.5) * 0.04);
            }
        }
        if (t > Ritual.CUERPO + 20 && t < Ritual.RENACE && r.nextFloat() < 0.3F) {
            double ang = r.nextDouble() * Math.PI * 2;
            // (las partículas de alma normales se ven oscuras de noche: estas brillan solas)
            w.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x + Math.cos(ang) * 0.9, y + 1 + r.nextDouble() * 1.6, z + Math.sin(ang) * 0.9, -Math.cos(ang) * 0.03,
                    0.02, -Math.sin(ang) * 0.03);
        }
    }
}
