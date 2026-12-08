package com.harvestcrops.enemigo;

import com.axeliscore.character.CoreMob;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.granja.Granjas;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * Un enemigo de la granja (cuervos, topos, langostas y jefes). Sabe de qué granja es, trae más vida según los jugadores de esa zona, y
 * solo le hacen daño los que juegan limpio: en creativo o espectador los golpes no cuentan. Las armas del mod solo dañan a estos.
 */
public abstract class Plaga extends CoreMob implements Enemigo {
    private UUID granja;
    /** La vida de este tipo sin escalar (para reescalar cuando llega o se va alguien). */
    protected float vidaBase = -1;
    /** Se está yendo (se acabó la oleada): vuela lejos y desaparece. */
    protected int yendose = -1;
    /** Vida de más por ser furioso (se respeta al reescalar). */
    protected float extraVida = 1F;

    protected Plaga(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    @Override
    public UUID granja() {
        return granja;
    }

    /** (Servidor) Se une a una granja con este multiplicador de vida. */
    @Override
    public void unirse(Granja g, float multVida) {
        this.granja = g.id;
        escalar(multVida);
        setHealth(getMaxHealth());
    }

    /** (Servidor) Cambia la vida máxima (conserva la parte de vida que le queda). */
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
        at.setBaseValue(Math.max(1, vidaBase * k * extraVida));
        setHealth(Math.max(1, getMaxHealth() * parte));
    }

    /** (Servidor) Se va volando (se acabó la oleada o se rompió la campana). */
    @Override
    public void irse() {
        if (yendose < 0) {
            yendose = 0;
        }
    }

    protected Granja miGranja() {
        return level() instanceof ServerLevel sl ? Granjas.porId(sl.getServer(), granja) : null;
    }

    /** Monedas que da al que lo derrota. */
    protected abstract int monedas();

    /** ¿Ese golpe cuenta? (no de jugadores en creativo o espectador; tampoco de otros enemigos). */
    protected boolean golpeValido(DamageSource src) {
        if (src.getEntity() instanceof Player p) {
            return !p.isCreative() && !p.isSpectator();
        }
        return !(src.getEntity() instanceof Plaga);
    }

    /** El daño que de verdad recibe (las mejoras del que pega, la armadura de este...). */
    protected float danoRecibido(DamageSource src, float amount) {
        if (src.getEntity() instanceof ServerPlayer p) {
            amount *= com.harvestcrops.economia.Mejoras.danoContraPlagas(p);
            // con resortera, arco, ballesta o lanzadores (proyectiles), el "¡tac!" de que le pegaste se oye donde está el que tiró
            // (las balas ya lo traen en el juego del que dispara)
            //#if MC >= 26.1
            //$$ boolean torreta = src.getDirectEntity() != null && src.getDirectEntity().entityTags().contains(com.harvestcrops.defensa.Defensas.TORRETA);
            //#else
            boolean torreta = src.getDirectEntity() != null && src.getDirectEntity().getTags().contains(com.harvestcrops.defensa.Defensas.TORRETA);
            //#endif
            if (src.getDirectEntity() != null && src.getDirectEntity() != p && !torreta) {
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), com.harvestcrops.registry.ModSounds.TODOS.get("arma.impacto").get(), net.minecraft.sounds.SoundSource.PLAYERS,
                        0.5F, 0.95F + getRandom().nextFloat() * 0.1F);
            }
        }
        return amount;
    }

    //#if MC >= 1.21.2
    //$$ @Override
    //$$ public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
    //$$     if (!golpeValido(source)) {
    //$$         return false;
    //$$     }
    //$$     return super.hurtServer(level, source, danoRecibido(source, amount));
    //$$ }
    //#else
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide() && !golpeValido(source)) {
            return false;
        }
        return super.hurt(source, level().isClientSide() ? amount : danoRecibido(source, amount));
    }
    //#endif

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) {
            ServerPlayer quien = source.getEntity() instanceof ServerPlayer p ? p : null;
            Granjas.derrotado(sl, this, quien, monedas());
            alMorir(sl, quien);
        }
    }

    /** Lo propio de cada uno al morir (soltar lo robado, explotar...). */
    protected void alMorir(ServerLevel l, ServerPlayer quien) {
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        // las oleadas no se guardan: al volver a entrar no quedan enemigos sueltos
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) {
            if (yendose >= 0) {
                if (++yendose > 80) {
                    discard();
                }
            } else if (tickCount % 20 == 0 && (granja == null || miGranja() == null || miGranja().estado != Granja.Estado.OLEADA)) {
                // sin granja o sin oleada: se va
                irse();
            }
        }
    }
}
