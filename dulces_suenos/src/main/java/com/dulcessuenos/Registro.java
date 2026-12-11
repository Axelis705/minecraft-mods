package com.dulcessuenos;

import com.dulcessuenos.plat.Ids;
import com.dulcessuenos.plat.Reg;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Las sábanas revueltas (solo se ven sobre la cama, no se consiguen) y los sonidos. */
public final class Registro {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, DulcesSuenos.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, DulcesSuenos.MODID);

    /** El modelo de las sábanas revueltas que se ve sobre la cama al despertar. */
    public static final RegistryObject<Item> SABANAS = ITEMS.register("sabanas", () -> new Item(Reg.item(DulcesSuenos.MODID, "sabanas")));

    public static final RegistryObject<SoundEvent> BOSTEZO = sonido("bostezo");
    public static final RegistryObject<SoundEvent> TENDER = sonido("tender");

    private Registro() {
    }

    private static RegistryObject<SoundEvent> sonido(String n) {
        return SOUNDS.register(n, () -> SoundEvent.createVariableRangeEvent(Ids.rl(DulcesSuenos.MODID, n)));
    }
}
