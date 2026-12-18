package com.spiritlings.espiritu;

import com.axeliscore.combat.Combate;
import com.axeliscore.combat.Estados;
import com.axeliscore.combat.Proyectil;
import com.axeliscore.combat.ProyectilTipo;
import com.axeliscore.fx.Efectos;
import com.axeliscore.fx.Fx;
import com.axeliscore.plat.Plat;
import com.spiritlings.Spiritlings;
import com.spiritlings.registry.ModRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Cómo pelean los espiritines. Cada uno tiene su <b>ataque básico</b> (una mordida o zarpazo de su elemento, cada segundo y algo) y
 * su <b>habilidad</b>, que mejora al subir de nivel:
 * <ul>
 * <li>nivel 1: un proyectil de su elemento (bola de fuego, burbuja, pedrada, ráfaga helada, chispa de luz, orbe sombrío);</li>
 * <li>nivel 10 (al evolucionar): llamarada, chorro de agua, púas de roca, tornado, rayo de luz, drenar;</li>
 * <li>nivel 20 (forma final): meteoro, maremoto, terremoto, huracán, juicio de luz, vacío.</li>
 * </ul>
 * El daño es una parte fija (sube con su nivel y su forma) más un <b>porcentaje de la vida del enemigo</b>, con tope (así sirve igual
 * contra un zombi que contra algo grande, sin acabar a un jefe de un golpe). Cada elemento deja lo suyo: quema, empuja, aturde,
 * congela, marca (recibe más daño) o desangra y cura al espiritín.
 */
public final class Habilidades {
    private static final String M = Spiritlings.MODID;
    /** Los proyectiles de la primera habilidad (uno por elemento) y el meteoro. */
    private static final ProyectilTipo[] ORBE = new ProyectilTipo[Elemento.values().length];
    /** El orbe de la forma final: más grande, salpica alrededor y hace temblar un poco al estallar. */
    private static final ProyectilTipo[] ORBE_GRANDE = new ProyectilTipo[Elemento.values().length];
    private static ProyectilTipo METEORO;
    /** (Pruebas) Cuántos golpes básicos y habilidades se han hecho, y cuántos enemigos han derrotado. */
    public static int basicos, habilidades, derrotados;

    private Habilidades() {
    }

    /** Al arrancar (en el servidor y en el cliente: los proyectiles se ven por su tipo). */
    public static void init() {
        String[][] a = {
                {"flame", "minecraft:entity.blaze.shoot", "minecraft:entity.generic.burn", "flame"},
                {"splash", "minecraft:entity.player.splash", "minecraft:entity.generic.splash", "splash"},
                {"crit", "minecraft:entity.snow_golem.shoot", "minecraft:block.stone.break", "crit"},
                {"snow", "minecraft:entity.phantom.flap", "minecraft:block.glass.break", "snow"},
                {"end_rod", "minecraft:block.amethyst_block.chime", "minecraft:block.amethyst_block.break", "end_rod"},
                {"portal", "minecraft:entity.enderman.teleport", "minecraft:entity.enderman.hurt", "portal"},
        };
        for (Elemento e : Elemento.values()) {
            String[] x = a[e.ordinal()];
            ORBE[e.ordinal()] = ProyectilTipo.registrar(new ProyectilTipo(M, "orbe_" + e.id).orbe(0xFF000000 | e.color, 0.55F).estela(x[0])
                    .persigue(0.12F).vida(60).dano(4).empuje(e == Elemento.AGUA ? 0.9F : 0.35F).alLanzar(x[1]).impacto(x[2], x[3]));
            ORBE_GRANDE[e.ordinal()] = ProyectilTipo.registrar(new ProyectilTipo(M, "orbe_grande_" + e.id).orbe(0xFF000000 | e.color, 0.95F)
                    .estela(x[0]).persigue(0.12F).vida(70).dano(4).area(1.8F).temblor(0.25F).empuje(e == Elemento.AGUA ? 1.1F : 0.6F)
                    .alLanzar(x[1]).impacto(x[2], x[3]));
        }
        METEORO = ProyectilTipo.registrar(new ProyectilTipo(M, "meteoro").orbe(0xFFFF6A1E, 1.6F).estela("flame").persigue(0.2F).vida(80)
                .dano(10).area(3.5F).empuje(0.9F).temblor(0.6F).estado(Estados.QUEMADO, 100, 1)
                .alLanzar("minecraft:entity.blaze.shoot").impacto("minecraft:entity.generic.explode", "explosion"));
    }

    // ------------------------------------------------------------------ qué sabe

    /** Qué habilidad sabe a ese nivel: 1 (desde el 1), 2 (desde el 10) y 3 (en el 20). */
    public static int sabe(int nivel) {
        return nivel >= Espiritus.NIVEL_MAX ? 3 : nivel >= Espiritus.NIVEL_EVO ? 2 : 1;
    }

    /** Clave del nombre de un ataque: 0 el básico, 1..3 sus habilidades. */
    public static String clave(Elemento e, int k) {
        return "spiritlings.ataque." + e.id + "." + k;
    }

    /** Ticks que tarda en volver cada ataque (0 básico, 1..3 habilidades). */
    public static int recarga(int k, int forma) {
        return switch (k) {
            case 0 -> 22 - forma * 3;
            case 1 -> 80;
            case 2 -> 150;
            default -> 300;
        };
    }

    /** (Al subir de nivel) Si aprendió una habilidad nueva, se avisa. */
    static void aprendio(ServerPlayer p, String id, int n0, int n1) {
        int antes = sabe(n0), ahora = sabe(n1);
        if (ahora <= antes) {
            return;
        }
        Elemento e = Espiritus.elementoDe(id);
        Fx.toastAxelis(p, new ItemStack(ModRegistry.FLAUTA.get()), Component.translatable("spiritlings.aprendio", Espiritus.nombre(p, id),
                Component.translatable(clave(e, ahora))), Component.translatable(clave(e, ahora) + ".desc"), e.color);
        Espiritus.logro(p, "habilidad");
    }

    // ------------------------------------------------------------------ daño

    private static float pct(LivingEntity t, float parte, float tope) {
        return Math.min(t.getMaxHealth() * parte, tope);
    }

    /** Daño del básico: crece con el nivel y la forma, más un 3-5 % de la vida del enemigo (hasta 6-12). */
    public static float danoBasico(int nivel, int forma, LivingEntity t) {
        return 2F + nivel * 0.2F + forma * 1.5F + pct(t, 0.03F + forma * 0.01F, 6F + forma * 3F);
    }

    /** Daño de una habilidad: más fuerte la de más nivel, con su porcentaje (8 %, 14 %, 20 %) y su tope. */
    public static float danoHabilidad(int k, int nivel, LivingEntity t) {
        return switch (k) {
            case 1 -> 4F + nivel * 0.3F + pct(t, 0.08F, 8F);
            case 2 -> 7F + nivel * 0.35F + pct(t, 0.14F, 14F);
            default -> 10F + nivel * 0.4F + pct(t, 0.20F, 22F);
        };
    }

    /** ¿A ese le puede pegar? Nunca a su dueño, a otros espiritines, a las mascotas o aldeanos (salvo que sea su blanco). */
    public static boolean puedeDanar(Espiritin a, Entity e, LivingEntity blanco) {
        if (!(e instanceof LivingEntity le) || !le.isAlive() || e == a || e instanceof Espiritin || a.esDueno(e) || a.hasPassenger(e)) {
            return false;
        }
        if (e instanceof net.minecraft.world.entity.decoration.ArmorStand) {
            return false;
        }
        if (e == blanco) {
            return true;
        }
        // (por su tipo: las clases de aldeanos y gólems cambian de lugar entre versiones)
        String tipo = net.minecraft.world.entity.EntityType.getKey(e.getType()).getPath();
        if (e instanceof net.minecraft.world.entity.player.Player || NO_TOCAR.contains(tipo)
                || e instanceof net.minecraft.world.entity.OwnableEntity o && o.getOwner() != null) {
            return false;
        }
        return !(e instanceof net.minecraft.world.entity.animal.Animal) || blanco == null || !(blanco instanceof net.minecraft.world.entity.monster.Enemy);
    }

    /** A quiénes nunca les pega por su cuenta: aldeanos, comerciantes, gólems y el ajolote... */
    private static final java.util.Set<String> NO_TOCAR = java.util.Set.of("villager", "wandering_trader", "iron_golem", "snow_golem", "allay",
            "axolotl", "cat", "parrot", "fox", "frog", "armadillo", "sniffer", "camel");

    private static DamageSource fuente(Espiritin a) {
        return a.level().damageSources().mobAttack(a);
    }

    /** Le pega (con su estado de elemento); si lo derrota, da experiencia y lazo a su dueño. */
    private static void danar(Espiritin a, LivingEntity t, float dano, ServerPlayer d) {
        boolean vivo = t.isAlive();
        // su ataque (el de fuego pega más); el de sombra, a veces, un golpe crítico (×1.5) y siempre roba un poco de vida
        dano *= a.elemento().ataque;
        // como en Pokémon: cada elemento es muy eficaz contra unos mobs y poco contra otros
        float ef = eficacia(a.elemento(), t);
        dano *= ef;
        if (ef != 1F) {
            avisarEficacia(a, t, ef, d);
        }
        if (a.elemento() == Elemento.SOMBRA) {
            if (a.getRandom().nextFloat() < 0.2F) {
                dano *= 1.5F;
                Combate.particulas(a.level(), "crit", t.position().add(0, t.getBbHeight() * 0.7, 0), 12, 0.3, 0.3, 0.3, 0.3);
            }
            a.heal(dano * 0.08F);
        }
        Plat.sinInvulnerable(t);
        Combate.danar(t, fuente(a), dano);
        if (vivo && !t.isAlive() && t != a.objetivo()) {
            // (si era su blanco, lo cuenta él al verlo caer: así también cuentan los que caen por un proyectil)
            derroto(a, t, d);
        }
    }

    /** Derrotó a uno: experiencia (si era un monstruo), lazo y el logro para su dueño. */
    static void derroto(Espiritin a, LivingEntity t, ServerPlayer d) {
        derrotados++;
        if (d != null) {
            if (t instanceof net.minecraft.world.entity.monster.Enemy) {
                net.minecraft.world.entity.ExperienceOrb.award((ServerLevel) a.level(), t.position(), Math.max(1, (int) (t.getMaxHealth() / 4)));
            }
            Espiritus.lazo(d, a.ident(), t instanceof net.minecraft.world.entity.monster.Enemy ? 4 : 1);
            Espiritus.logro(d, "pelea");
        }
    }

    private static void estado(Espiritin a, LivingEntity t, Elemento e, int fuerza, float dano) {
        switch (e) {
            case FUEGO -> Estados.aplicar(t, Estados.QUEMADO, 40 + fuerza * 30, 1, a);
            case AGUA -> Combate.empujarDesde(t, a.position(), 0.5 + fuerza * 0.35, 0.2 + fuerza * 0.1);
            case TIERRA -> Estados.aplicar(t, Estados.ATURDIDO, 12 + fuerza * 12, 1, a);
            case AIRE -> {
                Estados.aplicar(t, Estados.CONGELADO, 30 + fuerza * 20, 1, a);
                Plat.push(t, 0, 0.25 + fuerza * 0.15, 0);
            }
            case LUZ -> {
                Estados.aplicar(t, Estados.MARCADO, 60 + fuerza * 40, 1, a);
                Plat.efecto(t, "minecraft:glowing", 100, 0);
            }
            case SOMBRA -> {
                Estados.aplicar(t, Estados.SANGRADO, 40 + fuerza * 20, 1, a);
                a.heal(dano * (0.15F + fuerza * 0.1F));
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ como en Pokémon: eficacia, anuncios

    /** Lo que suena, según su elemento, cuando su golpe básico conecta. */
    private static final String[] GOLPE = {"minecraft:item.firecharge.use", "minecraft:entity.player.splash.high_speed", "minecraft:block.stone.break",
        "minecraft:item.trident.throw", "minecraft:block.amethyst_block.hit", "minecraft:entity.phantom.bite"};

    private static final java.util.Set<String> BICHOS = java.util.Set.of("spider", "cave_spider", "silverfish", "endermite", "bee"),
            VOLADORES = java.util.Set.of("phantom", "ghast", "vex", "bat", "blaze", "bee", "parrot", "allay", "breeze"),
            HUESOS = java.util.Set.of("skeleton", "stray", "wither_skeleton", "bogged", "creeper", "skeleton_horse"),
            MUERTOS = java.util.Set.of("zombie", "husk", "drowned", "zombie_villager", "skeleton", "stray", "wither_skeleton", "bogged", "phantom",
                    "zombified_piglin", "zoglin", "wither", "skeleton_horse", "zombie_horse"),
            AGUA = java.util.Set.of("drowned", "guardian", "elder_guardian", "squid", "glow_squid"),
            ILLAGERS = java.util.Set.of("pillager", "vindicator", "evoker", "illusioner", "witch", "ravager"),
            PESADOS = java.util.Set.of("iron_golem", "ravager", "warden", "slime", "magma_cube");

    /** Cuánto le pega su elemento a ese mob: 1.5 (muy eficaz), 0.6 (poco eficaz) o 1. */
    public static float eficacia(Elemento e, LivingEntity t) {
        String n = net.minecraft.world.entity.EntityType.getKey(t.getType()).getPath();
        return switch (e) {
            case FUEGO -> BICHOS.contains(n) ? 1.5F : t.fireImmune() ? 0.6F : 1F;
            case AGUA -> t.fireImmune() || n.equals("enderman") ? 1.5F : AGUA.contains(n) ? 0.6F : 1F;
            case TIERRA -> HUESOS.contains(n) ? 1.5F : VOLADORES.contains(n) ? 0.6F : 1F;
            case AIRE -> VOLADORES.contains(n) ? 1.5F : PESADOS.contains(n) ? 0.6F : 1F;
            case LUZ -> MUERTOS.contains(n) ? 1.5F : n.equals("warden") ? 0.6F : 1F;
            case SOMBRA -> ILLAGERS.contains(n) ? 1.5F : MUERTOS.contains(n) ? 0.6F : 1F;
        };
    }

    /** A quién ya le avisó su dueño qué tan eficaz es (para no repetirlo en cada golpe). */
    private static final java.util.Map<Espiritin, Integer> AVISADO = new java.util.WeakHashMap<>();

    private static void avisarEficacia(Espiritin a, LivingEntity t, float ef, ServerPlayer d) {
        ServerLevel l = (ServerLevel) a.level();
        Vec3 c = t.position().add(0, t.getBbHeight() * 0.8, 0);
        if (ef > 1F) {
            // muy eficaz: chispas de golpe crítico y un "¡crack!"
            Combate.particulas(l, "crit", c, 14, 0.35, 0.35, 0.35, 0.35);
            Combate.sonido(l, c, "minecraft:entity.player.attack.crit", 0.8F, 1.1F);
        } else {
            Combate.particulas(l, "smoke", c, 4, 0.2, 0.2, 0.2, 0.01);
        }
        Integer ya = AVISADO.get(a);
        if (d != null && (ya == null || ya != t.getId())) {
            AVISADO.put(a, t.getId());
            Plat.msg(d, Component.translatable(ef > 1F ? "spiritlings.eficaz.mucho" : "spiritlings.eficaz.poco")
                    .withStyle(ef > 1F ? net.minecraft.ChatFormatting.GOLD : net.minecraft.ChatFormatting.GRAY), true);
        }
    }

    /**
     * (Al empezar a cargar una habilidad) Como en Pokémon: a su dueño le sale «¡Brasa usa Llamarada!» del color de su elemento. Para
     * su ataque más fuerte (el 3) además ruge y la tierra tiembla un poquito.
     */
    public static void anunciar(Espiritin a, int k, ServerPlayer d, LivingEntity t) {
        Elemento e = a.elemento();
        if (d != null) {
            net.minecraft.network.chat.MutableComponent txt = Component.translatable("spiritlings.usa", Espiritus.nombre(d, a.ident()),
                    Component.translatable(clave(e, k))).withStyle(s -> s.withColor(e.color & 0xFFFFFF).withBold(k == 3));
            Plat.msg(d, txt, true);
        }
        if (k == 3) {
            ServerLevel l = (ServerLevel) a.level();
            Combate.sonido(l, a.position(), a.forma() == 2 ? "minecraft:entity.ender_dragon.growl" : "minecraft:entity.ravager.roar", 0.5F,
                    1.5F - a.forma() * 0.15F);
            Fx.shakeNear(a, 10, 0.25F, 14);
        }
    }

    /** (Pruebas) Cuántos ataques soltó montado (alientos libres y habilidades contra un blanco). */
    public static int alientos, montadoHabilidades;

    /**
     * Montado, la tecla V: ataca hacia donde mira el jinete. Si apunta a alguien (hasta 48 bloques, sin atravesar paredes) le suelta su
     * mejor habilidad lista (como en la pelea, con su anuncio); si no tiene ninguna lista o no apunta a nadie, escupe su aliento: un
     * orbe de su elemento en línea recta (cada 0.6 s).
     */
    public static void montado(Espiritin a, ServerPlayer p) {
        ServerLevel l = (ServerLevel) a.level();
        Elemento e = a.elemento();
        int nivel = Espiritus.nivel(p, a.ident());
        Vec3 ojo = p.getEyePosition(), mira = p.getLookAngle(), fin = ojo.add(mira.scale(48));
        var bh = l.clip(new net.minecraft.world.level.ClipContext(ojo, fin, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        if (bh.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
            fin = bh.getLocation();
        }
        LivingEntity blanco = null;
        double cerca = Double.MAX_VALUE;
        for (LivingEntity x : l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(ojo, fin).inflate(1.5),
                x -> x != p && puedeDanar(a, x, null))) {
            var c = x.getBoundingBox().inflate(0.7).clip(ojo, fin);
            if (c.isPresent() && c.get().distanceToSqr(ojo) < cerca) {
                cerca = c.get().distanceToSqr(ojo);
                blanco = x;
            }
        }
        Spiritlings.LOGGER.info("SP_MONTADO blanco={} mira={} {} tick={} listo={}", blanco == null ? "-" : blanco.getType(), p.getXRot(), p.getYRot(),
                a.tickCount, a.alientoListo);
        if (blanco != null) {
            for (int k = sabe(nivel); k >= 1; k--) {
                if (a.recargaDe(k) <= 0) {
                    anunciar(a, k, p, blanco);
                    habilidad(a, blanco, k, nivel, p);
                    a.recargar(k);
                    montadoHabilidades++;
                    return;
                }
            }
        }
        if (a.tickCount < a.alientoListo) {
            return;
        }
        a.alientoListo = a.tickCount + 12;
        // el aliento: sale de la boca hacia donde apunta el jinete (al punto que mira, para que se sienta certero)
        Vec3 desde = boca(a).add(0, 0.2, 0);
        Vec3 dir = fin.subtract(desde);
        dir = dir.lengthSqr() < 1e-4 ? mira : dir.normalize();
        float dano = (4F + nivel * 0.3F) * e.ataque;
        a.playAction("lanzar");
        Efectos.lanzar(l, M + ":soltar_" + e.id, desde);
        LivingEntity b = blanco;
        seguir(Proyectil.lanzar(l, orbe(a), a, desde, dir.scale(1.6)).con(dano, x -> puedeDanar(a, x, b)), e, a.forma() == 2 ? 1.5F : 1F);
        alientos++;
    }

    /** Cuánto tarda en cargar la habilidad k (el ataque más fuerte se carga más y se nota). */
    public static int carga(int k) {
        return k == 3 ? 18 : 9;
    }

    // ------------------------------------------------------------------ el básico

    /** El golpe básico (ya está al alcance): mordida o zarpazo con lo suyo. */
    public static void basico(Espiritin a, LivingEntity t, int nivel, ServerPlayer d) {
        Elemento e = a.elemento();
        float dano = danoBasico(nivel, a.forma(), t);
        a.playAction("ataque");
        Vec3 donde = t.position().add(0, t.getBbHeight() * 0.6, 0);
        ServerLevel l = (ServerLevel) a.level();
        Efectos.lanzar(l, M + ":golpe_" + e.id, donde);
        // tres rayas de garra cruzando al blanco, de arriba a un lado hacia abajo al otro
        float yaw = a.getYRot() * (float) Math.PI / 180F;
        Vec3 der = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw)), adelante = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        int lado = a.getRandom().nextBoolean() ? 1 : -1;
        Vec3 dir = der.scale(lado).add(0, -0.9, 0).normalize();
        for (int i = -1; i <= 1; i++) {
            Vec3 desde = donde.add(der.scale(-0.65 * lado)).add(0, 0.55, 0).add(adelante.scale(-0.3)).add(der.scale(i * 0.18)).add(0, i * 0.12, 0);
            Efectos.lanzar(l, M + ":zarpazo_" + e.id, desde, dir, Math.max(1F, t.getBbHeight() * 0.7F));
        }
        Combate.sonido(l, donde, "minecraft:entity.player.attack.strong", 0.7F, 1.4F - a.forma() * 0.2F);
        Combate.sonido(l, donde, GOLPE[e.ordinal()], 0.6F + a.forma() * 0.15F, 1.25F - a.forma() * 0.15F + a.getRandom().nextFloat() * 0.15F);
        Espiritus.voz(a, 0.8F);
        danar(a, t, dano, d);
        estado(a, t, e, 0, dano);
        basicos++;
    }

    // ------------------------------------------------------------------ las habilidades

    /** Su orbe: el grande en su forma final. */
    private static ProyectilTipo orbe(Espiritin a) {
        return (a.forma() == 2 ? ORBE_GRANDE : ORBE)[a.elemento().ordinal()];
    }

    /** La boca (de donde sale lo que lanza). */
    private static Vec3 boca(Espiritin a) {
        float yaw = a.getYRot() * (float) Math.PI / 180F;
        // (el adulto: su boca está al final del cuello largo, unos 3.8 bloques adelante y 2.9 arriba)
        double adelante = a.mayor() ? 3.8 : a.getBbWidth() * 0.6 + 0.2, alto = a.mayor() ? 2.9 : a.getBbHeight() * 0.7;
        return a.position().add(-Math.sin(yaw) * adelante, alto, Math.cos(yaw) * adelante);
    }

    /** Suelta la habilidad k contra t. */
    public static void habilidad(Espiritin a, LivingEntity t, int k, int nivel, ServerPlayer d) {
        Elemento e = a.elemento();
        ServerLevel l = (ServerLevel) a.level();
        Vec3 desde = boca(a), centro = t.position().add(0, t.getBbHeight() * 0.5, 0);
        Vec3 dir = centro.subtract(desde);
        double largo = dir.length();
        dir = largo < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        float dano = danoHabilidad(k, nivel, t);
        a.playAction("lanzar");
        Efectos.lanzar(l, M + ":soltar_" + e.id, desde);
        habilidades++;
        if (k == 1) {
            seguir(Proyectil.hacia(l, orbe(a), a, desde, t, 0.9F).con(dano * e.ataque, x -> puedeDanar(a, x, t)), e, a.forma() == 2 ? 1.5F : 1F);
            return;
        }
        if (k == 2) {
            switch (e) {
                case FUEGO -> {
                    // llamarada: un cono de fuego de 6 bloques; quema a todos los que agarre
                    Efectos.lanzar(l, M + ":llamarada", desde, dir, 1F);
                    for (LivingEntity x : enCono(a, desde, dir, 6.5, 0.85, t)) {
                        danar(a, x, x == t ? dano : dano * 0.7F, d);
                        estado(a, x, e, 1, dano);
                    }
                }
                case AGUA -> {
                    // chorro de agua: un chorro a presión hasta el blanco que lo avienta lejos
                    Efectos.lanzar(l, M + ":chorro", desde, dir, (float) largo);
                    danar(a, t, dano, d);
                    estado(a, t, e, 2, dano);
                }
                case TIERRA -> {
                    // púas de roca: brotan del suelo bajo el blanco y los que estén cerca
                    Vec3 suelo = Combate.alSuelo(l, t.position());
                    Efectos.lanzar(l, M + ":puas", suelo);
                    for (LivingEntity x : alrededor(a, suelo, 2.2, t)) {
                        danar(a, x, x == t ? dano : dano * 0.7F, d);
                        estado(a, x, e, 1, dano);
                        Plat.push(x, 0, 0.45, 0);
                    }
                }
                case AIRE -> {
                    // tornado: lo levanta dando vueltas y lo congela
                    Efectos.lanzar(l, M + ":tornado", Combate.alSuelo(l, t.position()));
                    danar(a, t, dano, d);
                    estado(a, t, e, 2, dano);
                    Plat.push(t, 0, 0.9, 0);
                }
                case LUZ -> {
                    // rayo de luz: un haz recto que marca y ciega
                    Efectos.lanzar(l, M + ":rayo_luz", desde, dir, (float) largo);
                    danar(a, t, dano, d);
                    estado(a, t, e, 1, dano);
                    Plat.efecto(t, "minecraft:blindness", 60, 0);
                }
                case SOMBRA -> {
                    // drenar: le roba vida y se cura con ella
                    Efectos.lanzar(l, M + ":drenar", centro, dir.scale(-1), (float) largo);
                    danar(a, t, dano, d);
                    estado(a, t, e, 2, dano);
                    a.heal(dano * 0.5F);
                }
                default -> {
                }
            }
            Efectos.lanzar(l, M + ":impacto_" + e.id, centro);
            return;
        }
        switch (e) {
            case FUEGO -> {
                // meteoro: cae del cielo sobre el blanco y estalla en fuego
                Vec3 arriba = t.position().add(0, 12, 0);
                seguir(Proyectil.hacia(l, METEORO, a, arriba, t, 0.8F).con(dano * e.ataque, x -> puedeDanar(a, x, t)), e, 2.2F);
                Efectos.lanzar(l, M + ":juicio_aviso", Combate.alSuelo(l, t.position()));
            }
            case AGUA -> {
                // maremoto: una ola que sale de él para todos lados y se lleva a los enemigos
                Vec3 c = Combate.alSuelo(l, a.position());
                Efectos.lanzar(l, M + ":maremoto", c);
                for (LivingEntity x : alrededor(a, a.position(), 6, t)) {
                    danar(a, x, x == t ? dano : dano * 0.75F, d);
                    Combate.empujarDesde(x, a.position(), 1.6, 0.5);
                }
                Fx.shakeNear(a, 12, 0.4F, 10);
            }
            case TIERRA -> {
                // terremoto: la tierra se parte alrededor del blanco; aturde a todos
                Vec3 c = Combate.alSuelo(l, t.position());
                Efectos.lanzar(l, M + ":terremoto", c);
                for (LivingEntity x : alrededor(a, c, 4.5, t)) {
                    danar(a, x, x == t ? dano : dano * 0.75F, d);
                    estado(a, x, e, 3, dano);
                    Plat.push(x, 0, 0.6, 0);
                }
                Fx.shakeNear(a, 16, 0.8F, 20);
            }
            case AIRE -> {
                // huracán: jala a todos hacia el blanco, los levanta y los congela
                Vec3 c = t.position();
                Efectos.lanzar(l, M + ":huracan", c);
                for (LivingEntity x : alrededor(a, c, 6, t)) {
                    Vec3 hacia = c.subtract(x.position());
                    Plat.push(x, hacia.x * 0.25, 0.8, hacia.z * 0.25);
                    danar(a, x, x == t ? dano : dano * 0.7F, d);
                    estado(a, x, e, 2, dano);
                }
            }
            case LUZ -> {
                // juicio: un círculo de luz bajo el blanco y, un segundo después, una columna de luz que cae del cielo
                Vec3 c = Combate.alSuelo(l, t.position());
                Efectos.lanzar(l, M + ":juicio_aviso", c);
                PENDIENTES.add(new Pendiente(20, () -> {
                    if (a.isRemoved()) {
                        return;
                    }
                    Efectos.lanzar(l, M + ":juicio", c);
                    for (LivingEntity x : alrededor(a, c, 3.2, t)) {
                        danar(a, x, x == t ? dano : dano * 0.8F, d);
                        estado(a, x, e, 3, dano);
                    }
                    Fx.shakeNear(a, 14, 0.5F, 10);
                }));
            }
            case SOMBRA -> {
                // vacío: una implosión que jala a todos hacia el blanco, los desangra y lo cura
                Vec3 c = t.position().add(0, 0.5, 0);
                Efectos.lanzar(l, M + ":vacio", c);
                float curado = 0;
                for (LivingEntity x : alrededor(a, c, 4.5, t)) {
                    Vec3 hacia = c.subtract(x.position());
                    Plat.push(x, hacia.x * 0.3, 0.15, hacia.z * 0.3);
                    danar(a, x, x == t ? dano : dano * 0.75F, d);
                    estado(a, x, e, 2, dano);
                    Plat.efecto(x, "minecraft:wither", 60, 0);
                    curado += dano * 0.25F;
                }
                a.heal(curado);
            }
            default -> {
            }
        }
        if (e != Elemento.FUEGO && e != Elemento.LUZ) {
            Efectos.lanzar(l, M + ":impacto_" + e.id, centro);
        }
    }

    private static List<LivingEntity> alrededor(Espiritin a, Vec3 c, double r, LivingEntity blanco) {
        List<LivingEntity> l = new ArrayList<>();
        for (LivingEntity x : a.level().getEntitiesOfClass(LivingEntity.class, new AABB(c.x - r, c.y - r, c.z - r, c.x + r, c.y + r, c.z + r))) {
            if (x.distanceToSqr(c) <= r * r && puedeDanar(a, x, blanco)) {
                l.add(x);
            }
        }
        if (blanco != null && blanco.isAlive() && !l.contains(blanco) && blanco.distanceToSqr(c) <= (r + 1.5) * (r + 1.5)) {
            l.add(blanco);
        }
        return l;
    }

    private static List<LivingEntity> enCono(Espiritin a, Vec3 desde, Vec3 dir, double largo, double coseno, LivingEntity blanco) {
        List<LivingEntity> l = new ArrayList<>();
        for (LivingEntity x : alrededor(a, desde, largo, blanco)) {
            Vec3 v = x.position().add(0, x.getBbHeight() * 0.5, 0).subtract(desde);
            if (x == blanco || v.lengthSqr() < 1e-4 || v.normalize().dot(dir) >= coseno) {
                l.add(x);
            }
        }
        return l;
    }

    // ------------------------------------------------------------------ los proyectiles en vuelo: su estela y su estallido

    private record Vuelo(Proyectil p, Elemento e, float escala, Vec3[] ultimo) {
    }

    private static final List<Vuelo> VUELOS = new ArrayList<>();

    /** Lleva la cuenta de un proyectil: mientras vuela deja una estela de su elemento y, al pegar, estalla con lo suyo. */
    private static void seguir(Proyectil p, Elemento e, float escala) {
        VUELOS.add(new Vuelo(p, e, escala, new Vec3[]{p.position()}));
    }

    private static void vuelos() {
        for (int i = VUELOS.size() - 1; i >= 0; i--) {
            Vuelo v = VUELOS.get(i);
            ServerLevel l = (ServerLevel) v.p().level();
            if (v.p().isRemoved()) {
                VUELOS.remove(i);
                Efectos.lanzar(l, M + ":impacto_" + v.e().id, v.ultimo()[0], new Vec3(0, 1, 0), v.escala());
                if (v.e() == Elemento.FUEGO && v.escala() > 1.5F) {
                    Efectos.lanzar(l, M + ":meteoro_impacto", Combate.alSuelo(l, v.ultimo()[0]));
                }
                continue;
            }
            v.ultimo()[0] = v.p().position();
            if (v.p().tickCount % 2 == 0) {
                Efectos.lanzar(l, M + ":estela_" + v.e().id, v.p().position(), v.p().getDeltaMovement(), v.escala());
            }
        }
    }

    // ------------------------------------------------------------------ lo que pasa un rato después

    private record Pendiente(int[] falta, Runnable que) {
        Pendiente(int ticks, Runnable que) {
            this(new int[]{ticks}, que);
        }
    }

    private static final List<Pendiente> PENDIENTES = new ArrayList<>();

    /** Cada tick del servidor. */
    public static void tick() {
        vuelos();
        for (int i = PENDIENTES.size() - 1; i >= 0; i--) {
            Pendiente p = PENDIENTES.get(i);
            if (--p.falta()[0] <= 0) {
                PENDIENTES.remove(i);
                p.que().run();
            }
        }
    }
}
