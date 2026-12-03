package com.casino.arcade;

import com.casino.block.Cashier;
import com.casino.data.CasinoStats;
import com.casino.plat.Plat;
import com.casino.registry.ModItems;
import com.casino.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * Monedas arcade y boletos de la sala recreativa: cobrar monedas, pagar boletos y anotar la jugada (en fichas: 1 moneda = 5 fichas,
 * 1 boleto = 1 ficha) para la tarjeta de socio, los récords y la suerte del cóctel.
 */
public final class Tokens {
    public static final int COIN_VALUE = com.casino.game.Exchange.VALUE[com.casino.game.Exchange.COINS];

    private Tokens() {
    }

    public static int coins(ServerPlayer p) {
        return Cashier.count(p, ModItems.ARCADE_COIN.get());
    }

    /** Cobra monedas; si no le alcanzan, avisa (con sonido) y no cobra nada. */
    public static boolean takeCoins(ServerPlayer p, int n, BlockPos at) {
        if (n <= 0) {
            return true;
        }
        if (!p.isCreative() && coins(p) < n) {
            Plat.msg(p, Component.translatable("casino.arcade.no_coins", n).withStyle(ChatFormatting.RED), true);
            p.level().playSound(null, at, ModSounds.DENIED.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
            return false;
        }
        if (!p.isCreative()) {
            int left = n;
            for (ItemStack s : Plat.mainItems(p.getInventory())) {
                if (left > 0 && s.is(ModItems.ARCADE_COIN.get())) {
                    int t = Math.min(left, s.getCount());
                    s.shrink(t);
                    left -= t;
                }
            }
        }
        p.level().playSound(null, at, ModSounds.CHIP.get(), SoundSource.BLOCKS, 0.5F, 1.6F);
        return true;
    }

    /** Da boletos (lo que no quepa cae a sus pies). */
    public static void giveTickets(ServerPlayer p, int n) {
        int left = n;
        while (left > 0) {
            int c = Math.min(left, 64);
            ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(ModItems.ARCADE_TICKET.get(), c));
            left -= c;
        }
    }

    /** Devuelve monedas arcade (lo que no quepa cae a sus pies). */
    public static void giveCoins(ServerPlayer p, int n) {
        int left = n;
        while (left > 0) {
            int c = Math.min(left, 64);
            ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(ModItems.ARCADE_COIN.get(), c));
            left -= c;
        }
    }

    /** Anota una jugada: lo que costó (en monedas) y lo que pagó (en boletos). */
    public static void record(ServerPlayer p, int game, int coinsSpent, int ticketsWon) {
        CasinoStats.play(p, game, (long) coinsSpent * COIN_VALUE, ticketsWon);
    }
}
