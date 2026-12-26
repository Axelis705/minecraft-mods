package com.endupdate.dragon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraftforge.entity.PartEntity;

/** Un pedazo del dragón al que se le puede pegar (cabeza, cuello, pecho...): el dragón es demasiado largo para una sola caja. */
public class Parte extends PartEntity<Guardian> {
    public final String nombre;
    private final EntityDimensions medida;
    /** Cuánto cuenta un golpe aquí. */
    final float cuenta;

    /** Si es uno de sus cristales, cuál (-1: no lo es). */
    final int cristal;

    Parte(Guardian g, String nombre, float ancho, float alto, float cuenta) {
        this(g, nombre, ancho, alto, cuenta, -1);
    }

    Parte(Guardian g, String nombre, float ancho, float alto, float cuenta, int cristal) {
        super(g);
        this.cristal = cristal;
        this.nombre = nombre;
        this.medida = EntityDimensions.scalable(ancho, alto);
        this.cuenta = cuenta;
        this.noPhysics = true;
        refreshDimensions();
    }

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public boolean hurtServer(net.minecraft.server.level.ServerLevel l, DamageSource s, float n) {
    //$$     return !isInvulnerableToBase(s) && getParent().hurtServer(l, s, n * getParent().enSuArmadura(s, cuenta, cristal));
    //$$ }
    //#else
    @Override
    public boolean hurt(DamageSource s, float n) {
        return !isInvulnerableTo(s) && getParent().hurt(s, n * getParent().enSuArmadura(s, cuenta, cristal));
    }
    //#endif

    @Override
    public boolean isPickable() {
        return getParent().isAlive();
    }

    @Override
    public boolean is(Entity e) {
        return this == e || getParent() == e;
    }

    @Override
    public EntityDimensions getDimensions(Pose p) {
        return medida == null ? super.getDimensions(p) : medida;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
    }
    //#endif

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
}
