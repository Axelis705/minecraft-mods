package com.renacer.altar;

import com.renacer.Muerte;
import com.renacer.Registros;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SUpdateTileEntityPacket;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.tileentity.ITickableTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.server.ServerWorld;

import java.util.UUID;

/**
 * El altar por dentro: de quién es el ritual que va en curso y cuándo empezó. El servidor sigue la línea de tiempo de {@link Ritual}
 * (sonidos, partículas y el momento en que renace); el cliente lo dibuja todo con {@code AltarRenderer}.
 */
public class AltarTile extends TileEntity implements ITickableTileEntity {
    /** De quién es el ritual (null = no hay). */
    public UUID dueno;
    public String nombre = "";
    public String piel = "";
    /** Cuándo empezó (tiempo del mundo), -1 = no hay ritual. */
    public long inicio = -1;
    /** Ritual de muestra (/renacer probar): no hace renacer a nadie. */
    public boolean demo;
    private boolean renacio;

    public AltarTile() {
        super(Registros.ALTAR_TILE.get());
    }

    public boolean enRitual() {
        return inicio >= 0;
    }

    /** Ticks desde que empezó el ritual (con la parte del cuadro para dibujar). */
    public float tiempo(float parcial) {
        return level == null || inicio < 0 ? -1 : level.getGameTime() - inicio + parcial;
    }

    public void empezar(UUID dueno, String nombre, String piel, boolean demo) {
        this.dueno = dueno;
        this.nombre = nombre;
        this.piel = piel == null ? "" : piel;
        this.demo = demo;
        this.inicio = level.getGameTime();
        this.renacio = false;
        cambio();
    }

    private void terminar() {
        inicio = -1;
        dueno = null;
        nombre = "";
        piel = "";
        demo = false;
        renacio = false;
        cambio();
    }

    /** Se rompió el altar a media ceremonia: la reliquia se regresa. */
    public void alRomperse() {
        if (enRitual() && !renacio && !demo && level instanceof ServerWorld) {
            Muerte.ritualInterrumpido((ServerWorld) level, worldPosition, dueno);
        }
    }

    private void cambio() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState st = getBlockState();
            level.sendBlockUpdated(worldPosition, st, st, 3);
        }
    }

    @Override
    public void tick() {
        if (level == null || level.isClientSide || inicio < 0) {
            return;
        }
        long t = level.getGameTime() - inicio;
        ServerWorld w = (ServerWorld) level;
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 1.0, z = worldPosition.getZ() + 0.5;
        // los sonidos de la ceremonia
        switch ((int) t) {
            case 0:
                sonar(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2F, 0.7F);
                sonar(SoundEvents.BEACON_ACTIVATE, 1.0F, 0.8F);
                break;
            case Ritual.CIRCULO:
                sonar(SoundEvents.ENCHANTMENT_TABLE_USE, 1.2F, 0.5F);
                sonar(SoundEvents.SOUL_ESCAPE, 1.5F, 0.6F);
                break;
            case Ritual.ALMAS:
                sonar(SoundEvents.AMBIENT_SOUL_SAND_VALLEY_MOOD, 1.2F, 1.0F);
                break;
            case Ritual.RAYO:
                sonar(SoundEvents.BEACON_POWER_SELECT, 1.6F, 0.5F);
                sonar(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.45F, 1.7F);
                break;
            case Ritual.PORTAL:
                sonar(SoundEvents.PORTAL_TRIGGER, 0.9F, 1.3F);
                sonar(SoundEvents.EVOKER_PREPARE_SUMMON, 1.0F, 0.7F);
                break;
            case Ritual.CUERPO:
                sonar(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.2F, 0.6F);
                break;
            case Ritual.CUERPO + 35:
                sonar(SoundEvents.CONDUIT_ACTIVATE, 1.3F, 0.9F);
                break;
            case Ritual.RENACE:
                sonar(SoundEvents.TOTEM_USE, 1.4F, 0.9F);
                sonar(SoundEvents.GENERIC_EXPLODE, 0.6F, 1.5F);
                sonar(SoundEvents.BELL_RESONATE, 1.2F, 1.0F);
                sonar(SoundEvents.END_PORTAL_FRAME_FILL, 1.2F, 0.7F);
                w.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, x, y + 1, z, 140, 0.4, 0.8, 0.4, 0.7);
                w.sendParticles(ParticleTypes.END_ROD, x, y + 1, z, 60, 0.3, 0.6, 0.3, 0.25);
                w.sendParticles(ParticleTypes.SOUL, x, y + 0.2, z, 50, 1.5, 0.1, 1.5, 0.05);
                w.sendParticles(ParticleTypes.FLASH, x, y + 1, z, 1, 0, 0, 0, 0);
                break;
            case Ritual.RENACE + 14:
                sonar(SoundEvents.ZOMBIE_VILLAGER_CURE, 0.5F, 1.4F);
                break;
            default:
                break;
        }
        // susurros de almas mientras llegan
        if (t > Ritual.ALMAS && t < Ritual.ALMAS_FIN && t % 18 == 0) {
            sonar(SoundEvents.SOUL_ESCAPE, 1.0F, 0.5F + level.random.nextFloat() * 0.8F);
        }
        if (t > Ritual.RAYO && t < Ritual.RENACE && t % 40 == 10) {
            sonar(SoundEvents.BEACON_AMBIENT, 1.4F, 0.6F + (t - Ritual.RAYO) / 300F);
        }
        if (t == Ritual.RENACE && !renacio) {
            renacio = true;
            if (!demo) {
                Muerte.renacer(w, worldPosition, dueno);
            } else {
                Muerte.renacerDemo(w, worldPosition, dueno, nombre);
            }
        }
        // si el mundo se descargó a media ceremonia y ya pasó el momento, renace en cuanto vuelve
        if (t > Ritual.RENACE && !renacio) {
            renacio = true;
            if (!demo) {
                Muerte.renacer(w, worldPosition, dueno);
            }
        }
        if (t >= Ritual.FIN) {
            terminar();
        }
    }

    private void sonar(SoundEvent s, float vol, float tono) {
        level.playSound(null, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, s, SoundCategory.BLOCKS, vol, tono);
    }

    @Override
    public void load(BlockState st, CompoundNBT t) {
        super.load(st, t);
        leer(t);
    }

    private void leer(CompoundNBT t) {
        dueno = t.hasUUID("dueno") ? t.getUUID("dueno") : null;
        nombre = t.getString("nombre");
        piel = t.getString("piel");
        inicio = t.contains("inicio") ? t.getLong("inicio") : -1;
        demo = t.getBoolean("demo");
        renacio = t.getBoolean("renacio");
    }

    @Override
    public CompoundNBT save(CompoundNBT t) {
        super.save(t);
        escribir(t);
        return t;
    }

    private void escribir(CompoundNBT t) {
        if (dueno != null) {
            t.putUUID("dueno", dueno);
        }
        t.putString("nombre", nombre);
        t.putString("piel", piel);
        t.putLong("inicio", inicio);
        t.putBoolean("demo", demo);
        t.putBoolean("renacio", renacio);
    }

    @Override
    public CompoundNBT getUpdateTag() {
        CompoundNBT t = super.save(new CompoundNBT());
        escribir(t);
        return t;
    }

    @Override
    public SUpdateTileEntityPacket getUpdatePacket() {
        CompoundNBT t = new CompoundNBT();
        escribir(t);
        return new SUpdateTileEntityPacket(worldPosition, 0, t);
    }

    @Override
    public void onDataPacket(NetworkManager net, SUpdateTileEntityPacket pkt) {
        leer(pkt.getTag());
    }

    @Override
    public void handleUpdateTag(BlockState st, CompoundNBT t) {
        super.handleUpdateTag(st, t);
        leer(t);
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        // el rayo sube muy alto y el círculo se abre alrededor
        return new AxisAlignedBB(worldPosition.offset(-5, -2, -5), worldPosition.offset(6, 70, 6));
    }

    @Override
    public double getViewDistance() {
        return 160;
    }
}
