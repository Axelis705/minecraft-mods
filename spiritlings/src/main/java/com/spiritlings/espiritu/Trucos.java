package com.spiritlings.espiritu;

import com.axeliscore.combat.Combate;
import com.axeliscore.fx.Efectos;
import com.axeliscore.fx.Fx;
import com.axeliscore.luz.Luces;
import com.axeliscore.plat.Plat;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * El truco de cada elemento (tecla V). Evolucionado llega más lejos y pega más fuerte, y en su forma final todavía más.
 * <ul>
 *     <li><b>Fuego, Llamarada</b>: un anillo de fuego quema a los enemigos de alrededor y cocina la comida cruda que esté tirada.</li>
 *     <li><b>Agua, Marea</b>: te cura, te apaga y hace crecer los cultivos cercanos.</li>
 *     <li><b>Tierra, Raíces</b>: trae a tus pies los objetos y la experiencia de alrededor y enreda a los enemigos.</li>
 *     <li><b>Aire, Ráfaga</b>: te lanza hacia donde miras y aparta a los enemigos.</li>
 *     <li><b>Luz, Destello</b>: delata y debilita a los monstruos; a los no muertos los quema.</li>
 *     <li><b>Sombra, Velo</b> (el secreto): te vuelve invisible y rápido; los que te seguían te pierden y quedan torpes.</li>
 * </ul>
 */
public final class Trucos {
    /** Lo que la llamarada cocina (crudo → cocido). */
    private static final Map<String, String> COCINA = Map.ofEntries(Map.entry("minecraft:beef", "minecraft:cooked_beef"),
            Map.entry("minecraft:porkchop", "minecraft:cooked_porkchop"), Map.entry("minecraft:chicken", "minecraft:cooked_chicken"),
            Map.entry("minecraft:mutton", "minecraft:cooked_mutton"), Map.entry("minecraft:rabbit", "minecraft:cooked_rabbit"),
            Map.entry("minecraft:cod", "minecraft:cooked_cod"), Map.entry("minecraft:salmon", "minecraft:cooked_salmon"),
            Map.entry("minecraft:potato", "minecraft:baked_potato"), Map.entry("minecraft:kelp", "minecraft:dried_kelp"));
    /** (Pruebas) Cuántos enemigos tocó el último truco, cuántas cosas cocinó o atrajo y cuántos cultivos hizo crecer. */
    public static int tocados, cocinados, atraidos, crecidos;

    private Trucos() {
    }

    static void hacer(ServerPlayer p, Espiritin ent, Elemento e, int forma) {
        ServerLevel l = (ServerLevel) p.level();
        Vec3 aqui = p.position();
        boolean evo = forma >= 1;
        // la forma final llega un tercio más lejos y pega un tercio más fuerte
        double m = forma >= 2 ? 1.35 : 1;
        float escala = forma >= 2 ? 1.8F : evo ? 1.4F : 1F;
        Efectos.lanzar(l, Espiritus.M + ":truco_" + e.id, aqui.add(0, 0.1, 0), new Vec3(0, 1, 0), escala);
        Combate.sonido(l, aqui, Espiritus.M + ":truco", 1F, 0.9F + e.ordinal() * 0.08F);
        tocados = 0;
        switch (e) {
            case FUEGO -> {
                double r = (evo ? 7 : 5) * m;
                Combate.sonido(l, aqui, "minecraft:item.firecharge.use", 1F, 0.9F);
                Combate.sonido(l, aqui, "minecraft:entity.blaze.shoot", 0.7F, 0.8F);
                Luces.punto(l, aqui.add(0, 1, 0), 15, 25);
                for (LivingEntity x : enemigos(p, r)) {
                    x.setRemainingFireTicks(100);
                    Combate.danar(x, Combate.fuente(l, p), (float) ((evo ? 7 : 4) * m));
                    tocados++;
                }
                for (ItemEntity ie : l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(r), x -> x.isAlive())) {
                    String cocido = COCINA.get(Plat.itemId(ie.getItem().getItem()));
                    if (cocido != null) {
                        ie.setItem(new ItemStack(Plat.item(cocido), ie.getItem().getCount()));
                        Combate.particulas(l, "smoke", ie.position().add(0, 0.3, 0), 6, 0.1, 0.1, 0.1, 0.01);
                        cocinados++;
                    }
                }
            }
            case AGUA -> {
                int r = (int) Math.round((evo ? 6 : 4) * m);
                Combate.sonido(l, aqui, "minecraft:entity.dolphin.splash", 1F, 1F);
                Combate.sonido(l, aqui, "minecraft:entity.player.splash", 0.6F, 1.2F);
                p.heal((float) ((evo ? 10 : 6) * m));
                p.clearFire();
                Plat.efecto(p, "minecraft:regeneration", 100, 0);
                BlockPos c = p.blockPosition();
                for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -1, -r), c.offset(r, 1, r))) {
                    BlockState st = l.getBlockState(pos);
                    if (st.getBlock() instanceof CropBlock crop && !crop.isMaxAge(st)) {
                        l.setBlock(pos, crop.getStateForAge(Math.min(crop.getMaxAge(), crop.getAge(st) + (evo ? 3 : 2))), 2);
                        Combate.particulas(l, "minecraft:happy_villager", Vec3.atCenterOf(pos), 4, 0.25, 0.25, 0.25, 0);
                        crecidos++;
                    }
                }
            }
            case TIERRA -> {
                double r = (evo ? 12 : 8) * m;
                Combate.sonido(l, aqui, "minecraft:block.rooted_dirt.break", 1F, 0.7F);
                Combate.sonido(l, aqui, "minecraft:item.bone_meal.use", 1F, 0.8F);
                Plat.efecto(p, "minecraft:resistance", 120, evo ? 1 : 0);
                for (ItemEntity ie : l.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(r), x -> x.isAlive())) {
                    Combate.particulas(l, "minecraft:happy_villager", ie.position().add(0, 0.2, 0), 3, 0.1, 0.1, 0.1, 0);
                    ie.teleportTo(aqui.x, aqui.y + 0.2, aqui.z);
                    ie.setNoPickUpDelay();
                    atraidos++;
                }
                for (ExperienceOrb orbe : l.getEntitiesOfClass(ExperienceOrb.class, p.getBoundingBox().inflate(r), x -> x.isAlive())) {
                    orbe.teleportTo(aqui.x, aqui.y + 0.2, aqui.z);
                    atraidos++;
                }
                for (LivingEntity x : enemigos(p, evo ? 8 : 6)) {
                    Plat.efecto(x, "minecraft:slowness", evo ? 120 : 80, 4);
                    Combate.particulas(l, "minecraft:composter", x.position().add(0, 0.3, 0), 12, 0.3, 0.3, 0.3, 0);
                    tocados++;
                }
            }
            case AIRE -> {
                Combate.sonido(l, aqui, "minecraft:entity.ender_dragon.flap", 0.8F, 1.5F);
                Combate.sonido(l, aqui, "minecraft:entity.phantom.flap", 1F, 1.2F);
                for (LivingEntity x : enemigos(p, 5)) {
                    Combate.empujarDesde(x, aqui, 1.4, 0.5);
                    tocados++;
                }
                Vec3 mira = p.getLookAngle();
                double k = (evo ? 2.0 : 1.5) * (forma >= 2 ? 1.2 : 1);
                Plat.efecto(p, "minecraft:slow_falling", 120, 0);
                Plat.push(p, mira.x * k, Math.max(0.45, mira.y * k + 0.35), mira.z * k);
            }
            case LUZ -> {
                double r = (evo ? 16 : 12) * m;
                Combate.sonido(l, aqui, "minecraft:block.beacon.activate", 1F, 1.6F);
                Fx.flash(p, 0x66FFF6C0, 10);
                Fx.rayosCerca(l, ent.position(), 24, 0xFFFFE9A0, 30);
                Luces.punto(l, aqui.add(0, 1, 0), 15, 60);
                for (LivingEntity x : enemigos(p, r)) {
                    Plat.efecto(x, "minecraft:glowing", 300, 0);
                    Plat.efecto(x, "minecraft:weakness", 200, 0);
                    if (x.isInvertedHealAndHarm()) {
                        x.setRemainingFireTicks(100);
                        Combate.danar(x, Combate.fuente(l, p), (float) ((evo ? 10 : 6) * m));
                    }
                    tocados++;
                }
            }
            case SOMBRA -> {
                double r = (evo ? 12 : 8) * m;
                Combate.sonido(l, aqui, "minecraft:entity.enderman.teleport", 0.9F, 0.6F);
                Combate.sonido(l, aqui, "minecraft:entity.illusioner.mirror_move", 1F, 0.8F);
                Plat.efecto(p, "minecraft:invisibility", evo ? 240 : 160, 0);
                Plat.efecto(p, "minecraft:speed", evo ? 240 : 160, 0);
                for (net.minecraft.world.entity.Mob mob : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(r),
                        x -> x.isAlive() && !(x instanceof Espiritin) && x.distanceToSqr(p) <= r * r)) {
                    boolean meSeguia = mob.getTarget() == p;
                    if (meSeguia) {
                        mob.setTarget(null);
                    }
                    if (meSeguia || mob instanceof Enemy) {
                        Plat.efecto(mob, "minecraft:slowness", evo ? 120 : 80, 1);
                        Plat.efecto(mob, "minecraft:weakness", evo ? 160 : 100, 0);
                        Combate.particulas(l, "minecraft:squid_ink", mob.position().add(0, mob.getBbHeight() * 0.8, 0), 8, 0.2, 0.2, 0.2, 0.02);
                        tocados++;
                    }
                }
            }
            default -> {
            }
        }
    }

    /** Los enemigos (monstruos y lo que te esté atacando) a esa distancia del jugador. */
    private static List<LivingEntity> enemigos(ServerPlayer p, double r) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), x -> Combate.blanco(p, x) && !(x instanceof Espiritin)
                && (x instanceof Enemy || x instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p) && x.distanceToSqr(p) <= r * r);
    }
}
