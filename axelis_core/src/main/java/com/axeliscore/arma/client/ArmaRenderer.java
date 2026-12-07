package com.axeliscore.arma.client;

import com.axeliscore.anim.Geo;
import com.axeliscore.anim.Pose;
import com.axeliscore.anim.client.EstudioArchivos;
import com.axeliscore.anim.client.GeoAssets;
import com.axeliscore.anim.client.GeoRenderer;
import com.axeliscore.arma.ArmaDef;
import com.axeliscore.arma.ArmaItem;
import com.axeliscore.plat.client.Draw;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * (Cliente) Cómo se dibuja un arma. En primera persona: con guantes, en su lugar (al lado o al centro al apuntar), con balanceo al caminar
 * y al girar, culatazo al disparar y la recarga (el arma se ladea y las piezas se mueven solas). Huesos que se mueven si el modelo los tiene:
 * <ul>
 *     <li>{@code corredera} y {@code cerrojo}: atrás al disparar (el cerrojo también al recargar);</li>
 *     <li>{@code martillo}: se echa atrás y cae; {@code tambor}: gira una bala por disparo y sale de lado al recargar;</li>
 *     <li>{@code bomba}: atrás y adelante después de cada disparo (y en cada cartucho);</li>
 *     <li>{@code cargador}: baja y vuelve a subir al recargar; {@code canones}: se quiebran hacia abajo al recargar;</li>
 *     <li>{@code cuerda}: se estira al tensar (resortera, arco, ballesta) y se suelta al disparar;</li>
 *     <li>{@code mano_izq}: va al cargador o a la bomba al recargar; {@code fogonazo}: solo se ve justo al disparar (brilla);</li>
 *     <li>{@code palanca}: baja y sube después de cada disparo (rifle de palanca); {@code municion}: la flecha, el virote o el cohete
 *     cargado (se esconde sin balas y aparece a media recarga).</li>
 * </ul>
 */
public final class ArmaRenderer {
    private static final Map<Geo, Pose> POSES = new IdentityHashMap<>();
    private static final Map<Geo, GeoRenderer.Frame> FRAMES = new IdentityHashMap<>();

    private ArmaRenderer() {
    }

    /** Dibuja el arma en el espacio de 0 a 1 del objeto. {@code animar}: es la del jugador propio en primera persona. */
    public static void dibujar(ArmaItem ai, boolean primera, PoseStack ps, Draw d, int luz, int overlay) {
        ResourceLocation geoId = primera ? ai.geoMano() : ai.geo3d();
        if (geoId == null) {
            return;
        }
        Geo geo = GeoAssets.geo(geoId);
        if (geo == null || geo.bones.length == 0) {
            return;
        }
        if (POSES.size() > 64) {
            POSES.clear();
            FRAMES.clear();
        }
        Pose pose = POSES.computeIfAbsent(geo, g -> new Pose(g.bones.length));
        GeoRenderer.Frame f = FRAMES.computeIfAbsent(geo, GeoRenderer.Frame::new);
        pose.reset();
        if (primera) {
            animar(ai.def(), geo, pose, ArmasCliente.pt());
        } else {
            pose.hide(geo.bone("fogonazo"), true);
            pose.hide(geo.bone("mano_izq"), true);
            pose.hide(geo.bone("mano_der"), true);
        }
        ps.pushPose();
        ps.translate(0.5F, 0F, 0.5F);
        ps.scale(-1F, -1F, 1F);
        ps.translate(0F, -1.501F, 0F);
        GeoRenderer.compute(geo, pose, ps, f);
        ResourceLocation t = EstudioArchivos.textura(ai.textura3d());
        GeoRenderer.draw(geo, pose, f, d.cutout(t), GeoRenderer.Pass.NORMAL, luz, overlay, 0xFFFFFFFF);
        for (Geo.Bone b : geo.bones) {
            if (b.glow && !b.cubes.isEmpty()) {
                GeoRenderer.draw(geo, pose, f, d.glow(t), GeoRenderer.Pass.GLOW, 0xF000F0, overlay, 0xFFFFFFFF);
                break;
            }
        }
        ps.popPose();
    }

    /** Mueve las piezas del arma del jugador propio (posiciones en píxeles, giros en radianes; x y y van al revés que en Blockbench). */
    static void animar(ArmaDef d, Geo geo, Pose pose, float pt) {
        float kick = ArmasCliente.kickO + (ArmasCliente.kick - ArmasCliente.kickO) * pt;
        float rec = ArmasCliente.recarga(pt);
        boolean recargando = rec >= 0;
        // fogonazo: solo justo al disparar
        int fog = geo.bone("fogonazo");
        if (fog >= 0) {
            boolean ver = ArmasCliente.fogonazo > 0;
            pose.hide(fog, !ver);
            if (ver) {
                float s = 0.8F + (float) Math.random() * 0.6F;
                pose.mulScale(fog, s, s, s);
                pose.addRot(fog, 0, 0, (float) (Math.random() * Math.PI));
            }
        }
        pose.addPos(geo.bone("corredera"), 0, 0, kick * 2.2F);
        pose.addRot(geo.bone("martillo"), -kick * 0.9F, 0, 0);
        int tambor = geo.bone("tambor");
        if (tambor >= 0) {
            float giro = (ArmasCliente.disparos + Math.min(1, 1 - kick)) * (float) Math.PI / 3F;
            pose.addRot(tambor, 0, 0, giro);
            if (recargando && d.tipoRecarga == ArmaDef.Recarga.TAMBOR) {
                float fuera = campana(rec, 0.1F, 0.9F);
                pose.addPos(tambor, -2.2F * fuera, 0, 0);
                pose.addRot(tambor, 0, 0, rec * 9F);
            }
        }
        int bomba = geo.bone("bomba");
        if (bomba >= 0) {
            // atrás y adelante un poquito después del disparo
            float b = kick > 0.05F ? (float) Math.sin(Math.min(1, (1 - kick) * 1.4) * Math.PI) : 0;
            if (recargando) {
                b = (float) Math.abs(Math.sin(rec * Math.PI)) * 0.6F;
            }
            pose.addPos(bomba, 0, 0, b * 4.5F);
        }
        int palanca = geo.bone("palanca");
        if (palanca >= 0) {
            // la palanca del rifle de vaquero: baja y sube después de cada disparo (y en cada cartucho al recargar)
            float b = kick > 0.05F ? (float) Math.sin(Math.min(1, (1 - kick) * 1.3) * Math.PI) : 0;
            if (recargando) {
                b = (float) Math.abs(Math.sin(rec * Math.PI * 3)) * 0.8F;
            }
            pose.addRot(palanca, -0.9F * b, 0, 0);
        }
        int municion = geo.bone("municion");
        if (municion >= 0) {
            // la flecha, el virote, la papa o el cohete: se ve cuando está cargada (al recargar aparece a la mitad)
            pose.hide(municion, recargando ? rec < 0.5F : ArmasCliente.balas(d) <= 0);
        }
        int cerrojo = geo.bone("cerrojo");
        if (cerrojo >= 0) {
            float c = kick > 0.05F ? (float) Math.sin(Math.min(1, (1 - kick) * 1.2) * Math.PI) : 0;
            if (recargando) {
                c = campana(rec, 0.05F, 0.95F);
                pose.addRot(cerrojo, 0, 0, -1.3F * campana(rec, 0.02F, 0.25F) * (rec < 0.85F ? 1 : 0));
            }
            pose.addPos(cerrojo, 0, 0, c * 4F);
        }
        int cargador = geo.bone("cargador");
        if (cargador >= 0 && recargando && d.tipoRecarga == ArmaDef.Recarga.CARGADOR) {
            float baja = campana(rec, 0.1F, 0.85F);
            pose.addPos(cargador, 0, 9F * baja, 0);
            pose.hide(cargador, rec > 0.35F && rec < 0.55F);
        }
        int canones = geo.bone("canones");
        if (canones >= 0 && recargando && d.tipoRecarga == ArmaDef.Recarga.QUIEBRE) {
            pose.addRot(canones, 0.75F * campana(rec, 0.08F, 0.9F), 0, 0);
        }
        int cuerda = geo.bone("cuerda");
        if (cuerda >= 0) {
            // tensa = lista para disparar (después de tensar); al disparar se suelta y se vuelve a tensar al recargar
            float tensa = recargando ? Mth.clamp(rec * 1.3F, 0, 1) : kick > 0.1F ? 0 : 1;
            pose.addPos(cuerda, 0, 0, tensa * 3.5F);
        }
        int manoIzq = geo.bone("mano_izq");
        if (manoIzq >= 0 && recargando) {
            float m = campana(rec, 0.05F, 0.95F);
            switch (d.tipoRecarga) {
                case CARGADOR -> pose.addPos(manoIzq, 0, 7F * m, 2F * m);
                case UNO_A_UNO -> pose.addPos(manoIzq, 0, 3F * (float) Math.abs(Math.sin(rec * Math.PI * 6)), 1.5F * m);
                case TAMBOR -> pose.addPos(manoIzq, -2F * m, 2F * m, 1F * m);
                case QUIEBRE -> pose.addPos(manoIzq, 0, 5F * m, 3F * m);
                default -> pose.addPos(manoIzq, 0, 1F * m, 3.5F * m);
            }
        }
    }

    /** 0 al principio y al final, 1 en medio (sube entre a y a+0.2, baja entre b-0.2 y b). */
    private static float campana(float t, float a, float b) {
        float sube = Mth.clamp((t - a) / 0.2F, 0, 1), baja = Mth.clamp((b - t) / 0.2F, 0, 1);
        float k = Math.min(sube, baja);
        return k * k * (3 - 2 * k);
    }

    /**
     * Acomoda el arma en primera persona (antes de que Minecraft le aplique el "display" de primera persona del modelo, que va en cero).
     * Devuelve true (ya se acomodó).
     */
    public static boolean manoPrimera(PoseStack ps, LocalPlayer p, HumanoidArm brazo, ItemStack st, float pt, float equip) {
        if (!(st.getItem() instanceof ArmaItem ai)) {
            return false;
        }
        ArmaDef d = ai.def();
        float ap = ArmasCliente.apuntaO + (ArmasCliente.apunta - ArmasCliente.apuntaO) * pt;
        ap = ap * ap * (3 - 2 * ap);
        float kick = ArmasCliente.kickO + (ArmasCliente.kick - ArmasCliente.kickO) * pt;
        float rec = ArmasCliente.recarga(pt);
        int lado = brazo == HumanoidArm.RIGHT ? 1 : -1;
        float x = Mth.lerp(ap, d.enMano[0] * lado, d.apuntando[0]);
        float y = Mth.lerp(ap, d.enMano[1], d.apuntando[1]);
        float z = Mth.lerp(ap, d.enMano[2], d.apuntando[2]);
        // balanceo al caminar (menos al apuntar) y al girar la cabeza (lo lleva ArmasCliente, igual en todas las versiones)
        float paso = ArmasCliente.pasoO + (ArmasCliente.paso - ArmasCliente.pasoO) * pt;
        float bob = (ArmasCliente.bobO + (ArmasCliente.bob - ArmasCliente.bobO) * pt) * (1 - ap * 0.85F);
        float bx = Mth.sin(paso * (float) Math.PI) * bob * 0.5F, by = -Math.abs(Mth.cos(paso * (float) Math.PI) * bob) * 0.6F;
        float giroY = ArmasCliente.swayYO + (ArmasCliente.swayY - ArmasCliente.swayYO) * pt;
        float giroX = ArmasCliente.swayXO + (ArmasCliente.swayX - ArmasCliente.swayXO) * pt;
        float sway = 1 - ap * 0.7F;
        // al sacar el arma (equip baja de 1 a 0) sube desde abajo
        ps.translate(x + bx + Mth.clamp(giroY * 0.0025F, -0.06F, 0.06F) * sway, y + by - equip * 0.6F + Mth.clamp(giroX * 0.0025F, -0.05F, 0.05F) * sway,
                z + kick * d.culatazo);
        ps.mulPose(Axis.YP.rotationDegrees(Mth.clamp(giroY * 0.12F, -6, 6) * sway));
        ps.mulPose(Axis.XP.rotationDegrees(kick * d.culatazoGiro + Mth.clamp(giroX * 0.1F, -5, 5) * sway));
        if (rec >= 0) {
            float k = campana(rec, 0.02F, 0.98F);
            float lad = switch (d.tipoRecarga) {
                case TAMBOR -> 32F;
                case CARGADOR -> 26F;
                case QUIEBRE -> 12F;
                case UNO_A_UNO -> 20F;
                default -> 10F;
            };
            ps.translate(0, -0.06F * k, 0.04F * k);
            ps.mulPose(Axis.ZP.rotationDegrees(lad * k * lado));
            ps.mulPose(Axis.XP.rotationDegrees(-14F * k));
        }
        // con la mira telescópica puesta no se ve el arma
        if (d.miraTelescopica && ap > 0.9F) {
            ps.scale(0.001F, 0.001F, 0.001F);
        }
        ps.scale(d.escalaMano, d.escalaMano, d.escalaMano);
        // Minecraft corre el objeto medio bloque abajo (y a la izquierda y atrás) antes de dibujarlo: en y se devuelve, así la
        // empuñadura (y = 0 del modelo) queda justo en el punto de la mano
        ps.translate(0F, 0.5F, 0F);
        return true;
    }

    //#if MC >= 26.1
    //$$ /** (26.x) El arma en primera persona: se cancela la mano de Minecraft y se dibuja aquí (con guantes y animada). */
    //$$ public static boolean mano(net.minecraftforge.client.event.RenderHandEvent e) {
    //$$     if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !(e.getItemStack().getItem() instanceof ArmaItem ai)) {
    //$$         return false;
    //$$     }
    //$$     LocalPlayer p = Minecraft.getInstance().player;
    //$$     if (p == null) {
    //$$         return false;
    //$$     }
    //$$     PoseStack ps = e.getPoseStack();
    //$$     ps.pushPose();
    //$$     manoPrimera(ps, p, p.getMainArm(), e.getItemStack(), e.getPartialTick(), e.getEquipProgress());
    //$$     ps.translate(-0.5F, -0.5F, -0.5F);
    //$$     Draw d = new Draw(e.getNodeCollector());
    //$$     dibujar(ai, true, ps, d, e.getPackedLight(), net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
    //$$     d.flush();
    //$$     ps.popPose();
    //$$     return true;
    //$$ }
    //#else
    private static net.minecraftforge.client.extensions.common.IClientItemExtensions ext;

    /** (1.20.1) Lo que Minecraft le pide al arma: su dibujo, dónde va en primera persona y cómo la agarra el jugador. */
    public static net.minecraftforge.client.extensions.common.IClientItemExtensions extension() {
        if (ext == null) {
            ext = new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
                private Dibujante dib;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (dib == null) {
                        Minecraft mc = Minecraft.getInstance();
                        dib = new Dibujante(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels());
                    }
                    return dib;
                }

                @Override
                public boolean applyForgeHandTransform(PoseStack ps, LocalPlayer player, HumanoidArm arm, ItemStack st, float pt, float equip,
                        float swing) {
                    return manoPrimera(ps, player, arm, st, pt, equip);
                }

                @Override
                public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity e,
                        net.minecraft.world.InteractionHand hand, ItemStack st) {
                    // apuntando al frente con las dos manos (el arco, como arco); así el cañón (-z del modelo) va hacia adelante
                    if (st.getItem() instanceof ArmaItem ai && ai.def().agarre == ArmaDef.Agarre.ARCO) {
                        return net.minecraft.client.model.HumanoidModel.ArmPose.BOW_AND_ARROW;
                    }
                    return net.minecraft.client.model.HumanoidModel.ArmPose.CROSSBOW_HOLD;
                }
            };
        }
        return ext;
    }

    private static final class Dibujante extends net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer {
        Dibujante(net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher bed, net.minecraft.client.model.geom.EntityModelSet ms) {
            super(bed, ms);
        }

        @Override
        public void renderByItem(ItemStack st, net.minecraft.world.item.ItemDisplayContext ctx, PoseStack ps,
                net.minecraft.client.renderer.MultiBufferSource buf, int luz, int overlay) {
            if (st.getItem() instanceof ArmaItem ai) {
                Draw d = new Draw(buf);
                dibujar(ai, ctx.firstPerson(), ps, d, luz, overlay);
                d.flush();
            }
        }
    }
    //#endif
}
