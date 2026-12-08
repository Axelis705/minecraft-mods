package com.harvestcrops.enemigo;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Pose;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.granja.Granjas;
import com.harvestcrops.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Los cuervos de la granja. Llegan del cielo, dan unas vueltas sobre un cultivo, bajan y lo picotean hasta comérselo (le quitan
 * crecimiento; si ya estaba chiquito, lo acaban). Si les pegan mientras comen, alzan el vuelo y vuelven.
 * <ul>
 *     <li>Común: el de siempre.</li>
 *     <li>Ladrón (con antifaz): busca lo que ya está maduro, lo arranca y se va volando con él; si lo bajas, suelta la semilla.</li>
 *     <li>Blindado: casco y pechera de hierro; el casco aguanta unos golpes antes de saltar.</li>
 *     <li>Cuervito: chiquito, rápido y de poca vida; llegan en grupo.</li>
 * </ul>
 */
public class Cuervo extends Plaga {
    public enum Tipo {
        COMUN(12, 62, 2, 3, 1.0F, 1.0F),
        LADRON(14, 42, 0, 6, 1.0F, 1.25F),
        BLINDADO(34, 72, 3, 8, 1.45F, 0.8F),
        CUERVITO(5, 36, 1, 1, 0.62F, 1.45F);

        public final float vida, escala, rapidez;
        public final int comer, fuerza, monedas;

        Tipo(float vida, int comer, int fuerza, int monedas, float escala, float rapidez) {
            this.vida = vida;
            this.comer = comer;
            this.fuerza = fuerza;
            this.monedas = monedas;
            this.escala = escala;
            this.rapidez = rapidez;
        }
    }

    public static final byte VUELA = 0, RODEA = 1, COME = 2, HUYE = 3, LLEVA = 4;
    private static final EntityDataAccessor<Byte> ESTADO = SynchedEntityData.defineId(Cuervo.class, EntityDataSerializers.BYTE);
    /** bit 0: trae casco; bit 1: lleva algo robado. */
    private static final EntityDataAccessor<Byte> COSAS = SynchedEntityData.defineId(Cuervo.class, EntityDataSerializers.BYTE);

    public final Tipo tipo;
    private BlockPos objetivo;
    private int t, rodeoDur;
    private double ang;
    private float casco;
    private ItemStack botin = ItemStack.EMPTY;

    public Cuervo(EntityType<? extends PathfinderMob> type, Level level, Tipo tipo) {
        super(type, level);
        this.tipo = tipo;
        this.moveControl = new FlyingMoveControl(this, 20, true);
        this.setNoGravity(true);
        var at = getAttribute(Attributes.MAX_HEALTH);
        if (at != null) {
            at.setBaseValue(tipo.vida);
            setHealth(tipo.vida);
        }
        if (tipo == Tipo.BLINDADO) {
            casco = 8;
            entityData.set(COSAS, (byte) 1);
        }
    }

    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 8.0).add(Attributes.FLYING_SPEED, 0.7).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder b) {
    //$$     super.defineSynchedData(b);
    //$$     b.define(ESTADO, VUELA);
    //$$     b.define(COSAS, (byte) 0);
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ESTADO, VUELA);
        this.entityData.define(COSAS, (byte) 0);
    }
    //#endif

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new FlyingPathNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        // su cabeza la mueve pensar(): sin metas de Minecraft
    }

    public byte estado() {
        return entityData.get(ESTADO);
    }

    /** Ya lo "probó" un espantapájaros en esta bajada (para que el susto sea una sola tirada de dado). */
    private boolean probado;

    /** (Servidor) Un espantapájaros cerca: con esa probabilidad se asusta (una tirada por cada bajada). */
    public void intentarAsustar(Vec3 desde, float prob) {
        byte e = estado();
        if (e != COME && e != RODEA) {
            probado = false;
            return;
        }
        if (probado) {
            return;
        }
        probado = true;
        if (getRandom().nextFloat() < prob) {
            asustar(desde);
        }
    }

    /** (Servidor) Sale volando lejos de {@code desde} (si estaba bajando o comiendo). */
    public void asustar(Vec3 desde) {
        byte e = estado();
        if (e != COME && e != RODEA) {
            return;
        }
        estado(HUYE);
        objetivo = null;
        Vec3 fuera = position().subtract(desde);
        fuera = fuera.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : fuera.normalize();
        setDeltaMovement(getDeltaMovement().add(fuera.x * 0.3, 0.5, fuera.z * 0.3));
        ir(getX() + fuera.x * 7, getY() + 4, getZ() + fuera.z * 7, 1.5);
        if (getRandom().nextInt(3) == 0) {
            playAction("caw");
            playSound(ModSounds.GRAZNIDO.get(), 1.1F, 1.3F);
        }
    }

    private void estado(byte e) {
        entityData.set(ESTADO, e);
        t = 0;
    }

    public boolean conCasco() {
        return (entityData.get(COSAS) & 1) != 0;
    }

    public boolean conBotin() {
        return (entityData.get(COSAS) & 2) != 0;
    }

    /** Furioso: más grande, rojizo, con chispas rojas; aguanta más del doble, come más rápido y da el triple de monedas. */
    public boolean furioso() {
        return (entityData.get(COSAS) & 4) != 0;
    }

    /** (Servidor) Lo vuelve furioso (antes de unirse a la granja). */
    public void hacerFurioso() {
        entityData.set(COSAS, (byte) (entityData.get(COSAS) | 4));
        extraVida = 2.2F;
    }

    @Override
    protected int monedas() {
        return tipo.monedas * (furioso() ? 3 : 1);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        this.fallDistance = 0;
        // muerto cae (con las alas abiertas, lo hace la animación)
        this.setNoGravity(!isDeadOrDying());
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && !isNoAi()) {
            pensar((ServerLevel) level());
        }
    }

    // ------------------------------------------------------------------ cabeza del cuervo (servidor)

    private void ir(double x, double y, double z, double vel) {
        this.moveControl.setWantedPosition(x, y, z, vel * tipo.rapidez);
    }

    private void pensar(ServerLevel l) {
        t++;
        if (yendose >= 0) {
            Granja g = miGranja();
            Vec3 c = g != null ? Vec3.atCenterOf(g.centro()) : position();
            Vec3 fuera = position().subtract(c);
            fuera = fuera.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : fuera.normalize();
            ir(getX() + fuera.x * 10, getY() + 6, getZ() + fuera.z * 10, 1.5);
            return;
        }
        Granja g = miGranja();
        if (g == null) {
            return;
        }
        if (t % 80 == 0 && getRandom().nextInt(3) == 0 && estado() != COME) {
            playAction("caw");
            playSound(ModSounds.GRAZNIDO.get(), 1.2F, 0.85F + getRandom().nextFloat() * 0.3F);
        }
        switch (estado()) {
            case VUELA -> volar(l, g);
            case RODEA -> rodear(l, g);
            case COME -> comer(l, g);
            case HUYE -> {
                if (t > 25) {
                    estado(VUELA);
                }
            }
            case LLEVA -> llevar(g);
            default -> estado(VUELA);
        }
    }

    private boolean sigueAhi(ServerLevel l) {
        return objetivo != null && Granjas.esCultivo(l.getBlockState(objetivo));
    }

    private void volar(ServerLevel l, Granja g) {
        if (!sigueAhi(l)) {
            objetivo = Granjas.cultivoAl(g, getRandom(), this, tipo == Tipo.LADRON, l);
        }
        if (objetivo == null) {
            // nada que comer: da vueltas sobre la granja
            ang += 0.05;
            ir(g.centro().getX() + 0.5 + Math.cos(ang) * 6, g.pos.getY() + 7, g.centro().getZ() + 0.5 + Math.sin(ang) * 6, 1.0);
            return;
        }
        double cx = objetivo.getX() + 0.5, cz = objetivo.getZ() + 0.5;
        double dx = cx - getX(), dz = cz - getZ();
        double h = Math.sqrt(dx * dx + dz * dz);
        ir(cx, objetivo.getY() + 2.5 + Math.min(4, h * 0.25), cz, 1.0);
        if (h < 3.2) {
            estado(RODEA);
            ang = Math.atan2(getZ() - cz, getX() - cx);
            rodeoDur = 16 + getRandom().nextInt(22);
        }
    }

    private void rodear(ServerLevel l, Granja g) {
        if (!sigueAhi(l)) {
            estado(VUELA);
            return;
        }
        double k = Math.min(1, t / (double) rodeoDur);
        double r = 2.6 * (1 - k) + 0.05;
        ang += 0.22 * (1 + k);
        double cx = objetivo.getX() + 0.5, cz = objetivo.getZ() + 0.5;
        double y = objetivo.getY() + 0.05 + 2.4 * (1 - k) * (1 - k);
        ir(cx + Math.cos(ang) * r, y, cz + Math.sin(ang) * r, 0.9);
        if (t >= rodeoDur && distanceToSqr(cx, objetivo.getY(), cz) < 1.2) {
            this.moveTo(cx, objetivo.getY() + 0.02, cz, getYRot(), 0);
            setDeltaMovement(Vec3.ZERO);
            estado(COME);
        } else if (t > rodeoDur + 60) {
            // no logró bajar: se rinde y busca otro
            objetivo = null;
            estado(VUELA);
        }
    }

    private void comer(ServerLevel l, Granja g) {
        if (!sigueAhi(l)) {
            estado(VUELA);
            return;
        }
        setDeltaMovement(Vec3.ZERO);
        ir(getX(), getY(), getZ(), 0);
        BlockState st = l.getBlockState(objetivo);
        if (t % 9 == 0) {
            l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), objetivo.getX() + 0.5, objetivo.getY() + 0.3, objetivo.getZ() + 0.5, 4, 0.15, 0.1,
                    0.15, 0.05);
            playSound(ModSounds.PICOTEO.get(), 0.7F, 0.9F + getRandom().nextFloat() * 0.3F);
        }
        // en las oleadas de más adelante (y en cada temporada) comen más rápido
        int dura = Math.max(tipo.comer / 2, Math.round(tipo.comer * (1 - 0.05F * (g.oleada - 1)) * (1 - 0.06F * Math.min(4, g.temporadas))
                * (furioso() ? 0.7F : 1F)));
        if (t >= dura) {
            if (tipo == Tipo.LADRON) {
                botin = new ItemStack(st.getBlock().asItem());
                Granjas.perder(l, g, objetivo);
                entityData.set(COSAS, (byte) (entityData.get(COSAS) | 2));
                playSound(ModSounds.GRAZNIDO.get(), 1.5F, 1.3F);
                estado(LLEVA);
            } else {
                Granjas.comer(l, g, objetivo, tipo.fuerza);
                estado(VUELA);
            }
            objetivo = null;
            setDeltaMovement(0, 0.25, 0);
        }
    }

    private void llevar(Granja g) {
        Vec3 c = Vec3.atCenterOf(g.centro());
        Vec3 fuera = position().subtract(c).multiply(1, 0, 1);
        fuera = fuera.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : fuera.normalize();
        Vec3 meta = c.add(fuera.scale(g.radio + 26)).add(0, 12, 0);
        ir(meta.x, meta.y, meta.z, 1.15);
        if (!g.dentro(getX(), getY(), getZ(), 20)) {
            // se lo llevó
            playSound(ModSounds.GRAZNIDO.get(), 1.4F, 1.4F);
            g.enemigos.remove(getUUID());
            discard();
        }
    }

    // ------------------------------------------------------------------ golpes

    /** Un puñado de plumas negras (o pardas y grises, según el tipo) que salen volando. */
    private void plumas(int n) {
        if (level() instanceof ServerLevel sl) {
            BlockState lana = switch (tipo) {
                case LADRON -> net.minecraft.world.level.block.Blocks.GRAY_WOOL.defaultBlockState();
                case CUERVITO -> net.minecraft.world.level.block.Blocks.BROWN_WOOL.defaultBlockState();
                default -> net.minecraft.world.level.block.Blocks.BLACK_WOOL.defaultBlockState();
            };
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, lana), getX(), getY() + getBbHeight() * 0.5, getZ(), n, 0.25, 0.2, 0.25, 0.08);
        }
    }

    @Override
    protected float danoRecibido(DamageSource src, float amount) {
        amount = super.danoRecibido(src, amount);
        if (casco > 0) {
            float queda = amount - casco;
            casco -= amount;
            if (casco <= 0) {
                entityData.set(COSAS, (byte) (entityData.get(COSAS) & ~1));
                playSound(ModSounds.CASCO.get(), 1.2F, 1F);
                if (level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight(), getZ(), 12, 0.2, 0.2, 0.2, 0.2);
                }
            }
            amount = Math.max(0.5F, queda);
        }
        plumas(4 + Math.round(Math.min(8, amount)));
        if (estado() == COME || estado() == RODEA) {
            estado(HUYE);
            setDeltaMovement(getDeltaMovement().add(0, 0.5, 0));
            ir(getX() + (getRandom().nextDouble() - 0.5) * 6, getY() + 4, getZ() + (getRandom().nextDouble() - 0.5) * 6, 1.4);
        }
        return amount;
    }

    @Override
    protected void alMorir(ServerLevel l, ServerPlayer quien) {
        l.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.3, getZ(), 5, 0.2, 0.2, 0.2, 0.02);
        plumas(tipo == Tipo.CUERVITO ? 14 : 26);
        if (!botin.isEmpty()) {
            l.addFreshEntity(new ItemEntity(l, getX(), getY() + 0.3, getZ(), botin));
            botin = ItemStack.EMPTY;
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return ModSounds.CUERVO_HERIDO.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.CUERVO_MUERE.get();
    }

    @Override
    protected float getSoundVolume() {
        return tipo == Tipo.CUERVITO ? 0.7F : 1F;
    }

    @Override
    public float getVoicePitch() {
        return (tipo == Tipo.CUERVITO ? 1.4F : tipo == Tipo.BLINDADO ? 0.8F : 1F) + (getRandom().nextFloat() - 0.5F) * 0.15F;
    }

    // ------------------------------------------------------------------ animación (cliente)

    @Override
    public void axAnimate(AnimHost h, float pt) {
        if (axDeath(h, "action")) {
            return;
        }
        axActions(h, n -> "action");
        axHurt(h, "action");
        var an = h.animator();
        byte e = estado();
        if (e == COME) {
            an.play("base", h.clip("peck"), 0.25F, tipo == Tipo.CUERVITO ? 1.4F : 1F, false);
            return;
        }
        double vy = getY() - yo;
        if (e == RODEA && vy < -0.02) {
            an.play("base", h.clip("glide"), 0.35F, 1F, false);
            return;
        }
        float vel = (float) Math.max(0.8, Math.min(1.8, 1.0 + vy * 6 + (tipo == Tipo.CUERVITO ? 0.5 : 0)));
        an.play("base", h.clip(vy < -0.06 ? "glide" : "fly"), 0.3F, vel, false);
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        var geo = h.geo();
        if (geo == null) {
            return;
        }
        pose.hide(geo.bone("casco"), !conCasco());
        pose.hide(geo.bone("pechera"), tipo != Tipo.BLINDADO);
        pose.hide(geo.bone("botin"), !conBotin());
        if (deathTime <= 0 && estado() != COME) {
            axLook(h, pose, pt, "head", null, 0.6F);
        }
    }
}
