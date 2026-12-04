package com.casino.arcade;

import com.casino.data.CasinoStats;
import com.casino.game.MolePlan;
import com.casino.game.Prize;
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
 * "¡Golpea al topo!" (sala recreativa). Echas 1 moneda: cuenta regresiva y 30 s de topos ({@link MolePlan}: salen de una semilla, así
 * todos ven los mismos). Tu personaje toma el mazo con la derecha (la izquierda se apoya en la mesa) y la vista queda en primera persona;
 * el ratón mueve el mazo sobre los 9 agujeros y el clic da el golpe. Topo = 1 punto, dorado = 3, erizo = -2; en el FRENESÍ (últimos
 * 10 s) salen de dos en dos y valen doble. Al final, los puntos se cambian por boletos y se guarda el récord.
 */
public class MoleBE extends ArcadeBE implements Seat {
    public static final int IDLE = 0, PLAY = 1;
    public static final int READY_TICKS = 40;
    /** Medidas: altura de la mesa, separación de los agujeros, fila del centro (z) y radio de un agujero. */
    public static final float TABLE = 0.80F, HX = 0.25F, HZ = 0.18F, MID_Z = 0.0F, HOLE_R = 0.072F;
    /** Dónde se para el jugador (más cerca que en otras máquinas: la mesa es bajita). */
    public static final float STAND = 0.80F;
    /** Lo que se perdona del retraso de la red al pegar (ticks). */
    public static final int LAG = 6;

    private int phase;
    private long startAt;
    private long seed;
    private UUID owner;
    private String ownerName = "";
    public int score, hits, whacks, combo, bestCombo;
    public int record;
    public String recordName = "";
    public int lastScore = -1;
    public String lastName = "";
    public long lastEnd = -999;
    /** Qué topos ya recibieron su golpe (por número en el plan). */
    private final long[] hit = new long[(MolePlan.MAX + 63) / 64];
    /** Mazo del que juega: puntería (-1 a 1 a lo ancho y a lo hondo) y cuándo dio el último golpe (tick del mundo). */
    public float aimX, aimZ;
    public long whackAt = -99;
    private long lastWhack = -99;
    private MolePlan.Pop[] plan;
    private long planSeed = Long.MIN_VALUE;

    public MoleBE(BlockPos pos, BlockState state) {
        super(ArcadeReg.MOLE_BE.get(), pos, state);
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

    public int secondsLeft() {
        int t = gameTick();
        return phase != PLAY ? 0 : Math.max(0, (MolePlan.GAME_TICKS - Math.max(0, t) + 19) / 20);
    }

    public boolean frenzy() {
        return phase == PLAY && MolePlan.frenzy(gameTick());
    }

    /** Los topos de este juego (o, si nadie juega, los de la demostración). */
    public MolePlan.Pop[] plan() {
        if (plan == null || planSeed != seed) {
            plan = MolePlan.plan(seed);
            planSeed = seed;
        }
        return plan;
    }

    public boolean wasHit(int i) {
        return i >= 0 && i < MolePlan.MAX && (hit[i >> 6] >>> (i & 63) & 1) != 0;
    }

    /** Centro del agujero (x, z) en coordenadas de la máquina. */
    public static float holeX(int hole) {
        return MolePlan.col(hole) * HX;
    }

    public static float holeZ(int hole) {
        return MID_Z + MolePlan.row(hole) * HZ;
    }

    // ------------------------------------------------------------------ jugar

    public void start(ServerPlayer p) {
        if (phase == PLAY && isOwner(p.getUUID())) {
            return;
        }
        if (phase == PLAY) {
            Plat.msg(p, Component.translatable("casino.mole.busy", ownerName).withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        if (!Tokens.takeCoins(p, 1, worldPosition)) {
            return;
        }
        owner = p.getUUID();
        ownerName = p.getGameProfile().getName();
        phase = PLAY;
        startAt = now() + READY_TICKS;
        seed = level.getRandom().nextLong();
        score = hits = whacks = combo = bestCombo = 0;
        java.util.Arrays.fill(hit, 0);
        aimX = aimZ = 0;
        level.playSound(null, worldPosition, ModSounds.SLOT_LEVER.get(), SoundSource.BLOCKS, 0.7F, 1.3F);
        sync();
    }

    private static float dq(int v) {
        return Math.max(-1, Math.min(1, v / 500F - 1));
    }

    /** Dónde tiene el mazo el que juega: value = x (0 a 1000) × 1001 + z (0 a 1000). */
    public void input(ServerPlayer p, int value) {
        if (phase != PLAY || !isOwner(p.getUUID())) {
            return;
        }
        float x = dq(value / 1001), z = dq(value % 1001);
        if (Math.abs(x - aimX) > 0.02F || Math.abs(z - aimZ) > 0.02F) {
            aimX = x;
            aimZ = z;
            sync();
        }
    }

    /** Un golpe en el agujero dado (o 9 = entre agujeros). */
    public void whack(ServerPlayer p, int hole) {
        if (phase != PLAY || !isOwner(p.getUUID())) {
            return;
        }
        int t = gameTick();
        if (t < 0 || t >= MolePlan.GAME_TICKS + 2 || now() - lastWhack < 3) {
            return;
        }
        lastWhack = now();
        whackAt = now();
        whacks++;
        if (hole >= 0 && hole < MolePlan.HOLES) {
            aimX = MolePlan.col(hole);
            aimZ = MolePlan.row(hole);
        }
        MolePlan.Pop[] pl = plan();
        int found = -1;
        for (int i = 0; i < pl.length && hole >= 0 && hole < MolePlan.HOLES; i++) {
            if (pl[i].hole != hole || wasHit(i)) {
                continue;
            }
            for (int back = 0; back <= LAG; back++) {
                if (pl[i].hittable(t - back)) {
                    found = i;
                    break;
                }
            }
            if (found >= 0) {
                break;
            }
        }
        if (found >= 0) {
            hit[found >> 6] |= 1L << (found & 63);
            MolePlan.Pop pop = pl[found];
            int pts = MolePlan.points(pop.kind, MolePlan.frenzy(Math.min(t, MolePlan.GAME_TICKS - 1)));
            score = Math.max(0, score + pts);
            if (pop.kind == MolePlan.HEDGEHOG) {
                combo = 0;
                level.playSound(null, worldPosition.above(), ModSounds.DENIED.get(), SoundSource.BLOCKS, 0.8F, 0.8F);
            } else {
                hits++;
                combo++;
                bestCombo = Math.max(bestCombo, combo);
                level.playSound(null, worldPosition, ModSounds.ARM_SLAM.get(), SoundSource.BLOCKS, 0.6F, 1.5F);
                if (pop.kind == MolePlan.GOLD) {
                    level.playSound(null, worldPosition.above(), ModSounds.WHEEL_WIN.get(), SoundSource.BLOCKS, 0.6F, 1.7F);
                }
            }
        } else {
            combo = 0;
            level.playSound(null, worldPosition, ModSounds.ARM_SLAM.get(), SoundSource.BLOCKS, 0.35F, 0.7F);
        }
        sync();
    }

    /** Para probar: pega al primer topo que esté asomado (o, si dice "erizo", al primer erizo). */
    public void debugWhack(boolean hedgehog) {
        if (phase != PLAY || owner == null) {
            return;
        }
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
        if (p == null) {
            return;
        }
        int t = gameTick();
        MolePlan.Pop[] pl = plan();
        for (int i = 0; i < pl.length; i++) {
            if (!wasHit(i) && pl[i].hittable(t) && (pl[i].kind == MolePlan.HEDGEHOG) == hedgehog) {
                lastWhack = -99;
                whack(p, pl[i].hole);
                return;
            }
        }
    }

    /** Para probar: adelanta el reloj al FRENESÍ. */
    public void debugFrenzy() {
        if (phase == PLAY) {
            int t = gameTick();
            int to = MolePlan.GAME_TICKS - MolePlan.FINAL_TICKS + 2;
            if (t < to) {
                startAt -= to - t;
                sync();
            }
        }
    }

    @Override
    public void serverTick() {
        if (level == null || phase != PLAY) {
            return;
        }
        int t = gameTick();
        if (t == MolePlan.GAME_TICKS - MolePlan.FINAL_TICKS) {
            level.playSound(null, worldPosition.above(), ModSounds.WHEEL_START.get(), SoundSource.BLOCKS, 0.9F, 1.3F);
            sync();
        }
        if (t == MolePlan.GAME_TICKS) {
            level.playSound(null, worldPosition.above(), ModSounds.GALLERY_BUZZ.get(), SoundSource.BLOCKS, 1.0F, 0.8F);
        }
        ServerPlayer p = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        boolean gone = p == null || !near(p, 10);
        if (t >= MolePlan.GAME_TICKS + 20 || (gone && t < MolePlan.GAME_TICKS)) {
            finish(p);
            return;
        }
        if (t % 20 == 0) {
            sync();
        }
    }

    private void finish(ServerPlayer p) {
        int tickets = MolePlan.tickets(score);
        boolean rec = score > record && score > 0;
        if (rec) {
            record = score;
            recordName = ownerName;
        }
        if (p != null) {
            Tokens.giveTickets(p, tickets);
            Tokens.record(p, CasinoStats.MOLE, 0, tickets);
            Plat.msg(p, Component.translatable("casino.mole.result", score, hits, tickets).withStyle(ChatFormatting.GREEN), true);
            if (rec && score >= 100) {
                CasinoNet.sendTo(p, new WheelWinPacket(new Prize(Component.translatable("casino.mole.new_record", score), List.of(), 0, -1, true)));
            } else if (rec) {
                Plat.msg(p, Component.translatable("casino.mole.record_chat", score).withStyle(ChatFormatting.GOLD), false);
            }
        }
        level.playSound(null, worldPosition.above(), rec ? ModSounds.WHEEL_JACKPOT.get() : tickets > 0 ? ModSounds.WHEEL_WIN.get()
                : ModSounds.GALLERY_BUZZ.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
        lastScore = score;
        lastName = ownerName;
        lastEnd = now();
        phase = IDLE;
        owner = null;
        sync();
    }

    @Override
    protected void writeData(CompoundTag tag) {
        tag.putInt("Phase", phase);
        tag.putLong("StartAt", startAt);
        tag.putLong("Seed", seed);
        if (owner != null) {
            Nbt.putUuid(tag, "Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
        tag.putIntArray("Stats", new int[]{score, hits, whacks, combo, bestCombo, lastScore});
        tag.putInt("Record", record);
        tag.putString("RecordName", recordName);
        tag.putString("LastName", lastName);
        tag.putLong("LastEnd", lastEnd);
        tag.putFloat("AimX", aimX);
        tag.putFloat("AimZ", aimZ);
        tag.putLong("WhackAt", whackAt);
        int[] h = new int[hit.length * 2];
        for (int i = 0; i < hit.length; i++) {
            h[i * 2] = (int) hit[i];
            h[i * 2 + 1] = (int) (hit[i] >>> 32);
        }
        tag.putIntArray("Hit", h);
    }

    @Override
    protected void readData(CompoundTag tag) {
        phase = Nbt.i(tag, "Phase");
        startAt = Nbt.l(tag, "StartAt");
        seed = Nbt.l(tag, "Seed");
        owner = Nbt.hasUuid(tag, "Owner") ? Nbt.uuid(tag, "Owner") : null;
        ownerName = Nbt.s(tag, "OwnerName");
        int[] s = Nbt.ia(tag, "Stats");
        if (s.length >= 6) {
            score = s[0];
            hits = s[1];
            whacks = s[2];
            combo = s[3];
            bestCombo = s[4];
            lastScore = s[5];
        } else {
            lastScore = -1;
        }
        record = Nbt.i(tag, "Record");
        recordName = Nbt.s(tag, "RecordName");
        lastName = Nbt.s(tag, "LastName");
        lastEnd = Nbt.has(tag, "LastEnd") ? Nbt.l(tag, "LastEnd") : -999;
        aimX = Nbt.f(tag, "AimX");
        aimZ = Nbt.f(tag, "AimZ");
        whackAt = Nbt.has(tag, "WhackAt") ? Nbt.l(tag, "WhackAt") : -99;
        int[] h = Nbt.ia(tag, "Hit");
        for (int i = 0; i < hit.length; i++) {
            hit[i] = i * 2 + 1 < h.length ? (h[i * 2] & 0xFFFFFFFFL) | ((long) h[i * 2 + 1] << 32) : 0;
        }
    }

    // ------------------------------------------------------------------ cliente: mazo, brazos, sonidos

    /** Lo que marca el que juega en este cliente (lo pone su pantalla) y cuándo. */
    public float localX, localZ;
    public long localAt = -99, localWhack = -99;
    private float showX, showZ, pShowX, pShowZ;
    /** Cuándo vio este cliente el golpe a cada topo (para aplastarlo) y el último tick revisado. */
    public final long[] hitSeen = new long[MolePlan.MAX];
    private final boolean[] knownHit = new boolean[MolePlan.MAX];
    private long knownSeed = Long.MIN_VALUE;
    private int heard = Integer.MIN_VALUE;
    /** Lo último que pasó (para la pantalla): puntos del golpe y cuándo. */
    public int lastPts;
    public long lastPtsAt = -99;

    public float aimX(float pt) {
        return pShowX + (showX - pShowX) * pt;
    }

    public float aimZ(float pt) {
        return pShowZ + (showZ - pShowZ) * pt;
    }

    /** Qué tan levantado está el mazo (0 = golpeando la mesa, 1 = arriba). */
    public float lift(float pt) {
        if (level == null) {
            return 1;
        }
        long w = Math.max(whackAt, localWhack);
        float s = level.getGameTime() + pt - w;
        if (s < 0 || s > 8) {
            return 1;
        }
        if (s < 1.5F) {
            return 1 - s / 1.5F;
        }
        if (s < 3) {
            return 0;
        }
        return Math.min(1, (s - 3) / 5F);
    }

    /** La cabeza del mazo (centro) en coordenadas de la máquina. */
    public float[] mallet(float pt) {
        float x = aimX(pt) * (HX + 0.03F), z = MID_Z + aimZ(pt) * (HZ + 0.02F);
        return new float[]{x, TABLE + 0.05F + lift(pt) * 0.16F, z};
    }

    /** Donde se agarra el mango (un poco hacia ti y arriba de la cabeza del mazo). */
    public float[] grip(float pt) {
        float[] m = mallet(pt);
        float l = lift(pt);
        // el mango sale hacia tu derecha: así tu brazo no tapa los agujeros
        return new float[]{m[0] + 0.13F, m[1] + 0.12F + 0.05F * l, m[2] + 0.22F - 0.04F * l};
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
        return STAND;
    }

    @Override
    public float[] hand(boolean right, float pt) {
        if (right) {
            return grip(pt);
        }
        // la izquierda se apoya en la orilla de la mesa
        return new float[]{-0.40F, TABLE + 0.07F, 0.46F};
    }

    @Override
    public float[] look(float pt) {
        return new float[]{aimX(pt) * 0.06F, TABLE + 0.15F, MID_Z - 0.02F + aimZ(pt) * 0.04F};
    }

    @Override
    public float camAhead() {
        return 0.22F;
    }

    @Override
    public void clientTick() {
        if (level == null) {
            return;
        }
        Seat.CLIENT.add(this);
        pShowX = showX;
        pShowZ = showZ;
        boolean local = level.getGameTime() - localAt < 4;
        float tx = local ? localX : aimX, tz = local ? localZ : aimZ;
        if (phase != PLAY) {
            tx = 0.9F;
            tz = 0.9F;
        }
        showX += (tx - showX) * 0.6F;
        showZ += (tz - showZ) * 0.6F;
        if (knownSeed != seed) {
            knownSeed = seed;
            java.util.Arrays.fill(knownHit, false);
        }
        if (phase != PLAY) {
            return;
        }
        int g = gameTick();
        var r = level.getRandom();
        if (g < 0 && (g + READY_TICKS) % 13 == 0) {
            level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 1.4, worldPosition.getZ() + 0.5, ModSounds.SLOT_TICK.get(),
                    SoundSource.BLOCKS, 0.8F, 1.3F, false);
        }
        if (g == 0) {
            level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 1.4, worldPosition.getZ() + 0.5, ModSounds.RACE_GATE.get(),
                    SoundSource.BLOCKS, 0.8F, 1.4F, false);
        }
        MolePlan.Pop[] pl = plan();
        long now = level.getGameTime();
        for (int i = 0; i < pl.length; i++) {
            MolePlan.Pop pop = pl[i];
            // golpes nuevos (los manda el servidor): el topo se aplasta, estrellitas
            if (wasHit(i) && !knownHit[i]) {
                knownHit[i] = true;
                hitSeen[i] = now;
                lastPts = MolePlan.points(pop.kind, MolePlan.frenzy(Math.min(Math.max(0, g), MolePlan.GAME_TICKS - 1)));
                lastPtsAt = now;
                float hx = holeX(pop.hole), hz = holeZ(pop.hole);
                for (int k = 0; k < (pop.kind == MolePlan.GOLD ? 8 : pop.kind == MolePlan.HEDGEHOG ? 3 : 5); k++) {
                    particle(pop.kind == MolePlan.HEDGEHOG ? ParticleTypes.SMOKE : pop.kind == MolePlan.GOLD ? ParticleTypes.FIREWORK
                            : ParticleTypes.CRIT, hx + (r.nextFloat() - 0.5F) * 0.1F, TABLE + 0.12F, hz + (r.nextFloat() - 0.5F) * 0.1F,
                            (r.nextFloat() - 0.5F) * 0.12F, 0.05F + r.nextFloat() * 0.06F, (r.nextFloat() - 0.5F) * 0.12F);
                }
                level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 0.9, worldPosition.getZ() + 0.5,
                        ModSounds.GALLERY_QUACK.get(), SoundSource.BLOCKS, 0.5F, pop.kind == MolePlan.HEDGEHOG ? 0.7F : 1.9F, false);
            }
            // sale un topo: "pop"
            if (g != heard && pop.start == g) {
                level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 0.9, worldPosition.getZ() + 0.5, ModSounds.PLINKO_PEG.get(),
                        SoundSource.BLOCKS, 0.35F, pop.kind == MolePlan.GOLD ? 2.0F : 1.6F, false);
                if (pop.kind == MolePlan.GOLD) {
                    for (int k = 0; k < 4; k++) {
                        particle(ParticleTypes.END_ROD, holeX(pop.hole) + (r.nextFloat() - 0.5F) * 0.12F, TABLE + 0.08F,
                                holeZ(pop.hole) + (r.nextFloat() - 0.5F) * 0.12F, 0, 0.03F, 0);
                    }
                }
            }
        }
        heard = g;
    }

    @Override
    protected net.minecraft.world.phys.AABB renderBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(1.0, 0, 1.0).expandTowards(0, 2.2, 0);
    }
}
