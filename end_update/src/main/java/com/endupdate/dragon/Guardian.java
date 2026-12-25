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
import net.minecraft.world.entity.AreaEffectCloud;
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
 * El dragón del End, nuevo. Ya no hay que romper cristales: se le baja con SU cadena.
 * <ol>
 *     <li><b>Vuela</b> alrededor de la isla y lanza bolas. Las escamas lo cubren: casi no le duele nada.</li>
 *     <li><b>Baja</b> sobre un jugador y se queda flotando un momento: la cadena rota de su collar cuelga hasta el piso. Ahí se agarra
 *     ({@link Cadena}).</li>
 *     <li><b>Se lleva a quien se cuelgue</b> volando entre las torres. El jugador se balancea con sus teclas de caminar; si la cadena
 *     toca una torre, se enreda.</li>
 *     <li><b>El tirón</b> lo hace girar alrededor de la torre y estrellarse; la torre se le cae encima.</li>
 *     <li><b>Derribado</b>: unos segundos en los que todo le duele más. Luego se levanta y pelea en el suelo, y vuelve a volar.</li>
 * </ol>
 * Si nadie agarra la cadena dos veces seguidas, aterriza solo a pelear: nunca se queda dando vueltas para siempre. Todos los tiempos y
 * daños están aquí para ajustarlos fácil. No usa la física ni los caminos de Minecraft: es muy grande para ellos; se mueve con
 * {@link #aire} y {@link #suelo}.
 */
public class Guardian extends Jefe {
    public static final int VUELA = 0, BAJA = 1, FLOTA = 2, ARRASTRA = 3, TIRON = 4, CAE = 5, DERRIBADO = 6, LEVANTA = 7, SUELO = 8, DESPEGA = 9, ATERRIZA = 10, ENTRA = 11;
    public static final String[] NOMBRES = {"vuela", "baja", "flota", "arrastra", "tiron", "cae", "derribado", "levanta", "suelo", "despega", "aterriza", "entra"};
    private static final EntityDataAccessor<Integer> MOMENTO = SynchedEntityData.defineId(Guardian.class, EntityDataSerializers.INT);
    /** Tiene la cabeza abajo (muerde o echa su aliento). */
    private static final EntityDataAccessor<Boolean> AGACHADO = SynchedEntityData.defineId(Guardian.class, EntityDataSerializers.BOOLEAN);
    /** Por qué lado de la isla sale en su entrada. */
    private static final EntityDataAccessor<Float> ORILLA = SynchedEntityData.defineId(Guardian.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> CADENA = SynchedEntityData.defineId(Guardian.class, EntityDataSerializers.INT);

    // ---- cuánto dura cada cosa en cada fase (ticks), y qué tan fuerte pega
    static final int[] T_VUELA = {200, 160, 120}, T_FLOTA = {110, 90, 75}, T_DERRIBADO = {200, 180, 160}, T_SUELO = {380, 380, 440};
    static final int T_ARRASTRA = 380, T_TIRON = 30, T_CAE = 20, T_LEVANTA = 38, T_DESPEGA = 24, T_MUERTE = 150;
    /** La entrada: hasta cuándo sube del Vacío, hasta cuándo vuela al centro, y todo. */
    public static final int T_SUBE = 56, T_CENTRO = 112, T_ENTRA = 184;
    static final double LARGO_VUELA = 8, LARGO_ARRASTRA = 13, RADIO_VUELO = 58, RADIO_ANILLO = 29;
    /** Lo que se le quita de vida cuando se estrella. */
    static final float GOLPE_TORRE = 0.08F;
    /** Qué tan rápido camina en cada fase. */
    static final double[] PRISA = {1, 1.2, 1.4};
    static final int VIDA = 600, POR_JUGADOR = 300;

    private final Parte[] partes;
    private final Parte cabeza, cuello, pecho, cadera, cola1, cola2, alaI, alaD;

    // ---- (servidor)
    private int va;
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
    private boolean enseno;
    /** ¿Ya hizo su entrada? (una vez por dragón) */
    private boolean presentado;
    private double anguloEntrada;
    private int llegando;
    /** Dónde se plantó a flotar (null: todavía va hacia el jugador). */
    private Vec3 plantado;
    private double largo = LARGO_VUELA;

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
        partes = new Parte[] {cabeza, cuello, pecho, cadera, cola1, cola2, alaI, alaD};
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

    /** Recién llegado: más vida mientras más jugadores haya en el End. */
    void nacer() {
        int n = 0;
        for (Player p : level().players()) {
            if (!p.isSpectator() && p.distanceToSqr(0, p.getY(), 0) < 220 * 220) {
                n++;
            }
        }
        // (Minecraft no deja pasar de 1024)
        var a = getAttribute(Attributes.MAX_HEALTH);
        if (a != null) {
            a.setBaseValue(Math.min(1024, VIDA + POR_JUGADOR * Math.max(0, n - 1)));
        }
        setHealth(getMaxHealth());
        angulo = Math.atan2(getZ(), getX());
    }

    // ------------------------------------------------------------------ fases y ataques del suelo

    private static final Proporcional PROPORCIONAL = new Proporcional().maxGolpe(0.07F);

    private static final Ataque MORDIDA = new Ataque("mordida").clip("mordida").dura(24).golpe(11).distancia(0, 13).peso(4).espera(30).despues(26)
            .alEmpezar((j, t) -> Aviso.cono(j.level(), j.position(), j.getYRot(), 12F, 52, 11).dano(j, j.dano(12)).empuje(1.0, 0.35)
                    .sonido("minecraft:entity.evoker_fangs.attack", 1.6F, 0.6F).particulas("crit").temblor(0.4F).lanzar());
    private static final Ataque COLETAZO = new Ataque("coletazo").clip("coletazo").dura(30).golpe(14).distancia(0, 13).peso(2).espera(90).despues(26)
            .alEmpezar((j, t) -> Aviso.anillo(j.level(), j.position().add(Combate.adelante(j.getYRot()).scale(-3)), 13F, 3.5F, 14).alto(1.1)
                    .color(Aviso.AMARILLO).dano(j, j.dano(9)).empuje(1.5, 0.45).sonido("minecraft:entity.player.attack.sweep", 2F, 0.5F).particulas("cloud")
                    .temblor(0.5F).lanzar());
    private static final Ataque ALETAZO = new Ataque("aletazo").clip("aletazo").dura(31).golpe(15).distancia(4, 20).peso(2).espera(130).despues(24)
            .alEmpezar((j, t) -> Aviso.cono(j.level(), j.position(), j.getYRot(), 20F, 84, 15).color(Aviso.NARANJA).dano(j, j.dano(6)).empuje(2.3, 0.7)
                    .sonido("minecraft:entity.ender_dragon.flap", 3F, 0.6F).particulas("cloud").temblor(0.4F).lanzar());
    private static final Ataque ALIENTO = new Ataque("aliento").clip("aliento").dura(66).golpe(20).distancia(6, 26).peso(3).espera(170).despues(30)
            .alEmpezar((j, t) -> Combate.sonido(j.level(), j.position(), "minecraft:entity.ender_dragon.growl", 2F, 1.3F))
            .mientras((j, t, k) -> ((Guardian) j).alientoTick(k));
    /** Fase 2: usa la cadena como látigo. */
    private static final Ataque LATIGAZO = new Ataque("latigazo").clip("latigazo").dura(34).golpe(16).distancia(5, 24).peso(3).espera(80).despues(24)
            .alEmpezar((j, t) -> {
                for (int i = -1; i <= 1; i++) {
                    if (i == 0 || j.fase() >= 2) {
                        Aviso.linea(j.level(), j.position(), j.getYRot() + i * 26, 24F, 2.6F, 16 + Math.abs(i) * 5).color(Aviso.MORADO).dano(j, j.dano(10))
                                .empuje(1.0, 0.6).sonido("minecraft:block.chain.break", 2F, 0.6F).particulas("crit").temblor(0.5F).lanzar();
                    }
                }
            });
    /** Fase 3: ruge y la isla tiembla en anillos. */
    private static final Ataque RUGIDO = new Ataque("rugido").clip("rugido").dura(52).golpe(14).distancia(0, 30).peso(2).espera(220).despues(30)
            .alGolpe((j, t) -> {
                Combate.sonido(j.level(), j.position(), "minecraft:entity.ender_dragon.growl", 5F, 0.7F);
                Fx.shakeNear(j, 70, 0.9F, 34);
                onda(j, j.position(), 0);
            });

    private static void onda(Jefe j, Vec3 c, int n) {
        float in = 5F + n * 4.5F;
        Aviso a = Aviso.anillo(j.level(), c, in + 3.4F, in, 12).alto(0.9).color(Aviso.MORADO).dano(j, j.dano(7)).empuje(0.7, 0.4).particulas("dragon_breath")
                .sonido("minecraft:entity.generic.explode", 0.8F, 0.6F + n * 0.12F);
        if (n < 4) {
            a.alTerminar(x -> {
                if (j.isAlive()) {
                    onda(j, c, n + 1);
                }
            });
        }
        a.lanzar();
    }

    private static final List<Fase> FASES = List.of(
            new Fase(1F).color(BossEvent.BossBarColor.PURPLE).nombre(Component.translatable("end_update.dragon.fase1"))
                    .ataque(MORDIDA).ataque(COLETAZO).ataque(ALETAZO).ataque(ALIENTO),
            new Fase(0.66F).color(BossEvent.BossBarColor.PINK).nombre(Component.translatable("end_update.dragon.fase2"))
                    .titulo(Component.translatable("end_update.dragon.fase2"), 0xE08CFF).entrada("rugido", 50).sonidoEntrada("minecraft:entity.ender_dragon.growl")
                    .dano(1.15F).rapidez(1.2F).ataque(MORDIDA).ataque(COLETAZO).ataque(ALETAZO).ataque(ALIENTO).ataque(LATIGAZO),
            new Fase(0.33F).color(BossEvent.BossBarColor.RED).nombre(Component.translatable("end_update.dragon.fase3"))
                    .titulo(Component.translatable("end_update.dragon.fase3"), 0xFF5AA8).entrada("rugido", 50).sonidoEntrada("minecraft:entity.ender_dragon.growl")
                    .dano(1.3F).rapidez(1.45F).ataque(MORDIDA).ataque(COLETAZO).ataque(ALETAZO).ataque(ALIENTO).ataque(LATIGAZO).ataque(RUGIDO));

    @Override
    protected List<Fase> fases() {
        return FASES;
    }

    @Override
    public boolean barraAxelis() {
        return true;
    }

    @Override
    public double alcanceBarra() {
        return 200;
    }

    /** Las fases cambian solo cuando pelea de pie: en el aire o tirado en el piso el rugido no tendría sentido (y le comería tiempo al derribo). */
    @Override
    protected void cambiarFase(int n) {
        if (momento() == SUELO) {
            super.cambiarFase(n);
        }
    }

    @Override
    public Proporcional proporcional() {
        return PROPORCIONAL;
    }

    /** Solo pelea en el suelo si tiene enfrente a quien ataca; si no, primero se voltea. */
    @Override
    protected Ataque elegir(double d) {
        LivingEntity t = getTarget();
        return t == null || Math.abs(Mth.wrapDegrees(Combate.giro(position(), t.position()) - getYRot())) > 38 ? null : super.elegir(d);
    }

    /** En el aire no usa los ataques del suelo (y sin objetivo, {@link Jefe} no hace nada). */
    @Override
    public LivingEntity getTarget() {
        return momento() == SUELO || level().isClientSide() ? super.getTarget() : null;
    }

    /** El aliento: nubes que se quedan en el piso, en abanico delante de él. */
    void alientoTick(int k) {
        if (k < 20 || k > 58 || !(level() instanceof ServerLevel l)) {
            return;
        }
        if (k % 5 == 0) {
            Combate.sonido(l, position(), "minecraft:entity.ender_dragon.shoot", 1.6F, 0.6F);
        }
        float giro = getYRot() + (float) (-26 * Math.sin((k / 20.0 - 0.95) * 2.6));
        Vec3 dir = Combate.adelante(giro), boca = position().add(dir.scale(8.5)).add(0, 3.2, 0);
        for (int i = 0; i < 5; i++) {
            Vec3 v = dir.scale(0.5 + random.nextDouble() * 0.5).add((random.nextDouble() - 0.5) * 0.3, -0.10, (random.nextDouble() - 0.5) * 0.3);
            l.sendParticles(Ver.aliento(), boca.x, boca.y, boca.z, 0, v.x, v.y, v.z, 1.0);
        }
        if (k % 7 == 0) {
            double lejos = 11 + (k - 20) * 0.28;
            Vec3 p = Combate.alSuelo(l, position().add(dir.scale(lejos)).add(0, 2, 0));
            AreaEffectCloud c = new AreaEffectCloud(l, p.x, p.y, p.z);
            c.setOwner(this);
            Ver.nube(c);
            c.setRadius(2.6F);
            c.setDuration(110);
            c.setRadiusPerTick(-0.012F);
            c.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.HARM, 1, 0));
            l.addFreshEntity(c);
        }
    }

    // ------------------------------------------------------------------ en qué momento está

    public int momento() {
        return entityData.get(MOMENTO);
    }

    public boolean enElAire() {
        int m = momento();
        return m <= CAE || m == DESPEGA || m == ATERRIZA || m == ENTRA;
    }

    private int f(int[] t) {
        return t[Math.min(t.length - 1, fase())];
    }

    private void pasar(int m) {
        entityData.set(MOMENTO, m);
        va = 0;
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

    public String resumen() {
        return String.format(java.util.Locale.ROOT, "END_DRAGON momento=%s vida=%.0f/%.0f fase=%d pos=%.1f,%.1f,%.1f cadena=%s colgados=%d torres=%d", NOMBRES[momento()],
                getHealth(), getMaxHealth(), fase() + 1, getX(), getY(), getZ(), cadena != null, cadena == null ? 0 : cadena.getPassengers().size(), caidas.size());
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
                playSonido("minecraft:entity.ender_dragon.growl", 4F, 0.9F);
            }
            case ARRASTRA -> {
                angulo = Math.atan2(getZ(), getX());
                sentido = Combate.adelante(getYRot()).cross(new Vec3(getX(), 0, getZ())).y > 0 ? 1 : -1;
                playSonido("minecraft:entity.ender_dragon.growl", 5F, 1.2F);
            }
            case DERRIBADO -> soltarCadena();
            case LEVANTA -> {
                playAction("levanta");
                playSonido("minecraft:entity.ender_dragon.growl", 4F, 0.8F);
            }
            case DESPEGA -> {
                playAction("despega");
                playSonido("minecraft:entity.ender_dragon.flap", 5F, 0.6F);
                Fx.shakeNear(this, 40, 0.5F, 14);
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
                Pelea.sigue(this, l);
            }
            pensar(l);
            Ataque a = ataqueActual();
            entityData.set(AGACHADO, a != null && (a.id.equals("mordida") || a.id.equals("aliento")));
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
                if (!presentado && tickCount > 20 && presa() != null) {
                    presentado = true;
                    if (EndUpdate.entrada()) {
                        empezar(ENTRA);
                        break;
                    }
                }
                angulo += sentido * 0.95 / RADIO_VUELO;
                aire(new Vec3(Math.cos(angulo) * RADIO_VUELO, 92 + Math.sin(tickCount * 0.02) * 5, Math.sin(angulo) * RADIO_VUELO), 0.95, 0.07);
                if (va % (fase() == 0 ? 60 : 42) == 30) {
                    bola(l);
                }
                if (va > f(T_VUELA) && presa() != null) {
                    if (caidas.size() >= torres().size()) {
                        sinAgarrar = 2;     // ya no quedan torres: pelea en el suelo
                    }
                    empezar(sinAgarrar >= 2 ? ATERRIZA : BAJA);
                }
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
            case FLOTA -> flotar(l);
            case ARRASTRA -> arrastrar(l);
            case TIRON -> tiron(l);
            case CAE -> {
                double k = Math.min(1, va / (double) T_CAE);
                Vec3 p = desde.lerp(hasta, k).add(0, Math.sin(k * Math.PI) * 3.5 * (1 - k), 0);
                ir(p);
                if (va >= T_CAE) {
                    estrellarse(l);
                }
            }
            case DERRIBADO -> {
                suelo(null, 0);
                if (va % 9 == 0) {
                    l.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, getX(), getY() + 3, getZ(), 6, 3, 1, 3, 0.1);
                }
                if (va > f(T_DERRIBADO)) {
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
                boolean libre = ataqueActual() == null && !entrando();
                suelo(libre ? t : null, 0.24 * PRISA[Math.min(2, fase())]);
                if (libre && (va > f(T_SUELO) || t == null && va > 100)) {
                    empezar(DESPEGA);
                }
            }
            case DESPEGA -> {
                if (va > 9) {
                    ir(position().add(Combate.adelante(getYRot()).scale(0.35)).add(0, 0.75, 0));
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
        if (m == VUELA || m == ENTRA || m == BAJA || m == FLOTA || m == ARRASTRA || m == TIRON || m == CAE) {
            moverCadena(l);
        } else {
            soltarCadena();
        }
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
        ir(position().add(vel));
        if (vel.horizontalDistanceSqr() > 0.0025) {
            girar((float) Math.toDegrees(Math.atan2(-vel.x, vel.z)), 7F);
        }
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
            double dx = x - s.x(), dz = z - s.z(), d = Math.hypot(dx, dz), deja = s.radio() + 4;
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

    /** A quién le toca: alguien vivo que esté en la isla. */
    private ServerPlayer presa() {
        List<ServerPlayer> l = new ArrayList<>();
        for (Player p : level().players()) {
            if (p instanceof ServerPlayer sp && Combate.blanco(this, sp) && Math.hypot(sp.getX(), sp.getZ()) < 90) {
                l.add(sp);
            }
        }
        return l.isEmpty() ? null : l.get(random.nextInt(l.size()));
    }

    /** Hacia dónde queda la orilla por la que sale (la cámara se pone de ese lado). */
    public float anguloDeEntrada() {
        return entityData.get(ORILLA);
    }

    /** Sale del Vacío por la orilla más lejana del jugador. */
    private void prepararEntrada() {
        ServerPlayer p = presa();
        anguloEntrada = (p == null ? 0 : Math.atan2(p.getZ(), p.getX())) + 1.7;
        // por en medio de un hueco entre dos torres (hay una cada 36 grados)
        anguloEntrada = Math.toRadians(Math.floor(Math.toDegrees(anguloEntrada) / 36) * 36 + 18);
        entityData.set(ORILLA, (float) anguloEntrada);
        presentado = true;
        ir(new Vec3(Math.cos(anguloEntrada) * 84, 6, Math.sin(anguloEntrada) * 84));
        vel = new Vec3(0, 0.9, 0);
        float mira = Combate.giro(position(), Vec3.ZERO);
        setYRot(mira);
        yBodyRot = mira;
        yHeadRot = mira;
        for (Player q : level().players()) {
            if (q instanceof ServerPlayer s && Combate.blanco(this, s) && Math.hypot(s.getX(), s.getZ()) < 140) {
                // nadie muere por ver la entrada
                s.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, T_ENTRA + 20, 4, false, false, false));
                Combate.sonido(level(), s.position().add(0, -8, 0), "minecraft:entity.warden.heartbeat", 3F, 0.5F);
                Fx.shake(s, 0.35F, T_SUBE);
            }
        }
    }

    private void entrar(ServerLevel l) {
        double c = Math.cos(anguloEntrada), s = Math.sin(anguloEntrada), piso = piso(0, 0).y;
        if (va < T_SUBE) {
            // sube pegado a la orilla, en vertical
            aire(new Vec3(c * 80, piso + 46, s * 80), 1.35, 0.10);
            if (va % 4 == 0) {
                l.sendParticles(Ver.aliento(), getX(), getY() - 2, getZ(), 30, 3, 2, 3, 0.05);
            }
            if (va == 20) {
                playSonido("minecraft:entity.ender_dragon.growl", 8F, 0.7F);
            }
        } else {
            double y = piso + 9 + Math.sin(va * 0.33) * 0.5;
            // frena con tiempo: si no, se pasa del centro y regresa
            Vec3 m = new Vec3(0, va < T_CENTRO - 20 ? piso + 20 : y, 0);
            aire(m, Math.min(1.6, position().distanceTo(m) * 0.09 + 0.02), va < T_SUBE + 14 ? 0.10 : 0.22);
        }
        if (va % 21 == 5) {
            playSonido("minecraft:entity.ender_dragon.flap", 6F, 0.7F);
        }
        if (va >= T_CENTRO) {
            ServerPlayer p = presa();
            if (p != null) {
                girar(Combate.giro(position(), p.position()), 6F);
            }
        }
        if (va == T_CENTRO + 18) {
            playSonido("minecraft:entity.ender_dragon.growl", 10F, 0.6F);
            for (Player q : l.players()) {
                if (q instanceof ServerPlayer sp && q.distanceTo(this) < 160) {
                    Fx.shake(sp, 1F, 40);
                    Fx.titleAxelis(sp, getDisplayName(), Component.translatable("end_update.dragon.pista"), 0xC77CFF);
                }
            }
            for (int i = 0; i < 40; i++) {
                double a = i * Math.PI / 20;
                l.sendParticles(Ver.aliento(), getX(), piso + 1.5, getZ(), 0, Math.cos(a), 0.05, Math.sin(a), 0.9);
            }
        }
        if (va >= T_ENTRA) {
            empezar(VUELA);
        }
    }

    private void bola(ServerLevel l) {
        ServerPlayer p = presa();
        if (p == null) {
            return;
        }
        Vec3 boca = cabeza.position().add(0, 0.8, 0), d = p.getEyePosition().subtract(boca);
        Ver.bola(l, this, boca, d);
        playSonido("minecraft:entity.ender_dragon.shoot", 6F, 0.9F);
    }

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
        playSonido("minecraft:entity.ender_dragon.growl", 6F, 1F);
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
        if (va == 12 && !enseno) {
            for (Player q : l.players()) {
                if (q.distanceTo(this) < 90) {
                    Plat.msg(q, Component.translatable("end_update.dragon.agarra"), true);
                }
            }
        }
        if (va % 19 == 2) {
            playSonido("minecraft:entity.ender_dragon.flap", 4F, 0.8F);
        }
        // mientras, los obliga a moverse
        if (va > 30 && va % (fase() == 0 ? 44 : 32) == 0) {
            Aviso.circulo(l, presa.position(), 2.6F, 26).seguir(presa, 10).color(Aviso.MORADO).dano(this, dano(7)).empuje(0.5, 0.3).particulas("dragon_breath")
                    .sonido("minecraft:entity.dragon_fireball.explode", 1F, 1F).lanzar();
        }
        if (va > f(T_FLOTA)) {
            sinAgarrar++;
            empezar(VUELA);
        }
    }

    /** ¿La cadena está al alcance de alguien? */
    public boolean sePuedeAgarrar() {
        int m = momento();
        return isAlive() && (m == FLOTA || m == ARRASTRA);
    }

    void seAgarro(ServerPlayer p) {
        sinAgarrar = 0;
        enseno = true;
        playSonido("minecraft:block.chain.place", 3F, 0.6F);
        if (momento() == FLOTA) {
            empezar(ARRASTRA);
        }
    }

    /** Se lleva a los colgados en círculo entre las torres; de vez en cuando se sacude. */
    private void arrastrar(ServerLevel l) {
        angulo += sentido * 0.80 / RADIO_ANILLO;
        double y = Math.max(piso(Math.cos(angulo) * RADIO_ANILLO, Math.sin(angulo) * RADIO_ANILLO).y, 62) + 19;
        aire(new Vec3(Math.cos(angulo) * RADIO_ANILLO, y, Math.sin(angulo) * RADIO_ANILLO), va < 30 ? 1.0 : 0.86, va < 30 ? 0.06 : 0.10);
        if (va % 23 == 2) {
            playSonido("minecraft:entity.ender_dragon.flap", 4F, 0.9F);
        }
        if (cadena == null || cadena.getPassengers().isEmpty()) {
            empezar(VUELA);
            return;
        }
        // (un poco después de agarrarse: Minecraft pone ahí su propio letrero de "agáchate para bajar")
        if (va == 8 || va == 60) {
            for (Entity e : cadena.getPassengers()) {
                if (e instanceof Player p) {
                    Plat.msg(p, Component.translatable("end_update.dragon.balancea"), true);
                }
            }
        }
        if (fase() > 0 && va % (fase() == 1 ? 90 : 65) == 40) {
            // se sacude: un empujón hacia el centro
            Vec3 c = cadena.position();
            cadena.antes = c.add(new Vec3(c.x, 0, c.z).normalize().scale(0.55));
            playSonido("minecraft:entity.ender_dragon.hurt", 4F, 0.8F);
            Fx.shakeNear(cadena, 6, 0.5F, 10);
        }
        // las torres que siguen en pie llaman la atención a la altura de la cadena
        if (va % 8 == 0) {
            List<Ver.Torre> t = torres();
            for (int i = 0; i < t.size(); i++) {
                Ver.Torre s = t.get(i);
                if (!caidas.contains(i) && cadena.distanceToSqr(s.x(), cadena.getY(), s.z()) < 34 * 34) {
                    Combate.anillo(l, "end_rod", new Vec3(s.x() + 0.5, cadena.getY(), s.z() + 0.5), s.radio() + 0.7, 12);
                }
            }
        }
        int i = torreTocada();
        if (i >= 0) {
            enredar(i);
        } else if (va > T_ARRASTRA) {
            playSonido("minecraft:entity.ender_dragon.growl", 4F, 1F);
            empezar(VUELA);
        }
    }

    // ------------------------------------------------------------------ la cadena

    /** De dónde cuelga: el collar. */
    public Vec3 collar(float pt) {
        Vec3 p = new Vec3(Mth.lerp(pt, xo, getX()), Mth.lerp(pt, yo, getY()), Mth.lerp(pt, zo, getZ()));
        int m = momento();
        boolean quieto = m == FLOTA || m == ENTRA && flotando();
        double alto = quieto ? 6.6 : 4.3, frente = quieto ? 2.2 : 3.2;
        return p.add(Combate.adelante(Mth.rotLerp(pt, yBodyRotO, yBodyRot)).scale(frente)).add(0, alto, 0);
    }

    /** ¿Va tan despacio que aletea parado en el aire? */
    private boolean flotando() {
        return Math.hypot(getX() - xo, getZ() - zo) < 0.28 && Math.abs(getY() - yo) < 0.5;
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
            return;
        }
        int m = momento();
        // se alarga y se recoge poco a poco (al llevarse a alguien, primero lo levanta del piso)
        double quiere = m == ARRASTRA ? va < 25 ? 9 : LARGO_ARRASTRA : m == FLOTA ? 14 : LARGO_VUELA;
        largo += Mth.clamp(quiere - largo, -0.45, 0.15 + (m == FLOTA ? 0.2 : 0));
        Vec3 p = cadena.position(), v = p.subtract(cadena.antes == null ? p : cadena.antes).scale(0.985);
        v = v.add(0, -0.085, 0).add(empujon());
        Vec3 n = p.add(v);
        Vec3 d = n.subtract(a);
        double lejos = d.length();
        if (lejos > largo) {
            n = a.add(d.scale(largo / lejos));
        }
        if (m == FLOTA) {
            // la punta descansa en el piso, arrastrándose
            double piso = piso(n.x, n.z).y + 0.15;
            if (n.y < piso) {
                n = new Vec3(n.x, piso, n.z);
                if (tickCount % 10 == 0) {
                    Combate.anillo(l, "end_rod", n.add(0, 0.2, 0), 1.7, 10);        // aquí es
                }
                if (tickCount % 6 == 0) {
                    l.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, n.x, n.y + 0.2, n.z, 3, 0.3, 0.1, 0.3, 0.05);
                    Combate.sonido(l, n, "minecraft:block.chain.step", 1.4F, 0.6F);
                }
            }
        }
        cadena.antes = p;
        if (n.subtract(p).lengthSqr() > 9) {
            cadena.antes = n;           // un salto muy grande (un comando, un cambio de momento): que no salga disparada
        }
        cadena.setPos(n.x, n.y, n.z);
    }

    /** Lo que empujan los colgados: sus teclas de caminar, según hacia dónde miran. */
    private Vec3 empujon() {
        Vec3 s = Vec3.ZERO;
        int n = 0;
        for (Entity e : cadena.getPassengers()) {
            if (e instanceof LivingEntity p) {
                double y = Math.toRadians(p.getYRot()), c = Math.cos(y), q = Math.sin(y);
                s = s.add(-q * p.zza + c * p.xxa, 0, c * p.zza + q * p.xxa);
                n++;
            }
        }
        if (n == 0) {
            return Vec3.ZERO;
        }
        double k = s.length();
        return k < 0.01 ? Vec3.ZERO : s.scale(0.062 * Math.min(1, k) / k);
    }

    /** ¿La cadena está tocando una torre en pie? (su número, o -1) */
    private int torreTocada() {
        Vec3 a = collar(1F), p = cadena.position();
        List<Ver.Torre> t = torres();
        for (int i = 0; i < t.size(); i++) {
            Ver.Torre s = t.get(i);
            if (caidas.contains(i)) {
                continue;
            }
            for (double k = 1; k >= 0.55; k -= 0.15) {
                Vec3 q = a.lerp(p, k);
                if (q.y < s.alto() + 1.5 && Math.hypot(q.x - s.x() - 0.5, q.z - s.z() - 0.5) < s.radio() + 1.7) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** ¡Se enredó! Los colgados se sueltan y empieza el tirón. */
    private void enredar(int i) {
        Ver.Torre s = torres().get(i);
        caidas.add(i);
        Vec3 c = new Vec3(s.x() + 0.5, cadena.getY(), s.z() + 0.5), d = cadena.position().subtract(c);
        d = new Vec3(d.x, 0, d.z).normalize().scale(s.radio() + 0.8);
        gancho = c.add(d);
        for (Entity e : List.copyOf(cadena.getPassengers())) {
            if (e instanceof ServerPlayer p) {
                Fx.shake(p, 0.8F, 12);
                Plat.msg(p, Component.translatable("end_update.dragon.enredada"), true);
            }
        }
        cadena.ejectPassengers();
        cadena.setPos(gancho.x, gancho.y, gancho.z);
        cadena.fijar(new BlockPos(s.x(), s.radio(), s.z()));
        Vec3 r = position().subtract(gancho);
        radioTiron = Math.max(8, Math.hypot(r.x, r.z));
        anguloTiron = Math.atan2(r.z, r.x);
        giroTiron = vel.x * -Math.sin(anguloTiron) + vel.z * Math.cos(anguloTiron) >= 0 ? 1 : -1;
        Derrumbe q = new Derrumbe();
        q.torre = s;
        q.y = s.alto() + 6;
        q.piso = Mth.floor(piso(s.x() * 0.8, s.z() * 0.8).y) + 2;
        derrumbes.add(q);
        Combate.sonido(level(), gancho, "minecraft:block.chain.break", 6F, 0.5F);
        Combate.sonido(level(), gancho, "minecraft:block.bell.use", 6F, 0.5F);
        playSonido("minecraft:entity.ender_dragon.hurt", 6F, 0.6F);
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
        anguloTiron += giroTiron * (0.05 + 0.13 * k);
        double r = Mth.lerp(k, radioTiron, 9);
        Vec3 p = gancho.add(Math.cos(anguloTiron) * r, Mth.lerp(k, Math.max(3, getY() - gancho.y), 5), Math.sin(anguloTiron) * r);
        Vec3 antes = position();
        ir(position().lerp(p, 0.45));
        Vec3 v = position().subtract(antes);
        girar((float) Math.toDegrees(Math.atan2(-v.x, v.z)), 14F);
        if (va % 6 == 0) {
            l.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, gancho.x, gancho.y, gancho.z, 14, 0.8, 0.8, 0.8, 0.3);
            Combate.sonido(l, gancho, "minecraft:block.chain.hit", 3F, 0.6F);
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
        empezar(DERRIBADO);
        golpeDeAterrizaje(8F, 1.2F);
        playSonido("minecraft:entity.generic.explode", 5F, 0.5F);
        playSonido("minecraft:entity.ender_dragon.hurt", 6F, 0.5F);
        if (!derrumbes.isEmpty()) {
            for (Derrumbe d : derrumbes) {
                if (d.hacia == null) {
                    d.hacia = position();
                }
            }
        }
        // el golpe de la caída no puede matarlo: el último lo da un jugador
        setHealth(Math.max(1F, getHealth() - getMaxHealth() * GOLPE_TORRE));
        for (Player p : l.players()) {
            if (p.distanceTo(this) < 90) {
                Plat.msg(p, Component.translatable("end_update.dragon.derribado"), true);
            }
        }
        EndUpdate.LOGGER.info("END_UPDATE el dragón se estrelló, vida {}", getHealth());
    }

    private void golpeDeAterrizaje(float radio, float temblor) {
        Fx.shakeNear(this, 70, temblor, 24);
        if (level() instanceof ServerLevel l) {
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
                Plat.hurt(p, Combate.fuente(level(), this), dano(6));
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
            if (d.y == s.alto() + 6) {
                for (var c : l.getEntitiesOfClass(net.minecraft.world.entity.boss.enderdragon.EndCrystal.class, s.arriba())) {
                    l.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER, c.getX(), c.getY(), c.getZ(), 1, 0, 0, 0, 0);
                    Combate.sonido(l, c.position(), "minecraft:entity.generic.explode", 5F, 0.8F);
                    c.discard();
                }
                Combate.sonido(l, new Vec3(s.x(), s.alto(), s.z()), "minecraft:entity.warden.sonic_boom", 3F, 0.5F);
            }
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int capa = 0; capa < 1 && d.y > d.piso; capa++, d.y--) {
                int r = s.radio() + 1, sueltos = 0;
                for (int x = -r; x <= r; x++) {
                    for (int z = -r; z <= r; z++) {
                        m.set(s.x() + x, d.y, s.z() + z);
                        var b = l.getBlockState(m);
                        if (b.isAir()) {
                            continue;
                        }
                        l.setBlock(m, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
                        if (sueltos < 3 && random.nextInt(11) == 0 && b.is(net.minecraft.world.level.block.Blocks.OBSIDIAN)) {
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
            case DERRIBADO -> {
                poner(cabeza, 8.8, -1.6, 0);
                poner(cuello, 5.8, -0.6, 0);
                poner(pecho, 0.8, 0, 0);
                poner(cadera, -3.6, 0, 0);
                poner(cola1, -7.4, 0.6, 0.4);
                poner(cola2, -10.6, 1.2, 0.8);
                poner(alaI, -0.6, 6, 1.4);
                poner(alaD, -0.6, -6, 1.4);
            }
            case FLOTA -> {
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

    // ------------------------------------------------------------------ daño

    /** En el aire las escamas lo cubren; derribado le duele todo. */
    @Override
    public float alRecibirDano(float n) {
        n = super.alRecibirDano(n);
        int m = momento();
        return m == ENTRA ? 0 : m == DERRIBADO ? n * 1.6F : enElAire() ? n * 0.3F : n;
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
            soltarCadena();
            playSonido("minecraft:entity.ender_dragon.death", 6F, 0.9F);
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
            if (deathTime > 60 && deathTime % 12 == 0) {
                Fx.rayosCerca(l, position().add(0, 2.5, 0), 120, 0xFFE9A8FF, 40);
                l.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, getX(), getY() + 2, getZ(), 40, 4, 1.5, 4, 0.12);
            }
            if (deathTime == T_MUERTE - 24) {
                // le responden desde abajo
                for (Player p : l.players()) {
                    if (p instanceof ServerPlayer sp && Math.hypot(sp.getX(), sp.getZ()) < 200) {
                        Combate.sonido(l, sp.position().add(0, -12, 0), "minecraft:block.bell.resonate", 3F, 0.4F);
                        Combate.sonido(l, sp.position().add(0, -12, 0), "minecraft:block.bell.use", 3F, 0.4F);
                        Fx.shake(sp, 0.6F, 40);
                    }
                }
            }
            if (deathTime + 1 >= T_MUERTE && !isRemoved()) {
                l.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 2, getZ(), 6, 5, 1, 5, 0);
                Pelea.murio(this, l);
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
    //$$ }
    //#else
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MOMENTO, VUELA);
        entityData.define(CADENA, -1);
        entityData.define(AGACHADO, false);
        entityData.define(ORILLA, 0F);
    }
    //#endif

    private int[] caidasGuardar() {
        return caidas.stream().mapToInt(i -> i).toArray();
    }

    private void leer(boolean visto, boolean enSuelo, int[] torres) {
        presentado = visto;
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
    //$$     t.putIntArray("EuTorres", caidasGuardar());
    //$$ }
    //$$
    //$$ @Override
    //$$ protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput t) {
    //$$     super.readAdditionalSaveData(t);
    //$$     leer(t.getBooleanOr("EuVisto", false), t.getBooleanOr("EuSuelo", false), t.getIntArray("EuTorres").orElse(new int[0]));
    //$$ }
    //#else
    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putBoolean("EuSuelo", !enElAire());
        t.putBoolean("EuVisto", presentado);
        t.putIntArray("EuTorres", caidasGuardar());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        leer(t.getBoolean("EuVisto"), t.getBoolean("EuSuelo"), t.getIntArray("EuTorres"));
    }
    //#endif

    // ------------------------------------------------------------------ animación (cliente)

    @Override
    public void axAnimate(AnimHost h, float pt) {
        if (axDeath(h, "action")) {
            return;
        }
        String c = switch (momento()) {
            case FLOTA -> "flota";
            case ENTRA -> flotando() ? "flota" : "vuelo";
            case TIRON -> "tiron";
            case CAE -> "caida";
            case DERRIBADO -> "derribado";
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
        boolean vuela = m == VUELA || m == ENTRA || m == BAJA || m == ARRASTRA || m == DESPEGA || m == ATERRIZA;
        float ladeo = suaviza(h, "ladeo", vuela ? Mth.clamp(gira * 11F, -38, 38) : 0), cabeceo = suaviza(h, "cabeceo",
                vuela && va + Math.abs(sube) > 0.05F ? Mth.clamp((float) Math.toDegrees(Math.atan2(sube, Math.max(0.15F, va))), -42, 38) : 0);
        pose.addRot(g.bone("cuerpo"), -cabeceo * r, 0, ladeo * r);
        // con el cuello busca al jugador más cercano
        Player p = level().getNearestPlayer(this, 60);
        float giro = 0, alza = 0;
        if (p != null && (m == ENTRA && flotando() || m == SUELO && !entityData.get(AGACHADO) || m == FLOTA)) {
            Vec3 d = p.getEyePosition(pt).subtract(getX(), getY() + (m == FLOTA ? 9 : 8), getZ());
            giro = Mth.clamp(Mth.wrapDegrees(Combate.giro(Vec3.ZERO, d) - yBodyRot), -70, 70);
            alza = Mth.clamp((float) Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())), -50, 30);
        }
        giro = suaviza(h, "cuelloY", giro);
        alza = suaviza(h, "cuelloX", alza);
        for (int i = 1; i <= 5; i++) {
            pose.addRot(g.bone("cuello" + i), -alza * 0.07F * r, giro * 0.13F * r, 0);
        }
        pose.addRot(g.bone("cabeza"), -alza * 0.45F * r, giro * 0.30F * r, 0);
        // con la cadena larga colgando, el pedazo corto del modelo no se ve
        pose.hide(g.bone("cadena"), enElAire() && m != DESPEGA && m != ATERRIZA);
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
