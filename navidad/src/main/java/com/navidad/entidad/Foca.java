package com.navidad.entidad;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Animated;
import com.axeliscore.anim.Animator;
import com.axeliscore.anim.Clip;
import com.axeliscore.anim.Pose;
import com.navidad.Fiestas;
import com.navidad.Logros;
import com.navidad.Navidad;
import com.navidad.objeto.Premios;
import com.navidad.registry.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;

/**
 * La foca bebé: una bolita de pelo blanco que vive en las playas nevadas y en los ríos y mares helados. Se arrastra a saltitos, nada
 * rapidísimo, se da vueltas para jugar y de noche se duerme. Si le das pescado <b>aplaude</b> (¡plap, plap!) y, de vez en cuando, te
 * regala una cajita (una vez por día del juego cada foca).
 */
public class Foca extends Animal implements Animated {
    private static final EntityDataAccessor<String> GESTO = SynchedEntityData.defineId(Foca.class, EntityDataSerializers.STRING);
    public static final Ingredient PESCADO = Ingredient.of(Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.COOKED_COD, Items.COOKED_SALMON);

    private final AnimHost anim = new AnimHost();
    private int gestos, plap;
    private long regaloEn = Long.MIN_VALUE;
    /** Para la prueba con fotos. */
    public static int aplausos, regalos;

    public Foca(EntityType<? extends Animal> type, Level level) {
        super(type, level);
        setPathfindingMalus(BlockPathTypes.WATER, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 8.0).add(Attributes.MOVEMENT_SPEED, 0.16);
    }

    public static boolean puedeSalir(EntityType<Foca> t, ServerLevelAccessor l, MobSpawnType why, BlockPos p, RandomSource r) {
        BlockState abajo = l.getBlockState(p.below());
        return (abajo.is(Blocks.SNOW_BLOCK) || abajo.is(Blocks.SAND) || abajo.is(BlockTags.ICE) || abajo.is(Blocks.GRAVEL)
                || abajo.is(Blocks.STONE) || abajo.is(Blocks.GRASS_BLOCK) || abajo.is(Blocks.POWDER_SNOW)) && l.getRawBrightness(p, 0) > 7;
    }

    @Override
    protected PathNavigation createNavigation(Level l) {
        return new AmphibiousPathNavigation(this, l);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(GESTO, "");
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.5));
        this.goalSelector.addGoal(3, new TemptGoal(this, 1.1, PESCADO, false));
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 0.7, 160));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean isFood(ItemStack st) {
        return false;   // es un bebé: el pescado es para que aplauda
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel l, AgeableMob otro) {
        return null;
    }

    @Override
    public boolean canMate(Animal otro) {
        return false;
    }

    // ------------------------------------------------------------------ pescado: aplaude y a veces te da una cajita

    @Override
    public InteractionResult mobInteract(Player p, InteractionHand hand) {
        ItemStack st = p.getItemInHand(hand);
        if (!PESCADO.test(st)) {
            return super.mobInteract(p, hand);
        }
        if (level().isClientSide) {
            return InteractionResult.CONSUME;
        }
        usePlayerItem(p, hand, st);
        aplaudir();
        if (getHealth() < getMaxHealth()) {
            heal(3F);
        }
        if (p instanceof ServerPlayer sp) {
            Logros.dar(sp, "foca");
            com.navidad.libro.Libro.evento(sp, "foca", 1);
            long ahora = level().getGameTime();
            if ((regaloEn == Long.MIN_VALUE || ahora - regaloEn > 24000) && random.nextInt(3) == 0) {
                regaloEn = ahora;
                regalos++;
                Fiestas.darCaja(sp, Premios.sacar(random.nextInt(6) == 0 ? Premios.Rareza.RARO : Premios.Rareza.COMUN, random), "Foca");
                sp.displayClientMessage(Component.translatable("navidad.foca.regalo").withStyle(ChatFormatting.AQUA), true);
                Navidad.LOGGER.info("NAVIDAD_FOCA regalo para {}", sp.getGameProfile().getName());
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** (Servidor) Aplaude: se para, aplaude cuatro veces y suelta corazoncitos (también lo usa la prueba). */
    public void aplaudir() {
        getNavigation().stop();
        gesto("clap");
        aplausos++;
        playSound(ModRegistry.FOCA_FELIZ.get(), 1F, 1F);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.9, getZ(), 3, 0.3, 0.2, 0.3, 0.02);
        }
        plap = 26;
    }

    /** (Servidor) Un gesto que ven todos. */
    public void gesto(String clip) {
        gestos++;
        this.entityData.set(GESTO, clip + "#" + gestos);
    }

    // ------------------------------------------------------------------ cada tick

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            return;
        }
        // el sonidito de cada aplauso (van con la animación: 0.35 s y luego cada 0.22 s)
        if (plap > 0) {
            plap--;
            if (plap == 19 || plap == 15 || plap == 10 || plap == 6) {
                playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.55F, 1.7F);
            }
        }
        // en el agua es rapidísima
        if (isInWater()) {
            Vec3 m = getDeltaMovement();
            if (m.horizontalDistance() > 0.02 && m.horizontalDistance() < 0.32) {
                setDeltaMovement(m.x * 1.2, m.y, m.z * 1.2);
            }
        } else if (onGround() && getNavigation().isDone() && random.nextInt(900) == 0) {
            // a veces se da una vuelta, de puro gusto
            gesto("roll");
            playSound(ModRegistry.FOCA_HOLA.get(), 0.6F, 1.3F);
        }
    }

    @Override
    public boolean canBreatheUnderwater() {
        return false;
    }

    @Override
    public int getMaxAirSupply() {
        return 4800;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return !hasCustomName();
    }

    // ------------------------------------------------------------------ sonidos

    @Override
    protected SoundEvent getAmbientSound() {
        return ModRegistry.FOCA_HOLA.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return ModRegistry.FOCA_DOLOR.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModRegistry.FOCA_DOLOR.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 200;
    }

    @Override
    protected void playStepSound(BlockPos p, BlockState s) {
        playSound(SoundEvents.SNOW_STEP, 0.15F, 1.5F);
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
            if (c != null && h.data.containsKey("listo")) {
                an.play("action", c, 0.12F, 1F, true);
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
        double dx = getX() - xo, dz = getZ() - zo;
        float raw = (float) (Math.sqrt(dx * dx + dz * dz) * 20);
        Object o = h.data.get("spd");
        float spd = (o instanceof Float f ? f : raw) + (raw - (o instanceof Float f2 ? f2 : raw)) * 0.25F;
        h.data.put("spd", spd);
        // cuánto lleva quieta (de noche, si lleva un rato quieta, se duerme)
        int quieta = spd < 0.1F ? (h.data.get("quieta") instanceof Integer q ? q + 1 : 0) : 0;
        h.data.put("quieta", quieta);
        long t = level().getDayTime() % 24000L;
        boolean noche = t > 13000 && t < 23000;
        if (isInWater()) {
            an.play("base", h.clip("swim"), 0.3F, Mth.clamp(0.7F + spd / 4F, 0.7F, 1.8F), false);
        } else if (spd > 0.2F) {
            an.play("base", h.clip("walk"), 0.25F, Mth.clamp(spd / 1.3F, 0.6F, 2.2F), false);
        } else if (noche && quieta > 200) {
            an.play("base", h.clip("sleep"), 0.6F, 1F, false);
        } else {
            an.play("base", h.clip("idle"), 0.35F, 1F, false);
        }
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        if (deathTime <= 0 && !isInWater()) {
            int head = h.geo().bone("head");
            if (head >= 0) {
                float yaw = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, yHeadRotO, yHeadRot) - Mth.rotLerp(pt, yBodyRotO, yBodyRot)), -50F, 50F);
                float pitch = Mth.lerp(pt, xRotO, getXRot());
                float r = (float) Math.PI / 180F;
                pose.addRot(head, pitch * 0.5F * r, yaw * r, 0);
            }
        }
    }

    // ------------------------------------------------------------------ guardado

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if (regaloEn != Long.MIN_VALUE) {
            t.putLong("RegaloEn", regaloEn);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.contains("RegaloEn")) {
            regaloEn = t.getLong("RegaloEn");
        }
    }
}
