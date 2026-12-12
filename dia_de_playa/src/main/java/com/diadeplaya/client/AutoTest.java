package com.diadeplaya.client;

import com.diadeplaya.Dibujo;
import com.diadeplaya.Registro;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static com.diadeplaya.client.Fotos.check;
import static com.diadeplaya.client.Fotos.cmd;
import static com.diadeplaya.client.Fotos.foto;
import static com.diadeplaya.client.Fotos.fotoSinHud;
import static com.diadeplaya.client.Fotos.paso;
import static com.diadeplaya.client.Fotos.srv;

/** Los pasos de la prueba con fotos (mundo plano: el piso está en y = -61). */
final class AutoTest {
    private AutoTest() {
    }

    private static final int Y = -60, P = Y - 1;
    private static final BlockPos PRIMERA = new BlockPos(0, P, -4);
    private static final AABB ZONA_PALO = new AABB(-9, P, -4, -2, Y + 1, 3);
    private static final AABB ZONA_CORAZON = new AABB(4, P, -3, 9, Y + 1, 1);
    private static final BlockPos TORRE_SOLA = new BlockPos(6, Y, -7);
    private static int rayas, rayasCorazon;

    private static void clic(BlockPos pos, Direction cara) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 v = Vec3.atCenterOf(pos).add(cara.getStepX() * 0.5, cara.getStepY() * 0.5, cara.getStepZ() * 0.5);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(v, cara, pos, false));
    }

    /** Usar un objeto desde el servidor como el jugador (la misma lógica que un clic, sin límite de distancia). */
    private static void usar(ServerLevel l, ServerPlayer p, Item it, BlockPos pos, Direction cara, boolean agachado) {
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(it));
        p.setShiftKeyDown(agachado);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(cara.getStepX() * 0.5, cara.getStepY() * 0.5, cara.getStepZ() * 0.5),
                cara, pos, false);
        p.gameMode.useItemOn(p, l, p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        p.setShiftKeyDown(false);
    }

    private static void torre(ServerLevel l, ServerPlayer p, int x, int z, int alto) {
        for (int i = 0; i < alto; i++) {
            usar(l, p, Registro.CUBETA_ARENA.get(), new BlockPos(x, P + i, z), Direction.UP, false);
        }
    }

    /** Apunta la mirada a un punto de la arena (y = Y, arriba del bloque de arena). */
    private static void apuntar(double x, double z) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 d = new Vec3(x, Y, z).subtract(mc.player.getEyePosition());
        mc.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        mc.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
    }

    /** Un trazo con el palo de verdad: aprieta el clic derecho, recorre los puntos con la mirada y lo suelta. */
    private static void trazo(String nombre, double[][] puntos) {
        Minecraft mc = Minecraft.getInstance();
        // primero mirar al punto y después apoyar el palo (si llegan juntos, el servidor toma la mirada de antes y sale una raya de más)
        paso(nombre + " apuntar", 200, () -> apuntar(puntos[0][0], puntos[0][1]));
        paso(nombre + " apoyar", 120, () -> mc.options.keyUse.setDown(true));
        for (int i = 1; i < puntos.length; i++) {
            final double[] q = puntos[i];
            paso(nombre + " " + i, 110, () -> apuntar(q[0], q[1]));
        }
        // (el trazo sigue vivo 6 ticks después de soltar: si se apoya antes, se une con una raya al trazo anterior)
        paso(nombre + " soltar", 500, () -> mc.options.keyUse.setDown(false));
    }

    private static void muralla(ServerLevel l, ServerPlayer p, int x, int z) {
        usar(l, p, Registro.CUBETA_ARENA.get(), new BlockPos(x, P, z), Direction.UP, true);
    }

    static void pasos() {
        Minecraft mc = Minecraft.getInstance();
        paso("preparar", 2500, () -> {
            Fotos.reglas();
            cmd("gamerule doDaylightCycle false");
            cmd("gamerule doMobSpawning false");
            cmd("gamerule doWeatherCycle false");
            cmd("weather clear");
            cmd("time set 5000");
            cmd("gamemode survival @p");
            cmd("clear @p");
            cmd("kill @e[type=!player]");
            cmd("fill -12 " + P + " -16 12 " + P + " 8 sand");
            cmd("fill -12 " + P + " -16 12 " + P + " -12 water");
            cmd("fill -12 " + Y + " -16 12 " + (Y + 6) + " 8 air");
            cmd("tp @p 0.5 " + Y + " -1.5 180 40");
        });
        // con el juego de verdad: mojar la arena, llenar la cubeta y voltearla
        paso("cubeta con agua", 600, () -> cmd("item replace entity @p weapon.mainhand with dia_de_playa:cubeta_playa_agua"));
        paso("mojar", 700, () -> clic(PRIMERA, Direction.UP));
        paso("revisar mojada", 300, () -> srv((l, p) -> {
            check(l.getBlockState(PRIMERA).is(Registro.ARENA_MOJADA.get()), "la cubeta con agua mojó la arena");
            check(p.getMainHandItem().is(Registro.CUBETA.get()), "la cubeta quedó vacía");
        }));
        paso("llenar", 700, () -> clic(PRIMERA, Direction.UP));
        paso("revisar llena", 300, () -> srv((l, p) -> check(p.getMainHandItem().is(Registro.CUBETA_ARENA.get()), "la cubeta se llenó de arena")));
        foto("01_cubeta_llena", 600, () -> {
        });
        paso("voltear", 700, () -> clic(PRIMERA, Direction.UP));
        paso("revisar torre", 300, () -> srv((l, p) -> check(l.getBlockState(PRIMERA.above()).is(Registro.TORRE.get()), "al voltear salió una torre")));
        foto("02_primera_torre", 900, () -> {
        });
        // el castillo completo (desde el servidor, como si el jugador hiciera cada clic)
        paso("castillo", 1500, () -> {
            cmd("fill -4 " + P + " -10 4 " + P + " -1 dia_de_playa:arena_mojada");
            cmd("setblock 0 " + Y + " -4 air");
            cmd("tp @p 0.5 " + Y + " 1.5 180 30");
        });
        paso("torres", 1200, () -> srv((l, p) -> {
            torre(l, p, -2, -8, 3);
            torre(l, p, 2, -8, 3);
            torre(l, p, -2, -4, 2);
            torre(l, p, 2, -4, 2);
            for (int x = -1; x <= 1; x++) {
                muralla(l, p, x, -8);
            }
            for (int z = -7; z <= -5; z++) {
                muralla(l, p, -2, z);
                muralla(l, p, 2, z);
            }
            muralla(l, p, -1, -4);
            muralla(l, p, 1, -4);
            // banderitas y conchas
            for (int[] t : new int[][]{{-2, -8, 2}, {2, -8, 2}, {-2, -4, 1}, {2, -4, 1}}) {
                usar(l, p, Items.PAPER, new BlockPos(t[0], Y + t[2], t[1]), Direction.SOUTH, false);
                usar(l, p, Registro.CONCHA.get(), new BlockPos(t[0], Y, t[1]), Direction.SOUTH, false);
            }
            usar(l, p, Registro.CONCHA.get(), new BlockPos(-1, Y, -4), Direction.SOUTH, false);
            usar(l, p, Registro.CONCHA.get(), new BlockPos(1, Y, -4), Direction.SOUTH, false);
            // figuras de los moldes al frente
            Item[] moldes = {Registro.MOLDE_ESTRELLA.get(), Registro.MOLDE_CONCHA.get(), Registro.MOLDE_TORTUGA.get(), Registro.MOLDE_PEZ.get(),
                    Registro.MOLDE_CORAZON.get()};
            for (int i = 0; i < moldes.length; i++) {
                usar(l, p, moldes[i], new BlockPos(-2 + i, P, -2), Direction.UP, false);
            }
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            int piezas = 0;
            for (BlockPos q : BlockPos.betweenClosed(-3, Y, -9, 3, Y + 3, -1)) {
                if (l.getBlockState(q).is(Registro.TORRE.get()) || l.getBlockState(q).is(Registro.MURALLA.get())
                        || l.getBlockState(q).is(Registro.FIGURA.get())) {
                    piezas++;
                }
            }
            check(piezas >= 25, "castillo armado (" + piezas + " piezas)");
        }));
        fotoSinHud("03_castillo", 1500, () -> cmd("tp @p 0.5 " + (Y + 1.5) + " 3.5 180 25"));
        fotoSinHud("04_castillo_lado", 1200, () -> cmd("tp @p 4.6 " + (Y + 1) + " -0.8 135 22"));
        fotoSinHud("05_figuras", 1200, () -> cmd("tp @p 0.0 " + (Y + 0.5) + " 0.6 180 58"));
        fotoSinHud("06_castillo_atras", 1200, () -> cmd("tp @p -3.8 " + (Y + 2) + " -11.2 -35 28"));
        // un corazón dibujado en la arena
        paso("corazon", 800, () -> cmd("execute positioned 6.5 " + Y + " 1.5 run dia_de_playa corazon"));
        paso("contar corazon", 300, () -> srv((l, p) -> {
            rayasCorazon = Dibujo.cuantas(l, ZONA_CORAZON);
            check(rayasCorazon >= 20, "el corazón quedó dibujado (" + rayasCorazon + " rayas)");
        }));
        // desde arriba y de cerca (parado en una barrera, que no se ve): el corazón completo
        fotoSinHud("07_corazon", 1200, () -> {
            cmd("setblock 6 " + Y + " 1 barrier");
            cmd("tp @p 6.5 " + (Y + 1) + " 1.6 180 45");
        });
        paso("bajar", 300, () -> {
            cmd("setblock 6 " + Y + " 1 air");
            cmd("tp @p -5.5 " + Y + " 1.5 180 50");
        });
        // dibujar de verdad: palo en la mano, clic derecho apretado y la mirada moviéndose (una carita feliz)
        paso("palo", 900, () -> {
            cmd("item replace entity @p weapon.mainhand with minecraft:stick");
            cmd("tp @p -5.5 " + Y + " 1.5 180 50");
        });
        double cx = -5.5, cz = -0.9;
        double[][] cara = new double[25][];
        for (int i = 0; i <= 24; i++) {
            double a = Math.PI * 2 * i / 24;
            cara[i] = new double[]{cx + Math.cos(a) * 1.15, cz + Math.sin(a) * 1.15};
        }
        trazo("cara", cara);
        trazo("ojo izquierdo", new double[][]{{cx - 0.42, cz - 0.42}, {cx - 0.42, cz - 0.3}});
        trazo("ojo derecho", new double[][]{{cx + 0.42, cz - 0.42}, {cx + 0.42, cz - 0.3}});
        double[][] sonrisa = new double[9][];
        for (int i = 0; i <= 8; i++) {
            double a = Math.PI * i / 8;
            sonrisa[i] = new double[]{cx + Math.cos(a) * 0.62, cz + 0.12 + Math.sin(a) * 0.38};
        }
        trazo("sonrisa", sonrisa);
        paso("contar palo", 300, () -> srv((l, p) -> {
            rayas = Dibujo.cuantas(l, ZONA_PALO);
            check(rayas >= 6, "con el palo se dibujó una raya (" + rayas + " tramos)");
        }));
        // desde arriba (parado en una torrecita de barreras, que no se ve), con el palo en la mano; la mira cae más lejos de lo que
        // alcanza la mano, así no sale el cuadrito del bloque señalado encima del dibujo
        foto("08_dibujo_palo", 900, () -> {
            cmd("fill -6 " + Y + " 2 -6 " + (Y + 2) + " 2 barrier");
            cmd("tp @p -5.5 " + (Y + 3) + " 2.5 180 45");
        });
        // pisarlo lo borra
        paso("caminar encima", 200, () -> {
            cmd("fill -6 " + Y + " 2 -6 " + (Y + 2) + " 2 air");
            cmd("item replace entity @p weapon.mainhand with minecraft:air");
            cmd("tp @p -5.5 " + Y + " -2.5 0 30");
        });
        paso("andar", 900, () -> mc.options.keyUp.setDown(true));
        paso("parar", 800, () -> mc.options.keyUp.setDown(false));
        paso("contar pisadas", 300, () -> srv((l, p) -> {
            int quedan = Dibujo.cuantas(l, ZONA_PALO);
            check(quedan < rayas, "las pisadas borraron parte del dibujo (" + rayas + " -> " + quedan + ")");
        }));
        fotoSinHud("09_pisadas", 900, () -> {
            cmd("fill -6 " + Y + " 2 -6 " + (Y + 2) + " 2 barrier");
            cmd("tp @p -5.5 " + (Y + 3) + " 2.5 180 45");
        });
        // el agua se lo lleva (dentro de un bordito de arena para que no llegue al castillo)
        paso("bordo", 400, () -> {
            cmd("fill 4 " + Y + " -4 9 " + Y + " -4 sand");
            cmd("fill 4 " + Y + " 1 9 " + Y + " 1 sand");
            cmd("fill 4 " + Y + " -4 4 " + Y + " 1 sand");
            cmd("fill 9 " + Y + " -4 9 " + Y + " 1 sand");
        });
        paso("ola lista", 700, () -> {
            cmd("fill -6 " + Y + " 2 -6 " + (Y + 2) + " 2 air");
            cmd("setblock 6 " + Y + " 2 barrier");
            cmd("tp @p 6.5 " + (Y + 1) + " 2.6 180 40");
        });
        // la ola entra del lado del mar y empieza a borrar el corazón
        paso("ola", 420, () -> cmd("setblock 6 " + Y + " -3 water"));
        fotoSinHud("10_ola", 0, () -> {
        });
        paso("que termine la ola", 1800, () -> cmd("setblock 6 " + Y + " 2 air"));
        paso("contar ola", 300, () -> srv((l, p) -> {
            int quedan = Dibujo.cuantas(l, ZONA_CORAZON);
            check(quedan < rayasCorazon, "el agua borró parte del corazón (" + rayasCorazon + " -> " + quedan + ")");
        }));
        // subirse a una torre la derrumba
        paso("torre sola", 600, () -> srv((l, p) -> {
            usar(l, p, Registro.CUBETA_ARENA.get(), TORRE_SOLA.below(), Direction.UP, false);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            check(l.getBlockState(TORRE_SOLA).is(Registro.TORRE.get()), "torre para pisar");
        }));
        paso("subirse", 400, () -> cmd("tp @p 6.5 " + (Y + 1.2) + " -6.5 0 20"));
        paso("pisar", 700, () -> mc.options.keyUp.setDown(true));
        paso("dejar", 600, () -> mc.options.keyUp.setDown(false));
        paso("revisar derrumbe", 300, () -> srv((l, p) -> check(!l.getBlockState(TORRE_SOLA).is(Registro.TORRE.get()), "pisar la torre la derrumbó")));
        foto("11_inventario", 900, () -> {
            cmd("tp @p 0.5 " + Y + " 2.5 180 20");
            cmd("give @p dia_de_playa:cubeta_playa");
            cmd("give @p dia_de_playa:cubeta_playa_agua");
            cmd("give @p dia_de_playa:cubeta_playa_arena");
            cmd("give @p dia_de_playa:molde_estrella");
            cmd("give @p dia_de_playa:molde_concha");
            cmd("give @p dia_de_playa:molde_tortuga");
            cmd("give @p dia_de_playa:molde_pez");
            cmd("give @p dia_de_playa:molde_corazon");
            cmd("give @p dia_de_playa:concha 5");
        });
        Fotos.fin();
    }
}
