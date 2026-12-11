package com.axeliscore.cofre.client;

import com.axeliscore.anim.Geo;
import com.axeliscore.anim.Pose;
import com.axeliscore.anim.client.GeoAssets;
import com.axeliscore.anim.client.GeoRenderer;
import com.axeliscore.cofre.CofreReforzadoBE;
import com.axeliscore.cofre.CofreReforzadoBlock;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.CoreBER;
import com.axeliscore.plat.client.Draw;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

/**
 * (Cliente) Dibuja el cofre reforzado: el cofre de siempre con herrajes del metal de su placa, con la tapa que se abre cuando alguien
 * lo usa, y en el frente la etiqueta de lo que más guarda. Un cofre doble es un solo modelo de dos bloques que dibuja la mitad
 * izquierda (la otra solo dibuja su etiqueta).
 */
public class CofreRenderer extends CoreBER<CofreReforzadoBE> {
    /** Un modelo con lo que necesita para dibujarse (se arma una vez y se vuelve a armar si se recargan los recursos). */
    private static final class Molde {
        final ResourceLocation id;
        final ResourceLocation[] texturas = new ResourceLocation[CofreReforzadoBlock.NIVELES];
        Geo visto;
        Pose pose;
        GeoRenderer.Frame frame;

        Molde(String nombre) {
            id = Ids.core("geo/" + nombre + ".geo.json");
            for (int n = 0; n < texturas.length; n++) {
                texturas[n] = Ids.core("textures/entity/" + nombre + "_" + (n + 1) + ".png");
            }
        }

        Geo geo() {
            Geo g = GeoAssets.geo(id);
            if (g == null || g.bones.length == 0) {
                return null;
            }
            if (g != visto) {
                visto = g;
                pose = new Pose(g.bones.length);
                frame = new GeoRenderer.Frame(g);
            }
            return g;
        }
    }

    private static final Molde SENCILLO = new Molde("cofre_reforzado"), DOBLE = new Molde("cofre_reforzado_doble");

    @Override
    protected void draw(CofreReforzadoBE be, float partial, PoseStack ps, Draw d, int light, int overlay) {
        Level l = be.getLevel();
        BlockState st = be.getBlockState();
        if (l == null || !(st.getBlock() instanceof CofreReforzadoBlock)) {
            return;
        }
        etiqueta(be, st, l, ps, d, light);
        BlockPos otra = CofreReforzadoBlock.otra(l, be.getBlockPos(), st);
        CofreReforzadoBE ella = otra != null && l.getBlockEntity(otra) instanceof CofreReforzadoBE o ? o : null;
        if (ella != null && st.getValue(CofreReforzadoBlock.TIPO) == ChestType.RIGHT) {
            return;
        }
        Molde m = ella != null ? DOBLE : SENCILLO;
        Geo geo = m.geo();
        if (geo == null) {
            return;
        }
        // la tapa: se abre y se cierra a su paso (como la de los cofres de Minecraft) aunque el juego vaya a tirones
        boolean abierto = be.abiertos > 0 || (ella != null && ella.abiertos > 0);
        float ahora = l.getGameTime() + partial, meta = abierto ? 1F : 0F;
        if (be.tapaCuando < 0) {
            be.tapa = meta;
        } else {
            float paso = Math.max(0F, Math.min(4F, ahora - be.tapaCuando)) * 0.1F;
            be.tapa = meta > be.tapa ? Math.min(meta, be.tapa + paso) : Math.max(meta, be.tapa - paso);
        }
        be.tapaCuando = ahora;
        float f = 1F - be.tapa;
        f = 1F - f * f * f;
        m.pose.reset();
        m.pose.addRot(geo.bone("tapa"), -f * 1.5708F, 0, 0);
        ps.pushPose();
        float cx = 0.5F, cz = 0.5F;
        if (ella != null) {
            Direction lado = CofreReforzadoBlock.haciaLaOtra(st);
            cx += lado.getStepX() * 0.5F;
            cz += lado.getStepZ() * 0.5F;
        }
        ps.translate(cx, 0F, cz);
        // el frente del modelo (el broche) queda hacia donde mira el bloque
        ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180F - st.getValue(CofreReforzadoBlock.FRENTE).toYRot()));
        ps.scale(-1F, -1F, 1F);
        ps.translate(0F, -1.501F, 0F);
        ResourceLocation tex = m.texturas[Math.max(1, Math.min(CofreReforzadoBlock.NIVELES, st.getValue(CofreReforzadoBlock.NIVEL))) - 1];
        GeoRenderer.compute(geo, m.pose, ps, m.frame);
        GeoRenderer.draw(geo, m.pose, m.frame, d.cutout(tex), GeoRenderer.Pass.NORMAL, light, overlay, 0xFFFFFFFF);
        ps.popPose();
    }

    /** La etiqueta: el objeto que más guarda esta mitad, chiquito, pegado al frente (debajo del broche, entre los flejes). */
    private static void etiqueta(CofreReforzadoBE be, BlockState st, Level l, PoseStack ps, Draw d, int light) {
        if (be.etiqueta.isEmpty()) {
            return;
        }
        Direction f = st.getValue(CofreReforzadoBlock.FRENTE);
        ps.pushPose();
        ps.translate(0.5F + f.getStepX() * 0.446F, 0.235F, 0.5F + f.getStepZ() * 0.446F);
        ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180F - f.toYRot()));
        ps.scale(0.3F, 0.3F, 0.3F);
        d.item(be.etiqueta, net.minecraft.world.item.ItemDisplayContext.FIXED, ps, light, l, (int) be.getBlockPos().asLong());
        ps.popPose();
    }
}
