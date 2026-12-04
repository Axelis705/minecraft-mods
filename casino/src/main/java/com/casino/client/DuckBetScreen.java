package com.casino.client;

import com.casino.arcade.ArcadePacket;
import com.casino.arcade.DuckRaceBE;
import com.casino.game.DuckRace;
import com.casino.net.CasinoNet;
import com.casino.plat.client.CasinoScreen;
import com.casino.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Apuestas de la carrera de patos: eliges pato y cuántas monedas, y ves el multiplicador de cada uno y el tiempo que queda. */
public final class DuckBetScreen extends CasinoScreen {
    private static final int W = 260;
    private static final int H = 250;
    private static final int[] AMOUNTS = {1, 2, 5, 10};
    /** Color de cada pato (el mismo que en la pantalla de la máquina). */
    public static final int[] COLORS = {0xFFFFD83A, 0xFFFF5A5A, 0xFF4FC3FF, 0xFF5BE05B, 0xFFFF8BD8, 0xFFFF9A2E, 0xFFB07CFF, 0xFFF4F4F4};
    private static int amount = 1;
    private final BlockPos pos;
    private int duck = -1;
    private int left;
    private int top;

    public DuckBetScreen(BlockPos pos) {
        super(Component.translatable("block.casino.duck_race"));
        this.pos = pos;
    }

    private DuckRaceBE be() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof DuckRaceBE d ? d : null;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private boolean open, canBet;

    @Override
    public void tick() {
        var p = Minecraft.getInstance().player;
        DuckRaceBE d = be();
        if (d == null || p == null || p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5) > 8 * 8) {
            onClose();
            return;
        }
        open = d.phase() == DuckRaceBE.BET && d.betLeft() >= 20;
        canBet = open && duck >= 0 && d.coinsOf(p.getUUID()) < DuckRace.MAX_COINS;
    }

    private int rowY(int i) {
        return top + 44 + i * 21;
    }

    /** Fichas de cantidad: centro x de la i-ésima, y la y de todas. */
    private int chipX(int i) {
        return left + 30 + i * 34;
    }

    private int chipY() {
        return top + H - 44;
    }

    /** El botón de apostar y el de cerrar (rectángulos). */
    private int[] betBox() {
        return new int[]{left + W - 106, top + H - 56, left + W - 12, top + H - 32};
    }

    private int[] closeBox() {
        return new int[]{left + W - 22, top + 5, left + W - 8, top + 19};
    }

    private static boolean in(int[] b, double x, double y) {
        return x >= b[0] && x < b[2] && y >= b[1] && y < b[3];
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        if (in(closeBox(), x, y)) {
            onClose();
            return true;
        }
        for (int i = 0; i < DuckRace.N; i++) {
            if (x >= left + 10 && x < left + W - 10 && y >= rowY(i) - 2 && y < rowY(i) + 18) {
                duck = i;
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        com.casino.registry.ModSounds.CHIP.get(), 1.4F, 0.6F));
                return true;
            }
        }
        for (int i = 0; i < AMOUNTS.length; i++) {
            if (open && Math.hypot(x - chipX(i), y - chipY()) <= 13) {
                amount = AMOUNTS[i];
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        com.casino.registry.ModSounds.CHIP.get(), 1.0F + i * 0.15F, 0.6F));
                return true;
            }
        }
        if (canBet && in(betBox(), x, y)) {
            CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.DUCK_BET, pos, duck * 1000 + amount));
            return true;
        }
        return super.onClick(x, y, b);
    }

    /** Un patito de perfil (círculo del cuerpo, cabeza y pico) para la lista. */
    private static void duckIcon(G g, int x, int y, int col) {
        ArcadeHud.disc(g, x, y + 2, 6, 0xFF000000 | col);
        ArcadeHud.disc(g, x + 4, y - 4, 4, 0xFF000000 | col);
        g.fill(x + 7, y - 4, x + 11, y - 2, 0xFFFF8C1E);
        g.fill(x + 4, y - 6, x + 5, y - 5, 0xFF101018);
    }

    @Override
    protected void draw(G g, int mx, int my, float pt) {
        drawBackground(g, mx, my, pt);
        DuckRaceBE d = be();
        var p = Minecraft.getInstance().player;
        ArcadeHud.panel(g, left, top, left + W, top + H, ArcadeHud.CYAN);
        g.fillGradient(left + 2, top + 1, left + W - 2, top + 24, 0xC0145090, 0x40145090);
        Component title = Component.translatable("casino.ducks.title").withStyle(ChatFormatting.BOLD);
        ArcadeHud.text(g, font, title, left + W / 2F, top + 6, 1.3F, 0xFFFFE070, 0.5F);
        int[] cb = closeBox();
        boolean hc = in(cb, mx, my);
        g.fill(cb[0], cb[1], cb[2], cb[3], hc ? 0xFFE02838 : 0x60FFFFFF);
        g.drawString(font, "x", cb[0] + 4, cb[1] + 3, ArcadeHud.WHITE, false);
        if (d == null || p == null) {
            return;
        }
        long gt = d.getLevel().getGameTime();
        DuckRace r = d.race();
        Component state = switch (d.phase()) {
            case DuckRaceBE.BET -> Component.translatable("casino.ducks.time_left", (d.betLeft() + 19) / 20);
            case DuckRaceBE.RACE -> Component.translatable("casino.ducks.racing");
            default -> Component.translatable("casino.ducks.winner_is", Component.translatable("casino.ducks.name." + r.name[r.winner()]));
        };
        boolean hurry = d.phase() == DuckRaceBE.BET && d.betLeft() < 100;
        g.drawString(font, state, left + (W - font.width(state)) / 2, top + 28, hurry && (gt / 4) % 2 == 0 ? ArcadeHud.RED : 0xFFB8F0FF, false);
        if (d.phase() == DuckRaceBE.BET) {
            ArcadeHud.bar(g, left + 12, top + 38, left + W - 12, top + 40, d.betLeft() / (float) DuckRace.BET_TICKS, hurry ? ArcadeHud.RED : ArcadeHud.CYAN);
        }
        for (int i = 0; i < DuckRace.N; i++) {
            int y = rowY(i);
            boolean sel = i == duck;
            boolean hover = mx >= left + 10 && mx < left + W - 10 && my >= y - 2 && my < y + 18;
            int col = COLORS[r.color[i] % COLORS.length];
            g.fill(left + 10, y - 2, left + W - 10, y + 18, sel ? 0xE02E5FA0 : hover ? 0xC01C3A68 : 0xA0122848);
            if (sel) {
                g.fill(left + 10, y - 2, left + 12, y + 18, 0xFF000000 | col);
                g.fill(left + W - 12, y - 2, left + W - 10, y + 18, 0xFF000000 | col);
            }
            duckIcon(g, left + 22, y + 8, col);
            g.drawString(font, String.valueOf(i + 1), left + 38, y + 5, 0xFF8AA8D0, false);
            g.drawString(font, Component.translatable("casino.ducks.name." + r.name[i]), left + 48, y + 5, 0xFFFFFFFF, false);
            // el pago como etiqueta
            String m = "x" + r.mult[i];
            int mw = font.width(m) + 8, mxr = left + W - 68;
            g.fill(mxr - mw, y + 1, mxr, y + 15, r.mult[i] >= 8 ? 0xFF8A3AB8 : 0xFF2A4A78);
            g.drawString(font, m, mxr - mw + 4, y + 4, 0xFFFFE070, true);
            int mine = d.coinsOn(p.getUUID(), i);
            if (mine > 0) {
                Component mc = Component.translatable("casino.ducks.mine", mine);
                g.drawString(font, mc, left + W - 14 - font.width(mc), y + 5, 0xFF8CF08C, false);
            }
        }
        // las fichas de cantidad (abajo a la izquierda)
        for (int i = 0; i < AMOUNTS.length; i++) {
            int x = chipX(i), y = chipY();
            boolean sel = AMOUNTS[i] == amount;
            boolean hov = Math.hypot(mx - x, my - y) <= 13;
            int[] cc = {0xFFE8E0D0, 0xFFE03040, 0xFF3070E0, 0xFF20A050};
            if (sel) {
                ArcadeHud.ring(g, x, y, 13, 15, 1, ArcadeHud.YELLOW);
            }
            ArcadeHud.disc(g, x, y + 1.5F, 12, 0x80000000);
            ArcadeHud.disc(g, x, y, 12, open ? cc[i] : 0xFF505060);
            ArcadeHud.ring(g, x, y, 9, 10.5F, 1, open ? (hov ? ArcadeHud.WHITE : 0xC0FFFFFF) : 0xFF707080);
            String a = String.valueOf(AMOUNTS[i]);
            g.drawString(font, a, x - font.width(a) / 2 + 1, y - 3, i == 0 ? 0xFF303030 : ArcadeHud.WHITE, i != 0);
        }
        Component coinsWord = Component.translatable("casino.ducks.coins_word");
        g.drawString(font, coinsWord, chipX(0) - 12, chipY() + 16, 0xFFB8B0D0, false);
        // apostar (abajo a la derecha)
        int[] bb = betBox();
        boolean hb = canBet && in(bb, mx, my);
        int bc = canBet ? (hb ? 0xFF5BFF7A : 0xFF2FC45A) : 0xFF3A4458;
        g.fill(bb[0], bb[1] + 2, bb[2], bb[3] + 2, 0x80000000);
        g.fill(bb[0], bb[1], bb[2], bb[3], bc);
        g.fill(bb[0], bb[1], bb[2], bb[1] + 2, ArcadeHud.mix(bc, ArcadeHud.WHITE, 0.4F));
        Component bet = Component.translatable("casino.ducks.bet").withStyle(ChatFormatting.BOLD);
        ArcadeHud.text(g, font, bet, (bb[0] + bb[2]) / 2F, bb[1] + 5, 1.4F, canBet ? ArcadeHud.WHITE : 0xFF9098B0, 0.5F);
        Component total = Component.translatable("casino.ducks.total", d.coinsOf(p.getUUID()), DuckRace.MAX_COINS);
        g.drawString(font, total, left + 12, top + H - 14, 0xFFD0D0E8, false);
        Component pay = duck >= 0 ? Component.translatable("casino.ducks.would_pay", amount * DuckRace.TICKETS_PER_COIN * r.mult[duck])
                : Component.translatable("casino.ducks.pick");
        g.drawString(font, pay, left + W - 12 - font.width(pay), top + H - 26, 0xFFFFE070, false);
    }
}
