package com.casino.client;

import com.casino.Casino;
import com.casino.arcade.ArcadeBE;
import com.casino.arcade.ClawBE;
import com.casino.arcade.DuckRaceBE;
import com.casino.arcade.HoopBE;
import com.casino.arcade.MoleBE;
import com.casino.arcade.SkeeBE;
import com.casino.arcade.PusherBE;
import com.casino.arcade.WideArcadeBlock;
import com.casino.game.ClawRules;
import com.casino.game.DuckRace;
import com.casino.game.HoopPhysics;
import com.casino.game.MolePlan;
import com.casino.game.SkeePhysics;
import com.casino.game.PusherSim;
import com.casino.plat.Ids;
import com.casino.plat.client.CasinoBER;
import com.casino.plat.client.Draw;
import com.casino.plat.client.VB;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Renderizadores de la sala recreativa. El mueble de cada máquina es un modelo de bloque; aquí se dibuja lo que se mueve: la garra,
 * la palanca, el botón y los premios; el empujador de dos pisos con sus monedas de metal, el péndulo y la pantalla del BONUS; y la
 * pileta de la carrera de patos con sus patos en 3D, el tablero y los botones de apuesta.
 * Coordenadas locales: x a la derecha del jugador, y hacia arriba (0 = piso de la máquina, 2 = techo), z hacia el jugador.
 */
public final class ArcadeRenderers {
    static final ResourceLocation WHITE = Ids.rl(Casino.MODID, "textures/entity/arcade/white.png");
    static final ResourceLocation DUCK = Ids.rl(Casino.MODID, "textures/entity/arcade/duck_body.png");
    static final ResourceLocation DUCK_DETAIL = Ids.rl(Casino.MODID, "textures/entity/arcade/duck_detail.png");
    static final ResourceLocation COIN = Ids.rl(Casino.MODID, "textures/entity/arcade/coin.png");
    static final int FULL = ArcadeGfx.FULL;
    static final int[] NEON = {0xFFFF4FD8, 0xFF3FE8FF, 0xFFFFE04A, 0xFF7CFF5A, 0xFFB07CFF};
    static final int[] CAPS = {0xFFFF5A8A, 0xFF4FC3FF, 0xFF7CE05A, 0xFFFFB03A, 0xFFB07CFF, 0xFFFF6A3A};

    private ArcadeRenderers() {
    }

    /** Textos que se escriben al final (en 1.20, pedir otro pincel termina el anterior). */
    private static final class Texts {
        private record T(Component c, float x, float y, float z, float size, int color, float align) {
        }

        private final List<T> list = new ArrayList<>();

        void add(Component c, float x, float y, float z, float size, int color, float align) {
            list.add(new T(c, x, y, z, size, color, align));
        }

        void flush(PoseStack ps, Draw d) {
            Font f = Draw.font();
            for (T t : list) {
                float s = t.size / 9F;
                float w = f.width(t.c) * s;
                ps.pushPose();
                ps.translate(t.x - w * t.align, t.y + t.size * 0.8F, t.z);
                ps.scale(s, -s, s);
                d.text(ps, t.c, 0, 0, t.color, 0, FULL);
                ps.popPose();
            }
            list.clear();
        }
    }

    private static void face(PoseStack ps, ArcadeBE be) {
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-be.facing().toYRot()));
    }

    private static int lit(Level level, ArcadeBE be, int packed) {
        int l0 = LevelRenderer.getLightColor(level, be.getBlockPos().above());
        return LightTexture.pack(Math.max(LightTexture.block(l0), 11), Math.max(LightTexture.sky(l0), 6));
    }

    private static int neon(long gt, int i) {
        return NEON[(int) ((gt / 4 + i) % NEON.length)];
    }

    /** Foquitos que corren alrededor del letrero. */
    private static void bulbs(VB vb, PoseStack.Pose p, float x0, float y0, float x1, float y1, float z, long gt) {
        bulbs(vb, p, x0, y0, x1, y1, z, gt, 9);
    }

    private static void bulbs(VB vb, PoseStack.Pose p, float x0, float y0, float x1, float y1, float z, long gt, int nx) {
        int ny = 2;
        int k = 0;
        for (int i = 0; i <= nx; i++) {
            float x = x0 + (x1 - x0) * i / nx;
            for (float y : new float[]{y0, y1}) {
                boolean on = ((gt / 3) + k++) % 3 != 0;
                ArcadeGfx.discFront(vb, p, x, y, z, 0.012F, on ? 0xFFFFF2B0 : 0xFF4A3A20, FULL, 6);
            }
        }
        for (int i = 1; i < ny; i++) {
            float y = y0 + (y1 - y0) * i / ny;
            for (float x : new float[]{x0, x1}) {
                boolean on = ((gt / 3) + k++) % 3 != 0;
                ArcadeGfx.discFront(vb, p, x, y, z, 0.012F, on ? 0xFFFFF2B0 : 0xFF4A3A20, FULL, 6);
            }
        }
    }


    // ================================================================== máquina de garra

    public static final class Claw extends CasinoBER<ClawBE> {
        static final float FLOOR = 0.94F;
        static final float RAIL = 1.73F;
        /** Las bolitas del foso (adorno): encima quedan los premios. */
        static final float PIT = 0.028F;

        public Claw(BlockEntityRendererProvider.Context ctx) {
        }

        /**
         * Peluche hecho de cajas (1 = osito sentado, 2 = conejito), del color dado, con la base en (x, y - rr, z), girado yaw grados.
         * rr = el radio del premio (el tamaño).
         */
        static void plush(VB vb, PoseStack ps, int kind, float x, float y, float z, float rr, float yaw, int c, int lt) {
            ps.pushPose();
            ps.translate(x, y - rr, z);
            ps.mulPose(Axis.YP.rotationDegrees(yaw));
            float s = rr / 0.07F;
            ps.scale(s, s, s);
            PoseStack.Pose p = ps.last();
            int soft = ArcadeGfx.mix(c, 0xFFFFFFFF, 0.45F), dark = ArcadeGfx.shade(c, 0.78F), black = 0xFF16121C;
            if (kind == 1) {
                ArcadeGfx.box(vb, p, -0.035F, 0.0F, -0.03F, 0.035F, 0.06F, 0.03F, c, lt);                 // cuerpo
                ArcadeGfx.box(vb, p, -0.022F, 0.01F, 0.028F, 0.022F, 0.046F, 0.033F, soft, lt);           // panza
                ArcadeGfx.box(vb, p, -0.036F, 0.0F, 0.02F, -0.012F, 0.018F, 0.052F, dark, lt);            // patas
                ArcadeGfx.box(vb, p, 0.012F, 0.0F, 0.02F, 0.036F, 0.018F, 0.052F, dark, lt);
                ArcadeGfx.box(vb, p, -0.049F, 0.02F, -0.012F, -0.034F, 0.052F, 0.014F, dark, lt);         // brazos
                ArcadeGfx.box(vb, p, 0.034F, 0.02F, -0.012F, 0.049F, 0.052F, 0.014F, dark, lt);
                ArcadeGfx.box(vb, p, -0.032F, 0.058F, -0.028F, 0.032F, 0.11F, 0.028F, c, lt);             // cabeza
                ArcadeGfx.box(vb, p, -0.013F, 0.066F, 0.028F, 0.013F, 0.084F, 0.037F, soft, lt);          // hocico
                ArcadeGfx.box(vb, p, -0.005F, 0.077F, 0.037F, 0.005F, 0.084F, 0.040F, black, lt);         // nariz
                ArcadeGfx.box(vb, p, -0.019F, 0.088F, 0.0281F, -0.011F, 0.096F, 0.030F, black, lt);       // ojos
                ArcadeGfx.box(vb, p, 0.011F, 0.088F, 0.0281F, 0.019F, 0.096F, 0.030F, black, lt);
                ArcadeGfx.box(vb, p, -0.034F, 0.104F, -0.008F, -0.019F, 0.122F, 0.006F, dark, lt);        // orejas
                ArcadeGfx.box(vb, p, 0.019F, 0.104F, -0.008F, 0.034F, 0.122F, 0.006F, dark, lt);
            } else {
                ArcadeGfx.box(vb, p, -0.032F, 0.0F, -0.028F, 0.032F, 0.055F, 0.028F, c, lt);              // cuerpo
                ArcadeGfx.box(vb, p, -0.02F, 0.008F, 0.027F, 0.02F, 0.044F, 0.031F, soft, lt);            // panza
                ArcadeGfx.box(vb, p, -0.031F, 0.0F, 0.018F, -0.008F, 0.013F, 0.048F, soft, lt);           // patas
                ArcadeGfx.box(vb, p, 0.008F, 0.0F, 0.018F, 0.031F, 0.013F, 0.048F, soft, lt);
                ArcadeGfx.box(vb, p, -0.011F, 0.012F, -0.040F, 0.011F, 0.034F, -0.028F, 0xFFF8F8F8, lt);  // colita
                ArcadeGfx.box(vb, p, -0.028F, 0.052F, -0.026F, 0.028F, 0.1F, 0.026F, c, lt);              // cabeza
                ArcadeGfx.box(vb, p, -0.021F, 0.098F, -0.006F, -0.008F, 0.152F, 0.005F, c, lt);           // orejas largas
                ArcadeGfx.box(vb, p, 0.008F, 0.098F, -0.006F, 0.021F, 0.152F, 0.005F, c, lt);
                ArcadeGfx.box(vb, p, -0.018F, 0.104F, 0.005F, -0.011F, 0.146F, 0.0065F, 0xFFFFA8C8, lt);
                ArcadeGfx.box(vb, p, 0.011F, 0.104F, 0.005F, 0.018F, 0.146F, 0.0065F, 0xFFFFA8C8, lt);
                ArcadeGfx.box(vb, p, -0.004F, 0.07F, 0.026F, 0.004F, 0.076F, 0.029F, 0xFFFF7FA8, lt);     // nariz
                ArcadeGfx.box(vb, p, -0.017F, 0.08F, 0.0261F, -0.009F, 0.088F, 0.028F, black, lt);        // ojos
                ArcadeGfx.box(vb, p, 0.009F, 0.08F, 0.0261F, 0.017F, 0.088F, 0.028F, black, lt);
            }
            ps.popPose();
        }

        private static int capsuleColor(ClawBE be, int i) {
            int k = be.kinds[i];
            if (k == ClawRules.GOLD) {
                return 0xFFFFC83A;
            }
            if (k == ClawRules.SPECIAL) {
                return 0xFFE8F4FF;
            }
            int h = Float.floatToIntBits(be.rots[i]);
            return CAPS[Math.floorMod(h ^ (h >>> 13), CAPS.length)];
        }

        @Override
        protected void draw(ClawBE be, float pt, PoseStack ps, Draw d, int light, int overlay) {
            Level level = be.getLevel();
            if (level == null) {
                return;
            }
            long gt = level.getGameTime();
            int lt = lit(level, be, light);
            int ph = be.phase();
            float t = be.phaseTime(pt);
            float cx = be.px + (be.x - be.px) * pt;
            float cz = be.pz + (be.z - be.pz) * pt;
            if (ph == ClawBE.IDLE && t > 160) {
                // modo demostración: si nadie juega, la garra se pasea sola por el foso (solo se ve; vuelve a la boca al jugar)
                float w = Math.min(1F, (t - 160) / 60F);
                float tt = gt + pt;
                cx += (0.24F * (float) Math.sin(tt * 0.019) - cx) * w;
                cz += (0.18F * (float) Math.sin(tt * 0.031 + 1.3) - cz) * w;
            }
            int ti = (int) t;
            float drop = ClawRules.drop(ph, ti) + (ClawRules.drop(ph, ti + 1) - ClawRules.drop(ph, ti)) * (t - ti);
            float close = ClawRules.close(ph, (int) t);
            float base = FLOOR + PIT * 1.4F;
            float headTop = RAIL - 0.08F;
            float headLow = base + 0.13F;
            float headY = headTop - drop * (headTop - headLow);

            ps.pushPose();
            face(ps, be);
            PoseStack.Pose p = ps.last();
            VB vb = d.cutout(WHITE);
            // puente y carrito
            ArcadeGfx.box(vb, p, -0.44F, RAIL, cz - 0.018F, 0.44F, RAIL + 0.025F, cz + 0.018F, 0xFFC8CCD8, lt);
            ArcadeGfx.box(vb, p, cx - 0.035F, RAIL - 0.025F, cz - 0.03F, cx + 0.035F, RAIL + 0.03F, cz + 0.03F, 0xFF8C93A8, lt);
            // el gancho cuelga del cable y se mece con la inercia (más cuanto más largo el cable)
            float reach = (RAIL - headY) / (RAIL - headLow);
            float sway = be.swayX(pt) * (0.4F + reach), swayZ = be.swayZ(pt) * (0.4F + reach);
            float hx = cx + sway, hz = cz + swayZ;
            ArcadeGfx.rod(vb, ps, cx, RAIL - 0.025F, cz, hx, headY + 0.055F, hz, 0.008F, 0xFF303038, lt);
            p = ps.last();
            // cabeza
            ArcadeGfx.box(vb, p, hx - 0.03F, headY, hz - 0.03F, hx + 0.03F, headY + 0.045F, hz + 0.03F, 0xFFE0B040, lt);
            ArcadeGfx.box(vb, p, hx - 0.02F, headY + 0.045F, hz - 0.02F, hx + 0.02F, headY + 0.06F, hz + 0.02F, 0xFFB08020, lt);
            // tres dedos
            float open = (1 - close);
            for (int i = 0; i < 3; i++) {
                double a = Math.PI * 2 * i / 3 + Math.PI / 6;
                float ox = (float) Math.cos(a), oz = (float) Math.sin(a);
                float spread = 0.025F + open * 0.045F;
                float kx = hx + ox * spread, kz = hz + oz * spread;
                float ky = headY - 0.06F;
                ArcadeGfx.rod(vb, ps, hx + ox * 0.02F, headY + 0.005F, hz + oz * 0.02F, kx, ky, kz, 0.009F, 0xFFD8DCE8, lt);
                float tx = kx - ox * (0.018F + close * 0.012F), tz = kz - oz * (0.018F + close * 0.012F);
                ArcadeGfx.rod(vb, ps, kx, ky, kz, tx, ky - 0.035F, tz, 0.008F, 0xFFD8DCE8, lt);
            }
            p = ps.last();
            // el foso lleno de bolitas de colores
            long seed = be.getBlockPos().asLong();
            for (int k = 0; k < 90; k++) {
                float bx = (PusherSim.hash(k, seed) * 2 - 1) * 0.42F, bz = (PusherSim.hash(k, seed + 5) * 2 - 1) * 0.42F;
                if (ClawRules.inChute(bx, bz, PIT)) {
                    continue;
                }
                float by = FLOOR + PIT + (k >= 60 ? PIT * 1.3F : 0);
                int c = ArcadeGfx.mix(CAPS[k % CAPS.length], 0xFFFFFFFF, 0.25F);
                ArcadeGfx.sphere(vb, p, bx, by, bz, PIT, c, ArcadeGfx.shade(c, 0.8F), lt, 6);
            }
            // premios
            int specialAt = -1;
            float specialY = 0, specialX = 0, specialZ = 0;
            for (int i = 0; i < be.n; i++) {
                float rr = ClawRules.RADIUS[be.kinds[i]];
                float px = be.xs[i], pz = be.zs[i], py = base + rr;
                boolean carried = i == be.held && (ph == ClawBE.UP || ph == ClawBE.CARRY || ph == ClawBE.RELEASE || ph == ClawBE.GRAB);
                if (carried) {
                    if (ph == ClawBE.GRAB) {
                        float f = Math.min(1, t / ClawRules.GRAB_TICKS);
                        px += (cx - px) * f;
                        pz += (cz - pz) * f;
                    } else {
                        px = hx;
                        pz = hz;
                        py = headY - 0.075F - rr * 0.6F;
                        if (ph == ClawBE.RELEASE) {
                            py -= Math.min(1, t / 4F) * (py - (FLOOR - 0.2F));
                        }
                    }
                }
                if (i == be.slipIdx && !carried) {
                    // se resbaló: cae desde la garra y rebota hasta su lugar
                    float f = Math.min(1F, (gt + pt - be.slipTime) / 12F);
                    if (f < 1) {
                        float fromY = headTop - be.slipDrop * (headTop - headLow) - 0.075F - rr * 0.6F;
                        px = be.slipX + (px - be.slipX) * f;
                        pz = be.slipZ + (pz - be.slipZ) * f;
                        float fall = Math.min(1F, f * 1.8F);
                        py = fromY + (py - fromY) * fall * fall + (float) Math.abs(Math.sin(f * Math.PI * 2.5)) * (1 - f) * 0.06F * (f > 0.55F ? 1 : 0);
                    }
                }
                int col = capsuleColor(be, i);
                if (be.kinds[i] == ClawRules.SPECIAL) {
                    specialAt = i;
                    specialX = px;
                    specialY = py;
                    specialZ = pz;
                    ArcadeGfx.sphere(vb, p, px, py, pz, rr, 0xFFFFE070, 0xFFFFE070, lt, 8);
                    continue;
                }
                int low = be.kinds[i] == ClawRules.GOLD ? 0xFFE8A020 : 0xFFF4F4FA;
                if (be.kinds[i] == ClawRules.MEDIUM || be.kinds[i] == ClawRules.BIG) {
                    // peluches: osito (mediano) y conejito (grande); colgando de la garra se ladean un poco
                    float yaw = be.rots[i] + (carried ? (float) Math.sin((gt + pt) * 0.3) * 12 : 0);
                    plush(vb, ps, be.kinds[i] == ClawRules.MEDIUM ? 1 : 2, px, py, pz, rr, yaw, ArcadeGfx.mix(col, 0xFFFFFFFF, 0.2F), lt);
                    p = ps.last();
                } else {
                    ArcadeGfx.sphere(vb, p, px, py, pz, rr, col, low, lt, 10);
                }
            }
            // palanca: base, varilla inclinada y bolita roja
            float sx = ClawView.STICK_X, sz = ClawView.STICK_Z, sy = ClawView.SHELF;
            float lx = be.tiltX(pt) * ClawView.STICK_TILT, lz = be.tiltZ(pt) * ClawView.STICK_TILT;
            ArcadeGfx.box(vb, p, sx - 0.032F, sy, sz - 0.032F, sx + 0.032F, sy + 0.008F, sz + 0.032F, 0xFF202028, lt);
            ArcadeGfx.box(vb, p, sx - 0.018F, sy + 0.008F, sz - 0.018F, sx + 0.018F, sy + 0.014F, sz + 0.018F, 0xFF101014, lt);
            ArcadeGfx.rod(vb, ps, sx, sy + 0.01F, sz, sx + lx, sy + ClawView.STICK_LEN, sz + lz, 0.011F, 0xFFB8BCC8, lt);
            p = ps.last();
            ArcadeGfx.sphere(vb, p, sx + lx, sy + ClawView.STICK_LEN + 0.012F, sz + lz, 0.024F, 0xFFE02040, 0xFFB01830, lt, 8);
            // botón grande: aro cromado y domo rojo que se hunde
            float bx = ClawView.BUTTON_X, bz = ClawView.BUTTON_Z;
            float press = be.press(pt);
            ArcadeGfx.coin(vb, p, bx, sy, bz, ClawView.BUTTON_R + 0.01F, 0.012F, 0xFFC8CCD8, 0xFF8C93A8, lt, 14);
            float dome = sy + 0.012F + ClawView.BUTTON_H * (1 - press * 0.7F);
            ArcadeGfx.coin(vb, p, bx, sy + 0.012F, bz, ClawView.BUTTON_R, dome - sy - 0.012F, 0xFFFF3050, 0xFFB01830, lt, 14);
            // la boca
            float qx0 = ClawRules.CHUTE_X - ClawRules.CHUTE_R, qx1 = ClawRules.CHUTE_X + ClawRules.CHUTE_R;
            float qz0 = ClawRules.CHUTE_Z - ClawRules.CHUTE_R, qz1 = ClawRules.CHUTE_Z + ClawRules.CHUTE_R;
            ArcadeGfx.top(vb, p, qx0, qz0, qx1, qz1, FLOOR + 0.001F, 0xFF0A0614, lt);
            // ventanita de premios (abajo, debajo de la boca): ahí aparece lo que ganaste
            float wx0 = ClawRules.CHUTE_X - 0.13F, wx1 = ClawRules.CHUTE_X + 0.13F, wy0 = 0.30F, wy1 = 0.56F, wz = 0.4712F;
            ArcadeGfx.front(vb, p, wx0 - 0.012F, wy0 - 0.012F, wx1 + 0.012F, wy1 + 0.012F, wz - 0.0004F, 0xFFC8CCD8, lt);
            ArcadeGfx.front(vb, p, wx0, wy0, wx1, wy1, wz, 0xFF0A0614, lt);
            long sinceWin = gt - be.winAt;
            boolean celebrate = sinceWin >= 4 && sinceWin < 120;
            if (celebrate) {
                float f = Math.min(1F, (sinceWin + pt - 4) / 8F);
                float rr = ClawRules.RADIUS[Math.max(0, Math.min(ClawRules.KINDS - 1, be.winKind))] * 0.9F;
                float bounce = (float) Math.abs(Math.sin(Math.min(1F, (sinceWin + pt - 4) / 16F) * Math.PI * 2)) * 0.04F * (1 - Math.min(1F, (sinceWin - 4) / 16F));
                float py = wy1 - rr + (wy0 + rr + 0.01F - (wy1 - rr)) * f * f + bounce;
                int c = be.winKind == ClawRules.GOLD ? 0xFFFFC83A : be.winKind == ClawRules.SPECIAL ? 0xFFFFE070
                        : CAPS[Math.floorMod(be.winColorSeed ^ (be.winColorSeed >>> 13), CAPS.length)];
                if (be.winKind == ClawRules.MEDIUM || be.winKind == ClawRules.BIG) {
                    plush(vb, ps, be.winKind == ClawRules.MEDIUM ? 1 : 2, ClawRules.CHUTE_X, py, wz - rr - 0.01F, rr, 0,
                            ArcadeGfx.mix(c, 0xFFFFFFFF, 0.2F), FULL);
                    p = ps.last();
                } else {
                    ArcadeGfx.sphere(vb, p, ClawRules.CHUTE_X, py, wz - rr - 0.01F, rr, c, be.winKind == ClawRules.GOLD ? 0xFFE8A020 : 0xFFF4F4FA, FULL, 10);
                }
            }
            // pantalla de adentro (al fondo): oscura con luz propia
            ArcadeGfx.front(vb, p, -0.30F, 1.40F, 0.30F, 1.66F, -0.443F, 0xFF0A0A1C, FULL);
            ArcadeGfx.front(vb, p, -0.31F, 1.39F, 0.31F, 1.67F, -0.444F, 0xFF3FE8FF, FULL);

            // neón (sin sombra)
            VB gl = d.glow(WHITE);
            p = ps.last();
            int nc = neon(gt, 0);
            float y = FLOOR + 0.004F;
            ArcadeGfx.box(gl, p, qx0, y, qz0 - 0.004F, qx1, y + 0.006F, qz0, nc, FULL);
            ArcadeGfx.box(gl, p, qx0, y, qz1, qx1, y + 0.006F, qz1 + 0.004F, nc, FULL);
            ArcadeGfx.box(gl, p, qx0 - 0.004F, y, qz0, qx0, y + 0.006F, qz1, nc, FULL);
            ArcadeGfx.box(gl, p, qx1, y, qz0, qx1 + 0.004F, y + 0.006F, qz1, nc, FULL);
            if (ph == ClawBE.MOVE && (gt / 5) % 2 == 0 || press > 0) {
                ArcadeGfx.coin(gl, p, bx, sy + 0.013F, bz, ClawView.BUTTON_R * 0.8F, dome - sy - 0.01F, 0xFFFF6070, 0xFF802030, FULL, 14);
            }
            bulbs(gl, p, -0.44F, 1.80F, 0.44F, 1.97F, 0.485F, celebrate ? gt * 4 : gt);
            // marco de la ventanita: parpadea cuando ganas
            int wc = celebrate && (gt / 2) % 2 == 0 ? 0xFFFFE070 : neon(gt, 2);
            ArcadeGfx.box(gl, p, wx0 - 0.012F, wy1 + 0.012F, wz, wx1 + 0.012F, wy1 + 0.018F, wz + 0.004F, wc, FULL);
            ArcadeGfx.box(gl, p, wx0 - 0.012F, wy0 - 0.018F, wz, wx1 + 0.012F, wy0 - 0.012F, wz + 0.004F, wc, FULL);
            if (ph == ClawBE.MOVE) {
                // sombra de la garra en el piso: ayuda a apuntar
                ArcadeGfx.top(gl, p, cx - 0.014F, cz - 0.014F, cx + 0.014F, cz + 0.014F, base + 0.002F, 0x80FF4FD8, FULL);
            }
            if (specialAt >= 0) {
                ps.pushPose();
                ps.translate(specialX, specialY - 0.02F, specialZ);
                ps.mulPose(Axis.YP.rotationDegrees((gt + pt) * 2));
                ps.scale(0.12F, 0.12F, 0.12F);
                d.item(be.special, ItemDisplayContext.FIXED, ps, lt, level, (int) be.getBlockPos().asLong());
                ps.popPose();
            }
            Texts tx = new Texts();
            tx.add(Component.translatable("casino.claw.marquee"), 0, 1.83F, 0.49F, 0.075F, 0xFFFF7BE5, 0.5F);
            tx.add(Component.translatable("casino.arcade.one_coin"), 0.18F, 0.80F, 0.481F, 0.035F, 0xFFFFE070, 0.5F);
            tx.add(Component.translatable(celebrate ? "casino.claw.window_win" : "casino.claw.window"), ClawRules.CHUTE_X, 0.245F, 0.4722F, 0.03F,
                    celebrate && (gt / 3) % 2 == 0 ? 0xFFFFE070 : 0xFFFF7BE5, 0.5F);
            // la pantalla de adentro
            float sz2 = -0.442F;
            switch (ph) {
                case ClawBE.MOVE -> {
                    int secs = (be.moveLeft() + 19) / 20;
                    tx.add(Component.literal(String.valueOf(secs)), 0, 1.46F, sz2, 0.13F, secs <= 3 && (gt / 4) % 2 == 0 ? 0xFFFF4040 : 0xFF3FE8FF, 0.5F);
                    tx.add(Component.literal(be.ownerName()), 0, 1.415F, sz2, 0.03F, 0xFFFFE070, 0.5F);
                }
                case ClawBE.DOWN, ClawBE.GRAB -> tx.add(Component.translatable("casino.claw.screen_luck"), 0, 1.50F, sz2, 0.06F, 0xFFFF7BE5, 0.5F);
                case ClawBE.UP, ClawBE.CARRY, ClawBE.RELEASE -> tx.add(Component.translatable(be.held >= 0 ? "casino.claw.screen_got" : "casino.claw.screen_miss"), 0,
                        1.50F, sz2, 0.06F, be.held >= 0 ? ((gt / 3) % 2 == 0 ? 0xFFFFE070 : 0xFFFF7BE5) : 0xFF8890B0, 0.5F);
                default -> {
                    tx.add(Component.translatable("casino.claw.screen_idle"), 0, 1.56F, sz2, 0.05F, 0xFFFF7BE5, 0.5F);
                    if (!be.lastWinner.isEmpty() && (gt / 60) % 2 == 0) {
                        tx.add(Component.translatable("casino.claw.screen_last", be.lastWinner), 0, 1.45F, sz2, 0.028F, 0xFFFFE070, 0.5F);
                    } else {
                        tx.add(Component.translatable("casino.arcade.one_coin"), 0, 1.45F, sz2, 0.035F, 0xFF3FE8FF, 0.5F);
                    }
                }
            }
            tx.flush(ps, d);
            ps.popPose();
        }
    }

    // ================================================================== empuja-monedas de dos pisos

    public static final class Pusher extends CasinoBER<PusherBE> {
        /** La ranura donde entra la moneda (al frente, a la derecha, sobre el vidrio). */
        static final float SLOT_X = 0.33F, SLOT_Y = 0.79F;
        /** Símbolos de la pantalla del BONUS: 7 (jackpot), estrella (6), signo de pesos (3), diamante (cápsula). */
        static final String[] SYM = {"7", "★", "$", "♦"};
        static final int[] SYM_C = {0xFFFF3050, 0xFFFFE070, 0xFF7CFF5A, 0xFF3FE8FF};

        public Pusher(BlockEntityRendererProvider.Context ctx) {
        }

        private static int[] finalSymbols(PusherBE be) {
            int r = be.reelResult;
            int s = r >= 15 ? 0 : r >= 6 ? 1 : r > 0 ? 2 : r < 0 ? 3 : -1;
            if (s >= 0) {
                return new int[]{s, s, s};
            }
            // nada: dos iguales y uno distinto (para que se sienta el "casi")
            int a = (int) Math.floorMod(be.reelAt, 4), b = (a + 1 + (int) Math.floorMod(be.reelAt / 4, 3)) % 4;
            return Math.floorMod(be.reelAt, 2) == 0 ? new int[]{a, a, b} : new int[]{b, a, a};
        }

        @Override
        protected void draw(PusherBE be, float pt, PoseStack ps, Draw d, int light, int overlay) {
            Level level = be.getLevel();
            if (level == null) {
                return;
            }
            long gt = level.getGameTime();
            int lt = lit(level, be, light);
            PusherSim s = be.sim;
            double st = s.tick + pt;
            float pz = PusherSim.plate(s.tick) + (PusherSim.plate(s.tick + 1) - PusherSim.plate(s.tick)) * pt;
            float upShift = pz - PusherSim.plate(s.tick);
            ps.pushPose();
            face(ps, be);
            PoseStack.Pose p = ps.last();
            VB vb = d.cutout(WHITE);
            // el empujador (su techo es el piso de arriba)
            float W = PusherSim.W;
            ArcadeGfx.box(vb, p, -W, PusherSim.LOW_Y, -0.46F, W, PusherSim.UP_Y, pz, 0xFF8C96C8, lt);
            ArcadeGfx.top(vb, p, -W, -0.46F, W, pz, PusherSim.UP_Y + 0.0008F, 0xFF33407E, lt);
            ArcadeGfx.front(vb, p, -W, PusherSim.LOW_Y, W, PusherSim.UP_Y, pz + 0.0008F, 0xFFB8C0E0, lt);
            // canales de los lados (por donde se pierden) y la ranura de pago
            ArcadeGfx.top(vb, p, -0.42F, PusherSim.GUTTER_Z, -W, PusherSim.FRONT + 0.06F, PusherSim.LOW_Y + 0.0005F, 0xFF06040A, lt);
            ArcadeGfx.top(vb, p, W, PusherSim.GUTTER_Z, 0.42F, PusherSim.FRONT + 0.06F, PusherSim.LOW_Y + 0.0005F, 0xFF06040A, lt);
            // péndulo: eje, brazo con su canal y la moneda que baja
            float a = PusherSim.swing(st);
            float[] tip = PusherSim.tip(st);
            float pzv = PusherSim.PIVOT_Z;
            ArcadeGfx.rod(vb, ps, 0, PusherSim.PIVOT_Y, pzv - 0.012F, tip[0], tip[1], pzv - 0.012F, 0.012F, 0xFFC8CCD8, lt);
            ArcadeGfx.rod(vb, ps, 0, PusherSim.PIVOT_Y, pzv + 0.012F, tip[0], tip[1], pzv + 0.012F, 0.012F, 0xFFC8CCD8, lt);
            p = ps.last();
            ArcadeGfx.box(vb, p, -0.03F, PusherSim.PIVOT_Y - 0.03F, pzv - 0.03F, 0.03F, PusherSim.PIVOT_Y + 0.03F, pzv + 0.03F, 0xFFE0B040, lt);
            ArcadeGfx.box(vb, p, tip[0] - 0.02F, tip[1] - 0.012F, pzv - 0.02F, tip[0] + 0.02F, tip[1], pzv + 0.02F, 0xFFE0B040, lt);
            // copa del BONUS (embudo dorado)
            float cy = PusherSim.CUP_Y;
            ArcadeGfx.coin(vb, p, 0, cy, pzv, PusherSim.CUP_R + 0.012F, 0.012F, 0xFFFFD040, 0xFFB08020, lt, 16);
            ArcadeGfx.coin(vb, p, 0, cy - 0.03F, pzv, PusherSim.CUP_R * 0.75F, 0.03F, 0xFFE0B040, 0xFFA07018, lt, 16);
            ArcadeGfx.coin(vb, p, 0, cy - 0.07F, pzv, PusherSim.CUP_R * 0.4F, 0.04F, 0xFFC09028, 0xFF806010, lt, 12);
            ArcadeGfx.rod(vb, ps, 0, cy - 0.07F, pzv, 0, PusherSim.UP_Y + 0.25F, -0.40F, 0.02F, 0xFF8C93A8, lt);
            p = ps.last();
            // cápsulas de premio
            for (int i = 0; i < s.n; i++) {
                if (s.cap[i]) {
                    float z = s.z[i] + (s.tier[i] == 0 ? upShift : 0);
                    int c = CAPS[Math.floorMod(s.id[i], CAPS.length)];
                    ArcadeGfx.sphere(vb, p, s.x[i], s.y(i) + PusherSim.CAP_R * 0.8F, z, PusherSim.CAP_R * 0.8F, c, 0xFFF4F4FA, lt, 10);
                }
            }
            for (int k = 0; k < s.fn; k++) {
                if (s.fcap[k]) {
                    float[] f = s.fxPos(k, st);
                    int c = CAPS[Math.floorMod(s.fid[k], CAPS.length)];
                    ArcadeGfx.sphere(vb, p, f[0], f[1] + PusherSim.CAP_R * 0.8F, f[2], PusherSim.CAP_R * 0.8F, c, 0xFFF4F4FA, lt, 10);
                }
            }
            // placa de la ranura de monedas
            ArcadeGfx.box(vb, p, SLOT_X - 0.055F, SLOT_Y - 0.05F, 0.461F, SLOT_X + 0.055F, SLOT_Y + 0.06F, 0.472F, 0xFFC8CCD8, lt);
            ArcadeGfx.front(vb, p, SLOT_X - 0.035F, SLOT_Y - 0.006F, SLOT_X + 0.035F, SLOT_Y + 0.006F, 0.4725F, 0xFF06040A, lt);
            // pantalla del BONUS (fondo con luz propia)
            ArcadeGfx.front(vb, p, -0.37F, 1.27F, 0.37F, 1.57F, -0.4045F, 0xFF080818, FULL);
            boolean spinning = gt - be.reelAt < PusherBE.REEL_TICKS + 50;
            if (spinning) {
                for (int r = 0; r < 3; r++) {
                    float rx = -0.24F + 0.24F * r;
                    ArcadeGfx.front(vb, p, rx - 0.10F, 1.30F, rx + 0.10F, 1.50F, -0.4040F, 0xFFF4F0E6, FULL);
                }
            }

            // monedas de metal
            VB cv = d.cutout(COIN);
            float rad = PusherSim.R, th = PusherSim.T;
            for (int i = 0; i < s.n; i++) {
                if (s.cap[i]) {
                    continue;
                }
                float z = s.z[i] + (s.tier[i] == 0 ? upShift : 0);
                if (s.tier[i] == 1 && z - rad < pz) {
                    z = pz + rad;
                }
                ps.pushPose();
                ps.translate(s.x[i], s.y(i) + th / 2, z);
                if (s.lay[i] > 0) {
                    // las de encima quedan un poquito chuecas
                    ps.mulPose(Axis.XP.rotationDegrees((PusherSim.hash(s.id[i], 1) - 0.5F) * 14));
                    ps.mulPose(Axis.ZP.rotationDegrees((PusherSim.hash(s.id[i], 2) - 0.5F) * 14));
                }
                ps.mulPose(Axis.YP.rotationDegrees(PusherSim.hash(s.id[i], 3) * 360));
                int tint = PusherSim.hash(s.id[i], 4) < 0.12F ? 0xFFE8E8F0 : 0xFFFFFFFF;
                ArcadeGfx.coinTex(cv, ps.last(), rad, th, tint, lt, 14);
                ps.popPose();
            }
            for (int k = 0; k < s.fn; k++) {
                if (s.fcap[k] || (st < s.fs[k])) {
                    continue;
                }
                if (s.fk[k] == PusherSim.CHUTE && st - s.fs[k] < 5) {
                    // primero se ve entrar por la ranura del frente (luego sale arriba, por el péndulo)
                    float g = (float) (st - s.fs[k]) / 5F;
                    ps.pushPose();
                    ps.translate(SLOT_X, SLOT_Y + 0.02F - g * 0.02F, 0.50F - g * 0.045F);
                    ps.mulPose(Axis.XP.rotationDegrees(90));
                    ArcadeGfx.coinTex(cv, ps.last(), rad, th, 0xFFFFFFFF, lt, 14);
                    ps.popPose();
                    continue;
                }
                float[] f = s.fxPos(k, st);
                ps.pushPose();
                ps.translate(f[0], f[1] + th / 2, f[2]);
                if (s.fk[k] == PusherSim.CHUTE) {
                    // rueda parada por el canal del péndulo
                    ps.mulPose(Axis.ZP.rotation(a));
                    ps.mulPose(Axis.XP.rotationDegrees(90));
                    ps.mulPose(Axis.YP.rotationDegrees(f[3] * 360));
                } else {
                    ps.mulPose(Axis.XP.rotationDegrees(f[3] * 360));
                }
                ArcadeGfx.coinTex(cv, ps.last(), rad, th, 0xFFFFFFFF, lt, 14);
                ps.popPose();
            }
            // lo ganado se ve en la charola un rato
            int shown = gt - be.shownAt < 100 ? Math.min(30, be.shownWin + 3) : 3;
            for (int k = 0; k < shown; k++) {
                float tx0 = (PusherSim.hash(k, 31) * 2 - 1) * 0.32F, tz0 = 0.45F + PusherSim.hash(k, 32) * 0.12F;
                ps.pushPose();
                ps.translate(tx0, PusherSim.TRAY_Y + th / 2 + (k % 3) * th * 0.8F, tz0);
                ps.mulPose(Axis.XP.rotationDegrees((PusherSim.hash(k, 33) - 0.5F) * 20));
                ArcadeGfx.coinTex(cv, ps.last(), rad, th, 0xFFFFFFFF, lt, 12);
                ps.popPose();
            }

            VB gl = d.glow(WHITE);
            p = ps.last();
            // destellos del metal
            for (int i = 0; i < s.n; i++) {
                if (!s.cap[i] && PusherSim.hash(s.id[i], gt / 6) < 0.03F) {
                    float z = s.z[i] + (s.tier[i] == 0 ? upShift : 0);
                    float yy = s.y(i) + th + 0.002F;
                    float k2 = 0.012F;
                    ArcadeGfx.top(gl, p, s.x[i] - k2, z - 0.002F, s.x[i] + k2, z + 0.002F, yy, 0xFFFFF4C0, FULL);
                    ArcadeGfx.top(gl, p, s.x[i] - 0.002F, z - k2, s.x[i] + 0.002F, z + k2, yy, 0xFFFFF4C0, FULL);
                }
            }
            // orilla de neón del empujador, luces de la copa, tiras de los lados
            ArcadeGfx.box(gl, p, -W, PusherSim.UP_Y - 0.02F, pz, W, PusherSim.UP_Y - 0.008F, pz + 0.004F, neon(gt, 1), FULL);
            boolean cupOn = (gt / 3) % 2 == 0 || gt - be.reelAt < PusherBE.REEL_TICKS;
            for (int k = 0; k < 8; k++) {
                double ang = Math.PI * 2 * k / 8 + gt * 0.1;
                float lx = (float) Math.cos(ang) * (PusherSim.CUP_R + 0.012F), lz = (float) Math.sin(ang) * (PusherSim.CUP_R + 0.012F);
                ArcadeGfx.box(gl, p, lx - 0.005F, cy + 0.012F, pzv + lz - 0.005F, lx + 0.005F, cy + 0.02F, pzv + lz + 0.005F,
                        cupOn ? neon(gt, k) : 0xFF402030, FULL);
            }
            ArcadeGfx.box(gl, p, -0.42F, 1.76F, -0.40F, -0.415F, 1.78F, 0.45F, neon(gt, 2), FULL);
            ArcadeGfx.box(gl, p, 0.415F, 1.76F, -0.40F, 0.42F, 1.78F, 0.45F, neon(gt, 3), FULL);
            ArcadeGfx.box(gl, p, -0.40F, PusherSim.LOW_Y - 0.004F, PusherSim.FRONT, 0.40F, PusherSim.LOW_Y, PusherSim.FRONT + 0.006F, neon(gt, 2), FULL);
            boolean party = be.reelResult != 0 && gt - be.reelAt >= PusherBE.REEL_TICKS && gt - be.reelAt < PusherBE.REEL_TICKS + 100;
            bulbs(gl, p, -0.44F, 1.80F, 0.44F, 1.97F, 0.485F, party || spinning ? gt * 4 : gt);

            Texts tx = new Texts();
            tx.add(Component.translatable("casino.pusher.marquee"), 0, 1.83F, 0.49F, 0.07F, 0xFF3FE8FF, 0.5F);
            float lz = -0.403F;
            if (spinning) {
                int[] fin = finalSymbols(be);
                long age = gt - be.reelAt;
                boolean stopped = true;
                for (int r = 0; r < 3; r++) {
                    boolean spin = age < 14 + r * 14;
                    stopped &= !spin;
                    int sym = spin ? (int) Math.floorMod(gt * 3 + r * 5, 4) : fin[r];
                    tx.add(Component.literal(SYM[sym]), -0.24F + 0.24F * r, 1.33F, lz, 0.13F, SYM_C[sym], 0.5F);
                }
                if (stopped) {
                    int res = be.reelResult;
                    Component c = res >= 15 ? Component.translatable("casino.pusher.jackpot")
                            : res > 0 ? Component.translatable("casino.pusher.rain", res)
                            : res < 0 ? Component.translatable("casino.pusher.lcd_capsule") : Component.translatable("casino.pusher.almost");
                    tx.add(c, 0, 1.515F, lz, 0.045F, (gt / 3) % 2 == 0 ? 0xFFFFE070 : 0xFFFF7BE5, 0.5F);
                } else {
                    tx.add(Component.literal("BONUS"), 0, 1.515F, lz, 0.045F, 0xFFFF7BE5, 0.5F);
                }
            } else {
                tx.add(Component.literal("BONUS"), 0, 1.47F, lz, 0.075F, (gt / 10) % 2 == 0 ? 0xFFFFE070 : 0xFFFF7BE5, 0.5F);
                tx.add(Component.translatable("casino.pusher.lcd_hint"), 0, 1.40F, lz, 0.026F, 0xFF3FE8FF, 0.5F);
                if (gt - be.shownAt < 60 && be.shownWin > 0) {
                    tx.add(Component.translatable("casino.pusher.lcd_won", be.shownWin), 0, 1.31F, lz, 0.04F, (gt / 4) % 2 == 0 ? 0xFFFFE070 : 0xFFFFFFFF, 0.5F);
                } else if (be.pending() > 0) {
                    tx.add(Component.translatable("casino.pusher.tray_sign", be.pending()), 0, 1.31F, lz, 0.03F, 0xFF8CF08C, 0.5F);
                }
            }
            tx.add(Component.translatable("casino.arcade.one_coin"), 0, 0.15F, 0.481F, 0.035F, 0xFFFFE070, 0.5F);
            tx.add(Component.translatable("casino.pusher.slot"), SLOT_X, SLOT_Y + 0.018F, 0.4726F, 0.022F, 0xFF101018, 0.5F);
            tx.flush(ps, d);
            ps.popPose();
        }
    }

    // ================================================================== carrera de patos (mueble de feria de 3 de ancho)

    public static final class Ducks extends CasinoBER<DuckRaceBE> {
        static final int[] DUCK_COLORS = DuckBetScreen.COLORS;
        static final float START = -1.25F, FINISH = 1.25F;

        public Ducks(BlockEntityRendererProvider.Context ctx) {
        }

        /** Centro del carril i (en z), su ancho y la altura del agua (los de atrás más altos, como gradas). */
        static float laneZ(int i) {
            return 0.38F - 0.13F * i;
        }

        static float laneY(int i) {
            return 0.74F + 0.06F * i;
        }

        static final float LANE_W = 0.13F;

        /** Un pato de feria en 3D mirando hacia +x, con la base en el origen. */
        private static void duck(VB vb, PoseStack.Pose p, int c, int lt) {
            int dark = ArcadeGfx.shade(c, 0.8F), light = ArcadeGfx.mix(c, 0xFFFFFFFF, 0.25F);
            ArcadeGfx.box(vb, p, -0.05F, 0.0F, -0.035F, 0.04F, 0.05F, 0.035F, c, lt);            // cuerpo
            ArcadeGfx.box(vb, p, 0.03F, 0.006F, -0.029F, 0.06F, 0.044F, 0.029F, light, lt);      // pecho
            ArcadeGfx.box(vb, p, -0.075F, 0.03F, -0.018F, -0.045F, 0.062F, 0.018F, c, lt);       // cola
            ArcadeGfx.box(vb, p, -0.03F, 0.014F, -0.04F, 0.025F, 0.042F, -0.034F, dark, lt);     // alas
            ArcadeGfx.box(vb, p, -0.03F, 0.014F, 0.034F, 0.025F, 0.042F, 0.04F, dark, lt);
            ArcadeGfx.box(vb, p, 0.018F, 0.05F, -0.025F, 0.068F, 0.098F, 0.025F, c, lt);        // cabeza
            ArcadeGfx.box(vb, p, 0.068F, 0.062F, -0.015F, 0.094F, 0.074F, 0.015F, 0xFFFF8C1E, lt); // pico
            ArcadeGfx.box(vb, p, 0.068F, 0.056F, -0.012F, 0.088F, 0.062F, 0.012F, 0xFFE07010, lt);
            ArcadeGfx.box(vb, p, 0.045F, 0.077F, -0.0262F, 0.057F, 0.089F, -0.0249F, 0xFF101018, lt); // ojos
            ArcadeGfx.box(vb, p, 0.045F, 0.077F, 0.0249F, 0.057F, 0.089F, 0.0262F, 0xFF101018, lt);
            ArcadeGfx.box(vb, p, 0.049F, 0.084F, -0.0265F, 0.053F, 0.088F, -0.026F, 0xFFFFFFFF, lt);
            ArcadeGfx.box(vb, p, 0.049F, 0.084F, 0.026F, 0.053F, 0.088F, 0.0265F, 0xFFFFFFFF, lt);
        }

        @Override
        protected void draw(DuckRaceBE be, float pt, PoseStack ps, Draw d, int light, int overlay) {
            Level level = be.getLevel();
            if (level == null) {
                return;
            }
            long gt = level.getGameTime();
            float time = gt + pt;
            int lt = lit(level, be, light);
            DuckRace r = be.race();
            int ph = be.phase();
            float t = be.phaseTime(pt);
            double secs = ph == DuckRaceBE.RACE ? t / 20.0 : ph == DuckRaceBE.RESULT ? 999 : 0;
            int[] totals = be.totals();
            var me = net.minecraft.client.Minecraft.getInstance().player;
            ps.pushPose();
            face(ps, be);
            PoseStack.Pose p = ps.last();
            VB vb = d.cutout(WHITE);
            // posiciones de los patos
            float[] dx = new float[DuckRace.N];
            for (int i = 0; i < DuckRace.N; i++) {
                double prog = Math.min(1.08, r.progress(i, secs));
                dx[i] = START + (float) prog * (FINISH - START);
            }
            for (int i = 0; i < DuckRace.N; i++) {
                float zc = laneZ(i), wy = laneY(i);
                int c = 0xFF000000 | DUCK_COLORS[r.color[i] % DUCK_COLORS.length];
                // cuerdas con boyitas entre carriles
                float rz = zc + LANE_W / 2;
                for (int k = 0; k < 28; k++) {
                    float bx = -1.38F + k * 0.1F;
                    int bc = k % 2 == 0 ? 0xFFE83040 : 0xFFF4F4F4;
                    ArcadeGfx.box(vb, p, bx, wy + 0.002F, rz - 0.008F, bx + 0.05F, wy + 0.016F, rz + 0.002F, bc, lt);
                }
                // compuerta de salida (sube cuando arrancan)
                float gate = ph == DuckRaceBE.BET ? 0 : ph == DuckRaceBE.RACE ? Math.min(1, t / 8F) : 1;
                float gy = wy + 0.005F + gate * 0.14F;
                ArcadeGfx.box(vb, p, START - 0.09F, gy, zc - LANE_W / 2 + 0.01F, START - 0.075F, gy + 0.06F, zc + LANE_W / 2 - 0.01F,
                        (gt / 6) % 2 == 0 ? 0xFFE83040 : 0xFFF4F4F4, lt);
                // el pato (el ganador salta de gusto y da vueltas)
                float bob = (float) Math.sin(time * 0.35 + i * 1.7) * 0.006F;
                boolean champ = ph == DuckRaceBE.RESULT && r.winner() == i;
                if (champ) {
                    bob += (float) Math.abs(Math.sin(time * 0.35)) * 0.07F;
                }
                ps.pushPose();
                ps.translate(dx[i], wy - 0.016F + bob, zc);
                if (ph == DuckRaceBE.RACE && r.spinning(i, secs)) {
                    ps.mulPose(Axis.YP.rotation((float) ((time * 0.6) % (Math.PI * 2))));
                } else if (champ) {
                    ps.mulPose(Axis.YP.rotationDegrees((time * 6) % 360));
                }
                ps.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(time * 0.5 + i) * (ph == DuckRaceBE.RACE ? 8 : 4)));
                float sc = 1.15F;
                ps.scale(sc, sc, sc);
                duck(vb, ps.last(), c, lt);
                ps.popPose();
                p = ps.last();
            }
            // meta: postes y bandera a cuadros arriba
            float fy = 1.13F;
            ArcadeGfx.box(vb, p, FINISH - 0.01F, 0.62F, 0.44F, FINISH + 0.01F, fy + 0.05F, 0.46F, 0xFFC8CCD8, lt);
            ArcadeGfx.box(vb, p, FINISH - 0.01F, 0.62F, -0.39F, FINISH + 0.01F, fy + 0.05F, -0.37F, 0xFFC8CCD8, lt);
            for (int k = 0; k < 20; k++) {
                float z0 = -0.38F + 0.042F * k;
                for (int row = 0; row < 2; row++) {
                    int cc = (k + row) % 2 == 0 ? 0xFFFFFFFF : 0xFF101010;
                    ArcadeGfx.box(vb, p, FINISH - 0.004F, fy + row * 0.025F, z0, FINISH + 0.004F, fy + (row + 1) * 0.025F, z0 + 0.042F, cc, lt);
                }
            }
            // salida: poste con foco
            ArcadeGfx.box(vb, p, START - 0.11F, 0.62F, 0.44F, START - 0.09F, 1.10F, 0.46F, 0xFFC8CCD8, lt);
            // botones de apuesta: aro y domo del color del pato (se hunde al apretarlo)
            for (int i = 0; i < DuckRace.N; i++) {
                float bx = WideArcadeBlock.buttonX(i);
                int c = 0xFF000000 | DUCK_COLORS[r.color[i] % DUCK_COLORS.length];
                float pr = Math.max(0, 1 - (time - be.pressedAt[i]) / 6F);
                ArcadeGfx.coin(vb, p, bx, 0.62F, WideArcadeBlock.BUTTON_Z, WideArcadeBlock.BUTTON_R + 0.012F, 0.012F, 0xFFC8CCD8, 0xFF8C93A8, lt, 16);
                ArcadeGfx.coin(vb, p, bx, 0.632F, WideArcadeBlock.BUTTON_Z, WideArcadeBlock.BUTTON_R, 0.03F - pr * 0.02F, c, ArcadeGfx.shade(c, 0.7F), lt, 16);
            }
            // tablero del fondo (con luz propia)
            float bz = -0.399F;
            ArcadeGfx.front(vb, p, -1.38F, 1.19F, 1.38F, 1.82F, bz, 0xFF070A1C, FULL);
            ArcadeGfx.front(vb, p, -1.38F, 1.72F, 1.38F, 1.82F, bz + 0.0004F, 0xFF14306A, FULL);
            for (int i = 0; i < DuckRace.N; i++) {
                float cx = -1.15F + 0.46F * i;
                boolean win = ph == DuckRaceBE.RESULT && r.winner() == i;
                int c = 0xFF000000 | DUCK_COLORS[r.color[i] % DUCK_COLORS.length];
                if (win && (gt / 4) % 2 == 0) {
                    ArcadeGfx.front(vb, p, cx - 0.22F, 1.20F, cx + 0.22F, 1.71F, bz + 0.0004F, 0xFF5A4A10, FULL);
                }
                ArcadeGfx.front(vb, p, cx - 0.21F, 1.62F, cx - 0.13F, 1.70F, bz + 0.0008F, c, FULL);
            }

            // agua (translúcida, con olas que corren)
            VB wv = d.translucent(WHITE);
            p = ps.last();
            for (int i = 0; i < DuckRace.N; i++) {
                float zc = laneZ(i), wy = laneY(i);
                boolean win = ph == DuckRaceBE.RESULT && r.winner() == i;
                int segs = 28;
                for (int k = 0; k < segs; k++) {
                    float x0 = -1.40F + 2.80F * k / segs, x1 = -1.40F + 2.80F * (k + 1) / segs;
                    float w = 0.5F + 0.5F * (float) Math.sin(x0 * 14 - time * 0.18 + i * 1.3);
                    int c = ArcadeGfx.mix(0xFF2678C8, 0xFF66C4F4, w * 0.7F);
                    if (win) {
                        c = ArcadeGfx.mix(c, 0xFFFFD040, 0.35F + 0.2F * (float) Math.sin(time * 0.4));
                    }
                    ArcadeGfx.top(wv, p, x0, zc - LANE_W / 2, x1, zc + LANE_W / 2, wy, (0xC0 << 24) | (c & 0xFFFFFF), lt);
                }
            }

            VB gl = d.glow(WHITE);
            p = ps.last();
            // estela de espuma detrás de cada pato mientras corren
            if (ph == DuckRaceBE.RACE) {
                for (int i = 0; i < DuckRace.N; i++) {
                    float zc = laneZ(i), wy = laneY(i) + 0.003F;
                    for (int k = 1; k <= 5; k++) {
                        float fx0 = dx[i] - 0.06F - k * 0.035F;
                        float spread = 0.008F + k * 0.004F;
                        int a2 = 0x60 - k * 0x0C;
                        ArcadeGfx.top(gl, p, fx0, zc - spread, fx0 + 0.025F, zc + spread, wy, (a2 << 24) | 0xA0D8FF, FULL);
                    }
                    if (r.spinning(i, secs)) {
                        for (int k = 0; k < 10; k++) {
                            double ang = time * 0.3 + k * Math.PI / 5;
                            float rx = dx[i] + (float) Math.cos(ang) * 0.07F, rz = zc + (float) Math.sin(ang) * 0.05F;
                            ArcadeGfx.top(gl, p, rx - 0.006F, rz - 0.006F, rx + 0.006F, rz + 0.006F, wy + 0.001F, 0x90C0F0FF, FULL);
                        }
                    }
                }
            }
            // línea de meta en el agua
            for (int i = 0; i < DuckRace.N; i++) {
                float zc = laneZ(i), wy = laneY(i) + 0.002F;
                for (int k = 0; k < 4; k++) {
                    float z0 = zc - LANE_W / 2 + LANE_W * k / 4, z1 = z0 + LANE_W / 4;
                    ArcadeGfx.top(gl, p, FINISH - 0.012F, z0, FINISH, z1, wy, k % 2 == 0 ? 0xFFFFFFFF : 0xFF404040, FULL);
                    ArcadeGfx.top(gl, p, FINISH, z0, FINISH + 0.012F, z1, wy, k % 2 == 1 ? 0xFFFFFFFF : 0xFF404040, FULL);
                }
            }
            // botones encendidos mientras se puede apostar
            for (int i = 0; i < DuckRace.N; i++) {
                float bx = WideArcadeBlock.buttonX(i);
                int c = 0xFF000000 | DUCK_COLORS[r.color[i] % DUCK_COLORS.length];
                boolean mine = me != null && be.coinsOn(me.getUUID(), i) > 0;
                boolean on = ph == DuckRaceBE.BET && ((gt / 6 + i) % 3 != 0 || mine) || ph == DuckRaceBE.RESULT && r.winner() == i && (gt / 3) % 2 == 0;
                if (on) {
                    ArcadeGfx.coin(gl, p, bx, 0.6325F, WideArcadeBlock.BUTTON_Z, WideArcadeBlock.BUTTON_R * 0.7F, 0.03F, ArcadeGfx.mix(c, 0xFFFFFFFF, 0.3F), c, FULL, 14);
                }
            }
            bulbs(gl, p, -1.45F, 1.855F, 1.45F, 1.985F, 0.475F, gt, 24);
            // foco de la salida
            ArcadeGfx.box(gl, p, START - 0.115F, 1.10F, 0.435F, START - 0.085F, 1.13F, 0.465F,
                    ph == DuckRaceBE.BET ? (be.betLeft() < 100 && (gt / 4) % 2 == 0 ? 0xFFFFE040 : 0xFFFF3030) : 0xFF40FF60, FULL);

            // monedas apostadas junto a cada botón
            VB cv = d.cutout(COIN);
            for (int i = 0; i < DuckRace.N; i++) {
                int nCoins = Math.min(16, totals[i]);
                for (int k = 0; k < nCoins; k++) {
                    ps.pushPose();
                    ps.translate(WideArcadeBlock.buttonX(i) + 0.125F, 0.625F + k * 0.0075F, 0.53F + (k % 2) * 0.002F);
                    ps.mulPose(Axis.YP.rotationDegrees(k * 37));
                    ArcadeGfx.coinTex(cv, ps.last(), 0.028F, 0.007F, 0xFFFFFFFF, lt, 12);
                    ps.popPose();
                }
            }

            Texts tx = new Texts();
            tx.add(Component.translatable("casino.ducks.marquee"), 0, 1.865F, 0.471F, 0.125F, 0xFFFFE070, 0.5F);
            float tz = bz + 0.002F;
            int leader = 0;
            for (int i = 1; i < DuckRace.N; i++) {
                if (dx[i] > dx[leader]) {
                    leader = i;
                }
            }
            if (ph == DuckRaceBE.RACE && t > 20) {
                // el narrador: quién va adelante
                tx.add(Component.translatable("casino.ducks.leading", Component.translatable("casino.ducks.name." + r.name[leader])), -1.34F, 1.745F, tz, 0.05F,
                        0xFF000000 | DUCK_COLORS[r.color[leader] % DUCK_COLORS.length], 0F);
            } else {
                tx.add(Component.translatable("casino.ducks.title"), -1.34F, 1.745F, tz, 0.05F, 0xFFFFE070, 0F);
            }
            if (ph == DuckRaceBE.BET && be.betLeft() <= 60 && be.betLeft() > 0 && !be.bets.isEmpty()) {
                // cuenta regresiva grande sobre la pileta
                int n = (be.betLeft() + 19) / 20;
                tx.add(Component.literal(String.valueOf(n)), 0, 0.95F, 0.43F, 0.30F, n == 1 ? 0xFF40FF60 : n == 2 ? 0xFFFFE040 : 0xFFFF4040, 0.5F);
            } else if (ph == DuckRaceBE.RACE && t < 25) {
                tx.add(Component.translatable("casino.ducks.go"), 0, 0.98F, 0.43F, 0.20F, (gt / 3) % 2 == 0 ? 0xFF40FF60 : 0xFFFFFFFF, 0.5F);
            }
            Component state = switch (ph) {
                case DuckRaceBE.BET -> Component.translatable("casino.ducks.sign_bet", (be.betLeft() + 19) / 20);
                case DuckRaceBE.RACE -> Component.translatable("casino.ducks.sign_race");
                default -> Component.translatable("casino.ducks.sign_win", r.winner() + 1);
            };
            tx.add(state, 1.34F, 1.745F, tz, 0.05F, ph == DuckRaceBE.BET && be.betLeft() < 100 && (gt / 4) % 2 == 0 ? 0xFFFF5050 : 0xFFFFFFFF, 1F);
            // posiciones en vivo
            int[] rank = new int[DuckRace.N];
            for (int i = 0; i < DuckRace.N; i++) {
                for (int j = 0; j < DuckRace.N; j++) {
                    if (dx[j] > dx[i] || (dx[j] == dx[i] && j < i)) {
                        rank[i]++;
                    }
                }
            }
            for (int i = 0; i < DuckRace.N; i++) {
                float cx = -1.15F + 0.46F * i;
                tx.add(Component.literal(String.valueOf(i + 1)), cx - 0.17F, 1.635F, tz, 0.05F, 0xFF101010, 0.5F);
                tx.add(Component.translatable("casino.ducks.name." + r.name[i]), cx - 0.11F, 1.645F, tz, 0.032F, 0xFFE8F4FF, 0F);
                tx.add(Component.literal("x" + r.mult[i]), cx, 1.47F, tz, 0.11F, 0xFFFFE070, 0.5F);
                if (ph == DuckRaceBE.RACE) {
                    tx.add(Component.literal((rank[i] + 1) + "º"), cx, 1.33F, tz, 0.08F, rank[i] == 0 ? 0xFFFFD040 : 0xFFB0C0E0, 0.5F);
                } else if (ph == DuckRaceBE.RESULT) {
                    int place = r.place[i];
                    if (place < 3) {
                        tx.add(Component.literal((place + 1) + "º"), cx, 1.33F, tz, 0.08F,
                                place == 0 ? 0xFFFFD040 : place == 1 ? 0xFFD8D8E0 : 0xFFE09050, 0.5F);
                    }
                } else {
                    tx.add(Component.translatable("casino.ducks.board_bets", totals[i]), cx, 1.35F, tz, 0.032F, 0xFF8CF08C, 0.5F);
                }
                if (me != null && be.coinsOn(me.getUUID(), i) > 0) {
                    tx.add(Component.translatable("casino.ducks.mine", be.coinsOn(me.getUUID(), i)), cx, 1.24F, tz, 0.032F, 0xFFFF7BE5, 0.5F);
                }
                // número en la repisa de los botones
                tx.add(Component.literal(String.valueOf(i + 1)), WideArcadeBlock.buttonX(i), 0.565F, 0.6115F, 0.04F, 0xFFFFFFFF, 0.5F);
            }
            if (ph == DuckRaceBE.BET && (gt / 30) % 2 == 0) {
                tx.add(Component.translatable("casino.ducks.press_hint"), 0, 0.565F, 0.6115F, 0.026F, 0xFFFFE070, 0.5F);
            }
            tx.flush(ps, d);
            ps.popPose();
        }
    }

    // ================================================================== canasta

    public static final class Hoop extends CasinoBER<HoopBE> {
        /** La jaula de red: de dónde a dónde (z), a qué altura empieza y el techo. */
        static final float CAGE_Z0 = -1.44F, CAGE_Z1 = -0.02F, CAGE_Y0 = 1.12F;
        static final float X = HoopPhysics.WALL + 0.015F;
        static final int ORANGE = 0xFFFF7A1E, ORANGE_D = 0xFFD2561A, RIM = 0xFFFF4A10;

        public Hoop(BlockEntityRendererProvider.Context ctx) {
        }

        /** Un balón de básquet girando (dos tonos y sus costuras negras), con el centro en (x, y, z). */
        static void ball(VB vb, PoseStack ps, float x, float y, float z, float spin, boolean fire, int lt) {
            ps.pushPose();
            ps.translate(x, y, z);
            ps.mulPose(Axis.XP.rotationDegrees(spin));
            float r = HoopPhysics.BALL_R;
            int c = fire ? 0xFFFFB02A : ORANGE, c2 = fire ? 0xFFFF5A10 : ORANGE_D;
            ArcadeGfx.sphere(vb, ps.last(), 0, 0, 0, r, c, c2, fire ? FULL : lt, 10);
            // costuras: dos anillos negros que asoman apenas
            ArcadeGfx.coin(vb, ps.last(), 0, -0.002F, 0, r * 1.012F, 0.004F, 0xFF1A1010, 0xFF1A1010, lt, 14);
            ps.mulPose(Axis.ZP.rotationDegrees(90));
            ArcadeGfx.coin(vb, ps.last(), 0, -0.002F, 0, r * 1.012F, 0.004F, 0xFF1A1010, 0xFF1A1010, lt, 14);
            ps.popPose();
        }

        @Override
        protected void draw(HoopBE be, float pt, PoseStack ps, Draw d, int light, int overlay) {
            Level level = be.getLevel();
            if (level == null) {
                return;
            }
            long gt = level.getGameTime();
            float time = gt + pt;
            int lt = lit(level, be, light);
            boolean play = be.phase() == HoopBE.PLAY;
            float g = be.gameTime(pt);
            float hx = be.hoopX(pt);
            ps.pushPose();
            face(ps, be);
            PoseStack.Pose p = ps.last();
            VB vb = d.cutout(WHITE);

            // la rampa (madera de cancha con sus rayas), un poquito inclinada hacia ti
            float z0 = -1.40F, z1 = HoopBE.TRAY_Z - 0.02F;
            float y0 = HoopBE.rampY(z0) - HoopPhysics.BALL_R, y1 = HoopBE.rampY(z1) - HoopPhysics.BALL_R;
            float len = (float) Math.hypot(z1 - z0, y1 - y0);
            ps.pushPose();
            ps.translate(0, y0, z0);
            ps.mulPose(Axis.XP.rotation((float) Math.atan2(y0 - y1, z1 - z0)));
            PoseStack.Pose rp = ps.last();
            ArcadeGfx.top(vb, rp, -X, 0, X, len, 0, 0xFFC8843C, lt);
            for (int k = 0; k < 9; k++) {
                float zz = k * len / 9;
                ArcadeGfx.top(vb, rp, -X, zz, X, zz + 0.006F, 0.0015F, 0xFFA8682C, lt);
            }
            ArcadeGfx.top(vb, rp, -0.20F, 0.10F, 0.20F, 0.112F, 0.002F, 0xFFF4F4F4, lt);         // línea de la zona
            ArcadeGfx.top(vb, rp, -0.20F, 0.10F, -0.188F, 0.50F, 0.002F, 0xFFF4F4F4, lt);
            ArcadeGfx.top(vb, rp, 0.188F, 0.10F, 0.20F, 0.50F, 0.002F, 0xFFF4F4F4, lt);
            ArcadeGfx.top(vb, rp, -0.20F, 0.488F, 0.20F, 0.50F, 0.002F, 0xFFF4F4F4, lt);
            ps.popPose();

            // el tablero: blanco con orilla roja y el cuadrito de tiro
            float bz = HoopPhysics.BOARD_Z, bx = HoopPhysics.BOARD_X, b0 = HoopPhysics.BOARD_Y0, b1 = HoopPhysics.BOARD_Y1;
            ArcadeGfx.box(vb, p, -bx, b0, bz - 0.03F, bx, b1, bz, 0xFFF2F6FA, lt);
            float e = 0.016F, fz = bz + 0.001F;
            ArcadeGfx.box(vb, p, -bx, b0, bz - 0.03F, bx, b0 + e, fz, 0xFFE02828, lt);
            ArcadeGfx.box(vb, p, -bx, b1 - e, bz - 0.03F, bx, b1, fz, 0xFFE02828, lt);
            ArcadeGfx.box(vb, p, -bx, b0, bz - 0.03F, -bx + e, b1, fz, 0xFFE02828, lt);
            ArcadeGfx.box(vb, p, bx - e, b0, bz - 0.03F, bx, b1, fz, 0xFFE02828, lt);
            float sy0 = HoopPhysics.HOOP_Y + 0.02F, sy1 = HoopPhysics.HOOP_Y + 0.16F, sw = 0.10F, t2 = 0.008F;
            ArcadeGfx.box(vb, p, -sw, sy0, bz, sw, sy0 + t2, fz, 0xFFE02828, lt);
            ArcadeGfx.box(vb, p, -sw, sy1 - t2, bz, sw, sy1, fz, 0xFFE02828, lt);
            ArcadeGfx.box(vb, p, -sw, sy0, bz, -sw + t2, sy1, fz, 0xFFE02828, lt);
            ArcadeGfx.box(vb, p, sw - t2, sy0, bz, sw, sy1, fz, 0xFFE02828, lt);
            // riel por donde corre el aro en el último tramo
            ArcadeGfx.box(vb, p, -0.24F, HoopPhysics.HOOP_Y - 0.035F, bz, 0.24F, HoopPhysics.HOOP_Y - 0.015F, bz + 0.012F, 0xFFB8BCC8, lt);

            // el aro (tiembla cuando le pegan) con su soporte
            float shake = gt - be.rimAt < 8 ? (float) Math.sin((gt - be.rimAt + pt) * 2.2) * 0.006F * (1 - (gt - be.rimAt + pt) / 8F) : 0;
            float ry = HoopPhysics.HOOP_Y + shake, rz = HoopPhysics.HOOP_Z, rr = HoopPhysics.RIM_R;
            ArcadeGfx.box(vb, p, hx - 0.05F, ry - 0.05F, bz, hx + 0.05F, ry + 0.012F, bz + 0.02F, 0xFF8C93A8, lt);
            ArcadeGfx.rod(vb, ps, hx - 0.03F, ry - 0.004F, bz + 0.01F, hx - 0.03F, ry - 0.004F, rz - rr + 0.005F, 0.012F, RIM, lt);
            ArcadeGfx.rod(vb, ps, hx + 0.03F, ry - 0.004F, bz + 0.01F, hx + 0.03F, ry - 0.004F, rz - rr + 0.005F, 0.012F, RIM, lt);
            int seg = 20;
            for (int i = 0; i < seg; i++) {
                double a0 = Math.PI * 2 * i / seg, a1 = Math.PI * 2 * (i + 1) / seg;
                ArcadeGfx.rod(vb, ps, hx + (float) Math.cos(a0) * rr, ry, rz + (float) Math.sin(a0) * rr,
                        hx + (float) Math.cos(a1) * rr, ry, rz + (float) Math.sin(a1) * rr, 0.012F, RIM, lt);
            }
            // la red: se estira cuando entra el balón
            float sw2 = gt - be.swishAt < 10 ? (float) Math.sin((gt - be.swishAt + pt) / 10F * Math.PI) : 0;
            float nr = 0.068F - sw2 * 0.012F, ny = ry - 0.14F - sw2 * 0.05F;
            int strands = 12;
            for (int i = 0; i < strands; i++) {
                double a = Math.PI * 2 * i / strands, a2 = Math.PI * 2 * (i + 0.5) / strands;
                float wob = (float) Math.sin(time * 0.3 + i) * 0.004F * (1 + sw2 * 3);
                float tx0 = hx + (float) Math.cos(a) * rr, tz0 = rz + (float) Math.sin(a) * rr;
                float mx = hx + (float) Math.cos(a2) * (rr + nr) / 2 + wob, mz = rz + (float) Math.sin(a2) * (rr + nr) / 2;
                float bx2 = hx + (float) Math.cos(a) * nr + wob, bz2 = rz + (float) Math.sin(a) * nr;
                float my = (ry + ny) / 2;
                ArcadeGfx.rod(vb, ps, tx0, ry - 0.004F, tz0, mx, my, mz, 0.0035F, 0xFFF4F4F4, lt);
                ArcadeGfx.rod(vb, ps, mx, my, mz, bx2, ny, bz2, 0.0035F, 0xFFF4F4F4, lt);
                double a3 = Math.PI * 2 * (i + 1) / strands;
                float tx1 = hx + (float) Math.cos(a3) * rr, tz1 = rz + (float) Math.sin(a3) * rr;
                ArcadeGfx.rod(vb, ps, tx1, ry - 0.004F, tz1, mx, my, mz, 0.0035F, 0xFFF4F4F4, lt);
            }

            // la jaula de red (costados y techo) con su marco cromado
            int netc = 0xFF2A2C36;
            float top = HoopPhysics.CEIL + 0.01F;
            for (float sx : new float[]{-X, X}) {
                for (int k = 0; k <= 16; k++) {
                    float zz = CAGE_Z0 + (CAGE_Z1 - CAGE_Z0) * k / 16;
                    ArcadeGfx.box(vb, p, sx - 0.0015F, CAGE_Y0, zz - 0.0015F, sx + 0.0015F, top, zz + 0.0015F, netc, lt);
                }
                for (int k = 0; k <= 14; k++) {
                    float yy = CAGE_Y0 + (top - CAGE_Y0) * k / 14;
                    ArcadeGfx.box(vb, p, sx - 0.0015F, yy - 0.0015F, CAGE_Z0, sx + 0.0015F, yy + 0.0015F, CAGE_Z1, netc, lt);
                }
                ArcadeGfx.box(vb, p, sx - 0.012F, 0.95F, CAGE_Z1 - 0.012F, sx + 0.012F, top + 0.012F, CAGE_Z1 + 0.012F, 0xFFB8BCC8, lt);
                ArcadeGfx.box(vb, p, sx - 0.012F, 0.95F, CAGE_Z0 - 0.012F, sx + 0.012F, top + 0.012F, CAGE_Z0 + 0.012F, 0xFFB8BCC8, lt);
                ArcadeGfx.box(vb, p, sx - 0.012F, top - 0.012F, CAGE_Z0, sx + 0.012F, top + 0.012F, CAGE_Z1, 0xFFB8BCC8, lt);
            }
            for (int k = 0; k <= 10; k++) {
                float xx = -X + 2 * X * k / 10;
                ArcadeGfx.box(vb, p, xx - 0.0015F, top - 0.0015F, CAGE_Z0, xx + 0.0015F, top + 0.0015F, CAGE_Z1, netc, lt);
            }
            for (int k = 0; k <= 16; k++) {
                float zz = CAGE_Z0 + (CAGE_Z1 - CAGE_Z0) * k / 16;
                ArcadeGfx.box(vb, p, -X, top - 0.0015F, zz - 0.0015F, X, top + 0.0015F, zz + 0.0015F, netc, lt);
            }
            ArcadeGfx.box(vb, p, -X, top - 0.012F, CAGE_Z1 - 0.012F, X, top + 0.012F, CAGE_Z1 + 0.012F, 0xFFB8BCC8, lt);

            // el marcador de arriba (detrás de la red, sobre el tablero)
            float mz = -1.43F, mx0 = -0.42F, mx1 = 0.42F, my0 = 2.0F, my1 = 2.32F;
            ArcadeGfx.box(vb, p, mx0 - 0.02F, my0 - 0.02F, mz - 0.05F, mx1 + 0.02F, my1 + 0.02F, mz, 0xFF2A1450, lt);
            ArcadeGfx.box(vb, p, mx0, my0, mz, mx1, my1, mz + 0.002F, 0xFF06040C, FULL);
            ArcadeGfx.box(vb, p, -0.005F, my0 + 0.02F, mz, 0.005F, my1 - 0.02F, mz + 0.004F, 0xFF2A1450, lt);
            bulbs(vb, p, mx0 - 0.01F, my0 - 0.01F, mx1 + 0.01F, my1 + 0.01F, mz + 0.004F, gt, 12);

            // balones: los que vuelan o ruedan de regreso, el que tienes en las manos y los de la charola
            for (int i = 0; i < be.tn; i++) {
                float[] q = be.ball(i, g);
                if (q != null) {
                    ball(vb, ps, q[0], q[1], q[2], -(g - be.tAt[i]) * 38, (be.tFlags[i] & HoopBE.F_FIRE) != 0, lt);
                }
            }
            float[] hb = be.heldBall(pt);
            if (hb != null) {
                ball(vb, ps, hb[0], hb[1], hb[2], 0, play && be.streak >= 3, lt);
            }
            for (float sx : new float[]{-0.30F, 0.30F}) {
                ball(vb, ps, sx, HoopBE.TRAY_Y + HoopPhysics.BALL_R, HoopBE.TRAY_Z + 0.01F, sx * 200, false, lt);
            }

            // letreros
            Texts tx = new Texts();
            float tz = mz + 0.005F;
            if (play && g >= 0) {
                boolean fin = be.finalStretch();
                tx.add(Component.translatable("casino.hoop.board_score"), -0.21F, 2.25F, tz, 0.035F, 0xFFFFA040, 0.5F);
                tx.add(Component.literal(String.format("%02d", be.score)), -0.21F, 2.06F, tz, 0.15F, 0xFFFF3030, 0.5F);
                tx.add(Component.translatable("casino.hoop.board_time"), 0.21F, 2.25F, tz, 0.035F, 0xFFFFA040, 0.5F);
                tx.add(Component.literal(String.format("%02d", be.secondsLeft())), 0.21F, 2.06F, tz, 0.15F,
                        fin && (gt / 4) % 2 == 0 ? 0xFFFFFFFF : 0xFFFFD030, 0.5F);
                if (fin) {
                    tx.add(Component.translatable("casino.hoop.board_three"), 0, 1.995F, bz + 0.003F, 0.032F, (gt / 5) % 2 == 0 ? 0xFFFF4040 : 0xFFFFE070, 0.5F);
                }
            } else if (play) {
                int n = Math.max(1, Math.min(3, (int) Math.ceil(-g / 13F)));
                tx.add(Component.literal(String.valueOf(n)), 0, 2.05F, tz, 0.22F, 0xFFFFE070, 0.5F);
            } else {
                boolean showLast = be.lastScore >= 0 && gt - be.lastEnd < 200;
                if (showLast) {
                    tx.add(Component.translatable("casino.hoop.board_final", be.lastName), 0, 2.25F, tz, 0.032F, 0xFFFFA040, 0.5F);
                    tx.add(Component.literal(String.format("%02d", be.lastScore)), 0, 2.06F, tz, 0.15F, (gt / 6) % 2 == 0 ? 0xFFFF3030 : 0xFFFFE070, 0.5F);
                } else {
                    tx.add(Component.translatable("casino.hoop.board_idle"), 0, 2.20F, tz, 0.05F, (gt / 20) % 2 == 0 ? 0xFFFF8A1E : 0xFF3FE8FF, 0.5F);
                    if (be.record > 0) {
                        tx.add(Component.translatable("casino.hoop.board_record", be.record, be.recordName), 0, 2.08F, tz, 0.032F, 0xFFFFE070, 0.5F);
                    } else {
                        tx.add(Component.translatable("casino.arcade.one_coin"), 0, 2.08F, tz, 0.035F, 0xFFFFE070, 0.5F);
                    }
                }
            }
            tx.add(Component.translatable("casino.hoop.marquee"), 0, 0.74F, 0.4722F, 0.07F, 0xFFFF8A1E, 0.5F);
            tx.add(Component.translatable("casino.arcade.one_coin"), 0, 0.64F, 0.4722F, 0.032F, 0xFFFFE070, 0.5F);
            tx.flush(ps, d);
            ps.popPose();
        }
    }

    // ================================================================== golpea al topo

    public static final class Mole extends CasinoBER<MoleBE> {
        static final int BROWN = 0xFF7A5230, GOLD = 0xFFFFC830, HEDGE = 0xFF8A7A66;
        private static MolePlan.Pop[] demo;
        private static long demoSeed = Long.MIN_VALUE;

        public Mole(BlockEntityRendererProvider.Context ctx) {
        }

        /** Un topo (o un erizo) asomando de su agujero, con la base en el origen y la cara hacia +z (hacia el jugador). */
        static void critter(VB vb, PoseStack.Pose p, int kind, boolean dizzy, float time, int lt) {
            int c = kind == MolePlan.GOLD ? GOLD : kind == MolePlan.HEDGEHOG ? HEDGE : BROWN;
            int light = kind == MolePlan.GOLD ? FULL : lt;
            int belly = ArcadeGfx.mix(c, 0xFFFFF0D8, 0.45F), dark = ArcadeGfx.shade(c, 0.7F);
            ArcadeGfx.box(vb, p, -0.05F, 0.0F, -0.045F, 0.05F, 0.13F, 0.045F, c, light);             // cuerpo
            ArcadeGfx.box(vb, p, -0.045F, 0.13F, -0.04F, 0.045F, 0.16F, 0.04F, c, light);            // coronilla
            ArcadeGfx.box(vb, p, -0.035F, 0.0F, 0.045F, 0.035F, 0.075F, 0.05F, belly, light);         // panza
            ArcadeGfx.box(vb, p, -0.058F, 0.12F, -0.01F, -0.044F, 0.145F, 0.01F, dark, light);       // orejitas
            ArcadeGfx.box(vb, p, 0.044F, 0.12F, -0.01F, 0.058F, 0.145F, 0.01F, dark, light);
            ArcadeGfx.box(vb, p, -0.012F, 0.085F, 0.045F, 0.012F, 0.105F, 0.065F, 0xFFFF8CA8, light);  // nariz
            ArcadeGfx.box(vb, p, -0.009F, 0.068F, 0.045F, 0.009F, 0.085F, 0.050F, 0xFFFFFFFF, light);  // dientes
            if (dizzy) {
                // ojos en X (rayitas)
                ArcadeGfx.box(vb, p, -0.034F, 0.112F, 0.045F, -0.014F, 0.117F, 0.047F, 0xFF101018, light);
                ArcadeGfx.box(vb, p, 0.014F, 0.112F, 0.045F, 0.034F, 0.117F, 0.047F, 0xFF101018, light);
            } else {
                ArcadeGfx.box(vb, p, -0.030F, 0.105F, 0.045F, -0.016F, 0.122F, 0.047F, 0xFF101018, light);
                ArcadeGfx.box(vb, p, 0.016F, 0.105F, 0.045F, 0.030F, 0.122F, 0.047F, 0xFF101018, light);
                ArcadeGfx.box(vb, p, -0.026F, 0.116F, 0.047F, -0.021F, 0.121F, 0.048F, 0xFFFFFFFF, light);
                ArcadeGfx.box(vb, p, 0.020F, 0.116F, 0.047F, 0.025F, 0.121F, 0.048F, 0xFFFFFFFF, light);
            }
            ArcadeGfx.box(vb, p, -0.045F, 0.09F, 0.045F, -0.030F, 0.098F, 0.047F, 0xFFFF9AAE, light); // cachetes
            ArcadeGfx.box(vb, p, 0.030F, 0.09F, 0.045F, 0.045F, 0.098F, 0.047F, 0xFFFF9AAE, light);
            if (kind == MolePlan.HEDGEHOG) {
                // púas en la espalda y arriba
                int sp = 0xFF3A3028;
                for (int i = 0; i < 5; i++) {
                    float x = -0.045F + i * 0.0225F;
                    ArcadeGfx.box(vb, p, x - 0.006F, 0.16F, -0.03F, x + 0.006F, 0.19F, 0.0F, sp, lt);
                    ArcadeGfx.box(vb, p, x - 0.006F, 0.04F, -0.07F, x + 0.006F, 0.14F, -0.045F, sp, lt);
                }
            } else if (kind == MolePlan.GOLD) {
                // coronita
                ArcadeGfx.box(vb, p, -0.03F, 0.16F, -0.02F, 0.03F, 0.175F, 0.02F, 0xFFFFF070, FULL);
                for (float x : new float[]{-0.025F, 0F, 0.025F}) {
                    ArcadeGfx.box(vb, p, x - 0.005F, 0.175F, -0.005F, x + 0.005F, 0.19F + (float) Math.sin(time * 0.3 + x * 40) * 0.003F, 0.005F,
                            0xFFFFF070, FULL);
                }
            } else {
                ArcadeGfx.box(vb, p, -0.004F, 0.16F, -0.004F, 0.004F, 0.18F, 0.004F, dark, lt);       // pelito
            }
        }

        /** El mazo: cabeza roja con gomas negras en las puntas y mango de madera de la cabeza al agarre. */
        static void mallet(VB vb, PoseStack ps, float[] head, float[] grip, int lt) {
            float dx = grip[0] - head[0], dy = grip[1] - head[1], dz = grip[2] - head[2];
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            ArcadeGfx.rod(vb, ps, head[0], head[1], head[2], head[0] + dx / len * (len + 0.06F), head[1] + dy / len * (len + 0.06F),
                    head[2] + dz / len * (len + 0.06F), 0.022F, 0xFFD8A860, lt);
            ps.pushPose();
            ps.translate(head[0], head[1], head[2]);
            ps.mulPose(Axis.YP.rotation((float) Math.atan2(dx, dz)));
            PoseStack.Pose p = ps.last();
            ArcadeGfx.box(vb, p, -0.055F, -0.042F, -0.042F, 0.055F, 0.042F, 0.042F, 0xFFE02838, lt);
            ArcadeGfx.box(vb, p, -0.075F, -0.036F, -0.036F, -0.055F, 0.036F, 0.036F, 0xFF1A1418, lt);
            ArcadeGfx.box(vb, p, 0.055F, -0.036F, -0.036F, 0.075F, 0.036F, 0.036F, 0xFF1A1418, lt);
            ArcadeGfx.box(vb, p, -0.04F, 0.042F, -0.02F, 0.04F, 0.046F, 0.02F, 0xFFFF7080, lt);
            ps.popPose();
        }

        @Override
        protected void draw(MoleBE be, float pt, PoseStack ps, Draw d, int light, int overlay) {
            Level level = be.getLevel();
            if (level == null) {
                return;
            }
            long gt = level.getGameTime();
            float time = gt + pt;
            int lt = lit(level, be, light);
            boolean play = be.phase() == MoleBE.PLAY;
            ps.pushPose();
            face(ps, be);
            PoseStack.Pose p = ps.last();
            VB vb = d.cutout(WHITE);
            float ty = MoleBE.TABLE;
            // los agujeros: hoyo oscuro con montículo de tierra alrededor
            for (int h = 0; h < MolePlan.HOLES; h++) {
                float hx = MoleBE.holeX(h), hz = MoleBE.holeZ(h);
                ArcadeGfx.coin(vb, p, hx, ty, hz, MoleBE.HOLE_R, 0.0015F, 0xFF120A06, 0xFF120A06, lt, 16);
                int seg = 14;
                float rr = MoleBE.HOLE_R + 0.008F;
                for (int i = 0; i < seg; i++) {
                    double a0 = Math.PI * 2 * i / seg, a1 = Math.PI * 2 * (i + 1) / seg;
                    ArcadeGfx.rod(vb, ps, hx + (float) Math.cos(a0) * rr, ty + 0.006F, hz + (float) Math.sin(a0) * rr,
                            hx + (float) Math.cos(a1) * rr, ty + 0.006F, hz + (float) Math.sin(a1) * rr, 0.016F, i % 2 == 0 ? 0xFF6A4424 : 0xFF5A381C, lt);
                }
            }
            // los topos: los del juego, o los de la demostración si nadie juega
            MolePlan.Pop[] plan;
            float g;
            if (play) {
                plan = be.plan();
                g = be.gameTime(pt);
            } else {
                long ds = gt / MolePlan.GAME_TICKS;
                if (demo == null || demoSeed != ds) {
                    demo = MolePlan.plan(ds * 31 + 7);
                    demoSeed = ds;
                }
                plan = demo;
                g = (gt % MolePlan.GAME_TICKS) + pt;
            }
            for (int i = 0; i < plan.length; i++) {
                MolePlan.Pop pop = plan[i];
                if (g < pop.start - 1 || g > pop.end() + 6) {
                    continue;
                }
                float up = pop.up(g);
                boolean hit = play && be.wasHit(i);
                float squash = 1;
                if (hit) {
                    float s = gt + pt - be.hitSeen[i];
                    up = Math.max(0, Math.min(up, 1 - s / 6F));
                    squash = 1 - 0.4F * Math.min(1, Math.max(0, s) / 1.5F);
                }
                if (up <= 0) {
                    continue;
                }
                ps.pushPose();
                ps.translate(MoleBE.holeX(pop.hole), ty - 0.17F + up * 0.175F, MoleBE.holeZ(pop.hole));
                if (!hit) {
                    // se mueve un poquito (mira a los lados)
                    ps.mulPose(Axis.YP.rotationDegrees((float) Math.sin(time * 0.25 + i) * 10));
                }
                ps.scale(1, squash, 1);
                critter(vb, ps.last(), pop.kind, hit, time, lt);
                ps.popPose();
            }
            // el mazo: en la mano del que juega, o acostado en la mesa
            if (play) {
                float[] head = be.mallet(pt), grip = be.grip(pt);
                mallet(vb, ps, head, grip, lt);
                // sombrita bajo el mazo (ayuda a atinarle)
                float l = be.lift(pt);
                if (l > 0.2F) {
                    ArcadeGfx.coin(vb, p, head[0], ty + 0.003F, head[2], 0.035F + 0.02F * l, 0.001F, 0xFF234A1A, 0xFF234A1A, lt, 12);
                }
            } else {
                mallet(vb, ps, new float[]{0.31F, ty + 0.045F, 0.36F}, new float[]{0.10F, ty + 0.035F, 0.43F}, lt);
            }
            // el marcador (pared de atrás)
            float bz = -0.268F, x0 = -0.40F, x1 = 0.40F, y0 = 0.92F, y1 = 1.30F;
            ArcadeGfx.box(vb, p, x0 - 0.02F, y0 - 0.02F, bz - 0.004F, x1 + 0.02F, y1 + 0.02F, bz + 0.006F, 0xFF1C4A1C, lt);
            ArcadeGfx.box(vb, p, x0, y0, bz, x1, y1, bz + 0.008F, 0xFF06080A, FULL);
            ArcadeGfx.box(vb, p, -0.005F, y0 + 0.02F, bz, 0.005F, y1 - 0.02F, bz + 0.010F, 0xFF1C4A1C, lt);
            bulbs(vb, p, x0 - 0.01F, y0 - 0.01F, x1 + 0.01F, y1 + 0.01F, bz + 0.010F, gt, 12);
            Texts tx = new Texts();
            float tz = bz + 0.011F;
            if (play && g >= 0) {
                boolean fin = be.frenzy();
                tx.add(Component.translatable("casino.hoop.board_score"), -0.20F, 1.24F, tz, 0.032F, 0xFF9CFF7A, 0.5F);
                tx.add(Component.literal(String.format("%02d", be.score)), -0.20F, 1.02F, tz, 0.17F, 0xFFFF3030, 0.5F);
                tx.add(Component.translatable("casino.hoop.board_time"), 0.20F, 1.24F, tz, 0.032F, 0xFF9CFF7A, 0.5F);
                tx.add(Component.literal(String.format("%02d", be.secondsLeft())), 0.20F, 1.02F, tz, 0.17F,
                        fin && (gt / 4) % 2 == 0 ? 0xFFFFFFFF : 0xFFFFD030, 0.5F);
                if (fin) {
                    tx.add(Component.translatable("casino.mole.board_frenzy"), 0, 0.935F, tz, 0.03F, (gt / 5) % 2 == 0 ? 0xFFFF4040 : 0xFFFFE070, 0.5F);
                }
            } else if (play) {
                int n = Math.max(1, Math.min(3, (int) Math.ceil(-g / 13F)));
                tx.add(Component.literal(String.valueOf(n)), 0, 0.98F, tz, 0.24F, 0xFFFFE070, 0.5F);
            } else if (be.lastScore >= 0 && gt - be.lastEnd < 200) {
                tx.add(Component.translatable("casino.hoop.board_final", be.lastName), 0, 1.24F, tz, 0.03F, 0xFF9CFF7A, 0.5F);
                tx.add(Component.literal(String.format("%02d", be.lastScore)), 0, 1.0F, tz, 0.17F, (gt / 6) % 2 == 0 ? 0xFFFF3030 : 0xFFFFE070, 0.5F);
            } else {
                tx.add(Component.translatable("casino.mole.board_idle"), 0, 1.17F, tz, 0.055F, (gt / 20) % 2 == 0 ? 0xFF9CFF7A : 0xFFFFE070, 0.5F);
                if (be.record > 0) {
                    tx.add(Component.translatable("casino.hoop.board_record", be.record, be.recordName), 0, 1.03F, tz, 0.03F, 0xFFFFE070, 0.5F);
                } else {
                    tx.add(Component.translatable("casino.arcade.one_coin"), 0, 1.03F, tz, 0.035F, 0xFFFFE070, 0.5F);
                }
            }
            tx.add(Component.translatable("casino.mole.marquee"), 0, 1.84F, -0.178F, 0.075F, 0xFF9CFF7A, 0.5F);
            tx.add(Component.translatable("casino.arcade.one_coin"), 0, 0.66F, 0.4722F, 0.035F, 0xFFFFE070, 0.5F);
            tx.flush(ps, d);
            ps.popPose();
        }
    }

    // ================================================================== skee-ball

    public static final class Skee extends CasinoBER<SkeeBE> {
        static final int WOOD = 0xFFC89A5C, WOOD_D = 0xFFA87C44, BALL = 0xFF9A6234, BALL_D = 0xFF6E4220;
        /** Colores de cada aro (en el orden de SkeePhysics.VALUE). */
        static final int[] RING = {0xFFFF4FD8, 0xFFFF4FD8, 0xFFFFC830, 0xFFE83040, 0xFF2AA050, 0xFF2A64C8, 0xFFE8E8F0};

        public Skee(BlockEntityRendererProvider.Context ctx) {
        }

        static void ball(VB vb, PoseStack ps, float x, float y, float z, float spin, int lt) {
            ps.pushPose();
            ps.translate(x, y, z);
            ps.mulPose(Axis.XP.rotationDegrees(spin));
            ArcadeGfx.sphere(vb, ps.last(), 0, 0, 0, SkeePhysics.R, BALL, BALL_D, lt, 10);
            ArcadeGfx.coin(vb, ps.last(), 0, -0.002F, 0, SkeePhysics.R * 1.01F, 0.004F, 0xFF4A2A10, 0xFF4A2A10, lt, 14);
            ps.popPose();
        }

        /** Un plano inclinado de z0 (altura y0) a z1 (altura y1), de x0 a x1. */
        static void slope(VB vb, PoseStack ps, float x0, float x1, float z0, float y0, float z1, float y1, int c, int lt) {
            float len = (float) Math.hypot(z1 - z0, y1 - y0);
            ps.pushPose();
            ps.translate(0, y0, z0);
            ps.mulPose(Axis.XP.rotation((float) Math.atan2(y1 - y0, z0 - z1)));
            ArcadeGfx.top(vb, ps.last(), x0, -len, x1, 0, 0, c, lt);
            ps.popPose();
        }

        /** Entra al marco del tablero (y = 0 es su superficie, -z hacia arriba del tablero). */
        static void boardFrame(PoseStack ps) {
            ps.translate(0, SkeePhysics.BOARD_Y0, SkeePhysics.BOARD_Z0);
            ps.mulPose(Axis.XP.rotation((float) Math.atan2(SkeePhysics.BOARD_Y1 - SkeePhysics.BOARD_Y0, SkeePhysics.BOARD_Z0 - SkeePhysics.BOARD_Z1)));
        }

        @Override
        protected void draw(SkeeBE be, float pt, PoseStack ps, Draw d, int light, int overlay) {
            Level level = be.getLevel();
            if (level == null) {
                return;
            }
            long gt = level.getGameTime();
            int lt = lit(level, be, light);
            boolean play = be.phase() == SkeeBE.PLAY;
            float g = be.gameTime(pt);
            ps.pushPose();
            face(ps, be);
            PoseStack.Pose p = ps.last();
            VB vb = d.cutout(WHITE);
            float ly = SkeePhysics.LANE_Y, hw = SkeePhysics.HALF_W;
            // la pista de madera con sus tablas y flechitas
            ArcadeGfx.top(vb, p, -hw, SkeePhysics.RAMP_Z0, hw, SkeeBE.TRAY_Z + 0.06F, ly, WOOD, lt);
            for (int k = 1; k < 8; k++) {
                float x = -hw + 2 * hw * k / 8;
                ArcadeGfx.top(vb, p, x - 0.003F, SkeePhysics.RAMP_Z0, x + 0.003F, SkeeBE.TRAY_Z + 0.06F, ly + 0.001F, WOOD_D, lt);
            }
            for (int k = 0; k < 3; k++) {
                float z = -0.25F - k * 0.13F;
                int c = (gt / 4 + k) % 3 == 0 ? 0xFFFFE04A : 0xFFE87A20;
                ArcadeGfx.top(vb, p, -0.012F, z - 0.05F, 0.012F, z, ly + 0.002F, c, lt);
                ArcadeGfx.top(vb, p, -0.04F, z - 0.05F, 0.04F, z - 0.035F, ly + 0.002F, c, lt);
            }
            // la rampita y el hueco antes del tablero
            slope(vb, ps, -hw, hw, SkeePhysics.RAMP_Z0, ly, SkeePhysics.RAMP_Z1, ly + SkeePhysics.RAMP_H, 0xFFE0B070, lt);
            ArcadeGfx.box(vb, p, -hw, ly - 0.10F, SkeePhysics.BOARD_Z0 - 0.02F, hw, ly + 0.02F, SkeePhysics.RAMP_Z1, 0xFF1A1028, lt);
            ArcadeGfx.box(vb, p, -hw, ly + SkeePhysics.RAMP_H - 0.01F, SkeePhysics.RAMP_Z1 - 0.012F, hw, ly + SkeePhysics.RAMP_H + 0.006F,
                    SkeePhysics.RAMP_Z1, 0xFFB8BCC8, lt);
            // el tablero inclinado con los aros
            ps.pushPose();
            boardFrame(ps);
            PoseStack.Pose bp = ps.last();
            float len = SkeePhysics.boardLen();
            ArcadeGfx.top(vb, bp, -0.42F, -len - 0.02F, 0.42F, 0.02F, 0, 0xFF1A2A5A, lt);
            for (int i = SkeePhysics.VALUE.length - 1; i >= 0; i--) {
                float hx = SkeePhysics.HX[i], hs = SkeePhysics.HS[i], hr = SkeePhysics.HR[i];
                boolean band = i == 4 || i == 5;   // el 30 y el 20 son anillos alrededor del 40
                int c = RING[i];
                if (be.lastPtsAt > 0 && gt - be.lastPtsAt < 20 && SkeePhysics.VALUE[i] == be.lastPts && (gt / 3) % 2 == 0) {
                    c = 0xFFFFFFFF;   // el aro donde cayó parpadea
                }
                float y = 0.001F * (7 - i);
                if (band) {
                    ArcadeGfx.coin(vb, bp, hx, y, -hs, hr, 0.002F, c, c, lt, 24);
                } else {
                    ArcadeGfx.coin(vb, bp, hx, y, -hs, hr + 0.012F, 0.002F, c, c, lt, 20);
                    ArcadeGfx.coin(vb, bp, hx, y + 0.001F, -hs, hr, 0.002F, 0xFF0A0610, 0xFF0A0610, lt, 20);
                }
            }
            ps.popPose();
            // la jaula de red sobre el tablero
            int netc = 0xFF2A2C36;
            float cz0 = -1.44F, cz1 = -0.90F, cy0 = 1.0F, cy1 = 1.95F, X = 0.43F;
            for (float sx : new float[]{-X, X}) {
                for (int k = 0; k <= 7; k++) {
                    float zz = cz0 + (cz1 - cz0) * k / 7;
                    ArcadeGfx.box(vb, p, sx - 0.0015F, cy0, zz - 0.0015F, sx + 0.0015F, cy1, zz + 0.0015F, netc, lt);
                }
                for (int k = 0; k <= 10; k++) {
                    float yy = cy0 + (cy1 - cy0) * k / 10;
                    ArcadeGfx.box(vb, p, sx - 0.0015F, yy - 0.0015F, cz0, sx + 0.0015F, yy + 0.0015F, cz1, netc, lt);
                }
                ArcadeGfx.box(vb, p, sx - 0.012F, 0.95F, cz1 - 0.012F, sx + 0.012F, cy1 + 0.012F, cz1 + 0.012F, 0xFFB8BCC8, lt);
                ArcadeGfx.box(vb, p, sx - 0.012F, cy1 - 0.012F, cz0, sx + 0.012F, cy1 + 0.012F, cz1, 0xFFB8BCC8, lt);
            }
            for (int k = 0; k <= 8; k++) {
                float xx = -X + 2 * X * k / 8;
                ArcadeGfx.box(vb, p, xx - 0.0015F, cy1 - 0.0015F, cz0, xx + 0.0015F, cy1 + 0.0015F, cz1, netc, lt);
            }
            ArcadeGfx.box(vb, p, -X, cy1 - 0.012F, cz1 - 0.012F, X, cy1 + 0.012F, cz1 + 0.012F, 0xFFB8BCC8, lt);
            // el marcador en la pared del fondo
            float mz = -1.43F, mx0 = -0.40F, mx1 = 0.40F, my0 = 1.48F, my1 = 1.86F;
            ArcadeGfx.box(vb, p, mx0 - 0.02F, my0 - 0.02F, mz - 0.03F, mx1 + 0.02F, my1 + 0.02F, mz, 0xFF143058, lt);
            ArcadeGfx.box(vb, p, mx0, my0, mz, mx1, my1, mz + 0.002F, 0xFF06040C, FULL);
            ArcadeGfx.box(vb, p, 0.10F, my0 + 0.02F, mz, 0.11F, my1 - 0.02F, mz + 0.004F, 0xFF143058, lt);
            bulbs(vb, p, mx0 - 0.01F, my0 - 0.01F, mx1 + 0.01F, my1 + 0.01F, mz + 0.004F, gt, 12);
            // las bolas: las que ruedan, la de tu mano y las que esperan en la charola
            for (int i = 0; i < be.rn; i++) {
                float[] q = be.ball(i, g);
                if (q != null) {
                    ball(vb, ps, q[0], q[1], q[2], -(g - be.rAt[i]) * 30, lt);
                }
            }
            float[] hb = be.heldBall(pt);
            if (hb != null) {
                ball(vb, ps, hb[0], hb[1], hb[2], 0, lt);
            }
            int waiting = play ? Math.max(0, be.ballsLeft() - (hb != null ? 1 : 0)) : SkeePhysics.BALLS;
            for (int i = 0; i < waiting; i++) {
                ball(vb, ps, -0.32F + i * 0.08F, ly + SkeePhysics.R + 0.01F, SkeeBE.TRAY_Z, i * 40, lt);
            }
            // números en los aros (sobre el tablero)
            Texts bt = new Texts();
            for (int i = 0; i < SkeePhysics.VALUE.length; i++) {
                float hs = SkeePhysics.HS[i], hx = SkeePhysics.HX[i], hr = SkeePhysics.HR[i];
                float size = i >= 4 ? 0.035F : 0.03F;
                // el 30 y el 20 se escriben en su anillo (abajo del de 40); los demás arriba de su hoyo
                float at = i == 4 ? hs - 0.068F : i == 5 ? hs - 0.113F : i == 6 ? hs - 0.02F : hs + hr + 0.008F;
                bt.add(Component.literal(String.valueOf(SkeePhysics.VALUE[i])), hx, at - size * 0.3F, 0.004F, size, i == 6 ? 0xFF1A1A28 : 0xFFFFFFFF, 0.5F);
            }
            ps.pushPose();
            boardFrame(ps);
            ps.mulPose(Axis.XP.rotationDegrees(-90));
            bt.flush(ps, d);
            ps.popPose();
            Texts tx = new Texts();
            float tz = mz + 0.004F;
            if (play) {
                tx.add(Component.translatable("casino.hoop.board_score"), -0.15F, 1.79F, tz, 0.032F, 0xFF7CE8FF, 0.5F);
                tx.add(Component.literal(String.format("%03d", be.score)), -0.15F, 1.56F, tz, 0.16F, 0xFFFF3030, 0.5F);
                tx.add(Component.translatable("casino.skee.board_balls"), 0.255F, 1.79F, tz, 0.032F, 0xFF7CE8FF, 0.5F);
                tx.add(Component.literal(String.valueOf(be.ballsLeft())), 0.255F, 1.56F, tz, 0.16F, 0xFFFFD030, 0.5F);
            } else if (be.lastScore >= 0 && gt - be.lastEnd < 200) {
                tx.add(Component.translatable("casino.hoop.board_final", be.lastName), 0, 1.79F, tz, 0.032F, 0xFF7CE8FF, 0.5F);
                tx.add(Component.literal(String.format("%03d", be.lastScore)), 0, 1.56F, tz, 0.16F, (gt / 6) % 2 == 0 ? 0xFFFF3030 : 0xFFFFE070, 0.5F);
            } else {
                tx.add(Component.translatable("casino.skee.board_idle"), 0, 1.72F, tz, 0.055F, (gt / 20) % 2 == 0 ? 0xFF7CE8FF : 0xFFFFE070, 0.5F);
                if (be.record > 0) {
                    tx.add(Component.translatable("casino.hoop.board_record", be.record, be.recordName), 0, 1.58F, tz, 0.03F, 0xFFFFE070, 0.5F);
                } else {
                    tx.add(Component.translatable("casino.arcade.one_coin"), 0, 1.58F, tz, 0.035F, 0xFFFFE070, 0.5F);
                }
            }
            tx.add(Component.translatable("casino.skee.marquee"), 0, 1.90F, mz + 0.004F, 0.07F, 0xFFFFE070, 0.5F);
            tx.add(Component.translatable("casino.skee.marquee"), 0, 0.62F, 0.4722F, 0.06F, 0xFF7CE8FF, 0.5F);
            tx.add(Component.translatable("casino.arcade.one_coin"), 0, 0.52F, 0.4722F, 0.032F, 0xFFFFE070, 0.5F);
            tx.flush(ps, d);
            ps.popPose();
        }
    }
}
