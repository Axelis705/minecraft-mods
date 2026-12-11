package com.olvidado;

import com.mojang.brigadier.CommandDispatcher;
import com.olvidado.plat.Plat;
import com.olvidado.tumba.Tumba;
import com.olvidado.tumba.TumbaBE;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * /olvidado prueba (operadores): prueba cada mejora en el servidor con un jugador de mentira y escribe "PRUEBA_OLVIDADO ..." en el
 * registro (el CI lo revisa con ci_commands.txt). Usa un rincón junto al punto de aparición del mundo.
 */
public final class Pruebas {
    private Pruebas() {
    }

    static void registrar(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(Olvidado.MODID).requires(Plat::isOp)
                .then(Commands.literal("prueba").executes(c -> {
                    correr(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()));
                    return 1;
                })));
    }

    private static void ok(String que) {
        Olvidado.LOGGER.info("PRUEBA_OLVIDADO {} ok", que);
    }

    private static void mal(String que, Object detalle) {
        Olvidado.LOGGER.info("PRUEBA_OLVIDADO_FALLO {} {}", que, detalle);
    }

    private static void si(boolean b, String que, Object detalle) {
        if (b) {
            ok(que);
        } else {
            mal(que, detalle);
        }
    }

    /**
     * En 26.x ya no hay chunks de aparición siempre cargados: sin jugadores, lo que se pone ahí se descarga enseguida. Así que primero se
     * carga la zona de la prueba a la fuerza y se espera un segundo.
     */
    static void correr(ServerLevel level, BlockPos sp) {
        var s = level.getServer();
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withLevel(level).withSuppressedOutput(),
                String.format(java.util.Locale.ROOT, "forceload add %d %d %d %d", sp.getX() - 16, sp.getZ() - 16, sp.getX() + 48, sp.getZ() + 48));
        Tareas.en(20, () -> correrYa(level, sp));
    }

    static void correrYa(ServerLevel level, BlockPos sp) {
        int x0 = sp.getX() + 6, z0 = sp.getZ() + 6;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
        BlockPos b = new BlockPos(x0, y, z0);
        ServerPlayer f = com.olvidado.plat.JugadorPrueba.de(level);
        Olvidado.LOGGER.info("PRUEBA_OLVIDADO inicio en {}", b);
        // un piso parejo para todo
        for (int dx = -2; dx < 26; dx++) {
            for (int dz = -2; dz < 14; dz++) {
                level.setBlock(b.offset(dx, -1, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int dy = 0; dy < 10; dy++) {
                    level.setBlock(b.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        puertas(level, f, b);
        Tareas.en(6, () -> cosecha(level, f, b.offset(6, 0, 0)));
        Tareas.en(10, () -> losas(level, f, b.offset(6, 0, 4)));
        Tareas.en(14, () -> tumba(level, f, b.offset(6, 0, 8)));
        Tareas.en(18, () -> mascotas(level, f, b.offset(18, 0, 0)));
        Tareas.en(24, () -> soportes(level, f, b.offset(18, 0, 6)));
        Tareas.en(30, () -> hojas(level, f, b.offset(12, 0, 0)));
        Tareas.en(30, Pruebas::descripciones);
    }

    private static void usar(ServerLevel level, ServerPlayer f, BlockPos pos, Direction cara) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(cara.getStepX() * 0.5, cara.getStepY() * 0.5, cara.getStepZ() * 0.5),
                cara, pos, false);
        f.gameMode.useItemOn(f, level, f.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static void puerta(ServerLevel level, BlockPos pos, Direction f, DoorHingeSide h) {
        BlockState d = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, f).setValue(DoorBlock.HINGE, h);
        level.setBlock(pos, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2);
        level.setBlock(pos.above(), d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2);
    }

    private static void puertas(ServerLevel level, ServerPlayer f, BlockPos b) {
        f.setShiftKeyDown(false);
        f.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        // puerta doble mirando al norte: la de bisagra izquierda tiene su pareja al este
        BlockPos a = b, c = b.east();
        puerta(level, a, Direction.NORTH, DoorHingeSide.LEFT);
        puerta(level, c, Direction.NORTH, DoorHingeSide.RIGHT);
        // rejas en fila
        BlockPos g1 = b.offset(0, 0, 4), g2 = g1.east(), g3 = g2.east();
        for (BlockPos g : new BlockPos[]{g1, g2, g3}) {
            level.setBlock(g, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.NORTH), 2);
        }
        // trampillas juntas
        BlockPos t1 = b.offset(0, 0, 8), t2 = t1.east();
        for (BlockPos t : new BlockPos[]{t1, t2}) {
            level.setBlock(t, Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.NORTH)
                    .setValue(TrapDoorBlock.HALF, Half.BOTTOM), 2);
        }
        usar(level, f, a, Direction.SOUTH);
        usar(level, f, g1, Direction.SOUTH);
        usar(level, f, t1, Direction.UP);
        Tareas.en(3, () -> {
            si(level.getBlockState(a).getValue(DoorBlock.OPEN) && level.getBlockState(c).getValue(DoorBlock.OPEN), "puertas",
                    level.getBlockState(a) + " / " + level.getBlockState(c));
            si(level.getBlockState(g2).getValue(FenceGateBlock.OPEN) && level.getBlockState(g3).getValue(FenceGateBlock.OPEN), "rejas",
                    level.getBlockState(g2));
            si(level.getBlockState(t2).getValue(TrapDoorBlock.OPEN), "trampillas", level.getBlockState(t2));
            // y al cerrar una, se cierra la otra
            usar(level, f, c, Direction.SOUTH);
            Tareas.en(3, () -> si(!level.getBlockState(a).getValue(DoorBlock.OPEN) && !level.getBlockState(c).getValue(DoorBlock.OPEN),
                    "puertas_cerrar", level.getBlockState(a)));
        });
    }

    private static void cosecha(ServerLevel level, ServerPlayer f, BlockPos b) {
        level.setBlock(b.below(), Blocks.FARMLAND.defaultBlockState(), 2);
        CropBlock trigo = (CropBlock) Blocks.WHEAT;
        level.setBlock(b, trigo.getStateForAge(trigo.getMaxAge()), 2);
        f.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        usar(level, f, b, Direction.UP);
        Tareas.en(2, () -> {
            BlockState st = level.getBlockState(b);
            List<ItemEntity> sale = level.getEntitiesOfClass(ItemEntity.class, new AABB(b).inflate(1.5));
            boolean trigoSalio = sale.stream().anyMatch(ie -> ie.getItem().is(Items.WHEAT));
            si(st.is(Blocks.WHEAT) && trigo.getAge(st) == 0 && trigoSalio, "cosecha", st + " objetos=" + sale.size());
            sale.forEach(ItemEntity::discard);
        });
    }

    private static void mirar(ServerPlayer f, Vec3 ojo, Vec3 punto) {
        double dx = punto.x - ojo.x, dy = punto.y - ojo.y, dz = punto.z - ojo.z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        f.moveTo(ojo.x, ojo.y - f.getEyeHeight(), ojo.z, yaw, pitch);
        f.setYHeadRot(yaw);
    }

    private static void losas(ServerLevel level, ServerPlayer f, BlockPos b) {
        BlockState doble = Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
        BlockPos l1 = b, l2 = b.east(2);
        level.setBlock(l1, doble, 2);
        level.setBlock(l2, doble, 2);
        f.setShiftKeyDown(false);
        f.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        // la de arriba: mirando desde arriba
        mirar(f, new Vec3(l1.getX() + 0.5, l1.getY() + 2.6, l1.getZ() + 2.0), new Vec3(l1.getX() + 0.5, l1.getY() + 0.95, l1.getZ() + 0.5));
        f.gameMode.destroyBlock(l1);
        // la de abajo: mirando de lado, a la altura de la mitad de abajo
        mirar(f, new Vec3(l2.getX() + 0.5, l2.getY() + 0.25, l2.getZ() + 2.5), new Vec3(l2.getX() + 0.5, l2.getY() + 0.25, l2.getZ() + 0.5));
        f.gameMode.destroyBlock(l2);
        Tareas.en(2, () -> {
            BlockState s1 = level.getBlockState(l1), s2 = level.getBlockState(l2);
            si(s1.is(Blocks.STONE_SLAB) && s1.getValue(SlabBlock.TYPE) == SlabType.BOTTOM, "losa_arriba", s1);
            si(s2.is(Blocks.STONE_SLAB) && s2.getValue(SlabBlock.TYPE) == SlabType.TOP, "losa_abajo", s2);
            long losas = level.getEntitiesOfClass(ItemEntity.class, new AABB(l1).inflate(3)).stream()
                    .filter(ie -> ie.getItem().is(Items.STONE_SLAB)).mapToInt(ie -> ie.getItem().getCount()).sum();
            si(losas == 2, "losa_suelta", "losas=" + losas);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(l1).inflate(3)).forEach(ItemEntity::discard);
        });
    }

    private static void tumba(ServerLevel level, ServerPlayer f, BlockPos b) {
        List<TumbaBE.Cosa> cosas = List.of(new TumbaBE.Cosa(0, new ItemStack(Items.DIAMOND_SWORD)), new TumbaBE.Cosa(5, new ItemStack(Items.BREAD, 7)),
                new TumbaBE.Cosa(36, new ItemStack(Items.IRON_BOOTS)), new TumbaBE.Cosa(-1, new ItemStack(Items.EMERALD, 3)));
        BlockPos pos = Tumba.crear(level, b, f.getUUID(), "Prueba", cosas, Direction.SOUTH);
        if (pos == null || !(level.getBlockEntity(pos) instanceof TumbaBE be)) {
            mal("tumba", "no se creó");
            return;
        }
        be.xp = 30;
        si(be.cosas.size() == 4 && level.getBlockState(pos).is(Registro.TUMBA.get()), "tumba_crear", be.cosas.size());
        f.getInventory().clearContent();
        int n = Tumba.devolver(f, be);
        level.removeBlock(pos, false);
        var inv = f.getInventory();
        si(n == 4 && inv.getItem(0).is(Items.DIAMOND_SWORD) && inv.getItem(5).getCount() == 7 && inv.getItem(36).is(Items.IRON_BOOTS)
                && cuantos(inv, Items.EMERALD) == 3, "tumba_devolver", inv.getItem(0) + " " + inv.getItem(36));
        // si se quita sin abrir, las cosas caen (no se pierden)
        BlockPos p2 = Tumba.crear(level, b.east(2), f.getUUID(), "Prueba", List.of(new TumbaBE.Cosa(1, new ItemStack(Items.GOLD_INGOT, 2))),
                Direction.NORTH);
        level.setBlock(p2, Blocks.AIR.defaultBlockState(), 3);
        long oro = level.getEntitiesOfClass(ItemEntity.class, new AABB(p2).inflate(1.5)).stream().filter(ie -> ie.getItem().is(Items.GOLD_INGOT))
                .count();
        si(oro > 0, "tumba_quitada", "oro=" + oro);
        // al morir: el inventario (con la armadura) pasa a la tumba y queda vacío, así Minecraft ya no tira nada (en 26.x lo tira directo)
        f.getInventory().clearContent();
        f.getInventory().setItem(3, new ItemStack(Items.DIAMOND_PICKAXE));
        f.getInventory().setItem(38, new ItemStack(Items.IRON_CHESTPLATE));
        f.moveTo(b.getX() + 4.5, b.getY(), b.getZ() + 0.5, 0, 0);
        Tumba.conFalso = true;
        try {
            Tumba.murio(f);
        } finally {
            Tumba.conFalso = false;
        }
        // la tumba queda donde cayó o lo más cerca que se pueda: se busca alrededor
        BlockPos p3 = null;
        for (BlockPos q : BlockPos.betweenClosed(f.blockPosition().offset(-2, -2, -2), f.blockPosition().offset(2, 3, 2))) {
            if (level.getBlockEntity(q) instanceof TumbaBE t3 && f.getUUID().equals(t3.dueno)) {
                p3 = q.immutable();
                break;
            }
        }
        boolean vacio = f.getInventory().getItem(3).isEmpty() && f.getInventory().getItem(38).isEmpty();
        boolean guardada = p3 != null && level.getBlockEntity(p3) instanceof TumbaBE be3 && be3.cosas.size() == 2
                && be3.cosas.stream().anyMatch(c -> c.lugar() == 38 && c.stack().is(Items.IRON_CHESTPLATE));
        si(vacio && guardada, "tumba_al_morir", "vacio=" + vacio + " guardada=" + guardada + " en " + p3 + " (jugador en " + f.blockPosition() + ")");
        if (p3 == null) {
            f.getInventory().clearContent();
            return;
        }
        level.setBlock(p3, Blocks.AIR.defaultBlockState(), 3);
        level.getEntitiesOfClass(ItemEntity.class, new AABB(p3).inflate(2)).forEach(net.minecraft.world.entity.Entity::discard);
        f.getInventory().clearContent();
    }

    private static int cuantos(net.minecraft.world.Container inv, net.minecraft.world.item.Item it) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(it)) {
                n += inv.getItem(i).getCount();
            }
        }
        return n;
    }

    private static void mascotas(ServerLevel level, ServerPlayer f, BlockPos b) {
        var w = (net.minecraft.world.entity.TamableAnimal) Plat.create(com.olvidado.plat.Tipos.WOLF, level);
        if (w == null) {
            mal("mascotas", "sin lobo");
            return;
        }
        w.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 0, 0);
        level.addFreshEntity(w);
        w.tame(f);
        f.setShiftKeyDown(false);
        f.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        f.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 2.0, 180, 0);
        float antes = w.getHealth();
        f.attack(w);
        si(w.getHealth() >= antes, "mascotas", "vida " + antes + " -> " + w.getHealth());
        f.setShiftKeyDown(true);
        f.attack(w);
        si(w.getHealth() < antes, "mascotas_agachado", "vida " + antes + " -> " + w.getHealth());
        f.setShiftKeyDown(false);
        w.discard();
    }

    private static void soportes(ServerLevel level, ServerPlayer f, BlockPos b) {
        level.setBlock(b.below(), Blocks.STONE.defaultBlockState(), 2);
        f.setShiftKeyDown(false);
        f.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ARMOR_STAND));
        f.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 3.0, 180, 30);
        usar(level, f, b.below(), Direction.UP);
        Tareas.en(3, () -> {
            List<ArmorStand> st = level.getEntitiesOfClass(ArmorStand.class, new AABB(b).inflate(2));
            if (st.isEmpty()) {
                mal("soportes", "no apareció el soporte");
                return;
            }
            ArmorStand s = st.get(0);
            si(Soportes.brazos(s), "soportes_brazos", Soportes.brazos(s));
            f.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            f.setShiftKeyDown(true);
            var antes = s.getRightArmPose();
            boolean cambio = Soportes.clic(f, s, InteractionHand.MAIN_HAND);
            Soportes.clic(f, s, InteractionHand.MAIN_HAND);
            si(cambio && !s.getRightArmPose().equals(antes), "soportes_pose", s.getRightArmPose());
            f.setShiftKeyDown(false);
            s.discard();
        });
    }

    private static void hojas(ServerLevel level, ServerPlayer f, BlockPos b) {
        var srv = level.getServer();
        srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack().withSuppressedOutput(),
                "place feature minecraft:oak " + b.getX() + " " + b.getY() + " " + b.getZ());
        int hojas0 = contarHojas(level, b);
        if (hojas0 == 0) {
            mal("hojas", "no se puso el árbol");
            return;
        }
        f.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        for (int dy = 0; dy < 10; dy++) {
            BlockPos q = b.above(dy);
            if (level.getBlockState(q).is(net.minecraft.tags.BlockTags.LOGS)) {
                f.gameMode.destroyBlock(q);
            }
        }
        Tareas.en(300, () -> {
            int quedan = contarHojas(level, b);
            si(quedan == 0, "hojas", "había " + hojas0 + ", quedan " + quedan);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(b).inflate(8)).forEach(ItemEntity::discard);
            Olvidado.LOGGER.info("PRUEBA_OLVIDADO fin");
        });
    }

    private static int contarHojas(ServerLevel level, BlockPos b) {
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-4, 0, -4), b.offset(4, 10, 4))) {
            BlockState st = level.getBlockState(q);
            if (st.getBlock() instanceof LeavesBlock && !st.getValue(LeavesBlock.PERSISTENT)) {
                n++;
            }
        }
        return n;
    }

    /** Cada encantamiento de Minecraft tiene su explicación en inglés y en español. */
    private static void descripciones() {
        try {
            var en = leer("en_us");
            var es = leer("es_es");
            int faltan = 0;
            StringBuilder cuales = new StringBuilder();
            for (String id : ENCANTAMIENTOS) {
                String k = "enchantment.minecraft." + id + ".desc";
                if (!en.has(k) || !es.has(k)) {
                    faltan++;
                    cuales.append(' ').append(id);
                }
            }
            si(faltan == 0, "descripciones", "faltan" + cuales);
        } catch (Exception e) {
            mal("descripciones", e);
        }
    }

    static final String[] ENCANTAMIENTOS = {"protection", "fire_protection", "feather_falling", "blast_protection", "projectile_protection",
            "respiration", "aqua_affinity", "thorns", "depth_strider", "frost_walker", "binding_curse", "soul_speed", "swift_sneak",
            "sharpness", "smite", "bane_of_arthropods", "knockback", "fire_aspect", "looting", "sweeping", "efficiency", "silk_touch",
            "unbreaking", "fortune", "power", "punch", "flame", "infinity", "luck_of_the_sea", "lure", "loyalty", "impaling", "riptide",
            "channeling", "multishot", "quick_charge", "piercing", "mending", "vanishing_curse", "density", "breach", "wind_burst",
            "sweeping_edge", "lunge"};

    private static com.google.gson.JsonObject leer(String idioma) throws java.io.IOException {
        try (var in = Olvidado.class.getResourceAsStream("/assets/olvidado/lang/" + idioma + ".json")) {
            if (in == null) {
                throw new java.io.IOException("no está " + idioma);
            }
            return com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
    }
}
