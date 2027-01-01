package com.axelismon.serie;

import com.axelismon.Axelismon;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Las construcciones de la isla no se rompen. Dentro de las ciudades no se toca nada (salvo el local o la parcela de uno); afuera solo se pueden
 * romper las cosas de la naturaleza y lo que haya puesto un jugador. Cada pedazo de mundo recuerda qué bloques pusieron los jugadores.
 */
public final class Proteccion {
    private Proteccion() {
    }

    /** Las ciudades, con todas sus casas: x0, z0, x1, z1 y la altura del suelo. */
    private static final int[][] CIUDADES = {
            {-190, 770, 190, 1130, 70}, {-830, 522, -520, 832, 88}, {-1140, -160, -800, 170, 100}, {-950, -900, -510, -540, 80}, {-156, -1100, 156, -788, 123},
            {524, -842, 836, -530, 94}, {844, -130, 1152, 180, 72}, {516, 512, 826, 824, 88}, {-156, -156, 156, 156, 138},
            {-272, 402, -56, 618, 93}, {-421, 264, -369, 316, 100}, {340, -401, 392, -349, 110}, {363, 314, 415, 366, 110}, {-410, -372, -374, -336, 110}};
    /** Los campamentos (el de cada torre y los de los entrenadores), a la redonda de cada una. */
    private static final int CAMPAMENTO = 18;
    /** Hasta dónde hacia abajo llega la ciudad: más abajo son cuevas. */
    private static final int SOTANO = 24;

    private static final Pattern NATURAL = Pattern.compile("(.*_)?terracotta|stone|deepslate|granite|diorite|andesite|calcite|tuff|basalt|blackstone|sandstone|red_sandstone|dripstone_block|pointed_dripstone"
            + "|dirt|coarse_dirt|rooted_dirt|grass_block|podzol|mycelium|mud|clay|gravel|suspicious_gravel|sand|suspicious_sand|red_sand|snow|snow_block|powder_snow|ice|packed_ice|blue_ice|magma_block|obsidian|netherrack"
            + "|moss_block|moss_carpet|.*_ore|infested_.*|(small_|medium_|large_)?(amethyst|budding).*|.*_cluster|.*_leaves|short_grass|tall_grass|(large_)?fern|dead_bush|.*vines?|.*vines_plant|cactus|sugar_cane|bamboo|bamboo_sapling"
            + "|lily_pad|(tall_)?seagrass|kelp|kelp_plant|sea_pickle|(dead_)?(tube|brain|bubble|fire|horn)_coral.*|.*mushroom|mushroom_stem|.*mushroom_block|cobweb|glow_lichen|(flowering_)?azalea|hanging_roots|spore_blossom"
            + "|(big|small)_dripleaf.*|.*_sapling|mangrove_(propagule|roots)|muddy_mangrove_roots|pumpkin|melon|.*_stem|sweet_berry_bush|bee_nest|sponge|wet_sponge|pink_petals|big_root|energy_root"
            + "|(.*_)?(apricorn|mint|berry|nut_bush)|pep_up_flower|revival_herb|medicinal_leek|vivichoke_seeds|relic_coin_(pouch|sack)|fire|soul_fire");
    private static final Map<Block, Boolean> SABIDOS = new ConcurrentHashMap<>();

    /** Lo que pusieron los jugadores (y los troncos de los árboles que ya se empezaron a talar), por pedazo de 16x16. */
    private static final AttachmentType<List<Integer>> PUESTOS = AttachmentRegistry.createPersistent(
            ResourceLocation.fromNamespaceAndPath(Axelismon.ID, "puestos"), Codec.INT.listOf());

    static void registrar() {
        Axelismon.LOG.debug("Protección lista: {}", PUESTOS.identifier());
    }

    /** ¿Este mundo es la isla y la protección está prendida? */
    public static boolean activa(Level w) {
        return !w.isClientSide && w.dimension() == Level.OVERWORLD && Datos.get().estructuras && Datos.get().cupulas.containsKey("zona2");
    }

    /** ¿Ese lugar es parte de una ciudad? */
    public static boolean ciudad(BlockPos p) {
        for (int[] c : CIUDADES) {
            if (p.getX() >= c[0] && p.getZ() >= c[1] && p.getX() <= c[2] && p.getZ() <= c[3] && p.getY() > c[4] - SOTANO) {
                return true;
            }
        }
        for (Entrenador t : Entrenador.todos().values()) {
            if ((t.torre || t.campamento) && Math.abs(p.getX() - t.puesto[0]) <= CAMPAMENTO && Math.abs(p.getZ() - t.puesto[2]) <= CAMPAMENTO && p.getY() > t.puesto[1] - (t.torre ? 21 : 1) - SOTANO / 3.0) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ lo que pusieron los jugadores

    private static int clave(BlockPos p) {
        return (p.getY() + 2048) << 8 | (p.getZ() & 15) << 4 | p.getX() & 15;
    }

    public static boolean puesto(Level w, BlockPos p) {
        List<Integer> l = w.getChunkAt(p).getAttached(PUESTOS);
        return l != null && java.util.Collections.binarySearch(l, clave(p)) >= 0;
    }

    private static void apuntar(Level w, BlockPos p) {
        LevelChunk c = w.getChunkAt(p);
        List<Integer> l = c.getAttachedOrElse(PUESTOS, List.of());
        int k = clave(p);
        int i = java.util.Collections.binarySearch(l, k);
        if (i < 0) {
            Integer[] n = new Integer[l.size() + 1];
            for (int j = 0; j < n.length; j++) {
                n[j] = j < -i - 1 ? l.get(j) : j == -i - 1 ? (Integer) k : l.get(j - 1);
            }
            c.setAttached(PUESTOS, List.of(n));
        }
    }

    /** Un jugador puso un bloque ahí (con su otra mitad, si es puerta, cama o máquina de dos pisos). */
    public static void alPuesto(Level w, BlockPos p) {
        if (!activa(w)) {
            return;
        }
        BlockState b = w.getBlockState(p);
        if (b.isAir()) {
            return;
        }
        apuntar(w, p);
        if (b.getBlock() instanceof BedBlock) {
            BlockPos q = p.relative(BedBlock.getConnectedDirection(b));
            if (w.getBlockState(q).is(b.getBlock())) {
                apuntar(w, q);
            }
        } else if (b.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && b.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER
                || b.hasBlockEntity() && w.getBlockState(p.above()).is(b.getBlock()) && !w.getBlockState(p.above()).equals(b)) {
            apuntar(w, p.above());
        }
    }

    // ------------------------------------------------------------------ qué se puede romper

    static boolean natural(BlockState b) {
        return b.isAir() || b.liquid() || SABIDOS.computeIfAbsent(b.getBlock(), k -> {
            String n = BuiltInRegistries.BLOCK.getKey(k).getPath();
            return NATURAL.matcher(n).matches() || b.is(net.minecraft.tags.BlockTags.FLOWERS) || b.is(net.minecraft.tags.BlockTags.CROPS) || tronco(b);
        });
    }

    private static boolean tronco(BlockState b) {
        String n = BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath();
        return !n.startsWith("stripped_") && (n.endsWith("_log") || n.endsWith("_wood"));
    }

    /** Sin contar parcelas ni minas: ¿ese bloque se puede romper? */
    public static boolean libre(Level w, BlockPos p) {
        if (!activa(w)) {
            return true;
        }
        if (ciudad(p)) {
            return false;
        }
        if (puesto(w, p)) {
            return true;
        }
        BlockState b = w.getBlockState(p);
        if (!natural(b)) {
            return false;
        }
        if (tronco(b)) {
            return arbol(w, p);
        }
        // la tierra o la piedra pegada a una construcción es parte de ella
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
            if (!natural(w.getBlockState(q)) && !puesto(w, q)) {
                return false;
            }
        }
        return true;
    }

    /** Un tronco es de árbol si el grupo de troncos pegados toca hojas; las vigas de una casa, no. */
    private static boolean arbol(Level w, BlockPos p) {
        Set<BlockPos> van = new HashSet<>();
        Deque<BlockPos> cola = new ArrayDeque<>();
        van.add(p.immutable());
        cola.add(p.immutable());
        boolean hojas = false;
        while (!cola.isEmpty() && van.size() < 220) {
            BlockPos a = cola.poll();
            for (Direction d : Direction.values()) {
                hojas |= w.getBlockState(a.relative(d)).getBlock() instanceof LeavesBlock;
            }
            for (BlockPos q : BlockPos.betweenClosed(a.offset(-1, -1, -1), a.offset(1, 1, 1))) {
                if (!van.contains(q) && tronco(w.getBlockState(q)) && w.isLoaded(q)) {
                    BlockPos r = q.immutable();
                    van.add(r);
                    cola.add(r);
                }
            }
        }
        if (hojas) {
            // lo que quede del árbol se puede seguir talando aunque se le caigan las hojas
            van.forEach(q -> apuntar(w, q));
        }
        return hojas;
    }

    /** Explosiones, fuego y criaturas: no respetan a nadie, así que tampoco tocan las construcciones ni los locales. */
    public static boolean aguanta(Level w, BlockPos p) {
        return activa(w) && !w.getBlockState(p).isAir() && !libre(w, p);
    }

    public static Set<String> revisar(List<String> nombres) {
        Set<String> r = new HashSet<>();
        nombres.forEach(n -> {
            if (natural(BuiltInRegistries.BLOCK.get(ResourceLocation.parse(n)).defaultBlockState())) {
                r.add(n);
            }
        });
        return r;
    }

    static String ciudades() {
        return Arrays.deepToString(CIUDADES);
    }
}
