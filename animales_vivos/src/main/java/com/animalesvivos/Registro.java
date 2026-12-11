package com.animalesvivos;

import com.animalesvivos.plat.Ids;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Los sonidos propios: el picotazo de la gallina enojada y la sacudida de la oveja mojada. */
public final class Registro {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, AnimalesVivos.MODID);

    public static final RegistryObject<SoundEvent> PICOTAZO = sonido("picotazo");
    public static final RegistryObject<SoundEvent> SACUDIDA = sonido("sacudida");
    public static final RegistryObject<SoundEvent> CACAREO = sonido("cacareo");

    private Registro() {
    }

    private static RegistryObject<SoundEvent> sonido(String n) {
        return SOUNDS.register(n, () -> SoundEvent.createVariableRangeEvent(Ids.rl(AnimalesVivos.MODID, n)));
    }
}
