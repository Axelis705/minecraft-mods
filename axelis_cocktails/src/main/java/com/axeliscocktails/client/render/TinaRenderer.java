package com.axeliscocktails.client.render;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.bebida.Licor;
import com.axeliscocktails.proceso.TinaBE;
import com.axeliscocktails.registry.ModRegistry;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.client.CoreBER;
import com.axeliscore.plat.client.Draw;
import com.axeliscore.plat.client.VB;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * (Cliente) Lo de adentro de la tina: la fruta amontonada (sube con la cantidad, se aplasta en cada pisada y salpica jugo) o el mosto
 * (líquido de su color que ondula).
 */
public class TinaRenderer extends CoreBER<TinaBE> {
    private static final ResourceLocation LIQUIDO = Ids.rl(Cocktails.MODID, "textures/entity/liquido.png");

    public TinaRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    protected void draw(TinaBE be, float partial, PoseStack ps, Draw d, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        float t = be.getLevel().getGameTime() + partial;
        float pis = t - be.pisadaEn;
        float aplasta = pis >= 0 && pis < 6 ? (float) Math.sin(pis / 6F * Math.PI) : 0;
        if (be.cantidad > 0) {
            // el jugo que ya soltó la fruta (abajo) y la fruta encima
            float h = 2 / 16F + be.cantidad / 16F * 7 / 16F;
            int col = jugo(be.fruta);
            superficie(ps, d, light, col, 2 / 16F + Math.min(h - 1 / 16F, 2.5F / 16F + aplasta * 0.04F), t, 200);
            ItemStack fruta = fruta(be.fruta);
            long seed = be.getBlockPos().asLong();
            int n = Math.min(14, 3 + be.cantidad);
            for (int i = 0; i < n; i++) {
                double a = (seed >> (i * 3) & 7) / 7.0 + i * 0.37;
                double rx = 0.5 + Math.cos(a * 6.28) * (0.14 + (i % 3) * 0.08), rz = 0.5 + Math.sin(a * 6.28) * (0.14 + (i % 3) * 0.08);
                double y = 2.5 / 16 + (i % 4) * 0.035 + (h - 3 / 16F) * ((i * 7 % 5) / 5F) - aplasta * 0.03;
                ps.pushPose();
                ps.translate(rx, y, rz);
                ps.mulPose(Axis.YP.rotationDegrees(i * 47));
                ps.mulPose(Axis.XP.rotationDegrees(90 + (i % 2) * 20));
                ps.scale(0.42F, 0.42F * (1 - aplasta * 0.25F), 0.42F);
                d.item(fruta, ItemDisplayContext.GROUND, ps, light, be.getLevel(), i);
                ps.popPose();
            }
        } else if (be.unidades > 0) {
            Licor m = Licor.porId(be.mosto);
            int col = m == null ? 0xFF7A1A40 : m.color;
            superficie(ps, d, light, col, 2 / 16F + Math.min(1, be.unidades / 8F) * 8 / 16F, t, 225);
        }
    }

    private static int jugo(String fruta) {
        return switch (fruta) {
            case "uva_roja" -> 0xFF6A1238;
            case "uva_mezcla" -> 0xFFC05A80;
            case "uva_blanca" -> 0xFFC8C060;
            case "cana" -> 0xFFB8D888;
            default -> 0xFFD8A850;
        };
    }

    private static ItemStack fruta(String f) {
        return switch (f) {
            case "manzana" -> new ItemStack(Items.APPLE);
            case "cana" -> new ItemStack(Items.SUGAR_CANE);
            case "uva_mezcla" -> ModRegistry.stack("uva_roja");
            default -> ModRegistry.stack(f);
        };
    }

    /** La superficie de un líquido dentro de la tina (de 2 a 14 px), con olitas. */
    static void superficie(PoseStack ps, Draw d, int light, int col, float y, float t, int alfa) {
        VB vb = d.translucent(LIQUIDO);
        PoseStack.Pose p = ps.last();
        int r = (col >> 16) & 255, g = (col >> 8) & 255, b = col & 255;
        float a0 = 2 / 16F, a1 = 14 / 16F;
        int n = 4;
        float off = (t * 0.01F) % 1F;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                float x0 = a0 + (a1 - a0) * i / n, x1 = a0 + (a1 - a0) * (i + 1) / n;
                float z0 = a0 + (a1 - a0) * j / n, z1 = a0 + (a1 - a0) * (j + 1) / n;
                vb.v(p, x0, y + ola(x0, z0, t), z0, r, g, b, alfa, x0 + off, z0, OverlayTexture.NO_OVERLAY, light, 0, 1, 0);
                vb.v(p, x0, y + ola(x0, z1, t), z1, r, g, b, alfa, x0 + off, z1, OverlayTexture.NO_OVERLAY, light, 0, 1, 0);
                vb.v(p, x1, y + ola(x1, z1, t), z1, r, g, b, alfa, x1 + off, z1, OverlayTexture.NO_OVERLAY, light, 0, 1, 0);
                vb.v(p, x1, y + ola(x1, z0, t), z0, r, g, b, alfa, x1 + off, z0, OverlayTexture.NO_OVERLAY, light, 0, 1, 0);
            }
        }
    }

    private static float ola(float x, float z, float t) {
        return (float) (Math.sin(x * 9 + t * 0.12) + Math.cos(z * 7 + t * 0.09)) * 0.004F;
    }
}
