package com.axeliscocktails.borrachera;

import com.axeliscocktails.Cocktails;
import com.axeliscocktails.registry.ModSounds;
import com.axeliscore.anim.mc.PosesJugador;
import com.axeliscore.fx.Efectos;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Plat;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** ¡Salud! Dos jugadores con bebida chocan las copas: los dos levantan el brazo, suena el cristal y les da suerte y un poco de vida. */
public final class Brindis {
    private static final Map<UUID, Long> ULTIMO = new HashMap<>();

    private Brindis() {
    }

    public static void brindar(ServerPlayer a, ServerPlayer b) {
        long ahora = a.level().getGameTime();
        if (ahora - ULTIMO.getOrDefault(a.getUUID(), -999L) < 60 || a.distanceTo(b) > 4) {
            return;
        }
        ULTIMO.put(a.getUUID(), ahora);
        ULTIMO.put(b.getUUID(), ahora);
        var anim = Ids.rl(Cocktails.MODID, "animations/jugador.animation.json");
        PosesJugador.tocar(a, anim, "brindis");
        PosesJugador.tocar(b, anim, "brindis");
        Vec3 medio = a.getEyePosition().add(b.getEyePosition()).scale(0.5).add(0, -0.1, 0);
        a.level().playSound(null, medio.x, medio.y, medio.z, ModSounds.BRINDIS.get(), SoundSource.PLAYERS, 1F, 0.95F + a.getRandom().nextFloat() * 0.1F);
        Efectos.lanzar((net.minecraft.server.level.ServerLevel) a.level(), Cocktails.MODID + ":brindis", medio);
        for (ServerPlayer p : new ServerPlayer[] {a, b}) {
            p.addEffect(new MobEffectInstance(MobEffects.LUCK, 1200, 0));
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
            Plat.msg(p, Component.translatable("axelis_cocktails.brindis", (p == a ? b : a).getDisplayName()), true);
        }
        com.axeliscocktails.Logros.evento(a, "brindis");
        com.axeliscocktails.Logros.evento(b, "brindis");
    }
}
