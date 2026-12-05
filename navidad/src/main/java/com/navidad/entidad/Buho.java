package com.navidad.entidad;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Animated;
import com.axeliscore.anim.Animator;
import com.axeliscore.anim.Clip;
import com.axeliscore.anim.Pose;
import com.navidad.Logros;
import com.navidad.Navidad;
import com.navidad.registry.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * El búho nival: vive en la nieve, <b>de día duerme</b> posado (esponjado, con la cabeza de lado) y <b>de noche vuela</b> y ulula. Voltea la
 * cabeza casi para atrás. Con conejo o pollo crudo, a veces se vuelve tuyo: te sigue volando, se posa cuando se lo pides y de noche es tu
 * <b>vigía</b>: a los monstruos que vengan a menos de 20 bloques les da brillo para que los veas a través de las paredes, y ulula para
 * avisarte.
 */
public class Buho extends TamableAnimal implements Animated, FlyingAnimal {
    private static final EntityDataAccessor<String> GESTO = SynchedEntityData.defineId(Buho.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DUERME = SynchedEntityData.defineId(Buho.class, EntityDataSerializers.BOOLEAN);
    public static final Ingredient CARNE = Ingredient.of(Items.RABBIT, Items.CHICKEN);
    public static final int VIGIA = 20;

    private final AnimHost anim = new AnimHost();
    private int gestos, avisoEn;
    /** Para la prueba con fotos. */
    public static int domados, vigilados;

    public Buho(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 10, false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return TamableAnimal.createMobAttributes().add(Attributes.MAX_HEALTH, 10.0).add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FLYING_SPEED, 0.45);
    }

    /** Sale en la nieve, en el pasto o sobre hojas (en los bosques nevados). */
    public static boolean puedeSalir(EntityType<Buho> t, ServerLevelAccessor l, MobSpawnType why, BlockPos p, RandomSource r) {
        BlockState abajo = l.getBlockState(p.below());
        return abajo.is(Blocks.SNOW_BLOCK) || abajo.is(Blocks.GRASS_BLOCK) || abajo.is(BlockTags.LEAVES) || abajo.is(Blocks.STONE)
                || abajo.is(Blocks.POWDER_SNOW) || abajo.is(BlockTags.ICE) || abajo.is(Blocks.SPRUCE_LOG);
    }

    @Override
    protected PathNavigation createNavigation(Level l) {
        FlyingPathNavigation n = new FlyingPathNavigation(this, l);
        n.setCanOpenDoors(false);
        n.setCanFloat(true);
        n.setCanPassDoors(true);
        return n;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(GESTO, "");
        this.entityData.define(DUERME, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.5));
        this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(3, new Dormir());
        this.goalSelector.addGoal(4, new TemptGoal(this, 1.1, CARNE, false));
        this.goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.0, 6F, 2F, true));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomFlyingGoal(this, 1.0));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10F));
    }

    /** ¿Es de día? (los búhos duermen) */
    public boolean deDia() {
        long t = level().getDayTime() % 24000L;
        return t < 12600 || t > 23400;
    }

    /** De día, el búho silvestre (o el tuyo cuando lo sientas) baja a posarse y duerme. Si lo molestan se despierta. */
    class Dormir extends Goal {
        Dormir() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return deDia() && (!isTame() || isOrderedToSit()) && getLastHurtByMob() == null && !isInWater();
        }

        @Override
        public void start() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            getNavigation().stop();
            if (!onGround()) {
                // baja despacito a posarse
                Vec3 m = getDeltaMovement();
                setDeltaMovement(m.x * 0.6, Math.min(m.y, -0.08), m.z * 0.6);
            }
        }
    }

    @Override
    public boolean isFlying() {
        return !onGround();
    }

    public boolean durmiendo() {
        return this.entityData.get(DUERME);
    }

    @Override
    public boolean isFood(ItemStack st) {
        return false;   // no se cruzan: la carne es para hacerse amigos
    }

    // ------------------------------------------------------------------ darle de comer, domarlo y pedirle que se pose

    @Override
    public InteractionResult mobInteract(Player p, InteractionHand hand) {
        ItemStack st = p.getItemInHand(hand);
        boolean carne = CARNE.test(st);
        if (level().isClientSide) {
            return carne || isOwnedBy(p) ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        if (!isTame() && carne) {
            usePlayerItem(p, hand, st);
            if (random.nextInt(3) == 0 && !net.minecraftforge.event.ForgeEventFactory.onAnimalTame(this, p)) {
                domar(p);
            } else {
                level().broadcastEntityEvent(this, (byte) 6);
                gesto("hoot");
            }
            return InteractionResult.SUCCESS;
        }
        if (isTame() && isOwnedBy(p)) {
            if (carne && getHealth() < getMaxHealth()) {
                usePlayerItem(p, hand, st);
                heal(4F);
                gesto("happy");
                return InteractionResult.SUCCESS;
            }
            if (st.isEmpty()) {
                boolean sienta = !isOrderedToSit();
                setOrderedToSit(sienta);
                setInSittingPose(sienta);
                this.jumping = false;
                getNavigation().stop();
                p.displayClientMessage(Component.translatable(sienta ? "navidad.buho.posa" : "navidad.buho.sigue"), true);
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    /** Se vuelve de alguien (también lo usa la prueba). */
    public void domar(Player p) {
        tame(p);
        getNavigation().stop();
        setOrderedToSit(false);
        level().broadcastEntityEvent(this, (byte) 7);
        gesto("happy");
        domados++;
        p.displayClientMessage(Component.translatable("navidad.buho.tuyo").withStyle(ChatFormatting.AQUA), true);
        if (p instanceof ServerPlayer sp) {
            Logros.dar(sp, "buho");
            com.navidad.libro.Libro.evento(sp, "buho", 1);
        }
        Navidad.LOGGER.info("NAVIDAD_BUHO domado por {}", p.getGameProfile().getName());
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel l, AgeableMob otro) {
        return null;
    }

    @Override
    public boolean canMate(net.minecraft.world.entity.animal.Animal otro) {
        return false;
    }

    /** (Servidor) Un gesto que ven todos (ulular, feliz). */
    public void gesto(String clip) {
        gestos++;
        this.entityData.set(GESTO, clip + "#" + gestos);
    }

    // ------------------------------------------------------------------ cada tick: volar suave, dormir y vigilar

    @Override
    public void aiStep() {
        super.aiStep();
        Vec3 m = getDeltaMovement();
        // planea: cae despacito (como el loro)
        if (!onGround() && m.y < 0) {
            setDeltaMovement(m.multiply(1, 0.6, 1));
        }
        if (level().isClientSide) {
            return;
        }
        boolean duerme = onGround() && deDia() && (!isTame() || isOrderedToSit()) && getLastHurtByMob() == null;
        if (duerme != durmiendo()) {
            this.entityData.set(DUERME, duerme);
        }
        // el vigía: de noche, a los monstruos que se acercan les da brillo y ulula para avisar
        if (isTame() && !deDia() && tickCount % 40 == 0 && getOwner() instanceof ServerPlayer duenio && duenio.distanceToSqr(this) < 48 * 48) {
            int nuevos = 0;
            for (Monster mo : level().getEntitiesOfClass(Monster.class, getBoundingBox().inflate(VIGIA))) {
                if (mo.isAlive() && !mo.hasEffect(MobEffects.GLOWING)) {
                    nuevos++;
                }
                mo.addEffect(new MobEffectInstance(MobEffects.GLOWING, 70, 0, false, false));
            }
            if (nuevos > 0) {
                vigilados += nuevos;
                if (tickCount - avisoEn > 400) {
                    avisoEn = tickCount;
                    gesto("hoot");
                    playSound(ModRegistry.BUHO_ULULA.get(), 1.4F, 0.85F);
                    duenio.displayClientMessage(Component.translatable("navidad.buho.aviso", nuevos).withStyle(ChatFormatting.AQUA), true);
                }
            }
        }
    }

    @Override
    public void playAmbientSound() {
        SoundEvent s = getAmbientSound();
        if (s != null) {
            super.playAmbientSound();
            gesto("hoot");
        }
    }

    @Override
    public int getAmbientSoundInterval() {
        return 260;
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource src) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean suelo, BlockState s, BlockPos p) {
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return !isTame() && !hasCustomName();
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (!level().isClientSide && isTame()) {
            setOrderedToSit(false);
        }
        return super.hurt(src, amount);
    }

    // ------------------------------------------------------------------ sonidos

    @Override
    protected SoundEvent getAmbientSound() {
        return durmiendo() || deDia() && !isTame() ? null : ModRegistry.BUHO_ULULA.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return ModRegistry.BUHO_DOLOR.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModRegistry.BUHO_DOLOR.get();
    }

    @Override
    protected void playStepSound(BlockPos p, BlockState s) {
        playSound(SoundEvents.PARROT_STEP, 0.15F, 0.8F);
    }

    @Override
    protected float getSoundVolume() {
        return 0.8F;
    }

    // ------------------------------------------------------------------ animación (cliente)

    @Override
    public AnimHost axHost() {
        return anim;
    }

    @Override
    public void axAnimate(AnimHost h, float pt) {
        Animator an = h.animator();
        if (deathTime > 0) {
            if (!Boolean.TRUE.equals(h.data.get("muerto"))) {
                h.data.put("muerto", true);
                an.stop("action", 0.1F);
                h.play("base", "death", 0.1F);
            }
            return;
        }
        String g = this.entityData.get(GESTO);
        if (!g.equals(h.data.get("gesto"))) {
            h.data.put("gesto", g);
            String[] p = g.split("#");
            Clip c = p.length > 0 && !p[0].isEmpty() ? h.clip(p[0]) : null;
            if (c != null && h.data.containsKey("listo") && !durmiendo()) {
                an.play("action", c, 0.15F, 1F, true);
            }
        }
        h.data.put("listo", true);
        if (hurtTime > 0 && hurtTime == hurtDuration && !Integer.valueOf(tickCount).equals(h.data.get("ay"))) {
            h.data.put("ay", tickCount);
            Clip c = h.clip("hurt");
            if (c != null && an.finished("action")) {
                an.play("action", c, 0.05F, 1F, true);
            }
        }
        double dx = getX() - xo, dz = getZ() - zo, dy = getY() - yo;
        float raw = (float) (Math.sqrt(dx * dx + dz * dz) * 20);
        Object o = h.data.get("spd");
        float spd = (o instanceof Float f ? f : raw) + (raw - (o instanceof Float f2 ? f2 : raw)) * 0.25F;
        h.data.put("spd", spd);
        if (!onGround() && !isInWater()) {
            // en el aire: aletea si sube o va despacio; planea si baja con vuelo
            boolean planea = dy < -0.02 && spd > 2.5F;
            an.play("base", h.clip(planea ? "glide" : "fly"), 0.25F, planea ? 1F : Mth.clamp(0.8F + spd / 8F, 0.8F, 1.6F), false);
        } else if (durmiendo()) {
            an.play("base", h.clip("sleep"), 0.5F, 1F, false);
        } else if (isInSittingPose()) {
            an.play("base", h.clip("sit"), 0.3F, 1F, false);
        } else if (spd > 0.25F) {
            an.play("base", h.clip("walk"), 0.25F, Mth.clamp(spd / 1.4F, 0.6F, 2F), false);
        } else {
            an.play("base", h.clip("idle"), 0.35F, 1F, false);
        }
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        // la cabeza voltea a donde mira (los búhos casi le dan la vuelta completa)
        if (deathTime <= 0 && onGround() && !durmiendo()) {
            int head = h.geo().bone("head");
            if (head >= 0) {
                float yaw = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, yHeadRotO, yHeadRot) - Mth.rotLerp(pt, yBodyRotO, yBodyRot)), -150F, 150F);
                float pitch = Mth.lerp(pt, xRotO, getXRot());
                float r = (float) Math.PI / 180F;
                pose.addRot(head, pitch * 0.6F * r, yaw * r, 0);
            }
        }
    }

    @Override
    public int getMaxHeadYRot() {
        return 150;
    }

    /** Partículas de corazones cuando se hace tuyo (las del loro/lobo: evento 7). */
    @Override
    public void handleEntityEvent(byte id) {
        super.handleEntityEvent(id);
        if (id == 7 && level().isClientSide) {
            for (int i = 0; i < 4; i++) {
                level().addParticle(ParticleTypes.SNOWFLAKE, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.05, 0);
            }
        }
    }
}
