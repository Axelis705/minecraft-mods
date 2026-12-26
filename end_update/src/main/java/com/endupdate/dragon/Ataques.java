package com.endupdate.dragon;

import com.axeliscore.combat.Ataque;
import com.axeliscore.combat.Aviso;
import com.axeliscore.combat.Combate;
import com.axeliscore.combat.Jefe;
import com.axeliscore.fx.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Lo que hace el dragón de pie. El daño se lee sobre 20 (20 = toda la vida): con la mejor armadura entra la mitad. Los rápidos quitan
 * poco; los que tardan, mucho.
 */
final class Ataques {
    static final int HIELO = 0xFF38B6FF, BRASA = 0xFFFF2F5E;

    private Ataques() {
    }

    /** El color de sus marcas en el piso. */
    static int marca(com.axeliscore.combat.Jefe j) {
        return 0xFFA63DFF;
    }

    /** Dos zarpazos seguidos, uno por lado: casi no avisa y quita poco. */
    static final Ataque ZARPAZO = new Ataque("zarpazo").clip("zarpazo").dura(28).golpe(9).distancia(0, 11).peso(5).espera(36).despues(14)
            .alEmpezar((j, t) -> {
                for (int i = 0; i < 2; i++) {
                    Aviso.cono(j.level(), j.position(), j.getYRot() + (i == 0 ? 24 : -24), 11F, 64, 10 + i * 9).encendido().color(marca(j)).dano(j, j.dano(5)).empuje(0.6, 0.2)
                            .sonido("end_update:dragon.zarpa", 1.4F, 0.9F + i * 0.12F).particulas("crit").temblor(0.2F).lanzar();
                    Efecto.tajo((Guardian) j, j.position(), 9 + i * 9, j.getYRot() + (i == 0 ? 24 : -24), i);
                }
            });

    static final Ataque MORDIDA = new Ataque("mordida").clip("mordida").dura(32).golpe(16).distancia(0, 14).peso(3).espera(80).despues(26)
            .alEmpezar((j, t) -> {
                Aviso.cono(j.level(), j.position(), j.getYRot(), 13.5F, 40, 17).encendido().color(BRASA).dano(j, j.dano(13)).empuje(1.0, 0.35)
                        .sonido("end_update:dragon.muerde", 2F, 1F).particulas("crit").temblor(0.6F).lanzar();
                Efecto.tajo((Guardian) j, j.position(), 15, j.getYRot(), 2);
            });

    static final Ataque COLETAZO = new Ataque("coletazo").clip("coletazo").dura(38).golpe(21).distancia(0, 14).peso(2).espera(130).despues(26)
            .alEmpezar((j, t) -> {
                Vec3 c = j.position().add(Combate.adelante(j.getYRot()).scale(-3));
                Aviso.anillo(j.level(), c, 14F, 3.5F, 22).alto(1.0).encendido().color(marca(j)).dano(j, j.dano(11)).empuje(1.6, 0.5).sonido("end_update:dragon.cola", 2.4F, 1F).particulas("cloud")
                        .temblor(0.7F).lanzar();
                Efecto.tajo((Guardian) j, c, 17, j.getYRot(), 3);
            });

    static final Ataque ALETAZO = new Ataque("aletazo").clip("aletazo").dura(36).golpe(20).distancia(4, 22).peso(2).espera(180).despues(20)
            .alEmpezar((j, t) -> Aviso.cono(j.level(), j.position(), j.getYRot(), 22F, 90, 20).encendido().color(HIELO).dano(j, j.dano(4)).empuje(2.6, 0.75)
                    .sonido("end_update:dragon.aleteo", 4F, 0.85F).particulas("cloud").temblor(0.4F).lanzar());

    /** Su fuego: barre de lado a lado y deja el piso ardiendo. Un pilar o una pared lo detienen. */
    static final Ataque LLAMARADA = new Ataque("llamarada").clip("aliento").dura(74).golpe(20).distancia(6, 26).peso(3).espera(220).despues(30)
            .alEmpezar((j, t) -> {
                Combate.sonido(j.level(), j.position(), "end_update:dragon.grunido", 3F, 1.2F);
                Aviso.cono(j.level(), j.position(), j.getYRot(), 22F, 74, 22).encendido().color(marca(j)).lanzar();
            })
            .mientras((j, t, k) -> ((Guardian) j).llamarada(k));

    /** Fase 2: usa la cadena como látigo. */
    static final Ataque LATIGAZO = new Ataque("latigazo").clip("latigazo").dura(40).golpe(22).distancia(5, 25).peso(3).espera(110).despues(24)
            .alEmpezar((j, t) -> {
                for (int i = -1; i <= 1; i++) {
                    Aviso.linea(j.level(), j.position(), j.getYRot() + i * 24, 25F, 2.8F, 23 + Math.abs(i) * 6).encendido().color(0xFFFFA22E).dano(j, j.dano(12))
                            .empuje(1.0, 0.6).sonido("end_update:cadena.latigo", 2.4F, 1F).particulas("crit").temblor(0.6F).lanzar();
                    Efecto.latigo((Guardian) j, j.position(), 23 + Math.abs(i) * 6, j.getYRot() + i * 24, 25F);
                }
            });

    /** Un pisotón y brotan hileras de cristales que se alejan de él: hay que meterse entre dos. */
    static final Ataque ESPINAS = new Ataque("espinas").clip("pisoton").dura(44).golpe(18).distancia(0, 24).peso(3).espera(170).despues(28)
            .alGolpe((j, t) -> {
                Guardian g = (Guardian) j;
                Fx.shakeNear(j, 60, 0.9F, 16);
                Combate.sonido(j.level(), j.position(), "end_update:dragon.pisoton", 4F, 0.9F);
                Efecto.choque((Guardian) j, Combate.alSuelo(j.level(), j.position().add(0, 1, 0)), 11F);
                int brazos = j.fase() >= 3 ? 9 : 7;
                float giro = j.getYRot() + j.getRandom().nextFloat() * 40;
                for (int b = 0; b < brazos; b++) {
                    Vec3 d = Combate.adelante(giro + b * 360F / brazos);
                    for (int i = 0; i < 8; i++) {
                        Vec3 p = Combate.alSuelo(j.level(), j.position().add(d.scale(5 + i * 2.7)).add(0, 2.5, 0));
                        int ticks = 14 + i * 4;
                        Efecto.espina(g, p, ticks, 2.6F + j.getRandom().nextFloat() * 1.6F);
                        Aviso.circulo(j.level(), p, 1.45F, ticks).encendido().color(HIELO).dano(j, j.dano(14)).empuje(0.4, 0.75).sonido("", 0, 1).particulas("").lanzar();
                    }
                }
            });

    /** Fase 3: ruge y salen anillos por el piso; se esquivan saltando. */
    static final Ataque RUGIDO = new Ataque("rugido").clip("rugido").dura(66).golpe(16).distancia(0, 34).peso(2).espera(260).despues(30)
            .alGolpe((j, t) -> {
                Combate.sonido(j.level(), j.position(), "end_update:dragon.rugido", 6F, 1F);
                Fx.shakeNear(j, 70, 0.9F, 44);
            })
            .mientras((j, t, k) -> {
                if (k == 18 || k == 34 || k == 50) {
                    Efecto.onda((Guardian) j, Combate.alSuelo(j.level(), j.position().add(0, 1, 0)), 0.62F, 34F, 9);
                    Combate.sonido(j.level(), j.position(), "end_update:nova.onda", 2F, 1.2F);
                }
            });

    /** ¿Hay algo que tape entre ese punto y el jugador? (se miran varios puntos de su cuerpo: basta con uno a la vista) */
    static boolean aLaVista(ServerLevel l, Vec3 desde, Player p, double... alturas) {
        for (double h : alturas) {
            Vec3 a = p.position().add(0, h, 0);
            var c = l.clip(new ClipContext(desde, a, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (c.getType() == HitResult.Type.MISS || c.getLocation().distanceToSqr(a) < 0.04) {
                return true;
            }
        }
        return false;
    }

    /** Le hace daño a quien esté pegado a la recta entre dos puntos. */
    static void alLargo(Guardian g, Vec3 a, Vec3 b, double ancho, float dano) {
        Vec3 d = b.subtract(a);
        double l2 = Math.max(1.0E-6, d.lengthSqr());
        for (Player p : g.level().players()) {
            if (!Combate.blanco(g, p)) {
                continue;
            }
            Vec3 m = p.position().add(0, 0.9, 0);
            double k = Math.max(0, Math.min(1, m.subtract(a).dot(d) / l2));
            if (a.add(d.scale(k)).distanceTo(m) < ancho) {
                g.pegar(p, dano);
            }
        }
    }

    static void agujas(Guardian g, ServerLevel l, int cuantas) {
        for (Player p : l.players()) {
            if (!Combate.blanco(g, p) || Math.hypot(p.getX(), p.getZ()) > 100) {
                continue;
            }
            for (int i = 0; i < cuantas; i++) {
                double a = g.getRandom().nextDouble() * Math.PI * 2, r = i == 0 ? 0 : 2.5 + g.getRandom().nextDouble() * 8;
                Vec3 q = Combate.alSuelo(l, p.position().add(Math.cos(a) * r, 2, Math.sin(a) * r));
                // se le forman en las alas, uno tras otro, y salen volando hacia ahí
                int ticks = 40 - g.fase() * 3 + i * 5;
                Efecto.aguja(g, q, ticks, 5F + g.getRandom().nextFloat() * 2.5F);
                Aviso.circulo(l, q, 2.4F, ticks).encendido().color(marca(g)).dano(g, g.dano(8)).empuje(0.6, 0.3).sonido("", 0, 1).particulas("").lanzar();
            }
        }
    }
}
