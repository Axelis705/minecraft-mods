package com.axelismon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * La canasta que lleva un Pokémon en el viaje rápido. Tiene tres partes: despega de una parada, aterriza en otra y, ya sin pasajero, se va. El lugar
 * sale de la edad, así que el servidor y el cliente lo calculan igual y se mueve parejo.
 */
public final class Vuelo extends Entity {
    public static final int DESPEGA = 0;
    public static final int ATERRIZA = 1;
    public static final int SE_VA = 2;
    /** Cuánto dura cada cosa, en ticks. */
    public static final int ESPERA = 34;
    public static final int SUBE = 96;
    /** Mientras se ven las nubes, el otro lado termina de cargar. */
    public static final int NUBES = 46;
    public static final int BAJA = 100;
    public static final int REPOSA = 12;

    public static EntityType<Vuelo> tipo;
    private static final EntityDataAccessor<Integer> ZONA = SynchedEntityData.defineId(Vuelo.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FASE = SynchedEntityData.defineId(Vuelo.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EDAD = SynchedEntityData.defineId(Vuelo.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> POKEMON = SynchedEntityData.defineId(Vuelo.class, EntityDataSerializers.STRING);

    public int edad;
    /** Solo en el servidor: a qué zona va. */
    public int destino;

    public Vuelo(EntityType<? extends Vuelo> t, Level w) {
        super(t, w);
        noPhysics = true;
        setNoGravity(true);
    }

    public static Vuelo crear(Level w, int zona, int fase, String pokemon) {
        Vuelo v = new Vuelo(tipo, w);
        v.entityData.set(ZONA, zona);
        v.entityData.set(POKEMON, pokemon);
        v.fase(fase);
        v.colocar();
        v.setOldPosAndRot();
        return v;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(ZONA, 1);
        b.define(FASE, DESPEGA);
        b.define(EDAD, 0);
        b.define(POKEMON, "pidgeot");
    }

    public int zona() {
        return entityData.get(ZONA);
    }

    public int fase() {
        return entityData.get(FASE);
    }

    public String pokemon() {
        return entityData.get(POKEMON);
    }

    public void fase(int f) {
        entityData.set(FASE, f);
        edad = 0;
        entityData.set(EDAD, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> d) {
        super.onSyncedDataUpdated(d);
        if (level().isClientSide && (FASE.equals(d) || EDAD.equals(d) && Math.abs(entityData.get(EDAD) - edad) > 4)) {
            edad = entityData.get(EDAD);
        }
    }

    /** Qué tan lejos va en el camino, de 0 (plataforma) a 1 (nubes). */
    public double avance(float pt) {
        float e = edad + pt;
        return switch (fase()) {
            case ATERRIZA -> 1 - Mth.clamp((e - NUBES) / BAJA, 0, 1);
            default -> Mth.clamp((e - ESPERA) / SUBE, 0, 1);
        };
    }

    public boolean termino() {
        return edad >= (fase() == ATERRIZA ? NUBES + BAJA + REPOSA : ESPERA + SUBE);
    }

    private void colocar() {
        Paradas.Parada p = Paradas.de(zona());
        if (p == null) {
            return;
        }
        Vec3 a = Paradas.camino(p, avance(0));
        setPos(a);
        float g = switch (fase()) {
            case ATERRIZA -> p.rumbo + 180;
            case SE_VA -> p.rumbo + 180 * (1 - Mth.clamp(edad / (float) ESPERA, 0, 1)); // se da la vuelta antes de irse
            default -> p.rumbo;
        };
        setYRot(Mth.wrapDegrees(g));
    }

    @Override
    public void tick() {
        setOldPosAndRot();
        yRotO = getYRot();
        edad++;
        colocar();
        // que no gire por el lado largo al pasar de 180 a −180
        while (getYRot() - yRotO > 180) {
            yRotO += 360;
        }
        while (getYRot() - yRotO < -180) {
            yRotO -= 360;
        }
        if (!level().isClientSide) {
            if (edad % 10 == 0) {
                entityData.set(EDAD, edad);
            }
            if (getFirstPassenger() != null) {
                getFirstPassenger().fallDistance = 0;
            }
            com.axelismon.serie.Vuelos.tick(this);
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yr, float xr, int pasos) {
        // el lugar lo calcula cada quien
    }

    @Override
    protected boolean canAddPassenger(Entity e) {
        return getPassengers().isEmpty();
    }

    @Override
    public boolean hurt(DamageSource s, float d) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 200 * 200;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
    }
}
