package com.endupdate.dragon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * La punta de la cadena rota que el dragón lleva en el collar. Cuelga de él como un péndulo; el jugador se agarra (clic derecho, o
 * saltando hacia ella), se balancea con sus teclas de caminar y, si la cadena toca una torre, se enreda. Quién la mueve es el
 * {@link Guardian}: así los dos van siempre en el mismo tick.
 */
public class Cadena extends Entity {
    private static final EntityDataAccessor<Integer> DUENO = SynchedEntityData.defineId(Cadena.class, EntityDataSerializers.INT);
    /** Enredada en una torre (centro x, radio, centro z): ya no se mueve. */
    private static final EntityDataAccessor<java.util.Optional<net.minecraft.core.BlockPos>> FIJA = SynchedEntityData.defineId(Cadena.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    static final int CABEN = 4;

    /** (Servidor) Quién se acaba de soltar, y hasta cuándo no se vuelve a agarrar solo por tocarla. */
    private final Map<UUID, Integer> soltados = new HashMap<>();
    Vec3 antes;

    public Cadena(EntityType<? extends Cadena> t, Level l) {
        super(t, l);
        this.noPhysics = true;
        //#if MC < 1.21.2
        this.noCulling = true;
        //#endif
        setNoGravity(true);
    }

    void dueno(Guardian g) {
        entityData.set(DUENO, g.getId());
    }

    public Guardian dueno() {
        return level().getEntity(entityData.get(DUENO)) instanceof Guardian g ? g : null;
    }

    public boolean fija() {
        return entityData.get(FIJA).isPresent();
    }

    /** La torre en que está enredada: x y z del centro, y en la altura el radio (null si cuelga libre). */
    public net.minecraft.core.BlockPos torre() {
        return entityData.get(FIJA).orElse(null);
    }

    void fijar(net.minecraft.core.BlockPos t) {
        entityData.set(FIJA, java.util.Optional.of(t));
    }

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder b) {
    //$$     b.define(DUENO, -1);
    //$$     b.define(FIJA, java.util.Optional.empty());
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
        entityData.define(DUENO, -1);
        entityData.define(FIJA, java.util.Optional.empty());
    }
    //#endif

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            //#if MC >= 26.1
            //$$ getInterpolation().interpolate();
            //#else
            if (pasos > 0) {
                setPos(getX() + (lx - getX()) / pasos, getY() + (ly - getY()) / pasos, getZ() + (lz - getZ()) / pasos);
                pasos--;
            }
            //#endif
            return;
        }
        Guardian g = dueno();
        if (g == null || !g.isAlive()) {
            ejectPassengers();
            discard();
            return;
        }
        if (fija() || !g.sePuedeAgarrar()) {
            return;
        }
        // saltando hacia ella también se agarra: apuntarle a algo que se mueve no siempre es fácil
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.9))) {
            if (!p.isPassenger() && !p.onGround() && !p.isShiftKeyDown() && !p.isSpectator() && !p.getAbilities().flying
                    && soltados.getOrDefault(p.getUUID(), 0) < tickCount) {
                agarrar(p);
            }
        }
    }

    // (cliente) llega a cada posición en 3 ticks, igual que el dragón: así los dos se mueven a la par y sin saltos
    //#if MC >= 26.1
    //$$ @Override
    //$$ protected net.minecraft.world.entity.InterpolationHandler createInterpolationHandler() {
    //$$     return net.minecraft.world.entity.SteppedInterpolationHandler.create(this);
    //$$ }
    //#else
    private int pasos;
    private double lx, ly, lz;

    @Override
    //#if MC >= 1.20.2
    //$$ public void lerpTo(double x, double y, double z, float yaw, float pitch, int n) {
    //#else
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int n, boolean tp) {
    //#endif
        lx = x;
        ly = y;
        lz = z;
        pasos = 3;
    }
    //#endif

    private boolean agarrar(Player p) {
        if (!canAddPassenger(p) || !p.startRiding(this)) {
            return false;
        }
        if (p instanceof ServerPlayer sp && dueno() != null) {
            com.axeliscore.anim.mc.PosesJugador.tocar(sp, com.axeliscore.plat.Ids.rl(com.endupdate.EndUpdate.MODID, "animations/jugador.animation.json"), "colgado");
            dueno().seAgarro(sp);
        }
        return true;
    }

    @Override
    //#if MC >= 26.1
    //$$ public InteractionResult interact(Player p, InteractionHand mano, Vec3 donde) {
    //#else
    public InteractionResult interact(Player p, InteractionHand mano) {
    //#endif
        Guardian g = dueno();
        if (g == null || fija() || p.isPassenger() || !g.sePuedeAgarrar()) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide()) {
            return agarrar(p) ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canAddPassenger(Entity e) {
        return e instanceof Player && getPassengers().size() < CABEN;
    }

    /** Al soltarse baja flotando: colgarse nunca debe matar por la caída. */
    @Override
    protected void removePassenger(Entity e) {
        super.removePassenger(e);
        if (e instanceof Player p && !level().isClientSide()) {
            soltados.put(p.getUUID(), tickCount + 30);
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 140, 0, false, false, true));
            p.resetFallDistance();
            if (p instanceof ServerPlayer sp) {
                com.axeliscore.anim.mc.PosesJugador.parar(sp);
            }
        }
    }

    @Override
    protected void positionRider(Entity e, Entity.MoveFunction f) {
        int i = getPassengers().indexOf(e), n = getPassengers().size();
        double a = n <= 1 ? 0 : i * Math.PI * 2 / n, r = n <= 1 ? 0 : 0.55;
        // cuelga con los brazos arriba, de la parte de abajo del anillo; si está recién agarrado del piso, no se hunde en él
        Guardian g = dueno();
        Vec3 u = g == null ? new Vec3(0, -1, 0) : position().subtract(g.collar(1F)).normalize();
        double x = getX() + u.x * 2.4 + Math.cos(a) * r, z = getZ() + u.z * 2.4 + Math.sin(a) * r, y = getY() + 1 + u.y * 2.4 - 1.92;
        int h = level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, net.minecraft.util.Mth.floor(x), net.minecraft.util.Mth.floor(z));
        if (h > y && h < getY() + 1.5) {
            y = Math.min(h, getY());
        }
        f.accept(e, x, y, z);
        e.resetFallDistance();
    }

    @Override
    public Vec3 getDismountLocationForPassenger(net.minecraft.world.entity.LivingEntity e) {
        return e.position();
    }

    /** Va colgado, no sentado. */
    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved() && !fija();
    }

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public boolean hurtServer(net.minecraft.server.level.ServerLevel l, net.minecraft.world.damagesource.DamageSource s, float n) {
    //$$     return false;
    //$$ }
    //#else
    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource s, float n) {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(20);
    }
    //#endif

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 200 * 200;
    }

    //#if MC >= 1.21.6
    //$$ @Override
    //$$ protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput t) {
    //$$ }
    //$$
    //$$ @Override
    //$$ protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput t) {
    //$$ }
    //#else
    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
    }
    //#endif

    //#if MC < 1.20.5
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }
    //#endif
}
