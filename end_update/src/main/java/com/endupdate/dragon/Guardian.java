package com.endupdate.dragon;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Animator;
import com.axeliscore.anim.Geo;
import com.axeliscore.anim.Pose;
import com.axeliscore.combat.Ataque;
import com.axeliscore.combat.Aviso;
import com.axeliscore.combat.Combate;
import com.axeliscore.combat.Fase;
import com.axeliscore.combat.Jefe;
import com.axeliscore.combat.Proporcional;
import com.axeliscore.fx.Fx;
import com.axeliscore.plat.Plat;
import com.endupdate.EndUpdate;
import com.endupdate.Ver;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * El dragón del End, segunda versión: una pelea larga, en cuatro fases, para la que hay que prepararse.
 * <ol>
 *     <li>Se le llama tocando la {@link Campana} con todos en el centro. Antes no existe.</li>
 *     <li><b>En el aire</b> casi no le duele nada, y ataca: lluvia de agujas, picadas, y el rayo.</li>
 *     <li><b>Baja a flotar</b> con la cadena de su collar arrastrando. Un jugador la toma y CORRE con ella alrededor de una torre hasta
 *     darle las vueltas que hacen falta ({@link Vuelta}); el dragón vuela al revés para desenredarse y da tirones (se aguantan
 *     agachado).</li>
 *     <li>Enredado, se estrella: unos segundos en los que sí le duele. De ahí se levanta y pelea en el suelo.</li>
 *     <li>Desde la tercera fase, la <b>Supernova</b>: vuela al centro y estalla. Mata a quien no esté detrás de algo.</li>
 *     <li>En la cuarta rompe la cadena y pelea sin parar.</li>
 * </ol>
 * La vida nunca baja de la marca de la fase hasta que la fase cambia, y en cada caída se le puede quitar solo una parte. Todos los
 * tiempos y daños están aquí y en {@link Ataques}. No usa la física ni los caminos de Minecraft: se mueve con {@link #aire} y
 * {@link #suelo}.
 */
public class Guardian extends Jefe {
    public static final int VUELA = 0, BAJA = 1, FLOTA = 2, FORCEJEO = 3, TIRON = 4, CAE = 5, DERRIBADO = 6, LEVANTA = 7, SUELO = 8, DESPEGA = 9, ATERRIZA = 10, ENTRA = 11,
            PICADO = 12, RAYO = 13, NOVA = 14, AGOTADO = 15, CURA = 16;
    public static final String[] NOMBRES = {"vuela", "baja", "flota", "forcejeo", "tiron", "cae", "derribado", "levanta", "suelo", "despega", "aterriza", "entra", "picado", "rayo",
            "nova", "agotado", "cura"};
    private static final EntityDataAccessor<Integer> MOMENTO = SynchedEntityData.defineId(Guardian.class, EntityDataSerializers.INT);
    /** Tiene la cabeza abajo (muerde o echa su fuego). */
    private static final EntityDataAccessor<Boolean> AGACHADO = SynchedEntityData.defineId(Guardian.class, EntityDataSerializers.BOOLEAN);
    /** Por qué lado de la isla sale en su entrada. */
    private static final EntityDataAccessor<Float> ORILLA = SynchedEntityData.defineId(Guardian.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> CADENA = SynchedEntityData.defineId(Guardian.class, EntityDataSerializers.INT);
    /** Ya rugió: desde ahí se ve su barra. */
    private static final EntityDataAccessor<Boolean> LISTO = SynchedEntityData.defineId(Guardian.class, EntityDataSerializers.BOOLEAN);
    /** La cuenta regresiva de la Supernova en ticks (0: no hay). */
    private static final EntityDataAccessor<Integer> CUENTA = SynchedEntityData.defineId(Guardian.class, EntityDataSerializers.INT);
    /** Está en una parte quieta de su ataque del aire (aletea en su lugar) o en la de lanzarse. */
    private static final EntityDataAccessor<Integer> ETAPA = SynchedEntityData.defineId(Guardian.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Integer> REBOTA = SynchedEntityData.defineId(Guardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> EN_PIE = SynchedEntityData.defineId(Guardian.class, EntityDataSerializers.STRING);

    // ---- cuánto dura cada cosa en cada fase (ticks)
    static final int[] T_FLOTA = {170, 150, 130, 130}, T_DERRIBADO = {190, 180, 170, 170}, T_SUELO = {300, 320, 340, 420};
    static final int T_TIRON = 34, T_CAE = 20, T_LEVANTA = 38, T_DESPEGA = 24, T_MUERTE = 150, T_AGOTADO = 130, T_TRAS_NOVA = 270;
    /**
     * La entrada: el cielo se raja y a los T_ROMPE se hace pedazos; adentro se ve venir (T_SALE), llega a la boca del portal (T_BOCA), ahí abre
     * las alas y ruge, se deja caer (T_CAIDA), llega al centro (T_CENTRO), y todo.
     */
    public static final int T_ROMPE = 50, T_SALE = 66, T_BOCA = 104, T_CAIDA = 140, T_CENTRO = 168, T_ENTRA = 242;
    /** Cuándo cae un rayo del cielo roto a una torre. */
    public static final int[] T_TRUENOS = {9, 21, 30, 37, 43, 47, 58, 74, 93, 112};
    /** Cuánto se carga la Supernova. */
    public static final int[] T_NOVA = {240, 240, 240, 210};
    /** Las vueltas que hay que darle a la torre, qué tan rápido se desenreda él (radianes por tick) y cada cuánto da un tirón. */
    /** Por fase: cuántas vueltas pide, cuánto se desenreda él (radianes por tick; corriendo se dan unos 0.030) y cuánto aguanta la cadena. */
    static final double[] VUELTAS = {1.2, 1.4, 1.6, 1.6}, DESENREDA = {0.005, 0.007, 0.0085, 0.0085};
    static final int[] T_FORCEJEO = {800, 960, 1160, 1160};
    static final int[] CADA_TIRON = {120, 95, 78, 78};
    public static final int AVISO_TIRON = 24;
    static final double LARGO_VUELA = 8, RADIO_VUELO = 62, LARGO_CADENA = 46;
    /** Lo que se le quita de vida al estrellarse, y lo más que se le puede quitar en cada caída (partes de su vida). */
    static final float GOLPE_TORRE = 0.03F, TOPE_CAIDA = 0.13F, TOPE_AGOTADO = 0.07F, TOPE_TRAS_NOVA = 0.10F;
    /** Qué tan rápido camina en cada fase. */
    static final double[] PRISA = {1, 1.15, 1.3, 1.5};
    static final int VIDA = 1000;
    /** Con más jugadores aguanta más: su vida no puede pasar de 1024, así que cada golpe le hace menos. */
    static final float POR_JUGADOR = 0.65F;
    /** Lo que hace en el aire en cada fase, en orden: a = agujas, p = picada, r = rayo. */
    static final String[] PLANES = {"ap", "arp", "rapa", "prapr"};
    /** Cuántos rayos le salen de la boca en cada fase: uno por jugador; si hay menos jugadores que rayos, los que sobran le cierran el paso a los mismos. */
    static final int[] RAYOS = {1, 2, 3, 5};
    /** Cuánto más pega por cada jugador de más, y lo más que puede subir (en un evento con mucha gente cada golpe se tiene que sentir). */
    static final float DANO_POR_JUGADOR = 0.07F, DANO_TOPE = 0.65F;
    /** Qué tan rápido vuela y ataca desde el aire en cada fase, y cuánto descansa entre un ataque y otro. */
    static final double[] PRISA_AIRE = {0.94, 1.08, 1.24, 1.42};
    static final int[] DESCANSA = {60, 46, 35, 27};
    /** Lo que deja en el piso: cuántas grietas ardiendo aguanta la isla a la vez, y cada cuánto brotan pinchos. */
    static final int[] GRIETAS = {3, 5, 7, 9}, CADA_PINCHOS = {0, 260, 200, 150};

    private final Parte[] partes;
    private final Parte cabeza, cuello, pecho, cadera, cola1, cola2, alaI, alaD;

    // ---- (servidor)
    private int va, paso;
    private Vec3 vel = Vec3.ZERO;
    private double angulo;
    private int sentido = 1, sinAgarrar;
    private final List<Vec3> ruta = new ArrayList<>();
    private Cadena cadena;
    private Vec3 gancho, desde, hasta;
    private double giroTiron, radioTiron, anguloTiron;
    private ServerPlayer presa;
    private final List<Integer> caidas = new ArrayList<>();
    private final List<Derrumbe> derrumbes = new ArrayList<>();
    /** ¿Ya hizo su entrada? (una vez por dragón) */
    private boolean presentado;
    private double anguloEntrada;
    private int llegando;
    /** Dónde se plantó a flotar (null: todavía va hacia el jugador). */
    private Vec3 plantado;
    private double largo = LARGO_VUELA;
    /** Con cuántos jugadores empezó, y lo que lleva perdido en esta caída. */
    private int jugadores = 1;
    private float perdido;
    private int sinNadie;
    // ---- la cadena en la mano de alguien
    private ServerPlayer portador;
    private Vuelta vuelta;
    private int torreVuelta = -1, reloj;
    // ---- los ataques del aire
    private boolean agotado, novaPendiente, trasNova;
    private int vuelos;
    private Vec3 picaA, picaB;
    private final List<Rayo> rayos = new ArrayList<>();
    // ---- lo que deja en el piso
    private final List<Efecto> grietas = new ArrayList<>(), pinchos = new ArrayList<>();
    private int faltaPinchos = 200;
    /** Los cristales que manda al cielo para curarse, y si le toca hacerlo en este vuelo. */
    private final List<Efecto> curas = new ArrayList<>();
    private boolean curaPendiente;
    private float curado;
    private Efecto efecto;
    private final java.util.Set<java.util.UUID> tocados = new java.util.HashSet<>();

    /** Uno de sus rayos (todos salen de la boca): a quién persigue, por dónde va, y qué tan lejos de él camina (0: derecho hacia él). */
    private static final class Rayo {
        ServerPlayer presa;
        Vec3 fin;
        Efecto luz;
        double prisa, aparte, lado;
        int cual;
    }

    /** Una torre que se está cayendo. */
    private static final class Derrumbe {
        Ver.Torre torre;
        int y, piso;
        Vec3 hacia;
    }

    public Guardian(EntityType<? extends PathfinderMob> t, Level l) {
        super(t, l);
        cabeza = new Parte(this, "cabeza", 2.8F, 2.6F, 1.25F);
        cuello = new Parte(this, "cuello", 2.4F, 2.6F, 1F);
        pecho = new Parte(this, "pecho", 5F, 4.6F, 1F);
        cadera = new Parte(this, "cadera", 4.4F, 4.2F, 1F);
        cola1 = new Parte(this, "cola", 2.4F, 2.2F, 0.8F);
        cola2 = new Parte(this, "cola", 2.2F, 1.8F, 0.8F);
        alaI = new Parte(this, "ala", 5F, 1.8F, 0.7F);
        alaD = new Parte(this, "ala", 5F, 1.8F, 0.7F);
        partes = new Parte[8 + TAMANO.length];
        System.arraycopy(new Parte[] {cabeza, cuello, pecho, cadera, cola1, cola2, alaI, alaD}, 0, partes, 0, 8);
        for (int i = 0; i < TAMANO.length; i++) {
            // cada cristal es también un pedazo: así se le puede pegar aunque ahí no haya cuerpo
            partes[8 + i] = new Parte(this, "cristal", (float) TAMANO[i] * 1.7F, (float) TAMANO[i] * 1.7F, 1F, i);
        }
        // los pedazos llevan los números que siguen al del dragón, igual en el servidor y en el cliente
        //#if MC >= 26.1
        //$$ // (aquí Minecraft ya les dio números seguidos a todos; en el cliente llegan después, con el aviso del servidor)
        //$$ if (!l.isClientSide()) {
        //$$     setId(getId());
        //$$ }
        //#else
        setId(ENTITY_COUNTER.getAndAdd(partes.length + 1) + 1);
        //#endif
        noPhysics = true;
        //#if MC < 1.21.2
        noCulling = true;
        //#endif
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
    }

    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, VIDA).add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.FOLLOW_RANGE, 120);
    }

    /** Recién llegado: aguanta más mientras más jugadores haya en el End. */
    void nacer() {
        int n = 0;
        for (Player p : level().players()) {
            if (!p.isSpectator() && p.distanceToSqr(0, p.getY(), 0) < 220 * 220) {
                n++;
            }
        }
        jugadores = Math.max(1, n);
        setHealth(getMaxHealth());
        angulo = Math.atan2(getZ(), getX());
    }

    // ------------------------------------------------------------------ fases

    private static final Proporcional PROPORCIONAL = new Proporcional().tope(0.95F).proteccion(0.5F, 0.42F, 0.08F).maxGolpe(0.04F);

    private static Component t(String k) {
        return Component.translatable("end_update.dragon." + k);
    }

    private static final List<Fase> FASES = crearFases();

    private static List<Fase> crearFases() {
        return List.of(
                new Fase(1F).color(BossEvent.BossBarColor.PURPLE).nombre(t("fase1")).musica("end_update:musica.dragon_1").dano(0.9F)
                        .ataque(Ataques.ZARPAZO).ataque(Ataques.MORDIDA).ataque(Ataques.COLETAZO).ataque(Ataques.ALETAZO).ataque(Ataques.LLAMARADA),
                new Fase(0.75F).color(BossEvent.BossBarColor.PINK).nombre(t("fase2")).musica("end_update:musica.dragon_1")
                        .titulo(t("fase2"), 0xE08CFF).subtitulo(t("fase2.pista")).alEntrar(j -> ((Guardian) j).curaPendiente = true).entrada("rugido", 56).sonidoEntrada("end_update:dragon.rugido").dano(1.1F).rapidez(1.15F)
                        .ataque(Ataques.ZARPAZO).ataque(Ataques.MORDIDA).ataque(Ataques.COLETAZO).ataque(Ataques.ALETAZO).ataque(Ataques.LLAMARADA).ataque(Ataques.LATIGAZO)
                        .ataque(Ataques.ESPINAS),
                new Fase(0.50F).color(BossEvent.BossBarColor.BLUE).nombre(t("fase3")).musica("end_update:musica.dragon_2")
                        .titulo(t("fase3"), 0x9FD8FF).subtitulo(t("fase3.pista")).entrada("rugido", 56).sonidoEntrada("end_update:dragon.rugido").dano(1.2F).rapidez(1.3F)
                        .alEntrar(j -> {
                            ((Guardian) j).novaPendiente = true;
                            ((Guardian) j).curaPendiente = true;
                        })
                        .ataque(Ataques.ZARPAZO).ataque(Ataques.MORDIDA).ataque(Ataques.COLETAZO).ataque(Ataques.ALETAZO).ataque(Ataques.LLAMARADA).ataque(Ataques.LATIGAZO)
                        .ataque(Ataques.ESPINAS).ataque(Ataques.RUGIDO),
                new Fase(0.25F).color(BossEvent.BossBarColor.RED).nombre(t("fase4")).musica("end_update:musica.dragon_3")
                        .titulo(t("fase4"), 0xFF5A6E).subtitulo(t("fase4.pista")).entrada("rugido", 70).sonidoEntrada("end_update:dragon.rugido").dano(1.3F).rapidez(1.7F)
                        .alEntrar(j -> ((Guardian) j).romperCadena())
                        .ataque(Ataques.ZARPAZO).ataque(Ataques.MORDIDA).ataque(Ataques.COLETAZO).ataque(Ataques.ALETAZO).ataque(Ataques.LLAMARADA)
                        .ataque(Ataques.ESPINAS).ataque(Ataques.RUGIDO));
    }

    @Override
    protected List<Fase> fases() {
        return FASES;
    }

    @Override
    public boolean barraAxelis() {
        return true;
    }

    /** La barra la dibuja este mod ({@code client/BarraDragon}). */
    @Override
    public boolean barraPropia() {
        return true;
    }

    @Override
    public double alcanceBarra() {
        return 220;
    }

    @Override
    public double alcanceMusica() {
        return 240;
    }

    /** Mientras sube del Vacío solo se oye el viento: la música entra con su rugido. */
    @Override
    public String musica() {
        return listo() && deathTime <= 0 && !videoLimpio ? super.musica() : "";
    }

    @Override
    public int graciaTotem() {
        return 30;
    }

    public boolean listo() {
        return entityData.get(LISTO);
    }

    /** Ticks que faltan para que estalle la Supernova (0: no la está cargando). */
    public int cuenta() {
        return entityData.get(CUENTA);
    }

    public int etapa() {
        return entityData.get(ETAPA);
    }

    /** Las fases cambian solo cuando está de pie: en el aire o tirado en el piso el rugido no tendría sentido. */
    @Override
    protected void cambiarFase(int n) {
        if (momento() == SUELO) {
            super.cambiarFase(Math.min(n, fase() + 1));
            va = 0;
            perdido = 0;
            grietas.forEach(Efecto::apagar);        // cada fase empieza con el piso limpio
            grietas.clear();
        }
    }

    /** La vida de la que no puede bajar todavía (la marca de la siguiente fase). */
    private float minimo() {
        return fase() + 1 < FASES.size() ? getMaxHealth() * FASES.get(fase() + 1).desde : 0;
    }

    /** Lo más que se le puede quitar mientras está tirado (parte de su vida); al llegar ahí se levanta. */
    private float topeCaido() {
        return momento() == DERRIBADO ? TOPE_CAIDA : trasNova ? TOPE_TRAS_NOVA : TOPE_AGOTADO;
    }

    /** ¿Ya llegó a la marca y está por cambiar de fase? Mientras, no le duele nada. */
    public boolean enLaMarca() {
        return fase() + 1 < FASES.size() && getHealth() <= minimo() + 0.01F;
    }

    private int videoRompe;

    /** (Video) La cadena revienta eslabón por eslabón cuando levanta la cabeza. */
    private void videoRevienta(ServerLevel l) {
        Vec3 c = collar(1F), f = cadena == null ? c : cadena.position();
        for (int i = 0; i <= 14; i++) {
            Vec3 q = c.lerp(f, i / 14.0).add(0, -Math.sin(i / 14.0 * Math.PI) * 1.2, 0);
            l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                    net.minecraft.world.level.block.Blocks.RAW_COPPER_BLOCK.defaultBlockState()), q.x, q.y, q.z, 34, 0.35, 0.35, 0.35, 0.25);
            double g = random.nextDouble() * Math.PI * 2, v = 0.12 + random.nextDouble() * 0.28;
            net.minecraft.core.Direction o = net.minecraft.core.Direction.getRandom(random);
            Ver.pedazo(l, BlockPos.containing(q.x, Math.max(q.y, piso(q.x, q.z).y + 1), q.z), net.minecraft.world.level.block.Blocks.LIGHTNING_ROD.defaultBlockState().setValue(net.minecraft.world.level.block.RodBlock.FACING, o),
                    new Vec3(Math.cos(g) * v, 0.30 + random.nextDouble() * 0.35, Math.sin(g) * v));
        }
        LOG_VIDEO.info("TOMA_REVIENTA");
        soltarCadena();
        playSonido("end_update:cadena.rompe", 6F, 0.8F);
    }

    private static final org.slf4j.Logger LOG_VIDEO = com.axeliscore.AxelisCore.LOGGER;

    private void romperCadena() {
        if (videoCadena) {
            videoRompe = 20;
            return;
        }
        soltarCadena();
        playSonido("end_update:cadena.rompe", 6F, 0.8F);
        novaPendiente = true;
        curaPendiente = true;
        if (level() instanceof ServerLevel l) {
            Vec3 c = collar(1F);
            l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                    net.minecraft.world.level.block.Blocks.RAW_COPPER_BLOCK.defaultBlockState()), c.x, c.y, c.z, 160, 1.4, 1.4, 1.4, 0.3);
        }
    }

    @Override
    public Proporcional proporcional() {
        return PROPORCIONAL;
    }

    /** Mientras más jugadores empezaron la pelea, mayor es la parte de su vida que quita cada golpe. */
    @Override
    public float dano(float base) {
        return super.dano(base) * (1 + Math.min(DANO_TOPE, DANO_POR_JUGADOR * (jugadores - 1)));
    }

    /** Le pega a un jugador con el daño de un ataque de esta fase. */
    void pegar(Player p, float base) {
        Plat.sinInvulnerable(p);
        Combate.danar(p, Combate.fuente(level(), this), dano(base));
    }

    /** Solo pelea en el suelo si tiene enfrente a quien ataca; si no, primero se voltea. */
    @Override
    protected Ataque elegir(double d) {
        LivingEntity t = getTarget();
        return t == null || enLaMarca() || Math.abs(Mth.wrapDegrees(Combate.giro(position(), t.position()) - getYRot())) > 38 ? null : super.elegir(d);
    }

    /** En el aire no usa los ataques del suelo (y sin objetivo, {@link Jefe} no hace nada). */
    @Override
    public LivingEntity getTarget() {
        return momento() == SUELO || level().isClientSide() ? super.getTarget() : null;
    }

    // ------------------------------------------------------------------ en qué momento está

    public int momento() {
        return entityData.get(MOMENTO);
    }

    public boolean enElAire() {
        int m = momento();
        return m != DERRIBADO && m != AGOTADO && m != LEVANTA && m != SUELO;
    }

    private int f(int[] t) {
        return t[Math.min(t.length - 1, fase())];
    }

    private double f(double[] t) {
        return t[Math.min(t.length - 1, fase())];
    }

    private void pasar(int m) {
        entityData.set(MOMENTO, m);
        entityData.set(ETAPA, 0);
        va = 0;
    }

    private void etapa(int n) {
        entityData.set(ETAPA, n);
        va = 0;
    }

    // ---- (solo para grabar el video; esta rama no se une)
    public static java.util.function.Supplier<Vec3> videoSitio;
    public static Vec3[] videoCuras;
    public static boolean videoEspera;
    /** Sin música, agujas, grietas ni tirones; de pie no ataca. {@code videoYa}: ya dio las vueltas; {@code videoNunca}: que no acabe de enredarse. */
    public static boolean videoLimpio, videoYa, videoNunca, videoCadena;

    public boolean videoToma(ServerPlayer p) {
        return cadena != null && tomarCadena(p);
    }

    /** El siguiente tirón empieza a avisar ahora. */
    public static boolean videoTiron;
    /** Dónde se queda aleteando mientras alguien lleva su cadena. */
    public static Vec3 videoAncla;

    public void videoAterriza(Vec3 antes, Vec3 fin) {
        empezar(ATERRIZA);
        ruta.clear();
        ruta.add(antes);
        ruta.add(fin);
    }

    /** Aletea en ese lugar, sin atacar. */
    private Vec3 videoQuieto;

    public void videoSitioQuieto(Vec3 q) {
        videoQuieto = q;
        empezar(FLOTA);
        entityData.set(MOMENTO, FLOTA);
    }

    public void videoCae(Vec3 fin) {
        apagarRayo();
        agotado = true;
        trasNova = false;
        desde = position();
        hasta = fin;
        pasar(CAE);
    }

    public void videoMira(Vec3 q) {
        float y = Combate.giro(position(), q);
        setYRot(y);
        yRotO = y;
        yBodyRot = y;
        yBodyRotO = y;
        vel = Vec3.ZERO;
    }

    /** (Pruebas) Lo pone en un momento de la pelea. */
    public boolean forzar(String cual) {
        for (int i = 0; i < NOMBRES.length; i++) {
            if (NOMBRES[i].equals(cual)) {
                empezar(i);
                return true;
            }
        }
        return false;
    }

    /** A cada quien lo suyo: un pedazo de su colmillo (con una daga se hace el Colmillo), y escamas. */
    /** ¿Murió algún jugador durante esta pelea? */
    private boolean cayoAlguien;

    private void premiar(ServerLevel l) {
        for (ServerPlayer p : List.copyOf(l.players())) {
            if (p.isSpectator() || Math.hypot(p.getX(), p.getZ()) > 220) {
                continue;
            }
            dar(p, com.endupdate.objeto.Objetos.FRAGMENTO.get(), 1);
            EndUpdate.logro(p, "guardian");
            if (!cayoAlguien) {
                EndUpdate.logro(p, "nadie_cayo");
            }
            dar(p, com.endupdate.objeto.Objetos.ESCAMA.get(), 3 + random.nextInt(3));
        }
    }

    private void dar(ServerPlayer p, net.minecraft.world.item.Item i, int cuantos) {
        net.minecraft.world.item.ItemStack st = new net.minecraft.world.item.ItemStack(i, cuantos);
        Pelea.avisarLuego(p, st.copy(), Variante.NORMAL.claro);
        if (!p.getInventory().add(st)) {
            p.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(p.level(), p.getX(), p.getY() + 0.5, p.getZ(), st));
        }
    }

    /** (Pruebas) Con esa parte de su vida, y ya en la fase que le toca. */
    public void probarFase(float vida) {
        setHealth(getMaxHealth() * vida);
        int n = 0;
        while (n + 1 < FASES.size() && FASES.get(n + 1).desde >= vida) {
            n++;
        }
        while (fase() < n) {
            super.cambiarFase(fase() + 1);
        }
        va = 0;
        perdido = 0;
    }

    /** (Pruebas) Sus agujas, ahora mismo. */
    public void probarAgujas() {
        if (level() instanceof ServerLevel l) {
            Ataques.agujas(this, l, 6);
        }
    }

    /** (Pruebas) El cristal que tocaría ese golpe. */
    public int probarCristal(DamageSource s) {
        return cual(s);
    }

    /** (Pruebas) Como si la hubieran empezado tantos. */
    public void probarJugadores(int n) {
        jugadores = n;
    }

    /** (Pruebas) Un golpe suyo de ese tamaño a ese jugador. */
    public void probarGolpe(Player p, float base) {
        pegar(p, base);
    }

    /** (Pruebas) Una grieta ahí. */
    public void probarGrieta(double x, double z) {
        grieta(piso(x, z));
    }

    /** Les dice a los clientes qué torres le quedan en pie (para marcarle el camino a quien lleva la cadena y dónde cubrirse de la Supernova). */
    private void avisarTorres() {
        StringBuilder b = new StringBuilder();
        List<Ver.Torre> t = torres();
        for (int i = 0; i < t.size(); i++) {
            if (!caidas.contains(i)) {
                b.append(t.get(i).x()).append(',').append(t.get(i).z()).append(',').append(t.get(i).radio()).append(';');
            }
        }
        entityData.set(EN_PIE, b.toString());
    }

    /** Las torres que siguen en pie: {x del centro, z del centro, radio}. Se saben desde que alguien toma la cadena o él carga la Supernova. */
    public List<double[]> enPie() {
        List<double[]> r = new ArrayList<>();
        for (String s : entityData.get(EN_PIE).split(";")) {
            String[] q = s.split(",");
            if (q.length == 3) {
                r.add(new double[] {Integer.parseInt(q[0]) + 0.5, Integer.parseInt(q[1]) + 0.5, Integer.parseInt(q[2])});
            }
        }
        return r;
    }

    /** ¿Ya tiró esa torre? */
    public boolean caida(int torre) {
        return caidas.contains(torre);
    }

    public String resumen() {
        return String.format(java.util.Locale.ROOT, "END_DRAGON momento=%s vida=%.0f/%.0f fase=%d pos=%.1f,%.1f,%.1f cadena=%s portador=%d torres=%d", NOMBRES[momento()],
                getHealth(), getMaxHealth(), fase() + 1, getX(), getY(), getZ(), cadena != null, portador == null ? 0 : 1, caidas.size())
                + String.format(java.util.Locale.ROOT, " etapa=%d cuenta=%d marca=%s", etapa(), cuenta(), enLaMarca());
    }

    /** La cadena que cuelga (en el cliente también), o null. */
    public Cadena cadena() {
        return level().isClientSide() ? level().getEntity(entityData.get(CADENA)) instanceof Cadena c ? c : null : cadena;
    }

    private void empezar(int m) {
        pasar(m);
        switch (m) {
            case VUELA -> {
                angulo = Math.atan2(getZ(), getX());
                sentido = random.nextBoolean() ? 1 : -1;
            }
            case BAJA -> prepararBajada();
            case ENTRA -> prepararEntrada();
            case FLOTA -> {
                if (presa == null) {
                    presa = presa();
                }
                llegando = 0;
                plantado = null;
                playSonido("end_update:dragon.grunido", 4F, 0.9F);
            }
            case PICADO -> prepararPicada();
            case RAYO -> prepararRayo();
            case CURA -> {
                curaPendiente = false;
                curado = 0;
                llegando = 0;
                playSonido("end_update:dragon.rugido", 8F, 1.15F);
            }
            case NOVA -> {
                soltarCadena();
                avisarTorres();
                playSonido("end_update:dragon.grunido", 6F, 0.7F);
                // se avisa desde que sale hacia el centro, no hasta que llega: hay que alcanzar a leer y a correr
                entityData.set(CUENTA, f(T_NOVA));
                pinchos.forEach(Efecto::apagar);
                pinchos.clear();
            }
            case DERRIBADO, AGOTADO -> {
                soltarCadena();
                perdido = 0;
            }
            case LEVANTA -> {
                playAction("levanta");
                playSonido("end_update:dragon.grunido", 4F, 0.8F);
            }
            case DESPEGA -> {
                playAction("despega");
                playSonido("end_update:dragon.aleteo", 5F, 0.6F);
                Fx.shakeNear(this, 40, 0.5F, 14);
                paso = 0;
                vuelos++;
                curaPendiente |= fase() > 0 && vuelos % 2 == 0;
                for (Player p : level().players()) {
                    if (p.distanceTo(this) < 13 && Combate.blanco(this, p)) {
                        Combate.empujarDesde(p, position(), 1.6, 0.5);
                    }
                }
            }
            case ATERRIZA -> {
                double a = Math.atan2(getZ(), getX());
                ruta.clear();
                Vec3 p = piso(Math.cos(a) * 22, Math.sin(a) * 22);
                ruta.add(new Vec3(Math.cos(a) * 34, p.y + 16, Math.sin(a) * 34));
                ruta.add(p);
            }
            default -> {
            }
        }
    }

    /** Se va sin morir (nadie quedó peleando). */
    void irse() {
        apagarRayo();
        soltarCadena();
        discard();
    }

    private void playSonido(String id, float vol, float tono) {
        Combate.sonido(level(), position(), id, vol, tono);
    }

    // ------------------------------------------------------------------ cada tick

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide() && deathTime <= 0 && !isNoAi() && !showcasing()) {
            va++;
            ServerLevel l = (ServerLevel) level();
            if (tickCount % 20 == 0) {
                Pelea.sigue(getHealth() / getMaxHealth(), l);
            }
            for (ServerPlayer p : l.players()) {
                if (p.isDeadOrDying()) {
                    cayoAlguien = true;
                    Reglas.cayo(l, p);
                }
            }
            if (alguien(l)) {
                sinNadie = 0;
            } else if (!videoLimpio && ++sinNadie > 260) {
                // todos murieron o se fueron: la pelea vuelve a empezar desde la campana
                Pelea.reiniciar(this, l);
                return;
            }
            pensar(l);
            Ataque a = ataqueActual();
            if (efecto != null && efecto.tipo() == Efecto.LLAMA && (a == null || !a.id.equals("llamarada"))) {
                apagarRayo();           // le cortaron el fuego a la mitad
            }
            entityData.set(AGACHADO, a != null && (a.id.equals("mordida") || a.id.equals("llamarada")));
        }
        if (!level().isClientSide()) {
            derrumbar((ServerLevel) level());
        }
        acomodarPartes();
    }

    private void pensar(ServerLevel l) {
        switch (momento()) {
            case ENTRA -> entrar(l);
            case VUELA -> {
                if (!presentado && tickCount > 20 && hayPresa()) {
                    presentado = true;
                    if (EndUpdate.entrada()) {
                        empezar(ENTRA);
                        break;
                    }
                    entityData.set(LISTO, true);
                }
                angulo += sentido * f(PRISA_AIRE) / RADIO_VUELO;
                aire(new Vec3(Math.cos(angulo) * RADIO_VUELO, 92 + Math.sin(tickCount * 0.02) * 5, Math.sin(angulo) * RADIO_VUELO), 1.0, 0.07);
                if (va % 27 == 3) {
                    playSonido("end_update:dragon.aleteo", 5F, 0.8F);
                }
                if (va < f(DESCANSA) || !hayPresa()) {
                    break;
                }
                String plan = PLANES[Math.min(PLANES.length - 1, fase())];
                if (paso < plan.length()) {
                    switch (plan.charAt(paso++)) {
                        case 'p' -> empezar(PICADO);
                        case 'r' -> empezar(RAYO);
                        default -> {
                            playSonido("end_update:dragon.grunido", 7F, 1.2F);
                            Ataques.agujas(this, l, 4 + fase() * 2);
                            va = -20;
                        }
                    }
                    break;
                }
                if (curaPendiente && !novaPendiente && getHealth() < getMaxHealth() * (FASES.get(fase()).desde - 0.03F)) {
                    empezar(CURA);
                    break;
                }
                if (novaPendiente || fase() >= 3 || fase() == 2 && vuelos % 2 == 0) {
                    novaPendiente = false;
                    empezar(NOVA);
                    break;
                }
                if (caidas.size() >= torres().size() || fase() >= 3) {
                    sinAgarrar = 2;     // sin torres (o sin cadena) no hay en qué enredarlo: pelea en el suelo
                }
                empezar(sinAgarrar >= 2 ? ATERRIZA : BAJA);
            }
            case BAJA, ATERRIZA -> {
                if (ruta.isEmpty()) {
                    empezar(momento() == BAJA ? FLOTA : SUELO);
                    break;
                }
                Vec3 m = ruta.get(0);
                boolean ultimo = ruta.size() == 1;
                aire(m, ultimo ? 0.7 : 1.15, 0.11);
                if (position().distanceToSqr(m) < (ultimo ? 6 : 64) || va > 160) {
                    ruta.remove(0);
                    if (ruta.isEmpty() && momento() == ATERRIZA) {
                        sinAgarrar = 0;
                        golpeDeAterrizaje(5F, 0.5F);
                        empezar(SUELO);
                    }
                }
            }
            case FLOTA -> {
                if (videoQuieto != null) {
                    aire(videoQuieto, 0.3, 0.1);
                } else {
                    flotar(l);
                }
            }
            case FORCEJEO -> forcejear(l);
            case PICADO -> picada(l);
            case RAYO -> rayo(l);
            case NOVA -> nova(l);
            case CURA -> curarse(l);
            case TIRON -> tiron(l);
            case CAE -> {
                double k = Math.min(1, va / (double) T_CAE);
                Vec3 p = desde.lerp(hasta, k).add(0, Math.sin(k * Math.PI) * 3.5 * (1 - k), 0);
                ir(p);
                if (va >= T_CAE) {
                    estrellarse(l);
                }
            }
            case DERRIBADO, AGOTADO -> {
                suelo(null, 0);
                if (va % 9 == 0) {
                    l.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, getX(), getY() + 3, getZ(), 6, 3, 1, 3, 0.1);
                }
                boolean harto = perdido >= getMaxHealth() * topeCaido() - 0.5F || enLaMarca();
                if (!videoLimpio && harto && va > 24 || va > (videoLimpio ? 600 : momento() == DERRIBADO ? f(T_DERRIBADO) : trasNova ? T_TRAS_NOVA : T_AGOTADO)) {
                    empezar(LEVANTA);
                }
            }
            case LEVANTA -> {
                suelo(null, 0);
                if (va > T_LEVANTA) {
                    empezar(SUELO);
                }
            }
            case SUELO -> {
                LivingEntity t = getTarget();
                if (t == null && va % 20 == 1) {
                    setTarget(presa());
                }
                turnarse(t);
                boolean libre = !videoLimpio && ataqueActual() == null && !entrando() && !enLaMarca();
                suelo(libre ? t : null, 0.24 * PRISA[Math.min(2, fase())]);
                if (libre && (va > f(T_SUELO) || t == null && va > 100 || novaPendiente && va > 60)) {
                    empezar(DESPEGA);
                }
            }
            case DESPEGA -> {
                if (va > 9) {
                    ir(rodea(position().add(Combate.adelante(getYRot()).scale(0.35)).add(0, 0.75, 0)));
                    vel = Combate.adelante(getYRot()).scale(0.5).add(0, 0.6, 0);
                }
                if (va >= T_DESPEGA) {
                    empezar(VUELA);
                }
            }
            default -> {
            }
        }
        int m = momento();
        // (en la entrada, la cadena sale cuando ya está en el centro: en la caída se le venía a la cara)
        boolean larga = m == VUELA || m == ENTRA && va > T_CENTRO + 3 || m == BAJA || m == FLOTA || m == FORCEJEO || m == TIRON || m == PICADO || m == RAYO || m == CURA || m == CAE && !agotado || videoCadena && m == SUELO;
        if (videoRompe > 0 && --videoRompe == 0) {
            videoRevienta(l);
            videoCadena = false;
        }
        if (larga && (fase() < 3 || videoRompe > 0)) {
            moverCadena(l);
        } else {
            soltarCadena();
        }
        if (m != RAYO && !rayos.isEmpty()) {
            apagarRayo();               // algo lo interrumpió a medio rayo
        }
        if (m != CURA && !curas.isEmpty()) {
            curas.forEach(Efecto::apagar);
            curas.clear();
        }
        if (!videoLimpio) {
            peligros(l, m);
        }
        if (m != NOVA && cuenta() != 0) {
            entityData.set(CUENTA, 0);
        }
    }

    /** ¿Queda alguien en el End que pueda pelear? (mirando desde el modo creativo también cuenta) */
    private boolean alguien(ServerLevel l) {
        for (Player p : l.players()) {
            if (p.isAlive() && !p.isSpectator() && Math.hypot(p.getX(), p.getZ()) < 260) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ moverse

    /** Se pone ahí y mira hacia donde se movió. */
    private void ir(Vec3 p) {
        setDeltaMovement(Vec3.ZERO);
        setPos(p.x, p.y, p.z);
    }

    /** Vuela hacia un punto: acelera y gira poco a poco, como algo muy pesado. */
    private void aire(Vec3 meta, double rapidez, double giro) {
        Vec3 d = meta.subtract(position());
        double lejos = d.length();
        Vec3 quiere = lejos < 0.01 ? Vec3.ZERO : d.scale(Math.min(rapidez, lejos * 0.25) / lejos);
        vel = vel.add(quiere.subtract(vel).scale(giro));
        if (momento() == FORCEJEO) {
            ir(position().add(vel));        // (atado a la torre tiene que poder pegársele)
        } else {
            Vec3 a = position().add(vel), b = rodea(a);
            if (b != a) {
                // una torre en el camino: le da la vuelta por el lado que le queda más cerca
                Vec3 fuera = new Vec3(b.x - a.x, 0, b.z - a.z);
                Vec3 lado = new Vec3(-fuera.z, 0, fuera.x);
                if (lado.lengthSqr() > 1.0E-6) {
                    lado = lado.normalize();
                    vel = vel.add(lado.scale((lado.x * d.x + lado.z * d.z >= 0 ? 0.16 : -0.16)));
                }
            }
            double piso = piso(b.x, b.z).y;
            ir(b.y < piso ? new Vec3(b.x, piso, b.z) : b);
        }
        if (vel.horizontalDistanceSqr() > 0.0025) {
            girar((float) Math.toDegrees(Math.atan2(-vel.x, vel.z)), 7F);
        }
    }

    /** Ese mismo punto, o el más cercano que no quede adentro de una torre que siga en pie (contando su cuerpo). */
    private Vec3 rodea(Vec3 p) {
        List<Ver.Torre> t = torres();
        for (int i = 0; i < t.size(); i++) {
            Ver.Torre s = t.get(i);
            double dx = p.x - s.x() - 0.5, dz = p.z - s.z() - 0.5, r = Math.hypot(dx, dz), deja = s.radio() + (momento() == FLOTA ? 5.5 : 7.5);
            if (r < deja && r > 0.01 && p.y < s.alto() + 7 && !caidas.contains(i)) {
                return new Vec3(s.x() + 0.5 + dx / r * deja, p.y, s.z() + 0.5 + dz / r * deja);
            }
        }
        return p;
    }

    private void girar(float yaw, float maximo) {
        float y = Mth.approachDegrees(getYRot(), yaw, maximo);
        setYRot(y);
        yBodyRot = y;
        yHeadRot = y;
    }

    private double alto(double x, double z) {
        int h = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        return h < 40 ? -1 : h;
    }

    /** El piso de la isla en ese lugar, sin contar las torres (si ahí no hay isla, la altura de siempre). */
    private Vec3 piso(double x, double z) {
        double h = alto(x, z);
        return new Vec3(x, h < 0 ? 62 : Math.min(h, 74), z);
    }

    /** Sobre el suelo: camina hacia {@code t} (si hay) y sube y baja con el terreno, sin atorarse. */
    private void suelo(LivingEntity t, double rapidez) {
        double x = getX(), z = getZ();
        if (t != null) {
            girar(Combate.giro(position(), t.position()), 4.5F);
            double lejos = Math.hypot(t.getX() - x, t.getZ() - z);
            float falta = Math.abs(Mth.wrapDegrees(Combate.giro(position(), t.position()) - getYRot()));
            if (lejos > 8.5 && falta < 60) {
                Vec3 a = Combate.adelante(getYRot()).scale(rapidez);
                x += a.x;
                z += a.z;
            }
        }
        // no pisa el portal del centro ni se mete en una torre
        double r = Math.hypot(x, z);
        if (r < 9 && r > 0.01) {
            x *= 9 / r;
            z *= 9 / r;
        }
        List<Ver.Torre> torres = torres();
        for (int i = 0; i < torres.size(); i++) {
            Ver.Torre s = torres.get(i);
            double dx = x - s.x(), dz = z - s.z(), d = Math.hypot(dx, dz), deja = s.radio() + 5.5;
            if (!caidas.contains(i) && d < deja && d > 0.01) {
                x = s.x() + dx / d * deja;
                z = s.z() + dz / d * deja;
            }
        }
        double h = alto(x, z);
        if (h < 0) {
            x = getX();
            z = getZ();
            h = getY();
        }
        double y = getY() + Mth.clamp(h - getY(), -0.5, 0.35);
        ir(new Vec3(x, y, z));
        vel = Vec3.ZERO;
    }

    private List<Ver.Torre> torres() {
        return level() instanceof ServerLevel l ? Ver.torres(l) : List.of();
    }

    // ------------------------------------------------------------------ el cielo

    /** Quiénes faltan de recibir su atención en esta ronda, y el último que la tuvo. */
    private final List<java.util.UUID> turnos = new ArrayList<>();
    private java.util.UUID ultima;
    private int golpes, siguiendo;
    private boolean atacaba;

    private boolean hayPresa() {
        for (Player p : level().players()) {
            if (Combate.blanco(this, p) && Math.hypot(p.getX(), p.getZ()) < 90) {
                return true;
            }
        }
        return false;
    }

    /**
     * A quién le toca. Les va dando turno a todos (en desorden, y nunca dos veces seguidas al mismo si hay más), pero de repente regresa con
     * cualquiera: nadie puede confiarse porque ya le tocó.
     */
    private ServerPlayer presa() {
        List<ServerPlayer> l = presas();
        if (l.size() > 1) {
            l.removeIf(p -> p.getUUID().equals(ultima));
        }
        if (l.isEmpty()) {
            return null;
        }
        ServerPlayer toca = null;
        if (random.nextInt(4) > 0) {
            for (int vuelta = 0; vuelta < 2 && toca == null; vuelta++) {
                for (ServerPlayer p : l) {
                    if (turnos.contains(p.getUUID())) {
                        toca = p;
                        break;
                    }
                }
                if (toca == null) {
                    turnos.clear();
                    for (ServerPlayer p : presas()) {
                        turnos.add(p.getUUID());
                    }
                }
            }
        }
        toca = toca == null ? l.get(0) : toca;
        turnos.remove(toca.getUUID());
        ultima = toca.getUUID();
        return toca;
    }

    /** (Pruebas) A quién le tocaría ahora. */
    public ServerPlayer probarTurno() {
        return presa();
    }

    /** De pie, cambia de enemigo cada uno o dos ataques; y si persigue a alguien que no se deja alcanzar, se va contra el que tenga más cerca. */
    private void turnarse(LivingEntity t) {
        boolean ataca = ataqueActual() != null;
        siguiendo = ataca || t == null ? 0 : siguiendo + 1;
        if (atacaba && !ataca && --golpes <= 0) {
            golpes = 1 + random.nextInt(2);
            setTarget(presa());
        } else if (siguiendo > 90) {
            siguiendo = 0;
            ServerPlayer cerca = null;
            for (ServerPlayer p : presas()) {
                cerca = cerca == null || p.distanceToSqr(this) < cerca.distanceToSqr(this) ? p : cerca;
            }
            if (cerca != null) {
                setTarget(cerca);
            }
        }
        atacaba = ataca;
    }

    /** Hacia dónde queda, visto desde el centro, el jugador al que mira al llegar (la cámara se pone de ese lado). */
    public float anguloDeEntrada() {
        return entityData.get(ORILLA);
    }

    /**
     * El portal, contado desde el piso del centro y con el jugador hacia +x: enfrente de él, entre dos torres y más alto que ellas. Mira hacia abajo,
     * a donde está la cámara.
     */
    private static final Vec3 PORTAL = new Vec3(-30, 57, 0), FRENTE = new Vec3(0.707, -0.707, 0);
    /** Qué tan adentro empieza. */
    private static final double HONDO = 50;

    private static Vec3 girado(Vec3 q, float angulo) {
        double co = Math.cos(angulo), se = Math.sin(angulo);
        return new Vec3(q.x * co - q.z * se, q.y, q.x * se + q.z * co);
    }

    public static Vec3 portal(float angulo) {
        return girado(PORTAL, angulo);
    }

    /** Hacia dónde da la cara el portal. */
    public static Vec3 frenteDelPortal(float angulo) {
        return girado(FRENTE, angulo);
    }

    /**
     * Dónde va en ese tick de la entrada (visto desde el centro del piso, ya girado hacia el jugador). Siempre viene de frente: sale del fondo
     * del portal, se queda en la boca y se deja caer por en medio de dos torres. Nunca cruza el piso ni una torre.
     */
    public static Vec3 caminoDeEntrada(double tick, float angulo) {
        // (sus pies van más abajo que el centro del portal: su cuerpo es el que queda en medio)
        Vec3 boca = PORTAL.add(FRENTE.scale(7)).add(0, -6, 0), q;
        if (tick <= T_BOCA) {
            double k = Mth.clamp((tick - T_SALE) / (T_BOCA - T_SALE), 0, 1);
            q = boca.add(FRENTE.scale(-(HONDO + 7) * Math.pow(1 - k, 1.35)));
        } else if (tick <= T_CAIDA) {
            double k = (tick - T_BOCA) / (T_CAIDA - T_BOCA);
            q = boca.add(0, Math.sin(k * Math.PI) * 2.2, 0);
        } else {
            double k = Mth.clamp((tick - T_CAIDA) / (T_CENTRO - T_CAIDA), 0, 1), u = k * k * (2.2 - 1.2 * k);
            // primero se despega un poco, luego cae casi derecho y al final frena
            Vec3 c1 = boca.add(9, 2, 0), c2 = new Vec3(-13, 10, 0), fin = new Vec3(0, 9, 0);
            q = boca.scale((1 - u) * (1 - u) * (1 - u)).add(c1.scale(3 * u * (1 - u) * (1 - u))).add(c2.scale(3 * u * u * (1 - u))).add(fin.scale(u * u * u));
        }
        return girado(q, angulo);
    }

    /** ¿Todavía no sale de la grieta? (no se dibuja) */
    public boolean oculto() {
        return !listo() && deathTime <= 0 && (momento() == VUELA || momento() == ENTRA && etapa() == 0);
    }

    /** Se abre el cielo: elige desde dónde llega para caer de frente al jugador, por el hueco entre dos torres. */
    private void prepararEntrada() {
        ServerPlayer p = presa();
        double a = p == null ? 0 : Math.atan2(p.getZ(), p.getX());
        // hay una torre cada 36 grados: el hueco queda a la mitad, y el de enfrente también
        anguloEntrada = Math.toRadians(Math.floor(Math.toDegrees(a) / 36) * 36 + 18);
        entityData.set(ORILLA, (float) anguloEntrada);
        presentado = true;
        Vec3 c = new Vec3(0, piso(12, 0).y, 0), q = c.add(caminoDeEntrada(0, (float) anguloEntrada)), portal = c.add(portal((float) anguloEntrada));
        ir(q);
        vel = Vec3.ZERO;
        float mira = Combate.giro(new Vec3(portal.x, 0, portal.z), Vec3.ZERO);
        setYRot(mira);
        yBodyRot = mira;
        yHeadRot = mira;
        Efecto.cielo(this, portal, T_CENTRO + 14, (float) anguloEntrada);
        q = portal;
        for (Player o : level().players()) {
            if (o instanceof ServerPlayer s && Combate.blanco(this, s) && Math.hypot(s.getX(), s.getZ()) < 140) {
                // nadie muere por ver la entrada
                s.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, T_ENTRA + 20, 4, false, false, false));
                Vec3 d = q.subtract(s.position()).normalize().scale(24);
                Combate.sonido(level(), s.position().add(d), "end_update:nova.carga", 3F, 0.55F);
                Fx.shake(s, 0.22F, T_ROMPE);
            }
        }
    }

    private void entrar(ServerLevel l) {
        Vec3 c = new Vec3(0, piso(12, 0).y, 0);
        float a = (float) anguloEntrada;
        Vec3 portal = c.add(portal(a));
        for (int i = 0; i < T_TRUENOS.length; i++) {
            if (va == T_TRUENOS[i]) {
                for (ServerPlayer s : l.players()) {
                    // (se oye del lado del portal, y cada vez más cerca)
                    Vec3 d = portal.subtract(s.position()).normalize().scale(30 - i * 1.6);
                    Combate.sonido(l, s.position().add(d), "end_update:rayo.golpe", 2F, 0.62F + random.nextFloat() * 0.2F);
                    if (va < T_ROMPE) {
                        Combate.sonido(l, s.position().add(d), "end_update:cristal.rompe", 3F, 0.42F + i * 0.05F);
                    }
                    Fx.shake(s, 0.25F + i * 0.05F, 9);
                }
            }
        }
        if (va > 12 && va < T_BOCA && va % 2 == 0) {
            // el portal jala lo que hay en el piso
            for (int i = 0; i < 5; i++) {
                double w = random.nextDouble() * Math.PI * 2, r = 4 + random.nextDouble() * 26;
                Vec3 q = piso(Math.cos(w) * r, Math.sin(w) * r), u = portal.subtract(q).normalize().scale(0.35 + 0.5 * va / T_BOCA);
                l.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, q.x, q.y + 0.4, q.z, 0, u.x, u.y, u.z, 1);
                l.sendParticles(net.minecraft.core.particles.ParticleTypes.REVERSE_PORTAL, q.x, q.y + 0.3, q.z, 3, 0.8, 0.2, 0.8, 0.08);
            }
        }
        if (va == T_ROMPE) {
            for (ServerPlayer s : l.players()) {
                Vec3 d = s.position().add(portal.subtract(s.position()).normalize().scale(16));
                Combate.sonido(l, d, "end_update:cristal.rompe", 4F, 0.5F);
                Combate.sonido(l, d, "end_update:campana.rompe", 4F, 0.62F);
                Combate.sonido(l, d, "end_update:nova.estalla", 4F, 0.85F);
                Fx.shake(s, 1.15F, 26);
                Fx.flash(s, 0x58E9DCFF, 9);
            }
        }
        if (va == T_ROMPE + 6) {
            for (ServerPlayer s : l.players()) {
                Combate.sonido(l, s.position().add(portal.subtract(s.position()).normalize().scale(24)), "end_update:dragon.grunido", 4F, 0.5F);
            }
        }
        if (va < T_SALE) {
            return;
        }
        if (va <= T_CENTRO) {
            int e = va < T_BOCA ? 1 : va < T_CAIDA ? 4 : 2;
            if (etapa() != e) {
                entityData.set(ETAPA, e);
                playSonido(e == 1 ? "end_update:dragon.aleteo" : e == 4 ? "end_update:dragon.rugido" : "end_update:dragon.picada", 14F, e == 4 ? 0.78F : 0.9F);
                if (e == 4) {
                    for (ServerPlayer s : l.players()) {
                        Fx.shake(s, 0.9F, 30);
                    }
                }
            }
            Vec3 antes = position(), q = c.add(caminoDeEntrada(va, a));
            ir(q);
            vel = q.subtract(antes);
            float mira = Combate.giro(new Vec3(portal.x, 0, portal.z), Vec3.ZERO);
            setYRot(mira);
            yBodyRot = mira;
            yHeadRot = mira;
            if (va % 20 == 8 && e != 2) {
                playSonido("end_update:dragon.aleteo", 12F, 0.75F);
            }
            if (va == T_CENTRO) {
                // frena de golpe encima de la campana: el puro aire de las alas la hace pedazos
                entityData.set(ETAPA, 3);
                Pelea.romperCampana(l);
                playSonido("end_update:dragon.pisoton", 9F, 0.8F);
                Efecto.choque(this, c.add(0, 0.1, 0), 15F);
                Efecto.onda(this, c.add(0, 0.2, 0), 1.1F, 44F, 0);
                for (ServerPlayer s : l.players()) {
                    if (s.distanceTo(this) < 160) {
                        Fx.shake(s, 1.1F, 18);
                    }
                }
            }
            return;
        }
        ir(new Vec3(0, c.y + 9 + Math.sin((va - T_CENTRO) * 0.33) * 0.5, 0));
        vel = Vec3.ZERO;
        if (va % 21 == 5) {
            playSonido("end_update:dragon.aleteo", 6F, 0.75F);
        }
        if (va == T_CENTRO + 16) {
            playSonido("end_update:dragon.rugido", 12F, 0.9F);
            entityData.set(LISTO, true);
            for (Player q : l.players()) {
                if (q instanceof ServerPlayer sp && q.distanceTo(this) < 160) {
                    Fx.shake(sp, 1F, 46);
                    Fx.titleAxelis(sp, getDisplayName(), t("pista"), 0xC77CFF);
                }
            }
        }
        if (va >= T_ENTRA) {
            for (Player q : l.players()) {
                // (aquí y no al tocar la campana: el aviso taparía la barra justo cuando sale)
                if (q instanceof ServerPlayer sp && !q.isSpectator() && q.distanceTo(this) < 160) {
                    EndUpdate.logro(sp, "campana");
                }
            }
            empezar(VUELA);
        }
    }

    // ------------------------------------------------------------------ los ataques del aire

    /** De dónde sale su fuego y su rayo. */
    private Vec3 boca() {
        return cabeza.position().add(Combate.adelante(getYRot()).scale(1.6)).add(0, 0.9, 0);
    }

    /** Elige por dónde se va a lanzar: una recta larga que pase sobre el jugador y no choque con ninguna torre. */
    private void prepararPicada() {
        presa = presa();
        if (presa == null) {
            empezar(VUELA);
            return;
        }
        Vec3 p = piso(presa.getX(), presa.getZ());
        double base = Math.atan2(getZ() - p.z, getX() - p.x), mejor = base, libre = -1;
        for (int i = 0; i < 20; i++) {
            double a = base + (i % 2 == 0 ? 1 : -1) * (i / 2) * 0.157, d = 99;
            for (double k = -44; k <= 50; k += 3) {
                for (int n = 0; n < torres().size(); n++) {
                    Ver.Torre s = torres().get(n);
                    if (!caidas.contains(n)) {
                        d = Math.min(d, Math.hypot(p.x + Math.cos(a) * k - s.x(), p.z + Math.sin(a) * k - s.z()) - s.radio());
                    }
                }
            }
            if (Math.min(d, 6) > libre + 0.5) {
                libre = Math.min(d, 6);
                mejor = a;
            }
        }
        Vec3 d = new Vec3(Math.cos(mejor), 0, Math.sin(mejor));
        picaA = p.add(d.scale(50)).add(0, 20, 0);
        picaB = p.add(d.scale(-46)).add(0, 16, 0);
        tocados.clear();
        playSonido("end_update:dragon.grunido", 7F, 1.1F);
    }

    /** Se coloca lejos, marca el camino y pasa a toda velocidad rozando el piso. */
    private void picada(ServerLevel l) {
        if (picaA == null) {
            empezar(VUELA);
            return;
        }
        Vec3 d = new Vec3(picaB.x - picaA.x, 0, picaB.z - picaA.z);
        double todo = d.length();
        d = d.scale(1 / todo);
        float mira = Combate.giro(picaA, picaB);
        switch (etapa()) {
            case 0 -> {
                aire(picaA, 1.45 * f(PRISA_AIRE), 0.10);
                if (position().distanceToSqr(picaA) < 49 || va > 90) {
                    etapa(1);
                    Vec3 o = new Vec3(picaA.x, picaA.y - 20, picaA.z);
                    Aviso.linea(l, o, mira, (float) todo, 8.4F, 32).encendido().color(Ataques.BRASA).sonido("", 0, 1).particulas("").lanzar();
                    playSonido("end_update:dragon.picada", 9F, 1F);
                }
            }
            case 1 -> {
                aire(picaA.add(0, Math.sin(va * 0.3) * 0.5, 0), 0.5, 0.2);
                girar(mira, 12F);
                if (va > 27) {
                    etapa(2);
                }
            }
            default -> {
                double corre = 2.35 * (0.5 + 0.5 * f(PRISA_AIRE)), k = va * corre / todo, bajo = 20 - 18.2 * Math.sin(Math.PI * Math.min(1, k * 0.96 + 0.02));
                Vec3 q = picaA.add(d.scale(va * corre)), suelo = piso(q.x, q.z);
                double y = Math.max(suelo.y + 1.6, picaA.y - 20 + bajo);
                Vec3 antes = position();
                ir(new Vec3(q.x, Mth.lerp(0.6, getY(), y), q.z));
                vel = position().subtract(antes).scale(0.6);
                girar(mira, 20F);
                if (getY() - suelo.y < 7) {
                    l.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, q.x, suelo.y + 0.4, q.z, 14, 2.5, 0.2, 2.5, 0.12);
                    if (fase() >= 1 && va % 3 == 0) {
                        Efecto.fuego(this, suelo, 2.1F, 90, 3);
                    }
                    if (va % 12 == 6) {
                        grieta(suelo);
                    }
                    for (Player p : l.players()) {
                        if (Combate.blanco(this, p) && !tocados.contains(p.getUUID()) && Math.hypot(p.getX() - q.x, p.getZ() - q.z) < 4.7 && Math.abs(p.getY() - getY()) < 6) {
                            tocados.add(p.getUUID());
                            pegar(p, 19);
                            Plat.push(p, d.x * 1.8, 0.95, d.z * 1.8);
                            Fx.shakeNear(p, 1, 1F, 14);
                        }
                    }
                    if (va % 6 == 0) {
                        Fx.shakeNear(this, 26, 0.7F, 10);
                    }
                }
                if (k >= 1) {
                    empezar(VUELA);
                }
            }
        }
    }

    private void prepararRayo() {
        presa = presa();
        if (presa == null) {
            empezar(VUELA);
            return;
        }
        // se planta del otro lado del centro, alto, con la isla enfrente
        double a = Math.atan2(presa.getZ(), presa.getX()) + Math.PI + (random.nextDouble() - 0.5) * 1.2;
        picaA = new Vec3(Math.cos(a) * 30, piso(Math.cos(a) * 30, Math.sin(a) * 30).y + 21, Math.sin(a) * 30);
        for (Ver.Torre s : torres()) {
            // nunca dentro de una torre
            double dx = picaA.x - s.x(), dz = picaA.z - s.z(), lejos = Math.hypot(dx, dz), deja = s.radio() + 9;
            if (lejos < deja) {
                picaA = new Vec3(s.x() + dx / Math.max(0.1, lejos) * deja, picaA.y, s.z() + dz / Math.max(0.1, lejos) * deja);
            }
        }
    }

    /** Los rayos persiguen por el piso, cada uno a un jugador (si faltan jugadores, varios al mismo); las torres y las paredes los detienen. */
    private void rayo(ServerLevel l) {
        if (picaA == null || etapa() == 0 && !hayPresa()) {
            apagarRayo();
            empezar(VUELA);
            return;
        }
        if (videoSitio != null) {
            picaA = videoSitio.get();
        }
        aire(picaA.add(0, Math.sin(tickCount * 0.3) * 0.5, 0), etapa() == 0 ? 1.3 * f(PRISA_AIRE) : 0.4, 0.12);
        if (va % 19 == 4) {
            playSonido("end_update:dragon.aleteo", 5F, 0.8F);
        }
        if (etapa() == 0) {
            if (videoEspera) {
                return;
            }
            if (position().distanceToSqr(picaA) < 12 || va > 90) {
                encenderRayos();
            }
            return;
        }
        Vec3 medio = Vec3.ZERO;
        for (Rayo r : rayos) {
            medio = medio.add(r.fin.scale(1.0 / rayos.size()));
        }
        girar(Combate.giro(position(), medio), 5F);
        if (va == AVISA_RAYO) {
            playSonido("end_update:rayo.dispara", 8F, 1F);
        }
        boolean alguno = false;
        for (Rayo r : rayos) {
            alguno |= seguir(l, r);
        }
        if (va > AVISA_RAYO && va % 9 == 0) {
            Fx.shakeNear(this, 40, 0.1F, 4);
        }
        if (va > AVISA_RAYO + (videoSitio != null ? 190 : 90) || !alguno) {
            if (va > AVISA_RAYO) {
                rayos.forEach(r -> grieta(r.fin));
            }
            apagarRayo();
            empezar(VUELA);
        }
    }

    private void encenderRayos() {
        List<ServerPlayer> quienes = presas();
        if (quienes.isEmpty()) {
            empezar(VUELA);
            return;
        }
        etapa(1);
        int n = f(RAYOS);
        double giro = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            Rayo r = new Rayo();
            r.presa = quienes.get(i % quienes.size());
            r.cual = i;
            int repite = i / quienes.size();
            // el primero va derecho hacia su jugador; los demás del mismo jugador lo rodean de lejos y le cierran el paso: siempre queda por dónde salir
            r.prisa = (0.205 + 0.02 * fase()) * (repite == 0 ? 1 : 0.9);
            r.aparte = repite == 0 ? 0 : 7 + 1.4 * ((repite - 1) % 2);
            r.lado = giro + i * Math.PI * 2 / n;
            if (videoSitio != null) {
                r.lado = Math.atan2(getZ() - r.presa.getZ(), getX() - r.presa.getX());
            }
            double lejos = videoSitio != null ? 8 : 12 + repite * 1.5;
            r.fin = piso(r.presa.getX() + Math.cos(r.lado) * lejos, r.presa.getZ() + Math.sin(r.lado) * lejos);
            r.luz = Efecto.rayo(this, boca(), r.fin, AVISA_RAYO, AVISA_RAYO + (videoSitio != null ? 195 : 95), i);
            rayos.add(r);
        }
        playSonido("end_update:rayo.carga", 7F, 1F);
    }

    /** Mueve un rayo hacia su presa y quema lo que toca. */
    private boolean seguir(ServerLevel l, Rayo r) {
        if (!r.presa.isAlive() || r.presa.level() != l || r.presa.isSpectator()) {
            ServerPlayer otro = presa();
            if (otro == null) {
                return false;
            }
            r.presa = otro;
        }
        // (los que rodean van dando la vuelta despacio)
        double vuelta = r.lado + va * 0.012;
        Vec3 q = r.presa.position().add(Math.cos(vuelta) * r.aparte, 0, Math.sin(vuelta) * r.aparte), d = new Vec3(q.x - r.fin.x, 0, q.z - r.fin.z);
        double prisa = va < AVISA_RAYO ? 0.10 : r.prisa, lejos = d.length();
        if (lejos > 0.05) {
            Vec3 n = r.fin.add(d.scale(Math.min(prisa, lejos) / lejos));
            r.fin = piso(n.x, n.z);
        }
        Vec3 o = boca(), hacia = r.fin.subtract(o).normalize();
        var c = l.clip(new net.minecraft.world.level.ClipContext(o, r.fin.add(hacia.scale(3)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, this));
        Vec3 fin = c.getLocation();
        if (r.luz != null) {
            r.luz.setPos(o.x, o.y, o.z);
            r.luz.hasta(fin);
        }
        if (va > AVISA_RAYO) {
            if (va % 8 == r.cual) {
                // (los que rodean caen inclinados y pasan por encima de él: esos solo queman a quien se les mete)
                Ataques.alLargo(this, o, fin, r.aparte == 0 ? 1.6 : 1.1, r.aparte == 0 ? 5 : 3);
            }
            if (va % 2 == 0) {
                l.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, fin.x, fin.y + 0.3, fin.z, 3, 0.4, 0.2, 0.4, 0.12);
            }
            if (va % 9 == 0 && fin.distanceTo(r.fin) < 2.5) {
                Efecto.fuego(this, r.fin, 1.6F, 80, 3);
            }
        }
        return true;
    }

    public static final int AVISA_RAYO = 30;

    /** (Pruebas) Cuántos rayos tiene encendidos y a cuántas personas distintas siguen. */
    public String resumenRayos() {
        return rayos.size() + " rayos, " + rayos.stream().map(r -> r.presa).distinct().count() + " presas; " + grietas.size() + " grietas, " + pinchos.size() + " pinchos";
    }

    /** Todos los que están peleando, en desorden. */
    private List<ServerPlayer> presas() {
        List<ServerPlayer> l = new ArrayList<>();
        for (Player p : level().players()) {
            if (p instanceof ServerPlayer sp && Combate.blanco(this, sp) && Math.hypot(sp.getX(), sp.getZ()) < 90) {
                l.add(sp);
            }
        }
        java.util.Collections.shuffle(l, new java.util.Random(random.nextLong()));
        return l;
    }

    /** De dónde sale un cristal: la mitad de cada ala (1 y 2). */
    Vec3 sale(int cual) {
        Parte a = cual == 1 ? alaI : alaD;
        Vec3 fuera = new Vec3(a.getX() - getX(), 0, a.getZ() - getZ());
        return a.position().add(fuera.scale(0.55)).add(0, 1.6, 0);
    }

    // ------------------------------------------------------------------ lo que deja en el piso

    /** ¿Se puede dejar algo ahí? Nunca junto a una torre (ahí se cubren), ni en el portal, ni fuera de la isla. */
    private boolean despejado(Vec3 p, double cerca) {
        if (Math.hypot(p.x, p.z) < 9 || alto(p.x, p.z) < 0 || Math.abs(alto(p.x, p.z) - p.y) > 3) {
            return false;
        }
        for (Ver.Torre s : torres()) {
            if (Math.hypot(p.x - s.x(), p.z - s.z()) < s.radio() + cerca) {
                return false;
            }
        }
        return true;
    }

    /** El piso se queda abierto y ardiendo hasta que cambie la fase (o hasta que haya demasiadas: entonces se apaga la más vieja). */
    void grieta(Vec3 p) {
        if (!despejado(p, 8)) {
            return;
        }
        grietas.removeIf(Entity::isRemoved);
        for (Efecto e : grietas) {
            if (e.position().distanceTo(p) < 6) {
                return;
            }
        }
        grietas.add(Efecto.grieta(this, p, 2.0F + random.nextFloat() * 0.9F));
        while (grietas.size() > f(GRIETAS)) {
            grietas.remove(0).apagar();
        }
    }

    /** Desde la segunda fase, cada tanto brotan pinchos cerca de los jugadores y se quedan un rato: hay que fijarse dónde se pisa. */
    private void peligros(ServerLevel l, int m) {
        if (f(CADA_PINCHOS) == 0 || m == ENTRA || m == NOVA || m == CAE || m == DERRIBADO || m == AGOTADO || m == LEVANTA || m == FORCEJEO || entrando() || --faltaPinchos > 0) {
            return;
        }
        faltaPinchos = f(CADA_PINCHOS) + random.nextInt(60);
        brotar(l);
    }

    public void brotar(ServerLevel l) {
        pinchos.removeIf(Entity::isRemoved);
        List<ServerPlayer> quienes = presas();
        for (ServerPlayer p : quienes.subList(0, Math.min(4, quienes.size()))) {
            // una hilera curva que le corta el paso, un poco adelante de donde va
            Vec3 v = new Vec3(p.getX() - p.xo, 0, p.getZ() - p.zo).scale(14);
            double a = v.lengthSqr() > 0.2 ? Math.atan2(v.z, v.x) : random.nextDouble() * Math.PI * 2, lejos = 5 + random.nextDouble() * 3;
            Vec3 c = p.position().add(v);
            int n = 5 + fase();
            for (int i = 0; i < n && pinchos.size() < 30; i++) {
                double b = a + (i - (n - 1) / 2.0) * 2.1 / lejos, r = lejos + (random.nextDouble() - 0.5) * 1.4;
                Vec3 q = Combate.alSuelo(l, c.add(Math.cos(b) * r, 2.5, Math.sin(b) * r));
                if (!despejado(q, 6)) {
                    continue;
                }
                int ticks = 28 + i * 2;
                pinchos.add(Efecto.pincho(this, q, ticks, 1.5F + random.nextFloat() * 1.5F, 260 + random.nextInt(80)));
                Aviso.circulo(l, q, 1.2F, ticks).encendido().color(Ataques.marca(this)).dano(this, dano(7)).empuje(0.3, 0.45).sonido("", 0, 1).particulas("").lanzar();
            }
        }
    }

    private void apagarRayo() {
        for (Rayo r : rayos) {
            if (r.luz != null) {
                r.luz.discard();
            }
        }
        rayos.clear();
        if (efecto != null) {
            efecto.discard();
            efecto = null;
        }
    }

    /** Su fuego, de pie: barre de lado a lado y el piso se queda ardiendo. Lo detiene cualquier cosa sólida. */
    void llamarada(int k) {
        if (!(level() instanceof ServerLevel l)) {
            return;
        }
        if (k < 22 || k > 60) {
            if (k == 61 && efecto != null) {
                grieta(piso(efecto.hasta().x, efecto.hasta().z));
            }
            if (k > 60) {
                apagarRayo();
            }
            return;
        }
        float giro = getYRot() + (float) (-34 * Math.sin((k / 20.0 - 1.1) * 2.5));
        Vec3 dir = Combate.adelante(giro), o = position().add(Combate.adelante(getYRot()).scale(8.0)).add(0, 3.4, 0);
        Vec3 meta = Combate.alSuelo(l, position().add(dir.scale(21)).add(0, 3, 0));
        var c = l.clip(new net.minecraft.world.level.ClipContext(o, meta, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this));
        Vec3 fin = c.getLocation();
        if (efecto == null || efecto.isRemoved()) {
            efecto = Efecto.llama(this, o, fin, 48);
            playSonido("end_update:dragon.llama", 4F, 1F);
        }
        efecto.setPos(o.x, o.y, o.z);
        efecto.hasta(fin);
        if (k % 5 == 0) {
            Ataques.alLargo(this, o, fin, 2.1, 5);
        }
        if (k % 4 == 0) {
            double r = 8 + random.nextDouble() * (Math.max(9, o.distanceTo(fin)) - 2);
            Efecto.fuego(this, Combate.alSuelo(l, position().add(dir.scale(r)).add(0, 3, 0)), 1.5F, 90, 3);
        }
    }

    // ------------------------------------------------------------------ los cristales que lo curan

    /** Cuántos cristales manda al cielo por cada jugador y lo más que pueden ser, y cuánto duran arriba. */
    static final int CURAS = 3, CURAS_MAX = 15, T_CURA = 440, T_BAJAN = 250;
    /** Lo que se cura por segundo con todos enteros (si rompen la mitad, la mitad), y lo más que se puede curar cada vez (partes de su vida). */
    static final float SE_CURA = 0.0021F, TOPE_CURA = 0.04F;
    private int mando;

    /** Vuela alto sobre la isla y manda cristales al cielo: mientras quede uno entero lo va curando. Si los rompen todos, se cae. */
    private void curarse(ServerLevel l) {
        double b = Math.atan2(getZ(), getX());
        Vec3 sitio = new Vec3(Math.cos(b) * 15, piso(12, 0).y + 21 + Math.sin(tickCount * 0.12), Math.sin(b) * 15);
        if (videoSitio != null) {
            sitio = videoSitio.get().add(0, Math.sin(tickCount * 0.12), 0);
        }
        if (etapa() == 0) {
            aire(sitio, 1.3, 0.12);
            if (position().distanceTo(sitio) < 4 || va > 120) {
                etapa(1);
                List<ServerPlayer> quienes = presas();
                int n = Math.min(CURAS_MAX, CURAS * Math.max(1, quienes.size()));
                double giro = random.nextDouble() * Math.PI * 2;
                List<Vec3> puestos = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    // tres alrededor de cada jugador, repartidos: a todos les tocan cerca, y siempre hay que voltear a buscarlos
                    int j = quienes.isEmpty() ? 0 : i % quienes.size(), ronda = quienes.isEmpty() ? i : i / quienes.size();
                    Vec3 c = quienes.isEmpty() ? Vec3.ZERO : quienes.get(j).position(), q = c;
                    double lejos = Math.hypot(c.x, c.z), centro = lejos > 34 ? 34 / lejos : 1;
                    for (int intento = 0; intento < 30; intento++) {
                        double a = giro + j * 1.1 + ronda * Math.PI * 2 / CURAS + (random.nextDouble() - 0.5) * (0.5 + intento * 0.12), r = 9 + random.nextDouble() * 9;
                        q = new Vec3(c.x * centro + Math.cos(a) * r, 0, c.z * centro + Math.sin(a) * r);
                        Vec3 este = q;
                        if (lejosDeTorres(q, 5) && puestos.stream().noneMatch(o -> o.distanceTo(este) < 7)) {
                            break;          // que ninguna torre lo tape por completo, ni queden dos juntos
                        }
                    }
                    puestos.add(q);
                    curas.add(Efecto.cura(this, videoCuras != null && i < videoCuras.length ? videoCuras[i] : new Vec3(q.x, piso(q.x, q.z).y + 13 + random.nextDouble() * 5, q.z), pecho.position().add(0, 2, 0)));
                }
                mando = n;
                playSonido("end_update:cristal.canta", 9F, 0.9F);
                playSonido("end_update:cristal.lanza", 8F, 0.7F);
            }
            return;
        }
        aire(sitio, 0.3, 0.1);
        ServerPlayer p = presa == null || !presa.isAlive() ? presa = presa() : presa;
        if (p != null) {
            girar(Combate.giro(position(), p.position()), 2F);
        }
        if (va % 23 == 4) {
            playSonido("end_update:dragon.aleteo", 5F, 0.8F);
        }
        curas.removeIf(Entity::isRemoved);
        if (curas.isEmpty()) {
            // se los rompieron: pierde el aliento y se viene abajo
            playSonido("end_update:dragon.dolor", 8F, 0.75F);
            Fx.shakeNear(this, 90, 0.8F, 18);
            for (ServerPlayer q : l.players()) {
                if (q.distanceTo(this) < 160) {
                    EndUpdate.logro(q, "sin_cura");
                }
            }
            agotado = true;
            trasNova = false;
            desde = position();
            double a = Math.atan2(getZ(), getX());
            hasta = piso(Math.cos(a) * 15, Math.sin(a) * 15);
            pasar(CAE);
            return;
        }
        if (va % 20 == 0) {
            float tope = getMaxHealth() * Math.min(FASES.get(fase()).desde, 1F) - getHealth(), n = Math.min(Math.min(getMaxHealth() * SE_CURA * curas.size() / Math.max(1, mando), getMaxHealth() * TOPE_CURA - curado), tope);
            if (n > 0) {
                curado += n;
                setHealth(getHealth() + n);
                l.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 5, getZ(), 14, 3, 2, 3, 0);
            }
        }
        if (va % 50 == 10) {
            Efecto c = curas.get(random.nextInt(curas.size()));
            Combate.sonido(l, c.position(), "end_update:cristal.canta", 3F, 0.95F + random.nextFloat() * 0.1F);
        }
        if (va > T_CURA) {
            curas.forEach(Efecto::apagar);
            curas.clear();
            playSonido("end_update:dragon.rugido", 7F, 1.05F);
            empezar(VUELA);
        }
    }

    private boolean lejosDeTorres(Vec3 p, double cerca) {
        for (Ver.Torre s : torres()) {
            if (Math.hypot(p.x - s.x(), p.z - s.z()) < s.radio() + cerca) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ la Supernova

    /** El centro de la estrella: bajo, para que una torre o una pared de dos bloques alcancen a tapar. */
    private Vec3 estrella() {
        return new Vec3(0.5, piso(12, 0).y + 6.5, 0.5);
    }

    private void nova(ServerLevel l) {
        Vec3 e = estrella(), sitio = e.add(0, -3.0, 0);
        if (etapa() == 0) {
            Vec3 m = position().horizontalDistance() > 18 ? sitio.add(0, 14, 0) : sitio;
            aire(m, 1.35, 0.12);
            if (position().distanceTo(sitio) < 2.5 || va > 140) {
                etapa(1);
                entityData.set(CUENTA, f(T_NOVA));
                efecto = Efecto.nova(this, e, f(T_NOVA), 5.2F);
                playSonido("end_update:nova.carga", 12F, Math.max(0.5F, 240F / f(T_NOVA)));
                Fx.shakeNear(this, 160, 0.4F, f(T_NOVA));
            }
            return;
        }
        aire(sitio, 0.3, 0.2);
        int falta = f(T_NOVA) - va;
        entityData.set(CUENTA, Math.max(1, falta));
        if (falta > 0) {
            if (falta % (falta > 60 ? 20 : falta > 24 ? 10 : 5) == 0) {
                Combate.sonido(l, e, "end_update:campana.toque", 10F, 1.5F - falta / 200F);
            }
            // lo que está cerca se va hacia ella
            if (va % 3 == 0) {
                double a = random.nextDouble() * Math.PI * 2, r = 14 + random.nextDouble() * 10;
                for (int i = 0; i < 6; i++) {
                    double b = a + i * Math.PI / 3;
                    Vec3 q = e.add(Math.cos(b) * r, -4 + random.nextDouble() * 8, Math.sin(b) * r), v = e.subtract(q).scale(0.075);
                    l.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, q.x, q.y, q.z, 0, v.x, v.y, v.z, 1);
                }
            }
            return;
        }
        estallar(l, e);
    }

    private void estallar(ServerLevel l, Vec3 e) {
        apagarRayo();
        entityData.set(CUENTA, 0);
        Efecto.estallido(this, e, 95F);         // la onda va llegando a cada quien: ver alcanzar()
        Combate.sonido(l, e, "end_update:nova.estalla", 16F, 1F);
        // queda sin fuerzas y se cae
        agotado = true;
        desde = position();
        trasNova = true;
        // cae del lado donde están los jugadores y se queda tirado un buen rato: da tiempo de salir de atrás de la torre y regresar a pegarle
        Vec3 donde = Vec3.ZERO;
        for (ServerPlayer p : presas()) {
            donde = donde.add(p.getX(), 0, p.getZ());
        }
        double a = donde.lengthSqr() < 1 ? random.nextDouble() * Math.PI * 2 : Math.atan2(donde.z, donde.x);
        hasta = piso(Math.cos(a) * 16, Math.sin(a) * 16);
        pasar(CAE);
        playSonido("end_update:dragon.dolor", 6F, 0.7F);
    }

    /** La onda de la Supernova acaba de llegar a donde está este jugador: si no hay nada que lo tape, lo mata. */
    void alcanzar(ServerLevel l, Vec3 e, ServerPlayer p) {
        Fx.shake(p, 1.2F, 40);
        if (!Combate.blanco(this, p)) {
            return;
        }
        boolean cae = Ataques.aLaVista(l, e, p, 0.9, 1.45);
        EndUpdate.LOGGER.info("END_UPDATE supernova: {} {}", p.getName().getString(), cae ? "alcanzado" : "cubierto");
        if (cae) {
            Fx.flash(p, 0xD0F4E6FF, 26);
            Plat.sinInvulnerable(p);
            float antes = p.getHealth();
            Plat.hurt(p, Combate.fuente(l, this), 1.0E6F);
            if (p.isAlive() && p.getHealth() >= antes && !Combate.recienSalvado(p, 60)) {
                // una resistencia exagerada (de un efecto o de otro mod) no salva de esto; un tótem sí
                Plat.sinInvulnerable(p);
                Plat.hurt(p, l.damageSources().starve(), 1.0E6F);
            }
        } else {
            // (apenas un destello: así alcanza a ver la onda pasar a los lados de lo que lo tapa)
            Fx.flash(p, 0x30F4E6FF, 8);
            EndUpdate.logro(p, "cubierto");
            romperPared(l, e, p);
        }
    }

    /** La pared que salvó a alguien no aguanta otra: lo que no es obsidiana se rompe. */
    private void romperPared(ServerLevel l, Vec3 e, Player p) {
        Vec3 o = p.position().add(0, 1, 0), d = e.subtract(o).normalize();
        for (double k = 0.5; k < 5; k += 0.5) {
            BlockPos c = BlockPos.containing(o.add(d.scale(k)));
            for (BlockPos q : BlockPos.betweenClosed(c.offset(-1, -1, -1), c.offset(1, 1, 1))) {
                var b = l.getBlockState(q);
                if (!b.isAir() && b.getDestroySpeed(l, q) >= 0 && b.getBlock().getExplosionResistance() < 100 && !b.is(net.minecraft.world.level.block.Blocks.END_STONE)) {
                    l.destroyBlock(q.immutable(), false);
                }
            }
        }
    }

    // ------------------------------------------------------------------ baja a flotar

    /** Baja por un hueco entre dos torres hasta quedar encima del jugador. */
    private void prepararBajada() {
        ruta.clear();
        presa = presa();
        if (presa == null) {
            empezar(VUELA);
            return;
        }
        double a = Math.atan2(getZ(), getX());
        List<Ver.Torre> t = torres();
        double mejor = a, lejos = -1;
        for (int i = 0; i < 24; i++) {
            double b = a + (i % 2 == 0 ? 1 : -1) * (i / 2) * 0.09, d = 99;
            for (Ver.Torre s : t) {
                d = Math.min(d, Math.hypot(Math.cos(b) * 42 - s.x(), Math.sin(b) * 42 - s.z()) - s.radio());
            }
            if (d > lejos + 0.8) {
                lejos = d;
                mejor = b;
            }
        }
        double y = piso(presa.getX(), presa.getZ()).y;
        ruta.add(new Vec3(Math.cos(mejor) * 46, y + 24, Math.sin(mejor) * 46));
        ruta.add(new Vec3(Math.cos(mejor) * 30, y + 16, Math.sin(mejor) * 30));
        playSonido("end_update:dragon.grunido", 6F, 1F);
    }

    /** Aletea sobre el jugador con la cadena colgando hasta el piso: el momento de agarrarla. */
    private void flotar(ServerLevel l) {
        if (presa == null || !presa.isAlive() || presa.level() != l || va % 40 == 0 && Math.hypot(presa.getX(), presa.getZ()) > 95) {
            presa = presa();
        }
        if (presa == null) {
            empezar(VUELA);
            return;
        }
        // la cadena sale del pecho, adelante de él: se coloca para que cuelgue a unos pasos del jugador, no en su cabeza
        Vec3 mira = Combate.adelante(getYRot());
        Vec3 p = piso(presa.getX(), presa.getZ());
        double r = Math.hypot(p.x, p.z);
        Vec3 c = r > 34 ? new Vec3(p.x * 34 / r, p.y, p.z * 34 / r) : p;
        Vec3 meta = new Vec3(c.x, 0, c.z).subtract(mira.scale(6.5)).add(0, piso(getX(), getZ()).y + 8.2 + Math.sin(va * 0.33) * 0.5, 0);
        meta = rodea(meta);
        // al llegar se queda ahí: si siguiera al jugador, la cadena se alejaría de quien corre hacia ella. Solo se mueve si se le van lejos
        if (plantado != null && cadena != null && cadena.distanceToSqr(presa) > 15 * 15) {
            plantado = null;
        }
        if (plantado != null) {
            meta = new Vec3(plantado.x, meta.y, plantado.z);
        } else if (position().distanceTo(meta) < 3) {
            plantado = meta;
        }
        double falta = position().distanceTo(meta);
        if (falta > 5 && va > 1 && ++llegando < 160) {
            va = 1;             // el tiempo para agarrarla cuenta desde que llega
        }
        aire(meta, falta > 5 ? 0.75 : 0.16, 0.12);
        if (plantado == null) {
            girar(Combate.giro(position(), presa.position()), 3F);
        }
        if (va % 19 == 2) {
            playSonido("end_update:dragon.aleteo", 4F, 0.8F);
        }
        // mientras, los obliga a moverse
        if (!videoLimpio && va > 40 && va % (fase() == 0 ? 60 : 44) == 0) {
            Ataques.agujas(this, l, 2 + fase());
        }
        if (va > f(T_FLOTA)) {
            sinAgarrar++;
            empezar(VUELA);
        }
    }

    /** ¿La cadena está al alcance de alguien? */
    public boolean sePuedeAgarrar() {
        return isAlive() && momento() == FLOTA && portador == null;
    }

    boolean puedeLlevar(ServerPlayer p) {
        return p.isAlive() && !p.isPassenger() && !p.isSpectator() && !p.getAbilities().flying && p.distanceTo(cadena) < 7;
    }

    boolean tomarCadena(ServerPlayer p) {
        sinAgarrar = 0;
        portador = p;
        vuelta = null;
        torreVuelta = -1;
        reloj = 0;
        cadena.llevar(p);
        avisarTorres();
        playSonido("end_update:cadena.toma", 4F, 1F);
        Fx.shake(p, 0.4F, 10);
        for (Player q : level().players()) {
            if (q.distanceTo(this) < 90) {
                Plat.msg(q, q == p ? t("corre") : Component.translatable("end_update.dragon.corre_otro", p.getDisplayName()), true);
            }
        }
        pasar(FORCEJEO);
        return true;
    }

    /** Cuántos ticks aguanta la cadena en manos de alguien antes de soltarse, en esta fase. */
    public int aguanta() {
        return T_FORCEJEO[Math.min(3, fase())];
    }

    /** (Pruebas) Por qué se perdió la cadena la última vez. */
    public String perdida = "";
    /** Cuántas veces se soltó por aguantar hasta el final: cada una lo deja más cansado y la siguiente jala menos. */
    private int cansancio;
    /** La torre junto a la que corre el que lleva la cadena, por dónde va alrededor de ella y qué tan rápido (radianes por tick). */
    private int junto = -1;
    private double juntoAngulo, juntoRitmo;

    /** Lo que se desenreda por tick, ya con lo cansado que está. */
    private double desenreda() {
        return DESENREDA[Math.min(3, fase())] * Math.max(0.4, 1 - 0.25 * cansancio);
    }

    /** Se le fue de las manos. */
    private void perderCadena(String por) {
        perdida = String.valueOf(por);
        junto = -1;
        if ("tarde".equals(por)) {
            cansancio++;
        }
        if (portador != null && por != null) {
            Plat.msg(portador, t(por), true);
        }
        portador = null;
        vuelta = null;
        torreVuelta = -1;
        if (cadena != null) {
            cadena.llevar(null);
            cadena.antes = null;
        }
        playSonido("end_update:dragon.grunido", 5F, 1.1F);
        empezar(VUELA);
    }

    /** La mano de quien la lleva. */
    private static Vec3 mano(Player p) {
        return p.position().add(0, 1.0, 0);
    }

    /** Hacia dónde está tirando para desenredarse (ángulo alrededor de la torre). */
    private double jala;

    private static double vueltaCorta(double a) {
        a = a % (Math.PI * 2);
        return a > Math.PI ? a - Math.PI * 2 : a < -Math.PI ? a + Math.PI * 2 : a;
    }

    /** Un jugador lleva la cadena corriendo; el dragón tira para el otro lado. */
    private void forcejear(ServerLevel l) {
        ServerPlayer p = portador;
        if (p == null || !p.isAlive() || p.level() != l || p.isSpectator() || p.isPassenger() || p.isFallFlying() || p.getAbilities().flying || p.hasDisconnected()) {
            perderCadena(null);
            return;
        }
        Vec3 a = mano(p), b = collar(1F);
        if (a.distanceTo(b) > LARGO_CADENA + 14 || p.getY() < piso(p.getX(), p.getZ()).y - 12) {
            perderCadena("solto");
            return;
        }
        // correr con ella pesa
        if (va % 10 == 1) {
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 16, 0, true, false, false));
        }
        // ¿qué torre está tocando?
        List<Ver.Torre> t = torres();
        if (vuelta != null) {
            vuelta.seguir(a, b);
            if (vuelta.abraza(a, b) < -0.08) {
                vuelta = null;
                torreVuelta = -1;
            }
        }
        // por dónde corre alrededor de la torre que tiene junto
        int cual = torreVuelta;
        double cerca = 15;
        for (int i = 0; vuelta == null && i < t.size(); i++) {
            double k = Math.hypot(t.get(i).x() + 0.5 - p.getX(), t.get(i).z() + 0.5 - p.getZ());
            if (!caidas.contains(i) && k < cerca) {
                cerca = k;
                cual = i;
            }
        }
        if (cual >= 0) {
            double suyo = Math.atan2(p.getZ() - t.get(cual).z() - 0.5, p.getX() - t.get(cual).x() - 0.5);
            juntoRitmo = junto == cual ? Mth.lerp(0.12, juntoRitmo, vueltaCorta(suyo - juntoAngulo)) : 0;
            juntoAngulo = suyo;
        }
        junto = cual;
        if (vuelta == null) {
            for (int i = 0; i < t.size(); i++) {
                Ver.Torre s = t.get(i);
                Vuelta v = new Vuelta(s.x() + 0.5, s.z() + 0.5, s.radio() + 1.5);
                if (!caidas.contains(i) && Math.hypot(a.x - v.x, a.z - v.z) < 26 && v.toca(a, b)) {
                    v.empezar(a, b);
                    if (i == junto && Math.abs(juntoRitmo) > 0.006 && v.giro * juntoRitmo < 0) {
                        continue;       // la tiene enfrente: al seguir corriendo se despegaría (él ya se está pasando al otro lado)
                    }
                    vuelta = v;
                    jala = Math.atan2(getZ() - v.z, getX() - v.x);
                    torreVuelta = i;
                    break;
                }
            }
        }
        double hechas = vuelta == null ? 0 : Math.max(0, vuelta.abraza(a, b)) / (Math.PI * 2), pide = VUELTAS[Math.min(3, fase())];
        cadena.rodear(vuelta == null ? null : new BlockPos(t.get(torreVuelta).x(), t.get(torreVuelta).radio(), t.get(torreVuelta).z()), vuelta == null ? 0 : vuelta.giro,
                (float) Math.min(1, hechas / pide));
        if (videoYa && vuelta != null || !videoNunca && hechas >= pide) {
            enredar(torreVuelta);
            return;
        }
        // él: sin torre, se queda tirando del otro lado del jugador; con torre, gira al revés para desenredarse
        Vec3 meta;
        if (vuelta == null) {
            Vec3 d = new Vec3(getX() - p.getX(), 0, getZ() - p.getZ());
            d = d.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : d.normalize();
            meta = p.position().add(d.scale(13)).add(0, 10, 0);
            // junto a una torre se le va por el otro lado: ahí la cadena la toca y empieza a enredarse (si solo lo siguiera como un
            // remolque, uno podría darle vueltas a la torre sin que nunca se atorara)
            if (junto >= 0) {
                double x = t.get(junto).x() + 0.5, z = t.get(junto).z() + 0.5, mio = Math.atan2(getZ() - z, getX() - x);
                // un poco adelantado hacia donde corre: así la cadena queda detrás del jugador y se enreda
                double quiere = juntoAngulo + Math.PI + Mth.clamp(juntoRitmo * 20, -0.4, 0.4), g = mio + Mth.clamp(vueltaCorta(quiere - mio), -0.6, 0.6);
                meta = new Vec3(x + Math.cos(g) * 14, p.getY() + 10, z + Math.sin(g) * 14);
            }
        } else {
            // el punto al que tira avanza siempre a la misma rapidez (si se midiera desde donde está él, se adelantaría solo y nadie podría enredarlo)
            double soy = Math.atan2(getZ() - vuelta.z, getX() - vuelta.x), g = soy + Mth.clamp(vueltaCorta(jala + Math.signum(vuelta.giro) * desenreda() - soy), -0.35, 0.35),
                    r = Mth.lerp(Math.min(1, hechas / pide), 19, 12);
            jala = g;
            meta = new Vec3(vuelta.x + Math.cos(g) * r, piso(vuelta.x, vuelta.z).y, vuelta.z + Math.sin(g) * r);
            meta = new Vec3(meta.x, piso(meta.x, meta.z).y + 9.5, meta.z);
        }
        if (videoAncla != null) {
            meta = videoAncla;
        }
        aire(meta, vuelta != null ? 0.62 : junto >= 0 ? 0.85 : 0.50, 0.10);
        girar(Combate.giro(p.position(), position()), 5F);
        if (va % 15 == 2) {
            playSonido("end_update:dragon.aleteo", 5F, 1F);
        }
        // los tirones: la cadena se pone roja y hay que agacharse
        int cada = CADA_TIRON[Math.min(3, fase())];
        reloj++;
        if (videoLimpio) {
            va = Math.min(va, 300);
            if (videoTiron) {
                videoTiron = false;
                reloj = cada;
            } else if (reloj < cada) {
                reloj = Math.min(reloj, cada - 5);
            }
        }
        if (reloj >= cada) {
            int falta = AVISO_TIRON - (reloj - cada);
            if (reloj == cada) {
                Combate.sonido(l, a, "end_update:cadena.tensa", 2.5F, 1F);
            }
            cadena.tensar(Math.max(1, falta));
            if (falta <= 0) {
                reloj = 0;
                cadena.tensar(0);
                Combate.sonido(l, a, "end_update:cadena.tiron", 3F, 1F);
                Fx.shake(p, 0.9F, 12);
                if (p.isShiftKeyDown()) {
                    l.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, a.x, a.y, a.z, 24, 0.3, 0.4, 0.3, 0.3);
                } else {
                    Vec3 d = b.subtract(a).normalize();
                    pegar(p, 8);
                    Plat.push(p, d.x * 1.5, 0.95, d.z * 1.5);
                    perderCadena("jalon");
                    return;
                }
            }
        }
        // y no lo deja correr tranquilo
        if (!videoLimpio && va % (fase() == 0 ? 80 : 58) == 40) {
            Vec3 v = new Vec3(p.getX() - p.xo, 0, p.getZ() - p.zo).scale(16);
            for (int i = -1; i <= 1; i++) {
                Vec3 q = Combate.alSuelo(l, p.position().add(v).add(i * 3.6 * Math.signum(random.nextDouble() - 0.5), 2, i * 3.2));
                Efecto.aguja(this, q, 24, 5.5F);
                Aviso.circulo(l, q, 2.0F, 24).encendido().color(Ataques.marca(this)).dano(this, dano(7)).empuje(0.4, 0.3).sonido("", 0, 1).particulas("").lanzar();
            }
        }
        int aguanta = aguanta();
        if (va == aguanta - 120) {
            Plat.msg(p, t("casi_suelta"), true);
            Combate.sonido(l, a, "end_update:cadena.tensa", 3F, 0.6F);
        }
        // si ya casi lo tiene, le da un último aliento
        if (va > aguanta + (hechas > pide * 0.6 ? 160 : 0)) {
            perderCadena("tarde");
        }
    }

    // ------------------------------------------------------------------ la cadena

    /** De dónde cuelga: el collar. */
    public Vec3 collar(float pt) {
        Vec3 p = new Vec3(Mth.lerp(pt, xo, getX()), Mth.lerp(pt, yo, getY()), Mth.lerp(pt, zo, getZ()));
        int m = momento();
        boolean quieto = m == FLOTA || m == FORCEJEO || m == RAYO || m == ENTRA && etapa() >= 3;
        double alto = quieto ? 6.6 : 4.3, frente = quieto ? 2.2 : 3.2;
        return p.add(Combate.adelante(Mth.rotLerp(pt, yBodyRotO, yBodyRot)).scale(frente)).add(0, alto, 0);
    }

    private void soltarCadena() {
        if (cadena != null) {
            cadena.ejectPassengers();
            cadena.discard();
            cadena = null;
            entityData.set(CADENA, -1);
        }
    }

    private void moverCadena(ServerLevel l) {
        Vec3 a = collar(1F);
        if (cadena == null || cadena.isRemoved()) {
            cadena = Plat.create(EndUpdate.CADENA.get(), l);
            if (cadena == null) {
                return;
            }
            cadena.dueno(this);
            cadena.setPos(a.x, a.y - 6, a.z);
            cadena.antes = cadena.position();
            l.addFreshEntity(cadena);
            entityData.set(CADENA, cadena.getId());
        }
        if (cadena.fija()) {
            if (vuelta != null) {
                vuelta.seguir(gancho, a);
                cadena.rodear(cadena.torre(), vuelta.giro, 1);
            }
            return;
        }
        if (portador != null) {
            Vec3 p = mano(portador);
            cadena.setPos(p.x, p.y - 1, p.z);
            cadena.antes = null;
            return;
        }
        int m = momento();
        // se alarga y se recoge poco a poco
        double quiere = m == FLOTA ? 14 : LARGO_VUELA;
        largo += Mth.clamp(quiere - largo, -0.45, 0.15 + (m == FLOTA ? 0.2 : 0));
        Vec3 p = cadena.position(), v = p.subtract(cadena.antes == null ? p : cadena.antes).scale(0.985);
        v = v.add(0, -0.085, 0);
        Vec3 n = p.add(v);
        Vec3 d = n.subtract(a);
        double lejos = d.length();
        if (lejos > largo) {
            n = a.add(d.scale(largo / lejos));
        }
        if (m == FLOTA || videoCadena) {
            // la punta descansa en el piso, arrastrándose
            double piso = piso(n.x, n.z).y + 0.15;
            if (n.y < piso) {
                n = new Vec3(n.x, piso, n.z);
                if (tickCount % 10 == 0) {
                    Combate.anillo(l, "end_rod", n.add(0, 0.2, 0), 1.7, 10);        // aquí es
                }
                if (tickCount % 6 == 0) {
                    l.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, n.x, n.y + 0.2, n.z, 3, 0.3, 0.1, 0.3, 0.05);
                    Combate.sonido(l, n, "end_update:cadena.arrastra", 1.2F, 0.9F + random.nextFloat() * 0.2F);
                }
            }
        }
        cadena.antes = p;
        if (n.subtract(p).lengthSqr() > 9) {
            cadena.antes = n;           // un salto muy grande (un comando, un cambio de momento): que no salga disparada
        }
        cadena.setPos(n.x, n.y, n.z);
    }

    /** ¡Ya le dio las vueltas! La punta se clava en la torre y empieza el tirón. */
    private void enredar(int i) {
        Ver.Torre s = torres().get(i);
        caidas.add(i);
        cansancio = 0;
        junto = -1;
        Vec3 a = mano(portador), c = new Vec3(s.x() + 0.5, a.y, s.z() + 0.5), d = a.subtract(c);
        d = new Vec3(d.x, 0, d.z).normalize().scale(s.radio() + 1.55);
        gancho = c.add(d);
        Fx.shake(portador, 0.8F, 12);
        EndUpdate.logro(portador, "cadena");
        for (Player p : level().players()) {
            if (p.distanceTo(this) < 90) {
                Plat.msg(p, t("enredada"), true);
            }
        }
        // al que la llevaba lo empuja lejos de la torre: se le va a caer encima
        Plat.push(portador, d.x * 0.22, 0.4, d.z * 0.22);
        portador = null;
        torreVuelta = -1;
        cadena.fijar();
        cadena.setPos(gancho.x, gancho.y, gancho.z);
        Vec3 r = position().subtract(c);
        radioTiron = Math.max(8, Math.hypot(r.x, r.z));
        anguloTiron = Math.atan2(r.z, r.x);
        // sigue enrollándose hacia el mismo lado
        giroTiron = vuelta == null || vuelta.giro > 0 ? -1 : 1;
        Derrumbe q = new Derrumbe();
        q.torre = s;
        q.y = s.alto() + 11;
        q.piso = Mth.floor(piso(s.x() * 0.8, s.z() * 0.8).y) + 3;
        derrumbes.add(q);
        Combate.sonido(level(), gancho, "end_update:cadena.enreda", 6F, 1F);
        playSonido("end_update:dragon.dolor", 6F, 1F);
        agotado = false;
        pasar(TIRON);
        EndUpdate.LOGGER.info("END_UPDATE la cadena se enredó en la torre {}", i);
    }

    /** Da vueltas alrededor de la torre, cada vez más cerca, hasta que ya no puede sostenerse. */
    private void tiron(ServerLevel l) {
        if (gancho == null || cadena == null) {
            empezar(VUELA);
            return;
        }
        double k = va / (double) T_TIRON;
        anguloTiron += giroTiron * (0.05 + 0.16 * k);
        double r = Mth.lerp(k, radioTiron, 9), cx = vuelta == null ? gancho.x : vuelta.x, cz = vuelta == null ? gancho.z : vuelta.z;
        Vec3 p = new Vec3(cx + Math.cos(anguloTiron) * r, Mth.lerp(k, getY(), gancho.y + 4), cz + Math.sin(anguloTiron) * r);
        Vec3 antes = position();
        ir(position().lerp(p, 0.45));
        Vec3 v = position().subtract(antes);
        girar((float) Math.toDegrees(Math.atan2(-v.x, v.z)), 14F);
        if (va % 6 == 0) {
            l.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, gancho.x, gancho.y, gancho.z, 14, 0.8, 0.8, 0.8, 0.3);
            Combate.sonido(l, gancho, "end_update:cadena.tiron", 3F, 0.8F + (float) k * 0.5F);
        }
        if (va >= T_TIRON) {
            desde = position();
            // cae del lado de adentro de la isla
            double a = Math.atan2(gancho.z, gancho.x);
            hasta = piso(Math.cos(a) * 21, Math.sin(a) * 21);
            pasar(CAE);
        }
    }

    private void estrellarse(ServerLevel l) {
        ir(hasta);
        vel = Vec3.ZERO;
        empezar(agotado ? AGOTADO : DERRIBADO);
        golpeDeAterrizaje(agotado ? 6F : 8F, 1.2F);
        playSonido("end_update:dragon.choca", 8F, 1F);
        playSonido("end_update:dragon.dolor", 6F, 0.85F);
        for (Derrumbe d : derrumbes) {
            if (d.hacia == null) {
                d.hacia = position();
            }
        }
        if (!agotado) {
            setHealth(Math.max(Math.max(1F, minimo()), getHealth() - getMaxHealth() * GOLPE_TORRE));
        }
        vuelta = null;
        EndUpdate.LOGGER.info("END_UPDATE el dragón se estrelló, vida {}", getHealth());
    }

    private void golpeDeAterrizaje(float radio, float temblor) {
        Fx.shakeNear(this, 70, temblor, 24);
        if (level() instanceof ServerLevel l) {
            Efecto.choque(this, position(), radio * 2.1F);
            for (int i = 0; i < 48; i++) {
                // una nube de polvo que se abre en círculo
                double a = i * Math.PI * 2 / 48;
                l.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE, getX() + Math.cos(a) * radio * 0.6, getY() + 0.4,
                        getZ() + Math.sin(a) * radio * 0.6, 0, Math.cos(a), 0.12, Math.sin(a), 0.16 + random.nextDouble() * 0.08);
            }
            l.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 12, radio * 0.5, 0.6, radio * 0.5, 0);
            l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                    net.minecraft.world.level.block.Blocks.END_STONE.defaultBlockState()), getX(), getY() + 0.4, getZ(), 260, radio * 0.7, 0.4, radio * 0.7, 0.3);
        }
        for (Player p : level().players()) {
            if (p.distanceTo(this) < radio && Combate.blanco(this, p)) {
                pegar(p, 6);
                Combate.empujarDesde(p, position(), 1.2, 0.5);
            }
        }
    }

    // ------------------------------------------------------------------ las torres que se caen

    /** La torre se deshace de arriba abajo y sus pedazos caen hacia el dragón. */
    private void derrumbar(ServerLevel l) {
        for (int i = derrumbes.size() - 1; i >= 0; i--) {
            Derrumbe d = derrumbes.get(i);
            if (d.hacia == null) {
                continue;               // todavía está dando vueltas: la torre aguanta hasta que se estrella
            }
            Ver.Torre s = d.torre;
            if (d.y == s.alto() + 11) {
                for (var c : l.getEntitiesOfClass(net.minecraft.world.entity.boss.enderdragon.EndCrystal.class, s.arriba())) {
                    l.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER, c.getX(), c.getY(), c.getZ(), 1, 0, 0, 0, 0);
                    Combate.sonido(l, c.position(), "minecraft:entity.generic.explode", 5F, 0.8F);
                    c.discard();
                }
                Combate.sonido(l, new Vec3(s.x(), s.alto(), s.z()), "minecraft:entity.warden.sonic_boom", 3F, 0.5F);
            }
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int capa = 0; capa < 1 && d.y > d.piso; capa++, d.y--) {
                int r = s.radio() + 4, sueltos = 0;
                for (int x = -r; x <= r; x++) {
                    for (int z = -r; z <= r; z++) {
                        m.set(s.x() + x, d.y, s.z() + z);
                        var b = l.getBlockState(m);
                        // (un cofre o la lápida de alguien se quedan: ahí hay cosas guardadas)
                        if (b.isAir() || b.hasBlockEntity() || x * x + z * z > (s.radio() + 1) * (s.radio() + 1) + 2 && b.is(net.minecraft.world.level.block.Blocks.END_STONE)) {
                            continue;
                        }
                        l.setBlock(m, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
                        if (sueltos < 3 && random.nextInt(11) == 0 && b.isCollisionShapeFullBlock(l, m)) {
                            sueltos++;
                            pedazo(l, m, b, d.hacia);
                        }
                    }
                }
            }
            if (tickCount % 5 == 0) {
                l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                        net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState()), s.x(), d.y, s.z(), 60, s.radio(), 1, s.radio(), 0.2);
                Combate.sonido(l, new Vec3(s.x(), d.y, s.z()), "minecraft:block.deepslate.break", 4F, 0.5F);
            }
            if (d.y <= d.piso) {
                derrumbes.remove(i);
            }
        }
    }

    /** Un bloque que sale volando y se rompe al caer (no se queda en la arena). */
    private void pedazo(ServerLevel l, BlockPos p, net.minecraft.world.level.block.state.BlockState b, Vec3 hacia) {
        double dx = hacia.x - p.getX() - 0.5, dz = hacia.z - p.getZ() - 0.5, lejos = Math.max(1, Math.hypot(dx, dz));
        double v = 0.15 + random.nextDouble() * 0.5;
        Ver.pedazo(l, p.immutable(), b, new Vec3(dx / lejos * v, 0.15 + random.nextDouble() * 0.25, dz / lejos * v));
    }

    // ------------------------------------------------------------------ dónde está cada pedazo de su cuerpo

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public net.minecraftforge.entity.PartEntity<?>[] getParts() {
        return partes;
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (partes != null) {
            for (int i = 0; i < partes.length; i++) {
                partes[i].setId(id + i + 1);
            }
        }
    }

    /** Se le pega a sus pedazos, no a la caja del centro. */
    @Override
    public boolean isPickable() {
        return false;
    }

    private void poner(Parte p, double frente, double lado, double alto) {
        double y = Math.toRadians(yBodyRot), s = Math.sin(y), c = Math.cos(y);
        p.xo = p.getX();
        p.yo = p.getY();
        p.zo = p.getZ();
        p.xOld = p.xo;
        p.yOld = p.yo;
        p.zOld = p.zo;
        p.setPos(getX() - s * frente + c * lado, getY() + alto, getZ() + c * frente + s * lado);
    }

    private void acomodarPartes() {
        for (int i = 0; i < TAMANO.length; i++) {
            double[] c = CRISTALES[postura()][i];
            poner(partes[8 + i], c[0], c[1], c[2] - TAMANO[i] * 0.85);
        }
        switch (momento()) {
            case SUELO, LEVANTA -> {
                boolean baja = entityData.get(AGACHADO);
                poner(cabeza, baja ? 9.5 : 7.4, 0, baja ? 1.6 : 7.6);
                poner(cuello, baja ? 6.4 : 5.2, 0, baja ? 3.4 : 5.2);
                poner(pecho, 0.8, 0, 1.2);
                poner(cadera, -3.6, 0, 1.2);
                poner(cola1, -7.4, 0, 2.6);
                poner(cola2, -10.6, 0, 1.6);
                poner(alaI, 0, 3.6, 5.4);
                poner(alaD, 0, -3.6, 5.4);
            }
            case DERRIBADO, AGOTADO -> {
                poner(cabeza, 8.8, -1.6, 0);
                poner(cuello, 5.8, -0.6, 0);
                poner(pecho, 0.8, 0, 0);
                poner(cadera, -3.6, 0, 0);
                poner(cola1, -7.4, 0.6, 0.4);
                poner(cola2, -10.6, 1.2, 0.8);
                poner(alaI, -0.6, 6, 1.4);
                poner(alaD, -0.6, -6, 1.4);
            }
            case FLOTA, FORCEJEO, RAYO, NOVA, CURA -> {
                poner(cabeza, 5.8, 0, 9.0);
                poner(cuello, 4.2, 0, 7.0);
                poner(pecho, 1.2, 0, 3.6);
                poner(cadera, -2.4, 0, 1.0);
                poner(cola1, -5.6, 0, -0.4);
                poner(cola2, -8.4, 0, -0.8);
                poner(alaI, 0, 5, 5.4);
                poner(alaD, 0, -5, 5.4);
            }
            default -> {
                poner(cabeza, 9.4, 0, 4.8);
                poner(cuello, 6.2, 0, 4.4);
                poner(pecho, 0.8, 0, 2.8);
                poner(cadera, -3.6, 0, 2.8);
                poner(cola1, -7.4, 0, 3.8);
                poner(cola2, -10.8, 0, 4.2);
                poner(alaI, 0, 5.5, 5.2);
                poner(alaD, 0, -5.5, 5.2);
            }
        }
    }

    // ------------------------------------------------------------------ sus cristales: por ahí le duele

    /**
     * Dónde queda cada cristal en cada postura {frente, lado, alto}: el del pecho, los del hombro, las caderas, los antebrazos, la cola y el
     * del ojo. (Salen de las animaciones: {@code herramientas/puntos.py}.)
     */
    private static final double[][][] CRISTALES = {
            // de pie; con la cabeza abajo; tirado; aleteando en su lugar; con la estrella; volando
            {{3.6, 0, 4.4}, {-0.4, 1.2, 7.5}, {-3.8, -2.2, 5.6}, {-3.8, 2.2, 5.6}, {1.0, -2.8, 2.1}, {1.0, 2.8, 2.1}, {-10.0, 0, 4.7}, {9.6, 1.1, 11.0}},
            {{3.7, 0, 4.2}, {-0.3, 1.2, 7.4}, {-3.7, -2.2, 5.4}, {-3.7, 2.2, 5.4}, {0.9, -2.8, 2.0}, {0.9, 2.8, 2.0}, {-9.9, 0, 4.8}, {10.8, 1.1, 5.4}},
            {{3.6, -0.1, 1.6}, {-0.3, 1.5, 4.8}, {-3.8, -2.1, 3.5}, {-3.8, 2.3, 2.9}, {3.1, -3.7, 1.9}, {3.1, 3.4, 1.0}, {-9.8, 1.2, 3.9}, {11.2, -3.4, 2.6}},
            {{3.1, 0, 7.4}, {-2.0, 1.2, 7.7}, {-3.8, -2.2, 4.2}, {-3.8, 2.2, 4.2}, {1.4, -2.9, 4.0}, {1.4, 2.9, 4.0}, {-9.2, 0, 1.6}, {8.6, 1.1, 10.6}},
            {{3.4, 0, 6.7}, {-1.6, 1.2, 7.8}, {-3.8, -2.2, 4.5}, {-3.8, 2.2, 4.5}, {2.6, -2.3, 4.7}, {2.6, 2.3, 4.7}, {-6.3, 0, -1.6}, {9.4, 1.1, 7.9}},
            {{3.7, 0, 4.4}, {-0.4, 1.2, 7.6}, {-3.8, -2.2, 5.6}, {-3.8, 2.2, 5.6}, {-0.4, -2.7, 3.3}, {-0.4, 2.7, 3.3}, {-9.8, 0, 6.8}, {11.3, 1.1, 8.6}}};
    /** Qué tan grande es cada uno (la mitad de su caja), ya con un poco de ayuda para quien apunta. */
    private static final double[] TAMANO = {1.25, 1.5, 1.15, 1.15, 1.05, 1.05, 1.25, 0.95};
    /** Lo que cuenta un golpe en un cristal, y uno en las placas. */
    static final float EN_CRISTAL = 1.3F, EN_PLACA = 0.12F;
    private float cuenta = -1;

    private int postura() {
        return switch (momento()) {
            case SUELO, LEVANTA -> entityData.get(AGACHADO) ? 1 : 0;
            case DERRIBADO, AGOTADO -> 2;
            case FLOTA, FORCEJEO, RAYO, CURA -> 3;
            case NOVA -> etapa() == 0 ? 5 : 4;
            default -> 5;
        };
    }

    /** Dónde está ese cristal ahora, en el mundo. */
    public Vec3 cristal(int i) {
        double[] c = CRISTALES[postura()][i];
        double y = Math.toRadians(yBodyRot), s = Math.sin(y), k = Math.cos(y);
        return new Vec3(getX() - s * c[0] + k * c[1], getY() + c[2], getZ() + k * c[0] + s * c[1]);
    }

    public static int cristales() {
        return TAMANO.length;
    }

    /** El cristal que tocó ese golpe, -1 si dio en las placas, -2 si no vino de un golpe ni de un disparo (una explosión, un poder). */
    private int cual(DamageSource s) {
        Entity d = s.getDirectEntity();
        Vec3 o, v;
        if (d instanceof net.minecraft.world.entity.projectile.Projectile) {
            Vec3 m = d.getDeltaMovement();
            if (m.lengthSqr() < 1.0E-4) {
                return -2;
            }
            o = d.position().subtract(m.scale(0.5));
            v = m.normalize().scale(m.length() * 1.5 + 5);
        } else if (d instanceof Player p && s.getEntity() == d && s.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK) && p.distanceToSqr(this) < 24 * 24) {
            o = p.getEyePosition();
            v = p.getLookAngle().scale(7);
        } else {
            return -2;
        }
        int r = -1;
        double cerca = 1e9;
        for (int i = 0; i < TAMANO.length; i++) {
            Vec3 c = cristal(i);
            AABB b = new AABB(c, c).inflate(TAMANO[i] + (d instanceof Player ? 0.35 : 0.2));
            // con el cristal encima cuenta aunque no apunte justo, pero no si le da la espalda
            Vec3 q = b.contains(o) ? c.subtract(o).dot(v) > -0.1 * v.length() ? o : null : b.clip(o, o.add(v)).orElse(null);
            if (q != null && q.distanceToSqr(o) < cerca) {
                cerca = q.distanceToSqr(o);
                r = i;
            }
        }
        return r;
    }

    /** Le pegaron en un pedazo ({@code parte}: lo que cuenta ese pedazo). En un cristal le duele; en las placas, casi nada. */
    float enSuArmadura(DamageSource s, float parte, int cristal) {
        int c = cristal >= 0 ? cristal : cual(s);
        cuenta = c >= 0 ? EN_CRISTAL : c == -2 ? 0.7F * parte : EN_PLACA;
        if (level() instanceof ServerLevel l && s.getEntity() instanceof ServerPlayer p) {
            if (c >= 0) {
                Vec3 q = cristal(c);
                Combate.sonido(l, q, "end_update:cristal.rompe", 2F, 1.05F + random.nextFloat() * 0.25F);
                l.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.AMETHYST_CLUSTER.defaultBlockState()),
                        q.x, q.y, q.z, 26, 0.5, 0.5, 0.5, 0.15);
                l.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, q.x, q.y, q.z, 10, 0.3, 0.3, 0.3, 0.16);
            } else if (c == -1) {
                Combate.sonido(l, p.position(), "minecraft:item.shield.block", 0.8F, 1.4F + random.nextFloat() * 0.2F);
                entityData.set(REBOTA, entityData.get(REBOTA) + 1);
            }
        }
        return cuenta;
    }

    /** Cuántos golpes le han rebotado en las placas (para explicarle al jugador dónde pegar). */
    public int rebotes() {
        return entityData.get(REBOTA);
    }

    /** ¿Ahora mismo le hacen algo los golpes? */
    public boolean leDuele() {
        int m = momento();
        return m != ENTRA && m != NOVA && m != LEVANTA && deathTime <= 0;
    }

    /** Qué tan lastimado se ve (0 a 3): el de su fase, pero nunca sana aunque se cure. */
    public int herida() {
        return Mth.clamp(fase(), 0, 3);
    }

    // ------------------------------------------------------------------ daño

    /**
     * Cuánto le entra: derribado, todo; de pie, un tercio (sin cadena, más); en el aire, casi nada. Nunca pasa de la marca de la fase, ni
     * de lo que se le puede quitar en cada caída.
     */
    @Override
    public float alRecibirDano(DamageSource src, float n) {
        n = super.alRecibirDano(src, n);
        if (cuenta < 0 && src != null && src.getEntity() instanceof Player) {
            n *= 0.7F;                  // un poder o una explosión: no apunta a los cristales
        }
        cuenta = -1;
        if (src != null && src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return n;
        }
        int m = momento();
        boolean caido = m == DERRIBADO || m == AGOTADO;
        float k = m == ENTRA || m == NOVA || m == LEVANTA || entrando() || enLaMarca() ? 0 : caido ? 1F : enElAire() ? 0.12F : fase() >= 3 || caidas.size() >= 10 ? 0.55F : 0.33F;
        n *= k / (1 + POR_JUGADOR * (jugadores - 1));
        if (caido) {
            n = Math.min(n, Math.max(0, getMaxHealth() * topeCaido() - perdido));
            perdido += n;
        }
        float queda = getHealth() - minimo();
        if (fase() + 1 < FASES.size() && n >= queda - 1) {
            // llegó a la marca: se queda justo ahí
            n = 0;
            setHealth(minimo());
        }
        return n;
    }

    @Override
    //#if MC >= 1.21.2
    //$$ public boolean isInvulnerableTo(ServerLevel l, DamageSource s) {
    //$$     return super.isInvulnerableTo(l, s) || noLeHace(s);
    //#else
    public boolean isInvulnerableTo(DamageSource s) {
        return super.isInvulnerableTo(s) || noLeHace(s);
    //#endif
    }

    private boolean noLeHace(DamageSource s) {
        return s.getEntity() == this || s.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                || s.is(net.minecraft.tags.DamageTypeTags.IS_FALL) || s.is(net.minecraft.world.damagesource.DamageTypes.DRAGON_BREATH);
    }

    @Override
    public void die(DamageSource s) {
        if (!level().isClientSide()) {
            apagarRayo();
            soltarCadena();
            playSonido("end_update:dragon.muere", 9F, 1F);
        }
        super.die(s);
    }

    @Override
    protected int ticksMuerte() {
        return T_MUERTE;
    }

    @Override
    protected void tickDeath() {
        if (level() instanceof ServerLevel l) {
            // si muere volando, primero baja
            double h = piso(getX(), getZ()).y;
            if (Math.hypot(getX(), getZ()) > 45) {
                Vec3 c = new Vec3(getX(), 0, getZ()).normalize().scale(-0.9);
                setPos(getX() + c.x, getY(), getZ() + c.z);
            }
            setPos(getX(), Math.max(h, getY() - 0.75), getZ());
            if (deathTime == 44) {
                Efecto.muerte(this, position(), T_MUERTE - 45);
            }
            if (deathTime > 60 && deathTime % 12 == 0) {
                l.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, getX(), getY() + 2, getZ(), 40, 4, 1.5, 4, 0.12);
            }
            if (deathTime == T_MUERTE - 24) {
                // le responden desde abajo
                for (Player p : l.players()) {
                    if (p instanceof ServerPlayer sp && Math.hypot(sp.getX(), sp.getZ()) < 200) {
                        Combate.sonido(l, sp.position().add(0, -12, 0), "end_update:campana.toque", 3F, 0.5F);
                        Fx.shake(sp, 0.6F, 40);
                    }
                }
            }
            if (deathTime + 1 >= T_MUERTE && !isRemoved()) {
                Pelea.murio(this, l);
                premiar(l);
            }
        }
        super.tickDeath();
    }

    // ------------------------------------------------------------------ lo que no usa de las criaturas de Minecraft

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected PathNavigation createNavigation(Level l) {
        return new GroundPathNavigation(this, l) {
            @Override
            public boolean moveTo(Entity e, double v) {
                return false;
            }

            @Override
            public void tick() {
            }
        };
    }

    @Override
    public void travel(Vec3 v) {
    }

    @Override
    //#if MC >= 26.1
    //$$ protected void tickHeadTurn(float a) {
    //$$     yBodyRot = getYRot();
    //$$ }
    //#else
    protected float tickHeadTurn(float a, float b) {
        yBodyRot = getYRot();
        return b;
    }
    //#endif

    @Override
    protected void pushEntities() {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance e) {
        return false;
    }

    @Override
    //#if MC >= 1.21
    //$$ public boolean canUsePortal(boolean pasajeros) {
    //#else
    public boolean canChangeDimensions() {
    //#endif
        return false;
    }

    @Override
    protected boolean canRide(Entity e) {
        return false;
    }

    @Override
    public void checkDespawn() {
    }

    //#if MC < 1.21.2
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(16);
    }
    //#endif

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 260 * 260;
    }

    @Override
    protected float getSoundVolume() {
        return 5F;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource s) {
        return net.minecraft.sounds.SoundEvents.ENDER_DRAGON_HURT;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return null;
    }

    //#if MC >= 1.20.5
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder b) {
    //$$     super.defineSynchedData(b);
    //$$     b.define(MOMENTO, VUELA);
    //$$     b.define(CADENA, -1);
    //$$     b.define(AGACHADO, false);
    //$$     b.define(ORILLA, 0F);
    //$$     b.define(LISTO, false);
    //$$     b.define(CUENTA, 0);
    //$$     b.define(ETAPA, 0);
    //$$     b.define(EN_PIE, "");
    //$$     b.define(REBOTA, 0);
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MOMENTO, VUELA);
        entityData.define(CADENA, -1);
        entityData.define(AGACHADO, false);
        entityData.define(ORILLA, 0F);
        entityData.define(LISTO, false);
        entityData.define(CUENTA, 0);
        entityData.define(ETAPA, 0);
        entityData.define(EN_PIE, "");
        entityData.define(REBOTA, 0);
    }
    //#endif

    private int[] caidasGuardar() {
        return caidas.stream().mapToInt(i -> i).toArray();
    }

    private void leer(boolean visto, boolean enSuelo, int cuantos, int[] torres) {
        presentado = visto;
        entityData.set(LISTO, visto);
        jugadores = Math.max(1, cuantos);
        pasar(enSuelo ? SUELO : VUELA);
        caidas.clear();
        for (int i : torres) {
            caidas.add(i);
        }
        angulo = Math.atan2(getZ(), getX());
    }

    //#if MC >= 1.21.6
    //$$ @Override
    //$$ protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput t) {
    //$$     super.addAdditionalSaveData(t);
    //$$     t.putBoolean("EuSuelo", !enElAire());
    //$$     t.putBoolean("EuVisto", presentado);
    //$$     t.putInt("EuJugadores", jugadores);
    //$$     t.putIntArray("EuTorres", caidasGuardar());
    //$$ }
    //$$
    //$$ @Override
    //$$ protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput t) {
    //$$     super.readAdditionalSaveData(t);
    //$$     leer(t.getBooleanOr("EuVisto", false), t.getBooleanOr("EuSuelo", false), t.getIntOr("EuJugadores", 1), t.getIntArray("EuTorres").orElse(new int[0]));
    //$$ }
    //#else
    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putBoolean("EuSuelo", !enElAire());
        t.putBoolean("EuVisto", presentado);
        t.putInt("EuJugadores", jugadores);
        t.putIntArray("EuTorres", caidasGuardar());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        leer(t.getBoolean("EuVisto"), t.getBoolean("EuSuelo"), t.getInt("EuJugadores"), t.getIntArray("EuTorres"));
    }
    //#endif

    // ------------------------------------------------------------------ animación (cliente)

    @Override
    public void axAnimate(AnimHost h, float pt) {
        if (axDeath(h, "action")) {
            return;
        }
        String c = switch (momento()) {
            case FLOTA, RAYO -> "flota";
            case CURA -> etapa() == 0 ? "vuelo" : "flota";
            case FORCEJEO -> "forcejeo";
            case NOVA -> etapa() == 0 ? "vuelo" : "nova";
            case PICADO -> etapa() == 1 ? "flota" : etapa() == 2 ? "picada" : "vuelo";
            case ENTRA -> etapa() >= 3 ? "flota" : etapa() == 2 ? "picada" : "vuelo";
            case TIRON -> "tiron";
            case CAE -> "caida";
            case DERRIBADO, AGOTADO -> "derribado";
            case SUELO, LEVANTA -> smoothSpeed(h) > 1.2F ? "walk" : "idle";
            // planea a ratos, y cuando baja rápido
            case VUELA -> (tickCount / 70) % 3 == 2 ? "planeo" : "vuelo";
            case BAJA -> getY() - yo < -0.35 ? "planeo" : "vuelo";
            default -> "vuelo";
        };
        h.animator().play("base", h.clip(c), c.equals("derribado") || c.equals("caida") ? 0.15F : 0.35F, 1F, false);
        axActions(h, n -> "action");
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        if (deathTime > 0) {
            return;
        }
        Geo g = h.geo();
        float r = (float) Math.PI / 180F;
        int m = momento();
        // se ladea en las curvas y levanta o baja el cuerpo al subir o bajar
        float gira = Mth.wrapDegrees(yBodyRot - yBodyRotO), sube = (float) (getY() - yo), va = (float) Math.hypot(getX() - xo, getZ() - zo);
        boolean vuela = m == VUELA || m == ENTRA && etapa() < 3 || m == BAJA || m == PICADO && etapa() != 1 || (m == NOVA || m == CURA) && etapa() == 0 || m == DESPEGA || m == ATERRIZA;
        float ladeo = suaviza(h, "ladeo", vuela ? Mth.clamp(gira * 11F, -38, 38) : 0), cabeceo = suaviza(h, "cabeceo",
                vuela && va + Math.abs(sube) > 0.05F ? Mth.clamp((float) Math.toDegrees(Math.atan2(sube, Math.max(0.15F, va))), -42, 38) : 0);
        pose.addRot(g.bone("cuerpo"), -cabeceo * r, 0, ladeo * r);
        // con el cuello busca al jugador más cercano
        Player p = level().getNearestPlayer(this, 60);
        float giro = 0, alza = 0;
        if (p != null && (m == ENTRA && etapa() >= 3 || m == SUELO && !entityData.get(AGACHADO) || m == FLOTA || m == FORCEJEO || m == RAYO)) {
            Vec3 d = p.getEyePosition(pt).subtract(getX(), getY() + (m == FLOTA || m == FORCEJEO || m == RAYO ? 9 : 8), getZ());
            giro = Mth.clamp(Mth.wrapDegrees(Combate.giro(Vec3.ZERO, d) - yBodyRot), -70, 70);
            alza = Mth.clamp((float) Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())), -50, 30);
        }
        giro = suaviza(h, "cuelloY", giro);
        alza = suaviza(h, "cuelloX", alza);
        for (int i = 1; i <= 5; i++) {
            pose.addRot(g.bone("cuello" + i), -alza * 0.07F * r, giro * 0.13F * r, 0);
        }
        pose.addRot(g.bone("cabeza"), -alza * 0.45F * r, giro * 0.30F * r, 0);
        // la cola llega tarde a donde va el cuerpo: cada tramo mira hacia donde él miraba hace un momento
        float[] v = estela(h, yBodyRot, cabeceo);
        float antesY = 0, antesX = 0;
        for (int i = 1; i <= 8; i++) {
            int k = Math.min(23, 1 + i * 2) * 2;
            float dy = Mth.wrapDegrees(v[k] - v[0]), dx = v[k + 1] - v[1];
            pose.addRot(g.bone("cola" + i), -Mth.clamp(dx - antesX, -9, 9) * r, Mth.clamp((dy - antesY) * 0.85F, -15, 15) * r, 0);
            antesY = dy;
            antesX = dx;
        }
        // y el cuello se adelanta a la curva
        float adelanta = suaviza(h, "adelanta", vuela ? Mth.clamp(gira * 4F, -22, 22) : 0);
        for (int i = 1; i <= 5; i++) {
            pose.addRot(g.bone("cuello" + i), 0, adelanta * 0.2F * r, 0);
        }
        if (herida() >= 3) {
            // el ala rota no se abre completa: cuelga y llega tarde
            float w = tickCount + pt;
            pose.addRot(g.bone("ala2_l"), 0, 0, 16 * r);
            pose.addRot(g.bone("ala3_l"), 0, 10 * r, (26 + 7 * Mth.sin(w * 0.41F)) * r);
        }
        // con la cadena larga colgando, el pedazo corto del modelo no se ve
        pose.hide(g.bone("cadena"), fase() >= 3 || cadena() != null);
    }

    /** Hacia dónde ha mirado (giro, cabeceo) en los últimos 24 instantes; el primero es ahora. */
    private float[] estela(AnimHost h, float giro, float cabeceo) {
        Object o = h.data.get("estela");
        float[] v;
        if (o instanceof float[] a) {
            v = a;
        } else {
            v = new float[49];
            for (int i = 0; i < 24; i++) {
                v[i * 2] = giro;
                v[i * 2 + 1] = cabeceo;
            }
            v[48] = tickCount;
            h.data.put("estela", v);
        }
        for (int n = (int) Mth.clamp(tickCount - v[48], 0, 23); n > 0; n--) {
            System.arraycopy(v, 0, v, 2, 46);
        }
        v[48] = tickCount;
        v[0] = giro;
        v[1] = cabeceo;
        return v;
    }

    /** (Cliente) Dónde se dibujó ese cristal en el último cuadro (null si todavía no). */
    public Vec3 cristalCliente(int i, float pt) {
        return axHost().data.get("d" + i) instanceof Vec3 b ? new Vec3(Mth.lerp(pt, xo, getX()), Mth.lerp(pt, yo, getY()), Mth.lerp(pt, zo, getZ())).add(b) : null;
    }

    /** (Cliente) Dónde está su boca ahora mismo, con la animación que tenga (null si todavía no se dibuja). */
    public Vec3 bocaCliente(float pt) {
        return axHost().data.get("boca") instanceof Vec3 b ? new Vec3(Mth.lerp(pt, xo, getX()), Mth.lerp(pt, yo, getY()), Mth.lerp(pt, zo, getZ())).add(b) : null;
    }

    /** (Cliente) El color con el que le arde el pecho: late despacio, más aprisa mientras menos vida le queda, y se desboca con la estrella. */
    public int latido(float pt) {
        float t = tickCount + pt, vida = Mth.clamp(getHealth() / getMaxHealth(), 0, 1);
        int m = momento();
        boolean estrella = m == NOVA && etapa() > 0;
        float ritmo = estrella ? 0.9F : 0.16F + 0.22F * (1 - vida), p = 0.5F + 0.5F * (float) Math.sin(t * ritmo);
        float k = (m == DERRIBADO || m == AGOTADO ? 0.30F : estrella ? 0.85F : 0.62F) + 0.20F * p * p;
        if (deathTime > 0) {
            k *= Math.max(0, 1 - deathTime / 110F) * (0.6F + 0.4F * (float) Math.sin(t * 1.3F));
        }
        boolean furia = fase() >= 3;
        int r = (int) (255 * Math.min(1, k * (furia ? 1.15F : 1))), g = (int) (255 * k * (furia ? 0.62F : 0.92F)), b = (int) (255 * Math.min(1, k * (furia ? 0.80F : 1)));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static float suaviza(AnimHost h, String k, float v) {
        Object o = h.data.get("s_" + k);
        float antes = o instanceof Float f ? f : v, n = antes + (v - antes) * 0.10F;
        h.data.put("s_" + k, n);
        return n;
    }

    /** (Cliente) El animador, para quien dibuja. */
    public Animator animador() {
        return axHost().animator();
    }
}
