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
import net.minecraft.world.entity.LivingEntity;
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
    public static final double ASIENTO = 2.22;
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
    /** (Sincronizado) El adulto va caminando por el suelo a tu lado (no volando). */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> CAMINA = net.minecraft.network.syncher.SynchedEntityData.defineId(
            Espiritin.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    /** Quién es su dueño (para el juego de cada jugador: quién lo maneja y en qué asiento va cada quien). */
    private static final net.minecraft.network.syncher.EntityDataAccessor<String> DUENO = net.minecraft.network.syncher.SynchedEntityData.defineId(
            Espiritin.class, net.minecraft.network.syncher.EntityDataSerializers.STRING);

    public Espiritin(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setNoGravity(true);
        // flota pegado a su dueño: que no le estorbe para poner bloques donde él está
        this.blocksBuilding = false;
        // (tiene vida: pelea, recibe daño y, si se le acaba, se desmaya; nunca muere: ver recibir)
    }

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {
    //$$     super.defineSynchedData(b);
    //$$     b.define(MONTURAS, 0);
    //$$     b.define(CAMINA, false);
    //$$     b.define(DUENO, "");
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(MONTURAS, 0);
        this.entityData.define(CAMINA, false);
        this.entityData.define(DUENO, "");
    }
    //#endif

    public boolean camina() {
        return entityData.get(CAMINA);
    }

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

    /**
     * (Servidor) Lo guardan antes de terminar de nacer (sacaste a otro, te fuiste, cambiaste de mundo): la maceta se vacía ya (si no, se
     * quedaba cerrada para siempre y parecía que se había perdido; él ya está en tu lista).
     */
    public void vaciarMaceta() {
        if (maceta != null && level() instanceof net.minecraft.server.level.ServerLevel sl) {
            net.minecraft.world.level.block.state.BlockState st = sl.getBlockState(maceta);
            if (st.getBlock() instanceof com.spiritlings.bloque.MacetaBlock && st.getValue(com.spiritlings.bloque.MacetaBlock.ETAPA) == 4) {
                sl.setBlock(maceta, st.setValue(com.spiritlings.bloque.MacetaBlock.ETAPA, 0).setValue(com.spiritlings.bloque.MacetaBlock.ELEMENTO, 0)
                        .setValue(com.spiritlings.bloque.MacetaBlock.SED, false), 3);
            }
            com.spiritlings.bloque.MacetaBlock.ABRIENDO.remove(maceta);
            maceta = null;
        }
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
        if (desmayoT >= 0) {
            desmayandose();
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
            vueloServidor();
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
        boolean peleando = evoEn < 0 && nacerEn < 0 && pelear(d);
        if (evoEn < 0 && nacerEn < 0 && !peleando) {
            decidir(d);
        }
        if (peleando) {
            if (estado != HOMBRO) {
                cambiar(HOMBRO);
            }
            esperando = false;
        } else if (orden == QUIETO && evoEn < 0 && nacerEn < 0) {
            enSuLugar(d, false);
        } else if (orden == PASEAR && evoEn < 0 && nacerEn < 0) {
            enSuLugar(d, true);
        } else {
            seguir(d);
        }
        // si su dueño lleva mucho rato quieto (30 s), el grande y el mediano se echan en el suelo delante de él a esperarlo
        // (la cría se echa un ratito antes de subirse a tu cabeza)
        boolean echarse = !peleando && orden == SIGUE && estado == HOMBRO && esperando && evoEn < 0 && nacerEn < 0
                && (forma() >= 1 ? quietud > 600 : quietud > 380 && quietud < 880);
        if (echarse || orden == QUIETO && quietoT > 200 && !peleando) {
            double piso = suelo(getX(), getZ(), Mth.floor(getY()));
            Vec3 v = getDeltaMovement();
            setDeltaMovement(v.x, (piso - getY()) * 0.15, v.z);
            if (!echado) {
                echado = true;
                playAction("echado", 1000000);
                Espiritus.voz(this, 0.85F);
            }
        } else if (echado) {
            echado = false;
            if (estado == HOMBRO) {
                playAction(peleando ? "lanzar" : "estirar");
            }
        }
        super.aiStep();
        // de frente a donde mira su dueño; si el dueño está quieto (y va al hombro), lo mira a él; peleando, a su blanco
        boolean loMira = estado == HOMBRO && (esperando || frente > 0 || pausa > 0);
        float hacia = peleando && objetivo != null ? (float) (Mth.atan2(objetivo.getZ() - getZ(), objetivo.getX() - getX()) * 180 / Math.PI) - 90F
                : orden != SIGUE && paseoMira != null ? paseoMira
                : !Float.isNaN(caminaHacia) ? caminaHacia
                : loMira ? (float) (Mth.atan2(d.getZ() - getZ(), d.getX() - getX()) * 180 / Math.PI) - 90F : rumbo;
        float giro = Mth.rotLerp(Float.isNaN(caminaHacia) ? 0.25F : 0.15F, getYRot(), hacia);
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
        if (objetivo == null && vida % 60 == 0 && getHealth() < getMaxHealth()) {
            // fuera de pelea se va curando solo (el de agua, el triple)
            heal(getMaxHealth() * (elemento() == Elemento.AGUA ? 0.03F : 0.01F));
        }
        if (vida % 20 == 0 && hasCustomName()) {
            // si le pusieron nombre con una etiqueta, se guarda con su dueño
            String n = getCustomName().getString();
            if (!n.equals(Espiritus.nombre(d, ident()).getString())) {
                Espiritus.nombrar(d, ident(), n);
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
        if (level().getBlockState(hogar).getBlock() instanceof com.spiritlings.bloque.CamaBlock) {
            enSuCama();
            return;
        }
        this.noPhysics = true;
        long hora = Espiritus.hora(level());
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

    // ================================================================ quién es, sus órdenes, su vida y sus peleas

    /** (Cliente) Cuánto se inclina (de lado) y cabecea al volar montado, suavizado. */
    private float inclina, cabecea, inclinaO, cabeceaO;
    private long poseTick = -1;
    /**
     * (Cliente) Cómo se mueve su silla en este cuadro, para que el jinete se mueva con ella (lo usa JineteCliente): cuánto cabecea
     * (grados, + nariz abajo), cuánto se ladea (grados, + hacia su derecha), cuánto sube y cuánto se corre hacia adelante (bloques).
     */
    public float jineteCabecea, jineteInclina;
    public double jineteSube, jineteAdelante;

    /** Su id entre los espiritines de su dueño ("fuego", "fuego2"...). */
    private String ident;
    /** Las órdenes de la flauta: seguirte, quedarse quieto donde está o pasear por ahí. */
    public static final int SIGUE = 0, QUIETO = 1, PASEAR = 2;
    /** Su actitud: pacífico (nunca pelea solo), defensivo (te defiende y pelea contigo) o agresivo (ataca a los monstruos que vea). */
    public static final int PACIFICO = 0, DEFENSIVO = 1, AGRESIVO = 2;
    private int orden = SIGUE, actitud = DEFENSIVO, quietoT;
    private boolean echado;
    private Vec3 ancla, paseoMeta;
    private Float paseoMira;
    private int paseoRato;
    /** Con quién pelea, desde cuándo, cuándo le pegó por última vez y si se lo mandaste con la flauta. */
    private LivingEntity objetivo;
    private int peleaDesde, ultimoGolpe, retirada, cargando = -1, cargaK;
    private boolean mandado;
    private final int[] recarga = new int[4];
    /** (Montado) cuándo puede volver a lanzar su aliento libre. */
    int alientoListo;

    /** Cuánto le falta a la habilidad k para estar lista (0 = lista). */
    public int recargaDe(int k) {
        return recarga[k];
    }

    /** Empieza a recargar la habilidad k (como en la pelea: su velocidad la acorta). */
    public void recargar(int k) {
        recarga[k] = Math.round(Habilidades.recarga(k, forma()) / elemento().velocidad);
    }
    /** (Pruebas) Escribe en el registro cómo va la pelea. */
    public static boolean depurar;
    /** Ticks desde que se desmayó (-1 = está bien). */
    private int desmayoT = -1;

    public void ident(String id) {
        this.ident = id;
    }

    public String ident() {
        return ident != null ? ident : elemento().id;
    }

    public int orden() {
        return orden;
    }

    public int actitud() {
        return actitud;
    }

    public net.minecraft.core.BlockPos hogar() {
        return hogar;
    }

    public LivingEntity objetivo() {
        return objetivo;
    }

    /** (Servidor) Sus órdenes guardadas: qué hace y dónde (para quieto y pasear). */
    public void ordenes(int orden, int actitud, Vec3 ancla) {
        this.orden = orden;
        this.quietoT = 0;
        this.actitud = actitud;
        this.ancla = ancla;
        if (orden == SIGUE) {
            paseoMira = null;
        }
        if (actitud == PACIFICO && !mandado) {
            objetivo = null;
        }
    }

    /** (Flauta) ¡Ataca a ese! (aunque sea pacífico). */
    public void atacar(LivingEntity t) {
        objetivo = t;
        mandado = true;
        peleaDesde = tickCount;
        ultimoGolpe = tickCount;
        retirada = 0;
        if (estado != HOMBRO) {
            cambiar(HOMBRO);
        }
    }

    /** ¿Está desmayado (cayendo)? */
    public boolean desmayado() {
        return desmayoT >= 0;
    }

    // ---------------------------------------------------------------- vida

    /** Su vida máxima según su forma y su nivel; y le pone la vida que traía (0 o menos = llena). */
    public void salud(float v) {
        int nivel = 1;
        if (dueno != null && level().getPlayerByUUID(dueno) instanceof ServerPlayer d) {
            nivel = Espiritus.nivel(d, ident());
        }
        float max = Espiritus.vidaMax(elemento(), forma(), nivel);
        var a = getAttribute(Attributes.MAX_HEALTH);
        if (a != null) {
            a.setBaseValue(max);
        }
        setHealth(v <= 0 ? max : Math.min(v, max));
    }

    /** ¿Ese golpe le cuenta? Nada del entorno (caídas, paredes, ahogarse...), ni de su dueño o de otros espiritines; y mientras nace,
     * evoluciona, descansa o ya se desmayó, nada. */
    private boolean cuenta(net.minecraft.world.damagesource.DamageSource src) {
        if (level().isClientSide() || desmayoT >= 0 || nacerEn >= 0 || evoEn >= 0 || hogar != null || showcasing()) {
            return false;
        }
        if (src.is(net.minecraft.tags.DamageTypeTags.IS_FALL) || src.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING)
                || src.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || src.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING)
                || src.is(net.minecraft.world.damagesource.DamageTypes.CACTUS) || src.is(net.minecraft.world.damagesource.DamageTypes.SWEET_BERRY_BUSH)
                || src.is(net.minecraft.world.damagesource.DamageTypes.FLY_INTO_WALL)) {
            return false;
        }
        if (src.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) && elemento() == Elemento.FUEGO
                || src.is(net.minecraft.tags.DamageTypeTags.IS_FREEZING) && elemento() == Elemento.AIRE) {
            return false;
        }
        Entity quien = src.getEntity();
        return quien == null || !(esDueno(quien) || quien instanceof Espiritin || quien instanceof net.minecraft.world.entity.OwnableEntity o
                && o.getOwner() != null && esDueno(o.getOwner()));
    }

    /** Antes del golpe: si lo mataría, se queda con media vida para desmayarse en vez de morir. */
    private float ajustar(net.minecraft.world.damagesource.DamageSource src, float cuanto) {
        if (src.is(net.minecraft.world.damagesource.DamageTypes.GENERIC_KILL)) {
            return cuanto;
        }
        // su defensa (la de tierra recibe tres cuartos del golpe; la de aire, un poco más)
        cuanto /= elemento().defensa;
        return Math.min(cuanto, Math.max(0F, getHealth() - 0.5F));
    }

    /** Después del golpe: se defiende (si no es pacífico) y, si ya no puede más, se desmaya. */
    private void despuesDelGolpe(net.minecraft.world.damagesource.DamageSource src) {
        Entity quien = src.getEntity();
        if (quien instanceof LivingEntity le && le.isAlive() && actitud != PACIFICO && objetivo == null
                && Habilidades.puedeDanar(this, le, le)) {
            atacarSolo(le);
        }
        if (getHealth() <= 1F) {
            desmayar();
        } else if (getRandom().nextInt(2) == 0) {
            playAction("herido");
        }
    }

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public boolean hurtServer(net.minecraft.server.level.ServerLevel sl, net.minecraft.world.damagesource.DamageSource src, float cuanto) {
    //$$     if (!cuenta(src)) {
    //$$         return false;
    //$$     }
    //$$     boolean si = super.hurtServer(sl, src, ajustar(src, cuanto));
    //$$     if (si) {
    //$$         despuesDelGolpe(src);
    //$$     }
    //$$     return si;
    //$$ }
    //#else
    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource src, float cuanto) {
        if (!cuenta(src)) {
            return false;
        }
        boolean si = super.hurt(src, ajustar(src, cuanto));
        if (si) {
            despuesDelGolpe(src);
        }
        return si;
    }
    //#endif

    /** Se le acabó la vida: se tambalea, cae de lado y (2 s y medio después) se va a su cama a recuperarse. */
    private void desmayar() {
        if (desmayoT >= 0) {
            return;
        }
        desmayoT = 0;
        objetivo = null;
        ejectPassengers();
        playAction("desmayo", 1000000);
        Efectos.lanzar((net.minecraft.server.level.ServerLevel) level(), Spiritlings.MODID + ":desmayo_" + elemento().id, position().add(0, 0.5, 0));
        Combate.sonido(level(), position(), Spiritlings.MODID + ":voz", 0.9F, 0.55F);
        Combate.sonido(level(), position(), "minecraft:entity.player.hurt", 0.5F, 1.6F);
        if (dueno != null && level().getPlayerByUUID(dueno) instanceof ServerPlayer d) {
            Espiritus.desmayo(d, this);
        }
    }

    private void desmayandose() {
        desmayoT++;
        this.noPhysics = false;
        setNoGravity(false);
        setDeltaMovement(getDeltaMovement().multiply(0.6, 1, 0.6));
        super.aiStep();
        if (desmayoT == 50) {
            Efectos.lanzar((net.minecraft.server.level.ServerLevel) level(), Spiritlings.MODID + ":guardar", position().add(0, 0.3, 0));
            discard();
        }
    }

    // ---------------------------------------------------------------- pelear

    /** Se pone a pelear con ese (por su cuenta: lo atacaron, a ti o a él). */
    private void atacarSolo(LivingEntity t) {
        objetivo = t;
        mandado = false;
        peleaDesde = tickCount;
        ultimoGolpe = tickCount;
    }

    /** (Habilidades avisa) Derrotó a su blanco: se pone contento. */
    void ganoPelea() {
        objetivo = null;
        mandado = false;
        Espiritus.voz(this, 1.2F);
        if (forma() == 0 || isVehicle() || !(level() instanceof net.minecraft.server.level.ServerLevel sl)) {
            playAction("happy");
            return;
        }
        // ya crecido: ruge de victoria (se yergue, abre las alas y ruge al cielo) y suelta un pulso de su elemento
        playAction("rugido");
        ganados++;
        Combate.sonido(sl, position(), forma() == 2 ? "minecraft:entity.ender_dragon.growl" : "minecraft:entity.ravager.roar",
                forma() == 2 ? 0.45F : 0.35F, forma() == 2 ? 1.35F : 1.7F);
        Efectos.lanzar(sl, Spiritlings.MODID + ":pulso_" + elemento().id, position().add(0, getBbHeight() * 0.6, 0));
        if (forma() == 2) {
            Fx.shakeNear(this, 8, 0.2F, 10);
        }
    }

    /** (Pruebas) Cuántas veces rugió de victoria. */
    public static int ganados;

    /** ¿Ese sigue siendo un buen blanco? (vivo, aquí, no muy lejos de ti o de su lugar, y que no lleve mucho sin poder pegarle) */
    private boolean sigueValiendo(ServerPlayer d, LivingEntity t) {
        if (t == null || !t.isAlive() || t.isRemoved() || t.level() != level() || !Habilidades.puedeDanar(this, t, t)) {
            return false;
        }
        if (t instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator())) {
            return false;
        }
        Vec3 base = orden == SIGUE || ancla == null ? d.position() : ancla;
        if (t.distanceToSqr(base) > (orden == SIGUE ? 26 * 26 : 14 * 14)) {
            return false; // se fue lejos: lo deja (no se aleja de ti persiguiéndolo)
        }
        // si lleva 12 s sin poder pegarle, o 25 s peleando con algo que no es un monstruo, lo deja en paz
        if (tickCount - ultimoGolpe > 240) {
            return false;
        }
        return mandado || t instanceof net.minecraft.world.entity.monster.Enemy || tickCount - peleaDesde < 500;
    }

    /** Busca con quién pelear (cada medio segundo): quien te pega, a quien le pegas, quien le pega a él y, si es agresivo, monstruos cerca. */
    private LivingEntity buscar(ServerPlayer d) {
        if (actitud == PACIFICO) {
            return null;
        }
        java.util.List<LivingEntity> opciones = new java.util.ArrayList<>();
        if (d.getLastHurtByMob() != null && d.tickCount - d.getLastHurtByMobTimestamp() < 100) {
            opciones.add(d.getLastHurtByMob());
        }
        if (d.getLastHurtMob() != null && d.tickCount - d.getLastHurtMobTimestamp() < 100) {
            opciones.add(d.getLastHurtMob());
        }
        if (getLastHurtByMob() != null && tickCount - getLastHurtByMobTimestamp() < 100) {
            opciones.add(getLastHurtByMob());
        }
        for (LivingEntity t : opciones) {
            if (t != null && t != d && Habilidades.puedeDanar(this, t, t) && sigueValiendo(d, t)) {
                return t;
            }
        }
        if (actitud == AGRESIVO) {
            Vec3 base = orden == SIGUE || ancla == null ? d.position() : ancla;
            LivingEntity cerca = null;
            for (LivingEntity t : level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(base, base).inflate(16),
                    x -> x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive() && Habilidades.puedeDanar(this, x, x) && hasLineOfSight(x))) {
                if (cerca == null || t.distanceToSqr(this) < cerca.distanceToSqr(this)) {
                    cerca = t;
                }
            }
            return cerca;
        }
        return null;
    }

    /**
     * Pelea (si hay con quién). Se acerca volando y muerde (su básico) cuando lo tiene al alcance; cuando tiene lista una habilidad y
     * lo ve, se detiene, carga un momento y la suelta (la de más nivel que tenga lista). Entre golpes da vueltas alrededor de su
     * blanco. Con poca vida (menos de un cuarto) se retira a tu lado un rato (salvo que sea agresivo). A los creepers no se les
     * acerca: les pega de lejos. Devuelve true si está peleando.
     */
    private boolean pelear(ServerPlayer d) {
        for (int k = 0; k < recarga.length; k++) {
            if (recarga[k] > 0) {
                recarga[k]--;
            }
        }
        if (isVehicle() || estado == DUERME) {
            objetivo = null;
            return false;
        }
        if (retirada > 0) {
            retirada--;
            return false;
        }
        if (objetivo != null && !objetivo.isAlive() && objetivo.getLastHurtByMob() == this) {
            // ¡lo derrotó! (con su golpe, su habilidad o su proyectil)
            Habilidades.derroto(this, objetivo, d);
            ganoPelea();
        }
        if (objetivo != null && !sigueValiendo(d, objetivo)) {
            objetivo = null;
            mandado = false;
            cargando = -1;
        }
        if (objetivo == null && tickCount % 10 == 0) {
            LivingEntity t = buscar(d);
            if (t != null) {
                atacarSolo(t);
            }
        }
        if (objetivo == null) {
            cargando = -1;
            return false;
        }
        if (actitud != AGRESIVO && !mandado && getHealth() < getMaxHealth() * 0.25F) {
            // le queda poca vida: se retira a tu lado un rato
            retirada = 120;
            objetivo = null;
            Espiritus.voz(this, 1.6F);
            return false;
        }
        LivingEntity t = objetivo;
        int nivel = Espiritus.nivel(d, ident());
        Vec3 centro = t.position().add(0, t.getBbHeight() * 0.5, 0);
        double dist = Math.sqrt(distanceToSqr(centro));
        boolean veo = hasLineOfSight(t);
        boolean creeper = EntityType.getKey(t.getType()).getPath().equals("creeper");
        // cargando una habilidad: quieto, mirándolo; al final la suelta
        if (cargando >= 0) {
            setDeltaMovement(getDeltaMovement().scale(0.5));
            if (cargaK == 3 && cargando % 4 == 0) {
                // el más fuerte se carga a la vista: va juntando su elemento
                Efectos.lanzar((net.minecraft.server.level.ServerLevel) level(), Spiritlings.MODID + ":cargar_" + elemento().id,
                        position().add(0, getBbHeight() * 0.7, 0), Vec3.ZERO, 1F + cargando * 0.06F);
            }
            if (++cargando == Habilidades.carga(cargaK)) {
                if (veo) {
                    Habilidades.habilidad(this, t, cargaK, nivel, d);
                    ultimoGolpe = tickCount;
                }
                recarga[cargaK] = Math.round(Habilidades.recarga(cargaK, forma()) / elemento().velocidad);
                cargando = -1;
            }
            return true;
        }
        int sabe = Habilidades.sabe(nivel), k = 0;
        for (int i = sabe; i >= 1; i--) {
            if (recarga[i] <= 0) {
                k = i;
                break;
            }
        }
        if (k > 0 && veo && dist > 2.5 && dist < 16) {
            // a cargar la habilidad
            cargando = 0;
            cargaK = k;
            playAction("lanzar");
            Efectos.lanzar((net.minecraft.server.level.ServerLevel) level(), Spiritlings.MODID + ":cargar_" + elemento().id, position().add(0, getBbHeight() * 0.7, 0));
            Combate.sonido(level(), position(), "minecraft:block.beacon.power_select", 0.5F, 1.6F + elemento().ordinal() * 0.05F);
            setDeltaMovement(Vec3.ZERO);
            Habilidades.anunciar(this, k, d, t);
            return true;
        }
        double alcance = getBbWidth() * 0.5 + t.getBbWidth() * 0.5 + 0.9;
        // a dónde ir: al ataque si el básico está listo (a los creepers no), si no, dar vueltas alrededor a unos 3.5 bloques
        Vec3 meta;
        if (recarga[0] <= 0 && !creeper) {
            Vec3 hacia = position().subtract(centro);
            hacia = hacia.horizontalDistanceSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(hacia.x, 0, hacia.z).normalize();
            meta = centro.add(hacia.scale(alcance * 0.7)).add(0, -getBbHeight() * 0.3, 0);
        } else {
            double r = creeper ? 6 : 3.5 + forma() * 0.8, a = tickCount * 0.05 + ident().hashCode() % 7;
            meta = new Vec3(t.getX() + Math.cos(a) * r, t.getY() + t.getBbHeight() * 0.6 + 0.4, t.getZ() + Math.sin(a) * r);
        }
        Vec3 falta = meta.subtract(position());
        double vel = (0.32 + forma() * 0.06) * elemento().velocidad * (estado == CABEZA ? 0 : 1);
        Vec3 v = falta.length() > vel ? falta.normalize().scale(vel) : falta;
        setDeltaMovement(getDeltaMovement().scale(0.4).add(v.scale(0.6)));
        this.noPhysics = true;
        if (depurar && tickCount % 40 == 0) {
            Spiritlings.LOGGER.info("SP_PELEA {} dist={} alcance={} veo={} rec={},{},{},{} vida={}", EntityType.getKey(t.getType()).getPath(),
                    String.format("%.1f", dist), String.format("%.1f", alcance), veo, recarga[0], recarga[1], recarga[2], recarga[3], getHealth());
        }
        if (recarga[0] <= 0 && !creeper && dist <= alcance + 1.0 && veo) {
            Habilidades.basico(this, t, nivel, d);
            recarga[0] = Math.round(Habilidades.recarga(0, forma()) / elemento().velocidad);
            ultimoGolpe = tickCount;
        }
        return true;
    }

    // ---------------------------------------------------------------- quieto y pasear

    /**
     * Quieto: se queda flotando en su lugar (mirando alrededor de vez en cuando). Pasear: anda por ahí, cerca de su lugar (a unos 7
     * bloques), con ratos parado. Si te alejas mucho (más de 40 bloques), vuelve a seguirte.
     */
    private void enSuLugar(ServerPlayer d, boolean pasea) {
        this.noPhysics = true;
        if (ancla == null) {
            ancla = position();
        }
        if (d.distanceToSqr(ancla) > 40 * 40) {
            orden = SIGUE;
            Espiritus.ordenGuardada(d, this);
            Plat.msg(d, Component.translatable("spiritlings.orden.lejos", getName()), true);
            return;
        }
        if (estado != HOMBRO && estado != DUERME && estado != BAILA) {
            cambiar(HOMBRO);
        }
        Vec3 meta;
        if (pasea) {
            if (paseoMeta == null || --paseoRato <= 0) {
                if (paseoMeta == null || getRandom().nextInt(3) > 0) {
                    double a = getRandom().nextDouble() * Math.PI * 2, r = 2 + getRandom().nextDouble() * 5;
                    double x = ancla.x + Math.cos(a) * r, z = ancla.z + Math.sin(a) * r;
                    paseoMeta = new Vec3(x, suelo(x, z, Mth.floor(ancla.y)) + (forma() == 0 ? 0.6 : 0.2), z);
                }
                paseoRato = 80 + getRandom().nextInt(120);
            }
            meta = paseoMeta;
        } else {
            quietoT++;
            meta = ancla.add(0, 0.2 + Math.sin(tickCount * 0.05) * 0.1, 0);
            if (tickCount % 80 == 0) {
                paseoMira = getYRot() + (getRandom().nextFloat() - 0.5F) * 120F;
            }
        }
        Vec3 falta = meta.subtract(position());
        double tope = falta.length() > 6 ? 0.45 : pasea ? 0.07 : 0.1;
        Vec3 v = falta.scale(0.2);
        if (v.length() > tope) {
            v = v.normalize().scale(tope);
        }
        setDeltaMovement(falta.length() < 0.05 ? Vec3.ZERO : v);
        if (pasea && falta.horizontalDistanceSqr() > 0.04) {
            paseoMira = (float) (Mth.atan2(-falta.x, falta.z) * 180 / Math.PI);
        }
    }

    // ---------------------------------------------------------------- en su cama

    /**
     * Descansando en su cama: de día anda cerca, caminando por el suelo (a ratos se para, mira su cama y hace un gesto); de noche (o si
     * se está recuperando de un desmayo) duerme: los chicos acurrucados en la cama, los grandes echados junto a ella.
     */
    private void enSuCama() {
        this.noPhysics = true;
        ServerPlayer d = dueno != null && level().getPlayerByUUID(dueno) instanceof ServerPlayer sp ? sp : null;
        long hora = Espiritus.hora(level());
        boolean duerme = hora > 13000 && hora < 23000 || d != null && Espiritus.desmayado(d, ident());
        Vec3 c = Vec3.atBottomCenterOf(hogar);
        boolean grande = forma() == 2;
        if (Double.isNaN(vuelta)) {
            vuelta = getRandom().nextDouble() * Math.PI * 2;
        }
        Vec3 meta;
        float hacia;
        var cama = level().getBlockState(hogar);
        int talla = cama.getBlock() instanceof com.spiritlings.bloque.CamaBlock ? cama.getValue(com.spiritlings.bloque.CamaBlock.TALLA) : 0;
        if (duerme) {
            if (talla < forma()) {
                // su cama todavía es chica para él: se echa a un lado
                meta = new Vec3(c.x + 0.8 + forma() * 0.7, 0, c.z);
                meta = new Vec3(meta.x, suelo(meta.x, meta.z, hogar.getY()), meta.z);
            } else {
                // acurrucado sobre el cojín de su cama (la grande es de su tamaño)
                meta = new Vec3(c.x, c.y + com.spiritlings.bloque.CamaBlock.cojin(talla) + 0.03, c.z);
            }
            hacia = (float) (Mth.atan2(c.z - meta.z, c.x - meta.x) * 180 / Math.PI) - 90F;
            anda = false;
        } else {
            if (--ratoNido <= 0) {
                anda = !anda;
                ratoNido = anda ? 100 + getRandom().nextInt(160) : 60 + getRandom().nextInt(120);
                if (!anda) {
                    int que = getRandom().nextInt(10);
                    if (que < 4) {
                        // se echa un rato a descansar junto a su cama (se queda así toda la pausa, moviendo la cola)
                        ratoNido += 100;
                        playAction("echado", ratoNido);
                    } else if (que < 8) {
                        playAction(que == 4 ? "bailar" : GESTOS[getRandom().nextInt(GESTOS.length)]);
                        Espiritus.voz(this, 1F);
                    }
                }
            }
            // anda alrededor de su cama, por fuera de la orilla
            double r = Math.max(com.spiritlings.bloque.CamaBlock.radio(talla) + (grande ? 1.6 : 0.9), grande ? 3.4 : 1.5 + forma() * 0.4);
            double rapidez = grande ? 0.07 : 0.045;
            if (anda) {
                vuelta += rapidez / r;
            }
            meta = new Vec3(c.x + Math.cos(vuelta) * r, 0, c.z + Math.sin(vuelta) * r);
            meta = new Vec3(meta.x, suelo(meta.x, meta.z, hogar.getY()), meta.z);
            hacia = anda ? (float) (vuelta * 180 / Math.PI) : (float) (Mth.atan2(c.z - getZ(), c.x - getX()) * 180 / Math.PI) - 90F;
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
        if (duerme != dormido) {
            dormido = duerme;
            if (duerme) {
                playAction("dormir", 1000000);
            } else {
                playAction("estirar");
            }
        }
        if (vida % 40 == 0 && getHealth() < getMaxHealth()) {
            // en su cama se cura rápido
            heal(getMaxHealth() * 0.1F);
        }
    }

    /** La altura del suelo en (x, z), buscando cerca de la altura y0. */
    private double suelo(double x, double z, int y0) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        for (int dy = 2; dy >= -4; dy--) {
            net.minecraft.core.BlockPos q = new net.minecraft.core.BlockPos(bx, y0 + dy, bz);
            var forma = level().getBlockState(q).getCollisionShape(level(), q);
            if (!forma.isEmpty() && level().getBlockState(q.above()).getCollisionShape(level(), q.above()).isEmpty()) {
                return q.getY() + forma.max(net.minecraft.core.Direction.Axis.Y);
            }
        }
        return y0;
    }

    /** En el nido: si camina ahora (o se detuvo un rato), cuánto le falta para cambiar, y por dónde de la vuelta va. */
    private boolean anda;
    private int ratoNido;
    private double vuelta = Double.NaN;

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
        double der = edad == 2 ? 4.2 : edad == 1 ? 1.0 : 0.8, atras = edad == 2 ? 2.6 : edad == 1 ? 0.45 : 0.35;
        double alto = (edad == 2 ? 0.35 : d.getBbHeight() * (edad == 1 ? 0.6 : 0.72)) + (d.isShiftKeyDown() ? -0.1 : 0), pegado = 0.22;
        if (estado == HOMBRO && (frente > 0 || esperando)) {
            // delante de su dueño, un poco abajo de la mira y a la derecha (no tapa lo que miras)
            der = edad == 2 ? 1.6 : 0.55;
            atras = edad == 2 ? (esperando ? -6.0 : -7.0) : edad == 1 ? -2.2 : -1.7;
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
        if (edad == 2 && estado == HOMBRO && !isVehicle() && aPie(d, lugar)) {
            return;
        }
        entityData.set(CAMINA, false);
        caminaHacia = Float.NaN;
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

    /** Hacia dónde camina el adulto a pie (NaN = no camina): mira hacia donde va, como un perro. */
    private float caminaHacia = Float.NaN;

    /**
     * El adulto acompaña a pie: camina (o galopa si se quedó atrás) por el suelo hasta su lugar junto a su dueño, siguiendo el terreno.
     * Si su dueño va por el aire (cayendo, volando, en un barranco) o no hay suelo cerca, devuelve false y vuela como antes.
     */
    private boolean aPie(ServerPlayer d, Vec3 lugar) {
        double pisoDueno = sueloO(d.getX(), d.getZ(), Mth.floor(d.getY() + 0.2));
        if (Double.isNaN(pisoDueno) || d.getY() - pisoDueno > 1.6 || d.isFallFlying() || d.getAbilities().flying) {
            return false;
        }
        double pisoLugar = sueloO(lugar.x, lugar.z, Mth.floor(pisoDueno + 0.2));
        double pisoAqui = sueloO(getX(), getZ(), Mth.floor(getY() + 0.5));
        if (Double.isNaN(pisoLugar) || Double.isNaN(pisoAqui) || Math.abs(pisoLugar - pisoDueno) > 3 || getY() - pisoAqui > 2.5) {
            // donde le toca no hay suelo (o viene bajando de volar): vuela un poco más hasta posarse
            return false;
        }
        Vec3 meta = new Vec3(lugar.x, pisoLugar, lugar.z);
        Vec3 falta = meta.subtract(position());
        double lejos = Math.sqrt(falta.x * falta.x + falta.z * falta.z);
        if (lejos > 20) {
            teleportTo(meta.x, meta.y, meta.z);
            setDeltaMovement(Vec3.ZERO);
            return true;
        }
        entityData.set(CAMINA, true);
        // camina a su paso; si se quedó atrás (o su dueño corre), galopa
        double paso = esperando ? 0.07 : lejos > 6 ? 0.46 : Math.max(0.2, this.paso.horizontalDistance() + 0.06);
        double h = Math.min(paso, lejos * 0.25);
        if (lejos < 0.35) {
            h = 0;
        }
        double vx = lejos < 1e-4 ? 0 : falta.x / lejos * h, vz = lejos < 1e-4 ? 0 : falta.z / lejos * h;
        // sigue el suelo que tiene debajo (sube y baja escalones suavecito)
        double vy = Mth.clamp((pisoAqui - getY()) * 0.5, -0.6, 0.6);
        setDeltaMovement(vx, vy, vz);
        caminaHacia = h > 0.03 ? (float) (Mth.atan2(vz, vx) * 180 / Math.PI) - 90F : Float.NaN;
        return true;
    }

    /** Como {@link #suelo}, pero NaN si no hay suelo cerca. */
    private double sueloO(double x, double z, int y0) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        for (int dy = 2; dy >= -4; dy--) {
            net.minecraft.core.BlockPos q = new net.minecraft.core.BlockPos(bx, y0 + dy, bz);
            var forma = level().getBlockState(q).getCollisionShape(level(), q);
            if (!forma.isEmpty() && level().getBlockState(q.above()).getCollisionShape(level(), q.above()).isEmpty()) {
                return q.getY() + forma.max(net.minecraft.core.Direction.Axis.Y);
            }
        }
        return Double.NaN;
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
            if (forma() < Espiritus.forma(d, ident())) {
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

    @Override
    protected void addPassenger(Entity jinete) {
        super.addPassenger(jinete);
        if (jinete instanceof ServerPlayer sp) {
            // sentado como jinete: piernas abiertas alrededor del lomo, inclinado hacia adelante, las manos en el pomo
            com.axeliscore.anim.mc.PosesJugador.tocar(sp, com.axeliscore.plat.Ids.rl(Spiritlings.MODID, "animations/jinete.animation.json"), "jinete");
        }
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
        // (la montura del adulto: la suya justo detrás del cuello, la de un amigo en la cadera, un poco más abajo)
        double adelante = atras ? -0.55 : 0.45, alto = atras ? -0.11 : 0;
        mover.accept(jinete, getX() - Mth.sin(yaw) * adelante, getY() + ASIENTO - 0.35 + alto, getZ() + Mth.cos(yaw) * adelante);
        if (jinete instanceof LivingEntity j) {
            // su cuerpo mira hacia donde va la montura (como en un caballo); la cabeza sigue libre
            j.setYBodyRot(getYRot());
        }
    }

    @Override
    public void onPassengerTurned(Entity jinete) {
        // el jinete puede mirar alrededor, pero su cuerpo no se tuerce más de 100° de la montura
        if (jinete instanceof LivingEntity j) {
            j.setYBodyRot(getYRot());
        }
    }

    @Override
    protected void removePassenger(Entity jinete) {
        super.removePassenger(jinete);
        rumboVuelo = Float.NaN;
        rapidez = 0;
        // al bajarse no carga con lo que bajó volando
        jinete.resetFallDistance();
        if (jinete instanceof ServerPlayer sp) {
            com.axeliscore.anim.mc.PosesJugador.parar(sp);
        }
        Espiritus.BAJADO.put(jinete.getUUID(), level().getGameTime());
    }

    //#if MC >= 26.3
    //$$ @Override
    //$$ public net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
    //$$     return grande ? net.minecraft.world.entity.EntityDimensions.scalable(2.0F, 2.4F) : super.getDefaultDimensions(pose);
    //$$ }
    //#else
    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
        return grande ? net.minecraft.world.entity.EntityDimensions.scalable(2.0F, 2.4F) : super.getDimensions(pose);
    }
    //#endif

    private int aleteo;
    private boolean volabaAntes;

    /**
     * (Servidor) Lo que se oye y se ve mientras lo montan. Su jinete lo mueve desde su propio juego, así que aquí se mide por cuánto se
     * movió: aletazos (más seguidos rápido o subiendo), una estela de su elemento a toda velocidad, polvo al despegar y un golpe al
     * aterrizar desde lo alto.
     */
    private void vueloServidor() {
        if (!(level() instanceof net.minecraft.server.level.ServerLevel sl)) {
            return;
        }
        Vec3 v = position().subtract(xo, yo, zo);
        boolean vuela = !onGround(), rapido = v.horizontalDistance() > 0.75, sube = v.y > 0.15;
        if (vuela && !volabaAntes) {
            Combate.sonido(sl, position(), "minecraft:entity.ender_dragon.flap", 0.9F, 0.95F);
            Combate.particulas(sl, "cloud", position().add(0, 0.2, 0), 24, 1.6, 0.1, 1.6, 0.06);
            aleteo = 0;
        }
        if (!vuela && volabaAntes && v.y < -0.25) {
            Combate.sonido(sl, position(), "minecraft:entity.ravager.step", 0.8F, 0.85F);
            Combate.particulas(sl, "cloud", position(), 16, 1.4, 0.1, 1.4, 0.03);
            Fx.shakeNear(this, 6, 0.2F, 6);
        }
        volabaAntes = vuela;
        if (vuela && ++aleteo >= (rapido || sube ? 9 : 16)) {
            aleteo = 0;
            Combate.sonido(sl, position(), "minecraft:entity.ender_dragon.flap", rapido ? 0.55F : 0.4F, 1.25F + getRandom().nextFloat() * 0.2F);
        }
        if (rapido && vuela && tickCount % 3 == 0) {
            Efectos.lanzar(sl, Spiritlings.MODID + ":estela_" + elemento().id, position().add(0, 0.9, 0), v.scale(-1), 1.2F);
        }
    }

    /** (Cliente del jinete) El vuelo: rapidez hacia adelante (con inercia), rumbo del cuerpo y si va volando o andando. */
    private double rapidez;
    private float rumboVuelo = Float.NaN;
    private boolean volando;
    /** (Cliente) Para las animaciones: cuánto aceleró en el último tick (aleteando) y si viene de un despegue. */
    private float empuje;
    private int despegue;

    /** Velocidades del vuelo montado (bloques por tick): a pie, crucero, con turbo y el tope en picada. */
    static final double PASO = 0.24, TROTE = 0.4, CRUCERO = 0.95, TURBO = 1.5, PICADA = 2.1;

    /**
     * Montado se maneja como un grifo: en el suelo camina o corre (correr) hacia donde miras; con el salto despega de un aletazo. En el
     * aire lleva inercia: adelante (W) bate las alas y acelera, con correr va a toda velocidad; mirar hacia abajo es una picada que gana
     * velocidad y mirar arriba la gasta; sin teclas planea bajando poquito; atrás (S) frena en seco y se queda aleteando en su sitio;
     * el salto sube a aletazos. El cuerpo gira hacia donde miras poco a poco (más lento cuanto más rápido va) y así se ladea en las
     * curvas. Al tocar el suelo aterriza y vuelve a caminar.
     */
    @Override
    public void travel(Vec3 entrada) {
        if (!(getControllingPassenger() instanceof Player p)) {
            super.travel(entrada);
            return;
        }
        boolean sube = subir.getAsBoolean(), corre = turbo.getAsBoolean();
        double adelante = p.zza, ladeo = p.xxa;
        if (Float.isNaN(rumboVuelo)) {
            rumboVuelo = getYRot();
            volando = !onGround();
        }
        // gira hacia donde mira el jinete, con un tope por tick: rápido gira más abierto (y se ladea), quieto gira en su sitio
        float quiere = p.getYRot();
        float tope = volando ? (float) Mth.clampedLerp(11.0, 4.5, rapidez / TURBO) : 13F;
        rumboVuelo += Mth.clamp(Mth.wrapDegrees(quiere - rumboVuelo), -tope, tope);
        rumboVuelo = Mth.wrapDegrees(rumboVuelo);
        setYRot(rumboVuelo);
        setYBodyRot(rumboVuelo);
        setYHeadRot(rumboVuelo);
        setXRot(0);
        Vec3 v = getDeltaMovement();
        if (despegue > 0) {
            despegue--;
        }
        if (!volando) {
            // ---- a pie: camina o corre hacia donde mira; con el salto despega
            if (sube) {
                volando = true;
                despegue = 12;
                rapidez = Math.max(v.horizontalDistance(), 0.3);
                v = new Vec3(v.x, 0.78, v.z);
            } else {
                double meta = adelante > 0 ? (corre ? TROTE : PASO) : adelante < 0 ? -0.08 : 0;
                Vec3 dir = Vec3.directionFromRotation(0, rumboVuelo), lado = Vec3.directionFromRotation(0, rumboVuelo - 90F);
                Vec3 h = dir.scale(meta).add(lado.scale(ladeo * 0.14));
                double y = onGround() ? -0.08 : Math.max(-1.2, v.y - 0.08) * 0.98;
                v = new Vec3(v.x + (h.x - v.x) * 0.35, y, v.z + (h.z - v.z) * 0.35);
                if (horizontalCollision && onGround() && h.lengthSqr() > 0.001) {
                    v = new Vec3(v.x, 0.5, v.z); // sube un escalón de un brinco
                }
                rapidez = v.horizontalDistance();
                if (!onGround() && v.y < -0.6) {
                    volando = true; // se cayó de un barranco: abre las alas
                }
            }
        } else {
            // ---- en el aire
            float pitch = Mth.clamp(p.getXRot(), -45F, 65F);
            if (adelante <= 0 && !sube && pitch < 6F && rapidez > 0.5) {
                pitch = 6F; // soltando W todavía va rápido: planea bajando poquito mientras se frena
            }
            double antes = rapidez;
            if (adelante > 0) {
                rapidez += corre ? 0.07 : 0.04; // aletazos
            }
            rapidez += Math.sin(pitch * Mth.DEG_TO_RAD) * 0.055; // la picada acelera, subir frena
            double techo = pitch > 25F ? PICADA : corre ? TURBO : CRUCERO;
            if (rapidez > techo) {
                rapidez = Math.max(techo, rapidez - 0.06);
            }
            // sin W se va frenando hasta quedarse aleteando en su sitio (salvo en picada, que lo acelera); con S frena en seco
            rapidez *= adelante < 0 ? 0.82 : adelante > 0 || pitch > 25F ? 0.992 : 0.93;
            rapidez = Math.max(0, rapidez);
            empuje = (float) (rapidez - antes);
            Vec3 dir = Vec3.directionFromRotation(pitch, rumboVuelo);
            Vec3 lado = Vec3.directionFromRotation(0, rumboVuelo - 90F);
            Vec3 meta = dir.scale(rapidez).add(lado.scale(ladeo * 0.28));
            if (rapidez < 0.3) {
                // despacio (o frenando): se queda aleteando en su sitio, bajando muy poco
                meta = new Vec3(meta.x, Math.min(meta.y, 0) * 0.3 - 0.02, meta.z);
            }
            if (sube) {
                meta = meta.add(0, 0.5, 0); // aletazos hacia arriba
            }
            double suave = despegue > 0 ? 0.15 : 0.3;
            v = v.add(meta.subtract(v).scale(suave));
        }
        setDeltaMovement(v);
        resetFallDistance();
        p.resetFallDistance();
        move(net.minecraft.world.entity.MoverType.SELF, v);
        // (no se reacomoda al jinete aquí: el juego lo hace justo después, guardando antes dónde estaba; si se adelanta, el jinete se
        // dibuja sin suavizar y, volando rápido, se ve hasta un bloque por delante de su montura, encima del cuello)
        if (volando && onGround() && despegue == 0 && !sube && v.y <= 0.05) {
            // aterriza: se frena y vuelve a caminar
            volando = false;
            rapidez *= 0.4;
            setDeltaMovement(getDeltaMovement().multiply(0.4, 0, 0.4));
        } else if (volando && (horizontalCollision || verticalCollision)) {
            // choca con algo: pierde impulso
            rapidez *= 0.5;
            setDeltaMovement(getDeltaMovement().scale(0.5));
        }
    }

    /** (Cliente) ¿Va volando montado? Para las animaciones del jinete. */
    public boolean volandoMontado() {
        return volando;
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
            Espiritus.elegir(p, ident());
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
        if (isVehicle() && mayor()) {
            // montado, como un grifo: en el suelo camina o galopa; en el aire aletea al acelerar o subir, planea, se lanza en picada con
            // las alas pegadas o se queda aleteando en su sitio si va despacio
            Vec3 v = position().subtract(xo, yo, zo);
            double hz = v.horizontalDistance();
            Object o = h.data.get("hz");
            double antes = o instanceof Double x ? x : hz;
            double acel = hz - antes;
            h.data.put("hz", hz);
            Object ac = h.data.get("acel");
            double acelS = (ac instanceof Double x ? x : 0) * 0.8 + acel * 0.2;
            h.data.put("acel", acelS);
            String clip;
            float vel = 1F;
            if (despegue > 0) {
                clip = "despegar";
            } else if (onGround() || (!volando && !Float.isNaN(rumboVuelo) && hz < 0.6)) {
                clip = hz * 20 > 6.5 ? "trotar" : hz * 20 > 0.5 ? "caminar" : "quieto";
                vel = clip.equals("trotar") ? (float) Mth.clamp(hz * 20 / 8.5, 0.8, 1.4) : clip.equals("caminar") ? (float) Mth.clamp(hz * 20 / 4.0, 0.6, 1.5) : 1F;
            } else if (hz < 0.3 && v.y > -0.3) {
                clip = "cernerse";
            } else if (v.y < -0.35 && hz > 0.6) {
                clip = "picada";
            } else if (v.y > 0.08 || acelS > 0.004) {
                clip = "aletear";
                vel = v.y > 0.2 ? 1.35F : (float) Mth.clamp(0.9 + hz * 0.25, 0.9, 1.3);
            } else {
                clip = "deslizar";
            }
            h.animator().play("base", h.clip(clip), clip.equals("despegar") ? 0.1F : 0.3F, vel, false);
            return;
        }
        if (isVehicle()) {
            float rapidez = (float) position().subtract(xo, yo, zo).length() * 20F;
            boolean sube = getY() - yo > 0.12;
            h.animator().play("base", h.clip(rapidez > 4F || sube ? "volar" : "planear"), 0.35F, sube ? 1.6F : rapidez > 14F ? 1.35F : 1F, false);
            return;
        }
        if (mayor() && !camina()) {
            // el adulto que te acompaña volando (vas por el aire o no hay suelo): aletea, planea o se queda aleteando en su sitio
            Vec3 v = position().subtract(xo, yo, zo);
            double hz = v.horizontalDistance();
            String clip = hz < 0.12 && Math.abs(v.y) < 0.15 ? "cernerse" : v.y > 0.06 || hz > 0.35 ? "aletear" : "deslizar";
            h.animator().play("base", h.clip(clip), 0.35F, clip.equals("aletear") ? (float) Mth.clamp(0.9 + hz, 0.9, 1.4) : 1F, false);
            return;
        }
        if (mayor() && camina()) {
            // el adulto a tu lado camina en cuatro patas (como un perro grande) o galopa para alcanzarte
            float spd = smoothSpeed(h);
            if (spd > 5.5F) {
                h.animator().play("base", h.clip("trotar"), 0.25F, Mth.clamp(spd / 8.5F, 0.8F, 1.4F), false);
            } else if (spd > 0.5F) {
                h.animator().play("base", h.clip("caminar"), 0.25F, Mth.clamp(spd / 4.0F, 0.6F, 1.5F), false);
            } else {
                h.animator().play("base", h.clip("quieto"), 0.35F, 1F, false);
            }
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
        if (isVehicle()) {
            // montado: se inclina hacia donde gira o se ladea, levanta o baja la cabeza al subir o bajar
            float giro = Mth.wrapDegrees(getYRot() - yRotO);
            Vec3 vel = position().subtract(xo, yo, zo);
            float yaw = getYRot() * Mth.DEG_TO_RAD;
            double lado = vel.x * -Mth.cos(yaw) + vel.z * -Mth.sin(yaw);
            boolean aire = !onGround();
            // se ladea en las curvas (más cuanto más rápido) y apunta la nariz hacia donde va: arriba al subir, abajo en picada
            float meta = aire ? Mth.clamp(giro * (2.0F + (float) vel.horizontalDistance() * 2.5F) + (float) lado * 30F, -45F, 45F) : 0F;
            float metaP = aire && vel.length() > 0.08 ? Mth.clamp((float) (-Math.atan2(vel.y, vel.horizontalDistance()) * Mth.RAD_TO_DEG) * 0.8F, -40F, 55F) : 0F;
            long ahora = tickCount;
            if (ahora != poseTick) {
                poseTick = ahora;
                inclinaO = inclina;
                cabeceaO = cabecea;
                inclina += (meta - inclina) * 0.18F;
                cabecea += (metaP - cabecea) * 0.15F;
            }
            // (suave entre ticks: antes cambiaba a saltitos 20 veces por segundo)
            float inc = Mth.lerp(pt, inclinaO, inclina), cab = Mth.lerp(pt, cabeceaO, cabecea);
            // gira alrededor de la montura (no de sus patas): así el jinete se queda sentado en su lomo al subir, bajar o ladearse
            // (antes, al cabecear, el lomo se alejaba casi un bloque del jinete y este quedaba metido dentro del cuerpo)
            int fl = h.geo().bone("flota"), cu = h.geo().bone("cuerpo");
            // lo que la animación ya movió (el rebote de cada aletazo y el cabeceo del cuerpo): el jinete lo sigue
            float rebote = fl >= 0 ? pose.pos[fl * 3 + 1] : 0F, cuerpoX = cu >= 0 ? pose.rot[cu * 3] * Mth.RAD_TO_DEG : 0F;
            pose.addPos(fl, 0, 20F, -3F);
            pose.addRot(fl, cab * Mth.DEG_TO_RAD, 0, -inc * Mth.DEG_TO_RAD);
            pose.addPos(cu, 0, -20F, 3F);
            // la silla está ~7 px arriba y ~3.6 px adelante del centro de giro del cuerpo (0, 13, 0): al cabecear el cuerpo, se mueve
            float t = cuerpoX * Mth.DEG_TO_RAD;
            double h7 = 7.0, f36 = 3.6;
            double dAdelante = (f36 * Math.cos(t) + h7 * Math.sin(t)) - f36, dArriba = (h7 * Math.cos(t) - f36 * Math.sin(t)) - h7;
            float px = 2F / 16F; // (el adulto se dibuja al doble)
            jineteCabecea = cab + cuerpoX;
            jineteInclina = inc;
            jineteSube = (rebote + dArriba) * px;
            jineteAdelante = dAdelante * px;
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
