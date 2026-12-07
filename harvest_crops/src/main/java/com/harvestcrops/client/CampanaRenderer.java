package com.harvestcrops.client;

import com.axeliscore.anim.Geo;
import com.axeliscore.anim.Pose;
import com.axeliscore.anim.client.GeoAssets;
import com.axeliscore.anim.client.GeoRenderer;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.CoreBER;
import com.axeliscore.plat.client.Draw;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.granja.CampanaBE;
import com.harvestcrops.net.MsgGranja;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * (Cliente) La campana que cuelga del poste: se mece con el viento y, cuando la tocan, da un buen bandazo que se va apagando (más fuerte
 * cuando empieza una oleada), con el badajo atrasado. Durante una oleada se mueve inquieta todo el tiempo.
 */
public class CampanaRenderer extends CoreBER<CampanaBE> {
    public static final ResourceLocation GEO = Ids.rl(HarvestCrops.MODID, "geo/campana_granja.geo.json");
    public static final ResourceLocation TEX = Ids.rl(HarvestCrops.MODID, "textures/block/campana_granja_campana.png");
    private static Geo visto;
    private static Pose pose;
    private static GeoRenderer.Frame frame;

    public CampanaRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    protected void draw(CampanaBE be, float partial, PoseStack ps, Draw d, int light, int overlay) {
        Level l = be.getLevel();
        Geo geo = GeoAssets.geo(GEO);
        if (l == null || geo == null || geo.bones.length == 0) {
            return;
        }
        if (geo != visto) {
            visto = geo;
            pose = new Pose(geo.bones.length);
            frame = new GeoRenderer.Frame(geo);
        }
        pose.reset();
        float t = l.getGameTime() + partial;
        long semilla = be.getBlockPos().asLong();
        // viento: un vaivén lento y chiquito
        float giro = (float) (Math.sin(t * 0.045 + semilla % 7) * 0.05 + Math.sin(t * 0.11 + semilla % 5) * 0.02);
        // durante una oleada está inquieta
        MsgGranja m = HudGranja.actual();
        if (m != null && m.estado() == 2 && m.x() == be.getBlockPos().getX() && m.y() == be.getBlockPos().getY() && m.z() == be.getBlockPos()
                .getZ()) {
            giro += (float) Math.sin(t * 0.32) * 0.12F;
        }
        // el toque: un bandazo que se apaga
        float badajo = 0;
        if (be.toque >= 0) {
            float dt = t - be.toque;
            if (dt >= 0 && dt < 160) {
                float fuerza = be.fuerza >= 2 ? 0.95F : be.fuerza == 1 ? 0.6F : 0.22F;
                float apaga = (float) Math.exp(-dt / 45.0);
                giro += (float) Math.sin(dt * 0.33) * fuerza * apaga;
                // el badajo va atrasado y pega del otro lado
                badajo = (float) Math.sin(dt * 0.33 - 0.9) * fuerza * 0.9F * apaga;
            }
        }
        int yugo = geo.bone("yugo");
        if (yugo >= 0) {
            pose.addRot(yugo, giro, 0, 0);
        }
        int bad = geo.bone("badajo");
        if (bad >= 0) {
            pose.addRot(bad, badajo - giro * 0.4F, 0, 0);
        }
        ps.pushPose();
        ps.translate(0.5F, 0F, 0.5F);
        // mira hacia su zona (igual que el armazón del bloque)
        net.minecraft.core.Direction frente = be.getBlockState().hasProperty(com.harvestcrops.granja.CampanaBlock.FRENTE)
                ? be.getBlockState().getValue(com.harvestcrops.granja.CampanaBlock.FRENTE) : net.minecraft.core.Direction.SOUTH;
        ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-frente.toYRot()));
        ps.scale(-1F, -1F, 1F);
        ps.translate(0F, -1.501F, 0F);
        GeoRenderer.compute(geo, pose, ps, frame);
        GeoRenderer.draw(geo, pose, frame, d.cutout(TEX), GeoRenderer.Pass.NORMAL, light, overlay, 0xFFFFFFFF);
        GeoRenderer.draw(geo, pose, frame, d.glow(TEX), GeoRenderer.Pass.GLOW, 0xF000F0, overlay, 0xFFFFFFFF);
        ps.popPose();
    }
}
