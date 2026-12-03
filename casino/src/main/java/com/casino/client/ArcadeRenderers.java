package com.casino.client;

import com.casino.Casino;
import com.casino.arcade.ArcadeBE;
import com.casino.arcade.ClawBE;
import com.casino.arcade.DuckRaceBE;
import com.casino.arcade.PachinkoBE;
import com.casino.arcade.PusherBE;
import com.casino.game.ClawRules;
import com.casino.game.DuckRace;
import com.casino.game.PachinkoBoard;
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
 * Renderizadores de la sala recreativa. El mueble de cada máquina es un modelo de bloque; aquí se dibuja lo que se mueve: la garra y
 * los premios, las monedas y la repisa, el tablero del pachinko con sus bolitas y la pantalla de la carrera de patos.
 * Coordenadas locales: x a la derecha del jugador, y hacia arriba (0 = piso de la máquina, 2 = techo), z hacia el jugador.
 */
public final class ArcadeRenderers {
    static final ResourceLocation WHITE = Ids.rl(Casino.MODID, "textures/entity/arcade/white.png");
    static final ResourceLocation BOARD = Ids.rl(Casino.MODID, "textures/entity/arcade/pachinko_board.png");
    static final ResourceLocation DUCK = Ids.rl(Casino.MODID, "textures/entity/arcade/duck_body.png");
    static final ResourceLocation DUCK_DETAIL = Ids.rl(Casino.MODID, "textures/entity/arcade/duck_detail.png");
    static final ResourceLocation COIN = Ids.rl(Casino.MODID, "textures/entity/arcade/coin_face.png");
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
        int nx = 9, ny = 2;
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

        public Claw(BlockEntityRendererProvider.Context ctx) {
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
            int ti = (int) t;
            float drop = ClawRules.drop(ph, ti) + (ClawRules.drop(ph, ti + 1) - ClawRules.drop(ph, ti)) * (t - ti);
            float close = ClawRules.close(ph, (int) t);
            float headTop = RAIL - 0.08F;
            float headLow = FLOOR + 0.13F;
            float headY = headTop - drop * (headTop - headLow);

            ps.pushPose();
            face(ps, be);
            PoseStack.Pose p = ps.last();
            VB vb = d.cutout(WHITE);
            // puente y carrito
            ArcadeGfx.box(vb, p, -0.44F, RAIL, cz - 0.018F, 0.44F, RAIL + 0.025F, cz + 0.018F, 0xFFC8CCD8, lt);
            ArcadeGfx.box(vb, p, cx - 0.035F, RAIL - 0.025F, cz - 0.03F, cx + 0.035F, RAIL + 0.03F, cz + 0.03F, 0xFF8C93A8, lt);
            // cable
            ArcadeGfx.box(vb, p, cx - 0.004F, headY + 0.04F, cz - 0.004F, cx + 0.004F, RAIL - 0.025F, cz + 0.004F, 0xFF303038, lt);
            // cabeza
            ArcadeGfx.box(vb, p, cx - 0.03F, headY, cz - 0.03F, cx + 0.03F, headY + 0.045F, cz + 0.03F, 0xFFE0B040, lt);
            ArcadeGfx.box(vb, p, cx - 0.02F, headY + 0.045F, cz - 0.02F, cx + 0.02F, headY + 0.06F, cz + 0.02F, 0xFFB08020, lt);
            // tres dedos
            float open = (1 - close);
            for (int i = 0; i < 3; i++) {
                double a = Math.PI * 2 * i / 3 + Math.PI / 6;
                float ox = (float) Math.cos(a), oz = (float) Math.sin(a);
                float spread = 0.025F + open * 0.045F;
                float kx = cx + ox * spread, kz = cz + oz * spread;
                float ky = headY - 0.06F;
                ArcadeGfx.rod(vb, ps, cx + ox * 0.02F, headY + 0.005F, cz + oz * 0.02F, kx, ky, kz, 0.009F, 0xFFD8DCE8, lt);
                float tx = kx - ox * (0.018F + close * 0.012F), tz = kz - oz * (0.018F + close * 0.012F);
                ArcadeGfx.rod(vb, ps, kx, ky, kz, tx, ky - 0.035F, tz, 0.008F, 0xFFD8DCE8, lt);
            }
            p = ps.last();
            // premios
            int specialAt = -1;
            float specialY = 0, specialX = 0, specialZ = 0;
            for (int i = 0; i < be.n; i++) {
                float rr = ClawRules.RADIUS[be.kinds[i]];
                float px = be.xs[i], pz = be.zs[i], py = FLOOR + rr;
                boolean carried = i == be.held && (ph == ClawBE.UP || ph == ClawBE.CARRY || ph == ClawBE.RELEASE || ph == ClawBE.GRAB);
                if (carried) {
                    if (ph == ClawBE.GRAB) {
                        float f = Math.min(1, t / ClawRules.GRAB_TICKS);
                        px += (cx - px) * f;
                        pz += (cz - pz) * f;
                    } else {
                        px = cx;
                        pz = cz;
                        py = headY - 0.075F - rr * 0.6F;
                        if (ph == ClawBE.RELEASE) {
                            py -= Math.min(1, t / 4F) * (py - (FLOOR - 0.2F));
                        }
                    }
                }
                int col = capsuleColor(be, i);
                if (be.kinds[i] == ClawRules.SPECIAL) {
                    specialAt = i;
                    specialX = px;
                    specialY = py;
                    specialZ = pz;
                    ArcadeGfx.sphere(vb, p, px, py, pz, rr, 0xFFFFE070, 0xFFFFE070, lt, 6);
                    continue;
                }
                int low = be.kinds[i] == ClawRules.GOLD ? 0xFFE8A020 : 0xFFF4F4FA;
                ArcadeGfx.sphere(vb, p, px, py, pz, rr, col, low, lt, 8);
            }
            // palanca y botón
            float mvx = be.x - be.px, mvz = be.z - be.pz;
            float tilt = (ph == ClawBE.MOVE) ? 1 : 0;
            float sx = 0.17F, sy = 0.955F, sz = 0.52F;
            ArcadeGfx.box(vb, p, sx - 0.025F, sy - 0.01F, sz - 0.025F, sx + 0.025F, sy + 0.005F, sz + 0.025F, 0xFF202028, lt);
            float lx = Math.signum(mvx) * 0.025F * tilt, lz = Math.signum(mvz) * 0.025F * tilt;
            ArcadeGfx.rod(vb, ps, sx, sy, sz, sx + lx, sy + 0.08F, sz + lz, 0.01F, 0xFF303038, lt);
            p = ps.last();
            ArcadeGfx.sphere(vb, p, sx + lx, sy + 0.085F, sz + lz, 0.02F, 0xFFE02040, 0xFFE02040, lt, 6);
            // vidrio de la boca
            float qx0 = ClawRules.CHUTE_X - ClawRules.CHUTE_R, qx1 = ClawRules.CHUTE_X + ClawRules.CHUTE_R;
            float qz0 = ClawRules.CHUTE_Z - ClawRules.CHUTE_R, qz1 = ClawRules.CHUTE_Z + ClawRules.CHUTE_R;
            ArcadeGfx.top(vb, p, qx0, qz0, qx1, qz1, FLOOR + 0.001F, 0xFF0A0614, lt);

            // neón (sin sombra)
            VB gl = d.glow(WHITE);
            p = ps.last();
            int nc = neon(gt, 0);
            float y = FLOOR + 0.004F;
            ArcadeGfx.box(gl, p, qx0, y, qz0 - 0.004F, qx1, y + 0.006F, qz0, nc, FULL);
            ArcadeGfx.box(gl, p, qx0, y, qz1, qx1, y + 0.006F, qz1 + 0.004F, nc, FULL);
            ArcadeGfx.box(gl, p, qx0 - 0.004F, y, qz0, qx0, y + 0.006F, qz1, nc, FULL);
            ArcadeGfx.box(gl, p, qx1, y, qz0, qx1 + 0.004F, y + 0.006F, qz1, nc, FULL);
            boolean btn = ph == ClawBE.MOVE && (gt / 5) % 2 == 0;
            ArcadeGfx.discFront(gl, p, 0.33F, 0.975F, 0.54F, 0.028F, btn ? 0xFFFF3050 : 0xFF601020, FULL, 10);
            bulbs(gl, p, -0.44F, 1.80F, 0.44F, 1.97F, 0.485F, gt);
            if (be.kinds.length > 0 && ph == ClawBE.MOVE) {
                // sombra de la garra en el piso: ayuda a apuntar
                ArcadeGfx.top(gl, p, cx - 0.012F, cz - 0.012F, cx + 0.012F, cz + 0.012F, FLOOR + 0.003F, 0x80FF4FD8, FULL);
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
            tx.add(Component.translatable("casino.arcade.one_coin"), 0, 0.80F, 0.481F, 0.035F, 0xFFFFE070, 0.5F);
            tx.flush(ps, d);
            ps.popPose();
        }
    }

    // ================================================================== empuja-monedas

    public static final class Pusher extends CasinoBER<PusherBE> {
        static final float X0 = -0.40F, W = 0.80F, Z0 = -0.34F, D = 0.74F, Y = 0.80F;

        public Pusher(BlockEntityRendererProvider.Context ctx) {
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
            double simT = s.tick + pt;
            ps.pushPose();
            face(ps, be);
            PoseStack.Pose p = ps.last();
            VB vb = d.cutout(WHITE);
            // repisa
            float plate = Z0 + PusherSim.plate((long) Math.floor(simT)) * D;
            float plate2 = Z0 + PusherSim.plate((long) Math.floor(simT) + 1) * D;
            float pz = plate + (plate2 - plate) * (float) (simT - Math.floor(simT));
            ArcadeGfx.box(vb, p, X0, Y, -0.46F, X0 + W, Y + 0.07F, pz, 0xFFB8BED0, lt);
            ArcadeGfx.box(vb, p, X0, Y + 0.07F, -0.46F, X0 + W, Y + 0.075F, pz - 0.01F, 0xFF6A7088, lt);
            // monedas y cápsulas
            float coinR = PusherSim.COIN_R * 0.78F;
            for (int i = 0; i < s.n; i++) {
                float x = X0 + s.x[i] * W;
                float z = Z0 + Math.min(1.02F, s.z[i]) * D;
                if (s.capsule[i]) {
                    int c = CAPS[Math.floorMod(s.id[i], CAPS.length)];
                    ArcadeGfx.sphere(vb, p, x, Y + 0.062F, z, PusherSim.CAPSULE_R * 0.74F, c, 0xFFF4F4FA, lt, 8);
                } else {
                    // las monedas apiladas en la orilla se ven un poquito más altas
                    float lift = (PusherSim.hash(s.id[i], 5) < 0.25F) ? 0.011F : 0;
                    ArcadeGfx.coin(vb, p, x, Y + 0.001F + lift, z, coinR, 0.010F, 0xFFE8B830, 0xFFA87A18, lt, 10);
                }
            }
            // carrito de arriba con la moneda lista
            float ax = X0 + 0.06F + PusherBE.aim(simT) * (W - 0.12F);
            ArcadeGfx.box(vb, p, X0, 1.395F, -0.02F, X0 + W, 1.405F, 0.0F, 0xFF8C93A8, lt);
            ArcadeGfx.box(vb, p, ax - 0.04F, 1.36F, -0.035F, ax + 0.04F, 1.44F, 0.015F, 0xFFE0B040, lt);
            ArcadeGfx.discFront(vb, p, ax, 1.335F, 0.0F, 0.028F, 0xFFE8B830, lt, 10);

            VB gl = d.glow(WHITE);
            p = ps.last();
            // orilla de la repisa iluminada y la mira del carrito
            ArcadeGfx.box(gl, p, X0, Y + 0.02F, pz, X0 + W, Y + 0.03F, pz + 0.004F, neon(gt, 1), FULL);
            ArcadeGfx.box(gl, p, ax - 0.003F, Y + 0.002F, Z0 + PusherSim.LAND_Z0 * D, ax + 0.003F, Y + 0.004F, Z0 + PusherSim.LAND_Z1 * D, 0x90FF4FD8, FULL);
            ArcadeGfx.box(gl, p, X0, Y - 0.005F, Z0 + D, X0 + W, Y, Z0 + D + 0.006F, neon(gt, 2), FULL);
            bulbs(gl, p, -0.44F, 1.80F, 0.44F, 1.97F, 0.485F, gt);

            Texts tx = new Texts();
            tx.add(Component.translatable("casino.pusher.marquee"), 0, 1.83F, 0.49F, 0.07F, 0xFF3FE8FF, 0.5F);
            if (gt - be.shownAt < 60 && be.shownWin > 0 && (gt / 4) % 2 == 0) {
                tx.add(Component.translatable("casino.arcade.plus_tickets", be.shownWin), 0, 1.58F, 0.47F, 0.06F, 0xFFFFE070, 0.5F);
            } else if (be.pending() > 0) {
                tx.add(Component.translatable("casino.pusher.tray_sign", be.pending()), 0, 1.58F, 0.47F, 0.04F, 0xFF8CF08C, 0.5F);
            }
            tx.add(Component.translatable("casino.arcade.one_coin"), 0, 0.62F, 0.481F, 0.035F, 0xFFFFE070, 0.5F);
            tx.flush(ps, d);
            ps.popPose();
        }
    }

    // ================================================================== pachinko

    public static final class Pachinko extends CasinoBER<PachinkoBE> {
        static final float BX = -0.42F, BY = 0.40F, S = 0.84F, Z = 0.385F;

        public Pachinko(BlockEntityRendererProvider.Context ctx) {
        }

        static float x(float bx) {
            return BX + bx * S;
        }

        static float y(float by) {
            return BY + by * S;
        }

        @Override
        protected void draw(PachinkoBE be, float pt, PoseStack ps, Draw d, int light, int overlay) {
            Level level = be.getLevel();
            if (level == null) {
                return;
            }
            long gt = level.getGameTime();
            int lt = lit(level, be, light);
            boolean fever = be.feverLeft > 0;
            ps.pushPose();
            face(ps, be);
            PoseStack.Pose p = ps.last();
            VB art = d.cutout(BOARD);
            ArcadeGfx.front(art, p, x(0), y(0), x(1), y(PachinkoBoard.H), Z, 0xFFFFFFFF, lt, 0, 0, 1, 1);
            VB vb = d.cutout(WHITE);
            p = ps.last();
            // clavos
            float pr = PachinkoBoard.PIN_R * S;
            for (int i = 0; i < PachinkoBoard.PIN_X.length; i++) {
                float px = x(PachinkoBoard.PIN_X[i]), py = y(PachinkoBoard.PIN_Y[i]);
                ArcadeGfx.box(vb, p, px - pr, py - pr, Z, px + pr, py + pr, Z + 0.018F, 0xFFE8D088, lt);
            }
            // pantalla (marco)
            ArcadeGfx.box(vb, p, x(PachinkoBoard.LCD_X0) - 0.01F, y(PachinkoBoard.LCD_Y0) - 0.01F, Z, x(PachinkoBoard.LCD_X1) + 0.01F,
                    y(PachinkoBoard.LCD_Y1) + 0.01F, Z + 0.02F, 0xFFE0B040, lt);
            // bolsas
            float sw = PachinkoBoard.START_W * S;
            ArcadeGfx.box(vb, p, x(PachinkoBoard.START_X) - sw, y(PachinkoBoard.START_Y) - 0.025F, Z, x(PachinkoBoard.START_X) + sw,
                    y(PachinkoBoard.START_Y), Z + 0.02F, 0xFFE02040, lt);
            float tw = (fever ? PachinkoBoard.TULIP_W_FEVER : PachinkoBoard.TULIP_W) * S;
            for (float tx : PachinkoBoard.TULIP_X) {
                float cx = x(tx), cy = y(PachinkoBoard.TULIP_Y);
                ArcadeGfx.box(vb, p, cx - 0.012F, cy - 0.022F, Z, cx + 0.012F, cy, Z + 0.02F, 0xFFFF6090, lt);
                ArcadeGfx.box(vb, p, cx - tw - 0.006F, cy - 0.004F, Z, cx - tw, cy + 0.03F, Z + 0.02F, 0xFFFF3070, lt);
                ArcadeGfx.box(vb, p, cx + tw, cy - 0.004F, Z, cx + tw + 0.006F, cy + 0.03F, Z + 0.02F, 0xFFFF3070, lt);
            }
            float aw = PachinkoBoard.ATT_W * S;
            float ay = y(PachinkoBoard.ATT_Y);
            ArcadeGfx.box(vb, p, x(PachinkoBoard.ATT_X) - aw, ay - (fever ? 0.03F : 0.008F), Z, x(PachinkoBoard.ATT_X) + aw, ay, Z + 0.02F,
                    fever ? 0xFF30E060 : 0xFF404858, lt);
            // bolitas
            float br = PachinkoBoard.BALL_R * S;
            for (PachinkoBE.Ball b : be.balls) {
                float t = gt + pt - b.start;
                if (t < 0) {
                    continue;
                }
                PachinkoBoard.Path path = b.path();
                ArcadeGfx.sphere(vb, p, x(path.xAt(t)), y(path.yAt(t)), Z + 0.012F, br, 0xFFE8ECF4, 0xFFB0B8C8, FULL, 6);
            }
            // pantalla (fondo; los números van encima)
            ArcadeGfx.front(vb, p, x(PachinkoBoard.LCD_X0), y(PachinkoBoard.LCD_Y0), x(PachinkoBoard.LCD_X1), y(PachinkoBoard.LCD_Y1), Z + 0.021F,
                    fever ? ArcadeGfx.mix(0xFF300848, 0xFF701060, (gt % 20) / 20F) : 0xFF120A30, FULL);
            // perilla
            float kx = 0.31F, ky = 0.24F, kz = 0.50F;
            ArcadeGfx.discFront(vb, p, kx, ky, kz, 0.05F, 0xFF202028, lt, 14);
            ps.pushPose();
            ps.translate(kx, ky, kz + 0.002F);
            ps.mulPose(Axis.ZP.rotationDegrees(135 - be.knob * 270));
            ArcadeGfx.box(vb, ps.last(), -0.006F, 0, 0, 0.006F, 0.045F, 0.006F, 0xFFE0B040, lt);
            ps.popPose();
            p = ps.last();

            VB gl = d.glow(WHITE);
            if (fever) {
                ArcadeGfx.box(gl, p, x(PachinkoBoard.ATT_X) - aw, ay + 0.002F, Z + 0.02F, x(PachinkoBoard.ATT_X) + aw, ay + 0.006F, Z + 0.024F, neon(gt, 3), FULL);
            }
            bulbs(gl, p, -0.44F, 1.82F, 0.44F, 1.97F, 0.485F, gt);

            Texts tx = new Texts();
            // la tragamonedas de la pantalla
            float since = gt + pt - be.reelsAt;
            float cy = y((PachinkoBoard.LCD_Y0 + PachinkoBoard.LCD_Y1) / 2) - 0.035F;
            float lw = (x(PachinkoBoard.LCD_X1) - x(PachinkoBoard.LCD_X0)) / 3;
            for (int i = 0; i < 3; i++) {
                float stopAt = 16 + 10 * i;
                boolean spinning = since >= 0 && since < stopAt;
                int digit = spinning ? 1 + (int) Math.floorMod((long) ((gt + i * 3) / 2), 9L) : be.reels[i];
                boolean jp = be.reelsJackpot && since >= stopAt && since < 120;
                int col = jp ? ((gt / 3) % 2 == 0 ? 0xFFFFE070 : 0xFFFF4FD8) : spinning ? 0xFF9CA8FF : 0xFFFFFFFF;
                tx.add(Component.literal(String.valueOf(digit)), x(PachinkoBoard.LCD_X0) + lw * (i + 0.5F), cy, Z + 0.024F, 0.07F, col, 0.5F);
            }
            boolean reach = since >= 26 && since < 36 && be.reels[0] == be.reels[1];
            if (reach) {
                tx.add(Component.translatable("casino.pachinko.reach"), 0, y(PachinkoBoard.LCD_Y1) - 0.045F, Z + 0.024F, 0.035F, 0xFFFF5050, 0.5F);
            }
            if (fever) {
                tx.add(Component.translatable("casino.pachinko.fever_sign", be.feverLeft), 0, y(PachinkoBoard.LCD_Y0) + 0.01F, Z + 0.024F, 0.03F,
                        (gt / 4) % 2 == 0 ? 0xFFFFE070 : 0xFFFF4FD8, 0.5F);
            }
            tx.add(Component.translatable("casino.pachinko.marquee"), 0, 1.845F, 0.49F, 0.07F, 0xFFFFE070, 0.5F);
            tx.flush(ps, d);
            ps.popPose();
        }
    }

    // ================================================================== carrera de patos

    public static final class Ducks extends CasinoBER<DuckRaceBE> {
        static final float X0 = -0.42F, X1 = 0.42F, Y0 = 0.98F, Y1 = 1.79F, Z = 0.456F;
        static final int[] DUCK_COLORS = DuckBetScreen.COLORS;

        public Ducks(BlockEntityRendererProvider.Context ctx) {
        }

        @Override
        protected void draw(DuckRaceBE be, float pt, PoseStack ps, Draw d, int light, int overlay) {
            Level level = be.getLevel();
            if (level == null) {
                return;
            }
            long gt = level.getGameTime();
            float time = gt + pt;
            DuckRace r = be.race();
            int ph = be.phase();
            float t = be.phaseTime(pt);
            double secs = ph == DuckRaceBE.RACE ? t / 20.0 : ph == DuckRaceBE.RESULT ? 999 : 0;
            ps.pushPose();
            face(ps, be);
            PoseStack.Pose p = ps.last();
            float head = 0.085F;
            float laneTop = Y1 - head, laneBot = Y0 + 0.02F;
            float lh = (laneTop - laneBot) / DuckRace.N;
            float startX = X0 + 0.08F, finishX = X1 - 0.07F;
            VB vb = d.cutout(WHITE);
            ArcadeGfx.front(vb, p, X0, Y0, X1, Y1, Z, 0xFF081430, FULL);
            ArcadeGfx.front(vb, p, X0, laneTop, X1, Y1, Z + 0.0005F, 0xFF14508A, FULL);
            for (int i = 0; i < DuckRace.N; i++) {
                float ly0 = laneTop - (i + 1) * lh, ly1 = laneTop - i * lh;
                boolean win = ph == DuckRaceBE.RESULT && r.winner() == i;
                int water = win ? ArcadeGfx.mix(0xFF2A7AD0, 0xFFFFD040, 0.35F + 0.25F * (float) Math.sin(time * 0.4)) : (i % 2 == 0 ? 0xFF1E6AB8 : 0xFF2A7AD0);
                ArcadeGfx.front(vb, p, X0 + 0.005F, ly0 + 0.003F, X1 - 0.005F, ly1 - 0.003F, Z + 0.001F, water, FULL);
                // olitas que corren
                for (int k = 0; k < 7; k++) {
                    float wx = X0 + 0.02F + ((k * 0.13F + (float) ((time * 0.006 + i * 0.37) % 0.13)) % 0.8F);
                    ArcadeGfx.front(vb, p, wx, ly0 + lh * 0.3F, wx + 0.03F, ly0 + lh * 0.3F + 0.004F, Z + 0.0015F, 0xFF6FB8F0, FULL);
                }
            }
            // meta a cuadros
            for (int k = 0; k < 16; k++) {
                float yy0 = laneBot + (laneTop - laneBot) * k / 16, yy1 = laneBot + (laneTop - laneBot) * (k + 1) / 16;
                ArcadeGfx.front(vb, p, finishX, yy0, finishX + 0.012F, yy1, Z + 0.002F, k % 2 == 0 ? 0xFFFFFFFF : 0xFF101010, FULL);
                ArcadeGfx.front(vb, p, finishX + 0.012F, yy0, finishX + 0.024F, yy1, Z + 0.002F, k % 2 == 1 ? 0xFFFFFFFF : 0xFF101010, FULL);
            }
            // los patos (cuerpo de color + detalles encima)
            float size = Math.min(lh * 0.9F, 0.09F);
            float[] dx = new float[DuckRace.N], dy = new float[DuckRace.N], rot = new float[DuckRace.N];
            for (int i = 0; i < DuckRace.N; i++) {
                double prog = Math.min(1.08, r.progress(i, secs));
                dx[i] = startX + (float) prog * (finishX - startX - size * 0.4F);
                dy[i] = laneTop - (i + 0.5F) * lh + (float) Math.sin(time * 0.35 + i * 1.7) * lh * 0.06F;
                rot[i] = ph == DuckRaceBE.RACE && r.spinning(i, secs) ? (float) ((time * 0.6) % (Math.PI * 2)) : 0;
            }
            VB body = d.cutout(DUCK);
            p = ps.last();
            for (int i = 0; i < DuckRace.N; i++) {
                sprite(body, p, dx[i], dy[i], size, rot[i], Z + 0.003F, 0xFF000000 | DUCK_COLORS[r.color[i] % DUCK_COLORS.length]);
            }
            VB det = d.cutout(DUCK_DETAIL);
            p = ps.last();
            for (int i = 0; i < DuckRace.N; i++) {
                sprite(det, p, dx[i], dy[i], size, rot[i], Z + 0.004F, 0xFFFFFFFF);
            }
            VB gl = d.glow(WHITE);
            p = ps.last();
            bulbs(gl, p, -0.44F, 1.86F, 0.44F, 1.97F, 0.485F, gt);

            Texts tx = new Texts();
            float tz = Z + 0.006F;
            Component title = Component.translatable("casino.ducks.marquee");
            tx.add(title, X0 + 0.02F, Y1 - head + 0.018F, tz, 0.05F, 0xFFFFE070, 0F);
            Component right = switch (ph) {
                case DuckRaceBE.BET -> Component.translatable("casino.ducks.sign_bet", (be.betLeft() + 19) / 20);
                case DuckRaceBE.RACE -> Component.translatable("casino.ducks.sign_race");
                default -> Component.translatable("casino.ducks.sign_win", r.winner() + 1);
            };
            tx.add(right, X1 - 0.02F, Y1 - head + 0.022F, tz, 0.04F, ph == DuckRaceBE.BET && be.betLeft() < 100 && (gt / 4) % 2 == 0 ? 0xFFFF5050 : 0xFFFFFFFF, 1F);
            for (int i = 0; i < DuckRace.N; i++) {
                float ly = laneTop - (i + 1) * lh + lh * 0.28F;
                tx.add(Component.literal(String.valueOf(i + 1)), X0 + 0.02F, ly, tz, lh * 0.5F, 0xFFFFFFFF, 0F);
                if (ph == DuckRaceBE.BET) {
                    tx.add(Component.translatable("casino.ducks.name." + r.name[i]), startX + size + 0.02F, ly, tz, lh * 0.42F, 0xFFE8F4FF, 0F);
                    tx.add(Component.literal("x" + r.mult[i]), finishX - 0.015F, ly, tz, lh * 0.48F, 0xFFFFE070, 1F);
                } else if (ph == DuckRaceBE.RESULT) {
                    int place = r.place[i];
                    String medal = place == 0 ? "1º" : place == 1 ? "2º" : place == 2 ? "3º" : "";
                    if (!medal.isEmpty()) {
                        tx.add(Component.literal(medal), finishX - 0.04F, ly, tz, lh * 0.5F, place == 0 ? 0xFFFFD040 : place == 1 ? 0xFFD8D8E0 : 0xFFE09050, 1F);
                    }
                }
            }
            if (ph == DuckRaceBE.BET && be.bets.isEmpty() && (gt / 20) % 2 == 0) {
                tx.add(Component.translatable("casino.ducks.waiting"), 0, Y0 + 0.03F, tz + 0.001F, 0.032F, 0xFFFF7BE5, 0.5F);
            }
            tx.flush(ps, d);
            ps.popPose();
        }

        /** Un pato de frente (mirando a la derecha), girado {@code rot} si está en el remolino. */
        private static void sprite(VB vb, PoseStack.Pose p, float cx, float cy, float size, float rot, float z, int c) {
            float h = size / 2;
            float[][] q = {{-h, -h, 0, 1}, {h, -h, 1, 1}, {h, h, 1, 0}, {-h, h, 0, 0}};
            float cs = (float) Math.cos(rot), sn = (float) Math.sin(rot);
            for (float[] v : q) {
                float x = cx + v[0] * cs - v[1] * sn, y = cy + v[0] * sn + v[1] * cs;
                vb.v(p, x, y, z, ArcadeGfx.r(c), ArcadeGfx.g(c), ArcadeGfx.b(c), 255, v[2], v[3], net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                        FULL, 0, 0, 1);
            }
        }
    }
}
