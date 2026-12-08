package com.harvestcrops.defensa;

import com.axeliscore.combat.Combate;
import com.axeliscore.combat.Proyectil;
import com.harvestcrops.enemigo.Cuervo;
import com.harvestcrops.enemigo.Enemigo;
import com.harvestcrops.granja.Granja;
import com.harvestcrops.granja.Granjas;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** (Servidor) Lo que hacen las defensas durante una oleada: apuntar a la plaga más cercana que ven y disparar; el espantapájaros asusta. */
public final class Defensas {
    /** Etiqueta de los proyectiles de las torretas. */
    public static final String TORRETA = "harvest_torreta";

    /** Cuándo puede volver a disparar cada una (tiempo del mundo). */
    private static final Map<BlockPos, Long> LISTA = new HashMap<>();

    private Defensas() {
    }

    /** Cada tick de una granja en oleada. */
    public static void tick(ServerLevel l, Granja g) {
        if (g.defensas.isEmpty()) {
            return;
        }
        long now = l.getGameTime();
        g.defensas.removeIf(p -> l.isLoaded(p) && !(l.getBlockState(p).getBlock() instanceof DefensaBlock));
        for (BlockPos p : g.defensas) {
            if (!l.isLoaded(p) || !(l.getBlockEntity(p) instanceof DefensaBE be)) {
                continue;
            }
            Defensa d = be.tipo();
            if (d == Defensa.ESPANTAPAJAROS) {
                if (now % 10 == 0) {
                    asustar(l, g, p, d);
                }
                continue;
            }
            if (LISTA.getOrDefault(p, 0L) > now) {
                continue;
            }
            Vec3 boca = Vec3.atBottomCenterOf(p).add(0, d == Defensa.MORTERO ? 0.9 : 1.05, 0);
            LivingEntity blanco = buscar(l, g, boca, d);
            if (blanco == null) {
                LISTA.put(p.immutable(), now + 10);
                continue;
            }
            LISTA.put(p.immutable(), now + d.cadencia);
            ServerPlayer dueno = be.dueno == null ? null : l.getServer().getPlayerList().getPlayer(be.dueno);
            Entity quien = dueno != null && Granjas.valido(dueno) ? dueno : null;
            Proyectil pr = Proyectil.hacia(l, d.tipoProyectil(), quien, boca, blanco, d.rapidez());
            pr.con(d.dano, e -> e instanceof Enemigo);
            pr.addTag(TORRETA);   // (para no hacer el "¡tac!" del jugador cuando pega la torreta)
            Vec3 v = pr.getDeltaMovement();
            if (d == Defensa.AMETRALLADORA) {
                // un poco de dispersión
                pr.setDeltaMovement(v.add((l.getRandom().nextDouble() - 0.5) * 0.12, (l.getRandom().nextDouble() - 0.5) * 0.08,
                        (l.getRandom().nextDouble() - 0.5) * 0.12));
            }
            float giro = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
            float altura = (float) Math.toDegrees(Math.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z)));
            be.disparo(giro, altura);
            Combate.sonido(l, boca, "harvest_crops:" + d.sonido, d == Defensa.AMETRALLADORA ? 0.7F : 1F, 0.95F + l.getRandom().nextFloat() * 0.1F);
        }
    }

    /** La plaga más cercana dentro del alcance que se ve desde la boca. */
    private static LivingEntity buscar(ServerLevel l, Granja g, Vec3 boca, Defensa d) {
        LivingEntity mejor = null;
        double md = d.alcance * d.alcance;
        AABB caja = new AABB(boca.x - d.alcance, boca.y - d.alcance, boca.z - d.alcance, boca.x + d.alcance, boca.y + d.alcance, boca.z + d.alcance);
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, caja, x -> x instanceof Enemigo && x.isAlive())) {
            double dd = e.distanceToSqr(boca);
            if (dd >= md) {
                continue;
            }
            Vec3 a = e.position().add(0, e.getBbHeight() * 0.5, 0);
            if (d != Defensa.MORTERO && l.clip(new ClipContext(boca, a, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType()
                    != HitResult.Type.MISS) {
                continue;
            }
            md = dd;
            mejor = e;
        }
        return mejor;
    }

    /**
     * El espantapájaros: a cada cuervo que baja o come cerca le da un susto... a veces (30 %: si no se asusta esa vez, ya no le hace caso
     * hasta que vuelva a bajar). No los detiene a todos (si no, la granja sería imposible de perder).
     */
    private static void asustar(ServerLevel l, Granja g, BlockPos p, Defensa d) {
        Vec3 c = Vec3.atBottomCenterOf(p);
        AABB caja = new AABB(c.x - d.alcance, c.y - 3, c.z - d.alcance, c.x + d.alcance, c.y + 4, c.z + d.alcance);
        for (Cuervo cu : l.getEntitiesOfClass(Cuervo.class, caja, Entity::isAlive)) {
            cu.intentarAsustar(c, 0.3F);
        }
    }

    /** Terminó una oleada: los espantapájaros se van gastando (a las 3 oleadas se desbaratan). */
    public static void finOleada(ServerLevel l, Granja g) {
        for (BlockPos p : new java.util.ArrayList<>(g.defensas)) {
            if (l.isLoaded(p) && l.getBlockEntity(p) instanceof DefensaBE be && be.tipo() == Defensa.ESPANTAPAJAROS) {
                be.usos++;
                be.changed();
                if (be.usos >= 3) {
                    l.destroyBlock(p, false);
                    g.defensas.remove(p);
                    LISTA.remove(p);
                    for (net.minecraft.server.level.ServerPlayer pl : Granjas.enZona(l, g, 16)) {
                        com.axeliscore.plat.Plat.msg(pl, net.minecraft.network.chat.Component.translatable(com.harvestcrops.HarvestCrops.MODID
                                + ".defensa.desbaratado"), true);
                    }
                }
            }
        }
    }

    /** Se quitó una defensa. */
    public static void quitar(ServerLevel l, BlockPos pos) {
        LISTA.remove(pos);
        for (Granja g : Granjas.todas(l.getServer())) {
            if (g.defensas.remove(pos)) {
                Granjas.guardar(l.getServer());
            }
        }
    }

    /** Para las pruebas: ¿de quién es? */
    public static UUID dueno(ServerLevel l, BlockPos p) {
        return l.getBlockEntity(p) instanceof DefensaBE be ? be.dueno : null;
    }
}
