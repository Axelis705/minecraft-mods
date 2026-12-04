package com.casino.client;

import com.casino.arcade.ArcadePacket;
import com.casino.arcade.HoopBE;
import com.casino.game.HoopPhysics;
import com.casino.net.CasinoNet;
import com.casino.plat.client.CasinoScreen;
import com.casino.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * Pantalla de la máquina de canasta (transparente: ves la máquina en primera persona, con tus manos y el balón, {@link ClawView}).
 * Mueves el ratón a los lados para apuntar (o A/D, flechas). Mantén el clic (o ESPACIO) y la barra de fuerza sube y baja: suelta en el
 * momento justo y tu personaje lanza.
 */
public final class HoopScreen extends CasinoScreen {
    /** Lo que tarda la barra de fuerza en subir y bajar (segundos). */
    public static final double CYCLE = 1.3;
    private final BlockPos pos;
    private int age;
    private boolean wasOwner;
    private int doneFor;
    /** Puntería del ratón y de las teclas (-1 a 1). */
    private float mouseAim, keyAim;
    private boolean useKeys, left, right;
    private int lastMouseX = Integer.MIN_VALUE;
    /** Cargando: desde cuándo (nanosegundos) o -1. */
    private long chargeFrom = -1;
    private int sentAim = Integer.MIN_VALUE, resend;
    /** Para la prueba automática: puntería y fuerza fijas (NaN = usar el ratón). */
    private static float testAim = Float.NaN;

    static void test(float aim) {
        testAim = aim;
    }

    public HoopScreen(BlockPos pos) {
        super(Component.translatable("block.casino.hoop_machine"));
        this.pos = pos;
    }

    private HoopBE be() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(pos) instanceof HoopBE h ? h : null;
    }

    private boolean mine(HoopBE h) {
        var p = Minecraft.getInstance().player;
        return h != null && p != null && h.isOwner(p.getUUID()) && h.phase() == HoopBE.PLAY;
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

    /** La fuerza que marca la barra ahora (0 a 1) o 0 si no está cargando. */
    private float power() {
        if (chargeFrom < 0) {
            return 0;
        }
        double t = (System.nanoTime() - chargeFrom) / 1e9 / CYCLE;
        double f = t - Math.floor(t);
        return (float) (f < 0.5 ? f * 2 : 2 - f * 2);
    }

    private static int encode(float aim, float power) {
        int a = Math.max(0, Math.min(2000, Math.round((aim + 1) * 1000)));
        int p = Math.max(0, Math.min(1000, Math.round(power * 1000)));
        return a * 1001 + p;
    }

    @Override
    public void tick() {
        age++;
        var p = Minecraft.getInstance().player;
        HoopBE h = be();
        if (h == null || p == null || p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5) > 8 * 8) {
            onClose();
            return;
        }
        boolean mine = mine(h);
        wasOwner |= mine;
        if (!mine && !wasOwner && age > 30) {
            onClose();   // el servidor no dejó jugar (sin monedas u ocupada)
            return;
        }
        if (mine) {
            ClawView.tick(h);
            if (left != right) {
                useKeys = true;
                keyAim = Math.max(-1, Math.min(1, keyAim + (right ? 0.06F : -0.06F)));
            }
            float a = aim(), c = power();
            h.localAim = a;
            h.localCharge = c;
            h.localAt = h.getLevel().getGameTime();
            int v = encode(a, c);
            if (Math.abs(v / 1001 - sentAim / 1001) > 15 || (v % 1001 > 0) != (sentAim % 1001 > 0) || --resend <= 0) {
                sentAim = v;
                resend = 4;
                CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.HOOP_AIM, pos, v));
            }
        }
        if (wasOwner && !mine) {
            chargeFrom = -1;
            if (++doneFor > 70) {
                onClose();
            }
        }
    }

    private boolean canShoot(HoopBE h) {
        int g = h.gameTick();
        return mine(h) && g >= 0 && g < HoopPhysics.GAME_TICKS && g - h.lastThrow >= HoopPhysics.RELOAD_TICKS;
    }

    private void charge() {
        if (chargeFrom < 0) {
            chargeFrom = System.nanoTime();
        }
    }

    private void release() {
        HoopBE h = be();
        if (chargeFrom >= 0 && h != null && canShoot(h)) {
            CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.HOOP_SHOOT, pos, encode(aim(), power())));
        }
        chargeFrom = -1;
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
        if (key == 32 || key == 257 || key == 335) {
            charge();
            return true;
        }
        if (setKey(key, scan, true)) {
            return true;
        }
        return super.onKey(key, scan, mods);
    }

    @Override
    protected boolean onKeyRelease(int key, int scan, int mods) {
        if (key == 32 || key == 257 || key == 335) {
            release();
            return true;
        }
        return setKey(key, scan, false);
    }

    @Override
    protected boolean onClick(double x, double y, int b) {
        if (b == 0) {
            charge();
            return true;
        }
        return false;
    }

    @Override
    protected boolean onRelease(double x, double y, int b) {
        if (b == 0) {
            release();
            return true;
        }
        return false;
    }

    /** Para los letreros: cuándo se vio por última vez cada cosa. */
    private long seenSwish = -99;
    private int seenStreak;
    private Component banner;
    private int bannerColor;
    private long bannerAt = -999;

    private void show(Component c, int color, long now) {
        banner = c;
        bannerColor = color;
        bannerAt = now;
    }

    @Override
    protected void draw(G g, int mouseX, int mouseY, float pt) {
        HoopBE h = be();
        if (h == null) {
            return;
        }
        long now = h.getLevel().getGameTime();
        // puntería con el ratón (si se movió, deja de usar las teclas)
        if (mouseX != lastMouseX) {
            if (lastMouseX != Integer.MIN_VALUE) {
                useKeys = false;
            }
            lastMouseX = mouseX;
        }
        float span = Math.max(60, width * 0.28F);
        mouseAim = Math.max(-1, Math.min(1, (mouseX - width / 2F) / span));
        boolean mine = mine(h);
        int gtk = h.gameTick();
        boolean play = h.phase() == HoopBE.PLAY;
        // letreros: canasta, racha
        if (h.swishAt != seenSwish) {
            if (seenSwish > 0 && now - h.swishAt < 10) {
                int pts = HoopPhysics.points(Math.max(0, gtk - (now - h.swishAt)));
                show(Component.translatable("casino.hoop.banner_swish", pts), ArcadeHud.GREEN, now);
            }
            seenSwish = h.swishAt;
        }
        if (play && h.streak >= 3 && h.streak != seenStreak) {
            show(Component.translatable("casino.hoop.on_fire", h.streak), ArcadeHud.ORANGE, now);
        }
        seenStreak = h.streak;
        // arriba a la izquierda: puntos y canastas
        Component title = Component.translatable("casino.hoop.title").withStyle(ChatFormatting.BOLD);
        ArcadeHud.panel(g, 8, 8, 132, 52, ArcadeHud.ORANGE);
        g.drawString(font, title, 16, 13, 0xFFFFA040, true);
        if (play) {
            ArcadeHud.text(g, font, Component.literal(String.valueOf(h.score)), 16, 24, 2F, ArcadeHud.WHITE, 0F);
            g.drawString(font, Component.translatable("casino.hoop.points_word"), 16 + font.width(String.valueOf(h.score)) * 2 + 4, 31, 0xFFB8B0D0, false);
            g.drawString(font, Component.translatable("casino.hoop.made", h.made, h.shots), 16, 42, 0xFFB8F0FF, false);
        } else if (h.lastScore >= 0 && wasOwner) {
            g.drawString(font, Component.translatable("casino.hoop.final", h.lastScore, HoopPhysics.tickets(h.lastScore)), 16, 28, ArcadeHud.WHITE, true);
        } else {
            g.drawString(font, Component.translatable("casino.hoop.wait"), 16, 28, ArcadeHud.WHITE, true);
        }
        if (!play) {
            return;
        }
        // arriba a la derecha: el reloj
        boolean fin = h.finalStretch();
        float frac = Math.max(0, Math.min(1, 1 - Math.max(0, gtk) / (float) HoopPhysics.GAME_TICKS));
        ArcadeHud.timer(g, font, width - 30, 30, 18, frac, h.secondsLeft(), fin ? ArcadeHud.RED : ArcadeHud.CYAN, now);
        // cuenta regresiva y avisos grandes
        float cy = height * 0.30F;
        if (gtk < 0) {
            int n = Math.min(3, (-gtk + 12) / 13);
            if (n > 0) {
                ArcadeHud.banner(g, font, Component.literal(String.valueOf(n)).withStyle(ChatFormatting.BOLD), width / 2F, cy, 4F, ArcadeHud.YELLOW,
                        (-gtk) % 13 == 0 ? 0 : 13 - (-gtk) % 13 + pt);
            }
        } else if (gtk < 18) {
            ArcadeHud.banner(g, font, Component.translatable("casino.hoop.go").withStyle(ChatFormatting.BOLD), width / 2F, cy, 3.5F, ArcadeHud.GREEN, gtk + pt);
        } else if (gtk >= HoopPhysics.GAME_TICKS - HoopPhysics.FINAL_TICKS && gtk < HoopPhysics.GAME_TICKS - HoopPhysics.FINAL_TICKS + 40) {
            float a = gtk - (HoopPhysics.GAME_TICKS - HoopPhysics.FINAL_TICKS) + pt;
            ArcadeHud.banner(g, font, Component.translatable("casino.hoop.final_stretch").withStyle(ChatFormatting.BOLD), width / 2F, cy, 2F, ArcadeHud.ORANGE, a);
            ArcadeHud.text(g, font, Component.translatable("casino.hoop.final_stretch2"), width / 2F, cy + 16, 1F, ArcadeHud.YELLOW, 0.5F);
        } else if (gtk >= HoopPhysics.GAME_TICKS) {
            ArcadeHud.banner(g, font, Component.translatable("casino.hoop.time_up").withStyle(ChatFormatting.BOLD), width / 2F, cy, 3F, ArcadeHud.RED,
                    gtk - HoopPhysics.GAME_TICKS + pt);
        } else {
            float since = now + pt - bannerAt;
            if (banner != null && since < 26) {
                ArcadeHud.banner(g, font, banner.copy().withStyle(ChatFormatting.BOLD), width / 2F, cy, 2.2F,
                        ArcadeHud.alpha(bannerColor, since > 18 ? 1 - (since - 18) / 8F : 1), since);
            }
        }
        if (h.streak >= 3 && gtk >= 0 && gtk < HoopPhysics.GAME_TICKS) {
            ArcadeHud.text(g, font, Component.translatable("casino.hoop.on_fire", h.streak).withStyle(ChatFormatting.BOLD), 70, 58, 1F,
                    (gtk / 3) % 2 == 0 ? 0xFFFF6A1E : 0xFFFFD040, 0.5F);
        }
        if (!mine) {
            return;
        }
        // la barra de fuerza (a la derecha): sube y baja mientras mantienes el clic; la zona buena brilla
        int bx = width - 40, by0 = height / 2 - 56, by1 = height / 2 + 44;
        ArcadeHud.panel(g, bx - 8, by0 - 8, bx + 22, by1 + 20, ArcadeHud.ORANGE);
        int seg = 20;
        float pw = power();
        boolean charging = chargeFrom >= 0;
        int top = by1 - Math.round((by1 - by0) * pw);
        for (int i = 0; i < seg; i++) {
            float k = (i + 0.5F) / seg;
            int col = k < 0.30F ? 0xFF3FA0FF : k < 0.40F ? 0xFF7CE0FF : k < 0.60F ? 0xFF3FFF7A : k < 0.70F ? 0xFFFFD040 : 0xFFFF5A3A;
            int y1 = by1 - Math.round((by1 - by0) * i / (float) seg), y0 = by1 - Math.round((by1 - by0) * (i + 1) / (float) seg) + 1;
            boolean lit = charging && y0 >= top;
            g.fill(bx, y0, bx + 14, y1, lit ? col : ArcadeHud.mix(col, 0xFF0E0A1C, 0.72F));
        }
        // la zona buena: marquitas a los lados
        int z0 = by1 - Math.round((by1 - by0) * 0.60F), z1 = by1 - Math.round((by1 - by0) * 0.40F);
        g.fill(bx - 4, z0, bx - 2, z1, ArcadeHud.GREEN);
        g.fill(bx + 16, z0, bx + 18, z1, ArcadeHud.GREEN);
        if (charging) {
            g.fill(bx - 5, top - 1, bx + 19, top + 1, ArcadeHud.WHITE);
        }
        ArcadeHud.text(g, font, Component.translatable("casino.hoop.power"), bx + 7, by1 + 6, 1F, 0xFFFFC080, 0.5F);
        // puntería: una mira abajo, sobre una línea
        int ax = width / 2 + Math.round(aim() * span);
        int ay = height - 48;
        g.fill(width / 2 - (int) span, ay, width / 2 + (int) span, ay + 1, 0x60FFFFFF);
        g.fill(width / 2, ay - 3, width / 2 + 1, ay + 4, 0x90FFFFFF);
        ArcadeHud.disc(g, ax + 0.5F, ay + 0.5F, 5, ArcadeHud.alpha(ArcadeHud.ORANGE, 0.9F));
        ArcadeHud.disc(g, ax + 0.5F, ay + 0.5F, 2, ArcadeHud.WHITE);
        if (canShoot(h)) {
            ArcadeHud.hint(g, font, width, height - 22, age, Component.translatable("casino.hud.mouse").getString(),
                    Component.translatable("casino.hoop.hint_aim").getString(), Component.translatable("casino.hud.hold").getString(),
                    Component.translatable("casino.hoop.hint_power").getString());
        } else {
            ArcadeHud.text(g, font, Component.translatable("casino.hoop.reload"), width / 2F, height - 20, 1F, 0xFFB8B0D0, 0.5F);
        }
    }
}
