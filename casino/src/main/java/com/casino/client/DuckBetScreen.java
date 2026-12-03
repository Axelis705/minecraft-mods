package com.casino.client;

import com.casino.arcade.ArcadePacket;
import com.casino.arcade.DuckRaceBE;
import com.casino.game.DuckRace;
import com.casino.net.CasinoNet;
import com.casino.plat.client.CasinoScreen;
import com.casino.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Apuestas de la carrera de patos: eliges pato y cuántas monedas, y ves el multiplicador de cada uno y el tiempo que queda. */
public final class DuckBetScreen extends CasinoScreen {
    private static final int W = 260;
    private static final int H = 236;
    private static final int[] AMOUNTS = {1, 2, 5, 10};
    /** Color de cada pato (el mismo que en la pantalla de la máquina). */
    public static final int[] COLORS = {0xFFFFD83A, 0xFFFF5A5A, 0xFF4FC3FF, 0xFF5BE05B, 0xFFFF8BD8, 0xFFFF9A2E, 0xFFB07CFF, 0xFFF4F4F4};
    private static int amount = 1;
    private final BlockPos pos;
    private int duck = -1;
    private final Button[] amountButtons = new Button[AMOUNTS.length];
    private Button betButton;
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
        int bw = (W - 24 - 3 * 4) / 4;
        for (int i = 0; i < AMOUNTS.length; i++) {
            final int a = AMOUNTS[i];
            amountButtons[i] = addRenderableWidget(Button.builder(Component.translatable("casino.ducks.coins", a), b -> amount = a)
                    .bounds(left + 12 + i * (bw + 4), top + H - 54, bw, 18).build());
        }
        betButton = addRenderableWidget(Button.builder(Component.translatable("casino.ducks.bet"), b -> {
            if (duck >= 0) {
                CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.DUCK_BET, pos, duck * 1000 + amount));
            }
        }).bounds(left + 12, top + H - 30, W - 86, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("casino.cashier.close"), b -> onClose()).bounds(left + W - 66, top + H - 30, 54, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        var p = Minecraft.getInstance().player;
        DuckRaceBE d = be();
        if (d == null || p == null || p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5) > 8 * 8) {
            onClose();
            return;
        }
        boolean open = d.phase() == DuckRaceBE.BET && d.betLeft() >= 20;
        betButton.active = open && duck >= 0 && d.coinsOf(p.getUUID()) < DuckRace.MAX_COINS;
        for (Button b : amountButtons) {
            b.active = open;
        }
    }

    private int rowY(int i) {
        return top + 40 + i * 20;
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        for (int i = 0; i < DuckRace.N; i++) {
            if (x >= left + 10 && x < left + W - 10 && y >= rowY(i) - 2 && y < rowY(i) + 17) {
                duck = i;
                return true;
            }
        }
        return super.onClick(x, y, b);
    }

    @Override
    protected void draw(G g, int mx, int my, float pt) {
        drawBackground(g, mx, my, pt);
        DuckRaceBE d = be();
        var p = Minecraft.getInstance().player;
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, 0xFF4FC3FF);
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, 0xFF0A1A3A);
        g.fill(left, top, left + W, top + 20, 0xFF14508A);
        Component title = Component.translatable("casino.ducks.title").withStyle(ChatFormatting.BOLD);
        g.drawString(font, title, left + (W - font.width(title)) / 2, top + 6, 0xFFFFE070, true);
        if (d == null || p == null) {
            drawWidgets(g, mx, my, pt);
            return;
        }
        DuckRace r = d.race();
        Component state = switch (d.phase()) {
            case DuckRaceBE.BET -> Component.translatable("casino.ducks.time_left", (d.betLeft() + 19) / 20);
            case DuckRaceBE.RACE -> Component.translatable("casino.ducks.racing");
            default -> Component.translatable("casino.ducks.winner_is", Component.translatable("casino.ducks.name." + r.name[r.winner()]));
        };
        g.drawString(font, state, left + (W - font.width(state)) / 2, top + 26, 0xFFB8F0FF, false);
        for (int i = 0; i < DuckRace.N; i++) {
            int y = rowY(i);
            boolean sel = i == duck;
            boolean hover = mx >= left + 10 && mx < left + W - 10 && my >= y - 2 && my < y + 17;
            g.fill(left + 10, y - 2, left + W - 10, y + 17, sel ? 0xFF2E5FA0 : hover ? 0xFF1C3A68 : 0xFF122848);
            int col = COLORS[r.color[i] % COLORS.length];
            g.fill(left + 14, y + 2, left + 26, y + 13, 0xFF000000 | col);
            g.drawString(font, String.valueOf(i + 1), left + 18, y + 4, 0xFF202020, false);
            g.drawString(font, Component.translatable("casino.ducks.name." + r.name[i]), left + 32, y + 4, 0xFFFFFFFF, false);
            String m = "x" + r.mult[i];
            g.drawString(font, m, left + W - 70 - font.width(m), y + 4, 0xFFFFE070, true);
            int mine = d.coinsOn(p.getUUID(), i);
            if (mine > 0) {
                Component mc = Component.translatable("casino.ducks.mine", mine);
                g.drawString(font, mc, left + W - 14 - font.width(mc), y + 4, 0xFF8CF08C, false);
            }
        }
        Component total = Component.translatable("casino.ducks.total", d.coinsOf(p.getUUID()), DuckRace.MAX_COINS);
        g.drawString(font, total, left + 12, top + H - 66, 0xFFD0D0E8, false);
        Component pay = duck >= 0 ? Component.translatable("casino.ducks.would_pay", amount * DuckRace.TICKETS_PER_COIN * r.mult[duck]) : Component.translatable("casino.ducks.pick");
        g.drawString(font, pay, left + W - 12 - font.width(pay), top + H - 66, 0xFFFFE070, false);
        drawWidgets(g, mx, my, pt);
        for (int i = 0; i < AMOUNTS.length; i++) {
            if (AMOUNTS[i] == amount) {
                Button b = amountButtons[i];
                g.fill(b.getX() - 1, b.getY() + b.getHeight(), b.getX() + b.getWidth() + 1, b.getY() + b.getHeight() + 2, 0xFFFFD040);
            }
        }
    }
}
