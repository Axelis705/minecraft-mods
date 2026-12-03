package com.casino.client;

import com.casino.arcade.ArcadePacket;
import com.casino.arcade.ClawBE;
import com.casino.game.ClawRules;
import com.casino.net.CasinoNet;
import com.casino.plat.client.CasinoScreen;
import com.casino.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * Pantalla de la máquina de garra (transparente: se ve la máquina y tu personaje). Tu personaje camina hasta los controles y la cámara
 * se pone detrás de tu hombro ({@link ClawView}). La palanca se mueve con el ratón (lejos del centro = palanca inclinada hacia ese
 * lado) o con WASD / flechas; clic o ESPACIO aprieta el botón y baja la garra. Si se acaba el tiempo baja sola.
 */
public final class ClawScreen extends CasinoScreen {
    private final BlockPos pos;
    private boolean up, down, left, right;
    private int sent = -1;
    private int resend;
    private int age;
    private boolean wasOwner;
    private int doneFor;
    /** Palanca del ratón (-1 a 1). */
    private float mx, mz;
    /** Para la prueba automática: palanca fija (NaN = usar el ratón). */
    private static float testX = Float.NaN, testZ = Float.NaN;

    static void test(float x, float z) {
        testX = x;
        testZ = z;
    }

    public ClawScreen(BlockPos pos) {
        super(Component.translatable("block.casino.claw_machine"));
        this.pos = pos;
    }

    private ClawBE be() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof ClawBE c ? c : null;
    }

    private boolean mine(ClawBE c) {
        var p = Minecraft.getInstance().player;
        return c != null && p != null && c.isOwner(p.getUUID());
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

    private static final float DEAD = 0.3F;

    private int bits() {
        boolean w = up || mz < -DEAD, s = down || mz > DEAD, a = left || mx < -DEAD, d = right || mx > DEAD;
        return (w ? ClawBE.IN_W : 0) | (s ? ClawBE.IN_S : 0) | (a ? ClawBE.IN_A : 0) | (d ? ClawBE.IN_D : 0);
    }

    @Override
    public void tick() {
        age++;
        var p = Minecraft.getInstance().player;
        ClawBE c = be();
        if (c == null || p == null || p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5) > 8 * 8) {
            onClose();
            return;
        }
        boolean mine = mine(c);
        wasOwner |= mine;
        if (!mine && age > 30) {
            onClose();   // el servidor no dejó jugar (sin monedas u ocupada)
            return;
        }
        if (mine) {
            ClawView.tick(c);
        }
        if (mine && c.phase() == ClawBE.MOVE) {
            // la palanca de este cliente: teclas si hay, si no el ratón
            float kx = (right ? 1 : 0) - (left ? 1 : 0), kz = (down ? 1 : 0) - (up ? 1 : 0);
            c.localX = kx != 0 || kz != 0 ? kx : mx;
            c.localZ = kx != 0 || kz != 0 ? kz : mz;
            c.localAt = c.getLevel().getGameTime();
            int b = bits();
            if (b != sent || --resend <= 0) {
                sent = b;
                resend = 10;
                CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.CLAW_INPUT, pos, b));
            }
        }
        if (wasOwner && c.phase() == ClawBE.IDLE) {
            if (++doneFor > 30) {
                onClose();
            }
        }
    }

    private void press() {
        ClawBE c = be();
        if (mine(c) && c.phase() == ClawBE.MOVE) {
            CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.CLAW_DROP, pos, 0));
        }
    }

    private boolean set(int key, int scan, boolean v) {
        if (key == 265 || KeyChars.is(key, scan, 'W')) {
            up = v;
        } else if (key == 264 || KeyChars.is(key, scan, 'S')) {
            down = v;
        } else if (key == 263 || KeyChars.is(key, scan, 'A')) {
            left = v;
        } else if (key == 262 || KeyChars.is(key, scan, 'D')) {
            right = v;
        } else {
            return false;
        }
        return true;
    }

    @Override
    protected boolean onKey(int key, int scan, int mods) {
        if (key == 32 || key == 257 || key == 335) {
            press();
            return true;
        }
        if (set(key, scan, true)) {
            return true;
        }
        return super.onKey(key, scan, mods);
    }

    @Override
    protected boolean onKeyRelease(int key, int scan, int mods) {
        return set(key, scan, false);
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        if (b == 0) {
            press();
            return true;
        }
        return false;
    }

    /** Radio del círculo de la palanca (en pixeles de la interfaz). */
    private int ring() {
        return Math.max(30, Math.min(width, height) / 6);
    }

    @Override
    protected void draw(G g, int mouseX, int mouseY, float pt) {
        ClawBE c = be();
        if (c == null) {
            return;
        }
        int cx = width / 2, cy = height / 2;
        int r = ring();
        float fx = (mouseX - cx) / (float) r, fz = (mouseY - cy) / (float) r;
        float len = (float) Math.sqrt(fx * fx + fz * fz);
        if (len > 1) {
            fx /= len;
            fz /= len;
        }
        mx = Float.isNaN(testX) ? fx : testX;
        mz = Float.isNaN(testZ) ? fz : testZ;
        int ph = c.phase();
        boolean moving = ph == ClawBE.MOVE && mine(c);
        if (moving) {
            // el círculo de la palanca: la bolita sigue al ratón
            int seg = 40;
            for (int i = 0; i < seg; i++) {
                double a = Math.PI * 2 * i / seg;
                int px = cx + (int) Math.round(Math.cos(a) * r), py = cy + (int) Math.round(Math.sin(a) * r);
                g.fill(px - 1, py - 1, px + 1, py + 1, 0x70FFFFFF);
            }
            int dz = Math.round(r * DEAD);
            for (int i = 0; i < 16; i++) {
                double a = Math.PI * 2 * i / 16;
                int px = cx + (int) Math.round(Math.cos(a) * dz), py = cy + (int) Math.round(Math.sin(a) * dz);
                g.fill(px, py, px + 1, py + 1, 0x50FFFFFF);
            }
            int kx = cx + Math.round(c.tiltX(pt) * r), ky = cy + Math.round(c.tiltZ(pt) * r);
            g.fill(cx, cy, cx + 1, cy + 1, 0x90FFFFFF);
            g.fill(kx - 4, ky - 4, kx + 4, ky + 4, 0xC0E02040);
            g.fill(kx - 3, ky - 3, kx + 1, ky - 1, 0xC0FF8090);
        }
        int w = 236;
        int x0 = (width - w) / 2;
        int y0 = 8;
        g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 + 50, 0xC0180A30);
        g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 - 1, 0xFFFF4FD8);
        g.fill(x0 - 2, y0 + 49, x0 + w + 2, y0 + 50, 0xFF3FE8FF);
        Component title = Component.translatable("casino.claw.title").withStyle(ChatFormatting.BOLD);
        g.drawString(font, title, x0 + (w - font.width(title)) / 2, y0 + 3, 0xFFFF7BE5, true);
        if (moving) {
            float f = c.moveLeft() / (float) ClawRules.MOVE_TICKS;
            int bw = w - 16;
            g.fill(x0 + 8, y0 + 16, x0 + 8 + bw, y0 + 22, 0xFF2A1450);
            int col = f > 0.35F ? 0xFF3FE8FF : f > 0.15F ? 0xFFFFD040 : 0xFFFF4040;
            g.fill(x0 + 8, y0 + 16, x0 + 8 + Math.round(bw * f), y0 + 22, col);
            String secs = String.valueOf((c.moveLeft() + 19) / 20);
            g.drawString(font, secs, x0 + w - 8 - font.width(secs), y0 + 25, 0xFFFFFFFF, true);
            g.drawString(font, Component.translatable("casino.claw.keys"), x0 + 8, y0 + 25, 0xFFE0D8FF, false);
            g.drawString(font, Component.translatable("casino.claw.keys2"), x0 + 8, y0 + 36, 0xFFB8F0FF, false);
        } else {
            String k = switch (ph) {
                case ClawBE.DOWN -> "casino.claw.state_down";
                case ClawBE.GRAB -> "casino.claw.state_grab";
                case ClawBE.UP, ClawBE.CARRY -> c.held >= 0 ? "casino.claw.state_holding" : "casino.claw.state_empty";
                case ClawBE.RELEASE -> c.held >= 0 ? "casino.claw.state_win" : "casino.claw.state_empty";
                case ClawBE.IDLE -> wasOwner ? "casino.claw.state_again" : "casino.claw.state_wait";
                default -> "casino.claw.state_wait";
            };
            Component s = Component.translatable(k);
            g.drawString(font, s, x0 + (w - font.width(s)) / 2, y0 + 24, 0xFFFFFFFF, true);
        }
    }
}
