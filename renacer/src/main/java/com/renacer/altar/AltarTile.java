package com.renacer.altar;

import com.renacer.Muerte;
import com.renacer.Registros;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.NetworkManager;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.play.server.SStopSoundPacket;
import net.minecraft.network.play.server.SUpdateTileEntityPacket;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.tileentity.ITickableTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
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
    /** El alma se compró (con un tótem): antes va la ofrenda del tótem y su reliquia llega volando del cielo en vez de salir del cuenco. */
    public boolean comprada;
    /** Desde dónde sale volando el tótem (la mano de quien pagó), respecto al centro de la base del altar. */
    public float ox, oy = 1.4F, oz = 2F;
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
        empezar(dueno, nombre, piel, demo, false);
    }

    /** De dónde sale volando el tótem de la ofrenda (respecto al centro de la base del altar). */
    public void desde(double x, double y, double z) {
        ox = (float) MathHelper.clamp(x, -8, 8);
        oy = (float) MathHelper.clamp(y, -4, 6);
        oz = (float) MathHelper.clamp(z, -8, 8);
    }

    public void empezar(UUID dueno, String nombre, String piel, boolean demo, boolean comprada) {
        this.comprada = comprada;
        this.dueno = dueno;
        this.nombre = nombre;
        this.piel = piel == null ? "" : piel;
        this.demo = demo;
        // si se compró, el ritual empieza después de la ofrenda del tótem (mientras, el tiempo del ritual va en negativo)
        this.inicio = level.getGameTime() + (comprada ? Ritual.OFRENDA : 0);
        this.renacio = false;
        cambio();
    }

    private void terminar() {
        inicio = -1;
        dueno = null;
        nombre = "";
        piel = "";
        demo = false;
        comprada = false;
        renacio = false;
        cambio();
    }

    /** Se rompió el altar a media ceremonia: la reliquia se regresa. */
    public void alRomperse() {
        if (enRitual() && !renacio && !demo && level instanceof ServerWorld) {
            Muerte.ritualInterrumpido((ServerWorld) level, worldPosition, dueno);
        }
        if (enRitual() && demo && !renacio && level instanceof ServerWorld) {
            Muerte.cortarPelicula(((ServerWorld) level).getServer(), dueno);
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
        // los sonidos de la ceremonia (los de la grieta, el coro, el latido y el renacer son propios del mod)
        if (t < 0) {
            // la ofrenda del tótem (solo si se compró el alma)
            long o = t + Ritual.OFRENDA;
            double hy = worldPosition.getY() + 1.9;
            if (comprada && o == 0) {
                sonar(SoundEvents.ENCHANTMENT_TABLE_USE, 1.2F, 1.3F);
                sonar(SoundEvents.ITEM_PICKUP, 0.8F, 0.6F);
            } else if (comprada && o == Ritual.OFRENDA_LLEGA) {
                sonar(SoundEvents.BEACON_ACTIVATE, 1.0F, 1.6F);
            } else if (comprada && (o == Ritual.OFRENDA_ROMPE - 6 || o == Ritual.OFRENDA_ROMPE - 3)) {
                // se agrieta
                sonar(SoundEvents.ITEM_BREAK, 1.0F, o == Ritual.OFRENDA_ROMPE - 6 ? 0.6F : 0.75F);
            } else if (comprada && o == Ritual.OFRENDA_ROMPE) {
                sonar(SoundEvents.TOTEM_USE, 1.4F, 1.0F);
                w.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, x, hy, z, 90, 0.25, 0.35, 0.25, 0.75);
                w.sendParticles(ParticleTypes.FLASH, x, hy, z, 1, 0, 0, 0, 0);
            } else if (comprada && o == Ritual.OFRENDA_ROMPE + 2) {
                // la luz dorada sube a llamar al alma
                sonar(SoundEvents.BEACON_POWER_SELECT, 1.2F, 1.8F);
            }
            return;
        }
        if (comprada && t == Ritual.CAE) {
            sonar(SoundEvents.TRIDENT_RIPTIDE_3, 1.4F, 0.55F);
        }
        if (comprada && t == Ritual.LLEGA) {
            sonar(SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 1.3F, 1.5F);
            w.sendParticles(ParticleTypes.SOUL, x, y + 0.4, z, 24, 0.3, 0.2, 0.3, 0.06);
            w.sendParticles(ParticleTypes.END_ROD, x, y + 0.6, z, 16, 0.2, 0.2, 0.2, 0.12);
        }
        switch ((int) t) {
            case 0:
                sonar(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2F, 0.7F);
                sonar(SoundEvents.BEACON_ACTIVATE, 1.0F, 0.8F);
                sonar(Registros.SONIDO_ALMA.get(), 1.2F, 1.1F);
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
            case Ritual.GRIETA:
                sonar(Registros.SONIDO_GRIETA_ABRE.get(), 2.2F, 1.0F);
                break;
            case Ritual.ABRE:
                sonar(Registros.SONIDO_VACIO.get(), 2.0F, 1.0F);
                break;
            case Ritual.ABSORBE:
                sonar(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.5F);
                break;
            case Ritual.ABSORBE_FIN:
                sonar(SoundEvents.EVOKER_CAST_SPELL, 1.5F, 0.6F);
                sonar(SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 1.2F, 0.8F);
                break;
            case Ritual.ABSORBE_FIN - 10:
                // el coro crece hasta llegar a lo más alto justo al renacer
                sonar(Registros.SONIDO_CORO.get(), 2.0F, 1.0F);
                break;
            case Ritual.RENACE - 40:
                // tres latidos que se aceleran: el último justo antes de renacer
                sonar(Registros.SONIDO_LATIDO.get(), 2.0F, 1.0F);
                break;
            case Ritual.RENACE - 15:
                // succión y portazo: el golpe cae justo al renacer
                sonar(Registros.SONIDO_GRIETA_CIERRA.get(), 2.2F, 1.0F);
                break;
            case Ritual.RENACE:
                callar(Registros.SONIDO_VACIO.getId());
                sonar(Registros.SONIDO_RENACE.get(), 2.4F, 1.0F);
                sonar(SoundEvents.TOTEM_USE, 1.2F, 0.9F);
                sonar(SoundEvents.BELL_RESONATE, 1.0F, 1.0F);
                w.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, x, y + 1, z, 70, 0.4, 0.8, 0.4, 0.6);
                w.sendParticles(ParticleTypes.END_ROD, x, y + 1, z, 90, 0.3, 0.7, 0.3, 0.3);
                w.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y + 0.2, z, 60, 1.5, 0.1, 1.5, 0.06);
                w.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y + 1, z, 80, 0.3, 0.9, 0.3, 0.4);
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
        if (t > Ritual.RAYO && t < Ritual.GRIETA && t % 40 == 10) {
            sonar(SoundEvents.BEACON_AMBIENT, 1.4F, 0.6F + (t - Ritual.RAYO) / 300F);
        }
        // la grieta abierta cruje
        if (t > Ritual.ABRE + 10 && t < Ritual.CIERRA && t % 23 == 0) {
            sonar(SoundEvents.GLASS_BREAK, 0.3F, 0.5F + level.random.nextFloat() * 0.3F);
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

    /** Corta un sonido largo para los que están cerca (el zumbido de la grieta se acaba cuando se cierra). */
    private void callar(net.minecraft.util.ResourceLocation id) {
        for (ServerPlayerEntity p : ((ServerWorld) level).players()) {
            if (p.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY(), worldPosition.getZ() + 0.5) < 96 * 96) {
                p.connection.send(new SStopSoundPacket(id, SoundCategory.BLOCKS));
            }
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
        comprada = t.getBoolean("comprada");
        ox = t.getFloat("ox");
        oy = t.getFloat("oy");
        oz = t.getFloat("oz");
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
        t.putBoolean("comprada", comprada);
        t.putFloat("ox", ox);
        t.putFloat("oy", oy);
        t.putFloat("oz", oz);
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
