package com.celular.client;

import com.celular.plat.client.G;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/**
 * Clima: el tiempo de Minecraft donde estás (sol, luna, nubes, lluvia o tormenta), la hora del mundo con un reloj que gira como el
 * de Minecraft, el día, la fase de la luna, el bioma y su "temperatura", y cuánto falta para que anochezca (salen los monstruos) o
 * amanezca. En el Nether y el End lo dice.
 */
final class WeatherApp extends App {
    WeatherApp(PhoneScreen s) {
        super(s, D.APP_WEATHER, "weather");
    }

    /** Lo que se muestra del clima (también en el widget del inicio). */
    static final class Info {
        int icon;
        int iconColor;
        String time;
        Component line;
        Component state;
        int temp;
        long day;
        int moon;
        boolean night;
        boolean overworld;
        Component biome;
        int minutesToChange;
        int sky0;
        int sky1;
    }

    static Info info() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel lv = mc.level;
        if (lv == null || mc.player == null) {
            return null;
        }
        Info i = new Info();
        long dt = dayTime(lv);
        long t = Math.floorMod(dt, 24000L);
        i.day = dt / 24000L + 1;
        i.moon = (int) Math.floorMod(dt / 24000L, 8L);
        int h = (int) ((t / 1000 + 6) % 24), m = (int) (t % 1000 * 60 / 1000);
        i.time = String.format(java.util.Locale.ROOT, "%d:%02d", h, m);
        i.night = t >= 12542 && t < 23460;
        i.overworld = lv.dimension() == Level.OVERWORLD;
        BlockPos pos = mc.player.blockPosition();
        var holder = lv.getBiome(pos);
        float baseTemp = holder.value().getBaseTemperature();
        i.temp = Math.round(baseTemp * 25F);
        i.biome = biomeName(holder.unwrapKey().map(Object::toString).orElse(""));
        boolean cold = baseTemp < 0.15F;
        boolean dry = baseTemp > 1.5F;
        if (!i.overworld) {
            i.icon = lv.dimension() == Level.NETHER ? D.SUN : D.STAR;
            i.iconColor = lv.dimension() == Level.NETHER ? 0xFFFF6A3D : 0xFFE6D7FF;
            i.state = Component.translatable(lv.dimension() == Level.NETHER ? "celular.weather.nether" : "celular.weather.end");
            i.sky0 = lv.dimension() == Level.NETHER ? 0xFF5A1209 : 0xFF140B26;
            i.sky1 = lv.dimension() == Level.NETHER ? 0xFF1E0603 : 0xFF05030C;
        } else if (lv.isThundering() && !dry) {
            i.icon = D.STORM;
            i.iconColor = 0xFFFFE066;
            i.state = Component.translatable("celular.weather.storm");
            i.sky0 = 0xFF2B3240;
            i.sky1 = 0xFF0F1218;
        } else if (lv.isRaining() && !dry) {
            i.icon = cold ? D.CLOUD : D.RAIN;
            i.iconColor = 0xFFB9D7FF;
            i.state = Component.translatable(cold ? "celular.weather.snow" : "celular.weather.rain");
            i.sky0 = 0xFF4A5A70;
            i.sky1 = 0xFF1F2733;
        } else if (i.night) {
            i.icon = D.MOON;
            i.iconColor = 0xFFF2F0D8;
            i.state = Component.translatable("celular.weather.clear_night");
            i.sky0 = 0xFF0B1A3A;
            i.sky1 = 0xFF03060F;
        } else {
            i.icon = D.SUN;
            i.iconColor = 0xFFFFD23F;
            i.state = Component.translatable("celular.weather.sunny");
            i.sky0 = 0xFF4FB3F6;
            i.sky1 = 0xFF1D6FD6;
        }
        // minutos (reales) hasta que cambie: anochecer a 13000 (salen los monstruos) o amanecer a 23460
        long target = i.night ? (t < 23460 ? 23460 : 23460 + 24000) : (t < 12542 ? 12542 : 12542 + 24000);
        i.minutesToChange = (int) Math.ceil((target - t) / 1200.0);
        i.line = i.overworld ? Component.translatable("celular.weather.widget", i.state, i.day) : i.state;
        return i;
    }

    /** Hora del mundo en ticks (en 26.x el día lo lleva el "reloj" de la dimensión). */
    static long dayTime(ClientLevel lv) {
        //#if MC >= 26.1
        //$$ return lv.getDefaultClockTime();
        //#else
        return lv.getDayTime();
        //#endif
    }

    /** "ResourceKey[minecraft:worldgen/biome / minecraft:dark_forest]" → nombre traducido del bioma. */
    private static Component biomeName(String key) {
        int a = key.lastIndexOf(" / "), b = key.lastIndexOf(']');
        if (a < 0 || b < a) {
            return Component.literal("?");
        }
        String id = key.substring(a + 3, b);
        int c = id.indexOf(':');
        return Component.translatable("biome." + (c < 0 ? "minecraft." + id : id.substring(0, c) + "." + id.substring(c + 1)));
    }

    @Override
    int bg() {
        Info i = info();
        return i == null ? 0xFF1D6FD6 : i.sky0;
    }

    @Override
    boolean lightStatus() {
        return false;
    }

    @Override
    void draw(G g, int mx, int my, float pt) {
        Font f = font();
        Info i = info();
        if (i == null) {
            g.fill(s.dx0, s.dy0, s.dx1, s.dy1, 0xFF1D6FD6);
            return;
        }
        g.fillGradient(s.dx0, s.dy0, s.dx1, s.dy1, i.sky0, i.sky1);
        long now = System.currentTimeMillis();
        int cx = (s.dx0 + s.dx1) / 2;
        // lluvia que cae
        if (i.icon == D.RAIN || i.icon == D.STORM) {
            for (int k = 0; k < 40; k++) {
                double ph = (now / 600.0 + k * 0.173) % 1.0;
                int x = s.dx0 + (int) ((Math.sin(k * 91.7) * 0.5 + 0.5) * s.dw());
                int y = s.dy0 + (int) (ph * (s.dy1 - s.dy0));
                D.rr(g, x, y, x + 0.6F, y + 5, 0.3F, 0x70C8DCFF);
            }
            if (i.icon == D.STORM && now % 4000 < 90) {
                g.fill(s.dx0, s.dy0, s.dx1, s.dy1, 0x50FFFFFF);       // relámpago
            }
        } else if (i.icon == D.CLOUD) {
            for (int k = 0; k < 30; k++) {
                double ph = (now / 3000.0 + k * 0.173) % 1.0;
                int x = s.dx0 + (int) (((Math.sin(k * 91.7) * 0.5 + 0.5) * s.dw() + Math.sin(now / 700.0 + k) * 4));
                int y = s.dy0 + (int) (ph * (s.dy1 - s.dy0));
                D.circle(g, x, y, 0.8F + k % 3 * 0.3F, 0xC0FFFFFF);
            }
        } else if (i.night) {
            for (int k = 0; k < 30; k++) {
                int x = s.dx0 + (int) ((Math.sin(k * 12.9898) * 0.5 + 0.5) * s.dw());
                int y = s.dy0 + 14 + (int) ((Math.sin(k * 78.233) * 0.5 + 0.5) * (s.dy1 - s.dy0) * 0.6);
                float tw = (float) (0.4 + 0.6 * Math.abs(Math.sin(now / 900.0 + k)));
                D.circle(g, x, y, 0.45F + k % 3 * 0.15F, D.alpha(0xFFFFFFFF, tw));
            }
        }
        int y = s.cy0 + 8;
        String place = D.cut(f, i.biome.getString(), s.dw() - 12);
        g.drawString(f, place, cx - f.width(place) / 2, y, 0xFFFFFFFF, true);
        y += 12;
        // temperatura grande
        String temp = i.overworld ? i.temp + "°" : "—";
        g.push();
        g.translate(cx, y, 0);
        g.scale(3.2F, 3.2F, 1);
        g.drawString(f, temp, -f.width(temp) / 2, 0, 0xFFFFFFFF, true);
        g.pop();
        y += 32;
        Component st = i.state.copy().withStyle(ChatFormatting.BOLD);
        g.drawString(f, st, cx - f.width(st) / 2, y, 0xFFFFFFFF, true);
        y += 16;
        // reloj de Minecraft: un disco mitad día / mitad noche que gira
        int r = Math.min(26, s.dw() / 5);
        int ccx = s.dx0 + 10 + r, ccy = y + r;
        drawDial(g, ccx, ccy, r, i);
        int tx = ccx + r + 10;
        int tw = s.dx1 - 5 - tx;
        D.fit(g, f, Component.translatable("celular.weather.time").getString(), tx, y + 4, 0.8F, 0.42F, tw, 0xC0FFFFFF, false, false);
        D.fit(g, f, i.time, tx, y + 15, 2F, 1F, tw, 0xFFFFFFFF, true, false);
        D.fit(g, f, Component.translatable("celular.weather.day", i.day).getString(), tx, y + 36, 0.8F, 0.42F, tw, 0xC0FFFFFF, false, false);
        y += 2 * r + 12;
        // tarjetas: cuánto falta y la luna
        int x0 = s.dx0 + 6, x1 = s.dx1 - 6;
        if (i.overworld) {
            D.rr(g, x0, y, x1, y + 22, 7, 0x40000000);
            D.icon(g, i.night ? D.SUN : D.SKULL, x0 + 5, y + 5, 12, 0xFFFFFFFF);
            Component when = Component.translatable(i.night ? "celular.weather.dawn_in" : "celular.weather.mobs_in", i.minutesToChange);
            D.label(g, f, when, x0 + 21, y + 11, x1 - x0 - 24, 0xFFFFFFFF, 0.75F);
            y += 26;
            D.rr(g, x0, y, x1, y + 22, 7, 0x40000000);
            drawMoon(g, x0 + 11, y + 11, 6, i.moon);
            small(g, Component.translatable("celular.weather.moon." + i.moon).getString(), x0 + 21, y + 8, 0xFFFFFFFF, 0.75F);
            y += 26;
        }
        // hora real
        java.time.LocalTime real = java.time.LocalTime.now();
        Component rl = Component.translatable("celular.weather.real", String.format(java.util.Locale.ROOT, "%d:%02d", real.getHour(), real.getMinute()));
        if (y + 10 < s.cy1) {
            small(g, rl.getString(), cx - (int) (f.width(rl) * 0.7F / 2), s.cy1 - 10, 0xA0FFFFFF, 0.7F);
        }
    }

    private void drawDial(G g, int cx, int cy, int r, Info i) {
        long t = Math.floorMod(dayTime(Minecraft.getInstance().level), 24000L);
        int q = (int) (t / 66);                        // un giro casi grado por grado
        double ang = (q * 66 - 6000) / 24000.0 * 2 * Math.PI;   // 0 = mediodía arriba
        Nitido.dibujo(g, "dia:" + q, cx - r - 2, cy - r - 2, 2 * r + 4, 2 * r + 4, 0xFFFFFFFF, d -> {
            d.translate(r + 2, r + 2);
            d.setColor(new java.awt.Color(0x30000000, true));
            d.fill(new java.awt.geom.Ellipse2D.Float(-r - 2, -r - 2, 2 * r + 4, 2 * r + 4));
            d.rotate(ang);
            java.awt.geom.Rectangle2D caja = new java.awt.geom.Rectangle2D.Float(-r, -r, 2 * r, 2 * r);
            d.setPaint(new java.awt.GradientPaint(0, 0, new java.awt.Color(0x2B3266), 0, r, new java.awt.Color(0x11152F)));
            d.fill(new java.awt.geom.Ellipse2D.Float(-r, -r, 2 * r, 2 * r));
            d.setPaint(new java.awt.GradientPaint(0, -r, new java.awt.Color(0x4DB5FF), 0, 0, new java.awt.Color(0xBFE6FF)));
            d.fill(new java.awt.geom.Arc2D.Double(caja, 0, 180, java.awt.geom.Arc2D.CHORD));
            float sol = r * 0.2F;
            d.setColor(new java.awt.Color(0x55FFE27A, true));
            d.fill(new java.awt.geom.Ellipse2D.Float(-sol * 1.6F, -r * 0.55F - sol * 1.6F, sol * 3.2F, sol * 3.2F));
            d.setColor(new java.awt.Color(0xFFD23F));
            d.fill(new java.awt.geom.Ellipse2D.Float(-sol, -r * 0.55F - sol, sol * 2, sol * 2));
            d.setColor(new java.awt.Color(0xF2F0E4));
            d.fill(new java.awt.geom.Ellipse2D.Float(-sol * 0.8F, r * 0.55F - sol * 0.8F, sol * 1.6F, sol * 1.6F));
        });
        // marca de "ahora" arriba
        D.rr(g, cx - 0.8F, cy - r - 4, cx + 0.8F, cy - r + 2, 0.8F, 0xFFFFFFFF);
    }

    /** Fase de la luna (0 llena ... 4 nueva ... 7). */
    private void drawMoon(G g, int cx, int cy, int r, int phase) {
        Nitido.dibujo(g, "luna:" + phase, cx - r, cy - r, 2 * r, 2 * r, 0xFFFFFFFF, d -> {
            d.translate(r, r);
            d.setColor(new java.awt.Color(0x2A2F45));
            d.fill(new java.awt.geom.Ellipse2D.Float(-r, -r, 2 * r, 2 * r));
            if (phase == 4) {
                return;                                 // luna nueva
            }
            java.awt.geom.Area luz = new java.awt.geom.Area(new java.awt.geom.Ellipse2D.Float(-r, -r, 2 * r, 2 * r));
            if (phase != 0) {
                float k = (float) Math.cos(phase * Math.PI / 4);          // 1 llena, -1 nueva
                boolean derecha = phase > 4;
                luz.intersect(new java.awt.geom.Area(new java.awt.geom.Rectangle2D.Float(derecha ? 0 : -r, -r, r, 2 * r)));
                java.awt.geom.Area medio = new java.awt.geom.Area(new java.awt.geom.Ellipse2D.Float(-r * Math.abs(k), -r, 2 * r * Math.abs(k), 2 * r));
                if (k > 0) {
                    luz.add(medio);
                } else {
                    luz.subtract(medio);
                }
            }
            d.setColor(new java.awt.Color(0xF6F2DC));
            d.fill(luz);
        });
    }
}
