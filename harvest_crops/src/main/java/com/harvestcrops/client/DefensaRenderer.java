package com.harvestcrops.client;

import com.axeliscore.anim.Geo;
import com.axeliscore.anim.Pose;
import com.axeliscore.anim.client.GeoAssets;
import com.axeliscore.anim.client.GeoRenderer;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.CoreBER;
import com.axeliscore.plat.client.Draw;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.defensa.Defensa;
import com.harvestcrops.defensa.DefensaBE;
import com.harvestcrops.enemigo.Enemigo;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * (Cliente) Las defensas: la cabeza gira hacia la plaga más cercana (si no hay, vigila de un lado a otro), el cañón sube y baja, al
 * disparar da un culatazo y sale el fogonazo. El espantapájaros se mece con el viento.
 */
public class DefensaRenderer extends CoreBER<DefensaBE> {
    private static final Map<Geo, Pose> POSES = new IdentityHashMap<>();
    private static final Map<Geo, GeoRenderer.Frame> FRAMES = new IdentityHashMap<>();

    public DefensaRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    protected void draw(DefensaBE be, float partial, PoseStack ps, Draw d, int light, int overlay) {
        Level l = be.getLevel();
        if (l == null) {
            return;
        }
        Defensa tipo = be.tipo();
        ResourceLocation geoId = Ids.rl(HarvestCrops.MODID, "geo/defensa/" + tipo.id + ".geo.json");
        Geo geo = GeoAssets.geo(geoId);
        if (geo == null || geo.bones.length == 0) {
            return;
        }
        Pose pose = POSES.computeIfAbsent(geo, g -> new Pose(g.bones.length));
        GeoRenderer.Frame f = FRAMES.computeIfAbsent(geo, GeoRenderer.Frame::new);
        pose.reset();
        long now = l.getGameTime();
        float t = now + partial;
        if (tipo == Defensa.ESPANTAPAJAROS) {
            float viento = (float) (Math.sin(t * 0.05 + be.getBlockPos().asLong() % 13) * 0.05);
            pose.addRot(geo.bone("cuerpo"), 0, 0, viento);
            pose.addRot(geo.bone("cabeza"), viento * 0.6F, (float) Math.sin(t * 0.021) * 0.25F, 0);
        } else {
            apuntar(be, l, tipo, t, now);
            float giro = Mth.lerp(partial, be.giroAntes, be.giro), altura = Mth.lerp(partial, be.alturaAntes, be.altura);
            // la cabeza mira hacia "giro" (grados de Minecraft); el cañón sube "altura" grados
            pose.addRot(geo.bone("cabeza"), 0, (float) Math.toRadians(giro - 180F), 0);
            pose.addRot(geo.bone("canon"), (float) Math.toRadians(-altura), 0, 0);
            float desde = t - be.disparo;
            boolean fuego = be.disparo >= 0 && desde >= 0 && desde < 2.5F;
            int fog = geo.bone("fogonazo");
            if (fog >= 0) {
                pose.hide(fog, !fuego);
                if (fuego) {
                    float s = 0.8F + (float) Math.random() * 0.6F;
                    pose.mulScale(fog, s, s, s);
                }
            }
            if (be.disparo >= 0 && desde >= 0 && desde < 6) {
                float k = 1 - desde / 6F;
                pose.addPos(geo.bone("canon"), 0, 0, k * k * 1.6F);
            }
        }
        ps.pushPose();
        ps.translate(0.5F, 0F, 0.5F);
        ps.scale(-1F, -1F, 1F);
        ps.translate(0F, -1.501F, 0F);
        GeoRenderer.compute(geo, pose, ps, f);
        ResourceLocation tex = Ids.rl(HarvestCrops.MODID, "textures/block/" + tipo.id + ".png");
        GeoRenderer.draw(geo, pose, f, d.cutout(tex), GeoRenderer.Pass.NORMAL, light, overlay, 0xFFFFFFFF);
        GeoRenderer.draw(geo, pose, f, d.glow(tex), GeoRenderer.Pass.GLOW, 0xF000F0, overlay, 0xFFFFFFFF);
        ps.popPose();
    }

    /** Hacia dónde mira (una vez por tick): al disparar, hacia el disparo; si hay plaga cerca, hacia ella; si no, vigila. */
    private static void apuntar(DefensaBE be, Level l, Defensa tipo, float t, long now) {
        if (be.visto == now) {
            return;
        }
        be.visto = now;
        be.giroAntes = be.giro;
        be.alturaAntes = be.altura;
        float metaGiro, metaAltura;
        float minimo = tipo == Defensa.MORTERO ? 40F : -10F;
        if (be.disparo >= 0 && now - be.disparo < 20) {
            metaGiro = be.giroDisparo;
            metaAltura = Math.max(minimo, be.alturaDisparo);
        } else {
            Vec3 c = Vec3.atBottomCenterOf(be.getBlockPos()).add(0, 1, 0);
            float r = tipo.alcance;
            LivingEntity mejor = null;
            double md = r * r;
            for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(c.x - r, c.y - r, c.z - r, c.x + r, c.y + r, c.z + r),
                    x -> x instanceof Enemigo && x.isAlive())) {
                double dd = e.distanceToSqr(c);
                if (dd < md) {
                    md = dd;
                    mejor = e;
                }
            }
            if (mejor != null) {
                Vec3 a = mejor.position().add(0, mejor.getBbHeight() * 0.5, 0).subtract(c);
                metaGiro = (float) Math.toDegrees(Math.atan2(-a.x, a.z));
                metaAltura = Math.max(minimo, (float) Math.toDegrees(Math.atan2(a.y, Math.sqrt(a.x * a.x + a.z * a.z))));
            } else {
                metaGiro = (float) (Math.sin(t * 0.012 + be.getBlockPos().asLong() % 7) * 70);
                metaAltura = tipo == Defensa.MORTERO ? 45F : 5F;
            }
        }
        be.giro += Mth.wrapDegrees(metaGiro - be.giro) * 0.25F;
        be.altura += (metaAltura - be.altura) * 0.25F;
    }
}
