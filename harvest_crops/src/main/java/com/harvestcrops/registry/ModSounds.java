package com.harvestcrops.registry;

import com.axeliscore.plat.Ids;
import com.harvestcrops.HarvestCrops;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.Map;

/** Sonidos del mod (los hace herramientas/sonidos.py; sin muestras de nadie). */
public final class ModSounds {
    public static final Map<String, RegistryObject<SoundEvent>> TODOS = new LinkedHashMap<>();
    public static final RegistryObject<SoundEvent> CAMPANA = s("campana");
    public static final RegistryObject<SoundEvent> CUENTA = s("cuenta");
    public static final RegistryObject<SoundEvent> BANDADA = s("bandada");
    public static final RegistryObject<SoundEvent> BANDADA_LEJOS = s("bandada_lejos");
    public static final RegistryObject<SoundEvent> VICTORIA = s("victoria");
    public static final RegistryObject<SoundEvent> DERROTA = s("derrota");
    public static final RegistryObject<SoundEvent> MONEDAS = s("monedas");
    public static final RegistryObject<SoundEvent> COMPRA = s("compra");
    public static final RegistryObject<SoundEvent> GRAZNIDO = s("graznido");
    public static final RegistryObject<SoundEvent> PICOTEO = s("picoteo");
    public static final RegistryObject<SoundEvent> CUERVO_HERIDO = s("cuervo_herido");
    public static final RegistryObject<SoundEvent> CUERVO_MUERE = s("cuervo_muere");
    public static final RegistryObject<SoundEvent> CASCO = s("casco");
    /** Las armas (los nombres los usan las definiciones de ArmasGranja como "harvest_crops:arma.x"). */
    public static final String[] ARMAS = {"tirachinas", "tirachinas_tensar", "piedra_golpe", "arco", "arco_tensar", "ballesta", "ballesta_tensar",
            "ballesta_lista", "pistola", "pistola_recarga", "pistola_lista", "revolver", "revolver_recarga", "revolver_lista", "escopeta",
            "escopeta_quiebre", "escopeta_cierra", "subfusil", "rifle_recarga", "rifle_lista", "escopeta_bomba", "escopeta_bomba_rack",
            "escopeta_cartucho", "rifle", "rifle_palanca", "rifle_cartucho", "fusil", "francotirador", "francotirador_cerrojo", "lanzapapas",
            "lanzapapas_recarga", "papa_golpe", "lanzagranadas", "explosion", "ametralladora", "lanzacohetes", "lanzacohetes_recarga",
            "explosion_grande", "impacto"};

    /** La camioneta y "???" (herramientas/sonidos.py). */
    public static final String[] OTROS = {"camioneta.motor", "camioneta.reversa", "camioneta.claxon", "camioneta.toldo", "vendedor.voz"};

    /** Los del Espantapájaros Maldito y el ventarrón del Rey (herramientas/sonidos_jefes.py). */
    public static final String[] JEFES = {"espantajo.brinco", "espantajo.aterriza", "espantajo.guadana", "espantajo.lanzar", "espantajo.calabaza",
            "espantajo.raices", "espantajo.hundirse", "espantajo.emerger", "espantajo.absorber", "espantajo.aturdido", "espantajo.muere",
            "espantajo.paja", "espantajo.risa", "rey.ventarron"};

    static {
        for (String a : JEFES) {
            s(a);
        }
        for (String a : ARMAS) {
            s("arma." + a);
        }
        for (String a : OTROS) {
            s(a);
        }
    }

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> s(String id) {
        RegistryObject<SoundEvent> r = ModRegistry.SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(Ids.rl(HarvestCrops.MODID, id)));
        TODOS.put(id, r);
        return r;
    }

    /** Para cargar la clase (y registrar todo) a tiempo. */
    public static void init() {
    }
}
