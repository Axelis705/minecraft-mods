package com.axelismon;

import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Los objetos propios: la llave de premios y los trofeos de los líderes. */
public final class Cosas {
    private Cosas() {
    }

    /** De qué líderes ya hay trofeo (los dibuja herramientas/lideres.py con su skin). */
    private static final String[] DE = {"rafa"};
    public static final Map<String, Block> TROFEOS = new LinkedHashMap<>();
    /** Los tipos de caja. La legendaria solo da Pokémon legendarios. */
    public static final List<String> CAJAS = List.of("comun", "rara", "epica", "evento", "legendaria");
    public static final Map<String, Block> CAJA = new LinkedHashMap<>();
    public static final Map<String, Item> LLAVE = new LinkedHashMap<>();
    public static net.minecraft.world.level.block.entity.BlockEntityType<CajaEntidad> cajaEntidad;

    /** Una caja de premios. Se abre con su llave (ver serie/Cajas); nadie la rompe en supervivencia. La zona solo decide el color de sus franjas. */
    public static final class Caja extends net.minecraft.world.level.block.BaseEntityBlock {
        public static final net.minecraft.world.level.block.state.properties.IntegerProperty ZONA =
                net.minecraft.world.level.block.state.properties.IntegerProperty.create("zona", 0, 9);
        /** Un octavo de vuelta más, para ponerlas en círculo (entonces la dibuja entera CajaCliente). */
        public static final net.minecraft.world.level.block.state.properties.BooleanProperty GIRADA =
                net.minecraft.world.level.block.state.properties.BooleanProperty.create("girada");
        private static final VoxelShape FORMA = Block.box(0.5, 0, 0.5, 15.5, 14, 15.5);
        public final String tipo;

        public Caja(String tipo, BlockBehaviour.Properties p) {
            super(p);
            this.tipo = tipo;
            registerDefaultState(stateDefinition.any().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH).setValue(ZONA, 0).setValue(GIRADA, false));
        }

        @Override
        protected MapCodec<? extends net.minecraft.world.level.block.BaseEntityBlock> codec() {
            return simpleCodec(p -> new Caja(tipo, p));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(HorizontalDirectionalBlock.FACING, ZONA, GIRADA);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, c.getHorizontalDirection().getOpposite());
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter w, BlockPos p, CollisionContext c) {
            return FORMA;
        }

        @Override
        protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState s) {
            return net.minecraft.world.level.block.RenderShape.MODEL;
        }

        @Override
        public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos p, BlockState s) {
            return new CajaEntidad(p, s);
        }
    }

    public static Block parada;

    /** El poste de una parada de vuelo. Como las cajas, nadie lo rompe en supervivencia. */
    public static final class Poste extends HorizontalDirectionalBlock {
        private static final MapCodec<Poste> CODEC = simpleCodec(Poste::new);
        private static final VoxelShape FORMA = Block.box(3, 0, 3, 13, 24, 13);

        public Poste(BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter w, BlockPos p, CollisionContext c) {
            return FORMA;
        }
    }

    /** Solo existe para poder dibujar la tapa que se abre y los premios. */
    public static final class CajaEntidad extends net.minecraft.world.level.block.entity.BlockEntity {
        public CajaEntidad(BlockPos p, BlockState s) {
            super(cajaEntidad, p, s);
        }
    }

    /** Un pedestal con la figura del líder. Se pone como cualquier bloque y mira a quien lo puso. */
    public static final class Trofeo extends HorizontalDirectionalBlock {
        private static final MapCodec<Trofeo> CODEC = simpleCodec(Trofeo::new);
        private static final VoxelShape FORMA = Block.box(2, 0, 2, 14, 16, 14);

        public Trofeo(BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter w, BlockPos p, CollisionContext c) {
            return FORMA;
        }
    }

    private static ResourceLocation id(String n) {
        return ResourceLocation.fromNamespaceAndPath(Axelismon.ID, n);
    }

    static void registrar() {
        Rarity[] rareza = {Rarity.COMMON, Rarity.RARE, Rarity.EPIC, Rarity.UNCOMMON, Rarity.EPIC};
        for (String t : CAJAS) {
            Rarity r = rareza[CAJAS.indexOf(t)];
            LLAVE.put(t, Registry.register(BuiltInRegistries.ITEM, id("llave_" + t), new Item(new Item.Properties().rarity(r)) {
                @Override
                public void appendHoverText(ItemStack s, TooltipContext c, List<Component> l, TooltipFlag f) {
                    l.add(Component.translatable("item.axelismon.llave_" + t + ".que").withStyle(ChatFormatting.GRAY));
                }
            }));
            Block b = Registry.register(BuiltInRegistries.BLOCK, id("caja_" + t), new Caja(t, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(-1, 3600000)
                    .sound(SoundType.WOOD).noOcclusion().lightLevel(x -> 7).noLootTable()));
            Registry.register(BuiltInRegistries.ITEM, id("caja_" + t), new BlockItem(b, new Item.Properties().rarity(r)));
            CAJA.put(t, b);
        }
        cajaEntidad = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("caja"),
                net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(CajaEntidad::new, CAJA.values().toArray(new Block[0])).build(null));
        parada = Registry.register(BuiltInRegistries.BLOCK, id("parada"), new Poste(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(-1, 3600000)
                .sound(SoundType.WOOD).noOcclusion().lightLevel(x -> 12).noLootTable()));
        Registry.register(BuiltInRegistries.ITEM, id("parada"), new BlockItem(parada, new Item.Properties().rarity(Rarity.UNCOMMON)));
        com.axelismon.Vuelo.tipo = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("vuelo"), net.minecraft.world.entity.EntityType.Builder
                .<com.axelismon.Vuelo>of(com.axelismon.Vuelo::new, net.minecraft.world.entity.MobCategory.MISC).sized(1.9f, 1.3f)
                .passengerAttachments(new net.minecraft.world.phys.Vec3(0, 0.62, -0.35)).noSave().noSummon().fireImmune().clientTrackingRange(12).updateInterval(20).build("vuelo"));
        for (String n : DE) {
            Block b = Registry.register(BuiltInRegistries.BLOCK, id("trofeo_" + n), new Trofeo(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(0.6f)
                    .sound(SoundType.METAL).noOcclusion()));
            Registry.register(BuiltInRegistries.ITEM, id("trofeo_" + n), new BlockItem(b, new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).fireResistant()));
            TROFEOS.put(n, b);
        }
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("cosas"), FabricItemGroup.builder().title(Component.translatable("itemGroup.axelismon"))
                .icon(() -> new ItemStack(LLAVE.get("comun"))).displayItems((p, o) -> {
                    LLAVE.values().forEach(o::accept);
                    CAJA.values().forEach(o::accept);
                    o.accept(parada);
                    TROFEOS.values().forEach(o::accept);
                }).build());
    }
}
