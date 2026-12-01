package com.axeliscocktails.registry;

import com.axeliscocktails.Cocktails;
import com.axeliscore.plat.Ids;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.RegistryObject;

/** Sonidos del mod (hechos con herramientas/sonidos.py). */
public final class ModSounds {
    public static final RegistryObject<SoundEvent> HIPO = s("hipo");
    public static final RegistryObject<SoundEvent> DESMAYO = s("desmayo");
    public static final RegistryObject<SoundEvent> SERVIR = s("servir");
    public static final RegistryObject<SoundEvent> DESCORCHAR = s("descorchar");
    public static final RegistryObject<SoundEvent> BRINDIS = s("brindis");
    public static final RegistryObject<SoundEvent> AGITAR = s("agitar");
    public static final RegistryObject<SoundEvent> PISAR = s("pisar");
    public static final RegistryObject<SoundEvent> BURBUJAS = s("burbujas");
    public static final RegistryObject<SoundEvent> GOTEO = s("goteo");
    public static final RegistryObject<SoundEvent> LANZAR = s("lanzar");
    public static final RegistryObject<SoundEvent> ATRAPAR = s("atrapar");
    public static final RegistryObject<SoundEvent> APLAUSOS = s("aplausos");
    public static final RegistryObject<SoundEvent> HIELO = s("hielo");
    public static final RegistryObject<SoundEvent> TIJERAS = s("tijeras");
    public static final RegistryObject<SoundEvent> TAPA = s("tapa");

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> s(String id) {
        return ModRegistry.SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(Ids.rl(Cocktails.MODID, id)));
    }

    /** Para cargar la clase (y registrar todo) a tiempo. */
    public static void init() {
    }
}
