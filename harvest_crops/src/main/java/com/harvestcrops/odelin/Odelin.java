package com.harvestcrops.odelin;

import com.axeliscore.character.Persona;
import com.axeliscore.plat.Plat;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.granja.Granjas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Odelín, la granjera joven y miedosa: llega corriendo la primera vez que alguien siembra (o ya tiene campana), le explica lo de los cuervos y le
 * da la campana y la resortera. Después vive junto a la campana: en la calma pasea y platica, en las oleadas se esconde detrás de la
 * campana y grita consejos (y "¡ay, mamá!"), y cuando ganan hace fiesta. Lo que dice y regala lo lleva {@link Historia}.
 */
public class Odelin extends Persona {
    static final int LLEGANDO = 0, SIGUE = 1, GRANJA = 2;
    private int estado = SIGUE;
    private int t;
    /** A quién viene a ver (llegando) o a quién sigue (antes de que haya campana). */
    private UUID quien;
    /** Su granja (la del primero que lo llamó). */
    private UUID granja;
    private int siguienteGrito = 200, fiestaHasta, charlaHasta;
    private int estadoGranjaAntes = -1;
    /** Contratada y pagada esta oleada: tira piedras con su resortera. */
    boolean trabajando;
    private int siguienteTiro;

    public Odelin(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        Plat.invulnerable(this);
        setCustomName(Component.translatable(HarvestCrops.MODID + ".odelin.nombre"));
        setCustomNameVisible(true);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Viene corriendo a ver a {@code p}. */
    void llegar(ServerPlayer p) {
        quien = p.getUUID();
        estado = LLEGANDO;
        t = 0;
    }

    void granja(Granja g) {
        if (granja == null && g != null) {
            granja = g.id;
            estado = GRANJA;
        }
    }

    /** Ahora es de esta granja (la contrataron aquí). */
    void ponerGranja(Granja g) {
        granja = g.id;
        estado = GRANJA;
    }

    Granja miGranja() {
        return granja == null || !(level() instanceof ServerLevel sl) ? null : Granjas.porId(sl.getServer(), granja);
    }

    /** Hace fiesta un rato (al ganar). */
    void fiesta(boolean grande) {
        fiestaHasta = t + (grande ? 160 : 90);
        playAction(grande ? "dance" : "cheer", grande ? 160 : 70);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide() || !(level() instanceof ServerLevel sl)) {
            return;
        }
        t++;
        if (tickCount % 100 == 0 && !Historia.esElOdelin(sl, this)) {
            discard();
            return;
        }
        if (t < charlaHasta) {
            getNavigation().stop();
            return;
        }
        switch (estado) {
            case LLEGANDO -> llegando(sl);
            case SIGUE -> sigue(sl);
            default -> enGranja(sl);
        }
    }

    private void llegando(ServerLevel sl) {
        ServerPlayer p = quien == null ? null : sl.getServer().getPlayerList().getPlayer(quien);
        if (p == null || p.level() != level()) {
            estado = SIGUE;
            return;
        }
        if (distanceToSqr(p) > 3.2 * 3.2) {
            if (t % 15 == 1) {
                Plat.walkTo(this, p, 1.0);
            }
            if (t % 60 == 30) {
                Historia.gritarA(p, this, "odelin.grito.oiga", false);
            }
            if (t < 400) {
                return;
            }
            // se atoró: aparece a un lado del jugador
            Vec3 v = p.position().add(p.getLookAngle().multiply(2.5, 0, 2.5));
            this.moveTo(v.x, p.getY(), v.z, getYRot(), getXRot());
        }
        getNavigation().stop();
        getLookControl().setLookAt(p, 60F, 60F);
        playAction("wave", 30);
        estado = SIGUE;
        charlaHasta = t + 60;
        Historia.llegoCon(p, this);
    }

    private void sigue(ServerLevel sl) {
        Granja g = miGranja();
        if (g != null) {
            estado = GRANJA;
            return;
        }
        ServerPlayer p = quien == null ? null : sl.getServer().getPlayerList().getPlayer(quien);
        if (p == null || p.level() != level()) {
            return;
        }
        double d = distanceToSqr(p);
        // todavía no le hablan: le recuerda (de vez en cuando) que venga a platicar
        if (t % 500 == 250 && d < 16 * 16 && Historia.paso(p) == Historia.NADA) {
            playAction("wave", 30);
            Historia.gritarA(p, this, "odelin.grito.platica", false);
        }
        if (d > 40 * 40) {
            // se quedó muy atrás: llega solito (como los perros)
            Vec3 v = p.position().add(p.getLookAngle().multiply(-3, 0, -3));
            this.moveTo(v.x, p.getY(), v.z, getYRot(), getXRot());
        } else if (d > 6 * 6 && t % 20 == 0) {
            Plat.walkTo(this, p, d > 14 * 14 ? 1.0 : 0.7);
        }
    }

    /** Dónde se queda: atrás de la camioneta de "???" (que ahí no llegan los cuervos... según ella), o a la orilla de la zona. */
    private BlockPos escondite(Granja g) {
        if (g.tienda != null) {
            Direction d = Direction.from2DDataValue(Math.floorMod(g.tiendaDir, 4));
            return g.tienda.relative(d, 4).relative(d.getClockWise(), 2);
        }
        return g.pos.offset(g.radio + 3, 0, 0);
    }

    private void enGranja(ServerLevel sl) {
        Granja g = miGranja();
        if (g == null) {
            granja = null;
            estado = SIGUE;
            return;
        }
        // con contrato trae su resortera en la mano
        boolean contratada = g.contrato != null;
        if (contratada != !getMainHandItem().isEmpty()) {
            setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, contratada ? new net.minecraft.world.item.ItemStack(
                    com.harvestcrops.registry.ModRegistry.get(com.harvestcrops.arma.ArmasGranja.TIRACHINAS.id.getPath()))
                    : net.minecraft.world.item.ItemStack.EMPTY);
        }
        int est = g.estado.ordinal();
        if (est != estadoGranjaAntes) {
            if (g.estado == Granja.Estado.OLEADA) {
                siguienteGrito = t + 120;
            }
            estadoGranjaAntes = est;
        }
        BlockPos e = escondite(g);
        Vec3 c = Vec3.atBottomCenterOf(e);
        double d = position().distanceToSqr(c.x, getY(), c.z);
        boolean oleada = g.estado == Granja.Estado.OLEADA;
        if (t < fiestaHasta) {
            getNavigation().stop();
            return;
        }
        if (oleada) {
            // contratada: tira desde donde vaya (también mientras corre a esconderse)
            boolean tira = trabajando && g.contrato != null;
            if (tira) {
                tirar(sl, g);
            }
            // a esconderse (corriendo)
            if (d > 1.5) {
                if (t % 10 == 0) {
                    Plat.walkTo(this, c.x, c.y, c.z, 1.05);
                }
                if (d > 1.5 && t % 200 == 0 && getNavigation().isDone()) {
                    this.moveTo(c.x, c.y, c.z, getYRot(), getXRot());   // no hay cómo llegar: aparece ahí
                }
                return;
            }
            getNavigation().stop();
            if (tira) {
                return;
            } else if (t - lastActionTick > 70) {
                playAction(getRandom().nextInt(4) == 0 ? "look_around" : "sit", 80);
            }
            if (t >= siguienteGrito) {
                siguienteGrito = t + 240 + getRandom().nextInt(200);
                Historia.consejo(sl, g, this);
            }
            return;
        }
        // en la calma: cerca de su lugar, paseando un poco
        if (d > 6 * 6) {
            if (t % 20 == 0) {
                Plat.walkTo(this, c.x, c.y, c.z, 0.7);
            }
        } else if (t % 80 == 0 && getNavigation().isDone() && getRandom().nextInt(3) == 0) {
            double a = getRandom().nextDouble() * Math.PI * 2, r = 1 + getRandom().nextDouble() * 3;
            Plat.walkTo(this, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, 0.5);
        }
    }

    /** Contratada: tira una piedra al cuervo más cercano que vea (pega poquito, pero ayuda). */
    private void tirar(ServerLevel sl, Granja g) {
        if (t < siguienteTiro) {
            return;
        }
        siguienteTiro = t + 20 + getRandom().nextInt(8);
        net.minecraft.world.entity.LivingEntity blanco = null;
        double md = 28 * 28;
        for (net.minecraft.world.entity.LivingEntity e : sl.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                getBoundingBox().inflate(28), e -> e.isAlive() && e instanceof com.harvestcrops.enemigo.Enemigo)) {
            double d = distanceToSqr(e);
            if (d < md && hasLineOfSight(e)) {
                md = d;
                blanco = e;
            }
        }
        if (blanco == null) {
            return;
        }
        getLookControl().setLookAt(blanco, 60F, 60F);
        playAction("attack");
        net.minecraft.server.level.ServerPlayer paga = sl.getServer().getPlayerList().getPlayer(g.contrato);
        com.axeliscore.combat.Proyectil pr = com.axeliscore.combat.Proyectil.hacia(sl, com.harvestcrops.arma.ArmasGranja.PIEDRA,
                paga != null ? paga : this, getEyePosition(), blanco, 1.7F);
        pr.con(4, e -> e instanceof com.harvestcrops.enemigo.Enemigo);
        pr.addTag(com.harvestcrops.defensa.Defensas.TORRETA);
        sl.playSound(null, getX(), getY(), getZ(), com.harvestcrops.registry.ModSounds.TODOS.get("arma.tirachinas").get(),
                net.minecraft.sounds.SoundSource.NEUTRAL, 0.8F, 1.1F);
    }

    // ------------------------------------------------------------------ hablar

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return Plat.ok(level().isClientSide());
        }
        if (!level().isClientSide() && player instanceof ServerPlayer sp) {
            getNavigation().stop();
            getLookControl().setLookAt(player, 60F, 60F);
            charlaHasta = t + 100;
            playAction("talk", 60);
            Historia.hablar(sp, this);
        }
        return Plat.ok(level().isClientSide());
    }

    @Override
    protected Component axInfoHint() {
        return Component.translatable(HarvestCrops.MODID + ".odelin.pista");
    }

    // ------------------------------------------------------------------ guardar

    private static UUID id(String s) {
        try {
            return s == null || s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    //#if MC >= 1.21.6
    //$$ @Override
    //$$ protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput out) {
    //$$     super.addAdditionalSaveData(out);
    //$$     out.putInt("HcEstado", estado);
    //$$     out.putString("HcQuien", quien == null ? "" : quien.toString());
    //$$     out.putString("HcGranja", granja == null ? "" : granja.toString());
    //$$ }
    //$$
    //$$ @Override
    //$$ protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput in) {
    //$$     super.readAdditionalSaveData(in);
    //$$     estado = in.getIntOr("HcEstado", SIGUE);
    //$$     quien = id(in.getStringOr("HcQuien", ""));
    //$$     granja = id(in.getStringOr("HcGranja", ""));
    //$$     if (estado == LLEGANDO) {
    //$$         estado = SIGUE;
    //$$     }
    //$$ }
    //#else
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("HcEstado", estado);
        tag.putString("HcQuien", quien == null ? "" : quien.toString());
        tag.putString("HcGranja", granja == null ? "" : granja.toString());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        estado = com.axeliscore.plat.Nbt.i(tag, "HcEstado");
        quien = id(com.axeliscore.plat.Nbt.s(tag, "HcQuien"));
        granja = id(com.axeliscore.plat.Nbt.s(tag, "HcGranja"));
        if (estado == LLEGANDO) {
            estado = SIGUE;
        }
    }
    //#endif
}
