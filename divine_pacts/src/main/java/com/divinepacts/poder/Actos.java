package com.divinepacts.poder;

import com.axeliscore.anim.mc.PosesJugador;
import com.axeliscore.combat.Combate;
import com.axeliscore.data.PlayerStore;
import com.axeliscore.fx.Fx;
import com.axeliscore.plat.Ids;
import com.axeliscore.plat.Plat;
import com.divinepacts.DivinePacts;
import com.divinepacts.pacto.Dioses;
import com.divinepacts.pacto.Pactos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Los poderes hechos "a tiempo": cada uno es una pequeña obra con su entrada, su momento fuerte y su salida. Las tres reglas
 * (las pidió Axelis tras probar la primera versión):
 * <ol>
 * <li>El daño ocurre <b>donde</b> se ve (bajo el martillo, en el frente de la ola, en la púa que te toca), nunca "en un círculo".</li>
 * <li>Y <b>cuando</b> se ve: el golpe, el rayo, el sonido y el temblor van en el mismo tick.</li>
 * <li>Nada aparece y se va en medio segundo: da tiempo de ver qué es.</li>
 * </ol>
 * Los tiempos de aquí (en ticks) son los mismos de las animaciones de {@code herramientas/poderes.py} (en segundos x 20): si se
 * cambia uno, se cambia el otro. Los golpes van 1 tick después de lo que dice la animación, que es lo que tarda el modelo en
 * llegarle al cliente.
 */
public final class Actos {
    private static final ResourceLocation GESTOS = Ids.rl(DivinePacts.MODID, "animations/jugador.animation.json");

    private Actos() {
    }

    // ------------------------------------------------------------------ ayudas

    /** Un sonido en un punto, en el canal de "jugadores". */
    private static void son(Level l, Vec3 p, String id, float vol, float tono) {
        try {
            l.playSound(null, p.x, p.y, p.z, net.minecraft.sounds.SoundEvent.createVariableRangeEvent(Ids.parse(id)),
                    net.minecraft.sounds.SoundSource.PLAYERS, vol, tono);
        } catch (RuntimeException ignored) {
            // un nombre mal escrito no debe tirar el juego
        }
    }

    /** Hacia dónde mira, sin la parte de arriba/abajo. */
    private static Vec3 frente(ServerPlayer p) {
        Vec3 m = p.getLookAngle(), f = new Vec3(m.x, 0, m.z);
        return f.lengthSqr() < 0.01 ? Combate.adelante(p.getYRot()) : f.normalize();
    }

    /** El suelo bajo un punto, aunque el punto esté alto en el aire (baja hasta 24 bloques). */
    private static Vec3 suelo(Level l, Vec3 p) {
        Vec3 q = p;
        for (int i = 0; i < 3; i++) {
            Vec3 s = Combate.alSuelo(l, q);
            if (Math.abs(s.y - q.y) > 0.01 || !l.getBlockState(net.minecraft.core.BlockPos.containing(q.x, q.y - 0.5, q.z)).isAir()) {
                return s;
            }
            q = q.add(0, -8, 0);
        }
        return p;
    }

    /** Los que un jugador puede golpear dentro de una caja alrededor de un punto. */
    private static List<LivingEntity> enCaja(ServerPlayer p, Vec3 c, double lado, double alto) {
        return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(c.x - lado, c.y - alto, c.z - lado, c.x + lado, c.y + alto, c.z + lado),
                e -> e != p && e.isAlive() && Combate.blanco(p, e));
    }

    private static double plano(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    // ================================================================== 1. Poseidón: la ola

    /** La ola sale (termina de levantarse) en este tick, viaja estos ticks y avanza esto por tick. */
    private static final int OLA_SALE = 12, OLA_VIAJE = 32;
    private static final double OLA_DESDE = 2.5, OLA_PASO = 15.0 / OLA_VIAJE, OLA_MEDIO_ANCHO = 5.2;

    /**
     * El agua se junta a sus pies, se levanta una ola de 10 bloques de ancho, avanza 15 bloques y rompe. A <b>todos</b> los que
     * alcanza su frente los golpea, los apaga, los frena y se los lleva con ella hasta donde rompe.
     */
    public static boolean ola(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 f = frente(p), o = p.position();
        Aparicion.poner(l, "poseidon", o, (float) Math.toDegrees(Math.atan2(-f.x, f.z)), 62, null);
        PosesJugador.tocar(p, GESTOS, "poseidon");
        son(l, o, "minecraft:ambient.underwater.enter", 1.3F, 0.7F);
        son(l, o, "minecraft:item.bucket.fill", 1F, 0.55F);
        p.clearFire();
        var es = Pactos.estado(p);
        es.poner("seco", Math.max(0, es.ver("seco") - 120));
        Set<UUID> dados = new HashSet<>();
        Poderes.en(p, OLA_SALE, () -> {
            Vec3 c = o.add(f.scale(OLA_DESDE));
            son(l, c, "minecraft:item.trident.riptide_3", 1.5F, 0.7F);
            son(l, c, "minecraft:entity.generic.splash", 1.2F, 0.6F);
            Fx.shakeNear(p, 16, 0.35F, 30);
        });
        for (int k = 0; k <= OLA_VIAJE; k++) {
            final int kk = k;
            Poderes.en(p, OLA_SALE + 1 + k, () -> olaPaso(p, l, o, f, kk, nivel, dados));
        }
        Poderes.en(p, OLA_SALE + OLA_VIAJE + 2, () -> {
            Vec3 c = o.add(f.scale(OLA_DESDE + OLA_VIAJE * OLA_PASO));
            son(l, c, "minecraft:entity.player.splash.high_speed", 1.8F, 0.6F);
            son(l, c, "divine_pacts:k.low_frequency_explosion", 1.3F, 1.2F);
            son(l, c, "minecraft:entity.generic.splash", 1.6F, 0.5F);
            Vec3 lado = new Vec3(-f.z, 0, f.x);
            for (int i = -4; i <= 4; i++) {
                Combate.particulas(l, "splash", c.add(lado.scale(i * 1.2)).add(0, 0.5, 0), 26, 0.6, 0.7, 0.9, 0.5);
                Combate.particulas(l, "cloud", c.add(lado.scale(i * 1.2)).add(0, 0.3, 0), 3, 0.5, 0.2, 0.8, 0.05);
            }
            Fx.shakeNear(p, 20, 0.45F, 10);
        });
        return true;
    }

    private static void olaPaso(ServerPlayer p, ServerLevel l, Vec3 o, Vec3 f, int k, int nivel, Set<UUID> dados) {
        double frente = OLA_DESDE + k * OLA_PASO;
        Vec3 c = o.add(f.scale(frente)), lado = new Vec3(-f.z, 0, f.x);
        for (LivingEntity e : enCaja(p, c, 7.5, 6)) {
            Vec3 d = e.position().subtract(o);
            double a = d.x * f.x + d.z * f.z, s = d.x * lado.x + d.z * lado.z;
            if (Math.abs(s) > OLA_MEDIO_ANCHO || a < frente - 1.7 || a > frente + 0.9 || d.y < -2.5 || d.y > 5) {
                continue;
            }
            boolean primero = dados.add(e.getUUID());
            if (primero) {
                Dioses.golpe(p, e, 3F + nivel * 2F);
                e.clearFire();
                Plat.efecto(e, "minecraft:slowness", 80, 1);
                Combate.particulas(l, "splash", e.position().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.4);
            }
            // se lo lleva: mientras la ola lo tenga encima, va a la velocidad de la ola
            Vec3 v = e.getDeltaMovement();
            double vel = OLA_PASO * (1.02 + nivel * 0.04);
            Plat.push(e, f.x * vel - v.x, primero ? 0.42 : (e.onGround() ? 0.12 : 0), f.z * vel - v.z);
        }
        if (k % 2 == 0) {
            for (int i = -4; i <= 4; i++) {
                Combate.particulas(l, "splash", c.add(lado.scale(i * 1.15)).add(0, 0.3, 0), 6, 0.5, 0.3, 0.5, 0.2);
            }
        }
        if (k % 8 == 4) {
            son(l, c, "minecraft:entity.generic.swim", 1.4F, 0.6F);
        }
    }

    // ================================================================== 2. Thor: el martillo

    /** El tick en que el martillo toca el suelo (1.15 s en la animación) y el radio de lo que revienta. */
    private static final int THOR_GOLPE = 24;
    private static final double THOR_RADIO = 5;

    /**
     * Donde mira (hasta 20, 30 o 40 bloques) se abre un círculo de runas, el martillo cae girando del cielo y, en el instante en
     * que toca el suelo, el rayo: revienta a todos los que estén dentro del círculo. Se queda clavado chisporroteando y vuelve al
     * cielo. El rayo es suyo: no incendia ni lo daña a él.
     */
    public static boolean trueno(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        double dist = 10 + nivel * 10;
        LivingEntity blanco = Dioses.mirado(p, dist);
        final Vec3 donde = suelo(l, blanco != null ? blanco.position() : p.pick(dist, 1F, false).getLocation());
        Aparicion marca = Aparicion.poner(l, "thor", donde, p.getYRot(), 66, null);
        PosesJugador.tocar(p, GESTOS, "thor");
        son(l, donde, "minecraft:item.trident.thunder", 1.6F, 0.6F);
        son(l, p.position(), "minecraft:block.beacon.power_select", 0.8F, 0.6F);
        Poderes.en(p, 14, () -> son(l, donde.add(0, 12, 0), "minecraft:item.trident.throw", 2F, 0.5F));
        Poderes.en(p, THOR_GOLPE, () -> {
            // el rayo de verdad (el del juego: ilumina el cielo y truena), en el mismo instante en que el martillo toca
            if (Plat.create(Plat.tipo("minecraft:lightning_bolt"), l) instanceof LightningBolt rayo) {
                rayo.setPos(donde.x, donde.y, donde.z);
                rayo.setVisualOnly(true);
                l.addFreshEntity(rayo);
            }
            for (LivingEntity e : enCaja(p, donde.add(0, 3, 0), THOR_RADIO, 6)) {
                if (plano(e.position(), donde) > THOR_RADIO) {
                    continue;
                }
                Dioses.golpe(p, e, 4F + nivel * 2F + (l.isThundering() ? 2F : 0F));
                Combate.empujarDesde(e, donde, 0.9, 0.5);
                Plat.efecto(e, "minecraft:glowing", 100, 0);
            }
            son(l, donde, "divine_pacts:k.impact_metal_heavy", 2.4F, 0.55F);
            son(l, donde, "divine_pacts:k.explosion_crunch", 1.8F, 0.8F);
            son(l, donde, "minecraft:entity.generic.explode", 1.4F, 0.7F);
            Combate.particulas(l, "electric_spark", donde.add(0, 0.6, 0), 70, 2.2, 0.8, 2.2, 0.6);
            Combate.particulas(l, "explosion", donde.add(0, 0.5, 0), 3, 1.2, 0.3, 1.2, 0);
            Combate.particulas(l, "cloud", donde.add(0, 0.2, 0), 26, 2.4, 0.2, 2.4, 0.06);
            Fx.shakeNear(marca, 28, 1.1F, 16);
        });
        for (int t : new int[] {32, 39, 45}) {
            Poderes.en(p, t, () -> {
                Combate.particulas(l, "electric_spark", donde.add(0, 2.5, 0), 22, 1.6, 2.2, 1.6, 0.4);
                son(l, donde, "minecraft:item.trident.thunder", 0.5F, 1.7F);
            });
        }
        Poderes.en(p, 50, () -> son(l, donde, "minecraft:item.trident.return", 1.6F, 0.6F));
        Poderes.en(p, 56, () -> son(l, donde.add(0, 8, 0), "minecraft:item.trident.riptide_1", 1.4F, 1.3F));
        return true;
    }

    // ================================================================== 3. Anubis: el juicio

    /** El tick del veredicto (2.3 s en la animación: el corazón cae) y el radio del círculo del juicio. */
    private static final int JUICIO_VEREDICTO = 47;
    private static final double JUICIO_RADIO = 3;

    /**
     * Mira a alguien (12 a 18 bloques): bajo él se abre el círculo del juicio y queda clavado en el sitio; el chacal se alza
     * despacio detrás, la balanza pesa su corazón contra la pluma... y cuando el corazón cae, la sentencia: lo marchita y lo
     * debilita (a él y, a medias, a quien esté dentro del círculo), y su alma vuela hasta Anubis y lo cura.
     */
    public static boolean juicio(ServerPlayer p, int nivel) {
        LivingEntity blanco = Dioses.mirado(p, 12 + nivel * 2);
        if (blanco == null) {
            Plat.msg(p, Component.translatable("divine_pacts.sin_blanco"), true);
            return false;
        }
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 c = suelo(l, blanco.position());
        Aparicion.poner(l, "anubis", c, Combate.giro(p.position(), c), 78, null);
        PosesJugador.tocar(p, GESTOS, "anubis");
        // quedan clavados mientras se les juzga
        for (LivingEntity e : enCaja(p, c.add(0, 1, 0), JUICIO_RADIO, 3)) {
            if (e == blanco || plano(e.position(), c) <= JUICIO_RADIO) {
                Plat.efecto(e, "minecraft:slowness", JUICIO_VEREDICTO + 6, 9);
                if (e instanceof Mob m) {
                    m.getNavigation().stop();
                }
            }
        }
        son(l, c, "divine_pacts:k.impact_bell_heavy", 2.2F, 0.6F);
        son(l, c, "divine_pacts:k.metal_latch", 1.6F, 0.6F);
        son(l, c, "minecraft:block.sand.break", 1.4F, 0.5F);
        for (int t : new int[] {5, 10, 15}) {
            Poderes.en(p, t, () -> {
                son(l, c, "minecraft:block.sand.fall", 1.4F, 0.6F);
                Combate.particulas(l, "soul", c.add(0, 0.3, 0), 6, 1.6, 0.2, 1.6, 0.02);
            });
        }
        Poderes.en(p, 24, () -> son(l, c, "minecraft:block.chain.place", 1.6F, 0.6F));
        // el corazón late cada vez más rápido mientras se pesa
        for (int t : new int[] {27, 34, 40, 44}) {
            Poderes.en(p, t, () -> son(l, c, "minecraft:block.note_block.basedrum", 1.8F, 0.5F));
        }
        Poderes.en(p, JUICIO_VEREDICTO, () -> {
            son(l, c, "minecraft:block.anvil.land", 1.2F, 0.55F);
            son(l, c, "divine_pacts:k.impact_bell_heavy", 2.6F, 0.45F);
            son(l, c, "divine_pacts:k.metal_click", 1.6F, 0.6F);
            son(l, c, "minecraft:particle.soul_escape", 2F, 0.7F);
            Fx.shakeNear(p, 24, 0.5F, 10);
            List<LivingEntity> todos = new ArrayList<>();
            if (blanco.isAlive()) {
                todos.add(blanco);
            }
            for (LivingEntity e : enCaja(p, c.add(0, 1, 0), JUICIO_RADIO, 3)) {
                if (e != blanco && plano(e.position(), c) <= JUICIO_RADIO) {
                    todos.add(e);
                }
            }
            for (LivingEntity e : todos) {
                boolean juzgado = e == blanco;
                Dioses.golpe(p, e, juzgado ? 3F + nivel * 1.5F : 1.5F + nivel * 0.5F);
                Plat.efecto(e, "minecraft:wither", juzgado ? 80 + nivel * 20 : 60, 1);
                Plat.efecto(e, "minecraft:slowness", 80, 1);
                Plat.efecto(e, "minecraft:weakness", 100, 0);
                Combate.particulas(l, "soul", e.position().add(0, 1, 0), 22, 0.4, 0.7, 0.4, 0.04);
            }
        });
        // el alma sale del juzgado y vuela hasta Anubis
        final Vec3 sale = blanco.position().add(0, 1.2, 0);
        // (llega a la altura del vientre: a la de los ojos, en primera persona las partículas le tapaban la vista)
        for (int k = 1; k <= 9; k++) {
            final double u = k / 10.0;
            Poderes.en(p, JUICIO_VEREDICTO + k, () -> {
                Vec3 a = sale.lerp(p.position().add(0, 0.6, 0), u).add(0, Math.sin(u * Math.PI) * 1.2, 0);
                Combate.particulas(l, "soul", a, 4, 0.12, 0.12, 0.12, 0.01);
                Combate.particulas(l, "soul_fire_flame", a, 2, 0.08, 0.08, 0.08, 0.005);
            });
        }
        Poderes.en(p, JUICIO_VEREDICTO + 11, () -> {
            p.heal(3F + nivel);
            Combate.particulas(l, "soul_fire_flame", p.position().add(0, 0.4, 0), 14, 0.5, 0.25, 0.5, 0.02);
            son(l, p.position(), "minecraft:block.respawn_anchor.charge", 0.9F, 1.5F);
        });
        Poderes.en(p, 62, () -> son(l, c, "minecraft:block.sand.break", 1.4F, 0.5F));
        return true;
    }

    // ================================================================== 4. Quetzalcóatl: el vuelo

    /** Hasta qué tick del servidor vuela cada quien (si vuelve a usar el poder en pleno vuelo, manda el último). */
    private static final Map<UUID, Long> VUELOS = new HashMap<>();
    /** Quién está en el aire por su poder y todavía no ha tocado el suelo (al tocarlo, golpe de viento), y hasta cuándo se le espera. */
    private static final Map<UUID, Long> EN_EL_AIRE = new HashMap<>();
    private static final int VUELO_SALTO = 8;
    private static final double VUELO_RAFAGA = 6, DARDOS_ALCANCE = 12, DARDOS_RADIO = 1.4;

    /**
     * Le brotan las alas, se agacha y despega: la ráfaga del despegue golpea y avienta a los que estén a 6 bloques, y después
     * <b>vuela de verdad</b> (como en creativo, más rápido) 8, 10 o 12 segundos. Con cada aletazo le llueven <b>plumas como
     * dardos</b> a los tres enemigos más cercanos (12 bloques), y cuando vuelve a tocar el suelo cae con otro <b>golpe de
     * viento</b>. Al acabarse el vuelo baja planeando.
     */
    public static boolean vuelo(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        int dura = (6 + nivel * 2) * 20;
        Aparicion.poner(l, "quetzalcoatl", p.position(), p.getYRot(), VUELO_SALTO + dura + 12, p);
        PosesJugador.tocar(p, GESTOS, "quetzalcoatl");
        son(l, p.position(), "minecraft:entity.parrot.fly", 1.6F, 0.5F);
        son(l, p.position(), "minecraft:item.armor.equip_elytra", 1.4F, 0.7F);
        son(l, p.position(), "divine_pacts:k.cloth", 1.8F, 0.6F);
        final long fin = l.getGameTime() + VUELO_SALTO + dura;
        VUELOS.put(p.getUUID(), fin);
        Poderes.en(p, VUELO_SALTO, () -> {
            Vec3 mira = p.getLookAngle();
            rafaga(p, l, nivel, 4F + nivel * 2F);
            // el salto: sube de verdad (unos 5 bloques) y arriba se queda volando
            var ab = p.getAbilities();
            ab.mayfly = true;
            ab.flying = false;
            ab.setFlyingSpeed(0.1F);
            p.onUpdateAbilities();
            var t = PlayerStore.of(p, DivinePacts.MODID);
            t.putBoolean("vuelo", true);
            PlayerStore.save(p, DivinePacts.MODID);
            p.setDeltaMovement(Vec3.ZERO);
            Plat.push(p, mira.x * 0.5, 1.1, mira.z * 0.5);
            p.resetFallDistance();
        });
        Poderes.en(p, VUELO_SALTO + 11, () -> {
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.resetFallDistance();
            EN_EL_AIRE.put(p.getUUID(), fin + 240);
            vigilar(p, l, nivel);
        });
        // cada aletazo (el ciclo de las alas dura 0.8 s) suena y le llueven plumas a los tres enemigos más cercanos
        for (int t = VUELO_SALTO + 16; t < VUELO_SALTO + dura; t += 16) {
            Poderes.en(p, t, () -> {
                if (!p.getAbilities().flying) {
                    return;
                }
                son(l, p.position(), "minecraft:entity.parrot.fly", 0.9F, 0.6F);
                son(l, p.position(), "minecraft:entity.phantom.flap", 0.5F, 0.8F);
                List<LivingEntity> abajo = enCaja(p, p.position().add(0, -4, 0), DARDOS_ALCANCE, 12);
                abajo.removeIf(e -> plano(e.position(), p.position()) > DARDOS_ALCANCE);
                abajo.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
                for (int i = 0; i < Math.min(3, abajo.size()); i++) {
                    dardos(p, l, suelo(l, abajo.get(i).position().add(0, 0.3, 0)), nivel);
                }
            });
        }
        for (int s = 3; s >= 1; s--) {
            final int quedan = s;
            Poderes.en(p, VUELO_SALTO + dura - s * 20, () -> Plat.msg(p, Component.translatable("divine_pacts.vuelo.acaba", quedan), true));
        }
        Poderes.alFinal(p, VUELO_SALTO + dura, () -> {
            Long hasta = VUELOS.get(p.getUUID());
            if (hasta != null && l.getGameTime() + 2 < hasta) {
                return; // volvió a usar el poder: sigue volando
            }
            VUELOS.remove(p.getUUID());
            var s = Plat.server(p);
            ServerPlayer ahora = s == null ? null : s.getPlayerList().getPlayer(p.getUUID());
            if (ahora != null) {
                sinVuelo(ahora);
                Plat.efecto(ahora, "minecraft:slow_falling", 200, 0);
                ahora.resetFallDistance();
                son(ahora.level(), ahora.position(), "minecraft:item.armor.equip_elytra", 1.2F, 0.6F);
            }
        });
        return true;
    }

    /** El golpe de viento (al despegar y al aterrizar): el aro del modelo mide lo mismo que lo que avienta. */
    private static void rafaga(ServerPlayer p, ServerLevel l, int nivel, float dano) {
        Vec3 o = p.position();
        Aparicion.poner(l, "quetzal_rafaga", suelo(l, o), p.getYRot(), 30, null);
        for (LivingEntity e : enCaja(p, o.add(0, 1, 0), VUELO_RAFAGA, 3.5)) {
            if (plano(e.position(), o) <= VUELO_RAFAGA) {
                Dioses.golpe(p, e, dano);
                Combate.empujarDesde(e, o, 1.5, 0.6);
            }
        }
        son(l, o, "minecraft:entity.ender_dragon.flap", 1.8F, 0.8F);
        son(l, o, "minecraft:entity.phantom.flap", 1.4F, 0.6F);
        son(l, o, "divine_pacts:k.impact_soft_heavy", 1.8F, 0.6F);
        Combate.particulas(l, "cloud", o.add(0, 0.2, 0), 46, 2.6, 0.15, 2.6, 0.12);
        Fx.shakeNear(p, 12, 0.45F, 8);
    }

    /** Plumas que caen como dardos sobre un punto: se ven caer (0.25 s) y lastiman a quien esté ahí al clavarse. */
    private static void dardos(ServerPlayer p, ServerLevel l, Vec3 donde, int nivel) {
        Aparicion.poner(l, "quetzal_dardos", donde, (float) (Math.random() * 360), 26, null);
        Poderes.en(p, 6, () -> {
            for (LivingEntity e : enCaja(p, donde.add(0, 1, 0), DARDOS_RADIO, 2.5)) {
                if (plano(e.position(), donde) <= DARDOS_RADIO) {
                    Dioses.golpe(p, e, 2F + nivel);
                    Plat.efecto(e, "minecraft:slowness", 30, 0);
                }
            }
            son(l, donde, "minecraft:entity.arrow.hit", 1.1F, 1.3F);
            son(l, donde, "divine_pacts:k.knife_slice", 1.1F, 1.2F);
        });
    }

    /** Mira cada 3 ticks si ya tocó el suelo: entonces cae con un golpe de viento y se le acaba el vuelo. */
    private static void vigilar(ServerPlayer p, ServerLevel l, int nivel) {
        Poderes.en(p, 3, () -> {
            Long hasta = EN_EL_AIRE.get(p.getUUID());
            if (hasta == null || l.getGameTime() > hasta || p.level() != l) {
                EN_EL_AIRE.remove(p.getUUID());
                return;
            }
            if (!p.onGround()) {
                vigilar(p, l, nivel);
                return;
            }
            EN_EL_AIRE.remove(p.getUUID());
            VUELOS.remove(p.getUUID());
            sinVuelo(p);
            rafaga(p, l, nivel, 3F + nivel);
        });
    }

    /** Le quita el vuelo de Quetzalcóatl si lo tenía (al acabarse, y al entrar al mundo por si se salió volando). */
    public static void sinVuelo(ServerPlayer p) {
        var t = PlayerStore.of(p, DivinePacts.MODID);
        if (!com.axeliscore.plat.Nbt.b(t, "vuelo")) {
            return;
        }
        t.putBoolean("vuelo", false);
        PlayerStore.save(p, DivinePacts.MODID);
        var ab = p.getAbilities();
        if (!p.isCreative() && !p.isSpectator()) {
            ab.mayfly = false;
            ab.flying = false;
        }
        ab.setFlyingSpeed(0.05F);
        p.onUpdateAbilities();
    }

    // ================================================================== 5. Lithara: las púas

    /** El anillo que la rodea brota en este tick; cada púa dura esto y lastima a quien tenga encima (a su tamaño 1) en este radio. */
    private static final int PUAS_ANILLO = 9, PUA_VIDA = 48;
    private static final double PUA_RADIO = 1.35, PUAS_ALCANCE = 9;

    /** Dónde brota una púa, cuándo y de qué tamaño. */
    private record Brote(Vec3 donde, int tick, float escala, LivingEntity bajo) {
    }

    /**
     * Golpea el suelo: las grietas corren desde su puño, un anillo de púas brota a su alrededor y, enseguida, una púa grande
     * revienta <b>bajo cada enemigo</b> a 9 bloques (y unas más al frente). Solo lastima la púa que te toca: te golpea, te levanta
     * y te frena. Las púas se quedan un momento y se hacen añicos. A ella la endurecen un rato.
     */
    public static boolean puas(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 o = p.position(), f = frente(p);
        java.util.Random azar = new java.util.Random(l.getGameTime() * 31 + p.getId());
        Aparicion.poner(l, "lithara", suelo(l, o), p.getYRot(), 40, null);
        PosesJugador.tocar(p, GESTOS, "lithara");
        son(l, o, "minecraft:block.amethyst_block.chime", 2F, 0.5F);
        son(l, o, "minecraft:block.amethyst_block.resonate", 1.6F, 0.6F);
        List<Brote> brotes = new ArrayList<>();
        double a0 = azar.nextDouble() * Math.PI;
        for (int i = 0; i < 8; i++) {
            double a = a0 + Math.PI * 2 * i / 8;
            // el anillo es bajo (a la altura de los ojos): no le tapa las púas grandes que brotan bajo los enemigos
            brotes.add(new Brote(suelo(l, o.add(Math.cos(a) * 2.7, 0.5, Math.sin(a) * 2.7)), PUAS_ANILLO + i % 2, 0.5F + azar.nextFloat() * 0.18F, null));
        }
        // una bajo cada enemigo (los más cercanos primero): brota donde esté un instante antes, así que quien corre la esquiva
        List<LivingEntity> enemigos = enCaja(p, o.add(0, 1, 0), PUAS_ALCANCE, 4);
        enemigos.removeIf(e -> plano(e.position(), o) > PUAS_ALCANCE || plano(e.position(), o) < 2);
        enemigos.sort(Comparator.comparingDouble(e -> e.distanceToSqr(o)));
        int n = 0;
        for (LivingEntity e : enemigos) {
            if (n++ >= 10) {
                break;
            }
            brotes.add(new Brote(null, PUAS_ANILLO + 3 + (int) (plano(e.position(), o) * 1.3), 1.25F, e));
        }
        // y unas al frente, para que el suelo entero se sienta vivo
        for (int i = 0; brotes.size() < 15 && i < 40; i++) {
            double ang = Math.toRadians(azar.nextDouble() * 150 - 75), d = 4 + azar.nextDouble() * 4.5;
            Vec3 dir = new Vec3(f.x * Math.cos(ang) - f.z * Math.sin(ang), 0, f.x * Math.sin(ang) + f.z * Math.cos(ang));
            Vec3 q = suelo(l, o.add(dir.scale(d)).add(0, 0.5, 0));
            boolean libre = true;
            for (Brote b : brotes) {
                if (b.donde() != null && plano(b.donde(), q) < 2.2) {
                    libre = false;
                    break;
                }
            }
            if (libre) {
                brotes.add(new Brote(q, PUAS_ANILLO + 3 + (int) (d * 1.3), 0.85F + azar.nextFloat() * 0.4F, null));
            }
        }
        Set<UUID> dados = new HashSet<>();
        for (Brote b : brotes) {
            if (b.bajo() == null) {
                Poderes.en(p, b.tick(), () -> brota(p, l, b.donde(), b.escala(), nivel, dados, azar));
                continue;
            }
            // 4 ticks antes se fija el sitio (y se avisa con un destello)
            Poderes.en(p, b.tick() - 4, () -> {
                if (!b.bajo().isAlive()) {
                    return;
                }
                Vec3 q = suelo(l, b.bajo().position().add(0, 0.3, 0));
                Combate.particulas(l, "end_rod", q.add(0, 0.2, 0), 8, 0.5, 0.05, 0.5, 0.01);
                Poderes.en(p, 4, () -> brota(p, l, q, b.escala(), nivel, dados, azar));
            });
        }
        Poderes.en(p, PUAS_ANILLO, () -> {
            Fx.shakeNear(p, 14, 0.6F, 12);
            son(l, o, "minecraft:block.amethyst_cluster.break", 2F, 0.5F);
            son(l, o, "divine_pacts:k.impact_mining", 2F, 0.6F);
            son(l, o, "minecraft:entity.generic.explode", 0.7F, 1.3F);
            Plat.efecto(p, "minecraft:resistance", 80, 1);
        });
        return true;
    }

    private static void brota(ServerPlayer p, ServerLevel l, Vec3 q, float escala, int nivel, Set<UUID> dados, java.util.Random azar) {
        Aparicion.poner(l, "lithara_pua", q, azar.nextFloat() * 360F, PUA_VIDA, null, escala);
        son(l, q, "minecraft:block.amethyst_cluster.break", 1.1F, 0.55F + azar.nextFloat() * 0.3F);
        son(l, q, "minecraft:block.amethyst_block.break", 0.9F, 0.7F + azar.nextFloat() * 0.3F);
        Combate.particulas(l, "end_rod", q.add(0, 0.8, 0), 6, 0.4, 0.6, 0.4, 0.06);
        Combate.particulas(l, "crit", q.add(0, 0.5, 0), 10, 0.5, 0.4, 0.5, 0.3);
        double r = PUA_RADIO * escala;
        for (LivingEntity e : enCaja(p, q.add(0, 1, 0), r, 2.5)) {
            if (plano(e.position(), q) <= r && dados.add(e.getUUID())) {
                Dioses.golpe(p, e, 3F + nivel * 2F);
                Plat.push(e, 0, 0.55, 0);
                Plat.efecto(e, "minecraft:slowness", 80, 2);
            }
        }
        // se hace añicos cuando su animación se rompe (1.85 s)
        Poderes.en(p, 37, () -> {
            if (azar.nextInt(2) == 0) {
                son(l, q, "divine_pacts:k.impact_glass_heavy", 1F, 0.9F + azar.nextFloat() * 0.4F);
            }
            son(l, q, "minecraft:block.amethyst_cluster.break", 0.7F, 1.2F + azar.nextFloat() * 0.4F);
        });
    }

    // ================================================================== 6. Zeus: la tormenta

    /** La nube cubre este radio (está 9 bloques arriba, centrada 7 bloques al frente); cada rayo lastima este radio donde cae. */
    private static final double ZEUS_RADIO = 12, RAYO_RADIO = 1.8;
    /** Un rayo avisa (la marca en el suelo) estos ticks antes de caer: 0.3 s en la animación de zeus_rayo, más 1. */
    private static final int RAYO_AVISO = 7;

    /**
     * Solo a cielo abierto. Un nubarrón se cierra girando sobre lo que tiene delante y, durante tres segundos, descarga rayos uno
     * tras otro (8, 10 o 12): primero sobre los enemigos que haya debajo y los demás al azar. Cada rayo marca su sitio en el suelo
     * un instante antes y <b>lastima solo donde cae</b>. Cierra con el rayo maestro, más grande. Deja tormenta un minuto.
     */
    public static boolean tormenta(ServerPlayer p, int nivel) {
        if (!Dioses.bajoCielo(p) || !Dioses.superficie(p)) {
            Plat.msg(p, Component.translatable("divine_pacts.sin_cielo"), true);
            return false;
        }
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 f = frente(p), centro = suelo(l, p.position().add(f.scale(7)).add(0, 0.5, 0));
        var s = Plat.server(p);
        if (s != null) {
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "weather thunder 60");
        }
        Aparicion.poner(l, "zeus", centro, p.getYRot(), 112, null);
        PosesJugador.tocar(p, GESTOS, "zeus");
        son(l, centro.add(0, 9, 0), "minecraft:entity.lightning_bolt.thunder", 1.2F, 0.5F);
        son(l, centro.add(0, 9, 0), "divine_pacts:k.space_engine_low", 1.8F, 0.6F);
        son(l, p.position(), "minecraft:item.trident.thunder", 1.2F, 0.6F);
        java.util.Random azar = new java.util.Random(l.getGameTime() * 17 + p.getId());
        Map<UUID, Integer> veces = new HashMap<>();
        int rayos = 6 + nivel * 2;
        for (int i = 0; i < rayos; i++) {
            Poderes.en(p, 18 + i * 56 / rayos, () -> {
                // sobre el enemigo al que menos rayos le han caído (cada uno, dos como mucho); si no queda, al azar bajo la nube
                LivingEntity blanco = null;
                int menos = 2;
                for (LivingEntity e : enCaja(p, centro.add(0, 3, 0), ZEUS_RADIO, 8)) {
                    int v = veces.getOrDefault(e.getUUID(), 0);
                    if (v < menos && plano(e.position(), centro) <= ZEUS_RADIO && l.canSeeSky(e.blockPosition().above())) {
                        menos = v;
                        blanco = e;
                    }
                }
                Vec3 donde;
                if (blanco != null) {
                    veces.merge(blanco.getUUID(), 1, Integer::sum);
                    donde = suelo(l, blanco.position().add(0, 0.3, 0));
                } else {
                    double a = azar.nextDouble() * Math.PI * 2, r = Math.sqrt(azar.nextDouble()) * ZEUS_RADIO * 0.85;
                    donde = suelo(l, centro.add(Math.cos(a) * r, 1.5, Math.sin(a) * r));
                }
                rayo(p, l, donde, 1F, nivel, false, azar);
            });
        }
        Poderes.en(p, 80, () -> {
            LivingEntity blanco = null;
            double cerca = Double.MAX_VALUE;
            for (LivingEntity e : enCaja(p, centro.add(0, 3, 0), ZEUS_RADIO, 8)) {
                double d = plano(e.position(), centro);
                if (d <= ZEUS_RADIO && d < cerca) {
                    cerca = d;
                    blanco = e;
                }
            }
            rayo(p, l, blanco != null ? suelo(l, blanco.position().add(0, 0.3, 0)) : centro, 1.8F, nivel, true, azar);
        });
        return true;
    }

    /** Un rayo de Zeus: marca el sitio, cae y lastima a quien esté ahí en ese instante. */
    private static void rayo(ServerPlayer p, ServerLevel l, Vec3 donde, float escala, int nivel, boolean maestro, java.util.Random azar) {
        Aparicion marca = Aparicion.poner(l, "zeus_rayo", donde, azar.nextFloat() * 360F, 52, null, escala);
        son(l, donde, "minecraft:item.trident.thunder", maestro ? 1.2F : 0.45F, maestro ? 1.2F : 1.8F);
        Poderes.en(p, RAYO_AVISO, () -> {
            double r = RAYO_RADIO * escala;
            for (LivingEntity e : enCaja(p, donde.add(0, 1.5, 0), r, 4)) {
                if (plano(e.position(), donde) <= r) {
                    Dioses.golpe(p, e, maestro ? 5F + nivel * 2F : 3F + nivel * 1.5F);
                    Plat.efecto(e, "minecraft:slowness", 60, 1);
                    Combate.empujarDesde(e, donde, maestro ? 0.8 : 0.3, maestro ? 0.45 : 0.2);
                }
            }
            son(l, donde, "minecraft:entity.lightning_bolt.impact", maestro ? 2.4F : 1.3F, 0.8F + azar.nextFloat() * 0.5F);
            son(l, donde, "minecraft:entity.lightning_bolt.thunder", maestro ? 3F : 1F, maestro ? 0.7F : 0.9F + azar.nextFloat() * 0.5F);
            if (maestro) {
                son(l, donde, "divine_pacts:k.explosion_crunch", 2.4F, 0.7F);
                son(l, donde, "divine_pacts:k.low_frequency_explosion", 2F, 1F);
            }
            Combate.particulas(l, "electric_spark", donde.add(0, 0.6, 0), maestro ? 60 : 24, r * 0.5, 0.6, r * 0.5, 0.5);
            Combate.particulas(l, "cloud", donde.add(0, 0.2, 0), maestro ? 16 : 5, r * 0.4, 0.1, r * 0.4, 0.05);
            Fx.shakeNear(marca, maestro ? 30 : 12, maestro ? 1.1F : 0.4F, maestro ? 16 : 6);
            if (maestro && Plat.create(Plat.tipo("minecraft:lightning_bolt"), l) instanceof LightningBolt bolt) {
                bolt.setPos(donde.x, donde.y, donde.z);
                bolt.setVisualOnly(true);
                l.addFreshEntity(bolt);
            }
        });
    }

    // ================================================================== 7. Hades: el yelmo

    /** El tick en que el yelmo se cierra sobre su cabeza (1.0 s en la animación) y él desaparece. */
    private static final int YELMO_PUESTO = 21;

    /**
     * El yelmo de la oscuridad se forma frente a su cara entre llamas azules, gira y se le pone; en cuanto se cierra,
     * <b>desaparece</b>: invisible y veloz 8, 11 o 14 segundos, y los monstruos que lo seguían lo pierden. Al acabarse, reaparece
     * en un fogonazo azul.
     */
    public static boolean yelmo(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        int ticks = 100 + nivel * 60;
        Aparicion.poner(l, "hades", p.position(), p.getYRot(), 36, p);
        PosesJugador.tocar(p, GESTOS, "hades");
        son(l, p.position(), "minecraft:block.respawn_anchor.charge", 1.2F, 0.5F);
        son(l, p.position(), "minecraft:particle.soul_escape", 2F, 0.6F);
        son(l, p.position(), "divine_pacts:k.force_field", 1.4F, 0.5F);
        Combate.particulas(l, "soul_fire_flame", p.position().add(0, 0.2, 0), 24, 0.9, 0.1, 0.9, 0.03);
        Poderes.en(p, 10, () -> son(l, p.position(), "minecraft:block.soul_sand.break", 1.2F, 0.5F));
        Poderes.en(p, YELMO_PUESTO, () -> {
            Plat.efecto(p, "minecraft:invisibility", ticks, 0);
            Plat.efecto(p, "minecraft:speed", ticks, 1);
            for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), x -> x.getTarget() == p)) {
                m.setTarget(null);
            }
            Fx.vignette(p, 0xD0020814, 30);
            son(l, p.position(), "minecraft:item.armor.equip_netherite", 1.6F, 0.55F);
            son(l, p.position(), "divine_pacts:k.metal_latch", 1.8F, 0.6F);
            son(l, p.position(), "divine_pacts:k.impact_plate_heavy", 1.4F, 0.6F);
            son(l, p.position(), "minecraft:entity.illusioner.mirror_move", 1.4F, 0.6F);
            Combate.particulas(l, "large_smoke", p.position().add(0, 1, 0), 46, 0.4, 0.8, 0.4, 0.02);
            Combate.particulas(l, "soul_fire_flame", p.position().add(0, 0.9, 0), 20, 0.4, 0.7, 0.4, 0.03);
        });
        Poderes.en(p, YELMO_PUESTO + ticks, () -> {
            Combate.particulas(l, "soul_fire_flame", p.position().add(0, 1, 0), 30, 0.4, 0.8, 0.4, 0.04);
            Combate.particulas(l, "large_smoke", p.position().add(0, 1, 0), 16, 0.3, 0.7, 0.3, 0.01);
            son(p.level(), p.position(), "minecraft:block.fire.extinguish", 1F, 0.6F);
            son(p.level(), p.position(), "minecraft:particle.soul_escape", 1.6F, 0.8F);
        });
        return true;
    }

    // ================================================================== 8. Odín: el ojo

    /** El tick en que el ojo lanza su mirada (2.0 s en la animación) y todo queda a la vista. */
    private static final int OJO_MIRA = 41;

    /**
     * Le cuesta 2 corazones. El cielo se rasga frente a él, la grieta se abre como un párpado y el ojo de Odín mira a un lado y a
     * otro mientras Hugin y Munin llegan volando y lo rodean; a los 2 s <b>lanza su mirada</b>: todos los seres a 24, 32 o 40
     * bloques quedan a la vista a través de las paredes (y los enemigos, débiles). Los cuervos salen disparados y la grieta se cierra.
     */
    public static boolean ojo(ServerPlayer p, int nivel) {
        if (p.getHealth() <= 5F && !p.isCreative()) {
            Plat.msg(p, Component.translatable("divine_pacts.sin_vida"), true);
            return false;
        }
        if (!p.isCreative()) {
            p.setHealth(p.getHealth() - 4F);
        }
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 c = p.position().add(frente(p).scale(8));
        Aparicion.poner(l, "odin", c, p.getYRot(), 86, null);
        PosesJugador.tocar(p, GESTOS, "odin");
        final Vec3 ojo = c.add(0, 5.5, 0);
        son(l, ojo, "minecraft:entity.ender_eye.death", 2F, 0.5F);
        son(l, ojo, "minecraft:block.end_portal_frame.fill", 2F, 0.5F);
        son(l, ojo, "divine_pacts:k.force_field", 2.2F, 0.5F);
        Poderes.en(p, 12, () -> son(l, ojo, "minecraft:block.conduit.activate", 2F, 0.7F));
        for (int t : new int[] {14, 20, 26, 32}) {
            Poderes.en(p, t, () -> son(l, ojo, "minecraft:entity.phantom.flap", 1.6F, 1.1F));
        }
        Poderes.en(p, OJO_MIRA, () -> {
            double radio = 16 + nivel * 8;
            for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radio), x -> x != p && x.isAlive())) {
                Plat.efecto(e, "minecraft:glowing", 200 + nivel * 60, 0);
                if (Combate.blanco(p, e)) {
                    Plat.efecto(e, "minecraft:weakness", 200, 0);
                }
            }
            p.giveExperiencePoints(5);
            Fx.flash(p, 0x389CC8FF, 10);
            son(l, ojo, "minecraft:block.beacon.power_select", 2.4F, 0.6F);
            son(l, ojo, "minecraft:block.conduit.attack.target", 2F, 0.6F);
            son(l, ojo, "divine_pacts:k.low_frequency_explosion", 1.6F, 1.4F);
            Combate.particulas(l, "enchant", ojo, 90, 2.2, 1.2, 2.2, 1.2);
            Combate.particulas(l, "end_rod", ojo, 40, 1.2, 0.8, 1.2, 0.25);
        });
        Poderes.en(p, 46, () -> son(l, ojo, "minecraft:entity.phantom.flap", 2F, 0.8F));
        Poderes.en(p, 66, () -> son(l, ojo, "minecraft:block.conduit.deactivate", 2F, 0.7F));
        return true;
    }

    // ================================================================== 9. Ra: el disco solar

    /** El rayo toca el suelo en este tick (0.9 s en la animación), barre estos ticks y va de esta distancia a esta. */
    private static final int RA_SALE = 18, RA_BARRE = 32;
    private static final double RA_DESDE = 3, RA_HASTA = 16, RA_ANCHO = 1.7;

    /**
     * El disco alado del sol se alza a su espalda, se carga y dispara: el rayo baja por encima de su hombro, <b>toca el suelo</b>
     * tres bloques delante y lo barre hacia el frente hasta 16 bloques, dejando un surco de brasas. Quema, golpea y ciega a quien
     * el rayo toca (a los no-muertos, el doble).
     */
    public static boolean disco(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 f = frente(p), o = p.position();
        Aparicion.poner(l, "ra", o, (float) Math.toDegrees(Math.atan2(-f.x, f.z)), 72, null);
        PosesJugador.tocar(p, GESTOS, "ra");
        son(l, o, "minecraft:block.beacon.activate", 1.6F, 1.2F);
        son(l, o, "minecraft:block.fire.ambient", 1.6F, 0.6F);
        Poderes.en(p, 9, () -> son(l, o, "minecraft:block.beacon.power_select", 1.4F, 1.4F));
        Poderes.en(p, RA_SALE, () -> {
            son(l, o, "minecraft:entity.blaze.shoot", 2F, 0.5F);
            son(l, o, "minecraft:item.firecharge.use", 2F, 0.6F);
            son(l, o, "divine_pacts:k.thruster_fire", 2.2F, 0.6F);
            son(l, o, "divine_pacts:k.laser_large", 1.4F, 0.45F);
            Fx.shakeNear(p, 14, 0.35F, RA_BARRE);
        });
        Set<UUID> dados = new HashSet<>();
        for (int k = 0; k <= RA_BARRE; k++) {
            final int kk = k;
            Poderes.en(p, RA_SALE + 1 + k, () -> {
                double d = RA_DESDE + (RA_HASTA - RA_DESDE) * kk / RA_BARRE;
                Vec3 c = suelo(l, o.add(f.scale(d)).add(0, 1.5, 0));
                for (LivingEntity e : enCaja(p, c.add(0, 1, 0), RA_ANCHO, 3)) {
                    if (plano(e.position(), c) <= RA_ANCHO && dados.add(e.getUUID())) {
                        boolean oscuro = e instanceof Mob m && Dioses.noMuerto(m);
                        Dioses.golpe(p, e, (3F + nivel * 1.5F) * (oscuro ? 2F : 1F));
                        e.setRemainingFireTicks(100 + nivel * 20);
                        Plat.efecto(e, "minecraft:blindness", 60, 0);
                        son(l, e.position(), "minecraft:entity.generic.burn", 1.2F, 0.8F);
                    }
                }
                Combate.particulas(l, "flame", c.add(0, 0.3, 0), 10, 0.5, 0.25, 0.5, 0.04);
                Combate.particulas(l, "lava", c.add(0, 0.2, 0), 2, 0.4, 0.1, 0.4, 0);
                if (kk % 5 == 0) {
                    son(l, c, "minecraft:entity.blaze.burn", 1.4F, 0.6F);
                    son(l, c, "minecraft:block.fire.ambient", 1.6F, 1.2F);
                    son(l, c, "divine_pacts:k.thruster_fire", 1.3F, 0.8F);
                }
            });
        }
        Poderes.en(p, RA_SALE + RA_BARRE + 3, () -> son(l, o, "minecraft:block.beacon.deactivate", 1.6F, 1.1F));
        return true;
    }

    // ================================================================== 10. Nivara: la ventisca

    /** El remolino golpea en estos ticks y congela en este. */
    private static final int[] VENTISCA_GOLPES = {18, 30, 42};
    private static final int VENTISCA_CONGELA = 53;

    /**
     * El viento se arremolina a su alrededor levantando nieve (5, 6 o 7 bloques): quien esté dentro recibe tres ráfagas de hielo
     * y va cada vez más lento; al final la escarcha cubre el suelo y a cada uno lo <b>encierra un bloque de hielo</b> que lo deja
     * casi quieto. A ella le apaga el fuego.
     */
    public static boolean ventisca(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        final double radio = 4 + nivel;
        final Vec3 o = suelo(l, p.position().add(0, 0.3, 0));
        Aparicion.poner(l, "nivara", o, p.getYRot(), 78, null, (float) (radio / 6));
        PosesJugador.tocar(p, GESTOS, "nivara");
        p.clearFire();
        son(l, o, "minecraft:item.trident.riptide_2", 1.8F, 0.5F);
        son(l, o, "minecraft:block.powder_snow.break", 2F, 0.6F);
        for (int t = 6; t < VENTISCA_CONGELA; t += 5) {
            final int tt = t;
            Poderes.en(p, t, () -> {
                son(l, o, "minecraft:entity.phantom.flap", 1.1F, 0.5F);
                if (tt % 10 == 1) {
                    son(l, o, "minecraft:block.snow.break", 1.6F, 0.7F);
                }
                Combate.particulas(l, "snowflake", o.add(0, 1.6, 0), 90, radio * 0.55, 1.4, radio * 0.55, 0.09);
                Combate.particulas(l, "cloud", o.add(0, 0.3, 0), 6, radio * 0.5, 0.15, radio * 0.5, 0.04);
            });
        }
        for (int t : VENTISCA_GOLPES) {
            Poderes.en(p, t, () -> {
                for (LivingEntity e : enCaja(p, o.add(0, 2, 0), radio, 4)) {
                    if (plano(e.position(), o) <= radio) {
                        Dioses.golpe(p, e, (2F + nivel * 1.5F) / 3F);
                        Plat.efecto(e, "minecraft:slowness", 40, 1);
                        e.clearFire();
                        Combate.particulas(l, "snowflake", e.position().add(0, 1, 0), 14, 0.3, 0.6, 0.3, 0.05);
                        son(l, e.position(), "minecraft:entity.player.hurt_freeze", 0.9F, 1F);
                    }
                }
            });
        }
        Poderes.en(p, VENTISCA_CONGELA, () -> {
            son(l, o, "minecraft:block.glass.break", 1.8F, 0.5F);
            son(l, o, "divine_pacts:k.impact_glass_heavy", 2F, 0.6F);
            son(l, o, "minecraft:block.powder_snow.place", 2F, 0.6F);
            Fx.shakeNear(p, 12, 0.3F, 8);
            for (LivingEntity e : enCaja(p, o.add(0, 2, 0), radio, 4)) {
                if (plano(e.position(), o) > radio) {
                    continue;
                }
                int dura = 80 + nivel * 20;
                Plat.efecto(e, "minecraft:slowness", dura, 3);
                Plat.efecto(e, "minecraft:mining_fatigue", 100, 1);
                e.setTicksFrozen(300);
                e.clearFire();
                final Vec3 q = e.position();
                Aparicion.poner(l, "nivara_hielo", q, e.getYRot(), 56, null, Math.max(0.8F, e.getBbHeight() / 1.9F));
                son(l, q, "minecraft:block.glass.place", 1.2F, 0.6F);
                Poderes.en(p, 46, () -> {
                    son(l, q, "minecraft:block.glass.break", 1.2F, 1.1F);
                    son(l, q, "divine_pacts:k.impact_glass_medium", 1.2F, 1F);
                });
            }
        });
        return true;
    }

    // ================================================================== 11. Atenea: la égida

    /** El escudo toca el suelo en este tick (0.5 s); la cúpula se abre en 8 ticks hasta este radio y se queda hasta este tick. */
    private static final int EGIDA_CAE = 11, EGIDA_ABRE = 8, EGIDA_FIN = 70;
    private static final double EGIDA_RADIO = 5;

    /**
     * La égida cae del cielo frente a ella y se clava; de ahí se abre una cúpula de placas doradas de 5 bloques que <b>aparta
     * (y golpea) a cada enemigo cuando su pared lo alcanza</b> y, mientras sigue en pie (3 s), no deja entrar a ninguno. Ella y
     * sus compañeros de dentro quedan protegidos (absorben golpes y aguantan más) 6, 8 o 10 segundos.
     */
    public static boolean egida(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 o = suelo(l, p.position().add(0, 0.3, 0));
        int ticks = 80 + nivel * 40;
        Aparicion.poner(l, "atenea", o, p.getYRot(), 80, null);
        PosesJugador.tocar(p, GESTOS, "atenea");
        son(l, o, "divine_pacts:k.force_field", 1.6F, 0.8F);
        son(l, o, "minecraft:item.trident.throw", 1.6F, 0.5F);
        Set<UUID> dados = new HashSet<>();
        Poderes.en(p, EGIDA_CAE, () -> {
            son(l, o, "divine_pacts:k.impact_metal_heavy", 2.4F, 0.7F);
            son(l, o, "divine_pacts:k.impact_plate_heavy", 2F, 0.6F);
            son(l, o, "minecraft:item.shield.block", 2F, 0.5F);
            son(l, o, "minecraft:block.beacon.activate", 1.4F, 1.3F);
            Fx.shakeNear(p, 16, 0.7F, 10);
            List<ServerPlayer> suyos = new ArrayList<>(Dioses.companeros(p, EGIDA_RADIO));
            suyos.add(p);
            for (ServerPlayer c : suyos) {
                Plat.efecto(c, "minecraft:absorption", ticks, 1);
                Plat.efecto(c, "minecraft:resistance", ticks, 1);
                Combate.particulas(l, "enchanted_hit", c.position().add(0, 1, 0), 24, 0.5, 0.8, 0.5, 0.1);
            }
        });
        // la pared de la cúpula crece: aparta y golpea a cada uno cuando lo alcanza; después, mientras dure, nadie entra
        for (int t = EGIDA_CAE + 1; t <= EGIDA_FIN; t += (t < EGIDA_CAE + EGIDA_ABRE ? 1 : 4)) {
            final double r = EGIDA_RADIO * Math.min(1.0, (t - EGIDA_CAE) / (double) EGIDA_ABRE);
            Poderes.en(p, t, () -> {
                for (LivingEntity e : enCaja(p, o.add(0, 2, 0), r, 4)) {
                    if (plano(e.position(), o) > r) {
                        continue;
                    }
                    if (dados.add(e.getUUID())) {
                        Dioses.golpe(p, e, 2F + nivel);
                        son(l, e.position(), "minecraft:item.shield.block", 1.2F, 0.8F);
                    }
                    Combate.empujarDesde(e, o, 1.1, 0.35);
                    Combate.particulas(l, "enchanted_hit", e.position().add(0, 1, 0), 8, 0.3, 0.5, 0.3, 0.1);
                }
            });
        }
        Poderes.en(p, EGIDA_FIN, () -> son(l, o, "minecraft:block.beacon.deactivate", 1.4F, 1.3F));
        return true;
    }

    // ================================================================== 12. Ares: el grito de guerra

    /** El grito sale en este tick; su onda llega a este radio en estos ticks. Las armas que giran cortan a esta distancia de él. */
    private static final int GRITO_SALE = 8, GRITO_CORRE = 14;
    private static final double GRITO_RADIO = 8, ARMAS_RADIO = 2.8;

    /**
     * Pisa y ruge: la onda roja corre 8 bloques y a cada enemigo que alcanza lo golpea, lo acobarda (pega menos) y lo deja a la
     * vista. Él y sus compañeros pegan más y corren 8, 10 o 12 segundos, y todo ese tiempo <b>las armas de Ares giran a su
     * alrededor</b> cortando a quien se le acerque.
     */
    public static boolean grito(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 o = suelo(l, p.position().add(0, 0.3, 0));
        int ticks = 120 + nivel * 40;
        Aparicion.poner(l, "ares", o, p.getYRot(), 44, null);
        PosesJugador.tocar(p, GESTOS, "ares");
        son(l, o, "divine_pacts:k.draw_knife", 2F, 0.6F);
        son(l, o, "minecraft:entity.ravager.step", 1.6F, 0.6F);
        Set<UUID> dados = new HashSet<>();
        Poderes.en(p, GRITO_SALE, () -> {
            son(l, o, "minecraft:entity.ravager.roar", 2.4F, 0.7F);
            son(l, o, "divine_pacts:k.explosion_crunch", 2F, 0.7F);
            son(l, o, "minecraft:event.raid.horn", 3F, 1F);
            Fx.shakeNear(p, 18, 0.9F, 14);
            List<ServerPlayer> suyos = new ArrayList<>(Dioses.companeros(p, 10));
            suyos.add(p);
            for (ServerPlayer c : suyos) {
                Plat.efecto(c, "minecraft:strength", ticks, 1);
                Plat.efecto(c, "minecraft:speed", ticks, 0);
                Combate.particulas(l, "angry_villager", c.position().add(0, 1.6, 0), 6, 0.4, 0.3, 0.4, 0);
            }
            Aparicion.poner(l, "ares_armas", p.position(), p.getYRot(), ticks, p);
        });
        for (int k = 1; k <= GRITO_CORRE; k++) {
            final double r = GRITO_RADIO * k / GRITO_CORRE;
            Poderes.en(p, GRITO_SALE + 1 + k, () -> {
                for (LivingEntity e : enCaja(p, o.add(0, 2, 0), r, 4)) {
                    if (plano(e.position(), o) <= r && dados.add(e.getUUID())) {
                        Dioses.golpe(p, e, 2F + nivel);
                        Plat.efecto(e, "minecraft:weakness", ticks, 0);
                        Plat.efecto(e, "minecraft:glowing", ticks, 0);
                        Combate.empujarDesde(e, o, 0.5, 0.25);
                    }
                }
            });
        }
        // las armas que giran: cada medio segundo cortan a quien esté a su alcance
        for (int t = GRITO_SALE + 10; t < GRITO_SALE + ticks; t += 10) {
            Poderes.en(p, t, () -> {
                boolean corto = false;
                for (LivingEntity e : enCaja(p, p.position().add(0, 1, 0), ARMAS_RADIO, 2.5)) {
                    if (plano(e.position(), p.position()) <= ARMAS_RADIO) {
                        Dioses.golpe(p, e, 1.5F + nivel * 0.5F);
                        Combate.particulas(p.level(), "sweep_attack", e.position().add(0, 1, 0), 1, 0.1, 0.1, 0.1, 0);
                        corto = true;
                    }
                }
                if (corto) {
                    son(p.level(), p.position(), "minecraft:entity.player.attack.sweep", 1.2F, 0.8F);
                    son(p.level(), p.position(), "divine_pacts:k.knife_slice", 1.4F, 0.8F);
                }
            });
        }
        return true;
    }

    // ================================================================== 13. Hermes: el impulso

    /**
     * Sale disparado hacia donde mira (sin espera: es un impulso) rompiendo tres aros de viento dorado, con las alas de sus
     * sandalias batiendo. <b>Golpea y aparta a todos los que atraviesa</b>. Queda muy veloz 3 segundos.
     */
    public static boolean impulso(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 f = frente(p), o = p.position();
        double fuerza = 1.7 + nivel * 0.3;
        Aparicion.poner(l, "hermes_estela", o, (float) Math.toDegrees(Math.atan2(-f.x, f.z)), 26, null);
        Aparicion.poner(l, "hermes", o, p.getYRot(), 64, p);
        PosesJugador.tocar(p, GESTOS, "hermes");
        Plat.push(p, f.x * fuerza, 0.3, f.z * fuerza);
        p.resetFallDistance();
        Plat.efecto(p, "minecraft:speed", 60, 2);
        son(l, o, "minecraft:item.trident.riptide_1", 1.6F, 1.5F);
        son(l, o, "divine_pacts:k.cloth", 1.6F, 1.2F);
        son(l, o, "divine_pacts:k.thruster_fire", 1.2F, 1.6F);
        Combate.particulas(l, "cloud", o.add(0, 0.3, 0), 16, 0.3, 0.1, 0.3, 0.08);
        Set<UUID> dados = new HashSet<>();
        for (int k = 1; k <= 10; k++) {
            Poderes.en(p, k, () -> {
                Vec3 c = p.position();
                for (LivingEntity e : enCaja(p, c.add(0, 1, 0), 1.8, 2)) {
                    if (dados.add(e.getUUID())) {
                        Dioses.golpe(p, e, 2F + nivel * 1.5F);
                        Plat.efecto(e, "minecraft:slowness", 40, 1);
                        // lo aparta hacia un lado de su carrera
                        Vec3 d = e.position().subtract(c);
                        double lado = (d.x * -f.z + d.z * f.x) >= 0 ? 1 : -1;
                        Plat.push(e, -f.z * 0.7 * lado + f.x * 0.3, 0.4, f.x * 0.7 * lado + f.z * 0.3);
                        son(l, e.position(), "divine_pacts:k.impact_punch_heavy", 1.4F, 1.1F);
                        Combate.particulas(l, "crit", e.position().add(0, 1, 0), 12, 0.3, 0.5, 0.3, 0.3);
                    }
                }
                Combate.particulas(l, "end_rod", c.add(0, 0.6, 0), 3, 0.2, 0.3, 0.2, 0.01);
            });
        }
        return true;
    }

    // ================================================================== 14. Loki: el trueque

    /** El cambio ocurre en este tick (0.45 s en la animación). */
    private static final int TRUEQUE_CAMBIA = 10;

    /**
     * Mira a alguien (16, 20 o 24 bloques): un círculo de runas verdes se abre bajo los dos, un hilo de chispas los une y, a
     * los 0.45 s, <b>cambian de lugar</b> en una nube verde. El burlado queda mareado, a ciegas y lento, y la máscara de Loki
     * se ríe sobre él. A Loki le encanta.
     */
    public static boolean trueque(ServerPlayer p, int nivel) {
        LivingEntity t = Dioses.mirado(p, 12 + nivel * 4);
        var s = Plat.server(p);
        if (t == null || s == null) {
            Plat.msg(p, Component.translatable("divine_pacts.sin_blanco"), true);
            return false;
        }
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 a = p.position(), b = t.position();
        Aparicion.poner(l, "loki", a, p.getYRot(), 40, null);
        Aparicion.poner(l, "loki", b, p.getYRot() + 180F, 40, null);
        PosesJugador.tocar(p, GESTOS, "loki");
        son(l, a, "minecraft:entity.illusioner.prepare_mirror", 1.6F, 1.1F);
        son(l, b, "minecraft:entity.illusioner.prepare_mirror", 1.6F, 0.9F);
        son(l, a, "divine_pacts:k.force_field", 1.4F, 1.3F);
        // quedan clavados el instante que dura el truco
        Plat.efecto(t, "minecraft:slowness", TRUEQUE_CAMBIA + 2, 9);
        for (int k = 1; k < TRUEQUE_CAMBIA; k += 2) {
            Poderes.en(p, k, () -> {
                for (int i = 0; i <= 12; i++) {
                    Vec3 c = a.lerp(b, i / 12.0).add(0, 1 + Math.sin(i / 12.0 * Math.PI) * 0.8, 0);
                    Combate.particulas(l, "happy_villager", c, 1, 0.08, 0.08, 0.08, 0);
                }
            });
        }
        Poderes.en(p, TRUEQUE_CAMBIA, () -> {
            if (!t.isAlive()) {
                return;
            }
            var consola = s.createCommandSourceStack().withSuppressedOutput();
            // con comandos: igual en todas las versiones y en cualquier dimensión ("at @s" deja a cada uno en la suya)
            s.getCommands().performPrefixedCommand(consola, "execute as " + p.getStringUUID() + " at @s run tp @s " + b.x + " " + b.y + " " + b.z);
            s.getCommands().performPrefixedCommand(consola, "execute as " + t.getStringUUID() + " at @s run tp @s " + a.x + " " + a.y + " " + a.z);
            Plat.efecto(t, "minecraft:nausea", 140, 0);
            Plat.efecto(t, "minecraft:blindness", 60 + nivel * 20, 0);
            Plat.efecto(t, "minecraft:slowness", 60, 1);
            Aparicion.poner(l, "loki_mascara", a, p.getYRot() + 180F, 44, null);
            for (Vec3 c : new Vec3[] {a, b}) {
                Combate.particulas(l, "happy_villager", c.add(0, 1, 0), 26, 0.4, 0.8, 0.4, 0.02);
                Combate.particulas(l, "large_smoke", c.add(0, 1, 0), 14, 0.3, 0.6, 0.3, 0.01);
                son(l, c, "minecraft:entity.enderman.teleport", 1.4F, 1.3F);
            }
            son(l, a, "minecraft:entity.witch.celebrate", 2F, 0.8F);
            son(l, a, "divine_pacts:k.question", 1.4F, 0.8F);
            Pactos.favor(p, 1F);
        });
        Poderes.en(p, TRUEQUE_CAMBIA + 16, () -> son(l, a, "minecraft:entity.witch.celebrate", 1.6F, 1.1F));
        return true;
    }

    // ================================================================== 15. Hela: la cosecha

    /** La guadaña empieza su vuelta en este tick (0.4 s) y la da entera en estos ticks. */
    private static final int COSECHA_SALE = 8, COSECHA_VUELTA = 14;
    /** Hacia dónde gira la guadaña vista desde arriba (lo dice la animación de herramientas/poderes.py: se comprobó en una toma). */
    private static final int COSECHA_SENTIDO = -1;

    /**
     * La guadaña de Hela se alza a su lado y da <b>una vuelta completa</b> a su alrededor (5, 5.5 o 6 bloques): siega a cada
     * enemigo en el momento en que la hoja pasa por él (lo golpea y lo marchita), y el alma de cada segado vuela hasta ella y la cura.
     */
    public static boolean cosecha(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 o = suelo(l, p.position().add(0, 0.3, 0)), f = frente(p);
        final double radio = 4.5 + nivel * 0.5;
        Aparicion.poner(l, "hela", o, (float) Math.toDegrees(Math.atan2(-f.x, f.z)), 40, null, (float) (radio / 5));
        PosesJugador.tocar(p, GESTOS, "hela");
        son(l, o, "divine_pacts:k.draw_knife", 2F, 0.45F);
        son(l, o, "minecraft:particle.soul_escape", 2F, 0.5F);
        Poderes.en(p, COSECHA_SALE, () -> {
            son(l, o, "minecraft:entity.player.attack.sweep", 2F, 0.5F);
            son(l, o, "minecraft:item.trident.riptide_1", 1.4F, 0.6F);
            Fx.shakeNear(p, 12, 0.4F, COSECHA_VUELTA);
        });
        // la hoja sale apuntando al frente y gira: a cada enemigo le toca cuando pasa por donde está
        Set<UUID> dados = new HashSet<>();
        int[] almas = {0};
        for (int k = 0; k <= COSECHA_VUELTA; k++) {
            final double hasta = 360.0 * (k + 0.5) / COSECHA_VUELTA;
            Poderes.en(p, COSECHA_SALE + 1 + k, () -> {
                for (LivingEntity e : enCaja(p, o.add(0, 1.5, 0), radio, 3)) {
                    Vec3 d = e.position().subtract(o);
                    if (plano(e.position(), o) > radio || dados.contains(e.getUUID())) {
                        continue;
                    }
                    // el ángulo desde el frente, en el sentido en que gira la hoja
                    double ang = Math.toDegrees(Math.atan2(d.x * f.z - d.z * f.x, d.x * f.x + d.z * f.z)) * COSECHA_SENTIDO;
                    ang = (ang % 360 + 360) % 360;
                    if (ang > hasta) {
                        continue;
                    }
                    dados.add(e.getUUID());
                    Dioses.golpe(p, e, 2F + nivel);
                    Plat.efecto(e, "minecraft:wither", 60 + nivel * 20, 0);
                    Combate.particulas(l, "soul", e.position().add(0, 1, 0), 12, 0.3, 0.6, 0.3, 0.04);
                    Combate.particulas(l, "sweep_attack", e.position().add(0, 1, 0), 1, 0.1, 0.1, 0.1, 0);
                    son(l, e.position(), "divine_pacts:k.knife_slice", 1.4F, 0.6F);
                    // su alma vuela hasta ella (a la altura del vientre) y la cura
                    final Vec3 sale = e.position().add(0, 1.2, 0);
                    for (int i = 1; i <= 8; i++) {
                        final double u = i / 9.0;
                        Poderes.en(p, 2 + i, () -> {
                            Vec3 c = sale.lerp(p.position().add(0, 0.6, 0), u).add(0, Math.sin(u * Math.PI) * 1.0, 0);
                            Combate.particulas(l, "soul", c, 3, 0.1, 0.1, 0.1, 0.01);
                            Combate.particulas(l, "soul_fire_flame", c, 1, 0.06, 0.06, 0.06, 0.004);
                        });
                    }
                    Poderes.en(p, 11, () -> {
                        if (almas[0] < 6) {
                            almas[0]++;
                            p.heal(1.5F);
                            son(l, p.position(), "minecraft:block.respawn_anchor.charge", 0.7F, 1.6F);
                        }
                    });
                }
            });
        }
        return true;
    }

    // ================================================================== 16. Morvek: las esporas

    /** El hongo revienta en este tick (1.0 s); su nube llega a este radio en estos ticks. */
    private static final int HONGO_REVIENTA = 21, HONGO_CORRE = 7;

    /**
     * Donde mira (hasta 10 bloques) brota un hongo enorme que se hincha latiendo durante un segundo (da tiempo de correr) y
     * <b>revienta</b>: la nube de esporas se abre 5, 5.5 o 6 bloques y a cada enemigo que alcanza lo golpea, lo envenena, lo
     * marea y lo frena; a sus pies le brotan hongos mientras dura el veneno.
     */
    public static boolean esporas(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        final double radio = 4.5 + nivel * 0.5;
        var mira = p.pick(10, 1F, false);
        Vec3 punto = mira.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? p.position().add(frente(p).scale(5)) : mira.getLocation();
        final Vec3 c = suelo(l, punto.add(0, 0.5, 0));
        Aparicion.poner(l, "morvek", c, p.getYRot(), 64, null, (float) (radio / 5));
        PosesJugador.tocar(p, GESTOS, "morvek");
        son(l, c, "minecraft:block.fungus.place", 2F, 0.5F);
        son(l, c, "divine_pacts:k.slime", 1.6F, 0.7F);
        for (int t : new int[] {6, 11, 15, 18}) {
            Poderes.en(p, t, () -> {
                son(l, c, "minecraft:entity.puffer_fish.blow_up", 1.6F, 0.5F + 0.05F * (float) Math.random());
                Combate.particulas(l, "spore_blossom_air", c.add(0, 3, 0), 10, 0.8, 0.5, 0.8, 0.01);
            });
        }
        Set<UUID> dados = new HashSet<>();
        Poderes.en(p, HONGO_REVIENTA, () -> {
            son(l, c, "minecraft:entity.puffer_fish.blow_out", 2.2F, 0.5F);
            son(l, c, "divine_pacts:k.explosion_crunch", 1.6F, 1.2F);
            son(l, c, "divine_pacts:k.slime", 2F, 0.5F);
            son(l, c, "minecraft:block.wart_block.break", 2F, 0.6F);
            Fx.shakeNear(p, 16, 0.5F, 10);
            Combate.particulas(l, "spore_blossom_air", c.add(0, 1.5, 0), 140, radio * 0.5, 1.2, radio * 0.5, 0.01);
            Combate.particulas(l, "mycelium", c.add(0, 1, 0), 90, radio * 0.5, 0.9, radio * 0.5, 0.01);
        });
        for (int k = 1; k <= HONGO_CORRE; k++) {
            final double r = radio * k / HONGO_CORRE;
            Poderes.en(p, HONGO_REVIENTA + k, () -> {
                for (LivingEntity e : enCaja(p, c.add(0, 2, 0), r, 4)) {
                    if (plano(e.position(), c) > r || !dados.add(e.getUUID())) {
                        continue;
                    }
                    int veneno = 100 + nivel * 40;
                    Dioses.golpe(p, e, 2F + nivel);
                    Plat.efecto(e, "minecraft:poison", veneno, 1);
                    Plat.efecto(e, "minecraft:nausea", 140, 0);
                    Plat.efecto(e, "minecraft:slowness", 80, 0);
                    Aparicion.poner(l, "morvek_brote", suelo(l, e.position().add(0, 0.3, 0)), (float) (Math.random() * 360), Math.min(veneno, 120), null);
                    son(l, e.position(), "minecraft:block.fungus.place", 1.2F, 1.2F);
                }
            });
        }
        return true;
    }

    // ================================================================== 17. Zumbra: el enjambre

    /** El enjambre tarda esto en llegar, pica en estos ticks (contados desde que sale) y cubre este radio. */
    private static final int ENJAMBRE_VIAJE = 10;
    private static final int[] ENJAMBRE_PICA = {14, 24, 34, 44, 54};
    private static final double ENJAMBRE_RADIO = 3.5;

    /**
     * El enjambre sale de él, <b>vuela hasta donde mira</b> (a quien mira, o al suelo, hasta 16, 18 o 20 bloques) y se
     * arremolina ahí tres segundos: a todo enemigo dentro de la nube (3.5 bloques) lo pica cinco veces, lo envenena, lo ciega
     * y lo frena. Si el que miraba se mueve, el enjambre lo persigue.
     */
    public static boolean enjambre(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        double dist = 14 + nivel * 2;
        final LivingEntity t = Dioses.mirado(p, dist);
        var mira = p.pick(dist, 1F, false);
        final Vec3 fijo = suelo(l, (mira.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? p.position().add(frente(p).scale(8)) : mira.getLocation()).add(0, 0.5, 0));
        // sale apretado y un poco por delante (encima taparía la vista de quien lo lanza)
        final Vec3 sale = p.position().add(frente(p).scale(1.6)).add(0, 1, 0);
        final Aparicion nube = Aparicion.poner(l, "zumbra", sale, p.getYRot(), 76, null);
        PosesJugador.tocar(p, GESTOS, "zumbra");
        son(l, sale, "minecraft:block.beehive.exit", 2F, 0.7F);
        son(l, sale, "minecraft:entity.bee.loop_aggressive", 2F, 1.2F);
        // dónde está el enjambre: vuela hacia su presa y luego la sigue (despacio)
        final Vec3[] donde = {sale};
        for (int k = 1; k <= 66; k++) {
            final int kk = k;
            Poderes.en(p, k, () -> {
                Vec3 meta = t != null && t.isAlive() ? t.position().add(0, 1, 0) : fijo.add(0, 1, 0);
                Vec3 d = meta.subtract(donde[0]);
                double paso = kk <= ENJAMBRE_VIAJE ? d.length() / (ENJAMBRE_VIAJE - kk + 1) : Math.min(d.length(), 0.22);
                if (d.length() > 0.01) {
                    donde[0] = donde[0].add(d.normalize().scale(paso));
                }
                nube.setPos(donde[0].x, donde[0].y - 1, donde[0].z);
                if (kk % 18 == 0) {
                    son(l, donde[0], "minecraft:entity.bee.loop_aggressive", 1.8F, 0.9F + (float) Math.random() * 0.5F);
                }
            });
        }
        for (int tick : ENJAMBRE_PICA) {
            Poderes.en(p, tick, () -> {
                boolean pico = false;
                for (LivingEntity e : enCaja(p, donde[0], ENJAMBRE_RADIO, 3)) {
                    if (plano(e.position(), donde[0]) > ENJAMBRE_RADIO) {
                        continue;
                    }
                    Dioses.golpe(p, e, (3F + nivel) / 3F);
                    Plat.efecto(e, "minecraft:poison", 100 + nivel * 40, 1);
                    Plat.efecto(e, "minecraft:blindness", 50, 0);
                    Plat.efecto(e, "minecraft:slowness", 60, 1);
                    Combate.particulas(l, "crit", e.position().add(0, 1, 0), 10, 0.4, 0.7, 0.4, 0.3);
                    Combate.particulas(l, "wax_on", e.position().add(0, 1, 0), 8, 0.4, 0.6, 0.4, 2);
                    pico = true;
                }
                if (pico) {
                    son(l, donde[0], "minecraft:entity.bee.sting", 1.6F, 0.8F + (float) Math.random() * 0.4F);
                    son(l, donde[0], "divine_pacts:k.knife_slice", 0.8F, 1.6F);
                }
            });
        }
        return true;
    }

    // ================================================================== 18. Oor: los tentáculos

    /** Los tentáculos cierran en este tick, tiran en este y el del pozo de Oor aplasta en este. El pozo agarra este radio. */
    private static final int OOR_AGARRA = 9, OOR_TIRA = 15, OOR_ARRASTRE = 10, OOR_APLASTA = 27;
    private static final double OOR_POZO = 2.2, OOR_GOLPE = 2.6;

    /**
     * Mira a alguien (16, 20 o 24 bloques): un pozo negro se abre bajo él y cinco tentáculos suben, lo envuelven (a él y a quien
     * pise el pozo) y lo dejan a oscuras; de un tirón <b>lo arrastran hasta Oor</b>, y al llegar otro tentáculo, más grueso,
     * sale del pozo que se abre a los pies de Oor y <b>los aplasta</b>.
     */
    public static boolean tentaculos(ServerPlayer p, int nivel) {
        LivingEntity t = Dioses.mirado(p, 12 + nivel * 4);
        if (t == null) {
            Plat.msg(p, Component.translatable("divine_pacts.sin_blanco"), true);
            return false;
        }
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 c = suelo(l, t.position().add(0, 0.3, 0)), f = frente(p);
        final Vec3 llegada = suelo(l, p.position().add(f.scale(2.4)).add(0, 0.5, 0));
        Aparicion.poner(l, "oor", c, Combate.giro(p.position(), c), 44, null);
        PosesJugador.tocar(p, GESTOS, "oor");
        son(l, c, "minecraft:entity.elder_guardian.curse", 1.2F, 0.6F);
        son(l, c, "divine_pacts:k.slime", 2F, 0.5F);
        son(l, c, "minecraft:entity.squid.squirt", 2F, 0.5F);
        List<LivingEntity> presos = new ArrayList<>();
        Poderes.en(p, OOR_AGARRA, () -> {
            if (t.isAlive()) {
                presos.add(t);
            }
            for (LivingEntity e : enCaja(p, c.add(0, 1, 0), OOR_POZO, 3)) {
                if (e != t && plano(e.position(), c) <= OOR_POZO) {
                    presos.add(e);
                }
            }
            for (LivingEntity e : presos) {
                Plat.efecto(e, "minecraft:slowness", OOR_TIRA - OOR_AGARRA + 2, 9);
                Plat.efecto(e, "minecraft:darkness", 100, 0);
                Dioses.golpe(p, e, 1F + nivel);
            }
            son(l, c, "divine_pacts:k.impact_soft_heavy", 1.8F, 0.6F);
            son(l, c, "divine_pacts:k.slime", 2F, 0.8F);
        });
        Poderes.en(p, OOR_TIRA, () -> {
            for (LivingEntity e : presos) {
                Combate.particulas(l, "squid_ink", e.position().add(0, 0.8, 0), 6, 0.3, 0.4, 0.3, 0.02);
            }
            son(l, c, "minecraft:entity.fishing_bobber.retrieve", 2F, 0.5F);
            son(l, c, "minecraft:entity.generic.splash", 1.6F, 0.5F);
            Aparicion.poner(l, "oor_golpe", llegada, (float) Math.toDegrees(Math.atan2(-f.x, f.z)), 34, null);
            son(l, llegada, "divine_pacts:k.slime", 1.8F, 0.6F);
        });
        // el arrastre: cada tick se les da justo la velocidad que falta para llegar a los pies de Oor a tiempo (ni se quedan ni lo pasan)
        for (int k = 0; k < OOR_ARRASTRE; k++) {
            final int faltan = OOR_ARRASTRE - k;
            final boolean primero = k == 0;
            Poderes.en(p, OOR_TIRA + k, () -> {
                for (LivingEntity e : presos) {
                    if (!e.isAlive()) {
                        continue;
                    }
                    Vec3 d = llegada.subtract(e.position()), v = e.getDeltaMovement();
                    Plat.push(e, d.x / faltan - v.x, primero ? 0.38 - v.y : 0, d.z / faltan - v.z);
                    e.resetFallDistance();
                }
            });
        }
        Poderes.en(p, OOR_TIRA + OOR_ARRASTRE, () -> {
            for (LivingEntity e : presos) {
                Vec3 v = e.getDeltaMovement();
                Plat.push(e, -v.x, 0, -v.z);
            }
        });
        Poderes.en(p, OOR_APLASTA, () -> {
            Set<UUID> ya = new HashSet<>();
            List<LivingEntity> golpeados = new ArrayList<>(presos);
            golpeados.addAll(enCaja(p, llegada.add(0, 1, 0), OOR_GOLPE, 3));
            for (LivingEntity e : golpeados) {
                if (!e.isAlive() || plano(e.position(), llegada) > OOR_GOLPE + 0.6 || !ya.add(e.getUUID())) {
                    continue;
                }
                Dioses.golpe(p, e, 2F + nivel);
                Plat.efecto(e, "minecraft:slowness", 60 + nivel * 20, 2);
            }
            son(l, llegada, "divine_pacts:k.impact_soft_heavy", 2.2F, 0.5F);
            son(l, llegada, "divine_pacts:k.low_frequency_explosion", 1.6F, 1.1F);
            son(l, llegada, "minecraft:entity.generic.splash", 2F, 0.5F);
            Fx.shakeNear(p, 14, 0.7F, 10);
        });
        return true;
    }

    // ================================================================== 19. Resonna: el alarido

    /** Las tres ondas salen en estos ticks (0.45, 0.85 y 1.25 s) y cada una tarda esto en llegar al borde. */
    private static final int[] ALARIDO_ONDAS = {10, 18, 26};
    private static final int ALARIDO_CORRE = 8;

    /**
     * Toma aire (el sonido se recoge hacia ella) y grita: <b>tres ondas de sonido</b> corren 6, 7 u 8 bloques. La primera golpea
     * y aleja a quien alcanza; la segunda lo deja casi quieto; la tercera lo debilita y lo marea. Rompe el cristal cercano (si
     * puede construir ahí).
     */
    public static boolean alarido(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        final double radio = 5 + nivel;
        final Vec3 o = suelo(l, p.position().add(0, 0.3, 0));
        Aparicion.poner(l, "resonna", o, p.getYRot(), 50, null, (float) (radio / 7));
        PosesJugador.tocar(p, GESTOS, "resonna");
        son(l, o, "minecraft:block.bell.resonate", 1.6F, 1.6F);
        son(l, o, "divine_pacts:k.force_field", 1.4F, 1.4F);
        for (int n = 0; n < ALARIDO_ONDAS.length; n++) {
            final int onda = n;
            Set<UUID> dados = new HashSet<>();
            Poderes.en(p, ALARIDO_ONDAS[n], () -> {
                son(l, o, "divine_pacts:k.low_frequency_explosion", 2F - onda * 0.3F, 1.3F - onda * 0.2F);
                son(l, o, "minecraft:block.bell.resonate", 2F, 1.5F - onda * 0.3F);
                if (onda == 0) {
                    son(l, o, "minecraft:entity.ghast.scream", 1.6F, 1.5F);
                    son(l, o, "minecraft:entity.allay.death", 1.6F, 0.6F);
                    son(l, o, "divine_pacts:k.impact_glass_heavy", 1.8F, 0.9F);
                    romperCristal(p);
                }
                Fx.shakeNear(p, radio + 4, 0.7F - onda * 0.15F, 8);
            });
            for (int k = 1; k <= ALARIDO_CORRE; k++) {
                final double r = radio * k / ALARIDO_CORRE;
                Poderes.en(p, ALARIDO_ONDAS[n] + k, () -> {
                    for (LivingEntity e : enCaja(p, o.add(0, 2, 0), r, 4)) {
                        if (plano(e.position(), o) > r || !dados.add(e.getUUID())) {
                            continue;
                        }
                        if (onda == 0) {
                            Dioses.golpe(p, e, 2F + nivel * 0.5F);
                            Combate.empujarDesde(e, o, 1.3, 0.4);
                        } else if (onda == 1) {
                            Dioses.golpe(p, e, 1F + nivel * 0.25F);
                            Plat.efecto(e, "minecraft:slowness", 60, 3);
                        } else {
                            Dioses.golpe(p, e, 1F + nivel * 0.25F);
                            Plat.efecto(e, "minecraft:weakness", 100, 0);
                            Plat.efecto(e, "minecraft:nausea", 120, 0);
                        }
                        Combate.particulas(l, "note", e.position().add(0, 1.6, 0), 3, 0.3, 0.3, 0.3, 1);
                    }
                });
            }
        }
        return true;
    }

    private static void romperCristal(ServerPlayer p) {
        if (!p.mayBuild()) {
            return;
        }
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

    // ================================================================== 20. Aevum: el retorno

    /** Vuelve en este tick (0.5 s); al llegar, el tiempo se frena en este radio. */
    private static final int RETORNO_VUELVE = 10;
    private static final double RETORNO_FRENA = 4;

    /**
     * Un reloj se abre a sus pies y sus manecillas giran al revés cada vez más rápido; el camino que anduvo se enciende hacia
     * atrás y, a los 0.5 s, <b>vuelve a donde estaba</b> hace 5, 6 o 7 segundos, con la vida que tenía entonces si era más. Al
     * llegar, el reloj da la hora y <b>el tiempo se frena</b> para los enemigos a 4 bloques.
     */
    public static boolean retorno(ServerPlayer p, int nivel) {
        Dioses.Pasado m = Dioses.pasado(p, nivel);
        var s = Plat.server(p);
        if (m == null || s == null) {
            Plat.msg(p, Component.translatable("divine_pacts.sin_pasado"), true);
            return false;
        }
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 antes = suelo(l, p.position().add(0, 0.3, 0)), alla = m.donde();
        Aparicion.poner(l, "aevum", antes, p.getYRot(), 30, null);
        PosesJugador.tocar(p, GESTOS, "aevum");
        son(l, antes, "divine_pacts:k.bong", 1.6F, 0.6F);
        son(l, antes, "minecraft:block.conduit.activate", 1.4F, 1.4F);
        // tic, tic, tic... cada vez más seguido
        for (int t : new int[] {0, 3, 5, 7, 8, 9}) {
            Poderes.en(p, t, () -> son(l, antes, "divine_pacts:k.tick", 2F, 0.8F + (float) Math.random() * 0.1F));
        }
        // el camino desandado: un eco en cada sitio por donde pasó, del más reciente al más antiguo
        List<Vec3> ecos = new ArrayList<>();
        Vec3 ultimo = antes;
        for (Vec3 q : m.camino()) {
            // ni amontonados ni encima de donde va a aparecer (los tendría en la cara)
            if (q.distanceTo(ultimo) >= 0.8 && q.distanceTo(alla) >= 1.5) {
                ecos.add(q);
                ultimo = q;
            }
        }
        int n = ecos.size();
        for (int i = 0; i < n; i++) {
            final Vec3 q = ecos.get(i);
            Poderes.en(p, 1 + i * (RETORNO_VUELVE - 2) / Math.max(1, n), () -> Aparicion.poner(l, "aevum_eco", q, p.getYRot(), 20, null));
        }
        Poderes.en(p, RETORNO_VUELVE, () -> {
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),
                    "execute as " + p.getStringUUID() + " at @s run tp @s " + alla.x + " " + alla.y + " " + alla.z);
            if (m.vida() > p.getHealth()) {
                p.setHealth(Math.min(p.getMaxHealth(), m.vida()));
            }
            p.clearFire();
            p.resetFallDistance();
            Dioses.olvidar(p);
            Fx.flash(p, 0x40FFD9A0, 8);
            Aparicion.poner(l, "aevum_llegada", alla, p.getYRot(), 44, null);
            // donde se fue, un remolino entero; donde llega, solo a ras de suelo (a la altura de los ojos le taparía la vista)
            Combate.particulas(l, "reverse_portal", antes.add(0, 1, 0), 50, 0.3, 0.8, 0.3, 0.05);
            Combate.particulas(l, "end_rod", antes.add(0, 1, 0), 12, 0.3, 0.8, 0.3, 0.02);
            Combate.particulas(l, "reverse_portal", alla.add(0, 0.15, 0), 40, 1.6, 0.05, 1.6, 0.02);
            son(l, alla, "minecraft:entity.illusioner.mirror_move", 1.6F, 1.2F);
            son(l, alla, "divine_pacts:k.maximize", 1.8F, 0.7F);
        });
        // da la hora: el tiempo se frena alrededor (el aro de la llegada mide lo mismo)
        Poderes.en(p, RETORNO_VUELVE + 7, () -> {
            son(l, alla, "divine_pacts:k.impact_bell_heavy", 2F, 1.2F);
            son(l, alla, "divine_pacts:k.bong", 2F, 0.5F);
            for (LivingEntity e : enCaja(p, alla.add(0, 1, 0), RETORNO_FRENA, 3)) {
                if (plano(e.position(), alla) <= RETORNO_FRENA) {
                    Plat.efecto(e, "minecraft:slowness", 60 + nivel * 20, 3);
                    Plat.efecto(e, "minecraft:mining_fatigue", 60 + nivel * 20, 1);
                    Combate.particulas(l, "reverse_portal", e.position().add(0, 1, 0), 14, 0.3, 0.6, 0.3, 0.02);
                }
            }
        });
        return true;
    }

    // ================================================================== 21. Ferrox: el gancho

    /** La garra vuela a 3 bloques por tick, muerde al llegar y dos ticks después tira de él. */
    private static final double GANCHO_PASO = 3.0;
    private static final int GANCHO_TIRA = 2, GANCHO_RECOGE = 26;

    /**
     * Dispara la garra adonde mira (22, 28 o 34 bloques): vuela dejando la cadena tendida, <b>muerde</b> al llegar (a quien
     * enganche lo golpea y lo frena) y dos ticks después la cadena <b>tira de él</b> hasta ahí, recogiéndose a su paso.
     */
    public static boolean gancho(ServerPlayer p, int nivel) {
        double dist = 16 + nivel * 6;
        final LivingEntity t = Dioses.mirado(p, dist);
        Vec3 d0;
        if (t != null) {
            d0 = t.position().add(0, t.getBbHeight() * 0.5, 0);
        } else {
            var h = p.pick(dist, 1F, false);
            if (h.getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
                Plat.msg(p, Component.translatable("divine_pacts.sin_agarre"), true);
                return false;
            }
            d0 = h.getLocation();
        }
        final Vec3 destino = d0;
        ServerLevel l = (ServerLevel) p.level();
        Vec3 f = frente(p), der = new Vec3(-f.z, 0, f.x);
        // sale de la mano derecha, un poco por delante
        final Vec3 mano = p.position().add(0, 1.15, 0).add(der.scale(0.4)).add(f.scale(0.6));
        final Vec3 d = destino.subtract(mano);
        final double largo = Math.max(0.5, d.length());
        final Vec3 dir = d.scale(1 / largo);
        final int vuelo = Math.max(2, (int) Math.ceil(largo / GANCHO_PASO));
        final float giro = Combate.giro(mano, destino);
        PosesJugador.tocar(p, GESTOS, "ferrox");
        son(l, mano, "minecraft:block.piston.extend", 1.4F, 1.3F);
        son(l, mano, "divine_pacts:k.metal_latch", 1.8F, 0.8F);
        final Aparicion garra = Aparicion.poner(l, "ferrox_garra", mano, giro, vuelo + 1, null);
        final List<Aparicion> cadena = new ArrayList<>();
        for (int k = 1; k <= vuelo; k++) {
            final double hasta = largo * k / vuelo;
            final boolean suena = k % 2 == 1;
            Poderes.en(p, k, () -> {
                Vec3 punta = mano.add(dir.scale(hasta));
                garra.setPos(punta.x, punta.y, punta.z);
                // la cadena se va tendiendo detrás de la garra: un tramo por bloque
                while (cadena.size() + 1 <= hasta - 0.6) {
                    Vec3 q = mano.add(dir.scale(cadena.size() + 0.5));
                    cadena.add(Aparicion.poner(l, "ferrox_cadena", q, giro, vuelo + GANCHO_TIRA + GANCHO_RECOGE + 2, null));
                }
                if (suena) {
                    son(l, punta, "minecraft:block.chain.place", 1.3F, 1.1F + (float) Math.random() * 0.3F);
                }
            });
        }
        final Vec3[] mordida = {destino};
        Poderes.en(p, vuelo, () -> {
            if (t != null && t.isAlive()) {
                mordida[0] = t.position().add(0, t.getBbHeight() * 0.5, 0);
                Dioses.golpe(p, t, 3F + nivel);
                Plat.efecto(t, "minecraft:slowness", 50, 3);
            }
            Aparicion.poner(l, "ferrox_mordida", mordida[0], giro, 24, null);
            son(l, mordida[0], "divine_pacts:k.impact_metal_heavy", 2F, 0.9F);
            son(l, mordida[0], "minecraft:block.anvil.place", 0.7F, 1.5F);
            son(l, mordida[0], "minecraft:block.chain.break", 1.6F, 0.7F);
            Combate.particulas(l, "electric_spark", mordida[0], 14, 0.25, 0.25, 0.25, 0.3);
            Fx.shakeNear(p, 6, 0.3F, 4);
        });
        // el tirón, a paso medido: cada tick lleva justo la velocidad que falta para llegar (a un paso de quien enganchó, o al
        // punto donde mordió), así ni se queda corto ni cae encima
        final int viaje = Math.max(4, Math.min(22, (int) Math.ceil(largo / 1.5)));
        Poderes.en(p, vuelo + GANCHO_TIRA, () -> {
            p.resetFallDistance();
            Plat.efecto(p, "minecraft:slow_falling", 60, 0);
            son(l, p.position(), "minecraft:block.piston.contract", 1.4F, 1.2F);
            son(l, p.position(), "minecraft:entity.fishing_bobber.retrieve", 1.6F, 0.6F);
        });
        for (int k = 0; k < viaje; k++) {
            final int faltan = viaje - k;
            Poderes.en(p, vuelo + GANCHO_TIRA + k, () -> {
                Vec3 meta = mordida[0].subtract(dir.scale(t != null ? 2.1 : 0.6));
                if (t != null) {
                    meta = new Vec3(meta.x, mordida[0].y - t.getBbHeight() * 0.5 + 0.1, meta.z);
                }
                Vec3 dd = meta.subtract(p.position()), v = p.getDeltaMovement();
                Vec3 quiero = dd.scale(1.0 / faltan);
                if (quiero.length() > 2.4) {
                    quiero = quiero.normalize().scale(2.4);
                }
                // (un poco hacia arriba: entre un tick y otro la gravedad lo baja)
                Plat.push(p, quiero.x - v.x, quiero.y + 0.08 - v.y, quiero.z - v.z);
                p.resetFallDistance();
            });
        }
        Poderes.en(p, vuelo + GANCHO_TIRA + viaje, () -> {
            Vec3 v = p.getDeltaMovement();
            Plat.push(p, dir.x * 0.12 - v.x, 0.1 - v.y, dir.z * 0.12 - v.z);
        });
        // la cadena se recoge conforme él avanza: los tramos que ya dejó atrás desaparecen
        for (int k = 1; k <= GANCHO_RECOGE; k++) {
            final boolean ultimo = k == GANCHO_RECOGE;
            final boolean suena = k % 3 == 0;
            Poderes.en(p, vuelo + GANCHO_TIRA + k, () -> {
                double avance = p.position().add(0, 1, 0).subtract(mano).dot(dir);
                boolean quedan = false;
                for (int i = 0; i < cadena.size(); i++) {
                    Aparicion a = cadena.get(i);
                    if (a == null) {
                        continue;
                    }
                    if (ultimo || i + 0.5 < avance + 1.2) {
                        a.discard();
                        cadena.set(i, null);
                    } else {
                        quedan = true;
                    }
                }
                if (quedan && suena) {
                    son(l, p.position(), "minecraft:block.chain.step", 1.2F, 1.3F);
                }
            });
        }
        return true;
    }

    // ================================================================== 22. Mirelle: el doble

    /** El espejo se rompe (y nace el doble) en este tick; el doble, al acabarse, corta a este radio. */
    private static final int ESPEJO_ROMPE = 6;
    private static final double ESPEJO_RADIO = 3;

    /**
     * Un espejo se alza delante de ella y a los 0.3 s <b>se hace añicos</b>: en su sitio queda un doble con su cabeza y su
     * armadura (los monstruos que la seguían van por él) y ella sale invisible y veloz. Cuando al doble se le acaba el tiempo
     * <b>revienta en esquirlas</b> que cortan y ciegan a quien esté a 3 bloques ({@link #espejoRoto}).
     */
    public static boolean doble(ServerPlayer p, int nivel) {
        if (Plat.server(p) == null) {
            return false;
        }
        ServerLevel l = (ServerLevel) p.level();
        final Vec3 o = p.position();
        // el doble sale del espejo: queda donde estaba el cristal, 1.4 bloques por delante (encima de ella le taparía la vista);
        // si ahí no cabe, donde está ella
        Vec3 delante = o.add(frente(p).scale(1.4));
        final Vec3 sitio = l.noCollision(p.getBoundingBox().move(delante.subtract(o))) ? delante : o;
        Aparicion.poner(l, "mirelle", o, p.getYRot(), 24, null);
        PosesJugador.tocar(p, GESTOS, "mirelle");
        son(l, o, "minecraft:block.amethyst_block.chime", 2F, 1.3F);
        son(l, o, "minecraft:block.amethyst_block.resonate", 1.6F, 1.6F);
        Poderes.en(p, ESPEJO_ROMPE, () -> {
            LivingEntity doble = Dioses.ponerDoble(p, nivel, sitio);
            int ticks = 80 + nivel * 40;
            Plat.efecto(p, "minecraft:invisibility", ticks, 0);
            Plat.efecto(p, "minecraft:speed", ticks, 0);
            if (doble != null) {
                for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), x -> x.getTarget() == p)) {
                    m.setTarget(doble);
                }
            }
            son(l, o, "divine_pacts:k.impact_glass_heavy", 2F, 1.1F);
            son(l, o, "minecraft:block.glass.break", 1.6F, 1.3F);
            son(l, o, "minecraft:entity.illusioner.mirror_move", 1.6F, 1.2F);
            Fx.flash(p, 0x38FFFFFF, 6);
            Pactos.favor(p, 0.5F);
        });
        return true;
    }

    /** El doble se rompe: esquirlas hacia todos lados; si su dueña sigue ahí, cortan (2, 3 o 4) y ciegan a los enemigos a 3 bloques. */
    public static void espejoRoto(net.minecraft.world.entity.Entity doble, ServerPlayer duena, int nivel) {
        if (!(doble.level() instanceof ServerLevel l)) {
            return;
        }
        Vec3 c = doble.position();
        Aparicion.poner(l, "mirelle_rota", c, doble.getYRot(), 16, null);
        son(l, c, "divine_pacts:k.impact_glass_heavy", 2F, 0.9F);
        son(l, c, "minecraft:block.glass.break", 1.6F, 1.1F);
        if (duena == null) {
            return;
        }
        for (LivingEntity e : enCaja(duena, c.add(0, 1, 0), ESPEJO_RADIO, 3)) {
            if (plano(e.position(), c) <= ESPEJO_RADIO) {
                Dioses.golpe(duena, e, 1F + nivel);
                Plat.efecto(e, "minecraft:blindness", 50, 0);
                Combate.particulas(l, "enchanted_hit", e.position().add(0, 1, 0), 8, 0.3, 0.5, 0.3, 0.2);
            }
        }
    }

    // ================================================================== 23. Sangrel: el sacrificio

    /** La lanza cae en este tick (0.9 s) y su sangre alcanza este radio. */
    private static final int LANZA_CAE = 18;
    private static final double LANZA_RADIO = 2.5;

    /**
     * Da 3 corazones: su sangre sube y cuaja en una lanza sobre quien mira (hasta 8 bloques; lo sigue mientras se forma) o, sin
     * nadie en la mira, 3 bloques por delante. A los 0.9 s <b>cae</b>: golpe enorme al blanco (12, 15 o 18), la mitad a los
     * demás que estén a 2.5 bloques, y a todos los marchita. A él le da fuerza.
     */
    public static boolean sacrificio(ServerPlayer p, int nivel) {
        if (p.getHealth() <= 8F && !p.isCreative()) {
            Plat.msg(p, Component.translatable("divine_pacts.sin_vida"), true);
            return false;
        }
        if (!p.isCreative()) {
            p.setHealth(p.getHealth() - 6F);
        }
        ServerLevel l = (ServerLevel) p.level();
        final LivingEntity t = Dioses.mirado(p, 8);
        final Vec3[] c = {suelo(l, (t != null ? t.position() : p.position().add(frente(p).scale(3))).add(0, 0.5, 0))};
        final Aparicion lanza = Aparicion.poner(l, "sangrel", c[0], Combate.giro(p.position(), c[0]), 44, null);
        PosesJugador.tocar(p, GESTOS, "sangrel");
        Fx.flash(p, 0x40C2143C, 10);
        son(l, p.position(), "minecraft:entity.player.hurt", 1F, 0.7F);
        son(l, c[0], "divine_pacts:k.slime", 1.4F, 0.6F);
        // el corazón, cada vez más rápido
        int latido = 0;
        for (int tick : new int[] {0, 7, 12, 16}) {
            final float tono = 0.9F + 0.15F * latido++;
            Poderes.en(p, tick, () -> son(l, p.position(), "minecraft:entity.warden.heartbeat", 2.4F, tono));
        }
        // mientras cuaja sigue a su presa; dos ticks antes de caer queda fija (ahí es donde hay que apartarse)
        for (int k = 1; k <= LANZA_CAE - 2 && t != null; k++) {
            Poderes.en(p, k, () -> {
                if (t.isAlive()) {
                    c[0] = suelo(l, t.position().add(0, 0.5, 0));
                    lanza.setPos(c[0].x, c[0].y, c[0].z);
                }
            });
        }
        Poderes.en(p, LANZA_CAE - 2, () -> son(l, c[0], "minecraft:item.trident.throw", 1.8F, 0.6F));
        Poderes.en(p, LANZA_CAE, () -> {
            float fuerte = t != null ? 9F + nivel * 3F : 5F + nivel * 2F;
            for (LivingEntity e : enCaja(p, c[0].add(0, 1, 0), LANZA_RADIO, 3)) {
                if (plano(e.position(), c[0]) > LANZA_RADIO) {
                    continue;
                }
                Dioses.golpe(p, e, e == t || t == null ? fuerte : fuerte / 2);
                Plat.efecto(e, "minecraft:wither", 80, 0);
                Combate.particulas(l, "damage_indicator", e.position().add(0, 0.8, 0), 6, 0.3, 0.3, 0.3, 0.2);
            }
            Plat.efecto(p, "minecraft:strength", 100, 0);
            son(l, c[0], "divine_pacts:k.impact_punch_heavy", 2.2F, 0.7F);
            son(l, c[0], "divine_pacts:k.knife_slice", 1.8F, 0.6F);
            son(l, c[0], "minecraft:item.trident.hit_ground", 1.8F, 0.6F);
            son(l, c[0], "divine_pacts:k.slime", 1.6F, 0.9F);
            Fx.shakeNear(p, 12, 0.6F, 8);
        });
        return true;
    }

    // ================================================================== 24. Nulo: el paso del vacío

    /** Cruza la grieta en este tick (0.25 s); al salir, el vacío golpea a este radio. */
    private static final int PASO_CRUZA = 5;
    private static final double PASO_RADIO = 3;

    /**
     * Rasga el aire: una grieta se abre delante de él y otra donde mira (18, 24 o 30 bloques); a los 0.25 s <b>cruza</b> y sale
     * por la otra, y el vacío que sale con él golpea (3, 4 o 5) a quien esté a 3 bloques; como avatar, además los ciega.
     */
    public static boolean paso(ServerPlayer p, int nivel) {
        var s = Plat.server(p);
        if (s == null) {
            return false;
        }
        double dist = 12 + nivel * 6;
        var h = p.pick(dist, 1F, false);
        Vec3 d0;
        if (h instanceof net.minecraft.world.phys.BlockHitResult b && h.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            net.minecraft.core.BlockPos pos = b.getBlockPos().relative(b.getDirection());
            d0 = new Vec3(pos.getX() + 0.5, pos.getY() - (b.getDirection() == net.minecraft.core.Direction.DOWN ? 1 : 0), pos.getZ() + 0.5);
        } else {
            d0 = p.getEyePosition().add(p.getLookAngle().scale(dist)).add(0, -1, 0);
        }
        // que quepa: si ahí no hay lugar prueba un bloque más arriba y luego va retrocediendo hacia él
        Vec3 atras = p.getLookAngle().scale(-1);
        boolean cabe = false;
        for (int i = 0; i < 5 && !cabe; i++) {
            for (Vec3 c : new Vec3[] {d0, d0.add(0, 1, 0)}) {
                if (!cabe && p.level().noCollision(p.getBoundingBox().move(c.subtract(p.position())))) {
                    d0 = c;
                    cabe = true;
                }
            }
            if (!cabe) {
                d0 = d0.add(atras);
            }
        }
        if (!cabe) {
            Plat.msg(p, Component.translatable("divine_pacts.sin_paso"), true);
            return false;
        }
        final Vec3 destino = d0, antes = p.position(), f = frente(p);
        ServerLevel l = (ServerLevel) p.level();
        // la de entrada, delante de él; la de salida, justo detrás de donde va a aparecer (la ve abrirse a lo lejos y sale de ella)
        Aparicion.poner(l, "nulo", antes.add(f.scale(1.3)), p.getYRot(), 16, null);
        Aparicion.poner(l, "nulo", destino.subtract(f.scale(0.7)), p.getYRot(), 16, null);
        PosesJugador.tocar(p, GESTOS, "nulo");
        son(l, antes, "minecraft:entity.enderman.teleport", 1.4F, 0.5F);
        son(l, antes, "divine_pacts:k.force_field", 1.6F, 1.6F);
        son(l, destino, "divine_pacts:k.force_field", 1.6F, 1.4F);
        Poderes.en(p, PASO_CRUZA, () -> {
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),
                    "execute as " + p.getStringUUID() + " at @s run tp @s " + destino.x + " " + destino.y + " " + destino.z);
            p.resetFallDistance();
            Plat.efecto(p, "minecraft:slow_falling", 60, 0);
            Fx.flash(p, 0x50C23DFF, 6);
            Aparicion.poner(l, "nulo_llegada", suelo(l, destino.add(0, 0.5, 0)), p.getYRot(), 16, null);
            son(l, antes, "minecraft:entity.enderman.teleport", 1.6F, 1.3F);
            son(l, destino, "minecraft:entity.enderman.teleport", 1.6F, 0.9F);
            son(l, destino, "divine_pacts:k.low_frequency_explosion", 1.6F, 1.5F);
            Combate.particulas(l, "reverse_portal", antes.add(0, 1, 0), 40, 0.3, 0.8, 0.3, 0.06);
            Combate.particulas(l, "portal", destino.add(0, 0.2, 0), 30, 1.4, 0.1, 1.4, 0.3);
        });
        Poderes.en(p, PASO_CRUZA + 1, () -> {
            for (LivingEntity e : enCaja(p, destino.add(0, 1, 0), PASO_RADIO, 3)) {
                if (plano(e.position(), destino) <= PASO_RADIO) {
                    Dioses.golpe(p, e, 2F + nivel);
                    Combate.empujarDesde(e, destino, 0.6, 0.25);
                    if (nivel >= 3) {
                        Plat.efecto(e, "minecraft:blindness", 60, 0);
                    }
                }
            }
        });
        Poderes.en(p, PASO_CRUZA + 4, () -> son(l, antes, "minecraft:block.respawn_anchor.deplete", 1.2F, 1.6F));
        return true;
    }

    // ================================================================== 25. Ignar: la erupción

    /** El suelo estalla en este tick (0.6 s). */
    private static final int ERUPCION_ESTALLA = 12;

    /**
     * Las grietas de lava corren por el suelo desde él (4.7, 5.4 o 6.1 bloques) mientras alza los puños; a los 0.6 s los estrella
     * y <b>el suelo estalla</b>: chorros de lava por toda la zona y uno bajo cada enemigo (se le enciende el suelo 0.2 s antes),
     * que sale golpeado, en llamas y por los aires.
     */
    public static boolean erupcion(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        final double radio = 4 + nivel * 0.7;
        final Vec3 o = suelo(l, p.position().add(0, 0.3, 0));
        Aparicion.poner(l, "ignar", o, p.getYRot(), 52, null, (float) (radio / 6));
        PosesJugador.tocar(p, GESTOS, "ignar");
        son(l, o, "divine_pacts:k.low_frequency_explosion", 1.6F, 0.6F);
        son(l, o, "minecraft:block.lava.ambient", 2F, 0.8F);
        Fx.shakeNear(p, radio + 4, 0.2F, ERUPCION_ESTALLA);
        for (int tick : new int[] {2, 5, 8, 10}) {
            Poderes.en(p, tick, () -> {
                son(l, o, "minecraft:block.lava.pop", 2F, 0.7F + (float) Math.random() * 0.3F);
                son(l, o, "minecraft:block.basalt.break", 1.6F, 0.6F);
            });
        }
        Poderes.en(p, ERUPCION_ESTALLA - 4, () -> {
            for (LivingEntity e : enCaja(p, o.add(0, 2, 0), radio, 4)) {
                if (plano(e.position(), o) <= radio) {
                    Aparicion.poner(l, "ignar_geiser", suelo(l, e.position().add(0, 0.3, 0)), (float) (Math.random() * 360), 28, null);
                }
            }
        });
        Poderes.en(p, ERUPCION_ESTALLA, () -> {
            son(l, o, "minecraft:entity.generic.explode", 1.6F, 0.7F);
            son(l, o, "divine_pacts:k.explosion_crunch", 2.2F, 0.7F);
            son(l, o, "minecraft:item.firecharge.use", 2F, 0.6F);
            son(l, o, "minecraft:entity.blaze.shoot", 1.6F, 0.6F);
            Combate.particulas(l, "lava", o.add(0, 0.2, 0), 40, radio * 0.5, 0.1, radio * 0.5, 0);
            Combate.particulas(l, "large_smoke", o.add(0, 3.5, 0), 20, radio * 0.45, 0.6, radio * 0.45, 0.02);
            Fx.shakeNear(p, radio + 6, 0.8F, 14);
        });
        Poderes.en(p, ERUPCION_ESTALLA + 1, () -> {
            for (LivingEntity e : enCaja(p, o.add(0, 2, 0), radio, 4)) {
                if (plano(e.position(), o) > radio) {
                    continue;
                }
                Dioses.golpe(p, e, 4F + nivel * 1.5F);
                e.setRemainingFireTicks(120);
                Vec3 d = e.position().subtract(o);
                Vec3 n = d.lengthSqr() < 0.01 ? Vec3.ZERO : d.normalize();
                Plat.push(e, n.x * 0.5, 0.8, n.z * 0.5);
            }
        });
        Poderes.en(p, ERUPCION_ESTALLA + 18, () -> son(l, o, "minecraft:block.lava.extinguish", 1.4F, 0.7F));
        return true;
    }
}
