package com.axeliscocktails.flair;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.Logros;
import com.axeliscocktails.item.BebidaItem;
import com.axeliscocktails.registry.ModSounds;
import com.axeliscore.data.Actions;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.fx.Efectos;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.Plat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * El show de flair (servidor): el minijuego y las animaciones se juegan en el cliente del que hace el show; aquí se avisa a los demás
 * para que lo vean igual (los trucos, la botella volando, si se le cae), se califica al final (aplausos, confeti, récord) y se guarda el
 * "estilo" por un minuto y medio: si con buen estilo se sirve una bebida, sale con una estrella más.
 */
public final class Flair {
    public static final String KEY_SHOW = Cocktails.MODID + ":flair";
    private static final Map<UUID, Integer> ESTILO = new HashMap<>();
    private static final Map<UUID, Long> ESTILO_HASTA = new HashMap<>();
    private static final Map<UUID, Long> EN_SHOW = new HashMap<>();
    private static final int VIGENCIA = 1800;

    private Flair() {
    }

    public static void init() {
        Actions.on(Cocktails.MODID + ":flair_inicio", (p, d) -> inicio(p, d));
        Actions.on(Cocktails.MODID + ":flair_paso", (p, d) -> {
            CompoundTag t = new CompoundTag();
            t.putString("tipo", "paso");
            t.putInt("e", p.getId());
            t.putInt("i", Nbt.i(d, "i"));
            t.putBoolean("ok", Nbt.b(d, "ok"));
            cerca(p, t, false);
            if (!Nbt.b(d, "ok") && Nbt.b(d, "atrapa")) {
                caida(p);
            }
        });
        Actions.on(Cocktails.MODID + ":flair_fin", Flair::fin);
    }

    /** Se puede hacer con una botella de licor o con la coctelera en la mano. */
    public static boolean sirve(ItemStack st) {
        return st.getItem() instanceof BebidaItem b && b.licor.tipo == com.axeliscocktails.bebida.Licor.Tipo.LICOR
                || Plat.itemId(st.getItem()).equals(Cocktails.MODID + ":coctelera");
    }

    private static void inicio(ServerPlayer p, CompoundTag d) {
        if (!sirve(p.getMainHandItem())) {
            return;
        }
        EN_SHOW.put(p.getUUID(), p.level().getGameTime());
        CompoundTag t = new CompoundTag();
        t.putString("tipo", "inicio");
        t.putInt("e", p.getId());
        t.putString("rutina", Nbt.s(d, "rutina"));
        t.putFloat("cuenta", Nbt.f(d, "cuenta"));
        cerca(p, t, false);
        Plat.swing(p);
    }

    /** Se le cayó la botella: se rompe un trago y salpica. */
    private static void caida(ServerPlayer p) {
        ServerLevel l = (ServerLevel) p.level();
        l.playSound(null, p.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8F, 1.1F);
        l.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY() + 0.1, p.getZ(), 15, 0.3, 0.05, 0.3, 0.1);
        ItemStack st = p.getMainHandItem();
        if (st.getItem() instanceof BebidaItem && !p.getAbilities().instabuild) {
            int n = BebidaItem.tragos(st) - 1;
            if (n <= 0) {
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE));
            } else {
                BebidaItem.tragos(st, n);
            }
        }
    }

    private static void fin(ServerPlayer p, CompoundTag d) {
        Long ini = EN_SHOW.remove(p.getUUID());
        CompoundTag t = new CompoundTag();
        t.putString("tipo", "fin");
        t.putInt("e", p.getId());
        cerca(p, t, false);
        if (ini == null || Nbt.b(d, "cancelado")) {
            return;
        }
        float puntaje = Math.max(0, Math.min(1, Nbt.f(d, "puntaje")));
        int estrellas = Math.max(1, Math.min(5, Nbt.i(d, "estrellas")));
        int racha = Math.max(0, Math.min(40, Nbt.i(d, "racha")));
        int puntos = Math.round(puntaje * 100) + racha * 3;
        ESTILO.put(p.getUUID(), Math.round(puntaje * 100));
        ESTILO_HASTA.put(p.getUUID(), p.level().getGameTime() + VIGENCIA);
        Logros.flair(p, puntos);
        Logros.evento(p, "flair");
        ServerLevel l = (ServerLevel) p.level();
        if (estrellas >= 4) {
            l.playSound(null, p.blockPosition(), ModSounds.APLAUSOS.get(), SoundSource.PLAYERS, 1F, 1F);
            Efectos.lanzar(l, Cocktails.MODID + ":confeti", p.position().add(0, 2.2, 0));
        } else if (estrellas >= 3) {
            l.playSound(null, p.blockPosition(), ModSounds.APLAUSOS.get(), SoundSource.PLAYERS, 0.5F, 1.1F);
        }
        Plat.msg(p, Component.translatable("axelis_cocktails.flair.fin", puntos, Component.translatable("axelis_cocktails.flair.estilo." + estrellas)),
                true);
    }

    /** Le manda algo a los que están cerca (64 bloques). */
    private static void cerca(ServerPlayer p, CompoundTag t, boolean tambienEl) {
        var s = Plat.server(p);
        if (s == null) {
            return;
        }
        for (ServerPlayer o : s.getPlayerList().getPlayers()) {
            if ((o != p || tambienEl) && o.level() == p.level() && o.distanceToSqr(p) < 64 * 64) {
                PlayerStore.Sync.toPlayer(o, KEY_SHOW, t);
            }
        }
    }

    /** El estilo vigente (0..100) o 0. */
    public static int estilo(ServerPlayer p) {
        Long hasta = ESTILO_HASTA.get(p.getUUID());
        if (hasta == null || p.level().getGameTime() > hasta) {
            return 0;
        }
        return ESTILO.getOrDefault(p.getUUID(), 0);
    }

    /** Estrellas de más por el show (1 con buen estilo). */
    public static int bonoCalidad(ServerPlayer p) {
        return estilo(p) >= 70 ? 1 : 0;
    }

    /** Ya se usó el estilo en una bebida. */
    public static void usarEstilo(ServerPlayer p) {
        ESTILO.remove(p.getUUID());
        ESTILO_HASTA.remove(p.getUUID());
    }
}
