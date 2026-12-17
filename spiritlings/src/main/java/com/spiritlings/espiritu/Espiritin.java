package com.spiritlings.espiritu;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Pose;
import com.axeliscore.character.CoreMob;
import com.axeliscore.combat.Combate;
import com.spiritlings.Spiritlings;
import com.axeliscore.luz.Luces;
import com.axeliscore.fx.Fx;
import com.axeliscore.fx.Efectos;
import com.axeliscore.plat.Plat;
import com.spiritlings.registry.ModRegistry;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Un espiritín: el compañero elemental de un jugador. Flota junto a su hombro, lo sigue a donde vaya (atraviesa lo que haga falta, no
 * se atora), no se puede lastimar y no se guarda en el mundo: vive en los datos de su dueño ({@link Espiritus}) y aparece con él.
 * Su forma ({@link #variant()}) dice el elemento y si ya evolucionó.
 */
public class Espiritin extends CoreMob {
    /** Lo que hace de vez en cuando si está tranquilo (los primeros salen más seguido). */
    private static final String[] GESTOS = {"curioso", "curioso", "colita", "colita", "estirar", "sacudir", "saludar", "happy"};
    /**
     * (Cliente) ¿Se le puede hacer clic? Agachado, con una golosina o una etiqueta en la mano, o cuando está quieto delante de ti
     * esperándote (y no traes una herramienta o un arma): así no estorba al picar ni al pelear.
     */
    public static java.util.function.Predicate<Espiritin> tocable = e -> true;
    /** (Cliente) Teclas mientras lo montas: subir (salto) e ir rápido (correr); las pone el cliente. */
    public static BooleanSupplier subir = () -> false, turbo = () -> false;
    /** Altura del asiento (bloques sobre sus pies) cuando lo montas (el adulto ya es grande). */
    public static final double ASIENTO = 1.35;
    /** (Cliente) ¿Lo va montando el jugador de esta pantalla, en primera persona? Entonces no se dibuja su cuello y su cabeza (taparían la vista). */
    public static java.util.function.Predicate<Espiritin> primeraPersona = e -> false;
    /** Tamaño de su caja (para hacerle clic y para chocar al volar): el adulto es grande. */
    private boolean grande;
    /** (Cliente) El brillito que va soltando; lo pone el cliente. */
    public static Consumer<Espiritin> aura = e -> {
    };
    private UUID dueno;
    /** Ticks que faltan para terminar de evolucionar (-1 = no está evolucionando). */
    private int evoEn = -1;
    /** Duración de la evolución y del nacimiento en la maceta (en ticks), y en qué tick del nacimiento se abre la maceta. */
    private static final int EVO = 110, NACE = 80, ABRE = 34;
    /** Ticks que le faltan al nacimiento (-1 = ya nació) y la maceta de donde sale. */
    private int nacerEn = -1;
    private net.minecraft.core.BlockPos maceta;
    private int gesto = 200, mimo, vida;
    /** Qué está haciendo: acompaña al hombro, va sentado en la cabeza, se esconde asustado, baila o duerme. */
    public static final int HOMBRO = 0, CABEZA = 1, ASUSTADO = 2, BAILA = 3, DUERME = 4;
    private int estado = HOMBRO;
    /** Ticks que su dueño lleva quieto, y si hay música cerca (se mira cada 2 segundos). */
    private int quietud;
    private boolean musica, creeper, lluvia;
    /** Si descansa en el farol de su dueño: dónde está el farol, qué lugar de la ronda le toca y cuántos son. */
    private net.minecraft.core.BlockPos hogar;
    private int lugar, de = 1;
    private boolean dormido;
    /** Ticks que se queda donde está (recién nacido) y ticks que le quedan de estar delante de su dueño (a la vista). */
    private int pausa, frente;
    private int paseo = 500;
    /** Dónde estaba su dueño el tick anterior (para adelantarse a su paso cuando va en su cabeza). */
    private Vec3 antes, paso = Vec3.ZERO;
    /**
     * Hacia dónde camina su dueño (no hacia dónde mira: así no gira con la cámara), si está esperando delante de él, hacia dónde miraba
     * su dueño cuando se detuvo, y ticks desde que su dueño picó o pegó (mientras pica no se le pone enfrente).
     */
    private float rumbo, esperaYaw;
    private boolean esperando;
    private int picando;

    /** Las monturas que lleva (1 = la de su dueño, 2 = la de un amigo): se ven en su lomo y dicen quién lo puede montar. */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> MONTURAS = net.minecraft.network.syncher.SynchedEntityData.defineId(
            Espiritin.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
    /** Quién es su dueño (para el juego de cada jugador: quién lo maneja y en qué asiento va cada quien). */
    private static final net.minecraft.network.syncher.EntityDataAccessor<String> DUENO = net.minecraft.network.syncher.SynchedEntityData.defineId(
            Espiritin.class, net.minecraft.network.syncher.EntityDataSerializers.STRING);

    public Espiritin(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setNoGravity(true);
        // flota pegado a su dueño: que no le estorbe para poner bloques donde él está
        this.blocksBuilding = false;
        if (!level.isClientSide()) {
            Plat.invulnerable(this);
        }
    }

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {
    //$$     super.defineSynchedData(b);
    //$$     b.define(MONTURAS, 0);
    //$$     b.define(DUENO, "");
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(MONTURAS, 0);
        this.entityData.define(DUENO, "");
    }
    //#endif

    public int monturas() {
        return entityData.get(MONTURAS);
    }

    /** ¿Lleva esa montura? 0 = la de su dueño, 1 = la de un amigo. */
    public boolean montura(int i) {
        return (monturas() & (1 << i)) != 0;
    }

    /** (Servidor) Las monturas que lleva ahora; quien se quede sin la suya se baja. */
    public void monturas(int m) {
        entityData.set(MONTURAS, m);
        if (!level().isClientSide()) {
            for (Entity e : new java.util.ArrayList<>(getPassengers())) {
                if (!montura(esDueno(e) ? 0 : 1)) {
                    e.stopRiding();
                }
            }
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    public Elemento elemento() {
        return Elemento.values()[Mth.clamp(variant() / Elemento.FORMAS, 0, Elemento.values().length - 1)];
    }

    /** 0 cría, 1 evolucionado, 2 forma final. */
    public int forma() {
        return Math.floorMod(variant(), Elemento.FORMAS);
    }

    public boolean evolucionado() {
        return forma() >= 1;
    }

    /** ¿Ya está en su forma final? */
    public boolean mayor() {
        return forma() >= 2;
    }

    public void dueno(UUID u) {
        this.dueno = u;
        entityData.set(DUENO, u == null ? "" : u.toString());
    }

    /** ¿Es su dueño? (sirve también en el juego de cada jugador, donde el dueño llega por los datos sincronizados) */
    public boolean esDueno(Entity e) {
        return e != null && (dueno != null ? e.getUUID().equals(dueno) : e.getUUID().toString().equals(entityData.get(DUENO)));
    }

    public UUID dueno() {
        return dueno;
    }

    /** ¿Está a media evolución? */
    public boolean evolucionando() {
        return evoEn >= 0;
    }

    /**
     * (Servidor) Empieza a evolucionar (5 s y medio): sube, se hace bolita y se envuelve en luces que llegan de todos lados; late
     * cada vez más fuerte y más rápido, la tierra tiembla, y al final estalla en luz y sale con su cuerpo nuevo.
     */
    public void evolucionar() {
        if (evoEn < 0 && !mayor()) {
            alHombro();
            evoEn = EVO;
            playAction("evolucionar");
            Combate.sonido(level(), position(), "minecraft:block.beacon.activate", 1F, 0.8F);
        }
    }

    /** (Servidor) Nace de la maceta de esa posición: primero, escondido en el capullo, la maceta se carga de luz; luego se abre. */
    public void nacimiento(net.minecraft.core.BlockPos pos) {
        maceta = pos;
        nacerEn = NACE;
        quedarse(NACE + 10);
        playAction("nacer");
        Combate.sonido(level(), position(), "minecraft:block.beacon.activate", 0.9F, 1.3F);
    }

    /** ¿Está naciendo todavía? */
    public boolean naciendo() {
        return nacerEn >= 0;
    }

    private void naciendo(ServerPlayer d) {
        int t = NACE - nacerEn;
        Vec3 c = position().add(0, 0.15, 0);
        net.minecraft.server.level.ServerLevel sl = (net.minecraft.server.level.ServerLevel) level();
        String id = Spiritlings.MODID + ":";
        if (t < ABRE) {
            // la maceta se carga: luces que llegan de todos lados, cada vez más seguido, y un tintineo que sube de tono
            if (t % (t < 20 ? 5 : 3) == 0) {
                Efectos.lanzar(sl, id + "carga_" + elemento().id, c);
            }
            if (t % 6 == 0) {
                Combate.sonido(sl, c, "minecraft:block.amethyst_block.chime", 0.9F, 0.6F + t * 0.035F);
                Luces.punto(sl, c, Math.min(15, 4 + t / 3), 8);
            }
            if (t == 14) {
                Efectos.lanzar(sl, id + "pulso_" + elemento().id, c);
            }
            if (t == 26) {
                Efectos.lanzar(sl, id + "pulso_" + elemento().id, c);
                Fx.shakeNear(this, 10, 0.12F, 8);
            }
        } else if (t == ABRE) {
            // ¡se abre! la maceta queda vacía y él sale disparado entre la luz
            if (maceta != null) {
                net.minecraft.world.level.block.state.BlockState st = sl.getBlockState(maceta);
                if (st.getBlock() instanceof com.spiritlings.bloque.MacetaBlock) {
                    sl.setBlock(maceta, st.setValue(com.spiritlings.bloque.MacetaBlock.ETAPA, 0).setValue(com.spiritlings.bloque.MacetaBlock.ELEMENTO, 0)
                            .setValue(com.spiritlings.bloque.MacetaBlock.SED, false), 3);
                }
                com.spiritlings.bloque.MacetaBlock.ABRIENDO.remove(maceta);
            }
            Espiritus.anunciarNacimiento(d, elemento(), c);
            Fx.shakeNear(this, 12, 0.35F, 12);
        } else if (t == ABRE + 22) {
            // ya fuera, se estira, abre la boca y suelta su primer grito
            Espiritus.voz(this, 1.3F);
        }
        if (--nacerEn < 0) {
            maceta = null;
            alFrente(120);
        }
    }

    @Override
    public void aiStep() {
        if (grande != mayor()) {
            grande = mayor();
            refreshDimensions();
        }
        // vuela: ni él ni quien lo monta van juntando caída (si no, al tocar el suelo les dolería todo lo que bajaron)
        resetFallDistance();
        for (Entity e : getPassengers()) {
            e.resetFallDistance();
        }
        if (level().isClientSide()) {
            super.aiStep();
            if (!isInvisible()) {
                aura.accept(this);
            }
            return;
        }
        ServerPlayer d = dueno != null && !showcasing() && level().getPlayerByUUID(dueno) instanceof ServerPlayer sp ? sp : null;
        if (showcasing() || isNoAi()) {
            super.aiStep();
            return;
        }
        if (hogar != null) {
            reposar();
            return;
        }
        if (d == null || !d.isAlive() || !Espiritus.es(d, this)) {
            // sin dueño a la vista (salió del mundo, cambió de dimensión, o este es uno viejo que quedó guardado): se va
            discard();
            return;
        }
        vida++;
        if (getControllingPassenger() != null) {
            // lo va montando su dueño: lo mueve él (desde su propio juego); aquí solo no atraviesa paredes y no se cae
            // (si solo lleva a un amigo, sigue a su dueño como siempre, con el amigo encima)
            this.noPhysics = false;
            setNoGravity(true);
            esperando = false;
            frente = 0;
            antes = d.position();
            super.aiStep();
            return;
        }
        // lo que su dueño avanzó en este tick (en el servidor la velocidad de un jugador no dice nada: se mide por su posición)
        if (antes == null) {
            rumbo = d.getYRot();
        }
        paso = antes == null ? Vec3.ZERO : d.position().subtract(antes);
        antes = d.position();
        boolean quieto = paso.horizontalDistanceSqr() < 0.0004 && distanceToSqr(d) < 100;
        quietud = quieto ? quietud + 1 : 0;
        if (paso.horizontalDistanceSqr() > 0.0004 && paso.lengthSqr() < 1) {
            // hacia donde camina, suavecito (girar la cámara no lo mueve; un salto de lugar, como una perla de ender, tampoco)
            rumbo = Mth.rotLerp(0.15F, rumbo, (float) (Mth.atan2(-paso.x, paso.z) * 180 / Math.PI));
        }
        //#if MC >= 26.3
        //$$ float golpe = d.getSwingAnimation(1F);
        //#else
        float golpe = d.getAttackAnim(1F);
        //#endif
        picando = golpe > 0 ? 50 : Math.max(0, picando - 1);
        // si su dueño se queda un rato quieto (5 s, sin picar ni pelear), se va despacito a ponerse delante de él, mirándolo
        boolean esperar = estado == HOMBRO && frente <= 0 && pausa <= 0 && evoEn < 0 && quietud > 100 && picando <= 0;
        if (esperar && (!esperando || Math.abs(Mth.wrapDegrees(d.getYHeadRot() - esperaYaw)) > 75)) {
            // recién se detuvo, o se volteó a otro lado: su lugar es delante de donde mira ahora
            esperaYaw = d.getYHeadRot();
        }
        esperando = esperar;
        if (nacerEn >= 0) {
            naciendo(d);
        }
        if (evoEn < 0 && nacerEn < 0) {
            decidir(d);
        }
        seguir(d);
        super.aiStep();
        // de frente a donde mira su dueño; si el dueño está quieto (y va al hombro), lo mira a él
        boolean loMira = estado == HOMBRO && (esperando || frente > 0 || pausa > 0);
        float hacia = loMira ? (float) (Mth.atan2(d.getZ() - getZ(), d.getX() - getX()) * 180 / Math.PI) - 90F : rumbo;
        float giro = Mth.rotLerp(0.25F, getYRot(), hacia);
        setYRot(giro);
        setYHeadRot(giro);
        setYBodyRot(giro);
        setXRot(0);
        if (evoEn >= 0) {
            evolucion(d);
        } else if (--gesto <= 0) {
            gesto = 160 + getRandom().nextInt(260);
            if (quieto && estado == HOMBRO) {
                // un gesto de vez en cuando: se estira y bosteza, se sacude, ladea la cabeza, menea la cola, saluda o brinca
                String g = GESTOS[getRandom().nextInt(GESTOS.length)];
                playAction(g);
                if (g.equals("saludar") || g.equals("happy") || g.equals("colita")) {
                    Espiritus.voz(this, 1F);
                }
            }
        }
        if (mimo > 0) {
            mimo--;
        }
        if (vida % 20 == 0 && hasCustomName()) {
            // si le pusieron nombre con una etiqueta, se guarda con su dueño
            String n = getCustomName().getString();
            if (!n.equals(Espiritus.nombre(d, elemento()).getString())) {
                Espiritus.nombrar(d, elemento(), n);
            }
        }
    }

    /** (Servidor) Desde ahora descansa en ese farol, en ese lugar de la ronda. */
    public void descansar(net.minecraft.core.BlockPos farol, int lugar, int de) {
        this.hogar = farol;
        this.lugar = lugar;
        this.de = Math.max(1, de);
    }

    public boolean descansando() {
        return hogar != null;
    }

    /**
     * Descansando en el farol: de día dan vueltas despacio a su alrededor, subiendo y bajando; de noche se acurrucan pegaditos a su
     * luz y duermen.
     */
    private void reposar() {
        if (!Espiritus.descansa(this)) {
            discard();
            return;
        }
        vida++;
        if (com.spiritlings.bloque.NidoBlock.esCentro(level(), hogar)) {
            enElNido();
            return;
        }
        this.noPhysics = true;
        long hora = Plat.dayTime(level()) % 24000L;
        boolean noche = hora > 13000 && hora < 23000;
        double a = lugar * Math.PI * 2 / de + (noche ? 0 : vida * 0.012);
        // (los grandes necesitan más sitio alrededor del farol)
        double r = (noche ? 1.25 + de * 0.12 : 1.9) + (forma() == 2 ? 2.4 : forma() * 0.55), alto = noche ? -0.35 : 0.7 + Math.sin(vida * 0.05 + lugar * 1.7) * 0.3;
        Vec3 c = Vec3.atCenterOf(hogar);
        Vec3 falta = c.add(Math.cos(a) * r, alto, Math.sin(a) * r).subtract(position());
        Vec3 v = falta.scale(0.15);
        if (v.length() > 0.5) {
            v = v.normalize().scale(0.5);
        }
        setDeltaMovement(falta.length() < 0.02 ? Vec3.ZERO : v);
        super.aiStep();
        // de día miran hacia donde van (la ronda); de noche, al farol
        float hacia = noche ? (float) (Mth.atan2(c.z - getZ(), c.x - getX()) * 180 / Math.PI) - 90F : (float) (a * 180 / Math.PI);
        float giro = Mth.rotLerp(0.2F, getYRot(), hacia);
        setYRot(giro);
        setYHeadRot(giro);
        setYBodyRot(giro);
        setXRot(0);
        if (noche != dormido) {
            dormido = noche;
            if (noche) {
                playAction("dormir", 1000000);
            } else {
                playAction("happy");
            }
        } else if (!noche && --gesto <= 0) {
            gesto = 200 + getRandom().nextInt(400);
            if (getRandom().nextInt(4) == 0) {
                playAction("bailar", 60);
            } else {
                playAction(GESTOS[getRandom().nextInt(GESTOS.length)]);
            }
            Espiritus.voz(this, 1F);
        }
    }

    /** En el nido: si camina ahora (o se detuvo un rato), cuánto le falta para cambiar, y por dónde de la vuelta va. */
    private boolean anda;
    private int ratoNido;
    private double vuelta = Double.NaN;

    /**
     * Descansando en su nido: de día pasean caminando a su alrededor (a ratos se detienen, miran, hacen un gesto y siguen); de noche
     * los chiquitos duermen acurrucados en el cojín y los grandes, echados alrededor, con la cabeza hacia el nido.
     */
    private void enElNido() {
        this.noPhysics = true;
        long hora = Plat.dayTime(level()) % 24000L;
        boolean noche = hora > 13000 && hora < 23000;
        Vec3 c = Vec3.atBottomCenterOf(hogar);
        boolean grande = forma() == 2;
        if (Double.isNaN(vuelta)) {
            vuelta = lugar * Math.PI * 2 / de;
        }
        Vec3 meta;
        float hacia;
        if (noche) {
            double a = lugar * Math.PI * 2 / de;
            if (grande) {
                double r = 3.1;
                meta = new Vec3(c.x + Math.cos(a) * r, 0, c.z + Math.sin(a) * r);
                meta = new Vec3(meta.x, suelo(meta.x, meta.z), meta.z);
            } else {
                double r = de <= 1 ? 0 : 0.75;
                meta = new Vec3(c.x + Math.cos(a) * r, c.y + 5 / 16.0, c.z + Math.sin(a) * r);
            }
            hacia = (float) (Mth.atan2(c.z - meta.z, c.x - meta.x) * 180 / Math.PI) - 90F;
            anda = false;
        } else {
            if (--ratoNido <= 0) {
                anda = !anda;
                ratoNido = anda ? 140 + getRandom().nextInt(220) : 50 + getRandom().nextInt(110);
                if (!anda && getRandom().nextInt(3) > 0) {
                    playAction(getRandom().nextInt(4) == 0 ? "bailar" : GESTOS[getRandom().nextInt(GESTOS.length)]);
                    Espiritus.voz(this, 1F);
                }
            }
            double r = grande ? 4.6 : 2.4 + forma() * 0.4, rapidez = grande ? 0.075 : 0.05;
            if (anda) {
                vuelta += rapidez / r;
            }
            meta = new Vec3(c.x + Math.cos(vuelta) * r, 0, c.z + Math.sin(vuelta) * r);
            meta = new Vec3(meta.x, suelo(meta.x, meta.z), meta.z);
            // caminando miran hacia donde van; parados, al nido
            hacia = anda ? (float) (vuelta * 180 / Math.PI)
                    : (float) (Mth.atan2(c.z - getZ(), c.x - getX()) * 180 / Math.PI) - 90F;
        }
        Vec3 falta = meta.subtract(position());
        Vec3 v = falta.scale(0.2);
        double tope = falta.length() > 3 ? 0.4 : grande ? 0.09 : 0.065;
        if (v.length() > tope) {
            v = v.normalize().scale(tope);
        }
        setDeltaMovement(falta.length() < 0.01 ? Vec3.ZERO : v);
        super.aiStep();
        float giro = Mth.rotLerp(0.15F, getYRot(), hacia);
        setYRot(giro);
        setYHeadRot(giro);
        setYBodyRot(giro);
        setXRot(0);
        if (noche != dormido) {
            dormido = noche;
            if (noche) {
                playAction("dormir", 1000000);
            } else {
                playAction("estirar");
            }
        }
    }

    /** La altura del suelo en ese lugar (cerca de la altura del nido): para que caminen pisando, no flotando. */
    private double suelo(double x, double z) {
        int bx = Mth.floor(x), bz = Mth.floor(z), y0 = hogar.getY();
        for (int dy = 1; dy >= -3; dy--) {
            net.minecraft.core.BlockPos q = new net.minecraft.core.BlockPos(bx, y0 + dy, bz);
            var forma = level().getBlockState(q).getCollisionShape(level(), q);
            if (!forma.isEmpty()) {
                return q.getY() + forma.max(net.minecraft.core.Direction.Axis.Y);
            }
        }
        return y0;
    }

    /** Vuela hacia su lugar: junto al hombro derecho de su dueño, un poco atrás. Si quedó muy lejos, llega de un salto. */
    private void seguir(ServerPlayer d) {
        this.noPhysics = !isVehicle(); // con un amigo encima no atraviesa paredes (se ahogaría dentro)
        if (pausa > 0) {
            pausa--;
        }
        if (evoEn >= 0 || pausa > 0) {
            // evolucionando o recién nacido: se queda en su sitio (la subida la hace la animación)
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (frente > 0) {
            frente--;
        }
        // caminando va a un lado según hacia dónde camina su dueño (no según la cámara); esperando, delante de donde miraba al
        // detenerse; para enseñarse (truco, subir de nivel) delante de donde mira ahora
        float yaw = (esperando ? esperaYaw : frente > 0 ? d.getYHeadRot() : rumbo) * Mth.DEG_TO_RAD;
        // al hombro: a la derecha y un poco atrás; en la cabeza: encima; asustado: escondido detrás; dormido: sobre su dueño
        // (el bebé cabe junto al hombro; el joven va un poco más abajo y aparte; el adulto es grande: vuela a un lado y atrás)
        int edad = forma();
        double der = edad == 2 ? 3.2 : edad == 1 ? 1.0 : 0.8, atras = edad == 2 ? 2.2 : edad == 1 ? 0.45 : 0.35;
        double alto = (edad == 2 ? 0.35 : d.getBbHeight() * (edad == 1 ? 0.6 : 0.72)) + (d.isShiftKeyDown() ? -0.1 : 0), pegado = 0.22;
        if (estado == HOMBRO && (frente > 0 || esperando)) {
            // delante de su dueño, un poco abajo de la mira y a la derecha (no tapa lo que miras)
            der = edad == 2 ? 1.3 : 0.55;
            atras = edad == 2 ? (esperando ? -4.6 : -5.6) : edad == 1 ? -2.2 : -1.7;
            alto = edad == 2 ? -0.4 : d.getEyeHeight() - (edad == 1 ? 0.85 : 0.45);
            pegado = esperando ? 0.05 : 0.3;
        } else if (estado == CABEZA) {
            der = 0;
            atras = 0;
            alto = d.getBbHeight() + 0.02;
            pegado = 0.7;
        } else if (estado == ASUSTADO) {
            // escondido detrás (aunque ya sea un grandulón)
            der = 0;
            atras = edad == 2 ? 2.6 : edad == 1 ? 1.0 : 0.7;
            alto = edad == 0 ? d.getBbHeight() * 0.5 : 0.05;
            pegado = 0.4;
        } else if (estado == DUERME) {
            // el bebé duerme encima de su dueño; los grandes, echados a un lado de la cama
            der = edad == 0 ? 0.35 : edad == 1 ? 0.9 : 2.6;
            atras = 0;
            alto = edad == 0 ? d.getBbHeight() + 0.25 : 0.1;
        }
        Vec3 lugar = d.position().add(-Mth.cos(yaw) * der + Mth.sin(yaw) * atras, alto, -Mth.sin(yaw) * der - Mth.cos(yaw) * atras);
        if (estado == CABEZA && paso.lengthSqr() < 4) {
            // en la cabeza va pegado de verdad: se adelanta lo que su dueño avanza (lo que tarda en verse su movimiento)
            lugar = lugar.add(paso.scale(3));
            pegado = 1.0;
        }
        if (esperando) {
            // esperando no se queda tieso: flota de aquí para allá, muy poquito y despacio
            lugar = lugar.add(Math.sin(vida * 0.031) * 0.14, Math.sin(vida * 0.047) * 0.07, Math.cos(vida * 0.023) * 0.1);
        }
        Vec3 falta = lugar.subtract(position());
        double lejos = falta.length();
        if (lejos > 20) {
            teleportTo(lugar.x, lugar.y, lugar.z);
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        Vec3 v = falta.scale(pegado);
        if (estado != CABEZA && paso.lengthSqr() < 16) {
            // si su dueño sube o baja (salta, cae, lo atrapa Soplo), va con él: no se queda arriba en las caídas
            v = v.add(0, paso.y, 0);
        }
        // esperando va sin prisa (como 1 bloque por segundo); acompañándote, al paso que haga falta
        double tope = esperando ? 0.055 : Math.max(1.4, paso.length() + 0.8);
        if (v.length() > tope) {
            v = v.normalize().scale(tope);
        }
        setDeltaMovement(lejos < 0.03 ? Vec3.ZERO : v);
    }

    /** Qué le toca hacer ahora: dormir con su dueño, esconderse de un creeper, bailar si hay música, subirse a su cabeza o ir al hombro. */
    private void decidir(ServerPlayer d) {
        if (vida % 40 == 1) {
            musica = hayMusica(d);
        }
        if (vida % 20 == 3) {
            lluvia = level().isRainingAt(d.blockPosition().above());
        }
        if (vida % 5 == 0) {
            creeper = !level().getEntitiesOfClass(Mob.class, d.getBoundingBox().inflate(estado == ASUSTADO ? 7 : 5),
                    x -> x.isAlive() && EntityType.getKey(x.getType()).getPath().equals("creeper")).isEmpty();
        }
        int nuevo;
        if (d.isSleeping()) {
            nuevo = DUERME;
        } else if (creeper) {
            nuevo = ASUSTADO;
        } else if (lluvia && elemento() == Elemento.FUEGO && !evolucionado()) {
            // al de fuego, de cría, no le gusta mojarse: se resguarda detrás de su dueño
            nuevo = ASUSTADO;
        } else if (musica || lluvia && elemento() == Elemento.AGUA) {
            // con música bailan todos; y el de agua, también bajo la lluvia
            nuevo = BAILA;
        } else if (forma() == 0 && (estado == CABEZA ? !d.isSprinting() && !d.isSwimming() && !d.isFallFlying() && d.hurtTime == 0
                : quietud > 900 && !d.isShiftKeyDown())) {
            // (si lo dejas mucho rato delante de ti, se cansa y se sube a tu cabeza: 45 s)
            // solo de bebé cabe en la cabeza de su dueño
            nuevo = CABEZA;
        } else {
            nuevo = HOMBRO;
        }
        if (nuevo != estado) {
            cambiar(nuevo);
        }
    }

    /** ¿Suena un tocadiscos cerca de su dueño? */
    private boolean hayMusica(ServerPlayer d) {
        net.minecraft.core.BlockPos c = d.blockPosition();
        for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(c.offset(-5, -2, -5), c.offset(5, 3, 5))) {
            net.minecraft.world.level.block.state.BlockState st = level().getBlockState(pos);
            if (st.getBlock() instanceof net.minecraft.world.level.block.JukeboxBlock
                    && st.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HAS_RECORD)) {
                return true;
            }
        }
        return false;
    }

    private void cambiar(int nuevo) {
        int antes = estado;
        estado = nuevo;
        switch (nuevo) {
            case CABEZA -> {
                playAction("sentado", 1000000);
                if (dueno != null && level().getPlayerByUUID(dueno) instanceof ServerPlayer d) {
                    Espiritus.logro(d, "cabeza");
                }
            }
            case ASUSTADO -> {
                playAction("asustado", 1000000);
                Espiritus.voz(this, 1.5F);
            }
            case BAILA -> playAction("bailar", 1000000);
            case DUERME -> playAction("dormir", 1000000);
            default -> {
                // de vuelta al hombro: suelta lo que hacía (y si venía de un susto o de dormir, se alegra)
                if (antes == ASUSTADO || antes == DUERME) {
                    playAction("happy");
                } else {
                    playAction("idle", 2);
                }
            }
        }
    }

    /** ¿Está esperando a su dueño, delante de él (porque se quedó quieto un rato)? */
    public boolean esperando() {
        return esperando;
    }

    /** Qué está haciendo ({@link #HOMBRO}, {@link #CABEZA}, {@link #ASUSTADO}, {@link #BAILA}, {@link #DUERME}). */
    public int estado() {
        return estado;
    }

    /** (El truco y las caricias) Deja lo que hacía y vuelve al hombro. */
    public void alHombro() {
        if (estado != HOMBRO) {
            estado = HOMBRO;
            quietud = 0;
        }
    }

    /** (Tomas de video y pruebas) Vuelve al hombro ya mismo y se queda ahí: ni delante, ni quieto, ni de paseo. */
    public void calma() {
        alHombro();
        quietud = 0;
        frente = 0;
        pausa = 0;
        paseo = 1200;
    }

    /** Se queda donde está esos ticks (recién nacido, mientras dura su animación). */
    public void quedarse(int ticks) {
        pausa = ticks;
    }

    /** Se pone delante de su dueño esos ticks, para que lo vea (el truco, subir de nivel, llegar). */
    public void alFrente(int ticks) {
        frente = Math.max(frente, ticks);
    }

    private void evolucion(ServerPlayer d) {
        int t = EVO - evoEn;
        // donde va su cuerpo: la animación lo sube (hasta casi dos bloques) y ahí se hace bolita
        Vec3 c = position().add(0, 0.3 + Math.min(1.0, t / 30.0) * 1.3 * (forma() == 0 ? 0.6 : 1), 0);
        net.minecraft.server.level.ServerLevel sl = (net.minecraft.server.level.ServerLevel) level();
        String id = Spiritlings.MODID + ":";
        // dos espirales de luz que suben a su alrededor, cada vez más cerradas y más rápidas
        double a = t * (0.35 + t * 0.004), r = 1.5 - t * 0.011;
        for (int k = 0; k < 2; k++) {
            double b = a + k * Math.PI;
            Combate.particulas(sl, "spark", c.add(Math.cos(b) * r, -0.6 + (t % 30) * 0.05, Math.sin(b) * r), 1, 0, 0, 0, 0);
        }
        // luces de su elemento que llegan de lejos, más seguido conforme se acerca el final
        if (t % (t < 50 ? 6 : t < 85 ? 4 : 2) == 0) {
            Efectos.lanzar(sl, id + "carga_" + elemento().id, c);
        }
        // latidos: un anillo de luz, un tintineo más agudo cada vez y la luz que crece; los últimos, más juntos
        if (t == 20 || t == 45 || t == 65 || t == 80 || t == 92 || t == 101) {
            Efectos.lanzar(sl, id + "pulso_" + elemento().id, c, new Vec3(0, 1, 0), 0.8F + t / 110F);
            Combate.sonido(sl, c, "minecraft:block.amethyst_block.chime", 1.2F, 0.6F + t * 0.012F);
            Combate.sonido(sl, c, "minecraft:block.beacon.ambient", 0.8F, 0.7F + t * 0.008F);
            Luces.punto(sl, c, Math.min(15, 6 + t / 12), 25);
            if (t >= 80) {
                Fx.shakeNear(this, 12, 0.08F + (t - 80) * 0.006F, 8);
            }
        }
        if (t == 60) {
            Combate.sonido(sl, c, "minecraft:block.portal.trigger", 0.35F, 1.6F);
        }
        if (t == 96) {
            Combate.sonido(sl, c, "minecraft:block.respawn_anchor.charge", 1F, 1.2F);
        }
        if (--evoEn < 0) {
            Fx.shakeNear(this, 16, 0.5F, 14);
            setVariant(elemento().variante(forma() + 1));
            // sale del destello ya con su cuerpo nuevo: crece de golpe, abre las alas y «ruge» (de adulto, con voz de dragón)
            playAction("crecio");
            Combate.sonido(level(), position(), mayor() ? "minecraft:entity.ender_dragon.growl" : "minecraft:entity.fox.screech", mayor() ? 0.6F : 0.5F,
                    mayor() ? 1.5F : 1.7F);
            Espiritus.evoluciono(d, this);
            if (forma() < Espiritus.forma(d, elemento())) {
                // subió tanto de golpe que le toca evolucionar otra vez
                evolucionar();
            }
        }
    }

    // ---------------------------------------------------------------- montarlo y volar (solo de adulto)

    /** ¿Se puede montar? De adulto, ya grande, sin estar naciendo ni evolucionando. */
    public boolean montable() {
        return mayor() && evoEn < 0 && nacerEn < 0 && hogar == null && !showcasing();
    }

    /** Lo maneja su dueño (si va montado); un amigo solo va de pasajero. */
    @Override
    public net.minecraft.world.entity.LivingEntity getControllingPassenger() {
        for (Entity e : getPassengers()) {
            if (e instanceof Player p && esDueno(p)) {
                return p;
            }
        }
        return null;
    }

    /** Caben dos: su dueño adelante y un amigo atrás (cada uno con su montura). */
    @Override
    protected boolean canAddPassenger(Entity quien) {
        return getPassengers().size() < 2;
    }

    /** ¿Ya lleva a alguien que no es su dueño (en el asiento de atrás)? */
    public boolean llevaAmigo() {
        for (Entity e : getPassengers()) {
            if (!esDueno(e)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void positionRider(Entity jinete, Entity.MoveFunction mover) {
        // su dueño, en su montura justo detrás del cuello; un amigo, en la de atrás
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        boolean atras = !esDueno(jinete);
        double adelante = atras ? -0.45 : 0.25, alto = atras ? -0.05 : 0;
        mover.accept(jinete, getX() - Mth.sin(yaw) * adelante, getY() + ASIENTO - 0.35 + alto, getZ() + Mth.cos(yaw) * adelante);
    }

    @Override
    protected void removePassenger(Entity jinete) {
        super.removePassenger(jinete);
        // al bajarse no carga con lo que bajó volando
        jinete.resetFallDistance();
    }

    //#if MC >= 26.3
    //$$ @Override
    //$$ public net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
    //$$     return grande ? net.minecraft.world.entity.EntityDimensions.scalable(1.4F, 1.8F) : super.getDefaultDimensions(pose);
    //$$ }
    //#else
    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
        return grande ? net.minecraft.world.entity.EntityDimensions.scalable(1.4F, 1.8F) : super.getDimensions(pose);
    }
    //#endif

    @Override
    public void travel(Vec3 entrada) {
        if (!(getControllingPassenger() instanceof Player p)) {
            super.travel(entrada);
            return;
        }
        // vuela hacia donde mira su jinete: adelante (W) acelera, atrás (S) frena, a los lados se ladea; salto sube; correr, turbo
        float yaw = p.getYRot(), pitch = p.getXRot();
        setYRot(yaw);
        yRotO = yaw;
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        setXRot(0);
        double vel = turbo.getAsBoolean() ? 1.05 : 0.55;
        Vec3 mira = Vec3.directionFromRotation(pitch, yaw), lado = Vec3.directionFromRotation(0, yaw - 90F);
        double adelante = p.zza, ladeo = p.xxa;
        // (lado apunta a la izquierda del jinete, y A da ladeo positivo: A va a la izquierda y D a la derecha)
        Vec3 quiere = mira.scale(adelante > 0 ? adelante * vel : adelante * 0.22).add(lado.scale(ladeo * vel * 0.55));
        if (subir.getAsBoolean()) {
            quiere = quiere.add(0, 0.42, 0);
        }
        // acelera y frena suavecito (y, sin teclas, se queda flotando)
        Vec3 v = getDeltaMovement();
        v = v.add(quiere.subtract(v).scale(adelante == 0 && ladeo == 0 && !subir.getAsBoolean() ? 0.08 : 0.12));
        setDeltaMovement(v);
        resetFallDistance();
        p.resetFallDistance();
        move(net.minecraft.world.entity.MoverType.SELF, v);
        if (horizontalCollision || verticalCollision) {
            // choca con algo: pierde algo de impulso
            setDeltaMovement(getDeltaMovement().scale(0.6));
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer p && !showcasing()) {
            boolean mio = p.getUUID().equals(dueno);
            if (montable() && !p.isShiftKeyDown() && p.getMainHandItem().isEmpty() && !p.isPassenger() && !mio) {
                // un amigo: se sube atrás si tiene la segunda montura y está libre
                if (!montura(1) || llevaAmigo()) {
                    Plat.msg(p, Component.translatable("spiritlings.montar.amigo"), true);
                    playAction("saludar");
                    return Plat.ok(false);
                }
                p.startRiding(this);
                Combate.sonido(level(), position(), "minecraft:entity.horse.saddle", 0.8F, 1.2F);
                Espiritus.voz(this, 1F);
                return Plat.ok(false);
            }
            if (mio && montable() && !p.isShiftKeyDown() && p.getMainHandItem().isEmpty() && !p.isPassenger()) {
                // de adulto, con la mano vacía (sin agacharte): te subes a su lomo... si ya tiene su montura
                if (!montura(0)) {
                    Plat.msg(p, Component.translatable("spiritlings.montar.falta").withStyle(net.minecraft.ChatFormatting.GOLD), true);
                    playAction("curioso");
                    Espiritus.voz(this, 1.1F);
                    return Plat.ok(false);
                }
                alHombro();
                p.startRiding(this);
                Combate.sonido(level(), position(), "minecraft:entity.ender_dragon.flap", 0.8F, 1.3F);
                Espiritus.voz(this, 0.9F);
                Espiritus.logro(p, "jinete");
                return Plat.ok(false);
            }
            if (!p.getUUID().equals(dueno)) {
                playAction("saludar");
                Espiritus.voz(this, 1F);
            } else {
                tocar(p, hand);
            }
        }
        return Plat.ok(level().isClientSide());
    }

    /**
     * (Servidor) Su dueño le hace clic (agachado): con una golosina, se la come; con otro objeto, lo toma en su manita (y devuelve
     * el que llevaba); con la mano vacía, devuelve lo que lleve o, si no lleva nada, es una caricia.
     */
    public void tocar(ServerPlayer p, InteractionHand hand) {
        net.minecraft.world.item.ItemStack enMano = p.getItemInHand(hand), lleva = getMainHandItem().copy();
        if (hogar != null) {
            // uno que descansa en el farol: ahora me acompaña él
            Espiritus.elegir(p, elemento());
            return;
        }
        if (mayor() && enMano.isEmpty() && lleva.isEmpty() && evoEn < 0 && nacerEn < 0 && !hasPassenger(p)) {
            // de adulto, agachado y con la mano vacía: la ventana de sus monturas
            playAction("happy");
            MonturaMenu.abrir(p, this);
            return;
        }
        if (enMano.getItem() == ModRegistry.GOLOSINA.get()) {
            Espiritus.golosina(p, this, enMano);
        } else if (!enMano.isEmpty()) {
            net.minecraft.world.item.ItemStack uno = enMano.copy();
            uno.setCount(1);
            if (!p.isCreative()) {
                enMano.shrink(1);
            }
            Espiritus.objeto(p, this, uno);
            if (!lleva.isEmpty()) {
                Plat.give(p, lleva);
            }
            Espiritus.logro(p, "regalo");
            // se pone delante a enseñar lo que le dieron
            alHombro();
            alFrente(60);
            playAction("happy");
            Espiritus.voz(this, 1.1F);
            Combate.sonido(level(), position(), "minecraft:entity.item.pickup", 0.6F, 1.4F);
        } else if (!lleva.isEmpty()) {
            Espiritus.objeto(p, this, net.minecraft.world.item.ItemStack.EMPTY);
            Plat.give(p, lleva);
            playAction("saludar");
            Combate.sonido(level(), position(), "minecraft:entity.item.pickup", 0.6F, 1F);
        } else {
            // caricia: se pone contento; da un poquito de lazo, pero no más de una vez por minuto
            playAction("happy");
            Espiritus.voz(this, 1.15F);
            Combate.particulas(level(), "heart", position().add(0, 0.7, 0), 3, 0.25, 0.2, 0.25, 0.02);
            if (mimo <= 0) {
                mimo = 1200;
                Espiritus.lazo(p, 2);
            }
        }
    }

    @Override
    public boolean isPickable() {
        return !level().isClientSide() || tocable.test(this);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // No estorba: las flechas lo atraviesan, no se le puede pegar, los monstruos no lo buscan y no pisa placas ni cuerdas.
    // (Sin @Override a propósito: alguno de estos no existe con ese nombre en todas las versiones.)

    public boolean canBeHitByProjectile() {
        return false;
    }

    public boolean isAttackable() {
        return false;
    }

    public boolean canBeSeenAsEnemy() {
        return false;
    }

    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected void doPush(Entity e) {
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable(elemento().nombre());
    }

    @Override
    public void axAnimate(AnimHost h, float pt) {
        axActions(h, n -> "action");
        if (isVehicle()) {
            // montado: vuela batiendo las alas, o planea si va despacio
            float rapidez = (float) position().subtract(xo, yo, zo).length() * 20F;
            h.animator().play("base", h.clip(rapidez > 4F ? "volar" : "planear"), 0.35F, rapidez > 14F ? 1.35F : 1F, false);
            return;
        }
        axMove(h, 0.6F, 99F, 2.5F, 4.0F);
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        // montándolo en primera persona: su cuello y su cabeza quedarían justo delante de tus ojos; se ven sus alas y su lomo
        int cuello = h.geo().bone("cuello");
        if (cuello >= 0) {
            pose.hide(cuello, primeraPersona.test(this));
        }
        // sus monturas (solo las que lleva); con alguna puesta, las púas del lomo se esconden debajo
        int m = monturas();
        int b1 = h.geo().bone("montura"), b2 = h.geo().bone("montura2"), lomo = h.geo().bone("lomo_cuerpo");
        if (b1 >= 0) {
            pose.hide(b1, (m & 1) == 0);
        }
        if (b2 >= 0) {
            pose.hide(b2, (m & 2) == 0);
        }
        if (lomo >= 0 && b1 >= 0) {
            pose.hide(lomo, m != 0);
        }
    }

    @Override
    public void axInfo(com.axeliscore.ui.InfoCard card, boolean detail) {
        card.rareza(mayor() ? com.axeliscore.ui.Rareza.MITICO : evolucionado() ? com.axeliscore.ui.Rareza.EPICO : com.axeliscore.ui.Rareza.RARO).tag(Component.translatable(elemento().clave()));
        super.axInfo(card, detail);
    }
}
