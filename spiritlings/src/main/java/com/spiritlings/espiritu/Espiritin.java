package com.spiritlings.espiritu;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Pose;
import com.axeliscore.character.CoreMob;
import com.axeliscore.combat.Combate;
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
    /** (Cliente) ¿Se le puede hacer clic? Solo agachado o con una golosina en la mano, para que no estorbe al picar ni al pelear. */
    public static BooleanSupplier tocable = () -> true;
    /** (Cliente) El brillito que va soltando; lo pone el cliente. */
    public static Consumer<Espiritin> aura = e -> {
    };
    private UUID dueno;
    /** Ticks que faltan para terminar de evolucionar (-1 = no está evolucionando). */
    private int evoEn = -1;
    private int gesto = 200, mimo, vida;

    public Espiritin(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setNoGravity(true);
        if (!level.isClientSide()) {
            Plat.invulnerable(this);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    public Elemento elemento() {
        return Elemento.values()[Mth.clamp(variant() / 2, 0, Elemento.values().length - 1)];
    }

    public boolean evolucionado() {
        return (variant() & 1) == 1;
    }

    public void dueno(UUID u) {
        this.dueno = u;
    }

    public UUID dueno() {
        return dueno;
    }

    /** ¿Está a media evolución? */
    public boolean evolucionando() {
        return evoEn >= 0;
    }

    /** (Servidor) Empieza a evolucionar: gira y late 2 segundos y medio, y al final cambia de forma. */
    public void evolucionar() {
        if (evoEn < 0 && !evolucionado()) {
            evoEn = 50;
            playAction("evolucionar");
            Combate.sonido(level(), position(), "minecraft:block.beacon.power_select", 1F, 0.8F);
        }
    }

    @Override
    public void aiStep() {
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
        if (d == null || !d.isAlive() || !Espiritus.es(d, this)) {
            // sin dueño a la vista (salió del mundo, cambió de dimensión, o este es uno viejo que quedó guardado): se va
            discard();
            return;
        }
        vida++;
        seguir(d);
        super.aiStep();
        // de frente a donde mira su dueño; si el dueño está quieto, lo mira a él
        boolean quieto = d.getDeltaMovement().horizontalDistanceSqr() < 0.0004 && distanceToSqr(d) < 9;
        float hacia = quieto ? (float) (Mth.atan2(d.getZ() - getZ(), d.getX() - getX()) * 180 / Math.PI) - 90F : d.getYHeadRot();
        float giro = Mth.rotLerp(0.25F, getYRot(), hacia);
        setYRot(giro);
        setYHeadRot(giro);
        setYBodyRot(giro);
        setXRot(0);
        if (evoEn >= 0) {
            evolucion(d);
        } else if (--gesto <= 0) {
            gesto = 300 + getRandom().nextInt(500);
            if (quieto) {
                playAction(getRandom().nextBoolean() ? "saludar" : "happy");
                Espiritus.voz(this, 1F);
            }
        }
        if (mimo > 0) {
            mimo--;
        }
    }

    /** Vuela hacia su lugar: junto al hombro derecho de su dueño, un poco atrás. Si quedó muy lejos, llega de un salto. */
    private void seguir(ServerPlayer d) {
        this.noPhysics = true;
        if (evoEn >= 0) {
            // evolucionando: se queda en su sitio (la subida la hace la animación)
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        float yaw = d.getYRot() * Mth.DEG_TO_RAD;
        // derecha y atrás según a dónde mira el dueño; sube y baja un poquito al respirar
        double der = 0.8, atras = 0.35, alto = d.getBbHeight() * 0.72 + (d.isShiftKeyDown() ? -0.1 : 0);
        Vec3 lugar = d.position().add(-Mth.cos(yaw) * der + Mth.sin(yaw) * atras, alto, -Mth.sin(yaw) * der - Mth.cos(yaw) * atras);
        Vec3 falta = lugar.subtract(position());
        double lejos = falta.length();
        if (lejos > 20) {
            teleportTo(lugar.x, lugar.y, lugar.z);
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        Vec3 v = falta.scale(0.22);
        if (v.length() > 1.4) {
            v = v.normalize().scale(1.4);
        }
        setDeltaMovement(lejos < 0.03 ? Vec3.ZERO : v);
    }

    private void evolucion(ServerPlayer d) {
        // una espiral de luz que sube a su alrededor, cada vez más cerrada
        double a = (50 - evoEn) * 0.7, r = 0.9 - (50 - evoEn) * 0.012;
        for (int k = 0; k < 2; k++) {
            double b = a + k * Math.PI;
            Combate.particulas(level(), "end_rod", position().add(Math.cos(b) * r, 0.2 + (50 - evoEn) * 0.02, Math.sin(b) * r), 1, 0, 0, 0, 0);
        }
        if (evoEn % 10 == 0) {
            Combate.sonido(level(), position(), "minecraft:block.amethyst_block.chime", 1F, 0.8F + (50 - evoEn) * 0.02F);
        }
        if (--evoEn < 0) {
            setVariant(variant() | 1);
            playAction("nacer");
            Espiritus.evoluciono(d, this);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer p && !showcasing()) {
            if (!p.getUUID().equals(dueno)) {
                playAction("saludar");
                Espiritus.voz(this, 1F);
            } else if (p.getItemInHand(hand).getItem() == ModRegistry.GOLOSINA.get()) {
                Espiritus.golosina(p, this, p.getItemInHand(hand));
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
        return Plat.ok(level().isClientSide());
    }

    @Override
    public boolean isPickable() {
        return !level().isClientSide() || tocable.getAsBoolean();
    }

    @Override
    public boolean isPushable() {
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
        axMove(h, 0.6F, 99F, 2.5F, 4.0F);
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
    }

    @Override
    public void axInfo(com.axeliscore.ui.InfoCard card, boolean detail) {
        card.rareza(evolucionado() ? com.axeliscore.ui.Rareza.MITICO : com.axeliscore.ui.Rareza.RARO).tag(Component.translatable(elemento().clave()));
        super.axInfo(card, detail);
    }
}
