//#if MC < 1.20.5
package com.endupdate.client.fin;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

/** (Video de fin de año) El lago, los árboles, la mesa puesta y las sillas. La cámara mira al este (+x): por ahí sale el sol. */
final class Lugar {
    private Lugar() {
    }

    /** El piso (donde se para la gente) y lo alto de la mesa y de los asientos. */
    static final double PISO = -60, MESA = PISO + 0.95, ASIENTO = PISO + 0.52;
    /** Las filas de la mesa (z), la separación entre sillas y el primer lugar. */
    static final double FILA = 1.66, PASO = 1.35, PRIMERO = -2.15;
    static final int POR_LADO = 9;
    /** La mesa va de aquí (la punta de la cámara) hasta la silla vacía. */
    static final double PUNTA = -14.2, FIN = -1.05;
    /** El mirador a la orilla del lago (otra parte del mismo lago): su z. */
    static final double MIRADOR = -72;

    static double lugarX(int i) {
        return PRIMERO - i * PASO;
    }

    /** Dónde empieza el agua. */
    static double orilla(double z) {
        double k = Math.max(0, Math.min(1, (z + 58) / 26));
        k = k * k * (3 - 2 * k);
        return 14 + 12 * k + 0.7 * Math.sin(z * 0.31) + 0.5 * Math.sin(z * 0.83 + 1);
    }

    static BlockState bloque(String id) {
        ResourceLocation r = new ResourceLocation(id);
        if (!BuiltInRegistries.BLOCK.containsKey(r)) {
            com.axeliscore.AxelisCore.LOGGER.warn("FIN no está el bloque {}", id);
            return Blocks.AIR.defaultBlockState();
        }
        return BuiltInRegistries.BLOCK.get(r).defaultBlockState();
    }

    static ItemStack objeto(String id) {
        ResourceLocation r = new ResourceLocation(id);
        if (!BuiltInRegistries.ITEM.containsKey(r)) {
            com.axeliscore.AxelisCore.LOGGER.warn("FIN no está el objeto {}", id);
            return new ItemStack(Items.BREAD);
        }
        return new ItemStack(BuiltInRegistries.ITEM.get(r));
    }

    // ------------------------------------------------------------------ el mundo (servidor)

    static void comando(ServerLevel l, String c) {
        var s = l.getServer();
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput().withPermission(4), c);
    }

    static void mundo(ServerLevel l) {
        Random a = new Random(31);
        int suelo = -61;
        BlockState nieve = Blocks.SNOW_BLOCK.defaultBlockState(), agua = Blocks.WATER.defaultBlockState();
        for (int x = 8; x <= 118; x++) {
            for (int z = -150; z <= 60; z++) {
                double o = orilla(z), lejos = 98 + 6 * Math.sin(z * 0.06) + 3 * Math.sin(z * 0.17);
                if (x >= o && x < lejos) {
                    for (int y = suelo; y >= -63; y--) {
                        l.setBlock(new BlockPos(x, y, z), agua, 2 | 16);
                    }
                } else if (x >= lejos) {
                    // las lomas del otro lado
                    double h = (claro(z) ? 0.35 : 1) * Math.min(1, (x - lejos) / 12.0) * (3 + 2.2 * Math.sin(z * 0.09 + 1) + 1.4 * Math.sin(z * 0.23));
                    for (int y = 0; y < Math.round(h); y++) {
                        l.setBlock(new BlockPos(x, suelo + 1 + y, z), nieve, 2 | 16);
                    }
                }
            }
        }
        // piedritas y nieve dispareja en la orilla
        for (int z = -110; z <= 40; z++) {
            int x = (int) Math.ceil(orilla(z)) - 1;
            if (a.nextInt(6) == 0 && Math.abs(z) > 7 && Math.abs(z - MIRADOR) > 9) {
                l.setBlock(new BlockPos(x, suelo + 1, z), Blocks.STONE.defaultBlockState(), 2);
            }
        }
    }

    /** Por donde sale el sol (frente a la mesa y frente al mirador) el horizonte va despejado. */
    static boolean claro(double z) {
        return Math.abs(z) < 15 || Math.abs(z - MIRADOR) < 19;
    }

    static void arboles(ServerLevel l) {
        Random a = new Random(77);
        for (int i = 0; i < 230; i++) {
            int x = -46 + a.nextInt(66), z = -118 + a.nextInt(158);
            double mesa = Math.max(Math.abs(z) - 10.5, x < -26 ? 1 : -1);
            boolean lejosDelMirador = Math.abs(z - MIRADOR) > 13 || x < -20;
            if (x > orilla(z) - 3 || mesa < 0 || !lejosDelMirador || x > -9 && x < 4 && z > 0 && z < 17) {
                continue;
            }
            arbol(l, x, z, a);
        }
        for (int i = 0; i < 90; i++) {
            int z = -145 + a.nextInt(200), x = 104 + a.nextInt(12);
            if (claro(z)) {
                continue;
            }
            int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
            l.setBlock(new BlockPos(x, y - 1, z), Blocks.DIRT.defaultBlockState(), 2);
            comando(l, "place feature minecraft:spruce " + x + " " + y + " " + z);
        }
    }

    private static void arbol(ServerLevel l, int x, int z, Random a) {
        l.setBlock(new BlockPos(x, -61, z), Blocks.DIRT.defaultBlockState(), 2);
        comando(l, "place feature minecraft:" + (a.nextInt(3) == 0 ? "pine" : "spruce") + " " + x + " -60 " + z);
    }

    /** Nieve encima de las ramas y montoncitos en el suelo. */
    static void nevar(ServerLevel l) {
        Random a = new Random(5);
        for (int x = -50; x <= 118; x++) {
            for (int z = -148; z <= 58; z++) {
                int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                BlockPos p = new BlockPos(x, y, z);
                BlockState abajo = l.getBlockState(p.below());
                if (abajo.is(net.minecraft.tags.BlockTags.LEAVES) || abajo.is(Blocks.DIRT)
                        || abajo.is(Blocks.SNOW_BLOCK) && Math.abs(z) > 8 && Math.abs(z - MIRADOR) > 9 && a.nextInt(3) == 0) {
                    l.setBlock(p, Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 1 + a.nextInt(2)), 2 | 16);
                }
            }
        }
    }

    /** Luz de verdad (invisible) para que se vean las caras: de la mesa, de la silla y del mirador. */
    static void alumbrar(ServerLevel l, int mesa, int mirador) {
        for (int x = -15; x <= 1; x += 4) {
            for (int z : new int[]{-3, 0, 3}) {
                luz(l, x, -57, z, mesa);
            }
        }
        for (int z = -6; z <= 6; z += 4) {
            luz(l, 9, -58, (int) MIRADOR + z, mirador);
        }
    }

    static void luz(ServerLevel l, int x, int y, int z, int n) {
        BlockPos p = new BlockPos(x, y, z);
        BlockState b = l.getBlockState(p);
        if (b.isAir() || b.is(Blocks.LIGHT)) {
            l.setBlock(p, n <= 0 ? Blocks.AIR.defaultBlockState() : Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, n), 2);
        }
    }

    /** Los postes de las tiras de luces, la parrilla y unas bancas. */
    static void adornos(ServerLevel l) {
        for (int x : new int[]{-15, -7, 1}) {
            for (int z : new int[]{-4, 4}) {
                for (int y = 0; y < 4; y++) {
                    l.setBlock(new BlockPos(x, -60 + y, z), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
                }
            }
        }
    }

    /** El pino de Navidad del mod, terminado: con todos sus adornos, luces, guirnaldas y estrella. */
    static void pino(ServerLevel l, BlockPos b) {
        BlockState p = bloque("navidad:pino_navidad");
        if (p.isAir()) {
            return;
        }
        l.setBlock(b, p, 3);
        BlockState arriba = con(p, "half", "upper");
        l.setBlock(b.above(), arriba, 3);
        l.setBlock(b.above(2), con(arriba, "punta", "true"), 3);
        var be = l.getBlockEntity(b);
        if (be == null) {
            return;
        }
        try {
            Class<?> c = be.getClass();
            String[] lugares = (String[]) c.getField("lugares").get(be);
            String[] mas = {"adorno_esfera_roja", "adorno_pajarito", "adorno_esfera_dorada", "adorno_campanita", "adorno_cristal", "adorno_copo", "adorno_galleta",
                    "adorno_esfera_azul", "adorno_baston", "adorno_mono", "adorno_renito", "adorno_pinguino"};
            for (int i = 0; i < lugares.length; i++) {
                lugares[i] = mas[i % mas.length];
            }
            int n = c.getField("MAX_TIRAS").getInt(null);
            c.getField("luces").setInt(be, n);
            c.getField("guirnaldas").setInt(be, n);
            c.getField("punta").set(be, "punta_polar");
            be.setChanged();
            l.sendBlockUpdated(b, l.getBlockState(b), l.getBlockState(b), 3);
        } catch (ReflectiveOperationException e) {
            com.axeliscore.AxelisCore.LOGGER.warn("FIN pino: {}", e.toString());
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static BlockState con(BlockState s, String prop, String valor) {
        for (net.minecraft.world.level.block.state.properties.Property p : s.getProperties()) {
            if (p.getName().equals(prop)) {
                var v = p.getValue(valor);
                if (v.isPresent()) {
                    return (BlockState) s.setValue(p, (Comparable) v.get());
                }
            }
        }
        return s;
    }

    // ------------------------------------------------------------------ la mesa (cliente)

    /** Una silla con respaldo; {@code giro}: hacia dónde ve quien se sienta (0 = sur, 90 = oeste, 180 = norte). */
    static void silla(double x, double z, float giro, boolean bonita, String grupo) {
        BlockState m = (bonita ? Blocks.STRIPPED_DARK_OAK_WOOD : Blocks.SPRUCE_PLANKS).defaultBlockState(), pata = (bonita ? Blocks.STRIPPED_DARK_OAK_WOOD : Blocks.STRIPPED_SPRUCE_LOG).defaultBlockState();
        double w = bonita ? 0.78 : 0.52, h = ASIENTO;
        pieza(m, x, z, giro, 0, h - 0.07, 0, w, 0.07, w, grupo);
        for (int i = 0; i < 4; i++) {
            double px = ((i & 1) == 0 ? -1 : 1) * (w / 2 - 0.045), pz = ((i & 2) == 0 ? -1 : 1) * (w / 2 - 0.045);
            boolean atras = pz < 0;
            pieza(pata, x, z, giro, px, PISO, pz, 0.075, atras ? (bonita ? 1.52 : 1.08) : 0.46, 0.075, grupo);
        }
        double z0 = -(w / 2 - 0.045);
        if (bonita) {
            BlockState rojo = Blocks.RED_WOOL.defaultBlockState(), oro = Blocks.GOLD_BLOCK.defaultBlockState();
            pieza(rojo, x, z, giro, 0, h, 0.02, w * 0.86, 0.075, w * 0.84, grupo);            // cojín
            pieza(rojo, x, z, giro, 0, h + 0.20, z0 + 0.03, w * 0.72, 0.60, 0.05, grupo);      // respaldo acolchado
            pieza(m, x, z, giro, 0, h + 0.14, z0, w, 0.07, 0.07, grupo);
            pieza(m, x, z, giro, 0, h + 0.80, z0, w, 0.10, 0.08, grupo);
            pieza(m, x, z, giro, 0, h + 0.90, z0, w * 0.6, 0.07, 0.07, grupo);
            for (int s = -1; s <= 1; s += 2) {
                pieza(oro, x, z, giro, s * (w / 2 - 0.045), PISO + 1.52, z0, 0.10, 0.10, 0.10, grupo);
                pieza(m, x, z, giro, s * (w / 2 - 0.045), h + 0.24, 0.02, 0.07, 0.05, w * 0.9, grupo);      // brazos
                pieza(pata, x, z, giro, s * (w / 2 - 0.045), h, w / 2 - 0.07, 0.06, 0.25, 0.06, grupo);
            }
        } else {
            for (int i = 0; i < 2; i++) {
                pieza(m, x, z, giro, 0, h + 0.22 + i * 0.22, z0, w, 0.11, 0.045, grupo);
            }
        }
    }

    /** Un pedazo de mueble: (dx, dz) con +z al frente de quien se sienta. */
    private static void pieza(BlockState b, double x, double z, float giro, double dx, double y, double dz, double ex, double ey, double ez, String grupo) {
        double r = Math.toRadians(giro), s = Math.sin(r), c = Math.cos(r);
        Cosas.bloque(b, x + dx * c - dz * s, y, z + dx * s + dz * c, ex, ey, ez).giro(giro).grupo(grupo);
    }

    /** Un plato con comida enfrente de cada lugar, su vaso y su linterna. */
    private static final String[] COMIDA = {"minecraft:cooked_beef", "navidad:tamal", "minecraft:bread", "minecraft:cooked_chicken", "navidad:bunuelo", "minecraft:pumpkin_pie",
            "navidad:galleta_jengibre", "minecraft:cooked_porkchop", "minecraft:baked_potato"};

    static void mesa() {
        Random a = new Random(12);
        BlockState tabla = Blocks.SPRUCE_PLANKS.defaultBlockState(), tronco = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        // tablas a lo largo
        for (double x = PUNTA; x < FIN - 0.01; x += (FIN - PUNTA) / 13) {
            double w = (FIN - PUNTA) / 13;
            for (int k = 0; k < 2; k++) {
                Cosas.bloque(tabla, x + w / 2, MESA - 0.07, (k - 0.5) * 1.0, w, 0.07, 1.0).grupo("mesa");
            }
        }
        for (double x : new double[]{PUNTA + 0.5, -10, -6, FIN - 0.6}) {
            for (int k = -1; k <= 1; k += 2) {
                Cosas.bloque(tronco, x, PISO, k * 0.6, 0.14, 0.88, 0.14).grupo("mesa");
            }
            Cosas.bloque(tronco, x, MESA - 0.19, 0, 0.12, 0.12, 1.5).grupo("mesa");
        }
        // camino de tela
        for (int i = 0; i < 13; i++) {
            double w = (FIN - PUNTA) / 13;
            Cosas.bloque(Blocks.RED_WOOL.defaultBlockState(), PUNTA + w * (i + 0.5), MESA, 0, w, 0.006, 0.42).grupo("mesa");
        }
        for (int lado = -1; lado <= 1; lado += 2) {
            for (int i = 0; i < POR_LADO; i++) {
                double x = lugarX(i);
                if (lado > 0 && i == POR_LADO - 1) {
                    continue;
                }
                String g = (lado < 0 ? "n" : "s") + i;
                silla(x, lado * FILA, lado < 0 ? 0 : 180, false, "silla_" + g);
                servicio(x, lado * 0.74, lado, a, i + (lado > 0 ? 4 : 0), g);
                Cosas.Linterna l = new Cosas.Linterna(new Vec3(x + (i == 0 && lado > 0 ? -0.42 : 0.40), MESA, lado * 0.52), 0.30F, 1F, a.nextFloat());
                l.giro = a.nextFloat() * 0.6F;
                l.grupo = g;
                Cosas.LINTERNAS.add(l);
            }
        }
        // al centro: velas bajitas, pan, pasteles, ponche, rosca
        String[] centro = {"b:minecraft:cake", "navidad:rosca_reyes", "b:navidad:galletas_leche", "navidad:pavo_navideno", "b:navidad:nochebuena", "minecraft:bread",
                "b:navidad:taza_chocolate", "navidad:mandarina", "b:minecraft:cake", "navidad:pavo_navideno", "b:navidad:nochebuena", "navidad:rosca_reyes"};
        for (int i = 0; i < centro.length - 1; i++) {
            double x = -3.75 - i * 0.90;
            String c = centro[i];
            if (c.startsWith("b:")) {
                Cosas.bloque(bloque(c.substring(2)), x, MESA, 0, 0.52, 0.42, 0.52).giro(a.nextInt(4) * 90 + 12).salta(0.5F).grupo("centro");
            } else {
                Cosas.bloque(Blocks.SMOOTH_QUARTZ.defaultBlockState(), x, MESA, 0, 0.50, 0.03, 0.50).giro(a.nextInt(40)).salta(0.35F).grupo("centro");
                for (int k = 0; k < 3; k++) {
                    Cosas.item(objeto(c), x + (a.nextDouble() - 0.5) * 0.14, MESA + 0.045 + k * 0.022, (a.nextDouble() - 0.5) * 0.14, 0.36, a.nextInt(360), 90).salta(0.7F + 0.2F * k).grupo("centro");
                }
            }
            vela(x + 0.47, i % 2 == 0 ? 0.13 : -0.13, 0.7 + a.nextDouble() * 0.5);
        }
        // el celular prendido y las cartas del álbum
        ItemStack cel = objeto("celular:phone");
        cel.getOrCreateTag().putInt("CustomModelData", 1);
        Cosas.item(cel, lugarX(1) - 0.52, MESA + 0.03, -0.50, 0.42, 200, -90).grupo("celular").brilla = true;
        String[] cartas = {"carta_fosu", "carta_cookie", "carta_rafa", "carta_ender_dragon"};
        for (int i = 0; i < cartas.length; i++) {
            Cosas.item(objeto("mundos_de_axelis:" + cartas[i]), lugarX(1) - 0.56 - i * 0.085, MESA + 0.012 + i * 0.006, 0.42 + 0.02 * i, 0.26, 150 + i * 14, -90).salta(0.9F).grupo("cartas");
        }
        // la silla vacía y su linterna apagada
        silla(-0.12, 0, 90, true, "vacia");
        vela(-1.36, -0.34, 1.0);
        vela(-2.35, 0.10, 0.7);
        Cosas.Linterna mia = new Cosas.Linterna(new Vec3(-1.42, MESA, 0.40), 0.36F, 0F, 0.4F);
        mia.grupo = "vacia";
        Cosas.LINTERNAS.add(mia);
        // las tiras de luces, de poste a poste
        double y = PISO + 3.95;
        int[] xs = {-15, -7, 1};
        for (int k = 0; k < 2; k++) {
            double x0 = xs[k] + 0.5, x1 = xs[k + 1] + 0.5;
            tira(new Vec3(x0, y, -3.5), new Vec3(x1, y, -3.5), 0.55);
            tira(new Vec3(x0, y, 4.5), new Vec3(x1, y, 4.5), 0.55);
            Cosas.cruz = true;
            tira(new Vec3(x0, y, -3.5), new Vec3(x1, y, 4.5), 0.75);
            tira(new Vec3(x0, y, 4.5), new Vec3(x1, y, -3.5), 0.75);
            Cosas.cruz = false;
        }
    }

    private static void servicio(double x, double z, int lado, Random a, int n, String g) {
        Cosas.bloque(Blocks.SMOOTH_QUARTZ.defaultBlockState(), x, MESA, z, 0.36, 0.025, 0.36).giro(a.nextInt(12) - 6).salta(0.5F).grupo("plato_" + g);
        String c = COMIDA[n % COMIDA.length];
        Cosas.item(objeto(c), x, MESA + 0.045, z, 0.30, a.nextInt(360), 90).salta(1F).grupo("plato_" + g);
        // vaso de ponche
        Cosas.bloque(Blocks.RED_TERRACOTTA.defaultBlockState(), x - 0.30, MESA, z - lado * 0.06, 0.10, 0.15, 0.10).salta(0.4F).grupo("vaso_" + g);
    }

    static void vela(double x, double z, double alto) {
        Cosas.bloque(Blocks.QUARTZ_BLOCK.defaultBlockState(), x, MESA, z, 0.085, 0.14 * alto, 0.085).grupo("vela");
        Cosas.LLAMAS.add(new double[]{x, MESA + 0.14 * alto + 0.02, z});
    }

    private static void tira(Vec3 a, Vec3 b, double cuelga) {
        int n = (int) Math.round(a.distanceTo(b) / 0.62);
        Vec3 antes = a;
        for (int i = 1; i <= n; i++) {
            double k = i / (double) n;
            Vec3 p = a.lerp(b, k).add(0, -4 * cuelga * k * (1 - k), 0);
            (Cosas.cruz ? Cosas.CABLES2 : Cosas.CABLES).add(new Vec3[]{antes, p});
            if (i < n) {
                (Cosas.cruz ? Cosas.FOCOS2 : Cosas.FOCOS).add(new double[]{p.x, p.y - 0.09, p.z, i % 3 / 2.0});
            }
            antes = p;
        }
    }

    static ServerLevel sv() {
        return Minecraft.getInstance().getSingleplayerServer().overworld();
    }

    static void enServidor(java.util.function.Consumer<ServerLevel> c) {
        var s = Minecraft.getInstance().getSingleplayerServer();
        s.execute(() -> {
            try {
                c.accept(s.overworld());
            } catch (RuntimeException e) {
                com.axeliscore.AxelisCore.LOGGER.warn("FIN servidor", e);
            }
        });
    }
}
//#endif
