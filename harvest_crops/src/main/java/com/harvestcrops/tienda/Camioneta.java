package com.harvestcrops.tienda;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Pose;
import com.axeliscore.character.CoreMob;
import com.axeliscore.plat.Plat;
import com.harvestcrops.HarvestCrops;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * La camioneta de "???": llega manejando por un lado, se da la vuelta, se estaciona de reversa junto a los cultivos (con su "pip pip"),
 * sube el toldo y baja la compuerta: ahí está la tienda. Si la granja se acaba, cierra y se va. No se le puede hacer daño.
 */
public class Camioneta extends CoreMob {
    public static final byte LLEGA = 0, REVERSA = 1, ABIERTA = 2, SE_VA = 3;
    private static final EntityDataAccessor<Byte> ESTADO = SynchedEntityData.defineId(Camioneta.class, EntityDataSerializers.BYTE);
    UUID granja;
    /** Dónde se estaciona, desde dónde se echa de reversa y hacia dónde mira al final. */
    Vec3 destino, previo;
    float yawFinal;
    private int t, sinAvanzar;
    private Vec3 antes;
    UUID vendedor;
    /** (Cliente) Lo que han girado las llantas. */
    private float rodado, rodadoO;
    private double cx, cz;

    public Camioneta(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        setNoGravity(true);
        setPersistenceRequired();
        Plat.invulnerable(this);
        setCustomName(Component.translatable(HarvestCrops.MODID + ".camioneta.nombre"));
    }

    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 100.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder b) {
    //$$     super.defineSynchedData(b);
    //$$     b.define(ESTADO, LLEGA);
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ESTADO, LLEGA);
    }
    //#endif

    public byte estado() {
        return entityData.get(ESTADO);
    }

    void estado(byte e) {
        entityData.set(ESTADO, e);
        t = 0;
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean shouldShowName() {
        return false;
    }

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
    //$$     return false;
    //$$ }
    //#else
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }
    //#endif

    private static double suelo(Level l, double x, double z) {
        return l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
    }

    /** Avanza (o recula) hacia {@code a}; devuelve true al llegar. */
    private boolean ir(Vec3 a, double vel, boolean reversa) {
        double dx = a.x - getX(), dz = a.z - getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < 0.35) {
            return true;
        }
        double v = Math.min(vel, 0.06 + d * 0.06);
        double nx = getX() + dx / d * v, nz = getZ() + dz / d * v;
        double y = getY() + (suelo(level(), nx, nz) - getY()) * 0.35;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)) + (reversa ? 180F : 0F);
        if (reversa) {
            yaw = yawFinal;
        }
        float giro = Mth.wrapDegrees(yaw - getYRot());
        setYRot(getYRot() + Mth.clamp(giro, -6F, 6F));
        setPos(nx, y, nz);
        return false;
    }

    @Override
    public void aiStep() {
        this.noPhysics = true;
        setDeltaMovement(Vec3.ZERO);
        super.aiStep();
        if (level().isClientSide()) {
            // las llantas giran con lo que avanza
            rodadoO = rodado;
            double dx = getX() - cx, dz = getZ() - cz;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < 2) {
                float adelante = (float) (dx * -Math.sin(Math.toRadians(getYRot())) + dz * Math.cos(Math.toRadians(getYRot())));
                rodado += adelante / (6F / 16F);
            }
            cx = getX();
            cz = getZ();
            yBodyRot = yHeadRot = getYRot();
            return;
        }
        yBodyRot = yHeadRot = getYRot();
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        t++;
        switch (estado()) {
            case LLEGA -> {
                if (destino == null || previo == null) {
                    estado(ABIERTA);
                    return;
                }
                if (t % 30 == 0) {
                    sonar("camioneta.motor", 0.8F, 1F);
                }
                if (ir(previo, 0.34, false) || atorada()) {
                    estado(REVERSA);
                }
            }
            case REVERSA -> {
                if (t % 8 == 0) {
                    sonar("camioneta.reversa", 0.7F, 1F);
                }
                if (ir(destino, 0.12, true) || t > 200) {
                    setPos(destino.x, suelo(level(), destino.x, destino.z), destino.z);
                    setYRot(yawFinal);
                    estado(ABIERTA);
                    playAction("abrir");
                    sonar("camioneta.claxon", 1.4F, 1F);
                    sonar("camioneta.toldo", 1F, 1F);
                    Tiendas.llego(sl, this);
                }
            }
            case ABIERTA -> {
                if (yawFinal != getYRot()) {
                    setYRot(yawFinal);
                }
                if (t % 100 == 0) {
                    Tiendas.revisar(sl, this);
                }
            }
            default -> {
                if (t == 1) {
                    sonar("camioneta.claxon", 1.2F, 0.9F);
                }
                if (t % 30 == 0) {
                    sonar("camioneta.motor", 0.8F, 1F);
                }
                Vec3 lejos = position().add(Vec3.directionFromRotation(0, getYRot()).scale(10));
                ir(lejos, 0.36, false);
                if (t > 220) {
                    discard();
                }
            }
        }
    }

    /** Lleva 3 segundos sin avanzar (algo la tapa): se salta ese tramo. */
    private boolean atorada() {
        if (antes != null && position().distanceToSqr(antes) < 0.0004) {
            sinAvanzar++;
        } else {
            sinAvanzar = 0;
        }
        antes = position();
        if (sinAvanzar > 60 || t > 900) {
            setPos(previo.x, suelo(level(), previo.x, previo.z), previo.z);
            return true;
        }
        return false;
    }

    private void sonar(String id, float vol, float tono) {
        level().playSound(null, getX(), getY(), getZ(), com.harvestcrops.registry.ModSounds.TODOS.get(id).get(),
                net.minecraft.sounds.SoundSource.NEUTRAL, vol, tono);
    }

    void irse() {
        estado(SE_VA);
        playAction("cerrar");
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && !level().isClientSide() && player instanceof ServerPlayer sp && estado() == ABIERTA) {
            Tiendas.abrir(sp);
        }
        return Plat.ok(level().isClientSide());
    }

    // ------------------------------------------------------------------ animación (cliente)

    @Override
    public void axAnimate(AnimHost h, float pt) {
        axActions(h, n -> "accion");
        var an = h.animator();
        byte e = estado();
        if (e == ABIERTA) {
            an.play("base", h.clip("abierta"), 0.4F, 1F, false);
        } else {
            an.play("base", h.clip("cerrada"), 0.3F, 1F, false);
        }
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        var geo = h.geo();
        if (geo == null) {
            return;
        }
        float giro = Mth.lerp(pt, rodadoO, rodado);
        for (String r : new String[] {"rueda_di", "rueda_dd", "rueda_ti", "rueda_td"}) {
            int b = geo.bone(r);
            if (b >= 0) {
                pose.addRot(b, giro, 0, 0);
            }
        }
    }

    // ------------------------------------------------------------------ guardar

    private static UUID id(String s) {
        try {
            return s == null || s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    //#if MC >= 1.21.6
    //$$ @Override
    //$$ protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput out) {
    //$$     super.addAdditionalSaveData(out);
    //$$     out.putString("HcGranja", granja == null ? "" : granja.toString());
    //$$     out.putString("HcVendedor", vendedor == null ? "" : vendedor.toString());
    //$$     out.putFloat("HcYaw", yawFinal);
    //$$     out.putInt("HcEstado", estado() == SE_VA ? SE_VA : ABIERTA);
    //$$ }
    //$$
    //$$ @Override
    //$$ protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput in) {
    //$$     super.readAdditionalSaveData(in);
    //$$     granja = id(in.getStringOr("HcGranja", ""));
    //$$     vendedor = id(in.getStringOr("HcVendedor", ""));
    //$$     yawFinal = in.getFloatOr("HcYaw", getYRot());
    //$$     entityData.set(ESTADO, (byte) in.getIntOr("HcEstado", ABIERTA));
    //$$ }
    //#else
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("HcGranja", granja == null ? "" : granja.toString());
        tag.putString("HcVendedor", vendedor == null ? "" : vendedor.toString());
        tag.putFloat("HcYaw", yawFinal);
        tag.putInt("HcEstado", estado() == SE_VA ? SE_VA : ABIERTA);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        granja = id(com.axeliscore.plat.Nbt.s(tag, "HcGranja"));
        vendedor = id(com.axeliscore.plat.Nbt.s(tag, "HcVendedor"));
        yawFinal = com.axeliscore.plat.Nbt.f(tag, "HcYaw");
        entityData.set(ESTADO, (byte) com.axeliscore.plat.Nbt.i(tag, "HcEstado"));
    }
    //#endif
}
