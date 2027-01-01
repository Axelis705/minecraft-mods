package com.campanero;

import com.axeliscore.combat.Combate;
import com.axeliscore.fx.Fx;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Lo que sus ataques dejan en el mundo: la carátula del piso, las ondas de cada campanada, las manecillas de luz, las marcas de la hora
 * robada... Una sola entidad con un tipo; el dibujo está en {@code client/Magia}. No se guarda con el mundo.
 */
public class Suceso extends Entity {
    public static final int CARATULA = 0, ONDA = 1, MANECILLAS = 2, MARCA = 3, DESTELLO = 4, COLUMNA = 5, LANZA = 6, GRIETA = 7, CIELO = 8;
    /** Lo que mide la carátula (y la arena). */
    public static final float RADIO = 18F;
    /** Cuánto avanza la onda en cada tick, y cuánto hay que saltar para librarla. */
    public static final float VEL_ONDA = 0.62F, ALTO_ONDA = 0.65F;
    /** Las manecillas: la de los minutos es larga, rápida y baja (se salta); la de las horas, corta, lenta y alta (se rodea). Grados por tick. */
    public static final float GIRO_MIN = 2.7F, GIRO_HORA = -1.15F, LARGO_MIN = 17F, LARGO_HORA = 10.5F, ALTO_MIN = 0.95F, ALTO_HORA = 3.4F;
    public static final int AVISO_MANECILLAS = 16;
    /** Estados del CIELO (las manecillas colgadas de la última campanada). */
    public static final int CUELGAN = 0, CAEN = 1, ROTAS = 2;

    private static final EntityDataAccessor<Integer> TIPO = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DURA = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ESTADO = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> JEFE = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> A = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> B = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> GIRO = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.FLOAT);

    private Campanero jefe;
    private float dano;
    private final Map<UUID, Integer> tocados = new HashMap<>();
    /** (Cliente) desde cuándo está en su estado de ahora. */
    public int desdeEstado, estadoVisto;

    public Suceso(EntityType<? extends Suceso> t, Level l) {
        super(t, l);
        noPhysics = true;
        noCulling = true;
    }

    /** Pone un suceso. {@code a} y {@code b}: medidas según el tipo. */
    public static Suceso poner(Level l, int tipo, Vec3 p, float giro, int dura, float a, float b, float dano) {
        Suceso s = new Suceso(CampaneroMod.SUCESO.get(), l);
        s.entityData.set(TIPO, tipo);
        s.entityData.set(DURA, dura);
        s.entityData.set(A, a);
        s.entityData.set(B, b);
        s.entityData.set(GIRO, giro);
        s.dano = dano;
        s.setPos(p.x, p.y, p.z);
        l.addFreshEntity(s);
        return s;
    }

    Suceso de(Campanero j) {
        jefe = j;
        entityData.set(JEFE, j.getId());
        return this;
    }

    public int tipo() {
        return entityData.get(TIPO);
    }

    public int dura() {
        return entityData.get(DURA);
    }

    public float a() {
        return entityData.get(A);
    }

    public float b() {
        return entityData.get(B);
    }

    public float giro() {
        return entityData.get(GIRO);
    }

    public int estado() {
        return entityData.get(ESTADO);
    }

    void estado(int e) {
        entityData.set(ESTADO, e);
    }

    /** El jefe del que es (en el cliente o en el servidor), o null. */
    public Campanero jefe() {
        return level().getEntity(entityData.get(JEFE)) instanceof Campanero c ? c : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            desdeEstado = estadoVisto == estado() ? desdeEstado + 1 : 0;
            estadoVisto = estado();
            return;
        }
        int t = tipo();
        if (t == CARATULA || t == CIELO) {
            if (jefe == null || jefe.isRemoved()) {
                discard();
                return;
            }
            if (t == CIELO && estado() != CUELGAN && ++desdeEstado > 40) {
                discard();
            }
            return;
        }
        if (tickCount > dura()) {
            discard();
            return;
        }
        if (jefe != null && jefe.isDeadOrDying() && t != DESTELLO && t != COLUMNA) {
            discard();
            return;
        }
        if (t == ONDA) {
            onda();
        } else if (t == MANECILLAS && tickCount > AVISO_MANECILLAS) {
            manecillas();
        }
    }

    /** ¿Ya le tocó a este jugador? (cada quien recibe uno por onda, o uno cada 15 ticks con las manecillas) */
    private boolean puede(ServerPlayer p, int cada) {
        Integer u = tocados.get(p.getUUID());
        if (u != null && (cada <= 0 || tickCount - u < cada)) {
            return false;
        }
        return jefe == null || Combate.blanco(jefe, p);
    }

    private void onda() {
        float r = radioOnda(tickCount);
        for (ServerPlayer p : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(r + 2, 6, r + 2))) {
            double d = Math.sqrt(Mth.square(p.getX() - getX()) + Mth.square(p.getZ() - getZ()));
            if (Math.abs(d - r) < 0.75 && p.getY() - getY() < ALTO_ONDA && p.getY() - getY() > -2 && dano > 0 && puede(p, 0)) {
                tocados.put(p.getUUID(), tickCount);
                if (pegar(p, dano, "onda")) {
                    Combate.empujarDesde(p, position(), 0.9, 0.45);
                    Fx.shake(p, 0.5F, 12);
                }
            }
        }
    }

    private boolean pegar(ServerPlayer p, float n, String de) {
        return jefe != null ? jefe.herir(p, n, de) : Combate.danar(p, Combate.fuente(level(), null), n);
    }

    public static float radioOnda(float t) {
        return 1.2F + t * VEL_ONDA;
    }

    /** Hacia dónde apunta una manecilla en ese momento (grados, como el giro de Minecraft). */
    public float angulo(boolean horas, float t) {
        float u = Math.max(0, t - AVISO_MANECILLAS);
        float arranca = u < 20 ? u * u / 40F : u - 10F;                       // empieza despacio
        return giro() + (horas ? 180F : 0F) + b() * arranca * (horas ? GIRO_HORA : GIRO_MIN);
    }

    private void manecillas() {
        for (ServerPlayer p : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(LARGO_MIN + 1, 6, LARGO_MIN + 1))) {
            Vec3 d = p.position().subtract(position());
            for (int k = 0; k < 2; k++) {
                boolean h = k == 1;
                Vec3 f = Combate.adelante(angulo(h, tickCount));
                double largo = d.x * f.x + d.z * f.z, lado = Math.abs(d.x * f.z - d.z * f.x);
                if (largo < 1.5 || largo > (h ? LARGO_HORA : LARGO_MIN) || lado > (h ? 0.95 : 0.7) || d.y > (h ? ALTO_HORA : ALTO_MIN) - 0.2 || d.y < -2) {
                    continue;
                }
                if (!puede(p, 15)) {
                    continue;
                }
                tocados.put(p.getUUID(), tickCount);
                if (pegar(p, dano * (h ? 1.35F : 1F), h ? "manecilla_horas" : "manecilla_minutos")) {
                    Vec3 v = new Vec3(-f.z, 0, f.x).scale((h ? GIRO_HORA : GIRO_MIN) * b() > 0 ? 0.7 : -0.7);
                    Combate.empujarDesde(p, p.position().subtract(v), 0.8, 0.35);
                    Fx.shake(p, 0.4F, 10);
                }
            }
        }
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(TIPO, DESTELLO);
        entityData.define(DURA, 20);
        entityData.define(ESTADO, 0);
        entityData.define(JEFE, -1);
        entityData.define(A, 1F);
        entityData.define(B, 1F);
        entityData.define(GIRO, 0F);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }
}
