package com.harvestcrops.enemigo;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Pose;
import com.axeliscore.combat.Ataque;
import com.axeliscore.combat.Aviso;
import com.axeliscore.combat.Combate;
import com.axeliscore.combat.Despertar;
import com.axeliscore.combat.Fase;
import com.axeliscore.combat.Jefe;
import com.axeliscore.combat.Proyectil;
import com.axeliscore.combat.ProyectilTipo;
import com.axeliscore.fx.Fx;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Plat;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.granja.Granjas;
import com.harvestcrops.oleada.Oleadas;
import com.harvestcrops.registry.ModRegistry;
import com.harvestcrops.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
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
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * El Espantapájaros Maldito, jefe de la oleada 10 (la última de la temporada). Duerme enterrado en el centro de la granja y sale de la
 * tierra cuando llegan los jugadores. Tiene un solo palo por pierna, así que anda a brincos. Ataca:
 * <ul>
 *     <li><b>Guadañazo</b>: un corte en abanico enfrente (y corta los cultivos que alcanza).</li>
 *     <li><b>Calabazas</b>: avienta 3 (5 en la última fase) que caen en arco donde marca el suelo.</li>
 *     <li><b>Salto</b>: un brinco enorme que cae con todo sobre el objetivo.</li>
 *     <li><b>Raíces</b>: clava los brazos en la tierra y brotan raíces bajo los jugadores (los atoran).</li>
 *     <li><b>Bajo tierra</b> (fase 2): se hunde, persigue a alguien por debajo y sale de golpe bajo sus pies. Abajo no recibe daño.</li>
 *     <li><b>Absorber</b> (fase 2): le chupa la vida a la cosecha para curarse; si le pegan fuerte mientras, se queda aturdido.</li>
 *     <li><b>Calabaza gigante</b> (fase 3): la levanta sobre su cabeza y la avienta: un círculo enorme.</li>
 * </ul>
 * Al entrar a la fase 2 (y otra vez en la 3) planta <b>señuelos</b>: espantapájaros de paja que sueltan cuervitos y, mientras vivan,
 * lo protegen (recibe la mitad del daño; se ve un hilo de luz de cada uno hasta él). Como todos los de la granja: solo le hacen daño
 * los que juegan limpio, trae más vida con más gente en la zona y se mete a la tierra si se acaba la oleada.
 */
public class Espantajo extends Jefe implements Enemigo {
    private static final String M = HarvestCrops.MODID;
    /** Gravedad de las calabazas (bloques por tick²): con arrastre 1 el tiro cae justo donde se apunta (ver {@link #tiro}). */
    private static final float G = 0.05F, G_GIGANTE = 0.04F;
    public static final ProyectilTipo CALABAZA = ProyectilTipo.registrar(new ProyectilTipo(M, "calabaza").modelo(Ids.rl(M, "geo/calabaza.geo.json"),
            Ids.rl(M, "textures/entity/calabaza.png"), 1.5F).gira(16F).gravedad(G).arrastre(1F).vida(60).dano(0).impacto("", ""));
    public static final ProyectilTipo CALABAZA_PODRIDA = ProyectilTipo.registrar(new ProyectilTipo(M, "calabaza_podrida").modelo(
            Ids.rl(M, "geo/calabaza_podrida.geo.json"), Ids.rl(M, "textures/entity/calabaza_podrida.png"), 1.5F).gira(16F).gravedad(G).arrastre(1F)
            .vida(60).dano(0).impacto("", ""));
    public static final ProyectilTipo CALABAZA_GIGANTE = ProyectilTipo.registrar(new ProyectilTipo(M, "calabaza_gigante").modelo(
            Ids.rl(M, "geo/calabaza_gigante.geo.json"), Ids.rl(M, "textures/entity/calabaza_gigante.png"), 2F).gira(7F).gravedad(G_GIGANTE)
            .arrastre(1F).vida(80).dano(0).impacto("", ""));
    static final float GUADANA_DMG = 9, CALABAZA_DMG = 6, SALTO_DMG = 10, RAIZ_DMG = 5, TUNEL_DMG = 11, GIGANTE_DMG = 15;
    /** Sus golpes no le hacen nada a los otros enemigos de la granja (ni los empujan). */
    private static final Predicate<LivingEntity> NO_ENEMIGO = e -> !(e instanceof Enemigo);

    private static final Ataque GUADANAZO = new Ataque("guadanazo").clip("guadanazo").dura(30).golpe(15).distancia(0, 5.5F).peso(4).espera(30)
            .despues(18).alEmpezar((j, t) -> ((Espantajo) j).empezarGuadana(t)).alGolpe((j, t) -> ((Espantajo) j).guadana());
    private static final Ataque LANZAR = new Ataque("lanzar").clip("lanzar").dura(22).golpe(11).distancia(4.5F, 32).peso(3).espera(50).despues(22)
            .alGolpe((j, t) -> ((Espantajo) j).calabazas(t));
    private static final Ataque SALTO = new Ataque("salto").clip("salto").dura(32).golpe(25).distancia(7, 22).peso(2).espera(90).despues(22)
            .alEmpezar((j, t) -> ((Espantajo) j).empezarSalto(t)).mientras((j, t, k) -> ((Espantajo) j).salto(k))
            .alGolpe((j, t) -> ((Espantajo) j).aterrizaSalto());
    private static final Ataque RAICES = new Ataque("raices").clip("raices").dura(32).golpe(15).distancia(0, 28).peso(2).espera(110).despues(22)
            .alEmpezar((j, t) -> ((Espantajo) j).raices());
    private static final Ataque BAJO_TIERRA = new Ataque("bajo_tierra").clip("hundirse").dura(80).golpe(20).distancia(6, 40).peso(2).espera(220)
            .despues(20).alEmpezar((j, t) -> ((Espantajo) j).empezarTunel(t)).mientras((j, t, k) -> ((Espantajo) j).tunel(t, k));
    private static final Ataque ABSORBER = new Ataque("absorber").clip("absorber").dura(100).golpe(10).distancia(0, 64).peso(2).espera(440)
            .despues(20).alEmpezar((j, t) -> ((Espantajo) j).empezarAbsorber()).mientras((j, t, k) -> ((Espantajo) j).absorber(k));
    private static final Ataque GIGANTE = new Ataque("gigante").clip("gigante").dura(48).golpe(32).distancia(4, 40).peso(3).espera(150)
            .despues(25).alEmpezar((j, t) -> ((Espantajo) j).apuntarGigante(t)).alGolpe((j, t) -> ((Espantajo) j).lanzarGigante());
    /** Aturdido (no se elige solo: lo pone {@link #interrumpir} cuando le pegan fuerte mientras absorbe). Recibe 50 % más de daño. */
    static final Ataque ATURDIDO = new Ataque("aturdido").clip("aturdido").dura(60).golpe(-1).espera(0).despues(15)
            .mientras((j, t, k) -> ((Espantajo) j).aturdido(k));

    private static final List<Fase> FASES = List.of(
            new Fase(1F).color(BossEvent.BossBarColor.YELLOW).musica(M + ":musica.espantajo_1").ataque(GUADANAZO).ataque(LANZAR).ataque(SALTO)
                    .ataque(RAICES),
            new Fase(0.6F).color(BossEvent.BossBarColor.RED).titulo(Component.translatable(M + ".espantajo.fase2"), 0xFF8A2A)
                    .subtitulo(Component.translatable(M + ".espantajo.fase2_sub")).entrada("risa", 40).dano(1.15F).rapidez(1.2F).aspecto(1)
                    .musica(M + ":musica.espantajo_2").alEntrar(j -> ((Espantajo) j).plantarSenuelos(3)).ataque(GUADANAZO).ataque(LANZAR)
                    .ataque(SALTO).ataque(RAICES).ataque(BAJO_TIERRA).ataque(ABSORBER),
            new Fase(0.25F).color(BossEvent.BossBarColor.GREEN).titulo(Component.translatable(M + ".espantajo.fase3"), 0x7CFF4A)
                    .subtitulo(Component.translatable(M + ".espantajo.fase3_sub")).entrada("risa", 40).dano(1.3F).rapidez(1.4F).aspecto(2)
                    .musica(M + ":musica.espantajo_3").alEntrar(j -> ((Espantajo) j).plantarSenuelos(2)).ataque(GUADANAZO).ataque(LANZAR)
                    .ataque(GIGANTE).ataque(SALTO).ataque(RAICES).ataque(BAJO_TIERRA).ataque(ABSORBER));

    /** Duerme enterrado (no se ve) y sale cuando un jugador llega a 40 bloques: tiembla la tierra, sale, se prende su cara y se ríe. */
    private static final Despertar DESPERTAR = new Despertar("enterrado", "emerger", 60).distancia(40)
            .titulo(Component.translatable("entity." + M + ".espantajo"), Component.translatable(M + ".espantajo.lema"), 0xFFB347);

    private UUID granja;
    private float vidaBase = -1;
    private int yendose = -1;
    /** Brincos: cuánto espera en el suelo, cuándo despega y si va en el aire. */
    private int brincoEn = 20, impulsoEn = -1;
    private boolean enElAire;
    /** Recién salido de la tierra: unos ticks echando tierra. */
    private int saliendo;
    private boolean dormia = true;
    private Vec3 saltoDesde, saltoHasta, gigante;
    private int giganteT;
    private Aviso tunel, avisoGigante;
    private float danoAbsorber, curado;
    private final List<UUID> senuelos = new ArrayList<>();
    private int vivos, escudoEn;

    public Espantajo(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 360.0).add(Attributes.ARMOR, 6.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected List<Fase> fases() {
        return FASES;
    }

    @Override
    protected Despertar despertar() {
        return DESPERTAR;
    }

    @Override
    protected int ticksMuerte() {
        return 52; // lo que dura su animación "death" (2.6 s)
    }

    @Override
    protected double alcanceCaminar() {
        return 999; // no camina: brinca (aiStep)
    }

    @Override
    protected void registerGoals() {
        // solo elige a quién atacar; los brincos los lleva aiStep
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Qué tan rápido brinca en cada fase (igual que la rapidez de sus fases). */
    private float rapidez() {
        return fase() >= 2 ? 1.4F : fase() == 1 ? 1.2F : 1F;
    }

    /** (Pruebas) Ya despierto, sin la animación de salir. */
    public void despierto() {
        dormir(false);
        dormia = false;
    }

    /** Un ataque por su nombre (también "aturdido", que no está en las fases): para el comando de pruebas. */
    public Ataque ataquePrueba(String id) {
        return "aturdido".equals(id) ? ATURDIDO : buscarAtaque(id);
    }

    // ------------------------------------------------------------------ granja (Enemigo)

    @Override
    public UUID granja() {
        return granja;
    }

    @Override
    public void unirse(Granja g, float multVida) {
        this.granja = g.id;
        escalar(multVida);
        setHealth(getMaxHealth());
    }

    @Override
    public void escalar(float k) {
        var at = getAttribute(Attributes.MAX_HEALTH);
        if (at == null) {
            return;
        }
        if (vidaBase < 0) {
            vidaBase = (float) at.getBaseValue();
        }
        float parte = getMaxHealth() > 0 ? getHealth() / getMaxHealth() : 1;
        at.setBaseValue(Math.max(1, vidaBase * k));
        setHealth(Math.max(1, getMaxHealth() * parte));
    }

    @Override
    public void irse() {
        if (yendose < 0) {
            yendose = 0;
        }
    }

    private Granja miGranja() {
        return level() instanceof ServerLevel sl ? Granjas.porId(sl.getServer(), granja) : null;
    }

    private boolean golpeValido(DamageSource src) {
        if (src.getEntity() instanceof Player p) {
            return !p.isCreative() && !p.isSpectator();
        }
        return !(src.getEntity() instanceof Enemigo);
    }

    /** Bajo tierra (no se ve): no recibe daño (salvo /kill). */
    private boolean protegido(DamageSource src) {
        return isInvisible() && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
    //$$     if (!golpeValido(source) || protegido(source)) {
    //$$         return false;
    //$$     }
    //$$     if (source.getEntity() instanceof ServerPlayer p) {
    //$$         amount *= com.harvestcrops.economia.Mejoras.danoContraPlagas(p);
    //$$     }
    //$$     return super.hurtServer(level, source, amount);
    //$$ }
    //#else
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide()) {
            if (!golpeValido(source) || protegido(source)) {
                return false;
            }
            if (source.getEntity() instanceof ServerPlayer p) {
                amount *= com.harvestcrops.economia.Mejoras.danoContraPlagas(p);
            }
        }
        return super.hurt(source, amount);
    }
    //#endif

    /** (Lo llama el Core al recibir daño) los señuelos lo protegen, aturdido recibe más, y si absorbe, cuenta cuánto le pegan. */
    @Override
    public float alRecibirDano(DamageSource src, float amount) {
        if (src != null && src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return amount; // /kill y las pruebas: sin escudo, aunque esté dormido
        }
        amount = super.alRecibirDano(src, amount);
        if (amount <= 0F || level().isClientSide()) {
            return amount;
        }
        if (ataqueActual() == ABSORBER) {
            danoAbsorber += amount;
            if (danoAbsorber >= getMaxHealth() * 0.07F) {
                interrumpir();
            }
        }
        if (ataqueActual() == ATURDIDO) {
            amount *= 1.5F;
        }
        if (vivos > 0) {
            amount *= 0.5F;
            escudo();
        }
        return amount;
    }

    @Override
    public boolean isPickable() {
        return !isInvisible() && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return !isInvisible() && super.isPushable();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) {
            setInvisible(false);
            quitarAvisos();
            ServerPlayer quien = source.getEntity() instanceof ServerPlayer p ? p : null;
            Granjas.derrotado(sl, this, quien, 220);
            // a todos los que pelearon: su parte (es el jefe de la temporada)
            Granja g = miGranja();
            if (g != null) {
                for (UUID u : g.participantes) {
                    ServerPlayer p = sl.getServer().getPlayerList().getPlayer(u);
                    if (p != null && p != quien && Granjas.valido(p)) {
                        com.harvestcrops.economia.Dinero.sumar(p, 90, "jefe");
                    }
                }
            }
            // sin él, sus señuelos se secan
            for (UUID id : senuelos) {
                if (sl.getEntity(id) instanceof Senuelo s && s.isAlive()) {
                    s.secarse();
                }
            }
            senuelos.clear();
            vivos = 0;
            Combate.particulas(sl, "explosion", position().add(0, 1.5, 0), 3, 0.6, 0.8, 0.6, 0);
            HarvestCrops.LOGGER.info("HARVEST_JEFE espantajo derrotado");
        }
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) {
        return ModSounds.TODOS.get("espantajo.paja").get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return null; // suena en su animación de morir
    }

    @Override
    protected float getSoundVolume() {
        return 0.8F;
    }

    // ------------------------------------------------------------------ cada tick

    @Override
    public void aiStep() {
        super.aiStep();
        resetFallDistance();
        if (level().isClientSide() || isNoAi() || deathTime > 0) {
            return;
        }
        getNavigation().stop();
        if (yendose >= 0) {
            // se acabó la oleada sin derrotarlo: se mete a la tierra y se va
            if (yendose == 0) {
                playAction("hundirse");
                tierra(position(), 1.5, 3);
            }
            if (++yendose > 24) {
                discard();
            }
            return;
        }
        Granja g = miGranja();
        if (tickCount % 20 == 0 && (g == null || g.estado != Granja.Estado.OLEADA)) {
            irse();
            return;
        }
        vivos = contarSenuelos();
        if (vivos > 0 && tickCount % 4 == 0) {
            lazos();
        }
        if (isInvisible() && ataqueActual() != BAJO_TIERRA) {
            setInvisible(false); // por si lo cortó otra cosa (cambio de fase)
        }
        if (dormia && !dormido()) {
            saliendo = 36; // acaba de despertar: la tierra se abre mientras sube
        }
        dormia = dormido();
        if (saliendo > 0) {
            if (--saliendo % 4 == 0) {
                tierra(position(), 1.8, 2);
            }
            if (saliendo == 4) {
                Fx.shakeNear(this, 24, 0.5F, 12);
            }
        }
        if (dormido() || entrando() || ataqueActual() != null) {
            return;
        }
        LivingEntity t = getTarget();
        if (t != null && !t.isAlive()) {
            t = null;
        }
        // mira a su objetivo (el cuerpo entero: no tiene cuello)
        if (t != null && onGround() && impulsoEn < 0) {
            float quiere = Combate.giro(position(), t.position());
            float nuevo = getYRot() + Mth.clamp(Mth.wrapDegrees(quiere - getYRot()), -9F, 9F);
            setYRot(nuevo);
            this.yBodyRot = nuevo;
        }
        // a brincos (tiene un solo palo)
        if (onGround()) {
            if (enElAire) {
                enElAire = false;
                aterriza();
            }
            if (impulsoEn < 0 && --brincoEn <= 0 && destinoBrinco(t, g) != null) {
                playAction("brinco");
                impulsoEn = 3;
            }
        }
        if (impulsoEn > 0 && --impulsoEn == 0) {
            impulsoEn = -1;
            brincar(destinoBrinco(t, g));
        }
    }

    /** Hacia dónde brinca: hacia su objetivo (hasta tenerlo cerca); si no hay o se fue lejos de la granja, de vuelta al centro. */
    private Vec3 destinoBrinco(LivingEntity t, Granja g) {
        Vec3 centro = g != null ? Vec3.atBottomCenterOf(g.centro()) : null;
        boolean lejos = t != null && centro != null && t.position().distanceTo(centro) > g.radio + 12;
        if (t != null && !lejos) {
            return distanceTo(t) > 4.2 ? t.position() : null;
        }
        if (centro != null && position().distanceTo(centro) > Math.max(4, g.radio * 0.5)) {
            return centro;
        }
        return null;
    }

    private void brincar(Vec3 meta) {
        brincoEn = Math.round(6 / rapidez());
        if (meta == null) {
            return;
        }
        Vec3 d = new Vec3(meta.x - getX(), 0, meta.z - getZ());
        double largo = d.length();
        if (largo < 0.01) {
            return;
        }
        float giro = Combate.giro(position(), meta);
        setYRot(giro);
        this.yBodyRot = giro;
        this.yHeadRot = giro;
        // ~7.4 veces la velocidad es lo que avanza en el aire: que no se pase del objetivo
        double v = Mth.clamp((largo - 2.0) / 7.4, 0.12, 0.42 * rapidez());
        setDeltaMovement(d.x / largo * v, 0.42, d.z / largo * v);
        enElAire = true;
    }

    private void aterriza() {
        Combate.sonido(level(), position(), M + ":espantajo.aterriza", 1.1F, 0.9F + getRandom().nextFloat() * 0.2F);
        tierra(position(), 0.8, 1);
        brincoEn = Math.round(6 / rapidez());
    }

    @Override
    protected void cambiarFase(int n) {
        quitarAvisos();
        setInvisible(false);
        super.cambiarFase(n);
    }

    private void quitarAvisos() {
        if (avisoGigante != null) {
            avisoGigante.discard();
            avisoGigante = null;
        }
        if (tunel != null) {
            tunel.discard();
            tunel = null;
        }
    }

    // ------------------------------------------------------------------ los señuelos

    void plantarSenuelos(int n) {
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        Granja g = miGranja();
        contarSenuelos();
        n = Math.min(n, 4 - senuelos.size());
        Vec3 centro = g != null ? Vec3.atBottomCenterOf(g.centro()) : position();
        double base = getRandom().nextDouble() * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            double a = base + i * Math.PI * 2 / n;
            double d = 8 + getRandom().nextDouble() * 4;
            Vec3 p = position().add(Math.cos(a) * d, 0, Math.sin(a) * d);
            if (g != null) {
                // dentro de la granja
                Vec3 r = new Vec3(p.x - centro.x, 0, p.z - centro.z);
                double max = Math.max(3, g.radio - 2);
                if (r.length() > max) {
                    p = centro.add(r.normalize().scale(max)).add(0, p.y - centro.y, 0);
                }
            }
            p = Combate.alSuelo(sl, new Vec3(p.x, getY() + 4, p.z));
            Senuelo s = Plat.create(ModRegistry.SENUELO.get(), sl);
            if (s == null) {
                continue;
            }
            s.moveTo(p.x, p.y, p.z, Combate.giro(p, position()), 0);
            s.deJefe(this);
            if (g != null) {
                s.unirse(g, Oleadas.multVida(g));
                g.enemigos.add(s.getUUID());
            }
            sl.addFreshEntity(s);
            s.playAction("brotar");
            senuelos.add(s.getUUID());
            tierra(p, 1.2, 3);
        }
        vivos = senuelos.size();
        HarvestCrops.LOGGER.info("HARVEST_JEFE espantajo senuelos={}", vivos);
    }

    private int contarSenuelos() {
        if (!(level() instanceof ServerLevel sl)) {
            return 0;
        }
        senuelos.removeIf(id -> {
            Entity e = sl.getEntity(id);
            return e == null || !e.isAlive();
        });
        return senuelos.size();
    }

    /** Cuántos señuelos le quedan (servidor). */
    public int senuelosVivos() {
        return vivos;
    }

    /** Un hilo de luz de cada señuelo hasta él (así se sabe qué lo protege y dónde están). */
    private void lazos() {
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        String part = fase() >= 2 ? "minecraft:glow" : "minecraft:small_flame";
        Vec3 a = position().add(0, 2.4, 0);
        for (UUID id : senuelos) {
            Entity e = sl.getEntity(id);
            if (e == null) {
                continue;
            }
            Vec3 b = e.position().add(0, 1.9, 0);
            int n = Math.max(2, (int) (a.distanceTo(b) / 1.3));
            int desde = (tickCount / 4) % 2;
            for (int i = 1 + desde; i < n; i += 2) {
                Combate.particulas(sl, part, b.add(a.subtract(b).scale(i / (double) n)), 1, 0.02, 0.02, 0.02, 0);
            }
        }
    }

    /** Le pegaron con señuelos vivos: el golpe rebota (la mitad). */
    private void escudo() {
        if (tickCount < escudoEn) {
            return;
        }
        escudoEn = tickCount + 8;
        Combate.sonido(level(), position(), "minecraft:item.shield.block", 0.9F, 0.6F);
        Combate.particulas(level(), "magic", position().add(0, 2.2, 0), 10, 0.5, 0.8, 0.5, 0.1);
    }

    // ------------------------------------------------------------------ ataques

    void empezarGuadana(LivingEntity t) {
        float giro = t != null ? Combate.giro(position(), t.position()) : getYRot();
        Aviso.cono(level(), position(), giro, 5.5F, 150F, 15).color(Aviso.ROJO).dano(this, dano(GUADANA_DMG)).empuje(1.0, 0.35).soloA(NO_ENEMIGO)
                .lanzar();
    }

    void guadana() {
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        float giro = getYRot();
        for (int i = -5; i <= 5; i++) {
            Vec3 f = Combate.adelante(giro + i * 14F);
            Combate.particulas(sl, "minecraft:sweep_attack", position().add(f.scale(3.2)).add(0, 1.3, 0), 1, 0, 0, 0, 0);
        }
        // corta lo que crece enfrente
        Granja g = miGranja();
        if (g != null) {
            BlockPos c = blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-5, -1, -5), c.offset(5, 1, 5))) {
                Vec3 r = Vec3.atBottomCenterOf(p).subtract(position());
                double d = Math.sqrt(r.x * r.x + r.z * r.z);
                if (d > 5 || d < 0.5) {
                    continue;
                }
                float ang = Math.abs(Mth.wrapDegrees(Combate.giro(position(), Vec3.atBottomCenterOf(p)) - giro));
                if (ang <= 75 && g.dentro(p) && Granjas.esCultivo(sl.getBlockState(p)) && getRandom().nextFloat() < 0.35F) {
                    Granjas.comer(sl, g, p.immutable(), 2);
                }
            }
        }
    }

    void calabazas(LivingEntity t) {
        if (t == null) {
            return;
        }
        List<LivingEntity> blancos = jugadoresCerca(32);
        if (blancos.isEmpty()) {
            blancos = List.of(t);
        }
        int n = fase() >= 2 ? 5 : 3;
        ProyectilTipo tipo = fase() >= 2 ? CALABAZA_PODRIDA : CALABAZA;
        Vec3 desde = position().add(0, 2.7, 0).add(Combate.adelante(getYRot()).scale(0.7));
        for (int i = 0; i < n; i++) {
            LivingEntity b = i == 0 ? t : blancos.get(i % blancos.size());
            Vec3 p = b.position();
            if (i == 1) {
                // hacia donde mira (por si sale corriendo)
                p = p.add(b.getLookAngle().multiply(1, 0, 1).scale(3));
            } else if (i >= 2) {
                double a = getRandom().nextDouble() * Math.PI * 2, r = 2.2 + getRandom().nextDouble() * 2.5;
                p = p.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            }
            lanzarCalabaza(tipo, desde, p, i * 3);
        }
    }

    /** Una calabaza en arco que cae justo en el círculo naranja (el círculo es el que pega: la calabaza solo se ve). */
    private void lanzarCalabaza(ProyectilTipo tipo, Vec3 desde, Vec3 hasta, int extra) {
        Vec3 suelo = Combate.alSuelo(level(), hasta.add(0, 1.5, 0));
        int ticks = Mth.clamp((int) (14 + desde.distanceTo(suelo) * 0.55) + extra, 14, 44);
        Proyectil.lanzar(level(), tipo, this, desde, tiro(desde, suelo.add(0, 0.25, 0), ticks, G)).con(0F, e -> false);
        Aviso.circulo(level(), suelo, 2.2F, ticks).color(Aviso.NARANJA).dano(this, dano(CALABAZA_DMG)).empuje(0.6, 0.45).soloA(NO_ENEMIGO)
                .sonido(M + ":espantajo.calabaza", 1.5F, 0.9F + getRandom().nextFloat() * 0.2F).alTerminar(av -> reventar(av.position(), false))
                .lanzar();
    }

    /** La velocidad para caer en {@code hasta} justo en {@code ticks} (con la física del proyectil del Core y arrastre 1). */
    private static Vec3 tiro(Vec3 desde, Vec3 hasta, int ticks, float g) {
        double t = Math.max(1, ticks);
        return new Vec3((hasta.x - desde.x) / t, (hasta.y - desde.y + g * t * (t - 1) / 2.0) / t, (hasta.z - desde.z) / t);
    }

    /** La calabaza revienta: pedazos, y aplasta un poco lo sembrado. */
    private void reventar(Vec3 p, boolean grande) {
        Level l = level();
        BlockPos b = BlockPos.containing(p.x, p.y + 0.2, p.z);
        l.levelEvent(2001, b, Block.getId(Blocks.PUMPKIN.defaultBlockState()));
        if (grande) {
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + 0.4;
                l.levelEvent(2001, BlockPos.containing(p.x + Math.cos(a) * 2.2, p.y + 0.2, p.z + Math.sin(a) * 2.2),
                        Block.getId(Blocks.PUMPKIN.defaultBlockState()));
            }
            tierra(p, 4, 6);
        }
        aplastar(p, grande ? 3.5 : 1.2, grande ? 3 : 1, grande ? 0.7F : 0.35F);
    }

    /** Aplasta cultivos de la granja en un círculo. */
    private void aplastar(Vec3 c, double r, int fuerza, float prob) {
        Granja g = miGranja();
        if (g == null || !(level() instanceof ServerLevel sl)) {
            return;
        }
        BlockPos b = BlockPos.containing(c);
        int ri = (int) Math.ceil(r);
        for (BlockPos p : BlockPos.betweenClosed(b.offset(-ri, -1, -ri), b.offset(ri, 1, ri))) {
            double dx = p.getX() + 0.5 - c.x, dz = p.getZ() + 0.5 - c.z;
            if (dx * dx + dz * dz <= r * r && g.dentro(p) && Granjas.esCultivo(sl.getBlockState(p)) && getRandom().nextFloat() < prob) {
                Granjas.comer(sl, g, p.immutable(), fuerza);
            }
        }
    }

    void empezarSalto(LivingEntity t) {
        saltoDesde = position();
        saltoHasta = saltoDesde;
        if (t != null) {
            // cae antes del objetivo (lo ancho que es): el círculo lo cubre, pero no le cae encima
            Vec3 a = t.position().subtract(saltoDesde);
            double largo = Math.sqrt(a.x * a.x + a.z * a.z);
            double k = largo < 0.01 ? 0 : Math.max(0, largo - (getBbWidth() / 2 + 1.0)) / largo;
            saltoHasta = Combate.alSuelo(level(), new Vec3(saltoDesde.x + a.x * k, t.getY() + 0.5, saltoDesde.z + a.z * k));
        }
        Aviso.circulo(level(), saltoHasta, 4.2F, 25).color(Aviso.ROJO).dano(this, dano(SALTO_DMG)).empuje(1.0, 0.65).soloA(NO_ENEMIGO)
                .particulas("explosion").temblor(0.8F).lanzar();
    }

    void salto(int k) {
        if (saltoDesde == null || saltoHasta == null || k < 11 || k > 25) {
            return;
        }
        // despega en el tick 11 (como su animación) y cae en el 25
        float f = Math.min(1F, (k - 11) / 14F);
        double alto = Math.min(5.0, 1.5 + saltoDesde.distanceTo(saltoHasta) * 0.22) * Math.sin(Math.PI * f);
        setPos(saltoDesde.x + (saltoHasta.x - saltoDesde.x) * f, saltoDesde.y + (saltoHasta.y - saltoDesde.y) * f + alto,
                saltoDesde.z + (saltoHasta.z - saltoDesde.z) * f);
        setDeltaMovement(Vec3.ZERO);
        resetFallDistance();
    }

    void aterrizaSalto() {
        if (saltoHasta == null) {
            return;
        }
        tierra(saltoHasta, 3, 6);
        aplastar(saltoHasta, 3.2, 2, 0.6F);
        Combate.sonido(level(), saltoHasta, M + ":espantajo.aterriza", 2F, 0.75F);
        saltoDesde = saltoHasta = null;
    }

    void raices() {
        int max = fase() >= 2 ? 6 : 4, n = 0;
        for (LivingEntity p : jugadoresCerca(28)) {
            if (n++ >= max) {
                break;
            }
            raiz(p.position(), p);
        }
        // en la última fase también brotan alrededor de él
        if (fase() >= 2) {
            double base = getRandom().nextDouble() * Math.PI;
            for (int i = 0; i < 4; i++) {
                double a = base + i * Math.PI / 2;
                raiz(position().add(Math.cos(a) * 4.5, 0, Math.sin(a) * 4.5), null);
            }
        }
    }

    /** Raíces que brotan bajo alguien (lo siguen hasta poco antes de salir): pegan, levantan y atoran 2 s. */
    private void raiz(Vec3 donde, LivingEntity sigue) {
        Aviso a = Aviso.circulo(level(), donde, 2.0F, 27).color(Aviso.ROJO).dano(this, dano(RAIZ_DMG)).empuje(0.15, 0.75).soloA(NO_ENEMIGO)
                .sonido(M + ":espantajo.raices", 1.6F, 0.9F + getRandom().nextFloat() * 0.2F)
                .alPegar((av, e) -> Plat.efecto(e, "minecraft:slowness", 40, 3)).alTerminar(av -> tierra(av.position(), 1.6, 5));
        if (sigue != null) {
            a.seguir(sigue, 10);
        }
        a.lanzar();
    }

    void empezarTunel(LivingEntity t) {
        if (t == null) {
            return;
        }
        tunel = Aviso.circulo(level(), t.position(), 3.4F, 62).seguir(t, 14).color(Aviso.ROJO).dano(this, dano(TUNEL_DMG)).empuje(1.2, 0.95)
                .soloA(NO_ENEMIGO).temblor(0.8F).particulas("explosion").lanzar();
    }

    /** Bajo tierra: se hunde (tick 20), avanza por debajo levantando tierra y sale de golpe en el círculo (tick 56; pega en el 62). */
    void tunel(LivingEntity t, int k) {
        Vec3 donde = tunel != null && !tunel.isRemoved() ? tunel.position() : t != null ? t.position() : null;
        if (k == 20) {
            setInvisible(true);
            tierra(position(), 1.4, 4);
        } else if (k > 20 && k < 56) {
            if (donde != null && k % 3 == 0) {
                tierra(donde, 0.8, 1);
            }
        } else if (k == 56) {
            if (donde != null && libre(donde)) {
                moveTo(donde.x, donde.y, donde.z, getYRot(), 0);
                if (t != null) {
                    float giro = Combate.giro(position(), t.position());
                    setYRot(giro);
                    this.yBodyRot = giro;
                    this.yHeadRot = giro;
                }
            }
            setInvisible(false);
            playAction("brotar");
            tierra(position(), 2.0, 5);
            tunel = null;
        }
    }

    /** ¿Cabe ahí? (los bloques donde quedaría su cuerpo no tienen nada sólido). */
    private boolean libre(Vec3 p) {
        BlockPos b = BlockPos.containing(p.x, p.y + 0.1, p.z);
        for (int y = 0; y < 4; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos q = b.offset(dx, y, dz);
                    if (!level().getBlockState(q).getCollisionShape(level(), q).isEmpty()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    void empezarAbsorber() {
        danoAbsorber = 0;
        curado = 0;
    }

    /** Le chupa la vida a la cosecha: cada 6 ticks se come un poco de una planta y se cura (hasta 10 % de su vida). */
    void absorber(int k) {
        if (!(level() instanceof ServerLevel sl) || k < 10 || k > 92) {
            return;
        }
        if (k % 5 == 0) {
            Combate.particulas(sl, "minecraft:happy_villager", position().add(0, 2.8, 0), 6, 0.7, 0.5, 0.7, 0.02);
        }
        if (k % 6 != 0) {
            return;
        }
        Granja g = miGranja();
        if (g == null || g.cultivos.isEmpty()) {
            return;
        }
        BlockPos c = Granjas.cultivoAl(g, getRandom(), this, false, sl);
        if (c == null || c.distSqr(blockPosition()) > 22 * 22) {
            return;
        }
        Granjas.comer(sl, g, c, 1);
        // la vida sube por un hilo verde desde la planta hasta él
        Vec3 a = Vec3.atCenterOf(c), b = position().add(0, 2.6, 0);
        for (int i = 0; i <= 8; i++) {
            Combate.particulas(sl, "minecraft:happy_villager", a.add(b.subtract(a).scale(i / 8.0)), 1, 0.05, 0.05, 0.05, 0);
        }
        float cura = Math.min(getMaxHealth() * 0.012F, getMaxHealth() * 0.10F - curado);
        if (cura > 0) {
            heal(cura);
            curado += cura;
        }
    }

    /** Le pegaron fuerte mientras absorbía: se le cae la calabaza de lado y se queda aturdido. */
    private void interrumpir() {
        empezar(ATURDIDO, getTarget());
        Combate.sonido(level(), position(), M + ":espantajo.aturdido", 2F, 1F);
        Combate.particulas(level(), "crit", position().add(0, 3.2, 0), 24, 0.6, 0.3, 0.6, 0.25);
        for (Player p : level().players()) {
            if (p.distanceTo(this) < 40) {
                Plat.msg(p, Component.translatable(M + ".espantajo.interrumpido"), true);
            }
        }
        HarvestCrops.LOGGER.info("HARVEST_JEFE espantajo aturdido");
    }

    void aturdido(int k) {
        if (k % 6 == 0) {
            double a = k * 0.4;
            Combate.particulas(level(), "crit", position().add(Math.cos(a) * 0.7, 3.4, Math.sin(a) * 0.7), 3, 0.1, 0.05, 0.1, 0.05);
        }
    }

    void apuntarGigante(LivingEntity t) {
        Vec3 p = t != null ? t.position() : position().add(Combate.adelante(getYRot()).scale(8));
        gigante = Combate.alSuelo(level(), p.add(0, 1.5, 0));
        giganteT = Mth.clamp((int) (16 + position().add(0, 4.2, 0).distanceTo(gigante) * 0.5), 18, 34);
        avisoGigante = Aviso.circulo(level(), gigante, 5.2F, 32 + giganteT).color(Aviso.MORADO).dano(this, dano(GIGANTE_DMG)).empuje(1.6, 0.8)
                .soloA(NO_ENEMIGO).temblor(1.2F).particulas("explosion").sonido(M + ":espantajo.calabaza", 3F, 0.6F)
                .alTerminar(av -> reventar(av.position(), true)).lanzar();
    }

    void lanzarGigante() {
        if (gigante == null) {
            return;
        }
        Vec3 desde = position().add(0, 4.0, 0).add(Combate.adelante(getYRot()).scale(0.8));
        Proyectil.lanzar(level(), CALABAZA_GIGANTE, this, desde, tiro(desde, gigante.add(0, 0.6, 0), giganteT, G_GIGANTE)).con(0F, e -> false);
        avisoGigante = null; // ya va en camino: que pegue aunque cambie de fase
        gigante = null;
    }

    // ------------------------------------------------------------------ ayudas

    private List<LivingEntity> jugadoresCerca(double r) {
        List<LivingEntity> out = new ArrayList<>();
        for (Player p : level().players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator() && p.distanceTo(this) <= r) {
                out.add(p);
            }
        }
        out.sort(Comparator.comparingDouble(this::distanceTo));
        return out;
    }

    /** Tierra que salta (las partículas y el sonido de romper el bloque del suelo) en {@code n} puntos de un círculo. */
    private void tierra(Vec3 p, double r, int n) {
        Level l = level();
        for (int i = 0; i < n; i++) {
            double a = getRandom().nextDouble() * Math.PI * 2, d = i == 0 ? 0 : getRandom().nextDouble() * r;
            BlockPos arriba = BlockPos.containing(p.x + Math.cos(a) * d, p.y + 0.1, p.z + Math.sin(a) * d);
            BlockState st = l.getBlockState(arriba.below());
            if (st.isAir() || !st.getFluidState().isEmpty()) {
                st = Blocks.ROOTED_DIRT.defaultBlockState();
            }
            l.levelEvent(2001, arriba, Block.getId(st));
        }
    }

    // ------------------------------------------------------------------ animación

    @Override
    public void axAnimate(AnimHost h, float pt) {
        if (axDeath(h, "action")) {
            return;
        }
        var an = h.animator();
        if (dormido()) {
            // enterrado: la misma postura con la que empieza "emerger"
            var quieto = h.clip("enterrado");
            if (quieto != null) {
                an.play("action", quieto, 0F, 1F, false);
            }
            h.data.put("dormia", true);
            return;
        }
        if (h.data.remove("dormia") != null) {
            an.stop("action", 0.5F);
        }
        axActions(h, x -> "action");
        axHurt(h, "action");
        an.play("base", h.clip(onGround() ? "idle" : "aire"), 0.3F, 1F, false);
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        // la calabaza gigante solo existe en su ataque
        boolean gig = axDoing(h, "gigante");
        pose.hide(h.geo().bone("calabaza_gigante"), !gig);
        pose.hide(h.geo().bone("cg_cara"), !gig);
        var act = h.animator().get("action");
        if (deathTime <= 0 && !dormido() && (act == null || !act.playing())) {
            axLook(h, pose, pt, "head", null, 0.5F);
        }
    }
}
