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

    private void big(G g, Component c, int y, float scale, int color) {
        g.push();
        g.translate(width / 2.0, y, 0);
        g.scale(scale, scale, 1);
        g.drawString(font, c, -font.width(c) / 2, 0, color, true);
        g.pop();
    }

    @Override
    protected void draw(G g, int mouseX, int mouseY, float pt) {
        HoopBE h = be();
        if (h == null) {
            return;
        }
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
        // marcador chico arriba a la izquierda (el centro queda libre para ver el balón volar)
        int w = 170;
        int x0 = 8;
        int y0 = 8;
        // marcador de arriba: puntos, tiempo y canastas
        g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 + 48, 0xC0180A30);
        g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 - 1, 0xFFFF8A1E);
        g.fill(x0 - 2, y0 + 47, x0 + w + 2, y0 + 48, 0xFF3FE8FF);
        Component title = Component.translatable("casino.hoop.title").withStyle(ChatFormatting.BOLD);
        g.drawString(font, title, x0 + (w - font.width(title)) / 2, y0 + 2, 0xFFFFA040, true);
        if (h.phase() == HoopBE.PLAY) {
            Component sc = Component.translatable("casino.hoop.score", h.score);
            g.drawString(font, sc, x0 + 8, y0 + 15, 0xFFFFFFFF, true);
            int secs = h.secondsLeft();
            String t = secs + "s";
            boolean fin = h.finalStretch();
            g.drawString(font, t, x0 + w - 8 - font.width(t), y0 + 15, fin && (gtk / 5) % 2 == 0 ? 0xFFFF4040 : 0xFFFFE04A, true);
            Component made = Component.translatable("casino.hoop.made", h.made, h.shots);
            g.drawString(font, made, x0 + 8, y0 + 26, 0xFFB8F0FF, false);
            // barra del tiempo
            float f = Math.max(0, Math.min(1, 1 - Math.max(0, gtk) / (float) HoopPhysics.GAME_TICKS));
            g.fill(x0 + 8, y0 + 38, x0 + w - 8, y0 + 43, 0xFF2A1450);
            g.fill(x0 + 8, y0 + 38, x0 + 8 + Math.round((w - 16) * f), y0 + 43, fin ? 0xFFFF4040 : 0xFF3FE8FF);
        } else if (h.lastScore >= 0 && wasOwner) {
            Component s = Component.translatable("casino.hoop.final", h.lastScore, HoopPhysics.tickets(h.lastScore));
            g.drawString(font, s, x0 + (w - font.width(s)) / 2, y0 + 18, 0xFFFFFFFF, true);
        } else {
            Component s = Component.translatable("casino.hoop.wait");
            g.drawString(font, s, x0 + (w - font.width(s)) / 2, y0 + 18, 0xFFFFFFFF, true);
        }
        if (h.phase() != HoopBE.PLAY) {
            return;
        }
        // cuenta regresiva y avisos grandes
        if (gtk < 0) {
            int n = (-gtk + 12) / 13;
            big(g, Component.literal(n > 0 ? String.valueOf(Math.min(3, n)) : "").withStyle(ChatFormatting.BOLD), height / 2 - 40, 4F, 0xFFFFE04A);
        } else if (gtk < 18) {
            big(g, Component.translatable("casino.hoop.go").withStyle(ChatFormatting.BOLD), height / 2 - 40, 3.5F, 0xFF7CFF5A);
        } else if (gtk >= HoopPhysics.GAME_TICKS - HoopPhysics.FINAL_TICKS && gtk < HoopPhysics.GAME_TICKS - HoopPhysics.FINAL_TICKS + 40) {
            big(g, Component.translatable("casino.hoop.final_stretch").withStyle(ChatFormatting.BOLD), height / 2 - 60, 1.6F, 0xFFFF6A3A);
            big(g, Component.translatable("casino.hoop.final_stretch2").withStyle(ChatFormatting.BOLD), height / 2 - 42, 1.2F, 0xFFFFE070);
        } else if (gtk >= HoopPhysics.GAME_TICKS) {
            big(g, Component.translatable("casino.hoop.time_up").withStyle(ChatFormatting.BOLD), height / 2 - 40, 3F, 0xFFFF4040);
        }
        if (h.streak >= 3 && gtk >= 0 && gtk < HoopPhysics.GAME_TICKS) {
            big(g, Component.translatable("casino.hoop.on_fire", h.streak).withStyle(ChatFormatting.BOLD), 14, 1.5F,
                    (gtk / 3) % 2 == 0 ? 0xFFFF6A1E : 0xFFFFD040);
        }
        // la última canasta: "+2" / "+3" que sube
        long since = h.getLevel().getGameTime() - h.swishAt;
        if (since >= 0 && since < 20) {
            Component plus = Component.literal("+" + HoopPhysics.points(Math.max(0, gtk - since))).withStyle(ChatFormatting.BOLD);
            big(g, plus, height / 2 - 70 - (int) since * 2, 2.5F, 0xFF7CFF5A);
        }
        if (!mine) {
            return;
        }
        // barra de fuerza (a la derecha): sube y baja mientras mantienes el clic
        int bx = width / 2 + Math.max(70, width / 6), by0 = height / 2 - 50, by1 = height / 2 + 50;
        g.fill(bx - 1, by0 - 1, bx + 13, by1 + 1, 0xC0101020);
        int seg = 20;
        for (int i = 0; i < seg; i++) {
            float k = i / (float) (seg - 1);
            int col = k < 0.35F ? 0xFF3FA0FF : k < 0.43F ? 0xFF7CFF5A : k < 0.57F ? 0xFF3FFF7A : k < 0.65F ? 0xFF7CFF5A : 0xFFFF5A3A;
            int y = by1 - Math.round((by1 - by0) * (i + 1) / (float) seg);
            g.fill(bx + 1, y + 1, bx + 11, y + (by1 - by0) / seg, ArcadeGfxColors.dim(col, 0.35F));
        }
        float pw = power();
        if (chargeFrom >= 0) {
            int top = by1 - Math.round((by1 - by0) * pw);
            for (int i = 0; i < seg; i++) {
                float k = i / (float) (seg - 1);
                int y = by1 - Math.round((by1 - by0) * (i + 1) / (float) seg);
                if (y < top) {
                    break;
                }
                int col = k < 0.35F ? 0xFF3FA0FF : k < 0.43F ? 0xFF7CFF5A : k < 0.57F ? 0xFF3FFF7A : k < 0.65F ? 0xFF7CFF5A : 0xFFFF5A3A;
                g.fill(bx + 1, y + 1, bx + 11, y + (by1 - by0) / seg, col);
            }
            g.fill(bx - 4, top - 1, bx + 16, top + 1, 0xFFFFFFFF);
        }
        int mid = (by0 + by1) / 2;
        g.fill(bx - 6, mid, bx - 2, mid + 1, 0xFFFFFFFF);
        Component pl = Component.translatable("casino.hoop.power");
        g.drawString(font, pl, bx + 6 - font.width(pl) / 2, by1 + 4, 0xFFE0D8FF, true);
        // puntería: una flechita abajo
        int ax = width / 2 + Math.round(aim() * span);
        int ay = height - 46;
        g.fill(width / 2 - (int) span, ay, width / 2 + (int) span, ay + 1, 0x60FFFFFF);
        g.fill(width / 2, ay - 3, width / 2 + 1, ay + 4, 0x90FFFFFF);
        g.fill(ax - 3, ay - 4, ax + 4, ay + 5, 0xE0FF8A1E);
        Component keys = Component.translatable(canShoot(h) ? "casino.hoop.keys" : "casino.hoop.reload");
        g.drawString(font, keys, (width - font.width(keys)) / 2, ay + 10, 0xFFE0D8FF, true);
    }

    /** Colores para la barra. */
    private static final class ArcadeGfxColors {
        static int dim(int c, float k) {
            int r = Math.round(((c >> 16) & 255) * k), gg = Math.round(((c >> 8) & 255) * k), b = Math.round((c & 255) * k);
            return 0xFF000000 | r << 16 | gg << 8 | b;
        }
    }
}
