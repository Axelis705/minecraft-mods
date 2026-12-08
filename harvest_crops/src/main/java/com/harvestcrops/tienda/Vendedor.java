package com.harvestcrops.tienda;

import com.axeliscore.character.Persona;
import com.axeliscore.plat.Plat;
import com.harvestcrops.HarvestCrops;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * "???", quien atiende la tienda: se queda parado en la caja de la camioneta, detrás de la compuerta, viendo a quien se acerca. Nadie
 * le ha visto la cara. Dice poquito (y raro). Clic derecho: la tienda.
 */
public class Vendedor extends Persona {
    UUID camioneta;
    /** Dónde se para (la caja de la camioneta) y hacia dónde mira. */
    Vec3 lugar;
    float mira;
    private int t;
    private final Set<UUID> saludados = new HashSet<>();

    public Vendedor(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        Plat.invulnerable(this);
        setCustomName(Component.translatable(HarvestCrops.MODID + ".vendedor.nombre"));
        setCustomNameVisible(true);
    }

    @Override
    protected void registerGoals() {
        // quieto en su lugar: solo voltea a ver a quien se acerca
        this.goalSelector.addGoal(6, new net.minecraft.world.entity.ai.goal.LookAtPlayerGoal(this, Player.class, 8.0F));
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public void aiStep() {
        setDeltaMovement(Vec3.ZERO);
        super.aiStep();
        if (level().isClientSide() || !(level() instanceof ServerLevel sl)) {
            return;
        }
        t++;
        getNavigation().stop();
        if (lugar != null && position().distanceToSqr(lugar) > 0.04) {
            setPos(lugar.x, lugar.y, lugar.z);
        }
        if (t % 40 == 0) {
            Entity c = camioneta == null ? null : sl.getEntity(camioneta);
            if (!(c instanceof Camioneta cam) || !cam.isAlive() || cam.estado() == Camioneta.SE_VA) {
                discard();
                return;
            }
            // saluda (raro) a quien se acerca por primera vez
            for (ServerPlayer p : sl.players()) {
                if (p.distanceToSqr(this) < 7 * 7 && saludados.add(p.getUUID())) {
                    playAction("wave", 30);
                    Tiendas.grito(p, this, "vendedor.grito.hola." + (1 + getRandom().nextInt(4)));
                }
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && !level().isClientSide() && player instanceof ServerPlayer sp) {
            getLookControl().setLookAt(player, 60F, 60F);
            playAction("talk", 40);
            Tiendas.abrir(sp);
        }
        return Plat.ok(level().isClientSide());
    }

    @Override
    protected Component axInfoHint() {
        return Component.translatable(HarvestCrops.MODID + ".vendedor.pista");
    }

    // (no se guarda nada: si se recarga el mundo, la camioneta lo vuelve a poner en su lugar)
}
