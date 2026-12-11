package com.harvestcrops.client;

import com.axeliscore.arma.ArmaDef;
import com.axeliscore.arma.client.ArmasCliente;
import com.axeliscore.cine.client.CamaraCine;
import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.client.Screens;
import com.axeliscore.test.ClientTest;
import com.harvestcrops.HarvestCrops;
import com.harvestcrops.arma.ArmasGranja;
import com.harvestcrops.enemigo.Plaga;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * (Cliente) La prueba con fotos (cliente-core.yml con mod=harvest_crops): arma una granja, fotografía la campana, el panel con el
 * contador, la pantalla con sus pestañas, los cuatro cuervos de cerca, cada arma en primera persona (y algunas apuntando, disparando y
 * recargando), una oleada de verdad, un cuervo derribado a tiros (y las monedas que da) y lo que pasa si se comen todo.
 */
public final class PruebaCliente {
    private static final String M = HarvestCrops.MODID;
    private static final double OY = -60;
    private static int dineroAntes;

    private PruebaCliente() {
    }

    private static int dinero() {
        return Nbt.i(ClientData.player(M), "dinero");
    }

    private static int plagasCerca() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return 0;
        }
        double x = mc.player.getX(), y = mc.player.getY(), z = mc.player.getZ();
        return mc.level.getEntitiesOfClass(Plaga.class, new AABB(x - 40, y - 40, z - 40, x + 40, y + 40, z + 40), e -> e.isAlive()).size();
    }

    private static com.harvestcrops.tienda.Camioneta camioneta() {
        var mc = Minecraft.getInstance();
        var l = mc.level.getEntitiesOfClass(com.harvestcrops.tienda.Camioneta.class, mc.player.getBoundingBox().inflate(120), e -> e.isAlive());
        return l.isEmpty() ? null : l.get(0);
    }

    private static com.harvestcrops.tienda.Vendedor vendedor() {
        var mc = Minecraft.getInstance();
        var l = mc.level.getEntitiesOfClass(com.harvestcrops.tienda.Vendedor.class, mc.player.getBoundingBox().inflate(120), e -> e.isAlive());
        return l.isEmpty() ? null : l.get(0);
    }

    public static void registrar() {
        ClientTest.scenario(M, t -> {
            t.add("preparar", 2500, () -> {
                t.cmd("gamemode survival @a");
                t.cmd("difficulty easy");
                t.cmd("time set 6000");
                t.cmd("weather clear");
                t.cmd("gamerule doDaylightCycle false");
                t.cmd("gamerule doWeatherCycle false");
                t.cmd("gamerule doMobSpawning false");
                t.cmd("kill @e[type=!player]");
                t.cmd("effect give @a resistance 99999 4 true");
                t.cmd("effect give @a saturation 99999 1 true");
                t.cmd("reload");
            });
            t.add("comando", 1500, () -> {
                t.cmd(M);
                t.cmd("execute as @p run " + M + " campo 0 -60 0 8");   // como el jugador: queda de la granja (le llegan los avisos)
                t.cmd(M + " calma 300");
                // Odelín llega solo a los que ya tienen granja: para las fotos de la granja todavía no (luego se le llama)
                t.cmd("execute as @p run " + M + " historia 5");
            });
            t.add("hud", 300, () -> t.hud(false));
            // ---------------------------------------------------------------- la granja y la campana
            // la granja nace sola con los cultivos (sin campana): la zona se marca con lucecitas
            t.photo("granja", 2500, () -> t.lookFrom(7.5, OY + 6, 15.5, 0.5, OY, -3));
            // ---------------------------------------------------------------- la temporada empieza: el panel con el contador
            t.add("temporada", 400, () -> {
                t.hud(true);
                t.cmd(M + " temporada");
            });
            t.photo("hud_calma", 2200, () -> t.lookFrom(3.5, OY, 3.5, 0.5, OY + 0.5, -4));
            t.photo("borde_zona", 1800, () -> t.lookFrom(0.5, OY, 6.5, 0.5, OY, 12));
            // ---------------------------------------------------------------- lejos de la granja: el panel chiquito y el aviso encima de un cofre
            t.add("lejos", 2500, () -> {
                t.cmd(M + " tiempo 50");
                t.lookFrom(90.5, OY, 0.5, 110, OY + 1, 0.5);
            });
            t.photo("hud_lejos", 1200, () -> {
            });
            t.photo("aviso_inventario", 1200, () -> Screens.open(new net.minecraft.client.gui.screens.inventory.InventoryScreen(Minecraft.getInstance().player)));
            t.add("cerrar_inventario", 400, Screens::close);
            // ---------------------------------------------------------------- Odelín: llega corriendo, saluda y grita
            t.add("odelin_llama", 300, () -> {
                t.cmd("execute as @p run " + M + " historia 0");
                t.lookFrom(-6.5, OY, 6.5, 0.5, OY + 1, 0.5);
            });
            t.add("odelin_viene", 400, () -> t.cmd("execute as @p run " + M + " odelin"));
            t.photo("odelin_llega", 2200, () -> {
            });
            // llega y grita (sin abrir nada); el cuadro sale cuando le hablan
            t.waitFor("odelin llega y grita", 15000, () -> com.harvestcrops.client.Gritos.activo() && Screens.current() == null);
            t.add("odelin_habla", 2500, () -> t.cmd("execute as @p run " + M + " odelin hablar"));
            t.waitFor("odelin platica", 8000, () -> Screens.current() != null);
            t.photo("odelin_dialogo", 900, () -> {
            });
            t.add("odelin_cierra", 400, Screens::close);
            t.add("odelin_cerca", 900, () -> {
                t.cmd("tp @e[type=" + M + ":odelin] 0.5 -60 3.5 180 0");
                t.lookFrom(0.5, OY, 6.2, 0.5, OY + 1.4, 3.5);
            });
            t.photo("odelin", 1200, () -> {
            });
            t.add("odelin_grita", 300, () -> t.cmd("execute as @p run " + M + " grito odelin.grito.atacan.1"));
            t.photo("odelin_grito", 1500, () -> {
            });
            t.add("odelin_checa", 200, () -> t.check(com.harvestcrops.client.Gritos.activo(), "salió el grito de Odelín"));
            t.add("volver", 2000, () -> {
                t.cmd("execute as @p run " + M + " historia 5");   // (que ya no salgan diálogos en las fotos que siguen)
                t.cmd(M + " tiempo 300");
                t.lookFrom(3.5, OY, 3.5, 0.5, OY + 0.5, -4);
            });
            // ---------------------------------------------------------------- la camioneta de "???": llega, se estaciona y abre su puesto
            t.waitFor("llega la camioneta", 90000, () -> camioneta() != null);
            t.add("camioneta_viene", 100, () -> {
                var c = camioneta();
                t.lookFrom(c.getX() + 12, OY + 3, c.getZ() + 12, c.getX(), OY + 1, c.getZ());
            });
            t.photo("camioneta_llega", 2500, () -> {
            });
            t.waitFor("se estaciona y abre", 40000, () -> vendedor() != null);
            t.add("camioneta_ver", 2200, () -> {
                var c = camioneta();
                Vec3 atras = Vec3.directionFromRotation(0, c.getYRot()).scale(-8);
                Vec3 lado = new Vec3(-atras.z, 0, atras.x).normalize().scale(4);
                t.lookFrom(c.getX() + atras.x + lado.x, OY + 1, c.getZ() + atras.z + lado.z, c.getX(), OY + 1.6, c.getZ());
            });
            t.photo("camioneta", 1200, () -> {
            });
            t.add("puesto_ver", 1500, () -> {
                var v = vendedor();
                Vec3 f = Vec3.directionFromRotation(0, v.getYRot()).scale(3.2);
                t.lookFrom(v.getX() + f.x, OY, v.getZ() + f.z, v.getX(), v.getY() + 1.5, v.getZ());
            });
            t.photo("vendedor", 1200, () -> {
            });
            t.add("camioneta_lado", 1500, () -> {
                var c = camioneta();
                Vec3 f = Vec3.directionFromRotation(0, c.getYRot());
                Vec3 lado = new Vec3(-f.z, 0, f.x).scale(9);
                t.lookFrom(c.getX() + lado.x + f.x * 2, OY + 2, c.getZ() + lado.z + f.z * 2, c.getX(), OY + 1.2, c.getZ());
            });
            t.photo("camioneta_lado", 1200, () -> {
            });
            t.add("volver_campo", 1200, () -> t.lookFrom(3.5, OY, 3.5, 0.5, OY + 0.5, -4));
            // ---------------------------------------------------------------- la pantalla de la campana
            t.photo("pantalla_granja", 1400, () -> {
                CampanaScreen s = new CampanaScreen();
                Screens.open(s);
                s.pestana(0, null);
            });
            t.photo("pantalla_armeria", 900, () -> {
                if (Screens.current() instanceof CampanaScreen s) {
                    s.pestana(1, "pistola");
                }
            });
            t.photo("pantalla_armeria_2", 700, () -> {
                if (Screens.current() instanceof CampanaScreen s) {
                    s.pestana(1, "tirachinas");
                }
            });
            t.photo("pantalla_mejoras", 900, () -> {
                if (Screens.current() instanceof CampanaScreen s) {
                    s.pestana(2, "tirachinas");
                }
            });
            t.add("cerrar", 500, Screens::close);
            // ---------------------------------------------------------------- los cuervos, quietos en el aire, de cerca
            t.add("cuervos", 1500, () -> {
                t.hud(false);
                t.cmd(M + " cuervo comun -3 -58 -5 0");
                t.cmd(M + " cuervo ladron -1 -58 -5 0");
                t.cmd(M + " cuervo blindado 1 -58 -5 0");
                t.cmd(M + " cuervo cuervito 3 -58 -5 0");
            });
            t.photo("cuervos", 1200, () -> t.lookFrom(0.5, OY, 1.5, 0.5, OY + 2.3, -4.5));
            t.photo("cuervo_comun", 900, () -> t.lookFrom(-2.5, OY, -1.0, -2.5, OY + 2.4, -4.5));
            t.photo("cuervo_ladron", 900, () -> t.lookFrom(-0.5, OY, -1.0, -0.5, OY + 2.4, -4.5));
            t.photo("cuervo_blindado", 900, () -> t.lookFrom(1.5, OY, -1.0, 1.5, OY + 2.4, -4.5));
            t.photo("cuervito", 900, () -> t.lookFrom(3.5, OY, -1.6, 3.5, OY + 2.3, -4.5));
            t.photo("cuervos_lado", 900, () -> t.lookFrom(-6.5, OY, -2.5, 0.5, OY + 2.2, -5));
            t.add("quitar", 600, () -> t.cmd(M + " matar"));
            // ---------------------------------------------------------------- el Rey Cuervo (quieto para la foto y luego peleando)
            t.add("rey", 1500, () -> t.cmd(M + " jefe 0"));
            t.photo("rey_cuervo", 1500, () -> t.lookFrom(0.5, OY, 2.5, 0.5, OY + 6.8, -6.5));
            t.photo("rey_cuervo_lado", 900, () -> t.lookFrom(-7.5, OY, -2.5, 0.5, OY + 6.8, -6.5));
            t.add("rey_quitar", 900, () -> t.cmd(M + " matar"));
            t.add("rey_pelea", 3500, () -> {
                t.hud(true);
                t.cmd(M + " jefe");
                t.lookFrom(0.5, OY, 6.5, 0.5, OY + 5, -4);
            });
            t.photo("rey_pelea", 2500, () -> {
            });
            t.photo("rey_pelea_2", 3000, () -> {
            });
            // sus ataques nuevos (con una cámara fija de lado): el ventarrón (cono azul que avienta) y el pico atorado en la tierra
            t.add("rey_camara", 300, () -> {
                // en el mundo plano de la prueba a veces salen slimes que empujan al jugador: fuera
                t.cmd("gamerule doMobSpawning false");
                t.cmd("kill @e[type=minecraft:slime]");
                CamaraCine.fija(new Vec3(14.5, OY + 6, 14.5), new Vec3(0.5, OY + 3, 0.5), 20F);
            });
            t.add("rey_ventarron", 100, () -> t.cmd(M + " ataque ventarron"));
            t.photo("rey_ventarron", 800, () -> {
            });
            t.add("rey_atorado", 1800, () -> t.cmd(M + " ataque atorado"));
            t.photo("rey_atorado", 1000, () -> {
            });
            t.add("rey_camara_fin", 300, CamaraCine::cortar);
            t.add("rey_fin", 1500, () -> t.cmd(M + " matar"));
            t.add("sin_hud_otra_vez", 300, () -> t.hud(false));
            // ---------------------------------------------------------------- el Espantapájaros Maldito (jefe de la oleada 10)
            // quieto (sin IA) en el centro, mirando al sur: de cerca y cada animación
            t.add("espantajo", 1500, () -> {
                t.cmd("kill @e[type=minecraft:slime]");
                t.cmd(M + " espantajo quieto 0");
                // sale en el centro de la zona; para las fotos, al centro del campo de prueba
                t.cmd("tp @e[type=" + M + ":espantajo] 0.5 -60 0.5 0 0");
                t.lookFrom(0.5, OY, 8.5, 0.5, OY + 2.2, 0.5);
            });
            t.photo("espantajo", 900, () -> {
            });
            t.photo("espantajo_lado", 900, () -> t.lookFrom(-6.5, OY, 5.5, 0.5, OY + 2.0, 0.5));
            t.add("espantajo_frente", 400, () -> t.lookFrom(0.5, OY, 8.5, 0.5, OY + 2.2, 0.5));
            for (String[] p : new String[][] {{"guadanazo", "700"}, {"lanzar", "520"}, {"raices", "800"}, {"absorber", "1500"}, {"gigante", "1350"},
                    {"aturdido", "900"}, {"risa", "600"}, {"brotar", "350"}, {"emerger", "1500"}, {"salto", "650"}}) {
                t.photo("espantajo_" + p[0], Long.parseLong(p[1]), () -> t.cmd(M + " espantajo pose " + p[0]));
                t.add("espantajo_" + p[0] + "_termina", 1400, () -> {
                });
            }
            t.add("espantajo_quitar", 1200, () -> t.cmd(M + " matar"));
            // peleando de verdad: dormido en el centro, sale de la tierra al ver al jugador (letrero con su nombre)
            t.add("espantajo_pelea", 300, () -> {
                t.hud(true);
                t.lookFrom(0.5, OY, 11.5, 0.5, OY + 1.6, 0.5);
                t.cmd("kill @e[type=minecraft:slime]");
                t.cmd(M + " espantajo");
                t.cmd("tp @e[type=" + M + ":espantajo] 0.5 -60 0.5 0 0");
            });
            t.photo("espantajo_sale", 1300, () -> {
            });
            t.photo("espantajo_titulo", 900, () -> {
            });
            // cada ataque a la fuerza, visto desde arriba y de lado (el jugador sigue parado frente a él, con resistencia)
            t.add("espantajo_camara", 1200, () -> CamaraCine.fija(new Vec3(11.5, OY + 7, 15.5), new Vec3(0.5, OY + 1, 4), 80F));
            for (String[] a : new String[][] {{"lanzar", "750"}, {"raices", "1000"}, {"guadanazo", "700"}, {"salto", "1000"}}) {
                t.add("ataque_" + a[0], 100, () -> t.cmd(M + " ataque " + a[0]));
                t.photo("espantajo_ataque_" + a[0], Long.parseLong(a[1]), () -> {
                });
                t.add("ataque_" + a[0] + "_termina", 1500, () -> {
                });
            }
            // fase 2: brotan los señuelos (y el hilo de luz de cada uno hasta él)
            t.add("espantajo_fase2", 100, () -> t.cmd(M + " fase 1"));
            t.photo("espantajo_fase2", 900, () -> {
            });
            t.photo("espantajo_senuelos", 1800, () -> {
            });
            t.add("ataque_bajo_tierra", 100, () -> t.cmd(M + " ataque bajo_tierra"));
            t.photo("espantajo_bajo_tierra", 1900, () -> {
            });
            t.photo("espantajo_brota", 1100, () -> {
            });
            t.add("ataque_absorber", 1500, () -> t.cmd(M + " ataque absorber"));
            t.photo("espantajo_absorbe", 1600, () -> {
            });
            t.add("ataque_aturdido", 100, () -> t.cmd(M + " ataque aturdido"));
            t.photo("espantajo_aturdido", 800, () -> {
            });
            // fase 3: la calabaza gigante
            t.add("espantajo_fase3", 2500, () -> t.cmd(M + " fase 2"));
            t.photo("espantajo_fase3", 1500, () -> {
            });
            t.add("ataque_gigante", 300, () -> t.cmd(M + " ataque gigante"));
            t.photo("espantajo_gigante", 1300, () -> {
            });
            t.photo("espantajo_gigante_vuela", 800, () -> {
            });
            t.photo("espantajo_gigante_cae", 1300, () -> {
            });
            t.add("espantajo_muere", 1500, () -> t.cmd(M + " matar"));
            t.photo("espantajo_cae", 1300, () -> {
            });
            t.add("espantajo_fin", 2500, CamaraCine::cortar);
            t.add("sin_hud_otra_vez_2", 300, () -> t.hud(false));
            // ---------------------------------------------------------------- las defensas
            t.add("defensas", 1500, () -> {
                t.cmd(M + " defensa espantapajaros 3 -60 -3");
                t.cmd(M + " defensa torreta_resortera -3 -60 -3");
                t.cmd(M + " defensa torreta_ballesta -3 -60 3");
                t.cmd(M + " defensa torreta_ametralladora 3 -60 3");
                t.cmd(M + " defensa mortero_papas 0 -60 5");
            });
            t.photo("defensas", 1500, () -> t.lookFrom(0.5, OY + 3, 10.5, 0.5, OY, 0.5));
            t.photo("espantapajaros", 900, () -> t.lookFrom(3.5, OY, -0.6, 3.5, OY + 1.2, -2.5));
            t.photo("torreta_ametralladora", 900, () -> t.lookFrom(5.4, OY, 5.4, 3.5, OY + 0.6, 3.5));
            t.photo("torretas_lado", 900, () -> t.lookFrom(-6.5, OY + 1, 0.5, -2.5, OY + 0.5, 0.5));
            t.photo("pantalla_defensas", 1200, () -> {
                t.hud(true);
                CampanaScreen s = new CampanaScreen();
                Screens.open(s);
                s.pestana(3, null);
            });
            t.add("cerrar_defensas", 400, Screens::close);
            // ---------------------------------------------------------------- cada arma en primera persona
            t.add("con_hud", 300, () -> {
                t.hud(true);
                t.lookFrom(0.5, OY, 4.5, 0.5, OY + 1.2, -6);
            });
            for (ArmaDef a : ArmasGranja.TODAS) {
                String id = a.id.getPath();
                t.photo("arma_" + id, 1300, () -> t.cmd("item replace entity @p weapon.mainhand with " + M + ":" + id));
            }
            // apuntar, disparar y recargar con algunas
            for (String id : new String[] {"pistola", "revolver", "escopeta_doble", "francotirador", "lanzacohetes", "tirachinas"}) {
                t.add("sacar_" + id, 1300, () -> t.cmd("item replace entity @p weapon.mainhand with " + M + ":" + id));
                t.photo("apunta_" + id, 700, () -> ArmasCliente.pruebaApuntar = true);
                t.add("suelta_" + id, 500, () -> ArmasCliente.pruebaApuntar = false);
                t.add("dispara_" + id, 70, ArmasCliente::pruebaDisparar);
                t.add("foto_disparo_" + id, 300, () -> t.shot("disparo_" + id));
                t.add("recarga_" + id, 900, ArmasCliente::teclaRecargar);
                t.add("foto_recarga_" + id, 1600, () -> t.shot("recarga_" + id));
            }
            // en tercera persona (cómo lo agarra el jugador)
            for (String id : new String[] {"pistola", "fusil", "lanzacohetes", "arco"}) {
                t.add("tercera_" + id, 900, () -> {
                    t.cmd("item replace entity @p weapon.mainhand with " + M + ":" + id);
                    var p = Minecraft.getInstance().player;
                    Vec3 lado = p.position().add(p.getLookAngle().multiply(1.8, 0, 1.8)).add(p.getLookAngle().yRot((float) Math.PI / 2).multiply(1.3, 0,
                            1.3)).add(0, 1.4, 0);
                    CamaraCine.fija(lado, p.position().add(0, 1.2, 0), 6F);
                });
                t.add("foto_tercera_" + id, 700, () -> t.shot("tercera_" + id));
                t.add("soltar_" + id, 400, CamaraCine::cortar);
            }
            // ---------------------------------------------------------------- derribar un cuervo a tiros (en supervivencia) y cobrar
            t.add("blanco", 1200, () -> {
                t.cmd("item replace entity @p weapon.mainhand with " + M + ":rifle_palanca");
                t.cmd(M + " cuervo comun 0 -58 -4 0");
                t.lookFrom(0.5, OY, 3.5, 0.5, OY + 2.3, -3.5);
                dineroAntes = dinero();
            });
            for (int i = 0; i < 9; i++) {
                t.add("tiro_" + i, 900, ArmasCliente::pruebaDisparar);
            }
            t.waitFor("cuervo derribado", 6000, () -> plagasCerca() == 0);
            t.add("cobro", 800, () -> t.check(dinero() > dineroAntes, "el cuervo derribado dio monedas (" + dineroAntes + " -> " + dinero() + ")"));
            // ---------------------------------------------------------------- una oleada de verdad
            t.add("oleada", 300, () -> {
                t.cmd("item replace entity @p weapon.mainhand with " + M + ":escopeta_doble");
                t.cmd(M + " oleada 3");
            });
            t.photo("oleada_llegan", 7000, () -> t.lookFrom(6.5, OY + 3, 9.5, 0.5, OY + 2, 0.5));
            t.photo("oleada_comen", 7000, () -> t.lookFrom(-3.5, OY + 0.2, 5.5, 0.5, OY, -1.5));
            t.photo("oleada_torretas", 2500, () -> t.lookFrom(7.5, OY + 1.5, 7.5, 2.5, OY + 1.5, 2.5));
            // (con las torretas puestas a veces ya no queda ninguno vivo: cuenta la oleada que llegó)
            t.add("hay_cuervos", 200, () -> {
                var m = HudGranja.actual();
                t.check(plagasCerca() > 0 || m != null && m.total() > 0, "llegaron los cuervos de la oleada (" + plagasCerca() + " vivos, "
                        + (m == null ? 0 : m.total()) + " en total)");
            });
            t.add("estado", 400, () -> t.cmd(M + " estado"));
            // ---------------------------------------------------------------- si se comen todo: se pierde dinero y se vuelve a empezar
            t.add("pierde", 100, () -> t.cmd(M + " comerse_todo"));
            t.photo("perdida", 1500, () -> {
            });
            t.add("fin", 1000, () -> t.cmd(M + " matar"));
        });
    }
}
