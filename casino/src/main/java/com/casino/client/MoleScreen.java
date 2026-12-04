package com.casino.client;

import com.casino.arcade.ArcadePacket;
import com.casino.arcade.MoleBE;
import com.casino.game.MolePlan;
import com.casino.net.CasinoNet;
import com.casino.plat.client.CasinoScreen;
import com.casino.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * Pantalla de "¡Golpea al topo!" (transparente: ves la mesa en primera persona con el mazo en tu mano, {@link ClawView}). El mazo va a
 * donde apunta el ratón (sobre la mesa) y el clic da el golpe. También se puede pegar con las teclas 1 a 9 (como el teclado numérico:
 * 7-8-9 la fila del fondo, 1-2-3 la de enfrente).
 */
public final class MoleScreen extends CasinoScreen {
    private final BlockPos pos;
    private int age;
    private boolean wasOwner;
    private int doneFor;
    private float ax, az;
    private int sent = Integer.MIN_VALUE, resend;
    /** Para la prueba automática: mazo fijo (NaN = usar el ratón). */
    private static float testX = Float.NaN, testZ = Float.NaN;

    static void test(float x, float z) {
        testX = x;
        testZ = z;
    }

    public MoleScreen(BlockPos pos) {
        super(Component.translatable("block.casino.mole_machine"));
        this.pos = pos;
    }

    private MoleBE be() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof MoleBE m ? m : null;
    }

    private boolean mine(MoleBE m) {
        var p = Minecraft.getInstance().player;
        return m != null && p != null && m.isOwner(p.getUUID()) && m.phase() == MoleBE.PLAY;
    }

    @Override
    protected void init() {
        if (age == 0) {
            ClawView.begin(pos);
        }
    }

    @Override
    public void removed() {
        ClawView.end();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static int q(float v) {
        return Math.max(0, Math.min(1000, Math.round((v + 1) * 500)));
    }

    @Override
    public void tick() {
        age++;
        var p = Minecraft.getInstance().player;
        MoleBE m = be();
        if (m == null || p == null || p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5) > 8 * 8) {
            onClose();
            return;
        }
        boolean mine = mine(m);
        wasOwner |= mine;
        if (!mine && !wasOwner && age > 30) {
            onClose();
            return;
        }
        if (mine) {
            ClawView.tick(m);
            float x = Float.isNaN(testX) ? ax : testX, z = Float.isNaN(testZ) ? az : testZ;
            m.localX = x;
            m.localZ = z;
            m.localAt = m.getLevel().getGameTime();
            int v = q(x) * 1001 + q(z);
            if (Math.abs(v / 1001 - sent / 1001) > 20 || Math.abs(v % 1001 - sent % 1001) > 20 || --resend <= 0) {
                sent = v;
                resend = 4;
                CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.MOLE_AIM, pos, v));
            }
        }
        if (wasOwner && !mine && ++doneFor > 70) {
            onClose();
        }
    }

    /** El agujero más cercano a donde está el mazo, o 9 si está entre agujeros. */
    private static int nearest(float x, float z) {
        int best = 9;
        float bd = 0.5F * 0.5F;
        for (int h = 0; h < MolePlan.HOLES; h++) {
            float dx = x - MolePlan.col(h), dz = z - MolePlan.row(h);
            float d = dx * dx + dz * dz;
            if (d < bd) {
                bd = d;
                best = h;
            }
        }
        return best;
    }

    private void whack(int hole) {
        MoleBE m = be();
        if (m == null || !mine(m) || m.gameTick() < 0) {
            return;
        }
        if (hole < 9) {
            ax = MolePlan.col(hole);
            az = MolePlan.row(hole);
            m.localX = ax;
            m.localZ = az;
            m.localAt = m.getLevel().getGameTime();
        }
        m.localWhack = m.getLevel().getGameTime();
        CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.MOLE_WHACK, pos, hole));
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        if (b == 0) {
            float px = Float.isNaN(testX) ? ax : testX, pz = Float.isNaN(testZ) ? az : testZ;
            whack(nearest(px, pz));
            return true;
        }
        return false;
    }

    /** Teclas 1 a 9 como el teclado numérico (7-8-9 = fila del fondo). */
    @Override
    protected boolean onKey(int key, int scan, int mods) {
        int n = -1;
        if (key >= 49 && key <= 57) {
            n = key - 49;
        } else if (key >= 321 && key <= 329) {
            n = key - 321;
        }
        if (n >= 0) {
            int col = n % 3, row = 2 - n / 3;
            whack(row * 3 + col);
            return true;
        }
        if (key == 32) {
            whack(nearest(ax, az));
            return true;
        }
        return super.onKey(key, scan, mods);
    }

    private void big(G g, Component c, int y, float scale, int color) {
        g.push();
        g.translate(width / 2.0, y, 0);
        g.scale(scale, scale, 1);
        g.drawString(font, c, -font.width(c) / 2, 0, color, true);
        g.pop();
    }

    @Override
    protected void draw(G g, int mouseX, int mouseY, float pt) {
        MoleBE m = be();
        if (m == null) {
            return;
        }
        // del ratón a la mesa (medido con la cámara: la fila del fondo queda un poco arriba del centro y la de enfrente abajo)
        float half = height / 2F;
        float nx = (mouseX - width / 2F) / half, ny = -(mouseY - height / 2F) / half;
        float z = ny >= -0.10F ? (ny + 0.10F) / -0.19F : (ny + 0.10F) / -0.24F;
        z = Math.max(-1.2F, Math.min(1.2F, z));
        float sx = 0.36F + z * (z < 0 ? 0.04F : 0.05F);
        ax = Math.max(-1.2F, Math.min(1.2F, nx / sx));
        az = z;
        boolean mine = mine(m);
        int gtk = m.gameTick();
        int w = 170, x0 = 8, y0 = 8;
        g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 + 48, 0xC0102A10);
        g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 - 1, 0xFF7CFF5A);
        g.fill(x0 - 2, y0 + 47, x0 + w + 2, y0 + 48, 0xFFFFE04A);
        Component title = Component.translatable("casino.mole.title").withStyle(ChatFormatting.BOLD);
        g.drawString(font, title, x0 + (w - font.width(title)) / 2, y0 + 2, 0xFF9CFF7A, true);
        if (m.phase() == MoleBE.PLAY) {
            g.drawString(font, Component.translatable("casino.mole.score", m.score), x0 + 8, y0 + 14, 0xFFFFFFFF, true);
            boolean fin = m.frenzy();
            String t = m.secondsLeft() + "s";
            g.drawString(font, t, x0 + w - 8 - font.width(t), y0 + 14, fin && (gtk / 5) % 2 == 0 ? 0xFFFF4040 : 0xFFFFE04A, true);
            g.drawString(font, Component.translatable("casino.mole.hits", m.hits), x0 + 8, y0 + 26, 0xFFB8F0FF, false);
            float f = Math.max(0, Math.min(1, 1 - Math.max(0, gtk) / (float) MolePlan.GAME_TICKS));
            g.fill(x0 + 8, y0 + 38, x0 + w - 8, y0 + 43, 0xFF143014);
            g.fill(x0 + 8, y0 + 38, x0 + 8 + Math.round((w - 16) * f), y0 + 43, fin ? 0xFFFF4040 : 0xFF7CFF5A);
        } else if (m.lastScore >= 0 && wasOwner) {
            Component s = Component.translatable("casino.mole.final", m.lastScore, MolePlan.tickets(m.lastScore));
            g.drawString(font, s, x0 + 8, y0 + 18, 0xFFFFFFFF, true);
        } else {
            g.drawString(font, Component.translatable("casino.mole.wait"), x0 + 8, y0 + 18, 0xFFFFFFFF, true);
        }
        if (m.phase() != MoleBE.PLAY) {
            return;
        }
        if (gtk < 0) {
            int n = (-gtk + 12) / 13;
            big(g, Component.literal(n > 0 ? String.valueOf(Math.min(3, n)) : "").withStyle(ChatFormatting.BOLD), height / 2 - 70, 4F, 0xFFFFE04A);
        } else if (gtk < 18) {
            big(g, Component.translatable("casino.mole.go").withStyle(ChatFormatting.BOLD), height / 2 - 70, 3.5F, 0xFF7CFF5A);
        } else if (gtk >= MolePlan.GAME_TICKS - MolePlan.FINAL_TICKS && gtk < MolePlan.GAME_TICKS - MolePlan.FINAL_TICKS + 40) {
            big(g, Component.translatable("casino.mole.frenzy").withStyle(ChatFormatting.BOLD), height / 2 - 80, 2.2F, 0xFFFF6A3A);
            big(g, Component.translatable("casino.mole.frenzy2").withStyle(ChatFormatting.BOLD), height / 2 - 58, 1.2F, 0xFFFFE070);
        } else if (gtk >= MolePlan.GAME_TICKS) {
            big(g, Component.translatable("casino.mole.time_up").withStyle(ChatFormatting.BOLD), height / 2 - 70, 3F, 0xFFFF4040);
        }
        if (m.combo >= 3 && gtk >= 0 && gtk < MolePlan.GAME_TICKS) {
            big(g, Component.translatable("casino.mole.combo", m.combo).withStyle(ChatFormatting.BOLD), 14, 1.5F,
                    (gtk / 3) % 2 == 0 ? 0xFFFFD040 : 0xFFFF8A1E);
        }
        long since = m.getLevel().getGameTime() - m.lastPtsAt;
        if (since >= 0 && since < 16) {
            String s = (m.lastPts > 0 ? "+" : "") + m.lastPts;
            big(g, Component.literal(s).withStyle(ChatFormatting.BOLD), height / 2 - 30 - (int) since * 2, 2.5F,
                    m.lastPts > 0 ? 0xFF7CFF5A : 0xFFFF4040);
        }
        if (mine) {
            Component keys = Component.translatable("casino.mole.keys");
            g.drawString(font, keys, (width - font.width(keys)) / 2, height - 20, 0xFFE0D8FF, true);
        }
    }
}
