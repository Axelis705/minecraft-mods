package com.endupdate.dragon;

import com.axeliscore.combat.Combate;
import com.axeliscore.fx.Fx;
import com.axeliscore.plat.Plat;
import com.endupdate.EndUpdate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Lo que sueltan los ataques del dragón: agujas de cristal que caen, espinas que brotan del piso, el rayo de su boca, su fuego, el fuego
 * que se queda en el suelo, la onda de su rugido y la estrella que carga antes de estallar. Todo es una sola entidad con un tipo: el
 * dibujo está en {@code client/EfectoRenderer}. No se guarda con el mundo.
 */
public class Efecto extends Entity {
    public static final int AGUJA = 0, ESPINA = 1, RAYO = 2, NOVA = 3, ONDA = 4, FUEGO = 5, LLAMA = 6, ESTALLIDO = 7, COLUMNA = 8, PINCHO = 10, GRIETA = 11, CURA = 12, TAJO = 13, LATIGO = 14, CHOQUE = 16, MUERTE = 17, CIELO = 18, SUELO = 19, HIELO = 20, ESQUIRLAS = 21, COPO = 22;
    /** Cuánto tarda en llegar un cristal desde que lo lanza (antes, crece en su ala). */
    public static final int VUELO = 15;
    private static final EntityDataAccessor<Integer> TIPO = SynchedEntityData.defineId(Efecto.class, EntityDataSerializers.INT);
    /** De qué elemento es (los colores, y si la columna es de fuego, de hielo o un rayo). */
    private static final EntityDataAccessor<Integer> VARIANTE = SynchedEntityData.defineId(Efecto.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DURA = SynchedEntityData.defineId(Efecto.class, EntityDataSerializers.INT);
    /** Dos medidas (según el tipo) y hacia dónde llega (el rayo y la llama; contado desde el centro del mundo). */
    private static final EntityDataAccessor<Float> A = SynchedEntityData.defineId(Efecto.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> B = SynchedEntityData.defineId(Efecto.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HX = SynchedEntityData.defineId(Efecto.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HY = SynchedEntityData.defineId(Efecto.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HZ = SynchedEntityData.defineId(Efecto.class, EntityDataSerializers.FLOAT);

    // ---- (servidor)
    private Guardian dueno;
    /** Si lo soltó un jugador (con el Colmillo): les pega a las criaturas, no a los jugadores, y cada quien recibe uno solo por golpe. */
    private net.minecraft.server.level.ServerPlayer mano;
    private float dano, alcance;
    /** De qué ala sale el cristal, y en qué parte de ella. */
    private int ala;
    private Vec3 puesto = Vec3.ZERO;
    private Set<UUID> tocados = new HashSet<>();
    // ---- (cliente) para dibujar sin saltos
    public Vec3 hastaAntes;

    public Efecto(EntityType<? extends Efecto> t, Level l) {
        super(t, l);
        this.noPhysics = true;
        //#if MC < 1.21.2
        this.noCulling = true;
        //#endif
        setNoGravity(true);
    }

    /** Lo suelta un jugador. {@code a}: cuándo pega (o cuánto dura el fuego); {@code medida}: su altura o radio; {@code ya}: a quiénes ya les pegó este golpe. */
    public static Efecto deJugador(net.minecraft.server.level.ServerPlayer p, Variante v, int tipo, Vec3 q, int a, float medida, float alcance, float dano, Set<UUID> ya) {
        Efecto e = Plat.create(EndUpdate.EFECTO.get(), (ServerLevel) p.level());
        e.setPos(q.x, q.y, q.z);
        e.entityData.set(TIPO, tipo);
        e.entityData.set(VARIANTE, v.ordinal());
        e.entityData.set(DURA, tipo == FUEGO ? a : tipo == ESTALLIDO ? 22 : tipo == SUELO ? a + 90 : tipo == COPO ? a + 70 : tipo == ESQUIRLAS ? 18 : a + (tipo == ESPINA || v == Variante.ESCARCHA ? 26 : 18));
        e.entityData.set(A, tipo == FUEGO || tipo == ESTALLIDO ? medida : (float) Math.max(1, a));
        e.entityData.set(B, tipo == ESTALLIDO ? 1F : medida);
        e.mano = p;
        e.dano = dano;
        e.alcance = alcance;
        if (ya != null) {
            e.tocados = ya;
        }
        p.level().addFreshEntity(e);
        return e;
    }

    /** (Servidor) A quién tiene atrapado este bloque de hielo, con cuánta vida lo agarró y hacia dónde miraba. */
    private net.minecraft.world.entity.LivingEntity preso;
    private float vidaPreso, giroPreso;
    /** Cuánto se queda atrapado quien toque este hielo, y lo que le hace al reventar. */
    private int encierra;
    private float revienta;

    /** Está adentro de un bloque de hielo: ni camina ni ataca. */
    public static final com.axeliscore.combat.Estado HELADO = com.axeliscore.combat.Estados.registrar(
            new com.axeliscore.combat.Estado(EndUpdate.MODID, "helado", 0x8FE3FF).icono(2).aturde().particula("snowflake"));

    /** Piso que se congela a los {@code a} ticks: atrapa a quien esté encima, y su dueño resbala rápido sobre él. */
    public static void suelo(net.minecraft.server.level.ServerPlayer p, Vec3 q, int a, float radio, float dano, int encierra, float revienta, Set<UUID> ya) {
        Efecto e = deJugador(p, Variante.ESCARCHA, SUELO, q, a, radio, radio + 0.4F, dano, ya);
        e.encierra = encierra;
        e.revienta = revienta;
        e.hasta(new Vec3(p.getYRot(), 0, 0));
    }

    /** Encierra a una criatura en un bloque de hielo; al primer golpe (o al acabarse el tiempo) se hace pedazos. Lo muy grande no cabe: solo se enfría. */
    public static void encerrar(net.minecraft.server.level.ServerPlayer p, net.minecraft.world.entity.LivingEntity x, int ticks, float revienta) {
        Variante.ESCARCHA.dejar(x);
        if (!x.isAlive() || x instanceof com.axeliscore.combat.Jefe || x.getBbWidth() > 3.2F || x.getMaxHealth() > 250 && !(x instanceof Player) || com.axeliscore.combat.Estados.tiene(x, HELADO)) {
            return;
        }
        if (x instanceof Player) {
            ticks = Math.min(ticks, 26);
        }
        if (!com.axeliscore.combat.Estados.aplicar(x, HELADO, ticks + 2, 1, p)) {
            return;
        }
        Efecto e = deJugador(p, Variante.ESCARCHA, HIELO, x.position(), 0, x.getBbHeight(), 0, revienta, null);
        e.entityData.set(A, x.getBbWidth());
        e.entityData.set(DURA, ticks);
        e.preso = x;
        e.vidaPreso = x.getHealth();
        e.giroPreso = x.getYRot();
        Combate.sonido((ServerLevel) x.level(), x.position(), "minecraft:entity.player.hurt_freeze", 0.7F, 0.7F + x.getRandom().nextFloat() * 0.2F);
    }

    private void apresar(ServerLevel l) {
        if (preso == null || !preso.isAlive() || preso.isRemoved() || preso.level() != l) {
            quebrar(l, 0);
            return;
        }
        setPos(preso.getX(), preso.getY(), preso.getZ());
        if (!(preso instanceof Player)) {
            preso.setYRot(giroPreso);
            preso.yBodyRot = giroPreso;
            preso.yHeadRot = giroPreso;
        }
        if (preso instanceof net.minecraft.world.entity.Mob m) {
            m.setTarget(null);
        }
        if (tickCount > 4 && preso.getHealth() < vidaPreso - 0.01F) {
            quebrar(l, dano * 1.5F);        // le pegaron estando congelado: duele más
        } else if (tickCount >= dura() - 1) {
            quebrar(l, dano);
        } else {
            vidaPreso = preso.getHealth();
        }
    }

    private void quebrar(ServerLevel l, float n) {
        Vec3 c = position();
        float ancho = a(), alto = b();
        net.minecraft.world.entity.LivingEntity x = preso;
        preso = null;
        discard();
        deJugador(mano, Variante.ESCARCHA, ESQUIRLAS, c, 0, alto, 0, 0, null).entityData.set(A, ancho);
        Combate.sonido(l, c, "minecraft:block.glass.break", 0.8F, 0.75F + random.nextFloat() * 0.2F);
        l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.ICE.defaultBlockState()),
                c.x, c.y + alto * 0.5, c.z, 34, ancho * 0.45, alto * 0.35, ancho * 0.45, 0.1);
        l.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, c.x, c.y + alto * 0.5, c.z, 16, ancho * 0.4, alto * 0.3, ancho * 0.4, 0.12);
        if (x == null || n <= 0) {
            return;
        }
        com.axeliscore.combat.Estados.quitar(x, HELADO);
        Plat.sinInvulnerable(x);
        Combate.danar(x, l.damageSources().playerAttack(mano), n);
        // los pedazos también les pegan a los de junto
        for (net.minecraft.world.entity.LivingEntity o : l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(2.8, 2, 2.8))) {
            if (o != x && o != mano && o.isAlive() && !(o instanceof net.minecraft.world.entity.decoration.ArmorStand) && !o.isAlliedTo(mano) && !(o instanceof Player q && !mano.canHarmPlayer(q))
                    && !(o instanceof net.minecraft.world.entity.TamableAnimal t && t.isOwnedBy(mano)) && !com.axeliscore.combat.Estados.tiene(o, HELADO)) {
                Combate.danar(o, l.damageSources().playerAttack(mano), n * 0.4F);
            }
        }
    }

    /** Quien lo hizo corre más sobre su hielo; a los demás les cuesta. */
    private void resbalar(ServerLevel l) {
        for (net.minecraft.world.entity.LivingEntity x : l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(position(), position()).inflate(alcance, 1, alcance))) {
            if (x == mano || x.isAlliedTo(mano)) {
                x.addEffect(new net.minecraft.world.effect.MobEffectInstance(rapido(), 14, 2, false, false, false));
            } else if (!(x instanceof Player p && !mano.canHarmPlayer(p)) && !(x instanceof net.minecraft.world.entity.TamableAnimal t && t.isOwnedBy(mano))) {
                Variante.ESCARCHA.dejar(x);
            }
        }
    }

    //#if MC >= 26.1
    //$$ private static net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> rapido() {
    //$$     return net.minecraft.world.effect.MobEffects.SPEED;
    //$$ }
    //#else
    private static net.minecraft.world.effect.MobEffect rapido() {
        return net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED;
    }
    //#endif

    /** El rayo del Colmillo: sale de la mano y sigue la mirada mientras dura. */
    public static void rayoDe(net.minecraft.server.level.ServerPlayer p, Variante v, int ticks, float dano) {
        Efecto e = Plat.create(EndUpdate.EFECTO.get(), (ServerLevel) p.level());
        e.entityData.set(TIPO, RAYO);
        e.entityData.set(VARIANTE, v.ordinal());
        e.entityData.set(DURA, ticks);
        e.entityData.set(A, 0F);
        e.entityData.set(B, 3F);
        e.mano = p;
        e.dano = dano;
        e.apunta((ServerLevel) p.level());
        p.level().addFreshEntity(e);
    }

    private void apunta(ServerLevel l) {
        Vec3 ojo = mano.getEyePosition(), d = mano.getLookAngle(), lado = Combate.adelante(mano.getYRot() + 90);
        Vec3 o = ojo.add(d.scale(0.9)).add(lado.scale(0.38)).add(0, -0.34, 0);
        setPos(o.x, o.y, o.z);
        hasta(l.clip(new net.minecraft.world.level.ClipContext(ojo, ojo.add(d.scale(34)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, mano)).getLocation());
    }

    /** A todo lo que atraviesa el rayo de un jugador. */
    private void atravesar(ServerLevel l) {
        Vec3 a = position(), b = hasta();
        for (net.minecraft.world.entity.LivingEntity x : l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(a, b).inflate(1.5))) {
            if (x == mano || !x.isAlive() || x instanceof net.minecraft.world.entity.decoration.ArmorStand || x.isAlliedTo(mano) || x instanceof Player p && !mano.canHarmPlayer(p)
                    || x instanceof net.minecraft.world.entity.TamableAnimal t && t.isOwnedBy(mano) || x.getBoundingBox().inflate(0.55).clip(a, b).isEmpty() && !x.getBoundingBox().inflate(0.55).contains(a)) {
                continue;
            }
            Plat.sinInvulnerable(x);
            if (Combate.danar(x, l.damageSources().playerAttack(mano), dano)) {
                variante().dejar(x);
            }
        }
        l.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, b.x, b.y, b.z, 4, 0.15, 0.15, 0.15, 0.10);
    }

    private void herir(ServerLevel l, double r, double alto) {
        for (net.minecraft.world.entity.LivingEntity x : l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(position(), position()).inflate(r, alto, r))) {
            double d = Math.hypot(x.getX() - getX(), x.getZ() - getZ()) - x.getBbWidth() / 2;
            if (d > r || !x.isAlive() || x == mano || x instanceof net.minecraft.world.entity.decoration.ArmorStand || x.isAlliedTo(mano) || x instanceof Player p && !mano.canHarmPlayer(p)
                    || x instanceof net.minecraft.world.entity.TamableAnimal t && t.isOwnedBy(mano) || tipo() != FUEGO && !tocados.add(x.getUUID())) {
                continue;
            }
            Plat.sinInvulnerable(x);
            float n = tipo() == ESTALLIDO ? dano * (float) (1 - 0.55 * Math.max(0, d) / r) : dano;
            if (Combate.danar(x, l.damageSources().playerAttack(mano), n)) {
                if (tipo() == SUELO) {
                    encerrar((net.minecraft.server.level.ServerPlayer) mano, x, encierra, revienta);
                    continue;
                }
                variante().dejar(x);
                Combate.empujarDesde(x, tipo() == ESTALLIDO ? position() : mano.position(), tipo() == ESTALLIDO ? 1.3 : 0.35, tipo() == FUEGO ? 0 : 0.5);
            }
        }
    }

    private static Efecto nuevo(Guardian g, int tipo, Vec3 p, int dura, float a, float b, float dano) {
        Efecto e = Plat.create(EndUpdate.EFECTO.get(), (ServerLevel) g.level());
        e.setPos(p.x, p.y, p.z);
        e.entityData.set(TIPO, tipo);
        e.entityData.set(VARIANTE, Variante.NORMAL.ordinal());
        e.entityData.set(DURA, dura);
        e.entityData.set(A, a);
        e.entityData.set(B, b);
        e.dueno = g;
        e.dano = dano;
        g.level().addFreshEntity(e);
        return e;
    }

    /** Un cristal que le crece en un ala, sale volando y se clava en el piso a los {@code ticks}; se queda ahí un momento y se rompe. */
    static Efecto aguja(Guardian g, Vec3 piso, int ticks, float alto) {
        Efecto e = nuevo(g, AGUJA, piso, ticks + 46, ticks, alto, 0);
        e.ala = 1 + (e.getId() & 1);
        e.puesto = new Vec3((e.random.nextDouble() - 0.5) * 6, e.random.nextDouble() * 2.4, (e.random.nextDouble() - 0.5) * 6);
        e.hasta(g.sale(e.ala).add(e.puesto));
        return e;
    }

    /** Un cristal que brota del piso y se queda ahí: lastima a quien lo toca. */
    static Efecto pincho(Guardian g, Vec3 piso, int ticks, float alto, int queda) {
        return nuevo(g, PINCHO, piso, ticks + queda, ticks, alto, 5);
    }

    /** El piso abierto y ardiendo, que se queda. */
    static Efecto grieta(Guardian g, Vec3 piso, float radio) {
        return nuevo(g, GRIETA, piso, 12000, radio, 0, 4);
    }

    /** Solo se ve (el daño lo pone el aviso del ataque): el filo de un golpe a los {@code espera} ticks. {@code forma}: 0 y 1 un zarpazo hacia cada lado, 2 la mordida, 3 la cola. */
    static void tajo(Guardian g, Vec3 p, int espera, float giro, int forma) {
        nuevo(g, TAJO, p, espera + (forma == 3 ? 14 : 9), espera, forma, 0).hasta(new Vec3(giro, 0, 0));
    }

    /** La cadena que se estrella en línea recta: truena el piso y se queda marcado un momento. */
    static void latigo(Guardian g, Vec3 p, int espera, float giro, float largo) {
        nuevo(g, LATIGO, p, espera + 26, espera, largo, 0).hasta(new Vec3(giro, 0, 0));
    }

    /** El piso que recibe todo su peso: un anillo de polvo y piedra que se abre, y rajas. */
    static void choque(Guardian g, Vec3 p, float radio) {
        nuevo(g, CHOQUE, p, 22, 0, radio, 0);
    }

    /** Su final: la luz se le sale por las grietas y a los {@code espera} ticks revienta en una columna hasta el cielo. Sigue aunque él ya no esté. */
    static void muerte(Guardian g, Vec3 p, int espera) {
        nuevo(g, MUERTE, p, espera + 64, espera, 0, 0);
    }

    /** Un cristal que flota en el cielo y lo cura: hay que romperlo de un flechazo. {@code sale}: de dónde lo lanza. */
    static Efecto cura(Guardian g, Vec3 arriba, Vec3 sale) {
        Efecto e = nuevo(g, CURA, arriba, Guardian.T_CURA + 60, 26, 0, 0);
        e.hasta(sale);
        e.refreshDimensions();
        return e;
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose p) {
        return tipo() == CURA ? net.minecraft.world.entity.EntityDimensions.scalable(2.4F, 3.6F) : super.getDimensions(p);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> k) {
        super.onSyncedDataUpdated(k);
        if (TIPO.equals(k)) {
            refreshDimensions();
        }
    }

    /** Alguien le pegó: solo se rompen los que lo curan. */
    private boolean golpeado(net.minecraft.world.damagesource.DamageSource s) {
        if (tipo() != CURA || tickCount < 8 || !(s.getEntity() instanceof Player) || isRemoved() || !(level() instanceof ServerLevel l)) {
            return false;
        }
        Vec3 c = position().add(0, 1.8, 0);
        Combate.sonido(l, c, "end_update:cristal.rompe", 7F, 0.7F);
        Combate.sonido(l, c, "end_update:cristal.clava", 5F, 1.2F);
        l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.AMETHYST_CLUSTER.defaultBlockState()), c.x, c.y, c.z, 90,
                0.7, 1.0, 0.7, 0.3);
        l.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, c.x, c.y, c.z, 50, 0.4, 0.8, 0.4, 0.28);
        discard();
        return true;
    }

    /** Se acaba en un momento (no de golpe). */
    void apagar() {
        entityData.set(DURA, Math.min(dura(), tickCount + 16));
    }

    /** Hasta dónde llegó la onda de un estallido grande a esa edad. */
    public static float frente(float radio, float edad, float dura) {
        return radio * (1 - (float) Math.pow(1 - Math.max(0, Math.min(1, edad / dura)), 1.7));
    }

    /** Una espina que brota del piso a los {@code ticks}. */
    static Efecto espina(Guardian g, Vec3 piso, int ticks, float alto) {
        return nuevo(g, ESPINA, piso, ticks + 34, ticks, alto, 0);
    }

    /** Fuego que se queda en el piso y quema a quien lo pisa. */
    static Efecto fuego(Guardian g, Vec3 piso, float radio, int ticks, float dano) {
        return nuevo(g, FUEGO, piso, ticks, radio, 0, dano);
    }

    /** Un anillo que se abre por el piso a {@code rapidez} bloques por tick; se esquiva saltando. */
    static Efecto onda(Guardian g, Vec3 piso, float rapidez, float radio, float dano) {
        return nuevo(g, ONDA, piso, Math.round(radio / rapidez), rapidez, radio, dano);
    }

    /** Uno de los rayos de su boca. {@code cual}: el primero junta más luz en la boca (si no, con cinco encimados sería una mancha). */
    static Efecto rayo(Guardian g, Vec3 boca, Vec3 hasta, int avisa, int ticks, int cual) {
        Efecto e = nuevo(g, RAYO, boca, ticks, avisa, cual == 0 ? 0 : 1, 0);
        e.hasta(hasta);
        return e;
    }

    static Efecto llama(Guardian g, Vec3 boca, Vec3 hasta, int ticks) {
        Efecto e = nuevo(g, LLAMA, boca, ticks, 0, 0, 0);
        e.hasta(hasta);
        return e;
    }

    /** La estrella que carga frente al pecho: crece hasta {@code radio}. */
    static Efecto nova(Guardian g, Vec3 p, int ticks, float radio) {
        return nuevo(g, NOVA, p, ticks, radio, 0, 0);
    }

    /** La grieta que se abre en el cielo: por ahí entra. */
    static Efecto cielo(Guardian g, Vec3 p, int ticks, float angulo) {
        return nuevo(g, CIELO, p, ticks, Guardian.T_SALE, angulo, 0);
    }

    static Efecto estallido(Guardian g, Vec3 p, float radio) {
        return nuevo(g, ESTALLIDO, p, 48, radio, 0, 0);
    }

    void hasta(Vec3 v) {
        entityData.set(HX, (float) v.x);
        entityData.set(HY, (float) v.y);
        entityData.set(HZ, (float) v.z);
    }

    public int tipo() {
        return entityData.get(TIPO);
    }

    public Variante variante() {
        return Variante.de(entityData.get(VARIANTE));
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

    public Vec3 hasta() {
        return new Vec3(entityData.get(HX), entityData.get(HY), entityData.get(HZ));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            hastaAntes = hastaAntes == null ? hasta() : hastaAntes.lerp(hasta(), 0.55);
            //#if MC >= 26.1
            //$$ getInterpolation().interpolate();
            //#else
            if (pasos > 0) {
                setPos(getX() + (lx - getX()) / pasos, getY() + (ly - getY()) / pasos, getZ() + (lz - getZ()) / pasos);
                pasos--;
            }
            //#endif
            return;
        }
        ServerLevel l = (ServerLevel) level();
        if ((dueno == null || dueno.isRemoved()) && (mano == null || mano.isRemoved()) && tipo() != MUERTE || tickCount > dura()) {
            discard();
            return;
        }
        int t = tipo();
        if (t == MUERTE) {
            if (dueno != null && !dueno.isRemoved()) {
                setPos(dueno.getX(), dueno.getY(), dueno.getZ());
            }
            if (tickCount == (int) a()) {
                Combate.sonido(l, position(), "end_update:nova.estalla", 12F, 1.25F);
                Combate.sonido(l, position(), "end_update:cristal.canta", 9F, 0.7F);
                Fx.shakeNear(this, 150, 1.2F, 34);
                for (Player p : l.players()) {
                    if (p instanceof net.minecraft.server.level.ServerPlayer sp && sp.distanceTo(this) < 150) {
                        Fx.flash(sp, 0x90F4E6FF, 16);
                    }
                }
            }
            return;
        }
        if (mano != null && t == RAYO) {
            if (!mano.isAlive() || mano.level() != l) {
                discard();
                return;
            }
            apunta(l);
            if (tickCount > 3 && tickCount % 5 == 0) {
                atravesar(l);
            }
        } else if (mano != null) {
            if (t == HIELO) {
                apresar(l);
                return;
            }
            if (t == SUELO && tickCount > a() && tickCount % 5 == 0 && tickCount < dura() - 12) {
                resbalar(l);
            }
            if ((t == ESPINA || t == COLUMNA || t == SUELO) && tickCount == (int) a() || t == ESTALLIDO && tickCount == 2) {
                herir(l, alcance, t == ESTALLIDO ? 5 : 3);
            } else if (t == FUEGO && tickCount > 4 && tickCount % 10 == 0) {
                herir(l, alcance, 1.2);
            }
        }
        if (t == CURA && dueno != null) {
            // si tardan mucho, van bajando: quien no traiga arco también alcanza a romperlos
            if (tickCount > Guardian.T_BAJAN && getY() > Combate.suelo(l, position()) + 1.2) {
                setPos(getX(), getY() - 0.085, getZ());
            }
            if (tickCount == (int) a()) {
                Combate.sonido(l, position(), "end_update:cristal.brota", 4F, 1.2F);
            }
        }
        if (t == AGUJA && dueno != null && tickCount <= (int) a() - VUELO) {
            hasta(dueno.sale(ala).add(puesto));
            if (tickCount == (int) a() - VUELO) {
                Combate.sonido(l, hasta(), "end_update:cristal.lanza", 5F, 0.9F + random.nextFloat() * 0.25F);
            }
        }
        if (t == ESTALLIDO && dueno != null) {
            double r = frente(a(), tickCount, dura());
            for (Player p : java.util.List.copyOf(l.players())) {
                if (p instanceof net.minecraft.server.level.ServerPlayer sp && p.position().distanceTo(position()) <= r + 1 && tocados.add(p.getUUID())) {
                    dueno.alcanzar(l, position(), sp);
                }
            }
        }
        if (t == PINCHO && dueno != null && tickCount > a() + 3 && tickCount % 10 == 0 && tickCount < dura() - 6) {
            for (Player p : l.players()) {
                if (Combate.blanco(dueno, p) && Math.hypot(p.getX() - getX(), p.getZ() - getZ()) < 0.95 && p.getY() - getY() < b() * 0.8 && p.getY() - getY() > -1.5) {
                    dueno.pegar(p, dano);
                    Combate.empujarDesde(p, position(), 0.4, 0.2);
                }
            }
        }
        if ((t == AGUJA || t == ESPINA || t == PINCHO) && tickCount == (int) a()) {
            Combate.sonido(l, position(), t == AGUJA ? "end_update:cristal.clava" : "end_update:cristal.brota", mano != null ? 0.45F : 1.4F, 0.85F + random.nextFloat() * 0.3F);
            Fx.shakeNear(this, 9, mano != null ? 0.15F : 0.35F, 8);
        } else if ((t == AGUJA || t == ESPINA || t == PINCHO) && tickCount == dura() - 1) {
            Combate.sonido(l, position(), "end_update:cristal.rompe", 0.9F, 0.9F + random.nextFloat() * 0.3F);
        } else if (t == COLUMNA && tickCount == (int) a()) {
            Variante v = variante();
            Combate.sonido(l, position(), v == Variante.ESCARCHA ? "end_update:cristal.brota" : v == Variante.BRASA ? "end_update:dragon.llama" : "end_update:rayo.golpe",
                    mano != null ? 0.5F : v == Variante.TORMENTA ? 3F : 1.8F, 0.9F + random.nextFloat() * 0.3F);
            Fx.shakeNear(this, 14, v == Variante.TORMENTA ? 0.7F : 0.4F, 8);
        } else if (t == COLUMNA && variante() == Variante.ESCARCHA && tickCount == dura() - 1) {
            Combate.sonido(l, position(), "end_update:cristal.rompe", 1.2F, 0.8F + random.nextFloat() * 0.2F);
        } else if ((t == FUEGO || t == GRIETA) && dueno != null && tickCount > (t == GRIETA ? 20 : 6) && tickCount % 10 == 0) {
            for (Player p : l.players()) {
                double dx = p.getX() - getX(), dz = p.getZ() - getZ();
                if (Combate.blanco(dueno, p) && dx * dx + dz * dz < (a() + 0.3) * (a() + 0.3) && Math.abs(p.getY() - getY()) < 1.3) {
                    dueno.pegar(p, dano);
                }
            }
        } else if (t == ONDA && dueno != null) {
            double r = a() * tickCount;
            for (Player p : l.players()) {
                double d = Math.hypot(p.getX() - getX(), p.getZ() - getZ());
                if (Combate.blanco(dueno, p) && Math.abs(d - r) < 1.1 && !tocados.contains(p.getUUID())) {
                    double piso = Combate.suelo(l, p.position().add(0, 0.3, 0));
                    if (p.getY() - piso < 0.55) {
                        tocados.add(p.getUUID());
                        dueno.pegar(p, dano);
                        Combate.empujarDesde(p, position(), 1.1, 0.55);
                    }
                }
            }
        }
    }

    // (cliente) llega a cada lugar en 2 ticks: la estrella y el rayo siguen al dragón sin brincar
    //#if MC >= 26.1
    //$$ @Override
    //$$ protected net.minecraft.world.entity.InterpolationHandler createInterpolationHandler() {
    //$$     return net.minecraft.world.entity.SteppedInterpolationHandler.create(this);
    //$$ }
    //#else
    private int pasos;
    private double lx, ly, lz;

    @Override
    //#if MC >= 1.20.2
    //$$ public void lerpTo(double x, double y, double z, float yaw, float pitch, int n) {
    //#else
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int n, boolean tp) {
    //#endif
        lx = x;
        ly = y;
        lz = z;
        pasos = 2;
    }
    //#endif

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder b) {
    //$$     b.define(TIPO, 0);
    //$$     b.define(VARIANTE, 0);
    //$$     b.define(DURA, 20);
    //$$     b.define(A, 0F);
    //$$     b.define(B, 0F);
    //$$     b.define(HX, 0F);
    //$$     b.define(HY, 0F);
    //$$     b.define(HZ, 0F);
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
        entityData.define(TIPO, 0);
        entityData.define(VARIANTE, 0);
        entityData.define(DURA, 20);
        entityData.define(A, 0F);
        entityData.define(B, 0F);
        entityData.define(HX, 0F);
        entityData.define(HY, 0F);
        entityData.define(HZ, 0F);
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

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public boolean hurtServer(ServerLevel l, net.minecraft.world.damagesource.DamageSource s, float n) {
    //$$     return golpeado(s);
    //$$ }
    //#else
    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource s, float n) {
        return golpeado(s);
    }
    //#endif

    //#if MC < 1.20.5
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(this);
    }
    //#endif

    /** Se ve desde toda la isla (de fábrica, algo tan chico deja de dibujarse a unos pasos). */
    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 256 * 256;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return tipo() == CURA;
    }

    @Override
    public boolean isPushable() {
        return false;
    }
}
