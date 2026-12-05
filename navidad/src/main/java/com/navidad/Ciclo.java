package com.navidad;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.WorldStore;
import com.axeliscore.fx.Fx;
import com.navidad.objeto.Premios;
import com.navidad.registry.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * <b>El ciclo navideño</b>: la Navidad se repite cada cierto tiempo (no por fechas). Cada {@link #dias} días del juego hay una
 * <b>Nochebuena</b>: esa noche sale la aurora y la estrella, Santa pasa con su trineo y suelta regalos, se come las galletas y llena los
 * calcetines; a la mañana siguiente tu árbol tiene regalos ("¡Feliz Navidad!"). A la mitad del ciclo, el Krampus visita a los traviesos.
 * Así los regalos se esperan y se disfrutan, y el mod sirve todo el año.
 * <p>Cada Nochebuena tiene un número que solo sube ({@code nochebuenas}): lo que ya recibió cada quien se guarda con ese número, así
 * que aunque alguien cambie la hora con {@code /time set}, nada se entrega dos veces.
 */
public final class Ciclo {
    /** Por defecto: Nochebuena cada 4 días del juego (unos 80 minutos de juego). */
    public static final int DIAS_DEFECTO = 4;
    public static final int DIAS_MAX = 30;
    /** A qué hora empieza la Nochebuena (atardecer) y a qué hora es "medianoche" (Santa come galletas y llena calcetines). */
    public static final long ANOCHECER = 12000, MEDIANOCHE = 18000;

    private Ciclo() {
    }

    public static void init() {
        AxelisCore.onServerTick(Ciclo::cadaTick);
        AxelisCore.onLogin(Ciclo::enviar);
    }

    private static CompoundTag g(MinecraftServer s) {
        return WorldStore.get(s, Navidad.MODID).global();
    }

    public static long hoy(MinecraftServer s) {
        return s.overworld().getDayTime() / 24000L;
    }

    public static long hora(MinecraftServer s) {
        return s.overworld().getDayTime() % 24000L;
    }

    /** Cada cuántos días hay Nochebuena. */
    public static int dias(MinecraftServer s) {
        int d = g(s).getInt("cicloDias");
        return d <= 0 ? DIAS_DEFECTO : d;
    }

    public static void dias(MinecraftServer s, int d) {
        long antes = diaDelCiclo(s);
        g(s).putInt("cicloDias", Math.max(1, Math.min(DIAS_MAX, d)));
        // que hoy siga siendo el mismo día del ciclo (si cabe), para no saltarse la Nochebuena que viene
        g(s).putLong("cicloInicio", hoy(s) - Math.min(antes, dias(s) - 1));
        WorldStore.get(s, Navidad.MODID).dirty();
        enviarATodos(s);
    }

    /** El día del juego desde el que se cuenta. La primera vez se pone para que la primera Nochebuena sea pasado mañana (no luego luego). */
    private static long inicio(MinecraftServer s) {
        CompoundTag t = g(s);
        if (!t.contains("cicloInicio")) {
            t.putLong("cicloInicio", hoy(s) - Math.max(0, dias(s) - 3));
            WorldStore.get(s, Navidad.MODID).dirty();
        }
        return t.getLong("cicloInicio");
    }

    /** Qué día del ciclo es hoy (0 = el día después de Nochebuena; {@code dias - 1} = el día de Nochebuena). */
    public static int diaDelCiclo(MinecraftServer s) {
        return (int) Math.floorMod(hoy(s) - inicio(s), (long) dias(s));
    }

    /** Cuántos días faltan para Nochebuena (0 = hoy es). */
    public static int faltan(MinecraftServer s) {
        return dias(s) - 1 - diaDelCiclo(s);
    }

    /** Cuántas Nochebuenas han empezado (solo sube). */
    public static int numero(MinecraftServer s) {
        return g(s).getInt("nochebuenas");
    }

    /** El día del juego de la última Nochebuena que empezó (-1 si ninguna). */
    public static long diaNochebuena(MinecraftServer s) {
        CompoundTag t = g(s);
        return t.contains("nochebuenaDia") ? t.getLong("nochebuenaDia") : Long.MIN_VALUE;
    }

    /** ¿Es Nochebuena ahora (de noche)? */
    public static boolean nochebuena(MinecraftServer s) {
        return Temporada.activa(s) && diaNochebuena(s) == hoy(s) && hora(s) >= ANOCHECER;
    }

    /** ¿Ya pasó la medianoche de la última Nochebuena? (Santa ya llenó calcetines, comió galletas y dejó regalos en los árboles). */
    public static boolean yaPasoSanta(MinecraftServer s) {
        long d = diaNochebuena(s);
        return d != Long.MIN_VALUE && (hoy(s) > d || hoy(s) == d && hora(s) >= MEDIANOCHE);
    }

    /** ¿Es la noche de la mitad del ciclo? (el Krampus visita a los traviesos). No cae en Nochebuena si el ciclo es de 2 o más días. */
    public static boolean nocheDelKrampus(MinecraftServer s) {
        int d = dias(s);
        return d >= 2 && diaDelCiclo(s) == (d - 1) / 2 && hora(s) >= 13000;
    }

    /** Hace que hoy sea Nochebuena y, si es de día, que ya atardezca (para verla o grabarla). */
    public static void forzar(MinecraftServer s) {
        g(s).putLong("cicloInicio", hoy(s) - (dias(s) - 1));
        // si hoy ya hubo Nochebuena, que cuente otra
        if (diaNochebuena(s) == hoy(s)) {
            g(s).remove("nochebuenaDia");
        }
        WorldStore.get(s, Navidad.MODID).dirty();
        ServerLevel l = s.overworld();
        if (hora(s) < ANOCHECER - 150) {
            l.setDayTime(hoy(s) * 24000L + ANOCHECER - 150);
        }
        enviarATodos(s);
    }

    // ------------------------------------------------------------------ cada tick

    private static long ultimoDia = Long.MIN_VALUE;

    private static void cadaTick(MinecraftServer s) {
        if (s.getTickCount() % 20 != 3 || !Temporada.activa(s)) {
            return;
        }
        long hoy = hoy(s), hora = hora(s);
        CompoundTag t = g(s);
        inicio(s);
        if (hoy != ultimoDia) {
            ultimoDia = hoy;
            enviarATodos(s);
        }
        // empieza la Nochebuena al atardecer del último día del ciclo
        if (faltan(s) == 0 && hora >= ANOCHECER - 200 && diaNochebuena(s) != hoy) {
            t.putInt("nochebuenas", numero(s) + 1);
            t.putLong("nochebuenaDia", hoy);
            WorldStore.get(s, Navidad.MODID).dirty();
            Navidad.LOGGER.info("NAVIDAD_CICLO nochebuena numero={} dia={}", numero(s), hoy);
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                anunciarNochebuena(p);
            }
            enviarATodos(s);
        }
        WorldStore w = WorldStore.get(s, Navidad.MODID);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            CompoundTag yo = w.player(p.getUUID());
            // la mañana después: "¡Feliz Navidad!" (una vez por Nochebuena, si estuvo jugando esa noche o llega después)
            if (numero(s) > 0 && hoy > diaNochebuena(s) && yo.getInt("feliz") < numero(s)) {
                yo.putInt("feliz", numero(s));
                w.dirty();
                if (hoy == diaNochebuena(s) + 1 && hora < 6000) {
                    felizNavidad(p);
                }
            }
            // al amanecer, cuánto falta (en la barra de acción, sin estorbar)
            if (hora >= 200 && hora < 2000 && yo.getLong("cuentaDia") != hoy && faltan(s) > 0) {
                yo.putLong("cuentaDia", hoy);
                w.dirty();
                int f = faltan(s);
                p.displayClientMessage(Component.translatable(f == 1 ? "navidad.ciclo.falta_una" : "navidad.ciclo.faltan", f)
                        .withStyle(ChatFormatting.AQUA), true);
            } else if (faltan(s) == 0 && hora >= 200 && hora < 2000 && yo.getLong("cuentaDia") != hoy) {
                yo.putLong("cuentaDia", hoy);
                w.dirty();
                p.displayClientMessage(Component.translatable("navidad.ciclo.hoy").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
            }
        }
    }

    private static void anunciarNochebuena(ServerPlayer p) {
        Fx.title(p, Component.translatable("navidad.ciclo.titulo"), Component.translatable("navidad.ciclo.subtitulo"), 0xFFD86A);
        p.playNotifySound(ModRegistry.CASCABELES.get(), SoundSource.AMBIENT, 1F, 1F);
        p.playNotifySound(ModRegistry.CAMPANADA.get(), SoundSource.AMBIENT, 0.8F, 1.2F);
        p.sendSystemMessage(Component.translatable("navidad.ciclo.chat").withStyle(ChatFormatting.GOLD));
    }

    /** "¡Feliz Navidad!" para alguien (título, cascabeles y confeti); también lo usa la grabación de videos. */
    public static void felizNavidad(ServerPlayer p) {
        Fx.title(p, Component.translatable("navidad.ciclo.feliz"), Component.translatable("navidad.ciclo.feliz_sub"), 0xFF5A4A);
        p.playNotifySound(ModRegistry.CASCABELES.get(), SoundSource.AMBIENT, 1F, 1.1F);
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot()).scale(2.5);
        Premios.confeti(p.serverLevel(), p.getX() + f.x, p.getY() + 1.8, p.getZ() + f.z, true);
        com.navidad.libro.Libro.evento(p, "feliz_navidad", 1);
        Logros.dar(p, "nochebuena");
    }

    // ------------------------------------------------------------------ al cliente

    /** (Servidor → cliente) Cómo va el ciclo: cuántos días faltan, si es Nochebuena ahora y cuántas van. */
    public record Estado(int faltan, int dias, boolean nochebuena, int numero) {
        public void write(FriendlyByteBuf b) {
            b.writeVarInt(faltan);
            b.writeVarInt(dias);
            b.writeBoolean(nochebuena);
            b.writeVarInt(numero);
        }

        public static Estado read(FriendlyByteBuf b) {
            return new Estado(b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readVarInt());
        }
    }

    /** Lo último que llegó (en el cliente). */
    public static volatile Estado cliente = new Estado(-1, DIAS_DEFECTO, false, 0);

    public static void registrar() {
        Navidad.NET.register(Estado.class, Estado::write, Estado::read, (m, p) -> cliente = m);
    }

    public static Estado estado(MinecraftServer s) {
        return new Estado(Temporada.activa(s) ? faltan(s) : -1, dias(s), diaNochebuena(s) == hoy(s), numero(s));
    }

    public static void enviar(ServerPlayer p) {
        Navidad.NET.toPlayer(p, estado(p.server));
    }

    public static void enviarATodos(MinecraftServer s) {
        Estado e = estado(s);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            Navidad.NET.toPlayer(p, e);
        }
    }
}
