package com.casino.arcade;

import com.casino.plat.Reg;
import com.casino.registry.ModBlockEntities;
import com.casino.registry.ModBlocks;
import com.casino.registry.ModItems;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.RegistryObject;

/** Registro de la sala recreativa (casino Divertido): máquina de garra, empuja-monedas, carrera de patos, canasta, topo y skee-ball. */
public final class ArcadeReg {
    private static RegistryObject<Block> machine(String name, int kind, MapColor color) {
        return ModBlocks.BLOCKS.register(name, () -> new ArcadeBlock(Reg.block(name).mapColor(color).strength(2.5F, 6.0F)
                .sound(SoundType.METAL).noOcclusion().lightLevel(s -> 7), kind));
    }

    private static RegistryObject<Item> item(String name, RegistryObject<Block> b) {
        return ModItems.ITEMS.register(name, () -> new BlockItem(b.get(), Reg.blockItem(name)));
    }

    public static final RegistryObject<Block> CLAW = machine("claw_machine", ArcadeBlock.CLAW, MapColor.COLOR_PURPLE);
    public static final RegistryObject<Block> PUSHER = machine("coin_pusher", ArcadeBlock.PUSHER, MapColor.COLOR_MAGENTA);
    public static final RegistryObject<Block> MOLE = machine("mole_machine", ArcadeBlock.MOLE, MapColor.COLOR_GREEN);
    public static final RegistryObject<Block> DUCKS = ModBlocks.BLOCKS.register("duck_race", () -> new WideArcadeBlock(Reg.block("duck_race")
            .mapColor(MapColor.COLOR_LIGHT_BLUE).strength(2.5F, 6.0F).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 7)));

    public static final RegistryObject<Block> HOOP = ModBlocks.BLOCKS.register("hoop_machine", () -> new DeepArcadeBlock(Reg.block("hoop_machine")
            .mapColor(MapColor.COLOR_ORANGE).strength(2.5F, 6.0F).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 7), DeepArcadeBlock.HOOP));
    public static final RegistryObject<Block> SKEE = ModBlocks.BLOCKS.register("skee_ball", () -> new DeepArcadeBlock(Reg.block("skee_ball")
            .mapColor(MapColor.COLOR_BROWN).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion().lightLevel(s -> 7), DeepArcadeBlock.SKEE));

    public static final RegistryObject<Item> CLAW_ITEM = item("claw_machine", CLAW);
    public static final RegistryObject<Item> PUSHER_ITEM = item("coin_pusher", PUSHER);
    public static final RegistryObject<Item> DUCKS_ITEM = item("duck_race", DUCKS);
    public static final RegistryObject<Item> HOOP_ITEM = item("hoop_machine", HOOP);
    public static final RegistryObject<Item> MOLE_ITEM = item("mole_machine", MOLE);
    public static final RegistryObject<Item> SKEE_ITEM = item("skee_ball", SKEE);

    public static final RegistryObject<BlockEntityType<ClawBE>> CLAW_BE = ModBlockEntities.TYPES.register("claw_machine",
            () -> Reg.blockEntity(ClawBE::new, CLAW.get()));
    public static final RegistryObject<BlockEntityType<PusherBE>> PUSHER_BE = ModBlockEntities.TYPES.register("coin_pusher",
            () -> Reg.blockEntity(PusherBE::new, PUSHER.get()));
    public static final RegistryObject<BlockEntityType<DuckRaceBE>> DUCKS_BE = ModBlockEntities.TYPES.register("duck_race",
            () -> Reg.blockEntity(DuckRaceBE::new, DUCKS.get()));
    public static final RegistryObject<BlockEntityType<HoopBE>> HOOP_BE = ModBlockEntities.TYPES.register("hoop_machine",
            () -> Reg.blockEntity(HoopBE::new, HOOP.get()));
    public static final RegistryObject<BlockEntityType<MoleBE>> MOLE_BE = ModBlockEntities.TYPES.register("mole_machine",
            () -> Reg.blockEntity(MoleBE::new, MOLE.get()));
    public static final RegistryObject<BlockEntityType<SkeeBE>> SKEE_BE = ModBlockEntities.TYPES.register("skee_ball",
            () -> Reg.blockEntity(SkeeBE::new, SKEE.get()));

    private ArcadeReg() {
    }

    /** Llamar en el constructor del mod (carga la clase a tiempo para que se registre todo). */
    public static void init() {
    }
}
