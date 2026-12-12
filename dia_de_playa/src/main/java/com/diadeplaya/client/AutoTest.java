package com.diadeplaya.client;

import com.diadeplaya.Boceto;
import com.diadeplaya.Dibujo;
import com.diadeplaya.Playa;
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
import static com.diadeplaya.client.Fotos.hasta;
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
    private static final BlockPos TORRE_SOLA = new BlockPos(6, Y, -7), FIGURA_SOLA = new BlockPos(10, Y, -4);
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
        paso(nombre + " soltar", 300, () -> mc.options.keyUse.setDown(false));
    }

    /** Pone una pieza como si se hubiera dibujado en la libreta (desde el servidor). */
    private static void pieza(ServerLevel l, ServerPlayer p, int x, int z, Boceto b, Direction frente) {
        BlockPos pos = new BlockPos(x, P, z);
        BlockPos donde = Playa.hacer(l, p, pos, Direction.UP, frente, b);
        if (donde == null && l.getBlockState(pos.above()).getBlock() instanceof com.diadeplaya.bloque.Torre) {
            Playa.hacer(l, p, pos.above(), Direction.UP, frente, b);
        }
    }

    private static void torre(ServerLevel l, ServerPlayer p, int x, int z, int alto) {
        for (int i = 0; i < alto; i++) {
            Playa.hacer(l, p, new BlockPos(x, P + i, z), Direction.UP, Direction.SOUTH, Boceto.TORRE);
        }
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
        // con el juego de verdad: la cubeta vacía en la arena abre el juego de las paladas
        paso("cubeta", 600, () -> cmd("item replace entity @p weapon.mainhand with dia_de_playa:cubeta_playa"));
        paso("abrir paladas", 700, () -> clic(PRIMERA, Direction.UP));
        paso("revisar paladas", 100, () -> check(Cliente.pantalla() instanceof PantallaPaladas, "se abrió el juego de las paladas"));
        for (int k = 1; k <= 3; k++) {
            hasta("palada " + k, 5000, () -> Cliente.pantalla() instanceof PantallaPaladas pp && pp.golpeSiToca());
            paso("tras palada " + k, 250, () -> {
            });
        }
        // a media cubeta (con la pala cerca de lo verde)
        hasta("pala cerca", 4000, () -> Cliente.pantalla() instanceof PantallaPaladas pp && Math.abs(pp.pala() - 0.5F) < 0.2F);
        foto("01_paladas", 0, () -> {
        });
        for (int k = 4; k <= PantallaPaladas.META; k++) {
            hasta("palada " + k, 5000, () -> Cliente.pantalla() instanceof PantallaPaladas pp && pp.golpeSiToca());
            paso("tras palada " + k, 250, () -> {
            });
        }
        paso("cerrar paladas", 1200, () -> {
        });
        paso("revisar llena", 300, () -> srv((l, p) -> check(p.getMainHandItem().is(Registro.CUBETA_ARENA.get()), "la cubeta se llenó a paladas")));
        // con la cubeta llena, la libreta: se elige la torre y se repasa
        paso("abrir libreta", 700, () -> clic(PRIMERA, Direction.UP));
        paso("elegir torre", 400, () -> {
            check(Cliente.pantalla() instanceof PantallaLibreta, "se abrió la libreta de dibujos");
            if (Cliente.pantalla() instanceof PantallaLibreta pl) {
                pl.elegir(Boceto.TORRE);
                pl.repasar(0.55F);
            }
        });
        foto("02_libreta", 300, () -> {
        });
        paso("terminar dibujo", 1500, () -> {
            if (Cliente.pantalla() instanceof PantallaLibreta pl) {
                pl.repasar(1F);
            }
        });
        paso("revisar torre", 300, () -> srv((l, p) -> {
            check(l.getBlockState(PRIMERA.above()).is(Registro.TORRE.get()), "al terminar el dibujo salió una torre");
            check(p.getMainHandItem().is(Registro.CUBETA.get()), "la cubeta quedó vacía");
        }));
        foto("03_primera_torre", 900, () -> {
        });
        // el castillo completo (desde el servidor, como si se dibujara cada pieza)
        paso("castillo", 1200, () -> {
            cmd("setblock 0 " + Y + " -4 air");
            cmd("tp @p 0.5 " + Y + " 1.5 180 30");
        });
        paso("torres", 1200, () -> srv((l, p) -> {
            torre(l, p, -2, -8, 3);
            torre(l, p, 2, -8, 3);
            torre(l, p, -2, -4, 2);
            torre(l, p, 2, -4, 2);
            for (int x = -1; x <= 1; x++) {
                pieza(l, p, x, -8, Boceto.MURALLA, Direction.SOUTH);
            }
            for (int z = -7; z <= -5; z++) {
                pieza(l, p, -2, z, Boceto.MURALLA, Direction.SOUTH);
                pieza(l, p, 2, z, Boceto.MURALLA, Direction.SOUTH);
            }
            pieza(l, p, -1, -4, Boceto.MURALLA, Direction.SOUTH);
            pieza(l, p, 0, -4, Boceto.PORTON, Direction.SOUTH);
            pieza(l, p, 1, -4, Boceto.MURALLA, Direction.SOUTH);
            // banderitas en las torres y conchas
            for (int[] t : new int[][]{{-2, -8, 2}, {2, -8, 2}, {-2, -4, 1}, {2, -4, 1}}) {
                Playa.hacer(l, p, new BlockPos(t[0], Y + t[2], t[1]), Direction.UP, Direction.SOUTH, Boceto.BANDERITA);
                usar(l, p, Registro.CONCHA.get(), new BlockPos(t[0], Y, t[1]), Direction.SOUTH, false);
            }
            usar(l, p, Registro.CONCHA.get(), new BlockPos(-1, Y, -4), Direction.SOUTH, false);
            usar(l, p, Registro.CONCHA.get(), new BlockPos(1, Y, -4), Direction.SOUTH, false);
            // las figuras al frente y unas banderitas sueltas
            Boceto[] figuras = {Boceto.ESTRELLA, Boceto.CONCHA, Boceto.TORTUGA, Boceto.PEZ, Boceto.CORAZON};
            for (int i = 0; i < figuras.length; i++) {
                pieza(l, p, -2 + i, -2, figuras[i], Direction.SOUTH);
            }
            pieza(l, p, -4, -3, Boceto.BANDERITA, Direction.SOUTH);
            pieza(l, p, 4, -3, Boceto.BANDERITA, Direction.SOUTH);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            int piezas = 0;
            for (BlockPos q : BlockPos.betweenClosed(-4, Y, -9, 4, Y + 3, -1)) {
                var b = l.getBlockState(q).getBlock();
                if (b instanceof com.diadeplaya.bloque.Pieza || b instanceof com.diadeplaya.bloque.Banderita) {
                    piezas++;
                }
            }
            check(piezas >= 28, "castillo armado (" + piezas + " piezas)");
            var to = l.getBlockState(new BlockPos(-2, Y, -4));
            check(to.getValue(com.diadeplaya.bloque.Torre.EAST) && to.getValue(com.diadeplaya.bloque.Torre.NORTH),
                    "las torres se unen con las murallas (" + to + ")");
        }));
        fotoSinHud("04_castillo", 1500, () -> cmd("tp @p 0.5 " + (Y + 1.5) + " 3.5 180 25"));
        fotoSinHud("05_castillo_lado", 1200, () -> cmd("tp @p 4.6 " + (Y + 1) + " -0.8 135 22"));
        fotoSinHud("06_figuras", 1200, () -> cmd("tp @p 0.0 " + (Y + 0.5) + " 0.6 180 58"));
        fotoSinHud("07_castillo_atras", 1200, () -> cmd("tp @p -3.8 " + (Y + 2) + " -11.2 -35 28"));
        // un corazón dibujado en la arena (pixel por pixel, hundido)
        paso("corazon", 800, () -> cmd("execute positioned 6.5 " + Y + " 1.5 run dia_de_playa corazon"));
        paso("contar corazon", 300, () -> srv((l, p) -> {
            rayasCorazon = Dibujo.cuantas(l, ZONA_CORAZON);
            check(rayasCorazon >= 40, "el corazón quedó dibujado (" + rayasCorazon + " pixeles)");
        }));
        // desde arriba y de cerca (parado en una barrera, que no se ve): el corazón completo
        fotoSinHud("08_corazon", 1200, () -> {
            cmd("setblock 6 " + Y + " 1 barrier");
            cmd("tp @p 6.5 " + (Y + 1) + " 1.6 180 50");
        });
        fotoSinHud("08b_corazon_cerca", 1000, () -> cmd("tp @p 6.5 " + (Y + 0.2) + " 0.2 180 62"));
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
            check(rayas >= 60, "con el palo se dibujó (" + rayas + " pixeles)");
        }));
        // desde arriba (parado en una torrecita de barreras, que no se ve), con el palo en la mano
        foto("09_dibujo_palo", 900, () -> {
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
        fotoSinHud("10_pisadas", 900, () -> {
            cmd("fill -6 " + Y + " 2 -6 " + (Y + 2) + " 2 barrier");
            cmd("tp @p -5.5 " + (Y + 3) + " 2.5 180 45");
        });
        // la cubeta con agua, como una ola: borra parte del corazón
        paso("cubeta de agua", 500, () -> {
            cmd("fill -6 " + Y + " 2 -6 " + (Y + 2) + " 2 air");
            cmd("tp @p 6.5 " + Y + " 2.5 180 50");
            cmd("item replace entity @p weapon.mainhand with dia_de_playa:cubeta_playa_agua");
        });
        paso("aventar agua", 300, () -> clic(new BlockPos(7, P, -1), Direction.UP));
        foto("11_ola", 150, () -> {
        });
        paso("contar ola", 600, () -> srv((l, p) -> {
            int quedan = Dibujo.cuantas(l, ZONA_CORAZON);
            check(quedan < rayasCorazon && p.getMainHandItem().is(Registro.CUBETA.get()),
                    "el agua de la cubeta borró parte del corazón (" + rayasCorazon + " -> " + quedan + ")");
        }));
        // pasar por encima de una figura la deshace
        paso("figura sola", 500, () -> srv((l, p) -> {
            Playa.hacer(l, p, FIGURA_SOLA.below(), Direction.UP, Direction.SOUTH, Boceto.ESTRELLA);
            check(l.getBlockState(FIGURA_SOLA).is(Registro.FIGURA.get()), "figura para pisar");
        }));
        paso("pasar figura", 300, () -> {
            cmd("item replace entity @p weapon.mainhand with minecraft:air");
            cmd("tp @p 10.5 " + Y + " -5.5 0 30");
        });
        paso("caminar figura", 900, () -> mc.options.keyUp.setDown(true));
        paso("parar figura", 500, () -> mc.options.keyUp.setDown(false));
        paso("revisar figura", 300, () -> srv((l, p) -> check(!l.getBlockState(FIGURA_SOLA).is(Registro.FIGURA.get()),
                "pasar encima de la figura la deshizo")));
        // subirse a una torre la derrumba
        paso("torre sola", 600, () -> srv((l, p) -> {
            Playa.hacer(l, p, TORRE_SOLA.below(), Direction.UP, Direction.SOUTH, Boceto.TORRE);
            check(l.getBlockState(TORRE_SOLA).is(Registro.TORRE.get()), "torre para pisar");
        }));
        paso("subirse", 400, () -> cmd("tp @p 6.5 " + (Y + 1.2) + " -6.5 0 20"));
        paso("pisar", 700, () -> mc.options.keyUp.setDown(true));
        paso("dejar", 600, () -> mc.options.keyUp.setDown(false));
        paso("revisar derrumbe", 300, () -> srv((l, p) -> check(!l.getBlockState(TORRE_SOLA).is(Registro.TORRE.get()), "pisar la torre la derrumbó")));
        foto("12_inventario", 900, () -> {
            cmd("tp @p 0.5 " + Y + " 2.5 180 20");
            cmd("give @p dia_de_playa:cubeta_playa");
            cmd("give @p dia_de_playa:cubeta_playa_agua");
            cmd("give @p dia_de_playa:cubeta_playa_arena");
            cmd("give @p dia_de_playa:concha 5");
            cmd("give @p minecraft:stick");
        });
        Fotos.fin();
    }
}
