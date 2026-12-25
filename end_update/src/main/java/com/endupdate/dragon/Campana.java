package com.endupdate.dragon;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Animated;
import com.axeliscore.anim.Pose;
import com.axeliscore.combat.Combate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * La campana que el dragón vigila, colgada entre dos cuernos sobre el portal del centro. Tres toques lo llaman, y solo suena si todos los
 * que están en el End ya llegaron (agachado se puede empezar sin esperar). Con su rugido se hace pedazos.
 */
public class Campana extends Entity implements Animated {
    private static final EntityDataAccessor<Integer> TOQUES = SynchedEntityData.defineId(Campana.class, EntityDataSerializers.INT);
    /** El tick en que sonó por última vez (para mecerse) y si ya se está rompiendo. */
    private static final EntityDataAccessor<Integer> SONO = SynchedEntityData.defineId(Campana.class, EntityDataSerializers.INT);
    public static final int PIDE = 3, ESPERA = 34;
    private final AnimHost anim = new AnimHost();
    private int desde = -1000, llama = -1;
    /** A quiénes ya se les dijo que hay algo esperando en el centro. */
    private final java.util.Set<java.util.UUID> avisados = new java.util.HashSet<>();
    // (cliente)
    public int sonoVisto, sonoEn = -1000;

    public Campana(EntityType<? extends Campana> t, Level l) {
        super(t, l);
        this.noPhysics = true;
        setNoGravity(true);
    }

    public int toques() {
        return entityData.get(TOQUES);
    }

    /** Se posa sobre el pilar del centro (Minecraft lo construye un poco después). */
    void acomodar() {
        int h = level().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
        if (h > 40 && Math.abs(getY() - h) > 0.01) {
            setPos(0.5, h, 0.5);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            int s = entityData.get(SONO);
            if (s != sonoVisto) {
                sonoVisto = s;
                sonoEn = tickCount;
            }
            return;
        }
        ServerLevel l = (ServerLevel) level();
        if (tickCount % 20 == 1) {
            acomodar();
            Pelea.sigue(1F, l);
        }
        if (toques() > 0 && toques() < PIDE && tickCount - desde > 400) {
            entityData.set(TOQUES, 0);
        }
        if (tickCount % 20 == 10 && toques() == 0) {
            for (Player p : l.players()) {
                // recién llegado: la oye a lo lejos y sabe a dónde ir
                if (p instanceof net.minecraft.server.level.ServerPlayer s && p.tickCount > 60 && p.distanceTo(this) < 220 && p.onGround() && avisados.add(p.getUUID())) {
                    com.endupdate.EndUpdate.logro(s, "raiz");
                    com.axeliscore.fx.Fx.titleAxelis(s, Component.translatable("end_update.campana.llegada"), Component.translatable("end_update.campana.llegada.pista"), 0xC79BFF);
                    Vec3 d = position().subtract(p.position());
                    Combate.sonido(l, p.position().add(d.scale(Math.min(1, 14 / Math.max(1, d.length())))), "end_update:campana.toque", 0.8F, 0.72F);
                }
            }
        }
        if (toques() == 0 && tickCount % 50 == 0) {
            l.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, getX(), getY() + 1.6, getZ(), 5, 1.2, 0.8, 1.2, 0.01);
        }
        if (llama > 0 && --llama == 0) {
            Pelea.aparecer(l);
        }
        // si el dragón ya no viene (un comando, un cierre), no se queda sonando para siempre
        if (toques() >= PIDE && llama <= 0 && tickCount - desde > 700 && Pelea.vivo(l) == null) {
            entityData.set(TOQUES, 0);
        }
    }

    private void tocar(ServerLevel l, Player p) {
        if (toques() >= PIDE || tickCount - desde < ESPERA) {
            return;
        }
        int[] r = Pelea.reunidos(l);
        if (r[0] < r[1] && !p.isShiftKeyDown()) {
            Pelea.avisar(l, Component.translatable("end_update.campana.faltan", r[0], r[1]));
            Combate.sonido(l, position(), "end_update:campana.sorda", 1.4F, 1F);
            desde = tickCount - ESPERA + 10;
            return;
        }
        int n = toques() + 1;
        desde = tickCount;
        entityData.set(TOQUES, n);
        entityData.set(SONO, entityData.get(SONO) + 1);
        Combate.sonido(l, position().add(0, 2, 0), "end_update:campana.toque", 10F, 1.06F - n * 0.1F);
        Pelea.temblor(l, 0.25F + n * 0.2F, 24 + n * 8);
        Combate.anillo(l, "end_rod", position().add(0, -2.6, 0), 4 + n * 2, 24 + n * 10);
        Pelea.avisar(l, n < PIDE ? Component.translatable("end_update.campana.toque", n, PIDE) : Component.translatable("end_update.campana.viene"));
        if (n >= PIDE) {
            llama = 56;
            for (net.minecraft.server.level.ServerPlayer q : l.players()) {
                if (q.distanceTo(this) < 60 && !q.isSpectator()) {
                    com.endupdate.EndUpdate.logro(q, "campana");
                }
            }
        }
    }

    /** (Pruebas y comandos) Los tres toques de una vez. */
    public void llamarYa() {
        entityData.set(TOQUES, PIDE);
        entityData.set(SONO, entityData.get(SONO) + 1);
        desde = tickCount;
        llama = 10;
    }

    void romper() {
        if (level() instanceof ServerLevel l) {
            Vec3 c = position().add(0, 1.6, 0);
            l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                    net.minecraft.world.level.block.Blocks.RAW_COPPER_BLOCK.defaultBlockState()), c.x, c.y, c.z, 220, 1.1, 1.2, 1.1, 0.35);
            l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                    net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState()), c.x, c.y, c.z, 160, 2.4, 1.6, 0.6, 0.2);
            Combate.sonido(l, c, "end_update:campana.rompe", 8F, 1F);
            discard();
        }
    }

    @Override
    //#if MC >= 26.1
    //$$ public InteractionResult interact(Player p, InteractionHand mano, Vec3 donde) {
    //#else
    public InteractionResult interact(Player p, InteractionHand mano) {
    //#endif
        if (mano != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (level() instanceof ServerLevel l) {
            tocar(l, p);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }

    /** También suena si le pegan. */
    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public boolean hurtServer(ServerLevel l, net.minecraft.world.damagesource.DamageSource s, float n) {
    //$$     if (s.getEntity() instanceof Player p) {
    //$$         tocar(l, p);
    //$$     }
    //$$     return false;
    //$$ }
    //#else
    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource s, float n) {
        if (level() instanceof ServerLevel l && s.getEntity() instanceof Player p) {
            tocar(l, p);
        }
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(5);
    }
    //#endif

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // ------------------------------------------------------------------ animación

    @Override
    public AnimHost axHost() {
        return anim;
    }

    @Override
    public void axAnimate(AnimHost h, float pt) {
        h.animator().play("base", h.clip("idle"), 0.2F, 1F, false);
    }

    /** Se mece después de cada toque, cada vez menos; el badajo va un poco atrasado. */
    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        float t = (tickCount - sonoEn + pt) / 20F;
        double f = t < 0 || t > 12 ? 0 : Math.exp(-t * 0.42) * 0.62, w = t * 4.1;
        pose.addRot(h.geo().bone("campana"), (float) (Math.sin(w) * f + Math.sin((tickCount + pt) * 0.035) * 0.02), 0, 0);
        pose.addRot(h.geo().bone("badajo"), (float) (Math.sin(w - 0.9) * f * 0.9), 0, 0);
    }

    /** (Cliente) Qué tanto le arden las letras: un poco más con cada toque, y un golpe de luz cuando suena. */
    public int luz() {
        int t = tickCount - sonoEn;
        float k = 0.34F + 0.14F * toques() + 0.06F * (float) Math.sin(tickCount * 0.07) + (t >= 0 && t < 60 ? (float) Math.exp(-t * 0.07) * 0.5F : 0);
        int c = (int) (255 * Math.max(0, Math.min(1, k)));
        return 0xFF000000 | c << 16 | c << 8 | c;
    }

    // ------------------------------------------------------------------ lo de siempre

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder b) {
    //$$     b.define(TOQUES, 0);
    //$$     b.define(SONO, 0);
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
        entityData.define(TOQUES, 0);
        entityData.define(SONO, 0);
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

    //#if MC < 1.20.5
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(this);
    }
    //#endif
}
