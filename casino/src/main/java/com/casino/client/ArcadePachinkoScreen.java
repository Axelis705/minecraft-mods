package com.casino.client;

import com.casino.arcade.ArcadePacket;
import com.casino.arcade.PachinkoBE;
import com.casino.game.PachinkoBoard;
import com.casino.net.CasinoNet;
import com.casino.plat.client.CasinoScreen;
import com.casino.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Panel del pachinko (a la derecha; el tablero se ve en la máquina). Compras bolitas con monedas arcade, giras la perilla (rueda del
 * ratón, A/D o las flechas, o arrastrando la barra) y mantienes ESPACIO (o el botón LANZAR) para que salgan bolitas sin parar.
 */
public final class ArcadePachinkoScreen extends CasinoScreen {
    private static final int W = 150;
    private static float power = 0.5F;
    private final BlockPos pos;
    private boolean space;
    private boolean dragging;
    private int cooldown;
    private boolean aimed;
    private Button fire;
    private int left;
    private int top;
    private int lastMx = -1;
    private int lastMy = -1;

    public ArcadePachinkoScreen(BlockPos pos) {
        super(Component.translatable("block.casino.pachinko"));
        this.pos = pos;
    }

    private PachinkoBE be() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof PachinkoBE b ? b : null;
    }

    @Override
    protected void init() {
        left = width - W - 10;
        top = Math.max(6, height / 2 - 122);
        var p = Minecraft.getInstance().player;
        if (!aimed && p != null) {
            aimed = true;
            double dx = pos.getX() + 0.5 - p.getX(), dz = pos.getZ() + 0.5 - p.getZ(), dy = pos.getY() + 1.1 - p.getEyeY();
            float yaw = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90F;
            p.setYRot(yaw);
            p.setYHeadRot(yaw);
            p.setXRot((float) Math.max(-25, Math.min(30, -Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI)));
        }
        addRenderableWidget(Button.builder(Component.translatable("casino.pachinko.buy", PachinkoBoard.BALLS_PER_COIN, 1),
                b -> CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.PACHINKO_BUY, pos, 1))).bounds(left + 6, top + 44, W - 12, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("casino.pachinko.buy", PachinkoBoard.BALLS_PER_COIN * 5, 5),
                b -> CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.PACHINKO_BUY, pos, 5))).bounds(left + 6, top + 64, W - 12, 18).build());
        fire = addRenderableWidget(Button.builder(Component.translatable("casino.pachinko.fire").withStyle(ChatFormatting.BOLD), b -> {
        }).bounds(left + 6, top + 128, W - 12, 22).build());
        addRenderableWidget(Button.builder(Component.translatable("casino.cashier.close"), b -> onClose()).bounds(left + 6, Math.min(top + 222, height - 22), W - 12, 18).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private boolean overFire(double mx, double my) {
        return mx >= fire.getX() && mx < fire.getX() + fire.getWidth() && my >= fire.getY() && my < fire.getY() + fire.getHeight();
    }

    @Override
    public void tick() {
        var p = Minecraft.getInstance().player;
        PachinkoBE b = be();
        if (b == null || p == null || p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5) > 7 * 7) {
            onClose();
            return;
        }
        boolean holding = space || (leftDown() && overFire(lastMx, lastMy));
        if (cooldown > 0) {
            cooldown--;
        }
        if (holding && cooldown == 0 && b.credits(p.getUUID()) > 0) {
            CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.PACHINKO_FIRE, pos, Math.round(power * 1000)));
            cooldown = PachinkoBE.FIRE_EVERY;
        }
        fire.active = b.credits(p.getUUID()) > 0;
    }

    private void nudge(float d) {
        power = Math.max(0, Math.min(1, Math.round((power + d) * 100) / 100F));
    }

    @Override
    protected boolean onKey(int key, int scan, int mods) {
        if (key == 32) {
            space = true;
            return true;
        }
        if (key == 263 || KeyChars.is(key, scan, 'A')) {
            nudge(-0.02F);
            return true;
        }
        if (key == 262 || KeyChars.is(key, scan, 'D')) {
            nudge(0.02F);
            return true;
        }
        return super.onKey(key, scan, mods);
    }

    @Override
    protected boolean onKeyRelease(int key, int scan, int mods) {
        if (key == 32) {
            space = false;
            return true;
        }
        return false;
    }

    @Override
    protected boolean onScroll(double x, double y, double delta) {
        nudge(delta > 0 ? 0.02F : -0.02F);
        return true;
    }

    private int barX0() {
        return left + 10;
    }

    private int barX1() {
        return left + W - 10;
    }

    private int barY() {
        return top + 108;
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        if (b == 0 && x >= barX0() - 3 && x <= barX1() + 3 && Math.abs(y - barY()) <= 6) {
            dragging = true;
            power = (float) Math.max(0, Math.min(1, (x - barX0()) / (barX1() - barX0())));
            return true;
        }
        return super.onClick(x, y, b);
    }

    @Override
    protected boolean onDrag(double x, double y, int b, double dx, double dy) {
        if (dragging) {
            power = (float) Math.max(0, Math.min(1, (x - barX0()) / (barX1() - barX0())));
            return true;
        }
        return super.onDrag(x, y, b, dx, dy);
    }

    @Override
    protected boolean onRelease(double x, double y, int b) {
        dragging = false;
        return super.onRelease(x, y, b);
    }

    @Override
    protected void draw(G g, int mx, int my, float pt) {
        lastMx = mx;
        lastMy = my;
        PachinkoBE b = be();
        var p = Minecraft.getInstance().player;
        int h = Math.min(244, height - top - 2);
        g.fill(left - 2, top - 2, left + W + 2, top + h + 2, 0xFF3FE8FF);
        g.fill(left - 1, top - 1, left + W + 1, top + h + 1, 0xFF0C0620);
        g.fill(left, top, left + W, top + 18, 0xFF5A1080);
        Component title = Component.translatable("casino.pachinko.title").withStyle(ChatFormatting.BOLD);
        g.drawString(font, title, left + (W - font.width(title)) / 2, top + 5, 0xFFFFE070, true);
        int credits = b == null || p == null ? 0 : b.credits(p.getUUID());
        Component c = Component.translatable("casino.pachinko.balls", credits);
        g.drawString(font, c, left + (W - font.width(c)) / 2, top + 26, 0xFFFFFFFF, true);
        // perilla
        g.drawString(font, Component.translatable("casino.pachinko.power", Math.round(power * 100)), left + 10, top + 92, 0xFFB8F0FF, false);
        int y = barY();
        g.fill(barX0(), y - 2, barX1(), y + 2, 0xFF2A1450);
        int kx = barX0() + Math.round((barX1() - barX0()) * power);
        g.fill(barX0(), y - 2, kx, y + 2, 0xFFFF4FD8);
        g.fill(kx - 3, y - 6, kx + 3, y + 6, 0xFFFFE070);
        // fiebre
        int ty = top + 154;
        if (b != null && b.feverLeft > 0) {
            Component f = Component.translatable("casino.pachinko.fever_left", b.feverLeft).withStyle(ChatFormatting.BOLD);
            int blink = (Minecraft.getInstance().level.getGameTime() / 4) % 2 == 0 ? 0xFFFF5050 : 0xFFFFE070;
            g.drawString(font, f, left + (W - font.width(f)) / 2, ty, blink, true);
        } else {
            for (FormattedCharSequence line : font.split(Component.translatable("casino.pachinko.hint"), W - 12)) {
                if (ty > Math.min(top + 222, height - 22) - 10) {
                    break;   // pantalla chica: lo que no cabe no se escribe encima del botón
                }
                g.drawString(font, line, left + 6, ty, 0xFF9C8CC8, false);
                ty += 9;
            }
        }
        drawWidgets(g, mx, my, pt);
        if (b != null && p != null && b.busyFor(p.getUUID())) {
            Component busy = Component.translatable("casino.pachinko.busy", b.shooterName()).withStyle(ChatFormatting.YELLOW);
            g.drawString(font, busy, (width - font.width(busy)) / 2, 8, 0xFFFFFFFF, true);
        }
    }
}
