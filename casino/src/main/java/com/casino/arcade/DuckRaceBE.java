package com.casino.arcade;

import com.casino.data.CasinoStats;
import com.casino.game.DuckRace;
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

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Carrera de patos: apuestas (25 s), carrera y resultados, una y otra vez. Pueden apostar varios jugadores a la vez. Si nadie apostó,
 * la ronda de apuestas vuelve a empezar (los patos esperan en la salida). La carrera sale de la semilla ({@link DuckRace}).
 */
public class DuckRaceBE extends ArcadeBE {
    public static final int BET = 0, RACE = 1, RESULT = 2;

    public static final class Bet {
        public final UUID who;
        public final String name;
        public final int duck;
        public int coins;

        Bet(UUID who, String name, int duck, int coins) {
            this.who = who;
            this.name = name;
            this.duck = duck;
            this.coins = coins;
        }
    }

    private int phase;
    private long phaseStart;
    private long seed;
    private int round;
    public final List<Bet> bets = new ArrayList<>();
    private DuckRace race;
    /** Últimos ganadores (para el letrero). */
    public int lastWinner = -1;
    /** Cuándo se apretó cada botón en este cliente (para animarlo). */
    public final long[] pressedAt = new long[DuckRace.N];

    public DuckRaceBE(BlockPos pos, BlockState state) {
        super(ArcadeReg.DUCKS_BE.get(), pos, state);
    }

    /** La pileta: centro del carril i (z), altura de su agua, y dónde están la salida y la meta (x). */
    public static float laneZ(int i) {
        return 0.38F - 0.13F * i;
    }

    public static float laneY(int i) {
        return 0.74F + 0.06F * i;
    }

    public static final float START = -1.25F, FINISH = 1.25F;
    private int seenPhase = -1;

    /** Dónde va el pato i (x) en este momento de la carrera. */
    public float duckX(int i, double secs) {
        return START + (float) Math.min(1.08, race().progress(i, secs)) * (FINISH - START);
    }

    @Override
    public void clientTick() {
        if (level == null) {
            return;
        }
        var r = level.getRandom();
        var pt = net.minecraft.core.particles.ParticleTypes.SPLASH;
        float t = phaseTime(0);
        if (phase == RACE) {
            double secs = t / 20.0;
            if (seenPhase != RACE) {
                // ¡arrancan! salpicadas en la salida
                for (int i = 0; i < DuckRace.N; i++) {
                    for (int k = 0; k < 6; k++) {
                        particle(pt, START + r.nextFloat() * 0.1F, laneY(i) + 0.02F, laneZ(i) + (r.nextFloat() - 0.5F) * 0.1F, 0, 0.08F, 0);
                    }
                }
            }
            if (level.getGameTime() % 2 == 0) {
                int i = r.nextInt(DuckRace.N);
                particle(pt, duckX(i, secs) - 0.07F, laneY(i) + 0.02F, laneZ(i) + (r.nextFloat() - 0.5F) * 0.06F, -0.02F, 0.05F, 0);
                if (race().spinning(i, secs)) {
                    particle(net.minecraft.core.particles.ParticleTypes.BUBBLE_POP, duckX(i, secs), laneY(i) + 0.03F, laneZ(i), 0, 0.02F, 0);
                }
            }
        } else if (phase == RESULT) {
            int w = race().winner();
            if (seenPhase != RESULT || (t < 60 && level.getGameTime() % 8 == 0)) {
                // fuegos artificiales sobre el ganador
                for (int k = 0; k < (seenPhase != RESULT ? 25 : 6); k++) {
                    particle(net.minecraft.core.particles.ParticleTypes.FIREWORK, FINISH - 0.1F + r.nextFloat() * 0.2F, laneY(w) + 0.25F + r.nextFloat() * 0.2F,
                            laneZ(w), (r.nextFloat() - 0.5F) * 0.12F, 0.04F + r.nextFloat() * 0.08F, (r.nextFloat() - 0.5F) * 0.12F);
                }
            }
        }
        seenPhase = phase;
    }

    @Override
    protected net.minecraft.world.phys.AABB renderBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(2.0, 0, 2.0).expandTowards(0, 2.2, 0);
    }

    /** Monedas apostadas (de todos) a cada pato. */
    public int[] totals() {
        int[] t = new int[DuckRace.N];
        for (Bet b : bets) {
            if (b.duck >= 0 && b.duck < DuckRace.N) {
                t[b.duck] += b.coins;
            }
        }
        return t;
    }

    public int phase() {
        return phase;
    }

    public float phaseTime(float pt) {
        return level == null ? 0 : level.getGameTime() + pt - phaseStart;
    }

    public int round() {
        return round;
    }

    public DuckRace race() {
        if (race == null || race.seed != seed) {
            race = DuckRace.of(seed);
        }
        return race;
    }

    /** Ticks que quedan para apostar. */
    public int betLeft() {
        return phase == BET ? (int) Math.max(0, phaseStart + DuckRace.BET_TICKS - now()) : 0;
    }

    /** Monedas que ya apostó este jugador en la ronda. */
    public int coinsOf(UUID id) {
        int c = 0;
        for (Bet b : bets) {
            if (b.who.equals(id)) {
                c += b.coins;
            }
        }
        return c;
    }

    public int coinsOn(UUID id, int duck) {
        for (Bet b : bets) {
            if (b.who.equals(id) && b.duck == duck) {
                return b.coins;
            }
        }
        return 0;
    }

    public void bet(ServerPlayer p, int duck, int coins) {
        if (duck < 0 || duck >= DuckRace.N || coins <= 0) {
            return;
        }
        if (phase != BET || betLeft() < 20) {
            Plat.msg(p, Component.translatable("casino.ducks.closed").withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        int already = coinsOf(p.getUUID());
        coins = Math.min(coins, DuckRace.MAX_COINS - already);
        if (coins <= 0) {
            Plat.msg(p, Component.translatable("casino.ducks.max", DuckRace.MAX_COINS).withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        if (!Tokens.takeCoins(p, coins, worldPosition)) {
            return;
        }
        Bet found = null;
        for (Bet b : bets) {
            if (b.who.equals(p.getUUID()) && b.duck == duck) {
                found = b;
            }
        }
        if (found != null) {
            found.coins += coins;
        } else {
            bets.add(new Bet(p.getUUID(), p.getGameProfile().getName(), duck, coins));
        }
        Tokens.record(p, CasinoStats.DUCKS, coins, 0);
        level.playSound(null, worldPosition, ModSounds.GALLERY_QUACK.get(), SoundSource.BLOCKS, 0.6F, 1.3F);
        Plat.msg(p, Component.translatable("casino.ducks.bet_ok", coins, Component.translatable("casino.ducks.name." + race().name[duck]),
                race().mult[duck]).withStyle(ChatFormatting.GREEN), true);
        sync();
    }

    /** Para probar: faltan 2.5 s para que cierren las apuestas (se ve la cuenta regresiva). */
    public void debugCountdown() {
        if (phase == BET) {
            phaseStart = now() - (DuckRace.BET_TICKS - 50);
            sync();
        }
    }

    /** Para probar (y para el dueño): cierra las apuestas y arranca la carrera ya. */
    public void debugStart() {
        if (phase == BET) {
            level.playSound(null, worldPosition, ModSounds.RACE_BUGLE.get(), SoundSource.BLOCKS, 0.8F, 1.3F);
            setPhase(RACE);
        }
    }

    private void setPhase(int ph) {
        phase = ph;
        phaseStart = now();
        sync();
    }

    @Override
    public void serverTick() {
        if (level == null) {
            return;
        }
        if (seed == 0) {
            seed = level.getRandom().nextLong() | 1;
            setPhase(BET);
            return;
        }
        long t = now() - phaseStart;
        switch (phase) {
            case BET -> {
                if (t >= DuckRace.BET_TICKS) {
                    if (bets.isEmpty()) {
                        setPhase(BET);   // nadie apostó: otra vuelta de apuestas con los mismos patos
                    } else {
                        level.playSound(null, worldPosition, ModSounds.RACE_BUGLE.get(), SoundSource.BLOCKS, 0.8F, 1.3F);
                        setPhase(RACE);
                    }
                } else if (t % 100 == 0) {
                    sync();
                }
                long left = DuckRace.BET_TICKS - t;
                if (!bets.isEmpty() && left > 0 && left <= 60 && left % 20 == 0) {
                    // 3, 2, 1...
                    level.playSound(null, worldPosition.above(), ModSounds.SLOT_STOP.get(), SoundSource.BLOCKS, 0.7F, left == 20 ? 1.6F : 1.1F);
                }
            }
            case RACE -> {
                if (t % 30 == 10) {
                    level.playSound(null, worldPosition.above(), ModSounds.GALLERY_QUACK.get(), SoundSource.BLOCKS, 0.35F,
                            0.9F + level.getRandom().nextFloat() * 0.6F);
                }
                if (t == 2) {
                    level.playSound(null, worldPosition.above(), ModSounds.RACE_GATE.get(), SoundSource.BLOCKS, 0.8F, 1.2F);
                }
                if (t >= race().raceTicks()) {
                    pay();
                    level.playSound(null, worldPosition.above(), ModSounds.RACE_CROWD.get(), SoundSource.BLOCKS, 0.9F, 1.1F);
                    setPhase(RESULT);
                }
            }
            default -> {
                if (t >= DuckRace.RESULT_TICKS) {
                    bets.clear();
                    seed = level.getRandom().nextLong() | 1;
                    round++;
                    setPhase(BET);
                }
            }
        }
    }

    private void pay() {
        DuckRace r = race();
        int w = r.winner();
        lastWinner = w;
        boolean anyWin = false;
        for (Bet b : bets) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(b.who);
            int pay = r.payout(b.duck, b.coins);
            if (p == null) {
                continue;
            }
            if (pay > 0) {
                anyWin = true;
                Tokens.giveTickets(p, pay);
                CasinoStats.play(p, CasinoStats.DUCKS, 0, pay);
                Plat.msg(p, Component.translatable("casino.ducks.won", pay, Component.translatable("casino.ducks.name." + r.name[w]))
                        .withStyle(ChatFormatting.GOLD), false);
            } else {
                Plat.msg(p, Component.translatable("casino.ducks.lost", Component.translatable("casino.ducks.name." + r.name[w]))
                        .withStyle(ChatFormatting.GRAY), true);
            }
        }
        level.playSound(null, worldPosition, anyWin ? ModSounds.WHEEL_WIN.get() : ModSounds.GALLERY_DING.get(), SoundSource.BLOCKS, 0.9F, 1.1F);
    }

    @Override
    protected void writeData(CompoundTag tag) {
        tag.putInt("Phase", phase);
        tag.putLong("PhaseStart", phaseStart);
        tag.putLong("Seed", seed);
        tag.putInt("Round", round);
        tag.putInt("LastWinner", lastWinner);
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (Bet b : bets) {
            CompoundTag c = new CompoundTag();
            Nbt.putUuid(c, "Who", b.who);
            c.putString("Name", b.name);
            c.putInt("Duck", b.duck);
            c.putInt("Coins", b.coins);
            l.add(c);
        }
        tag.put("Bets", l);
    }

    @Override
    protected void readData(CompoundTag tag) {
        phase = Nbt.i(tag, "Phase");
        phaseStart = Nbt.l(tag, "PhaseStart");
        seed = Nbt.l(tag, "Seed");
        round = Nbt.i(tag, "Round");
        lastWinner = Nbt.has(tag, "LastWinner") ? Nbt.i(tag, "LastWinner") : -1;
        bets.clear();
        net.minecraft.nbt.ListTag l = Nbt.list(tag, "Bets");
        for (int i = 0; i < l.size(); i++) {
            CompoundTag c = Nbt.at(l, i);
            if (Nbt.hasUuid(c, "Who")) {
                bets.add(new Bet(Nbt.uuid(c, "Who"), Nbt.s(c, "Name"), Nbt.i(c, "Duck"), Nbt.i(c, "Coins")));
            }
        }
    }
}
