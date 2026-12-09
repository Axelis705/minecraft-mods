package com.divinepacts.pacto;

import com.axeliscore.combat.Combate;
import com.axeliscore.fx.Fx;
import com.axeliscore.plat.Plat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Los dioses del mod. Primera tanda (5 de 25): Poseidón, Thor, Anubis, Quetzalcóatl y Lithara.
 * <p>
 * Cada uno se escribe con dos funciones: {@code cada segundo} (don, carga y favor) y {@code poder}. Los efectos de poción duran 3
 * segundos y se renuevan cada segundo: al cambiar de dios se van solos.
 */
public final class Dioses {
    public static final List<Dios> TODOS = new ArrayList<>();
    private static final int CORTO = 70, LARGO = 320;

    public static final Dios POSEIDON = nuevo(new Dios("poseidon", 0x3FB6E8, "minecraft:trident", 25, "divine_pacts.medidor.humedad",
            Dioses::poseidon, Dioses::ola));
    public static final Dios THOR = nuevo(new Dios("thor", 0xF2D34E, "minecraft:lightning_rod", 30, "", Dioses::thor, Dioses::trueno));
    public static final Dios ANUBIS = nuevo(new Dios("anubis", 0xD9A441, "minecraft:skeleton_skull", 30, "", Dioses::anubis, Dioses::juicio));
    public static final Dios QUETZALCOATL = nuevo(new Dios("quetzalcoatl", 0x3FD68A, "minecraft:feather", 20, "", Dioses::quetzalcoatl,
            Dioses::vuelo));
    public static final Dios LITHARA = nuevo(new Dios("lithara", 0xB98CFF, "minecraft:amethyst_cluster", 25, "", Dioses::lithara,
            Dioses::puas));

    private Dioses() {
    }

    private static Dios nuevo(Dios d) {
        TODOS.add(d);
        return d;
    }

    public static Dios de(String id) {
        for (Dios d : TODOS) {
            if (d.id.equals(id)) {
                return d;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ ayudas

    private static boolean mojado(ServerPlayer p) {
        return p.isInWater() || p.level().isRainingAt(p.blockPosition()) || p.level().isRainingAt(p.blockPosition().above());
    }

    private static boolean nether(ServerPlayer p) {
        return p.level().dimension() == Level.NETHER;
    }

    private static boolean bajoCielo(ServerPlayer p) {
        return p.level().canSeeSky(p.blockPosition().above());
    }

    private static boolean deDia(ServerPlayer p) {
        long t = Plat.dayTime(p.level()) % 24000L;
        return p.level().dimension() == Level.OVERWORLD && t < 12300 && !p.level().isRaining();
    }

    private static void efecto(ServerPlayer p, String id, int nivel) {
        Plat.efecto(p, "minecraft:" + id, CORTO, nivel);
    }

    /** A quién mira el jugador (hasta {@code dist} bloques), o null. */
    private static LivingEntity mirado(ServerPlayer p, double dist) {
        Vec3 ojo = p.getEyePosition(), mira = p.getLookAngle(), fin = ojo.add(mira.scale(dist));
        HitResult pared = p.pick(dist, 1F, false);
        if (pared.getType() != HitResult.Type.MISS) {
            fin = pared.getLocation();
        }
        // el más cercano cuya caja cruce la línea de la mirada (hecho a mano: igual en todas las versiones)
        LivingEntity mejor = null;
        double md = Double.MAX_VALUE;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().expandTowards(mira.scale(dist)).inflate(1.5),
                x -> x != p && x.isAlive() && !x.isSpectator() && Combate.blanco(p, x))) {
            java.util.Optional<Vec3> toque = e.getBoundingBox().inflate(0.35).clip(ojo, fin);
            if (toque.isPresent()) {
                double dd = toque.get().distanceToSqr(ojo);
                if (dd < md) {
                    md = dd;
                    mejor = e;
                }
            }
        }
        return mejor;
    }

    /** Los enemigos a {@code radio} bloques de un punto. */
    private static List<LivingEntity> cerca(ServerPlayer p, Vec3 c, double radio) {
        return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(c.x - radio, c.y - radio, c.z - radio, c.x + radio, c.y + radio, c.z + radio),
                e -> e != p && e.distanceToSqr(c) <= radio * radio && Combate.blanco(p, e));
    }

    private static void golpe(ServerPlayer p, LivingEntity e, float dano) {
        Plat.sinInvulnerable(e);
        Plat.hurt(e, Combate.fuente(p.level(), p), dano);
    }

    // ------------------------------------------------------------------ Poseidón (mar)

    /** Respira bajo el agua y nada rápido; en seco se va secando (5 minutos) y entonces va lento. En el Nether se seca el triple. */
    private static void poseidon(ServerPlayer p, int nivel, Estado e) {
        final int tope = 300;
        boolean agua = mojado(p);
        int seco = agua ? Math.max(0, e.ver("seco") - 30) : Math.min(tope, e.mas("seco", nether(p) ? 3 : 1));
        e.poner("seco", seco);
        e.medidor = 1F - seco / (float) tope;
        efecto(p, "water_breathing", 0);
        if (p.isInWater()) {
            efecto(p, "dolphins_grace", 0);
            if (nivel >= 2) {
                Plat.efecto(p, "minecraft:night_vision", LARGO, 0);
                efecto(p, "haste", nivel - 2);
            }
        }
        if (nivel >= 3 && agua) {
            efecto(p, "strength", 0);
        }
        if (seco >= tope) {
            efecto(p, "slowness", 0);
            efecto(p, "weakness", 0);
        }
        // favor: pescar, pelear mojado, nadar; el Nether lo ofende
        Pactos.favor(p, 2F * Pactos.subio(p, e, Stats.FISH_CAUGHT));
        int bajas = Pactos.subio(p, e, Stats.MOB_KILLS) + 3 * Pactos.subio(p, e, Stats.PLAYER_KILLS);
        if (agua) {
            Pactos.favor(p, bajas);
        }
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.SWIM_ONE_CM) / 6000F + Pactos.subio(p, e, Stats.WALK_UNDER_WATER_ONE_CM) / 6000F);
        if (nether(p)) {
            Pactos.gota(p, e, -1F / 30F);
        }
    }

    /** La ola: empuja y golpea a todos los que tiene delante, y apaga el fuego de sus aliados. */
    private static boolean ola(ServerPlayer p, int nivel) {
        Vec3 mira = p.getLookAngle(), plano = new Vec3(mira.x, 0, mira.z).normalize();
        if (plano.lengthSqr() < 0.01) {
            plano = Combate.adelante(p.getYRot());
        }
        double largo = 5 + nivel * 1.5;
        Level l = p.level();
        for (int i = 1; i <= (int) largo; i++) {
            Vec3 c = p.position().add(plano.scale(i)).add(0, 0.6, 0);
            Combate.particulas(l, "splash", c, 24, 0.9, 0.5, 0.9, 0.3);
            Combate.particulas(l, "cloud", c, 3, 0.7, 0.3, 0.7, 0.02);
        }
        Vec3 centro = p.position().add(plano.scale(largo / 2));
        for (LivingEntity e : cerca(p, centro, largo / 2 + 1.5)) {
            Vec3 a = e.position().subtract(p.position());
            if (a.x * plano.x + a.z * plano.z < 0) {
                continue;
            }
            golpe(p, e, 3F + nivel * 2F);
            Plat.push(e, plano.x * (1.1 + nivel * 0.25), 0.45, plano.z * (1.1 + nivel * 0.25));
            e.clearFire();
            Plat.efecto(e, "minecraft:slowness", 60, 1);
        }
        p.clearFire();
        Estado es = Pactos.estado(p);
        es.poner("seco", Math.max(0, es.ver("seco") - 120));
        Combate.sonido(l, p.position(), "minecraft:entity.generic.splash", 1.4F, 0.7F);
        Combate.sonido(l, p.position(), "minecraft:item.trident.riptide_3", 1F, 0.9F);
        return true;
    }

    // ------------------------------------------------------------------ Thor (trueno)

    /** Fuerte en la lluvia y más en la tormenta; come como un dios: el hambre le baja más rápido. */
    private static void thor(ServerPlayer p, int nivel, Estado e) {
        Level l = p.level();
        boolean lluvia = l.isRaining() && bajoCielo(p), tormenta = l.isThundering() && bajoCielo(p);
        if (lluvia || nivel >= 3) {
            efecto(p, "strength", tormenta && nivel >= 2 ? 1 : 0);
        }
        if (tormenta) {
            efecto(p, "resistance", 0);
            efecto(p, "speed", 0);
        }
        if (nivel >= 2) {
            efecto(p, "fire_resistance", 0);
        }
        p.causeFoodExhaustion(0.05F);
        // favor: la batalla; huir de ella (morir) ya lo castiga Pactos
        int bajas = Pactos.subio(p, e, Stats.MOB_KILLS);
        Pactos.gota(p, e, bajas * (tormenta ? 1F : 0.5F));
        Pactos.favor(p, 5F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.DAMAGE_DEALT) / 1500F);
    }

    /** Llama un rayo donde mira (hasta 20, 30 o 40 bloques). El rayo es suyo: no incendia ni lo daña a él. */
    private static boolean trueno(ServerPlayer p, int nivel) {
        double dist = 10 + nivel * 10;
        LivingEntity blanco = mirado(p, dist);
        Vec3 donde = blanco != null ? blanco.position() : p.pick(dist, 1F, false).getLocation();
        ServerLevel l = (ServerLevel) p.level();
        if (!(Plat.create(Plat.tipo("minecraft:lightning_bolt"), l) instanceof LightningBolt rayo)) {
            return false;
        }
        rayo.setPos(donde.x, donde.y, donde.z);
        rayo.setVisualOnly(true);
        l.addFreshEntity(rayo);
        for (LivingEntity e : cerca(p, donde, 3.2)) {
            golpe(p, e, 4F + nivel * 2F + (l.isThundering() ? 2F : 0F));
            Combate.empujarDesde(e, donde, 0.6, 0.35);
            Plat.efecto(e, "minecraft:glowing", 100, 0);
        }
        Combate.particulas(l, "electric_spark", donde.add(0, 0.5, 0), 40, 1.2, 0.8, 1.2, 0.4);
        Fx.shakeNear(rayo, 12, 0.5F, 10);
        return true;
    }

    // ------------------------------------------------------------------ Anubis (los muertos)

    /** Los no-muertos no lo atacan (si él no los ataca) y ve en la oscuridad; el sol lo debilita. Matar no-muertos lo ofende. */
    private static void anubis(ServerPlayer p, int nivel, Estado e) {
        boolean sol = deDia(p) && bajoCielo(p);
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(20), x -> x.getTarget() == p && noMuerto(x))) {
            if (m.getLastHurtByMob() != p) {
                m.setTarget(null);
            }
        }
        if (nivel >= 2) {
            Plat.efecto(p, "minecraft:night_vision", LARGO, 0);
        }
        if (!sol) {
            if (nivel >= 2) {
                efecto(p, "speed", 0);
            }
            if (nivel >= 3) {
                efecto(p, "strength", 0);
            }
        } else {
            efecto(p, "weakness", 0);
        }
        int suyos = 0;
        for (String t : NO_MUERTOS) {
            suyos += Pactos.mato(p, e, Plat.tipo("minecraft:" + t));
        }
        int bajas = Pactos.subio(p, e, Stats.MOB_KILLS) - suyos;
        Pactos.favor(p, -2F * suyos);
        Pactos.gota(p, e, Math.max(0, bajas) * (sol ? 0.5F : 1F));
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
        if (!sol && !bajoCielo(p)) {
            Pactos.gota(p, e, 1F / 90F);
        }
    }

    private static final String[] NO_MUERTOS = {"zombie", "skeleton", "husk", "stray", "drowned", "zombie_villager", "wither_skeleton", "phantom",
            "zombified_piglin"};

    private static boolean noMuerto(Mob m) {
        String id = net.minecraft.world.entity.EntityType.getKey(m.getType()).getPath();
        for (String t : NO_MUERTOS) {
            if (t.equals(id)) {
                return true;
            }
        }
        return id.equals("bogged") || id.equals("zoglin") || id.equals("skeleton_horse") || id.equals("zombie_horse");
    }

    /** El juicio: pesa el corazón de a quien mira (12 bloques): lo marchita y lo frena, y Anubis se cura. En avatar alcanza a los de al lado. */
    private static boolean juicio(ServerPlayer p, int nivel) {
        LivingEntity blanco = mirado(p, 12 + nivel * 2);
        if (blanco == null) {
            Plat.msg(p, net.minecraft.network.chat.Component.translatable("divine_pacts.sin_blanco"), true);
            return false;
        }
        List<LivingEntity> todos = new ArrayList<>();
        todos.add(blanco);
        if (nivel >= 3) {
            for (LivingEntity e : cerca(p, blanco.position(), 3.5)) {
                if (e != blanco) {
                    todos.add(e);
                }
            }
        }
        Level l = p.level();
        for (LivingEntity e : todos) {
            golpe(p, e, 2F + nivel);
            Plat.efecto(e, "minecraft:wither", 80 + nivel * 20, 1);
            Plat.efecto(e, "minecraft:slowness", 80, 1);
            Plat.efecto(e, "minecraft:weakness", 100, 0);
            Combate.particulas(l, "soul", e.position().add(0, 1, 0), 18, 0.4, 0.7, 0.4, 0.03);
        }
        p.heal(3F + nivel);
        Combate.particulas(l, "soul_fire_flame", p.position().add(0, 1, 0), 12, 0.4, 0.6, 0.4, 0.02);
        Combate.sonido(l, blanco.position(), "minecraft:entity.wither.shoot", 0.7F, 0.6F);
        Combate.sonido(l, p.position(), "minecraft:block.respawn_anchor.charge", 0.8F, 0.7F);
        return true;
    }

    // ------------------------------------------------------------------ Quetzalcóatl (viento)

    /** Salta más y nunca se lastima al caer; bajo tierra, lejos del cielo, pica lento. */
    private static void quetzalcoatl(ServerPlayer p, int nivel, Estado e) {
        boolean hondo = !bajoCielo(p) && p.getY() < 40 && p.level().dimension() == Level.OVERWORLD;
        efecto(p, "jump_boost", nivel >= 2 ? 1 : 0);
        if (p.fallDistance > 2.5F && !p.isFallFlying()) {
            Plat.efecto(p, "minecraft:slow_falling", 40, 0);
        }
        if (nivel >= 2 && bajoCielo(p)) {
            efecto(p, "speed", nivel >= 3 && p.getY() > 100 ? 1 : 0);
        }
        if (hondo) {
            efecto(p, "mining_fatigue", 0);
            Pactos.gota(p, e, -1F / 45F);
        } else if (p.getY() > 110 && bajoCielo(p)) {
            Pactos.gota(p, e, 1F / 20F);
        }
        // favor: dar vida y civilización (criar animales, comerciar) y volar
        Pactos.favor(p, 2F * Pactos.subio(p, e, Stats.ANIMALS_BRED));
        Pactos.favor(p, Pactos.subio(p, e, Stats.TRADED_WITH_VILLAGER));
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.AVIATE_ONE_CM) / 8000F);
    }

    /** El vuelo de la serpiente: se lanza hacia donde mira y planea; en avatar la ráfaga empuja a los que deja atrás. */
    private static boolean vuelo(ServerPlayer p, int nivel) {
        Vec3 mira = p.getLookAngle();
        double f = 1.1 + nivel * 0.25;
        p.setDeltaMovement(Vec3.ZERO);
        Plat.push(p, mira.x * f, Math.max(0.75, mira.y * f + 0.6), mira.z * f);
        p.resetFallDistance();
        Plat.efecto(p, "minecraft:slow_falling", 100 + nivel * 40, 0);
        Level l = p.level();
        Combate.particulas(l, "cloud", p.position().add(0, 0.2, 0), 30, 0.8, 0.2, 0.8, 0.08);
        if (nivel >= 3) {
            for (LivingEntity e : cerca(p, p.position(), 4.5)) {
                Combate.empujarDesde(e, p.position(), 1.3, 0.5);
                golpe(p, e, 3F);
            }
        }
        Combate.sonido(l, p.position(), "minecraft:entity.ender_dragon.flap", 1F, 1.3F);
        Combate.sonido(l, p.position(), "minecraft:entity.phantom.flap", 1F, 0.8F);
        return true;
    }

    // ------------------------------------------------------------------ Lithara (cristal)

    /** Piel de cristal: aguanta más los golpes; pesa: en el agua se hunde y casi no se mueve. */
    private static void lithara(ServerPlayer p, int nivel, Estado e) {
        efecto(p, "resistance", 0);
        if (nivel >= 2 && !bajoCielo(p)) {
            efecto(p, "haste", 0);
        }
        if (nivel >= 3 && e.mas("coraza", 1) >= 30) {
            e.poner("coraza", 0);
            Plat.efecto(p, "minecraft:absorption", 600, 0);
        }
        if (p.isInWater()) {
            efecto(p, "slowness", 2);
            if (!p.onGround()) {
                Vec3 v = p.getDeltaMovement();
                Plat.push(p, -v.x * 0.4, Math.min(-v.y, 0) - 0.08, -v.z * 0.4);
            }
            Pactos.gota(p, e, -1F / 30F);
        } else if (!bajoCielo(p) && p.getY() < 50) {
            Pactos.gota(p, e, 1F / 60F);
        }
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * 0.34F);
        Pactos.favor(p, 3F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** Picar minerales y amatista le agrada a Lithara (lo avisa el Core cada vez que un jugador rompe un bloque). */
    public static void alRomper(ServerPlayer p, BlockState st) {
        if (Pactos.dios(p) != LITHARA) {
            return;
        }
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
        if (id.endsWith("_ore") || id.contains("amethyst") || id.equals("ancient_debris")) {
            Pactos.gota(p, Pactos.estado(p), id.contains("diamond") || id.contains("emerald") || id.equals("ancient_debris") ? 2F : 0.5F);
        }
    }

    /** Púas de cristal: brotan a su alrededor, golpean y frenan a los que estén cerca. */
    private static boolean puas(ServerPlayer p, int nivel) {
        double radio = 3.5 + nivel * 0.5;
        ServerLevel l = (ServerLevel) p.level();
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * 2 * i / 10;
            Vec3 c = p.position().add(Math.cos(a) * radio * 0.75, 0.1, Math.sin(a) * radio * 0.75);
            com.axeliscore.fx.Efectos.lanzar(l, "axelis_core:cristal_estalla", c);
        }
        for (LivingEntity e : cerca(p, p.position(), radio)) {
            golpe(p, e, 3F + nivel * 2F);
            Combate.empujarDesde(e, p.position(), 0.5, 0.5);
            Plat.efecto(e, "minecraft:slowness", 80, 2);
        }
        Plat.efecto(p, "minecraft:resistance", 80, 1);
        Combate.sonido(l, p.position(), "minecraft:block.amethyst_cluster.break", 1.4F, 0.6F);
        Combate.sonido(l, p.position(), "minecraft:block.amethyst_block.chime", 1.4F, 0.8F);
        Fx.shakeNear(p, 8, 0.35F, 8);
        return true;
    }
}
