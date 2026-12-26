package com.endupdate.client;

import com.axeliscore.fx.client.Hud;
import com.axeliscore.plat.client.G;
import com.axeliscore.ui.Axelis;
import com.axeliscore.ui.Ui;
import com.endupdate.dragon.Cadena;
import com.endupdate.dragon.Efecto;
import com.endupdate.dragon.Guardian;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Lo que la pelea le dice al jugador en la pantalla: arriba a la derecha, la cuenta de la Supernova y si ya está a cubierto; y junto a la
 * mira, cuánto lleva enredada la cadena y cuándo hay que agacharse.
 */
public final class AvisosPelea {
    private static final int VERDE = 0xFF7CF0A8, ROJO = 0xFFFF5A6E;
    private static boolean cubierto;
    private static float avance, sale, jala;
    /** Desde cuándo llevo la cadena (en ticks del jugador); -1 si no la llevo. */
    private static int desde = -1;

    private AvisosPelea() {
    }

    static void init() {
        Hud.add(AvisosPelea::render);
        VerCliente.cadaTick(AvisosPelea::tick);
    }

    /** Lo mismo que mira el servidor al estallar: ¿desde la estrella se le ve? */
    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Guardian g = BarraDragon.actual(mc);
        if (g != null && mc.player != null) {
            camino(mc, g);
        }
        if (g != null && g.cuenta() > 0 && mc.player != null) {
            refugios(mc, g);
        }
        if (g == null || g.cuenta() <= 0 || mc.player.tickCount % 3 != 0) {
            return;
        }
        Vec3 e = null;
        for (Efecto f : mc.level.getEntitiesOfClass(Efecto.class, g.getBoundingBox().inflate(30))) {
            if (f.tipo() == Efecto.NOVA) {
                e = f.position();
            }
        }
        if (e == null) {
            // todavía va volando hacia el centro: se mira desde donde va a quedar la estrella
            e = new Vec3(0.5, mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 12, 0) + 6.5, 0.5);
        }
        boolean seVe = false;
        for (double h : new double[] {0.9, 1.45}) {
            Vec3 a = mc.player.position().add(0, h, 0);
            var c = mc.level.clip(new ClipContext(e, a, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
            seVe |= c.getType() == HitResult.Type.MISS || c.getLocation().distanceToSqr(a) < 0.04;
        }
        cubierto = !seVe;
    }

    /** Mientras carga la Supernova: luces que corren del centro a cada torre en pie, y detrás de ella un arco verde: ahí te salvas. */
    private static void refugios(Minecraft mc, Guardian d) {
        int t = mc.player.tickCount;
        for (double[] s : d.enPie()) {
            double r = Math.hypot(s[0], s[1]), ux = s[0] / r, uz = s[1] / r;
            // tres luces que van una tras otra por el camino, siempre a la misma distancia: se lee como una flecha
            for (int i = 0; i < 3; i++) {
                double largo = Math.max(4, r - s[2] - 11), k = 7 + (t * 0.55 + i * largo / 3) % largo;
                luz(mc, ux * k, uz * k, ux * 0.05, uz * 0.05, 0xFFC6EC, 0xFF3E9A, 0.85F, 9);
            }
            if (t % 2 == 0) {
                double g = Math.atan2(uz, ux) + (Math.random() - 0.5) * 1.5, R = s[2] + 4 + Math.random() * 1.8;
                luz(mc, s[0] + Math.cos(g) * R, s[1] + Math.sin(g) * R, 0, 0, 0xD6FFE4, 0x2EE08A, 0.70F, 26);
            }
        }
    }

    private static void luz(Minecraft mc, double x, double z, double vx, double vz, int c1, int c2, float tam, int vida) {
        int y = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        if (Math.abs(y - mc.player.getY()) < 24) {
            com.axeliscore.fx.client.Brillos.add(com.axeliscore.fx.client.Brillos.LUZ, x, y + 0.3, z, vx, 0.014, vz, c1, c2, tam, 0.05F, vida, 0F, 0.98F, 0.95F);
        }
    }

    private static void render(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        Guardian d = BarraDragon.actual(mc);
        float t = Ui.tiempo();
        colmillo(g, w, h, mc, t);
        if (d == null) {
            sale = 0;
            return;
        }
        nova(g, w, h, d, t);
        cadena(g, w, h, mc, d, t);
    }

    /** Mientras se carga el Colmillo: un arco de cuentas alrededor de la mira que se cierra, y destella cuando la estrella está lista. */
    private static void colmillo(G g, int w, int h, Minecraft mc, float t) {
        if (mc.player == null || !mc.player.isUsingItem() || !(mc.player.getUseItem().getItem() instanceof com.endupdate.objeto.ColmilloItem c)) {
            return;
        }
        int usa = mc.player.getTicksUsingItem(), n = 20, cx = w / 2, cy = h / 2;
        if (usa < 4) {
            return;
        }
        float k = Mth.clamp(usa / (float) com.endupdate.objeto.ColmilloItem.CARGA, 0, 1), late = 0.5F + 0.5F * Mth.sin(t * 18);
        int fuerte = 0xFF000000 | c.variante.fuerte, claro = 0xFF000000 | c.variante.claro;
        for (int i = 0; i < n; i++) {
            double a = -Math.PI / 2 + i * Math.PI * 2 / n + (k >= 1 ? t * 1.2 : 0);
            int x = cx + (int) Math.round(Math.cos(a) * 13), y = cy + (int) Math.round(Math.sin(a) * 13);
            boolean ya = i < k * n;
            g.fill(x - 1, y - 1, x + 1, y + 1, Ui.alpha(Axelis.NEGRO, 0.45F));
            g.fill(x - 1, y - 1, x + (ya ? 1 : 0), y + (ya ? 1 : 0), ya ? Ui.mix(fuerte, k >= 1 ? 0xFFFFFFFF : claro, k >= 1 ? late * 0.7F : i / (float) n) : Ui.alpha(0xFFFFFFFF, 0.22F));
        }
    }

    private static void nova(G g, int w, int h, Guardian d, float t) {
        int cuenta = d.cuenta();
        sale += ((cuenta > 0 ? 1 : 0) - sale) * 0.18F;
        if (sale < 0.02F) {
            return;
        }
        float k = Mth.clamp(cuenta / (float) Guardian.T_NOVA[Math.min(3, d.fase())], 0, 1), late = 0.5F + 0.5F * Mth.sin(t * (6 + 16 * (1 - k)));
        Component c = Axelis.negra(Component.translatable(cubierto ? "end_update.aviso.cubierto" : "end_update.aviso.cubrete").getString());
        String s = String.format(java.util.Locale.ROOT, "%.1f", cuenta / 20F), abajo = Component.translatable(cubierto ? "end_update.aviso.quieto" : "end_update.aviso.detras").getString();
        int color = cubierto ? VERDE : ROJO, ancho = Math.max(132, 20 + Math.max(Ui.font().width(abajo), Ui.font().width(c) + 14 + Ui.font().width(Axelis.negra(s)))), alto = 46,
                x = w - Math.round((ancho + 8) * Ui.ease(sale)),
                // en pantallas angostas baja, para no tapar la barra
                y = w / 2 + BarraDragon.mitad(w) > w - ancho - 12 ? 70 : 8;
        g.fill(x, y, x + ancho, y + alto, Ui.alpha(Axelis.TINTA, 0.82F));
        g.fill(x, y, x + 3, y + alto, Ui.alpha(color, 0.7F + 0.3F * late));
        Axelis.marco(g, x, y, ancho, alto, Ui.alpha(color, 0.35F + 0.4F * late));
        Axelis.contorno(g, c, x + 11, y + 8, Ui.mix(color, 0xFFFFFFFF, 0.25F + 0.4F * late), 1);
        Axelis.texto(g, abajo, x + 11, y + 21, Axelis.GRIS);
        // la cuenta: un carril que se acaba y los segundos
        Axelis.negraDer(g, s, x + ancho - 8, y + 8, Axelis.BLANCO);
        g.fill(x + 11, y + 35, x + ancho - 8, y + 38, Ui.alpha(0xFFFFFFFF, 0.14F));
        g.fill(x + 11, y + 35, x + 11 + Math.round((ancho - 19) * k), y + 38, color);
        Minecraft mc = Minecraft.getInstance();
        double[] torre = cubierto || cuenta <= 0 ? null : torreCerca(mc, d);
        if (torre != null) {
            // hacia la parte de atrás de la torre más cercana: ahí ya no te ve la estrella
            double r = Math.hypot(torre[0], torre[1]), f = (r + torre[2] + 3) / r;
            flecha(g, w / 2, h / 2, mc, torre[0] * f, torre[1] * f, VERDE, 17 + 2.5F * Mth.sin(t * 9));
        }
    }

    /** La torre en pie más cercana a quien juega ({x, z, radio}), o null. */
    private static double[] torreCerca(Minecraft mc, Guardian d) {
        double[] r = null;
        double m = 1e9;
        for (double[] s : d.enPie()) {
            double k = Math.hypot(s[0] - mc.player.getX(), s[1] - mc.player.getZ());
            if (k < m) {
                m = k;
                r = s;
            }
        }
        return r;
    }

    /** Llevo la cadena y todavía no la atoro: un círculo de luz alrededor de cada torre en pie; el de la más cercana corre por donde hay que correr. */
    private static void camino(Minecraft mc, Guardian d) {
        Cadena c = d.cadena();
        if (c == null || c.portador() != mc.player || c.torre() != null) {
            return;
        }
        int t = mc.player.tickCount;
        double[] cerca = torreCerca(mc, d);
        for (double[] s : d.enPie()) {
            double k = Math.hypot(s[0] - mc.player.getX(), s[1] - mc.player.getZ()), r = s[2] + 4.2;
            if (k > 75 || s != cerca && !java.util.Arrays.equals(s, cerca) && t % 4 != 0) {
                continue;
            }
            boolean esta = java.util.Arrays.equals(s, cerca);
            for (int i = 0; i < (esta ? 3 : 1); i++) {
                double a = esta ? t * 0.14 + i * Math.PI * 2 / 3 : Math.random() * Math.PI * 2, x = s[0] + Math.cos(a) * r, z = s[1] + Math.sin(a) * r;
                int y = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
                if (Math.abs(y - mc.player.getY()) < 24) {
                    com.axeliscore.fx.client.Brillos.add(com.axeliscore.fx.client.Brillos.LUZ, x, y + 0.35, z, 0, 0.012, 0, 0xFFE2A0, 0xFF9A30, esta ? 0.42F : 0.30F, 0.05F, esta ? 26 : 34, 0F, 1F, 0.9F);
                }
            }
        }
    }

    /** Una punta de flecha junto a la mira que señala un lugar del mundo. */
    private static void flecha(G g, int cx, int cy, Minecraft mc, double mx, double mz, int color, float va) {
        double a = Math.atan2(mz - mc.player.getZ(), mx - mc.player.getX()) - Math.toRadians(mc.player.getViewYRot(1F) + 90) - Math.PI / 2, ux = Math.cos(a), uy = Math.sin(a);
        for (int i = 0; i < 6; i++) {
            for (int j = -i; j <= i; j++) {
                int x = cx + (int) Math.round(ux * (va + 5 - i) - uy * j * 0.8), y = cy + (int) Math.round(uy * (va + 5 - i) + ux * j * 0.8);
                g.fill(x, y, x + 1, y + 1, Ui.mix(color, 0xFFFFFFFF, i < 2 ? 0.6F : 0.1F));
            }
        }
    }

    private static void cadena(G g, int w, int h, Minecraft mc, Guardian d, float t) {
        Cadena c = d.cadena();
        boolean mia = c != null && c.portador() == mc.player;
        avance += ((mia ? c.avance() : 0) - avance) * 0.2F;
        jala += ((mia && c.tensa() > 0 ? 1 : 0) - jala) * 0.35F;
        if (!mia) {
            desde = -1;
            return;
        }
        if (desde < 0 || desde > mc.player.tickCount) {
            desde = mc.player.tickCount;
        }
        // un anillo de cuentas alrededor de la mira: se llena con cada vuelta
        int cx = w / 2, cy = h / 2, n = 28;
        for (int i = 0; i < n; i++) {
            double a = -Math.PI / 2 + i * Math.PI * 2 / n;
            int x = cx + (int) Math.round(Math.cos(a) * 21), y = cy + (int) Math.round(Math.sin(a) * 21);
            boolean ya = i < avance * n - 0.01F;
            int col = ya ? Ui.mix(Axelis.ORO, 0xFFFFFFFF, i == (int) (avance * n - 0.01F) ? 0.6F : 0.1F) : Ui.alpha(0xFFFFFFFF, 0.25F);
            g.fill(x - 1, y - 1, x + 1, y + 1, Ui.alpha(Axelis.NEGRO, 0.5F));
            g.fill(x - 1, y - 1, x + (ya ? 1 : 0), y + (ya ? 1 : 0), col);
        }
        // cuánto le queda a la cadena antes de soltarse
        float queda = Mth.clamp(1 - (mc.player.tickCount - desde) / (float) d.aguanta(), 0, 1);
        // en el último aliento (ya casi estaba) la barra vuelve a llenarse, parpadeando
        int largo = Math.round(44 * (queda <= 0 ? 1 : queda)), tono = queda < 0.2F ? Ui.mix(ROJO, 0xFFFFFFFF, 0.5F + 0.5F * Mth.sin(t * 16)) : Ui.mix(ROJO, Axelis.ORO, Mth.clamp((queda - 0.2F) / 0.4F, 0, 1));
        g.fill(cx - 23, cy + 29, cx + 23, cy + 33, Ui.alpha(Axelis.NEGRO, 0.55F));
        g.fill(cx - largo / 2, cy + 30, cx + largo - largo / 2, cy + 32, tono);
        double[] torre = c.torre() == null ? torreCerca(mc, d) : null;
        if (torre != null) {
            // una punta de flecha por fuera del anillo: para allá está la torre más cercana
            flecha(g, cx, cy, mc, torre[0], torre[1], Axelis.ORO, 30 + 2.5F * Mth.sin(t * 7));
        }
        int tensa = c.tensa();
        if (tensa > 0) {
            float k = tensa / (float) Guardian.AVISO_TIRON, late = 0.5F + 0.5F * Mth.sin(t * 24);
            boolean bien = mc.player.isShiftKeyDown();
            int col = bien ? VERDE : Ui.mix(ROJO, 0xFFFFFFFF, late * 0.5F), r = Math.round(25 + 22 * k);
            for (int i = 0; i < 4; i++) {
                // cuatro esquinas que se cierran sobre la mira
                int sx = i % 2 == 0 ? -1 : 1, sy = i < 2 ? -1 : 1;
                g.fill(Math.min(cx + sx * r, cx + sx * (r - 9)), cy + sy * r - 1, Math.max(cx + sx * r, cx + sx * (r - 9)), cy + sy * r + 1, col);
                g.fill(cx + sx * r - 1, Math.min(cy + sy * r, cy + sy * (r - 9)), cx + sx * r + 1, Math.max(cy + sy * r, cy + sy * (r - 9)), col);
            }
            Component a = Axelis.negra(Component.translatable(bien ? "end_update.aviso.aguanta" : "end_update.aviso.agachate").getString());
            Axelis.contorno(g, a, cx - Ui.font().width(a) / 2, cy + 38, col, 1);
        } else {
            String s = Component.translatable(c.torre() == null ? "end_update.aviso.busca_torre" : "end_update.aviso.sigue").getString();
            Axelis.etiquetaContorno(g, s, cx - Axelis.anchoEtiqueta(s, 1) / 2, cy + 39, Axelis.ORO_CLARO, 1, 0.9F);
        }
    }
}
