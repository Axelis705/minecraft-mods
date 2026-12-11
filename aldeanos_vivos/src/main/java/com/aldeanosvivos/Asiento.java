package com.aldeanosvivos;

import net.minecraft.core.BlockPos;
//#if MC >= 1.20.5
//$$ import net.minecraft.network.syncher.SynchedEntityData;
//#endif
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * El asiento invisible de un aldeano que mira el horizonte: queda en la orilla, con las piernas colgando hacia afuera. Recuerda (en sus
 * etiquetas, que Minecraft guarda igual en todas las versiones) dónde pararse al levantarse, para no caerse por la orilla.
 */
public class Asiento extends Entity {
    static final String SITIO = "av_sitio:", MIRA = "av_mira:";
    private BlockPos sitio;
    private float mira;
    private long hasta = -1;

    public Asiento(EntityType<? extends Asiento> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    void preparar(BlockPos sitio, float mira, long hasta) {
        this.sitio = sitio.immutable();
        this.mira = mira;
        this.hasta = hasta;
        addTag(SITIO + sitio.getX() + "," + sitio.getY() + "," + sitio.getZ());
        addTag(MIRA + Math.round(mira));
    }

    public BlockPos sitio() {
        return sitio;
    }

    public float mira() {
        return mira;
    }

    public long hasta() {
        return hasta;
    }

    /** Si se cargó del disco, sus datos vienen de las etiquetas (y el aldeano se levanta enseguida: ya pasó su rato). */
    private boolean leer() {
        for (String t : com.aldeanosvivos.plat.Tipos.etiquetas(this)) {
            try {
                if (t.startsWith(SITIO)) {
                    String[] p = t.substring(SITIO.length()).split(",");
                    sitio = new BlockPos(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
                } else if (t.startsWith(MIRA)) {
                    mira = Float.parseFloat(t.substring(MIRA.length()));
                }
            } catch (RuntimeException e) {
                return false;
            }
        }
        hasta = 0;
        return sitio != null;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel)) {
            return;
        }
        Entity p = getFirstPassenger();
        if (p == null) {
            if (tickCount > 3) {
                discard();
            }
            return;
        }
        if (sitio == null && !leer()) {
            ejectPassengers();
            discard();
            return;
        }
        if (p instanceof Mob m) {
            Horizonte.sentado(this, m);
        }
    }

    /** Si algo lo baja (Minecraft o otro mod), que caiga parado en la orilla y no hacia el precipicio. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity e) {
        return sitio != null ? Vec3.atBottomCenterOf(sitio) : super.getDismountLocationForPassenger(e);
    }

    // ------------------------------------------------------------------ dónde queda sentado (se ajusta al sentarlo, ver Horizonte)

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected Vec3 getPassengerAttachmentPoint(Entity e, net.minecraft.world.entity.EntityDimensions d, float escala) {
    //$$     return Vec3.ZERO;
    //$$ }
    //#else
    @Override
    public double getPassengersRidingOffset() {
        return 0;
    }
    //#endif

    // ------------------------------------------------------------------ lo de siempre de una entidad

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder b) {
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
    }
    //#endif

    //#if MC >= 1.21.6
    //$$ @Override
    //$$ protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput out) {
    //$$ }
    //$$
    //$$ @Override
    //$$ protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput in) {
    //$$ }
    //#else
    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
    }
    //#endif

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public boolean hurtServer(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
    //$$     return false;
    //$$ }
    //#endif

    //#if MC < 1.20.5
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(this);
    }
    //#endif

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }
}
