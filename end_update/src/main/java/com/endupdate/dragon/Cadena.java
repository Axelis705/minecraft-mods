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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * La punta de la cadena rota que el dragón lleva en el collar. Cuelga de él como un péndulo hasta que un jugador la toma (clic derecho, o
 * saltando hacia ella): desde ahí va en su mano y él corre con ella para enredarla en una torre ({@link Vuelta}). Quien la mueve es el
 * {@link Guardian}: así los dos van siempre en el mismo tick.
 */
public class Cadena extends Entity {
    private static final EntityDataAccessor<Integer> DUENO = SynchedEntityData.defineId(Cadena.class, EntityDataSerializers.INT);
    /** Quién la lleva (el número de la entidad, o -1). */
    private static final EntityDataAccessor<Integer> PORTADOR = SynchedEntityData.defineId(Cadena.class, EntityDataSerializers.INT);
    /** La torre que está rodeando: x y z del centro, y en la altura el radio. */
    private static final EntityDataAccessor<java.util.Optional<net.minecraft.core.BlockPos>> TORRE = SynchedEntityData.defineId(Cadena.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Float> GIRO = SynchedEntityData.defineId(Cadena.class, EntityDataSerializers.FLOAT);
    /** Cuánto falta: 0 suelta, 1 ya enredada. */
    private static final EntityDataAccessor<Float> AVANCE = SynchedEntityData.defineId(Cadena.class, EntityDataSerializers.FLOAT);
    /** Ticks para el siguiente tirón del dragón (0: no viene ninguno). */
    private static final EntityDataAccessor<Integer> TENSA = SynchedEntityData.defineId(Cadena.class, EntityDataSerializers.INT);
    /** Ya se enredó: no se mueve más. */
    private static final EntityDataAccessor<Boolean> FIJA = SynchedEntityData.defineId(Cadena.class, EntityDataSerializers.BOOLEAN);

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

    void llevar(Entity p) {
        entityData.set(PORTADOR, p == null ? -1 : p.getId());
        if (p == null) {
            entityData.set(TORRE, java.util.Optional.empty());
            entityData.set(AVANCE, 0F);
            entityData.set(TENSA, 0);
        }
    }

    /** Quién la lleva en la mano, o null. */
    public Player portador() {
        return level().getEntity(entityData.get(PORTADOR)) instanceof Player p ? p : null;
    }

    public net.minecraft.core.BlockPos torre() {
        return entityData.get(TORRE).orElse(null);
    }

    public float giro() {
        return entityData.get(GIRO);
    }

    public float avance() {
        return entityData.get(AVANCE);
    }

    public int tensa() {
        return entityData.get(TENSA);
    }

    void tensar(int n) {
        entityData.set(TENSA, n);
    }

    public boolean fija() {
        return entityData.get(FIJA);
    }

    void fijar() {
        entityData.set(FIJA, true);
        entityData.set(PORTADOR, -1);
        entityData.set(TENSA, 0);
    }

    /** La vuelta que lleva (null: no toca ninguna torre). */
    void rodear(net.minecraft.core.BlockPos torre, double giro, float avance) {
        java.util.Optional<net.minecraft.core.BlockPos> t = java.util.Optional.ofNullable(torre);
        if (!t.equals(entityData.get(TORRE))) {
            entityData.set(TORRE, t);
        }
        entityData.set(GIRO, (float) giro);
        entityData.set(AVANCE, avance);
    }

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder b) {
    //$$     b.define(DUENO, -1);
    //$$     b.define(PORTADOR, -1);
    //$$     b.define(TORRE, java.util.Optional.empty());
    //$$     b.define(GIRO, 0F);
    //$$     b.define(AVANCE, 0F);
    //$$     b.define(TENSA, 0);
    //$$     b.define(FIJA, false);
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
        entityData.define(DUENO, -1);
        entityData.define(PORTADOR, -1);
        entityData.define(TORRE, java.util.Optional.empty());
        entityData.define(GIRO, 0F);
        entityData.define(AVANCE, 0F);
        entityData.define(TENSA, 0);
        entityData.define(FIJA, false);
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
            discard();
            return;
        }
        if (!g.sePuedeAgarrar()) {
            return;
        }
        // saltando hacia ella también se toma: apuntarle a algo que se mueve no siempre es fácil
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.9))) {
            if (p instanceof ServerPlayer sp && !p.onGround() && g.puedeLlevar(sp)) {
                g.tomarCadena(sp);
                return;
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

    @Override
    //#if MC >= 26.1
    //$$ public InteractionResult interact(Player p, InteractionHand mano, Vec3 donde) {
    //#else
    public InteractionResult interact(Player p, InteractionHand mano) {
    //#endif
        Guardian g = dueno();
        if (g == null || !g.sePuedeAgarrar()) {
            return InteractionResult.PASS;
        }
        if (p instanceof ServerPlayer sp) {
            return g.puedeLlevar(sp) && g.tomarCadena(sp) ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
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
