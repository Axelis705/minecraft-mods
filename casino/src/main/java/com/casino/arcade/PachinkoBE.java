package com.casino.arcade;

import com.casino.data.CasinoStats;
import com.casino.game.PachinkoBoard;
import com.casino.game.Prize;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pachinko. Se compran bolitas con monedas arcade (se guardan a nombre de cada jugador en la máquina) y se lanzan con la perilla. Las
 * bolitas en el aire se guardan con su semilla y su fuerza: los clientes calculan el mismo recorrido ({@link PachinkoBoard}) y lo
 * dibujan. Al caer en una bolsa se pagan los boletos; tres iguales en la pantalla = fiebre.
 */
public class PachinkoBE extends ArcadeBE {
    /** Lo más rápido que se lanza (ticks entre bolitas) y cuántas puede haber en el aire. */
    public static final int FIRE_EVERY = 7;
    public static final int MAX_AIR = 14;

    public static final class Ball {
        public final long seed;
        public final float power;
        public final boolean fever;
        public final long start;
        public final UUID owner;
        PachinkoBoard.Path path;

        Ball(long seed, float power, boolean fever, long start, UUID owner) {
            this.seed = seed;
            this.power = power;
            this.fever = fever;
            this.start = start;
            this.owner = owner;
        }

        public PachinkoBoard.Path path() {
            if (path == null) {
                path = PachinkoBoard.simulate(seed, power, fever);
            }
            return path;
        }
    }

    public final List<Ball> balls = new ArrayList<>();
    private final Map<UUID, Integer> credits = new HashMap<>();
    private UUID shooter;
    private String shooterName = "";
    private long lastShot;
    public int feverLeft;
    /** Lo que muestra la pantalla: los últimos tres números y cuándo empezaron a girar. */
    public int[] reels = {7, 7, 7};
    public long reelsAt = -999;
    public boolean reelsJackpot;
    /** Fuerza de la perilla del que juega (para dibujarla). */
    public float knob = 0.5F;

    public PachinkoBE(BlockPos pos, BlockState state) {
        super(ArcadeReg.PACHINKO_BE.get(), pos, state);
    }

    public int credits(UUID id) {
        return credits.getOrDefault(id, 0);
    }

    public String shooterName() {
        return shooterName;
    }

    /** ¿Alguien más está jugando ahora mismo? */
    public boolean busyFor(UUID id) {
        return shooter != null && !shooter.equals(id) && now() - lastShot < 100;
    }

    public void buy(ServerPlayer p, int coins) {
        coins = Math.max(1, Math.min(64, coins));
        if (!Tokens.takeCoins(p, coins, worldPosition)) {
            return;
        }
        credits.merge(p.getUUID(), coins * PachinkoBoard.BALLS_PER_COIN, Integer::sum);
        Tokens.record(p, CasinoStats.PACHINKO, coins, 0);
        level.playSound(null, worldPosition, ModSounds.PLINKO_DROP.get(), SoundSource.BLOCKS, 0.7F, 1.4F);
        sync();
    }

    public void fire(ServerPlayer p, float power) {
        UUID id = p.getUUID();
        if (busyFor(id)) {
            Plat.msg(p, Component.translatable("casino.pachinko.busy", shooterName).withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        int c = credits(id);
        if (c <= 0 || now() - lastShot < FIRE_EVERY || balls.size() >= MAX_AIR) {
            return;
        }
        credits.put(id, c - 1);
        shooter = id;
        shooterName = p.getGameProfile().getName();
        lastShot = now();
        knob = Math.max(0, Math.min(1, power));
        boolean fever = feverLeft > 0;
        if (fever) {
            feverLeft--;
        }
        balls.add(new Ball(level.getRandom().nextLong(), knob, fever, now(), id));
        level.playSound(null, worldPosition, ModSounds.PLINKO_PEG.get(), SoundSource.BLOCKS, 0.4F, 1.8F);
        sync();
    }

    /** Para probar: la pantalla saca tres sietes y empieza la fiebre. */
    public void debugFever() {
        reels = new int[]{7, 7, 7};
        reelsAt = now();
        reelsJackpot = true;
        feverLeft = PachinkoBoard.FEVER_BALLS;
        sync();
    }

    @Override
    public void serverTick() {
        if (level == null || balls.isEmpty()) {
            return;
        }
        boolean changed = false;
        for (int i = balls.size() - 1; i >= 0; i--) {
            Ball b = balls.get(i);
            PachinkoBoard.Path path = b.path();
            if (now() - b.start < path.ticks) {
                continue;
            }
            balls.remove(i);
            changed = true;
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(b.owner);
            int pay = path.tickets();
            if (path.pocket == PachinkoBoard.START) {
                reels = path.reels.clone();
                reelsAt = now();
                reelsJackpot = path.jackpot();
                level.playSound(null, worldPosition.above(), ModSounds.SLOT_LEVER.get(), SoundSource.BLOCKS, 0.5F, 1.5F);
            }
            if (path.pocket != PachinkoBoard.OUT) {
                level.playSound(null, worldPosition.above(), ModSounds.SLOT_STOP.get(), SoundSource.BLOCKS, 0.5F, 1.4F + 0.15F * path.pocket);
            }
            if (path.jackpot()) {
                feverLeft = PachinkoBoard.FEVER_BALLS;
                level.playSound(null, worldPosition, ModSounds.WHEEL_JACKPOT.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                if (p != null) {
                    CasinoNet.sendTo(p, new WheelWinPacket(new Prize(Component.translatable("casino.pachinko.fever_title"), List.of(), 0, -1, true)));
                    Plat.msg(p, Component.translatable("casino.pachinko.fever", PachinkoBoard.JACKPOT_TICKETS, PachinkoBoard.FEVER_BALLS)
                            .withStyle(ChatFormatting.LIGHT_PURPLE), false);
                }
            }
            if (pay > 0 && p != null) {
                Tokens.giveTickets(p, pay);
                CasinoStats.play(p, CasinoStats.PACHINKO, 0, pay);
            }
        }
        if (changed) {
            sync();
        }
    }

    @Override
    public void clientTick() {
        // el "clac" de los clavos, solo para quien está cerca
        if (level != null && !balls.isEmpty() && level.getGameTime() % 4 == 0) {
            level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 1.2, worldPosition.getZ() + 0.5, ModSounds.PLINKO_PEG.get(),
                    SoundSource.BLOCKS, 0.12F + 0.03F * Math.min(5, balls.size()), 1.5F + level.getRandom().nextFloat() * 0.6F, false);
        }
    }

    @Override
    protected void writeData(CompoundTag tag) {
        int[] a = new int[balls.size() * 10];
        for (int i = 0; i < balls.size(); i++) {
            Ball b = balls.get(i);
            int o = i * 10;
            a[o] = (int) (b.seed >>> 32);
            a[o + 1] = (int) b.seed;
            a[o + 2] = Math.round(b.power * 10000);
            a[o + 3] = b.fever ? 1 : 0;
            a[o + 4] = (int) (b.start >>> 32);
            a[o + 5] = (int) b.start;
            a[o + 6] = (int) (b.owner.getMostSignificantBits() >>> 32);
            a[o + 7] = (int) b.owner.getMostSignificantBits();
            a[o + 8] = (int) (b.owner.getLeastSignificantBits() >>> 32);
            a[o + 9] = (int) b.owner.getLeastSignificantBits();
        }
        tag.putIntArray("Balls", a);
        int[] c = new int[credits.size() * 5];
        int k = 0;
        for (Map.Entry<UUID, Integer> e : credits.entrySet()) {
            UUID u = e.getKey();
            c[k++] = (int) (u.getMostSignificantBits() >>> 32);
            c[k++] = (int) u.getMostSignificantBits();
            c[k++] = (int) (u.getLeastSignificantBits() >>> 32);
            c[k++] = (int) u.getLeastSignificantBits();
            c[k++] = e.getValue();
        }
        tag.putIntArray("Credits", c);
        if (shooter != null) {
            Nbt.putUuid(tag, "Shooter", shooter);
        }
        tag.putString("ShooterName", shooterName);
        tag.putLong("LastShot", lastShot);
        tag.putInt("Fever", feverLeft);
        tag.putIntArray("Reels", reels);
        tag.putLong("ReelsAt", reelsAt);
        tag.putBoolean("ReelsJp", reelsJackpot);
        tag.putFloat("Knob", knob);
    }

    private static long l2(int hi, int lo) {
        return ((long) hi << 32) | (lo & 0xFFFFFFFFL);
    }

    @Override
    protected void readData(CompoundTag tag) {
        int[] a = Nbt.ia(tag, "Balls");
        List<Ball> old = new ArrayList<>(balls);
        balls.clear();
        for (int o = 0; o + 9 < a.length; o += 10) {
            long seed = l2(a[o], a[o + 1]);
            long start = l2(a[o + 4], a[o + 5]);
            Ball b = new Ball(seed, a[o + 2] / 10000F, a[o + 3] != 0, start, new UUID(l2(a[o + 6], a[o + 7]), l2(a[o + 8], a[o + 9])));
            for (Ball ob : old) {
                if (ob.seed == seed && ob.start == start) {
                    b.path = ob.path;   // no recalcular el recorrido
                }
            }
            balls.add(b);
        }
        credits.clear();
        int[] c = Nbt.ia(tag, "Credits");
        for (int o = 0; o + 4 < c.length; o += 5) {
            credits.put(new UUID(l2(c[o], c[o + 1]), l2(c[o + 2], c[o + 3])), c[o + 4]);
        }
        shooter = Nbt.hasUuid(tag, "Shooter") ? Nbt.uuid(tag, "Shooter") : null;
        shooterName = Nbt.s(tag, "ShooterName");
        lastShot = Nbt.l(tag, "LastShot");
        feverLeft = Nbt.i(tag, "Fever");
        int[] r = Nbt.ia(tag, "Reels");
        if (r.length == 3) {
            reels = r;
        }
        reelsAt = Nbt.has(tag, "ReelsAt") ? Nbt.l(tag, "ReelsAt") : -999;
        reelsJackpot = Nbt.b(tag, "ReelsJp");
        knob = Nbt.has(tag, "Knob") ? Nbt.f(tag, "Knob") : 0.5F;
    }
}
