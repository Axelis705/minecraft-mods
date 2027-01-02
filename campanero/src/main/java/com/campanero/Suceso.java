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
    public static final int CARATULA = 0, ONDA = 1, MANECILLAS = 2, MARCA = 3, DESTELLO = 4, COLUMNA = 5, LANZA = 6, GRIETA = 7, CIELO = 8, PENDULO = 9, GRAN_CAMPANA = 10, SECTORES = 11, ENGRANE = 12, OLA_CIELO = 13, GOLPE = 14, CRISTAL = 15, SEGUNDERO = 16, SENTENCIA = 17;
    /** Estados de una campana de cristal: los golpes que le faltan (1..3), si ya se le puede pegar, rota, y apagada. */
    public static final int VIDAS_CRISTAL = 3, PRENDIDO = 4, ROTO = 8, APAGADO = 16;
    /** El segundero de las doce: cuánto avisa, su largo y qué tan alto hay que saltar. */
    public static final int SEGUNDERO_AVISA = 50;
    public static final float SEGUNDERO_LARGO = 20F, SEGUNDERO_ALTO = 0.5F;
    /** Lo que mide la carátula (y la arena). */
    public static final float RADIO = 21F;
    /** Cuánto avanza la onda en cada tick, y cuánto hay que saltar para librarla. */
    public static final float VEL_ONDA = 0.62F, ALTO_ONDA = 0.65F;
    /** Las manecillas: la de los minutos es larga, rápida y baja (se salta); la de las horas, corta, lenta y alta (se rodea). Grados por tick. */
    public static final float GIRO_MIN = 2.7F, GIRO_HORA = -1.15F, LARGO_MIN = 20F, LARGO_HORA = 12.5F, ALTO_MIN = 0.95F, ALTO_HORA = 3.4F;
    public static final int AVISO_MANECILLAS = 16;
    /** Estados del CIELO (las manecillas colgadas de la última campanada). */
    public static final int CUELGAN = 0, CAEN = 1, ROTAS = 2;

    /** El péndulo: a qué altura está su eje, cuánto mide, cuánto abre (grados), cuándo empieza a caer y cada cuánto pasa por el centro. */
    public static final float EJE = 40F, BRAZO = 39.4F, ABRE = 64F, HOJA = 7.4F, CARRIL = 13.2F;
    public static final int PENDULO_BAJA = 34, PENDULO_PASO = 38, PENDULO_PASES = 5;
    /** La Gran Campana: cuándo fija el sitio, cuándo cae y cada cuánto repica ya en el piso. */
    public static final int CAMPANA_FIJA = 24, CAMPANA_CAE = 40, CAMPANA_TOCA = 32, CAMPANA_TOQUES = 3;
    public static final float CAMPANA_RADIO = 7.2F, CAMPANA_ESCALA = 11F;
    /** Las horas del piso: cuándo revienta cada tanda y con cuánto aviso. */
    public static final int[] SECTOR_EN = {26, 50, 74};
    public static final int SECTOR_AVISO = 24;
    /** Los engranes: cuánto tardan en salir del piso, a qué velocidad ruedan, su radio y medio grueso. */
    public static final int ENGRANE_SALE = 22;
    public static final float ENGRANE_VEL = 0.70F, ENGRANE_RADIO = 5.6F;
    /** La sentencia (la manecilla del mundo se desploma de orilla a orilla): cuándo pega, cuándo revienta la herida que dejó, su largo y qué tan anchas son las dos. */
    public static final int SENTENCIA_CAE = 36, SENTENCIA_REVIENTA = 68, SENTENCIA_DURA = 88;
    public static final float SENTENCIA_LARGO = 50F, SENTENCIA_ANCHO = 2.5F, SENTENCIA_HERIDA = 1.6F;

    private static final EntityDataAccessor<Integer> TIPO = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DURA = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ESTADO = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> JEFE = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> A = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> B = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> GIRO = SynchedEntityData.defineId(Suceso.class, EntityDataSerializers.FLOAT);

    private Campanero jefe;
    private float dano;
    /** A quién persigue la campana que cae, y la campana grande de la que no se encima. */
    private UUID sigue;
    private Suceso hermana;
    private final Map<UUID, Integer> tocados = new HashMap<>();
    private int golpeado = -99, seVa = -1;
    /** (Cliente) en qué tick le dieron cada golpe a la campana de cristal, y cuándo se prendió. */
    public final int[] cuando = {-1, -1, -1};
    public int prendio = -1;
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

    Suceso sigue(Entity e, Suceso grande) {
        sigue = e == null ? null : e.getUUID();
        hermana = grande;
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
            if (tipo() == CRISTAL) {
                int v = estado() & 3, rotos = (estado() & (ROTO | APAGADO)) != 0 && (estado() & ROTO) != 0 ? 3 : v == 0 ? 0 : VIDAS_CRISTAL - v;
                for (int i = 0; i < rotos; i++) {
                    if (cuando[i] < 0) {
                        cuando[i] = tickCount;
                    }
                }
                if (prendio < 0 && (estado() & PRENDIDO) != 0) {
                    prendio = tickCount;
                }
            }
            if (tipo() == CIELO) {
                desdeEstado = estadoVisto == estado() ? desdeEstado + 1 : 0;
                estadoVisto = estado();
            }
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
        if (tickCount > dura() || seVa >= 0 && tickCount > seVa) {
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
        } else if (t == SEGUNDERO) {
            segundero();
        } else if (t == PENDULO) {
            pendulo();
        } else if (t == GRAN_CAMPANA) {
            granCampana();
        } else if (t == SECTORES) {
            sectores();
        } else if (t == ENGRANE) {
            engrane();
        } else if (t == SENTENCIA) {
            sentencia();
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

    // ------------------------------------------------------------------ las campanas de cristal y el segundero de las doce

    /** ¿Es uno de sus ataques? (se apagan cuando cambia de fase) */
    boolean ataca(Campanero j) {
        int t = tipo();
        return jefe == j && (t == ONDA || t == MANECILLAS || t == MARCA || t == LANZA || t == PENDULO || t == GRAN_CAMPANA || t == SECTORES || t == ENGRANE || t == SEGUNDERO || t == SENTENCIA);
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose p) {
        return tipo() == CRISTAL ? net.minecraft.world.entity.EntityDimensions.fixed(2.9F, 3.9F) : super.getDimensions(p);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> k) {
        super.onSyncedDataUpdated(k);
        if (TIPO.equals(k)) {
            refreshDimensions();
        }
    }

    @Override
    public boolean isPickable() {
        return tipo() == CRISTAL && (estado() & (ROTO | APAGADO)) == 0;
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource s, float n) {
        if (level().isClientSide() || tipo() != CRISTAL || (estado() & (ROTO | APAGADO)) != 0 || !(s.getEntity() instanceof net.minecraft.world.entity.player.Player)) {
            return false;
        }
        if ((estado() & PRENDIDO) == 0) {
            // todavía no le toca: suena hueca
            if (tickCount - golpeado > 5) {
                golpeado = tickCount;
                Combate.sonido(level(), position(), "campanero:cristal_apagado", 1.5F, 1F);
            }
            return false;
        }
        // cuentan los golpes, no la fuerza (pero un manotazo apurado, no)
        if (n < 3 || tickCount - golpeado < 7) {
            return false;
        }
        golpeado = tickCount;
        int v = (estado() & 3) - 1;
        poner(level(), DESTELLO, position().add(0, 1.9, 0), 0, 12, v <= 0 ? 8F : 4.4F, 0, 0);
        Fx.shakeNear(this, 12, v <= 0 ? 0.7F : 0.35F, 8);
        if (v <= 0) {
            reventar();
        } else {
            estado(v | PRENDIDO);
            Combate.sonido(level(), position(), "campanero:cristal_golpe", 2.4F, 0.9F + 0.14F * (VIDAS_CRISTAL - v));
        }
        return true;
    }

    /** Se rompe y le avisa al jefe. */
    void reventar() {
        if ((estado() & (ROTO | APAGADO)) != 0) {
            return;
        }
        estado(ROTO);
        seVa = tickCount + 34;
        Combate.sonido(level(), position(), "campanero:cristal_rompe", 4F, 0.95F + 0.06F * a());
        if (jefe != null) {
            jefe.cristalRoto(this);
        }
    }

    /** Se acabaron las doce: las que quedan se apagan. */
    void apagar(boolean caen) {
        if ((estado() & ROTO) == 0) {
            estado(caen ? ROTO | APAGADO : APAGADO);
            seVa = tickCount + 24;
        }
    }

    /** Hacia dónde apunta el segundero (grados). */
    public float anguloSegundero(float t) {
        float u = Math.max(0, t - SEGUNDERO_AVISA);
        return giro() + a() * b() * (u < 30 ? u * u / 60F : u - 15F);
    }

    private void segundero() {
        if (jefe != null && !jefe.detenido()) {
            discard();
            return;
        }
        if (tickCount <= SEGUNDERO_AVISA) {
            return;
        }
        Vec3 f = Combate.adelante(anguloSegundero(tickCount));
        for (ServerPlayer p : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(SEGUNDERO_LARGO + 1, 5, SEGUNDERO_LARGO + 1))) {
            Vec3 d = p.position().subtract(position());
            double largo = d.x * f.x + d.z * f.z, lado = Math.abs(d.x * f.z - d.z * f.x);
            if (largo < 2.2 || largo > SEGUNDERO_LARGO || lado > 0.65 || d.y > SEGUNDERO_ALTO - 0.15 || d.y < -2 || !puede(p, 18)) {
                continue;
            }
            tocados.put(p.getUUID(), tickCount);
            if (pegar(p, dano, "segundero")) {
                Vec3 v = new Vec3(-f.z, 0, f.x).scale(a() > 0 ? 0.7 : -0.7);
                Combate.empujarDesde(p, p.position().subtract(v), 0.6, 0.3);
                Fx.shake(p, 0.4F, 10);
            }
        }
    }

    // ------------------------------------------------------------------ el péndulo

    /** Por dónde corta en el pase {@code n}: cada vez por otra hora (va y viene: por eso la media vuelta). */
    public float planoPendulo(int n) {
        return giro() + n * 216F;
    }

    /** Como {@link #planoPendulo(int)}, pero en ese momento: en las orillas, arriba, va girando hacia el corte que sigue. */
    public float planoPendulo(float t) {
        int n = pasePendulo(t);
        float k = Mth.clamp((t - PENDULO_BAJA) / PENDULO_PASO - n, 0, 1), e = 0;
        if (k > 0.72F && n < PENDULO_PASES - 1) {
            float u = (k - 0.72F) / 0.28F;
            e = 18F * u * u;
        } else if (k < 0.28F && n > 0) {
            float u = 1 - k / 0.28F;
            e = -18F * u * u;
        }
        return planoPendulo(n) + e;
    }

    /** En qué pase va (0..). Cambia cuando está arriba, en la orilla. */
    public static int pasePendulo(float t) {
        return Mth.clamp((int) Math.floor((t - PENDULO_BAJA) / PENDULO_PASO), 0, PENDULO_PASES - 1);
    }

    /** El ángulo del brazo (grados; 0 = derecho hacia abajo). Empieza abierto, pasa por el centro a la mitad de cada pase. */
    public static float anguloPendulo(float t) {
        float u = (t - PENDULO_BAJA) / PENDULO_PASO;
        if (u <= 0) {
            return ABRE;
        }
        int n = pasePendulo(t);
        float k = Mth.clamp(u - n, 0, 1);
        return ABRE * Mth.cos(k * Mth.PI);
    }

    private void pendulo() {
        float t = tickCount;
        int n = pasePendulo(t);
        if (t < PENDULO_BAJA || t > PENDULO_BAJA + PENDULO_PASO * PENDULO_PASES) {
            return;
        }
        int k = (int) (t - PENDULO_BAJA) % PENDULO_PASO;
        Vec3 f = Combate.adelante(planoPendulo(n));
        if (k == PENDULO_PASO / 2 - 18) {
            Combate.sonido(level(), position(), "campanero:pendulo", 5F, 0.96F + n * 0.02F);
        }
        if (k == PENDULO_PASO / 2) {
            Fx.shakeNear(this, 30, 0.7F, 12);
            poner(level(), GRIETA, position().add(f.scale(8)), planoPendulo(n) + 180F, 46, 19F, random.nextFloat() * 50, 0);
        }
        // la hoja, entre el tick de antes y este
        for (int q = 0; q < 4; q++) {
            double a = Math.toRadians(anguloPendulo(t - 1 + (q + 1) / 4F));
            double largo = BRAZO - HOJA, lado = Math.sin(a) * largo, alto = EJE - Math.cos(a) * largo;
            for (ServerPlayer p : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(38, 30, 38))) {
                Vec3 d = p.position().subtract(position());
                double x = d.x * f.x + d.z * f.z, z = Math.abs(d.x * f.z - d.z * f.x), y = d.y + 0.9;
                // el carril marcado manda: por donde pasa el filo, corta (en las puntas va a dos palmos de la cabeza)
                boolean carril = Math.abs(x) < CARRIL && Math.abs(x - lado) < 3.3 && y > 0 && y < 4;
                if (z > 1.55 || !carril && Mth.square(x - lado) + Mth.square(y - alto) > HOJA * HOJA || !puede(p, 12)) {
                    continue;
                }
                tocados.put(p.getUUID(), tickCount);
                if (pegar(p, dano, "pendulo")) {
                    Combate.empujarDesde(p, p.position().add(f.scale(1)), 1.7, 0.65);
                    Fx.shake(p, 0.9F, 14);
                    Combate.sonido(level(), p.position(), "campanero:estocada", 1.4F, 0.8F);
                }
            }
        }
    }

    // ------------------------------------------------------------------ la Gran Campana

    private void granCampana() {
        int t = tickCount;
        if (t <= CAMPANA_FIJA && jefe != null) {
            // persigue a alguien hasta que se decide
            ServerPlayer p = sigue != null && level().getPlayerByUUID(sigue) instanceof ServerPlayer q && Combate.blanco(jefe, q) ? q : null;
            if (p == null) {
                for (ServerPlayer q : jefe.rivales(44)) {
                    p = p == null || q.distanceTo(this) < p.distanceTo(this) ? q : p;
                }
            }
            if (p != null) {
                Vec3 c = jefe.centro(), d = p.position().subtract(c);
                double l = Math.sqrt(d.x * d.x + d.z * d.z);
                if (l > 17) {
                    d = d.scale(17 / l);
                }
                Vec3 v = new Vec3(c.x + d.x, 0, c.z + d.z);
                if (hermana != null && !hermana.isRemoved()) {
                    // las chicas caen al lado de la grande, no encima
                    Vec3 g = new Vec3(v.x - hermana.getX(), 0, v.z - hermana.getZ());
                    if (g.length() < 10.5) {
                        Vec3 u = g.length() < 1 ? Combate.adelante(giro()) : g.normalize();
                        v = new Vec3(hermana.getX() + u.x * 10.5, 0, hermana.getZ() + u.z * 10.5);
                    }
                }
                v = v.subtract(getX(), 0, getZ()).scale(0.3);
                setPos(getX() + v.x, c.y, getZ() + v.z);
            }
        }
        float radio = CAMPANA_RADIO * a();
        boolean grande = a() >= 1;
        if (t == CAMPANA_CAE) {
            Combate.sonido(level(), position(), "campanero:gran_campana", grande ? 8F : 4F, grande ? 1F : 1.35F);
            Fx.shakeNear(this, 64, grande ? 1.9F : 1F, 34);
            poner(level(), DESTELLO, position().add(0, 2, 0), 0, 22, 17F * a(), 0, 0);
            poner(level(), GOLPE, position(), 0, 50, radio + 3F * a(), 0, 0);
            if (grande) {
                poner(level(), OLA_CIELO, position(), 0, 90, 1F, 0, 0);
            }
            for (ServerPlayer p : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(CAMPANA_RADIO + 1, 10, CAMPANA_RADIO + 1))) {
                double d = Math.sqrt(Mth.square(p.getX() - getX()) + Mth.square(p.getZ() - getZ()));
                if (d < radio + 0.3 && puede(p, 0) && pegar(p, dano, "gran_campana")) {
                    Combate.empujarDesde(p, position(), 2.0, 0.8);
                    Fx.flash(p, 0xB0FFE0A0, 14);
                }
            }
            if (grande) {
                poner(level(), ONDA, position(), 0, 50, 1F, 0, dano * 0.42F).de(jefe);
            }
        }
        if (t > CAMPANA_CAE) {
            // ahí dentro no se puede estar: empuja hacia afuera
            for (ServerPlayer p : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(CAMPANA_RADIO, 3, CAMPANA_RADIO))) {
                double dx = p.getX() - getX(), dz = p.getZ() - getZ(), d = Math.sqrt(dx * dx + dz * dz);
                if (d < radio && !p.isSpectator() && !p.isCreative()) {
                    d = Math.max(d, 0.01);
                    p.setDeltaMovement(dx / d * 0.5, p.getDeltaMovement().y, dz / d * 0.5);
                    p.hurtMarked = true;
                }
            }
            int k = t - CAMPANA_CAE;
            if (grande && k % CAMPANA_TOCA == 0 && k / CAMPANA_TOCA <= CAMPANA_TOQUES) {
                Combate.sonido(level(), position(), "campanero:gran_toque", 6F, 1F);
                Fx.shakeNear(this, 50, 0.8F, 16);
                poner(level(), ONDA, position(), 0, 50, 1F, 0, dano * 0.42F).de(jefe);
                poner(level(), OLA_CIELO, position(), 0, 80, 1F, 0, 0);
            }
        }
    }

    // ------------------------------------------------------------------ las horas del piso

    /** ¿Revienta la hora {@code h} (0..11) en la tanda {@code k}? La última deja solo un hueco de tres horas. */
    public boolean sector(int k, int h) {
        int s = (int) b();
        return k == 0 ? (h + s) % 2 == 0 : k == 1 ? (h + s) % 2 == 1 : Mth.positiveModulo(h - s, 12) >= 3;
    }

    /** La hora en la que está parado alguien. */
    public int horaDe(Vec3 p) {
        double a = Math.toDegrees(Math.atan2(p.x - getX(), -(p.z - getZ())));
        return Mth.positiveModulo((int) Math.floor((a + 15) / 30), 12);
    }

    private void sectores() {
        for (int k = 0; k < SECTOR_EN.length; k++) {
            if (tickCount == SECTOR_EN[k] - SECTOR_AVISO + 1) {
                Combate.sonido(level(), position(), "campanero:marca_sector", 2.5F, 0.9F + 0.12F * k);
            }
            if (tickCount != SECTOR_EN[k]) {
                continue;
            }
            Combate.sonido(level(), position(), "campanero:sector", 5F, 1F - 0.05F * k);
            Fx.shakeNear(this, 48, 1.1F, 18);
            poner(level(), OLA_CIELO, position(), 0, 70, 1F, 0, 0);
            for (ServerPlayer p : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(RADIO + 2, 6, RADIO + 2))) {
                double d = Math.sqrt(Mth.square(p.getX() - getX()) + Mth.square(p.getZ() - getZ()));
                if (d > RADIO + 1 || !sector(k, horaDe(p.position())) || jefe != null && !Combate.blanco(jefe, p)) {
                    continue;
                }
                if (pegar(p, dano, "sector")) {
                    Combate.empujarDesde(p, p.position().add(0, -1, 0), 0.2, 0.9);
                    Fx.shake(p, 0.8F, 14);
                }
            }
        }
    }

    // ------------------------------------------------------------------ los engranes

    /** Cuánto ha rodado. */
    public static float rodado(float t) {
        float u = Math.max(0, t - ENGRANE_SALE);
        return u < 12 ? u * u / 24F * ENGRANE_VEL : (u - 6) * ENGRANE_VEL;
    }

    private void engrane() {
        if (tickCount == 1) {
            Combate.sonido(level(), position(), "campanero:engrane_sale", 4F, 0.95F + random.nextFloat() * 0.1F);
        } else if (tickCount == ENGRANE_SALE) {
            Combate.sonido(level(), position().add(Combate.adelante(giro()).scale(14)), "campanero:engranes", 4F, 0.95F + random.nextFloat() * 0.1F);
        }
        if (tickCount < 8) {
            return;
        }
        Vec3 f = Combate.adelante(giro()), c = position().add(f.scale(rodado(tickCount)));
        if (tickCount > ENGRANE_SALE && tickCount % 7 == 0) {
            Fx.shakeNear(this, 40, 0.28F, 8);
        }
        for (ServerPlayer p : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(50, 13, 50))) {
            Vec3 d = p.position().subtract(c);
            double x = d.x * f.x + d.z * f.z, z = d.x * f.z - d.z * f.x, y = d.y + 0.9 - ENGRANE_RADIO;
            if (Math.abs(z) > 1.45 || x * x + y * y > Mth.square(ENGRANE_RADIO + 0.2) || !puede(p, 20)) {
                continue;
            }
            tocados.put(p.getUUID(), tickCount);
            if (pegar(p, dano, "engrane")) {
                Vec3 lado = new Vec3(f.z, 0, -f.x).scale(z >= 0 ? 1 : -1);
                Combate.empujarDesde(p, p.position().subtract(lado), 1.3, 0.6);
                Fx.shake(p, 0.8F, 14);
            }
        }
    }

    // ------------------------------------------------------------------ la sentencia

    /** La manecilla del mundo, parada en la orilla, se desploma y parte la arena. La herida que deja revienta un momento después. */
    private void sentencia() {
        int t = tickCount;
        Vec3 f = Combate.adelante(giro()), medio = position().add(f.scale(24));
        if (t == 2) {
            Combate.sonido(level(), medio, "campanero:engrane_sale", 5F, 0.7F);
        } else if (t == SENTENCIA_CAE - 15) {
            Combate.sonido(level(), medio, "campanero:pendulo", 6F, 0.72F);
        } else if (t == SENTENCIA_CAE) {
            Combate.sonido(level(), medio, "campanero:gran_campana", 7F, 1.25F);
            Combate.sonido(level(), medio, "campanero:mandoble", 5F, 0.6F);
            Fx.shakeNear(this, 80, 1.8F, 26);
            poner(level(), OLA_CIELO, medio, 0, 70, 1F, 0, 0);
            enLinea(f, SENTENCIA_ANCHO, dano, "sentencia", 1.3, 0.7);
        } else if (t == SENTENCIA_REVIENTA - 12) {
            Combate.sonido(level(), medio, "campanero:marca_sector", 3F, 0.8F);
        } else if (t == SENTENCIA_REVIENTA) {
            Combate.sonido(level(), medio, "campanero:sector", 5F, 0.85F);
            Fx.shakeNear(this, 64, 1F, 16);
            enLinea(f, SENTENCIA_HERIDA, dano * 0.7F, "herida", 0.4, 0.9);
        }
    }

    private void enLinea(Vec3 f, float ancho, float cuanto, String de, double empuja, double sube) {
        if (jefe == null) {
            return;
        }
        for (ServerPlayer p : jefe.rivales(60)) {
            Vec3 d = p.position().subtract(position());
            double largo = d.x * f.x + d.z * f.z, lado = d.x * f.z - d.z * f.x;
            if (largo < -1 || largo > SENTENCIA_LARGO || Math.abs(lado) > ancho + 0.3 || d.y > 5 || d.y < -2) {
                continue;
            }
            if (pegar(p, cuanto, de)) {
                Vec3 x = new Vec3(f.z, 0, -f.x).scale(lado >= 0 ? 1 : -1);
                Combate.empujarDesde(p, p.position().subtract(x), empuja, sube);
                Fx.shake(p, 1F, 16);
                Fx.flash(p, 0x80FFE0A0, 10);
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
