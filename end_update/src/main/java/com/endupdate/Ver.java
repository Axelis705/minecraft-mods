package com.endupdate;

import com.axeliscore.combat.Combate;
import com.axeliscore.plat.Plat;
import com.endupdate.dragon.Guardian;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Lo que Minecraft hace distinto en cada versión y solo usa este mod (lo demás está en el Core: {@link Plat}). */
public final class Ver {
    private Ver() {
    }

    /** Una torre del End: centro, radio, altura y la caja donde está su cristal. */
    public record Torre(int x, int z, int radio, int alto, AABB arriba) {
    }

    /** Las torres del End, siempre en el mismo orden. */
    public static List<Torre> torres(ServerLevel l) {
        List<Torre> r = new ArrayList<>();
        //#if MC >= 26.3
        //$$ for (var s : net.minecraft.world.level.levelgen.feature.EndSpikeFeature.getSpikesForLevel(l)) {
        //#else
        for (var s : net.minecraft.world.level.levelgen.feature.SpikeFeature.getSpikesForLevel(l)) {
        //#endif
            r.add(new Torre(s.getCenterX(), s.getCenterZ(), s.getRadius(), s.getHeight(), s.getTopBoundingBox()));
        }
        return r;
    }

    private static final java.util.Map<String, BlockState> BLOQUES = new java.util.HashMap<>();

    /** Un bloque de Minecraft por su nombre (el primero que exista): algunos cambiaron de nombre o de lugar entre versiones. */
    public static BlockState bloque(String... nombres) {
        return BLOQUES.computeIfAbsent(nombres[0], k -> {
            for (String n : nombres) {
                for (var b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
                    var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b);
                    if (id.getNamespace().equals("minecraft") && id.getPath().equals(n)) {
                        return b.defaultBlockState();
                    }
                }
            }
            return net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState();
        });
    }

    /** Prende a alguien por tantos segundos. */
    public static void encender(Entity e, int segundos) {
        //#if MC >= 1.20.5
        //$$ e.igniteForSeconds(segundos);
        //#else
        e.setSecondsOnFire(segundos);
        //#endif
    }

    /** Las partículas moradas del aliento. */
    public static ParticleOptions aliento() {
        return Combate.particula("dragon_breath");
    }

    /** Lanza una bola del dragón hacia {@code d}. */
    public static void bola(ServerLevel l, Guardian g, Vec3 desde, Vec3 d) {
        //#if MC >= 26.1
        //$$ var b = new net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball(l, g, d.normalize());
        //#elif MC >= 1.21
        //$$ var b = new net.minecraft.world.entity.projectile.DragonFireball(l, g, d.normalize());
        //#else
        var b = new net.minecraft.world.entity.projectile.DragonFireball(l, g, d.x, d.y, d.z);
        //#endif
        b.setPos(desde.x, desde.y, desde.z);
        l.addFreshEntity(b);
    }

    /** El dibujo de una nube de aliento. */
    public static void nube(net.minecraft.world.entity.AreaEffectCloud c) {
        //#if MC >= 26.1
        //$$ c.setCustomParticle(aliento());
        //#else
        c.setParticle(aliento());
        //#endif
    }

    /** Un bloque que sale volando y se rompe al caer (no se queda en el piso ni suelta nada). */
    public static void pedazo(ServerLevel l, BlockPos p, BlockState b, Vec3 vel) {
        //#if MC >= 26.1
        //$$ var f = net.minecraft.world.entity.item.FallingBlockEntity.fall(l, p, b);
        //$$ f.dropItem = false;
        //$$ f.disableDrop();
        //$$ f.setDeltaMovement(vel);
        //#else
        var f = net.minecraft.world.entity.EntityType.FALLING_BLOCK.create(l);
        if (f == null) {
            return;
        }
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.put("BlockState", net.minecraft.nbt.NbtUtils.writeBlockState(b));
        t.putInt("Time", 1);
        t.putBoolean("DropItem", false);
        t.putBoolean("CancelDrop", true);
        f.load(t);
        f.setPos(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
        f.setDeltaMovement(vel);
        l.addFreshEntity(f);
        //#endif
    }

    /** Lleva a un jugador a un lugar, mirando hacia donde se diga. */
    public static void llevar(ServerPlayer p, ServerLevel l, double x, double y, double z, float giro, float cabeceo) {
        //#if MC >= 1.21.2
        //$$ p.teleportTo(l, x, y, z, java.util.Set.of(), giro, cabeceo, true);
        //#else
        p.teleportTo(l, x, y, z, giro, cabeceo);
        //#endif
    }

    // ---- la pelea de Minecraft

    /** Un dragón de Minecraft suelto, que no entra al mundo. */
    public static EnderDragon dragonSuelto(ServerLevel l) {
        //#if MC >= 26.1
        //$$ return Plat.create(net.minecraft.world.entity.EntityTypes.ENDER_DRAGON, l);
        //#else
        return Plat.create(net.minecraft.world.entity.EntityType.ENDER_DRAGON, l);
        //#endif
    }

    /** El número del dragón que espera la pelea (null si no hay pelea o ya murió). */
    public static UUID dragonDe(ServerLevel l) {
        var f = l.getDragonFight();
        //#if MC >= 26.1
        //$$ return f == null ? null : f.dragonUUID();
        //#else
        return f == null ? null : f.getDragonUUID();
        //#endif
    }

    /** El logro de matar al dragón. */
    public static void logro(ServerPlayer p, Entity muerto) {
        //#if MC >= 26.1
        //$$ net.minecraft.advancements.triggers.CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(p, muerto, p.level().damageSources().playerAttack(p));
        //#else
        net.minecraft.advancements.CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(p, muerto, p.level().damageSources().playerAttack(p));
        //#endif
    }
}
