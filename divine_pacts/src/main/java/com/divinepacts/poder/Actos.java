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
            son(l, donde, "minecraft:block.anvil.land", 1.6F, 0.5F);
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
        son(l, c, "minecraft:block.bell.use", 1.8F, 0.5F);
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
            son(l, c, "minecraft:block.bell.use", 2F, 0.4F);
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
        for (int k = 1; k <= 10; k++) {
            final double u = k / 10.0;
            Poderes.en(p, JUICIO_VEREDICTO + k, () -> {
                Vec3 a = sale.lerp(p.position().add(0, 1.2, 0), u).add(0, Math.sin(u * Math.PI) * 1.2, 0);
                Combate.particulas(l, "soul", a, 4, 0.12, 0.12, 0.12, 0.01);
                Combate.particulas(l, "soul_fire_flame", a, 2, 0.08, 0.08, 0.08, 0.005);
            });
        }
        Poderes.en(p, JUICIO_VEREDICTO + 11, () -> {
            p.heal(3F + nivel);
            Combate.particulas(l, "soul_fire_flame", p.position().add(0, 1, 0), 16, 0.4, 0.6, 0.4, 0.02);
            son(l, p.position(), "minecraft:block.respawn_anchor.charge", 0.9F, 1.5F);
        });
        Poderes.en(p, 62, () -> son(l, c, "minecraft:block.sand.break", 1.4F, 0.5F));
        return true;
    }

    // ================================================================== 4. Quetzalcóatl: el vuelo

    /** Hasta qué tick del servidor vuela cada quien (si vuelve a usar el poder en pleno vuelo, manda el último). */
    private static final Map<UUID, Long> VUELOS = new HashMap<>();
    private static final int VUELO_SALTO = 8;
    private static final double VUELO_RAFAGA = 5;

    /**
     * Le brotan las alas, se agacha y despega: la ráfaga del despegue golpea y avienta a los que estén a 5 bloques, y después
     * <b>vuela de verdad</b> (como en creativo, más rápido) 8, 10 o 12 segundos con las alas batiendo. Al acabarse baja planeando.
     */
    public static boolean vuelo(ServerPlayer p, int nivel) {
        ServerLevel l = (ServerLevel) p.level();
        int dura = (6 + nivel * 2) * 20;
        Aparicion.poner(l, "quetzalcoatl", p.position(), p.getYRot(), VUELO_SALTO + dura + 12, p);
        PosesJugador.tocar(p, GESTOS, "quetzalcoatl");
        son(l, p.position(), "minecraft:entity.parrot.fly", 1.6F, 0.5F);
        son(l, p.position(), "minecraft:item.armor.equip_elytra", 1.4F, 0.7F);
        VUELOS.put(p.getUUID(), l.getGameTime() + VUELO_SALTO + dura);
        Poderes.en(p, VUELO_SALTO, () -> {
            Vec3 o = p.position(), mira = p.getLookAngle();
            Aparicion.poner(l, "quetzal_rafaga", suelo(l, o), p.getYRot(), 30, null);
            for (LivingEntity e : enCaja(p, o.add(0, 1, 0), VUELO_RAFAGA, 3.5)) {
                if (plano(e.position(), o) <= VUELO_RAFAGA) {
                    Dioses.golpe(p, e, 2F + nivel);
                    Combate.empujarDesde(e, o, 1.4, 0.55);
                }
            }
            son(l, o, "minecraft:entity.ender_dragon.flap", 1.8F, 0.8F);
            son(l, o, "minecraft:entity.phantom.flap", 1.4F, 0.6F);
            Combate.particulas(l, "cloud", o.add(0, 0.2, 0), 40, 2.2, 0.15, 2.2, 0.12);
            Fx.shakeNear(p, 12, 0.4F, 8);
            // el salto: sube de verdad (unos 5 bloques) y arriba se queda volando
            var ab = p.getAbilities();
            ab.mayfly = true;
            ab.flying = false;
            ab.setFlyingSpeed(0.085F);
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
        });
        // cada aletazo suena (el ciclo de las alas dura 0.8 s)
        for (int t = VUELO_SALTO + 16; t < VUELO_SALTO + dura; t += 16) {
            Poderes.en(p, t, () -> {
                if (p.getAbilities().flying) {
                    son(l, p.position(), "minecraft:entity.parrot.fly", 0.9F, 0.6F);
                    son(l, p.position(), "minecraft:entity.phantom.flap", 0.5F, 0.8F);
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
            if (azar.nextInt(3) == 0) {
                son(l, q, "minecraft:block.glass.break", 0.9F, 1.1F + azar.nextFloat() * 0.4F);
            }
            son(l, q, "minecraft:block.amethyst_cluster.break", 0.7F, 1.2F + azar.nextFloat() * 0.4F);
        });
    }
}
