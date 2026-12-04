package com.casino.arcade;

import com.casino.data.CasinoStats;
import com.casino.game.HoopPhysics;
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
 * Máquina de canasta (sala recreativa). Echas 1 moneda: cuenta regresiva de 2 s y 30 s para encestar todo lo que puedas. Apuntas con
 * el ratón y cargas la fuerza manteniendo el clic; al soltar, tu personaje lanza ({@link HoopPhysics}: el vuelo sale de la puntería, la
 * fuerza y una semilla, así todos ven el mismo tiro). Cada canasta vale 2; en los últimos 10 s vale 3 y el aro se mueve. Al final, los
 * puntos se cambian por boletos. Se guarda el récord de la máquina.
 * <p>
 * Tiempos "del juego": tick 0 = empieza a contar el reloj (antes, la cuenta regresiva en negativo).
 */
public class HoopBE extends ArcadeBE implements Seat {
    public static final int IDLE = 0, PLAY = 1;
    /** Cuenta regresiva antes de empezar (ticks). */
    public static final int READY_TICKS = 40;
    /** Después de la chicharra se esperan los balones que siguen en el aire. */
    public static final int SETTLE_TICKS = 45;
    /** Tiros que se recuerdan (los que pueden seguir en el aire o rodando). */
    public static final int KEEP = 8;
    /** Bandera de un tiro: ya se contó; encestó; iba "en llamas" (racha de 3 o más). */
    public static final int F_DONE = 1, F_IN = 2, F_FIRE = 4;
    /** Lo que tarda un balón en rodar de regreso por la rampa. */
    public static final int ROLL_TICKS = 18;

    private int phase;
    private long startAt;
    private UUID owner;
    private String ownerName = "";
    public int score, made, shots, streak, best;
    /** Récord de la máquina y de quién. */
    public int record;
    public String recordName = "";
    /** El último juego (para el letrero): puntos, quién y cuándo terminó. */
    public int lastScore = -1;
    public String lastName = "";
    public long lastEnd = -999;
    /** Tick del juego del último tiro. */
    public int lastThrow = -999;
    /** Puntería (-1 a 1) y fuerza cargada (0 a 1, 0 = no está cargando) del que juega, para que los demás lo vean. */
    public float aim, charge;
    /** Tiros recientes: puntería y fuerza (en milésimas), semilla, tick del juego en que se lanzó y banderas. */
    public final int[] tAim = new int[KEEP], tPow = new int[KEEP], tSeed = new int[KEEP], tAt = new int[KEEP], tFlags = new int[KEEP];
    public int tn;
    private final HoopPhysics.Path[] paths = new HoopPhysics.Path[KEEP];
    private final long[] pathKey = new long[KEEP];

    public HoopBE(BlockPos pos, BlockState state) {
        super(ArcadeReg.HOOP_BE.get(), pos, state);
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

    /** Tick del juego (con fracción en el cliente): negativo durante la cuenta regresiva. */
    public float gameTime(float pt) {
        return level == null ? 0 : level.getGameTime() + pt - startAt;
    }

    public int gameTick() {
        return (int) (now() - startAt);
    }

    /** Segundos que quedan en el reloj. */
    public int secondsLeft() {
        int t = gameTick();
        return phase != PLAY ? 0 : Math.max(0, (HoopPhysics.GAME_TICKS - Math.max(0, t) + 19) / 20);
    }

    public boolean finalStretch() {
        int t = gameTick();
        return phase == PLAY && t >= HoopPhysics.GAME_TICKS - HoopPhysics.FINAL_TICKS && t < HoopPhysics.GAME_TICKS;
    }

    /** El vuelo del tiro i (se calcula una vez y se guarda). */
    public HoopPhysics.Path path(int i) {
        long key = ((long) tSeed[i] << 32) ^ ((long) tAt[i] * 1000003L) ^ (tAim[i] * 7919L) ^ tPow[i];
        if (paths[i] == null || pathKey[i] != key) {
            paths[i] = HoopPhysics.simulate(tAim[i] / 1000F, tPow[i] / 1000F, tSeed[i], tAt[i]);
            pathKey[i] = key;
        }
        return paths[i];
    }

    // ------------------------------------------------------------------ jugar

    public void start(ServerPlayer p) {
        if (phase == PLAY && isOwner(p.getUUID())) {
            return;   // volvió a abrir la pantalla
        }
        if (phase == PLAY) {
            Plat.msg(p, Component.translatable("casino.hoop.busy", ownerName).withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        if (!Tokens.takeCoins(p, 1, worldPosition)) {
            return;
        }
        owner = p.getUUID();
        ownerName = p.getGameProfile().getName();
        phase = PLAY;
        startAt = now() + READY_TICKS;
        score = made = shots = streak = best = 0;
        lastThrow = -999;
        aim = charge = 0;
        tn = 0;
        level.playSound(null, worldPosition, ModSounds.SLOT_LEVER.get(), SoundSource.BLOCKS, 0.7F, 1.3F);
        sync();
    }

    /** Lo que marca el que juega (para que los demás vean sus brazos): value = puntería (0 a 2000) × 1001 + carga (0 a 1000). */
    public void input(ServerPlayer p, int value) {
        if (phase != PLAY || !isOwner(p.getUUID())) {
            return;
        }
        float a = Math.max(-1, Math.min(1, (value / 1001) / 1000F - 1));
        float c = Math.max(0, Math.min(1, (value % 1001) / 1000F));
        if (Math.abs(a - aim) > 0.01F || Math.abs(c - charge) > 0.01F) {
            aim = a;
            charge = c;
            sync();
        }
    }

    /** Lanzar: value = puntería (0 a 2000) × 1001 + fuerza (0 a 1000). */
    public void shoot(ServerPlayer p, int value) {
        if (phase != PLAY || !isOwner(p.getUUID())) {
            return;
        }
        int t = gameTick();
        if (t < 0 || t >= HoopPhysics.GAME_TICKS || t - lastThrow < HoopPhysics.RELOAD_TICKS) {
            return;
        }
        int a = Math.max(0, Math.min(2000, value / 1001)) - 1000;
        int pw = Math.max(0, Math.min(1000, value % 1001));
        // el más viejo se va si ya no caben
        if (tn >= KEEP) {
            for (int i = 1; i < KEEP; i++) {
                tAim[i - 1] = tAim[i];
                tPow[i - 1] = tPow[i];
                tSeed[i - 1] = tSeed[i];
                tAt[i - 1] = tAt[i];
                tFlags[i - 1] = tFlags[i];
                paths[i - 1] = paths[i];
                pathKey[i - 1] = pathKey[i];
            }
            tn = KEEP - 1;
        }
        tAim[tn] = a;
        tPow[tn] = pw;
        tSeed[tn] = level.getRandom().nextInt();
        tAt[tn] = t;
        tFlags[tn] = streak >= 3 ? F_FIRE : 0;
        paths[tn] = null;
        tn++;
        lastThrow = t;
        shots++;
        aim = a / 1000F;
        charge = 0;
        sync();
    }

    /** Para probar: lanza un tiro como si fuera el dueño (puntería NaN = apuntar justo al aro). */
    public void debugShot(float a, float power) {
        if (owner == null || level == null) {
            return;
        }
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
        if (Float.isNaN(a)) {
            // apunta a donde va a estar el aro cuando llegue el balón
            a = HoopPhysics.hoopX(gameTick() + HoopPhysics.T_IDEAL) / 0.336F;
        }
        if (p != null) {
            shoot(p, Math.round((a + 1) * 1000) * 1001 + Math.round(power * 1000));
        }
    }

    /** Para probar: adelanta el reloj al último tramo (aro que se mueve, canastas de 3). */
    public void debugFinal() {
        if (phase == PLAY) {
            int t = gameTick();
            int to = HoopPhysics.GAME_TICKS - HoopPhysics.FINAL_TICKS + 4;
            if (t < to) {
                startAt -= to - t;
                for (int i = 0; i < tn; i++) {
                    tFlags[i] |= F_DONE;
                }
                sync();
            }
        }
    }

    // ------------------------------------------------------------------ ticks

    @Override
    public void serverTick() {
        if (level == null || phase != PLAY) {
            return;
        }
        int t = gameTick();
        boolean changed = false;
        // los tiros: cuando el balón cruza el aro, cuenta; si cae afuera, se acaba la racha
        for (int i = 0; i < tn; i++) {
            if ((tFlags[i] & F_DONE) != 0) {
                continue;
            }
            HoopPhysics.Path pa = path(i);
            int since = t - tAt[i];
            if (pa.scored() && since >= pa.scoredAt) {
                tFlags[i] |= F_DONE | F_IN;
                int pts = HoopPhysics.points(tAt[i]);
                score += pts;
                made++;
                streak++;
                best = Math.max(best, streak);
                if (streak == 3) {
                    level.playSound(null, worldPosition.above(), ModSounds.WHEEL_WIN.get(), SoundSource.BLOCKS, 0.7F, 1.6F);
                }
                changed = true;
            } else if (!pa.scored() && since >= pa.ticks) {
                tFlags[i] |= F_DONE;
                streak = 0;
                changed = true;
            }
        }
        if (t == HoopPhysics.GAME_TICKS - HoopPhysics.FINAL_TICKS) {
            level.playSound(null, worldPosition.above(), ModSounds.WHEEL_START.get(), SoundSource.BLOCKS, 0.9F, 1.2F);
            changed = true;
        }
        if (t == HoopPhysics.GAME_TICKS) {
            level.playSound(null, worldPosition.above(), ModSounds.GALLERY_BUZZ.get(), SoundSource.BLOCKS, 1.0F, 0.8F);
            charge = 0;
            changed = true;
        }
        ServerPlayer p = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        boolean gone = p == null || !near(p, 10);
        if (t >= HoopPhysics.GAME_TICKS + SETTLE_TICKS || (gone && t < HoopPhysics.GAME_TICKS)) {
            finish(p);
            return;
        }
        if (changed || t % 20 == 0) {
            sync();
        }
    }

    private void finish(ServerPlayer p) {
        int tickets = HoopPhysics.tickets(score);
        boolean rec = score > record && score > 0;
        if (rec) {
            record = score;
            recordName = ownerName;
        }
        if (p != null) {
            Tokens.giveTickets(p, tickets);
            Tokens.record(p, CasinoStats.HOOP, 0, tickets);
            Plat.msg(p, Component.translatable("casino.hoop.result", score, made, shots, tickets).withStyle(ChatFormatting.GREEN), true);
            if (rec && score >= 30) {
                CasinoNet.sendTo(p, new WheelWinPacket(new Prize(Component.translatable("casino.hoop.new_record", score), List.of(), 0, -1, true)));
            } else if (rec) {
                Plat.msg(p, Component.translatable("casino.hoop.record_chat", score).withStyle(ChatFormatting.GOLD), false);
            }
        }
        level.playSound(null, worldPosition.above(), rec ? ModSounds.WHEEL_JACKPOT.get() : tickets > 0 ? ModSounds.WHEEL_WIN.get()
                : ModSounds.GALLERY_BUZZ.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
        lastScore = score;
        lastName = ownerName;
        lastEnd = now();
        phase = IDLE;
        owner = null;
        charge = 0;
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
        tag.putIntArray("Stats", new int[]{score, made, shots, streak, best, lastThrow, lastScore});
        tag.putInt("Record", record);
        tag.putString("RecordName", recordName);
        tag.putString("LastName", lastName);
        tag.putLong("LastEnd", lastEnd);
        tag.putFloat("Aim", aim);
        tag.putFloat("Charge", charge);
        int[] a = new int[tn * 5];
        for (int i = 0; i < tn; i++) {
            a[i * 5] = tAim[i];
            a[i * 5 + 1] = tPow[i];
            a[i * 5 + 2] = tSeed[i];
            a[i * 5 + 3] = tAt[i];
            a[i * 5 + 4] = tFlags[i];
        }
        tag.putIntArray("Throws", a);
    }

    @Override
    protected void readData(CompoundTag tag) {
        phase = Nbt.i(tag, "Phase");
        startAt = Nbt.l(tag, "StartAt");
        owner = Nbt.hasUuid(tag, "Owner") ? Nbt.uuid(tag, "Owner") : null;
        ownerName = Nbt.s(tag, "OwnerName");
        int[] s = Nbt.ia(tag, "Stats");
        if (s.length >= 7) {
            score = s[0];
            made = s[1];
            shots = s[2];
            streak = s[3];
            best = s[4];
            lastThrow = s[5];
            lastScore = s[6];
        } else {
            lastThrow = -999;
            lastScore = -1;
        }
        record = Nbt.i(tag, "Record");
        recordName = Nbt.s(tag, "RecordName");
        lastName = Nbt.s(tag, "LastName");
        lastEnd = Nbt.has(tag, "LastEnd") ? Nbt.l(tag, "LastEnd") : -999;
        aim = Nbt.f(tag, "Aim");
        charge = Nbt.f(tag, "Charge");
        int[] a = Nbt.ia(tag, "Throws");
        tn = Math.min(KEEP, a.length / 5);
        for (int i = 0; i < tn; i++) {
            tAim[i] = a[i * 5];
            tPow[i] = a[i * 5 + 1];
            tSeed[i] = a[i * 5 + 2];
            tAt[i] = a[i * 5 + 3];
            tFlags[i] = a[i * 5 + 4];
        }
    }

    @Override
    protected net.minecraft.world.phys.AABB renderBox() {
        return new net.minecraft.world.phys.AABB(worldPosition).inflate(2.0, 0, 2.0).expandTowards(0, 2.6, 0);
    }

    // ------------------------------------------------------------------ cliente: brazos, balón en las manos, sonidos

    /** Máquinas de canasta cargadas en el cliente (para poner los brazos del que juega). */
    public static final java.util.Set<HoopBE> CLIENT = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    /** Lo que marca el que juega en este cliente (lo pone su pantalla): puntería y carga, y cuándo. */
    public float localAim, localCharge;
    public long localAt = -99;
    /** Cuándo entró la última canasta (la red se estira) y cuándo pegó en el aro (tiembla). */
    public long swishAt = -99, rimAt = -99;
    private float showAim, pShowAim, showCharge, pShowCharge;
    private int heard = -1;

    /** Puntería que se ve (suave). */
    public float aim(float pt) {
        return pShowAim + (showAim - pShowAim) * pt;
    }

    public float charge(float pt) {
        return pShowCharge + (showCharge - pShowCharge) * pt;
    }

    /** Dónde está el aro ahora (x). */
    public float hoopX(float pt) {
        return phase == PLAY ? HoopPhysics.hoopX(Math.max(0, (long) Math.floor(gameTime(pt)))) : 0;
    }

    /** Lo que tarda en recoger otro balón después de lanzar: los primeros 4 ticks las manos siguen el tiro. */
    public static final int FOLLOW = 4;

    /** El balón que tiene en las manos (coordenadas de la máquina) o null si no tiene. */
    public float[] heldBall(float pt) {
        if (phase != PLAY) {
            return null;
        }
        float g = gameTime(pt);
        if (g >= HoopPhysics.GAME_TICKS) {
            return null;
        }
        float s = g - lastThrow;
        float a = aim(pt), c = charge(pt);
        float hx = a * 0.05F, hy = HOLD_Y - c * 0.06F, hz = HoopPhysics.START_Z + 0.03F + c * 0.10F;
        if (s >= HoopPhysics.RELOAD_TICKS || s < 0) {
            return new float[]{hx, hy, hz};
        }
        if (s < FOLLOW) {
            return null;
        }
        // lo saca de la charola y lo sube
        float f = (s - FOLLOW) / (HoopPhysics.RELOAD_TICKS - FOLLOW);
        f = f * f * (3 - 2 * f);
        float tx = 0.10F, ty = TRAY_Y + HoopPhysics.BALL_R, tz = TRAY_Z;
        return new float[]{tx + (hx - tx) * f, ty + (hy - ty) * f + (float) Math.sin(f * Math.PI) * 0.05F, tz + (hz - tz) * f};
    }

    /** A qué altura tiene el balón antes de tirar (a la altura de la cara: así lo ves). */
    public static final float HOLD_Y = 1.36F;
    /** Los primeros ticks del vuelo el balón sale de tus manos (se mezcla con la física). */
    public static final float BLEND = 3F;

    /** La charola donde regresan los balones (frente de la máquina). */
    public static final float TRAY_Y = 0.93F, TRAY_Z = 0.40F;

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
        return 0.92F;
    }

    /** Dónde va la mano (derecha o izquierda), en coordenadas de la máquina. */
    @Override
    public float[] hand(boolean right, float pt) {
        float side = right ? 1 : -1;
        float[] b = heldBall(pt);
        if (b != null) {
            return new float[]{b[0] + side * (HoopPhysics.BALL_R + 0.02F), b[1] - 0.01F, b[2] + 0.025F};
        }
        float g = gameTime(pt);
        float s = g - lastThrow;
        float a = aim(pt);
        if (s >= 0 && s < FOLLOW + 2) {
            // los brazos siguen el tiro hacia el aro
            float f = Math.min(1, s / 2.5F);
            float hy = HOLD_Y - 0.03F, hz = HoopPhysics.START_Z + 0.05F;
            return new float[]{a * 0.12F + side * 0.06F, hy + (1.62F - hy) * f, hz + (0.16F - hz) * f};
        }
        // sin balón (se acabó el tiempo): manos abajo junto a la charola
        return new float[]{side * 0.14F, TRAY_Y + 0.12F, TRAY_Z + 0.08F};
    }

    /** Hacia dónde mira la cámara del que juega. */
    @Override
    public float[] look(float pt) {
        return new float[]{hoopX(pt) * 0.5F + aim(pt) * 0.12F, 1.30F, -0.85F};
    }

    /** La rampa por donde regresan los balones: altura (centro del balón) en z. */
    public static float rampY(float z) {
        float f = Math.max(0, Math.min(1, (z - (-1.32F)) / (TRAY_Z - (-1.32F))));
        return 1.00F + (TRAY_Y - 1.00F) * f + HoopPhysics.BALL_R;
    }

    /**
     * Dónde va el balón del tiro i en el tick del juego g: volando, rodando de regreso o ya en la charola (null = ya no se dibuja).
     */
    public float[] ball(int i, float g) {
        HoopPhysics.Path pa = path(i);
        float s = g - tAt[i];
        if (s < 0) {
            return null;
        }
        if (s < pa.ticks - 1) {
            float[] q = pa.at(s);
            if (s < BLEND) {
                // sale de tus manos (que están más arriba que donde empieza la física)
                float k = 1 - s / BLEND;
                q[1] += (HOLD_Y + 0.03F - HoopPhysics.START_Y) * k;
                q[2] += 0.03F * k;
            }
            q[1] = Math.max(q[1], rampY(q[2]));
            return q;
        }
        float r = (s - (pa.ticks - 1)) / ROLL_TICKS;
        if (r >= 1) {
            return null;
        }
        float[] e = pa.at(pa.ticks - 1);
        float x0 = e[0], z0 = Math.min(e[2], TRAY_Z - 0.05F);
        float x1 = 0.10F * ((i % 3) - 1), z1 = TRAY_Z;
        float f = r * r;
        float z = z0 + (z1 - z0) * f, x = x0 + (x1 - x0) * f;
        return new float[]{x, rampY(z), z};
    }

    @Override
    public void clientTick() {
        if (level == null) {
            return;
        }
        CLIENT.add(this);
        Seat.CLIENT.add(this);
        pShowAim = showAim;
        pShowCharge = showCharge;
        boolean local = level.getGameTime() - localAt < 4;
        float ta = local ? localAim : aim, tc = local ? localCharge : charge;
        if (phase != PLAY) {
            tc = 0;
        }
        showAim += (ta - showAim) * 0.5F;
        showCharge += (tc - showCharge) * 0.5F;
        if (phase != PLAY) {
            return;
        }
        int g = gameTick();
        var r = level.getRandom();
        // cuenta regresiva: pitidos
        if (g < 0 && (g + READY_TICKS) % 13 == 0) {
            level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 1.6, worldPosition.getZ() + 0.5, ModSounds.SLOT_TICK.get(),
                    SoundSource.BLOCKS, 0.8F, 1.3F, false);
        }
        if (g == 0) {
            level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 1.6, worldPosition.getZ() + 0.5, ModSounds.RACE_GATE.get(),
                    SoundSource.BLOCKS, 0.8F, 1.2F, false);
        }
        if (g == heard) {
            return;
        }
        heard = g;
        for (int i = 0; i < tn; i++) {
            HoopPhysics.Path pa = path(i);
            int s = g - tAt[i];
            if (s < 0 || s >= pa.ticks + ROLL_TICKS) {
                continue;
            }
            double[] w = toWorld(0, HoopPhysics.HOOP_Y, HoopPhysics.HOOP_Z);
            if (s == 0) {
                level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 1.3, worldPosition.getZ() + 0.5, ModSounds.CARD_DEAL.get(),
                        SoundSource.BLOCKS, 0.6F, 0.7F, false);
            }
            if (pa.at(s, HoopPhysics.EV_RIM)) {
                rimAt = level.getGameTime();
                level.playLocalSound(w[0], w[1], w[2], ModSounds.SLOT_STOP.get(), SoundSource.BLOCKS, 0.7F, 1.5F + r.nextFloat() * 0.3F, false);
            }
            if (pa.at(s, HoopPhysics.EV_BOARD)) {
                level.playLocalSound(w[0], w[1] + 0.1, w[2], ModSounds.PLINKO_PEG.get(), SoundSource.BLOCKS, 0.8F, 0.5F, false);
            }
            if (pa.at(s, HoopPhysics.EV_SCORE)) {
                swishAt = level.getGameTime();
                level.playLocalSound(w[0], w[1], w[2], ModSounds.SCRATCH.get(), SoundSource.BLOCKS, 0.9F, 1.6F, false);
                level.playLocalSound(w[0], w[1], w[2], ModSounds.GALLERY_DING.get(), SoundSource.BLOCKS, 0.7F, 1.2F, false);
                float hx = HoopPhysics.hoopX(tAt[i] + s);
                boolean fire = (tFlags[i] & F_FIRE) != 0;
                for (int k = 0; k < 5; k++) {
                    particle(fire ? ParticleTypes.SMALL_FLAME : ParticleTypes.FIREWORK, hx + (r.nextFloat() - 0.5F) * 0.2F, HoopPhysics.HOOP_Y - 0.05F,
                            HoopPhysics.HOOP_Z + (r.nextFloat() - 0.5F) * 0.2F, (r.nextFloat() - 0.5F) * 0.06F, 0.02F + r.nextFloat() * 0.05F,
                            (r.nextFloat() - 0.5F) * 0.06F);
                }
            }
            // el balón "en llamas" deja fuego al volar
            if ((tFlags[i] & F_FIRE) != 0 && s < pa.ticks && s % 2 == 0) {
                float[] q = pa.at(s);
                particle(ParticleTypes.SMALL_FLAME, q[0], q[1], q[2], 0, 0.005F, 0);
            }
            // rebota en la rampa al caer
            if (s == pa.ticks - 1) {
                level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5, ModSounds.PLINKO_LAND.get(),
                        SoundSource.BLOCKS, 0.35F, 0.6F, false);
            }
        }
    }
}
