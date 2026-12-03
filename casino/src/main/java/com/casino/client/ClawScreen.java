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
 * Pantalla de la máquina de garra (transparente: se ve la máquina). Mientras dura el tiempo mueves la garra con WASD o las flechas
 * (arriba = hacia el fondo) y la bajas con ESPACIO; si se acaba el tiempo baja sola. Esc cierra la pantalla (la garra baja sola).
 */
public final class ClawScreen extends CasinoScreen {
    private final BlockPos pos;
    private boolean up, down, left, right;
    private int sent = -1;
    private int resend;
    private int age;
    private boolean aimed;
    private boolean wasOwner;
    private int doneFor;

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
        var p = Minecraft.getInstance().player;
        if (!aimed && p != null) {
            aimed = true;
            // mirar la máquina desde enfrente, un poco hacia abajo
            double dx = pos.getX() + 0.5 - p.getX();
            double dz = pos.getZ() + 0.5 - p.getZ();
            double dy = pos.getY() + 1.1 - p.getEyeY();
            float yaw = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90F;
            float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI);
            p.setYRot(yaw);
            p.setYHeadRot(yaw);
            p.setXRot(Math.max(-10, Math.min(40, pitch)));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int bits() {
        return (up ? ClawBE.IN_W : 0) | (down ? ClawBE.IN_S : 0) | (left ? ClawBE.IN_A : 0) | (right ? ClawBE.IN_D : 0);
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
        if (mine && c.phase() == ClawBE.MOVE) {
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
            ClawBE c = be();
            if (mine(c) && c.phase() == ClawBE.MOVE) {
                CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.CLAW_DROP, pos, 0));
            }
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
    protected void draw(G g, int mx, int my, float pt) {
        ClawBE c = be();
        if (c == null) {
            return;
        }
        int w = 230;
        int x0 = (width - w) / 2;
        int y0 = 8;
        g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 + 50, 0xC0180A30);
        g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 - 1, 0xFFFF4FD8);
        g.fill(x0 - 2, y0 + 49, x0 + w + 2, y0 + 50, 0xFF3FE8FF);
        Component title = Component.translatable("casino.claw.title").withStyle(ChatFormatting.BOLD);
        g.drawString(font, title, x0 + (w - font.width(title)) / 2, y0 + 3, 0xFFFF7BE5, true);
        int ph = c.phase();
        if (ph == ClawBE.MOVE && mine(c)) {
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
