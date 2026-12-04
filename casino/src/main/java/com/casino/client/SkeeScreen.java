package com.casino.client;

import com.casino.arcade.ArcadePacket;
import com.casino.arcade.SkeeBE;
import com.casino.game.SkeePhysics;
import com.casino.net.CasinoNet;
import com.casino.plat.client.CasinoScreen;
import com.casino.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * Pantalla de Skee-Ball (transparente: ves la pista en primera persona con la bola en tu mano, {@link ClawView}). Como resortera: aprieta
 * el clic, jala el ratón hacia abajo (tu brazo va hacia atrás; entre más jalas, más fuerte) y suéltalo para rodar la bola. El ratón a
 * los lados apunta. Con el teclado: A/D apuntan y ESPACIO (mantener) carga una barra que sube y baja.
 */
public final class SkeeScreen extends CasinoScreen {
    private final BlockPos pos;
    private int age;
    private boolean wasOwner;
    private int doneFor;
    private float mouseAim, keyAim;
    private boolean useKeys, left, right;
    private int lastMouseX = Integer.MIN_VALUE;
    /** Jalando con el ratón: desde qué altura; o cargando con ESPACIO: desde cuándo. */
    private double grabY = Double.NaN;
    private int curY;
    private long spaceFrom = -1;
    private int sent = Integer.MIN_VALUE, resend;
    private static float testAim = Float.NaN;

    private static float testPull = Float.NaN;

    static void test(float aim) {
        testAim = aim;
    }

    static void testPull(float pull) {
        testPull = pull;
    }

    public SkeeScreen(BlockPos pos) {
        super(Component.translatable("block.casino.skee_ball"));
        this.pos = pos;
    }

    private SkeeBE be() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof SkeeBE s ? s : null;
    }

    private boolean mine(SkeeBE s) {
        var p = Minecraft.getInstance().player;
        return s != null && p != null && s.isOwner(p.getUUID()) && s.phase() == SkeeBE.PLAY;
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

    private float aim() {
        if (!Float.isNaN(testAim)) {
            return testAim;
        }
        return useKeys ? keyAim : mouseAim;
    }

    /** Cuánto jala (0 a 1): con el ratón, la distancia hacia abajo; con ESPACIO, la barra que sube y baja. */
    private float pull() {
        if (!Float.isNaN(testPull)) {
            return testPull;
        }
        if (!Double.isNaN(grabY)) {
            return (float) Math.max(0, Math.min(1, (curY - grabY) / (height * 0.30)));
        }
        if (spaceFrom >= 0) {
            double t = (System.nanoTime() - spaceFrom) / 1e9 / 1.4;
            double f = t - Math.floor(t);
            return (float) (f < 0.5 ? f * 2 : 2 - f * 2);
        }
        return 0;
    }

    private static int encode(float aim, float power) {
        return Math.max(0, Math.min(2000, Math.round((aim + 1) * 1000))) * 1001 + Math.max(0, Math.min(1000, Math.round(power * 1000)));
    }

    @Override
    public void tick() {
        age++;
        var p = Minecraft.getInstance().player;
        SkeeBE s = be();
        if (s == null || p == null || p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5) > 8 * 8) {
            onClose();
            return;
        }
        boolean mine = mine(s);
        wasOwner |= mine;
        if (!mine && !wasOwner && age > 30) {
            onClose();
            return;
        }
        if (mine) {
            ClawView.tick(s);
            if (left != right) {
                useKeys = true;
                keyAim = Math.max(-1, Math.min(1, keyAim + (right ? 0.06F : -0.06F)));
            }
            float a = aim(), c = pull();
            s.localAim = a;
            s.localPull = c;
            s.localAt = s.getLevel().getGameTime();
            int v = encode(a, c);
            if (Math.abs(v / 1001 - sent / 1001) > 15 || Math.abs(v % 1001 - sent % 1001) > 30 || --resend <= 0) {
                sent = v;
                resend = 4;
                CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.SKEE_AIM, pos, v));
            }
        }
        if (wasOwner && !mine) {
            grabY = Double.NaN;
            spaceFrom = -1;
            if (++doneFor > 70) {
                onClose();
            }
        }
    }

    private boolean canRoll(SkeeBE s) {
        return mine(s) && s.ballsLeft() > 0 && s.gameTick() - s.lastRoll >= SkeePhysics.RELOAD_TICKS;
    }

    private void release() {
        SkeeBE s = be();
        float pw = pull();
        if (s != null && canRoll(s) && pw > 0.04F) {
            CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.SKEE_ROLL, pos, encode(aim(), pw)));
        }
        grabY = Double.NaN;
        spaceFrom = -1;
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        if (b == 0) {
            grabY = y;
            curY = (int) y;
            return true;
        }
        return false;
    }

    @Override
    protected boolean onRelease(double x, double y, int b) {
        if (b == 0) {
            curY = (int) y;
            release();
            return true;
        }
        return false;
    }

    private boolean setKey(int key, int scan, boolean v) {
        if (key == 263 || KeyChars.is(key, scan, 'A')) {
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
        if (key == 32) {
            if (spaceFrom < 0) {
                spaceFrom = System.nanoTime();
            }
            return true;
        }
        if (setKey(key, scan, true)) {
            return true;
        }
        return super.onKey(key, scan, mods);
    }

    @Override
    protected boolean onKeyRelease(int key, int scan, int mods) {
        if (key == 32) {
            release();
            return true;
        }
        return setKey(key, scan, false);
    }

    private long seenPts = -99, bannerAt = -999;
    private Component banner;
    private int bannerColor;

    @Override
    protected void draw(G g, int mouseX, int mouseY, float pt) {
        SkeeBE s = be();
        if (s == null) {
            return;
        }
        long now = s.getLevel().getGameTime();
        curY = mouseY;
        if (mouseX != lastMouseX) {
            if (lastMouseX != Integer.MIN_VALUE) {
                useKeys = false;
            }
            lastMouseX = mouseX;
        }
        float span = Math.max(60, width * 0.25F);
        if (Double.isNaN(grabY)) {
            mouseAim = Math.max(-1, Math.min(1, (mouseX - width / 2F) / span));
        }
        boolean mine = mine(s);
        boolean play = s.phase() == SkeeBE.PLAY;
        if (s.lastPtsAt != seenPts) {
            if (seenPts > 0 && now - s.lastPtsAt < 10) {
                banner = Component.literal("+" + s.lastPts);
                bannerColor = s.lastPts >= 100 ? ArcadeHud.PINK : s.lastPts >= 50 ? ArcadeHud.YELLOW : s.lastPts >= 30 ? ArcadeHud.GREEN : ArcadeHud.CYAN;
                bannerAt = now;
            }
            seenPts = s.lastPtsAt;
        }
        // arriba a la izquierda: puntos y bolas que quedan (bolitas)
        Component title = Component.translatable("casino.skee.title").withStyle(ChatFormatting.BOLD);
        ArcadeHud.panel(g, 8, 8, 142, 56, ArcadeHud.CYAN);
        g.drawString(font, title, 16, 13, 0xFF7CE8FF, true);
        if (play) {
            ArcadeHud.text(g, font, Component.literal(String.valueOf(s.score)), 16, 24, 2F, ArcadeHud.WHITE, 0F);
            g.drawString(font, Component.translatable("casino.hoop.points_word"), 16 + font.width(String.valueOf(s.score)) * 2 + 4, 31, 0xFFB8B0D0, false);
            for (int i = 0; i < SkeePhysics.BALLS; i++) {
                boolean has = i < s.ballsLeft();
                ArcadeHud.disc(g, 19 + i * 13, 47, 4.5F, has ? 0xFFB07840 : 0x40FFFFFF);
                if (has) {
                    ArcadeHud.disc(g, 18 + i * 13, 45.5F, 1.5F, 0xFFE0B080);
                }
            }
        } else if (s.lastScore >= 0 && wasOwner) {
            g.drawString(font, Component.translatable("casino.skee.final", s.lastScore, SkeePhysics.tickets(s.lastScore)), 16, 28, ArcadeHud.WHITE, true);
        } else {
            g.drawString(font, Component.translatable("casino.skee.wait"), 16, 28, ArcadeHud.WHITE, true);
        }
        float since = now + pt - bannerAt;
        if (banner != null && since < 26) {
            ArcadeHud.banner(g, font, banner.copy().withStyle(ChatFormatting.BOLD), width / 2F, height * 0.22F, 2.6F,
                    ArcadeHud.alpha(bannerColor, since > 18 ? 1 - (since - 18) / 8F : 1), since);
        }
        if (!play || !mine) {
            return;
        }
        // fuerza: barra a la derecha que se llena al jalar
        float pw = pull();
        boolean pulling = !Double.isNaN(grabY) || spaceFrom >= 0;
        int bx = width - 40, by0 = height / 2 - 56, by1 = height / 2 + 44;
        ArcadeHud.panel(g, bx - 8, by0 - 8, bx + 22, by1 + 20, ArcadeHud.CYAN);
        int seg = 20;
        int top = by1 - Math.round((by1 - by0) * pw);
        for (int i = 0; i < seg; i++) {
            float k = (i + 0.5F) / seg;
            int col = ArcadeHud.mix(0xFF3FA0FF, 0xFFFF4FD8, k);
            int y1 = by1 - Math.round((by1 - by0) * i / (float) seg), y0 = by1 - Math.round((by1 - by0) * (i + 1) / (float) seg) + 1;
            g.fill(bx, y0, bx + 14, y1, pulling && y0 >= top ? col : ArcadeHud.mix(col, 0xFF0E0A1C, 0.72F));
        }
        if (pulling) {
            g.fill(bx - 5, top - 1, bx + 19, top + 1, ArcadeHud.WHITE);
            ArcadeHud.text(g, font, Component.literal(Math.round(pw * 100) + "%"), bx + 7, by0 - 20, 1F, ArcadeHud.WHITE, 0.5F);
        }
        ArcadeHud.text(g, font, Component.translatable("casino.hoop.power"), bx + 7, by1 + 6, 1F, 0xFF9CE8FF, 0.5F);
        // la resortera: una línea del punto donde apretaste a donde está el ratón
        if (!Double.isNaN(grabY)) {
            int gy = (int) grabY;
            for (int i = 0; i <= 8; i++) {
                float t = i / 8F;
                ArcadeHud.disc(g, mouseX, gy + (mouseY - gy) * t, 1.3F, ArcadeHud.alpha(ArcadeHud.CYAN, 0.8F));
            }
            ArcadeHud.disc(g, mouseX, gy, 3, ArcadeHud.WHITE);
        }
        // puntería: mira abajo
        int ax = width / 2 + Math.round(aim() * span), ay = height - 48;
        g.fill(width / 2 - (int) span, ay, width / 2 + (int) span, ay + 1, 0x60FFFFFF);
        g.fill(width / 2, ay - 3, width / 2 + 1, ay + 4, 0x90FFFFFF);
        ArcadeHud.disc(g, ax + 0.5F, ay + 0.5F, 5, ArcadeHud.alpha(ArcadeHud.CYAN, 0.9F));
        ArcadeHud.disc(g, ax + 0.5F, ay + 0.5F, 2, ArcadeHud.WHITE);
        if (canRoll(s)) {
            ArcadeHud.hint(g, font, width, height - 22, age, Component.translatable("casino.hud.mouse").getString(),
                    Component.translatable("casino.hoop.hint_aim").getString(), Component.translatable("casino.skee.key_pull").getString(),
                    Component.translatable("casino.skee.hint_pull").getString());
        } else if (s.ballsLeft() > 0) {
            ArcadeHud.text(g, font, Component.translatable("casino.skee.next"), width / 2F, height - 20, 1F, 0xFFB8B0D0, 0.5F);
        }
    }
}
