package com.sesientereal;

import com.sesientereal.plat.Ids;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Los sonidos: el latido del vértigo, el viento de las alturas, el eco de la cueva y la nieve que te sacudes. */
public final class Registro {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, SeSienteReal.MODID);

    public static final RegistryObject<SoundEvent> LATIDO = sonido("latido");
    public static final RegistryObject<SoundEvent> VIENTO = sonido("viento");
    public static final RegistryObject<SoundEvent> ECO = sonido("eco");
    public static final RegistryObject<SoundEvent> SACUDIR = sonido("sacudir_nieve");

    private Registro() {
    }

    private static RegistryObject<SoundEvent> sonido(String n) {
        return SOUNDS.register(n, () -> SoundEvent.createVariableRangeEvent(Ids.rl(SeSienteReal.MODID, n)));
    }
}
