package com.renacer.cuerpo;

import com.renacer.Muerte;
import com.renacer.Registros;
import com.renacer.datos.Alma;
import com.renacer.datos.Almas;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.IPacket;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.fml.network.NetworkHooks;

import java.util.Optional;
import java.util.UUID;

/**
 * El cuerpo de un jugador muerto, tendido donde cayó, con su reliquia flotando encima (y un rayo de luz para encontrarlo de lejos).
 * Nada lo daña. Con clic derecho se le saca la reliquia. Cuando su dueño renace, el cuerpo se deshace en almas.
 */
public class CuerpoEntity extends Entity {
    private static final DataParameter<Optional<UUID>> DUENO = EntityDataManager.defineId(CuerpoEntity.class, DataSerializers.OPTIONAL_UUID);
    private static final DataParameter<String> NOMBRE = EntityDataManager.defineId(CuerpoEntity.class, DataSerializers.STRING);
    private static final DataParameter<String> PIEL = EntityDataManager.defineId(CuerpoEntity.class, DataSerializers.STRING);
    private static final DataParameter<Boolean> RELIQUIA = EntityDataManager.defineId(CuerpoEntity.class, DataSerializers.BOOLEAN);
    /** Ticks que le quedan al deshacerse (-1 = no se está deshaciendo). */
    private static final DataParameter<Integer> DESHACER = EntityDataManager.defineId(CuerpoEntity.class, DataSerializers.INT);
    public static final int TIEMPO_DESHACER = 50;

    public CuerpoEntity(EntityType<? extends CuerpoEntity> t, World w) {
        super(t, w);
        setNoGravity(true);
        setInvulnerable(true);
    }

    public static CuerpoEntity crear(World w, UUID dueno, String nombre, String piel, double x, double y, double z, float giro) {
        CuerpoEntity c = new CuerpoEntity(Registros.CUERPO.get(), w);
        c.entityData.set(DUENO, Optional.of(dueno));
        c.entityData.set(NOMBRE, nombre);
        c.entityData.set(PIEL, piel == null ? "" : piel);
        c.entityData.set(RELIQUIA, true);
        c.moveTo(x, y, z, giro, 0);
        return c;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DUENO, Optional.empty());
        entityData.define(NOMBRE, "");
        entityData.define(PIEL, "");
        entityData.define(RELIQUIA, true);
        entityData.define(DESHACER, -1);
    }

    public UUID dueno() {
        return entityData.get(DUENO).orElse(null);
    }

    public String nombre() {
        return entityData.get(NOMBRE);
    }

    public String piel() {
        return entityData.get(PIEL);
    }

    public boolean conReliquia() {
        return entityData.get(RELIQUIA);
    }

    public void ponerReliquia(boolean si) {
        entityData.set(RELIQUIA, si);
    }

    public int deshacer() {
        return entityData.get(DESHACER);
    }

    /** Empieza a deshacerse (su dueño renació). */
    public void deshacerse() {
        if (deshacer() < 0) {
            entityData.set(DESHACER, TIEMPO_DESHACER);
            entityData.set(RELIQUIA, false);
        }
    }

    @Override
    public void tick() {
        super.tick();
        int d = deshacer();
        if (level.isClientSide) {
            if (d >= 0) {
                for (int i = 0; i < 3; i++) {
                    level.addParticle(i == 0 ? ParticleTypes.SOUL : ParticleTypes.SOUL_FIRE_FLAME, getX() + (random.nextDouble() - 0.5) * 1.2,
                            getY() + random.nextDouble() * 0.3, getZ() + (random.nextDouble() - 0.5) * 1.2, 0, 0.04 + random.nextDouble() * 0.04, 0);
                }
            } else if (conReliquia() && tickCount % 9 == 0) {
                level.addParticle(ParticleTypes.SOUL, getX() + (random.nextDouble() - 0.5) * 0.8, getY() + 0.2, getZ() + (random.nextDouble() - 0.5) * 0.8,
                        0, 0.03, 0);
            }
            return;
        }
        if (d > 0) {
            entityData.set(DESHACER, d - 1);
        } else if (d == 0) {
            remove();
            return;
        }
        if (tickCount % 40 == 7 && level instanceof ServerWorld) {
            UUID u = dueno();
            Almas almas = Almas.get(((ServerWorld) level).getServer());
            Alma a = u == null ? null : almas.de(u);
            if (a == null || a.estado == Alma.PENDIENTE) {
                deshacerse();
            } else if (a.cuerpo != null && !a.cuerpo.equals(getUUID())) {
                // hay otro cuerpo más nuevo de la misma persona (la reliquia regresó a otro lado): este sobra
                remove();
            } else {
                boolean debe = a.estado == Alma.CUERPO;
                if (conReliquia() != debe) {
                    ponerReliquia(debe);
                }
            }
        }
    }

    @Override
    public ActionResultType interact(PlayerEntity p, Hand mano) {
        if (!conReliquia() || deshacer() >= 0 || p.isSpectator()) {
            return ActionResultType.PASS;
        }
        if (level.isClientSide) {
            return ActionResultType.SUCCESS;
        }
        if (p instanceof ServerPlayerEntity) {
            Muerte.sacarReliquia((ServerPlayerEntity) p, this);
        }
        return ActionResultType.CONSUME;
    }

    @Override
    public boolean hurt(DamageSource s, float f) {
        return false;
    }

    /**
     * {@code /kill} y los que limpian entidades no se llevan un cuerpo mientras su alma vaga con la reliquia ahí (se perdería): solo suelta
     * unas chispas. Si ya no hace falta (renació o es un cuerpo viejo), sí se va.
     */
    @Override
    public void kill() {
        if (level instanceof ServerWorld && deshacer() < 0) {
            UUID u = dueno();
            Alma a = u == null ? null : Almas.get(((ServerWorld) level).getServer()).de(u);
            if (a != null && a.estado == Alma.CUERPO && getUUID().equals(a.cuerpo)) {
                ((ServerWorld) level).sendParticles(ParticleTypes.SOUL, getX(), getY() + 0.4, getZ(), 12, 0.4, 0.2, 0.4, 0.02);
                return;
            }
        }
        super.kill();
    }

    @Override
    public boolean isPickable() {
        return deshacer() < 0;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        // el rayo de luz se ve de lejos
        return d < 200 * 200;
    }

    @Override
    protected void readAdditionalSaveData(CompoundNBT t) {
        if (t.hasUUID("dueno")) {
            entityData.set(DUENO, Optional.of(t.getUUID("dueno")));
        }
        entityData.set(NOMBRE, t.getString("nombre"));
        entityData.set(PIEL, t.getString("piel"));
        entityData.set(RELIQUIA, !t.contains("reliquia") || t.getBoolean("reliquia"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundNBT t) {
        UUID u = dueno();
        if (u != null) {
            t.putUUID("dueno", u);
        }
        t.putString("nombre", nombre());
        t.putString("piel", piel());
        t.putBoolean("reliquia", conReliquia());
    }

    @Override
    public IPacket<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
