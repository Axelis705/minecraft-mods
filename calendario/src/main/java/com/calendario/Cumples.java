package com.calendario;

import com.calendario.Fechas.Cumple;
import com.calendario.Fechas.Fiesta;
import com.calendario.plat.Plat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Los cumpleaños: preguntar la fecha al entrar, avisar de los cumples de hoy y de mañana, y la fiesta (mensaje para todos, título,
 * canción, fuegos artificiales, confeti, pastel y gorro de fiesta). Todo con la fecha real del servidor.
 */
public final class Cumples {
    private static LocalDate ultimoDia;
    /** Cuántas fiestas hubo (para las pruebas). */
    public static int fiestas;

    private Cumples() {
    }

    static LocalDate hoy() {
        return LocalDate.now();
    }

    // ---------------------------------------------------------------- datos al cliente

    public static Red.Datos datos(ServerPlayer p, boolean abrir, boolean pedir) {
        MinecraftServer s = p.level().getServer();
        Cumple mio = Datos.cumple(s, p.getUUID());
        return new Red.Datos(abrir, pedir, mio == null ? 0 : mio.dia(), mio == null ? 0 : mio.mes(), Datos.cumples(s), Datos.eventos(s));
    }

    /** Abrir el calendario (desde el bloque o con /calendario). */
    public static void abrir(ServerPlayer p) {
        Red.NET.toPlayer(p, datos(p, true, false));
    }

    /** Preguntar "¿cuándo es tu cumpleaños?". */
    public static void preguntar(ServerPlayer p) {
        Red.NET.toPlayer(p, datos(p, false, true));
    }

    // ---------------------------------------------------------------- al entrar

    static void entro(ServerPlayer p) {
        Tareas.en(40, () -> {
            if (p.isRemoved() || p.hasDisconnected()) {
                return;
            }
            MinecraftServer s = p.level().getServer();
            Datos.nombre(s, p.getUUID(), nombre(p));
            LocalDate hoy = hoy();
            Cumple mio = Datos.cumple(s, p.getUUID());
            if (mio != null && Fechas.esHoy(hoy, mio.dia(), mio.mes()) && !hoy.toString().equals(Datos.festejado(s, p.getUUID()))) {
                festejar(p);
            } else {
                avisos(p, hoy);
            }
            if (mio == null && !Datos.noQuiere(s, p.getUUID())) {
                Tareas.en(60, () -> {
                    if (!p.isRemoved() && !p.hasDisconnected()) {
                        preguntar(p);
                    }
                });
            }
        });
    }

    /** Lo que pasa hoy y mañana (cumpleaños de los demás y fechas del mundo). */
    static void avisos(ServerPlayer p, LocalDate hoy) {
        MinecraftServer s = p.level().getServer();
        LocalDate manana = hoy.plusDays(1);
        for (Cumple c : Datos.cumples(s)) {
            if (c.id().equals(p.getUUID())) {
                continue;
            }
            if (Fechas.esHoy(hoy, c.dia(), c.mes())) {
                Plat.msg(p, Component.translatable(Calendario.MODID + ".aviso.cumple_hoy", c.nombre()).withStyle(ChatFormatting.LIGHT_PURPLE), false);
            } else if (Fechas.esHoy(manana, c.dia(), c.mes())) {
                Plat.msg(p, Component.translatable(Calendario.MODID + ".aviso.cumple_manana", c.nombre()).withStyle(ChatFormatting.AQUA), false);
            }
        }
        for (Fiesta f : Fechas.fiestasDe(hoy.getDayOfMonth(), hoy.getMonthValue())) {
            Plat.msg(p, Component.translatable(Calendario.MODID + ".aviso.hoy", Component.translatable(Calendario.MODID + ".fiesta." + f.clave()))
                    .withStyle(ChatFormatting.GOLD), false);
        }
        for (Fechas.Evento e : Datos.eventos(s)) {
            if (Fechas.esHoy(hoy, e.dia(), e.mes())) {
                Plat.msg(p, Component.translatable(Calendario.MODID + ".aviso.hoy", e.texto()).withStyle(ChatFormatting.GOLD), false);
            }
        }
    }

    // ---------------------------------------------------------------- elegir la fecha

    /** El jugador eligió su cumpleaños en la ventanita (dia 0 = prefiere no decirlo). */
    static void elegir(ServerPlayer p, int dia, int mes) {
        MinecraftServer s = p.level().getServer();
        if (dia == 0) {
            if (Datos.cumple(s, p.getUUID()) == null) {
                Datos.prefiereNoDecir(s, p.getUUID());
            }
            Plat.msg(p, Component.translatable(Calendario.MODID + ".cumple.no_dijo").withStyle(ChatFormatting.GRAY), false);
            return;
        }
        if (!Fechas.valida(dia, mes)) {
            return;
        }
        Datos.ponerCumple(s, p.getUUID(), nombre(p), dia, mes);
        Plat.msg(p, Component.translatable(Calendario.MODID + ".cumple.guardado", dia, Component.translatable(Calendario.MODID + ".mes_frase." + mes))
                .withStyle(ChatFormatting.GREEN), false);
        if (!com.calendario.plat.JugadorPrueba.falso(p)) {
            Red.NET.toPlayer(p, datos(p, false, false)); // para que su calendario ya lo muestre
        }
        LocalDate hoy = hoy();
        if (Fechas.esHoy(hoy, dia, mes) && !hoy.toString().equals(Datos.festejado(s, p.getUUID()))) {
            Tareas.en(20, () -> festejar(p));
        }
    }

    // ---------------------------------------------------------------- la fiesta

    /** ¡Feliz cumpleaños! */
    public static void festejar(ServerPlayer p) {
        MinecraftServer s = p.level().getServer();
        fiestas++;
        Datos.festejar(s, p.getUUID(), hoy().toString());
        s.getPlayerList().broadcastSystemMessage(Component.translatable(Calendario.MODID + ".cumple.anuncio", nombre(p))
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), false);
        String n = nombre(p);
        comando(s, "title " + n + " times 10 70 20");
        comando(s, "title " + n + " subtitle {\"translate\":\"" + Calendario.MODID + ".cumple.subtitulo\",\"color\":\"yellow\"}");
        comando(s, "title " + n + " title {\"translate\":\"" + Calendario.MODID + ".cumple.titulo\",\"color\":\"light_purple\",\"bold\":true}");
        ServerLevel l = (ServerLevel) p.level();
        l.playSound(null, p.blockPosition(), Registro.CUMPLE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        for (int i = 0; i < 6; i++) {
            int k = i;
            Tareas.en(10 + i * 12, () -> {
                if (!p.isRemoved()) {
                    cohete((ServerLevel) p.level(), p.getX(), p.getY(), p.getZ(), k);
                }
            });
        }
        for (int i = 0; i < 4; i++) {
            Tareas.en(i * 8, () -> {
                if (!p.isRemoved()) {
                    ((ServerLevel) p.level()).sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1.2, p.getZ(), 40, 0.6, 0.6, 0.6, 0.35);
                }
            });
        }
        Tareas.en(30, () -> {
            if (!p.isRemoved()) {
                Plat.give(p, new ItemStack(Items.CAKE));
                Plat.give(p, new ItemStack(Registro.GORROS.get(p.getRandom().nextInt(Registro.GORROS.size())).get()));
                Plat.msg(p, Component.translatable(Calendario.MODID + ".cumple.regalo").withStyle(ChatFormatting.GOLD), false);
            }
        });
    }

    private static final int[][] COLORES = {{0xFF4FA3, 0xFFD23F}, {0x3FA9FF, 0xFFFFFF}, {0x7CFF4F, 0xFF8A3F}, {0xB04FFF, 0x4FFFE1},
            {0xFFE14F, 0xFF4F4F}, {0xFF7EB6, 0x8AD8FF}};

    /** Un cohete de colores cerca de (x, y, z). */
    public static void cohete(ServerLevel l, double x, double y, double z, int k) {
        double a = k * 1.9 + l.getRandom().nextDouble();
        double r = 2.5 + l.getRandom().nextDouble() * 2.0;
        int[] c = COLORES[k % COLORES.length];
        ItemStack st = new ItemStack(Items.FIREWORK_ROCKET);
        //#if MC >= 26.1
        //$$ var forma = net.minecraft.world.item.component.FireworkExplosion.Shape.values()[k % 2 == 0 ? 1 : 4];
        //$$ st.set(net.minecraft.core.component.DataComponents.FIREWORKS, new net.minecraft.world.item.component.Fireworks(1,
        //$$         List.of(new net.minecraft.world.item.component.FireworkExplosion(forma, it.unimi.dsi.fastutil.ints.IntList.of(c),
        //$$                 it.unimi.dsi.fastutil.ints.IntList.of(0xFFFFFF), true, true))));
        //#else
        net.minecraft.nbt.CompoundTag fw = new net.minecraft.nbt.CompoundTag();
        fw.putByte("Flight", (byte) 1);
        net.minecraft.nbt.ListTag ex = new net.minecraft.nbt.ListTag();
        net.minecraft.nbt.CompoundTag e = new net.minecraft.nbt.CompoundTag();
        e.putByte("Type", (byte) (k % 2 == 0 ? 1 : 4));
        e.putBoolean("Flicker", true);
        e.putBoolean("Trail", true);
        e.putIntArray("Colors", c);
        e.putIntArray("FadeColors", new int[]{0xFFFFFF});
        ex.add(e);
        fw.put("Explosions", ex);
        st.getOrCreateTag().put("Fireworks", fw);
        //#endif
        FireworkRocketEntity cohete = new FireworkRocketEntity(l, x + Math.cos(a) * r, y + 0.5, z + Math.sin(a) * r, st);
        l.addFreshEntity(cohete);
    }

    // ---------------------------------------------------------------- cada rato

    /** Revisa si ya cambió el día (a medianoche festeja a los que cumplen y en Año Nuevo hay fuegos para todos). */
    static void tick(MinecraftServer s) {
        if (Tareas.ahora() % 200 != 0) {
            return;
        }
        LocalDate hoy = hoy();
        if (hoy.equals(ultimoDia)) {
            return;
        }
        boolean cambio = ultimoDia != null;
        ultimoDia = hoy;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            Cumple c = Datos.cumple(s, p.getUUID());
            if (c != null && Fechas.esHoy(hoy, c.dia(), c.mes()) && !hoy.toString().equals(Datos.festejado(s, p.getUUID()))) {
                festejar(p);
            } else if (cambio) {
                avisos(p, hoy);
            }
            if (cambio && hoy.getDayOfMonth() == 1 && hoy.getMonthValue() == 1) {
                for (int i = 0; i < 8; i++) {
                    int k = i;
                    Tareas.en(i * 10, () -> cohete((ServerLevel) p.level(), p.getX(), p.getY(), p.getZ(), k));
                }
            }
        }
    }

    // ---------------------------------------------------------------- ayudas

    static String nombre(ServerPlayer p) {
        //#if MC >= 26.1
        //$$ return p.getGameProfile().name();
        //#else
        return p.getGameProfile().getName();
        //#endif
    }

    static void comando(MinecraftServer s, String c) {
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), c);
    }

    static List<Cumple> deHoy(MinecraftServer s, LocalDate hoy) {
        return Datos.cumples(s).stream().filter(c -> Fechas.esHoy(hoy, c.dia(), c.mes())).toList();
    }

    static boolean conCumple(MinecraftServer s, UUID id) {
        return Datos.cumple(s, id) != null;
    }
}
