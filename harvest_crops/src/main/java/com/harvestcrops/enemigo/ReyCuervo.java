package com.harvestcrops.enemigo;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Pose;
import com.axeliscore.combat.Ataque;
import com.axeliscore.combat.Aviso;
import com.axeliscore.combat.Combate;
import com.axeliscore.combat.Fase;
import com.axeliscore.combat.Jefe;
import com.axeliscore.combat.Proyectil;
import com.axeliscore.combat.ProyectilTipo;
import com.axeliscore.fx.Fx;
import com.axeliscore.plat.Ids;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.granja.Granjas;
import com.harvestcrops.oleada.Oleadas;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * El Rey Cuervo, jefe de la oleada 5 (y de la 10 en esta etapa). Vuela en círculos sobre la granja y ataca:
 * <ul>
 *     <li><b>Picada</b>: sube, marca en el suelo dónde va a caer y baja en flecha: golpea a los que estén ahí y aplasta los cultivos.</li>
 *     <li><b>Plumas</b>: barre con las alas y lanza un abanico de plumas filosas.</li>
 *     <li><b>Invocar</b>: grazna al cielo y llegan cuervitos (y blindados en la furia).</li>
 *     <li><b>Robo</b>: baja sobre lo más maduro y se lleva un buen pedazo de la cosecha.</li>
 *     <li><b>Tormenta</b> (furioso): gira con las alas abiertas y suelta plumas a todos lados.</li>
 *     <li><b>Ventarrón</b> (furioso): aletea con todo hacia alguien y avienta lejos a los que estén en el cono azul.</li>
 * </ul>
 * A veces, después de una picada, se le <b>atora el pico</b> en la tierra: 3 segundos quieto en el suelo recibiendo más daño.
 * Tres fases con su música (furioso al 55 %, último vuelo al 20 %). Como todos los de la granja: solo le hacen daño los que juegan limpio,
 * trae más vida con más gente en la zona y se va si se acaba la oleada.
 */
public class ReyCuervo extends Jefe implements Enemigo {
    private static final String M = HarvestCrops.MODID;
    public static final ProyectilTipo PLUMA = ProyectilTipo.registrar(new ProyectilTipo(M, "pluma").modelo(Ids.rl(M, "geo/pluma.geo.json"),
            Ids.rl(M, "textures/entity/pluma.png"), 1.2F).gravedad(0.004F).arrastre(0.995F).vida(70).dano(4).empuje(0.25F)
            .impacto("minecraft:entity.arrow.hit", "crit"));
    static final float PICADA_DMG = 9, PLUMA_DMG = 4;

    private static final Ataque PICADA = new Ataque("picada").clip("picada").dura(34).golpe(20).distancia(3, 40).peso(3).espera(70).despues(30)
            .alEmpezar((j, t) -> ((ReyCuervo) j).empezarPicada(t)).mientras((j, t, k) -> ((ReyCuervo) j).picada(k))
            .alGolpe((j, t) -> ((ReyCuervo) j).aterriza());
    private static final Ataque PLUMAS = new Ataque("plumas").clip("plumas").dura(24).golpe(11).distancia(0, 30).peso(3).espera(50).despues(25)
            .alGolpe((j, t) -> ((ReyCuervo) j).plumas(t, j.fase() >= 1 ? 7 : 5));
    private static final Ataque INVOCAR = new Ataque("invocar").clip("invocar").dura(40).golpe(12).distancia(0, 60).peso(2).espera(260)
            .despues(40).alGolpe((j, t) -> ((ReyCuervo) j).invocar());
    private static final Ataque ROBO = new Ataque("robo").clip("robo").dura(36).golpe(20).distancia(0, 60).peso(2).espera(180).despues(30)
            .alEmpezar((j, t) -> ((ReyCuervo) j).empezarRobo()).mientras((j, t, k) -> ((ReyCuervo) j).robo(k)).alGolpe((j, t) -> ((ReyCuervo) j).roba());
    private static final Ataque TORMENTA = new Ataque("tormenta").clip("tormenta").dura(48).golpe(12).distancia(0, 24).peso(2).espera(160)
            .despues(40).mientras((j, t, k) -> {
                if (k >= 12 && k <= 40 && k % 4 == 0) {
                    ((ReyCuervo) j).anilloPlumas(k * 9F);
                }
            });

    private static final Ataque VENTARRON = new Ataque("ventarron").clip("ventarron").dura(36).golpe(12).distancia(0, 16).peso(2).espera(140)
            .despues(25).alEmpezar((j, t) -> ((ReyCuervo) j).empezarVentarron(t)).alGolpe((j, t) -> ((ReyCuervo) j).ventarron());
    /** Se le atoró el pico en la tierra después de una picada (no se elige solo). Recibe 50 % más de daño. */
    static final Ataque ATORADO = new Ataque("atorado").clip("atorado").dura(60).golpe(-1).espera(0).despues(20)
            .mientras((j, t, k) -> ((ReyCuervo) j).atorado(k));

    private static final List<Fase> FASES = List.of(
            new Fase(1F).color(BossEvent.BossBarColor.PURPLE).musica(M + ":musica.rey_1").ataque(PICADA).ataque(PLUMAS).ataque(INVOCAR)
                    .ataque(ROBO),
            new Fase(0.55F).color(BossEvent.BossBarColor.RED).titulo(Component.translatable(M + ".rey.fase2"), 0xFF5A4A)
                    .subtitulo(Component.translatable(M + ".rey.fase2_sub")).entrada("caw", 30).dano(1.25F).rapidez(1.3F).aspecto(1)
                    .musica(M + ":musica.rey_2").ataque(PICADA).ataque(PLUMAS).ataque(INVOCAR).ataque(ROBO).ataque(TORMENTA).ataque(VENTARRON),
            new Fase(0.2F).color(BossEvent.BossBarColor.YELLOW).titulo(Component.translatable(M + ".rey.fase3"), 0xFFC040)
                    .subtitulo(Component.translatable(M + ".rey.fase3_sub")).entrada("invocar", 40).dano(1.4F).rapidez(1.55F).aspecto(2)
                    .musica(M + ":musica.rey_3").alEntrar(j -> ((ReyCuervo) j).invocar()).ataque(PICADA).ataque(TORMENTA).ataque(PLUMAS)
                    .ataque(INVOCAR).ataque(VENTARRON));

    private UUID granja;
    private float vidaBase = -1;
    private int yendose = -1;
    private double ang;
    /** Picada: de dónde a dónde. Robo: qué cultivo. */
    private Vec3 destino;
    private BlockPos robado;
    /** Esta picada termina con el pico atorado. */
    private boolean atorar;
    /** Ventarrón: desde dónde sopla (en el suelo). */
    private Vec3 soplo;

    public ReyCuervo(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.moveControl = new FlyingMoveControl(this, 10, true);
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 240.0).add(Attributes.ARMOR, 4.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.FLYING_SPEED, 0.9).add(Attributes.MOVEMENT_SPEED, 0.35).add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected List<Fase> fases() {
        return FASES;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new FlyingPathNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        // solo elige a quién atacar; el vuelo lo lleva aiStep
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected double alcanceCaminar() {
        return 999; // no camina: vuela en círculos (aiStep)
    }

    /** Un ataque por su nombre (también "atorado", que no está en las fases): para el comando de pruebas. */
    public Ataque ataquePrueba(String id) {
        if ("atorado".equals(id)) {
            // como si acabara de caer en picada aquí abajo (el suelo puede estar a más de 8 bloques: se busca bloque por bloque)
            BlockPos.MutableBlockPos m = blockPosition().mutable();
            for (int i = 0; i < 48 && level().getBlockState(m).getCollisionShape(level(), m).isEmpty(); i++) {
                m.move(0, -1, 0);
            }
            destino = Combate.alSuelo(level(), new Vec3(getX(), m.getY() + 1.5, getZ()));
            return ATORADO;
        }
        return buscarAtaque(id);
    }

    /** (Lo llama el Core al recibir daño) con el pico atorado recibe más. */
    @Override
    public float alRecibirDano(DamageSource src, float amount) {
        amount = super.alRecibirDano(src, amount);
        return ataqueActual() == ATORADO ? amount * 1.5F : amount;
    }

    // ------------------------------------------------------------------ granja (Enemigo)

    @Override
    public UUID granja() {
        return granja;
    }

    @Override
    public void unirse(Granja g, float multVida) {
        this.granja = g.id;
        escalar(multVida * 1.0F);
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

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
    //$$     if (!golpeValido(source)) {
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
            if (!golpeValido(source)) {
                return false;
            }
            if (source.getEntity() instanceof ServerPlayer p) {
                amount *= com.harvestcrops.economia.Mejoras.danoContraPlagas(p);
            }
        }
        return super.hurt(source, amount);
    }
    //#endif

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) {
            ServerPlayer quien = source.getEntity() instanceof ServerPlayer p ? p : null;
            Granjas.derrotado(sl, this, quien, 150);
            // a todos los que pelearon: su parte del botín del rey
            Granja g = miGranja();
            if (g != null) {
                for (UUID u : g.participantes) {
                    ServerPlayer p = sl.getServer().getPlayerList().getPlayer(u);
                    if (p != null && p != quien && Granjas.valido(p)) {
                        com.harvestcrops.economia.Dinero.sumar(p, 60, "jefe");
                    }
                }
            }
            Combate.particulas(sl, "explosion", position().add(0, 1, 0), 3, 0.6, 0.6, 0.6, 0);
            HarvestCrops.LOGGER.info("HARVEST_JEFE rey_cuervo derrotado");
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

    // ------------------------------------------------------------------ vuelo

    @Override
    public void aiStep() {
        super.aiStep();
        this.fallDistance = 0;
        this.setNoGravity(!isDeadOrDying());
        if (level().isClientSide() || isNoAi() || deathTime > 0) {
            return;
        }
        if (yendose >= 0) {
            setDeltaMovement(getDeltaMovement().add(0, 0.06, 0));
            if (++yendose > 100) {
                discard();
            }
            return;
        }
        Granja g = miGranja();
        if (tickCount % 20 == 0 && (g == null || g.estado != Granja.Estado.OLEADA)) {
            irse();
            return;
        }
        if (ataqueActual() != null || entrando()) {
            return;
        }
        // en círculos sobre el objetivo (o sobre la granja), alto y amenazante
        LivingEntity t = getTarget();
        Vec3 c = t != null && t.isAlive() ? t.position() : g != null ? Vec3.atBottomCenterOf(g.centro()) : position();
        ang += 0.035 * (1 + 0.25F * fase());
        double r = 8.5;
        double suelo = Combate.suelo(level(), c);
        double y = Math.max(c.y, suelo) + 6.5 + Math.sin(tickCount * 0.05) * 1.2;
        this.moveControl.setWantedPosition(c.x + Math.cos(ang) * r, y, c.z + Math.sin(ang) * r, 1.0);
        if (t != null) {
            getLookControl().setLookAt(t, 30F, 30F);
        }
    }

    // ------------------------------------------------------------------ ataques

    void empezarPicada(LivingEntity t) {
        Vec3 donde = t != null ? t.position() : position().add(Combate.adelante(getYRot()).scale(8));
        destino = Combate.alSuelo(level(), donde);
        Aviso.circulo(level(), destino, 3.4F, 20).color(Aviso.ROJO).dano(this, dano(PICADA_DMG)).empuje(1.1, 0.6).particulas("cloud")
                .temblor(0.5F).soloA(e -> !(e instanceof Enemigo)).lanzar();
    }

    void picada(int k) {
        if (destino == null) {
            return;
        }
        if (k == 21 && atorar) {
            // se le atoró el pico
            atorar = false;
            empezar(ATORADO, getTarget());
            return;
        }
        if (k < 8) {
            setDeltaMovement(getDeltaMovement().scale(0.6).add(0, 0.32, 0));
        } else if (k <= 20) {
            Vec3 a = destino.add(0, 0.6, 0).subtract(position());
            double d = a.length();
            if (d > 0.4) {
                setDeltaMovement(a.normalize().scale(Math.min(1.6, d * 0.45 + 0.4)));
            }
            setYRot(Combate.giro(position(), destino));
            this.yBodyRot = getYRot();
        } else {
            setDeltaMovement(getDeltaMovement().scale(0.7).add(0, 0.12, 0));
        }
    }

    void aterriza() {
        if (destino == null || !(level() instanceof ServerLevel sl)) {
            return;
        }
        Granja g = miGranja();
        if (g != null) {
            // aplasta los cultivos donde cae
            BlockPos c = BlockPos.containing(destino);
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-2, -1, -2), c.offset(2, 1, 2))) {
                if (g.dentro(p) && Granjas.esCultivo(sl.getBlockState(p)) && getRandom().nextFloat() < 0.6F) {
                    Granjas.comer(sl, g, p.immutable(), 3);
                }
            }
        }
        Combate.anillo(sl, "cloud", destino.add(0, 0.2, 0), 2.4, 18);
        Fx.shakeNear(this, 18, 0.45F, 14);
        atorar = getRandom().nextFloat() < (fase() >= 1 ? 0.45F : 0.3F);
    }

    /** Atorado: quieto en el suelo, aletea para zafarse; al final se suelta con un graznido. */
    void atorado(int k) {
        setDeltaMovement(Vec3.ZERO);
        if (destino != null) {
            setPos(destino.x, destino.y + 0.3, destino.z);
        }
        if (k == 1) {
            if (level() instanceof ServerLevel sl) {
                BlockPos b = BlockPos.containing(position()).below();
                sl.levelEvent(2001, b.above(), net.minecraft.world.level.block.Block.getId(sl.getBlockState(b)));
            }
            for (Player p : level().players()) {
                if (p.distanceTo(this) < 40) {
                    com.axeliscore.plat.Plat.msg(p, Component.translatable(M + ".rey.atorado"), true);
                }
            }
            HarvestCrops.LOGGER.info("HARVEST_JEFE rey_cuervo atorado");
        }
        if (k % 6 == 0) {
            double a = k * 0.5;
            Combate.particulas(level(), "crit", position().add(Math.cos(a) * 0.8, 1.6, Math.sin(a) * 0.8), 3, 0.1, 0.05, 0.1, 0.05);
        }
        if (k == 56) {
            Combate.particulas(level(), "cloud", position().add(0, 0.5, 0), 14, 0.8, 0.2, 0.8, 0.05);
            Combate.sonido(level(), position(), M + ":rey.graznido", 2F, 1.1F);
        }
    }

    void empezarVentarron(LivingEntity t) {
        if (t == null) {
            return;
        }
        float giro = Combate.giro(position(), t.position());
        soplo = Combate.alSuelo(level(), new Vec3(getX(), t.getY() + 1, getZ()));
        Aviso.cono(level(), soplo, giro, 14F, 50F, 12).color(Aviso.AZUL).dano(this, dano(3)).empuje(2.4, 0.55)
                .soloA(e -> !(e instanceof Enemigo)).lanzar();
    }

    /** El aletazo: una ráfaga de nubes que barre el cono. */
    void ventarron() {
        if (!(level() instanceof ServerLevel sl) || soplo == null) {
            return;
        }
        float giro = getYRot();
        Vec3 base = soplo;
        for (int i = -2; i <= 2; i++) {
            Vec3 f = Combate.adelante(giro + i * 10F);
            for (double d = 2; d <= 13; d += 1.5) {
                Combate.particulas(sl, "cloud", base.add(f.scale(d)).add(0, 0.8, 0), 1, 0.2, 0.3, 0.2, 0.15);
            }
        }
        Fx.shakeNear(this, 16, 0.35F, 10);
    }

    void plumas(LivingEntity t, int n) {
        if (t == null) {
            return;
        }
        Vec3 desde = position().add(0, 1.2, 0);
        for (int i = 0; i < n; i++) {
            float off = (i - (n - 1) / 2F) * 9F;
            Proyectil p = Proyectil.hacia(level(), PLUMA, this, desde, t, 1.15F);
            Vec3 v = p.getDeltaMovement();
            double a = Math.toRadians(off), co = Math.cos(a), si = Math.sin(a);
            p.setDeltaMovement(new Vec3(v.x * co - v.z * si, v.y, v.x * si + v.z * co));
            p.con(dano(PLUMA_DMG), e -> !(e instanceof Enemigo));
        }
        Combate.sonido(level(), position(), "minecraft:entity.phantom.flap", 2F, 0.6F);
    }

    void anilloPlumas(float giro) {
        Vec3 desde = position().add(0, 1.2, 0);
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(giro + i * 45);
            Vec3 v = new Vec3(Math.cos(a), -0.12, Math.sin(a)).scale(0.95);
            Proyectil.lanzar(level(), PLUMA, this, desde, v).con(dano(PLUMA_DMG), e -> !(e instanceof Enemigo));
        }
    }

    void invocar() {
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        Granja g = miGranja();
        int n = 3 + fase();
        for (int i = 0; i < n; i++) {
            double a = getRandom().nextDouble() * Math.PI * 2;
            Cuervo.Tipo tipo = fase() >= 1 && i == 0 ? Cuervo.Tipo.BLINDADO : i % 3 == 2 ? Cuervo.Tipo.COMUN : Cuervo.Tipo.CUERVITO;
            Oleadas.uno(sl, g, tipo, getX() + Math.cos(a) * 3, getY() + 1 + getRandom().nextDouble() * 2, getZ() + Math.sin(a) * 3);
        }
        Combate.particulas(sl, "large_smoke", position().add(0, 1.5, 0), 30, 1.2, 0.8, 1.2, 0.02);
    }

    void empezarRobo() {
        Granja g = miGranja();
        robado = g != null && level() instanceof ServerLevel sl ? Granjas.cultivoAl(g, getRandom(), this, true, sl) : null;
    }

    void robo(int k) {
        if (robado == null) {
            return;
        }
        Vec3 a = Vec3.atBottomCenterOf(robado).add(0, k < 20 ? 1.2 : 6, 0).subtract(position());
        setDeltaMovement(a.normalize().scale(Math.min(1.2, a.length() * 0.3 + 0.2)));
        setYRot(Combate.giro(position(), Vec3.atCenterOf(robado)));
        this.yBodyRot = getYRot();
    }

    void roba() {
        Granja g = miGranja();
        if (robado == null || g == null || !(level() instanceof ServerLevel sl)) {
            return;
        }
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(robado.offset(-1, -1, -1), robado.offset(1, 1, 1))) {
            if (g.dentro(p) && Granjas.esCultivo(sl.getBlockState(p))) {
                Granjas.perder(sl, g, p.immutable());
                n++;
            }
        }
        if (n > 0) {
            playAction("caw");
        }
    }

    // ------------------------------------------------------------------ animación

    @Override
    public void axAnimate(AnimHost h, float pt) {
        if (axDeath(h, "action")) {
            return;
        }
        axActions(h, x -> "action");
        axHurt(h, "action");
        double vy = getY() - yo;
        var an = h.animator();
        an.play("base", h.clip(vy < -0.08 ? "glide" : "fly"), 0.4F, (float) Math.max(0.8, Math.min(1.5, 1 + vy * 4)), false);
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        var act = h.animator().get("action");
        if (deathTime <= 0 && (act == null || !act.playing())) {
            axLook(h, pose, pt, "head", null, 0.6F);
        }
    }
}
