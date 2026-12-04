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

    /** Radio del círculo de la palanca (en pixeles de la interfaz): el ratón lejos del centro = palanca inclinada. */
    private int ring() {
        return Math.max(30, Math.min(width, height) / 6);
    }

    /** Letrero del centro: cuál y desde cuándo (tick del mundo). */
    private Component banner;
    private int bannerColor;
    private long bannerAt = -999;
    private int seenPhase = -1;
    private long seenSlip, seenWin;

    private void show(Component c, int color) {
        banner = c;
        bannerColor = color;
        var l = Minecraft.getInstance().level;
        bannerAt = l == null ? 0 : l.getGameTime();
    }

    @Override
    protected void draw(G g, int mouseX, int mouseY, float pt) {
        ClawBE c = be();
        if (c == null) {
            return;
        }
        long gt = c.getLevel().getGameTime();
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
        boolean mine = mine(c);
        boolean moving = ph == ClawBE.MOVE && mine;
        // letreros cuando pasa algo
        if (ph != seenPhase) {
            if (mine || wasOwner) {
                if (ph == ClawBE.DOWN) {
                    show(Component.translatable("casino.claw.screen_luck"), ArcadeHud.PINK);
                } else if (ph == ClawBE.UP && c.held >= 0) {
                    show(Component.translatable("casino.claw.state_holding"), ArcadeHud.YELLOW);
                } else if (ph == ClawBE.UP) {
                    show(Component.translatable("casino.claw.banner_miss"), 0xFFB8B0D0);
                }
            }
            seenPhase = ph;
        }
        if (c.slipTime != seenSlip) {
            if (seenSlip != 0 && gt - c.slipTime < 10) {
                show(Component.translatable("casino.claw.banner_slip"), ArcadeHud.ORANGE);
            }
            seenSlip = c.slipTime;
        }
        if (c.winAt != seenWin) {
            if (seenWin != 0 && gt - c.winAt < 10 && wasOwner) {
                show(Component.translatable("casino.claw.banner_win"), ArcadeHud.GREEN);
            }
            seenWin = c.winAt;
        }
        // arriba a la izquierda: el nombre de la máquina y qué está pasando
        Component title = Component.translatable("casino.claw.title").withStyle(ChatFormatting.BOLD);
        String k = switch (ph) {
            case ClawBE.MOVE -> mine ? "casino.claw.state_move" : "casino.claw.state_wait";
            case ClawBE.DOWN -> "casino.claw.state_down";
            case ClawBE.GRAB -> "casino.claw.state_grab";
            case ClawBE.UP, ClawBE.CARRY -> c.held >= 0 ? "casino.claw.state_holding" : "casino.claw.state_empty";
            case ClawBE.RELEASE -> c.held >= 0 ? "casino.claw.state_win" : "casino.claw.state_empty";
            default -> wasOwner ? "casino.claw.state_again" : "casino.claw.state_wait";
        };
        Component state = Component.translatable(k);
        int pw = Math.max(font.width(title), font.width(state)) + 20;
        ArcadeHud.panel(g, 8, 8, 8 + pw, 38, ArcadeHud.PINK);
        g.drawString(font, title, 18, 13, 0xFFFF7BE5, true);
        g.drawString(font, state, 18, 25, 0xFFE8E0FF, false);
        // arriba a la derecha: el reloj
        if (moving) {
            int left = c.moveLeft();
            ArcadeHud.timer(g, font, width - 30, 30, 18, left / (float) ClawRules.MOVE_TICKS, (left + 19) / 20, ArcadeHud.CYAN, gt);
        }
        // abajo: la palanca (derecha) y el botón (izquierda), como en la máquina
        if (mine && ph != ClawBE.IDLE) {
            ArcadeHud.joystick(g, width - 44, height - 46, 22, c.tiltX(pt), c.tiltZ(pt), moving);
            boolean hurry = moving && c.moveLeft() < 5 * 20;
            ArcadeHud.button(g, 44, height - 48, 14, c.press(pt), hurry, gt);
            ArcadeHud.text(g, font, Component.translatable("casino.claw.button"), 44, height - 28, 1F, hurry ? ArcadeHud.RED : 0xFFE0D8FF, 0.5F);
        }
        if (moving) {
            ArcadeHud.hint(g, font, width, height - 22, age, Component.translatable("casino.hud.mouse").getString() + " / WASD",
                    Component.translatable("casino.claw.hint_move").getString(), Component.translatable("casino.hud.click").getString() + " / "
                            + Component.translatable("casino.hud.space").getString(), Component.translatable("casino.claw.hint_drop").getString());
        }
        // el letrero del centro (arriba de la garra, sin taparla)
        float since = gt + pt - bannerAt;
        if (banner != null && since < 36) {
            ArcadeHud.banner(g, font, banner.copy().withStyle(ChatFormatting.BOLD), cx, height * 0.30F, 2F,
                    ArcadeHud.alpha(bannerColor, since > 28 ? 1 - (since - 28) / 8F : 1), since);
        }
    }
}
