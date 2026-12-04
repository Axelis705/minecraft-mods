package com.casino.arcade;

import com.casino.data.CasinoStats;
import com.casino.game.ClawRules;
import com.casino.game.Prize;
import com.casino.net.CasinoNet;
import com.casino.net.WheelWinPacket;
import com.casino.plat.Nbt;
import com.casino.plat.Plat;
import com.casino.plat.Ser;
import com.casino.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Máquina de garra. Fases: 0 libre, 1 moviendo (el jugador maneja con WASD), 2 bajando, 3 cerrando, 4 subiendo, 5 llevando a la boca,
 * 6 soltando. La garra descansa sobre la boca (esquina del frente a la izquierda). El servidor manda la posición en cada tick mientras
 * se mueve; los premios del foso y el premio especial (lo pone el dueño agachado con el objeto en la mano) se guardan aquí.
 */
public class ClawBE extends ArcadeBE {
    public static final int IDLE = 0, MOVE = 1, DOWN = 2, GRAB = 3, UP = 4, CARRY = 5, RELEASE = 6;
    /** Teclas: arriba (W, hacia el fondo), abajo (S, hacia ti), izquierda (A), derecha (D). */
    public static final int IN_W = 1, IN_S = 2, IN_A = 4, IN_D = 8;

    private int phase;
    private long phaseStart;
    private UUID owner;
    private String ownerName = "";
    public float x = ClawRules.CHUTE_X, z = ClawRules.CHUTE_Z;
    /** Posición en el tick anterior (en el cliente, para que se vea suave). */
    public float px = x, pz = z;
    private int input;
    private float carryFromX, carryFromZ;
    private int carryTicks;
    /** Premios del foso. */
    public int n;
    public int[] kinds = new int[ClawRules.FULL];
    public float[] xs = new float[ClawRules.FULL];
    public float[] zs = new float[ClawRules.FULL];
    public float[] rots = new float[ClawRules.FULL];
    /** El premio que lleva la garra (-1 ninguno) y en qué tick de la subida se le resbala. */
    public int held = -1;
    private int slipAt;
    public ItemStack special = new ItemStack(Items.DIAMOND, 2);
    private int restock;
    /** Para mostrar: el último que se llevó algo. */
    public String lastWinner = "";
    public int lastKind = -1;

    public ClawBE(BlockPos pos, BlockState state) {
        super(ArcadeReg.CLAW_BE.get(), pos, state);
    }

    public int phase() {
        return phase;
    }

    /** Ticks que lleva en la fase actual (con fracción en el cliente). */
    public float phaseTime(float pt) {
        return level == null ? 0 : level.getGameTime() + pt - phaseStart;
    }

    public boolean isOwner(UUID id) {
        return owner != null && owner.equals(id);
    }

    public String ownerName() {
        return ownerName;
    }

    public UUID owner() {
        return owner;
    }

    /** Las teclas que tiene apretadas el que juega (para la palanca de los demás). */
    public int input() {
        return input;
    }

    // ------------------------------------------------------------------ cliente: palanca y botón animados

    /** Máquinas de garra cargadas en el cliente (para poner los brazos del que juega). */
    public static final java.util.Set<ClawBE> CLIENT = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    /** Inclinación de la palanca (-1 a 1; z negativo = hacia el fondo), ahora y en el tick anterior. */
    public float tiltX, tiltZ, ptiltX, ptiltZ;
    /** Lo que marca el ratón del que juega en este cliente (lo pone su pantalla). */
    public float localX, localZ;
    public long localAt = -99;
    /** Cuándo se apretó el botón (para animarlo). */
    public long pressAt = -99;
    private int lastPhase;

    /** El gancho se mece con la inercia (cuánto se aparta del carrito, en bloques) ahora y en el tick anterior. */
    public float swayX, swayZ, pswayX, pswayZ;
    private float swayVx, swayVz, lastX = Float.NaN, lastZ, lastVx, lastVz;
    /** El premio que se resbaló (para verlo caer rebotando): cuál, cuándo y desde dónde. */
    public int slipIdx = -1;
    public long slipTime;
    public float slipX, slipZ, slipDrop;
    private int prevHeld = -1;
    /** Cuándo ganó el último premio y de qué tipo (para la ventanita de premios y las luces). */
    public long winAt = -999;
    public int winKind;
    public int winColorSeed;

    public float swayX(float pt) {
        return pswayX + (swayX - pswayX) * pt;
    }

    public float swayZ(float pt) {
        return pswayZ + (swayZ - pswayZ) * pt;
    }

    public float tiltX(float pt) {
        return ptiltX + (tiltX - ptiltX) * pt;
    }

    public float tiltZ(float pt) {
        return ptiltZ + (tiltZ - ptiltZ) * pt;
    }

    /** Qué tan hundido está el botón (0 a 1). */
    public float press(float pt) {
        if (level == null) {
            return 0;
        }
        float t = level.getGameTime() + pt - pressAt;
        if (t < 0 || t > 9) {
            return 0;
        }
        return t < 2.5F ? t / 2.5F : t < 4.5F ? 1 : Math.max(0, 1 - (t - 4.5F) / 4.5F);
    }

    /** Ticks que le quedan para mover. */
    public int moveLeft() {
        return phase == MOVE ? (int) Math.max(0, phaseStart + ClawRules.MOVE_TICKS - now()) : 0;
    }

    private void setPhase(int ph) {
        phase = ph;
        phaseStart = now();
        sync();
    }

    private RandomSource rnd() {
        return level.getRandom();
    }

    // ------------------------------------------------------------------ jugar

    public void start(ServerPlayer p) {
        if (phase == MOVE && isOwner(p.getUUID())) {
            return;   // volvió a abrir la pantalla
        }
        if (phase != IDLE) {
            Plat.msg(p, Component.translatable("casino.claw.busy", ownerName).withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        if (n == 0) {
            Plat.msg(p, Component.translatable("casino.claw.empty").withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        if (!Tokens.takeCoins(p, 1, worldPosition)) {
            return;
        }
        owner = p.getUUID();
        ownerName = p.getGameProfile().getName();
        input = 0;
        x = px = ClawRules.CHUTE_X;
        z = pz = ClawRules.CHUTE_Z;
        level.playSound(null, worldPosition, ModSounds.SLOT_LEVER.get(), SoundSource.BLOCKS, 0.6F, 1.4F);
        setPhase(MOVE);
    }

    public void input(ServerPlayer p, int bits) {
        if (phase == MOVE && isOwner(p.getUUID()) && input != (bits & 15)) {
            input = bits & 15;
            sync();
        }
    }

    public void dropClaw(ServerPlayer p) {
        if (phase == MOVE && isOwner(p.getUUID())) {
            beginDown();
        }
    }

    private void beginDown() {
        input = 0;
        level.playSound(null, worldPosition.above(), ModSounds.SLOT_LEVER.get(), SoundSource.BLOCKS, 0.35F, 0.7F);
        setPhase(DOWN);
    }

    /** Para probar: la garra ya trae el primer premio sobre la boca y lo suelta (se gana). */
    public void debugWin(ServerPlayer p) {
        if (n == 0 || phase != IDLE) {
            return;
        }
        owner = p.getUUID();
        ownerName = p.getGameProfile().getName();
        held = 0;
        x = px = ClawRules.CHUTE_X;
        z = pz = ClawRules.CHUTE_Z;
        setPhase(RELEASE);
    }

    /** Agachado: con un objeto en la mano lo pone de premio especial; con la mano vacía dice cuál es. */
    public void interactSpecial(ServerPlayer p) {
        ItemStack h = p.getMainHandItem();
        if (h.isEmpty()) {
            Plat.msg(p, Component.translatable("casino.claw.special_info", special.getCount() + " x ", special.getHoverName()).withStyle(ChatFormatting.GOLD), true);
            return;
        }
        if (!(Plat.isOp(p) || p.isCreative() || Plat.isHost(p))) {
            Plat.msg(p, Component.translatable("casino.wheel.no_permission").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (phase != IDLE) {
            Plat.msg(p, Component.translatable("casino.claw.busy", ownerName).withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        ItemStack s = h.copy();
        s.setCount(Math.min(h.getCount(), s.getMaxStackSize()));
        special = s;
        // si no hay cápsula especial en el foso, se pone una
        boolean has = false;
        for (int i = 0; i < n; i++) {
            has |= kinds[i] == ClawRules.SPECIAL;
        }
        if (!has) {
            addPrize(ClawRules.SPECIAL);
        }
        sync();
        level.playSound(null, worldPosition, ModSounds.PRIZE_SET.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        Plat.msg(p, Component.translatable("casino.claw.special_set", s.getCount() + " x ", s.getHoverName()).withStyle(ChatFormatting.GOLD), true);
    }

    // ------------------------------------------------------------------ premios del foso

    private void addPrize(int kind) {
        Random r = new Random(rnd().nextLong());
        if (n >= ClawRules.FULL) {
            // si está lleno, el especial reemplaza a una cápsula chica
            for (int i = 0; i < n; i++) {
                if (kinds[i] == ClawRules.SMALL) {
                    kinds[i] = kind;
                    return;
                }
            }
            return;
        }
        float[] rs = new float[n];
        for (int i = 0; i < n; i++) {
            rs[i] = ClawRules.RADIUS[kinds[i]];
        }
        float[] spot = ClawRules.freeSpot(r, ClawRules.RADIUS[kind], xs, zs, rs, n);
        kinds[n] = kind;
        xs[n] = spot[0];
        zs[n] = spot[1];
        rots[n] = r.nextFloat() * 360;
        n++;
    }

    private void removePrize(int i) {
        for (int k = i; k < n - 1; k++) {
            kinds[k] = kinds[k + 1];
            xs[k] = xs[k + 1];
            zs[k] = zs[k + 1];
            rots[k] = rots[k + 1];
        }
        n--;
    }

    private void fillUp() {
        while (n < ClawRules.FULL) {
            addPrize(ClawRules.randomKind(new Random(rnd().nextLong())));
        }
        if (!special.isEmpty()) {
            addPrize(ClawRules.SPECIAL);
        }
    }

    // ------------------------------------------------------------------ ticks

    @Override
    public void serverTick() {
        if (level == null) {
            return;
        }
        if (n == 0 && phase == IDLE && restock == 0) {
            fillUp();   // máquina nueva
            restock = 1;
            sync();
        }
        long t = now() - phaseStart;
        switch (phase) {
            case IDLE -> {
                // se rellena poco a poco
                if (n < ClawRules.MIN && now() % 100 == 0) {
                    boolean hasSpecial = false;
                    for (int i = 0; i < n; i++) {
                        hasSpecial |= kinds[i] == ClawRules.SPECIAL;
                    }
                    addPrize(!hasSpecial && !special.isEmpty() && rnd().nextInt(5) == 0 ? ClawRules.SPECIAL : ClawRules.randomKind(new Random(rnd().nextLong())));
                    sync();
                }
            }
            case MOVE -> {
                ServerPlayer p = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
                if (p == null || !near(p, 8) || t >= ClawRules.MOVE_TICKS) {
                    beginDown();
                    return;
                }
                float dx = ((input & IN_D) != 0 ? 1 : 0) - ((input & IN_A) != 0 ? 1 : 0);
                float dz = ((input & IN_S) != 0 ? 1 : 0) - ((input & IN_W) != 0 ? 1 : 0);
                if (dx != 0 || dz != 0) {
                    float k = dx != 0 && dz != 0 ? 0.7071F : 1F;
                    float nx = ClawRules.clamp(x + dx * ClawRules.SPEED * k);
                    float nz = ClawRules.clamp(z + dz * ClawRules.SPEED * k);
                    if (nx != x || nz != z) {
                        x = nx;
                        z = nz;
                        if (now() % 6 == 0) {
                            level.playSound(null, worldPosition.above(), ModSounds.SLOT_TICK.get(), SoundSource.BLOCKS, 0.15F, 0.6F);
                        }
                        sync();
                    }
                } else if (t % 20 == 0) {
                    sync();   // para que el reloj se vea al día
                }
            }
            case DOWN -> {
                if (t >= ClawRules.DOWN_TICKS) {
                    int[] res = ClawRules.attempt(new Random(rnd().nextLong()), x, z, kinds, xs, zs, n);
                    held = res[0];
                    slipAt = res[1];
                    level.playSound(null, worldPosition.above(), ModSounds.SLOT_STOP.get(), SoundSource.BLOCKS, 0.6F, 0.8F);
                    setPhase(GRAB);
                }
            }
            case GRAB -> {
                if (t >= ClawRules.GRAB_TICKS) {
                    level.playSound(null, worldPosition.above(), ModSounds.SLOT_LEVER.get(), SoundSource.BLOCKS, 0.35F, 0.9F);
                    setPhase(UP);
                }
            }
            case UP -> {
                if (held >= 0 && t == slipAt) {
                    // ¡se resbaló!
                    Random r = new Random(rnd().nextLong());
                    xs[held] = ClawRules.clamp(x + (r.nextFloat() - 0.5F) * 0.12F);
                    zs[held] = ClawRules.clamp(z + (r.nextFloat() - 0.5F) * 0.12F);
                    if (ClawRules.inChute(xs[held], zs[held], ClawRules.RADIUS[kinds[held]])) {
                        zs[held] = ClawRules.clamp(zs[held] - 0.2F);
                    }
                    rots[held] = r.nextFloat() * 360;
                    held = -1;
                    level.playSound(null, worldPosition.above(), ModSounds.PLINKO_LAND.get(), SoundSource.BLOCKS, 0.8F, 0.8F);
                    ServerPlayer p = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
                    if (p != null) {
                        Plat.msg(p, Component.translatable("casino.claw.slipped").withStyle(ChatFormatting.YELLOW), true);
                    }
                    sync();
                }
                if (t >= ClawRules.UP_TICKS) {
                    carryFromX = x;
                    carryFromZ = z;
                    float d = (float) Math.hypot(ClawRules.CHUTE_X - x, ClawRules.CHUTE_Z - z);
                    carryTicks = Math.max(1, (int) Math.ceil(d / ClawRules.CARRY_SPEED));
                    setPhase(CARRY);
                }
            }
            case CARRY -> {
                float f = Math.min(1F, (t + 1) / (float) carryTicks);
                x = carryFromX + (ClawRules.CHUTE_X - carryFromX) * f;
                z = carryFromZ + (ClawRules.CHUTE_Z - carryFromZ) * f;
                if (f >= 1) {
                    setPhase(RELEASE);
                } else {
                    sync();
                }
            }
            case RELEASE -> {
                if (t == 4) {
                    finish();
                }
                if (t >= ClawRules.DROP_TICKS) {
                    owner = null;
                    setPhase(IDLE);
                }
            }
            default -> setPhase(IDLE);
        }
    }

    /** Se abre la garra sobre la boca: si llevaba algo, es del jugador. */
    private void finish() {
        ServerPlayer p = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        int won = 0;
        if (held >= 0 && held < n) {
            int kind = kinds[held];
            removePrize(held);
            held = -1;
            won = ClawRules.TICKETS[kind];
            lastWinner = ownerName;
            lastKind = kind;
            level.playSound(null, worldPosition, ModSounds.WHEEL_WIN.get(), SoundSource.BLOCKS, 0.9F, kind >= ClawRules.GOLD ? 1.0F : 1.3F);
            if (p != null) {
                Tokens.giveTickets(p, won);
                List<ItemStack> items = new ArrayList<>();
                if (kind == ClawRules.SPECIAL && !special.isEmpty()) {
                    ItemStack it = special.copy();
                    items.add(it);
                    net.minecraftforge.items.ItemHandlerHelper.giveItemToPlayer(p, it.copy());
                }
                if (kind >= ClawRules.GOLD) {
                    Component title = Component.translatable(kind == ClawRules.SPECIAL ? "casino.claw.won_special" : "casino.claw.won_gold");
                    CasinoNet.sendTo(p, new WheelWinPacket(new Prize(title, items, 0, -1, true)));
                }
                Plat.msg(p, Component.translatable("casino.claw.won", won, Component.translatable("casino.claw.kind." + kind)).withStyle(ChatFormatting.GREEN), true);
            }
        } else {
            held = -1;
            if (p != null) {
                Plat.msg(p, Component.translatable("casino.claw.nothing").withStyle(ChatFormatting.GRAY), true);
            }
        }
        if (p != null) {
            Tokens.record(p, CasinoStats.CLAW, 1, won);
        }
        sync();
    }

    @Override
    public void clientTick() {
        px = x;
        pz = z;
        CLIENT.add(this);
        ptiltX = tiltX;
        ptiltZ = tiltZ;
        float tx = 0, tz = 0;
        if (phase == MOVE) {
            if (level != null && level.getGameTime() - localAt < 4) {
                tx = localX;
                tz = localZ;
            } else {
                tx = ((input & IN_D) != 0 ? 1 : 0) - ((input & IN_A) != 0 ? 1 : 0);
                tz = ((input & IN_S) != 0 ? 1 : 0) - ((input & IN_W) != 0 ? 1 : 0);
                if (tx != 0 && tz != 0) {
                    tx *= 0.7071F;
                    tz *= 0.7071F;
                }
            }
        }
        tiltX += (tx - tiltX) * 0.45F;
        tiltZ += (tz - tiltZ) * 0.45F;
        if (phase == DOWN && lastPhase != DOWN && level != null) {
            pressAt = level.getGameTime();
        }
        // vaivén del gancho: un resorte que se atrasa cuando el carrito acelera o frena
        pswayX = swayX;
        pswayZ = swayZ;
        if (Float.isNaN(lastX)) {
            lastX = x;
            lastZ = z;
        }
        float vx = x - lastX, vz = z - lastZ;
        float ax = vx - lastVx, az = vz - lastVz;
        lastX = x;
        lastZ = z;
        lastVx = vx;
        lastVz = vz;
        float hold = held >= 0 && (phase == UP || phase == CARRY) ? 1.3F : 1F;   // con premio pesa más y se mece más
        swayVx += -0.10F * swayX - 0.10F * swayVx - ax * 1.6F * hold;
        swayVz += -0.10F * swayZ - 0.10F * swayVz - az * 1.6F * hold;
        swayX = Math.max(-0.05F, Math.min(0.05F, swayX + swayVx));
        swayZ = Math.max(-0.05F, Math.min(0.05F, swayZ + swayVz));
        if (level != null) {
            long gt = level.getGameTime();
            // se le resbaló el premio mientras subía
            if (prevHeld >= 0 && held < 0 && phase == UP) {
                slipIdx = prevHeld;
                slipTime = gt;
                slipX = x + swayX;
                slipZ = z + swayZ;
                slipDrop = ClawRules.drop(phase, (int) phaseTime(0));
                level.playLocalSound(worldPosition.getX() + 0.5, worldPosition.getY() + 1.2, worldPosition.getZ() + 0.5,
                        ModSounds.PLINKO_LAND.get(), SoundSource.BLOCKS, 0.5F, 1.2F, false);
            }
            // ganó: el premio cae a la ventanita de abajo, con chispas
            if (phase == RELEASE && lastPhase != RELEASE && held >= 0 && held < n) {
                winAt = gt;
                winKind = kinds[held];
                winColorSeed = Float.floatToIntBits(rots[held]);
            }
            long sinceWin = gt - winAt;
            if (sinceWin >= 4 && sinceWin < 40 && sinceWin % 3 == 0) {
                var r = level.getRandom();
                for (int k = 0; k < (winKind >= ClawRules.GOLD ? 4 : 2); k++) {
                    particle(sinceWin < 10 ? net.minecraft.core.particles.ParticleTypes.FIREWORK : net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                            ClawRules.CHUTE_X + (r.nextFloat() - 0.5F) * 0.15F, 0.62F + r.nextFloat() * 0.2F, 0.52F,
                            (r.nextFloat() - 0.5F) * 0.05F, 0.03F + r.nextFloat() * 0.04F, 0.04F + r.nextFloat() * 0.03F);
                }
            }
        }
        prevHeld = held;
        lastPhase = phase;
    }

    // ------------------------------------------------------------------ guardar

    @Override
    protected void writeData(CompoundTag tag) {
        tag.putInt("Phase", phase);
        tag.putLong("PhaseStart", phaseStart);
        if (owner != null) {
            Nbt.putUuid(tag, "Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
        tag.putFloat("X", x);
        tag.putFloat("Z", z);
        tag.putInt("Input", input);
        tag.putFloat("CFX", carryFromX);
        tag.putFloat("CFZ", carryFromZ);
        tag.putInt("CarryTicks", carryTicks);
        int[] a = new int[n * 4];
        for (int i = 0; i < n; i++) {
            a[i * 4] = kinds[i];
            a[i * 4 + 1] = Float.floatToIntBits(xs[i]);
            a[i * 4 + 2] = Float.floatToIntBits(zs[i]);
            a[i * 4 + 3] = Float.floatToIntBits(rots[i]);
        }
        tag.putIntArray("Prizes", a);
        tag.putInt("Held", held);
        tag.putInt("SlipAt", slipAt);
        tag.put("Special", Ser.item(special));
        tag.putInt("Restock", restock);
        tag.putString("LastWinner", lastWinner);
        tag.putInt("LastKind", lastKind);
    }

    @Override
    protected void readData(CompoundTag tag) {
        phase = Nbt.i(tag, "Phase");
        phaseStart = Nbt.l(tag, "PhaseStart");
        owner = Nbt.hasUuid(tag, "Owner") ? Nbt.uuid(tag, "Owner") : null;
        ownerName = Nbt.s(tag, "OwnerName");
        x = Nbt.has(tag, "X") ? Nbt.f(tag, "X") : ClawRules.CHUTE_X;
        z = Nbt.has(tag, "Z") ? Nbt.f(tag, "Z") : ClawRules.CHUTE_Z;
        input = Nbt.i(tag, "Input");
        carryFromX = Nbt.f(tag, "CFX");
        carryFromZ = Nbt.f(tag, "CFZ");
        carryTicks = Nbt.i(tag, "CarryTicks");
        int[] a = Nbt.ia(tag, "Prizes");
        n = Math.min(ClawRules.FULL, a.length / 4);
        for (int i = 0; i < n; i++) {
            kinds[i] = Math.max(0, Math.min(ClawRules.KINDS - 1, a[i * 4]));
            xs[i] = Float.intBitsToFloat(a[i * 4 + 1]);
            zs[i] = Float.intBitsToFloat(a[i * 4 + 2]);
            rots[i] = Float.intBitsToFloat(a[i * 4 + 3]);
        }
        held = Nbt.has(tag, "Held") ? Nbt.i(tag, "Held") : -1;
        slipAt = Nbt.i(tag, "SlipAt");
        if (Nbt.has(tag, "Special")) {
            special = Ser.item(tag.get("Special"));
        }
        restock = Nbt.i(tag, "Restock");
        lastWinner = Nbt.s(tag, "LastWinner");
        lastKind = Nbt.has(tag, "LastKind") ? Nbt.i(tag, "LastKind") : -1;
    }
}
