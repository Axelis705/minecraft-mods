package com.axeliscore.combat;

import com.axeliscore.character.Coloso;
import com.axeliscore.character.CoreMob;
import com.axeliscore.plat.Plat;
import com.axeliscore.registry.CoreEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * (Pruebas) Comprueba los {@link Moldes} uno por uno con el Coloso de muestra y un blanco quieto: que cada molde le pegue al blanco,
 * que la embestida y el salto muevan al jefe y que invocar traiga ayudantes. {@code /axeliscore combate moldes}; el resultado queda
 * en {@link #resultado} y en el registro ({@code AXCORE_MOLDES ok=7/7}).
 */
public final class MoldesPrueba {
    private static final String[] NOMBRES = {"circulo", "cono", "anillo", "abanico", "embestida", "salto", "invocar"};
    private static final double[] DISTANCIA = {3.0, 3.5, 4.5, 10, 9, 9, 6};
    private static final int ESPERA = 80, PASO = 70, REVISAR = 60;

    /** "" mientras no termina; al terminar "7/7" (o cuántos pasaron y cuáles fallaron). */
    public static volatile String resultado = "";

    private static ServerLevel nivel;
    private static Coloso jefe;
    private static CoreMob blanco;
    private static Vec3 origen;
    private static int reloj = -1;
    private static boolean enganchado;
    private static final List<String> fallan = new ArrayList<>();

    private MoldesPrueba() {
    }

    /** Empieza la prueba en {@code centro} (necesita unos 12 bloques de suelo plano hacia el sur). */
    public static boolean empezar(ServerLevel l, Vec3 centro) {
        if (CoreEntities.COLOSO == null || reloj >= 0) {
            return false;
        }
        nivel = l;
        origen = new Vec3(centro.x, Combate.suelo(l, centro), centro.z);
        jefe = Plat.create(CoreEntities.COLOSO.get(), l);
        blanco = Plat.create(CoreEntities.BESTIA.get(), l);
        if (jefe == null || blanco == null) {
            return false;
        }
        jefe.moveTo(origen.x, origen.y, origen.z, 0, 0);
        jefe.dormir(false);
        l.addFreshEntity(jefe);
        blanco.moveTo(origen.x, origen.y, origen.z + 9, 180, 0);
        blanco.setNoAi(true);
        l.addFreshEntity(blanco);
        fallan.clear();
        resultado = "";
        reloj = 0;
        if (!enganchado) {
            enganchado = true;
            com.axeliscore.AxelisCore.onServerTick(s -> tick());
        }
        return true;
    }

    private static void tick() {
        if (reloj < 0) {
            return;
        }
        int t = reloj++ - ESPERA;
        if (t < 0) {
            return;
        }
        int paso = t / PASO, en = t % PASO;
        if (paso >= NOMBRES.length || jefe == null || !jefe.isAlive() || blanco == null || !blanco.isAlive()) {
            terminar(paso);
            return;
        }
        if (en == 0) {
            // cada molde empieza igual: el jefe en su sitio mirando al sur y el blanco, con toda su vida, a la distancia de ese molde
            jefe.moveTo(origen.x, origen.y, origen.z, 0, 0);
            jefe.setDeltaMovement(Vec3.ZERO);
            jefe.setHealth(jefe.getMaxHealth());
            blanco.moveTo(origen.x, origen.y, origen.z + DISTANCIA[paso], 180, 0);
            blanco.setDeltaMovement(Vec3.ZERO);
            blanco.setHealth(blanco.getMaxHealth());
            Plat.sinInvulnerable(blanco);
            jefe.empezar(Moldes.muestra(NOMBRES[paso]), blanco);
        } else if (en == REVISAR) {
            String n = NOMBRES[paso];
            boolean pego = blanco.getHealth() < blanco.getMaxHealth();
            boolean movio = jefe.position().distanceTo(origen) > 3;
            boolean ok = switch (n) {
                case "embestida", "salto" -> pego && movio;
                case "invocar" -> ayudantes() >= 3;
                default -> pego;
            };
            if (!ok) {
                fallan.add(n + "(pego=" + pego + ",movio=" + movio + ")");
            }
        }
    }

    private static int ayudantes() {
        List<Mob> l = nivel.getEntitiesOfClass(Mob.class, jefe.getBoundingBox().inflate(32), e -> e.getType() == CoreEntities.GELATINA.get());
        l.forEach(Mob::discard);
        return l.size();
    }

    private static void terminar(int hechos) {
        reloj = -1;
        if (hechos < NOMBRES.length) {
            fallan.add("se cortó en " + NOMBRES[Math.min(hechos, NOMBRES.length - 1)]);
        }
        if (jefe != null) {
            jefe.discard();
        }
        if (blanco != null) {
            blanco.discard();
        }
        String r = (NOMBRES.length - fallan.size()) + "/" + NOMBRES.length + (fallan.isEmpty() ? "" : " fallan=" + fallan);
        com.axeliscore.AxelisCore.LOGGER.info("AXCORE_MOLDES ok={}", r);
        resultado = r;
    }
}
