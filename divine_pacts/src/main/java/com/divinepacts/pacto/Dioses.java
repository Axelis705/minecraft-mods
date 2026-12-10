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

    // segunda tanda
    public static final Dios ZEUS = nuevo(new Dios("zeus", 0xF4E27A, "minecraft:nether_star", 75, "", Dioses::zeus, Dioses::tormenta));
    public static final Dios HADES = nuevo(new Dios("hades", 0x6FC8FF, "minecraft:wither_skeleton_skull", 40, "", Dioses::hades, Dioses::yelmo));
    public static final Dios ODIN = nuevo(new Dios("odin", 0x8FB4E8, "minecraft:ender_eye", 40, "", Dioses::odin, Dioses::ojo));
    public static final Dios RA = nuevo(new Dios("ra", 0xFFB93A, "minecraft:sunflower", 25, "", Dioses::ra, Dioses::disco));
    public static final Dios NIVARA = nuevo(new Dios("nivara", 0xA8E4FF, "minecraft:blue_ice", 25, "", Dioses::nivara, Dioses::ventisca));

    // tercera tanda
    public static final Dios ATENEA = nuevo(new Dios("atenea", 0xD9B36A, "minecraft:shield", 35, "", Dioses::atenea, Dioses::egida));
    public static final Dios ARES = nuevo(new Dios("ares", 0xE0483C, "minecraft:iron_sword", 35, "", Dioses::ares, Dioses::grito));
    public static final Dios HERMES = nuevo(new Dios("hermes", 0xF2E6A0, "minecraft:rabbit_foot", 12, "", Dioses::hermes, Dioses::impulso).vida(14));
    public static final Dios LOKI = nuevo(new Dios("loki", 0x6FE07A, "minecraft:ender_pearl", 25, "", Dioses::loki, Dioses::trueque));
    public static final Dios HELA = nuevo(new Dios("hela", 0x8CF0D8, "minecraft:bone", 30, "", Dioses::hela, Dioses::cosecha).vida(16));

    // cuarta tanda (inventados)
    public static final Dios MORVEK = nuevo(new Dios("morvek", 0xE87AB8, "minecraft:red_mushroom", 30, "", Dioses::morvek, Dioses::esporas));
    public static final Dios ZUMBRA = nuevo(new Dios("zumbra", 0xC6E03A, "minecraft:honeycomb", 25, "", Dioses::zumbra, Dioses::enjambre));
    public static final Dios OOR = nuevo(new Dios("oor", 0x7A70FF, "minecraft:glow_ink_sac", 25, "divine_pacts.medidor.hondura", Dioses::oor,
            Dioses::tentaculos));
    public static final Dios RESONNA = nuevo(new Dios("resonna", 0xDDE6F5, "minecraft:echo_shard", 30, "", Dioses::resonna, Dioses::alarido));
    public static final Dios AEVUM = nuevo(new Dios("aevum", 0xF08A4B, "minecraft:clock", 45, "", Dioses::aevum, Dioses::retorno));

    // quinta tanda (inventados)
    public static final Dios FERROX = nuevo(new Dios("ferrox", 0xA9B7C4, "minecraft:piston", 20, "", Dioses::ferrox, Dioses::gancho).vida(24));
    public static final Dios MIRELLE = nuevo(new Dios("mirelle", 0xD8B4FF, "minecraft:spyglass", 35, "", Dioses::mirelle, Dioses::doble));
    public static final Dios SANGREL = nuevo(new Dios("sangrel", 0xC2143C, "minecraft:redstone", 30, "", Dioses::sangrel, Dioses::sacrificio));
    public static final Dios NULO = nuevo(new Dios("nulo", 0xC23DFF, "minecraft:ender_eye", 18, "", Dioses::nulo, Dioses::paso));
    public static final Dios IGNAR = nuevo(new Dios("ignar", 0xFF6A1A, "minecraft:magma_cream", 30, "", Dioses::ignar, Dioses::erupcion));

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

    private static boolean superficie(ServerPlayer p) {
        return p.level().dimension() == Level.OVERWORLD;
    }

    private static String suelo(ServerPlayer p) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(p.level().getBlockState(p.blockPosition().below()).getBlock()).getPath();
    }

    /** Los compañeros a {@code radio} bloques: jugadores de su mismo equipo (o, si ninguno tiene equipo, todos: partida cooperativa). */
    private static List<ServerPlayer> companeros(ServerPlayer p, double radio) {
        return p.level().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(radio),
                x -> x != p && x.isAlive() && !x.isSpectator() && (p.getTeam() == null ? x.getTeam() == null : p.isAlliedTo(x)));
    }

    private static boolean conEscudo(ServerPlayer p) {
        return Plat.itemId(p.getOffhandItem().getItem()).equals("minecraft:shield") || Plat.itemId(p.getMainHandItem().getItem()).equals("minecraft:shield");
    }

    /**
     * Cura medio corazón cada {@code cada} segundos y enseña el icono de regeneración. (El efecto de regeneración solo, renovado
     * cada segundo, nunca llega a curar: cura cuando a su cuenta le falta un múltiplo de 50 ticks, y renovándolo no pasa por ahí.)
     */
    private static void sanar(ServerPlayer p, Estado e, int cada) {
        efecto(p, "regeneration", 0);
        if (e.mas("sana", 1) >= cada) {
            e.poner("sana", 0);
            if (p.getHealth() < p.getMaxHealth()) {
                p.heal(1F);
            }
        }
    }

    /** Le quita un efecto por su id (con el comando: igual en todas las versiones). */
    private static void limpiar(ServerPlayer p, String efecto) {
        var s = Plat.server(p);
        if (s != null) {
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "effect clear " + p.getStringUUID() + " minecraft:" + efecto);
        }
    }

    /** ¿Es alguien con quien pelea? Un monstruo, algo que lo persigue o con quien acaba de cambiar golpes (para las auras). */
    private static boolean hostil(ServerPlayer p, LivingEntity x) {
        return x instanceof net.minecraft.world.entity.monster.Enemy || x instanceof Mob m && m.getTarget() == p || p.getLastHurtByMob() == x
                || x.getLastHurtByMob() == p;
    }

    // ------------------------------------------------------------------ Ferrox (máquinas)

    /** Cuerpo de máquina: 12 corazones y, con favor, pica más rápido. Pero gasta más: el hambre le baja más rápido. */
    private static void ferrox(ServerPlayer p, int nivel, Estado e) {
        if (nivel >= 2) {
            efecto(p, "haste", nivel - 2);
        }
        if (!p.isCreative()) {
            p.causeFoodExhaustion(0.08F);
        }
        if (nivel >= 2) {
            Vec3 atras = Combate.adelante(p.getYRot()).scale(-0.35);
            Combate.particulas(p.level(), "smoke", p.position().add(atras.x, 1.95, atras.z), 2, 0.3, 0.1, 0.3, 0.01);
        }
        int taller = Pactos.subio(p, e, Stats.INTERACT_WITH_ANVIL) + Pactos.subio(p, e, Stats.INTERACT_WITH_FURNACE)
                + Pactos.subio(p, e, Stats.INTERACT_WITH_BLAST_FURNACE) + Pactos.subio(p, e, Stats.INTERACT_WITH_SMITHING_TABLE)
                + Pactos.subio(p, e, Stats.INTERACT_WITH_GRINDSTONE);
        Pactos.gota(p, e, Math.min(3, taller) * 0.3F);
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * 0.4F);
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** El gancho: el brazo mecánico se clava donde mira y lo jala hasta ahí. Si engancha a alguien, lo golpea y lo frena. */
    private static boolean gancho(ServerPlayer p, int nivel) {
        double dist = 16 + nivel * 6;
        LivingEntity t = mirado(p, dist);
        Vec3 destino;
        if (t != null) {
            destino = t.position().add(0, t.getBbHeight() * 0.5, 0);
        } else {
            HitResult h = p.pick(dist, 1F, false);
            if (h.getType() == HitResult.Type.MISS) {
                Plat.msg(p, net.minecraft.network.chat.Component.translatable("divine_pacts.sin_agarre"), true);
                return false;
            }
            destino = h.getLocation();
        }
        Vec3 d = destino.subtract(p.position());
        double largo = Math.max(0.1, d.length()), f = Math.min(3.2, 0.9 + largo * 0.13);
        Vec3 n = d.scale(1 / largo);
        Plat.push(p, n.x * f, n.y * f * 0.8 + 0.35, n.z * f);
        p.resetFallDistance();
        Plat.efecto(p, "minecraft:slow_falling", 60, 0);
        if (t != null) {
            golpe(p, t, 3F + nivel);
            Plat.efecto(t, "minecraft:slowness", 50, 3);
        }
        for (int i = 1; i <= 12; i++) {
            Combate.particulas(p.level(), "crit", p.getEyePosition().add(d.scale(i / 12.0)), 2, 0.05, 0.05, 0.05, 0);
        }
        Combate.particulas(p.level(), "electric_spark", destino, 16, 0.3, 0.3, 0.3, 0.2);
        Combate.sonido(p.level(), p.position(), "minecraft:block.piston.extend", 1.2F, 1.3F);
        Combate.sonido(p.level(), destino, "minecraft:block.chain.place", 1.6F, 0.7F);
        return true;
    }

    // ------------------------------------------------------------------ Mirelle (espejos)

    /** Los dobles que hay en el mundo y cuándo se rompen (hora del mundo). */
    private static final java.util.Map<net.minecraft.world.entity.Entity, Long> DOBLES = new java.util.HashMap<>();
    private static final String DOBLE = "dp_doble";
    private static final String[] PESADA = {"diamond", "netherite"};

    /** Cada segundo: rompe los dobles a los que se les acabó el tiempo. */
    static void limpieza() {
        DOBLES.entrySet().removeIf(x -> {
            net.minecraft.world.entity.Entity d = x.getKey();
            if (d.isRemoved() || !d.isAlive()) {
                return true;
            }
            if (d.level().getGameTime() >= x.getValue()) {
                Combate.particulas(d.level(), "enchanted_hit", d.position().add(0, 1, 0), 30, 0.3, 0.8, 0.3, 0.2);
                Combate.sonido(d.level(), d.position(), "minecraft:block.glass.break", 1F, 1.4F);
                d.discard();
                return true;
            }
            return false;
        });
    }

    /**
     * El reflejo: devuelve a quien la golpea parte del daño (30, 40 o 50 %). No aguanta la armadura pesada: con una pieza de diamante o
     * netherita va lenta.
     */
    private static void mirelle(ServerPlayer p, int nivel, Estado e) {
        int recibido = Pactos.subio(p, e, Stats.DAMAGE_TAKEN);
        LivingEntity quien = p.getLastHurtByMob();
        if (recibido > 0 && quien != null && quien.isAlive() && quien.distanceToSqr(p) < 144 && Combate.blanco(p, quien)) {
            golpe(p, quien, Math.min(8F, recibido / 10F * (0.2F + nivel * 0.1F)));
            Combate.particulas(p.level(), "enchanted_hit", quien.position().add(0, 1, 0), 12, 0.3, 0.5, 0.3, 0.2);
            Combate.sonido(p.level(), p.position(), "minecraft:block.amethyst_block.hit", 1F, 1.6F);
            Pactos.gota(p, e, 0.2F);
        }
        boolean pesada = false;
        for (net.minecraft.world.entity.EquipmentSlot pieza : new net.minecraft.world.entity.EquipmentSlot[] {net.minecraft.world.entity.EquipmentSlot.HEAD,
                net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET}) {
            String id = Plat.itemId(p.getItemBySlot(pieza).getItem());
            for (String m : PESADA) {
                pesada |= id.contains(m);
            }
        }
        if (pesada) {
            efecto(p, "slowness", 0);
        }
        if (nivel >= 2) {
            Combate.particulas(p.level(), "wax_off", p.position().add(0, 1.2, 0), 2, 0.5, 0.6, 0.5, 1);
        }
        // dobles que quedaron de antes (se cerró el mundo con uno puesto): fuera, una vez al empezar (con el comando: las etiquetas
        // de las entidades cambiaron de nombre entre versiones)
        var s = Plat.server(p);
        if (e.ver("limpio") == 0 && s != null) {
            e.poner("limpio", 1);
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "execute as " + p.getStringUUID()
                    + " at @s run kill @e[type=minecraft:armor_stand,tag=" + DOBLE + ",distance=..48]");
        }
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * 0.4F);
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** El doble: deja un doble suyo donde está (los monstruos que la seguían van por él) y se vuelve invisible y veloz unos segundos. */
    private static boolean doble(ServerPlayer p, int nivel) {
        var s = Plat.server(p);
        if (s == null) {
            return false;
        }
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "execute as " + p.getStringUUID()
                + " at @s run summon minecraft:armor_stand ~ ~ ~ {ShowArms:1b,NoBasePlate:1b,Invulnerable:1b,Tags:[\"" + DOBLE + "\"],Rotation:[" + p.getYRot() + "f,0f]}");
        LivingEntity doble = null;
        // el recién puesto: el soporte de armadura que acaba de nacer junto a ella
        for (LivingEntity x : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(2),
                x -> x.tickCount < 2 && net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath().equals("armor_stand"))) {
            if (!DOBLES.containsKey(x)) {
                doble = x;
                x.setCustomName(p.getName());
                x.setCustomNameVisible(true);
                DOBLES.put(x, p.level().getGameTime() + 140 + nivel * 40);
            }
        }
        int ticks = 80 + nivel * 40;
        Plat.efecto(p, "minecraft:invisibility", ticks, 0);
        Plat.efecto(p, "minecraft:speed", ticks, 0);
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), x -> x.getTarget() == p)) {
            m.setTarget(doble);
        }
        Combate.particulas(p.level(), "enchanted_hit", p.position().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.3);
        Combate.particulas(p.level(), "end_rod", p.position().add(0, 1, 0), 14, 0.3, 0.7, 0.3, 0.05);
        Combate.sonido(p.level(), p.position(), "minecraft:block.glass.break", 0.8F, 1.7F);
        Combate.sonido(p.level(), p.position(), "minecraft:entity.illusioner.mirror_move", 1F, 1.3F);
        Pactos.favor(p, 0.5F);
        return true;
    }

    // ------------------------------------------------------------------ Sangrel (sangre)

    /**
     * Se cura al hacer daño (15, 20 o 25 % de lo que pega). A cambio su cuerpo no se cura solo: la comida le quita el hambre pero no le
     * devuelve vida (el hambre nunca pasa de 8 muslos y medio, justo debajo de lo que hace falta para curarse).
     */
    private static void sangrel(ServerPlayer p, int nivel, Estado e) {
        int dano = Pactos.subio(p, e, Stats.DAMAGE_DEALT);
        if (dano > 0 && p.getHealth() < p.getMaxHealth()) {
            p.heal(Math.min(4F, dano / 10F * (0.1F + nivel * 0.05F)));
            Combate.particulas(p.level(), "heart", p.position().add(0, 1.9, 0), 1, 0.2, 0.1, 0.2, 0);
        }
        var comida = p.getFoodData();
        if (comida.getFoodLevel() > 17) {
            comida.setFoodLevel(17);
        }
        if (nivel >= 3 && p.getHealth() < p.getMaxHealth() * 0.4F) {
            efecto(p, "speed", 0);
        }
        if (nivel >= 2) {
            Combate.particulas(p.level(), "crimson_spore", p.position().add(0, 1.2, 0), 2, 0.5, 0.6, 0.5, 0);
        }
        Pactos.gota(p, e, dano / 800F + Pactos.subio(p, e, Stats.MOB_KILLS) * 0.5F);
        Pactos.favor(p, 5F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** El sacrificio: da 3 corazones de su vida por un golpe enorme a quien mira (a 6 bloques) o, sin nadie en la mira, a los que lo rodean. */
    private static boolean sacrificio(ServerPlayer p, int nivel) {
        if (p.getHealth() <= 8F && !p.isCreative()) {
            Plat.msg(p, net.minecraft.network.chat.Component.translatable("divine_pacts.sin_vida"), true);
            return false;
        }
        if (!p.isCreative()) {
            p.setHealth(p.getHealth() - 6F);
        }
        LivingEntity t = mirado(p, 6);
        List<LivingEntity> todos = new ArrayList<>();
        if (t != null) {
            todos.add(t);
        } else {
            todos.addAll(cerca(p, p.position(), 3.5));
        }
        for (LivingEntity x : todos) {
            golpe(p, x, t != null ? 9F + nivel * 3F : 5F + nivel * 2F);
            Plat.efecto(x, "minecraft:wither", 80, 0);
            Combate.particulas(p.level(), "damage_indicator", x.position().add(0, 1, 0), 16, 0.3, 0.5, 0.3, 0.3);
            Combate.particulas(p.level(), "falling_lava", x.position().add(0, 1.4, 0), 20, 0.4, 0.5, 0.4, 0);
        }
        Plat.efecto(p, "minecraft:strength", 100, 0);
        Combate.particulas(p.level(), "crimson_spore", p.position().add(0, 1, 0), 60, 1.2, 0.8, 1.2, 0.02);
        Combate.sonido(p.level(), p.position(), "minecraft:entity.player.attack.crit", 1.2F, 0.6F);
        Combate.sonido(p.level(), p.position(), "minecraft:entity.wither.hurt", 0.6F, 0.6F);
        Fx.shakeNear(p, 8, 0.4F, 8);
        return true;
    }

    // ------------------------------------------------------------------ Nulo (vacío)

    /**
     * Hijo del vacío: los endermen no lo persiguen y, si cae al vacío, el vacío lo devuelve al último suelo que pisó. Con favor las
     * caídas largas no lo lastiman. El agua lo quema (dentro del agua pierde vida) y la lluvia lo debilita.
     */
    private static void nulo(ServerPlayer p, int nivel, Estado e) {
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), x -> x.getTarget() == p)) {
            if (net.minecraft.world.entity.EntityType.getKey(m.getType()).getPath().equals("enderman")) {
                m.setTarget(null);
            }
        }
        int mundo = p.level().dimension().hashCode();
        if (p.onGround() && !p.isInWater()) {
            e.poner("sx", (int) Math.floor(p.getX() * 10));
            e.poner("sy", (int) Math.ceil(p.getY() * 10));
            e.poner("sz", (int) Math.floor(p.getZ() * 10));
            e.poner("smundo", mundo);
            e.poner("suelo", 1);
        } else if (p.getY() < Plat.minY(p.level()) - 6 && e.ver("suelo") == 1 && e.ver("smundo") == mundo) {
            var s = Plat.server(p);
            if (s != null) {
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "execute as " + p.getStringUUID()
                        + " at @s run tp @s " + e.ver("sx") / 10.0 + " " + (e.ver("sy") / 10.0 + 0.2) + " " + e.ver("sz") / 10.0);
                p.setDeltaMovement(Vec3.ZERO);
                Plat.push(p, 0, 0, 0);
                p.resetFallDistance();
                Plat.efecto(p, "minecraft:slow_falling", 60, 0);
                Combate.particulas(p.level(), "reverse_portal", p.position().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.05);
                Combate.sonido(p.level(), p.position(), "minecraft:entity.shulker.teleport", 1F, 0.7F);
            }
        }
        if (nivel >= 2 && p.fallDistance > 5F && !p.isFallFlying()) {
            Plat.efecto(p, "minecraft:slow_falling", 30, 0);
        }
        if (nivel >= 2) {
            Combate.particulas(p.level(), "reverse_portal", p.position().add(0, 1.1, 0), 3, 0.4, 0.7, 0.4, 0.01);
        }
        if (p.isInWater()) {
            Plat.hurt(p, Combate.fuente(p.level(), null), 1F);
        } else if (mojado(p)) {
            efecto(p, "weakness", 0);
        }
        Pactos.favor(p, -2F * Pactos.mato(p, e, Plat.tipo("minecraft:enderman")));
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * (p.level().dimension() == Level.END ? 1F : 0.4F));
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** El paso del vacío: aparece donde mira (18, 24 o 30 bloques). Como avatar, golpea y ciega a los que estén donde llega. */
    private static boolean paso(ServerPlayer p, int nivel) {
        var s = Plat.server(p);
        if (s == null) {
            return false;
        }
        double dist = 12 + nivel * 6;
        HitResult h = p.pick(dist, 1F, false);
        Vec3 antes = p.position(), destino;
        if (h instanceof net.minecraft.world.phys.BlockHitResult b && h.getType() == HitResult.Type.BLOCK) {
            net.minecraft.core.BlockPos pos = b.getBlockPos().relative(b.getDirection());
            destino = new Vec3(pos.getX() + 0.5, pos.getY() - (b.getDirection() == net.minecraft.core.Direction.DOWN ? 1 : 0), pos.getZ() + 0.5);
        } else {
            destino = p.getEyePosition().add(p.getLookAngle().scale(dist)).add(0, -1, 0);
        }
        // que quepa: si ahí no hay lugar prueba un bloque más arriba y luego va retrocediendo hacia él
        Vec3 atras = p.getLookAngle().scale(-1);
        boolean cabe = false;
        for (int i = 0; i < 5 && !cabe; i++) {
            for (Vec3 c : new Vec3[] {destino, destino.add(0, 1, 0)}) {
                if (!cabe && p.level().noCollision(p.getBoundingBox().move(c.subtract(p.position())))) {
                    destino = c;
                    cabe = true;
                }
            }
            if (!cabe) {
                destino = destino.add(atras);
            }
        }
        if (!cabe) {
            Plat.msg(p, net.minecraft.network.chat.Component.translatable("divine_pacts.sin_paso"), true);
            return false;
        }
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),
                "execute as " + p.getStringUUID() + " at @s run tp @s " + destino.x + " " + destino.y + " " + destino.z);
        p.resetFallDistance();
        Plat.efecto(p, "minecraft:slow_falling", 60, 0);
        if (nivel >= 3) {
            for (LivingEntity x : cerca(p, destino, 3)) {
                golpe(p, x, 5F);
                Plat.efecto(x, "minecraft:blindness", 60, 0);
            }
        }
        for (Vec3 c : new Vec3[] {antes, destino}) {
            Combate.particulas(p.level(), "reverse_portal", c.add(0, 1, 0), 50, 0.3, 0.8, 0.3, 0.06);
            Combate.particulas(p.level(), "portal", c.add(0, 1, 0), 30, 0.3, 0.8, 0.3, 0.4);
        }
        Combate.sonido(p.level(), antes, "minecraft:entity.shulker.teleport", 1F, 0.6F);
        Combate.sonido(p.level(), destino, "minecraft:entity.shulker.teleport", 1F, 0.9F);
        return true;
    }

    // ------------------------------------------------------------------ Ignar (magma)

    /**
     * Cuerpo de magma: el fuego y la lava no lo queman, y quien lo golpea se prende. Con favor se cura dentro del fuego o la lava y,
     * como avatar, prende a los enemigos que se le pegan. El agua lo apaga: mojado queda débil, lento y sin su calor.
     */
    private static void ignar(ServerPlayer p, int nivel, Estado e) {
        efecto(p, "fire_resistance", 0);
        int vida = Math.round(p.getHealth() * 10), antes = e.ver("vidaAntes");
        e.poner("vidaAntes", vida);
        if (mojado(p)) {
            efecto(p, "weakness", 0);
            efecto(p, "slowness", 0);
            Combate.particulas(p.level(), "smoke", p.position().add(0, 1.2, 0), 3, 0.3, 0.5, 0.3, 0.01);
            Pactos.gota(p, e, -1F / 60F);
        } else {
            LivingEntity quien = p.getLastHurtByMob();
            if (antes - vida > 0 && quien != null && quien.isAlive() && quien.distanceToSqr(p) < 30) {
                quien.setRemainingFireTicks(80 + nivel * 20);
            }
            if (nivel >= 2 && (p.isInLava() || p.isOnFire())) {
                sanar(p, e, 2);
            }
            if (nivel == 2) {
                Combate.particulas(p.level(), "lava", p.position().add(0, 1.0, 0), 1, 0.3, 0.4, 0.3, 0);
            }
            if (nivel >= 3) {
                for (LivingEntity x : cerca(p, p.position(), 2.5)) {
                    if (hostil(p, x)) {
                        x.setRemainingFireTicks(60);
                    }
                }
                Combate.particulas(p.level(), "flame", p.position().add(0, 0.9, 0), 3, 0.4, 0.6, 0.4, 0.01);
            }
        }
        if (p.isInLava()) {
            Pactos.gota(p, e, 1F / 30F);
        }
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * (nether(p) ? 0.8F : 0.5F));
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** La erupción: el suelo estalla a su alrededor; golpea, prende y lanza por los aires a los enemigos cercanos. */
    private static boolean erupcion(ServerPlayer p, int nivel) {
        double radio = 4 + nivel * 0.7;
        for (LivingEntity x : cerca(p, p.position(), radio)) {
            golpe(p, x, 4F + nivel * 1.5F);
            x.setRemainingFireTicks(120);
            Vec3 d = x.position().subtract(p.position());
            Vec3 n = d.lengthSqr() < 0.01 ? Vec3.ZERO : d.normalize();
            Plat.push(x, n.x * 0.5, 0.75, n.z * 0.5);
        }
        Combate.particulas(p.level(), "lava", p.position().add(0, 0.3, 0), 70, radio * 0.5, 0.2, radio * 0.5, 0);
        Combate.particulas(p.level(), "flame", p.position().add(0, 0.6, 0), 90, radio * 0.5, 0.5, radio * 0.5, 0.08);
        Combate.particulas(p.level(), "smoke", p.position().add(0, 1.2, 0), 30, radio * 0.4, 0.8, radio * 0.4, 0.03);
        Combate.anillo(p.level(), "flame", p.position(), radio, 40);
        Combate.sonido(p.level(), p.position(), "minecraft:entity.generic.explode", 1F, 0.7F);
        Combate.sonido(p.level(), p.position(), "minecraft:block.lava.pop", 2F, 0.6F);
        Combate.sonido(p.level(), p.position(), "minecraft:item.firecharge.use", 1.4F, 0.6F);
        Fx.shakeNear(p, radio + 3, 0.6F, 14);
        return true;
    }

    // ------------------------------------------------------------------ Morvek (hongos)

    /** En la oscuridad se cura y el veneno no le hace nada; a plena luz (el sol o pegado a una antorcha) le da hambre. */
    private static void morvek(ServerPlayer p, int nivel, Estado e) {
        int luz = p.level().getMaxLocalRawBrightness(p.blockPosition());
        limpiar(p, "poison");
        if (luz <= 7) {
            sanar(p, e, nivel >= 3 ? 2 : 3);
            if (nivel >= 2) {
                Plat.efecto(p, "minecraft:night_vision", LARGO, 0);
            }
            Pactos.gota(p, e, 1F / 60F);
        } else if (luz >= 13) {
            efecto(p, "hunger", 0);
        }
        if (nivel >= 3) {
            // las esporas que lo rodean envenenan a quien se le pega
            for (LivingEntity x : cerca(p, p.position(), 3)) {
                if (hostil(p, x)) {
                    Plat.efecto(x, "minecraft:poison", 60, 0);
                }
            }
            Combate.particulas(p.level(), "spore_blossom_air", p.position().add(0, 1.2, 0), 3, 1.2, 0.8, 1.2, 0);
        }
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * (luz <= 7 ? 0.8F : 0.4F));
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** Las esporas: una nube que envenena, marea y frena a los enemigos que lo rodean. */
    private static boolean esporas(ServerPlayer p, int nivel) {
        double radio = 4 + nivel * 0.5;
        for (LivingEntity x : cerca(p, p.position(), radio)) {
            golpe(p, x, 2F + nivel);
            Plat.efecto(x, "minecraft:poison", 100 + nivel * 40, 1);
            Plat.efecto(x, "minecraft:nausea", 140, 0);
            Plat.efecto(x, "minecraft:slowness", 80, 0);
        }
        Vec3 c = p.position().add(0, 1, 0);
        Combate.particulas(p.level(), "spore_blossom_air", c, 120, radio * 0.5, 0.9, radio * 0.5, 0.01);
        Combate.particulas(p.level(), "mycelium", c, 80, radio * 0.5, 0.9, radio * 0.5, 0.01);
        Combate.particulas(p.level(), "sneeze", c, 40, radio * 0.4, 0.6, radio * 0.4, 0.04);
        Combate.sonido(p.level(), p.position(), "minecraft:entity.puffer_fish.blow_up", 1.2F, 0.6F);
        Combate.sonido(p.level(), p.position(), "minecraft:block.fungus.break", 1.4F, 0.7F);
        return true;
    }

    // ------------------------------------------------------------------ Zumbra (enjambre)

    private static final String[] BICHOS = {"spider", "cave_spider", "bee", "silverfish", "endermite"};

    /**
     * El enjambre que la rodea pica cada 2 segundos a los enemigos cercanos, y arañas, abejas y demás bichos no la atacan. Bajo la
     * lluvia, en el agua o en llamas el enjambre se dispersa: no pica y ella queda débil.
     */
    private static void zumbra(ServerPlayer p, int nivel, Estado e) {
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16), x -> x.getTarget() == p)) {
            String id = net.minecraft.world.entity.EntityType.getKey(m.getType()).getPath();
            for (String b : BICHOS) {
                if (b.equals(id)) {
                    m.setTarget(null);
                }
            }
        }
        if (mojado(p) || p.isOnFire()) {
            efecto(p, "weakness", 0);
        } else {
            Combate.particulas(p.level(), "falling_honey", p.position().add(0, 1.3, 0), 2, 0.7, 0.5, 0.7, 0);
            if (e.mas("pica", 1) >= 2) {
                e.poner("pica", 0);
                for (LivingEntity x : cerca(p, p.position(), 2.5 + nivel * 0.5)) {
                    if (hostil(p, x)) {
                        golpe(p, x, nivel >= 3 ? 2F : 1F);
                        if (nivel >= 2) {
                            Plat.efecto(x, "minecraft:slowness", 40, 0);
                        }
                        Combate.particulas(p.level(), "crit", x.position().add(0, 1, 0), 4, 0.3, 0.4, 0.3, 0.1);
                    }
                }
            }
        }
        Pactos.favor(p, -3F * Pactos.mato(p, e, Plat.tipo("minecraft:bee")));
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * 0.5F);
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** El enjambre: lo lanza contra quien mira (y los que estén junto a él); sin nadie en la mira, estalla a su alrededor. */
    private static boolean enjambre(ServerPlayer p, int nivel) {
        LivingEntity t = mirado(p, 14 + nivel * 2);
        Vec3 centro = t != null ? t.position() : p.position();
        List<LivingEntity> todos = new ArrayList<>(cerca(p, centro, t != null ? 3.5 : 5));
        if (t != null && !todos.contains(t)) {
            todos.add(t);
        }
        for (LivingEntity x : todos) {
            golpe(p, x, 3F + nivel);
            Plat.efecto(x, "minecraft:poison", 100 + nivel * 40, 1);
            Plat.efecto(x, "minecraft:blindness", 60, 0);
            Plat.efecto(x, "minecraft:slowness", 80, 1);
            Combate.particulas(p.level(), "crit", x.position().add(0, 1, 0), 20, 0.4, 0.7, 0.4, 0.3);
        }
        Vec3 desde = p.getEyePosition(), paso = centro.add(0, 1, 0).subtract(desde);
        for (int i = 1; i <= 8 && t != null; i++) {
            Combate.particulas(p.level(), "wax_on", desde.add(paso.scale(i / 8.0)), 6, 0.25, 0.25, 0.25, 2);
        }
        Combate.particulas(p.level(), "wax_on", centro.add(0, 1, 0), 50, 1.4, 0.9, 1.4, 4);
        Combate.sonido(p.level(), centro, "minecraft:entity.bee.loop_aggressive", 1.6F, 1.3F);
        Combate.sonido(p.level(), p.position(), "minecraft:entity.bee.sting", 1.2F, 0.8F);
        return true;
    }

    // ------------------------------------------------------------------ Oor (abismo)

    /**
     * Cuanto más hondo, más fuerte: la hondura va de 0 en la superficie (y 63) a 1 en lo más hondo (y -37); fuera del mundo normal
     * cuenta como media. La luz del día lo debilita.
     */
    private static void oor(ServerPlayer p, int nivel, Estado e) {
        float hondo = superficie(p) ? Math.max(0F, Math.min(1F, (63F - (float) p.getY()) / 100F)) : 0.5F;
        e.medidor = hondo;
        efecto(p, "water_breathing", 0);
        if (hondo > 0.12F) {
            Plat.efecto(p, "minecraft:night_vision", LARGO, 0);
        }
        if (hondo >= 0.3F) {
            efecto(p, "resistance", 0);
        }
        if (hondo >= 0.6F && nivel >= 2) {
            efecto(p, "strength", 0);
        }
        if (hondo >= 0.6F && nivel >= 3) {
            efecto(p, "haste", 1);
        }
        boolean sol = deDia(p) && bajoCielo(p) && !p.isUnderWater();
        if (sol) {
            efecto(p, "weakness", 0);
            Pactos.gota(p, e, -1F / 90F);
        }
        if (hondo >= 0.6F) {
            Pactos.gota(p, e, 1F / 40F);
        }
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * (hondo >= 0.3F ? 1F : 0.3F));
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** Los tentáculos: jalan hacia él a quien mira (como avatar, también a los que estén junto) y lo dejan lento y a oscuras. */
    private static boolean tentaculos(ServerPlayer p, int nivel) {
        LivingEntity t = mirado(p, 12 + nivel * 4);
        if (t == null) {
            Plat.msg(p, net.minecraft.network.chat.Component.translatable("divine_pacts.sin_blanco"), true);
            return false;
        }
        List<LivingEntity> todos = new ArrayList<>();
        todos.add(t);
        if (nivel >= 3) {
            for (LivingEntity x : cerca(p, t.position(), 4)) {
                if (x != t) {
                    todos.add(x);
                }
            }
        }
        for (LivingEntity x : todos) {
            Vec3 d = p.position().subtract(x.position());
            double dist = d.length(), f = Math.min(2.6, 0.5 + dist * 0.17);
            Vec3 n = dist < 0.1 ? Vec3.ZERO : d.scale(1 / dist);
            golpe(p, x, 3F + nivel);
            Plat.push(x, n.x * f, 0.3 + Math.max(0, n.y) * f, n.z * f);
            Plat.efecto(x, "minecraft:slowness", 60 + nivel * 20, 2);
            Plat.efecto(x, "minecraft:darkness", 100, 0);
            for (int i = 0; i <= 10; i++) {
                Combate.particulas(p.level(), "squid_ink", x.position().add(0, 1, 0).add(d.scale(i / 10.0)), 3, 0.15, 0.15, 0.15, 0.01);
            }
            Combate.particulas(p.level(), "glow_squid_ink", x.position().add(0, 1, 0), 14, 0.4, 0.6, 0.4, 0.03);
        }
        Combate.sonido(p.level(), p.position(), "minecraft:entity.squid.squirt", 1.4F, 0.6F);
        Combate.sonido(p.level(), t.position(), "minecraft:entity.warden.tendril_clicks", 2F, 0.8F);
        return true;
    }

    // ------------------------------------------------------------------ Resonna (eco)

    /**
     * El eco: al agacharse oye a todo ser cercano (lo ve a través de las paredes); como avatar lo oye siempre, a media distancia. Hace
     * ruido: cada tanto, un par de monstruos cercanos la encuentran aunque no la vean.
     */
    private static void resonna(ServerPlayer p, int nivel, Estado e) {
        double radio = p.isShiftKeyDown() ? 10 + nivel * 4 : nivel >= 3 ? 9 : 0;
        if (radio > 0) {
            for (LivingEntity x : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radio), x -> x != p && x.isAlive())) {
                Plat.efecto(x, "minecraft:glowing", 50, 0);
            }
        }
        if (!p.isCreative() && !p.isSpectator() && e.mas("ruido", 1) >= 6) {
            e.poner("ruido", 0);
            int n = 0;
            for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(20), x -> x.isAlive() && x.getTarget() == null
                    && x instanceof net.minecraft.world.entity.monster.Enemy && !(x instanceof net.minecraft.world.entity.NeutralMob))) {
                m.setTarget(p);
                if (++n >= 2) {
                    break;
                }
            }
        }
        int musica = Pactos.subio(p, e, Stats.PLAY_NOTEBLOCK) + Pactos.subio(p, e, Stats.TUNE_NOTEBLOCK) + 3 * Pactos.subio(p, e, Stats.PLAY_RECORD)
                + Pactos.subio(p, e, Stats.BELL_RING);
        Pactos.gota(p, e, Math.min(4, musica) * 0.5F);
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * 0.5F);
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** El alarido: un grito que golpea, aturde y aleja a los enemigos, y rompe el cristal cercano (si el jugador puede construir ahí). */
    private static boolean alarido(ServerPlayer p, int nivel) {
        double radio = 5 + nivel;
        for (LivingEntity x : cerca(p, p.position(), radio)) {
            golpe(p, x, 4F + nivel);
            Combate.empujarDesde(x, p.position(), 1.5, 0.45);
            Plat.efecto(x, "minecraft:slowness", 60, 3);
            Plat.efecto(x, "minecraft:weakness", 100, 0);
            Plat.efecto(x, "minecraft:nausea", 120, 0);
        }
        if (p.mayBuild()) {
            List<net.minecraft.core.BlockPos> vidrios = new ArrayList<>();
            for (net.minecraft.core.BlockPos b : net.minecraft.core.BlockPos.betweenClosed(p.blockPosition().offset(-3, -1, -3), p.blockPosition().offset(3, 3, 3))) {
                if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(p.level().getBlockState(b).getBlock()).getPath().contains("glass")) {
                    vidrios.add(b.immutable());
                }
            }
            for (net.minecraft.core.BlockPos b : vidrios) {
                p.level().destroyBlock(b, false);
            }
        }
        Vec3 mira = p.getLookAngle();
        for (int i = 1; i <= 3; i++) {
            Combate.particulas(p.level(), "sonic_boom", p.getEyePosition().add(mira.scale(i * 1.6)), 1, 0, 0, 0, 0);
        }
        Combate.particulas(p.level(), "note", p.position().add(0, 1.2, 0), 24, radio * 0.45, 0.8, radio * 0.45, 1);
        Combate.sonido(p.level(), p.position(), "minecraft:entity.warden.sonic_boom", 1.2F, 1.2F);
        Combate.sonido(p.level(), p.position(), "minecraft:block.amethyst_block.resonate", 2F, 0.6F);
        Fx.shakeNear(p, radio + 2, 0.5F, 12);
        return true;
    }

    // ------------------------------------------------------------------ Aevum (tiempo)

    /** Un instante del pasado del jugador: dónde estaba y cuánta vida tenía. */
    private record Momento(double x, double y, double z, float vida, Object mundo) {
    }

    private static final java.util.Map<java.util.UUID, java.util.ArrayDeque<Momento>> PASADO = new java.util.HashMap<>();

    /**
     * El tiempo corre a su favor: el hambre le baja más lento y, con favor, pica más rápido y corre. Pero los golpes fuertes (2
     * corazones o más en un segundo) le traban el tiempo y queda lento. Guarda sus últimos segundos para el Retorno.
     */
    private static void aevum(ServerPlayer p, int nivel, Estado e) {
        java.util.ArrayDeque<Momento> cola = PASADO.computeIfAbsent(p.getUUID(), k -> new java.util.ArrayDeque<>());
        cola.addLast(new Momento(p.getX(), p.getY(), p.getZ(), p.getHealth(), p.level().dimension()));
        while (cola.size() > 8) {
            cola.removeFirst();
        }
        if (e.mas("ayuno", 1) >= 32 - nivel * 6) {
            e.poner("ayuno", 0);
            var comida = p.getFoodData();
            if (comida.getFoodLevel() < 20) {
                comida.setFoodLevel(comida.getFoodLevel() + 1);
            }
        }
        if (nivel >= 2) {
            efecto(p, "haste", 0);
        }
        if (nivel >= 3) {
            efecto(p, "speed", 0);
        }
        int vida = Math.round(p.getHealth() * 10), antes = e.ver("vidaAntes");
        if (antes - vida >= 40) {
            Plat.efecto(p, "minecraft:slowness", 60, 1);
            Combate.particulas(p.level(), "reverse_portal", p.position().add(0, 1, 0), 20, 0.4, 0.7, 0.4, 0.02);
        }
        e.poner("vidaAntes", vida);
        Pactos.gota(p, e, 1F / 90F);
        Pactos.favor(p, 3F * Pactos.subio(p, e, Stats.SLEEP_IN_BED));
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * 0.3F);
        Pactos.favor(p, 3F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** El retorno: vuelve a donde estaba hace 5 segundos (6 y 7 con favor) y, si entonces tenía más vida, la recupera. */
    private static boolean retorno(ServerPlayer p, int nivel) {
        java.util.ArrayDeque<Momento> cola = PASADO.get(p.getUUID());
        var s = Plat.server(p);
        if (cola == null || cola.size() < 3 || s == null) {
            Plat.msg(p, net.minecraft.network.chat.Component.translatable("divine_pacts.sin_pasado"), true);
            return false;
        }
        Momento m = null;
        int saltar = Math.max(0, cola.size() - (4 + nivel));
        for (Momento x : cola) {
            if (saltar-- <= 0) {
                m = x;
                break;
            }
        }
        if (m == null || m.mundo() != p.level().dimension()) {
            Plat.msg(p, net.minecraft.network.chat.Component.translatable("divine_pacts.sin_pasado"), true);
            return false;
        }
        Vec3 antes = p.position(), alla = new Vec3(m.x(), m.y(), m.z());
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),
                "execute as " + p.getStringUUID() + " at @s run tp @s " + m.x() + " " + m.y() + " " + m.z());
        if (m.vida() > p.getHealth()) {
            p.setHealth(Math.min(p.getMaxHealth(), m.vida()));
        }
        p.clearFire();
        p.resetFallDistance();
        cola.clear();
        for (Vec3 c : new Vec3[] {antes, alla}) {
            Combate.particulas(p.level(), "reverse_portal", c.add(0, 1, 0), 50, 0.3, 0.8, 0.3, 0.05);
            Combate.particulas(p.level(), "end_rod", c.add(0, 1, 0), 12, 0.3, 0.8, 0.3, 0.02);
        }
        Combate.sonido(p.level(), alla, "minecraft:block.bell.resonate", 1.2F, 1.6F);
        Combate.sonido(p.level(), alla, "minecraft:block.respawn_anchor.deplete", 1F, 1.4F);
        return true;
    }

    // ------------------------------------------------------------------ Atenea (estrategia)

    /** Con escudo aguanta más y, con favor, protege a sus compañeros y aprende más de cada pelea. Sin escudo pega menos. */
    private static void atenea(ServerPlayer p, int nivel, Estado e) {
        boolean escudo = conEscudo(p);
        int bajas = Pactos.subio(p, e, Stats.MOB_KILLS);
        if (escudo) {
            efecto(p, "resistance", 0);
            if (nivel >= 3) {
                for (ServerPlayer c : companeros(p, 8)) {
                    Plat.efecto(c, "minecraft:resistance", CORTO, 0);
                }
            }
            Pactos.gota(p, e, bajas * 0.6F);
        } else {
            efecto(p, "weakness", 0);
        }
        if (nivel >= 2 && bajas > 0) {
            p.giveExperiencePoints(bajas * 3);
        }
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.DAMAGE_BLOCKED_BY_SHIELD) / 300F);
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** La égida: una barrera para ella y sus compañeros (absorbe golpes y aguantan más) que empuja a los enemigos cercanos. */
    private static boolean egida(ServerPlayer p, int nivel) {
        int ticks = 80 + nivel * 40;
        List<ServerPlayer> todos = new ArrayList<>(companeros(p, 8));
        todos.add(p);
        for (ServerPlayer c : todos) {
            Plat.efecto(c, "minecraft:absorption", ticks, 1);
            Plat.efecto(c, "minecraft:resistance", ticks, 1);
            Combate.particulas(c.level(), "enchanted_hit", c.position().add(0, 1, 0), 30, 0.6, 0.9, 0.6, 0.1);
        }
        for (LivingEntity x : cerca(p, p.position(), 4.5)) {
            Combate.empujarDesde(x, p.position(), 1.2, 0.4);
        }
        Combate.sonido(p.level(), p.position(), "minecraft:item.shield.block", 1.4F, 0.7F);
        Combate.sonido(p.level(), p.position(), "minecraft:block.beacon.power_select", 0.8F, 1.3F);
        return true;
    }

    // ------------------------------------------------------------------ Ares (guerra)

    /** Cuanto más herido, más fuerte. Sin pelea se inquieta: tras 45 segundos sin golpear a nadie le da hambre. */
    private static void ares(ServerPlayer p, int nivel, Estado e) {
        float vida = p.getHealth() / Math.max(1F, p.getMaxHealth());
        if (vida < 0.5F) {
            efecto(p, "strength", vida < 0.25F && nivel >= 2 ? 1 : 0);
            if (nivel >= 3) {
                efecto(p, "speed", 0);
            }
        }
        int dano = Pactos.subio(p, e, Stats.DAMAGE_DEALT);
        int paz = dano > 0 ? 0 : e.mas("paz", 1);
        if (dano > 0) {
            e.poner("paz", 0);
        }
        if (paz > 45) {
            efecto(p, "hunger", 0);
        }
        if (paz > 300) {
            Pactos.gota(p, e, -1F / 60F);
        }
        Pactos.gota(p, e, dano / 1000F + Pactos.subio(p, e, Stats.MOB_KILLS) * 0.6F);
        Pactos.favor(p, 5F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** El grito de guerra: él y sus compañeros pegan más y corren; los enemigos cercanos se acobardan (pegan menos) y quedan a la vista. */
    private static boolean grito(ServerPlayer p, int nivel) {
        int ticks = 120 + nivel * 40;
        List<ServerPlayer> todos = new ArrayList<>(companeros(p, 10));
        todos.add(p);
        for (ServerPlayer c : todos) {
            Plat.efecto(c, "minecraft:strength", ticks, 1);
            Plat.efecto(c, "minecraft:speed", ticks, 0);
        }
        for (LivingEntity x : cerca(p, p.position(), 8)) {
            Plat.efecto(x, "minecraft:weakness", ticks, 0);
            Plat.efecto(x, "minecraft:glowing", ticks, 0);
        }
        Combate.particulas(p.level(), "angry_villager", p.position().add(0, 1.4, 0), 14, 1.2, 0.5, 1.2, 0);
        Combate.sonido(p.level(), p.position(), "minecraft:entity.ravager.roar", 1.2F, 1.1F);
        Combate.sonido(p.level(), p.position(), "minecraft:event.raid.horn", 3F, 1.2F);
        Fx.shakeNear(p, 10, 0.4F, 10);
        return true;
    }

    // ------------------------------------------------------------------ Hermes (velocidad)

    /** El mensajero: corre más y casi no sufre caídas; con favor, más rápido y salta más. Es frágil: tiene 7 corazones. */
    private static void hermes(ServerPlayer p, int nivel, Estado e) {
        efecto(p, "speed", nivel >= 2 ? 1 : 0);
        if (nivel >= 3) {
            efecto(p, "jump_boost", 0);
        }
        if (p.fallDistance > 4F && !p.isFallFlying()) {
            Plat.efecto(p, "minecraft:slow_falling", 30, 0);
        }
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.SPRINT_ONE_CM) / 40000F);
        Pactos.favor(p, Pactos.subio(p, e, Stats.TRADED_WITH_VILLAGER));
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * 0.3F);
        Pactos.favor(p, 3F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** El impulso: sale disparado hacia donde mira. Como avatar, golpea a los que atraviesa. */
    private static boolean impulso(ServerPlayer p, int nivel) {
        Vec3 mira = p.getLookAngle();
        Vec3 plano = new Vec3(mira.x, 0, mira.z);
        plano = plano.lengthSqr() < 0.01 ? Combate.adelante(p.getYRot()) : plano.normalize();
        double f = 1.5 + nivel * 0.3;
        Plat.push(p, plano.x * f, 0.28, plano.z * f);
        p.resetFallDistance();
        Plat.efecto(p, "minecraft:speed", 60, 2);
        if (nivel >= 3) {
            for (LivingEntity x : cerca(p, p.position().add(plano.scale(3.5)), 3.5)) {
                golpe(p, x, 4F);
                Plat.efecto(x, "minecraft:slowness", 40, 1);
            }
        }
        Combate.particulas(p.level(), "cloud", p.position().add(0, 0.3, 0), 18, 0.3, 0.1, 0.3, 0.06);
        Combate.particulas(p.level(), "end_rod", p.position().add(0, 1, 0), 10, 0.3, 0.5, 0.3, 0.03);
        Combate.sonido(p.level(), p.position(), "minecraft:entity.phantom.flap", 1F, 1.3F);
        Combate.sonido(p.level(), p.position(), "minecraft:entity.arrow.shoot", 1F, 1.6F);
        return true;
    }

    // ------------------------------------------------------------------ Loki (engaño)

    /** El embustero: a los monstruos les cuesta seguirlo. Pero el caos también le toca: de vez en cuando le cae un efecto malo. */
    private static void loki(ServerPlayer p, int nivel, Estado e) {
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(18), x -> x.getTarget() == p)) {
            if (m.distanceTo(p) > 5 && m.getLastHurtByMob() != p && p.getRandom().nextFloat() < 0.15F + nivel * 0.07F) {
                m.setTarget(null);
            }
        }
        if (nivel >= 2 && p.isShiftKeyDown()) {
            efecto(p, "speed", 1);
        }
        if (nivel >= 3) {
            efecto(p, "luck", 1);
        }
        if (e.ver("malaEn") == 0) {
            e.poner("malaEn", 70 + p.getRandom().nextInt(70));
        }
        if (e.mas("mala", 1) >= e.ver("malaEn")) {
            e.poner("mala", 0);
            e.poner("malaEn", 0);
            String[] malas = {"nausea", "slowness", "weakness", "blindness", "mining_fatigue"};
            Plat.efecto(p, "minecraft:" + malas[p.getRandom().nextInt(malas.length)], 100, 0);
        }
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * 0.4F);
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
        Pactos.favor(p, Pactos.subio(p, e, Stats.TRADED_WITH_VILLAGER));
    }

    /** El trueque: cambia de lugar con a quien mira (16, 20 o 24 bloques) y lo deja mareado y a ciegas. A Loki le encanta. */
    private static boolean trueque(ServerPlayer p, int nivel) {
        LivingEntity t = mirado(p, 12 + nivel * 4);
        var s = Plat.server(p);
        if (t == null || s == null) {
            Plat.msg(p, net.minecraft.network.chat.Component.translatable("divine_pacts.sin_blanco"), true);
            return false;
        }
        Vec3 a = p.position(), b = t.position();
        var consola = s.createCommandSourceStack().withSuppressedOutput();
        // con comandos: igual en todas las versiones y en cualquier dimensión ("at @s" deja a cada uno en la suya)
        s.getCommands().performPrefixedCommand(consola, "execute as " + p.getStringUUID() + " at @s run tp @s " + b.x + " " + b.y + " " + b.z);
        s.getCommands().performPrefixedCommand(consola, "execute as " + t.getStringUUID() + " at @s run tp @s " + a.x + " " + a.y + " " + a.z);
        Plat.efecto(t, "minecraft:nausea", 140, 0);
        Plat.efecto(t, "minecraft:blindness", 60 + nivel * 20, 0);
        Plat.efecto(t, "minecraft:slowness", 60, 1);
        for (Vec3 c : new Vec3[] {a, b}) {
            Combate.particulas(p.level(), "happy_villager", c.add(0, 1, 0), 24, 0.4, 0.8, 0.4, 0.02);
            Combate.particulas(p.level(), "large_smoke", c.add(0, 1, 0), 12, 0.3, 0.6, 0.3, 0.01);
        }
        Combate.sonido(p.level(), b, "minecraft:entity.enderman.teleport", 1F, 1.4F);
        Combate.sonido(p.level(), a, "minecraft:entity.witch.celebrate", 0.8F, 1.2F);
        Pactos.favor(p, 1F);
        return true;
    }

    // ------------------------------------------------------------------ Hela (los muertos del norte)

    /** Mitad viva, mitad muerta: tiene 8 corazones, pero al borde de la muerte el otro lado la sostiene (cada 2 minutos, menos con favor). */
    private static void hela(ServerPlayer p, int nivel, Estado e) {
        int falta = e.ver("sosten");
        if (falta > 0) {
            e.poner("sosten", falta - 1);
        } else if (p.getHealth() <= 6F) {
            e.poner("sosten", 150 - nivel * 30);
            Plat.efecto(p, "minecraft:regeneration", 120, 1);
            Plat.efecto(p, "minecraft:resistance", 120, 0);
            Combate.particulas(p.level(), "soul", p.position().add(0, 1, 0), 24, 0.4, 0.8, 0.4, 0.03);
            Combate.sonido(p.level(), p.position(), "minecraft:block.soul_sand.break", 1.2F, 0.6F);
        }
        if (nivel >= 2 && !deDia(p)) {
            Plat.efecto(p, "minecraft:night_vision", LARGO, 0);
        }
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * (deDia(p) ? 0.3F : 0.6F));
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** La cosecha: arranca vida a todos los enemigos cercanos y se la queda. */
    private static boolean cosecha(ServerPlayer p, int nivel) {
        List<LivingEntity> todos = cerca(p, p.position(), 4.5 + nivel * 0.5);
        for (LivingEntity x : todos) {
            golpe(p, x, 2F + nivel);
            Plat.efecto(x, "minecraft:wither", 60 + nivel * 20, 0);
            Combate.particulas(p.level(), "soul", x.position().add(0, 1, 0), 10, 0.3, 0.6, 0.3, 0.04);
        }
        p.heal(Math.min(8F, todos.size() * 1.5F));
        Combate.particulas(p.level(), "sculk_soul", p.position().add(0, 0.6, 0), 30, 1.6, 0.4, 1.6, 0.02);
        Combate.sonido(p.level(), p.position(), "minecraft:entity.wither.ambient", 0.6F, 1.4F);
        Combate.sonido(p.level(), p.position(), "minecraft:block.sculk_shrieker.shriek", 0.5F, 1.6F);
        return true;
    }

    // ------------------------------------------------------------------ Zeus (cielo)

    /** Rey del cielo: a cielo abierto se cura solo y, con favor, es más rápido y fuerte. Sin cielo encima se debilita. */
    private static void zeus(ServerPlayer p, int nivel, Estado e) {
        boolean cielo = bajoCielo(p) && superficie(p);
        if (cielo) {
            if (e.mas("cura", 1) >= 6) {
                e.poner("cura", 0);
                p.heal(1F);
            }
            if (nivel >= 2) {
                efecto(p, "speed", 0);
            }
            if (nivel >= 3 || p.level().isThundering()) {
                efecto(p, "strength", 0);
            }
            if (p.level().isThundering()) {
                Pactos.gota(p, e, 1F / 30F);
            }
        } else {
            efecto(p, "weakness", 0);
            if (p.getY() < 40) {
                Pactos.gota(p, e, -1F / 40F);
            }
        }
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * (cielo ? 0.6F : 0.2F));
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** La tormenta: el cielo se cierra un minuto y cae un rayo sobre cada enemigo cercano (hasta 3, 4 o 5). Solo a cielo abierto. */
    private static boolean tormenta(ServerPlayer p, int nivel) {
        if (!bajoCielo(p) || !superficie(p)) {
            Plat.msg(p, net.minecraft.network.chat.Component.translatable("divine_pacts.sin_cielo"), true);
            return false;
        }
        ServerLevel l = (ServerLevel) p.level();
        var s = Plat.server(p);
        if (s != null) {
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "weather thunder 60");
        }
        int n = 0;
        for (LivingEntity e : cerca(p, p.position(), 14)) {
            if (n >= 2 + nivel || !l.canSeeSky(e.blockPosition().above())) {
                continue;
            }
            if (Plat.create(Plat.tipo("minecraft:lightning_bolt"), l) instanceof LightningBolt rayo) {
                rayo.setPos(e.getX(), e.getY(), e.getZ());
                rayo.setVisualOnly(true);
                l.addFreshEntity(rayo);
            }
            golpe(p, e, 5F + nivel * 2F);
            Plat.efecto(e, "minecraft:slowness", 60, 1);
            n++;
        }
        Combate.sonido(l, p.position(), "minecraft:entity.lightning_bolt.thunder", 2F, 0.8F);
        Fx.shake(p, 0.5F, 12);
        return true;
    }

    // ------------------------------------------------------------------ Hades (inframundo)

    /** Señor del inframundo: el fuego no lo quema y en el Nether es más fuerte. En la superficie, de día y a cielo abierto, va lento. */
    private static void hades(ServerPlayer p, int nivel, Estado e) {
        boolean abajo = nether(p);
        efecto(p, "fire_resistance", 0);
        if (abajo) {
            efecto(p, "strength", nivel >= 3 ? 1 : 0);
            if (nivel >= 2) {
                efecto(p, "resistance", 0);
            }
            Pactos.gota(p, e, 1F / 40F);
        } else if (deDia(p) && bajoCielo(p)) {
            efecto(p, "slowness", 0);
            Pactos.gota(p, e, -1F / 90F);
        } else if (nivel >= 2) {
            Plat.efecto(p, "minecraft:night_vision", LARGO, 0);
        }
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * (abajo ? 1F : 0.4F));
        Pactos.favor(p, 5F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** El yelmo de oscuridad: invisible y veloz unos segundos (8, 11 o 14); los monstruos que lo seguían lo pierden. */
    private static boolean yelmo(ServerPlayer p, int nivel) {
        int ticks = 100 + nivel * 60;
        Plat.efecto(p, "minecraft:invisibility", ticks, 0);
        Plat.efecto(p, "minecraft:speed", ticks, 1);
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), x -> x.getTarget() == p)) {
            m.setTarget(null);
        }
        Combate.particulas(p.level(), "large_smoke", p.position().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.02);
        Combate.particulas(p.level(), "soul_fire_flame", p.position().add(0, 0.3, 0), 16, 0.5, 0.2, 0.5, 0.02);
        Combate.sonido(p.level(), p.position(), "minecraft:entity.illusioner.mirror_move", 1F, 0.7F);
        return true;
    }

    // ------------------------------------------------------------------ Odín (sabiduría)

    /** El viajero sabio: caminar le da experiencia; con favor ve en la oscuridad y tiene suerte. Su poder le cuesta vida. */
    private static void odin(ServerPlayer p, int nivel, Estado e) {
        int pasos = e.mas("camino", Pactos.subio(p, e, Stats.WALK_ONE_CM) + Pactos.subio(p, e, Stats.SPRINT_ONE_CM));
        if (pasos >= 10000) {
            e.poner("camino", pasos - 10000);
            p.giveExperiencePoints(2 + nivel * 2);
            Pactos.gota(p, e, 0.5F);
        }
        if (nivel >= 2) {
            Plat.efecto(p, "minecraft:night_vision", LARGO, 0);
        }
        if (nivel >= 3) {
            efecto(p, "luck", 1);
        }
        Pactos.favor(p, 3F * Pactos.subio(p, e, Stats.ENCHANT_ITEM));
        Pactos.favor(p, Pactos.subio(p, e, Stats.TRADED_WITH_VILLAGER));
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * 0.3F);
    }

    /** El ojo de Odín: da 2 corazones de su vida y ve a todos los seres cercanos a través de las paredes (24, 32 o 40 bloques). */
    private static boolean ojo(ServerPlayer p, int nivel) {
        if (p.getHealth() <= 5F && !p.isCreative()) {
            Plat.msg(p, net.minecraft.network.chat.Component.translatable("divine_pacts.sin_vida"), true);
            return false;
        }
        if (!p.isCreative()) {
            p.setHealth(p.getHealth() - 4F);
        }
        double radio = 16 + nivel * 8;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radio), x -> x != p && x.isAlive())) {
            Plat.efecto(e, "minecraft:glowing", 200 + nivel * 60, 0);
            if (Combate.blanco(p, e)) {
                Plat.efecto(e, "minecraft:weakness", 200, 0);
            }
        }
        p.giveExperiencePoints(5);
        Combate.particulas(p.level(), "enchant", p.position().add(0, 1.6, 0), 60, 0.6, 0.6, 0.6, 1.2);
        Combate.sonido(p.level(), p.position(), "minecraft:block.beacon.activate", 1F, 1.4F);
        Combate.sonido(p.level(), p.position(), "minecraft:entity.parrot.ambient", 0.6F, 0.5F);
        return true;
    }

    // ------------------------------------------------------------------ Ra (sol)

    /** Hijo del sol: de día a cielo abierto se cura y, con favor, el fuego no lo quema y pega más. De noche se debilita. */
    private static void ra(ServerPlayer p, int nivel, Estado e) {
        boolean sol = deDia(p) && bajoCielo(p);
        if (sol) {
            sanar(p, e, 3);
            if (nivel >= 3) {
                efecto(p, "strength", 0);
            }
        } else if (superficie(p) && !deDia(p)) {
            efecto(p, "weakness", 0);
        }
        if (nivel >= 2) {
            efecto(p, "fire_resistance", 0);
        }
        int oscuros = 0;
        for (String t : NO_MUERTOS) {
            oscuros += Pactos.mato(p, e, Plat.tipo("minecraft:" + t));
        }
        Pactos.gota(p, e, oscuros + (Pactos.subio(p, e, Stats.MOB_KILLS) - oscuros) * (sol ? 0.5F : 0.2F));
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
        if (superficie(p) && !bajoCielo(p) && p.getY() < 40) {
            Pactos.gota(p, e, -1F / 45F);
        }
    }

    /** El disco solar: una llamarada al frente que quema, golpea y ciega; a los no-muertos les duele el doble. */
    private static boolean disco(ServerPlayer p, int nivel) {
        Vec3 mira = p.getLookAngle();
        double largo = 6 + nivel;
        Level l = p.level();
        for (int i = 1; i <= (int) largo; i++) {
            Vec3 c = p.getEyePosition().add(mira.scale(i));
            Combate.particulas(l, "flame", c, 10, 0.35, 0.35, 0.35, 0.02);
            Combate.particulas(l, "end_rod", c, 3, 0.2, 0.2, 0.2, 0.01);
        }
        Vec3 centro = p.getEyePosition().add(mira.scale(largo / 2));
        for (LivingEntity e : cerca(p, centro, largo / 2 + 1)) {
            Vec3 a = e.position().add(0, e.getBbHeight() / 2, 0).subtract(p.getEyePosition());
            double t = a.dot(mira);
            if (t < 0 || a.subtract(mira.scale(t)).length() > 1.8) {
                continue;
            }
            boolean oscuro = e instanceof Mob m && noMuerto(m);
            golpe(p, e, (3F + nivel * 1.5F) * (oscuro ? 2F : 1F));
            e.setRemainingFireTicks(100 + nivel * 20);
            Plat.efecto(e, "minecraft:blindness", 60, 0);
        }
        Combate.sonido(l, p.position(), "minecraft:entity.blaze.shoot", 1.2F, 0.7F);
        Combate.sonido(l, p.position(), "minecraft:item.firecharge.use", 1F, 1.2F);
        return true;
    }

    // ------------------------------------------------------------------ Nivara (hielo)

    /** Dama del hielo: el frío no la daña y sobre nieve o hielo corre y aguanta más. El calor la derrite: fuego y Nether la debilitan. */
    private static void nivara(ServerPlayer p, int nivel, Estado e) {
        String piso = suelo(p);
        boolean frio = piso.contains("ice") || piso.contains("snow");
        p.setTicksFrozen(0);
        if (frio) {
            efecto(p, "speed", nivel >= 2 ? 1 : 0);
            efecto(p, "resistance", 0);
            Pactos.gota(p, e, 1F / 45F);
        }
        if (nivel >= 3 && p.level().isRaining() && bajoCielo(p)) {
            efecto(p, "strength", 0);
        }
        if (p.isOnFire() || nether(p)) {
            efecto(p, "weakness", 0);
            efecto(p, "slowness", 0);
            if (p.isOnFire() && !p.isCreative()) {
                Plat.hurt(p, p.level().damageSources().magic(), 1F);
            }
            if (nether(p)) {
                Pactos.gota(p, e, -1F / 30F);
            }
        }
        Pactos.gota(p, e, Pactos.subio(p, e, Stats.MOB_KILLS) * 0.5F);
        Pactos.favor(p, 4F * Pactos.subio(p, e, Stats.PLAYER_KILLS));
    }

    /** La ventisca: congela a todos los que tiene cerca (casi no se mueven) y los golpea; apaga el fuego de Nivara. */
    private static boolean ventisca(ServerPlayer p, int nivel) {
        double radio = 4 + nivel;
        Level l = p.level();
        Combate.particulas(l, "snowflake", p.position().add(0, 1, 0), 120, radio * 0.6, 0.8, radio * 0.6, 0.08);
        Combate.particulas(l, "cloud", p.position().add(0, 0.4, 0), 20, radio * 0.5, 0.2, radio * 0.5, 0.02);
        for (LivingEntity e : cerca(p, p.position(), radio)) {
            golpe(p, e, 2F + nivel * 1.5F);
            Plat.efecto(e, "minecraft:slowness", 80 + nivel * 20, 3);
            Plat.efecto(e, "minecraft:mining_fatigue", 100, 1);
            e.setTicksFrozen(300);
            e.clearFire();
        }
        p.clearFire();
        Combate.sonido(l, p.position(), "minecraft:block.glass.break", 1.2F, 0.6F);
        Combate.sonido(l, p.position(), "minecraft:entity.player.hurt_freeze", 1F, 0.7F);
        return true;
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
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
        if (Pactos.dios(p) == FERROX && (id.contains("iron") || id.contains("copper") || id.contains("redstone"))) {
            // a Ferrox le agrada sacar metal y redstone
            Pactos.gota(p, Pactos.estado(p), 0.4F);
        }
        if (Pactos.dios(p) != LITHARA) {
            return;
        }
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
