package com.casino.arcade;

import com.casino.data.CasinoStats;
import com.casino.game.PusherSim;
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

import java.util.UUID;

/**
 * Empuja-monedas. Clic = echar una moneda arcade: cae donde esté el carrito de arriba (va y viene solo, hay que atinarle al centro).
 * Las monedas y cápsulas que caen por el frente pagan boletos al último que jugó (si se fue, se guardan en la charola para el
 * siguiente). La mesa se simula igual en el servidor y en los clientes ({@link PusherSim}); cada 2 s se manda el estado completo.
 */
public class PusherBE extends ArcadeBE {
    /** Cada cuántos ticks el carrito va de un lado al otro y de regreso. */
    public static final int AIM_PERIOD = 56;
    public final PusherSim sim = new PusherSim();
    private boolean filled;
    private UUID last;
    private String lastName = "";
    private long lastAt;
    private int pending;
    private int sinceCapsule;
    /** Boletos ganados recientemente (para el letrero) y cuándo. */
    public int shownWin;
    public long shownAt;

    public PusherBE(BlockPos pos, BlockState state) {
        super(ArcadeReg.PUSHER_BE.get(), pos, state);
    }

    /** Dónde está el carrito (0 izquierda, 1 derecha) en el tick t de la mesa. */
    public static float aim(double t) {
        return (float) (0.5 + 0.5 * Math.sin(t * Math.PI * 2 / AIM_PERIOD));
    }

    public String lastName() {
        return lastName;
    }

    public int pending() {
        return pending;
    }

    public void insert(ServerPlayer p) {
        if (!Tokens.takeCoins(p, 1, worldPosition)) {
            return;
        }
        if (!filled) {
            fill();
        }
        if (!p.getUUID().equals(last) && pending > 0) {
            // lo que estaba en la charola es del que llega
            Tokens.giveTickets(p, pending);
            Plat.msg(p, Component.translatable("casino.pusher.tray", pending).withStyle(ChatFormatting.GREEN), true);
            CasinoStats.play(p, CasinoStats.PUSHER, 0, pending);
            pending = 0;
        }
        last = p.getUUID();
        lastName = p.getGameProfile().getName();
        lastAt = now();
        sim.drop(aim(sim.tick));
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
        sim.fill(38, worldPosition.asLong());
        for (int k = 0; k < 200; k++) {
            sim.step();
        }
        sim.addCapsule();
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
        PusherSim.Fall f = sim.step();
        if (f.any()) {
            int t = f.tickets();
            if (f.frontCoins + f.frontCapsules > 0) {
                level.playSound(null, worldPosition, ModSounds.COINS.get(), SoundSource.BLOCKS, 0.5F + 0.1F * Math.min(4, f.frontCoins), 1.2F);
            }
            if (f.sideCoins + f.sideCapsules > 0) {
                level.playSound(null, worldPosition, ModSounds.PLINKO_PEG.get(), SoundSource.BLOCKS, 0.3F, 0.8F);
            }
            if (t > 0) {
                ServerPlayer p = last == null ? null : level.getServer().getPlayerList().getPlayer(last);
                if (p != null && near(p, 10) && now() - lastAt < 60 * 20) {
                    Tokens.giveTickets(p, t);
                    CasinoStats.play(p, CasinoStats.PUSHER, 0, t);
                    if (f.frontCapsules > 0) {
                        level.playSound(null, worldPosition, ModSounds.WHEEL_WIN.get(), SoundSource.BLOCKS, 0.9F, 1.2F);
                        Plat.msg(p, Component.translatable("casino.pusher.capsule", t).withStyle(ChatFormatting.GOLD), true);
                    } else {
                        Plat.msg(p, Component.translatable("casino.pusher.won", t).withStyle(ChatFormatting.GREEN), true);
                    }
                } else {
                    pending += t;
                }
                shownWin = t;
                shownAt = now();
            }
            sync();
        } else if (sim.tick % 40 == 0) {
            sync();
        }
    }

    @Override
    public void clientTick() {
        sim.step();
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
        tag.putInt("Pending", pending);
        tag.putInt("SinceCap", sinceCapsule);
        tag.putInt("ShownWin", shownWin);
        tag.putLong("ShownAt", shownAt);
    }

    @Override
    protected void readData(CompoundTag tag) {
        sim.unpack(Nbt.ia(tag, "Sim"));
        filled = Nbt.b(tag, "Filled");
        last = Nbt.hasUuid(tag, "Last") ? Nbt.uuid(tag, "Last") : null;
        lastName = Nbt.s(tag, "LastName");
        lastAt = Nbt.l(tag, "LastAt");
        pending = Nbt.i(tag, "Pending");
        sinceCapsule = Nbt.i(tag, "SinceCap");
        shownWin = Nbt.i(tag, "ShownWin");
        shownAt = Nbt.l(tag, "ShownAt");
    }
}
