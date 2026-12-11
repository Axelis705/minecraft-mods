package com.olvidado;

import com.olvidado.plat.Ids;
import com.olvidado.plat.Reg;
import com.olvidado.tumba.TumbaBE;
import com.olvidado.tumba.TumbaBlock;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Lo que el mod agrega al juego: la tumba (sin objeto: solo aparece al morir) y los sonidos. */
public final class Registro {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Olvidado.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Olvidado.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Olvidado.MODID);

    /** La tumba: no se rompe, no la mueven los pistones ni las explosiones; solo su dueño la abre (y entonces desaparece). */
    public static final RegistryObject<Block> TUMBA = BLOCKS.register("tumba", () -> new TumbaBlock(Reg.block(Olvidado.MODID, "tumba")
            .strength(-1.0F, 3600000.0F).noLootTable().sound(SoundType.STONE).pushReaction(PushReaction.BLOCK).noOcclusion()));
    public static final RegistryObject<BlockEntityType<TumbaBE>> TUMBA_BE = BES.register("tumba",
            () -> Reg.blockEntity(TumbaBE::new, TUMBA.get()));

    public static final RegistryObject<SoundEvent> TOC = sonido("toc");
    public static final RegistryObject<SoundEvent> TOC_METAL = sonido("toc_metal");
    public static final RegistryObject<SoundEvent> TUMBA_ABRIR = sonido("tumba_abrir");

    private Registro() {
    }

    private static RegistryObject<SoundEvent> sonido(String n) {
        return SOUNDS.register(n, () -> SoundEvent.createVariableRangeEvent(Ids.rl(Olvidado.MODID, n)));
    }
}
