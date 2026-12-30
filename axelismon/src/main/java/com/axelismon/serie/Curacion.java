package com.axelismon.serie;

import com.axelismon.compat.CobblemonNiveles;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.SignBlockEntity;

/** Los letreros "HEAL PARTY" de Meridian Vale curan de verdad al equipo (en seis ciudades no hay máquina de curar). */
final class Curacion {
    private Curacion() {
    }

    static boolean letrero(ServerPlayer p, SignBlockEntity s) {
        StringBuilder t = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            t.append(s.getFrontText().getMessage(i, false).getString()).append(' ');
        }
        if (!t.toString().toUpperCase(java.util.Locale.ROOT).contains("HEAL PARTY") || !FabricLoader.getInstance().isModLoaded("cobblemon")) {
            return false;
        }
        boolean ok = CobblemonNiveles.curar(p);
        p.displayClientMessage(Component.literal(ok ? "¡Tu equipo quedó como nuevo!" : "No puedes curar en plena batalla.")
                .withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED), true);
        if (ok) {
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.MASTER, 1f, 1.3f);
        }
        return true;
    }
}
