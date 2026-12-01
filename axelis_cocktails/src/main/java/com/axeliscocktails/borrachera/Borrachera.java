package com.axeliscocktails.borrachera;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.registry.ModSounds;
import com.axeliscore.AxelisCore;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.fx.Mareo;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Qué tan tomado está cada jugador (servidor), de 0 a 100. Cada trago suma; baja solo con el tiempo (más rápido con café de olla). Según
 * el nivel, el Core marea la pantalla (se mece, la vista se va, se camina chueco y, con mucho, los controles se invierten y se ve doble).
 * <ul>
 *     <li>15+: alegre · 35+: mareado (hipo) · 55+: borracho · 75+: muy borracho · 100: se desmaya y despierta en 75.</li>
 *     <li>Si llegó a 60 o más, al bajar de 15 le da resaca (lento, cansado y con hambre un rato).</li>
 * </ul>
 * Se guarda con el jugador (si sale y entra sigue igual) y se borra al morir.
 */
public final class Borrachera {
    private static final Map<UUID, Float> NIVEL = new HashMap<>();
    private static final Map<UUID, Float> MAXIMO = new HashMap<>();
    private static final Map<UUID, Long> PROXIMO_HIPO = new HashMap<>();
    private static long tick;

    private Borrachera() {
    }

    public static void init() {
        AxelisCore.onLogin(p -> {
            CompoundTag d = PlayerStore.of(p, Cocktails.MODID);
            NIVEL.put(p.getUUID(), Nbt.f(d, "borrachera"));
            MAXIMO.put(p.getUUID(), Nbt.f(d, "borrachera_max"));
            Mareo.poner(p, mareo(Nbt.f(d, "borrachera")));
        });
        AxelisCore.onServerTick(Borrachera::tick);
    }

    public static float nivel(ServerPlayer p) {
        return NIVEL.getOrDefault(p.getUUID(), 0F);
    }

    /** Qué tan mareado se ve con ese nivel (0..1). */
    public static float mareo(float n) {
        return (float) Math.pow(Math.max(0, Math.min(1, (n - 12) / 80F)), 1.1);
    }

    /** Nombre del estado: "sobrio", "alegre", "mareado", "borracho", "muy_borracho". */
    public static String estado(float n) {
        return n >= 75 ? "muy_borracho" : n >= 55 ? "borracho" : n >= 35 ? "mareado" : n >= 15 ? "alegre" : "sobrio";
    }

    /** Suma lo de un trago. */
    public static void tomar(ServerPlayer p, float unidades) {
        if (unidades <= 0) {
            return;
        }
        float antes = nivel(p);
        float n = Math.min(100, antes + unidades);
        poner(p, n);
        if (!estado(antes).equals(estado(n)) && n > antes) {
            Plat.msg(p, Component.translatable("axelis_cocktails.borrachera." + estado(n)), true);
        }
        if (n >= 100) {
            desmayo(p);
        }
    }

    /** Baja (café, agua...). */
    public static void bajar(ServerPlayer p, float cuanto) {
        poner(p, Math.max(0, nivel(p) - cuanto));
        Plat.msg(p, Component.translatable("axelis_cocktails.borrachera.baja"), true);
    }

    private static void poner(ServerPlayer p, float n) {
        NIVEL.put(p.getUUID(), n);
        MAXIMO.merge(p.getUUID(), n, Math::max);
        Mareo.poner(p, mareo(n));
        guardar(p);
    }

    private static void guardar(ServerPlayer p) {
        CompoundTag d = PlayerStore.of(p, Cocktails.MODID);
        d.putFloat("borrachera", nivel(p));
        d.putFloat("borrachera_max", MAXIMO.getOrDefault(p.getUUID(), 0F));
        PlayerStore.save(p, Cocktails.MODID);
    }

    private static void desmayo(ServerPlayer p) {
        Mareo.desmayo(p, 140);
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 160, 0, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 140, 6, false, false));
        p.level().playSound(null, p.blockPosition(), ModSounds.DESMAYO.get(), SoundSource.PLAYERS, 1F, 1F);
        NIVEL.put(p.getUUID(), 75F);
        Mareo.poner(p, mareo(75));
        Plat.msg(p, Component.translatable("axelis_cocktails.borrachera.desmayo"), false);
        guardar(p);
    }

    private static void tick(MinecraftServer s) {
        tick++;
        if (tick % 20 != 0) {
            return;
        }
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            Float v = NIVEL.get(p.getUUID());
            if (v == null || v <= 0) {
                continue;
            }
            if (p.isDeadOrDying()) {
                NIVEL.put(p.getUUID(), 0F);
                MAXIMO.put(p.getUUID(), 0F);
                Mareo.poner(p, 0);
                guardar(p);
                continue;
            }
            // baja solo: de 100 a 0 en unos 14 minutos
            float n = Math.max(0, v - 0.12F);
            NIVEL.put(p.getUUID(), n);
            if ((int) (v * 2) != (int) (n * 2)) {
                Mareo.poner(p, mareo(n));
            }
            // hipo de vez en cuando
            if (n >= 35) {
                long ahora = s.overworld().getGameTime();
                long prox = PROXIMO_HIPO.getOrDefault(p.getUUID(), 0L);
                if (ahora >= prox) {
                    if (prox > 0) {
                        Mareo.hipo(p);
                        p.level().playSound(null, p.blockPosition(), ModSounds.HIPO.get(), SoundSource.PLAYERS, 0.9F,
                                0.9F + p.getRandom().nextFloat() * 0.3F);
                    }
                    PROXIMO_HIPO.put(p.getUUID(), ahora + 400 + p.getRandom().nextInt(Math.max(100, (int) (1400 - n * 10))));
                }
            }
            // resaca: si estuvo muy tomado, al bajar de 15
            float max = MAXIMO.getOrDefault(p.getUUID(), 0F);
            if (max >= 60 && n < 15) {
                MAXIMO.put(p.getUUID(), 0F);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 2400, 0));
                p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 2400, 0));
                p.addEffect(new MobEffectInstance(MobEffects.HUNGER, 1200, 0));
                Plat.msg(p, Component.translatable("axelis_cocktails.borrachera.resaca"), false);
            }
            if (tick % 200 == 0 || n == 0) {
                guardar(p);
            }
        }
    }

    /** Para las pruebas y el comando: pone el nivel directo. */
    public static void fijar(ServerPlayer p, float n) {
        poner(p, Math.max(0, Math.min(100, n)));
        if (n >= 100) {
            desmayo(p);
        }
    }
}
