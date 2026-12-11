package com.harvestcrops.enemigo;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Pose;
import com.axeliscore.combat.Combate;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.oleada.Oleadas;
import com.harvestcrops.registry.ModSounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.UUID;

/**
 * Un señuelo del Espantapájaros Maldito: un espantapájaros de paja (sin guadaña ni cuervo) que brota de la tierra en las fases 2 y 3.
 * No se mueve; cada rato abre el abrigo y suelta un cuervito. Mientras quede alguno vivo, el jefe recibe la mitad del daño (un hilo
 * de luz los une). Si el jefe cae, se secan solos.
 */
public class Senuelo extends Plaga {
    private static final String M = HarvestCrops.MODID;
    /** El número de entidad de su jefe (para que el cliente dibuje el hilo de luz hasta él). */
    private static final EntityDataAccessor<Integer> JEFE_ID = SynchedEntityData.defineId(Senuelo.class, EntityDataSerializers.INT);
    private UUID jefe;
    private int escupirEn = 100, salirEn = -1;

    public Senuelo(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 24.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 32F));
    }

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder b) {
    //$$     super.defineSynchedData(b);
    //$$     b.define(JEFE_ID, 0);
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(JEFE_ID, 0);
    }
    //#endif

    /** El número de entidad de su jefe (0 = ninguno). */
    public int jefeId() {
        return this.entityData.get(JEFE_ID);
    }

    /** (Servidor) De qué jefe es. */
    void deJefe(Espantajo e) {
        this.entityData.set(JEFE_ID, e.getId());
        this.jefe = e.getUUID();
        this.escupirEn = 60 + getRandom().nextInt(60);
    }

    public UUID jefe() {
        return jefe;
    }

    @Override
    protected int monedas() {
        return 12;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() || !isAlive()) {
            return;
        }
        if (yendose >= 0) {
            // se acabó la oleada: se mete a la tierra
            if (yendose == 1) {
                playAction("hundirse");
            }
            if (yendose > 22) {
                discard();
            }
            return;
        }
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (--escupirEn <= 0) {
            escupirEn = 150 + getRandom().nextInt(70);
            if (cuervitosCerca() < 4) {
                playAction("escupir");
                salirEn = 5;
            }
        }
        if (salirEn > 0 && --salirEn == 0 && level() instanceof ServerLevel sl) {
            Granja g = miGranja();
            Oleadas.uno(sl, g, Cuervo.Tipo.CUERVITO, getX(), getY() + 2.0, getZ());
            Combate.particulas(sl, "cloud", position().add(0, 1.6, 0), 6, 0.3, 0.3, 0.3, 0.05);
        }
    }

    private int cuervitosCerca() {
        return level().getEntitiesOfClass(Cuervo.class, getBoundingBox().inflate(16), c -> c.tipo == Cuervo.Tipo.CUERVITO && c.isAlive()).size();
    }

    /** (Servidor) Su jefe cayó: se seca y se deshace (sin monedas). */
    void secarse() {
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        sl.levelEvent(2001, blockPosition().above(), Block.getId(Blocks.HAY_BLOCK.defaultBlockState()));
        Combate.particulas(sl, "smoke", position().add(0, 1.2, 0), 8, 0.3, 0.6, 0.3, 0.02);
        discard();
    }

    @Override
    protected void alMorir(ServerLevel l, ServerPlayer quien) {
        Combate.sonido(l, position(), M + ":espantajo.muere", 1F, 1.4F);
        l.levelEvent(2001, blockPosition().above(), Block.getId(Blocks.HAY_BLOCK.defaultBlockState()));
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return ModSounds.TODOS.get("espantajo.paja").get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    // ------------------------------------------------------------------ animación

    @Override
    public void axAnimate(AnimHost h, float pt) {
        if (axDeath(h, "action")) {
            return;
        }
        axActions(h, x -> "action");
        axHurt(h, "action");
        h.animator().play("base", h.clip("plantado"), 0.3F, 1F, false);
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        // el mismo modelo que el jefe, pero sin guadaña, sin cuervo y sin la calabaza gigante
        for (String b : new String[] {"guadana", "cuervo", "cuervo_cabeza", "calabaza_gigante", "cg_cara"}) {
            pose.hide(h.geo().bone(b), true);
        }
    }
}
