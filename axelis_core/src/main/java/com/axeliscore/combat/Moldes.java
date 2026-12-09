package com.axeliscore.combat;

import com.axeliscore.plat.Plat;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * Moldes de ataques (Core 2.0): los ataques de jefe más usados ya hechos, para no escribirlos a mano cada vez. Cada molde devuelve un
 * {@link Ataque} listo (con su aviso en el suelo, su daño, empujón y efectos) al que solo hay que ponerle {@code distancia},
 * {@code peso} y {@code espera}:
 * <pre>
 *     static final Ataque CARGA = Moldes.embestida("carga", "charge", 40, 16, 12F, 3F, 9F).peso(2).espera(120);
 *     static final Ataque SALTO = Moldes.salto("salto", "jump", 44, 8, 26, 4F, 10F).distancia(6, 18).espera(140);
 * </pre>
 * En todos: {@code clip} es la animación del jefe, {@code dura} lo que dura el ataque (ticks), {@code golpe} el tick en que pega (el
 * mismo momento del golpe en la animación) y {@code dano} el daño base (se multiplica por el de la fase).
 * <p>
 * Probarlos con el jefe de muestra: {@code /axeliscore combate molde <circulo|cono|anillo|abanico|lluvia|embestida|salto|invocar>}.
 */
public final class Moldes {
    /** Lo que cada jefe necesita recordar mientras hace una embestida o un salto: de dónde salió y a dónde va. */
    private static final Map<Jefe, Vec3[]> DATOS = new WeakHashMap<>();
    /** Ticks que dura la carrera de la embestida. */
    private static final int CARRERA = 6;

    private Moldes() {
    }

    /** Golpe alrededor del jefe: un círculo de {@code radio} bloques. */
    public static Ataque circulo(String id, String clip, int dura, int golpe, float radio, float dano) {
        return new Ataque(id).clip(clip).dura(dura).golpe(golpe).distancia(0, radio).alEmpezar((j, t) ->
                Aviso.circulo(j.level(), j.position(), radio, golpe).color(Aviso.NARANJA).dano(j, j.dano(dano)).empuje(0.6, 0.7)
                        .particulas("explosion").temblor(0.6F).lanzar());
    }

    /** Barrido al frente: un abanico de {@code radio} bloques y {@code angulo} grados de abierto. */
    public static Ataque cono(String id, String clip, int dura, int golpe, float radio, float angulo, float dano) {
        return new Ataque(id).clip(clip).dura(dura).golpe(golpe).distancia(0, radio - 0.5F).alEmpezar((j, t) ->
                Aviso.cono(j.level(), j.position(), j.getYRot(), radio, angulo, golpe).dano(j, j.dano(dano)).empuje(1.0, 0.3)
                        .sonido("minecraft:entity.player.attack.sweep", 1.3F, 0.6F).particulas("crit").lanzar());
    }

    /** Onda que se abre por el suelo: pega entre {@code adentro} y {@code afuera} bloques y se esquiva saltando (o pegado al jefe). */
    public static Ataque anillo(String id, String clip, int dura, int golpe, float afuera, float adentro, float dano) {
        return new Ataque(id).clip(clip).dura(dura).golpe(golpe).distancia(adentro, afuera + 2).alEmpezar((j, t) ->
                Aviso.anillo(j.level(), j.position(), afuera, adentro, golpe).alto(0.9).color(Aviso.AMARILLO).dano(j, j.dano(dano))
                        .empuje(1.0, 0.4).particulas("cloud").temblor(0.4F).lanzar());
    }

    /**
     * Abanico de proyectiles hacia el objetivo: {@code cuantos} repartidos en {@code grados} (uno solo va derecho). Salen a
     * {@code altura} bloques sobre los pies del jefe. El daño es el del {@link ProyectilTipo}.
     */
    public static Ataque abanico(String id, String clip, int dura, int golpe, ProyectilTipo tipo, int cuantos, float grados, float rapidez,
            double altura) {
        return new Ataque(id).clip(clip).dura(dura).golpe(golpe).distancia(5, 22).alGolpe((j, t) -> {
            if (t == null) {
                return;
            }
            Vec3 desde = j.position().add(0, altura, 0);
            for (int i = 0; i < cuantos; i++) {
                Proyectil p = Proyectil.hacia(j.level(), tipo, j, desde, t, rapidez);
                if (cuantos > 1) {
                    Vec3 v = p.getDeltaMovement();
                    double a = Math.toRadians(grados * (i / (double) (cuantos - 1) - 0.5)), c = Math.cos(a), s = Math.sin(a);
                    p.setDeltaMovement(new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c));
                }
            }
        });
    }

    /**
     * Lluvia: un círculo de {@code radio} persigue a cada jugador cercano (hasta {@code maxJugadores}), se fija medio segundo antes y
     * cae a los {@code ticksAviso}. Obliga a moverse a todos, no solo al que tiene la atención del jefe.
     */
    public static Ataque lluvia(String id, String clip, int dura, int golpe, float radio, int ticksAviso, float dano, int maxJugadores) {
        return new Ataque(id).clip(clip).dura(dura).golpe(golpe).distancia(2, 22).alGolpe((j, t) -> {
            int n = 0;
            for (Player p : j.level().players()) {
                if (n < maxJugadores && (p == t || p.distanceTo(j) < 24 && Combate.blanco(j, p))) {
                    Aviso.circulo(j.level(), p.position(), radio, ticksAviso).seguir(p, 10).color(Aviso.MORADO).dano(j, j.dano(dano))
                            .particulas("magic").lanzar();
                    n++;
                }
            }
        });
    }

    /**
     * Embestida: marca una línea de {@code largo} por {@code ancho} hacia el objetivo y, en el tick {@code golpe}, se lanza por ella.
     * Se esquiva saliéndose de la línea hacia un lado. {@code dura} debe ser al menos {@code golpe + 10}.
     */
    public static Ataque embestida(String id, String clip, int dura, int golpe, float largo, float ancho, float dano) {
        return new Ataque(id).clip(clip).dura(dura).golpe(golpe).distancia(4, largo).alEmpezar((j, t) -> {
            float giro = t != null ? Combate.giro(j.position(), t.position()) : j.getYRot();
            DATOS.put(j, new Vec3[]{j.position(), Combate.adelante(giro)});
            Aviso.linea(j.level(), j.position(), giro, largo, ancho, golpe + CARRERA / 2).color(Aviso.NARANJA).dano(j, j.dano(dano))
                    .empuje(1.2, 0.45).particulas("crit").temblor(0.4F).lanzar();
        }).mientras((j, t, tick) -> {
            Vec3[] d = DATOS.get(j);
            if (d == null) {
                return;
            }
            if (tick >= golpe && tick < golpe + CARRERA) {
                // corre por la línea y se queda un poco antes del final
                double v = Math.max(0.2, (largo - 2.0 - j.getBbWidth() / 2) / CARRERA);
                j.setDeltaMovement(d[1].x * v, j.getDeltaMovement().y, d[1].z * v);
            } else if (tick == golpe + CARRERA) {
                j.setDeltaMovement(0, j.getDeltaMovement().y, 0);
                DATOS.remove(j);
            }
        });
    }

    /**
     * Salto: marca un círculo de {@code radio} donde está el objetivo, despega en el tick {@code despegue} y cae en el tick
     * {@code golpe}. Se esquiva saliendo del círculo antes de que caiga.
     */
    public static Ataque salto(String id, String clip, int dura, int despegue, int golpe, float radio, float dano) {
        return new Ataque(id).clip(clip).dura(dura).golpe(golpe).distancia(5, 18).alEmpezar((j, t) -> {
            Vec3 desde = j.position(), hasta = desde;
            if (t != null) {
                // cae antes del objetivo (según lo ancho que sea el jefe): el círculo lo cubre, pero el jefe no queda encima de él
                Vec3 a = t.position().subtract(desde);
                double largo = Math.sqrt(a.x * a.x + a.z * a.z);
                double k = largo < 0.01 ? 0 : Math.max(0, largo - (j.getBbWidth() / 2 + 1.0)) / largo;
                hasta = Combate.alSuelo(j.level(), new Vec3(desde.x + a.x * k, t.getY() + 0.5, desde.z + a.z * k));
            }
            DATOS.put(j, new Vec3[]{desde, hasta});
            Aviso.circulo(j.level(), hasta, radio, golpe).color(Aviso.ROJO).dano(j, j.dano(dano)).empuje(0.9, 0.6).particulas("explosion")
                    .temblor(0.7F).lanzar();
        }).mientras((j, t, tick) -> {
            Vec3[] d = DATOS.get(j);
            if (d == null || tick < despegue) {
                return;
            }
            float f = Math.min(1F, (tick - despegue) / (float) Math.max(1, golpe - despegue));
            double alto = Math.min(5.0, 1.5 + d[0].distanceTo(d[1]) * 0.22) * Math.sin(Math.PI * f);
            j.setPos(d[0].x + (d[1].x - d[0].x) * f, d[0].y + (d[1].y - d[0].y) * f + alto, d[0].z + (d[1].z - d[0].z) * f);
            j.setDeltaMovement(Vec3.ZERO);
            j.resetFallDistance();
            if (f >= 1F) {
                DATOS.remove(j);
            }
        });
    }

    /**
     * Invocar ayudantes: en el tick {@code golpe} aparecen {@code cuantos} alrededor del jefe y van por su objetivo. No pasa de
     * {@code maxVivos} de ese tipo a 32 bloques (para que no se llene el lugar).
     */
    public static <T extends Mob> Ataque invocar(String id, String clip, int dura, int golpe, Supplier<EntityType<T>> tipo, int cuantos,
            int maxVivos) {
        return new Ataque(id).clip(clip).dura(dura).golpe(golpe).distancia(0, 24).alGolpe((j, t) -> {
            Level l = j.level();
            EntityType<T> et = tipo.get();
            int vivos = l.getEntitiesOfClass(Mob.class, j.getBoundingBox().inflate(32), e -> e.getType() == et && e.isAlive()).size();
            int n = Math.min(cuantos, maxVivos - vivos);
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / Math.max(1, n) + j.getYRot() * Math.PI / 180;
                Vec3 p = Combate.alSuelo(l, j.position().add(Math.cos(a) * 3.2, 1, Math.sin(a) * 3.2));
                T e = Plat.create(et, l);
                if (e == null) {
                    continue;
                }
                e.setPos(p.x, p.y, p.z);
                if (t != null) {
                    e.setTarget(t);
                }
                l.addFreshEntity(e);
                Combate.particulas(l, "magic", p.add(0, 0.6, 0), 16, 0.3, 0.5, 0.3, 0.05);
            }
            if (n > 0) {
                Combate.sonido(l, j.position(), "minecraft:entity.evoker.prepare_summon", 1.2F, 0.8F);
            }
        });
    }

    /**
     * (Pruebas) Un molde de muestra con los clips del Coloso de cristal, para verlo con {@code /axeliscore combate molde <nombre>}.
     * null si no existe ese nombre.
     */
    public static Ataque muestra(String nombre) {
        return switch (nombre) {
            case "circulo" -> circulo("m_circulo", "slam", 40, 23, 4.6F, 8F);
            case "cono" -> cono("m_cono", "sweep", 28, 15, 5.6F, 150, 7F);
            case "anillo" -> anillo("m_anillo", "stomp", 22, 12, 7F, 1.8F, 6F);
            case "abanico" -> abanico("m_abanico", "sweep", 28, 15, CoreProyectiles.FRAGMENTO, 5, 48, 0.9F, 2.2);
            case "lluvia" -> lluvia("m_lluvia", "roar", 44, 8, 2.4F, 36, 6F, 4);
            case "embestida" -> embestida("m_embestida", "sweep", 34, 15, 12F, 3.4F, 9F);
            case "salto" -> salto("m_salto", "stomp", 40, 4, 12, 4.5F, 10F);
            case "invocar" -> com.axeliscore.registry.CoreEntities.GELATINA == null ? null
                    : invocar("m_invocar", "roar", 44, 8, com.axeliscore.registry.CoreEntities.GELATINA, 3, 6);
            default -> null;
        };
    }
}
