package com.casino.arcade;

import com.casino.data.CasinoStats;
import com.casino.game.Prize;
import com.casino.game.SkeePhysics;
import com.casino.net.CasinoNet;
import com.casino.net.WheelWinPacket;
import com.casino.plat.Nbt;
import com.casino.plat.Plat;
import com.casino.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.UUID;

/**
 * Skee-Ball (sala recreativa): 1 moneda = 9 bolas. Jalas el ratón hacia atrás (como resortera) y lo sueltas: tu personaje rueda la bola
 * por la pista, salta la rampita y cae en los aros (10 a 50, y 100 en las esquinas). Al final, los puntos se cambian por boletos; se
 * guarda el récord. El recorrido de cada bola sale de {@link SkeePhysics}: todos ven la misma.
 */
public class SkeeBE extends ArcadeBE implements Seat {
    public static final int IDLE = 0, PLAY = 1;
    /** Bolas que se recuerdan (las que pueden seguir rodando). */
    public static final int KEEP = 6;
    public static final int F_DONE = 1;
    /** La charola de las bolas (al frente de la pista). */
    public static final float TRAY_Z = 0.40F;

    private int phase;
    private long startAt;
    private UUID owner;
    private String ownerName = "";
    public int score, rolled, last100;
    public int record;
    public String recordName = "";
    public int lastScore = -1;
    public String lastName = "";
    public long lastEnd = -999;
    /** Tick (del juego) de la última bola rodada. */
    public int lastRoll = -999;
    /** Puntería (-1 a 1) y qué tanto jala hacia atrás (0 a 1) el que juega. */
    public float aim, pull;
    public final int[] rAim = new int[KEEP], rPow = new int[KEEP], rSeed = new int[KEEP], rAt = new int[KEEP], rFlags = new int[KEEP];
    public int rn;
    private final SkeePhysics.Path[] paths = new SkeePhysics.Path[KEEP];
    private final long[] pathKey = new long[KEEP];

    public SkeeBE(BlockPos pos, BlockState state) {
        super(ArcadeReg.SKEE_BE.get(), pos, state);
    }

    public int phase() {
        return phase;
    }

    public UUID owner() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    public boolean isOwner(UUID id) {
        return owner != null && owner.equals(id);
    }

    public float gameTime(float pt) {
        return level == null ? 0 : level.getGameTime() + pt - startAt;
    }

    public int gameTick() {
        return (int) (now() - startAt);
    }

    public int ballsLeft() {
        return phase == PLAY ? SkeePhysics.BALLS - rolled : 0;
    }

    public SkeePhysics.Path path(int i) {
        long key = ((long) rSeed[i] << 32) ^ (rAim[i] * 7919L) ^ rPow[i];
        if (paths[i] == null || pathKey[i] != key) {
            paths[i] = SkeePhysics.simulate(rAim[i] / 1000F, rPow[i] / 1000F, rSeed[i]);
            pathKey[i] = key;
        }
        return paths[i];
    }

    // ------------------------------------------------------------------ jugar

    public void start(ServerPlayer p) {
        if (phase == PLAY && isOwner(p.getUUID())) {
            return;
        }
        if (phase == PLAY) {
            Plat.msg(p, Component.translatable("casino.skee.busy", ownerName).withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        if (!Tokens.takeCoins(p, 1, worldPosition)) {
            return;
        }
        owner = p.getUUID();
        ownerName = p.getGameProfile().getName();
        phase = PLAY;
        startAt = now();
        score = rolled = last100 = 0;
        lastRoll = -999;
        aim = pull = 0;
        rn = 0;
        // las 9 bolas bajan a la charola
        level.playSound(null, worldPosition, ModSounds.PLINKO_DROP.get(), SoundSource.BLOCKS, 0.8F, 0.6F);
        sync();
    }

    private static int[] decode(int value) {
        return new int[]{Math.max(0, Math.min(2000, value / 1001)) - 1000, Math.max(0, Math.min(1000, value % 1001))};
    }

    /** Lo que marca el que juega: puntería y cuánto jala (para que los demás vean su brazo). */
    public void input(ServerPlayer p, int value) {
        if (phase != PLAY || !isOwner(p.getUUID())) {
            return;
        }
        int[] d = decode(value);
        float a = d[0] / 1000F, c = d[1] / 1000F;
        if (Math.abs(a - aim) > 0.01F || Math.abs(c - pull) > 0.01F) {
            aim = a;
            pull = c;
            sync();
        }
    }

    /** Rodar una bola: value = puntería (0 a 2000) × 1001 + fuerza (0 a 1000). */
    public void roll(ServerPlayer p, int value) {
        if (phase != PLAY || !isOwner(p.getUUID()) || rolled >= SkeePhysics.BALLS) {
            return;
        }
        int t = gameTick();
        if (t - lastRoll < SkeePhysics.RELOAD_TICKS) {
            return;
        }
        int[] d = decode(value);
        if (rn >= KEEP) {
            for (int i = 1; i < KEEP; i++) {
                rAim[i - 1] = rAim[i];
                rPow[i - 1] = rPow[i];
                rSeed[i - 1] = rSeed[i];
                rAt[i - 1] = rAt[i];
                rFlags[i - 1] = rFlags[i];
                paths[i - 1] = paths[i];
                pathKey[i - 1] = pathKey[i];
            }
            rn = KEEP - 1;
        }
        rAim[rn] = d[0];
        rPow[rn] = d[1];
        rSeed[rn] = level.getRandom().nextInt();
        rAt[rn] = t;
        rFlags[rn] = 0;
        paths[rn] = null;
        rn++;
        rolled++;
        lastRoll = t;
        aim = d[0] / 1000F;
        pull = 0;
        level.playSound(null, worldPosition, ModSounds.ROULETTE_ROLL.get(), SoundSource.BLOCKS, 0.5F, 1.4F);
        sync();
    }

    /** Para probar: rueda una bola con esa puntería y fuerza como si fuera el dueño. */
    public void debugRoll(float a, float power) {
        if (owner == null || level == null) {
            return;
        }
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
        if (p != null) {
            lastRoll = -999;
            roll(p, Math.round((a + 1) * 1000) * 1001 + Math.round(power * 1000));
        }
    }

    @Override
    public void serverTick() {
        if (level == null || phase != PLAY) {
            return;
        }
        int t = gameTick();
        boolean changed = false;
        boolean pending = false;
        for (int i = 0; i < rn; i++) {
            if ((rFlags[i] & F_DONE) != 0) {
                continue;
            }
            SkeePhysics.Path pa = path(i);
            if (t - rAt[i] >= pa.ticks) {
                rFlags[i] |= F_DONE;
                score += pa.points;
                if (pa.points >= 100) {
                    last100 = t;
                    level.playSound(null, worldPosition.above(), ModSounds.WHEEL_WIN.get(), SoundSource.BLOCKS, 0.8F, 1.5F);
                } else if (pa.points >= 50) {
                    level.playSound(null, worldPosition.above(), ModSounds.WHEEL_WIN.get(), SoundSource.BLOCKS, 0.6F, 1.8F);
                }
                changed = true;
            } else {
                pending = true;
            }
        }
        ServerPlayer p = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        boolean gone = p == null || !near(p, 10);
        // terminó: las 9 bolas cayeron (o se fue el que jugaba, o se tardó mucho)
        if ((rolled >= SkeePhysics.BALLS && !pending && t - lastRoll > 30) || gone || t > 20 * 120) {
            finish(p);
            return;
        }
        if (changed || t % 20 == 0) {
            sync();
        }
    }

    private void finish(ServerPlayer p) {
        int tickets = SkeePhysics.tickets(score);
        boolean rec = score > record && score > 0;
        if (rec) {
            record = score;
            recordName = ownerName;
        }
        if (p != null) {
            Tokens.giveTickets(p, tickets);
            Tokens.record(p, CasinoStats.SKEE, 0, tickets);
            Plat.msg(p, Component.translatable("casino.skee.result", score, tickets).withStyle(ChatFormatting.GREEN), true);
            if (rec && score >= 450) {
                CasinoNet.sendTo(p, new WheelWinPacket(new Prize(Component.translatable("casino.skee.new_record", score), List.of(), 0, -1, true)));
            } else if (rec) {
                Plat.msg(p, Component.translatable("casino.skee.record_chat", score).withStyle(ChatFormatting.GOLD), false);
            }
        }
        level.playSound(null, worldPosition.above(), rec ? ModSounds.WHEEL_JACKPOT.get() : tickets > 0 ? ModSounds.WHEEL_WIN.get()
                : ModSounds.GALLERY_BUZZ.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
        lastScore = score;
        lastName = ownerName;
        lastEnd = now();
        phase = IDLE;
        owner = null;
        pull = 0;
        sync();
    }

    @Override
    protected void writeData(CompoundTag tag) {
        tag.putInt("Phase", phase);
        tag.putLong("StartAt", startAt);
        if (owner != null) {
            Nbt.putUuid(tag, "Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
        tag.putIntArray("Stats", new int[]{score, rolled, last100, lastRoll, lastScore});
        tag.putInt("Record", record);
        tag.putString("RecordName", recordName);
        tag.putString("LastName", lastName);
        tag.putLong("LastEnd", lastEnd);
        tag.putFloat("Aim", aim);
        tag.putFloat("Pull", pull);
        int[] a = new int[rn * 5];
        for (int i = 0; i < rn; i++) {
            a[i * 5] = rAim[i];
            a[i * 5 + 1] = rPow[i];
            a[i * 5 + 2] = rSeed[i];
            a[i * 5 + 3] = rAt[i];
            a[i * 5 + 4] = rFlags[i];
        }
        tag.putIntArray("Rolls", a);
    }

    @Override
    protected void readData(CompoundTag tag) {
        phase = Nbt.i(tag, "Phase");
        startAt = Nbt.l(tag, "StartAt");
        owner = Nbt.hasUuid(tag, "Owner") ? Nbt.uuid(tag, "Owner") : null;
        ownerName = Nbt.s(tag, "OwnerName");
        int[] s = Nbt.ia(tag, "Stats");
        if (s.length >= 5) {
            score = s[0];
            rolled = s[1];
            last100 = s[2];
            lastRoll = s[3];
            lastScore = s[4];
        } else {
            lastRoll = -999;
            lastScore = -1;
        }
        record = Nbt.i(tag, "Record");
        recordName = Nbt.s(tag, "RecordName");
        lastName = Nbt.s(tag, "LastName");
        lastEnd = Nbt.has(tag, "LastEnd") ? Nbt.l(tag, "LastEnd") : -999;
        aim = Nbt.f(tag, "Aim");
        pull = Nbt.f(tag, "Pull");
        int[] a = Nbt.ia(tag, "Rolls");
        rn = Math.min(KEEP, a.length / 5);
        for (int i = 0; i < rn; i++) {
            rAim[i] = a[i * 5];
            rPow[i] = a[i * 5 + 1];
            rSeed[i] = a[i * 5 + 2];
            rAt[i] = a[i * 5 + 3];
            rFlags[i] = a[i * 5 + 4];
        }
    }

    @Override
    protected net.minecraft.world.phys.AABB renderBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(2.0, 0, 2.0).expandTowards(0, 2.4, 0);
    }

    // ------------------------------------------------------------------ cliente

    public float localAim, localPull;
    public long localAt = -99;
    private float showAim, pShowAim, showPull, pShowPull;
    private int heard = Integer.MIN_VALUE;
    /** Lo último que cayó (para la pantalla y el marcador): puntos y cuándo (tick del mundo). */
    public int lastPts;
    public long lastPtsAt = -99;

    public float aim(float pt) {
        return pShowAim + (showAim - pShowAim) * pt;
    }

    public float pull(float pt) {
        return pShowPull + (showPull - pShowPull) * pt;
    }

    public static final int FOLLOW = 5;

    /** La bola que tiene en la mano derecha (coordenadas de la máquina) o null. */
    public float[] heldBall(float pt) {
        if (phase != PLAY || rolled >= SkeePhysics.BALLS) {
            return null;
        }
        float s = gameTime(pt) - lastRoll;
        float a = aim(pt), c = pull(pt);
        // con el brazo hacia atrás (al jalar) baja y se acerca a ti
        float hx = 0.10F + a * 0.10F, hy = 1.15F - c * 0.16F, hz = 0.48F + c * 0.18F;
        if (s >= SkeePhysics.RELOAD_TICKS || s < 0) {
            return new float[]{hx, hy, hz};
        }
        if (s < FOLLOW) {
            return null;
        }
        float f = (s - FOLLOW) / (SkeePhysics.RELOAD_TICKS - FOLLOW);
        f = f * f * (3 - 2 * f);
        float tx = 0.25F, ty = SkeePhysics.LANE_Y + SkeePhysics.R, tz = TRAY_Z;
        return new float[]{tx + (hx - tx) * f, ty + (hy - ty) * f + (float) Math.sin(f * Math.PI) * 0.04F, tz + (hz - tz) * f};
    }

    @Override
    public ArcadeBE machine() {
        return this;
    }

    @Override
    public boolean seatedBy(UUID id) {
        return phase == PLAY && isOwner(id);
    }

    @Override
    public float standZ() {
        return 0.95F;
    }

    @Override
    public float[] hand(boolean right, float pt) {
        if (!right) {
            return new float[]{-0.40F, SkeePhysics.LANE_Y + 0.13F, 0.44F};   // apoyada en la orilla
        }
        float[] b = heldBall(pt);
        if (b != null) {
            return new float[]{b[0] + 0.02F, b[1] + 0.03F, b[2] + 0.03F};
        }
        // el brazo sigue el tiro: baja hasta la pista y se estira hacia adelante
        float s = gameTime(pt) - lastRoll;
        float f = Math.max(0, Math.min(1, s / 2.5F));
        float a = aim(pt);
        return new float[]{a * 0.12F + 0.04F, 1.0F - 0.12F * f, 0.40F - 0.12F * f};
    }

    @Override
    public float[] look(float pt) {
        return new float[]{aim(pt) * 0.08F, 0.90F, -0.80F};
    }

    @Override
    public float camAhead() {
        return 0.06F;
    }

    /** Dónde va la bola i en el tick del juego g (null = ya se metió). */
    public float[] ball(int i, float g) {
        SkeePhysics.Path pa = path(i);
        float s = g - rAt[i];
        if (s < 0 || s >= pa.ticks) {
            return null;
        }
        float[] q = pa.at(s);
        if (s < 3) {
            // sale de tu mano
            float k = 1 - s / 3F;
            q[1] += (1.15F - q[1]) * k * 0.6F;
            q[2] += 0.18F * k;
        }
        return q;
    }

    @Override
    public void clientTick() {
        if (level == null) {
            return;
        }
        Seat.CLIENT.add(this);
        pShowAim = showAim;
        pShowPull = showPull;
        boolean local = level.getGameTime() - localAt < 4;
        float ta = local ? localAim : aim, tp = local ? localPull : pull;
        if (phase != PLAY) {
            tp = 0;
        }
        showAim += (ta - showAim) * 0.5F;
        showPull += (tp - showPull) * 0.5F;
        if (phase != PLAY) {
            return;
        }
        int g = gameTick();
        if (g == heard) {
            return;
        }
        heard = g;
        var r = level.getRandom();
        for (int i = 0; i < rn; i++) {
            SkeePhysics.Path pa = path(i);
            int s = g - rAt[i];
            if (s < 0 || s > pa.ticks) {
                continue;
            }
            if (s == pa.landAt && pa.landAt >= 0) {
                double[] w = toWorld(0, 1.0, -1.1);
                level.playLocalSound(w[0], w[1], w[2], ModSounds.PLINKO_LAND.get(), SoundSource.BLOCKS, 0.6F, 0.8F, false);
            }
            if (s == pa.ticks - 1 && pa.points > 0) {
                lastPts = pa.points;
                lastPtsAt = level.getGameTime();
                float[] q = pa.at(s);
                level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5, ModSounds.GALLERY_DING.get(),
                        SoundSource.BLOCKS, 0.7F, 0.8F + pa.points / 100F, false);
                for (int k = 0; k < (pa.points >= 50 ? 8 : 3); k++) {
                    particle(pa.points >= 100 ? ParticleTypes.FIREWORK : pa.points >= 50 ? ParticleTypes.END_ROD : ParticleTypes.CRIT,
                            q[0] + (r.nextFloat() - 0.5F) * 0.1F, q[1] + 0.05F, q[2] + 0.05F, (r.nextFloat() - 0.5F) * 0.05F, 0.04F + r.nextFloat() * 0.04F,
                            0.03F);
                }
            }
        }
    }
}
