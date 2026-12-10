package com.divinepacts.poder;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Animated;
import com.divinepacts.registry.ModRegistry;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Lo que un poder hace aparecer en el mundo: un modelo animado (la ola de Poseidón, el martillo de Thor, las púas de Lithara...). No
 * choca, no se guarda y se va solo cuando termina su animación. El modelo es {@code geo/poder/<tipo>.geo.json}, con su animación
 * "aparecer" en {@code animations/poder/<tipo>.animation.json} y su textura {@code textures/poder/<tipo>.png}; los hace
 * {@code herramientas/poderes.py}.
 */
public class Aparicion extends Entity implements Animated {
    private static final EntityDataAccessor<String> TIPO = SynchedEntityData.defineId(Aparicion.class, EntityDataSerializers.STRING);
    /** A quién sigue (su número de entidad; -1 = se queda donde apareció). La sigue cada cliente, para que no se quede atrás. */
    private static final EntityDataAccessor<Integer> DUENO = SynchedEntityData.defineId(Aparicion.class, EntityDataSerializers.INT);
    /** Qué tan grande se dibuja (1 = como se modeló). */
    private static final EntityDataAccessor<Float> ESCALA = SynchedEntityData.defineId(Aparicion.class, EntityDataSerializers.FLOAT);
    /** Cuántos ticks vive (el cliente lo usa para saber cuándo empezar a irse). */
    private static final EntityDataAccessor<Integer> VIDA = SynchedEntityData.defineId(Aparicion.class, EntityDataSerializers.INT);
    private final AnimHost anim = new AnimHost();
    /** (Servidor) Cuántos ticks vive. */
    private int vida = 40;

    public Aparicion(EntityType<? extends Aparicion> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /**
     * Hace aparecer un modelo.
     *
     * @param giro  hacia dónde mira (grados, como el giro de un jugador)
     * @param vida  ticks que dura (lo que dura su animación)
     * @param sigue si no es null, la aparición se mueve y gira con esa entidad (alas, auras)
     */
    public static Aparicion poner(ServerLevel l, String tipo, Vec3 pos, float giro, int vida, Entity sigue) {
        return poner(l, tipo, pos, giro, vida, sigue, 1F);
    }

    /** Igual, con su tamaño (1 = como se modeló). */
    public static Aparicion poner(ServerLevel l, String tipo, Vec3 pos, float giro, int vida, Entity sigue, float escala) {
        Aparicion a = new Aparicion(ModRegistry.APARICION.get(), l);
        a.entityData.set(TIPO, tipo);
        a.entityData.set(ESCALA, escala);
        a.entityData.set(VIDA, vida);
        a.vida = vida;
        a.entityData.set(DUENO, sigue == null ? -1 : sigue.getId());
        a.setPos(pos.x, pos.y, pos.z);
        a.setYRot(giro);
        a.yRotO = giro;
        l.addFreshEntity(a);
        return a;
    }

    public String tipo() {
        return entityData.get(TIPO);
    }

    public float escala() {
        return entityData.get(ESCALA);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            seguir();
            return;
        }
        if (tickCount >= vida) {
            discard();
        }
    }

    /** (Cliente) Se pone donde está su dueño, con su mismo movimiento entre un tick y otro (así va pegada a él aunque vuele). */
    private void seguir() {
        int id = entityData.get(DUENO);
        Entity o = id < 0 ? null : level().getEntity(id);
        if (o == null) {
            return;
        }
        setPos(o.getX(), o.getY(), o.getZ());
        xo = o.xo;
        yo = o.yo;
        zo = o.zo;
        xOld = o.xOld;
        yOld = o.yOld;
        zOld = o.zOld;
        boolean vivo = o instanceof net.minecraft.world.entity.LivingEntity;
        setYRot(vivo ? ((net.minecraft.world.entity.LivingEntity) o).yBodyRot : o.getYRot());
        yRotO = vivo ? ((net.minecraft.world.entity.LivingEntity) o).yBodyRotO : o.yRotO;
    }

    @Override
    public AnimHost axHost() {
        return anim;
    }

    @Override
    public void axAnimate(AnimHost h, float partial) {
        // lo normal: una sola animación ("aparecer") que dura toda su vida. Los que duran lo que diga el poder (las alas) traen
        // tres: "aparecer", "ciclo" (se repite) e "irse" (al final)
        com.axeliscore.anim.Clip entra = h.clip("aparecer"), ciclo = h.clip("ciclo"), sale = h.clip("irse");
        if (ciclo == null) {
            h.play("base", "aparecer", 0F);
            return;
        }
        float t = (tickCount + partial) / 20F, fin = entityData.get(VIDA) / 20F - (sale == null ? 0F : sale.length);
        if (t >= fin && sale != null) {
            h.play("base", "irse", 0.1F);
        } else if (entra != null && t < entra.length) {
            h.play("base", "aparecer", 0F);
        } else {
            h.play("base", "ciclo", 0.15F);
        }
    }

    // ------------------------------------------------------------------ lo de siempre de una entidad

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder b) {
    //$$     b.define(TIPO, "");
    //$$     b.define(DUENO, -1);
    //$$     b.define(ESCALA, 1F);
    //$$     b.define(VIDA, 40);
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
        this.entityData.define(TIPO, "");
        this.entityData.define(DUENO, -1);
        this.entityData.define(ESCALA, 1F);
        this.entityData.define(VIDA, 40);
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
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
