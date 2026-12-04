package com.casino.arcade;

import com.casino.data.CasinoStats;
import com.casino.game.Prize;
import com.casino.game.PusherSim;
import com.casino.net.CasinoNet;
import com.casino.net.WheelWinPacket;
import com.casino.plat.Nbt;
import com.casino.plat.Plat;
import com.casino.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.UUID;

/**
 * Empuja-monedas de dos pisos ({@link PusherSim}). Clic = echar una moneda arcade: baja por el péndulo y cae al piso de arriba; si cae
 * justo en el centro entra a la copa de BONUS y la pantalla gira (puede llover monedas o salir una cápsula). Las monedas que caen por
 * el frente son tuyas (te regresan como monedas arcade) y las cápsulas dan boletos. Si el último que jugó se fue, lo ganado se guarda
 * en la charola para el siguiente. La mesa se simula igual en el servidor y en los clientes; cada 2 s se manda el estado completo.
 */
public class PusherBE extends ArcadeBE {
    /** Cuánto gira la pantalla del BONUS antes de dar el premio. */
    public static final int REEL_TICKS = 46;
    public final PusherSim sim = new PusherSim();
    private boolean filled;
    private UUID last;
    private String lastName = "";
    private long lastAt;
    private int pendingCoins, pendingTickets;
    private int sinceCapsule;
    /** BONUS: cuándo empezó a girar la pantalla, qué salió (ver {@link PusherSim#bonusRoll}) y cuántos más esperan su turno. */
    public long reelAt = -999;
    public int reelResult;
    private int queued;
    private boolean reelPaid = true;
    /** Lo ganado recientemente (monedas) para el letrero, y cuándo. */
    public int shownWin;
    public long shownAt = -999;

    public PusherBE(BlockPos pos, BlockState state) {
        super(ArcadeReg.PUSHER_BE.get(), pos, state);
    }

    public String lastName() {
        return lastName;
    }

    public int pending() {
        return pendingCoins;
    }

    public void insert(ServerPlayer p) {
        if (sim.fn >= PusherSim.FX_MAX - 4 || sim.n >= PusherSim.MAX - 10) {
            return;   // demasiadas monedas en el aire: espera un segundo
        }
        if (!Tokens.takeCoins(p, 1, worldPosition)) {
            return;
        }
        if (!filled) {
            fill();
        }
        if (!p.getUUID().equals(last) && (pendingCoins > 0 || pendingTickets > 0)) {
            // lo que estaba en la charola es del que llega
            Tokens.giveCoins(p, pendingCoins);
            Tokens.giveTickets(p, pendingTickets);
            Plat.msg(p, Component.translatable("casino.pusher.tray", pendingCoins).withStyle(ChatFormatting.GREEN), true);
            CasinoStats.play(p, CasinoStats.PUSHER, 0, pendingCoins * Tokens.COIN_VALUE + pendingTickets);
            pendingCoins = 0;
            pendingTickets = 0;
        }
        last = p.getUUID();
        lastName = p.getGameProfile().getName();
        lastAt = now();
        sim.insert();
        Tokens.record(p, CasinoStats.PUSHER, 1, 0);
        if (++sinceCapsule >= PusherSim.CAPSULE_EVERY && sim.capsules() < 2) {
            sim.addCapsule();
            sinceCapsule = 0;
        }
        level.playSound(null, worldPosition.above(), ModSounds.PLINKO_DROP.get(), SoundSource.BLOCKS, 0.5F, 1.8F);
        sync();
    }

    private void fill() {
        filled = true;
        sim.fill(worldPosition.asLong());
        for (int k = 0; k < 300; k++) {
            sim.step();
        }
        sim.addCapsule();
    }

    private ServerPlayer player() {
        ServerPlayer p = last == null ? null : level.getServer().getPlayerList().getPlayer(last);
        return p != null && near(p, 10) && now() - lastAt < 60 * 20 ? p : null;
    }

    /** Para probar: la próxima moneda entra directo al BONUS. */
    public void debugBonus(int result) {
        reelAt = now();
        reelResult = result;
        reelPaid = false;
        level.playSound(null, worldPosition.above(), ModSounds.SLOT_LEVER.get(), SoundSource.BLOCKS, 0.8F, 1.2F);
        sync();
    }

    @Override
    public void serverTick() {
        if (level == null) {
            return;
        }
        if (!filled) {
            fill();
            sync();
        }
        boolean changed = false;
        PusherSim.Fall f = sim.step();
        if (f.bonus > 0) {
            queued += f.bonus;
        }
        // la pantalla del BONUS: gira, se detiene y da el premio; si hay otro esperando, vuelve a girar
        if (!reelPaid && now() - reelAt >= REEL_TICKS) {
            reelPaid = true;
            if (reelResult > 0) {
                sim.rain(reelResult);
                level.playSound(null, worldPosition.above(), reelResult >= 15 ? ModSounds.WHEEL_JACKPOT.get() : ModSounds.WHEEL_WIN.get(),
                        SoundSource.BLOCKS, 1.0F, reelResult >= 15 ? 1.0F : 1.3F);
                ServerPlayer p = player();
                if (p != null && reelResult >= 15) {
                    CasinoNet.sendTo(p, new WheelWinPacket(new Prize(Component.translatable("casino.pusher.jackpot"), List.of(), 0, -1, true)));
                }
            } else if (reelResult < 0) {
                sim.addCapsule();
                level.playSound(null, worldPosition.above(), ModSounds.PRIZE_SET.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            } else {
                level.playSound(null, worldPosition.above(), ModSounds.GALLERY_BUZZ.get(), SoundSource.BLOCKS, 0.5F, 1.0F);
            }
            changed = true;
        }
        if (reelPaid && queued > 0 && now() - reelAt >= REEL_TICKS + 20) {
            queued--;
            debugBonus(PusherSim.bonusRoll(level.getRandom().nextFloat()));
        }
        if (f.paid()) {
            int coins = f.win, tickets = f.winCaps * PusherSim.CAPSULE_TICKETS;
            level.playSound(null, worldPosition, ModSounds.COINS.get(), SoundSource.BLOCKS, 0.5F + 0.1F * Math.min(4, coins), 1.2F);
            ServerPlayer p = player();
            if (p != null) {
                Tokens.giveCoins(p, coins);
                Tokens.giveTickets(p, tickets);
                CasinoStats.play(p, CasinoStats.PUSHER, 0, coins * Tokens.COIN_VALUE + tickets);
                if (f.winCaps > 0) {
                    level.playSound(null, worldPosition, ModSounds.WHEEL_WIN.get(), SoundSource.BLOCKS, 0.9F, 1.2F);
                    Plat.msg(p, Component.translatable("casino.pusher.capsule", tickets).withStyle(ChatFormatting.GOLD), true);
                } else {
                    Plat.msg(p, Component.translatable("casino.pusher.won", coins).withStyle(ChatFormatting.GREEN), true);
                }
            } else {
                pendingCoins += coins;
                pendingTickets += tickets;
            }
            shownWin = coins;
            shownAt = now();
            changed = true;
        }
        if (f.lost > 0) {
            level.playSound(null, worldPosition, ModSounds.PLINKO_PEG.get(), SoundSource.BLOCKS, 0.25F, 0.7F);
        }
        if (changed || sim.tick % 40 == 0) {
            sync();
        }
    }

    @Override
    public void clientTick() {
        PusherSim.Fall f = sim.step();
        if (level != null) {
            var r = level.getRandom();
            // destellos en la charola cuando caen monedas ganadas
            for (int k = 0; k < Math.min(3, f.win + f.winCaps); k++) {
                particle(net.minecraft.core.particles.ParticleTypes.END_ROD, (r.nextFloat() - 0.5F) * 0.5F, PusherSim.TRAY_Y + 0.1F, PusherSim.TRAY_Z,
                        0, 0.02F + r.nextFloat() * 0.02F, 0.01F);
            }
            // el BONUS se detuvo con premio: fuegos artificiales arriba
            long since = level.getGameTime() - reelAt;
            if (reelResult != 0 && since >= REEL_TICKS && since < REEL_TICKS + (reelResult >= 15 ? 60 : 20) && since % 4 == 0) {
                for (int k = 0; k < (reelResult >= 15 ? 6 : 3); k++) {
                    particle(net.minecraft.core.particles.ParticleTypes.FIREWORK, (r.nextFloat() - 0.5F) * 0.6F, 1.65F, 0.2F,
                            (r.nextFloat() - 0.5F) * 0.08F, 0.05F + r.nextFloat() * 0.06F, 0.06F);
                }
            }
        }
        if (level != null && (f.lands > 0 || f.drops > 0)) {
            // el "clinc" de las monedas que caen, solo para quien está cerca
            level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5, ModSounds.CHIP.get(),
                    SoundSource.BLOCKS, 0.18F + 0.05F * Math.min(4, f.lands + f.drops), 1.6F + level.getRandom().nextFloat() * 0.4F, false);
        }
    }

    @Override
    protected void writeData(CompoundTag tag) {
        tag.putIntArray("Sim", sim.pack());
        tag.putBoolean("Filled", filled);
        if (last != null) {
            Nbt.putUuid(tag, "Last", last);
        }
        tag.putString("LastName", lastName);
        tag.putLong("LastAt", lastAt);
        tag.putInt("PendingC", pendingCoins);
        tag.putInt("PendingT", pendingTickets);
        tag.putInt("SinceCap", sinceCapsule);
        tag.putInt("ShownWin", shownWin);
        tag.putLong("ShownAt", shownAt);
        tag.putLong("ReelAt", reelAt);
        tag.putInt("Reel", reelResult);
        tag.putBoolean("ReelPaid", reelPaid);
        tag.putInt("Queued", queued);
    }

    @Override
    protected void readData(CompoundTag tag) {
        sim.unpack(Nbt.ia(tag, "Sim"));
        filled = Nbt.b(tag, "Filled") && sim.n > 0;
        last = Nbt.hasUuid(tag, "Last") ? Nbt.uuid(tag, "Last") : null;
        lastName = Nbt.s(tag, "LastName");
        lastAt = Nbt.l(tag, "LastAt");
        pendingCoins = Nbt.i(tag, "PendingC");
        pendingTickets = Nbt.i(tag, "PendingT");
        sinceCapsule = Nbt.i(tag, "SinceCap");
        shownWin = Nbt.i(tag, "ShownWin");
        shownAt = Nbt.has(tag, "ShownAt") ? Nbt.l(tag, "ShownAt") : -999;
        reelAt = Nbt.has(tag, "ReelAt") ? Nbt.l(tag, "ReelAt") : -999;
        reelResult = Nbt.i(tag, "Reel");
        reelPaid = !Nbt.has(tag, "ReelPaid") || Nbt.b(tag, "ReelPaid");
        queued = Nbt.i(tag, "Queued");
    }
}
