package com.campanero;

import com.axeliscore.anim.AnimHost;
import com.axeliscore.anim.Clip;
import com.axeliscore.anim.Pose;
import com.axeliscore.combat.Ataque;
import com.axeliscore.combat.Aviso;
import com.axeliscore.combat.Combate;
import com.axeliscore.combat.Despertar;
import com.axeliscore.combat.Fase;
import com.axeliscore.combat.Jefe;
import com.axeliscore.combat.Proporcional;
import com.axeliscore.fx.Fx;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * El Campanero de la Última Hora. La regla de la pelea es su reloj: cada tanto toca su campana (una onda que se salta) y se enciende una
 * hora, en el piso y en la carátula de su espalda. A las doce detiene el tiempo: o le rompen la campanada, o cae todo.
 * <ol>
 *     <li><b>Las horas</b>: tajos, estocada, campanadas y las manecillas de luz que barren la arena.</li>
 *     <li><b>La grieta</b> (66 %): tu eco repite tus pasos de hace cinco segundos y la hora robada te regresa a donde estabas.</li>
 *     <li><b>La última hora</b> (33 %): campanadas triples y manecillas que llueven.</li>
 * </ol>
 * Los tiempos de cada golpe son los de {@code herramientas/animar.py} (GOLPES).
 */
public class Campanero extends Jefe {
    private static final EntityDataAccessor<Integer> HORA = SynchedEntityData.defineId(Campanero.class, EntityDataSerializers.INT);
    /** ¿Está detenido el tiempo? */
    private static final EntityDataAccessor<Boolean> DETENIDO = SynchedEntityData.defineId(Campanero.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> QUEDAN = SynchedEntityData.defineId(Campanero.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<org.joml.Vector3f> CENTRO = SynchedEntityData.defineId(Campanero.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> RUMBO = SynchedEntityData.defineId(Campanero.class, EntityDataSerializers.FLOAT);

    static final int ORO = 0xFFFFB43A, AZUL = 0xFF6C93FF, ROJO = 0xFFFF5A2E;
    /** Cuántos ticks atrás camina el eco. */
    static final int ATRAS = 100;
    /** Las campanas de cristal que hay que romper a las doce en cada fase, y cuántos ticks hay para hacerlo. */
    static final int[] CRISTALES = {3, 4, 5}, PLAZO = {320, 400, 440};
    /** En qué tick de su entrada toca la campanada que cambia el mundo, y en cuál le revienta la grieta al cambiar de fase. */
    public static final int CAMPANADA_ENTRADA = 140, ESTALLA_FASE = 44;
    /** Minecraft no deja pasar de 1024 de vida: con esto, sus 1000 aguantan como 1800. */
    private static final float AGUANTE = 1000F / 1800F;
    private static final int CONGELA_EN = 40;

    private static Campanero c(Jefe j) {
        return (Campanero) j;
    }

    // ------------------------------------------------------------------ sus ataques

    private static final Ataque TAJO = new Ataque("tajo").clip("tajo").dura(68).golpe(49).distancia(0, 10F).peso(7).espera(30).despues(14).marca(true)
            .alEmpezar((j, o) -> c(j).turnos(o, 3, 13)).mientras((j, o, t) -> {
                if (t == 2 || t == 17) {
                    // cada golpe del combo es para alguien distinto (si hay varios)
                    c(j).encarar(c(j).turno(t == 2 ? 0 : 1, o), 60);
                    c(j).fijar(t == 2 ? 13 : 12);
                    Aviso.cono(j.level(), j.position(), j.getYRot(), 9.6F, 150, t == 2 ? 13 : 12).color(ORO).dano(j, j.dano(9)).empuje(0.7, 0.25)
                            .sonido("", 0, 0).particulas("").lanzar();
                } else if (t == 15 || t == 16) {
                    c(j).encarar(c(j).turno(1, o), 60);
                } else if (t == 29 || t == 30) {
                    c(j).encarar(c(j).turno(2, o), 60);
                } else if (t == 14 || t == 28) {
                    Combate.sonido(j.level(), j.position(), "campanero:tajo", 1.6F, t == 14 ? 1F : 0.88F);
                    c(j).avanzar(0.55);
                } else if (t == 31) {
                    c(j).encarar(c(j).turno(2, o), 90);
                    c(j).fijar(26);
                    Aviso.linea(j.level(), j.position(), j.getYRot(), 21F, 5F, 18).color(ROJO).dano(j, j.dano(14)).empuje(0.5, 0.6)
                            .sonido("", 0, 0).particulas("").lanzar();
                    Combate.sonido(j.level(), j.position(), "campanero:cargar", 1.2F, 0.9F);
                } else if (t == 49) {
                    Combate.sonido(j.level(), j.position(), "campanero:mandoble", 2F, 1F);
                    Vec3 f = Combate.adelante(j.getYRot());
                    Suceso.poner(j.level(), Suceso.GOLPE, j.position().add(f.scale(6)), 0, 34, 5F, 0, 0);
                    Suceso.poner(j.level(), Suceso.GRIETA, j.position().add(f.scale(3)), j.getYRot(), 54, 19F, j.getRandom().nextFloat() * 50, 0);
                    Fx.shakeNear(j, 32, 1.1F, 16);
                } else if (t == 51 || t == 53 || t == 55) {
                    // el corte sigue caminando por el piso y sale en luz
                    Suceso.poner(j.level(), Suceso.COLUMNA, j.position().add(Combate.adelante(j.getYRot()).scale(9 + (t - 51) * 2.6)), 0, 20, 9F + (t - 51), 1.5F, 0);
                }
            });
    private static final Ataque ESTOCADA = new Ataque("estocada").clip("estocada").dura(44).golpe(23).distancia(7F, 28F).peso(2).espera(110).despues(16)
            .marca(true).alEmpezar((j, o) -> {
                c(j).encarar(o, 360);
                c(j).fijar(40);
                Aviso.linea(j.level(), j.position(), j.getYRot(), 21F, 3.8F, 23).color(ROJO).dano(j, j.dano(12)).empuje(0.9, 0.45).sonido("", 0, 0)
                        .particulas("").lanzar();
                // la estocada se parte: una rama de luz para cada uno de los demás (si es uno solo, dos a los lados)
                c(j).ramas.clear();
                List<ServerPlayer> l = c(j).turnos(o, 4, 30);
                for (ServerPlayer p : l) {
                    float g = Combate.giro(j.position(), p.position());
                    if (p != o && Math.abs(Mth.wrapDegrees(g - j.getYRot())) > 14) {
                        c(j).ramas.add(g);
                    }
                }
                if (c(j).ramas.isEmpty()) {
                    c(j).ramas.add(j.getYRot() - 38);
                    c(j).ramas.add(j.getYRot() + 38);
                }
                for (float g : c(j).ramas) {
                    Aviso.linea(j.level(), j.position(), g, 18F, 2.4F, 26).color(ORO).dano(j, j.dano(9)).empuje(0.6, 0.4).sonido("", 0, 0).particulas("").lanzar();
                }
                Combate.sonido(j.level(), j.position(), "campanero:cargar", 1.6F, 0.75F);
            }).alGolpe((j, o) -> {
                Vec3 antes = j.position();
                j.move(MoverType.SELF, Combate.adelante(j.getYRot()).scale(c(j).hastaDonde(15)));
                Combate.sonido(j.level(), antes, "campanero:estocada", 2F, 1F);
                Suceso.poner(j.level(), Suceso.GRIETA, antes, j.getYRot(), 40, 20F, j.getRandom().nextFloat() * 50, 0);
                Suceso.poner(j.level(), Suceso.DESTELLO, j.position().add(Combate.adelante(j.getYRot()).scale(5)).add(0, 2.4, 0), 0, 10, 6F, 0, 0);
                for (float g : c(j).ramas) {
                    Suceso.poner(j.level(), Suceso.GRIETA, antes.add(Combate.adelante(g).scale(1.5)), g, 36, 16F, j.getRandom().nextFloat() * 50, 0);
                }
                Fx.shakeNear(j, 30, 0.8F, 12);
            });
    private static final Ataque CLAVAR = new Ataque("clavar").clip("clavar").dura(176).golpe(20).distancia(0, 18F).peso(3).espera(560).despues(20).marca(true)
            .alEmpezar((j, o) -> {
                c(j).alCentro();
                c(j).fijar(170);
                Aviso.circulo(j.level(), j.position(), 6.6F, 20).color(ORO).dano(j, j.dano(10)).empuje(1.1, 0.5).sonido("", 0, 0).particulas("").lanzar();
            })
            .alGolpe((j, o) -> {
                Combate.sonido(j.level(), j.position(), "campanero:clavar", 2.4F, 1F);
                Fx.shakeNear(j, 32, 1.1F, 18);
                Suceso.poner(j.level(), Suceso.GOLPE, j.position(), 0, 40, 6.6F, 0, 0);
                float hacia = o == null ? j.getYRot() : Combate.giro(j.position(), o.position());
                float sentido = j.getRandom().nextBoolean() ? 1 : -1;
                Suceso.poner(j.level(), Suceso.MANECILLAS, j.position(), hacia - 100 * sentido, 142, 1F, sentido, j.dano(9)).de(c(j));
            }).mientras((j, o, t) -> {
                if (t > 36 && t < 160 && (t - 36) % 11 == 0) {
                    Combate.sonido(j.level(), j.position(), (t - 36) / 11 % 2 == 0 ? "campanero:tic" : "campanero:tac", 2.2F, 0.8F);
                }
            });
    /** Gira dos vueltas con la manecilla extendida: la primera hacia uno, la segunda hacia otro. */
    private static final Ataque MOLINETE = new Ataque("molinete").clip("molinete").dura(54).golpe(17).distancia(0, 12F).peso(4).espera(150).despues(14).marca(true)
            .alEmpezar((j, o) -> {
                c(j).turnos(o, 2, 18);
                Combate.sonido(j.level(), j.position(), "campanero:cargar", 1.6F, 1F);
                Aviso.circulo(j.level(), j.position(), 8.6F, 17).color(ROJO).dano(j, j.dano(9)).empuje(0.8, 0.3).sonido("", 0, 0).particulas("").lanzar();
            }).mientras((j, o, t) -> {
                if (t == 13) {
                    Combate.sonido(j.level(), j.position(), "campanero:molinete", 2.4F, 1F);
                }
                LivingEntity q = c(j).turno(t < 24 ? 0 : 1, o);
                if (t > 12 && t < 36 && q != null) {
                    Vec3 d = q.position().subtract(j.position()).multiply(1, 0, 1);
                    if (d.lengthSqr() > 4 && (c(j).centro == null || j.position().add(d.normalize()).distanceTo(c(j).centro) < Campanero.LIMITE)) {
                        Vec3 v = d.normalize().scale(0.36);
                        j.move(MoverType.SELF, v);
                    }
                }
                if (t == 25 || t == 32) {
                    c(j).barrer(8.6, j.dano(9), "molinete");
                }
                if (t == 17 || t == 32) {
                    Suceso.poner(j.level(), Suceso.GOLPE, j.position(), 0, 30, t == 17 ? 5F : 7.5F, 0, 0);
                    Fx.shakeNear(j, 30, 0.7F, 12);
                }
            });
    /** Jala del cielo un péndulo enorme que corta la arena por una hora distinta en cada pase. Mientras, él sigue peleando. */
    private static final Ataque PENDULO = new Ataque("pendulo").clip("pendulo").dura(66).golpe(30).distancia(0, 44F).peso(3).espera(700).despues(20)
            .alEmpezar((j, o) -> Combate.sonido(j.level(), j.position(), "campanero:cargar", 2F, 0.7F)).alGolpe((j, o) -> {
                Combate.sonido(j.level(), j.position(), "campanero:pendulo_baja", 5F, 1F);
                Vec3 q = c(j).centro();
                float g = o == null ? j.getYRot() : Combate.giro(q, o.position());
                Suceso.poner(j.level(), Suceso.PENDULO, q, g, Suceso.PENDULO_BAJA + Suceso.PENDULO_PASO * Suceso.PENDULO_PASES + 26, 1F, 0, j.dano(12)).de(c(j));
                Suceso.poner(j.level(), Suceso.OLA_CIELO, q, 0, 90, 1F, 0, 0);
                Fx.shakeNear(j, 48, 0.9F, 20);
            });
    /** Llama a la Gran Campana: cae sobre uno, con una campana más chica para cada uno de los demás. La grande se queda repicando. */
    private static final Ataque REQUIEM = new Ataque("requiem").clip("requiem").dura(104).golpe(28).distancia(0, 44F).peso(3).espera(620).despues(16)
            .alGolpe((j, o) -> {
                Combate.sonido(j.level(), j.position(), "campanero:gran_campana_baja", 5F, 0.95F);
                Vec3 c = c(j).centro();
                List<ServerPlayer> l = c(j).turnos(o, 4, 44);
                Vec3 q = l.isEmpty() ? c : new Vec3(l.get(0).getX(), c.y, l.get(0).getZ());
                Suceso g = Suceso.poner(j.level(), Suceso.GRAN_CAMPANA, q, j.getRandom().nextFloat() * 360, Suceso.CAMPANA_CAE + Suceso.CAMPANA_TOCA * Suceso.CAMPANA_TOQUES + 34, 1F, 0, j.dano(16)).de(c(j))
                        .sigue(l.isEmpty() ? null : l.get(0), null);
                for (int i = 1; i < l.size(); i++) {
                    Suceso.poner(j.level(), Suceso.GRAN_CAMPANA, new Vec3(l.get(i).getX(), c.y, l.get(i).getZ()), i * 130F, Suceso.CAMPANA_CAE + 46, 0.58F, 0, j.dano(12)).de(c(j)).sigue(l.get(i), g);
                }
                Suceso.poner(j.level(), Suceso.OLA_CIELO, q, 0, 90, 1F, 0, 0);
            }).mientras((j, o, t) -> {
                if (t == 68) {
                    Fx.shakeNear(j, 40, 0.8F, 16);
                }
            });
    /**
     * La sentencia: alza su manecilla y la del mundo, de cincuenta bloques, se para en la orilla y se desploma sobre la arena. Tres cortes, cada uno
     * sobre alguien distinto; las heridas que dejan revientan después.
     */
    private static final Ataque SENTENCIA = new Ataque("sentencia").clip("sentencia").dura(136).golpe(14).distancia(0, 44F).peso(4).espera(680).despues(18)
            .alEmpezar((j, o) -> {
                c(j).turnos(o, 4, 44);
                Combate.sonido(j.level(), j.position(), "campanero:cargar", 3F, 0.6F);
            }).mientras((j, o, t) -> {
                if (t == 14 || t == 42 || t == 70) {
                    int i = (t - 14) / 28;
                    c(j).sentenciar(c(j).turno(i, o));
                    if (i == 2 && c(j).lista.size() > 3) {
                        c(j).sentenciar(c(j).lista.get(3));
                    }
                }
            });
    /** Hunde la manecilla en el centro: las doce horas del piso revientan por turnos. La aguja del cielo dice cuáles. */
    private static final Ataque HORAS = new Ataque("horas").clip("horas").dura(128).golpe(32).distancia(0, 44F).peso(3).espera(640).despues(18)
            .alEmpezar((j, o) -> {
                c(j).alCentro();
                c(j).fijar(124);
            }).alGolpe((j, o) -> {
                Combate.sonido(j.level(), j.position(), "campanero:clavar", 3F, 0.9F);
                Fx.shakeNear(j, 40, 1F, 20);
                Suceso.poner(j.level(), Suceso.GOLPE, j.position(), 0, 30, 4F, 0, 0);
                Suceso.poner(j.level(), Suceso.SECTORES, c(j).centro(), 0, 100, 1F, j.getRandom().nextInt(12), j.dano(13)).de(c(j));
            });
    /** Arranca los engranes del mundo: salen de la orilla y cruzan la arena rodando, primero dos y luego tres, atravesados. */
    private static final Ataque ENGRANES = new Ataque("engranes").clip("engranes").dura(72).golpe(34).distancia(0, 44F).peso(4).espera(560).despues(16)
            .mientras((j, o, t) -> {
                if (t == 20) {
                    Combate.sonido(j.level(), j.position(), "campanero:mandoble", 2.4F, 0.8F);
                    Suceso.poner(j.level(), Suceso.GOLPE, j.position(), 0, 30, 6F, 0, 0);
                    Fx.shakeNear(j, 40, 1F, 18);
                } else if (t == 34) {
                    c(j).turnos(o, 2, 44);
                    c(j).rodar(c(j).turno(0, o), 0, 2);
                } else if (t == 64) {
                    c(j).rodar(c(j).turno(1, o), 90, 3);
                }
            });
    /** No sale en la lista de ataques: la pide el reloj ({@link #elegir}). */
    private static final Ataque CAMPANADA = new Ataque("campanada").clip("campanada").dura(52).golpe(22).distancia(0, 64).espera(0).despues(12)
            .alGolpe((j, o) -> c(j).sonar(j.fase() + 1)).mientras((j, o, t) -> {
                int n = (t - 22) / 11;
                if (t > 22 && (t - 22) % 11 == 0 && n <= j.fase()) {
                    Combate.sonido(j.level(), j.position(), "campanero:campanada", 3F, 1.1F + 0.08F * n);
                    Suceso.poner(j.level(), Suceso.ONDA, j.position(), 0, 42, 1F, 0, j.dano(7)).de(c(j));
                }
            });
    private static final Ataque ECO = new Ataque("eco").clip("eco").dura(46).golpe(20).distancia(0, 36F).peso(3).espera(440).despues(12).alGolpe((j, o) -> {
        Combate.sonido(j.level(), j.position(), "campanero:eco", 2F, 1F);
        for (ServerPlayer p : c(j).rivales(40)) {
            Eco.soltar(c(j), p);
        }
    });
    private static final Ataque ROBO = new Ataque("robo").clip("robo").dura(42).golpe(22).distancia(0, 36F).peso(3).espera(300).despues(10).alGolpe((j, o) -> {
        Combate.sonido(j.level(), j.position(), "campanero:robo", 2F, 1F);
        for (ServerPlayer p : c(j).rivales(40)) {
            Vec3 q = Combate.alSuelo(j.level(), p.position());
            c(j).regresos.add(new Regreso(p.getUUID(), q, j.tickCount + 50));
            Suceso.poner(j.level(), Suceso.MARCA, q, 0, 50, 1.7F, 0, 0).de(c(j));
        }
    });
    private static final Ataque LLUVIA = new Ataque("lluvia").clip("eco").dura(74).golpe(20).distancia(0, 38F).peso(4).espera(260).despues(14).marca(true)
            .mientras((j, o, t) -> {
                if (t < 18 || t > 62 || t % 5 != 0) {
                    return;
                }
                for (ServerPlayer p : c(j).rivales(40)) {
                    Vec3 v = p.getDeltaMovement();
                    double r = j.getRandom().nextDouble() * 3.2, a = j.getRandom().nextDouble() * Math.PI * 2;
                    Vec3 q = Combate.alSuelo(j.level(), p.position().add(v.x * 9 + Math.cos(a) * r, 0.5, v.z * 9 + Math.sin(a) * r));
                    Aviso.circulo(j.level(), q, 2.4F, 20).color(ORO).dano(j, j.dano(7)).empuje(0.4, 0.3).sonido("campanero:tajo", 0.8F, 1.4F).particulas("").lanzar();
                    Suceso.poner(j.level(), Suceso.LANZA, q, j.getRandom().nextFloat() * 360, 34, 20F, 0, 0).de(c(j));
                }
                // y unas que caen por toda la arena, para nadie en especial
                double g = j.getRandom().nextDouble() * Math.PI * 2, d = 20 * Math.sqrt(j.getRandom().nextDouble());
                Vec3 q = Combate.alSuelo(j.level(), c(j).centro().add(Math.cos(g) * d, 0.5, Math.sin(g) * d));
                Aviso.circulo(j.level(), q, 2.4F, 20).color(ORO).dano(j, j.dano(7)).empuje(0.4, 0.3).sonido("campanero:tajo", 0.8F, 1.4F).particulas("").lanzar();
                Suceso.poner(j.level(), Suceso.LANZA, q, 0, 34, 20F, 0, 0).de(c(j));
            });
    /**
     * Las doce. En el tick 40 se congela todo y a él no le entra ningún golpe: del cielo bajan campanas de cristal y hay que romperlas, una tras
     * otra (la que brilla). Si se acaba el plazo, cae todo.
     */
    private static Ataque ultima(int fase) {
        return new Ataque("ultima" + (fase == 0 ? "" : "_" + (fase + 1))).clip("ultima" + (fase == 0 ? "" : "_" + (fase + 1))).dura(PLAZO[fase] + 100).golpe(CONGELA_EN)
                .distancia(0, 64).espera(0).despues(20)
                .alEmpezar((j, o) -> {
                    c(j).alCentro();
                    Combate.sonido(j.level(), j.position(), "campanero:congelar", 4F, 1.48F);
                })
                .alGolpe((j, o) -> c(j).detener()).mientras((j, o, t) -> c(j).durante(t));
    }

    private static final Ataque[] ULTIMAS = {ultima(0), ultima(1), ultima(2)};
    private static final Ataque ROTO = new Ataque("roto").clip("roto").dura(140).golpe(10).distancia(0, 64).espera(0).despues(20).alGolpe((j, o) -> {
        Combate.sonido(j.level(), j.position(), "campanero:mandoble", 2F, 0.7F);
        Fx.shakeNear(j, 24, 0.7F, 14);
    });
    private static final List<Ataque> SUELTOS = List.of(CAMPANADA, ULTIMAS[0], ULTIMAS[1], ULTIMAS[2], ROTO);

    private static final List<Fase> FASES = List.of(
            new Fase(1F).color(BossEvent.BossBarColor.YELLOW).nombre(Component.translatable("campanero.fase1")).musica("campanero:musica.1").caminar(1F)
                    .ataque(TAJO).ataque(ESTOCADA).ataque(CLAVAR).ataque(MOLINETE).ataque(PENDULO).dano(1.15F),
            new Fase(0.66F).color(BossEvent.BossBarColor.YELLOW).nombre(Component.translatable("campanero.fase2"))
                    .titulo(Component.translatable("campanero.fase2.titulo"), 0xFFB43A).subtitulo(Component.translatable("campanero.fase2.sub"))
                    .entrada("phase", 72).sonidoEntrada("campanero:fase").dano(1.35F).rapidez(1.25F).caminar(1.1F).aspecto(1).musica("campanero:musica.2")
                    .alEntrar(j -> c(j).estallar()).ataque(TAJO).ataque(ESTOCADA).ataque(CLAVAR).ataque(MOLINETE).ataque(PENDULO).ataque(REQUIEM).ataque(SENTENCIA).ataque(HORAS).ataque(ECO).ataque(ROBO),
            new Fase(0.33F).color(BossEvent.BossBarColor.RED).nombre(Component.translatable("campanero.fase3"))
                    .titulo(Component.translatable("campanero.fase3.titulo"), 0xFF6A2E).subtitulo(Component.translatable("campanero.fase3.sub"))
                    .entrada("phase", 72).sonidoEntrada("campanero:fase").dano(1.55F).rapidez(1.5F).caminar(1.25F).aspecto(2).musica("campanero:musica.3")
                    .alEntrar(j -> c(j).estallar()).ataque(TAJO).ataque(ESTOCADA).ataque(CLAVAR).ataque(MOLINETE).ataque(PENDULO).ataque(REQUIEM).ataque(SENTENCIA).ataque(HORAS).ataque(ENGRANES).ataque(ECO).ataque(ROBO).ataque(LLUVIA));

    private static final Despertar DESPERTAR = new Despertar("sleep", "awaken", 200).distancia(12F)
            .titulo(Component.translatable("entity.campanero.campanero"), Component.translatable("campanero.lema"), 0xFFB43A);
    private static final Proporcional PROPORCIONAL = new Proporcional();

    private record Regreso(UUID de, Vec3 a, int cuando) {
    }

    private final Map<UUID, ArrayDeque<double[]>> pasos = new HashMap<>();
    private final List<Regreso> regresos = new ArrayList<>();
    private int paraSonar = 90, desdeDespertar = -1, fogonazo = -1;
    /** Las campanas de cristal de estas doce, en el orden en que hay que romperlas. */
    private final List<Suceso> cristales = new ArrayList<>();
    private int siguiente, prenderEn;
    /** Los que entraron a la pelea: el reloj no los deja salir hasta que acabe. */
    private final java.util.Set<UUID> adentro = new java.util.HashSet<>();
    private Suceso caratula, cielo;
    /** El centro de su reloj: ahí despertó, y de ahí no se aleja. */
    private Vec3 centro;
    private int solo;
    private Reporte reporte;
    private float rumbo;
    private int fijo;
    /** La vida no baja de donde empieza la fase que sigue: ahí se detiene, y entra a la fase con esa vida completa. */
    private boolean golpeando, aFase;
    private String primero;
    /** De qué es el golpe que está por dar (para el reporte); null = del ataque que hace. */
    String por;
    /** (Pruebas) sin esto no vuelve a dormir aunque no haya con quién pelear. */
    public boolean conIA = true;
    /** Hasta dónde puede ir él, y desde dónde (y hasta dónde) el borde del reloj regresa a los que pelean. */
    static final double LIMITE = 17.5, BORDE = 22, PARED = 24.5;

    /** (Cliente) fuerza del fogonazo de la campana (baja solo) y el filo de la manecilla. */
    public float brillo;
    public int desdeDetenido = -1, desdeSuelto = 999;
    public Vec3 centroDetenido = Vec3.ZERO;

    public Campanero(EntityType<? extends PathfinderMob> t, Level l) {
        super(t, l);
        xpReward = 500;
        setMaxUpStep(1.1F);
    }

    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1000).add(Attributes.ARMOR, 8).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.FOLLOW_RANGE, 48);
    }

    /** Lo pone en el mundo (dormido: despierta al acercarse). */
    public static Campanero invocar(ServerLevel l, Vec3 p, float giro, boolean dormido) {
        Campanero j = new Campanero(CampaneroMod.CAMPANERO.get(), l);
        j.moveTo(p.x, p.y, p.z, giro, 0);
        j.yBodyRot = j.yHeadRot = giro;
        j.dormir(dormido);
        l.addFreshEntity(j);
        return j;
    }

    // ------------------------------------------------------------------ lo que se pregunta

    public int hora() {
        return entityData.get(HORA);
    }

    public void hora(int h) {
        entityData.set(HORA, Mth.clamp(h, 0, 12));
    }

    public boolean detenido() {
        return entityData.get(DETENIDO);
    }

    @Override
    protected List<Fase> fases() {
        return FASES;
    }

    @Override
    public boolean barraAxelis() {
        return true;
    }

    @Override
    protected Despertar despertar() {
        return DESPERTAR;
    }

    @Override
    public Proporcional proporcional() {
        return PROPORCIONAL;
    }

    @Override
    protected int ticksMuerte() {
        return 260;
    }

    @Override
    protected double alcanceCaminar() {
        return 4.5;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean causeFallDamage(float d, float m, DamageSource s) {
        return false;
    }

    @Override
    public Ataque buscarAtaque(String id) {
        if (id.equals("ultima")) {
            return ULTIMAS[Mth.clamp(fase(), 0, 2)];
        }
        for (Ataque a : SUELTOS) {
            if (a.id.equals(id)) {
                return a;
            }
        }
        return super.buscarAtaque(id);
    }

    /** Los jugadores con los que pelea. */
    List<ServerPlayer> rivales(double lejos) {
        List<ServerPlayer> l = new ArrayList<>();
        for (Player p : level().players()) {
            if (p instanceof ServerPlayer sp && sp.distanceTo(this) < lejos && Combate.blanco(this, sp)) {
                l.add(sp);
            }
        }
        return l;
    }

    // ------------------------------------------------------------------ a quién le toca

    /** Cuándo le tocó a cada quien por última vez, y a quiénes va el ataque de ahora. */
    private final Map<UUID, Integer> atendido = new HashMap<>();
    private final List<ServerPlayer> lista = new ArrayList<>();
    private final List<Float> ramas = new ArrayList<>();
    private boolean atacaba;
    /** A cuántos ataques le ha tocado a cada quien. */
    private final Map<UUID, Integer> veces = new HashMap<>();
    /** Hasta cuándo no le pega a nadie, y cuándo fue su último tick (en tiempo de verdad: al destrabarse, el servidor corre los ticks atrasados de golpe). */
    private long gracia, latido;

    /** Él escoge a quién: los instintos de siempre de Minecraft se quedan con el primero que ven (o con el último que les pegó). */
    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.removeAllGoals(g -> true);
    }

    /** Cuánto lleva sin tocarle a ese jugador. */
    private int esperando(Player p) {
        return Math.min(600, tickCount - atendido.getOrDefault(p.getUUID(), tickCount - 600));
    }

    /** El que lleva más tiempo sin que le toque (a iguales, el más cercano). */
    private ServerPlayer leToca(double lejos, List<ServerPlayer> menos) {
        ServerPlayer mejor = null;
        double m = 0;
        for (ServerPlayer p : rivales(lejos)) {
            double v = esperando(p) - p.distanceTo(this) * 2.5 + getRandom().nextDouble() * 20;
            if (!menos.contains(p) && (mejor == null || v > m)) {
                mejor = p;
                m = v;
            }
        }
        return mejor;
    }

    /** Cambia de objetivo cada que termina un ataque, si el que tenía ya no sirve o si lleva rato persiguiéndolo sin alcanzarlo. */
    private void apuntar() {
        boolean ataca = ataqueActual() != null;
        boolean sirve = getTarget() instanceof ServerPlayer p && p.isAlive() && p.level() == level() && p.distanceTo(this) < 52 && Combate.blanco(this, p);
        if (!sirve || !ataca && (atacaba || esperando((Player) getTarget()) > 90)) {
            ServerPlayer p = leToca(52, List.of());
            if (p != null) {
                atendido.put(p.getUUID(), tickCount);
                setTarget(p);
            } else if (!sirve) {
                setTarget(null);
            }
        }
        atacaba = ataca;
    }

    /** Hasta {@code n} jugadores para este ataque: primero el objetivo y luego los que llevan más tiempo esperando. A todos se les apunta su turno. */
    private List<ServerPlayer> turnos(LivingEntity o, int n, double lejos) {
        lista.clear();
        if (o instanceof ServerPlayer p && Combate.blanco(this, p)) {
            lista.add(p);
        }
        while (lista.size() < n) {
            ServerPlayer p = leToca(lejos, lista);
            if (p == null) {
                break;
            }
            lista.add(p);
        }
        for (ServerPlayer p : lista) {
            atendido.put(p.getUUID(), tickCount);
            if (p != o) {
                veces.merge(p.getUUID(), 1, Integer::sum);                     // al objetivo lo cuenta empezar()
            }
        }
        return List.copyOf(lista);
    }

    /** El que sigue en la lista (da la vuelta); si no hay lista, {@code si}. Se salta a los que ya murieron. */
    private LivingEntity turno(int i, LivingEntity si) {
        lista.removeIf(p -> !p.isAlive() || p.isRemoved());
        return lista.isEmpty() ? si : lista.get(i % lista.size());
    }

    /** Murió en la pelea: su reloj ya no lo retiene (si no, al reaparecer cerca lo regresaba a la arena, sin nada puesto). */
    void murio(ServerPlayer p) {
        adentro.remove(p.getUUID());
        pasos.remove(p.getUUID());
        regresos.removeIf(r -> r.de.equals(p.getUUID()));
        lista.remove(p);
    }

    @Override
    public void empezar(Ataque a, LivingEntity t) {
        if (t != null && !SUELTOS.contains(a)) {
            veces.merge(t.getUUID(), 1, Integer::sum);
        }
        super.empezar(a, t);
    }

    /** (Pruebas) A cuántos ataques le ha tocado. */
    public int veces(UUID u) {
        return veces.getOrDefault(u, 0);
    }

    /** (Pruebas) ¿Su reloj no lo deja salir? */
    public boolean retiene(UUID u) {
        return adentro.contains(u);
    }

    /** ¿El servidor se acaba de trabar? Entonces sus golpes no cuentan: nadie pudo moverse. */
    boolean enGracia() {
        return gracia != 0 && System.nanoTime() < gracia;
    }

    /** Si pasó más de un segundo entre dos ticks, el juego estuvo congelado para todos: dos segundos de gracia. */
    private void pulso() {
        long ya = System.nanoTime();
        if (latido != 0 && ya - latido > 1_000_000_000L && !dormido()) {
            gracia = ya + 2_000_000_000L;
            CampaneroMod.LOGGER.warn("CAMPANERO_TRABON el juego estuvo detenido {} ms (trabón o pausa): nadie recibe daño por dos segundos", (ya - latido) / 1_000_000L);
        }
        latido = ya;
    }

    /** Dónde estaba ese jugador hace cinco segundos: {x, y, z, giro}. */
    double[] pasado(UUID u) {
        ArrayDeque<double[]> d = u == null ? null : pasos.get(u);
        return d == null ? null : d.peekFirst();
    }

    // ------------------------------------------------------------------ el reloj

    @Override
    protected Ataque elegir(double d) {
        if (hora() >= 12) {
            return ULTIMAS[Mth.clamp(fase(), 0, 2)];
        }
        if (paraSonar <= 0) {
            paraSonar = new int[] {120, 95, 70}[Math.min(2, fase())];
            return CAMPANADA;
        }
        if (primero != null) {
            Ataque a = buscarAtaque(primero);                                  // cada fase se presenta con su ataque más grande
            primero = null;
            return a;
        }
        return super.elegir(d);
    }

    /** Una campanada: se enciende la hora que sigue y sale la primera onda. */
    private void sonar(int ondas) {
        if (reporte != null) {
            reporte.campanadas++;
        }
        hora(hora() + 1);
        Combate.sonido(level(), position(), "campanero:campanada", 4F, 0.84F + hora() * 0.022F);
        Suceso.poner(level(), Suceso.ONDA, position(), 0, 42, 1F, 0, dano(7)).de(this);
        Fx.shakeNear(this, 40, 0.7F, 16);
        Suceso.poner(level(), Suceso.OLA_CIELO, centro(), 0, 80, 1F, 0, 0);
        ponerCaratula();
        if (level() instanceof ServerLevel l) {
            Fx.rayosCerca(l, campana(), 48, 0x90FFC060, 24);
        }
    }

    Vec3 centro() {
        return centro == null ? position() : centro;
    }

    /** Ya eligió hacia dónde: no gira en tantos ticks (lo que se marca en el piso es por donde sale). */
    private void fijar(int ticks) {
        rumbo = getYRot();
        fijo = ticks;
    }

    /** Todo lo que esté a ese radio, parejo alrededor. */
    private void barrer(double r, float cuanto, String de) {
        for (ServerPlayer p : rivales(r + 1)) {
            if (p.position().subtract(position()).horizontalDistance() < r && Math.abs(p.getY() - getY()) < 3.5 && herir(p, cuanto, de)) {
                Combate.empujarDesde(p, position(), 0.9, 0.35);
            }
        }
    }

    /** Suelta {@code n} engranes: un carril por cada jugador que se pueda (sin encimarse), y los que sobren, donde haya más lugar. */
    private void rodar(LivingEntity o, float tuerce, int n) {
        Vec3 c = centro();
        float g = (o == null ? getYRot() : Combate.giro(c, o.position())) + 90 + tuerce;
        Vec3 f = Combate.adelante(g), lado = new Vec3(f.z, 0, -f.x);
        List<LivingEntity> l = new ArrayList<>();
        if (o != null) {
            l.add(o);
        }
        l.addAll(rivales(44));
        List<Double> van = new ArrayList<>();
        for (LivingEntity p : l) {
            double x = Mth.clamp(p.position().subtract(c).dot(lado), -14, 14);
            if (van.size() < n && van.stream().allMatch(y -> Math.abs(y - x) >= 7.5)) {
                van.add(x);
            }
        }
        while (van.size() < n) {
            double mejor = 0, lejos = -1;
            for (double x = -13; x <= 13; x += 1) {
                double d = 99;
                for (double y : van) {
                    d = Math.min(d, Math.abs(y - x));
                }
                if (d > lejos) {
                    lejos = d;
                    mejor = x;
                }
            }
            van.add(mejor);
        }
        for (int i = 0; i < n; i++) {
            boolean alReves = i % 2 == 1;
            Vec3 p = c.add(lado.scale(van.get(i))).add(f.scale(alReves ? 20 : -20));
            Suceso.poner(level(), Suceso.ENGRANE, p, alReves ? g + 180 : g, Suceso.ENGRANE_SALE + 68, 1F, 0, dano(12)).de(this);
        }
    }

    /** Para la manecilla del mundo en la orilla, apuntada a que pase por encima de él. */
    private void sentenciar(LivingEntity o) {
        Vec3 c = centro(), q = o == null ? c : o.position();
        double a = getRandom().nextDouble() * Math.PI * 2;
        Vec3 orilla = c.add(Math.cos(a) * 25, 0, Math.sin(a) * 25);
        if (orilla.distanceTo(q) < 14) {
            orilla = c.subtract(Math.cos(a) * 25, 0, Math.sin(a) * 25);        // nace del otro lado: que se vea venir
        }
        Suceso.poner(level(), Suceso.SENTENCIA, new Vec3(orilla.x, c.y, orilla.z), Combate.giro(orilla, q), Suceso.SENTENCIA_DURA, 1F, 0, dano(14)).de(this);
    }

    /** Más o menos dónde está su campana (en el servidor no hay huesos). */
    Vec3 campana() {
        return position().add(Combate.adelante(yBodyRot).scale(1.9)).add(0, 4.9, 0);
    }

    public void ponerCaratula() {
        if (caratula == null || caratula.isRemoved()) {
            caratula = Suceso.poner(level(), Suceso.CARATULA, centro == null ? position() : centro, 180F, 0, Suceso.RADIO, 0, 0).de(this);
        }
    }

    /** Da un paso en el tiempo y aparece en el centro de su reloj. */
    private void alCentro() {
        if (centro == null || position().distanceTo(centro) < 2) {
            return;
        }
        Suceso.poner(level(), Suceso.DESTELLO, position().add(0, 3, 0), 0, 14, 6F, 0, 0);
        teleportTo(centro.x, centro.y, centro.z);
        setDeltaMovement(Vec3.ZERO);
        Suceso.poner(level(), Suceso.DESTELLO, position().add(0, 3, 0), 0, 16, 7F, 0, 0);
        Combate.sonido(level(), position(), "campanero:regreso", 2.5F, 0.7F);
        encarar(getTarget(), 360);
    }

    /** Cuánto puede avanzar de frente sin salirse de su reloj. */
    private double hastaDonde(double quiere) {
        Vec3 f = Combate.adelante(getYRot());
        double d = quiere;
        while (centro != null && d > 2 && position().add(f.scale(d)).distanceTo(centro) > LIMITE) {
            d -= 0.5;
        }
        return d;
    }

    /**
     * El borde del reloj no deja salir a los que pelean: primero un empujón hacia adentro, y quien lo pase (con una perla, volando, cayéndose)
     * vuelve a la arena. Dura lo que dura la pelea.
     */
    private void borde() {
        for (ServerPlayer p : rivales(160)) {
            double dx = centro.x - p.getX(), dz = centro.z - p.getZ(), d = Math.sqrt(dx * dx + dz * dz), y = p.getY() - centro.y;
            if (d < BORDE && Math.abs(y) < 8) {
                adentro.add(p.getUUID());
            }
            if (!adentro.contains(p.getUUID())) {
                continue;
            }
            if (d > PARED || y < -4 || y > 24) {
                double k = Math.min(d, 18.5) / Math.max(d, 0.01);
                Suceso.poner(level(), Suceso.DESTELLO, p.position().add(0, 1, 0), 0, 12, 3F, 0, 0);
                if (p.isPassenger()) {
                    p.stopRiding();
                }
                p.stopFallFlying();
                p.teleportTo(centro.x - dx * k, centro.y + 0.1, centro.z - dz * k);
                p.setDeltaMovement(Vec3.ZERO);
                p.fallDistance = 0;
                p.hurtMarked = true;
                Combate.sonido(level(), p.position(), "campanero:regreso", 1.4F, 1.1F);
                Fx.flash(p, 0x60FFD890, 8);
                Suceso.poner(level(), Suceso.DESTELLO, p.position().add(0, 1, 0), 0, 14, 3F, 0, 0);
                continue;
            }
            if (d > BORDE) {
                Vec3 v = p.getDeltaMovement();
                double f = 0.35 + (d - BORDE) * 0.07;
                p.setDeltaMovement(dx / d * f, Math.max(v.y, p.onGround() ? 0.22 : v.y), dz / d * f);
                p.hurtMarked = true;
                if (tickCount % 8 == 0) {
                    Suceso.poner(level(), Suceso.DESTELLO, p.position().add(-dx / d, 1, -dz / d), 0, 12, 2.4F, 0, 0);
                }
            }
        }
    }

    /** Si ya no queda nadie con quién pelear (murieron o se fueron), se cura, regresa a su lugar y vuelve a dormir. */
    private void descansar() {
        if (reporte != null) {
            reporte.salir(this, "sin_rivales");
            reporte = null;
        }
        solo = 0;
        hora(0);
        adentro.clear();
        quitarCristales(false);
        regresos.clear();
        pasos.clear();
        paraSonar = 90;
        entityData.set(DETENIDO, false);
        setTarget(null);
        setHealth(getMaxHealth());
        forzarFase(0);
        if (caratula != null) {
            caratula.discard();
            caratula = null;
        }
        alCentro();
        getNavigation().stop();
        dormir(true);
    }

    /** Dónde está el centro de su reloj (lo sabe también el cliente), o null si todavía no despierta. */
    public Vec3 centroReloj() {
        org.joml.Vector3f v = entityData.get(CENTRO);
        return v.lengthSquared() < 1.0E-6F ? null : new Vec3(v);
    }

    /** Hacia dónde miraba al despertar: los escenarios se acomodan con eso. */
    public float rumboReloj() {
        return entityData.get(RUMBO);
    }

    private int ultimoEco, faseVista = -1;

    /** Al cambiar de fase (o al morir) se apagan sus ataques que sigan en el aire, y nadie recibe un golpe mientras mira. */
    private void limpiarArena() {
        for (Suceso s : level().getEntitiesOfClass(Suceso.class, getBoundingBox().inflate(70, 50, 70))) {
            if (s.ataca(this)) {
                s.discard();
            }
        }
        for (ServerPlayer p : rivales(64)) {
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 90, 4, false, false, false));
        }
    }

    /** El cambio de fase lo decide el Core en cuanto la vida llega al límite: aquí solo se recoge la arena. */
    @Override
    protected void cambiarFase(int n) {
        aFase = false;
        if (detenido()) {
            romper();
        }
        limpiarArena();
        super.cambiarFase(n);
    }

    private void estallar() {
        fogonazo = 44;
        fijo = 0;
        quitarCristales(false);
        primero = fase() == 1 ? "requiem" : "sentencia";
        hora(Math.min(hora(), 7));
        if (cielo != null) {
            cielo.estado(Suceso.ROTAS);
        }
        entityData.set(DETENIDO, false);
    }

    /** Las doce en punto. */
    private void detener() {
        quitarCristales(false);
        if (reporte != null) {
            reporte.doce++;
        }
        ponerCaratula();
        entityData.set(DETENIDO, true);
        Combate.sonido(level(), position(), "campanero:ultima", 5F, 1F);
        Fx.shakeNear(this, 64, 1.2F, 30);
        int f = Mth.clamp(fase(), 0, 2), n = CRISTALES[f];
        cielo = Suceso.poner(level(), Suceso.CIELO, position(), 0, PLAZO[f], Suceso.RADIO, getRandom().nextFloat() * 100, 0).de(this);
        // las campanas de cristal: cada una lejos de la que sigue
        float g = getRandom().nextFloat() * 360, paso = (n == 3 ? 125 : n == 4 ? 98 : 76) * (getRandom().nextBoolean() ? 1 : -1);
        for (int i = 0; i < n; i++) {
            Vec3 p = centro().add(Combate.adelante(g + i * paso).scale(14.5));
            cristales.add(Suceso.poner(level(), Suceso.CRISTAL, p, g + i * paso + 180, PLAZO[f] + 60, i, n, 0).de(this));
        }
        siguiente = 0;
        prenderEn = tickCount + 26;
        entityData.set(QUEDAN, n);
        if (f > 0) {
            // el segundero no se detiene: barre el piso mientras corres (se salta)
            Suceso.poner(level(), Suceso.SEGUNDERO, centro(), g + 180 + paso / 2, PLAZO[f] - 20, paso > 0 ? 1 : -1, f == 1 ? 2.3F : 3.1F, dano(6)).de(this);
        }
        for (ServerPlayer p : rivales(64)) {
            Fx.titleAxelis(p, Component.translatable("campanero.ultima.titulo"), Component.translatable("campanero.ultima.sub"), 0xFFD27A);
        }
    }

    private void durante(int t) {
        int cae = CONGELA_EN + PLAZO[Mth.clamp(fase(), 0, 2)], falta = cae - t;
        if (!detenido()) {
            return;
        }
        // el tic-tac se acelera en los últimos cinco segundos
        if (t > CONGELA_EN && falta > 0 && t % (falta < 100 ? 10 : 20) == 0) {
            Combate.sonido(level(), position(), t / 10 % (falta < 100 ? 2 : 4) == 0 ? "campanero:tic" : "campanero:tac", 3F, 0.55F + 0.65F * (1 - falta / (float) (cae - CONGELA_EN)));
        }
        if (prenderEn > 0 && tickCount >= prenderEn && siguiente < cristales.size()) {
            prenderEn = 0;
            cristales.get(siguiente).estado(Suceso.VIDAS_CRISTAL | Suceso.PRENDIDO);
            Combate.sonido(level(), cristales.get(siguiente).position(), "campanero:cristal_prende", 4F, 1F + siguiente * 0.08F);
        }
        if (t >= cae) {
            // mientras más campanas le hayas roto, menos pega
            float pega = 17 * (0.5F + 0.5F * quedan() / CRISTALES[Mth.clamp(fase(), 0, 2)]);
            quitarCristales(true);
            entityData.set(DETENIDO, false);
            if (cielo != null) {
                cielo.estado(Suceso.CAEN);
            }
            Combate.sonido(level(), position(), "campanero:ultima", 5F, 0.8F);
            Fx.shakeNear(this, 64, 1.5F, 40);
            Suceso.poner(level(), Suceso.DESTELLO, position().add(0, 2, 0), 0, 30, 17F, 0, 0);
            Suceso.poner(level(), Suceso.COLUMNA, position(), 0, 44, 34F, 3F, 0);
            Suceso.poner(level(), Suceso.ONDA, position(), 0, 42, 1F, 0, 0);
            for (ServerPlayer p : rivales(40)) {
                Fx.flash(p, 0xC0FFE6B0, 20);
                herir(p, pega, "las_doce");
                Combate.empujarDesde(p, position(), 1.2, 0.6);
            }
            hora(0);
        }
    }

    /** Una campana de cristal se rompió: se prende la que sigue; con la última, se rompe la campanada. */
    void cristalRoto(Suceso s) {
        entityData.set(QUEDAN, Math.max(0, entityData.get(QUEDAN) - 1));
        siguiente = Math.max(siguiente, cristales.indexOf(s) + 1);
        if (siguiente >= cristales.size()) {
            if (detenido()) {
                romper();
            }
        } else {
            prenderEn = tickCount + 5;
        }
    }

    private void quitarCristales(boolean caen) {
        for (Suceso s : cristales) {
            if (!s.isRemoved()) {
                s.apagar(caen);
            }
        }
        cristales.clear();
        prenderEn = 0;
        entityData.set(QUEDAN, 0);
    }

    /** Cuántas campanas de cristal quedan por romper (0 si no son las doce). */
    public int quedan() {
        return entityData.get(QUEDAN);
    }

    /** (Pruebas) La campana de cristal a la que ahora se le puede pegar, o null. */
    public Suceso cristalListo() {
        for (Suceso s : cristales) {
            if (!s.isRemoved() && (s.estado() & Suceso.PRENDIDO) != 0) {
                return s;
            }
        }
        return null;
    }

    /** (Pruebas) Rompe todas de una vez. */
    public void romperCristales() {
        for (Suceso s : List.copyOf(cristales)) {
            s.reventar();
        }
    }

    private void romper() {
        if (reporte != null) {
            reporte.rotas++;
        }
        quitarCristales(false);
        entityData.set(DETENIDO, false);
        if (cielo != null) {
            cielo.estado(Suceso.ROTAS);
        }
        hora(0);
        Combate.sonido(level(), position(), "campanero:romper", 4F, 1F);
        Suceso.poner(level(), Suceso.DESTELLO, campana(), 0, 26, 13F, 0, 0);
        Suceso.poner(level(), Suceso.ONDA, position(), 0, 42, 1F, 0, 0).de(this);
        Fx.shakeNear(this, 48, 1.1F, 22);
        for (ServerPlayer p : rivales(48)) {
            Fx.flash(p, 0xA0FFF2D0, 14);
        }
        empezar(ROTO, getTarget());
    }

    /** Un golpe suyo, apuntado en el reporte con su nombre. Devuelve si entró. */
    boolean herir(LivingEntity p, float cuanto, String de) {
        float antes = p.getHealth() + p.getAbsorptionAmount();
        por = de;
        boolean si = Combate.danar(p, Combate.fuente(level(), this), cuanto);
        por = null;
        if (si && reporte != null) {
            reporte.golpe(de, antes - p.getHealth() - p.getAbsorptionAmount(), !p.isAlive());
        }
        return si;
    }

    /** Los golpes que dan los avisos del Core (tajos, estocada, lluvia...) se apuntan aquí; los demás, en {@link #herir}. */
    @Override
    public void alPegar(LivingEntity p, DamageSource s, float n) {
        if (por == null && reporte != null) {
            Ataque a = ataqueActual();
            reporte.golpe(a == null ? "otro" : a.id, p.getMaxHealth() * PROPORCIONAL.parte(n, p.getArmorValue(), (float) p.getAttributeValue(Attributes.ARMOR_TOUGHNESS)), !p.isAlive());
        }
    }

    @Override
    public boolean hurt(DamageSource s, float n) {
        golpeando = !s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
        try {
            return super.hurt(s, n);
        } finally {
            golpeando = false;
        }
    }

    /** Un golpe no se lleva parte de la fase que sigue. */
    @Override
    public void setHealth(float v) {
        if (golpeando && !level().isClientSide() && fase() + 1 < FASES.size()) {
            float piso = getMaxHealth() * FASES.get(fase() + 1).desde;
            if (v <= piso) {
                v = piso;
                aFase = true;
            }
        }
        super.setHealth(v);
    }

    /** Qué parte de la vida de ESTA fase le queda (0..1): es lo que enseña su barra. */
    public float vidaDeFase() {
        int f = fase();
        float arriba = FASES.get(f).desde, abajo = f + 1 < FASES.size() ? FASES.get(f + 1).desde : 0;
        return Mth.clamp((getHealth() / getMaxHealth() - abajo) / (arriba - abajo), 0, 1);
    }

    /** Sin el cuadrito de vida al mirarlo de cerca. */
    @Override
    public void axInfo(com.axeliscore.ui.InfoCard card, boolean detail) {
        card.title = null;
    }

    /** Su barra la dibuja {@code client/Barra}. */
    @Override
    public boolean barraPropia() {
        return true;
    }

    @Override
    public float alRecibirDano(DamageSource s, float n) {
        if (aFase) {
            return 0;
        }
        n = super.alRecibirDano(s, n);
        if (!s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            n *= AGUANTE;
        }
        Ataque a = ataqueActual();
        if (n > 0 && a == ROTO) {
            return n * 1.5F;
        }
        if (detenido() && !s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // con el tiempo detenido no le entra nada: hay que romper las campanas
            if (n > 0 && tickCount - ultimoEco > 6) {
                ultimoEco = tickCount;
                Vec3 p = s.getSourcePosition() == null ? campana() : position().add(0, 2.6, 0).add(s.getSourcePosition().subtract(position()).multiply(1, 0, 1).normalize().scale(1.9));
                Suceso.poner(level(), Suceso.DESTELLO, p, 0, 10, 3.2F, 0, 0);
                Combate.sonido(level(), p, "campanero:cristal_apagado", 1.6F, 0.7F);
                if (s.getEntity() instanceof ServerPlayer p2) {
                    p2.displayClientMessage(Component.translatable("campanero.ultima.protegido").withStyle(net.minecraft.ChatFormatting.AQUA), true);
                }
            }
            return 0;
        }
        return n;
    }

    // ------------------------------------------------------------------ cada tick

    @Override
    public void despertarAhora() {
        boolean d = dormido();
        super.despertarAhora();
        if (d && !level().isClientSide()) {
            desdeDespertar = 0;
            centro = position();
            entityData.set(CENTRO, centro.toVector3f());
            entityData.set(RUMBO, yBodyRot);
            adentro.clear();
            solo = 0;
            reporte = new Reporte(level().getGameTime());
        }
    }

    @Override
    public void aiStep() {
        if (!level().isClientSide()) {
            pulso();
            if (conIA && !isNoAi() && !dormido() && !isDeadOrDying()) {
                apuntar();
            }
        }
        super.aiStep();
        if (level().isClientSide()) {
            enCliente();
            return;
        }
        if (isDeadOrDying()) {
            return;
        }
        if (desdeDespertar >= 0) {
            desdeDespertar++;
            if (desdeDespertar == 2) {
                Combate.sonido(level(), position(), "campanero:despertar", 4F, 1F);
            } else if (desdeDespertar == 21) {
                Combate.sonido(level(), position(), "campanero:lejana", 3F, 1F);
            } else if (desdeDespertar == 46) {
                // colgaba en el aire: cae con los dos pies
                Combate.sonido(level(), position(), "campanero:clavar", 3F, 0.8F);
                Combate.sonido(level(), position(), "campanero:cae", 3F, 0.9F);
                Suceso.poner(level(), Suceso.GOLPE, position(), 0, 40, 5F, 0, 0);
                Fx.shakeNear(this, 40, 0.8F, 14);
            } else if (desdeDespertar == 72) {
                Combate.sonido(level(), position(), "campanero:cargar", 2F, 0.8F);
                Fx.shakeNear(this, 40, 0.3F, 12);
            } else if (desdeDespertar == 100) {
                // arranca la manecilla y la hace girar
                Combate.sonido(level(), position(), "campanero:mandoble", 3F, 0.9F);
                Suceso.poner(level(), Suceso.GOLPE, position().add(Combate.adelante(getYRot()).scale(4)), 0, 30, 3.5F, 0, 0);
                Fx.shakeNear(this, 40, 0.6F, 12);
            } else if (desdeDespertar == 108 || desdeDespertar == 116) {
                Combate.sonido(level(), position(), "campanero:molinete", 2.4F, desdeDespertar == 108 ? 1F : 1.15F);
            } else if (desdeDespertar == CAMPANADA_ENTRADA) {
                Suceso.poner(level(), Suceso.GOLPE, position(), 0, 40, 8F, 0, 0);

                Combate.sonido(level(), position(), "campanero:ultima", 6F, 1F);
                Combate.sonido(level(), position(), "minecraft:block.bell.use", 4F, 0.5F);
                Suceso.poner(level(), Suceso.ONDA, position(), 0, 42, 1F, 0, 0).de(this);
                Suceso.poner(level(), Suceso.OLA_CIELO, position(), 0, 120, 1F, 1F, 0);
                Suceso.poner(level(), Suceso.DESTELLO, campana(), 0, 26, 12F, 0, 0);
                Fx.shakeNear(this, 40, 1F, 24);
                ponerCaratula();
                desdeDespertar = -1;
            }
        }
        if (fogonazo >= 0 && --fogonazo == 0) {
            Suceso.poner(level(), Suceso.DESTELLO, campana(), 0, 22, 11F, 0, 0);
            Suceso.poner(level(), Suceso.COLUMNA, position(), 0, 40, 26F, 2.4F, 0);
            Suceso.poner(level(), Suceso.ONDA, position(), 0, 42, 1F, 0, 0).de(this);
            Fx.shakeNear(this, 48, 1.1F, 26);
            fogonazo = -1;
        }
        if (fijo > 0) {
            fijo--;
            setYRot(rumbo);
            yBodyRot = yHeadRot = yBodyRotO = yRotO = rumbo;
        }
        if (!dormido()) {
            if (centro == null) {
                centro = position();
                entityData.set(CENTRO, centro.toVector3f());
                entityData.set(RUMBO, yBodyRot);
            }
            borde();                                                           // aunque ya no lo vea: nadie se va a media pelea
            if (getTarget() != null) {
                paraSonar--;
                if (ataqueActual() == null && position().distanceTo(centro) > LIMITE + 4) {
                    alCentro();
                }
            }
            solo = rivales(48).isEmpty() ? solo + 1 : 0;
            if (solo > 240 && !isNoAi() && conIA) {
                descansar();
                return;
            }
        }
        for (Player p : level().players()) {
            if (p.distanceTo(this) < 56) {
                ArrayDeque<double[]> d = pasos.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
                d.addLast(new double[] {p.getX(), p.getY(), p.getZ(), p.getYRot()});
                while (d.size() > ATRAS) {
                    d.removeFirst();
                }
            }
        }
        regresos.removeIf(r -> {
            if (tickCount < r.cuando) {
                return false;
            }
            if (level().getPlayerByUUID(r.de) instanceof ServerPlayer p && Combate.blanco(this, p)) {
                Suceso.poner(level(), Suceso.DESTELLO, p.position().add(0, 1, 0), 0, 12, 2.5F, 0, 0);
                p.teleportTo(r.a.x, r.a.y, r.a.z);
                p.setDeltaMovement(Vec3.ZERO);
                p.hurtMarked = true;
                Combate.sonido(level(), r.a, "campanero:regreso", 1.5F, 1F);
                Fx.flash(p, 0x707EA0FF, 10);
                Suceso.poner(level(), Suceso.DESTELLO, r.a.add(0, 1, 0), 0, 14, 3F, 0, 0);
                Aviso.circulo(level(), r.a, 3.2F, 20).color(AZUL).dano(this, dano(11)).empuje(0.5, 0.5).sonido("campanero:mandoble", 1.2F, 1.3F).particulas("").lanzar();
                Suceso.poner(level(), Suceso.LANZA, r.a, 0, 34, 20F, 1F, 0).de(this);
            }
            return true;
        });
    }

    /** Gira hacia su objetivo, como mucho {@code max} grados. */
    private void encarar(LivingEntity o, float max) {
        if (o == null) {
            return;
        }
        float y = Mth.approachDegrees(getYRot(), Combate.giro(position(), o.position()), max);
        setYRot(y);
        yBodyRot = yHeadRot = y;
    }

    private void avanzar(double f) {
        Vec3 v = Combate.adelante(getYRot()).scale(f);
        setDeltaMovement(getDeltaMovement().add(v.x, 0, v.z));
    }

    @Override
    public void die(DamageSource s) {
        super.die(s);
        if (!level().isClientSide()) {
            entityData.set(DETENIDO, false);
            quitarCristales(false);
            limpiarArena();
            hora(12);
            if (reporte != null) {
                reporte.salir(this, "lo_vencieron");
                reporte = null;
            }
            Combate.sonido(level(), position(), "campanero:ultimo_golpe", 5F, 1F);
            for (ServerPlayer p : rivales(64)) {
                Fx.flash(p, 0xD0FFF2D0, 16);
            }
            Fx.shakeNear(this, 48, 1.2F, 24);
            if (cielo != null) {
                cielo.estado(Suceso.ROTAS);
            }
        }
    }

    @Override
    protected void tickDeath() {
        super.tickDeath();
        if (level().isClientSide()) {
            return;
        }
        int t = deathTime;
        if (t == 64) {
            Combate.sonido(level(), position(), "campanero:cae", 4F, 1F);
            Suceso.poner(level(), Suceso.GOLPE, position(), 0, 30, 4F, 0, 0);
            Fx.shakeNear(this, 40, 0.9F, 16);
        } else if (t == 88 || t == 106 || t == 120) {
            Combate.sonido(level(), position(), "campanero:romper", 3F, t == 88 ? 0.7F : t == 106 ? 0.8F : 0.92F);
            Suceso.poner(level(), Suceso.DESTELLO, campana().add(0, -2.5, 0), 0, 9, 2.6F + (t - 88) * 0.04F, 0, 0);
            Fx.shakeNear(this, 40, 0.5F, 10);
        }
        // las horas corren al revés mientras sostiene su campana
        if (t >= 76 && t <= 138) {
            hora(12 - (t - 76) / 5);
        }
        if (t == 140) {
            Combate.sonido(level(), position(), "campanero:muerte", 7F, 1F);
            Suceso.poner(level(), Suceso.DESTELLO, position().add(0, 4.5, 0), 0, 40, 24F, 0, 0);
            Suceso.poner(level(), Suceso.COLUMNA, position(), 0, 110, 60F, 4.6F, 0);
            Suceso.poner(level(), Suceso.ONDA, position(), 0, 44, 1F, 0, 0);
            Suceso.poner(level(), Suceso.GOLPE, position(), 0, 44, 10F, 0, 0);
            Suceso.poner(level(), Suceso.OLA_CIELO, position(), 0, 150, 1F, 2F, 0);
            Fx.shakeNear(this, 64, 1.9F, 46);
        } else if (t == 206) {
            Combate.sonido(level(), position(), "campanero:final", 6F, 1F);
            Suceso.poner(level(), Suceso.OLA_CIELO, position(), 0, 150, 1F, 2F, 0);
        }
    }

    // ------------------------------------------------------------------ cliente

    /** Sin el polvito gris de Minecraft al desaparecer: él se va en luz. */
    @Override
    public void handleEntityEvent(byte id) {
        if (id != 60) {
            super.handleEntityEvent(id);
        }
    }

    /** (Cliente) Cuánto de su luz ya se prendió (al despertar). */
    public float prende(float pt) {
        return dormido() ? 0 : Mth.clamp((despiertoHace + pt - 20) / 16F, 0, 0.45F) + Mth.clamp((despiertoHace + pt - 66) / 14F, 0, 0.55F);
    }

    /** (Cliente) Ticks desde que despertó (mucho, si ya estaba despierto cuando lo vimos). */
    public int despiertoHace = 9999;
    private boolean vistoDormido;

    private void enCliente() {
        if (dormido()) {
            vistoDormido = true;
            despiertoHace = 0;
        } else if (vistoDormido) {
            vistoDormido = false;
            despiertoHace = 0;
            com.campanero.client.Cinta.entrada(this);
        } else {
            despiertoHace++;
        }
        if (deathTime == 1) {
            com.campanero.client.Cinta.salida(this);
        }
        if (faseVista >= 0 && fase() > faseVista && !dormido() && deathTime == 0 && despiertoHace > 20 && tickCount > 40) {
            com.campanero.client.Cinta.cambio(this);
        }
        faseVista = fase();
        brillo *= 0.86F;
        if (detenido()) {
            if (desdeDetenido < 0) {
                centroDetenido = position().add(0, 4.5, 0);
            }
            desdeDetenido++;
            desdeSuelto = 0;
        } else {
            desdeSuelto++;
            if (desdeSuelto > 30) {
                desdeDetenido = -1;
            }
        }
    }

    @Override
    public void axAnimate(AnimHost h, float pt) {
        if (axDeath(h, "action")) {
            return;
        }
        if (dormido()) {
            Clip q = h.clip("sleep");
            if (q != null) {
                h.animator().play("action", q, 0F, 1F, false);
            }
            h.data.put("dormia", true);
            return;
        }
        if (h.data.remove("dormia") != null) {
            h.animator().stop("action", 0.4F);
        }
        axActions(h, n -> "action");
        axHurt(h, "action");
        axMove(h, 0.35F, 99F, 2.3F, 1F);
    }

    @Override
    public void axPose(AnimHost h, Pose pose, float pt) {
        int ho = com.campanero.client.Trucos.horas >= 0 ? com.campanero.client.Trucos.horas : hora();
        if (com.campanero.client.Trucos.manecilla >= 0) {
            int m = h.geo().bone("horario");
            if (m >= 0) {
                pose.setRot(m, 0, 0, com.campanero.client.Trucos.manecilla);
            }
        }
        for (int i = 1; i <= 12; i++) {
            ocultar(h, pose, "hora_on_" + i, i > ho);
            ocultar(h, pose, "hora_" + i, i <= ho);
        }
        var act = h.animator().get("action");
        if (deathTime <= 0 && !dormido() && (act == null || !act.playing())) {
            axLook(h, pose, pt, "campana", "torso", 0.35F);
        }
        com.campanero.client.Fisica.mover(this, h, pose, pt);
    }

    private static void ocultar(AnimHost h, Pose p, String hueso, boolean si) {
        int b = h.geo().bone(hueso);
        if (b >= 0) {
            p.hide(b, si);
        }
    }

    @Override
    public void axEvent(AnimHost h, String layer, Clip clip, Clip.Event e) {
        super.axEvent(h, layer, clip, e);
        if (!"timeline".equals(e.kind)) {
            return;
        }
        switch (e.value) {
            case "campanada", "congela", "fase", "estalla", "golpe", "sector" -> brillo = 1.8F;
            case "cruje", "abre", "llama", "jala", "pisa", "arranca_piso", "clavar" -> brillo = 1.0F;
            case "toque" -> brillo = 0.5F;
            case "apunta", "eco", "robo" -> brillo = 0.7F;
            case "paso" -> level().playLocalSound(getX(), getY(), getZ(), net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
                    new net.minecraft.resources.ResourceLocation(CampaneroMod.MODID, "paso")), net.minecraft.sounds.SoundSource.HOSTILE, 0.9F,
                    0.9F + getRandom().nextFloat() * 0.2F, false);
            default -> {
            }
        }
        com.campanero.client.Chispas.evento(this, e.value);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(HORA, 0);
        entityData.define(DETENIDO, false);
        entityData.define(QUEDAN, 0);
        entityData.define(CENTRO, new org.joml.Vector3f());
        entityData.define(RUMBO, 0F);
    }
}
