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

/** Registro de la sala recreativa (casino Divertido): máquina de garra, empuja-monedas, pachinko y carrera de patos. */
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
    public static final RegistryObject<Block> PACHINKO = machine("pachinko", ArcadeBlock.PACHINKO, MapColor.COLOR_CYAN);
    public static final RegistryObject<Block> DUCKS = machine("duck_race", ArcadeBlock.DUCKS, MapColor.COLOR_LIGHT_BLUE);

    public static final RegistryObject<Item> CLAW_ITEM = item("claw_machine", CLAW);
    public static final RegistryObject<Item> PUSHER_ITEM = item("coin_pusher", PUSHER);
    public static final RegistryObject<Item> PACHINKO_ITEM = item("pachinko", PACHINKO);
    public static final RegistryObject<Item> DUCKS_ITEM = item("duck_race", DUCKS);

    public static final RegistryObject<BlockEntityType<ClawBE>> CLAW_BE = ModBlockEntities.TYPES.register("claw_machine",
            () -> Reg.blockEntity(ClawBE::new, CLAW.get()));
    public static final RegistryObject<BlockEntityType<PusherBE>> PUSHER_BE = ModBlockEntities.TYPES.register("coin_pusher",
            () -> Reg.blockEntity(PusherBE::new, PUSHER.get()));
    public static final RegistryObject<BlockEntityType<PachinkoBE>> PACHINKO_BE = ModBlockEntities.TYPES.register("pachinko",
            () -> Reg.blockEntity(PachinkoBE::new, PACHINKO.get()));
    public static final RegistryObject<BlockEntityType<DuckRaceBE>> DUCKS_BE = ModBlockEntities.TYPES.register("duck_race",
            () -> Reg.blockEntity(DuckRaceBE::new, DUCKS.get()));

    private ArcadeReg() {
    }

    /** Llamar en el constructor del mod (carga la clase a tiempo para que se registre todo). */
    public static void init() {
    }
}
