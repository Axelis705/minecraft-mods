package com.axeliscore.luz;

import com.axeliscore.AxelisCore;
import com.axeliscore.data.Config;
import com.axeliscore.plat.Plat;
import com.axeliscore.registry.CoreBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.ToIntFunction;

/**
 * Luces dinámicas: lo que alumbra se mueve contigo. Una antorcha, linterna, piedra luminosa o cubeta de lava en la mano (o tirada en
 * el suelo), algo en llamas, un blaze, una bola de fuego, un cohete o un relámpago iluminan de verdad lo que tienen alrededor (también
 * para los demás jugadores, y los monstruos no aparecen donde hay luz). Funciona poniendo una luz invisible ({@link LuzBlock}) que el
 * servidor mueve cada 2 ticks; de día al aire libre no se pone (no se notaría).
 * <pre>
 *     Luces.entidad(jefe, 12);                        // el jefe brilla siempre (0 = quitar)
 *     Luces.punto(level, pos, 15, 10);                // destello de luz medio segundo (explosión, hechizo)
 *     Luces.objeto(MisObjetos.CRISTAL.get(), 11);     // mi objeto alumbra en la mano
 *     Luces.regla(e -> e instanceof Fantasma ? 7 : 0);
 * </pre>
 * Opciones en {@code config/axelis_core.json} ({@code luces_dinamicas}, {@code luces_maximo}, {@code luces_objetos}, {@code luces_fuego},
 * {@code luces_criaturas}) y el comando {@code /axeliscore luces [encender|apagar|punto]}.
 */
public final class Luces {
    private Luces() {
    }

    /** Distancia alrededor de cada jugador en la que se buscan cosas que alumbran. */
    private static final double RADIO = 48;

    private static final Map<Integer, Integer> FIJAS = new ConcurrentHashMap<>();
    private static final Map<Item, Integer> OBJETOS = new ConcurrentHashMap<>();
    private static final Map<Item, Integer> CACHE = new ConcurrentHashMap<>();
    private static final List<ToIntFunction<Entity>> REGLAS = new CopyOnWriteArrayList<>();
    private static final List<Object[]> PUNTOS = new CopyOnWriteArrayList<>();
    /** Las luces puestas ahora: dimensión → lugar → fuerza. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, Integer>> PUESTAS = new ConcurrentHashMap<>();
    private static MinecraftServer servidor;
    private static int vuelta;
    private static Boolean activas;
    private static int maximo = 96;
    private static boolean objetos = true, fuego = true, criaturas = true;

    /** Objetos de Minecraft que alumbran aunque no sean bloques de luz. */
    private static final Map<String, Integer> VANILLA = Map.ofEntries(Map.entry("minecraft:lava_bucket", 15), Map.entry("minecraft:blaze_rod", 10),
            Map.entry("minecraft:blaze_powder", 8), Map.entry("minecraft:fire_charge", 12), Map.entry("minecraft:glow_ink_sac", 7),
            Map.entry("minecraft:glow_berries", 9), Map.entry("minecraft:magma_cream", 6), Map.entry("minecraft:nether_star", 12),
            Map.entry("minecraft:dragon_breath", 7), Map.entry("minecraft:spectral_arrow", 6), Map.entry("minecraft:glowstone_dust", 8),
            Map.entry("minecraft:end_crystal", 12), Map.entry("minecraft:experience_bottle", 5), Map.entry("minecraft:ender_eye", 5));
    /** Criaturas y cosas que alumbran solas. */
    private static final Map<String, Integer> TIPOS = Map.ofEntries(Map.entry("blaze", 12), Map.entry("magma_cube", 9), Map.entry("glow_squid", 8),
            Map.entry("spectral_arrow", 8), Map.entry("small_fireball", 13), Map.entry("fireball", 14), Map.entry("dragon_fireball", 12),
            Map.entry("tnt", 10), Map.entry("experience_orb", 5), Map.entry("lightning_bolt", 15), Map.entry("end_crystal", 13),
            Map.entry("firework_rocket", 12), Map.entry("allay", 6), Map.entry("shulker_bullet", 8), Map.entry("wither_skull", 6));

    public static void init() {
        AxelisCore.onServerTick(Luces::tick);
    }

    // ------------------------------------------------------------------ lo que pueden usar los mods

    /** Una luz que sigue a esta entidad mientras exista (0 = quitarla). Si además alumbra sola, se usa la más fuerte. */
    public static void entidad(Entity e, int nivel) {
        if (nivel <= 0) {
            FIJAS.remove(e.getId());
        } else {
            FIJAS.put(e.getId(), Math.min(15, nivel));
        }
    }

    public static void quitar(Entity e) {
        FIJAS.remove(e.getId());
    }

    /** Un destello de luz en un punto durante unos ticks (explosiones, hechizos, relámpagos...). */
    public static void punto(ServerLevel level, Vec3 pos, int nivel, int ticks) {
        if (nivel <= 0 || ticks <= 0) {
            return;
        }
        PUNTOS.add(new Object[] {level.dimension(), pos, Math.min(15, nivel), level.getServer().getTickCount() + (long) ticks});
    }

    /** Este objeto alumbra en la mano o tirado en el suelo (0 = que no alumbre aunque sea un bloque de luz). */
    public static void objeto(Item item, int nivel) {
        OBJETOS.put(item, Math.max(0, Math.min(15, nivel)));
        CACHE.remove(item);
    }

    /** Una regla propia: cuánta luz da una entidad (0 = nada). */
    public static void regla(ToIntFunction<Entity> r) {
        REGLAS.add(r);
    }

    public static boolean activas() {
        if (activas == null) {
            leerOpciones();
        }
        return activas;
    }

    /** Prende o apaga las luces dinámicas (se guarda en las opciones). */
    public static void activar(boolean on) {
        activas = on;
        Config c = Config.of(AxelisCore.MODID);
        c.set("luces_dinamicas", on);
        c.save();
    }

    private static void leerOpciones() {
        Config c = Config.of(AxelisCore.MODID);
        activas = c.bool("luces_dinamicas", true, "Luces que se mueven: antorchas y linternas en la mano, cosas en llamas, blazes, bolas de fuego...");
        maximo = c.num("luces_maximo", 96, 0, 512, "Cuántas luces dinámicas a la vez como máximo (por mundo)");
        objetos = c.bool("luces_objetos", true, "Los objetos que alumbran (antorchas, linternas, lava...) alumbran en la mano y tirados");
        fuego = c.bool("luces_fuego", true, "Lo que está en llamas alumbra");
        criaturas = c.bool("luces_criaturas", true, "Blazes, cubos de magma, calamares brillantes, bolas de fuego, cohetes y relámpagos alumbran");
    }

    // ------------------------------------------------------------------ cuánta luz da algo (sirve también en el cliente)

    /** Cuánta luz da esta entidad sola (lo que lleva en la mano, si está en llamas, si es un blaze...); 0 = nada. */
    public static int nivelDe(Entity e) {
        if (e == null || e.isRemoved() || e.isSpectator()) {
            return 0;
        }
        if (activas == null) {
            leerOpciones();
        }
        int n = 0;
        boolean agua = e.isUnderWater();
        if (objetos) {
            if (e instanceof LivingEntity le) {
                n = Math.max(nivelObjeto(le.getMainHandItem(), agua), nivelObjeto(le.getOffhandItem(), agua));
            } else if (e instanceof ItemEntity it) {
                n = nivelObjeto(it.getItem(), e.isInWater());
            }
        }
        if (criaturas) {
            var key = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
            if (key != null && "minecraft".equals(key.getNamespace())) {
                Integer t = TIPOS.get(key.getPath());
                if (t != null) {
                    n = Math.max(n, t);
                }
            }
        }
        if (fuego && e.isOnFire()) {
            n = Math.max(n, 12);
        }
        for (ToIntFunction<Entity> r : REGLAS) {
            try {
                n = Math.max(n, r.applyAsInt(e));
            } catch (RuntimeException ex) {
                // una regla de un mod falló: se ignora
            }
        }
        return Math.max(0, Math.min(15, n));
    }

    /** Cuánta luz da un objeto (en la mano o tirado); bajo el agua, lo que es de fuego no alumbra. */
    public static int nivelObjeto(ItemStack st, boolean bajoAgua) {
        if (st == null || st.isEmpty()) {
            return 0;
        }
        Item it = st.getItem();
        int n = CACHE.computeIfAbsent(it, Luces::calcularObjeto);
        if (n > 0 && bajoAgua && deFuego(it)) {
            return 0;
        }
        return n;
    }

    private static int calcularObjeto(Item it) {
        Integer m = OBJETOS.get(it);
        if (m != null) {
            return m;
        }
        String id = Plat.itemId(it);
        Integer v = VANILLA.get(id);
        if (v != null) {
            return v;
        }
        if (it instanceof BlockItem bi) {
            try {
                return bi.getBlock().defaultBlockState().getLightEmission();
            } catch (RuntimeException e) {
                return 0;
            }
        }
        return 0;
    }

    /** ¿Es algo de fuego? (antorchas, fogatas, linternas de fuego, lava, blaze...). */
    public static boolean deFuego(Item it) {
        String id = Plat.itemId(it);
        return id.contains("torch") || id.contains("campfire") || id.contains("lava") || id.contains("blaze") || id.contains("fire_charge")
                || id.contains("lantern") && !id.contains("sea_lantern");
    }

    /** ¿Es de alma (llama azul)? Para el color del brillo. */
    public static boolean deAlma(Item it) {
        return Plat.itemId(it).contains("soul");
    }

    // ------------------------------------------------------------------ cada 2 ticks en el servidor

    /** ¿Esta luz la está usando algo? (las que no, se borran solas). */
    public static boolean enUso(Level level, BlockPos pos) {
        Map<BlockPos, Integer> m = PUESTAS.get(level.dimension());
        return m != null && m.containsKey(pos);
    }

    /** Cuántas luces dinámicas hay puestas ahora. */
    public static int cuantas() {
        int n = 0;
        for (Map<BlockPos, Integer> m : PUESTAS.values()) {
            n += m.size();
        }
        return n;
    }

    /** Quita una luz (y deja el agua si estaba en el agua). */
    static void borrar(Level level, BlockPos pos, BlockState st) {
        if (st.getBlock() instanceof LuzBlock) {
            level.setBlock(pos, st.getValue(LuzBlock.AGUA) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private static void tick(MinecraftServer s) {
        if (s != servidor) {
            servidor = s;                                  // otro mundo (o se volvió a abrir): se empieza de cero
            PUESTAS.clear();
            PUNTOS.clear();
            FIJAS.clear();
        }
        if (++vuelta % 2 != 0) {
            return;
        }
        long now = s.getTickCount();
        PUNTOS.removeIf(p -> (long) p[3] <= now);
        Map<ResourceKey<Level>, Map<BlockPos, Integer>> quiere = new HashMap<>();
        if (activas()) {
            for (ServerLevel level : s.getAllLevels()) {
                if (level.players().isEmpty()) {
                    continue;
                }
                Map<BlockPos, Integer> m = new HashMap<>();
                Set<Integer> vistas = new HashSet<>();
                int cuenta = 0;
                buscar:
                for (ServerPlayer pl : level.players()) {
                    for (Entity e : level.getEntities((Entity) null, pl.getBoundingBox().inflate(RADIO), x -> true)) {
                        if (!vistas.add(e.getId())) {
                            continue;
                        }
                        int n = Math.max(nivelDe(e), FIJAS.getOrDefault(e.getId(), 0));
                        if (n < 4) {
                            continue;
                        }
                        BlockPos bp = lugar(level, e);
                        if (bp == null || !seNota(level, bp, n)) {
                            continue;
                        }
                        m.merge(bp, n, Math::max);
                        if (++cuenta >= maximo) {
                            break buscar;
                        }
                    }
                }
                for (Object[] p : PUNTOS) {
                    if (level.dimension().equals(p[0])) {
                        BlockPos bp = libreCerca(level, BlockPos.containing((Vec3) p[1]));
                        if (bp != null) {
                            m.merge(bp, (int) p[2], Math::max);
                        }
                    }
                }
                if (!m.isEmpty()) {
                    quiere.put(level.dimension(), m);
                }
            }
        }
        aplicar(s, quiere);
        // las fijas de entidades que ya no existen
        if (vuelta % 200 == 0 && !FIJAS.isEmpty()) {
            Set<Integer> vivas = new HashSet<>();
            for (ServerLevel level : s.getAllLevels()) {
                for (Entity e : level.getAllEntities()) {
                    if (FIJAS.containsKey(e.getId())) {
                        vivas.add(e.getId());
                    }
                }
            }
            FIJAS.keySet().retainAll(vivas);
        }
    }

    /** Quita las luces que ya no van y pone (o cambia de fuerza) las nuevas. */
    private static void aplicar(MinecraftServer s, Map<ResourceKey<Level>, Map<BlockPos, Integer>> quiere) {
        for (Iterator<Map.Entry<ResourceKey<Level>, Map<BlockPos, Integer>>> it = PUESTAS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<ResourceKey<Level>, Map<BlockPos, Integer>> en = it.next();
            ServerLevel level = s.getLevel(en.getKey());
            Map<BlockPos, Integer> nuevas = quiere.getOrDefault(en.getKey(), Map.of());
            List<BlockPos> quitar = new ArrayList<>();
            for (BlockPos p : en.getValue().keySet()) {
                if (!nuevas.containsKey(p)) {
                    quitar.add(p);
                }
            }
            for (BlockPos p : quitar) {
                en.getValue().remove(p);
                if (level != null && level.isLoaded(p)) {
                    borrar(level, p, level.getBlockState(p));
                }
            }
            if (en.getValue().isEmpty()) {
                it.remove();
            }
        }
        for (Map.Entry<ResourceKey<Level>, Map<BlockPos, Integer>> en : quiere.entrySet()) {
            ServerLevel level = s.getLevel(en.getKey());
            if (level == null) {
                continue;
            }
            Map<BlockPos, Integer> puestas = PUESTAS.computeIfAbsent(en.getKey(), k -> new ConcurrentHashMap<>());
            for (Map.Entry<BlockPos, Integer> q : en.getValue().entrySet()) {
                BlockPos p = q.getKey();
                int n = q.getValue();
                if (!level.isLoaded(p)) {
                    continue;
                }
                BlockState st = level.getBlockState(p);
                boolean nuestra = st.getBlock() instanceof LuzBlock;
                if (nuestra && st.getValue(LuzBlock.NIVEL) == n) {
                    puestas.put(p, n);
                    continue;
                }
                if (!nuestra && !libre(st)) {
                    continue;
                }
                boolean agua = nuestra ? st.getValue(LuzBlock.AGUA) : st.getBlock() == Blocks.WATER;
                level.setBlock(p, CoreBlocks.LUZ.get().defaultBlockState().setValue(LuzBlock.NIVEL, n).setValue(LuzBlock.AGUA, agua), 2);
                puestas.put(p, n);
            }
        }
    }

    /** Dónde poner la luz de esta entidad: a la altura de sus ojos (o justo arriba o abajo si ahí no cabe). */
    private static BlockPos lugar(ServerLevel level, Entity e) {
        BlockPos ojo = BlockPos.containing(e.getX(), e.getEyeY(), e.getZ());
        return libreCerca(level, ojo);
    }

    private static BlockPos libreCerca(ServerLevel level, BlockPos b) {
        if (!level.isLoaded(b)) {
            return null;
        }
        for (BlockPos c : new BlockPos[] {b, b.above(), b.below()}) {
            BlockState st = level.getBlockState(c);
            if (libre(st) || st.getBlock() instanceof LuzBlock) {
                return c;
            }
        }
        return null;
    }

    /** Aire o agua quieta (ahí se puede poner una luz). */
    private static boolean libre(BlockState st) {
        return st.isAir() || st.getBlock() == Blocks.WATER && st.getFluidState().isSource();
    }

    /** ¿Se notaría? De día al aire libre el cielo ya alumbra más que la luz: no se pone. */
    private static boolean seNota(ServerLevel level, BlockPos p, int n) {
        return level.getBrightness(LightLayer.SKY, p) - level.getSkyDarken() < n;
    }

    // ------------------------------------------------------------------ comando

    /** {@code /axeliscore luces [encender|apagar|punto <fuerza> <ticks>]}. */
    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> nodo() {
        var cmd = net.minecraft.commands.Commands.literal("luces").requires(Plat::isOp).executes(c -> {
            String t = "Luces dinámicas: " + (activas() ? "encendidas" : "apagadas") + " · " + cuantas() + " puestas · máximo " + maximo;
            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(t), false);
            AxelisCore.LOGGER.info("AXCORE_LUCES activas={} puestas={}", activas(), cuantas());
            return cuantas();
        });
        cmd.then(net.minecraft.commands.Commands.literal("encender").executes(c -> {
            activar(true);
            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("Luces dinámicas encendidas"), true);
            return 1;
        }));
        cmd.then(net.minecraft.commands.Commands.literal("apagar").executes(c -> {
            activar(false);
            c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("Luces dinámicas apagadas"), true);
            return 1;
        }));
        cmd.then(net.minecraft.commands.Commands.literal("punto")
                .then(net.minecraft.commands.Commands.argument("fuerza", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 15))
                        .then(net.minecraft.commands.Commands.argument("ticks", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 12000))
                                .executes(c -> {
                                    punto(c.getSource().getLevel(), c.getSource().getPosition(),
                                            com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "fuerza"),
                                            com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "ticks"));
                                    return 1;
                                }))));
        return cmd;
    }
}
