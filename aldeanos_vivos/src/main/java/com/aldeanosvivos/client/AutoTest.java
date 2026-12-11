package com.aldeanosvivos.client;

import com.aldeanosvivos.Escondidas;
import com.aldeanosvivos.Golem;
import com.aldeanosvivos.Horizonte;
import com.aldeanosvivos.Pruebas;
import com.aldeanosvivos.Registro;
import com.aldeanosvivos.plat.Tipos;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
//#if MC >= 26.1
//$$ import net.minecraft.world.entity.animal.golem.IronGolem;
//#else
import net.minecraft.world.entity.animal.IronGolem;
//#endif

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.aldeanosvivos.client.Fotos.check;
import static com.aldeanosvivos.client.Fotos.cmd;
import static com.aldeanosvivos.client.Fotos.foto;
import static com.aldeanosvivos.client.Fotos.hasta;
import static com.aldeanosvivos.client.Fotos.paso;
import static com.aldeanosvivos.client.Fotos.srv;

/** Los pasos de la prueba con fotos (mundo plano: el piso está en y = -61). */
final class AutoTest {
    private AutoTest() {
    }

    private static final int Y = -60;
    private static int encontradosAntes, lanzadosAntes;
    private static final List<Mob> NINOS = new ArrayList<>();
    private static Mob buscador;

    private static void camara(CameraType t) {
        Minecraft.getInstance().options.setCameraType(t);
    }

    /** Pone la cámara (al jugador) a {@code dist} bloques de la entidad, del lado {@code lado} (grados), mirándola a la cara. */
    private static void mirarA(Entity e, double dist, double lado, double alto) {
        double a = Math.toRadians(lado);
        double x = e.getX() - Math.sin(a) * dist, z = e.getZ() + Math.cos(a) * dist, y = e.getY() + alto;
        Vec3 ojo = new Vec3(x, y + 1.62, z), cara = new Vec3(e.getX(), e.getY() + e.getBbHeight() * 0.8, e.getZ());
        Vec3 d = cara.subtract(ojo);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        cmd(String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
    }

    /** Clic derecho a una entidad, como el jugador (en 1.20.1 "en un punto", que es lo que dispara el evento del mod). */
    private static void clicDerecho(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        EntityHitResult hit = new EntityHitResult(e, e.position().add(0, e.getBbHeight() * 0.6, 0));
        //#if MC >= 26.1
        //$$ mc.gameMode.interact(mc.player, e, hit, InteractionHand.MAIN_HAND);
        //#else
        mc.gameMode.interactAt(mc.player, e, hit, InteractionHand.MAIN_HAND);
        //#endif
    }

    static void pasos() {
        Minecraft mc = Minecraft.getInstance();
        paso("preparar", 2500, () -> {
            Pruebas.activa = true; // que nada empiece solo mientras se arma cada escena
            cmd("gamerule doDaylightCycle false");
            cmd("gamerule doMobSpawning false");
            cmd("gamerule doWeatherCycle false");
            cmd("weather clear");
            cmd("gamemode creative @p");
            cmd("clear @p");
            cmd("kill @e[type=!player]");
            cmd("fill -16 " + Y + " -16 16 " + (Y + 10) + " 16 air");
            // la orilla: un barranco de 5 de alto con un estanque abajo (al poniente)
            cmd("fill 0 " + Y + " -5 7 " + (Y + 3) + " 5 stone");
            cmd("fill 0 " + (Y + 4) + " -5 7 " + (Y + 4) + " 5 grass_block");
            cmd("fill -9 " + (Y - 1) + " -6 -1 " + (Y - 1) + " 6 water");
            cmd("setblock 3 " + (Y + 5) + " 3 poppy");
            cmd("setblock 5 " + (Y + 5) + " -2 dandelion");
            cmd("setblock 2 " + (Y + 5) + " -3 cornflower");
            cmd("time set 12100");
            cmd("tp @p 5.5 " + (Y + 5) + " 0.5 90 0");
        });
        paso("sentarlos", 1500, () -> srv((l, p) -> {
            l.getEntitiesOfClass(Mob.class, new AABB(-20, Y - 2, -20, 20, Y + 12, 20)).forEach(Entity::discard);
            Mob papa = Pruebas.nuevo(l, Tipos.VILLAGER, 1.5, Y + 5, -0.5, false);
            Mob hijo = Pruebas.nuevo(l, Tipos.VILLAGER, 1.5, Y + 5, 0.5, true);
            Mob abuela = Pruebas.nuevo(l, Tipos.VILLAGER, 1.5, Y + 5, 2.5, false);
            long hasta = l.getGameTime() + 6000;
            boolean a = Horizonte.sentar(papa, new Horizonte.Lugar(new BlockPos(0, Y + 5, -1), Direction.WEST), hasta);
            boolean b = Horizonte.sentar(hijo, new Horizonte.Lugar(new BlockPos(0, Y + 5, 0), Direction.WEST), hasta);
            boolean c = Horizonte.sentar(abuela, new Horizonte.Lugar(new BlockPos(0, Y + 5, 2), Direction.WEST), hasta);
            check(a && b && c, "se sentaron en la orilla (" + a + b + c + ")");
        }));
        foto("01_atardecer_de_espaldas", 2500, () -> cmd("tp @p 4.5 " + (Y + 5) + " 0.6 90 4"));
        paso("camara abajo", 300, () -> {
            cmd("setblock -6 " + (Y + 2) + " 0 glass");
            cmd("setblock -4 " + (Y + 4) + " 6 glass");
        });
        foto("02_orilla_de_frente", 1800, () -> cmd("tp @p -5.5 " + (Y + 3) + " 0.5 -90 -12"));
        foto("03_orilla_de_lado", 1800, () -> cmd("tp @p -3.5 " + (Y + 5) + " 6.5 209 16"));
        paso("revisar sentados", 300, () -> srv((l, p) -> {
            List<Mob> s = l.getEntitiesOfClass(Mob.class, new AABB(-3, Y, -4, 3, Y + 8, 5), Entity::isPassenger);
            check(s.size() == 3, "siguen sentados mirando el horizonte (" + s.size() + ")");
        }));

        // las escondidas entre niños, en un patio con casitas, pacas de paja, un árbol y flores
        paso("patio", 2000, () -> {
            srv((l, p) -> l.getEntitiesOfClass(Mob.class, new AABB(-20, Y - 2, -20, 20, Y + 12, 20)).forEach(Entity::discard));
            cmd("time set 6000");
            cmd("fill -10 " + Y + " 22 12 " + (Y + 8) + " 44 air");
            cmd("fill -10 " + (Y - 1) + " 22 12 " + (Y - 1) + " 44 grass_block");
            cmd("fill 4 " + Y + " 27 6 " + (Y + 2) + " 29 oak_planks");
            cmd("fill 4 " + (Y + 3) + " 27 6 " + (Y + 3) + " 29 spruce_slab");
            cmd("fill -6 " + Y + " 31 -4 " + (Y + 2) + " 33 cobblestone");
            cmd("fill -6 " + (Y + 3) + " 31 -4 " + (Y + 3) + " 33 oak_slab");
            cmd("fill 1 " + Y + " 36 2 " + (Y + 1) + " 36 hay_block");
            cmd("setblock -2 " + Y + " 24 hay_block");
            cmd("fill 7 " + Y + " 35 7 " + (Y + 3) + " 35 oak_log");
            cmd("fill 5 " + (Y + 3) + " 33 9 " + (Y + 5) + " 37 oak_leaves[persistent=true] replace air");
            cmd("fill -8 " + Y + " 26 -6 " + Y + " 28 tall_grass replace air");
            cmd("fill 8 " + Y + " 25 10 " + Y + " 26 poppy replace air");
            cmd("fill -3 " + Y + " 37 -1 " + Y + " 39 oxeye_daisy replace air");
            cmd("tp @p 0.5 " + (Y + 7) + " 21.5 0 35");
        });
        paso("ninos", 1500, () -> srv((l, p) -> {
            NINOS.clear();
            buscador = Pruebas.nuevo(l, Tipos.VILLAGER, 0.5, Y, 31.5, true);
            for (int i = 0; i < 4; i++) {
                NINOS.add(Pruebas.nuevo(l, Tipos.VILLAGER, -0.5 + i * 0.6, Y, 30.5, true));
            }
        }));
        paso("a jugar", 2800, () -> srv((l, p) -> {
            Escondidas.contar = 200;
            encontradosAntes = Escondidas.encontradosTotal;
            boolean ok = Escondidas.empezar(l, buscador, NINOS, null);
            check(ok, "los niños empezaron a jugar a las escondidas");
        }));
        foto("04_cuenta", 900, () -> mirarA(buscador, 3.2, 200, 0.6));
        paso("esperar que se escondan", 7500, () -> cmd("tp @p 0.5 " + (Y + 9) + " 19.5 0 38"));
        foto("05_escondidos", 900, () -> {
        });
        paso("revisar escondidos", 200, () -> srv((l, p) -> {
            int lejos = 0;
            for (Mob n : NINOS) {
                if (n.distanceToSqr(buscador) > 9) {
                    lejos++;
                }
            }
            check(lejos >= 2, "se escondieron lejos del que cuenta (" + lejos + ")");
        }));
        hasta("encontrar a uno", 40000, () -> Escondidas.encontradosTotal > encontradosAntes);
        foto("06_te_encontre", 150, () -> mirarA(buscador, 4.0, 150, 1.2));
        hasta("todos", 60000, () -> Escondidas.encontradosTotal >= encontradosAntes + NINOS.size());
        foto("07_los_encontro_a_todos", 900, () -> mirarA(buscador, 4.5, 180, 1.5));
        paso("revisar juego", 300, () -> check(Escondidas.encontradosTotal >= encontradosAntes + NINOS.size(),
                "el que buscaba los encontró a todos (" + (Escondidas.encontradosTotal - encontradosAntes) + ")"));

        // ahora juega el jugador: agachado, mano vacía, clic derecho a un niño
        // (junto al niño: el servidor no deja hacer clic a algo a más de 6 bloques)
        paso("invitar", 1500, () -> {
            cmd("clear @p");
            mirarA(NINOS.get(0), 2.2, 180, 0);
            mc.options.keyShift.setDown(true);
        });
        paso("clic al nino", 600, () -> {
            Entity n = mc.level.getEntity(NINOS.get(0).getId());
            if (n != null) {
                clicDerecho(n);
            }
            mc.options.keyShift.setDown(false);
        });
        foto("08_tu_cuentas", 700, () -> {
        });
        paso("revisar invitacion", 200, () -> check(Escondidas.juegos() == 1, "el niño invitó a jugar (" + Escondidas.juegos() + " juego)"));
        paso("contar", 10500, () -> {
        });
        // el jugador los busca: va junto a cada uno (cuando lo ve de cerca, lo encontró)
        // (juegan todos los niños libres de cerca: también el que buscaba antes)
        for (int i = 0; i < 6; i++) {
            final int k = i;
            paso("buscar " + k, 1600, () -> srv((l, p) -> {
                for (Mob n : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(30, 6, 30), Escondidas::escondido)) {
                    Vec3 v = n.position().add(n.getLookAngle().multiply(1.6, 0, 1.6));
                    p.teleportTo(v.x, n.getY(), v.z);
                    return; // uno por paso
                }
            }));
            if (i == 1) {
                foto("09_me_encontraste", 100, () -> {
                });
            }
        }
        // el regalo vuela hacia el jugador y casi siempre lo recoge solo: se busca en el suelo o en su inventario
        hasta("regalo", 9000, () -> !mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                mc.player.getBoundingBox().inflate(16), e -> e.getItem().is(Registro.CORONA.get())).isEmpty()
                || mc.player.getInventory().contains(new net.minecraft.world.item.ItemStack(Registro.CORONA.get())));
        foto("10_regalo", 250, () -> {
        });
        paso("ponerse la corona", 1500, () -> {
            boolean tiene = mc.player.getInventory().contains(new net.minecraft.world.item.ItemStack(Registro.CORONA.get()))
                    || !mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, mc.player.getBoundingBox().inflate(16),
                    e -> e.getItem().is(Registro.CORONA.get())).isEmpty();
            cmd("kill @e[type=item]");
            cmd("clear @p");
            cmd("item replace entity @p armor.head with aldeanos_vivos:corona_flores");
            check(tiene, "los niños regalaron la corona de flores al encontrarlos a todos");
        });
        foto("11_corona", 1500, () -> {
            cmd("tp @p 0.5 " + Y + " 26.5 0 10");
            camara(CameraType.THIRD_PERSON_FRONT);
        });
        paso("camara normal", 300, () -> camara(CameraType.FIRST_PERSON));
        paso("revisar corona", 300, () -> srv((l, p) -> check(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD)
                .is(Registro.CORONA.get()), "la corona de flores en la cabeza")));

        // el golem juega con los niños y regala flores
        paso("golem", 1800, () -> {
            // (en el mundo plano salen slimes: el golem los persigue y deja de jugar, como debe ser; para la prueba, fuera)
            cmd("kill @e[type=slime]");
            srv((l, p) -> l.getEntitiesOfClass(Mob.class, new AABB(-20, Y - 2, 15, 20, Y + 12, 50)).forEach(Entity::discard));
            cmd("fill -10 " + Y + " -40 10 " + (Y + 8) + " -20 air");
            cmd("tp @p 0.5 " + Y + " -24.5 180 10");
            srv((l, p) -> {
                IronGolem g = (IronGolem) Pruebas.nuevo(l, Tipos.IRON_GOLEM, 0.5, Y, -30.5, false);
                List<Mob> ninos = new ArrayList<>();
                for (int i = 0; i < 3; i++) {
                    ninos.add(Pruebas.nuevo(l, Tipos.VILLAGER, -1.5 + i * 1.6, Y, -28.5, true));
                }
                lanzadosAntes = Golem.lanzados;
                Golem.jugar(g, ninos);
            });
        });
        hasta("lanzar", 15000, () -> Golem.lanzados > lanzadosAntes);
        foto("12_golem_juega", 120, () -> {
        });
        hasta("lanzar otra", 15000, () -> Golem.lanzados > lanzadosAntes + 1);
        foto("13_golem_juega_2", 120, () -> {
        });
        paso("revisar golem", 200, () -> check(Golem.lanzados > lanzadosAntes, "el golem aventó niños jugando (" + (Golem.lanzados - lanzadosAntes) + ")"));
        paso("flor", 2500, () -> srv((l, p) -> {
            for (IronGolem g : l.getEntitiesOfClass(IronGolem.class, new AABB(-10, Y - 1, -40, 10, Y + 6, -20))) {
                l.getEntitiesOfClass(Mob.class, g.getBoundingBox().inflate(12), m -> m != g).forEach(Entity::discard);
                g.moveTo(0.5, Y, -27.5, 0, 0);
                Golem.ofrecer(g, p);
            }
        }));
        foto("14_golem_flor", 400, () -> cmd("tp @p 0.5 " + Y + " -24.8 180 8"));
        paso("tomar la flor", 1200, () -> {
            for (Entity e : mc.level.getEntitiesOfClass(IronGolem.class, mc.player.getBoundingBox().inflate(8))) {
                clicDerecho(e);
            }
        });
        foto("15_flor_tomada", 300, () -> {
        });
        paso("revisar flor", 300, () -> srv((l, p) -> {
            int n = 0;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                if (p.getInventory().getItem(i).is(Items.POPPY)) {
                    n++;
                }
            }
            check(n >= 1, "el golem te regaló una flor");
        }));
        paso("libre", 200, () -> Pruebas.activa = false);
        Fotos.fin();
    }
}
