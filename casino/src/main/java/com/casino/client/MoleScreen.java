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

    private Component banner;
    private int bannerColor;
    private long bannerAt = -999, seenPts = -99;

    @Override
    protected void draw(G g, int mouseX, int mouseY, float pt) {
        MoleBE m = be();
        if (m == null) {
            return;
        }
        long now = m.getLevel().getGameTime();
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
        boolean play = m.phase() == MoleBE.PLAY;
        if (m.lastPtsAt != seenPts) {
            if (seenPts > 0 && now - m.lastPtsAt < 10) {
                banner = Component.literal((m.lastPts > 0 ? "+" : "") + m.lastPts);
                bannerColor = m.lastPts >= 3 ? ArcadeHud.YELLOW : m.lastPts > 0 ? ArcadeHud.GREEN : ArcadeHud.RED;
                bannerAt = now;
            }
            seenPts = m.lastPtsAt;
        }
        Component title = Component.translatable("casino.mole.title").withStyle(ChatFormatting.BOLD);
        ArcadeHud.panel(g, 8, 8, 140, 52, ArcadeHud.GREEN);
        g.drawString(font, title, 16, 13, 0xFF9CFF7A, true);
        if (play) {
            ArcadeHud.text(g, font, Component.literal(String.valueOf(m.score)), 16, 24, 2F, ArcadeHud.WHITE, 0F);
            g.drawString(font, Component.translatable("casino.hoop.points_word"), 16 + font.width(String.valueOf(m.score)) * 2 + 4, 31, 0xFFB8B0D0, false);
            g.drawString(font, Component.translatable("casino.mole.hits", m.hits), 16, 42, 0xFFB8F0FF, false);
        } else if (m.lastScore >= 0 && wasOwner) {
            g.drawString(font, Component.translatable("casino.mole.final", m.lastScore, MolePlan.tickets(m.lastScore)), 16, 28, ArcadeHud.WHITE, true);
        } else {
            g.drawString(font, Component.translatable("casino.mole.wait"), 16, 28, ArcadeHud.WHITE, true);
        }
        if (!play) {
            return;
        }
        boolean fin = m.frenzy();
        float frac = Math.max(0, Math.min(1, 1 - Math.max(0, gtk) / (float) MolePlan.GAME_TICKS));
        ArcadeHud.timer(g, font, width - 30, 30, 18, frac, m.secondsLeft(), fin ? ArcadeHud.RED : ArcadeHud.GREEN, now);
        // los avisos van arriba (la mesa queda abajo, a la vista)
        float cy = height * 0.16F + 10;
        if (gtk < 0) {
            int n = Math.min(3, (-gtk + 12) / 13);
            if (n > 0) {
                ArcadeHud.banner(g, font, Component.literal(String.valueOf(n)).withStyle(ChatFormatting.BOLD), width / 2F, cy, 3.5F, ArcadeHud.YELLOW,
                        (-gtk) % 13 == 0 ? 0 : 13 - (-gtk) % 13 + pt);
            }
        } else if (gtk < 18) {
            ArcadeHud.banner(g, font, Component.translatable("casino.mole.go").withStyle(ChatFormatting.BOLD), width / 2F, cy, 3F, ArcadeHud.GREEN, gtk + pt);
        } else if (gtk >= MolePlan.GAME_TICKS - MolePlan.FINAL_TICKS && gtk < MolePlan.GAME_TICKS - MolePlan.FINAL_TICKS + 40) {
            ArcadeHud.banner(g, font, Component.translatable("casino.mole.frenzy").withStyle(ChatFormatting.BOLD), width / 2F, cy, 2.2F, ArcadeHud.ORANGE,
                    gtk - (MolePlan.GAME_TICKS - MolePlan.FINAL_TICKS) + pt);
            ArcadeHud.text(g, font, Component.translatable("casino.mole.frenzy2"), width / 2F, cy + 16, 1F, ArcadeHud.YELLOW, 0.5F);
        } else if (gtk >= MolePlan.GAME_TICKS) {
            ArcadeHud.banner(g, font, Component.translatable("casino.mole.time_up").withStyle(ChatFormatting.BOLD), width / 2F, cy, 3F, ArcadeHud.RED,
                    gtk - MolePlan.GAME_TICKS + pt);
        }
        if (m.combo >= 3 && gtk >= 0 && gtk < MolePlan.GAME_TICKS) {
            ArcadeHud.text(g, font, Component.translatable("casino.mole.combo", m.combo).withStyle(ChatFormatting.BOLD), 74, 58, 1F,
                    (gtk / 3) % 2 == 0 ? 0xFFFFD040 : 0xFFFF8A1E, 0.5F);
        }
        float since = now + pt - bannerAt;
        if (banner != null && since < 14 && gtk >= 18) {
            // los puntos saltan cerca del mazo, hacia arriba
            ArcadeHud.text(g, font, banner.copy().withStyle(ChatFormatting.BOLD), mouseX, mouseY - 20 - since * 2, 2F,
                    ArcadeHud.alpha(bannerColor, since > 9 ? 1 - (since - 9) / 5F : 1), 0.5F);
        }
        if (mine) {
            ArcadeHud.hint(g, font, width, height - 22, age, Component.translatable("casino.hud.mouse").getString(),
                    Component.translatable("casino.mole.hint_move").getString(), Component.translatable("casino.hud.click").getString() + " / 1-9",
                    Component.translatable("casino.mole.hint_whack").getString());
        }
    }
}
